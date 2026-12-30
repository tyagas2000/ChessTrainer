package com.chesstrainer.app

import com.chesstrainer.app.analysis.GameReviewMath
import com.chesstrainer.app.analysis.MoveClassification
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.ClockFormatter
import com.chesstrainer.app.chess.GameStatus
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.engine.EngineConfig
import com.chesstrainer.app.engine.EngineInfo
import com.chesstrainer.app.engine.EngineSourceType
import com.chesstrainer.app.engine.SearchMode
import com.chesstrainer.app.engine.UciEngineProcess
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ServerSocket
import java.util.Locale
import kotlin.concurrent.thread

class Phase6FeaturesTest {

    @Test
    fun miss_classification_detects_missed_tactical_chance_after_opponent_error() {
        // Opponent blundered leaving mover +350 cp (~78% win). Mover plays a passive move dropping to 0 cp (50% win).
        val winBefore = GameReviewMath.winPercent(350)
        val winAfter = GameReviewMath.winPercent(0)
        val loss = winBefore - winAfter
        val cls = GameReviewMath.classifyMove(
            winLoss = loss,
            isBook = false,
            isEngineBest = false,
            secondBestGapWinPct = null,
            isSacrifice = false,
            winPercentAfterMover = winAfter,
            isForced = false,
            opponentBlunderedPreviously = true,
            moverCpBefore = 350,
            moverCpAfter = 0,
            winBeforeMover = winBefore,
        )
        assertEquals(MoveClassification.MISS, cls)

        // If mover hung into a clearly losing position (-500 cp), it is still BLUNDER (not MISS).
        val hungCls = GameReviewMath.classifyMove(
            winLoss = 55.0,
            isBook = false,
            isEngineBest = false,
            secondBestGapWinPct = null,
            isSacrifice = false,
            winPercentAfterMover = GameReviewMath.winPercent(-500),
            isForced = false,
            opponentBlunderedPreviously = true,
            moverCpBefore = 350,
            moverCpAfter = -500,
            winBeforeMover = winBefore,
        )
        assertEquals(MoveClassification.BLUNDER, hungCls)

        // Without a prior opponent error, dropping +350 -> 0 is BLUNDER, not MISS.
        val noPriorErrorCls = GameReviewMath.classifyMove(
            winLoss = loss,
            isBook = false,
            isEngineBest = false,
            secondBestGapWinPct = null,
            isSacrifice = false,
            winPercentAfterMover = winAfter,
            isForced = false,
            opponentBlunderedPreviously = false,
            moverCpBefore = 350,
            moverCpAfter = 0,
            winBeforeMover = winBefore,
        )
        assertEquals(MoveClassification.BLUNDER, noPriorErrorCls)
    }

    @Test
    fun forced_classification_takes_precedence_over_loss_thresholds() {
        val cls = GameReviewMath.classifyMove(
            winLoss = 40.0,
            isBook = false,
            isEngineBest = false,
            secondBestGapWinPct = null,
            isSacrifice = false,
            winPercentAfterMover = 5.0,
            isForced = true,
        )
        assertEquals(MoveClassification.FORCED, cls)
    }

    @Test
    fun clock_formatter_and_low_time_threshold_use_locale_us() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("3:00", ClockFormatter.formatClock(180_000L))
            assertEquals("0:20", ClockFormatter.formatClock(20_000L))
            assertEquals("0:19.9", ClockFormatter.formatClock(19_950L))
            assertEquals("0:14.3", ClockFormatter.formatClock(14_340L))
            assertEquals("0:00.0", ClockFormatter.formatClock(0L))
            assertEquals("1:05:09", ClockFormatter.formatClock(3_909_000L))
            assertFalse(ClockFormatter.isLowTime(20_000L))
            assertTrue(ClockFormatter.isLowTime(19_999L))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun uci_clock_go_command_and_timeout_status_formatting() {
        val cmd = SearchMode.Clock(
            wtimeMs = 60_000L,
            btimeMs = 58_500L,
            wincMs = 0L,
            bincMs = 1_000L,
        ).toUciGoCommand()
        assertEquals("go wtime 60000 btime 58500 winc 0 binc 1000", cmd)

        assertEquals("1-0", GameStatus.Timeout(PieceColor.WHITE).toPgnResult())
        assertEquals("0-1", GameStatus.Timeout(PieceColor.BLACK).toPgnResult())
        assertTrue(GameStatus.Timeout(PieceColor.WHITE).isGameOver)
    }

    @Test
    fun tcp_uci_transport_completes_handshake_and_clock_search_over_loopback() = runBlocking {
        val server = ServerSocket(0)
        val port = server.localPort
        val receivedCommands = mutableListOf<String>()

        val serverThread = thread(isDaemon = true) {
            runCatching {
                server.accept().use { sock ->
                    val r = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                    val w = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                    while (true) {
                        val line = r.readLine() ?: break
                        synchronized(receivedCommands) { receivedCommands.add(line) }
                        when {
                            line == "uci" -> {
                                w.write("id name MockTcpEngine\n")
                                w.write("option name Move Overhead type spin default 25 min 0 max 1000\n")
                                w.write("uciok\n")
                                w.flush()
                            }
                            line == "isready" -> {
                                w.write("readyok\n")
                                w.flush()
                            }
                            line.startsWith("go ") -> {
                                w.write("info depth 10 seldepth 14 multipv 1 score cp 42 nodes 12345 nps 500000 pv e2e4 e7e5\n")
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
            id = "tcp_test",
            displayName = "Mock TCP",
            fileName = "127.0.0.1:$port",
            path = "",
            isInstalled = true,
            description = "Loopback test",
            sourceType = EngineSourceType.TCP,
            tcpHost = "127.0.0.1",
            tcpPort = port,
        )
        val proc = UciEngineProcess(info)
        try {
            val ready = proc.startAndHandshake(EngineConfig(threads = 1, hashMb = 16, multiPv = 1, moveOverheadMs = 50))
            assertTrue("TCP UCI handshake failed", ready)
            assertEquals("MockTcpEngine", proc.reportedName)

            val res = proc.searchWithLines(
                fen = ChessBoard.STARTPOS_FEN,
                movesUci = emptyList(),
                mode = SearchMode.Clock(60_000L, 58_500L, 0L, 1_000L),
            )
            assertEquals("e2e4", res.bestMove)
            assertEquals(1, res.lines.size)
            assertEquals(42, res.lines[0].scoreCp)

            val cmdsSnapshot = synchronized(receivedCommands) { receivedCommands.toList() }
            assertTrue(
                "Expected Move Overhead setoption, got $cmdsSnapshot",
                cmdsSnapshot.any { it == "setoption name Move Overhead value 50" },
            )
            assertTrue(
                "Expected UCI clock go command, got $cmdsSnapshot",
                cmdsSnapshot.any { it == "go wtime 60000 btime 58500 winc 0 binc 1000" },
            )
        } finally {
            proc.dispose()
            runCatching { server.close() }
            serverThread.join(1_000)
        }
    }
}
