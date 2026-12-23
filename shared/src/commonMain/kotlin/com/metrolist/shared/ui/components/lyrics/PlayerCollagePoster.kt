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
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** How the posters of several songs sit on the player poster. */
internal enum class PosterCollageTemplate { LIST, GRID, STACK, FEATURE }

/** One song of the player poster, with its cover when it has been loaded. */
internal data class PosterCollageTrack(
    val title: String,
    val artist: String,
    val artwork: ImageBitmap?,
)

private const val POSTER_WIDTH = 340f

/** The player poster of two to six songs, laid out by [template] over the same backdrops as the one-song poster. */
internal fun renderPlayerCollagePoster(
    tracks: List<PosterCollageTrack>,
    template: PosterCollageTemplate,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    layoutDirection: LayoutDirection,
    sizePx: Int,
    aspect: Float,
): ImageBitmap {
    val bitmap = ImageBitmap(sizePx, (sizePx * aspect).roundToInt())
    val unit = sizePx / POSTER_WIDTH
    val density = Density(unit, fontScale = 1f)
    val height = POSTER_WIDTH * aspect
    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        drawMediaCardBackdrop(style, blurredArtwork, palette)
        val placement = style.cardTransform?.takeUnless { it.isIdentity }
        val centre = Offset(size.width / 2f, size.height / 2f)
        withTransform({
            if (placement != null) {
                translate(placement.offsetX * size.width, placement.offsetY * size.height)
                rotate(placement.rotation, centre)
                this.scale(placement.scale, centre)
            }
        }) {
            val painter = CollagePainter(this, unit, style, textMeasurer, density, layoutDirection)
            val area = Rect(16f, 40f, POSTER_WIDTH - 16f, height - 40f)
            when (template) {
                PosterCollageTemplate.LIST -> painter.list(tracks, area)
                PosterCollageTemplate.GRID -> painter.grid(tracks, area)
                PosterCollageTemplate.STACK -> painter.stack(tracks, area)
                PosterCollageTemplate.FEATURE -> painter.feature(tracks, area)
            }
        }
    }
    return bitmap
}

/** Draws in poster units (340 wide); [unit] turns them into pixels. */
private class CollagePainter(
    private val scope: DrawScope,
    private val unit: Float,
    private val style: LyricsImageStyle,
    private val measurer: TextMeasurer,
    private val textDensity: Density,
    private val direction: LayoutDirection,
) {
    private val ink = style.textColor
    private val dim = style.textColor.copy(alpha = style.textColor.alpha * 0.6f)
    private val darkText = ink.luminance() < 0.5f

    private fun rect(r: Rect) = Rect(r.left * unit, r.top * unit, r.right * unit, r.bottom * unit)

    private fun roundPath(
        r: Rect,
        radius: Float,
    ) = Path().apply { addRoundRect(RoundRect(rect(r), CornerRadius(radius * unit))) }

    /** A card in the look of the chosen background, the same family as the media card of the one-song poster. */
    private fun panel(
        r: Rect,
        radius: Float,
    ) = with(scope) {
        val path = roundPath(r, radius)
        val px = rect(r)
        // A soft contact shadow under the card.
        repeat(3) { i ->
            val grow = (i + 1) * 2.5f * unit
            drawRoundRect(
                Color.Black.copy(alpha = 0.05f),
                Offset(px.left - grow, px.top - grow + 3f * unit),
                Size(px.width + grow * 2f, px.height + grow * 2f),
                CornerRadius(radius * unit + grow),
            )
        }
        when (style.background) {
            LyricsImageBackground.SOLID -> drawPath(path, Color(0xFF1E1E1E).copy(alpha = 0.97f))
            LyricsImageBackground.GLASS -> drawPath(path, if (darkText) Color.White.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.2f))
            LyricsImageBackground.BLUR -> drawPath(path, if (darkText) Color.White.copy(alpha = 0.5f) else Color.Black.copy(alpha = 0.34f))
            LyricsImageBackground.GRADIENT -> drawPath(path, if (darkText) Color.White.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.14f))
        }
        drawPath(
            path,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.3f), Color.White.copy(alpha = 0.06f)), startY = px.top, endY = px.bottom),
            style = Stroke(width = 1f * unit),
        )
    }

    private fun cover(
        track: PosterCollageTrack,
        r: Rect,
        radius: Float,
    ) = with(scope) {
        val px = rect(r)
        clipPath(roundPath(r, radius)) {
            val image = track.artwork
            if (image != null) {
                drawCover(image, Offset(px.left, px.top), px.width)
            } else {
                drawRect(ink.copy(alpha = 0.15f), Offset(px.left, px.top), Size(px.width, px.height))
            }
        }
    }

    private fun text(
        value: String,
        left: Float,
        top: Float,
        width: Float,
        font: Float,
        color: Color,
        weight: FontWeight,
    ) = with(scope) {
        val measured =
            measurer.measure(
                value,
                style = TextStyle(color = color, fontSize = font.sp, fontWeight = weight, fontFamily = style.fontFamilyOverride ?: style.font.family),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = (width * unit).toInt().coerceAtLeast(1)),
                density = textDensity,
                layoutDirection = direction,
            )
        drawText(measured, topLeft = Offset(left * unit, top * unit))
    }

    fun list(
        tracks: List<PosterCollageTrack>,
        area: Rect,
    ) {
        val rowHeight = min(76f, (area.height - 12f) / tracks.size)
        val panelHeight = rowHeight * tracks.size + 12f
        val top = area.top + (area.height - panelHeight) / 2f
        panel(Rect(area.left, top, area.right, top + panelHeight), 22f)
        tracks.forEachIndexed { index, track ->
            val rowTop = top + 6f + index * rowHeight
            val side = rowHeight - 14f
            cover(track, Rect(area.left + 10f, rowTop + 7f, area.left + 10f + side, rowTop + 7f + side), 9f)
            val textLeft = area.left + 10f + side + 11f
            val textWidth = area.right - 12f - textLeft
            val font = (side * 0.27f).coerceIn(10f, 15f)
            text(track.title, textLeft, rowTop + rowHeight / 2f - font * 1.25f, textWidth, font, ink, FontWeight.Bold)
            text(track.artist, textLeft, rowTop + rowHeight / 2f + font * 0.15f, textWidth, font * 0.86f, dim, FontWeight.Medium)
            if (index < tracks.lastIndex) {
                scope.drawLine(
                    ink.copy(alpha = 0.12f),
                    Offset(textLeft * unit, (rowTop + rowHeight) * unit),
                    Offset((area.right - 10f) * unit, (rowTop + rowHeight) * unit),
                    strokeWidth = 0.7f * unit,
                )
            }
        }
    }

    fun grid(
        tracks: List<PosterCollageTrack>,
        area: Rect,
    ) {
        val columns = if (tracks.size == 2) 1 else 2
        val rows = ceil(tracks.size / columns.toFloat()).toInt()
        val gap = 12f
        val textHeight = 30f
        val cellWidth = (area.width - gap * (columns - 1)) / columns
        val cellHeight = min(cellWidth + textHeight, (area.height - gap * (rows - 1)) / rows)
        val art = min(cellWidth - 14f, cellHeight - textHeight - 4f)
        val blockHeight = cellHeight * rows + gap * (rows - 1)
        val top = area.top + (area.height - blockHeight) / 2f
        tracks.forEachIndexed { index, track ->
            val row = index / columns
            val inRow = min(columns, tracks.size - row * columns)
            val rowWidth = cellWidth * inRow + gap * (inRow - 1)
            val left = area.left + (area.width - rowWidth) / 2f + (index % columns) * (cellWidth + gap)
            val cellTop = top + row * (cellHeight + gap)
            panel(Rect(left, cellTop, left + cellWidth, cellTop + cellHeight), 16f)
            val artLeft = left + (cellWidth - art) / 2f
            cover(track, Rect(artLeft, cellTop + 7f, artLeft + art, cellTop + 7f + art), 10f)
            val font = (cellWidth * 0.085f).coerceIn(8f, 13f)
            text(track.title, left + 9f, cellTop + 7f + art + 4f, cellWidth - 18f, font, ink, FontWeight.Bold)
            text(track.artist, left + 9f, cellTop + 7f + art + 4f + font * 1.3f, cellWidth - 18f, font * 0.85f, dim, FontWeight.Medium)
        }
    }

    fun stack(
        tracks: List<PosterCollageTrack>,
        area: Rect,
    ) {
        val listHeight = tracks.size * 17f + 16f
        val stackArea = Rect(area.left, area.top, area.right, area.bottom - listHeight - 14f)
        val side = min(stackArea.width * 0.6f, stackArea.height * 0.7f)
        val angles = floatArrayOf(-9f, 7f, -4f, 10f, -7f, 5f)
        val centre = Offset(stackArea.center.x, stackArea.center.y)
        val spread = (stackArea.width - side) / 2f / max(1, tracks.size - 1) * 1.6f
        // The first song is on top; the others fan out behind it.
        for (index in tracks.indices.reversed()) {
            val shift = (index - (tracks.size - 1) / 2f) * spread
            val cardCentre = Offset((centre.x + shift) * unit, (centre.y + (index % 2) * 8f - 4f) * unit)
            scope.withTransform({ rotate(angles[index % angles.size], cardCentre) }) {
                val r = Rect(centre.x + shift - side / 2f, centre.y - side / 2f + (index % 2) * 8f - 4f, centre.x + shift + side / 2f, centre.y + side / 2f + (index % 2) * 8f - 4f)
                panel(Rect(r.left - 6f, r.top - 6f, r.right + 6f, r.bottom + 6f), 18f)
                cover(tracks[index], r, 12f)
            }
        }
        val listTop = area.bottom - listHeight
        panel(Rect(area.left, listTop, area.right, area.bottom), 18f)
        tracks.forEachIndexed { index, track ->
            val lineTop = listTop + 8f + index * 17f
            text(track.title, area.left + 14f, lineTop, (area.width - 28f) * 0.58f, 10.5f, ink, FontWeight.Bold)
            text(track.artist, area.left + 14f + (area.width - 28f) * 0.6f, lineTop + 0.5f, (area.width - 28f) * 0.4f, 9.5f, dim, FontWeight.Medium)
        }
    }

    fun feature(
        tracks: List<PosterCollageTrack>,
        area: Rect,
    ) {
        val others = tracks.drop(1)
        val strip = (area.width - 16f - 8f * (others.size - 1)) / others.size
        val stripSide = min(strip, 62f)
        val heroSide = min(area.width - 28f, area.height - stripSide - 150f)
        val heroPanel = Rect(area.left, area.top, area.right, area.top + heroSide + 74f)
        panel(heroPanel, 24f)
        val heroLeft = area.left + (area.width - heroSide) / 2f
        cover(tracks.first(), Rect(heroLeft, heroPanel.top + 14f, heroLeft + heroSide, heroPanel.top + 14f + heroSide), 16f)
        text(tracks.first().title, area.left + 18f, heroPanel.top + heroSide + 24f, area.width - 36f, 17f, ink, FontWeight.Bold)
        text(tracks.first().artist, area.left + 18f, heroPanel.top + heroSide + 47f, area.width - 36f, 13f, dim, FontWeight.Medium)
        val stripTop = heroPanel.bottom + 14f
        val rowWidth = stripSide * others.size + 8f * (others.size - 1)
        val stripLeft = area.left + (area.width - rowWidth) / 2f
        val stripPanel = Rect(stripLeft - 8f, stripTop - 8f, stripLeft + rowWidth + 8f, stripTop + stripSide + 8f)
        panel(stripPanel, 18f)
        others.forEachIndexed { index, track ->
            val left = stripLeft + index * (stripSide + 8f)
            cover(track, Rect(left, stripTop, left + stripSide, stripTop + stripSide), 10f)
        }
    }
}
