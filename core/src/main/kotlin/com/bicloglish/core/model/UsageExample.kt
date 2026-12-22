package com.bicloglish.core.model

/** A sentence that uses a word, with its English translation (which may be blank). */
data class UsageExample(val language: Language, val text: String, val english: String) {
    companion object {
        fun of(language: Language, text: String, english: String): UsageExample? =
            text.takeIf { it.isNotBlank() }?.let { UsageExample(language, it, english) }
    }
}
