package com.bchess.android.data.calibration

import kotlin.math.sqrt
import kotlin.math.roundToInt

/**
 * Calibration Service — ensemble multi-método con weighting 1/σ².
 *
 * Combina:
 *   1. Performance Rating (partidas reales)        → σ1, estimate1
 *   2. Puzzle Assessment                             → σ2, estimate2
 *   3. Glicko-2 engine (rating actual)             → σ3, estimate3
 *
 * Formula de weighting:
 *   weight_i = 1 / σ_i²
 *   combined_estimate = Σ(weight_i · estimate_i) / Σ(weight_i)
 *   combined_σ² = 1 / Σ(weight_i)
 *
 * Transición a "official":
 *   - sigma combinada < 400 y gamesEnModo >= 20 → official
 *   - sigma combinada < 200 y gamesEnModo >= 50 → stable
 *   - sigma combinada < 100 y gamesEnModo >= 100 → elite
 */
object CalibrationService {

    /** Weighting factor: 1 / sigma² */
    private fun weight(sigma: Double): Double = if (sigma > 0) 1.0 / (sigma * sigma) else 0.0

    /** Combina estimates de varios métodos usando weighting 1/σ². */
    fun combineEstimates(
        estimates: List<CalibrationEstimate>
    ): CombinedResult {
        if (estimates.isEmpty()) {
            return CombinedResult(
                combinedEstimate = 1500.0,
                combinedSigma = 400.0,
                weights = emptyList(),
                status = "uncalibrated"
            )
        }

        // Calcular weights
        val weights = estimates.map { weight(it.sigma) }

        // Sum of weights
        val sumWeights = weights.sum()

        // Si todos los sigmas son infinitos (sin datos), fallback
        if (sumWeights == 0.0) {
            return CombinedResult(
                combinedEstimate = 1500.0,
                combinedSigma = 400.0,
                weights = weights,
                status = "uncalibrated"
            )
        }

        // Combined estimate: weighted average
        val weightedSum = estimates.sumOf { it.estimate * it.weight }
        val combinedEstimate = weightedSum / sumWeights

        // Combined sigma: 1 / sqrt(Σ weight)
        val combinedSigma = sqrt(1.0 / sumWeights)

        // Determinar status basado en combinedSigma y games count
        val status = determineStatus(combinedSigma)

        return CombinedResult(
            combinedEstimate = combinedEstimate,
            combinedSigma = combinedSigma,
            weights = weights,
            status = status
        )
    }

    /** Determina el status basado en σ combinado. */
    private fun determineStatus(combinedSigma: Double): String = when {
        combinedSigma < 100 -> "elite"
        combinedSigma < 200 -> "stable"
        combinedSigma < 400 -> "official"
        combinedSigma < 600 -> "provisional"
        else -> "uncalibrated"
    }

    /** Datos de una estimación individual. */
    data class CalibrationEstimate(
        val estimate: Double,   // rating estimado por el método
        val sigma: Double,      // incertidumbre σ del método
        val weight: Double,     // 1/σ² peso
        val method: String      // nombre del método
    )

    /** Resultado combinado. */
    data class CombinedResult(
        val combinedEstimate: Double,
        val combinedSigma: Double,
        val weights: List<Double>,
        val status: String
    )

    /** Aplica la transición de status y techo durante calibración.
     *  Devuelve el nuevo rating y sigma, y el status resultante.
     */
    fun calibrate(
        currentRating: Double,
        currentSigma: Double,
        newEstimate: Double,
        newSigma: Double,
        gamesInMode: Int,
        currentCeiling: Double
    ): Triple<Int, Double, String> {
        // Weighted combination with current rating (as prior)
        val priorWeight = weight(currentSigma)
        val newWeight = weight(newSigma)
        val totalWeight = priorWeight + newWeight

        val combinedSigma = sqrt(1.0 / totalWeight)
        val combinedEstimate = (priorWeight * currentRating + newWeight * newEstimate) / totalWeight

        // Estado base según sigma
        val status = determineStatusFromSigma(combinedSigma)

        // Determinar status final según partidas jugadas en el modo
        val finalStatus = when {
            gamesInMode >= 20 && combinedSigma < 400 -> "official"
            gamesInMode >= 50 && combinedSigma < 200 -> "stable"
            gamesInMode >= 100 && combinedSigma < 100 -> "elite"
            gamesInMode < 3 && combinedSigma > 300 -> "provisional"
            else -> status
        }

        // Techo dinámico solo durante calibración activa (primeras 5 partidas):
        // ceiling -= delta * (E_oponente - S), limitado por [estimate + 3σ, 3500]
        val finalEstimate = if (gamesInMode < 5) {
            val minCeiling = combinedEstimate + 3 * combinedSigma
            val newCeiling = (currentCeiling - 8.0 * (1500.0 - 0.5)).coerceIn(minCeiling, 3500.0)
            combinedEstimate.coerceAtMost(newCeiling)
        } else {
            combinedEstimate.coerceAtMost(currentCeiling)
        }

        return Triple(
            finalEstimate.roundToInt(),
            combinedSigma.coerceAtMost(350.0).roundToInt().toDouble(),
            finalStatus
        )
    }

    /** Determina status basado solo en sigma. */
    private fun determineStatusFromSigma(sigma: Double): String = when {
        sigma < 100 -> "elite"
        sigma < 200 -> "stable"
        sigma < 400 -> "official"
        sigma < 600 -> "provisional"
        else -> "uncalibrated"
    }
}
