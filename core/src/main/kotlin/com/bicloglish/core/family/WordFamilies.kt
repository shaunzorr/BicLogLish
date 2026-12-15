package com.bicloglish.core.family

import com.bicloglish.core.model.Entry
import com.bicloglish.core.search.TextNormalizer

/**
 * Groups entries that share a root ("kakan", "magkakan", "kakanon"...).
 * An entry's family key is its root, or its own first headword when it is a root word.
 */
class WordFamilies(entries: List<Entry>) {

    private val byKey: Map<String, List<Entry>> = entries.groupBy(::familyKey)
    private val rootKeys: Set<String> = entries.filterNot(::isDerived).map(::familyKey).toSet()

    /** Other members of [entry]'s family: root words first, then derived forms alphabetically. */
    fun familyOf(entry: Entry): List<Entry> =
        byKey[familyKey(entry)].orEmpty()
            .filter { it.id != entry.id }
            .sortedWith(compareBy<Entry> { isDerived(it) }.thenBy { TextNormalizer.normalize(it.headword) })

    /** Derived form whose root word is itself in the dictionary: can be hidden from topic lists. */
    fun isRedundantDerived(entry: Entry): Boolean = isDerived(entry) && familyKey(entry) in rootKeys

    companion object {
        fun isDerived(entry: Entry): Boolean =
            entry.root.isNotBlank() && TextNormalizer.normalize(entry.root) != headwordKey(entry)


        /** Root plus headword language, so Bikol and Tagalog words that share a spelling stay apart. */
        fun familyKey(entry: Entry): String =
            entry.primaryLanguage.code + ":" +
                (if (entry.root.isNotBlank()) TextNormalizer.normalize(entry.root) else headwordKey(entry))

        private fun headwordKey(entry: Entry): String =
            TextNormalizer.variants(entry.headword).firstOrNull().orEmpty()
    }
}
