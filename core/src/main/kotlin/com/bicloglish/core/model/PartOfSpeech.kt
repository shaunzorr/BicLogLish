package com.bicloglish.core.model

enum class PartOfSpeech(val key: String, val label: String) {
    NOUN("noun", "Noun"),
    VERB("verb", "Verb"),
    ADJECTIVE("adjective", "Adjective"),
    ADVERB("adverb", "Adverb"),
    PRONOUN("pronoun", "Pronoun"),
    NUMBER("number", "Number"),
    QUESTION("question", "Question word"),
    PARTICLE("particle", "Particle"),
    CONJUNCTION("conjunction", "Conjunction"),
    PHRASE("phrase", "Phrase"),
    OTHER("other", "Other");

    companion object {
        fun fromKey(key: String): PartOfSpeech =
            entries.firstOrNull { it.key.equals(key.trim(), ignoreCase = true) } ?: OTHER
    }
}
