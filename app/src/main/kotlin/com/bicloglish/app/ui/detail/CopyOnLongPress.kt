package com.bicloglish.app.ui.detail

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

internal fun Modifier.copyOnLongPress(onCopy: () -> Unit): Modifier =
    pointerInput(onCopy) { detectTapGestures(onLongPress = { onCopy() }) }
