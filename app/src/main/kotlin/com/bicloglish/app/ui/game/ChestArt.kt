package com.bicloglish.app.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.bicloglish.app.ui.theme.Arcade

private val WoodLight = Color(0xFFB0662E)
private val WoodDark = Color(0xFF6B3514)
private val GoldLight = Color(0xFFFFE28A)

/** Treasure chest body (the bottom box), drawn in code so it scales crisply. */
@Composable
fun ChestBody(modifier: Modifier = Modifier, glow: Float = 0f) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (glow > 0f) {
            drawCircle(Brush.radialGradient(listOf(Arcade.Gold.copy(alpha = 0.6f * glow), Color.Transparent), Offset(w / 2, 0f), w), w, Offset(w / 2, 0f))
        }
        val r = CornerRadius(w * 0.06f)
        drawRoundRect(Brush.verticalGradient(listOf(WoodLight, WoodDark)), cornerRadius = r)
        // Planks.
        for (k in 1..2) drawLine(WoodDark.copy(alpha = 0.6f), Offset(0f, h * k / 3f), Offset(w, h * k / 3f), strokeWidth = h * 0.025f)
        goldBand(Offset(w * 0.1f, 0f), Size(w * 0.1f, h))
        goldBand(Offset(w * 0.8f, 0f), Size(w * 0.1f, h))
        drawRoundRect(Brush.verticalGradient(listOf(GoldLight, Arcade.Gold)), Offset(0f, 0f), Size(w, h * 0.1f), cornerRadius = r)
        // Lock plate.
        val plate = Size(w * 0.18f, h * 0.38f)
        drawRoundRect(Brush.verticalGradient(listOf(GoldLight, Arcade.Gold, Color(0xFFB8860B))), Offset(w / 2 - plate.width / 2, h * 0.08f), plate, CornerRadius(w * 0.03f))
        drawCircle(Color(0xFF3A1E08), w * 0.025f, Offset(w / 2, h * 0.24f))
        drawRect(Color(0xFF3A1E08), Offset(w / 2 - w * 0.008f, h * 0.24f), Size(w * 0.016f, h * 0.1f))
        drawRoundRect(Color.Black.copy(alpha = 0.35f), cornerRadius = r, style = Stroke(width = w * 0.015f))
    }
}

/** The domed lid. Draw it above [ChestBody]; it lifts and flies when the chest opens. */
@Composable
fun ChestLid(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val dome = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.45f)
            cubicTo(0f, -h * 0.12f, w, -h * 0.12f, w, h * 0.45f)
            lineTo(w, h)
            close()
        }
        drawPath(dome, Brush.verticalGradient(listOf(Color(0xFFC97A3A), WoodLight, WoodDark)))
        goldBand(Offset(w * 0.1f, h * 0.05f), Size(w * 0.1f, h * 0.95f))
        goldBand(Offset(w * 0.8f, h * 0.05f), Size(w * 0.1f, h * 0.95f))
        drawRoundRect(Brush.verticalGradient(listOf(GoldLight, Arcade.Gold)), Offset(0f, h * 0.86f), Size(w, h * 0.14f), CornerRadius(w * 0.03f))
        drawPath(dome, Color.Black.copy(alpha = 0.35f), style = Stroke(width = w * 0.015f))
        // Highlight.
        drawArc(Color.White.copy(alpha = 0.25f), 200f, 60f, false, Offset(w * 0.15f, h * 0.12f), Size(w * 0.7f, h * 0.9f), style = Stroke(width = w * 0.025f))
    }
}

private fun DrawScope.goldBand(topLeft: Offset, size: Size) {
    drawRect(Brush.horizontalGradient(listOf(Color(0xFFB8860B), GoldLight, Arcade.Gold, Color(0xFFB8860B)), topLeft.x, topLeft.x + size.width), topLeft, size)
}
