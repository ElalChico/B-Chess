package com.bchess.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifica que el motor Glicko-2 de Android reproduce EXACTAMENTE los
 * valores del motor de B-Chess Desktop (js/rating/rating-engine.js).
 *
 * Los valores esperados se generaron ejecutando el JS del Desktop con Node:
 *   nuevo                -> rating 1500, rd 350, display 800
 *   gana-vs-1500-rd200  -> rating 1673, rd 267, display 1139
 *   pierde-vs-1500-rd200-> rating 1327, rd 267, display 793
 *   empata-vs-1500-rd200-> rating 1500, rd 267, display 966
 *   3 ganadas vs 1200   -> 1571/284, 1611/254, 1638/235 (display 1003/1103/1168)
 *   gana-pierde vs 1200 -> 1571/284, 1243/254 (display 1003/735)
 */
class RatingEngineTest {

    private fun player(rating: Double = 1500.0, rd: Double = 350.0, vol: Double = 0.06) =
        RatingPlayer(rating = rating, rd = rd, vol = vol)

    @Test
    fun newPlayerUsesDesktopDefaults() {
        val p = player()
        assertEquals(1500, p.rating)
        assertEquals(350, p.rd)
        assertEquals(800, p.displayRating)
        assertTrue("Un jugador sin partidas es provisional", p.isProvisional)
    }

    @Test
    fun winningAgainstEqualOpponentMatchesDesktop() {
        val p = player()
        val opp = player(rating = 1500.0, rd = 200.0, vol = 0.01)
        Glicko2.update(p, opp, 1.0)
        assertEquals(1673, p.rating)
        assertEquals(267, p.rd)
        assertEquals(1139, p.displayRating)
    }

    @Test
    fun losingAgainstEqualOpponentMatchesDesktop() {
        val p = player()
        val opp = player(rating = 1500.0, rd = 200.0, vol = 0.01)
        Glicko2.update(p, opp, 0.0)
        assertEquals(1327, p.rating)
        assertEquals(267, p.rd)
        assertEquals(793, p.displayRating)
    }

    @Test
    fun drawingAgainstEqualOpponentMatchesDesktop() {
        val p = player()
        val opp = player(rating = 1500.0, rd = 200.0, vol = 0.01)
        Glicko2.update(p, opp, 0.5)
        assertEquals(1500, p.rating)
        assertEquals(267, p.rd)
        assertEquals(966, p.displayRating)
    }

    @Test
    fun threeWinsAgainstWeakerAiMatchDesktop() {
        val p = player()
        val opp = player(rating = 1200.0, rd = 50.0, vol = 0.01)
        Glicko2.update(p, opp, 1.0)
        assertEquals(1571, p.rating)
        assertEquals(284, p.rd)
        Glicko2.update(p, opp, 1.0)
        assertEquals(1611, p.rating)
        assertEquals(254, p.rd)
        Glicko2.update(p, opp, 1.0)
        assertEquals(1638, p.rating)
        assertEquals(235, p.rd)
        assertEquals(1168, p.displayRating)
    }

    @Test
    fun winThenLossAgainstWeakerAiMatchesDesktop() {
        val p = player()
        val opp = player(rating = 1200.0, rd = 50.0, vol = 0.01)
        Glicko2.update(p, opp, 1.0)
        assertEquals(1571, p.rating)
        Glicko2.update(p, opp, 0.0)
        assertEquals(1243, p.rating)
        assertEquals(254, p.rd)
        assertEquals(735, p.displayRating)
    }

    @Test
    fun conversionHelpersMatchDesktopConstants() {
        assertEquals(0.0, Glicko2.ratingToMu(1500.0), 1e-9)
        assertEquals(1500.0, Glicko2.muToRating(0.0), 1e-9)
        assertEquals(173.7178, Glicko2.phiToRd(1.0), 1e-9)
        assertEquals(2.014761872416068, Glicko2.rdToPhi(350.0), 1e-12)
    }

    @Test
    fun aiRatingMapsStrengthRangeLikeDesktop() {
        assertEquals(800, Glicko2.aiRatingForStrength(0))
        assertEquals(1200, Glicko2.aiRatingForStrength(50))
        assertEquals(1600, Glicko2.aiRatingForStrength(100))
        // Valores fuera de rango se saturan
        assertEquals(800, Glicko2.aiRatingForStrength(-20))
        assertEquals(1600, Glicko2.aiRatingForStrength(150))
    }

    @Test
    fun computeWithNoRecordsReturnsEmptyInfo() {
        val info = RatingEngine.compute(emptyList(), strengthPercent = 25)
        assertEquals(0, info.games)
        assertEquals(1500, info.rating)
        assertTrue(info.isProvisional)
    }

    @Test
    fun computeCountsResultsFromHistory() {
        val now = 1_700_000_000_000L
        val records = listOf(
            GameRecord(
                dateMs = now,
                opponent = "Stockfish",
                result = "1-0",
                localWon = true,
                localColorWhite = true,
                timeLabel = "5 + 0",
                movesSan = listOf("e4", "e5"),
                pgn = "",
                finalFen = "",
                gameType = GAME_TYPE_PRACTICE
            ),
            GameRecord(
                dateMs = now + 1000,
                opponent = "Stockfish",
                result = "1/2-1/2",
                localWon = null,
                localColorWhite = false,
                timeLabel = "5 + 0",
                movesSan = listOf("e4", "e5"),
                pgn = "",
                finalFen = "",
                gameType = GAME_TYPE_PRACTICE
            ),
            GameRecord(
                dateMs = now + 2000,
                opponent = "Rival",
                result = "0-1",
                localWon = false,
                localColorWhite = true,
                timeLabel = "5 + 0",
                movesSan = listOf("d4", "d5"),
                pgn = "",
                finalFen = "",
                gameType = GAME_TYPE_INTERNET
            )
        )
        val extended = records.map { GameRecordExtended.fromGameRecord(it) }
        val info = RatingEngine.compute(extended, strengthPercent = 25)
        assertEquals(3, info.games)
        assertEquals(1, info.wins)
        assertEquals(1, info.draws)
        assertEquals(1, info.losses)
        // Valores verificados contra el motor JS del Desktop para el mismo
        // escenario (gana vs IA 1000, empata vs IA 1000, pierde vs humano 1500):
        //   tras ganar vs IA   -> 1532 / rd 319
        //   tras empatar vs IA -> 1303 / rd 298
        //   tras perder vs humano -> 1218 / rd 250 (display 718)
        assertEquals(1218, info.rating)
        assertEquals(250, info.rd)
        assertEquals(718, info.displayRating)
        // Igual que el Desktop (isProv = rd > 100): con 3 partidas sigue provisional
        assertTrue("Con RD 250 el rating sigue siendo provisional", info.isProvisional)
    }
}
