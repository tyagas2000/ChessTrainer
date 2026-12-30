package com.chesstrainer.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chesstrainer.app.R
import com.chesstrainer.app.analysis.GameReviewMath
import com.chesstrainer.app.data.user.GameAnalysisSummaryEntity
import com.chesstrainer.app.ui.theme.AmberWarning
import com.chesstrainer.app.ui.theme.ChessGreen
import com.chesstrainer.app.ui.theme.CoralError
import java.util.Locale

@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    onPracticeTheme: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.stats_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )

        // Overview grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatCard(
                label = stringResource(R.string.stats_puzzle_elo),
                value = state.puzzleRating.toString(),
                sub = stringResource(R.string.stats_best_streak, state.bestStreak),
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.stats_puzzles_solved),
                value = state.solvedCount.toString(),
                sub = stringResource(R.string.stats_failed, state.failedCount),
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatCard(
                label = stringResource(R.string.stats_avg_accuracy),
                value = state.averageAccuracy?.let { GameReviewMath.formatAccuracy(it) } ?: "—",
                sub = stringResource(R.string.stats_reviews_count, state.recentAnalyses.size),
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.stats_saved_games),
                value = state.savedGamesCount.toString(),
                sub = stringResource(R.string.stats_due_cards, state.dueReviewCount),
                modifier = Modifier.weight(1f),
            )
        }

        // Weak tactical themes
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.stats_weak_themes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (state.weakThemes.isEmpty()) {
                    Text(
                        text = stringResource(R.string.stats_weak_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.weakThemes.forEach { weak ->
                        val barColor = when {
                            weak.successRatePct < 45.0 -> CoralError
                            weak.successRatePct < 70.0 -> AmberWarning
                            else -> ChessGreen
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = weak.labelUiText.asString(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.stats_theme_progress,
                                                weak.solved,
                                                weak.attempts,
                                                String.format(Locale.US, "%.0f%%", weak.successRatePct),
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Button(onClick = { onPracticeTheme(weak.themeKey) }) {
                                        Text(stringResource(R.string.stats_practice_theme))
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { (weak.successRatePct / 100.0).toFloat().coerceIn(0f, 1f) },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Accuracy trend chart
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.stats_accuracy_trend),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (state.recentAnalyses.isEmpty()) {
                    Text(
                        text = stringResource(R.string.stats_trend_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val chronological = state.recentAnalyses.reversed()
                    AccuracyTrendChart(analyses = chronological)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.stats_oldest_count, chronological.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(
                                R.string.stats_latest_value,
                                GameReviewMath.formatAccuracy(chronological.last().userAccuracy),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ChessGreen,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AccuracyTrendChart(analyses: List<GameAnalysisSummaryEntity>) {
    val gridColor = MaterialTheme.colorScheme.outline
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
    ) {
        val w = size.width
        val h = size.height
        val padY = 10f
        val plotH = (h - padY * 2).coerceAtLeast(1f)

        // Horizontal reference lines (100%, 50%, 0%)
        listOf(0f, 0.5f, 1f).forEach { frac ->
            val y = padY + plotH * frac
            drawLine(
                color = gridColor.copy(alpha = 0.55f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f,
            )
        }

        val count = analyses.size
        val pts = analyses.mapIndexed { idx, a ->
            val x = if (count == 1) w / 2f else (idx.toFloat() / (count - 1)) * w
            val frac = (a.userAccuracy.toFloat() / 100f).coerceIn(0f, 1f)
            val y = padY + plotH * (1f - frac)
            Offset(x, y)
        }

        if (pts.size >= 2) {
            val linePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 1 until pts.size) {
                    lineTo(pts[i].x, pts[i].y)
                }
            }
            drawPath(
                path = linePath,
                color = ChessGreen,
                style = Stroke(width = 3.2f, cap = StrokeCap.Round),
            )
        }

        pts.forEach { p ->
            drawCircle(color = ChessGreen, radius = 5.5f, center = p)
            drawCircle(color = Color.White, radius = 2.4f, center = p)
        }
    }
}
