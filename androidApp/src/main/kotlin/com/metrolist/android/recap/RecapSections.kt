package com.metrolist.android.recap

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.recap_playlist_plays
import com.metrolist.shared.generated.resources.recap_px_afternoon
import com.metrolist.shared.generated.resources.recap_px_afternoon_desc
import com.metrolist.shared.generated.resources.recap_px_artists
import com.metrolist.shared.generated.resources.recap_px_back_to_app
import com.metrolist.shared.generated.resources.recap_px_big_day
import com.metrolist.shared.generated.resources.recap_px_closing_days
import com.metrolist.shared.generated.resources.recap_px_closing_month
import com.metrolist.shared.generated.resources.recap_px_closing_year
import com.metrolist.shared.generated.resources.recap_px_compared
import com.metrolist.shared.generated.resources.recap_px_daily_average
import com.metrolist.shared.generated.resources.recap_px_daylight
import com.metrolist.shared.generated.resources.recap_px_days
import com.metrolist.shared.generated.resources.recap_px_discovery
import com.metrolist.shared.generated.resources.recap_px_discovery_note
import com.metrolist.shared.generated.resources.recap_px_discovery_short
import com.metrolist.shared.generated.resources.recap_px_early
import com.metrolist.shared.generated.resources.recap_px_evening
import com.metrolist.shared.generated.resources.recap_px_evening_desc
import com.metrolist.shared.generated.resources.recap_px_explorer
import com.metrolist.shared.generated.resources.recap_px_explorer_desc
import com.metrolist.shared.generated.resources.recap_px_first_song
import com.metrolist.shared.generated.resources.recap_px_heatmap
import com.metrolist.shared.generated.resources.recap_px_hours_minutes
import com.metrolist.shared.generated.resources.recap_px_last_song
import com.metrolist.shared.generated.resources.recap_px_less
import com.metrolist.shared.generated.resources.recap_px_listening_time
import com.metrolist.shared.generated.resources.recap_px_loyalist
import com.metrolist.shared.generated.resources.recap_px_loyalist_desc
import com.metrolist.shared.generated.resources.recap_px_minutes_only
import com.metrolist.shared.generated.resources.recap_px_more
import com.metrolist.shared.generated.resources.recap_px_morning
import com.metrolist.shared.generated.resources.recap_px_morning_desc
import com.metrolist.shared.generated.resources.recap_px_night
import com.metrolist.shared.generated.resources.recap_px_night_desc
import com.metrolist.shared.generated.resources.recap_px_nocturnal
import com.metrolist.shared.generated.resources.recap_px_personality
import com.metrolist.shared.generated.resources.recap_px_personality_format
import com.metrolist.shared.generated.resources.recap_px_played
import com.metrolist.shared.generated.resources.recap_px_plays
import com.metrolist.shared.generated.resources.recap_px_scroll
import com.metrolist.shared.generated.resources.recap_px_share
import com.metrolist.shared.generated.resources.recap_px_songs
import com.metrolist.shared.generated.resources.recap_px_streak
import com.metrolist.shared.generated.resources.recap_px_sunset
import com.metrolist.shared.generated.resources.recap_px_time_of_day
import com.metrolist.shared.generated.resources.recap_px_top_artist
import com.metrolist.shared.generated.resources.recap_px_top_song
import com.metrolist.shared.generated.resources.recap_px_total_time
import com.metrolist.shared.generated.resources.recap_px_wanderer
import com.metrolist.shared.generated.resources.recap_px_wanderer_desc
import com.metrolist.shared.generated.resources.recap_px_your_days
import com.metrolist.shared.generated.resources.recap_px_your_month
import com.metrolist.shared.generated.resources.recap_px_your_year
import com.metrolist.shared.generated.resources.recap_story_title
import com.metrolist.shared.generated.resources.recap_thirty_filter
import com.metrolist.shared.generated.resources.recap_top_albums
import com.metrolist.shared.generated.resources.recap_top_artists
import com.metrolist.shared.generated.resources.recap_top_playlist
import com.metrolist.shared.generated.resources.story_plays
import com.metrolist.shared.generated.resources.story_repeat
import com.metrolist.shared.utils.highResolutionArtworkUrl
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private const val MINUTE_MS = 60_000L

@Composable
internal fun recapLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
internal fun recapDuration(ms: Long): String {
    val minutes = ms / MINUTE_MS
    return if (minutes >= 60) {
        stringResource(Res.string.recap_px_hours_minutes, (minutes / 60).toInt(), (minutes % 60).toInt())
    } else {
        stringResource(Res.string.recap_px_minutes_only, minutes.toInt())
    }
}

internal fun formatRecapDate(
    date: LocalDate,
    locale: Locale,
): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

private fun formatShortDate(
    date: LocalDate,
    locale: Locale,
): String = date.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale))

private fun monthLabel(
    year: Int,
    month: Int,
    locale: Locale,
): String = YearMonth.of(year, month).format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))

/** "2026", "November 2026" or the name of the rolling period. */
@Composable
internal fun recapPeriodLabel(report: RecapReport): String {
    val locale = recapLocale()
    return when (report.period) {
        RecapPeriod.YEAR -> report.startDate.year.toString()
        RecapPeriod.MONTH -> monthLabel(report.startDate.year, report.startDate.monthValue, locale)
        else -> stringResource(Res.string.recap_thirty_filter)
    }
}

@Composable
internal fun recapSubtitle(report: RecapReport): String =
    stringResource(
        when (report.period) {
            RecapPeriod.YEAR -> Res.string.recap_px_your_year
            RecapPeriod.MONTH -> Res.string.recap_px_your_month
            else -> Res.string.recap_px_your_days
        },
    ).uppercase(recapLocale())

@Composable
internal fun recapPersonalityTitle(report: RecapReport): String {
    val style =
        stringResource(
            when (report.style) {
                RecapStyle.EXPLORER -> Res.string.recap_px_explorer
                RecapStyle.LOYALIST -> Res.string.recap_px_loyalist
                RecapStyle.WANDERER -> Res.string.recap_px_wanderer
            },
        )
    val time: StringResource? =
        when (report.insights.peakDayPart) {
            RecapDayPart.MORNING -> Res.string.recap_px_early
            RecapDayPart.AFTERNOON -> Res.string.recap_px_daylight
            RecapDayPart.EVENING -> Res.string.recap_px_sunset
            RecapDayPart.NIGHT -> Res.string.recap_px_nocturnal
            null -> null
        }
    val title = if (time == null) style else stringResource(Res.string.recap_px_personality_format, stringResource(time), style)
    return title.uppercase(recapLocale())
}

@Composable
private fun dayPartName(part: RecapDayPart): String =
    stringResource(
        when (part) {
            RecapDayPart.MORNING -> Res.string.recap_px_morning
            RecapDayPart.AFTERNOON -> Res.string.recap_px_afternoon
            RecapDayPart.EVENING -> Res.string.recap_px_evening
            RecapDayPart.NIGHT -> Res.string.recap_px_night
        },
    )

@Composable
internal fun OpeningContent(
    report: RecapReport,
    entered: Boolean,
) {
    val locale = recapLocale()
    Text(
        stringResource(Res.string.recap_story_title, recapPeriodLabel(report)).uppercase(locale),
        style = RecapTitleStyle.copy(fontSize = 44.sp, lineHeight = 54.sp),
        textAlign = TextAlign.Center,
    )
    RecapLabel(recapSubtitle(report))
    RecapRule(width = if (entered) 120.dp else 0.dp)
    RecapLabel(stringResource(Res.string.recap_px_scroll).uppercase(locale) + "  ↓", Modifier.padding(top = 48.dp))
}

@Composable
internal fun TotalContent(
    report: RecapReport,
    entered: Boolean,
    motion: Boolean,
) {
    val locale = recapLocale()
    val data = report.data
    if (data.minutes > 0) {
        RecapCountUp(data.minutes, entered, motion, 64.sp) { recapDuration(it * MINUTE_MS) }
        RecapLabel(stringResource(Res.string.recap_px_total_time).uppercase(locale))
        val listeningDays = report.insights.days.values.count { it.playTimeMs > 0 }
        if (listeningDays > 1) {
            val average = recapDuration(data.minutes * MINUTE_MS / listeningDays)
            Text(stringResource(Res.string.recap_px_daily_average, average), style = RecapBodyStyle, textAlign = TextAlign.Center)
        }
    } else {
        // Imported history can carry plays without their length.
        RecapCountUp(data.playCount.toLong(), entered, motion, 64.sp) { it.toString() }
        RecapLabel(stringResource(Res.string.recap_px_plays).uppercase(locale))
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            data.songCount to Res.string.recap_px_songs,
            data.artistCount to Res.string.recap_px_artists,
            data.playCount to Res.string.recap_px_plays,
        ).forEach { (value, label) ->
            Column(
                Modifier.weight(1f).border(1.dp, RecapBorder, RecapShape).padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                RecapFitText(value.toString(), 20.sp)
                Text(stringResource(label).uppercase(locale), style = RecapLabelStyle.copy(fontSize = 10.sp), maxLines = 1)
            }
        }
    }
}

@Composable
internal fun StreakContent(
    streak: RecapStreak,
    entered: Boolean,
    motion: Boolean,
) {
    val locale = recapLocale()
    RecapLabel(stringResource(Res.string.recap_px_streak).uppercase(locale))
    RecapCountUp(streak.days.toLong(), entered, motion, 64.sp, color = RecapAccent) {
        pluralStringResource(Res.plurals.recap_px_days, it.toInt(), it.toInt()).uppercase(locale)
    }
    val range =
        if (streak.start == streak.end) {
            formatRecapDate(streak.start, locale)
        } else {
            "${formatShortDate(streak.start, locale)} – ${formatRecapDate(streak.end, locale)}"
        }
    Text(range, style = RecapBodyStyle, textAlign = TextAlign.Center)
}

@Composable
internal fun MomentsContent(
    first: RecapMoment,
    last: RecapMoment,
) {
    val locale = recapLocale()
    listOf(Res.string.recap_px_first_song to first, Res.string.recap_px_last_song to last).forEach { (label, moment) ->
        RecapCard {
            RecapLabel(stringResource(label).uppercase(locale), color = RecapAccent)
            SongRow(moment.song, formatRecapDate(moment.date, locale))
        }
    }
}

@Composable
private fun SongRow(
    song: HistoryStatGroup,
    detail: String?,
    modifier: Modifier = Modifier,
    rank: Int? = null,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (rank != null) Text(rank.toString(), style = RecapTitleStyle.copy(fontSize = 16.sp), modifier = Modifier.width(24.dp))
        RecapArtwork(song.thumbnailUrl, 56.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(song.title, style = RecapItemStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(song.artists, style = RecapBodyStyle.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, style = RecapLabelStyle.copy(fontSize = 11.sp), maxLines = 1)
        }
    }
}

@Composable
internal fun TopSongContent(report: RecapReport) {
    val locale = recapLocale()
    val songs = report.data.songs
    val top = songs.first()
    RecapLabel(stringResource(Res.string.recap_px_top_song).uppercase(locale))
    RecapFramedArtwork(top.thumbnailUrl?.let(::highResolutionArtworkUrl), 248.dp)
    Text(
        top.title,
        style = RecapItemStyle.copy(fontSize = 22.sp, lineHeight = 28.sp),
        textAlign = TextAlign.Center,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
    Text(top.artists, style = RecapBodyStyle, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(
        pluralStringResource(Res.plurals.recap_px_played, top.playCount, top.playCount).uppercase(locale),
        style = RecapTitleStyle.copy(fontSize = 18.sp),
        color = RecapAccent,
        textAlign = TextAlign.Center,
    )
    RecapWave(top.songId.hashCode())
    songs.drop(1).take(4).forEachIndexed { index, song ->
        SongRow(song, pluralStringResource(Res.plurals.recap_px_played, song.playCount, song.playCount), rank = index + 2)
    }
    // The song played most often can differ from the one listened to longest.
    val repeated = songs.maxByOrNull { it.playCount }
    if (repeated != null && repeated.songId != top.songId && repeated.playCount > 1) {
        RecapCard {
            RecapLabel(stringResource(Res.string.story_repeat).uppercase(locale), color = RecapAccent)
            SongRow(repeated, pluralStringResource(Res.plurals.recap_px_played, repeated.playCount, repeated.playCount))
        }
    }
}

@Composable
internal fun TopArtistsContent(report: RecapReport) {
    val locale = recapLocale()
    RecapLabel(stringResource(Res.string.recap_top_artists).uppercase(locale))
    report.data.artists.take(5).forEachIndexed { index, artist ->
        val plays = stringResource(Res.string.story_plays, artist.playCount)
        if (index == 0) {
            RecapCard(highlighted = true) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    RecapArtwork(artist.thumbnailUrl, 88.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("#1", style = RecapTitleStyle.copy(fontSize = 18.sp), color = RecapAccent)
                        Text(
                            artist.name,
                            style = RecapItemStyle.copy(fontSize = 20.sp, lineHeight = 26.sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(plays, style = RecapBodyStyle)
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().border(1.dp, RecapBorder, RecapShape).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${index + 1}", style = RecapTitleStyle.copy(fontSize = 16.sp), modifier = Modifier.width(24.dp))
                Text(artist.name, style = RecapItemStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(plays, style = RecapBodyStyle.copy(fontSize = 12.sp), maxLines = 1)
            }
        }
    }
}

/** Albums and playlists; the history keeps no genres, so these stand where genres would. */
@Composable
internal fun TopAlbumsContent(report: RecapReport) {
    val locale = recapLocale()
    val albums = report.data.albums.take(5)
    if (albums.isNotEmpty()) {
        RecapLabel(stringResource(Res.string.recap_top_albums).uppercase(locale))
        val totalMs = report.data.songs.sumOf { it.playTimeMs }
        val longest = albums.first().playTimeMs.coerceAtLeast(1)
        albums.forEach { album ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(album.name, style = RecapItemStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (totalMs > 0) {
                        val percent = (album.playTimeMs * 100 / totalMs).toInt()
                        Text("$percent%", style = RecapBodyStyle, color = RecapAccent)
                    }
                }
                RecapBlockBar(album.playTimeMs.toFloat() / longest)
            }
        }
    }
    report.data.playlists.firstOrNull()?.let { playlist ->
        RecapCard(Modifier.padding(top = 8.dp)) {
            RecapLabel(stringResource(Res.string.recap_top_playlist).uppercase(locale), color = RecapAccent)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                RecapArtwork(playlist.thumbnailUrl, 56.dp)
                Column(Modifier.weight(1f)) {
                    Text(playlist.name, style = RecapItemStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(Res.string.recap_playlist_plays, playlist.playCount), style = RecapBodyStyle.copy(fontSize = 12.sp))
                }
            }
        }
    }
}

@Composable
internal fun TimeOfDayContent(report: RecapReport) {
    val locale = recapLocale()
    val parts = report.insights.dayParts
    val total = parts.values.sum().coerceAtLeast(1)
    val peak = report.insights.peakDayPart
    RecapLabel(stringResource(Res.string.recap_px_time_of_day).uppercase(locale))
    if (peak != null) {
        RecapFitText(dayPartName(peak).uppercase(locale), 44.sp, color = RecapAccent)
    }
    RecapDayPart.entries.forEach { part ->
        val count = parts.getValue(part)
        val color = if (part == peak) RecapAccent else RecapTextSecondary
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(dayPartName(part), style = RecapItemStyle, color = if (part == peak) RecapAccent else RecapTextPrimary)
                Text("${count * 100 / total}%", style = RecapBodyStyle, color = color)
            }
            RecapBlockBar(count.toFloat() / total, color = color)
        }
    }
    val hours = report.insights.hours
    val busiest = hours.maxOrNull()?.coerceAtLeast(1) ?: 1
    Canvas(Modifier.fillMaxWidth().height(72.dp).padding(top = 8.dp)) {
        val gap = 2.dp.toPx()
        val width = (size.width - gap * (hours.size - 1)) / hours.size
        hours.forEachIndexed { hour, count ->
            val height = (size.height * count / busiest).coerceAtLeast(2.dp.toPx())
            drawRect(
                if (RecapDayPart.of(hour) == peak) RecapAccent else RecapBorder,
                Offset(hour * (width + gap), size.height - height),
                Size(width, height),
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("00", "06", "12", "18", "23").forEach { Text(it, style = RecapLabelStyle.copy(fontSize = 10.sp)) }
    }
}

@Composable
internal fun DiscoveryContent(
    report: RecapReport,
    percent: Int,
    entered: Boolean,
    motion: Boolean,
) {
    val locale = recapLocale()
    RecapCountUp(percent.toLong(), entered, motion, 80.sp, color = RecapAccent) { "$it%" }
    RecapLabel(stringResource(Res.string.recap_px_discovery).uppercase(locale))
    RecapBlockBar(percent / 100f)
    Text(
        stringResource(Res.string.recap_px_discovery_note, report.insights.discoveredCount, report.data.songCount),
        style = RecapBodyStyle,
        textAlign = TextAlign.Center,
    )
}

/** How bright a day's square is, from 0 for silence to 1 for the busiest day. */
private fun heat(
    days: Map<LocalDate, RecapDayActivity>,
): (LocalDate) -> Float {
    val longest = days.values.maxOfOrNull { it.playTimeMs } ?: 0L
    val most = days.values.maxOfOrNull { it.playCount } ?: 0
    return { date ->
        val day = days[date]
        when {
            day == null || most == 0 -> 0f
            longest > 0 -> (day.playTimeMs.toFloat() / longest).coerceIn(0.01f, 1f)
            else -> day.playCount.toFloat() / most
        }
    }
}

private fun heatColor(value: Float): Color =
    when {
        value <= 0f -> RecapSurface
        value <= 0.25f -> RecapAccent.copy(alpha = 0.3f)
        value <= 0.5f -> RecapAccent.copy(alpha = 0.55f)
        value <= 0.75f -> RecapAccent.copy(alpha = 0.8f)
        else -> RecapAccent
    }

@Composable
internal fun HeatmapContent(report: RecapReport) {
    val locale = recapLocale()
    val heatOf = remember(report.insights.days) { heat(report.insights.days) }
    RecapLabel(stringResource(Res.string.recap_px_heatmap).uppercase(locale))
    if (report.period == RecapPeriod.YEAR) {
        YearHeatmap(report, heatOf, locale)
    } else {
        CalendarHeatmap(report, heatOf, locale)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(Res.string.recap_px_less), style = RecapLabelStyle.copy(fontSize = 10.sp))
        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { Box(Modifier.size(10.dp).background(heatColor(it))) }
        Text(stringResource(Res.string.recap_px_more), style = RecapLabelStyle.copy(fontSize = 10.sp))
    }
}

/** One row of squares for each month, a square for each day. */
@Composable
private fun YearHeatmap(
    report: RecapReport,
    heatOf: (LocalDate) -> Float,
    locale: Locale,
) {
    val year = report.startDate.year
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Month.values().forEach { month ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    month.getDisplayName(TextStyle.SHORT, locale).uppercase(locale),
                    style = RecapLabelStyle.copy(fontSize = 9.sp, letterSpacing = 0.sp),
                    maxLines = 1,
                    modifier = Modifier.width(32.dp),
                )
                val length = YearMonth.of(year, month).lengthOfMonth()
                Canvas(Modifier.weight(1f).aspectRatio(31f)) {
                    val cell = size.width / 31
                    val block = cell - 1.5.dp.toPx()
                    repeat(length) { index ->
                        val date = LocalDate.of(year, month, index + 1)
                        if (date <= report.endDate) {
                            drawRect(heatColor(heatOf(date)), Offset(index * cell, (size.height - block) / 2f), Size(block, block))
                        }
                    }
                }
            }
        }
    }
}

/** A wall calendar of the weeks in a month or in the last 30 days. */
@Composable
private fun CalendarHeatmap(
    report: RecapReport,
    heatOf: (LocalDate) -> Float,
    locale: Locale,
) {
    val firstDayOfWeek = WeekFields.of(locale).firstDayOfWeek
    val leading = (report.startDate.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val dates = generateSequence(report.startDate) { it.plusDays(1) }.takeWhile { it <= report.endDate }.toList()
    val cells = List<LocalDate?>(leading) { null } + dates
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(7) { offset ->
                Text(
                    firstDayOfWeek.plus(offset.toLong()).getDisplayName(TextStyle.NARROW, locale),
                    style = RecapLabelStyle.copy(fontSize = 10.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(7) { index ->
                    val date = week.getOrNull(index)
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (date != null) {
                            val value = heatOf(date)
                            Box(Modifier.fillMaxSize().background(heatColor(value), RecapShape))
                            Text(
                                date.dayOfMonth.toString(),
                                style = RecapLabelStyle.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                                color = if (value > 0.5f) RecapBackground else RecapTextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BigDayContent(day: RecapBigDay) {
    val locale = recapLocale()
    RecapLabel(stringResource(Res.string.recap_px_big_day).uppercase(locale))
    RecapCard(highlighted = true) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            RecapFitText(formatRecapDate(day.date, locale).uppercase(locale), 26.sp)
            val total = if (day.playTimeMs > 0) recapDuration(day.playTimeMs) else stringResource(Res.string.story_plays, day.playCount)
            RecapFitText(total, 48.sp, Modifier.padding(vertical = 8.dp), color = RecapAccent)
        }
        day.topSongs.forEachIndexed { index, song -> SongRow(song, null, Modifier.padding(top = 4.dp), rank = index + 1) }
    }
}

@Composable
internal fun PersonalityContent(report: RecapReport) {
    val locale = recapLocale()
    RecapLabel(stringResource(Res.string.recap_px_personality).uppercase(locale))
    RecapPixelIcon(report.insights.peakDayPart)
    Text(
        recapPersonalityTitle(report),
        style = RecapTitleStyle.copy(fontSize = 34.sp, lineHeight = 42.sp),
        color = RecapAccent,
        textAlign = TextAlign.Center,
    )
    val styleLine =
        stringResource(
            when (report.style) {
                RecapStyle.EXPLORER -> Res.string.recap_px_explorer_desc
                RecapStyle.LOYALIST -> Res.string.recap_px_loyalist_desc
                RecapStyle.WANDERER -> Res.string.recap_px_wanderer_desc
            },
        )
    val timeLine =
        report.insights.peakDayPart?.let {
            stringResource(
                when (it) {
                    RecapDayPart.MORNING -> Res.string.recap_px_morning_desc
                    RecapDayPart.AFTERNOON -> Res.string.recap_px_afternoon_desc
                    RecapDayPart.EVENING -> Res.string.recap_px_evening_desc
                    RecapDayPart.NIGHT -> Res.string.recap_px_night_desc
                },
            )
        }
    Text(listOfNotNull(styleLine, timeLine).joinToString(" "), style = RecapBodyStyle, textAlign = TextAlign.Center)
}

@Composable
internal fun CompareContent(
    report: RecapReport,
    previous: RecapPrevious,
) {
    val locale = recapLocale()
    val before = previous.month?.let { monthLabel(previous.year, it, locale) } ?: previous.year.toString()
    RecapLabel(stringResource(Res.string.recap_px_compared, before).uppercase(locale))
    val now = recapPeriodLabel(report)
    CompareRow(null, now, before)
    CompareRow(
        stringResource(Res.string.recap_px_listening_time),
        recapDuration(report.data.minutes * MINUTE_MS),
        recapDuration(previous.minutes * MINUTE_MS),
    )
    CompareRow(stringResource(Res.string.recap_px_songs), report.data.songCount.toString(), previous.songCount.toString())
    CompareRow(
        stringResource(Res.string.recap_px_top_artist),
        report.data.artists
            .firstOrNull()
            ?.name
            .orEmpty(),
        previous.topArtist.orEmpty(),
    )
    val discovery = report.insights.discoveryPercent
    if (discovery != null && previous.discoveryPercent != null) {
        CompareRow(stringResource(Res.string.recap_px_discovery_short), "$discovery%", "${previous.discoveryPercent}%")
    }
}

/** A metric with this period on the left and the one before on the right; without a metric it is the heading. */
@Composable
private fun CompareRow(
    metric: String?,
    current: String,
    previous: String,
) {
    Column(
        Modifier.fillMaxWidth().border(1.dp, RecapBorder, RecapShape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (metric != null) Text(metric.uppercase(recapLocale()), style = RecapLabelStyle.copy(fontSize = 10.sp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                current,
                style = RecapItemStyle,
                color = RecapAccent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                previous,
                style = RecapItemStyle,
                color = RecapTextSecondary,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun ClosingContent(
    report: RecapReport,
    sharing: Boolean,
    onShare: () -> Unit,
    onBack: () -> Unit,
) {
    val locale = recapLocale()
    Text(
        stringResource(
            when (report.period) {
                RecapPeriod.YEAR -> Res.string.recap_px_closing_year
                RecapPeriod.MONTH -> Res.string.recap_px_closing_month
                else -> Res.string.recap_px_closing_days
            },
        ).uppercase(locale),
        style = RecapTitleStyle.copy(fontSize = 34.sp, lineHeight = 42.sp),
        textAlign = TextAlign.Center,
    )
    RecapRule(Modifier.padding(bottom = 16.dp))
    RecapButton(stringResource(Res.string.recap_px_share).uppercase(locale), onShare, enabled = !sharing)
    RecapButton(stringResource(Res.string.recap_px_back_to_app).uppercase(locale), onBack, primary = false)
}
