package com.chesstrainer.app.ui.puzzle

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chesstrainer.app.R
import com.chesstrainer.app.ui.components.ChessBoardView
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.CoralError
import com.chesstrainer.app.ui.theme.EmeraldPrimary

@Composable
fun PuzzleScreen(
    viewModel: PuzzleViewModel,
    fullWidthBoard: Boolean = false,
    boardTheme: BoardTheme = BoardTheme.CHESS_GREEN,
    onToggleFullWidth: () -> Unit = {},
    embeddedInHub: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var blindfold by rememberSaveable { mutableStateOf(false) }
    val boardSidePad = if (fullWidthBoard) 0.dp else 12.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Mode toggle (hidden when embedded inside TrainingHubScreen) + blindfold + full-width toggles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!embeddedInHub) {
                FilterChip(
                    selected = state.mode == PuzzleMode.PUZZLES,
                    onClick = { viewModel.setMode(PuzzleMode.PUZZLES) },
                    label = { Text(stringResource(R.string.puzzle_mode_puzzles)) },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = state.mode == PuzzleMode.REVIEW_DECK,
                    onClick = { viewModel.setMode(PuzzleMode.REVIEW_DECK) },
                    label = { Text(stringResource(R.string.puzzle_mode_review_count, state.dueReviewCount)) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                Text(
                    text = stringResource(
                        if (state.mode == PuzzleMode.REVIEW_DECK) R.string.puzzle_hub_title_review
                        else R.string.puzzle_hub_title_puzzles
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            }
            IconButton(onClick = { blindfold = !blindfold }) {
                Icon(
                    imageVector = if (blindfold) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = stringResource(
                        if (blindfold) R.string.common_blindfold_disable else R.string.common_blindfold_enable
                    ),
                    tint = if (blindfold) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onToggleFullWidth) {
                Icon(
                    imageVector = if (fullWidthBoard) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                    contentDescription = stringResource(
                        if (fullWidthBoard) R.string.common_compact_board else R.string.common_full_width_board
                    ),
                )
            }
        }

        // User stats row
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatItem(stringResource(R.string.puzzle_stat_rating), state.userRating.toString(), state.lastRatingDelta)
                StatItem(stringResource(R.string.puzzle_stat_streak), "${state.streak}", null)
                StatItem(stringResource(R.string.puzzle_stat_solved), "${state.solvedCount}", null)
                if (state.mode == PuzzleMode.REVIEW_DECK) {
                    StatItem(stringResource(R.string.puzzle_stat_due), "${state.dueReviewCount}", null)
                } else {
                    state.currentPuzzle?.let {
                        StatItem(stringResource(R.string.puzzle_stat_puzzle), "${it.rating}", null)
                    }
                }
            }
        }

        if (state.mode == PuzzleMode.PUZZLES) {
            // Rating range chips
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PuzzleRatingRange.entries.forEach { range ->
                    FilterChip(
                        selected = state.ratingRange == range,
                        onClick = { viewModel.selectRatingRange(range) },
                        label = {
                            Text(range.labelRes?.let { stringResource(it) } ?: range.fallbackLabel)
                        },
                    )
                }
            }

            // Theme chips
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PUZZLE_THEMES.forEach { theme ->
                    FilterChip(
                        selected = state.selectedTheme == theme.key,
                        onClick = { viewModel.selectTheme(theme.key) },
                        label = { Text(stringResource(theme.labelRes)) },
                    )
                }
            }
        }

        // Board
        if (state.loading) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(300.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.puzzle_loading))
                }
            }
        } else {
            ChessBoardView(
                board = viewModel.board,
                boardVersion = state.boardVersion,
                flipped = state.flipped,
                interactive = state.feedback == PuzzleFeedback.YOUR_TURN,
                hintSquare = state.hintSquare,
                cornerRadiusDp = if (fullWidthBoard) 0.dp else 10.dp,
                boardTheme = boardTheme,
                blindfold = blindfold,
                modifier = Modifier.padding(horizontal = boardSidePad),
                onMoveSelected = viewModel::onUserMove,
            )
        }

        // Feedback card
        val feedbackColor = when (state.feedback) {
            PuzzleFeedback.SOLVED -> EmeraldPrimary.copy(alpha = 0.18f)
            PuzzleFeedback.WRONG -> CoralError.copy(alpha = 0.18f)
            else -> MaterialTheme.colorScheme.surface
        }
        Surface(
            color = feedbackColor,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = state.statusUiText.asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (state.feedback == PuzzleFeedback.SOLVED) FontWeight.Bold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                state.currentPuzzle?.let { p ->
                    Text(
                        text = "#${p.id} • ${p.themes}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.currentReviewCard?.let { c ->
                    val srcLabel = stringResource(
                        if (c.sourceType == "GAME_MISTAKE") R.string.puzzle_source_mistake
                        else R.string.puzzle_stat_puzzle
                    )
                    Text(
                        text = stringResource(R.string.puzzle_review_meta, srcLabel, c.label, c.repetitions),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.feedback == PuzzleFeedback.WRONG) {
                OutlinedButton(
                    onClick = viewModel::retryMove,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.common_retry),
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            } else {
                OutlinedButton(
                    onClick = viewModel::showHint,
                    enabled = state.feedback == PuzzleFeedback.YOUR_TURN,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.common_hint),
                        fontSize = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            OutlinedButton(
                onClick = viewModel::showSolution,
                enabled = state.feedback == PuzzleFeedback.YOUR_TURN || state.feedback == PuzzleFeedback.WRONG,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
            ) {
                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.common_solution),
                    fontSize = 13.sp,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Button(
                onClick = viewModel::loadNextItem,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
            ) {
                Text(
                    text = stringResource(R.string.common_next),
                    fontSize = 13.sp,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StatItem(label: String, value: String, delta: Int?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (delta != null && delta != 0) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (delta > 0) "+$delta" else "$delta",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (delta > 0) EmeraldPrimary else CoralError,
                )
            }
        }
    }
}
