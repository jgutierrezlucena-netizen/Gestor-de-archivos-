package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPalette

@Immutable
data class MiGestorAccentTokens(
    val primary: Color = EmeraldPrimary,
    val hover: Color = EmeraldHover,
    val soft: Color = EmeraldSoft,
    val folderAmber: Color = FolderAmber
)

val LocalMiGestorAccent = staticCompositionLocalOf { MiGestorAccentTokens() }

private fun buildLightColorScheme(accent: AccentPalette) = lightColorScheme(
    primary = Color(accent.primaryHex),
    onPrimary = Color.White,
    primaryContainer = Color(accent.softHex),
    onPrimaryContainer = Color(accent.primaryHex),
    secondary = Color(accent.hoverHex),
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceAlt,
    onSecondaryContainer = LightTextPrimary,
    tertiary = FolderAmber,
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceAlt,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = LightCard,
    surfaceContainerHigh = LightSurfaceAlt,
    surfaceContainerHighest = LightBorder,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = Rose500,
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF9F1239)
)

private fun buildDarkColorScheme(accent: AccentPalette) = darkColorScheme(
    primary = Color(accent.primaryHex),
    onPrimary = Color.White,
    primaryContainer = Color(accent.darkContainerHex),
    onPrimaryContainer = Color(accent.hoverHex),
    secondary = Color(accent.hoverHex),
    onSecondary = Color.White,
    secondaryContainer = Slate800,
    onSecondaryContainer = Color(accent.hoverHex),
    tertiary = FolderAmber,
    onTertiary = DarkAbyss,
    background = DarkAbyss,
    onBackground = Slate100,
    surface = Slate900,
    onSurface = Slate100,
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate400,
    surfaceContainerLowest = DarkAbyss,
    surfaceContainerLow = Slate900,
    surfaceContainer = Slate900,
    surfaceContainerHigh = Slate800,
    surfaceContainerHighest = Slate700,
    outline = Slate700,
    outlineVariant = Slate800,
    error = Rose500,
    onError = Color.White,
    errorContainer = Rose950,
    onErrorContainer = Rose500
)

val MiGestorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MiGestorTheme(
    darkTheme: Boolean = false,
    accentPalette: AccentPalette = AccentPalette.ESMERALDA,
    content: @Composable () -> Unit
) {
    val tokens = MiGestorAccentTokens(
        primary = Color(accentPalette.primaryHex),
        hover = Color(accentPalette.hoverHex),
        soft = if (darkTheme) Color(accentPalette.darkContainerHex) else Color(accentPalette.softHex),
        folderAmber = FolderAmber
    )
    CompositionLocalProvider(LocalMiGestorAccent provides tokens) {
        MaterialTheme(
            colorScheme = if (darkTheme) buildDarkColorScheme(accentPalette) else buildLightColorScheme(accentPalette),
            typography = Typography,
            shapes = MiGestorShapes,
            content = content
        )
    }
}
