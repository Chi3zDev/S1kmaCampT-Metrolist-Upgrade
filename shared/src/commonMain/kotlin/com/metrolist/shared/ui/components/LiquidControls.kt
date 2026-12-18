/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * The press, drag and release springs of the toggle, slider and button follow LiquidToggle, LiquidSlider, LiquidButton and
 * DampedDragAnimation of Kyant0/AndroidLiquidGlass (Apache-2.0, https://github.com/Kyant0/AndroidLiquidGlass). They are
 * rewritten in plain Compose, so the thumb is a translucent capsule without that library's lens refraction.
 */

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val ToggleWidth = 64.dp
private val ToggleHeight = 28.dp
private val ThumbWidth = 40.dp
private val ThumbHeight = 24.dp
private val ThumbInset = 2.dp
private val SliderTrackHeight = 6.dp
private val SliderHeight = 40.dp

private fun liquidSpring() = spring<Float>(dampingRatio = 1f, stiffness = 1000f, visibilityThreshold = 0.001f)

/** The squash-and-stretch springs of a thumb that is pressed, shared by the toggle, the slider and the button. */
@Stable
internal class LiquidPressState(
    private val scope: CoroutineScope,
) {
    private val pressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(1f, 0.001f)
    private val scaleYAnimation = Animatable(1f, 0.001f)

    /** 0 at rest and 1 while pressed. */
    val pressProgress: Float get() = pressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value

    fun press(pressedScale: Float) {
        scope.launch { pressAnimation.animateTo(1f, liquidSpring()) }
        scope.launch { scaleXAnimation.animateTo(pressedScale, spring(0.6f, 250f, 0.001f)) }
        scope.launch { scaleYAnimation.animateTo(pressedScale, spring(0.7f, 250f, 0.001f)) }
    }

    fun release() {
        scope.launch { pressAnimation.animateTo(0f, liquidSpring()) }
        scope.launch { scaleXAnimation.animateTo(1f, spring(0.6f, 250f, 0.001f)) }
        scope.launch { scaleYAnimation.animateTo(1f, spring(0.7f, 250f, 0.001f)) }
    }
}

/** Draws the capsule thumb: opaque white at rest, turning into clear glass with a bright rim while it is pressed. */
private fun Modifier.liquidThumb(press: LiquidPressState): Modifier =
    drawBehind {
        val progress = press.pressProgress
        val corner = CornerRadius(size.height / 2f)
        val lift = 1.5.dp.toPx()
        drawRoundRect(Color.Black.copy(alpha = 0.05f), Offset(0f, lift * 2f), size, corner)
        drawRoundRect(Color.Black.copy(alpha = 0.07f), Offset(0f, lift), size, corner)
        drawRoundRect(Color.White.copy(alpha = 1f - 0.72f * progress), cornerRadius = corner)
        if (progress > 0f) {
            drawRoundRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.4f * progress), Color.Transparent)),
                size = Size(size.width, size.height * 0.6f),
                cornerRadius = corner,
            )
            drawRoundRect(
                Color.White.copy(alpha = 0.7f * progress),
                topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                size = Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
                cornerRadius = corner,
                style = Stroke(1.dp.toPx()),
            )
        }
    }

/**
 * An on/off switch in the style of the iOS toggle: a pill track that turns green and a wide thumb that grows while pressed and
 * can be dragged. When [onCheckedChange] is null the switch only shows the state, and [interactionSource] of the row around it
 * drives the pressed look.
 */
@Composable
fun LiquidToggle(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: InteractionSource? = null,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accent = if (dark) Color(0xFF30D158) else Color(0xFF34C759)
    val track = if (dark) Color(0xFF787880).copy(alpha = 0.36f) else Color(0xFF787878).copy(alpha = 0.2f)
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val travel = with(LocalDensity.current) { (ToggleWidth - ThumbWidth - ThumbInset * 2).toPx() }
    val scope = rememberCoroutineScope()
    val fraction = remember { Animatable(if (checked) 1f else 0f, 0.001f) }
    val press = remember(scope) { LiquidPressState(scope) }
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)
    var dragging by remember { mutableStateOf(false) }
    val interactive = enabled && onCheckedChange != null

    LaunchedEffect(checked) {
        if (!dragging) fraction.animateTo(if (checked) 1f else 0f, liquidSpring())
    }
    if (onCheckedChange == null && interactionSource != null) {
        val pressed by interactionSource.collectIsPressedAsState()
        LaunchedEffect(pressed) {
            if (pressed) press.press(1.5f) else press.release()
        }
    }

    Box(
        modifier
            .size(ToggleWidth, ToggleHeight)
            .alpha(if (enabled) 1f else 0.38f)
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
                if (interactive) {
                    onClick {
                        currentOnChange?.invoke(!currentChecked)
                        true
                    }
                }
            }.pointerInput(interactive, travel, isLtr) {
                if (!interactive) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    press.press(1.5f)
                    val slop = viewConfiguration.touchSlop
                    var totalX = 0f
                    var totalY = 0f
                    var moved = false
                    var drag = false
                    var position = fraction.value
                    var ended = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || change.isConsumed) break
                        if (change.changedToUpIgnoreConsumed()) {
                            ended = true
                            break
                        }
                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y
                        if (!moved && (abs(totalX) > slop || abs(totalY) > slop)) {
                            moved = true
                            drag = abs(totalX) > abs(totalY)
                            if (drag) dragging = true
                        }
                        if (drag) {
                            position = (position + delta.x / travel * (if (isLtr) 1f else -1f)).coerceIn(0f, 1f)
                            val shown = position
                            scope.launch { fraction.snapTo(shown) }
                            change.consume()
                        }
                    }
                    dragging = false
                    val target =
                        when {
                            ended && drag -> position >= 0.5f
                            ended && !moved -> !currentChecked
                            else -> currentChecked
                        }
                    if (target != currentChecked) currentOnChange?.invoke(target)
                    scope.launch { fraction.animateTo(if (target) 1f else 0f, liquidSpring()) }
                    press.release()
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .clip(CircleShape)
                .drawBehind { drawRect(lerp(track, accent, fraction.value)) },
        )
        Box(
            Modifier
                .graphicsLayer {
                    val inset = ThumbInset.toPx()
                    translationX = (if (isLtr) 1f else -1f) * lerp(inset, inset + travel, fraction.value)
                    val velocity = fraction.velocity / 50f
                    scaleX = press.scaleX / (1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f))
                    scaleY = press.scaleY * (1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f))
                }.size(ThumbWidth, ThumbHeight)
                .liquidThumb(press),
        )
    }
}

/**
 * A slider in the style of the iOS slider: a thin pill track and a wide thumb that grows while it is dragged. A tap on the
 * track moves the thumb there. With [steps] above 0 the value snaps to that many evenly spaced stops between the ends.
 */
@Composable
fun LiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val accent = if (dark) Color(0xFF0091FF) else Color(0xFF0088FF)
    val track = if (dark) Color(0xFF787880).copy(alpha = 0.36f) else Color(0xFF787878).copy(alpha = 0.2f)
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val scope = rememberCoroutineScope()
    val press = remember(scope) { LiquidPressState(scope) }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(Float.MIN_VALUE)
    val progress = remember { Animatable(((value - valueRange.start) / span).coerceIn(0f, 1f), 0.001f) }
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentValue by rememberUpdatedState(value)

    LaunchedEffect(value, valueRange) {
        progress.animateTo(((value - valueRange.start) / span).coerceIn(0f, 1f), liquidSpring())
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(SliderHeight)
            .alpha(if (enabled) 1f else 0.38f),
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidth = constraints.maxWidth.toFloat()
        val thumbWidth = with(LocalDensity.current) { ThumbWidth.toPx() }
        val travel = (trackWidth - thumbWidth).coerceAtLeast(1f)

        fun valueAt(x: Float): Float {
            val raw = ((x - thumbWidth / 2f) / travel).coerceIn(0f, 1f)
            val fraction = (if (isLtr) raw else 1f - raw)
            val stepped = if (steps > 0) (fraction * (steps + 1)).roundToInt() / (steps + 1f) else fraction
            return valueRange.start + span * stepped
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(SliderHeight)
                .pointerInput(enabled, trackWidth, isLtr, steps, valueRange) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        press.press(1.5f)
                        val slop = viewConfiguration.touchSlop
                        var totalX = 0f
                        var totalY = 0f
                        var moved = false
                        var drag = false
                        var ended = false
                        var lastX = down.position.x
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || change.isConsumed) break
                            if (change.changedToUpIgnoreConsumed()) {
                                ended = true
                                lastX = change.position.x
                                break
                            }
                            val delta = change.positionChange()
                            totalX += delta.x
                            totalY += delta.y
                            if (!moved && (abs(totalX) > slop || abs(totalY) > slop)) {
                                moved = true
                                drag = abs(totalX) > abs(totalY)
                            }
                            if (drag) {
                                lastX = change.position.x
                                val next = valueAt(lastX)
                                if (next != currentValue) currentOnChange(next)
                                change.consume()
                            }
                        }
                        if (ended && !moved) {
                            val next = valueAt(lastX)
                            if (next != currentValue) currentOnChange(next)
                        }
                        press.release()
                    }
                },
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .height(SliderTrackHeight)
                    .clip(CircleShape)
                    .background(track)
                    .drawBehind {
                        val reach = thumbWidth / 2f + travel * progress.value
                        drawRect(accent, topLeft = Offset(if (isLtr) 0f else size.width - reach, 0f), size = Size(reach, size.height))
                    },
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        translationX = (if (isLtr) 1f else -1f) * travel * progress.value
                        val velocity = progress.velocity / 10f
                        scaleX = press.scaleX / (1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f))
                        scaleY = press.scaleY * (1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f))
                    }.size(ThumbWidth, ThumbHeight)
                    .liquidThumb(press),
            )
        }
    }
}

/**
 * A capsule button in the style of the iOS glass button: a translucent capsule with a light rim that swells a little while it
 * is pressed. [tint] fills the capsule when it is set.
 */
@Composable
fun LiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scope = rememberCoroutineScope()
    val press = remember(scope) { LiquidPressState(scope) }
    LaunchedEffect(pressed) {
        if (pressed) press.press(1.06f) else press.release()
    }
    val fill = tint.takeOrElse { MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f) }
    Row(
        modifier
            .graphicsLayer {
                scaleX = press.scaleX
                scaleY = press.scaleY
            }.alpha(if (enabled) 1f else 0.38f)
            .clip(CircleShape)
            .drawBehind {
                drawRect(fill)
                drawRect(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f + 0.12f * press.pressProgress), Color.Transparent), endY = size.height * 0.6f),
                )
                drawRoundRect(
                    Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.45f)),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                    topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                    size = Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
                    cornerRadius = CornerRadius(size.height / 2f),
                    style = Stroke(1.dp.toPx()),
                )
            }.clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ).heightIn(min = 48.dp)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
