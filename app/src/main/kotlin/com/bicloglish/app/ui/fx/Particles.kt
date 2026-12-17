package com.bicloglish.app.ui.fx

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class ParticleKind { SPARK, GLOW, STAR, RING, CONFETTI, ORB, EMBER }

/** One particle. Mutable on purpose: thousands of updates a second, no allocation. */
class Particle(
    var kind: ParticleKind,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var color: Color,
    var life: Float,
    var gravity: Float = 0f,
    var drag: Float = 0.98f,
    var rotation: Float = 0f,
    var spin: Float = 0f,
) {
    var age = 0f
    val maxLife = life
    val progress: Float get() = (age / maxLife).coerceIn(0f, 1f)

    // Orbs fly along a curve from (x0, y0) to a target and report when they land.
    var x0 = 0f
    var y0 = 0f
    var cx = 0f
    var cy = 0f
    var tx = 0f
    var ty = 0f
    var onArrive: (() -> Unit)? = null
}

/** Ready-made bursts. Sizes are in px; callers scale by density. */
enum class BurstPreset { CORRECT, PERFECT, MISS, COMBO, LEVEL_UP, CHEST, ACHIEVEMENT, EMBERS }

/**
 * A small particle engine: spawn, step physics, draw with additive glow. Owned by [FxController]
 * and drawn by [FxLayer]. Not thread-safe: touched only from the main thread.
 */
class ParticleSystem {
    private val particles = ArrayList<Particle>(512)
    private val random = Random(System.nanoTime())
    private val arrived = ArrayList<() -> Unit>()

    val isEmpty: Boolean get() = particles.isEmpty()
    val count: Int get() = particles.size

    /** 1.0 = full effects; reduced-effects mode spawns fewer. */
    var density = 1f

    fun clear() = particles.clear()

    fun burst(preset: BurstPreset, at: Offset, scale: Float, palette: List<Color>) {
        fun n(count: Int) = (count * density).toInt().coerceAtLeast(if (count > 0) 1 else 0)
        fun pick() = palette[random.nextInt(palette.size)]
        when (preset) {
            BurstPreset.CORRECT -> {
                radial(at, n(18), ParticleKind.SPARK, 380f * scale, 820f * scale, 3f * scale, 0.45f, palette)
                radial(at, n(8), ParticleKind.STAR, 120f * scale, 360f * scale, 9f * scale, 0.7f, palette, gravity = 260f * scale)
                ring(at, pick(), 70f * scale, 0.45f, 4f * scale)
            }
            BurstPreset.PERFECT -> {
                radial(at, n(36), ParticleKind.SPARK, 500f * scale, 1100f * scale, 3.5f * scale, 0.6f, palette)
                radial(at, n(16), ParticleKind.STAR, 200f * scale, 600f * scale, 12f * scale, 0.9f, palette, gravity = 300f * scale)
                ring(at, pick(), 120f * scale, 0.55f, 6f * scale)
                ring(at, pick(), 70f * scale, 0.4f, 3f * scale)
            }
            BurstPreset.MISS -> {
                radial(at, n(10), ParticleKind.GLOW, 60f * scale, 200f * scale, 7f * scale, 0.45f, palette, gravity = 500f * scale)
            }
            BurstPreset.COMBO -> {
                radial(at, n(44), ParticleKind.SPARK, 600f * scale, 1400f * scale, 4f * scale, 0.65f, palette)
                radial(at, n(20), ParticleKind.STAR, 250f * scale, 700f * scale, 13f * scale, 1.0f, palette, gravity = 350f * scale)
                ring(at, pick(), 160f * scale, 0.6f, 7f * scale)
                ring(at, pick(), 100f * scale, 0.45f, 4f * scale)
            }
            BurstPreset.LEVEL_UP -> {
                radial(at, n(70), ParticleKind.SPARK, 700f * scale, 1800f * scale, 4.5f * scale, 0.9f, palette)
                radial(at, n(40), ParticleKind.STAR, 300f * scale, 900f * scale, 15f * scale, 1.5f, palette, gravity = 380f * scale)
                confetti(at, n(70), scale, palette)
                ring(at, pick(), 260f * scale, 0.8f, 9f * scale)
                ring(at, pick(), 180f * scale, 0.6f, 5f * scale)
            }
            BurstPreset.CHEST -> {
                radial(at, n(60), ParticleKind.SPARK, 600f * scale, 1600f * scale, 4f * scale, 0.8f, palette, upward = true)
                radial(at, n(30), ParticleKind.STAR, 400f * scale, 1100f * scale, 14f * scale, 1.6f, palette, gravity = 900f * scale, upward = true)
                radial(at, n(26), ParticleKind.GLOW, 300f * scale, 900f * scale, 8f * scale, 1.4f, palette, gravity = 1000f * scale, upward = true)
                ring(at, pick(), 220f * scale, 0.7f, 8f * scale)
            }
            BurstPreset.ACHIEVEMENT -> {
                radial(at, n(30), ParticleKind.SPARK, 400f * scale, 1000f * scale, 3f * scale, 0.6f, palette)
                radial(at, n(14), ParticleKind.STAR, 150f * scale, 450f * scale, 10f * scale, 1.0f, palette, gravity = 200f * scale)
            }
            BurstPreset.EMBERS -> repeat(n(16)) {
                spawn(Particle(
                    ParticleKind.EMBER, at.x + (random.nextFloat() - 0.5f) * 80f * scale, at.y,
                    (random.nextFloat() - 0.5f) * 60f * scale, -(120f + random.nextFloat() * 220f) * scale,
                    (2.5f + random.nextFloat() * 3f) * scale, pick(), 0.8f + random.nextFloat() * 0.8f, drag = 0.99f,
                ))
            }
        }
    }

    /** XP orbs that curve from [from] to [to]; [onArrive] fires as each lands. */
    fun orbs(from: Offset, to: Offset, count: Int, scale: Float, color: Color, onArrive: () -> Unit) {
        repeat(count.coerceAtMost((24 * density).toInt().coerceAtLeast(3))) { i ->
            val p = Particle(ParticleKind.ORB, from.x, from.y, 0f, 0f, (5f + random.nextFloat() * 3f) * scale, color,
                life = 0.55f + random.nextFloat() * 0.35f + i * 0.025f)
            p.x0 = from.x + (random.nextFloat() - 0.5f) * 60f * scale
            p.y0 = from.y + (random.nextFloat() - 0.5f) * 60f * scale
            val angle = random.nextFloat() * 2 * PI.toFloat()
            val reach = (160f + random.nextFloat() * 200f) * scale
            p.cx = from.x + cos(angle) * reach
            p.cy = from.y + sin(angle) * reach - 120f * scale
            p.tx = to.x
            p.ty = to.y
            p.onArrive = onArrive
            spawn(p)
        }
    }

    fun ring(at: Offset, color: Color, radius: Float, life: Float, width: Float) {
        spawn(Particle(ParticleKind.RING, at.x, at.y, 0f, 0f, radius, color, life, drag = 1f, rotation = width))
    }

    private fun radial(
        at: Offset, count: Int, kind: ParticleKind, minSpeed: Float, maxSpeed: Float, size: Float, life: Float,
        palette: List<Color>, gravity: Float = 0f, upward: Boolean = false,
    ) {
        repeat(count) {
            val angle = if (upward) (-PI / 2 + (random.nextDouble() - 0.5) * PI * 1.1).toFloat()
            else random.nextFloat() * 2 * PI.toFloat()
            val speed = minSpeed + random.nextFloat() * (maxSpeed - minSpeed)
            spawn(Particle(
                kind, at.x, at.y, cos(angle) * speed, sin(angle) * speed,
                size * (0.6f + random.nextFloat() * 0.8f), palette[random.nextInt(palette.size)],
                life * (0.7f + random.nextFloat() * 0.6f), gravity = gravity,
                drag = if (kind == ParticleKind.SPARK) 0.9f else 0.95f,
                rotation = random.nextFloat() * 360f, spin = (random.nextFloat() - 0.5f) * 720f,
            ))
        }
    }

    private fun confetti(at: Offset, count: Int, scale: Float, palette: List<Color>) {
        repeat(count) {
            val angle = (-PI / 2 + (random.nextDouble() - 0.5) * PI * 1.4).toFloat()
            val speed = (500f + random.nextFloat() * 1100f) * scale
            spawn(Particle(
                ParticleKind.CONFETTI, at.x, at.y, cos(angle) * speed, sin(angle) * speed,
                (7f + random.nextFloat() * 6f) * scale, palette[random.nextInt(palette.size)],
                2.2f + random.nextFloat(), gravity = 1100f * scale, drag = 0.93f,
                rotation = random.nextFloat() * 360f, spin = (random.nextFloat() - 0.5f) * 900f,
            ))
        }
    }

    private fun spawn(p: Particle) {
        if (particles.size < MAX_PARTICLES) particles += p
    }

    /** Advances the simulation by [dt] seconds. */
    fun step(dt: Float) {
        val frameDrag = dt * 60f
        arrived.clear()
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.age += dt
            if (p.age >= p.maxLife) {
                p.onArrive?.let(arrived::add)
                it.remove()
                continue
            }
            if (p.kind == ParticleKind.ORB) {
                // Quadratic Bezier with ease-in: drifts out, then whips into the bar.
                val t = p.progress * p.progress
                val u = 1 - t
                p.x = u * u * p.x0 + 2 * u * t * p.cx + t * t * p.tx
                p.y = u * u * p.y0 + 2 * u * t * p.cy + t * t * p.ty
                continue
            }
            val drag = Math.pow(p.drag.toDouble(), frameDrag.toDouble()).toFloat()
            p.vx *= drag
            p.vy = p.vy * drag + p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.rotation += p.spin * dt
        }
        // Run callbacks after the loop: they may spawn particles.
        arrived.forEach { it() }
    }

    fun draw(scope: DrawScope) = with(scope) {
        for (p in particles) {
            val fade = 1f - p.progress
            when (p.kind) {
                ParticleKind.SPARK -> {
                    val len = 0.045f
                    drawLine(
                        p.color.copy(alpha = fade), Offset(p.x - p.vx * len, p.y - p.vy * len), Offset(p.x, p.y),
                        strokeWidth = p.size * (0.5f + fade), blendMode = BlendMode.Plus,
                    )
                    drawCircle(Color.White.copy(alpha = fade * 0.8f), p.size * 0.6f, Offset(p.x, p.y), blendMode = BlendMode.Plus)
                }
                ParticleKind.GLOW, ParticleKind.EMBER -> {
                    val flicker = if (p.kind == ParticleKind.EMBER) 0.7f + 0.3f * sin(p.age * 40f + p.x) else 1f
                    glow(p.x, p.y, p.size * flicker, p.color, fade)
                }
                ParticleKind.ORB -> glow(p.x, p.y, p.size * (1f + 0.3f * p.progress), p.color, 1f)
                ParticleKind.STAR -> {
                    val s = p.size * (0.4f + fade * 0.8f)
                    glow(p.x, p.y, s * 0.9f, p.color, fade * 0.6f)
                    rotate(p.rotation, Offset(p.x, p.y)) { drawPath(star(p.x, p.y, s), p.color.copy(alpha = fade), blendMode = BlendMode.Plus) }
                }
                ParticleKind.RING -> {
                    val eased = 1f - (1f - p.progress) * (1f - p.progress) * (1f - p.progress)
                    drawCircle(
                        p.color.copy(alpha = fade * 0.9f), p.size * (0.2f + eased * 1.3f), Offset(p.x, p.y),
                        style = Stroke(width = p.rotation * fade + 1f), blendMode = BlendMode.Plus,
                    )
                }
                ParticleKind.CONFETTI -> {
                    val flip = cos(p.rotation * 0.05f)
                    rotate(p.rotation, Offset(p.x, p.y)) {
                        scale(scaleX = flip, scaleY = 1f, pivot = Offset(p.x, p.y)) {
                            drawRect(
                                p.color.copy(alpha = (fade * 3f).coerceAtMost(1f)),
                                topLeft = Offset(p.x - p.size / 2, p.y - p.size * 0.3f),
                                size = androidx.compose.ui.geometry.Size(p.size, p.size * 0.6f),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun DrawScope.glow(x: Float, y: Float, r: Float, color: Color, alpha: Float) {
        val c = Offset(x, y)
        drawCircle(color.copy(alpha = alpha * 0.18f), r * 3f, c, blendMode = BlendMode.Plus)
        drawCircle(color.copy(alpha = alpha * 0.45f), r * 1.7f, c, blendMode = BlendMode.Plus)
        drawCircle(Color.White.copy(alpha = alpha * 0.9f), r * 0.7f, c, blendMode = BlendMode.Plus)
    }

    private fun star(cx: Float, cy: Float, r: Float): Path = Path().apply {
        reset()
        for (i in 0 until 8) {
            val radius = if (i % 2 == 0) r else r * 0.38f
            val a = (i * PI / 4 - PI / 2).toFloat()
            val px = cx + cos(a) * radius
            val py = cy + sin(a) * radius
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }

    private companion object {
        const val MAX_PARTICLES = 900
    }
}
