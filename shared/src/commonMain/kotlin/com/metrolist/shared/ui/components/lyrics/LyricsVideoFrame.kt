/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.theme.getGradientColors
import kotlin.math.abs
import kotlin.math.roundToInt

private const val LINE_TRANSITION_MS = 520f
private const val DESIGN_WIDTH = 340f

/**
 * One frame of the lyrics video, [elapsedMs] after the clip starts: a now-playing card with the artwork, the song, a
 * three-line lyric window that glides to the next line when it starts, a progress bar and the transport controls.
 * Wide canvases put the artwork beside the lyrics instead of above them.
 */
internal fun renderLyricsVideoFrame(
    clip: LyricsShareClip,
    elapsedMs: Long,
    title: String,
    artist: String,
    artwork: ImageBitmap?,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    layoutDirection: LayoutDirection,
    widthPx: Int,
    heightPx: Int,
): ImageBitmap {
    val bitmap = ImageBitmap(widthPx, heightPx)
    val scale = widthPx / DESIGN_WIDTH
    val density = Density(scale, fontScale = 1f)
    val height = heightPx / scale
    val landscape = widthPx.toFloat() / heightPx > 1.2f
    val position = clip.startMs + elapsedMs
    val lines = clip.lines
    val active = lines.indexOfLast { position >= it.startMs }.coerceAtLeast(0)
    val sinceStart = (position - lines[active].startMs).coerceAtLeast(0L)
    val progress = (sinceStart / LINE_TRANSITION_MS).coerceIn(0f, 1f)
    val eased = 1f - (1f - progress) * (1f - progress) * (1f - progress)

    val inner = 16f
    val cardWidth = if (landscape) DESIGN_WIDTH * 0.94f else DESIGN_WIDTH * 0.9f
    val cardLeft = (DESIGN_WIDTH - cardWidth) / 2f
    val titleBlock = 34f
    val progressBlock = 22f
    val controlsBlock = if (landscape) 24f else 28f
    val pillBlock = if (landscape || style.deviceLabel == null) 0f else 30f
    val gap = if (landscape) 6f else 10f
    val cardHeight: Float
    val cardTop: Float
    val artSide: Float
    val columnLeft: Float
    val columnWidth: Float
    val windowHeight: Float
    if (landscape) {
        cardHeight = height * 0.86f
        cardTop = (height - cardHeight) / 2f
        artSide = if (artwork != null) cardHeight - 2f * inner else 0f
        columnLeft = cardLeft + inner + (if (artwork != null) artSide + inner else 0f)
        columnWidth = cardLeft + cardWidth - inner - columnLeft
        windowHeight = (cardHeight - 2f * inner - titleBlock - progressBlock - controlsBlock - 3f * gap).coerceAtLeast(36f)
    } else {
        columnLeft = cardLeft + inner
        columnWidth = cardWidth - 2f * inner
        windowHeight = (height * 0.22f).coerceIn(60f, 140f)
        val fixed = inner + titleBlock + gap + windowHeight + gap + progressBlock + controlsBlock + pillBlock + inner
        artSide = if (artwork != null) minOf(columnWidth, height * 0.9f - fixed - gap).coerceAtLeast(40f) else 0f
        cardHeight = fixed + (if (artwork != null) artSide + gap else 0f)
        cardTop = (height - cardHeight) / 2f
    }
    val slot = windowHeight / 2f
    val textScale = style.textScale.coerceIn(0.7f, 1.4f)
    // A wrapped line must still fit its slot, otherwise neighbouring lines overlap; wide canvases show one line per slot.
    val maxLyricLines = if (landscape) 1 else 2
    val lyricSize =
        minOf(
            minOf(slot * (if (landscape) 0.6f else 0.4f), 21f) * textScale,
            slot * 0.92f / (maxLyricLines * 1.18f),
        ).coerceAtLeast(5f)
    val fontFamily = style.fontFamilyOverride ?: style.font.family
    val weight = style.weight?.fontWeight ?: FontWeight.Bold
    val dimmed = style.textColor.copy(alpha = 0.4f)

    fun lineText(index: Int): AnnotatedString {
        val line = lines[index]
        val sung =
            when {
                index < active -> line.text.length
                index > active -> 0
                else -> line.wordEnds?.lastOrNull { position >= it.first }?.second ?: line.text.length
            }.coerceIn(0, line.text.length)
        return buildAnnotatedString {
            withStyle(SpanStyle(color = style.textColor)) { append(line.text.substring(0, sung)) }
            withStyle(SpanStyle(color = if (index == active) dimmed else style.textColor)) { append(line.text.substring(sung)) }
        }
    }

    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(widthPx.toFloat(), heightPx.toFloat())) {
        drawVideoBackground(style, blurredArtwork, palette)
        val light = style.textColor.luminance() < 0.5f
        val card =
            Path().apply {
                addRoundRect(
                    RoundRect(cardLeft * scale, cardTop * scale, (cardLeft + cardWidth) * scale, (cardTop + cardHeight) * scale, CornerRadius(26f * scale)),
                )
            }
        drawPath(card, if (light) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.34f))
        drawPath(card, style.textColor.copy(alpha = 0.18f), style = Stroke(scale))

        fun label(
            text: String,
            x: Float,
            y: Float,
            fontSize: Float,
            color: Color,
        ) {
            val measured =
                textMeasurer.measure(
                    text,
                    style = TextStyle(color = color, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily, textAlign = TextAlign.Start),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(minWidth = 0, maxWidth = (columnWidth * scale).toInt().coerceAtLeast(1)),
                    density = density,
                    layoutDirection = layoutDirection,
                )
            drawText(measured, topLeft = Offset(x * scale, y * scale))
        }

        var y = cardTop + inner
        artwork?.let {
            val side = artSide * scale
            val left = if (landscape) cardLeft + inner else columnLeft + (columnWidth - artSide) / 2f
            val topLeft = Offset(left * scale, (if (landscape) cardTop + (cardHeight - artSide) / 2f else y) * scale)
            val rounded = Path().apply { addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + side, topLeft.y + side, CornerRadius(14 * scale))) }
            clipPath(rounded) { drawCover(it, topLeft, side) }
            if (!landscape) y += artSide + gap
        }
        if (landscape) y = cardTop + (cardHeight - (titleBlock + gap + windowHeight + gap + progressBlock + controlsBlock)) / 2f
        label(title, columnLeft, y, 15f, style.textColor)
        label(artist, columnLeft, y + 19f, 12f, style.secondaryColor)
        y += titleBlock + gap

        clipRect(columnLeft * scale, y * scale, (columnLeft + columnWidth) * scale, (y + windowHeight) * scale) {
            // One line at a time: the previous line lifts away while the new one rises in, then its words light up.
            fun drawLine(
                index: Int,
                alpha: Float,
                shiftY: Float,
                factor: Float,
                glowing: Boolean,
            ) {
                if (alpha <= 0.01f) return
                val layout =
                    textMeasurer.measure(
                        lineText(index),
                        style =
                            TextStyle(
                                fontSize = lyricSize.sp,
                                lineHeight = (lyricSize * 1.18f).sp,
                                fontWeight = weight,
                                fontFamily = fontFamily,
                                textAlign = TextAlign.Start,
                                shadow =
                                    if (glowing && style.glow > 0f) {
                                        Shadow(style.textColor.copy(alpha = 0.75f * style.glow), Offset.Zero, 12f * scale)
                                    } else {
                                        null
                                    },
                            ),
                        maxLines = maxLyricLines,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(minWidth = 0, maxWidth = (columnWidth * scale / factor).toInt().coerceAtLeast(1)),
                        density = density,
                        layoutDirection = layoutDirection,
                    )
                val centerY = (y + windowHeight / 2f + shiftY) * scale
                val left = columnLeft * scale
                val top = centerY - layout.size.height * factor / 2f
                scale(factor, pivot = Offset(left, top + layout.size.height * factor / 2f)) {
                    drawText(layout, topLeft = Offset(left, top), alpha = alpha.coerceIn(0f, 1f))
                }
            }
            if (active > 0 && progress < 1f) drawLine(active - 1, 1f - eased, -slot * 0.5f * eased, 1f - 0.04f * eased, false)
            drawLine(active, eased, slot * 0.5f * (1f - eased), 0.94f + 0.06f * eased, true)
        }
        y += windowHeight + gap

        val duration = style.songDurationMs?.takeIf { it > 0L }
        val songPosition = style.songPositionMs
        if (duration != null && songPosition != null) {
            val now = songPosition.coerceIn(0L, duration)
            drawProgress(style, textMeasurer, density, layoutDirection, columnLeft * scale, columnWidth * scale, (y + 3f) * scale, scale, now, duration)
        }
        y += progressBlock
        drawTransport(style, (columnLeft + columnWidth / 2f) * scale, (y + controlsBlock / 2f) * scale, if (landscape) 6f * scale else 7f * scale)
        style.deviceLabel?.takeIf { pillBlock > 0f }?.let {
            drawDevicePill(style, textMeasurer, density, layoutDirection, it, (columnLeft + columnWidth / 2f) * scale, (y + controlsBlock + 4f) * scale, scale)
        }
    }
    return bitmap
}

private fun DrawScope.drawVideoBackground(
    style: LyricsImageStyle,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
) {
    drawRect(style.backgroundColor)
    when (style.background) {
        // The translucent card needs a backdrop, so a solid choice still shows the blurred cover when there is one.
        LyricsImageBackground.SOLID, LyricsImageBackground.BLUR, LyricsImageBackground.GLASS -> {
            blurredArtwork?.let {
                drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High, colorFilter = ArtworkBackdropFilter)
                drawRect(Color.Black.copy(alpha = if (style.background == LyricsImageBackground.GLASS) 0.32f else 0.2f))
            }
        }

        LyricsImageBackground.GRADIENT -> {
            val colors = palette.firstOrNull()?.let(::getGradientColors) ?: listOf(style.backgroundColor, style.backgroundColor)
            drawRect(Brush.linearGradient(colors))
            drawRect(Color.Black.copy(alpha = 0.3f))
        }
    }
}

private fun DrawScope.drawProgress(
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    density: Density,
    layoutDirection: LayoutDirection,
    left: Float,
    width: Float,
    top: Float,
    scale: Float,
    position: Long,
    duration: Long,
) {
    val trackHeight = 3f * scale
    drawRoundRect(style.textColor.copy(alpha = 0.25f), Offset(left, top), Size(width, trackHeight), CornerRadius(trackHeight / 2f))
    drawRoundRect(style.textColor, Offset(left, top), Size(width * (position.toFloat() / duration), trackHeight), CornerRadius(trackHeight / 2f))

    fun clock(ms: Long) = "${ms / 60_000L}:${(ms / 1000L % 60L).toString().padStart(2, '0')}"
    val timeStyle = TextStyle(color = style.secondaryColor, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    val elapsed = textMeasurer.measure(clock(position), style = timeStyle, density = density, layoutDirection = layoutDirection)
    val remaining = textMeasurer.measure("-" + clock(duration - position), style = timeStyle, density = density, layoutDirection = layoutDirection)
    val timeTop = top + 7f * scale
    drawText(elapsed, topLeft = Offset(left, timeTop))
    drawText(remaining, topLeft = Offset(left + width - remaining.size.width, timeTop))
}

private fun DrawScope.drawTransport(
    style: LyricsImageStyle,
    centerX: Float,
    centerY: Float,
    unit: Float,
) {
    fun triangle(
        cx: Float,
        right: Boolean,
    ) {
        val d = if (right) 1f else -1f
        val path =
            Path().apply {
                moveTo(cx - unit * 0.9f * d, centerY - unit)
                lineTo(cx + unit * 0.9f * d, centerY)
                lineTo(cx - unit * 0.9f * d, centerY + unit)
                close()
            }
        drawPath(path, style.secondaryColor)
    }
    // Double triangles around a larger pause, matching the image card.
    triangle(centerX - 7.2f * unit, false)
    triangle(centerX - 5.4f * unit, false)
    triangle(centerX + 5.4f * unit, true)
    triangle(centerX + 7.2f * unit, true)
    val barWidth = unit * 0.7f
    drawRoundRect(style.textColor, Offset(centerX - unit * 1.05f, centerY - unit * 1.5f), Size(barWidth, unit * 3f), CornerRadius(barWidth / 2f))
    drawRoundRect(style.textColor, Offset(centerX + unit * 0.35f, centerY - unit * 1.5f), Size(barWidth, unit * 3f), CornerRadius(barWidth / 2f))
}

/** The small rounded output pill under the transport controls, as on the iOS media card. */
internal fun DrawScope.drawDevicePill(
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    density: Density,
    layoutDirection: LayoutDirection,
    label: String,
    centerX: Float,
    top: Float,
    scale: Float,
) {
    val measured =
        textMeasurer.measure(
            label,
            style = TextStyle(color = style.textColor, fontSize = 11.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
            density = density,
            layoutDirection = layoutDirection,
        )
    val iconSize = 12f * scale
    val padding = 12f * scale
    val gapIcon = 6f * scale
    val width = padding * 2f + iconSize + gapIcon + measured.size.width
    val height = 24f * scale
    val left = centerX - width / 2f
    drawRoundRect(style.textColor.copy(alpha = 0.16f), Offset(left, top), Size(width, height), CornerRadius(height / 2f))
    val iconCenter = Offset(left + padding + iconSize / 2f, top + height / 2f)
    drawCircle(style.textColor, iconSize * 0.46f, iconCenter, style = Stroke(1.4f * scale))
    drawCircle(style.textColor, iconSize * 0.16f, iconCenter)
    drawText(measured, topLeft = Offset(left + padding + iconSize + gapIcon, top + (height - measured.size.height) / 2f))
}
