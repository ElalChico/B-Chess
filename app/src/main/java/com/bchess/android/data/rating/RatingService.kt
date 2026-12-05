package com.bchess.android.data.rating

import android.content.Context
import com.bchess.android.data.GameRecord
import com.bchess.android.data.rating.entity.ProfileEntity

/** API pública de rating usada por UI y ViewModels. */
class RatingService private constructor(private val repository: RatingRepository) {

    val profile: ProfileEntity? get() = repository.profile
    val repo: RatingRepository get() = repository

    companion object {
        @Volatile
        private var INSTANCE: RatingService? = null

        fun init(repository: RatingRepository): RatingService {
            return INSTANCE ?: synchronized(this) {
                RatingService(repository).also { INSTANCE = it }
            }
        }

        fun get(): RatingService = INSTANCE
            ?: throw IllegalStateException("RatingService no inicializado. Llama a init(repository) primero.")

        /** Devuelve la instancia creándola si aún no se inicializó (evita carreras con la UI). */
        fun getOrCreate(context: Context): RatingService = INSTANCE ?: synchronized(this) {
            INSTANCE ?: RatingService(RatingRepository(context.applicationContext)).also { INSTANCE = it }
        }
    }

    fun recordGame(record: GameRecord) = repository.recordGame(record)

    fun getCurrentProfile(): ProfileEntity? = repository.getCurrentProfile()

    fun getCurrentRating(): Triple<Int, Double, Boolean> {
        val p = repository.getCurrentProfile()
            ?: return Triple(1500, 200.0, true)
        return Triple(p.currentElo, p.currentSigma, p.status == "provisional")
    }

    fun getCalibrationStatus(): String =
        repository.getCurrentProfile()?.status ?: "uncalibrated"

    fun getCurrentMode(): String =
        repository.getCurrentProfile()?.currentMode ?: "clasico"

    fun getGlobalScore(): Double =
        repository.getCurrentProfile()?.globalScore ?: 1500.0

    fun resetProfile() = repository.deleteAllData()
}
