package com.metrolist.android.recap

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.utils.shareImage
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.recap_empty
import com.metrolist.shared.generated.resources.recap_error
import com.metrolist.shared.generated.resources.recap_month_filter
import com.metrolist.shared.generated.resources.recap_story_title
import com.metrolist.shared.generated.resources.recap_thirty_filter
import com.metrolist.shared.generated.resources.recap_title
import com.metrolist.shared.generated.resources.recap_year_filter
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.statistics_share_failed
import com.metrolist.shared.generated.resources.story_change_period
import com.metrolist.shared.generated.resources.story_next_month
import com.metrolist.shared.generated.resources.story_previous_month
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.LocalPlayerEffectsAllowed
import com.metrolist.shared.ui.PolishMotion
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.LiquidGlassIconButton
import com.metrolist.shared.ui.components.LiquidGlassSurface
import com.metrolist.shared.ui.components.LiquidGlassTextButton
import com.metrolist.shared.ui.components.appPageBackground
import com.metrolist.shared.ui.components.glassCardBorder
import com.metrolist.shared.ui.components.liquidGlassBackdropReady
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.LocalContentObscured
import com.metrolist.shared.ui.navigation.LocalRootContentActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import java.time.Instant
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val SHARE_WIDTH = 1080

@Composable
fun RecapScreen(
    onBack: () -> Unit,
    initialPeriod: String? = null,
    initialValue: String? = null,
) {
    val database: MusicDatabase = koinInject()
    val auto = remember(initialPeriod, initialValue) { parseAutoRecap(initialPeriod, initialValue) }
    var period by remember {
        mutableStateOf(if (auto?.kind == AutoRecapKind.MONTH) RecapPeriod.MONTH else RecapPeriod.YEAR)
    }
    var data by remember { mutableStateOf<RecapData?>(null) }
    var failed by remember { mutableStateOf(false) }
    var showPeriods by remember { mutableStateOf(false) }
    var month by remember { mutableStateOf(auto?.let { found -> found.month?.let { YearMonth.of(found.year, it) } } ?: YearMonth.now()) }
    var year by remember { mutableIntStateOf(auto?.year ?: Year.now().value) }
    LaunchedEffect(auto) { auto?.let(::markAutoRecapSeen) }
    LaunchedEffect(database, period, month, year) {
        data = null
        failed = false
        try {
            data =
                database.loadRecap(
                    period,
                    Instant.now(),
                    ZoneId.systemDefault(),
                    month.takeIf { period == RecapPeriod.MONTH },
                    year.takeIf { period == RecapPeriod.YEAR },
                )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            failed = true
        }
    }
    if (showPeriods) {
        AlertDialog(
            onDismissRequest = { showPeriods = false },
            title = { Text(stringResource(Res.string.recap_title)) },
            text = {
                Column {
                    listOf(RecapPeriod.YEAR, RecapPeriod.MONTH, RecapPeriod.LAST_30_DAYS).forEach { choice ->
                        val label =
                            when (choice) {
                                RecapPeriod.YEAR -> Res.string.recap_year_filter
                                RecapPeriod.MONTH -> Res.string.recap_month_filter
                                else -> Res.string.recap_thirty_filter
                            }
                        LiquidGlassTextButton(onClick = {
                            period = choice
                            if (choice == RecapPeriod.YEAR) year = Year.now().value
                            if (choice == RecapPeriod.MONTH) month = YearMonth.now()
                            showPeriods = false
                        }) { Text(stringResource(label)) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            month = month.minusMonths(1)
                            period = RecapPeriod.MONTH
                        }) {
                            Icon(
                                imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.story_previous_month),
                            )
                        }
                        Text(
                            text = month.format(DateTimeFormatter.ofPattern("MMM yyyy")),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(onClick = {
                            month = month.plusMonths(1)
                            period = RecapPeriod.MONTH
                        }, enabled = month < YearMonth.now()) {
                            Icon(
                                imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = stringResource(Res.string.story_next_month),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
        )
    }
    Box(Modifier.fillMaxSize().background(appPageBackground(MaterialTheme.colorScheme.surface)), contentAlignment = Alignment.Center) {
        val recap = data
        when {
            failed -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(Res.string.recap_error))
                    LiquidGlassTextButton(onClick = onBack) { Text(stringResource(Res.string.back)) }
                }
            }

            recap == null -> {
                CircularProgressIndicator()
            }

            recap.songs.isEmpty() -> {
                Column {
                    Text(stringResource(Res.string.recap_empty))
                    LiquidGlassTextButton(onClick = { showPeriods = true }) { Text(stringResource(Res.string.recap_title)) }
                    LiquidGlassTextButton(onClick = onBack) { Text(stringResource(Res.string.back)) }
                }
            }

            else -> {
                val locale = LocalConfiguration.current.locales[0]
                val periodLabel =
                    when (period) {
                        RecapPeriod.YEAR -> year.toString()
                        RecapPeriod.MONTH -> month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
                        else -> stringResource(Res.string.recap_thirty_filter)
                    }
                RecapStory(recap, stringResource(Res.string.recap_story_title, periodLabel), onBack, { showPeriods = true }, showPeriods)
            }
        }
    }
}

@Composable
private fun RecapStory(
    data: RecapData,
    periodTitle: String,
    onBack: () -> Unit,
    onPeriod: () -> Unit,
    paused: Boolean,
) {
    val pages =
        buildList {
            add(PAGE_INTRO)
            add(PAGE_MINUTES)
            if (data.artists.isNotEmpty()) add(PAGE_ARTISTS)
            add(PAGE_SONGS)
            if (data.songs.any { it.playCount > 1 }) add(PAGE_REPEAT)
            if (data.albums.isNotEmpty()) add(PAGE_ALBUMS)
            if (data.playlists.isNotEmpty()) add(PAGE_PLAYLIST)
            if (data.peakDay != null) add(PAGE_DAY)
            if (data.favoriteHour != null) add(PAGE_HOUR)
            add(PAGE_SUMMARY)
        }
    var page by remember(data) { mutableIntStateOf(0) }
    var progress by remember(data, page) { mutableFloatStateOf(0f) }
    var pressed by remember { mutableStateOf(false) }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val visible = lifecycle == Lifecycle.State.RESUMED && LocalRootContentActive.current && !LocalContentObscured.current
    val motionScale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val motionEnabled = visible && motionScale > 0f && !Settings.shared.glassLightMode && LocalPlayerEffectsAllowed.current
    val database: MusicDatabase = koinInject()
    val connection = LocalPlayerConnection.current
    var previewAttempted by remember(data, connection) { mutableStateOf(false) }
    DisposableEffect(connection) {
        onDispose { connection?.finishRecapPreview() }
    }
    LaunchedEffect(visible) {
        if (!visible) connection?.finishRecapPreview()
    }
    LaunchedEffect(page, visible, paused, data, connection) {
        if (visible && !paused && pages[page] == PAGE_SONGS && !previewAttempted && connection != null) {
            previewAttempted = true
            try {
                val topSong = withContext(Dispatchers.IO) { database.dao().getSongById(data.songs.first().songId)?.toSongItem() }
                if (topSong != null) connection.beginRecapPreview(topSong)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Recap is still usable if the song is missing or cannot be loaded.
            }
        }
    }
    LaunchedEffect(page, pressed, paused, visible) {
        while (recapTimerRunning(visible, pressed, paused) && progress < 1f) {
            delay(50)
            progress = (progress + 1f / 120f).coerceAtMost(1f)
        }
        if (recapTimerRunning(visible, pressed, paused) && progress >= 1f && page < pages.lastIndex) page++
    }
    val glassReady = liquidGlassBackdropReady()
    val palette = recapPalette(pages[page])
    val top by animateColorAsState(palette.top, tween(if (motionEnabled) 600 else 0), label = "recapTop")
    val bottom by animateColorAsState(palette.bottom, tween(if (motionEnabled) 600 else 0), label = "recapBottom")
    val accent by animateColorAsState(palette.accent, tween(if (motionEnabled) 600 else 0), label = "recapAccent")
    val graphicsLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val shareLabel = stringResource(Res.string.share)
    val shareError = stringResource(Res.string.statistics_share_failed)
    var sharing by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(page) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressed = false
                        }
                    },
                    onTap = { offset: Offset ->
                        page = if (offset.x < size.width / 2) (page - 1).coerceAtLeast(0) else (page + 1).coerceAtMost(pages.lastIndex)
                        progress = 0f
                    },
                )
            }.pointerInput(Unit) {
                var drag = 0f
                detectVerticalDragGestures(
                    onDragStart = { drag = 0f },
                    onVerticalDrag = { change, amount ->
                        drag += amount
                        change.consume()
                    },
                    onDragCancel = { drag = 0f },
                    onDragEnd = {
                        if (drag > 100.dp.toPx()) onBack()
                        drag = 0f
                    },
                )
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    graphicsLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(graphicsLayer)
                }.background(Brush.verticalGradient(listOf(top, bottom))),
        ) {
            RecapBackdrop(pages[page], bottom, accent, top, motionEnabled)
            AnimatedContent(
                targetState = page,
                modifier = Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 88.dp, bottom = 24.dp),
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    val duration = if (motionEnabled) PolishMotion.durationMillis else 0
                    val direction = if (targetState >= initialState) 1 else -1
                    val entrance =
                        when (targetState % 3) {
                            0 -> fadeIn(tween(duration)) + slideInHorizontally(tween(duration)) { direction * it / 7 }
                            1 -> fadeIn(tween(duration)) + slideInVertically(tween(duration)) { it / 10 }
                            else -> fadeIn(tween(duration)) + scaleIn(tween(duration), initialScale = if (motionEnabled) .96f else 1f)
                        }
                    entrance.togetherWith(fadeOut(tween(duration)) + slideOutHorizontally(tween(duration)) { -direction * it / 12 })
                },
                label = "recapSlide",
            ) { slideIndex ->
                val slide = pages[slideIndex]
                val pageAccent = recapPalette(slide).accent
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (slide) {
                            PAGE_INTRO -> RecapIntroPage(data, periodTitle, pageAccent, motionEnabled)
                            PAGE_MINUTES -> RecapMinutesPage(data, pageAccent, motionEnabled)
                            PAGE_ARTISTS -> RecapArtistsPage(data, pageAccent, motionEnabled)
                            PAGE_SONGS -> RecapSongsPage(data, pageAccent, motionEnabled)
                            PAGE_REPEAT -> RecapRepeatPage(data, pageAccent, motionEnabled)
                            PAGE_ALBUMS -> RecapAlbumsPage(data, pageAccent, motionEnabled)
                            PAGE_PLAYLIST -> RecapPlaylistPage(data, pageAccent, motionEnabled)
                            PAGE_DAY -> {
                                data.peakDay?.let { bucket ->
                                    RecapDayPage(LocalDate.parse(bucket.bucket), bucket.playCount, pageAccent, motionEnabled)
                                }
                            }

                            PAGE_HOUR -> {
                                data.favoriteHour?.let { bucket ->
                                    RecapHourPage(bucket.bucket.toInt(), bucket.playCount, pageAccent, motionEnabled)
                                }
                            }

                            else -> RecapSummaryPage(data, periodTitle, pageAccent, motionEnabled)
                        }
                    }
                }
            }
        }
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                pages.forEachIndexed { index, _ ->
                    Box(
                        Modifier
                            .weight(
                                1f,
                            ).height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = .25f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(
                                    if (index <
                                        page
                                    ) {
                                        1f
                                    } else if (index == page) {
                                        progress
                                    } else {
                                        0f
                                    },
                                ).height(4.dp)
                                .background(Color.White),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                LiquidGlassIconButton(onClick = onBack) {
                    Icon(
                        MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                        stringResource(Res.string.back),
                        tint = Color.White,
                    )
                }
                LiquidGlassSurface(radius = 24.dp) {
                    TextButton(
                        onClick = onPeriod,
                        colors =
                            if (glassReady) {
                                ButtonDefaults.textButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.12f),
                                    contentColor = Color.White,
                                )
                            } else {
                                ButtonDefaults.textButtonColors(contentColor = Color.White)
                            },
                        border = if (glassReady) glassCardBorder() else null,
                    ) { Text(stringResource(Res.string.story_change_period)) }
                }
                LiquidGlassIconButton(onClick = {
                    sharing = true
                    pressed = true
                    scope.launch {
                        try {
                            val captured = graphicsLayer.toImageBitmap().asAndroidBitmap()
                            // Keep the screen's own proportions; forcing 9:16 squashed every tall phone screen.
                            val shareHeight = (SHARE_WIDTH.toLong() * captured.height / captured.width).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createScaledBitmap(captured, SHARE_WIDTH, shareHeight, true).asImageBitmap()
                            shareImage(context, bitmap, shareLabel)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            Toast.makeText(context, shareError, Toast.LENGTH_SHORT).show()
                        } finally {
                            sharing = false
                            pressed = false
                        }
                    }
                }, enabled = !sharing) {
                    Icon(
                        MetrolistIcons.Outlined.Share,
                        shareLabel,
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecapBackdrop(
    slide: Int,
    base: Color,
    primary: Color,
    accent: Color,
    animate: Boolean,
) {
    val phaseState =
        if (animate) {
            val transition = rememberInfiniteTransition(label = "recapMesh")
            transition.animateFloat(
                0f,
                1f,
                infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Reverse),
                label = "recapMeshPhase",
            )
        } else {
            null
        }
    Canvas(Modifier.fillMaxSize()) {
        // Keep mesh animation updates in the draw phase instead of recomposing the screen.
        val phase = phaseState?.value ?: 0f
        val drift = (phase - .5f) * size.width * .12f
        val positions =
            when (slide % 3) {
                0 -> listOf(Offset(size.width * .85f + drift, size.height * .18f), Offset(size.width * .15f - drift, size.height * .78f))
                1 -> listOf(Offset(size.width * .15f - drift, size.height * .25f), Offset(size.width * .85f + drift, size.height * .68f))
                else -> listOf(Offset(size.width * .55f + drift, size.height * .10f), Offset(size.width * .35f - drift, size.height * .90f))
            }
        positions.forEachIndexed { i, center ->
            val color = if (i == 0) primary else accent
            val radius = size.width * if (i == 0) .75f else .60f
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .32f), base.copy(alpha = 0f)), center, radius), radius, center)
        }
    }
}
