package com.bicloglish.app.ui.components

import android.widget.Toast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bicloglish.app.audio.Speaker
import com.bicloglish.core.model.Language

/** App-wide speaker, provided once in MainActivity. Null in previews. */
val LocalSpeaker = staticCompositionLocalOf<Speaker?> { null }

/** "Hear it" button. Shows nothing for Bikol (no voice exists) or blank text. */
@Composable
fun SpeakButton(text: String, language: Language, modifier: Modifier = Modifier) {
    val speaker = LocalSpeaker.current ?: return
    if (text.isBlank() || !speaker.canSpeak(language)) return
    val context = LocalContext.current
    IconButton(
        onClick = {
            speaker.speak(text, language) {
                Toast.makeText(
                    context,
                    "No ${language.displayName} voice on this phone. Install one under Settings → Text-to-speech output.",
                    Toast.LENGTH_LONG,
                ).show()
                speaker.openVoiceInstall()
            }
        },
        modifier = modifier,
    ) {
        Icon(VolumeUpIcon, contentDescription = "Hear it in ${language.displayName}")
    }
}

/** Material "volume up" glyph (the extended icon set isn't a dependency, so it's drawn here). */
private val VolumeUpIcon: ImageVector by lazy {
    ImageVector.Builder(name = "VolumeUp", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = addPathNodes(
                "M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02z" +
                    "M14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z",
            ),
            fill = SolidColor(Color.Black),
        )
        .build()
}
