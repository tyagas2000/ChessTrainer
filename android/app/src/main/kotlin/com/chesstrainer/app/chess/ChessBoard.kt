package com.chesstrainer.app.chess

import kotlin.math.abs

class ChessBoard private constructor(
    private val squares: Array<Piece?>,
    sideToMove: PieceColor,
    castling: Int,
    epSquare: Int?,
    halfmoveClock: Int,
    fullmoveNumber: Int,
    initialFen: String,
) {
    var sideToMove: PieceColor = sideToMove
        private set
    var castlingRights: Int = castling
        private set
    var epSquare: Int? = epSquare
        private set
    var halfmoveClock: Int = halfmoveClock
        private set
    var fullmoveNumber: Int = fullmoveNumber
        private set
    val initialFen: String = initialFen

    private val undoStack = ArrayDeque<UndoEntry>()
    private val positionCounts = HashMap<String, Int>()
    val moveHistory = mutableListOf<PlayedMoveRecord>()

    init {
        val epd = toNormalizedEpd()
        positionCounts[epd] = 1
    }

    private class UndoEntry(
        val move: ChessMove,
        val captured: Piece?,
        val capturedSquare: Int,
        val prevCastling: Int,
        val prevEpSquare: Int?,
        val prevHalfmove: Int,
        val prevFullmove: Int,
        val epdAfter: String,
    )

    fun copy(): ChessBoard {
        val clone = ChessBoard(
            squares = squares.copyOf(),
            sideToMove = sideToMove,
            castling = castlingRights,
            epSquare = epSquare,
            halfmoveClock = halfmoveClock,
            fullmoveNumber = fullmoveNumber,
            initialFen = initialFen,
        )
        clone.positionCounts.clear()
        clone.positionCounts.putAll(positionCounts)
        clone.moveHistory.addAll(moveHistory)
        return clone
    }

    fun pieceAt(sq: Int): Piece? = if (sq in 0..63) squares[sq] else null

    fun kingSquare(color: PieceColor): Int {
        for (sq in 0..63) {
            val p = squares[sq]
            if (p != null && p.color == color && p.type == PieceType.KING) return sq
        }
        error("King not found for $color")
    }

    fun inCheck(color: PieceColor = sideToMove): Boolean =
        isSquareAttacked(kingSquare(color), color.opposite())

    fun lastMove(): ChessMove? = moveHistory.lastOrNull()?.move

    fun canUndo(): Boolean = undoStack.isNotEmpty()

    fun isSquareAttacked(sq: Int, byColor: PieceColor): Boolean {
        val f = Squares.file(sq)
        val r = Squares.rank(sq)

        // Pawn attacks
        val pawnRank = if (byColor == PieceColor.WHITE) r - 1 else r + 1
        if (pawnRank in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = f + df
                if (pf in 0..7) {
                    val p = squares[Squares.of(pf, pawnRank)]
                    if (p != null && p.color == byColor && p.type == PieceType.PAWN) return true
                }
            }
        }

        // Knight attacks
        for ((df, dr) in KNIGHT_OFFSETS) {
            val nf = f + df
            val nr = r + dr
            if (nf in 0..7 && nr in 0..7) {
                val p = squares[Squares.of(nf, nr)]
                if (p != null && p.color == byColor && p.type == PieceType.KNIGHT) return true
            }
        }

        // King attacks
        for ((df, dr) in KING_OFFSETS) {
            val kf = f + df
            val kr = r + dr
            if (kf in 0..7 && kr in 0..7) {
                val p = squares[Squares.of(kf, kr)]
                if (p != null && p.color == byColor && p.type == PieceType.KING) return true
            }
        }

        // Orthogonal sliders (rook / queen)
        for ((df, dr) in ROOK_DIRS) {
            var cf = f + df
            var cr = r + dr
            while (cf in 0..7 && cr in 0..7) {
                val p = squares[Squares.of(cf, cr)]
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                cf += df
                cr += dr
            }
        }

        // Diagonal sliders (bishop / queen)
        for ((df, dr) in BISHOP_DIRS) {
            var cf = f + df
            var cr = r + dr
            while (cf in 0..7 && cr in 0..7) {
                val p = squares[Squares.of(cf, cr)]
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                cf += df
                cr += dr
            }
        }

        return false
    }

    fun generateLegalMoves(): List<ChessMove> {
        val us = sideToMove
        val pseudo = ArrayList<ChessMove>(48)
        generatePseudoLegalMoves(us, pseudo)
        val legal = ArrayList<ChessMove>(pseudo.size)
        for (m in pseudo) {
            val saved = applyRaw(m)
            val illegal = isSquareAttacked(kingSquare(us), us.opposite())
            undoRaw(saved)
            if (!illegal) {
                legal.add(m)
            }
        }
        return legal
    }

    fun legalMovesFrom(fromSq: Int): List<ChessMove> =
        generateLegalMoves().filter { it.from == fromSq }

    private fun generatePseudoLegalMoves(us: PieceColor, out: MutableList<ChessMove>) {
        val them = us.opposite()
        for (sq in 0..63) {
            val piece = squares[sq] ?: continue
            if (piece.color != us) continue
            val f = Squares.file(sq)
            val r = Squares.rank(sq)
            when (piece.type) {
                PieceType.PAWN -> generatePawnMoves(us, them, sq, f, r, out)
                PieceType.KNIGHT -> {
                    for ((df, dr) in KNIGHT_OFFSETS) {
                        val nf = f + df; val nr = r + dr
                        if (nf !in 0..7 || nr !in 0..7) continue
                        val to = Squares.of(nf, nr)
                        if (squares[to]?.color != us) out.add(ChessMove(sq, to))
                    }
                }
                PieceType.BISHOP -> generateSliderMoves(us, sq, f, r, BISHOP_DIRS, out)
                PieceType.ROOK -> generateSliderMoves(us, sq, f, r, ROOK_DIRS, out)
                PieceType.QUEEN -> {
                    generateSliderMoves(us, sq, f, r, BISHOP_DIRS, out)
                    generateSliderMoves(us, sq, f, r, ROOK_DIRS, out)
                }
                PieceType.KING -> {
                    for ((df, dr) in KING_OFFSETS) {
                        val nf = f + df; val nr = r + dr
                        if (nf !in 0..7 || nr !in 0..7) continue
                        val to = Squares.of(nf, nr)
                        if (squares[to]?.color != us) out.add(ChessMove(sq, to))
                    }
                    generateCastlingMoves(us, them, out)
                }
            }
        }
    }

    private fun generatePawnMoves(
        us: PieceColor,
        them: PieceColor,
        sq: Int,
        f: Int,
        r: Int,
        out: MutableList<ChessMove>,
    ) {
        val dir = if (us == PieceColor.WHITE) 1 else -1
        val startRank = if (us == PieceColor.WHITE) 1 else 6
        val promoRank = if (us == PieceColor.WHITE) 7 else 0
        val nextRank = r + dir
        if (nextRank !in 0..7) return

        // Single push
        val oneSq = Squares.of(f, nextRank)
        if (squares[oneSq] == null) {
            if (nextRank == promoRank) {
                for (promo in PieceType.PROMOTION_OPTIONS) {
                    out.add(ChessMove(sq, oneSq, promotion = promo))
                }
            } else {
                out.add(ChessMove(sq, oneSq))
                if (r == startRank) {
                    val twoSq = Squares.of(f, r + 2 * dir)
                    if (squares[twoSq] == null) {
                        out.add(ChessMove(sq, twoSq, isDoublePawnPush = true))
                    }
                }
            }
        }

        // Captures & en passant
        val ep = epSquare
        for (df in intArrayOf(-1, 1)) {
            val nf = f + df
            if (nf !in 0..7) continue
            val targetSq = Squares.of(nf, nextRank)
            val targetPiece = squares[targetSq]
            if (targetPiece != null && targetPiece.color == them) {
                if (nextRank == promoRank) {
                    for (promo in PieceType.PROMOTION_OPTIONS) {
                        out.add(ChessMove(sq, targetSq, promotion = promo))
                    }
                } else {
                    out.add(ChessMove(sq, targetSq))
                }
            } else if (ep != null && targetSq == ep) {
                out.add(ChessMove(sq, targetSq, isEnPassant = true))
            }
        }
    }

    private fun generateSliderMoves(
        us: PieceColor,
        sq: Int,
        f: Int,
        r: Int,
        dirs: Array<IntArray>,
        out: MutableList<ChessMove>,
    ) {
        for ((df, dr) in dirs) {
            var cf = f + df
            var cr = r + dr
            while (cf in 0..7 && cr in 0..7) {
                val to = Squares.of(cf, cr)
                val target = squares[to]
                if (target == null) {
                    out.add(ChessMove(sq, to))
                } else {
                    if (target.color != us) out.add(ChessMove(sq, to))
                    break
                }
                cf += df
                cr += dr
            }
        }
    }

    private fun generateCastlingMoves(
        us: PieceColor,
        them: PieceColor,
        out: MutableList<ChessMove>,
    ) {
        if (us == PieceColor.WHITE) {
            if ((castlingRights and CASTLE_WK) != 0 &&
                squares[Squares.E1] == Piece(PieceColor.WHITE, PieceType.KING) &&
                squares[Squares.H1] == Piece(PieceColor.WHITE, PieceType.ROOK) &&
                squares[Squares.F1] == null && squares[Squares.G1] == null &&
                !isSquareAttacked(Squares.E1, them) &&
                !isSquareAttacked(Squares.F1, them) &&
                !isSquareAttacked(Squares.G1, them)
            ) {
                out.add(ChessMove(Squares.E1, Squares.G1, isCastle = true))
            }
            if ((castlingRights and CASTLE_WQ) != 0 &&
                squares[Squares.E1] == Piece(PieceColor.WHITE, PieceType.KING) &&
                squares[Squares.A1] == Piece(PieceColor.WHITE, PieceType.ROOK) &&
                squares[Squares.D1] == null && squares[Squares.C1] == null && squares[Squares.B1] == null &&
                !isSquareAttacked(Squares.E1, them) &&
                !isSquareAttacked(Squares.D1, them) &&
                !isSquareAttacked(Squares.C1, them)
            ) {
                out.add(ChessMove(Squares.E1, Squares.C1, isCastle = true))
            }
        } else {
            if ((castlingRights and CASTLE_BK) != 0 &&
                squares[Squares.E8] == Piece(PieceColor.BLACK, PieceType.KING) &&
                squares[Squares.H8] == Piece(PieceColor.BLACK, PieceType.ROOK) &&
                squares[Squares.F8] == null && squares[Squares.G8] == null &&
                !isSquareAttacked(Squares.E8, them) &&
                !isSquareAttacked(Squares.F8, them) &&
                !isSquareAttacked(Squares.G8, them)
            ) {
                out.add(ChessMove(Squares.E8, Squares.G8, isCastle = true))
            }
            if ((castlingRights and CASTLE_BQ) != 0 &&
                squares[Squares.E8] == Piece(PieceColor.BLACK, PieceType.KING) &&
                squares[Squares.A8] == Piece(PieceColor.BLACK, PieceType.ROOK) &&
                squares[Squares.D8] == null && squares[Squares.C8] == null && squares[Squares.B8] == null &&
                !isSquareAttacked(Squares.E8, them) &&
                !isSquareAttacked(Squares.D8, them) &&
                !isSquareAttacked(Squares.C8, them)
            ) {
                out.add(ChessMove(Squares.E8, Squares.C8, isCastle = true))
            }
        }
    }

    private fun applyRaw(move: ChessMove): UndoEntry {
        val us = sideToMove
        val moved = squares[move.from] ?: error("No piece on ${Squares.toAlgebraic(move.from)}")
        val capSq = if (move.isEnPassant) {
            if (us == PieceColor.WHITE) move.to - 8 else move.to + 8
        } else {
            move.to
        }
        val captured = squares[capSq]

        val undo = UndoEntry(
            move = move,
            captured = captured,
            capturedSquare = capSq,
            prevCastling = castlingRights,
            prevEpSquare = epSquare,
            prevHalfmove = halfmoveClock,
            prevFullmove = fullmoveNumber,
            epdAfter = "",
        )

        squares[move.from] = null
        if (move.isEnPassant) {
            squares[capSq] = null
        }
        squares[move.to] = if (move.promotion != null) Piece(us, move.promotion) else moved

        if (move.isCastle) {
            when (move.to) {
                Squares.G1 -> { squares[Squares.F1] = squares[Squares.H1]; squares[Squares.H1] = null }
                Squares.C1 -> { squares[Squares.D1] = squares[Squares.A1]; squares[Squares.A1] = null }
                Squares.G8 -> { squares[Squares.F8] = squares[Squares.H8]; squares[Squares.H8] = null }
                Squares.C8 -> { squares[Squares.D8] = squares[Squares.A8]; squares[Squares.A8] = null }
            }
        }

        // Update castling rights
        var newCastling = castlingRights
        newCastling = newCastling and CASTLING_MASK[move.from] and CASTLING_MASK[move.to]
        castlingRights = newCastling

        epSquare = if (move.isDoublePawnPush) {
            if (us == PieceColor.WHITE) move.from + 8 else move.from - 8
        } else {
            null
        }

        halfmoveClock = if (moved.type == PieceType.PAWN || captured != null) 0 else halfmoveClock + 1
        if (us == PieceColor.BLACK) fullmoveNumber++
        sideToMove = us.opposite()

        return undo
    }

    private fun undoRaw(undo: UndoEntry) {
        val us = sideToMove.opposite()
        sideToMove = us
        val m = undo.move

        val placed = squares[m.to] ?: error("Missing piece on target")
        squares[m.from] = if (m.promotion != null) Piece(us, PieceType.PAWN) else placed
        squares[m.to] = null
        if (undo.captured != null) {
            squares[undo.capturedSquare] = undo.captured
        }

        if (m.isCastle) {
            when (m.to) {
                Squares.G1 -> { squares[Squares.H1] = squares[Squares.F1]; squares[Squares.F1] = null }
                Squares.C1 -> { squares[Squares.A1] = squares[Squares.D1]; squares[Squares.D1] = null }
                Squares.G8 -> { squares[Squares.H8] = squares[Squares.F8]; squares[Squares.F8] = null }
                Squares.C8 -> { squares[Squares.A8] = squares[Squares.D8]; squares[Squares.D8] = null }
            }
        }

        castlingRights = undo.prevCastling
        epSquare = undo.prevEpSquare
        halfmoveClock = undo.prevHalfmove
        fullmoveNumber = undo.prevFullmove
    }

    fun makeMove(move: ChessMove): PlayedMoveRecord {
        val legal = generateLegalMoves()
        val matched = legal.firstOrNull {
            it.from == move.from && it.to == move.to && it.promotion == move.promotion
        } ?: error("Illegal move: ${move.toUci()} at ${toFen()}")
        return makeLegalMove(matched, legal)
    }

    fun makeUciMove(uci: String): PlayedMoveRecord? {
        val legal = generateLegalMoves()
        val move = parseUciMove(uci, legal) ?: return null
        return makeLegalMove(move, legal)
    }

    fun parseUciMove(uci: String, legalMoves: List<ChessMove> = generateLegalMoves()): ChessMove? {
        val trimmed = uci.trim().lowercase()
        if (trimmed.length < 4 || trimmed.length > 5) return null
        val from = Squares.fromAlgebraic(trimmed.substring(0, 2)) ?: return null
        val to = Squares.fromAlgebraic(trimmed.substring(2, 4)) ?: return null
        val promo = if (trimmed.length == 5) PieceType.fromPromoChar(trimmed[4]) ?: return null else null
        return legalMoves.firstOrNull { it.from == from && it.to == to && it.promotion == promo }
    }

    fun parseSanMove(san: String, legalMoves: List<ChessMove> = generateLegalMoves()): ChessMove? {
        var cleaned = san.trim()
        // Strip trailing check, mate, and annotation glyphs (+, #, !, ?)
        while (cleaned.isNotEmpty() && cleaned.last() in "+#!?") {
            cleaned = cleaned.dropLast(1)
        }
        if (cleaned.isEmpty()) return null

        // Castling (letter O or digit 0)
        val castleNorm = cleaned.replace('0', 'O')
        if (castleNorm == "O-O") {
            return legalMoves.firstOrNull { it.isCastle && Squares.file(it.to) == 6 }
        }
        if (castleNorm == "O-O-O") {
            return legalMoves.firstOrNull { it.isCastle && Squares.file(it.to) == 2 }
        }

        // Handle promotion (=Q, =R, =B, =N or bare trailing Q/R/B/N on pawn moves)
        var promotion: PieceType? = null
        val eqIdx = cleaned.indexOf('=')
        if (eqIdx >= 0) {
            val promoChar = cleaned.getOrNull(eqIdx + 1) ?: return null
            promotion = PieceType.fromPromoChar(promoChar) ?: return null
            cleaned = cleaned.substring(0, eqIdx)
        }

        // Remove capture marker
        cleaned = cleaned.replace("x", "")
        if (cleaned.length < 2) return null

        // Check trailing promotion letter without '=' (e.g., e8Q)
        if (promotion == null && cleaned.last() in "QRBNqrbn" && cleaned.length >= 3) {
            val maybePromo = PieceType.fromPromoChar(cleaned.last())
            val prevTwo = cleaned.substring(cleaned.length - 3, cleaned.length - 1)
            if (maybePromo != null && Squares.fromAlgebraic(prevTwo) != null) {
                promotion = maybePromo
                cleaned = cleaned.dropLast(1)
            }
        }

        val pieceType: PieceType
        val body: String
        if (cleaned[0] in "NBRQK") {
            pieceType = when (cleaned[0]) {
                'N' -> PieceType.KNIGHT
                'B' -> PieceType.BISHOP
                'R' -> PieceType.ROOK
                'Q' -> PieceType.QUEEN
                'K' -> PieceType.KING
                else -> return null
            }
            body = cleaned.substring(1)
        } else {
            pieceType = PieceType.PAWN
            body = cleaned
        }

        if (body.length < 2) return null
        val destStr = body.takeLast(2)
        val destSq = Squares.fromAlgebraic(destStr) ?: return null
        val disambig = body.dropLast(2)

        var reqFile: Int? = null
        var reqRank: Int? = null
        when (disambig.length) {
            0 -> Unit
            1 -> {
                val ch = disambig[0]
                if (ch in 'a'..'h') reqFile = ch - 'a'
                else if (ch in '1'..'8') reqRank = ch - '1'
                else return null
            }
            2 -> {
                val sq = Squares.fromAlgebraic(disambig) ?: return null
                reqFile = Squares.file(sq)
                reqRank = Squares.rank(sq)
            }
            else -> return null
        }

        return legalMoves.firstOrNull { m ->
            val p = squares[m.from] ?: return@firstOrNull false
            if (p.type != pieceType) return@firstOrNull false
            if (m.to != destSq) return@firstOrNull false
            if (m.promotion != promotion) return@firstOrNull false
            if (reqFile != null && Squares.file(m.from) != reqFile) return@firstOrNull false
            if (reqRank != null && Squares.rank(m.from) != reqRank) return@firstOrNull false
            true
        }
    }

    fun sanForUci(uci: String): String? {
        val legal = generateLegalMoves()
        val move = parseUciMove(uci, legal) ?: return null
        val sanBase = buildSanBase(move, legal)
        val saved = applyRaw(move)
        val suffix = when {
            inCheck(sideToMove) -> if (generateLegalMoves().isEmpty()) "#" else "+"
            else -> ""
        }
        undoRaw(saved)
        return sanBase + suffix
    }

    fun materialScore(color: PieceColor): Int {
        var total = 0
        for (sq in 0..63) {
            val p = squares[sq] ?: continue
            if (p.color != color) continue
            total += when (p.type) {
                PieceType.PAWN -> 1
                PieceType.KNIGHT -> 3
                PieceType.BISHOP -> 3
                PieceType.ROOK -> 5
                PieceType.QUEEN -> 9
                PieceType.KING -> 0
            }
        }
        return total
    }

    /**
     * Computes captured opponent piece glyphs for `forColor` (relative to standard starting material)
     * plus material difference (`forColor - opponent`).
     */
    fun capturedPiecesText(forColor: PieceColor): Pair<String, Int> {
        val opponent = forColor.opposite()
        val startCounts = mapOf(
            PieceType.QUEEN to 1,
            PieceType.ROOK to 2,
            PieceType.BISHOP to 2,
            PieceType.KNIGHT to 2,
            PieceType.PAWN to 8,
        )
        val remaining = mutableMapOf<PieceType, Int>()
        for (sq in 0..63) {
            val p = squares[sq] ?: continue
            if (p.color == opponent && p.type != PieceType.KING) {
                remaining[p.type] = (remaining[p.type] ?: 0) + 1
            }
        }
        val glyphOrder = listOf(
            PieceType.QUEEN to "♛",
            PieceType.ROOK to "♜",
            PieceType.BISHOP to "♝",
            PieceType.KNIGHT to "♞",
            PieceType.PAWN to "♟",
        )
        val sb = StringBuilder()
        for ((type, glyph) in glyphOrder) {
            val missing = ((startCounts[type] ?: 0) - (remaining[type] ?: 0)).coerceAtLeast(0)
            repeat(missing) { sb.append(glyph) }
        }
        val diff = materialScore(forColor) - materialScore(opponent)
        return sb.toString() to diff
    }

    private fun makeLegalMove(move: ChessMove, legalBefore: List<ChessMove>): PlayedMoveRecord {
        val sanBase = buildSanBase(move, legalBefore)
        val rawUndo = applyRaw(move)
        val epdAfter = toNormalizedEpd()

        val suffix = when {
            inCheck(sideToMove) -> if (generateLegalMoves().isEmpty()) "#" else "+"
            else -> ""
        }
        val san = sanBase + suffix
        val record = PlayedMoveRecord(
            move = move,
            san = san,
            uci = move.toUci(),
            normalizedEpdAfter = epdAfter,
        )

        val storedUndo = UndoEntry(
            move = rawUndo.move,
            captured = rawUndo.captured,
            capturedSquare = rawUndo.capturedSquare,
            prevCastling = rawUndo.prevCastling,
            prevEpSquare = rawUndo.prevEpSquare,
            prevHalfmove = rawUndo.prevHalfmove,
            prevFullmove = rawUndo.prevFullmove,
            epdAfter = epdAfter,
        )
        undoStack.addLast(storedUndo)
        moveHistory.add(record)
        positionCounts[epdAfter] = (positionCounts[epdAfter] ?: 0) + 1
        return record
    }

    fun undo(): PlayedMoveRecord? {
        val undo = undoStack.removeLastOrNull() ?: return null
        val prevCount = positionCounts[undo.epdAfter] ?: 1
        if (prevCount <= 1) positionCounts.remove(undo.epdAfter) else positionCounts[undo.epdAfter] = prevCount - 1
        undoRaw(undo)
        return moveHistory.removeAt(moveHistory.lastIndex)
    }

    private fun buildSanBase(move: ChessMove, legalBefore: List<ChessMove>): String {
        val piece = squares[move.from] ?: return move.toUci()
        if (move.isCastle) {
            return if (Squares.file(move.to) == 6) "O-O" else "O-O-O"
        }
        val isCapture = move.isEnPassant || squares[move.to] != null
        val dest = Squares.toAlgebraic(move.to)
        val sb = StringBuilder()

        if (piece.type == PieceType.PAWN) {
            if (isCapture) {
                sb.append('a' + Squares.file(move.from))
                sb.append('x')
            }
            sb.append(dest)
            if (move.promotion != null) {
                sb.append('=')
                sb.append(move.promotion.sanChar)
            }
        } else {
            sb.append(piece.type.sanChar)
            val ambiguous = legalBefore.filter {
                it.to == move.to && it.from != move.from && squares[it.from] == piece
            }
            if (ambiguous.isNotEmpty()) {
                val sameFile = ambiguous.any { Squares.file(it.from) == Squares.file(move.from) }
                val sameRank = ambiguous.any { Squares.rank(it.from) == Squares.rank(move.from) }
                if (!sameFile) {
                    sb.append('a' + Squares.file(move.from))
                } else if (!sameRank) {
                    sb.append('1' + Squares.rank(move.from))
                } else {
                    sb.append(Squares.toAlgebraic(move.from))
                }
            }
            if (isCapture) sb.append('x')
            sb.append(dest)
        }
        return sb.toString()
    }

    fun hasLegalEnPassant(): Boolean {
        val ep = epSquare ?: return false
        val us = sideToMove
        val epRank = Squares.rank(ep)
        val expectedEpRank = if (us == PieceColor.WHITE) 5 else 2
        if (epRank != expectedEpRank) return false

        val pawnRank = if (us == PieceColor.WHITE) 4 else 3
        val epFile = Squares.file(ep)
        for (df in intArrayOf(-1, 1)) {
            val pf = epFile + df
            if (pf !in 0..7) continue
            val fromSq = Squares.of(pf, pawnRank)
            val p = squares[fromSq]
            if (p != null && p.color == us && p.type == PieceType.PAWN) {
                val candidate = ChessMove(fromSq, ep, isEnPassant = true)
                val saved = applyRaw(candidate)
                val safe = !isSquareAttacked(kingSquare(us), us.opposite())
                undoRaw(saved)
                if (safe) return true
            }
        }
        return false
    }

    fun isInsufficientMaterial(): Boolean {
        val minorWhite = mutableListOf<Pair<PieceType, Int>>()
        val minorBlack = mutableListOf<Pair<PieceType, Int>>()
        for (sq in 0..63) {
            val p = squares[sq] ?: continue
            when (p.type) {
                PieceType.PAWN, PieceType.ROOK, PieceType.QUEEN -> return false
                PieceType.KING -> Unit
                PieceType.KNIGHT, PieceType.BISHOP -> {
                    if (p.color == PieceColor.WHITE) minorWhite.add(p.type to sq)
                    else minorBlack.add(p.type to sq)
                }
            }
        }
        if (minorWhite.size + minorBlack.size <= 1) return true
        if (minorWhite.size == 1 && minorBlack.size == 1 &&
            minorWhite[0].first == PieceType.BISHOP && minorBlack[0].first == PieceType.BISHOP
        ) {
            val wSq = minorWhite[0].second
            val bSq = minorBlack[0].second
            val wColor = (Squares.file(wSq) + Squares.rank(wSq)) and 1
            val bColor = (Squares.file(bSq) + Squares.rank(bSq)) and 1
            return wColor == bColor
        }
        return false
    }

    fun status(): GameStatus {
        val legal = generateLegalMoves()
        if (legal.isEmpty()) {
            return if (inCheck(sideToMove)) {
                GameStatus.Checkmate(sideToMove.opposite())
            } else {
                GameStatus.Stalemate
            }
        }
        if (halfmoveClock >= 100) return GameStatus.DrawFiftyMoveRule
        if (isInsufficientMaterial()) return GameStatus.DrawInsufficientMaterial
        val count = positionCounts[toNormalizedEpd()] ?: 0
        if (count >= 3) return GameStatus.DrawThreefoldRepetition
        return GameStatus.Ongoing
    }

    private fun placementString(): String = buildString(64) {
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
    }

    private fun castlingString(): String = buildString(4) {
        if ((castlingRights and CASTLE_WK) != 0) append('K')
        if ((castlingRights and CASTLE_WQ) != 0) append('Q')
        if ((castlingRights and CASTLE_BK) != 0) append('k')
        if ((castlingRights and CASTLE_BQ) != 0) append('q')
        if (isEmpty()) append('-')
    }

    /**
     * Normalized 4-field EPD matching `python-chess`'s `board.epd()`:
     * emits the en passant target square ONLY if a strictly legal en passant capture exists.
     */
    fun toNormalizedEpd(): String {
        val ep = if (hasLegalEnPassant()) Squares.toAlgebraic(epSquare!!) else "-"
        return "${placementString()} ${sideToMove.fenChar} ${castlingString()} $ep"
    }

    fun toFen(): String {
        val ep = epSquare?.let { Squares.toAlgebraic(it) } ?: "-"
        return "${placementString()} ${sideToMove.fenChar} ${castlingString()} $ep $halfmoveClock $fullmoveNumber"
    }

    fun uciMovesString(): String = moveHistory.joinToString(" ") { it.uci }

    fun exportPgn(
        whiteName: String = "Oyuncu",
        blackName: String = "tyagas",
        event: String = "ChessTrainer Çevrimdışı",
        eco: String? = null,
        openingName: String? = null,
        resultOverride: String? = null,
    ): String = buildString {
        val result = resultOverride ?: status().toPgnResult()
        appendLine("""[Event "$event"]""")
        appendLine("""[White "$whiteName"]""")
        appendLine("""[Black "$blackName"]""")
        appendLine("""[Result "$result"]""")
        if (!eco.isNullOrBlank()) appendLine("""[ECO "$eco"]""")
        if (!openingName.isNullOrBlank()) appendLine("""[Opening "$openingName"]""")
        if (initialFen != STARTPOS_FEN) {
            appendLine("""[SetUp "1"]""")
            appendLine("""[FEN "$initialFen"]""")
        }
        appendLine()

        var moveNumber = 1
        val initialBoard = fromFen(initialFen)
        moveNumber = initialBoard.fullmoveNumber
        var isWhiteTurn = initialBoard.sideToMove == PieceColor.WHITE

        val tokens = mutableListOf<String>()
        if (!isWhiteTurn && moveHistory.isNotEmpty()) {
            tokens.add("$moveNumber...")
        }
        for (rec in moveHistory) {
            if (isWhiteTurn) {
                tokens.add("$moveNumber.")
            }
            tokens.add(rec.san)
            if (!isWhiteTurn) moveNumber++
            isWhiteTurn = !isWhiteTurn
        }
        tokens.add(result)
        append(tokens.joinToString(" "))
    }

    fun perft(depth: Int): Long {
        if (depth <= 0) return 1L
        val moves = generateLegalMoves()
        if (depth == 1) return moves.size.toLong()
        var nodes = 0L
        for (m in moves) {
            val saved = applyRaw(m)
            nodes += perft(depth - 1)
            undoRaw(saved)
        }
        return nodes
    }

    companion object {
        const val STARTPOS_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

        private const val CASTLE_WK = 1
        private const val CASTLE_WQ = 2
        private const val CASTLE_BK = 4
        private const val CASTLE_BQ = 8

        private val CASTLING_MASK = IntArray(64) { 15 }.apply {
            this[Squares.A1] = 15 and CASTLE_WQ.inv()
            this[Squares.E1] = 15 and (CASTLE_WK or CASTLE_WQ).inv()
            this[Squares.H1] = 15 and CASTLE_WK.inv()
            this[Squares.A8] = 15 and CASTLE_BQ.inv()
            this[Squares.E8] = 15 and (CASTLE_BK or CASTLE_BQ).inv()
            this[Squares.H8] = 15 and CASTLE_BK.inv()
        }

        private val KNIGHT_OFFSETS = arrayOf(
            intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, -2), intArrayOf(-1, 2),
            intArrayOf(1, -2), intArrayOf(1, 2), intArrayOf(2, -1), intArrayOf(2, 1),
        )
        private val KING_OFFSETS = arrayOf(
            intArrayOf(-1, -1), intArrayOf(-1, 0), intArrayOf(-1, 1),
            intArrayOf(0, -1), intArrayOf(0, 1),
            intArrayOf(1, -1), intArrayOf(1, 0), intArrayOf(1, 1),
        )
        private val ROOK_DIRS = arrayOf(
            intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
        )
        private val BISHOP_DIRS = arrayOf(
            intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1),
        )

        fun startpos(): ChessBoard = fromFen(STARTPOS_FEN)

        fun fromFen(fen: String): ChessBoard {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.size >= 4) { "Invalid FEN: $fen" }

            val boardSquares = arrayOfNulls<Piece>(64)
            val ranks = parts[0].split('/')
            require(ranks.size == 8) { "FEN must have 8 ranks: $fen" }

            for (i in 0..7) {
                val rank = 7 - i
                var file = 0
                for (ch in ranks[i]) {
                    if (ch.isDigit()) {
                        file += ch - '0'
                    } else {
                        val piece = Piece.fromFenChar(ch) ?: error("Invalid piece '$ch' in FEN")
                        require(file in 0..7) { "Rank overflow in FEN: $fen" }
                        boardSquares[Squares.of(file, rank)] = piece
                        file++
                    }
                }
                require(file == 8) { "Rank width mismatch in FEN: $fen" }
            }

            val side = when (parts[1]) {
                "w" -> PieceColor.WHITE
                "b" -> PieceColor.BLACK
                else -> error("Invalid side '${parts[1]}' in FEN")
            }

            var castling = 0
            if (parts[2] != "-") {
                for (ch in parts[2]) {
                    when (ch) {
                        'K' -> castling = castling or CASTLE_WK
                        'Q' -> castling = castling or CASTLE_WQ
                        'k' -> castling = castling or CASTLE_BK
                        'q' -> castling = castling or CASTLE_BQ
                    }
                }
            }

            val ep = if (parts[3] == "-") null else Squares.fromAlgebraic(parts[3])
            val halfmove = parts.getOrNull(4)?.toIntOrNull() ?: 0
            val fullmove = (parts.getOrNull(5)?.toIntOrNull() ?: 1).coerceAtLeast(1)

            return ChessBoard(boardSquares, side, castling, ep, halfmove, fullmove, fen.trim())
        }
    }
}
