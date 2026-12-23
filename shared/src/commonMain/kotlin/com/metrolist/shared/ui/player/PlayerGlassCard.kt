package com.metrolist.shared.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.glassEdgeBrush

internal enum class PlayerPanelStyle { NONE, SOLID, GLASS }

/** The Glass Card player lays its controls straight on the backdrop, so no style draws a panel. */
@Suppress("UNUSED_PARAMETER")
internal fun playerPanelStyle(
    playerType: PlayerType,
    glassEnabled: Boolean,
    playerEnabled: Boolean,
    lyricsVisible: Boolean,
): PlayerPanelStyle = PlayerPanelStyle.NONE

/** The player uses the selected material without introducing another backdrop blur. */
internal fun playerGlassOpacity(
    style: String,
    tintPercent: Float,
): Float {
    val strength = (tintPercent / 100f).coerceIn(0f, 1f)
    val material =
        when (style) {
            "CLEAR" -> 0.30f
            "FROSTED" -> 0.64f
            else -> 0.47f
        }
    return (0.38f + material * strength).coerceIn(0.38f, 0.90f)
}

/** A tinted surface with no additional backdrop capture or blur. */
@Composable
internal fun Modifier.playerGlassCard(
    contentColor: Color,
    glass: Boolean = true,
): Modifier {
    val settings = Settings.shared
    val roundness = settings.glassCornerRoundness.coerceIn(0f, 100f)
    val radius = (12f + roundness * 0.28f).dp
    val material = LocalPlayerGlassMaterial.current
    if (glass && material != null) return this.then(material.cardModifier(0.dp, 0.dp, radius, contentColor))
    val shape = RoundedCornerShape(radius)
    val lightText = contentColor.luminance() > 0.5f
    if (!glass) {
        // Flat is an opaque tonal sheet, so it stays clearly different from the translucent glass card.
        val primary = MaterialTheme.colorScheme.primary
        val sheet = if (lightText) lerp(Color.Black, primary, 0.18f) else lerp(Color.White, primary, 0.1f)
        return this.background(sheet.copy(alpha = 0.95f), shape)
    }
    // Without the native glass material: a light veil over a thin contrast scrim, with a bright rim.
    val veil = if (lightText) Color.White else Color.Black
    val scrim = if (lightText) Color.Black else Color.White
    val scrimAlpha = playerGlassOpacity(settings.glassStyle, settings.glassTintStrength) * 0.55f
    return this
        .background(scrim.copy(alpha = scrimAlpha), shape)
        .background(Brush.linearGradient(listOf(veil.copy(alpha = 0.22f), veil.copy(alpha = 0.05f))), shape)
        .border(1.dp, glassEdgeBrush(settings.glassStyle == "CLEAR"), shape)
}

/** Leaves the player's header and queue controls outside the floating card. */
@Composable
internal fun Modifier.portraitPlayerGlassCard(
    contentColor: Color,
    topInset: androidx.compose.ui.unit.Dp,
    bottomInset: androidx.compose.ui.unit.Dp,
    glass: Boolean,
): Modifier {
    val settings = Settings.shared
    val radius = (12f + settings.glassCornerRoundness.coerceIn(0f, 100f) * 0.28f).dp
    val material = LocalPlayerGlassMaterial.current
    if (glass && material != null) return this.then(material.cardModifier(topInset, bottomInset, radius, contentColor))
    val base =
        if (glass) {
            if (contentColor.luminance() > 0.5f) Color.Black else Color.White
        } else {
            lerp(Color.Black, MaterialTheme.colorScheme.primary, 0.08f)
        }
    val opacity = if (glass) playerGlassOpacity(settings.glassStyle, settings.glassTintStrength) else 0.86f
    val edgeBrush = glassEdgeBrush(settings.glassStyle == "CLEAR")
    return this.drawBehind {
        val top = topInset.toPx().coerceIn(0f, size.height)
        val height = (size.height - top - bottomInset.toPx()).coerceAtLeast(0f)
        if (height > 0f) {
            val bounds =
                androidx.compose.ui.geometry
                    .Size(size.width, height)
            val origin =
                androidx.compose.ui.geometry
                    .Offset(0f, top)
            val corners =
                androidx.compose.ui.geometry
                    .CornerRadius(radius.toPx())
            drawRoundRect(
                Brush.verticalGradient(listOf(base.copy(alpha = opacity), base.copy(alpha = opacity * 0.78f))),
                topLeft = origin,
                size = bounds,
                cornerRadius = corners,
            )
            if (glass) {
                drawRoundRect(
                    edgeBrush,
                    topLeft = origin,
                    size = bounds,
                    cornerRadius = corners,
                    style =
                        androidx.compose.ui.graphics.drawscope
                            .Stroke(1.dp.toPx()),
                )
            }
        }
    }
}
