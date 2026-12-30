package com.chesstrainer.app.ui.puzzle

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chesstrainer.app.AppContainer
import com.chesstrainer.app.R
import com.chesstrainer.app.analysis.Sm2Scheduler
import com.chesstrainer.app.audio.SoundEvent
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.ChessMove
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.data.content.PuzzleEntity
import com.chesstrainer.app.data.user.PuzzleAttemptEntity
import com.chesstrainer.app.data.user.ReviewCardEntity
import com.chesstrainer.app.data.user.UserProfileEntity
import com.chesstrainer.app.ui.i18n.UiText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

enum class PuzzleRatingRange(
    val fallbackLabel: String,
    @param:StringRes val labelRes: Int?,
    val min: Int?,
    val max: Int?,
) {
    NEAR_ME("Near My Rating", R.string.puzzle_range_near, null, null),
    R800_1200("800–1200", null, 800, 1199),
    R1200_1600("1200–1600", null, 1200, 1599),
    R1600_2000("1600–2000", null, 1600, 1999),
    R2000_2500("2000–2500", null, 2000, 2500),
}

data class ThemeOption(val key: String?, @param:StringRes val labelRes: Int)

val PUZZLE_THEMES = listOf(
    ThemeOption(null, R.string.common_all),
    ThemeOption("fork", R.string.theme_fork),
    ThemeOption("pin", R.string.theme_pin),
    ThemeOption("mateIn1", R.string.theme_mate_in_1),
    ThemeOption("mateIn2", R.string.theme_mate_in_2),
    ThemeOption("endgame", R.string.theme_endgame),
    ThemeOption("sacrifice", R.string.theme_sacrifice),
    ThemeOption("skewer", R.string.theme_skewer),
    ThemeOption("discoveredAttack", R.string.theme_discovered_attack),
    ThemeOption("backRankMate", R.string.theme_back_rank_mate),
    ThemeOption("deflection", R.string.theme_deflection),
)

enum class PuzzleMode {
    PUZZLES,
    REVIEW_DECK,
}

enum class PuzzleFeedback {
    NONE,
    YOUR_TURN,
    WRONG,
    SOLVED,
    SHOWED_SOLUTION,
}

data class PuzzleUiState(
    val mode: PuzzleMode = PuzzleMode.PUZZLES,
    val dueReviewCount: Int = 0,
    val currentReviewCard: ReviewCardEntity? = null,
    val boardVersion: Int = 0,
    val flipped: Boolean = false,
    val loading: Boolean = false,
    val currentPuzzle: PuzzleEntity? = null,
    val solutionMoves: List<String> = emptyList(),
    val moveIndex: Int = 0,
    val feedback: PuzzleFeedback = PuzzleFeedback.NONE,
    val statusUiText: UiText = UiText.DynamicString(""),
    val hintSquare: Int? = null,
    val ratingRange: PuzzleRatingRange = PuzzleRatingRange.NEAR_ME,
    val selectedTheme: String? = null,
    val userRating: Int = 1200,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val solvedCount: Int = 0,
    val failedRecordedForCurrent: Boolean = false,
    val lastRatingDelta: Int? = null,
)

class PuzzleViewModel(private val container: AppContainer) : ViewModel() {
    private val puzzleDao = container.contentDb.puzzleDao()
    private val userDao = container.userDb.userProgressDao()

    var board: ChessBoard = ChessBoard.startpos()
        private set

    private val _uiState = MutableStateFlow(PuzzleUiState())
    val uiState: StateFlow<PuzzleUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val existing = userDao.getProfile()
            if (existing == null) {
                userDao.upsertProfile(UserProfileEntity())
            }
            userDao.observeProfile().collect { profile ->
                if (profile != null) {
                    _uiState.update {
                        it.copy(
                            userRating = profile.puzzleRating,
                            streak = profile.currentStreak,
                            bestStreak = profile.bestStreak,
                            solvedCount = profile.solvedCount,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            userDao.observeDueCount(System.currentTimeMillis()).collect { count ->
                _uiState.update { it.copy(dueReviewCount = count) }
            }
        }
        loadNextPuzzle()
    }

    fun setMode(mode: PuzzleMode) {
        if (_uiState.value.mode == mode &&
            ((mode == PuzzleMode.PUZZLES && _uiState.value.currentPuzzle != null) ||
                (mode == PuzzleMode.REVIEW_DECK && _uiState.value.currentReviewCard != null))
        ) {
            return
        }
        _uiState.update { it.copy(mode = mode, hintSquare = null, lastRatingDelta = null) }
        if (mode == PuzzleMode.REVIEW_DECK) {
            loadNextReviewCard()
        } else {
            loadNextPuzzle()
        }
    }

    fun loadNextItem() {
        if (_uiState.value.mode == PuzzleMode.REVIEW_DECK) loadNextReviewCard() else loadNextPuzzle()
    }

    fun loadNextReviewCard() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, hintSquare = null, lastRatingDelta = null) }
            val now = System.currentTimeMillis()
            val card = userDao.getNextDueCard(now)
            if (card == null) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        currentReviewCard = null,
                        solutionMoves = emptyList(),
                        feedback = PuzzleFeedback.NONE,
                        statusUiText = UiText.StringResource(R.string.puzzle_review_empty),
                    )
                }
                return@launch
            }
            val parsedBoard = runCatching { ChessBoard.fromFen(card.fen) }.getOrNull()
            if (parsedBoard == null) {
                userDao.deleteReviewCard(card)
                loadNextReviewCard()
                return@launch
            }
            val moves = card.solutionUci.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            board = parsedBoard
            val turnColor = UiText.StringResource(
                if (board.sideToMove == PieceColor.WHITE) R.string.common_white else R.string.common_black
            )
            _uiState.update {
                it.copy(
                    boardVersion = it.boardVersion + 1,
                    flipped = board.sideToMove == PieceColor.BLACK,
                    loading = false,
                    currentReviewCard = card,
                    currentPuzzle = null,
                    solutionMoves = moves,
                    moveIndex = 0,
                    feedback = PuzzleFeedback.YOUR_TURN,
                    statusUiText = UiText.StringResource(R.string.puzzle_turn_review, turnColor),
                    hintSquare = null,
                    failedRecordedForCurrent = false,
                    lastRatingDelta = null,
                )
            }
        }
    }

    fun selectRatingRange(range: PuzzleRatingRange) {
        _uiState.update { it.copy(ratingRange = range) }
        loadNextPuzzle()
    }

    fun selectTheme(theme: String?) {
        _uiState.update { it.copy(selectedTheme = theme) }
        loadNextPuzzle()
    }

    fun openWithTheme(themeKey: String) {
        _uiState.update {
            it.copy(
                mode = PuzzleMode.PUZZLES,
                selectedTheme = themeKey,
                ratingRange = PuzzleRatingRange.NEAR_ME,
            )
        }
        loadNextPuzzle()
    }

    fun loadNextPuzzle() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, hintSquare = null, lastRatingDelta = null) }
            val state = _uiState.value
            val (minR, maxR) = when {
                state.ratingRange.min != null && state.ratingRange.max != null ->
                    state.ratingRange.min to state.ratingRange.max
                else -> (state.userRating - 180).coerceAtLeast(800) to (state.userRating + 180).coerceAtMost(2500)
            }

            val puzzle = if (state.selectedTheme != null) {
                puzzleDao.getRandomPuzzleByTheme(state.selectedTheme, minR, maxR)
                    ?: puzzleDao.getRandomPuzzleByTheme(state.selectedTheme, 800, 2500)
            } else {
                puzzleDao.getRandomPuzzle(minR, maxR)
                    ?: puzzleDao.getRandomPuzzle(800, 2500)
            }

            if (puzzle == null) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        currentPuzzle = null,
                        statusUiText = UiText.StringResource(R.string.puzzle_none_found),
                    )
                }
                return@launch
            }

            val moves = puzzle.moves.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            board = ChessBoard.fromFen(puzzle.fen)
            val userColor = board.sideToMove.opposite()

            _uiState.update {
                it.copy(
                    boardVersion = it.boardVersion + 1,
                    flipped = userColor == PieceColor.BLACK,
                    loading = false,
                    currentPuzzle = puzzle,
                    solutionMoves = moves,
                    moveIndex = 0,
                    feedback = PuzzleFeedback.NONE,
                    statusUiText = UiText.StringResource(R.string.puzzle_opponent_playing),
                    hintSquare = null,
                    failedRecordedForCurrent = false,
                    lastRatingDelta = null,
                )
            }

            if (moves.isNotEmpty()) {
                delay(320)
                board.makeUciMove(moves[0])
                val turnColor = UiText.StringResource(
                    if (board.sideToMove == PieceColor.WHITE) R.string.rush_white_to_move
                    else R.string.rush_black_to_move
                )
                _uiState.update {
                    it.copy(
                        boardVersion = it.boardVersion + 1,
                        moveIndex = 1,
                        feedback = PuzzleFeedback.YOUR_TURN,
                        statusUiText = turnColor,
                    )
                }
            }
        }
    }

    fun onUserMove(move: ChessMove) {
        val state = _uiState.value
        if (state.loading ||
            state.feedback == PuzzleFeedback.SOLVED ||
            state.feedback == PuzzleFeedback.SHOWED_SOLUTION
        ) {
            return
        }
        val expected = state.solutionMoves.getOrNull(state.moveIndex) ?: return
        val uci = move.toUci()

        if (uci != expected) {
            val alreadyFailed = state.failedRecordedForCurrent
            container.soundAndHaptics.play(SoundEvent.LOW_TIME)
            _uiState.update {
                it.copy(
                    feedback = PuzzleFeedback.WRONG,
                    statusUiText = UiText.StringResource(R.string.puzzle_wrong_move, uci),
                    failedRecordedForCurrent = true,
                )
            }
            if (!alreadyFailed) {
                if (state.mode == PuzzleMode.REVIEW_DECK && state.currentReviewCard != null) {
                    applyReviewResult(state.currentReviewCard, correct = false)
                } else if (state.currentPuzzle != null) {
                    recordAttempt(state.currentPuzzle, solved = false)
                }
            }
            return
        }

        val rec = board.makeMove(move)
        val nextIdx = state.moveIndex + 1

        if (nextIdx >= state.solutionMoves.size) {
            container.soundAndHaptics.play(SoundEvent.GAME_END)
            val successUiText = UiText.StringResource(
                if (state.mode == PuzzleMode.REVIEW_DECK) R.string.puzzle_review_solved
                else R.string.puzzle_solved
            )
            _uiState.update {
                it.copy(
                    boardVersion = it.boardVersion + 1,
                    moveIndex = nextIdx,
                    hintSquare = null,
                    feedback = PuzzleFeedback.SOLVED,
                    statusUiText = successUiText,
                )
            }
            if (!state.failedRecordedForCurrent) {
                if (state.mode == PuzzleMode.REVIEW_DECK && state.currentReviewCard != null) {
                    applyReviewResult(state.currentReviewCard, correct = true)
                } else if (state.currentPuzzle != null) {
                    recordAttempt(state.currentPuzzle, solved = true)
                }
            }
        } else {
            container.soundAndHaptics.playForMove(
                isCapture = rec.san.contains('x'),
                isCastle = rec.move.isCastle,
                isPromotion = rec.move.promotion != null,
                isCheck = rec.san.contains('+') || rec.san.contains('#'),
                isGameOver = false,
            )
            _uiState.update {
                it.copy(
                    boardVersion = it.boardVersion + 1,
                    moveIndex = nextIdx,
                    hintSquare = null,
                    feedback = PuzzleFeedback.YOUR_TURN,
                    statusUiText = UiText.StringResource(R.string.puzzle_keep_going),
                )
            }
            val replyUci = state.solutionMoves[nextIdx]
            viewModelScope.launch {
                delay(280)
                board.makeUciMove(replyUci)
                _uiState.update {
                    it.copy(
                        boardVersion = it.boardVersion + 1,
                        moveIndex = nextIdx + 1,
                        feedback = PuzzleFeedback.YOUR_TURN,
                        statusUiText = UiText.StringResource(R.string.puzzle_your_turn),
                    )
                }
            }
        }
    }

    fun showHint() {
        val state = _uiState.value
        val expected = state.solutionMoves.getOrNull(state.moveIndex) ?: return
        val parsed = board.parseUciMove(expected) ?: return
        _uiState.update {
            it.copy(
                hintSquare = parsed.from,
                statusUiText = UiText.StringResource(R.string.puzzle_hint_blue),
            )
        }
    }

    fun retryMove() {
        _uiState.update {
            it.copy(
                feedback = PuzzleFeedback.YOUR_TURN,
                statusUiText = UiText.StringResource(R.string.puzzle_retry_prompt),
                hintSquare = null,
            )
        }
    }

    fun showSolution() {
        val state = _uiState.value
        val hasTarget = (state.mode == PuzzleMode.PUZZLES && state.currentPuzzle != null) ||
            (state.mode == PuzzleMode.REVIEW_DECK && state.currentReviewCard != null)
        if (!hasTarget) return
        if (!state.failedRecordedForCurrent) {
            if (state.mode == PuzzleMode.REVIEW_DECK && state.currentReviewCard != null) {
                applyReviewResult(state.currentReviewCard, correct = false)
            } else if (state.currentPuzzle != null) {
                recordAttempt(state.currentPuzzle, solved = false)
            }
        }
        val solutionLabelMoves = if (state.mode == PuzzleMode.REVIEW_DECK) {
            state.solutionMoves
        } else {
            state.solutionMoves.drop(1)
        }
        viewModelScope.launch {
            var idx = state.moveIndex
            while (idx < state.solutionMoves.size) {
                board.makeUciMove(state.solutionMoves[idx])
                idx++
                _uiState.update {
                    it.copy(
                        boardVersion = it.boardVersion + 1,
                        moveIndex = idx,
                        hintSquare = null,
                        feedback = PuzzleFeedback.SHOWED_SOLUTION,
                        statusUiText = UiText.StringResource(
                            R.string.puzzle_solution_prefix,
                            solutionLabelMoves.joinToString(" "),
                        ),
                        failedRecordedForCurrent = true,
                    )
                }
                if (idx < state.solutionMoves.size) delay(450)
            }
        }
    }

    private fun applyReviewResult(card: ReviewCardEntity, correct: Boolean) {
        viewModelScope.launch {
            val updated = Sm2Scheduler.applyReview(card, correct = correct)
            userDao.updateReviewCard(updated)
            _uiState.update {
                it.copy(
                    currentReviewCard = updated,
                    statusUiText = if (correct) {
                        UiText.StringResource(R.string.puzzle_review_next_days, updated.intervalDays)
                    } else {
                        UiText.StringResource(R.string.puzzle_review_reset)
                    },
                )
            }
        }
    }

    private fun recordAttempt(puzzle: PuzzleEntity, solved: Boolean) {
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            val expectedScore = 1.0 / (1.0 + 10.0.pow((puzzle.rating - profile.puzzleRating) / 400.0))
            val actualScore = if (solved) 1.0 else 0.0
            val delta = (24.0 * (actualScore - expectedScore)).roundToInt()
            val newRating = (profile.puzzleRating + delta).coerceIn(600, 3000)
            val newStreak = if (solved) profile.currentStreak + 1 else 0
            val updated = profile.copy(
                puzzleRating = newRating,
                currentStreak = newStreak,
                bestStreak = maxOf(profile.bestStreak, newStreak),
                solvedCount = if (solved) profile.solvedCount + 1 else profile.solvedCount,
                failedCount = if (!solved) profile.failedCount + 1 else profile.failedCount,
            )
            userDao.upsertProfile(updated)
            userDao.insertAttempt(
                PuzzleAttemptEntity(
                    puzzleId = puzzle.id,
                    puzzleRating = puzzle.rating,
                    solved = solved,
                    ratingDelta = delta,
                    themes = puzzle.themes,
                )
            )
            if (!solved) {
                val allMoves = puzzle.moves.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (allMoves.size >= 2) {
                    val setupBoard = runCatching {
                        ChessBoard.fromFen(puzzle.fen).also { it.makeUciMove(allMoves[0]) }
                    }.getOrNull()
                    if (setupBoard != null) {
                        val fenAfterSetup = setupBoard.toFen()
                        val solUci = allMoves.drop(1).joinToString(" ")
                        val existing = userDao.findReviewCard(fenAfterSetup, solUci)
                        if (existing == null) {
                            userDao.insertReviewCard(
                                ReviewCardEntity(
                                    fen = fenAfterSetup,
                                    solutionUci = solUci,
                                    sourceType = "PUZZLE",
                                    label = "Puzzle #${puzzle.id} (${puzzle.rating})",
                                )
                            )
                        }
                    }
                }
            }
            _uiState.update { it.copy(lastRatingDelta = delta) }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PuzzleViewModel(container) as T
            }
    }
}
