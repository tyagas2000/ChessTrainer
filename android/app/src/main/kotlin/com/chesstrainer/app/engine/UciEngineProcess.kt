package com.chesstrainer.app.engine

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class UciEngineProcess(
    val info: EngineInfo,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val transportFactory: (() -> UciTransport)? = null,
) {
    private var transport: UciTransport? = null
    private var readerJob: Job? = null
    private val writeMutex = Mutex()
    private val supportedOptions = mutableSetOf<String>()
    private var appliedConfig: EngineConfig? = null

    var reportedName: String = info.displayName
        private set

    private val _lines = MutableStateFlow<List<EngineLine>>(emptyList())
    val lines: StateFlow<List<EngineLine>> = _lines.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    @Volatile
    private var acceptingInfo: Boolean = false
    @Volatile
    private var uciOkDeferred: CompletableDeferred<Unit>? = null
    @Volatile
    private var readyOkDeferred: CompletableDeferred<Unit>? = null
    @Volatile
    private var bestMoveDeferred: CompletableDeferred<String?>? = null

    private val lineMap = LinkedHashMap<Int, EngineLine>()
    private val lineMapLock = Any()

    val isRunning: Boolean
        get() = transport?.isConnected == true

    private fun createTransport(): UciTransport? {
        transportFactory?.let { return it() }
        return when (info.sourceType) {
            EngineSourceType.TCP -> {
                val host = info.tcpHost ?: return null
                val port = info.tcpPort ?: return null
                TcpUciTransport(host, port)
            }
            EngineSourceType.BUNDLED, EngineSourceType.OEX -> {
                ProcessUciTransport(info.path)
            }
        }
    }

    suspend fun startAndHandshake(config: EngineConfig): Boolean = withContext(Dispatchers.IO) {
        if (!info.isInstalled) return@withContext false
        if (isRunning) {
            applyConfig(config)
            return@withContext ensureReady()
        }

        supportedOptions.clear()
        appliedConfig = null
        acceptingInfo = false

        val t = createTransport() ?: return@withContext false
        if (!t.connect()) {
            t.close()
            return@withContext false
        }
        transport = t

        readerJob = scope.launch {
            runCatching {
                while (true) {
                    val rawLine = t.readLine() ?: break
                    handleStdoutLine(rawLine.trim())
                }
            }
            acceptingInfo = false
            _isThinking.value = false
            bestMoveDeferred?.complete(null)
            uciOkDeferred?.completeExceptionally(IllegalStateException("Engine disconnected"))
            readyOkDeferred?.completeExceptionally(IllegalStateException("Engine disconnected"))
        }

        val uciWait = CompletableDeferred<Unit>()
        uciOkDeferred = uciWait
        send("uci")
        val gotUci = withTimeoutOrNull(4_000) {
            runCatching { uciWait.await() }.isSuccess
        } ?: false
        uciOkDeferred = null
        if (!gotUci) {
            close()
            return@withContext false
        }

        applyConfig(config)
        ensureReady()
    }

    private fun handleStdoutLine(line: String) {
        when {
            line.startsWith("id name ") -> {
                reportedName = line.removePrefix("id name ").trim()
            }
            line.startsWith("option name ") -> {
                val lower = line.lowercase()
                val typeIdx = lower.indexOf(" type ")
                if (typeIdx > "option name ".length) {
                    val optName = line.substring("option name ".length, typeIdx).trim().lowercase()
                    supportedOptions.add(optName)
                }
            }
            line == "uciok" -> {
                uciOkDeferred?.complete(Unit)
            }
            line == "readyok" -> {
                readyOkDeferred?.complete(Unit)
            }
            line.startsWith("info ") -> {
                if (!acceptingInfo) return
                val parsed = UciInfoParser.parseInfoLine(line)
                if (parsed != null) {
                    val snapshot = synchronized(lineMapLock) {
                        val prev = lineMap[parsed.multiPv]
                        if (prev != null && parsed.depth < prev.depth) {
                            lineMap.clear()
                        }
                        lineMap[parsed.multiPv] = parsed
                        lineMap.values.sortedBy { it.multiPv }
                    }
                    _lines.value = snapshot
                }
            }
            line.startsWith("bestmove ") -> {
                acceptingInfo = false
                _isThinking.value = false
                val best = UciInfoParser.parseBestMove(line)
                bestMoveDeferred?.complete(best)
            }
        }
    }

    suspend fun applyConfig(config: EngineConfig) {
        if (!isRunning) return
        val prev = appliedConfig
        var changed = false

        val clampedThreads = config.threads.coerceIn(1, 4)
        val clampedHash = config.hashMb.coerceIn(16, 128)
        val clampedMultiPv = config.multiPv.coerceIn(1, 10)
        val clampedOverhead = config.moveOverheadMs.coerceIn(0, 1000)

        if ((prev == null || prev.threads != clampedThreads) &&
            (supportedOptions.isEmpty() || "threads" in supportedOptions)
        ) {
            send("setoption name Threads value $clampedThreads")
            changed = true
        }
        if ((prev == null || prev.hashMb != clampedHash) &&
            (supportedOptions.isEmpty() || "hash" in supportedOptions)
        ) {
            send("setoption name Hash value $clampedHash")
            changed = true
        }
        if ((prev == null || prev.multiPv != clampedMultiPv) &&
            (supportedOptions.isEmpty() || "multipv" in supportedOptions)
        ) {
            send("setoption name MultiPV value $clampedMultiPv")
            changed = true
        }
        if ("move overhead" in supportedOptions &&
            (prev == null || prev.moveOverheadMs != clampedOverhead)
        ) {
            send("setoption name Move Overhead value $clampedOverhead")
            changed = true
        }
        val clampedElo = config.uciElo.coerceIn(info.minElo, info.maxElo)
        if ("uci_limitstrength" in supportedOptions &&
            (prev == null || prev.limitStrength != config.limitStrength)
        ) {
            send("setoption name UCI_LimitStrength value ${config.limitStrength}")
            changed = true
        }
        if (config.limitStrength && "uci_elo" in supportedOptions &&
            (prev == null || prev.uciElo != clampedElo || prev.limitStrength != config.limitStrength)
        ) {
            send("setoption name UCI_Elo value $clampedElo")
            changed = true
        }
        if ("playstyle" in supportedOptions &&
            (prev == null || prev.playStyle != config.playStyle)
        ) {
            send("setoption name PlayStyle value ${config.playStyle.uciValue}")
            changed = true
        }

        appliedConfig = config.copy(
            threads = clampedThreads,
            hashMb = clampedHash,
            multiPv = clampedMultiPv,
            moveOverheadMs = clampedOverhead,
            uciElo = clampedElo,
        )
        if (changed) {
            ensureReady()
        }
    }

    suspend fun ensureReady(timeoutMs: Long = 3_000): Boolean {
        if (!isRunning) return false
        val wait = CompletableDeferred<Unit>()
        readyOkDeferred = wait
        send("isready")
        val ok = withTimeoutOrNull(timeoutMs) {
            runCatching { wait.await() }.isSuccess
        } ?: false
        readyOkDeferred = null
        return ok
    }

    suspend fun newGame() {
        if (!isRunning) return
        stopSearch()
        send("ucinewgame")
        ensureReady()
    }

    suspend fun search(
        fen: String,
        movesUci: List<String>,
        mode: SearchMode,
        timeoutMs: Long? = null,
    ): String? = searchWithLines(fen, movesUci, mode, timeoutMs).bestMove

    suspend fun searchWithLines(
        fen: String,
        movesUci: List<String>,
        mode: SearchMode,
        timeoutMs: Long? = null,
    ): EngineSearchResult {
        if (!isRunning) return EngineSearchResult(null, emptyList())
        stopSearch()
        ensureReady()

        synchronized(lineMapLock) { lineMap.clear() }
        _lines.value = emptyList()

        val posCmd = if (movesUci.isEmpty()) {
            "position fen $fen"
        } else {
            "position fen $fen moves ${movesUci.joinToString(" ")}"
        }
        send(posCmd)

        val goCmd = mode.toUciGoCommand()
        val deferred = CompletableDeferred<String?>()
        bestMoveDeferred = deferred
        acceptingInfo = true
        _isThinking.value = true
        return try {
            send(goCmd)

            val waitLimit = timeoutMs ?: when (mode) {
                is SearchMode.MoveTime -> mode.ms + 5_000L
                is SearchMode.Depth -> 60_000L
                is SearchMode.Clock -> maxOf(mode.wtimeMs, mode.btimeMs) + maxOf(mode.wincMs, mode.bincMs) + 10_000L
                is SearchMode.Infinite -> null
            }

            val result = if (waitLimit != null) {
                withTimeoutOrNull(waitLimit) { deferred.await() } ?: run {
                    send("stop")
                    withTimeoutOrNull(1_500) { deferred.await() }
                }
            } else {
                deferred.await()
            }
            val finalLines = synchronized(lineMapLock) {
                lineMap.values.sortedBy { it.multiPv }
            }
            EngineSearchResult(bestMove = result, lines = finalLines)
        } finally {
            acceptingInfo = false
            _isThinking.value = false
            bestMoveDeferred = null
        }
    }

    suspend fun stopSearch() {
        val pending = bestMoveDeferred
        if (_isThinking.value && pending != null && !pending.isCompleted) {
            send("stop")
            withTimeoutOrNull(1_500) { pending.await() }
        }
        acceptingInfo = false
        _isThinking.value = false
    }

    private suspend fun send(cmd: String) = writeMutex.withLock {
        val t = transport ?: return@withLock
        runCatching {
            withContext(Dispatchers.IO) {
                t.writeLine(cmd)
            }
        }
    }

    fun close() {
        acceptingInfo = false
        appliedConfig = null
        val t = transport
        transport = null
        readerJob?.cancel()
        readerJob = null
        runCatching { t?.close() }
        _isThinking.value = false
        bestMoveDeferred?.complete(null)
    }

    fun dispose() {
        close()
        scope.cancel()
    }
}
