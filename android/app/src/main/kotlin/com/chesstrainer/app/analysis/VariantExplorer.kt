package com.chesstrainer.app.analysis

import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.ChessMove

/**
 * Immutable temporary analysis branch anchored at a mainline history index.
 * Exploring moves here never mutates the underlying GameReviewReport mainline.
 */
data class VariantState(
    val anchorHistoryIndex: Int,
    val baseFen: String,
    val uciMoves: List<String> = emptyList(),
    val sanMoves: List<String> = emptyList(),
    val cursorIndex: Int = 0, // 0 = baseFen, k = after move k-1
) {
    val canStepBack: Boolean get() = cursorIndex > 0
    val canStepForward: Boolean get() = cursorIndex < uciMoves.size

    fun currentBoard(): ChessBoard {
        val board = ChessBoard.fromFen(baseFen)
        val limit = cursorIndex.coerceIn(0, uciMoves.size)
        for (i in 0 until limit) {
            if (board.makeUciMove(uciMoves[i]) == null) break
        }
        return board
    }

    fun currentFen(): String = currentBoard().toFen()

    fun playMove(move: ChessMove): VariantState? {
        val sim = currentBoard()
        val legal = sim.generateLegalMoves()
        val matched = legal.firstOrNull {
            it.from == move.from && it.to == move.to && it.promotion == move.promotion
        } ?: return null
        val rec = sim.makeMove(matched)
        val keptUci = uciMoves.take(cursorIndex)
        val keptSan = sanMoves.take(cursorIndex)
        return copy(
            uciMoves = keptUci + rec.uci,
            sanMoves = keptSan + rec.san,
            cursorIndex = keptUci.size + 1,
        )
    }

    fun stepBack(): VariantState =
        if (canStepBack) copy(cursorIndex = cursorIndex - 1) else this

    fun stepForward(): VariantState =
        if (canStepForward) copy(cursorIndex = cursorIndex + 1) else this

    fun lineSummary(): String {
        if (sanMoves.isEmpty()) return "Başlangıç"
        val active = sanMoves.take(cursorIndex)
        return if (active.isEmpty()) "Varyant başlangıcı" else active.joinToString(" ")
    }

    companion object {
        fun start(anchorHistoryIndex: Int, baseFen: String): VariantState =
            VariantState(anchorHistoryIndex = anchorHistoryIndex, baseFen = baseFen)
    }
}
