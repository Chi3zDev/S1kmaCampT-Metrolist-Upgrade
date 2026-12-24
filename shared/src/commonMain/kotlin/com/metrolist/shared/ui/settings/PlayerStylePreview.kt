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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.player_type_carousel
import com.metrolist.shared.generated.resources.player_type_classic
import com.metrolist.shared.generated.resources.player_type_glass_card
import com.metrolist.shared.generated.resources.player_type_modern
import com.metrolist.shared.generated.resources.player_type_vintage
import com.metrolist.shared.generated.resources.player_type_vinyl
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
            .size(width = 150.dp, height = 336.dp)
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
                PlayerType.CLASSIC -> drawClassic(accent, ink, surface)
                PlayerType.VINYL -> drawVinyl(accent, ink)
                PlayerType.GLASS_CARD -> drawIosStyle(accent, ink)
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

// The mock is laid out on the 720 by 1612 pixel screenshot of the real player, so every position below is a screenshot pixel.
private fun DrawScope.u(v: Float) = v * size.width / 720f

private fun DrawScope.at(
    x: Float,
    y: Float,
) = Offset(u(x), u(y))

private fun DrawScope.bar(
    x1: Float,
    x2: Float,
    y: Float,
    height: Float,
    color: Color,
) = drawRoundRect(color, at(x1, y - height / 2f), Size(u(x2 - x1), u(height)), CornerRadius(u(height / 2f)))

private fun lighter(accent: Color) = lerp(accent, Color.White, 0.6f)

private fun DrawScope.glyphStroke(width: Float = 4.5f) = Stroke(u(width), cap = StrokeCap.Round)

private fun DrawScope.gChevron(
    o: Offset,
    s: Float,
    c: Color,
) {
    val path =
        Path().apply {
            moveTo(o.x - s, o.y - s * 0.45f)
            lineTo(o.x, o.y + s * 0.45f)
            lineTo(o.x + s, o.y - s * 0.45f)
        }
    drawPath(path, c, style = glyphStroke(6f))
}

private fun DrawScope.gCast(
    o: Offset,
    s: Float,
    c: Color,
) {
    drawRoundRect(c, Offset(o.x - s, o.y - s * 0.7f), Size(s * 2f, s * 1.5f), CornerRadius(u(5f)), style = glyphStroke())
    for (i in 1..2) {
        drawArc(c, 270f, 90f, false, Offset(o.x - s - s * i * 0.55f, o.y + s * 0.8f - s * i * 0.55f), Size(s * i * 1.1f, s * i * 1.1f), style = glyphStroke(4f))
    }
}

private fun DrawScope.gHeadphones(
    o: Offset,
    s: Float,
    c: Color,
) {
    drawArc(c, 180f, 180f, false, Offset(o.x - s, o.y - s), Size(s * 2f, s * 2f), style = glyphStroke(6f))
    drawRoundRect(c, Offset(o.x - s - u(4f), o.y), Size(u(10f), s * 0.9f), CornerRadius(u(4f)))
    drawRoundRect(c, Offset(o.x + s - u(6f), o.y), Size(u(10f), s * 0.9f), CornerRadius(u(4f)))
}

private fun DrawScope.gPlayBox(
    o: Offset,
    s: Float,
    c: Color,
) {
    drawRoundRect(c, Offset(o.x - s, o.y - s * 0.8f), Size(s * 2f, s * 1.6f), CornerRadius(u(6f)), style = glyphStroke())
    gTriangle(o, s * 0.55f, c)
}

private fun DrawScope.gTriangle(
    o: Offset,
    s: Float,
    c: Color,
) {
    val path =
        Path().apply {
            moveTo(o.x - s * 0.6f, o.y - s)
            lineTo(o.x + s * 0.8f, o.y)
            lineTo(o.x - s * 0.6f, o.y + s)
            close()
        }
    drawPath(path, c)
}

private fun DrawScope.gDouble(
    o: Offset,
    s: Float,
    c: Color,
    forward: Boolean,
) {
    val dir = if (forward) 1f else -1f
    for (k in listOf(-0.5f, 0.5f)) {
        val x = o.x + k * s * 1.1f
        val path =
            Path().apply {
                moveTo(x - dir * s * 0.5f, o.y - s * 0.8f)
                lineTo(x + dir * s * 0.5f, o.y)
                lineTo(x - dir * s * 0.5f, o.y + s * 0.8f)
                close()
            }
        drawPath(path, c)
    }
}

private fun DrawScope.gSkip(
    o: Offset,
    s: Float,
    c: Color,
    forward: Boolean,
) {
    val dir = if (forward) 1f else -1f
    val path =
        Path().apply {
            moveTo(o.x - dir * s * 0.55f, o.y - s)
            lineTo(o.x + dir * s * 0.7f, o.y)
            lineTo(o.x - dir * s * 0.55f, o.y + s)
            close()
        }
    drawPath(path, c)
    drawRoundRect(c, Offset(o.x + dir * s * 0.9f - u(5f), o.y - s), Size(u(10f), s * 2f), CornerRadius(u(3f)))
}

private fun DrawScope.gQueue(
    o: Offset,
    s: Float,
    c: Color,
) {
    for (i in 0..2) drawLine(c, Offset(o.x - s, o.y - s * 0.7f + i * s * 0.65f), Offset(o.x + s * (if (i == 2) 0.1f else 0.7f), o.y - s * 0.7f + i * s * 0.65f), u(4.5f), StrokeCap.Round)
    drawCircle(c, s * 0.28f, Offset(o.x + s * 0.5f, o.y + s * 0.65f))
    drawLine(c, Offset(o.x + s * 0.7f, o.y + s * 0.65f), Offset(o.x + s * 0.7f, o.y - s * 0.3f), u(4f))
}

private fun DrawScope.gMoon(
    o: Offset,
    s: Float,
    c: Color,
) {
    val moon =
        Path.combine(
            PathOperation.Difference,
            Path().apply { addOval(Rect(o, s)) },
            Path().apply { addOval(Rect(Offset(o.x + s * 0.55f, o.y - s * 0.45f), s * 0.85f)) },
        )
    drawPath(moon, c)
}

private fun DrawScope.gLyrics(
    o: Offset,
    s: Float,
    c: Color,
) {
    drawRoundRect(c, Offset(o.x - s, o.y - s * 0.9f), Size(s * 2f, s * 1.6f), CornerRadius(u(8f)))
    drawLine(Color.Black.copy(alpha = 0.55f), Offset(o.x - s * 0.55f, o.y - s * 0.35f), Offset(o.x + s * 0.5f, o.y - s * 0.35f), u(4f), StrokeCap.Round)
    drawLine(Color.Black.copy(alpha = 0.55f), Offset(o.x - s * 0.55f, o.y + s * 0.1f), Offset(o.x + s * 0.1f, o.y + s * 0.1f), u(4f), StrokeCap.Round)
}

private fun DrawScope.gHeart(
    o: Offset,
    s: Float,
    c: Color,
    filled: Boolean = false,
) {
    val path =
        Path().apply {
            moveTo(o.x, o.y + s * 0.9f)
            cubicTo(o.x - s * 1.6f, o.y - s * 0.2f, o.x - s * 0.7f, o.y - s * 1.3f, o.x, o.y - s * 0.4f)
            cubicTo(o.x + s * 0.7f, o.y - s * 1.3f, o.x + s * 1.6f, o.y - s * 0.2f, o.x, o.y + s * 0.9f)
            close()
        }
    if (filled) drawPath(path, c) else drawPath(path, c, style = glyphStroke())
}

private fun DrawScope.gShare(
    o: Offset,
    s: Float,
    c: Color,
) {
    val a = Offset(o.x + s * 0.8f, o.y - s * 0.8f)
    val b = Offset(o.x - s * 0.8f, o.y)
    val d = Offset(o.x + s * 0.8f, o.y + s * 0.8f)
    drawLine(c, a, b, u(4f))
    drawLine(c, b, d, u(4f))
    for (p in listOf(a, b, d)) drawCircle(c, s * 0.3f, p)
}

private fun DrawScope.gMore(
    o: Offset,
    s: Float,
    c: Color,
    horizontal: Boolean = false,
) {
    for (k in -1..1) drawCircle(c, u(5f), if (horizontal) Offset(o.x + k * s * 0.6f, o.y) else Offset(o.x, o.y + k * s * 0.6f))
}

private fun DrawScope.gRepeat(
    o: Offset,
    s: Float,
    c: Color,
) {
    drawRoundRect(c, Offset(o.x - s, o.y - s * 0.6f), Size(s * 2f, s * 1.2f), CornerRadius(u(12f)), style = glyphStroke())
}

private fun DrawScope.gShuffle(
    o: Offset,
    s: Float,
    c: Color,
) {
    drawLine(c, Offset(o.x - s, o.y - s * 0.6f), Offset(o.x + s, o.y + s * 0.6f), u(4.5f), StrokeCap.Round)
    drawLine(c, Offset(o.x - s, o.y + s * 0.6f), Offset(o.x + s, o.y - s * 0.6f), u(4.5f), StrokeCap.Round)
}

private fun DrawScope.gSpeaker(
    o: Offset,
    s: Float,
    c: Color,
    waves: Boolean,
) {
    val body =
        Path().apply {
            moveTo(o.x - s, o.y - s * 0.35f)
            lineTo(o.x - s * 0.4f, o.y - s * 0.35f)
            lineTo(o.x + s * 0.2f, o.y - s * 0.9f)
            lineTo(o.x + s * 0.2f, o.y + s * 0.9f)
            lineTo(o.x - s * 0.4f, o.y + s * 0.35f)
            lineTo(o.x - s, o.y + s * 0.35f)
            close()
        }
    drawPath(body, c)
    if (waves) {
        for (i in 1..2) drawArc(c, -45f, 90f, false, Offset(o.x + s * 0.2f - s * 0.3f * i, o.y - s * 0.4f * i), Size(s * 0.6f * i, s * 0.8f * i), style = glyphStroke(4f))
    }
}

private enum class MockSwitcher { TEXT, TONAL, WHITE }

/** The close button, the song/video switch and the cast button above the artwork. */
private fun DrawScope.topRow(
    kind: MockSwitcher,
    accent: Color,
    ink: Color,
    surface: Color,
) {
    val fill = ink.copy(alpha = 0.14f)
    for ((x, glyph) in listOf(90f to 0, 630f to 1)) {
        drawCircle(fill, u(44f), at(x, 127f))
        drawCircle(ink.copy(alpha = 0.22f), u(44f), at(x, 127f), style = Stroke(u(1.5f)))
        if (glyph == 0) gChevron(at(x, 127f), u(14f), ink) else gCast(at(x, 127f), u(17f), ink)
    }
    when (kind) {
        MockSwitcher.TEXT -> {
            drawRoundRect(ink.copy(alpha = 0.4f), at(242f, 91f), Size(u(236f), u(73f)), CornerRadius(u(36f)), style = Stroke(u(2f)))
            bar(265f, 325f, 127f, 18f, ink.copy(alpha = 0.95f))
            drawLine(ink.copy(alpha = 0.4f), at(355f, 112f), at(355f, 142f), u(2f))
            bar(385f, 455f, 127f, 18f, ink.copy(alpha = 0.4f))
        }
        MockSwitcher.TONAL -> {
            drawRoundRect(ink.copy(alpha = 0.22f), at(268f, 82f), Size(u(184f), u(90f)), CornerRadius(u(45f)))
            drawRoundRect(lighter(accent), at(268f, 82f), Size(u(90f), u(90f)), CornerRadius(u(45f)))
            gHeadphones(at(313f, 130f), u(17f), lerp(accent, Color.Black, 0.65f))
            gPlayBox(at(406f, 127f), u(17f), ink)
        }
        MockSwitcher.WHITE -> {
            drawRoundRect(ink.copy(alpha = 0.16f), at(270f, 82f), Size(u(179f), u(90f)), CornerRadius(u(45f)))
            drawCircle(ink, u(45f), at(315f, 127f))
            gHeadphones(at(315f, 130f), u(17f), surface)
            gPlayBox(at(405f, 127f), u(17f), ink)
        }
    }
}

private fun DrawScope.seekRow(
    y: Float,
    accent: Color,
    ink: Color,
) {
    bar(45f, 673f, y, 7f, ink.copy(alpha = 0.25f))
    bar(45f, 62f, y, 7f, lighter(accent))
    bar(53f, 95f, y + 64f, 14f, ink.copy(alpha = 0.55f))
    bar(623f, 665f, y + 64f, 14f, ink.copy(alpha = 0.55f))
}

private fun DrawScope.coverArt(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    radius: Float,
    accent: Color,
) = art(at(left, top), u(right - left), u(radius), accent)

private fun DrawScope.bottomIcons(
    y: Float,
    ink: Color,
    kinds: List<Int>,
) {
    val xs = listOf(72f, 189f, 303f, 418f, 534f, 648f)
    val dim = ink.copy(alpha = 0.7f)
    kinds.forEachIndexed { index, kind ->
        val o = at(xs[index], y)
        val s = u(19f)
        when (kind) {
            0 -> gQueue(o, s, dim)
            1 -> gMoon(o, s, dim)
            2 -> gLyrics(o, s, dim)
            3 -> gHeart(o, s, dim)
            4 -> gShare(o, s, dim)
            5 -> gMore(o, s, dim)
            6 -> gShuffle(o, s, dim)
            else -> gRepeat(o, s, dim)
        }
    }
}

/** Modern: the artwork is a disc that sits in a rounded tray with a ring under it. */
private fun DrawScope.drawModern(
    accent: Color,
    ink: Color,
) {
    topRow(MockSwitcher.TEXT, accent, ink, Color.Black)
    drawRoundRect(
        Brush.verticalGradient(listOf(ink.copy(alpha = 0.03f), ink.copy(alpha = 0.3f)), startY = u(203f), endY = u(948f)),
        at(159f, 203f),
        Size(u(403f), u(745f)),
        CornerRadius(u(90f)),
    )
    drawArc(ink.copy(alpha = 0.9f), 0f, 180f, false, at(118f, 506f), Size(u(484f), u(484f)), style = Stroke(u(3f)))
    drawCircle(Color.Black.copy(alpha = 0.25f), u(165f), at(360f, 760f))
    drawCircle(
        Brush.radialGradient(listOf(lighter(accent), accent, MockArtDark), at(330f, 700f), u(190f)),
        u(165f),
        at(360f, 748f),
    )
    drawCircle(ink.copy(alpha = 0.35f), u(52f), at(360f, 748f))
    drawCircle(MockArtDark, u(30f), at(360f, 748f))
    bar(177f, 543f, 1077f, 30f, ink.copy(alpha = 0.95f))
    bar(317f, 401f, 1134f, 20f, ink.copy(alpha = 0.55f))
    seekRow(1220f, accent, ink)
    gShuffle(at(114f, 1372f), u(17f), ink.copy(alpha = 0.6f))
    gDouble(at(229f, 1372f), u(26f), ink, forward = false)
    gTriangle(at(360f, 1372f), u(33f), ink)
    gDouble(at(492f, 1372f), u(26f), ink, forward = true)
    gRepeat(at(607f, 1372f), u(17f), ink.copy(alpha = 0.6f))
    bottomIcons(1550f, ink, listOf(0, 1, 2, 3, 4, 5))
}

/** Vintage: a square cover, the share and like buttons joined in one pill, plain transport and joined bottom buttons. */
private fun DrawScope.drawVintage(
    accent: Color,
    ink: Color,
) {
    topRow(MockSwitcher.TONAL, accent, ink, Color.Black)
    coverArt(45f, 270f, 675f, 900f, 28f, accent)
    bar(45f, 411f, 1053f, 30f, ink.copy(alpha = 0.95f))
    bar(45f, 130f, 1110f, 20f, ink.copy(alpha = 0.55f))
    val joined = ink.copy(alpha = 0.2f)
    drawRoundRect(joined, at(492f, 1037f), Size(u(89f), u(73f)), CornerRadius(u(36f)))
    drawRoundRect(joined, at(585f, 1037f), Size(u(90f), u(73f)), CornerRadius(u(36f)))
    gShare(at(536f, 1073f), u(15f), ink)
    gHeart(at(630f, 1073f), u(14f), ink)
    seekRow(1195f, accent, ink)
    gSkip(at(163f, 1360f), u(28f), ink, forward = false)
    gTriangle(at(363f, 1360f), u(32f), ink)
    gSkip(at(557f, 1360f), u(28f), ink, forward = true)
    var left = 32f
    val cell = 93f
    val icons = listOf(0, 1, 6, 2, 7)
    icons.forEachIndexed { index, kind ->
        drawRoundRect(joined, at(left, 1509f), Size(u(cell), u(94f)), CornerRadius(u(26f)))
        val o = at(left + cell / 2f, 1556f)
        when (kind) {
            0 -> gQueue(o, u(19f), ink)
            1 -> gMoon(o, u(19f), ink)
            6 -> gShuffle(o, u(19f), ink)
            2 -> gLyrics(o, u(19f), ink)
            else -> gRepeat(o, u(19f), ink)
        }
        left += cell + 4f
    }
    drawCircle(joined, u(45f), at(645f, 1553f))
    gMore(at(645f, 1553f), u(19f), ink)
}

/** Classic: round white share and more buttons, a big white play button and the queue, sleep timer and lyrics as labelled buttons. */
private fun DrawScope.drawClassic(
    accent: Color,
    ink: Color,
    surface: Color,
) {
    topRow(MockSwitcher.WHITE, accent, ink, surface)
    coverArt(45f, 270f, 675f, 900f, 28f, accent)
    bar(45f, 411f, 1053f, 30f, ink.copy(alpha = 0.95f))
    bar(45f, 130f, 1110f, 20f, ink.copy(alpha = 0.55f))
    drawCircle(ink, u(37f), at(539f, 1073f))
    gShare(at(539f, 1073f), u(15f), surface)
    drawCircle(ink, u(37f), at(637f, 1073f))
    gMore(at(637f, 1073f), u(19f), surface, horizontal = true)
    seekRow(1195f, accent, ink)
    gRepeat(at(102f, 1360f), u(17f), ink.copy(alpha = 0.6f))
    gSkip(at(216f, 1360f), u(20f), ink, forward = false)
    drawCircle(ink, u(72f), at(360f, 1360f))
    gTriangle(at(363f, 1360f), u(26f), surface)
    gSkip(at(504f, 1360f), u(20f), ink, forward = true)
    gHeart(at(618f, 1360f), u(19f), ink)
    gQueue(at(115f, 1532f), u(17f), ink)
    bar(145f, 230f, 1532f, 18f, ink.copy(alpha = 0.9f))
    gMoon(at(313f, 1532f), u(17f), ink)
    bar(342f, 467f, 1532f, 18f, ink.copy(alpha = 0.9f))
    gLyrics(at(550f, 1532f), u(17f), ink)
    bar(580f, 625f, 1532f, 18f, ink.copy(alpha = 0.9f))
}

/** Vinyl: a silver turntable with the record, the label showing the cover, and the tonearm in the top right corner. */
private fun DrawScope.drawVinyl(
    accent: Color,
    ink: Color,
) {
    topRow(MockSwitcher.TEXT, accent, ink, Color.Black)
    drawRoundRect(
        Brush.linearGradient(listOf(Color(0xFFDDE1E2), Color(0xFFA9AFB2)), at(57f, 291f), at(663f, 897f)),
        at(57f, 291f),
        Size(u(606f), u(606f)),
        CornerRadius(u(48f)),
    )
    drawCircle(Color(0xFFB9BEC0), u(272f), at(360f, 594f))
    drawCircle(Color(0xFF0E0E10), u(236f), at(360f, 594f))
    for (i in 1..4) drawCircle(Color.White.copy(alpha = 0.07f), u(236f - i * 24f), at(360f, 594f), style = Stroke(u(1.5f)))
    drawCircle(Brush.radialGradient(listOf(lighter(accent), accent, MockArtDark), at(330f, 560f), u(150f)), u(135f), at(360f, 594f))
    drawCircle(Color(0xFF3A3A3F), u(26f), at(112f, 346f), style = Stroke(u(5f)))
    drawCircle(Color(0xFF3A3A3F), u(7f), at(118f, 350f))
    drawCircle(Color(0xFF3A3A3F), u(9f), at(114f, 736f))
    drawRoundRect(Color(0xFF222226), at(104f, 758f), Size(u(20f), u(62f)), CornerRadius(u(10f)))
    drawRoundRect(Color(0xFF222226), at(591f, 750f), Size(u(32f), u(74f)), CornerRadius(u(12f)))
    drawRoundRect(Color(0xFFE6E8E9), at(597f, 775f), Size(u(20f), u(24f)), CornerRadius(u(5f)))
    drawCircle(Color(0xFFD5D8D9), u(52f), at(584f, 364f))
    drawCircle(Color(0xFF1C1C1F), u(34f), at(584f, 364f))
    drawCircle(Color(0xFFC9CDCF), u(17f), at(584f, 364f))
    drawLine(Color(0xFF8E9498), at(584f, 364f), at(620f, 690f), u(15f), StrokeCap.Round)
    drawRoundRect(Color(0xFF2B2D30), at(606f, 676f), Size(u(30f), u(42f)), CornerRadius(u(8f)))
    bar(45f, 447f, 1075f, 30f, ink.copy(alpha = 0.95f))
    bar(45f, 130f, 1133f, 20f, ink.copy(alpha = 0.55f))
    gShare(at(552f, 1096f), u(17f), ink)
    gHeart(at(634f, 1096f), u(16f), ink)
    seekRow(1220f, accent, ink)
    gRepeat(at(112f, 1372f), u(18f), ink.copy(alpha = 0.6f))
    gSkip(at(226f, 1372f), u(21f), ink, forward = false)
    drawCircle(ink, u(60f), at(360f, 1372f), style = Stroke(u(4.5f)))
    gTriangle(at(363f, 1372f), u(26f), ink)
    gSkip(at(494f, 1372f), u(21f), ink, forward = true)
    gShuffle(at(609f, 1372f), u(18f), ink.copy(alpha = 0.6f))
    bottomIcons(1550f, ink, listOf(0, 1, 2, 6, 7, 5))
}

/** iOS style: a wide cover, the queue name, large rewind and forward buttons, a volume bar and three plain buttons. */
private fun DrawScope.drawIosStyle(
    accent: Color,
    ink: Color,
) {
    topRow(MockSwitcher.TONAL, accent, ink, Color.Black)
    coverArt(46f, 195f, 674f, 822f, 28f, accent)
    bar(45f, 167f, 886f, 16f, ink.copy(alpha = 0.55f))
    bar(45f, 411f, 941f, 30f, ink.copy(alpha = 0.95f))
    bar(45f, 130f, 999f, 20f, ink.copy(alpha = 0.55f))
    drawCircle(ink.copy(alpha = 0.22f), u(32f), at(643f, 943f))
    gMore(at(643f, 943f), u(19f), ink, horizontal = true)
    seekRow(1085f, accent, ink)
    gDouble(at(162f, 1260f), u(44f), ink, forward = false)
    gTriangle(at(362f, 1260f), u(56f), ink)
    gDouble(at(557f, 1260f), u(44f), ink, forward = true)
    gSpeaker(at(62f, 1387f), u(15f), ink.copy(alpha = 0.6f), waves = false)
    bar(102f, 618f, 1387f, 9f, ink.copy(alpha = 0.25f))
    bar(102f, 278f, 1387f, 9f, ink)
    gSpeaker(at(655f, 1387f), u(15f), ink.copy(alpha = 0.6f), waves = true)
    gLyrics(at(88f, 1550f), u(19f), ink.copy(alpha = 0.7f))
    gCast(at(360f, 1550f), u(19f), ink.copy(alpha = 0.7f))
    gQueue(at(635f, 1550f), u(19f), ink.copy(alpha = 0.7f))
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
