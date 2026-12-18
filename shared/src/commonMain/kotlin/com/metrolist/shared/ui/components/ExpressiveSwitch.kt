/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics

/**
 * The app's switch: the liquid toggle with a haptic tick on every change. Pass the [interactionSource] of the row around a
 * display-only switch (null [onCheckedChange]) so the thumb swells while the row is pressed.
 */
@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: InteractionSource? = null,
) {
    val haptics = rememberMetrolistHaptics()
    LiquidToggle(
        checked = checked,
        onCheckedChange =
            onCheckedChange?.let { onChange ->
                { value ->
                    haptics.toggle(value)
                    onChange(value)
                }
            },
        modifier = modifier,
        enabled = enabled,
        interactionSource = interactionSource,
    )
}
