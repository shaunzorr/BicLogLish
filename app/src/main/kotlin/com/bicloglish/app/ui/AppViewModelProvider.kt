package com.bicloglish.app.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bicloglish.app.BicLogLishApp
import com.bicloglish.app.ui.backup.BackupViewModel
import com.bicloglish.app.ui.browse.BrowseViewModel
import com.bicloglish.app.ui.goals.GoalsViewModel
import com.bicloglish.app.ui.grammar.GrammarLessonViewModel
import com.bicloglish.app.ui.grammar.GrammarListViewModel
import com.bicloglish.app.ui.learn.LearnHubViewModel
import com.bicloglish.app.ui.learn.ReviewViewModel
import com.bicloglish.app.ui.listening.ListeningViewModel
import com.bicloglish.app.ui.problems.ProblemWordsViewModel
import com.bicloglish.app.ui.words.WordListViewModel
import com.bicloglish.app.ui.confusions.ConfusedPairsViewModel
import com.bicloglish.app.ui.browse.CategoryEntriesViewModel
import com.bicloglish.app.ui.detail.EntryDetailViewModel
import com.bicloglish.app.ui.editor.EntryEditorViewModel
import com.bicloglish.app.ui.learn.FlashcardViewModel
import com.bicloglish.app.ui.saved.SavedViewModel
import com.bicloglish.app.ui.search.SearchViewModel
import com.bicloglish.app.ui.update.UpdateViewModel
import com.bicloglish.app.ui.game.TrophyViewModel

/** Single factory for every screen's ViewModel, wired from the [com.bicloglish.app.di.AppContainer]. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { SearchViewModel(repository()) }
        initializer { UpdateViewModel(container().updateRepository) }
        initializer { BrowseViewModel(repository()) }
        initializer { CategoryEntriesViewModel(createSavedStateHandle(), repository()) }
        initializer { EntryDetailViewModel(createSavedStateHandle(), repository(), container().memoryHookRepository) }
        initializer { FlashcardViewModel(createSavedStateHandle(), repository(), container().studyRepository, container().answerRecorder, container().gameRepository, container().confusionTracker, container().memoryHookRepository) }
        initializer { SavedViewModel(repository()) }
        initializer { EntryEditorViewModel(createSavedStateHandle(), repository()) }
        initializer { LearnHubViewModel(repository(), container().studyRepository, container().progressRepository, container().gameRepository) }
        initializer { ReviewViewModel(createSavedStateHandle(), repository(), container().studyRepository, container().answerRecorder, container().gameRepository, container().memoryHookRepository, container().confusionTracker) }
        initializer { ProblemWordsViewModel(createSavedStateHandle(), repository(), container().studyRepository, container().memoryHookRepository) }
        initializer {
            ConfusedPairsViewModel(
                createSavedStateHandle(), repository(), container().studyRepository, container().confusionRepository,
                container().memoryHookRepository, container().answerRecorder,
            )
        }
        initializer { WordListViewModel(createSavedStateHandle(), repository(), container().studyRepository) }
        initializer {
            ListeningViewModel(repository(), container().studyRepository, container().answerRecorder, container().gameRepository)
        }
        initializer { TrophyViewModel(container().gameRepository, container().gameSettingsRepository) }
        initializer { GoalsViewModel(container().progressRepository, container().reminderRepository) }
        initializer { GrammarListViewModel(container().grammarRepository) }
        initializer { GrammarLessonViewModel(createSavedStateHandle(), container().grammarRepository) }
        initializer { BackupViewModel(container().backupRepository) }
    }

    private fun CreationExtras.container() = (this[APPLICATION_KEY] as BicLogLishApp).container

    private fun CreationExtras.repository() = container().dictionaryRepository
}
