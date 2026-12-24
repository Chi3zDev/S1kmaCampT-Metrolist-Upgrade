/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.blurred_artwork
import com.metrolist.shared.generated.resources.customize_colors
import com.metrolist.shared.generated.resources.gradient
import com.metrolist.shared.generated.resources.logo
import com.metrolist.shared.generated.resources.lyrics_poster_glass
import com.metrolist.shared.generated.resources.lyrics_share_failed
import com.metrolist.shared.generated.resources.lyrics_video_no_audio
import com.metrolist.shared.generated.resources.lyrics_video_preparing
import com.metrolist.shared.generated.resources.lyrics_video_save_gallery
import com.metrolist.shared.generated.resources.lyrics_video_saved
import com.metrolist.shared.generated.resources.lyrics_video_share
import com.metrolist.shared.generated.resources.lyrics_video_stop
import com.metrolist.shared.generated.resources.player_background_style
import com.metrolist.shared.generated.resources.preview
import com.metrolist.shared.generated.resources.remove
import com.metrolist.shared.generated.resources.settings_solid
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.share_arrange_cascade
import com.metrolist.shared.generated.resources.share_arrange_centered
import com.metrolist.shared.generated.resources.share_arrange_fan
import com.metrolist.shared.generated.resources.share_arrange_raised
import com.metrolist.shared.generated.resources.share_arrange_tilted
import com.metrolist.shared.generated.resources.share_arrange_zigzag
import com.metrolist.shared.generated.resources.share_arrangement
import com.metrolist.shared.generated.resources.share_card_size
import com.metrolist.shared.generated.resources.share_collage_carousel
import com.metrolist.shared.generated.resources.share_collage_grid
import com.metrolist.shared.generated.resources.share_collage_ios
import com.metrolist.shared.generated.resources.share_collage_layout
import com.metrolist.shared.generated.resources.share_music_add
import com.metrolist.shared.generated.resources.share_music_empty
import com.metrolist.shared.generated.resources.share_music_limit
import com.metrolist.shared.generated.resources.share_song_pick
import com.metrolist.shared.generated.resources.share_tab_background
import com.metrolist.shared.generated.resources.share_tab_card
import com.metrolist.shared.generated.resources.share_tab_music
import com.metrolist.shared.generated.resources.share_video_hint
import com.metrolist.shared.generated.resources.share_video_preview_play
import com.metrolist.shared.generated.resources.share_video_preview_stop
import com.metrolist.shared.generated.resources.share_video_segment
import com.metrolist.shared.generated.resources.share_video_segment_range
import com.metrolist.shared.generated.resources.share_video_timeline_hint
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.LiquidButton
import com.metrolist.shared.ui.components.LiquidGlassChip
import com.metrolist.shared.ui.components.LiquidGlassIconButton
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.getGradientColors
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.TimeSource

/** A song that can be put on the player poster. */
data class PlayerShareTrack(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
)

private const val MAX_POSTER_SONGS = 6
private const val POSTER_UNITS_WIDTH = 340f
private const val VIDEO_MIN_MS = 3_000L
private const val VIDEO_MAX_MS = 30_000L
private const val VIDEO_DEFAULT_MS = 15_000L

// H.264 encoders want sizes that are multiples of 16; 720 by 1280 is the 9:16 poster.
private const val VIDEO_WIDTH = 720
private const val VIDEO_HEIGHT = 1280

/**
 * The page that shares the player as an image. It looks and works like the lyrics share page and draws the same media card,
 * only without lyrics.
 */
@Composable
fun PlayerShareDialog(
    title: String,
    artist: String,
    artworkUrl: String?,
    positionMs: Long,
    durationMs: Long,
    queue: List<PlayerShareTrack> = emptyList(),
    currentId: String? = null,
    onExportVideo: (suspend (LyricsVideoRequest, LyricsVideoDestination) -> LyricsVideoOutcome)? = null,
    previewAudio: LyricsPreviewAudio? = null,
    onExport: suspend (ImageBitmap) -> Boolean,
    onDismiss: () -> Unit,
) {
    var background by remember { mutableStateOf(LyricsImageBackground.GLASS) }
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var blurredArtwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var palette by remember { mutableStateOf(emptyList<Color>()) }
    var loadingArtwork by remember { mutableStateOf(artworkUrl != null) }
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var customGradient by remember { mutableStateOf<PosterGradient?>(null) }
    var cardTransform by remember { mutableStateOf(PosterCardTransform()) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var extraTracks by remember { mutableStateOf(emptyList<PlayerShareTrack>()) }
    var extraArtwork by remember { mutableStateOf(emptyMap<String, ImageBitmap>()) }
    var collageTemplate by remember { mutableStateOf(PosterCollageTemplate.IOS_CARDS) }
    var arrangement by remember { mutableStateOf(PosterArrangement.FAN) }
    // How far the user has moved, turned or resized each song poster from its preset place; index 0 is the playing song.
    var songAdjust by remember { mutableStateOf(emptyList<PosterCardTransform>()) }
    var selectedSong by remember { mutableIntStateOf(0) }
    var picking by remember { mutableStateOf(false) }
    fun adjustSong(
        index: Int,
        change: (PosterCardTransform) -> PosterCardTransform,
    ) {
        val list = songAdjust.toMutableList()
        while (list.size <= index) list.add(PosterCardTransform())
        list[index] = change(list[index])
        songAdjust = list
    }
    val videoAvailable = onExportVideo != null && durationMs >= VIDEO_MIN_MS
    var segmentLength by remember { mutableStateOf(minOf(durationMs, VIDEO_DEFAULT_MS)) }
    var segmentStart by remember { mutableStateOf(positionMs.coerceIn(0L, (durationMs - segmentLength).coerceAtLeast(0L))) }
    var videoChoice by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableStateOf(0f) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var savedNotice by remember { mutableStateOf(false) }
    var previewing by remember { mutableStateOf(false) }
    var previewElapsed by remember { mutableStateOf(0L) }
    var previewFrame by remember { mutableStateOf<ImageBitmap?>(null) }
    var silentNotice by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalPlatformContext.current
    val blurRadius = 12
    LaunchedEffect(artworkUrl, blurRadius) {
        loadingArtwork = artworkUrl != null
        try {
            if (artworkUrl != null) {
                val result = SingletonImageLoader.get(context).execute(ImageRequest.Builder(context).data(artworkUrl).size(1024).build())
                val image = result.image?.toImageBitmap()
                if (image != null) {
                    val prepared = withContext(Dispatchers.Default) { prepareLyricsArtwork(image, blurRadius) }
                    artwork = image
                    palette = prepared.first
                    blurredArtwork = prepared.second
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The card is drawn without the cover.
        } finally {
            loadingArtwork = false
        }
    }
    LaunchedEffect(extraTracks) {
        val missing = extraTracks.filter { it.artworkUrl != null && it.id !in extraArtwork }
        for (track in missing) {
            try {
                val result = SingletonImageLoader.get(context).execute(ImageRequest.Builder(context).data(track.artworkUrl).size(512).build())
                result.image?.toImageBitmap()?.let { extraArtwork = extraArtwork + (track.id to it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The song is drawn without its cover.
            }
        }
    }
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val renderMutex = remember { Mutex() }
    val logo = painterResource(Res.drawable.logo)
    val appName = stringResource(Res.string.app_name)
    val direction = LocalLayoutDirection.current
    val posterBackground = palette.firstOrNull() ?: MaterialTheme.colorScheme.surface
    val effectiveBackground = if (artwork == null) LyricsImageBackground.SOLID else background
    val textColor =
        lyricsPosterTextColor(
            LyricsPosterStyle.PLAYER,
            effectiveBackground == LyricsImageBackground.SOLID,
            posterBackground.luminance(),
        )
    val style =
        LyricsImageStyle(
            background = effectiveBackground,
            posterStyle = LyricsPosterStyle.PLAYER,
            backgroundColor = posterBackground,
            textColor = textColor,
            secondaryColor = textColor.copy(alpha = 0.8f),
            alignment = TextAlign.Start,
            songPositionMs = positionMs,
            songDurationMs = durationMs.takeIf { it > 0L },
            deviceLabel = appName,
            deviceIcon = logo,
            customGradient = customGradient.takeIf { effectiveBackground == LyricsImageBackground.GRADIENT },
            cardTransform = cardTransform.takeUnless { it.isIdentity },
            glassMaterial = LocalPosterGlassMaterial.current,
        )
    val coverGradient =
        PosterGradient(
            PosterGradientPattern.LINEAR,
            palette.firstOrNull()?.let(::getGradientColors) ?: listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surface),
        )

    suspend fun render(
        sizePx: Int,
        videoElapsedMs: Long? = null,
    ): ImageBitmap {
        // A video frame moves the progress bar, the equalizer and an animated gradient with the song.
        val frameStyle =
            if (videoElapsedMs == null) {
                style
            } else {
                style.copy(songPositionMs = segmentStart + videoElapsedMs, motionTimeMs = videoElapsedMs, flatFrame = true)
            }
        return withContext(Dispatchers.Default) {
            renderMutex.withLock {
                if (extraTracks.isEmpty()) {
                    renderPlayerLyricsPoster(
                        "",
                        title,
                        artist,
                        artwork,
                        blurredArtwork,
                        palette,
                        frameStyle,
                        measurer,
                        direction,
                        sizePx,
                        16f / 9f,
                        square = false,
                        equalizerPhase = videoElapsedMs?.let { it / 1000f * 0.9f },
                    )
                } else {
                    val tracks =
                        listOf(PosterCollageTrack(title, artist, artwork)) +
                            extraTracks.map { PosterCollageTrack(it.title, it.artist, extraArtwork[it.id]) }
                    renderPlayerCollagePoster(tracks, arrangement, songAdjust, selectedSong, blurredArtwork, palette, frameStyle, measurer, direction, sizePx, 16f / 9f)
                }
            }
        }
    }

    LaunchedEffect(style, artwork, blurredArtwork, palette, loadingArtwork, direction, title, artist, extraTracks, extraArtwork, arrangement, songAdjust, selectedSong, tab, segmentStart) {
        if (!loadingArtwork) {
            // The last picture stays up while the next one is drawn, so dragging the card does not flicker.
            delay(30)
            failed = false
            try {
                bitmap = render(540, if (tab == 3 && videoAvailable) 0L else null)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
    }
    LaunchedEffect(tab) { if (tab != 3) previewing = false }
    DisposableEffect(Unit) { onDispose { previewAudio?.stop() } }
    // Plays the chosen part with its sound, again and again. Moving the window restarts it from the new place.
    LaunchedEffect(previewing, segmentStart, segmentLength) {
        if (!previewing) return@LaunchedEffect
        // A short wait so dragging the window does not restart the audio on every pixel.
        delay(250)
        try {
            while (true) {
                val audible = previewAudio?.start(segmentStart) ?: false
                silentNotice = !audible
                val mark = TimeSource.Monotonic.markNow()
                while (true) {
                    val elapsed = mark.elapsedNow().inWholeMilliseconds
                    if (elapsed >= segmentLength) break
                    previewElapsed = elapsed
                    previewFrame = render(540, elapsed)
                }
                previewAudio?.stop()
            }
        } finally {
            previewAudio?.stop()
            previewFrame = null
        }
    }
    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = !busy, dismissOnClickOutside = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LiquidGlassIconButton(onClick = onDismiss, enabled = !busy) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                    Text(
                        stringResource(Res.string.customize_colors),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.verticalGradient(listOf(posterBackground.copy(alpha = 0.32f), MaterialTheme.colorScheme.surfaceContainerLow)))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 16f)
                            .shadow(18.dp, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .onSizeChanged { previewSize = it }
                            .pointerInput(Unit) {
                                detectTapGestures { tap ->
                                    if (busy || tab != 2 || extraTracks.isEmpty() || previewSize.width == 0) return@detectTapGestures
                                    val posterHeight = POSTER_UNITS_WIDTH * 16f / 9f
                                    val point = Offset(tap.x / previewSize.width * POSTER_UNITS_WIDTH, tap.y / previewSize.height * posterHeight)
                                    val slots = collageSlots(arrangement, extraTracks.size + 1, posterHeight, songAdjust)
                                    // The poster on top wins when several are under the finger; otherwise the nearest one is picked.
                                    val hit =
                                        collageDrawOrder(collageTemplate, slots, selectedSong).lastOrNull { slots[it].rect.contains(point) }
                                            ?: slots.indices.minByOrNull { (slots[it].rect.center - point).getDistance() }
                                    if (hit != null) selectedSong = hit
                                }
                            }.pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, rotation ->
                                    if (busy || previewSize.width == 0 || previewSize.height == 0) return@detectTransformGestures
                                    if (tab == 2 && extraTracks.isNotEmpty()) {
                                        adjustSong(selectedSong.coerceIn(0, extraTracks.size)) { current ->
                                            current.copy(
                                                offsetX = (current.offsetX + pan.x / previewSize.width).coerceIn(-1f, 1f),
                                                offsetY = (current.offsetY + pan.y / previewSize.height).coerceIn(-1f, 1f),
                                                rotation = (current.rotation + rotation + 540f) % 360f - 180f,
                                                scale = (current.scale * zoom).coerceIn(MIN_CARD_SCALE, MAX_CARD_SCALE),
                                            )
                                        }
                                        return@detectTransformGestures
                                    }
                                    val current = cardTransform
                                    cardTransform =
                                        current.copy(
                                            offsetX = (current.offsetX + pan.x / previewSize.width).coerceIn(-MAX_CARD_OFFSET, MAX_CARD_OFFSET),
                                            offsetY = (current.offsetY + pan.y / previewSize.height).coerceIn(-MAX_CARD_OFFSET, MAX_CARD_OFFSET),
                                            rotation = (current.rotation + rotation + 540f) % 360f - 180f,
                                            scale = (current.scale * zoom).coerceIn(MIN_CARD_SCALE, MAX_CARD_SCALE),
                                        )
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        (previewFrame.takeIf { previewing } ?: bitmap)?.let { Image(it, stringResource(Res.string.preview), Modifier.fillMaxSize()) }
                        if (tab == 2 && extraTracks.isNotEmpty()) {
                            // Shows which song poster the next drag moves; it is not part of the exported picture.
                            val accent = MaterialTheme.colorScheme.primary
                            Canvas(Modifier.fillMaxSize()) {
                                val unitPx = size.width / POSTER_UNITS_WIDTH
                                val slots = collageSlots(arrangement, extraTracks.size + 1, POSTER_UNITS_WIDTH * 16f / 9f, songAdjust)
                                slots.getOrNull(selectedSong)?.let { slot ->
                                    rotate(slot.rotation, Offset(slot.centerX * unitPx, slot.centerY * unitPx)) {
                                        drawRoundRect(
                                            accent,
                                            Offset(slot.rect.left * unitPx, slot.rect.top * unitPx),
                                            Size(slot.width * unitPx, slot.height * unitPx),
                                            CornerRadius(14f * unitPx / 2f),
                                            style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
                                        )
                                    }
                                }
                            }
                        }
                        if (bitmap == null && !failed) ContainedLoadingIndicator()
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LyricsSegmented(
                        labels =
                            listOfNotNull(
                                stringResource(Res.string.share_tab_background),
                                stringResource(Res.string.share_tab_card),
                                stringResource(Res.string.share_tab_music),
                                stringResource(Res.string.video).takeIf { videoAvailable },
                            ),
                        selected = tab,
                        enabled = !busy,
                        onSelect = { tab = it },
                    )
                    if (tab == 0) {
                        Text(stringResource(Res.string.player_background_style))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LyricsImageBackground.entries.forEach { option ->
                                LiquidGlassChip(
                                    selected = background == option,
                                    enabled = !busy && (option == LyricsImageBackground.SOLID || artwork != null),
                                    onClick = { background = option },
                                    label = {
                                        Text(
                                            stringResource(
                                                when (option) {
                                                    LyricsImageBackground.GLASS -> Res.string.lyrics_poster_glass
                                                    LyricsImageBackground.SOLID -> Res.string.settings_solid
                                                    LyricsImageBackground.BLUR -> Res.string.blurred_artwork
                                                    LyricsImageBackground.GRADIENT -> Res.string.gradient
                                                },
                                            ),
                                            maxLines = 1,
                                        )
                                    },
                                )
                            }
                        }
                        if (background == LyricsImageBackground.GRADIENT) {
                            if (videoAvailable) AnimatedGradientControls(customGradient ?: coverGradient, !busy) { customGradient = it }
                            PosterGradientEditor(customGradient ?: coverGradient, palette, !busy) { customGradient = it }
                        }
                    } else if (tab == 1) {
                        PosterCardControls(cardTransform, !busy) { cardTransform = it }
                    } else if (tab == 3 && videoAvailable) {
                        Text(stringResource(Res.string.share_video_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            stringResource(
                                Res.string.share_video_segment_range,
                                clockLabel(segmentStart),
                                clockLabel(segmentStart + segmentLength),
                                "${segmentLength / 1000L}s",
                            ),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        SegmentTimeline(
                            durationMs,
                            segmentStart,
                            segmentLength,
                            previewElapsed.takeIf { previewing },
                            VIDEO_MIN_MS,
                            minOf(durationMs, VIDEO_MAX_MS),
                            !busy,
                        ) { start, length ->
                            segmentStart = start
                            segmentLength = length
                        }
                        Text(stringResource(Res.string.share_video_timeline_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FilledTonalButton(
                            onClick = { previewing = !previewing },
                            enabled = !busy && bitmap != null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(if (previewing) Res.string.share_video_preview_stop else Res.string.share_video_preview_play), maxLines = 1)
                        }
                        LabeledSlider(
                            stringResource(Res.string.share_video_segment),
                            segmentStart.toFloat(),
                            0f..(durationMs - segmentLength).coerceAtLeast(1L).toFloat(),
                            clockLabel(segmentStart),
                            !busy && durationMs > segmentLength,
                        ) { segmentStart = it.toLong() }
                        LabeledSlider(
                            stringResource(Res.string.share_card_size),
                            segmentLength.toFloat(),
                            VIDEO_MIN_MS.toFloat()..minOf(durationMs, VIDEO_MAX_MS).toFloat().coerceAtLeast(VIDEO_MIN_MS + 1f),
                            "${segmentLength / 1000L}s",
                            !busy && durationMs > VIDEO_MIN_MS,
                        ) {
                            segmentLength = it.toLong().coerceAtLeast(VIDEO_MIN_MS)
                            segmentStart = segmentStart.coerceAtMost((durationMs - segmentLength).coerceAtLeast(0L))
                        }
                    } else {
                        val candidates = queue.filter { candidate -> candidate.id != currentId && extraTracks.none { it.id == candidate.id } }
                        Text(stringResource(Res.string.share_music_limit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        extraTracks.forEach { track ->
                            ShareTrackRow(track, !busy) {
                                val position = extraTracks.indexOf(track) + 1
                                extraTracks = extraTracks - track
                                songAdjust = songAdjust.filterIndexed { index, _ -> index != position }
                                selectedSong = selectedSong.coerceAtMost(extraTracks.size)
                            }
                        }
                        if (extraTracks.isNotEmpty()) {
                            Text(stringResource(Res.string.share_collage_layout))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PosterCollageTemplate.entries.forEach { option ->
                                    LiquidGlassChip(
                                        selected = collageTemplate == option,
                                        enabled = !busy,
                                        onClick = {
                                            collageTemplate = option
                                            arrangement = PosterArrangement.entries.first { it.template == option }
                                            songAdjust = emptyList()
                                        },
                                        label = {
                                            Text(
                                                stringResource(
                                                    when (option) {
                                                        PosterCollageTemplate.IOS_CARDS -> Res.string.share_collage_ios
                                                        PosterCollageTemplate.CAROUSEL -> Res.string.share_collage_carousel
                                                    },
                                                ),
                                                maxLines = 1,
                                            )
                                        },
                                    )
                                }
                            }
                            Text(stringResource(Res.string.share_arrangement))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PosterArrangement.entries.filter { it.template == collageTemplate }.forEach { option ->
                                    LiquidGlassChip(
                                        selected = arrangement == option,
                                        enabled = !busy,
                                        onClick = {
                                            arrangement = option
                                            songAdjust = emptyList()
                                        },
                                        label = {
                                            Text(
                                                stringResource(
                                                    when (option) {
                                                        PosterArrangement.FAN -> Res.string.share_arrange_fan
                                                        PosterArrangement.CASCADE -> Res.string.share_arrange_cascade
                                                        PosterArrangement.ZIGZAG -> Res.string.share_arrange_zigzag
                                                        PosterArrangement.GRID -> Res.string.share_collage_grid
                                                        PosterArrangement.CENTERED -> Res.string.share_arrange_centered
                                                        PosterArrangement.RAISED -> Res.string.share_arrange_raised
                                                        PosterArrangement.TILTED -> Res.string.share_arrange_tilted
                                                    },
                                                ),
                                                maxLines = 1,
                                            )
                                        },
                                    )
                                }
                            }
                            Text(stringResource(Res.string.share_song_pick))
                            val songScroll = rememberScrollState()
                            Row(Modifier.fillMaxWidth().horizontalScroll(songScroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (listOf(title) + extraTracks.map { it.title }).forEachIndexed { index, name ->
                                    LiquidGlassChip(
                                        selected = selectedSong == index,
                                        enabled = !busy,
                                        onClick = { selectedSong = index },
                                        label = { Text("${index + 1}. $name", maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 140.dp)) },
                                    )
                                }
                            }
                            SongPlacementControls(songAdjust.getOrNull(selectedSong) ?: PosterCardTransform(), !busy) { moved ->
                                adjustSong(selectedSong) { moved }
                            }
                        }
                        if (extraTracks.size + 1 < MAX_POSTER_SONGS) {
                            LiquidGlassChip(
                                selected = picking,
                                enabled = !busy,
                                onClick = { picking = !picking },
                                label = { Text(stringResource(Res.string.share_music_add), maxLines = 1) },
                            )
                            if (picking) {
                                if (candidates.isEmpty()) {
                                    Text(stringResource(Res.string.share_music_empty), style = MaterialTheme.typography.bodySmall)
                                }
                                candidates.forEach { track ->
                                    ShareTrackRow(track, !busy, add = true) {
                                        extraTracks = extraTracks + track
                                        if (extraTracks.size + 1 >= MAX_POSTER_SONGS) picking = false
                                    }
                                }
                            }
                        }
                    }
                }
                if (failed) Text(stringResource(Res.string.lyrics_share_failed), color = MaterialTheme.colorScheme.error)
                if (savedNotice) Text(stringResource(Res.string.lyrics_video_saved))
                if (silentNotice) Text(stringResource(Res.string.lyrics_video_no_audio))
                if (tab == 3 && videoAvailable) {
                    fun startVideo(destination: LyricsVideoDestination) {
                        val exportVideo = onExportVideo ?: return
                        previewing = false
                        busy = true
                        videoChoice = false
                        savedNotice = false
                        silentNotice = false
                        failed = false
                        exportProgress = 0f
                        exportJob =
                            scope.launch {
                                try {
                                    val total = segmentLength
                                    val request =
                                        LyricsVideoRequest(VIDEO_WIDTH, VIDEO_HEIGHT, total, 24, segmentStart) { timeMs ->
                                            exportProgress = (timeMs.toFloat() / total).coerceIn(0f, 1f) * 0.95f
                                            render(VIDEO_WIDTH, timeMs)
                                        }
                                    when (exportVideo(request, destination)) {
                                        LyricsVideoOutcome.SHARED -> onDismiss()
                                        LyricsVideoOutcome.SHARED_WITHOUT_AUDIO -> silentNotice = true
                                        LyricsVideoOutcome.SAVED -> savedNotice = true
                                        LyricsVideoOutcome.SAVED_WITHOUT_AUDIO -> {
                                            savedNotice = true
                                            silentNotice = true
                                        }
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    failed = true
                                } finally {
                                    busy = false
                                    exportJob = null
                                }
                            }
                    }
                    if (busy) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(Res.string.lyrics_video_preparing, "${(exportProgress * 100).roundToInt()}%"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { exportJob?.cancel() }) { Text(stringResource(Res.string.lyrics_video_stop)) }
                            }
                            LinearProgressIndicator(progress = { exportProgress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)))
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                enabled = bitmap != null,
                                onClick = { startVideo(LyricsVideoDestination.GALLERY) },
                                modifier = Modifier.weight(1f).height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) { Text(stringResource(Res.string.lyrics_video_save_gallery), maxLines = 1) }
                            Button(
                                enabled = bitmap != null,
                                onClick = { startVideo(LyricsVideoDestination.SHARE) },
                                modifier = Modifier.weight(1f).height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) { Text(stringResource(Res.string.lyrics_video_share), maxLines = 1) }
                        }
                    }
                } else {
                    LiquidButton(
                        enabled = bitmap != null && !busy,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        tint = MaterialTheme.colorScheme.primaryContainer,
                        onClick = {
                            busy = true
                            failed = false
                            scope.launch {
                                try {
                                    if (onExport(render(1080))) onDismiss()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    failed = true
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) { Text(stringResource(Res.string.share), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer) }
                }
            }
        }
    }
}

@Composable
private fun ShareTrackRow(
    track: PlayerShareTrack,
    enabled: Boolean,
    add: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(url = track.artworkUrl, modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            if (add) MetrolistIcons.Filled.Add else MetrolistIcons.Filled.Close,
            contentDescription = if (add) stringResource(Res.string.share_music_add) else stringResource(Res.string.remove),
            modifier = Modifier.size(20.dp),
        )
    }
}
