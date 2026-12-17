/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import com.materialkolor.quantize.QuantizerCelebi
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.ui.theme.toHsv
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Glass cards and the Player poster always sit on a dark scrim; the classic poster follows its background. */
internal fun lyricsPosterTextColor(
    posterStyle: LyricsPosterStyle,
    plainBackground: Boolean,
    luminance: Float,
): Color =
    if (posterStyle != LyricsPosterStyle.GLASS_CARD && posterStyle != LyricsPosterStyle.PLAYER && plainBackground && luminance > 0.4f) Color.Black else Color.White

/** Draws everything after the first [revealedChars] characters faint, as a sing-along does for words still to come. */
internal fun AnnotatedString.dimAfter(
    revealedChars: Int?,
    color: Color,
): AnnotatedString {
    val start = revealedChars?.coerceIn(0, text.length) ?: return this
    if (start >= text.length) return this
    return AnnotatedString(text, spanStyles + AnnotatedString.Range(SpanStyle(color = color), start, text.length), paragraphStyles)
}

/** Lines already sung are drawn softer, the one being sung is brightest and the rest are faint. */
internal fun AnnotatedString.revealed(style: LyricsImageStyle): AnnotatedString {
    val color = style.textColor
    val past = style.activeFrom?.coerceIn(0, text.length)?.takeIf { it > 0 }
    val softened =
        if (past == null) {
            this
        } else {
            AnnotatedString(text, spanStyles + AnnotatedString.Range(SpanStyle(color = color.copy(alpha = color.alpha * 0.6f)), 0, past), paragraphStyles)
        }
    return softened.dimAfter(style.revealedChars, color.copy(alpha = color.alpha * 0.35f))
}

internal fun lyricsPosterScaleOffset(
    alignment: TextAlign,
    direction: LayoutDirection,
    width: Float,
    drawScale: Float,
): Float {
    val remaining = (width * (1f - drawScale)).coerceAtLeast(0f)
    return when (alignment) {
        TextAlign.Left -> 0f
        TextAlign.Right -> remaining
        TextAlign.Start -> if (direction == LayoutDirection.Rtl) remaining else 0f
        TextAlign.End -> if (direction == LayoutDirection.Rtl) 0f else remaining
        else -> remaining / 2f
    }
}

internal const val LYRICS_SHARE_LINE_LIMIT = 8

internal fun toggleLyricsShareLine(
    selected: Set<Int>,
    index: Int,
): Set<Int> =
    when {
        selected.isEmpty() -> setOf(index)

        index in selected && (index == selected.minOrNull() || index == selected.maxOrNull()) -> selected - index

        index !in selected && selected.size < LYRICS_SHARE_LINE_LIMIT &&
            (index == selected.minOrNull()!! - 1 || index == selected.maxOrNull()!! + 1) -> selected + index

        else -> selected
    }

internal fun selectedLyricsText(
    lyrics: List<LyricsEntry>,
    selected: Set<Int>,
): String =
    selected
        .sorted()
        .mapNotNull { index ->
            lyrics.getOrNull(index)?.let { entry ->
                val mainText = entry.text.takeIf { !entry.isBackground && it.isNotBlank() }
                val backgroundText =
                    listOfNotNull(
                        entry.text
                            .takeIf { entry.isBackground && it.isNotBlank() }
                            ?.trim()
                            ?.removeSurrounding("(", ")"),
                        entry.backgroundText
                            ?.takeIf(String::isNotBlank)
                            ?.trim()
                            ?.removeSurrounding("(", ")"),
                        entry.words?.backgroundText(),
                    ).distinctBy(::normalizeBackgroundText)
                        .joinToString(" ")
                        .takeIf(String::isNotBlank)
                listOfNotNull(mainText, backgroundText?.let { "($it)" }).joinToString(" ").takeIf(String::isNotBlank)
            }
        }.joinToString("\n")

internal fun lyricsArtworkPalette(pixels: IntArray): List<Color> =
    QuantizerCelebi
        .quantize(pixels.filter { it ushr 24 >= 128 }.toIntArray(), 16)
        .entries
        .sortedByDescending { it.value }
        .map { Color(it.key) }
        .filter { it.toHsv()[1] > 0.2f }
        .take(5)

internal fun blurLyricsArtwork(
    pixels: IntArray,
    width: Int,
    height: Int,
    radius: Int,
): IntArray {
    require(width > 0 && height > 0 && pixels.size == width * height && radius >= 0)
    var source = pixels.copyOf()
    for (horizontal in listOf(true, false)) {
        val output = IntArray(source.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var red = 0
                var green = 0
                var blue = 0
                for (offset in -radius..radius) {
                    val sx = if (horizontal) (x + offset).coerceIn(0, width - 1) else x
                    val sy = if (horizontal) y else (y + offset).coerceIn(0, height - 1)
                    val color = source[sy * width + sx]
                    red += color ushr 16 and 255
                    green += color ushr 8 and 255
                    blue += color and 255
                }
                val count = radius * 2 + 1
                output[y * width + x] = (255 shl 24) or ((red / count) shl 16) or ((green / count) shl 8) or (blue / count)
            }
        }
        source = output
    }
    return source
}

internal data class LyricsImageLayout(
    val contentScale: Float,
    val story: Boolean = false,
    val canvasHeight: Float = 340f,
) {
    val padding = 28f * contentScale
    val artworkSize = 64f * contentScale
    val artworkX = if (story) padding + 18f * contentScale else padding
    val cardTop = if (story) 30f else 0f
    val artworkTop = if (story) maxOf(48f * contentScale, cardTop + 8f * contentScale) else padding
    val titleTop = if (story) 58f * contentScale else 34f * contentScale
    val artistTop = if (story) 84f * contentScale else 63f * contentScale
    val lyricsTop = if (story) 138f * contentScale else 110f * contentScale
    val footerTop = if (story) 544f else canvasHeight - 72f * contentScale
    val lyricsWidth = 340f - 2f * padding
    val lyricsHeight = footerTop - (if (story) 10f else 12f * contentScale) - lyricsTop
}

internal fun lyricsImageLayout(
    contentScale: Float,
    story: Boolean = false,
    canvasHeight: Float = 340f,
): LyricsImageLayout = LyricsImageLayout(contentScale.coerceIn(0.6f, 1.35f), story, canvasHeight)

internal data class LyricsTextFit(
    val fontSize: Float,
    val drawScale: Float,
)

internal fun fitLyricsImageText(
    height: Float,
    textScale: Float,
    maxFontSize: Float = 50f,
    measureHeight: (Float) -> Float,
): LyricsTextFit {
    fun fit(maximum: Float): Float {
        var low = 0.25f
        var high = maximum.coerceAtLeast(low)
        repeat(16) {
            val mid = (low + high) / 2f
            if (measureHeight(mid) <= height) low = mid else high = mid
        }
        return low
    }
    val automatic = fit(maxFontSize)
    val requested = automatic * textScale.coerceIn(0.5f, 2f)
    val fontSize = if (requested <= automatic) requested else fit(requested)
    return LyricsTextFit(fontSize, (height / measureHeight(fontSize).coerceAtLeast(1f)).coerceAtMost(1f))
}

@Serializable
private data class StoredLyricsImageStyle(
    val background: String,
    val backgroundColor: Int,
    val textColor: Int,
    val secondaryColor: Int,
    val textScale: Float,
    val contentScale: Float,
    val font: String = "SANS",
    val posterStyle: String = "CLASSIC",
    val weight: String? = null,
)

internal fun LyricsImageStyle.encodeForStorage(): String =
    Json.encodeToString(
        StoredLyricsImageStyle(
            background.name,
            backgroundColor.toArgb(),
            textColor.toArgb(),
            secondaryColor.toArgb(),
            textScale,
            contentScale,
            font.name,
            posterStyle.name,
            weight?.name,
        ),
    )

internal fun decodeLyricsImageStyle(
    stored: String,
    alignment: TextAlign,
): LyricsImageStyle =
    runCatching {
        val style = Json.decodeFromString<StoredLyricsImageStyle>(stored)
        val posterStyle = LyricsPosterStyle.entries.firstOrNull { it.name == style.posterStyle } ?: LyricsPosterStyle.CLASSIC
        LyricsImageStyle(
            background = LyricsImageBackground.valueOf(style.background),
            backgroundColor = Color(style.backgroundColor),
            textColor = Color(style.textColor),
            secondaryColor = Color(style.secondaryColor),
            // The card styles are always left-aligned, whatever the lyrics screen's text position is.
            alignment = if (posterStyle == LyricsPosterStyle.GLASS_CARD || posterStyle == LyricsPosterStyle.PLAYER) TextAlign.Start else alignment,
            textScale = style.textScale.takeIf { it.isFinite() }?.coerceIn(0.5f, 2f) ?: 1f,
            contentScale = style.contentScale.takeIf { it.isFinite() }?.coerceIn(0.6f, 1.35f) ?: 1f,
            font = LyricsPosterFont.entries.firstOrNull { it.name == style.font } ?: LyricsPosterFont.SANS,
            posterStyle = posterStyle,
            weight = LyricsPosterWeight.entries.firstOrNull { it.name == style.weight },
        )
    }.getOrDefault(LyricsImageStyle(alignment = alignment))
