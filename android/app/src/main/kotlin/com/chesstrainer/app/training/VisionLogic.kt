package com.chesstrainer.app.training

import java.util.Locale
import kotlin.random.Random

enum class VisionPerspective(val label: String) {
    WHITE("Beyaz"),
    BLACK("Siyah"),
    RANDOM("Rastgele"),
}

object VisionScoring {
    const val DEFAULT_DURATION_SECONDS = 30

    fun accuracyPercent(correct: Int, wrong: Int): Double {
        val total = correct + wrong
        if (total <= 0) return 0.0
        return (correct.toDouble() / total.toDouble()) * 100.0
    }

    fun formatAccuracy(correct: Int, wrong: Int): String {
        val pct = accuracyPercent(correct, wrong)
        return String.format(Locale.US, "%.1f%%", pct)
    }

    fun nextSquare(exclude: Int? = null, random: Random = Random.Default): Int {
        if (exclude == null) return random.nextInt(64)
        var candidate = random.nextInt(64)
        if (candidate == exclude) {
            candidate = (candidate + 1 + random.nextInt(63)) % 64
        }
        return candidate
    }
}
