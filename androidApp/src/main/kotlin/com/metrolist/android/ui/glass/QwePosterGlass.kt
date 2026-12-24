package com.metrolist.android.ui.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.PosterGlassMaterial
import com.metrolist.shared.ui.components.lyrics.PosterGlassShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.math.roundToInt

/**
 * The QWEA0 glass material drawn offscreen, so the Glass background of shared pictures and videos uses the same material as
 * the app. When the library cannot draw on this device the result is null and the poster keeps its drawn glass.
 */
internal class QwePosterGlass(
    private val context: Context,
    private val style: QweGlassStyle,
    private val blurStrength: Float,
) : PosterGlassMaterial {
    override fun render(
        backdrop: ImageBitmap,
        shape: PosterGlassShape,
    ): ImageBitmap? {
        val source = backdrop.asAndroidBitmap()
        val left = shape.left.roundToInt().coerceIn(0, source.width - 1)
        val top = shape.top.roundToInt().coerceIn(0, source.height - 1)
        val width = (shape.right - shape.left).roundToInt().coerceAtMost(source.width - left)
        val height = (shape.bottom - shape.top).roundToInt().coerceAtMost(source.height - top)
        if (width < MIN_SIDE || height < MIN_SIDE) return null
        return runCatching {
            val crop = Bitmap.createBitmap(source, left, top, width, height)
            // Views belong to the main thread; the poster is drawn on a worker and waits for the glass.
            runBlocking(Dispatchers.Main.immediate) { drawGlass(crop, shape.radius) }?.asImageBitmap()
        }.getOrNull()
    }

    private fun drawGlass(
        backdrop: Bitmap,
        radiusPx: Float,
    ): Bitmap? {
        val glass = QweGlassView(context)
        glass.configureOffscreen(backdrop, style, radiusPx, 0, blurStrength)
        glass.measure(View.MeasureSpec.makeMeasureSpec(backdrop.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(backdrop.height, View.MeasureSpec.EXACTLY))
        glass.layout(0, 0, backdrop.width, backdrop.height)
        val result = Bitmap.createBitmap(backdrop.width, backdrop.height, Bitmap.Config.ARGB_8888)
        glass.draw(Canvas(result))
        // A blank result means the library drew nothing here; the caller then keeps the drawn glass.
        val probes = listOf(0.5f to 0.5f, 0.3f to 0.3f, 0.7f to 0.7f, 0.3f to 0.7f, 0.7f to 0.3f)
        val drawn = probes.any { (x, y) -> (result.getPixel((x * (result.width - 1)).toInt(), (y * (result.height - 1)).toInt()) ushr 24) > 0 }
        return result.takeIf { drawn }
    }

    private companion object {
        const val MIN_SIDE = 8
    }
}

/** The glass material for exported pictures and videos, or null when the lightweight mode or an older device rules it out. */
@Composable
internal fun rememberQwePosterGlass(): PosterGlassMaterial? {
    val context = LocalContext.current
    val settings = Settings.shared
    val available = rememberQweGlassAvailable(enabled = true, lightMode = settings.glassLightMode)
    val style = qweGlassStyle(settings.glassStyle)
    val blur = settings.glassBlurStrength
    return remember(available, style, blur) {
        if (available) QwePosterGlass(context.applicationContext, style, blur) else null
    }
}
