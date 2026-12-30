package com.chesstrainer.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesstrainer.app.analysis.GameReviewMath
import java.util.Locale
import kotlin.math.abs

/**
 * Animated vertical White/Black evaluation bar placed along the left edge of the board.
 */
@Composable
fun EvalBarView(
    whiteCp: Int,
    flipped: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetFrac = GameReviewMath.whiteCpToGraphFraction(whiteCp)
    val animatedFrac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = tween(durationMillis = 260),
        label = "evalBarFill",
    )

    val labelText = formatCompactEval(whiteCp)
    val whiteLeads = whiteCp >= 0
    val labelAtBottom = if (flipped) !whiteLeads else whiteLeads
    val labelColor = if (whiteLeads) Color(0xFF1A1917) else Color(0xFFF2F1EF)

    Box(
        modifier = modifier
            .width(24.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(4.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Black background
            drawRect(color = Color(0xFF2B2A28), size = Size(w, h))

            val whiteHeight = (h * animatedFrac).coerceIn(0f, h)
            if (flipped) {
                // White sits at top when board is flipped
                drawRect(
                    color = Color(0xFFF4F4F2),
                    topLeft = Offset.Zero,
                    size = Size(w, whiteHeight),
                )
            } else {
                // White sits at bottom normally
                drawRect(
                    color = Color(0xFFF4F4F2),
                    topLeft = Offset(0f, h - whiteHeight),
                    size = Size(w, whiteHeight),
                )
            }
            // Equality midline tick
            drawLine(
                color = Color(0xFF81B64C).copy(alpha = 0.65f),
                start = Offset(0f, h / 2f),
                end = Offset(w, h / 2f),
                strokeWidth = 1.5f,
            )
        }

        Text(
            text = labelText,
            color = labelColor,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier
                .align(if (labelAtBottom) Alignment.BottomCenter else Alignment.TopCenter)
                .padding(vertical = 3.dp),
        )
    }
}

private fun formatCompactEval(whiteCp: Int): String {
    val absCp = abs(whiteCp)
    if (absCp >= GameReviewMath.MATE_CP - 150) {
        val m = (GameReviewMath.MATE_CP - absCp).coerceAtLeast(1)
        return if (whiteCp >= 0) "M$m" else "-M$m"
    }
    val pawns = absCp / 100.0
    val formatted = if (pawns >= 10.0) {
        String.format(Locale.US, "%.0f", pawns)
    } else {
        String.format(Locale.US, "%.1f", pawns)
    }
    return when {
        absCp < 5 -> "0.0"
        whiteCp > 0 -> "+$formatted"
        else -> "-$formatted"
    }
}
