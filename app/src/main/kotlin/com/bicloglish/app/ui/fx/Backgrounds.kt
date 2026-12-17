package com.bicloglish.app.ui.fx

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.bicloglish.app.ui.theme.Arcade
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Star(val x: Float, val y: Float, val r: Float, val alpha: Float)

/**
 * The app backdrop: a flat deep-navy gradient with a few faint, static stars. Nothing moves, so it
 * never competes with content; every panel on top of it is opaque.
 */
@Composable
fun StarfieldBackground(modifier: Modifier = Modifier) {
    val stars = remember {
        val random = Random(42)
        List(60) { Star(random.nextFloat(), random.nextFloat(), 0.5f + random.nextFloat() * 1.1f, 0.12f + random.nextFloat() * 0.25f) }
    }
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Arcade.Bg, Arcade.BgRaised)))
        for (s in stars) drawCircle(Color.White.copy(alpha = s.alpha), s.r * density, Offset(s.x * size.width, s.y * size.height))
    }
}

/**
 * A flame. [intensity] 0 is a grey ember; it grows taller and hotter with the streak, up to 1.
 * Static unless [animate] (only the daily-goal celebration flickers).
 */
@Composable
fun StreakFlame(intensity: Float, modifier: Modifier = Modifier, animate: Boolean = false, cool: Boolean = false) {
    val time = if (animate) {
        val transition = rememberInfiniteTransition(label = "flame")
        val t by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "t")
        t
    } else 0.3f
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val base = Offset(w / 2, h * 0.95f)
        if (intensity <= 0f) {
            drawCircle(Color(0xFF55557A), w * 0.16f, Offset(w / 2, h * 0.82f))
            drawCircle(Color(0xFF8A8AB0).copy(alpha = 0.5f), w * 0.08f, Offset(w / 2, h * 0.8f))
            return@Canvas
        }
        val i = intensity.coerceIn(0.15f, 1f)
        val outer = if (cool) Arcade.Shield else Color(0xFFFF3D1F)
        val mid = if (cool) Arcade.Primary else Arcade.Orange
        val inner = if (cool) Color.White else Arcade.Gold
        val phase = time * 2 * PI.toFloat()
        drawCircle(Brush.radialGradient(listOf(mid.copy(alpha = 0.35f * i), Color.Transparent), base.copy(y = h * 0.6f), w * 0.7f), w * 0.7f, base.copy(y = h * 0.6f))
        drawFlameLayer(base, w * 0.42f, h * (0.55f + 0.38f * i), phase, outer, 1f)
        drawFlameLayer(base, w * 0.30f, h * (0.42f + 0.30f * i), phase * 1.3f + 1f, mid, 1f)
        drawFlameLayer(base, w * 0.17f, h * (0.28f + 0.2f * i), phase * 1.7f + 2f, inner, 1f)
    }
}

private fun DrawScope.drawFlameLayer(base: Offset, halfWidth: Float, height: Float, phase: Float, color: Color, alpha: Float) {
    val sway = sin(phase) * halfWidth * 0.25f
    val sway2 = sin(phase * 2 + 1) * halfWidth * 0.15f
    val tip = Offset(base.x + sway + sway2, base.y - height)
    val path = Path().apply {
        moveTo(base.x - halfWidth, base.y - halfWidth * 0.6f)
        cubicTo(
            base.x - halfWidth * 1.1f, base.y - height * 0.45f,
            tip.x - halfWidth * 0.35f + sway2, base.y - height * 0.75f,
            tip.x, tip.y,
        )
        cubicTo(
            tip.x + halfWidth * 0.45f - sway2, base.y - height * 0.7f,
            base.x + halfWidth * 1.1f, base.y - height * 0.4f,
            base.x + halfWidth, base.y - halfWidth * 0.6f,
        )
        // Rounded bottom.
        cubicTo(
            base.x + halfWidth * 0.9f, base.y + halfWidth * 0.1f,
            base.x - halfWidth * 0.9f, base.y + halfWidth * 0.1f,
            base.x - halfWidth, base.y - halfWidth * 0.6f,
        )
        close()
    }
    drawPath(path, Brush.verticalGradient(listOf(color.copy(alpha = 0f), color.copy(alpha = alpha), color), startY = tip.y, endY = base.y), blendMode = BlendMode.Plus)
}

/** Still light rays, behind level-ups and chest openings. */
@Composable
fun Sunburst(color: Color, modifier: Modifier = Modifier, rays: Int = 18) {
    Canvas(modifier) {
        val c = center
        val r = size.maxDimension
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.08f), Color.Transparent), c, r * 0.45f), r * 0.45f, c)
        val step = 360f / rays
        run {
            for (k in 0 until rays) {
                val a0 = Math.toRadians((k * step).toDouble())
                val a1 = Math.toRadians((k * step + step * 0.45f).toDouble())
                val path = Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x + (cos(a0) * r).toFloat(), c.y + (sin(a0) * r).toFloat())
                    lineTo(c.x + (cos(a1) * r).toFloat(), c.y + (sin(a1) * r).toFloat())
                    close()
                }
                drawPath(path, Brush.radialGradient(listOf(color.copy(alpha = 0.18f), Color.Transparent), c, r * 0.6f))
            }
        }
    }
}
