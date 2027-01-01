package com.bicloglish.app.ui.learn

import com.bicloglish.core.learn.AnswerCheck
import com.bicloglish.core.learn.AnswerChecker
import com.bicloglish.core.learn.AnswerVerdict
import com.bicloglish.core.learn.Choice
import com.bicloglish.core.learn.ChoiceBuilder
import com.bicloglish.core.learn.Cloze
import com.bicloglish.core.learn.ClozeBuilder
import com.bicloglish.core.learn.SentenceBank
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.study.Deck
import com.bicloglish.core.study.ReviewState
import com.bicloglish.core.study.StudySitting
import com.bicloglish.core.study.StudyStep
import java.time.LocalDate

/**
 * A sitting in progress, review or free practice: the [StudySitting] ladder plus what the current
 * exercise needs (typed answer, the four choices, the sentence with a blank).
 */
data class StudyRound(
    val sitting: StudySitting,
    val revealed: Boolean = false,
    /** Typing: what's in the answer box, and the mark once checked. */
    val typed: String = "",
    val check: AnswerCheck? = null,
    /** Pick-from-four: the options, and which one was tapped. */
    val choice: Choice? = null,
    val picked: Int? = null,
    /** Fill-in-the-sentence: the sentence with the word blanked out. */
    val cloze: Cloze? = null,
    /** The other real word you typed instead (recorded as a confused pair). */
    val confusedWith: Entry? = null,
    /** Asked for the hint: the recall was helped. */
    val hinted: Boolean = false,
) {
    /** "I don't know": there is nothing to grade but a miss. */
    val gaveUp: Boolean get() = check != null && check.verdict == AnswerVerdict.WRONG && check.closestAnswer == null

    val current: Entry? get() = sitting.current?.entry
    val step: StudyStep? get() = sitting.current?.step
    val isFinished: Boolean get() = sitting.isFinished
    val total: Int get() = sitting.total
    /** Words not yet recalled correctly this sitting. */
    val remaining: Int get() = sitting.total - sitting.done.size
    val newIds: Set<String> get() = sitting.newIds
}

/** Building the exercise for a round's current card, shared by reviews and free practice. */
object StudyRounds {
    /** Words the four choices are drawn from: the deck's core words and the words you're learning. */
    fun choicePool(entries: List<Entry>, states: Map<String, ReviewState>, deck: Deck, answer: Language): List<Entry> =
        entries.filter { e ->
            e.text(answer).isNotBlank() && (e.coreRankFor(deck.language) != null || ReviewState.keyOf(deck, e.id) in states)
        }

    /**
     * A fresh exercise for the sitting's current card. Grammar words are always asked inside a sentence, a
     * different one each time: their definition would only teach you to recognise the definition.
     */
    fun prepare(sitting: StudySitting, answer: Language, deckLanguage: Language, choicePool: List<Entry>, sentences: SentenceBank): StudyRound {
        val card = sitting.current ?: return StudyRound(sitting)
        val studying = card.step == StudyStep.MEET || card.step == StudyStep.RESCUE
        val inSentence = card.step == StudyStep.CONTEXT || (!studying && card.entry.isGrammarWord(deckLanguage))
        val clozes = if (inSentence) ClozeBuilder.all(card.entry, deckLanguage, sentences) else emptyList()
        val cloze = clozes.getOrNull((sitting.answered + LocalDate.now().dayOfYear) % clozes.size.coerceAtLeast(1))
        return StudyRound(
            sitting,
            cloze = cloze,
            choice = if (card.step != StudyStep.CHOOSE) null
            else ChoiceBuilder.build(card.entry, choicePool, if (cloze != null) deckLanguage else answer),
        )
    }

    /** Whether a word can be tested inside a sentence. */
    fun canUseSentence(entry: Entry, language: Language, sentences: SentenceBank) = ClozeBuilder.all(entry, language, sentences).isNotEmpty()

    /** The sentence step accepts the word as it appears in the sentence or as the dictionary writes it. */
    fun expectedAnswer(round: StudyRound, entry: Entry, answer: Language, deckLanguage: Language): String {
        val cloze = round.cloze
        return if (cloze != null) "${cloze.answer} / ${entry.accepted(deckLanguage)}" else entry.accepted(answer)
    }

    /** First letter and length of the word being asked for: enough to jog the memory, not to read it off. */
    fun hint(round: StudyRound, entry: Entry, answer: Language): String {
        val word = round.cloze?.answer ?: AnswerChecker.acceptedAnswers(entry.card(answer)).first()
        return word.take(1) + word.drop(1).map { if (it.isLetter()) " _" else " $it" }.joinToString("")
    }

    /** The language a typed answer is in: the deck's for the sentence step, else the direction's answer. */
    fun answerLanguage(round: StudyRound, answer: Language, deckLanguage: Language): Language =
        if (round.cloze != null) deckLanguage else answer
}
