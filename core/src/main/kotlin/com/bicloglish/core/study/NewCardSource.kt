package com.bicloglish.core.study

import com.bicloglish.core.family.WordFamilies
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import com.bicloglish.core.model.PartOfSpeech

/** Where new review cards come from. Stored by name, so don't rename values. */
enum class NewCardSource(val label: String, val description: String) {
    CORE(
        "Core words first",
        "The most common everyday words in order, then words you saved or added. Best for building a base.",
    ),
    SAVED_AND_STARTER("Saved + starter words", "Your saved and own words first, then the hand-picked starter list"),
    SAVED_ONLY("Only my words", "Only words you saved or added yourself"),
    ALL("Whole dictionary", "Core words, your words, then the rest of the dictionary"),
}

/** Orders the entries a deck may introduce as new cards, best first. */
object NewCardPicker {

    fun candidates(
        entries: List<Entry>,
        favoriteIds: Set<String>,
        source: NewCardSource,
        deck: Deck,
        usable: (Entry) -> Boolean,
    ): List<Entry> {
        val language = deck.language
        val mine = entries.filter { it.id in favoriteIds || it.source == EntrySource.USER }
        val core = entries.filter { it.coreRankFor(language) != null }.sortedBy { it.coreRankFor(language) }
        val starter = entries.filter { it.source == EntrySource.BUILT_IN && it.origin.isBlank() }
        val rest = entries.filter { it.isFromWiktionary && !it.isRare && it.partOfSpeech != PartOfSpeech.NUMBER && !WordFamilies.isDerived(it) && it.coreRankFor(language) == null }
        val ordered = when (source) {
            NewCardSource.CORE -> core + mine
            NewCardSource.SAVED_AND_STARTER -> mine + starter
            NewCardSource.SAVED_ONLY -> mine
            NewCardSource.ALL -> core + mine + starter + rest
        }
        return ordered.filter(usable).distinctBy { it.id }
    }
}
