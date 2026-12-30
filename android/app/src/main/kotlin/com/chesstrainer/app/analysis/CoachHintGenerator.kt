package com.chesstrainer.app.analysis

import androidx.annotation.StringRes
import com.chesstrainer.app.R
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.PieceType
import com.chesstrainer.app.chess.Squares
import com.chesstrainer.app.ui.i18n.UiText

data class CoachHint(
    val fromSq: Int,
    val toSq: Int,
    val bestMoveUci: String,
    val bestMoveSan: String,
    @param:StringRes val messageResId: Int,
    val gentleMessageUiText: UiText,
)

/**
 * Generates graduated coaching hints from an engine's best UCI move without spoiling
 * the exact destination square on the first click.
 */
object CoachHintGenerator {
    fun generate(boardBefore: ChessBoard, bestMoveUci: String): CoachHint? {
        val move = boardBefore.parseUciMove(bestMoveUci) ?: return null
        val piece = boardBefore.pieceAt(move.from) ?: return null
        val san = boardBefore.sanForUci(bestMoveUci) ?: bestMoveUci

        val sim = boardBefore.copy()
        val targetPiece = boardBefore.pieceAt(move.to)
        val isCapture = move.isEnPassant || targetPiece != null
        sim.makeMove(move)
        val givesCheck = sim.inCheck(sim.sideToMove)
        val isMate = givesCheck && sim.generateLegalMoves().isEmpty()

        val messageRes: Int
        val uiText: UiText
        when {
            isMate -> {
                messageRes = R.string.coach_hint_mate
                uiText = UiText.StringResource(messageRes)
            }
            move.isCastle -> {
                messageRes = R.string.coach_hint_castle
                uiText = UiText.StringResource(messageRes)
            }
            move.promotion != null -> {
                messageRes = R.string.coach_hint_promote
                uiText = UiText.StringResource(messageRes)
            }
            givesCheck -> {
                messageRes = R.string.coach_hint_check
                uiText = UiText.StringResource(messageRes)
            }
            isCapture && targetPiece != null && isPieceValuable(targetPiece.type) -> {
                messageRes = R.string.coach_hint_capture_valuable
                uiText = UiText.StringResource(
                    messageRes,
                    UiText.StringResource(pieceTargetRes(targetPiece.type)),
                )
            }
            isCapture -> {
                messageRes = R.string.coach_hint_capture
                uiText = UiText.StringResource(messageRes)
            }
            else -> {
                messageRes = when (piece.type) {
                    PieceType.KNIGHT -> R.string.coach_hint_knight
                    PieceType.BISHOP -> R.string.coach_hint_bishop
                    PieceType.ROOK -> R.string.coach_hint_rook
                    PieceType.QUEEN -> R.string.coach_hint_queen
                    PieceType.KING -> R.string.coach_hint_king
                    PieceType.PAWN -> R.string.coach_hint_pawn
                }
                uiText = UiText.StringResource(messageRes)
            }
        }

        return CoachHint(
            fromSq = move.from,
            toSq = move.to,
            bestMoveUci = move.toUci(),
            bestMoveSan = san,
            messageResId = messageRes,
            gentleMessageUiText = uiText,
        )
    }

    private fun isPieceValuable(type: PieceType): Boolean =
        type == PieceType.QUEEN || type == PieceType.ROOK ||
            type == PieceType.BISHOP || type == PieceType.KNIGHT

    @StringRes
    private fun pieceTargetRes(type: PieceType): Int = when (type) {
        PieceType.QUEEN -> R.string.piece_target_queen
        PieceType.ROOK -> R.string.piece_target_rook
        PieceType.BISHOP -> R.string.piece_target_bishop
        PieceType.KNIGHT -> R.string.piece_target_knight
        PieceType.PAWN -> R.string.piece_target_pawn
        PieceType.KING -> R.string.piece_target_king
    }

    @Suppress("unused")
    fun fromSquareLabel(sq: Int): String = Squares.toAlgebraic(sq)
}
