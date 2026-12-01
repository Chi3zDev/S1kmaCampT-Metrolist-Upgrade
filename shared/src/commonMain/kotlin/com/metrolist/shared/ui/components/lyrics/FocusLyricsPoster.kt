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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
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

/** The lyrics fill the whole poster; the song and the app sit quietly at the edges. Works at any aspect ratio. */
internal fun renderFocusLyricsPoster(
    lyrics: String,
    title: String,
    artist: String,
    appName: String,
    artwork: ImageBitmap?,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    logo: Painter,
    layoutDirection: LayoutDirection,
    sizePx: Int,
    aspect: Float,
    square: Boolean,
): ImageBitmap {
    val bitmap = ImageBitmap(sizePx, (sizePx * aspect).roundToInt())
    val scale = sizePx / 340f
    val density = Density(scale, fontScale = 1f)
    val contentScale = style.contentScale.coerceIn(0.6f, 1.35f)
    val height = 340f * aspect
    val padding = 28f * contentScale
    val footerSize = 40f * contentScale
    val lyricsTop = padding + 22f * contentScale
    val lyricsBottom = height - padding - footerSize - 14f * contentScale
    val textWidth = ((340f - 2f * padding) * scale).coerceAtLeast(1f)
    val textHeight = ((lyricsBottom - lyricsTop) * scale).coerceAtLeast(1f)
    val textStyle =
        TextStyle(
            color = style.textColor,
            fontWeight = style.weight?.fontWeight ?: FontWeight.Bold,
            fontFamily = style.fontFamilyOverride ?: style.font.family,
            textAlign = style.alignment,
        )

    fun measureLyrics(size: Float) =
        textMeasurer.measure(
            AnnotatedString(lyrics).dimAfter(style.revealedChars, style.textColor.copy(alpha = style.textColor.alpha * 0.35f)),
            style = textStyle.copy(fontSize = size.sp, lineHeight = (size * 1.25f).sp),
            constraints = Constraints(minWidth = textWidth.toInt(), maxWidth = textWidth.toInt()),
            density = density,
            layoutDirection = layoutDirection,
        )
    val fit = fitLyricsImageText(textHeight, style.textScale, maxFontSize = 44f) { measureLyrics(it).size.height.toFloat() }
    val lyricsLayout = measureLyrics(fit.fontSize)
    val renderedHeight = lyricsLayout.size.height * fit.drawScale

    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        val frame = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(if (square && !style.flatFrame) 20 * scale else 0f))) }
        clipPath(frame) {
            drawRect(style.backgroundColor)
            when (style.background) {
                LyricsImageBackground.SOLID -> {
                    Unit
                }

                LyricsImageBackground.BLUR, LyricsImageBackground.GLASS -> {
                    blurredArtwork?.let {
                        drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High)
                        drawRect(Color.Black.copy(alpha = if (style.background == LyricsImageBackground.GLASS) 0.65f else 0.55f))
                    }
                }

                LyricsImageBackground.GRADIENT -> {
                    val colors = palette.firstOrNull()?.let(::getGradientColors) ?: listOf(style.backgroundColor, style.backgroundColor)
                    drawRect(Brush.linearGradient(colors))
                    drawRect(Color.Black.copy(alpha = 0.55f))
                }
            }

            fun label(
                text: String,
                x: Float,
                y: Float,
                fontSize: Float,
                color: Color,
                maxWidth: Float,
            ) {
                val measured =
                    textMeasurer.measure(
                        text,
                        style = TextStyle(color = color, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Start),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(minWidth = 0, maxWidth = (maxWidth * scale).toInt().coerceAtLeast(1)),
                        density = density,
                        layoutDirection = layoutDirection,
                    )
                drawText(measured, topLeft = Offset(x * scale, y * scale))
            }

            val badge = 14f * contentScale
            translate(padding * scale, padding * scale) {
                with(logo) { draw(Size(badge * scale, badge * scale), colorFilter = ColorFilter.tint(style.secondaryColor)) }
            }
            label(appName, padding + badge + 6f * contentScale, padding + 1f * contentScale, 11f * contentScale, style.secondaryColor, 200f)

            val textLeft = padding * scale
            val textTop = lyricsTop * scale + (textHeight - renderedHeight) / 2f
            val textX = textLeft + lyricsPosterScaleOffset(style.alignment, layoutDirection, textWidth, fit.drawScale)
            clipRect(textLeft, lyricsTop * scale, textLeft + textWidth, lyricsTop * scale + textHeight) {
                translate(textX, textTop) { scale(fit.drawScale, pivot = Offset.Zero) { drawText(lyricsLayout) } }
            }

            val footerTop = height - padding - footerSize
            var headerX = padding
            artwork?.let {
                val topLeft = Offset(padding * scale, footerTop * scale)
                val side = footerSize * scale
                val clip =
                    Path().apply {
                        addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + side, topLeft.y + side, CornerRadius(10 * scale)))
                    }
                clipPath(clip) { drawCover(it, topLeft, side) }
                headerX += footerSize + 10f * contentScale
            }
            val headerWidth = 340f - padding - headerX
            label(title, headerX, footerTop + 4f * contentScale, 15f * contentScale, style.textColor, headerWidth)
            label(artist, headerX, footerTop + 23f * contentScale, 12f * contentScale, style.secondaryColor, headerWidth)
        }
    }
    return bitmap
}
