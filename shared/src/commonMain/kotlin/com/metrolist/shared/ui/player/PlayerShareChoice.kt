/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.player_share_view
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.share_song
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.settings.IosListGroup
import com.metrolist.shared.ui.settings.IosListRow
import com.metrolist.shared.ui.settings.iosBadgeColor
import org.jetbrains.compose.resources.stringResource

/** Asks whether the song link or the picture of the player is shared, so the picture is found from the Share button. */
@Composable
internal fun PlayerShareChoice(
    onShareSong: () -> Unit,
    onSharePlayerView: () -> Unit,
    onDismiss: () -> Unit,
) {
    val songTitle = stringResource(Res.string.share_song)
    val viewTitle = stringResource(Res.string.player_share_view)
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.share), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                IosListGroup(Modifier.fillMaxWidth()) {
                    IosListRow(
                        title = songTitle,
                        icon = MetrolistIcons.Outlined.Share,
                        badgeColor = iosBadgeColor("share_song"),
                        showDivider = true,
                        onClick = {
                            onDismiss()
                            onShareSong()
                        },
                    )
                    IosListRow(
                        title = viewTitle,
                        icon = MetrolistIcons.Outlined.Image,
                        badgeColor = iosBadgeColor("player_share_view"),
                        showDivider = false,
                        onClick = {
                            onDismiss()
                            onSharePlayerView()
                        },
                    )
                }
            }
        }
    }
}
