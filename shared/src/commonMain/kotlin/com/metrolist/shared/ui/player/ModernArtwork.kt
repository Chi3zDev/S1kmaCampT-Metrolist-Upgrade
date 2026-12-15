package com.metrolist.shared.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.LocalPlayerEffectsAllowed

private const val MODERN_PANEL_HEIGHT_RATIO = 1.85f
private const val MODERN_PANEL_MAX_WIDTH_FRACTION = 0.64f
private const val MODERN_DISC_WIDTH_FRACTION = 0.82f
private const val MODERN_ARC_RADIUS_FRACTION = 1.2f
private const val MODERN_GROUP_WIDTH_FRACTION = 1.34f
private const val MODERN_DISC_DEGREES_PER_SECOND = 24f

/** A tall panel with a rounded top and a half-round bottom, the shape the artwork sits in. */
private val ModernPanelShape =
    RoundedCornerShape(
        topStart = CornerSize(28.dp),
        topEnd = CornerSize(28.dp),
        bottomEnd = CornerSize(50),
        bottomStart = CornerSize(50),
    )

/**
 * A tall panel with a thin arc around its rounded bottom. By default the artwork turns as a disc in
 * the lower part of the panel; when [filled] the artwork covers the whole panel. The artwork is
 * supplied by the player so it keeps its existing image pipeline.
 */
@Composable
internal fun ModernArtwork(
    filled: Boolean,
    isPlaying: Boolean,
    contentColor: Color,
    modifier: Modifier = Modifier,
    overlay: @Composable () -> Unit = {},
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

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val arcExtra = (MODERN_ARC_RADIUS_FRACTION - 1f) / 2f
        val panelWidth = minOf(maxWidth * MODERN_PANEL_MAX_WIDTH_FRACTION, maxHeight / (MODERN_PANEL_HEIGHT_RATIO + arcExtra))
        val panelHeight = panelWidth * MODERN_PANEL_HEIGHT_RATIO
        Box(Modifier.size(panelWidth * MODERN_GROUP_WIDTH_FRACTION, panelHeight + panelWidth * arcExtra)) {
            Canvas(Modifier.fillMaxSize()) {
                val panelRadius = panelWidth.toPx() / 2f
                val center = Offset(size.width / 2f, panelHeight.toPx() - panelRadius)
                val radius = panelRadius * MODERN_ARC_RADIUS_FRACTION
                drawArc(
                    color = contentColor.copy(alpha = 0.85f),
                    startAngle = -6f,
                    sweepAngle = 192f,
                    useCenter = false,
                    topLeft = center - Offset(radius, radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .size(panelWidth, panelHeight)
                    .clip(ModernPanelShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(contentColor.copy(alpha = 0.05f), contentColor.copy(alpha = 0.24f)),
                        ),
                    ),
            ) {
                if (fill < 1f) {
                    val discDiameter = panelWidth * MODERN_DISC_WIDTH_FRACTION
                    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - fill }) {
                        val radius = discDiameter.toPx() / 2f
                        val center = Offset(size.width / 2f, size.height - size.width / 2f)
                        drawCircle(Color.Black.copy(alpha = 0.24f), radius, center + Offset(0f, 5.dp.toPx()))
                    }
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = (panelWidth - discDiameter) / 2f)
                            .size(discDiameter)
                            .graphicsLayer {
                                val scale = 1f - 0.08f * fill
                                scaleX = scale
                                scaleY = scale
                                alpha = 1f - fill
                                rotationZ = angle.floatValue
                            }.clip(CircleShape),
                    ) {
                        artwork()
                        Canvas(Modifier.fillMaxSize()) { drawDiscDetails() }
                    }
                }
                if (fill > 0f) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = fill }) {
                        artwork()
                        overlay()
                    }
                }
            }
        }
    }
}

/** Fine grooves, a bright rim, the silver hub and the spindle hole on top of the artwork disc. */
private fun DrawScope.drawDiscDetails() {
    val radius = size.minDimension / 2f
    listOf(0.94f, 0.88f, 0.82f, 0.76f, 0.70f, 0.64f, 0.58f).forEach { scale ->
        drawCircle(Color.Black.copy(alpha = 0.09f), radius * scale, style = Stroke(radius * 0.006f))
    }
    drawCircle(Color.White.copy(alpha = 0.32f), radius * 0.99f, style = Stroke(radius * 0.02f))
    drawCircle(Color.White.copy(alpha = 0.30f), radius * 0.30f)
    drawCircle(Color.White.copy(alpha = 0.55f), radius * 0.30f, style = Stroke(radius * 0.012f))
    drawCircle(Color.Black.copy(alpha = 0.50f), radius * 0.17f)
    drawCircle(Color.White.copy(alpha = 0.70f), radius * 0.17f, style = Stroke(radius * 0.014f))
}
