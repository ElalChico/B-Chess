package com.bchess.android.data.rating

import android.content.Context
import com.bchess.android.data.GameRecord
import com.bchess.android.data.GameRecordExtended
import com.bchess.android.data.GAME_TYPE_PRACTICE
import com.bchess.android.data.RatingEngine
import com.bchess.android.data.RatingPlayer
import com.bchess.android.data.rating.dao.MatchDao
import com.bchess.android.data.rating.dao.ModalityDao
import com.bchess.android.data.rating.dao.ProfileDao
import com.bchess.android.data.rating.dao.RatingHistoryDao
import com.bchess.android.data.rating.entity.MatchEntity
import com.bchess.android.data.rating.entity.ModalityEntity
import com.bchess.android.data.rating.entity.ProfileEntity
import com.bchess.android.data.rating.entity.RatingHistoryEntity
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/** Puente entre ViewModel/UI y la Room database de rating. */
class RatingRepository(private val ctx: Context) {

    private val db = RatingDatabase.getDatabase(ctx)

    val profileDao: ProfileDao get() = db.profileDao()
    val matchDao: MatchDao get() = db.matchDao()
    val modalityDao: ModalityDao get() = db.modalityDao()
    val historyDao: RatingHistoryDao get() = db.ratingHistoryDao()

    val profile: ProfileEntity? get() = profileDao.getCurrent()

    /** Cargar o crear perfil nuevo. */
    fun initProfile(name: String) {
        val existing = profileDao.getCurrent()
        if (existing != null) {
            if (existing.username != name) {
                profileDao.update(existing.id, existing.currentElo, existing.currentSigma, "provisional", System.currentTimeMillis())
            }
            return
        }
        profileDao.insert(
            ProfileEntity(
                id = UUID.randomUUID().toString(),
                username = name,
                displayName = name,
                currentMode = "clasico",
                currentElo = 1500,
                currentSigma = 200.0,
                status = "provisional",
                calibrationGames = 0,
                globalScore = 1500.0,
                configHash = ""
            )
        )
    }

    /** Guarda una partida y recalcula el rating. */
    fun recordGame(record: GameRecord) {
        val current = profileDao.getCurrent() ?: return

        // 1. Guardar partida compacta (máx. 1000, limpiamos antiguas)
        matchDao.insertAll(
            MatchEntity(
                id = record.id.ifBlank { UUID.randomUUID().toString() },
                fen = record.finalFen,
                localColor = if (record.localColorWhite) "white" else "black",
                opponentColor = if (record.localColorWhite) "black" else "white",
                startTimeMs = record.dateMs,
                incrementMs = 0L,
                timeControl = record.timeLabel,
                result = record.result,
                opponentElo = 1500,
                opponentSigma = 200.0,
                engineLevel = if (record.gameType == GAME_TYPE_PRACTICE) "stockfish" else "human",
                isBot = record.gameType == GAME_TYPE_PRACTICE,
                pgn = record.pgn,
                dateMs = record.dateMs,
                mode = "clasico"
            )
        )
        matchDao.cleanOldMatches(1000)

        // 2. Recalcular rating con Glicko-2 sobre el historial
        val allRecords = matchDao.getAll().map { m ->
            GameRecordExtended(
                base = GameRecord(
                    id = m.id,
                    dateMs = m.dateMs,
                    opponent = "Rival",
                    result = m.result,
                    localWon = when (m.result) {
                        "1-0" -> true
                        "0-1" -> false
                        else -> null
                    },
                    localColorWhite = m.localColor == "white",
                    timeLabel = m.timeControl,
                    movesSan = emptyList(),
                    pgn = m.pgn,
                    finalFen = m.fen,
                    gameType = if (m.isBot) GAME_TYPE_PRACTICE else "bt",
                    engineStrengthPercent = null
                )
            )
        }

        val strength = record.engineStrengthPercent ?: 50
        val info = RatingEngine.compute(allRecords, strength)

        // 3. Determinar nuevo estado
        val games = current.calibrationGames + 1
        val newStatus = when {
            games < 5 && info.rd > 300 -> "provisional"
            games >= 10 && info.rd < 200 -> "official"
            games >= 50 && info.rd < 100 -> "elite"
            else -> current.status
        }

        val newElo = info.displayRating
        val newSigma = max(200.0, info.rd * 1.5)

        // 4. Persistir perfil
        profileDao.update(
            id = current.id,
            elo = newElo,
            sigma = newSigma,
            status = newStatus,
            now = System.currentTimeMillis()
        )

        // 5. Guardar entrada de historial
        historyDao.insert(
            RatingHistoryEntity(
                id = UUID.randomUUID().toString(),
                profileId = current.id,
                ratingDate = System.currentTimeMillis(),
                eloBefore = current.currentElo,
                sigmaBefore = current.currentSigma,
                eloAfter = newElo,
                sigmaAfter = newSigma,
                opponentElo = 1500,
                opponentSigma = 200.0,
                mode = "clasico",
                location = if (record.gameType == GAME_TYPE_PRACTICE) "bot" else "online",
                gameResult = record.result,
                isBot = record.gameType == GAME_TYPE_PRACTICE
            )
        )
        historyDao.cleanOldHistory(500)

        // 6. Inicializar modalidad por defecto si no existe
        if (modalityDao.getByName("clasico") == null) {
            modalityDao.insert(ModalityEntity(modeName = "clasico"))
        }
    }

    fun getCurrentProfile(): ProfileEntity? = profileDao.getCurrent()

    fun getRatingHistory(mode: String? = null): List<RatingHistoryEntity> =
        if (mode != null) historyDao.findByMode(mode) else historyDao.getAll()

    fun getStats(): Triple<Int, Int, Int> {
        val h = historyDao.getLast(100)
        return Triple(
            h.count { it.gameResult == "1-0" },
            h.count { it.gameResult == "1/2-1/2" },
            h.count { it.gameResult == "0-1" }
        )
    }

    fun deleteAllData() {
        val p = profileDao.getCurrent()
        p?.let { profileDao.delete(it.id) }
    }
}
