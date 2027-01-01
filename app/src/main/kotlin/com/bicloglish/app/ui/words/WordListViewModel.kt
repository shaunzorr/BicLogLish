package com.bicloglish.app.ui.words

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.model.Entry
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.NewCardPicker
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.StudyChoices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class WordTab(val label: String) { COMING("Coming up"), LEARNING("Learning"), DROPPED("Dropped") }

data class WordListUiState(
    val loading: Boolean = true,
    val deck: Deck = Deck.TAGALOG,
    val lists: Map<WordTab, List<Entry>> = emptyMap(),
)

/** Every word a deck teaches: what's next, what you're learning, and what has been dropped. */
@OptIn(ExperimentalCoroutinesApi::class)
class WordListViewModel(
    savedStateHandle: SavedStateHandle,
    dictionary: DictionaryRepository,
    private val study: StudyRepository,
) : ViewModel() {
    private val deck = MutableStateFlow(savedStateHandle.get<String>(Routes.ARG_DECK)?.let(Deck::fromCode) ?: Deck.TAGALOG)

    val uiState: StateFlow<WordListUiState> = deck.flatMapLatest { deck ->
        combine(dictionary.snapshot, study.states, study.choices, dictionary.favoriteIds, study.settings(deck)) { snapshot, states, choices, favorites, settings ->
            if (!snapshot.isLoaded || states == null || choices == null) return@combine WordListUiState(deck = deck)
            val studied = snapshot.studied(deck, choices)
            fun started(e: Entry) = ReviewState.keyOf(deck, e.id) in states
            val coming = NewCardPicker.candidates(studied.values.toList(), favorites, settings.source, deck) { e ->
                e.card(settings.direction.prompt).isNotBlank() && e.card(settings.direction.answer).isNotBlank()
            }.filterNot(::started)
            val mine = states.values.filter { it.deck == deck }
            WordListUiState(
                loading = false,
                deck = deck,
                lists = mapOf(
                    WordTab.COMING to coming,
                    WordTab.LEARNING to mine.sortedByDescending { it.introducedDay }.mapNotNull { studied[it.entryId] },
                    WordTab.DROPPED to dropped(snapshot.entries, deck, choices, ::started),
                ),
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WordListUiState())

    fun selectDeck(next: Deck) {
        deck.value = next
    }

    fun setStudied(entry: Entry, study: Boolean) {
        viewModelScope.launch { this@WordListViewModel.study.setStudied(deck.value, entry.id, study) }
    }

    /** Words you skipped, and ones the app dropped that you had already started. */
    private fun dropped(entries: List<Entry>, deck: Deck, choices: StudyChoices, started: (Entry) -> Boolean): List<Entry> =
        entries.filter { e ->
            !choices.studies(deck, e) && (started(e) || choices.byKey[ReviewState.keyOf(deck, e.id)] == false)
        }
}
