package com.bicloglish.app.ui.grammar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.GrammarRepository
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.grammar.GrammarLesson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GrammarListViewModel(repository: GrammarRepository) : ViewModel() {
    private val _lessons = MutableStateFlow<List<GrammarLesson>>(emptyList())
    val lessons: StateFlow<List<GrammarLesson>> = _lessons.asStateFlow()

    init {
        viewModelScope.launch { _lessons.value = repository.lessons() }
    }
}

class GrammarLessonViewModel(savedStateHandle: SavedStateHandle, repository: GrammarRepository) : ViewModel() {
    private val id: String = checkNotNull(savedStateHandle.get<String>(Routes.ARG_ID))
    private val _lesson = MutableStateFlow<GrammarLesson?>(null)
    val lesson: StateFlow<GrammarLesson?> = _lesson.asStateFlow()

    init {
        viewModelScope.launch { _lesson.value = repository.lesson(id) }
    }
}
