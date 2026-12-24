package com.metrolist.android.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.glass.rememberQwePosterGlass
import com.metrolist.android.utils.LyricsPreviewPlayer
import com.metrolist.android.utils.exportLyricsVideo
import com.metrolist.android.utils.shareImage
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.ui.components.lyrics.LocalPosterGlassMaterial
import com.metrolist.shared.ui.components.lyrics.PlayerShareDialog
import com.metrolist.shared.ui.components.lyrics.PlayerShareTrack
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** The page that previews the player image and shares it as a picture or a video; it is the same page as the lyrics share one. */
@Composable
internal fun PlayerSharePage(
    request: MusicShareRequest,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val shareLabel = stringResource(Res.string.share)
    val audioCacheManager: AudioCacheManager = koinInject()
    val playerConnection = LocalPlayerConnection.current
    val artists = remember(request) { request.song.artists.joinToString(", ") { it.name } }
    val queue =
        remember(request) {
            request.queue.map { PlayerShareTrack(it.id, it.title, it.artists, it.thumbnail, it.duration ?: 0L) }
        }
    val previewPlayer =
        remember(request.song.id) {
            LyricsPreviewPlayer(
                context,
                {
                    playerConnection?.let { connection ->
                        audioCacheManager.lyricsAudioUri(
                            request.song.id,
                            connection.getCurrentPlaybackResource(),
                            connection.currentSong.value?.takeIf { it.id == request.song.id },
                        )
                    }
                },
                {
                    val playing = playerConnection?.isPlaying?.value == true
                    if (playing) playerConnection?.togglePlayPause()
                    playing
                },
                { if (playerConnection?.isPlaying?.value == false) playerConnection?.togglePlayPause() },
            )
        }
    val posterGlass = rememberQwePosterGlass()
    CompositionLocalProvider(LocalPosterGlassMaterial provides posterGlass) {
        PlayerShareDialog(
            title = request.song.title,
            artist = artists,
            artworkUrl = request.song.displayThumbnail,
            positionMs = request.positionMs,
            durationMs = request.durationMs,
            queue = queue,
            currentId = request.song.id,
            previewAudio = previewPlayer,
            onExport = { image -> shareImage(context, image, shareLabel) },
            onExportVideo = { video, destination ->
                val audio =
                    playerConnection?.let { connection ->
                        audioCacheManager.lyricsAudioUri(
                            request.song.id,
                            connection.getCurrentPlaybackResource(),
                            connection.currentSong.value?.takeIf { it.id == request.song.id },
                        )
                    }
                exportLyricsVideo(context, video, destination, shareLabel, audio)
            },
            onDismiss = onDismiss,
        )
    }
}
