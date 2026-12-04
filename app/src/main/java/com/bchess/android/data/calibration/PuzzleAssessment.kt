package com.bchess.android.data.calibration

import kotlin.math.exp
import kotlin.math.ln

/**
 * Puzzle Assessment — evalúa la habilidad de resolución de puzzles.
 * El usuario resuelve 12 puzzles con tiempo límite.
 * El rating de puzzles se convierte a un ELO equivalente y se usa
 * para el ensemble multi-método (weighting 1/σ²).
 *
 * Escala empírica (basada en datos típicos de puzzles Lichess/Chess.com):
 * - 12/12 resueltos: ELO ~ 2000+
 * - 10/12: ELO ~ 1700
 * - 8/12: ELO ~ 1400
 * - 6/12: ELO ~ 1100
 * - 4/12: ELO ~ 800
 * - 0/12: ELO ~ 400
 */
object PuzzleAssessment {

    private val NUM_PUZZLES = 12

    /** Convierte aciertos sobre 12 puzzles a un ELO estimado. */
    fun puzzlesToELO(aciertos: Int): Double {
        // Empirical mapping; could be refined with actual data
        val baseELO = 400.0
        val scale = 160.0 // each correct adds ~160 ELO (roughly)
        val capped = aciertos.coerceIn(0, NUM_PUZZLES)
        return baseELO + (capped * scale).toDouble()
    }

    /** Convierte un rating ELO a probabilidad de acierto esperada. */
    fun eloToExpectedScore(elo: Double): Double {
        // Using the 400-scale: probability of success decreases as Elo increases
        // A player of rating ELO vs puzzle of rating 1000 has certain success chance
        // Simplified: at ELO=1000, expect ~75% success; at ELO=2000, ~90%
        val relative = elo - 1000.0
        return 1.0 / (1.0 + exp(-relative / 400.0 * ln(3.0))) // smooth S-curve
    }

    /** Evalúa el rendimiento en puzzles y devuelve un RatingInfo-like structure. */
    data class Result(
        val aciertos: Int,           // 0..12
        val tiempoPromedioMs: Long,  // promedio en milisegundos
        val ratingEstimado: Double,  // ELO equivalente
        val sigma: Double,           // incertidumbre (alta al principio)
        val level: String            // "beginner", "intermediate", "advanced", "expert"
    )

    /** Ejecuta la evaluación de puzzles.
     *  En un caso real, aquí recibiríamos los 12 resultados (acierto/fallo + tiempo).
     *  Por ahora, devolvemos un ejemplo con 8/12.
     */
    fun evaluar(aciertos: Int, tiemposMs: List<Long>): Result {
        val promedioTiempo = if (tiemposMs.isNotEmpty()) {
            tiemposMs.average().toLong()  // promedio simple
        } else {
            30_000L // 30s por defecto
        }

        val rating = puzzlesToELO(aciertos)
        val sigma = when {
            aciertos >= 10 -> 100.0   // poco incierto
            aciertos >= 7 -> 150.0
            aciertos >= 5 -> 200.0
            else -> 300.0              // mucho incierto
        }

        val level = when {
            aciertos >= 10 -> "expert"
            aciertos >= 7 -> "advanced"
            aciertos >= 5 -> "intermediate"
            else -> "beginner"
        }

        return Result(
            aciertos = aciertos,
            tiempoPromedioMs = promedioTiempo,
            ratingEstimado = rating,
            sigma = sigma,
            level = level
        )
    }
}
