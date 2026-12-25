package com.metrolist.android.recap

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.android.R
import kotlin.random.Random

internal val RecapBackground = Color(0xFF0B0B0B)
internal val RecapSurface = Color(0xFF141414)
internal val RecapTextPrimary = Color(0xFFF2F2F2)
internal val RecapTextSecondary = Color(0xFF8F8F8F)
internal val RecapAccent = Color(0xFF00E8C0)
internal val RecapAccentSoft = Color(0x1A00E8C0)
internal val RecapBorder = Color(0xFF2A2A2A)

internal val RecapShape = RoundedCornerShape(2.dp)

/** Pixel face for titles and figures; scripts it has no glyphs for fall back to the system font. */
internal val RecapDisplayFont = FontFamily(Font(R.font.silkscreen_regular))

internal val RecapLabelStyle =
    TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, letterSpacing = 2.sp, color = RecapTextSecondary)
internal val RecapBodyStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 21.sp, color = RecapTextSecondary)
internal val RecapItemStyle =
    TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = RecapTextPrimary)
internal val RecapTitleStyle = TextStyle(fontFamily = RecapDisplayFont, fontSize = 22.sp, lineHeight = 30.sp, color = RecapTextPrimary)

private val SectionPadding = 24.dp
private const val ENTER_MILLIS = 600
private const val COUNT_MILLIS = 1200

/**
 * One section of the recap. It fades and slides up the first time it scrolls into view; [seen] remembers that so it
 * does not replay. The content learns when that happens to start its own counting.
 */
@Composable
internal fun RecapSection(
    id: String,
    listState: LazyListState,
    seen: SnapshotStateMap<String, Boolean>,
    motion: Boolean,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(16.dp),
    content: @Composable ColumnScope.(entered: Boolean) -> Unit,
) {
    val threshold = with(LocalDensity.current) { 72.dp.roundToPx() }
    val inView by remember(id, listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            info.visibleItemsInfo.any { it.key == id && it.offset < info.viewportEndOffset - threshold }
        }
    }
    LaunchedEffect(inView) { if (inView) seen[id] = true }
    val entered = seen[id] == true
    val shown by animateFloatAsState(
        if (entered || !motion) 1f else 0f,
        tween(if (motion) ENTER_MILLIS else 0),
        label = "recapEnter",
    )
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = shown
                translationY = (1f - shown) * 24.dp.toPx()
            }.padding(horizontal = SectionPadding, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = verticalArrangement,
    ) { content(entered) }
}

@Composable
internal fun RecapLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = RecapTextSecondary,
) {
    Text(text, modifier, style = RecapLabelStyle, color = color, textAlign = TextAlign.Center)
}

/**
 * A large figure that counts up to [target] once [start] is true. The size is chosen from the final text so it fits the
 * width and does not jump while counting.
 */
@Composable
internal fun RecapCountUp(
    target: Long,
    start: Boolean,
    motion: Boolean,
    maxSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = RecapTextPrimary,
    format: @Composable (Long) -> String,
) {
    val fraction by animateFloatAsState(
        if (start || !motion) 1f else 0f,
        tween(if (motion) COUNT_MILLIS else 0, easing = FastOutSlowInEasing),
        label = "recapCount",
    )
    val value = if (fraction >= 1f) target else (target * fraction.toDouble()).toLong()
    RecapFitText(format(value), maxSize, modifier, color, sizedBy = format(target))
}

/** One line of the display face, shrunk when [sizedBy] would be wider than the space. */
@Composable
internal fun RecapFitText(
    text: String,
    maxSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = RecapTextPrimary,
    sizedBy: String = text,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val style = TextStyle(fontFamily = RecapDisplayFont, fontSize = maxSize)
        val available = constraints.maxWidth
        val width = remember(sizedBy, style) { measurer.measure(sizedBy, style, softWrap = false, maxLines = 1).size.width }
        val size = if (width > available && width > 0) maxSize * (available * 0.96f / width) else maxSize
        Text(text, style = style, fontSize = size, color = color, maxLines = 1, softWrap = false)
    }
}

@Composable
internal fun RecapRule(
    modifier: Modifier = Modifier,
    width: Dp = 64.dp,
) {
    Box(modifier.size(width, 2.dp).background(RecapAccent))
}

/** A flat block with a one pixel border. */
@Composable
internal fun RecapCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RecapShape)
            .background(RecapSurface)
            .border(1.dp, if (highlighted) RecapAccent else RecapBorder, RecapShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

@Composable
internal fun RecapButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .defaultMinSize(minHeight = 52.dp)
            .fillMaxWidth()
            .background(if (primary) RecapAccentSoft else Color.Transparent, RecapShape)
            .border(if (primary) 3.dp else 1.dp, if (primary) RecapAccent else RecapBorder, RecapShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = RecapTitleStyle.copy(fontSize = 16.sp),
            color = if (primary) RecapAccent else RecapTextPrimary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun RecapIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .size(44.dp)
            .background(RecapSurface, RecapShape)
            .border(1.dp, RecapBorder, RecapShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = if (enabled) RecapTextPrimary else RecapTextSecondary, modifier = Modifier.size(20.dp))
    }
}

/** Artwork with a thin light border. */
@Composable
internal fun RecapArtwork(
    url: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            modifier
                .size(size)
                .border(1.dp, RecapTextPrimary.copy(alpha = 0.7f), RecapShape)
                .padding(3.dp)
                .background(RecapSurface),
    )
}

/** Large artwork in a thick frame with the corner pixels cut away. */
@Composable
internal fun RecapFramedArtwork(
    url: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(size)
            .drawBehind {
                val step = 8.dp.toPx()
                drawRect(RecapTextPrimary, Offset(step, 0f), Size(this.size.width - step * 2, this.size.height))
                drawRect(RecapTextPrimary, Offset(0f, step), Size(this.size.width, this.size.height - step * 2))
            }.padding(8.dp),
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().background(RecapSurface),
        )
    }
}

/** A bar made of blocks; [fraction] of them are lit. */
@Composable
internal fun RecapBlockBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = RecapAccent,
    blocks: Int = 24,
) {
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val gap = 2.dp.toPx()
        val width = (size.width - gap * (blocks - 1)) / blocks
        val lit = if (fraction <= 0f) 0 else (fraction * blocks).toInt().coerceIn(1, blocks)
        repeat(blocks) { index ->
            drawRect(if (index < lit) color else RecapBorder, Offset(index * (width + gap), 0f), Size(width, size.height))
        }
    }
}

/** A decorative waveform of square blocks whose shape follows [seed]. */
@Composable
internal fun RecapWave(
    seed: Int,
    modifier: Modifier = Modifier,
) {
    val columns = 40
    val heights =
        remember(seed) {
            val random = Random(seed)
            List(columns) { 1 + random.nextInt(5) }
        }
    Canvas(modifier.fillMaxWidth().aspectRatio(8f)) {
        val cell = size.width / columns
        val block = cell * 0.7f
        heights.forEachIndexed { column, height ->
            repeat(height) { row ->
                val offset = (row - (height - 1) / 2f) * cell
                drawRect(
                    RecapAccent.copy(alpha = if (column % 3 == 0) 1f else 0.6f),
                    Offset(column * cell, size.height / 2f + offset - block / 2f),
                    Size(block, block),
                )
            }
        }
    }
}

private val SunIcon =
    listOf("..#..#..", "........", "#.####.#", "..####..", "..####..", "#.####.#", "........", "..#..#..")
private val HighSunIcon =
    listOf("...##...", "#......#", "..####..", "#.####.#", "#.####.#", "..####..", "#......#", "...##...")
private val SunsetIcon =
    listOf("........", "...##...", ".#....#.", "...##...", "..####..", ".######.", "########", ".##..##.")
private val MoonIcon =
    listOf("..###...", ".##.....", "###...#.", "###.....", "###.....", "####...#", ".######.", "..####..")

/** An eight by eight icon for the time of day someone listens most. */
@Composable
internal fun RecapPixelIcon(
    dayPart: RecapDayPart?,
    modifier: Modifier = Modifier,
) {
    val rows =
        when (dayPart) {
            RecapDayPart.MORNING -> SunIcon
            RecapDayPart.AFTERNOON -> HighSunIcon
            RecapDayPart.EVENING -> SunsetIcon
            RecapDayPart.NIGHT, null -> MoonIcon
        }
    Canvas(modifier.size(64.dp)) {
        val cell = size.width / 8f
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, pixel ->
                if (pixel == '#') drawRect(RecapAccent, Offset(x * cell, y * cell), Size(cell, cell))
            }
        }
    }
}
