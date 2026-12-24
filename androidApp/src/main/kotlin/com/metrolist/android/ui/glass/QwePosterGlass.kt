package com.metrolist.android.ui.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.lyrics.PosterGlassMaterial
import com.metrolist.shared.ui.components.lyrics.PosterGlassMode
import com.metrolist.shared.ui.components.lyrics.PosterGlassShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * The QWEA0 glass material drawn offscreen, so the Glass background of shared pictures and videos uses the same material as
 * the app. On Android 13 and newer the library's GPU lens (refraction, rim light) is rendered into an image; otherwise its
 * blur-and-tint path is drawn into a bitmap. When neither works the result is null and the poster keeps its drawn glass.
 */
internal class QwePosterGlass(
    private val context: Context,
    private val style: QweGlassStyle,
    private val blurStrength: Float,
) : PosterGlassMaterial {
    @Volatile private var mode: PosterGlassMode? = null

    override fun lastMode(): PosterGlassMode? = mode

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
        val result =
            runCatching {
                val crop = Bitmap.createBitmap(source, left, top, width, height)
                // Views belong to the main thread; the poster is drawn on a worker and waits for the glass.
                runBlocking(Dispatchers.Main.immediate) { drawGlass(crop, shape.radius) }
            }.onFailure { Log.w(TAG, "QWEA0 glass failed", it) }.getOrNull()
        mode = result?.second ?: PosterGlassMode.UNAVAILABLE
        return result?.first?.asImageBitmap()
    }

    private fun drawGlass(
        backdrop: Bitmap,
        radiusPx: Float,
    ): Pair<Bitmap, PosterGlassMode>? {
        val width = backdrop.width
        val height = backdrop.height
        val source = BackdropView(context, backdrop)
        val glass = QweGlassView(context)
        glass.configure(source, style, radiusPx, 0, dynamic = false, refractionAllowed = true, blurStrength = blurStrength)
        val exactly = { size: Int -> View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY) }
        source.measure(exactly(width), exactly(height))
        source.layout(0, 0, width, height)
        glass.measure(exactly(width), exactly(height))
        glass.layout(0, 0, width, height)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The lens shader only runs on a GPU canvas, so the glass is recorded and rendered into an image.
            runCatching { renderOnGpu(glass, width, height) }
                .onFailure { Log.w(TAG, "QWEA0 lens render failed", it) }
                .getOrNull()
                ?.takeIf(::hasPixels)
                ?.let { return it to PosterGlassMode.LENS }
        }
        // Without the lens the library blurs and tints a copy of the backdrop on an ordinary canvas.
        val cpuGlass = QweGlassView(context)
        cpuGlass.configureOffscreen(backdrop.copy(Bitmap.Config.ARGB_8888, false), style, radiusPx, 0, blurStrength)
        cpuGlass.measure(exactly(width), exactly(height))
        cpuGlass.layout(0, 0, width, height)
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        cpuGlass.draw(Canvas(out))
        return if (hasPixels(out)) out to PosterGlassMode.BLUR else null
    }

    private fun renderOnGpu(
        glass: View,
        width: Int,
        height: Int,
    ): Bitmap? {
        val node = RenderNode("poster-glass")
        node.setPosition(0, 0, width, height)
        val recording = node.beginRecording(width, height)
        try {
            glass.draw(recording)
        } finally {
            node.endRecording()
        }
        val reader =
            ImageReader.newInstance(
                width,
                height,
                PixelFormat.RGBA_8888,
                2,
                HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE,
            )
        val thread = HandlerThread("poster-glass").apply { start() }
        val renderer = HardwareRenderer()
        try {
            val drawn = CountDownLatch(1)
            reader.setOnImageAvailableListener({ drawn.countDown() }, Handler(thread.looper))
            renderer.setSurface(reader.surface)
            renderer.setContentRoot(node)
            renderer.isOpaque = false
            renderer.createRenderRequest().syncAndDraw()
            if (!drawn.await(GPU_WAIT_SECONDS, TimeUnit.SECONDS)) return null
            val image = reader.acquireLatestImage() ?: return null
            try {
                val buffer = image.hardwareBuffer ?: return null
                try {
                    return Bitmap.wrapHardwareBuffer(buffer, ColorSpace.get(ColorSpace.Named.SRGB))?.copy(Bitmap.Config.ARGB_8888, false)
                } finally {
                    buffer.close()
                }
            } finally {
                image.close()
            }
        } finally {
            renderer.destroy()
            reader.close()
            thread.quitSafely()
            node.discardDisplayList()
        }
    }

    /** A blank picture means the library drew nothing; the caller then tries the next path. */
    private fun hasPixels(bitmap: Bitmap): Boolean {
        val probes = listOf(0.5f to 0.5f, 0.3f to 0.3f, 0.7f to 0.7f, 0.3f to 0.7f, 0.7f to 0.3f)
        return probes.any { (x, y) -> (bitmap.getPixel((x * (bitmap.width - 1)).toInt(), (y * (bitmap.height - 1)).toInt()) ushr 24) > 0 }
    }

    /** The picture the glass sits on, as a View, because the library samples a View. */
    private class BackdropView(
        context: Context,
        private val picture: Bitmap,
    ) : View(context) {
        private val bounds = Rect()

        override fun onDraw(canvas: Canvas) {
            bounds.set(0, 0, width, height)
            canvas.drawBitmap(picture, null, bounds, null)
        }
    }

    private companion object {
        const val TAG = "QwePosterGlass"
        const val MIN_SIDE = 8
        const val GPU_WAIT_SECONDS = 3L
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
