package com.bicloglish.core.study

/**
 * Memory hooks: a short sentence you write to link a word to something you know ("bili sounds like
 * Billy, and Billy buys everything"). Self-made keyword mnemonics are one of the best-tested aids for
 * learning new vocabulary. Keyed like review states ("tl:entryId"), so a word can have one per language.
 */
object MemoryHookCodec {
    private val header = listOf("deck", "id", "hook")

    fun encode(hooks: Map<String, String>): String = buildString {
        appendLine(header.joinToString("\t"))
        hooks.toSortedMap().forEach { (key, hook) ->
            val deck = key.substringBefore(':')
            val id = key.substringAfter(':')
            if (hook.isNotBlank()) appendLine(listOf(deck, id, clean(hook)).joinToString("\t"))
        }
    }

    fun decode(text: String): Map<String, String> =
        text.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.drop(1).mapNotNull { line ->
            val cells = line.split('\t')
            val deck = Deck.fromCode(cells.getOrNull(0).orEmpty()) ?: return@mapNotNull null
            val id = cells.getOrNull(1)?.trim().orEmpty().ifEmpty { return@mapNotNull null }
            val hook = cells.getOrNull(2)?.trim().orEmpty().ifEmpty { return@mapNotNull null }
            ReviewState.keyOf(deck, id) to hook
        }.toMap()

    /** Tabs and line breaks would break the format. */
    fun clean(hook: String): String = hook.replace(Regex("[\\t\\r\\n]+"), " ").trim()
}
