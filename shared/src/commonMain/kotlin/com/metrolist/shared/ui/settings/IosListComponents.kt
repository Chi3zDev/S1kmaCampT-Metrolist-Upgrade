package com.metrolist.shared.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.LiquidGlassSurface
import com.metrolist.shared.ui.components.glassCardBorder
import com.metrolist.shared.ui.components.glassCardColor
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlin.math.absoluteValue

private val IosBadgePalette =
    listOf(
        Color(0xFF3D8BFD),
        Color(0xFF34C77B),
        Color(0xFFFF8A3D),
        Color(0xFFE5484D),
        Color(0xFF8E6CEF),
        Color(0xFF14B8C4),
        Color(0xFFF2B01E),
        Color(0xFF6B7280),
        Color(0xFFEC4899),
    )

/** Stable badge color for a row, so the same page keeps the same color across screens. */
fun iosBadgeColor(key: String): Color = IosBadgePalette[key.hashCode().absoluteValue % IosBadgePalette.size]

/** Rounded inset container that clips its rows into one grouped list. */
@Composable
fun IosListGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val border = glassCardBorder()
    LiquidGlassSurface(
        radius = 14.dp,
        modifier = modifier.fillMaxWidth().clip(shape).then(if (border != null) Modifier.border(border, shape) else Modifier),
    ) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

/** One grouped-list row: colored icon badge, title, optional detail text and a chevron. */
@Composable
fun IosListRow(
    title: String,
    icon: ImageVector,
    badgeColor: Color,
    showDivider: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val restColor = glassCardColor(MaterialTheme.colorScheme.surfaceContainer)
    val rowColor = if (pressed) MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = restColor.alpha) else restColor
    val containerColor by animateColorAsState(rowColor, label = "iosListRow")
    Column(modifier.fillMaxWidth().background(containerColor)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(interactionSource = interactionSource, indication = ripple(), onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(badgeColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
            }
            Icon(
                MetrolistIcons.Outlined.ChevronRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 62.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

/** Corner radius of a grouped settings card. */
val IosGroupRadius: Dp = 26.dp

/**
 * The hairline between two rows of a grouped settings card. It starts [inset] in from the edge, where the text begins, and the
 * rest of its height is painted in [rowColor] so it never shows the page behind.
 */
@Composable
fun IosInsetDivider(
    rowColor: Color,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
) {
    Box(modifier.fillMaxWidth().height(0.5.dp).background(rowColor)) {
        Box(Modifier.padding(start = inset).fillMaxSize().background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)))
    }
}

/**
 * The top bar of a settings sub page: a round back button, the title centred and the page's [actions] at the end.
 * [backModifier] lets the caller add focus handling for TV.
 */
@Composable
fun IosSettingsTopBar(
    title: String,
    onBack: () -> Unit,
    backDescription: String,
    containerColor: Color,
    modifier: Modifier = Modifier,
    backModifier: Modifier = Modifier,
    showBack: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Box(
        modifier
            .fillMaxWidth()
            .background(containerColor)
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(64.dp)
            .padding(horizontal = 12.dp),
    ) {
        if (showBack) {
            Box(
                backModifier
                    .align(Alignment.CenterStart)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(MetrolistIcons.Filled.ChevronLeft, contentDescription = backDescription, modifier = Modifier.size(28.dp))
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 56.dp),
        )
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** The small up and down chevrons iOS shows after the value of a picker row. */
@Composable
fun IosPickerChevrons(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(MetrolistIcons.Outlined.KeyboardArrowUp, null, tint = tint, modifier = Modifier.size(16.dp))
        Icon(MetrolistIcons.Outlined.KeyboardArrowDown, null, tint = tint, modifier = Modifier.size(16.dp).offset(y = (-6).dp))
    }
}
