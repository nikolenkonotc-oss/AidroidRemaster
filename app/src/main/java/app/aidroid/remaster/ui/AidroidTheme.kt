package app.aidroid.remaster.ui

import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Living Core visual protocol.
 *
 * The interface is intentionally monochrome: graphite, black, smoke and pearl.
 * The only chromatic note is a very low-saturation cool-lilac reflection used
 * as optical depth, never as a large surface fill.
 */
object AidroidColors {
    // Core surfaces
    val darkBackground = Color(0xFF060708)
    val darkSurface = Color(0xFF101216)
    val darkSurfaceElevated = Color(0xFF15191F)
    val darkSurfaceVariant = Color(0xFF1D2229)
    val darkSurfaceHighlight = Color(0xFF252B33)

    // Text and neutral accents
    val white = Color(0xFFF4F5F7)
    val pearl = Color(0xFFD9DDE3)
    val silver = Color(0xFFB3B9C3)
    val muted = Color(0xFF9097A2)
    val subdued = Color(0xFF6E7682)

    // Borders and optical highlights
    val outline = Color(0xFF56606D)
    val outlineSoft = Color(0xFF343B45)
    val pearlGlow = Color(0xFFC4C8D2)
    val coolReflection = Color(0xFFA9A4B4)

    // Light palette is retained for platform previews; the product shell is dark.
    val lightBackground = Color(0xFFF1F2F4)
    val lightSurface = Color(0xFFFAFAFB)
    val lightSurfaceVariant = Color(0xFFE3E5E9)
}

fun aidroidDarkColorScheme() = darkColorScheme(
    primary = AidroidColors.pearl,
    onPrimary = Color(0xFF14171B),
    primaryContainer = Color(0xFF343A43),
    onPrimaryContainer = AidroidColors.white,
    secondary = AidroidColors.silver,
    onSecondary = Color(0xFF171A1F),
    secondaryContainer = Color(0xFF303640),
    onSecondaryContainer = AidroidColors.white,
    tertiary = AidroidColors.coolReflection,
    onTertiary = Color(0xFF17171B),
    tertiaryContainer = Color(0xFF33313A),
    onTertiaryContainer = AidroidColors.white,
    background = AidroidColors.darkBackground,
    onBackground = AidroidColors.white,
    surface = AidroidColors.darkSurface,
    onSurface = AidroidColors.white,
    surfaceVariant = AidroidColors.darkSurfaceVariant,
    onSurfaceVariant = AidroidColors.muted,
    outline = AidroidColors.outline,
    outlineVariant = AidroidColors.outlineSoft,
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF5B2528),
    onErrorContainer = Color(0xFFFFDAD6)
)

fun aidroidLightColorScheme() = lightColorScheme(
    primary = Color(0xFF343A43),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1E4E9),
    onPrimaryContainer = Color(0xFF171A1F),
    secondary = Color(0xFF5E6671),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E3E8),
    onSecondaryContainer = Color(0xFF20242A),
    tertiary = Color(0xFF77727E),
    onTertiary = Color.White,
    background = AidroidColors.lightBackground,
    onBackground = Color(0xFF15181D),
    surface = AidroidColors.lightSurface,
    onSurface = Color(0xFF191C21),
    surfaceVariant = AidroidColors.lightSurfaceVariant,
    onSurfaceVariant = Color(0xFF555C66),
    outline = Color(0xFF707782),
    outlineVariant = Color(0xFFD2D6DC),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val AidroidTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.85).sp),
    displayMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.65).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.55).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.35).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp, letterSpacing = (-0.15).sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.35.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.55.sp)
)

val AidroidShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(9.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(13.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(30.dp)
)
