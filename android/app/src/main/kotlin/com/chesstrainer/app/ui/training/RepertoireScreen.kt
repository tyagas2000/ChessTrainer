package com.chesstrainer.app.ui.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.chesstrainer.app.training.RepertoirePresets
import com.chesstrainer.app.ui.components.ChessBoardView
import com.chesstrainer.app.ui.theme.AmberWarning
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.ChessGreen
import com.chesstrainer.app.ui.theme.CoralError

@Composable
fun RepertoireScreen(
    viewModel: RepertoireViewModel,
    boardTheme: BoardTheme,
    fullWidthBoard: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val studyFullWidth = fullWidthBoard && state.activeTab == RepertoireTab.STUDY && state.activeLine != null
    val hPad = if (studyFullWidth) 0.dp else 12.dp

    val starterNames = RepertoirePresets.STARTERS.associate { it.id to stringResource(it.nameRes) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPad, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Sub-tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (studyFullWidth) 12.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (tab in RepertoireTab.entries) {
                val baseLabel = stringResource(tab.labelRes)
                val label = if (tab == RepertoireTab.STUDY && state.dueCount > 0) {
                    "$baseLabel (${state.dueCount})"
                } else {
                    baseLabel
                }
                FilterChip(
                    selected = state.activeTab == tab,
                    onClick = { viewModel.selectTab(tab) },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChessGreen.copy(alpha = 0.22f),
                        selectedLabelColor = ChessGreen,
                    ),
                )
            }
        }

        when (state.activeTab) {
            RepertoireTab.STUDY -> RepertoireStudySection(state, viewModel, starterNames, boardTheme, studyFullWidth)
            RepertoireTab.LINES -> RepertoireLinesSection(state, viewModel, starterNames)
            RepertoireTab.ADD -> RepertoireAddSection(state, viewModel, boardTheme)
        }
    }
}

@Composable
private fun RepertoireStudySection(
    state: RepertoireUiState,
    viewModel: RepertoireViewModel,
    starterNames: Map<String, String>,
    boardTheme: BoardTheme,
    fullWidth: Boolean,
) {
    val line = state.activeLine
    if (line == null) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.rep_empty_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = stringResource(R.string.rep_empty_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.addAllStarters(starterNames) },
                        colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
                    ) {
                        Text(stringResource(R.string.rep_add_starters))
                    }
                    OutlinedButton(onClick = { viewModel.selectTab(RepertoireTab.ADD) }) {
                        Text(stringResource(R.string.rep_add_custom))
                    }
                }
            }
        }
        return
    }

    val sideText = stringResource(
        if (state.studyPlayerSide == PieceColor.WHITE) R.string.common_white else R.string.common_black
    )
    val feedbackText = state.studyFeedbackUiText.asString()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (fullWidth) 12.dp else 0.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = listOf(line.eco, line.name).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                text = stringResource(R.string.rep_move_progress, sideText, state.studyMoveIndex, state.studyMoves.size),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (feedbackText.isNotBlank() && state.studyCompleted) {
            Text(
                text = "✓",
                color = ChessGreen,
                fontWeight = FontWeight.Bold,
            )
        }
    }

    ChessBoardView(
        board = state.studyBoard,
        boardVersion = state.studyBoardVersion,
        flipped = state.studyPlayerSide == PieceColor.BLACK,
        interactive = !state.studyCompleted && !state.studyWaitingOpponent,
        arrows = listOfNotNull(state.studyHintArrow),
        cornerRadiusDp = if (fullWidth) 0.dp else 10.dp,
        boardTheme = boardTheme,
        onMoveSelected = viewModel::onStudyMove,
    )

    if (feedbackText.isNotBlank()) {
        Text(
            text = feedbackText,
            modifier = Modifier.padding(horizontal = if (fullWidth) 12.dp else 0.dp),
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (state.studyFeedbackIsError) CoralError else ChessGreen,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (fullWidth) 12.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = { viewModel.startLine(line, switchToStudy = true) },
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            Text(stringResource(R.string.rep_restart))
        }
        Button(
            onClick = viewModel::loadNextDueLine,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            Text(stringResource(R.string.rep_next_line))
        }
    }
}

@Composable
private fun RepertoireLinesSection(
    state: RepertoireUiState,
    viewModel: RepertoireViewModel,
    starterNames: Map<String, String>,
) {
    if (state.lines.isNotEmpty()) {
        val now = System.currentTimeMillis()
        Text(
            text = stringResource(R.string.rep_saved_lines, state.lines.size),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
        for (line in state.lines) {
            val isDue = line.nextReviewEpochMs <= now
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = line.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            )
                            if (isDue) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = AmberWarning.copy(alpha = 0.22f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.rep_due_badge),
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberWarning,
                                    )
                                }
                            }
                        }
                        val sideLabel = stringResource(
                            if (line.side == "BLACK") R.string.common_black else R.string.common_white
                        )
                        Text(
                            text = stringResource(R.string.rep_line_meta, line.eco, sideLabel, line.intervalDays),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { viewModel.startLine(line, switchToStudy = true) }) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.rep_tab_study),
                            tint = ChessGreen,
                        )
                    }
                    IconButton(onClick = { viewModel.deleteLine(line) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.common_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.rep_starters_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
        OutlinedButton(onClick = { viewModel.addAllStarters(starterNames) }) {
            Text(stringResource(R.string.rep_add_all), fontSize = 12.sp)
        }
    }

    for (preset in RepertoirePresets.STARTERS) {
        val localizedName = starterNames[preset.id] ?: stringResource(preset.nameRes)
        val alreadyAdded = state.lines.any {
            it.side == preset.side && it.uciMoves == preset.uciMoves
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${preset.eco} · $localizedName",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    val sideText = stringResource(
                        if (preset.side == "BLACK") R.string.common_black else R.string.common_white
                    )
                    Text(
                        text = "$sideText — ${stringResource(preset.descriptionRes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (alreadyAdded) {
                    Text(stringResource(R.string.common_added), style = MaterialTheme.typography.labelSmall, color = ChessGreen)
                } else {
                    IconButton(onClick = { viewModel.addStarterPack(preset, localizedName) }) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.common_add),
                            tint = ChessGreen,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepertoireAddSection(
    state: RepertoireUiState,
    viewModel: RepertoireViewModel,
    boardTheme: BoardTheme,
) {
    val addMsg = state.addMessageUiText.asString()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.ecoQuery,
                onValueChange = viewModel::updateEcoQuery,
                label = { Text(stringResource(R.string.rep_search_eco)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            for (op in state.ecoResults.take(6)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.applyOpeningSelection(op) },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            text = "${op.eco} · ${op.name}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = op.pgn,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.draftName,
                onValueChange = viewModel::updateDraftName,
                label = { Text(stringResource(R.string.rep_line_name)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = state.draftEco,
                    onValueChange = viewModel::updateDraftEco,
                    label = { Text(stringResource(R.string.rep_eco_label)) },
                    modifier = Modifier.weight(0.45f),
                    singleLine = true,
                )
                FilterChip(
                    selected = state.draftSide == PieceColor.WHITE,
                    onClick = { viewModel.updateDraftSide(PieceColor.WHITE) },
                    label = { Text(stringResource(R.string.common_white)) },
                )
                FilterChip(
                    selected = state.draftSide == PieceColor.BLACK,
                    onClick = { viewModel.updateDraftSide(PieceColor.BLACK) },
                    label = { Text(stringResource(R.string.common_black)) },
                )
            }

            OutlinedTextField(
                value = state.draftText,
                onValueChange = viewModel::updateDraftText,
                label = { Text(stringResource(R.string.rep_pgn_uci_label)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
            )

            Text(
                text = stringResource(R.string.rep_record_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ChessBoardView(
                board = state.recordBoard,
                boardVersion = state.recordBoardVersion,
                flipped = state.draftSide == PieceColor.BLACK,
                interactive = true,
                boardTheme = boardTheme,
                onMoveSelected = viewModel::onRecordBoardMove,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = viewModel::undoRecordMove,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(stringResource(R.string.common_back), maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = viewModel::resetRecordBoard,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.common_clear), maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
                Button(
                    onClick = viewModel::saveCustomLine,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
                ) {
                    Text(stringResource(R.string.rep_save_line), maxLines = 1, softWrap = false, fontSize = 13.sp)
                }
            }

            if (addMsg.isNotBlank()) {
                Text(
                    text = addMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.addIsError) CoralError else ChessGreen,
                )
            }
        }
    }
}
