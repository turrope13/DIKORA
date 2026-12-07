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
    primaryContainer = Color(0xFFDCEAD9),
    onPrimaryContainer = DikoraPalette.ForestGreen,
    secondary = DikoraPalette.NatureGreen,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EEDF),
    onSecondaryContainer = Color(0xFF173820),
    tertiary = DikoraPalette.LimeAccent,
    onTertiary = DikoraPalette.ForestGreen,
    background = DikoraPalette.WarmIvory,
    onBackground = DikoraPalette.DeepInk,
    surface = DikoraPalette.LightSurface,
    onSurface = DikoraPalette.DeepInk,
    surfaceVariant = Color(0xFFE4E9DC),
    onSurfaceVariant = DikoraPalette.MutedGreen,
    outline = DikoraPalette.LightBorder,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA5D4AB),
    onPrimary = Color(0xFF0A281A),
    primaryContainer = Color(0xFF1C3A2A),
    onPrimaryContainer = Color(0xFFD4EED8),
    secondary = Color(0xFFA8D572),
    onSecondary = Color(0xFF1B3618),
    secondaryContainer = Color(0xFF2E4628),
    onSecondaryContainer = Color(0xFFDCECC6),
    tertiary = DikoraPalette.LimeAccent,
    onTertiary = DikoraPalette.ForestGreen,
    background = DikoraPalette.DarkBackground,
    onBackground = Color(0xFFE8ECE5),
    surface = DikoraPalette.DarkSurface,
    onSurface = Color(0xFFE8ECE5),
    surfaceVariant = DikoraPalette.DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFA4B5A5),
    outline = Color(0xFF425648),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

object DikoraFontFamily {
    /**
     * Primary font family for headings (display, headline, title).
     * Configured with high-quality system Sans-Serif fallback.
     * When local Manrope font binaries are packaged into res/font,
     * this family can be declared as FontFamily(Font(R.font.manrope_bold, FontWeight.Bold), ...)
     * without changing any screen code.
     */
    val Heading: FontFamily = FontFamily.SansSerif

    /**
     * Primary font family for body, captions and controls (body, label).
     * Configured with high-quality system Sans-Serif fallback.
     * When local Inter font binaries are packaged into res/font,
     * this family can be declared as FontFamily(Font(R.font.inter_regular), ...)
     * without changing any screen code.
     */
    val Body: FontFamily = FontFamily.SansSerif
}

private val SystemTypography = Typography().withDikoraSystemFonts()
private val DikoraShapes = Shapes(
    small = DikoraTokens.controlRadius,
    medium = DikoraTokens.cardRadius,
    large = DikoraTokens.heroRadius
)

private fun Typography.withDikoraSystemFonts() = copy(
    displayLarge = displayLarge.copy(fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    displayMedium = displayMedium.copy(fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    displaySmall = displaySmall.copy(fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold),
    headlineLarge = headlineLarge.copy(fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineMedium = headlineMedium.copy(fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    headlineSmall = headlineSmall.copy(fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold),
    titleLarge = titleLarge.copy(fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = 0.15.sp),
    titleMedium = titleMedium.copy(fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    titleSmall = titleSmall.copy(fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold),
    bodyLarge = bodyLarge.copy(fontFamily = DikoraFontFamily.Body, letterSpacing = 0.25.sp),
    bodyMedium = bodyMedium.copy(fontFamily = DikoraFontFamily.Body, letterSpacing = 0.25.sp),
    bodySmall = bodySmall.copy(fontFamily = DikoraFontFamily.Body, letterSpacing = 0.4.sp),
    labelLarge = labelLarge.copy(fontFamily = DikoraFontFamily.Body, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
    labelMedium = labelMedium.copy(fontFamily = DikoraFontFamily.Body, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
    labelSmall = labelSmall.copy(fontFamily = DikoraFontFamily.Body, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp)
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
