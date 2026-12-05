package ru.dikora.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Forest = Color(0xFF123D2B)
private val Nature = Color(0xFF367B35)
private val Lime = Color(0xFFA3CC35)
private val Ivory = Color(0xFFF1EEDD)
private val Ink = Color(0xFF18221C)
private val DarkSurface = Color(0xFF17251E)
private val DarkBackground = Color(0xFF101813)

private val LightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    secondary = Nature,
    onSecondary = Color.White,
    tertiary = Lime,
    onTertiary = Forest,
    background = Ivory,
    onBackground = Ink,
    surface = Color(0xFFFAF9F3),
    onSurface = Ink,
    surfaceVariant = Color(0xFFE7E8DB),
    onSurfaceVariant = Color(0xFF586258),
    outline = Color(0xFFBBC3B8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9FC7A8),
    onPrimary = Color(0xFF123D2B),
    secondary = Color(0xFF9CCA68),
    onSecondary = Color(0xFF20351E),
    tertiary = Lime,
    onTertiary = Forest,
    background = DarkBackground,
    onBackground = Color(0xFFE5E9DF),
    surface = DarkSurface,
    onSurface = Color(0xFFE5E9DF),
    surfaceVariant = Color(0xFF29382E),
    onSurfaceVariant = Color(0xFFC2CCBF),
    outline = Color(0xFF68766A)
)

@Composable
fun DikoraTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = MaterialTheme.typography,
        content = content
    )
}
