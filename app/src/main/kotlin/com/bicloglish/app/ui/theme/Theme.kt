package com.bicloglish.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.bicloglish.core.model.Language

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F6E5C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA8F0DB),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = Color(0xFFB45309),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCC2),
    onSecondaryContainer = Color(0xFF2E1500),
    tertiary = Color(0xFF3B5BA5),
    tertiaryContainer = Color(0xFFDAE2FF),
    background = Color(0xFFFFFBF7),
    surface = Color(0xFFFFFBF7),
    surfaceVariant = Color(0xFFE6EFEA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8CD5BF),
    onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF005142),
    onPrimaryContainer = Color(0xFFA8F0DB),
    secondary = Color(0xFFFFB77C),
    onSecondary = Color(0xFF4C2700),
    secondaryContainer = Color(0xFF6D3A00),
    onSecondaryContainer = Color(0xFFFFDCC2),
    tertiary = Color(0xFFB1C5FF),
    tertiaryContainer = Color(0xFF22438B),
)

@Composable
fun BicLogLishTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}

/** Consistent colour per language across the app. */
@Composable
fun languageColor(language: Language): Color = when (language) {
    Language.ENGLISH -> MaterialTheme.colorScheme.tertiary
    Language.BIKOL -> MaterialTheme.colorScheme.secondary
    Language.TAGALOG -> MaterialTheme.colorScheme.primary
}
