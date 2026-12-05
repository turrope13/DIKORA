package ru.dikora.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = DikoraPalette.ForestGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8D7),
    onPrimaryContainer = DikoraPalette.ForestGreen,
    secondary = DikoraPalette.NatureGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3EBD8),
    onSecondaryContainer = Color(0xFF1C3923),
    tertiary = DikoraPalette.LimeAccent,
    onTertiary = DikoraPalette.ForestGreen,
    background = DikoraPalette.WarmIvory,
    onBackground = DikoraPalette.DeepInk,
    surface = DikoraPalette.LightSurface,
    onSurface = DikoraPalette.DeepInk,
    surfaceVariant = Color(0xFFE7E8DB),
    onSurfaceVariant = DikoraPalette.MutedGreen,
    outline = DikoraPalette.LightBorder,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9FC7A8),
    onPrimary = DikoraPalette.ForestGreen,
    primaryContainer = Color(0xFF294B36),
    onPrimaryContainer = Color(0xFFD4E9D6),
    secondary = Color(0xFF9CCA68),
    onSecondary = Color(0xFF20351E),
    secondaryContainer = Color(0xFF354B2B),
    onSecondaryContainer = Color(0xFFD9EAC3),
    tertiary = DikoraPalette.LimeAccent,
    onTertiary = DikoraPalette.ForestGreen,
    background = DikoraPalette.DarkBackground,
    onBackground = Color(0xFFE5E9DF),
    surface = DikoraPalette.DarkSurface,
    onSurface = Color(0xFFE5E9DF),
    surfaceVariant = Color(0xFF29382E),
    onSurfaceVariant = Color(0xFFC2CCBF),
    outline = Color(0xFF68766A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val SystemTypography = Typography().withDikoraSystemFonts()
private val DikoraShapes = Shapes(
    small = DikoraTokens.controlRadius,
    medium = DikoraTokens.cardRadius,
    large = DikoraTokens.heroRadius
)

private fun Typography.withDikoraSystemFonts() = copy(
    displayLarge = displayLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    displayMedium = displayMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold),
    displaySmall = displaySmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold),
    headlineLarge = headlineLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineMedium = headlineMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    headlineSmall = headlineSmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    titleLarge = titleLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    titleMedium = titleMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    titleSmall = titleSmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    bodyLarge = bodyLarge.copy(fontFamily = FontFamily.SansSerif),
    bodyMedium = bodyMedium.copy(fontFamily = FontFamily.SansSerif),
    bodySmall = bodySmall.copy(fontFamily = FontFamily.SansSerif),
    labelLarge = labelLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium),
    labelMedium = labelMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium),
    labelSmall = labelSmall.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium)
)

@Composable
fun DikoraTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = SystemTypography,
        shapes = DikoraShapes,
        content = content
    )
}
