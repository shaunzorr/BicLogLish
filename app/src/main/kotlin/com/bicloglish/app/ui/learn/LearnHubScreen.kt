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
import com.bicloglish.app.ui.theme.displayStyle
import com.bicloglish.app.ui.theme.labelCaps
import androidx.compose.ui.text.font.FontWeight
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
        combine(study.states, study.choices) { states, choices -> states to choices },
        progress.stats(Deck.BIKOL),
        progress.stats(Deck.TAGALOG),
        game.profile,
    ) { snapshot, (states, choices), bikolStats, tagalogStats, profile ->
        val today = LocalDate.now().toEpochDay()
        LearnHubUiState(
            decks = Deck.entries.map { deck ->
                val studied = snapshot.studied(deck, choices)
                val deckStates = states.orEmpty().values.filter { it.deck == deck && it.entryId in studied }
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
    onProblemWords: () -> Unit,
    onConfusedPairs: () -> Unit,
    onListening: () -> Unit,
    onWordList: () -> Unit,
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
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Play ${summary.deck.label}", style = displayStyle(24))
                        Text(
                            when {
                                summary.learnedCount == 0 -> "Start learning with spaced repetition"
                                summary.dueCount == 0 -> "Nothing due · ${summary.learnedCount} words in your deck"
                                else -> "${summary.dueCount} due now · ${summary.learnedCount} words"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Text("▶", fontSize = 24.sp)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("⚡", "Free practice", "Whole deck, saved words or a topic", onPractice, Modifier.weight(1f))
                HubTile("📘", "Grammar", "Word building, markers, verbs", onGrammar, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("🎧", "Listening", "Hear Tagalog, catch the meaning", onListening, Modifier.weight(1f))
                HubTile("📋", "My words", "See what's coming, drop what's not useful", onWordList, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("🎯", "Goals", "Targets, rest days, reminders", onGoals, Modifier.weight(1f))
                HubTile("🧩", "Problem words", "The ones you keep missing", onProblemWords, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("🔀", "Confused pairs", "Tell look-alikes apart", onConfusedPairs, Modifier.weight(1f))
                HubTile("🏆", "Trophies", "${profile?.achievements?.size ?: 0} unlocked", onTrophies, Modifier.weight(1f))
            }
            Spacer(Modifier.size(8.dp))
        }
    }
}

@Composable
private fun PlayerCard(profile: PlayerProfile, onOpenChest: () -> Unit, onClick: () -> Unit) {
    val level = profile.level
    ArcadePanel(Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LevelBadge(level.level, 64.dp)
            Column(Modifier.weight(1f)) {
                Text(level.rank.title, style = displayStyle(26), color = Arcade.Text)
                Text("Level ${level.level} · ${profile.xp} XP total", style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim)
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
                ) { Text("🎁 Open ×${profile.chests}") }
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
    ArcadePanel(modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick), accent = color) {
        Text(summary.deck.label.uppercase(), style = labelCaps(13), color = color)
        Row(verticalAlignment = Alignment.Bottom) {
            StreakFlame(
                intensity = if (streak == 0) 0f else (0.3f + streak / 30f).coerceAtMost(1f),
                modifier = Modifier.size(46.dp, 58.dp),
            )
            Column(Modifier.padding(start = 6.dp)) {
                Text("$streak", style = displayStyle(34), color = if (streak > 0) Arcade.Text else Arcade.TextDim)
                Text("day streak", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
            }
        }
        if (stats != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoalRing(stats.todayCount.toFloat() / stats.target, if (stats.todayMet) Arcade.Success else color)
                Text(
                    if (stats.todayMet) "  Goal done!" else "  ${stats.todayCount}/${stats.target} today",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (stats.todayMet) Arcade.Success else Arcade.Text,
                )
            }
            if (atRisk) {
                Text("Keep it alive today", style = MaterialTheme.typography.labelLarge, color = Arcade.Danger)
            } else {
                Text("Best: ${stats.best}", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
            }
        }
    }
}

@Composable
private fun GoalRing(fraction: Float, color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        drawArc(Arcade.Track, 0f, 360f, false, style = stroke)
        drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, style = stroke)
    }
}

@Composable
private fun HubTile(icon: String, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val fx = LocalFx.current
    ArcadePanel(
        modifier.clip(RoundedCornerShape(20.dp)).clickable { fx.feedback?.play(Cue.TAP); onClick() },
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column {
                Text(icon, fontSize = 26.sp)
                Text(title, style = MaterialTheme.typography.titleMedium, color = Arcade.Text)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim, textAlign = TextAlign.Start)
            }
        }
    }
}
