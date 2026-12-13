package com.metrolist.shared.ui.settings

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** The grouped-list backdrop: the rows sit on it as lighter (or, in dark themes, slightly raised) cards, as on iOS. */
fun ColorScheme.settingsPageBackgroundColor(): Color = if (surface.luminance() < 0.5f) surfaceContainerLowest else surfaceContainer

fun ColorScheme.settingsRowContainerColor(pressed: Boolean = false): Color {
    val dark = surface.luminance() < 0.5f
    val container =
        when {
            pressed -> if (dark) surfaceContainerHighest else surfaceContainerHigh
            else -> if (dark) surfaceContainer else surfaceContainerLowest
        }
    // Pure black collapses container tokens; tonal elevation retains the theme's surface tint.
    return if (container == background) surfaceColorAtElevation(if (pressed) 12.dp else 6.dp) else container
}
