package com.bicloglish.app.ui.fx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import com.bicloglish.app.ui.theme.glowStyle
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Wraps the app: [content] can be shaken; particles and floating text are drawn on top without
 * catching touches. [overlays] sit between the two (celebration screens), so bursts land above them.
 */
@Composable
fun FxHost(controller: FxController, overlays: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    controller.density = density.density

    // Particle clock: runs only while something is alive.
    LaunchedEffect(controller) {
        while (true) {
            if (controller.particles.isEmpty) controller.wake.receive()
            var last = withFrameNanos { it }
            while (!controller.particles.isEmpty) {
                val now = withFrameNanos { it }
                controller.particles.step(((now - last) / 1e9f).coerceIn(0f, 0.05f))
                last = now
                controller.frame++
            }
            controller.frame++
        }
    }

    val shake = remember { Animatable(0f) }
    LaunchedEffect(controller.shakeRequest) {
        if (controller.shakeRequest == 0) return@LaunchedEffect
        shake.snapTo(controller.shakeStrength)
        shake.animateTo(0f, tween(durationMillis = (250 + 350 * controller.shakeStrength).toInt(), easing = LinearEasing))
    }

    CompositionLocalProvider(LocalFx provides controller) {
        Box(
            Modifier.fillMaxSize().onSizeChanged { controller.screenCenter = Offset(it.width / 2f, it.height / 2.2f) },
        ) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val e = shake.value
                    translationX = e * sin(e * 95f) * 22.dp.toPx()
                    translationY = e * cos(e * 70f) * 14.dp.toPx()
                    rotationZ = e * sin(e * 50f) * 1.2f
                },
            ) { content() }
            overlays()
            Canvas(Modifier.fillMaxSize()) {
                if (controller.frame >= 0) controller.particles.draw(this)
            }
            controller.floaters.forEach { floater ->
                key(floater.id) { FloatingText(floater, onDone = { controller.removeFloater(floater.id) }) }
            }
        }
    }
}

@Composable
private fun FloatingText(floater: Floater, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val duration = when (floater.size) {
        FloaterSize.SMALL -> 900
        FloaterSize.MEDIUM -> 1100
        FloaterSize.HUGE -> 1500
    }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(duration, easing = LinearEasing))
        onDone()
    }
    val fontSize = when (floater.size) {
        FloaterSize.SMALL -> 18
        FloaterSize.MEDIUM -> 30
        FloaterSize.HUGE -> 52
    }
    val rise = when (floater.size) {
        FloaterSize.SMALL -> 50.dp
        FloaterSize.MEDIUM -> 90.dp
        FloaterSize.HUGE -> 40.dp
    }
    Box(
        Modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(Constraints(maxWidth = constraints.maxWidth))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val x = (floater.position.x - placeable.width / 2f).roundToInt()
                        .coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                    val y = (floater.position.y - placeable.height / 2f).roundToInt()
                    placeable.place(x, y)
                }
            }
            .graphicsLayer {
                val p = progress.value
                // Pop in with overshoot, drift up, fade out in the last third.
                val pop = if (p < 0.15f) FastOutSlowInEasing.transform(p / 0.15f) * 1.25f
                else 1.25f - 0.25f * ((p - 0.15f) / 0.85f).coerceAtMost(0.3f) / 0.3f
                scaleX = pop
                scaleY = pop
                translationY = -rise.toPx() * FastOutSlowInEasing.transform(p)
                alpha = if (p < 0.65f) 1f else 1f - (p - 0.65f) / 0.35f
            },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(floater.text, style = glowStyle(fontSize, floater.color), color = floater.color, textAlign = TextAlign.Center)
            floater.subtitle?.let {
                Text(it, style = glowStyle((fontSize * 0.45f).toInt().coerceAtLeast(14), floater.color, 12f), color = floater.color.copy(alpha = 0.9f))
            }
        }
    }
}
