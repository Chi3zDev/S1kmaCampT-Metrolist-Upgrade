package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import org.jetbrains.compose.resources.stringResource

internal enum class IosGlyph { REWIND, FORWARD, PLAY, PAUSE }

/** Transport row drawn as rounded glyphs: rewind, play/pause and fast-forward. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun IosPlayerControls(
    isPlaying: Boolean,
    isLoading: Boolean,
    onSkipPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    showLoadingIndicator: Boolean = true,
    playPauseFocusRequester: FocusRequester? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IosGlyphButton(IosGlyph.REWIND, stringResource(Res.string.previous), color, 56.dp, 40.dp, onSkipPrevious)
        Box(
            Modifier.size(88.dp).then(if (playPauseFocusRequester != null) Modifier.focusRequester(playPauseFocusRequester) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading && showLoadingIndicator) {
                LoadingIndicator(color = color, modifier = Modifier.size(48.dp))
            } else {
                IosGlyphButton(
                    if (isPlaying) IosGlyph.PAUSE else IosGlyph.PLAY,
                    stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                    color,
                    88.dp,
                    52.dp,
                    onTogglePlay,
                )
            }
        }
        IosGlyphButton(IosGlyph.FORWARD, stringResource(Res.string.next), color, 56.dp, 40.dp, onSkipNext)
    }
}

@Composable
internal fun IosGlyphButton(
    glyph: IosGlyph,
    description: String,
    color: Color,
    touchSize: Dp,
    glyphSize: Dp,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.86f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "iosGlyphScale",
    )
    Box(
        Modifier
            .size(touchSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (pressed) 0.7f else 1f
            }.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .semantics {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(glyphSize)) { drawGlyph(glyph, color) }
    }
}

private fun DrawScope.drawGlyph(
    glyph: IosGlyph,
    color: Color,
) {
    val w = size.width
    val h = size.height
    when (glyph) {
        IosGlyph.PAUSE -> {
            val barW = w * 0.28f
            val radius = CornerRadius(barW * 0.3f)
            drawRoundRect(color, Offset(w * 0.12f, 0f), Size(barW, h), radius)
            drawRoundRect(color, Offset(w - w * 0.12f - barW, 0f), Size(barW, h), radius)
        }
        IosGlyph.PLAY -> roundedTriangle(color, Offset(w * 0.14f, 0f), w * 0.76f, h, forward = true)
        IosGlyph.FORWARD -> {
            roundedTriangle(color, Offset(0f, h * 0.1f), w * 0.5f, h * 0.8f, forward = true)
            roundedTriangle(color, Offset(w * 0.5f, h * 0.1f), w * 0.5f, h * 0.8f, forward = true)
        }
        IosGlyph.REWIND -> {
            roundedTriangle(color, Offset(0f, h * 0.1f), w * 0.5f, h * 0.8f, forward = false)
            roundedTriangle(color, Offset(w * 0.5f, h * 0.1f), w * 0.5f, h * 0.8f, forward = false)
        }
    }
}

private fun DrawScope.roundedTriangle(
    color: Color,
    topLeft: Offset,
    width: Float,
    height: Float,
    forward: Boolean,
) {
    val path =
        Path().apply {
            if (forward) {
                moveTo(topLeft.x, topLeft.y)
                lineTo(topLeft.x + width, topLeft.y + height / 2f)
                lineTo(topLeft.x, topLeft.y + height)
            } else {
                moveTo(topLeft.x + width, topLeft.y)
                lineTo(topLeft.x, topLeft.y + height / 2f)
                lineTo(topLeft.x + width, topLeft.y + height)
            }
            close()
        }
    val round = size.minDimension * 0.07f
    drawPath(path, color, style = Fill)
    drawPath(path, color, style = Stroke(round * 2f, join = StrokeJoin.Round))
}
