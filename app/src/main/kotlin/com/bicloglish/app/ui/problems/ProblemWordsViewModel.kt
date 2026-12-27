package com.bicloglish.app.ui.problems

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.MemoryHookRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.model.Entry
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.StrugglePolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ProblemWord(val entry: Entry, val state: ReviewState, val hook: String?) {
    val struggling: Boolean get() = StrugglePolicy.isStruggling(state)
}

data class ProblemWordsUiState(
    val loading: Boolean = true,
    val deck: Deck = Deck.TAGALOG,
    val words: List<ProblemWord> = emptyList(),
)

/** Words you have missed more than once in a deck: the ones you keep missing first. */
class ProblemWordsViewModel(
    savedStateHandle: SavedStateHandle,
    dictionary: DictionaryRepository,
    study: StudyRepository,
    hooks: MemoryHookRepository,
) : ViewModel() {
    private val deck = MutableStateFlow(
        savedStateHandle.get<String>(Routes.ARG_DECK)?.let(Deck::fromCode) ?: Deck.TAGALOG,
    )

    val uiState: StateFlow<ProblemWordsUiState> =
        combine(deck, dictionary.snapshot, study.states, hooks.hooks) { deck, snapshot, states, hookMap ->
            if (!snapshot.isLoaded || states == null) return@combine ProblemWordsUiState(deck = deck)
            val words = states.values
                .filter { it.deck == deck && it.misses >= MIN_MISSES }
                .mapNotNull { s -> snapshot.entry(s.entryId)?.let { ProblemWord(it, s, hookMap?.get(s.key)) } }
                .sortedWith(compareByDescending<ProblemWord> { it.struggling }.thenByDescending { it.state.misses })
            ProblemWordsUiState(loading = false, deck = deck, words = words)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProblemWordsUiState())

    fun selectDeck(next: Deck) {
        deck.value = next
    }

    private companion object {
        const val MIN_MISSES = 2
    }
}
