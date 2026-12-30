package com.chesstrainer.app

import androidx.sqlite.db.SupportSQLiteDatabase
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.GameStatus
import com.chesstrainer.app.data.user.UserProgressDatabase
import com.chesstrainer.app.training.DrillOutcome
import com.chesstrainer.app.training.EndgameCatalog
import com.chesstrainer.app.training.EndgameCategory
import com.chesstrainer.app.training.EndgameEvaluator
import com.chesstrainer.app.training.EndgameGoal
import com.chesstrainer.app.training.PuzzleRushCurve
import com.chesstrainer.app.training.RepertoirePresets
import com.chesstrainer.app.training.RepertoireSm2
import com.chesstrainer.app.training.VisionScoring
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.Locale
import kotlin.random.Random

class Phase9TrainingModesTest {

    @Test
    fun puzzleRushCurveRampsAndCapsProperly() {
        val r0 = PuzzleRushCurve.targetRatingRange(0)
        val r5 = PuzzleRushCurve.targetRatingRange(5)
        val r20 = PuzzleRushCurve.targetRatingRange(20)
        val r60 = PuzzleRushCurve.targetRatingRange(60)

        assertTrue("Expected initial min >= 800, got ${r0.first}", r0.first >= 800)
        assertTrue("Expected initial max <= 1050, got ${r0.last}", r0.last <= 1050)
        assertTrue("Expected monotonic climb: $r0 -> $r5", r5.first > r0.first)
        assertTrue("Expected monotonic climb: $r5 -> $r20", r20.first > r5.first)
        assertTrue("Expected cap at MAX_TARGET_RATING", r60.last <= PuzzleRushCurve.MAX_TARGET_RATING)
        assertEquals("3:00", PuzzleRushCurve.formatClock(180))
        assertEquals("0:05", PuzzleRushCurve.formatClock(5))
    }

    @Test
    fun allStarterRepertoireLinesAreLegalAndSm2Works() {
        assertTrue("Expected at least 8 starter lines", RepertoirePresets.STARTERS.size >= 8)
        for (preset in RepertoirePresets.STARTERS) {
            assertTrue("Side must be WHITE or BLACK", preset.side == "WHITE" || preset.side == "BLACK")
            assertTrue("ECO must not be blank for ${preset.name}", preset.eco.isNotBlank())
            val board = ChessBoard.startpos()
            val moves = preset.uciMoves.trim().split(Regex("\\s+"))
            assertTrue("Preset ${preset.name} should have moves", moves.size >= 6)
            for (uci in moves) {
                val rec = board.makeUciMove(uci)
                assertNotNull("Illegal move '$uci' in preset '${preset.name}'", rec)
            }
        }

        val line = RepertoirePresets.toEntity(RepertoirePresets.STARTERS.first(), nowMs = 1_000_000L)
        val afterFirst = RepertoireSm2.applyResult(line, cleanRun = true, nowMs = 1_000_000L)
        assertEquals(1, afterFirst.repetitions)
        assertEquals(1, afterFirst.intervalDays)
        assertTrue(afterFirst.nextReviewEpochMs > 1_000_000L)

        val afterSecond = RepertoireSm2.applyResult(afterFirst, cleanRun = true, nowMs = 2_000_000L)
        assertEquals(2, afterSecond.repetitions)
        assertEquals(6, afterSecond.intervalDays)

        val afterFail = RepertoireSm2.applyResult(afterSecond, cleanRun = false, nowMs = 3_000_000L)
        assertEquals(0, afterFail.repetitions)
        assertEquals(3_000_000L, afterFail.nextReviewEpochMs)
    }

    @Test
    fun allEndgameDrillsHaveValidFensAndCoverAllCategories() {
        val drills = EndgameCatalog.DRILLS
        assertTrue("Expected 12..15 endgame drills, got ${drills.size}", drills.size in 12..15)
        assertEquals(drills.size, drills.map { it.id }.toSet().size)
        for (cat in EndgameCategory.entries) {
            assertTrue("Missing drills for $cat", drills.any { it.category == cat })
        }

        for (drill in drills) {
            val board = ChessBoard.fromFen(drill.fen)
            assertEquals("Side mismatch in ${drill.id}", drill.playerSide, board.sideToMove)
            assertFalse(
                "Opponent king cannot already be in check in ${drill.id}",
                board.inCheck(board.sideToMove.opposite()),
            )
            assertTrue(
                "Drill ${drill.id} must have at least one legal move",
                board.generateLegalMoves().isNotEmpty(),
            )
        }
    }

    @Test
    fun endgameEvaluatorHandlesWinAndDrawObjectives() {
        val winDrill = EndgameCatalog.DRILLS.first { it.goal == EndgameGoal.WIN }
        val drawDrill = EndgameCatalog.DRILLS.first { it.goal == EndgameGoal.DRAW }

        assertEquals(
            DrillOutcome.COMPLETED,
            EndgameEvaluator.evaluate(winDrill, GameStatus.Checkmate(winDrill.playerSide), 10),
        )
        assertEquals(
            DrillOutcome.FAILED,
            EndgameEvaluator.evaluate(winDrill, GameStatus.Stalemate, 10),
        )
        assertEquals(
            DrillOutcome.FAILED,
            EndgameEvaluator.evaluate(winDrill, GameStatus.Ongoing, 5, latestEngineMateFromPlayer = -2),
        )
        assertEquals(
            DrillOutcome.ONGOING,
            EndgameEvaluator.evaluate(winDrill, GameStatus.Ongoing, 5, latestEngineMateFromPlayer = 2),
        )

        assertEquals(
            DrillOutcome.COMPLETED,
            EndgameEvaluator.evaluate(drawDrill, GameStatus.Stalemate, 8),
        )
        assertEquals(
            DrillOutcome.ONGOING,
            EndgameEvaluator.evaluate(drawDrill, GameStatus.Ongoing, drawDrill.drawHoldFullMoves - 1),
        )
        assertEquals(
            DrillOutcome.COMPLETED,
            EndgameEvaluator.evaluate(drawDrill, GameStatus.Ongoing, drawDrill.drawHoldFullMoves),
        )
        assertEquals(
            DrillOutcome.FAILED,
            EndgameEvaluator.evaluate(drawDrill, GameStatus.Checkmate(drawDrill.playerSide.opposite()), 12),
        )
    }

    @Test
    fun visionScoringUsesLocaleUsAndExcludesPreviousSquare() {
        val prev = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("75.0%", VisionScoring.formatAccuracy(3, 1))
            assertEquals("0.0%", VisionScoring.formatAccuracy(0, 0))
            assertEquals("66.7%", VisionScoring.formatAccuracy(2, 1))
        } finally {
            Locale.setDefault(prev)
        }

        val rng = Random(42)
        var last: Int? = null
        repeat(50) {
            val sq = VisionScoring.nextSquare(exclude = last, random = rng)
            assertTrue(sq in 0..63)
            if (last != null) {
                assertNotEquals(last, sq)
            }
            last = sq
        }
    }

    @Test
    fun migration5To6ExecutesExpectedSqlStatements() {
        val executed = mutableListOf<String>()
        val fakeDb = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty() && args[0] is String) {
                executed += args[0] as String
            }
            null
        } as SupportSQLiteDatabase

        assertEquals(5, UserProgressDatabase.MIGRATION_5_6.startVersion)
        assertEquals(6, UserProgressDatabase.MIGRATION_5_6.endVersion)
        UserProgressDatabase.MIGRATION_5_6.migrate(fakeDb)

        val joined = executed.joinToString("\n")
        assertTrue(joined.contains("rush_best_3m"))
        assertTrue(joined.contains("rush_best_5m"))
        assertTrue(joined.contains("rush_best_survival"))
        assertTrue(joined.contains("vision_best_score"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS `repertoire_lines`"))
        assertTrue(joined.contains("index_repertoire_lines_next_review"))
        assertTrue(joined.contains("CREATE TABLE IF NOT EXISTS `completed_endgames`"))
    }
}
