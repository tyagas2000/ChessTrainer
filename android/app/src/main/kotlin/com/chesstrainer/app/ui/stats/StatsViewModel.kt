package com.chesstrainer.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chesstrainer.app.AppContainer
import com.chesstrainer.app.analysis.StatsCalculator
import com.chesstrainer.app.analysis.ThemeWeakness
import com.chesstrainer.app.data.user.GameAnalysisSummaryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StatsUiState(
    val puzzleRating: Int = 1200,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val solvedCount: Int = 0,
    val failedCount: Int = 0,
    val savedGamesCount: Int = 0,
    val dueReviewCount: Int = 0,
    val averageAccuracy: Double? = null,
    val weakThemes: List<ThemeWeakness> = emptyList(),
    val recentAnalyses: List<GameAnalysisSummaryEntity> = emptyList(),
)

class StatsViewModel(container: AppContainer) : ViewModel() {
    private val userDao = container.userDb.userProgressDao()

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userDao.observeProfile().collect { p ->
                if (p != null) {
                    _uiState.update {
                        it.copy(
                            puzzleRating = p.puzzleRating,
                            currentStreak = p.currentStreak,
                            bestStreak = p.bestStreak,
                            solvedCount = p.solvedCount,
                            failedCount = p.failedCount,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            userDao.observeAllAttempts().collect { attempts ->
                _uiState.update {
                    it.copy(weakThemes = StatsCalculator.computeWeakThemes(attempts, topN = 5))
                }
            }
        }
        viewModelScope.launch {
            userDao.observeRecentGameAnalyses().collect { analyses ->
                _uiState.update {
                    it.copy(
                        recentAnalyses = analyses,
                        averageAccuracy = StatsCalculator.computeAverageAccuracy(analyses),
                    )
                }
            }
        }
        viewModelScope.launch {
            userDao.observeSavedGamesCount().collect { count ->
                _uiState.update { it.copy(savedGamesCount = count) }
            }
        }
        viewModelScope.launch {
            userDao.observeDueCount(System.currentTimeMillis()).collect { due ->
                _uiState.update { it.copy(dueReviewCount = due) }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    StatsViewModel(container) as T
            }
    }
}
