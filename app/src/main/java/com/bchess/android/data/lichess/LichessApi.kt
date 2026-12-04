package com.bchess.android.data.lichess

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Cliente de la API pública de Lichess (https://lichess.org/api).
 *
 * NOTA: la API de Lichess está pensada para análisis puntual, no para jugar
 * partidas completas en tiempo real (rate limits y términos de servicio).
 * Se usa como fuente de análisis/aperturas/puzzles, con fallback a Stockfish local.
 */
object LichessApi {

    private const val TAG = "LichessApi"
    private const val EVAL_URL = "https://lichess.org/api/engine-eval"
    private const val OPENING_URL = "https://lichess.org/api/opening"
    private const val PUZZLE_URL = "https://lichess.org/api/puzzle/daily"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Evaluación de una posición. Devuelve null si falla (sin red, rate-limit o error). */
    data class EvalResult(
        val cp: Int?,
        val mate: Int?,
        val bestMove: String?,
        val bestLine: String?
    )

    suspend fun evalFen(fen: String, multiPv: Int = 1): EvalResult? = withContext(Dispatchers.IO) {
        try {
            val body = FormBody.Builder()
                .add("fen", fen)
                .add("multiPv", multiPv.toString())
                .build()
            val request = Request.Builder().url(EVAL_URL).post(body).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body?.string() ?: return@use null)
                val pvs = json.optJSONArray("pvs") ?: return@use null
                if (pvs.length() == 0) return@use null
                val top = pvs.getJSONObject(0)
                val moves = top.optString("moves").split(" ")
                EvalResult(
                    cp = if (top.has("cp") && !top.isNull("cp")) top.optInt("cp") else null,
                    mate = if (top.has("mate") && !top.isNull("mate")) top.optInt("mate") else null,
                    bestMove = moves.firstOrNull(),
                    bestLine = top.optString("moves")
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "evalFen falló: ${e.message}")
            null
        }
    }

    /** Datos de la apertura a partir de una FEN/PGN (nombre, ECO, etc.). */
    suspend fun opening(fen: String): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val url = "$OPENING_URL?fen=${java.net.URLEncoder.encode(fen, "UTF-8")}"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                JSONObject(response.body?.string() ?: "{}")
            }
        } catch (e: Exception) {
            Log.w(TAG, "opening falló: ${e.message}")
            null
        }
    }

    /** Puzzle del día (contenido público). */
    suspend fun dailyPuzzle(): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(PUZZLE_URL).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                JSONObject(response.body?.string() ?: "{}")
            }
        } catch (e: Exception) {
            Log.w(TAG, "dailyPuzzle falló: ${e.message}")
            null
        }
    }
}
