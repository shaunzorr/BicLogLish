package com.bicloglish.app.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bicloglish.app.BicLogLishApp
import com.bicloglish.app.ui.browse.BrowseViewModel
import com.bicloglish.app.ui.browse.CategoryEntriesViewModel
import com.bicloglish.app.ui.detail.EntryDetailViewModel
import com.bicloglish.app.ui.editor.EntryEditorViewModel
import com.bicloglish.app.ui.learn.FlashcardViewModel
import com.bicloglish.app.ui.saved.SavedViewModel
import com.bicloglish.app.ui.search.SearchViewModel

/** Single factory for every screen's ViewModel, wired from the [com.bicloglish.app.di.AppContainer]. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { SearchViewModel(repository()) }
        initializer { BrowseViewModel(repository()) }
        initializer { CategoryEntriesViewModel(createSavedStateHandle(), repository()) }
        initializer { EntryDetailViewModel(createSavedStateHandle(), repository()) }
        initializer { FlashcardViewModel(repository()) }
        initializer { SavedViewModel(repository()) }
        initializer { EntryEditorViewModel(createSavedStateHandle(), repository()) }
    }

    private fun CreationExtras.repository() =
        (this[APPLICATION_KEY] as BicLogLishApp).container.dictionaryRepository
}
