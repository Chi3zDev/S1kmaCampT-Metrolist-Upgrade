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
import androidx.compose.ui.graphics.FilterQuality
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The two looks of the music poster: tilted iOS media cards, or a Spotify-style carousel with a mini player. */
internal enum class PosterCollageTemplate { IOS_CARDS, CAROUSEL }

/** Ready-made places for the song posters of a [template]; the user can still move every poster afterwards. */
internal enum class PosterArrangement(
    val template: PosterCollageTemplate,
) {
    FAN(PosterCollageTemplate.IOS_CARDS),
    CASCADE(PosterCollageTemplate.IOS_CARDS),
    ZIGZAG(PosterCollageTemplate.IOS_CARDS),
    GRID(PosterCollageTemplate.IOS_CARDS),
    CENTERED(PosterCollageTemplate.CAROUSEL),
    RAISED(PosterCollageTemplate.CAROUSEL),
    TILTED(PosterCollageTemplate.CAROUSEL),
}

/** One song of the player poster, with its cover when it has been loaded. */
internal data class PosterCollageTrack(
    val title: String,
    val artist: String,
    val artwork: ImageBitmap?,
    /** The cover blurred, which tints the glass of this song's card. */
    val blurred: ImageBitmap? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
)

/** How the iOS cards move in a video; the poster picture is not moved by it. */
internal enum class PosterCardAnimation { NONE, BOB, SWAY, FLOAT, PULSE, ENTRANCE }

/** Where one song poster sits, in poster units (340 wide): its centre, size and turn, and how far from the centre it is in a carousel. */
internal data class CollageSlot(
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val rotation: Float,
    val depth: Int = 0,
    val side: Int = 0,
    val perspective: Boolean = false,
) {
    val rect: Rect get() = Rect(centerX - width / 2f, centerY - height / 2f, centerX + width / 2f, centerY + height / 2f)
}

private const val POSTER_WIDTH = 340f
private const val DESIGN_HEIGHT = 604.4f

/** The media card of the one-song poster, so the iOS cards of the music poster are that very card for each song. */
private val IosCardLayout by lazy { mediaCardLayout(100f, 200f, true, true, 1f) { _, _, _ -> MediaCardLyricsFit(1f, 0f) } }
private val IosCardRatio by lazy { IosCardLayout.card.height / IosCardLayout.card.width }
private const val CAROUSEL_TOP = 190f
private val CarouselSizes = floatArrayOf(196f, 150f, 112f, 84f)
private val CarouselDistance = floatArrayOf(0f, 118f, 172f, 205f)

/** The posters' places for [arrangement], moved, turned and resized by what the user changed in [adjustments]. */
internal fun collageSlots(
    arrangement: PosterArrangement,
    count: Int,
    posterHeight: Float,
    adjustments: List<PosterCardTransform>,
): List<CollageSlot> {
    val base = if (arrangement.template == PosterCollageTemplate.IOS_CARDS) iosSlots(arrangement, count, posterHeight) else carouselSlots(arrangement, count, posterHeight)
    return base.mapIndexed { index, slot ->
        val change = adjustments.getOrNull(index) ?: PosterCardTransform()
        slot.copy(
            centerX = slot.centerX + change.offsetX * POSTER_WIDTH,
            centerY = slot.centerY + change.offsetY * posterHeight,
            width = slot.width * change.scale,
            height = slot.height * change.scale,
            rotation = slot.rotation + change.rotation,
        )
    }
}

/** Which poster is painted first; the picked one of the iOS cards ends on top, a carousel keeps its depth. */
internal fun collageDrawOrder(
    template: PosterCollageTemplate,
    slots: List<CollageSlot>,
    selected: Int,
): List<Int> =
    if (template == PosterCollageTemplate.IOS_CARDS) {
        slots.indices.filter { it != selected } + slots.indices.filter { it == selected }
    } else {
        slots.indices.sortedWith(compareByDescending<Int> { slots[it].depth }.thenBy { it })
    }

/** A slot moved by the chosen animation [timeMs] into a video; each card is a little out of step with the one before. */
internal fun animateSlot(
    slot: CollageSlot,
    index: Int,
    animation: PosterCardAnimation,
    timeMs: Long,
    template: PosterCollageTemplate,
    posterHeight: Float,
): CollageSlot {
    if (animation == PosterCardAnimation.NONE) return slot
    val seconds = timeMs / 1000f
    val phase = index * 0.9f
    // Turning would flatten the carousel's side covers, so a carousel only moves and grows.
    val turns = template == PosterCollageTemplate.IOS_CARDS
    fun wave(period: Float) = sin(2f * PI.toFloat() * seconds / period + phase)
    return when (animation) {
        PosterCardAnimation.BOB -> slot.copy(centerY = slot.centerY + wave(2.4f) * 10f)
        PosterCardAnimation.SWAY -> slot.copy(rotation = slot.rotation + if (turns) wave(2.8f) * 4f else 0f, centerX = slot.centerX + wave(2.8f) * 3f)
        PosterCardAnimation.FLOAT ->
            slot.copy(
                centerX = slot.centerX + cos(2f * PI.toFloat() * seconds / 3.6f + phase) * 4f,
                centerY = slot.centerY + wave(3.2f) * 7f,
                rotation = slot.rotation + if (turns) wave(4f) * 2f else 0f,
            )
        PosterCardAnimation.PULSE -> {
            val grow = 1f + 0.05f * wave(1.6f)
            slot.copy(width = slot.width * grow, height = slot.height * grow)
        }
        PosterCardAnimation.ENTRANCE -> {
            // Cards rise into place one after the other, with a small overshoot, and then stay still.
            val progress = ((seconds - index * 0.25f) / 0.7f).coerceIn(0f, 1f)
            val eased = 1f + 2.70158f * (progress - 1f).let { it * it * it } + 1.70158f * (progress - 1f).let { it * it }
            slot.copy(centerY = slot.centerY + (1f - eased) * posterHeight * 0.45f)
        }
        PosterCardAnimation.NONE -> slot
    }
}

private fun iosSlots(
    arrangement: PosterArrangement,
    count: Int,
    height: Float,
): List<CollageSlot> {
    val width =
        when {
            count <= 2 -> 170f
            count == 3 -> 150f
            count == 4 -> 132f
            count == 5 -> 120f
            else -> 112f
        }
    val cardHeight = width * IosCardRatio
    val gaps = (count - 1).coerceAtLeast(1)
    val middle = (count - 1) / 2f
    val centreY = height / 2f
    val reachX = POSTER_WIDTH - 28f - width
    val reachY = height - 60f - cardHeight
    return when (arrangement) {
        PosterArrangement.FAN -> {
            val step = minOf(reachX / gaps, 74f)
            List(count) { i ->
                val t = i - middle
                CollageSlot(POSTER_WIDTH / 2f + t * step, centreY + t * t * 9f - 10f, width, cardHeight, t * 30f / gaps)
            }
        }

        PosterArrangement.CASCADE ->
            List(count) { i ->
                val u = i / gaps.toFloat() - 0.5f
                CollageSlot(POSTER_WIDTH / 2f + u * reachX, centreY + u * reachY, width, cardHeight, if (i % 2 == 0) -8f else 6f)
            }

        PosterArrangement.ZIGZAG ->
            List(count) { i ->
                val u = i / gaps.toFloat() - 0.5f
                CollageSlot(POSTER_WIDTH / 2f + (if (i % 2 == 0) -1f else 1f) * width * 0.3f, centreY + u * reachY, width, cardHeight, if (i % 2 == 0) -5f else 5f)
            }

        else -> {
            val rows = ceil(count / 2f).toInt()
            val cell = min(width, min((POSTER_WIDTH - 38f) / 2f, ((height - 60f - 8f * (rows - 1)) / rows) / IosCardRatio))
            val cellHeight = cell * IosCardRatio
            List(count) { i ->
                val row = i / 2
                val alone = count % 2 == 1 && i == count - 1
                val x = if (alone) POSTER_WIDTH / 2f else POSTER_WIDTH / 2f + (if (i % 2 == 0) -1f else 1f) * (cell / 2f + 5f)
                CollageSlot(x, centreY + (row - (rows - 1) / 2f) * (cellHeight + 8f), cell, cellHeight, if (i % 2 == 0) -3f else 3f)
            }
        }
    }
}

/** The carousel is designed for a 9:16 poster; on a shorter one it shrinks as a whole around the middle. */
private fun carouselFit(height: Float) = min(1f, height / DESIGN_HEIGHT)

private fun carouselY(
    y: Float,
    height: Float,
) = height / 2f + (y - DESIGN_HEIGHT / 2f) * carouselFit(height)

private fun carouselSlots(
    arrangement: PosterArrangement,
    count: Int,
    height: Float,
): List<CollageSlot> =
    List(count) { i ->
        val fit = carouselFit(height)
        val depth = ((i + 1) / 2).coerceAtMost(CarouselSizes.lastIndex)
        val side = if (i == 0) 0 else if (i % 2 == 1) 1 else -1
        val size = CarouselSizes[depth] * fit
        val centreY =
            when (arrangement) {
                PosterArrangement.RAISED -> carouselY(CAROUSEL_TOP - depth * 24f, height)
                PosterArrangement.TILTED -> carouselY(CAROUSEL_TOP + depth * 12f, height)
                else -> carouselY(CAROUSEL_TOP, height)
            }
        val rotation = if (arrangement == PosterArrangement.TILTED) side * depth * 8f else 0f
        val perspective = arrangement != PosterArrangement.TILTED && depth > 0
        CollageSlot(POSTER_WIDTH / 2f + side * CarouselDistance[depth] * fit, centreY, if (perspective) size * 0.88f else size, size, rotation, depth, side, perspective)
    }

/** The music poster of two to six songs, laid out by [template] over the same backdrops as the one-song poster. */
internal fun renderPlayerCollagePoster(
    tracks: List<PosterCollageTrack>,
    arrangement: PosterArrangement,
    adjustments: List<PosterCardTransform>,
    selected: Int,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    layoutDirection: LayoutDirection,
    sizePx: Int,
    aspect: Float,
    animation: PosterCardAnimation = PosterCardAnimation.NONE,
    motionMs: Long = 0L,
): ImageBitmap {
    val bitmap = ImageBitmap(sizePx, (sizePx * aspect).roundToInt())
    val unit = sizePx / POSTER_WIDTH
    val density = Density(unit, fontScale = 1f)
    val height = POSTER_WIDTH * aspect
    val slots = collageSlots(arrangement, tracks.size, height, adjustments).mapIndexed { index, slot -> animateSlot(slot, index, animation, motionMs, arrangement.template, height) }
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
            val glassBackdrop by lazy { posterBackdropBitmap(style, blurredArtwork, palette, bitmap.width, bitmap.height, layoutDirection) }
            val glassLayer: (Rect, Float) -> ImageBitmap? = { r, radius ->
                val shape = PosterGlassShape(r.left * unit, r.top * unit, r.right * unit, r.bottom * unit, radius * unit)
                posterGlassLayer(style, blurredArtwork, palette, bitmap.width, bitmap.height, layoutDirection, shape) { glassBackdrop }
            }
            val painter = CollagePainter(this, unit, style, textMeasurer, density, layoutDirection, glassLayer)
            val progress =
                style.songDurationMs
                    ?.takeIf { it > 0L }
                    ?.let { total -> (style.songPositionMs ?: 0L).toFloat() / total }
                    ?.coerceIn(0f, 1f)
            val order = collageDrawOrder(arrangement.template, slots, selected)
            if (arrangement.template == PosterCollageTemplate.IOS_CARDS) {
                order.forEach { painter.iosCard(tracks[it], slots[it]) }
            } else {
                order.forEach { painter.carouselCover(tracks[it], slots[it]) }
                painter.carouselControls(tracks.first(), progress ?: 0f, height)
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
    private val glassLayer: (Rect, Float) -> ImageBitmap?,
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
            LyricsImageBackground.GLASS -> {
                glassLayer(r, radius)?.let { drawImage(it, Offset(px.left, px.top)) }
                drawPath(path, if (darkText) Color.White.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.2f))
            }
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
        centered: Boolean = false,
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
        val x = if (centered) left * unit + (width * unit - measured.size.width) / 2f else left * unit
        drawText(measured, topLeft = Offset(x, top * unit))
    }

    private fun triangle(
        centreX: Float,
        centreY: Float,
        size: Float,
        forward: Boolean,
        color: Color,
    ) = with(scope) {
        val dir = if (forward) 1f else -1f
        val path =
            Path().apply {
                moveTo((centreX - dir * size * 0.5f) * unit, (centreY - size * 0.6f) * unit)
                lineTo((centreX + dir * size * 0.55f) * unit, centreY * unit)
                lineTo((centreX - dir * size * 0.5f) * unit, (centreY + size * 0.6f) * unit)
                close()
            }
        drawPath(path, color)
    }

    private fun skip(
        centreX: Float,
        centreY: Float,
        size: Float,
        forward: Boolean,
        color: Color,
    ) {
        val dir = if (forward) 1f else -1f
        triangle(centreX - dir * size * 0.2f, centreY, size, forward, color)
        scope.drawRoundRect(
            color,
            Offset((centreX + dir * size * 0.5f - size * 0.09f) * unit, (centreY - size * 0.6f) * unit),
            Size(size * 0.18f * unit, size * 1.2f * unit),
            CornerRadius(size * 0.05f * unit),
        )
    }

    private fun bar(
        left: Float,
        top: Float,
        width: Float,
        thickness: Float,
        progress: Float,
    ) = with(scope) {
        drawRoundRect(ink.copy(alpha = 0.22f), Offset(left * unit, top * unit), Size(width * unit, thickness * unit), CornerRadius(thickness * unit / 2f))
        val filled = width * progress.coerceIn(0f, 1f)
        if (filled > 0f) drawRoundRect(ink, Offset(left * unit, top * unit), Size(filled * unit, thickness * unit), CornerRadius(thickness * unit / 2f))
    }

    /**
     * A song as the media card of the one-song music poster: cover, title, artist, progress, controls, volume and the app pill,
     * in the look of the chosen background and tinted by this song's own cover.
     */
    fun iosCard(
        track: PosterCollageTrack,
        slot: CollageSlot,
    ) {
        val local = mediaCardLayout(100f, 200f, track.artwork != null, style.deviceLabel != null, 1f) { _, _, _ -> MediaCardLyricsFit(1f, 0f) }
        // Poster units per unit of the card's own layout: the card is scaled so that it fills the slot's width.
        val factor = slot.width / local.card.width
        val cardScale = unit * factor
        val centre = Offset(slot.centerX * unit, slot.centerY * unit)
        val layer = glassLayer(slot.rect, local.radius * 1.5f * factor)
        val cardStyle = style.copy(glassLayer = layer)
        val progress = if (track.durationMs > 0L) (track.positionMs.toFloat() / track.durationMs).coerceIn(0f, 1f) else 0f
        scope.withTransform({
            rotate(slot.rotation, centre)
            translate(centre.x - local.card.center.x * cardScale, centre.y - local.card.center.y * cardScale)
        }) {
            drawMediaCard(
                local,
                cardScale,
                cardStyle,
                measurer,
                Density(cardScale, fontScale = 1f),
                direction,
                track.title,
                track.artist,
                track.artwork,
                progress = progress,
                elapsedLabel = track.durationMs.takeIf { it > 0L }?.let { clockLabel(track.positionMs) },
                remainingLabel = track.durationMs.takeIf { it > 0L }?.let { "-" + clockLabel(it - track.positionMs) },
                equalizerPhase = null,
                backdrop = track.blurred,
            )
        }
    }

    /** A cover of the carousel; the ones beside the middle are narrower and lower at the far edge, so they look turned away. */
    fun carouselCover(
        track: PosterCollageTrack,
        slot: CollageSlot,
    ) = with(scope) {
        val r = slot.rect
        val px = rect(r)
        if (slot.perspective && slot.rotation == 0f) {
            val far = 0.8f
            val strips = 28
            val image = track.artwork
            if (image != null) {
                val crop = minOf(image.width, image.height)
                val left = (image.width - crop) / 2
                val top = (image.height - crop) / 2
                for (k in 0 until strips) {
                    val t0 = k / strips.toFloat()
                    val t1 = (k + 1) / strips.toFloat()
                    // The edge towards the middle of the poster is the near one and keeps its full height.
                    val nearLeft = slot.side > 0
                    val dstX = if (nearLeft) px.left + t0 * px.width else px.right - t1 * px.width
                    val srcX = if (nearLeft) left + t0 * crop else left + (1f - t1) * crop
                    val stripHeight = px.height * (1f - (1f - far) * (t0 + t1) / 2f)
                    val srcWidth = (crop / strips + 1).coerceAtMost(image.width - srcX.toInt()).coerceAtLeast(1)
                    drawImage(
                        image,
                        srcOffset = IntOffset(srcX.toInt(), top),
                        srcSize = IntSize(srcWidth, crop),
                        dstOffset = IntOffset(dstX.toInt(), (px.center.y - stripHeight / 2f).toInt()),
                        dstSize = IntSize(ceil(px.width / strips).toInt() + 1, stripHeight.toInt()),
                        filterQuality = FilterQuality.Low,
                    )
                }
            }
            val nearX = if (slot.side > 0) px.left else px.right
            val farX = if (slot.side > 0) px.right else px.left
            val shape =
                Path().apply {
                    moveTo(nearX, px.top)
                    lineTo(farX, px.center.y - px.height * far / 2f)
                    lineTo(farX, px.center.y + px.height * far / 2f)
                    lineTo(nearX, px.bottom)
                    close()
                }
            if (image == null) drawPath(shape, ink.copy(alpha = 0.15f))
            // The further a cover is from the middle, the darker it is.
            drawPath(shape, Color.Black.copy(alpha = 0.16f * slot.depth))
        } else {
            withTransform({ rotate(slot.rotation, Offset(slot.centerX * unit, slot.centerY * unit)) }) {
                repeat(3) { i ->
                    val grow = (i + 1) * 2.5f * unit
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.06f),
                        Offset(px.left - grow, px.top - grow + 4f * unit),
                        Size(px.width + grow * 2f, px.height + grow * 2f),
                        CornerRadius(slot.width * 0.06f * unit + grow),
                    )
                }
                cover(track, r, slot.width * 0.06f)
                if (slot.depth > 0) drawPath(roundPath(r, slot.width * 0.06f), Color.Black.copy(alpha = 0.16f * slot.depth))
            }
        }
    }

    /** Under the carousel: the song in the middle, its progress, the transport controls and a mini player bar. */
    fun carouselControls(
        track: PosterCollageTrack,
        progress: Float,
        height: Float,
    ) {
        val fit = carouselFit(height)
        fun y(design: Float) = carouselY(design, height)
        val left = POSTER_WIDTH / 2f - (POSTER_WIDTH / 2f - 30f) * fit
        val width = (POSTER_WIDTH - 60f) * fit
        text(track.title, left, y(318f), width, 17f * fit, ink, FontWeight.Bold, centered = true)
        text(track.artist, left, y(341f), width, 13f * fit, dim, FontWeight.Medium, centered = true)
        bar(left, y(378f), width, 3.5f * fit, progress)
        val controlsY = y(428f)
        val centreX = POSTER_WIDTH / 2f
        scope.drawCircle(ink, 25f * fit * unit, Offset(centreX * unit, controlsY * unit))
        triangle(centreX + 1.5f * fit, controlsY, 18f * fit, true, if (darkText) Color.White else Color.Black)
        skip(centreX - 62f * fit, controlsY, 15f * fit, false, ink)
        skip(centreX + 62f * fit, controlsY, 15f * fit, true, ink)
        val miniWidth = (POSTER_WIDTH - 36f) * fit
        val mini = Rect(centreX - miniWidth / 2f, y(DESIGN_HEIGHT - 124f), centreX + miniWidth / 2f, y(DESIGN_HEIGHT - 66f))
        panel(mini, 16f * fit)
        cover(track, Rect(mini.left + 8f * fit, mini.top + 8f * fit, mini.left + 50f * fit, mini.top + 50f * fit), 8f * fit)
        text(track.title, mini.left + 60f * fit, mini.top + 12f * fit, mini.width - 120f * fit, 12f * fit, ink, FontWeight.Bold)
        text(track.artist, mini.left + 60f * fit, mini.top + 29f * fit, mini.width - 120f * fit, 10.5f * fit, dim, FontWeight.Medium)
        triangle(mini.right - 26f * fit, mini.center.y, 14f * fit, true, ink)
    }
}
