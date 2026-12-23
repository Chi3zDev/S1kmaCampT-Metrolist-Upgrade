/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.now_playing
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.generated.resources.volume
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.CrossfadeArtwork
import com.metrolist.shared.ui.components.IosPlayerControls
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.viewmodels.PlayerViewModel
import org.jetbrains.compose.resources.stringResource

private val IosLandscapeCardRadius = 34.dp
private val IosLandscapeSliderWidth = 46.dp

/**
 * The iOS style player held sideways: one wide glass card with the artwork on the left, the song and the transport
 * controls in the middle, and the progress and volume sliders standing upright on the right, like the media card of the
 * iOS control centre in landscape.
 */
@Composable
internal fun IosLandscapePlayerCard(
    viewModel: PlayerViewModel,
    currentSong: PlayerViewModel.SongUiModel?,
    crossfadeNextArtworkUrl: String?,
    artworkCrossfadeProgress: () -> Float,
    isPlaying: Boolean,
    isLoading: Boolean,
    duration: Long,
    isLiked: Boolean,
    queueTitle: String?,
    color: Color,
    canSeek: Boolean,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenQueue: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleLike: () -> Unit,
    onShareSong: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    modifier: Modifier = Modifier,
    playPauseFocusRequester: FocusRequester? = null,
) {
    val position by viewModel.currentPosition.collectWhilePlayerActive(LocalPlayerPositionActive.current)
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val playbackFraction = if (duration > 0L) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    // The bar glides between the one-second position updates instead of stepping.
    val glidingFraction by animateFloatAsState(playbackFraction, tween(900, easing = LinearEasing), label = "iosLandscapeProgress")
    val shownFraction = dragFraction ?: glidingFraction

    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val cardHeight = minOf(maxHeight - 32.dp, 330.dp)
        val cardWidth = minOf(maxWidth - 48.dp, 700.dp)
        val inner = 18.dp
        val artworkSide = cardHeight - inner * 2
        Row(
            Modifier
                .width(cardWidth)
                .height(cardHeight)
                .playerGlassCard(color, glass = Settings.shared.glassNavigation && Settings.shared.glassPlayer)
                .padding(inner),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            CrossfadeArtwork(
                animate = LocalPlayerBackgroundAnimating.current && Settings.shared.playerArtworkTransitions,
                currentUrl = currentSong?.displayThumbnail,
                nextUrl = crossfadeNextArtworkUrl,
                progress = artworkCrossfadeProgress,
                contentDescription = stringResource(Res.string.album_art),
                modifier = Modifier.size(artworkSide).clip(RoundedCornerShape(IosLandscapeCardRadius * 0.62f)),
                contentScale = ContentScale.Crop,
            )
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            queueTitle?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.now_playing),
                            style = MaterialTheme.typography.labelMedium,
                            color = color.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            currentSong?.title ?: stringResource(Res.string.unknown),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = color,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            currentSong?.artists?.joinToString(", ") { it.name }.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            color = color.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IosRoundAction(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more_options), color, onShowPlayerMenu)
                }
                Spacer(Modifier.weight(1f))
                IosPlayerControls(
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    onSkipPrevious = onSkipPrevious,
                    onTogglePlay = onTogglePlay,
                    onSkipNext = onSkipNext,
                    color = color,
                    playPauseFocusRequester = playPauseFocusRequester,
                )
                Spacer(Modifier.weight(1f))
                // The pill that holds the actions the portrait player keeps in its bottom row.
                Row(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.14f))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IosRoundAction(MetrolistIcons.AutoMirrored.Rounded.QueueMusic, stringResource(Res.string.queue), color, onOpenQueue)
                    IosRoundAction(MetrolistIcons.Default.Lyrics, stringResource(Res.string.lyrics), color, onToggleLyrics)
                    IosRoundAction(
                        if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                        null,
                        color,
                        onToggleLike,
                    )
                    IosRoundAction(MetrolistIcons.Outlined.Share, stringResource(Res.string.share), color, onShareSong)
                }
            }
            Row(Modifier.fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IosVerticalSlider(
                    fraction = shownFraction,
                    enabled = canSeek && duration > 0L,
                    color = color,
                    onChange = { dragFraction = it },
                    onFinished = {
                        dragFraction?.let { viewModel.seekToPosition((it * duration).toLong()) }
                        dragFraction = null
                    },
                    footer = {
                        Text(
                            clockText(if (dragFraction != null) (shownFraction * duration).toLong() else position),
                            style = MaterialTheme.typography.labelSmall,
                            color = color.copy(alpha = 0.8f),
                            maxLines = 1,
                        )
                    },
                )
                IosVerticalSlider(
                    fraction = volume,
                    enabled = true,
                    color = color,
                    onChange = onVolumeChange,
                    onFinished = {},
                    footer = {
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = stringResource(Res.string.volume),
                            tint = color.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun IosRoundAction(
    icon: ImageVector,
    description: String?,
    color: Color,
    onClick: () -> Unit,
    size: Dp = 38.dp,
) {
    Box(
        Modifier.size(size).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = color, modifier = Modifier.size(22.dp))
    }
}

/** A tall pill that fills from the bottom, like the sliders of the iOS control centre; [footer] sits under it. */
@Composable
private fun IosVerticalSlider(
    fraction: Float,
    enabled: Boolean,
    color: Color,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
    footer: @Composable () -> Unit,
) {
    var heightPx by remember { mutableIntStateOf(1) }
    Column(Modifier.width(IosLandscapeSliderWidth).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(IosLandscapeSliderWidth / 2))
                .background(color.copy(alpha = 0.2f))
                .onSizeChanged { heightPx = it.height.coerceAtLeast(1) }
                .pointerInput(enabled) {
                    if (enabled) {
                        detectTapGestures {
                            onChange((1f - it.y / heightPx).coerceIn(0f, 1f))
                            onFinished()
                        }
                    }
                }.pointerInput(enabled) {
                    if (enabled) {
                        detectVerticalDragGestures(
                            onDragStart = { onChange((1f - it.y / heightPx).coerceIn(0f, 1f)) },
                            onDragEnd = onFinished,
                            onDragCancel = onFinished,
                        ) { change, _ ->
                            change.consume()
                            onChange((1f - change.position.y / heightPx).coerceIn(0f, 1f))
                        }
                    }
                },
        ) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(fraction.coerceIn(0f, 1f))
                    .background(color.copy(alpha = 0.9f)),
            )
        }
        Box(Modifier.height(26.dp), contentAlignment = Alignment.Center) { footer() }
    }
}

private fun clockText(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
