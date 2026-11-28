package com.gemini.voicetype.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// CADENCE BRAND — neutrals + one listening accent (Material seed #006A6A)
// No Electric Cyan, Radiant Violet, Google four-color, or rainbow AI gradients.
// =============================================================================
val CadenceAccent = Color(0xFF006A6A)
val CadenceAccentBright = Color(0xFF4ECBC4)
val CadenceOnAccent = Color(0xFFFFFFFF)
val CadenceError = Color(0xFFB3261E)

// =============================================================================
// DARK — premium near-black + Material on-surface
// =============================================================================
val DarkSurfaceBackground = Color(0xFF0E0E10)
val DarkSurfaceDim = Color(0xFF0E0E10)
val DarkSurfaceContainerLowest = Color(0xFF1C1B1F)
val DarkSurfaceContainerLow = Color(0xFF222126)
val DarkSurfaceContainer = Color(0xFF222126)
val DarkSurfaceContainerHigh = Color(0xFF2B2A30)
val DarkSurfaceContainerHighest = Color(0xFF36353B)

val DarkTextPrimary = Color(0xFFE6E1E5)
val DarkTextSecondary = Color(0xFFCAC4D0)
val DarkTextMuted = Color(0xFF938F99)
val DarkOutlineSubtle = Color(0x14FFFFFF)
val DarkBorderSubtle = Color(0xFF2F2E33)

// =============================================================================
// LIGHT — Material baseline paper
// =============================================================================
val LightSurfaceBackground = Color(0xFFF7FAFA)
val LightSurfaceDim = Color(0xFFF2F6F6)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFFFFFFF)
val LightSurfaceContainer = Color(0xFFF2F6F6)
val LightSurfaceContainerHigh = Color(0xFFE8EEEE)
val LightSurfaceContainerHighest = Color(0xFFDDE6E6)

val LightTextPrimary = Color(0xFF1C1B1F)
val LightTextSecondary = Color(0xFF3F4A4A)
val LightTextMuted = Color(0xFF6B7575)
val LightOutlineSubtle = Color(0x14000000)
val LightBorderSubtle = Color(0xFFD9E3E3)

// =============================================================================
// COMPAT — old names resolve to the single accent (no second hue)
// =============================================================================
val CadenceElectricCyan = CadenceAccentBright
val CadenceRadiantViolet = CadenceAccent
val CadenceNeonEmerald = CadenceAccentBright
val CadenceSolarAmber = CadenceAccentBright
val CadenceCrimson = CadenceError

val SurfaceOledBlack = DarkSurfaceBackground
val SurfaceVoid = DarkSurfaceDim
val SurfaceContainerLowest = DarkSurfaceContainerLowest
val SurfaceContainerLow = DarkSurfaceContainerLow
val SurfaceContainer = DarkSurfaceContainer
val SurfaceContainerHigh = DarkSurfaceContainerHigh
val SurfaceContainerHighest = DarkSurfaceContainerHighest

val OutlineSubtle = DarkOutlineSubtle
val OutlineGlow = Color(0x334ECBC4)
val BorderSubtle = DarkBorderSubtle

val GeminiElectricBlue = CadenceAccent
val GeminiAuroraCyan = CadenceAccentBright
val GeminiCosmicPurple = CadenceAccentBright
val GeminiSolarPink = CadenceError
val GeminiRadiantAmber = CadenceAccentBright
val GeminiEmerald = CadenceAccentBright

val TextPrimary = DarkTextPrimary
val TextSecondary = DarkTextSecondary
val TextMuted = DarkTextMuted

val BgDark = SurfaceOledBlack
val SurfaceDark = SurfaceContainerLowest
val SurfaceCard = SurfaceContainer
val GeminiBlue = GeminiElectricBlue
val GeminiPurple = GeminiCosmicPurple
val GeminiCyan = GeminiAuroraCyan
val GeminiPink = GeminiSolarPink
val GeminiAmber = GeminiRadiantAmber
val AccentPillActive = SurfaceContainerHigh
val AccentPillInactive = SurfaceContainerLow
