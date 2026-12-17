package com.bicloglish.app.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.fx.StreakFlame
import com.bicloglish.app.ui.fx.popOn
import com.bicloglish.app.ui.fx.shine
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.Display
import com.bicloglish.app.ui.theme.glowStyle
import com.bicloglish.core.game.LevelProgress
import com.bicloglish.core.game.XpRules
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Hexagonal level badge with a gold rim. */
@Composable
fun LevelBadge(level: Int, size: Dp = 52.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().fillMaxHeight()) {
            val r = this.size.minDimension / 2
            val hex = Path().apply {
                for (i in 0 until 6) {
                    val a = (PI / 3 * i - PI / 2).toFloat()
                    val p = Offset(center.x + cos(a) * r, center.y + sin(a) * r)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawCircle(Brush.radialGradient(listOf(Arcade.Gold.copy(alpha = 0.45f), Color.Transparent), center, r * 1.5f), r * 1.5f, center)
            drawPath(hex, Brush.linearGradient(listOf(Color(0xFF3B2A8F), Color(0xFF1B1560)), Offset.Zero, Offset(0f, this.size.height)))
            drawPath(hex, Brush.linearGradient(listOf(Color(0xFFFFE28A), Arcade.Gold, Arcade.Lava), Offset.Zero, Offset(this.size.width, this.size.height)), style = Stroke(width = r * 0.14f))
        }
        Text("$level", style = glowStyle((size.value * 0.42f).toInt(), Arcade.Gold, 10f), color = Color.White)
    }
}

/**
 * The XP bar. Registers itself as the landing point for XP orbs and bounces when they hit.
 * The fill animates to the new value; a level-up rolls it over.
 */
@Composable
fun XpBar(progress: LevelProgress, modifier: Modifier = Modifier, height: Dp = 16.dp, showNumbers: Boolean = true) {
    val fx = LocalFx.current
    val owner = remember { Any() }
    DisposableEffect(owner) { onDispose { fx.unregisterXpTarget(owner) } }
    val fill by animateFloatAsState(progress.fraction, tween(600, easing = FastOutSlowInEasing), label = "xp")
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .popOn(fx.xpHits.takeIf { it > 0 }, 0.06f)
                .onGloballyPositioned { fx.registerXpTarget(owner, it.boundsInRoot().center) }
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF0B0B2A))
                .border(1.5.dp, Arcade.Gold.copy(alpha = 0.55f), RoundedCornerShape(50)),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fill.coerceIn(0.02f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Arcade.Lava, Arcade.Gold, Color(0xFFFFF1B8))))
                    .shine(periodMs = 2200),
            )
        }
        if (showNumbers) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(progress.rank.title.uppercase(), style = MaterialTheme.typography.labelSmall, color = Arcade.Gold)
                Text("${progress.xpIntoLevel} / ${progress.xpForLevel} XP", style = MaterialTheme.typography.labelSmall, color = Arcade.TextDim)
            }
        }
    }
}

/** Combo counter with a flame that grows with the multiplier; pops on every hit. */
@Composable
fun ComboMeter(combo: Int, modifier: Modifier = Modifier) {
    val multiplier = XpRules.multiplier(combo)
    val color = when {
        multiplier >= 3f -> Arcade.Magenta
        multiplier >= 2f -> Arcade.Gold
        multiplier >= 1.5f -> Arcade.Lava
        else -> Arcade.TextDim
    }
    Row(modifier.popOn(combo.takeIf { it > 0 }, 0.25f), verticalAlignment = Alignment.CenterVertically) {
        StreakFlame(intensity = if (combo == 0) 0f else (combo / 20f).coerceIn(0.2f, 1f), modifier = Modifier.size(28.dp, 34.dp))
        Column(Modifier.padding(start = 2.dp)) {
            Text("$combo", style = glowStyle(22, color, 12f), color = if (combo == 0) Arcade.TextDim else Color.White)
            Text(if (multiplier > 1f) "×${fmt(multiplier)} XP" else "COMBO", fontFamily = Display, fontSize = 10.sp, color = color)
        }
    }
}

fun fmt(m: Float): String = if (m % 1f == 0f) m.toInt().toString() else m.toString()

/** In-session heads-up display: combo on the left, level and XP on the right. */
@Composable
fun SessionHud(combo: Int, progress: LevelProgress?, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Arcade.Panel.copy(alpha = 0.85f))
            .border(1.dp, Arcade.Outline, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ComboMeter(combo, Modifier.width(84.dp))
        if (progress != null) {
            LevelBadge(progress.level, 34.dp)
            XpBar(progress, Modifier.weight(1f), height = 12.dp, showNumbers = false)
        }
    }
}

/** A chunky progress bar for session progress. */
@Composable
fun GlowProgress(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 12.dp) {
    val fill by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(400), label = "progress")
    Box(
        modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(Color(0xFF0B0B2A)),
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(fill.coerceAtLeast(0.001f)).clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.7f), color, Color.White.copy(alpha = 0.9f))))
                .shine(periodMs = 1800),
        )
    }
}

/** A count that rolls up to [value] (results screens, rewards). Calls [onTick] as it climbs. */
@Composable
fun rollingCount(value: Int, durationMs: Int = 900, delayMs: Int = 0, onTick: (() -> Unit)? = null): Int {
    val anim = remember { Animatable(0f) }
    val lastTick = remember { intArrayOf(0) }
    LaunchedEffect(value) {
        kotlinx.coroutines.delay(delayMs.toLong())
        anim.animateTo(value.toFloat(), tween(durationMs, easing = FastOutSlowInEasing)) {
            val step = (value / 12).coerceAtLeast(1)
            if (this.value.toInt() - lastTick[0] >= step) {
                lastTick[0] = this.value.toInt()
                onTick?.invoke()
            }
        }
    }
    return anim.value.toInt()
}

/** Small round icon counter, e.g. chests or shields. */
@Composable
fun CounterPill(icon: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(color.copy(alpha = 0.16f)).border(1.dp, color.copy(alpha = 0.6f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 16.sp)
        Text(" $count", fontFamily = Display, fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Normal)
    }
}

