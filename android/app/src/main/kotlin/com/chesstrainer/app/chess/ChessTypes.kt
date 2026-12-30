package com.chesstrainer.app.chess

import com.chesstrainer.app.R
import com.chesstrainer.app.ui.i18n.UiText

enum class PieceColor(val fenChar: Char) {
    WHITE('w'),
    BLACK('b');

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(val sanChar: String, val uciChar: Char, val symbolWhite: Char) {
    PAWN("", 'p', 'P'),
    KNIGHT("N", 'n', 'N'),
    BISHOP("B", 'b', 'B'),
    ROOK("R", 'r', 'R'),
    QUEEN("Q", 'q', 'Q'),
    KING("K", 'k', 'K');

    companion object {
        fun fromPromoChar(ch: Char): PieceType? = when (ch.lowercaseChar()) {
            'q' -> QUEEN
            'r' -> ROOK
            'b' -> BISHOP
            'n' -> KNIGHT
            else -> null
        }

        val PROMOTION_OPTIONS = listOf(QUEEN, ROOK, BISHOP, KNIGHT)
    }
}

data class Piece(val color: PieceColor, val type: PieceType) {
    fun toFenChar(): Char =
        if (color == PieceColor.WHITE) type.symbolWhite else type.symbolWhite.lowercaseChar()

    companion object {
        fun fromFenChar(ch: Char): Piece? {
            val color = if (ch.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
            val type = when (ch.lowercaseChar()) {
                'p' -> PieceType.PAWN
                'n' -> PieceType.KNIGHT
                'b' -> PieceType.BISHOP
                'r' -> PieceType.ROOK
                'q' -> PieceType.QUEEN
                'k' -> PieceType.KING
                else -> return null
            }
            return Piece(color, type)
        }
    }
}

object Squares {
    const val A1 = 0; const val B1 = 1; const val C1 = 2; const val D1 = 3
    const val E1 = 4; const val F1 = 5; const val G1 = 6; const val H1 = 7
    const val A8 = 56; const val B8 = 57; const val C8 = 58; const val D8 = 59
    const val E8 = 60; const val F8 = 61; const val G8 = 62; const val H8 = 63

    fun of(file: Int, rank: Int): Int = rank * 8 + file
    fun file(sq: Int): Int = sq and 7
    fun rank(sq: Int): Int = sq ushr 3

    fun toAlgebraic(sq: Int): String {
        val f = ('a' + file(sq))
        val r = ('1' + rank(sq))
        return "$f$r"
    }

    fun fromAlgebraic(s: String): Int? {
        if (s.length != 2) return null
        val f = s[0] - 'a'
        val r = s[1] - '1'
        if (f !in 0..7 || r !in 0..7) return null
        return of(f, r)
    }
}

data class ChessMove(
    val from: Int,
    val to: Int,
    val promotion: PieceType? = null,
    val isEnPassant: Boolean = false,
    val isCastle: Boolean = false,
    val isDoublePawnPush: Boolean = false,
) {
    fun toUci(): String = buildString(5) {
        append(Squares.toAlgebraic(from))
        append(Squares.toAlgebraic(to))
        if (promotion != null) append(promotion.uciChar)
    }
}

sealed interface GameStatus {
    data object Ongoing : GameStatus
    data class Checkmate(val winner: PieceColor) : GameStatus
    data class Timeout(val winner: PieceColor) : GameStatus
    data object Stalemate : GameStatus
    data object DrawInsufficientMaterial : GameStatus
    data object DrawFiftyMoveRule : GameStatus
    data object DrawThreefoldRepetition : GameStatus

    val isGameOver: Boolean get() = this !is Ongoing

    fun toPgnResult(): String = when (this) {
        is Ongoing -> "*"
        is Checkmate -> if (winner == PieceColor.WHITE) "1-0" else "0-1"
        is Timeout -> if (winner == PieceColor.WHITE) "1-0" else "0-1"
        else -> "1/2-1/2"
    }

    fun toUiText(): UiText = when (this) {
        is Ongoing -> UiText.DynamicString("")
        is Checkmate -> UiText.StringResource(
            if (winner == PieceColor.WHITE) R.string.status_checkmate_white else R.string.status_checkmate_black
        )
        is Timeout -> UiText.StringResource(
            if (winner == PieceColor.WHITE) R.string.status_timeout_white else R.string.status_timeout_black
        )
        is Stalemate -> UiText.StringResource(R.string.status_stalemate)
        is DrawInsufficientMaterial -> UiText.StringResource(R.string.status_draw_insufficient)
        is DrawFiftyMoveRule -> UiText.StringResource(R.string.status_draw_fifty)
        is DrawThreefoldRepetition -> UiText.StringResource(R.string.status_draw_repetition)
    }

    fun toTurkishLabel(): String = when (this) {
        is Ongoing -> ""
        is Checkmate -> if (winner == PieceColor.WHITE) "Checkmate — White wins" else "Checkmate — Black wins"
        is Timeout -> if (winner == PieceColor.WHITE) "Timeout — White wins" else "Timeout — Black wins"
        is Stalemate -> "Stalemate — Draw"
        is DrawInsufficientMaterial -> "Insufficient material — Draw"
        is DrawFiftyMoveRule -> "50-move rule — Draw"
        is DrawThreefoldRepetition -> "Threefold repetition — Draw"
    }
}

data class PlayedMoveRecord(
    val move: ChessMove,
    val san: String,
    val uci: String,
    val normalizedEpdAfter: String,
)
