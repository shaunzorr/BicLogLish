package com.bicloglish.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.bicloglish.core.game.Rarity
import com.bicloglish.core.model.Language

/** The arcade palette: deep night-sky base, neon accents. */
object Arcade {
    val Night = Color(0xFF0A0A1F)
    val NightHigh = Color(0xFF12123A)
    val Panel = Color(0xFF17174A)
    val PanelHigh = Color(0xFF22225E)
    val Outline = Color(0xFF3A3A80)
    val Cyan = Color(0xFF00E5FF)
    val Magenta = Color(0xFFFF3D9A)
    val Gold = Color(0xFFFFC23D)
    val Lime = Color(0xFF4CFF7A)
    val Lava = Color(0xFFFF7A3D)
    val Violet = Color(0xFFB388FF)
    val Red = Color(0xFFFF4D6D)
    val Shield = Color(0xFF6EC8FF)
    val Text = Color(0xFFF2F2FF)
    val TextDim = Color(0xFFA9A9D6)

    val sparkPalette = listOf(Cyan, Magenta, Gold, Lime, Color.White)
    val goldPalette = listOf(Gold, Color(0xFFFFE28A), Lava, Color.White)
    val successPalette = listOf(Lime, Cyan, Color.White, Color(0xFFB9FFCC))
    val missPalette = listOf(Red, Color(0xFFFF8FA3))
    val firePalette = listOf(Lava, Gold, Color(0xFFFF4500), Color(0xFFFFE28A))

    fun rarity(r: Rarity): Color = when (r) {
        Rarity.COMMON -> Color(0xFF9BE7FF)
        Rarity.RARE -> Color(0xFF4D9BFF)
        Rarity.EPIC -> Color(0xFFC86BFF)
        Rarity.LEGENDARY -> Gold
    }

    fun rarityPalette(r: Rarity): List<Color> = when (r) {
        Rarity.COMMON -> listOf(rarity(r), Color.White, Cyan)
        Rarity.RARE -> listOf(rarity(r), Cyan, Color.White)
        Rarity.EPIC -> listOf(rarity(r), Magenta, Color.White, Violet)
        Rarity.LEGENDARY -> goldPalette + Magenta
    }
}

fun Color.darken(f: Float): Color = lerp(this, Color.Black, f)
fun Color.lighten(f: Float): Color = lerp(this, Color.White, f)

private val ArcadeColors = darkColorScheme(
    primary = Arcade.Cyan,
    onPrimary = Color(0xFF00222A),
    primaryContainer = Color(0xFF003B4A),
    onPrimaryContainer = Color(0xFFB8F6FF),
    secondary = Arcade.Lava,
    onSecondary = Color(0xFF2E1000),
    secondaryContainer = Color(0xFF5A2410),
    onSecondaryContainer = Color(0xFFFFDCCB),
    tertiary = Arcade.Violet,
    onTertiary = Color(0xFF21005D),
    tertiaryContainer = Color(0xFF3B2A6E),
    onTertiaryContainer = Color(0xFFEADDFF),
    error = Arcade.Red,
    onError = Color(0xFF3A0010),
    background = Arcade.Night,
    onBackground = Arcade.Text,
    surface = Arcade.Night,
    onSurface = Arcade.Text,
    surfaceVariant = Arcade.Panel,
    onSurfaceVariant = Arcade.TextDim,
    surfaceContainerLowest = Arcade.Night,
    surfaceContainerLow = Arcade.NightHigh,
    surfaceContainer = Arcade.Panel,
    surfaceContainerHigh = Arcade.PanelHigh,
    surfaceContainerHighest = Color(0xFF2B2B70),
    outline = Arcade.Outline,
    outlineVariant = Color(0xFF2A2A62),
    inverseSurface = Arcade.Text,
    inverseOnSurface = Arcade.Night,
)

/** Always the dark arcade look: the effects are designed for a dark sky. */
@Composable
fun BicLogLishTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ArcadeColors, typography = ArcadeTypography, content = content)
}

/** Consistent colour per language across the app: Bikol lava, Tagalog cyan, English violet. */
fun languageColor(language: Language): Color = when (language) {
    Language.ENGLISH -> Arcade.Violet
    Language.BIKOL -> Arcade.Lava
    Language.TAGALOG -> Arcade.Cyan
}
