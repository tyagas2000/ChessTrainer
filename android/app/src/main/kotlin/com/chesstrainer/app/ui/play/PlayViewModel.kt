package com.chesstrainer.app.ui.play

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chesstrainer.app.AppContainer
import com.chesstrainer.app.R
import com.chesstrainer.app.analysis.CoachHint
import com.chesstrainer.app.analysis.CoachHintGenerator
import com.chesstrainer.app.analysis.GameReviewMath
import com.chesstrainer.app.audio.SoundEvent
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.ChessMove
import com.chesstrainer.app.chess.GameStatus
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.chess.TimeControl
import com.chesstrainer.app.chess.TimeControlPresets
import com.chesstrainer.app.data.user.SavedGameEntity
import com.chesstrainer.app.data.user.UserProfileEntity
import com.chesstrainer.app.engine.EngineInfo
import com.chesstrainer.app.engine.EngineLine
import com.chesstrainer.app.engine.EngineMatchSession
import com.chesstrainer.app.engine.EnginePlayStyle
import com.chesstrainer.app.engine.EngineRegistry
import com.chesstrainer.app.engine.EngineSideConfig
import com.chesstrainer.app.engine.SearchMode
import com.chesstrainer.app.ui.i18n.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class PlayGameMode(@param:StringRes val labelRes: Int) {
    HUMAN_VS_ENGINE(R.string.play_mode_human_vs_engine),
    ENGINE_VS_ENGINE(R.string.play_mode_engine_vs_engine),
}

enum class ColorChoice(@param:StringRes val labelRes: Int) {
    WHITE(R.string.common_white),
    BLACK(R.string.common_black),
    RANDOM(R.string.common_random),
}

enum class ThinkingPreset(
    val fallbackLabel: String,
    @param:StringRes val labelRes: Int?,
    val mode: SearchMode,
) {
    FAST_300("300ms", null, SearchMode.MoveTime(300)),
    ONE_SEC("1 s", R.string.tc_1s, SearchMode.MoveTime(1000)),
    TWO_SEC("2 s", R.string.tc_2s, SearchMode.MoveTime(2000)),
    DEPTH_10("D10", null, SearchMode.Depth(10)),
    DEPTH_14("D14", null, SearchMode.Depth(14)),
}

enum class EngineEloPreset(val label: String, val elo: Int?) {
    ELO_1350("1350", 1350),
    ELO_1600("1600", 1600),
    ELO_1900("1900", 1900),
    ELO_2200("2200", 2200),
    ELO_2500("2500", 2500),
    FULL("Full Strength", null),
}

data class PlayUiState(
    val boardVersion: Int = 0,
    val playerColor: PieceColor = PieceColor.WHITE,
    val flipped: Boolean = false,
    val colorChoice: ColorChoice = ColorChoice.WHITE,
    val thinkingPreset: ThinkingPreset = ThinkingPreset.ONE_SEC,
    val selectedElo: Int? = null, // null = full strength
    val playStyle: EnginePlayStyle = EnginePlayStyle.BALANCED,
    val selectedEngineId: String = EngineRegistry.DEFAULT_ENGINE_ID,
    val engines: List<EngineInfo> = emptyList(),
    val hasInstalledEngine: Boolean = false,
    val isThinking: Boolean = false,
    val status: GameStatus = GameStatus.Ongoing,
    val openingEco: String? = null,
    val openingName: String? = null,
    val sanMoves: List<String> = emptyList(),
    val lastLine: EngineLine? = null,
    val lastWhiteCp: Int = 0,
    val feedbackUiText: UiText? = null,
    val showNewGameSheet: Boolean = false,
    // Timed game state
    val draftTimeControl: TimeControl = TimeControlPresets.BLITZ_3_2,
    val activeTimeControl: TimeControl = TimeControl.Untimed,
    val customMinutes: Int = 5,
    val customIncrementSec: Int = 3,
    val usingCustomTime: Boolean = false,
    val whiteTimeMs: Long = 0L,
    val blackTimeMs: Long = 0L,
    val clockActive: Boolean = false,
    // Layout & material
    val fullWidthBoard: Boolean = false,
    val showEvalBarInPlay: Boolean = false,
    val blindfold: Boolean = false,
    val whiteCapturedText: String = "",
    val blackCapturedText: String = "",
    val materialDiffWhite: Int = 0,
    // Graduated Coach Hint
    val coachHint: CoachHint? = null,
    val coachHintLevel: Int = 0, // 0 = none, 1 = gentle piece highlight, 2 = full arrow
    val coachHintLoading: Boolean = false,
    // Engine vs Engine mode
    val draftGameMode: PlayGameMode = PlayGameMode.HUMAN_VS_ENGINE,
    val activeGameMode: PlayGameMode = PlayGameMode.HUMAN_VS_ENGINE,
    val whiteEngineId: String = EngineRegistry.DEFAULT_ENGINE_ID,
    val whiteElo: Int? = null,
    val whitePlayStyle: EnginePlayStyle = EnginePlayStyle.BALANCED,
    val blackEngineId: String = EngineRegistry.DEFAULT_ENGINE_ID,
    val blackElo: Int? = null,
    val blackPlayStyle: EnginePlayStyle = EnginePlayStyle.BALANCED,
    val draftStartFen: String = "",
    val eveRunning: Boolean = false,
    val evePaused: Boolean = false,
    val eveStarting: Boolean = false,
)

class PlayViewModel(private val container: AppContainer) : ViewModel() {
    private val engineManager = container.engineManager
    private val openingDao = container.contentDb.openingDao()
    private val userDao = container.userDb.userProgressDao()

    var board: ChessBoard = ChessBoard.startpos()
        private set

    private var clockJob: Job? = null
    private var eveLoopJob: Job? = null
    private var eveLinesJob: Job? = null
    private var eveSession: EngineMatchSession? = null
    private var lastTickMs: Long = 0L
    private var lowTimeAlertedWhite = false
    private var lowTimeAlertedBlack = false

    private val _uiState = MutableStateFlow(PlayUiState())
    val uiState: StateFlow<PlayUiState> = _uiState.asStateFlow()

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
            engineManager.isThinking.collect { thinking ->
                _uiState.update { it.copy(isThinking = thinking) }
            }
        }
        viewModelScope.launch {
            engineManager.lines.collect { lines ->
                val line = lines.firstOrNull()
                val cp = if (line != null) GameReviewMath.scoreToWhiteCp(line, board.sideToMove) else _uiState.value.lastWhiteCp
                _uiState.update { it.copy(lastLine = line, lastWhiteCp = cp) }
            }
        }
        viewModelScope.launch {
            userDao.observeProfile().collect { profile ->
                if (profile != null) {
                    _uiState.update {
                        it.copy(
                            selectedEngineId = EngineRegistry.normalizeEngineId(profile.selectedEngineId),
                            fullWidthBoard = profile.fullWidthBoard,
                            showEvalBarInPlay = profile.showEvalBarInPlay,
                        )
                    }
                }
            }
        }
    }

    fun openNewGameDialog() {
        _uiState.update { it.copy(showNewGameSheet = true) }
    }

    fun closeNewGameDialog() {
        _uiState.update { it.copy(showNewGameSheet = false) }
    }

    fun selectColorChoice(choice: ColorChoice) {
        _uiState.update { it.copy(colorChoice = choice) }
    }

    fun selectThinkingPreset(preset: ThinkingPreset) {
        _uiState.update { it.copy(thinkingPreset = preset) }
    }

    fun selectElo(elo: Int?) {
        _uiState.update { it.copy(selectedElo = elo) }
    }

    fun selectPlayStyle(style: EnginePlayStyle) {
        _uiState.update { it.copy(playStyle = style) }
    }

    fun toggleBlindfold() {
        _uiState.update { it.copy(blindfold = !it.blindfold) }
    }

    fun selectDraftGameMode(mode: PlayGameMode) {
        _uiState.update { it.copy(draftGameMode = mode) }
    }

    fun selectWhiteEngine(engineId: String) {
        val target = _uiState.value.engines.firstOrNull { it.id == engineId }
        val clamped = _uiState.value.whiteElo?.let { e ->
            if (target != null && target.supportsEloLimit) e.coerceIn(target.minElo, target.maxElo) else null
        }
        _uiState.update { it.copy(whiteEngineId = engineId, whiteElo = clamped) }
    }

    fun selectWhiteElo(elo: Int?) {
        _uiState.update { it.copy(whiteElo = elo) }
    }

    fun selectWhitePlayStyle(style: EnginePlayStyle) {
        _uiState.update { it.copy(whitePlayStyle = style) }
    }

    fun selectBlackEngine(engineId: String) {
        val target = _uiState.value.engines.firstOrNull { it.id == engineId }
        val clamped = _uiState.value.blackElo?.let { e ->
            if (target != null && target.supportsEloLimit) e.coerceIn(target.minElo, target.maxElo) else null
        }
        _uiState.update { it.copy(blackEngineId = engineId, blackElo = clamped) }
    }

    fun selectBlackElo(elo: Int?) {
        _uiState.update { it.copy(blackElo = elo) }
    }

    fun selectBlackPlayStyle(style: EnginePlayStyle) {
        _uiState.update { it.copy(blackPlayStyle = style) }
    }

    fun updateDraftStartFen(fen: String) {
        _uiState.update { it.copy(draftStartFen = fen) }
    }

    private fun disposeEveSession() {
        eveLoopJob?.cancel()
        eveLoopJob = null
        eveLinesJob?.cancel()
        eveLinesJob = null
        val old = eveSession
        eveSession = null
        old?.dispose()
    }

    fun pauseEngineMatch() {
        val st = _uiState.value
        if (st.activeGameMode != PlayGameMode.ENGINE_VS_ENGINE || !st.eveRunning || st.evePaused) return
        stopClock()
        _uiState.update { it.copy(evePaused = true, isThinking = false) }
        eveLoopJob?.cancel()
        eveLoopJob = null
        viewModelScope.launch {
            eveSession?.stopCurrent()
        }
    }

    fun resumeEngineMatch() {
        val st = _uiState.value
        if (st.activeGameMode != PlayGameMode.ENGINE_VS_ENGINE || !st.eveRunning || !st.evePaused) return
        if (st.status.isGameOver || board.status().isGameOver) return
        val session = eveSession ?: return
        _uiState.update { it.copy(evePaused = false) }
        startClockIfTimed()
        launchEveLoop(session)
    }

    fun stopEngineMatch() {
        stopClock()
        val wasActive = _uiState.value.activeGameMode == PlayGameMode.ENGINE_VS_ENGINE && _uiState.value.eveRunning
        disposeEveSession()
        _uiState.update {
            it.copy(
                eveRunning = false,
                evePaused = false,
                eveStarting = false,
                isThinking = false,
                feedbackUiText = if (wasActive) UiText.StringResource(R.string.eve_stopped_msg) else it.feedbackUiText,
            )
        }
    }

    fun clearCoachHint() {
        _uiState.update { it.copy(coachHint = null, coachHintLevel = 0, coachHintLoading = false) }
    }

    fun requestCoachHint() {
        val st = _uiState.value
        if (st.isThinking || st.coachHintLoading || st.status.isGameOver) return
        if (!st.hasInstalledEngine) {
            _uiState.update { it.copy(feedbackUiText = UiText.StringResource(R.string.play_hint_requires_engine)) }
            return
        }
        // Second click escalates gentle hint -> full arrow hint without re-searching.
        if (st.coachHint != null && st.coachHintLevel == 1) {
            _uiState.update { it.copy(coachHintLevel = 2) }
            return
        }
        val snapshot = board.copy()
        val fen = board.initialFen
        val movesUci = board.moveHistory.map { it.uci }
        val engineId = st.selectedEngineId
        viewModelScope.launch {
            _uiState.update { it.copy(coachHintLoading = true) }
            val res = engineManager.analyzePosition(
                engineId = engineId,
                fen = fen,
                movesUci = movesUci,
                mode = SearchMode.MoveTime(450),
                multiPv = 1,
            )
            val best = res.bestMove ?: res.lines.firstOrNull()?.pv?.firstOrNull()
            val hint = best?.let { CoachHintGenerator.generate(snapshot, it) }
            _uiState.update {
                it.copy(
                    coachHintLoading = false,
                    coachHint = hint,
                    coachHintLevel = if (hint != null) 1 else 0,
                    feedbackUiText = if (hint == null) UiText.StringResource(R.string.play_hint_unavailable) else null,
                )
            }
        }
    }

    fun selectDraftTimeControl(tc: TimeControl) {
        _uiState.update { it.copy(draftTimeControl = tc, usingCustomTime = false) }
    }

    fun selectCustomTimeMode() {
        val st = _uiState.value
        _uiState.update {
            it.copy(
                usingCustomTime = true,
                draftTimeControl = TimeControlPresets.custom(st.customMinutes, st.customIncrementSec),
            )
        }
    }

    fun updateCustomTime(minutes: Int, incrementSec: Int) {
        val m = minutes.coerceIn(1, 180)
        val inc = incrementSec.coerceIn(0, 120)
        _uiState.update {
            it.copy(
                customMinutes = m,
                customIncrementSec = inc,
                usingCustomTime = true,
                draftTimeControl = TimeControlPresets.custom(m, inc),
            )
        }
    }

    fun selectEngine(engineId: String) {
        val target = _uiState.value.engines.firstOrNull { it.id == engineId }
        val clampedElo = _uiState.value.selectedElo?.let { e ->
            if (target != null && target.supportsEloLimit) e.coerceIn(target.minElo, target.maxElo) else null
        }
        _uiState.update { it.copy(selectedEngineId = engineId, selectedElo = clampedElo) }
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(selectedEngineId = engineId))
        }
    }

    fun flipBoard() {
        _uiState.update { it.copy(flipped = !it.flipped) }
    }

    fun toggleFullWidthBoard() {
        val next = !_uiState.value.fullWidthBoard
        _uiState.update { it.copy(fullWidthBoard = next) }
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(fullWidthBoard = next))
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackUiText = null) }
    }

    private fun stopClock() {
        clockJob?.cancel()
        clockJob = null
        _uiState.update { it.copy(clockActive = false) }
    }

    private fun startClockIfTimed() {
        val tc = _uiState.value.activeTimeControl
        if (tc !is TimeControl.Timed || _uiState.value.status.isGameOver) return
        if (clockJob?.isActive == true) return
        lastTickMs = System.nanoTime() / 1_000_000L
        _uiState.update { it.copy(clockActive = true) }
        clockJob = viewModelScope.launch {
            while (isActive) {
                delay(50)
                val now = System.nanoTime() / 1_000_000L
                val elapsed = (now - lastTickMs).coerceAtLeast(0L)
                lastTickMs = now

                val st = _uiState.value
                if (st.status.isGameOver || !st.clockActive) break

                val side = board.sideToMove
                val newW = if (side == PieceColor.WHITE) (st.whiteTimeMs - elapsed).coerceAtLeast(0L) else st.whiteTimeMs
                val newB = if (side == PieceColor.BLACK) (st.blackTimeMs - elapsed).coerceAtLeast(0L) else st.blackTimeMs

                // One-shot low-time warning beep at < 10 seconds.
                if (side == PieceColor.WHITE && newW in 1..10_000L && !lowTimeAlertedWhite) {
                    lowTimeAlertedWhite = true
                    container.soundAndHaptics.play(SoundEvent.LOW_TIME)
                } else if (side == PieceColor.BLACK && newB in 1..10_000L && !lowTimeAlertedBlack) {
                    lowTimeAlertedBlack = true
                    container.soundAndHaptics.play(SoundEvent.LOW_TIME)
                }

                if (newW == 0L || newB == 0L) {
                    val winner = if (newW == 0L) PieceColor.BLACK else PieceColor.WHITE
                    val timeoutStatus = GameStatus.Timeout(winner)
                    _uiState.update {
                        it.copy(
                            whiteTimeMs = newW,
                            blackTimeMs = newB,
                            clockActive = false,
                            status = timeoutStatus,
                            feedbackUiText = timeoutStatus.toUiText(),
                        )
                    }
                    container.soundAndHaptics.play(SoundEvent.GAME_END)
                    if (st.activeGameMode == PlayGameMode.ENGINE_VS_ENGINE) {
                        disposeEveSession()
                        _uiState.update { it.copy(eveRunning = false, evePaused = false, isThinking = false) }
                    } else {
                        engineManager.stop()
                    }
                    saveGameInternal(statusOverride = timeoutStatus)
                    break
                } else {
                    _uiState.update { it.copy(whiteTimeMs = newW, blackTimeMs = newB) }
                }
            }
        }
    }

    private fun applyIncrement(mover: PieceColor) {
        val tc = _uiState.value.activeTimeControl as? TimeControl.Timed ?: return
        if (tc.incrementMs <= 0L) return
        _uiState.update {
            if (mover == PieceColor.WHITE) {
                it.copy(whiteTimeMs = it.whiteTimeMs + tc.incrementMs)
            } else {
                it.copy(blackTimeMs = it.blackTimeMs + tc.incrementMs)
            }
        }
    }

    fun startNewGame() {
        viewModelScope.launch {
            stopClock()
            disposeEveSession()
            engineManager.stop()
            val st = _uiState.value
            if (st.draftGameMode == PlayGameMode.ENGINE_VS_ENGINE) {
                startEngineVsEngineGame(st)
                return@launch
            }
            val resolvedColor = when (st.colorChoice) {
                ColorChoice.WHITE -> PieceColor.WHITE
                ColorChoice.BLACK -> PieceColor.BLACK
                ColorChoice.RANDOM -> if (Random.nextBoolean()) PieceColor.WHITE else PieceColor.BLACK
            }
            val tc = st.draftTimeControl
            val initW = if (tc is TimeControl.Timed) tc.initialMs else 0L
            val initB = if (tc is TimeControl.Timed) tc.initialMs else 0L

            board = ChessBoard.startpos()
            lowTimeAlertedWhite = false
            lowTimeAlertedBlack = false
            _uiState.update {
                it.copy(
                    boardVersion = it.boardVersion + 1,
                    activeGameMode = PlayGameMode.HUMAN_VS_ENGINE,
                    playerColor = resolvedColor,
                    flipped = resolvedColor == PieceColor.BLACK,
                    status = GameStatus.Ongoing,
                    openingEco = null,
                    openingName = null,
                    sanMoves = emptyList(),
                    lastLine = null,
                    lastWhiteCp = 0,
                    showNewGameSheet = false,
                    feedbackUiText = null,
                    activeTimeControl = tc,
                    whiteTimeMs = initW,
                    blackTimeMs = initB,
                    clockActive = false,
                    whiteCapturedText = "",
                    blackCapturedText = "",
                    materialDiffWhite = 0,
                    coachHint = null,
                    coachHintLevel = 0,
                    coachHintLoading = false,
                    eveRunning = false,
                    evePaused = false,
                    eveStarting = false,
                )
            }
            if (_uiState.value.hasInstalledEngine) {
                engineManager.newGame(_uiState.value.selectedEngineId)
                if (resolvedColor == PieceColor.BLACK) {
                    startClockIfTimed()
                    requestEngineMove()
                }
            }
        }
    }

    private fun startEngineVsEngineGame(st: PlayUiState) {
        val fenToUse = st.draftStartFen.trim().ifEmpty { ChessBoard.STARTPOS_FEN }
        val startBoard = runCatching { ChessBoard.fromFen(fenToUse) }.getOrElse {
            _uiState.update { s ->
                s.copy(
                    showNewGameSheet = false,
                    feedbackUiText = UiText.StringResource(R.string.eve_invalid_fen),
                )
            }
            return
        }
        val installed = st.engines.filter { it.isInstalled }
        val whiteInfo = installed.firstOrNull { it.id == st.whiteEngineId } ?: installed.firstOrNull()
        val blackInfo = installed.firstOrNull { it.id == st.blackEngineId } ?: installed.firstOrNull()
        if (whiteInfo == null || blackInfo == null) {
            _uiState.update { s ->
                s.copy(
                    showNewGameSheet = false,
                    feedbackUiText = UiText.StringResource(R.string.play_no_engine_warning),
                )
            }
            return
        }

        val tc = st.draftTimeControl
        val initW = if (tc is TimeControl.Timed) tc.initialMs else 0L
        val initB = if (tc is TimeControl.Timed) tc.initialMs else 0L

        board = startBoard
        lowTimeAlertedWhite = false
        lowTimeAlertedBlack = false
        val (wCap, diffW) = startBoard.capturedPiecesText(PieceColor.WHITE)
        val (bCap, _) = startBoard.capturedPiecesText(PieceColor.BLACK)

        _uiState.update {
            it.copy(
                boardVersion = it.boardVersion + 1,
                activeGameMode = PlayGameMode.ENGINE_VS_ENGINE,
                flipped = false,
                status = startBoard.status(),
                openingEco = null,
                openingName = null,
                sanMoves = emptyList(),
                lastLine = null,
                lastWhiteCp = 0,
                showNewGameSheet = false,
                feedbackUiText = null,
                activeTimeControl = tc,
                whiteTimeMs = initW,
                blackTimeMs = initB,
                clockActive = false,
                whiteCapturedText = wCap,
                blackCapturedText = bCap,
                materialDiffWhite = diffW,
                coachHint = null,
                coachHintLevel = 0,
                coachHintLoading = false,
                eveRunning = false,
                evePaused = false,
                eveStarting = true,
            )
        }

        val session = EngineMatchSession(
            whiteSide = EngineSideConfig(
                info = whiteInfo,
                limitStrength = whiteInfo.supportsEloLimit && st.whiteElo != null,
                uciElo = st.whiteElo ?: 2000,
                playStyle = st.whitePlayStyle,
            ),
            blackSide = EngineSideConfig(
                info = blackInfo,
                limitStrength = blackInfo.supportsEloLimit && st.blackElo != null,
                uciElo = st.blackElo ?: 2000,
                playStyle = st.blackPlayStyle,
            ),
            baseConfig = engineManager.config.value,
        )
        eveSession = session

        viewModelScope.launch {
            val started = session.start()
            if (!started) {
                if (eveSession === session) eveSession = null
                session.dispose()
                _uiState.update {
                    it.copy(
                        eveStarting = false,
                        eveRunning = false,
                        feedbackUiText = UiText.StringResource(R.string.eve_start_failed),
                    )
                }
                return@launch
            }
            eveLinesJob = viewModelScope.launch {
                session.liveLines.collect { lines ->
                    val line = lines.firstOrNull() ?: return@collect
                    val cp = GameReviewMath.scoreToWhiteCp(line, board.sideToMove)
                    _uiState.update { it.copy(lastLine = line, lastWhiteCp = cp) }
                }
            }
            _uiState.update { it.copy(eveStarting = false, eveRunning = true, evePaused = false) }
            startClockIfTimed()
            launchEveLoop(session)
        }
    }

    private fun launchEveLoop(session: EngineMatchSession) {
        eveLoopJob?.cancel()
        eveLoopJob = viewModelScope.launch {
            while (isActive && !session.isDisposed) {
                val st = _uiState.value
                if (!st.eveRunning || st.evePaused || st.status.isGameOver || board.status().isGameOver) {
                    break
                }
                val side = board.sideToMove
                val fen = board.initialFen
                val movesUci = board.moveHistory.map { it.uci }
                val mode = when (val tc = st.activeTimeControl) {
                    is TimeControl.Timed -> SearchMode.Clock(
                        wtimeMs = st.whiteTimeMs.coerceAtLeast(100L),
                        btimeMs = st.blackTimeMs.coerceAtLeast(100L),
                        wincMs = tc.incrementMs,
                        bincMs = tc.incrementMs,
                    )
                    is TimeControl.Untimed -> st.thinkingPreset.mode
                }

                _uiState.update { it.copy(isThinking = true) }
                val result = session.searchMove(side, fen, movesUci, mode)
                _uiState.update { it.copy(isThinking = false) }

                if (!isActive || session.isDisposed || _uiState.value.evePaused || _uiState.value.status.isGameOver) {
                    break
                }
                val best = result.bestMove
                if (best == null) {
                    stopClock()
                    disposeEveSession()
                    _uiState.update {
                        it.copy(
                            eveRunning = false,
                            evePaused = false,
                            feedbackUiText = UiText.StringResource(R.string.eve_no_move),
                        )
                    }
                    break
                }
                val applied = board.makeUciMove(best)
                if (applied == null) {
                    stopClock()
                    disposeEveSession()
                    _uiState.update {
                        it.copy(
                            eveRunning = false,
                            evePaused = false,
                            feedbackUiText = UiText.StringResource(R.string.play_engine_illegal_move, best),
                        )
                    }
                    break
                }
                if (_uiState.value.activeTimeControl is TimeControl.Timed) {
                    applyIncrement(side)
                }
                val afterStatus = board.status()
                container.soundAndHaptics.playForMove(
                    isCapture = applied.san.contains('x'),
                    isCastle = applied.move.isCastle,
                    isPromotion = applied.move.promotion != null,
                    isCheck = applied.san.contains('+') || applied.san.contains('#'),
                    isGameOver = afterStatus.isGameOver,
                )
                syncBoardState()
                if (afterStatus.isGameOver) {
                    stopClock()
                    saveGameInternal(statusOverride = afterStatus)
                    disposeEveSession()
                    _uiState.update { it.copy(eveRunning = false, evePaused = false) }
                    break
                }
                delay(120)
            }
        }
    }

    fun startFromFen(fen: String) {
        viewModelScope.launch {
            stopClock()
            disposeEveSession()
            engineManager.stop()
            val parsedBoard = runCatching { ChessBoard.fromFen(fen) }.getOrNull() ?: return@launch
            val userColor = parsedBoard.sideToMove
            board = parsedBoard
            val (wCap, diffW) = parsedBoard.capturedPiecesText(PieceColor.WHITE)
            val (bCap, _) = parsedBoard.capturedPiecesText(PieceColor.BLACK)
            _uiState.update {
                it.copy(
                    boardVersion = it.boardVersion + 1,
                    activeGameMode = PlayGameMode.HUMAN_VS_ENGINE,
                    playerColor = userColor,
                    flipped = userColor == PieceColor.BLACK,
                    status = parsedBoard.status(),
                    openingEco = null,
                    openingName = null,
                    sanMoves = emptyList(),
                    lastLine = null,
                    showNewGameSheet = false,
                    activeTimeControl = TimeControl.Untimed,
                    whiteTimeMs = 0L,
                    blackTimeMs = 0L,
                    clockActive = false,
                    whiteCapturedText = wCap,
                    blackCapturedText = bCap,
                    materialDiffWhite = diffW,
                    eveRunning = false,
                    evePaused = false,
                    eveStarting = false,
                    feedbackUiText = UiText.StringResource(R.string.play_resumed_from_analysis),
                )
            }
            if (_uiState.value.hasInstalledEngine) {
                engineManager.newGame(_uiState.value.selectedEngineId)
            }
        }
    }

    fun onPlayerMove(move: ChessMove) {
        val state = _uiState.value
        if (state.activeGameMode == PlayGameMode.ENGINE_VS_ENGINE) return
        if (state.isThinking || state.status.isGameOver) return
        if (state.hasInstalledEngine && board.sideToMove != state.playerColor) return

        val mover = board.sideToMove
        val rec = board.makeMove(move)
        clearCoachHint()
        val afterStatus = board.status()
        container.soundAndHaptics.playForMove(
            isCapture = rec.san.contains('x'),
            isCastle = rec.move.isCastle,
            isPromotion = rec.move.promotion != null,
            isCheck = rec.san.contains('+') || rec.san.contains('#'),
            isGameOver = afterStatus.isGameOver,
        )
        if (state.activeTimeControl is TimeControl.Timed) {
            if (state.clockActive) {
                applyIncrement(mover)
            }
            syncBoardState()
            if (!afterStatus.isGameOver) {
                startClockIfTimed()
            } else {
                stopClock()
            }
        } else {
            syncBoardState()
        }

        if (!board.status().isGameOver && _uiState.value.hasInstalledEngine && board.sideToMove != state.playerColor) {
            requestEngineMove()
        }
    }

    fun undoMove() {
        viewModelScope.launch {
            stopClock()
            engineManager.stop()
            if (!board.canUndo()) return@launch
            board.undo()
            if (_uiState.value.hasInstalledEngine &&
                board.sideToMove != _uiState.value.playerColor &&
                board.canUndo()
            ) {
                board.undo()
            }
            syncBoardState()
        }
    }

    private fun requestEngineMove() {
        val state = _uiState.value
        if (!state.hasInstalledEngine || state.status.isGameOver) return
        val fen = board.initialFen
        val movesUci = board.moveHistory.map { it.uci }
        val engineId = state.selectedEngineId
        val selectedEngine = state.engines.firstOrNull { it.id == engineId }
        val limitStrength = selectedEngine?.supportsEloLimit == true && state.selectedElo != null
        val uciElo = state.selectedElo ?: 2000
        val playStyle = if (selectedEngine?.supportsPlayStyle == true) {
            state.playStyle
        } else {
            EnginePlayStyle.BALANCED
        }

        val mode = when (val tc = state.activeTimeControl) {
            is TimeControl.Timed -> SearchMode.Clock(
                wtimeMs = state.whiteTimeMs.coerceAtLeast(100L),
                btimeMs = state.blackTimeMs.coerceAtLeast(100L),
                wincMs = tc.incrementMs,
                bincMs = tc.incrementMs,
            )
            is TimeControl.Untimed -> state.thinkingPreset.mode
        }

        val engineSide = board.sideToMove
        viewModelScope.launch {
            val best = engineManager.getBestMove(
                engineId = engineId,
                fen = fen,
                movesUci = movesUci,
                mode = mode,
                limitStrength = limitStrength,
                uciElo = uciElo,
                playStyle = playStyle,
            )
            if (best != null && !_uiState.value.status.isGameOver && !board.status().isGameOver) {
                val applied = board.makeUciMove(best)
                if (applied != null) {
                    if (_uiState.value.activeTimeControl is TimeControl.Timed) {
                        applyIncrement(engineSide)
                    }
                    container.soundAndHaptics.playForMove(
                        isCapture = applied.san.contains('x'),
                        isCastle = applied.move.isCastle,
                        isPromotion = applied.move.promotion != null,
                        isCheck = applied.san.contains('+') || applied.san.contains('#'),
                        isGameOver = board.status().isGameOver,
                    )
                    syncBoardState()
                    if (board.status().isGameOver) {
                        stopClock()
                    }
                } else {
                    _uiState.update { it.copy(feedbackUiText = UiText.StringResource(R.string.play_engine_illegal_move, best)) }
                }
            }
        }
    }

    private fun syncBoardState() {
        val status = board.status()
        val sanList = board.moveHistory.map { it.san }
        val epd = board.toNormalizedEpd()
        val (wCap, diffW) = board.capturedPiecesText(PieceColor.WHITE)
        val (bCap, _) = board.capturedPiecesText(PieceColor.BLACK)

        _uiState.update {
            it.copy(
                boardVersion = it.boardVersion + 1,
                status = if (it.status is GameStatus.Timeout) it.status else status,
                sanMoves = sanList,
                whiteCapturedText = wCap,
                blackCapturedText = bCap,
                materialDiffWhite = diffW,
            )
        }
        if (status.isGameOver) {
            stopClock()
        }

        if (board.moveHistory.size <= 30) {
            viewModelScope.launch {
                val opening = openingDao.findByEpd(epd)
                if (opening != null) {
                    _uiState.update {
                        it.copy(openingEco = opening.eco, openingName = opening.name)
                    }
                }
            }
        }
    }

    private fun formatSideNames(state: PlayUiState): Pair<String, String> {
        if (state.activeGameMode == PlayGameMode.ENGINE_VS_ENGINE) {
            val wInfo = state.engines.firstOrNull { it.id == state.whiteEngineId }
            val bInfo = state.engines.firstOrNull { it.id == state.blackEngineId }
            val wName = buildString {
                append(wInfo?.displayName ?: "White Engine")
                if (wInfo?.supportsEloLimit == true && state.whiteElo != null) append(" (${state.whiteElo})")
            }
            val bName = buildString {
                append(bInfo?.displayName ?: "Black Engine")
                if (bInfo?.supportsEloLimit == true && state.blackElo != null) append(" (${state.blackElo})")
            }
            return wName to bName
        }
        val engineName = state.engines
            .firstOrNull { it.id == state.selectedEngineId }
            ?.displayName ?: "Engine"
        return if (state.playerColor == PieceColor.WHITE) {
            "Player" to engineName
        } else {
            engineName to "Player"
        }
    }

    fun buildPgn(): String {
        val state = _uiState.value
        val (white, black) = formatSideNames(state)
        return board.exportPgn(
            whiteName = white,
            blackName = black,
            eco = state.openingEco,
            openingName = state.openingName,
            resultOverride = if (state.status is GameStatus.Timeout) state.status.toPgnResult() else null,
        )
    }

    fun saveGameToDb() {
        if (board.moveHistory.isEmpty()) {
            _uiState.update { it.copy(feedbackUiText = UiText.StringResource(R.string.analysis_pgn_empty)) }
            return
        }
        viewModelScope.launch {
            saveGameInternal(statusOverride = null)
            _uiState.update { it.copy(feedbackUiText = UiText.StringResource(R.string.play_game_saved)) }
        }
    }

    private suspend fun saveGameInternal(statusOverride: GameStatus?) {
        if (board.moveHistory.isEmpty()) return
        val state = _uiState.value
        val effectiveStatus = statusOverride ?: state.status
        val (white, black) = formatSideNames(state)
        val pgn = board.exportPgn(
            whiteName = white,
            blackName = black,
            eco = state.openingEco,
            openingName = state.openingName,
            resultOverride = effectiveStatus.toPgnResult(),
        )
        userDao.insertSavedGame(
            SavedGameEntity(
                whiteName = white,
                blackName = black,
                result = effectiveStatus.toPgnResult(),
                eco = state.openingEco.orEmpty(),
                openingName = state.openingName.orEmpty(),
                pgn = pgn,
                uciMoves = board.uciMovesString(),
            )
        )
    }

    override fun onCleared() {
        stopClock()
        disposeEveSession()
        super.onCleared()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PlayViewModel(container) as T
            }
    }
}
