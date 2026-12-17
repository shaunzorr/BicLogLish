package com.bicloglish.app.ui.browse

import androidx.compose.foundation.layout.Arrangement
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.components.AppCards
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.EmptyState
import com.bicloglish.app.ui.components.EntryCard
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.core.model.Language

@Composable
fun BrowseScreen(
    onCategoryClick: (String) -> Unit,
    viewModel: BrowseViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    ScreenScaffold(title = "Browse by topic") { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(categories, key = { it.category.key }) { summary ->
                Card(
                    onClick = { onCategoryClick(summary.category.key) },
                    colors = AppCards.colors(),
                    border = AppCards.border,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(summary.category.label, style = MaterialTheme.typography.titleMedium)
                        Text("${summary.count} entries", style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim)
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryEntriesScreen(
    onBack: () -> Unit,
    onEntryClick: (String) -> Unit,
    viewModel: CategoryEntriesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ScreenScaffold(title = state.category.label, onBack = onBack) { padding ->
        if (state.entries.isEmpty()) {
            EmptyState("Nothing here yet", "No entries in this topic.", Modifier.padding(padding))
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.entries, key = { it.id }) { entry ->
                    EntryCard(
                        entry = entry,
                        preferred = Language.BIKOL,
                        isFavorite = entry.id in state.favoriteIds,
                        onClick = { onEntryClick(entry.id) },
                    )
                }
            }
        }
    }
}
