/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add
import com.metrolist.shared.generated.resources.remove
import com.metrolist.shared.generated.resources.reset
import com.metrolist.shared.generated.resources.share_card_hint
import com.metrolist.shared.generated.resources.share_card_horizontal
import com.metrolist.shared.generated.resources.share_card_rotation
import com.metrolist.shared.generated.resources.share_card_size
import com.metrolist.shared.generated.resources.share_card_tilt_x
import com.metrolist.shared.generated.resources.share_card_tilt_y
import com.metrolist.shared.generated.resources.share_card_vertical
import com.metrolist.shared.generated.resources.share_color_brightness
import com.metrolist.shared.generated.resources.share_color_hue
import com.metrolist.shared.generated.resources.share_color_saturation
import com.metrolist.shared.generated.resources.share_gradient_angle
import com.metrolist.shared.generated.resources.share_gradient_anim_aurora
import com.metrolist.shared.generated.resources.share_gradient_anim_neon
import com.metrolist.shared.generated.resources.share_gradient_anim_ocean
import com.metrolist.shared.generated.resources.share_gradient_anim_rose
import com.metrolist.shared.generated.resources.share_gradient_anim_sunset
import com.metrolist.shared.generated.resources.share_gradient_animated
import com.metrolist.shared.generated.resources.share_gradient_aurora
import com.metrolist.shared.generated.resources.share_gradient_colors
import com.metrolist.shared.generated.resources.share_gradient_glow
import com.metrolist.shared.generated.resources.share_gradient_linear
import com.metrolist.shared.generated.resources.share_gradient_motion_flow
import com.metrolist.shared.generated.resources.share_gradient_motion_off
import com.metrolist.shared.generated.resources.share_gradient_motion_pulse
import com.metrolist.shared.generated.resources.share_gradient_motion_rotate
import com.metrolist.shared.generated.resources.share_gradient_pattern
import com.metrolist.shared.generated.resources.share_gradient_preset_cover
import com.metrolist.shared.generated.resources.share_gradient_preset_midnight
import com.metrolist.shared.generated.resources.share_gradient_preset_ocean
import com.metrolist.shared.generated.resources.share_gradient_preset_rose
import com.metrolist.shared.generated.resources.share_gradient_preset_smoke
import com.metrolist.shared.generated.resources.share_gradient_preset_sunset
import com.metrolist.shared.generated.resources.share_gradient_presets
import com.metrolist.shared.generated.resources.share_gradient_radial
import com.metrolist.shared.generated.resources.share_gradient_slot
import com.metrolist.shared.ui.components.LiquidGlassChip
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Sliders that place the card on the poster; dragging, pinching and twisting the preview changes the same values. */
@Composable
internal fun PosterCardControls(
    transform: PosterCardTransform,
    enabled: Boolean,
    onChange: (PosterCardTransform) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(Res.string.share_card_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LabeledSlider(
            label = stringResource(Res.string.share_card_rotation),
            value = transform.rotation,
            range = -180f..180f,
            valueText = "${transform.rotation.roundToInt()}°",
            enabled = enabled,
        ) { onChange(transform.copy(rotation = it)) }
        LabeledSlider(
            label = stringResource(Res.string.share_card_tilt_x),
            value = transform.tiltX,
            range = -MAX_CARD_TILT..MAX_CARD_TILT,
            valueText = "${transform.tiltX.roundToInt()}°",
            enabled = enabled,
        ) { onChange(transform.copy(tiltX = it)) }
        LabeledSlider(
            label = stringResource(Res.string.share_card_tilt_y),
            value = transform.tiltY,
            range = -MAX_CARD_TILT..MAX_CARD_TILT,
            valueText = "${transform.tiltY.roundToInt()}°",
            enabled = enabled,
        ) { onChange(transform.copy(tiltY = it)) }
        LabeledSlider(
            label = stringResource(Res.string.share_card_size),
            value = transform.scale,
            range = MIN_CARD_SCALE..MAX_CARD_SCALE,
            valueText = "${(transform.scale * 100f).roundToInt()}%",
            enabled = enabled,
        ) { onChange(transform.copy(scale = it)) }
        LabeledSlider(
            label = stringResource(Res.string.share_card_horizontal),
            value = transform.offsetX,
            range = -MAX_CARD_OFFSET..MAX_CARD_OFFSET,
            valueText = "${(transform.offsetX * 100f).roundToInt()}",
            enabled = enabled,
        ) { onChange(transform.copy(offsetX = it)) }
        LabeledSlider(
            label = stringResource(Res.string.share_card_vertical),
            value = transform.offsetY,
            range = -MAX_CARD_OFFSET..MAX_CARD_OFFSET,
            valueText = "${(transform.offsetY * 100f).roundToInt()}",
            enabled = enabled,
        ) { onChange(transform.copy(offsetY = it)) }
        TextButton(onClick = { onChange(PosterCardTransform()) }, enabled = enabled && !transform.isIdentity) {
            Text(stringResource(Res.string.reset))
        }
    }
}

internal const val MIN_CARD_SCALE = 0.5f
internal const val MAX_CARD_SCALE = 1.6f
internal const val MAX_CARD_OFFSET = 0.6f
internal const val MAX_CARD_TILT = 60f

@Composable
internal fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.width(112.dp))
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range, enabled = enabled, modifier = Modifier.weight(1f))
        Text(valueText, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(44.dp))
    }
}

private enum class AnimatedGradientTemplate(
    val label: StringResource,
    val pattern: PosterGradientPattern,
    val colors: List<Color>,
    val angle: Float,
    val motion: PosterGradientMotion,
) {
    AURORA(Res.string.share_gradient_anim_aurora, PosterGradientPattern.AURORA, listOf(Color(0xFF021B2B), Color(0xFF00B894), Color(0xFF6C5CE7), Color(0xFF0A0A1F)), 150f, PosterGradientMotion.FLOW),
    SUNSET(Res.string.share_gradient_anim_sunset, PosterGradientPattern.LINEAR, listOf(Color(0xFFFF5E62), Color(0xFFFFB36B), Color(0xFF6A2C91), Color(0xFFFF5E62)), 20f, PosterGradientMotion.FLOW),
    OCEAN(Res.string.share_gradient_anim_ocean, PosterGradientPattern.RADIAL, listOf(Color(0xFF6FD3FF), Color(0xFF0D47A1), Color(0xFF020B24)), 0f, PosterGradientMotion.PULSE),
    NEON(Res.string.share_gradient_anim_neon, PosterGradientPattern.LINEAR, listOf(Color(0xFFFF2E93), Color(0xFF7A2BFF), Color(0xFF14E1FF)), 0f, PosterGradientMotion.ROTATE),
    ROSE(Res.string.share_gradient_anim_rose, PosterGradientPattern.GLOW, listOf(Color(0xFFF48FB1), Color(0xFF9C27B0), Color(0xFF12081F)), 60f, PosterGradientMotion.FLOW),
}

/** Motion choices and ready-made animated gradients for the video; the colours stay editable in the gradient editor. */
@Composable
internal fun AnimatedGradientControls(
    gradient: PosterGradient,
    enabled: Boolean,
    onChange: (PosterGradient) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.share_gradient_animated), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PosterGradientMotion.entries.forEach { option ->
                LiquidGlassChip(
                    selected = gradient.motion == option,
                    enabled = enabled,
                    onClick = { onChange(gradient.copy(motion = option)) },
                    label = {
                        Text(
                            stringResource(
                                when (option) {
                                    PosterGradientMotion.NONE -> Res.string.share_gradient_motion_off
                                    PosterGradientMotion.FLOW -> Res.string.share_gradient_motion_flow
                                    PosterGradientMotion.PULSE -> Res.string.share_gradient_motion_pulse
                                    PosterGradientMotion.ROTATE -> Res.string.share_gradient_motion_rotate
                                },
                            ),
                            maxLines = 1,
                        )
                    },
                )
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnimatedGradientTemplate.entries.forEach { template ->
                val value = PosterGradient(template.pattern, template.colors, template.angle, template.motion)
                PresetSwatch(stringResource(template.label), value, enabled) { onChange(value) }
            }
        }
    }
}

private enum class GradientPreset(
    val label: StringResource,
    val pattern: PosterGradientPattern,
    val colors: List<Color>,
    val angle: Float,
) {
    SMOKE(Res.string.share_gradient_preset_smoke, PosterGradientPattern.GLOW, listOf(Color(0xFF9B9B9B), Color(0xFF5E5E5E), Color(0xFF1A1A1A)), 35f),
    MIDNIGHT(Res.string.share_gradient_preset_midnight, PosterGradientPattern.AURORA, listOf(Color(0xFF000000), Color(0xFF1337B8), Color(0xFF3A74FF), Color(0xFFFFFFFF)), 160f),
    SUNSET(Res.string.share_gradient_preset_sunset, PosterGradientPattern.LINEAR, listOf(Color(0xFFFF5E62), Color(0xFFFF9966), Color(0xFF3A1C71)), 20f),
    OCEAN(Res.string.share_gradient_preset_ocean, PosterGradientPattern.RADIAL, listOf(Color(0xFF4FC3F7), Color(0xFF0D47A1), Color(0xFF020B24)), 0f),
    ROSE(Res.string.share_gradient_preset_rose, PosterGradientPattern.GLOW, listOf(Color(0xFFF48FB1), Color(0xFF7B1FA2), Color(0xFF12081F)), 60f),
}

private val SwatchColors =
    listOf(
        Color(0xFF000000),
        Color(0xFF3A3A3A),
        Color(0xFF8A8A8A),
        Color(0xFFFFFFFF),
        Color(0xFFE53935),
        Color(0xFFFF7043),
        Color(0xFFFFCA28),
        Color(0xFF66BB6A),
        Color(0xFF26C6DA),
        Color(0xFF1E5BFF),
        Color(0xFF5E35B1),
        Color(0xFFEC407A),
    )

private const val MAX_GRADIENT_COLORS = 4

/**
 * Editor for the gradient background: pattern, ready-made presets, the colours themselves with a picker, and the angle.
 * [coverColors] are the colours taken from the artwork.
 */
@Composable
internal fun PosterGradientEditor(
    gradient: PosterGradient,
    coverColors: List<Color>,
    enabled: Boolean,
    onChange: (PosterGradient) -> Unit,
) {
    var slot by remember { mutableIntStateOf(0) }
    val activeSlot = slot.coerceIn(0, gradient.colors.lastIndex)
    var hsv by remember(activeSlot) { mutableStateOf(gradient.colors[activeSlot].toHsv()) }

    fun setColor(
        index: Int,
        color: Color,
    ) = onChange(gradient.copy(colors = gradient.colors.toMutableList().also { it[index] = color }))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.share_gradient_pattern), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PosterGradientPattern.entries.forEach { option ->
                LiquidGlassChip(
                    selected = gradient.pattern == option,
                    enabled = enabled,
                    onClick = { onChange(gradient.copy(pattern = option)) },
                    label = {
                        Text(
                            stringResource(
                                when (option) {
                                    PosterGradientPattern.LINEAR -> Res.string.share_gradient_linear
                                    PosterGradientPattern.RADIAL -> Res.string.share_gradient_radial
                                    PosterGradientPattern.GLOW -> Res.string.share_gradient_glow
                                    PosterGradientPattern.AURORA -> Res.string.share_gradient_aurora
                                },
                            ),
                            maxLines = 1,
                        )
                    },
                )
            }
        }

        Text(stringResource(Res.string.share_gradient_presets), style = MaterialTheme.typography.titleSmall)
        val presetScroll = rememberScrollState()
        Row(Modifier.fillMaxWidth().horizontalScroll(presetScroll), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            coverColors.takeIf { it.size >= 2 }?.let { colors ->
                val cover = PosterGradient(PosterGradientPattern.LINEAR, colors.take(3), 35f)
                PresetSwatch(stringResource(Res.string.share_gradient_preset_cover), cover, enabled) { onChange(cover) }
            }
            GradientPreset.entries.forEach { preset ->
                val value = PosterGradient(preset.pattern, preset.colors, preset.angle)
                PresetSwatch(stringResource(preset.label), value, enabled) { onChange(value) }
            }
        }

        Text(stringResource(Res.string.share_gradient_colors), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            gradient.colors.forEachIndexed { index, color ->
                val description = stringResource(Res.string.share_gradient_slot, index + 1)
                Box(
                    Modifier
                        .size(40.dp)
                        .semantics { contentDescription = description }
                        .clip(CircleShape)
                        .background(color)
                        .border(if (index == activeSlot) 3.dp else 1.dp, if (index == activeSlot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable(enabled = enabled) { slot = index },
                )
            }
            if (gradient.colors.size < MAX_GRADIENT_COLORS) {
                LiquidGlassChip(
                    selected = false,
                    enabled = enabled,
                    onClick = {
                        onChange(gradient.copy(colors = gradient.colors + gradient.colors.last()))
                        slot = gradient.colors.size
                    },
                    label = { Text(stringResource(Res.string.add), maxLines = 1) },
                )
            }
            if (gradient.colors.size > 2) {
                LiquidGlassChip(
                    selected = false,
                    enabled = enabled,
                    onClick = {
                        onChange(gradient.copy(colors = gradient.colors.filterIndexed { index, _ -> index != activeSlot }))
                        slot = 0
                    },
                    label = { Text(stringResource(Res.string.remove), maxLines = 1) },
                )
            }
        }

        val swatchScroll = rememberScrollState()
        Row(Modifier.fillMaxWidth().horizontalScroll(swatchScroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (coverColors.take(4) + SwatchColors).forEach { color ->
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable(enabled = enabled) {
                            hsv = color.toHsv()
                            setColor(activeSlot, color)
                        },
                )
            }
        }
        LabeledSlider(stringResource(Res.string.share_color_hue), hsv.first, 0f..360f, "${hsv.first.roundToInt()}°", enabled) {
            hsv = hsv.copy(first = it)
            setColor(activeSlot, Color.hsv(it, hsv.second, hsv.third))
        }
        LabeledSlider(stringResource(Res.string.share_color_saturation), hsv.second, 0f..1f, "${(hsv.second * 100f).roundToInt()}%", enabled) {
            hsv = hsv.copy(second = it)
            setColor(activeSlot, Color.hsv(hsv.first, it, hsv.third))
        }
        LabeledSlider(stringResource(Res.string.share_color_brightness), hsv.third, 0f..1f, "${(hsv.third * 100f).roundToInt()}%", enabled) {
            hsv = hsv.copy(third = it)
            setColor(activeSlot, Color.hsv(hsv.first, hsv.second, it))
        }
        LabeledSlider(stringResource(Res.string.share_gradient_angle), gradient.angle, 0f..360f, "${gradient.angle.roundToInt()}°", enabled && gradient.pattern != PosterGradientPattern.RADIAL) {
            onChange(gradient.copy(angle = it))
        }
    }
}

@Composable
private fun PresetSwatch(
    label: String,
    gradient: PosterGradient,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    var time by remember { mutableLongStateOf(0L) }
    if (gradient.motion != PosterGradientMotion.NONE) {
        LaunchedEffect(gradient.motion) {
            while (true) withFrameMillis { time = it }
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp)) {
        Box(
            Modifier
                .size(width = 68.dp, height = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .drawBehind { drawPosterGradient(gradient, time) }
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .clickable(enabled = enabled, onClick = onClick),
        )
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Hue in degrees, then saturation and value from 0 to 1. */
private fun Color.toHsv(): Triple<Float, Float, Float> {
    val max = maxOf(red, green, blue)
    val delta = max - minOf(red, green, blue)
    val hue =
        when {
            delta == 0f -> 0f
            max == red -> 60f * (((green - blue) / delta) % 6f)
            max == green -> 60f * ((blue - red) / delta + 2f)
            else -> 60f * ((red - green) / delta + 4f)
        }
    return Triple(if (hue < 0f) hue + 360f else hue, if (max == 0f) 0f else delta / max, max)
}
