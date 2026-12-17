package com.bicloglish.app.ui.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bicloglish.app.game.Cue
import com.bicloglish.app.game.Feedback
import com.bicloglish.app.game.GameRepository
import com.bicloglish.app.ui.fx.BurstPreset
import com.bicloglish.app.ui.fx.FloaterSize
import com.bicloglish.app.ui.fx.FxController
import com.bicloglish.app.ui.fx.FxHost
import com.bicloglish.app.ui.fx.StarfieldBackground
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.core.game.GameReward
import com.bicloglish.core.game.XpReason
import kotlinx.coroutines.delay

/**
 * The game shell around the whole app: starfield behind, effects and celebrations on top, and the
 * bridge that turns [GameRepository.rewards] into sound, particles and banners.
 */
@Composable
fun GameFxRoot(game: GameRepository, feedback: Feedback, content: @Composable () -> Unit) {
    val fx = remember { FxController(feedback) }
    val celebrations = remember { CelebrationController() }
    val settings by feedback.settings.collectAsStateWithLifecycle()
    val profile by game.profile.collectAsStateWithLifecycle()
    fx.reducedEffects = settings.reducedEffects

    LaunchedEffect(game) {
        game.rewards.collect { reward -> celebrate(reward, fx, celebrations) }
    }

    CompositionLocalProvider(LocalCelebrations provides celebrations) {
        Box(Modifier.fillMaxSize()) {
            StarfieldBackground(Modifier.fillMaxSize(), animate = !settings.reducedEffects)
            FxHost(
                controller = fx,
                overlays = {
                    CelebrationOverlays(celebrations, profile?.chests ?: 0) {
                        (game.openChest().rewards.firstOrNull { it is GameReward.ChestOpened } as? GameReward.ChestOpened)?.reward
                    }
                },
                content = content,
            )
        }
    }
}

private suspend fun celebrate(reward: GameReward, fx: FxController, celebrations: CelebrationController) {
    val feedback = fx.feedback
    when (reward) {
        is GameReward.Xp -> when {
            reward.reason == XpReason.ANSWER && reward.combo > 0 -> {
                feedback?.correct(reward.combo)
                fx.burst(BurstPreset.CORRECT, palette = Arcade.successPalette)
                fx.orbsToXp((reward.amount / 2).coerceIn(3, 14))
                val boosted = reward.multiplier > 1f
                fx.floatText(
                    "+${reward.amount} XP",
                    color = if (boosted) Arcade.Gold else Arcade.Lime,
                    subtitle = if (boosted) "×${fmt(reward.multiplier)} COMBO" else null,
                )
            }
            reward.reason == XpReason.ANSWER -> fx.floatText("+${reward.amount}", color = Arcade.TextDim, size = FloaterSize.SMALL)
            reward.reason == XpReason.CHEST -> Unit // the chest screen shows it
            else -> {
                fx.orbsToXp((reward.amount / 6).coerceIn(4, 20), from = fx.center)
                fx.floatText("+${reward.amount} XP", at = fx.center, color = Arcade.Gold, subtitle = reasonLabel(reward.reason))
                delay(300) // stagger stacked bonuses so they read one by one
            }
        }
        is GameReward.ComboMilestone -> {
            feedback?.play(Cue.COMBO)
            val palette = if (reward.multiplier >= 3f) listOf(Arcade.Magenta, Arcade.Violet, Arcade.Gold, androidx.compose.ui.graphics.Color.White) else Arcade.goldPalette
            fx.burst(BurstPreset.COMBO, fx.center, palette)
            fx.floatText("COMBO ${reward.combo}!", at = fx.center, color = if (reward.multiplier >= 3f) Arcade.Magenta else Arcade.Gold, size = FloaterSize.HUGE, subtitle = "×${fmt(reward.multiplier)} XP")
            fx.shake(0.35f)
        }
        is GameReward.ComboBroken -> {
            feedback?.play(Cue.COMBO_BREAK)
            fx.floatText("Combo lost", color = Arcade.TextDim, size = FloaterSize.SMALL)
        }
        is GameReward.LevelUp -> celebrations.big += BigMoment.LevelUp(reward.level, reward.rank, reward.newRank)
        is GameReward.GoalMet -> celebrations.big += BigMoment.Goal(reward.deck, reward.streak.coerceAtLeast(1))
        is GameReward.AchievementUnlocked -> {
            val a = reward.achievement
            celebrations.toast(a.icon, "Achievement · ${a.rarity.label}", a.title, "${a.description} · +${a.rarity.xp} XP", Arcade.rarity(a.rarity), Cue.ACHIEVEMENT, a.rarity)
        }
        is GameReward.QuestCompleted -> celebrations.toast("📜", "Quest complete", reward.quest.title, "+${reward.quest.reward} XP", Arcade.Gold, Cue.QUEST)
        GameReward.AllQuestsComplete -> celebrations.toast("🎁", "All quests done", "Chest earned!", "Open it from the Learn screen", Arcade.Lime, Cue.QUEST)
        is GameReward.ChestEarned, is GameReward.SessionComplete, is GameReward.ChestOpened -> Unit
    }
}

private fun reasonLabel(reason: XpReason): String = when (reason) {
    XpReason.GOAL -> "DAILY GOAL"
    XpReason.SESSION -> "SESSION BONUS"
    XpReason.PERFECT -> "FLAWLESS BONUS"
    XpReason.QUEST -> "QUEST"
    XpReason.ACHIEVEMENT -> "ACHIEVEMENT"
    XpReason.ANSWER, XpReason.CHEST -> ""
}
