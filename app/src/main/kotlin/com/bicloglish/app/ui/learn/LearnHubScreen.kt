package com.bicloglish.app.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class LearnHubUiState(val dueCount: Int = 0, val learnedCount: Int = 0)

class LearnHubViewModel(dictionary: DictionaryRepository, study: StudyRepository) : ViewModel() {
    val uiState: StateFlow<LearnHubUiState> = combine(dictionary.snapshot, study.states) { snapshot, states ->
        val today = LocalDate.now().toEpochDay()
        val known = states.orEmpty().filterKeys { snapshot.entry(it) != null }
        LearnHubUiState(dueCount = known.values.count { it.isDue(today) }, learnedCount = known.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LearnHubUiState())
}

@Composable
fun LearnHubScreen(
    onReview: () -> Unit,
    onPractice: () -> Unit,
    onGrammar: () -> Unit,
    viewModel: LearnHubViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ScreenScaffold(title = "Learn") { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HubCard(
                title = "Daily review",
                subtitle = when {
                    state.learnedCount == 0 -> "Start learning words with spaced repetition"
                    state.dueCount == 0 -> "Nothing due. ${state.learnedCount} words in your memory deck. New words are waiting."
                    else -> "${state.dueCount} due now · ${state.learnedCount} words in your deck"
                },
                color = MaterialTheme.colorScheme.secondaryContainer,
                onClick = onReview,
            )
            HubCard(
                title = "Free practice",
                subtitle = "Quick flashcards by topic. Doesn't affect your review schedule.",
                color = MaterialTheme.colorScheme.primaryContainer,
                onClick = onPractice,
            )
            HubCard(
                title = "Grammar guide",
                subtitle = "Markers, pronouns, verbs and how Bikol differs from Tagalog",
                color = MaterialTheme.colorScheme.tertiaryContainer,
                onClick = onGrammar,
            )
        }
    }
}

@Composable
private fun HubCard(title: String, subtitle: String, color: Color, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = color),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
