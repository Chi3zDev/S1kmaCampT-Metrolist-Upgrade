package com.metrolist.android.recap

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.recap_ready_action
import com.metrolist.shared.generated.resources.recap_ready_title
import com.metrolist.shared.generated.resources.recap_story_title
import com.metrolist.shared.generated.resources.recap_title
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LocalThemeGlassBackdrop
import com.metrolist.shared.ui.components.glassCardBorder
import com.metrolist.shared.ui.components.glassCardColor
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun RecapEntry(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth()) {
        LocalThemeGlassBackdrop.current?.Background(radius = 24.dp, modifier = Modifier.matchParentSize())
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = glassCardColor(MaterialTheme.colorScheme.secondaryContainer)),
            border = glassCardBorder(),
        ) {
            Text(
                text = stringResource(Res.string.recap_title),
                modifier = Modifier.padding(20.dp),
                style = MaterialTheme.typography.titleMedium,
                color =
                    if (Settings.shared.liquidGlassTheme || (Settings.shared.glassNavigation && Settings.shared.glassCards)) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
            )
        }
    }
}

/** Home card shown when an automatic monthly or yearly recap has been prepared and not opened yet. */
@Composable
fun RecapReadyCard(
    recap: AutoRecap,
    onClick: () -> Unit,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val label = remember(recap, locale) { recap.label(locale) }
    val pulse =
        if (animate) {
            rememberInfiniteTransition(label = "recapReady")
                .animateFloat(1f, 1.18f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "recapReadyPulse")
        } else {
            null
        }
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF6A3DE8), Color(0xFFE8503D))))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(
                MetrolistIcons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = Color.White,
                modifier =
                    Modifier.size(32.dp).graphicsLayer {
                        val scale = pulse?.value ?: 1f
                        scaleX = scale
                        scaleY = scale
                    },
            )
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.recap_ready_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    stringResource(Res.string.recap_story_title, label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                )
                Text(
                    stringResource(Res.string.recap_ready_action),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }
            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White)
        }
    }
}
