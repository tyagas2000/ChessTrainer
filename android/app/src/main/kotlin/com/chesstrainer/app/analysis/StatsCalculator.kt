package com.chesstrainer.app.analysis

import androidx.annotation.StringRes
import com.chesstrainer.app.R
import com.chesstrainer.app.data.user.GameAnalysisSummaryEntity
import com.chesstrainer.app.data.user.PuzzleAttemptEntity
import com.chesstrainer.app.ui.i18n.UiText

data class ThemeWeakness(
    val themeKey: String,
    @param:StringRes val labelRes: Int?,
    val fallbackLabel: String,
    val attempts: Int,
    val solved: Int,
    val successRatePct: Double,
) {
    val failed: Int get() = attempts - solved
    val labelUiText: UiText
        get() = labelRes?.let { UiText.StringResource(it) } ?: UiText.DynamicString(fallbackLabel)
}

object StatsCalculator {
    private val THEME_LABEL_RES: Map<String, Int> = mapOf(
        "fork" to R.string.theme_fork,
        "pin" to R.string.theme_pin,
        "mateIn1" to R.string.theme_mate_in_1,
        "mateIn2" to R.string.theme_mate_in_2,
        "mateIn3" to R.string.theme_mate_in_3,
        "mate" to R.string.theme_mate,
        "endgame" to R.string.theme_endgame,
        "sacrifice" to R.string.theme_sacrifice,
        "skewer" to R.string.theme_skewer,
        "discoveredAttack" to R.string.theme_discovered_attack,
        "backRankMate" to R.string.theme_back_rank_mate,
        "deflection" to R.string.theme_deflection,
        "hangingPiece" to R.string.theme_hanging_piece,
        "middlegame" to R.string.theme_middlegame,
        "opening" to R.string.theme_opening,
        "short" to R.string.theme_short,
        "long" to R.string.theme_long,
        "advantage" to R.string.theme_advantage,
        "crushing" to R.string.theme_crushing,
    )

    @StringRes
    fun themeLabelRes(key: String): Int? = THEME_LABEL_RES[key]

    fun labelForTheme(key: String): String =
        key.replaceFirstChar { it.uppercaseChar() }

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
                    labelRes = themeLabelRes(key),
                    fallbackLabel = labelForTheme(key),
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
