package com.metrolist.android.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.ui.video.PixelButton
import com.metrolist.android.ui.video.PixelShape
import com.metrolist.android.ui.video.PixelTelevision
import com.metrolist.android.ui.video.VideoCyan
import com.metrolist.android.ui.video.VideoDisplayFont
import com.metrolist.android.ui.video.VideoInk
import com.metrolist.android.ui.video.VideoRed
import com.metrolist.android.ui.video.VideoTheme
import com.metrolist.android.ui.video.VideoYellow
import com.metrolist.android.ui.video.pixelPanel
import com.metrolist.android.ui.video.videoBackdrop
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.enter_fullscreen
import com.metrolist.shared.generated.resources.enter_pip
import com.metrolist.shared.generated.resources.exit_fullscreen
import com.metrolist.shared.generated.resources.experimental_video_live
import com.metrolist.shared.generated.resources.experimental_video_playback_off
import com.metrolist.shared.generated.resources.experimental_video_stalled
import com.metrolist.shared.generated.resources.experimental_video_title
import com.metrolist.shared.generated.resources.music_video_quality
import com.metrolist.shared.generated.resources.music_video_quality_auto
import com.metrolist.shared.generated.resources.music_video_quality_resolution
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.try_again
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isLive
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.LocalIsInMultiWindowMode
import com.metrolist.shared.ui.LocalIsInPipMode
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.sliders.PlaybackProgressSlider
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.player.LocalPlayerPlatform
import com.metrolist.shared.utils.formatDuration
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Video-specific presentation using the existing Media3 player. */
@Composable
fun GeneralVideoPlayer(
    song: SongItem,
    connection: PlayerConnection,
    player: Player?,
    hasVideo: Boolean,
    isExpanded: Boolean,
    onClose: () -> Unit,
) {
    var fullscreen by rememberSaveable(song.id) { mutableStateOf(false) }
    var showControls by remember(song.id) { mutableStateOf(true) }
    var qualityMenu by remember { mutableStateOf(false) }
    var interactionCount by remember { mutableStateOf(0) }
    val platform = LocalPlayerPlatform.current
    val isTv = LocalIsTv.current
    val isInPipMode = LocalIsInPipMode.current
    val isInMultiWindowMode = LocalIsInMultiWindowMode.current
    val loading by connection.isPlaybackLoading.collectAsState()
    val playing by connection.isPlaying.collectAsState()
    val wantsPlayback by connection.wantsPlaybackState.collectAsState()
    val playbackState by connection.playbackState.collectAsState()
    val position by connection.currentPosition.collectAsState()
    val duration by connection.duration.collectAsState()
    var dragPosition by remember(song.id) { mutableFloatStateOf(-1f) }
    val progress = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    // The icon follows what the button will do: playback that is requested and still loading counts as playing.
    val showPause = playing || (wantsPlayback && loading)
    val videoEnabled = Settings.shared.musicVideoPlaybackEnabled
    val stoppedEarly =
        playbackState == PlayerConnection.PlaybackState.IDLE || playbackState == PlayerConnection.PlaybackState.ENDED
    // With video playback off only the thumbnail shows, even while the sound plays.
    val stalled = !loading && (!videoEnabled || (!playing && (!hasVideo || (wantsPlayback && stoppedEarly))))
    var showRetry by remember(song.id) { mutableStateOf(false) }
    LaunchedEffect(stalled, song.id) {
        showRetry = false
        if (stalled) {
            // Loading briefly looks like a stall; only offer a retry when it lasts.
            delay(3000)
            showRetry = true
        }
    }
    val retry: () -> Unit = {
        showRetry = false
        connection.playSong(song, "", if (song.isLive) 0L else position, startVideo = true)
    }

    LaunchedEffect(isExpanded, isInPipMode) {
        if (!isExpanded || isInPipMode) fullscreen = false
    }
    BackHandler(enabled = fullscreen) { fullscreen = false }
    platform.PlayerWindowEffects(
        hideSystemBars = fullscreen && isExpanded && !isInPipMode && !isInMultiWindowMode,
        lockLandscape = !isTv && fullscreen && isExpanded && !isInPipMode && !isInMultiWindowMode,
        // The portrait video page is always dark, so its status bar icons must stay light.
        lightStatusBars = if (isExpanded && !isInPipMode) false else null,
    )
    LaunchedEffect(fullscreen, showControls, playing, interactionCount, qualityMenu) {
        if (fullscreen && showControls && playing && !qualityMenu) {
            delay(4000)
            showControls = false
        }
    }

    val qualityButton: @Composable () -> Unit = {
        Box {
            IconButton(onClick = {
                qualityMenu = true
                interactionCount++
            }) {
                Icon(MetrolistIcons.Outlined.Settings, stringResource(Res.string.music_video_quality))
            }
            DropdownMenu(expanded = qualityMenu, onDismissRequest = { qualityMenu = false }) {
                MusicVideoQuality.entries.forEach { quality ->
                    val label =
                        if (quality == MusicVideoQuality.AUTO) {
                            stringResource(Res.string.music_video_quality_auto)
                        } else {
                            stringResource(Res.string.music_video_quality_resolution, quality.name.drop(1))
                        }
                    DropdownMenuItem(
                        text = { Text(if (Settings.shared.musicVideoQuality == quality) "✓ $label" else label) },
                        onClick = {
                            qualityMenu = false
                            interactionCount++
                            connection.changeMusicVideoResolution(quality)
                        },
                    )
                }
            }
        }
    }
    val seekBar: @Composable () -> Unit = {
        if (song.isLive) {
            LivePill()
        } else {
            Slider(
                value = if (dragPosition >= 0f) dragPosition else progress,
                onValueChange = {
                    dragPosition = it
                    interactionCount++
                },
                onValueChangeFinished = {
                    if (duration > 0 && dragPosition >= 0f) connection.seekTo((duration * dragPosition).toLong())
                    dragPosition = -1f
                },
                enabled = duration > 0,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(if (dragPosition >= 0f) (duration * dragPosition).toLong() else position))
                Text(formatDuration(duration))
            }
        }
    }
    val playControls: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelButton(onClick = {
                connection.skipToPrevious()
                interactionCount++
            }, modifier = Modifier.size(56.dp)) {
                Icon(MetrolistIcons.Rounded.SkipPrevious, stringResource(Res.string.previous))
            }
            PixelButton(
                onClick = {
                    connection.togglePlayPause()
                    interactionCount++
                },
                fill = VideoYellow,
                contentColor = VideoInk,
                border = VideoYellow,
                modifier = Modifier.size(76.dp),
            ) {
                Icon(
                    if (showPause) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                    stringResource(if (showPause) Res.string.pause else Res.string.play),
                    modifier = Modifier.size(36.dp),
                )
            }
            PixelButton(onClick = {
                connection.skipToNext()
                interactionCount++
            }, modifier = Modifier.size(56.dp)) {
                Icon(MetrolistIcons.Rounded.SkipNext, stringResource(Res.string.next))
            }
        }
    }
    val videoSurface: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            if (hasVideo && player != null) {
                MusicVideoSurface(
                    player = player,
                    artworkUrl = song.thumbnail,
                    modifier = Modifier.fillMaxSize(),
                    fillContainer = true,
                    cropVideoToFill = false,
                    showControls = false,
                )
            } else {
                AsyncImage(model = song.thumbnail, contentDescription = null, modifier = Modifier.fillMaxSize())
            }
            Box(
                Modifier.fillMaxSize().pointerInput(song.id, song.isLive, duration, fullscreen) {
                    detectTapGestures(
                        onTap = {
                            showControls = !showControls
                            interactionCount++
                        },
                        onDoubleTap = { offset ->
                            videoDoubleTapSeek(connection.currentPosition.value, duration, offset.x >= size.width / 2f, song.isLive)
                                ?.let(connection::seekTo)
                            interactionCount++
                        },
                    )
                },
            )
            if (loading) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(40.dp))
            } else if (showRetry) {
                Column(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val message =
                        if (!videoEnabled) Res.string.experimental_video_playback_off else Res.string.experimental_video_stalled
                    Text(stringResource(message), color = Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                    if (!videoEnabled) {
                        Switch(checked = false, onCheckedChange = {
                            Settings.shared.musicVideoPlaybackEnabled = true
                            retry()
                        })
                    } else {
                        FilledTonalButton(onClick = retry) { Text(stringResource(Res.string.try_again)) }
                    }
                }
            }
            if (!fullscreen) {
                IconButton(onClick = {
                    fullscreen = true
                    showControls = true
                }, modifier = Modifier.align(Alignment.BottomEnd)) {
                    Icon(MetrolistIcons.Default.Fullscreen, stringResource(Res.string.enter_fullscreen), tint = Color.White)
                }
            }
        }
    }
    if (fullscreen) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                videoSurface(Modifier.fillMaxSize())
                if (showControls) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)))
                    Row(
                        modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { fullscreen = false }) {
                            Icon(MetrolistIcons.Rounded.KeyboardArrowDown, stringResource(Res.string.back), modifier = Modifier.size(32.dp))
                        }
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge)
                            song.artists.firstOrNull()?.name?.let {
                                Text(it, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.7f))
                            }
                        }
                        qualityButton()
                    }
                    Box(Modifier.align(Alignment.Center).widthIn(max = 300.dp).fillMaxWidth()) {
                        PlayerPrimaryControls(
                            isPlaying = showPause,
                            isLoading = loading,
                            playText = stringResource(Res.string.play),
                            pauseText = stringResource(Res.string.pause),
                            onSkipPrevious = {
                                connection.skipToPrevious()
                                interactionCount++
                            },
                            onTogglePlay = {
                                connection.togglePlayPause()
                                interactionCount++
                            },
                            onSkipNext = {
                                connection.skipToNext()
                                interactionCount++
                            },
                            buttonHeight = 56.dp,
                            showLabels = true,
                            useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                        )
                    }
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (song.isLive) {
                                Box(Modifier.weight(1f)) { LivePill() }
                            } else {
                                Text(
                                    "${formatDuration(
                                        if (dragPosition >= 0f) (duration * dragPosition).toLong() else position,
                                    )} / ${formatDuration(duration)}",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (platform.supportsPictureInPicture) {
                                IconButton(onClick = { platform.enterPictureInPicture(isPlaying = playing, hasVideo = hasVideo) }) {
                                    Icon(MetrolistIcons.Filled.PictureInPicture, stringResource(Res.string.enter_pip), tint = Color.White)
                                }
                            }
                            IconButton(onClick = { fullscreen = false }) {
                                Icon(MetrolistIcons.Default.FullscreenExit, stringResource(Res.string.exit_fullscreen), tint = Color.White)
                            }
                        }
                        if (!song.isLive) {
                            PlaybackProgressSlider(
                                value = if (dragPosition >= 0f) dragPosition else progress,
                                onValueChange = {
                                    dragPosition = it
                                    interactionCount++
                                },
                                onValueChangeFinished = {
                                    if (duration > 0 && dragPosition >= 0f) connection.seekTo((duration * dragPosition).toLong())
                                    dragPosition = -1f
                                },
                                isPlaying = playing,
                                enabled = duration > 0,
                            )
                        }
                    }
                }
            }
        }
    } else {
        VideoTheme {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .videoBackdrop()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PixelButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                        Icon(MetrolistIcons.Rounded.KeyboardArrowDown, stringResource(Res.string.back))
                    }
                    PixelTelevision(Modifier.size(30.dp))
                    Text(
                        stringResource(Res.string.experimental_video_title),
                        fontFamily = VideoDisplayFont,
                        fontSize = 20.sp,
                        color = VideoYellow,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    Box(Modifier.size(44.dp).pixelPanel(), contentAlignment = Alignment.Center) { qualityButton() }
                }
                // Keep only one attached surface while fullscreen is visible.
                if (!fullscreen) {
                    // The frame stays outside the picture: a video surface cannot be clipped to a shape.
                    Box(Modifier.padding(horizontal = 10.dp).pixelPanel(border = VideoYellow).padding(6.dp)) {
                        videoSurface(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    }
                }
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(
                        Modifier.fillMaxWidth().pixelPanel().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (song.isLive) LivePill()
                        Text(
                            song.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        song.artists
                            .firstOrNull()
                            ?.name
                            ?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = VideoCyan) }
                    }
                    if (!song.isLive) Column { seekBar() }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { playControls() }
                }
            }
        }
    }
}

/** A red dot and the word Live, so a live stream is told apart from a video at a glance. */
@Composable
private fun LivePill() {
    Row(
        Modifier
            .background(VideoRed, PixelShape(2.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).background(VideoInk))
        Text(
            stringResource(Res.string.experimental_video_live),
            fontFamily = VideoDisplayFont,
            color = VideoInk,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
