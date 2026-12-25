package com.metrolist.android.recap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.android.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The words and artwork of the share card, already translated. */
data class RecapShareCard(
    val title: String,
    val subtitle: String,
    val totalValue: String,
    val totalLabel: String,
    val topSongLabel: String,
    val topSongTitle: String,
    val topSongArtist: String,
    val topSongArtwork: String?,
    val artistsLabel: String,
    val artists: List<String>,
    /** Label and value, up to three. */
    val figures: List<Pair<String, String>>,
    val personality: String,
    val footer: String,
)

private const val WIDTH = 1080
private const val HEIGHT = 1920
private const val MARGIN = 96f
private const val CONTENT = WIDTH - MARGIN * 2
private const val ARTWORK_PX = 600

/** Draws the card at a fixed 1080 by 1920, independent of the phone's screen. */
suspend fun renderRecapShare(
    context: Context,
    card: RecapShareCard,
): ImageBitmap {
    val artwork =
        card.topSongArtwork?.let { url ->
            val request =
                ImageRequest
                    .Builder(context)
                    .data(url)
                    .size(ARTWORK_PX)
                    .allowHardware(false)
                    .build()
            (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()
        }
    return withContext(Dispatchers.Default) { drawCard(context, card, artwork) }
}

private fun drawCard(
    context: Context,
    card: RecapShareCard,
    artwork: Bitmap?,
): ImageBitmap {
    val image = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(image)
    val display = ResourcesCompat.getFont(context, R.font.silkscreen_regular) ?: Typeface.MONOSPACE
    val mono = Typeface.MONOSPACE
    val monoBold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    val primary = RecapTextPrimary.toArgb()
    val secondary = RecapTextSecondary.toArgb()
    val accent = RecapAccent.toArgb()
    val border = RecapBorder.toArgb()
    val fill = Paint()
    val stroke =
        Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = border
        }

    /** Shrinks the text to fit [maxWidth] and cuts it off only below half the size. */
    fun text(
        value: String,
        x: Float,
        baseline: Float,
        size: Float,
        color: Int,
        face: Typeface,
        maxWidth: Float = CONTENT,
        centred: Boolean = true,
    ) {
        val paint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = face
                textSize = size
                this.color = color
            }
        val width = paint.measureText(value)
        if (width > maxWidth) paint.textSize = (size * maxWidth / width).coerceAtLeast(size * 0.5f)
        val shown = TextUtils.ellipsize(value, paint, maxWidth, TextUtils.TruncateAt.END).toString()
        paint.textAlign = if (centred) Paint.Align.CENTER else Paint.Align.LEFT
        canvas.drawText(shown, x, baseline, paint)
    }

    fun block(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        color: Int,
    ) {
        fill.color = color
        canvas.drawRect(left, top, right, bottom, fill)
    }

    val centre = WIDTH / 2f
    canvas.drawColor(RecapBackground.toArgb())
    canvas.drawRect(48f, 48f, WIDTH - 48f, HEIGHT - 48f, stroke)

    text(card.title, centre, 196f, 88f, primary, display)
    text(card.subtitle, centre, 256f, 32f, secondary, mono)
    block(centre - 90f, 292f, centre + 90f, 298f, accent)

    text(card.totalValue, centre, 448f, 128f, accent, display)
    text(card.totalLabel, centre, 504f, 30f, secondary, mono)

    // Artwork in the same stepped frame as on screen.
    val frame = 440f
    val left = centre - frame / 2f
    val top = 560f
    val step = 16f
    block(left + step, top, left + frame - step, top + frame, primary)
    block(left, top + step, left + frame, top + frame - step, primary)
    val inner = RectF(left + step, top + step, left + frame - step, top + frame - step)
    block(inner.left, inner.top, inner.right, inner.bottom, RecapSurface.toArgb())
    if (artwork != null) {
        // Centre crop: wide video thumbnails must not be squeezed into the square.
        val side = minOf(artwork.width, artwork.height)
        val x = (artwork.width - side) / 2
        val y = (artwork.height - side) / 2
        canvas.drawBitmap(artwork, Rect(x, y, x + side, y + side), inner, Paint(Paint.FILTER_BITMAP_FLAG))
    }
    text(card.topSongLabel, centre, 1060f, 28f, accent, mono)
    text(card.topSongTitle, centre, 1114f, 46f, primary, monoBold)
    text(card.topSongArtist, centre, 1162f, 32f, secondary, mono)

    block(MARGIN, 1204f, WIDTH - MARGIN, 1207f, border)
    text(card.artistsLabel, MARGIN, 1262f, 28f, secondary, mono, centred = false)
    card.artists.take(5).forEachIndexed { index, name ->
        val baseline = 1326f + index * 58f
        text("${index + 1}", MARGIN, baseline, 36f, accent, display, 60f, centred = false)
        text(name, MARGIN + 72f, baseline, if (index == 0) 44f else 36f, primary, monoBold, CONTENT - 72f, centred = false)
    }

    val figures = card.figures.take(3)
    if (figures.isNotEmpty()) {
        val gap = 16f
        val cell = (CONTENT - gap * (figures.size - 1)) / figures.size
        figures.forEachIndexed { index, (label, value) ->
            val x = MARGIN + index * (cell + gap)
            canvas.drawRect(x, 1610f, x + cell, 1740f, stroke)
            text(value, x + cell / 2f, 1682f, 44f, primary, display, cell - 24f)
            text(label, x + cell / 2f, 1720f, 22f, secondary, mono, cell - 24f)
        }
    }

    text(card.personality, centre, 1800f, 40f, accent, display)
    text(card.footer, centre, 1848f, 24f, secondary, mono)
    return image.asImageBitmap()
}
