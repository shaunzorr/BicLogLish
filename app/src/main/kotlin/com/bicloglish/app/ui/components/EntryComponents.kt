package com.bicloglish.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import com.bicloglish.app.ui.theme.Arcade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language

@Composable
fun LanguageTag(language: Language, modifier: Modifier = Modifier) {
    val color = languageColor(language)
    Surface(
        modifier = modifier,
        color = AppCards.tint(color, 0.18f),
        contentColor = color,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = language.code,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** List row for an entry: the [primary] language large, the other two underneath. */
@Composable
fun EntryCard(
    entry: Entry,
    preferred: Language,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Tagalog-only entries have no Bikol: show their Tagalog headword instead of a blank title.
    val primary = if (entry.text(preferred).isBlank()) entry.primaryLanguage else preferred
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = AppCards.colors(),
        border = AppCards.border,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LanguageTag(primary)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = entry.text(primary),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isFavorite) {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = "Saved",
                        tint = Arcade.Danger,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Language.entries.filter { it != primary }.forEach { other ->
                val text = entry.text(other)
                if (text.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Text(
                            text = other.code,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = languageColor(other),
                            modifier = Modifier.width(36.dp),
                        )
                        Text(text, style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyState(title: String, message: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
