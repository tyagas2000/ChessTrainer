package com.chesstrainer.app

import com.chesstrainer.app.analysis.GameReviewMath
import com.chesstrainer.app.analysis.MoveClassification
import com.chesstrainer.app.analysis.Sm2Scheduler
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.PgnParser
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.engine.EngineLine
import com.chesstrainer.app.engine.UciInfoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class Phase4AnalysisAndSm2Test {

    @Test
    fun win_percent_sigmoid_and_bounds() {
        assertEquals(50.0, GameReviewMath.winPercent(0), 0.001)
        assertEquals(100.0, GameReviewMath.winPercent(GameReviewMath.MATE_CP), 0.001)
        assertEquals(0.0, GameReviewMath.winPercent(-GameReviewMath.MATE_CP), 0.001)

        val wPlus = GameReviewMath.winPercent(300)
        val wMinus = GameReviewMath.winPercent(-300)
        assertTrue(wPlus > 70.0 && wPlus < 85.0)
        assertEquals(100.0, wPlus + wMinus, 0.001)
    }

    @Test
    fun move_accuracy_formula_and_clamping() {
        assertEquals(100.0, GameReviewMath.moveAccuracy(0.0), 0.01)
        val smallLoss = GameReviewMath.moveAccuracy(2.0)
        val bigLoss = GameReviewMath.moveAccuracy(25.0)
        val hugeLoss = GameReviewMath.moveAccuracy(100.0)
        assertTrue(smallLoss in 85.0..95.0)
        assertTrue(bigLoss in 25.0..40.0)
        assertEquals(0.0, hugeLoss, 0.01)
    }

    @Test
    fun score_to_white_cp_handles_side_to_move_and_mate() {
        val cpLine = EngineLine(depth = 12, scoreCp = 150)
        assertEquals(150, GameReviewMath.scoreToWhiteCp(cpLine, PieceColor.WHITE))
        assertEquals(-150, GameReviewMath.scoreToWhiteCp(cpLine, PieceColor.BLACK))

        val mateWin = EngineLine(depth = 12, mateIn = 3)
        assertTrue(GameReviewMath.scoreToWhiteCp(mateWin, PieceColor.WHITE) > 9900)
        assertTrue(GameReviewMath.scoreToWhiteCp(mateWin, PieceColor.BLACK) < -9900)

        val mateLose = EngineLine(depth = 12, mateIn = -2)
        assertTrue(GameReviewMath.scoreToWhiteCp(mateLose, PieceColor.WHITE) < -9900)
        assertTrue(GameReviewMath.scoreToWhiteCp(mateLose, PieceColor.BLACK) > 9900)
    }

    @Test
    fun move_classification_thresholds() {
        assertEquals(
            MoveClassification.BOOK,
            GameReviewMath.classifyMove(5.0, isBook = true, isEngineBest = false, secondBestGapWinPct = null, isSacrifice = false, winPercentAfterMover = 50.0),
        )
        assertEquals(
            MoveClassification.BRILLIANT,
            GameReviewMath.classifyMove(0.0, isBook = false, isEngineBest = true, secondBestGapWinPct = 12.0, isSacrifice = true, winPercentAfterMover = 65.0),
        )
        assertEquals(
            MoveClassification.GREAT,
            GameReviewMath.classifyMove(0.0, isBook = false, isEngineBest = true, secondBestGapWinPct = 18.0, isSacrifice = false, winPercentAfterMover = 70.0),
        )
        assertEquals(
            MoveClassification.BEST,
            GameReviewMath.classifyMove(0.8, isBook = false, isEngineBest = false, secondBestGapWinPct = null, isSacrifice = false, winPercentAfterMover = 50.0),
        )
        assertEquals(
            MoveClassification.EXCELLENT,
            GameReviewMath.classifyMove(2.5, isBook = false, isEngineBest = false, secondBestGapWinPct = null, isSacrifice = false, winPercentAfterMover = 50.0),
        )
        assertEquals(
            MoveClassification.GOOD,
            GameReviewMath.classifyMove(5.5, isBook = false, isEngineBest = false, secondBestGapWinPct = null, isSacrifice = false, winPercentAfterMover = 50.0),
        )
        assertEquals(
            MoveClassification.INACCURACY,
            GameReviewMath.classifyMove(10.0, isBook = false, isEngineBest = false, secondBestGapWinPct = null, isSacrifice = false, winPercentAfterMover = 40.0),
        )
        assertEquals(
            MoveClassification.MISTAKE,
            GameReviewMath.classifyMove(18.0, isBook = false, isEngineBest = false, secondBestGapWinPct = null, isSacrifice = false, winPercentAfterMover = 30.0),
        )
        assertEquals(
            MoveClassification.BLUNDER,
            GameReviewMath.classifyMove(28.0, isBook = false, isEngineBest = false, secondBestGapWinPct = null, isSacrifice = false, winPercentAfterMover = 20.0),
        )
    }

    @Test
    fun formatting_uses_locale_us_even_under_turkish_locale() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("+1.25", GameReviewMath.formatWhiteEval(125))
            assertEquals("-3.40", GameReviewMath.formatWhiteEval(-340))
            assertEquals("92.4%", GameReviewMath.formatAccuracy(92.4))
            assertEquals("+M3", GameReviewMath.formatWhiteEval(GameReviewMath.MATE_CP - 3))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun pgn_parser_handles_comments_variations_nags_and_castling() {
        val pgn = """
            [Event "Test Match"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]

            1. e4 {King's pawn} e5 (1... c5 2. Nf3 (2. c3 d5) d6) 2. Nf3 Nc6 $1
            3. Bb5 a6 ; line comment
            4. Ba4 Nf6 5. O-O Be7 6. Re1 b5 7. Bb3 O-O 1-0
        """.trimIndent()

        val parsed = PgnParser.parse(pgn).getOrThrow()
        assertEquals("Alice", parsed.whiteName)
        assertEquals("Bob", parsed.blackName)
        assertEquals("1-0", parsed.result)
        assertEquals(14, parsed.uciMoves.size)
        assertEquals("e2e4", parsed.uciMoves[0])
        assertEquals("e1g1", parsed.uciMoves[8]) // O-O
        assertEquals("e8g8", parsed.uciMoves[13]) // O-O
    }

    @Test
    fun pgn_parser_handles_custom_fen_disambiguation_and_promotion() {
        val fen = "4k3/P7/8/8/8/8/N3N3/4K3 w - - 0 1"
        val pgn = """
            [SetUp "1"]
            [FEN "$fen"]

            1. a8=Q+ Ke7 2. Nac3 1-0
        """.trimIndent()

        val parsed = PgnParser.parse(pgn).getOrThrow()
        assertEquals(fen, parsed.initialFen)
        assertEquals(listOf("a7a8q", "e8e7", "a2c3"), parsed.uciMoves)

        val b = ChessBoard.fromFen(fen)
        assertEquals("a8=Q+", b.sanForUci("a7a8q"))
        assertEquals(7, b.materialScore(PieceColor.WHITE)) // 2 knights (3+3) + 1 pawn (1)
    }

    @Test
    fun sm2_scheduler_progresses_and_resets_properly() {
        val t0 = 1_000_000L

        // Correct 1st review -> 1 day
        val r1 = Sm2Scheduler.nextSchedule(2.5, 0, 0, correct = true, nowMs = t0)
        assertEquals(1, r1.repetitions)
        assertEquals(1, r1.intervalDays)
        assertEquals(2.6, r1.easeFactor, 0.001)
        assertEquals(t0 + Sm2Scheduler.DAY_MS, r1.nextReviewEpochMs)

        // Correct 2nd review -> 6 days
        val r2 = Sm2Scheduler.nextSchedule(r1.easeFactor, r1.intervalDays, r1.repetitions, correct = true, nowMs = t0)
        assertEquals(2, r2.repetitions)
        assertEquals(6, r2.intervalDays)
        assertEquals(2.7, r2.easeFactor, 0.001)

        // Correct 3rd review -> round(6 * 2.7) = 16 days, ease capped at 2.8
        val r3 = Sm2Scheduler.nextSchedule(r2.easeFactor, r2.intervalDays, r2.repetitions, correct = true, nowMs = t0)
        assertEquals(3, r3.repetitions)
        assertEquals(16, r3.intervalDays)
        assertEquals(2.8, r3.easeFactor, 0.001)

        // Wrong review -> resets repetitions to 0, interval to 1, due immediately
        val wrong = Sm2Scheduler.nextSchedule(r3.easeFactor, r3.intervalDays, r3.repetitions, correct = false, nowMs = t0)
        assertEquals(0, wrong.repetitions)
        assertEquals(1, wrong.intervalDays)
        assertEquals(2.6, wrong.easeFactor, 0.001)
        assertEquals(t0, wrong.nextReviewEpochMs)

        // Ease floor at 1.3
        val floored = Sm2Scheduler.nextSchedule(1.35, 6, 2, correct = false, nowMs = t0)
        assertEquals(1.3, floored.easeFactor, 0.001)
    }

    @Test
    fun effective_loss_catches_blunders_despite_sigmoid_saturation() {
        // Hanging a rook/piece while already down -1000 cp -> -1600 cp
        val rawWinLoss = GameReviewMath.winPercent(-1000) - GameReviewMath.winPercent(-1600)
        assertTrue("Expected saturated sigmoid loss < 3%", rawWinLoss < 3.0)

        val effLoss = GameReviewMath.effectiveLoss(
            winLoss = rawWinLoss,
            moverCpBefore = -1000,
            moverCpAfter = -1600,
            isEngineBest = false,
        )
        assertTrue("Expected effective loss >= 22%, got $effLoss", effLoss >= 22.0)
        assertEquals(
            MoveClassification.BLUNDER,
            GameReviewMath.classifyMove(effLoss, false, false, null, false, GameReviewMath.winPercent(-1600)),
        )

        // Drifting while completely crushing (+2700 -> +2100) stays capped/gentle (<= 8%)
        val winDrift = GameReviewMath.effectiveLoss(
            winLoss = 0.0,
            moverCpBefore = 2700,
            moverCpAfter = 2100,
            isEngineBest = false,
        )
        assertTrue("Expected crushing drift <= 8%, got $winDrift", winDrift <= 8.0)

        // Engine best move always yields 0.0 loss
        assertEquals(0.0, GameReviewMath.effectiveLoss(15.0, 200, -100, isEngineBest = true), 0.001)
    }

    @Test
    fun compute_side_accuracy_penalizes_blunders_realistically() {
        // One huge blunder (7%) + several filler moves (98%..100%) must NOT produce ~90% accuracy
        val accs = listOf(89.0, 7.2, 31.1, 29.4, 34.5, 100.0, 100.0, 100.0)
        val wins = listOf(45.0, 55.0, 1.5, 0.2, 0.0, 0.0, 0.0, 0.0)
        val sideAcc = GameReviewMath.computeSideAccuracy(accs, wins)
        assertTrue("Expected realistic low accuracy < 55%, got $sideAcc", sideAcc < 55.0)
    }

    @Test
    fun uci_info_parser_ignores_upperbound_and_lowerbound_lines() {
        assertNull(
            UciInfoParser.parseInfoLine(
                "info depth 12 seldepth 16 multipv 1 score cp 240 lowerbound nodes 50000 pv e2e4"
            )
        )
        assertNull(
            UciInfoParser.parseInfoLine(
                "info depth 12 seldepth 16 multipv 1 score cp -180 upperbound nodes 50000 pv e2e4"
            )
        )
        val exact = UciInfoParser.parseInfoLine(
            "info depth 12 seldepth 16 multipv 1 score cp 55 nodes 50000 pv e2e4 e7e5"
        )
        assertEquals(55, exact?.scoreCp)
        assertEquals(1, exact?.multiPv)
    }
}
