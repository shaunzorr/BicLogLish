package com.bicloglish.app.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.core.game.DailyQuests
import com.bicloglish.core.game.Quest
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Today's three quests, with the chest you earn for finishing all of them. */
@Composable
fun QuestPanel(quests: DailyQuests?, modifier: Modifier = Modifier) {
    ArcadePanel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Daily quests", style = MaterialTheme.typography.titleMedium, color = Arcade.Text)
            Spacer(Modifier.weight(1f))
            val minutes = ChronoUnit.MINUTES.between(LocalTime.now(), LocalTime.MAX).toInt()
            Text("${minutes / 60}h ${minutes % 60}m left", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
        }
        if (quests == null) {
            Text("Answer a card to reveal today's quests.", style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim)
        } else {
            quests.quests.forEach { QuestRow(it) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (quests.chestAwarded) "🎉" else "🎁", fontSize = 18.sp)
                Text(
                    if (quests.chestAwarded) "  All done: chest earned!" else "  Finish all three for a chest",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (quests.chestAwarded) Arcade.Success else Arcade.TextDim,
                )
            }
        }
    }
}

@Composable
private fun QuestRow(quest: Quest) {
    val color = if (quest.done) Arcade.Success else Arcade.Primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).then(if (quest.done) Modifier.background(color) else Modifier.border(2.dp, Arcade.Outline, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            if (quest.done) Text("✓", color = Arcade.Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(quest.title, style = MaterialTheme.typography.bodyMedium, color = if (quest.done) Arcade.TextDim else Arcade.Text)
            GlowProgress(quest.fraction, color, height = 8.dp)
        }
        Column(Modifier.width(64.dp), horizontalAlignment = Alignment.End) {
            Text("${quest.progress}/${quest.target}", style = MaterialTheme.typography.labelMedium, color = Arcade.TextDim)
            Text("+${quest.reward} XP", style = MaterialTheme.typography.labelLarge, color = Arcade.Gold)
        }
    }
}

/**
 * The standard panel: an opaque surface with a quiet 1dp outline. [accent] tints the outline only
 * when a panel needs to signal something (a language, a rarity); leave it null otherwise.
 */
@Composable
fun ArcadePanel(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Arcade.Surface)
            .border(1.dp, accent?.copy(alpha = 0.7f) ?: Arcade.Outline, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}
