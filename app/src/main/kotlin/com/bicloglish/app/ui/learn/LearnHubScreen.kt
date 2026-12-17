package com.bicloglish.app.ui.learn

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.ProgressRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.game.Cue
import com.bicloglish.app.game.GameRepository
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.fx.GameButton
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.fx.StreakFlame
import com.bicloglish.app.ui.fx.pulse
import com.bicloglish.app.ui.game.ArcadePanel
import com.bicloglish.app.ui.game.CounterPill
import com.bicloglish.app.ui.game.LevelBadge
import com.bicloglish.app.ui.game.LocalCelebrations
import com.bicloglish.app.ui.game.QuestPanel
import com.bicloglish.app.ui.game.XpBar
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.Display
import com.bicloglish.app.ui.theme.glowStyle
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.Quests
import com.bicloglish.core.progress.StreakStats
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DeckSummary(val deck: Deck, val dueCount: Int, val learnedCount: Int, val stats: StreakStats?)

data class LearnHubUiState(
    val decks: List<DeckSummary> = emptyList(),
    val profile: PlayerProfile? = null,
)

class LearnHubViewModel(
    dictionary: DictionaryRepository,
    study: StudyRepository,
    progress: ProgressRepository,
    game: GameRepository,
) : ViewModel() {
    val uiState: StateFlow<LearnHubUiState> = combine(
        dictionary.snapshot,
        study.states,
        progress.stats(Deck.BIKOL),
        progress.stats(Deck.TAGALOG),
        game.profile,
    ) { snapshot, states, bikolStats, tagalogStats, profile ->
        val today = LocalDate.now().toEpochDay()
        val known = states.orEmpty().values.filter { snapshot.entry(it.entryId) != null }
        LearnHubUiState(
            decks = Deck.entries.map { deck ->
                val deckStates = known.filter { it.deck == deck }
                DeckSummary(
                    deck = deck,
                    dueCount = deckStates.count { it.isDue(today) },
                    learnedCount = deckStates.size,
                    stats = if (deck == Deck.BIKOL) bikolStats else tagalogStats,
                )
            },
            profile = profile,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LearnHubUiState())

    init {
        // A day may have passed since the app started: let shields save yesterday's streak.
        viewModelScope.launch { progress.reconcileShields() }
    }
}

@Composable
fun LearnHubScreen(
    onReview: (Deck) -> Unit,
    onPractice: () -> Unit,
    onGrammar: () -> Unit,
    onGoals: () -> Unit,
    onTrophies: () -> Unit,
    viewModel: LearnHubViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val profile = state.profile
    val celebrations = LocalCelebrations.current
    val fx = LocalFx.current

    ScreenScaffold(
        title = "BicLogLish",
        actions = { TextButton(onClick = { fx.feedback?.play(Cue.TAP); onTrophies() }) { Text("🏆", fontSize = 22.sp) } },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (profile != null) PlayerCard(profile, onOpenChest = celebrations::openChest, onClick = onTrophies)

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                state.decks.forEach { summary -> StreakCard(summary, onClick = onGoals, modifier = Modifier.weight(1f)) }
            }

            val today = LocalDate.now().toEpochDay()
            QuestPanel(profile?.quests?.takeIf { it.day == today } ?: Quests.forDay(today))

            state.decks.forEach { summary ->
                val color = languageColor(summary.deck.language)
                GameButton(
                    onClick = { onReview(summary.deck) },
                    color = color,
                    height = 74.dp,
                    modifier = Modifier.fillMaxWidth().pulse(summary.dueCount > 0, 0.02f, 1200),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("PLAY ${summary.deck.label.uppercase()}", fontFamily = Display, fontSize = 24.sp)
                        Text(
                            when {
                                summary.learnedCount == 0 -> "Start learning with spaced repetition"
                                summary.dueCount == 0 -> "Nothing due · ${summary.learnedCount} words in your deck"
                                else -> "${summary.dueCount} due now · ${summary.learnedCount} words"
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Text("▶", fontSize = 26.sp)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("⚡", "Free practice", "Whole deck, saved words or a topic", Arcade.Gold, onPractice, Modifier.weight(1f))
                HubTile("📘", "Grammar", "Markers, pronouns, verbs", Arcade.Violet, onGrammar, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("🎯", "Goals", "Targets, rest days, reminders", Arcade.Lime, onGoals, Modifier.weight(1f))
                HubTile("🏆", "Trophies", "${profile?.achievements?.size ?: 0} unlocked", Arcade.Magenta, onTrophies, Modifier.weight(1f))
            }
            Spacer(Modifier.size(8.dp))
        }
    }
}

@Composable
private fun PlayerCard(profile: PlayerProfile, onOpenChest: () -> Unit, onClick: () -> Unit) {
    val level = profile.level
    ArcadePanel(Modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick), accent = Arcade.Gold) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LevelBadge(level.level, 64.dp)
            Column(Modifier.weight(1f)) {
                Text(level.rank.title, style = glowStyle(26, Arcade.Gold, 14f), color = Color.White)
                Text("Level ${level.level} · ${profile.xp} XP total", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
            }
        }
        XpBar(level)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CounterPill("🛡️", profile.shields, Arcade.Shield)
            CounterPill("⭐", profile.xpToday.takeIf { profile.today == LocalDate.now().toEpochDay() } ?: 0, Arcade.Gold)
            Spacer(Modifier.weight(1f))
            if (profile.chests > 0) {
                GameButton(
                    onClick = onOpenChest,
                    color = Arcade.Gold,
                    height = 44.dp,
                    cue = Cue.CHEST_SHAKE,
                    modifier = Modifier.pulse(amount = 0.07f, periodMs = 650),
                ) { Text("🎁 OPEN ×${profile.chests}", fontFamily = Display, fontSize = 16.sp) }
            }
        }
    }
}

@Composable
private fun StreakCard(summary: DeckSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val stats = summary.stats
    val color = languageColor(summary.deck.language)
    val streak = stats?.current ?: 0
    val atRisk = stats != null && streak > 0 && !stats.todayMet
    ArcadePanel(modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick), accent = color) {
        Text(summary.deck.label.uppercase(), fontFamily = Display, fontSize = 14.sp, color = color)
        Row(verticalAlignment = Alignment.Bottom) {
            StreakFlame(
                intensity = if (streak == 0) 0f else (0.3f + streak / 30f).coerceAtMost(1f),
                modifier = Modifier.size(46.dp, 58.dp),
            )
            Column(Modifier.padding(start = 6.dp)) {
                Text("$streak", style = glowStyle(34, if (streak > 0) Arcade.Lava else Arcade.TextDim, 14f), color = Color.White)
                Text("DAY STREAK", fontFamily = Display, fontSize = 11.sp, color = Arcade.TextDim)
            }
        }
        if (stats != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoalRing(stats.todayCount.toFloat() / stats.target, if (stats.todayMet) Arcade.Lime else color)
                Text(
                    if (stats.todayMet) "  Goal done!" else "  ${stats.todayCount}/${stats.target} today",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (stats.todayMet) Arcade.Lime else Arcade.Text,
                )
            }
            if (atRisk) {
                Text("Keep it alive!", fontFamily = Display, fontSize = 13.sp, color = Arcade.Red, modifier = Modifier.pulse(amount = 0.08f, periodMs = 600))
            } else {
                Text("Best: ${stats.best}", style = MaterialTheme.typography.labelSmall, color = Arcade.TextDim)
            }
        }
    }
}

@Composable
private fun GoalRing(fraction: Float, color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        drawArc(Color(0xFF0B0B2A), 0f, 360f, false, style = stroke)
        drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, style = stroke)
    }
}

@Composable
private fun HubTile(icon: String, title: String, subtitle: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val fx = LocalFx.current
    ArcadePanel(
        modifier.clip(RoundedCornerShape(22.dp)).clickable { fx.feedback?.play(Cue.TAP); onClick() },
        accent = color,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column {
                Text(icon, fontSize = 26.sp)
                Text(title, fontFamily = Display, fontSize = 18.sp, color = Color.White)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Arcade.TextDim, textAlign = TextAlign.Start)
            }
        }
    }
}
