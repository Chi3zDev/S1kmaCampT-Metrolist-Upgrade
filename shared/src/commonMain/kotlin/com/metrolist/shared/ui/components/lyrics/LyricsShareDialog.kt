/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_font_nunito_bold
import com.metrolist.shared.generated.resources.app_font_nunito_extrabold
import com.metrolist.shared.generated.resources.app_font_plus_jakarta_sans_bold
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.apple_music_style
import com.metrolist.shared.generated.resources.archivo_black_poster
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.blurred_artwork
import com.metrolist.shared.generated.resources.braccato_style
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.comic_relief_poster_bold
import com.metrolist.shared.generated.resources.crimson_text_poster_bold
import com.metrolist.shared.generated.resources.customize_colors
import com.metrolist.shared.generated.resources.expressive_style
import com.metrolist.shared.generated.resources.fira_sans_poster_bold
import com.metrolist.shared.generated.resources.gradient
import com.metrolist.shared.generated.resources.logo
import com.metrolist.shared.generated.resources.lyrics_lines_all
import com.metrolist.shared.generated.resources.lyrics_lines_pick_all
import com.metrolist.shared.generated.resources.lyrics_lines_pick_single
import com.metrolist.shared.generated.resources.lyrics_lines_single
import com.metrolist.shared.generated.resources.lyrics_mode_image
import com.metrolist.shared.generated.resources.lyrics_mode_video
import com.metrolist.shared.generated.resources.lyrics_poster_classic
import com.metrolist.shared.generated.resources.lyrics_poster_focus
import com.metrolist.shared.generated.resources.lyrics_poster_font
import com.metrolist.shared.generated.resources.lyrics_poster_font_archivo_black
import com.metrolist.shared.generated.resources.lyrics_poster_font_comic_relief
import com.metrolist.shared.generated.resources.lyrics_poster_font_crimson_text
import com.metrolist.shared.generated.resources.lyrics_poster_font_fira_sans
import com.metrolist.shared.generated.resources.lyrics_poster_font_handwriting
import com.metrolist.shared.generated.resources.lyrics_poster_font_mono
import com.metrolist.shared.generated.resources.lyrics_poster_font_poppins
import com.metrolist.shared.generated.resources.lyrics_poster_font_sans
import com.metrolist.shared.generated.resources.lyrics_poster_font_serif
import com.metrolist.shared.generated.resources.lyrics_poster_format
import com.metrolist.shared.generated.resources.lyrics_poster_glass
import com.metrolist.shared.generated.resources.lyrics_poster_glass_card
import com.metrolist.shared.generated.resources.lyrics_poster_player
import com.metrolist.shared.generated.resources.lyrics_poster_style
import com.metrolist.shared.generated.resources.lyrics_poster_weight
import com.metrolist.shared.generated.resources.lyrics_poster_weight_bold
import com.metrolist.shared.generated.resources.lyrics_poster_weight_extrabold
import com.metrolist.shared.generated.resources.lyrics_poster_weight_medium
import com.metrolist.shared.generated.resources.lyrics_poster_weight_normal
import com.metrolist.shared.generated.resources.lyrics_preview_play
import com.metrolist.shared.generated.resources.lyrics_preview_stop
import com.metrolist.shared.generated.resources.lyrics_share_animation
import com.metrolist.shared.generated.resources.lyrics_share_artwork_failed
import com.metrolist.shared.generated.resources.lyrics_share_as_video
import com.metrolist.shared.generated.resources.lyrics_share_auto_fit
import com.metrolist.shared.generated.resources.lyrics_share_color
import com.metrolist.shared.generated.resources.lyrics_share_content_scale
import com.metrolist.shared.generated.resources.lyrics_share_failed
import com.metrolist.shared.generated.resources.lyrics_share_landscape_image
import com.metrolist.shared.generated.resources.lyrics_share_portrait_image
import com.metrolist.shared.generated.resources.lyrics_share_square_image
import com.metrolist.shared.generated.resources.lyrics_share_story_image
import com.metrolist.shared.generated.resources.lyrics_share_story_style
import com.metrolist.shared.generated.resources.lyrics_share_text
import com.metrolist.shared.generated.resources.lyrics_share_text_size
import com.metrolist.shared.generated.resources.lyrics_tab_background
import com.metrolist.shared.generated.resources.lyrics_tab_format
import com.metrolist.shared.generated.resources.lyrics_tab_style
import com.metrolist.shared.generated.resources.lyrics_tab_text
import com.metrolist.shared.generated.resources.lyrics_video_choose
import com.metrolist.shared.generated.resources.lyrics_video_no_audio
import com.metrolist.shared.generated.resources.lyrics_video_preparing
import com.metrolist.shared.generated.resources.lyrics_video_save_gallery
import com.metrolist.shared.generated.resources.lyrics_video_saved
import com.metrolist.shared.generated.resources.lyrics_video_share
import com.metrolist.shared.generated.resources.lyrics_video_start
import com.metrolist.shared.generated.resources.lyrics_video_start_earlier
import com.metrolist.shared.generated.resources.lyrics_video_start_later
import com.metrolist.shared.generated.resources.lyrics_video_start_value
import com.metrolist.shared.generated.resources.lyrics_video_stop
import com.metrolist.shared.generated.resources.none
import com.metrolist.shared.generated.resources.nunito_poster_bold
import com.metrolist.shared.generated.resources.nunito_poster_extrabold
import com.metrolist.shared.generated.resources.player_background_style
import com.metrolist.shared.generated.resources.plus_jakarta_poster_bold
import com.metrolist.shared.generated.resources.poppins_poster_bold
import com.metrolist.shared.generated.resources.preview
import com.metrolist.shared.generated.resources.settings_solid
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.share_as_text
import com.metrolist.shared.generated.resources.simple_style
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.Dialog
import com.metrolist.shared.ui.components.LazyListScrollbar
import com.metrolist.shared.ui.components.LiquidGlassChip
import com.metrolist.shared.ui.components.LiquidGlassCompactButton
import com.metrolist.shared.ui.components.LiquidGlassDropdownMenu
import com.metrolist.shared.ui.components.LiquidGlassIconButton
import com.metrolist.shared.ui.components.LiquidGlassSliderContainer
import com.metrolist.shared.ui.components.LiquidGlassTextButton
import com.metrolist.shared.ui.components.lyrics.words.LyricsAnimationStyle
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.retainPlaybackKeyFocus
import com.metrolist.shared.ui.theme.getGradientColors
import com.metrolist.shared.ui.utils.DragScrollableColumn
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.ui.utils.toImageBitmap
import com.metrolist.shared.utils.ShareUrls
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.TimeSource

@Composable
fun LyricsShareDialog(
    text: String,
    songId: String,
    title: String,
    artist: String,
    artworkUrl: String?,
    exportLabel: String,
    storyMode: Boolean = false,
    isLocal: Boolean = false,
    songDurationMs: Long? = null,
    clip: LyricsShareClip? = null,
    onExportVideo: (suspend (LyricsVideoRequest, LyricsVideoDestination) -> LyricsVideoOutcome)? = null,
    previewAudio: LyricsPreviewAudio? = null,
    onExport: suspend (ImageBitmap) -> Boolean,
    onShareText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var startShiftMs by remember(songId) { mutableStateOf(0L) }
    var silentNotice by remember { mutableStateOf(false) }
    var savedNotice by remember { mutableStateOf(false) }
    var videoChoice by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(LyricsShareTab.STYLE) }
    var mode by remember { mutableStateOf(LyricsShareMode.IMAGE) }
    val videoAvailable = clip != null && onExportVideo != null && clip.isTimed
    val videoMode = videoAvailable && mode == LyricsShareMode.VIDEO
    var requestedFormat by remember(songId) { mutableStateOf(if (storyMode) LyricsPosterFormat.STORY else LyricsPosterFormat.SQUARE) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableStateOf(0f) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val shareUrl = ShareUrls.song(songId).takeUnless { isLocal }
    val shareText = stringResource(Res.string.lyrics_share_text, text, title, artist, shareUrl.orEmpty())
    // Which of the selected lines go on the image: all of them (any can be hidden) or just one.
    val textLines = remember(text) { text.lines().filter { it.isNotBlank() } }
    var singleLine by remember(text) { mutableStateOf(false) }
    var singleIndex by remember(text) { mutableStateOf(0) }
    var hiddenLines by remember(text) { mutableStateOf(emptySet<Int>()) }
    val shownText =
        remember(text, textLines, singleLine, singleIndex, hiddenLines) {
            when {
                textLines.size <= 1 -> text
                singleLine -> textLines[singleIndex.coerceIn(0, textLines.lastIndex)]
                else -> textLines.filterIndexed { index, _ -> index !in hiddenLines }.ifEmpty { textLines }.joinToString("\n")
            }
        }
    val qweGlass = LocalPosterGlassMaterial.current
    var useQweGlass by remember { mutableStateOf(Settings.shared.posterQweGlass) }
    var glassMode by remember { mutableStateOf<PosterGlassMode?>(null) }
    LaunchedEffect(useQweGlass) { Settings.shared.posterQweGlass = useQweGlass }
    var wordAnimation by remember { mutableStateOf(LyricsAnimationStyle.fromString(Settings.shared.lyricsAnimationStyle)) }
    var style by remember {
        mutableStateOf(
            decodeLyricsImageStyle(
                Settings.shared.lyricsShareImageStyle,
                alignment =
                    when (Settings.shared.lyricsTextPosition) {
                        "LEFT" -> TextAlign.Left
                        "RIGHT" -> TextAlign.Right
                        else -> TextAlign.Center
                    },
            ),
        )
    }
    val latestStyle by rememberUpdatedState(style)
    DisposableEffect(Unit) { onDispose { Settings.shared.lyricsShareImageStyle = latestStyle.encodeForStorage() } }
    // Landscape only exists for the Focus style; the other styles are laid out for portrait and square canvases.
    val format =
        if (!videoMode && requestedFormat == LyricsPosterFormat.LANDSCAPE && style.posterStyle != LyricsPosterStyle.FOCUS) {
            LyricsPosterFormat.SQUARE
        } else {
            requestedFormat
        }
    val useStoryLayout = format.story
    val context = LocalPlatformContext.current
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var blurredArtwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var palette by remember { mutableStateOf(emptyList<Color>()) }
    var loadingArtwork by remember { mutableStateOf(artworkUrl != null) }
    var artworkFailed by remember { mutableStateOf(false) }
    val glassEnabled = Settings.shared.glassNavigation && Settings.shared.glassLyricsPoster
    val glassVariant = Settings.shared.glassStyle
    val glassStrength = Settings.shared.glassBlurStrength.coerceIn(0f, 100f)
    // The video always uses the media card, whichever poster style is picked for images.
    val renderPosterStyle = if (videoMode) LyricsPosterStyle.PLAYER else style.posterStyle
    val artworkBlurRadius =
        if (renderPosterStyle == LyricsPosterStyle.GLASS_CARD || renderPosterStyle == LyricsPosterStyle.PLAYER) {
            // The media card blurs the cover hard whatever the background; the glass card poster keeps the blur choice recognisable.
            if (style.background == LyricsImageBackground.BLUR && renderPosterStyle != LyricsPosterStyle.PLAYER) 4 else 12
        } else if (glassEnabled && style.background == LyricsImageBackground.GLASS) {
            (
                glassStrength / 100f *
                    when (glassVariant) {
                        "FROSTED" -> 9f
                        "CLEAR" -> 2f
                        else -> 6f
                    }
            ).roundToInt().coerceIn(0, 9)
        } else {
            6
        }
    LaunchedEffect(artworkUrl, artworkBlurRadius) {
        loadingArtwork = artworkUrl != null
        artworkFailed = false
        try {
            if (artworkUrl != null) {
                val result =
                    SingletonImageLoader.get(context).execute(
                        ImageRequest
                            .Builder(context)
                            .data(artworkUrl)
                            .size(1024)
                            .build(),
                    )
                val image = result.image?.toImageBitmap()
                if (image != null) {
                    val prepared = withContext(Dispatchers.Default) { prepareLyricsArtwork(image, artworkBlurRadius) }
                    artwork = image
                    palette = prepared.first
                    blurredArtwork = prepared.second
                } else {
                    artworkFailed = true
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            artworkFailed = true
        } finally {
            loadingArtwork = false
        }
    }
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val renderMutex = remember { Mutex() }
    val logo = painterResource(Res.drawable.logo)
    val appName = stringResource(Res.string.app_name)
    val direction = LocalLayoutDirection.current
    val posterBackground = palette.firstOrNull() ?: MaterialTheme.colorScheme.surface
    val effectiveBackground =
        if (Settings.shared.glassNavigation && !Settings.shared.glassLyricsPoster &&
            style.background == LyricsImageBackground.GLASS
        ) {
            LyricsImageBackground.SOLID
        } else {
            style.background
        }
    val posterText =
        lyricsPosterTextColor(
            renderPosterStyle,
            effectiveBackground == LyricsImageBackground.SOLID || artwork == null,
            posterBackground.luminance(),
        )
    val posterFont = lyricsPosterFontFamily(style.font)
    val renderStyle =
        style.copy(
            posterStyle = renderPosterStyle,
            fontFamilyOverride = posterFont,
            background = effectiveBackground,
            backgroundColor = posterBackground,
            textColor = posterText,
            secondaryColor = posterText.copy(alpha = 0.8f),
            glassEnabled = glassEnabled,
            glassStyle = glassVariant,
            glassTint = Settings.shared.glassTintStrength.coerceIn(0f, 100f) / 100f,
            songPositionMs = clip?.let { (it.startMs + startShiftMs).coerceAtLeast(0L) }.takeIf { songDurationMs != null },
            songDurationMs = songDurationMs,
            deviceLabel = appName,
            deviceIcon = logo,
            glow = currentLyricGlowStrength(),
            wordAnimation = wordAnimation,
            glassMaterial = qweGlass.takeIf { useQweGlass },
        )
    val storyBackgroundColor = MaterialTheme.colorScheme.surface
    val storyCardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val storyTextColor = MaterialTheme.colorScheme.onSurface
    val storySecondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
    // Invalidate immediately when any render input changes. Export is disabled until the
    // corresponding preview is ready, so it cannot silently use a newer style than shown.
    var bitmap by remember(
        shownText,
        title,
        artist,
        appName,
        renderStyle,
        artwork,
        blurredArtwork,
        palette,
        loadingArtwork,
        direction,
        format,
        storyBackgroundColor,
        storyCardColor,
        storyTextColor,
        storySecondaryColor,
        videoMode,
        startShiftMs,
    ) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(
        shownText,
        title,
        artist,
        appName,
        renderStyle,
        artwork,
        blurredArtwork,
        palette,
        loadingArtwork,
        direction,
        format,
        storyBackgroundColor,
        storyCardColor,
        storyTextColor,
        storySecondaryColor,
        shareUrl,
        videoMode,
        startShiftMs,
    ) {
        if (!loadingArtwork) {
            delay(80)
            failed = false
            try {
                bitmap =
                    withContext(Dispatchers.Default) {
                        renderMutex.withLock {
                            if (videoMode && clip != null) {
                                // A still from the video, just after the first line has settled.
                                return@withLock renderLyricsVideoFrame(
                                    clip,
                                    (startShiftMs + 900L).coerceAtLeast(0L),
                                    title,
                                    artist,
                                    artwork,
                                    blurredArtwork,
                                    palette,
                                    renderStyle.copy(songPositionMs = songDurationMs?.let { (clip.startMs + startShiftMs + 900L).coerceAtLeast(0L) }),
                                    measurer,
                                    direction,
                                    540,
                                    (540 * format.aspect).roundToInt(),
                                )
                            }
                            renderLyricsImage(
                                shownText,
                                title,
                                artist,
                                appName,
                                artwork,
                                blurredArtwork,
                                palette,
                                renderStyle,
                                measurer,
                                logo,
                                direction,
                                sizePx = 540,
                                story = useStoryLayout,
                                aspect = format.aspect,
                                storyBackgroundColor = storyBackgroundColor,
                                storyCardColor = storyCardColor,
                                storyTextColor = storyTextColor,
                                storySecondaryColor = storySecondaryColor,
                                shareUrl = null,
                            )
                        }
                    }
                glassMode = qweGlass?.lastMode()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
    }
    var previewing by remember { mutableStateOf(false) }
    var previewFrame by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(videoMode) { if (!videoMode) previewing = false }
    LaunchedEffect(previewing) {
        val clip = clip
        if (!previewing || clip == null) return@LaunchedEffect
        val total = (clip.durationMs - startShiftMs).coerceIn(3_000L, 30_000L)
        val width = 540
        val height = (width * format.aspect).roundToInt()
        try {
            val audible = previewAudio?.start((clip.startMs + startShiftMs).coerceAtLeast(0L)) ?: false
            silentNotice = previewAudio == null || !audible
            val mark = TimeSource.Monotonic.markNow()
            while (true) {
                val elapsed = mark.elapsedNow().inWholeMilliseconds
                if (elapsed >= total) break
                previewFrame =
                    withContext(Dispatchers.Default) {
                        renderMutex.withLock {
                            renderLyricsVideoFrame(
                                clip,
                                (elapsed + startShiftMs).coerceAtLeast(0L),
                                title,
                                artist,
                                artwork,
                                blurredArtwork,
                                palette,
                                renderStyle.copy(songPositionMs = songDurationMs?.let { (clip.startMs + startShiftMs + elapsed).coerceAtLeast(0L) }),
                                measurer,
                                direction,
                                width,
                                height,
                            )
                        }
                    }
            }
        } finally {
            previewAudio?.stop()
            previewing = false
            previewFrame = null
        }
    }
    val scrollState = rememberLazyListState()
    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = !busy, dismissOnClickOutside = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            run {
                Column(
                    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LiquidGlassIconButton(onClick = onDismiss, enabled = !busy) {
                            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                        }
                        Text(
                            stringResource(if (useStoryLayout) Res.string.lyrics_share_story_style else Res.string.customize_colors),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    if (videoAvailable) {
                        LyricsSegmented(
                            labels = LyricsShareMode.entries.map { stringResource(if (it == LyricsShareMode.IMAGE) Res.string.lyrics_mode_image else Res.string.lyrics_mode_video) },
                            selected = mode.ordinal,
                            enabled = !busy,
                            onSelect = { mode = LyricsShareMode.entries[it] },
                        )
                    }
                    // The preview stays in view while the options below scroll.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1.1f)
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(posterBackground.copy(alpha = 0.32f), MaterialTheme.colorScheme.surfaceContainerLow),
                                ),
                            ).padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .aspectRatio(1f / format.aspect)
                                .shadow(18.dp, RoundedCornerShape(18.dp))
                                .clip(RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            (previewFrame ?: bitmap)?.let { Image(it, stringResource(Res.string.preview), Modifier.fillMaxSize()) }
                            if (bitmap == null && !failed) ContainedLoadingIndicator()
                            if (videoMode) {
                                val glyphColor = MaterialTheme.colorScheme.onPrimary
                                val description = stringResource(if (previewing) Res.string.lyrics_preview_stop else Res.string.lyrics_preview_play)
                                // A small round button in the corner so the preview card stays fully visible.
                                FilledIconButton(
                                    enabled = bitmap != null && !busy,
                                    onClick = { previewing = !previewing },
                                    modifier =
                                        Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(10.dp)
                                            .size(40.dp)
                                            .semantics { contentDescription = description },
                                ) {
                                    Canvas(Modifier.size(16.dp)) {
                                        if (previewing) {
                                            drawRoundRect(glyphColor, cornerRadius = CornerRadius(2.dp.toPx()))
                                        } else {
                                            val triangle =
                                                Path().apply {
                                                    moveTo(size.width * 0.12f, 0f)
                                                    lineTo(size.width, size.height / 2f)
                                                    lineTo(size.width * 0.12f, size.height)
                                                    close()
                                                }
                                            drawPath(triangle, glyphColor)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                    val visibleTabs = LyricsShareTab.entries.filter { !videoMode || it != LyricsShareTab.STYLE }
                    LyricsSegmented(
                        labels =
                            visibleTabs.map {
                                stringResource(
                                    when (it) {
                                        LyricsShareTab.STYLE -> Res.string.lyrics_tab_style
                                        LyricsShareTab.BACKGROUND -> Res.string.lyrics_tab_background
                                        LyricsShareTab.TEXT -> Res.string.lyrics_tab_text
                                        LyricsShareTab.FORMAT -> Res.string.lyrics_tab_format
                                    },
                                )
                            },
                        selected = visibleTabs.indexOf(tab).coerceAtLeast(0),
                        enabled = true,
                        onSelect = { tab = visibleTabs[it] },
                    )
                    LaunchedEffect(videoMode) { if (videoMode && tab == LyricsShareTab.STYLE) tab = LyricsShareTab.BACKGROUND }
                    LaunchedEffect(tab) { scrollState.scrollToItem(0) }
                    Box(Modifier.weight(1f)) {
                        DragScrollableColumn(
                            state = scrollState,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize().padding(end = 16.dp),
                        ) {
                            if (artworkFailed) item { Text(stringResource(Res.string.lyrics_share_artwork_failed)) }
                            if (tab == LyricsShareTab.TEXT && !videoMode && textLines.size > 1) item {
                                LyricsSegmented(
                                    labels = listOf(stringResource(Res.string.lyrics_lines_all), stringResource(Res.string.lyrics_lines_single)),
                                    selected = if (singleLine) 1 else 0,
                                    enabled = !busy,
                                    onSelect = { singleLine = it == 1 },
                                )
                                Text(
                                    stringResource(if (singleLine) Res.string.lyrics_lines_pick_single else Res.string.lyrics_lines_pick_all),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                                textLines.forEachIndexed { index, line ->
                                    val checked = if (singleLine) index == singleIndex else index !in hiddenLines
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .selectable(
                                                    selected = checked,
                                                    enabled = !busy,
                                                    role = if (singleLine) Role.RadioButton else Role.Checkbox,
                                                    onClick = {
                                                        if (singleLine) {
                                                            singleIndex = index
                                                        } else if (index in hiddenLines) {
                                                            hiddenLines = hiddenLines - index
                                                        } else if (hiddenLines.size < textLines.size - 1) {
                                                            hiddenLines = hiddenLines + index
                                                        }
                                                    },
                                                ),
                                    ) {
                                        if (singleLine) {
                                            RadioButton(selected = checked, onClick = null, enabled = !busy)
                                        } else {
                                            Checkbox(checked = checked, onCheckedChange = null, enabled = !busy)
                                        }
                                        Text(
                                            line,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                        )
                                    }
                                }
                            }
                            if (tab == LyricsShareTab.TEXT && videoMode) item {
                                Text(stringResource(Res.string.lyrics_share_animation))
                                val animationScroll = rememberScrollState()
                                Row(
                                    Modifier.fillMaxWidth().carouselScroll(animationScroll).horizontalScroll(animationScroll),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LyricsAnimationStyle.entries.forEach { option ->
                                        LiquidGlassChip(
                                            selected = wordAnimation == option,
                                            enabled = !busy,
                                            onClick = { wordAnimation = option },
                                            label = {
                                                Text(
                                                    stringResource(
                                                        when (option) {
                                                            LyricsAnimationStyle.APPLE -> Res.string.apple_music_style
                                                            LyricsAnimationStyle.BRACCATO -> Res.string.braccato_style
                                                            LyricsAnimationStyle.EXPRESSIVE -> Res.string.expressive_style
                                                            LyricsAnimationStyle.SIMPLE -> Res.string.simple_style
                                                            LyricsAnimationStyle.NONE -> Res.string.none
                                                        },
                                                    ),
                                                    maxLines = 1,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                            if (tab == LyricsShareTab.TEXT) item {
                                Text(stringResource(Res.string.lyrics_share_text_size, (style.textScale * 100).roundToInt()))
                                val textScaleState = rememberSliderState(value = style.textScale, trackRange = 0.5f..2f)
                                textScaleState.value = style.textScale
                                LiquidGlassSliderContainer(modifier = Modifier.fillMaxWidth()) {
                                    Slider(
                                        modifier = Modifier.retainPlaybackKeyFocus(),
                                        state = textScaleState,
                                        onValueChange = { style = style.copy(textScale = it) },
                                        enabled = !busy,
                                    )
                                }
                                Text(stringResource(Res.string.lyrics_share_content_scale, (style.contentScale * 100).roundToInt()))
                                val contentScaleState = rememberSliderState(value = style.contentScale, trackRange = 0.6f..1.35f)
                                contentScaleState.value = style.contentScale
                                LiquidGlassSliderContainer(modifier = Modifier.fillMaxWidth()) {
                                    Slider(
                                        modifier = Modifier.retainPlaybackKeyFocus(),
                                        state = contentScaleState,
                                        onValueChange = { style = style.copy(contentScale = it) },
                                        enabled = !busy,
                                    )
                                }
                                LiquidGlassTextButton(
                                    enabled = !busy,
                                    onClick = { style = style.copy(textScale = 1f, contentScale = 1f) },
                                ) {
                                    Text(stringResource(Res.string.lyrics_share_auto_fit))
                                }
                            }
                            if (tab == LyricsShareTab.STYLE) item {
                                Text(stringResource(Res.string.lyrics_poster_style))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LiquidGlassChip(
                                        selected = style.posterStyle == LyricsPosterStyle.CLASSIC,
                                        enabled = !busy,
                                        onClick = { style = style.copy(posterStyle = LyricsPosterStyle.CLASSIC) },
                                        label = { Text(stringResource(Res.string.lyrics_poster_classic)) },
                                    )
                                    LiquidGlassChip(
                                        selected = style.posterStyle == LyricsPosterStyle.GLASS_CARD,
                                        enabled = !busy,
                                        onClick = {
                                            style =
                                                style.copy(
                                                    posterStyle = LyricsPosterStyle.GLASS_CARD,
                                                    alignment = TextAlign.Start,
                                                    textScale = 1f,
                                                    contentScale = 1f,
                                                    background =
                                                        if (artwork !=
                                                            null
                                                        ) {
                                                            LyricsImageBackground.BLUR
                                                        } else {
                                                            LyricsImageBackground.SOLID
                                                        },
                                                )
                                        },
                                        label = { Text(stringResource(Res.string.lyrics_poster_glass_card)) },
                                    )
                                    LiquidGlassChip(
                                        selected = style.posterStyle == LyricsPosterStyle.FOCUS,
                                        enabled = !busy,
                                        onClick = { style = style.copy(posterStyle = LyricsPosterStyle.FOCUS, textScale = 1f, contentScale = 1f) },
                                        label = { Text(stringResource(Res.string.lyrics_poster_focus)) },
                                    )
                                    LiquidGlassChip(
                                        selected = style.posterStyle == LyricsPosterStyle.PLAYER,
                                        enabled = !busy,
                                        onClick = {
                                            style =
                                                style.copy(
                                                    posterStyle = LyricsPosterStyle.PLAYER,
                                                    alignment = TextAlign.Start,
                                                    textScale = 1f,
                                                    contentScale = 1f,
                                                    background = if (artwork != null) LyricsImageBackground.BLUR else LyricsImageBackground.SOLID,
                                                )
                                        },
                                        label = { Text(stringResource(Res.string.lyrics_poster_player)) },
                                    )
                                }
                            }
                            if (tab == LyricsShareTab.BACKGROUND) run {
                                item {
                                    Text(stringResource(Res.string.player_background_style))
                                    val scrollState = rememberScrollState()
                                    Row(
                                        Modifier.fillMaxWidth().carouselScroll(scrollState).horizontalScroll(scrollState),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        LyricsImageBackground.entries
                                            .filter {
                                                style.posterStyle != LyricsPosterStyle.GLASS_CARD ||
                                                    it != LyricsImageBackground.GLASS
                                            }.forEach { background ->
                                                LiquidGlassChip(
                                                    selected = style.background == background,
                                                    enabled = !busy && (background == LyricsImageBackground.SOLID || artwork != null),
                                                    onClick = { style = style.copy(background = background) },
                                                    label = {
                                                        Text(
                                                            stringResource(
                                                                when (background) {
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
                                    if (style.background == LyricsImageBackground.GLASS) {
                                        PosterGlassStatus(qweGlass != null, useQweGlass, glassMode, !busy) { useQweGlass = it }
                                    }
                                    if (style.background == LyricsImageBackground.GRADIENT && artwork != null) {
                                        val coverGradient =
                                            PosterGradient(
                                                PosterGradientPattern.LINEAR,
                                                palette.firstOrNull()?.let(::getGradientColors)
                                                    ?: listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surface),
                                            )
                                        if (videoMode) {
                                            AnimatedGradientControls(style.customGradient ?: coverGradient, !busy) {
                                                style = style.copy(customGradient = it)
                                            }
                                        }
                                        PosterGradientEditor(style.customGradient ?: coverGradient, palette, !busy) {
                                            style = style.copy(customGradient = it)
                                        }
                                    }
                                }
                            }

                            if (tab == LyricsShareTab.FORMAT) item {
                                Text(stringResource(Res.string.lyrics_poster_format))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LyricsPosterFormat.entries.filter { it != LyricsPosterFormat.LANDSCAPE || videoMode || style.posterStyle == LyricsPosterStyle.FOCUS }.forEach { option ->
                                        val label =
                                            when (option) {
                                                LyricsPosterFormat.SQUARE -> Res.string.lyrics_share_square_image
                                                LyricsPosterFormat.PORTRAIT -> Res.string.lyrics_share_portrait_image
                                                LyricsPosterFormat.STORY -> Res.string.lyrics_share_story_image
                                                LyricsPosterFormat.LANDSCAPE -> Res.string.lyrics_share_landscape_image
                                            }
                                        LiquidGlassChip(selected = format == option, enabled = !busy, onClick = {
                                            requestedFormat = option
                                        }, label = { Text(stringResource(label), maxLines = 1) })
                                    }
                                }
                            }
                            if (tab == LyricsShareTab.TEXT) item {
                                Text(stringResource(Res.string.lyrics_poster_font))
                                var fontMenu by remember { mutableStateOf(false) }
                                Box {
                                    LiquidGlassTextButton(enabled = !busy, onClick = { fontMenu = true }) {
                                        Text(stringResource(lyricsPosterFontLabel(style.font)), maxLines = 1)
                                    }
                                    LiquidGlassDropdownMenu(expanded = fontMenu, onDismissRequest = { fontMenu = false }) {
                                        LyricsPosterFont.entries.forEach { font ->
                                            DropdownMenuItem(
                                                text = { Text(stringResource(lyricsPosterFontLabel(font)), fontFamily = lyricsPosterFontFamily(font)) },
                                                onClick = {
                                                    style = style.copy(font = font)
                                                    fontMenu = false
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            if (tab == LyricsShareTab.FORMAT && clip != null && onExportVideo != null && clip.isTimed) {
                                item {
                                    val startAt = (clip.startMs + startShiftMs).coerceAtLeast(0L)
                                    val seconds = startAt / 1000L
                                    val length = (clip.durationMs - startShiftMs).coerceIn(3_000L, 30_000L) / 1000L
                                    Text(stringResource(Res.string.lyrics_video_start))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            stringResource(
                                                Res.string.lyrics_video_start_value,
                                                "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
                                                length.toInt(),
                                            ),
                                            modifier = Modifier.weight(1f),
                                        )
                                        LiquidGlassCompactButton(
                                            enabled = !busy && startAt > 0L,
                                            onClick = { startShiftMs -= 500L },
                                        ) { Text(stringResource(Res.string.lyrics_video_start_earlier)) }
                                        LiquidGlassCompactButton(
                                            enabled = !busy && length > 3L,
                                            onClick = { startShiftMs += 500L },
                                        ) { Text(stringResource(Res.string.lyrics_video_start_later)) }
                                    }
                                }
                            }
                            if (tab == LyricsShareTab.TEXT) item {
                                Text(stringResource(Res.string.lyrics_poster_weight))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val currentWeight =
                                        style.weight
                                            ?: if (style.font == LyricsPosterFont.NUNITO_EXTRABOLD) LyricsPosterWeight.EXTRABOLD else LyricsPosterWeight.BOLD
                                    LyricsPosterWeight.entries.forEach { option ->
                                        val label =
                                            when (option) {
                                                LyricsPosterWeight.NORMAL -> Res.string.lyrics_poster_weight_normal
                                                LyricsPosterWeight.MEDIUM -> Res.string.lyrics_poster_weight_medium
                                                LyricsPosterWeight.BOLD -> Res.string.lyrics_poster_weight_bold
                                                LyricsPosterWeight.EXTRABOLD -> Res.string.lyrics_poster_weight_extrabold
                                            }
                                        LiquidGlassChip(selected = currentWeight == option, enabled = !busy, onClick = {
                                            style = style.copy(weight = option)
                                        }, label = { Text(stringResource(label), maxLines = 1) })
                                    }
                                }
                            }
                        }
                        LazyListScrollbar(scrollState, Modifier.align(Alignment.CenterEnd))
                    }
                    }
                    fun startVideo(destination: LyricsVideoDestination) {
                        val clip = clip ?: return
                        val exportVideo = onExportVideo ?: return
                        busy = true
                        videoChoice = false
                        savedNotice = false
                        failed = false
                        silentNotice = false
                        exportProgress = 0f
                        exportJob =
                            scope.launch {
                                try {
                                    val videoWidth = if (format == LyricsPosterFormat.LANDSCAPE) 1280 else 720
                                    // H.264 encoders want sizes that are multiples of 16.
                                    val videoHeight = (videoWidth * (if (useStoryLayout) 16f / 9f else format.aspect) / 16f).roundToInt() * 16
                                    val total = (clip.durationMs - startShiftMs).coerceIn(3_000L, 30_000L)
                                    val request =
                                        LyricsVideoRequest(
                                            videoWidth,
                                            videoHeight,
                                            total,
                                            24,
                                            (clip.startMs + startShiftMs).coerceAtLeast(0L),
                                        ) { timeMs ->
                                            exportProgress = (timeMs.toFloat() / total).coerceIn(0f, 1f) * 0.95f
                                            withContext(Dispatchers.Default) {
                                                renderMutex.withLock {
                                                    renderLyricsVideoFrame(
                                                        clip,
                                                        (timeMs + startShiftMs).coerceAtLeast(0L),
                                                        title,
                                                        artist,
                                                        artwork,
                                                        blurredArtwork,
                                                        palette,
                                                        renderStyle.copy(
                                                            songPositionMs =
                                                                songDurationMs?.let { (clip.startMs + startShiftMs + timeMs).coerceAtLeast(0L) },
                                                            flatFrame = true,
                                                        ),
                                                        measurer,
                                                        direction,
                                                        videoWidth,
                                                        videoHeight,
                                                    )
                                                }
                                            }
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
                    if (failed) Text(stringResource(Res.string.lyrics_share_failed), color = MaterialTheme.colorScheme.error)
                    if (savedNotice) Text(stringResource(Res.string.lyrics_video_saved))
                    if (silentNotice) Text(stringResource(Res.string.lyrics_video_no_audio))
                    if (busy && videoMode) {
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
                            LinearProgressIndicator(
                                progress = { exportProgress },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                            )
                        }
                    } else if (busy) {
                        LoadingIndicator(Modifier.size(24.dp))
                    } else if (videoChoice && videoMode) {
                        Text(stringResource(Res.string.lyrics_video_choose), style = MaterialTheme.typography.titleSmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { startVideo(LyricsVideoDestination.GALLERY) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) { Text(stringResource(Res.string.lyrics_video_save_gallery), maxLines = 1) }
                            Button(
                                onClick = { startVideo(LyricsVideoDestination.SHARE) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) { Text(stringResource(Res.string.lyrics_video_share), maxLines = 1) }
                        }
                    } else {
                        Button(
                            enabled = bitmap != null,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(),
                            onClick = {
                                if (videoMode) {
                                    videoChoice = true
                                } else {
                                    busy = true
                                    failed = false
                                    scope.launch {
                                        try {
                                            val image =
                                                withContext(Dispatchers.Default) {
                                                    renderMutex.withLock {
                                                        renderLyricsImage(
                                                            shownText,
                                                            title,
                                                            artist,
                                                            appName,
                                                            artwork,
                                                            blurredArtwork,
                                                            palette,
                                                            renderStyle,
                                                            measurer,
                                                            logo,
                                                            direction,
                                                            story = useStoryLayout,
                                                            aspect = format.aspect,
                                                            storyBackgroundColor = storyBackgroundColor,
                                                            storyCardColor = storyCardColor,
                                                            storyTextColor = storyTextColor,
                                                            storySecondaryColor = storySecondaryColor,
                                                            shareUrl = null,
                                                        )
                                                    }
                                                }
                                            if (onExport(image)) onDismiss()
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (_: Exception) {
                                            failed = true
                                        } finally {
                                            busy = false
                                        }
                                    }
                                }
                            },
                        ) {
                            Text(
                                when {
                                    videoMode -> stringResource(Res.string.lyrics_share_as_video)
                                    storyMode && !useStoryLayout -> stringResource(Res.string.share)
                                    else -> exportLabel
                                },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
                            if (!videoMode) {
                                TextButton(onClick = {
                                    onShareText(shareText)
                                    onDismiss()
                                }) { Text(stringResource(Res.string.share_as_text)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsColorSwatches(
    label: String,
    colors: List<Color>,
    selected: Color,
    enabled: Boolean,
    onSelect: (Color) -> Unit,
) {
    Text(label, style = MaterialTheme.typography.titleSmall)
    val scrollState = rememberScrollState()
    Row(Modifier.fillMaxWidth().carouselScroll(scrollState).horizontalScroll(scrollState)) {
        colors.forEach { color ->
            val description = stringResource(Res.string.lyrics_share_color, label, color.toArgb().toUInt().toString(16))
            Box(
                Modifier
                    .size(56.dp)
                    .semantics { contentDescription = description }
                    .selectable(selected = color == selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(color) })
                    .padding(3.dp)
                    .background(color, RoundedCornerShape(8.dp))
                    .border(
                        2.dp,
                        if (color ==
                            selected
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        RoundedCornerShape(8.dp),
                    ),
            )
        }
    }
}

/** A pill-shaped segmented control like the one on iOS. */
@Composable
internal fun LyricsSegmented(
    labels: List<String>,
    selected: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(3.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val active = index == selected
            val fill by animateColorAsState(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
            val ink by animateColorAsState(if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(fill)
                    .selectable(selected = active, enabled = enabled, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = ink, style = MaterialTheme.typography.labelLarge, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

private enum class LyricsShareTab { STYLE, BACKGROUND, TEXT, FORMAT }

private fun lyricsPosterFontLabel(font: LyricsPosterFont): StringResource =
    when (font) {
        LyricsPosterFont.SANS -> Res.string.lyrics_poster_font_sans
        LyricsPosterFont.SERIF -> Res.string.lyrics_poster_font_serif
        LyricsPosterFont.MONO -> Res.string.lyrics_poster_font_mono
        LyricsPosterFont.HANDWRITING -> Res.string.lyrics_poster_font_handwriting
        LyricsPosterFont.NUNITO_BOLD -> Res.string.app_font_nunito_bold
        LyricsPosterFont.NUNITO_EXTRABOLD -> Res.string.app_font_nunito_extrabold
        LyricsPosterFont.PLUS_JAKARTA_BOLD -> Res.string.app_font_plus_jakarta_sans_bold
        LyricsPosterFont.POPPINS_BOLD -> Res.string.lyrics_poster_font_poppins
        LyricsPosterFont.FIRA_SANS_BOLD -> Res.string.lyrics_poster_font_fira_sans
        LyricsPosterFont.ARCHIVO_BLACK -> Res.string.lyrics_poster_font_archivo_black
        LyricsPosterFont.CRIMSON_BOLD -> Res.string.lyrics_poster_font_crimson_text
        LyricsPosterFont.COMIC_RELIEF_BOLD -> Res.string.lyrics_poster_font_comic_relief
    }

/** The bundled family of a poster font, or null for the platform's own families. */
@Composable
private fun lyricsPosterFontFamily(font: LyricsPosterFont): FontFamily? =
    when (font) {
        LyricsPosterFont.NUNITO_BOLD -> FontFamily(Font(Res.font.nunito_poster_bold, weight = FontWeight.Bold))
        LyricsPosterFont.NUNITO_EXTRABOLD -> FontFamily(Font(Res.font.nunito_poster_extrabold, weight = FontWeight.ExtraBold))
        LyricsPosterFont.PLUS_JAKARTA_BOLD -> FontFamily(Font(Res.font.plus_jakarta_poster_bold, weight = FontWeight.Bold))
        LyricsPosterFont.POPPINS_BOLD -> FontFamily(Font(Res.font.poppins_poster_bold, weight = FontWeight.Bold))
        LyricsPosterFont.FIRA_SANS_BOLD -> FontFamily(Font(Res.font.fira_sans_poster_bold, weight = FontWeight.Bold))
        LyricsPosterFont.ARCHIVO_BLACK -> FontFamily(Font(Res.font.archivo_black_poster, weight = FontWeight.Bold))
        LyricsPosterFont.CRIMSON_BOLD -> FontFamily(Font(Res.font.crimson_text_poster_bold, weight = FontWeight.Bold))
        LyricsPosterFont.COMIC_RELIEF_BOLD -> FontFamily(Font(Res.font.comic_relief_poster_bold, weight = FontWeight.Bold))
        else -> null
    }

private enum class LyricsShareMode { IMAGE, VIDEO }
