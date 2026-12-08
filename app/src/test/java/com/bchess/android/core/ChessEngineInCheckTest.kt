package com.bchess.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresión: posición real reportada por un usuario (jaque del caballo ♞c2).
 * El motor SÍ debe tener Qxc2 como jugada legal, y el premove que captura al
 * atacante debe ejecutarse (no descartarse).
 */
class ChessEngineInCheckTest {

    private val screenshotFen =
        "1rbqkb1r/pppp1ppp/5n2/4p1BN/4P3/3P4/PPn1BPPP/RN1QK2R w KQk - 0 1"

    private fun sq(name: String): Int = Move.algebraicToSquare(name)!!

    @Test
    fun `en jaque por el caballo en c2 la dama puede capturarlo`() {
        val e = ChessEngine()
        assertTrue(e.parseFEN(screenshotFen))
        assertEquals(Color.WHITE, e.sideToMove())
        assertTrue(e.isInCheck(Color.WHITE))

        val legal = e.legalMoves()
        assertTrue(
            "Qxc2 debe ser jugada legal (d1→c2): $legal",
            legal.any { it.from == sq("d1") && it.to == sq("c2") }
        )
    }

    @Test
    fun `el premove de la dama al atacante se ejecuta aun estando en jaque`() {
        val e = ChessEngine()
        assertTrue(e.parseFEN(screenshotFen))
        val out = PremoveExecutor.execute(e, listOf(sq("d1") to sq("c2")), Color.WHITE)
        assertTrue(
            "El premove que captura al atacante debe ejecutarse: $out",
            out is PremoveExecutor.Outcome.Executed
        )
        assertEquals(Color.BLACK, e.sideToMove())
        assertEquals(Color.WHITE, e.pieceAt(sq("c2"))?.color)
    }

    @Test
    fun `un premove que no resuelve el jaque se descarta`() {
        val e = ChessEngine()
        assertTrue(e.parseFEN(screenshotFen))
        // a2-a3 no resuelve el jaque del caballo: la cola se descarta.
        val out = PremoveExecutor.execute(e, listOf(sq("a2") to sq("a3")), Color.WHITE)
        assertTrue(
            "Un premove ilegal invalida la cola: $out",
            out is PremoveExecutor.Outcome.Invalid
        )
        assertEquals(Color.WHITE, e.sideToMove())
    }
}
