package com.chesstrainer.app.analysis

import com.chesstrainer.app.R
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.ui.i18n.UiText
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.data.content.OpeningDao
import com.chesstrainer.app.engine.EngineLine
import com.chesstrainer.app.engine.SearchMode
import com.chesstrainer.app.engine.UciEngineManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class GameReviewEngine(
    private val engineManager: UciEngineManager,
    private val openingDao: OpeningDao,
) {
    suspend fun analyzeGame(
        initialFen: String,
        uciMoves: List<String>,
        whiteName: String,
        blackName: String,
        result: String,
        existingEco: String,
        existingOpeningName: String,
        engineId: String,
        speed: AnalysisSpeed,
        onProgress: (AnalysisProgress) -> Unit,
    ): GameReviewReport = withContext(Dispatchers.Default) {
        val board = ChessBoard.fromFen(initialFen)
        val total = uciMoves.size
        val analyzedMoves = ArrayList<ReviewMoveAnalysis>(total)
        val evalHistoryWhiteCp = ArrayList<Int>(total + 1)

        var detectedEco = existingEco
        var detectedOpening = existingOpeningName
        var stillInBook = true
        var prevClassification: MoveClassification? = null

        val normalizedEngineId = com.chesstrainer.app.engine.EngineRegistry.normalizeEngineId(engineId)
        val engineDisplayName = engineManager.engines.value
            .firstOrNull { it.id == normalizedEngineId }?.displayName ?: "tyagas"

        var cachedPreLines: List<EngineLine>? = null
        var cachedPreBestMove: String? = null

        try {
            if (engineManager.hasAnyInstalledEngine()) {
                engineManager.newGame(engineId)
            }

            // Analyze initial position once so evalHistoryWhiteCp[0] is accurate
            var lastWhiteCp = 0
            if (total > 0) {
                val initPreviewBoard = board.copy()
                val firstMoveRec = initPreviewBoard.makeUciMove(uciMoves[0])
                val firstOpening = firstMoveRec?.let { openingDao.findByEpd(it.normalizedEpdAfter) }
                if (firstOpening == null) {
                    onProgress(
                        AnalysisProgress(
                            currentPly = 0,
                            totalPlies = total,
                            statusUiText = UiText.StringResource(R.string.analysis_checking_start),
                        )
                    )
                    val initRes = engineManager.analyzePosition(
                        engineId = engineId,
                        fen = initialFen,
                        movesUci = emptyList(),
                        mode = speed.mode,
                        multiPv = 2,
                    )
                    val initPv1 = initRes.lines.firstOrNull { it.multiPv == 1 } ?: initRes.lines.firstOrNull()
                    cachedPreLines = initRes.lines
                    cachedPreBestMove = initRes.bestMove ?: initPv1?.pv?.firstOrNull()
                    lastWhiteCp = GameReviewMath.scoreToWhiteCp(initPv1, board.sideToMove)
                }
            }
            evalHistoryWhiteCp.add(lastWhiteCp)

            val playedSoFar = ArrayList<String>(total)

            for (ply in 0 until total) {
                coroutineContext.ensureActive()

                val uci = uciMoves[ply]
                val fenBefore = board.toFen()
                val mover = board.sideToMove
                val fullmove = board.fullmoveNumber
                val materialBeforeMover = board.materialScore(mover) - board.materialScore(mover.opposite())

                onProgress(
                    AnalysisProgress(
                        currentPly = ply + 1,
                        totalPlies = total,
                        statusUiText = UiText.StringResource(R.string.analysis_progress_move, ply + 1, total),
                    )
                )

                // Check book status on the resulting position first
                val probeBoard = board.copy()
                val probeRec = probeBoard.makeUciMove(uci)
                    ?: error("Invalid move during analysis: $uci ($fenBefore)")
                val openingMatch = if (stillInBook && ply < 32) {
                    openingDao.findByEpd(probeRec.normalizedEpdAfter)
                } else {
                    null
                }

                if (openingMatch != null) {
                    detectedEco = openingMatch.eco
                    detectedOpening = openingMatch.name
                    val playedRec = board.makeUciMove(uci)!!
                    playedSoFar.add(playedRec.uci)

                    val moveAnalysis = ReviewMoveAnalysis(
                        plyIndex = ply,
                        fullmoveNumber = fullmove,
                        color = mover,
                        fenBefore = fenBefore,
                        fenAfter = board.toFen(),
                        uci = playedRec.uci,
                        san = playedRec.san,
                        fromSq = playedRec.move.from,
                        toSq = playedRec.move.to,
                        classification = MoveClassification.BOOK,
                        whiteCpBefore = lastWhiteCp,
                        whiteCpAfter = lastWhiteCp,
                        bestMoveUci = playedRec.uci,
                        bestMoveSan = playedRec.san,
                        winLoss = 0.0,
                        accuracy = 100.0,
                        topLines = emptyList(),
                        pvSanPreviews = emptyList(),
                    )
                    analyzedMoves.add(moveAnalysis)
                    evalHistoryWhiteCp.add(lastWhiteCp)
                    cachedPreLines = null
                    cachedPreBestMove = null
                    prevClassification = MoveClassification.BOOK
                    continue
                }

                // We just left the opening book
                stillInBook = false

                val isForced = board.generateLegalMoves().size == 1

                // Pre-move analysis (reuse cached post-move analysis from previous ply when available)
                val preLines: List<EngineLine>
                val preBestMove: String?
                if (cachedPreLines != null) {
                    preLines = cachedPreLines
                    preBestMove = cachedPreBestMove
                } else {
                    val preRes = engineManager.analyzePosition(
                        engineId = engineId,
                        fen = initialFen,
                        movesUci = playedSoFar,
                        mode = speed.mode,
                        multiPv = 2,
                    )
                    preLines = preRes.lines
                    preBestMove = preRes.bestMove ?: preLines.firstOrNull()?.pv?.firstOrNull()
                }

                val pv1 = preLines.firstOrNull { it.multiPv == 1 } ?: preLines.firstOrNull()
                val pv2 = preLines.firstOrNull { it.multiPv == 2 } ?: preLines.getOrNull(1)
                val whiteCpBefore = if (pv1 != null) {
                    GameReviewMath.scoreToWhiteCp(pv1, mover)
                } else {
                    lastWhiteCp
                }
                val pvSanPreviews = buildPvSanPreviews(board, preLines.take(2))
                val bestMoveSan = preBestMove?.let { board.sanForUci(it) }

                // Apply the played move
                val playedRec = board.makeUciMove(uci)!!
                playedSoFar.add(playedRec.uci)
                val fenAfter = board.toFen()
                val gameStatusAfter = board.status()

                // Post-move analysis (handle terminal positions analytically without waiting on engine)
                val postLines: List<EngineLine>
                val postBestMove: String?
                val whiteCpAfter: Int
                if (gameStatusAfter.isGameOver) {
                    postLines = emptyList()
                    postBestMove = null
                    whiteCpAfter = when (gameStatusAfter) {
                        is com.chesstrainer.app.chess.GameStatus.Checkmate ->
                            if (gameStatusAfter.winner == PieceColor.WHITE) GameReviewMath.MATE_CP
                            else -GameReviewMath.MATE_CP
                        else -> 0
                    }
                } else {
                    var postRes = engineManager.analyzePosition(
                        engineId = engineId,
                        fen = initialFen,
                        movesUci = playedSoFar,
                        mode = speed.mode,
                        multiPv = 2,
                    )
                    if (postRes.lines.isEmpty()) {
                        postRes = engineManager.analyzePosition(
                            engineId = engineId,
                            fen = initialFen,
                            movesUci = playedSoFar,
                            mode = SearchMode.Depth(6),
                            multiPv = 2,
                        )
                    }
                    postLines = postRes.lines
                    val postPv1 = postLines.firstOrNull { it.multiPv == 1 } ?: postLines.firstOrNull()
                    postBestMove = postRes.bestMove ?: postPv1?.pv?.firstOrNull()
                    whiteCpAfter = if (postPv1 != null) {
                        GameReviewMath.scoreToWhiteCp(postPv1, board.sideToMove)
                    } else {
                        lastWhiteCp
                    }
                }

                // Cache post-move analysis as the next ply's pre-move analysis
                cachedPreLines = postLines.ifEmpty { null }
                cachedPreBestMove = postBestMove
                lastWhiteCp = whiteCpAfter

                // Compute cp & Win% loss from mover's perspective
                val moverCpBefore = if (mover == PieceColor.WHITE) whiteCpBefore else -whiteCpBefore
                val moverCpAfter = if (mover == PieceColor.WHITE) whiteCpAfter else -whiteCpAfter
                val winBeforeMover = GameReviewMath.winPercent(moverCpBefore)
                val winAfterMover = GameReviewMath.winPercent(moverCpAfter)
                val winLoss = (winBeforeMover - winAfterMover).coerceAtLeast(0.0)
                val isEngineBest = preBestMove != null && playedRec.uci == preBestMove
                val effectiveLoss = if (isForced) {
                    0.0
                } else {
                    GameReviewMath.effectiveLoss(
                        winLoss = winLoss,
                        moverCpBefore = moverCpBefore,
                        moverCpAfter = moverCpAfter,
                        isEngineBest = isEngineBest,
                    )
                }

                val secondBestGapWinPct = if (pv1 != null && pv2 != null) {
                    val pv1White = GameReviewMath.scoreToWhiteCp(pv1, mover)
                    val pv2White = GameReviewMath.scoreToWhiteCp(pv2, mover)
                    val pv1Mover = if (mover == PieceColor.WHITE) pv1White else -pv1White
                    val pv2Mover = if (mover == PieceColor.WHITE) pv2White else -pv2White
                    (GameReviewMath.winPercent(pv1Mover) - GameReviewMath.winPercent(pv2Mover))
                        .coerceAtLeast(0.0)
                } else {
                    null
                }

                // Simple sacrifice heuristic: material dropped OR moved non-pawn onto an attacked square
                val materialAfterMover = board.materialScore(mover) - board.materialScore(mover.opposite())
                val movedPieceAfter = board.pieceAt(playedRec.move.to)
                val isMaterialDrop = materialAfterMover <= materialBeforeMover - 2
                val isAttackedPieceSac = movedPieceAfter != null &&
                    movedPieceAfter.type != com.chesstrainer.app.chess.PieceType.PAWN &&
                    movedPieceAfter.type != com.chesstrainer.app.chess.PieceType.KING &&
                    board.isSquareAttacked(playedRec.move.to, mover.opposite()) &&
                    !isCaptureEqualOrHigher(board, playedRec.move.to, materialBeforeMover, materialAfterMover)
                val isSacrifice = isMaterialDrop || (isAttackedPieceSac && (secondBestGapWinPct ?: 0.0) >= 10.0)

                val opponentBlunderedPreviously = prevClassification in setOf(
                    MoveClassification.INACCURACY,
                    MoveClassification.MISTAKE,
                    MoveClassification.MISS,
                    MoveClassification.BLUNDER,
                )
                val classification = GameReviewMath.classifyMove(
                    winLoss = effectiveLoss,
                    isBook = false,
                    isEngineBest = isEngineBest,
                    secondBestGapWinPct = secondBestGapWinPct,
                    isSacrifice = isSacrifice,
                    winPercentAfterMover = winAfterMover,
                    isForced = isForced,
                    opponentBlunderedPreviously = opponentBlunderedPreviously,
                    moverCpBefore = moverCpBefore,
                    moverCpAfter = moverCpAfter,
                    winBeforeMover = winBeforeMover,
                )
                val accuracy = if (isForced || isEngineBest) 100.0 else GameReviewMath.moveAccuracy(effectiveLoss)
                prevClassification = classification

                analyzedMoves.add(
                    ReviewMoveAnalysis(
                        plyIndex = ply,
                        fullmoveNumber = fullmove,
                        color = mover,
                        fenBefore = fenBefore,
                        fenAfter = fenAfter,
                        uci = playedRec.uci,
                        san = playedRec.san,
                        fromSq = playedRec.move.from,
                        toSq = playedRec.move.to,
                        classification = classification,
                        whiteCpBefore = whiteCpBefore,
                        whiteCpAfter = whiteCpAfter,
                        bestMoveUci = preBestMove,
                        bestMoveSan = bestMoveSan,
                        winLoss = effectiveLoss,
                        accuracy = accuracy,
                        topLines = preLines.take(2),
                        pvSanPreviews = pvSanPreviews,
                    )
                )
                evalHistoryWhiteCp.add(whiteCpAfter)
            }

            // Backfill evalHistoryWhiteCp[0] with the first non-book eval if opening ended early
            if (evalHistoryWhiteCp.size > 1) {
                val firstBookIndex = analyzedMoves.indexOfFirst { it.classification != MoveClassification.BOOK }
                if (firstBookIndex > 0) {
                    val transitionCp = analyzedMoves[firstBookIndex].whiteCpBefore
                    for (i in 0..firstBookIndex) {
                        evalHistoryWhiteCp[i] = transitionCp
                    }
                }
            }

            GameReviewReport(
                whiteName = whiteName,
                blackName = blackName,
                result = result,
                eco = detectedEco,
                openingName = detectedOpening,
                initialFen = initialFen,
                engineName = engineDisplayName,
                speedLabelRes = speed.labelRes,
                whiteSummary = summarizeSide(analyzedMoves, PieceColor.WHITE),
                blackSummary = summarizeSide(analyzedMoves, PieceColor.BLACK),
                moves = analyzedMoves,
                evalHistoryWhiteCp = evalHistoryWhiteCp,
            )
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            // Always restore MultiPV = 1 so Play mode isn't slowed down.
            engineManager.stop()
            engineManager.restoreConfiguredMultiPv()
        }
    }

    private fun isCaptureEqualOrHigher(
        @Suppress("UNUSED_PARAMETER") board: ChessBoard,
        @Suppress("UNUSED_PARAMETER") toSq: Int,
        materialBeforeMover: Int,
        materialAfterMover: Int,
    ): Boolean = materialAfterMover >= materialBeforeMover + 2

    private fun buildPvSanPreviews(boardBefore: ChessBoard, lines: List<EngineLine>): List<String> {
        return lines.map { line ->
            val sim = boardBefore.copy()
            val sans = mutableListOf<String>()
            for (uci in line.pv.take(6)) {
                val rec = sim.makeUciMove(uci) ?: break
                sans.add(rec.san)
            }
            val eval = GameReviewMath.formatEvalShort(line, boardBefore.sideToMove)
            if (sans.isEmpty()) eval else "$eval  ${sans.joinToString(" ")}"
        }
    }

    private fun summarizeSide(
        moves: List<ReviewMoveAnalysis>,
        color: PieceColor,
    ): SideSummary {
        val sideMoves = moves.filter { it.color == color }
        val nonBook = sideMoves.filter {
            it.classification != MoveClassification.BOOK &&
                it.classification != MoveClassification.FORCED
        }
        val avgAccuracy = GameReviewMath.computeSideAccuracy(
            moveAccuracies = nonBook.map { it.accuracy },
            winBeforeMoverList = nonBook.map { m ->
                val cp = if (color == PieceColor.WHITE) m.whiteCpBefore else -m.whiteCpBefore
                GameReviewMath.winPercent(cp)
            },
        )
        val counts = LinkedHashMap<MoveClassification, Int>()
        for (c in MoveClassification.entries) counts[c] = 0
        for (m in sideMoves) {
            counts[m.classification] = (counts[m.classification] ?: 0) + 1
        }
        return SideSummary(accuracy = avgAccuracy, counts = counts)
    }
}
