package com.bicloglish.core.study

import com.bicloglish.core.model.Language

/** A language you are learning. Each deck has its own review schedule, goal and streak. */
enum class Deck(val code: String, val label: String, val language: Language) {
    BIKOL("bcl", "Bikol", Language.BIKOL),
    TAGALOG("tl", "Tagalog", Language.TAGALOG);

    companion object {
        fun fromCode(code: String): Deck? = entries.firstOrNull { it.code == code.trim() }
    }
}
