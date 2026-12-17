package com.metrolist.shared.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.LocalPlayerEffectsAllowed
import com.metrolist.shared.ui.components.CrossfadeArtwork
import com.metrolist.shared.ui.components.LocalVisualWorkActive
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.time.TimeSource

/** Normalized arm contact point moves from the outer grooves toward the label. */
internal fun vinylArmContact(progress: Float): Offset {
    val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    return Offset(0.70f - 0.12f * p, 0.79f - 0.06f * p)
}

internal const val VINYL_PLAYING_DEGREES_PER_SECOND = 65f
internal const val VINYL_DISC_SIZE_FRACTION = 0.75f
private const val VINYL_DECK_INSET_FRACTION = 0.02f
internal const val VINYL_LABEL_SIZE_FRACTION = 0.58f

/** How far the record grows and how far left it moves, as fractions of the deck, once it is pulled out of it. */
private const val VINYL_PULLED_GROWTH = 0.5f
private const val VINYL_PULLED_SHIFT_FRACTION = 0.2f

internal fun vinylArmTarget(
    progress: Float,
    isPlaying: Boolean,
): Offset = if (isPlaying) vinylArmContact(progress) else Offset(0.91f, 0.66f)

/** Original vector record; artwork is supplied by the player to retain its existing image pipeline. */
@Composable
internal fun VinylRecord(
    progress: Float,
    isPlaying: Boolean,
    visible: Boolean,
    modifier: Modifier = Modifier,
    artwork: @Composable () -> Unit,
) {
    val angle = remember { mutableFloatStateOf(0f) }
    val velocity = remember { mutableFloatStateOf(0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    // 0 = record centred on the deck, 1 = record slid to the left side and enlarged.
    val slide = remember { Animatable(0f) }
    val spinning = isPlaying
    val visibility = LocalVisualWorkActive.current
    val motionScale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    LaunchedEffect(spinning, visible, motionScale, lifecycle, visibility) {
        if (!visible || motionScale <= 0f) {
            velocity.floatValue = 0f
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            visibility.collectLatest { shown ->
                if (!shown) {
                    velocity.floatValue = 0f
                    return@collectLatest
                }
                val clock = TimeSource.Monotonic.markNow()
                var previous = clock.elapsedNow().inWholeMilliseconds
                while (spinning || velocity.floatValue > 0.5f) {
                    delay(33)
                    val now = clock.elapsedNow().inWholeMilliseconds
                    val seconds = ((now - previous).coerceIn(0, 100) / 1000f)
                    previous = now
                    val target = if (spinning) VINYL_PLAYING_DEGREES_PER_SECOND else 0f
                    val amount = (seconds / if (spinning) 0.5f else 1.0f).coerceIn(0f, 1f)
                    velocity.floatValue += (target - velocity.floatValue) * amount
                    angle.floatValue = (angle.floatValue + velocity.floatValue * seconds) % 360f
                }
                velocity.floatValue = 0f
            }
        }
    }

    val armEnd by animateOffsetAsState(
        targetValue = vinylArmTarget(progress, spinning),
        animationSpec = if (visible && motionScale > 0f) tween(600) else snap(),
        label = "vinylTonearm",
    )

    Box(modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - slide.value }) { drawTurntableDeck() }
        Box(
            Modifier
                .fillMaxSize(VINYL_DISC_SIZE_FRACTION)
                .pointerInput(Unit) {
                    val range = size.width * 0.6f
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                slide.animateTo(
                                    if (slide.value > 0.5f) 1f else 0f,
                                    spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
                                )
                            }
                        },
                        onDragCancel = {
                            scope.launch { slide.animateTo(if (slide.value > 0.5f) 1f else 0f, spring(stiffness = Spring.StiffnessMedium)) }
                        },
                    ) { change, delta ->
                        change.consume()
                        scope.launch { slide.snapTo((slide.value - delta / range).coerceIn(0f, 1f)) }
                    }
                }.graphicsLayer {
                    // Slides toward the left edge while growing, like pulling the record out of the deck.
                    val grown = 1f + slide.value * VINYL_PULLED_GROWTH
                    translationX = -slide.value * size.width / VINYL_DISC_SIZE_FRACTION * VINYL_PULLED_SHIFT_FRACTION
                    scaleX = grown
                    scaleY = grown
                },
            contentAlignment = Alignment.Center,
        ) {
            // Only the disc turns; the light on it stays where it is.
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle.floatValue }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) { drawRecordGrooves() }
                Box(Modifier.fillMaxSize(VINYL_LABEL_SIZE_FRACTION).clip(CircleShape)) { artwork() }
                Canvas(Modifier.fillMaxSize(VINYL_LABEL_SIZE_FRACTION)) {
                    val r = size.minDimension / 2f
                    drawCircle(Color.Black.copy(alpha = 0.45f), r * 0.98f, style = Stroke(r * 0.035f))
                    drawCircle(Color(0xFFEBEBF0).copy(alpha = 0.55f), r * 0.975f, style = Stroke(r * 0.012f))
                }
            }
            Canvas(Modifier.fillMaxSize()) { drawRecordSheen() }
            Canvas(Modifier.size(9.dp)) {
                drawCircle(Color(0xFF1D1D20))
                drawCircle(Color(0xFFE5E5E7), radius = size.minDimension * 0.27f)
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.855f, size.height * 0.135f)
            // The stylus follows the record as it slides aside and grows.
            val grown = 1f + slide.value * VINYL_PULLED_GROWTH
            val end =
                armEnd.let {
                    Offset(
                        size.width * (0.5f + (it.x - 0.5f) * grown - slide.value * VINYL_PULLED_SHIFT_FRACTION),
                        size.height * (0.5f + (it.y - 0.5f) * grown),
                    )
                }
            drawTonearm(pivot, end, slide.value)
        }
    }
}

private val DeckGrain = List(900) { index -> Offset(((index * 73 + 29) % 997) / 997f, ((index * 137 + 17) % 991) / 991f) }

/** The silver deck: bevelled plate, platter ring, brand mark, power lever and speed slider. */
private fun DrawScope.drawTurntableDeck() {
    val inset = size.minDimension * VINYL_DECK_INSET_FRACTION
    val s = size.minDimension - 2f * inset
    translate(inset, inset) {
        val corner = s * 0.09f
        // A soft shadow under the plate.
        for (i in 6 downTo 1) {
            drawRoundRect(
                Color.Black.copy(alpha = 0.035f),
                Offset(-i * s * 0.004f, i * s * 0.006f),
                Size(s + i * s * 0.008f, s + i * s * 0.008f),
                CornerRadius(corner + i * 2f),
            )
        }
        val plate = Path().apply { addRoundRect(RoundRect(0f, 0f, s, s, CornerRadius(corner))) }
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFFD3D7D9), Color(0xFFA3AAAD), Color(0xFFD9DCDD)), Offset.Zero, Offset(s, s)),
            cornerRadius = CornerRadius(corner),
            size = Size(s, s),
        )
        clipPath(plate) {
            // Brushed grain; fixed positions, so it does not shimmer during playback.
            DeckGrain.forEachIndexed { index, point ->
                drawRect(
                    if (index % 3 == 0) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f),
                    Offset(point.x * s, point.y * s),
                    Size(s * 0.006f, s * 0.0012f),
                )
            }
            drawRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), startY = 0f, endY = s * 0.2f),
                size = Size(s, s * 0.2f),
            )
        }
        drawRoundRect(Color.White.copy(alpha = 0.55f), cornerRadius = CornerRadius(corner), size = Size(s, s), style = Stroke(s * 0.004f))
        drawRoundRect(
            Color.Black.copy(alpha = 0.14f),
            Offset(s * 0.002f, s * 0.002f),
            Size(s * 0.996f, s * 0.996f),
            CornerRadius(corner),
            style = Stroke(s * 0.004f),
        )
        val center = Offset(s / 2f, s / 2f)
        // The platter: a soft halo, a silver bezel and the grey well the record sits in.
        drawCircle(
            Brush.radialGradient(
                0.80f to Color(0x00787F84),
                0.86f to Color(0x47787F84),
                0.92f to Color(0x296E767A),
                1f to Color(0x006E767A),
                center = center,
                radius = s * 0.5f,
            ),
            s * 0.5f,
            center,
        )
        drawCircle(
            Brush.linearGradient(listOf(Color(0xFFF6F7F7), Color(0xFF7A8286), Color(0xFFE9EBEC)), Offset.Zero, Offset(s, s)),
            s * 0.455f,
            center,
        )
        drawCircle(
            Brush.radialGradient(0f to Color(0xFF4A5054), 0.9f to Color(0xFF6A7175), 1f to Color(0xFF8B9296), center = center, radius = s * 0.44f),
            s * 0.438f,
            center,
        )
        // Brand ring, power lever and speed slider, as on a real deck.
        val ringCenter = Offset(s * 0.09f, s * 0.09f)
        drawCircle(Color(0xFF6A7073), s * 0.04f, ringCenter, style = Stroke(s * 0.008f))
        drawCircle(Color(0xFF6A7073), s * 0.014f, ringCenter + Offset(s * 0.012f, s * 0.012f))
        drawRoundRect(Color(0xFF26282B), Offset(s * 0.075f, s * 0.77f), Size(s * 0.036f, s * 0.105f), CornerRadius(s * 0.018f))
        drawRoundRect(Color.White.copy(alpha = 0.12f), Offset(s * 0.078f, s * 0.775f), Size(s * 0.012f, s * 0.09f), CornerRadius(s * 0.006f))
        drawCircle(Color(0xFF4A4E51), s * 0.016f, Offset(s * 0.093f, s * 0.735f))
        drawCircle(Color(0xFF8C9194), s * 0.007f, Offset(s * 0.093f, s * 0.735f))
        drawRoundRect(Color(0xFF35383B), Offset(s * 0.88f, s * 0.755f), Size(s * 0.05f, s * 0.125f), CornerRadius(s * 0.014f))
        drawRoundRect(Color(0xFFC3C8CA), Offset(s * 0.886f, s * 0.805f), Size(s * 0.038f, s * 0.045f), CornerRadius(s * 0.009f))
        repeat(3) { i -> drawRect(Color.White.copy(alpha = 0.35f), Offset(s * 0.935f, s * 0.77f + i * s * 0.03f), Size(s * 0.012f, s * 0.004f)) }
    }
}

/** The black disc: rim, the two bands of grooves and the gaps between tracks. */
private fun DrawScope.drawRecordGrooves() {
    val radius = size.minDimension / 2f
    drawCircle(Color(0xFF0D0D0F), radius)
    drawCircle(Brush.radialGradient(0f to Color(0xFF2B2B2F), 0.55f to Color(0xFF151518), 1f to Color(0xFF222226), radius = radius), radius)
    drawCircle(Color(0xFF969AA0).copy(alpha = 0.40f), radius * 0.99f, style = Stroke(radius * 0.014f))
    drawCircle(Color.Black.copy(alpha = 0.7f), radius * 0.955f, style = Stroke(radius * 0.02f))
    listOf(0.60f to 0.80f, 0.82f to 0.92f).forEach { (from, to) ->
        var r = from
        var step = 0
        while (r < to) {
            drawCircle(
                if (step % 2 == 0) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.055f),
                radius * r,
                style = Stroke(radius * 0.003f),
            )
            r += 0.0085f
            step++
        }
    }
    listOf(0.81f, 0.93f).forEach { r -> drawCircle(Color.Black.copy(alpha = 0.8f), radius * r, style = Stroke(radius * 0.012f)) }
}

/** Two opposed streaks of light across the grooves; drawn apart from the disc so they stay still while it turns. */
private fun DrawScope.drawRecordSheen() {
    val radius = size.minDimension / 2f
    val clear = Color.White.copy(alpha = 0f)
    val sheen =
        Brush.sweepGradient(
            0f to clear,
            0.27f to clear,
            0.32f to Color.White.copy(alpha = 0.15f),
            0.37f to clear,
            0.76f to clear,
            0.82f to Color.White.copy(alpha = 0.22f),
            0.88f to clear,
            1f to clear,
            center = center,
        )
    val inner = radius * 0.58f
    val outer = radius * 0.95f
    drawCircle(sheen, (inner + outer) / 2f, style = Stroke(outer - inner))
}

/** A slender tube on a round base, with a small headshell at the stylus end. */
private fun DrawScope.drawTonearm(
    pivot: Offset,
    end: Offset,
    pulled: Float,
) {
    val m = size.minDimension
    val dx = end.x - pivot.x
    val dy = end.y - pivot.y
    val width = m * 0.017f
    drawLine(Color.Black.copy(alpha = 0.18f), pivot + Offset(m * 0.012f, m * 0.016f), end + Offset(m * 0.012f, m * 0.016f), width * 0.95f, StrokeCap.Round)
    val deck = 1f - pulled
    drawCircle(Color.Black.copy(alpha = 0.18f * deck), m * 0.082f, pivot)
    drawCircle(
        Brush.linearGradient(listOf(Color(0xFFF3F4F4), Color(0xFF8E9599)), pivot - Offset(m * 0.08f, m * 0.08f), pivot + Offset(m * 0.08f, m * 0.08f)),
        m * 0.078f,
        pivot,
        alpha = deck,
    )
    drawCircle(Brush.radialGradient(listOf(Color(0xFF202225), Color(0xFF0C0C0E)), pivot, m * 0.062f), m * 0.062f, pivot, alpha = deck)
    drawCircle(Color.White.copy(alpha = 0.18f * deck), m * 0.062f, pivot, style = Stroke(m * 0.004f))
    // Off the deck the base is a large frosted disc with a thin rim, lit from the top left.
    if (pulled > 0f) {
        drawCircle(Color.White.copy(alpha = 0.07f * pulled), m * 0.17f, pivot + Offset(0f, m * 0.02f))
        drawCircle(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.3f * pulled), Color.White.copy(alpha = 0.03f * pulled)),
                pivot - Offset(m * 0.17f, m * 0.17f),
                pivot + Offset(m * 0.17f, m * 0.17f),
            ),
            m * 0.17f,
            pivot + Offset(0f, m * 0.02f),
            style = Stroke(m * 0.004f),
        )
    }
    drawLine(Color(0xFF3C3F43), pivot, end, width * 1.5f, StrokeCap.Round)
    drawLine(
        Brush.linearGradient(listOf(Color(0xFF8D9296), Color(0xFFF5F6F6), Color(0xFFA9AEB1)), Offset(pivot.x + width, pivot.y), Offset(pivot.x - width, pivot.y)),
        pivot,
        end,
        width,
        StrokeCap.Round,
    )
    val length = hypot(dx, dy).coerceAtLeast(1f)
    val ux = dx / length
    val uy = dy / length
    drawLine(Color(0xFF1B1C1E), pivot + Offset(ux * m * 0.03f, uy * m * 0.03f), pivot + Offset(ux * m * 0.075f, uy * m * 0.075f), width * 1.9f, StrokeCap.Butt)
    drawLine(Color(0xFF1B1C1E), end - Offset(ux * m * 0.09f, uy * m * 0.09f), end - Offset(ux * m * 0.045f, uy * m * 0.045f), width * 1.9f, StrokeCap.Butt)
    rotate(atan2(dy, dx) * 180f / PI.toFloat() + 20f, pivot = end) {
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF3A3D41), Color(0xFF17181A)), end.y - m * 0.02f, end.y + m * 0.02f),
            Offset(end.x - m * 0.055f, end.y - m * 0.017f),
            Size(m * 0.07f, m * 0.034f),
            CornerRadius(m * 0.01f),
        )
        drawRoundRect(Color(0xFF8F9498), Offset(end.x - m * 0.01f, end.y - m * 0.012f), Size(m * 0.028f, m * 0.024f), CornerRadius(m * 0.006f))
    }
    drawCircle(
        Brush.linearGradient(listOf(Color(0xFFC9CDD0), Color(0xFF5B6165)), pivot - Offset(m * 0.03f, m * 0.03f), pivot + Offset(m * 0.03f, m * 0.03f)),
        m * 0.026f,
        pivot,
    )
    drawCircle(Color(0xFF161618), m * 0.011f, pivot)
}

/** The view model is sampled only while the player is active; controls remain in the host layout. */
@Composable
internal fun PlayerVinylArtwork(
    viewModel: PlayerViewModel,
    duration: Long,
    displaysPlayingSong: Boolean,
    isPlaying: Boolean,
    currentUrl: String?,
    nextUrl: String?,
    artworkProgress: () -> Float,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val contentActive = LocalPlayerContentActive.current
    val positionActive = LocalPlayerPositionActive.current
    val position by viewModel.currentPosition.collectWhilePlayerActive(positionActive)
    val loading by viewModel.isPlaybackLoading.collectWhilePlayerActive(contentActive)
    VinylRecord(
        progress = if (duration > 0 && displaysPlayingSong) position.toFloat() / duration else 0f,
        isPlaying = isPlaying && !loading,
        visible = visible && contentActive && positionActive && LocalPlayerEffectsAllowed.current && !Settings.shared.glassLightMode,
        modifier = modifier,
    ) {
        CrossfadeArtwork(
            animate = LocalPlayerBackgroundAnimating.current && Settings.shared.playerArtworkTransitions,
            currentUrl = currentUrl,
            nextUrl = nextUrl,
            progress = artworkProgress,
            contentDescription = stringResource(Res.string.album_art),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
    }
}
