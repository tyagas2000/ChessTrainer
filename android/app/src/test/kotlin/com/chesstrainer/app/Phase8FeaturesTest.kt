package com.chesstrainer.app

import com.chesstrainer.app.analysis.CoachHintGenerator
import com.chesstrainer.app.analysis.StatsCalculator
import com.chesstrainer.app.analysis.VariantState
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.data.user.GameAnalysisSummaryEntity
import com.chesstrainer.app.data.user.PuzzleAttemptEntity
import com.chesstrainer.app.engine.EngineConfig
import com.chesstrainer.app.engine.EngineInfo
import com.chesstrainer.app.engine.EnginePlayStyle
import com.chesstrainer.app.engine.EngineSourceType
import com.chesstrainer.app.engine.SearchMode
import com.chesstrainer.app.engine.UciEngineProcess
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ServerSocket
import java.sql.DriverManager
import kotlin.concurrent.thread

class Phase8FeaturesTest {

    @Test
    fun play_style_and_elo_limit_commands_sent_correctly_over_uci() = runBlocking {
        val server = ServerSocket(0)
        val port = server.localPort
        val received = mutableListOf<String>()

        val serverThread = thread(isDaemon = true) {
            runCatching {
                server.accept().use { sock ->
                    val r = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                    val w = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                    while (true) {
                        val line = r.readLine() ?: break
                        synchronized(received) { received.add(line) }
                        when {
                            line == "uci" -> {
                                w.write("id name tyagas 6.0 Mock\n")
                                w.write("option name UCI_LimitStrength type check default false\n")
                                w.write("option name UCI_Elo type spin default 2000 min 1000 max 3000\n")
                                w.write("option name PlayStyle type combo default Balanced var Balanced var Aggressive var Solid var Tactical\n")
                                w.write("uciok\n")
                                w.flush()
                            }
                            line == "isready" -> {
                                w.write("readyok\n")
                                w.flush()
                            }
                            line.startsWith("go ") -> {
                                w.write("info depth 6 score cp 25 pv e2e4\n")
                                w.write("bestmove e2e4\n")
                                w.flush()
                            }
                            line == "quit" -> break
                        }
                    }
                }
            }
        }

        val info = EngineInfo(
            id = "tyagas_mock",
            displayName = "tyagas 6.0 Mock",
            fileName = "127.0.0.1:$port",
            path = "",
            isInstalled = true,
            description = "PlayStyle UCI test",
            supportsEloLimit = true,
            supportsPlayStyle = true,
            minElo = 1000,
            maxElo = 3000,
            sourceType = EngineSourceType.TCP,
            tcpHost = "127.0.0.1",
            tcpPort = port,
        )
        val proc = UciEngineProcess(info)
        try {
            assertTrue(
                proc.startAndHandshake(
                    EngineConfig(
                        threads = 1,
                        hashMb = 16,
                        limitStrength = true,
                        uciElo = 1500,
                        playStyle = EnginePlayStyle.AGGRESSIVE,
                    )
                )
            )
            // Switch to analysis settings (full strength + Balanced)
            proc.applyConfig(
                EngineConfig(
                    threads = 1,
                    hashMb = 16,
                    limitStrength = false,
                    uciElo = 2000,
                    playStyle = EnginePlayStyle.BALANCED,
                )
            )
            val best = proc.search(ChessBoard.STARTPOS_FEN, emptyList(), SearchMode.Depth(6))
            assertEquals("e2e4", best)

            val snap = synchronized(received) { received.toList() }
            assertTrue("Expected PlayStyle Aggressive: $snap", "setoption name PlayStyle value Aggressive" in snap)
            assertTrue("Expected UCI_Elo 1500: $snap", "setoption name UCI_Elo value 1500" in snap)
            assertTrue("Expected PlayStyle Balanced reset: $snap", "setoption name PlayStyle value Balanced" in snap)
            assertTrue("Expected UCI_LimitStrength false reset: $snap", "setoption name UCI_LimitStrength value false" in snap)
        } finally {
            proc.dispose()
            runCatching { server.close() }
            serverThread.join(1_000)
        }
    }

    @Test
    fun variant_state_pushes_steps_and_truncates_branch_without_mutating_anchor() {
        val baseFen = ChessBoard.STARTPOS_FEN
        val v0 = VariantState.start(anchorHistoryIndex = 0, baseFen = baseFen)
        val e4 = v0.currentBoard().parseUciMove("e2e4")!!
        val v1 = v0.playMove(e4)!!
        assertEquals(listOf("e2e4"), v1.uciMoves)
        assertEquals(listOf("e4"), v1.sanMoves)
        assertEquals(1, v1.cursorIndex)

        val e5 = v1.currentBoard().parseUciMove("e7e5")!!
        val v2 = v1.playMove(e5)!!
        assertEquals(2, v2.cursorIndex)
        assertEquals("e4 e5", v2.lineSummary())

        // Step back and branch with c5 — should truncate e5
        val back = v2.stepBack()
        assertEquals(1, back.cursorIndex)
        assertTrue(back.canStepForward)
        val c5 = back.currentBoard().parseUciMove("c7c5")!!
        val branched = back.playMove(c5)!!
        assertEquals(listOf("e2e4", "c7c5"), branched.uciMoves)
        assertEquals(listOf("e4", "c5"), branched.sanMoves)
        assertEquals(2, branched.cursorIndex)
        // Original v2 remains immutable
        assertEquals(listOf("e2e4", "e7e5"), v2.uciMoves)
        assertEquals(baseFen, v0.baseFen)
    }

    @Test
    fun coach_hint_generator_covers_castle_capture_promotion_mate_and_tactics() {
        // Mate-in-1 (Qxg7#)
        val mateBoard = ChessBoard.fromFen("6k1/5ppp/6Q1/8/8/8/5P1P/6RK w - - 0 1")
        val mateHint = CoachHintGenerator.generate(mateBoard, "g6g7")
        assertNotNull(mateHint)
        assertTrue(mateHint!!.gentleMessage.contains("mat", ignoreCase = true))

        // Castling
        val castleBoard = ChessBoard.fromFen("r3k2r/pppppppp/8/8/8/8/PPPPPPPP/R3K2R w KQkq - 0 1")
        val castleHint = CoachHintGenerator.generate(castleBoard, "e1g1")
        assertNotNull(castleHint)
        assertTrue(castleHint!!.gentleMessage.contains("güvenliğini", ignoreCase = true))

        // Promotion
        val promoBoard = ChessBoard.fromFen("4k3/P7/8/8/8/8/8/4K3 w - - 0 1")
        val promoHint = CoachHintGenerator.generate(promoBoard, "a7a8q")
        assertNotNull(promoHint)
        assertTrue(promoHint!!.gentleMessage.contains("terfi", ignoreCase = true))

        // Knight quiet move
        val knightBoard = ChessBoard.startpos()
        val knightHint = CoachHintGenerator.generate(knightBoard, "g1f3")
        assertNotNull(knightHint)
        assertTrue(knightHint!!.gentleMessage.contains("At", ignoreCase = true))

        // Valuable capture (free queen)
        val capBoard = ChessBoard.fromFen("4k3/8/8/3q4/8/8/3Q4/4K3 w - - 0 1")
        val capHint = CoachHintGenerator.generate(capBoard, "d2d5")
        assertNotNull(capHint)
        assertTrue(capHint!!.gentleMessage.contains("vezire", ignoreCase = true))
    }

    @Test
    fun stats_calculator_computes_weak_themes_and_average_accuracy() {
        val attempts = listOf(
            PuzzleAttemptEntity(puzzleId = "1", puzzleRating = 1200, solved = false, ratingDelta = -12, themes = "fork endgame"),
            PuzzleAttemptEntity(puzzleId = "2", puzzleRating = 1200, solved = false, ratingDelta = -12, themes = "fork"),
            PuzzleAttemptEntity(puzzleId = "3", puzzleRating = 1200, solved = true, ratingDelta = 10, themes = "pin"),
            PuzzleAttemptEntity(puzzleId = "4", puzzleRating = 1200, solved = true, ratingDelta = 10, themes = "endgame"),
            PuzzleAttemptEntity(puzzleId = "5", puzzleRating = 1200, solved = false, ratingDelta = -10, themes = "pin"),
        )
        val weak = StatsCalculator.computeWeakThemes(attempts, topN = 5)
        assertEquals("fork", weak[0].themeKey)
        assertEquals("Çatal", weak[0].turkishLabel)
        assertEquals(0.0, weak[0].successRatePct, 0.01)
        assertEquals(2, weak[0].failed)

        val analyses = listOf(
            GameAnalysisSummaryEntity(
                whiteName = "Oyuncu", blackName = "tyagas", result = "1-0",
                eco = "C60", openingName = "Ruy Lopez",
                whiteAccuracy = 80.0, blackAccuracy = 60.0, userAccuracy = 80.0,
                blunders = 0, mistakes = 1, misses = 0,
            ),
            GameAnalysisSummaryEntity(
                whiteName = "Oyuncu", blackName = "Stockfish", result = "0-1",
                eco = "B20", openingName = "Sicilian",
                whiteAccuracy = 60.0, blackAccuracy = 90.0, userAccuracy = 60.0,
                blunders = 2, mistakes = 1, misses = 1,
            ),
        )
        assertEquals(70.0, StatsCalculator.computeAverageAccuracy(analyses)!!, 0.01)
        assertEquals(null, StatsCalculator.computeAverageAccuracy(emptyList()))
        assertEquals("tyagas", com.chesstrainer.app.engine.EngineRegistry.normalizeEngineId("chessbot"))
        assertEquals("tyagas", com.chesstrainer.app.engine.EngineRegistry.normalizeEngineId(null))
        assertEquals("stockfish", com.chesstrainer.app.engine.EngineRegistry.normalizeEngineId("stockfish"))
    }

    @Test
    fun room_migration_4_5_sql_upgrades_v4_schema_cleanly() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { st ->
                // Simulate v4 schema
                st.execute(
                    """
                    CREATE TABLE `user_profile` (
                        `id` INTEGER PRIMARY KEY NOT NULL,
                        `puzzle_rating` INTEGER NOT NULL,
                        `current_streak` INTEGER NOT NULL,
                        `best_streak` INTEGER NOT NULL,
                        `solved_count` INTEGER NOT NULL,
                        `failed_count` INTEGER NOT NULL,
                        `engine_threads` INTEGER NOT NULL,
                        `engine_hash_mb` INTEGER NOT NULL,
                        `selected_engine_id` TEXT NOT NULL,
                        `auto_add_mistakes` INTEGER NOT NULL,
                        `theme_mode` TEXT NOT NULL,
                        `full_width_board` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                st.execute(
                    """
                    CREATE TABLE `puzzle_attempts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `puzzle_id` TEXT NOT NULL,
                        `puzzle_rating` INTEGER NOT NULL,
                        `solved` INTEGER NOT NULL,
                        `rating_delta` INTEGER NOT NULL,
                        `timestamp_ms` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                // Apply MIGRATION_4_5 statements verbatim
                st.execute("ALTER TABLE `user_profile` ADD COLUMN `board_theme` TEXT NOT NULL DEFAULT 'CHESS_GREEN'")
                st.execute("ALTER TABLE `user_profile` ADD COLUMN `sound_enabled` INTEGER NOT NULL DEFAULT 1")
                st.execute("ALTER TABLE `user_profile` ADD COLUMN `haptics_enabled` INTEGER NOT NULL DEFAULT 1")
                st.execute("ALTER TABLE `user_profile` ADD COLUMN `show_eval_bar_in_play` INTEGER NOT NULL DEFAULT 0")
                st.execute("ALTER TABLE `puzzle_attempts` ADD COLUMN `themes` TEXT NOT NULL DEFAULT ''")
                st.execute(
                    """
                    CREATE TABLE IF NOT EXISTS `game_analyses` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `white_name` TEXT NOT NULL,
                        `black_name` TEXT NOT NULL,
                        `result` TEXT NOT NULL,
                        `eco` TEXT NOT NULL,
                        `opening_name` TEXT NOT NULL,
                        `white_accuracy` REAL NOT NULL,
                        `black_accuracy` REAL NOT NULL,
                        `user_accuracy` REAL NOT NULL,
                        `blunders` INTEGER NOT NULL,
                        `mistakes` INTEGER NOT NULL,
                        `misses` INTEGER NOT NULL,
                        `timestamp_ms` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                val profileCols = mutableSetOf<String>()
                st.executeQuery("PRAGMA table_info(user_profile)").use { rs ->
                    while (rs.next()) profileCols.add(rs.getString("name"))
                }
                assertTrue("board_theme" in profileCols)
                assertTrue("sound_enabled" in profileCols)
                assertTrue("haptics_enabled" in profileCols)
                assertTrue("show_eval_bar_in_play" in profileCols)

                val attemptCols = mutableSetOf<String>()
                st.executeQuery("PRAGMA table_info(puzzle_attempts)").use { rs ->
                    while (rs.next()) attemptCols.add(rs.getString("name"))
                }
                assertTrue("themes" in attemptCols)

                val gaCols = mutableSetOf<String>()
                st.executeQuery("PRAGMA table_info(game_analyses)").use { rs ->
                    while (rs.next()) gaCols.add(rs.getString("name"))
                }
                assertTrue("user_accuracy" in gaCols)
                assertTrue("misses" in gaCols)
            }
        }
    }
}
