package com.bicloglish.core.model

data class Category(val key: String, val label: String)

/** Known categories in display order. Unknown keys found in data still work; they get a generated label. */
object Categories {
    val all: List<Category> = listOf(
        Category("basics", "Basics & Greetings"),
        Category("phrases", "Useful Phrases"),
        Category("questions", "Question Words"),
        Category("pronouns", "Pronouns & Pointers"),
        Category("people", "People & Family"),
        Category("body", "Body"),
        Category("numbers", "Numbers"),
        Category("time", "Time & Days"),
        Category("nature", "Nature & Weather"),
        Category("animals", "Animals"),
        Category("food", "Food & Drink"),
        Category("home", "Home & Things"),
        Category("places", "Places"),
        Category("verbs", "Action Words"),
        Category("describing", "Describing Words"),
        Category("feelings", "Feelings"),
        Category("colors", "Colours"),
        Category("words", "Connectors & Particles"),
        Category("culture", "Bicol Culture"),
        Category("nouns", "More Nouns (A–Z)"),
        Category("mine", "My Words"),
    )

    private val byKey = all.associateBy { it.key }

    fun forKey(key: String): Category =
        byKey[key] ?: Category(key, key.replace('_', ' ').replaceFirstChar { it.uppercase() })
}
