package com.chesstrainer.app.analysis

import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.engine.EngineLine
import java.util.Locale
import kotlin.math.exp
import kotlin.math.sqrt

object GameReviewMath {
    const val MATE_CP: Int = 10_000
    const val GREAT_MOVE_GAP_WIN_PCT: Double = 15.0
    const val BRILLIANT_MIN_GAP_WIN_PCT: Double = 8.0

    /**
     * Lichess/Chess.com standard sigmoid mapping centipawns -> Win% in [0, 100].
     */
    fun winPercent(cp: Int): Double {
        if (cp >= MATE_CP) return 100.0
        if (cp <= -MATE_CP) return 0.0
        val win = 50.0 + 50.0 * (2.0 / (1.0 + exp(-0.00368208 * cp)) - 1.0)
        return win.coerceIn(0.0, 100.0)
    }

    /**
     * Per-move accuracy formula in [0, 100] from mover's effective loss.
     */
    fun moveAccuracy(winLoss: Double): Double {
        val clampedLoss = winLoss.coerceAtLeast(0.0)
        val raw = 103.1668 * exp(-0.04354 * clampedLoss) - 3.1669
        return raw.coerceIn(0.0, 100.0)
    }

    /**
     * Prevents sigmoid saturation from hiding severe blunders in already-lost positions
     * (e.g., hanging a rook at -1000 cp -> -1600 cp) while keeping minor drift in completely
     * crushing positions (+2700 -> +2100) gentle.
     */
    fun effectiveLoss(
        winLoss: Double,
        moverCpBefore: Int,
        moverCpAfter: Int,
        isEngineBest: Boolean,
    ): Double {
        if (isEngineBest) return 0.0
        val cpLoss = (moverCpBefore - moverCpAfter).coerceIn(0, 1500)
        val cpFloor = if (moverCpAfter >= 700) {
            (cpLoss * 0.015).coerceAtMost(8.0)
        } else {
            (cpLoss * 0.045).coerceAtMost(45.0)
        }
        return maxOf(winLoss.coerceAtLeast(0.0), cpFloor)
    }

    /**
     * Lichess-style side accuracy combining volatility-weighted mean and harmonic mean,
     * so blunders pull down game accuracy realistically instead of being washed out by filler moves.
     */
    fun computeSideAccuracy(
        moveAccuracies: List<Double>,
        winBeforeMoverList: List<Double>,
    ): Double {
        if (moveAccuracies.isEmpty()) return 100.0
        val n = moveAccuracies.size
        val windowSize = (n / 2).coerceIn(2, 8)
        var weightedSum = 0.0
        var totalWeight = 0.0
        var invSum = 0.0

        for (i in 0 until n) {
            val acc = moveAccuracies[i].coerceIn(0.0, 100.0)
            val start = (i - windowSize + 1).coerceAtLeast(0)
            val end = (start + windowSize).coerceAtMost(winBeforeMoverList.size)
            val sd = if (end - start < 2) {
                0.5
            } else {
                var sum = 0.0
                for (j in start until end) sum += winBeforeMoverList[j]
                val mean = sum / (end - start)
                var sq = 0.0
                for (j in start until end) {
                    val d = winBeforeMoverList[j] - mean
                    sq += d * d
                }
                sqrt(sq / (end - start))
            }
            val weight = sd.coerceIn(0.5, 12.0)
            weightedSum += acc * weight
            totalWeight += weight
            invSum += 1.0 / acc.coerceAtLeast(1.0)
        }

        val weightedMean = if (totalWeight > 0.0) weightedSum / totalWeight else 100.0
        val harmonicMean = n / invSum
        return ((weightedMean + harmonicMean) / 2.0).coerceIn(0.0, 100.0)
    }

    /**
     * Converts a UCI engine score (from `sideToMove`'s perspective) to White's centipawn perspective.
     */
    fun scoreToWhiteCp(line: EngineLine?, sideToMove: PieceColor): Int {
        if (line == null) return 0
        val sideCp = when {
            line.mateIn != null -> {
                val m = line.mateIn
                if (m > 0) MATE_CP - (m.coerceAtMost(99))
                else if (m < 0) -MATE_CP + ((-m).coerceAtMost(99))
                else -MATE_CP
            }
            line.scoreCp != null -> line.scoreCp.coerceIn(-MATE_CP + 100, MATE_CP - 100)
            else -> 0
        }
        return if (sideToMove == PieceColor.WHITE) sideCp else -sideCp
    }

    /**
     * Normalizes a centipawn score for plotting on the EvalGraphView in [0f, 1f],
     * where 0.5f is equal, 1.0f is winning for White, 0.0f is winning for Black.
     */
    fun whiteCpToGraphFraction(whiteCp: Int): Float =
        (winPercent(whiteCp) / 100.0).toFloat().coerceIn(0f, 1f)

    fun classifyMove(
        winLoss: Double,
        isBook: Boolean,
        isEngineBest: Boolean,
        secondBestGapWinPct: Double?,
        isSacrifice: Boolean,
        winPercentAfterMover: Double,
        isForced: Boolean = false,
        opponentBlunderedPreviously: Boolean = false,
        moverCpBefore: Int = 0,
        moverCpAfter: Int = 0,
        winBeforeMover: Double = 50.0,
    ): MoveClassification {
        if (isBook) return MoveClassification.BOOK
        if (isForced) return MoveClassification.FORCED

        if (isEngineBest) {
            if (isSacrifice &&
                winPercentAfterMover >= 50.0 &&
                (secondBestGapWinPct == null || secondBestGapWinPct >= BRILLIANT_MIN_GAP_WIN_PCT)
            ) {
                return MoveClassification.BRILLIANT
            }
            if (secondBestGapWinPct != null && secondBestGapWinPct >= GREAT_MOVE_GAP_WIN_PCT) {
                return MoveClassification.GREAT
            }
            return MoveClassification.BEST
        }

        val loss = winLoss.coerceAtLeast(0.0)
        // MISS: opponent just left a clear winning/tactical opportunity and mover failed to seize it
        // (dropping back toward equality or smaller advantage, without blundering into a clearly lost position).
        if (opponentBlunderedPreviously &&
            (moverCpBefore >= 200 || winBeforeMover >= 65.0) &&
            (loss >= 12.0 || (moverCpBefore >= 200 && moverCpAfter <= 100)) &&
            moverCpAfter > -150
        ) {
            return MoveClassification.MISS
        }

        return when {
            loss <= 1.0 -> MoveClassification.BEST
            loss <= 3.0 -> MoveClassification.EXCELLENT
            loss <= 6.0 -> MoveClassification.GOOD
            loss <= 12.0 -> MoveClassification.INACCURACY
            loss <= 22.0 -> MoveClassification.MISTAKE
            else -> MoveClassification.BLUNDER
        }
    }

    fun formatWhiteEval(whiteCp: Int): String {
        val absCp = kotlin.math.abs(whiteCp)
        if (absCp >= MATE_CP - 150) {
            val pliesOrMoves = (MATE_CP - absCp).coerceAtLeast(1)
            return if (whiteCp >= 0) "+M$pliesOrMoves" else "-M$pliesOrMoves"
        }
        val pawns = whiteCp / 100.0
        return if (whiteCp >= 0) String.format(Locale.US, "+%.2f", pawns)
        else String.format(Locale.US, "%.2f", pawns)
    }

    fun formatAccuracy(accuracy: Double): String =
        String.format(Locale.US, "%.1f%%", accuracy.coerceIn(0.0, 100.0))

    fun formatEvalShort(line: EngineLine?, sideToMove: PieceColor): String {
        if (line == null) return "0.00"
        val mate = line.mateIn
        if (mate != null) {
            val whiteMate = if (sideToMove == PieceColor.WHITE) mate else -mate
            return if (whiteMate >= 0) "+M${kotlin.math.abs(whiteMate)}" else "-M${kotlin.math.abs(whiteMate)}"
        }
        val whiteCp = scoreToWhiteCp(line, sideToMove)
        return formatWhiteEval(whiteCp)
    }
}
