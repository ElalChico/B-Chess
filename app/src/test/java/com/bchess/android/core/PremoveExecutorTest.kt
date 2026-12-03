package com.bchess.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de la política de premoves y del motor base.
 *
 * Cubren los bugs reportados en Práctica:
 *  - los premoves se perdían al tocar el tablero,
 *  - un premove inválido dejaba el resto de la cola colgado,
 *  - en jaque la cola no se cancelaba,
 *  - y la partida se bloqueaba (nadie movía) porque doMove devolvía `true`
 *    sin aplicar la jugada.
 */
class PremoveExecutorTest {

    private fun sq(name: String): Int = Move.algebraicToSquare(name)!!

    private fun apply(engine: ChessEngine, from: String, to: String) {
        val f = sq(from); val t = sq(to)
        val move = engine.legalMoves().firstOrNull { it.from == f && it.to == t }
            ?: error("Jugada no legal: $from-$to")
        assertTrue("doMove debe aplicar $from-$to", engine.doMove(move))
    }

    /** 1.e4 e5 2.Bc4 Nf6 → turno del blanco, sin jaque. */
    private fun engineBeforeCheckmate(): ChessEngine {
        val e = ChessEngine()
        e.reset()
        apply(e, "e2", "e4")
        apply(e, "e7", "e5")
        apply(e, "f1", "c4")
        apply(e, "g8", "f6")
        return e
    }

    /** 1.e4 e5 2.Bc4 Nf6 3.Bxf7+ → el negro está en jaque (no es mate). */
    private fun engineInCheck(): ChessEngine {
        val e = engineBeforeCheckmate()
        apply(e, "c4", "f7")
        assertTrue("El negro debe estar en jaque", e.isInCheck(Color.BLACK))
        return e
    }

    @Test
    fun `cola vacia no hace nada`() {
        val e = engineBeforeCheckmate()
        val out = PremoveExecutor.execute(e, emptyList(), Color.WHITE)
        assertTrue(out is PremoveExecutor.Outcome.Noop)
    }

    @Test
    fun `no es el turno del jugador no hace nada`() {
        val e = engineBeforeCheckmate()
        // Turno del blanco: se pasa BLACK, luego no es su turno.
        val out = PremoveExecutor.execute(e, listOf(sq("e4") to sq("e5")), Color.BLACK)
        assertTrue(out is PremoveExecutor.Outcome.Noop)
        // El estado no cambia.
        assertEquals(Color.WHITE, e.sideToMove())
    }

    @Test
    fun `premove valido se aplica y deja el resto de la cola`() {
        val e = engineBeforeCheckmate()
        // d2-d4 (avance doble) y g1-f3: ambos legales para el blanco.
        val queue = listOf(sq("d2") to sq("d4"), sq("g1") to sq("f3"))
        val out = PremoveExecutor.execute(e, queue, Color.WHITE)
        assertTrue("Debe ejecutarse el premove: $out", out is PremoveExecutor.Outcome.Executed)
        val ex = out as PremoveExecutor.Outcome.Executed
        assertEquals(1, ex.remaining.size)
        assertEquals(sq("g1") to sq("f3"), ex.remaining.first())
        // La jugada se aplicó de verdad: el peón de d2 está ahora en d4.
        assertEquals(Color.BLACK, e.sideToMove())
        val piece = e.pieceAt(sq("d4"))
        assertTrue("Debe haber un peón blanco en d4", piece != null && piece.color == Color.WHITE)
        assertTrue("d2 debe estar vacía", e.pieceAt(sq("d2")) == null)
        // El SAN se calcula antes de aplicar la jugada (no queda vacío).
        assertTrue("El SAN no debe estar vacío: ${ex.san}", ex.san.isNotBlank())
    }

    @Test
    fun `jaque cancela toda la cola`() {
        val e = engineInCheck()
        val queue = listOf(sq("h7") to sq("h8"), sq("d7") to sq("d8"))
        val out = PremoveExecutor.execute(e, queue, Color.BLACK)
        assertTrue("En jaque la cola se descarta: $out", out is PremoveExecutor.Outcome.InCheck)
        // La posición no cambia (no se aplicó ninguna jugada).
        assertEquals(Color.BLACK, e.sideToMove())
    }

    @Test
    fun `premove imposible invalida toda la cola`() {
        val e = engineBeforeCheckmate()
        // El peón de e4 no puede ir a e8.
        val queue = listOf(sq("e4") to sq("e8"), sq("d2") to sq("d4"))
        val out = PremoveExecutor.execute(e, queue, Color.WHITE)
        assertTrue("Un premove inválido invalida la cola: $out", out is PremoveExecutor.Outcome.Invalid)
        // La posición no cambia.
        assertEquals(Color.WHITE, e.sideToMove())
    }

    @Test
    fun `premove de una pieza que no existe invalida la cola`() {
        val e = engineBeforeCheckmate()
        // d4 está vacía.
        val queue = listOf(sq("d4") to sq("d5"), sq("e4") to sq("e5"))
        val out = PremoveExecutor.execute(e, queue, Color.WHITE)
        assertTrue("Pieza inexistente: $out", out is PremoveExecutor.Outcome.Invalid)
    }

    @Test
    fun `premove de una pieza del rival invalida la cola`() {
        val e = engineBeforeCheckmate()
        // e5 es un peón negro: no es nuestra pieza.
        val queue = listOf(sq("e5") to sq("e6"))
        val out = PremoveExecutor.execute(e, queue, Color.WHITE)
        assertTrue("Pieza del rival: $out", out is PremoveExecutor.Outcome.Invalid)
    }

    // ---------- Cancelar la cola tocando una casilla vacía ----------

    @Test
    fun `tocar una casilla vacia cancela la cola de premoves`() {
        assertTrue(
            "Casilla vacía sin destino válido: debe cancelar",
            PremoveExecutor.shouldCancelQueueOnTap(squareHasPiece = false, isLegalTarget = false)
        )
    }

    @Test
    fun `tocar el destino valido de una pieza encola el premove y no cancela`() {
        assertTrue(
            "Destino válido: NO debe cancelar",
            !PremoveExecutor.shouldCancelQueueOnTap(squareHasPiece = false, isLegalTarget = true)
        )
    }

    @Test
    fun `tocar una casilla con pieza nunca cancela la cola`() {
        assertTrue(
            "Hay pieza en la casilla: NO debe cancelar",
            !PremoveExecutor.shouldCancelQueueOnTap(squareHasPiece = true, isLegalTarget = false)
        )
        assertTrue(
            "Hay pieza en la casilla: NO debe cancelar",
            !PremoveExecutor.shouldCancelQueueOnTap(squareHasPiece = true, isLegalTarget = true)
        )
    }

    // ---------- Motor base ----------

    @Test
    fun `doMove con casilla de origen vacia no aplica nada y devuelve false`() {
        val e = ChessEngine()
        e.reset()
        val before = e.snapshot
        // d4 está vacía en la posición inicial.
        val ok = e.doMove(Move(sq("d4"), sq("d5")))
        assertTrue("doMove debe fallar si no hay pieza", !ok)
        assertEquals("El tablero no debe cambiar", before.sideToMove, e.snapshot.sideToMove)
        assertTrue("El tablero no debe cambiar", e.pieceAt(sq("e2")) != null)
    }

    @Test
    fun `doMove con pieza del rival no aplica nada`() {
        val e = ChessEngine()
        e.reset()
        val ok = e.doMove(Move(sq("e7"), sq("e5"))) // peón negro con el blanco al mover
        assertTrue("doMove debe fallar si la pieza no es del turno", !ok)
        assertEquals(Color.WHITE, e.sideToMove())
    }

    @Test
    fun `doMove valido cambia el turno`() {
        val e = ChessEngine()
        e.reset()
        val ok = e.doMove(Move(sq("e2"), sq("e4")))
        assertTrue(ok)
        assertEquals(Color.BLACK, e.sideToMove())
    }
}
