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
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.AnnotatedString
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
import kotlin.math.roundToInt

/** A light card: the cover on top, the chosen lyrics in bold, then the song, artist and app. */
internal fun renderClassicCardLyricsPoster(
    lyrics: String,
    title: String,
    artist: String,
    appName: String,
    artwork: ImageBitmap?,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    layoutDirection: LayoutDirection,
    sizePx: Int,
    aspect: Float,
): ImageBitmap {
    val bitmap = ImageBitmap(sizePx, (sizePx * aspect).roundToInt())
    val scale = sizePx / 340f
    val density = Density(scale, fontScale = 1f)
    val contentScale = style.contentScale.coerceIn(0.6f, 1.2f)
    val height = 340f * aspect
    val ink = Color(0xFF111114)
    val secondary = Color(0xFF6B6B72)
    val tertiary = Color(0xFFA0A0A8)
    val cardWidth = 340f * 0.8f * contentScale
    val cardLeft = (340f - cardWidth) / 2f
    val pad = 16f * contentScale
    val gap = 12f * contentScale
    val footer = 46f * contentScale
    val coverSide = if (artwork != null) cardWidth - 2f * pad else 0f
    val textWidth = ((cardWidth - 2f * pad) * scale).coerceAtLeast(1f)
    val textAreaMax = ((height * 0.9f - (pad + (if (artwork != null) coverSide + gap else 0f) + gap + footer + pad)) * scale).coerceAtLeast(40f * scale)
    val family = style.fontFamilyOverride ?: style.font.family

    fun measureLyrics(size: Float) =
        textMeasurer.measure(
            AnnotatedString(lyrics),
            style =
                TextStyle(
                    color = ink,
                    fontWeight = style.weight?.fontWeight ?: FontWeight.Bold,
                    fontFamily = family,
                    textAlign = TextAlign.Start,
                    fontSize = size.sp,
                    lineHeight = (size * 1.22f).sp,
                ),
            constraints = Constraints(minWidth = textWidth.toInt(), maxWidth = textWidth.toInt()),
            density = density,
            layoutDirection = layoutDirection,
        )
    val fit = fitLyricsImageText(textAreaMax, style.textScale, maxFontSize = 24f) { measureLyrics(it).size.height.toFloat() }
    val lyricsLayout = measureLyrics(fit.fontSize)
    val lyricsHeight = lyricsLayout.size.height * fit.drawScale / scale
    val cardHeight = pad + (if (artwork != null) coverSide + gap else 0f) + lyricsHeight + gap + footer + pad
    val cardTop = (height - cardHeight) / 2f

    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        drawRect(style.backgroundColor)
        when (style.background) {
            LyricsImageBackground.SOLID -> {
                Unit
            }

            LyricsImageBackground.BLUR, LyricsImageBackground.GLASS -> {
                blurredArtwork?.let {
                    drawImage(
                        it,
                        dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                        filterQuality = FilterQuality.High,
                        colorFilter = ArtworkBackdropFilter,
                    )
                    drawRect(Color.Black.copy(alpha = 0.18f))
                }
            }

            LyricsImageBackground.GRADIENT -> {
                val custom = style.customGradient
                if (custom != null) {
                    drawPosterGradient(custom)
                } else {
                    val colors = palette.firstOrNull()?.let(::getGradientColors) ?: listOf(style.backgroundColor, style.backgroundColor)
                    drawRect(Brush.linearGradient(colors))
                }
                drawRect(Color.Black.copy(alpha = 0.2f))
            }
        }
        val radius = CornerRadius(20f * scale)
        val left = cardLeft * scale
        val top = cardTop * scale
        drawRoundRect(Color.Black.copy(alpha = 0.16f), Offset(left, top + 5f * scale), Size(cardWidth * scale, cardHeight * scale), radius)
        drawRoundRect(Color.White.copy(alpha = 0.97f), Offset(left, top), Size(cardWidth * scale, cardHeight * scale), radius)

        var y = cardTop + pad
        artwork?.let {
            val side = coverSide * scale
            val topLeft = Offset((cardLeft + pad) * scale, y * scale)
            val clip = Path().apply { addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + side, topLeft.y + side, CornerRadius(10 * scale))) }
            clipPath(clip) { drawCover(it, topLeft, side) }
            y += coverSide + gap
        }
        val textLeft = (cardLeft + pad) * scale
        clipRect(textLeft, y * scale, textLeft + textWidth, (y + lyricsHeight) * scale) {
            translate(textLeft, y * scale) { scale(fit.drawScale, pivot = Offset.Zero) { drawText(lyricsLayout) } }
        }
        y += lyricsHeight + gap

        fun label(
            text: String,
            offset: Float,
            fontSize: Float,
            color: Color,
            weight: FontWeight,
        ) {
            val measured =
                textMeasurer.measure(
                    text,
                    style = TextStyle(color = color, fontSize = fontSize.sp, fontWeight = weight, fontFamily = family, textAlign = TextAlign.Start),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(minWidth = 0, maxWidth = textWidth.toInt()),
                    density = density,
                    layoutDirection = layoutDirection,
                )
            drawText(measured, topLeft = Offset(textLeft, (y + offset) * scale))
        }
        label(title, 0f, 15f * contentScale, ink, FontWeight.Bold)
        label(artist, 16f * contentScale, 13f * contentScale, secondary, FontWeight.Normal)
        label(appName, 32f * contentScale, 11f * contentScale, tertiary, FontWeight.Medium)
    }
    return bitmap
}
