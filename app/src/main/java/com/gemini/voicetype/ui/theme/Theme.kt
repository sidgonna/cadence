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
    val accent: Color,
    val accentCyan: Color,
    val accentViolet: Color,
    val accentEmerald: Color,
    val accentAmber: Color,
    val accentCrimson: Color,
    val selectedPillBackground: Color,
    val selectedPillText: Color,
    val unselectedPillText: Color,
    val chipTrackBackground: Color,
    val cardBorder: Color
)

val LocalCadenceColors = staticCompositionLocalOf {
    CadenceColorTokens(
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
        accent = CadenceAccentBright,
        accentCyan = CadenceAccentBright,
        accentViolet = CadenceAccentBright,
        accentEmerald = CadenceAccentBright,
        accentAmber = CadenceAccentBright,
        accentCrimson = CadenceError,
        selectedPillBackground = DarkSurfaceContainerHigh,
        selectedPillText = CadenceAccentBright,
        unselectedPillText = DarkTextSecondary,
        chipTrackBackground = DarkSurfaceContainerLow,
        cardBorder = DarkBorderSubtle
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = CadenceAccentBright,
    secondary = CadenceAccentBright,
    tertiary = CadenceAccentBright,
    error = CadenceError,
    background = DarkSurfaceBackground,
    surface = DarkSurfaceContainerLow,
    surfaceVariant = DarkSurfaceContainer,
    onPrimary = CadenceOnAccent,
    onSecondary = CadenceOnAccent,
    onBackground = DarkTextPrimary,
    onSurface = DarkTextPrimary,
    onSurfaceVariant = DarkTextSecondary
)

private val LightColorScheme = lightColorScheme(
    primary = CadenceAccent,
    secondary = CadenceAccent,
    tertiary = CadenceAccent,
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
    val tokens = if (isDark) {
        CadenceColorTokens(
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
            accent = CadenceAccentBright,
            accentCyan = CadenceAccentBright,
            accentViolet = CadenceAccentBright,
            accentEmerald = CadenceAccentBright,
            accentAmber = CadenceAccentBright,
            accentCrimson = CadenceError,
            selectedPillBackground = DarkSurfaceContainerHigh,
            selectedPillText = CadenceAccentBright,
            unselectedPillText = DarkTextSecondary,
            chipTrackBackground = DarkSurfaceContainerLow,
            cardBorder = DarkBorderSubtle
        )
    } else {
        CadenceColorTokens(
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
            accent = CadenceAccent,
            accentCyan = CadenceAccent,
            accentViolet = CadenceAccent,
            accentEmerald = CadenceAccent,
            accentAmber = CadenceAccent,
            accentCrimson = CadenceError,
            selectedPillBackground = LightTextPrimary,
            selectedPillText = Color.White,
            unselectedPillText = LightTextSecondary,
            chipTrackBackground = LightSurfaceContainer,
            cardBorder = LightBorderSubtle
        )
    }

    CompositionLocalProvider(LocalCadenceColors provides tokens) {
        MaterialTheme(
            colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
            typography = CadenceTypography,
            content = content
        )
    }
}
