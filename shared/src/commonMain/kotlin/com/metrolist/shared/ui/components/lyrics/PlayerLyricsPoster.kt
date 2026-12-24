/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** A now-playing card: artwork, song, the chosen lyrics and player controls. */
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
    equalizerPhase: Float? = null,
): ImageBitmap {
    val bitmap = ImageBitmap(sizePx, (sizePx * aspect).roundToInt())
    val scale = sizePx / 340f
    val density = Density(scale, fontScale = 1f)
    val height = 340f * aspect
    val textStyle =
        TextStyle(
            color = style.textColor,
            fontWeight = style.weight?.fontWeight ?: FontWeight.Bold,
            fontFamily = style.fontFamilyOverride ?: style.font.family,
            textAlign = TextAlign.Start,
        )

    fun measureLyrics(
        size: Float,
        widthPx: Int,
    ) = textMeasurer.measure(
        AnnotatedString(lyrics).revealed(style),
        style = textStyle.copy(fontSize = size.sp, lineHeight = (size * 1.25f).sp),
        constraints = Constraints(minWidth = widthPx, maxWidth = widthPx),
        density = density,
        layoutDirection = layoutDirection,
    )

    var fitted = LyricsTextFit(1f, 1f)
    val layout =
        mediaCardLayout(340f, height, artwork != null, style.deviceLabel != null, style.contentScale) { width, maxHeight, natural ->
            if (lyrics.isBlank()) return@mediaCardLayout MediaCardLyricsFit(1f, 0f)
            val widthPx = (width * scale).toInt().coerceAtLeast(1)
            val fit = fitLyricsImageText(maxHeight * scale, style.textScale, maxFontSize = natural) { measureLyrics(it, widthPx).size.height.toFloat() }
            fitted = fit
            MediaCardLyricsFit(fit.fontSize, measureLyrics(fit.fontSize, widthPx).size.height * fit.drawScale / scale)
        }
    val style = style.copy(glassLayer = mediaCardGlassLayer(style, blurredArtwork, palette, layout, scale, bitmap.width, bitmap.height, layoutDirection))
    val lyricsLayout = measureLyrics(fitted.fontSize, (layout.lyrics.width * scale).toInt().coerceAtLeast(1))
    val duration = style.songDurationMs?.takeIf { it > 0L }
    val position = (style.songPositionMs ?: 0L).coerceIn(0L, duration ?: 0L)

    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        val frame = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(if (square && !style.flatFrame) 20 * scale else 0f))) }
        clipPath(frame) {
            drawMediaCardBackdrop(style, blurredArtwork, palette)
            val placement = style.cardTransform?.takeUnless { it.isIdentity }
            val cardCentre = Offset(layout.card.center.x * scale, layout.card.center.y * scale)
            withTransform({
                if (placement != null) {
                    translate(placement.offsetX * size.width, placement.offsetY * size.height)
                    rotate(placement.rotation, cardCentre)
                    this.scale(placement.scale, cardCentre)
                    if (placement.tiltX != 0f || placement.tiltY != 0f) {
                        transform(cardTiltMatrix(placement.tiltX, placement.tiltY, cardCentre, max(size.width, size.height) * CARD_TILT_DISTANCE))
                    }
                }
            }) {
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
                    progress = if (duration != null) position.toFloat() / duration else 0.35f,
                    elapsedLabel = duration?.let { clockLabel(position) },
                    remainingLabel = duration?.let { "-" + clockLabel(it - position) },
                    equalizerPhase = equalizerPhase,
                    backdrop = blurredArtwork,
                )
                if (lyrics.isNotBlank()) {
                    val box = layout.lyrics
                    clipRect(box.left * scale, box.top * scale, box.right * scale, box.bottom * scale) {
                        translate(box.left * scale, box.top * scale) { scale(fitted.drawScale, pivot = Offset.Zero) { drawText(lyricsLayout) } }
                    }
                }
            }
        }
    }
    return bitmap
}

private const val CARD_TILT_DISTANCE = 2.6f

/**
 * Leans a flat card in 3D around [centre] and projects it with a viewer [distance] away, as the 3x3 matrix the drawing
 * backends can apply to flat content. Positive [tiltX] turns the right edge away, positive [tiltY] the top edge.
 */
internal fun cardTiltMatrix(
    tiltX: Float,
    tiltY: Float,
    centre: Offset,
    distance: Float,
): Matrix {
    val theta = tiltX * PI.toFloat() / 180f
    val phi = tiltY * PI.toFloat() / 180f
    val sinT = sin(theta)
    val cosT = cos(theta)
    val sinP = sin(phi)
    val cosP = cos(phi)
    // Rows of the projection of the point (x, y, 0) after turning it by theta around y and by phi around x.
    val m =
        floatArrayOf(
            cosT, 0f, 0f,
            sinT * sinP, cosP, 0f,
            sinT * cosP / distance, -sinP / distance, 1f,
        )
    // Shift to the centre before and back after: result = T(centre) * m * T(-centre).
    val tx = centre.x
    val ty = centre.y
    val h = FloatArray(9)
    for (r in 0 until 3) {
        h[r * 3] = m[r * 3]
        h[r * 3 + 1] = m[r * 3 + 1]
        h[r * 3 + 2] = m[r * 3 + 2] - m[r * 3] * tx - m[r * 3 + 1] * ty
    }
    val out = FloatArray(9)
    for (c in 0 until 3) {
        out[c] = h[c] + tx * h[6 + c]
        out[3 + c] = h[3 + c] + ty * h[6 + c]
        out[6 + c] = h[6 + c]
    }
    val values = FloatArray(16)
    values[0] = out[0]
    values[1] = out[3]
    values[3] = out[6]
    values[4] = out[1]
    values[5] = out[4]
    values[7] = out[7]
    values[10] = 1f
    values[12] = out[2]
    values[13] = out[5]
    values[15] = out[8]
    return Matrix(values)
}

internal fun clockLabel(ms: Long): String = "${ms / 60_000L}:${(ms / 1000L % 60L).toString().padStart(2, '0')}"
