package com.metrolist.shared.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings

/** True only when the Android host has successfully loaded a background behind its pages. */
val LocalAppBackgroundVisible = compositionLocalOf { false }

internal fun pageBackgroundColor(
    fallback: Color,
    imageReady: Boolean,
): Color = if (imageReady) Color.Transparent else fallback

@Composable
fun appPageBackground(fallback: Color): Color = pageBackgroundColor(fallback, LocalAppBackgroundVisible.current)

internal fun topBarBackgroundColor(
    fallback: Color,
    imageReady: Boolean,
    glassReady: Boolean,
): Color = if (imageReady && glassReady) fallback.copy(alpha = 0.82f) else fallback

/** Keep the opaque toolbar if the requested glass renderer cannot be initialized. */
@Composable
fun appTopBarBackground(fallback: Color): Color =
    topBarBackgroundColor(fallback, LocalAppBackgroundVisible.current, liquidGlassBackdropReady())

/** Highlights remain luminous in both themes; use only a subtle tinted lower edge. */
fun glassEdgeColors(
    surface: Color,
    onSurface: Color,
    outline: Color,
    clear: Boolean,
): Pair<Color, Color> =
    if (surface.luminance() >= 0.5f) {
        Color.White.copy(alpha = if (clear) 0.72f else 0.54f) to outline.copy(alpha = 0.16f)
    } else {
        onSurface.copy(alpha = if (clear) 0.38f else 0.25f) to outline.copy(alpha = 0.15f)
    }

@Composable
fun glassEdgeBrush(clear: Boolean = false): Brush {
    val colors = MaterialTheme.colorScheme
    val (highlight, edge) = glassEdgeColors(colors.surface, colors.onSurface, colors.outlineVariant, clear)
    // Light catches the top left and bottom right corners of the glass and fades along the sides, like the rim of a lens.
    return remember(highlight, edge) {
        Brush.linearGradient(
            0f to highlight,
            0.3f to edge,
            0.7f to edge,
            1f to highlight.copy(alpha = highlight.alpha * 0.8f),
        )
    }
}

internal fun glassListMaterialEnabled(
    liquidGlassTheme: Boolean,
    floatingGlass: Boolean,
    glassCards: Boolean,
): Boolean = liquidGlassTheme || (floatingGlass && glassCards)

/** Translucent decoration only: list items do not capture or blur the backdrop. */
@Composable
fun glassCardColor(fallback: Color): Color {
    val settings = Settings.shared
    if (settings.liquidGlassTheme && !liquidGlassBackdropReady()) return fallback
    if (!glassListMaterialEnabled(settings.liquidGlassTheme, settings.glassNavigation, settings.glassCards)) return fallback
    val multiplier =
        when (settings.glassStyle) {
            "FROSTED" -> 0.85f
            "CLEAR" -> 0.4f
            else -> 0.62f
        }
    return MaterialTheme.colorScheme.surfaceContainer.copy(alpha = (settings.glassTintStrength / 100f * multiplier).coerceIn(0.2f, 0.9f))
}

@Composable
fun glassCardBorder(): BorderStroke? {
    val settings = Settings.shared
    if (settings.liquidGlassTheme && !liquidGlassBackdropReady()) return null
    if (!glassListMaterialEnabled(settings.liquidGlassTheme, settings.glassNavigation, settings.glassCards)) return null
    return BorderStroke(1.dp, glassEdgeBrush(settings.glassStyle == "CLEAR"))
}

/**
 * The [glassCardBorder] rim for a card that is split into separate (often lazy) rows: every row draws only its own part
 * of the outline, so the rows read as one bordered card.
 */
@Composable
fun Modifier.glassGroupBorder(
    first: Boolean,
    last: Boolean,
    radius: Dp,
): Modifier {
    val border = glassCardBorder() ?: return this
    val colors = MaterialTheme.colorScheme
    val (highlight, edge) =
        glassEdgeColors(colors.surface, colors.onSurface, colors.outlineVariant, Settings.shared.glassStyle == "CLEAR")
    val brush =
        remember(border, highlight, edge, first, last) {
            when {
                first && last -> border.brush
                first -> Brush.linearGradient(0f to highlight, 0.6f to edge, 1f to edge)
                last -> Brush.linearGradient(0f to edge, 0.4f to edge, 1f to highlight.copy(alpha = highlight.alpha * 0.8f))
                else -> SolidColor(edge)
            }
        }
    return drawWithContent {
        drawContent()
        val stroke = border.width.toPx()
        val corner = radius.toPx()
        // Edges shared with a neighbouring row are pushed outside the clip so only the sides remain.
        val top = if (first) stroke / 2 else -corner * 2
        val bottom = if (last) size.height - stroke / 2 else size.height + corner * 2
        clipRect {
            drawRoundRect(
                brush = brush,
                topLeft = Offset(stroke / 2, top),
                size = Size(size.width - stroke, bottom - top),
                cornerRadius = CornerRadius(corner),
                style = Stroke(stroke),
            )
        }
    }
}

@Composable
fun Modifier.glassListCard(): Modifier {
    val border = glassCardBorder() ?: return this
    val shape = RoundedCornerShape(12.dp)
    return this.background(glassCardColor(Color.Transparent), shape).border(border, shape)
}
