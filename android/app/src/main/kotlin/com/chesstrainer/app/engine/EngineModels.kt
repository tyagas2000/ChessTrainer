package com.chesstrainer.app.engine

import androidx.annotation.StringRes
import com.chesstrainer.app.R
import com.chesstrainer.app.ui.i18n.UiText
import java.util.Locale

enum class EngineSourceType(@param:StringRes val badgeRes: Int) {
    BUNDLED(R.string.engine_source_bundled),
    OEX(R.string.engine_source_oex),
    TCP(R.string.engine_source_tcp),
}

enum class EnginePlayStyle(val uciValue: String, @param:StringRes val labelRes: Int) {
    BALANCED("Balanced", R.string.play_style_balanced),
    AGGRESSIVE("Aggressive", R.string.play_style_aggressive),
    SOLID("Solid", R.string.play_style_solid),
    TACTICAL("Tactical", R.string.play_style_tactical);

    companion object {
        fun fromUciValue(value: String?): EnginePlayStyle =
            entries.firstOrNull { it.uciValue.equals(value, ignoreCase = true) } ?: BALANCED
    }
}

data class EngineInfo(
    val id: String,
    val displayName: String,
    val fileName: String,
    val path: String,
    val isInstalled: Boolean,
    val description: String = "",
    val descriptionUiText: UiText = UiText.DynamicString(description),
    val supportsEloLimit: Boolean = false,
    val supportsPlayStyle: Boolean = false,
    val minElo: Int = 1320,
    val maxElo: Int = 3190,
    val sourceType: EngineSourceType = EngineSourceType.BUNDLED,
    val tcpHost: String? = null,
    val tcpPort: Int? = null,
    val customDbId: Long? = null,
)

data class EngineLine(
    val depth: Int = 0,
    val seldepth: Int = 0,
    val multiPv: Int = 1,
    val scoreCp: Int? = null,
    val mateIn: Int? = null,
    val nodes: Long = 0,
    val nps: Long = 0,
    val hashfull: Int = 0,
    val pv: List<String> = emptyList(),
) {
    fun formatScore(): String = when {
        mateIn != null -> if (mateIn > 0) "M$mateIn" else "-M${-mateIn}"
        scoreCp != null -> {
            val pawns = scoreCp / 100.0
            if (scoreCp >= 0) String.format(Locale.US, "+%.2f", pawns)
            else String.format(Locale.US, "%.2f", pawns)
        }
        else -> "0.00"
    }
}

data class EngineConfig(
    val threads: Int = 2,
    val hashMb: Int = 32,
    val multiPv: Int = 1,
    val moveOverheadMs: Int = 50,
    val limitStrength: Boolean = false,
    val uciElo: Int = 2000,
    val playStyle: EnginePlayStyle = EnginePlayStyle.BALANCED,
)

sealed interface SearchMode {
    data class MoveTime(val ms: Long) : SearchMode
    data class Depth(val depth: Int) : SearchMode
    data class Clock(
        val wtimeMs: Long,
        val btimeMs: Long,
        val wincMs: Long,
        val bincMs: Long,
    ) : SearchMode
    data object Infinite : SearchMode

    fun toUciGoCommand(): String = when (this) {
        is MoveTime -> "go movetime ${ms.coerceAtLeast(50)}"
        is Depth -> "go depth ${depth.coerceIn(1, 30)}"
        is Clock -> "go wtime ${wtimeMs.coerceAtLeast(1)} btime ${btimeMs.coerceAtLeast(1)} winc ${wincMs.coerceAtLeast(0)} binc ${bincMs.coerceAtLeast(0)}"
        is Infinite -> "go infinite"
    }
}

data class EngineSearchResult(
    val bestMove: String?,
    val lines: List<EngineLine>,
)

data class EngineHealthResult(
    val success: Boolean,
    val engineId: String,
    val reportedName: String = "",
    val depth: Int = 0,
    val scoreLabel: String = "",
    val bestMove: String = "",
    val nps: Long = 0,
    val elapsedMs: Long = 0,
    val message: String = "",
    val messageUiText: UiText = UiText.DynamicString(message),
)

object UciInfoParser {
    fun parseInfoLine(line: String): EngineLine? {
        if (!line.startsWith("info ")) return null
        val tokens = line.trim().split(Regex("\\s+"))
        // Ignore aspiration fail-high/fail-low bound lines so they never overwrite exact scores.
        if ("upperbound" in tokens || "lowerbound" in tokens) return null
        var depth = 0
        var seldepth = 0
        var multiPv = 1
        var scoreCp: Int? = null
        var mateIn: Int? = null
        var nodes = 0L
        var nps = 0L
        var hashfull = 0
        var pv = emptyList<String>()
        var hasData = false

        var i = 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "depth" -> {
                    depth = tokens.getOrNull(i + 1)?.toIntOrNull() ?: depth
                    hasData = true
                    i += 2
                }
                "seldepth" -> {
                    seldepth = tokens.getOrNull(i + 1)?.toIntOrNull() ?: seldepth
                    i += 2
                }
                "multipv" -> {
                    multiPv = tokens.getOrNull(i + 1)?.toIntOrNull() ?: multiPv
                    i += 2
                }
                "score" -> {
                    when (tokens.getOrNull(i + 1)) {
                        "cp" -> {
                            scoreCp = tokens.getOrNull(i + 2)?.toIntOrNull()
                            mateIn = null
                            hasData = true
                            i += 3
                        }
                        "mate" -> {
                            mateIn = tokens.getOrNull(i + 2)?.toIntOrNull()
                            scoreCp = null
                            hasData = true
                            i += 3
                        }
                        else -> i += 1
                    }
                }
                "nodes" -> {
                    nodes = tokens.getOrNull(i + 1)?.toLongOrNull() ?: nodes
                    i += 2
                }
                "nps" -> {
                    nps = tokens.getOrNull(i + 1)?.toLongOrNull() ?: nps
                    i += 2
                }
                "hashfull" -> {
                    hashfull = tokens.getOrNull(i + 1)?.toIntOrNull() ?: hashfull
                    i += 2
                }
                "pv" -> {
                    pv = tokens.subList(i + 1, tokens.size).toList()
                    hasData = true
                    break
                }
                "string" -> return null
                else -> i += 1
            }
        }

        return if (hasData) {
            EngineLine(
                depth = depth,
                seldepth = seldepth,
                multiPv = multiPv,
                scoreCp = scoreCp,
                mateIn = mateIn,
                nodes = nodes,
                nps = nps,
                hashfull = hashfull,
                pv = pv,
            )
        } else {
            null
        }
    }

    fun parseBestMove(line: String): String? {
        if (!line.startsWith("bestmove ")) return null
        val tokens = line.trim().split(Regex("\\s+"))
        val mv = tokens.getOrNull(1) ?: return null
        return if (mv == "0000" || mv == "(none)") null else mv
    }
}
