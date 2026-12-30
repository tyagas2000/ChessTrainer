package com.chesstrainer.app.analysis

import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.PieceType
import com.chesstrainer.app.chess.Squares

data class CoachHint(
    val fromSq: Int,
    val toSq: Int,
    val bestMoveUci: String,
    val bestMoveSan: String,
    val gentleMessage: String,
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

        val message = when {
            isMate -> "Şah mat fırsatı var! İşaretli taşı kontrol edin."
            move.isCastle -> "Şah güvenliğini güçlendiren ve kaleyi oyuna sokan bir hamle ara."
            move.promotion != null -> "Bir piyonunu terfi ettirme şansın var!"
            givesCheck -> "Şah çekerek inisiyatif kazanabileceğin taktik bir hamle var."
            isCapture && targetPiece != null && isPieceValuable(targetPiece.type) ->
                "Korumasız veya kazançlı bir ${pieceTurkishGenitive(targetPiece.type)} saldırı fırsatı var."
            isCapture -> "İşaretli taşla materyal veya yapı avantajı sağlayan bir alış ara."
            else -> when (piece.type) {
                PieceType.KNIGHT -> "Atınla taktik bir fırsat veya daha aktif bir kare var."
                PieceType.BISHOP -> "Filini daha güçlü bir çapraza açmayı düşün."
                PieceType.ROOK -> "Kaleni açık/yarı açık hatta veya daha aktif bir sıraya getir."
                PieceType.QUEEN -> "Vezirinle rakip zayıflıklara baskı kurabilecek bir hamle ara."
                PieceType.KING -> "Şah güvenliğini artıracak veya oyun sonunda şahı merkezleştirecek bir hamle ara."
                PieceType.PAWN -> "Merkez kontrolünü veya alan avantajını artıran bir piyon hamlesi ara."
            }
        }

        return CoachHint(
            fromSq = move.from,
            toSq = move.to,
            bestMoveUci = move.toUci(),
            bestMoveSan = san,
            gentleMessage = message,
        )
    }

    private fun isPieceValuable(type: PieceType): Boolean =
        type == PieceType.QUEEN || type == PieceType.ROOK ||
            type == PieceType.BISHOP || type == PieceType.KNIGHT

    private fun pieceTurkishGenitive(type: PieceType): String = when (type) {
        PieceType.QUEEN -> "vezire"
        PieceType.ROOK -> "kaleye"
        PieceType.BISHOP -> "file"
        PieceType.KNIGHT -> "ata"
        PieceType.PAWN -> "piyona"
        PieceType.KING -> "şaha"
    }

    @Suppress("unused")
    fun fromSquareLabel(sq: Int): String = Squares.toAlgebraic(sq)
}
