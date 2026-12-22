package com.bicloglish.app.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bicloglish.app.data.DictionaryRepository
import com.bicloglish.app.ui.navigation.Routes
import com.bicloglish.core.io.TsvDictionaryCodec
import com.bicloglish.core.model.Entry
import com.bicloglish.core.model.EntrySource
import com.bicloglish.core.model.PartOfSpeech
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class EntryForm(
    val english: String = "",
    val bikol: String = "",
    val tagalog: String = "",
    val partOfSpeech: PartOfSpeech = PartOfSpeech.NOUN,
    val categoryKey: String = "mine",
    val note: String = "",
    val exampleBikol: String = "",
    val exampleEnglish: String = "",
    val exampleTagalog: String = "",
    val exampleTagalogEnglish: String = "",
) {
    val isValid: Boolean get() = english.isNotBlank() && bikol.isNotBlank()

    fun toEntry(id: String): Entry = Entry(
        id = id,
        english = TsvDictionaryCodec.sanitize(english),
        bikol = TsvDictionaryCodec.sanitize(bikol),
        tagalog = TsvDictionaryCodec.sanitize(tagalog),
        partOfSpeech = partOfSpeech,
        categoryKey = categoryKey,
        note = TsvDictionaryCodec.sanitize(note),
        exampleBikol = TsvDictionaryCodec.sanitize(exampleBikol),
        exampleEnglish = TsvDictionaryCodec.sanitize(exampleEnglish),
        exampleTagalog = TsvDictionaryCodec.sanitize(exampleTagalog),
        exampleTagalogEnglish = TsvDictionaryCodec.sanitize(exampleTagalogEnglish),
        source = EntrySource.USER,
    )

    companion object {
        fun from(entry: Entry) = EntryForm(
            english = entry.english,
            bikol = entry.bikol,
            tagalog = entry.tagalog,
            partOfSpeech = entry.partOfSpeech,
            categoryKey = entry.categoryKey.ifBlank { "mine" },
            note = entry.note,
            exampleBikol = entry.exampleBikol,
            exampleEnglish = entry.exampleEnglish,
            exampleTagalog = entry.exampleTagalog,
            exampleTagalogEnglish = entry.exampleTagalogEnglish,
        )
    }
}

class EntryEditorViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: DictionaryRepository,
) : ViewModel() {
    private val editingId: String? = savedStateHandle.get<String>(Routes.ARG_ID)

    val isEditing: Boolean get() = editingId != null

    var form by mutableStateOf(EntryForm())
        private set

    var isSaving by mutableStateOf(false)
        private set

    init {
        if (editingId != null) {
            viewModelScope.launch {
                val snapshot = repository.snapshot.first { it.isLoaded }
                snapshot.entry(editingId)?.let { form = EntryForm.from(it) }
            }
        }
    }

    fun update(transform: (EntryForm) -> EntryForm) {
        form = transform(form)
    }

    fun save(onSaved: () -> Unit) {
        if (!form.isValid || isSaving) return
        isSaving = true
        viewModelScope.launch {
            repository.saveUserEntry(form.toEntry(editingId.orEmpty()))
            onSaved()
        }
    }
}
