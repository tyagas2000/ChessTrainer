package com.chesstrainer.app.ui.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.chesstrainer.app.ui.theme.ChessGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RepertoireTab(val label: String) {
    STUDY("Çalış"),
    LINES("Hatlarım"),
    ADD("Ekle"),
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
    val studyFeedback: String = "",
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
    val addMessage: String = "",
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
        _state.update { it.copy(activeTab = tab, addMessage = "", addIsError = false) }
    }

    fun addStarterPack(preset: StarterRepertoirePreset) {
        viewModelScope.launch {
            val exists = userDao.findRepertoireLine(preset.name, preset.side, preset.uciMoves)
            if (exists == null) {
                val id = userDao.insertRepertoireLine(RepertoirePresets.toEntity(preset))
                val inserted = RepertoirePresets.toEntity(preset).copy(id = id)
                if (_state.value.activeLine == null) {
                    startLine(inserted, switchToStudy = true)
                }
            }
        }
    }

    fun addAllStarters() {
        viewModelScope.launch {
            var firstInserted: RepertoireLineEntity? = null
            for (preset in RepertoirePresets.STARTERS) {
                val exists = userDao.findRepertoireLine(preset.name, preset.side, preset.uciMoves)
                if (exists == null) {
                    val entity = RepertoirePresets.toEntity(preset)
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
                _state.update { it.copy(activeLine = null, studyCompleted = false, studyFeedback = "") }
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
                        studyFeedback = "Henüz kayıtlı açılış hattı yok. Başlangıç paketlerini ekleyebilirsin.",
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
                studyFeedback = "Sıra sende: ${line.name}",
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
            _state.update { it.copy(studyWaitingOpponent = true, studyFeedback = "Rakip oynuyor...") }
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
                        studyFeedback = if (nextIdx >= it.studyMoves.size) "" else "Doğru devam hamlesini oyna",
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
                    studyFeedback = "Tekrar dene! Beklenen hamle: $san",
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
                studyFeedback = "Doğru!",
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
                studyFeedback = if (cleanRun) {
                    "Kusursuz! Sonraki tekrar: ${updated.intervalDays} gün sonra."
                } else {
                    "Hat tamamlandı. Hata yapıldığı için yakında tekrar edilecek."
                },
                studyFeedbackIsError = false,
            )
        }
        viewModelScope.launch {
            userDao.updateRepertoireLine(updated)
        }
    }

    // --- Add custom line ---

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
                addMessage = "Açılış seçildi: ${opening.eco} ${opening.name}",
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
                addMessage = "",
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
            _state.update { it.copy(addMessage = "Lütfen bir hat adı gir.", addIsError = true) }
            return
        }
        if (rawMoves.isEmpty()) {
            _state.update { it.copy(addMessage = "Lütfen PGN/UCI gir veya tahtada hamle oyna.", addIsError = true) }
            return
        }

        val parsedUci: List<String>? = parseFlexibleMoves(rawMoves)
        if (parsedUci.isNullOrEmpty()) {
            _state.update { it.copy(addMessage = "Hamleler ayrıştırılamadı. Geçerli PGN veya UCI gir.", addIsError = true) }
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
                    addMessage = "Kaydedildi: ${saved.name}",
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
