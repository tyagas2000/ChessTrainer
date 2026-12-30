package com.chesstrainer.app.analysis

import androidx.annotation.StringRes
import com.chesstrainer.app.R
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.engine.EngineLine
import com.chesstrainer.app.engine.SearchMode
import com.chesstrainer.app.ui.i18n.UiText

enum class AnalysisSpeed(
    @param:StringRes val labelRes: Int,
    @param:StringRes val detailRes: Int,
    val mode: SearchMode,
) {
    FAST(R.string.analysis_speed_fast, R.string.analysis_speed_fast_detail, SearchMode.MoveTime(250)),
    BALANCED(R.string.analysis_speed_balanced, R.string.analysis_speed_balanced_detail, SearchMode.MoveTime(500)),
    DEEP(R.string.analysis_speed_deep, R.string.analysis_speed_deep_detail, SearchMode.Depth(16)),
}

enum class MoveClassification(
    @param:StringRes val labelRes: Int,
    val badgeSymbol: String,
    val colorHex: Long,
    val isMistakeOrWorse: Boolean,
) {
    BOOK(R.string.cls_book, "B", 0xFFA88865, false),
    FORCED(R.string.cls_forced, "→", 0xFF8E9297, false),
    BRILLIANT(R.string.cls_brilliant, "!!", 0xFF1BADA6, false),
    GREAT(R.string.cls_great, "!", 0xFF5C8BB0, false),
    BEST(R.string.cls_best, "★", 0xFF81B64C, false),
    EXCELLENT(R.string.cls_excellent, "✓", 0xFF96BC4B, false),
    GOOD(R.string.cls_good, "·", 0xFF9E9C9A, false),
    INACCURACY(R.string.cls_inaccuracy, "?!", 0xFFF7C631, false),
    MISTAKE(R.string.cls_mistake, "?", 0xFFFFA459, true),
    MISS(R.string.cls_miss, "✕", 0xFFFF7769, true),
    BLUNDER(R.string.cls_blunder, "??", 0xFFFA412D, true),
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
    val speedLabel: String = "",
    @param:StringRes val speedLabelRes: Int = R.string.analysis_speed_fast,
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
    val statusText: String = "",
    val statusUiText: UiText = UiText.DynamicString(statusText),
)
