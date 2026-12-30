package com.metrolist.android.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.compose.AsyncImage
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.tabContentTopPadding
import com.metrolist.android.ui.theme.SystemBarAppearance
import com.metrolist.android.ui.utils.playSong
import com.metrolist.android.ui.video.PixelButton
import com.metrolist.android.ui.video.PixelShape
import com.metrolist.android.ui.video.PixelTag
import com.metrolist.android.ui.video.PixelTelevision
import com.metrolist.android.ui.video.VideoBorderColor
import com.metrolist.android.ui.video.VideoCyan
import com.metrolist.android.ui.video.VideoDisplayFont
import com.metrolist.android.ui.video.VideoInk
import com.metrolist.android.ui.video.VideoRed
import com.metrolist.android.ui.video.VideoSurfaceColor
import com.metrolist.android.ui.video.VideoText
import com.metrolist.android.ui.video.VideoTextDim
import com.metrolist.android.ui.video.VideoTheme
import com.metrolist.android.ui.video.VideoYellow
import com.metrolist.android.ui.video.pixelPanel
import com.metrolist.android.ui.video.videoBackdrop
import com.metrolist.shared.api.ExperimentalVideoFilter
import com.metrolist.shared.api.ExperimentalVideoResult
import com.metrolist.shared.api.experimentalVideoLinkId
import com.metrolist.shared.api.looksLikeVideoLink
import com.metrolist.shared.api.searchExperimentalVideos
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.clear_search
import com.metrolist.shared.generated.resources.experimental_video_all
import com.metrolist.shared.generated.resources.experimental_video_beta
import com.metrolist.shared.generated.resources.experimental_video_channel
import com.metrolist.shared.generated.resources.experimental_video_channels
import com.metrolist.shared.generated.resources.experimental_video_empty
import com.metrolist.shared.generated.resources.experimental_video_error
import com.metrolist.shared.generated.resources.experimental_video_hint
import com.metrolist.shared.generated.resources.experimental_video_idle
import com.metrolist.shared.generated.resources.experimental_video_invalid_link
import com.metrolist.shared.generated.resources.experimental_video_live
import com.metrolist.shared.generated.resources.experimental_video_not_ready
import com.metrolist.shared.generated.resources.experimental_video_playback_off
import com.metrolist.shared.generated.resources.experimental_video_search
import com.metrolist.shared.generated.resources.experimental_video_title
import com.metrolist.shared.generated.resources.experimental_video_videos
import com.metrolist.shared.generated.resources.experimental_video_warning
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.try_again
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.stringResource

@Composable
fun ExperimentalVideoScreen(
    onBack: () -> Unit,
    onVideoSelected: (String) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var requestNumber by rememberSaveable { mutableStateOf(0) }
    var lastOpenedLinkRequest by rememberSaveable { mutableStateOf(-1) }
    var filter by rememberSaveable { mutableStateOf(ExperimentalVideoFilter.ALL) }
    var results by remember { mutableStateOf<List<ExperimentalVideoResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var invalidLink by remember { mutableStateOf(false) }
    val player = LocalPlayerConnection.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val playerNotReady = stringResource(Res.string.experimental_video_not_ready)
    val linkInput = looksLikeVideoLink(submitted)
    LaunchedEffect(submitted, if (linkInput) null else filter, requestNumber) {
        results = emptyList()
        failed = false
        invalidLink = false
        if (submitted.isNotBlank()) {
            loading = true
            try {
                if (linkInput) {
                    val id = experimentalVideoLinkId(submitted)
                    if (id == null) {
                        invalidLink = true
                    } else {
                        val info = GlobalYouTubeRepository.instance.getSongPlayerInformation(id)
                        val title = info?.title
                        if (info == null || title.isNullOrBlank()) {
                            failed = true
                        } else {
                            val video = ExperimentalVideoResult(id, title, info.thumbnail, info.artist, null, false, info.isLive)
                            results = listOf(video)
                            if (lastOpenedLinkRequest != requestNumber) {
                                if (player == null) {
                                    Toast.makeText(context, playerNotReady, Toast.LENGTH_SHORT).show()
                                } else {
                                    lastOpenedLinkRequest = requestNumber
                                    onVideoSelected(id)
                                    playSong(video.toSong(), player, scope, startVideo = true)
                                }
                            }
                        }
                    }
                } else {
                    results = searchExperimentalVideos(submitted, filter)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                loading = false
            }
        }
    }
    fun submitSearch() {
        if (input.isNotBlank()) {
            submitted = input.trim()
            requestNumber++
            keyboard?.hide()
        }
    }

    fun openResult(result: ExperimentalVideoResult) {
        if (result.isChannel) {
            val intent =
                Intent(
                    Intent.ACTION_VIEW,
                    Uri
                        .Builder()
                        .scheme("https")
                        .authority("www.youtube.com")
                        .appendPath("channel")
                        .appendPath(result.id)
                        .build(),
                )
            if (intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
        } else if (player == null) {
            Toast.makeText(context, playerNotReady, Toast.LENGTH_SHORT).show()
        } else {
            onVideoSelected(result.id)
            playSong(result.toSong(), player, scope, startVideo = true)
        }
    }

    val view = LocalView.current
    LifecycleResumeEffect(view) {
        // The page is always dark, so the status bar icons must stay light.
        SystemBarAppearance.imageOwners++
        onPauseOrDispose { SystemBarAppearance.imageOwners-- }
    }

    VideoTheme {
        Column(
            Modifier
                .fillMaxSize()
                .videoBackdrop()
                .padding(top = tabContentTopPadding()),
        ) {
            VideoHeader(onBack)
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding =
                    PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = LocalMiniPlayerBottomInset.current + 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "notice", contentType = "notice") { VideoNotice() }
                if (!Settings.shared.musicVideoPlaybackEnabled) {
                    // Without this switch every video stays a still thumbnail, which looks like a stuck player.
                    item(key = "playbackOff", contentType = "playbackOff") {
                        Row(
                            Modifier.fillMaxWidth().pixelPanel(border = VideoRed).padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(Res.string.experimental_video_playback_off),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(checked = false, onCheckedChange = {
                                Settings.shared.musicVideoPlaybackEnabled = true
                            })
                        }
                    }
                }
                item(key = "search", contentType = "search") {
                    VideoSearchBar(input = input, onInputChange = { input = it }, onSubmit = { submitSearch() })
                }
                item(key = "filters", contentType = "filters") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExperimentalVideoFilter.entries.forEach { item ->
                            val label =
                                when (item) {
                                    ExperimentalVideoFilter.ALL -> Res.string.experimental_video_all
                                    ExperimentalVideoFilter.VIDEOS -> Res.string.experimental_video_videos
                                    ExperimentalVideoFilter.CHANNELS -> Res.string.experimental_video_channels
                                    ExperimentalVideoFilter.LIVE -> Res.string.experimental_video_live
                                }
                            VideoFilterChip(
                                text = stringResource(label),
                                selected = filter == item,
                                onClick = { filter = item },
                            )
                        }
                    }
                }
                if (loading) {
                    item(key = "loading", contentType = "status") {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(40.dp))
                        }
                    }
                }
                if (invalidLink) {
                    item(key = "invalidLink", contentType = "status") {
                        VideoMessage(stringResource(Res.string.experimental_video_invalid_link))
                    }
                }
                if (failed) {
                    item(key = "failed", contentType = "status") {
                        VideoMessage(stringResource(Res.string.experimental_video_error)) {
                            PixelButton(
                                onClick = { requestNumber++ },
                                fill = VideoYellow,
                                contentColor = VideoInk,
                                border = VideoYellow,
                            ) {
                                Text(
                                    stringResource(Res.string.try_again),
                                    fontFamily = VideoDisplayFont,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
                if (submitted.isBlank()) {
                    item(key = "idle", contentType = "idle") {
                        VideoEmptyState(stringResource(Res.string.experimental_video_idle))
                    }
                } else if (!loading && !failed && !invalidLink && results.isEmpty()) {
                    item(key = "empty", contentType = "idle") {
                        VideoEmptyState(stringResource(Res.string.experimental_video_empty))
                    }
                }
                items(
                    results,
                    key = { "${it.isChannel}:${it.id}" },
                    contentType = { if (it.isChannel) "channel" else "video" },
                ) { result ->
                    if (result.isChannel) {
                        VideoChannelCard(result) { openResult(result) }
                    } else {
                        VideoResultCard(result) { openResult(result) }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoHeader(onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PixelButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
        }
        PixelTelevision(Modifier.size(34.dp))
        Text(
            stringResource(Res.string.experimental_video_title),
            fontFamily = VideoDisplayFont,
            fontSize = 24.sp,
            color = VideoYellow,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        PixelTag(stringResource(Res.string.experimental_video_beta))
    }
}

@Composable
private fun VideoNotice() {
    Column(
        Modifier.fillMaxWidth().pixelPanel().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(Res.string.experimental_video_warning),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = VideoRed,
        )
        Text(
            stringResource(Res.string.experimental_video_hint),
            style = MaterialTheme.typography.bodySmall,
            color = VideoTextDim,
        )
    }
}

@Composable
private fun VideoSearchBar(
    input: String,
    onInputChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            placeholder = {
                Text(
                    stringResource(Res.string.experimental_video_search),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            singleLine = true,
            trailingIcon = {
                if (input.isNotEmpty()) {
                    IconButton(onClick = { onInputChange("") }) {
                        Icon(MetrolistIcons.Filled.Close, stringResource(Res.string.clear_search))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            shape = PixelShape(),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = VideoSurfaceColor,
                    unfocusedContainerColor = VideoSurfaceColor,
                    focusedBorderColor = VideoYellow,
                    unfocusedBorderColor = VideoBorderColor,
                ),
            modifier = Modifier.weight(1f),
        )
        PixelButton(
            onClick = onSubmit,
            enabled = input.isNotBlank(),
            fill = VideoYellow,
            contentColor = VideoInk,
            border = VideoYellow,
            modifier = Modifier.size(56.dp),
        ) {
            Icon(MetrolistIcons.Outlined.Search, stringResource(Res.string.search))
        }
    }
}

@Composable
private fun VideoFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .pixelPanel(
                fill = if (selected) VideoYellow else VideoSurfaceColor,
                border = if (selected) VideoYellow else VideoBorderColor,
            ).selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .heightIn(min = 40.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = VideoDisplayFont, fontSize = 13.sp, color = if (selected) VideoInk else VideoText)
    }
}

@Composable
private fun VideoMessage(
    text: String,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        Modifier.fillMaxWidth().pixelPanel(border = VideoRed).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

@Composable
private fun VideoEmptyState(text: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        PixelTelevision(Modifier.size(112.dp))
        Text(text, fontFamily = VideoDisplayFont, fontSize = 14.sp, lineHeight = 22.sp, color = VideoTextDim, textAlign = TextAlign.Center)
    }
}

@Composable
private fun VideoResultCard(
    result: ExperimentalVideoResult,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .pixelPanel()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) {
            AsyncImage(
                model = result.thumbnail,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            if (result.isLive) {
                PixelTag(
                    stringResource(Res.string.experimental_video_live),
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                )
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(36.dp)
                    .background(VideoYellow, PixelShape()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(MetrolistIcons.Rounded.PlayArrow, contentDescription = null, tint = VideoInk)
            }
        }
        Column(Modifier.padding(horizontal = 6.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(result.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            result.channel?.let {
                Text(
                    it,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = VideoCyan,
                )
            }
        }
    }
}

@Composable
private fun VideoChannelCard(
    result: ExperimentalVideoResult,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .pixelPanel()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AsyncImage(
            model = result.thumbnail,
            contentDescription = null,
            modifier = Modifier.size(56.dp).clip(CircleShape).background(VideoBorderColor),
            contentScale = ContentScale.Crop,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(result.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            PixelTag(stringResource(Res.string.experimental_video_channel), fill = VideoCyan)
        }
        Icon(MetrolistIcons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = VideoTextDim)
    }
}
