package com.chesstrainer.app

import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.GameStatus
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.chess.PieceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessBoardTest {
    @Test
    fun perft_startpos_and_kiwipete() {
        val start = ChessBoard.startpos()
        assertEquals(20L, start.perft(1))
        assertEquals(400L, start.perft(2))
        assertEquals(8_902L, start.perft(3))

        val kiwipete = ChessBoard.fromFen(
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        )
        assertEquals(48L, kiwipete.perft(1))
        assertEquals(2_039L, kiwipete.perft(2))
    }

    @Test
    fun normalized_epd_handles_en_passant_like_python_chess() {
        // After 1. e4 c5, FEN has ep square c6, but NO legal ep capture exists -> EPD must use "-".
        val sicilian = ChessBoard.startpos()
        assertNotNull(sicilian.makeUciMove("e2e4"))
        assertNotNull(sicilian.makeUciMove("c7c5"))
        assertTrue(sicilian.toFen().contains(" c6 "))
        assertEquals(
            "rnbqkbnr/pp1ppppp/8/2p5/4P3/8/PPPP1PPP/RNBQKBNR w KQkq -",
            sicilian.toNormalizedEpd(),
        )

        // When a legal ep capture EXISTS (e.g. e5 pawn capturing d5->d6), EPD must include "d6".
        val legalEp = ChessBoard.fromFen("rnbqkbnr/ppp1pppp/8/3pP3/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2")
        assertEquals(
            "rnbqkbnr/ppp1pppp/8/3pP3/8/8/PPPP1PPP/RNBQKBNR w KQkq d6",
            legalEp.toNormalizedEpd(),
        )

        // Horizontal rank pin makes ep ILLEGAL -> EPD must normalize to "-".
        val pinnedEp = ChessBoard.fromFen("8/8/8/KPp4r/8/8/8/4k3 w - c6 0 1")
        assertNull(pinnedEp.parseUciMove("b5c6"))
        assertEquals("8/8/8/KPp4r/8/8/8/4k3 w - -", pinnedEp.toNormalizedEpd())
    }

    @Test
    fun castling_and_promotion_and_undo() {
        val board = ChessBoard.fromFen("r3k2r/Pppp1ppp/8/8/8/8/PPPP1PPP/R3K2R w KQkq - 0 1")
        val origFen = board.toFen()
        val castle = board.makeUciMove("e1g1")
        assertNotNull(castle)
        assertEquals("O-O", castle!!.san)
        assertNotNull(board.undo())
        assertEquals(origFen, board.toFen())

        val promoBoard = ChessBoard.fromFen("4k2r/Pppp1ppp/8/8/8/8/PPPP1PPP/R3K2R w KQkq - 0 1")
        val promoOrig = promoBoard.toFen()
        val promo = promoBoard.makeUciMove("a7a8q")
        assertNotNull(promo)
        assertEquals(PieceType.QUEEN, promo!!.move.promotion)
        assertNotNull(promoBoard.undo())
        assertEquals(promoOrig, promoBoard.toFen())
    }

    @Test
    fun end_game_statuses() {
        // Checkmate (Black checkmated)
        val mate = ChessBoard.fromFen("6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1")
        val m = mate.makeUciMove("e1e8")
        assertNotNull(m)
        assertTrue(m!!.san.endsWith("#"))
        assertEquals(GameStatus.Checkmate(PieceColor.WHITE), mate.status())

        // Stalemate
        val stalemate = ChessBoard.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertEquals(GameStatus.Stalemate, stalemate.status())

        // Insufficient material (K+B vs K+B same color)
        val sameBishops = ChessBoard.fromFen("4k2b/8/8/8/8/8/8/B3K3 w - - 0 1")
        assertEquals(GameStatus.DrawInsufficientMaterial, sameBishops.status())

        // Fifty-move rule
        val fifty = ChessBoard.fromFen("4k3/8/8/8/8/8/4R3/4K3 w - - 100 60")
        assertEquals(GameStatus.DrawFiftyMoveRule, fifty.status())

        // Threefold repetition
        val rep = ChessBoard.startpos()
        for (uci in listOf("g1f3", "g8f6", "f3g1", "f6g8", "g1f3", "g8f6", "f3g1", "f6g8")) {
            assertNotNull(rep.makeUciMove(uci))
        }
        assertEquals(GameStatus.DrawThreefoldRepetition, rep.status())
    }

    @Test
    fun pgn_export_contains_headers_and_san() {
        val board = ChessBoard.startpos()
        board.makeUciMove("e2e4")
        board.makeUciMove("e7e5")
        board.makeUciMove("g1f3")
        val pgn = board.exportPgn(eco = "C20", openingName = "King's Pawn Game")
        assertTrue(pgn.contains("""[ECO "C20"]"""))
        assertTrue(pgn.contains("1. e4 e5 2. Nf3 *"))
    }
}
