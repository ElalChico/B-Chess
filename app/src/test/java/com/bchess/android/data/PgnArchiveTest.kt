package com.bchess.android.data

import com.bchess.android.core.ChessEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PgnArchiveTest {
    @Test
    fun parsesStandardSanAndBuildsReplayableMoves() {
        val record = PgnArchive.parse(
            """
            [Event "Casual"]
            [Date "2025.02.03"]
            [White "Ana"]
            [Black "Luis"]
            [Result "1-0"]
            [TimeControl "300+5"]

            1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 1-0
            """.trimIndent()
        ).single()

        assertEquals("Ana", record.playerName)
        assertEquals("Luis", record.opponent)
        assertEquals("5 + 5", record.timeLabel)
        assertEquals(listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1b5", "a7a6", "b5a4", "g8f6", "e1g1", "f8e7"), record.uciMoves)
        assertEquals(10, record.movesSan.size)
        val replay = ChessEngine()
        record.uciMoves.forEach { uci ->
            val from = com.bchess.android.core.Move.algebraicToSquare(uci.substring(0, 2))!!
            val to = com.bchess.android.core.Move.algebraicToSquare(uci.substring(2, 4))!!
            val promotion = when (uci.lastOrNull()) {
                'q' -> com.bchess.android.core.PieceType.QUEEN
                'r' -> com.bchess.android.core.PieceType.ROOK
                'b' -> com.bchess.android.core.PieceType.BISHOP
                'n' -> com.bchess.android.core.PieceType.KNIGHT
                else -> null
            }
            assertTrue(replay.doMove(replay.findMove(from, to, promotion)!!))
        }
        assertEquals(record.finalFen, replay.toFEN())
    }

    @Test
    fun ignoresCommentsVariationsAndMoveAnnotations() {
        val record = PgnArchive.parse(
            """
            [Event "Casual"]
            [White "Ana"]
            [Black "Luis"]
            [Result "1/2-1/2"]

            1. e4 {opening} e5 (1... c5 2. Nf3) 2. Nf3 $1 Nc6 1/2-1/2
            """.trimIndent()
        ).single()

        assertEquals(listOf("e2e4", "e7e5", "g1f3", "b8c6"), record.uciMoves)
        assertEquals("1/2-1/2", record.result)
    }

    @Test
    fun parsesStandardSanDisambiguation() {
        val record = PgnArchive.parse(
            """
            [Event "Disambiguation"]
            [White "Ana"]
            [Black "Luis"]
            [Result "1-0"]

            1. d4 d5 2. Nf3 Nf6 3. Nbd2 e6 1-0
            """.trimIndent()
        ).single()

        assertEquals("b1d2", record.uciMoves[4])
    }

    @Test
    fun importsMultipleGamesAndRoundTripsChessXUci() {
        val firstGame = """
            [Event "One"]
            [White "Ana"]
            [Black "Luis"]
            [Result "1-0"]

            1. e4 e5 1-0
        """.trimIndent()
        val secondGame = """
            [Event "Two"]
            [White "Eva"]
            [Black "Noe"]
            [Result "0-1"]

            1. d4 d5 0-1
        """.trimIndent()

        val records = PgnArchive.parse("$firstGame\n\n$secondGame")
        val exported = records.joinToString("\n\n") { record ->
            buildPgn(record, record.playerName, record.opponent)
        }
        val reimported = PgnArchive.parse(exported)

        assertEquals(2, reimported.size)
        assertEquals(records.map { it.uciMoves }, reimported.map { it.uciMoves })
        assertTrue(reimported.all { it.pgn.contains("[CHESSXUCI ") })
    }

    @Test
    fun rejectsIllegalMovesAndUnfinishedGames() {
        val illegal = """
            [Event "Invalid"]
            [Result "1-0"]

            1. e5 1-0
        """.trimIndent()
        val unfinished = """
            [Event "Unfinished"]
            [Result "*"]

            1. e4 *
        """.trimIndent()

        assertTrue(runCatching { PgnArchive.parse(illegal) }.isFailure)
        assertTrue(runCatching { PgnArchive.parse(unfinished) }.isFailure)
    }

    @Test
    fun importsBlackPerspectiveFromProfileName() {
        val record = PgnArchive.parse(
            """
            [Event "CHESS-X"]
            [White "Stockfish"]
            [Black "Rolando"]
            [Result "0-1"]

            1. e4 e5 0-1
            """.trimIndent(),
            localName = "Rolando"
        ).single()

        assertEquals("Rolando", record.playerName)
        assertEquals("Stockfish", record.opponent)
        assertEquals(false, record.localColorWhite)
        assertEquals(true, record.localWon)
    }

    @Test
    fun infersBlackPerspectiveAgainstStockfishWithoutProfileMatch() {
        val record = PgnArchive.parse(
            """
            [Event "CHESS-X"]
            [White "Stockfish"]
            [Black "Jugador"]
            [Result "0-1"]

            1. e4 e5 0-1
            """.trimIndent()
        ).single()

        assertEquals("Jugador", record.playerName)
        assertEquals(false, record.localColorWhite)
        assertEquals(true, record.localWon)
    }

    @Test
    fun writesAndHonoursLocalColorTag() {
        val record = PgnArchive.parse(
            """
            [Event "CHESS-X"]
            [White "Jugador"]
            [Black "Stockfish"]
            [Result "1-0"]

            1. e4 e5 1-0
            """.trimIndent()
        ).single()
        val exported = buildPgn(record, record.playerName, record.opponent)
        assertTrue(exported.contains("[BChessColor \"white\"]"))

        // Aunque el perfil se llame distinto, la etiqueta manda.
        val reimported = PgnArchive.parse(exported, localName = "Otro").single()
        assertEquals(true, reimported.localColorWhite)
        assertEquals(true, reimported.localWon)
    }

    @Test
    fun importsRealBlackWinAgainstStockfish() {
        val pgn = """
            [Event "CHESS-X"]
            [Date "2026.12.02"]
            [White "Stockfish"]
            [Black "Rolando"]
            [Result "0-1"]
            [TimeControl "5 + 10"]
            [CHESSXUCI "c2c4 d7d6 d2d4 g8f6 g1f3 e7e5 d4e5 d6e5 f3e5 d8d1 e1d1 c8e6 f2f4 b8d7 b1c3 d7c5 f4f5 e6f5 d1d2 f5e6 d2e3 f6g4 e5g4 e6g4 e3f4 h7h5 b2b3 c5e6 f4g3 f8d6 g3h4 f7f6 c3b5 g7g5 c1g5 f6g5"]

            1. c4 d6 2. d4 Nf6 3. Nf3 e5 4. dxe5 dxe5 5. Nxe5 Qxd1 6. Kxd1 Be6 7. f4 Nd7 8. Nc3 Nc5 9. f5 Bxf5 10. Kd2 Be6 11. Ke3 Ng4 12. Nxg4 Bxg4 13. Kf4 h5 14. b3 Ne6 15. Kg3 Bd6 16. Kh4 f6 17. Nb5 g5 18. Bxg5 fxg5 0-1
        """.trimIndent()

        val record = PgnArchive.parse(pgn, localName = "Rolando").single()

        assertEquals("0-1", record.result)
        assertEquals("Rolando", record.playerName)
        assertEquals("Stockfish", record.opponent)
        assertEquals(false, record.localColorWhite)
        assertEquals(true, record.localWon)
        assertEquals(36, record.uciMoves.size)
    }

    @Test
    fun historyKeepsOnlyTheFiftyNewestGames() {
        val games = (0L until 60L).map { date ->
            GameRecord(
                dateMs = date,
                opponent = "Rival $date",
                result = "1-0",
                localWon = true,
                localColorWhite = true,
                timeLabel = "5 + 0",
                movesSan = emptyList(),
                pgn = "",
                finalFen = ""
            )
        }

        val retained = GameHistoryStore.keepLatestRecords(games)

        assertEquals(50, retained.size)
        assertEquals(59L, retained.first().dateMs)
        assertEquals(10L, retained.last().dateMs)
    }
}
