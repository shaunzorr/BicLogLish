package com.bicloglish.app.ui.listening

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.data.StudyRepository
import com.bicloglish.app.game.AnswerRecorder
import com.bicloglish.app.game.GameRepository
import com.bicloglish.app.ui.learn.StudyRounds
import com.bicloglish.core.game.PlayerProfile
import com.bicloglish.core.game.SessionRun
import com.bicloglish.core.learn.AnswerCheck
import com.bicloglish.core.learn.AnswerChecker
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.learn.Choice
import com.bicloglish.core.learn.ChoiceBuilder
import com.bicloglish.core.learn.SentenceBank
import com.bicloglish.core.listen.ListenStep
import com.bicloglish.core.listen.ListeningSitting
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.model.UsageExample
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.ReviewState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What is being played now and how it is being answered. */
data class ListeningRound(
    val sitting: ListeningSitting,
    /** The Tagalog being played: a word or a sentence. Hidden until answered. */
    val heard: String,
    val sentence: UsageExample? = null,
    val choice: Choice? = null,
    val picked: Int? = null,
    val typed: String = "",
    val check: AnswerCheck? = null,
) {
    val entry: Entry? get() = sitting.current?.entry
    val step: ListenStep? get() = sitting.current?.step
    val isAnswered: Boolean get() = check != null || picked != null
    val isCorrect: Boolean
        get() = if (choice != null) picked == choice.correct else check != null && check.verdict != AnswerVerdict.WRONG
}

data class ListeningUiState(
    val round: ListeningRound? = null,
    val results: SessionRun? = null,
    /** The phone can't speak Tagalog, so there is nothing to listen to. */
    val noVoice: Boolean = false,
)

/**
 * Tagalog listening practice with words you have already recalled at least once. Answers count toward the
 * daily goal, streak and XP; the review schedule isn't touched, since hearing is a different skill.
 */
class ListeningViewModel(
    private val dictionary: DictionaryRepository,
    private val study: StudyRepository,
    private val recorder: AnswerRecorder,
    private val game: GameRepository,
) : ViewModel() {
    private val deck = Deck.TAGALOG
    private val _uiState = MutableStateFlow(ListeningUiState())
    val uiState: StateFlow<ListeningUiState> = _uiState.asStateFlow()

    val run: StateFlow<SessionRun?> = game.run
    val profile: StateFlow<PlayerProfile?> = game.profile

    /** Words ready to be listened for. */
    val readyCount: StateFlow<Int> = combine(dictionary.snapshot, study.states, study.choices) { snapshot, states, choices ->
        ready(snapshot.studied(deck, choices), states.orEmpty()).size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private var pool: List<Entry> = emptyList()
    private var sentences: SentenceBank = SentenceBank.EMPTY
    private var busy = false

    fun start() {
        viewModelScope.launch {
            val snapshot = dictionary.snapshot.first { it.isLoaded }
            val states = study.loadedStates()
            val studied = snapshot.studied(deck, study.loadedChoices())
            sentences = snapshot.sentences
            pool = StudyRounds.choicePool(studied.values.toList(), states, deck, Language.ENGLISH)
                .filter { it.tagalogCoreRank != null && !it.isGrammarWord(Language.TAGALOG) }
            // Words giving you trouble are a little more likely; the rest is luck, so rounds differ.
            val words = ready(studied, states).shuffled()
                .sortedByDescending { states[ReviewState.keyOf(deck, it.id)]?.trouble?.coerceAtMost(2) ?: 0 }
                .let { it.take(WORDS / 2) + it.drop(WORDS / 2).shuffled() }
                .take(WORDS).shuffled()
            game.startRun(deck, practice = true)
            show(ListeningSitting.start(words) { spoken(it).isNotEmpty() })
        }
    }

    fun onTypedChange(text: String) = updateRound { if (it.isAnswered) it else it.copy(typed = text) }

    fun check() = answer { it.copy(check = AnswerChecker.check(it.typed, it.entry?.accepted(Language.ENGLISH).orEmpty())) }

    fun giveUp() = answer { it.copy(check = AnswerCheck(AnswerVerdict.WRONG, it.typed, null)) }

    fun pick(option: Int) = answer { it.copy(picked = option) }

    fun next() {
        val round = _uiState.value.round ?: return
        if (!round.isAnswered || busy) return
        show(round.sitting.advance(round.isCorrect))
    }

    fun onNoVoice() = _uiState.update { it.copy(noVoice = true) }

    fun onVoiceRetry() = _uiState.update { it.copy(noVoice = false) }

    fun end() {
        if (_uiState.value.results == null) game.abandonRun()
        _uiState.update { ListeningUiState(noVoice = it.noVoice) }
    }

    private fun answer(mark: (ListeningRound) -> ListeningRound) {
        val round = _uiState.value.round ?: return
        if (round.isAnswered || busy) return
        busy = true
        val marked = mark(round)
        _uiState.update { it.copy(round = marked) }
        viewModelScope.launch {
            recorder.practice(deck, marked.isCorrect, marked.check?.verdict)
            busy = false
        }
    }

    private fun show(sitting: ListeningSitting) {
        _uiState.update { it.copy(round = round(sitting), results = null) }
        if (sitting.isFinished && sitting.total > 0) {
            viewModelScope.launch {
                val results = game.finishRun()
                _uiState.update { it.copy(results = results) }
            }
        }
    }

    private fun round(sitting: ListeningSitting): ListeningRound {
        val card = sitting.current ?: return ListeningRound(sitting, heard = "")
        val word = card.entry.card(Language.TAGALOG)
        return when (card.step) {
            ListenStep.WORD -> ListeningRound(sitting, heard = word)
            ListenStep.PICK -> ListeningRound(sitting, heard = word, choice = ChoiceBuilder.build(card.entry, pool, Language.ENGLISH))
            ListenStep.SENTENCE -> {
                val options = spoken(card.entry)
                val sentence = options[(sitting.sentenceMisses[card.entry.id] ?: 0) % options.size]
                ListeningRound(sitting, heard = sentence.text, sentence = sentence, choice = translations(card.entry, sentence))
            }
        }
    }

    /** The right translation among three of other words' sentences, of similar length so length is no clue. */
    private fun translations(entry: Entry, sentence: UsageExample): Choice {
        val others = pool.filter { it.id != entry.id }.shuffled().asSequence()
            .flatMap { spoken(it).asSequence() }
            .map { it.english }
            .filter { it != sentence.english }
            .distinct().take(60).toList()
            .sortedBy { kotlin.math.abs(it.length - sentence.english.length) }
            .take(3)
        val options = (others + sentence.english).shuffled()
        return Choice(options, options.indexOf(sentence.english))
    }

    private fun spoken(entry: Entry): List<UsageExample> =
        sentences.of(entry, Language.TAGALOG).filter { it.english.isNotBlank() && it.text.trim().contains(' ') }

    private fun ready(studied: Map<String, Entry>, states: Map<String, ReviewState>): List<Entry> =
        states.values.filter { it.deck == deck && it.reps > 0 }.mapNotNull { studied[it.entryId] }
            .filter { !it.isGrammarWord(Language.TAGALOG) && it.tagalog.isNotBlank() }

    private fun updateRound(transform: (ListeningRound) -> ListeningRound) =
        _uiState.update { s -> s.copy(round = s.round?.let(transform)) }

    companion object {
        const val WORDS = 10
        /** Fewer known words than this and a round would only repeat itself. */
        const val MIN_WORDS = 5
    }
}
