package com.chesstrainer.app.ui.analysis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.chesstrainer.app.analysis.GameReviewMath
import com.chesstrainer.app.analysis.MoveClassification
import com.chesstrainer.app.analysis.ReviewMoveAnalysis
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Chess.com-style smooth advantage graph using Catmull-Rom -> cubic Bezier interpolation,
 * pure white vs dark anthracite fill (no outer neon/green border), and classification dots
 * placed directly on the curve.
 */
@Composable
fun EvalGraphView(
    evalHistoryWhiteCp: List<Int>,
    moves: List<ReviewMoveAnalysis>,
    selectedHistoryIndex: Int, // 0 = initial position, ply+1 = after move ply
    onSelectHistoryIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxIdx = (evalHistoryWhiteCp.size - 1).coerceAtLeast(1)

    fun xToIndex(x: Float, width: Float): Int {
        if (width <= 0f) return 0
        val frac = (x / width).coerceIn(0f, 1f)
        return (frac * maxIdx).roundToInt().coerceIn(0, evalHistoryWhiteCp.lastIndex.coerceAtLeast(0))
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(8.dp))
            .pointerInput(evalHistoryWhiteCp.size) {
                detectTapGestures { offset ->
                    onSelectHistoryIndex(xToIndex(offset.x, size.width.toFloat()))
                }
            }
            .pointerInput(evalHistoryWhiteCp.size) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSelectHistoryIndex(xToIndex(change.position.x, size.width.toFloat()))
                }
            }
    ) {
        val w = size.width
        val h = size.height

        // Dark anthracite background representing Black's area
        drawRect(color = Color(0xFF242321))

        if (evalHistoryWhiteCp.isEmpty()) return@Canvas

        val pts = evalHistoryWhiteCp.mapIndexed { idx, cp ->
            val x = (idx.toFloat() / maxIdx) * w
            val frac = GameReviewMath.whiteCpToGraphFraction(cp)
            val y = (h * (1f - frac)).coerceIn(0f, h)
            Offset(x, y)
        }

        // Smooth Catmull-Rom -> cubic Bezier White advantage fill (no outer green contour)
        val whiteFill = Path().apply {
            moveTo(0f, h)
            lineTo(pts[0].x, pts[0].y)
            if (pts.size == 1) {
                lineTo(w, pts[0].y)
            } else {
                for (i in 0 until pts.size - 1) {
                    val p0 = pts[(i - 1).coerceAtLeast(0)]
                    val p1 = pts[i]
                    val p2 = pts[i + 1]
                    val p3 = pts[(i + 2).coerceAtMost(pts.size - 1)]

                    val cp1x = (p1.x + (p2.x - p0.x) / 6f).coerceIn(p1.x, p2.x)
                    val cp1y = (p1.y + (p2.y - p0.y) / 6f).coerceIn(0f, h)
                    val cp2x = (p2.x - (p3.x - p1.x) / 6f).coerceIn(p1.x, p2.x)
                    val cp2y = (p2.y - (p3.y - p1.y) / 6f).coerceIn(0f, h)
                    cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
                }
            }
            lineTo(w, h)
            close()
        }
        drawPath(path = whiteFill, color = Color(0xFFFFFFFF))

        // Subtle horizontal 0.00 equality line
        drawLine(
            color = Color(0xFF6B6863).copy(alpha = 0.7f),
            start = Offset(0f, h / 2f),
            end = Offset(w, h / 2f),
            strokeWidth = 1.2f,
        )

        // Notable move dots placed directly on the smooth curve
        for (move in moves) {
            val cls = move.classification
            val isCriticalBest = cls == MoveClassification.BEST &&
                (abs(move.whiteCpAfter) >= 9000 || abs(move.whiteCpAfter - move.whiteCpBefore) >= 300)
            val showDot = cls == MoveClassification.BOOK ||
                cls == MoveClassification.BRILLIANT ||
                cls == MoveClassification.GREAT ||
                cls == MoveClassification.MISS ||
                cls == MoveClassification.MISTAKE ||
                cls == MoveClassification.BLUNDER ||
                isCriticalBest

            if (showDot) {
                val histIdx = (move.plyIndex + 1).coerceIn(0, pts.lastIndex)
                val dotPos = pts[histIdx]
                val dotColor = Color(cls.colorHex)
                drawCircle(color = dotColor, radius = 5.2f, center = dotPos)
                drawCircle(
                    color = Color(0xFF141416),
                    radius = 5.2f,
                    center = dotPos,
                    style = Stroke(width = 1.3f),
                )
            }
        }

        // Playhead vertical line
        val clampedSel = selectedHistoryIndex.coerceIn(0, pts.lastIndex)
        val selPos = pts[clampedSel]
        drawLine(
            color = Color(0xFF81B64C),
            start = Offset(selPos.x, 0f),
            end = Offset(selPos.x, h),
            strokeWidth = 2.2f,
        )
        drawCircle(color = Color(0xFF81B64C), radius = 6.2f, center = selPos)
        drawCircle(color = Color.White, radius = 2.8f, center = selPos)
    }
}
