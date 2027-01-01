package com.bicloglish.core.io

import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import com.bicloglish.core.model.PartOfSpeech
import com.bicloglish.core.search.TextNormalizer

/**
 * Reads and writes dictionary entries as tab-separated values with a header row.
 * Columns are matched by header name, so column order does not matter and extra columns are ignored.
 * Lines starting with '#' and blank lines are skipped.
 *
 * Files written before the Tagalog example columns existed kept a Tagalog-only entry's example in the
 * Bikol example columns; those are read into the Tagalog example fields.
 */
object TsvDictionaryCodec {
    const val ID = "id"
    const val ENGLISH = "english"
    const val BIKOL = "bikol"
    const val TAGALOG = "tagalog"
    const val POS = "pos"
    const val CATEGORY = "category"
    const val NOTE = "note"
    const val EXAMPLE_BIKOL = "example_bikol"
    const val EXAMPLE_ENGLISH = "example_english"
    const val EXAMPLE_TAGALOG = "example_tagalog"
    const val EXAMPLE_TAGALOG_ENGLISH = "example_tagalog_english"
    const val ORIGIN = "origin"
    const val ROOT = "root"
    const val RARE = "rare"
    const val CORE = "core"
    const val CORE_TL = "core_tl"
    const val GLOSS = "gloss"
    const val CARD_TL = "card_tl"
    const val USAGE = "usage"
    const val USAGE_BIKOL = "usage_bcl"
    const val SKIP = "skip"

    private val writeColumns = listOf(ID, ENGLISH, BIKOL, TAGALOG, POS, CATEGORY, NOTE, EXAMPLE_BIKOL, EXAMPLE_ENGLISH, EXAMPLE_TAGALOG, EXAMPLE_TAGALOG_ENGLISH, ORIGIN, ROOT, RARE, CORE, CORE_TL)

    fun decode(text: String, source: EntrySource = EntrySource.BUILT_IN): List<Entry> {
        val lines = text.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .toList()
        if (lines.isEmpty()) return emptyList()

        val header = lines.first().split('\t').map { it.trim().lowercase() }
        val col = header.withIndex().associate { (i, name) -> name to i }
        require(ENGLISH in col && BIKOL in col) { "Dictionary header must contain '$ENGLISH' and '$BIKOL' columns" }

        val legacyExamples = EXAMPLE_TAGALOG !in col
        val usedIds = HashSet<String>()
        return lines.drop(1).mapNotNull { line ->
            val cells = line.split('\t')
            fun cell(name: String): String = col[name]?.let { cells.getOrNull(it) }?.trim().orEmpty()

            val english = cell(ENGLISH)
            val bikol = cell(BIKOL)
            // A row needs English and a headword: Bikol, or Tagalog for Tagalog-only entries.
            if (english.isEmpty() || (bikol.isEmpty() && cell(TAGALOG).isEmpty())) return@mapNotNull null

            val tagalogOnly = bikol.isEmpty()
            val examplesAreTagalog = legacyExamples && tagalogOnly
            val id = uniqueId(cell(ID).ifEmpty { generatedId(source, bikol, cell(TAGALOG), english) }, usedIds)
            Entry(
                id = id,
                english = english,
                bikol = bikol,
                tagalog = cell(TAGALOG),
                partOfSpeech = PartOfSpeech.fromKey(cell(POS)),
                categoryKey = cell(CATEGORY),
                note = cell(NOTE),
                exampleBikol = if (examplesAreTagalog) "" else cell(EXAMPLE_BIKOL),
                exampleEnglish = if (examplesAreTagalog) "" else cell(EXAMPLE_ENGLISH),
                exampleTagalog = if (examplesAreTagalog) cell(EXAMPLE_BIKOL) else cell(EXAMPLE_TAGALOG),
                exampleTagalogEnglish = if (examplesAreTagalog) cell(EXAMPLE_ENGLISH) else cell(EXAMPLE_TAGALOG_ENGLISH),
                origin = cell(ORIGIN),
                root = cell(ROOT),
                isRare = cell(RARE).let { it == "1" || it.equals("true", ignoreCase = true) },
                coreRank = cell(CORE).toIntOrNull()?.takeIf { it > 0 },
                tagalogCoreRank = cell(CORE_TL).toIntOrNull()?.takeIf { it > 0 },
                source = source,
                gloss = cell(GLOSS),
                cardTagalog = cell(CARD_TL),
                usage = cell(USAGE),
                usageBikol = cell(USAGE_BIKOL),
                skippedIn = cell(SKIP).split(',').filter { it.isNotBlank() }.toSet(),
            )
        }
    }

    fun encode(entries: List<Entry>): String = buildString {
        appendLine(writeColumns.joinToString("\t"))
        entries.forEach { e ->
            val values = listOf(
                e.id, e.english, e.bikol, e.tagalog, e.partOfSpeech.key,
                e.categoryKey, e.note, e.exampleBikol, e.exampleEnglish,
                e.exampleTagalog, e.exampleTagalogEnglish, e.origin, e.root, if (e.isRare) "1" else "", e.coreRank?.toString().orEmpty(),
                e.tagalogCoreRank?.toString().orEmpty(),
            )
            appendLine(values.joinToString("\t") { sanitize(it) })
        }
    }

    /** Tabs and line breaks would break the format, so they become spaces. */
    fun sanitize(value: String): String = value.replace(Regex("[\\t\\r\\n]+"), " ").trim()

    /** Stable across releases (favourites and review progress refer to it). Tagalog-only rows use "<prefix>-tl-". */
    private fun generatedId(source: EntrySource, bikol: String, tagalog: String, english: String): String {
        val prefix = if (source == EntrySource.USER) "u" else "b"
        return if (bikol.isBlank() && tagalog.isNotBlank()) {
            "$prefix-tl-${TextNormalizer.slug("$tagalog $english")}"
        } else {
            "$prefix-${TextNormalizer.slug("$bikol $english")}"
        }
    }

    private fun uniqueId(base: String, used: MutableSet<String>): String {
        var id = base
        var n = 2
        while (!used.add(id)) id = "$base-${n++}"
        return id
    }
}
