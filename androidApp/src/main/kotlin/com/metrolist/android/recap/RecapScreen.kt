package com.metrolist.android.recap

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.utils.shareImage
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.recap_empty
import com.metrolist.shared.generated.resources.recap_error
import com.metrolist.shared.generated.resources.recap_month_filter
import com.metrolist.shared.generated.resources.recap_px_days
import com.metrolist.shared.generated.resources.recap_px_discovery_short
import com.metrolist.shared.generated.resources.recap_px_next_year
import com.metrolist.shared.generated.resources.recap_px_plays
import com.metrolist.shared.generated.resources.recap_px_previous_year
import com.metrolist.shared.generated.resources.recap_px_songs
import com.metrolist.shared.generated.resources.recap_px_streak
import com.metrolist.shared.generated.resources.recap_px_top_song
import com.metrolist.shared.generated.resources.recap_px_total_time
import com.metrolist.shared.generated.resources.recap_story_title
import com.metrolist.shared.generated.resources.recap_thirty_filter
import com.metrolist.shared.generated.resources.recap_title
import com.metrolist.shared.generated.resources.recap_top_artists
import com.metrolist.shared.generated.resources.recap_year_filter
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.statistics_share_failed
import com.metrolist.shared.generated.resources.story_change_period
import com.metrolist.shared.generated.resources.story_next_month
import com.metrolist.shared.generated.resources.story_previous_month
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.LocalPlayerEffectsAllowed
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.LiquidGlassTextButton
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.LocalContentObscured
import com.metrolist.shared.ui.navigation.LocalRootContentActive
import com.metrolist.shared.utils.highResolutionArtworkUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import java.time.Instant
import java.time.Year
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val SECTION_TOP_SONG = "top"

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
    var report by remember { mutableStateOf<RecapReport?>(null) }
    var failed by remember { mutableStateOf(false) }
    var showPeriods by remember { mutableStateOf(false) }
    var month by remember { mutableStateOf(auto?.let { found -> found.month?.let { YearMonth.of(found.year, it) } } ?: YearMonth.now()) }
    var year by remember { mutableIntStateOf(auto?.year ?: Year.now().value) }
    LaunchedEffect(auto) { auto?.let(::markAutoRecapSeen) }
    LaunchedEffect(database, period, month, year) {
        report = null
        failed = false
        try {
            report =
                database.loadRecapReport(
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
    LightSystemBarIcons()
    if (showPeriods) {
        PeriodDialog(
            year = year,
            month = month,
            onDismiss = { showPeriods = false },
            onThirtyDays = {
                period = RecapPeriod.LAST_30_DAYS
                showPeriods = false
            },
            onYear = {
                year = it
                period = RecapPeriod.YEAR
            },
            onMonth = {
                month = it
                period = RecapPeriod.MONTH
            },
        )
    }
    Box(Modifier.fillMaxSize().background(RecapBackground), contentAlignment = Alignment.Center) {
        val current = report
        when {
            failed -> RecapMessage(stringResource(Res.string.recap_error), null, onBack)
            current == null -> CircularProgressIndicator(color = RecapAccent)
            current.data.songs.isEmpty() -> RecapMessage(stringResource(Res.string.recap_empty), { showPeriods = true }, onBack)
            else -> RecapContent(current, onBack, { showPeriods = true }, showPeriods)
        }
    }
}

@Composable
private fun RecapMessage(
    message: String,
    onPeriod: (() -> Unit)?,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(message, style = RecapBodyStyle, textAlign = TextAlign.Center)
        if (onPeriod != null) RecapButton(stringResource(Res.string.story_change_period), onPeriod)
        RecapButton(stringResource(Res.string.back), onBack, primary = false)
    }
}

/** The recap is always dark, so the status and navigation bar icons must be light while it is open. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val status = controller?.isAppearanceLightStatusBars
        val navigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (status != null) controller.isAppearanceLightStatusBars = status
            if (navigation != null) controller.isAppearanceLightNavigationBars = navigation
        }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

@Composable
private fun PeriodDialog(
    year: Int,
    month: YearMonth,
    onDismiss: () -> Unit,
    onThirtyDays: () -> Unit,
    onYear: (Int) -> Unit,
    onMonth: (YearMonth) -> Unit,
) {
    val locale = recapLocale()
    val thisYear = Year.now().value
    val thisMonth = YearMonth.now()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.recap_title)) },
        text = {
            Column {
                LiquidGlassTextButton(onClick = {
                    onYear(thisYear)
                    onDismiss()
                }) { Text(stringResource(Res.string.recap_year_filter)) }
                PeriodStepper(
                    label = year.toString(),
                    previous = stringResource(Res.string.recap_px_previous_year),
                    next = stringResource(Res.string.recap_px_next_year),
                    nextEnabled = year < thisYear,
                    onPrevious = { onYear(year - 1) },
                    onNext = { onYear(year + 1) },
                )
                LiquidGlassTextButton(onClick = {
                    onMonth(thisMonth)
                    onDismiss()
                }) { Text(stringResource(Res.string.recap_month_filter)) }
                PeriodStepper(
                    label = month.format(DateTimeFormatter.ofPattern("MMM yyyy", locale)),
                    previous = stringResource(Res.string.story_previous_month),
                    next = stringResource(Res.string.story_next_month),
                    nextEnabled = month < thisMonth,
                    onPrevious = { onMonth(month.minusMonths(1)) },
                    onNext = { onMonth(month.plusMonths(1)) },
                )
                LiquidGlassTextButton(onClick = onThirtyDays) { Text(stringResource(Res.string.recap_thirty_filter)) }
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun PeriodStepper(
    label: String,
    previous: String,
    next: String,
    nextEnabled: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) { Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, previous) }
        Text(label, Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        IconButton(onClick = onNext, enabled = nextEnabled) { Icon(MetrolistIcons.AutoMirrored.Filled.ArrowForward, next) }
    }
}

@Composable
private fun recapShareCard(report: RecapReport): RecapShareCard {
    val locale = recapLocale()
    val data = report.data
    val top = data.songs.first()
    val streak = report.insights.streak
    val figures = mutableListOf<Pair<String, String>>()
    if (streak != null) {
        figures +=
            stringResource(Res.string.recap_px_streak).uppercase(locale) to
                pluralStringResource(Res.plurals.recap_px_days, streak.days, streak.days)
    }
    figures += stringResource(Res.string.recap_px_songs).uppercase(locale) to data.songCount.toString()
    report.insights.discoveryPercent?.let {
        figures += stringResource(Res.string.recap_px_discovery_short).uppercase(locale) to "$it%"
    }
    return RecapShareCard(
        title = stringResource(Res.string.recap_story_title, recapPeriodLabel(report)).uppercase(locale),
        subtitle = recapSubtitle(report),
        totalValue = if (data.minutes > 0) recapDuration(data.minutes * 60_000L) else data.playCount.toString(),
        totalLabel =
            stringResource(if (data.minutes > 0) Res.string.recap_px_total_time else Res.string.recap_px_plays).uppercase(locale),
        topSongLabel = stringResource(Res.string.recap_px_top_song).uppercase(locale),
        topSongTitle = top.title,
        topSongArtist = top.artists,
        topSongArtwork = top.thumbnailUrl?.let(::highResolutionArtworkUrl),
        artistsLabel = stringResource(Res.string.recap_top_artists).uppercase(locale),
        artists = data.artists.take(5).map { it.name },
        figures = figures,
        personality = recapPersonalityTitle(report),
        footer = stringResource(Res.string.app_name).uppercase(locale),
    )
}

@Composable
private fun RecapContent(
    report: RecapReport,
    onBack: () -> Unit,
    onPeriod: () -> Unit,
    paused: Boolean,
) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val visible = lifecycle == Lifecycle.State.RESUMED && LocalRootContentActive.current && !LocalContentObscured.current
    val scope = rememberCoroutineScope()
    val motionScale = scope.coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val motion = motionScale > 0f && !Settings.shared.glassLightMode && LocalPlayerEffectsAllowed.current
    val listState = remember(report) { LazyListState() }
    val seen = remember(report) { mutableStateMapOf<String, Boolean>() }
    val database: MusicDatabase = koinInject()
    val connection = LocalPlayerConnection.current
    var previewAttempted by remember(report, connection) { mutableStateOf(false) }
    DisposableEffect(connection) {
        onDispose { connection?.finishRecapPreview() }
    }
    LaunchedEffect(visible) {
        if (!visible) connection?.finishRecapPreview()
    }
    // The top song starts playing once its section is reached.
    val topSongSeen = seen[SECTION_TOP_SONG] == true
    LaunchedEffect(topSongSeen, visible, paused, report, connection) {
        if (topSongSeen && visible && !paused && !previewAttempted && connection != null) {
            previewAttempted = true
            try {
                val songId =
                    report.data.songs
                        .first()
                        .songId
                val topSong = withContext(Dispatchers.IO) { database.dao().getSongById(songId)?.toSongItem() }
                if (topSong != null) connection.beginRecapPreview(topSong)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Recap is still usable if the song is missing or cannot be loaded.
            }
        }
    }

    val context = LocalContext.current
    val card = recapShareCard(report)
    val shareLabel = stringResource(Res.string.share)
    val shareError = stringResource(Res.string.statistics_share_failed)
    var sharing by remember { mutableStateOf(false) }
    val share: () -> Unit = {
        if (!sharing) {
            sharing = true
            scope.launch {
                try {
                    shareImage(context, renderRecapShare(context, card), shareLabel)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Toast.makeText(context, shareError, Toast.LENGTH_SHORT).show()
                } finally {
                    sharing = false
                }
            }
        }
    }

    val insights = report.insights
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecapIconButton(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back), onBack)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                RecapButton(
                    stringResource(Res.string.story_change_period).uppercase(recapLocale()),
                    onPeriod,
                    primary = false,
                )
            }
            RecapIconButton(MetrolistIcons.Outlined.Share, shareLabel, share, enabled = !sharing)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
        ) {
            item(key = "opening") {
                RecapSection(
                    "opening",
                    listState,
                    seen,
                    motion,
                    Modifier.fillParentMaxHeight(),
                    Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) { OpeningContent(report, it) }
            }
            item(key = "total") {
                RecapSection("total", listState, seen, motion) { TotalContent(report, it, motion) }
            }
            insights.streak?.let { streak ->
                item(key = "streak") {
                    RecapSection("streak", listState, seen, motion) { StreakContent(streak, it, motion) }
                }
            }
            val first = insights.first
            val last = insights.last
            if (first != null && last != null) {
                item(key = "moments") {
                    RecapSection("moments", listState, seen, motion) { MomentsContent(first, last) }
                }
            }
            item(key = SECTION_TOP_SONG) {
                RecapSection(SECTION_TOP_SONG, listState, seen, motion) { TopSongContent(report) }
            }
            if (report.data.artists.isNotEmpty()) {
                item(key = "artists") {
                    RecapSection("artists", listState, seen, motion) { TopArtistsContent(report) }
                }
            }
            if (report.data.albums.isNotEmpty() || report.data.playlists.isNotEmpty()) {
                item(key = "albums") {
                    RecapSection("albums", listState, seen, motion) { TopAlbumsContent(report) }
                }
            }
            if (insights.peakDayPart != null) {
                item(key = "time") {
                    RecapSection("time", listState, seen, motion) { TimeOfDayContent(report) }
                }
            }
            insights.discoveryPercent?.let { percent ->
                item(key = "discovery") {
                    RecapSection("discovery", listState, seen, motion) { DiscoveryContent(report, percent, it, motion) }
                }
            }
            item(key = "heatmap") {
                RecapSection("heatmap", listState, seen, motion) { HeatmapContent(report) }
            }
            insights.bigDay?.let { day ->
                item(key = "bigDay") {
                    RecapSection("bigDay", listState, seen, motion) { BigDayContent(day) }
                }
            }
            item(key = "personality") {
                RecapSection("personality", listState, seen, motion) { PersonalityContent(report) }
            }
            report.previous?.let { previous ->
                item(key = "compare") {
                    RecapSection("compare", listState, seen, motion) { CompareContent(report, previous) }
                }
            }
            item(key = "closing") {
                RecapSection("closing", listState, seen, motion) { ClosingContent(report, sharing, share, onBack) }
            }
        }
    }
}
