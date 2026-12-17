package com.bicloglish.app.ui.fx

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.bicloglish.app.game.Cue
import com.bicloglish.app.game.Feedback
import com.bicloglish.app.ui.theme.Arcade
import kotlinx.coroutines.channels.Channel

/** A piece of floating text: "+15 XP", "COMBO ×2!". */
data class Floater(
    val id: Long,
    val text: String,
    val position: Offset,
    val color: Color,
    val size: FloaterSize,
    val subtitle: String? = null,
)

enum class FloaterSize { SMALL, MEDIUM, HUGE }

/**
 * The effects layer's remote control. Screens tell it where things are (the card that was answered,
 * the XP bar) and ask for bursts, orbs, floating text and screen shake; [FxHost] draws them all.
 */
@Stable
class FxController(val feedback: Feedback?) {
    val particles = ParticleSystem()

    /** Bumped every animation frame while particles are alive, so the canvas redraws. */
    internal var frame by mutableLongStateOf(0L)
    internal val wake = Channel<Unit>(Channel.CONFLATED)

    /** Pixels per dp, and the screen size, set by [FxHost]. */
    internal var density = 3f
    internal var screenCenter = Offset(540f, 1100f)

    internal val floaters = mutableStateListOf<Floater>()
    private var nextFloaterId = 0L

    internal var shakeRequest by mutableIntStateOf(0)
    internal var shakeStrength by mutableFloatStateOf(0f)

    /** Bumped when an XP orb lands, so the bar can bounce. */
    var xpHits by mutableIntStateOf(0)
        private set

    /** Where XP orbs fly to (the XP bar on screen), in root coordinates. */
    private val xpTargets = ArrayList<Pair<Any, Offset>>()

    /** Where the last answer happened (the card), in root coordinates. */
    var source: Offset? = null

    var reducedEffects: Boolean = false
        set(value) {
            field = value
            particles.density = if (value) 0.35f else 1f
        }

    val center: Offset get() = screenCenter

    fun registerXpTarget(owner: Any, at: Offset) {
        xpTargets.removeAll { it.first === owner }
        xpTargets += owner to at
    }

    fun unregisterXpTarget(owner: Any) {
        xpTargets.removeAll { it.first === owner }
    }

    fun burst(preset: BurstPreset, at: Offset? = null, palette: List<Color> = Arcade.sparkPalette) {
        particles.burst(preset, at ?: source ?: center, density / 3f, palette)
        wake.trySend(Unit)
    }

    /** Orbs from [from] (default: the last answer) into the XP bar, with a soft pop as each lands. */
    fun orbsToXp(count: Int, from: Offset? = null, color: Color = Arcade.Gold) {
        val target = xpTargets.lastOrNull()?.second ?: return
        var lastPop = 0L
        particles.orbs(from ?: source ?: center, target, count, density / 3f, color) {
            xpHits++
            val now = System.nanoTime()
            if (now - lastPop > 45_000_000L) {
                lastPop = now
                feedback?.play(Cue.ORB, rate = 0.9f + (xpHits % 5) * 0.06f)
            }
        }
        wake.trySend(Unit)
    }

    fun floatText(text: String, at: Offset? = null, color: Color = Arcade.Gold, size: FloaterSize = FloaterSize.MEDIUM, subtitle: String? = null) {
        floaters += Floater(nextFloaterId++, text, at ?: source ?: center, color, size, subtitle)
    }

    internal fun removeFloater(id: Long) {
        floaters.removeAll { it.id == id }
    }

    /** Screen shake; [strength] about 0.2 (nudge) to 1.0 (earthquake). */
    fun shake(strength: Float) {
        if (reducedEffects) return
        shakeStrength = strength.coerceIn(0f, 1.2f)
        shakeRequest++
    }
}

val LocalFx = staticCompositionLocalOf<FxController> { FxController(null) }
