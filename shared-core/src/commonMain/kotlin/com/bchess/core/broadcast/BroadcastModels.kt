package com.bchess.core.broadcast

/**
 * Modelos del sistema de transmisión/espectador en vivo.
 *
 * Este código es COMMON: lo usan el APK Android, la web (Wasm) y el
 * escritorio, de forma que el panel de transmisión y el modo espectador
 * se comportan igual en todas las plataformas.
 */

/** Rol que adoptamos en una transmisión. */
enum class BroadcastRole {
    /** Emitimos nuestra partida para que otros la vean. */
    BROADCASTER,

    /** Miramos la partida de otro (modo espectador, solo lectura). */
    SPECTATOR
}

/**
 * Destinos compatibles con la transmisión en vivo.
 *
 * El destino se elige en el panel de transmisión y determina qué transporte
 * se usa. Ninguno de ellos interfiere con el transporte de la partida en
 * curso (P2P, Bluetooth, LAN o Stockfish): la transmisión va por un canal
 * independiente.
 */
enum class BroadcastTarget {
    /** B-Chess Desktop instalado (.exe). */
    DESKTOP_EXE,

    /** PWA web de escritorio. */
    DESKTOP_WEB,

    /** Otro móvil con el APK de B-Chess. */
    MOBILE,

    /** ScreenCutRelay: retransmisión de pantalla/vídeo a un navegador. */
    SCREENCUT_RELAY
}

/**
 * Configuración del panel de transmisión.
 *
 * @param enabled si la transmisión está activa.
 * @param role si transmitimos o si espectamos.
 * @param targets dónde se emite (o de dónde se recibe).
 * @param password contraseña opcional del stream (vacío = stream público).
 * @param allowChat si se permite el chat de espectadores (fase posterior).
 * @param maxSpectators límite de espectadores simultáneos.
 * @param relayUrl URL del relay (ScreenCutRelay o servidor propio).
 * @param relayToken token del relay, si lo exige.
 */
data class BroadcastConfig(
    val enabled: Boolean = false,
    val role: BroadcastRole = BroadcastRole.BROADCASTER,
    val targets: Set<BroadcastTarget> = emptySet(),
    val password: String? = null,
    val allowChat: Boolean = false,
    val maxSpectators: Int = 10,
    val relayUrl: String? = null,
    val relayToken: String? = null
) {
    fun hasPassword(): Boolean = !password.isNullOrBlank()

    /** Elige el transporte de la transmisión sin tocar el de la partida. */
    fun primaryTransport(): BroadcastTransportKind = when {
        targets.contains(BroadcastTarget.DESKTOP_EXE) -> BroadcastTransportKind.WEBRTC
        targets.contains(BroadcastTarget.DESKTOP_WEB) -> BroadcastTransportKind.WEBRTC
        targets.contains(BroadcastTarget.MOBILE) -> BroadcastTransportKind.WEBRTC
        targets.contains(BroadcastTarget.SCREENCUT_RELAY) -> BroadcastTransportKind.WEBSOCKET_RELAY
        else -> BroadcastTransportKind.WEBRTC
    }
}

/** Tipo de transporte usado para la transmisión. */
enum class BroadcastTransportKind {
    /** WebRTC DataChannel (P2P, igual que el juego pero en otro canal). */
    WEBRTC,

    /** Relay WebSocket (ScreenCutRelay o servidor propio). */
    WEBSOCKET_RELAY,

    /** El modo espectador se conecta al stream de otro dispositivo. */
    SPECTATOR_LINK
}

/**
 * Datos de la partida que se está transmitiendo.
 *
 * Viaja en el mensaje [BroadcastStart] y en el [BroadcastSnapshot] para que
 * un espectador que entra tarde pueda reconstruir el tablero.
 */
data class BroadcastStreamInfo(
    val streamId: String,
    val broadcasterName: String,
    val whiteName: String,
    val blackName: String,
    /** "p2p" | "bt" | "lan" | "ai" | "local". */
    val gameMode: String,
    val initialFen: String,
    val timeMs: Long,
    val incrementMs: Long,
    val startedAt: Long
)

/** Estado del motor de transmisión/espectador. */
sealed interface BroadcastState {

    /** Nada activo. */
    data object Idle : BroadcastState

    /** Se está preparando el canal de transmisión. */
    data class Preparing(val info: BroadcastStreamInfo) : BroadcastState

    /** Transmitiendo nuestra partida. */
    data class Live(
        val info: BroadcastStreamInfo,
        val spectatorCount: Int,
        val targets: Set<BroadcastTarget>
    ) : BroadcastState

    /** Mirando la partida de otro. */
    data class Spectating(
        val info: BroadcastStreamInfo,
        val connected: Boolean
    ) : BroadcastState

    /** Error recuperable (no interrumpe la partida en curso). */
    data class Error(val message: String) : BroadcastState
}

/** Eventos emitidos por el motor de transmisión para la UI. */
sealed interface BroadcastEvent {

    /** Un espectador se ha unido al stream. */
    data class SpectatorJoined(val spectatorName: String) : BroadcastEvent

    /** Un espectador ha salido del stream. */
    data class SpectatorLeft(val spectatorName: String) : BroadcastEvent

    /** Petición de un espectador para unirse (el broadcaster decide). */
    data class JoinRequest(val spectatorName: String, val password: String?) : BroadcastEvent

    /** Estado de la partida actualizado (para pintar tablero y relojes). */
    data class GameUpdate(val snapshot: BroadcastSnapshot) : BroadcastEvent

    /** La transmisión se ha cerrado. */
    data class Closed(val reason: String) : BroadcastEvent
}
