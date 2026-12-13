package com.metrolist.android.ui.player

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.utils.shareImage
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.player_share_style_blur
import com.metrolist.shared.generated.resources.player_share_style_clear
import com.metrolist.shared.generated.resources.player_share_style_flat
import com.metrolist.shared.generated.resources.player_share_style_frosted
import com.metrolist.shared.generated.resources.player_share_style_title
import com.metrolist.shared.generated.resources.preview
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.statistics_share_failed
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.LiquidGlassButton
import com.metrolist.shared.ui.components.LiquidGlassChip
import com.metrolist.shared.ui.components.LiquidGlassIconButton
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** A full-screen page that previews the player image in each surface style before it is shared. */
@Composable
internal fun PlayerSharePage(
    request: MusicShareRequest,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareLabel = stringResource(Res.string.share)
    var surface by remember { mutableStateOf(MusicShareSurface.BLUR) }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(surface) {
        image = null
        failed = false
        try {
            image = renderMusicSharePoster(context, request.song, request.positionMs, request.durationMs, request.playing, surface)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            failed = true
        }
    }
    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LiquidGlassIconButton(onClick = onDismiss, enabled = !busy) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                    Text(stringResource(Res.string.player_share_style_title), style = MaterialTheme.typography.headlineSmall)
                }
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxHeight().aspectRatio(1080f / 1920f).clip(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                        image?.let { Image(it, stringResource(Res.string.preview), Modifier.fillMaxSize()) }
                        if (image == null && !failed) ContainedLoadingIndicator()
                    }
                }
                if (failed) Text(stringResource(Res.string.statistics_share_failed), color = MaterialTheme.colorScheme.error)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MusicShareSurface.entries.forEach { option ->
                        LiquidGlassChip(
                            selected = surface == option,
                            enabled = !busy,
                            onClick = { surface = option },
                            label = {
                                Text(
                                    stringResource(
                                        when (option) {
                                            MusicShareSurface.BLUR -> Res.string.player_share_style_blur
                                            MusicShareSurface.CLEAR -> Res.string.player_share_style_clear
                                            MusicShareSurface.FLAT -> Res.string.player_share_style_flat
                                            MusicShareSurface.FROSTED -> Res.string.player_share_style_frosted
                                        },
                                    ),
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                }
                LiquidGlassButton(
                    enabled = image != null && !busy,
                    onClick = {
                        val ready = image ?: return@LiquidGlassButton
                        busy = true
                        scope.launch {
                            try {
                                shareImage(context, ready, shareLabel)
                                onDismiss()
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                failed = true
                            } finally {
                                busy = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(Res.string.share)) }
            }
        }
    }
}
