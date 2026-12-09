package app.shilex.android.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/** The rainbow that runs around every glass piece. */
private val RGB = listOf(
    Color(0xFFFF2D55), Color(0xFFFF9500), Color(0xFFFFE600), Color(0xFF34FF6A),
    Color(0xFF00E5FF), Color(0xFF3D5AFF), Color(0xFFB04DFF), Color(0xFFFF2DAA), Color(0xFFFF2D55),
)

/**
 * A liquid-glass surface: a see-through body with a bright top sheen, a soft inner light, and an
 * RGB rim that slowly turns round the edge. Use it on buttons, chips, cards and the bottom bar.
 * [rgb] = false keeps the rim white for calmer places.
 */
fun Modifier.liquidGlass(shape: Shape = RoundedCornerShape(22.dp), rgb: Boolean = true): Modifier = composed {
    val spin = rememberInfiniteTransition(label = "rgb")
    val turn by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 6000, easing = LinearEasing)),
        label = "turn",
    )
    this
        .clip(shape)
        .background(
            Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f), Color(0x22B04DFF)),
            ),
            shape,
        )
        .drawBehind {
            // Top sheen: light falls from above, like on a drop of glass.
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.5f,
                ),
            )
            // Inner glow along the edge.
            drawRoundRectGlow(shape)
            // The rim: a sweep of colour that turns, or a plain soft white rim.
            val stroke = 2.dp.toPx()
            if (rgb) {
                rotate(turn, pivot = Offset(size.width / 2f, size.height / 2f)) {
                    drawRect(
                        brush = Brush.sweepGradient(RGB),
                        topLeft = Offset(-size.width, -size.height),
                        size = androidx.compose.ui.geometry.Size(size.width * 3f, size.height * 3f),
                        style = Stroke(width = stroke),
                    )
                }
            } else {
                drawRect(
                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.1f))),
                    style = Stroke(width = stroke),
                )
            }
        }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundRectGlow(shape: Shape) {
    // A faint white ring just inside the edge, so the glass reads as thick.
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.10f)),
            center = Offset(size.width / 2f, size.height / 2f),
            radius = size.maxDimension / 1.6f,
        ),
    )
}
