package com.bicloglish.app.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bicloglish.app.ui.browse.BrowseScreen
import com.bicloglish.app.ui.browse.CategoryEntriesScreen
import com.bicloglish.app.ui.detail.EntryDetailScreen
import com.bicloglish.app.ui.editor.EntryEditorScreen
import com.bicloglish.app.ui.learn.FlashcardScreen
import com.bicloglish.app.ui.saved.SavedScreen
import com.bicloglish.app.ui.search.SearchScreen

@Composable
fun BicLogLishRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = currentDestination?.route != Routes.EDITOR

    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateToTopLevel(destination) },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.SEARCH,
            modifier = Modifier.padding(padding),
        ) {
            val openEntry: (String) -> Unit = { id -> navController.navigate(Routes.entry(id)) }

            composable(Routes.SEARCH) { SearchScreen(onEntryClick = openEntry) }
            composable(Routes.BROWSE) {
                BrowseScreen(onCategoryClick = { key -> navController.navigate(Routes.category(key)) })
            }
            composable(Routes.LEARN) { FlashcardScreen() }
            composable(Routes.SAVED) {
                SavedScreen(
                    onEntryClick = openEntry,
                    onAddWord = { navController.navigate(Routes.editor()) },
                )
            }
            composable(
                Routes.CATEGORY,
                arguments = listOf(navArgument(Routes.ARG_CATEGORY) { type = NavType.StringType }),
            ) {
                CategoryEntriesScreen(onBack = { navController.popBackStack() }, onEntryClick = openEntry)
            }
            composable(
                Routes.ENTRY,
                arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType }),
            ) {
                EntryDetailScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(Routes.editor(id)) },
                )
            }
            composable(
                Routes.EDITOR,
                arguments = listOf(navArgument(Routes.ARG_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }),
            ) {
                EntryEditorScreen(onDone = { navController.popBackStack() })
            }
        }
    }
}

private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
