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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.dismiss
import com.metrolist.shared.generated.resources.help_title
import com.metrolist.shared.generated.resources.home_help_bubble
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/**
 * Round help button for the top of Home. Until it is dismissed or used once, a speech bubble points at it and
 * the button pulses and wiggles so a new user notices it; afterwards only the quiet button stays.
 * [animate] switches the attention motion off on low-power or hidden screens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeHelpEntry(
    onClick: () -> Unit,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    var bubbleVisible by remember { mutableStateOf(!Settings.shared.homeHelpBubbleDismissed) }
    val dismissBubble = {
        bubbleVisible = false
        Settings.shared.homeHelpBubbleDismissed = true
    }
    val bubbleColor = MaterialTheme.colorScheme.primaryContainer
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

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = bubbleVisible,
            modifier = Modifier.weight(1f, fill = false),
            enter = fadeIn() + scaleIn(transformOrigin = TransformOrigin(1f, 0.5f)),
            exit = fadeOut() + scaleOut(transformOrigin = TransformOrigin(1f, 0.5f)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = {
                        dismissBubble()
                        onClick()
                    },
                    modifier = Modifier.weight(1f, fill = false),
                    shape = RoundedCornerShape(18.dp),
                    color = bubbleColor,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
                Box(
                    Modifier
                        .offset(x = (-7).dp)
                        .size(10.dp)
                        .rotate(45f)
                        .background(bubbleColor, RoundedCornerShape(2.dp)),
                )
            }
        }
        Box(Modifier.padding(start = 2.dp), contentAlignment = Alignment.Center) {
            if (ring != null) {
                Box(
                    Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            val progress = ring.value
                            val scale = 1f + progress * 0.7f
                            scaleX = scale
                            scaleY = scale
                            alpha = (1f - progress) * 0.45f
                        }.background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
            Surface(
                onClick = {
                    dismissBubble()
                    onClick()
                },
                modifier =
                    Modifier
                        .size(44.dp)
                        .graphicsLayer { rotationZ = wiggle?.value ?: 0f },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.QuestionMark,
                        contentDescription = stringResource(Res.string.help_title),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}
