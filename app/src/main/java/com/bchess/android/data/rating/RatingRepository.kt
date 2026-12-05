package com.bchess.android.data.rating

import android.content.Context
import com.bchess.android.data.GameRecord
import com.bchess.android.data.GameRecordExtended
import com.bchess.android.data.GAME_TYPE_PRACTICE
import com.bchess.android.data.RatingEngine
import com.bchess.android.data.RatingInfo
import com.bchess.android.data.Glicko2
import com.bchess.android.data.calibration.CalibrationService
import com.bchess.android.data.calibration.PerformanceRating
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

    /** Cargar o crear perfil nuevo. seedElo siembra el rating inicial según el nivel declarado. */
    fun initProfile(name: String, seedElo: Int = 1500) {
        val existing = profileDao.getCurrent()
        if (existing != null) {
            if (existing.username != name) {
                profileDao.update(existing.id, existing.currentElo, existing.currentSigma, "provisional", System.currentTimeMillis())
            }
            return
        }
        val seed = seedElo.coerceIn(400, 2200)
        profileDao.insert(
            ProfileEntity(
                id = UUID.randomUUID().toString(),
                username = name,
                displayName = name,
                currentMode = "clasico",
                currentElo = seed,
                currentSigma = 350.0,
                status = "provisional",
                calibrationGames = 0,
                globalScore = seed.toDouble(),
                configHash = ""
            )
        )
    }

    /** Rating del rival bot según la fuerza con la que se jugó la partida. */
    private fun botOpponentElo(record: GameRecord): Int =
        Glicko2.aiRatingForStrength(record.engineStrengthPercent ?: 25)

    /** Modalidad según el control de tiempo real de la partida (criterio FIDE). */
    private fun modeFor(record: GameRecord): String {
        if (record.initialTimeMs <= 0) return "clasico"
        val totalSeconds = record.initialTimeMs / 1000 + (record.incrementMs / 1000) * 40
        return when {
            totalSeconds < 180 -> "bullet"
            totalSeconds < 600 -> "blitz"
            totalSeconds < 3600 -> "rapido"
            else -> "clasico"
        }
    }

    /** Convierte una partida almacenada en Room al modelo que consume Glicko-2. */
    private fun MatchEntity.toExtended(): GameRecordExtended = GameRecordExtended(
        base = GameRecord(
            id = id,
            dateMs = dateMs,
            opponent = "Rival",
            result = result,
            localWon = when (result) {
                "1-0" -> if (localColor == "white") true else if (localColor == "black") false else null
                "0-1" -> if (localColor == "black") true else if (localColor == "white") false else null
                else -> null
            },
            localColorWhite = localColor == "white",
            timeLabel = timeControl,
            movesSan = emptyList(),
            pgn = pgn,
            finalFen = fen,
            gameType = if (isBot) GAME_TYPE_PRACTICE else "bt",
            engineStrengthPercent = null
        )
    )

    /** Guarda una partida y recalcula el rating. */
    fun recordGame(record: GameRecord) {
        val current = profileDao.getCurrent() ?: return
        val isBot = record.gameType == GAME_TYPE_PRACTICE
        val opponentElo = if (isBot) botOpponentElo(record) else 1500
        val mode = modeFor(record)

        // 1. Guardar partida compacta (máx. 1000, limpiamos antiguas)
        matchDao.insertAll(
            MatchEntity(
                id = record.id.ifBlank { UUID.randomUUID().toString() },
                fen = record.finalFen,
                localColor = if (record.localColorWhite) "white" else "black",
                opponentColor = if (record.localColorWhite) "black" else "white",
                startTimeMs = record.initialTimeMs,
                incrementMs = record.incrementMs,
                timeControl = record.timeLabel,
                result = record.result,
                opponentElo = opponentElo,
                opponentSigma = 200.0,
                engineLevel = record.engineLevel?.toString()
                    ?: if (isBot) "stockfish" else "human",
                isBot = isBot,
                pgn = record.pgn,
                dateMs = record.dateMs,
                mode = mode
            )
        )
        matchDao.cleanOldMatches(1000)

        // 2. Recalcular rating con Glicko-2 SOLO sobre partidas contra humanos:
        // las contra bots cuentan para la calibración (se almacenan) pero no
        // mueven el ELO oficial (decisión sellada del plan ELO v2.0).
        val allMatches = matchDao.getAll()
        val ratedRecords = allMatches.filter { !it.isBot }.map { it.toExtended() }
        val strength = record.engineStrengthPercent ?: 25
        val info: RatingInfo = if (ratedRecords.isEmpty()) RatingInfo.EMPTY
        else RatingEngine.compute(ratedRecords, strength)

        // 3. Determinar nuevo estado: el conteo de calibración incluye bots.
        val games = allMatches.size
        val newStatus = when {
            games >= 100 && info.rd < 100 -> "elite"
            games >= 50 && info.rd < 200 -> "stable"
            games >= 10 && info.rd < 400 -> "official"
            games < 3 -> "provisional"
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
                opponentElo = opponentElo,
                opponentSigma = 200.0,
                mode = mode,
                location = if (isBot) "bot" else "online",
                gameResult = record.result,
                isBot = isBot
            )
        )
        historyDao.cleanOldHistory(500)

        // 6. Inicializar modalidades usadas si no existen
        if (modalityDao.getByName("clasico") == null) {
            modalityDao.insert(ModalityEntity(modeName = "clasico"))
        }
        if (modalityDao.getByName(mode) == null) {
            modalityDao.insert(ModalityEntity(modeName = mode))
        }
    }

    /**
     * Recalibra el rating desde cero con el ensemble 1/σ² del plan ELO v2.0:
     * prior Glicko-2 (partidas rated) + Performance Rating (algoritmo 400).
     * Devuelve (elo, sigma, status) o null si no hay perfil o partidas.
     */
    fun recalibrate(): Triple<Int, Double, String>? {
        val current = profileDao.getCurrent() ?: return null
        val allMatches = matchDao.getAll()
        if (allMatches.isEmpty()) return null

        // Estimación Glicko-2 sobre partidas rated (no bot).
        val rated = allMatches.filter { !it.isBot }.map { it.toExtended() }
        val info: RatingInfo = if (rated.isEmpty()) RatingInfo.EMPTY
        else RatingEngine.compute(rated, 25)

        // Performance Rating (FIDE 400) sobre TODAS las partidas con resultado.
        var performance = current.currentElo.toDouble()
        allMatches.sortedBy { it.dateMs }.forEach { m ->
            val score = when (m.result) {
                "1-0" -> if (m.localColor == "white") 1.0 else 0.0
                "0-1" -> if (m.localColor == "black") 1.0 else 0.0
                else -> 0.5
            }
            performance = PerformanceRating.computeNewRating(
                performance, m.opponentElo.toDouble(), score
            )
        }

        val result = CalibrationService.calibrate(
            currentRating = current.currentElo.toDouble(),
            currentSigma = current.currentSigma,
            newEstimate = performance,
            newSigma = max(50.0, info.rd.toDouble()),
            gamesInMode = allMatches.size,
            currentCeiling = 3500.0
        )
        profileDao.update(current.id, result.first, result.second, result.third, System.currentTimeMillis())
        historyDao.insert(
            RatingHistoryEntity(
                id = UUID.randomUUID().toString(),
                profileId = current.id,
                ratingDate = System.currentTimeMillis(),
                eloBefore = current.currentElo,
                sigmaBefore = current.currentSigma,
                eloAfter = result.first,
                sigmaAfter = result.second,
                opponentElo = 0,
                opponentSigma = 0.0,
                mode = "clasico",
                location = "recalibration",
                gameResult = "1/2-1/2",
                isBot = false
            )
        )
        return result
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

    /** Borra TODA la cuenta: perfil, partidas, historial y modalidades. */
    fun wipeAllData() {
        matchDao.deleteAll()
        historyDao.deleteAll()
        modalityDao.deleteAll()
        profileDao.deleteAll()
    }
}
