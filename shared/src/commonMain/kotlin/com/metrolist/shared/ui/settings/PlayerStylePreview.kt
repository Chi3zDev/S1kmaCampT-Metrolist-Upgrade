/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.player_type_carousel
import com.metrolist.shared.generated.resources.player_type_classic
import com.metrolist.shared.generated.resources.player_type_glass_card
import com.metrolist.shared.generated.resources.player_type_modern
import com.metrolist.shared.generated.resources.player_type_vinyl
import com.metrolist.shared.generated.resources.player_type_vintage
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.glassCardColor
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private fun PlayerType.label(): StringResource =
    when (this) {
        PlayerType.MODERN -> Res.string.player_type_modern
        PlayerType.VINTAGE -> Res.string.player_type_vintage
        PlayerType.CLASSIC -> Res.string.player_type_classic
        PlayerType.VINYL -> Res.string.player_type_vinyl
        PlayerType.GLASS_CARD -> Res.string.player_type_glass_card
        PlayerType.CAROUSEL -> Res.string.player_type_carousel
    }

/**
 * A miniature of the player layout the user picked, drawn from the current theme colors. It is a schematic of the layout, not a
 * screenshot, and it cross-fades when the player type changes.
 */
@Composable
fun PlayerStylePreview(modifier: Modifier = Modifier) {
    val type = Settings.shared.playerType
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(IosGroupRadius))
                .background(glassCardColor(scheme.surfaceContainer))
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(targetState = type, label = "playerStylePreview") { shown ->
                PlayerPhoneMock(shown, scheme.primary, scheme.onSurface, scheme.surface)
            }
        }
        Text(
            stringResource(type.label()),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlayerPhoneMock(
    type: PlayerType,
    accent: Color,
    ink: Color,
    surface: Color,
) {
    Box(
        Modifier
            .size(width = 150.dp, height = 300.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(surface)
            .border(1.5.dp, ink.copy(alpha = 0.25f), RoundedCornerShape(22.dp)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.38f), surface)))
            statusBar(ink)
            when (type) {
                PlayerType.MODERN -> drawModern(accent, ink)
                PlayerType.VINTAGE -> drawVintage(accent, ink)
                PlayerType.CLASSIC -> drawClassic(accent, ink)
                PlayerType.VINYL -> drawVinyl(accent, ink)
                PlayerType.GLASS_CARD -> drawGlassCard(accent, ink)
                PlayerType.CAROUSEL -> drawCarousel(accent, ink)
            }
        }
    }
}

private val MockArtDark = Color(0xFF1B1B2F)

/** Album art stand-in: a gradient with a sun and two hills, so it reads as a cover and not as a plain box. */
private fun DrawScope.art(
    topLeft: Offset,
    side: Float,
    radius: Float,
    accent: Color,
    alpha: Float = 1f,
) {
    val shape = CornerRadius(radius)
    drawRoundRect(
        Brush.linearGradient(
            listOf(accent.copy(alpha = alpha), MockArtDark.copy(alpha = alpha)),
            start = topLeft,
            end = Offset(topLeft.x + side, topLeft.y + side),
        ),
        topLeft,
        Size(side, side),
        shape,
    )
    drawCircle(Color.White.copy(alpha = 0.55f * alpha), side * 0.12f, Offset(topLeft.x + side * 0.7f, topLeft.y + side * 0.3f))
    val hills =
        Path().apply {
            moveTo(topLeft.x, topLeft.y + side * 0.8f)
            quadraticTo(topLeft.x + side * 0.3f, topLeft.y + side * 0.5f, topLeft.x + side * 0.6f, topLeft.y + side * 0.78f)
            quadraticTo(topLeft.x + side * 0.8f, topLeft.y + side * 0.66f, topLeft.x + side, topLeft.y + side * 0.74f)
            lineTo(topLeft.x + side, topLeft.y + side - radius)
            quadraticTo(topLeft.x + side, topLeft.y + side, topLeft.x + side - radius, topLeft.y + side)
            lineTo(topLeft.x + radius, topLeft.y + side)
            quadraticTo(topLeft.x, topLeft.y + side, topLeft.x, topLeft.y + side - radius)
            close()
        }
    drawPath(hills, Color.Black.copy(alpha = 0.35f * alpha))
}

private fun DrawScope.statusBar(ink: Color) {
    val y = 9.dp.toPx()
    drawRoundRect(ink.copy(alpha = 0.55f), Offset(size.width * 0.1f, y), Size(16.dp.toPx(), 4.dp.toPx()), CornerRadius(2.dp.toPx()))
    drawRoundRect(ink.copy(alpha = 0.55f), Offset(size.width * 0.9f - 20.dp.toPx(), y), Size(20.dp.toPx(), 4.dp.toPx()), CornerRadius(2.dp.toPx()))
}

/** The close chevron and the more button the player shows above the artwork. */
private fun DrawScope.topBar(
    y: Float,
    ink: Color,
) {
    val chevron =
        Path().apply {
            moveTo(size.width * 0.1f, y)
            lineTo(size.width * 0.1f + 7.dp.toPx(), y + 5.dp.toPx())
            lineTo(size.width * 0.1f + 14.dp.toPx(), y)
        }
    drawPath(chevron, ink.copy(alpha = 0.8f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    for (i in 0..2) drawCircle(ink.copy(alpha = 0.8f), 1.6.dp.toPx(), Offset(size.width * 0.9f - 4.dp.toPx() + i * 4.dp.toPx(), y + 2.dp.toPx()))
}

private fun DrawScope.titleLines(
    y: Float,
    ink: Color,
    centered: Boolean,
) {
    val x = if (centered) size.width * 0.25f else size.width * 0.1f
    drawRoundRect(ink.copy(alpha = 0.9f), Offset(x, y), Size(size.width * 0.5f, 7.dp.toPx()), CornerRadius(3.dp.toPx()))
    drawRoundRect(
        ink.copy(alpha = 0.4f),
        Offset(if (centered) size.width * 0.33f else x, y + 13.dp.toPx()),
        Size(size.width * 0.34f, 5.dp.toPx()),
        CornerRadius(3.dp.toPx()),
    )
}

private fun DrawScope.slider(
    y: Float,
    accent: Color,
    ink: Color,
    withTimes: Boolean = true,
) {
    val left = size.width * 0.1f
    val width = size.width * 0.8f
    val h = 4.dp.toPx()
    drawRoundRect(ink.copy(alpha = 0.2f), Offset(left, y), Size(width, h), CornerRadius(h))
    drawRoundRect(accent, Offset(left, y), Size(width * 0.4f, h), CornerRadius(h))
    drawCircle(accent, 4.5.dp.toPx(), Offset(left + width * 0.4f, y + h / 2))
    if (withTimes) {
        val label = Size(14.dp.toPx(), 3.dp.toPx())
        drawRoundRect(ink.copy(alpha = 0.4f), Offset(left, y + 10.dp.toPx()), label, CornerRadius(2.dp.toPx()))
        drawRoundRect(ink.copy(alpha = 0.4f), Offset(left + width - label.width, y + 10.dp.toPx()), label, CornerRadius(2.dp.toPx()))
    }
}

private fun DrawScope.skip(
    center: Offset,
    half: Float,
    color: Color,
    forward: Boolean,
) {
    val dir = if (forward) 1f else -1f
    val triangle =
        Path().apply {
            moveTo(center.x - dir * half * 0.6f, center.y - half)
            lineTo(center.x + dir * half * 0.6f, center.y)
            lineTo(center.x - dir * half * 0.6f, center.y + half)
            close()
        }
    drawPath(triangle, color)
    drawRect(color, Offset(center.x + dir * half * 0.6f - 1.2.dp.toPx(), center.y - half), Size(2.4.dp.toPx(), half * 2f))
}

private fun DrawScope.pauseGlyph(
    center: Offset,
    half: Float,
    color: Color,
) {
    val bar = half * 0.55f
    drawRoundRect(color, Offset(center.x - half * 0.8f, center.y - half), Size(bar, half * 2f), CornerRadius(1.5.dp.toPx()))
    drawRoundRect(color, Offset(center.x + half * 0.8f - bar, center.y - half), Size(bar, half * 2f), CornerRadius(1.5.dp.toPx()))
}

private fun DrawScope.dots(
    center: Offset,
    color: Color,
    count: Int = 1,
) {
    for (i in 0 until count) drawCircle(color, 3.dp.toPx(), Offset(center.x + i * 8.dp.toPx(), center.y))
}

/** Shuffle, previous, play, next and repeat, as the minimal transport of the Modern, Carousel and Vinyl players. */
private fun DrawScope.minimalTransport(
    y: Float,
    accent: Color,
    ink: Color,
) {
    val cx = size.width / 2
    val step = size.width * 0.19f
    dots(Offset(cx - step * 2f, y), ink.copy(alpha = 0.5f))
    skip(Offset(cx - step, y), 6.dp.toPx(), ink.copy(alpha = 0.9f), forward = false)
    drawCircle(accent, 17.dp.toPx(), Offset(cx, y))
    pauseGlyph(Offset(cx, y), 6.dp.toPx(), Color.White)
    skip(Offset(cx + step, y), 6.dp.toPx(), ink.copy(alpha = 0.9f), forward = true)
    dots(Offset(cx + step * 2f, y), ink.copy(alpha = 0.5f))
}

/** Queue, sleep timer, lyrics, like, share and more along the bottom edge. */
private fun DrawScope.bottomActions(
    y: Float,
    ink: Color,
) {
    val count = 6
    for (i in 0 until count) {
        val x = size.width * (0.12f + 0.76f * i / (count - 1))
        drawRoundRect(ink.copy(alpha = if (i == 3) 0.9f else 0.5f), Offset(x - 5.dp.toPx(), y - 5.dp.toPx()), Size(10.dp.toPx(), 10.dp.toPx()), CornerRadius(3.dp.toPx()))
    }
}

private fun DrawScope.drawModern(
    accent: Color,
    ink: Color,
) {
    topBar(size.height * 0.085f, ink)
    val side = size.width * 0.8f
    val top = size.height * 0.15f
    // The artwork sits in a soft shadow, the way the Modern player lifts it off the page.
    drawRoundRect(Color.Black.copy(alpha = 0.12f), Offset((size.width - side) / 2, top + 4.dp.toPx()), Size(side, side), CornerRadius(22.dp.toPx()))
    art(Offset((size.width - side) / 2, top), side, 22.dp.toPx(), accent)
    titleLines(top + side + 14.dp.toPx(), ink, centered = false)
    slider(size.height * 0.74f, accent, ink)
    minimalTransport(size.height * 0.85f, accent, ink)
    bottomActions(size.height * 0.94f, ink)
}

private fun DrawScope.drawVintage(
    accent: Color,
    ink: Color,
) {
    topBar(size.height * 0.085f, ink)
    val side = size.width * 0.66f
    val top = size.height * 0.15f
    // A framed picture: the Vintage player keeps its artwork small and square-cornered.
    drawRoundRect(ink.copy(alpha = 0.18f), Offset((size.width - side) / 2 - 4.dp.toPx(), top - 4.dp.toPx()), Size(side + 8.dp.toPx(), side + 8.dp.toPx()), CornerRadius(6.dp.toPx()))
    art(Offset((size.width - side) / 2, top), side, 4.dp.toPx(), accent)
    titleLines(top + side + 18.dp.toPx(), ink, centered = false)
    slider(size.height * 0.72f, accent, ink)
    val y = size.height * 0.85f
    val cx = size.width / 2
    val big = 17.dp.toPx()
    for (dx in listOf(-size.width * 0.28f, 0f, size.width * 0.28f)) {
        drawRoundRect(accent.copy(alpha = if (dx == 0f) 1f else 0.7f), Offset(cx + dx - big, y - big), Size(big * 2, big * 2), CornerRadius(8.dp.toPx()))
    }
    skip(Offset(cx - size.width * 0.28f, y), 5.dp.toPx(), Color.White, forward = false)
    pauseGlyph(Offset(cx, y), 6.dp.toPx(), Color.White)
    skip(Offset(cx + size.width * 0.28f, y), 5.dp.toPx(), Color.White, forward = true)
    bottomActions(size.height * 0.95f, ink)
}

private fun DrawScope.drawClassic(
    accent: Color,
    ink: Color,
) {
    // The artwork fills the top and fades into the page; the song and controls sit on the colour it leaves.
    art(Offset(0f, 0f), size.width, 0f, accent)
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.95f)), startY = size.height * 0.25f, endY = size.height * 0.62f),
        size = Size(size.width, size.height * 0.62f),
    )
    drawRect(accent.copy(alpha = 0.95f), Offset(0f, size.height * 0.62f), Size(size.width, size.height * 0.38f))
    topBar(size.height * 0.085f, Color.White)
    titleLines(size.height * 0.56f, Color.White, centered = false)
    slider(size.height * 0.72f, Color.White, Color.White)
    val y = size.height * 0.86f
    val cx = size.width / 2
    dots(Offset(size.width * 0.14f, y), Color.White.copy(alpha = 0.6f))
    skip(Offset(cx - size.width * 0.2f, y), 6.dp.toPx(), Color.White, forward = false)
    drawRoundRect(Color.White, Offset(cx - 17.dp.toPx(), y - 17.dp.toPx()), Size(34.dp.toPx(), 34.dp.toPx()), CornerRadius(13.dp.toPx()))
    pauseGlyph(Offset(cx, y), 6.dp.toPx(), accent)
    skip(Offset(cx + size.width * 0.2f, y), 6.dp.toPx(), Color.White, forward = true)
    drawCircle(Color.White.copy(alpha = 0.6f), 3.dp.toPx(), Offset(size.width * 0.86f, y))
}

private fun DrawScope.drawVinyl(
    accent: Color,
    ink: Color,
) {
    topBar(size.height * 0.085f, ink)
    val center = Offset(size.width * 0.46f, size.height * 0.33f)
    val radius = size.width * 0.38f
    drawCircle(Color(0xFF151515), radius, center)
    for (i in 1..5) {
        drawCircle(Color.White.copy(alpha = 0.09f), radius * (1f - i * 0.13f), center, style = Stroke(0.8.dp.toPx()))
    }
    drawCircle(accent, radius * 0.34f, center)
    drawCircle(Color(0xFF151515), radius * 0.07f, center)
    // The tonearm rests on the record from the top right corner.
    drawCircle(ink.copy(alpha = 0.7f), 5.dp.toPx(), Offset(size.width * 0.9f, size.height * 0.11f))
    drawLine(
        ink.copy(alpha = 0.7f),
        Offset(size.width * 0.9f, size.height * 0.11f),
        Offset(size.width * 0.7f, size.height * 0.36f),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round,
    )
    titleLines(size.height * 0.6f, ink, centered = true)
    slider(size.height * 0.74f, accent, ink)
    minimalTransport(size.height * 0.85f, accent, ink)
    bottomActions(size.height * 0.94f, ink)
}

private fun DrawScope.drawGlassCard(
    accent: Color,
    ink: Color,
) {
    // Colour blobs behind a frosted card, the way the iOS style shows the artwork through its glass.
    drawCircle(accent.copy(alpha = 0.6f), size.width * 0.38f, Offset(size.width * 0.28f, size.height * 0.2f))
    drawCircle(accent.copy(alpha = 0.35f), size.width * 0.32f, Offset(size.width * 0.8f, size.height * 0.34f))
    val side = size.width * 0.5f
    art(Offset((size.width - side) / 2, size.height * 0.1f), side, 14.dp.toPx(), accent)
    val top = size.height * 0.4f
    val card = Size(size.width * 0.88f, size.height * 0.55f)
    drawRoundRect(ink.copy(alpha = 0.14f), Offset(size.width * 0.06f, top), card, CornerRadius(22.dp.toPx()))
    drawRoundRect(ink.copy(alpha = 0.32f), Offset(size.width * 0.06f, top), card, CornerRadius(22.dp.toPx()), style = Stroke(1.dp.toPx()))
    titleLines(top + 14.dp.toPx(), ink, centered = false)
    dots(Offset(size.width * 0.82f, top + 20.dp.toPx()), ink.copy(alpha = 0.7f), count = 1)
    slider(top + 46.dp.toPx(), ink, ink)
    val y = top + 86.dp.toPx()
    val cx = size.width / 2
    skip(Offset(cx - size.width * 0.22f, y), 7.dp.toPx(), ink, forward = false)
    pauseGlyph(Offset(cx, y), 9.dp.toPx(), ink)
    skip(Offset(cx + size.width * 0.22f, y), 7.dp.toPx(), ink, forward = true)
    // The volume bar with a speaker at each end.
    val volumeY = y + 28.dp.toPx()
    drawCircle(ink.copy(alpha = 0.5f), 2.5.dp.toPx(), Offset(size.width * 0.14f, volumeY))
    drawRoundRect(ink.copy(alpha = 0.25f), Offset(size.width * 0.22f, volumeY - 2.dp.toPx()), Size(size.width * 0.56f, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
    drawRoundRect(ink.copy(alpha = 0.8f), Offset(size.width * 0.22f, volumeY - 2.dp.toPx()), Size(size.width * 0.3f, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
    drawCircle(ink.copy(alpha = 0.5f), 4.dp.toPx(), Offset(size.width * 0.86f, volumeY))
}

private fun DrawScope.drawCarousel(
    accent: Color,
    ink: Color,
) {
    topBar(size.height * 0.085f, ink)
    val side = size.width * 0.56f
    val top = size.height * 0.16f
    val small = side * 0.78f
    art(Offset(-small * 0.45f, top + (side - small) / 2), small, 14.dp.toPx(), accent, alpha = 0.55f)
    art(Offset(size.width - small * 0.55f, top + (side - small) / 2), small, 14.dp.toPx(), accent, alpha = 0.55f)
    art(Offset((size.width - side) / 2, top), side, 18.dp.toPx(), accent)
    titleLines(top + side + 16.dp.toPx(), ink, centered = true)
    slider(size.height * 0.74f, accent, ink)
    minimalTransport(size.height * 0.85f, accent, ink)
    bottomActions(size.height * 0.94f, ink)
}
