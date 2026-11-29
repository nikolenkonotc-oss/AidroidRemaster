package app.aidroid.remaster.ui.modern

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.aidroid.remaster.Screen

@Composable
fun ModernAuroraBackdrop(dark: Boolean) {
    val transition = rememberInfiniteTransition(label = "modern-aurora")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(28000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "modern-aurora-phase"
    )
    val base = if (dark) Color(0xFF070914) else Color(0xFFF2F4FC)
    val violet = if (dark) Color(0xFF6547B7) else Color(0xFFB9A9EE)
    val cyan = if (dark) Color(0xFF1B6676) else Color(0xFF9EDDE0)
    val rose = if (dark) Color(0xFF633D68) else Color(0xFFE8CDE4)

    Canvas(Modifier.fillMaxSize().background(base)) {
        val w = size.width
        val h = size.height
        val minSide = size.minDimension
        val drift = phase.value * 2f - 1f
        drawRect(
            Brush.linearGradient(
                if (dark) listOf(Color(0xFF080A16), Color(0xFF11162A), Color(0xFF080A15))
                else listOf(Color(0xFFF4F5FC), Color(0xFFE7ECF8), Color(0xFFF6F2FA)),
                start = androidx.compose.ui.geometry.Offset.Zero,
                end = androidx.compose.ui.geometry.Offset(w, h)
            )
        )
        drawCircle(
            Brush.radialGradient(listOf(violet.copy(alpha = if (dark) 0.34f else 0.28f), violet.copy(alpha = 0.07f), Color.Transparent)),
            radius = minSide * 0.92f,
            center = androidx.compose.ui.geometry.Offset(w * (0.12f + drift * 0.07f), h * 0.16f)
        )
        drawCircle(
            Brush.radialGradient(listOf(cyan.copy(alpha = if (dark) 0.27f else 0.22f), cyan.copy(alpha = 0.05f), Color.Transparent)),
            radius = minSide * 0.82f,
            center = androidx.compose.ui.geometry.Offset(w * (0.92f - drift * 0.06f), h * 0.63f)
        )
        drawCircle(
            Brush.radialGradient(listOf(rose.copy(alpha = if (dark) 0.20f else 0.18f), rose.copy(alpha = 0.04f), Color.Transparent)),
            radius = minSide * 0.72f,
            center = androidx.compose.ui.geometry.Offset(w * 0.47f, h * 0.98f)
        )
    }
}

/** A single clipped surface layer. It deliberately avoids Haze's rectangular offscreen glass layer. */
@Composable
fun ModernSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 26,
    highlighted: Boolean = false,
    shadowElevation: androidx.compose.ui.unit.Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = MaterialTheme.colorScheme.background.red < 0.2f
    val shape = RoundedCornerShape(cornerRadius.dp)
    val top = if (dark) {
        if (highlighted) Color(0xFF30284A).copy(alpha = 0.72f) else Color(0xFF1C2236).copy(alpha = 0.66f)
    } else {
        if (highlighted) Color(0xFFF5F1FF).copy(alpha = 0.86f) else Color(0xFFEAF0FA).copy(alpha = 0.80f)
    }
    val bottom = if (dark) Color(0xFF101A2A).copy(alpha = 0.76f) else Color(0xFFDCE5F2).copy(alpha = 0.84f)
    val edge = if (dark) Color.White.copy(alpha = 0.13f) else Color(0xFF687A9B).copy(alpha = 0.18f)
    Box(
        modifier = modifier
            .shadow(shadowElevation, shape, clip = false)
            .clip(shape)
            .background(Brush.linearGradient(listOf(top, bottom)), shape)
            .border(1.dp, edge, shape),
        content = content
    )
}

private data class Destination(
    val screen: Screen,
    val russian: String,
    val english: String,
    val icon: ImageVector
)

private val destinations = listOf(
    Destination(Screen.HOME, "Главная", "Home", Icons.Filled.Home),
    Destination(Screen.CHAT, "Чаты", "Chats", Icons.Filled.Chat),
    Destination(Screen.AGENT, "Агент", "Agent", Icons.Filled.AutoAwesome),
    Destination(Screen.MODELS, "Модели", "Models", Icons.Filled.Storage),
    Destination(Screen.SETTINGS, "Настройки", "Settings", Icons.Filled.Settings)
)

@Composable
fun ModernTopBar(
    title: String,
    isRussian: Boolean,
    onLanguageToggle: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        ModernSurface(
            modifier = Modifier.fillMaxWidth().height(58.dp),
            cornerRadius = 28,
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(39.dp).clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFFB9A0FF), Color(0xFF6E57CF), Color(0xFF3C9EA8)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = "Aidroid", tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("AIDROID", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.64f), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.0.sp)
                    Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.055f))
                        .clickable(onClick = onLanguageToggle)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (isRussian) "RU" else "EN", color = MaterialTheme.colorScheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                }
                Spacer(Modifier.width(7.dp))
                Box(
                    Modifier.size(38.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.055f))
                        .clickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = if (isRussian) "Настройки" else "Settings", tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun ModernBottomNavigation(
    selectedScreen: Screen,
    isRussian: Boolean,
    onSelect: (Screen) -> Unit
) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier.fillMaxWidth()
            .padding(horizontal = 17.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 8.dp)
            .height(72.dp)
            .shadow(20.dp, shape, clip = false)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    if (MaterialTheme.colorScheme.background.red < 0.2f) {
                        listOf(Color(0xE51B2034), Color(0xE5101928))
                    } else {
                        listOf(Color(0xF2F7F8FE), Color(0xF0E0E7F3))
                    }
                ),
                shape
            )
            .border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.13f), shape)
            .padding(horizontal = 5.dp, vertical = 6.dp)
    ) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            destinations.forEach { destination ->
                val selected = selectedScreen == destination.screen
                val tint by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    animationSpec = tween(180),
                    label = "nav-item-tint"
                )
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.04f else 1f,
                    animationSpec = tween(190, easing = FastOutSlowInEasing),
                    label = "nav-item-scale"
                )
                Column(
                    Modifier.weight(1f).fillMaxSize()
                        .clip(RoundedCornerShape(23.dp))
                        .clickable { onSelect(destination.screen) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        destination.icon,
                        contentDescription = if (isRussian) destination.russian else destination.english,
                        tint = tint,
                        modifier = Modifier.size(21.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (isRussian) destination.russian else destination.english,
                        color = tint,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        Modifier.width(if (selected) 15.dp else 4.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(if (selected) tint else Color.Transparent)
                    )
                }
            }
        }
    }
}
