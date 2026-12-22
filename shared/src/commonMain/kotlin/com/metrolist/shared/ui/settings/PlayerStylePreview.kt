/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.player_type_carousel
import com.metrolist.shared.generated.resources.player_type_classic
import com.metrolist.shared.generated.resources.player_type_glass_card
import com.metrolist.shared.generated.resources.player_type_modern
import com.metrolist.shared.generated.resources.player_type_vinyl
import com.metrolist.shared.generated.resources.player_type_vintage
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.glassCardColor
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private fun PlayerType.label(): StringResource =
    when (this) {
        PlayerType.MODERN -> Res.string.player_type_modern
        PlayerType.VINTAGE -> Res.string.player_type_vintage
        PlayerType.CLASSIC -> Res.string.player_type_classic
        PlayerType.VINYL -> Res.string.player_type_vinyl
        PlayerType.GLASS_CARD -> Res.string.player_type_glass_card
        PlayerType.CAROUSEL -> Res.string.player_type_carousel
    }

/**
 * A miniature of the player layout the user picked, drawn from the current theme colors. It is a schematic of the layout, not a
 * screenshot, and it cross-fades when the player type changes.
 */
@Composable
fun PlayerStylePreview(modifier: Modifier = Modifier) {
    val type = Settings.shared.playerType
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(IosGroupRadius))
                .background(glassCardColor(scheme.surfaceContainer))
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(targetState = type, label = "playerStylePreview") { shown ->
                PlayerPhoneMock(shown, scheme.primary, scheme.onSurface, scheme.surface)
            }
        }
        Text(
            stringResource(type.label()),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlayerPhoneMock(
    type: PlayerType,
    accent: Color,
    ink: Color,
    surface: Color,
) {
    Box(
        Modifier
            .size(width = 136.dp, height = 236.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(surface)
            .border(1.5.dp, ink.copy(alpha = 0.25f), RoundedCornerShape(22.dp)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.38f), surface)))
            when (type) {
                PlayerType.MODERN -> drawModern(accent, ink)
                PlayerType.VINTAGE -> drawVintage(accent, ink)
                PlayerType.CLASSIC -> drawClassic(accent, ink)
                PlayerType.VINYL -> drawVinyl(accent, ink)
                PlayerType.GLASS_CARD -> drawGlassCard(accent, ink)
                PlayerType.CAROUSEL -> drawCarousel(accent, ink)
            }
        }
    }
}

private fun DrawScope.art(
    topLeft: Offset,
    side: Float,
    radius: Float,
    accent: Color,
    alpha: Float = 1f,
) {
    drawRoundRect(
        Brush.linearGradient(
            listOf(accent.copy(alpha = alpha), accent.copy(alpha = alpha * 0.55f)),
            start = topLeft,
            end = Offset(topLeft.x + side, topLeft.y + side),
        ),
        topLeft,
        Size(side, side),
        CornerRadius(radius),
    )
}

private fun DrawScope.titleLines(
    y: Float,
    ink: Color,
    centered: Boolean,
) {
    val x = if (centered) size.width * 0.25f else size.width * 0.12f
    drawRoundRect(ink.copy(alpha = 0.85f), Offset(x, y), Size(size.width * 0.5f, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
    drawRoundRect(
        ink.copy(alpha = 0.4f),
        Offset(if (centered) size.width * 0.33f else x, y + 12.dp.toPx()),
        Size(size.width * 0.34f, 5.dp.toPx()),
        CornerRadius(3.dp.toPx()),
    )
}

private fun DrawScope.slider(
    y: Float,
    accent: Color,
    ink: Color,
) {
    val left = size.width * 0.12f
    val width = size.width * 0.76f
    val h = 4.dp.toPx()
    drawRoundRect(ink.copy(alpha = 0.2f), Offset(left, y), Size(width, h), CornerRadius(h))
    drawRoundRect(accent, Offset(left, y), Size(width * 0.4f, h), CornerRadius(h))
    drawCircle(accent, 4.dp.toPx(), Offset(left + width * 0.4f, y + h / 2))
}

private fun DrawScope.controls(
    y: Float,
    accent: Color,
    ink: Color,
    roundedPlay: Boolean = false,
) {
    val cx = size.width / 2
    val gap = size.width * 0.24f
    drawCircle(ink.copy(alpha = 0.5f), 6.dp.toPx(), Offset(cx - gap, y))
    drawCircle(ink.copy(alpha = 0.5f), 6.dp.toPx(), Offset(cx + gap, y))
    val play = 15.dp.toPx()
    if (roundedPlay) {
        drawRoundRect(accent, Offset(cx - play, y - play), Size(play * 2, play * 2), CornerRadius(10.dp.toPx()))
    } else {
        drawCircle(accent, play, Offset(cx, y))
    }
}

private fun DrawScope.drawModern(
    accent: Color,
    ink: Color,
) {
    val side = size.width * 0.78f
    art(Offset((size.width - side) / 2, size.height * 0.1f), side, 18.dp.toPx(), accent)
    titleLines(size.height * 0.1f + side + 14.dp.toPx(), ink, centered = true)
    slider(size.height * 0.78f, accent, ink)
    controls(size.height * 0.89f, accent, ink, roundedPlay = true)
}

private fun DrawScope.drawVintage(
    accent: Color,
    ink: Color,
) {
    val side = size.width * 0.62f
    art(Offset((size.width - side) / 2, size.height * 0.1f), side, 6.dp.toPx(), accent)
    titleLines(size.height * 0.1f + side + 16.dp.toPx(), ink, centered = false)
    slider(size.height * 0.76f, accent, ink)
    controls(size.height * 0.88f, accent, ink)
}

private fun DrawScope.drawClassic(
    accent: Color,
    ink: Color,
) {
    drawRect(
        Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0f)), startY = 0f, endY = size.height * 0.55f),
        size = Size(size.width, size.height * 0.55f),
    )
    titleLines(size.height * 0.6f, ink, centered = false)
    slider(size.height * 0.76f, accent, ink)
    controls(size.height * 0.88f, accent, ink)
}

private fun DrawScope.drawVinyl(
    accent: Color,
    ink: Color,
) {
    val center = Offset(size.width / 2, size.height * 0.33f)
    val radius = size.width * 0.4f
    drawCircle(Color(0xFF151515), radius, center)
    for (i in 1..4) {
        drawCircle(Color.White.copy(alpha = 0.1f), radius * (1f - i * 0.14f), center, style = Stroke(0.8.dp.toPx()))
    }
    drawCircle(accent, radius * 0.34f, center)
    drawCircle(Color(0xFF151515), radius * 0.07f, center)
    drawLine(
        ink.copy(alpha = 0.7f),
        Offset(size.width * 0.9f, size.height * 0.05f),
        Offset(size.width * 0.66f, size.height * 0.3f),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round,
    )
    titleLines(size.height * 0.62f, ink, centered = true)
    slider(size.height * 0.78f, accent, ink)
    controls(size.height * 0.89f, accent, ink)
}

private fun DrawScope.drawGlassCard(
    accent: Color,
    ink: Color,
) {
    drawCircle(accent.copy(alpha = 0.6f), size.width * 0.35f, Offset(size.width * 0.28f, size.height * 0.22f))
    drawCircle(accent.copy(alpha = 0.35f), size.width * 0.3f, Offset(size.width * 0.78f, size.height * 0.34f))
    val top = size.height * 0.46f
    drawRoundRect(
        ink.copy(alpha = 0.12f),
        Offset(size.width * 0.07f, top),
        Size(size.width * 0.86f, size.height * 0.47f),
        CornerRadius(18.dp.toPx()),
    )
    drawRoundRect(
        ink.copy(alpha = 0.3f),
        Offset(size.width * 0.07f, top),
        Size(size.width * 0.86f, size.height * 0.47f),
        CornerRadius(18.dp.toPx()),
        style = Stroke(1.dp.toPx()),
    )
    titleLines(top + 14.dp.toPx(), ink, centered = false)
    slider(size.height * 0.72f, accent, ink)
    controls(size.height * 0.84f, accent, ink)
}

private fun DrawScope.drawCarousel(
    accent: Color,
    ink: Color,
) {
    val side = size.width * 0.54f
    val top = size.height * 0.12f
    val small = side * 0.78f
    art(Offset(-small * 0.45f, top + (side - small) / 2), small, 12.dp.toPx(), accent, alpha = 0.55f)
    art(Offset(size.width - small * 0.55f, top + (side - small) / 2), small, 12.dp.toPx(), accent, alpha = 0.55f)
    art(Offset((size.width - side) / 2, top), side, 16.dp.toPx(), accent)
    titleLines(top + side + 16.dp.toPx(), ink, centered = true)
    slider(size.height * 0.78f, accent, ink)
    controls(size.height * 0.89f, accent, ink)
}
