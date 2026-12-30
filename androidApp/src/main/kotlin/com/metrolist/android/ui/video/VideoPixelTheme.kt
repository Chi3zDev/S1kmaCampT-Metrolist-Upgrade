/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.video

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.recap.RecapDisplayFont

/** The video pages keep their own arcade-television look, independent of the app theme. */
internal val VideoBackground = Color(0xFF0E0B18)
internal val VideoSurfaceColor = Color(0xFF1A1530)
internal val VideoBorderColor = Color(0xFF3B3260)
internal val VideoText = Color(0xFFF6F3FF)
internal val VideoTextDim = Color(0xFFA9A1CC)
internal val VideoYellow = Color(0xFFFFCB3D)
internal val VideoCyan = Color(0xFF4DE8E0)
internal val VideoRed = Color(0xFFFF4D6D)
internal val VideoInk = Color(0xFF17102A)

internal val VideoDisplayFont: FontFamily = RecapDisplayFont

private val VideoColorScheme =
    darkColorScheme(
        primary = VideoYellow,
        onPrimary = VideoInk,
        primaryContainer = VideoYellow,
        onPrimaryContainer = VideoInk,
        secondary = VideoCyan,
        onSecondary = VideoInk,
        secondaryContainer = VideoBorderColor,
        onSecondaryContainer = VideoText,
        background = VideoBackground,
        onBackground = VideoText,
        surface = VideoBackground,
        onSurface = VideoText,
        surfaceVariant = VideoSurfaceColor,
        onSurfaceVariant = VideoTextDim,
        surfaceContainerLow = VideoSurfaceColor,
        surfaceContainer = VideoSurfaceColor,
        surfaceContainerHigh = VideoSurfaceColor,
        surfaceContainerHighest = VideoBorderColor,
        outline = VideoBorderColor,
        outlineVariant = VideoBorderColor,
        error = VideoRed,
        onError = VideoInk,
    )

@Composable
internal fun VideoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = VideoColorScheme) {
        CompositionLocalProvider(LocalContentColor provides VideoText, content = content)
    }
}

/** Corners cut in two square steps, like a sprite. */
internal class PixelShape(
    private val step: Dp = 3.dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val s = with(density) { step.toPx() }.coerceAtMost(size.minDimension / 4f)
        val width = size.width
        val height = size.height
        val path =
            Path().apply {
                moveTo(2 * s, 0f)
                lineTo(width - 2 * s, 0f)
                lineTo(width - 2 * s, s)
                lineTo(width - s, s)
                lineTo(width - s, 2 * s)
                lineTo(width, 2 * s)
                lineTo(width, height - 2 * s)
                lineTo(width - s, height - 2 * s)
                lineTo(width - s, height - s)
                lineTo(width - 2 * s, height - s)
                lineTo(width - 2 * s, height)
                lineTo(2 * s, height)
                lineTo(2 * s, height - s)
                lineTo(s, height - s)
                lineTo(s, height - 2 * s)
                lineTo(0f, height - 2 * s)
                lineTo(0f, 2 * s)
                lineTo(s, 2 * s)
                lineTo(s, s)
                lineTo(2 * s, s)
                close()
            }
        return Outline.Generic(path)
    }
}

/** A static dotted grid behind the video pages. */
internal fun Modifier.videoBackdrop(): Modifier =
    background(VideoBackground).drawBehind {
        val spacing = 22.dp.toPx()
        val dot = Size(2.dp.toPx(), 2.dp.toPx())
        val color = VideoBorderColor.copy(alpha = 0.45f)
        var y = spacing / 2
        while (y < size.height) {
            var x = spacing / 2
            while (x < size.width) {
                drawRect(color, Offset(x, y), dot)
                x += spacing
            }
            y += spacing
        }
    }

/** A bordered block with a hard drop shadow. */
internal fun Modifier.pixelPanel(
    fill: Color = VideoSurfaceColor,
    border: Color = VideoBorderColor,
    shadow: Color = Color.Black.copy(alpha = 0.55f),
): Modifier {
    val shape = PixelShape()
    return drawBehind {
        val outline = shape.createOutline(size, layoutDirection, this)
        translate(4.dp.toPx(), 4.dp.toPx()) { drawOutline(outline, shadow) }
    }.clip(shape)
        .background(fill)
        .border(2.dp, border, shape)
}

@Composable
internal fun PixelButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fill: Color = VideoSurfaceColor,
    contentColor: Color = VideoText,
    border: Color = VideoBorderColor,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.45f)
            .pixelPanel(fill = fill, border = border)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) { content() }
    }
}

@Composable
internal fun PixelTag(
    text: String,
    modifier: Modifier = Modifier,
    fill: Color = VideoRed,
    contentColor: Color = VideoInk,
) {
    Text(
        text,
        fontFamily = VideoDisplayFont,
        fontSize = 11.sp,
        color = contentColor,
        maxLines = 1,
        modifier = modifier.background(fill, PixelShape(2.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

private val TelevisionPixels =
    listOf(
        "..#......#..",
        "...#....#...",
        "....#..#....",
        "############",
        "#..........#",
        "#...o......#",
        "#...ooo....#",
        "#...ooooo..#",
        "#...ooo....#",
        "#...o......#",
        "############",
        "..##....##..",
    )

/** A television with a play mark on its screen, drawn from square pixels. */
@Composable
internal fun PixelTelevision(
    modifier: Modifier = Modifier,
    body: Color = VideoCyan,
    mark: Color = VideoYellow,
) {
    Canvas(modifier.aspectRatio(1f)) {
        val cell = size.width / TelevisionPixels.size
        TelevisionPixels.forEachIndexed { row, line ->
            line.forEachIndexed { column, pixel ->
                if (pixel != '.') {
                    drawRect(if (pixel == 'o') mark else body, Offset(column * cell, row * cell), Size(cell + 0.5f, cell + 0.5f))
                }
            }
        }
    }
}
