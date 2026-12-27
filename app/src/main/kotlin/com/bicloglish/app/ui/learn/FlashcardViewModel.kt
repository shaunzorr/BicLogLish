package com.bicloglish.app.ui.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.bicloglish.core.model.Language
import com.bicloglish.core.morphology.WordBreakdown
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.game.AnswerRecorder
import com.bicloglish.app.game.ConfusionTracker
import com.bicloglish.app.game.GameRepository
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.SessionRun
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.learn.AnswerMode
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.learn.FlashcardDirection
import com.bicloglish.core.learn.FlashcardSession
import com.bicloglish.core.learn.PracticeDeck
import com.bicloglish.core.learn.PracticeOrder
import com.bicloglish.core.model.Categories
import com.bicloglish.core.model.Category
import com.bicloglish.core.model.Entry
import com.bicloglish.core.study.Deck
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Which words a practice round draws from. */
enum class PracticePool(val label: String) {
    LEARNING("Words I'm learning"),
    SAVED("My saved words"),
    TOPIC("Dictionary by topic"),
}

/** Practice choices. [category] == null means every topic; [limit] == null means every card. */
data class DeckOptions(
    val direction: FlashcardDirection = FlashcardDirection.ENGLISH_TO_BIKOL,
    val pool: PracticePool = PracticePool.LEARNING,
    val category: Category? = null,
    val order: PracticeOrder = PracticeOrder.HARDEST_FIRST,
    val limit: Int? = 20,
    val answerMode: AnswerMode = AnswerMode.TYPE,
)

data class FlashcardUiState(
    val options: DeckOptions = DeckOptions(),
    val session: FlashcardSession? = null,
    val results: SessionRun? = null,
    /** After a wrong typed answer that was another real word: (card's entry id, that word). */
    val confusion: Pair<String, Entry>? = null,
)

class FlashcardViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: DictionaryRepository,
    private val study: StudyRepository,
    private val recorder: AnswerRecorder,
    private val game: GameRepository,
    private val confusionTracker: ConfusionTracker,
) : ViewModel() {

    val run: StateFlow<SessionRun?> = game.run

    /** How the card's word is built, in the language being answered (Tagalog or Bikol), if known. */
    fun breakdown(entry: Entry, direction: FlashcardDirection): WordBreakdown? {
        val language = listOf(direction.answer, direction.prompt).firstOrNull { it != Language.ENGLISH } ?: return null
        return repository.snapshot.value.breakdowns.of(entry, language).firstOrNull()
    }
    val profile: StateFlow<PlayerProfile?> = game.profile


    private val _uiState = MutableStateFlow(FlashcardUiState())
    val uiState: StateFlow<FlashcardUiState> = _uiState.asStateFlow()

    val availableCategories: StateFlow<List<Category>> = repository.snapshot.map { snapshot ->
        val used = snapshot.entries.map { it.categoryKey }.toSet()
        Categories.all.filter { it.key in used }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** How many words each language's review deck holds. */
    val learningCounts: StateFlow<Map<Deck, Int>> = combine(repository.snapshot, study.states.filterNotNull()) { snapshot, states ->
        val byId = snapshot.entries.associateBy { it.id }
        Deck.entries.associateWith { PracticeDeck.learning(byId, states, it).size }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Guards against double taps while an answer is being recorded. */
    private var answering = false

    init {
        // Opened from a review screen: practise that language's whole deck straight away.
        savedStateHandle.get<String>(Routes.ARG_DECK)?.let(Deck::fromCode)?.let { deck ->
            viewModelScope.launch {
                val settings = study.settings(deck).first()
                updateOptions { DeckOptions(direction = settings.direction, pool = PracticePool.LEARNING, answerMode = settings.answerMode) }
                start()
            }
        }
    }

    fun updateOptions(transform: (DeckOptions) -> DeckOptions) {
        _uiState.update { it.copy(options = transform(it.options)) }
    }

    fun start() {
        viewModelScope.launch {
            val options = _uiState.value.options
            val snapshot = repository.snapshot.first { it.isLoaded }
            val usable = { e: Entry -> e.text(options.direction.prompt).isNotBlank() && e.text(options.direction.answer).isNotBlank() }
            val cards = when (options.pool) {
                PracticePool.LEARNING -> {
                    val learning = PracticeDeck.learning(snapshot.entries.associateBy { it.id }, study.loadedStates(), options.direction.deck)
                        .filter { usable(it.first) }
                    PracticeDeck.select(learning, options.order, options.limit)
                }
                PracticePool.SAVED -> {
                    val favorites = repository.favoriteIds.first()
                    snapshot.entries.filter { it.id in favorites && usable(it) }.limited(options.limit)
                }
                PracticePool.TOPIC -> snapshot.entries
                    .filter { (options.category == null || it.categoryKey == options.category.key) && usable(it) }
                    .limited(options.limit)
            }
            game.startRun(options.direction.deck, practice = true)
            _uiState.update { it.copy(session = FlashcardSession.start(cards, options.direction), results = null) }
        }
    }

    fun reveal() = updateSession { it.reveal() }

    fun onTypedChange(text: String) = updateSession { it.withTyped(text) }

    /** Marks the typed answer and reveals the card. */
    fun checkTyped() {
        updateSession { it.checkTyped() }
        val session = _uiState.value.session ?: return
        val entry = session.current ?: return
        if (session.check?.verdict != AnswerVerdict.WRONG) return
        val direction = _uiState.value.options.direction
        viewModelScope.launch {
            val other = confusionTracker.check(direction.deck, entry, session.typed, direction.answer) ?: return@launch
            _uiState.update { it.copy(confusion = entry.id to other) }
        }
    }

    /** "I don't know": reveal and count as wrong. */
    fun giveUp() = updateSession { it.giveUp() }

    fun markKnown() = answer(known = true)

    fun markAgain() = answer(known = false)

    /**
     * Every practice answer counts toward the language's daily goal and streak and earns (half) XP,
     * but never touches the review schedule.
     */
    private fun answer(known: Boolean) {
        val session = _uiState.value.session ?: return
        if (session.current == null || answering) return
        answering = true
        val deck = _uiState.value.options.direction.deck
        val typed = session.check?.verdict
        updateSession { if (known) it.markKnown() else it.markAgain() }
        viewModelScope.launch {
            recorder.practice(deck, known, typed)
            if (_uiState.value.session?.isFinished == true) {
                val results = game.finishRun()
                _uiState.update { it.copy(results = results) }
            }
            answering = false
        }
    }


    fun endSession() {
        if (_uiState.value.results == null) game.abandonRun()
        _uiState.update { it.copy(session = null, results = null) }
    }

    private fun updateSession(transform: (FlashcardSession) -> FlashcardSession) {
        _uiState.update { state -> state.copy(session = state.session?.let(transform)) }
    }

    private fun List<Entry>.limited(limit: Int?): List<Entry> =
        if (limit == null || limit <= 0) this else shuffled().take(limit)
}
