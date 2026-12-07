package com.bchess.shared.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Modo de la partida: práctica contra Stockfish, Bluetooth, Internet o torneo. */
const val GAME_TYPE_PRACTICE = "practice"
const val GAME_TYPE_BT = "bt"
const val GAME_TYPE_INTERNET = "internet"
const val GAME_TYPE_TOURNAMENT = "tournament"

data class GameRecord(
    val id: String = UUID.randomUUID().toString(),
    val dateMs: Long = System.currentTimeMillis(),
    val opponent: String,
    val result: String, // "1-0", "0-1", "1/2-1/2"
    val localWon: Boolean?,
    val localColorWhite: Boolean,
    val timeLabel: String,
    val movesSan: List<String>,
    val pgn: String,
    val finalFen: String,
    val playerName: String = "Jugador",
    val uciMoves: List<String> = emptyList(),
    val moveClocks: List<Long> = emptyList(), // remaining ms of the mover after each move
    val opponentPhotoBase64: String? = null, // foto del rival para historial/replay
    val localPhotoBase64: String? = null, // foto del jugador local para replay
    val gameType: String = GAME_TYPE_PRACTICE, // practice | bt | internet | tournament
    // Rol local en la partida: true = anfitrión (principal), false = invitado,
    // null = desconocido (práctica vs IA, partidas importadas antiguas).
    val localIsHost: Boolean? = null,
    // Motivo de finalización: "CHECKMATE", "TIMEOUT", "RESIGNATION", "DRAW_AGREED", "STALEMATE", etc.
    val endReason: String? = null,
    // Modo de guardado para Stockfish: "auto" = siempre, "manual" = solo si usuario elige, "never" = nunca
    val saveMode: String = "auto",
    // Identificador del torneo al que pertenece esta partida (para agrupar el historial).
    // null en partidas individuales o en registros antiguos.
    val tournamentId: String? = null,
    val tournamentGameIndex: Int = 0, // número de partida dentro del torneo (1..N)
    val tournamentTotalGames: Int = 0, // total de partidas configuradas en ese torneo
    // Fuerza del motor con la que se jugó esta partida (0..100 %). Solo para
    // partidas contra la IA. Permite calcular el rating Glicko-2 con la
    // dificultad REAL de cada partida en vez de usar la actual para todas.
    val engineStrengthPercent: Int? = null,
    // Control de tiempo real de la partida (para el sistema ELO por modalidad).
    val initialTimeMs: Long = 0L,
    val incrementMs: Long = 0L,
    // Nivel del motor (si la partida fue contra la IA); null en partidas humanas.
    val engineLevel: Int? = null,
    // Comentario / anotación libre que el jugador escribe al terminar la partida.
    // Se muestra en el historial y se conserva en las copias de seguridad.
    val annotation: String = ""
) {
    fun dateLabel(): String = SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault()).format(Date(dateMs))
}

/** Resumen de una partida del rival (sólo para mostrar en su perfil). */
data class RemoteGame(
    val dateMs: Long = 0L,
    val result: String = "1/2-1/2",
    val won: Boolean? = null,
    val moves: Int = 0,
    val timeLabel: String = "",
    val opponent: String = "",
    val playerName: String = "",
    val localColorWhite: Boolean = true,
    val movesSan: List<String> = emptyList(),
    val uciMoves: List<String> = emptyList(),
    val pgn: String = ""
) {
    fun dateLabel(): String = SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault()).format(Date(dateMs))
}

data class RemoteProfile(
    val name: String = "Rival",
    val color: String = "",
    val photoBase64: String? = null,
    val bio: String = "", // Mini descripción / bio
    val total: Int = 0,
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0,
    val games: List<RemoteGame> = emptyList()
)

fun buildPgn(record: GameRecord, white: String, black: String): String {
    val sb = StringBuilder()
    sb.appendLine("[Event \"CHESS-X\"]")
    sb.appendLine("[Date \"${SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date(record.dateMs))}\"]")
    sb.appendLine("[White \"${escapePgnTag(white)}\"]")
    sb.appendLine("[Black \"${escapePgnTag(black)}\"]")
    sb.appendLine("[Result \"${record.result}\"]")
    sb.appendLine("[TimeControl \"${escapePgnTag(record.timeLabel)}\"]")
    // Color del jugador local: permite reconstruir el replay (perspectiva y
    // resultado) aunque el perfil haya cambiado de nombre. Los lectores PGN
    // estándar ignoran las etiquetas desconocidas.
    sb.appendLine("[BChessColor \"${if (record.localColorWhite) "white" else "black"}\"]")
    record.localIsHost?.let {
        sb.appendLine("[BChessRole \"${if (it) "host" else "guest"}\"]")
    }
    if (record.uciMoves.isNotEmpty()) {
        sb.appendLine("[CHESSXUCI \"${record.uciMoves.joinToString(" ")}\"]")
    }
    if (record.annotation.isNotBlank()) {
        sb.appendLine("[BChessNote \"${escapePgnTag(record.annotation)}\"]")
    }
    sb.appendLine()
    record.movesSan.forEachIndexed { i, san ->
        if (i % 2 == 0) sb.append("${i / 2 + 1}. ")
        sb.append("$san ")
        val clock = record.moveClocks.getOrNull(i)
        if (clock != null) sb.append("{ %clk ${formatClock(clock)} } ")
    }
    sb.append(record.result)
    return sb.toString().trim()
}

private fun escapePgnTag(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", " ").replace("\n", " ")

/** Genera notación OGN (Open Game Notation) para una partida contra Stockfish. */
fun buildOgn(record: GameRecord, white: String, black: String): String {
    val sb = StringBuilder()
    sb.appendLine("[Event \"B-Chess\"]")
    sb.appendLine("[Site \"Local\"]")
    sb.appendLine("[Date \"${SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date(record.dateMs))}\"]")
    sb.appendLine("[Round \"1\"]")
    sb.appendLine("[White \"${escapePgnTag(white)}\"]")
    sb.appendLine("[Black \"${escapePgnTag(black)}\"]")
    sb.appendLine("[Result \"${record.result}\"]")
    sb.appendLine("[TimeControl \"${escapePgnTag(record.timeLabel)}\"]")
    record.localIsHost?.let {
        sb.appendLine("[BChessRole \"${if (it) "host" else "guest"}\"]")
    }
    if (record.uciMoves.isNotEmpty()) {
        sb.appendLine("[UCI \"${record.uciMoves.joinToString(" ")}\"]")
    }
    sb.appendLine()
    record.movesSan.forEachIndexed { i, san ->
        if (i % 2 == 0) sb.append("${i / 2 + 1}. ")
        sb.append("$san ")
        val clock = record.moveClocks.getOrNull(i)
        if (clock != null) sb.append("{ %clk ${formatClock(clock)} } ")
    }
    sb.append(record.result)
    return sb.toString().trim()
}

/** Exporta una lista de partidas como OGN (una partida por bloque, separada por línea en blanco). */
fun exportOgn(records: List<GameRecord>): String {
    return records.joinToString("\n\n") { record ->
        val white = if (record.localColorWhite) record.playerName else record.opponent
        val black = if (record.localColorWhite) record.opponent else record.playerName
        buildOgn(record, white, black)
    }
}

