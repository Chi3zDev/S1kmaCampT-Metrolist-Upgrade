package com.metrolist.android.utils

import android.content.Context
import android.media.MediaPlayer
import androidx.core.net.toUri
import com.metrolist.shared.ui.components.lyrics.LyricsPreviewAudio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Plays the cached audio of a song for the lyrics video preview. [pauseMain] and [resumeMain] keep the app's own player
 * quiet while the preview is audible and restore it afterwards.
 */
class LyricsPreviewPlayer(
    private val context: Context,
    private val audioUri: suspend () -> String?,
    private val pauseMain: () -> Boolean,
    private val resumeMain: () -> Unit,
) : LyricsPreviewAudio {
    private var player: MediaPlayer? = null
    private var mainWasPlaying = false

    override suspend fun start(positionMs: Long): Boolean {
        stop()
        val uri = audioUri() ?: return false
        val prepared =
            withContext(Dispatchers.IO) {
                runCatching {
                    MediaPlayer().apply {
                        setDataSource(context, uri.toUri())
                        prepare()
                    }
                }.getOrNull()
            } ?: return false
        mainWasPlaying = pauseMain()
        prepared.seekTo(positionMs.toInt())
        prepared.start()
        player = prepared
        return true
    }

    override fun stop() {
        player?.let {
            runCatching { it.stop() }
            it.release()
        }
        player = null
        if (mainWasPlaying) resumeMain()
        mainWasPlaying = false
    }
}
