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
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
import com.metrolist.shared.ui.theme.getGradientColors
import kotlin.math.roundToInt

internal enum class LyricsPosterStyle { CLASSIC, GLASS_CARD, FOCUS, PLAYER }

internal enum class LyricsImageBackground { GLASS, SOLID, BLUR, GRADIENT }

internal enum class LyricsPosterWeight(
    val fontWeight: FontWeight,
) {
    NORMAL(FontWeight.Normal),
    MEDIUM(FontWeight.Medium),
    BOLD(FontWeight.Bold),
    EXTRABOLD(FontWeight.ExtraBold),
}

/** [aspect] is the image height divided by its width; a story has its own layout and ignores it. */
internal enum class LyricsPosterFormat(
    val story: Boolean,
    val aspect: Float,
) {
    SQUARE(false, 1f),
    PORTRAIT(false, 5f / 4f),
    LANDSCAPE(false, 9f / 16f),
    STORY(true, 16f / 9f),
}

internal enum class LyricsPosterFont(
    val family: FontFamily,
) {
    SANS(FontFamily.SansSerif),
    SERIF(FontFamily.Serif),
    MONO(FontFamily.Monospace),
    HANDWRITING(FontFamily.Cursive),
    NUNITO_BOLD(FontFamily.SansSerif),
    NUNITO_EXTRABOLD(FontFamily.SansSerif),
    PLUS_JAKARTA_BOLD(FontFamily.SansSerif),
    POPPINS_BOLD(FontFamily.SansSerif),
    FIRA_SANS_BOLD(FontFamily.SansSerif),
    ARCHIVO_BLACK(FontFamily.SansSerif),
    CRIMSON_BOLD(FontFamily.Serif),
    COMIC_RELIEF_BOLD(FontFamily.SansSerif),
}

/** Backdrops follow the cover's colors, so the blurred artwork is pushed a little past its natural saturation. */
internal val ArtworkBackdropFilter: ColorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.4f) })

internal data class LyricsImageStyle(
    val background: LyricsImageBackground = LyricsImageBackground.SOLID,
    val posterStyle: LyricsPosterStyle = LyricsPosterStyle.CLASSIC,
    val backgroundColor: Color = Color(0xFF242424),
    val textColor: Color = Color.White,
    val secondaryColor: Color = Color.White.copy(alpha = 0.7f),
    val alignment: TextAlign = TextAlign.Center,
    val textScale: Float = 1f,
    val contentScale: Float = 1f,
    val font: LyricsPosterFont = LyricsPosterFont.SANS,
    val fontFamilyOverride: FontFamily? = null,
    val glassEnabled: Boolean = false,
    val glassStyle: String = "BLUR",
    val glassTint: Float = 0.55f,
    val weight: LyricsPosterWeight? = null,
    /** When set, lyrics after this many characters are drawn faint; used for the animated video. */
    val revealedChars: Int? = null,
    /** Square outer corners, for video frames that have no transparency. */
    val flatFrame: Boolean = false,
    /** Where the line being sung starts in the lyrics; earlier lines are drawn softer. */
    val activeFrom: Int? = null,
    /** Where the lyrics are in the song, for the progress bar of the Player style. */
    val songPositionMs: Long? = null,
    val songDurationMs: Long? = null,
    /** Small output label of the media card, such as the app name. */
    val deviceLabel: String? = null,
    /** Strength of the glow around the sung lyric line, 0 when the glow is off. */
    val glow: Float = 0f,
    /** The app's logo, drawn in the output pill of the media card. */
    val deviceIcon: Painter? = null,
    /** Colours and pattern picked by the user for the gradient background of the Player poster. */
    val customGradient: PosterGradient? = null,
    /** Where, how big and how turned the media card sits on the Player poster. */
    val cardTransform: PosterCardTransform? = null,
    /** Time into the video, which moves an animated gradient; 0 for pictures. */
    val motionTimeMs: Long = 0L,
    /** How the words of the sung line light up in the video; the share dialog starts from the app's lyric animation setting. */
    val wordAnimation: LyricsAnimationStyle = LyricsAnimationStyle.APPLE,
    /** The platform's glass material for the Glass background, and the glass it made for this picture's card. */
    val glassMaterial: PosterGlassMaterial? = null,
    val glassLayer: ImageBitmap? = null,
)

/** The shapes the gradient background of the Player poster can take. */
internal enum class PosterGradientPattern { LINEAR, RADIAL, GLOW, AURORA }

/** How a gradient moves in a video: not at all, drifting, breathing or turning. */
internal enum class PosterGradientMotion { NONE, FLOW, PULSE, ROTATE }

/** [angle] is in degrees, 0 running top to bottom and 90 running left to right; the first colour is where the pattern begins. */
internal data class PosterGradient(
    val pattern: PosterGradientPattern,
    val colors: List<Color>,
    val angle: Float = 35f,
    val motion: PosterGradientMotion = PosterGradientMotion.NONE,
)

/**
 * [offsetX] and [offsetY] move the card by that fraction of the canvas, [rotation] is in degrees and [scale] is 1 for the
 * natural size. [tiltX] leans the card around its vertical axis and [tiltY] around its horizontal axis, both in degrees.
 */
internal data class PosterCardTransform(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotation: Float = 0f,
    val scale: Float = 1f,
    val tiltX: Float = 0f,
    val tiltY: Float = 0f,
) {
    val isIdentity: Boolean get() = offsetX == 0f && offsetY == 0f && rotation == 0f && scale == 1f && tiltX == 0f && tiltY == 0f
}

internal fun DrawScope.drawCover(
    image: ImageBitmap,
    topLeft: Offset,
    side: Float,
) {
    val crop = minOf(image.width, image.height)
    drawImage(
        image,
        srcOffset = IntOffset((image.width - crop) / 2, (image.height - crop) / 2),
        srcSize = IntSize(crop, crop),
        dstOffset = IntOffset(topLeft.x.toInt(), topLeft.y.toInt()),
        dstSize = IntSize(side.toInt(), side.toInt()),
        filterQuality = FilterQuality.High,
    )
}

internal fun prepareLyricsArtwork(
    image: ImageBitmap,
    blurRadius: Int = 6,
): Pair<List<Color>, ImageBitmap> {
    val paletteSample = ImageBitmap(64, 64)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(paletteSample), Size(64f, 64f)) {
        drawRect(Color.Black)
        drawCover(image, Offset.Zero, 64f)
    }
    val palettePixels = IntArray(64 * 64)
    paletteSample.readPixels(palettePixels)
    val palette = lyricsArtworkPalette(palettePixels)

    // The backdrop is stretched over the whole poster, so it needs far more samples than the palette
    // does; the radius scales with the sample so the blur looks the same as before, only smoother.
    val side = BACKDROP_SAMPLE
    val factor = side / 64
    val sample = ImageBitmap(side, side)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(sample), Size(side.toFloat(), side.toFloat())) {
        drawRect(Color.Black)
        drawCover(image, Offset.Zero, side.toFloat())
    }
    val pixels = IntArray(side * side)
    sample.readPixels(pixels)
    val blurred = blurLyricsArtwork(pixels, side, side, blurRadius.coerceIn(0, 9) * factor)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(sample), Size(side.toFloat(), side.toFloat())) {
        blurred.forEachIndexed { index, pixel ->
            drawRect(Color(pixel), Offset((index % side).toFloat(), (index / side).toFloat()), Size(1f, 1f))
        }
    }
    return palette to sample
}

private const val BACKDROP_SAMPLE = 192

internal fun renderLyricsImage(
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
    sizePx: Int = 2160,
    story: Boolean = false,
    aspect: Float = 1f,
    storyBackgroundColor: Color = style.backgroundColor,
    storyCardColor: Color = style.backgroundColor,
    storyTextColor: Color = style.textColor,
    storySecondaryColor: Color = style.secondaryColor,
    shareUrl: String? = null,
): ImageBitmap {
    if (style.posterStyle == LyricsPosterStyle.GLASS_CARD) {
        return renderGlassLyricsPoster(
            lyrics,
            title,
            artist,
            appName,
            artwork,
            blurredArtwork,
            palette,
            style,
            textMeasurer,
            logo,
            layoutDirection,
            sizePx,
            story,
            aspect,
        )
    }
    if (style.posterStyle == LyricsPosterStyle.CLASSIC && !story) {
        return renderClassicCardLyricsPoster(
            lyrics,
            title,
            artist,
            appName,
            artwork,
            blurredArtwork,
            palette,
            style,
            textMeasurer,
            layoutDirection,
            sizePx,
            aspect,
        )
    }
    if (style.posterStyle == LyricsPosterStyle.FOCUS) {
        return renderFocusLyricsPoster(
            lyrics,
            title,
            artist,
            appName,
            artwork,
            blurredArtwork,
            palette,
            style,
            textMeasurer,
            logo,
            layoutDirection,
            sizePx,
            if (story) 16f / 9f else aspect,
            square = !story,
        )
    }
    if (style.posterStyle == LyricsPosterStyle.PLAYER) {
        return renderPlayerLyricsPoster(
            lyrics,
            title,
            artist,
            artwork,
            blurredArtwork,
            palette,
            style,
            textMeasurer,
            layoutDirection,
            sizePx,
            if (story) 16f / 9f else aspect,
            square = !story,
        )
    }
    val bitmap = ImageBitmap(sizePx, if (story) sizePx * 16 / 9 else (sizePx * aspect).roundToInt())
    val scale = sizePx / 340f
    val density = Density(scale, fontScale = 1f)
    val layout = lyricsImageLayout(style.contentScale, story, canvasHeight = 340f * aspect)
    val contentScale = layout.contentScale
    val padding = layout.padding * scale
    val width = layout.lyricsWidth * scale
    val lyricsTop = layout.lyricsTop * scale
    val lyricsHeight = layout.lyricsHeight * scale
    val lyricsInsetX = if (story) 18f * contentScale * scale else 0f
    val lyricsInsetY = if (story) 12f * contentScale * scale else 0f
    val textWidth = width - 2 * lyricsInsetX
    val textHeight = lyricsHeight - 2 * lyricsInsetY
    val textLeft = padding + lyricsInsetX
    val textStyle =
        TextStyle(
            color = style.textColor,
            fontWeight =
                style.weight?.fontWeight
                    ?: if (style.font == LyricsPosterFont.NUNITO_EXTRABOLD) FontWeight.ExtraBold else FontWeight.Bold,
            fontFamily = style.fontFamilyOverride ?: style.font.family,
            textAlign = style.alignment,
        )

    fun lyricsText(size: Float) =
        buildAnnotatedString {
            lyrics.lines().forEachIndexed { index, line ->
                if (index > 0) {
                    withStyle(ParagraphStyle(lineHeight = (size * 0.5f).sp)) {
                        withStyle(SpanStyle(fontSize = (size * 0.5f).sp)) { append('\u200B') }
                    }
                }
                withStyle(ParagraphStyle(lineHeight = (size * 1.2f).sp)) { append(line) }
            }
        }.revealed(style)

    fun measureLyrics(size: Float) =
        textMeasurer.measure(
            lyricsText(size),
            style = textStyle.copy(fontSize = size.sp, lineHeight = (size * 1.2f).sp),
            constraints = Constraints(minWidth = textWidth.toInt(), maxWidth = textWidth.toInt()),
            density = density,
            layoutDirection = layoutDirection,
        )
    val fit =
        fitLyricsImageText(textHeight, style.textScale, maxFontSize = if (story) 34f else 50f) {
            measureLyrics(it).size.height.toFloat()
        }
    val lyricsLayout = measureLyrics(fit.fontSize)
    val renderedLyricsHeight = lyricsLayout.size.height * fit.drawScale
    val footerTop =
        if (story) {
            minOf(layout.footerTop, layout.lyricsTop + 12f * contentScale + renderedLyricsHeight / scale + 18f * contentScale)
        } else {
            layout.footerTop
        }
    val cardBottom = if (story) footerTop + 34f * contentScale else 0f
    val cardHeight = if (story) cardBottom - layout.cardTop else 0f
    val verticalOffset = if (story) ((340f * 16f / 9f - cardHeight) / 2f) - layout.cardTop else 0f
    val verticalOffsetPx = verticalOffset * scale
    val textTop =
        lyricsTop + lyricsInsetY + verticalOffsetPx +
            if (story) 0f else (textHeight - renderedLyricsHeight) / 2f
    val textClipHeight = if (story) renderedLyricsHeight else textHeight
    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        val path =
            Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(if (story || style.flatFrame) 0f else 20 * scale)))
            }
        clipPath(path) {
            drawRect(style.backgroundColor)
            when (style.background) {
                LyricsImageBackground.SOLID -> {
                    Unit
                }

                LyricsImageBackground.BLUR, LyricsImageBackground.GLASS -> {
                    blurredArtwork?.let {
                        drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High, colorFilter = ArtworkBackdropFilter)
                        if (style.background == LyricsImageBackground.GLASS && style.glassEnabled) {
                            val styleTint =
                                when (style.glassStyle) {
                                    "FROSTED" -> 0.65f
                                    "CLEAR" -> 0.22f
                                    else -> 0.42f
                                }
                            drawRect(style.backgroundColor.copy(alpha = (styleTint * style.glassTint).coerceIn(0f, 0.65f)))
                            drawRect(Color.Black.copy(alpha = if (style.glassStyle == "CLEAR") 0.48f else 0.55f))
                            val inset = 4f * scale
                            val edgeSize = Size(size.width - 2 * inset, size.height - 2 * inset)
                            val corner = CornerRadius(16f * scale)
                            drawRoundRect(
                                Color.Black.copy(alpha = 0.18f),
                                topLeft = Offset(inset, inset + 2f * scale),
                                size = edgeSize,
                                cornerRadius = corner,
                                style =
                                    Stroke(3f * scale),
                            )
                            drawRoundRect(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(
                                            alpha =
                                                if (style.glassStyle ==
                                                    "CLEAR"
                                                ) {
                                                    0.65f
                                                } else {
                                                    0.35f
                                                },
                                        ),
                                        Color.White.copy(alpha = 0.06f),
                                    ),
                                ),
                                topLeft = Offset(inset, inset),
                                size = edgeSize,
                                cornerRadius = corner,
                                style = Stroke(scale),
                            )
                        } else {
                            drawRect(Color.Black.copy(alpha = if (style.background == LyricsImageBackground.GLASS) 0.36f else 0.28f))
                        }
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
            artwork?.let {
                val topLeft = Offset(layout.artworkX * scale, (layout.artworkTop + verticalOffset) * scale)
                val artworkSide = layout.artworkSize * scale
                if (story) {
                    val artworkClip =
                        Path().apply {
                            addRoundRect(
                                RoundRect(
                                    topLeft.x,
                                    topLeft.y,
                                    topLeft.x + artworkSide,
                                    topLeft.y + artworkSide,
                                    CornerRadius(18 * scale),
                                ),
                            )
                        }
                    clipPath(artworkClip) { drawCover(it, topLeft, artworkSide) }
                } else {
                    drawCover(it, topLeft, artworkSide)
                }
            }

            fun label(
                text: String,
                x: Float,
                y: Float,
                fontSize: Float,
                color: Color,
                maxWidth: Float,
                shrinkToFit: Boolean = false,
            ) {
                fun measure(fontSize: Float) =
                    textMeasurer.measure(
                        text,
                        style =
                            TextStyle(
                                color = color,
                                fontSize = fontSize.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Start,
                            ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints =
                            Constraints(
                                minWidth = 0,
                                maxWidth = (maxWidth * scale).toInt(),
                            ),
                        density = density,
                        layoutDirection = layoutDirection,
                    )
                var resolvedFontSize = fontSize
                var textLayout = measure(resolvedFontSize)
                while (shrinkToFit && (textLayout.didOverflowWidth || (textLayout.lineCount > 0 && textLayout.isLineEllipsized(0))) &&
                    resolvedFontSize > 4f
                ) {
                    resolvedFontSize = (resolvedFontSize - 0.25f).coerceAtLeast(4f)
                    textLayout = measure(resolvedFontSize)
                }
                drawText(textLayout, topLeft = Offset(x * scale, y * scale))
            }
            val headerX =
                if (story && artwork != null) {
                    layout.artworkX + layout.artworkSize + 14f * contentScale
                } else if (story) {
                    layout.padding + 18f * contentScale
                } else if (artwork == null) {
                    layout.padding
                } else {
                    layout.padding + 80f * contentScale
                }
            val headerWidth =
                if (story && artwork != null) {
                    layout.lyricsWidth - (headerX - layout.padding) - 18f * contentScale
                } else if (story) {
                    layout.lyricsWidth - 36f * contentScale
                } else {
                    340f - layout.padding - headerX
                }
            label(
                title,
                headerX,
                layout.titleTop + verticalOffset,
                20f * contentScale,
                style.textColor,
                headerWidth,
            )
            label(
                artist,
                headerX,
                layout.artistTop + verticalOffset,
                16f * contentScale,
                style.secondaryColor,
                headerWidth,
            )
            val textX = textLeft + lyricsPosterScaleOffset(style.alignment, layoutDirection, textWidth, fit.drawScale)
            clipRect(textLeft, textTop, textLeft + textWidth, textTop + textClipHeight) {
                translate(textX, textTop) {
                    scale(fit.drawScale, pivot = Offset.Zero) { drawText(lyricsLayout) }
                }
            }
            val footerScale = scale * contentScale
            drawCircle(
                style.secondaryColor,
                radius = (if (story) 10 else 22) * footerScale,
                center =
                    Offset(
                        padding + (if (story) 28f else 22f) * footerScale,
                        (footerTop + verticalOffset) * scale + (if (story) 14 else 22) * footerScale,
                    ),
            )
            translate(
                padding + (if (story) 18f else 3f) * footerScale,
                (footerTop + verticalOffset) * scale + (if (story) 4 else 3) * footerScale,
            ) {
                with(logo) {
                    draw(
                        Size((if (story) 20 else 38) * footerScale, (if (story) 20 else 38) * footerScale),
                        colorFilter = ColorFilter.tint(style.backgroundColor),
                    )
                }
            }
            label(
                appName,
                layout.padding + (if (story) 44f else 52f) * contentScale,
                footerTop + verticalOffset + (if (story) 8f else 13f) * contentScale,
                (if (story) 12f else 14f) * contentScale,
                style.secondaryColor,
                layout.lyricsWidth - (if (story) 62f else 52f) * contentScale,
            )
            if (story && shareUrl != null) {
                label(
                    shareUrl,
                    layout.padding + 44f * contentScale,
                    footerTop + verticalOffset + 20f * contentScale,
                    7f * contentScale,
                    style.secondaryColor,
                    layout.lyricsWidth - 62f * contentScale,
                    shrinkToFit = true,
                )
            }
        }
    }
    return bitmap
}
