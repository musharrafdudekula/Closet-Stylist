package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light palette tokens (matching §2.1 oklch specs)
val LightBackground = Color(0xFFFBF7F7)
val LightForeground = Color(0xFF12161F)
val LightCard = Color(0xFFFFFFFF)
val LightPrimary = Color(0xFFD81B49)
val LightPrimaryForeground = Color(0xFFFCFCFC)
val LightSecondary = Color(0xFFECE9E2)
val LightSecondaryForeground = Color(0xFF1E212B)
val LightMuted = Color(0xFFECE9E2)
val LightMutedForeground = Color(0xFF5F636F)
val LightAccent = Color(0xFFFFE8E9)
val LightAccentForeground = Color(0xFF97032E)
val LightSurface = Color(0xFFFBFAF7)
val LightDestructive = Color(0xFFD8151E)
val LightDestructiveForeground = Color(0xFFFBFAF6)
val LightBorder = Color(0xFFE1DED7)
val LightInput = Color(0xFFDBD7CF)
val LightScrim = Color(0x7312161F)
val LightMascotFur = Color(0xFFEDC09D)
val LightMascotFurLight = Color(0xFFFBECD9)
val LightMascotInk = Color(0xFF33211B)
val LightMascotPink = Color(0xFFF59AA1)

// Dark palette tokens (matching §2.1 oklch specs)
val DarkBackground = Color(0xFF0E0D0D)
val DarkForeground = Color(0xFFF7F4F4)
val DarkCard = Color(0xFF1E1B1B)
val DarkPrimary = Color(0xFFFF4F6D)
val DarkPrimaryForeground = Color(0xFF110C0C)
val DarkSecondary = Color(0xFF2B2828)
val DarkSecondaryForeground = Color(0xFFF3F2ED)
val DarkMuted = Color(0xFF2B2828)
val DarkMutedForeground = Color(0xFFAEA9A9)
val DarkAccent = Color(0xFF402124)
val DarkAccentForeground = Color(0xFFFAC9CC)
val DarkSurface = Color(0xFF171516)
val DarkDestructive = Color(0xFFF45152)
val DarkDestructiveForeground = Color(0xFFFCFCF9)
val DarkBorder = Color(0x1AFFFFFF)
val DarkInput = Color(0x29FFFFFF)
val DarkScrim = Color(0x99000000)
val DarkMascotFur = Color(0xFFEDD2B5)
val DarkMascotFurLight = Color(0xFFF9F1E3)
val DarkMascotInk = Color(0xFF33211B)
val DarkMascotPink = Color(0xFFF59AA1)

@Immutable
data class ClosetExtendedColors(
    val card: Color,
    val surface: Color,
    val muted: Color,
    val mutedForeground: Color,
    val accent: Color,
    val accentForeground: Color,
    val coral: Color,
    val coralForeground: Color,
    val border: Color,
    val inputBorder: Color,
    val scrim: Color,
    val destructive: Color,
    val destructiveForeground: Color,
    val mascotFur: Color,
    val mascotFurLight: Color,
    val mascotInk: Color,
    val mascotPink: Color,
    val isDark: Boolean,
)

val LightExtendedColors = ClosetExtendedColors(
    card = LightCard,
    surface = LightSurface,
    muted = LightMuted,
    mutedForeground = LightMutedForeground,
    accent = LightAccent,
    accentForeground = LightAccentForeground,
    coral = LightPrimary,
    coralForeground = LightPrimaryForeground,
    border = LightBorder,
    inputBorder = LightInput,
    scrim = LightScrim,
    destructive = LightDestructive,
    destructiveForeground = LightDestructiveForeground,
    mascotFur = LightMascotFur,
    mascotFurLight = LightMascotFurLight,
    mascotInk = LightMascotInk,
    mascotPink = LightMascotPink,
    isDark = false,
)

val DarkExtendedColors = ClosetExtendedColors(
    card = DarkCard,
    surface = DarkSurface,
    muted = DarkMuted,
    mutedForeground = DarkMutedForeground,
    accent = DarkAccent,
    accentForeground = DarkAccentForeground,
    coral = DarkPrimary,
    coralForeground = DarkPrimaryForeground,
    border = DarkBorder,
    inputBorder = DarkInput,
    scrim = DarkScrim,
    destructive = DarkDestructive,
    destructiveForeground = DarkDestructiveForeground,
    mascotFur = DarkMascotFur,
    mascotFurLight = DarkMascotFurLight,
    mascotInk = DarkMascotInk,
    mascotPink = DarkMascotPink,
    isDark = true,
)

val LocalClosetColors = staticCompositionLocalOf { LightExtendedColors }
