package com.chesstrainer.app.analysis

import com.chesstrainer.app.data.user.GameAnalysisSummaryEntity
import com.chesstrainer.app.data.user.PuzzleAttemptEntity

data class ThemeWeakness(
    val themeKey: String,
    val turkishLabel: String,
    val attempts: Int,
    val solved: Int,
    val successRatePct: Double,
) {
    val failed: Int get() = attempts - solved
}

object StatsCalculator {
    private val THEME_LABELS = mapOf(
        "fork" to "Çatal",
        "pin" to "Açmaz",
        "mateIn1" to "1'de Mat",
        "mateIn2" to "2'de Mat",
        "mateIn3" to "3'te Mat",
        "mate" to "Mat",
        "endgame" to "Oyun Sonu",
        "sacrifice" to "Fedalı",
        "skewer" to "Şiş",
        "discoveredAttack" to "Açarak Saldırı",
        "backRankMate" to "Arka Sıra Mat",
        "deflection" to "Saptırma",
        "hangingPiece" to "Boşta Taş",
        "middlegame" to "Oyun Ortası",
        "opening" to "Açılış",
        "short" to "Kısa Taktik",
        "long" to "Uzun Taktik",
        "advantage" to "Avantaj",
        "crushing" to "Ezici",
    )

    fun labelForTheme(key: String): String =
        THEME_LABELS[key] ?: key.replaceFirstChar { it.uppercaseChar() }

    /**
     * Aggregates puzzle attempts by theme and returns the weakest `topN` themes
     * sorted by ascending success rate, then descending failure count.
     */
    fun computeWeakThemes(
        attempts: List<PuzzleAttemptEntity>,
        topN: Int = 5,
    ): List<ThemeWeakness> {
        val counts = HashMap<String, Pair<Int, Int>>() // theme -> (total, solved)
        for (att in attempts) {
            if (att.themes.isBlank()) continue
            val tags = att.themes.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.distinct()
            for (tag in tags) {
                val (tot, sol) = counts[tag] ?: (0 to 0)
                counts[tag] = (tot + 1) to (sol + if (att.solved) 1 else 0)
            }
        }
        return counts.entries
            .map { (key, pair) ->
                val (tot, sol) = pair
                val pct = if (tot > 0) (sol.toDouble() / tot) * 100.0 else 0.0
                ThemeWeakness(
                    themeKey = key,
                    turkishLabel = labelForTheme(key),
                    attempts = tot,
                    solved = sol,
                    successRatePct = pct,
                )
            }
            .filter { it.attempts >= 1 }
            .sortedWith(
                compareBy<ThemeWeakness> { it.successRatePct }
                    .thenByDescending { it.failed }
                    .thenByDescending { it.attempts }
            )
            .take(topN)
    }

    fun computeAverageAccuracy(analyses: List<GameAnalysisSummaryEntity>): Double? {
        if (analyses.isEmpty()) return null
        return analyses.map { it.userAccuracy }.average().coerceIn(0.0, 100.0)
    }
}
