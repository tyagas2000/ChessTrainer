package com.chesstrainer.app.chess

import com.chesstrainer.app.R
import com.chesstrainer.app.data.user.SavedGameEntity
import com.chesstrainer.app.ui.i18n.UiText

enum class PgnErrorCode {
    EMPTY,
    INVALID_FEN,
    INVALID_MOVE,
    NO_MOVES;

    fun toUiText(detail: String = ""): UiText = when (this) {
        EMPTY -> UiText.StringResource(R.string.pgn_err_empty)
        INVALID_FEN -> UiText.StringResource(R.string.pgn_err_invalid_fen, detail)
        INVALID_MOVE -> UiText.StringResource(R.string.pgn_err_invalid_move, detail)
        NO_MOVES -> UiText.StringResource(R.string.pgn_err_no_moves)
    }
}

data class ImportedPgnGame(
    val event: String,
    val white: String,
    val black: String,
    val result: String,
    val initialFen: String,
    val eco: String,
    val openingName: String,
    val uciMoves: List<String>,
    val sanMoves: List<String>,
    val normalizedPgn: String,
) {
    fun toSavedGameEntity(): SavedGameEntity = SavedGameEntity(
        whiteName = white,
        blackName = black,
        result = result,
        eco = eco,
        openingName = openingName,
        pgn = normalizedPgn,
        uciMoves = uciMoves.joinToString(" "),
    )
}

sealed class PgnImportResult {
    data class Success(val game: ImportedPgnGame) : PgnImportResult()
    data class Failure(val code: PgnErrorCode, val detail: String = "") : PgnImportResult()
}

/**
 * Robust PGN importer supporting headers (`[Event]`, `[White]`, `[Black]`, `[Result]`, `[FEN]`,
 * `[ECO]`, `[Opening]`), multi-line `{...}` comments, `;...` line comments, arbitrarily nested
 * `(...)` variations, `$N` NAG tokens, `!?` annotations, `e.p.`, and fused move numbers.
 */
object PgnImporter {
    private val HEADER_REGEX = Regex("""^\[([A-Za-z0-9_]+)\s+"((?:\\.|[^"\\])*)"\]$""")
    private val MOVE_NUM_REGEX = Regex("""^\d+\.+$""")
    private val LEADING_MOVE_NUM_REGEX = Regex("""^\d+\.+(.*)$""")
    private val ANNOTATION_ONLY_REGEX = Regex("""^[!?]+$""")
    private val RESULT_TOKENS = setOf("1-0", "0-1", "1/2-1/2", "*")

    fun importPgn(rawPgn: String): PgnImportResult {
        val cleanedInput = rawPgn
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
        if (cleanedInput.isEmpty()) {
            return PgnImportResult.Failure(PgnErrorCode.EMPTY)
        }

        val headers = LinkedHashMap<String, String>()
        val bodyBuilder = StringBuilder()
        var sawMovetext = false

        for (line in cleanedInput.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                if (sawMovetext) bodyBuilder.append('\n')
                continue
            }
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                val match = HEADER_REGEX.matchEntire(trimmed)
                if (match != null) {
                    val key = match.groupValues[1]
                    // Stop cleanly if a multi-game PGN starts a second game after movetext.
                    if (sawMovetext && key.equals("Event", ignoreCase = true)) {
                        break
                    }
                    if (!sawMovetext) {
                        val unescaped = match.groupValues[2]
                            .replace("\\\"", "\"")
                            .replace("\\\\", "\\")
                        headers[key] = unescaped
                        continue
                    }
                }
            }
            sawMovetext = true
            bodyBuilder.append(line).append('\n')
        }

        val initialFen = headers["FEN"]?.trim()?.takeIf { it.isNotEmpty() }
            ?: ChessBoard.STARTPOS_FEN
        val board = try {
            ChessBoard.fromFen(initialFen)
        } catch (_: Exception) {
            return PgnImportResult.Failure(PgnErrorCode.INVALID_FEN, initialFen)
        }

        val tokens = tokenizeMovetext(bodyBuilder.toString())
        val uciMoves = ArrayList<String>(tokens.size)
        val sanMoves = ArrayList<String>(tokens.size)
        var resultFromMovetext: String? = null

        for (rawToken in tokens) {
            var token = rawToken.trim()
            if (token.isEmpty()) continue
            if (token in RESULT_TOKENS) {
                resultFromMovetext = token
                break
            }
            if (token.startsWith("$")) continue
            if (ANNOTATION_ONLY_REGEX.matches(token)) continue
            if (token.equals("e.p.", ignoreCase = true)) continue
            if (MOVE_NUM_REGEX.matches(token)) continue

            val fusedMatch = LEADING_MOVE_NUM_REGEX.matchEntire(token)
            if (fusedMatch != null) {
                token = fusedMatch.groupValues[1].trim()
                if (token.isEmpty()) continue
                if (token in RESULT_TOKENS) {
                    resultFromMovetext = token
                    break
                }
            }

            // Strip any trailing embedded result token (e.g. "Qxf7#1-0")
            val embeddedResult = RESULT_TOKENS.firstOrNull { r -> r != "*" && token.endsWith(r) && token.length > r.length }
            if (embeddedResult != null) {
                token = token.removeSuffix(embeddedResult).trim()
                resultFromMovetext = embeddedResult
            }

            val move = board.parseSanMove(token) ?: board.parseUciMove(token)
                ?: return PgnImportResult.Failure(PgnErrorCode.INVALID_MOVE, token)
            val rec = board.makeMove(move)
            uciMoves.add(rec.uci)
            sanMoves.add(rec.san)

            if (resultFromMovetext != null) break
        }

        if (uciMoves.isEmpty()) {
            return PgnImportResult.Failure(PgnErrorCode.NO_MOVES)
        }

        val event = headers["Event"]?.takeIf { it.isNotBlank() && it != "?" } ?: "Imported Game"
        val white = headers["White"]?.takeIf { it.isNotBlank() && it != "?" } ?: "White"
        val black = headers["Black"]?.takeIf { it.isNotBlank() && it != "?" } ?: "Black"
        val eco = headers["ECO"]?.takeIf { it.isNotBlank() && it != "?" }.orEmpty()
        val opening = headers["Opening"]?.takeIf { it.isNotBlank() && it != "?" }.orEmpty()
        val headerResult = headers["Result"]?.takeIf { it in RESULT_TOKENS }
        val resolvedResult = when {
            headerResult != null && headerResult != "*" -> headerResult
            resultFromMovetext != null -> resultFromMovetext
            else -> board.status().toPgnResult()
        }

        val normalizedPgn = board.exportPgn(
            whiteName = white,
            blackName = black,
            event = event,
            eco = eco.ifBlank { null },
            openingName = opening.ifBlank { null },
            resultOverride = resolvedResult,
        )

        return PgnImportResult.Success(
            ImportedPgnGame(
                event = event,
                white = white,
                black = black,
                result = resolvedResult,
                initialFen = initialFen,
                eco = eco,
                openingName = opening,
                uciMoves = uciMoves,
                sanMoves = sanMoves,
                normalizedPgn = normalizedPgn,
            )
        )
    }

    /**
     * Strips `{...}` block comments (even spanning lines or containing parens), `;...` line
     * comments, and arbitrarily nested `(...)` variations before splitting tokens.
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
                ch == '{' -> {
                    inBraceComment = true
                }
                ch == ';' -> {
                    inLineComment = true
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
