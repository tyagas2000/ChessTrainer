package com.chesstrainer.app.training

import androidx.annotation.StringRes
import com.chesstrainer.app.R
import com.chesstrainer.app.chess.GameStatus
import com.chesstrainer.app.chess.PieceColor

enum class EndgameGoal(@param:StringRes val labelRes: Int) {
    WIN(R.string.endgame_goal_win),
    DRAW(R.string.endgame_goal_draw),
}

enum class EndgameCategory(@param:StringRes val labelRes: Int) {
    BASIC_MATES(R.string.endgame_cat_basic_mates),
    PAWN(R.string.endgame_cat_pawn),
    ROOK(R.string.endgame_cat_rook),
    MINOR_AND_QUEEN(R.string.endgame_cat_minor_queen),
}

data class EndgameDrill(
    val id: String,
    @param:StringRes val titleRes: Int,
    val category: EndgameCategory,
    val goal: EndgameGoal,
    val fen: String,
    val playerSide: PieceColor,
    @param:StringRes val hintRes: Int,
    val drawHoldFullMoves: Int = 20,
)

enum class DrillOutcome {
    ONGOING,
    COMPLETED,
    FAILED,
}

object EndgameCatalog {
    val DRILLS: List<EndgameDrill> = listOf(
        // Basic Mates
        EndgameDrill(
            id = "mate_kq_k",
            titleRes = R.string.eg_kq_title,
            category = EndgameCategory.BASIC_MATES,
            goal = EndgameGoal.WIN,
            fen = "4k3/8/8/8/8/8/3Q4/4K3 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hintRes = R.string.eg_kq_hint,
        ),
        EndgameDrill(
            id = "mate_kr_k",
            titleRes = R.string.eg_kr_title,
            category = EndgameCategory.BASIC_MATES,
            goal = EndgameGoal.WIN,
            fen = "4k3/8/8/8/8/8/3R4/4K3 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hintRes = R.string.eg_kr_hint,
        ),
        EndgameDrill(
            id = "mate_kbb_k",
            titleRes = R.string.eg_kbb_title,
            category = EndgameCategory.BASIC_MATES,
            goal = EndgameGoal.WIN,
            fen = "4k3/8/8/8/8/8/2BB4/4K3 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hintRes = R.string.eg_kbb_hint,
        ),
        EndgameDrill(
            id = "mate_kbn_k",
            titleRes = R.string.eg_kbn_title,
            category = EndgameCategory.BASIC_MATES,
            goal = EndgameGoal.WIN,
            fen = "7k/8/5K2/8/4B3/4N3/8/8 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hintRes = R.string.eg_kbn_hint,
        ),

        // Pawn Endgames
        EndgameDrill(
            id = "pawn_opposition",
            titleRes = R.string.eg_opp_title,
            category = EndgameCategory.PAWN,
            goal = EndgameGoal.WIN,
            fen = "4k3/8/8/8/4P3/4K3/8/8 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hintRes = R.string.eg_opp_hint,
        ),
        EndgameDrill(
            id = "pawn_key_squares",
            titleRes = R.string.eg_key_title,
            category = EndgameCategory.PAWN,
            goal = EndgameGoal.WIN,
            fen = "4k3/8/8/8/8/4K3/4P3/8 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hintRes = R.string.eg_key_hint,
        ),
        EndgameDrill(
            id = "pawn_rule_of_square",
            titleRes = R.string.eg_square_title,
            category = EndgameCategory.PAWN,
            goal = EndgameGoal.WIN,
            fen = "8/8/8/k3P3/8/8/8/K7 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hintRes = R.string.eg_square_hint,
        ),
        EndgameDrill(
            id = "pawn_outside_passer",
            titleRes = R.string.eg_passer_title,
            category = EndgameCategory.PAWN,
            goal = EndgameGoal.WIN,
            fen = "8/5pp1/8/3k4/P2P4/4K1PP/8/8 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hintRes = R.string.eg_passer_hint,
        ),

        // Rook Endgames
        EndgameDrill(
            id = "rook_lucena",
            titleRes = R.string.eg_lucena_title,
            category = EndgameCategory.ROOK,
            goal = EndgameGoal.WIN,
            fen = "4K3/4P1k1/8/8/8/8/r7/3R4 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hintRes = R.string.eg_lucena_hint,
        ),
        EndgameDrill(
            id = "rook_philidor",
            titleRes = R.string.eg_philidor_title,
            category = EndgameCategory.ROOK,
            goal = EndgameGoal.DRAW,
            fen = "4k3/7R/r7/3KP3/8/8/8/8 b - - 0 1",
            playerSide = PieceColor.BLACK,
            hintRes = R.string.eg_philidor_hint,
            drawHoldFullMoves = 20,
        ),
        EndgameDrill(
            id = "rook_vancura",
            titleRes = R.string.eg_vancura_title,
            category = EndgameCategory.ROOK,
            goal = EndgameGoal.DRAW,
            fen = "6k1/7R/P4r2/1K6/8/8/8/8 b - - 0 1",
            playerSide = PieceColor.BLACK,
            hintRes = R.string.eg_vancura_hint,
            drawHoldFullMoves = 20,
        ),

        // Minor Piece / Queen
        EndgameDrill(
            id = "qvsp_7th_rank",
            titleRes = R.string.eg_qvsp_title,
            category = EndgameCategory.MINOR_AND_QUEEN,
            goal = EndgameGoal.WIN,
            fen = "8/8/5K2/8/Q7/8/3kp3/8 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hintRes = R.string.eg_qvsp_hint,
        ),
        EndgameDrill(
            id = "wrong_colored_bishop",
            titleRes = R.string.eg_wrong_b_title,
            category = EndgameCategory.MINOR_AND_QUEEN,
            goal = EndgameGoal.DRAW,
            fen = "7k/8/8/5K1P/8/8/4B3/8 b - - 0 1",
            playerSide = PieceColor.BLACK,
            hintRes = R.string.eg_wrong_b_hint,
            drawHoldFullMoves = 20,
        ),
        EndgameDrill(
            id = "opposite_colored_bishops",
            titleRes = R.string.eg_opp_b_title,
            category = EndgameCategory.MINOR_AND_QUEEN,
            goal = EndgameGoal.DRAW,
            fen = "8/3k4/3b4/3P1K2/2B5/8/8/8 b - - 0 1",
            playerSide = PieceColor.BLACK,
            hintRes = R.string.eg_opp_b_hint,
            drawHoldFullMoves = 20,
        ),
    )

    fun findById(id: String): EndgameDrill? = DRILLS.firstOrNull { it.id == id }
}

object EndgameEvaluator {
    /**
     * Evaluates whether the player has achieved or failed the drill objective.
     */
    fun evaluate(
        drill: EndgameDrill,
        status: GameStatus,
        fullMovesPlayed: Int,
        latestEngineMateFromPlayer: Int? = null,
    ): DrillOutcome {
        return when (drill.goal) {
            EndgameGoal.WIN -> when (status) {
                is GameStatus.Checkmate ->
                    if (status.winner == drill.playerSide) DrillOutcome.COMPLETED else DrillOutcome.FAILED
                is GameStatus.Timeout ->
                    if (status.winner == drill.playerSide) DrillOutcome.COMPLETED else DrillOutcome.FAILED
                is GameStatus.Stalemate,
                is GameStatus.DrawInsufficientMaterial,
                is GameStatus.DrawFiftyMoveRule,
                is GameStatus.DrawThreefoldRepetition,
                -> DrillOutcome.FAILED
                GameStatus.Ongoing -> {
                    if (latestEngineMateFromPlayer != null && latestEngineMateFromPlayer in 1..2) {
                        DrillOutcome.ONGOING
                    } else if (latestEngineMateFromPlayer != null && latestEngineMateFromPlayer <= -1) {
                        DrillOutcome.FAILED
                    } else {
                        DrillOutcome.ONGOING
                    }
                }
            }

            EndgameGoal.DRAW -> when (status) {
                is GameStatus.Stalemate,
                is GameStatus.DrawInsufficientMaterial,
                is GameStatus.DrawFiftyMoveRule,
                is GameStatus.DrawThreefoldRepetition,
                -> DrillOutcome.COMPLETED
                is GameStatus.Checkmate ->
                    if (status.winner == drill.playerSide) DrillOutcome.COMPLETED else DrillOutcome.FAILED
                is GameStatus.Timeout ->
                    if (status.winner == drill.playerSide) DrillOutcome.COMPLETED else DrillOutcome.FAILED
                GameStatus.Ongoing ->
                    if (fullMovesPlayed >= drill.drawHoldFullMoves) DrillOutcome.COMPLETED else DrillOutcome.ONGOING
            }
        }
    }
}
