package com.bchess.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Interprete de jugadas en SAN.
 *
 * Es lo que permite ver en modo espectador las partidas que solo envian las
 * jugadas en notacion algebraica (por ejemplo ScreenCutRelay, que reconoce el
 * PGN por OCR y no calcula el FEN).
 */
class ChessSanTest {

    @Test
    fun `aplica la apertura e4 e5`() {
        val engine = ChessEngine()
        assertTrue(engine.applySan("e4"))
        assertTrue(engine.applySan("e5"))
        assertTrue(
            "FEN no coincide tras e4 e5: " + engine.toFEN(),
            engine.toFEN().startsWith("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq")
        )
    }

    @Test
    fun `reproduce el mate del pasillo`() {
        val engine = ChessEngine()
        val moves = listOf("f3", "e5", "g4", "Qh4#")
        for (san in moves) {
            assertTrue("No se pudo aplicar $san", engine.applySan(san))
        }
        assertTrue(engine.detectEnd() != null)
    }

    @Test
    fun `interpreta el enroque corto y largo`() {
        val corto = ChessEngine()
        corto.parseFEN("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        assertTrue(corto.applySan("O-O"))
        assertEquals(
            "r3k2r/8/8/8/8/8/8/R4RK1 b kq - 1 1",
            corto.toFEN()
        )

        val largo = ChessEngine()
        largo.parseFEN("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        assertTrue(largo.applySan("O-O-O"))
        assertEquals(
            "r3k2r/8/8/8/8/8/8/2KR3R b kq - 1 1",
            largo.toFEN()
        )
    }
    @Test
    fun `interpreta la promocion`() {
        val engine = ChessEngine()
        engine.parseFEN("8/P6k/8/8/8/8/8/7K w - - 0 1")
        assertTrue(engine.applySan("a8=Q"))
        assertNotNull(engine.pieceAt(Move.algebraicToSquare("a8")!!))
        assertEquals(PieceType.QUEEN, engine.pieceAt(Move.algebraicToSquare("a8")!!)!!.type)
    }

    @Test
    fun `interpreta la captura al paso`() {
        val engine = ChessEngine()
        // Tras e4, e6, e5 y d5, las blancas capturan al paso en d6.
        for (san in listOf("e4", "e6", "e5", "d5", "exd6")) {
            assertTrue("No se pudo aplicar $san", engine.applySan(san))
        }
        assertNotNull(engine.pieceAt(Move.algebraicToSquare("d6")!!))
        assertEquals(null, engine.pieceAt(Move.algebraicToSquare("d5")!!))
    }

    @Test
    fun `interpreta la desambiguacion de piezas`() {
        // Caballos en b1 y f3: ambos alcanzan d2, asi que hace falta la columna.
        val engine = ChessEngine()
        engine.parseFEN("8/8/8/8/8/5N2/8/1N4K1 w - - 0 1")
        val jugada = engine.parseSan("Nbd2")
        assertNotNull(jugada)
        assertEquals(Move.algebraicToSquare("d2"), jugada!!.to)
        assertEquals(Move.algebraicToSquare("b1"), jugada!!.from)

        // Caballos en c6 y e6: ambos alcanzan d4, asi que hace falta la fila.
        val filas = ChessEngine()
        filas.parseFEN("8/8/2N1N3/8/8/8/8/7K w - - 0 1")
        val jugadaFila = filas.parseSan("N6d4")
        assertNotNull(jugadaFila)
        assertEquals(Move.algebraicToSquare("d4"), jugadaFila!!.to)
        assertEquals(Move.algebraicToSquare("c6"), jugadaFila!!.from)
    }

    @Test
    fun `ignora los marcadores de jaque y mate`() {
        val engine = ChessEngine()
        for (san in listOf("f3+", "e5", "g4", "Qh4#")) {
            assertTrue("No se pudo aplicar $san", engine.applySan(san))
        }
    }

    @Test
    fun `rechaza una jugada ilegal`() {
        val engine = ChessEngine()
        assertFalse(engine.applySan("e5"))
        assertFalse(engine.applySan("xyz"))
        assertFalse(engine.applySan(""))
    }
}
