package app.aidroid.remaster.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CoreButtonShape = RoundedCornerShape(19.dp)

/** Primary call-to-action: graphite depth, pearl edge, and a slow optical sweep. */
@Composable
fun LivingCorePrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.972f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 520f),
        label = "living-core-primary-press"
    )
    val elevation by animateDpAsState(
        targetValue = when {
            !enabled -> 1.dp
            pressed -> 3.dp
            else -> 8.dp
        },
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 430f),
        label = "living-core-primary-elevation"
    )
    val sheen = rememberInfiniteTransition(label = "living-core-primary-sheen")
    val sheenProgress = sheen.animateFloat(
        initialValue = -0.45f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "living-core-primary-sheen-progress"
    )
    val shape = CoreButtonShape

    Box(
        modifier
            .defaultMinSize(minHeight = 48.dp)
            .shadow(elevation, shape, clip = false)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.shape = shape
                clip = true
            }
            .background(
                Brush.linearGradient(
                    if (enabled) listOf(
                        Color(0xFF4A505A),
                        Color(0xFF292E36),
                        Color(0xFF171A20)
                    ) else listOf(
                        Color(0xFF343941),
                        Color(0xFF242930),
                        Color(0xFF171A1F)
                    )
                ),
                shape
            )
            .border(
                1.dp,
                Color.White.copy(alpha = if (!enabled) 0.10f else if (pressed) 0.42f else 0.22f),
                shape
            )
            .drawWithCache {
                val sheenWidth = size.width * 0.27f
                val radius = CornerRadius(19.dp.toPx())
                onDrawWithContent {
                    drawContent()
                    if (enabled && !pressed) {
                        val left = (size.width + sheenWidth) * sheenProgress.value - sheenWidth
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.075f),
                                    Color.Transparent
                                ),
                                start = Offset(left, 0f),
                                end = Offset(left + sheenWidth, size.height)
                            ),
                            topLeft = Offset(left, 0f),
                            size = Size(sheenWidth, size.height),
                            cornerRadius = radius
                        )
                    }
                }
            }
            .clickable(
                enabled = enabled && !loading,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.defaultMinSize(minWidth = 17.dp, minHeight = 17.dp),
                    color = Color(0xFFE4E7EC),
                    strokeWidth = 1.8.dp
                )
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color(0xFFE4E7EC))
            }
            Text(
                text = text,
                color = if (enabled) Color(0xFFF1F2F4) else Color(0xFF858C96),
                fontSize = 14.sp,
                lineHeight = 19.sp
            )
        }
    }
}

/** Quiet secondary action. It is distinct from the primary button without adding color. */
@Composable
fun LivingCoreSecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.982f else 1f,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "living-core-secondary-press"
    )
    val shape = CoreButtonShape

    Box(
        modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.shape = shape
                clip = true
            }
            .background(Color(0xFF15191F).copy(alpha = if (pressed) 0.95f else 0.78f), shape)
            .border(
                1.dp,
                Color.White.copy(alpha = if (pressed) 0.27f else 0.15f),
                shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = Color(0xFFB3B9C3))
            }
            Text(
                text,
                color = if (enabled) Color(0xFFD9DDE3) else Color(0xFF707782),
                fontSize = 14.sp,
                lineHeight = 19.sp
            )
        }
    }
}
