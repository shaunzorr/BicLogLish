package com.bicloglish.core.learn

import com.bicloglish.core.model.Language
import com.bicloglish.core.study.Deck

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
