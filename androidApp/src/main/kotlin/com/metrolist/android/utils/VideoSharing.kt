package com.metrolist.android.utils

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.inspector.MediaExtractorCompat
import com.metrolist.shared.ui.components.lyrics.LyricsVideoDestination
import com.metrolist.shared.ui.components.lyrics.LyricsVideoOutcome
import com.metrolist.shared.ui.components.lyrics.LyricsVideoRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

/**
 * Encodes the frames as an H.264 MP4 in the cache directory, then either opens the share sheet for it or saves it to the
 * gallery. The song's audio from [LyricsVideoRequest.audioStartMs] is added when [audioUri] can be read and its format fits
 * an MP4; otherwise the video is silent.
 */
suspend fun exportLyricsVideo(
    context: Context,
    request: LyricsVideoRequest,
    destination: LyricsVideoDestination,
    chooserTitle: String,
    audioUri: String? = null,
): LyricsVideoOutcome {
    var withAudio = false
    val file =
        withContext(Dispatchers.Default) {
            val directory = File(context.cacheDir, "images").apply { mkdirs() }
            val file = File.createTempFile("lyrics_", ".mp4", directory)
            try {
                withAudio = encodeVideo(context, request, file, audioUri)
                file
            } catch (e: Exception) {
                file.delete()
                throw e
            }
        }
    if (destination == LyricsVideoDestination.GALLERY) {
        try {
            withContext(Dispatchers.IO) { saveVideoToGallery(context, file) }
        } finally {
            file.delete()
        }
        return if (withAudio) LyricsVideoOutcome.SAVED else LyricsVideoOutcome.SAVED_WITHOUT_AUDIO
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, chooserTitle, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    return if (withAudio) LyricsVideoOutcome.SHARED else LyricsVideoOutcome.SHARED_WITHOUT_AUDIO
}

/** Copies [source] into the shared Movies collection so it shows up in the gallery. */
private fun saveVideoToGallery(
    context: Context,
    source: File,
) {
    val name = "Metrolist_lyrics_${System.currentTimeMillis()}.mp4"
    val resolver = context.contentResolver
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values =
            ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Metrolist")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        val target = checkNotNull(resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)) { "Could not create the gallery entry" }
        try {
            checkNotNull(resolver.openOutputStream(target)).use { out -> source.inputStream().use { it.copyTo(out) } }
            resolver.update(target, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(target, null, null)
            throw e
        }
    } else {
        // Before Android 10 the file is written to the public Movies folder, which needs the legacy storage permission.
        val directory = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Metrolist").apply { mkdirs() }
        val target = File(directory, name)
        source.copyTo(target, overwrite = true)
        MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf("video/mp4"), null)
    }
}

private const val TIMEOUT_US = 10_000L

private suspend fun encodeVideo(
    context: Context,
    request: LyricsVideoRequest,
    output: File,
    audioUri: String?,
): Boolean {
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
    var audioTrackIndex = -1
    val audio = openAudio(context, audioUri)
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
                    audioTrackIndex = audio?.let { runCatching { muxer.addTrack(it.format) }.getOrDefault(-1) } ?: -1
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
        val withAudio = audio != null && audioTrackIndex >= 0
        if (audio != null && withAudio) {
            writeAudio(audio.extractor, muxer, audioTrackIndex, request.audioStartMs, request.durationMs)
        }
        return withAudio
    } finally {
        audio?.extractor?.release()
        runCatching { codec.stop() }
        codec.release()
        if (muxerStarted) runCatching { muxer.stop() }
        muxer.release()
    }
}

private class AudioSource(
    val extractor: MediaExtractorCompat,
    val format: MediaFormat,
)

/** The first audio track of [uri], when an MP4 can carry it; null leaves the video silent. */
private fun openAudio(
    context: Context,
    uri: String?,
): AudioSource? {
    if (uri == null) return null
    val extractor = MediaExtractorCompat(DefaultExtractorsFactory(), DefaultDataSource.Factory(context))
    return try {
        extractor.setDataSource(uri.toUri(), 0L)
        val track =
            (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            }
        val format = track?.let(extractor::getTrackFormat)
        val mime = format?.getString(MediaFormat.KEY_MIME)
        // MP4 muxing of Opus needs Android 10.
        val supported = mime == MediaFormat.MIMETYPE_AUDIO_AAC || (mime == MediaFormat.MIMETYPE_AUDIO_OPUS && Build.VERSION.SDK_INT >= 29)
        if (track == null || format == null || !supported) {
            extractor.release()
            null
        } else {
            extractor.selectTrack(track)
            AudioSource(extractor, format)
        }
    } catch (_: Exception) {
        extractor.release()
        null
    }
}

private suspend fun writeAudio(
    extractor: MediaExtractorCompat,
    muxer: MediaMuxer,
    track: Int,
    startMs: Long,
    durationMs: Long,
) {
    extractor.seekTo(startMs * 1000L, MediaExtractorCompat.SEEK_TO_PREVIOUS_SYNC)
    var buffer = ByteBuffer.allocateDirect(64 * 1024)
    val info = MediaCodec.BufferInfo()
    var firstUs = -1L
    while (true) {
        currentCoroutineContext().ensureActive()
        val sampleTime = extractor.sampleTime
        if (sampleTime < 0L) break
        if (firstUs < 0L) firstUs = sampleTime
        val relativeUs = sampleTime - firstUs
        if (relativeUs >= durationMs * 1000L) break
        val size = extractor.sampleSize
        check(size in 1..Int.MAX_VALUE.toLong()) { "Invalid audio sample size" }
        if (buffer.capacity() < size) buffer = ByteBuffer.allocateDirect(size.toInt())
        buffer.clear()
        val read = extractor.readSampleData(buffer, 0)
        check(read == size.toInt()) { "Incomplete audio sample" }
        info.set(0, read, relativeUs, MediaCodec.BUFFER_FLAG_KEY_FRAME)
        muxer.writeSampleData(track, buffer, info)
        if (!extractor.advance()) break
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
