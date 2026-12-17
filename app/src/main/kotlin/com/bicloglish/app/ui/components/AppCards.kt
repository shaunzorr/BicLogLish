package com.bicloglish.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bicloglish.app.ui.theme.Arcade

/**
 * Card styling shared by every list and info card. Containers are always opaque so text never
 * sits on the backdrop, and the content colour is set explicitly rather than inferred.
 */
object AppCards {
    val border = BorderStroke(1.dp, Arcade.Outline)

    @Composable
    fun colors(container: Color = Arcade.Surface): CardColors =
        CardDefaults.cardColors(containerColor = container, contentColor = Arcade.Text)
}
