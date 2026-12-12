package com.bicloglish.core.search

import java.text.Normalizer

/** Normalises text so searches ignore case, accents, punctuation and hyphens. */
object TextNormalizer {
    private val combiningMarks = Regex("\\p{Mn}+")
    private val nonAlphanumeric = Regex("[^a-z0-9]+")
    private val variantSeparators = Regex("[/,;()]")

    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(combiningMarks, "")
            .replace(nonAlphanumeric, " ")
            .trim()

    /** Splits "dalan / daan (road)" style fields into separately searchable variants. */
    fun variants(text: String): List<String> =
        text.split(variantSeparators).map(::normalize).filter { it.isNotEmpty() }.distinct()

    fun slug(text: String): String = normalize(text).replace(' ', '-')
}
