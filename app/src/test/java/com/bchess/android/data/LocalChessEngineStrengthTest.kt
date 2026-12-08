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
        assertEquals(8, engine.depthFor(100))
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

    @Test
    fun `time budget scales with the chosen speed`() {
        val engine = LocalChessEngine()
        // Instantáneo: casi nulo, igual en todos los niveles.
        assertEquals(150L, engine.timeBudgetMs(0, AiSpeed.INSTANT))
        assertEquals(150L, engine.timeBudgetMs(50, AiSpeed.INSTANT))
        assertEquals(150L, engine.timeBudgetMs(100, AiSpeed.INSTANT))

        // Normal = presupuesto base (sin escalar).
        for (p in listOf(0, 10, 25, 50, 75, 90, 100)) {
            assertTrue(engine.timeBudgetMs(p, AiSpeed.NORMAL) > 0)
        }
        // Rápido = la mitad del presupuesto base; lento = el doble.
        val baseMid = engine.timeBudgetMs(60, AiSpeed.NORMAL)
        assertTrue(engine.timeBudgetMs(60, AiSpeed.FAST) < baseMid)
        assertTrue(engine.timeBudgetMs(60, AiSpeed.SLOW) > baseMid)

        // El presupuesto crece con el nivel dentro de cada velocidad.
        var previous = -1L
        for (p in listOf(0, 25, 50, 75, 100)) {
            val budget = engine.timeBudgetMs(p, AiSpeed.NORMAL)
            assertTrue("budget must not decrease at $p%", budget >= previous)
            previous = budget
        }
    }

    @Test
    fun `instant is faster than fast which is faster than normal and slow is slower`() {
        val engine = LocalChessEngine()
        for (p in listOf(0, 20, 50, 100)) {
            val instant = engine.timeBudgetMs(p, AiSpeed.INSTANT)
            val fast = engine.timeBudgetMs(p, AiSpeed.FAST)
            val normal = engine.timeBudgetMs(p, AiSpeed.NORMAL)
            val slow = engine.timeBudgetMs(p, AiSpeed.SLOW)
            assertTrue("instant <= fast at $p%", instant <= fast)
            assertTrue("fast < normal at $p%", fast < normal)
            assertTrue("normal < slow at $p%", normal < slow)
            assertTrue("slow capped at 45s at $p%", slow <= 45_000L)
        }
    }

    @Test
    fun `unknown speed falls back to normal budget`() {
        val engine = LocalChessEngine()
        assertEquals(
            engine.timeBudgetMs(70, AiSpeed.NORMAL),
            engine.timeBudgetMs(70, "turbo")
        )
    }

    @Test
    fun `AiSpeed validation accepts only known ids`() {
        assertTrue(AiSpeed.isValid(AiSpeed.INSTANT))
        assertTrue(AiSpeed.isValid(AiSpeed.FAST))
        assertTrue(AiSpeed.isValid(AiSpeed.NORMAL))
        assertTrue(AiSpeed.isValid(AiSpeed.SLOW))
        org.junit.Assert.assertFalse(AiSpeed.isValid("instantáneo"))
        org.junit.Assert.assertFalse(AiSpeed.isValid(""))
        org.junit.Assert.assertFalse(AiSpeed.isValid(null))
    }
}
