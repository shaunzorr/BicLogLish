package com.bicloglish.app.ui.grammar

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.components.AppCards
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bicloglish.app.ui.AppViewModelProvider
import com.bicloglish.app.ui.components.ScreenScaffold
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.grammar.GrammarBlock
import com.bicloglish.core.model.Language

@Composable
fun GrammarListScreen(
    onBack: () -> Unit,
    onLesson: (String) -> Unit,
    viewModel: GrammarListViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val lessons by viewModel.lessons.collectAsStateWithLifecycle()
    ScreenScaffold(title = "Grammar guide", onBack = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(lessons, key = { _, lesson -> lesson.id }) { index, lesson ->
                Card(onClick = { onLesson(lesson.id) }, modifier = Modifier.fillMaxWidth(), colors = AppCards.colors(), border = AppCards.border) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${index + 1}. ${lesson.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (lesson.summary.isNotBlank()) {
                            Text(lesson.summary, style = MaterialTheme.typography.bodyMedium, color = Arcade.TextDim)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GrammarLessonScreen(
    onBack: () -> Unit,
    viewModel: GrammarLessonViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val lesson by viewModel.lesson.collectAsStateWithLifecycle()
    ScreenScaffold(title = lesson?.title ?: "", onBack = onBack) { padding ->
        val current = lesson ?: return@ScreenScaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            current.blocks.forEach { block -> GrammarBlockView(block) }
        }
    }
}

@Composable
private fun GrammarBlockView(block: GrammarBlock) {
    when (block) {
        is GrammarBlock.Heading -> Text(
            block.text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Arcade.Text,
            modifier = Modifier.padding(top = 8.dp),
        )
        is GrammarBlock.Paragraph -> Text(block.text, style = MaterialTheme.typography.bodyLarge)
        is GrammarBlock.Bullet -> Row {
            Text("•  ", style = MaterialTheme.typography.bodyLarge)
            Text(block.text, style = MaterialTheme.typography.bodyLarge)
        }
        is GrammarBlock.Example -> Card(
            modifier = Modifier.fillMaxWidth(),
            colors = AppCards.colors(),
            border = AppCards.border,
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(block.bikol, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = languageColor(Language.BIKOL))
                if (block.english.isNotBlank()) Text(block.english, style = MaterialTheme.typography.bodyMedium, color = Arcade.Text)
                if (block.tagalog.isNotBlank()) {
                    Text(
                        "TL: ${block.tagalog}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = languageColor(Language.TAGALOG),
                    )
                }
            }
        }
        is GrammarBlock.Table -> GrammarTable(block.rows)
    }
}

@Composable
private fun GrammarTable(rows: List<List<String>>) {
    val columns = rows.maxOfOrNull { it.size } ?: 0
    val borderColor = Arcade.Outline
    Column(
        Modifier
            .horizontalScroll(rememberScrollState())
            .background(Arcade.Surface, MaterialTheme.shapes.small)
            .border(1.dp, borderColor, MaterialTheme.shapes.small),
    ) {
        rows.forEachIndexed { r, row ->
            Row(if (r == 0) Modifier.background(Arcade.SurfaceHigh) else Modifier) {
                (0 until columns).forEach { c ->
                    Text(
                        text = row.getOrElse(c) { "" },
                        style = if (r == 0) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (r == 0) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .width(if (columns <= 3) 120.dp else 104.dp)
                            .border(0.5.dp, borderColor)
                            .padding(8.dp),
                    )
                }
            }
        }
    }
}
