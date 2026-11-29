package app.aidroid.remaster.ui

import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

/** Shared visual language for the Aurora surfaces and floating glass shell. */
object AidroidColors {
    val violet = Color(0xFFA88CFF)
    val violetBright = Color(0xFFE3D9FF)
    val aqua = Color(0xFF76F1E5)
    val rose = Color(0xFFFF9FCE)
    val darkBackground = Color(0xFF050711)
    val darkSurface = Color(0xFF111528)
    val darkSurfaceVariant = Color(0xFF24304A)
    val lightBackground = Color(0xFFF1F3FF)
    val lightSurface = Color(0xFFFFFFFF)
    val lightSurfaceVariant = Color(0xFFE2E7F8)
}

fun aidroidDarkColorScheme() = darkColorScheme(
    primary = AidroidColors.violetBright,
    onPrimary = Color(0xFF221642),
    primaryContainer = Color(0xFF403078),
    onPrimaryContainer = Color(0xFFF2EDFF),
    secondary = AidroidColors.aqua,
    onSecondary = Color(0xFF062F34),
    secondaryContainer = Color(0xFF145E62),
    onSecondaryContainer = Color(0xFFD1FAFA),
    tertiary = AidroidColors.rose,
    onTertiary = Color(0xFF43152D),
    background = AidroidColors.darkBackground,
    onBackground = Color(0xFFF7F6FF),
    surface = AidroidColors.darkSurface,
    onSurface = Color(0xFFF7F6FF),
    surfaceVariant = AidroidColors.darkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB9C2D6),
    outline = Color(0xFF8B9ABB),
    outlineVariant = Color(0xFF3C4C6B),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF641C24),
    onErrorContainer = Color(0xFFFFDAD6)
)

fun aidroidLightColorScheme() = lightColorScheme(
    primary = Color(0xFF7052E8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E2FF),
    onPrimaryContainer = Color(0xFF251457),
    secondary = Color(0xFF197E83),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC7F3F3),
    onSecondaryContainer = Color(0xFF0C3F44),
    tertiary = Color(0xFFB94F91),
    onTertiary = Color.White,
    background = AidroidColors.lightBackground,
    onBackground = Color(0xFF1A1B24),
    surface = AidroidColors.lightSurface,
    onSurface = Color(0xFF1B1B24),
    surfaceVariant = AidroidColors.lightSurfaceVariant,
    onSurfaceVariant = Color(0xFF5E6272),
    outline = Color(0xFF777B8B),
    outlineVariant = Color(0xFFD5D8E3),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val AidroidTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.7).sp),
    displayMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.3.sp)
)

val AidroidShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(30.dp)
)
