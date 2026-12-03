package com.bchess.android.data

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Rating Glicko-2 — réplica exacta de B-Chess Desktop
 * (js/rating/rating-engine.js + js/rating/rating-manager.js).
 *
 * Se usa para mostrar el rating del jugador en el Perfil, con la misma
 * matemática (mu / phi / volatilidad, Newton-Raphson para la volatilidad y
 * rating conservador = rating - 2*RD).
 */
object Glicko2 {
    const val TAU = 0.5
    const val DEFAULT_RATING = 1500.0
    const val DEFAULT_RD = 350.0
    const val DEFAULT_VOL = 0.06

    /** Rango de rating usado por el Desktop para la dificultad de la IA. */
    const val AI_RATING_MIN = 800
    const val AI_RATING_MAX = 1600

    private val Q = ln(10.0) / 400.0
    private val PI2 = PI * PI

    fun ratingToMu(rating: Double): Double = (rating - 1500.0) / 173.7178
    fun muToRating(mu: Double): Double = 173.7178 * mu + 1500.0
    fun rdToPhi(rd: Double): Double = rd / 173.7178
    fun phiToRd(phi: Double): Double = phi * 173.7178

    private fun g(phi: Double): Double = 1.0 / sqrt(1.0 + 3.0 * phi * phi / PI2)

    /** Expectativa de ganar del jugador frente al rival (0..1). */
    fun expectedScore(mu: Double, muJ: Double, phiJ: Double): Double =
        1.0 / (1.0 + exp(-g(phiJ) * (mu - muJ)))

    /** Actualiza el jugador tras un resultado (score: 1 gana, 0.5 tablas, 0 pierde). */
    fun update(player: RatingPlayer, opponent: RatingPlayer, score: Double) {
        val mu = player.mu
        val phi = player.phi
        val muJ = opponent.mu
        val phiJ = opponent.phi

        val gPhiJ = g(phiJ)
        val e = expectedScore(mu, muJ, phiJ)
        val v = 1.0 / (gPhiJ * gPhiJ * e * (1.0 - e))
        val delta = v * gPhiJ * (score - e)

        // Nueva volatilidad (Newton-Raphson, idéntico al Desktop)
        val a = ln(player.vol * player.vol)
        val tau = TAU
        val phiSq = phi * phi

        fun f(x: Double): Double {
            val eX = exp(x)
            val denom = phiSq + v + eX
            return eX * (delta * delta - phiSq - v - eX) / (2.0 * denom * denom) - (x - a) / (tau * tau)
        }

        var aa = a
        var bb = if (delta * delta > phiSq + v) ln(delta * delta - phiSq - v) else a - tau
        var fa = f(aa)
        var fb = f(bb)

        var i = 0
        while (i < 100 && kotlin.math.abs(bb - aa) > 1e-6) {
            val c = aa + (aa - bb) * fa / (fb - fa)
            val fc = f(c)
            if (fc * fb <= 0.0) {
                aa = bb
                fa = fb
            } else {
                fa /= 2.0
            }
            bb = c
            fb = fc
            i++
        }

        val vol = exp(aa / 2.0)
        val phiStar = sqrt(phiSq + vol * vol)
        val phiNew = 1.0 / sqrt(1.0 / (phiStar * phiStar) + 1.0 / v)
        val muNew = mu + phiNew * phiNew * gPhiJ * (score - e)

        player.mu = muNew
        player.phi = phiNew
        player.vol = vol
    }

    /** Rating del rival artificial según el nivel del motor (0..100 %). */
    fun aiRatingForStrength(strengthPercent: Int): Int {
        val pct = strengthPercent.coerceIn(0, 100)
        return (AI_RATING_MIN + (AI_RATING_MAX - AI_RATING_MIN) * pct / 100.0).roundToInt()
    }
}

/** Jugador con su rating Glicko-2 (mu / phi / volatilidad). */
class RatingPlayer(
    rating: Double = Glicko2.DEFAULT_RATING,
    rd: Double = Glicko2.DEFAULT_RD,
    vol: Double = Glicko2.DEFAULT_VOL
) {
    var mu: Double = Glicko2.ratingToMu(rating)
    var phi: Double = Glicko2.rdToPhi(rd)
    var vol: Double = vol

    /** Rating real (sin descontar incertidumbre). */
    val rating: Int get() = Glicko2.muToRating(mu).roundToInt()

    /** Desviación estándar (incertidumbre). */
    val rd: Int get() = Glicko2.phiToRd(phi).roundToInt()

    /** Rating conservador para mostrar (rating - 2*RD), como en el Desktop. */
    val displayRating: Int get() = max(100, rating - 2 * rd)

    /** Provisional mientras la incertidumbre sea alta. */
    val isProvisional: Boolean get() = rd > 100
}

/** Resumen del rating del jugador local. */
data class RatingInfo(
    val rating: Int,
    val displayRating: Int,
    val rd: Int,
    val isProvisional: Boolean,
    val games: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int
) {
    companion object {
        val EMPTY = RatingInfo(
            rating = Glicko2.DEFAULT_RATING.toInt(),
            displayRating = Glicko2.DEFAULT_RATING.toInt(),
            rd = Glicko2.DEFAULT_RD.toInt(),
            isProvisional = true,
            games = 0,
            wins = 0,
            draws = 0,
            losses = 0
        )
    }
}

/**
 * Calcula el rating del jugador local reproduciendo su historial con
 * Glicko-2 (mismo criterio que el Desktop).
 */
object RatingEngine {

    /** Rating por defecto de un rival humano desconocido. */
    private const val HUMAN_RATING = 1500
    private const val HUMAN_RD = 200.0
    private const val AI_RD = 50.0
    private const val AI_VOL = 0.01

    fun compute(records: List<GameRecordExtended>, strengthPercent: Int): RatingInfo {
        if (records.isEmpty()) return RatingInfo.EMPTY
        val chrono = records.sortedBy { it.dateMs }
        val me = RatingPlayer()
        var wins = 0
        var draws = 0
        var losses = 0

        chrono.forEach { r ->
            val score = when (r.localWon) {
                true -> 1.0
                false -> 0.0
                null -> 0.5
            }
            when (r.localWon) {
                true -> wins++
                false -> losses++
                null -> draws++
            }
            val vsAi = r.gameType == GAME_TYPE_PRACTICE
            // Se usa la fuerza REAL con la que se jugó esa partida (guardada en
            // el historial). Solo para partidas antiguas sin ese dato se usa la
            // fuerza actual.
            val oppStrength = r.engineStrengthPercent ?: strengthPercent
            val oppRating = if (vsAi) Glicko2.aiRatingForStrength(oppStrength) else HUMAN_RATING
            val opponent = RatingPlayer(
                rating = oppRating.toDouble(),
                rd = if (vsAi) AI_RD else HUMAN_RD,
                vol = AI_VOL
            )
            Glicko2.update(me, opponent, score)
        }

        return RatingInfo(
            rating = me.rating,
            displayRating = me.displayRating,
            rd = me.rd,
            isProvisional = me.isProvisional,
            games = chrono.size,
            wins = wins,
            draws = draws,
            losses = losses
        )
    }
}
