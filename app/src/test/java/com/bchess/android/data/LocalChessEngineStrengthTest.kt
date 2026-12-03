package com.bchess.android.data

import com.bchess.android.core.ChessEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Niveles del motor local (LocalChessEngine).
 *
 * Sustituye al antiguo StockfishEngineManagerTest: esa clase se eliminó en el
 * commit 70050d6 cuando Stockfish nativo se sustituyó por el motor integrado,
 * y el test quedó huérfano (no llegaba a compilarse en CI porque solo se
 * ejecuta assembleRelease).
 */
class LocalChessEngineStrengthTest {

    @Test
    fun `depth grows with strength and clamps out of range percents`() {
        val engine = LocalChessEngine()
        assertEquals(1, engine.depthFor(0))
        assertEquals(6, engine.depthFor(100))
        // Fuera de rango se comporta como los extremos (mismo criterio que
        // bestMove, que hace coerceIn(0, 100) antes de consultar la curva).
        assertEquals(engine.depthFor(0), engine.depthFor(-1))
        assertEquals(engine.depthFor(100), engine.depthFor(101))
        // La profundidad nunca baja al subir de nivel.
        var previous = -1
        for (percent in 0..100) {
            val depth = engine.depthFor(percent)
            assertTrue("depth must not decrease at $percent%", depth >= previous)
            previous = depth
        }
    }

    @Test
    fun `bestMove accepts out of range strength and returns a legal move`() = runBlocking {
        val engine = LocalChessEngine()
        val legal = ChessEngine().legalMoves().map { it.uci() }.toSet()
        assertTrue(legal.isNotEmpty())
        // -1 y 101 se recortan a 0 y 100 dentro de bestMove.
        for (strength in listOf(-1, 0, 101)) {
            val move = engine.bestMove(emptyList(), strength)
            assertTrue("strength=$strength returned illegal move $move", move in legal)
        }
    }
}
