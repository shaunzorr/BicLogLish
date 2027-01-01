package com.bicloglish.app.ui.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import com.bicloglish.app.ui.theme.labelCaps
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.components.AppCards
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import androidx.compose.foundation.layout.Spacer
import com.bicloglish.app.ui.components.SpeakButton
import com.bicloglish.app.ui.components.UsageExampleBlock
import com.bicloglish.app.ui.components.WordBreakdownBlock
import com.bicloglish.app.ui.components.MemoryHookEditor
import com.bicloglish.core.morphology.WordBreakdown
import com.bicloglish.core.study.Deck
import com.bicloglish.app.ui.components.EmptyState
import com.bicloglish.app.ui.components.LanguageTag
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language

@Composable
fun EntryDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onEntryClick: (String) -> Unit,
    viewModel: EntryDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val entry = state.entry
    var confirmDelete by remember { mutableStateOf(false) }

    ScreenScaffold(
        title = entry?.headword ?: "",
        onBack = onBack,
        actions = {
            if (entry != null) {
                IconButton(onClick = viewModel::toggleFavorite) {
                    Icon(
                        if (state.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (state.isFavorite) "Remove from saved" else "Save",
                        tint = if (state.isFavorite) Arcade.Danger else Arcade.Text,
                    )
                }
                if (entry.isUserEntry) {
                    IconButton(onClick = { onEdit(entry.id) }) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                }
            }
        },
    ) { padding ->
        when {
            entry != null -> EntryDetailContent(
                entry = entry,
                family = state.family,
                breakdowns = state.breakdowns,
                hooks = state.hooks,
                onSaveHook = viewModel::saveHook,
                onEntryClick = onEntryClick,
                modifier = Modifier.padding(padding),
            )
            state.isLoaded -> EmptyState("Entry not found", "It may have been deleted.", Modifier.padding(padding))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this word?") },
            text = { Text("This removes it from My Words. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete(onDeleted = onBack)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun EntryDetailContent(
    entry: Entry,
    family: List<Entry>,
    breakdowns: List<WordBreakdown>,
    hooks: Map<Deck, String>,
    onSaveHook: (Deck, String) -> Unit,
    onEntryClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = {}, label = { Text(entry.partOfSpeech.label) })
            if (entry.categoryKey.isNotBlank()) AssistChip(onClick = {}, label = { Text(entry.category.label) })
        }

        val primary = entry.primaryLanguage
        (listOf(primary) + listOf(Language.BIKOL, Language.ENGLISH, Language.TAGALOG).filter { it != primary }).forEach { language ->
            // The short card meaning leads; the dictionary's full definition follows below.
            val text = if (language == Language.ENGLISH && entry.gloss.isNotBlank()) entry.gloss else entry.text(language)
            if (text.isNotBlank()) LanguageBlock(language, text, emphasised = language == primary)
        }
        if (entry.gloss.isNotBlank() && entry.english.length > entry.gloss.length + 8) {
            InfoCard(title = "Full definition") { Text(entry.english, style = MaterialTheme.typography.bodyMedium) }
        }
        if (entry.bikol.isBlank()) {
            Text(
                "No Bikol translation yet. If you know it, add it as your own word.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (breakdowns.isNotEmpty()) {
            InfoCard(title = "How it's built") {
                breakdowns.forEach { WordBreakdownBlock(it, onRootClick = onEntryClick) }
            }
        }
        // A hook per language you study the word in.
        val hookDecks = Deck.entries.filter { entry.text(it.language).isNotBlank() }
        if (hookDecks.isNotEmpty()) {
            InfoCard(title = "Memory hooks") {
                hookDecks.forEach { deck ->
                    MemoryHookEditor(
                        hook = hooks[deck],
                        word = entry.text(deck.language).substringBefore('/').trim(),
                        onSave = { onSaveHook(deck, it) },
                        label = deck.label,
                    )
                }
            }
        }

        val examples = entry.examples
        if (examples.isNotEmpty()) {
            InfoCard(title = if (examples.size > 1) "Examples" else "Example") {
                examples.forEach { UsageExampleBlock(it) }
            }
        }
        if (entry.note.isNotBlank()) {
            InfoCard(title = "Note") { Text(entry.note, style = MaterialTheme.typography.bodyLarge) }
        }
        if (family.isNotEmpty()) {
            InfoCard(title = if (entry.root.isNotBlank()) "Word family (root: ${entry.root})" else "Word family") {
                family.forEach { member ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onEntryClick(member.id) }.padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            member.headword,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = languageColor(member.primaryLanguage),
                            modifier = Modifier.weight(0.4f),
                        )
                        Text(
                            member.english,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.6f),
                        )
                    }
                }
            }
        }
        if (entry.isRare) {
            Text(
                "Rare, old-fashioned or regional: you may not hear this in everyday speech.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (entry.isFromWiktionary) {
            Text(
                if (entry.primaryLanguage == Language.TAGALOG) {
                    "Source: Tagalog entries on Wiktionary (CC BY-SA 4.0)."
                } else {
                    "Source: Wiktionary (CC BY-SA 4.0). Tagalog was matched automatically by meaning and may be approximate."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "Long-press a word to copy it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LanguageBlock(language: Language, text: String, emphasised: Boolean) {
    val clipboard = LocalClipboardManager.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = AppCards.colors(),
        border = if (emphasised) BorderStroke(1.5.dp, languageColor(language)) else AppCards.border,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageTag(language)
                Text(language.displayName, style = MaterialTheme.typography.labelLarge, color = languageColor(language))
                Spacer(Modifier.weight(1f))
                SpeakButton(text, language)
            }
            Text(
                text = text,
                style = if (emphasised) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                fontWeight = if (emphasised) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier.copyOnLongPress { clipboard.setText(AnnotatedString(text)) },
            )
        }
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), colors = AppCards.colors(), border = AppCards.border) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title.uppercase(), style = labelCaps(12), color = Arcade.TextDim)
            content()
        }
    }
}
