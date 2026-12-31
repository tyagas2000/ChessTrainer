package com.chesstrainer.app.chess

import androidx.annotation.StringRes
import com.chesstrainer.app.R

enum class EditorValidationError(@param:StringRes val messageRes: Int) {
    WHITE_KING_COUNT(R.string.editor_err_white_king),
    BLACK_KING_COUNT(R.string.editor_err_black_king),
    PAWN_ON_BACK_RANK(R.string.editor_err_pawn_back_rank),
    OPPONENT_IN_CHECK(R.string.editor_err_opponent_in_check),
}

sealed interface EditorTool {
    data class PlacePiece(val piece: Piece) : EditorTool
    data object Eraser : EditorTool
}

/**
 * Immutable state and validation rules for the offline Board Editor / FEN builder.
 */
data class BoardEditorState(
    val squares: List<Piece?>,
    val sideToMove: PieceColor = PieceColor.WHITE,
    val castleWK: Boolean = true,
    val castleWQ: Boolean = true,
    val castleBK: Boolean = true,
    val castleBQ: Boolean = true,
    val flipped: Boolean = false,
    val selectedTool: EditorTool = EditorTool.PlacePiece(Piece(PieceColor.WHITE, PieceType.QUEEN)),
) {
    init {
        require(squares.size == 64) { "BoardEditorState requires 64 squares" }
    }

    fun pieceAt(sq: Int): Piece? = if (sq in 0..63) squares[sq] else null

    fun tapSquare(sq: Int): BoardEditorState {
        if (sq !in 0..63) return this
        val mutable = squares.toMutableList()
        when (val tool = selectedTool) {
            EditorTool.Eraser -> mutable[sq] = null
            is EditorTool.PlacePiece -> {
                mutable[sq] = if (mutable[sq] == tool.piece) null else tool.piece
            }
        }
        return copy(squares = mutable)
    }

    fun castlingString(): String = buildString(4) {
        val wkHome = squares[Squares.E1] == Piece(PieceColor.WHITE, PieceType.KING)
        val bkHome = squares[Squares.E8] == Piece(PieceColor.BLACK, PieceType.KING)
        if (castleWK && wkHome && squares[Squares.H1] == Piece(PieceColor.WHITE, PieceType.ROOK)) append('K')
        if (castleWQ && wkHome && squares[Squares.A1] == Piece(PieceColor.WHITE, PieceType.ROOK)) append('Q')
        if (castleBK && bkHome && squares[Squares.H8] == Piece(PieceColor.BLACK, PieceType.ROOK)) append('k')
        if (castleBQ && bkHome && squares[Squares.A8] == Piece(PieceColor.BLACK, PieceType.ROOK)) append('q')
        if (isEmpty()) append('-')
    }

    fun toFen(): String = buildString(80) {
        for (rank in 7 downTo 0) {
            var empty = 0
            for (file in 0..7) {
                val p = squares[Squares.of(file, rank)]
                if (p == null) {
                    empty++
                } else {
                    if (empty > 0) {
                        append(empty)
                        empty = 0
                    }
                    append(p.toFenChar())
                }
            }
            if (empty > 0) append(empty)
            if (rank > 0) append('/')
        }
        append(' ')
        append(sideToMove.fenChar)
        append(' ')
        append(castlingString())
        append(" - 0 1")
    }

    fun validate(): List<EditorValidationError> {
        val errors = mutableListOf<EditorValidationError>()
        var whiteKings = 0
        var blackKings = 0
        var pawnOnBackRank = false

        for (sq in 0..63) {
            val p = squares[sq] ?: continue
            if (p.type == PieceType.KING) {
                if (p.color == PieceColor.WHITE) whiteKings++ else blackKings++
            } else if (p.type == PieceType.PAWN) {
                val rank = Squares.rank(sq)
                if (rank == 0 || rank == 7) pawnOnBackRank = true
            }
        }

        if (whiteKings != 1) errors.add(EditorValidationError.WHITE_KING_COUNT)
        if (blackKings != 1) errors.add(EditorValidationError.BLACK_KING_COUNT)
        if (pawnOnBackRank) errors.add(EditorValidationError.PAWN_ON_BACK_RANK)

        if (whiteKings == 1 && blackKings == 1) {
            val board = runCatching { ChessBoard.fromFen(toFen()) }.getOrNull()
            if (board != null && board.inCheck(sideToMove.opposite())) {
                errors.add(EditorValidationError.OPPONENT_IN_CHECK)
            }
        }

        return errors
    }

    val isValid: Boolean get() = validate().isEmpty()

    companion object {
        fun empty(): BoardEditorState = BoardEditorState(
            squares = List(64) { null },
            sideToMove = PieceColor.WHITE,
            castleWK = false,
            castleWQ = false,
            castleBK = false,
            castleBQ = false,
        )

        fun startpos(): BoardEditorState = fromFen(ChessBoard.STARTPOS_FEN).getOrThrow()

        fun fromFen(fen: String): Result<BoardEditorState> = runCatching {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 2) { "Invalid FEN" }
            val ranks = parts[0].split('/')
            require(ranks.size == 8) { "FEN must have 8 ranks" }

            val list = MutableList<Piece?>(64) { null }
            for (i in 0..7) {
                val rank = 7 - i
                var file = 0
                for (ch in ranks[i]) {
                    if (ch.isDigit()) {
                        val step = ch - '0'
                        require(step in 1..8) { "Invalid empty count" }
                        file += step
                    } else {
                        val piece = Piece.fromFenChar(ch) ?: error("Invalid piece '$ch'")
                        require(file in 0..7) { "Rank overflow" }
                        list[Squares.of(file, rank)] = piece
                        file++
                    }
                }
                require(file == 8) { "Rank width mismatch" }
            }

            val side = when (parts[1]) {
                "w" -> PieceColor.WHITE
                "b" -> PieceColor.BLACK
                else -> error("Invalid side '${parts[1]}'")
            }

            val castlePart = parts.getOrNull(2) ?: "-"
            if (castlePart != "-") {
                require(castlePart.all { it in "KQkq" }) { "Invalid castling field '$castlePart'" }
            }

            BoardEditorState(
                squares = list,
                sideToMove = side,
                castleWK = 'K' in castlePart,
                castleWQ = 'Q' in castlePart,
                castleBK = 'k' in castlePart,
                castleBQ = 'q' in castlePart,
            )
        }
    }
}
