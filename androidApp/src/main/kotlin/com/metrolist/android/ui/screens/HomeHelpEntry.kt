/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.metrolist.android.ui.component.TopBarIconButton
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.dismiss
import com.metrolist.shared.generated.resources.help_title
import com.metrolist.shared.generated.resources.home_help_bubble
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import io.github.neoruaa.glasmio.glass.render.backdrops.LayerBackdrop
import org.jetbrains.compose.resources.stringResource

/**
 * Help button for the Home top bar. Until it is dismissed or used once, a speech bubble floats under it and the
 * button pulses and wiggles so a new user notices it; the bubble is a popup, so it never takes space from Home.
 * [animate] switches the attention motion off on low-power or hidden screens, and [bubbleAllowed] keeps the
 * bubble away from other screens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeHelpTopBarButton(
    onClick: () -> Unit,
    floating: Boolean,
    glass: Boolean,
    glasmioBackdrop: LayerBackdrop?,
    animate: Boolean,
    bubbleAllowed: Boolean,
) {
    var bubbleVisible by remember { mutableStateOf(!Settings.shared.homeHelpBubbleDismissed) }
    val dismissBubble = {
        bubbleVisible = false
        Settings.shared.homeHelpBubbleDismissed = true
    }
    val attention = animate && bubbleVisible
    val transition = if (attention) rememberInfiniteTransition(label = "homeHelpAttention") else null
    val ring =
        transition?.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1800, easing = LinearOutSlowInEasing), RepeatMode.Restart),
            label = "homeHelpRing",
        )
    val wiggle =
        transition?.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec =
                infiniteRepeatable(
                    keyframes {
                        durationMillis = 3600
                        0f at 0
                        0f at 2200
                        -16f at 2400
                        14f at 2600
                        -10f at 2800
                        8f at 3000
                        0f at 3200
                    },
                    RepeatMode.Restart,
                ),
            label = "homeHelpWiggle",
        )
    val gap = with(LocalDensity.current) { 6.dp.roundToPx() }
    val below =
        remember(gap) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ) = IntOffset(
                    (anchorBounds.right - popupContentSize.width).coerceAtLeast(0),
                    anchorBounds.bottom + gap,
                )
            }
        }

    Box(contentAlignment = Alignment.Center) {
        if (ring != null) {
            Box(
                Modifier
                    .size(40.dp)
                    .graphicsLayer {
                        val progress = ring.value
                        val scale = 1f + progress * 0.7f
                        scaleX = scale
                        scaleY = scale
                        alpha = (1f - progress) * 0.45f
                    }.background(MaterialTheme.colorScheme.primary, CircleShape),
            )
        }
        TopBarIconButton(
            onClick = {
                dismissBubble()
                onClick()
            },
            floating = floating,
            glass = glass,
            glasmioBackdrop = glasmioBackdrop,
            modifier = Modifier.graphicsLayer { rotationZ = wiggle?.value ?: 0f },
        ) {
            Icon(
                imageVector = MetrolistIcons.Filled.QuestionMark,
                contentDescription = stringResource(Res.string.help_title),
                modifier = Modifier.size(24.dp),
            )
        }
        if (bubbleAllowed) {
            Popup(popupPositionProvider = below, properties = PopupProperties(focusable = false, clippingEnabled = false)) {
                AnimatedVisibility(
                    visible = bubbleVisible,
                    enter = fadeIn() + scaleIn(transformOrigin = TransformOrigin(1f, 0f)),
                    exit = fadeOut() + scaleOut(transformOrigin = TransformOrigin(1f, 0f)),
                ) {
                    val bubbleColor = MaterialTheme.colorScheme.primaryContainer
                    Column(horizontalAlignment = Alignment.End) {
                        Box(
                            Modifier
                                .padding(end = 20.dp)
                                .size(10.dp)
                                .rotate(45f)
                                .background(bubbleColor, RoundedCornerShape(2.dp)),
                        )
                        Surface(
                            onClick = {
                                dismissBubble()
                                onClick()
                            },
                            modifier = Modifier.offset(y = (-5).dp).widthIn(max = 260.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = bubbleColor,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shadowElevation = 6.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(Res.string.home_help_bubble),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Icon(
                                    imageVector = MetrolistIcons.Outlined.Close,
                                    contentDescription = stringResource(Res.string.dismiss),
                                    modifier =
                                        Modifier
                                            .padding(start = 4.dp)
                                            .size(28.dp)
                                            .clickable(onClick = dismissBubble)
                                            .padding(6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
