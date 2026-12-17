/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.ui.components.IosGlyph
import com.metrolist.shared.ui.components.IosGlyphButton
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/** Song and video modes as two plain labels instead of a pair of filled buttons. */
@Composable
internal fun MinimalAudioVideoSwitcher(
    songDescription: String,
    videoDescription: String,
    isVideoActive: Boolean,
    isResolving: Boolean,
    contentColor: Color,
    onSongClick: () -> Unit,
    onVideoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        MinimalTab(songDescription, !isVideoActive, contentColor, !isResolving, onSongClick)
        Box(Modifier.size(width = 1.dp, height = 14.dp).background(contentColor.copy(alpha = 0.4f)))
        MinimalTab(videoDescription, isVideoActive, contentColor, !isResolving, onVideoClick)
    }
}

@Composable
private fun MinimalTab(
    text: String,
    selected: Boolean,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        color = color.copy(alpha = if (selected) 1f else 0.5f),
        maxLines = 1,
        modifier =
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
internal fun MinimalIconButton(
    icon: ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 24.dp,
) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(contentColor = tint),
        modifier = modifier.size(size),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(iconSize))
    }
}

/** Like and share as plain icons that sit beside the title. */
@Composable
internal fun MinimalSongActions(
    isLiked: Boolean,
    onLikeClick: () -> Unit,
    onShareClick: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        MinimalIconButton(MetrolistIcons.Outlined.Share, stringResource(Res.string.share), color, onShareClick)
        MinimalIconButton(
            if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
            stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
            color,
            onLikeClick,
        )
    }
}

internal enum class MinimalTransportStyle {
    /** Shuffle, rewind, a bare play glyph, fast-forward and repeat. */
    MODERN,

    /** Repeat, skip, a play glyph inside an outlined circle, skip and shuffle. */
    VINYL,

    /** Repeat, skip, a filled play circle, skip and shuffle. */
    CAROUSEL,
}

/** The transport row of the Modern and Carousel players: plain glyphs without button containers. */
@Composable
internal fun MinimalTransportControls(
    style: MinimalTransportStyle,
    isPlaying: Boolean,
    isLoading: Boolean,
    showLoadingIndicator: Boolean,
    isShuffleOn: Boolean,
    repeatMode: Int,
    color: Color,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
    playPauseFocusRequester: FocusRequester? = null,
) {
    val shuffleButton: @Composable () -> Unit = {
        MinimalIconButton(
            MetrolistIcons.Rounded.Shuffle,
            stringResource(Res.string.shuffle),
            color.copy(alpha = if (isShuffleOn) 1f else 0.55f),
            onToggleShuffle,
        )
    }
    val repeatButton: @Composable () -> Unit = {
        MinimalIconButton(
            if (repeatMode == 1) MetrolistIcons.Rounded.RepeatOne else MetrolistIcons.Rounded.Repeat,
            stringResource(Res.string.repeat),
            color.copy(alpha = if (repeatMode != 0) 1f else 0.55f),
            onToggleRepeat,
        )
    }
    val previousDescription = stringResource(Res.string.previous)
    val nextDescription = stringResource(Res.string.next)
    val playDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play)
    val glyph = if (isPlaying) IosGlyph.PAUSE else IosGlyph.PLAY
    val onCircle = if (color.luminance() > 0.5f) Color.Black.copy(alpha = 0.85f) else Color.White

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (style == MinimalTransportStyle.MODERN) shuffleButton() else repeatButton()
        if (style == MinimalTransportStyle.MODERN) {
            IosGlyphButton(IosGlyph.REWIND, previousDescription, color, 48.dp, 24.dp, onSkipPrevious)
        } else {
            MinimalIconButton(MetrolistIcons.Rounded.SkipPrevious, previousDescription, color, onSkipPrevious, size = 52.dp, iconSize = 32.dp)
        }
        Box(
            modifier =
                Modifier
                    .size(64.dp)
                    .then(if (playPauseFocusRequester != null) Modifier.focusRequester(playPauseFocusRequester) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading && showLoadingIndicator) {
                LoadingIndicator(color = color, modifier = Modifier.size(40.dp))
            } else if (style == MinimalTransportStyle.MODERN) {
                IosGlyphButton(glyph, playDescription, color, 64.dp, 30.dp, onTogglePlay)
            } else if (style == MinimalTransportStyle.VINYL) {
                Box(Modifier.size(64.dp).border(2.dp, color, CircleShape), contentAlignment = Alignment.Center) {
                    IosGlyphButton(glyph, playDescription, color, 60.dp, 24.dp, onTogglePlay)
                }
            } else {
                Box(Modifier.size(60.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                    IosGlyphButton(glyph, playDescription, onCircle, 60.dp, 22.dp, onTogglePlay)
                }
            }
        }
        if (style == MinimalTransportStyle.MODERN) {
            IosGlyphButton(IosGlyph.FORWARD, nextDescription, color, 48.dp, 24.dp, onSkipNext)
        } else {
            MinimalIconButton(MetrolistIcons.Rounded.SkipNext, nextDescription, color, onSkipNext, size = 52.dp, iconSize = 32.dp)
        }
        if (style == MinimalTransportStyle.MODERN) repeatButton() else shuffleButton()
    }
}
