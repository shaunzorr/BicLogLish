package com.bicloglish.core.model

enum class EntrySource { BUILT_IN, USER }

data class Entry(
    val id: String,
    val english: String,
    val bikol: String,
    val tagalog: String,
    val partOfSpeech: PartOfSpeech = PartOfSpeech.OTHER,
    val categoryKey: String = "",
    val note: String = "",
    val exampleBikol: String = "",
    val exampleEnglish: String = "",
    val source: EntrySource = EntrySource.BUILT_IN,
) {
    val category: Category get() = Categories.forKey(categoryKey)

    val isUserEntry: Boolean get() = source == EntrySource.USER

    fun text(language: Language): String = when (language) {
        Language.ENGLISH -> english
        Language.BIKOL -> bikol
        Language.TAGALOG -> tagalog
    }
}
