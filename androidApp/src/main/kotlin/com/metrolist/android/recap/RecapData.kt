package com.metrolist.android.recap

import com.metrolist.shared.db.HistoryAlbumStatistic
import com.metrolist.shared.db.HistoryArtistStatistic
import com.metrolist.shared.db.HistoryBucket
import com.metrolist.shared.db.HistoryStatGroup
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.mobileHistoryStatisticsSnapshot
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class RecapPeriod { YEAR, LAST_30_DAYS, MONTH, ALL }

data class RecapData(
    val minutes: Long,
    val songCount: Int,
    val artistCount: Int,
    val songs: List<HistoryStatGroup>,
    val artists: List<HistoryArtistStatistic>,
    val albums: List<HistoryAlbumStatistic>,
    val playCount: Int = 0,
    val peakDay: HistoryBucket? = null,
    val favoriteHour: HistoryBucket? = null,
    val playlists: List<RecapPlaylist> = emptyList(),
)

data class RecapPlaylist(
    val id: String,
    val name: String,
    val thumbnailUrl: String?,
    val playCount: Int,
)

fun recapRange(
    period: RecapPeriod,
    now: Instant,
    zone: ZoneId,
    month: YearMonth? = null,
    year: Int? = null,
): Pair<Long, Long> {
    val today = now.atZone(zone).toLocalDate()
    val start =
        when (period) {
            RecapPeriod.YEAR -> year?.let { LocalDate.of(it, 1, 1) } ?: today.withDayOfYear(1)
            RecapPeriod.LAST_30_DAYS -> today.minusDays(29)
            RecapPeriod.MONTH -> (month ?: YearMonth.from(today)).atDay(1)
            RecapPeriod.ALL -> null
        }
    val end =
        if (period == RecapPeriod.YEAR && year != null) {
            minOf(now.toEpochMilli(), LocalDate.of(year + 1, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli() - 1)
        } else if (period == RecapPeriod.MONTH && month != null) {
            minOf(
                now.toEpochMilli(),
                month
                    .plusMonths(1)
                    .atDay(1)
                    .atStartOfDay(zone)
                    .toInstant()
                    .toEpochMilli() - 1,
            )
        } else {
            now.toEpochMilli()
        }
    return (start?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: Long.MIN_VALUE) to end
}

fun recapData(snapshot: HistoryStatisticsSnapshot): RecapData =
    RecapData(
        minutes = snapshot.totals.playTimeMs / 60_000L,
        songCount = snapshot.songs.size,
        artistCount = snapshot.artists.size,
        songs = snapshot.songs.sortedByDescending { it.playTimeMs },
        artists = snapshot.artists.sortedByDescending { it.playTimeMs },
        albums = snapshot.albums.sortedByDescending { it.playTimeMs },
        playCount = snapshot.totals.playCount,
        peakDay = peakRecapBucket(snapshot.daily) { runCatching { LocalDate.parse(it) }.isSuccess },
        favoriteHour = peakRecapBucket(snapshot.hourly) { it.toIntOrNull()?.let { hour -> hour in 0..23 } == true },
    )

/** Existing statistics already filter imprecise hour data; ties use the earliest bucket. */
internal fun peakRecapBucket(
    buckets: List<HistoryBucket>,
    valid: (String) -> Boolean,
): HistoryBucket? =
    buckets
        .asSequence()
        .filter { it.playCount > 0 && valid(it.bucket) }
        .sortedWith(compareByDescending<HistoryBucket> { it.playCount }.thenBy { it.bucket })
        .firstOrNull()

suspend fun MusicDatabase.loadRecap(
    period: RecapPeriod,
    now: Instant,
    zone: ZoneId,
    month: YearMonth? = null,
    year: Int? = null,
): RecapData {
    val (start, end) = recapRange(period, now, zone, month, year)
    val recap = recapData(mobileHistoryStatisticsSnapshot(start, end))
    return recap.copy(playlists = recapPlaylists(recap.songs))
}

private const val RECAP_PLAYLIST_SONG_LIMIT = 100
private const val RECAP_PLAYLIST_LIMIT = 5

/** Ranks playlists by how often their songs were played in the period; only the most played songs are checked. */
private suspend fun MusicDatabase.recapPlaylists(songs: List<HistoryStatGroup>): List<RecapPlaylist> {
    val dao = dao()
    val counts = HashMap<String, Int>()
    songs.take(RECAP_PLAYLIST_SONG_LIMIT).forEach { song ->
        dao.playlistSongMaps(song.songId).map { it.playlistId }.distinct().forEach { id ->
            counts[id] = (counts[id] ?: 0) + song.playCount
        }
    }
    if (counts.isEmpty()) return emptyList()
    val playlists = dao.allPlaylists().first().associateBy { it.id }
    return counts.entries
        .mapNotNull { (id, count) ->
            playlists[id]?.let { RecapPlaylist(id, it.name, it.customThumbnailUrl ?: it.thumbnailUrl, count) }
        }.sortedByDescending { it.playCount }
        .take(RECAP_PLAYLIST_LIMIT)
}
