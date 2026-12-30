package com.chesstrainer.app.ui.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chesstrainer.app.AppContainer
import com.chesstrainer.app.analysis.AnalysisProgress
import com.chesstrainer.app.analysis.AnalysisSpeed
import com.chesstrainer.app.analysis.GameReviewMath
import com.chesstrainer.app.analysis.GameReviewReport
import com.chesstrainer.app.analysis.MoveClassification
import com.chesstrainer.app.analysis.VariantState
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.ChessMove
import com.chesstrainer.app.chess.PgnParser
import com.chesstrainer.app.data.user.GameAnalysisSummaryEntity
import com.chesstrainer.app.data.user.ReviewCardEntity
import com.chesstrainer.app.data.user.SavedGameEntity
import com.chesstrainer.app.data.user.UserProfileEntity
import com.chesstrainer.app.engine.EngineInfo
import com.chesstrainer.app.engine.EngineRegistry
import com.chesstrainer.app.engine.SearchMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AnalysisUiState(
    val engines: List<EngineInfo> = emptyList(),
    val hasInstalledEngine: Boolean = false,
    val selectedEngineId: String = EngineRegistry.DEFAULT_ENGINE_ID,
    val selectedSpeed: AnalysisSpeed = AnalysisSpeed.FAST,
    val autoAddMistakes: Boolean = false,
    val savedGames: List<SavedGameEntity> = emptyList(),
    val dueReviewCount: Int = 0,
    val pgnInput: String = "",
    val progress: AnalysisProgress? = null,
    val report: GameReviewReport? = null,
    val selectedHistoryIndex: Int = 0, // 0 = initial, ply+1 = after move ply
    val boardVersion: Int = 0,
    val flipped: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null,
    // Live variant exploration ("What if I played...?")
    val variant: VariantState? = null,
    val variantAnalyzing: Boolean = false,
    val variantWhiteCp: Int? = null,
    val variantBestMoveUci: String? = null,
    val variantPvPreviews: List<String> = emptyList(),
)

class AnalysisViewModel(private val container: AppContainer) : ViewModel() {
    private val engineManager = container.engineManager
    private val reviewEngine = container.gameReviewEngine
    private val userDao = container.userDb.userProgressDao()

    var board: ChessBoard = ChessBoard.startpos()
        private set

    private var positionBoards: List<ChessBoard> = listOf(ChessBoard.startpos())
    private var analysisJob: Job? = null
    private var variantJob: Job? = null

    private val _uiState = MutableStateFlow(AnalysisUiState())
    val uiState: StateFlow<AnalysisUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            engineManager.refreshEngines()
            engineManager.engines.collect { list ->
                _uiState.update { state ->
                    state.copy(
                        engines = list,
                        hasInstalledEngine = list.any { it.isInstalled },
                    )
                }
            }
        }
        viewModelScope.launch {
            userDao.observeProfile().collect { profile ->
                if (profile != null) {
                    _uiState.update {
                        it.copy(
                            selectedEngineId = EngineRegistry.normalizeEngineId(profile.selectedEngineId),
                            autoAddMistakes = profile.autoAddMistakes,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            userDao.observeSavedGames().collect { games ->
                _uiState.update { it.copy(savedGames = games) }
            }
        }
        viewModelScope.launch {
            userDao.observeDueCount(System.currentTimeMillis()).collect { count ->
                _uiState.update { it.copy(dueReviewCount = count) }
            }
        }
    }

    fun updatePgnInput(text: String) {
        _uiState.update { it.copy(pgnInput = text, errorMessage = null) }
    }

    fun selectEngine(engineId: String) {
        _uiState.update { it.copy(selectedEngineId = engineId) }
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(selectedEngineId = engineId))
        }
    }

    fun selectSpeed(speed: AnalysisSpeed) {
        _uiState.update { it.copy(selectedSpeed = speed) }
    }

    fun toggleAutoAddMistakes(enabled: Boolean) {
        _uiState.update { it.copy(autoAddMistakes = enabled) }
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(autoAddMistakes = enabled))
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    fun clearReport() {
        cancelAnalysis()
        cancelVariantAnalysis()
        _uiState.update {
            it.copy(
                report = null,
                selectedHistoryIndex = 0,
                feedbackMessage = null,
                errorMessage = null,
                variant = null,
                variantAnalyzing = false,
                variantWhiteCp = null,
                variantBestMoveUci = null,
                variantPvPreviews = emptyList(),
            )
        }
    }

    fun flipBoard() {
        _uiState.update { it.copy(flipped = !it.flipped) }
    }

    fun analyzeSavedGame(game: SavedGameEntity) {
        val parsed = if (game.pgn.isNotBlank()) {
            PgnParser.parse(game.pgn).getOrNull()
        } else {
            null
        }
        val uciMoves = if (game.uciMoves.isNotBlank()) {
            game.uciMoves.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        } else {
            parsed?.uciMoves.orEmpty()
        }
        if (uciMoves.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Bu maçta analiz edilecek hamle bulunamadı.") }
            return
        }
        startAnalysis(
            initialFen = parsed?.initialFen ?: ChessBoard.STARTPOS_FEN,
            uciMoves = uciMoves,
            whiteName = game.whiteName,
            blackName = game.blackName,
            result = game.result,
            eco = game.eco,
            openingName = game.openingName,
        )
    }

    fun analyzePgnInput() {
        val raw = _uiState.value.pgnInput
        analyzeRawPgn(raw)
    }

    fun analyzeRawPgn(rawPgn: String) {
        val parsedRes = PgnParser.parse(rawPgn)
        val parsed = parsedRes.getOrElse { err ->
            _uiState.update { it.copy(errorMessage = err.message ?: "PGN okunamadı.") }
            return
        }
        _uiState.update { it.copy(pgnInput = rawPgn, errorMessage = null) }
        startAnalysis(
            initialFen = parsed.initialFen,
            uciMoves = parsed.uciMoves,
            whiteName = parsed.whiteName,
            blackName = parsed.blackName,
            result = parsed.result,
            eco = parsed.eco,
            openingName = parsed.openingName,
        )
    }

    private fun startAnalysis(
        initialFen: String,
        uciMoves: List<String>,
        whiteName: String,
        blackName: String,
        result: String,
        eco: String,
        openingName: String,
    ) {
        if (!_uiState.value.hasInstalledEngine) {
            _uiState.update {
                it.copy(
                    errorMessage = "UCI motor ikilisi (libtyagas.so) bulunamadı. Analiz için motor gerekli.",
                )
            }
            return
        }
        analysisJob?.cancel()
        val state = _uiState.value

        // Pre-build board snapshots for instant stepping once report arrives
        val snapshots = buildSnapshots(initialFen, uciMoves)
        positionBoards = snapshots

        analysisJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    errorMessage = null,
                    feedbackMessage = null,
                    report = null,
                    progress = AnalysisProgress(0, uciMoves.size, "Analiz hazırlanıyor..."),
                )
            }
            try {
                val report = reviewEngine.analyzeGame(
                    initialFen = initialFen,
                    uciMoves = uciMoves,
                    whiteName = whiteName,
                    blackName = blackName,
                    result = result,
                    existingEco = eco,
                    existingOpeningName = openingName,
                    engineId = state.selectedEngineId,
                    speed = state.selectedSpeed,
                    onProgress = { prog ->
                        _uiState.update { it.copy(progress = prog) }
                    },
                )
                val startIdx = if (report.moves.isNotEmpty()) 1 else 0
                board = snapshots.getOrElse(startIdx) { ChessBoard.fromFen(initialFen) }.copy()
                _uiState.update {
                    it.copy(
                        progress = null,
                        report = report,
                        selectedHistoryIndex = startIdx,
                        boardVersion = it.boardVersion + 1,
                        flipped = false,
                        variant = null,
                        variantAnalyzing = false,
                        variantWhiteCp = null,
                        variantBestMoveUci = null,
                        variantPvPreviews = emptyList(),
                    )
                }
                // Persist summary for StatsScreen accuracy trend & totals
                val userAcc = when {
                    report.whiteName.equals("Oyuncu", ignoreCase = true) -> report.whiteSummary.accuracy
                    report.blackName.equals("Oyuncu", ignoreCase = true) -> report.blackSummary.accuracy
                    else -> (report.whiteSummary.accuracy + report.blackSummary.accuracy) / 2.0
                }
                userDao.insertGameAnalysis(
                    GameAnalysisSummaryEntity(
                        whiteName = report.whiteName,
                        blackName = report.blackName,
                        result = report.result,
                        eco = report.eco,
                        openingName = report.openingName,
                        whiteAccuracy = report.whiteSummary.accuracy,
                        blackAccuracy = report.blackSummary.accuracy,
                        userAccuracy = userAcc,
                        blunders = report.whiteSummary.countOf(MoveClassification.BLUNDER) +
                            report.blackSummary.countOf(MoveClassification.BLUNDER),
                        mistakes = report.whiteSummary.countOf(MoveClassification.MISTAKE) +
                            report.blackSummary.countOf(MoveClassification.MISTAKE),
                        misses = report.whiteSummary.countOf(MoveClassification.MISS) +
                            report.blackSummary.countOf(MoveClassification.MISS),
                    )
                )
                if (_uiState.value.autoAddMistakes && report.mistakesAndBlunders.isNotEmpty()) {
                    addMistakesToDeckInternal(report)
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        progress = null,
                        feedbackMessage = "Analiz iptal edildi.",
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        progress = null,
                        errorMessage = "Analiz hatası: ${e.message ?: "Bilinmeyen hata"}",
                    )
                }
            }
        }
    }

    fun cancelAnalysis() {
        val job = analysisJob
        analysisJob = null
        if (job != null && job.isActive) {
            job.cancel()
            viewModelScope.launch {
                engineManager.stop()
            }
        }
    }

    fun selectHistoryIndex(index: Int) {
        cancelVariantAnalysis()
        val maxIdx = positionBoards.lastIndex.coerceAtLeast(0)
        val clamped = index.coerceIn(0, maxIdx)
        board = positionBoards[clamped].copy()
        _uiState.update {
            it.copy(
                selectedHistoryIndex = clamped,
                boardVersion = it.boardVersion + 1,
                variant = null,
                variantAnalyzing = false,
                variantWhiteCp = null,
                variantBestMoveUci = null,
                variantPvPreviews = emptyList(),
            )
        }
    }

    fun stepFirst() = selectHistoryIndex(0)
    fun stepPrev() {
        val v = _uiState.value.variant
        if (v != null) variantStepBack() else selectHistoryIndex(_uiState.value.selectedHistoryIndex - 1)
    }
    fun stepNext() {
        val v = _uiState.value.variant
        if (v != null) variantStepForward() else selectHistoryIndex(_uiState.value.selectedHistoryIndex + 1)
    }
    fun stepLast() = selectHistoryIndex(positionBoards.lastIndex)

    fun onBoardMove(move: ChessMove) {
        val st = _uiState.value
        val report = st.report ?: return
        val existingVariant = st.variant

        // If on mainline and user plays the exact next mainline move, just advance mainline.
        if (existingVariant == null) {
            val nextMain = report.moves.getOrNull(st.selectedHistoryIndex)
            if (nextMain != null && nextMain.uci == move.toUci()) {
                selectHistoryIndex(st.selectedHistoryIndex + 1)
                return
            }
        }

        val baseVariant = existingVariant ?: VariantState.start(
            anchorHistoryIndex = st.selectedHistoryIndex,
            baseFen = board.toFen(),
        )
        val updated = baseVariant.playMove(move) ?: return
        val newBoard = updated.currentBoard()
        board = newBoard
        val rec = newBoard.moveHistory.lastOrNull()
        if (rec != null) {
            container.soundAndHaptics.playForMove(
                isCapture = rec.san.contains('x'),
                isCastle = rec.move.isCastle,
                isPromotion = rec.move.promotion != null,
                isCheck = rec.san.contains('+') || rec.san.contains('#'),
                isGameOver = newBoard.status().isGameOver,
            )
        }
        _uiState.update {
            it.copy(
                variant = updated,
                boardVersion = it.boardVersion + 1,
                variantBestMoveUci = null,
                variantPvPreviews = emptyList(),
            )
        }
        analyzeVariantPosition(updated.currentFen())
    }

    fun variantStepBack() {
        val v = _uiState.value.variant ?: return
        if (!v.canStepBack) {
            returnToMainline()
            return
        }
        val next = v.stepBack()
        board = next.currentBoard()
        _uiState.update {
            it.copy(
                variant = next,
                boardVersion = it.boardVersion + 1,
            )
        }
        analyzeVariantPosition(next.currentFen())
    }

    fun variantStepForward() {
        val v = _uiState.value.variant ?: return
        if (!v.canStepForward) return
        val next = v.stepForward()
        board = next.currentBoard()
        _uiState.update {
            it.copy(
                variant = next,
                boardVersion = it.boardVersion + 1,
            )
        }
        analyzeVariantPosition(next.currentFen())
    }

    fun returnToMainline() {
        val anchor = _uiState.value.variant?.anchorHistoryIndex ?: _uiState.value.selectedHistoryIndex
        selectHistoryIndex(anchor)
    }

    private fun cancelVariantAnalysis() {
        val job = variantJob
        variantJob = null
        if (job != null && job.isActive) {
            job.cancel()
        }
    }

    private fun analyzeVariantPosition(fen: String) {
        if (!_uiState.value.hasInstalledEngine) return
        cancelVariantAnalysis()
        val engineId = _uiState.value.selectedEngineId
        variantJob = viewModelScope.launch {
            _uiState.update { it.copy(variantAnalyzing = true) }
            val sim = runCatching { ChessBoard.fromFen(fen) }.getOrNull() ?: return@launch
            val res = engineManager.analyzePosition(
                engineId = engineId,
                fen = fen,
                movesUci = emptyList(),
                mode = SearchMode.MoveTime(450),
                multiPv = 2,
            )
            val pv1 = res.lines.firstOrNull { it.multiPv == 1 } ?: res.lines.firstOrNull()
            val whiteCp = GameReviewMath.scoreToWhiteCp(pv1, sim.sideToMove)
            val best = res.bestMove ?: pv1?.pv?.firstOrNull()
            val previews = res.lines.take(2).map { line ->
                val pSim = sim.copy()
                val sans = mutableListOf<String>()
                for (u in line.pv.take(6)) {
                    val r = pSim.makeUciMove(u) ?: break
                    sans.add(r.san)
                }
                val eval = GameReviewMath.formatEvalShort(line, sim.sideToMove)
                if (sans.isEmpty()) eval else "$eval  ${sans.joinToString(" ")}"
            }
            _uiState.update {
                it.copy(
                    variantAnalyzing = false,
                    variantWhiteCp = whiteCp,
                    variantBestMoveUci = best,
                    variantPvPreviews = previews,
                )
            }
        }
    }

    fun currentPositionFen(): String = board.toFen()

    fun addCurrentMoveToDeck() {
        val state = _uiState.value
        val report = state.report ?: return
        val plyIdx = state.selectedHistoryIndex - 1
        val move = report.moves.getOrNull(plyIdx) ?: run {
            _uiState.update { it.copy(feedbackMessage = "Desteye eklemek için bir hamle seçin.") }
            return
        }
        val best = move.bestMoveUci ?: run {
            _uiState.update { it.copy(feedbackMessage = "Bu pozisyonda önerilen en iyi hamle yok.") }
            return
        }
        viewModelScope.launch {
            val existing = userDao.findReviewCard(move.fenBefore, best)
            if (existing != null) {
                _uiState.update { it.copy(feedbackMessage = "Bu pozisyon zaten tekrar destesinde.") }
                return@launch
            }
            userDao.insertReviewCard(
                ReviewCardEntity(
                    fen = move.fenBefore,
                    solutionUci = best,
                    sourceType = "GAME_MISTAKE",
                    label = "${move.moveNumberLabel} ${move.san} (${move.classification.turkishLabel})",
                )
            )
            _uiState.update { it.copy(feedbackMessage = "Pozisyon tekrar destesine eklendi.") }
        }
    }

    fun addAllMistakesToDeck() {
        val report = _uiState.value.report ?: return
        if (report.mistakesAndBlunders.isEmpty()) {
            _uiState.update { it.copy(feedbackMessage = "Eklenecek büyük hata veya gaf bulunmadı.") }
            return
        }
        viewModelScope.launch {
            addMistakesToDeckInternal(report)
        }
    }

    private suspend fun addMistakesToDeckInternal(report: GameReviewReport) {
        var added = 0
        for (move in report.mistakesAndBlunders) {
            val best = move.bestMoveUci ?: continue
            val existing = userDao.findReviewCard(move.fenBefore, best)
            if (existing == null) {
                userDao.insertReviewCard(
                    ReviewCardEntity(
                        fen = move.fenBefore,
                        solutionUci = best,
                        sourceType = "GAME_MISTAKE",
                        label = "${move.moveNumberLabel} ${move.san} (${move.classification.turkishLabel})",
                    )
                )
                added++
            }
        }
        val msg = if (added > 0) {
            "$added hatalı pozisyon tekrar destesine eklendi."
        } else {
            "Tüm hatalar zaten tekrar destesinde."
        }
        _uiState.update { it.copy(feedbackMessage = msg) }
    }

    private fun buildSnapshots(initialFen: String, uciMoves: List<String>): List<ChessBoard> {
        val list = ArrayList<ChessBoard>(uciMoves.size + 1)
        val sim = ChessBoard.fromFen(initialFen)
        list.add(sim.copy())
        for (uci in uciMoves) {
            if (sim.makeUciMove(uci) == null) break
            list.add(sim.copy())
        }
        return list
    }

    override fun onCleared() {
        cancelAnalysis()
        cancelVariantAnalysis()
        super.onCleared()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AnalysisViewModel(container) as T
            }
    }
}
