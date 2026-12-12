/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.graphics.ImageBitmap
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp

private const val CLIP_FALLBACK_LINE_MS = 4_000L
private const val CLIP_TAIL_MS = 1_500L
private const val CLIP_MAX_MS = 30_000L
private const val CLIP_MIN_MS = 3_000L

/** One selected lyric line with the moment it starts and, when known, the end offset of each of its words. */
class LyricsShareClipLine internal constructor(
    val text: String,
    val startMs: Long,
    val endMs: Long?,
    /** Pairs of (word start in ms, character offset in [text] where that word ends). */
    internal val wordEnds: List<Pair<Long, Int>>?,
)

/** The selected lines in order. [LyricsShareSelection.text] is these lines joined with a newline. */
class LyricsShareClip internal constructor(
    val lines: List<LyricsShareClipLine>,
) {
    val startMs: Long = lines.firstOrNull()?.startMs ?: 0L

    /** A clip can be animated when its lines have their own start times or its words are timed. */
    val isTimed: Boolean =
        lines.size > 1 && lines.map { it.startMs }.distinct().size == lines.size || lines.any { it.wordEnds != null }

    /** The clip plays from the first line's start until the last line ends, plus a short hold. */
    val durationMs: Long
        get() {
            val last = lines.lastOrNull() ?: return CLIP_MIN_MS
            val lastEnd =
                last.endMs?.takeIf { it > last.startMs }
                    ?: last.wordEnds?.lastOrNull()?.first?.plus(CLIP_FALLBACK_LINE_MS / 2)
                    ?: (last.startMs + CLIP_FALLBACK_LINE_MS)
            return (lastEnd - startMs + CLIP_TAIL_MS).coerceIn(CLIP_MIN_MS, CLIP_MAX_MS)
        }

    /** Where the line being sung [elapsedMs] after the clip starts begins in the joined text. */
    internal fun activeLineStart(elapsedMs: Long): Int {
        val position = startMs + elapsedMs
        var offset = 0
        var active = 0
        lines.forEachIndexed { index, line ->
            if (index > 0) offset += 1
            if (position >= line.startMs) active = offset
            offset += line.text.length
        }
        return active
    }

    /** How many characters of the joined text have been sung [elapsedMs] after the clip starts. */
    internal fun revealedChars(elapsedMs: Long): Int {
        val position = startMs + elapsedMs
        var offset = 0
        var revealed = 0
        lines.forEachIndexed { index, line ->
            if (index > 0) offset += 1
            if (position >= line.startMs) {
                val sung = line.wordEnds?.lastOrNull { position >= it.first }?.second ?: line.text.length.takeIf { line.wordEnds == null } ?: 0
                revealed = offset + sung
            }
            offset += line.text.length
        }
        return revealed
    }
}

class LyricsShareSelection internal constructor(
    val text: String,
    val clip: LyricsShareClip,
)

/** What happened to the video and whether it carries the song's audio. */
enum class LyricsVideoOutcome { SHARED, SHARED_WITHOUT_AUDIO, SAVED, SAVED_WITHOUT_AUDIO }

/** Plays the song from a position while the video preview runs. Pausing whatever else is playing is up to the platform. */
interface LyricsPreviewAudio {
    /** Starts the audio at [positionMs] and returns whether any sound is playing. */
    suspend fun start(positionMs: Long): Boolean

    fun stop()
}

/** What the person wants to do with the finished video. */
enum class LyricsVideoDestination { SHARE, GALLERY }

/** Everything a platform needs to encode the lyrics as a silent video, frame by frame. */
class LyricsVideoRequest(
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val frameRate: Int,
    /** Where in the song the clip starts, so a platform can add the matching audio. */
    val audioStartMs: Long,
    /** The frame at [timeMs] since the start. Consecutive frames with the same lyrics are the same instance. */
    val frameAt: suspend (timeMs: Long) -> ImageBitmap,
)

private fun wordEnds(
    text: String,
    words: List<WordTimestamp>?,
): List<Pair<Long, Int>>? {
    val timed = words?.filter { !it.isBackground && !it.isLineTimed && it.text.isNotBlank() }.orEmpty()
    if (timed.isEmpty()) return null
    var from = 0
    val ends = ArrayList<Pair<Long, Int>>(timed.size)
    for (word in timed) {
        val token = word.text.trim()
        val index = text.indexOf(token, from)
        if (index < 0) return null
        from = index + token.length
        ends += (word.startTime * 1000).toLong() to from
    }
    // Anything after the last timed word, such as a background vocal in brackets, appears with it.
    ends[ends.lastIndex] = ends.last().first to text.length
    return ends
}

internal fun selectedLyricsSelection(
    lyrics: List<LyricsEntry>,
    selected: Set<Int>,
): LyricsShareSelection {
    val lines =
        selected.sorted().mapNotNull { index ->
            val entry = lyrics.getOrNull(index) ?: return@mapNotNull null
            val text = selectedLyricsText(lyrics, setOf(index)).takeIf(String::isNotBlank) ?: return@mapNotNull null
            LyricsShareClipLine(text, entry.time, entry.endTime, wordEnds(text, entry.words))
        }
    return LyricsShareSelection(lines.joinToString("\n") { it.text }, LyricsShareClip(lines))
}
