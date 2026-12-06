package com.bchess.android.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local match history (PGN). Captures opponent name, colors, time control,
 * per-move remaining clocks and UCI moves so games can be replayed.
 */
object GameHistoryStore {

    private const val PREFS = "chessbt_history"
    private const val KEY = "records"
    const val MAX_RECORDS = 50
    // 2 MB en bytes (límite del historial PGN): se sobreescriben las más antiguas.
    private const val MAX_HISTORY_BYTES = 2 * 1024 * 1024

    fun load(context: Context): List<GameRecord> {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = p.getString(KEY, "[]") ?: "[]"
        val out = mutableListOf<GameRecord>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                out.add(recordFromJson(arr.getJSONObject(i)))
            }
        } catch (_: Exception) { }
        // Asegurar orden: más reciente primero, usando ms como desempate
        return out.sortedByDescending { it.dateMs }
    }

    /** Serializa una lista de partidas a JSON (copia de seguridad). */
    fun toJsonArray(records: List<GameRecord>): JSONArray {
        val arr = JSONArray()
        records.forEach { arr.put(recordToJson(it)) }
        return arr
    }

    /** Lee partidas desde un array JSON (restauración de copia de seguridad). */
    fun recordsFromJson(raw: String): List<GameRecord> {
        val out = mutableListOf<GameRecord>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(recordFromJson(o))
            }
        } catch (_: Exception) { }
        return out
    }

    private fun recordFromJson(o: JSONObject): GameRecord {
        val times = mutableListOf<Long>()
        val ta = o.optJSONArray("clocks")
        if (ta != null) for (j in 0 until ta.length()) times.add(ta.optLong(j, 0))
        val ucis = mutableListOf<String>()
        val ua = o.optJSONArray("uci")
        if (ua != null) for (j in 0 until ua.length()) ucis.add(ua.optString(j, ""))
        return GameRecord(
            id = o.optString("id", "${o.optLong("d", 0)}"),
            dateMs = o.optLong("d", System.currentTimeMillis()),
            opponent = o.optString("opp", "Rival"),
            result = o.optString("res", "1/2-1/2"),
            localWon = if (o.has("won")) o.optBoolean("won") else null,
            localColorWhite = o.optBoolean("lw", true),
            timeLabel = o.optString("tc", "5 + 0"),
            movesSan = ucisSan(o),
            pgn = o.optString("pgn", ""),
            finalFen = o.optString("fen", ""),
            playerName = o.optString("me", "Jugador"),
            uciMoves = ucis,
            moveClocks = times,
            opponentPhotoBase64 = o.optString("oppPhoto", "").takeIf { it.isNotBlank() },
            localPhotoBase64 = o.optString("localPhoto", "").takeIf { it.isNotBlank() },
            // Historial antiguo sin gameType: se infiere (Stockfish => práctica, resto => BT)
            gameType = o.optString(
                "gameType",
                if (o.optString("opp", "").equals("Stockfish", ignoreCase = true)) GAME_TYPE_PRACTICE else GAME_TYPE_BT
            ),
            localIsHost = if (o.has("role")) o.optBoolean("role") else null,
            endReason = optStringOrNull(o, "endReason"),
            saveMode = optStringOrNull(o, "saveMode") ?: "auto",
            tournamentId = optStringOrNull(o, "tournamentId"),
            tournamentGameIndex = o.optInt("tournamentGameIndex", 0),
            tournamentTotalGames = o.optInt("tournamentTotalGames", 0),
            engineStrengthPercent = if (o.has("strength")) o.optInt("strength", -1).takeIf { it >= 0 } else null,
            initialTimeMs = o.optLong("itMs", 0L),
            incrementMs = o.optLong("incMs", 0L),
            engineLevel = if (o.has("engineLvl")) o.optInt("engineLvl", -1).takeIf { it >= 0 } else null,
            annotation = o.optString("note", "")
        )
    }

    private fun recordToJson(r: GameRecord): JSONObject {
        val o = JSONObject()
        o.put("id", r.id)
        o.put("d", r.dateMs)
        o.put("opp", r.opponent)
        o.put("me", r.playerName)
        o.put("res", r.result)
        if (r.localWon != null) o.put("won", r.localWon)
        o.put("lw", r.localColorWhite)
        o.put("tc", r.timeLabel)
        o.put("pgn", r.pgn)
        o.put("fen", r.finalFen)
        o.put("san", JSONArray(r.movesSan))
        o.put("uci", JSONArray(r.uciMoves))
        o.put("clocks", JSONArray(r.moveClocks))
        o.put("gameType", r.gameType)
        if (r.localIsHost != null) o.put("role", r.localIsHost)
        // Las fotos se comprimen antes de guardarlas: el historial guarda una
        // copia ligera (160 px) para no inflarse con cada partida.
        PhotoCompressor.compress(r.opponentPhotoBase64)?.let { o.put("oppPhoto", it) }
        PhotoCompressor.compress(r.localPhotoBase64)?.let { o.put("localPhoto", it) }
        if (r.endReason != null) o.put("endReason", r.endReason)
        if (r.saveMode != "auto") o.put("saveMode", r.saveMode)
        if (r.tournamentId != null) o.put("tournamentId", r.tournamentId)
        if (r.tournamentGameIndex > 0) o.put("tournamentGameIndex", r.tournamentGameIndex)
        if (r.tournamentTotalGames > 0) o.put("tournamentTotalGames", r.tournamentTotalGames)
        r.engineStrengthPercent?.let { o.put("strength", it) }
        if (r.initialTimeMs > 0) o.put("itMs", r.initialTimeMs)
        if (r.incrementMs > 0) o.put("incMs", r.incrementMs)
        r.engineLevel?.let { o.put("engineLvl", it) }
        if (r.annotation.isNotBlank()) o.put("note", r.annotation)
        return o
    }

    private fun ucisSan(o: JSONObject): List<String> {
        val san = mutableListOf<String>()
        val sa = o.optJSONArray("san")
        if (sa != null) for (j in 0 until sa.length()) san.add(sa.optString(j, ""))
        return san
    }

    private fun optStringOrNull(o: JSONObject, key: String): String? {
        return if (o.has(key) && !o.isNull(key)) o.optString(key).takeIf { it.isNotBlank() } else null
    }

    /**
     * Checks if a game record is a duplicate of an existing one.
     * Duplicate criteria: same opponent + same date (minute precision) + same result + same move count.
     */
    private fun isDuplicate(existing: List<GameRecord>, newRecord: GameRecord): Boolean {
        return existing.any { rec ->
            rec.opponent == newRecord.opponent &&
            rec.result == newRecord.result &&
            rec.movesSan.size == newRecord.movesSan.size &&
            Math.abs(rec.dateMs - newRecord.dateMs) < 60_000 // misma minuto
        }
    }

    fun importRecords(context: Context, imported: List<GameRecord>): Int {
        val existing = load(context).toMutableList()
        var added = 0
        var corrected = 0
        
        // Ordenar por fecha (más reciente primero) y por ms si misma fecha
        val sortedImported = imported
            .distinctBy(::gameKey)
            .sortedByDescending { it.dateMs }
        
        sortedImported.forEach { rec ->
            val idx = existing.indexOfFirst { gameKey(it) == gameKey(rec) }
            if (idx >= 0) {
                val old = existing[idx]
                // Misma partida, pero una importación antigua pudo guardarla
                // con el color local equivocado (y con ello el resultado y la
                // perspectiva del tablero). Se conserva lo que no viene en el
                // PGN (fotos) y se corrige la orientación.
                if (old.localColorWhite != rec.localColorWhite ||
                    old.localWon != rec.localWon ||
                    old.playerName != rec.playerName ||
                    old.opponent != rec.opponent
                ) {
                    existing[idx] = rec.copy(
                        opponentPhotoBase64 = rec.opponentPhotoBase64 ?: old.opponentPhotoBase64,
                        localPhotoBase64 = rec.localPhotoBase64 ?: old.localPhotoBase64,
                        gameType = if (old.gameType != GAME_TYPE_PRACTICE) old.gameType else rec.gameType,
                        localIsHost = rec.localIsHost ?: old.localIsHost
                    )
                    corrected++
                }
            } else {
                existing.add(rec)
                added++
            }
        }
        
        // Re-ordenar todo el historial: más reciente primero, usando ms como desempate
        val sortedAll = existing.sortedByDescending { it.dateMs }
        writeAll(context, sortedAll)
        return added + corrected
    }

    /**
     * Clave independiente de la orientación (quién es local), para reconocer
     * la misma partida al reimportarla y poder corregir su perspectiva.
     * Incluye fecha con hora (ms) para evitar colisiones en el mismo día.
     */
    private fun gameKey(record: GameRecord): String {
        val moves = record.uciMoves.takeIf { it.isNotEmpty() }?.joinToString(" ")
            ?: record.movesSan.joinToString(" ")
        return listOf(
            SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(Date(record.dateMs)),
            record.result,
            record.timeLabel,
            moves
        ).joinToString("|")
    }

    fun exportPgn(records: List<GameRecord>): String = records.joinToString("\n\n") { record ->
        val white = if (record.localColorWhite) record.playerName else record.opponent
        val black = if (record.localColorWhite) record.opponent else record.playerName
        buildPgn(record, white, black)
    }

    private fun identity(record: GameRecord): String {
        val white = if (record.localColorWhite) record.playerName else record.opponent
        val black = if (record.localColorWhite) record.opponent else record.playerName
        val date = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(record.dateMs))
        val moves = record.uciMoves.takeIf { it.isNotEmpty() }?.joinToString(" ")
            ?: record.movesSan.joinToString(" ")
        return listOf(date, white, black, record.result, record.timeLabel, moves).joinToString("|")
    }

    internal fun keepLatestRecords(records: List<GameRecord>): List<GameRecord> =
        records.distinctBy(::identity).sortedByDescending(GameRecord::dateMs).take(MAX_RECORDS)

    fun remove(context: Context, id: String) {
        try {
            val all = load(context).filterNot { it.id == id }.toMutableList()
            writeAll(context, all)
        } catch (_: Exception) { }
    }

    fun clear(context: Context) {
        try { writeAll(context, emptyList()) } catch (_: Exception) { }
    }

    private fun writeAll(context: Context, all: List<GameRecord>) {
        val kept = keepLatestRecords(all).toMutableList()
        val arr = JSONArray()
        // Se usa el mismo serializador que la copia de seguridad: así las
        // fotos van COMPRIMIDAS (el historial no se infla con cada partida)
        // y se guardan todos los campos (fuerza del motor, torneo...).
        fun putRecord(r: GameRecord) {
            arr.put(recordToJson(r))
        }
        fun fits(): Boolean {
            val payload = arr.toString()
            return payload.toByteArray(Charsets.UTF_8).size <= MAX_HISTORY_BYTES
        }
        kept.forEach { putRecord(it) }
        // Sobreescribir las más antiguas hasta cumplir el límite de 2 MB de historial
        while (arr.length() > 0 && !fits()) {
            arr.remove(arr.length() - 1)
            kept.removeAt(kept.size - 1)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }

    fun append(context: Context, record: GameRecord) {
        try {
            val all = load(context).toMutableList()
            // Check for duplicates before adding
            if (!isDuplicate(all, record)) {
                all.add(0, record)
                writeAll(context, all)
            }
        } catch (_: Exception) { }
    }
}
