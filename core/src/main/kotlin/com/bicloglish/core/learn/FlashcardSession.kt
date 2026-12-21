package com.bicloglish.core.learn

import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.Language
import com.bicloglish.core.study.Deck
import kotlin.random.Random

enum class FlashcardDirection(val prompt: Language, val answer: Language, val label: String) {
    ENGLISH_TO_BIKOL(Language.ENGLISH, Language.BIKOL, "English → Bikol"),
    TAGALOG_TO_BIKOL(Language.TAGALOG, Language.BIKOL, "Tagalog → Bikol"),
    BIKOL_TO_ENGLISH(Language.BIKOL, Language.ENGLISH, "Bikol → English"),
    ENGLISH_TO_TAGALOG(Language.ENGLISH, Language.TAGALOG, "English → Tagalog"),
    TAGALOG_TO_ENGLISH(Language.TAGALOG, Language.ENGLISH, "Tagalog → English");

    /** Which language this direction trains: anything involving Bikol counts as Bikol. */
    val deck: Deck get() = if (prompt == Language.BIKOL || answer == Language.BIKOL) Deck.BIKOL else Deck.TAGALOG

    companion object {
        fun forDeck(deck: Deck): List<FlashcardDirection> = entries.filter { it.deck == deck }
    }
}

/**
 * Immutable flashcard session. Cards marked "again" go to the back of the queue,
 * so the session ends only when every card has been answered correctly once.
 * In typing mode, [typed] holds the answer box and [check] the mark once it's checked.
 */
data class FlashcardSession(
    val queue: List<Entry>,
    val total: Int,
    val direction: FlashcardDirection = FlashcardDirection.ENGLISH_TO_BIKOL,
    val known: Int = 0,
    val attempts: Int = 0,
    val revealed: Boolean = false,
    val typed: String = "",
    val check: AnswerCheck? = null,
) {
    val current: Entry? get() = queue.firstOrNull()
    val isFinished: Boolean get() = queue.isEmpty()
    val remaining: Int get() = queue.size

    fun reveal(): FlashcardSession = copy(revealed = true)

    fun withTyped(text: String): FlashcardSession = if (revealed) this else copy(typed = text)

    /** Marks the typed answer against the current card and reveals it. */
    fun checkTyped(): FlashcardSession {
        val entry = current ?: return this
        if (revealed) return this
        return copy(revealed = true, check = AnswerChecker.check(typed, entry.text(direction.answer)))
    }

    /** "I don't know": reveal and mark wrong. */
    fun giveUp(): FlashcardSession =
        if (revealed || isFinished) this else copy(revealed = true, check = AnswerCheck(AnswerVerdict.WRONG, typed, null))

    fun markKnown(): FlashcardSession =
        if (isFinished) this else next(queue.drop(1)).copy(known = known + 1)

    fun markAgain(): FlashcardSession =
        if (isFinished) this else next(queue.drop(1) + queue.first())

    private fun next(queue: List<Entry>) = copy(queue = queue, attempts = attempts + 1, revealed = false, typed = "", check = null)

    companion object {
        fun start(cards: List<Entry>, direction: FlashcardDirection, random: Random = Random.Default): FlashcardSession {
            val usable = cards.filter { it.text(direction.prompt).isNotBlank() && it.text(direction.answer).isNotBlank() }
            return FlashcardSession(queue = usable.shuffled(random), total = usable.size, direction = direction)
        }
    }
}
