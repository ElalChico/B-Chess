package com.bchess.android.data

import android.util.Log
import com.bchess.android.core.BoardSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Motor Stockfish en la nube vía Lichess Cloud Eval.
 *
 * GET https://lichess.org/api/cloud-eval?fen=<FEN>&multiPv=5
 * Responde la mejor jugada (Stockfish real en servidor, profundidad de caché).
 * Si la posición no está en la caché de Lichess (HTTP 400/error) o falla la red,
 * devuelve "" y el [HybridEngineManager] cae al motor local automáticamente.
 *
 * Nota: Cloud Eval no acepta parámetro de dificultad; la jugada es la mejor
 * del servidor. Para niveles bajos se aleatoriza entre las 5 mejores líneas
 * (multiPv) según [strengthPercent].
 */
class CloudStockfishEngine(
    private val timeoutMs: Long = 8000L
) {

    private val _installState = kotlinx.coroutines.flow.MutableStateFlow<EngineInstallState>(EngineInstallState.Ready)
    val installState: kotlinx.coroutines.flow.StateFlow<EngineInstallState> = _installState

    fun isInstalled(): Boolean = true

    fun stop() { }

    suspend fun bestMoveFromSnapshot(
        state: BoardSnapshot,
        strengthPercent: Int,
        speed: String = AiSpeed.NORMAL
    ): String = withContext(Dispatchers.IO) {
        val fen = state.toFEN()
        val url = "https://lichess.org/api/cloud-eval?fen=${fen.encodeURIComponent()}&multiPv=5"
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = timeoutMs.toInt()
            connection.readTimeout = timeoutMs.toInt()
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "B-Chess-Android/1.0")

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                parseBestMove(body, strengthPercent)
            } else {
                // 400 = posición no cacheada en Lichess → fallback local en el manager
                Log.w("CloudStockfish", "HTTP $responseCode (fallback a local)")
                ""
            }
        } catch (e: Exception) {
            Log.w("CloudStockfish", "Error llamando a Lichess: ${e.message} (fallback a local)")
            ""
        }
    }

    suspend fun bestMove(moves: List<String>, strengthPercent: Int, speed: String = AiSpeed.NORMAL): String {
        val engine = com.bchess.android.core.ChessEngine()
        engine.reset()
        for (uci in moves) {
            val move = engine.findMove(
                com.bchess.android.core.Move.algebraicToSquare(uci.substring(0, 2))!!,
                com.bchess.android.core.Move.algebraicToSquare(uci.substring(2, 4))!!,
                when (uci.getOrNull(4)) { 'q' -> com.bchess.android.core.PieceType.QUEEN; 'r' -> com.bchess.android.core.PieceType.ROOK; 'b' -> com.bchess.android.core.PieceType.BISHOP; 'n' -> com.bchess.android.core.PieceType.KNIGHT; else -> null }
            ) ?: return ""
            if (!engine.doMove(move)) return ""
        }
        return bestMoveFromSnapshot(engine.snapshot, strengthPercent, speed)
    }

    /**
     * Parsea la respuesta de Lichess: {"pvs":[{"moves":"e2e4 e7e5 ...","cp":18}, ...]}
     * Devuelve la primera jugada UCI de la línea elegida.
     * Niveles bajos (0-40) aleatorizan entre las PVs devueltas (más débiles).
     */
    private fun parseBestMove(json: String, strengthPercent: Int): String {
        try {
            val obj = kotlinx.serialization.json.Json.decodeFromString<kotlinx.serialization.json.JsonObject>(json)
            val pvs = obj["pvs"]?.let { it as? kotlinx.serialization.json.JsonArray } ?: return ""
            if (pvs.isEmpty()) return ""
            val idx = if (strengthPercent >= 60 || pvs.size == 1) 0 else {
                // 0-59%: elige PV ponderada hacia las peores según fuerza
                val maxIdx = when {
                    strengthPercent < 20 -> pvs.lastIndex
                    strengthPercent < 40 -> minOf(2, pvs.lastIndex)
                    else -> minOf(1, pvs.lastIndex)
                }
                if (maxIdx == 0) 0 else kotlin.random.Random.nextInt(0, maxIdx + 1)
            }
            val pv = pvs[idx] as? kotlinx.serialization.json.JsonObject ?: return ""
            val moves = (pv["moves"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return ""
            return moves.trim().split(" ").firstOrNull() ?: ""
        } catch (_: Exception) {
            return ""
        }
    }

    private fun String.encodeURIComponent(): String =
        java.net.URLEncoder.encode(this, "UTF-8")
            .replace("+", "%20")
            .replace("*", "%2A")
            .replace("~", "%7E")
}
