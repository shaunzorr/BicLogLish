package com.bicloglish.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Offset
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
    headlineLarge = rounded(32, 40, FontWeight.Bold),
    headlineMedium = rounded(28, 36, FontWeight.Bold),
    headlineSmall = rounded(24, 32, FontWeight.Bold),
    titleLarge = display(22, 28),
    titleMedium = rounded(17, 24, FontWeight.SemiBold),
    titleSmall = rounded(15, 20, FontWeight.SemiBold),
    bodyLarge = rounded(17, 24),
    bodyMedium = rounded(15, 21),
    bodySmall = rounded(13, 18),
    labelLarge = rounded(15, 20, FontWeight.SemiBold),
    labelMedium = rounded(13, 16, FontWeight.Medium),
    labelSmall = rounded(12, 16, FontWeight.Medium),
)

/**
 * Big numbers and banners in the display face. No glow: glows blur the letterforms.
 * [overImagery] adds a tight dark drop shadow for text that sits on effects (sunbursts, particles).
 */
fun displayStyle(size: Int, overImagery: Boolean = false) = TextStyle(
    fontFamily = Display,
    fontSize = size.sp,
    lineHeight = (size * 1.15f).sp,
    shadow = if (overImagery) Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 3f), blurRadius = 6f) else null,
)

/** Small section labels ("DAILY QUESTS"): the UI face, bold, slightly tracked. Readable at small sizes. */
fun labelCaps(size: Int = 13) = TextStyle(
    fontFamily = Rounded,
    fontWeight = FontWeight.Bold,
    fontSize = size.sp,
    lineHeight = (size * 1.3f).sp,
    letterSpacing = 0.8.sp,
)

/** The word being studied, on cards: the UI face at headline size, which reads better than the display face for spelling. */
val WordStyle = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp)
