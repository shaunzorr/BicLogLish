package com.bicloglish.core.study

/** TSV persistence for review states. */
object ReviewStateCodec {
    private val header = listOf("deck", "id", "interval", "ease", "due", "reps", "lapses", "introduced", "last", "misses", "streak", "stability", "difficulty")

    fun encode(states: Collection<ReviewState>): String = buildString {
        appendLine(header.joinToString("\t"))
        states.sortedBy { it.key }.forEach { s ->
            appendLine(
                listOf(s.deck.code, s.entryId, s.intervalDays, s.ease, s.dueDay, s.reps, s.lapses, s.introducedDay, s.lastReviewedDay, s.misses, s.streak, s.stability, s.difficulty)
                    .joinToString("\t")
            )
        }
    }

    /** Rows without a deck column (older files) belong to the Bikol deck; missing miss columns start from lapses. */
    fun decode(text: String): Map<String, ReviewState> {
        val lines = text.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return emptyMap()
        val col = lines.first().split('\t').withIndex().associate { (i, name) -> name.trim() to i }
        return lines.drop(1).mapNotNull { line ->
            val c = line.split('\t')
            fun cell(name: String) = col[name]?.let { c.getOrNull(it) }?.trim().orEmpty()
            val id = cell("id").ifEmpty { return@mapNotNull null }
            runCatching {
                ReviewState(
                    entryId = id,
                    intervalDays = cell("interval").toInt(),
                    ease = cell("ease").toDouble(),
                    dueDay = cell("due").toLong(),
                    reps = cell("reps").toInt(),
                    lapses = cell("lapses").toInt(),
                    introducedDay = cell("introduced").toLong(),
                    lastReviewedDay = cell("last").toLong(),
                    deck = Deck.fromCode(cell("deck")) ?: Deck.BIKOL,
                    // Older files have no miss columns: forgetting a known card is at least a miss.
                    misses = cell("misses").toIntOrNull() ?: cell("lapses").toInt(),
                    streak = cell("streak").toIntOrNull() ?: 0,
                    stability = cell("stability").toDoubleOrNull() ?: 0.0,
                    difficulty = cell("difficulty").toDoubleOrNull() ?: 0.0,
                )
            }.getOrNull()
        }.associateBy { it.key }
    }
}
