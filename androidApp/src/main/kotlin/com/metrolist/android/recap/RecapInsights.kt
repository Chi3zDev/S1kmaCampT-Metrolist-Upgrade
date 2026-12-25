package com.metrolist.android.recap

import com.metrolist.shared.db.HistoryPlay
import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.historyPlayedSongIds
import com.metrolist.shared.db.historyPlays
import com.metrolist.shared.db.mobileHistoryStatisticsSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

private const val TOP_DAY_SONGS = 3
private const val EXPLORER_DISCOVERY_PERCENT = 50
private const val LOYALIST_ARTIST_SHARE = 0.25f

enum class RecapDayPart {
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT,
    ;

    companion object {
        fun of(hour: Int): RecapDayPart =
            when (hour) {
                in 5..11 -> MORNING
                in 12..16 -> AFTERNOON
                in 17..20 -> EVENING
                else -> NIGHT
            }
    }
}

enum class RecapStyle { EXPLORER, LOYALIST, WANDERER }

data class RecapStreak(
    val days: Int,
    val start: LocalDate,
    val end: LocalDate,
)

/** The first or last song played in the period. */
data class RecapMoment(
    val song: HistoryStatGroup,
    val date: LocalDate,
)

data class RecapBigDay(
    val date: LocalDate,
    val playTimeMs: Long,
    val playCount: Int,
    val topSongs: List<HistoryStatGroup>,
)

/** What one day holds, for the heatmap and the busiest day. */
data class RecapDayActivity(
    val playTimeMs: Long,
    val playCount: Int,
)

data class RecapInsights(
    val streak: RecapStreak?,
    val first: RecapMoment?,
    val last: RecapMoment?,
    val days: Map<LocalDate, RecapDayActivity>,
    /** Play count for each hour of the day. */
    val hours: List<Int>,
    /** Null when there is no earlier history to compare with. */
    val discoveryPercent: Int?,
    val discoveredCount: Int,
    val bigDay: RecapBigDay?,
) {
    val dayParts: Map<RecapDayPart, Int>
        get() = RecapDayPart.entries.associateWith { part -> hours.indices.filter { RecapDayPart.of(it) == part }.sumOf { hours[it] } }

    val peakDayPart: RecapDayPart?
        get() = dayParts.entries.filter { it.value > 0 }.maxByOrNull { it.value }?.key
}

/** The same figures for the year or month before, shown side by side. */
data class RecapPrevious(
    val minutes: Long,
    val songCount: Int,
    val topArtist: String?,
    val discoveryPercent: Int?,
    val year: Int,
    val month: Int?,
)

/** Everything one recap shows. [startDate] to [endDate] is the part of the period that has happened. */
data class RecapReport(
    val period: RecapPeriod,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val data: RecapData,
    val insights: RecapInsights,
    val previous: RecapPrevious?,
) {
    val style: RecapStyle
        get() {
            val discovery = insights.discoveryPercent
            val top = data.artists.firstOrNull()
            val totalMs = data.songs.sumOf { it.playTimeMs }
            val share =
                when {
                    top == null -> 0f
                    totalMs > 0 -> top.playTimeMs.toFloat() / totalMs
                    else -> top.playCount.toFloat() / data.playCount.coerceAtLeast(1)
                }
            return when {
                discovery != null && discovery >= EXPLORER_DISCOVERY_PERCENT -> RecapStyle.EXPLORER
                share >= LOYALIST_ARTIST_SHARE -> RecapStyle.LOYALIST
                else -> RecapStyle.WANDERER
            }
        }
}

/** Share of [songIds] that are not in [heardBefore], or null when nothing was heard before. */
private fun discoveryPercent(
    songIds: Set<String>,
    heardBefore: Set<String>,
): Int? =
    if (songIds.isEmpty() || heardBefore.isEmpty()) {
        null
    } else {
        songIds.count { it !in heardBefore } * 100 / songIds.size
    }

fun recapInsights(
    plays: List<HistoryPlay>,
    songs: List<HistoryStatGroup>,
    heardBefore: Set<String>,
    zone: ZoneId,
): RecapInsights {
    val byId = songs.associateBy { it.songId }

    fun timeOf(play: HistoryPlay): LocalDateTime = Instant.ofEpochMilli(play.timestamp).atZone(zone).toLocalDateTime()

    val byDay = plays.groupBy { timeOf(it).toLocalDate() }
    val days = byDay.mapValues { (_, dayPlays) -> RecapDayActivity(dayPlays.sumOf { it.playTimeMs }, dayPlays.size) }

    // Imports that only know a date cannot say which song came first that day.
    val timed = plays.filter { it.hourKnown }.ifEmpty { plays }.filter { it.songId in byId }.sortedBy { it.timestamp }

    fun moment(play: HistoryPlay?): RecapMoment? = play?.let { RecapMoment(byId.getValue(it.songId), timeOf(it).toLocalDate()) }

    val hours = IntArray(24)
    plays.forEach { if (it.hourKnown) hours[timeOf(it).hour]++ }

    val bigDay =
        days.entries
            .maxWithOrNull(compareBy<Map.Entry<LocalDate, RecapDayActivity>> { it.value.playTimeMs }.thenBy { it.value.playCount })
            ?.let { (date, activity) ->
                val top =
                    byDay
                        .getValue(date)
                        .groupBy { it.songId }
                        .entries
                        .sortedWith(
                            compareByDescending<Map.Entry<String, List<HistoryPlay>>> { entry -> entry.value.sumOf { it.playTimeMs } }
                                .thenByDescending { it.value.size },
                        ).mapNotNull { byId[it.key] }
                        .take(TOP_DAY_SONGS)
                RecapBigDay(date, activity.playTimeMs, activity.playCount, top)
            }

    val songIds = plays.mapTo(HashSet()) { it.songId }
    val discovery = discoveryPercent(songIds, heardBefore)
    return RecapInsights(
        streak = longestRecapStreak(plays.filter { it.qualifies }.mapTo(HashSet()) { timeOf(it).toLocalDate() }),
        first = moment(timed.firstOrNull()),
        last = moment(timed.lastOrNull()),
        days = days,
        hours = hours.toList(),
        discoveryPercent = discovery,
        discoveredCount = if (discovery == null) 0 else songIds.count { it !in heardBefore },
        bigDay = bigDay,
    )
}

/** The longest run of consecutive days; the latest one wins a tie. */
internal fun longestRecapStreak(dates: Set<LocalDate>): RecapStreak? {
    var best: RecapStreak? = null
    var start: LocalDate? = null
    var previous: LocalDate? = null
    var length = 0
    dates.sorted().forEach { date ->
        if (previous?.plusDays(1) == date) {
            length++
        } else {
            start = date
            length = 1
        }
        previous = date
        if (length >= (best?.days ?: 0)) best = RecapStreak(length, start ?: date, date)
    }
    return best
}

suspend fun MusicDatabase.loadRecapReport(
    period: RecapPeriod,
    now: Instant,
    zone: ZoneId,
    month: YearMonth? = null,
    year: Int? = null,
): RecapReport {
    val data = loadRecap(period, now, zone, month, year)
    val (start, end) = recapRange(period, now, zone, month, year)

    suspend fun heardBefore(since: Long): Set<String> =
        if (since == Long.MIN_VALUE) emptySet() else historyPlayedSongIds(Long.MIN_VALUE, since - 1)

    val plays = historyPlays(start, end)
    val earlier = heardBefore(start)
    val insights = withContext(Dispatchers.Default) { recapInsights(plays, data.songs, earlier, zone) }

    val today = now.atZone(zone).toLocalDate()
    val previousYear = if (period == RecapPeriod.YEAR) (year ?: today.year) - 1 else null
    val previousMonth = if (period == RecapPeriod.MONTH) (month ?: YearMonth.from(today)).minusMonths(1) else null
    val previous =
        if (previousYear == null && previousMonth == null) {
            null
        } else {
            val (from, to) = recapRange(period, now, zone, previousMonth, previousYear)
            val before = recapData(mobileHistoryStatisticsSnapshot(from, to))
            if (before.songs.isEmpty()) {
                null
            } else {
                RecapPrevious(
                    minutes = before.minutes,
                    songCount = before.songCount,
                    topArtist = before.artists.firstOrNull()?.name,
                    discoveryPercent = discoveryPercent(before.songs.mapTo(HashSet()) { it.songId }, heardBefore(from)),
                    year = previousYear ?: previousMonth?.year ?: today.year,
                    month = previousMonth?.monthValue,
                )
            }
        }

    val endDate = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
    val startDate =
        if (start == Long.MIN_VALUE) insights.days.keys.minOrNull() ?: endDate else Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
    return RecapReport(period, startDate, endDate, data, insights, previous)
}
