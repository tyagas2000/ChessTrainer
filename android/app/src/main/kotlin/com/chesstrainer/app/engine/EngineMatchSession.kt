package com.chesstrainer.app.engine

import com.chesstrainer.app.chess.PieceColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EngineSideConfig(
    val info: EngineInfo,
    val limitStrength: Boolean = false,
    val uciElo: Int = 2000,
    val playStyle: EnginePlayStyle = EnginePlayStyle.BALANCED,
)

/**
 * Manages two completely independent UCI engine processes for Engine vs Engine matches,
 * ensuring zero collision even when the same engine binary is selected for both White and Black.
 */
class EngineMatchSession(
    val whiteSide: EngineSideConfig,
    val blackSide: EngineSideConfig,
    private val baseConfig: EngineConfig,
    private val processFactory: (EngineInfo) -> UciEngineProcess = { UciEngineProcess(it) },
) {
    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val whiteProcess: UciEngineProcess = processFactory(whiteSide.info)
    private val blackProcess: UciEngineProcess = processFactory(blackSide.info)

    private val _liveLines = MutableStateFlow<List<EngineLine>>(emptyList())
    val liveLines: StateFlow<List<EngineLine>> = _liveLines.asStateFlow()

    private var activeForwardJob: Job? = null
    @Volatile
    var isDisposed: Boolean = false
        private set

    private fun sideEngineConfig(side: EngineSideConfig): EngineConfig = baseConfig.copy(
        threads = baseConfig.threads.coerceIn(1, 2), // Share cores fairly between two engines
        multiPv = 1,
        limitStrength = side.info.supportsEloLimit && side.limitStrength,
        uciElo = side.uciElo.coerceIn(side.info.minElo, side.info.maxElo),
        playStyle = if (side.info.supportsPlayStyle) side.playStyle else EnginePlayStyle.BALANCED,
    )

    suspend fun start(): Boolean {
        if (isDisposed) return false
        val whiteOk = whiteProcess.startAndHandshake(sideEngineConfig(whiteSide))
        if (!whiteOk) {
            dispose()
            return false
        }
        val blackOk = blackProcess.startAndHandshake(sideEngineConfig(blackSide))
        if (!blackOk) {
            dispose()
            return false
        }
        whiteProcess.newGame()
        blackProcess.newGame()
        return true
    }

    suspend fun searchMove(
        side: PieceColor,
        fen: String,
        movesUci: List<String>,
        mode: SearchMode,
    ): EngineSearchResult {
        if (isDisposed) return EngineSearchResult(null, emptyList())
        val proc = if (side == PieceColor.WHITE) whiteProcess else blackProcess
        activeForwardJob?.cancel()
        _liveLines.value = emptyList()
        activeForwardJob = sessionScope.launch {
            proc.lines.collect { _liveLines.value = it }
        }
        return try {
            proc.searchWithLines(fen, movesUci, mode)
        } finally {
            activeForwardJob?.cancel()
            activeForwardJob = null
        }
    }

    suspend fun stopCurrent() {
        activeForwardJob?.cancel()
        activeForwardJob = null
        whiteProcess.stopSearch()
        blackProcess.stopSearch()
    }

    fun dispose() {
        if (isDisposed) return
        isDisposed = true
        activeForwardJob?.cancel()
        activeForwardJob = null
        runCatching { whiteProcess.dispose() }
        runCatching { blackProcess.dispose() }
        sessionScope.cancel()
    }
}
