package app.aidroid.remaster.ui

import app.aidroid.remaster.R
import app.aidroid.remaster.Screen
import app.aidroid.remaster.UiLanguage
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.awaitPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassReducedMotionPolicy
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.GlassTransformPivot
import dev.chrisbanes.haze.glass.GlassTransformTarget
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val LocalLivingCoreMotion = staticCompositionLocalOf<State<Float>> {
    mutableFloatStateOf(0f)
}

internal fun Screen.livingCoreLabel(language: UiLanguage): String = when (this) {
    Screen.HOME -> language.text("Главная", "Home")
    Screen.CHAT -> language.text("Чаты", "Chats")
    Screen.AGENT -> language.text("Агент", "Agent")
    Screen.MODELS -> language.text("Модели", "Models")
    Screen.SETTINGS -> language.text("Профиль", "Profile")
}

internal fun Modifier.livingCoreEdgeStroke(
    motion: State<Float>,
    cornerRadius: androidx.compose.ui.unit.Dp,
    strokeWidth: androidx.compose.ui.unit.Dp = 1.15.dp,
    intensity: Float = 1f
): Modifier = drawWithCache {
    val radiusPx = cornerRadius.toPx()
    val strokePx = strokeWidth.toPx()
    onDrawWithContent {
        drawContent()
        val phase = motion.value.coerceIn(0f, 1f)
        val travel = size.width.coerceAtLeast(size.height).coerceAtLeast(1f) * 1.55f
        val startX = -travel * 0.56f + travel * 1.12f * phase
        val pearl = Color(0xFFD8DCE3)
        val silver = Color(0xFF8D949E)
        val colors = listOf(
            pearl.copy(alpha = 0.17f * intensity),
            silver.copy(alpha = 0.14f * intensity),
            pearl.copy(alpha = 0.11f * intensity)
        )
        val sweep = Brush.linearGradient(
            colors = colors,
            start = Offset(startX, 0f),
            end = Offset(startX + travel, size.height)
        )
        val rectSize = Size(
            (size.width - strokePx).coerceAtLeast(0f),
            (size.height - strokePx).coerceAtLeast(0f)
        )
        val origin = Offset(strokePx / 2f, strokePx / 2f)
        val radius = CornerRadius((radiusPx - strokePx / 2f).coerceAtLeast(0f))
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = colors.map { it.copy(alpha = it.alpha * 0.22f) },
                start = Offset(startX, 0f),
                end = Offset(startX + travel, size.height)
            ),
            topLeft = origin,
            size = rectSize,
            cornerRadius = radius,
            style = Stroke(width = strokePx * 3.8f)
        )
        drawRoundRect(
            brush = sweep,
            topLeft = origin,
            size = rectSize,
            cornerRadius = radius,
            style = Stroke(width = strokePx)
        )
    }
}

@Composable
internal fun LivingCoreBackdrop(
    hazeState: HazeState
) {
    val motion = LocalLivingCoreMotion.current
    Canvas(Modifier.fillMaxSize().hazeSource(hazeState).background(Color(0xFF070809))) {
        val w = size.width
        val h = size.height
        val phase = motion.value
        val driftX = sin(phase * 2.0 * PI).toFloat()
        val driftY = cos(phase * 2.0 * PI).toFloat()
        val min = size.minDimension

        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF080A0D), Color(0xFF101318), Color(0xFF070809)),
                start = Offset.Zero,
                end = Offset(w, h)
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    Color(0xFFB8BEC8).copy(alpha = 0.105f),
                    Color(0xFF777E89).copy(alpha = 0.035f),
                    Color.Transparent
                )
            ),
            radius = min * 0.92f,
            center = Offset(w * (0.12f + driftX * 0.035f), h * (0.18f + driftY * 0.035f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    Color(0xFF8F96A1).copy(alpha = 0.075f),
                    Color(0xFF6A707A).copy(alpha = 0.025f),
                    Color.Transparent
                )
            ),
            radius = min * 0.82f,
            center = Offset(w * (0.90f - driftX * 0.03f), h * (0.68f + driftY * 0.035f))
        )
        drawOval(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.035f), Color.Transparent)
            ),
            topLeft = Offset(w * 0.06f, h * (0.39f + driftY * 0.015f)),
            size = Size(w * 0.88f, h * 0.34f)
        )
    }
}

@Composable
private fun LivingCoreGlassSurface(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 28,
    highlighted: Boolean = false,
    shadowElevation: androidx.compose.ui.unit.Dp = 9.dp,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    val motion = LocalLivingCoreMotion.current
    val shape = RoundedCornerShape(cornerRadius.dp)
    val style = remember(highlighted, shape) {
        GlassStyle.regular.then {
            shape(shape)
            tint(Color(0xFFAAB1BC).copy(alpha = if (highlighted) 0.105f else 0.065f))
            optics(
                GlassOptics(
                    refractionStrength = 0f,
                    refractionHeightFraction = 0f,
                    refractionDisplacement = 0.dp,
                    blurRadius = OpticalSizeValue.Fixed(if (highlighted) 17.dp else 14.dp)
                )
            )
            specularIntensity(0.06f)
            ambientResponse(0.30f)
            edgeSoftness(10.dp)
        }
    }
    Box(
        modifier
            .shadow(shadowElevation, shape, clip = false)
            .clip(shape)
            .hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = style,
                expandLayerBounds = false,
                interactionTransformTarget = GlassTransformTarget.MaterialOnly,
                interactionTransformPivot = GlassTransformPivot.Pointer,
                interactionReducedMotionPolicy = GlassReducedMotionPolicy.System
            )
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = if (highlighted) 0.22f else 0.15f), shape)
    ) {
        content()
        Box(
            Modifier.matchParentSize().livingCoreEdgeStroke(
                motion = motion,
                cornerRadius = cornerRadius.dp,
                strokeWidth = 1.05.dp,
                intensity = if (highlighted) 1.15f else 0.85f
            )
        )
    }
}

@Composable
internal fun LivingCorePanel(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 26,
    highlighted: Boolean = false,
    animateShadow: Boolean = false,
    shadowElevation: androidx.compose.ui.unit.Dp? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.red < 0.2f
    val motion = LocalLivingCoreMotion.current
    val targetShadow = shadowElevation ?: if (dark) 13.dp else 9.dp
    val animatedShadow by animateDpAsState(
        targetValue = targetShadow,
        animationSpec = spring(dampingRatio = 0.96f, stiffness = Spring.StiffnessMediumLow),
        label = "glass-surface-shadow"
    )
    val panelShadow = if (animateShadow) animatedShadow else targetShadow
    val shape = RoundedCornerShape(cornerRadius.dp)
    val panelColors = if (dark) {
        listOf(
            if (highlighted) Color(0xFF252A31).copy(alpha = 0.88f) else Color(0xFF1A1E24).copy(alpha = 0.84f),
            Color(0xFF14181E).copy(alpha = 0.92f),
            Color(0xFF0B0E12).copy(alpha = 0.96f)
        )
    } else {
        listOf(
            if (highlighted) Color(0xFFE6E8EC).copy(alpha = 0.78f) else Color(0xFFD8DCE2).copy(alpha = 0.68f),
            Color(0xFFBEC3CB).copy(alpha = 0.66f),
            Color(0xFFAEB4BD).copy(alpha = 0.62f)
        )
    }
    val edge = if (dark) Color.White.copy(alpha = if (highlighted) 0.19f else 0.12f) else Color.White.copy(alpha = 0.54f)
    Box(
        modifier = modifier
            .shadow(panelShadow, shape, clip = false)
            .clip(shape)
            .background(Brush.linearGradient(panelColors))
            // Keep this card surface as a single rounded Compose layer.
            // Applying Haze glass here creates a rectangular offscreen patch
            // inside the rounded card on affected Android renderers.
            .clip(shape)
            .border(1.dp, edge, shape)
    ) {
        content()
        Box(
            Modifier.matchParentSize().livingCoreEdgeStroke(
                motion = motion,
                cornerRadius = cornerRadius.dp,
                strokeWidth = if (highlighted) 1.55.dp else 1.25.dp,
                intensity = if (highlighted) 1.25f else 1f
            )
        )
    }
}

@Composable
internal fun LivingCoreTopBar(
    selectedScreen: Screen,
    hazeState: HazeState,
    language: UiLanguage,
    onLanguageChange: (UiLanguage) -> Unit
) {
    val isHome = selectedScreen == Screen.HOME
    var menuExpanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 13.dp, vertical = 6.dp)) {
        LivingCoreGlassSurface(
            hazeState = hazeState,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28,
            highlighted = isHome,
            shadowElevation = 7.dp
        ) {
            Row(
                Modifier.fillMaxWidth().height(59.dp).padding(start = 17.dp, end = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedContent(
                    targetState = selectedScreen,
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        (fadeIn(tween(175, easing = FastOutSlowInEasing)) +
                            slideInVertically(initialOffsetY = { it / 5 }, animationSpec = tween(205, easing = FastOutSlowInEasing)))
                            .togetherWith(
                                fadeOut(tween(110)) +
                                    slideOutVertically(targetOffsetY = { -it / 7 }, animationSpec = tween(135))
                            )
                    },
                    label = "living-core-top-title"
                ) { screen ->
                    if (screen == Screen.HOME) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFFE8EBF0), Color(0xFF9299A4), Color(0xFF3C424C))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(R.mipmap.ic_launcher_foreground),
                                    contentDescription = "Aidroid",
                                    modifier = Modifier.size(29.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                Text(
                                    "AIDROID",
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontSize = 18.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.55.sp,
                                    maxLines = 1
                                )
                                Text(
                                    "LIVING CORE",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 8.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.0.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    } else {
                        Text(
                            screen.livingCoreLabel(language),
                            color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box {
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val scale by animateFloatAsState(
                        targetValue = if (pressed) 0.96f else 1f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 500f),
                        label = "living-core-language-control"
                    )
                    Row(
                        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.055f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                            .clickable(interactionSource = interaction, indication = null) { menuExpanded = true }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Language, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(
                            if (language == UiLanguage.RU) "RU" else "EN",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(Icons.Filled.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Русский") },
                            leadingIcon = { Text("RU", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                            trailingIcon = { if (language == UiLanguage.RU) Icon(Icons.Filled.Check, null) },
                            onClick = { menuExpanded = false; onLanguageChange(UiLanguage.RU) }
                        )
                        DropdownMenuItem(
                            text = { Text("English") },
                            leadingIcon = { Text("EN", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) },
                            trailingIcon = { if (language == UiLanguage.EN) Icon(Icons.Filled.Check, null) },
                            onClick = { menuExpanded = false; onLanguageChange(UiLanguage.EN) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LivingCoreBottomDock(
    selectedScreen: Screen,
    hazeState: HazeState,
    language: UiLanguage,
    onSelect: (Screen) -> Unit
) {
    val screens = Screen.values()
    val icons = listOf(
        Icons.Filled.Home,
        Icons.Filled.Chat,
        Icons.Filled.SmartToy,
        Icons.Filled.Storage,
        Icons.Filled.Person
    )
    val selectedIndex = screens.indexOf(selectedScreen).coerceAtLeast(0)
    val haptic = LocalHapticFeedback.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    var previewSelectedIndex by remember { mutableIntStateOf(selectedIndex) }
    val dockSheenTransition = rememberInfiniteTransition(label = "living-core-dock-sheen")
    val dockSheenProgress = dockSheenTransition.animateFloat(
        initialValue = -0.55f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(6200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "living-core-dock-sheen-progress"
    )

    LaunchedEffect(selectedIndex) {
        previewSelectedIndex = selectedIndex
    }

    Box(
        Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        LivingCoreGlassSurface(
            hazeState = hazeState,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 29,
            shadowElevation = 8.dp
        ) {
            BoxWithConstraints(
                Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 4.dp).height(66.dp)
            ) {
                val tabWidth = maxWidth / screens.size
                val tabWidthPx = with(LocalDensity.current) { tabWidth.toPx() }
                val availableWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
                val dockIndicatorOffset by animateDpAsState(
                    targetValue = tabWidth * previewSelectedIndex,
                    animationSpec = spring(dampingRatio = 0.76f, stiffness = 430f),
                    label = "living-core-dock-indicator-position"
                )

                Box(
                    Modifier.offset(x = dockIndicatorOffset + 1.dp)
                        .width((tabWidth - 2.dp).coerceAtLeast(1.dp))
                        .height(57.dp)
                        .align(Alignment.CenterStart)
                        .shadow(12.dp, RoundedCornerShape(21.dp), clip = false)
                        .clip(RoundedCornerShape(21.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF414750).copy(alpha = 0.58f),
                                    Color(0xFF252A31).copy(alpha = 0.72f),
                                    Color(0xFF171B21).copy(alpha = 0.82f)
                                )
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(21.dp))
                        .drawWithCache {
                            val sheenWidth = size.width * 0.30f
                            val sheenRadius = CornerRadius(21.dp.toPx())
                            onDrawWithContent {
                                drawContent()
                                val left = (size.width + sheenWidth) * dockSheenProgress.value - sheenWidth
                                drawRoundRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.075f), Color.Transparent),
                                        start = Offset(left, 0f),
                                        end = Offset(left + sheenWidth, size.height)
                                    ),
                                    topLeft = Offset(left, 0f),
                                    size = Size(sheenWidth, size.height),
                                    cornerRadius = sheenRadius
                                )
                            }
                        }
                )

                Box(
                    Modifier.fillMaxSize().pointerInput(tabWidthPx, availableWidthPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startIndex = currentSelectedIndex
                            val startLeft = tabWidthPx * startIndex
                            val startedOnSelectedTab = down.position.x in startLeft..(startLeft + tabWidthPx)
                            if (startedOnSelectedTab) {
                                val startCenter = tabWidthPx * (startIndex + 0.5f)
                                var selectionCenter = startCenter
                                var previousX = down.position.x
                                var startedDragging = false
                                var previewIndex = startIndex
                                fun updatePreview() {
                                    val candidate = (selectionCenter / tabWidthPx).toInt().coerceIn(0, screens.lastIndex)
                                    if (candidate != previewIndex) {
                                        previewIndex = candidate
                                        previewSelectedIndex = candidate
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    }
                                }
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        val totalX = change.position.x - down.position.x
                                        val totalY = change.position.y - down.position.y
                                        if (!startedDragging &&
                                            abs(totalX) > viewConfiguration.touchSlop &&
                                            abs(totalX) > abs(totalY)
                                        ) {
                                            startedDragging = true
                                            selectionCenter = (
                                                startCenter + totalX -
                                                    if (totalX > 0f) viewConfiguration.touchSlop
                                                    else -viewConfiguration.touchSlop
                                            ).coerceIn(tabWidthPx / 2f, availableWidthPx - tabWidthPx / 2f)
                                            haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                            updatePreview()
                                            change.consume()
                                        } else if (startedDragging) {
                                            selectionCenter = (
                                                selectionCenter + change.position.x - previousX
                                            ).coerceIn(tabWidthPx / 2f, availableWidthPx - tabWidthPx / 2f)
                                            updatePreview()
                                            change.consume()
                                        }
                                        previousX = change.position.x
                                    }
                                    if (startedDragging && previewIndex != currentSelectedIndex) {
                                        currentOnSelect(screens[previewIndex])
                                    }
                                } finally {
                                    if (!startedDragging) previewSelectedIndex = currentSelectedIndex
                                }
                            }
                        }
                    }
                ) {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        screens.forEachIndexed { index, screen ->
                            val selected = previewSelectedIndex == index
                            val iconTint by animateColorAsState(
                                targetValue = if (selected) Color(0xFFF0F1F3) else Color(0xFF7E858F),
                                animationSpec = tween(150, easing = FastOutSlowInEasing),
                                label = "living-core-dock-icon-color"
                            )
                            val labelTint by animateColorAsState(
                                targetValue = if (selected) Color(0xFFE2E5E9) else Color(0xFF737A84),
                                animationSpec = tween(165, easing = FastOutSlowInEasing),
                                label = "living-core-dock-label-color"
                            )
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.075f else 1f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
                                label = "living-core-dock-icon-scale"
                            )
                            Column(
                                Modifier.weight(1f).fillMaxSize()
                                    .clickable(interactionSource = null, indication = null) {
                                        if (selectedScreen != screen) {
                                            previewSelectedIndex = index
                                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            onSelect(screen)
                                        }
                                    }
                                    .padding(horizontal = 1.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                            ) {
                                Icon(
                                    icons[index],
                                    contentDescription = screen.livingCoreLabel(language),
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                                )
                                Text(
                                    screen.livingCoreLabel(language),
                                    color = labelTint,
                                    fontSize = 9.5.sp,
                                    letterSpacing = (-0.15).sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
