package com.chesstrainer.app.analysis

import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.engine.EngineLine
import com.chesstrainer.app.engine.SearchMode

enum class AnalysisSpeed(val label: String, val detail: String, val mode: SearchMode) {
    FAST("Hızlı", "250ms / hamle", SearchMode.MoveTime(250)),
    BALANCED("Dengeli", "500ms / hamle", SearchMode.MoveTime(500)),
    DEEP("Derin", "Derinlik 16", SearchMode.Depth(16)),
}

enum class MoveClassification(
    val turkishLabel: String,
    val badgeSymbol: String,
    val colorHex: Long,
    val isMistakeOrWorse: Boolean,
) {
    BOOK("Kitap", "B", 0xFFA88865, false),
    FORCED("Zorunlu", "→", 0xFF8E9297, false),
    BRILLIANT("Muhteşem", "!!", 0xFF1BADA6, false),
    GREAT("Harika", "!", 0xFF5C8BB0, false),
    BEST("En İyi", "★", 0xFF81B64C, false),
    EXCELLENT("Mükemmel", "✓", 0xFF96BC4B, false),
    GOOD("İyi", "·", 0xFF9E9C9A, false),
    INACCURACY("Hata", "?!", 0xFFF7C631, false),
    MISTAKE("Büyük Hata", "?", 0xFFFFA459, true),
    MISS("Kaçırılan Fırsat", "✕", 0xFFFF7769, true),
    BLUNDER("Gaf", "??", 0xFFFA412D, true),
}

data class ReviewMoveAnalysis(
    val plyIndex: Int, // 0-based ply index in game
    val fullmoveNumber: Int,
    val color: PieceColor,
    val fenBefore: String,
    val fenAfter: String,
    val uci: String,
    val san: String,
    val fromSq: Int,
    val toSq: Int,
    val classification: MoveClassification,
    val whiteCpBefore: Int,
    val whiteCpAfter: Int,
    val bestMoveUci: String?,
    val bestMoveSan: String?,
    val winLoss: Double,
    val accuracy: Double,
    val topLines: List<EngineLine>,
    val pvSanPreviews: List<String>,
) {
    val whiteMateLabelBefore: String? get() = null

    val cpChangeLabelForMover: String
        get() {
            val deltaWhite = whiteCpAfter - whiteCpBefore
            val deltaMover = if (color == PieceColor.WHITE) deltaWhite else -deltaWhite
            return GameReviewMath.formatWhiteEval(deltaMover)
        }

    val evalAfterLabel: String
        get() = GameReviewMath.formatWhiteEval(whiteCpAfter)

    val evalBeforeLabel: String
        get() = GameReviewMath.formatWhiteEval(whiteCpBefore)

    val moveNumberLabel: String
        get() = if (color == PieceColor.WHITE) "$fullmoveNumber." else "$fullmoveNumber..."

    val shouldShowBestArrow: Boolean
        get() = bestMoveUci != null &&
            bestMoveUci != uci &&
            classification in setOf(
                MoveClassification.INACCURACY,
                MoveClassification.MISTAKE,
                MoveClassification.MISS,
                MoveClassification.BLUNDER,
            )
}

data class SideSummary(
    val accuracy: Double,
    val counts: Map<MoveClassification, Int>,
) {
    fun countOf(classification: MoveClassification): Int = counts[classification] ?: 0
}

data class GameReviewReport(
    val whiteName: String,
    val blackName: String,
    val result: String,
    val eco: String,
    val openingName: String,
    val initialFen: String,
    val engineName: String,
    val speedLabel: String,
    val whiteSummary: SideSummary,
    val blackSummary: SideSummary,
    val moves: List<ReviewMoveAnalysis>,
    val evalHistoryWhiteCp: List<Int>, // size = moves.size + 1 (index 0 = initial position)
) {
    val mistakesAndBlunders: List<ReviewMoveAnalysis>
        get() = moves.filter { it.classification.isMistakeOrWorse && it.bestMoveUci != null }
}

data class AnalysisProgress(
    val currentPly: Int,
    val totalPlies: Int,
    val statusText: String,
)
