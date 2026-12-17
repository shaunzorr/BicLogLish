package com.bicloglish.app.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.game.Cue
import com.bicloglish.app.game.GameRepository
import com.bicloglish.app.game.GameSettings
import com.bicloglish.app.game.GameSettingsRepository
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.fx.GameButton
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.fx.pulse
import com.bicloglish.app.ui.fx.shine
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.Display
import com.bicloglish.app.ui.theme.glowStyle
import com.bicloglish.core.game.Achievement
import com.bicloglish.core.game.Achievements
import com.bicloglish.core.game.Levels
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.Stat
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TrophyViewModel(game: GameRepository, private val settingsRepository: GameSettingsRepository) : ViewModel() {
    val profile: StateFlow<PlayerProfile?> = game.profile
    val settings: StateFlow<GameSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameSettings())

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }
}

@Composable
fun TrophyScreen(onBack: () -> Unit, viewModel: TrophyViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val celebrations = LocalCelebrations.current
    val p = profile ?: PlayerProfile()

    ScreenScaffold(title = "Trophies", onBack = onBack) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val level = p.level
            ArcadePanel(accent = Arcade.Gold) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LevelBadge(level.level, 84.dp)
                    Column(Modifier.weight(1f)) {
                        Text(level.rank.title, style = glowStyle(30, Arcade.Gold, 16f), color = Color.White)
                        Text("“${level.rank.meaning}” · ${p.xp} XP", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
                        val next = Levels.ranks.firstOrNull { it.minLevel > level.level }
                        if (next != null) {
                            Text("Next rank: ${next.title} at level ${next.minLevel}", style = MaterialTheme.typography.labelSmall, color = Arcade.Magenta)
                        }
                    }
                }
                XpBar(level)
                if (p.chests > 0) {
                    GameButton(onClick = celebrations::openChest, color = Arcade.Gold, cue = Cue.CHEST_SHAKE, modifier = Modifier.fillMaxWidth().pulse(amount = 0.03f)) {
                        Text("🎁 OPEN ${p.chests} CHEST${if (p.chests == 1) "" else "S"}", fontFamily = Display, fontSize = 18.sp)
                    }
                }
            }

            Text("STATS", fontFamily = Display, fontSize = 18.sp, color = Arcade.Cyan)
            val answers = p.stat(Stat.ANSWERS)
            val stats = listOf(
                "Cards answered" to "$answers",
                "Accuracy" to if (answers == 0) "-" else "${p.stat(Stat.CORRECT) * 100 / answers}%",
                "Best combo" to "${p.stat(Stat.BEST_COMBO)}",
                "Words started" to "${p.stat(Stat.WORDS_INTRODUCED)}",
                "Typed right" to "${p.stat(Stat.TYPED_CORRECT)}",
                "Flawless reviews" to "${p.stat(Stat.PERFECT_SESSIONS)}",
                "Goals met" to "${p.stat(Stat.GOALS_MET)}",
                "Quests done" to "${p.stat(Stat.QUESTS_DONE)}",
                "Chests opened" to "${p.stat(Stat.CHESTS_OPENED)}",
                "Streak shields" to "${p.shields}/${PlayerProfile.MAX_SHIELDS}",
            )
            stats.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (label, value) ->
                        ArcadePanel(Modifier.weight(1f)) {
                            Text(value, style = glowStyle(24, Arcade.Cyan, 10f), color = Color.White)
                            Text(label.uppercase(), fontFamily = Display, fontSize = 11.sp, color = Arcade.TextDim)
                        }
                    }
                }
            }

            Text("ACHIEVEMENTS · ${p.achievements.size}/${Achievements.all.size}", fontFamily = Display, fontSize = 18.sp, color = Arcade.Magenta)
            Achievements.all.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { a -> AchievementTile(a, a.id in p.achievements, Modifier.weight(1f)) }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            Text("EFFECTS", fontFamily = Display, fontSize = 18.sp, color = Arcade.Lime)
            ArcadePanel {
                SettingSwitch("Sound effects", settings.sound) { v -> viewModel.updateSettings { it.copy(sound = v) } }
                SettingSwitch("Vibration", settings.haptics) { v -> viewModel.updateSettings { it.copy(haptics = v) } }
                SettingSwitch("Reduced effects (saves battery)", settings.reducedEffects) { v -> viewModel.updateSettings { it.copy(reducedEffects = v) } }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AchievementTile(achievement: Achievement, unlocked: Boolean, modifier: Modifier = Modifier) {
    val color = if (unlocked) Arcade.rarity(achievement.rarity) else Arcade.Outline
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(color.copy(alpha = if (unlocked) 0.28f else 0.08f), Arcade.Panel.copy(alpha = 0.9f))))
            .border(1.5.dp, color.copy(alpha = if (unlocked) 0.9f else 0.4f), shape)
            .shine(enabled = unlocked, periodMs = 3000 + achievement.id.length * 97)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(color.copy(alpha = if (unlocked) 0.3f else 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (unlocked) achievement.icon else "🔒", fontSize = 24.sp, modifier = Modifier.graphicsLayer { alpha = if (unlocked) 1f else 0.6f })
        }
        Text(achievement.title, fontFamily = Display, fontSize = 13.sp, color = if (unlocked) Color.White else Arcade.TextDim, textAlign = TextAlign.Center, maxLines = 2)
        Text(achievement.description, style = MaterialTheme.typography.labelSmall, color = Arcade.TextDim, textAlign = TextAlign.Center, maxLines = 3)
        Text(achievement.rarity.label.uppercase(), fontFamily = Display, fontSize = 10.sp, color = color)
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val fx = LocalFx.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = { fx.feedback?.play(Cue.TAP); onChange(it) },
            colors = SwitchDefaults.colors(checkedTrackColor = Arcade.Lime, checkedThumbColor = Color.White),
        )
    }
}
