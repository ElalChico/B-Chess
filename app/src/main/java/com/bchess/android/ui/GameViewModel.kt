package com.bchess.android.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bchess.android.core.*
import com.bchess.android.data.*
import com.bchess.android.data.rating.RatingRepository
import com.bchess.core.broadcast.*
import com.bchess.android.network.BroadcastRelayEndpoint
import com.bchess.android.network.BroadcastWebSocketTransport
import com.bchess.android.network.ChessNetwork
import com.bchess.android.network.TcpBridgeNetwork
import com.bchess.android.network.WebRTCNetworkManager
import com.bchess.android.ui.components.BoardSelection
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject

data class UiGameState(
    val snapshot: BoardSnapshot,
    val selection: BoardSelection = BoardSelection(null),
    val localColor: Color = Color.WHITE,
    val localName: String = "Tú",
    val remoteName: String = "Rival",
    val remoteColor: Color = Color.BLACK,
    val isLocalTurn: Boolean = true,
    val inCheck: Boolean = false,
    val checkKing: Int? = null,
    val gameEnd: GameEnd? = null,
    val paused: Boolean = false,
    val pauseBy: String = "",
    val lastError: String? = null,
    val lastMoveSan: String = "",
    val history: List<String> = emptyList(),
    val clock: ClockState = ClockState(300000, 300000, Color.WHITE, false, false),
    val connected: Boolean = false,
    val lobby: LobbyState = LobbyState(),
    val soundEnabled: Boolean = true,
    val promotionPending: Pair<Int, Int>? = null, // from->to awaiting promotion choice
    val countdown: Int? = null, // null = jugando/terminado · 3..1 = cuenta regresiva en curso
    val tournament: TournamentState = TournamentState(),
    val sessionGames: Int = 0, // partidas jugadas en esta sesión (nueva partida)
    val isStartingGame: Boolean = false, // evita clicks múltiples en "Comenzar partida"
    val lastGameWasRandom: Boolean = false, // si la última partida fue en modo aleatorio
    val premoves: List<Pair<Int, Int>> = emptyList(), // cola de premueves
    val premoveMode: Boolean = false, // si está activado, los taps se encolan como premueves
    val disconnectedSide: String? = null, // "local" (tú) | "remote" (rival) | null
    val pendingReconnect: Boolean = false, // esperando reconexión para reanudar
    val savedGameState: String? = null, // JSON del estado para reanudar
    val resumable: Boolean = false, // hay una partida pausada lista para reanudar
    val disconnectNotice: String? = null, // cartel persistente: rival finalizó o se perdió la conexión
    val broadcastState: BroadcastState = BroadcastState.Idle, // Estado del sistema de transmisión
    val broadcastConfig: BroadcastConfig = BroadcastConfig(), // Configuración de transmisión
    val broadcastSpectators: Int = 0, // Número de espectadores conectados
    val broadcastLastError: String? = null, // Último error del sistema de broadcast
    val broadcastStreamId: String? = null, // Código del stream activo
    val broadcastSnapshot: BroadcastSnapshot? = null, // Último estado recibido como espectador
    val broadcastBoard: BoardSnapshot? = null // Tablero del stream (modo espectador, solo lectura)
)

/**
 * Very robust ViewModel: all engine mutations guarded, Bluetooth callbacks
 * marshalled to Main, no crash on disconnect/timeout/parse.
 */
class GameViewModel(private val appContext: Context) : ViewModel() {

    private val ratingRepository = RatingRepository(appContext)

    val engine = ChessEngine()
    lateinit var bluetooth: BluetoothClassicManager
    lateinit var internet: WebRTCNetworkManager
    lateinit var tcp: TcpBridgeNetwork
    lateinit var clock: ClockManager
    lateinit var sound: SoundManager
    private lateinit var broadcastManager: BroadcastManager
    private var broadcastTransport: BroadcastWebSocketTransport? = null
    private var lastBroadcastClockSentAt: Long = 0L

    /** Transporte activo: BT (clásico) o INTERNET (WebRTC P2P). */
    var networkMode: NetworkMode = NetworkMode.BT
        private set

    // Preferencias de la app (para acceso a vibración, sonido, etc.)
    private val prefs = AppPreferences(appContext)

    // El modo premove arranca con el valor global configurado en Ajustes.
    private val _ui = MutableStateFlow(UiGameState(engine.snapshot).copy(premoveMode = prefs.premoveEnabled))
    val ui: StateFlow<UiGameState> = _ui.asStateFlow()

    /** Perfil del rival, recibido por Bluetooth (nombre, foto, historial resumido). */
    private val _remoteProfile = MutableStateFlow<RemoteProfile?>(null)
    val remoteProfile: StateFlow<RemoteProfile?> = _remoteProfile.asStateFlow()

    private var localName: String = "Jugador"
    private var remoteName: String = ""
    private var isHost: Boolean = false
    private var colorChosen: Boolean = false
    private var moveHistory = mutableListOf<String>()
    private var uciHistory = mutableListOf<String>()
    private var moveClockHistory = mutableListOf<Long>()
    private var pendingDrawOffer = false
    private var checkSignalEnabled: Boolean = true
    private var lastLocalColor: Color = Color.WHITE
    // Identificador local del torneo en curso, para agrupar sus partidas en el historial.
    private var tournamentSessionId: String? = null

    // Slot para partida pausa/reanudable (persistencia local)
    private val savedGamePrefs = appContext.getSharedPreferences("bchess_saved_game", Context.MODE_PRIVATE)

    // Estados de diálogo personalizados
    private val _showGameEndDialog = MutableStateFlow(false)
    val showGameEndDialog: StateFlow<Boolean> = _showGameEndDialog.asStateFlow()

    // Partida pendiente de guardar: al terminar se pregunta si guardarla y se
    // permite añadir un comentario. Hasta que el usuario decide no se escribe.
    private val _pendingSave = MutableStateFlow<GameRecord?>(null)
    val pendingSave: StateFlow<GameRecord?> = _pendingSave.asStateFlow()
    private var pendingSaveRecord: GameRecord? = null
    private var pendingSaveWhite = ""
    private var pendingSaveBlack = ""
    // Última partida terminada, se guarde o no en el historial. Permite usar
    // «Reproducir PGN» aunque el jugador haya decidido no guardarla.
    private var lastFinishedRecord: GameRecord? = null
    private var lastFinishedWhite = ""
    private var lastFinishedBlack = ""

    private val _showPromotionDialog = MutableStateFlow(false)
    val showPromotionDialog: StateFlow<Boolean> = _showPromotionDialog.asStateFlow()

    private val _promotionPending = MutableStateFlow<Pair<Int, Int>?>(null)
    val promotionPending: StateFlow<Pair<Int, Int>?> = _promotionPending.asStateFlow()

    // Callbacks para diálogos
    var onGameEndOptionSameGame: (() -> Unit)? = null
    var onGameEndOptionRandomGame: (() -> Unit)? = null
    var onGameEndOptionTournament: (() -> Unit)? = null
    var onGameEndOptionContinue: (() -> Unit)? = null
    var onPromotionChoice: ((PieceType) -> Unit)? = null
    var onTournamentEndDialog: (() -> Unit)? = null

    fun init() {
        if (this::bluetooth.isInitialized) return
        bluetooth = BluetoothClassicManager(appContext, viewModelScope)
        internet = WebRTCNetworkManager(appContext, viewModelScope)
        tcp = TcpBridgeNetwork(viewModelScope)
        tcp.localColorProvider = { MessageParser.stringFromColor(_ui.value.localColor) }
        sound = SoundManager(appContext)
        broadcastManager = BroadcastManager(
            transportProvider = { broadcastTransport },
            snapshotProvider = { buildBroadcastSnapshot() }
        )
        checkSignalEnabled = appContext.getSharedPreferences("chessbt_prefs", Context.MODE_PRIVATE).getBoolean("check_sig", true)

        // Connection notification callback (Bluetooth)
        bluetooth.onConnected = {
            intentionalDisconnect = false
            sound.play(SoundType.CLICK)
            _ui.value = _ui.value.copy(lastError = "¡${_ui.value.remoteName.ifBlank { "Rival" }} conectado!")
            // Al reconectar, reanuda la partida guardada si la hay
            if (_ui.value.resumable && resumeSavedGame()) {
                _ui.value = _ui.value.copy(lastError = "¡Partida reanudada!")
            }
            viewModelScope.launch { delay(3000); _ui.value = _ui.value.copy(lastError = null) }
        }

        // Connection callback (Internet P2P)
        internet.setListener(object : ChessNetwork.Listener {
            override fun onConnected() {
                intentionalDisconnect = false
                sound.play(SoundType.CLICK)
                _ui.value = _ui.value.copy(lastError = "¡Conectado por Internet!")
                if (_ui.value.resumable && resumeSavedGame()) {
                    _ui.value = _ui.value.copy(lastError = "¡Partida reanudada!")
                }
                viewModelScope.launch { delay(3000); _ui.value = _ui.value.copy(lastError = null) }
            }

            override fun onMessageLine(line: String) { /* el flujo incoming ya dispara handleIncoming */ }

            override fun onDisconnected(reason: String) {
                handleUnexpectedDisconnect()
            }

            override fun onError(error: String) {
                _ui.value = _ui.value.copy(lastError = error)
                viewModelScope.launch { delay(5000); _ui.value = _ui.value.copy(lastError = null) }
            }
        })

        clock = ClockManager(
            viewModelScope, isHost = false,
            onSyncRequest = { msg -> netSend(msg) },
            onLowTime = { side ->
                // Suena el aviso de tiempo bajo solo en el móvil cuyo turno está por agotarse
                if (side == _ui.value.localColor) sound.play(SoundType.LOWTIME)
            },
            onTimeout = { loser ->
                if (_ui.value.gameEnd != null) return@ClockManager
                val winner = loser.opposite()
                val end = GameEnd(winner, GameEndReason.TIMEOUT,
                    if (winner == _ui.value.localColor) "¡Tiempo agotado! Has ganado" else "Tiempo agotado. Ha ganado el rival")
                _ui.value = _ui.value.copy(gameEnd = end, clock = _ui.value.clock.copy(finished = true))
                sound.play(if (winner == _ui.value.localColor) SoundType.WIN else SoundType.LOSE)
                netSend(GameEndMessage(MessageParser.stringFromColor(winner), "TIMEOUT", end.message))
                clock.finish()
                saveGameRecord(end)
                recordTournamentResult(end)
                _showGameEndDialog.value = true
            }
        )
        // Connection callback (LAN / cross-play PC)
        tcp.setListener(object : ChessNetwork.Listener {
            override fun onConnected() {
                intentionalDisconnect = false
                sound.play(SoundType.CLICK)
                _ui.value = _ui.value.copy(lastError = "¡Conectado por red local!")
                if (_ui.value.resumable && resumeSavedGame()) {
                    _ui.value = _ui.value.copy(lastError = "¡Partida reanudada!")
                }
                viewModelScope.launch { delay(3000); _ui.value = _ui.value.copy(lastError = null) }
            }

            override fun onMessageLine(line: String) { /* el flujo incoming ya dispara handleIncoming */ }

            override fun onDisconnected(reason: String) {
                handleUnexpectedDisconnect()
            }

            override fun onError(error: String) {
                _ui.value = _ui.value.copy(lastError = error)
                viewModelScope.launch { delay(5000); _ui.value = _ui.value.copy(lastError = null) }
            }
        })

        observeBluetooth()
        observeInternet()
        observeTcp()
        observeBroadcast()
    }

    // ================= Transmisión / espectador =================

    /** Actualiza la configuración del panel sin abrir todavía el canal. */
    fun configureBroadcast(config: BroadcastConfig) {
        _ui.value = _ui.value.copy(broadcastConfig = config)
    }

    /**
     * Inicia una transmisión por el relay WebSocket.
     *
     * El canal es independiente del juego. Un relay caído solo deja el estado
     * de broadcast en error; la partida continúa normalmente.
     */
    fun startBroadcast(
        config: BroadcastConfig,
        streamId: String = generateBroadcastStreamId()
    ) {
        if (!this::broadcastManager.isInitialized) return
        if (broadcastManager.state.value is BroadcastState.Live) {
            _ui.value = _ui.value.copy(broadcastLastError = "Ya hay una transmisión activa")
            return
        }

        val cleanStreamId = streamId.trim().uppercase()
        val relayUrl = config.relayUrl.orEmpty()
        val endpoint = BroadcastRelayEndpoint.create(
            baseUrl = relayUrl,
            streamId = cleanStreamId,
            role = BroadcastRole.BROADCASTER,
            token = config.relayToken
        )
        if (endpoint == null) {
            _ui.value = _ui.value.copy(
                broadcastLastError = "Revisa la URL del relay y el código de transmisión"
            )
            return
        }

        val effectiveConfig = config.copy(
            enabled = true,
            role = BroadcastRole.BROADCASTER,
            relayUrl = relayUrl.trim()
        )
        _ui.value = _ui.value.copy(
            broadcastConfig = effectiveConfig,
            broadcastStreamId = cleanStreamId,
            broadcastLastError = null
        )

        val transport = BroadcastWebSocketTransport(
            url = endpoint,
            headers = BroadcastRelayEndpoint.authHeaders(config.relayToken)
        )
        broadcastTransport = transport

        val info = BroadcastStreamInfo(
            streamId = cleanStreamId,
            broadcasterName = localName.ifBlank { "S4møth" },
            whiteName = broadcastWhiteName(),
            blackName = broadcastBlackName(),
            gameMode = broadcastGameMode(),
            initialFen = engine.toFEN(),
            timeMs = _ui.value.lobby.timeMs,
            incrementMs = _ui.value.lobby.incrementMs,
            startedAt = System.currentTimeMillis()
        )

        transport.connect(object : BroadcastWebSocketTransport.Listener {
            override fun onOpen() {
                viewModelScope.launch {
                    if (broadcastTransport !== transport) return@launch
                    val started = runCatching {
                        broadcastManager.startBroadcast(info, effectiveConfig)
                    }.getOrDefault(false)
                    if (!started) {
                        _ui.value = _ui.value.copy(
                            broadcastLastError = "No se pudo iniciar la transmisión"
                        )
                    }
                }
            }

            override fun onLine(line: String) {
                viewModelScope.launch {
                    if (broadcastTransport !== transport) return@launch
                    runCatching { broadcastManager.onLine(line) }
                }
            }

            override fun onClosed(reason: String) {
                viewModelScope.launch {
                    if (broadcastTransport !== transport) return@launch
                    broadcastTransport = null
                    broadcastManager.onMessage(
                        BroadcastError(code = "closed", text = reason)
                    )
                }
            }

            override fun onError(message: String) {
                viewModelScope.launch {
                    if (broadcastTransport !== transport) return@launch
                    broadcastTransport = null
                    broadcastManager.onMessage(
                        BroadcastError(code = "transport", text = message)
                    )
                }
            }
        })
    }

    /** Se une a un stream existente como espectador de solo lectura. */
    fun joinBroadcastAsSpectator(
        relayUrl: String,
        streamId: String,
        password: String? = null,
        token: String? = null,
        spectatorName: String = localName.ifBlank { "Espectador" }
    ) {
        if (!this::broadcastManager.isInitialized) return
        val cleanStreamId = streamId.trim().uppercase()
        val endpoint = BroadcastRelayEndpoint.create(
            baseUrl = relayUrl,
            streamId = cleanStreamId,
            role = BroadcastRole.SPECTATOR,
            token = token
        )
        if (endpoint == null) {
            _ui.value = _ui.value.copy(
                broadcastLastError = "Revisa la URL del relay y el código de transmisión"
            )
            return
        }

        _ui.value = _ui.value.copy(
            broadcastStreamId = cleanStreamId,
            broadcastLastError = null,
            broadcastConfig = _ui.value.broadcastConfig.copy(
                enabled = true,
                role = BroadcastRole.SPECTATOR,
                relayUrl = relayUrl.trim()
            )
        )

        val transport = BroadcastWebSocketTransport(
            url = endpoint,
            headers = BroadcastRelayEndpoint.authHeaders(token)
        )
        broadcastTransport = transport
        val placeholderInfo = BroadcastStreamInfo(
            streamId = cleanStreamId,
            broadcasterName = "",
            whiteName = "",
            blackName = "",
            gameMode = "spectator",
            initialFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            timeMs = 0L,
            incrementMs = 0L,
            startedAt = System.currentTimeMillis()
        )

        transport.connect(object : BroadcastWebSocketTransport.Listener {
            override fun onOpen() {
                viewModelScope.launch {
                    if (broadcastTransport !== transport) return@launch
                    val joined = runCatching {
                        broadcastManager.joinAsSpectator(
                            streamId = cleanStreamId,
                            spectatorName = spectatorName.ifBlank { "Espectador" },
                            password = password,
                            info = placeholderInfo
                        )
                    }.getOrDefault(false)
                    if (!joined) {
                        _ui.value = _ui.value.copy(
                            broadcastLastError = "No se pudo pedir entrar en la transmisión"
                        )
                    }
                }
            }

            override fun onLine(line: String) {
                viewModelScope.launch {
                    if (broadcastTransport !== transport) return@launch
                    runCatching { broadcastManager.onLine(line) }
                }
            }

            override fun onClosed(reason: String) {
                viewModelScope.launch {
                    if (broadcastTransport !== transport) return@launch
                    broadcastTransport = null
                    broadcastManager.onMessage(
                        BroadcastError(code = "closed", text = reason)
                    )
                }
            }

            override fun onError(message: String) {
                viewModelScope.launch {
                    if (broadcastTransport !== transport) return@launch
                    broadcastTransport = null
                    broadcastManager.onMessage(
                        BroadcastError(code = "transport", text = message)
                    )
                }
            }
        })
    }

    /** Detiene la transmisión o abandona el stream como espectador. */
    fun stopBroadcast(reason: String = "Transmisión finalizada") {
        if (this::broadcastManager.isInitialized) {
            runCatching {
                if (broadcastManager.state.value is BroadcastState.Spectating) {
                    broadcastManager.leaveSpectator(reason)
                } else {
                    broadcastManager.stopBroadcast(reason)
                }
            }
        }
        runCatching { broadcastTransport?.close() }
        broadcastTransport = null
        _ui.value = _ui.value.copy(
            broadcastState = BroadcastState.Idle,
            broadcastSpectators = 0,
            broadcastLastError = null
        )
    }

    private fun observeBroadcast() {
        viewModelScope.launch {
            broadcastManager.state.collect { state ->
                _ui.value = _ui.value.copy(
                    broadcastState = state,
                    broadcastSpectators = broadcastManager.spectatorCount,
                    broadcastLastError = (state as? BroadcastState.Error)?.message
                )
            }
        }
        viewModelScope.launch {
            broadcastManager.events.collect { event ->
                when (event) {
                    is BroadcastEvent.GameUpdate -> {
                        _ui.value = _ui.value.copy(
                            broadcastSnapshot = event.snapshot,
                            broadcastBoard = buildSpectatorBoard(event.snapshot)
                        )
                    }
                    is BroadcastEvent.SpectatorJoined -> {
                        _ui.value = _ui.value.copy(
                            broadcastSpectators = broadcastManager.spectatorCount
                        )
                    }
                    is BroadcastEvent.SpectatorLeft -> {
                        _ui.value = _ui.value.copy(
                            broadcastSpectators = broadcastManager.spectatorCount
                        )
                    }
                    is BroadcastEvent.Closed -> {
                        _ui.value = _ui.value.copy(
                            broadcastSpectators = broadcastManager.spectatorCount,
                            broadcastLastError = event.reason
                        )
                    }
                    is BroadcastEvent.JoinRequest -> Unit
                }
            }
        }
    }

    /** Convierte el FEN del stream en un tablero de solo lectura. */
    private fun parseBroadcastBoard(fen: String): BoardSnapshot? {
        if (fen.isBlank()) return null
        return runCatching {
            val scratch = ChessEngine()
            if (scratch.parseFEN(fen)) scratch.snapshot else null
        }.getOrNull()
    }

    /**
     * Reconstruye el tablero del stream en modo espectador.
     *
     * Prioridad:
     *   1) Si el emisor manda las jugadas en SAN (por ejemplo ScreenCutRelay,
     *      que solo reconoce el PGN), se reproducen sobre la posicion inicial.
     *   2) Si no, se usa el FEN recibido en el snapshot.
     */
    private fun buildSpectatorBoard(snapshot: BroadcastSnapshot): BoardSnapshot? {
        if (snapshot.moves.isNotEmpty()) {
            val scratch = ChessEngine()
            // Posicion inicial del stream. Si el emisor no manda un FEN valido
            // (por ejemplo "start"), se usa la posicion estandar.
            val candidates = listOf(
                broadcastManager.streamInfo?.initialFen,
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
            )
            for (initial in candidates) {
                if (initial.isNullOrBlank()) continue
                val fresh = ChessEngine()
                val parsed = runCatching { fresh.parseFEN(initial) }.getOrDefault(false)
                if (!parsed) continue
                var allApplied = true
                for (san in snapshot.moves) {
                    if (!fresh.applySan(san)) {
                        allApplied = false
                        break
                    }
                }
                if (allApplied) return fresh.snapshot
            }
        }
        return parseBroadcastBoard(snapshot.fen)
    }

    private fun buildBroadcastSnapshot(): BroadcastSnapshot {
        val streamId = broadcastManager.streamInfo?.streamId
            ?: _ui.value.broadcastStreamId.orEmpty()
        val clockState = if (this::clock.isInitialized) clock.state.value else null
        return BroadcastSnapshot(
            streamId = streamId,
            fen = engine.toFEN(),
            moves = moveHistory.toList(),
            whiteName = broadcastWhiteName(),
            blackName = broadcastBlackName(),
            whiteMs = clockState?.whiteMs ?: _ui.value.lobby.timeMs,
            blackMs = clockState?.blackMs ?: _ui.value.lobby.timeMs,
            sideToMove = if (clockState?.sideToMove == Color.BLACK) "black" else "white",
            paused = clockState?.paused ?: _ui.value.paused,
            ply = moveHistory.size,
            gameMode = broadcastGameMode(),
            ts = System.currentTimeMillis()
        )
    }

    private fun publishBroadcastSnapshot() {
        if (!this::broadcastManager.isInitialized) return
        if (broadcastManager.state.value !is BroadcastState.Live) return
        runCatching { broadcastManager.publishSnapshot(buildBroadcastSnapshot()) }
    }

    private fun publishBroadcastMove(
        ply: Int,
        from: Int,
        to: Int,
        promotion: String,
        san: String,
        uci: String,
        fen: String
    ) {
        if (!this::broadcastManager.isInitialized) return
        if (broadcastManager.state.value !is BroadcastState.Live) return
        runCatching {
            broadcastManager.publishMove(
                ply = ply,
                from = from,
                to = to,
                promotion = promotion,
                san = san,
                uci = uci,
                fen = fen
            )
        }
    }

    private fun publishBroadcastClock(clockState: ClockState) {
        if (!this::broadcastManager.isInitialized) return
        if (broadcastManager.state.value !is BroadcastState.Live) return
        val now = System.currentTimeMillis()
        if (now - lastBroadcastClockSentAt < 1_000L) return
        lastBroadcastClockSentAt = now
        runCatching {
            broadcastManager.publishClock(
                whiteMs = clockState.whiteMs,
                blackMs = clockState.blackMs,
                sideToMove = if (clockState.sideToMove == Color.BLACK) "black" else "white",
                paused = clockState.paused
            )
        }
    }

    private fun publishBroadcastEnd(end: GameEnd) {
        if (!this::broadcastManager.isInitialized) return
        if (broadcastManager.state.value !is BroadcastState.Live) return
        val result = when (end.winner) {
            Color.WHITE -> "white"
            Color.BLACK -> "black"
            null -> "draw"
        }
        runCatching {
            broadcastManager.publishEnd(
                result = result,
                reason = end.reason.name,
                finalFen = engine.toFEN(),
                pgn = buildBroadcastPgn(result)
            )
        }
        // El relay entrega el último mensaje antes del cierre WebSocket.
        viewModelScope.launch {
            delay(1_200L)
            if (broadcastManager.state.value is BroadcastState.Live) {
                stopBroadcast("Partida finalizada")
            }
        }
    }

    private fun buildBroadcastPgn(result: String): String {
        val pgnResult = when (result) {
            "white" -> "1-0"
            "black" -> "0-1"
            else -> "1/2-1/2"
        }
        val moves = buildList {
            moveHistory.forEachIndexed { index, san ->
                if (index % 2 == 0) add("${index / 2 + 1}.")
                add(san)
            }
        }.joinToString(" ")
        return buildString {
            appendLine("[Event \"B-Chess\"]")
            appendLine("[White \"${broadcastWhiteName()}\"]")
            appendLine("[Black \"${broadcastBlackName()}\"]")
            appendLine("[Result \"$pgnResult\"]")
            appendLine()
            appendLine(moves)
            appendLine(pgnResult)
        }
    }

    private fun broadcastWhiteName(): String =
        if (_ui.value.localColor == Color.WHITE) localName else remoteName.ifBlank { "Rival" }

    private fun broadcastBlackName(): String =
        if (_ui.value.localColor == Color.WHITE) remoteName.ifBlank { "Rival" } else localName

    private fun broadcastGameMode(): String = when (networkMode) {
        NetworkMode.BT -> "bt"
        NetworkMode.INTERNET -> "p2p"
        NetworkMode.TCP -> "lan"
    }

    private fun generateBroadcastStreamId(): String =
        java.util.UUID.randomUUID().toString().replace("-", "").take(8).uppercase()

    /** Oculta el diálogo de fin de partida para ver el tablero con la partida jugada. */
    fun dismissEndDialog() {
        _showGameEndDialog.value = false
    }

    /** Vuelve a mostrar el diálogo de fin de partida. */
    fun showEndDialog() {
        _showGameEndDialog.value = true
    }

    /** Selecciona el transporte de red para la próxima partida. */
    fun setNetworkMode(mode: NetworkMode) {
        networkMode = mode
    }

    /** Flags por transporte para no apagar el estado conectado de uno por culpa de otro. */
    private var btConnected = false
    private var internetConnected = false
    private var tcpConnected = false

    private fun applyConnected() {
        val connected = btConnected || internetConnected || tcpConnected
        _ui.value = _ui.value.copy(connected = connected,
            lobby = _ui.value.lobby.copy(connected = connected))
        if (!connected) _remoteProfile.value = null
    }

    private fun netSend(message: BtMessage) {
        when (networkMode) {
            NetworkMode.BT -> bluetooth.send(message)
            NetworkMode.INTERNET -> internet.sendMessage(message)
            NetworkMode.TCP -> tcp.sendMessage(message)
        }
    }
    private fun observeBluetooth() {
        viewModelScope.launch {
            bluetooth.incoming.collect { msg ->
                try { handleIncoming(msg) } catch (e: Exception) { /* never crash */ }
            }
        }
        viewModelScope.launch {
            bluetooth.state.collect { st ->
                val wasConnected = btConnected
                btConnected = st == BtState.CONNECTED
                // Si el rival se desconecta durante una partida, pausa y guarda
                if (wasConnected && st == BtState.DISCONNECTED) {
                    handleUnexpectedDisconnect()
                }
                applyConnected()
            }
        }
        viewModelScope.launch {
            clock.state.collect { cs ->
                _ui.value = _ui.value.copy(clock = cs)
                publishBroadcastClock(cs)
            }
        }
    }

    private fun observeInternet() {
        viewModelScope.launch {
            internet.incoming.collect { msg ->
                try { handleIncoming(msg) } catch (e: Exception) { /* never crash */ }
            }
        }
        viewModelScope.launch {
            internet.state.collect { st ->
                val wasConnected = internetConnected
                internetConnected = st == BtState.CONNECTED
                if (wasConnected && st == BtState.DISCONNECTED) {
                    handleUnexpectedDisconnect()
                }
                applyConnected()
            }
        }
    }

    // ================= Persistencia local de partida (pausa/reconexión) =================

    /** Guarda el estado de la partida en SharedPreferences para poder reanudarla. */
    private fun saveGameStateLocally() {
        if (!_ui.value.lobby.gameStarted || _ui.value.gameEnd != null) return
        try {
            val cs = clock.state.value
            savedGamePrefs.edit()
                .putString("fen", engine.toFEN())
                .putString("moves", org.json.JSONArray(moveHistory).toString())
                .putString("uci", org.json.JSONArray(uciHistory).toString())
                .putString("clocks", org.json.JSONArray(moveClockHistory).toString())
                .putLong("whiteMs", cs.whiteMs)
                .putLong("blackMs", cs.blackMs)
                .putBoolean("whiteToMove", cs.sideToMove == Color.WHITE)
                .putString("localColor", if (_ui.value.localColor == Color.WHITE) "white" else "black")
                .putString("localName", localName)
                .putString("remoteName", remoteName)
                .putString("lastLocalColor", if (lastLocalColor == Color.WHITE) "white" else "black")
                .putBoolean("isHost", isHost)
                .putLong("timeMs", _ui.value.lobby.timeMs)
                .putLong("incrementMs", _ui.value.lobby.incrementMs)
                .putBoolean("saved", true)
                .apply()
        } catch (e: Exception) {
            Log_w("saveGameState", e)
        }
    }

    /** Restaura la partida guardada localmente. Devuelve true si había algo que reanudar. */
    fun resumeSavedGame(): Boolean {
        val fen = savedGamePrefs.getString("fen", null) ?: return false
        return try {
            engine.parseFEN(fen)
            // Aviso al usuario: su partida fue reanudada y continúa exactamente donde la dejó
            viewModelScope.launch {
                Toast.makeText(appContext, "¡Partida reanudada! Continúa donde la dejaste.", Toast.LENGTH_LONG).show()
            }
            val moves = org.json.JSONArray(savedGamePrefs.getString("moves", "[]"))
            moveHistory = (0 until moves.length()).map { moves.getString(it) }.toMutableList()
            uciHistory = (0 until moves.length()).map { moves.getString(it) }.toMutableList()
            val lastColor = if (savedGamePrefs.getString("localColor", "white") == "white") Color.WHITE else Color.BLACK
            this.isHost = savedGamePrefs.getBoolean("isHost", false)
            lastLocalColor = lastColor
            val whiteMs = savedGamePrefs.getLong("whiteMs", 300_000)
            val blackMs = savedGamePrefs.getLong("blackMs", 300_000)
            val whiteToMove = savedGamePrefs.getBoolean("whiteToMove", true)
            clock.restore(whiteMs, blackMs, whiteToMove)
            clock.isHost = this.isHost || networkMode == NetworkMode.TCP
            _ui.value = _ui.value.copy(
                snapshot = engine.snapshot,
                localColor = lastColor,
                remoteColor = lastColor.opposite(),
                isLocalTurn = engine.sideToMove() == lastColor,
                inCheck = engine.isInCheck(engine.sideToMove()),
                lobby = _ui.value.lobby.copy(
                    gameStarted = true,
                    connected = true,
                    isHost = this.isHost,
                    timeMs = savedGamePrefs.getLong("timeMs", 300_000),
                    incrementMs = savedGamePrefs.getLong("incrementMs", 0)
                ),
                pendingReconnect = false,
                savedGameState = null,
                resumable = false,
                paused = false,
                disconnectedSide = null
            )
            if (engine.sideToMove() == lastColor && prefs.vibrateOnMyTurn) sound.vibrateMyTurn()
            clock.start()
            true
        } catch (e: Exception) {
            Log_w("resumeSavedGame", e)
            false
        }
    }

    /** Borra el estado local guardado. */
    /** Al desconectarse durante una partida, pausa y guarda el estado local (solo desconexión accidental). */
    private fun pauseGameOnDisconnect(hostDisconnect: Boolean = false) {
        if (intentionalDisconnect) {
            // Salir/manual: desconexión total, sin reanudar
            resetForNewSession()
            return
        }
        if (!_ui.value.lobby.gameStarted || _ui.value.gameEnd != null) {
            _ui.value = _ui.value.copy(
                lobby = _ui.value.lobby.copy(connected = false, gameStarted = false),
                disconnectedSide = "remote",
                pendingReconnect = false,
                disconnectNotice = "${_ui.value.remoteName.ifBlank { "El rival" }} se desconectó"
            )
            return
        }
        saveGameStateLocally()
        clock.stop()
        cancelPremovesOnCheck()
        _ui.value = _ui.value.copy(
            paused = true,
            disconnectedSide = "remote",
            pendingReconnect = true,
            resumable = true,
            savedGameState = savedGamePrefs.getString("fen", null),
            lobby = _ui.value.lobby.copy(connected = false)
        )
    }

    /** Desconexión no intencional: pausa la partida o avisa si solo había conexión de sala. */
    private fun handleUnexpectedDisconnect() {
        if (intentionalDisconnect) return
        if (_ui.value.lobby.gameStarted && _ui.value.gameEnd == null) {
            pauseGameOnDisconnect()
        } else {
            _ui.value = _ui.value.copy(
                lobby = _ui.value.lobby.copy(connected = false, gameStarted = false),
                disconnectedSide = "remote",
                pendingReconnect = false,
                disconnectNotice = "${_ui.value.remoteName.ifBlank { "El rival" }} se desconectó"
            )
        }
    }

    /** El rival pulsó «Finalizar conexión»: cerrar la sesión y avisar con un cartel. */
    private fun handlePeerFinished(byName: String) {
        intentionalDisconnect = true
        try { bluetooth.disconnect() } catch (_: Exception) {}
        try { internet.disconnect() } catch (_: Exception) {}
        try { tcp.disconnect() } catch (_: Exception) {}
        try { clock.stop() } catch (_: Exception) {}
        clearSavedGame()
        resetForNewSession()
        // Mantener el flag para ignorar callbacks tardíos de los canales ya cerrados;
        // se restablece al iniciar una nueva sesión.
        intentionalDisconnect = true
        _ui.value = _ui.value.copy(
            disconnectNotice = "${byName.ifBlank { "El rival" }} ha finalizado la conexión"
        )
    }

    /** Cierra el cartel de desconexión. */
    fun clearDisconnectNotice() {
        _ui.value = _ui.value.copy(disconnectNotice = null)
    }

    fun clearSavedGame() {
        savedGamePrefs.edit().clear().apply()
    }

    private fun observeTcp() {
        viewModelScope.launch {
            tcp.incoming.collect { msg ->
                try { handleIncoming(msg) } catch (e: Exception) { /* never crash */ }
            }
        }
        viewModelScope.launch {
            tcp.state.collect { st ->
                val wasConnected = tcpConnected
                tcpConnected = st == BtState.CONNECTED
                if (wasConnected && st == BtState.DISCONNECTED) {
                    handleUnexpectedDisconnect()
                }
                applyConnected()
            }
        }
    }

    // ---------- Lobby / setup ----------
    fun setLocalName(name: String) {
        localName = name.trim().ifBlank { (100000 + java.util.Random().nextInt(900000)).toString() }.take(20)
        _ui.value = _ui.value.copy(localName = localName, lobby = _ui.value.lobby.copy(localName = localName))
        bluetooth.updateHostName(localName)
    }

    fun setIsHost(host: Boolean) {
        isHost = host
        if (isHost) colorChosen = false
        // En TCP el PC no manda sincronizaciones de reloj: el móvil siempre
        // corre su reloj en local (como una partida PC↔PC).
        val localClock = host || networkMode == NetworkMode.TCP
        if (this::clock.isInitialized) clock.isHost = localClock
        _ui.value = _ui.value.copy(lobby = _ui.value.lobby.copy(isHost = host, colorRandom = true),
            localColor = if (host) Color.WHITE else Color.BLACK,
            remoteColor = if (host) Color.BLACK else Color.WHITE)
    }

    fun setTimeControl(timeMs: Long, incrementMs: Long) {
        if (!isHost) return
        _ui.value = _ui.value.copy(lobby = _ui.value.lobby.copy(timeMs = timeMs, incrementMs = incrementMs))
    }

    /** Solo el host elige el lado para ambos jugadores; el invitado refleja la elección. */
    fun setLocalColor(color: Color) {
        if (!isHost) return
        colorChosen = true
        _ui.value = _ui.value.copy(
            localColor = color,
            remoteColor = color.opposite(),
            lobby = _ui.value.lobby.copy(localColor = color, remoteColor = color.opposite(), colorRandom = false)
        )
        sendLobbyConfig()
    }

    /** Modo "color aleatorio": se decide al pulsar Comenzar (sólo host). */
    fun setRandomColor() {
        if (!isHost) return
        colorChosen = false
        _ui.value = _ui.value.copy(lobby = _ui.value.lobby.copy(colorRandom = true))
        sendLobbyConfig()
    }

    fun sendHello() {
        val color = if (isHost) "white" else "black"
        netSend(HelloMessage(localName, isHost, color))
    }

    /** Envía el perfil propio por SPP respetando la privacidad (foto / historial / PGN). */
    fun sendProfile() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val records = GameHistoryStore.load(appContext)
                var wins = 0; var draws = 0; var losses = 0
                records.forEach { r -> when (r.localWon) { true -> wins++; false -> losses++; null -> draws++ } }
                val gamesJson = if (prefs.privacy.shareHistory) buildHistoryJson(records, prefs.privacy.sharePgn) else "[]"
                val photo = if (prefs.privacy.sharePhoto) downscaledPhotoBase64(prefs.profilePhotoBase64) else ""
                val color = if (_ui.value.lobby.colorRandom) "random" else MessageParser.stringFromColor(_ui.value.lobby.localColor)
                val bio = prefs.profileBio.take(160)
                val profile = ProfileMessage(localName, color, photo, records.size, wins, draws, losses, gamesJson, bio)
                // Nunca desbordes el límite del canal (64 KB): si el historial con PGN no cabe,
                // reenvía solo estadísticas y foto para que el rival siempre reciba el perfil.
                netSend(if (profile.toJsonLine().length <= 60000) profile
                        else ProfileMessage(localName, color, photo, records.size, wins, draws, losses, "[]", bio))
            } catch (_: Exception) { }
        }
    }

    /** JSON con el historial (máx 30 partidas). PGN incluida sólo si sharePgn. */
    private fun buildHistoryJson(records: List<GameRecord>, sharePgn: Boolean): String {
    val arr = JSONArray()
    for (r in records.take(30)) {
        val o = JSONObject()
        o.put("d", r.dateMs)
        o.put("res", r.result)
        r.localWon?.let { o.put("lw", it) }
        o.put("n", r.movesSan.size)
        o.put("t", r.timeLabel)
        o.put("me", r.playerName)
        o.put("opp", r.opponent)
        o.put("white", r.localColorWhite)
        if (sharePgn) {
            o.put("san", JSONArray(r.movesSan))
            o.put("uci", JSONArray(r.uciMoves))
            o.put("pgn", r.pgn)
        }
        arr.put(o)
        if (arr.toString().length > 15_000) {
            arr.remove(arr.length() - 1)
            break
        }
    }
    return arr.toString()
    }

    /** Reduce la foto de perfil a <=128px JPEG para que quepa por SPP. */
    private fun downscaledPhotoBase64(b64: String): String {
        if (b64.isBlank()) return ""
        return try {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return ""
            val maxDim = 128
            val scale = maxDim.toFloat() / maxOf(bmp.width, bmp.height).coerceAtLeast(1)
            val small = if (scale < 1f) {
                Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true)
            } else bmp
            val out = java.io.ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.JPEG, 55, out)
            "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) { "" }
    }

    private fun parseRemoteGames(json: String): List<RemoteGame> {
        return try {
            val arr = JSONArray(json)
            val out = mutableListOf<RemoteGame>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(RemoteGame(
                    dateMs = o.optLong("d", 0L),
                    result = o.optString("res", "1/2-1/2"),
                    won = if (o.has("lw")) o.optBoolean("lw") else null,
                    moves = o.optInt("n", 0),
                    timeLabel = o.optString("t", ""),
                    playerName = o.optString("me", ""),
                    opponent = o.optString("opp", ""),
                    localColorWhite = o.optBoolean("white", true),
                    movesSan = jsonStringList(o.optJSONArray("san")),
                    uciMoves = jsonStringList(o.optJSONArray("uci")),
                    pgn = o.optString("pgn", "")
                ))
            }
            out
        } catch (_: Exception) { emptyList() }
    }

    private fun jsonStringList(array: JSONArray?): List<String> =
        array?.let { values -> (0 until values.length()).mapNotNull { index -> values.optString(index).takeIf { it.isNotBlank() } } }
            ?: emptyList()

    private fun handleProfileMessage(msg: ProfileMessage) {
        // Almacenar la foto en shared preferences de forma silenciosa.
        // No actualicemos _remoteProfile cada segundo: la UI debe leer la foto
        // desde preferences al iniciar la app y solo cambiar cuando se guarde una nueva.
        prefs.setProfilePhotoBase64(msg.photoBase64.ifBlank { "" })
        // No actualicemos _remoteProfile.value aquí para evitar parpadeos cada segundo.
    }

    fun sendLobbyConfig() {
        if (!isHost) return
        val lobby = _ui.value.lobby
        netSend(LobbyConfigMessage(
            hostName = localName,
            guestName = lobby.remoteName.ifBlank { "---" },
            timeMs = lobby.timeMs,
            incrementMs = lobby.incrementMs,
            hostColor = MessageParser.stringFromColor(lobby.localColor)
        ))
    }

    fun startGameAsHost() {
        if (!isHost) return
        if (_ui.value.isStartingGame) return // evita clicks múltiples
        if (!_ui.value.connected) {
            showError("Conecta con el rival antes de comenzar")
            return
        }
        // Solo marcar que se está iniciando la partida, no borrar el juego guardado
        // Esto permite reanudar partidas anteriores cuando el invitado se reconecta
        _ui.value = _ui.value.copy(isStartingGame = true, lobby = _ui.value.lobby.copy(gameStarted = true))
        try {
            if (!colorChosen) {
                val randomColor = randomSide()
                _ui.value = _ui.value.copy(
                    localColor = randomColor,
                    remoteColor = randomColor.opposite(),
                    lobby = _ui.value.lobby.copy(localColor = randomColor, remoteColor = randomColor.opposite())
                )
            }
            val lobby = _ui.value.lobby
            startGameInternal(lobby.localColor, lobby.timeMs, lobby.incrementMs)
        } finally {
            _ui.value = _ui.value.copy(isStartingGame = false)
        }
    }

    /** Nueva partida tras terminar: "same" (mismo color y tiempo), "random" o "tournament". */
    fun requestNewGame(mode: String) {
        val lobby = _ui.value.lobby
        if (isHost && _ui.value.isStartingGame) return // evita clicks múltiples
        // Si el torneo ya había terminado y se inicia una partida suelta,
        // se limpia su estado para que no siga mostrándose el cuadro de fin de torneo.
        if (mode != "tournament" && _ui.value.tournament.finished) {
            _ui.value = _ui.value.copy(tournament = TournamentState())
            tournamentSessionId = null
        }
        when (mode) {
            "same" -> if (isHost) startGameInternal(lastLocalColor, lobby.timeMs, lobby.incrementMs)
                      else netSend(RematchMessage("same", localName))
            "random" -> if (isHost) startGameInternal(randomSide(), lobby.timeMs, lobby.incrementMs)
                        else netSend(RematchMessage("random", localName))
            "tournament" -> if (isHost) advanceTournament() else netSend(RematchMessage("tournament", localName))
        }
    }

    /** Vuelve a la sala conservando la conexión Bluetooth. */
    fun backToRoom() {
        clock.stop()
        clearSavedGame()
        intentionalDisconnect = false
        _ui.value = _ui.value.copy(
            gameEnd = null, paused = false, promotionPending = null, countdown = null,
            inCheck = false, checkKing = null, selection = BoardSelection(null),
            lobby = _ui.value.lobby.copy(gameStarted = false),
            premoves = emptyList(),
            pendingReconnect = false, resumable = false, savedGameState = null,
            disconnectedSide = null
        )
    }

    private fun randomSide(): Color = if (kotlin.random.Random.nextBoolean()) Color.WHITE else Color.BLACK

    /** El anfitrión crea un torneo: N partidas seguidas con colores alternos. */
    fun startTournament(games: Int, timeMs: Long, incMs: Long) {
        if (!isHost) return
        if (_ui.value.isStartingGame) return // evita clicks múltiples
        if (_ui.value.remoteName.isBlank() || !_ui.value.connected) {
            showError("Conecta con el rival antes de crear el torneo")
            return
        }
        _ui.value = _ui.value.copy(isStartingGame = true)
        tournamentSessionId = java.util.UUID.randomUUID().toString()
        try {
            val hostWhite = if (colorChosen) _ui.value.localColor == Color.WHITE else kotlin.random.Random.nextBoolean()
            _ui.value = _ui.value.copy(
                tournament = TournamentState(
                    config = TournamentConfig(games, timeMs, incMs),
                    localColorWhite = hostWhite,
                    active = true
                )
            )
            netSend(TournamentStartMessage(games, timeMs, incMs, hostWhite))
            startGameInternal(if (hostWhite) Color.WHITE else Color.BLACK, timeMs, incMs)
        } finally {
            _ui.value = _ui.value.copy(isStartingGame = false)
        }
    }

    /** Siguiente partida del torneo: los colores se alternan. */
    private fun advanceTournament() {
        val t = _ui.value.tournament
        if (!t.active || t.finished) return
        val nextWhite = !t.localColorWhite
        _ui.value = _ui.value.copy(tournament = t.copy(localColorWhite = nextWhite))
        startGameInternal(if (nextWhite) Color.WHITE else Color.BLACK, t.config.timeMs, t.config.incrementMs)
    }

    private fun onTournamentStarted(msg: TournamentStartMessage) {
        // El invitado también necesita un identificador local del torneo para agrupar sus partidas.
        if (tournamentSessionId == null) tournamentSessionId = java.util.UUID.randomUUID().toString()
        _ui.value = _ui.value.copy(
            tournament = TournamentState(
                config = TournamentConfig(msg.games, msg.timeMs, msg.incrementMs),
                localColorWhite = !msg.hostColorWhite,
                active = true
            )
        )
    }

    /** Acumula el resultado en el torneo en curso y guarda el historial al terminar. */
    private fun recordTournamentResult(end: GameEnd) {
        val t = _ui.value.tournament
        if (!t.active) return
        val localWon = end.winner?.let { it == _ui.value.localColor }
        val nt = when (localWon) {
            true -> t.copy(localWins = t.localWins + 1, played = t.played + 1)
            false -> t.copy(remoteWins = t.remoteWins + 1, played = t.played + 1)
            null -> t.copy(draws = t.draws + 1, played = t.played + 1)
        }
        _ui.value = _ui.value.copy(tournament = nt, sessionGames = _ui.value.sessionGames + 1)
        if (nt.finished) {
            try {
                TournamentStore.append(appContext, TournamentRecord(
                    id = java.util.UUID.randomUUID().toString(),
                    dateMs = System.currentTimeMillis(),
                    opponent = remoteName.ifBlank { "Rival" },
                    games = nt.totalGames,
                    localWins = nt.localWins,
                    remoteWins = nt.remoteWins,
                    draws = nt.draws,
                    timeLabel = if (nt.config.timeMs == 0L) "Ilimitado"
                                else "${nt.config.timeMs / 60000} + ${nt.config.incrementMs / 1000}",
                    gameResults = emptyList()
                ))
            } catch (_: Exception) { }
            _ui.value = _ui.value.copy(tournament = nt.copy(active = false))
            // El torneo terminó: el siguiente torneo tendrá su propio identificador.
            tournamentSessionId = null
        }
    }

    private fun startGameInternal(myColor: Color, timeMs: Long, incMs: Long) {
        // Reenvía el perfil al arrancar: garantiza que el rival reciba nombre y foto en la partida
        intentionalDisconnect = false
        clearSavedGame()
        if (networkMode != NetworkMode.TCP) { sendHello(); sendProfile() }
        lastLocalColor = myColor
        engine.reset()
        moveHistory.clear()
        uciHistory.clear()
        moveClockHistory.clear()
        val fen = engine.toFEN()
        clock.configure(timeMs, incMs)
        _ui.value = _ui.value.copy(
            snapshot = engine.snapshot,
            localColor = myColor, remoteColor = myColor.opposite(),
            isLocalTurn = myColor == Color.WHITE, gameEnd = null, paused = false,
            promotionPending = null, countdown = null,
            inCheck = false, checkKing = null, selection = BoardSelection(null),
            history = emptyList(),
            lobby = _ui.value.lobby.copy(
                gameStarted = true, connected = true,
                localColor = myColor, remoteColor = myColor.opposite(),
                timeMs = timeMs, incrementMs = incMs,
                colorRandom = false,
                isHost = _ui.value.lobby.isHost // preserve host role
            ),
            premoves = emptyList()
        )
        publishBroadcastSnapshot()
        if (isHost) {
            netSend(StartGameMessage(fen, timeMs, incMs,
                MessageParser.stringFromColor(myColor),
                hostName = localName, guestName = _ui.value.remoteName.ifBlank { "Rival" },
                hostTimestamp = System.currentTimeMillis()))
        }
        launchCountdown()
    }

    private fun onGameStartedAsGuest(msg: StartGameMessage) {
        // Reenvía el perfil al recibir el inicio: garantiza que el anfitrión reciba nombre y foto
        if (networkMode != NetworkMode.TCP) { sendHello(); sendProfile() }
        engine.parseFEN(msg.startFen)
        moveHistory.clear()
        uciHistory.clear()
        moveClockHistory.clear()
        val hostColor = MessageParser.colorFromString(msg.hostColor)
        val local = hostColor.opposite()
        lastLocalColor = local
        clock.configure(msg.timeMs, msg.incrementMs)
        _ui.value = _ui.value.copy(
            snapshot = engine.snapshot,
            localColor = local, remoteColor = hostColor,
            localName = localName, remoteName = msg.hostName.ifBlank { "Anfitrión" },
            isLocalTurn = local == Color.WHITE,
            lobby = _ui.value.lobby.copy(
                gameStarted = true,
                connected = true,
                timeMs = msg.timeMs,
                incrementMs = msg.incrementMs,
                isHost = false
            ),
            gameEnd = null, paused = false, countdown = null, promotionPending = null,
            inCheck = false, checkKing = null, selection = BoardSelection(null),
            history = emptyList()
        )
        publishBroadcastSnapshot()
        launchCountdown()
    }

    /** Cuenta 3-2-1 visible en ambos móviles; el reloj arranca al terminar. */
    private fun launchCountdown() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(countdown = 3)
            for (n in 3 downTo 1) {
                _ui.value = _ui.value.copy(countdown = n)
                sound.play(when (n) { 3 -> SoundType.COUNTDOWN3; 2 -> SoundType.COUNTDOWN2; else -> SoundType.COUNTDOWN1 })
                delay(1000)
            }
            _ui.value = _ui.value.copy(countdown = null)
            clock.start()
            // El anfitrión sincroniza el reloj al arrancar para que ambos empiecen igual
            if (isHost) {
                val c = clock.state.value
                netSend(ClockSyncMessage(c.whiteMs, c.blackMs, "white", System.currentTimeMillis(), false))
            }
        }
    }

    // ---------- Moves ----------
    fun togglePremoveMode() {
        val next = !_ui.value.premoveMode
        _ui.value = _ui.value.copy(premoveMode = next)
        // El estado es global: se persiste para que Ajustes y el botón en
        // partida compartan siempre el mismo valor.
        prefs.setPremoveEnabled(next)
    }

    /** Limpia la selección y los premueves encolados (clic fuera del tablero). */
    fun clearSelection() {
        _ui.value = _ui.value.copy(selection = BoardSelection(null), premoves = emptyList())
    }

    /** Cancela los premueves encolados (p. ej., al quedar en jaque). */
    fun cancelPremovesOnCheck() {
        // No borrar en ciego: un premove puede resolver el jaque.
        // Solo se descarta si el primero ya no tiene sentido.
        val list = _ui.value.premoves
        if (list.isEmpty()) return
        val from = list.first().first
        val piece = engine.pieceAt(from)
        android.util.Log.d("BCHESS_DEBUG", "GM.limpiezaPreMove cola=$list from=$from piece=$piece legales=${if (piece != null && piece.color == _ui.value.localColor) engine.legalMovesFor(_ui.value.localColor, from).size else -1}")
        if (piece == null || piece.color != _ui.value.localColor || engine.legalMovesFor(_ui.value.localColor, from).isEmpty()) {
            _ui.value = _ui.value.copy(premoves = emptyList())
        }
    }

    fun onSquareTap(sq: Int) {
        if (_ui.value.gameEnd != null || _ui.value.paused) { showError("Partida en pausa o terminada"); return }
        if (_ui.value.countdown != null) return // cuenta regresiva activa · no tocar
        if (_ui.value.promotionPending != null) return
        val sel = _ui.value.selection
        val premoveMode = _ui.value.premoveMode || !isMyTurn()
        android.util.Log.d(
            "BCHESS_DEBUG",
            "GM.onSquareTap sq=$sq myTurn=${isMyTurn()} premoveMode=$premoveMode selFrom=${sel.from} " +
                "targets=${sel.legalTargets} premoves=${_ui.value.premoves} local=${_ui.value.localColor}"
        )
        // Si es mi turno y el modo premove está desactivado, selecciono/muevo normalmente;
        // en modo premove todo tap encola como premove.
        if (!premoveMode) {
            val piece = engine.pieceAt(sq)
            if (piece != null && piece.color == _ui.value.localColor) {
                val targets = engine.legalMovesFrom(sq).map { it.to }.distinct()
                _ui.value = _ui.value.copy(selection = sel.copy(from = sq, legalTargets = targets, errorSquare = null))
                return
            }
            // Carrera turno/rival: la selección pudo calcularse durante el turno
            // rival; se recalculan los destinos con el estado actual antes de mover.
            if (sel.from != null && engine.legalMovesFrom(sel.from!!).map { it.to }.contains(sq)) {
                attemptMove(sel.from!!, sq)
                executePremoveIfAny()
                return
            }
            if (sel.from != null) {
                android.util.Log.d("BCHESS_DEBUG", "GM → Movimiento ilegal sq=$sq from=${sel.from} targets=${sel.legalTargets} myTurn=${isMyTurn()}")
                _ui.value = _ui.value.copy(
                    selection = sel.copy(from = null, legalTargets = emptyList(), errorSquare = sq),
                    lastError = "Movimiento ilegal"
                )
                sound.play(SoundType.ILLEGAL)
                viewModelScope.launch { delay(900); _ui.value = _ui.value.copy(selection = _ui.value.selection.copy(errorSquare = null), lastError = null) }
            } else if (piece != null && piece.color != _ui.value.localColor) {
                _ui.value = _ui.value.copy(selection = sel.copy(errorSquare = sq))
                sound.play(SoundType.ILLEGAL)
                viewModelScope.launch { delay(700); _ui.value = _ui.value.copy(selection = _ui.value.selection.copy(errorSquare = null)) }
            }
            return
        }
        // MODO PREMOVE: selecciona pieza para premove (también en tu turno).
        // Tras encolar, la selección se limpia para poder encadenar muchos premoves seguidos.
        // NOTA: premoveMovesFor (PATRON) porque fuera de nuestro turno legalMovesFrom
        // devolvería vacío y legalMovesFor (legalidad completa AHORA) rechazaba
        // premoves que solo serán legales tras la jugada rival (clavadas, dobles
        // tapados, encimar). La legalidad completa se valida al ejecutar.
        val piece = engine.pieceAt(sq)
        if (piece != null && piece.color == _ui.value.localColor) {
            val targets = engine.premoveMovesFor(_ui.value.localColor, sq).map { it.to }.distinct()
            _ui.value = _ui.value.copy(selection = sel.copy(from = sq, legalTargets = targets, errorSquare = null))
            return
        }
        // Si hay selección y tocas un objetivo válido, encola premove (pieza -> casilla)
        if (sel.from != null && sel.legalTargets.contains(sq)) {
            _ui.value = _ui.value.copy(
                premoves = _ui.value.premoves + (sel.from to sq),
                selection = sel.copy(from = null, legalTargets = emptyList(), errorSquare = null)
            )
            sound.play(SoundType.CLICK)
            // Si ya es mi turno, el premove se ejecuta al instante; si no, espera al rival.
            executePremoveIfAny()
            return
        }
        if (sel.from != null) {
            _ui.value = _ui.value.copy(selection = sel.copy(from = null, legalTargets = emptyList(), errorSquare = sq))
        }
    }

    private fun executePremoveIfAny() {
        // Bucle (no recursión) para soportar muchos premoves encolados sin agotar la pila.
        while (_ui.value.premoves.isNotEmpty() && isMyTurn() && _ui.value.gameEnd == null && _ui.value.promotionPending == null) {
            val (from, to) = _ui.value.premoves.first()
            val piece = engine.pieceAt(from)
            val legal = if (piece != null && piece.color == _ui.value.localColor) {
                engine.legalMovesFor(_ui.value.localColor, from)
            } else emptyList()
            val move = legal.firstOrNull { it.to == to }
            if (move == null) {
                // Primer premove ilegal en la posición actual.
                // Modo parcial: se descarta solo ESTE premove y sigue la cola.
                // Modo clásico (defecto): se descarta la cola entera.
                android.util.Log.d("BCHESS_DEBUG", "GM.executePremove → ILEGAL from=$from to=$to legales=${legal.map { it.to }} parcial=${prefs.premoveCancelPartial}")
                if (prefs.premoveCancelPartial) {
                    _ui.value = _ui.value.copy(premoves = _ui.value.premoves.drop(1))
                    continue
                }
                _ui.value = _ui.value.copy(premoves = emptyList())
                return
            }
            _ui.value = _ui.value.copy(premoves = _ui.value.premoves.drop(1))
            val promo = if (move.promotion != null) PieceType.QUEEN else null
            attemptMove(from, to, promo)
        }
    }

    private fun isMyTurn(): Boolean = engine.sideToMove() == _ui.value.localColor

    private fun attemptMove(from: Int, to: Int, promotion: PieceType? = null) {
        val validation = engine.validateMove(from, to, promotion)
        android.util.Log.d("BCHESS_DEBUG", "GM.attemptMove $from→$to promo=$promotion validation=$validation myTurn=${isMyTurn()}")
        if (validation != MoveValidation.OK) {
            when (validation) {
                MoveValidation.NO_PIECE -> showError("No hay pieza ahí")
                MoveValidation.WRONG_COLOR -> showError("No es tu pieza")
                else -> {
                    _ui.value = _ui.value.copy(lastError = "Movimiento ilegal", selection = _ui.value.selection.copy(errorSquare = to))
                    sound.play(SoundType.ILLEGAL)
                    viewModelScope.launch { delay(900); _ui.value = _ui.value.copy(selection = _ui.value.selection.copy(errorSquare = null, from = null, legalTargets = emptyList()), lastError = null) }
                }
            }
            return
        }
        // Promotion needs UI choice if pawn reaching last rank
        val piece = engine.pieceAt(from)
        val isWhitePromotion = piece?.type == PieceType.PAWN && piece.color == Color.WHITE && to / 8 == 7
        val isBlackPromotion = piece?.type == PieceType.PAWN && piece.color == Color.BLACK && to / 8 == 0
        if ((isWhitePromotion || isBlackPromotion) && promotion == null) {
            _ui.value = _ui.value.copy(promotionPending = Pair(from, to))
            return
        }
        val move = engine.findMove(from, to, promotion) ?: run {
            showError("Error interno al mover")
            return
        }
        val san = engine.toSAN(move)
        val isCapture = move.isCapture
        engine.doMove(move)
        val fenAfter = engine.toFEN()
        moveHistory.add(san)
        val uci = move.uci()
        uciHistory.add(uci)
        // Clock: remaining of the mover AFTER the move (+increment)
        clock.onMovePlayed(_ui.value.localColor)
        runCatching {
            val cs = clock.state.value
            moveClockHistory.add(if (_ui.value.localColor == Color.WHITE) cs.whiteMs else cs.blackMs)
        }
        // Check/mate detection after move
        val inCheck = engine.isInCheck(engine.sideToMove())
        val end = engine.detectEnd()
        _ui.value = _ui.value.copy(
            snapshot = engine.snapshot,
            selection = BoardSelection(null, emptyList(), lastMove = Pair(from, to), checkKingSquare = if (inCheck && checkSignalEnabled) engine.findKing(engine.sideToMove()) else null),
            inCheck = inCheck,
            checkKing = if (inCheck && checkSignalEnabled) engine.findKing(engine.sideToMove()) else null,
            lastMoveSan = san,
            history = moveHistory.toList(),
            lastError = null
        )
        // Sonido de colocación eliminado: solo captura, jaque, movimiento normal.
        if (inCheck) {
            sound.play(SoundType.CHECK)
            if (prefs.vibrateOnCheck) sound.vibrateCheck()
        } else if (isCapture) {
            sound.play(SoundType.CAPTURE)
        } else {
            sound.play(SoundType.MOVE)
        }
        saveGameStateLocally()
        netSend(MoveMessage(from, to, promotion?.name?.take(1) ?: "", san, uci, fenAfter, System.currentTimeMillis()))
        publishBroadcastMove(
            ply = moveHistory.size - 1,
            from = from,
            to = to,
            promotion = promotion?.name?.take(1).orEmpty(),
            san = san,
            uci = uci,
            fen = fenAfter
        )
        if (end != null) {
            _ui.value = _ui.value.copy(gameEnd = end, premoves = emptyList())
            sound.play(SoundType.CHECKMATE)
            netSend(GameEndMessage(
                if (end.winner == null) "draw" else MessageParser.stringFromColor(end.winner),
                end.reason.name, end.message
            ))
            clock.finish()
            saveGameRecord(end)
            recordTournamentResult(end)
            _showGameEndDialog.value = true
        }
    }

    fun confirmPromotion(choice: PieceType) {
        val pending = _ui.value.promotionPending ?: return
        _ui.value = _ui.value.copy(promotionPending = null)
        attemptMove(pending.first, pending.second, choice)
    }
    fun cancelPromotion() { _ui.value = _ui.value.copy(promotionPending = null) }

    private fun showError(msg: String) {
        _ui.value = _ui.value.copy(lastError = msg)
        sound.play(SoundType.ILLEGAL)
        viewModelScope.launch { delay(1500); _ui.value = _ui.value.copy(lastError = null) }
    }

    // ---------- Remote ----------
    private fun handleIncoming(msg: BtMessage) {
        when (msg) {
            is HelloMessage -> {
                remoteName = msg.playerName.ifBlank { "Rival" }
                _ui.value = _ui.value.copy(remoteName = remoteName,
                    lobby = _ui.value.lobby.copy(remoteName = remoteName))
            }
            is LobbyConfigMessage -> {
                val hostColor = MessageParser.colorFromString(msg.hostColor)
                _ui.value = _ui.value.copy(
                    remoteName = msg.hostName.ifBlank { "Anfitrión" },
                    localName = _ui.value.localName,
                    localColor = hostColor.opposite(),
                    remoteColor = hostColor,
                    lobby = _ui.value.lobby.copy(
                        isHost = false,
                        timeMs = msg.timeMs, incrementMs = msg.incrementMs,
                        remoteName = msg.hostName,
                        localColor = hostColor.opposite(),
                        remoteColor = hostColor
                    )
                )
            }
            is StartGameMessage -> onGameStartedAsGuest(msg)
            is MoveMessage -> {
                try {
                    if (msg.from !in 0..63 || msg.to !in 0..63) return
                    val promo = when (msg.promotion) {
                        "Q" -> PieceType.QUEEN; "R" -> PieceType.ROOK; "B" -> PieceType.BISHOP; "N" -> PieceType.KNIGHT
                        else -> null
                    }
                    val move = engine.findMove(msg.from, msg.to, promo)
                    if (move != null) {
                        val san = msg.san.ifBlank { engine.toSAN(move) }
                        engine.doMove(move)
                        moveHistory.add(san)
                        uciHistory.add(msg.uci.ifBlank { move.uci() })
                        clock.onMovePlayed(_ui.value.remoteColor)
                        runCatching {
                            val cs = clock.state.value
                            moveClockHistory.add(if (_ui.value.remoteColor == Color.WHITE) cs.whiteMs else cs.blackMs)
                        }
                        val inCheck = engine.isInCheck(engine.sideToMove())
                        val end = engine.detectEnd()
                        _ui.value = _ui.value.copy(
                            snapshot = engine.snapshot,
                            selection = BoardSelection(null, emptyList(), lastMove = Pair(msg.from, msg.to), checkKingSquare = if (inCheck && checkSignalEnabled) engine.findKing(engine.sideToMove()) else null),
                            inCheck = inCheck, checkKing = if (inCheck && checkSignalEnabled) engine.findKing(engine.sideToMove()) else null,
                            lastMoveSan = san, history = moveHistory.toList()
                        )
                        // Rival pieces NEVER play move/capture sounds here; only check/mate alerts.
                        if (inCheck) {
                            sound.play(SoundType.CHECK)
                            if (prefs.vibrateOnCheck) sound.vibrateCheck()
                        }
                        // Si el rival te pone en jaque, cancela los premueves encolados
                        if (inCheck) cancelPremovesOnCheck()
                        saveGameStateLocally()
                        publishBroadcastMove(
                            ply = moveHistory.size - 1,
                            from = msg.from,
                            to = msg.to,
                            promotion = msg.promotion,
                            san = san,
                            uci = msg.uci.ifBlank { move.uci() },
                            fen = engine.toFEN()
                        )
                        // Tras el movimiento del rival, ahora es nuestro turno
                        if (prefs.vibrateOnMyTurn) sound.vibrateMyTurn()
                        if (end != null) {
                            _ui.value = _ui.value.copy(gameEnd = end, premoves = emptyList())
                            sound.play(SoundType.CHECKMATE)
                            clock.finish()
                            saveGameRecord(end)
                            recordTournamentResult(end)
                            _showGameEndDialog.value = true
                        } else {
                            executePremoveIfAny()
                        }
                    }
                } catch (e: Exception) { Log_w("move", e) }
            }
            is PauseMessage -> {
                _ui.value = _ui.value.copy(paused = msg.paused, pauseBy = msg.byName)
                clock.setPaused(msg.paused)
                sound.play(SoundType.PAUSE)
            }
            is DrawOfferMessage -> {
                pendingDrawOffer = true
                _ui.value = _ui.value.copy(lastError = "${msg.byName} ofrece tablas. Aceptar/Rechazar")
                sound.play(SoundType.CLICK)
            }
            is DrawResponseMessage -> {
                if (msg.accepted) {
                    val end = GameEnd(null, GameEndReason.DRAW_AGREED, "Tablas acordadas")
                    _ui.value = _ui.value.copy(gameEnd = end, premoves = emptyList())
                    sound.play(SoundType.DRAW)
                    clock.finish()
                    saveGameRecord(end)
                    recordTournamentResult(end)
                    _showGameEndDialog.value = true
                } else {
                    showError("${msg.byName} rechaza tablas")
                }
            }
            is ResignMessage -> {
                val winner = MessageParser.colorFromString(msg.loserColor).opposite()
                val end = GameEnd(winner, GameEndReason.RESIGNATION, "${msg.byName} se rinde")
                _ui.value = _ui.value.copy(gameEnd = end, premoves = emptyList())
                sound.play(if (winner == _ui.value.localColor) SoundType.WIN else SoundType.LOSE)
                clock.finish()
                saveGameRecord(end)
                recordTournamentResult(end)
                _showGameEndDialog.value = true
            }
            is ClockSyncMessage -> clock.applyRemoteSync(msg)
            is GameEndMessage -> {
                // Idempotente: ambos dispositivos pueden darse por vencidos al mismo tiempo
                if (_ui.value.gameEnd != null) return
                val winner = when (msg.winnerColor) {
                    "white" -> Color.WHITE; "black" -> Color.BLACK; else -> null
                }
                val reason = try { GameEndReason.valueOf(msg.reason) } catch (_: Exception) { GameEndReason.DRAW_AGREED }
                val end = GameEnd(winner, reason, msg.message.ifBlank { "Partida terminada" })
                _ui.value = _ui.value.copy(gameEnd = end, premoves = emptyList())
                sound.play(SoundType.CHECKMATE)
                clock.finish()
                saveGameRecord(end)
                recordTournamentResult(end)
                _showGameEndDialog.value = true
            }
            is PingMessage -> netSend(PongMessage(msg.ts))
            is ProfileMessage -> handleProfileMessage(msg)
            is RematchMessage -> {
                if (!isHost) return
                when (msg.mode) {
                    "same" -> startGameInternal(lastLocalColor, _ui.value.lobby.timeMs, _ui.value.lobby.incrementMs)
                    "random" -> startGameInternal(randomSide(), _ui.value.lobby.timeMs, _ui.value.lobby.incrementMs)
                    "custom" -> {
                        val timeMs = if (msg.timeMs > 0) msg.timeMs else _ui.value.lobby.timeMs
                        val incMs = if (msg.incrementMs >= 0) msg.incrementMs else _ui.value.lobby.incrementMs
                        startGameInternal(lastLocalColor, timeMs, incMs)
                    }
                    "tournament" -> advanceTournament()
                }
            }
            is TournamentStartMessage -> onTournamentStarted(msg)
            is PongMessage -> { /* latency could be measured here */ }
            is ErrorMessage -> showError(msg.text)
            is DisconnectMessage -> {
                // El rival pulsó «Finalizar conexión»: cerrar sesión y mostrar cartel.
                handlePeerFinished(msg.byName)
            }
        }
    }

    /** Envía mensaje de desconexión al rival antes de cortar la conexión local. */
    fun sendDisconnect() {
        try {
            netSend(DisconnectMessage(localName, "user_disconnect"))
        } catch (_: Exception) {}
        // Pequeña espera para que el mensaje salga por el canal antes de cerrarlo.
        // Así el rival también finaliza y recibe el cartel.
        viewModelScope.launch {
            delay(350)
            disconnect()
        }
    }

    private fun saveGameRecord(end: GameEnd) {
        // La partida terminó: ya no hay nada que reanudar
        publishBroadcastEnd(end)
        clearSavedGame()
        _ui.value = _ui.value.copy(pendingReconnect = false, resumable = false, savedGameState = null)
        try {
            val localColor = _ui.value.localColor
            val result = when (end.winner) {
                null -> "1/2-1/2"
                localColor -> "1-0"
                else -> "0-1"
            }
            val localWon = if (end.winner == null) null else end.winner == localColor
            val opp = remoteName.ifBlank { "Rival" }
            val whiteName = if (localColor == Color.WHITE) localName else opp
            val blackName = if (localColor == Color.WHITE) opp else localName
            val lobby = _ui.value.lobby
            val tcLabel = if (lobby.timeMs == 0L) "∞ + 0" else "${lobby.timeMs / 60000} + ${lobby.incrementMs / 1000}"
            
            // Get opponent photo from remote profile
            val remoteProfile = _remoteProfile.value
            val opponentPhoto = remoteProfile?.photoBase64
            
            val gameType = when {
                _ui.value.tournament.active -> GAME_TYPE_TOURNAMENT
                networkMode == NetworkMode.INTERNET -> GAME_TYPE_INTERNET
                else -> GAME_TYPE_BT
            }

            // Si la partida pertenece a un torneo, se guarda su identificador y su posición
            // dentro del torneo para poder agrupar el historial.
            val inTournament = _ui.value.tournament.active
            val tournamentId = if (inTournament) (tournamentSessionId ?: run {
                tournamentSessionId = java.util.UUID.randomUUID().toString()
                tournamentSessionId
            }) else null
            val tournamentGameIndex = if (inTournament) _ui.value.tournament.played + 1 else 0
            val tournamentTotalGames = if (inTournament) _ui.value.tournament.totalGames else 0

            val base = GameRecord(
                opponent = opp,
                playerName = localName,
                result = result,
                localWon = localWon,
                localColorWhite = localColor == Color.WHITE,
                timeLabel = tcLabel,
                movesSan = moveHistory.toList(),
                pgn = "",
                finalFen = engine.toFEN(),
                uciMoves = uciHistory.toList(),
                moveClocks = moveClockHistory.toList(),
                opponentPhotoBase64 = opponentPhoto,
                localPhotoBase64 = prefs.profilePhotoBase64.takeIf { it.isNotBlank() },
                gameType = gameType,
                localIsHost = lobby.isHost,
                endReason = end.reason.name,
                tournamentId = tournamentId,
                tournamentGameIndex = tournamentGameIndex,
                tournamentTotalGames = tournamentTotalGames,
                initialTimeMs = lobby.timeMs,
                incrementMs = lobby.incrementMs,
                engineLevel = null
            )
            // La partida no se guarda todavía: primero se pregunta al jugador
            // si quiere conservarla en el historial y con qué comentario.
            pendingSaveRecord = base
            pendingSaveWhite = whiteName
            pendingSaveBlack = blackName
            _pendingSave.value = base
            // Se conserva también como «última partida» para poder reproducirla
            // aunque el jugador decida no guardarla en el historial.
            lastFinishedRecord = base
            lastFinishedWhite = whiteName
            lastFinishedBlack = blackName
        } catch (_: Exception) { }
    }

    /** Última partida terminada, lista para reproducir (con PGN construido). */
    fun lastFinishedForReplay(): GameRecord? {
        val rec = lastFinishedRecord ?: return null
        return if (rec.pgn.isNotBlank()) rec
        else rec.copy(pgn = buildPgn(rec, lastFinishedWhite, lastFinishedBlack))
    }

    /** Guarda la partida pendiente con el comentario indicado (puede estar vacío). */
    fun confirmPendingSave(annotation: String) {
        val base = pendingSaveRecord ?: return
        val whiteName = pendingSaveWhite
        val blackName = pendingSaveBlack
        pendingSaveRecord = null
        _pendingSave.value = null
        val saved = base.copy(annotation = annotation.trim())
        val withPgn = saved.copy(pgn = buildPgn(saved, whiteName, blackName))
        lastFinishedRecord = withPgn
        lastFinishedWhite = whiteName
        lastFinishedBlack = blackName
        try {
            GameHistoryStore.append(appContext, withPgn)
        } catch (_: Exception) { }
        // --- NUEVO: registrar partida en el sistema ELO ---
        // Room prohíbe operaciones en el hilo principal; si no, la escritura
        // lanzaba IllegalStateException y se perdía el registro ELO.
        viewModelScope.launch(Dispatchers.IO) {
            try { ratingRepository.recordGame(saved) } catch (_: Exception) { }
        }
    }

    /** Descarta la partida pendiente: no se guarda en el historial ni en el ELO. */
    fun discardPendingSave() {
        pendingSaveRecord = null
        _pendingSave.value = null
    }

    private fun Log_w(tag: String, e: Exception) { android.util.Log.w("VM", "handle $tag", e) }

    // ---------- Actions ----------
    fun togglePause() {
        // Mientras se espera la reconexión del rival, la partida no puede reanudarse manualmente
        if (_ui.value.pendingReconnect) return
        val newPaused = !_ui.value.paused
        clock.setPaused(newPaused)
        _ui.value = _ui.value.copy(paused = newPaused, pauseBy = localName)
        netSend(PauseMessage(newPaused, localName))
        sound.play(SoundType.PAUSE)
    }

    fun offerDraw() {
        netSend(DrawOfferMessage(localName))
        showError("Oferta de tablas enviada")
    }

    fun respondDraw(accepted: Boolean) {
        netSend(DrawResponseMessage(accepted, localName))
        if (accepted) {
            val end = GameEnd(null, GameEndReason.DRAW_AGREED, "Tablas acordadas")
            _ui.value = _ui.value.copy(gameEnd = end, premoves = emptyList())
            clock.finish()
            saveGameRecord(end)
            recordTournamentResult(end)
        }
    }

    fun resign() {
        val end = GameEnd(_ui.value.remoteColor, GameEndReason.RESIGNATION, "Te has rendido")
        _ui.value = _ui.value.copy(gameEnd = end)
        netSend(ResignMessage(localName, MessageParser.stringFromColor(_ui.value.localColor)))
        sound.play(SoundType.LOSE)
        clock.finish()
        saveGameRecord(end)
        recordTournamentResult(end)
    }

    fun toggleSound() {
        val newEnabled = !_ui.value.soundEnabled
        sound.setEnabled(newEnabled)
        _ui.value = _ui.value.copy(soundEnabled = newEnabled)
    }

    fun resetGame() {
        // Si quedara una partida sin decidir si guardarla, se descarta al empezar otra.
        discardPendingSave()
        engine.reset()
        moveHistory.clear()
        _ui.value = _ui.value.copy(snapshot = engine.snapshot, selection = BoardSelection(null), gameEnd = null,
            history = emptyList(), isLocalTurn = _ui.value.localColor == Color.WHITE)
    }

    private var intentionalDisconnect = false

    fun disconnect() {
        intentionalDisconnect = true
        try { bluetooth.disconnect() } catch (_: Exception) {}
        try { internet.disconnect() } catch (_: Exception) {}
        try { tcp.disconnect() } catch (_: Exception) {}
        try { clock.stop() } catch (_: Exception) {}
        clearSavedGame()
        resetForNewSession()
    }

    private fun resetForNewSession() {
        // El canal de transmisión no sobrevive a la sesión de juego.
        if (this::broadcastManager.isInitialized && broadcastManager.state.value !is BroadcastState.Idle) {
            stopBroadcast("Sesión finalizada")
        }
        // Al cerrar la sesión no debe quedar un diálogo de guardado pendiente.
        discardPendingSave()
        intentionalDisconnect = false
        tournamentSessionId = null
        engine.reset()
        _ui.value = _ui.value.copy(
            snapshot = engine.snapshot,
            localColor = Color.WHITE,
            remoteColor = Color.BLACK,
            isLocalTurn = true,
            inCheck = false,
            checkKing = null,
            gameEnd = null,
            paused = false,
            pauseBy = "",
            selection = BoardSelection(null),
            countdown = null,
            tournament = TournamentState(),
            promotionPending = null,
            premoves = emptyList(),
            premoveMode = prefs.premoveEnabled,
            pendingReconnect = false,
            resumable = false,
            savedGameState = null,
            disconnectedSide = null,
            lastError = null,
            lobby = _ui.value.lobby.copy(gameStarted = false, connected = false)
        )
    }

    fun onClearedCleanup() {
        intentionalDisconnect = true
        if (this::broadcastManager.isInitialized) {
            runCatching { stopBroadcast("ViewModel destruido") }
        }
        try { bluetooth.release() } catch (_: Exception) {}
        try { internet.disconnect() } catch (_: Exception) {}
        try { tcp.disconnect() } catch (_: Exception) {}
        try { clock.stop() } catch (_: Exception) {}
        clearSavedGame()
        try { sound.release() } catch (_: Exception) {}
    }
}
