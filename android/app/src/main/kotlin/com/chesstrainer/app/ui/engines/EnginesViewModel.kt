package com.chesstrainer.app.ui.engines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chesstrainer.app.AppContainer
import com.chesstrainer.app.data.user.CustomEngineEntity
import com.chesstrainer.app.data.user.UserProfileEntity
import com.chesstrainer.app.engine.EngineConfig
import com.chesstrainer.app.engine.EngineHealthResult
import com.chesstrainer.app.engine.EngineInfo
import com.chesstrainer.app.ui.theme.AppThemeMode
import com.chesstrainer.app.ui.theme.BoardTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EnginesUiState(
    val engines: List<EngineInfo> = emptyList(),
    val threads: Int = 2,
    val hashMb: Int = 32,
    val themeMode: AppThemeMode = AppThemeMode.OLED,
    val boardTheme: BoardTheme = BoardTheme.CHESS_GREEN,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val showEvalBarInPlay: Boolean = false,
    val puzzleCount: Int = 0,
    val openingCount: Int = 0,
    val testingEngineId: String? = null,
    val healthResults: Map<String, EngineHealthResult> = emptyMap(),
)

class EnginesViewModel(private val container: AppContainer) : ViewModel() {
    private val engineManager = container.engineManager
    private val userDao = container.userDb.userProgressDao()
    private val puzzleDao = container.contentDb.puzzleDao()
    private val openingDao = container.contentDb.openingDao()

    private val _uiState = MutableStateFlow(EnginesUiState())
    val uiState: StateFlow<EnginesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            engineManager.refreshEngines()
            engineManager.engines.collect { list ->
                _uiState.update { it.copy(engines = list) }
            }
        }
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity().also { userDao.upsertProfile(it) }
            _uiState.update {
                it.copy(
                    threads = profile.engineThreads,
                    hashMb = profile.engineHashMb,
                    themeMode = AppThemeMode.fromKey(profile.themeMode),
                    boardTheme = BoardTheme.fromKey(profile.boardTheme),
                    soundEnabled = profile.soundEnabled,
                    hapticsEnabled = profile.hapticsEnabled,
                    showEvalBarInPlay = profile.showEvalBarInPlay,
                )
            }
            engineManager.updateConfig(
                EngineConfig(threads = profile.engineThreads, hashMb = profile.engineHashMb)
            )
        }
        viewModelScope.launch {
            val pCount = runCatching { puzzleDao.countPuzzles() }.getOrDefault(0)
            val oCount = runCatching { openingDao.countOpenings() }.getOrDefault(0)
            _uiState.update { it.copy(puzzleCount = pCount, openingCount = oCount) }
        }
    }

    fun refreshEngines() {
        engineManager.refreshEngines()
    }

    fun addTcpEngine(name: String, host: String, port: Int) {
        val cleanName = name.trim()
        val cleanHost = host.trim()
        if (cleanName.isEmpty() || cleanHost.isEmpty() || port !in 1..65535) return
        viewModelScope.launch {
            userDao.insertCustomEngine(
                CustomEngineEntity(
                    name = cleanName,
                    host = cleanHost,
                    port = port,
                )
            )
        }
    }

    fun deleteTcpEngine(customDbId: Long) {
        viewModelScope.launch {
            userDao.deleteCustomEngineById(customDbId)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(themeMode = mode.key))
        }
    }

    fun setBoardTheme(theme: BoardTheme) {
        _uiState.update { it.copy(boardTheme = theme) }
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(boardTheme = theme.key))
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        _uiState.update { it.copy(soundEnabled = enabled) }
        container.soundAndHaptics.soundEnabled = enabled
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(soundEnabled = enabled))
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(hapticsEnabled = enabled) }
        container.soundAndHaptics.hapticsEnabled = enabled
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(hapticsEnabled = enabled))
        }
    }

    fun setShowEvalBarInPlay(enabled: Boolean) {
        _uiState.update { it.copy(showEvalBarInPlay = enabled) }
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(showEvalBarInPlay = enabled))
        }
    }

    fun setThreads(threads: Int) {
        val clamped = threads.coerceIn(1, 4)
        _uiState.update { it.copy(threads = clamped) }
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(engineThreads = clamped))
            engineManager.updateConfig(
                EngineConfig(threads = clamped, hashMb = _uiState.value.hashMb)
            )
        }
    }

    fun setHashMb(hashMb: Int) {
        val clamped = hashMb.coerceIn(16, 128)
        _uiState.update { it.copy(hashMb = clamped) }
        viewModelScope.launch {
            val profile = userDao.getProfile() ?: UserProfileEntity()
            userDao.upsertProfile(profile.copy(engineHashMb = clamped))
            engineManager.updateConfig(
                EngineConfig(threads = _uiState.value.threads, hashMb = clamped)
            )
        }
    }

    fun runHealthTest(engine: EngineInfo) {
        if (_uiState.value.testingEngineId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(testingEngineId = engine.id) }
            val result = engineManager.runHealthTest(engine)
            _uiState.update { state ->
                state.copy(
                    testingEngineId = null,
                    healthResults = state.healthResults + (engine.id to result),
                )
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    EnginesViewModel(container) as T
            }
    }
}
