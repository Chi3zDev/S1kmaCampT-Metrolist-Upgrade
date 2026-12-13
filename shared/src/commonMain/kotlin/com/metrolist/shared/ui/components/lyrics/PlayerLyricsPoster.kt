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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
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

/** A now-playing card: artwork, song, the chosen lyrics and player controls. Needs a portrait or square canvas. */
internal fun renderPlayerLyricsPoster(
    lyrics: String,
    title: String,
    artist: String,
    artwork: ImageBitmap?,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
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
    val cardWidth = 340f * 0.9f * contentScale.coerceAtMost(1.05f)
    val cardLeft = (340f - cardWidth) / 2f
    val inner = 16f * contentScale
    val textWidth = ((cardWidth - 2f * inner) * scale).coerceAtLeast(1f)
    val artSide = if (artwork != null) minOf(cardWidth - 2f * inner, height * 0.34f) else 0f
    val titleHeight = 20f * contentScale
    val artistHeight = 16f * contentScale
    val controlsHeight = 34f * contentScale
    val volumeHeight = 22f * contentScale
    val pillHeight = if (style.deviceLabel != null) 32f * contentScale else 0f
    val gap = 10f * contentScale
    val showProgress = style.songPositionMs != null && (style.songDurationMs ?: 0L) > 0L
    val progressHeight = if (showProgress) 22f * contentScale else 0f
    val fixed =
        inner + (if (artwork != null) artSide + gap else 0f) + titleHeight + artistHeight + gap + gap + progressHeight + controlsHeight + volumeHeight + pillHeight + inner
    val lyricsMax = ((height * 0.92f - fixed) * scale).coerceAtLeast(40f * scale)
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
    val fit = fitLyricsImageText(lyricsMax, style.textScale, maxFontSize = 22f) { measureLyrics(it).size.height.toFloat() }
    val lyricsLayout = measureLyrics(fit.fontSize)
    val lyricsHeight = lyricsLayout.size.height * fit.drawScale / scale
    val cardHeight = fixed + lyricsHeight
    val cardTop = (height - cardHeight) / 2f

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
                    val colors = palette.firstOrNull()?.let(::getGradientColors) ?: listOf(style.backgroundColor, style.backgroundColor)
                    drawRect(Brush.linearGradient(colors))
                    drawRect(Color.Black.copy(alpha = 0.3f))
                }
            }

            val light = style.textColor.luminance() < 0.5f
            val card = RoundRect(cardLeft * scale, cardTop * scale, (cardLeft + cardWidth) * scale, (cardTop + cardHeight) * scale, CornerRadius(34f * scale))
            val cardPath = Path().apply { addRoundRect(card) }
            drawPath(cardPath, if (light) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.38f))
            drawPath(cardPath, style.textColor.copy(alpha = 0.18f), style = Stroke(scale))

            fun label(
                text: String,
                y: Float,
                fontSize: Float,
                color: Color,
            ) {
                val measured =
                    textMeasurer.measure(
                        text,
                        style = TextStyle(color = color, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Start),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(minWidth = 0, maxWidth = textWidth.toInt()),
                        density = density,
                        layoutDirection = layoutDirection,
                    )
                drawText(measured, topLeft = Offset((cardLeft + inner) * scale, y * scale))
            }

            var y = cardTop + inner
            artwork?.let {
                val side = artSide * scale
                val topLeft = Offset((cardLeft + (cardWidth - artSide) / 2f) * scale, y * scale)
                val clip = Path().apply { addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + side, topLeft.y + side, CornerRadius(14 * scale))) }
                clipPath(clip) { drawCover(it, topLeft, side) }
                y += artSide + gap
            }
            label(title, y, 17f * contentScale, style.textColor)
            y += titleHeight
            label(artist, y, 14f * contentScale, style.secondaryColor)
            y += artistHeight + gap

            val textLeft = (cardLeft + inner) * scale
            val textX = textLeft + lyricsPosterScaleOffset(style.alignment, layoutDirection, textWidth, fit.drawScale)
            clipRect(textLeft, y * scale, textLeft + textWidth, (y + lyricsHeight) * scale) {
                translate(textX, y * scale) { scale(fit.drawScale, pivot = Offset.Zero) { drawText(lyricsLayout) } }
            }
            y += lyricsHeight + gap

            if (showProgress) {
                val duration = (style.songDurationMs ?: 1L).coerceAtLeast(1L)
                val position = (style.songPositionMs ?: 0L).coerceIn(0L, duration)
                val trackLeft = (cardLeft + inner) * scale
                val trackWidth = (cardWidth - 2f * inner) * scale
                val trackTop = (y + 3f * contentScale) * scale
                val trackHeight = 4f * contentScale * scale
                drawRoundRect(style.textColor.copy(alpha = 0.25f), Offset(trackLeft, trackTop), Size(trackWidth, trackHeight), CornerRadius(trackHeight / 2f))
                drawRoundRect(
                    style.textColor,
                    Offset(trackLeft, trackTop),
                    Size(trackWidth * (position.toFloat() / duration), trackHeight),
                    CornerRadius(trackHeight / 2f),
                )

                fun clock(ms: Long) = "${ms / 60_000L}:${(ms / 1000L % 60L).toString().padStart(2, '0')}"
                val timeStyle = TextStyle(color = style.secondaryColor, fontSize = (10f * contentScale).sp, fontWeight = FontWeight.Medium)
                val elapsedLabel = textMeasurer.measure(clock(position), style = timeStyle, density = density, layoutDirection = layoutDirection)
                val remainingLabel =
                    textMeasurer.measure("-" + clock(duration - position), style = timeStyle, density = density, layoutDirection = layoutDirection)
                val timeTop = (y + 10f * contentScale) * scale
                drawText(elapsedLabel, topLeft = Offset(trackLeft, timeTop))
                drawText(remainingLabel, topLeft = Offset(trackLeft + trackWidth - remainingLabel.size.width, timeTop))
                y += progressHeight
            }

            // Decorative transport controls, centered in the card.
            val centerX = (cardLeft + cardWidth / 2f) * scale
            val centerY = (y + controlsHeight / 2f) * scale
            val unit = 8f * contentScale * scale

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
            // Rewind and fast-forward are drawn as double triangles, like the iOS media card.
            triangle(centerX - 7.2f * unit, false)
            triangle(centerX - 5.4f * unit, false)
            triangle(centerX + 5.4f * unit, true)
            triangle(centerX + 7.2f * unit, true)
            val barWidth = unit * 0.7f
            drawRoundRect(
                style.textColor,
                Offset(centerX - unit * 1.05f, centerY - unit * 1.5f),
                Size(barWidth, unit * 3f),
                CornerRadius(barWidth / 2f),
            )
            drawRoundRect(
                style.textColor,
                Offset(centerX + unit * 0.35f, centerY - unit * 1.5f),
                Size(barWidth, unit * 3f),
                CornerRadius(barWidth / 2f),
            )
            y += controlsHeight

            // Decorative volume row: a quieter and a louder speaker around a short track.
            val volumeLeft = (cardLeft + inner) * scale
            val volumeWidth = (cardWidth - 2f * inner) * scale
            val volumeY = (y + volumeHeight / 2f) * scale
            val speaker = 3.2f * contentScale * scale
            val volumeTrackLeft = volumeLeft + speaker * 4f
            val volumeTrackWidth = volumeWidth - speaker * 8f
            val volumeTrackHeight = 3f * contentScale * scale
            drawRoundRect(
                style.textColor.copy(alpha = 0.25f),
                Offset(volumeTrackLeft, volumeY - volumeTrackHeight / 2f),
                Size(volumeTrackWidth, volumeTrackHeight),
                CornerRadius(volumeTrackHeight / 2f),
            )
            drawRoundRect(
                style.secondaryColor,
                Offset(volumeTrackLeft, volumeY - volumeTrackHeight / 2f),
                Size(volumeTrackWidth * 0.35f, volumeTrackHeight),
                CornerRadius(volumeTrackHeight / 2f),
            )

            fun speakerIcon(
                left: Float,
                size: Float,
            ) {
                val path =
                    Path().apply {
                        moveTo(left, volumeY - size * 0.45f)
                        lineTo(left + size * 0.7f, volumeY - size * 0.45f)
                        lineTo(left + size * 1.5f, volumeY - size * 1.1f)
                        lineTo(left + size * 1.5f, volumeY + size * 1.1f)
                        lineTo(left + size * 0.7f, volumeY + size * 0.45f)
                        lineTo(left, volumeY + size * 0.45f)
                        close()
                    }
                drawPath(path, style.secondaryColor)
            }
            speakerIcon(volumeLeft, speaker)
            speakerIcon(volumeLeft + volumeWidth - speaker * 1.6f, speaker * 1.1f)
            y += volumeHeight
            style.deviceLabel?.let {
                drawDevicePill(style, textMeasurer, density, layoutDirection, it, (cardLeft + cardWidth / 2f) * scale, (y + 6f * contentScale) * scale, scale)
            }
        }
    }
    return bitmap
}
