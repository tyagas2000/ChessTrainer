package com.chesstrainer.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.chesstrainer.app.chess.ChessBoard
import com.chesstrainer.app.chess.ChessMove
import com.chesstrainer.app.chess.Piece
import com.chesstrainer.app.chess.PieceColor
import com.chesstrainer.app.chess.PieceType
import com.chesstrainer.app.chess.Squares
import com.chesstrainer.app.ui.theme.BoardCheck
import com.chesstrainer.app.ui.theme.BoardHint
import com.chesstrainer.app.ui.theme.BoardTheme
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class BoardArrow(
    val fromSq: Int,
    val toSq: Int,
    val color: Color,
)

data class SquareBadge(
    val sq: Int,
    val label: String,
    val backgroundColor: Color,
)

@Composable
fun ChessBoardView(
    board: ChessBoard,
    boardVersion: Int,
    flipped: Boolean,
    interactive: Boolean,
    hintSquare: Int? = null,
    lastMoveOverride: ChessMove? = null,
    arrows: List<BoardArrow> = emptyList(),
    badge: SquareBadge? = null,
    cornerRadiusDp: Dp = 10.dp,
    boardTheme: BoardTheme = BoardTheme.CHESS_GREEN,
    blindfold: Boolean = false,
    showCoordinates: Boolean = true,
    flashSquare: Pair<Int, Color>? = null,
    onSquareTapped: ((Int) -> Unit)? = null,
    onMoveSelected: (ChessMove) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    var selectedSq by remember(boardVersion) { mutableStateOf<Int?>(null) }
    var dragFromSq by remember { mutableStateOf<Int?>(null) }
    var dragPointer by remember { mutableStateOf<Offset?>(null) }
    var pendingPromo by remember { mutableStateOf<Pair<Int, List<ChessMove>>?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val legalMoves = remember(boardVersion) { board.generateLegalMoves() }
    val legalTargets = remember(selectedSq, boardVersion) {
        selectedSq?.let { from -> legalMoves.filter { it.from == from } } ?: emptyList()
    }
    val dragTargets = remember(dragFromSq, boardVersion) {
        dragFromSq?.let { from -> legalMoves.filter { it.from == from } } ?: emptyList()
    }
    val activeTargets = if (dragFromSq != null) dragTargets else legalTargets

    val lastMove = lastMoveOverride ?: remember(boardVersion) { board.lastMove() }
    val checkKingSq = remember(boardVersion) {
        if (board.inCheck(board.sideToMove)) board.kingSquare(board.sideToMove) else null
    }

    fun offsetToSquare(offset: Offset): Int? {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return null
        val sqW = canvasSize.width / 8f
        val sqH = canvasSize.height / 8f
        val col = (offset.x / sqW).toInt()
        val row = (offset.y / sqH).toInt()
        if (col !in 0..7 || row !in 0..7) return null
        val file = if (flipped) 7 - col else col
        val rank = if (flipped) row else 7 - row
        return Squares.of(file, rank)
    }

    fun tryMove(from: Int, to: Int) {
        val candidates = legalMoves.filter { it.from == from && it.to == to }
        when {
            candidates.isEmpty() -> {
                val p = board.pieceAt(to)
                selectedSq = if (p != null && p.color == board.sideToMove) to else null
            }
            candidates.size == 1 -> {
                selectedSq = null
                onMoveSelected(candidates.first())
            }
            else -> {
                selectedSq = null
                pendingPromo = from to candidates
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(cornerRadiusDp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { canvasSize = it }
                .pointerInput(interactive, boardVersion, flipped, onSquareTapped) {
                    if (!interactive && onSquareTapped == null) return@pointerInput
                    detectTapGestures { offset ->
                        val sq = offsetToSquare(offset) ?: return@detectTapGestures
                        if (onSquareTapped != null) {
                            onSquareTapped(sq)
                            return@detectTapGestures
                        }
                        if (!interactive) return@detectTapGestures
                        val currentSel = selectedSq
                        if (currentSel == null) {
                            val p = board.pieceAt(sq)
                            if (p != null && p.color == board.sideToMove) {
                                selectedSq = sq
                            }
                        } else if (currentSel == sq) {
                            selectedSq = null
                        } else {
                            tryMove(currentSel, sq)
                        }
                    }
                }
                .pointerInput(interactive, boardVersion, flipped, onSquareTapped) {
                    if (!interactive || onSquareTapped != null) return@pointerInput
                    detectDragGestures(
                        onDragStart = { offset ->
                            val sq = offsetToSquare(offset) ?: return@detectDragGestures
                            val p = board.pieceAt(sq)
                            if (p != null && p.color == board.sideToMove) {
                                dragFromSq = sq
                                selectedSq = sq
                                dragPointer = offset
                            }
                        },
                        onDrag = { change, _ ->
                            if (dragFromSq != null) {
                                change.consume()
                                dragPointer = change.position
                            }
                        },
                        onDragEnd = {
                            val from = dragFromSq
                            val ptr = dragPointer
                            dragFromSq = null
                            dragPointer = null
                            if (from != null && ptr != null) {
                                val to = offsetToSquare(ptr)
                                if (to != null && to != from) {
                                    tryMove(from, to)
                                }
                            }
                        },
                        onDragCancel = {
                            dragFromSq = null
                            dragPointer = null
                        },
                    )
                }
        ) {
            val sqSize = size.width / 8f
            val targetSet = activeTargets.map { it.to }.toSet()

            for (row in 0..7) {
                for (col in 0..7) {
                    val file = if (flipped) 7 - col else col
                    val rank = if (flipped) row else 7 - row
                    val sq = Squares.of(file, rank)
                    val isLight = (file + rank) % 2 == 1
                    val x = col * sqSize
                    val y = row * sqSize

                    val baseColor = if (isLight) boardTheme.lightSquare else boardTheme.darkSquare
                    drawRect(
                        color = baseColor,
                        topLeft = Offset(x, y),
                        size = Size(sqSize + 0.5f, sqSize + 0.5f),
                    )

                    if (sq == selectedSq || sq == dragFromSq) {
                        drawRect(
                            color = boardTheme.selected.copy(alpha = 0.62f),
                            topLeft = Offset(x, y),
                            size = Size(sqSize + 0.5f, sqSize + 0.5f),
                        )
                    } else if (sq == lastMove?.from || sq == lastMove?.to) {
                        val lastTint = if (isLight) boardTheme.lastMoveLight else boardTheme.lastMoveDark
                        drawRect(
                            color = lastTint.copy(alpha = 0.50f),
                            topLeft = Offset(x, y),
                            size = Size(sqSize + 0.5f, sqSize + 0.5f),
                        )
                    }

                    if (sq == hintSquare) {
                        drawRect(
                            color = BoardHint.copy(alpha = 0.45f),
                            topLeft = Offset(x, y),
                            size = Size(sqSize, sqSize),
                        )
                    }

                    if (flashSquare != null && sq == flashSquare.first) {
                        drawRect(
                            color = flashSquare.second.copy(alpha = 0.68f),
                            topLeft = Offset(x, y),
                            size = Size(sqSize + 0.5f, sqSize + 0.5f),
                        )
                    }

                    if (!blindfold && sq == checkKingSq) {
                        drawRect(
                            color = BoardCheck.copy(alpha = 0.72f),
                            topLeft = Offset(x, y),
                            size = Size(sqSize, sqSize),
                        )
                    }

                    // Coordinate labels
                    if (showCoordinates) {
                        val labelColor = if (boardTheme == BoardTheme.OLED_MINIMAL) {
                            if (isLight) Color(0xFF6B6B73) else Color(0xFF5A5A62)
                        } else {
                            if (isLight) boardTheme.darkSquare else boardTheme.lightSquare
                        }
                        if (col == 0) {
                            val rankText = ('1' + rank).toString()
                            val res = textMeasurer.measure(
                                rankText,
                                TextStyle(
                                    fontSize = (sqSize * 0.21f).sp / density,
                                    fontWeight = FontWeight.Bold,
                                    color = labelColor,
                                ),
                            )
                            drawText(res, topLeft = Offset(x + sqSize * 0.06f, y + sqSize * 0.04f))
                        }
                        if (row == 7) {
                            val fileText = ('a' + file).toString()
                            val res = textMeasurer.measure(
                                fileText,
                                TextStyle(
                                    fontSize = (sqSize * 0.21f).sp / density,
                                    fontWeight = FontWeight.Bold,
                                    color = labelColor,
                                ),
                            )
                            drawText(
                                res,
                                topLeft = Offset(
                                    x + sqSize - res.size.width - sqSize * 0.06f,
                                    y + sqSize - res.size.height - sqSize * 0.03f,
                                ),
                            )
                        }
                    }

                    // Piece
                    val piece = board.pieceAt(sq)
                    if (!blindfold && piece != null && sq != dragFromSq) {
                        drawChessPiece(
                            piece = piece,
                            topLeft = Offset(x, y),
                            sqSize = sqSize,
                        )
                    }

                    // Legal move indicators
                    if (!blindfold && sq in targetSet) {
                        val center = Offset(x + sqSize / 2f, y + sqSize / 2f)
                        val isCapture = board.pieceAt(sq) != null ||
                            activeTargets.any { it.to == sq && it.isEnPassant }
                        if (isCapture) {
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.28f),
                                radius = sqSize * 0.43f,
                                center = center,
                                style = Stroke(width = sqSize * 0.09f),
                            )
                        } else {
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.26f),
                                radius = sqSize * 0.16f,
                                center = center,
                            )
                        }
                    }
                }
            }

            // Directional arrows (e.g. engine best move recommendation)
            if (arrows.isNotEmpty()) {
                for (arrow in arrows) {
                    drawBoardArrow(
                        arrow = arrow,
                        sqSize = sqSize,
                        flipped = flipped,
                    )
                }
            }

            // Move classification badge at top-right of target square
            if (badge != null && badge.sq in 0..63) {
                val file = Squares.file(badge.sq)
                val rank = Squares.rank(badge.sq)
                val col = if (flipped) 7 - file else file
                val row = if (flipped) rank else 7 - rank
                val cx = (col + 0.80f) * sqSize
                val cy = (row + 0.20f) * sqSize
                val radius = sqSize * 0.22f

                drawCircle(
                    color = Color.Black.copy(alpha = 0.28f),
                    radius = radius * 1.06f,
                    center = Offset(cx, cy + radius * 0.12f),
                )
                drawCircle(
                    color = badge.backgroundColor,
                    radius = radius,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = Color.White,
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = (sqSize * 0.032f).coerceAtLeast(1.2f)),
                )

                val fontScale = if (badge.label.length >= 2) 0.21f else 0.25f
                val measured = textMeasurer.measure(
                    text = badge.label,
                    style = TextStyle(
                        fontSize = (sqSize * fontScale).sp / density,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    ),
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        cx - measured.size.width / 2f,
                        cy - measured.size.height / 2f,
                    ),
                )
            }

            // Dragged piece floating above finger
            val dragging = dragFromSq
            val ptr = dragPointer
            if (!blindfold && dragging != null && ptr != null) {
                board.pieceAt(dragging)?.let { piece ->
                    drawChessPiece(
                        piece = piece,
                        topLeft = Offset(ptr.x - sqSize * 0.55f, ptr.y - sqSize * 0.65f),
                        sqSize = sqSize * 1.1f,
                    )
                }
            }
        }
    }

    pendingPromo?.let { (_, options) ->
        PromotionDialog(
            color = board.sideToMove,
            onSelect = { promoType ->
                val chosen = options.firstOrNull { it.promotion == promoType }
                pendingPromo = null
                if (chosen != null) onMoveSelected(chosen)
            },
            onDismiss = { pendingPromo = null },
        )
    }
}

@Composable
private fun PromotionDialog(
    color: PieceColor,
    onSelect: (PieceType) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(com.chesstrainer.app.R.string.play_choose_promotion),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (pt in PieceType.PROMOTION_OPTIONS) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onSelect(pt) }
                                .padding(6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawChessPiece(Piece(color, pt), Offset.Zero, size.minDimension)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawBoardArrow(
    arrow: BoardArrow,
    sqSize: Float,
    flipped: Boolean,
) {
    if (arrow.fromSq !in 0..63 || arrow.toSq !in 0..63 || arrow.fromSq == arrow.toSq) return

    fun squareCenter(sq: Int): Offset {
        val file = Squares.file(sq)
        val rank = Squares.rank(sq)
        val col = if (flipped) 7 - file else file
        val row = if (flipped) rank else 7 - rank
        return Offset((col + 0.5f) * sqSize, (row + 0.5f) * sqSize)
    }

    val start = squareCenter(arrow.fromSq)
    val end = squareCenter(arrow.toSq)
    val dx = end.x - start.x
    val dy = end.y - start.y
    val dist = kotlin.math.hypot(dx, dy)
    if (dist < 1f) return

    val angle = atan2(dy, dx)
    val headLen = sqSize * 0.34f
    val headHalfW = sqSize * 0.20f
    val shaftW = sqSize * 0.14f

    val tipOffset = sqSize * 0.10f
    val tip = Offset(end.x - cos(angle) * tipOffset, end.y - sin(angle) * tipOffset)
    val base = Offset(tip.x - cos(angle) * headLen, tip.y - sin(angle) * headLen)
    val startInset = Offset(start.x + cos(angle) * (sqSize * 0.12f), start.y + sin(angle) * (sqSize * 0.12f))

    val perpX = -sin(angle)
    val perpY = cos(angle)
    val leftWing = Offset(base.x + perpX * headHalfW, base.y + perpY * headHalfW)
    val rightWing = Offset(base.x - perpX * headHalfW, base.y - perpY * headHalfW)

    val color = arrow.color.copy(alpha = 0.85f)
    drawLine(
        color = color,
        start = startInset,
        end = base,
        strokeWidth = shaftW,
        cap = StrokeCap.Round,
    )
    val headPath = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(leftWing.x, leftWing.y)
        lineTo(rightWing.x, rightWing.y)
        close()
    }
    drawPath(headPath, color = color, style = Fill)
}

/**
 * Crisp geometric Staunton-inspired vector pieces drawn directly on Canvas
 * (no Unicode font or emoji fallback inconsistencies across Android devices).
 */
internal fun DrawScope.drawChessPiece(piece: Piece, topLeft: Offset, sqSize: Float) {
    val fill = if (piece.color == PieceColor.WHITE) Color(0xFFFDFDFB) else Color(0xFF1F262E)
    val outline = if (piece.color == PieceColor.WHITE) Color(0xFF1C232A) else Color(0xFFE2E8F0)
    val accent = if (piece.color == PieceColor.WHITE) Color(0xFF2B3540) else Color(0xFFCBD5E1)
    val strokeW = (sqSize * 0.042f).coerceAtLeast(1.4f)
    val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun px(x: Float) = topLeft.x + x * sqSize
    fun py(y: Float) = topLeft.y + y * sqSize

    // Subtle ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(px(0.20f), py(0.84f)),
        size = Size(0.60f * sqSize, 0.11f * sqSize),
    )

    when (piece.type) {
        PieceType.PAWN -> {
            val base = Path().apply {
                moveTo(px(0.26f), py(0.86f))
                lineTo(px(0.74f), py(0.86f))
                lineTo(px(0.68f), py(0.74f))
                quadraticTo(px(0.56f), py(0.64f), px(0.58f), py(0.49f))
                lineTo(px(0.42f), py(0.49f))
                quadraticTo(px(0.44f), py(0.64f), px(0.32f), py(0.74f))
                close()
            }
            drawPath(base, fill, style = Fill)
            drawPath(base, outline, style = stroke)

            drawCircle(fill, radius = 0.15f * sqSize, center = Offset(px(0.50f), py(0.32f)))
            drawCircle(outline, radius = 0.15f * sqSize, center = Offset(px(0.50f), py(0.32f)), style = stroke)

            drawRoundRect(
                fill,
                topLeft = Offset(px(0.36f), py(0.45f)),
                size = Size(0.28f * sqSize, 0.07f * sqSize),
                cornerRadius = CornerRadius(4f, 4f),
            )
            drawRoundRect(
                outline,
                topLeft = Offset(px(0.36f), py(0.45f)),
                size = Size(0.28f * sqSize, 0.07f * sqSize),
                cornerRadius = CornerRadius(4f, 4f),
                style = stroke,
            )
        }

        PieceType.ROOK -> {
            val body = Path().apply {
                moveTo(px(0.22f), py(0.86f))
                lineTo(px(0.78f), py(0.86f))
                lineTo(px(0.73f), py(0.74f))
                lineTo(px(0.65f), py(0.68f))
                lineTo(px(0.65f), py(0.38f))
                lineTo(px(0.74f), py(0.30f))
                lineTo(px(0.74f), py(0.16f))
                lineTo(px(0.63f), py(0.16f))
                lineTo(px(0.63f), py(0.24f))
                lineTo(px(0.55f), py(0.24f))
                lineTo(px(0.55f), py(0.16f))
                lineTo(px(0.45f), py(0.16f))
                lineTo(px(0.45f), py(0.24f))
                lineTo(px(0.37f), py(0.24f))
                lineTo(px(0.37f), py(0.16f))
                lineTo(px(0.26f), py(0.16f))
                lineTo(px(0.26f), py(0.30f))
                lineTo(px(0.35f), py(0.38f))
                lineTo(px(0.35f), py(0.68f))
                lineTo(px(0.27f), py(0.74f))
                close()
            }
            drawPath(body, fill, style = Fill)
            drawPath(body, outline, style = stroke)
            drawLine(accent, Offset(px(0.36f), py(0.38f)), Offset(px(0.64f), py(0.38f)), strokeW * 0.9f)
            drawLine(accent, Offset(px(0.33f), py(0.70f)), Offset(px(0.67f), py(0.70f)), strokeW * 0.9f)
        }

        PieceType.KNIGHT -> {
            val horse = Path().apply {
                moveTo(px(0.24f), py(0.86f))
                lineTo(px(0.76f), py(0.86f))
                lineTo(px(0.72f), py(0.72f))
                quadraticTo(px(0.74f), py(0.34f), px(0.50f), py(0.18f))
                lineTo(px(0.42f), py(0.13f))
                lineTo(px(0.38f), py(0.24f))
                quadraticTo(px(0.24f), py(0.33f), px(0.22f), py(0.47f))
                quadraticTo(px(0.26f), py(0.54f), px(0.36f), py(0.50f))
                lineTo(px(0.44f), py(0.45f))
                quadraticTo(px(0.42f), py(0.60f), px(0.28f), py(0.72f))
                close()
            }
            drawPath(horse, fill, style = Fill)
            drawPath(horse, outline, style = stroke)
            drawCircle(accent, radius = 0.032f * sqSize, center = Offset(px(0.39f), py(0.34f)))
            drawLine(accent, Offset(px(0.28f), py(0.74f)), Offset(px(0.72f), py(0.74f)), strokeW * 0.9f)
        }

        PieceType.BISHOP -> {
            val body = Path().apply {
                moveTo(px(0.24f), py(0.86f))
                lineTo(px(0.76f), py(0.86f))
                lineTo(px(0.70f), py(0.73f))
                quadraticTo(px(0.58f), py(0.66f), px(0.59f), py(0.56f))
                quadraticTo(px(0.70f), py(0.42f), px(0.50f), py(0.20f))
                quadraticTo(px(0.30f), py(0.42f), px(0.41f), py(0.56f))
                quadraticTo(px(0.42f), py(0.66f), px(0.30f), py(0.73f))
                close()
            }
            drawPath(body, fill, style = Fill)
            drawPath(body, outline, style = stroke)

            drawCircle(fill, radius = 0.055f * sqSize, center = Offset(px(0.50f), py(0.16f)))
            drawCircle(outline, radius = 0.055f * sqSize, center = Offset(px(0.50f), py(0.16f)), style = stroke)
            // Mitre slash
            drawLine(accent, Offset(px(0.44f), py(0.36f)), Offset(px(0.56f), py(0.46f)), strokeW * 1.1f)
            drawLine(accent, Offset(px(0.38f), py(0.58f)), Offset(px(0.62f), py(0.58f)), strokeW * 0.9f)
            drawLine(accent, Offset(px(0.30f), py(0.74f)), Offset(px(0.70f), py(0.74f)), strokeW * 0.9f)
        }

        PieceType.QUEEN -> {
            val crown = Path().apply {
                moveTo(px(0.24f), py(0.86f))
                lineTo(px(0.76f), py(0.86f))
                lineTo(px(0.71f), py(0.72f))
                lineTo(px(0.82f), py(0.30f))
                lineTo(px(0.64f), py(0.50f))
                lineTo(px(0.60f), py(0.20f))
                lineTo(px(0.50f), py(0.46f))
                lineTo(px(0.40f), py(0.20f))
                lineTo(px(0.36f), py(0.50f))
                lineTo(px(0.18f), py(0.30f))
                lineTo(px(0.29f), py(0.72f))
                close()
            }
            drawPath(crown, fill, style = Fill)
            drawPath(crown, outline, style = stroke)
            val tips = listOf(
                Offset(px(0.18f), py(0.27f)),
                Offset(px(0.40f), py(0.17f)),
                Offset(px(0.60f), py(0.17f)),
                Offset(px(0.82f), py(0.27f)),
            )
            for (tip in tips) {
                drawCircle(fill, radius = 0.045f * sqSize, center = tip)
                drawCircle(outline, radius = 0.045f * sqSize, center = tip, style = stroke)
            }
            drawLine(accent, Offset(px(0.29f), py(0.73f)), Offset(px(0.71f), py(0.73f)), strokeW * 0.95f)
        }

        PieceType.KING -> {
            // Cross on top
            drawLine(outline, Offset(px(0.50f), py(0.08f)), Offset(px(0.50f), py(0.27f)), strokeW * 1.45f)
            drawLine(outline, Offset(px(0.41f), py(0.16f)), Offset(px(0.59f), py(0.16f)), strokeW * 1.45f)

            val body = Path().apply {
                moveTo(px(0.24f), py(0.86f))
                lineTo(px(0.76f), py(0.86f))
                lineTo(px(0.72f), py(0.72f))
                quadraticTo(px(0.84f), py(0.46f), px(0.68f), py(0.32f))
                quadraticTo(px(0.56f), py(0.24f), px(0.50f), py(0.36f))
                quadraticTo(px(0.44f), py(0.24f), px(0.32f), py(0.32f))
                quadraticTo(px(0.16f), py(0.46f), px(0.28f), py(0.72f))
                close()
            }
            drawPath(body, fill, style = Fill)
            drawPath(body, outline, style = stroke)
            drawLine(accent, Offset(px(0.29f), py(0.73f)), Offset(px(0.71f), py(0.73f)), strokeW * 0.95f)
            drawLine(accent, Offset(px(0.31f), py(0.62f)), Offset(px(0.69f), py(0.62f)), strokeW * 0.9f)
        }
    }
}
