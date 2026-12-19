package com.metrolist.android.recap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.settings.Settings
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class AutoRecapKind { YEAR, MONTH }

/** A recap that the app offers by itself: a whole year or one finished month. */
data class AutoRecap(
    val kind: AutoRecapKind,
    val year: Int,
    val month: Int? = null,
) {
    /** Value stored as "seen" and passed to the recap screen: "2026" or "2026-11". */
    val key: String get() = if (kind == AutoRecapKind.YEAR) year.toString() else YearMonth.of(year, month ?: 1).toString()

    fun label(locale: Locale): String =
        if (kind == AutoRecapKind.YEAR) {
            year.toString()
        } else {
            YearMonth.of(year, month ?: 1).format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        }
}

fun parseAutoRecap(
    period: String?,
    value: String?,
): AutoRecap? {
    if (period == null || value == null) return null
    return runCatching {
        when (AutoRecapKind.valueOf(period)) {
            AutoRecapKind.YEAR -> AutoRecap(AutoRecapKind.YEAR, value.toInt())
            AutoRecapKind.MONTH -> YearMonth.parse(value).let { AutoRecap(AutoRecapKind.MONTH, it.year, it.monthValue) }
        }
    }.getOrNull()
}

/** Remember that [recap] was opened so its button leaves Home. */
fun markAutoRecapSeen(recap: AutoRecap) {
    when (recap.kind) {
        AutoRecapKind.YEAR -> if (recap.year > Settings.shared.recapSeenYear) Settings.shared.recapSeenYear = recap.year
        AutoRecapKind.MONTH -> if (recap.key > Settings.shared.recapSeenMonth) Settings.shared.recapSeenMonth = recap.key
    }
}

/** A period needs at least this many qualifying plays before a recap is offered. */
internal const val MIN_AUTO_RECAP_PLAYS = 10

/**
 * Recaps that are ready and not opened yet, most important first. The yearly recap is offered in December and
 * January, the monthly one for the previous month during the whole current month.
 */
fun pendingAutoRecaps(
    timestamps: List<Long>,
    now: Instant,
    zone: ZoneId,
    seenYear: Int,
    seenMonth: String,
): List<AutoRecap> {
    val today = now.atZone(zone).toLocalDate()

    fun playsBetween(
        start: Long,
        endExclusive: Long,
    ) = timestamps.count { it in start until endExclusive }

    fun millis(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()
    return buildList {
        val year =
            when (today.month) {
                Month.DECEMBER -> today.year
                Month.JANUARY -> today.year - 1
                else -> null
            }
        if (year != null && year > seenYear &&
            playsBetween(millis(LocalDate.of(year, 1, 1)), millis(LocalDate.of(year + 1, 1, 1))) >= MIN_AUTO_RECAP_PLAYS
        ) {
            add(AutoRecap(AutoRecapKind.YEAR, year))
        }
        val previous = YearMonth.from(today).minusMonths(1)
        if (previous.toString() > seenMonth &&
            playsBetween(millis(previous.atDay(1)), millis(previous.plusMonths(1).atDay(1))) >= MIN_AUTO_RECAP_PLAYS
        ) {
            add(AutoRecap(AutoRecapKind.MONTH, previous.year, previous.monthValue))
        }
    }
}

@Composable
fun rememberPendingAutoRecap(database: MusicDatabase): AutoRecap? {
    val timestamps by remember(database) { database.dao().qualifyingStreakTimestamps() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val seenYear = Settings.shared.recapSeenYear
    val seenMonth = Settings.shared.recapSeenMonth
    return remember(timestamps, seenYear, seenMonth) {
        pendingAutoRecaps(timestamps, Instant.now(), ZoneId.systemDefault(), seenYear, seenMonth).firstOrNull()
    }
}
