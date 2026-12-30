package com.chesstrainer.app.ui.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                val label = if (tab == RepertoireTab.STUDY && state.dueCount > 0) {
                    "${tab.label} (${state.dueCount})"
                } else {
                    tab.label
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
            RepertoireTab.STUDY -> RepertoireStudySection(state, viewModel, boardTheme, studyFullWidth)
            RepertoireTab.LINES -> RepertoireLinesSection(state, viewModel)
            RepertoireTab.ADD -> RepertoireAddSection(state, viewModel, boardTheme)
        }
    }
}

@Composable
private fun RepertoireStudySection(
    state: RepertoireUiState,
    viewModel: RepertoireViewModel,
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
                    text = "Açılış Repertuvarın Boş",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Tek dokunuşla 9 temel popüler açılış hattını ekleyip SM-2 aralıklı tekrarla çalışmaya başla.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = viewModel::addAllStarters,
                        colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
                    ) {
                        Text("Hazır Paketleri Ekle")
                    }
                    OutlinedButton(onClick = { viewModel.selectTab(RepertoireTab.ADD) }) {
                        Text("Kendi Hattını Ekle")
                    }
                }
            }
        }
        return
    }

    val sideText = if (state.studyPlayerSide == PieceColor.WHITE) "Beyaz" else "Siyah"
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
                text = "$sideText · Hamle ${state.studyMoveIndex}/${state.studyMoves.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.studyFeedback.isNotBlank()) {
            Text(
                text = if (state.studyCompleted) "✓" else "",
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

    if (state.studyFeedback.isNotBlank()) {
        Text(
            text = state.studyFeedback,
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
            Text("Baştan")
        }
        Button(
            onClick = viewModel::loadNextDueLine,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(4.dp))
            Text("Sonraki Hat")
        }
    }
}

@Composable
private fun RepertoireLinesSection(
    state: RepertoireUiState,
    viewModel: RepertoireViewModel,
) {
    if (state.lines.isNotEmpty()) {
        val now = System.currentTimeMillis()
        Text(
            text = "Kayıtlı Hatlar (${state.lines.size})",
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
                                        text = "Vadesi geldi",
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberWarning,
                                    )
                                }
                            }
                        }
                        val sideLabel = if (line.side == "BLACK") "Siyah" else "Beyaz"
                        Text(
                            text = "${line.eco} · $sideLabel · Aralık: ${line.intervalDays}g",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { viewModel.startLine(line, switchToStudy = true) }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Çalış", tint = ChessGreen)
                    }
                    IconButton(onClick = { viewModel.deleteLine(line) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
            text = "Hazır Başlangıç Paketleri",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
        OutlinedButton(onClick = viewModel::addAllStarters) {
            Text("Tümünü Ekle", fontSize = 12.sp)
        }
    }

    for (preset in RepertoirePresets.STARTERS) {
        val alreadyAdded = state.lines.any {
            it.name == preset.name && it.side == preset.side && it.uciMoves == preset.uciMoves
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
                        text = "${preset.eco} · ${preset.name}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = "${if (preset.side == "BLACK") "Siyah" else "Beyaz"} — ${preset.description}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (alreadyAdded) {
                    Text("Eklendi", style = MaterialTheme.typography.labelSmall, color = ChessGreen)
                } else {
                    IconButton(onClick = { viewModel.addStarterPack(preset) }) {
                        Icon(Icons.Filled.Add, contentDescription = "Ekle", tint = ChessGreen)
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
                label = { Text("ECO veya açılış adı ara (ör. C50, Sicilian)") },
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
                label = { Text("Hat adı") },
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
                    label = { Text("ECO") },
                    modifier = Modifier.weight(0.45f),
                    singleLine = true,
                )
                FilterChip(
                    selected = state.draftSide == PieceColor.WHITE,
                    onClick = { viewModel.updateDraftSide(PieceColor.WHITE) },
                    label = { Text("Beyaz") },
                )
                FilterChip(
                    selected = state.draftSide == PieceColor.BLACK,
                    onClick = { viewModel.updateDraftSide(PieceColor.BLACK) },
                    label = { Text("Siyah") },
                )
            }

            OutlinedTextField(
                value = state.draftText,
                onValueChange = viewModel::updateDraftText,
                label = { Text("PGN veya UCI hamleler") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
            )

            Text(
                text = "Veya tahtada oynayarak kaydet:",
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
                OutlinedButton(onClick = viewModel::undoRecordMove) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Geri")
                }
                OutlinedButton(onClick = viewModel::resetRecordBoard) {
                    Text("Temizle")
                }
                Button(
                    onClick = viewModel::saveCustomLine,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
                ) {
                    Text("Hattı Kaydet")
                }
            }

            if (state.addMessage.isNotBlank()) {
                Text(
                    text = state.addMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.addIsError) CoralError else ChessGreen,
                )
            }
        }
    }
}
