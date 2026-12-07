package com.bchess.core.broadcast

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Protocolo de transmisión/espectador (canal B3).
 *
 * Va en un canal SEPARADO del juego: la partida en curso (P2P, Bluetooth,
 * LAN o Stockfish) no se ve afectada ni un milisegundo. Cada mensaje es una
 * línea JSON (`{"type":"move",...}`) para que el escritorio (JS) pueda
 * interpretarlo sin dependencias.
 *
 * La versión 3 del protocolo de juego (v2) sigue igual: este canal es
 * adicional y opcional, así que las apps antiguas siguen funcionando.
 */
/**
 * El discriminador JSON es `type` y lo genera automáticamente
 * `kotlinx.serialization` a partir de `@SerialName` en cada subtipo.
 */
@Serializable
sealed interface BroadcastMessage

/** El emisor anuncia la partida que va a transmitir. */
@Serializable
@SerialName("start")
data class BroadcastStart(
    val streamId: String,
    val broadcasterName: String,
    val whiteName: String,
    val blackName: String,
    val gameMode: String,
    val initialFen: String,
    val timeMs: Long,
    val incrementMs: Long,
    val startedAt: Long
) : BroadcastMessage

/** Una jugada de la partida transmitida. */
@Serializable
@SerialName("move")
data class BroadcastMove(
    val streamId: String,
    /** Número de jugada (0 = primera). */
    val ply: Int,
    val from: Int,
    val to: Int,
    val promotion: String = "",
    val san: String = "",
    val uci: String = "",
    /** FEN tras la jugada: permite resincronizar sin asking de jugadas. */
    val fen: String = "",
    val ts: Long = 0L
) : BroadcastMessage

/** Relojes de la partida transmitida (se envía con frecuencia). */
@Serializable
@SerialName("clock")
data class BroadcastClock(
    val streamId: String,
    val whiteMs: Long,
    val blackMs: Long,
    /** "white" | "black". */
    val sideToMove: String,
    val paused: Boolean = false,
    val ts: Long = 0L
) : BroadcastMessage

/**
 * Estado completo de la partida. Se envía al empezar y cada vez que se une
 * un espectador, para que pueda reconstruir tablero, jugadas y relojes.
 */
@Serializable
@SerialName("snapshot")
data class BroadcastSnapshot(
    val streamId: String,
    val fen: String,
    /** Jugadas en notación SAN, en orden. */
    val moves: List<String> = emptyList(),
    val whiteName: String = "",
    val blackName: String = "",
    val whiteMs: Long = 0L,
    val blackMs: Long = 0L,
    val sideToMove: String = "white",
    val paused: Boolean = false,
    val ply: Int = 0,
    val gameMode: String = "local",
    val ts: Long = 0L
) : BroadcastMessage

/** Fin de la partida transmitida. */
@Serializable
@SerialName("end")
data class BroadcastEnd(
    val streamId: String,
    /** "white" | "black" | "draw". */
    val result: String,
    val reason: String = "",
    val finalFen: String = "",
    val pgn: String = "",
    val ts: Long = 0L
) : BroadcastMessage

/** Un espectador pide unirse al stream. */
@Serializable
@SerialName("join")
data class SpectatorJoin(
    val streamId: String,
    val spectatorName: String,
    val password: String? = null,
    val ts: Long = 0L
) : BroadcastMessage

/** Respuesta del emisor a un espectador. */
@Serializable
@SerialName("joinAck")
data class SpectatorJoinAck(
    val streamId: String,
    val accepted: Boolean,
    val reason: String = "",
    /** Estado inicial para el espectador (solo si accepted). */
    val snapshot: BroadcastSnapshot? = null,
    val ts: Long = 0L
) : BroadcastMessage

/** Un espectador abandona el stream. */
@Serializable
@SerialName("leave")
data class SpectatorLeave(
    val streamId: String,
    val spectatorName: String,
    val ts: Long = 0L
) : BroadcastMessage

/** Estado del stream: número de espectadores y si sigue activa. */
@Serializable
@SerialName("status")
data class BroadcastStatus(
    val streamId: String,
    val spectatorCount: Int = 0,
    val active: Boolean = true,
    val ts: Long = 0L
) : BroadcastMessage

/** Keepalive del emisor. */
@Serializable
@SerialName("ping")
data class BroadcastPing(
    val streamId: String,
    val ts: Long = 0L
) : BroadcastMessage

/** Respuesta al keepalive. */
@Serializable
@SerialName("pong")
data class BroadcastPong(
    val streamId: String,
    val ts: Long = 0L
) : BroadcastMessage

/** Error de protocolo (contraseña incorrecta, stream lleno, ...). */
@Serializable
@SerialName("error")
data class BroadcastError(
    val streamId: String = "",
    val code: String = "",
    val text: String = ""
) : BroadcastMessage

/**
 * Codec del protocolo B3.
 *
 * `ignoreUnknownKeys` permite que una app nueva envíe campos extra a una
 * antigua sin romperla (compatibilidad hacia delante).
 */
object BroadcastCodec {
    /** Versión del protocolo de transmisión. */
    const val VERSION: Int = 3

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = false
    }

    /** Serializa un mensaje a una línea JSON (sin saltos de línea). */
    fun encode(message: BroadcastMessage): String = json.encodeToString(BroadcastMessage.serializer(), message)

    /** Parsea una línea JSON; devuelve null si no es un mensaje válido. */
    fun decode(line: String): BroadcastMessage? {
        val text = line.trim()
        if (text.isEmpty() || text.length > 262144) return null
        return try {
            json.decodeFromString(BroadcastMessage.serializer(), text)
        } catch (_: Exception) {
            null
        }
    }
}
