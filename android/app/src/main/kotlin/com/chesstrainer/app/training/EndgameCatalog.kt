package com.chesstrainer.app.training

import com.chesstrainer.app.chess.GameStatus
import com.chesstrainer.app.chess.PieceColor

enum class EndgameGoal(val label: String) {
    WIN("Kazan"),
    DRAW("Berabere Tut"),
}

enum class EndgameCategory(val label: String) {
    BASIC_MATES("Temel Matlar"),
    PAWN("Piyon Oyunsonları"),
    ROOK("Kale Oyunsonları"),
    MINOR_AND_QUEEN("Hafif Taş / Vezir"),
}

data class EndgameDrill(
    val id: String,
    val title: String,
    val category: EndgameCategory,
    val goal: EndgameGoal,
    val fen: String,
    val playerSide: PieceColor,
    val hint: String,
    val drawHoldFullMoves: Int = 20,
)

enum class DrillOutcome {
    ONGOING,
    COMPLETED,
    FAILED,
}

object EndgameCatalog {
    val DRILLS: List<EndgameDrill> = listOf(
        // Temel Matlar
        EndgameDrill(
            id = "mate_kq_k",
            title = "Vezir ve Şah Matı",
            category = EndgameCategory.BASIC_MATES,
            goal = EndgameGoal.WIN,
            fen = "4k3/8/8/8/8/8/3Q4/4K3 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hint = "Vezirle rakip şahı kenara sıkıştır, ardından kendi şahını yaklaştır. Pat vermemeye dikkat et!",
        ),
        EndgameDrill(
            id = "mate_kr_k",
            title = "Kale ve Şah Matı",
            category = EndgameCategory.BASIC_MATES,
            goal = EndgameGoal.WIN,
            fen = "4k3/8/8/8/8/8/3R4/4K3 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hint = "Kutu yöntemini kullan: Kale ile şahın alanını daralt, şahını omuzlaşmaya getirip kenarda mat et.",
        ),
        EndgameDrill(
            id = "mate_kbb_k",
            title = "Çift Fil Matı",
            category = EndgameCategory.BASIC_MATES,
            goal = EndgameGoal.WIN,
            fen = "4k3/8/8/8/8/8/2BB4/4K3 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hint = "İki fil yan yana çapraz bariyer kurar; rakip şahı tahtanın herhangi bir köşesine sürükle.",
        ),
        EndgameDrill(
            id = "mate_kbn_k",
            title = "Fil ve At Matı",
            category = EndgameCategory.BASIC_MATES,
            goal = EndgameGoal.WIN,
            fen = "7k/8/5K2/8/4B3/4N3/8/8 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hint = "Mat yalnızca filin rengindeki köşelerde olur (burada açık renkli a8 veya h1).",
        ),

        // Piyon Oyunsonları
        EndgameDrill(
            id = "pawn_opposition",
            title = "Omuzlaşma (Opposition)",
            category = EndgameCategory.PAWN,
            goal = EndgameGoal.WIN,
            fen = "4k3/8/8/8/4P3/4K3/8/8 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hint = "Şahını piyonun önüne çıkarıp doğrudan omuzlaşmayı alarak vezir çıkış yolunu aç.",
        ),
        EndgameDrill(
            id = "pawn_key_squares",
            title = "Anahtar Kareler",
            category = EndgameCategory.PAWN,
            goal = EndgameGoal.WIN,
            fen = "4k3/8/8/8/8/4K3/4P3/8 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hint = "Piyonu erken sürme! Önce şahınla 4. yataydaki anahtar karelere (d4, e4, f4) ulaş.",
        ),
        EndgameDrill(
            id = "pawn_rule_of_square",
            title = "Kare Kuralı",
            category = EndgameCategory.PAWN,
            goal = EndgameGoal.WIN,
            fen = "8/8/8/k3P3/8/8/8/K7 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hint = "e6 hamlesiyle siyah şahı piyonun karesinin dışında bırak ve vezire koş.",
        ),
        EndgameDrill(
            id = "pawn_outside_passer",
            title = "Uzak Geçer Piyon",
            category = EndgameCategory.PAWN,
            goal = EndgameGoal.WIN,
            fen = "8/5pp1/8/3k4/P2P4/4K1PP/8/8 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hint = "a-piyonunu yem olarak kullanarak siyah şahı uzaklaştır ve şah kanadındaki piyonları topla.",
        ),

        // Kale Oyunsonları
        EndgameDrill(
            id = "rook_lucena",
            title = "Lucena Köprüsü",
            category = EndgameCategory.ROOK,
            goal = EndgameGoal.WIN,
            fen = "4K3/4P1k1/8/8/8/8/r7/3R4 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hint = "Kaleni 4. yataya (Rd4) yerleştirerek köprü kur; şahın ilerleyince kalenle şahları kapat.",
        ),
        EndgameDrill(
            id = "rook_philidor",
            title = "Philidor Savunması",
            category = EndgameCategory.ROOK,
            goal = EndgameGoal.DRAW,
            fen = "4k3/7R/r7/3KP3/8/8/8/8 b - - 0 1",
            playerSide = PieceColor.BLACK,
            hint = "Kalenle 6. yatayı tut! Beyaz piyon e6 sürerse kaleni hemen 1. yataya indirip arkadan şah çek.",
            drawHoldFullMoves = 20,
        ),
        EndgameDrill(
            id = "rook_vancura",
            title = "Vancura Savunması",
            category = EndgameCategory.ROOK,
            goal = EndgameGoal.DRAW,
            fen = "6k1/7R/P4r2/1K6/8/8/8/8 b - - 0 1",
            playerSide = PieceColor.BLACK,
            hint = "a6 piyonuna yandan saldır ve beyaz şah piyonu korumaya yaklaşırken yan şahlarla oyala.",
            drawHoldFullMoves = 20,
        ),

        // Hafif Taş / Vezir
        EndgameDrill(
            id = "qvsp_7th_rank",
            title = "Vezir vs 7. Yatay Piyonu",
            category = EndgameCategory.MINOR_AND_QUEEN,
            goal = EndgameGoal.WIN,
            fen = "8/8/5K2/8/Q7/8/3kp3/8 w - - 0 1",
            playerSide = PieceColor.WHITE,
            hint = "Zikzak şahlarla siyah şahı piyonun önüne (e1) zorla; o tempoda kendi şahını bir adım yaklaştır.",
        ),
        EndgameDrill(
            id = "wrong_colored_bishop",
            title = "Yanlış Renkli Fil Beraberliği",
            category = EndgameCategory.MINOR_AND_QUEEN,
            goal = EndgameGoal.DRAW,
            fen = "7k/8/8/5K1P/8/8/4B3/8 b - - 0 1",
            playerSide = PieceColor.BLACK,
            hint = "h8 köşesine yapış! Filin rengi çıkış karesiyle uyuşmadığı için şahın oradan çıkarılamaz.",
            drawHoldFullMoves = 20,
        ),
        EndgameDrill(
            id = "opposite_colored_bishops",
            title = "Ters Renkli Filler",
            category = EndgameCategory.MINOR_AND_QUEEN,
            goal = EndgameGoal.DRAW,
            fen = "8/3k4/3b4/3P1K2/2B5/8/8/8 b - - 0 1",
            playerSide = PieceColor.BLACK,
            hint = "d6/e7 karelerinde geçer piyonun önündeki koyu kareleri bloke et; beyaz fil bu kareleri kontrol edemez.",
            drawHoldFullMoves = 20,
        ),
    )

    fun findById(id: String): EndgameDrill? = DRILLS.firstOrNull { it.id == id }
}

object EndgameEvaluator {
    /**
     * Evaluates whether the player has achieved or failed the drill objective.
     *
     * @param drill Active endgame drill definition.
     * @param status Current board game status.
     * @param fullMovesPlayed Number of full moves completed since drill start.
     * @param latestEngineMateFromPlayer Mate score from the player's perspective (positive = player mates).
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
                        DrillOutcome.ONGOING // Let user actually deliver the mate in 1-2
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
