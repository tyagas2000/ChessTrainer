package com.chesstrainer.app.ui.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chesstrainer.app.R
import com.chesstrainer.app.audio.SoundAndHaptics
import com.chesstrainer.app.audio.SoundEvent
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.ChessMove
import com.chesstrainer.app.data.user.CompletedEndgameEntity
import com.chesstrainer.app.data.user.UserProgressDao
import com.chesstrainer.app.engine.EnginePlayStyle
import com.chesstrainer.app.engine.EngineRegistry
import com.chesstrainer.app.engine.SearchMode
import com.chesstrainer.app.engine.UciEngineManager
import com.chesstrainer.app.training.DrillOutcome
import com.chesstrainer.app.training.EndgameCategory
import com.chesstrainer.app.training.EndgameDrill
import com.chesstrainer.app.training.EndgameEvaluator
import com.chesstrainer.app.ui.i18n.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EndgameUiState(
    val selectedCategory: EndgameCategory? = null,
    val completedIds: Set<String> = emptySet(),
    val activeDrill: EndgameDrill? = null,
    val board: ChessBoard = ChessBoard.startpos(),
    val boardVersion: Int = 0,
    val selectedEngineId: String = EngineRegistry.DEFAULT_ENGINE_ID,
    val showHint: Boolean = false,
    val isEngineThinking: Boolean = false,
    val fullMovesPlayed: Int = 0,
    val outcome: DrillOutcome = DrillOutcome.ONGOING,
    val statusUiText: UiText = UiText.DynamicString(""),
)

class EndgameViewModel(
    private val userDao: UserProgressDao,
    private val engineManager: UciEngineManager,
    private val soundAndHaptics: SoundAndHaptics? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(EndgameUiState())
    val state: StateFlow<EndgameUiState> = _state.asStateFlow()

    private var engineJob: Job? = null
    private var pliesPlayed: Int = 0

    init {
        viewModelScope.launch {
            userDao.observeCompletedEndgameIds().collect { ids ->
                _state.update { it.copy(completedIds = ids.toSet()) }
            }
        }
        viewModelScope.launch {
            userDao.observeProfile().collect { profile ->
                if (profile != null) {
                    _state.update { it.copy(selectedEngineId = EngineRegistry.normalizeEngineId(profile.selectedEngineId)) }
                }
            }
        }
    }

    fun selectCategory(category: EndgameCategory?) {
        _state.update { it.copy(selectedCategory = category) }
    }

    fun startDrill(drill: EndgameDrill) {
        engineJob?.cancel()
        pliesPlayed = 0
        val board = ChessBoard.fromFen(drill.fen)
        _state.update {
            it.copy(
                activeDrill = drill,
                board = board,
                boardVersion = it.boardVersion + 1,
                showHint = false,
                isEngineThinking = false,
                fullMovesPlayed = 0,
                outcome = DrillOutcome.ONGOING,
                statusUiText = UiText.StringResource(
                    R.string.endgame_status_start,
                    UiText.StringResource(drill.goal.labelRes),
                ),
            )
        }
        viewModelScope.launch {
            engineManager.stop()
            engineManager.newGame(_state.value.selectedEngineId)
        }
    }

    fun closeDrill() {
        engineJob?.cancel()
        viewModelScope.launch { engineManager.stop() }
        _state.update { it.copy(activeDrill = null, isEngineThinking = false, outcome = DrillOutcome.ONGOING) }
    }

    fun toggleHint() {
        _state.update { it.copy(showHint = !it.showHint) }
    }

    fun resetDrill() {
        _state.value.activeDrill?.let(::startDrill)
    }

    fun undoTurn() {
        val st = _state.value
        val drill = st.activeDrill ?: return
        if (st.isEngineThinking) return
        val board = st.board
        if (board.canUndo()) {
            board.undo()
            pliesPlayed = (pliesPlayed - 1).coerceAtLeast(0)
        }
        if (board.sideToMove != drill.playerSide && board.canUndo()) {
            board.undo()
            pliesPlayed = (pliesPlayed - 1).coerceAtLeast(0)
        }
        _state.update {
            it.copy(
                boardVersion = it.boardVersion + 1,
                fullMovesPlayed = pliesPlayed / 2,
                outcome = DrillOutcome.ONGOING,
                statusUiText = UiText.StringResource(R.string.endgame_status_undone),
            )
        }
    }

    fun onUserMove(move: ChessMove) {
        val st = _state.value
        val drill = st.activeDrill ?: return
        if (st.isEngineThinking || st.outcome != DrillOutcome.ONGOING) return
        val board = st.board
        if (board.sideToMove != drill.playerSide) return

        val rec = board.makeMove(move)
        pliesPlayed++
        val status = board.status()
        soundAndHaptics?.playForMove(
            isCapture = rec.san.contains('x'),
            isCastle = move.isCastle,
            isPromotion = move.promotion != null,
            isCheck = board.inCheck(board.sideToMove),
            isGameOver = status.isGameOver,
        )

        val fullMoves = pliesPlayed / 2
        val eval = EndgameEvaluator.evaluate(drill, status, fullMoves)
        _state.update {
            it.copy(
                boardVersion = it.boardVersion + 1,
                fullMovesPlayed = fullMoves,
                outcome = eval,
            )
        }
        if (eval != DrillOutcome.ONGOING) {
            handleOutcome(drill, eval)
            return
        }

        requestEngineReply(drill)
    }

    private fun requestEngineReply(drill: EndgameDrill) {
        val st = _state.value
        if (!engineManager.hasAnyInstalledEngine()) {
            _state.update {
                it.copy(statusUiText = UiText.StringResource(R.string.endgame_status_no_engine))
            }
            return
        }

        val fen = drill.fen
        val movesUci = st.board.moveHistory.map { it.uci }
        _state.update {
            it.copy(
                isEngineThinking = true,
                statusUiText = UiText.StringResource(R.string.endgame_status_thinking),
            )
        }

        engineJob?.cancel()
        engineJob = viewModelScope.launch {
            val best = engineManager.getBestMove(
                engineId = st.selectedEngineId,
                fen = fen,
                movesUci = movesUci,
                mode = SearchMode.MoveTime(550L),
                limitStrength = false,
                playStyle = EnginePlayStyle.BALANCED,
            )
            if (_state.value.activeDrill?.id != drill.id) return@launch
            if (best == null) {
                _state.update {
                    it.copy(
                        isEngineThinking = false,
                        statusUiText = UiText.StringResource(R.string.endgame_status_no_move),
                    )
                }
                return@launch
            }
            val board = _state.value.board
            val rec = board.makeUciMove(best)
            if (rec != null) {
                pliesPlayed++
                val status = board.status()
                soundAndHaptics?.playForMove(
                    isCapture = rec.san.contains('x'),
                    isCastle = rec.move.isCastle,
                    isPromotion = rec.move.promotion != null,
                    isCheck = board.inCheck(board.sideToMove),
                    isGameOver = status.isGameOver,
                )
                val fullMoves = pliesPlayed / 2
                val outcome = EndgameEvaluator.evaluate(drill, status, fullMoves)
                _state.update {
                    it.copy(
                        boardVersion = it.boardVersion + 1,
                        isEngineThinking = false,
                        fullMovesPlayed = fullMoves,
                        outcome = outcome,
                        statusUiText = if (outcome == DrillOutcome.ONGOING) {
                            UiText.StringResource(R.string.endgame_status_your_turn)
                        } else {
                            it.statusUiText
                        },
                    )
                }
                if (outcome != DrillOutcome.ONGOING) {
                    handleOutcome(drill, outcome)
                }
            } else {
                _state.update { it.copy(isEngineThinking = false) }
            }
        }
    }

    private fun handleOutcome(drill: EndgameDrill, outcome: DrillOutcome) {
        soundAndHaptics?.play(SoundEvent.GAME_END)
        val msg = when (outcome) {
            DrillOutcome.COMPLETED -> UiText.StringResource(
                R.string.endgame_status_completed,
                UiText.StringResource(drill.titleRes),
            )
            DrillOutcome.FAILED -> UiText.StringResource(R.string.endgame_status_failed)
            DrillOutcome.ONGOING -> UiText.DynamicString("")
        }
        _state.update { it.copy(outcome = outcome, statusUiText = msg) }
        if (outcome == DrillOutcome.COMPLETED) {
            viewModelScope.launch {
                userDao.markEndgameCompleted(CompletedEndgameEntity(drill.id))
            }
        }
    }

    override fun onCleared() {
        engineJob?.cancel()
        super.onCleared()
    }
}
