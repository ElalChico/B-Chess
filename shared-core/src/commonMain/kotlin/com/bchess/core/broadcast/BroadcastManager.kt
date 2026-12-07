package com.bchess.core.broadcast

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Motor de transmisión/espectador, común a Android, web y escritorio.
 *
 * Reglas de diseño:
 * - **Cero interferencia**: la partida en curso (P2P, Bluetooth, LAN o
 *   Stockfish) no se toca. Si el canal de transmisión falla, solo se actualiza
 *   [state] y la partida sigue.
 * - **Un solo sentido claro**: [startBroadcast] emite; [joinAsSpectator]
 *   recibe. El mismo canal sirve para ambos (el emisor responde con
 *   `joinAck`).
 * - **Tolerancia a versiones**: los mensajes que no se entienden se ignoran.
 */
class BroadcastManager(
    /** Transporte de transmisión (independiente del de la partida). */
    private val transportProvider: () -> BroadcastTransport? = { null },
    /** Estado actual de la partida, para reenviarlo a quien se une. */
    private val snapshotProvider: () -> BroadcastSnapshot? = { null },
    /** Reloj del sistema (inyectable para tests). */
    private val now: () -> Long = { System.currentTimeMillis() }
) {

    private val _state = MutableStateFlow<BroadcastState>(BroadcastState.Idle)
    val state: StateFlow<BroadcastState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BroadcastEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<BroadcastEvent> = _events.asSharedFlow()

    /** Configuración activa. */
    var config: BroadcastConfig = BroadcastConfig()
        private set

    /** Información del stream que emitimos o miramos. */
    var streamInfo: BroadcastStreamInfo? = null
        private set

    /** Espectadores conectados (solo en modo emisor). */
    private val spectators = mutableSetOf<String>()

    /** Último estado completo conocido (tablero, historial y relojes). */
    private var lastSnapshot: BroadcastSnapshot? = null

    /** Nombre local usado al salir de un stream como espectador. */
    private var localSpectatorName: String = "Espectador"

    val spectatorCount: Int get() = spectators.size

    // ------------------------------------------------------------------
    // Emisor
    // ------------------------------------------------------------------

    /**
     * Empieza a transmitir la partida indicada.
     *
     * @return true si el canal está listo y se ha anunciado el stream.
     */
    fun startBroadcast(info: BroadcastStreamInfo, cfg: BroadcastConfig): Boolean {
        if (!cfg.enabled) return false
        val transport = transportProvider()
        if (transport == null || !transport.isOpen) {
            _state.value = BroadcastState.Error("No hay canal de transmisión disponible")
            return false
        }
        config = cfg.copy(role = BroadcastRole.BROADCASTER)
        streamInfo = info
        spectators.clear()
        _state.value = BroadcastState.Preparing(info)
        val sent = send(BroadcastStart(
            streamId = info.streamId,
            broadcasterName = info.broadcasterName,
            whiteName = info.whiteName,
            blackName = info.blackName,
            gameMode = info.gameMode,
            initialFen = info.initialFen,
            timeMs = info.timeMs,
            incrementMs = info.incrementMs,
            startedAt = info.startedAt
        ))
        if (!sent) {
            _state.value = BroadcastState.Error("No se pudo iniciar la transmisión")
            return false
        }
        _state.value = BroadcastState.Live(info, 0, cfg.targets)
        return true
    }

    /** Publica una jugada. Si falla el canal, la partida sigue normal. */
    fun publishMove(
        ply: Int,
        from: Int,
        to: Int,
        promotion: String = "",
        san: String = "",
        uci: String = "",
        fen: String = ""
    ) {
        val info = streamInfo ?: return
        send(BroadcastMove(
            streamId = info.streamId,
            ply = ply,
            from = from,
            to = to,
            promotion = promotion,
            san = san,
            uci = uci,
            fen = fen,
            ts = now()
        ))
    }

    /** Publica un snapshot completo (por ejemplo, al comenzar una revancha). */
    fun publishSnapshot(snapshot: BroadcastSnapshot) {
        val info = streamInfo ?: return
        if (snapshot.streamId != info.streamId) return
        lastSnapshot = snapshot
        send(snapshot)
    }

    /** Publica el estado de los relojes. */
    fun publishClock(whiteMs: Long, blackMs: Long, sideToMove: String, paused: Boolean = false) {
        val info = streamInfo ?: return
        send(BroadcastClock(
            streamId = info.streamId,
            whiteMs = whiteMs,
            blackMs = blackMs,
            sideToMove = sideToMove,
            paused = paused,
            ts = now()
        ))
    }

    /** Publica el fin de la partida (con PGN para el historial). */
    fun publishEnd(result: String, reason: String = "", finalFen: String = "", pgn: String = "") {
        val info = streamInfo ?: return
        send(BroadcastEnd(
            streamId = info.streamId,
            result = result,
            reason = reason,
            finalFen = finalFen,
            pgn = pgn,
            ts = now()
        ))
        val state = _state.value
        if (state is BroadcastState.Live) {
            _state.value = state.copy(spectatorCount = spectators.size)
        }
    }

    /** Corta la transmisión (la partida en curso sigue). */
    fun stopBroadcast(reason: String = "Transmisión finalizada") {
        val transport = transportProvider()
        if (transport != null && transport.isOpen) {
            val info = streamInfo
            if (info != null) {
                send(BroadcastStatus(info.streamId, spectators.size, active = false, ts = now()))
            }
            transport.close()
        }
        spectators.clear()
        _state.value = BroadcastState.Idle
        _events.tryEmit(BroadcastEvent.Closed(reason))
    }

    // ------------------------------------------------------------------
    // Espectador
    // ------------------------------------------------------------------

    /**
     * Pide unirse a un stream como espectador.
     *
     * @return true si la petición se ha enviado.
     */
    fun joinAsSpectator(
        streamId: String,
        spectatorName: String,
        password: String? = null,
        info: BroadcastStreamInfo? = null
    ): Boolean {
        val transport = transportProvider()
        if (transport == null || !transport.isOpen) {
            _state.value = BroadcastState.Error("No hay canal de transmisión disponible")
            return false
        }
        config = config.copy(role = BroadcastRole.SPECTATOR)
        streamInfo = info
        localSpectatorName = spectatorName
        val sent = send(SpectatorJoin(
            streamId = streamId,
            spectatorName = spectatorName,
            password = password,
            ts = now()
        ))
        if (!sent) {
            _state.value = BroadcastState.Error("No se pudo pedir entrar en la transmisión")
            return false
        }
        if (info != null) {
            _state.value = BroadcastState.Spectating(info, connected = false)
        }
        return true
    }

    /** Sale del stream que estamos mirando. */
    fun leaveSpectator(reason: String = "Has salido de la transmisión") {
        val info = streamInfo
        if (info != null) {
            send(SpectatorLeave(info.streamId, localSpectatorName, ts = now()))
        }
        transportProvider()?.close()
        _state.value = BroadcastState.Idle
        _events.tryEmit(BroadcastEvent.Closed(reason))
    }

    // ------------------------------------------------------------------
    // Recepción
    // ------------------------------------------------------------------

    /** Procesa una línea JSON recibida del canal de transmisión. */
    fun onLine(line: String) {
        val message = BroadcastCodec.decode(line) ?: return
        onMessage(message)
    }

    /** Procesa un mensaje recibido del canal de transmisión. */
    fun onMessage(message: BroadcastMessage) {
        when (message) {
            is SpectatorJoin -> handleJoinRequest(message)
            is SpectatorJoinAck -> handleJoinAck(message)
            is SpectatorLeave -> handleLeave(message)
            is BroadcastMove -> {
                val previous = lastSnapshot
                val next = BroadcastSnapshot(
                    streamId = message.streamId,
                    fen = message.fen.ifBlank { previous?.fen.orEmpty() },
                    moves = previous?.moves.orEmpty().let { history ->
                        if (message.san.isNotBlank()) history + message.san else history
                    },
                    whiteName = previous?.whiteName.orEmpty(),
                    blackName = previous?.blackName.orEmpty(),
                    whiteMs = previous?.whiteMs ?: 0L,
                    blackMs = previous?.blackMs ?: 0L,
                    sideToMove = if (message.ply % 2 == 0) "black" else "white",
                    paused = previous?.paused ?: false,
                    ply = message.ply + 1,
                    gameMode = previous?.gameMode ?: "local",
                    ts = message.ts
                )
                emitUpdate(next)
            }
            is BroadcastClock -> {
                val previous = lastSnapshot
                emitUpdate(
                    BroadcastSnapshot(
                        streamId = message.streamId,
                        fen = previous?.fen.orEmpty(),
                        moves = previous?.moves.orEmpty(),
                        whiteName = previous?.whiteName.orEmpty(),
                        blackName = previous?.blackName.orEmpty(),
                        whiteMs = message.whiteMs,
                        blackMs = message.blackMs,
                        sideToMove = message.sideToMove,
                        paused = message.paused,
                        ply = previous?.ply ?: 0,
                        gameMode = previous?.gameMode ?: "local",
                        ts = message.ts
                    )
                )
            }
            is BroadcastSnapshot -> emitUpdate(message)
            is BroadcastStart -> {
                // Somos espectadores y nos llega el anuncio del stream.
                val info = BroadcastStreamInfo(
                    streamId = message.streamId,
                    broadcasterName = message.broadcasterName,
                    whiteName = message.whiteName,
                    blackName = message.blackName,
                    gameMode = message.gameMode,
                    initialFen = message.initialFen,
                    timeMs = message.timeMs,
                    incrementMs = message.incrementMs,
                    startedAt = message.startedAt
                )
                streamInfo = info
                lastSnapshot = BroadcastSnapshot(
                    streamId = message.streamId,
                    fen = message.initialFen,
                    whiteName = message.whiteName,
                    blackName = message.blackName,
                    whiteMs = message.timeMs,
                    blackMs = message.timeMs,
                    sideToMove = "white",
                    paused = false,
                    ply = 0,
                    gameMode = message.gameMode,
                    ts = message.startedAt
                )
                if (config.role == BroadcastRole.SPECTATOR) {
                    _state.value = BroadcastState.Spectating(info, connected = true)
                }
            }
            is BroadcastEnd -> {
                val previous = lastSnapshot
                emitUpdate(
                    BroadcastSnapshot(
                        streamId = message.streamId,
                        fen = message.finalFen.ifBlank { previous?.fen.orEmpty() },
                        moves = previous?.moves.orEmpty(),
                        whiteName = previous?.whiteName.orEmpty(),
                        blackName = previous?.blackName.orEmpty(),
                        whiteMs = previous?.whiteMs ?: 0L,
                        blackMs = previous?.blackMs ?: 0L,
                        sideToMove = previous?.sideToMove.orEmpty(),
                        paused = true,
                        ply = previous?.ply ?: -1,
                        gameMode = previous?.gameMode ?: "local",
                        ts = message.ts
                    )
                )
            }
            is BroadcastStatus -> {
                val state = _state.value
                if (state is BroadcastState.Live) {
                    _state.value = state.copy(spectatorCount = message.spectatorCount)
                }
            }
            is BroadcastPing -> {
                send(BroadcastPong(message.streamId, ts = now()))
            }
            is BroadcastPong -> Unit
            is BroadcastError -> {
                _state.value = BroadcastState.Error(message.text.ifBlank { message.code })
            }
        }
    }

    private fun handleJoinRequest(message: SpectatorJoin) {
        if (config.role != BroadcastRole.BROADCASTER) return
        _events.tryEmit(BroadcastEvent.JoinRequest(message.spectatorName, message.password))
        val accepted = when {
            config.hasPassword() && message.password != config.password -> false
            spectators.size >= config.maxSpectators -> false
            else -> true
        }
        if (!accepted) {
            send(SpectatorJoinAck(
                streamId = message.streamId,
                accepted = false,
                reason = if (config.hasPassword() && message.password != config.password) {
                    "Contraseña incorrecta"
                } else {
                    "El stream ha alcanzado el límite de espectadores"
                },
                ts = now()
            ))
            return
        }
        spectators.add(message.spectatorName)
        send(SpectatorJoinAck(
            streamId = message.streamId,
            accepted = true,
            reason = "",
            snapshot = snapshotProvider(),
            ts = now()
        ))
        // Avisamos al resto de que hay un espectador nuevo.
        send(BroadcastStatus(message.streamId, spectators.size, active = true, ts = now()))
        _events.tryEmit(BroadcastEvent.SpectatorJoined(message.spectatorName))
        val state = _state.value
        if (state is BroadcastState.Live) {
            _state.value = state.copy(spectatorCount = spectators.size)
        }
    }

    private fun handleJoinAck(message: SpectatorJoinAck) {
        if (config.role != BroadcastRole.SPECTATOR) return
        if (!message.accepted) {
            _state.value = BroadcastState.Error(message.reason.ifBlank { "No se ha podido entrar en la transmisión" })
            _events.tryEmit(BroadcastEvent.Closed(message.reason))
            return
        }
        val info = streamInfo ?: BroadcastStreamInfo(
            streamId = message.streamId,
            broadcasterName = "",
            whiteName = "",
            blackName = "",
            gameMode = "local",
            initialFen = "",
            timeMs = 0L,
            incrementMs = 0L,
            startedAt = now()
        )
        _state.value = BroadcastState.Spectating(info, connected = true)
        message.snapshot?.let { emitUpdate(it) }
    }

    private fun handleLeave(message: SpectatorLeave) {
        if (config.role != BroadcastRole.BROADCASTER) return
        if (spectators.remove(message.spectatorName)) {
            _events.tryEmit(BroadcastEvent.SpectatorLeft(message.spectatorName))
            val state = _state.value
            if (state is BroadcastState.Live) {
                _state.value = state.copy(spectatorCount = spectators.size)
            }
            send(BroadcastStatus(message.streamId, spectators.size, active = true, ts = now()))
        }
    }

    private fun emitUpdate(snapshot: BroadcastSnapshot) {
        lastSnapshot = snapshot
        _events.tryEmit(BroadcastEvent.GameUpdate(snapshot))
    }

    /** Envía un mensaje por el canal de transmisión. */
    private fun send(message: BroadcastMessage): Boolean {
        val transport = transportProvider() ?: return false
        if (!transport.isOpen) return false
        return try {
            transport.send(BroadcastCodec.encode(message))
        } catch (_: Exception) {
            false
        }
    }
}

