package com.gemini.voicetype.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class CadenceColorTokens(
    val isDark: Boolean,
    val surfaceBackground: Color,
    val surfaceDim: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val borderSubtle: Color,
    val outlineSubtle: Color,
    /** Solid accent (icons, selected text, focus). */
    val accent: Color,
    /** The AI gradient, leading edge first. */
    val gradient: List<Color>,
    val error: Color,
    val accentCrimson: Color,
    val selectedPillBackground: Color,
    val selectedPillText: Color,
    val unselectedPillText: Color,
    val chipTrackBackground: Color,
    val cardBorder: Color
)

private val DarkTokens = CadenceColorTokens(
    isDark = true,
    surfaceBackground = DarkSurfaceBackground,
    surfaceDim = DarkSurfaceDim,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textMuted = DarkTextMuted,
    borderSubtle = DarkBorderSubtle,
    outlineSubtle = DarkOutlineSubtle,
    accent = AccentOnDark,
    gradient = DuskGradient,
    error = CadenceErrorOnDark,
    accentCrimson = CadenceErrorOnDark,
    selectedPillBackground = DarkSurfaceContainerHighest,
    selectedPillText = AccentOnDark,
    unselectedPillText = DarkTextSecondary,
    chipTrackBackground = DarkSurfaceContainerLow,
    cardBorder = DarkBorderSubtle
)

private val LightTokens = CadenceColorTokens(
    isDark = false,
    surfaceBackground = LightSurfaceBackground,
    surfaceDim = LightSurfaceDim,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textMuted = LightTextMuted,
    borderSubtle = LightBorderSubtle,
    outlineSubtle = LightOutlineSubtle,
    accent = AccentOnLight,
    gradient = DuskGradient,
    error = CadenceError,
    accentCrimson = CadenceError,
    selectedPillBackground = LightTextPrimary,
    selectedPillText = Color.White,
    unselectedPillText = LightTextSecondary,
    chipTrackBackground = LightSurfaceContainer,
    cardBorder = LightBorderSubtle
)

val LocalCadenceColors = staticCompositionLocalOf { DarkTokens }

private val DarkColorScheme = darkColorScheme(
    primary = AccentOnDark,
    secondary = AccentOnDark,
    tertiary = DuskLilac,
    error = CadenceErrorOnDark,
    background = DarkSurfaceBackground,
    surface = DarkSurfaceContainerLow,
    surfaceVariant = DarkSurfaceContainer,
    onPrimary = Color(0xFF1B1446),
    onSecondary = Color(0xFF1B1446),
    onBackground = DarkTextPrimary,
    onSurface = DarkTextPrimary,
    onSurfaceVariant = DarkTextSecondary
)

private val LightColorScheme = lightColorScheme(
    primary = AccentOnLight,
    secondary = AccentOnLight,
    tertiary = DuskViolet,
    error = CadenceError,
    background = LightSurfaceBackground,
    surface = LightSurfaceContainerLow,
    surfaceVariant = LightSurfaceContainer,
    onPrimary = CadenceOnAccent,
    onSecondary = CadenceOnAccent,
    onBackground = LightTextPrimary,
    onSurface = LightTextPrimary,
    onSurfaceVariant = LightTextSecondary
)

@Composable
fun CadenceTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalCadenceColors provides if (isDark) DarkTokens else LightTokens) {
        MaterialTheme(
            colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
            typography = CadenceTypography,
            content = content
        )
    }
}
