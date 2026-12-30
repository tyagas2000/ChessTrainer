package com.chesstrainer.app.ui.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesstrainer.app.R
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.training.PuzzleRushCurve
import com.chesstrainer.app.training.RushMode
import com.chesstrainer.app.ui.components.ChessBoardView
import com.chesstrainer.app.ui.theme.AmberWarning
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.ChessGreen
import com.chesstrainer.app.ui.theme.CoralError

@Composable
fun PuzzleRushScreen(
    viewModel: PuzzleRushViewModel,
    boardTheme: BoardTheme,
    fullWidthBoard: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val horizontalPad = if (fullWidthBoard && state.phase == RushPhase.RUNNING) 0.dp else 12.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = horizontalPad, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (state.phase) {
            RushPhase.IDLE -> {
                RushSetupCard(
                    state = state,
                    onSelectMode = viewModel::selectMode,
                    onStart = { viewModel.startRun(state.mode) },
                )
            }

            RushPhase.RUNNING -> {
                // Top HUD
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (fullWidthBoard) 12.dp else 0.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = if (state.mode.durationSeconds != null && state.remainingSeconds <= 15) {
                                CoralError
                            } else {
                                ChessGreen
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        val clockText = if (state.mode.durationSeconds != null) {
                            PuzzleRushCurve.formatClock(state.remainingSeconds)
                        } else {
                            PuzzleRushCurve.formatClock(state.elapsedSeconds)
                        }
                        Text(
                            text = clockText,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (state.mode.durationSeconds != null && state.remainingSeconds <= 15) {
                                CoralError
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                        )
                        Spacer(Modifier.size(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ChessGreen.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = stringResource(R.string.rush_score, state.score),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = ChessGreen,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (i in 0 until state.mode.maxLives) {
                            Icon(
                                imageVector = if (i < state.livesLeft) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null,
                                tint = if (i < state.livesLeft) CoralError else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Side & Rating Band strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (fullWidthBoard) 12.dp else 0.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val sideLabel = stringResource(
                        if (state.playerSide == PieceColor.WHITE) R.string.rush_white_to_move
                        else R.string.rush_black_to_move
                    )
                    val feedback = state.feedbackUiText.asString()
                    Text(
                        text = feedback.ifBlank { sideLabel },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (state.feedbackIsError) CoralError else ChessGreen,
                    )
                    Text(
                        text = stringResource(
                            R.string.rush_streak_rating,
                            state.streak,
                            state.currentPuzzle?.rating ?: state.targetRatingRange.first,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                ChessBoardView(
                    board = state.board,
                    boardVersion = state.boardVersion,
                    flipped = state.playerSide == PieceColor.BLACK,
                    interactive = !state.waitingForOpponent,
                    cornerRadiusDp = if (fullWidthBoard) 0.dp else 10.dp,
                    boardTheme = boardTheme,
                    onMoveSelected = viewModel::onUserMove,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (fullWidthBoard) 12.dp else 0.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    OutlinedButton(onClick = viewModel::stopAndFinish) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(stringResource(R.string.rush_end_run))
                    }
                }
            }

            RushPhase.SUMMARY -> {
                RushSummaryCard(
                    state = state,
                    onAddMissed = viewModel::addMissedToReviewDeck,
                    onRestart = { viewModel.startRun(state.mode) },
                    onBack = viewModel::returnToIdle,
                )
            }
        }
    }
}

@Composable
private fun RushSetupCard(
    state: PuzzleRushUiState,
    onSelectMode: (RushMode) -> Unit,
    onStart: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = AmberWarning)
                Text(
                    text = stringResource(R.string.rush_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            Text(
                text = stringResource(R.string.rush_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (mode in RushMode.entries) {
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(stringResource(mode.labelRes), fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChessGreen.copy(alpha = 0.22f),
                            selectedLabelColor = ChessGreen,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                RecordChip(label = stringResource(R.string.rush_mode_3m_short), value = state.best3m)
                RecordChip(label = stringResource(R.string.rush_mode_5m_short), value = state.best5m)
                RecordChip(label = stringResource(R.string.rush_mode_survival), value = state.bestSurvival)
            }

            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(
                    stringResource(R.string.rush_start_mode, stringResource(state.mode.labelRes)),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun RecordChip(label: String, value: Int) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "$value",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = AmberWarning,
            )
        }
    }
}

@Composable
private fun RushSummaryCard(
    state: PuzzleRushUiState,
    onAddMissed: () -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(if (state.newRecord) R.string.rush_new_record else R.string.rush_complete),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (state.newRecord) AmberWarning else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${state.score}",
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = ChessGreen,
            )
            Text(
                text = stringResource(
                    R.string.rush_summary_meta,
                    stringResource(state.mode.labelRes),
                    state.bestStreakInRun,
                    state.bestForMode(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (state.missedItems.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onAddMissed,
                    enabled = !state.missedAddedToDeck,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (state.missedAddedToDeck) {
                            stringResource(R.string.rush_missed_added, state.missedItems.size)
                        } else {
                            stringResource(R.string.rush_add_missed, state.missedItems.size)
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.rush_modes))
                }
                Button(
                    onClick = onRestart,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(stringResource(R.string.rush_play_again))
                }
            }
        }
    }
}
