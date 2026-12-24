/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/** A rounded rectangle of glass on the poster, in pixels of the picture. */
data class PosterGlassShape(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val radius: Float,
)

/** How the last glass was made: with the lens (refraction and rim light), as a blurred tint only, or not at all. */
enum class PosterGlassMode { LENS, BLUR, UNAVAILABLE }

/** Glass made by the platform's own glass material, so shared and exported pictures can use it too. */
interface PosterGlassMaterial {
    /**
     * The glass of [shape] over [backdrop], as a picture as big as the shape (transparent outside its rounded corners),
     * or null when this device cannot make it. Called off the main thread.
     */
    fun render(
        backdrop: ImageBitmap,
        shape: PosterGlassShape,
    ): ImageBitmap?

    /** How the most recent [render] ended, or null before the first one. */
    fun lastMode(): PosterGlassMode?
}

/** The platform's glass material for the share pictures and videos; null where there is none. */
val LocalPosterGlassMaterial = staticCompositionLocalOf<PosterGlassMaterial?> { null }

private data class GlassKey(
    val material: PosterGlassMaterial,
    val artwork: ImageBitmap?,
    val ground: Color,
    val width: Int,
    val height: Int,
    val shape: PosterGlassShape,
)

private val glassCache = object : LinkedHashMap<GlassKey, ImageBitmap?>(16, 0.75f, true) {}

/** The backdrop that glass sits on, drawn like the poster draws it. */
internal fun posterBackdropBitmap(
    style: LyricsImageStyle,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    widthPx: Int,
    heightPx: Int,
    layoutDirection: LayoutDirection,
): ImageBitmap {
    val backdrop = ImageBitmap(widthPx, heightPx)
    CanvasDrawScope().draw(Density(1f), layoutDirection, Canvas(backdrop), Size(widthPx.toFloat(), heightPx.toFloat())) {
        drawMediaCardBackdrop(style, blurredArtwork, palette)
    }
    return backdrop
}

/**
 * The glass layer for [shape] when the Glass background is chosen and the platform has a glass material. The still backdrop of
 * a glass poster never changes during a video, so each layer is made once and reused for every frame.
 */
internal fun posterGlassLayer(
    style: LyricsImageStyle,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    widthPx: Int,
    heightPx: Int,
    layoutDirection: LayoutDirection,
    shape: PosterGlassShape,
    backdrop: () -> ImageBitmap = { posterBackdropBitmap(style, blurredArtwork, palette, widthPx, heightPx, layoutDirection) },
): ImageBitmap? {
    val material = style.glassMaterial ?: return null
    if (style.background != LyricsImageBackground.GLASS) return null
    val key = GlassKey(material, blurredArtwork, style.backgroundColor, widthPx, heightPx, shape)
    synchronized(glassCache) {
        if (glassCache.containsKey(key)) return glassCache[key]
    }
    val layer = runCatching { material.render(backdrop(), shape) }.getOrNull()
    synchronized(glassCache) {
        glassCache[key] = layer
        while (glassCache.size > 16) glassCache.remove(glassCache.keys.first())
    }
    return layer
}
