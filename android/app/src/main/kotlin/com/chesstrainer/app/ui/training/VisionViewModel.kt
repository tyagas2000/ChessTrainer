package com.chesstrainer.app.ui.training

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chesstrainer.app.audio.SoundAndHaptics
import com.chesstrainer.app.audio.SoundEvent
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.Squares
import com.chesstrainer.app.data.user.UserProfileEntity
import com.chesstrainer.app.data.user.UserProgressDao
import com.chesstrainer.app.training.VisionPerspective
import com.chesstrainer.app.training.VisionScoring
import com.chesstrainer.app.ui.theme.ChessGreen
import com.chesstrainer.app.ui.theme.CoralError
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class VisionPhase {
    IDLE,
    RUNNING,
    SUMMARY,
}

data class VisionUiState(
    val phase: VisionPhase = VisionPhase.IDLE,
    val perspective: VisionPerspective = VisionPerspective.WHITE,
    val flipped: Boolean = false,
    val board: ChessBoard = ChessBoard.startpos(),
    val targetSquare: Int = Squares.of(4, 3),
    val remainingSeconds: Int = VisionScoring.DEFAULT_DURATION_SECONDS,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val bestScore: Int = 0,
    val newRecord: Boolean = false,
    val flashSquare: Pair<Int, Color>? = null,
) {
    val targetLabel: String get() = Squares.toAlgebraic(targetSquare)
    val accuracyLabel: String get() = VisionScoring.formatAccuracy(correctCount, wrongCount)
}

class VisionViewModel(
    private val userDao: UserProgressDao,
    private val soundAndHaptics: SoundAndHaptics? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(VisionUiState())
    val state: StateFlow<VisionUiState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var flashJob: Job? = null

    init {
        viewModelScope.launch {
            userDao.observeProfile().collect { profile ->
                if (profile != null) {
                    _state.update { it.copy(bestScore = profile.visionBestScore) }
                }
            }
        }
    }

    fun selectPerspective(perspective: VisionPerspective) {
        if (_state.value.phase == VisionPhase.RUNNING) return
        _state.update {
            it.copy(
                perspective = perspective,
                flipped = when (perspective) {
                    VisionPerspective.WHITE -> false
                    VisionPerspective.BLACK -> true
                    VisionPerspective.RANDOM -> it.flipped
                },
            )
        }
    }

    fun startRun() {
        timerJob?.cancel()
        flashJob?.cancel()
        val p = _state.value.perspective
        val flipped = when (p) {
            VisionPerspective.WHITE -> false
            VisionPerspective.BLACK -> true
            VisionPerspective.RANDOM -> Random.nextBoolean()
        }
        _state.update {
            it.copy(
                phase = VisionPhase.RUNNING,
                flipped = flipped,
                targetSquare = VisionScoring.nextSquare(null),
                remainingSeconds = VisionScoring.DEFAULT_DURATION_SECONDS,
                correctCount = 0,
                wrongCount = 0,
                newRecord = false,
                flashSquare = null,
            )
        }
        timerJob = viewModelScope.launch {
            while (_state.value.phase == VisionPhase.RUNNING) {
                delay(1000L)
                if (_state.value.phase != VisionPhase.RUNNING) break
                val next = (_state.value.remainingSeconds - 1).coerceAtLeast(0)
                _state.update { it.copy(remainingSeconds = next) }
                if (next <= 0) {
                    finishRun()
                    break
                }
            }
        }
    }

    fun onSquareTapped(sq: Int) {
        val st = _state.value
        if (st.phase != VisionPhase.RUNNING) return
        val isCorrect = sq == st.targetSquare
        flashJob?.cancel()

        if (isCorrect) {
            soundAndHaptics?.play(SoundEvent.MOVE)
            val nextSq = VisionScoring.nextSquare(exclude = st.targetSquare)
            _state.update {
                it.copy(
                    correctCount = it.correctCount + 1,
                    targetSquare = nextSq,
                    flashSquare = sq to ChessGreen,
                )
            }
            flashJob = viewModelScope.launch {
                delay(220L)
                _state.update { it.copy(flashSquare = null) }
            }
        } else {
            soundAndHaptics?.play(SoundEvent.LOW_TIME)
            val correctSq = st.targetSquare
            _state.update {
                it.copy(
                    wrongCount = it.wrongCount + 1,
                    flashSquare = correctSq to CoralError,
                )
            }
            flashJob = viewModelScope.launch {
                delay(320L)
                _state.update { it.copy(flashSquare = null) }
            }
        }
    }

    fun stopAndFinish() {
        if (_state.value.phase == VisionPhase.RUNNING) {
            finishRun()
        }
    }

    fun returnToIdle() {
        timerJob?.cancel()
        flashJob?.cancel()
        _state.update { it.copy(phase = VisionPhase.IDLE, flashSquare = null) }
    }

    private fun finishRun() {
        timerJob?.cancel()
        val st = _state.value
        val isNewRecord = st.correctCount > st.bestScore
        _state.update {
            it.copy(
                phase = VisionPhase.SUMMARY,
                newRecord = isNewRecord,
                bestScore = if (isNewRecord) st.correctCount else it.bestScore,
                flashSquare = null,
            )
        }
        if (isNewRecord) {
            viewModelScope.launch {
                val profile = userDao.getProfile() ?: UserProfileEntity()
                userDao.upsertProfile(
                    profile.copy(visionBestScore = maxOf(profile.visionBestScore, st.correctCount))
                )
            }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        flashJob?.cancel()
        super.onCleared()
    }
}
