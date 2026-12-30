package com.chesstrainer.app.analysis

import com.chesstrainer.app.data.user.ReviewCardEntity
import kotlin.math.roundToInt

/**
 * Simple SM-2 spaced repetition scheduler for puzzle failures and game mistakes.
 */
object Sm2Scheduler {
    const val DAY_MS: Long = 86_400_000L
    const val MIN_EASE: Double = 1.3
    const val MAX_EASE: Double = 2.8

    data class ReviewSchedule(
        val easeFactor: Double,
        val intervalDays: Int,
        val repetitions: Int,
        val nextReviewEpochMs: Long,
    )

    fun nextSchedule(
        currentEase: Double,
        currentIntervalDays: Int,
        currentRepetitions: Int,
        correct: Boolean,
        nowMs: Long,
    ): ReviewSchedule {
        return if (correct) {
            val newReps = currentRepetitions + 1
            val newInterval = when (newReps) {
                1 -> 1
                2 -> 6
                else -> (currentIntervalDays * currentEase).roundToInt().coerceAtLeast(1)
            }
            val newEase = (currentEase + 0.1).coerceIn(MIN_EASE, MAX_EASE)
            ReviewSchedule(
                easeFactor = newEase,
                intervalDays = newInterval,
                repetitions = newReps,
                nextReviewEpochMs = nowMs + newInterval.toLong() * DAY_MS,
            )
        } else {
            val newEase = (currentEase - 0.2).coerceAtLeast(MIN_EASE)
            ReviewSchedule(
                easeFactor = newEase,
                intervalDays = 1,
                repetitions = 0,
                nextReviewEpochMs = nowMs,
            )
        }
    }

    fun applyReview(
        card: ReviewCardEntity,
        correct: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): ReviewCardEntity {
        val next = nextSchedule(
            currentEase = card.easeFactor,
            currentIntervalDays = card.intervalDays,
            currentRepetitions = card.repetitions,
            correct = correct,
            nowMs = nowMs,
        )
        return card.copy(
            easeFactor = next.easeFactor,
            intervalDays = next.intervalDays,
            repetitions = next.repetitions,
            nextReviewEpochMs = next.nextReviewEpochMs,
        )
    }
}
