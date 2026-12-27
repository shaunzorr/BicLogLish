package com.bicloglish.core.search

/** Edit distance between already-normalised strings. */
object TextDistance {
    fun levenshtein(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            }
            previous = current
        }
        return previous[b.length]
    }

    /**
     * Whether two normalised words are easy to mix up: bili / bilis, kain / kayo. One letter apart for
     * short words, two for longer ones.
     */
    fun looksAlike(a: String, b: String): Boolean {
        if (a == b) return true
        val limit = if (minOf(a.length, b.length) >= 5) 2 else 1
        return kotlin.math.abs(a.length - b.length) <= limit && levenshtein(a, b) <= limit
    }
}
