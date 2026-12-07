package com.bchess.android.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fuzz/regresión del motor contra chess.js (motor de referencia).
 *
 * Las posiciones de referencia se generan con `tools/fuzz/gen_fuzz_positions.js`
 * y se guardan en `app/src/test/resources/fuzz_positions.json` (FEN + movimientos
 * legales en UCI + FEN resultante de cada jugada + estado de jaque/mate/ahogado).
 *
 * Objetivo: detectar cualquier divergencia en la generación de movimientos
 * legales y en la aplicación de jugadas (capturas que el motor rechaza,
 * movimientos que no deberían existir, en passant, castling, promoción o
 * piezas "clavadas").
 */
class ChessEngineFuzzTest {

    private data class RefCase(
        val fen: String,
        val moves: List<String>,
        val fens: List<String>,
        val inCheck: Boolean,
        val checkmate: Boolean,
        val stalemate: Boolean,
        val tag: String
    )

    private fun loadCases(): List<RefCase> {
        val stream = javaClass.classLoader!!.getResourceAsStream("fuzz_positions.json")
            ?: error("No se encuentra fuzz_positions.json en los recursos de test")
        val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = Json.parseToJsonElement(text).jsonObject
        return root.getValue("cases").jsonArray.map { el ->
            val o = el.jsonObject
            RefCase(
                fen = o.getValue("fen").jsonPrimitive.content,
                moves = o.getValue("moves").jsonArray.map { it.jsonPrimitive.content }.sorted(),
                fens = o.getValue("fens").jsonArray.map { it.jsonPrimitive.content },
                inCheck = o.getValue("inCheck").jsonPrimitive.boolean,
                checkmate = o.getValue("checkmate").jsonPrimitive.boolean,
                stalemate = o.getValue("stalemate").jsonPrimitive.boolean,
                tag = o.getValue("tag").jsonPrimitive.content
            )
        }
    }

    @Test
    fun fuzzPositionsLoad() {
        val cases = loadCases()
        assertTrue("El fichero de referencia debe contener posiciones", cases.size > 100)
    }

    @Test
    fun legalMovesMatchReferenceEngine() {
        val engine = ChessEngine()
        val failures = mutableListOf<String>()
        var checked = 0
        for (c in loadCases()) {
            if (!engine.parseFEN(c.fen)) {
                failures += "FEN no parseable por el motor: ${c.fen} [$c]"
                continue
            }
            val actual = engine.legalMoves().map { it.uci() }.sorted()
            checked++
            if (actual != c.moves) {
                val missing = c.moves.filter { it !in actual }
                val extra = actual.filter { it !in c.moves }
                failures += buildString {
                    append("DIVERGENCIA [").append(c.tag).append("] FEN=").append(c.fen)
                    append("\n  movimientos que el motor NO genera: ").append(missing)
                    append("\n  movimientos que el motor genera de más: ").append(extra)
                }
            }
            val inCheck = engine.isInCheck(engine.sideToMove())
            if (inCheck != c.inCheck) {
                failures += "Jaque discrepante [${c.tag}] FEN=${c.fen} referencia=${c.inCheck} motor=$inCheck"
            }
            val end = engine.detectEnd()
            val mate = end != null && end.reason == GameEndReason.CHECKMATE
            val stale = end != null && end.reason == GameEndReason.STALEMATE
            if (mate != c.checkmate) {
                failures += "Jaque mate discrepante [${c.tag}] FEN=${c.fen} referencia=${c.checkmate} motor=$mate"
            }
            if (stale != c.stalemate) {
                failures += "Ahogado discrepante [${c.tag}] FEN=${c.fen} referencia=${c.stalemate} motor=$stale"
            }
            if (failures.size >= 25) break
        }
        assertTrue(
            "Divergencias del motor contra chess.js ($checked posiciones comprobadas):\n" +
                failures.joinToString("\n"),
            failures.isEmpty()
        )
    }

    /**
     * Verifica que aplicar cada jugada legal produce exactamente el mismo
     * estado que la referencia (tablero, turno, enroque, contadores).
     * Cubre en passant, castling, coronación y capturas: un fallo aquí
     * desincroniza la partida y la deja bloqueada.
     */
    @Test
    fun applyingMovesProducesTheSameStateAsReference() {
        val engine = ChessEngine()
        val failures = mutableListOf<String>()
        var checked = 0
        for (c in loadCases()) {
            if (c.fens.size != c.moves.size) {
                failures += "Referencia inconsistente para ${c.fen}"
                continue
            }
            for (i in c.moves.indices) {
                val uci = c.moves[i]
                if (!engine.parseFEN(c.fen)) {
                    failures += "FEN no parseable: ${c.fen}"
                    break
                }
                val from = Move.algebraicToSquare(uci.substring(0, 2))
                val to = Move.algebraicToSquare(uci.substring(2, 4))
                val promo = when (uci.getOrNull(4)) {
                    'q' -> PieceType.QUEEN
                    'r' -> PieceType.ROOK
                    'b' -> PieceType.BISHOP
                    'n' -> PieceType.KNIGHT
                    else -> null
                }
                val move = engine.legalMoves().firstOrNull {
                    it.from == from && it.to == to && it.promotion == promo
                }
                if (move == null) {
                    failures += "Jugada $uci no encontrada en ${c.fen} [${c.tag}]"
                    continue
                }
                if (!engine.doMove(move)) {
                    failures += "doMove() rechazó $uci en ${c.fen} [${c.tag}]"
                    continue
                }
                checked++
                val actual = engine.toFEN().split(" ")
                val expected = c.fens[i].split(" ")
                val same = actual[0] == expected[0] &&
                    actual[1] == expected[1] &&
                    actual[2] == expected[2] &&
                    actual.getOrNull(4) == expected.getOrNull(4) &&
                    actual.getOrNull(5) == expected.getOrNull(5)
                // El campo en passant puede diferir: chess.js omite la casilla
                // cuando no hay peón que pueda capturar (convención FEN).
                val epActual = actual.getOrNull(3)
                val epExpected = expected.getOrNull(3)
                val epOk = epActual == epExpected || epActual == "-" || epExpected == "-"
                if (!same || !epOk) {
                    failures += "Estado distinto tras $uci en ${c.fen} [${c.tag}]\n" +
                        "  esperado=${c.fens[i]}\n  motor   =${engine.toFEN()}"
                }
                if (failures.size >= 25) break
            }
            if (failures.size >= 25) break
        }
        assertTrue(
            "Estados distintos a la referencia ($checked jugadas comprobadas):\n" +
                failures.joinToString("\n"),
            failures.isEmpty()
        )
    }

    /**
     * Regresión del síntoma reportado por el usuario: con un caballo dando jaque,
     * la torre (león) que puede capturarlo debe estar entre los movimientos
     * legales. Si el motor la rechaza, la partida se queda bloqueada.
     */
    @Test
    fun rookCanCaptureTheKnightThatGivesCheck() {
        data class Case(val fen: String, val uci: String, val allowed: Boolean)

        val cases = listOf(
            // Torre negra d8, rey negro f6 en jaque por el caballo blanco d5.
            Case("3r4/8/5k2/3N4/8/8/8/4K3 b - - 0 1", "d8d5", allowed = true),
            // Camino bloqueado por un peón negro en d6: la captura NO existe.
            Case("3r4/8/3p1k2/3N4/8/8/8/4K3 b - - 0 1", "d8d5", allowed = false),
            // Caballo blanco b3 da jaque al rey negro d4; torre negra b1 captura.
            Case("8/8/8/8/3k4/1N6/7K/1r6 b - - 0 1", "b1b3", allowed = true),
            // Caballo blanco d3 da jaque al rey negro f4; torre negra d1 captura.
            Case("8/8/8/8/5k2/3N4/8/3r3K b - - 0 1", "d1d3", allowed = true),
            // Caballo blanco d5 da jaque al rey negro f6; torre negra d1 captura.
            Case("8/8/5k2/3N4/8/8/8/3r3K b - - 0 1", "d1d5", allowed = true)
        )
        for (c in cases) {
            val engine = ChessEngine()
            assertTrue("FEN inválido: ${c.fen}", engine.parseFEN(c.fen))
            assertTrue("El rey debe estar en jaque en ${c.fen}", engine.isInCheck(engine.sideToMove()))
            val moves = engine.legalMoves().map { it.uci() }
            assertEquals(
                "Legalidad de ${c.uci} incorrecta en ${c.fen} (movimientos: $moves)",
                c.allowed,
                c.uci in moves
            )
            if (!c.allowed) continue
            val move = engine.findMove(
                Move.algebraicToSquare(c.uci.substring(0, 2))!!,
                Move.algebraicToSquare(c.uci.substring(2, 4))!!
            )
            assertNotNull("No se encuentra la jugada ${c.uci}", move)
            engine.doMove(move!!)
            assertFalse(
                "Tras ${c.uci} el rey no debe seguir en jaque (FEN ${c.fen})",
                engine.isInCheck(engine.sideToMove())
            )
        }
    }
}
