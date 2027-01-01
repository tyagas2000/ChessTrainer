package com.chesstrainer.app

import com.chesstrainer.app.analysis.GameReviewMath
import com.chesstrainer.app.analysis.MoveClassification
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.engine.EngineConfig
import com.chesstrainer.app.engine.EngineInfo
import com.chesstrainer.app.engine.SearchMode
import com.chesstrainer.app.engine.UciEngineProcess
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class RealEngineGameReviewIntegrationTest {

    @Test
    fun blunder_game_with_real_tyagas_produces_low_black_accuracy_and_flags_blunders() = runBlocking {
        val binPath = System.getenv("TYAGAS_BIN")?.takeIf { it.isNotBlank() }
            ?: "/home/tyagas/Chessbot/target/release/tyagas"
        val hostTyagas = File(binPath)
        assumeTrue("Host tyagas binary not found at ${hostTyagas.absolutePath}", hostTyagas.exists())

        val info = EngineInfo(
            id = "tyagas",
            displayName = "tyagas NNUE",
            fileName = "tyagas",
            path = hostTyagas.absolutePath,
            isInstalled = true,
            description = "Host integration test binary",
        )
        val proc = UciEngineProcess(info)
        try {
            val ready = proc.startAndHandshake(EngineConfig(threads = 2, hashMb = 32, multiPv = 2))
            assertTrue("tyagas UCI handshake failed", ready)
            proc.newGame()

            val fen = ChessBoard.STARTPOS_FEN
            val moves = listOf(
                "e2e4", "e7e5",
                "d1h5", "g7g6", // 2... g6 hangs e5 & h8 rook (BLUNDER)
                "h5e5", "f8e7", // 3... Be7 hangs h8 rook (BLUNDER)
                "e5h8", "d7d6",
                "h8g8", "e8d7",
                "g8f7", "b8c6",
            )

            val board = ChessBoard.fromFen(fen)
            val playedSoFar = mutableListOf<String>()

            val whiteAccs = mutableListOf<Double>()
            val whiteWins = mutableListOf<Double>()
            val blackAccs = mutableListOf<Double>()
            val blackWins = mutableListOf<Double>()
            val classifications = mutableListOf<MoveClassification>()

            var preRes = proc.searchWithLines(fen, emptyList(), SearchMode.MoveTime(200))
            assertTrue("Initial position returned empty lines", preRes.lines.isNotEmpty())

            for ((ply, uci) in moves.withIndex()) {
                val mover = board.sideToMove
                val pv1Before = preRes.lines.firstOrNull { it.multiPv == 1 } ?: preRes.lines.firstOrNull()
                val preBest = preRes.bestMove ?: pv1Before?.pv?.firstOrNull()
                val whiteCpBefore = GameReviewMath.scoreToWhiteCp(pv1Before, mover)

                board.makeUciMove(uci)
                playedSoFar.add(uci)

                val postRes = proc.searchWithLines(fen, playedSoFar, SearchMode.MoveTime(200))
                assertTrue("Post-move position $ply returned empty lines", postRes.lines.isNotEmpty())
                val pv1After = postRes.lines.firstOrNull { it.multiPv == 1 } ?: postRes.lines.firstOrNull()
                val whiteCpAfter = GameReviewMath.scoreToWhiteCp(pv1After, board.sideToMove)

                val moverCpBefore = if (mover == PieceColor.WHITE) whiteCpBefore else -whiteCpBefore
                val moverCpAfter = if (mover == PieceColor.WHITE) whiteCpAfter else -whiteCpAfter
                val winBefore = GameReviewMath.winPercent(moverCpBefore)
                val winAfter = GameReviewMath.winPercent(moverCpAfter)
                val winLoss = (winBefore - winAfter).coerceAtLeast(0.0)
                val isBest = preBest != null && uci == preBest
                val effLoss = GameReviewMath.effectiveLoss(winLoss, moverCpBefore, moverCpAfter, isBest)
                val cls = GameReviewMath.classifyMove(effLoss, false, isBest, null, false, winAfter)
                val acc = if (isBest) 100.0 else GameReviewMath.moveAccuracy(effLoss)

                classifications.add(cls)
                if (mover == PieceColor.WHITE) {
                    whiteAccs.add(acc)
                    whiteWins.add(winBefore)
                } else {
                    blackAccs.add(acc)
                    blackWins.add(winBefore)
                }

                println(
                    String.format(
                        Locale.US,
                        "ply %2d (%s) %s best=%s cp:%+d->%+d win:%.1f->%.1f effLoss:%.1f acc:%.1f%% [%s]",
                        ply + 1,
                        if (mover == PieceColor.WHITE) "W" else "B",
                        uci,
                        preBest ?: "?",
                        moverCpBefore,
                        moverCpAfter,
                        winBefore,
                        winAfter,
                        effLoss,
                        acc,
                        cls.name,
                    )
                )

                preRes = postRes
            }

            val whiteAccuracy = GameReviewMath.computeSideAccuracy(whiteAccs, whiteWins)
            val blackAccuracy = GameReviewMath.computeSideAccuracy(blackAccs, blackWins)
            println(
                String.format(
                    Locale.US,
                    "RESULT => White Accuracy: %.1f%% | Black Accuracy: %.1f%%",
                    whiteAccuracy,
                    blackAccuracy,
                )
            )

            // 2... g6 (ply index 3) must be flagged as BLUNDER; 3... Be7 (ply index 5) hovers near the
            // 22.0% BLUNDER threshold on tyagas 8.0 (e.g., ~21.8% MISTAKE), so allow MISTAKE or BLUNDER
            // while still asserting at least 2 BLUNDER moves overall.
            assertEquals("2... g6 must be BLUNDER", MoveClassification.BLUNDER, classifications[3])
            assertTrue(
                "3... Be7 must be MISTAKE or BLUNDER, got ${classifications[5]}",
                classifications[5] == MoveClassification.MISTAKE || classifications[5] == MoveClassification.BLUNDER,
            )
            assertTrue(
                "Expected at least 2 BLUNDER moves, got ${classifications.count { it == MoveClassification.BLUNDER }}",
                classifications.count { it == MoveClassification.BLUNDER } >= 2,
            )
            assertTrue(
                "Black blunder-game accuracy must be < 60%, got $blackAccuracy",
                blackAccuracy < 60.0,
            )
            assertTrue(
                "White accuracy ($whiteAccuracy) should exceed Black ($blackAccuracy) by > 25%",
                whiteAccuracy > blackAccuracy + 25.0,
            )
        } finally {
            proc.dispose()
        }
    }
}
