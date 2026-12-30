package com.chesstrainer.app.training

import androidx.annotation.StringRes
import com.chesstrainer.app.R
import java.util.Locale

enum class RushMode(
    @param:StringRes val labelRes: Int,
    @param:StringRes val shortLabelRes: Int,
    val durationSeconds: Int?,
    val maxLives: Int = 3,
) {
    THREE_MINUTES(R.string.rush_mode_3m, R.string.rush_mode_3m_short, 180, 3),
    FIVE_MINUTES(R.string.rush_mode_5m, R.string.rush_mode_5m_short, 300, 3),
    SURVIVAL(R.string.rush_mode_survival, R.string.rush_mode_survival_short, null, 3),
}

object PuzzleRushCurve {
    const val BASE_MIN_RATING = 800
    const val BASE_MAX_RATING = 1000
    const val STEP_PER_SOLVE = 50
    const val WINDOW_WIDTH = 220
    const val MAX_TARGET_RATING = 2500

    /**
     * Computes the progressive rating band for the current Puzzle Rush score.
     * Starts around 800–1000 and climbs smoothly (+50 per solve) up to ~2500.
     */
    fun targetRatingRange(solvedCount: Int): IntRange {
        val safeSolved = solvedCount.coerceAtLeast(0)
        val center = (900 + safeSolved * STEP_PER_SOLVE).coerceAtMost(MAX_TARGET_RATING - 100)
        val min = (center - WINDOW_WIDTH / 2).coerceAtLeast(BASE_MIN_RATING)
        val max = (center + WINDOW_WIDTH / 2).coerceAtMost(MAX_TARGET_RATING)
        return min..max
    }

    fun formatClock(totalSeconds: Int): String {
        val s = totalSeconds.coerceAtLeast(0)
        val mins = s / 60
        val secs = s % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }
}
