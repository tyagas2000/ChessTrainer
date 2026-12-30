package com.chesstrainer.app.ui.training

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chesstrainer.app.R
import com.chesstrainer.app.ui.puzzle.PuzzleMode
import com.chesstrainer.app.ui.puzzle.PuzzleScreen
import com.chesstrainer.app.ui.puzzle.PuzzleViewModel
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.ChessGreen

enum class TrainingSubMode(@param:StringRes val labelRes: Int) {
    PUZZLE(R.string.hub_puzzles),
    RUSH(R.string.hub_rush),
    REPERTOIRE(R.string.hub_openings),
    ENDGAME(R.string.hub_endgames),
    VISION(R.string.hub_vision),
    REVIEW(R.string.hub_review),
}

@Composable
fun TrainingHubScreen(
    activeSubMode: TrainingSubMode,
    onSelectSubMode: (TrainingSubMode) -> Unit,
    puzzleViewModel: PuzzleViewModel,
    rushViewModel: PuzzleRushViewModel,
    repertoireViewModel: RepertoireViewModel,
    endgameViewModel: EndgameViewModel,
    visionViewModel: VisionViewModel,
    fullWidthBoard: Boolean,
    boardTheme: BoardTheme,
    onToggleFullWidth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val puzzleState by puzzleViewModel.uiState.collectAsStateWithLifecycle()
    val repState by repertoireViewModel.state.collectAsState()

    // Keep PuzzleViewModel mode synced with Hub sub-mode
    LaunchedEffect(activeSubMode) {
        when (activeSubMode) {
            TrainingSubMode.PUZZLE -> puzzleViewModel.setMode(PuzzleMode.PUZZLES)
            TrainingSubMode.REVIEW -> puzzleViewModel.setMode(PuzzleMode.REVIEW_DECK)
            else -> Unit
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Single-line compact horizontally scrollable mode strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (mode in TrainingSubMode.entries) {
                val badge = when (mode) {
                    TrainingSubMode.REVIEW -> if (puzzleState.dueReviewCount > 0) " (${puzzleState.dueReviewCount})" else ""
                    TrainingSubMode.REPERTOIRE -> if (repState.dueCount > 0) " (${repState.dueCount})" else ""
                    else -> ""
                }
                val selected = activeSubMode == mode
                val modeLabel = stringResource(mode.labelRes)
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSubMode(mode) },
                    label = {
                        Text(
                            text = "$modeLabel$badge",
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChessGreen.copy(alpha = 0.22f),
                        selectedLabelColor = ChessGreen,
                    ),
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)

        Box(modifier = Modifier.weight(1f)) {
            when (activeSubMode) {
                TrainingSubMode.PUZZLE,
                TrainingSubMode.REVIEW,
                -> PuzzleScreen(
                    viewModel = puzzleViewModel,
                    fullWidthBoard = fullWidthBoard,
                    boardTheme = boardTheme,
                    onToggleFullWidth = onToggleFullWidth,
                    embeddedInHub = true,
                )

                TrainingSubMode.RUSH -> PuzzleRushScreen(
                    viewModel = rushViewModel,
                    boardTheme = boardTheme,
                    fullWidthBoard = fullWidthBoard,
                )

                TrainingSubMode.REPERTOIRE -> RepertoireScreen(
                    viewModel = repertoireViewModel,
                    boardTheme = boardTheme,
                    fullWidthBoard = fullWidthBoard,
                )

                TrainingSubMode.ENDGAME -> EndgameScreen(
                    viewModel = endgameViewModel,
                    boardTheme = boardTheme,
                    fullWidthBoard = fullWidthBoard,
                )

                TrainingSubMode.VISION -> VisionScreen(
                    viewModel = visionViewModel,
                    boardTheme = boardTheme,
                    fullWidthBoard = fullWidthBoard,
                )
            }
        }
    }
}
