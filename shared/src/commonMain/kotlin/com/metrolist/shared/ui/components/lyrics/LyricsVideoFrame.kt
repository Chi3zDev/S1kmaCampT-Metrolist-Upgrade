/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp

private const val LINE_TRANSITION_MS = 520f

/**
 * One frame of the lyrics video, [elapsedMs] after the clip starts: the media card with the cover, the song, the line
 * being sung (the previous one lifts out while the next rises in and its words light up), the progress bar, the
 * controls and the output pill. Wide canvases put the cover beside the text.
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
    val scale = widthPx / 340f
    val density = Density(scale, fontScale = 1f)
    val height = heightPx / scale
    val position = clip.startMs + elapsedMs
    val lines = clip.lines
    val active = lines.indexOfLast { position >= it.startMs }.coerceAtLeast(0)
    val sinceStart = (position - lines[active].startMs).coerceAtLeast(0L)
    val progress = (sinceStart / LINE_TRANSITION_MS).coerceIn(0f, 1f)
    val eased = 1f - (1f - progress) * (1f - progress) * (1f - progress)

    val textScale = style.textScale.coerceIn(0.7f, 1.4f)
    val layout =
        mediaCardLayout(340f, height, artwork != null, style.deviceLabel != null, style.contentScale) { _, maxHeight, natural ->
            // The lyric window holds two lines so a long line can wrap without moving the controls.
            val font = minOf(natural * textScale, maxHeight / 2.5f)
            MediaCardLyricsFit(font, font * 1.25f * 2f)
        }
    val window = layout.lyrics
    val slot = window.height / 2f
    val fontFamily = style.fontFamilyOverride ?: style.font.family
    val weight = style.weight?.fontWeight ?: FontWeight.Bold
    val dimmed = style.textColor.copy(alpha = style.textColor.alpha * 0.5f)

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

    val duration = style.songDurationMs?.takeIf { it > 0L }
    val songPosition = style.songPositionMs?.let { duration?.let { total -> it.coerceIn(0L, total) } }

    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(widthPx.toFloat(), heightPx.toFloat())) {
        drawMediaCardBackdrop(style, blurredArtwork, palette)
        drawMediaCard(
            layout,
            scale,
            style,
            textMeasurer,
            density,
            layoutDirection,
            title,
            artist,
            artwork,
            progress = if (duration != null && songPosition != null) songPosition.toFloat() / duration else (elapsedMs / 30_000f).coerceIn(0f, 1f),
            elapsedLabel = songPosition?.let { clockLabel(it) },
            remainingLabel = if (duration != null && songPosition != null) "-" + clockLabel(duration - songPosition) else null,
            equalizerPhase = elapsedMs / 1000f * 0.9f,
        )

        clipRect(window.left * scale, window.top * scale, window.right * scale, window.bottom * scale) {
            // One line at a time: the previous line lifts away while the new one rises in, then its words light up.
            fun drawLine(
                index: Int,
                alpha: Float,
                shiftY: Float,
                factor: Float,
                glowing: Boolean,
            ) {
                if (alpha <= 0.01f) return
                val layoutResult =
                    textMeasurer.measure(
                        lineText(index),
                        style =
                            TextStyle(
                                fontSize = layout.lyricFont.sp,
                                lineHeight = (layout.lyricFont * 1.25f).sp,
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
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(minWidth = 0, maxWidth = (window.width * scale / factor).toInt().coerceAtLeast(1)),
                        density = density,
                        layoutDirection = layoutDirection,
                    )
                val left = window.left * scale
                val top = (window.top + shiftY) * scale
                scale(factor, pivot = Offset(left, top)) {
                    drawText(layoutResult, topLeft = Offset(left, top), alpha = alpha.coerceIn(0f, 1f))
                }
            }
            if (active > 0 && progress < 1f) drawLine(active - 1, 1f - eased, -slot * 0.5f * eased, 1f - 0.04f * eased, false)
            drawLine(active, eased, slot * 0.5f * (1f - eased), 0.94f + 0.06f * eased, true)
        }
    }
    return bitmap
}
