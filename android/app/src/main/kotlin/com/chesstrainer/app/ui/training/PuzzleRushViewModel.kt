package com.chesstrainer.app.ui.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chesstrainer.app.R
import com.chesstrainer.app.audio.SoundAndHaptics
import com.chesstrainer.app.audio.SoundEvent
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.ChessMove
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.data.content.PuzzleDao
import com.chesstrainer.app.data.content.PuzzleEntity
import com.chesstrainer.app.data.user.ReviewCardEntity
import com.chesstrainer.app.data.user.UserProfileEntity
import com.chesstrainer.app.data.user.UserProgressDao
import com.chesstrainer.app.training.PuzzleRushCurve
import com.chesstrainer.app.training.RushMode
import com.chesstrainer.app.ui.i18n.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RushMissedItem(
    val puzzleId: String,
    val fen: String,
    val solutionUci: String,
    val rating: Int,
)

enum class RushPhase {
    IDLE,
    RUNNING,
    SUMMARY,
}

data class PuzzleRushUiState(
    val phase: RushPhase = RushPhase.IDLE,
    val mode: RushMode = RushMode.THREE_MINUTES,
    val board: ChessBoard = ChessBoard.startpos(),
    val boardVersion: Int = 0,
    val playerSide: PieceColor = PieceColor.WHITE,
    val currentPuzzle: PuzzleEntity? = null,
    val score: Int = 0,
    val streak: Int = 0,
    val bestStreakInRun: Int = 0,
    val livesLeft: Int = 3,
    val remainingSeconds: Int = 180,
    val elapsedSeconds: Int = 0,
    val best3m: Int = 0,
    val best5m: Int = 0,
    val bestSurvival: Int = 0,
    val newRecord: Boolean = false,
    val missedItems: List<RushMissedItem> = emptyList(),
    val missedAddedToDeck: Boolean = false,
    val waitingForOpponent: Boolean = false,
    val feedbackUiText: UiText = UiText.DynamicString(""),
    val feedbackIsError: Boolean = false,
    val targetRatingRange: IntRange = PuzzleRushCurve.targetRatingRange(0),
) {
    fun bestForMode(m: RushMode = mode): Int = when (m) {
        RushMode.THREE_MINUTES -> best3m
        RushMode.FIVE_MINUTES -> best5m
        RushMode.SURVIVAL -> bestSurvival
    }
}

class PuzzleRushViewModel(
    private val puzzleDao: PuzzleDao,
    private val userDao: UserProgressDao,
    private val soundAndHaptics: SoundAndHaptics? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(PuzzleRushUiState())
    val state: StateFlow<PuzzleRushUiState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var solutionMoves: List<String> = emptyList()
    private var moveIndex: Int = 0
    private val seenPuzzleIds = mutableSetOf<String>()
    private var currentFenBeforeUserMove: String = ""
    private var currentFailedAlready: Boolean = false

    init {
        viewModelScope.launch {
            userDao.observeProfile().collect { profile ->
                if (profile != null) {
                    _state.update {
                        it.copy(
                            best3m = profile.rushBest3m,
                            best5m = profile.rushBest5m,
                            bestSurvival = profile.rushBestSurvival,
                        )
                    }
                }
            }
        }
    }

    fun selectMode(mode: RushMode) {
        if (_state.value.phase == RushPhase.RUNNING) return
        _state.update {
            it.copy(
                mode = mode,
                remainingSeconds = mode.durationSeconds ?: 0,
                livesLeft = mode.maxLives,
            )
        }
    }

    fun startRun(mode: RushMode = _state.value.mode) {
        timerJob?.cancel()
        seenPuzzleIds.clear()
        solutionMoves = emptyList()
        moveIndex = 0
        currentFailedAlready = false

        _state.value = _state.value.copy(
            phase = RushPhase.RUNNING,
            mode = mode,
            score = 0,
            streak = 0,
            bestStreakInRun = 0,
            livesLeft = mode.maxLives,
            remainingSeconds = mode.durationSeconds ?: 0,
            elapsedSeconds = 0,
            newRecord = false,
            missedItems = emptyList(),
            missedAddedToDeck = false,
            feedbackUiText = UiText.StringResource(R.string.rush_go_prompt),
            feedbackIsError = false,
            targetRatingRange = PuzzleRushCurve.targetRatingRange(0),
        )

        startTimer(mode)
        viewModelScope.launch { loadNextPuzzle() }
    }

    fun stopAndFinish() {
        if (_state.value.phase == RushPhase.RUNNING) {
            finishRun()
        }
    }

    fun returnToIdle() {
        timerJob?.cancel()
        _state.update {
            it.copy(
                phase = RushPhase.IDLE,
                feedbackUiText = UiText.DynamicString(""),
                feedbackIsError = false,
            )
        }
    }

    private fun startTimer(mode: RushMode) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_state.value.phase == RushPhase.RUNNING) {
                delay(1000L)
                if (_state.value.phase != RushPhase.RUNNING) break
                if (mode.durationSeconds != null) {
                    val nextRem = (_state.value.remainingSeconds - 1).coerceAtLeast(0)
                    _state.update {
                        it.copy(
                            remainingSeconds = nextRem,
                            elapsedSeconds = it.elapsedSeconds + 1,
                        )
                    }
                    if (nextRem <= 0) {
                        finishRun()
                        break
                    }
                } else {
                    _state.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                }
            }
        }
    }

    private suspend fun loadNextPuzzle() {
        val currentScore = _state.value.score
        val range = PuzzleRushCurve.targetRatingRange(currentScore)
        var picked: PuzzleEntity?

        val candidates = puzzleDao.getRandomPuzzlesInRange(range.first, range.last, limit = 25)
        picked = candidates.firstOrNull { it.id !in seenPuzzleIds }

        if (picked == null) {
            val wider = puzzleDao.getRandomPuzzlesInRange(
                (range.first - 200).coerceAtLeast(600),
                (range.last + 250).coerceAtMost(2800),
                limit = 30,
            )
            picked = wider.firstOrNull { it.id !in seenPuzzleIds } ?: wider.firstOrNull()
        }

        if (picked == null) {
            finishRun()
            return
        }

        seenPuzzleIds += picked.id
        val board = runCatching { ChessBoard.fromFen(picked.fen) }.getOrNull()
        if (board == null) {
            loadNextPuzzle()
            return
        }
        val moves = picked.moves.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (moves.size < 2) {
            loadNextPuzzle()
            return
        }

        val setupPlayed = board.makeUciMove(moves.first())
        if (setupPlayed == null) {
            loadNextPuzzle()
            return
        }

        solutionMoves = moves
        moveIndex = 1
        currentFailedAlready = false
        currentFenBeforeUserMove = board.toFen()

        _state.update {
            it.copy(
                board = board,
                boardVersion = it.boardVersion + 1,
                playerSide = board.sideToMove,
                currentPuzzle = picked,
                waitingForOpponent = false,
                targetRatingRange = range,
                feedbackUiText = UiText.StringResource(
                    if (board.sideToMove == PieceColor.WHITE) R.string.rush_white_to_move
                    else R.string.rush_black_to_move
                ),
                feedbackIsError = false,
            )
        }
    }

    fun onUserMove(move: ChessMove) {
        val st = _state.value
        if (st.phase != RushPhase.RUNNING || st.waitingForOpponent) return
        val expected = solutionMoves.getOrNull(moveIndex) ?: return
        val playedUci = move.toUci()

        val board = st.board
        if (playedUci != expected) {
            val newLives = (st.livesLeft - 1).coerceAtLeast(0)
            val puzzle = st.currentPuzzle
            val missedList = if (puzzle != null && !currentFailedAlready) {
                st.missedItems + RushMissedItem(
                    puzzleId = puzzle.id,
                    fen = currentFenBeforeUserMove,
                    solutionUci = expected,
                    rating = puzzle.rating,
                )
            } else {
                st.missedItems
            }
            currentFailedAlready = true
            soundAndHaptics?.play(SoundEvent.LOW_TIME)

            _state.update {
                it.copy(
                    livesLeft = newLives,
                    streak = 0,
                    missedItems = missedList,
                    feedbackUiText = UiText.StringResource(R.string.rush_wrong_answer, expected),
                    feedbackIsError = true,
                    waitingForOpponent = true,
                )
            }

            if (newLives <= 0) {
                viewModelScope.launch {
                    delay(450L)
                    finishRun()
                }
            } else {
                viewModelScope.launch {
                    delay(500L)
                    if (_state.value.phase == RushPhase.RUNNING) loadNextPuzzle()
                }
            }
            return
        }

        val rec = board.makeMove(move)
        val isCapture = rec.san.contains('x')
        val isCheck = board.inCheck(board.sideToMove)
        soundAndHaptics?.playForMove(
            isCapture = isCapture,
            isCastle = move.isCastle,
            isPromotion = move.promotion != null,
            isCheck = isCheck,
            isGameOver = board.status().isGameOver,
        )

        moveIndex++
        if (moveIndex >= solutionMoves.size || board.status().isGameOver) {
            val newScore = st.score + 1
            val newStreak = st.streak + 1
            val newBestStreak = maxOf(st.bestStreakInRun, newStreak)
            _state.update {
                it.copy(
                    boardVersion = it.boardVersion + 1,
                    score = newScore,
                    streak = newStreak,
                    bestStreakInRun = newBestStreak,
                    feedbackUiText = UiText.StringResource(R.string.rush_great_plus_one),
                    feedbackIsError = false,
                    waitingForOpponent = true,
                )
            }
            viewModelScope.launch {
                delay(240L)
                if (_state.value.phase == RushPhase.RUNNING) loadNextPuzzle()
            }
        } else {
            _state.update {
                it.copy(
                    boardVersion = it.boardVersion + 1,
                    waitingForOpponent = true,
                    feedbackUiText = UiText.StringResource(R.string.rush_continue),
                    feedbackIsError = false,
                )
            }
            viewModelScope.launch {
                delay(220L)
                if (_state.value.phase != RushPhase.RUNNING) return@launch
                val reply = solutionMoves.getOrNull(moveIndex)
                if (reply != null && board.makeUciMove(reply) != null) {
                    moveIndex++
                    currentFenBeforeUserMove = board.toFen()
                    _state.update {
                        it.copy(
                            boardVersion = it.boardVersion + 1,
                            waitingForOpponent = false,
                        )
                    }
                } else {
                    loadNextPuzzle()
                }
            }
        }
    }

    fun addMissedToReviewDeck() {
        val items = _state.value.missedItems
        if (items.isEmpty() || _state.value.missedAddedToDeck) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            for (item in items) {
                val existing = userDao.findReviewCard(item.fen, item.solutionUci)
                if (existing == null) {
                    userDao.insertReviewCard(
                        ReviewCardEntity(
                            fen = item.fen,
                            solutionUci = item.solutionUci,
                            sourceType = "PUZZLE",
                            label = "Rush #${item.puzzleId} (${item.rating})",
                            nextReviewEpochMs = now,
                        )
                    )
                }
            }
            _state.update { it.copy(missedAddedToDeck = true) }
        }
    }

    private fun finishRun() {
        timerJob?.cancel()
        val st = _state.value
        val prevBest = st.bestForMode(st.mode)
        val isNewRecord = st.score > prevBest
        _state.update {
            it.copy(
                phase = RushPhase.SUMMARY,
                waitingForOpponent = false,
                newRecord = isNewRecord,
                best3m = if (st.mode == RushMode.THREE_MINUTES && isNewRecord) st.score else it.best3m,
                best5m = if (st.mode == RushMode.FIVE_MINUTES && isNewRecord) st.score else it.best5m,
                bestSurvival = if (st.mode == RushMode.SURVIVAL && isNewRecord) st.score else it.bestSurvival,
            )
        }
        if (isNewRecord) {
            viewModelScope.launch {
                val profile = userDao.getProfile() ?: UserProfileEntity()
                val updated = when (st.mode) {
                    RushMode.THREE_MINUTES -> profile.copy(rushBest3m = maxOf(profile.rushBest3m, st.score))
                    RushMode.FIVE_MINUTES -> profile.copy(rushBest5m = maxOf(profile.rushBest5m, st.score))
                    RushMode.SURVIVAL -> profile.copy(rushBestSurvival = maxOf(profile.rushBestSurvival, st.score))
                }
                userDao.upsertProfile(updated)
            }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
