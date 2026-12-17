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
import androidx.compose.ui.graphics.drawscope.rotate
import com.bicloglish.app.ui.theme.Arcade
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Star(val x: Float, val y: Float, val r: Float, val phase: Float, val speed: Float, val color: Color)

/** Deep-space backdrop: drifting nebula glows and twinkling stars. Static when [animate] is false. */
@Composable
fun StarfieldBackground(modifier: Modifier = Modifier, animate: Boolean = true) {
    val stars = remember {
        val random = Random(42)
        List(110) {
            val tint = when (random.nextInt(10)) {
                0 -> Arcade.Cyan
                1 -> Arcade.Magenta
                2 -> Arcade.Gold
                else -> Color.White
            }
            Star(random.nextFloat(), random.nextFloat(), 0.6f + random.nextFloat() * 1.8f, random.nextFloat() * 6.28f, 0.5f + random.nextFloat() * 2f, tint)
        }
    }
    val time = if (animate) {
        val transition = rememberInfiniteTransition(label = "sky")
        val t by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "t")
        t
    } else 0.25f

    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF0B0B26), Arcade.Night, Color(0xFF120A2A))))
        val w = size.width
        val h = size.height
        val a = time * 2 * PI.toFloat()
        nebula(Offset(w * (0.15f + 0.08f * sin(a)), h * (0.2f + 0.05f * cos(a))), w * 0.75f, Arcade.Magenta.copy(alpha = 0.16f))
        nebula(Offset(w * (0.9f + 0.06f * cos(a * 2)), h * (0.55f + 0.06f * sin(a))), w * 0.8f, Arcade.Cyan.copy(alpha = 0.12f))
        nebula(Offset(w * (0.4f + 0.1f * sin(a * 3)), h * (0.95f)), w * 0.7f, Arcade.Violet.copy(alpha = 0.12f))
        val density = this.density
        for (s in stars) {
            val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(s.phase + time * 2 * PI.toFloat() * 40f * s.speed / 2f))
            val y = (s.y + time * 0.08f * s.speed) % 1f
            drawCircle(s.color.copy(alpha = twinkle * 0.85f), s.r * density * 0.8f, Offset(s.x * w, y * h))
            if (s.r > 2f) drawCircle(s.color.copy(alpha = twinkle * 0.15f), s.r * density * 3f, Offset(s.x * w, y * h))
        }
    }
}

private fun DrawScope.nebula(center: Offset, radius: Float, color: Color) {
    drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center, radius), radius, center)
}

/**
 * A living flame. [intensity] 0 is a grey ember; it grows taller and hotter with the streak, up to 1.
 */
@Composable
fun StreakFlame(intensity: Float, modifier: Modifier = Modifier, animate: Boolean = true, cool: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "flame")
    val t by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "t")
    val time = if (animate) t else 0.3f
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
        val mid = if (cool) Arcade.Cyan else Arcade.Lava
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

/** Rotating light rays, behind level-ups and chest openings. */
@Composable
fun Sunburst(color: Color, modifier: Modifier = Modifier, rays: Int = 18) {
    val transition = rememberInfiniteTransition(label = "rays")
    val angle by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "a")
    Canvas(modifier) {
        val c = center
        val r = size.maxDimension
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0.12f), Color.Transparent), c, r * 0.45f), r * 0.45f, c)
        rotate(angle, c) {
            val step = 360f / rays
            for (k in 0 until rays) {
                val a0 = Math.toRadians((k * step).toDouble())
                val a1 = Math.toRadians((k * step + step * 0.45f).toDouble())
                val path = Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x + (cos(a0) * r).toFloat(), c.y + (sin(a0) * r).toFloat())
                    lineTo(c.x + (cos(a1) * r).toFloat(), c.y + (sin(a1) * r).toFloat())
                    close()
                }
                drawPath(path, Brush.radialGradient(listOf(color.copy(alpha = 0.32f), Color.Transparent), c, r * 0.6f))
            }
        }
    }
}
