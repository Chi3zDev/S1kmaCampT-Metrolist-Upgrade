package com.metrolist.android.streak

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlin.math.min

internal data class StreakShareDay(
    val label: String,
    val counted: Boolean,
    val today: Boolean,
)

/** Only aggregate streak information and weekday labels are rendered; no account or listening history. */
internal data class StreakShareContent(
    val title: String,
    val current: Int,
    val daysLabel: String,
    val level: String,
    val nextLevel: String?,
    val levelProgress: Float,
    val weekLabel: String,
    val weekdays: List<StreakShareDay>,
    val longest: Int,
    val longestLabel: String,
    val total: Int,
    val totalLabel: String,
    val todayCounted: Boolean,
)

internal data class StreakShareStyle(
    val accent: Int,
    val variant: Int,
    val extinguished: Boolean,
    val background: Int,
    val foreground: Int,
    val glowStrength: Float,
)

private const val SHARE_WIDTH = 1080
private const val STORY_HEIGHT = 1920

internal fun renderStreakShare(
    context: Context,
    content: StreakShareContent,
    style: StreakShareStyle,
    story: Boolean,
): ImageBitmap {
    require(content.weekdays.size == 7)
    val bitmap = Bitmap.createBitmap(SHARE_WIDTH, if (story) STORY_HEIGHT else SHARE_WIDTH, Bitmap.Config.ARGB_8888)
    val painter = StreakSharePainter(Canvas(bitmap), style)
    val artwork = loadFlameArtwork(context)[style.variant.coerceIn(0, 6)]
    if (story) {
        painter.story(content, artwork)
    } else {
        painter.square(content, artwork)
    }
    return bitmap.asImageBitmap()
}

/** Draws one of the supplied vector flames centred inside the given box. */
internal fun drawFlameArtwork(
    canvas: Canvas,
    artwork: FlameArtwork,
    centerX: Float,
    centerY: Float,
    maxWidth: Float,
    maxHeight: Float,
    extinguished: Boolean,
) {
    val bounds = RectF()
    artwork.layers.forEach { layer ->
        val box = layer.path.getBounds()
        bounds.union(box.left, box.top, box.right, box.bottom)
    }
    val scale = min(maxWidth / bounds.width(), maxHeight / bounds.height())
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    if (extinguished) paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    canvas.save()
    canvas.translate(centerX - bounds.centerX() * scale, centerY - bounds.centerY() * scale)
    canvas.scale(scale, scale)
    artwork.layers.forEach { layer ->
        val box = layer.path.getBounds()
        paint.color = Color.BLACK
        if (extinguished) paint.alpha = 153
        paint.shader = LinearGradient(0f, box.top, 0f, box.bottom, layer.top.toArgb(), layer.bottom.toArgb(), Shader.TileMode.CLAMP)
        canvas.drawPath(layer.path.asAndroidPath(), paint)
    }
    paint.shader = null
    paint.color = Color.WHITE
    paint.alpha = if (extinguished) 43 else (artwork.highlightAlpha * 255).toInt()
    canvas.drawPath(artwork.highlight.asAndroidPath(), paint)
    canvas.restore()
}

private class StreakSharePainter(
    private val canvas: Canvas,
    private val style: StreakShareStyle,
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accent = style.accent
    private val foreground = style.foreground
    private val secondary = alpha(foreground, 175)

    fun story(
        content: StreakShareContent,
        artwork: FlameArtwork,
    ) {
        background(STORY_HEIGHT.toFloat(), 540f, 540f, 620f)
        text(content.title.uppercase(), 540f, 170f, 38f, secondary, 920f, spacing = 0.16f)
        flameRing(artwork, content.todayCounted, 540f, 540f, 285f)
        text(content.current.toString(), 540f, 1128f, 300f, foreground, 920f, font = blackFont)
        text(content.daysLabel.uppercase(), 540f, 1196f, 36f, secondary, 920f, spacing = 0.14f)
        pill(content.level, 540f, 1278f, 88f, 46f, 800f)
        week(content, 64f, 1352f, 1016f, 1562f, 32f)
        stat(content.longest, content.longestLabel, 64f, 1586f, 528f, 1746f)
        stat(content.total, content.totalLabel, 552f, 1586f, 1016f, 1746f)
        content.nextLevel?.let { label ->
            text(label, 540f, 1794f, 30f, secondary, 840f)
            bar(120f, 1814f, 960f, 1828f, content.levelProgress)
        }
        text("Metrolist", 540f, 1880f, 34f, foreground, 920f)
    }

    fun square(
        content: StreakShareContent,
        artwork: FlameArtwork,
    ) {
        background(SHARE_WIDTH.toFloat(), 300f, 360f, 520f)
        text(content.title.uppercase(), 540f, 92f, 32f, secondary, 920f, spacing = 0.16f)
        flameRing(artwork, content.todayCounted, 300f, 362f, 200f)
        text(content.current.toString(), 770f, 388f, 250f, foreground, 470f, font = blackFont)
        text(content.daysLabel.uppercase(), 770f, 446f, 28f, secondary, 460f, spacing = 0.12f)
        pill(content.level, 770f, 522f, 72f, 36f, 420f)
        week(content, 48f, 618f, 1032f, 810f, 28f)
        stat(content.longest, content.longestLabel, 48f, 832f, 528f, 992f)
        stat(content.total, content.totalLabel, 552f, 832f, 1032f, 992f)
        text("Metrolist", 540f, 1048f, 30f, foreground, 920f)
    }

    private fun background(
        height: Float,
        glowX: Float,
        glowY: Float,
        glowRadius: Float,
    ) {
        canvas.drawColor(style.background)
        val top = ColorUtils.blendARGB(style.background, accent, style.glowStrength)
        paint.shader = LinearGradient(0f, 0f, 0f, height * 0.75f, top, style.background, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, SHARE_WIDTH.toFloat(), height, paint)
        val glow = alpha(accent, (style.glowStrength * 340).toInt().coerceAtMost(130))
        paint.shader = RadialGradient(glowX, glowY, glowRadius, glow, alpha(accent, 0), Shader.TileMode.CLAMP)
        canvas.drawCircle(glowX, glowY, glowRadius, paint)
        paint.shader = null
        if (style.extinguished) return
        repeat(44) { index ->
            val x = ((index * 37 + 11) % 100) / 100f * SHARE_WIDTH
            val y = ((index * 29 + 7) % 100) / 100f * height * 0.72f
            fill(alpha(accent, 40 + (index * 53) % 130))
            canvas.drawCircle(x, y, 2.5f + ((index * 17) % 25) / 5f, paint)
        }
    }

    /** The ring and check mark mirror the streak page: complete once today has counted. */
    private fun flameRing(
        artwork: FlameArtwork,
        todayCounted: Boolean,
        x: Float,
        y: Float,
        radius: Float,
    ) {
        stroke(alpha(accent, if (todayCounted) 255 else 55), radius * 0.07f)
        canvas.drawCircle(x, y, radius, paint)
        drawFlameArtwork(canvas, artwork, x, y - radius * 0.04f, radius * 1.2f, radius * 1.38f, style.extinguished)
        if (!todayCounted) return
        val offset = radius * 0.707f
        val badge = radius * 0.19f
        fill(accent)
        canvas.drawCircle(x + offset, y + offset, badge, paint)
        check(x + offset, y + offset, badge, onAccent())
    }

    private fun pill(
        label: String,
        x: Float,
        y: Float,
        height: Float,
        size: Float,
        maxWidth: Float,
    ) {
        paint.typeface = boldFont
        paint.textSize = size
        paint.letterSpacing = 0f
        val width = min(paint.measureText(label), maxWidth) + height
        val rect = RectF(x - width / 2f, y - height / 2f, x + width / 2f, y + height / 2f)
        fill(alpha(accent, 45))
        canvas.drawRoundRect(rect, height / 2f, height / 2f, paint)
        stroke(alpha(accent, 170), 3f)
        canvas.drawRoundRect(rect, height / 2f, height / 2f, paint)
        text(label, x, y + size * 0.35f, size, accent, maxWidth)
    }

    private fun panel(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) {
        fill(alpha(foreground, 18))
        canvas.drawRoundRect(left, top, right, bottom, 48f, 48f, paint)
        stroke(alpha(accent, 85), 3f)
        canvas.drawRoundRect(left, top, right, bottom, 48f, 48f, paint)
    }

    private fun week(
        content: StreakShareContent,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radius: Float,
    ) {
        panel(left, top, right, bottom)
        text(content.weekLabel, (left + right) / 2f, top + radius + 24f, radius, secondary, right - left - 80f)
        val step = (right - left) / 7f
        val circleY = bottom - radius - 22f
        content.weekdays.forEachIndexed { index, day ->
            val x = left + step * (index + 0.5f)
            text(day.label, x, circleY - radius - 16f, radius * 0.92f, foreground, step)
            fill(if (day.counted) accent else alpha(foreground, 24))
            canvas.drawCircle(x, circleY, radius, paint)
            if (day.counted) {
                check(x, circleY, radius, onAccent())
            } else if (day.today) {
                stroke(accent, 4f)
                canvas.drawCircle(x, circleY, radius - 2f, paint)
            }
        }
    }

    private fun stat(
        value: Int,
        label: String,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) {
        panel(left, top, right, bottom)
        val x = (left + right) / 2f
        text(value.toString(), x, top + 88f, 76f, accent, right - left - 40f, font = blackFont)
        text(label, x, bottom - 28f, 29f, secondary, right - left - 40f)
    }

    private fun bar(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        progress: Float,
    ) {
        val radius = (bottom - top) / 2f
        fill(alpha(foreground, 35))
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint)
        fill(accent)
        val end = left + (right - left) * progress.coerceIn(0f, 1f)
        canvas.drawRoundRect(left, top, end.coerceAtLeast(left + radius * 2f), bottom, radius, radius, paint)
    }

    private fun check(
        x: Float,
        y: Float,
        radius: Float,
        color: Int,
    ) {
        stroke(color, radius * 0.19f)
        val path =
            Path().apply {
                moveTo(x - radius * 0.42f, y + radius * 0.02f)
                lineTo(x - radius * 0.12f, y + radius * 0.32f)
                lineTo(x + radius * 0.44f, y - radius * 0.3f)
            }
        canvas.drawPath(path, paint)
    }

    /** Long translations shrink to fit instead of being cut off. */
    private fun text(
        value: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        maxWidth: Float,
        font: Typeface = boldFont,
        spacing: Float = 0f,
    ) {
        fill(color)
        paint.typeface = font
        paint.textSize = size
        paint.letterSpacing = spacing
        paint.textAlign = Paint.Align.CENTER
        val width = paint.measureText(value)
        if (width > maxWidth) paint.textSize = size * maxWidth / width
        canvas.drawText(value, x, y, paint)
    }

    private fun fill(color: Int) {
        paint.style = Paint.Style.FILL
        paint.color = color
    }

    private fun stroke(
        color: Int,
        width: Float,
    ) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = width
        paint.color = color
    }

    private fun onAccent(): Int = if (ColorUtils.calculateLuminance(accent) > 0.6) Color.BLACK else Color.WHITE

    private fun alpha(
        color: Int,
        value: Int,
    ): Int = ColorUtils.setAlphaComponent(color, value)

    private companion object {
        val boldFont: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val blackFont: Typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    }
}
