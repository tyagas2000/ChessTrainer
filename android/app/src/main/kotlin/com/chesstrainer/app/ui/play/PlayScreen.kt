package com.chesstrainer.app.ui.play

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chesstrainer.app.chess.ClockFormatter
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.chess.TimeControl
import com.chesstrainer.app.chess.TimeControlPresets
import com.chesstrainer.app.engine.EnginePlayStyle
import com.chesstrainer.app.ui.components.BoardArrow
import com.chesstrainer.app.ui.components.ChessBoardView
import com.chesstrainer.app.ui.components.EvalBarView
import com.chesstrainer.app.ui.theme.AmberWarning
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.ChessGreen
import com.chesstrainer.app.ui.theme.CoralError

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayScreen(
    viewModel: PlayViewModel,
    fullWidthBoard: Boolean = false,
    boardTheme: BoardTheme = BoardTheme.CHESS_GREEN,
    onToggleFullWidth: () -> Unit = {},
    onAnalyzeGame: (String) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val effectiveFullWidth = fullWidthBoard || state.fullWidthBoard
    val boardSidePad = if (effectiveFullWidth) 0.dp else 12.dp

    val selectedEngine = state.engines.firstOrNull { it.id == state.selectedEngineId }
    val engineDisplay = buildString {
        append(selectedEngine?.displayName ?: "tyagas")
        if (selectedEngine?.supportsEloLimit == true && state.selectedElo != null) {
            append(" (${state.selectedElo})")
        }
        if (selectedEngine?.supportsPlayStyle == true && state.playStyle != EnginePlayStyle.BALANCED) {
            append(" • ${state.playStyle.turkishLabel}")
        }
    }

    val topColor = if (state.flipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomColor = topColor.opposite()

    fun labelForColor(c: PieceColor): String =
        if (c == state.playerColor) "Oyuncu" else engineDisplay

    fun capturedForColor(c: PieceColor): Pair<String, Int> {
        val text = if (c == PieceColor.WHITE) state.whiteCapturedText else state.blackCapturedText
        val adv = if (c == PieceColor.WHITE) state.materialDiffWhite else -state.materialDiffWhite
        return text to adv.coerceAtLeast(0)
    }

    fun timeMsForColor(c: PieceColor): Long =
        if (c == PieceColor.WHITE) state.whiteTimeMs else state.blackTimeMs

    val isTimed = state.activeTimeControl is TimeControl.Timed

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!state.hasInstalledEngine) {
            Surface(
                color = AmberWarning.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = AmberWarning,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "UCI motor ikilisi bulunamadı. Tahtada serbest oynayabilir veya Motorlar sekmesinden TCP motoru ekleyebilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Top compact header: opening + eval + Full-Width toggle + New Game button
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.openingName != null) {
                            "${state.openingEco ?: ""} • ${state.openingName}".trim(' ', '•')
                        } else {
                            "Başlangıç Pozisyonu"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val modeLabel = when (val tc = state.activeTimeControl) {
                        is TimeControl.Timed -> "${tc.category} ${tc.label}"
                        is TimeControl.Untimed -> state.thinkingPreset.label
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "$modeLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.isThinking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.6.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else if (state.lastLine != null) {
                            Text(
                                text = "${state.lastLine!!.formatScore()} (d${state.lastLine!!.depth})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                IconButton(onClick = viewModel::toggleBlindfold) {
                    Icon(
                        imageVector = if (state.blindfold) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (state.blindfold) "Körleme modunu kapat" else "Körleme modunu aç",
                        tint = if (state.blindfold) ChessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onToggleFullWidth) {
                    Icon(
                        imageVector = if (effectiveFullWidth) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = if (effectiveFullWidth) "Kompakt tahta" else "Tam genişlik tahta",
                    )
                }
                IconButton(onClick = viewModel::openNewGameDialog) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Yeni Maç",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Top player strip (adjacent to board)
        val (topCap, topAdv) = capturedForColor(topColor)
        PlayerStrip(
            name = labelForColor(topColor),
            capturedText = topCap,
            materialAdvantage = topAdv,
            showClock = isTimed,
            clockMs = timeMsForColor(topColor),
            isTurn = !state.status.isGameOver && viewModel.board.sideToMove == topColor,
            horizontalPad = if (effectiveFullWidth) 10.dp else 12.dp,
        )

        // Chess Board (+ optional vertical Eval Bar in training/untimed mode)
        val hint = state.coachHint
        val hintSquare = if (hint != null && state.coachHintLevel >= 1) hint.fromSq else null
        val hintArrows = if (hint != null && state.coachHintLevel >= 2) {
            listOf(BoardArrow(hint.fromSq, hint.toSq, ChessGreen))
        } else {
            emptyList()
        }
        val showBar = state.showEvalBarInPlay && !isTimed
        if (showBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(horizontal = if (effectiveFullWidth) 2.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EvalBarView(
                    whiteCp = state.lastWhiteCp,
                    flipped = state.flipped,
                )
                ChessBoardView(
                    board = viewModel.board,
                    boardVersion = state.boardVersion,
                    flipped = state.flipped,
                    interactive = !state.isThinking && !state.status.isGameOver,
                    hintSquare = hintSquare,
                    arrows = hintArrows,
                    cornerRadiusDp = if (effectiveFullWidth) 0.dp else 10.dp,
                    boardTheme = boardTheme,
                    blindfold = state.blindfold,
                    modifier = Modifier.weight(1f),
                    onMoveSelected = viewModel::onPlayerMove,
                )
            }
        } else {
            ChessBoardView(
                board = viewModel.board,
                boardVersion = state.boardVersion,
                flipped = state.flipped,
                interactive = !state.isThinking && !state.status.isGameOver,
                hintSquare = hintSquare,
                arrows = hintArrows,
                cornerRadiusDp = if (effectiveFullWidth) 0.dp else 10.dp,
                boardTheme = boardTheme,
                blindfold = state.blindfold,
                modifier = Modifier.padding(horizontal = boardSidePad),
                onMoveSelected = viewModel::onPlayerMove,
            )
        }

        // Graduated Coach Hint Banner
        if (hint != null && state.coachHintLevel >= 1) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.coachHintLevel >= 2) {
                                "Tam İpucu: ${hint.bestMoveSan}"
                            } else {
                                "Koç İpucu"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = hint.gentleMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    if (state.coachHintLevel == 1) {
                        TextButton(onClick = viewModel::requestCoachHint) {
                            Text("Oku Göster")
                        }
                    } else {
                        TextButton(onClick = viewModel::clearCoachHint) {
                            Text("Kapat")
                        }
                    }
                }
            }
        }

        // Bottom player strip (adjacent to board)
        val (botCap, botAdv) = capturedForColor(bottomColor)
        PlayerStrip(
            name = labelForColor(bottomColor),
            capturedText = botCap,
            materialAdvantage = botAdv,
            showClock = isTimed,
            clockMs = timeMsForColor(bottomColor),
            isTurn = !state.status.isGameOver && viewModel.board.sideToMove == bottomColor,
            horizontalPad = if (effectiveFullWidth) 10.dp else 12.dp,
        )

        // Status banner if game over
        if (state.status.isGameOver) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = state.status.toTurkishLabel(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.sanMoves.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { onAnalyzeGame(viewModel.buildPgn()) }) {
                            Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Analiz Et")
                        }
                    }
                }
            }
        }

        // Move list ribbon
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.sanMoves.isEmpty()) {
                    Text(
                        text = "Hamleler burada görünecek",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.sanMoves.chunked(2).forEachIndexed { idx, pair ->
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        pair.forEach { san ->
                            Text(
                                text = san,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Action row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = viewModel::undoMove,
                enabled = viewModel.board.canUndo(),
                modifier = Modifier.size(38.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Geri Al")
            }
            IconButton(
                onClick = viewModel::flipBoard,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Tahtayı Çevir")
            }
            IconButton(
                onClick = viewModel::saveGameToDb,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(Icons.Default.Save, contentDescription = "Maçı Kaydet")
            }
            IconButton(
                onClick = viewModel::requestCoachHint,
                enabled = !state.status.isGameOver && !state.isThinking && !state.coachHintLoading && !isTimed,
                modifier = Modifier.size(38.dp),
            ) {
                if (state.coachHintLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = "Koç İpucu",
                        tint = if (isTimed) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        else AmberWarning,
                    )
                }
            }
            IconButton(
                onClick = {
                    val pgn = viewModel.buildPgn()
                    clipboard.setText(AnnotatedString(pgn))
                },
                modifier = Modifier.size(38.dp),
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "PGN Kopyala")
            }
            Button(
                onClick = viewModel::openNewGameDialog,
                modifier = Modifier.height(40.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Yeni",
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        if (!state.status.isGameOver && state.sanMoves.isNotEmpty()) {
            OutlinedButton(
                onClick = { onAnalyzeGame(viewModel.buildPgn()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Bu Maçı Analiz Et")
            }
        }

        state.feedbackMessage?.let { msg ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::clearFeedback) {
                        Text("Tamam")
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
    }

    if (state.showNewGameSheet) {
        NewGameSheet(
            state = state,
            onColorChoice = viewModel::selectColorChoice,
            onPreset = viewModel::selectThinkingPreset,
            onEloSelected = viewModel::selectElo,
            onPlayStyleSelected = viewModel::selectPlayStyle,
            onEngine = viewModel::selectEngine,
            onTimeControl = viewModel::selectDraftTimeControl,
            onSelectCustomTime = viewModel::selectCustomTimeMode,
            onCustomTimeChange = viewModel::updateCustomTime,
            onToggleBlindfold = viewModel::toggleBlindfold,
            onStart = viewModel::startNewGame,
            onDismiss = viewModel::closeNewGameDialog,
        )
    }
}

@Composable
private fun PlayerStrip(
    name: String,
    capturedText: String,
    materialAdvantage: Int,
    showClock: Boolean,
    clockMs: Long,
    isTurn: Boolean,
    horizontalPad: androidx.compose.ui.unit.Dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPad, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isTurn) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (capturedText.isNotEmpty() || materialAdvantage > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = capturedText,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (materialAdvantage > 0) {
                        Text(
                            text = "+$materialAdvantage",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        if (showClock) {
            val isLow = ClockFormatter.isLowTime(clockMs)
            val bgColor = when {
                isLow && isTurn -> CoralError
                isLow -> CoralError.copy(alpha = 0.25f)
                isTurn -> MaterialTheme.colorScheme.surfaceVariant
                else -> MaterialTheme.colorScheme.surface
            }
            val textColor = when {
                isLow && isTurn -> Color.White
                isLow -> CoralError
                isTurn -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                color = bgColor,
                shape = RoundedCornerShape(6.dp),
            ) {
                Text(
                    text = ClockFormatter.formatClock(clockMs),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = textColor,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewGameSheet(
    state: PlayUiState,
    onColorChoice: (ColorChoice) -> Unit,
    onPreset: (ThinkingPreset) -> Unit,
    onEloSelected: (Int?) -> Unit,
    onPlayStyleSelected: (EnginePlayStyle) -> Unit,
    onEngine: (String) -> Unit,
    onTimeControl: (TimeControl) -> Unit,
    onSelectCustomTime: () -> Unit,
    onCustomTimeChange: (minutes: Int, incrementSec: Int) -> Unit,
    onToggleBlindfold: () -> Unit,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var minText by remember(state.customMinutes) { mutableStateOf(state.customMinutes.toString()) }
    var incText by remember(state.customIncrementSec) { mutableStateOf(state.customIncrementSec.toString()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Yeni Maç Kur",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // Engine selection
            if (state.engines.isNotEmpty()) {
                SectionLabel("Rakip Motor")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.engines.forEach { engine ->
                        FilterChip(
                            selected = state.selectedEngineId == engine.id,
                            onClick = { onEngine(engine.id) },
                            label = {
                                Text(
                                    if (engine.isInstalled) engine.displayName
                                    else "${engine.displayName} (Eksik)"
                                )
                            },
                        )
                    }
                }
            }

            // Elo Limit (engine-aware: 1000..2700 for tyagas 6.0, 1350..2500 for Stockfish)
            val activeEngine = state.engines.firstOrNull { it.id == state.selectedEngineId }
            if (activeEngine?.supportsEloLimit == true) {
                val eloOptions: List<Pair<String, Int?>> = if (activeEngine.id == "tyagas") {
                    listOf(1000, 1200, 1500, 1800, 2100, 2400, 2700)
                        .map { "$it" to it } + ("Tam Güç" to null)
                } else {
                    listOf(1350, 1600, 1900, 2200, 2500)
                        .map { "$it" to it } + ("Tam Güç" to null)
                }
                SectionLabel("Motor Seviyesi (UCI_Elo)")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    eloOptions.forEach { (label, elo) ->
                        FilterChip(
                            selected = state.selectedElo == elo,
                            onClick = { onEloSelected(elo) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // tyagas 6.0 PlayStyle selector
            if (activeEngine?.supportsPlayStyle == true) {
                SectionLabel("Oyun Tarzı (PlayStyle)")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EnginePlayStyle.entries.forEach { style ->
                        FilterChip(
                            selected = state.playStyle == style,
                            onClick = { onPlayStyleSelected(style) },
                            label = { Text(style.turkishLabel) },
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Time control presets
            SectionLabel("Zaman Kontrolü")
            val groups = TimeControlPresets.ALL_TIMED.groupBy { it.category }
            groups.forEach { (category, list) ->
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = category,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(46.dp),
                    )
                    list.forEach { tc ->
                        val selected = !state.usingCustomTime && state.draftTimeControl == tc
                        FilterChip(
                            selected = selected,
                            onClick = { onTimeControl(tc) },
                            label = { Text(tc.label) },
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.usingCustomTime,
                    onClick = onSelectCustomTime,
                    label = { Text("Özel (${state.customMinutes}+${state.customIncrementSec})") },
                )
                FilterChip(
                    selected = !state.usingCustomTime && state.draftTimeControl is TimeControl.Untimed,
                    onClick = { onTimeControl(TimeControl.Untimed) },
                    label = { Text("Süresiz") },
                )
            }

            if (state.usingCustomTime) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }
                            minText = clean
                            val m = clean.toIntOrNull()
                            if (m != null && m in 1..180) {
                                onCustomTimeChange(m, state.customIncrementSec)
                            }
                        },
                        label = { Text("Dakika (1–180)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = incText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }
                            incText = clean
                            val inc = clean.toIntOrNull()
                            if (inc != null && inc in 0..120) {
                                onCustomTimeChange(state.customMinutes, inc)
                            }
                        },
                        label = { Text("Ek Sn (0–120)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (!state.usingCustomTime && state.draftTimeControl is TimeControl.Untimed) {
                SectionLabel("Hamle Süresi / Derinlik")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThinkingPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.thinkingPreset == preset,
                            onClick = { onPreset(preset) },
                            label = { Text(preset.label) },
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Color selection
            SectionLabel("Tarafınız")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ColorChoice.entries.forEach { choice ->
                    FilterChip(
                        selected = state.colorChoice == choice,
                        onClick = { onColorChoice(choice) },
                        label = { Text(choice.label) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Blindfold toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Körleme Modu (Blindfold)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Taşlar gizlenir, sadece kareler görünür.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.blindfold,
                    onCheckedChange = { onToggleBlindfold() },
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text("Maçı Başlat", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
