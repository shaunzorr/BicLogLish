package com.bicloglish.app.ui.saved

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.EmptyState
import com.bicloglish.app.ui.components.EntryCard
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language

private enum class SavedTab(val label: String) { FAVORITES("Saved"), MY_WORDS("My words") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedScreen(
    onEntryClick: (String) -> Unit,
    onAddWord: () -> Unit,
    onBackup: () -> Unit,
    onUpdates: () -> Unit,
    viewModel: SavedViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = SavedTab.entries[tabIndex]

    ScreenScaffold(
        title = "Saved",
        actions = {
            var menuOpen by remember { mutableStateOf(false) }
            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More") }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Backup & restore") }, onClick = { menuOpen = false; onBackup() })
                DropdownMenuItem(text = { Text("App updates") }, onClick = { menuOpen = false; onUpdates() })
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddWord,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add word") },
                containerColor = Arcade.Primary,
                contentColor = Arcade.Ink,
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tabIndex) {
                SavedTab.entries.forEachIndexed { index, item ->
                    Tab(selected = index == tabIndex, onClick = { tabIndex = index }, text = { Text(item.label) })
                }
            }
            when (tab) {
                SavedTab.FAVORITES -> EntryList(
                    entries = state.favorites,
                    favoriteIds = state.favoriteIds,
                    onEntryClick = onEntryClick,
                    emptyTitle = "No saved words yet",
                    emptyMessage = "Tap the heart on any word to keep it here and practise it from Play → Free practice.",
                )
                SavedTab.MY_WORDS -> EntryList(
                    entries = state.myWords,
                    favoriteIds = state.favoriteIds,
                    onEntryClick = onEntryClick,
                    emptyTitle = "No words of your own yet",
                    emptyMessage = "Learned a word from someone? Tap \"Add word\" to put it in your dictionary.",
                )
            }
        }
    }
}

@Composable
private fun EntryList(
    entries: List<Entry>,
    favoriteIds: Set<String>,
    onEntryClick: (String) -> Unit,
    emptyTitle: String,
    emptyMessage: String,
) {
    if (entries.isEmpty()) {
        EmptyState(emptyTitle, emptyMessage)
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(entries, key = { it.id }) { entry ->
            EntryCard(
                entry = entry,
                preferred = Language.BIKOL,
                isFavorite = entry.id in favoriteIds,
                onClick = { onEntryClick(entry.id) },
            )
        }
    }
}
