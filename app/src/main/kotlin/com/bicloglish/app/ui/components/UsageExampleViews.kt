package com.bicloglish.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.labelCaps
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.model.UsageExample

/** A usage example on the word page: language tag, the sentence (with speech) and its English. */
@Composable
fun UsageExampleBlock(example: UsageExample, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LanguageTag(example.language)
            SpeakButton(example.text, example.language)
        }
        Text(
            example.text,
            style = MaterialTheme.typography.titleMedium,
            color = languageColor(example.language),
            fontStyle = FontStyle.Italic,
        )
        if (example.english.isNotBlank()) {
            Text(example.english, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/**
 * A compact, centred usage example for the back of a study card. Labelled with its language, since a
 * card may fall back to an example in a language other than the one being studied.
 */
@Composable
fun CardUsageExample(example: UsageExample, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("${example.language.displayName} example".uppercase(), style = labelCaps(11), color = Arcade.TextDim)
        Text(
            example.text,
            style = MaterialTheme.typography.bodyMedium,
            color = languageColor(example.language),
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
        )
        if (example.english.isNotBlank()) {
            Text(example.english, style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim, textAlign = TextAlign.Center)
        }
    }
}
