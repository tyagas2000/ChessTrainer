package com.chesstrainer.app.ui.training

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chesstrainer.app.R
import com.chesstrainer.app.audio.SoundAndHaptics
import com.chesstrainer.app.audio.SoundEvent
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.ChessMove
import com.chesstrainer.app.chess.PgnParser
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.data.content.OpeningDao
import com.chesstrainer.app.data.content.OpeningEntity
import com.chesstrainer.app.data.user.RepertoireLineEntity
import com.chesstrainer.app.data.user.UserProgressDao
import com.chesstrainer.app.training.RepertoirePresets
import com.chesstrainer.app.training.RepertoireSm2
import com.chesstrainer.app.training.StarterRepertoirePreset
import com.chesstrainer.app.ui.components.BoardArrow
import com.chesstrainer.app.ui.i18n.UiText
import com.chesstrainer.app.ui.theme.ChessGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RepertoireTab(@param:StringRes val labelRes: Int) {
    STUDY(R.string.rep_tab_study),
    LINES(R.string.rep_tab_lines),
    ADD(R.string.rep_tab_add),
}

data class RepertoireUiState(
    val activeTab: RepertoireTab = RepertoireTab.STUDY,
    val lines: List<RepertoireLineEntity> = emptyList(),
    val dueCount: Int = 0,
    // Study state
    val activeLine: RepertoireLineEntity? = null,
    val studyBoard: ChessBoard = ChessBoard.startpos(),
    val studyBoardVersion: Int = 0,
    val studyMoveIndex: Int = 0,
    val studyMoves: List<String> = emptyList(),
    val studyCleanRun: Boolean = true,
    val studyCompleted: Boolean = false,
    val studyWaitingOpponent: Boolean = false,
    val studyHintArrow: BoardArrow? = null,
    val studyFeedbackUiText: UiText = UiText.DynamicString(""),
    val studyFeedbackIsError: Boolean = false,
    // Add line state
    val ecoQuery: String = "",
    val ecoResults: List<OpeningEntity> = emptyList(),
    val draftName: String = "",
    val draftEco: String = "",
    val draftSide: PieceColor = PieceColor.WHITE,
    val draftText: String = "",
    val recordBoard: ChessBoard = ChessBoard.startpos(),
    val recordBoardVersion: Int = 0,
    val addMessageUiText: UiText = UiText.DynamicString(""),
    val addIsError: Boolean = false,
) {
    val studyPlayerSide: PieceColor
        get() = if (activeLine?.side.equals("BLACK", ignoreCase = true)) PieceColor.BLACK else PieceColor.WHITE
}

class RepertoireViewModel(
    private val userDao: UserProgressDao,
    private val openingDao: OpeningDao,
    private val soundAndHaptics: SoundAndHaptics? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(RepertoireUiState())
    val state: StateFlow<RepertoireUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            userDao.observeRepertoireLines().collect { lines ->
                val now = System.currentTimeMillis()
                val due = lines.count { it.nextReviewEpochMs <= now }
                _state.update { it.copy(lines = lines, dueCount = due) }
                if (_state.value.activeLine == null && lines.isNotEmpty()) {
                    val next = lines.minByOrNull { it.nextReviewEpochMs }
                    if (next != null) startLine(next, switchToStudy = false)
                }
            }
        }
    }

    fun selectTab(tab: RepertoireTab) {
        _state.update { it.copy(activeTab = tab, addMessageUiText = UiText.DynamicString(""), addIsError = false) }
    }

    fun addStarterPack(preset: StarterRepertoirePreset, localizedName: String) {
        viewModelScope.launch {
            val exists = userDao.findRepertoireLine(localizedName, preset.side, preset.uciMoves)
            if (exists == null) {
                val entity = RepertoirePresets.toEntity(preset, localizedName = localizedName)
                val id = userDao.insertRepertoireLine(entity)
                val inserted = entity.copy(id = id)
                if (_state.value.activeLine == null) {
                    startLine(inserted, switchToStudy = true)
                }
            }
        }
    }

    fun addAllStarters(localizedNamesById: Map<String, String>) {
        viewModelScope.launch {
            var firstInserted: RepertoireLineEntity? = null
            for (preset in RepertoirePresets.STARTERS) {
                val name = localizedNamesById[preset.id] ?: preset.id
                val exists = userDao.findRepertoireLine(name, preset.side, preset.uciMoves)
                if (exists == null) {
                    val entity = RepertoirePresets.toEntity(preset, localizedName = name)
                    val id = userDao.insertRepertoireLine(entity)
                    if (firstInserted == null) firstInserted = entity.copy(id = id)
                }
            }
            if (_state.value.activeLine == null && firstInserted != null) {
                startLine(firstInserted, switchToStudy = true)
            }
        }
    }

    fun deleteLine(line: RepertoireLineEntity) {
        viewModelScope.launch {
            userDao.deleteRepertoireLine(line)
            if (_state.value.activeLine?.id == line.id) {
                _state.update {
                    it.copy(
                        activeLine = null,
                        studyCompleted = false,
                        studyFeedbackUiText = UiText.DynamicString(""),
                    )
                }
            }
        }
    }

    fun loadNextDueLine() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val due = userDao.getNextDueRepertoireLine(now)
                ?: _state.value.lines.minByOrNull { it.nextReviewEpochMs }
            if (due != null) {
                startLine(due, switchToStudy = true)
            } else {
                _state.update {
                    it.copy(
                        activeLine = null,
                        studyFeedbackUiText = UiText.StringResource(R.string.rep_no_lines),
                        studyFeedbackIsError = false,
                    )
                }
            }
        }
    }

    fun startLine(line: RepertoireLineEntity, switchToStudy: Boolean = true) {
        val moves = line.uciMoves.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val board = ChessBoard.startpos()
        _state.update {
            it.copy(
                activeTab = if (switchToStudy) RepertoireTab.STUDY else it.activeTab,
                activeLine = line,
                studyBoard = board,
                studyBoardVersion = it.studyBoardVersion + 1,
                studyMoveIndex = 0,
                studyMoves = moves,
                studyCleanRun = true,
                studyCompleted = false,
                studyWaitingOpponent = false,
                studyHintArrow = null,
                studyFeedbackUiText = UiText.StringResource(R.string.rep_your_turn, line.name),
                studyFeedbackIsError = false,
            )
        }
        maybeAutoPlayOpponent()
    }

    private fun maybeAutoPlayOpponent() {
        val st = _state.value
        val line = st.activeLine ?: return
        if (st.studyCompleted) return
        if (st.studyMoveIndex >= st.studyMoves.size) {
            finishCurrentLine(line, st.studyCleanRun)
            return
        }
        val board = st.studyBoard
        if (board.sideToMove != st.studyPlayerSide) {
            val oppUci = st.studyMoves[st.studyMoveIndex]
            _state.update {
                it.copy(
                    studyWaitingOpponent = true,
                    studyFeedbackUiText = UiText.StringResource(R.string.rep_opponent_playing),
                )
            }
            viewModelScope.launch {
                delay(320L)
                if (_state.value.activeLine?.id != line.id) return@launch
                val rec = board.makeUciMove(oppUci)
                if (rec == null) {
                    finishCurrentLine(line, st.studyCleanRun)
                    return@launch
                }
                val isCapture = rec.san.contains('x')
                soundAndHaptics?.playForMove(
                    isCapture = isCapture,
                    isCastle = rec.move.isCastle,
                    isPromotion = rec.move.promotion != null,
                    isCheck = board.inCheck(board.sideToMove),
                    isGameOver = board.status().isGameOver,
                )
                val nextIdx = st.studyMoveIndex + 1
                _state.update {
                    it.copy(
                        studyBoardVersion = it.studyBoardVersion + 1,
                        studyMoveIndex = nextIdx,
                        studyWaitingOpponent = false,
                        studyHintArrow = null,
                        studyFeedbackUiText = if (nextIdx >= it.studyMoves.size) {
                            UiText.DynamicString("")
                        } else {
                            UiText.StringResource(R.string.rep_play_continuation)
                        },
                        studyFeedbackIsError = false,
                    )
                }
                if (nextIdx >= st.studyMoves.size) {
                    finishCurrentLine(line, _state.value.studyCleanRun)
                }
            }
        }
    }

    fun onStudyMove(move: ChessMove) {
        val st = _state.value
        val line = st.activeLine ?: return
        if (st.studyCompleted || st.studyWaitingOpponent) return
        val expected = st.studyMoves.getOrNull(st.studyMoveIndex) ?: return
        val board = st.studyBoard

        if (move.toUci() != expected) {
            val expectedMove = board.parseUciMove(expected)
            val san = board.sanForUci(expected) ?: expected
            soundAndHaptics?.play(SoundEvent.LOW_TIME)
            _state.update {
                it.copy(
                    studyCleanRun = false,
                    studyHintArrow = expectedMove?.let { m -> BoardArrow(m.from, m.to, ChessGreen) },
                    studyFeedbackUiText = UiText.StringResource(R.string.rep_retry_expected, san),
                    studyFeedbackIsError = true,
                )
            }
            return
        }

        val rec = board.makeMove(move)
        soundAndHaptics?.playForMove(
            isCapture = rec.san.contains('x'),
            isCastle = move.isCastle,
            isPromotion = move.promotion != null,
            isCheck = board.inCheck(board.sideToMove),
            isGameOver = board.status().isGameOver,
        )
        val nextIdx = st.studyMoveIndex + 1
        _state.update {
            it.copy(
                studyBoardVersion = it.studyBoardVersion + 1,
                studyMoveIndex = nextIdx,
                studyHintArrow = null,
                studyFeedbackUiText = UiText.StringResource(R.string.rep_correct),
                studyFeedbackIsError = false,
            )
        }
        if (nextIdx >= st.studyMoves.size) {
            finishCurrentLine(line, _state.value.studyCleanRun)
        } else {
            maybeAutoPlayOpponent()
        }
    }

    private fun finishCurrentLine(line: RepertoireLineEntity, cleanRun: Boolean) {
        soundAndHaptics?.play(SoundEvent.GAME_END)
        val updated = RepertoireSm2.applyResult(line, cleanRun)
        _state.update {
            it.copy(
                activeLine = updated,
                studyCompleted = true,
                studyWaitingOpponent = false,
                studyHintArrow = null,
                studyFeedbackUiText = if (cleanRun) {
                    UiText.StringResource(R.string.rep_completed_clean, updated.intervalDays)
                } else {
                    UiText.StringResource(R.string.rep_completed_mistakes)
                },
                studyFeedbackIsError = false,
            )
        }
        viewModelScope.launch {
            userDao.updateRepertoireLine(updated)
        }
    }

    fun updateEcoQuery(q: String) {
        _state.update { it.copy(ecoQuery = q) }
        val trimmed = q.trim()
        if (trimmed.length < 2) {
            _state.update { it.copy(ecoResults = emptyList()) }
            return
        }
        viewModelScope.launch {
            val found = openingDao.searchOpenings(trimmed, limit = 20)
            _state.update { it.copy(ecoResults = found) }
        }
    }

    fun applyOpeningSelection(opening: OpeningEntity) {
        val board = ChessBoard.startpos()
        val tokens = opening.uci.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        for (uci in tokens) {
            if (board.makeUciMove(uci) == null) break
        }
        _state.update {
            it.copy(
                draftName = opening.name,
                draftEco = opening.eco,
                draftText = opening.uci,
                recordBoard = board,
                recordBoardVersion = it.recordBoardVersion + 1,
                ecoResults = emptyList(),
                addMessageUiText = UiText.StringResource(R.string.rep_selected_opening, opening.eco, opening.name),
                addIsError = false,
            )
        }
    }

    fun updateDraftName(name: String) = _state.update { it.copy(draftName = name) }
    fun updateDraftEco(eco: String) = _state.update { it.copy(draftEco = eco) }
    fun updateDraftSide(side: PieceColor) = _state.update { it.copy(draftSide = side) }
    fun updateDraftText(text: String) = _state.update { it.copy(draftText = text) }

    fun onRecordBoardMove(move: ChessMove) {
        val board = _state.value.recordBoard
        board.makeMove(move)
        val uciList = board.moveHistory.joinToString(" ") { it.uci }
        _state.update {
            it.copy(
                recordBoardVersion = it.recordBoardVersion + 1,
                draftText = uciList,
                addMessageUiText = UiText.DynamicString(""),
                addIsError = false,
            )
        }
    }

    fun undoRecordMove() {
        val board = _state.value.recordBoard
        if (!board.canUndo()) return
        board.undo()
        val uciList = board.moveHistory.joinToString(" ") { it.uci }
        _state.update {
            it.copy(
                recordBoardVersion = it.recordBoardVersion + 1,
                draftText = uciList,
            )
        }
    }

    fun resetRecordBoard() {
        _state.update {
            it.copy(
                recordBoard = ChessBoard.startpos(),
                recordBoardVersion = it.recordBoardVersion + 1,
                draftText = "",
            )
        }
    }

    fun saveCustomLine() {
        val st = _state.value
        val name = st.draftName.trim()
        val rawMoves = st.draftText.trim()
        if (name.isEmpty()) {
            _state.update {
                it.copy(
                    addMessageUiText = UiText.StringResource(R.string.rep_error_name_required),
                    addIsError = true,
                )
            }
            return
        }
        if (rawMoves.isEmpty()) {
            _state.update {
                it.copy(
                    addMessageUiText = UiText.StringResource(R.string.rep_error_moves_required),
                    addIsError = true,
                )
            }
            return
        }

        val parsedUci: List<String>? = parseFlexibleMoves(rawMoves)
        if (parsedUci.isNullOrEmpty()) {
            _state.update {
                it.copy(
                    addMessageUiText = UiText.StringResource(R.string.rep_error_parse_moves),
                    addIsError = true,
                )
            }
            return
        }

        val entity = RepertoireLineEntity(
            name = name,
            side = if (st.draftSide == PieceColor.BLACK) "BLACK" else "WHITE",
            eco = st.draftEco.trim().uppercase(),
            uciMoves = parsedUci.joinToString(" "),
            nextReviewEpochMs = System.currentTimeMillis(),
        )

        viewModelScope.launch {
            val id = userDao.insertRepertoireLine(entity)
            val saved = entity.copy(id = id)
            _state.update {
                it.copy(
                    draftName = "",
                    draftEco = "",
                    draftText = "",
                    recordBoard = ChessBoard.startpos(),
                    recordBoardVersion = it.recordBoardVersion + 1,
                    addMessageUiText = UiText.StringResource(R.string.rep_saved_msg, saved.name),
                    addIsError = false,
                )
            }
            startLine(saved, switchToStudy = true)
        }
    }

    private fun parseFlexibleMoves(raw: String): List<String>? {
        val tokens = raw.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isNotEmpty() && tokens.all { it.matches(Regex("^[a-h][1-8][a-h][1-8][qrbn]?$")) }) {
            val board = ChessBoard.startpos()
            val out = mutableListOf<String>()
            for (uci in tokens) {
                val rec = board.makeUciMove(uci) ?: return null
                out += rec.uci
            }
            return out
        }
        return PgnParser.parse(raw).getOrNull()?.uciMoves
    }
}
