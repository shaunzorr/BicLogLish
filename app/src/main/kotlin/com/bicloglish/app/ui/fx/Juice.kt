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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.darken
import com.bicloglish.app.ui.theme.onColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.sin

/**
 * A chunky, tactile 3D button: a solid face on a darker lip. Pressing pushes the face down
 * onto the lip, with a tap sound and a haptic tick. Text colour is picked for contrast against
 * the face, so any [color] stays readable. Disabled buttons turn neutral grey-blue rather than
 * a murky shade of their colour.
 */
@Composable
fun GameButton(
    onClick: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 56.dp,
    cue: Cue? = Cue.TAP,
    contentColor: Color? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val fx = LocalFx.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth = 4.dp
    val push by animateDpAsState(if (pressed && enabled) depth else 0.dp, tween(if (pressed) 40 else 120), label = "push")
    val face = if (enabled) color else Arcade.SurfaceHigh
    val text = when {
        !enabled -> Arcade.TextFaint
        contentColor != null -> contentColor
        else -> onColor(face)
    }
    val isNeutral = face.luminance() < 0.08f
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .height(height + depth)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled) {
                cue?.let { fx.feedback?.play(it) }
                onClick()
            },
    ) {
        Box(Modifier.fillMaxWidth().height(height).offset(y = depth).background(if (isNeutral) Arcade.Track else face.darken(0.45f), shape))
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .offset(y = push)
                .background(face, shape)
                .then(if (isNeutral) Modifier.border(1.dp, Arcade.Outline, shape) else Modifier)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides text,
                LocalTextStyle provides MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, content = content)
            }
        }
    }
}

/** Gentle breathing scale, for things that want to be tapped (chests, the suggested grade). */
fun Modifier.pulse(enabled: Boolean = true, amount: Float = 0.06f, periodMs: Int = 900): Modifier = composed {
    if (!enabled) return@composed this
    val transition = rememberInfiniteTransition(label = "pulse")
    val s by transition.animateFloat(1f, 1f + amount, infiniteRepeatable(tween(periodMs, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s")
    graphicsLayer { scaleX = s; scaleY = s }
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
