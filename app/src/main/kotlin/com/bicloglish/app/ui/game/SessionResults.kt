package com.bicloglish.app.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.fx.BurstPreset
import com.bicloglish.app.ui.fx.GameButton
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.Display
import com.bicloglish.app.ui.theme.glowStyle
import com.bicloglish.core.game.LevelProgress
import com.bicloglish.core.game.SessionRun
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** End-of-sitting results: stars, XP rolling up, accuracy ring and the best combo. */
@Composable
fun SessionResults(
    run: SessionRun,
    progress: LevelProgress?,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    extra: @Composable () -> Unit = {},
) {
    val fx = LocalFx.current
    val stars = remember { List(3) { Animatable(0f) } }
    val starCenters = remember { arrayOfNulls<Offset>(3) }
    val tiles = remember { Animatable(0f) }
    var countXp by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        fx.feedback?.play(if (run.isPerfect) Cue.LEVEL_UP else Cue.QUEST)
        delay(450)
        for (i in 0 until 3) {
            if (i < run.stars) {
                launch { stars[i].animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium)) }
                fx.feedback?.play(Cue.ORB, rate = 1f + i * 0.25f)
                fx.burst(BurstPreset.CORRECT, starCenters[i], Arcade.goldPalette)
                delay(260)
            } else {
                stars[i].snapTo(1f)
            }
        }
        if (run.isPerfect) {
            fx.burst(BurstPreset.PERFECT, fx.center, Arcade.sparkPalette)
            fx.shake(0.4f)
        }
        countXp = true
        tiles.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                run.isPerfect -> "FLAWLESS!"
                run.practice -> "PRACTICE DONE"
                else -> "REVIEW COMPLETE"
            },
            style = glowStyle(if (run.isPerfect) 44 else 34, if (run.isPerfect) Arcade.Magenta else Arcade.Cyan, 26f),
            color = Color.White,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            for (i in 0 until 3) {
                val earned = i < run.stars
                Text(
                    "★",
                    fontSize = if (i == 1) 72.sp else 56.sp,
                    color = if (earned) Arcade.Gold else Color(0xFF2E2E66),
                    style = if (earned) glowStyle(if (i == 1) 72 else 56, Arcade.Gold, 30f) else MaterialTheme.typography.displaySmall,
                    modifier = Modifier
                        .graphicsLayer { scaleX = stars[i].value; scaleY = stars[i].value; rotationZ = (1 - stars[i].value) * 90f }
                        .onGloballyPositioned { starCenters[i] = it.boundsInRoot().center },
                )
            }
        }
        val xp = if (countXp) rollingCount(run.xp, 1100) { fx.feedback?.play(Cue.TICK) } else 0
        Text("+$xp XP", style = glowStyle(48, Arcade.Gold, 26f), color = Color.White)
        progress?.let { XpBar(it, Modifier.fillMaxWidth()) }

        Row(
            Modifier.fillMaxWidth().graphicsLayer { alpha = tiles.value; translationY = (1 - tiles.value) * 40.dp.toPx() },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AccuracyTile(run.accuracy, Modifier.weight(1f))
            StatTile("${run.bestCombo}", "BEST COMBO", Arcade.Lava, Modifier.weight(1f))
        }
        Row(
            Modifier.fillMaxWidth().graphicsLayer { alpha = tiles.value; translationY = (1 - tiles.value) * 60.dp.toPx() },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatTile("${run.answers}", "CARDS", Arcade.Cyan, Modifier.weight(1f))
            StatTile(if (run.practice) "${run.correct}" else "${run.newWords}", if (run.practice) "KNOWN" else "NEW WORDS", Arcade.Violet, Modifier.weight(1f))
        }
        extra()
        GameButton(onClick = onContinue, color = Arcade.Cyan, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
    }
}

@Composable
private fun StatTile(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    ArcadePanel(modifier, accent = color) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = glowStyle(34, color, 16f), color = Color.White)
            Text(label, fontFamily = Display, fontSize = 12.sp, color = color)
        }
    }
}

@Composable
private fun AccuracyTile(accuracy: Float, modifier: Modifier = Modifier) {
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(accuracy) { sweep.animateTo(accuracy, tween(1000, 600, FastOutSlowInEasing)) }
    val color = when {
        accuracy >= 0.95f -> Arcade.Lime
        accuracy >= 0.8f -> Arcade.Cyan
        else -> Arcade.Lava
    }
    ArcadePanel(modifier, accent = color) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(64.dp)) {
                val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                drawArc(Color(0xFF0B0B2A), 0f, 360f, false, style = stroke)
                drawArc(color, -90f, 360f * sweep.value, false, style = stroke)
            }
            Text("${(sweep.value * 100).toInt()}%", style = glowStyle(18, color, 10f), color = Color.White)
        }
        Text("ACCURACY", fontFamily = Display, fontSize = 12.sp, color = color, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}
