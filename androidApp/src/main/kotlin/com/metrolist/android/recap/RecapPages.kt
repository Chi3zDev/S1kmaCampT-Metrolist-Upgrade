package com.metrolist.android.recap

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.recap_artists_count
import com.metrolist.shared.generated.resources.recap_daypart_afternoon
import com.metrolist.shared.generated.resources.recap_daypart_evening
import com.metrolist.shared.generated.resources.recap_daypart_morning
import com.metrolist.shared.generated.resources.recap_daypart_night
import com.metrolist.shared.generated.resources.recap_minutes
import com.metrolist.shared.generated.resources.recap_minutes_days
import com.metrolist.shared.generated.resources.recap_minutes_hours
import com.metrolist.shared.generated.resources.recap_playlist_plays
import com.metrolist.shared.generated.resources.recap_songs_count
import com.metrolist.shared.generated.resources.recap_top_albums
import com.metrolist.shared.generated.resources.recap_top_artists
import com.metrolist.shared.generated.resources.recap_top_playlist
import com.metrolist.shared.generated.resources.recap_top_songs
import com.metrolist.shared.generated.resources.story_favorite_hour
import com.metrolist.shared.generated.resources.story_intro
import com.metrolist.shared.generated.resources.story_peak_day
import com.metrolist.shared.generated.resources.story_plays
import com.metrolist.shared.generated.resources.story_repeat
import com.metrolist.shared.generated.resources.story_summary
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val PAGE_INTRO = 0
internal const val PAGE_MINUTES = 1
internal const val PAGE_ARTISTS = 2
internal const val PAGE_SONGS = 3
internal const val PAGE_REPEAT = 4
internal const val PAGE_SUMMARY = 5
internal const val PAGE_DAY = 6
internal const val PAGE_HOUR = 7
internal const val PAGE_ALBUMS = 8
internal const val PAGE_PLAYLIST = 9

/** Every recap page has its own dark gradient and one bright accent, like a story. */
internal class RecapPalette(
    val top: Color,
    val bottom: Color,
    val accent: Color,
)

internal fun recapPalette(page: Int): RecapPalette =
    when (page) {
        PAGE_INTRO -> RecapPalette(Color(0xFF4A1D96), Color(0xFF0D0720), Color(0xFFFFA45B))
        PAGE_MINUTES -> RecapPalette(Color(0xFF0B5D3B), Color(0xFF04140D), Color(0xFF3DF08B))
        PAGE_ARTISTS -> RecapPalette(Color(0xFF9B1C5B), Color(0xFF1B0510), Color(0xFFFF8AD0))
        PAGE_SONGS -> RecapPalette(Color(0xFFB4410B), Color(0xFF1C0A02), Color(0xFFFFD166))
        PAGE_REPEAT -> RecapPalette(Color(0xFF123E9C), Color(0xFF050B1E), Color(0xFF6FD3FF))
        PAGE_ALBUMS -> RecapPalette(Color(0xFF0E6B73), Color(0xFF031518), Color(0xFF7CF5E3))
        PAGE_PLAYLIST -> RecapPalette(Color(0xFF5B21B6), Color(0xFF12082B), Color(0xFFD7A8FF))
        PAGE_DAY -> RecapPalette(Color(0xFF9A3412), Color(0xFF1A0A05), Color(0xFFFFB86B))
        PAGE_HOUR -> RecapPalette(Color(0xFF1E3A8A), Color(0xFF070B1C), Color(0xFFA5B4FF))
        else -> RecapPalette(Color(0xFF2E1065), Color(0xFF0A0415), Color(0xFFFF7AB6))
    }

/** Fades and lifts [content] into place after a delay that grows with [index], so a page builds up row by row. */
@Composable
internal fun RecapReveal(
    index: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var shown by remember { mutableStateOf(!enabled) }
    LaunchedEffect(Unit) {
        if (enabled) delay(140L + index * 120L)
        shown = true
    }
    val progress by animateFloatAsState(
        if (shown) 1f else 0f,
        tween(if (enabled) 520 else 0, easing = FastOutSlowInEasing),
        label = "recapReveal",
    )
    Box(
        modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * 40.dp.toPx()
        },
    ) { content() }
}

@Composable
private fun RecapNumber(
    value: Long,
    animate: Boolean,
    style: TextStyle,
    color: Color,
    locale: Locale,
) {
    var started by remember(value) { mutableStateOf(!animate) }
    LaunchedEffect(value, animate) { started = true }
    val fraction by animateFloatAsState(
        if (started) 1f else 0f,
        tween(if (animate) 1400 else 0, easing = FastOutSlowInEasing),
        label = "recapNumber",
    )
    val format = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    Text(
        format.format((value * fraction).toLong()),
        style = style,
        color = color,
        modifier = Modifier.clearAndSetSemantics { contentDescription = format.format(value) },
    )
}

@Composable
private fun PageTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Black,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun RankBadge(
    rank: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    Box(modifier.size(size).background(accent, CircleShape), contentAlignment = Alignment.Center) {
        Text(
            rank.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black,
            color = Color.Black.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun Cover(
    url: String?,
    label: String,
    accent: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Box(modifier.clip(shape).background(accent.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(label.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
    }
}

private val OvalShape = RoundedCornerShape(percent = 50)

@Composable
private fun RankRow(
    rank: Int,
    title: String,
    subtitle: String?,
    artwork: String?,
    accent: Color,
    modifier: Modifier = Modifier,
    below: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.09f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            rank.toString(),
            modifier = Modifier.width(30.dp),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = accent,
            textAlign = TextAlign.Center,
        )
        Cover(artwork, title, accent, RoundedCornerShape(12.dp), Modifier.size(52.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }
            below?.invoke()
        }
    }
}

/** A record that slowly spins, with the cover of the top song as its label. */
@Composable
private fun VinylDisc(
    artwork: String?,
    accent: Color,
    spin: Boolean,
    modifier: Modifier = Modifier,
) {
    val rotation =
        if (spin) {
            rememberInfiniteTransition(label = "recapVinyl")
                .animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "recapVinylRotation")
        } else {
            null
        }
    Box(modifier.graphicsLayer { rotationZ = rotation?.value ?: 0f }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            drawCircle(Color(0xFF0B0B0D), radius)
            for (i in 1..9) {
                drawCircle(Color.White.copy(alpha = 0.05f), radius * (0.38f + i * 0.06f), style = Stroke(1.dp.toPx()))
            }
            drawCircle(
                Brush.sweepGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.12f), Color.Transparent, Color.White.copy(alpha = 0.12f), Color.Transparent),
                ),
                radius,
            )
            drawCircle(accent, radius * 0.36f)
        }
        Cover(artwork, "", accent, CircleShape, Modifier.fillMaxSize(0.36f))
    }
}

@Composable
internal fun RecapIntroPage(
    data: RecapData,
    title: String,
    accent: Color,
    motion: Boolean,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        RecapReveal(0, motion) { VinylDisc(data.songs.firstOrNull()?.thumbnailUrl, accent, motion, Modifier.size(260.dp)) }
        RecapReveal(1, motion) { PageTitle(title) }
        RecapReveal(2, motion) {
            Text(
                stringResource(Res.string.story_intro, data.playCount),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun RecapMinutesPage(
    data: RecapData,
    accent: Color,
    motion: Boolean,
) {
    val locale = LocalConfiguration.current.locales[0]
    val hours = (data.minutes / 60L).toInt()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RecapReveal(0, motion) {
            RecapNumber(
                data.minutes,
                motion,
                MaterialTheme.typography.displayLarge.copy(fontSize = 76.sp, lineHeight = 84.sp, fontWeight = FontWeight.Black),
                accent,
                locale,
            )
        }
        RecapReveal(1, motion) {
            Text(
                stringResource(Res.string.recap_minutes),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
        if (hours >= 1) {
            RecapReveal(2, motion) {
                Text(
                    if (hours >= 48) {
                        stringResource(Res.string.recap_minutes_days, hours / 24)
                    } else {
                        stringResource(Res.string.recap_minutes_hours, hours)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                )
            }
        }
        RecapReveal(3, motion) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    stringResource(Res.string.recap_songs_count, data.songCount),
                    stringResource(Res.string.recap_artists_count, data.artistCount),
                ).forEach { text ->
                    Text(
                        text,
                        modifier = Modifier.clip(OvalShape).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
internal fun RecapArtistsPage(
    data: RecapData,
    accent: Color,
    motion: Boolean,
) {
    val artists = data.artists.take(5)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RecapReveal(0, motion) { PageTitle(stringResource(Res.string.recap_top_artists)) }
        artists.firstOrNull()?.let { first ->
            RecapReveal(1, motion) {
                Box {
                    Cover(first.thumbnailUrl, first.name, accent, OvalShape, Modifier.size(width = 170.dp, height = 210.dp))
                    RankBadge(1, accent, Modifier.align(Alignment.BottomEnd).padding(8.dp), 40.dp)
                }
            }
            RecapReveal(2, motion) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        first.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(Res.string.story_plays, first.playCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
        }
        val rest = artists.drop(1)
        if (rest.isNotEmpty()) {
            RecapReveal(3, motion) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    rest.forEachIndexed { index, artist ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box {
                                Cover(artist.thumbnailUrl, artist.name, accent, OvalShape, Modifier.size(width = 62.dp, height = 82.dp))
                                RankBadge(index + 2, accent, Modifier.align(Alignment.BottomEnd), 22.dp)
                            }
                            Text(
                                artist.name,
                                modifier = Modifier.padding(top = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RecapSongsPage(
    data: RecapData,
    accent: Color,
    motion: Boolean,
) {
    val songs = data.songs.take(5)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RecapReveal(0, motion) { PageTitle(stringResource(Res.string.recap_top_songs)) }
        songs.firstOrNull()?.let { first ->
            RecapReveal(1, motion) {
                Box {
                    Cover(first.thumbnailUrl, first.title, accent, RoundedCornerShape(24.dp), Modifier.size(180.dp))
                    RankBadge(1, accent, Modifier.align(Alignment.TopStart).padding(10.dp), 38.dp)
                }
            }
            RecapReveal(2, motion) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 6.dp)) {
                    Text(
                        first.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        first.artists,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        songs.drop(1).forEachIndexed { index, song ->
            RecapReveal(3 + index, motion) { RankRow(index + 2, song.title, song.artists, song.thumbnailUrl, accent) }
        }
    }
}

@Composable
internal fun RecapRepeatPage(
    data: RecapData,
    accent: Color,
    motion: Boolean,
) {
    val songs = data.songs.filter { it.playCount > 1 }.sortedByDescending { it.playCount }.take(5)
    val most = songs.firstOrNull()?.playCount ?: 1
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RecapReveal(0, motion) { PageTitle(stringResource(Res.string.story_repeat)) }
        songs.forEachIndexed { index, song ->
            RecapReveal(1 + index, motion) {
                RankRow(index + 1, song.title, stringResource(Res.string.story_plays, song.playCount), song.thumbnailUrl, accent) {
                    RecapBar(song.playCount.toFloat() / most, accent, motion)
                }
            }
        }
    }
}

@Composable
private fun RecapBar(
    fraction: Float,
    accent: Color,
    animate: Boolean,
) {
    var started by remember { mutableStateOf(!animate) }
    LaunchedEffect(Unit) {
        if (animate) delay(500)
        started = true
    }
    val shown by animateFloatAsState(
        if (started) fraction.coerceIn(0.04f, 1f) else 0f,
        tween(if (animate) 900 else 0, easing = FastOutSlowInEasing),
        label = "recapBar",
    )
    Box(Modifier.fillMaxWidth().height(6.dp).clip(OvalShape).background(Color.White.copy(alpha = 0.14f))) {
        Box(Modifier.fillMaxWidth(shown).fillMaxHeight().clip(OvalShape).background(accent))
    }
}

@Composable
internal fun RecapAlbumsPage(
    data: RecapData,
    accent: Color,
    motion: Boolean,
) {
    val albums = data.albums.take(4)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        RecapReveal(0, motion) { PageTitle(stringResource(Res.string.recap_top_albums)) }
        albums.chunked(2).forEachIndexed { rowIndex, row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEachIndexed { colIndex, album ->
                    val rank = rowIndex * 2 + colIndex + 1
                    RecapReveal(1 + rank, motion, Modifier.weight(1f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box {
                                Cover(album.thumbnailUrl, album.name, accent, RoundedCornerShape(18.dp), Modifier.fillMaxWidth().height(150.dp))
                                RankBadge(rank, accent, Modifier.align(Alignment.TopStart).padding(8.dp), 28.dp)
                            }
                            Text(
                                album.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                album.artists,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun RecapPlaylistPage(
    data: RecapData,
    accent: Color,
    motion: Boolean,
) {
    val playlists = data.playlists
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RecapReveal(0, motion) { PageTitle(stringResource(Res.string.recap_top_playlist)) }
        playlists.firstOrNull()?.let { first ->
            RecapReveal(1, motion) {
                Box {
                    Cover(first.thumbnailUrl, first.name, accent, RoundedCornerShape(24.dp), Modifier.size(180.dp))
                    RankBadge(1, accent, Modifier.align(Alignment.TopStart).padding(10.dp), 38.dp)
                }
            }
            RecapReveal(2, motion) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        first.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(Res.string.recap_playlist_plays, first.playCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
        }
        playlists.drop(1).take(3).forEachIndexed { index, playlist ->
            RecapReveal(3 + index, motion) {
                RankRow(index + 2, playlist.name, stringResource(Res.string.recap_playlist_plays, playlist.playCount), playlist.thumbnailUrl, accent)
            }
        }
    }
}

@Composable
internal fun RecapDayPage(
    date: LocalDate,
    plays: Int,
    accent: Color,
    motion: Boolean,
) {
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RecapReveal(0, motion) { PageTitle(stringResource(Res.string.story_peak_day)) }
        RecapReveal(1, motion) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 120.sp, lineHeight = 124.sp, fontWeight = FontWeight.Black),
                color = accent,
            )
        }
        RecapReveal(2, motion) {
            Text(
                date.format(DateTimeFormatter.ofPattern("EEEE, LLLL yyyy", locale)),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
        }
        RecapReveal(3, motion) {
            Text(
                stringResource(Res.string.story_plays, plays),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.8f),
            )
        }
    }
}

private fun daypartLabel(hour: Int): StringResource =
    when (hour) {
        in 5..11 -> Res.string.recap_daypart_morning
        in 12..16 -> Res.string.recap_daypart_afternoon
        in 17..20 -> Res.string.recap_daypart_evening
        else -> Res.string.recap_daypart_night
    }

@Composable
internal fun RecapHourPage(
    hour: Int,
    plays: Int,
    accent: Color,
    motion: Boolean,
) {
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RecapReveal(0, motion) { PageTitle(stringResource(Res.string.story_favorite_hour)) }
        RecapReveal(1, motion) {
            Text(
                String.format(locale, "%02d:00", hour),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 88.sp, lineHeight = 92.sp, fontWeight = FontWeight.Black),
                color = accent,
            )
        }
        RecapReveal(2, motion) {
            Text(
                stringResource(daypartLabel(hour)),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
        RecapReveal(3, motion) {
            Text(
                stringResource(Res.string.story_plays, plays),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.1f)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = accent, maxLines = 1)
        if (label != null) Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
    }
}

/** The whole period on one card, built to be shared as an image. */
@Composable
internal fun RecapSummaryPage(
    data: RecapData,
    periodTitle: String,
    accent: Color,
    motion: Boolean,
) {
    val locale = LocalConfiguration.current.locales[0]
    val number = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    val shape = RoundedCornerShape(28.dp)
    RecapReveal(0, motion) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.32f), Color.White.copy(alpha = 0.06f))))
                .border(1.dp, accent.copy(alpha = 0.4f), shape)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.story_summary),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                )
                Text(periodTitle, style = MaterialTheme.typography.labelLarge, color = accent, maxLines = 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                data.artists.firstOrNull()?.let { artist ->
                    Cover(artist.thumbnailUrl, artist.name, accent, OvalShape, Modifier.size(width = 70.dp, height = 90.dp))
                }
                data.songs.firstOrNull()?.let { song ->
                    Cover(song.thumbnailUrl, song.title, accent, RoundedCornerShape(16.dp), Modifier.size(90.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    data.artists.firstOrNull()?.let {
                        Text(it.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    data.songs.firstOrNull()?.let {
                        Text(
                            it.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(number.format(data.minutes), stringResource(Res.string.recap_minutes), accent, Modifier.weight(1f))
                StatTile(stringResource(Res.string.story_plays, data.playCount), null, accent, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(stringResource(Res.string.recap_songs_count, data.songCount), null, accent, Modifier.weight(1f))
                StatTile(stringResource(Res.string.recap_artists_count, data.artistCount), null, accent, Modifier.weight(1f))
            }
            SummaryList(stringResource(Res.string.recap_top_songs), data.songs.take(3).map { it.title }, accent)
            if (data.artists.isNotEmpty()) {
                SummaryList(stringResource(Res.string.recap_top_artists), data.artists.take(3).map { it.name }, accent)
            }
        }
    }
}

@Composable
private fun SummaryList(
    title: String,
    items: List<String>,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = accent)
        items.forEachIndexed { index, item ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text((index + 1).toString(), fontWeight = FontWeight.Black, color = accent, modifier = Modifier.width(18.dp))
                Text(item, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
