/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.CrossfadeArtwork
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.absoluteValue

private const val CAROUSEL_COVER_WIDTH_FRACTION = 0.72f
private const val CAROUSEL_SIDE_SCALE = 0.84f
private const val CAROUSEL_SIDE_ALPHA = 0.7f

/**
 * Album covers of the queue in a row with the playing one centred and its neighbours peeking in
 * from the sides. Swiping to another cover plays that queue entry; the row follows the queue when
 * the song changes some other way.
 *
 * [bleed] is the horizontal padding of the parent, so the neighbours can reach the screen edge.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CarouselArtwork(
    thumbnails: List<String?>,
    entryKeys: List<Long>,
    currentIndex: Int,
    currentThumbnail: String?,
    swipeEnabled: Boolean,
    onSelect: (Long) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    bleed: Dp = 0.dp,
) {
    val pageCount = if (thumbnails.size == entryKeys.size) thumbnails.size else 0
    val shape = RoundedCornerShape(20.dp)
    BoxWithConstraints(
        modifier =
            modifier.layout { measurable, constraints ->
                val extra = (bleed * 2).roundToPx()
                val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + extra))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
            },
        contentAlignment = Alignment.Center,
    ) {
        val coverSize = minOf(maxWidth * CAROUSEL_COVER_WIDTH_FRACTION, maxHeight - 24.dp).coerceAtLeast(0.dp)
        if (currentIndex !in 0 until pageCount) {
            Box(Modifier.size(coverSize).shadow(14.dp, shape, clip = false).clip(shape)) {
                CrossfadeArtwork(
                    animate = false,
                    currentUrl = currentThumbnail,
                    nextUrl = null,
                    progress = { 0f },
                    contentDescription = contentDescription,
                    modifier = Modifier.size(coverSize),
                    contentScale = ContentScale.Crop,
                )
            }
            return@BoxWithConstraints
        }

        val pagerState = rememberPagerState(initialPage = currentIndex, pageCount = { pageCount })
        val latestIndex by rememberUpdatedState(currentIndex)
        val latestKeys by rememberUpdatedState(entryKeys)
        val latestSelect by rememberUpdatedState(onSelect)
        LaunchedEffect(currentIndex, pageCount) {
            if (pagerState.currentPage != currentIndex && !pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage(currentIndex)
            }
        }
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.settledPage }
                .distinctUntilChanged()
                .collect { page ->
                    if (page != latestIndex) latestKeys.getOrNull(page)?.let(latestSelect)
                }
        }
        val sidePadding = (maxWidth - coverSize) / 2
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().height(coverSize + 24.dp),
            contentPadding = PaddingValues(horizontal = sidePadding),
            pageSpacing = 14.dp,
            userScrollEnabled = swipeEnabled,
            verticalAlignment = Alignment.CenterVertically,
            key = { page -> entryKeys.getOrElse(page) { -1L - page } },
        ) { page ->
            Box(
                modifier =
                    Modifier
                        .size(coverSize)
                        .graphicsLayer {
                            val distance =
                                ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                    .absoluteValue
                                    .coerceIn(0f, 1f)
                            val scale = 1f + (CAROUSEL_SIDE_SCALE - 1f) * distance
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f + (CAROUSEL_SIDE_ALPHA - 1f) * distance
                        }.shadow(14.dp, shape, clip = false)
                        .clip(shape),
            ) {
                CrossfadeArtwork(
                    animate = false,
                    currentUrl = if (page == currentIndex) currentThumbnail ?: thumbnails[page] else thumbnails[page],
                    nextUrl = null,
                    progress = { 0f },
                    contentDescription = if (page == currentIndex) contentDescription else null,
                    modifier = Modifier.size(coverSize),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}
