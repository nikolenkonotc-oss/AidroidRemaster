package app.aidroid.remaster.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Aidroid's Living Core symbol.
 *
 * Pure Compose drawing: no bitmap, image dependency, shader plugin, or per-frame
 * layout mutation. Motion stays inside Canvas draw and remains low-amplitude.
 */
@Composable
fun LivingCoreOrb(
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "living-core-orb")
    val orbit by transition.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(8400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "living-core-orbit"
    )
    val breath by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "living-core-breath"
    )
    val highlight by transition.animateFloat(
        initialValue = -0.18f,
        targetValue = 0.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(6800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "living-core-highlight"
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val radius = size.minDimension * 0.365f * breath
        val ringWidth = 1.05.dp.toPx()

        // Wide, soft graphite bloom.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFB9BEC7).copy(alpha = 0.13f),
                    Color(0xFF737A85).copy(alpha = 0.055f),
                    Color.Transparent
                ),
                center = center,
                radius = size.minDimension * 0.53f
            ),
            radius = size.minDimension * 0.53f,
            center = center
        )

        // Outer optical contour.
        drawCircle(
            color = Color(0xFFBFC4CC).copy(alpha = 0.28f),
            radius = radius * 1.30f,
            center = center,
            style = Stroke(width = ringWidth * 0.72f)
        )

        // Softly volumetric core body.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFD7DAE0).copy(alpha = 0.88f),
                    Color(0xFF9CA3AD).copy(alpha = 0.77f),
                    Color(0xFF555D68).copy(alpha = 0.95f),
                    Color(0xFF1C2026),
                    Color(0xFF090B0E)
                ),
                center = Offset(
                    center.x - radius * 0.30f,
                    center.y - radius * 0.42f
                ),
                radius = radius * 2.0f
            ),
            radius = radius,
            center = center
        )

        // A narrow pearl rim gives the sphere definition without a saturated gradient.
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.09f),
                    Color(0xFFE0E3E9).copy(alpha = 0.65f),
                    Color(0xFF7D8590).copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.48f),
                    Color.White.copy(alpha = 0.09f)
                ),
                center = center
            ),
            radius = radius,
            center = center,
            style = Stroke(width = ringWidth * 1.45f)
        )

        // Floating orbit ring. Its rotation is intentionally slow and subtle.
        rotate(orbit, pivot = center) {
            drawOval(
                color = Color(0xFFD9DDE4).copy(alpha = 0.40f),
                topLeft = Offset(center.x - radius * 1.43f, center.y - radius * 0.40f),
                size = Size(radius * 2.86f, radius * 0.80f),
                style = Stroke(width = ringWidth * 0.72f)
            )
        }

        // Secondary orbit, almost invisible unless the screen is viewed closely.
        rotate(-orbit * 0.58f, pivot = center) {
            drawOval(
                color = Color.White.copy(alpha = 0.18f),
                topLeft = Offset(center.x - radius * 1.22f, center.y - radius * 0.60f),
                size = Size(radius * 2.44f, radius * 1.20f),
                style = Stroke(width = ringWidth * 0.48f)
            )
        }

        // Moving specular reflection on the upper-left quadrant.
        val highlightCenter = Offset(
            center.x - radius * (0.35f + highlight),
            center.y - radius * 0.48f
        )
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.38f),
                    Color(0xFFE1E4E9).copy(alpha = 0.13f),
                    Color.Transparent
                ),
                center = highlightCenter,
                radius = radius * 0.72f
            ),
            topLeft = Offset(highlightCenter.x - radius * 0.47f, highlightCenter.y - radius * 0.23f),
            size = Size(radius * 0.94f, radius * 0.46f)
        )

        // Small edge glint follows the orbit. Kept neutral and very low contrast.
        val glintAngle = (orbit + 8f) / 16f * 2f * PI
        val glintCenter = Offset(
            center.x + cos(glintAngle).toFloat() * radius * 1.30f,
            center.y + sin(glintAngle).toFloat() * radius * 1.30f
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.48f),
            radius = 1.15.dp.toPx(),
            center = glintCenter
        )
    }
}
