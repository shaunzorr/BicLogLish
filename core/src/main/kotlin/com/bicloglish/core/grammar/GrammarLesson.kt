package com.bicloglish.core.grammar

data class GrammarLesson(
    val id: String,
    val title: String,
    val summary: String,
    val blocks: List<GrammarBlock>,
)

sealed interface GrammarBlock {
    data class Heading(val text: String) : GrammarBlock
    data class Paragraph(val text: String) : GrammarBlock
    data class Bullet(val text: String) : GrammarBlock
    data class Example(val bikol: String, val english: String, val tagalog: String) : GrammarBlock
    /** First row is the header. */
    data class Table(val rows: List<List<String>>) : GrammarBlock
}

/**
 * Parses the grammar guide's plain-text format:
 *   # id | Title | One-line summary      starts a lesson
 *   ## Heading
 *   - bullet
 *   > Bikol | English | Tagalog           example sentence
 *   | a | b | c |                          table row (consecutive rows form one table; first is header)
 *   any other line                         paragraph (consecutive lines are joined)
 * Lines starting with "//" are comments.
 */
object GrammarParser {
    fun parse(text: String): List<GrammarLesson> {
        val lessons = mutableListOf<GrammarLesson>()
        var header: List<String>? = null
        val blocks = mutableListOf<GrammarBlock>()
        val paragraph = StringBuilder()
        val tableRows = mutableListOf<List<String>>()

        fun flushParagraph() {
            if (paragraph.isNotBlank()) blocks += GrammarBlock.Paragraph(paragraph.toString().trim())
            paragraph.clear()
        }
        fun flushTable() {
            if (tableRows.isNotEmpty()) blocks += GrammarBlock.Table(tableRows.toList())
            tableRows.clear()
        }
        fun flushLesson() {
            flushParagraph(); flushTable()
            header?.let { h ->
                lessons += GrammarLesson(h[0], h.getOrElse(1) { h[0] }, h.getOrElse(2) { "" }, blocks.toList())
            }
            blocks.clear()
        }

        for (raw in text.lines()) {
            val line = raw.trimEnd()
            val trimmed = line.trim()
            if (trimmed.startsWith("//")) continue
            if (!trimmed.startsWith("|")) flushTable()
            when {
                trimmed.startsWith("## ") -> { flushParagraph(); blocks += GrammarBlock.Heading(trimmed.removePrefix("## ").trim()) }
                trimmed.startsWith("# ") -> { flushLesson(); header = trimmed.removePrefix("# ").split('|').map { it.trim() } }
                trimmed.startsWith("- ") -> { flushParagraph(); blocks += GrammarBlock.Bullet(trimmed.removePrefix("- ").trim()) }
                trimmed.startsWith("> ") -> {
                    flushParagraph()
                    val p = trimmed.removePrefix("> ").split('|').map { it.trim() }
                    blocks += GrammarBlock.Example(p.getOrElse(0) { "" }, p.getOrElse(1) { "" }, p.getOrElse(2) { "" })
                }
                trimmed.startsWith("|") -> {
                    flushParagraph()
                    tableRows += trimmed.trim('|').split('|').map { it.trim() }
                }
                trimmed.isEmpty() -> flushParagraph()
                else -> paragraph.append(if (paragraph.isEmpty()) trimmed else " $trimmed")
            }
        }
        flushLesson()
        return lessons
    }
}
