package com.metrolist.shared.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.LocalPlayerEffectsAllowed

internal const val MODERN_PANEL_ASPECT = 0.70f
private const val MODERN_DISC_WIDTH_FRACTION = 0.88f
private const val MODERN_DISC_BOTTOM_FRACTION = 0.07f
private const val MODERN_DISC_DEGREES_PER_SECOND = 24f
private val ModernArcScales = floatArrayOf(1.12f, 1.30f, 1.52f, 1.78f, 2.08f, 2.42f)

/** Rounded top, softly rounded bottom: the tall panel the artwork sits in. */
internal val ModernPanelShape =
    RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 12, bottomStartPercent = 12)

/**
 * A tall arched panel. By default the artwork turns as a disc near the bottom with thin arcs around
 * it; when [filled] the artwork covers the whole panel. The artwork is supplied by the player so it
 * keeps its existing image pipeline.
 */
@Composable
internal fun ModernArtwork(
    filled: Boolean,
    isPlaying: Boolean,
    contentColor: Color,
    modifier: Modifier = Modifier,
    artwork: @Composable () -> Unit,
) {
    val fill by animateFloatAsState(if (filled) 1f else 0f, tween(420), label = "modernArtworkFill")
    val angle = remember { mutableFloatStateOf(0f) }
    val spinning = isPlaying && LocalPlayerContentActive.current && LocalPlayerEffectsAllowed.current
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            angle.floatValue = (angle.floatValue + (now - last) / 1_000_000_000f * MODERN_DISC_DEGREES_PER_SECOND) % 360f
            last = now
        }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxHeight()
                .aspectRatio(MODERN_PANEL_ASPECT)
                .clip(ModernPanelShape)
                .background(
                    Brush.verticalGradient(listOf(contentColor.copy(alpha = 0.10f), contentColor.copy(alpha = 0.18f))),
                ),
        ) {
            if (fill < 1f) {
                Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - fill }) {
                    val radius = size.width * MODERN_DISC_WIDTH_FRACTION / 2f
                    val center = Offset(size.width / 2f, size.height - size.width * MODERN_DISC_BOTTOM_FRACTION - radius)
                    ModernArcScales.forEachIndexed { index, scale ->
                        drawCircle(
                            contentColor.copy(alpha = 0.26f - index * 0.035f),
                            radius * scale,
                            center,
                            style = Stroke(1.dp.toPx()),
                        )
                    }
                    drawCircle(Color.Black.copy(alpha = 0.22f), radius, center + Offset(0f, 5.dp.toPx()))
                }
                BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - fill }) {
                    val diameter = maxWidth * MODERN_DISC_WIDTH_FRACTION
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = maxWidth * MODERN_DISC_BOTTOM_FRACTION)
                            .size(diameter)
                            .graphicsLayer {
                                val scale = 1f - 0.08f * fill
                                scaleX = scale
                                scaleY = scale
                                rotationZ = angle.floatValue
                            }.clip(CircleShape),
                    ) {
                        artwork()
                        Canvas(Modifier.fillMaxSize()) { drawDiscDetails() }
                    }
                }
            }
            if (fill > 0f) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = fill }) { artwork() }
            }
        }
    }
}

/** Fine grooves, a bright rim and the spindle hole on top of the artwork disc. */
private fun DrawScope.drawDiscDetails() {
    val radius = size.minDimension / 2f
    listOf(0.94f, 0.86f, 0.78f, 0.70f, 0.62f).forEach { scale ->
        drawCircle(Color.Black.copy(alpha = 0.10f), radius * scale, style = Stroke(radius * 0.006f))
    }
    drawCircle(Color.White.copy(alpha = 0.30f), radius * 0.99f, style = Stroke(radius * 0.02f))
    drawCircle(Color.Black.copy(alpha = 0.55f), radius * 0.13f)
    drawCircle(Color.White.copy(alpha = 0.55f), radius * 0.13f, style = Stroke(radius * 0.012f))
}
