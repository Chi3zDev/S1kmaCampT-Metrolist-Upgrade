package com.metrolist.android.utils

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioFormat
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
import kotlinx.coroutines.CancellationException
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
    val prepared = prepareAudio(context, audioUri, request.audioStartMs, request.durationMs)
    val audio = prepared?.source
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
            writeAudio(audio.extractor, muxer, audioTrackIndex, prepared?.startMs ?: request.audioStartMs, request.durationMs)
        }
        return withAudio
    } finally {
        audio?.extractor?.release()
        prepared?.temporary?.delete()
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

/** [source] ready to be muxed, read from [startMs]; [temporary] is the AAC copy made for it, if any. */
private class PreparedAudio(
    val source: AudioSource,
    val startMs: Long,
    val temporary: File?,
)

/**
 * The audio of [uri] as something an MP4 can carry. AAC goes in as it is; anything else (the Opus of a WebM, Vorbis, MP3)
 * is first re-encoded to AAC for the part the video needs, so the sound does not depend on how the song was stored.
 * Null leaves the video silent.
 */
private suspend fun prepareAudio(
    context: Context,
    uri: String?,
    startMs: Long,
    durationMs: Long,
): PreparedAudio? {
    if (uri == null) return null
    openAudio(context, uri)?.let { source ->
        if (source.format.getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_AAC) return PreparedAudio(source, startMs, null)
        source.extractor.release()
    }
    val temporary = File.createTempFile("lyrics_audio_", ".m4a", File(context.cacheDir, "images").apply { mkdirs() })
    val converted =
        try {
            transcodeToAac(context, uri, startMs, durationMs, temporary)
        } catch (e: CancellationException) {
            temporary.delete()
            throw e
        } catch (_: Exception) {
            false
        }
    if (!converted) {
        temporary.delete()
        return null
    }
    val source = openAudio(context, temporary.toUri().toString())
    if (source == null) {
        temporary.delete()
        return null
    }
    return PreparedAudio(source, 0L, temporary)
}

/** The first audio track of [uri], whatever its codec; null when there is none or it cannot be opened. */
private fun openAudio(
    context: Context,
    uri: String,
): AudioSource? {
    val extractor = MediaExtractorCompat(DefaultExtractorsFactory(), DefaultDataSource.Factory(context))
    return try {
        extractor.setDataSource(uri.toUri(), 0L)
        val track =
            (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            }
        val format = track?.let(extractor::getTrackFormat)
        if (track == null || format == null) {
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

/** Decodes [durationMs] of the audio at [uri] from [startMs] and writes it to [output] as AAC in an MP4. */
private suspend fun transcodeToAac(
    context: Context,
    uri: String,
    startMs: Long,
    durationMs: Long,
    output: File,
): Boolean {
    val source = openAudio(context, uri) ?: return false
    val extractor = source.extractor
    val mime = source.format.getString(MediaFormat.KEY_MIME) ?: run {
        extractor.release()
        return false
    }
    val startUs = startMs * 1000L
    val endUs = startUs + durationMs * 1000L
    val decoder = MediaCodec.createDecoderByType(mime)
    var encoder: MediaCodec? = null
    var muxer: MediaMuxer? = null
    var muxerStarted = false
    var wroteSamples = false
    try {
        extractor.seekTo(startUs, MediaExtractorCompat.SEEK_TO_PREVIOUS_SYNC)
        decoder.configure(source.format, null, null, 0)
        decoder.start()
        val decoderInfo = MediaCodec.BufferInfo()
        val encoderInfo = MediaCodec.BufferInfo()
        var sampleRate = 0
        var channels = 0
        var writtenFrames = 0L
        var extractorDone = false
        var decoderDone = false
        var encoderDone = false
        val deadline = System.nanoTime() + 120_000_000_000L

        fun drainEncoder(wait: Boolean) {
            val codec = encoder ?: return
            while (true) {
                val index = codec.dequeueOutputBuffer(encoderInfo, if (wait) TIMEOUT_US else 0L)
                when {
                    index == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        return
                    }

                    index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val target = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                        muxer = target
                        target.addTrack(codec.outputFormat)
                        target.start()
                        muxerStarted = true
                    }

                    index >= 0 -> {
                        val buffer = codec.getOutputBuffer(index)
                        if (buffer != null && encoderInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && encoderInfo.size > 0 && muxerStarted) {
                            buffer.position(encoderInfo.offset)
                            buffer.limit(encoderInfo.offset + encoderInfo.size)
                            muxer?.writeSampleData(0, buffer, encoderInfo)
                            wroteSamples = true
                        }
                        codec.releaseOutputBuffer(index, false)
                        if (encoderInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            encoderDone = true
                            return
                        }
                    }
                }
            }
        }

        fun startEncoder() {
            val outFormat = decoder.outputFormat
            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            // Only 16-bit PCM is handled; anything else cannot be fed to the encoder as it is.
            if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING) && outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) != AudioFormat.ENCODING_PCM_16BIT) {
                error("Unsupported PCM encoding")
            }
            check(channels in 1..2) { "Unsupported channel count" }
            val aac =
                MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                }
            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(aac, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            encoder = codec
        }

        fun feedEncoder(
            pcm: ByteBuffer,
            endOfStream: Boolean,
        ) {
            val codec = encoder ?: return
            val frameBytes = channels * 2
            while (pcm.hasRemaining() || endOfStream) {
                currentTimeCheck(deadline)
                val index = codec.dequeueInputBuffer(TIMEOUT_US)
                if (index < 0) {
                    drainEncoder(false)
                    continue
                }
                val input = checkNotNull(codec.getInputBuffer(index))
                input.clear()
                val bytes = minOf(pcm.remaining(), input.capacity() / frameBytes * frameBytes)
                val slice = pcm.duplicate().apply { limit(position() + bytes) }
                input.put(slice)
                pcm.position(pcm.position() + bytes)
                val ptsUs = writtenFrames * 1_000_000L / sampleRate
                writtenFrames += bytes / frameBytes
                val last = endOfStream && !pcm.hasRemaining()
                codec.queueInputBuffer(index, 0, bytes, ptsUs, if (last) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                drainEncoder(false)
                if (last) return
            }
        }

        while (!encoderDone) {
            currentCoroutineContext().ensureActive()
            currentTimeCheck(deadline)
            if (!extractorDone) {
                val index = decoder.dequeueInputBuffer(TIMEOUT_US)
                if (index >= 0) {
                    val input = checkNotNull(decoder.getInputBuffer(index))
                    val time = extractor.sampleTime
                    val size = if (time < 0L || time >= endUs) -1 else extractor.readSampleData(input, 0)
                    if (size < 0) {
                        decoder.queueInputBuffer(index, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        extractorDone = true
                    } else {
                        decoder.queueInputBuffer(index, 0, size, time, 0)
                        extractor.advance()
                    }
                }
            }
            if (!decoderDone) {
                val index = decoder.dequeueOutputBuffer(decoderInfo, TIMEOUT_US)
                if (index >= 0) {
                    if (encoder == null) startEncoder()
                    val buffer = decoder.getOutputBuffer(index)
                    val endOfStream = decoderInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    // Packets decoded from the sync point before the start are dropped, so the audio begins where the clip does.
                    val wanted = decoderInfo.size > 0 && decoderInfo.presentationTimeUs >= startUs - 1_000L
                    if (buffer != null && wanted) {
                        buffer.position(decoderInfo.offset)
                        buffer.limit(decoderInfo.offset + decoderInfo.size)
                        feedEncoder(buffer, false)
                    }
                    decoder.releaseOutputBuffer(index, false)
                    if (endOfStream) {
                        decoderDone = true
                        if (encoder == null) return false
                        feedEncoder(ByteBuffer.allocate(0), true)
                    }
                } else if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED && encoder == null) {
                    startEncoder()
                }
            } else {
                drainEncoder(true)
            }
        }
        return wroteSamples
    } finally {
        extractor.release()
        runCatching { decoder.stop() }
        decoder.release()
        encoder?.let {
            runCatching { it.stop() }
            it.release()
        }
        if (muxerStarted) runCatching { muxer?.stop() }
        muxer?.release()
    }
}

private fun currentTimeCheck(deadline: Long) {
    check(System.nanoTime() < deadline) { "Audio conversion took too long" }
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
