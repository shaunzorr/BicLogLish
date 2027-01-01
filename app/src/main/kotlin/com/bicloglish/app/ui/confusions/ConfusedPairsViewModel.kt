package com.bicloglish.app.ui.confusions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.ConfusionRepository
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.MemoryHookRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.game.AnswerRecorder
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.confusion.ConfusedPair
import com.bicloglish.core.confusion.DrillQuestion
import com.bicloglish.core.confusion.LookAlikes
import com.bicloglish.core.confusion.PairDrill
import com.bicloglish.core.model.Entry
import com.bicloglish.core.morphology.WordBreakdown
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Two words to tell apart: a recorded mix-up ([pair] set) or a look-alike from your deck ([pair] null). */
data class PairItem(val deck: Deck, val a: Entry, val b: Entry, val pair: ConfusedPair?) {
    val id: String get() = ConfusedPair.keyOf(deck, a.id, b.id)
}

/** A drill in progress: [index] -1 is the side-by-side study card, then each question in turn. */
data class DrillState(
    val item: PairItem,
    val questions: List<DrillQuestion>,
    val index: Int = -1,
    val picked: Int? = null,
    val score: Int = 0,
) {
    val question: DrillQuestion? get() = questions.getOrNull(index)
    val isFinished: Boolean get() = index >= questions.size
}

data class ConfusedPairsUiState(
    val loading: Boolean = true,
    val deck: Deck = Deck.TAGALOG,
    val mixUps: List<PairItem> = emptyList(),
    val lookAlikes: List<PairItem> = emptyList(),
)

class ConfusedPairsViewModel(
    savedStateHandle: SavedStateHandle,
    private val dictionary: DictionaryRepository,
    study: StudyRepository,
    private val confusions: ConfusionRepository,
    hookRepository: MemoryHookRepository,
    private val recorder: AnswerRecorder,
) : ViewModel() {
    private val deck = MutableStateFlow(savedStateHandle.get<String>(Routes.ARG_DECK)?.let(Deck::fromCode) ?: Deck.TAGALOG)

    val uiState: StateFlow<ConfusedPairsUiState> =
        combine(deck, dictionary.snapshot, study.states, confusions.pairs, study.choices) { deck, snapshot, states, pairs, choices ->
            val studied = snapshot.studied(deck, choices)
            if (!snapshot.isLoaded || states == null || pairs == null) return@combine ConfusedPairsUiState(deck = deck)
            val mixUps = pairs.values.filter { it.deck == deck }
                .mapNotNull { p ->
                    val a = snapshot.entry(p.firstId) ?: return@mapNotNull null
                    val b = snapshot.entry(p.secondId) ?: return@mapNotNull null
                    PairItem(deck, a, b, p)
                }
                .sortedWith(compareBy<PairItem> { it.pair!!.isSorted }.thenByDescending { it.pair!!.count })
            // Look-alikes among words you've learned (recalled at least once): contrast helps once both are known.
            val learned = states.values.filter { it.deck == deck && (it.reps > 0 || it.streak > 0) }.mapNotNull { studied[it.entryId] }
            val recorded = mixUps.map { it.id }.toSet()
            val lookAlikes = LookAlikes.pairs(learned, deck.language)
                .map { (a, b) -> PairItem(deck, a, b, null) }
                .filter { it.id !in recorded }
            ConfusedPairsUiState(loading = false, deck = deck, mixUps = mixUps, lookAlikes = lookAlikes)
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConfusedPairsUiState())

    /** Your memory hooks for the deck, by entry id. */
    val hooks: StateFlow<Map<String, String>> = combine(deck, hookRepository.hooks) { deck, all ->
        val prefix = "${deck.code}:"
        all.orEmpty().filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _drill = MutableStateFlow<DrillState?>(null)
    val drill: StateFlow<DrillState?> = _drill

    fun selectDeck(next: Deck) {
        deck.value = next
    }

    fun breakdown(entry: Entry): WordBreakdown? = dictionary.snapshot.value.breakdowns.of(entry, deck.value.language).firstOrNull()

    fun startDrill(item: PairItem) {
        _drill.value = DrillState(item, PairDrill.build(item.a, item.b, item.deck.language))
    }

    /** From the side-by-side card to the questions. */
    fun beginQuestions() = _drill.update { it?.copy(index = 0, picked = null) }

    fun pick(option: Int) {
        val d = _drill.value ?: return
        val q = d.question ?: return
        if (d.picked != null) return
        val correct = option == q.correct
        _drill.value = d.copy(picked = option, score = d.score + if (correct) 1 else 0)
        // Drill answers count as practice: daily goal, streak and XP, never the review schedule.
        viewModelScope.launch { recorder.practice(d.item.deck, known = correct) }
    }

    fun next() {
        val d = _drill.value ?: return
        val advanced = d.copy(index = d.index + 1, picked = null)
        _drill.value = advanced
        if (advanced.isFinished) finish(advanced)
    }

    fun closeDrill() {
        _drill.value = null
    }

    /** The pair is no longer a problem: remove it from the list. */
    fun dismiss(item: PairItem) {
        val key = item.pair?.key ?: return
        viewModelScope.launch { confusions.remove(key) }
    }

    private fun finish(d: DrillState) {
        val today = LocalDate.now().toEpochDay()
        viewModelScope.launch {
            val existing = d.item.pair
            if (existing != null) {
                confusions.drilled(existing.key, d.score, d.questions.size, today)
            } else if (d.score < d.questions.size) {
                // A look-alike you got wrong is now a real mix-up: keep it on the list.
                confusions.record(d.item.deck, d.item.a.id, d.item.b.id, today)
                confusions.drilled(ConfusedPair.keyOf(d.item.deck, d.item.a.id, d.item.b.id), d.score, d.questions.size, today)
            }
        }
    }

}
