package com.bicloglish.app.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.bicloglish.core.game.Rarity
import com.bicloglish.core.model.Language

/**
 * The app palette. Every colour has one job:
 *  - surfaces are opaque, so text never sits on the starfield;
 *  - [Primary] is the only "action" colour; languages own [Bikol] / [Tagalog] / [English];
 *  - [Gold] means rewards (XP, levels, chests) and nothing else;
 *  - [Success] / [Danger] are right / wrong.
 * Every accent reads at 5:1 or better as text on [Surface]. Filled accent buttons carry dark [Ink]
 * text (6:1 to 12:1); white on these accents would fail contrast.
 */
object Arcade {
    val Bg = Color(0xFF0E1024)
    val BgRaised = Color(0xFF13162E)
    val Surface = Color(0xFF181B36)
    val SurfaceHigh = Color(0xFF22264A)
    val Outline = Color(0xFF383D6E)
    /** Empty part of progress bars and rings: visible against both the backdrop and panels. */
    val Track = Color(0xFF2C3160)

    val Text = Color(0xFFF3F4FF)
    val TextDim = Color(0xFFAEB3D6)
    val TextFaint = Color(0xFF8A8FB8)
    val Ink = Color(0xFF12142B)

    val Primary = Color(0xFF6CA8FF)
    val Gold = Color(0xFFFFCB52)
    val Success = Color(0xFF4ADE80)
    val Danger = Color(0xFFFF6B7F)
    val Orange = Color(0xFFFF8F57)
    val Lilac = Color(0xFFC3B4FF)
    val Epic = Color(0xFFD29BFF)
    val Shield = Color(0xFF7CC8FF)
    val Teal = Color(0xFF34D6BE)

    val Bikol = Orange
    val Tagalog = Teal
    val English = Lilac

    // Particle palettes: effects only, never text.
    val sparkPalette = listOf(Primary, Gold, Success, Color.White)
    val goldPalette = listOf(Gold, Color(0xFFFFE28A), Orange, Color.White)
    val successPalette = listOf(Success, Color(0xFFB9FFCC), Color.White)
    val missPalette = listOf(Danger, Color(0xFFFF9DAA))
    val firePalette = listOf(Orange, Gold, Color(0xFFFF5A2E), Color(0xFFFFE28A))

    fun rarity(r: Rarity): Color = when (r) {
        Rarity.COMMON -> Color(0xFFB8C2E6)
        Rarity.RARE -> Primary
        Rarity.EPIC -> Epic
        Rarity.LEGENDARY -> Gold
    }

    fun rarityPalette(r: Rarity): List<Color> = when (r) {
        Rarity.COMMON -> listOf(rarity(r), Color.White)
        Rarity.RARE -> listOf(rarity(r), Color.White, Shield)
        Rarity.EPIC -> listOf(rarity(r), Color.White, Lilac)
        Rarity.LEGENDARY -> goldPalette
    }
}

fun Color.darken(f: Float): Color = lerp(this, Color.Black, f)
fun Color.lighten(f: Float): Color = lerp(this, Color.White, f)

/** WCAG contrast ratio between two opaque colours (1..21). */
fun contrast(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** The readable text colour on a filled [background]: dark ink or near-white, whichever contrasts more. */
fun onColor(background: Color): Color =
    if (contrast(Arcade.Ink, background) >= contrast(Arcade.Text, background)) Arcade.Ink else Arcade.Text

private val ArcadeColors = darkColorScheme(
    primary = Arcade.Primary,
    onPrimary = Arcade.Ink,
    primaryContainer = Color(0xFF233A66),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Arcade.Orange,
    onSecondary = Arcade.Ink,
    secondaryContainer = Color(0xFF2C4170),
    onSecondaryContainer = Color(0xFFE3ECFF),
    tertiary = Arcade.Teal,
    onTertiary = Arcade.Ink,
    tertiaryContainer = Color(0xFF15433D),
    onTertiaryContainer = Color(0xFFC4FFF4),
    error = Arcade.Danger,
    onError = Arcade.Ink,
    errorContainer = Color(0xFF4D1C25),
    onErrorContainer = Color(0xFFFFD9DE),
    background = Arcade.Bg,
    onBackground = Arcade.Text,
    surface = Arcade.Bg,
    onSurface = Arcade.Text,
    surfaceVariant = Arcade.SurfaceHigh,
    onSurfaceVariant = Arcade.TextDim,
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Arcade.Bg,
    surfaceContainerLow = Arcade.Surface,
    surfaceContainer = Arcade.Surface,
    surfaceContainerHigh = Arcade.SurfaceHigh,
    surfaceContainerHighest = Color(0xFF2B3058),
    outline = Arcade.Outline,
    outlineVariant = Color(0xFF2A2E55),
    inverseSurface = Arcade.Text,
    inverseOnSurface = Arcade.Bg,
    inversePrimary = Color(0xFF2B5BAA),
    scrim = Color(0xFF000000),
)

/** Always dark: the game effects are designed for a dark backdrop. */
@Composable
fun BicLogLishTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ArcadeColors, typography = ArcadeTypography) {
        // Transparent scaffolds can't infer a content colour; without this, text falls back to black.
        CompositionLocalProvider(LocalContentColor provides Arcade.Text, content = content)
    }
}

/** One colour per language across the whole app. */
fun languageColor(language: Language): Color = when (language) {
    Language.ENGLISH -> Arcade.English
    Language.BIKOL -> Arcade.Bikol
    Language.TAGALOG -> Arcade.Tagalog
}
