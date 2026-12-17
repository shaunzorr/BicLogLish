package com.bicloglish.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.bicloglish.app.R

/** Chunky display face for titles, numbers and celebrations (Lilita One, OFL). */
val Display = FontFamily(Font(R.font.lilita_one, FontWeight.Normal))

/** Rounded, friendly UI face (Fredoka, OFL), static instances of the variable font. */
val Rounded = FontFamily(
    Font(R.font.fredoka_regular, FontWeight.Normal),
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
)

private fun display(size: Int, line: Int) = TextStyle(fontFamily = Display, fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.5.sp)
private fun rounded(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Rounded, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

val ArcadeTypography = Typography(
    displayLarge = display(57, 64),
    displayMedium = display(45, 52),
    displaySmall = display(36, 44),
    headlineLarge = display(32, 40),
    headlineMedium = display(28, 36),
    headlineSmall = display(24, 32),
    titleLarge = display(22, 28),
    titleMedium = rounded(17, 24, FontWeight.SemiBold),
    titleSmall = rounded(15, 20, FontWeight.SemiBold),
    bodyLarge = rounded(17, 24),
    bodyMedium = rounded(15, 21),
    bodySmall = rounded(13, 18),
    labelLarge = rounded(15, 20, FontWeight.SemiBold),
    labelMedium = rounded(13, 16, FontWeight.Medium),
    labelSmall = rounded(11, 16, FontWeight.Medium),
)

/** Big neon numbers and banners: the display face with a soft coloured glow. */
fun glowStyle(size: Int, glow: Color, blur: Float = 24f) = TextStyle(
    fontFamily = Display,
    fontSize = size.sp,
    lineHeight = (size * 1.1f).sp,
    shadow = Shadow(color = glow, blurRadius = blur),
)
