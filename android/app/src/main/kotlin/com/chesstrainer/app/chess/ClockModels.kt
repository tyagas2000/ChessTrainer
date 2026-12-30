package com.chesstrainer.app.chess

import androidx.annotation.StringRes
import com.chesstrainer.app.R
import java.util.Locale

enum class TimeCategory(@param:StringRes val labelRes: Int) {
    BULLET(R.string.tc_cat_bullet),
    BLITZ(R.string.tc_cat_blitz),
    RAPID(R.string.tc_cat_rapid),
    CUSTOM(R.string.tc_cat_custom),
}

sealed interface TimeControl {
    data object Untimed : TimeControl
    data class Timed(
        val label: String,
        val category: String,
        val initialMs: Long,
        val incrementMs: Long,
        val timeCategory: TimeCategory = TimeCategory.BLITZ,
    ) : TimeControl
}

object TimeControlPresets {
    val BULLET_1_0 = TimeControl.Timed("1+0", "Bullet", 60_000L, 0L, TimeCategory.BULLET)
    val BULLET_2_1 = TimeControl.Timed("2+1", "Bullet", 120_000L, 1_000L, TimeCategory.BULLET)
    val BLITZ_3_0 = TimeControl.Timed("3+0", "Blitz", 180_000L, 0L, TimeCategory.BLITZ)
    val BLITZ_3_2 = TimeControl.Timed("3+2", "Blitz", 180_000L, 2_000L, TimeCategory.BLITZ)
    val BLITZ_5_0 = TimeControl.Timed("5+0", "Blitz", 300_000L, 0L, TimeCategory.BLITZ)
    val RAPID_10_0 = TimeControl.Timed("10+0", "Rapid", 600_000L, 0L, TimeCategory.RAPID)
    val RAPID_15_10 = TimeControl.Timed("15+10", "Rapid", 900_000L, 10_000L, TimeCategory.RAPID)

    val ALL_TIMED: List<TimeControl.Timed> = listOf(
        BULLET_1_0,
        BULLET_2_1,
        BLITZ_3_0,
        BLITZ_3_2,
        BLITZ_5_0,
        RAPID_10_0,
        RAPID_15_10,
    )

    fun custom(minutes: Int, incrementSec: Int): TimeControl.Timed {
        val m = minutes.coerceIn(1, 180)
        val inc = incrementSec.coerceIn(0, 120)
        return TimeControl.Timed(
            label = "$m+$inc",
            category = "Custom",
            initialMs = m.toLong() * 60_000L,
            incrementMs = inc.toLong() * 1_000L,
            timeCategory = TimeCategory.CUSTOM,
        )
    }
}

object ClockFormatter {
    const val LOW_TIME_THRESHOLD_MS: Long = 20_000L

    fun isLowTime(ms: Long): Boolean = ms < LOW_TIME_THRESHOLD_MS

    fun formatClock(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        if (clamped < LOW_TIME_THRESHOLD_MS) {
            val seconds = (clamped / 1000L).toInt()
            val tenths = ((clamped % 1000L) / 100L).toInt()
            return String.format(Locale.US, "0:%02d.%d", seconds, tenths)
        }
        val totalSeconds = clamped / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }
}
