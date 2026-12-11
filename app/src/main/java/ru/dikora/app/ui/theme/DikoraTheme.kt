package ru.dikora.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ru.dikora.app.R

private val LightColors = lightColorScheme(
    primary = DikoraPalette.ForestGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEAD9),
    onPrimaryContainer = DikoraPalette.ForestGreen,
    secondary = DikoraPalette.LakeBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EEDF),
    onSecondaryContainer = Color(0xFF173820),
    tertiary = Color(0xFF924B28),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE1B4),
    onTertiaryContainer = Color(0xFF342000),
    background = DikoraPalette.WarmIvory,
    onBackground = DikoraPalette.DeepInk,
    surface = DikoraPalette.LightSurface,
    onSurface = DikoraPalette.DeepInk,
    surfaceVariant = Color(0xFFE4E9DC),
    onSurfaceVariant = DikoraPalette.MutedGreen,
    outline = Color(0xFF788579),
    outlineVariant = DikoraPalette.LightBorder,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9F7F1),
    surfaceContainer = Color(0xFFF0EEE6),
    surfaceContainerHigh = Color(0xFFE9E9DF),
    surfaceContainerHighest = Color(0xFFE2E5DA),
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
    secondary = Color(0xFFA7CBE0),
    onSecondary = Color(0xFF082F45),
    secondaryContainer = Color(0xFF2E4628),
    onSecondaryContainer = Color(0xFFDCECC6),
    tertiary = Color(0xFFF1C58B),
    onTertiary = Color(0xFF432C0A),
    tertiaryContainer = Color(0xFF5C411C),
    onTertiaryContainer = Color(0xFFFFE1B4),
    background = DikoraPalette.DarkBackground,
    onBackground = Color(0xFFE8ECE5),
    surface = DikoraPalette.DarkSurface,
    onSurface = Color(0xFFE8ECE5),
    surfaceVariant = DikoraPalette.DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFA4B5A5),
    outline = Color(0xFF899D8D),
    outlineVariant = Color(0xFF425648),
    surfaceContainerLowest = Color(0xFF0B120E),
    surfaceContainerLow = DikoraPalette.DarkSurface,
    surfaceContainer = Color(0xFF1B2920),
    surfaceContainerHigh = DikoraPalette.DarkElevatedSurface,
    surfaceContainerHighest = DikoraPalette.DarkSurfaceVariant,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

object DikoraFontFamily {
    val Heading: FontFamily = variableFontFamily(
        R.font.manrope, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold
    )
    val Body: FontFamily = variableFontFamily(
        R.font.inter, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold
    )
}

@OptIn(ExperimentalTextApi::class)
private fun variableFontFamily(resourceId: Int, vararg weights: FontWeight): FontFamily =
    FontFamily(weights.map { weight ->
        Font(
            resId = resourceId,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
        )
    })

private val DalveterTypography = Typography().withDalveterFonts()
private val DikoraShapes = Shapes(
    small = DikoraTokens.controlRadius,
    medium = DikoraTokens.cardRadius,
    large = DikoraTokens.heroRadius
)

private fun Typography.withDalveterFonts() = copy(
    displayLarge = displayLarge.copy(fontSize = 36.sp, lineHeight = 44.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    displayMedium = displayMedium.copy(fontSize = 32.sp, lineHeight = 40.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    displaySmall = displaySmall.copy(fontSize = 28.sp, lineHeight = 36.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold),
    headlineLarge = headlineLarge.copy(fontSize = 26.sp, lineHeight = 34.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineMedium = headlineMedium.copy(fontSize = 24.sp, lineHeight = 32.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    headlineSmall = headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold),
    titleLarge = titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.Bold, letterSpacing = 0.15.sp),
    titleMedium = titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    titleSmall = titleSmall.copy(fontSize = 14.sp, lineHeight = 20.sp, fontFamily = DikoraFontFamily.Heading, fontWeight = FontWeight.SemiBold),
    bodyLarge = bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp, fontFamily = DikoraFontFamily.Body, letterSpacing = 0.2.sp),
    bodyMedium = bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp, fontFamily = DikoraFontFamily.Body, letterSpacing = 0.2.sp),
    bodySmall = bodySmall.copy(fontSize = 12.sp, lineHeight = 18.sp, fontFamily = DikoraFontFamily.Body, letterSpacing = 0.15.sp),
    labelLarge = labelLarge.copy(fontSize = 14.sp, lineHeight = 20.sp, fontFamily = DikoraFontFamily.Body, fontWeight = FontWeight.SemiBold, letterSpacing = 0.15.sp),
    labelMedium = labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, fontFamily = DikoraFontFamily.Body, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    labelSmall = labelSmall.copy(fontSize = 11.sp, lineHeight = 16.sp, fontFamily = DikoraFontFamily.Body, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp)
)

@Composable
fun DikoraTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = DalveterTypography,
        shapes = DikoraShapes,
        content = content
    )
}
