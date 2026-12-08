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
 *  - un premove que captura al atacante NO se ejecutaba estando en jaque
 *    (se descartaba toda la cola y la pieza parecía "bloqueada"),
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
    fun `premove que no resuelve el jaque invalida toda la cola`() {
        val e = engineInCheck()
        // El negro está en jaque por el alfil de f7. h7-h5 no resuelve el jaque.
        val queue = listOf(sq("h7") to sq("h5"))
        val out = PremoveExecutor.execute(e, queue, Color.BLACK)
        assertTrue("Un premove ilegal invalida la cola: $out", out is PremoveExecutor.Outcome.Invalid)
        // La posición no cambia (no se aplicó ninguna jugada).
        assertEquals(Color.BLACK, e.sideToMove())
    }

    @Test
    fun `premove que captura al atacante se ejecuta aun estando en jaque`() {
        val e = engineInCheck()
        // El negro está en jaque por el alfil de f7: capturarlo con el rey es legal.
        val queue = listOf(sq("e8") to sq("f7"))
        val out = PremoveExecutor.execute(e, queue, Color.BLACK)
        assertTrue("Capturar al atacante es una respuesta legal al jaque: $out", out is PremoveExecutor.Outcome.Executed)
        // El alfil ha sido capturado: ahora es turno del blanco.
        assertEquals(Color.WHITE, e.sideToMove())
        assertEquals(Color.BLACK, e.pieceAt(sq("f7"))?.color)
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
