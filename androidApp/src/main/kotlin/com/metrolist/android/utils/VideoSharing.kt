package com.metrolist.android.utils

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import com.metrolist.shared.ui.components.lyrics.LyricsVideoRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/** Encodes the frames as a silent H.264 MP4 in the cache directory and opens the share sheet for it. */
suspend fun shareLyricsVideo(
    context: Context,
    request: LyricsVideoRequest,
    chooserTitle: String,
): Boolean {
    val uri =
        withContext(Dispatchers.Default) {
            val directory = File(context.cacheDir, "images").apply { mkdirs() }
            val file = File.createTempFile("lyrics_", ".mp4", directory)
            try {
                encodeSilentVideo(request, file)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } catch (e: Exception) {
                file.delete()
                throw e
            }
        }
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, chooserTitle, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    return true
}

private const val TIMEOUT_US = 10_000L

private suspend fun encodeSilentVideo(
    request: LyricsVideoRequest,
    output: File,
) {
    val width = request.width
    val height = request.height
    val format =
        MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, width * height * 4)
            setInteger(MediaFormat.KEY_FRAME_RATE, request.frameRate)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
    val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    val muxer = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    var muxerStarted = false
    var trackIndex = -1
    val info = MediaCodec.BufferInfo()

    fun drain(untilEnd: Boolean) {
        while (true) {
            val index = codec.dequeueOutputBuffer(info, if (untilEnd) TIMEOUT_US else 0L)
            when {
                index == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!untilEnd) return
                }

                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    check(!muxerStarted) { "Encoder format changed twice" }
                    trackIndex = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxerStarted = true
                }

                index >= 0 -> {
                    val buffer = checkNotNull(codec.getOutputBuffer(index))
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0) {
                        check(muxerStarted) { "Encoder produced data before its format" }
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        muxer.writeSampleData(trackIndex, buffer, info)
                    }
                    codec.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    try {
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
        val totalFrames = (request.durationMs * request.frameRate / 1000L).toInt().coerceAtLeast(1)
        var lastFrame: ImageBitmap? = null
        var yuv: Yuv420? = null
        for (frame in 0 until totalFrames) {
            currentCoroutineContext().ensureActive()
            val timeMs = frame * 1000L / request.frameRate
            val image = request.frameAt(timeMs)
            if (image !== lastFrame) {
                yuv = image.asAndroidBitmap().toYuv420(width, height)
                lastFrame = image
            }
            var inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)
            while (inputIndex < 0) {
                drain(false)
                inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)
            }
            val input = checkNotNull(codec.getInputImage(inputIndex))
            checkNotNull(yuv).copyTo(input)
            codec.queueInputBuffer(inputIndex, 0, width * height * 3 / 2, timeMs * 1000L, 0)
            drain(false)
        }
        var endIndex = codec.dequeueInputBuffer(TIMEOUT_US)
        while (endIndex < 0) {
            drain(false)
            endIndex = codec.dequeueInputBuffer(TIMEOUT_US)
        }
        codec.queueInputBuffer(endIndex, 0, 0, totalFrames * 1000L * 1000L / request.frameRate, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        drain(true)
    } finally {
        runCatching { codec.stop() }
        codec.release()
        if (muxerStarted) runCatching { muxer.stop() }
        muxer.release()
    }
}

private class Yuv420(
    val width: Int,
    val height: Int,
    val y: ByteArray,
    val u: ByteArray,
    val v: ByteArray,
) {
    fun copyTo(image: Image) {
        write(image.planes[0], y, width, height)
        write(image.planes[1], u, width / 2, height / 2)
        write(image.planes[2], v, width / 2, height / 2)
    }

    private fun write(
        plane: Image.Plane,
        source: ByteArray,
        planeWidth: Int,
        planeHeight: Int,
    ) {
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        for (row in 0 until planeHeight) {
            val rowStart = row * rowStride
            if (pixelStride == 1) {
                buffer.position(rowStart)
                buffer.put(source, row * planeWidth, planeWidth)
            } else {
                for (column in 0 until planeWidth) {
                    buffer.put(rowStart + column * pixelStride, source[row * planeWidth + column])
                }
            }
        }
    }
}

/** BT.601 limited-range conversion, with each chroma sample taken as the mean of its 2x2 block. */
private fun Bitmap.toYuv420(
    targetWidth: Int,
    targetHeight: Int,
): Yuv420 {
    val source =
        if (width == targetWidth && height == targetHeight) this else Bitmap.createScaledBitmap(this, targetWidth, targetHeight, true)
    val pixels = IntArray(targetWidth * targetHeight)
    source.getPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)
    if (source !== this) source.recycle()
    val y = ByteArray(targetWidth * targetHeight)
    val chromaWidth = targetWidth / 2
    val u = ByteArray(chromaWidth * (targetHeight / 2))
    val v = ByteArray(chromaWidth * (targetHeight / 2))
    for (row in 0 until targetHeight) {
        for (column in 0 until targetWidth) {
            val pixel = pixels[row * targetWidth + column]
            val red = pixel shr 16 and 0xFF
            val green = pixel shr 8 and 0xFF
            val blue = pixel and 0xFF
            y[row * targetWidth + column] = ((66 * red + 129 * green + 25 * blue + 128 shr 8) + 16).toByte()
        }
    }
    for (row in 0 until targetHeight / 2) {
        for (column in 0 until chromaWidth) {
            var red = 0
            var green = 0
            var blue = 0
            for (dy in 0..1) {
                for (dx in 0..1) {
                    val pixel = pixels[(row * 2 + dy) * targetWidth + column * 2 + dx]
                    red += pixel shr 16 and 0xFF
                    green += pixel shr 8 and 0xFF
                    blue += pixel and 0xFF
                }
            }
            red /= 4
            green /= 4
            blue /= 4
            u[row * chromaWidth + column] = ((-38 * red - 74 * green + 112 * blue + 128 shr 8) + 128).toByte()
            v[row * chromaWidth + column] = ((112 * red - 94 * green - 18 * blue + 128 shr 8) + 128).toByte()
        }
    }
    return Yuv420(targetWidth, targetHeight, y, u, v)
}
