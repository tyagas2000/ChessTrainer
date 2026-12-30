package com.chesstrainer.app.ui.analysis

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
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
        state.errorMessage?.let { msg ->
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
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = viewModel::clearFeedback, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        state.feedbackMessage?.let { msg ->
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
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::clearFeedback) { Text("Tamam") }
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
                            text = "Maç Analiz Ediliyor (MultiPV = 2)",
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
                            text = progress.statusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = viewModel::cancelAnalysis) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("İptal")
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
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SetupView(
    state: AnalysisUiState,
    viewModel: AnalysisViewModel,
    onOpenReviewDeck: () -> Unit,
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
                    text = "UCI motor ikilisi (libtyagas.so) henüz eklenmemiş. Derin analiz için motor dosyası gerekir.",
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
                    text = "Maç Analizi (Game Review)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "MultiPV = 2 • Açılış kitabı • Doğruluk %",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onOpenReviewDeck) {
                Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tekrar (${state.dueReviewCount})")
            }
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
            Text("Analiz Ayarları", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

            Text("Hız Profili", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AnalysisSpeed.entries.forEach { speed ->
                    FilterChip(
                        selected = state.selectedSpeed == speed,
                        onClick = { viewModel.selectSpeed(speed) },
                        label = { Text("${speed.label} (${speed.detail})") },
                    )
                }
            }

            if (state.engines.isNotEmpty()) {
                Text("Motor", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.engines.forEach { engine ->
                        FilterChip(
                            selected = state.selectedEngineId == engine.id,
                            onClick = { viewModel.selectEngine(engine.id) },
                            label = {
                                Text(if (engine.isInstalled) engine.displayName else "${engine.displayName} (Eksik)")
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
                    Text("Hataları otomatik desteye ekle", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Büyük hata ve gafları analiz bitince tekrar destesine kaydeder.",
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
            Text("PGN Yapıştır / İçe Aktar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                Text("PGN Analiz Et")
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
                text = "Kayıtlı Maçlar (${state.savedGames.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            if (state.savedGames.isEmpty()) {
                Text(
                    text = "Henüz kaydedilmiş maç yok. Oyna sekmesinde maç kaydedebilir veya yukarıya PGN yapıştırabilirsiniz.",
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
                    "Kayıtlı maç"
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
                Text("Analiz Et")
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
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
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
                contentDescription = if (fullWidthBoard) "Kompakt tahta" else "Tam genişlik tahta",
            )
        }
        IconButton(onClick = onOpenReviewDeck) {
            Icon(Icons.Default.School, contentDescription = "Tekrar Destesi")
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
                AccuracyBox(label = "Beyaz (${report.whiteName})", accuracy = report.whiteSummary.accuracy)
                AccuracyBox(label = "Siyah (${report.blackName})", accuracy = report.blackSummary.accuracy)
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
                                    text = "${cls.turkishLabel}: $w/$b",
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
                    Text("Hataları Desteye Ekle ($mistakeCount)")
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
                        text = if (state.variantAnalyzing) "Varyantta (analiz ediliyor...)" else "Varyantta",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = activeVariant.lineSummary(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = viewModel::returnToMainline) {
                    Text("Ana Hatta Dön", fontWeight = FontWeight.Bold)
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
                Icon(Icons.Default.FirstPage, contentDescription = "İlk hamle")
            }
            IconButton(
                onClick = viewModel::stepPrev,
                enabled = if (inVariant) true else state.selectedHistoryIndex > 0,
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Önceki")
            }
            IconButton(
                onClick = viewModel::stepNext,
                enabled = if (inVariant) activeVariant.canStepForward else state.selectedHistoryIndex < report.moves.size,
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Sonraki")
            }
            IconButton(
                onClick = viewModel::stepLast,
                enabled = state.selectedHistoryIndex < report.moves.size,
            ) {
                Icon(Icons.AutoMirrored.Filled.LastPage, contentDescription = "Son hamle")
            }
            IconButton(onClick = viewModel::flipBoard) {
                Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Tahtayı Çevir")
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
                        text = "Canlı Varyant Analizi (MultiPV = 2)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (state.variantPvPreviews.isEmpty()) {
                        Text(
                            text = if (state.variantAnalyzing) "Motor hesaplıyor..." else "Tahtada alternatif hamle oynayabilirsiniz.",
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
                            Text("Buradan Oyna", maxLines = 1)
                        }
                        Button(
                            onClick = viewModel::returnToMainline,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Ana Hatta Dön", maxLines = 1)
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
                    text = "Başlangıç Pozisyonu ($initialEvalLabel)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Hamleleri incelemek için ileri tuşunu kullanın veya grafikte bir noktaya dokunun.",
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
                                text = "${move.moveNumberLabel} ${move.san} — ${cls.turkishLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            val detail = buildString {
                                append("Değer: ${move.evalAfterLabel}")
                                if (cls != MoveClassification.BOOK &&
                                    move.bestMoveSan != null &&
                                    move.bestMoveUci != move.uci
                                ) {
                                    append(" · En iyi: ${move.bestMoveSan} (${move.evalBeforeLabel})")
                                }
                            }
                            Text(
                                text = detail,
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
                    Text("Buradan Oyna", maxLines = 1)
                }
                if (move != null && move.classification != MoveClassification.BOOK && move.bestMoveUci != null) {
                    OutlinedButton(
                        onClick = onAddToDeck,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Desteye Ekle", maxLines = 1)
                    }
                }
            }
        }
    }
}
