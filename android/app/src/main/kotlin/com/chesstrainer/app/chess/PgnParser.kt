package com.chesstrainer.app.chess

data class ParsedPgn(
    val headers: Map<String, String>,
    val initialFen: String,
    val uciMoves: List<String>,
    val sanMoves: List<String>,
) {
    val whiteName: String get() = headers["White"] ?: "Beyaz"
    val blackName: String get() = headers["Black"] ?: "Siyah"
    val result: String get() = headers["Result"] ?: "*"
    val eco: String get() = headers["ECO"] ?: ""
    val openingName: String get() = headers["Opening"] ?: ""
}

object PgnParser {
    private val HEADER_REGEX = Regex("""^\[(\w+)\s+"([^"]*)"\]$""")
    private val MOVE_NUM_REGEX = Regex("""^\d+\.+$""")
    private val LEADING_MOVE_NUM_REGEX = Regex("""^\d+\.+(.*)$""")
    private val RESULT_TOKENS = setOf("1-0", "0-1", "1/2-1/2", "*")

    fun parse(rawPgn: String): Result<ParsedPgn> = runCatching {
        val text = rawPgn.replace("\r\n", "\n").replace('\r', '\n').trim()
        require(text.isNotEmpty()) { "PGN metni boş." }

        val headers = LinkedHashMap<String, String>()
        val bodyBuilder = StringBuilder()

        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                val match = HEADER_REGEX.matchEntire(trimmed)
                if (match != null) {
                    headers[match.groupValues[1]] = match.groupValues[2]
                    continue
                }
            }
            if (bodyBuilder.isNotEmpty()) bodyBuilder.append('\n')
            bodyBuilder.append(line)
        }

        val initialFen = headers["FEN"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: ChessBoard.STARTPOS_FEN
        val board = ChessBoard.fromFen(initialFen)

        val tokens = tokenizeMovetext(bodyBuilder.toString())
        val uciMoves = ArrayList<String>(tokens.size)
        val sanMoves = ArrayList<String>(tokens.size)

        for (rawToken in tokens) {
            var token = rawToken.trim()
            if (token.isEmpty()) continue
            if (token in RESULT_TOKENS) break
            if (token.startsWith("$")) continue // NAG
            if (MOVE_NUM_REGEX.matches(token)) continue

            // Handle move numbers fused to moves, e.g. "1.e4" or "12...Nf6"
            val fusedMatch = LEADING_MOVE_NUM_REGEX.matchEntire(token)
            if (fusedMatch != null) {
                token = fusedMatch.groupValues[1].trim()
                if (token.isEmpty() || token in RESULT_TOKENS) continue
            }

            val move = board.parseSanMove(token)
                ?: board.parseUciMove(token)
                ?: error("Geçersiz hamle: '$token' (konum: ${board.toFen()})")
            val rec = board.makeMove(move)
            uciMoves.add(rec.uci)
            sanMoves.add(rec.san)
        }

        require(uciMoves.isNotEmpty()) { "PGN içinde oynanabilir hamle bulunamadı." }

        ParsedPgn(
            headers = headers,
            initialFen = initialFen,
            uciMoves = uciMoves,
            sanMoves = sanMoves,
        )
    }

    /**
     * Strips `{...}` comments, `;...` line comments, and nested `(...)` variations,
     * then splits remaining main-line movetext into whitespace-delimited tokens.
     */
    private fun tokenizeMovetext(movetext: String): List<String> {
        val cleaned = StringBuilder(movetext.length)
        var i = 0
        var variationDepth = 0
        var inBraceComment = false
        var inLineComment = false

        while (i < movetext.length) {
            val ch = movetext[i]
            when {
                inLineComment -> {
                    if (ch == '\n') {
                        inLineComment = false
                        cleaned.append(' ')
                    }
                }
                inBraceComment -> {
                    if (ch == '}') {
                        inBraceComment = false
                        cleaned.append(' ')
                    }
                }
                ch == ';' -> {
                    inLineComment = true
                }
                ch == '{' -> {
                    inBraceComment = true
                }
                ch == '(' -> {
                    variationDepth++
                }
                ch == ')' -> {
                    if (variationDepth > 0) variationDepth--
                    cleaned.append(' ')
                }
                variationDepth == 0 -> {
                    cleaned.append(if (ch.isWhitespace()) ' ' else ch)
                }
            }
            i++
        }

        return cleaned.toString()
            .split(' ')
            .filter { it.isNotEmpty() }
    }
}
