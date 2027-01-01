package com.chesstrainer.app

import com.chesstrainer.app.chess.BoardEditorState
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.EditorTool
import com.chesstrainer.app.chess.EditorValidationError
import com.chesstrainer.app.chess.PgnErrorCode
import com.chesstrainer.app.chess.PgnImportResult
import com.chesstrainer.app.chess.PgnImporter
import com.chesstrainer.app.chess.Piece
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.chess.PieceType
import com.chesstrainer.app.chess.Squares
import com.chesstrainer.app.engine.EngineConfig
import com.chesstrainer.app.engine.EngineInfo
import com.chesstrainer.app.engine.EngineMatchSession
import com.chesstrainer.app.engine.EnginePlayStyle
import com.chesstrainer.app.engine.EngineSideConfig
import com.chesstrainer.app.engine.SearchMode
import com.chesstrainer.app.engine.UciEngineProcess
import com.chesstrainer.app.engine.UciTransport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class Phase10V120FeaturesTest {

    // --- 1. PgnImporter tests ---

    @Test
    fun pgnImporterHandlesCommentsNestedVariationsNagsAndHeaders() {
        val raw = """
            [Event "Club Championship"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]
            [ECO "C20"]
            [Opening "King's Pawn Game"]

            ; Leading line comment
            1. e4! {Best opening (in my view) according to theory} $1 e5?
            (1... c5 2. Nf3 (2. Nc3 Nc6) 2... d6)
            2. Qh5!? Nc6 3. Bc4 Nf6?? 4. Qxf7# 1-0
        """.trimIndent()

        val result = PgnImporter.importPgn(raw)
        assertTrue("Expected success, got $result", result is PgnImportResult.Success)
        val game = (result as PgnImportResult.Success).game

        assertEquals("Club Championship", game.event)
        assertEquals("Alice", game.white)
        assertEquals("Bob", game.black)
        assertEquals("1-0", game.result)
        assertEquals("C20", game.eco)
        assertEquals("King's Pawn Game", game.openingName)
        assertEquals(listOf("e2e4", "e7e5", "d1h5", "b8c6", "f1c4", "g8f6", "h5f7"), game.uciMoves)
        assertEquals("Qxf7#", game.sanMoves.last())

        val entity = game.toSavedGameEntity()
        assertEquals("Alice", entity.whiteName)
        assertEquals("Bob", entity.blackName)
        assertEquals("1-0", entity.result)
        assertTrue(entity.pgn.contains("""[Event "Club Championship"]"""))
    }

    @Test
    fun pgnImporterSupportsCustomFenAndStopsAtSecondGame() {
        val customFen = "4k3/8/8/8/8/8/4P3/4K3 w - - 0 1"
        val raw = """
            [Event "Endgame Study"]
            [SetUp "1"]
            [FEN "$customFen"]
            [White "Study"]
            [Black "Opponent"]
            [Result "*"]

            1. e4 {Central push} Ke7 2. Ke2 *

            [Event "Second Game"]
            [White "X"]
            [Black "Y"]
            1. d4 d5 *
        """.trimIndent()

        val result = PgnImporter.importPgn(raw)
        assertTrue(result is PgnImportResult.Success)
        val game = (result as PgnImportResult.Success).game
        assertEquals(customFen, game.initialFen)
        assertEquals(listOf("e2e4", "e8e7", "e1e2"), game.uciMoves)
        assertEquals("Study", game.white)
    }

    @Test
    fun pgnImporterReportsClearErrorsOnInvalidInputs() {
        val emptyRes = PgnImporter.importPgn("   \n  ")
        assertTrue(emptyRes is PgnImportResult.Failure && emptyRes.code == PgnErrorCode.EMPTY)

        val noMovesRes = PgnImporter.importPgn(
            """
            [Event "Empty"]
            [Result "*"]
            *
            """.trimIndent()
        )
        assertTrue(noMovesRes is PgnImportResult.Failure && noMovesRes.code == PgnErrorCode.NO_MOVES)

        val badFenRes = PgnImporter.importPgn(
            """
            [FEN "not-a-fen"]
            1. e4 e5
            """.trimIndent()
        )
        assertTrue(badFenRes is PgnImportResult.Failure && badFenRes.code == PgnErrorCode.INVALID_FEN)

        val illegalMoveRes = PgnImporter.importPgn("""1. e4 e5 2. Qh5 Qh4 3. Qxe5+ Kd8 4. Bg8""")
        assertTrue(
            illegalMoveRes is PgnImportResult.Failure &&
                illegalMoveRes.code == PgnErrorCode.INVALID_MOVE &&
                illegalMoveRes.detail == "Bg8"
        )
    }

    // --- 2. BoardEditorState tests ---

    @Test
    fun boardEditorStartposAndRoundTripFen() {
        val start = BoardEditorState.startpos()
        assertTrue(start.isValid)
        assertEquals(ChessBoard.STARTPOS_FEN, start.toFen())

        val fen = "r3k2r/8/8/8/8/8/8/R3K2R b Kq - 0 1"
        val parsed = BoardEditorState.fromFen(fen).getOrThrow()
        assertTrue(parsed.isValid)
        assertEquals(PieceColor.BLACK, parsed.sideToMove)
        assertEquals(fen, parsed.toFen())
    }

    @Test
    fun boardEditorTapPlaceToggleEraseAndCastlingSanitization() {
        var ed = BoardEditorState.empty()
        val wKing = Piece(PieceColor.WHITE, PieceType.KING)
        val bKing = Piece(PieceColor.BLACK, PieceType.KING)

        ed = ed.copy(selectedTool = EditorTool.PlacePiece(wKing)).tapSquare(Squares.E1)
        assertEquals(wKing, ed.pieceAt(Squares.E1))
        // Tapping same square with same piece toggles it off
        ed = ed.tapSquare(Squares.E1)
        assertEquals(null, ed.pieceAt(Squares.E1))

        ed = ed.tapSquare(Squares.E1)
            .copy(selectedTool = EditorTool.PlacePiece(bKing)).tapSquare(Squares.E8)
            .copy(castleWK = true, castleWQ = true, castleBK = true, castleBQ = true)
        // Without rooks on home squares, castling rights sanitize to "-"
        assertEquals("-", ed.castlingString())

        // Eraser removes piece cleanly
        ed = ed.copy(selectedTool = EditorTool.Eraser).tapSquare(Squares.E8)
        assertEquals(null, ed.pieceAt(Squares.E8))
    }

    @Test
    fun boardEditorValidationCatchesAllInvalidCases() {
        val emptyErrors = BoardEditorState.empty().validate()
        assertTrue(EditorValidationError.WHITE_KING_COUNT in emptyErrors)
        assertTrue(EditorValidationError.BLACK_KING_COUNT in emptyErrors)

        val pawnBackRank = BoardEditorState.fromFen("4k3/8/8/8/8/8/8/P3K3 w - - 0 1").getOrThrow()
        assertTrue(EditorValidationError.PAWN_ON_BACK_RANK in pawnBackRank.validate())
        assertFalse(pawnBackRank.isValid)

        // Black king is attacked by White rook while it is White's turn -> illegal!
        val oppInCheck = BoardEditorState.fromFen("4k3/4R3/8/8/8/8/8/4K3 w - - 0 1").getOrThrow()
        assertTrue(EditorValidationError.OPPONENT_IN_CHECK in oppInCheck.validate())
        assertFalse(oppInCheck.isValid)

        // Flipping side to move to Black makes the check legal
        val legalCheck = oppInCheck.copy(sideToMove = PieceColor.BLACK)
        assertTrue(legalCheck.isValid)
    }

    // --- 3. EngineMatchSession tests (same engine ID, two independent transports) ---

    private class FakeUciTransport(
        private val scriptedMoves: ArrayDeque<String>,
        private val idName: String,
    ) : UciTransport {
        private val connected = AtomicBoolean(false)
        private val queue = LinkedBlockingQueue<String>()
        val commands = mutableListOf<String>()
        var closeCalls = 0
            private set

        override val isConnected: Boolean get() = connected.get()

        override fun connect(): Boolean {
            connected.set(true)
            return true
        }

        override fun readLine(): String? {
            if (!connected.get() && queue.isEmpty()) return null
            return queue.poll(500, TimeUnit.MILLISECONDS)
        }

        override fun writeLine(line: String) {
            synchronized(commands) { commands.add(line) }
            when {
                line == "uci" -> {
                    queue.put("id name $idName")
                    queue.put("option name Threads type spin default 1 min 1 max 64")
                    queue.put("option name Hash type spin default 64 min 1 max 4096")
                    queue.put("option name MultiPV type spin default 1 min 1 max 10")
                    queue.put("option name UCI_LimitStrength type check default false")
                    queue.put("option name UCI_Elo type spin default 2000 min 1000 max 3000")
                    queue.put("option name PlayStyle type combo default Balanced var Balanced var Aggressive var Solid var Tactical")
                    queue.put("uciok")
                }
                line == "isready" -> queue.put("readyok")
                line.startsWith("go ") -> {
                    val mv = scriptedMoves.removeFirstOrNull() ?: "0000"
                    queue.put("info depth 6 score cp 25 nps 100000 pv $mv")
                    queue.put("bestmove $mv")
                }
                line == "stop" -> queue.put("bestmove 0000")
                line == "quit" -> connected.set(false)
            }
        }

        override fun close() {
            closeCalls++
            connected.set(false)
        }
    }

    @Test
    fun engineMatchSessionSpawnsTwoIndependentProcessesAndCleansUpBoth() = runBlocking {
        val spawned = mutableListOf<FakeUciTransport>()
        val spawnCounter = AtomicInteger(0)

        val sharedInfo = EngineInfo(
            id = "tyagas",
            displayName = "tyagas 8.0",
            fileName = "libtyagas.so",
            path = "/mock/libtyagas.so",
            isInstalled = true,
            supportsEloLimit = true,
            supportsPlayStyle = true,
            minElo = 1000,
            maxElo = 3000,
        )

        val session = EngineMatchSession(
            whiteSide = EngineSideConfig(
                info = sharedInfo,
                limitStrength = true,
                uciElo = 1500,
                playStyle = EnginePlayStyle.AGGRESSIVE,
            ),
            blackSide = EngineSideConfig(
                info = sharedInfo,
                limitStrength = false,
                uciElo = 2400,
                playStyle = EnginePlayStyle.SOLID,
            ),
            baseConfig = EngineConfig(threads = 2, hashMb = 32),
            processFactory = { info ->
                val idx = spawnCounter.incrementAndGet()
                val moves = if (idx == 1) ArrayDeque(listOf("e2e4", "g1f3")) else ArrayDeque(listOf("e7e5"))
                val fake = FakeUciTransport(moves, "tyagas 8.0 Mock #$idx")
                spawned.add(fake)
                UciEngineProcess(info, transportFactory = { fake })
            },
        )

        assertTrue(session.start())
        assertEquals(2, spawned.size)

        val whiteCmds = spawned[0].commands
        val blackCmds = spawned[1].commands
        assertTrue(whiteCmds.any { it == "setoption name UCI_LimitStrength value true" })
        assertTrue(whiteCmds.any { it == "setoption name UCI_Elo value 1500" })
        assertTrue(whiteCmds.any { it == "setoption name PlayStyle value Aggressive" })
        assertTrue(blackCmds.any { it == "setoption name UCI_LimitStrength value false" })
        assertTrue(blackCmds.any { it == "setoption name PlayStyle value Solid" })

        val r1 = session.searchMove(PieceColor.WHITE, ChessBoard.STARTPOS_FEN, emptyList(), SearchMode.MoveTime(100))
        assertEquals("e2e4", r1.bestMove)

        val r2 = session.searchMove(PieceColor.BLACK, ChessBoard.STARTPOS_FEN, listOf("e2e4"), SearchMode.MoveTime(100))
        assertEquals("e7e5", r2.bestMove)

        session.stopCurrent()
        session.dispose()
        // Calling dispose twice is safe/idempotent
        session.dispose()

        assertTrue("White transport must be closed", spawned[0].closeCalls >= 1)
        assertTrue("Black transport must be closed", spawned[1].closeCalls >= 1)
        assertFalse(spawned[0].isConnected)
        assertFalse(spawned[1].isConnected)
    }
}
