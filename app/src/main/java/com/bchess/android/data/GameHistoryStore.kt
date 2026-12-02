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
        return out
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
            tournamentTotalGames = o.optInt("tournamentTotalGames", 0)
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
        if (r.opponentPhotoBase64 != null) o.put("oppPhoto", r.opponentPhotoBase64)
        if (r.localPhotoBase64 != null) o.put("localPhoto", r.localPhotoBase64)
        if (r.endReason != null) o.put("endReason", r.endReason)
        if (r.saveMode != "auto") o.put("saveMode", r.saveMode)
        if (r.tournamentId != null) o.put("tournamentId", r.tournamentId)
        if (r.tournamentGameIndex > 0) o.put("tournamentGameIndex", r.tournamentGameIndex)
        if (r.tournamentTotalGames > 0) o.put("tournamentTotalGames", r.tournamentTotalGames)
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
        val existing = load(context)
        val identities = existing.mapTo(mutableSetOf(), ::identity)
        val additions = imported.distinctBy(::identity).filter { identities.add(identity(it)) }
        val merged = keepLatestRecords(additions + existing)
        val retainedIdentities = merged.mapTo(mutableSetOf(), ::identity)
        writeAll(context, merged)
        return additions.count { identity(it) in retainedIdentities }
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
        fun putRecord(r: GameRecord) {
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
            if (r.opponentPhotoBase64 != null) o.put("oppPhoto", r.opponentPhotoBase64)
            if (r.localPhotoBase64 != null) o.put("localPhoto", r.localPhotoBase64)
            if (r.endReason != null) o.put("endReason", r.endReason)
            if (r.saveMode != "auto") o.put("saveMode", r.saveMode)
            if (r.tournamentId != null) o.put("tournamentId", r.tournamentId)
            if (r.tournamentGameIndex > 0) o.put("tournamentGameIndex", r.tournamentGameIndex)
            if (r.tournamentTotalGames > 0) o.put("tournamentTotalGames", r.tournamentTotalGames)
            arr.put(o)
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
