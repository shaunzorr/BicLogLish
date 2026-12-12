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

    const val ENTRY = "entry/{$ARG_ID}"
    const val CATEGORY = "category/{$ARG_CATEGORY}"
    const val EDITOR = "editor?$ARG_ID={$ARG_ID}"

    fun entry(id: String) = "entry/${Uri.encode(id)}"
    fun category(key: String) = "category/${Uri.encode(key)}"
    fun editor(id: String? = null) = if (id == null) "editor" else "editor?$ARG_ID=${Uri.encode(id)}"
}

enum class TopLevelDestination(val route: String, val label: String, val icon: ImageVector) {
    SEARCH(Routes.SEARCH, "Search", Icons.Filled.Search),
    BROWSE(Routes.BROWSE, "Browse", Icons.AutoMirrored.Filled.List),
    LEARN(Routes.LEARN, "Learn", Icons.Filled.Star),
    SAVED(Routes.SAVED, "Saved", Icons.Filled.Favorite),
}
