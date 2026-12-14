/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.theme.getGradientColors
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The "now playing" media card shared by the Player poster and the lyrics video: a frosted card with the cover, the
 * song, the lyrics, a progress bar, transport controls, a volume row and an output pill, with three action icons beside
 * it. Everything is laid out in design pixels where the canvas is 340 wide.
 */
internal class MediaCardLyricsFit(
    val fontSize: Float,
    val height: Float,
)

internal class MediaCardLayout(
    val wide: Boolean,
    val card: Rect,
    val radius: Float,
    val unit: Float,
    val cover: Rect?,
    val coverRadius: Float,
    val textLeft: Float,
    val textWidth: Float,
    val titleTop: Float,
    val titleFont: Float,
    val artistTop: Float,
    val artistFont: Float,
    val lyrics: Rect,
    val lyricFont: Float,
    val trackTop: Float,
    val trackHeight: Float,
    val timesTop: Float,
    val timeFont: Float,
    val controlsCenterX: Float,
    val controlsCenterY: Float,
    val controlsSpread: Float,
    val volumeCenterY: Float,
    val pill: Rect?,
    val sideCenterX: Float,
    val sideFirstY: Float,
    val sideStep: Float,
    val sideSize: Float,
    /** Where the lighter top part of the card ends. */
    val glassSplit: Float,
)

/**
 * Lays the card out on a canvas of [canvasWidth] by [canvasHeight] design pixels. [lyricsFit] measures the lyrics for a
 * given width and the most height they may take, and returns the font size and height it settles on.
 */
internal fun mediaCardLayout(
    canvasWidth: Float,
    canvasHeight: Float,
    hasCover: Boolean,
    hasPill: Boolean,
    contentScale: Float,
    lyricsFit: (width: Float, maxHeight: Float, fontSize: Float) -> MediaCardLyricsFit,
): MediaCardLayout {
    val wide = canvasHeight / canvasWidth < 0.8f
    val cs = contentScale.coerceIn(0.7f, 1.15f)
    return if (wide) wideLayout(canvasWidth, canvasHeight, hasCover, hasPill, cs, lyricsFit) else tallLayout(canvasWidth, canvasHeight, hasCover, hasPill, cs, lyricsFit)
}

private fun tallLayout(
    canvasWidth: Float,
    canvasHeight: Float,
    hasCover: Boolean,
    hasPill: Boolean,
    cs: Float,
    lyricsFit: (Float, Float, Float) -> MediaCardLyricsFit,
): MediaCardLayout {
    // The whole card is scaled as one piece, so the cover keeps its size relative to the text on every ratio and only the
    // card gets smaller on squarer canvases.
    val available = canvasHeight * 0.87f
    var fraction = (0.7f * cs).coerceAtMost(0.78f)
    while (true) {
        val cardWidth = canvasWidth * fraction
        val u = cardWidth / 100f
        val pad = 7.4f * u
        val fixed = (68.5f + (if (hasCover) 5.2f else 0f) + (if (hasPill) 14.9f else 0f)) * u
        val coverSide = if (hasCover) 85.2f * u else 0f
        val maxLyrics = (available - fixed - coverSide).coerceAtLeast(0f)
        val fit = lyricsFit(cardWidth - 2f * pad, maxLyrics.coerceAtLeast(7f * u * 1.25f), 5.6f * u)
        if (maxLyrics >= 15f * u || fraction <= 0.3f) {
            val cardHeight = fixed + coverSide + fit.height
            val left = (canvasWidth - cardWidth) / 2f
            val top = (canvasHeight - cardHeight) / 2f
            var y = top + pad
            val cover =
                if (hasCover) {
                    Rect(left + (cardWidth - coverSide) / 2f, y, left + (cardWidth + coverSide) / 2f, y + coverSide).also { y += coverSide + 5.2f * u }
                } else {
                    null
                }
            val glassSplit = if (cover != null) cover.bottom + 2.6f * u else top + cardHeight * 0.5f
            val titleTop = y
            y += 6.4f * u
            val artistTop = y
            y += 5.8f * u + 3.5f * u
            val lyrics = Rect(left + pad, y, left + cardWidth - pad, y + fit.height)
            y += fit.height + 5f * u
            val trackTop = y
            y += 9f * u + 4f * u
            val controlsY = y + 5.5f * u
            y += 11f * u + 4f * u
            val volumeY = y + 2.5f * u
            y += 5f * u
            val pill =
                if (hasPill) {
                    y += 5f * u
                    Rect(left + cardWidth / 2f - 14.5f * u, y, left + cardWidth / 2f + 14.5f * u, y + 9.9f * u)
                } else {
                    null
                }
            return MediaCardLayout(
                wide = false,
                card = Rect(left, top, left + cardWidth, top + cardHeight),
                radius = 15f * u,
                unit = u,
                cover = cover,
                coverRadius = 4f * u,
                textLeft = left + pad,
                textWidth = cardWidth - 2f * pad,
                titleTop = titleTop,
                titleFont = 5.6f * u,
                artistTop = artistTop,
                artistFont = 5.4f * u,
                lyrics = lyrics,
                lyricFont = fit.fontSize,
                trackTop = trackTop,
                trackHeight = 2.2f * u,
                timesTop = trackTop + 4.4f * u,
                timeFont = 3.4f * u,
                controlsCenterX = left + cardWidth / 2f,
                controlsCenterY = controlsY,
                controlsSpread = 20f * u,
                volumeCenterY = volumeY,
                pill = pill,
                sideCenterX = left + cardWidth + 7.2f * u,
                sideFirstY = top + cardHeight * 0.336f,
                sideStep = cardHeight * 0.092f,
                sideSize = 5.6f * u,
                glassSplit = glassSplit,
            )
        }
        fraction -= 0.01f
    }
}

private fun wideLayout(
    canvasWidth: Float,
    canvasHeight: Float,
    hasCover: Boolean,
    hasPill: Boolean,
    cs: Float,
    lyricsFit: (Float, Float, Float) -> MediaCardLyricsFit,
): MediaCardLayout {
    val cardHeight = canvasHeight * 0.82f * cs.coerceAtMost(1.05f)
    val cardWidth = canvasWidth * 0.86f
    val left = canvasWidth * 0.035f
    val top = (canvasHeight - cardHeight) / 2f
    val pad = 0.07f * cardHeight
    val u = cardHeight / 69f
    val coverSide = if (hasCover) 0.83f * cardHeight else 0f
    val cover = if (hasCover) Rect(left + pad, top + (cardHeight - coverSide) / 2f, left + pad + coverSide, top + (cardHeight + coverSide) / 2f) else null
    val columnLeft = if (cover != null) cover.right + 0.1f * cardHeight else left + pad
    val columnRight = left + cardWidth - pad
    val columnWidth = columnRight - columnLeft
    val fit = lyricsFit(columnWidth, 0.17f * cardHeight, 0.052f * cardHeight)
    val lyricsTop = top + 0.19f * cardHeight
    val trackTop = top + 0.385f * cardHeight
    return MediaCardLayout(
        wide = true,
        card = Rect(left, top, left + cardWidth, top + cardHeight),
        radius = 0.17f * cardHeight,
        unit = u,
        cover = cover,
        coverRadius = 0.05f * cardHeight,
        textLeft = columnLeft,
        textWidth = columnWidth,
        titleTop = top + 0.05f * cardHeight,
        titleFont = 0.052f * cardHeight,
        artistTop = top + 0.115f * cardHeight,
        artistFont = 0.05f * cardHeight,
        lyrics = Rect(columnLeft, lyricsTop, columnRight, lyricsTop + fit.height),
        lyricFont = fit.fontSize,
        trackTop = trackTop,
        trackHeight = 0.03f * cardHeight,
        timesTop = trackTop + 0.058f * cardHeight,
        timeFont = 0.044f * cardHeight,
        controlsCenterX = columnLeft + columnWidth / 2f,
        controlsCenterY = top + 0.56f * cardHeight,
        controlsSpread = min(20f * u, columnWidth * 0.3f),
        volumeCenterY = top + 0.70f * cardHeight,
        pill =
            if (hasPill) {
                Rect(columnLeft + columnWidth / 2f - 14.5f * u, top + 0.79f * cardHeight, columnLeft + columnWidth / 2f + 14.5f * u, top + 0.79f * cardHeight + 9.9f * u)
            } else {
                null
            },
        sideCenterX = left + cardWidth + canvasWidth * 0.05f,
        sideFirstY = top + cardHeight * 0.336f,
        sideStep = cardHeight * 0.092f,
        sideSize = 5.2f * u,
        glassSplit = top + cardHeight * 0.5f,
    )
}

/** The backdrop of the card: the blurred cover pushed a little darker towards the corners, or a gradient or plain colour. */
internal fun DrawScope.drawMediaCardBackdrop(
    style: LyricsImageStyle,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
) {
    drawRect(style.backgroundColor)
    when (style.background) {
        LyricsImageBackground.SOLID -> {
            Unit
        }

        LyricsImageBackground.BLUR, LyricsImageBackground.GLASS -> {
            blurredArtwork?.let {
                drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High, colorFilter = ArtworkBackdropFilter)
            }
        }

        LyricsImageBackground.GRADIENT -> {
            val colors = palette.firstOrNull()?.let(::getGradientColors) ?: listOf(style.backgroundColor, style.backgroundColor)
            drawRect(Brush.linearGradient(colors))
        }
    }
    if (style.background != LyricsImageBackground.SOLID) {
        // Darker corners keep the card the brightest thing on the canvas.
        drawRect(
            Brush.radialGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                center = Offset(size.width / 2f, size.height / 2f),
                radius = max(size.width, size.height) * 0.78f,
            ),
        )
    }
}

/**
 * Draws the card and everything on it except the lyrics, which the caller draws into [MediaCardLayout.lyrics].
 * [progress] is how far through the song it is; when the length is unknown the labels are left out.
 */
internal fun DrawScope.drawMediaCard(
    layout: MediaCardLayout,
    scale: Float,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    density: Density,
    layoutDirection: LayoutDirection,
    title: String,
    artist: String,
    artwork: ImageBitmap?,
    progress: Float,
    elapsedLabel: String?,
    remainingLabel: String?,
    equalizerPhase: Float?,
) {
    val u = layout.unit
    val ink = style.textColor
    val dim = style.textColor.copy(alpha = style.textColor.alpha * 0.55f)
    val darkText = ink.luminance() < 0.5f
    val card = layout.card

    // The glass: a lighter part behind the cover that settles into a softer one below it.
    val cardPath = Path().apply { addRoundRect(RoundRect(card.left * scale, card.top * scale, card.right * scale, card.bottom * scale, CornerRadius(layout.radius * scale))) }
    val split = ((layout.glassSplit - card.top) / card.height).coerceIn(0.2f, 0.9f)
    val upper = if (darkText) 0.5f else 0.36f
    val lower = if (darkText) 0.32f else 0.17f
    drawPath(
        cardPath,
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = upper),
            split to Color.White.copy(alpha = upper * 0.92f),
            (split + 0.08f).coerceAtMost(1f) to Color.White.copy(alpha = lower),
            1f to Color.White.copy(alpha = lower * 0.9f),
            startY = card.top * scale,
            endY = card.bottom * scale,
        ),
    )
    drawPath(
        cardPath,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.14f)), startY = card.top * scale, endY = card.bottom * scale),
        style = Stroke(1.3f * scale),
    )

    layout.cover?.let { rect ->
        if (artwork != null) {
            val topLeft = Offset(rect.left * scale, rect.top * scale)
            val side = rect.width * scale
            val rounded = Path().apply { addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + side, topLeft.y + side, CornerRadius(layout.coverRadius * scale))) }
            clipPath(rounded) { drawCover(artwork, topLeft, side) }
        }
    }

    fun label(
        text: String,
        top: Float,
        font: Float,
        color: Color,
        width: Float,
    ) {
        val measured =
            textMeasurer.measure(
                text,
                style = TextStyle(color = color, fontSize = font.sp, fontWeight = FontWeight.Bold, fontFamily = style.fontFamilyOverride ?: style.font.family, textAlign = TextAlign.Start),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(minWidth = 0, maxWidth = (width * scale).toInt().coerceAtLeast(1)),
                density = density,
                layoutDirection = layoutDirection,
            )
        drawText(measured, topLeft = Offset(layout.textLeft * scale, top * scale))
    }
    val eqWidth = 7f * u
    label(title, layout.titleTop, layout.titleFont, ink, layout.textWidth - eqWidth - 1.5f * u)
    label(artist, layout.artistTop, layout.artistFont, dim, layout.textWidth)
    drawEqualizer(
        Offset((layout.textLeft + layout.textWidth - eqWidth) * scale, (layout.titleTop + layout.titleFont * 0.62f) * scale),
        eqWidth * scale,
        layout.titleFont * 0.78f * scale,
        ink,
        equalizerPhase,
    )

    // Progress.
    val trackLeft = layout.textLeft * scale
    val trackWidth = layout.textWidth * scale
    val trackTop = layout.trackTop * scale
    val trackHeight = layout.trackHeight * scale
    drawRoundRect(ink.copy(alpha = ink.alpha * 0.3f), Offset(trackLeft, trackTop), Size(trackWidth, trackHeight), CornerRadius(trackHeight / 2f))
    drawRoundRect(ink.copy(alpha = ink.alpha * 0.95f), Offset(trackLeft, trackTop), Size(max(trackHeight, trackWidth * progress.coerceIn(0f, 1f)), trackHeight), CornerRadius(trackHeight / 2f))
    if (elapsedLabel != null && remainingLabel != null) {
        val timeStyle = TextStyle(color = dim, fontSize = layout.timeFont.sp, fontWeight = FontWeight.Medium)
        val elapsed = textMeasurer.measure(elapsedLabel, style = timeStyle, density = density, layoutDirection = layoutDirection)
        val remaining = textMeasurer.measure(remainingLabel, style = timeStyle, density = density, layoutDirection = layoutDirection)
        drawText(elapsed, topLeft = Offset(trackLeft, layout.timesTop * scale))
        drawText(remaining, topLeft = Offset(trackLeft + trackWidth - remaining.size.width, layout.timesTop * scale))
    }

    drawTransportControls(layout, scale, ink)
    drawVolumeRow(layout, scale, ink)

    layout.pill?.let { drawMediaPill(it, scale, style, textMeasurer, density, layoutDirection) }

    // Action icons beside the card: favourite, the song, and where it plays.
    val cx = layout.sideCenterX * scale
    val size = layout.sideSize * scale
    drawHeart(Offset(cx, layout.sideFirstY * scale), size, ink.copy(alpha = ink.alpha * 0.5f))
    drawNote(Offset(cx, (layout.sideFirstY + layout.sideStep) * scale), size * 1.05f, ink)
    drawBroadcast(Offset(cx, (layout.sideFirstY + 2f * layout.sideStep) * scale), size * 1.05f, ink.copy(alpha = ink.alpha * 0.5f))
}

private fun DrawScope.drawEqualizer(
    topLeft: Offset,
    width: Float,
    height: Float,
    color: Color,
    phase: Float?,
) {
    val bars = 5
    val barWidth = width / (bars * 2f - 1f)
    val base = floatArrayOf(0.2f, 0.5f, 1f, 0.5f, 0.2f)
    repeat(bars) { i ->
        val wave = if (phase == null) 1f else 0.62f + 0.38f * sin(phase * 2f * PI.toFloat() + i * 1.3f)
        val h = max(barWidth, height * base[i] * wave)
        val x = topLeft.x + i * barWidth * 2f
        drawRoundRect(color, Offset(x, topLeft.y + (height - h) / 2f), Size(barWidth, h), CornerRadius(barWidth / 2f))
    }
}

private fun DrawScope.drawTransportControls(
    layout: MediaCardLayout,
    scale: Float,
    ink: Color,
) {
    val u = layout.unit * scale
    val cx = layout.controlsCenterX * scale
    val cy = layout.controlsCenterY * scale
    val spread = layout.controlsSpread * scale
    val triangleWidth = 5.2f * u
    val triangleHeight = 6.2f * u

    // Two triangles touching tip to base make the rewind and fast-forward glyphs.
    fun glyph(
        center: Float,
        forward: Boolean,
    ) {
        val d = if (forward) 1f else -1f
        val round = 0.9f * u
        repeat(2) { index ->
            val start = center + d * (index - 0.5f) * triangleWidth
            val tip = start + d * triangleWidth / 2f
            val base = start - d * triangleWidth / 2f
            val path =
                Path().apply {
                    moveTo(base, cy - triangleHeight / 2f + round)
                    lineTo(tip - d * round, cy)
                    lineTo(base, cy + triangleHeight / 2f - round)
                    close()
                }
            drawPath(path, ink)
            drawPath(path, ink, style = Stroke(round * 1.6f, join = StrokeJoin.Round))
        }
    }
    glyph(cx - spread, false)
    glyph(cx + spread, true)
    val barWidth = 3.2f * u
    val barHeight = 10.4f * u
    val gap = 1.8f * u
    drawRoundRect(ink, Offset(cx - gap / 2f - barWidth, cy - barHeight / 2f), Size(barWidth, barHeight), CornerRadius(barWidth * 0.3f))
    drawRoundRect(ink, Offset(cx + gap / 2f, cy - barHeight / 2f), Size(barWidth, barHeight), CornerRadius(barWidth * 0.3f))
}

private fun DrawScope.drawVolumeRow(
    layout: MediaCardLayout,
    scale: Float,
    ink: Color,
) {
    val u = layout.unit * scale
    val left = layout.textLeft * scale
    val width = layout.textWidth * scale
    val y = layout.volumeCenterY * scale
    val dim = ink.copy(alpha = ink.alpha * 0.55f)
    val trackLeft = left + 8f * u
    val trackWidth = width - 16.4f * u
    val trackHeight = 2.2f * u
    drawRoundRect(ink.copy(alpha = ink.alpha * 0.3f), Offset(trackLeft, y - trackHeight / 2f), Size(trackWidth, trackHeight), CornerRadius(trackHeight / 2f))
    drawRoundRect(ink.copy(alpha = ink.alpha * 0.92f), Offset(trackLeft, y - trackHeight / 2f), Size(trackWidth * 0.62f, trackHeight), CornerRadius(trackHeight / 2f))
    drawSpeaker(Offset(left, y), 2.2f * u, dim, waves = false)
    drawSpeaker(Offset(left + width - 5.2f * u, y), 2.6f * u, dim, waves = true)
}

private fun DrawScope.drawSpeaker(
    origin: Offset,
    size: Float,
    color: Color,
    waves: Boolean,
) {
    val path =
        Path().apply {
            moveTo(origin.x, origin.y - size * 0.55f)
            lineTo(origin.x + size * 0.8f, origin.y - size * 0.55f)
            lineTo(origin.x + size * 1.8f, origin.y - size * 1.3f)
            lineTo(origin.x + size * 1.8f, origin.y + size * 1.3f)
            lineTo(origin.x + size * 0.8f, origin.y + size * 0.55f)
            lineTo(origin.x, origin.y + size * 0.55f)
            close()
        }
    drawPath(path, color)
    if (waves) {
        val stroke = Stroke(size * 0.28f, cap = StrokeCap.Round)
        listOf(1.15f, 1.75f).forEach { factor ->
            val r = size * factor
            drawArc(color, -48f, 96f, false, Offset(origin.x + size * 1.9f - r * 0.55f, origin.y - r), Size(r * 1.1f, r * 2f), style = stroke)
        }
    }
}

private fun DrawScope.drawHeart(
    center: Offset,
    size: Float,
    color: Color,
) {
    val s = size * 0.6f
    val path =
        Path().apply {
            moveTo(center.x, center.y + 0.62f * s)
            cubicTo(center.x - 1.25f * s, center.y - 0.15f * s, center.x - 0.62f * s, center.y - 1.0f * s, center.x, center.y - 0.38f * s)
            cubicTo(center.x + 0.62f * s, center.y - 1.0f * s, center.x + 1.25f * s, center.y - 0.15f * s, center.x, center.y + 0.62f * s)
            close()
        }
    drawPath(path, color)
}

private fun DrawScope.drawNote(
    center: Offset,
    size: Float,
    color: Color,
) {
    val left = center.x - size / 2f
    val top = center.y - size / 2f
    fun x(v: Float) = left + v * size

    fun y(v: Float) = top + v * size
    val headWidth = 0.38f * size
    val headHeight = 0.28f * size
    drawOval(color, Offset(x(0.04f), y(0.74f)), Size(headWidth, headHeight))
    drawOval(color, Offset(x(0.6f), y(0.62f)), Size(headWidth, headHeight))
    val stem = 0.085f * size
    drawRect(color, Offset(x(0.04f) + headWidth - stem, y(0.18f)), Size(stem, y(0.88f) - y(0.18f)))
    drawRect(color, Offset(x(0.6f) + headWidth - stem, y(0.06f)), Size(stem, y(0.76f) - y(0.06f)))
    val beam =
        Path().apply {
            moveTo(x(0.04f) + headWidth - stem, y(0.18f))
            lineTo(x(0.6f) + headWidth, y(0.04f))
            lineTo(x(0.6f) + headWidth, y(0.24f))
            lineTo(x(0.04f) + headWidth - stem, y(0.38f))
            close()
        }
    drawPath(beam, color)
}

private fun DrawScope.drawBroadcast(
    center: Offset,
    size: Float,
    color: Color,
) {
    val stroke = Stroke(size * 0.1f, cap = StrokeCap.Round)
    val dot = Offset(center.x, center.y - size * 0.1f)
    drawCircle(color, size * 0.1f, dot)
    drawLine(color, Offset(dot.x, dot.y + size * 0.12f), Offset(dot.x, center.y + size * 0.5f), strokeWidth = size * 0.1f, cap = StrokeCap.Round)
    listOf(0.3f, 0.52f).forEach { factor ->
        val r = size * factor
        drawArc(color, -50f, 100f, false, Offset(dot.x - r, dot.y - r), Size(r * 2f, r * 2f), style = stroke)
        drawArc(color, 130f, 100f, false, Offset(dot.x - r, dot.y - r), Size(r * 2f, r * 2f), style = stroke)
    }
}

/** The small rounded output pill under the controls: the app's logo and its name. */
private fun DrawScope.drawMediaPill(
    rect: Rect,
    scale: Float,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    density: Density,
    layoutDirection: LayoutDirection,
) {
    val label = style.deviceLabel ?: return
    val ink = style.textColor
    val height = rect.height * scale
    val measured =
        textMeasurer.measure(
            label,
            style = TextStyle(color = ink, fontSize = (rect.height * 0.5f).sp, fontWeight = FontWeight.Bold, fontFamily = style.fontFamilyOverride ?: style.font.family),
            maxLines = 1,
            density = density,
            layoutDirection = layoutDirection,
        )
    val icon = height * 0.56f
    val padding = height * 0.34f
    val gap = height * 0.2f
    val width = padding * 2f + icon + gap + measured.size.width
    val left = (rect.left + rect.right) / 2f * scale - width / 2f
    val top = rect.top * scale
    drawRoundRect(ink.copy(alpha = ink.alpha * 0.16f), Offset(left, top), Size(width, height), CornerRadius(height / 2f))
    val iconTopLeft = Offset(left + padding, top + (height - icon) / 2f)
    val painter = style.deviceIcon
    if (painter != null) {
        translate(iconTopLeft.x, iconTopLeft.y) { with(painter) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(ink)) } }
    } else {
        val center = Offset(iconTopLeft.x + icon / 2f, iconTopLeft.y + icon / 2f)
        drawCircle(ink, icon * 0.46f, center, style = Stroke(icon * 0.12f))
        drawCircle(ink, icon * 0.16f, center)
    }
    drawText(measured, topLeft = Offset(left + padding + icon + gap, top + (height - measured.size.height) / 2f))
}
