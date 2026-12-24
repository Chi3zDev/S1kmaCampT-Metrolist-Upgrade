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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The "now playing" media card shared by the Player poster and the lyrics video: a frosted card with the cover, the
 * song, the lyrics, a progress bar, transport controls, a volume row and an output pill. Everything is laid out in design pixels where the canvas is 340 wide.
 */
internal class MediaCardLyricsFit(
    val fontSize: Float,
    val height: Float,
)

internal class MediaCardLayout(
    val wide: Boolean,
    val card: Rect,
    val radius: Float,
    val unit: Float,
    val cover: Rect?,
    val coverRadius: Float,
    val textLeft: Float,
    val textWidth: Float,
    val titleTop: Float,
    val titleFont: Float,
    val artistTop: Float,
    val artistFont: Float,
    val lyrics: Rect,
    val lyricFont: Float,
    val trackTop: Float,
    val trackHeight: Float,
    val timesTop: Float,
    val timeFont: Float,
    val controlsCenterX: Float,
    val controlsCenterY: Float,
    val controlsSpread: Float,
    val volumeCenterY: Float,
    val pill: Rect?,
    /** Where the lighter top part of the card ends. */
    val glassSplit: Float,
)

/**
 * Lays the card out on a canvas of [canvasWidth] by [canvasHeight] design pixels. [lyricsFit] measures the lyrics for a
 * given width and the most height they may take, and returns the font size and height it settles on.
 */
internal fun mediaCardLayout(
    canvasWidth: Float,
    canvasHeight: Float,
    hasCover: Boolean,
    hasPill: Boolean,
    contentScale: Float,
    lyricsFit: (width: Float, maxHeight: Float, fontSize: Float) -> MediaCardLyricsFit,
): MediaCardLayout {
    val wide = canvasHeight / canvasWidth < 0.8f
    val cs = contentScale.coerceIn(0.7f, 1.15f)
    return if (wide) wideLayout(canvasWidth, canvasHeight, hasCover, hasPill, cs, lyricsFit) else tallLayout(canvasWidth, canvasHeight, hasCover, hasPill, cs, lyricsFit)
}

private fun tallLayout(
    canvasWidth: Float,
    canvasHeight: Float,
    hasCover: Boolean,
    hasPill: Boolean,
    cs: Float,
    lyricsFit: (Float, Float, Float) -> MediaCardLyricsFit,
): MediaCardLayout {
    // The whole card is scaled as one piece, so the cover keeps its size relative to the text on every ratio and only the
    // card gets smaller on squarer canvases.
    val available = canvasHeight * 0.87f
    var fraction = (0.7f * cs).coerceAtMost(0.78f)
    while (true) {
        val cardWidth = canvasWidth * fraction
        val u = cardWidth / 100f
        val pad = 7.4f * u
        val fixed = (68.5f + (if (hasCover) 5.2f else 0f) + (if (hasPill) 14.9f else 0f)) * u
        val coverSide = if (hasCover) 85.2f * u else 0f
        val maxLyrics = (available - fixed - coverSide).coerceAtLeast(0f)
        val fit = lyricsFit(cardWidth - 2f * pad, maxLyrics.coerceAtLeast(7f * u * 1.25f), 5.6f * u)
        if (maxLyrics >= 15f * u || fraction <= 0.3f) {
            val cardHeight = fixed + coverSide + fit.height
            val left = (canvasWidth - cardWidth) / 2f
            val top = (canvasHeight - cardHeight) / 2f
            var y = top + pad
            val cover =
                if (hasCover) {
                    Rect(left + (cardWidth - coverSide) / 2f, y, left + (cardWidth + coverSide) / 2f, y + coverSide).also { y += coverSide + 5.2f * u }
                } else {
                    null
                }
            val glassSplit = if (cover != null) cover.bottom + 2.6f * u else top + cardHeight * 0.5f
            val titleTop = y
            y += 6.4f * u
            val artistTop = y
            y += 5.8f * u + 3.5f * u
            val lyrics = Rect(left + pad, y, left + cardWidth - pad, y + fit.height)
            y += fit.height + 5f * u
            val trackTop = y
            y += 9f * u + 4f * u
            val controlsY = y + 5.5f * u
            y += 11f * u + 4f * u
            val volumeY = y + 2.5f * u
            y += 5f * u
            val pill =
                if (hasPill) {
                    y += 5f * u
                    Rect(left + cardWidth / 2f - 14.5f * u, y, left + cardWidth / 2f + 14.5f * u, y + 9.9f * u)
                } else {
                    null
                }
            return MediaCardLayout(
                wide = false,
                card = Rect(left, top, left + cardWidth, top + cardHeight),
                radius = 8f * u,
                unit = u,
                cover = cover,
                coverRadius = 3.2f * u,
                textLeft = left + pad,
                textWidth = cardWidth - 2f * pad,
                titleTop = titleTop,
                titleFont = 5.6f * u,
                artistTop = artistTop,
                artistFont = 5.4f * u,
                lyrics = lyrics,
                lyricFont = fit.fontSize,
                trackTop = trackTop,
                trackHeight = 2.2f * u,
                timesTop = trackTop + 4.4f * u,
                timeFont = 3.4f * u,
                controlsCenterX = left + cardWidth / 2f,
                controlsCenterY = controlsY,
                controlsSpread = 20f * u,
                volumeCenterY = volumeY,
                pill = pill,
                glassSplit = glassSplit,
            )
        }
        fraction -= 0.01f
    }
}

private fun wideLayout(
    canvasWidth: Float,
    canvasHeight: Float,
    hasCover: Boolean,
    hasPill: Boolean,
    cs: Float,
    lyricsFit: (Float, Float, Float) -> MediaCardLyricsFit,
): MediaCardLayout {
    val cardHeight = canvasHeight * 0.82f * cs.coerceAtMost(1.05f)
    val cardWidth = canvasWidth * 0.9f
    val left = (canvasWidth - cardWidth) / 2f
    val top = (canvasHeight - cardHeight) / 2f
    val pad = 0.07f * cardHeight
    val u = cardHeight / 69f
    val coverSide = if (hasCover) 0.83f * cardHeight else 0f
    val cover = if (hasCover) Rect(left + pad, top + (cardHeight - coverSide) / 2f, left + pad + coverSide, top + (cardHeight + coverSide) / 2f) else null
    val columnLeft = if (cover != null) cover.right + 0.1f * cardHeight else left + pad
    val columnRight = left + cardWidth - pad
    val columnWidth = columnRight - columnLeft
    val fit = lyricsFit(columnWidth, 0.17f * cardHeight, 0.052f * cardHeight)
    val lyricsTop = top + 0.19f * cardHeight
    val trackTop = top + 0.385f * cardHeight
    return MediaCardLayout(
        wide = true,
        card = Rect(left, top, left + cardWidth, top + cardHeight),
        radius = 0.09f * cardHeight,
        unit = u,
        cover = cover,
        coverRadius = 0.04f * cardHeight,
        textLeft = columnLeft,
        textWidth = columnWidth,
        titleTop = top + 0.05f * cardHeight,
        titleFont = 0.052f * cardHeight,
        artistTop = top + 0.115f * cardHeight,
        artistFont = 0.05f * cardHeight,
        lyrics = Rect(columnLeft, lyricsTop, columnRight, lyricsTop + fit.height),
        lyricFont = fit.fontSize,
        trackTop = trackTop,
        trackHeight = 0.03f * cardHeight,
        timesTop = trackTop + 0.058f * cardHeight,
        timeFont = 0.044f * cardHeight,
        controlsCenterX = columnLeft + columnWidth / 2f,
        controlsCenterY = top + 0.56f * cardHeight,
        controlsSpread = min(20f * u, columnWidth * 0.3f),
        volumeCenterY = top + 0.70f * cardHeight,
        pill =
            if (hasPill) {
                Rect(columnLeft + columnWidth / 2f - 14.5f * u, top + 0.79f * cardHeight, columnLeft + columnWidth / 2f + 14.5f * u, top + 0.79f * cardHeight + 9.9f * u)
            } else {
                null
            },
        glassSplit = top + cardHeight * 0.5f,
    )
}

/**
 * The backdrop of the card, one look for each background choice: glass is the cover blurred and dimmed so the clear card
 * stands out, blur is the cover blurred under a vignette for the smoked card, solid is a neutral grey and gradient is the
 * user's pattern or the cover's own colours.
 */
internal fun DrawScope.drawMediaCardBackdrop(
    style: LyricsImageStyle,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
) {
    when (style.background) {
        LyricsImageBackground.SOLID -> {
            drawRect(
                Brush.verticalGradient(
                    0f to Color(0xFF858585),
                    0.45f to Color(0xFF5A5A5A),
                    1f to Color(0xFF727272),
                ),
            )
        }

        LyricsImageBackground.BLUR, LyricsImageBackground.GLASS -> {
            drawRect(style.backgroundColor)
            blurredArtwork?.let {
                drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High, colorFilter = ArtworkBackdropFilter)
            }
        }

        LyricsImageBackground.GRADIENT -> {
            drawRect(style.backgroundColor)
            val custom = style.customGradient
            if (custom != null) {
                drawPosterGradient(custom, style.motionTimeMs)
            } else {
                val colors = palette.firstOrNull()?.let(::getGradientColors) ?: listOf(style.backgroundColor, style.backgroundColor)
                drawRect(Brush.linearGradient(colors))
            }
        }
    }
    when (style.background) {
        LyricsImageBackground.GLASS -> {
            // A light, even dim keeps the artwork colours rich behind the card; a vignette here read as dirty corners.
            drawRect(Color.Black.copy(alpha = 0.14f))
        }

        LyricsImageBackground.BLUR -> {
            // Only a soft sheen across the top: the cover colour fills the canvas without darkened corners.
            drawRect(Color.Black.copy(alpha = 0.1f))
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.Transparent), endY = size.height * 0.4f))
        }

        LyricsImageBackground.GRADIENT -> {
            if (style.customGradient == null) {
                drawRect(
                    Brush.radialGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = max(size.width, size.height) * 0.85f,
                    ),
                )
            }
        }

        LyricsImageBackground.SOLID -> {
            Unit
        }
    }
}

/** Paints one of the user's gradient patterns over the whole canvas. */
internal fun DrawScope.drawPosterGradient(
    gradient: PosterGradient,
    timeMs: Long = 0L,
) {
    val colors = gradient.colors
    if (colors.isEmpty()) return
    if (colors.size == 1) {
        drawRect(colors.first())
        return
    }
    val w = size.width
    val h = size.height
    val reach = max(w, h)
    val seconds = if (gradient.motion == PosterGradientMotion.NONE) 0f else timeMs / 1000f
    val turn = if (gradient.motion == PosterGradientMotion.ROTATE) seconds * 28f else 0f
    // Flow drifts the colours and the light across the poster; pulse makes the light swell and shrink.
    val orbit = if (gradient.motion == PosterGradientMotion.FLOW) seconds * 0.6f else 0f
    val breathe = if (gradient.motion == PosterGradientMotion.PULSE) 1f + 0.16f * sin(seconds * 1.7f) else 1f
    val radians = (gradient.angle + turn) * PI.toFloat() / 180f
    val dx = sin(radians)
    val dy = cos(radians)
    val half = (abs(w * dx) + abs(h * dy)) / 2f
    val centre = Offset(w / 2f, h / 2f)
    val start = Offset(centre.x - dx * half, centre.y - dy * half)
    val end = Offset(centre.x + dx * half, centre.y + dy * half)

    fun glow(
        color: Color,
        at: Offset,
        radius: Float,
        alpha: Float,
    ) = drawRect(Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), center = at, radius = radius))

    when (gradient.pattern) {
        PosterGradientPattern.LINEAR -> {
            if (gradient.motion == PosterGradientMotion.FLOW) {
                // A mirrored gradient slid along its direction never shows an edge.
                val slide = (seconds * 0.14f) * half
                val shift = Offset(dx * slide, dy * slide)
                val span = Offset(dx * half * 0.9f, dy * half * 0.9f)
                drawRect(Brush.linearGradient(colors, start = start + shift, end = start + shift + span * 2f, tileMode = TileMode.Mirror))
            } else {
                drawRect(Brush.linearGradient(colors, start = start, end = end))
            }
        }

        PosterGradientPattern.RADIAL -> {
            val moved = Offset(centre.x + sin(orbit) * w * 0.16f, centre.y - cos(orbit) * h * 0.1f)
            drawRect(Brush.radialGradient(colors, center = moved, radius = reach * 0.75f * breathe))
        }

        PosterGradientPattern.GLOW -> {
            // Soft clouds of the first colours lit on a ground of the last one, like light in smoke.
            drawRect(colors.last())
            val clouds = colors.dropLast(1)
            clouds.forEachIndexed { index, color ->
                val angle = radians + index * 2.4f + orbit
                val at = Offset(centre.x + sin(angle) * w * 0.32f, centre.y - cos(angle) * h * 0.3f)
                glow(color, at, reach * (0.85f - 0.1f * index.coerceAtMost(3)) * breathe, 0.95f)
            }
        }

        PosterGradientPattern.AURORA -> {
            drawRect(Brush.linearGradient(colors, start = start, end = end))
            val middle = colors[colors.size / 2]
            val sway = sin(orbit) * 0.3f
            glow(middle, Offset(centre.x + dx * half * (0.45f + sway), centre.y + dy * half * (0.45f + sway)), reach * 0.7f * breathe, 0.55f)
            glow(colors.last(), Offset(centre.x + dx * half * (0.95f - sway), centre.y + dy * half * (0.95f - sway)), reach * 0.45f * breathe, 0.4f)
        }
    }
}

/**
 * Draws the card and everything on it except the lyrics, which the caller draws into [MediaCardLayout.lyrics].
 * [progress] is how far through the song it is; when the length is unknown the labels are left out.
 */
internal fun DrawScope.drawMediaCard(
    layout: MediaCardLayout,
    scale: Float,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    density: Density,
    layoutDirection: LayoutDirection,
    title: String,
    artist: String,
    artwork: ImageBitmap?,
    progress: Float,
    elapsedLabel: String?,
    remainingLabel: String?,
    equalizerPhase: Float?,
    backdrop: ImageBitmap? = null,
) {
    val u = layout.unit
    val ink = style.textColor
    val dim = style.textColor.copy(alpha = style.textColor.alpha * 0.55f)
    val darkText = ink.luminance() < 0.5f
    val card = layout.card

    // Every background shares the one large corner radius of the solid and glass cards.
    val radius = layout.radius * 1.5f
    val cardPath = Path().apply { addRoundRect(RoundRect(card.left * scale, card.top * scale, card.right * scale, card.bottom * scale, CornerRadius(radius * scale))) }
    when (style.background) {
        LyricsImageBackground.SOLID -> drawDarkCard(card, cardPath, scale)
        LyricsImageBackground.GLASS -> drawClearGlassCard(card, cardPath, scale, backdrop, style.backgroundColor, darkText, style.glassLayer)
        // Light text needs the dark smoked card; dark text keeps the white frosted card so it stays readable.
        LyricsImageBackground.BLUR -> if (darkText) drawFrostedCard(layout, cardPath, scale, true) else drawSmokedGlassCard(card, cardPath, scale, backdrop, style.backgroundColor)
        else -> drawFrostedCard(layout, cardPath, scale, darkText)
    }

    layout.cover?.let { rect ->
        if (artwork != null) {
            val topLeft = Offset(rect.left * scale, rect.top * scale)
            val side = rect.width * scale
            val rounded = Path().apply { addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + side, topLeft.y + side, CornerRadius(layout.coverRadius * scale))) }
            clipPath(rounded) { drawCover(artwork, topLeft, side) }
        }
    }

    fun label(
        text: String,
        top: Float,
        font: Float,
        color: Color,
        width: Float,
    ) {
        val measured =
            textMeasurer.measure(
                text,
                style = TextStyle(color = color, fontSize = font.sp, fontWeight = FontWeight.Bold, fontFamily = style.fontFamilyOverride ?: style.font.family, textAlign = TextAlign.Start),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(minWidth = 0, maxWidth = (width * scale).toInt().coerceAtLeast(1)),
                density = density,
                layoutDirection = layoutDirection,
            )
        drawText(measured, topLeft = Offset(layout.textLeft * scale, top * scale))
    }
    val eqWidth = 7f * u
    label(title, layout.titleTop, layout.titleFont, ink, layout.textWidth - eqWidth - 1.5f * u)
    label(artist, layout.artistTop, layout.artistFont, dim, layout.textWidth)
    drawEqualizer(
        Offset((layout.textLeft + layout.textWidth - eqWidth) * scale, (layout.titleTop + layout.titleFont * 0.62f) * scale),
        eqWidth * scale,
        layout.titleFont * 0.78f * scale,
        ink,
        equalizerPhase,
    )

    // Progress.
    val trackLeft = layout.textLeft * scale
    val trackWidth = layout.textWidth * scale
    val trackTop = layout.trackTop * scale
    val trackHeight = layout.trackHeight * scale
    drawRoundRect(ink.copy(alpha = ink.alpha * 0.3f), Offset(trackLeft, trackTop), Size(trackWidth, trackHeight), CornerRadius(trackHeight / 2f))
    drawRoundRect(ink.copy(alpha = ink.alpha * 0.95f), Offset(trackLeft, trackTop), Size(max(trackHeight, trackWidth * progress.coerceIn(0f, 1f)), trackHeight), CornerRadius(trackHeight / 2f))
    if (elapsedLabel != null && remainingLabel != null) {
        val timeStyle = TextStyle(color = dim, fontSize = layout.timeFont.sp, fontWeight = FontWeight.Medium)
        val elapsed = textMeasurer.measure(elapsedLabel, style = timeStyle, density = density, layoutDirection = layoutDirection)
        val remaining = textMeasurer.measure(remainingLabel, style = timeStyle, density = density, layoutDirection = layoutDirection)
        drawText(elapsed, topLeft = Offset(trackLeft, layout.timesTop * scale))
        drawText(remaining, topLeft = Offset(trackLeft + trackWidth - remaining.size.width, layout.timesTop * scale))
    }

    drawTransportControls(layout, scale, ink)
    drawVolumeRow(layout, scale, ink)

    layout.pill?.let { drawMediaPill(it, scale, style, textMeasurer, density, layoutDirection) }
}

/** The solid look: a charcoal card with a faint lighter rim, lying on the grey backdrop in a soft shadow. */
private fun DrawScope.drawDarkCard(
    card: Rect,
    cardPath: Path,
    scale: Float,
) {
    repeat(7) { i ->
        val grow = (i + 1) * 2.6f * scale
        drawPath(
            Path().apply {
                addRoundRect(
                    RoundRect(
                        card.left * scale - grow,
                        card.top * scale - grow + 4f * scale,
                        card.right * scale + grow,
                        card.bottom * scale + grow + 4f * scale,
                        CornerRadius(card.width * 0.14f * scale + grow),
                    ),
                )
            },
            Color.Black.copy(alpha = 0.045f),
        )
    }
    drawPath(cardPath, Brush.verticalGradient(listOf(Color(0xFF333333), Color(0xFF262626)), startY = card.top * scale, endY = card.bottom * scale))
    drawPath(
        cardPath,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.03f)), startY = card.top * scale, endY = card.bottom * scale),
        style = Stroke(1.2f * scale),
    )
}

/** The cover colours seen through frosted glass: a little less saturated than the backdrop around the card. */
private val FrostedGlassFilter: ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.75f) })

/**
 * The glass look of the iOS now-playing card: the blurred backdrop seen through an even frosted veil, a soft light that
 * gathers along the inside of the edge and a thin bright rim that is strongest at the top left and bottom right corners.
 */
private fun DrawScope.drawClearGlassCard(
    card: Rect,
    cardPath: Path,
    scale: Float,
    backdrop: ImageBitmap?,
    fallback: Color,
    darkText: Boolean,
    layer: ImageBitmap? = null,
) {
    clipPath(cardPath) {
        if (layer != null) {
            drawImage(layer, Offset(card.left * scale, card.top * scale))
        } else if (backdrop != null) {
            drawImage(backdrop, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High, colorFilter = FrostedGlassFilter)
        } else {
            drawRect(fallback.copy(alpha = 0.7f))
        }
        // Light text sits on a slightly deepened glass (like the iOS card, never milky white); dark text keeps a brighter veil.
        if (darkText) {
            drawRect(Color.White.copy(alpha = 0.3f))
        } else {
            drawRect(Color.Black.copy(alpha = 0.2f))
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.03f)),
                    startY = card.top * scale,
                    endY = card.bottom * scale,
                ),
            )
        }
        drawEdgeFalloff(cardPath, scale, Color.White, totalAlpha = 0.1f, depth = 14f)
    }
    val topLeft = Offset(card.left * scale, card.top * scale)
    val bottomRight = Offset(card.right * scale, card.bottom * scale)
    drawPath(cardPath, Color.White.copy(alpha = 0.07f), style = Stroke(5f * scale))
    drawPath(
        cardPath,
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.7f),
            0.35f to Color.White.copy(alpha = 0.22f),
            0.65f to Color.White.copy(alpha = 0.22f),
            1f to Color.White.copy(alpha = 0.6f),
            start = topLeft,
            end = bottomRight,
        ),
        style = Stroke(1.9f * scale),
    )
}

/**
 * Shades the inside of a clipped card edge so that it is strongest at the edge and fades smoothly to nothing [depth] design
 * pixels in. Each pass is a stroke centred on the edge, so only its inner half shows, and many faint passes of growing width
 * add up to a soft gradient instead of one hard band.
 */
private fun DrawScope.drawEdgeFalloff(
    cardPath: Path,
    scale: Float,
    color: Color,
    totalAlpha: Float,
    depth: Float,
) {
    val passes = 16
    repeat(passes) { i ->
        val reach = depth * (i + 1) / passes
        drawPath(cardPath, color.copy(alpha = totalAlpha / passes), style = Stroke(2f * reach * scale))
    }
}

/**
 * The blur look of the iOS control-centre card: the blurred cover seen through smoked glass, darker towards the edge, with
 * a faint light on top and a hairline rim.
 */
private fun DrawScope.drawSmokedGlassCard(
    card: Rect,
    cardPath: Path,
    scale: Float,
    backdrop: ImageBitmap?,
    fallback: Color,
) {
    clipPath(cardPath) {
        if (backdrop != null) {
            drawImage(backdrop, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High, colorFilter = ArtworkBackdropFilter)
        } else {
            drawRect(fallback)
        }
        drawRect(Color.Black.copy(alpha = 0.26f))
        drawRect(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.13f), Color.Transparent),
                startY = card.top * scale,
                endY = (card.top + card.height * 0.45f) * scale,
            ),
        )
        drawEdgeFalloff(cardPath, scale, Color.Black, totalAlpha = 0.12f, depth = 16f)
    }
    drawPath(
        cardPath,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f)), startY = card.top * scale, endY = card.bottom * scale),
        style = Stroke(1.2f * scale),
    )
}

/** The blur and gradient looks: a frosted white card, lighter behind the cover and softer below it. */
private fun DrawScope.drawFrostedCard(
    layout: MediaCardLayout,
    cardPath: Path,
    scale: Float,
    darkText: Boolean,
) {
    val card = layout.card
    val split = ((layout.glassSplit - card.top) / card.height).coerceIn(0.2f, 0.9f)
    val upper = if (darkText) 0.5f else 0.36f
    val lower = if (darkText) 0.32f else 0.17f
    drawPath(
        cardPath,
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = upper),
            split to Color.White.copy(alpha = upper * 0.92f),
            (split + 0.08f).coerceAtMost(1f) to Color.White.copy(alpha = lower),
            1f to Color.White.copy(alpha = lower * 0.9f),
            startY = card.top * scale,
            endY = card.bottom * scale,
        ),
    )
    drawPath(
        cardPath,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.14f)), startY = card.top * scale, endY = card.bottom * scale),
        style = Stroke(1.3f * scale),
    )
}

private fun DrawScope.drawEqualizer(
    topLeft: Offset,
    width: Float,
    height: Float,
    color: Color,
    phase: Float?,
) {
    val bars = 5
    val barWidth = width / (bars * 2f - 1f)
    val base = floatArrayOf(0.2f, 0.5f, 1f, 0.5f, 0.2f)
    repeat(bars) { i ->
        val wave = if (phase == null) 1f else 0.62f + 0.38f * sin(phase * 2f * PI.toFloat() + i * 1.3f)
        val h = max(barWidth, height * base[i] * wave)
        val x = topLeft.x + i * barWidth * 2f
        drawRoundRect(color, Offset(x, topLeft.y + (height - h) / 2f), Size(barWidth, h), CornerRadius(barWidth / 2f))
    }
}

private fun DrawScope.drawTransportControls(
    layout: MediaCardLayout,
    scale: Float,
    ink: Color,
) {
    val u = layout.unit * scale
    val cx = layout.controlsCenterX * scale
    val cy = layout.controlsCenterY * scale
    val spread = layout.controlsSpread * scale
    val triangleWidth = 5.2f * u
    val triangleHeight = 6.2f * u

    // Two triangles touching tip to base make the rewind and fast-forward glyphs.
    fun glyph(
        center: Float,
        forward: Boolean,
    ) {
        val d = if (forward) 1f else -1f
        val round = 0.9f * u
        repeat(2) { index ->
            val start = center + d * (index - 0.5f) * triangleWidth
            val tip = start + d * triangleWidth / 2f
            val base = start - d * triangleWidth / 2f
            val path =
                Path().apply {
                    moveTo(base, cy - triangleHeight / 2f + round)
                    lineTo(tip - d * round, cy)
                    lineTo(base, cy + triangleHeight / 2f - round)
                    close()
                }
            drawPath(path, ink)
            drawPath(path, ink, style = Stroke(round * 1.6f, join = StrokeJoin.Round))
        }
    }
    glyph(cx - spread, false)
    glyph(cx + spread, true)
    val barWidth = 3.2f * u
    val barHeight = 10.4f * u
    val gap = 1.8f * u
    drawRoundRect(ink, Offset(cx - gap / 2f - barWidth, cy - barHeight / 2f), Size(barWidth, barHeight), CornerRadius(barWidth * 0.3f))
    drawRoundRect(ink, Offset(cx + gap / 2f, cy - barHeight / 2f), Size(barWidth, barHeight), CornerRadius(barWidth * 0.3f))
}

private fun DrawScope.drawVolumeRow(
    layout: MediaCardLayout,
    scale: Float,
    ink: Color,
) {
    val u = layout.unit * scale
    val left = layout.textLeft * scale
    val width = layout.textWidth * scale
    val y = layout.volumeCenterY * scale
    val dim = ink.copy(alpha = ink.alpha * 0.55f)
    val trackLeft = left + 8f * u
    val trackWidth = width - 16.4f * u
    val trackHeight = 2.2f * u
    drawRoundRect(ink.copy(alpha = ink.alpha * 0.3f), Offset(trackLeft, y - trackHeight / 2f), Size(trackWidth, trackHeight), CornerRadius(trackHeight / 2f))
    drawRoundRect(ink.copy(alpha = ink.alpha * 0.92f), Offset(trackLeft, y - trackHeight / 2f), Size(trackWidth * 0.62f, trackHeight), CornerRadius(trackHeight / 2f))
    drawSpeaker(Offset(left, y), 2.2f * u, dim, waves = false)
    drawSpeaker(Offset(left + width - 5.2f * u, y), 2.6f * u, dim, waves = true)
}

private fun DrawScope.drawSpeaker(
    origin: Offset,
    size: Float,
    color: Color,
    waves: Boolean,
) {
    val path =
        Path().apply {
            moveTo(origin.x, origin.y - size * 0.55f)
            lineTo(origin.x + size * 0.8f, origin.y - size * 0.55f)
            lineTo(origin.x + size * 1.8f, origin.y - size * 1.3f)
            lineTo(origin.x + size * 1.8f, origin.y + size * 1.3f)
            lineTo(origin.x + size * 0.8f, origin.y + size * 0.55f)
            lineTo(origin.x, origin.y + size * 0.55f)
            close()
        }
    drawPath(path, color)
    if (waves) {
        val stroke = Stroke(size * 0.28f, cap = StrokeCap.Round)
        listOf(1.15f, 1.75f).forEach { factor ->
            val r = size * factor
            drawArc(color, -48f, 96f, false, Offset(origin.x + size * 1.9f - r * 0.55f, origin.y - r), Size(r * 1.1f, r * 2f), style = stroke)
        }
    }
}

/** The small rounded output pill under the controls: the app's logo and its name. */
private fun DrawScope.drawMediaPill(
    rect: Rect,
    scale: Float,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    density: Density,
    layoutDirection: LayoutDirection,
) {
    val label = style.deviceLabel ?: return
    val ink = style.textColor
    val height = rect.height * scale
    val measured =
        textMeasurer.measure(
            label,
            style = TextStyle(color = ink, fontSize = (rect.height * 0.5f).sp, fontWeight = FontWeight.Bold, fontFamily = style.fontFamilyOverride ?: style.font.family),
            maxLines = 1,
            density = density,
            layoutDirection = layoutDirection,
        )
    val icon = height * 0.56f
    val padding = height * 0.34f
    val gap = height * 0.2f
    val width = padding * 2f + icon + gap + measured.size.width
    val left = (rect.left + rect.right) / 2f * scale - width / 2f
    val top = rect.top * scale
    drawRoundRect(ink.copy(alpha = ink.alpha * 0.16f), Offset(left, top), Size(width, height), CornerRadius(height / 2f))
    val iconTopLeft = Offset(left + padding, top + (height - icon) / 2f)
    val painter = style.deviceIcon
    if (painter != null) {
        translate(iconTopLeft.x, iconTopLeft.y) { with(painter) { draw(Size(icon, icon), colorFilter = ColorFilter.tint(ink)) } }
    } else {
        val center = Offset(iconTopLeft.x + icon / 2f, iconTopLeft.y + icon / 2f)
        drawCircle(ink, icon * 0.46f, center, style = Stroke(icon * 0.12f))
        drawCircle(ink, icon * 0.16f, center)
    }
    drawText(measured, topLeft = Offset(left + padding + icon + gap, top + (height - measured.size.height) / 2f))
}

/** The glass material's layer for the media card [layout] on a picture of this size, or null to keep the drawn glass. */
internal fun mediaCardGlassLayer(
    style: LyricsImageStyle,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    layout: MediaCardLayout,
    scale: Float,
    widthPx: Int,
    heightPx: Int,
    layoutDirection: LayoutDirection,
): ImageBitmap? {
    val card = layout.card
    val shape = PosterGlassShape(card.left * scale, card.top * scale, card.right * scale, card.bottom * scale, layout.radius * 1.5f * scale)
    return posterGlassLayer(style, blurredArtwork, palette, widthPx, heightPx, layoutDirection, shape)
}
