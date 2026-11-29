package com.gemini.voicetype.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// CADENCE "DUSK" — calm neutrals + one AI gradient (indigo -> violet -> lilac).
// The gradient is energy, not decoration: it appears when Cadence is listening,
// writing, or confirming. At rest the board is quiet neutrals.
// Distinct from Google's blue/red/yellow/green brand colors on purpose.
// =============================================================================
val DuskIndigo = Color(0xFF3B45C4)
val DuskViolet = Color(0xFF7C5CFA)
val DuskLilac = Color(0xFFC9B6FF)
val DuskMist = Color(0xFFEDE6FF)

/** Gradient stops, leading edge first (sharp end) to tail (diffuse end). */
val DuskGradient = listOf(DuskIndigo, DuskViolet, DuskLilac, DuskMist)

/** Solid accent for text, icons and focus where a gradient would hurt legibility. */
val AccentOnLight = Color(0xFF4A3FD1) // 7.6:1 on white
val AccentOnDark = Color(0xFFB9A6FF) // 9.4:1 on #121218
val CadenceOnAccent = Color(0xFFFFFFFF)
val CadenceError = Color(0xFFB3261E)
val CadenceErrorOnDark = Color(0xFFF2B8B5)

// DARK — cool near-black, slight violet cast to sit with the gradient
val DarkSurfaceBackground = Color(0xFF0E0E13)
val DarkSurfaceDim = Color(0xFF0E0E13)
val DarkSurfaceContainerLowest = Color(0xFF121218) // keyboard board
val DarkSurfaceContainerLow = Color(0xFF17171E)
val DarkSurfaceContainer = Color(0xFF1C1C24)
val DarkSurfaceContainerHigh = Color(0xFF25252F) // keys
val DarkSurfaceContainerHighest = Color(0xFF30303B) // pressed / selected
val DarkTextPrimary = Color(0xFFECEAF3)
val DarkTextSecondary = Color(0xFFBDBACB)
val DarkTextMuted = Color(0xFF8E8B9C)
val DarkOutlineSubtle = Color(0x14FFFFFF)
val DarkBorderSubtle = Color(0xFF2C2C36)

// LIGHT — soft paper with the same cool cast
val LightSurfaceBackground = Color(0xFFF7F6FB)
val LightSurfaceDim = Color(0xFFEFEEF5)
val LightSurfaceContainerLowest = Color(0xFFFBFAFE) // keyboard board
val LightSurfaceContainerLow = Color(0xFFFFFFFF)
val LightSurfaceContainer = Color(0xFFF1F0F7)
val LightSurfaceContainerHigh = Color(0xFFEAE8F2) // keys
val LightSurfaceContainerHighest = Color(0xFFDDDAE9) // pressed / selected
val LightTextPrimary = Color(0xFF1B1A22)
val LightTextSecondary = Color(0xFF47455A)
val LightTextMuted = Color(0xFF6E6B80)
val LightOutlineSubtle = Color(0x14000000)
val LightBorderSubtle = Color(0xFFDCD9E6)
