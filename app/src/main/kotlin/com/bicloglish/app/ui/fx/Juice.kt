package com.bicloglish.app.ui.fx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.theme.darken
import com.bicloglish.app.ui.theme.lighten
import kotlin.math.sin

/**
 * A chunky, tactile 3D button: a coloured face on a darker lip. Pressing pushes the face down
 * onto the lip, with a tap sound and a haptic tick.
 */
@Composable
fun GameButton(
    onClick: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 56.dp,
    cue: Cue? = Cue.TAP,
    contentColor: Color = if (color.luminance() > 0.45f) Color(0xFF101030) else Color.White,
    content: @Composable RowScope.() -> Unit,
) {
    val fx = LocalFx.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth = 5.dp
    val push by animateDpAsState(if (pressed && enabled) depth else 0.dp, tween(if (pressed) 40 else 120), label = "push")
    val face = if (enabled) color else color.darken(0.55f)
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .height(height + depth)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled) {
                cue?.let { fx.feedback?.play(it) }
                onClick()
            },
    ) {
        Box(Modifier.fillMaxWidth().height(height).offset(y = depth).background(face.darken(0.4f), shape))
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = push)
                .background(Brush.verticalGradient(listOf(face.lighten(0.18f), face, face.darken(0.08f))), shape)
                .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)), shape)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides if (enabled) contentColor else contentColor.copy(alpha = 0.5f),
                LocalTextStyle provides MaterialTheme.typography.titleMedium,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, content = content)
            }
        }
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** Gentle breathing scale, for things that want to be tapped (chests, the suggested grade). */
fun Modifier.pulse(enabled: Boolean = true, amount: Float = 0.06f, periodMs: Int = 900): Modifier = composed {
    if (!enabled) return@composed this
    val transition = rememberInfiniteTransition(label = "pulse")
    val s by transition.animateFloat(1f, 1f + amount, infiniteRepeatable(tween(periodMs, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s")
    graphicsLayer { scaleX = s; scaleY = s }
}

/** A diagonal light sweep across the content every couple of seconds: makes things look shiny. */
fun Modifier.shine(enabled: Boolean = true, periodMs: Int = 2600, color: Color = Color.White): Modifier = composed {
    if (!enabled) return@composed this
    val transition = rememberInfiniteTransition(label = "shine")
    val p by transition.animateFloat(-0.6f, 1.8f, infiniteRepeatable(tween(periodMs, easing = LinearEasing)), label = "p")
    drawWithContent {
        drawContent()
        val x = size.width * p
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, color.copy(alpha = 0.28f), Color.Transparent),
                start = Offset(x - size.height, 0f),
                end = Offset(x, size.height),
            ),
            blendMode = BlendMode.Plus,
        )
    }
}

/** Shakes this element sideways whenever [trigger] changes (a wrong answer). */
fun Modifier.shakeOn(trigger: Any?): Modifier = composed {
    val anim = remember { Animatable(0f) }
    val initial = remember { trigger }
    LaunchedEffect(trigger) {
        if (trigger == null || trigger == initial) return@LaunchedEffect
        anim.snapTo(1f)
        anim.animateTo(0f, tween(450, easing = LinearEasing))
    }
    graphicsLayer { translationX = anim.value * sin(anim.value * 40f) * 14.dp.toPx() }
}

/** Pops this element (scale up and settle with a spring) whenever [trigger] changes. */
fun Modifier.popOn(trigger: Any?, amount: Float = 0.18f): Modifier = composed {
    val anim = remember { Animatable(1f) }
    val initial = remember { trigger }
    LaunchedEffect(trigger) {
        if (trigger == null || trigger == initial) return@LaunchedEffect
        anim.snapTo(1f + amount)
        anim.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
    }
    graphicsLayer { scaleX = anim.value; scaleY = anim.value }
}

/** Tells the effects layer where this element's centre is, for bursts and orbs. */
fun Modifier.fxSource(): Modifier = composed {
    val fx = LocalFx.current
    onGloballyPositioned { fx.source = it.boundsInRoot().center }
}
