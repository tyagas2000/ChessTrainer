package com.chesstrainer.app.engine

import android.content.Context
import com.chesstrainer.app.R
import com.chesstrainer.app.data.user.CustomEngineEntity
import com.chesstrainer.app.data.user.UserProgressDao
import com.chesstrainer.app.ui.i18n.UiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class UciEngineManager(
    context: Context,
    private val userDao: UserProgressDao? = null,
) {
    private val registry = EngineRegistry(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    @Volatile
    private var latestCustomEngines: List<CustomEngineEntity> = emptyList()

    private val _engines = MutableStateFlow(registry.discoverEngines())
    val engines: StateFlow<List<EngineInfo>> = _engines.asStateFlow()

    init {
        if (userDao != null) {
            scope.launch {
                userDao.observeCustomEngines().collect { custom ->
                    latestCustomEngines = custom
                    _engines.value = registry.discoverEngines(custom)
                }
            }
        }
    }

    private val _lines = MutableStateFlow<List<EngineLine>>(emptyList())
    val lines: StateFlow<List<EngineLine>> = _lines.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _config = MutableStateFlow(EngineConfig(threads = 2, hashMb = 32, multiPv = 1))
    val config: StateFlow<EngineConfig> = _config.asStateFlow()

    private var activeProcess: UciEngineProcess? = null
    private var lineCollectorJob: Job? = null
    private var thinkingCollectorJob: Job? = null

    fun refreshEngines() {
        _engines.value = registry.discoverEngines(latestCustomEngines)
    }

    fun installedEngines(): List<EngineInfo> = _engines.value.filter { it.isInstalled }

    fun hasAnyInstalledEngine(): Boolean = _engines.value.any { it.isInstalled }

    suspend fun updateConfig(newConfig: EngineConfig) = mutex.withLock {
        val clamped = newConfig.copy(
            threads = newConfig.threads.coerceIn(1, 4),
            hashMb = newConfig.hashMb.coerceIn(16, 128),
            multiPv = newConfig.multiPv.coerceIn(1, 10),
            moveOverheadMs = newConfig.moveOverheadMs.coerceIn(0, 1000),
        )
        _config.value = clamped
        activeProcess?.applyConfig(clamped)
    }

    private suspend fun ensureProcessLocked(engineId: String): UciEngineProcess? {
        val normalizedId = EngineRegistry.normalizeEngineId(engineId)
        val target = _engines.value.firstOrNull { it.id == normalizedId && it.isInstalled }
            ?: _engines.value.firstOrNull { it.isInstalled }
            ?: return null

        val current = activeProcess
        if (current != null && current.info.id == target.id && current.isRunning) {
            return current
        }

        lineCollectorJob?.cancel()
        thinkingCollectorJob?.cancel()
        current?.dispose()
        activeProcess = null

        val created = UciEngineProcess(target)
        val ok = created.startAndHandshake(_config.value)
        if (!ok) {
            created.dispose()
            return null
        }

        activeProcess = created
        lineCollectorJob = scope.launch {
            created.lines.collect { _lines.value = it }
        }
        thinkingCollectorJob = scope.launch {
            created.isThinking.collect { _isThinking.value = it }
        }
        return created
    }

    suspend fun newGame(engineId: String) = mutex.withLock {
        ensureProcessLocked(engineId)?.newGame()
    }

    suspend fun getBestMove(
        engineId: String,
        fen: String,
        movesUci: List<String>,
        mode: SearchMode,
        limitStrength: Boolean = false,
        uciElo: Int = 2000,
        playStyle: EnginePlayStyle = EnginePlayStyle.BALANCED,
    ): String? {
        val proc = mutex.withLock { ensureProcessLocked(engineId) } ?: return null
        val playCfg = _config.value.copy(
            multiPv = 1,
            limitStrength = limitStrength,
            uciElo = uciElo,
            playStyle = playStyle,
        )
        proc.applyConfig(playCfg)
        return proc.search(fen, movesUci, mode)
    }

    suspend fun analyzePosition(
        engineId: String,
        fen: String,
        movesUci: List<String>,
        mode: SearchMode,
        multiPv: Int = 2,
    ): EngineSearchResult {
        val proc = mutex.withLock { ensureProcessLocked(engineId) }
            ?: return EngineSearchResult(null, emptyList())
        // Always analyze at full strength & Balanced style regardless of Play mode settings.
        val analysisCfg = _config.value.copy(
            multiPv = multiPv.coerceIn(1, 10),
            limitStrength = false,
            playStyle = EnginePlayStyle.BALANCED,
        )
        proc.applyConfig(analysisCfg)
        return proc.searchWithLines(fen, movesUci, mode)
    }

    suspend fun restoreConfiguredMultiPv() {
        val cfg = _config.value
        activeProcess?.applyConfig(cfg)
    }

    suspend fun stop() {
        activeProcess?.stopSearch()
    }

    suspend fun runHealthTest(engineInfo: EngineInfo): EngineHealthResult {
        if (!engineInfo.isInstalled) {
            return EngineHealthResult(
                success = false,
                engineId = engineInfo.id,
                messageUiText = UiText.StringResource(R.string.engine_health_missing, engineInfo.fileName),
            )
        }
        val t0 = System.currentTimeMillis()
        val testProc = UciEngineProcess(engineInfo)
        return try {
            val ready = testProc.startAndHandshake(_config.value.copy(multiPv = 1))
            if (!ready) {
                EngineHealthResult(
                    success = false,
                    engineId = engineInfo.id,
                    elapsedMs = System.currentTimeMillis() - t0,
                    messageUiText = UiText.StringResource(R.string.engine_health_handshake_failed),
                )
            } else {
                val best = testProc.search(
                    fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                    movesUci = emptyList(),
                    mode = SearchMode.Depth(8),
                    timeoutMs = 15_000,
                )
                val lastLine = testProc.lines.value.lastOrNull()
                val elapsed = System.currentTimeMillis() - t0
                if (best != null) {
                    EngineHealthResult(
                        success = true,
                        engineId = engineInfo.id,
                        reportedName = testProc.reportedName,
                        depth = lastLine?.depth ?: 8,
                        scoreLabel = lastLine?.formatScore() ?: "0.00",
                        bestMove = best,
                        nps = lastLine?.nps ?: 0,
                        elapsedMs = elapsed,
                        messageUiText = UiText.StringResource(R.string.engine_health_ok),
                    )
                } else {
                    EngineHealthResult(
                        success = false,
                        engineId = engineInfo.id,
                        reportedName = testProc.reportedName,
                        elapsedMs = elapsed,
                        messageUiText = UiText.StringResource(R.string.engine_health_no_bestmove),
                    )
                }
            }
        } finally {
            testProc.dispose()
        }
    }

    fun release() {
        lineCollectorJob?.cancel()
        thinkingCollectorJob?.cancel()
        activeProcess?.dispose()
        activeProcess = null
    }
}
