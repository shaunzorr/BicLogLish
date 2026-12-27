package com.bicloglish.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.bicloglish.app.ui.theme.Arcade
import com.bicloglish.app.ui.theme.languageColor
import com.bicloglish.core.morphology.AffixPosition
import com.bicloglish.core.morphology.Breakdown
import com.bicloglish.core.morphology.PieceKind
import com.bicloglish.core.morphology.WordBreakdown

/** Colours of a word's pieces: the root in its language's colour, add-ons in blue, doubled syllables in purple. */
private fun pieceColor(kind: PieceKind, rootColor: Color): Color = when (kind) {
    PieceKind.ROOT -> rootColor
    PieceKind.AFFIX -> Arcade.Primary
    PieceKind.REPEAT -> Arcade.Epic
}

/** The word spelled in coloured pieces separated by thin dots: k·um·a·kain. */
fun spelledPieces(breakdown: Breakdown, rootColor: Color): AnnotatedString = buildAnnotatedString {
    breakdown.pieces.forEachIndexed { i, piece ->
        if (i > 0) withStyle(SpanStyle(color = Arcade.TextFaint)) { append("·") }
        withStyle(SpanStyle(color = pieceColor(piece.kind, rootColor), fontWeight = FontWeight.Bold)) { append(piece.text) }
    }
}

/**
 * How a word is built, in full: the coloured pieces, the root and its meaning (tap to open it), each
 * add-on with what it does, and the tense when the word is a verb.
 */
@Composable
fun WordBreakdownBlock(item: WordBreakdown, onRootClick: ((String) -> Unit)? = null, modifier: Modifier = Modifier) {
    val rootColor = languageColor(item.language)
    val b = item.breakdown
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LanguageTag(item.language)
            Text(spelledPieces(b, rootColor), style = MaterialTheme.typography.titleLarge)
        }
        val rootClick = item.rootEntryId?.let { id -> onRootClick?.let { open -> { open(id) } } }
        Row(
            Modifier.fillMaxWidth().then(if (rootClick != null) Modifier.clickable(onClick = rootClick) else Modifier),
            verticalAlignment = Alignment.Top,
        ) {
            Text("root", style = MaterialTheme.typography.labelLarge, color = Arcade.TextDim, modifier = Modifier.width(56.dp).padding(top = 2.dp))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = rootColor, fontWeight = FontWeight.Bold)) { append(item.rootDisplay) }
                    item.rootMeaning?.let { append("  ·  $it") }
                    if (rootClick != null) withStyle(SpanStyle(color = Arcade.Primary)) { append("  ›") }
                },
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        b.affixes.forEach { affix ->
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    affix.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = pieceColor(if (affix.position == AffixPosition.REPEAT) PieceKind.REPEAT else PieceKind.AFFIX, rootColor),
                    modifier = Modifier.width(if (affix.label.length > 7) 120.dp else 56.dp).padding(top = 2.dp),
                )
                Text(affix.meaning, style = MaterialTheme.typography.bodyMedium)
            }
        }
        b.tense?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Arcade.Text, fontWeight = FontWeight.SemiBold) }
    }
}

/** One or two lines for the back of a study card: k·um·ain ← kain (to eat), plus the tense. */
@Composable
fun CompactBreakdown(item: WordBreakdown, modifier: Modifier = Modifier) {
    val rootColor = languageColor(item.language)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            buildAnnotatedString {
                append(spelledPieces(item.breakdown, rootColor))
                withStyle(SpanStyle(color = Arcade.TextDim)) { append("  ←  ") }
                withStyle(SpanStyle(color = rootColor, fontWeight = FontWeight.Bold)) { append(item.rootDisplay) }
                item.rootMeaning?.let { withStyle(SpanStyle(color = Arcade.TextDim)) { append(" ($it)") } }
            },
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        val line = item.breakdown.tense ?: item.breakdown.affixes.joinToString("  ·  ") { "${it.label} ${it.meaning}" }
        Text(line, style = MaterialTheme.typography.bodySmall, color = Arcade.TextDim, textAlign = TextAlign.Center)
    }
}
