package com.chesstrainer.app.ui.analysis

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chesstrainer.app.R
import com.chesstrainer.app.analysis.AnalysisSpeed
import com.chesstrainer.app.analysis.GameReviewMath
import com.chesstrainer.app.analysis.GameReviewReport
import com.chesstrainer.app.analysis.MoveClassification
import com.chesstrainer.app.analysis.ReviewMoveAnalysis
import com.chesstrainer.app.chess.Squares
import com.chesstrainer.app.data.user.SavedGameEntity
import com.chesstrainer.app.ui.components.BoardArrow
import com.chesstrainer.app.ui.components.ChessBoardView
import com.chesstrainer.app.ui.components.EvalBarView
import com.chesstrainer.app.ui.components.SquareBadge
import com.chesstrainer.app.ui.i18n.UiText
import com.chesstrainer.app.ui.theme.AmberWarning
import com.chesstrainer.app.ui.theme.BoardTheme
import com.chesstrainer.app.ui.theme.CoralError
import com.chesstrainer.app.ui.theme.EmeraldPrimary

@Composable
fun AnalysisScreen(
    viewModel: AnalysisViewModel,
    fullWidthBoard: Boolean = false,
    boardTheme: BoardTheme = BoardTheme.CHESS_GREEN,
    onToggleFullWidth: () -> Unit = {},
    onPlayFromFen: (String) -> Unit,
    onOpenReviewDeck: () -> Unit,
    onOpenBoardEditor: (String?) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val sidePad = if (fullWidthBoard && state.report != null && state.progress == null) 0.dp else 12.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val progress = state.progress
        val report = state.report

        // Feedback / error banners
        state.errorUiText?.let { msg ->
            Surface(
                color = CoralError.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = msg.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = viewModel::clearFeedback, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = stringResource(R.string.common_close),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        state.feedbackUiText?.let { msg ->
            Surface(
                color = EmeraldPrimary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = msg.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::clearFeedback) { Text(stringResource(R.string.common_ok)) }
                }
            }
        }

        when {
            progress != null -> {
                val frac = if (progress.totalPlies > 0) {
                    (progress.currentPly.toFloat() / progress.totalPlies).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = stringResource(R.string.analysis_running_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                        )
                        Text(
                            text = progress.statusUiText.asString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = viewModel::cancelAnalysis) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.common_cancel))
                        }
                    }
                }
            }

            report != null -> {
                ReportView(
                    report = report,
                    state = state,
                    viewModel = viewModel,
                    fullWidthBoard = fullWidthBoard,
                    boardTheme = boardTheme,
                    onToggleFullWidth = onToggleFullWidth,
                    onPlayFromFen = onPlayFromFen,
                    onOpenReviewDeck = onOpenReviewDeck,
                )
            }

            else -> {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SetupView(
                        state = state,
                        viewModel = viewModel,
                        onOpenReviewDeck = onOpenReviewDeck,
                        onOpenBoardEditor = { onOpenBoardEditor(null) },
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }

    if (state.showImportPgnDialog) {
        ImportPgnDialog(
            draftText = state.importPgnDraft,
            errorText = state.importPgnError,
            onDraftChange = viewModel::updateImportPgnDraft,
            onFileError = viewModel::setImportPgnError,
            onImport = viewModel::importAndAnalyzePgn,
            onDismiss = viewModel::closeImportPgnDialog,
        )
    }
}

@Composable
private fun ImportPgnDialog(
    draftText: String,
    errorText: UiText?,
    onDraftChange: (String) -> Unit,
    onFileError: (UiText) -> Unit,
    onImport: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val maxBytes = 2 * 1024 * 1024
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                require(bytes.size <= maxBytes) { "File too large" }
                bytes.toString(Charsets.UTF_8)
            } ?: error("Cannot open file")
        }.onSuccess { text ->
            onDraftChange(text)
        }.onFailure {
            onFileError(UiText.StringResource(R.string.pgn_err_file_read))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.pgn_import_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.pgn_import_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            filePicker.launch(
                                arrayOf(
                                    "application/x-chess-pgn",
                                    "application/vnd.chess-pgn",
                                    "text/plain",
                                    "*/*",
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.pgn_pick_file), maxLines = 1, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            if (pasted.isNotBlank()) onDraftChange(pasted)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.pgn_paste_clipboard), maxLines = 1, fontSize = 12.sp)
                    }
                }
                OutlinedTextField(
                    value = draftText,
                    onValueChange = onDraftChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    placeholder = { Text("[White \"...\"]\n1. e4 e5 2. Nf3 Nc6 ...") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
                if (errorText != null) {
                    Text(
                        text = errorText.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralError,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(draftText) },
                enabled = draftText.isNotBlank(),
            ) {
                Text(stringResource(R.string.pgn_import_and_analyze))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun SetupView(
    state: AnalysisUiState,
    viewModel: AnalysisViewModel,
    onOpenReviewDeck: () -> Unit,
    onOpenBoardEditor: () -> Unit,
) {
    if (!state.hasInstalledEngine) {
        Surface(
            color = AmberWarning.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = AmberWarning)
                Text(
                    text = stringResource(R.string.analysis_no_engine_warning),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    // Header + Review Deck shortcut
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.analysis_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.analysis_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onOpenReviewDeck) {
                Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.analysis_review_count, state.dueReviewCount))
            }
        }
    }

    // Quick tools row: Import PGN + Board Editor
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = viewModel::openImportPgnDialog,
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.pgn_import_btn), maxLines = 1)
        }
        OutlinedButton(
            onClick = onOpenBoardEditor,
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.editor_open_btn), maxLines = 1)
        }
    }

    // Settings card
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.analysis_settings), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

            Text(stringResource(R.string.analysis_speed_profile), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AnalysisSpeed.entries.forEach { speed ->
                    FilterChip(
                        selected = state.selectedSpeed == speed,
                        onClick = { viewModel.selectSpeed(speed) },
                        label = { Text("${stringResource(speed.labelRes)} (${stringResource(speed.detailRes)})") },
                    )
                }
            }

            if (state.engines.isNotEmpty()) {
                Text(stringResource(R.string.common_engine), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.engines.forEach { engine ->
                        FilterChip(
                            selected = state.selectedEngineId == engine.id,
                            onClick = { viewModel.selectEngine(engine.id) },
                            label = {
                                Text(
                                    if (engine.isInstalled) engine.displayName
                                    else stringResource(R.string.play_engine_missing_suffix, engine.displayName)
                                )
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.analysis_auto_add_title), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.analysis_auto_add_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.autoAddMistakes,
                    onCheckedChange = viewModel::toggleAutoAddMistakes,
                )
            }
        }
    }

    // PGN Paste card
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.analysis_paste_pgn), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = state.pgnInput,
                onValueChange = viewModel::updatePgnInput,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                placeholder = { Text("1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 ...") },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            )
            Button(
                onClick = viewModel::analyzePgnInput,
                enabled = state.pgnInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.analysis_analyze_pgn))
            }
        }
    }

    // Saved Games list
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
                text = stringResource(R.string.analysis_saved_games_count, state.savedGames.size),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            if (state.savedGames.isEmpty()) {
                Text(
                    text = stringResource(R.string.analysis_no_saved_games),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.savedGames.forEach { game ->
                    SavedGameRow(game = game, onAnalyze = { viewModel.analyzeSavedGame(game) })
                }
            }
        }
    }
}

@Composable
private fun SavedGameRow(game: SavedGameEntity, onAnalyze: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${game.whiteName} — ${game.blackName} (${game.result})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val openingLabel = if (game.openingName.isNotBlank()) {
                    "${game.eco} • ${game.openingName}".trim(' ', '•')
                } else {
                    stringResource(R.string.analysis_saved_game_fallback)
                }
                Text(
                    text = openingLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onAnalyze) {
                Text(stringResource(R.string.play_analyze_btn))
            }
        }
    }
}

@Composable
private fun ReportView(
    report: GameReviewReport,
    state: AnalysisUiState,
    viewModel: AnalysisViewModel,
    fullWidthBoard: Boolean,
    boardTheme: BoardTheme,
    onToggleFullWidth: () -> Unit,
    onPlayFromFen: (String) -> Unit,
    onOpenReviewDeck: () -> Unit,
) {
    val selectedPly = state.selectedHistoryIndex - 1
    val selectedMove: ReviewMoveAnalysis? = report.moves.getOrNull(selectedPly)
    val boardSidePad = if (fullWidthBoard) 0.dp else 12.dp

    // Back header
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            IconButton(onClick = viewModel::clearReport) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
            }
            Column {
                Text(
                    text = "${report.whiteName} — ${report.blackName} (${report.result})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = buildString {
                    if (report.openingName.isNotBlank()) {
                        if (report.eco.isNotBlank()) append("${report.eco} • ")
                        append(report.openingName)
                    } else {
                        append(report.engineName)
                    }
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onToggleFullWidth) {
            Icon(
                imageVector = if (fullWidthBoard) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                contentDescription = stringResource(
                    if (fullWidthBoard) R.string.common_compact_board else R.string.common_full_width_board
                ),
            )
        }
        IconButton(onClick = onOpenReviewDeck) {
            Icon(Icons.Default.School, contentDescription = stringResource(R.string.analysis_review_deck))
        }
    }

    // Summary Card
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                AccuracyBox(label = stringResource(R.string.analysis_white_header, report.whiteName), accuracy = report.whiteSummary.accuracy)
                AccuracyBox(label = stringResource(R.string.analysis_black_header, report.blackName), accuracy = report.blackSummary.accuracy)
            }

            // Category counts chips (includes MISS and FORCED)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val displayOrder = listOf(
                    MoveClassification.BRILLIANT,
                    MoveClassification.GREAT,
                    MoveClassification.BEST,
                    MoveClassification.EXCELLENT,
                    MoveClassification.GOOD,
                    MoveClassification.BOOK,
                    MoveClassification.FORCED,
                    MoveClassification.INACCURACY,
                    MoveClassification.MISTAKE,
                    MoveClassification.MISS,
                    MoveClassification.BLUNDER,
                )
                displayOrder.forEach { cls ->
                    val w = report.whiteSummary.countOf(cls)
                    val b = report.blackSummary.countOf(cls)
                    if (w > 0 || b > 0) {
                        Surface(
                            color = Color(cls.colorHex).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(cls.colorHex)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = cls.badgeSymbol,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                                Text(
                                    text = "${stringResource(cls.labelRes)}: $w/$b",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
            }

            val mistakeCount = report.mistakesAndBlunders.size
            if (mistakeCount > 0) {
                OutlinedButton(
                    onClick = viewModel::addAllMistakesToDeck,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.analysis_add_mistakes_btn, mistakeCount))
                }
            }
        }
    }

    // Interactive Evaluation Graph
    EvalGraphView(
        evalHistoryWhiteCp = report.evalHistoryWhiteCp,
        moves = report.moves,
        selectedHistoryIndex = state.selectedHistoryIndex,
        onSelectHistoryIndex = viewModel::selectHistoryIndex,
        modifier = Modifier.padding(horizontal = 12.dp),
    )

    // Live Variant Banner when exploring "What if I played...?"
    val activeVariant = state.variant
    if (activeVariant != null) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (state.variantAnalyzing) R.string.analysis_variant_analyzing
                            else R.string.analysis_variant_active
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = activeVariant.lineSummary().ifBlank { stringResource(R.string.analysis_variant_start) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = viewModel::returnToMainline) {
                    Text(stringResource(R.string.analysis_variant_return), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Board + vertical animated Eval Bar
    val inVariant = activeVariant != null
    val badge = if (inVariant) null else selectedMove?.let {
        SquareBadge(
            sq = it.toSq,
            label = it.classification.badgeSymbol,
            backgroundColor = Color(it.classification.colorHex),
        )
    }
    val arrows = buildList {
        if (inVariant) {
            val vBest = state.variantBestMoveUci
            if (vBest != null && vBest.length >= 4) {
                val from = Squares.fromAlgebraic(vBest.substring(0, 2))
                val to = Squares.fromAlgebraic(vBest.substring(2, 4))
                if (from != null && to != null) {
                    add(BoardArrow(fromSq = from, toSq = to, color = Color(0xFF81B64C)))
                }
            }
        } else if (selectedMove != null && selectedMove.shouldShowBestArrow) {
            val uci = selectedMove.bestMoveUci!!
            val from = Squares.fromAlgebraic(uci.substring(0, 2))
            val to = Squares.fromAlgebraic(uci.substring(2, 4))
            if (from != null && to != null) {
                add(BoardArrow(fromSq = from, toSq = to, color = Color(0xFF81B64C)))
            }
        }
    }
    val barWhiteCp = if (inVariant) {
        state.variantWhiteCp ?: report.evalHistoryWhiteCp.getOrElse(state.selectedHistoryIndex) { 0 }
    } else {
        report.evalHistoryWhiteCp.getOrElse(state.selectedHistoryIndex) { 0 }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = if (fullWidthBoard) 2.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EvalBarView(
            whiteCp = barWhiteCp,
            flipped = state.flipped,
        )
        ChessBoardView(
            board = viewModel.board,
            boardVersion = state.boardVersion,
            flipped = state.flipped,
            interactive = true,
            arrows = arrows,
            badge = badge,
            cornerRadiusDp = if (fullWidthBoard) 0.dp else 10.dp,
            boardTheme = boardTheme,
            modifier = Modifier.weight(1f),
            onMoveSelected = viewModel::onBoardMove,
        )
    }

    // Navigation controls
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = viewModel::stepFirst,
                enabled = inVariant || state.selectedHistoryIndex > 0,
            ) {
                Icon(Icons.Default.FirstPage, contentDescription = stringResource(R.string.analysis_first_move))
            }
            IconButton(
                onClick = viewModel::stepPrev,
                enabled = if (inVariant) true else state.selectedHistoryIndex > 0,
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.analysis_prev_move))
            }
            IconButton(
                onClick = viewModel::stepNext,
                enabled = if (inVariant) activeVariant.canStepForward else state.selectedHistoryIndex < report.moves.size,
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.analysis_next_move))
            }
            IconButton(
                onClick = viewModel::stepLast,
                enabled = state.selectedHistoryIndex < report.moves.size,
            ) {
                Icon(Icons.AutoMirrored.Filled.LastPage, contentDescription = stringResource(R.string.analysis_last_move))
            }
            IconButton(onClick = viewModel::flipBoard) {
                Icon(Icons.Default.FlipCameraAndroid, contentDescription = stringResource(R.string.common_flip_board))
            }
        }
    }

    // Selected move explanation & MultiPV lines (shows live variant PV when in a branch)
    Column(modifier = Modifier.padding(horizontal = 12.dp)) {
        if (inVariant) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.analysis_variant_live_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (state.variantPvPreviews.isEmpty()) {
                        Text(
                            text = stringResource(
                                if (state.variantAnalyzing) R.string.analysis_variant_calculating
                                else R.string.analysis_variant_hint
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        state.variantPvPreviews.forEachIndexed { idx, preview ->
                            Text(
                                text = "#${idx + 1}  $preview",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onPlayFromFen(viewModel.currentPositionFen()) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.analysis_play_from_here), maxLines = 1)
                        }
                        Button(
                            onClick = viewModel::returnToMainline,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.analysis_variant_return), maxLines = 1)
                        }
                    }
                }
            }
        } else {
            MoveDetailCard(
                move = selectedMove,
                initialEvalLabel = GameReviewMath.formatWhiteEval(report.evalHistoryWhiteCp.firstOrNull() ?: 0),
                onPlayFromHere = { onPlayFromFen(viewModel.currentPositionFen()) },
                onAddToDeck = viewModel::addCurrentMoveToDeck,
            )
        }
    }

    // Compact horizontal move list ribbon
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
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            report.moves.forEach { move ->
                val isSelected = state.selectedHistoryIndex == move.plyIndex + 1
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (isSelected) Color(move.classification.colorHex).copy(alpha = 0.28f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { viewModel.selectHistoryIndex(move.plyIndex + 1) }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(move.classification.colorHex)),
                    )
                    Text(
                        text = "${move.moveNumberLabel}${move.san}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccuracyBox(label: String, accuracy: Double) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = GameReviewMath.formatAccuracy(accuracy),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun MoveDetailCard(
    move: ReviewMoveAnalysis?,
    initialEvalLabel: String,
    onPlayFromHere: () -> Unit,
    onAddToDeck: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (move == null) {
                Text(
                    text = stringResource(R.string.analysis_start_eval_title, initialEvalLabel),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.analysis_start_eval_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val cls = move.classification
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(cls.colorHex)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cls.badgeSymbol,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Column {
                            Text(
                                text = "${move.moveNumberLabel} ${move.san} — ${stringResource(cls.labelRes)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            val evalAfterPart = stringResource(R.string.analysis_eval_value, move.evalAfterLabel)
                            val bestMovePart = if (cls != MoveClassification.BOOK &&
                                move.bestMoveSan != null &&
                                move.bestMoveUci != move.uci
                            ) {
                                " · " + stringResource(
                                    R.string.analysis_best_move,
                                    "${move.bestMoveSan} (${move.evalBeforeLabel})",
                                )
                            } else {
                                ""
                            }
                            Text(
                                text = evalAfterPart + bestMovePart,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (cls != MoveClassification.BOOK) {
                        Text(
                            text = GameReviewMath.formatAccuracy(move.accuracy),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(cls.colorHex),
                        )
                    }
                }

                if (move.pvSanPreviews.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        move.pvSanPreviews.forEachIndexed { idx, preview ->
                            Text(
                                text = "#${idx + 1}  $preview",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onPlayFromHere,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.analysis_play_from_here), maxLines = 1)
                }
                if (move != null && move.classification != MoveClassification.BOOK && move.bestMoveUci != null) {
                    OutlinedButton(
                        onClick = onAddToDeck,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.analysis_add_to_deck), maxLines = 1)
                    }
                }
            }
        }
    }
}
