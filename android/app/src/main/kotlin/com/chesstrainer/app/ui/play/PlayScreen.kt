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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chesstrainer.app.R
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
    onOpenBoardEditor: (String?) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val effectiveFullWidth = fullWidthBoard || state.fullWidthBoard
    val boardSidePad = if (effectiveFullWidth) 0.dp else 12.dp
    val isEve = state.activeGameMode == PlayGameMode.ENGINE_VS_ENGINE

    val selectedEngine = state.engines.firstOrNull { it.id == state.selectedEngineId }
    val engineDisplay = buildString {
        append(selectedEngine?.displayName ?: "tyagas 8.0")
        if (selectedEngine?.supportsEloLimit == true && state.selectedElo != null) {
            append(" (${state.selectedElo})")
        }
        if (selectedEngine?.supportsPlayStyle == true && state.playStyle != EnginePlayStyle.BALANCED) {
            append(" • ${stringResource(state.playStyle.labelRes)}")
        }
    }

    val whiteEngineLabel = run {
        val eng = state.engines.firstOrNull { it.id == state.whiteEngineId }
        buildString {
            append(eng?.displayName ?: "tyagas 8.0")
            if (eng?.supportsEloLimit == true && state.whiteElo != null) append(" (${state.whiteElo})")
            if (eng?.supportsPlayStyle == true && state.whitePlayStyle != EnginePlayStyle.BALANCED) {
                append(" • ${stringResource(state.whitePlayStyle.labelRes)}")
            }
        }
    }
    val blackEngineLabel = run {
        val eng = state.engines.firstOrNull { it.id == state.blackEngineId }
        buildString {
            append(eng?.displayName ?: "tyagas 8.0")
            if (eng?.supportsEloLimit == true && state.blackElo != null) append(" (${state.blackElo})")
            if (eng?.supportsPlayStyle == true && state.blackPlayStyle != EnginePlayStyle.BALANCED) {
                append(" • ${stringResource(state.blackPlayStyle.labelRes)}")
            }
        }
    }

    val topColor = if (state.flipped) PieceColor.WHITE else PieceColor.BLACK
    val bottomColor = topColor.opposite()
    val playerLabel = stringResource(R.string.common_player)

    fun labelForColor(c: PieceColor): String = when {
        isEve -> if (c == PieceColor.WHITE) whiteEngineLabel else blackEngineLabel
        c == state.playerColor -> playerLabel
        else -> engineDisplay
    }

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
                        text = stringResource(R.string.play_no_engine_warning),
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
                            stringResource(R.string.play_starting_position)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val modeLabel = when (val tc = state.activeTimeControl) {
                        is TimeControl.Timed -> "${stringResource(tc.timeCategory.labelRes)} ${tc.label}"
                        is TimeControl.Untimed -> state.thinkingPreset.labelRes?.let { stringResource(it) }
                            ?: state.thinkingPreset.fallbackLabel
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

                IconButton(onClick = { onOpenBoardEditor(viewModel.board.toFen()) }) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.editor_open_btn),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = viewModel::toggleBlindfold) {
                    Icon(
                        imageVector = if (state.blindfold) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = stringResource(
                            if (state.blindfold) R.string.common_blindfold_disable else R.string.common_blindfold_enable
                        ),
                        tint = if (state.blindfold) ChessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onToggleFullWidth) {
                    Icon(
                        imageVector = if (effectiveFullWidth) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = stringResource(
                            if (effectiveFullWidth) R.string.common_compact_board else R.string.common_full_width_board
                        ),
                    )
                }
                IconButton(onClick = viewModel::openNewGameDialog) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.play_new_game),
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
        val showBar = isEve || (state.showEvalBarInPlay && !isTimed)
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
                    interactive = !isEve && !state.isThinking && !state.status.isGameOver,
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
                interactive = !isEve && !state.isThinking && !state.status.isGameOver,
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
                                stringResource(R.string.play_full_hint, hint.bestMoveSan)
                            } else {
                                stringResource(R.string.play_coach_hint)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = hint.gentleMessageUiText.asString(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    if (state.coachHintLevel == 1) {
                        TextButton(onClick = viewModel::requestCoachHint) {
                            Text(stringResource(R.string.play_show_arrow))
                        }
                    } else {
                        TextButton(onClick = viewModel::clearCoachHint) {
                            Text(stringResource(R.string.common_close))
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

        // Engine vs Engine playback controls
        if (isEve && (state.eveRunning || state.eveStarting)) {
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
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.eveStarting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.eve_starting),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Button(
                            onClick = {
                                if (state.evePaused) viewModel.resumeEngineMatch()
                                else viewModel.pauseEngineMatch()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (state.evePaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    if (state.evePaused) R.string.eve_resume else R.string.eve_pause
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = viewModel::stopEngineMatch,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.eve_stop), maxLines = 1)
                    }
                }
            }
        }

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
                        text = state.status.toUiText().asString(),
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
                            Text(stringResource(R.string.play_analyze_btn))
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
                        text = stringResource(R.string.play_moves_placeholder),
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
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.common_undo))
            }
            IconButton(
                onClick = viewModel::flipBoard,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(Icons.Default.FlipCameraAndroid, contentDescription = stringResource(R.string.common_flip_board))
            }
            IconButton(
                onClick = viewModel::saveGameToDb,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(Icons.Default.Save, contentDescription = stringResource(R.string.play_save_game))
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
                        contentDescription = stringResource(R.string.play_coach_hint),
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
                Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.play_copy_pgn))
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
                    text = stringResource(R.string.play_new_short),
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
                Text(stringResource(R.string.play_analyze_this_game))
            }
        }

        state.feedbackUiText?.let { msg ->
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
                        text = msg.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::clearFeedback) {
                        Text(stringResource(R.string.common_ok))
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
    }

    if (state.showNewGameSheet) {
        NewGameSheet(
            state = state,
            onGameMode = viewModel::selectDraftGameMode,
            onColorChoice = viewModel::selectColorChoice,
            onPreset = viewModel::selectThinkingPreset,
            onEloSelected = viewModel::selectElo,
            onPlayStyleSelected = viewModel::selectPlayStyle,
            onEngine = viewModel::selectEngine,
            onWhiteEngine = viewModel::selectWhiteEngine,
            onWhiteElo = viewModel::selectWhiteElo,
            onWhitePlayStyle = viewModel::selectWhitePlayStyle,
            onBlackEngine = viewModel::selectBlackEngine,
            onBlackElo = viewModel::selectBlackElo,
            onBlackPlayStyle = viewModel::selectBlackPlayStyle,
            onStartFenChange = viewModel::updateDraftStartFen,
            onOpenBoardEditor = {
                viewModel.closeNewGameDialog()
                onOpenBoardEditor(state.draftStartFen.ifBlank { null })
            },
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
    onGameMode: (PlayGameMode) -> Unit,
    onColorChoice: (ColorChoice) -> Unit,
    onPreset: (ThinkingPreset) -> Unit,
    onEloSelected: (Int?) -> Unit,
    onPlayStyleSelected: (EnginePlayStyle) -> Unit,
    onEngine: (String) -> Unit,
    onWhiteEngine: (String) -> Unit,
    onWhiteElo: (Int?) -> Unit,
    onWhitePlayStyle: (EnginePlayStyle) -> Unit,
    onBlackEngine: (String) -> Unit,
    onBlackElo: (Int?) -> Unit,
    onBlackPlayStyle: (EnginePlayStyle) -> Unit,
    onStartFenChange: (String) -> Unit,
    onOpenBoardEditor: () -> Unit,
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
    val isEveDraft = state.draftGameMode == PlayGameMode.ENGINE_VS_ENGINE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.play_setup_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // Mode switcher: Human vs Engine | Engine vs Engine
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlayGameMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.draftGameMode == mode,
                        onClick = { onGameMode(mode) },
                        label = { Text(stringResource(mode.labelRes), maxLines = 1) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (isEveDraft) {
                EngineSidePicker(
                    title = stringResource(R.string.eve_white_engine),
                    engines = state.engines,
                    selectedEngineId = state.whiteEngineId,
                    selectedElo = state.whiteElo,
                    selectedStyle = state.whitePlayStyle,
                    onEngine = onWhiteEngine,
                    onElo = onWhiteElo,
                    onStyle = onWhitePlayStyle,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                EngineSidePicker(
                    title = stringResource(R.string.eve_black_engine),
                    engines = state.engines,
                    selectedEngineId = state.blackEngineId,
                    selectedElo = state.blackElo,
                    selectedStyle = state.blackPlayStyle,
                    onEngine = onBlackEngine,
                    onElo = onBlackElo,
                    onStyle = onBlackPlayStyle,
                )
            } else {
                // Human vs Engine opponent selection
                EngineSidePicker(
                    title = stringResource(R.string.play_opponent_engine),
                    engines = state.engines,
                    selectedEngineId = state.selectedEngineId,
                    selectedElo = state.selectedElo,
                    selectedStyle = state.playStyle,
                    onEngine = onEngine,
                    onElo = onEloSelected,
                    onStyle = onPlayStyleSelected,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Time control presets
            SectionLabel(stringResource(R.string.play_time_control))
            val groups = TimeControlPresets.ALL_TIMED.groupBy { it.timeCategory }
            groups.forEach { (category, list) ->
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(category.labelRes),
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
                    label = { Text(stringResource(R.string.tc_custom_label, state.customMinutes, state.customIncrementSec)) },
                )
                FilterChip(
                    selected = !state.usingCustomTime && state.draftTimeControl is TimeControl.Untimed,
                    onClick = { onTimeControl(TimeControl.Untimed) },
                    label = { Text(stringResource(R.string.tc_untimed)) },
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
                        label = { Text(stringResource(R.string.play_minutes_range)) },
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
                        label = { Text(stringResource(R.string.play_increment_range)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (!state.usingCustomTime && state.draftTimeControl is TimeControl.Untimed) {
                SectionLabel(stringResource(R.string.play_move_time_depth))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThinkingPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.thinkingPreset == preset,
                            onClick = { onPreset(preset) },
                            label = {
                                Text(preset.labelRes?.let { stringResource(it) } ?: preset.fallbackLabel)
                            },
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            if (isEveDraft) {
                SectionLabel(stringResource(R.string.eve_start_fen_label))
                OutlinedTextField(
                    value = state.draftStartFen,
                    onValueChange = onStartFenChange,
                    placeholder = { Text(stringResource(R.string.eve_start_fen_hint)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                // Color selection
                SectionLabel(stringResource(R.string.play_your_side))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ColorChoice.entries.forEach { choice ->
                        FilterChip(
                            selected = state.colorChoice == choice,
                            onClick = { onColorChoice(choice) },
                            label = { Text(stringResource(choice.labelRes)) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenBoardEditor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.editor_open_btn))
            }

            // Blindfold toggle
            if (!isEveDraft) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.play_blindfold_title),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(R.string.play_blindfold_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.blindfold,
                        onCheckedChange = { onToggleBlindfold() },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Text(
                    stringResource(if (isEveDraft) R.string.eve_start_match else R.string.play_start_game),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun EngineSidePicker(
    title: String,
    engines: List<com.chesstrainer.app.engine.EngineInfo>,
    selectedEngineId: String,
    selectedElo: Int?,
    selectedStyle: EnginePlayStyle,
    onEngine: (String) -> Unit,
    onElo: (Int?) -> Unit,
    onStyle: (EnginePlayStyle) -> Unit,
) {
    if (engines.isEmpty()) return
    SectionLabel(title)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        engines.forEach { engine ->
            FilterChip(
                selected = selectedEngineId == engine.id,
                onClick = { onEngine(engine.id) },
                label = {
                    Text(
                        if (engine.isInstalled) engine.displayName
                        else stringResource(R.string.play_engine_missing_suffix, engine.displayName)
                    )
                },
            )
        }
    }

    val activeEngine = engines.firstOrNull { it.id == selectedEngineId }
    if (activeEngine?.supportsEloLimit == true) {
        val fullStrengthLabel = stringResource(R.string.play_full_strength)
        val eloOptions: List<Pair<String, Int?>> = if (activeEngine.id == "tyagas") {
            listOf(1000, 1200, 1500, 1800, 2100, 2400, 2700)
                .map { "$it" to it } + (fullStrengthLabel to null)
        } else {
            listOf(1350, 1600, 1900, 2200, 2500)
                .map { "$it" to it } + (fullStrengthLabel to null)
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            eloOptions.forEach { (label, elo) ->
                FilterChip(
                    selected = selectedElo == elo,
                    onClick = { onElo(elo) },
                    label = { Text(label) },
                )
            }
        }
    }

    // tyagas 8.0 PlayStyle selector
    if (activeEngine?.supportsPlayStyle == true) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EnginePlayStyle.entries.forEach { style ->
                FilterChip(
                    selected = selectedStyle == style,
                    onClick = { onStyle(style) },
                    label = { Text(stringResource(style.labelRes)) },
                )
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
