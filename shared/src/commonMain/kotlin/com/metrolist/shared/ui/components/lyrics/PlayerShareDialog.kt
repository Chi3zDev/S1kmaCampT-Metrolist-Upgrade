/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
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
import com.metrolist.shared.generated.resources.player_background_style
import com.metrolist.shared.generated.resources.preview
import com.metrolist.shared.generated.resources.settings_solid
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.share_tab_background
import com.metrolist.shared.generated.resources.share_tab_card
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.LiquidGlassChip
import com.metrolist.shared.ui.components.LiquidGlassIconButton
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.getGradientColors
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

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
    val scope = rememberCoroutineScope()
    val context = LocalPlatformContext.current
    // Glass blurs the cover hard; the blur choice keeps it recognisable.
    val blurRadius = if (background == LyricsImageBackground.BLUR) 4 else 12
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
        )
    val coverGradient =
        PosterGradient(
            PosterGradientPattern.LINEAR,
            palette.firstOrNull()?.let(::getGradientColors) ?: listOf(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.surface),
        )

    suspend fun render(sizePx: Int) =
        withContext(Dispatchers.Default) {
            renderMutex.withLock {
                renderPlayerLyricsPoster("", title, artist, artwork, blurredArtwork, palette, style, measurer, direction, sizePx, 16f / 9f, square = false)
            }
        }
    LaunchedEffect(style, artwork, blurredArtwork, palette, loadingArtwork, direction, title, artist) {
        if (!loadingArtwork) {
            // The last picture stays up while the next one is drawn, so dragging the card does not flicker.
            delay(30)
            failed = false
            try {
                bitmap = render(540)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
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
                                detectTransformGestures { _, pan, zoom, rotation ->
                                    if (busy || previewSize.width == 0 || previewSize.height == 0) return@detectTransformGestures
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
                        bitmap?.let { Image(it, stringResource(Res.string.preview), Modifier.fillMaxSize()) }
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
                        labels = listOf(stringResource(Res.string.share_tab_background), stringResource(Res.string.share_tab_card)),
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
                            PosterGradientEditor(customGradient ?: coverGradient, palette, !busy) { customGradient = it }
                        }
                    } else {
                        PosterCardControls(cardTransform, !busy) { cardTransform = it }
                    }
                }
                if (failed) Text(stringResource(Res.string.lyrics_share_failed), color = MaterialTheme.colorScheme.error)
                Button(
                    enabled = bitmap != null && !busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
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
                ) { Text(stringResource(Res.string.share), style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}
