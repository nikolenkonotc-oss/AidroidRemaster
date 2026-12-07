package app.aidroid.remaster

import app.aidroid.remaster.ui.LivingCorePanel
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/**
 * Compatibility entry point for feature modules while screens migrate to Living Core.
 * The implementation is the new shared Living Core surface, not the retired Activity UI.
 */
@Composable
internal fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 26,
    highlighted: Boolean = false,
    animateShadow: Boolean = false,
    shadowElevation: Dp? = null,
    content: @Composable BoxScope.() -> Unit
) {
    LivingCorePanel(
        modifier = modifier,
        cornerRadius = cornerRadius,
        highlighted = highlighted,
        animateShadow = animateShadow,
        shadowElevation = shadowElevation,
        content = content
    )
}
