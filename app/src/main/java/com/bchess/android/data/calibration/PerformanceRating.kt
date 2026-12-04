package com.bchess.android.data.calibration

import kotlin.math.pow

/**
 * Performance Rating — algoritmo FIDE-inspired 400.
 * Calcula un nuevo rating basado en un conjunto de partidas,
 * usando la fórmula: ELO_nuevo = ELO_anterior + K · (S - E)
 * donde E = expectativa = 1 / (1 + 10^((R_oponente - R_jugador)/400))
 *
 * Este es el algoritmo base; después se combina con otros métodos
 * (puzzles, apertura) usando weighting 1/σ².
 */
object PerformanceRating {

    /** Factor K estándar FIDE: 40 para rating < 2000, 20 para > 2500 */
    private const val K_FACTOR_GLOBAL = 40.0

    /** Delta para techo dinámico durante calibración */
    private const val CEILING_DELTA = 8.0

    /** Floor mínimo para el techo (evita colapsar muy rápido). */
    private const val CEILING_FLOOR = 3000.0

    /** Calcula la expectativa de ganar (0..1). */
    fun expectedScore(ratingPlayer: Double, ratingOpponent: Double): Double {
        return 1.0 / (1.0 + 10.0.pow((ratingOpponent - ratingPlayer) / 400.0))
    }

    /** Aplica la fórmula K · (S - E) y devuelve el nuevo rating. */
    fun computeNewRating(
        currentRating: Double,
        opponentRating: Double,
        score: Double, // 1 = gana, 0.5 = tablas, 0 = pierde
        kFactor: Double = K_FACTOR_GLOBAL
    ): Double {
        val e = expectedScore(currentRating, opponentRating)
        return currentRating + kFactor * (score - e)
    }

    /** Aplica techo dinámico durante calibración.
     *  ceiling -= delta · (E_me - S)
     *  Solo durante calibración; después del tercer oficial, no se aplica.
     */
    fun applyDynamicCeiling(
        currentEstimate: Double,
        opponentExpected: Double,
        score: Double,
        currentCeiling: Double
    ): Double {
        val delta = CEILING_DELTA
        val newCeiling = currentCeiling - delta * (opponentExpected - score)
        return maxOf(CEILING_FLOOR, newCeiling)
    }

    /** Convierte un resultado de partidad al score 0, 0.5, 1. */
    fun scoreFromResult(localWon: Boolean?, rivalWon: Boolean?): Double {
        return when {
            localWon == true && rivalWon != true -> 1.0   // local ganó
            rivalWon == true && localWon != true -> 0.0 // local perdió
            else -> 0.5                                  // tablas o desconocido
        }
    }
}
