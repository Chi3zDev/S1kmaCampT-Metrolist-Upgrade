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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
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
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle

private const val LINE_TRANSITION_MS = 800f
private const val MIN_LINE_FONT_FACTOR = 0.55f
private const val LINE_LEAVE_SHARE = 0.4f
private const val BRACCATO_WORD_MS = 600L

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
    baseStyle: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    layoutDirection: LayoutDirection,
    widthPx: Int,
    heightPx: Int,
): ImageBitmap {
    val style = baseStyle.copy(motionTimeMs = elapsedMs)
    val bitmap = ImageBitmap(widthPx, heightPx)
    val scale = widthPx / 340f
    val density = Density(scale, fontScale = 1f)
    val height = heightPx / scale
    val position = clip.startMs + elapsedMs
    val lines = clip.lines
    val active = lines.indexOfLast { position >= it.startMs }.coerceAtLeast(0)
    val sinceStart = (position - lines[active].startMs).coerceAtLeast(0L)
    val progress = (sinceStart / LINE_TRANSITION_MS).coerceIn(0f, 1f)

    val textScale = style.textScale.coerceIn(0.7f, 1.4f)
    val layout =
        mediaCardLayout(340f, height, artwork != null, style.deviceLabel != null, style.contentScale) { _, maxHeight, natural ->
            // The lyric window holds two lines so a long line can wrap without moving the controls.
            val font = minOf(natural * textScale, maxHeight / 2.6f)
            MediaCardLyricsFit(font, font * 1.25f * 2f + font * 0.3f)
        }
    val style = style.copy(glassLayer = mediaCardGlassLayer(style, blurredArtwork, palette, layout, scale, widthPx, heightPx, layoutDirection))
    val window = layout.lyrics
    val slot = window.height / 2f
    val fontFamily = style.fontFamilyOverride ?: style.font.family
    val weight = style.weight?.fontWeight ?: FontWeight.Bold
    val dimmed = style.textColor.copy(alpha = style.textColor.alpha * 0.5f)

    val animation = style.wordAnimation
    // Apple Music, Braccato and Expressive lift lines in and out and let the sung line glow; Simple and None only fade.
    val lifts = animation != LyricsAnimationStyle.SIMPLE && animation != LyricsAnimationStyle.NONE

    fun lineText(index: Int): AnnotatedString {
        val line = lines[index]
        val ends = line.wordEnds
        if (index != active || ends == null || animation == LyricsAnimationStyle.NONE) {
            return buildAnnotatedString { withStyle(SpanStyle(color = style.textColor)) { append(line.text) } }
        }
        val current = ends.indexOfLast { position >= it.first }
        val currentEnd = if (current >= 0) ends[current].second.coerceIn(0, line.text.length) else 0
        val currentStart = if (current > 0) ends[current - 1].second.coerceIn(0, currentEnd) else 0
        return when {
            current < 0 || animation == LyricsAnimationStyle.APPLE || animation == LyricsAnimationStyle.SIMPLE ->
                buildAnnotatedString {
                    withStyle(SpanStyle(color = style.textColor)) { append(line.text.substring(0, currentEnd)) }
                    withStyle(SpanStyle(color = dimmed)) { append(line.text.substring(currentEnd)) }
                }

            animation == LyricsAnimationStyle.BRACCATO -> {
                // The word being sung fills letter by letter, like a karaoke sweep.
                val wordEnd = ends.getOrNull(current + 1)?.first ?: line.endMs ?: (ends[current].first + BRACCATO_WORD_MS)
                val wordProgress = ((position - ends[current].first).toFloat() / (wordEnd - ends[current].first).coerceAtLeast(120L)).coerceIn(0f, 1f)
                val letters = (currentEnd - currentStart).coerceAtLeast(1)
                buildAnnotatedString {
                    withStyle(SpanStyle(color = style.textColor)) { append(line.text.substring(0, currentStart)) }
                    for (k in currentStart until currentEnd) {
                        val fill = (wordProgress * letters - (k - currentStart)).coerceIn(0f, 1f)
                        withStyle(SpanStyle(color = lerp(dimmed, style.textColor, fill))) { append(line.text[k].toString()) }
                    }
                    withStyle(SpanStyle(color = dimmed)) { append(line.text.substring(currentEnd)) }
                }
            }

            else ->
                // Expressive: the word being sung glows brighter than the ones already sung.
                buildAnnotatedString {
                    withStyle(SpanStyle(color = style.textColor)) { append(line.text.substring(0, currentStart)) }
                    withStyle(SpanStyle(color = style.textColor, shadow = Shadow(style.textColor, Offset.Zero, 26f * scale))) {
                        append(line.text.substring(currentStart, currentEnd))
                    }
                    withStyle(SpanStyle(color = dimmed)) { append(line.text.substring(currentEnd)) }
                }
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
            backdrop = blurredArtwork,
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
                val maxWidth = (window.width * scale / factor).toInt().coerceAtLeast(1)
                val maxHeightPx = window.height * scale / factor
                // A long line is shrunk until it fits the window, so it never runs into the lines around it.
                var fontFactor = 1f
                var layoutResult: TextLayoutResult
                while (true) {
                    val fontSize = layout.lyricFont * fontFactor
                    layoutResult =
                        textMeasurer.measure(
                            lineText(index),
                            style =
                                TextStyle(
                                    fontSize = fontSize.sp,
                                    lineHeight = (fontSize * 1.25f).sp,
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
                            constraints = Constraints(minWidth = 0, maxWidth = maxWidth),
                            density = density,
                            layoutDirection = layoutDirection,
                        )
                    val fits = !layoutResult.didOverflowHeight && layoutResult.size.height <= maxHeightPx
                    if (fits || fontFactor <= MIN_LINE_FONT_FACTOR) break
                    fontFactor -= 0.06f
                }
                val left = window.left * scale
                val top = (window.top + shiftY) * scale
                scale(factor, pivot = Offset(left, top)) {
                    drawText(layoutResult, topLeft = Offset(left, top), alpha = alpha.coerceIn(0f, 1f))
                }
            }
            // One after the other: the old line fades and drifts up completely before the new one fades in from below,
            // so two lines are never visible at once, however long they are.
            val leaving = 1f - smoothStep(progress / LINE_LEAVE_SHARE)
            // The first line has no line to wait for.
            val entering = if (active == 0) smoothStep(progress / (1f - LINE_LEAVE_SHARE)) else smoothStep((progress - LINE_LEAVE_SHARE) / (1f - LINE_LEAVE_SHARE))
            val lift = if (lifts) slot * 0.3f else 0f
            if (active > 0 && leaving > 0f) drawLine(active - 1, leaving, -lift * (1f - leaving), 1f, false)
            if (entering > 0f) drawLine(active, entering, lift * (1f - entering), 1f, lifts)
        }
    }
    return bitmap
}

/** Eases 0..1 in and out so fades start and end gently. */
private fun smoothStep(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
