package com.bicloglish.app.ui.navigation

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.graphics.Color
import com.bicloglish.app.game.Cue
import com.bicloglish.app.ui.fx.LocalFx
import com.bicloglish.app.ui.game.TrophyScreen
import com.bicloglish.app.ui.theme.Arcade
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.bicloglish.app.ui.listening.ListeningScreen
import com.bicloglish.app.ui.problems.ProblemWordsScreen
import com.bicloglish.app.ui.words.WordListScreen
import com.bicloglish.app.ui.confusions.ConfusedPairsScreen
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bicloglish.app.ui.backup.BackupScreen
import com.bicloglish.app.ui.browse.BrowseScreen
import com.bicloglish.app.ui.goals.GoalsScreen
import com.bicloglish.app.ui.update.UpdatePrompt
import com.bicloglish.app.ui.update.UpdateScreen
import com.bicloglish.app.ui.grammar.GrammarLessonScreen
import com.bicloglish.app.ui.grammar.GrammarListScreen
import com.bicloglish.app.ui.learn.LearnHubScreen
import com.bicloglish.app.ui.learn.ReviewScreen
import com.bicloglish.app.ui.browse.CategoryEntriesScreen
import com.bicloglish.app.ui.detail.EntryDetailScreen
import com.bicloglish.app.ui.editor.EntryEditorScreen
import com.bicloglish.app.ui.learn.FlashcardScreen
import com.bicloglish.app.ui.saved.SavedScreen
import com.bicloglish.app.ui.search.SearchScreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BicLogLishRoot(openLearnRequest: Int = 0) {
    val navController = rememberNavController()
    LaunchedEffect(openLearnRequest) {
        if (openLearnRequest > 0) navController.navigateToTopLevel(TopLevelDestination.LEARN)
    }
    UpdatePrompt()
    val fx = LocalFx.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    // Hide the tab bar while typing so the keyboard doesn't squeeze the screen.
    val showBottomBar = currentDestination?.route != Routes.EDITOR && !WindowInsets.isImeVisible

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = Arcade.Text,
        contentWindowInsets = WindowInsets.navigationBars,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = Arcade.Surface, tonalElevation = 0.dp) {
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == destination.route || it.route in destination.children
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Arcade.Ink,
                                selectedTextColor = Arcade.Text,
                                indicatorColor = Arcade.Primary,
                                unselectedIconColor = Arcade.TextDim,
                                unselectedTextColor = Arcade.TextDim,
                            ),
                            onClick = {
                                if (!selected) fx.feedback?.play(Cue.TAP)
                                navController.navigateToTopLevel(destination)
                            },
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
            startDestination = Routes.LEARN,
            // Mark the bars' space as used, so screens' imePadding() only adds what the keyboard covers beyond it.
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            val openEntry: (String) -> Unit = { id -> navController.navigate(Routes.entry(id)) }

            composable(Routes.SEARCH) { SearchScreen(onEntryClick = openEntry) }
            composable(Routes.BROWSE) {
                BrowseScreen(onCategoryClick = { key -> navController.navigate(Routes.category(key)) })
            }
            composable(Routes.LEARN) {
                LearnHubScreen(
                    onReview = { deck -> navController.navigate(Routes.review(deck.code)) },
                    onPractice = { navController.navigate(Routes.practice()) },
                    onGrammar = { navController.navigate(Routes.GRAMMAR) },
                    onGoals = { navController.navigate(Routes.GOALS) },
                    onTrophies = { navController.navigate(Routes.TROPHIES) },
                    onProblemWords = { navController.navigate(Routes.problems()) },
                    onConfusedPairs = { navController.navigate(Routes.confusions()) },
                    onListening = { navController.navigate(Routes.LISTENING) },
                    onWordList = { navController.navigate(Routes.words()) },
                )
            }
            composable(Routes.LISTENING) { ListeningScreen(onBack = { navController.popBackStack() }) }
            composable(
                Routes.WORDS,
                arguments = listOf(
                    navArgument(Routes.ARG_DECK) { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) {
                WordListScreen(onBack = { navController.popBackStack() }, onEntryClick = openEntry)
            }
            composable(
                Routes.CONFUSIONS,
                arguments = listOf(
                    navArgument(Routes.ARG_DECK) { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) {
                ConfusedPairsScreen(onBack = { navController.popBackStack() })
            }
            composable(
                Routes.PROBLEMS,
                arguments = listOf(
                    navArgument(Routes.ARG_DECK) { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) {
                ProblemWordsScreen(
                    onBack = { navController.popBackStack() },
                    onEntryClick = openEntry,
                    onConfusedPairs = { deck -> navController.navigate(Routes.confusions(deck.code)) },
                )
            }
            composable(Routes.TROPHIES) { TrophyScreen(onBack = { navController.popBackStack() }) }
            composable(
                Routes.REVIEW,
                arguments = listOf(navArgument(Routes.ARG_DECK) { type = NavType.StringType }),
            ) {
                ReviewScreen(
                    onBack = { navController.popBackStack() },
                    onPracticeDeck = { deck -> navController.navigate(Routes.practice(deck.code)) },
                    onProblemWords = { deck -> navController.navigate(Routes.problems(deck.code)) },
                    onWordList = { deck -> navController.navigate(Routes.words(deck.code)) },
                )
            }
            composable(Routes.GOALS) { GoalsScreen(onBack = { navController.popBackStack() }) }
            composable(
                Routes.PRACTICE,
                arguments = listOf(
                    navArgument(Routes.ARG_DECK) { type = NavType.StringType; nullable = true; defaultValue = null },
                ),
            ) {
                FlashcardScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.GRAMMAR) {
                GrammarListScreen(
                    onBack = { navController.popBackStack() },
                    onLesson = { id -> navController.navigate(Routes.grammarLesson(id)) },
                )
            }
            composable(
                Routes.GRAMMAR_LESSON,
                arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType }),
            ) {
                GrammarLessonScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.BACKUP) { BackupScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.UPDATES) { UpdateScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.SAVED) {
                SavedScreen(
                    onEntryClick = openEntry,
                    onAddWord = { navController.navigate(Routes.editor()) },
                    onBackup = { navController.navigate(Routes.BACKUP) },
                    onUpdates = { navController.navigate(Routes.UPDATES) },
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
                    onEntryClick = openEntry,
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
