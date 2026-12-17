package com.bicloglish.app.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.fx.BurstPreset
import com.bicloglish.app.ui.fx.GameButton
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.fx.StreakFlame
import com.bicloglish.app.ui.fx.Sunburst
import com.bicloglish.app.ui.fx.pulse
import com.bicloglish.app.ui.fx.shine
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.Display
import com.bicloglish.app.ui.theme.glowStyle
import com.bicloglish.core.game.ChestReward
import com.bicloglish.core.game.Rank
import com.bicloglish.core.game.Rarity
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A full-screen moment that waits for a tap. */
sealed interface BigMoment {
    data class LevelUp(val level: Int, val rank: Rank, val newRank: Boolean) : BigMoment
    data class Goal(val deck: Deck, val streak: Int) : BigMoment
}

/** A banner that slides in at the top and leaves on its own. */
data class ToastMoment(
    val id: Long,
    val icon: String,
    val kicker: String,
    val title: String,
    val subtitle: String,
    val color: Color,
    val cue: Cue,
    val rarity: Rarity? = null,
)

/** Queues of celebrations; drawn by [CelebrationOverlays]. */
@Stable
class CelebrationController {
    val big = mutableStateListOf<BigMoment>()
    val toasts = mutableStateListOf<ToastMoment>()
    var chestOpen by mutableStateOf(false)
    private var nextId = 0L

    fun toast(icon: String, kicker: String, title: String, subtitle: String, color: Color, cue: Cue, rarity: Rarity? = null) {
        toasts += ToastMoment(nextId++, icon, kicker, title, subtitle, color, cue, rarity)
    }

    fun openChest() {
        chestOpen = true
    }
}

val LocalCelebrations = staticCompositionLocalOf { CelebrationController() }

@Composable
fun CelebrationOverlays(
    controller: CelebrationController,
    chests: Int,
    onOpenChest: suspend () -> ChestReward?,
) {
    // Toasts stay out of the way of full-screen moments.
    controller.toasts.firstOrNull()?.let { toast ->
        key(toast.id) { Toast(toast) { controller.toasts.remove(toast) } }
    }
    when (val moment = controller.big.firstOrNull()) {
        is BigMoment.LevelUp -> key(moment) { LevelUpOverlay(moment) { controller.big.remove(moment) } }
        is BigMoment.Goal -> key(moment) { GoalOverlay(moment) { controller.big.remove(moment) } }
        null -> if (controller.chestOpen) ChestOverlay(chests, onOpenChest) { controller.chestOpen = false }
    }
}

/** Swallows touches and calls [onTap] (if any). */
@Composable
private fun Modifier.blockTouches(onTap: () -> Unit = {}): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return clickable(interactionSource = interaction, indication = null, onClick = onTap)
}

@Composable
private fun LevelUpOverlay(moment: BigMoment.LevelUp, onDismiss: () -> Unit) {
    val fx = LocalFx.current
    val scrim = remember { Animatable(0f) }
    val badge = remember { Animatable(0f) }
    val text = remember { Animatable(0f) }
    var canDismiss by remember { mutableStateOf(false) }
    var badgeCenter by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(Unit) {
        fx.feedback?.play(Cue.LEVEL_UP)
        launch { scrim.animateTo(1f, tween(400)) }
        delay(950) // the sound's big chord lands at one second
        launch { badge.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow)) }
        fx.burst(BurstPreset.LEVEL_UP, badgeCenter ?: fx.center, Arcade.goldPalette + Arcade.Magenta)
        fx.shake(0.75f)
        text.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow))
        delay(500)
        canDismiss = true
        delay(6000)
        onDismiss()
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = scrim.value }.background(Color(0xE6060616)).blockTouches { if (canDismiss) onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Sunburst(Arcade.Gold, Modifier.fillMaxSize().graphicsLayer { alpha = badge.value.coerceIn(0f, 1f) })
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                "LEVEL UP!",
                style = glowStyle(48, Arcade.Gold, 30f),
                color = Color.White,
                modifier = Modifier.graphicsLayer {
                    alpha = text.value.coerceIn(0f, 1f)
                    translationY = (1 - text.value) * 60.dp.toPx()
                },
            )
            LevelBadge(
                moment.level,
                170.dp,
                Modifier
                    .graphicsLayer { scaleX = badge.value; scaleY = badge.value; rotationZ = (1 - badge.value) * -40f }
                    .onGloballyPositioned { badgeCenter = it.boundsInRoot().center },
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer { alpha = text.value.coerceIn(0f, 1f) },
            ) {
                if (moment.newRank) {
                    Text("NEW RANK", fontFamily = Display, fontSize = 16.sp, color = Arcade.Magenta)
                }
                Text(moment.rank.title, style = glowStyle(34, Arcade.Magenta, 20f), color = Color.White)
                Text("“${moment.rank.meaning}”", style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim)
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.clip(CircleShape).background(Arcade.Gold.copy(alpha = 0.18f)).border(1.dp, Arcade.Gold, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("🎁", fontSize = 18.sp)
                    Text("  +1 chest", fontFamily = Display, fontSize = 18.sp, color = Arcade.Gold)
                }
                Spacer(Modifier.height(24.dp))
                Text(if (canDismiss) "Tap to continue" else " ", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
            }
        }
    }
}

@Composable
private fun GoalOverlay(moment: BigMoment.Goal, onDismiss: () -> Unit) {
    val fx = LocalFx.current
    val show = remember { Animatable(0f) }
    val flame = remember { Animatable(0.1f) }
    var flameCenter by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(Unit) {
        fx.feedback?.play(Cue.IGNITE)
        launch { show.animateTo(1f, tween(300)) }
        flame.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        fx.feedback?.play(Cue.GOAL)
        fx.burst(BurstPreset.COMBO, flameCenter, Arcade.firePalette)
        fx.shake(0.5f)
        repeat(6) {
            fx.burst(BurstPreset.EMBERS, flameCenter, Arcade.firePalette)
            delay(400)
        }
        delay(600)
        onDismiss()
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = show.value }.background(Color(0xD9060616)).blockTouches(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StreakFlame(
                intensity = flame.value,
                modifier = Modifier.size(150.dp, 190.dp).onGloballyPositioned { flameCenter = it.boundsInRoot().center },
            )
            Text("DAILY GOAL!", style = glowStyle(44, Arcade.Lava, 28f), color = Color.White)
            Text("${moment.deck.label} · ${moment.streak}-day streak", style = glowStyle(22, Arcade.Gold, 12f), color = Arcade.Gold)
            Text("+50 XP · streak safe for today", style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim)
        }
    }
}

@Composable
private fun Toast(toast: ToastMoment, onDone: () -> Unit) {
    val fx = LocalFx.current
    val slide = remember { Animatable(0f) }
    var center by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(Unit) {
        fx.feedback?.play(toast.cue)
        slide.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
        val palette = toast.rarity?.let(Arcade::rarityPalette) ?: listOf(toast.color, Color.White)
        fx.burst(BurstPreset.ACHIEVEMENT, center, palette)
        delay(2600)
        slide.animateTo(0f, tween(250))
        onDone()
    }
    val density = LocalDensity.current
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), contentAlignment = Alignment.TopCenter) {
        Row(
            Modifier
                .graphicsLayer {
                    translationY = (1 - slide.value) * with(density) { -160.dp.toPx() }
                    alpha = slide.value.coerceIn(0f, 1f)
                }
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xF0181850), Color(0xF0241A5E))))
                .border(2.dp, Brush.horizontalGradient(listOf(toast.color, toast.color.copy(alpha = 0.3f), toast.color)), RoundedCornerShape(20.dp))
                .shine(periodMs = 1600)
                .onGloballyPositioned { center = it.boundsInRoot().center }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(toast.color.copy(alpha = 0.55f), toast.color.copy(alpha = 0.1f)))),
                contentAlignment = Alignment.Center,
            ) { Text(toast.icon, fontSize = 28.sp) }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(toast.kicker.uppercase(), fontFamily = Display, fontSize = 12.sp, color = toast.color)
                Text(toast.title, style = glowStyle(22, toast.color, 10f), color = Color.White)
                Text(toast.subtitle, style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim)
            }
        }
    }
}

@Composable
private fun ChestOverlay(chests: Int, onOpen: suspend () -> ChestReward?, onClose: () -> Unit) {
    val fx = LocalFx.current
    val scope = rememberCoroutineScope()
    var taps by remember { mutableIntStateOf(0) }
    var reward by remember { mutableStateOf<ChestReward?>(null) }
    var round by remember { mutableIntStateOf(0) }
    val wobble = remember { Animatable(0f) }
    val lidY = remember { Animatable(0f) }
    val lidTilt = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    var chestCenter by remember { mutableStateOf<Offset?>(null) }
    val glow by animateFloatAsState(if (reward != null) 1f else taps / 3f, tween(300), label = "glow")
    val density = LocalDensity.current

    LaunchedEffect(Unit) { fx.feedback?.play(Cue.WHOOSH) }

    fun reset() {
        scope.launch {
            taps = 0
            reward = null
            lidY.snapTo(0f)
            lidTilt.snapTo(0f)
            reveal.snapTo(0f)
            round++
        }
    }

    fun tap() {
        if (reward != null) return
        scope.launch {
            taps++
            if (taps < 3) {
                fx.feedback?.play(Cue.CHEST_SHAKE, rate = 1f + taps * 0.12f)
                fx.burst(BurstPreset.MISS, chestCenter, Arcade.goldPalette)
                fx.shake(0.12f * taps)
                val a = 7f * taps
                wobble.animateTo(0f, keyframes {
                    durationMillis = 420
                    a at 60
                    -a * 0.8f at 140
                    a * 0.5f at 220
                    -a * 0.25f at 300
                })
            } else {
                val r = onOpen() ?: return@launch onClose()
                reward = r
                fx.feedback?.play(Cue.CHEST_OPEN)
                launch { lidY.animateTo(with(density) { -420.dp.toPx() }, tween(700, easing = FastOutSlowInEasing)) }
                launch { lidTilt.animateTo(-50f, tween(700)) }
                delay(330) // the boom in the sound
                fx.burst(BurstPreset.CHEST, chestCenter, Arcade.rarityPalette(r.rarity))
                fx.shake(if (r.rarity >= Rarity.EPIC) 0.9f else 0.55f)
                reveal.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
            }
        }
    }

    val rarityColor = reward?.let { Arcade.rarity(it.rarity) } ?: Arcade.Gold
    Box(
        Modifier.fillMaxSize().background(Color(0xEE060616)).blockTouches { tap() },
        contentAlignment = Alignment.Center,
    ) {
        Sunburst(rarityColor, Modifier.fillMaxSize().graphicsLayer { alpha = 0.25f + glow * 0.75f })
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(150.dp), contentAlignment = Alignment.Center) {
                val current = reward
                if (current != null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.graphicsLayer {
                            scaleX = reveal.value; scaleY = reveal.value
                            translationY = (1 - reveal.value) * 120.dp.toPx()
                        },
                    ) {
                        Text("${current.rarity.label.uppercase()}!", style = glowStyle(24, rarityColor, 16f), color = rarityColor)
                        when (current) {
                            is ChestReward.Xp -> {
                                val shown = rollingCount(current.amount, 900, 200) { fx.feedback?.play(Cue.TICK) }
                                Text("+$shown XP", style = glowStyle(56, rarityColor, 30f), color = Color.White)
                            }
                            is ChestReward.Shield -> {
                                Text("🛡️", fontSize = 56.sp)
                                Text("Streak Shield", style = glowStyle(30, Arcade.Shield, 20f), color = Color.White)
                                Text("Saves your streak if you miss a day", style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim)
                            }
                        }
                    }
                } else {
                    Text(
                        when (taps) { 0 -> "TAP TO OPEN"; 1 -> "KEEP GOING…"; else -> "ONE MORE!" },
                        style = glowStyle(30, Arcade.Gold, 20f),
                        color = Color.White,
                        modifier = Modifier.pulse(amount = 0.08f, periodMs = 500),
                    )
                }
            }
            key(round) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .graphicsLayer { rotationZ = wobble.value; scaleX = 1f + glow * 0.08f; scaleY = 1f + glow * 0.08f }
                        .onGloballyPositioned { chestCenter = it.boundsInRoot().center },
                ) {
                    ChestLid(Modifier.size(210.dp, 92.dp).graphicsLayer { translationY = lidY.value; rotationZ = lidTilt.value })
                    ChestBody(Modifier.size(210.dp, 120.dp), glow = glow)
                }
            }
            Spacer(Modifier.height(36.dp))
            if (reward != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(horizontal = 32.dp)) {
                    if (chests > 0) {
                        GameButton(onClick = { reset() }, color = Arcade.Gold, modifier = Modifier.weight(1f)) { Text("Open next ($chests)") }
                    }
                    GameButton(onClick = onClose, color = Arcade.Cyan, modifier = Modifier.weight(1f)) { Text("Collect") }
                }
            } else {
                Text("$chests chest${if (chests == 1) "" else "s"} waiting", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
                Spacer(Modifier.height(8.dp))
                Text("Close", style = MaterialTheme.typography.labelLarge, color = Arcade.TextDim,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
    }
}

