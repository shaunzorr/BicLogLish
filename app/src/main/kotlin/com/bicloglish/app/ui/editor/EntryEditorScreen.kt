package com.bicloglish.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.components.SimpleDropdown
import com.bicloglish.core.model.Categories
import com.bicloglish.core.model.PartOfSpeech

@Composable
fun EntryEditorScreen(
    onDone: () -> Unit,
    viewModel: EntryEditorViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val form = viewModel.form

    ScreenScaffold(
        title = if (viewModel.isEditing) "Edit word" else "Add word",
        onBack = onDone,
        actions = {
            TextButton(onClick = { viewModel.save(onDone) }, enabled = form.isValid && !viewModel.isSaving) {
                Text("Save")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FormField("Bikol *", form.bikol) { v -> viewModel.update { it.copy(bikol = v) } }
            FormField("English *", form.english) { v -> viewModel.update { it.copy(english = v) } }
            FormField("Tagalog", form.tagalog) { v -> viewModel.update { it.copy(tagalog = v) } }

            SimpleDropdown(
                label = "Type of word",
                options = PartOfSpeech.entries,
                selected = form.partOfSpeech,
                optionLabel = { it.label },
                onSelect = { pos -> viewModel.update { it.copy(partOfSpeech = pos) } },
                modifier = Modifier.fillMaxWidth(),
            )
            SimpleDropdown(
                label = "Topic",
                options = Categories.all,
                selected = Categories.forKey(form.categoryKey),
                optionLabel = { it.label },
                onSelect = { category -> viewModel.update { it.copy(categoryKey = category.key) } },
                modifier = Modifier.fillMaxWidth(),
            )

            FormField("Example sentence (Bikol)", form.exampleBikol, singleLine = false) { v ->
                viewModel.update { it.copy(exampleBikol = v) }
            }
            FormField("Bikol example in English", form.exampleEnglish, singleLine = false) { v ->
                viewModel.update { it.copy(exampleEnglish = v) }
            }
            FormField("Example sentence (Tagalog)", form.exampleTagalog, singleLine = false) { v ->
                viewModel.update { it.copy(exampleTagalog = v) }
            }
            FormField("Tagalog example in English", form.exampleTagalogEnglish, singleLine = false) { v ->
                viewModel.update { it.copy(exampleTagalogEnglish = v) }
            }
            FormField("Note (who taught you, how to use it...)", form.note, singleLine = false) { v ->
                viewModel.update { it.copy(note = v) }
            }

            Text("* required", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = { viewModel.save(onDone) },
                enabled = form.isValid && !viewModel.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }
}

@Composable
private fun FormField(label: String, value: String, singleLine: Boolean = true, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}
