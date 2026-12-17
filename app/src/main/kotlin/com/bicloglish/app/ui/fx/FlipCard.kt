package com.bicloglish.app.ui.fx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.theme.Arcade

/**
 * A study card that deals itself in, flips in 3D to show the answer, and shakes on a miss.
 * Key it by the card's id so each new card deals in fresh.
 */
@Composable
fun FlipCard(
    revealed: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    shakeKey: Any? = null,
    onClick: (() -> Unit)? = null,
    front: @Composable ColumnScope.() -> Unit,
    back: @Composable ColumnScope.() -> Unit,
) {
    val fx = LocalFx.current
    val rotation by animateFloatAsState(
        if (revealed) 180f else 0f,
        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "flip",
    )
    LaunchedEffect(revealed) { if (revealed) fx.feedback?.play(Cue.FLIP) }
    val deal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { deal.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)) }
    val accentColor by androidx.compose.animation.animateColorAsState(accent, label = "accent")
    val shape = RoundedCornerShape(28.dp)
    val showBack = rotation > 90f

    Box(
        modifier
            .fxSource()
            .shakeOn(shakeKey)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
                translationX = (1f - deal.value) * size.width * 0.7f
                rotationZ = (1f - deal.value) * 8f
                alpha = deal.value.coerceIn(0f, 1f)
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF23236A), Arcade.Panel, Color(0xFF111140))))
            .border(2.dp, Brush.verticalGradient(listOf(accentColor, accentColor.copy(alpha = 0.25f))), shape)
            .shine(periodMs = 3200)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer { rotationY = if (showBack) 180f else 0f }
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showBack) back() else front()
        }
    }
}
