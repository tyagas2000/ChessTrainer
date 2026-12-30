package com.chesstrainer.app.ui.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesstrainer.app.R
import com.chesstrainer.app.training.VisionPerspective
import com.chesstrainer.app.training.VisionScoring
import com.chesstrainer.app.ui.components.ChessBoardView
import com.chesstrainer.app.ui.theme.AmberWarning
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.ChessGreen
import com.chesstrainer.app.ui.theme.CoralError

@Composable
fun VisionScreen(
    viewModel: VisionViewModel,
    boardTheme: BoardTheme,
    fullWidthBoard: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val horizontalPad = if (fullWidthBoard && state.phase == VisionPhase.RUNNING) 0.dp else 12.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = horizontalPad, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (state.phase) {
            VisionPhase.IDLE -> {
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
                            Icon(Icons.Filled.GridView, contentDescription = null, tint = ChessGreen)
                            Text(
                                text = stringResource(R.string.vision_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                        Text(
                            text = stringResource(R.string.vision_intro, VisionScoring.DEFAULT_DURATION_SECONDS),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (p in VisionPerspective.entries) {
                                FilterChip(
                                    selected = state.perspective == p,
                                    onClick = { viewModel.selectPerspective(p) },
                                    label = { Text(stringResource(p.labelRes), fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChessGreen.copy(alpha = 0.22f),
                                        selectedLabelColor = ChessGreen,
                                    ),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(stringResource(R.string.vision_personal_best), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${state.bestScore}",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = AmberWarning,
                                )
                            }
                        }
                        Button(
                            onClick = viewModel::startRun,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
                        ) {
                            Text(stringResource(R.string.vision_start_30), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            VisionPhase.RUNNING -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (fullWidthBoard) 12.dp else 0.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Timer,
                            contentDescription = null,
                            tint = if (state.remainingSeconds <= 8) CoralError else ChessGreen,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.vision_seconds_short, state.remainingSeconds),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (state.remainingSeconds <= 8) CoralError else MaterialTheme.colorScheme.onBackground,
                        )
                    }

                    Text(
                        text = "✓ ${state.correctCount}   ✗ ${state.wrongCount}   (${state.accuracyLabel})",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    ChessBoardView(
                        board = state.board,
                        boardVersion = 0,
                        flipped = state.flipped,
                        interactive = false,
                        blindfold = true,
                        showCoordinates = false,
                        flashSquare = state.flashSquare,
                        cornerRadiusDp = if (fullWidthBoard) 0.dp else 10.dp,
                        boardTheme = boardTheme,
                        onSquareTapped = viewModel::onSquareTapped,
                        onMoveSelected = {},
                    )
                    // Bold translucent target square overlay in the center
                    Surface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                    ) {
                        Text(
                            text = state.targetLabel.uppercase(),
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            ),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (fullWidthBoard) 12.dp else 0.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(if (state.flipped) R.string.vision_view_black else R.string.vision_view_white),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = viewModel::stopAndFinish) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(stringResource(R.string.common_finish))
                    }
                }
            }

            VisionPhase.SUMMARY -> {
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
                            text = stringResource(if (state.newRecord) R.string.vision_new_record else R.string.vision_time_up),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (state.newRecord) AmberWarning else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${state.correctCount}",
                            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = ChessGreen,
                        )
                        Text(
                            text = stringResource(
                                R.string.vision_summary_meta,
                                state.accuracyLabel,
                                state.wrongCount,
                                state.bestScore,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(onClick = viewModel::returnToIdle, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.common_back))
                            }
                            Button(
                                onClick = viewModel::startRun,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(4.dp))
                                Text(stringResource(R.string.common_retry))
                            }
                        }
                    }
                }
            }
        }
    }
}
