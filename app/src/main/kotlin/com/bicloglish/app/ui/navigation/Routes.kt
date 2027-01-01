package com.bicloglish.app.ui.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val SEARCH = "search"
    const val BROWSE = "browse"
    const val LEARN = "learn"
    const val SAVED = "saved"

    const val ARG_ID = "id"
    const val ARG_CATEGORY = "category"
    const val ARG_DECK = "deck"

    const val REVIEW = "review/{$ARG_DECK}"
    const val GOALS = "goals"
    const val PRACTICE = "practice?$ARG_DECK={$ARG_DECK}"
    const val GRAMMAR = "grammar"
    const val GRAMMAR_LESSON = "grammar/{$ARG_ID}"
    const val BACKUP = "backup"
    const val UPDATES = "updates"
    const val TROPHIES = "trophies"
    const val PROBLEMS = "problems?$ARG_DECK={$ARG_DECK}"
    const val LISTENING = "listening"
    const val WORDS = "words?$ARG_DECK={$ARG_DECK}"
    const val CONFUSIONS = "confusions?$ARG_DECK={$ARG_DECK}"

    const val ENTRY = "entry/{$ARG_ID}"
    const val CATEGORY = "category/{$ARG_CATEGORY}"
    const val EDITOR = "editor?$ARG_ID={$ARG_ID}"

    fun entry(id: String) = "entry/${Uri.encode(id)}"
    fun review(deckCode: String) = "review/$deckCode"
    fun practice(deckCode: String? = null) = if (deckCode == null) "practice" else "practice?$ARG_DECK=$deckCode"
    fun problems(deckCode: String? = null) = if (deckCode == null) "problems" else "problems?$ARG_DECK=$deckCode"
    fun words(deckCode: String? = null) = if (deckCode == null) "words" else "words?$ARG_DECK=$deckCode"
    fun confusions(deckCode: String? = null) = if (deckCode == null) "confusions" else "confusions?$ARG_DECK=$deckCode"
    fun grammarLesson(id: String) = "grammar/${Uri.encode(id)}"
    fun category(key: String) = "category/${Uri.encode(key)}"
    fun editor(id: String? = null) = if (id == null) "editor" else "editor?$ARG_ID=${Uri.encode(id)}"
}

enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    /** Other routes that belong to this tab, so the tab stays highlighted. */
    val children: Set<String> = emptySet(),
) {
    LEARN(
        Routes.LEARN, "Play", Icons.Filled.Star,
        setOf(Routes.REVIEW, Routes.PRACTICE, Routes.GRAMMAR, Routes.GRAMMAR_LESSON, Routes.GOALS, Routes.TROPHIES, Routes.PROBLEMS, Routes.CONFUSIONS, Routes.LISTENING, Routes.WORDS),
    ),
    SEARCH(Routes.SEARCH, "Search", Icons.Filled.Search),
    BROWSE(Routes.BROWSE, "Browse", Icons.AutoMirrored.Filled.List, setOf(Routes.CATEGORY)),
    SAVED(Routes.SAVED, "Saved", Icons.Filled.Favorite, setOf(Routes.BACKUP, Routes.UPDATES)),
}
