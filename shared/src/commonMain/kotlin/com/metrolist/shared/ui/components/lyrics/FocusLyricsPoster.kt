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
import androidx.compose.ui.graphics.luminance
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
    val headerHeight = 48f * contentScale
    val lyricsTop = padding + headerHeight + 18f * contentScale
    val lyricsBottom = height - padding - 22f * contentScale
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
            AnnotatedString(lyrics).revealed(style),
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
                        drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High, colorFilter = ArtworkBackdropFilter)
                        drawRect(Color.Black.copy(alpha = if (style.background == LyricsImageBackground.GLASS) 0.36f else 0.28f))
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
                    drawRect(Color.Black.copy(alpha = 0.3f))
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
            val brandTop = height - padding - badge
            translate(padding * scale, brandTop * scale) {
                with(logo) { draw(Size(badge * scale, badge * scale), colorFilter = ColorFilter.tint(style.secondaryColor)) }
            }
            label(appName, padding + badge + 6f * contentScale, brandTop + 1f * contentScale, 11f * contentScale, style.secondaryColor, 200f)

            val textLeft = padding * scale
            val textTop = lyricsTop * scale + (textHeight - renderedHeight) / 2f
            val textX = textLeft + lyricsPosterScaleOffset(style.alignment, layoutDirection, textWidth, fit.drawScale)
            clipRect(textLeft, lyricsTop * scale, textLeft + textWidth, lyricsTop * scale + textHeight) {
                translate(textX, textTop) { scale(fit.drawScale, pivot = Offset.Zero) { drawText(lyricsLayout) } }
            }

            // Song header at the top, like the iOS lyrics view: a translucent bar with the cover and names.
            val barLeft = padding * scale
            val barTop = padding * scale
            val barWidth = (340f - 2f * padding) * scale
            val barHeight = headerHeight * scale
            val dark = style.textColor.luminance() < 0.5f
            drawRoundRect(
                if (dark) Color.White.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.14f),
                Offset(barLeft, barTop),
                Size(barWidth, barHeight),
                CornerRadius(14f * scale),
            )
            val coverSide = headerHeight - 12f * contentScale
            var headerX = padding + 6f * contentScale
            artwork?.let {
                val topLeft = Offset(headerX * scale, (padding + 6f * contentScale) * scale)
                val side = coverSide * scale
                val clip = Path().apply { addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + side, topLeft.y + side, CornerRadius(8 * scale))) }
                clipPath(clip) { drawCover(it, topLeft, side) }
                headerX += coverSide + 10f * contentScale
            }
            val headerWidth = 340f - padding - 8f * contentScale - headerX
            label(title, headerX, padding + 7f * contentScale, 14f * contentScale, style.textColor, headerWidth)
            label(artist, headerX, padding + 25f * contentScale, 12f * contentScale, style.secondaryColor, headerWidth)
        }
    }
    return bitmap
}
