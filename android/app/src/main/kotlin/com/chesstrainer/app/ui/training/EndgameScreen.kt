package com.chesstrainer.app.ui.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.chesstrainer.app.training.DrillOutcome
import com.chesstrainer.app.training.EndgameCatalog
import com.chesstrainer.app.training.EndgameCategory
import com.chesstrainer.app.training.EndgameGoal
import com.chesstrainer.app.ui.components.ChessBoardView
import com.chesstrainer.app.ui.theme.AmberWarning
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.ChessGreen
import com.chesstrainer.app.ui.theme.CoralError

@Composable
fun EndgameScreen(
    viewModel: EndgameViewModel,
    boardTheme: BoardTheme,
    fullWidthBoard: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val drill = state.activeDrill

    if (drill != null) {
        val hPad = if (fullWidthBoard) 0.dp else 12.dp
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (fullWidthBoard) 8.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = viewModel::closeDrill) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Listeye dön")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = drill.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    val extra = if (drill.goal == EndgameGoal.DRAW) {
                        " · ${state.fullMovesPlayed}/${drill.drawHoldFullMoves} hamle"
                    } else ""
                    Text(
                        text = "${drill.category.label} · ${drill.goal.label}$extra",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (drill.goal == EndgameGoal.WIN) ChessGreen else AmberWarning,
                    )
                }
                IconButton(onClick = viewModel::toggleHint) {
                    Icon(
                        Icons.Filled.Lightbulb,
                        contentDescription = "Teori ipucu",
                        tint = if (state.showHint) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.showHint) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (fullWidthBoard) 12.dp else 0.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = AmberWarning.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = drill.hint,
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            ChessBoardView(
                board = state.board,
                boardVersion = state.boardVersion,
                flipped = drill.playerSide == PieceColor.BLACK,
                interactive = !state.isEngineThinking && state.outcome == DrillOutcome.ONGOING,
                cornerRadiusDp = if (fullWidthBoard) 0.dp else 10.dp,
                boardTheme = boardTheme,
                onMoveSelected = viewModel::onUserMove,
            )

            Text(
                text = state.statusMessage,
                modifier = Modifier.padding(horizontal = if (fullWidthBoard) 12.dp else 0.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = when (state.outcome) {
                    DrillOutcome.COMPLETED -> ChessGreen
                    DrillOutcome.FAILED -> CoralError
                    DrillOutcome.ONGOING -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (fullWidthBoard) 12.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = viewModel::undoTurn,
                    modifier = Modifier.weight(1f),
                    enabled = !state.isEngineThinking,
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Geri Al")
                }
                Button(
                    onClick = viewModel::resetDrill,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = ChessGreen),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Sıfırla")
                }
            }
        }
        return
    }

    // Catalog list view
    val total = EndgameCatalog.DRILLS.size
    val completed = state.completedIds.size
    val progress = if (total > 0) completed.toFloat() / total.toFloat() else 0f
    val filtered = state.selectedCategory?.let { cat ->
        EndgameCatalog.DRILLS.filter { it.category == cat }
    } ?: EndgameCatalog.DRILLS

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Oyunsonu Atölyesi",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "$completed / $total",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = ChessGreen,
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = ChessGreen,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = state.selectedCategory == null,
                onClick = { viewModel.selectCategory(null) },
                label = { Text("Tümü", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ChessGreen.copy(alpha = 0.22f),
                    selectedLabelColor = ChessGreen,
                ),
            )
            for (cat in EndgameCategory.entries) {
                FilterChip(
                    selected = state.selectedCategory == cat,
                    onClick = { viewModel.selectCategory(cat) },
                    label = { Text(cat.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChessGreen.copy(alpha = 0.22f),
                        selectedLabelColor = ChessGreen,
                    ),
                )
            }
        }

        for (item in filtered) {
            val done = item.id in state.completedIds
            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = { viewModel.startDrill(item) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (done) ChessGreen.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "${item.category.label} · Hedef: ${item.goal.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.goal == EndgameGoal.WIN) ChessGreen else AmberWarning,
                        )
                    }
                    if (done) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "Tamamlandı",
                            tint = ChessGreen,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
