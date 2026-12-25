/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_background_gradient
import com.metrolist.shared.generated.resources.app_background_gradient_dim
import com.metrolist.shared.generated.resources.app_background_gradient_preview
import com.metrolist.shared.generated.resources.apply
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.ui.components.AlertDialog
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val FIELD_SEPARATOR = "|"
private const val COLOR_SEPARATOR = ","
private const val COLOR_RADIX = 16

/** A new wallpaper gradient starts from the same look as the first animated poster gradient. */
private val StartGradient =
    PosterGradient(
        PosterGradientPattern.AURORA,
        listOf(Color(0xFF021B2B), Color(0xFF00B894), Color(0xFF6C5CE7), Color(0xFF0A0A1F)),
        150f,
        PosterGradientMotion.FLOW,
    )

private fun PosterGradient.encode(): String =
    listOf(
        pattern.name,
        motion.name,
        angle.toString(),
        colors.joinToString(COLOR_SEPARATOR) { it.toArgb().toUInt().toString(COLOR_RADIX) },
    ).joinToString(FIELD_SEPARATOR)

private fun decodePosterGradient(text: String): PosterGradient? {
    val fields = text.split(FIELD_SEPARATOR)
    if (fields.size != 4) return null
    val pattern = PosterGradientPattern.entries.firstOrNull { it.name == fields[0] } ?: return null
    val motion = PosterGradientMotion.entries.firstOrNull { it.name == fields[1] } ?: return null
    val angle = fields[2].toFloatOrNull() ?: return null
    val colors =
        fields[3].split(COLOR_SEPARATOR).map { value -> value.toUIntOrNull(COLOR_RADIX)?.let { Color(it.toInt()) } ?: return null }
    return PosterGradient(pattern, colors, angle, motion).takeIf { colors.size >= 2 }
}

/** Whether a stored wallpaper gradient reads back into a gradient that moves. */
fun wallpaperGradientMoves(encoded: String): Boolean = decodePosterGradient(encoded)?.motion?.let { it != PosterGradientMotion.NONE } == true

/**
 * The animated gradient wallpaper behind the app. [animate] false draws one still frame, which the caller uses for the
 * lightweight mode and while the app is covered. The motion is read while drawing, so it does not recompose the screen.
 */
@Composable
fun AnimatedGradientWallpaper(
    encoded: String,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val gradient = remember(encoded) { decodePosterGradient(encoded) } ?: return
    var timeMs by remember { mutableLongStateOf(0L) }
    val moving = animate && gradient.motion != PosterGradientMotion.NONE
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        val begin = withFrameMillis { it } - timeMs
        var last = 0L
        while (true) {
            withFrameMillis { frame ->
                // About 30 frames a second is smooth for a slow wallpaper and half the work of a full refresh.
                if (frame - last >= FRAME_INTERVAL_MS) {
                    last = frame
                    timeMs = frame - begin
                }
            }
        }
    }
    Canvas(modifier) { drawPosterGradient(gradient, timeMs) }
}

private const val FRAME_INTERVAL_MS = 33L

/** Editor for the wallpaper gradient: the same patterns, colours and motions as the poster gradient, with a live preview. */
@Composable
fun WallpaperGradientDialog(
    encoded: String,
    dim: Float,
    onDismiss: () -> Unit,
    onApply: (encoded: String, dim: Float) -> Unit,
) {
    var gradient by remember { mutableStateOf(decodePosterGradient(encoded) ?: StartGradient) }
    var dimming by remember { mutableStateOf(dim.coerceIn(MIN_DIM, MAX_DIM)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.app_background_gradient)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.app_background_gradient_preview), style = MaterialTheme.typography.titleSmall)
                AnimatedGradientWallpaper(
                    encoded = gradient.encode(),
                    animate = true,
                    modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(16.dp)),
                )
                // The preview stays put while the controls scroll. The height cap matters: the glass dialog already
                // scrolls its whole body, and a nested scroll without a bounded height crashes.
                Column(
                    modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LabeledSlider(
                        label = stringResource(Res.string.app_background_gradient_dim),
                        value = dimming,
                        range = MIN_DIM..MAX_DIM,
                        valueText = "${(dimming * 100).roundToInt()}%",
                        enabled = true,
                        onChange = { dimming = it },
                    )
                    AnimatedGradientControls(gradient, true) { gradient = it }
                    PosterGradientEditor(gradient, emptyList(), true) { gradient = it }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onApply(gradient.encode(), dimming) }) { Text(stringResource(Res.string.apply)) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.padding(end = 4.dp)) { Text(stringResource(Res.string.cancel)) } },
    )
}

private const val MIN_DIM = 0.1f
private const val MAX_DIM = 0.9f
