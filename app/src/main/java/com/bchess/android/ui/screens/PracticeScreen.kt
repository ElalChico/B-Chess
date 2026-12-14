package com.bchess.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import com.bchess.android.core.ChessEngine
import com.bchess.android.core.Color as ChessColor
import com.bchess.android.core.GameEnd
import com.bchess.android.core.GameEndReason
import com.bchess.android.core.Move
import com.bchess.android.core.Piece
import com.bchess.android.core.PieceType
import com.bchess.android.core.PremoveExecutor
import com.bchess.android.data.AiSpeed
import com.bchess.android.data.AppPreferences
import com.bchess.android.data.BoardTheme
import com.bchess.android.data.ClockManager
import com.bchess.android.data.ClockState
import com.bchess.android.data.EngineInstallState
import com.bchess.android.data.GAME_TYPE_PRACTICE
import com.bchess.android.data.GameHistoryStore
import com.bchess.android.data.GameRecord
import com.bchess.android.data.ChessEngineManager
import com.bchess.android.data.PieceSet
import com.bchess.android.data.PredefinedControls
import com.bchess.android.data.SoundManager
import com.bchess.android.data.SoundType
import com.bchess.android.data.TimeControlOption
import com.bchess.android.data.formatClock
import com.bchess.android.data.strengthLevelName
import com.bchess.android.ui.components.BoardSelection
import com.bchess.android.ui.components.ChessBoard
import com.bchess.android.ui.components.pieceResource
import com.bchess.android.ui.components.GameEndDialog
import com.bchess.android.ui.components.SaveGameDialog
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// ---- Paleta: tema Desktop fusionado, redondez Lichess (8dp), sin neon/brillos ----
private val PracticeBg = Color(0xFF000000)      // negro puro
private val PracticeCard = Color(0xFF0A0A0B)    // panel principal
private val PracticeCard2 = Color(0xFF101012)   // tarjetas secundarias
private val PracticeLine = Color(0xFF1D1E21)    // líneas/dividers
private val PracticeLine2 = Color(0xFF2B2C31)   // líneas más suaves
private val PracticeText = Color(0xFFE6E6E6)    // texto principal
private val PracticeMuted = Color(0xFF9AA0AB)   // texto secundario
private val PracticeGold = Color(0xFFCFA64F)    // CTA dorado (exacto Desktop)
private val PracticeGoldInk = Color(0xFF17130A)  // texto sobre dorado
private val PracticeGreen = Color(0xFF2FD36F)   // verde funcional
private val PracticeGreenBg = Color(0xFF0F1D17) // fondo verde tarjetas
private val PracticeGreenSoft = Color(0xFF6FAE8F)// verde soft
private val PracticeRed = Color(0xFFE0705F)     // rojo sutil (no neon)
private val PracticeRedBg = Color(0xFF1A0E0C)   // fondo rojo claro
// Botones cuadrados (panel VS IA): esquinas casi rectas tipo CSS 2px
private val PracticeShape = RoundedCornerShape(2.dp)
private val PracticePill = RoundedCornerShape(999.dp)

/** Victorias necesarias en el nivel actual para subir de nivel automáticamente. */
private const val PROGRESSIVE_WINS_NEEDED = 6

/** Cantidad de nivel (en %) que sube la fuerza al completar la progresión. */
private const val PROGRESSIVE_STEP = 10

@Composable
fun PracticeScreen(
    engineManager: ChessEngineManager,
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    showCoordinates: Boolean,
    moveIndicators: Boolean,
    checkSignal: Boolean,
    initialTimeMs: Long = 300_000L,
    initialIncrementMs: Long = 0L,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStockfishSettings: () -> Unit,
    prefs: AppPreferences,
    onReplay: (GameRecord) -> Unit,
    sound: SoundManager? = null,
    onGameStateChange: ((Boolean) -> Unit)? = null,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onSetupChange: ((Boolean) -> Unit)? = null,
    // Señal externa de "volver a la partida": al incrementarse, se sale del
    // setup de la IA y se muestra el tablero (p. ej. al volver de Ajustes globales).
    resumeSignal: Int = 0
) {
    val engine = remember { ChessEngine() }
    val coroutineScope = rememberCoroutineScope()
    val installState by engineManager.installState.collectAsState()
    val sanHistory = remember { mutableStateListOf<String>() }
    val uciHistory = remember { mutableStateListOf<String>() }
    var snapshot by remember { mutableStateOf(engine.snapshot) }
    var selection by remember { mutableStateOf(BoardSelection(null)) }
    var strengthPercent by remember { mutableStateOf(prefs.strengthPercent) }
    var progressiveEnabled by remember { mutableStateOf(prefs.progressiveLevel) }
    var progressiveWins by remember { mutableStateOf(prefs.progressiveWins) }
    var gameEndCount by remember { mutableStateOf(0) }
    // Por defecto se muestra "Aleatorio" (null): el color se resuelve al empezar.
    var playerColor by remember { mutableStateOf<ChessColor?>(null) }
    var gameStarted by remember { mutableStateOf(false) }
    var isGameActive by remember { mutableStateOf(false) }
    var forceSetup by remember { mutableStateOf(false) }
    var premoves by remember { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }
    // El modo premove se inicializa con la preferencia global (Ajustes).
    var premoveMode by remember { mutableStateOf(prefs.premoveEnabled) }
    var saveHistory by remember { mutableStateOf(true) }
    var paused by remember { mutableStateOf(false) }
    var endSaved by remember { mutableStateOf(false) }
    // Comentario confirmado (para mostrarlo también en la reproducción).
    var savedAnnotation by remember { mutableStateOf("") }
    // Flujo post-partida en 2 pasos: 1º solo comentario+Guardar, 2º panel de resultado.
    var pendingSave by remember { mutableStateOf<GameRecord?>(null) }
    var showResult by remember { mutableStateOf(false) }
    // --- Control del turno del motor -------------------------------------
    // `engineRequestPending`: hay una petición de jugada al motor en vuelo
    //   (evita lanzar dos corrutinas a la vez, que corromperían el motor).
    // `engineMovePending`: el motor tiene una jugada pendiente que no se ha
    //   podido aplicar (p. ej. se pausó mientras pensó). Al reanudar se pide.
    var engineRequestPending by remember { mutableStateOf(false) }
    var engineMovePending by remember { mutableStateOf(false) }
    // Token de partida: si se reinicia el juego mientras el motor piensa, la
    // respuesta que llegue se descarta (si no, se aplicaría una jugada sobre
    // la partida nueva).
    var gameToken by remember { mutableStateOf(0) }
    // Reintentos de jugada del motor: evita un bucle infinito si el motor
    // devolviera una jugada inaplicable una y otra vez.
    var engineRetries by remember { mutableStateOf(0) }

    fun clearSelection() {
        // OJO: NO se borra la cola de premoves aquí. La cola solo se descarta
        // cuando deja de ser válida (jaque, partida terminada, jugada real o
        // premove imposible). Antes sí se borraba y el usuario perdía los
        // premoves encolados al tocar el tablero.
        selection = BoardSelection(null, lastMove = selection.lastMove, checkKingSquare = selection.checkKingSquare)
    }

    var timeControl by remember(initialTimeMs, initialIncrementMs) {
        // Se restaura la última elección (incluido reloj personalizado) si existe.
        val lastMs = prefs.lastClockTimeMs
        val lastInc = prefs.lastClockIncMs
        mutableStateOf(
            if (lastMs >= 0L) {
                TimeControlOption(
                    label = if (lastMs == 0L) "Ilimitado" else "${lastMs / 60_000} + ${lastInc / 1_000}",
                    timeMs = lastMs,
                    incrementMs = lastInc
                )
            } else {
                PredefinedControls.options.firstOrNull {
                    it.timeMs == initialTimeMs && it.incrementMs == initialIncrementMs
                } ?: TimeControlOption(
                    label = if (initialTimeMs == 0L) "Ilimitado" else
                        "${initialTimeMs / 60_000} + ${initialIncrementMs / 1_000}",
                    timeMs = initialTimeMs,
                    incrementMs = initialIncrementMs
                )
            }
        )
    }
    var thinking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var gameEnd by remember { mutableStateOf<GameEnd?>(null) }
    LaunchedEffect(gameStarted, gameEnd, paused) {
        onGameStateChange?.invoke(gameStarted && gameEnd == null && !paused)
    }
    val setupVisible = !gameStarted || forceSetup
    LaunchedEffect(setupVisible) {
        onSetupChange?.invoke(setupVisible)
    }
    // Volver desde Ajustes globales (o con el botón flotante) debe caer en el
    // tablero, nunca en la configuración de la IA.
    LaunchedEffect(resumeSignal) {
        if (resumeSignal > 0) forceSetup = false
    }

    var lastMove by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val context = LocalContext.current
    val playerName = prefs.profileName

    fun buildCurrentRecord(end: GameEnd): GameRecord {
        val currentColor = playerColor ?: ChessColor.WHITE
        val result = when (end.winner) {
            null -> "1/2-1/2"
            ChessColor.WHITE -> "1-0"
            ChessColor.BLACK -> "0-1"
        }
        val localWon = end.winner?.let { it == currentColor }
        return GameRecord(
            opponent = "Stockfish",
            playerName = playerName,
            result = result,
            localWon = localWon,
            localColorWhite = currentColor == ChessColor.WHITE,
            timeLabel = timeControl.label,
            movesSan = sanHistory.toList(),
            pgn = "",
            finalFen = engine.toFEN(),
            uciMoves = uciHistory.toList(),
            gameType = GAME_TYPE_PRACTICE,
            endReason = end.reason.name,
            saveMode = if (saveHistory) "auto" else "never",
            localPhotoBase64 = prefs.profilePhotoBase64.takeIf { it.isNotBlank() },
            // Fuerza REAL del motor en esta partida: permite que el rating
            // Glicko-2 se calcule con la dificultad de cada partida.
            engineStrengthPercent = strengthPercent,
            initialTimeMs = timeControl.timeMs,
            incrementMs = timeControl.incrementMs,
            engineLevel = null
        )
    }

    fun saveEndIfNeeded(end: GameEnd) {
        if (endSaved) return
        endSaved = true
        if (saveHistory) {
            // Paso 1: solo comentario + Guardar (SaveGameDialog compacto).
            try { pendingSave = buildCurrentRecord(end) } catch (_: Exception) { showResult = true }
        } else {
            showResult = true
        }
    }

    val clockRef = remember { object { var cm: ClockManager? = null } }
    val clockManager = remember(coroutineScope) {
        ClockManager(
            scope = coroutineScope,
            isHost = true,
            onSyncRequest = { _ -> },
            onTimeout = { loser ->
                coroutineScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                    if (gameEnd != null) return@launch
                    val end = GameEnd(
                        winner = loser.opposite(),
                        reason = GameEndReason.TIMEOUT,
                        message = if (loser == playerColor) "Te quedaste sin tiempo" else "Stockfish se quedó sin tiempo"
                    )
                    gameEnd = end
                    clockRef.cm?.finish()
                    sound?.play(if (loser == playerColor) SoundType.LOSE else SoundType.WIN)
                    saveEndIfNeeded(end)
                    gameEndCount++
                }
            }
        )
    }
    clockRef.cm = clockManager
    val clock by clockManager.state.collectAsState()

    DisposableEffect(engineManager, clockManager) {
        onDispose { clockManager.stop() }
    }

    LaunchedEffect(gameEndCount) {
        if (gameEndCount == 0) return@LaunchedEffect
        val end = gameEnd ?: return@LaunchedEffect
        val currentColor = playerColor ?: return@LaunchedEffect
        if (end.winner != currentColor) return@LaunchedEffect
        if (!prefs.progressiveLevel) return@LaunchedEffect
        val wins = prefs.progressiveWins + 1
        if (wins >= PROGRESSIVE_WINS_NEEDED) {
            prefs.setProgressiveWins(0)
            progressiveWins = 0
            val next = (strengthPercent + PROGRESSIVE_STEP).coerceAtMost(100)
            strengthPercent = next
            prefs.setStrengthPercent(next)
            android.widget.Toast.makeText(
                context,
                "¡Nivel subido a $next% · ${strengthLevelName(next)}!",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        } else {
            prefs.setProgressiveWins(wins)
            progressiveWins = wins
        }
    }

    fun resetGame() {
        endSaved = false
        pendingSave = null
        showResult = false
        savedAnnotation = ""
        premoves = emptyList()
        paused = false
        // Estado del turno del motor: la partida nueva empieza limpia.
        engineMovePending = false
        engineRequestPending = false
        engineRetries = 0
        // Invalida cualquier respuesta del motor que llegue de la partida
        // anterior (la corrutina comprueba el token antes de aplicar la jugada).
        gameToken++
        clockManager.stop()
        clockManager.setPaused(false)
        clockManager.configure(timeControl.timeMs, timeControl.incrementMs)
        engine.reset()
        sanHistory.clear()
        uciHistory.clear()
        snapshot = engine.snapshot
        selection = BoardSelection(null)
        gameEnd = null
        lastMove = null
        error = null
        thinking = false
        isGameActive = false
    }

    fun finishWith(end: GameEnd) {
        if (gameEnd != null) return
        gameEnd = end
        clockManager.finish()
        paused = false
        // La partida terminó (jaque mate, tablas, tiempo...): los premoves
        // encolados ya no significan nada y se descartan. Antes se quedaban
        // en el tablero y el contador de premoves no bajaba nunca.
        premoves = emptyList()
        selection = BoardSelection(null, lastMove = selection.lastMove, checkKingSquare = selection.checkKingSquare)
        sound?.play(
            when {
                end.reason == GameEndReason.CHECKMATE && end.winner == playerColor -> SoundType.WIN
                end.reason == GameEndReason.CHECKMATE -> SoundType.LOSE
                end.winner == playerColor -> SoundType.WIN
                end.winner != null -> SoundType.LOSE
                else -> SoundType.DRAW
            }
        )
        saveEndIfNeeded(end)
        gameEndCount++
    }

    fun refreshAfterMove(move: Move) {
        snapshot = engine.snapshot
        lastMove = move.from to move.to
        val checkedKing = if (checkSignal && engine.isInCheck(engine.sideToMove())) {
            engine.findKing(engine.sideToMove())
        } else null
        selection = BoardSelection(null, lastMove = lastMove, checkKingSquare = checkedKing)

        // Sin vaciar la cola por jaque: el ejecutor ya valida que el premove
        // resuelva el jaque (legalMovesFor); si no lo resuelve, se descarta
        // solo ese premove y el resto sigue en orden en los turnos siguientes.
        val detected = engine.detectEnd()
        if (detected != null) {
            finishWith(detected)
        }
    }

    fun playMoveSound(captured: Boolean, causedEnd: GameEnd?) {
        when {
            causedEnd?.reason == GameEndReason.CHECKMATE -> sound?.play(SoundType.CHECKMATE)
            causedEnd != null -> sound?.play(SoundType.DRAW)
            engine.isInCheck(engine.sideToMove()) -> sound?.play(SoundType.CHECK)
            captured -> sound?.play(SoundType.CAPTURE)
            else -> sound?.play(SoundType.MOVE)
        }
        val winner = causedEnd?.winner
        if (winner != null) {
            sound?.play(if (winner == playerColor) SoundType.WIN else SoundType.LOSE)
        }
    }

    var requestEngineMoveRef: (() -> Unit)? = null
    var executePremoveIfAnyRef: (() -> Unit)? = null

    fun startNewGame(side: ChessColor?) {
        if (!engineManager.isInstalled()) {
            error = (installState as? EngineInstallState.Error)?.message ?: "Stockfish no está disponible"
            return
        }
        val resolved = side ?: (if (kotlin.random.Random.nextBoolean()) ChessColor.WHITE else ChessColor.BLACK)
        playerColor = resolved
        forceSetup = false
        resetGame()
        gameStarted = true
        isGameActive = true
        clockManager.start()
        Log.d("BCHESS_DEBUG", "startNewGame player=$resolved s2m=${engine.sideToMove()}")
        if (resolved == ChessColor.BLACK) requestEngineMoveRef?.invoke()
    }

    requestEngineMoveRef = {
        if (gameEnd != null || !gameStarted || paused) {
            Log.d("BCHESS_DEBUG", "requestEngine IGNORADO (end=$gameEnd started=$gameStarted paused=$paused)")
        }
        else if (engineRequestPending) {   // ya hay una petición en vuelo
            Log.d("BCHESS_DEBUG", "requestEngine IGNORADO: petición ya en vuelo")
        }
        else {
            val current = playerColor
            // Solo se pide jugada al motor cuando es REALMENTE su turno.
            // Si el turno es del jugador no se toca nada (antes el motor
            // podía jugar en nombre del jugador y dejar el tablero bloqueado).
            val engineTurn = current == null || engine.sideToMove() != current
            if (!engineTurn) {
                // Turno del jugador: no se hace nada.
                Log.d("BCHESS_DEBUG", "requestEngine: turno del jugador, nada que hacer")
            } else {
                engineRequestPending = true
                engineMovePending = false
                thinking = true
                error = null
                val token = gameToken
                Log.d("BCHESS_DEBUG", "requestEngine PEDIDA (token=$token s2m=${engine.sideToMove()})")
                coroutineScope.launch {
                var applied = false
                try {
                    // Se razona sobre el snapshot REAL de la partida, no sobre
                    // una reconstrucción del historial (podía divergir y el
                    // motor devolvía jugadas que no existían en el tablero).
                    // Usar siempre el valor actual de prefs (por si se cambió en Ajustes)
                    val response = engineManager.bestMoveFromSnapshot(engine.snapshot, prefs.strengthPercent, prefs.aiSpeed)
                    // Si mientras pensaba se reinició la partida, la respuesta
                    // ya no sirve: se descarta.
                    if (token != gameToken) { Log.d("BCHESS_DEBUG", "engine: token caducado ($token≠$gameToken), descartado"); return@launch }
                    if (gameEnd != null) { Log.d("BCHESS_DEBUG", "engine: partida terminada, jugada descartada"); return@launch }
                    if (paused) {
                        // Se pausó mientras el motor pensaba: no se aplica la jugada
                        // (el reloj está parado), se marca como pendiente y se
                        // retomará al reanudar. Antes se abandonaba aquí y el
                        // turno del motor se quedaba colgado para siempre:
                        // el jugador no podía mover ninguna pieza ni hacer premoves.
                        engineMovePending = true
                        return@launch
                    }
                    val legal = engine.legalMoves()
                    // Si la respuesta del motor no encaja con la posición actual
                    // (posiciones desincronizadas) se juega una jugada legal
                    // segura: NUNCA se abandona la jugada del motor, porque
                    // dejando el turno del motor el usuario no puede mover nada.
                    val move = legal.firstOrNull { it.uci() == response } ?: legal.firstOrNull()
                    if (move == null) {
                        Log.d("BCHESS_DEBUG", "engine: SIN jugadas legales (response=$response) → detectEnd")
                        // No hay jugadas legales: la partida ha terminado.
                        engine.detectEnd()?.let { finishWith(it) }
                        return@launch
                    }
                    if (move.uci() != response) {
                        Log.d("BCHESS_DEBUG", "engine: response=$response NO encaja; alternativa=${move.uci()}")
                    }
                    val mover = engine.sideToMove()
                    val captured = engine.pieceAt(move.to) != null
                    val san = try { engine.toSAN(move) } catch (_: Exception) { move.uci() }
                    if (!engine.doMove(move)) {
                        Log.d("BCHESS_DEBUG", "engine: doMove FALLO ${move.uci()}")
                        engine.detectEnd()?.let { finishWith(it) }
                        return@launch
                    }
                    applied = true
                    engineRetries = 0
                    uciHistory.add(move.uci())
                    sanHistory.add(if (san.isBlank()) move.uci() else san)
                    clockManager.onMovePlayed(mover)
                    refreshAfterMove(move)
                    playMoveSound(captured, gameEnd)
                    Log.d("BCHESS_DEBUG", "engine JUGÓ ${move.uci()} (mover=$mover) s2mAhora=${engine.sideToMove()} gameEnd=$gameEnd")
                    if (gameEnd == null && !paused) executePremoveIfAnyRef?.invoke()
                } catch (e: Exception) {
                    Log.w("BCHESS_DEBUG", "engine EXCEPCIÓN: ${e.javaClass.simpleName}: ${e.message}", e)
                    if (!applied && gameEnd == null) {
                        // El motor falló: se intenta una jugada legal segura para
                        // no dejar la partida bloqueada.
                        val safe = engine.legalMoves().firstOrNull()
                        if (safe != null) {
                            val mover = engine.sideToMove()
                            val captured = engine.pieceAt(safe.to) != null
                            val san = try { engine.toSAN(safe) } catch (_: Exception) { safe.uci() }
                            if (engine.doMove(safe)) {
                                uciHistory.add(safe.uci())
                                sanHistory.add(if (san.isBlank()) safe.uci() else san)
                                clockManager.onMovePlayed(mover)
                                refreshAfterMove(safe)
                                playMoveSound(captured, gameEnd)
                                if (gameEnd == null && !paused) executePremoveIfAnyRef?.invoke()
                            }
                        } else {
                            engine.detectEnd()?.let { finishWith(it) }
                        }
                        error = "Stockfish tuvo un fallo y juega una jugada alternativa"
                    } else if (gameEnd == null) {
                        error = e.message ?: "No se pudo obtener el movimiento del motor"
                    }
                } finally {
                    engineRequestPending = false
                    thinking = false
                    Log.d("BCHESS_DEBUG", "engine FINALLY applied=$applied movePending=$engineMovePending s2m=${engine.sideToMove()}")
                    // Si al aplicar el premove del jugador vuelve a ser el turno
                    // del motor, se pide su jugada. Sin esto, la cadena
                    // motor -> premove -> motor se cortaba y la partida
                    // quedaba bloqueada (no movía nadie a ningún lado).
                    if (engineMovePending && gameEnd == null && !paused) {
                        engineMovePending = false
                        requestEngineMoveRef?.invoke()
                    }
                }
            }
            }
        }
    }

    executePremoveIfAnyRef = {
        if (premoves.isEmpty() || !gameStarted || gameEnd != null || paused) Unit else {
            val currentColor = playerColor
            if (currentColor != null && engine.sideToMove() == currentColor) {
                Log.d("BCHESS_DEBUG", "executePremove cola=$premoves s2m=${engine.sideToMove()}")
                // La política de la cola vive en PremoveExecutor (con tests):
                // premove imposible, pieza que ya no está o jugada que no
                // resuelve un jaque -> se descarta la cola ENTERA (no solo el
                // primer movimiento). Un premove que sí resuelve el jaque SE
                // EJECUTA.
                when (val out = PremoveExecutor.execute(engine, premoves, currentColor)) {
                    is PremoveExecutor.Outcome.Noop -> Log.d("BCHESS_DEBUG", "executePremove → Noop")
                    is PremoveExecutor.Outcome.Invalid -> {
                        // Orden estricto, sin saltos: si un premove ya no es legal se
                        // descarta SOLO ese y el resto de la cola se conserva para los
                        // turnos siguientes, siempre DESPUÉS de la jugada del rival
                        // (nunca se ejecuta el siguiente en el mismo turno).
                        Log.d("BCHESS_DEBUG", "executePremove → Invalid (se descarta solo este; quedan ${premoves.size - 1})")
                        premoves = premoves.drop(1)
                    }
                    is PremoveExecutor.Outcome.Rejected -> {
                        Log.d("BCHESS_DEBUG", "executePremove → Rejected (se descarta solo este)")
                        premoves = premoves.drop(1)
                        error = "No se pudo aplicar el premove"
                    }
                    is PremoveExecutor.Outcome.Executed -> {
                        val move = out.move
                        premoves = out.remaining
                        Log.d("BCHESS_DEBUG", "executePremove → EXECUTED ${move.uci()} restantes=${out.remaining} s2mAhora=${engine.sideToMove()}")
                        val captured = move.isCapture
                        val san = if (out.san.isBlank()) move.uci() else out.san
                        uciHistory.add(move.uci())
                        sanHistory.add(san)
                        clockManager.onMovePlayed(currentColor)
                        snapshot = engine.snapshot
                        selection = BoardSelection(null, lastMove = move.from to move.to, checkKingSquare = null)
                        refreshAfterMove(move)
                        playMoveSound(captured, gameEnd)
                        if (gameEnd == null && !paused) {
                            // Tras el premove vuelve a ser el turno del motor.
                            // Si ya hay una petición en vuelo (la jugada del
                            // motor que acaba de llegar), se marca como
                            // pendiente y se pide al terminar aquella
                            // corrutina. Si no, se pide ahora mismo.
                            engineMovePending = true
                            if (!engineRequestPending) {
                                engineMovePending = false
                                requestEngineMoveRef?.invoke()
                            }
                        }
                    }
                }
            }
        }
    }

    // Invariante de turno: si la partida está activa, no está en pausa y el
    // turno NO es del jugador, el motor tiene que jugar. Si por lo que sea
    // su jugada se perdió (fallo, pausa, excepción), aquí se vuelve a pedir.
    // Sin esto la partida podía quedar bloqueada: el jugador no podía mover
    // ninguna pieza (el motor tenía el turno) ni hacer premoves.
    LaunchedEffect(thinking, paused, gameEnd, gameStarted, engineMovePending) {
        if (!gameStarted || gameEnd != null || paused) return@LaunchedEffect
        val current = playerColor ?: return@LaunchedEffect
        if (engine.sideToMove() != current && !thinking) {
            if (engineRetries < 3) {
                engineRetries++
                Log.d("BCHESS_DEBUG", "INVARIANTE: turno motor sin petición → retry #$engineRetries")
                requestEngineMoveRef?.invoke()
            } else {
                Log.w("BCHESS_DEBUG", "INVARIANTE: motor agotó $engineRetries reintentos → bloqueado")
                error = "El motor no ha podido responder. Reinicia la partida."
            }
        }
    }

    fun togglePause() {
        if (!gameStarted || gameEnd != null) return
        val next = !paused
        paused = next
        clockManager.setPaused(next)
        sound?.play(SoundType.PAUSE)
        Log.d("BCHESS_DEBUG", "togglePause → paused=$next pending=$engineMovePending s2m=${engine.sideToMove()}")
        if (!next) {
            // Al reanudar, si el motor tenía una jugada pendiente (se pausó
            // mientras pensaba) se vuelve a pedir. Si no, no se hace nada:
            // el turno ya es del jugador.
            if (engineMovePending) {
                engineMovePending = false
                requestEngineMoveRef?.invoke()
            }
        }
    }

    fun offerDraw() {
        if (!gameStarted || gameEnd != null) return
        finishWith(GameEnd(null, GameEndReason.DRAW_AGREED, "Tablas acordadas"))
    }

    fun resign() {
        if (!gameStarted || gameEnd != null) return
        val winner = (playerColor ?: ChessColor.WHITE).opposite()
        finishWith(GameEnd(winner, GameEndReason.RESIGNATION, "Te has rendido"))
    }

    fun restartSame() {
        val side = playerColor ?: ChessColor.WHITE
        startNewGame(side)
    }

    fun rematchRandom() {
        startNewGame(if (kotlin.random.Random.nextBoolean()) ChessColor.WHITE else ChessColor.BLACK)
    }

    fun prepareNewGame(side: ChessColor?) {
        playerColor = side
        gameStarted = false
        resetGame()
    }

    fun onSquareTap(square: Int) {
        val currentColor = playerColor ?: return
        // Permitir premove aunque Stockfish esté pensando (thinking).
        // Solo bloqueamos si la partida no ha empezado, está en pausa o terminó.
        if (!gameStarted || paused || gameEnd != null) {
            Log.d("BCHESS_DEBUG", "onSquareTap IGNORADO sq=$square gameStarted=$gameStarted paused=$paused gameEnd=$gameEnd")
            return
        }
        val selected = selection
        // CORRECCIÓN: Si el motor está pensando (thinking=true), el jugador debería
        // poder mover INMEDIATAMENTE al terminar. No bloquear por "sideToMove != color"
        // cuando el motor está procesando una jugada.
        val myTurn = gameStarted && engine.sideToMove() == currentColor
        // Si el motor está pensando, el jugador puede actuar inmediatamente
        // (seleccionar pieza o encolar premove)
        val canAct = myTurn || thinking || premoveMode
        Log.d(
            "BCHESS_DEBUG",
            "onSquareTap sq=$square myTurn=$myTurn s2m=${engine.sideToMove()} player=$currentColor " +
                "selFrom=${selection.from} targets=${selection.legalTargets} premoves=$premoves " +
                "thinking=$thinking pend=$engineRequestPending premoveMode=$premoveMode"
        )

        // EN TU TURNO siempre se juega directo: nada de pasar por la cola de
        // premove. Antes, con el modo premove activado, un toque tuyo se
        // encolaba y se ejecutaba vía PremoveExecutor; si la jugada resolvía
        // un jaque, la cola la descartaba en silencio y la pieza "no se podía
        // mover" (parecía bloqueada). Ahora tu turno es jugada normal.
        if (myTurn) {
            if (!engineManager.isInstalled()) {
                error = (installState as? EngineInstallState.Error)?.message ?: "Stockfish no está disponible"
                return
            }
            val piece = engine.pieceAt(square)
            if (piece?.color == currentColor) {
                val targets = engine.legalMovesFrom(square).map { it.to }.distinct()
                Log.d("BCHESS_DEBUG", "  → selecciono propia sq=$square targets=$targets")
                selection = BoardSelection(
                    from = square,
                    legalTargets = targets,
                    lastMove = lastMove
                )
                error = null
                return
            }
            val from = selection.from
            // Carrera turno/rival: la selección pudo calcularse durante el turno
            // rival (patrón de premove) y el rival ya movió; se RECALCULAN los
            // destinos legales con el estado actual antes de rechazar la jugada.
            val freshTargets = if (from != null) engine.legalMovesFrom(from).map { it.to } else emptyList()
            if (from != null && square in freshTargets) {
                val move = engine.legalMoves().firstOrNull {
                    it.from == from && it.to == square && (it.promotion == null || it.promotion == PieceType.QUEEN)
                } ?: engine.legalMoves().firstOrNull { it.from == from && it.to == square } ?: run {
                    Log.d("BCHESS_DEBUG", "  → move null from=$from to=$square (legalMoves sin pareja)")
                    selection = BoardSelection(null, lastMove = lastMove)
                    return
                }
                val captured = engine.pieceAt(move.to) != null
                val san = try { engine.toSAN(move) } catch (_: Exception) { move.uci() }
                if (!engine.doMove(move)) {
                    Log.d("BCHESS_DEBUG", "  → doMove FALLO ${move.uci()}")
                    error = "No se pudo aplicar el movimiento"
                    return
                }
                Log.d("BCHESS_DEBUG", "  → MOVIMIENTO JUGADO ${move.uci()} san=$san s2mAhora=${engine.sideToMove()}")
                uciHistory.add(move.uci())
                sanHistory.add(if (san.isBlank()) move.uci() else san)
                clockManager.onMovePlayed(currentColor)
                // La jugada manual ocupa ESTE turno; la cola de premoves se conserva
                // para los turnos siguientes (tras la jugada del rival), en orden y
                // sin saltarse movimientos. El ejecutor validará cada uno al llegar
                // su turno y descartará solo los que ya no sean legales.
                refreshAfterMove(move)
                playMoveSound(captured, gameEnd)
                if (gameEnd == null && !paused) requestEngineMoveRef?.invoke()
                if (gameEnd == null && !paused) executePremoveIfAnyRef?.invoke()
            } else {
                Log.d(
                    "BCHESS_DEBUG",
                    "  → RECHAZADO (ilegal) sq=$square from=$from freshTargets=$freshTargets " +
                        "selTargets=${selection.legalTargets} s2m=${engine.sideToMove()}"
                )
                if (selection.from != null) sound?.play(SoundType.ILLEGAL)
                selection = BoardSelection(null, lastMove = lastMove)
            }
            return
        }

        // Permite selección de piezas propias para preparar premoves, incluso cuando no es tu turno.
        // El destino se calcula por patrón (premoveMovesFor), no valida legalidad completa.
        // La legalidad se valida AL EJECUTAR el premove (en PremoveExecutor).
        if (engine.pieceAt(square)?.color == currentColor) {
            // Tocar la misma pieza seleccionada la deselecciona.
            if (selection.from == square) {
                selection = BoardSelection(null, lastMove = lastMove)
                return
            }
            val pTargets = engine.premoveMovesFor(currentColor, square).map { it.to }.distinct()
            Log.d("BCHESS_DEBUG", "  → selección premove sq=$square patternTargets=$pTargets")
            selection = BoardSelection(
                from = square,
                legalTargets = pTargets,
                lastMove = lastMove
            )
            return
        }
        if (selection.from != null) {
            // Permite encolar premove inmediatamente cuando hay selección válida
            // y el destino está en los targets calculados. Esto cubre el caso donde
            // thinking=false o premoveMode=false pero el motor acaba de responder
            // y el usuario quiere premover antes de que su turno llegue.
            if (square in selection.legalTargets) {
                premoves = premoves + (selection.from!! to square)
                Log.d("BCHESS_DEBUG", "  → PREMOVE ENCOLADO AUTOMÁTICO (${selection.from}→$square) cola=$premoves")
                selection = BoardSelection(null, lastMove = lastMove)
                sound?.play(SoundType.CLICK)
                executePremoveIfAnyRef?.invoke()
            } else {
                Log.d("BCHESS_DEBUG", "  → fuera de turno y sin premoveMode: ILLEGAL sq=$square")
                sound?.play(SoundType.ILLEGAL)
                selection = BoardSelection(null, lastMove = lastMove)
            }
            return
        }
        // Caso: sin selección válida y no es tu turno
        Log.d("BCHESS_DEBUG", "  → fuera de turno y sin selección: ILLEGAL sq=$square")
        sound?.play(SoundType.ILLEGAL)
        selection = BoardSelection(null, lastMove = lastMove)
    }

    if (!gameStarted || forceSetup) {
        PracticeSetup(
            installState = installState,
            installed = engineManager.isInstalled(),
            strengthPercent = strengthPercent,
            onStrengthChange = { value ->
                if (value != strengthPercent) {
                    prefs.setProgressiveWins(0)
                    progressiveWins = 0
                }
                strengthPercent = value
                prefs.setStrengthPercent(value)
            },
            progressiveEnabled = progressiveEnabled,
            onProgressiveChange = { enabled ->
                progressiveEnabled = enabled
                prefs.setProgressiveLevel(enabled)
                if (!enabled) { prefs.setProgressiveWins(0); progressiveWins = 0 }
            },
            progressiveWins = progressiveWins,
            aiSpeed = prefs.aiSpeed,
            onAiSpeedChange = { prefs.setAiSpeed(it) },
            timeControl = timeControl,
            timeControls = (PredefinedControls.options + timeControl).distinctBy { it.timeMs to it.incrementMs },
            onTimeControlChange = {
                timeControl = it
                prefs.setLastClock(it.timeMs, it.incrementMs)
            },
            playerColor = playerColor,
            onPlayerColorChange = { playerColor = it },
            onBack = onBack,
            onStart = { startNewGame(playerColor) },
            gameInProgress = gameStarted,
            onBackToGame = { forceSetup = false },
            error = error,
            saveHistory = saveHistory,
            onSaveHistoryChange = { saveHistory = it },
            engineType = prefs.engineType,
            onEngineTypeChange = { prefs.setEngineType(it) },
            pieceSet = pieceSet
        )
    } else {
        BoxWithConstraints(
            // Sin relleno lateral (tablero vertical toca bordes) y sin relleno
            // vertical en horizontal/pantalla completa (el tablero toca
            // arriba y abajo); en vertical normal se conserva un respiro.
            modifier = Modifier.fillMaxSize().background(PracticeBg)
                .padding(
                    horizontal = 0.dp,
                    vertical = if (isFullscreen ||
                        LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
                    ) 0.dp else 8.dp
                )
        ) {
            val landscape = maxWidth > maxHeight
            val narrowPortrait = maxWidth < 600.dp
            val myColor = playerColor ?: ChessColor.WHITE
            val oppColor = myColor.opposite()
            val unlimited = timeControl.timeMs == 0L
            val myTime = if (myColor == ChessColor.WHITE) clock.whiteMs else clock.blackMs
            val oppTime = if (oppColor == ChessColor.WHITE) clock.whiteMs else clock.blackMs
            val myIsLowTime = !unlimited && myTime > 0L && myTime < 10_000L
            val oppIsLowTime = !unlimited && oppTime > 0L && oppTime < 10_000L
            val sideToMove = engine.sideToMove()

            if (landscape && isFullscreen) {
                // Pantalla completa + tablero completo (como Desktop): tablero
                // a todo el alto tocando arriba/abajo, relojes a la izquierda
                // y botón de salir arriba a la derecha.
                Box(modifier = Modifier.fillMaxSize()) {
                    PracticeBoard(
                        modifier = Modifier.fillMaxSize(),
                        snapshot = snapshot,
                        selection = selection,
                        onSquareTap = ::onSquareTap,
                        onClearSelection = ::clearSelection,
                        boardTheme = boardTheme,
                        pieceSet = pieceSet,
                        showCoordinates = showCoordinates,
                        playerColor = playerColor,
                        moveIndicators = moveIndicators,
                        premoves = premoves
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .width(176.dp)
                    ) {
                        PracticeClockCard(
                            name = "Stockfish",
                            side = oppColor,
                            timeMs = oppTime,
                            unlimited = unlimited,
                            active = sideToMove == oppColor,
                            isLowTime = oppIsLowTime,
                            isStockfish = true,
                            photoBase64 = null,
                            compact = true
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .width(176.dp)
                    ) {
                        PracticeClockCard(
                            name = playerName.ifBlank { "Tú" },
                            side = myColor,
                            timeMs = myTime,
                            unlimited = unlimited,
                            active = sideToMove == myColor,
                            isLowTime = myIsLowTime,
                            isStockfish = false,
                            photoBase64 = prefs.profilePhotoBase64,
                            compact = true
                        )
                    }
                    Box(modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                        PracticeExitFullscreenButton { onToggleFullscreen() }
                    }

                }
            } else if (landscape) {
                // Normal horizontal: relojes a la IZQUIERDA (arriba/abajo,
                // compactos como en pantalla completa), tablero a todo el alto
                // tocando los bordes superior e inferior, e historial +
                // botones a la derecha. Sin rail en el tablero para dar sitio
                // a los relojes; el panel se estrecha por debajo de 960dp y
                // desaparece por debajo de 580dp (niveles de Desktop).
                val screenW = maxWidth
                val clockW = when {
                    screenW >= 960.dp -> 190.dp
                    screenW >= 760.dp -> 170.dp
                    else -> 160.dp
                }
                val panelW = when {
                    screenW >= 960.dp -> 270.dp
                    screenW >= 760.dp -> 220.dp
                    screenW >= 580.dp -> 180.dp
                    else -> 0.dp
                }
                Row(
                    Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Relojes a la izquierda: Stockfish arriba, tú abajo.
                    Column(
                        Modifier
                            .width(clockW)
                            .fillMaxHeight()
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PracticeClockCard(
                            name = "Stockfish",
                            side = oppColor,
                            timeMs = oppTime,
                            unlimited = unlimited,
                            active = sideToMove == oppColor,
                            isLowTime = oppIsLowTime,
                            isStockfish = true,
                            photoBase64 = null,
                            compact = true
                        )
                        Spacer(Modifier.weight(1f))
                        PracticeClockCard(
                            name = playerName.ifBlank { "Tú" },
                            side = myColor,
                            timeMs = myTime,
                            unlimited = unlimited,
                            active = sideToMove == myColor,
                            isLowTime = myIsLowTime,
                            isStockfish = false,
                            photoBase64 = prefs.profilePhotoBase64,
                            compact = true
                        )
                    }
                    // Tablero central a todo el alto (toca arriba y abajo).
                    PracticeBoard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        snapshot = snapshot,
                        selection = selection,
                        onSquareTap = ::onSquareTap,
                        onClearSelection = ::clearSelection,
                        boardTheme = boardTheme,
                        pieceSet = pieceSet,
                        showCoordinates = showCoordinates,
                        playerColor = playerColor,
                        moveIndicators = moveIndicators,
                        premoves = premoves
                    )
                    // Columna derecha: cabecera, controles, pantalla completa,
                    // estado e historial de jugadas (panel fijo como Desktop).
                    if (panelW > 0.dp) {
                    Column(
                        Modifier.width(panelW).fillMaxHeight().verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Volver a la configuración de la práctica: en el
                        // tablero no hay barra de herramientas, así que este
                        // botón la sustituye y al volver ya se ve la barra
                        // inferior (Home, Perfil, Conexiones...).
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF12171D), RoundedCornerShape(2.dp))
                                .border(
                                    1.dp,
                                    Color(0xFF00CA02).copy(alpha = 0.55f),
                                    RoundedCornerShape(2.dp)
                                )
                                .clickable { forceSetup = true }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "CONFIGURACIÓN DE PARTIDA",
                                color = Color(0xFF00CA02),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                        }
                        PracticeHeader(
                            enabled = !thinking,
                            premoveEnabled = gameStarted && !paused && gameEnd == null,
                            strengthPercent = strengthPercent,
                            timeLabel = timeControl.label,
                            engineShort = if (prefs.engineType == AppPreferences.EngineType.CLOUD) "Nube" else "Local",
                            aiSpeed = prefs.aiSpeed,
                            onOpenSettings = onOpenSettings,
                            premoveMode = premoveMode,
                            onTogglePremoveMode = {
                                premoveMode = !premoveMode
                                prefs.setPremoveEnabled(premoveMode)
                            },
                            premoveCount = premoves.size
                        )
                        PracticeControlRow(
                            paused = paused,
                            gameOver = gameEnd != null,
                            onPause = ::togglePause,
                            onDraw = ::offerDraw,
                            onResign = ::resign,
                            onRestart = ::restartSame,
                            onRematch = ::rematchRandom
                        )
                        PracticeFullscreenButton(isFullscreen = false) { onToggleFullscreen() }
                        PracticeGameStatus(
                            gameEnd = gameEnd,
                            thinking = thinking,
                            sideToMove = sideToMove,
                            playerColor = playerColor,
                            error = error,
                            paused = paused
                        )
                        PracticeMoveList(
                            moves = sanHistory,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    }
                }
            } else if (isFullscreen) {
                // Vertical en pantalla completa: tablero tocando izquierda/
                // derecha, relojes arriba/abajo y salir arriba a la derecha.
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(Modifier.padding(horizontal = 8.dp)) {
                            PracticeClockCard(
                                name = "Stockfish",
                                side = oppColor,
                                timeMs = oppTime,
                                unlimited = unlimited,
                                active = sideToMove == oppColor,
                                isLowTime = oppIsLowTime,
                                isStockfish = true,
                                photoBase64 = null
                            )
                        }
                        PracticeBoard(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            snapshot = snapshot,
                            selection = selection,
                            onSquareTap = ::onSquareTap,
                            onClearSelection = ::clearSelection,
                            boardTheme = boardTheme,
                            pieceSet = pieceSet,
                            showCoordinates = showCoordinates,
                            playerColor = playerColor,
                            moveIndicators = moveIndicators,
                            premoves = premoves
                        )
                        Box(Modifier.padding(horizontal = 8.dp)) {
                            PracticeClockCard(
                                name = playerName.ifBlank { "Tú" },
                                side = myColor,
                                timeMs = myTime,
                                unlimited = unlimited,
                                active = sideToMove == myColor,
                                isLowTime = myIsLowTime,
                                isStockfish = false,
                                photoBase64 = prefs.profilePhotoBase64
                            )
                        }
                        // Volver a la configuración de la práctica (sustituye
                        // a la barra de herramientas, que está oculta aquí).
                        Box(Modifier.padding(horizontal = 8.dp)) {
                            PracticeBackToSetupButton { forceSetup = true }
                        }
                    }
                    Box(modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                        PracticeExitFullscreenButton { onToggleFullscreen() }
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.padding(horizontal = 8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PracticeHeader(
                                enabled = !thinking,
                                premoveEnabled = gameStarted && !paused && gameEnd == null,
                                strengthPercent = strengthPercent,
                                timeLabel = timeControl.label,
                            engineShort = if (prefs.engineType == AppPreferences.EngineType.CLOUD) "Nube" else "Local",
                                aiSpeed = prefs.aiSpeed,
                                onOpenSettings = onOpenSettings,
                                premoveMode = premoveMode,
                                onTogglePremoveMode = {
                                    premoveMode = !premoveMode
                                    prefs.setPremoveEnabled(premoveMode)
                                },
                                premoveCount = premoves.size
                            )
                            PracticeClockCard(
                                name = "Stockfish",
                                side = oppColor,
                                timeMs = oppTime,
                                unlimited = unlimited,
                                active = sideToMove == oppColor,
                                isLowTime = oppIsLowTime,
                                isStockfish = true,
                                photoBase64 = null,
                                slim = narrowPortrait
                            )
                        }
                    }
                    PracticeBoard(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        snapshot = snapshot,
                        selection = selection,
                        onSquareTap = ::onSquareTap,
                        onClearSelection = ::clearSelection,
                        boardTheme = boardTheme,
                        pieceSet = pieceSet,
                        showCoordinates = showCoordinates,
                        playerColor = playerColor,
                        moveIndicators = moveIndicators,
                        premoves = premoves
                    )
                    Box(Modifier.padding(horizontal = 8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PracticeClockCard(
                                name = playerName.ifBlank { "Tú" },
                                side = myColor,
                                timeMs = myTime,
                                unlimited = unlimited,
                                active = sideToMove == myColor,
                                isLowTime = myIsLowTime,
                                isStockfish = false,
                                photoBase64 = prefs.profilePhotoBase64,
                                slim = narrowPortrait
                            )
                            if (narrowPortrait) {
                                // Móvil vertical: ambos accesos en una sola fila para
                                // que el tablero conserve el máximo alto posible.
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Box(Modifier.weight(1f)) { PracticeFullscreenButton(isFullscreen = false) { onToggleFullscreen() } }
                                    Box(Modifier.weight(1f)) { PracticeBackToSetupButton { forceSetup = true } }
                                }
                            } else {
                                PracticeFullscreenButton(isFullscreen = false) { onToggleFullscreen() }
                                PracticeBackToSetupButton { forceSetup = true }
                            }
                            PracticeControlRow(
                                paused = paused,
                                gameOver = gameEnd != null,
                                onPause = ::togglePause,
                                onDraw = ::offerDraw,
                                onResign = ::resign,
                                onRestart = ::restartSame,
                                onRematch = ::rematchRandom
                            )
                            PracticeGameStatus(
                                gameEnd = gameEnd,
                                thinking = thinking,
                                sideToMove = sideToMove,
                                playerColor = playerColor,
                                error = error,
                                paused = paused,
                                slim = narrowPortrait
                            )
                        }
                    }
                }
            }

            // Paso 1 (solo): cuadro de comentario + botón Guardar.
            pendingSave?.let { rec ->
                SaveGameDialog(
                    record = rec,
                    compact = true,
                    onSave = { note ->
                        val annotated = rec.copy(annotation = note.trim())
                        savedAnnotation = note.trim()
                        try { GameHistoryStore.append(context, annotated) } catch (_: Exception) {}
                        coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            try {
                                com.bchess.android.data.rating.RatingService.getOrCreate(context).recordGame(annotated)
                            } catch (_: Exception) {}
                        }
                        pendingSave = null
                        showResult = true
                    },
                    onDiscard = {
                        pendingSave = null
                        showResult = true
                    }
                )
            }

            // Paso 2: panel normal de resultado (Victoria/Derrota/Tablas).
            if (pendingSave == null && showResult && gameEnd != null) {
                val end = gameEnd!!
                val localName = playerName
                val localC = playerColor ?: ChessColor.WHITE
                GameEndDialog(
                    end = end,
                    isHost = true,
                    tournamentActive = false,
                    tournamentFinished = false,
                    localName = localName,
                    remoteName = "Stockfish",
                    localPhotoBase64 = prefs.profilePhotoBase64,
                    remotePhotoBase64 = null,
                    winnerName = when (end.winner) {
                        null -> null
                        localC -> localName
                        else -> "Stockfish"
                    },
                    localColor = localC,
                    onNewGameSame = { showResult = false; restartSame() },
                    onNewGameRandom = { showResult = false; rematchRandom() },
                    onTournamentNext = { },
                    onBackToRoom = {
                        showResult = false
                        gameStarted = false
                        forceSetup = false
                        resetGame()
                    },
                    onReplayPgn = {
                        onReplay(buildCurrentRecord(end).copy(annotation = savedAnnotation))
                    },
                    onDismiss = {
                        showResult = false
                        gameStarted = false
                        forceSetup = false
                        resetGame()
                    }
                )
            }
        }
    }
}

/** Botón de acción grande y cuadrado con color semántico propio. */
@Composable
private fun PracticeActionButton(
    label: String,
    color: Color,
    filled: Boolean = false,
    enabled: Boolean = true,
    fontSize: androidx.compose.ui.unit.TextUnit = 16.sp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val square = RoundedCornerShape(2.dp)
    if (filled) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = square,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
        ) { Text(label, fontSize = fontSize, fontWeight = FontWeight.ExtraBold, maxLines = 1) }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier,
            shape = square,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, color.copy(alpha = 0.65f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = color.copy(alpha = 0.14f),
                contentColor = color
            )
        ) { Text(label, fontSize = fontSize, fontWeight = FontWeight.ExtraBold, maxLines = 1) }
    }
}

@Composable
private fun PracticeControlRow(
    paused: Boolean,
    gameOver: Boolean,
    onPause: () -> Unit,
    onDraw: () -> Unit,
    onResign: () -> Unit,
    onRestart: () -> Unit,
    onRematch: () -> Unit
) {
    // Responsive: en móvil (<600dp) 2 botones por fila y Rematch a todo ancho
    // para que nada se vea pequeño; en tablet/horizontal, 3 + 2 en filas anchas.
    // Cada función con su color: pausa=azul, tablas=ámbar, rendirse=rojo,
    // reiniciar=pizarra, rematch=verde sólido.
    val narrow = LocalConfiguration.current.screenWidthDp < 600
    val btnH = if (narrow) 56.dp else 72.dp
    val pauseColor = Color(0xFF6FB3FF)
    val drawColor = Color(0xFFF2C94C)
    val resignColor = Color(0xFFFF8A75)
    val restartColor = Color(0xFF9FB4C7)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (narrow) {
            // Móvil vertical: UNA sola fila con los 5 controles a todo ancho.
            // Así el tablero recupera casi todo el alto de la pantalla.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                PracticeActionButton(if (paused) "Reanudar" else "Pausar", pauseColor, enabled = !gameOver, fontSize = 13.sp, modifier = Modifier.weight(1f).height(btnH)) { onPause() }
                PracticeActionButton("Tablas", drawColor, enabled = !gameOver, fontSize = 13.sp, modifier = Modifier.weight(1f).height(btnH)) { onDraw() }
                PracticeActionButton("Rendirse", resignColor, enabled = !gameOver, fontSize = 13.sp, modifier = Modifier.weight(1f).height(btnH)) { onResign() }
                PracticeActionButton("Reiniciar", restartColor, fontSize = 13.sp, modifier = Modifier.weight(1f).height(btnH)) { onRestart() }
                PracticeActionButton("Rematch", Color(0xFF1F8A46), filled = true, fontSize = 13.sp, modifier = Modifier.weight(1f).height(btnH)) { onRematch() }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PracticeActionButton(if (paused) "Reanudar" else "Pausar", pauseColor, enabled = !gameOver, modifier = Modifier.weight(1f).height(btnH)) { onPause() }
                PracticeActionButton("Tablas", drawColor, enabled = !gameOver, modifier = Modifier.weight(1f).height(btnH)) { onDraw() }
                PracticeActionButton("Rendirse", resignColor, enabled = !gameOver, modifier = Modifier.weight(1f).height(btnH)) { onResign() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PracticeActionButton("Reiniciar", restartColor, modifier = Modifier.weight(1f).height(btnH)) { onRestart() }
                PracticeActionButton("Rematch", Color(0xFF1F8A46), filled = true, modifier = Modifier.weight(1f).height(btnH)) { onRematch() }
            }
        }
    }
}

@Composable
private fun PracticeSetup(
    installState: EngineInstallState,
    installed: Boolean,
    strengthPercent: Int,
    onStrengthChange: (Int) -> Unit,
    progressiveEnabled: Boolean,
    onProgressiveChange: (Boolean) -> Unit,
    progressiveWins: Int,
    aiSpeed: String,
    onAiSpeedChange: (String) -> Unit,
    timeControl: TimeControlOption,
    timeControls: List<TimeControlOption>,
    onTimeControlChange: (TimeControlOption) -> Unit,
    playerColor: ChessColor?,
    onPlayerColorChange: (ChessColor?) -> Unit,
    onBack: () -> Unit,
    onStart: () -> Unit,
    gameInProgress: Boolean,
    onBackToGame: () -> Unit,
    error: String?,
    saveHistory: Boolean,
    onSaveHistoryChange: (Boolean) -> Unit,
    engineType: AppPreferences.EngineType = AppPreferences.EngineType.CLOUD,
    onEngineTypeChange: (AppPreferences.EngineType) -> Unit = {},
    pieceSet: PieceSet
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(PracticeBg)) {
        val isTablet = maxWidth >= 600.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PracticeBg)
                // Scroll: en horizontal (tablet) el contenido supera el alto y
                // el botón "Comenzar partida" quedaba cortado/tapado abajo.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isTablet) 12.dp else 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(if (isTablet) 8.dp else 4.dp)
        ) {
            // Cabecera: responsive
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (isTablet) 12.dp else 6.dp)) {
                Text("VS IA · Stockfish", color = PracticeText, fontSize = if (isTablet) 20.sp else 17.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f), maxLines = 1)
                Box(Modifier.size(if (isTablet) 8.dp else 6.dp).background(if (installed) PracticeGreen else PracticeMuted, CircleShape))
                if (gameInProgress) {
                    Button(
                        onClick = onBackToGame,
                        modifier = Modifier.height(if (isTablet) 48.dp else 44.dp),
                        shape = RoundedCornerShape(0.dp),
                        contentPadding = PaddingValues(horizontal = if (isTablet) 12.dp else 8.dp, vertical = if (isTablet) 4.dp else 2.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5B9DF9).copy(alpha = 0.18f), contentColor = Color(0xFF93C5FD)),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
                    ) {
                        Text("Volver", fontWeight = FontWeight.Bold, fontSize = if (isTablet) 14.sp else 13.sp, maxLines = 1)
                    }
                }
            }
            PracticeEngineTypePicker(
                selected = engineType,
                onSelect = onEngineTypeChange,
                isTablet = isTablet
            )
             PracticeLevel(strengthPercent, onStrengthChange, enabled = installed, isTablet = isTablet)
            PracticeSpeed(selected = aiSpeed, onSelect = onAiSpeedChange, enabled = installed, isTablet = isTablet)
            PracticeProgressive(
                enabled = progressiveEnabled,
                wins = progressiveWins,
                onToggle = onProgressiveChange
            )
            // Tiempo - botón grande cuadrado 30dp
            PracticeTimeControlCard(
                timeControl = timeControl,
                timeControls = timeControls,
                onTimeControlChange = onTimeControlChange,
                enabled = installed,
                isTablet = isTablet
            )
            // Color - botones grandes cuadrados 30dp con feedback de selección
            PracticeColorPicker(
                selectedColor = playerColor,
                onSelect = onPlayerColorChange,
                installed = installed,
                isTablet = isTablet,
                pieceSet = pieceSet
            )
            // Guardar historial - switch con texto
            PracticeSaveHistoryToggle(
                checked = saveHistory,
                onCheckedChange = onSaveHistoryChange,
                enabled = installed,
                isTablet = isTablet
            )
            if (error != null) {
                Text(error, color = PracticeRed, fontSize = if (isTablet) 11.sp else 10.sp, maxLines = 1)
            }
            // Botón "Comenzar partida": oscuro, cuadrado y grande
            Button(
                onClick = onStart,
                enabled = installed,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isTablet) 72.dp else 64.dp),
                shape = PracticeShape,
                border = androidx.compose.foundation.BorderStroke(
                    1.5.dp,
                    if (installed) PracticeGreen.copy(alpha = 0.55f) else PracticeLine2
                ),
                contentPadding = PaddingValues(horizontal = if (isTablet) 16.dp else 8.dp, vertical = if (isTablet) 6.dp else 2.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (installed) Color(0xFF0C1A12) else PracticeLine,
                    contentColor = if (installed) PracticeGreen else PracticeMuted,
                    disabledContainerColor = PracticeLine,
                    disabledContentColor = PracticeMuted
                )
            ) {
                Text(
                    "COMENZAR PARTIDA",
                    fontSize = if (isTablet) 19.sp else 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PracticeHeader(
    enabled: Boolean, // para botón de ajustes (se desactiva mientras piensa Stockfish)
    premoveEnabled: Boolean, // para toggle premove (siempre activo si hay partida en curso)
    strengthPercent: Int,
    timeLabel: String,
    aiSpeed: String = AiSpeed.NORMAL,
    engineShort: String = "",
    onOpenSettings: () -> Unit,
    premoveMode: Boolean,
    onTogglePremoveMode: () -> Unit,
    premoveCount: Int
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("VS IA", color = PracticeText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            // Info mínima: solo fuerza, tiempo y motor (nube/local)
            Text(
                listOf("$strengthPercent%", timeLabel, engineShort).filter { it.isNotBlank() }.joinToString(" · "),
                color = PracticeMuted,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
        // Botón premove: grande y cuadrado
        Box(
            modifier = Modifier
                .size(if (LocalConfiguration.current.screenWidthDp < 600) 54.dp else 68.dp)
                .background(if (premoveMode) PracticeGreenBg else Color(0xFF8B5CF6).copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                .border(1.5.dp, if (premoveMode) PracticeGreen else Color(0xFF8B5CF6).copy(alpha = 0.55f), RoundedCornerShape(2.dp))
                .clickable(enabled = premoveEnabled) { onTogglePremoveMode() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.SkipNext,
                contentDescription = if (premoveMode) "Premueve activado" else "Premueve desactivado",
                tint = if (premoveMode) Color(0xFF3DDC97) else Color(0xFFC4B5FD),
                modifier = Modifier.size(34.dp)
            )
        }
        if (premoveCount > 0) {
            Box(
                modifier = Modifier
                    .background(Color(0xFF1A2E1F), RoundedCornerShape(2.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text("$premoveCount", color = Color(0xFF3DDC97), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        // Botón ajustes: grande y cuadrado
        Box(
            modifier = Modifier
                .size(if (LocalConfiguration.current.screenWidthDp < 600) 54.dp else 68.dp)
                .background(if (enabled) PracticeGold.copy(alpha = 0.14f) else PracticeCard2, RoundedCornerShape(2.dp))
                .border(1.5.dp, if (enabled) PracticeGold.copy(alpha = 0.65f) else PracticeLine2, RoundedCornerShape(2.dp))
                .clickable(enabled = enabled) { onOpenSettings() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Settings,
                contentDescription = "Configuración global",
                tint = if (enabled) PracticeGold else PracticeMuted,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

/** Botón rectangular de pantalla completa (normal) / salir (completa). */
@Composable
private fun PracticeFullscreenButton(isFullscreen: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (LocalConfiguration.current.screenWidthDp < 600) 54.dp else 64.dp)
            .background(Color(0xFF6366F1).copy(alpha = 0.16f), RoundedCornerShape(2.dp))
            .border(
                1.5.dp,
                Color(0xFF818CF8).copy(alpha = 0.65f),
                RoundedCornerShape(2.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (isFullscreen) "Salir pantalla completa" else "Pantalla completa",
            color = Color(0xFFA5B4FC),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** Botón "Configuración de partida": vuelve al setup de la práctica. */
@Composable
private fun PracticeBackToSetupButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (LocalConfiguration.current.screenWidthDp < 600) 54.dp else 64.dp)
            .background(Color(0xFF00CA02).copy(alpha = 0.13f), RoundedCornerShape(2.dp))
            .border(1.5.dp, Color(0xFF00CA02).copy(alpha = 0.65f), RoundedCornerShape(2.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "CONFIGURACIÓN DE PARTIDA",
            color = Color(0xFF4ADE80),
            fontSize = if (LocalConfiguration.current.screenWidthDp < 600) 12.5.sp else 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}

/** Botón "×" de salida usado en pantalla completa (esquina superior derecha). */
@Composable
private fun PracticeExitFullscreenButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(Color(0xFF12171D), RoundedCornerShape(2.dp))
            .border(1.dp, PracticeLine, RoundedCornerShape(2.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text("×", color = Color(0xFFC9D2DE), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PracticeClockCard(
    name: String,
    side: ChessColor,
    timeMs: Long,
    unlimited: Boolean,
    active: Boolean,
    isLowTime: Boolean,
    isStockfish: Boolean,
    photoBase64: String?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    slim: Boolean = false
) {
    val sideLabel = if (side == ChessColor.WHITE) "BLANCAS" else "NEGRAS"
    val avatarBitmap = remember(photoBase64, isStockfish) {
        if (isStockfish) null else try {
            photoBase64?.substringAfter("base64,", photoBase64)?.takeIf { it.isNotBlank() }?.let {
                val bytes = android.util.Base64.decode(it, android.util.Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        }
    }

    // Cuenta atrás estilo Chess.com: verde > 20 s · ámbar ≤ 20 s · rojo ≤ 10 s.
    // Se deriva del reloj REAL (ClockManager), sin un segundo temporizador.
    val isCritical = isLowTime || (timeMs in 1..10_000L)
    val isWarn = !isCritical && timeMs in 1..20_000L

    val bgColor = when {
        isCritical -> PracticeRedBg
        isWarn -> Color(0xFF241A0C)
        active -> PracticeGreenBg
        else -> PracticeCard
    }
    val borderColor = when {
        isCritical -> PracticeRed
        isWarn -> PracticeGold
        active -> PracticeGreen
        else -> PracticeLine
    }
    val nameColor = when {
        isCritical -> PracticeRed
        isWarn -> PracticeGold
        active -> PracticeGreenSoft
        else -> PracticeText
    }
    val timeColor = when {
        isCritical -> PracticeRed
        isWarn -> PracticeGold
        active -> PracticeGreen
        else -> PracticeText
    }

    if (slim) {
        // Slim (móvil vertical): una sola fila baja para que el tablero ocupe
        // todo el ancho disponible sin que los relojes le roben el alto.
        Row(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .background(bgColor, RoundedCornerShape(2.dp))
                .border(1.5.dp, borderColor, RoundedCornerShape(2.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (isStockfish) PracticeGold.copy(alpha = 0.12f) else Color(0xFF15251D))
                    .border(1.5.dp, if (isStockfish) PracticeGold.copy(alpha = 0.6f) else borderColor.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isStockfish) {
                    Image(
                        painter = painterResource(com.bchess.android.R.drawable.stockfish_fish),
                        contentDescription = "Stockfish",
                        modifier = Modifier.size(24.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else if (avatarBitmap != null) {
                    Image(
                        painter = BitmapPainter(avatarBitmap),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = (name.firstOrNull() ?: 'T').uppercaseChar().toString(),
                        color = nameColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Text(
                name,
                color = nameColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (unlimited) "∞" else formatClock(timeMs),
                color = timeColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        return
    }

    if (compact) {
        // Compacta (pantalla completa): avatar+nombre arriba y reloj grande
        // debajo, para que el nombre no se corte en tarjetas estrechas.
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(bgColor, RoundedCornerShape(12.dp))
                .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isStockfish) PracticeGold.copy(alpha = 0.12f) else Color(0xFF15251D))
                        .border(
                            1.5.dp,
                            if (isStockfish) PracticeGold.copy(alpha = 0.6f) else borderColor.copy(alpha = 0.7f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isStockfish) {
                        Image(
                            painter = painterResource(com.bchess.android.R.drawable.stockfish_fish),
                            contentDescription = "Stockfish",
                            modifier = Modifier.size(28.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else if (avatarBitmap != null) {
                        Image(
                            painter = BitmapPainter(avatarBitmap),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = (name.firstOrNull() ?: 'T').uppercaseChar().toString(),
                            color = nameColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        name,
                        color = nameColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        sideLabel,
                        color = PracticeMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    )
                }
            }
            Text(
                text = if (unlimited) "∞" else formatClock(timeMs),
                color = timeColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(bgColor, RoundedCornerShape(12.dp))
            .border(
                1.5.dp,
                borderColor,
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (isStockfish) PracticeGold.copy(alpha = 0.12f) else Color(0xFF15251D))
                .border(
                    1.5.dp,
                    if (isStockfish) PracticeGold.copy(alpha = 0.6f) else borderColor.copy(alpha = 0.7f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isStockfish) {
                Image(
                    painter = painterResource(com.bchess.android.R.drawable.stockfish_fish),
                    contentDescription = "Stockfish",
                    modifier = Modifier.size(28.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else if (avatarBitmap != null) {
                Image(
                    painter = BitmapPainter(avatarBitmap),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text = (name.firstOrNull() ?: 'T').uppercaseChar().toString(),
                    color = nameColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                name,
                color = nameColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(
                sideLabel,
                color = PracticeMuted,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            )
        }

        Text(
            text = if (unlimited) "∞" else formatClock(timeMs),
            color = timeColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun StockfishPresentation() {
    Row(
        modifier = Modifier.fillMaxWidth().background(PracticeCard, RoundedCornerShape(12.dp))
            .border(1.dp, PracticeLine, RoundedCornerShape(12.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Image(
            painter = painterResource(com.bchess.android.R.drawable.stockfish_fish),
            contentDescription = "Stockfish",
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Crop
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Stockfish", color = PracticeText, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "Tu rival de práctica. Ajusta su fuerza de 0% a 100%.",
                color = PracticeMuted, fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun EngineStatusRow(
    installState: EngineInstallState,
    installed: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(PracticeCard, RoundedCornerShape(12.dp))
            .border(1.dp, PracticeLine, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(com.bchess.android.R.drawable.stockfish_fish),
            contentDescription = "Stockfish",
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.width(8.dp))
        // Solo indicador de estado, sin texto "Listo"
        Box(Modifier.size(7.dp).background(if (installed) PracticeGreen else PracticeMuted, CircleShape))
    }
}

/**
 * Selector de motor: NUBE (API Lichess, prioritaria) vs LOCAL.
 * Botones grandes y cuadrados. Si la nube no responde, el motor híbrido
 * cae a local automáticamente sin interrumpir la partida.
 */
@Composable
private fun PracticeEngineTypePicker(
    selected: AppPreferences.EngineType,
    onSelect: (AppPreferences.EngineType) -> Unit,
    isTablet: Boolean = false
) {
    val square = RoundedCornerShape(2.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PracticeCard2, square)
            .border(1.dp, PracticeLine2, square)
            .padding(if (isTablet) 8.dp else 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("Motor", color = PracticeText, fontWeight = FontWeight.Bold, fontSize = if (isTablet) 14.sp else 13.sp, maxLines = 1)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            AppPreferences.EngineType.entries.forEach { type ->
                val sel = type == selected
                // Cada motor con su color: nube=celeste, local=verde
                val accent = if (type == AppPreferences.EngineType.CLOUD) Color(0xFF38BDF8) else PracticeGreen
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isTablet) 68.dp else 60.dp)
                        .background(if (sel) accent.copy(alpha = 0.18f) else PracticeBg, square)
                        .border(1.5.dp, if (sel) accent else PracticeLine2, square)
                        .clickable { onSelect(type) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (type == AppPreferences.EngineType.CLOUD) "NUBE (API)" else "LOCAL",
                        color = if (sel) accent else PracticeMuted,
                        fontSize = if (isTablet) 16.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PracticeLevel(strengthPercent: Int, onStrengthChange: (Int) -> Unit, enabled: Boolean, isTablet: Boolean = false) {
    val levelName = strengthLevelName(strengthPercent)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PracticeCard2, PracticeShape)
            .border(1.dp, PracticeLine2, PracticeShape)
            .padding(if (isTablet) 8.dp else 5.dp),
        verticalArrangement = Arrangement.spacedBy(if (isTablet) 4.dp else 3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (isTablet) 2.dp else 1.dp)) {
                Text(
                    "Fuerza",
                    color = PracticeText,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isTablet) 14.sp else 13.sp,
                    maxLines = 1
                )
            }
            Text(
                "$strengthPercent%",
                color = PracticeGold,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (isTablet) 17.sp else 15.sp,
                maxLines = 1
            )
        }
        Slider(
            value = strengthPercent.toFloat(),
            onValueChange = { onStrengthChange(it.roundToInt()) },
            valueRange = 0f..100f,
            steps = 99,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().height(if (isTablet) 44.dp else 38.dp),
            colors = SliderDefaults.colors(
                thumbColor = PracticeText,
                activeTrackColor = PracticeText,
                inactiveTrackColor = PracticeLine2,
                disabledThumbColor = PracticeMuted,
                disabledActiveTrackColor = PracticeMuted,
                disabledInactiveTrackColor = PracticeLine
            )
        )
    }
}

@Composable
private fun PracticeSpeed(selected: String, onSelect: (String) -> Unit, enabled: Boolean, isTablet: Boolean = false) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PracticeCard2, PracticeShape)
            .border(1.dp, PracticeLine2, PracticeShape)
            .padding(if (isTablet) 8.dp else 5.dp),
        verticalArrangement = Arrangement.spacedBy(if (isTablet) 4.dp else 3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (isTablet) 2.dp else 1.dp)) {
                Text(
                    "Velocidad",
                    color = PracticeText,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isTablet) 14.sp else 13.sp,
                    maxLines = 1
                )
            }
            Text(
                AiSpeed.labelEs(selected),
                color = PracticeText,
                fontWeight = FontWeight.Bold,
                fontSize = if (isTablet) 10.sp else 10.sp,
                maxLines = 1
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(if (isTablet) 5.dp else 3.dp), modifier = Modifier.fillMaxWidth()) {
            AiSpeed.ALL.forEach { id ->
                val selectedChip = id == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (isTablet) 60.dp else 54.dp)
                        .clip(PracticeShape)
                        .background(if (selectedChip) PracticeGold.copy(alpha = 0.18f) else PracticeBg)
                        .border(
                            1.5.dp,
                            if (selectedChip) PracticeGold else PracticeLine2,
                            PracticeShape
                        )
                        .clickable(enabled = enabled) { onSelect(id) }
                        .padding(vertical = if (isTablet) 4.dp else 3.dp, horizontal = if (isTablet) 4.dp else 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        AiSpeed.labelEs(id),
                        color = if (selectedChip) PracticeGold else PracticeMuted,
                        fontSize = if (isTablet) 13.sp else 12.sp,
                        fontWeight = if (selectedChip) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun strengthBandIndex(percent: Int): Int = when (percent) {
    in 0..15 -> 0
    in 16..27 -> 1
    in 28..50 -> 2
    in 51..70 -> 3
    in 71..85 -> 4
    else -> 5
}

private val STRENGTH_BANDS = listOf(
    "Principiante" to 0..15,
    "Aficionado" to 16..27,
    "Intermedio" to 28..50,
    "Avanzado" to 51..70,
    "Experto" to 71..85,
    "Muy difícil" to 86..100
)

private fun strengthBandRange(percent: Int): String =
    STRENGTH_BANDS.firstOrNull { percent in it.second }?.second?.let { "${it.first}-${it.last}%" } ?: ""

@Composable
private fun PracticeProgressive(
    enabled: Boolean,
    wins: Int,
    onToggle: (Boolean) -> Unit,
    isTablet: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PracticeCard2, PracticeShape)
            .border(1.dp, if (enabled) PracticeText else PracticeLine2, PracticeShape)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            "Progresiva · $wins/$PROGRESSIVE_WINS_NEEDED",
            color = PracticeText,
            fontSize = if (isTablet) 14.sp else 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            modifier = Modifier.height(if (isTablet) 36.dp else 28.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = PracticeGreen,
                checkedTrackColor = PracticeGreenBg,
                uncheckedThumbColor = PracticeMuted,
                uncheckedTrackColor = PracticeLine
            )
        )
        if (enabled) {
            LinearProgressIndicator(
                progress = { (wins.toFloat() / PROGRESSIVE_WINS_NEEDED).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = PracticeText,
                trackColor = PracticeLine2
            )
        }
    }
}

@Composable
private fun PracticeBoard(
    modifier: Modifier,
    snapshot: com.bchess.android.core.BoardSnapshot,
    selection: BoardSelection,
    onSquareTap: (Int) -> Unit,
    onClearSelection: () -> Unit,
    boardTheme: BoardTheme,
    pieceSet: PieceSet,
    showCoordinates: Boolean,
    playerColor: ChessColor?,
    moveIndicators: Boolean,
    highlightLastMove: Boolean = false,
    premoves: List<Pair<Int, Int>> = emptyList()
) {
    val perspective = playerColor ?: ChessColor.WHITE
    BoxWithConstraints(modifier.clickable { onClearSelection() }, contentAlignment = Alignment.Center) {
        ChessBoard(
            snapshot = snapshot,
            perspective = perspective,
            selection = selection,
            onSquareTap = onSquareTap,
            onClearSelection = onClearSelection,
            modifier = Modifier.size(minOf(maxWidth, maxHeight)),
            theme = boardTheme,
            pieceSet = pieceSet,
            showMoveIndicators = moveIndicators,
            showCoordinates = showCoordinates,
            premoves = premoves
        )
    }
}

/** Historial de jugadas de la partida (SAN) en filas numeradas. */
@Composable
private fun PracticeMoveList(moves: List<String>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PracticeCard, RoundedCornerShape(6.dp))
            .border(1.dp, PracticeLine, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            "JUGADAS",
            color = PracticeMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(Modifier.height(6.dp))
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            if (moves.isEmpty()) {
                Text("Sin jugadas todavía", color = PracticeMuted, fontSize = 11.sp)
            } else {
                moves.chunked(2).forEachIndexed { index, pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${index + 1}.",
                            color = PracticeMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.width(26.dp)
                        )
                        Text(
                            pair[0],
                            color = PracticeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            pair.getOrElse(1) { "" },
                            color = PracticeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticeGameStatus(
    gameEnd: GameEnd?,
    thinking: Boolean,
    sideToMove: ChessColor,
    playerColor: ChessColor?,
    error: String?,
    paused: Boolean = false,
    slim: Boolean = false
) {
    val perspective = playerColor ?: ChessColor.WHITE
    val message = when {
        gameEnd != null -> gameEnd.message
        paused -> "Partida en pausa"
        sideToMove == perspective -> "Tu turno"
        thinking -> "Stockfish pensando…"
        else -> "Turno de Stockfish"
    }
    // IMPORTANTE: este panel NO debe usar `weight` en su interior.
    // El `Surface` envuelve el contenido (altura = contenido), pero el texto con
    // `Modifier.weight(1f)` se expandía a toda la altura disponible de la
    // columna, el Surface crecía con él y el tablero (que es `weight(1f)` y se
    // mide el último) se quedaba con 0 px: el tablero DESAPARECÍA al jugarse
    // Stockfish y el reloj/nombre del jugador subían de sitio.
    //
    // Además el panel se dibuja SIEMPRE (altura constante) para que el tablero
    // no cambie de tamaño al entrar/salir el estado "pensando" (parpadeo).
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (slim) 2.dp else 12.dp),
        color = PracticeCard,
        border = androidx.compose.foundation.BorderStroke(1.dp, PracticeLine)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = if (slim) 5.dp else 7.dp)) {
            Text(
                message,
                color = if (gameEnd != null) PracticeGold else PracticeText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            // Altura reservada para el error: el panel mantiene SIEMPRE la misma
            // altura, así el tablero nunca cambia de tamaño (ni desaparece).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (slim && error == null) 0.dp else 13.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (error != null) {
                    Text(error, color = PracticeRed, fontSize = 10.sp, maxLines = 2)
                }
            }
        }
    }
}

/** Botón cuadrado grande para seleccionar tiempo (con reloj personalizado). */
@Composable
private fun PracticeTimeControlCard(
    timeControl: TimeControlOption,
    timeControls: List<TimeControlOption>,
    onTimeControlChange: (TimeControlOption) -> Unit,
    enabled: Boolean,
    isTablet: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    var showCustom by remember { mutableStateOf(false) }
    val fontSize = if (isTablet) 15.sp else 13.sp
    // Ancho real del botón: el menú se ancla a él (misma anchura, bajo el
    // botón) en vez de abrirse pegado al borde izquierdo de la pantalla.
    var menuWidthPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isTablet) 60.dp else 52.dp)
                .onGloballyPositioned { menuWidthPx = it.size.width },
            shape = RoundedCornerShape(2.dp),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, PracticeGold.copy(alpha = 0.55f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = PracticeGold.copy(alpha = 0.10f),
                contentColor = PracticeText
            )
        ) {
            Text(timeControl.label, color = if (enabled) PracticeText else PracticeMuted, fontSize = fontSize, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.size(8.dp))
            Icon(Icons.Outlined.ExpandMore, null, tint = PracticeText)
        }

        val buttonWidthDp = if (menuWidthPx > 0) with(density) { menuWidthPx.toDp() } else 280.dp
        val menuWidthDp = minOf(buttonWidthDp, 420.dp)
        val menuXOffset = ((buttonWidthDp - menuWidthDp) / 2f).coerceAtLeast(0.dp)
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = androidx.compose.ui.unit.DpOffset(menuXOffset, 4.dp),
            modifier = Modifier.width(menuWidthDp).heightIn(max = 400.dp)
        ) {
            timeControls.forEach { option ->
                val selected = option.label == timeControl.label
                DropdownMenuItem(
                    onClick = {
                        if (enabled) onTimeControlChange(option)
                        expanded = false
                    },
                    text = {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                option.label,
                                color = if (enabled) if (selected) PracticeGreen else PracticeText else PracticeMuted,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                )
            }
            // Reloj personalizado: minutos + incremento a elegir
            DropdownMenuItem(
                onClick = {
                    expanded = false
                    showCustom = true
                },
                enabled = enabled,
                text = {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Settings, null, tint = PracticeGold, modifier = Modifier.size(20.dp))
                        Text(
                            "Personalizado…",
                            color = PracticeGold,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
        }
    }

    if (showCustom) {
        PracticeCustomClockDialog(
            initialMinutes = if (timeControl.timeMs > 0) (timeControl.timeMs / 60_000).toInt().coerceIn(1, 120) else 10,
            initialIncrement = (timeControl.incrementMs / 1_000).toInt().coerceIn(0, 30),
            onDismiss = { showCustom = false },
            onConfirm = { minutes, increment ->
                showCustom = false
                if (enabled) {
                    onTimeControlChange(
                        TimeControlOption(
                            label = "$minutes + $increment",
                            timeMs = minutes * 60_000L,
                            incrementMs = increment * 1_000L
                        )
                    )
                }
            }
        )
    }
}

/** Diálogo de reloj personalizado: minutos e incremento con botones grandes cuadrados. */
@Composable
private fun PracticeCustomClockDialog(
    initialMinutes: Int,
    initialIncrement: Int,
    onDismiss: () -> Unit,
    onConfirm: (minutes: Int, incrementSeconds: Int) -> Unit
) {
    var minutes by remember { mutableStateOf(initialMinutes.coerceIn(1, 120)) }
    var increment by remember { mutableStateOf(initialIncrement.coerceIn(0, 30)) }
    val square = RoundedCornerShape(2.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().imePadding().padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .background(PracticeCard2, square)
                    .border(1.dp, PracticeLine2, square)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Reloj personalizado", color = PracticeText, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("$minutes + $increment", color = PracticeMuted, fontSize = 13.sp)

                ClockCustomStepper(
                    label = "Minutos",
                    value = minutes,
                    onChange = { minutes = it.coerceIn(1, 120) }
                )
                ClockCustomStepper(
                    label = "Incremento (s)",
                    value = increment,
                    onChange = { increment = it.coerceIn(0, 30) }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = square,
                        border = androidx.compose.foundation.BorderStroke(1.dp, PracticeLine2),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PracticeText)
                    ) { Text("Cancelar", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { onConfirm(minutes, increment) },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = square,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0C1A12),
                            contentColor = PracticeGreen
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, PracticeGreen.copy(alpha = 0.55f)),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
                    ) { Text("Aplicar", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold) }
                }
            }
        }
    }
}

@Composable
private fun ClockCustomStepper(label: String, value: Int, onChange: (Int) -> Unit) {
    val square = RoundedCornerShape(2.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PracticeCard, square)
            .border(1.dp, PracticeLine, square)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(label, color = PracticeText, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(52.dp)
                .background(PracticeCard2, square)
                .border(1.dp, PracticeLine2, square)
                .clickable { onChange(value - 1) },
            contentAlignment = Alignment.Center
        ) { Text("−", color = PracticeText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) }
        Text("$value", color = PracticeText, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(52.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Box(
            modifier = Modifier
                .size(52.dp)
                .background(PracticeCard2, square)
                .border(1.dp, PracticeLine2, square)
                .clickable { onChange(value + 1) },
            contentAlignment = Alignment.Center
        ) { Text("+", color = PracticeText, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

/** Selector de color con iconos de pieza (rey blanco/negro y aleatorio). */
@Composable
private fun PracticeColorPicker(
    selectedColor: ChessColor?,
    onSelect: (ChessColor?) -> Unit,
    installed: Boolean,
    isTablet: Boolean = false,
    pieceSet: PieceSet = PieceSet.DEFAULT
) {
    val size = if (isTablet) 72.dp else 60.dp
    val fontSize = if (isTablet) 10.sp else 9.sp
    val headerSize = if (isTablet) 14.sp else 13.sp
    val padding = if (isTablet) 8.dp else 5.dp
    val space = if (isTablet) 8.dp else 4.dp
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PracticeCard2, PracticeShape)
            .border(1.dp, PracticeLine2, PracticeShape)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(if (isTablet) 4.dp else 3.dp)
    ) {
        Text(
            "Color",
            color = PracticeText,
            fontWeight = FontWeight.Bold,
            fontSize = headerSize
        )
        Row(horizontalArrangement = Arrangement.spacedBy(space)) {
            ChessColor.values().forEach { color ->
                val selected = color == selectedColor
                val bgColor = if (installed) {
                    if (selected) PracticeGreenBg else PracticeBg
                } else {
                    PracticeBg
                }
                val textColor = if (installed) {
                    if (selected) PracticeGreen else PracticeText
                } else {
                    PracticeMuted
                }
                
                Box(
                    Modifier.size(size)
                        .background(bgColor, PracticeShape)
                        .border(1.dp, if (selected) PracticeGreen else PracticeLine2, PracticeShape)
                        .clickable { if (installed) onSelect(color) },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(
                            pieceResource(
                                LocalContext.current,
                                Piece(PieceType.KING, color),
                                pieceSet
                            )
                        ),
                        contentDescription = if (color == ChessColor.WHITE) "Blancas" else "Negras",
                        modifier = Modifier.size(if (isTablet) 48.dp else 40.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            }
            val noneSelected = selectedColor == null
            Box(
                Modifier.size(size)
                    .background(if (noneSelected) PracticeGreenBg else PracticeBg, PracticeShape)
                    .border(1.dp, if (noneSelected) PracticeGreen else PracticeLine2, PracticeShape)
                    .clickable { if (installed) onSelect(null) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.Shuffle,
                    contentDescription = "Aleatorio",
                    tint = if (installed) if (noneSelected) PracticeGreen else PracticeText else PracticeMuted,
                    modifier = Modifier.size(if (isTablet) 38.dp else 32.dp)
                )
            }
        }
    }
}

/** Toggle para guardar historial de partidas (switch con texto) */
@Composable
private fun PracticeSaveHistoryToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean,
    isTablet: Boolean = false
) {
    val padding = if (isTablet) 8.dp else 5.dp
    val fontSize = if (isTablet) 11.sp else 10.sp
    val descSize = if (isTablet) 9.sp else 8.sp
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PracticeCard2, PracticeShape)
            .border(1.dp, PracticeLine2, PracticeShape)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(if (isTablet) 4.dp else 3.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Guardar historial",
                color = PracticeText,
                fontWeight = FontWeight.Bold,
                fontSize = if (isTablet) 14.sp else 13.sp
            )
            Switch(
                checked = checked,
                onCheckedChange = { if (enabled) onCheckedChange(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PracticeGreen,
                    checkedTrackColor = PracticeGreenBg,
                    uncheckedThumbColor = PracticeMuted,
                    uncheckedTrackColor = PracticeLine
                )
            )
        }
    }
}