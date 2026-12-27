package com.bicloglish.core.morphology

enum class PieceKind { ROOT, AFFIX, REPEAT }

/** A run of letters in the word, e.g. "k" (root), "um" (affix), "a" (repeated syllable), "kain" (root). */
data class Piece(val text: String, val kind: PieceKind)

/**
 * How a word is built: its root plus affixes, e.g. kumakain = k‹um›a + kain.
 * [pieces] spell the word in order (accents removed); [affixes] are the parts that change the meaning;
 * [tense] explains the verb form, when the word is a verb and the combination is a regular one.
 */
data class Breakdown(
    val word: String,
    val root: String,
    val pieces: List<Piece>,
    val affixes: List<Affix>,
    val tense: String?,
)
