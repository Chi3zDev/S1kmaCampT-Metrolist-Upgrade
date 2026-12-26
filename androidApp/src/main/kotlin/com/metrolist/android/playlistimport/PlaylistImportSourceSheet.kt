/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playlistimport

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.import_playlist
import com.metrolist.shared.generated.resources.import_provider_amazon
import com.metrolist.shared.generated.resources.import_provider_amazon_desc
import com.metrolist.shared.generated.resources.import_provider_apple_music
import com.metrolist.shared.generated.resources.import_provider_apple_music_desc
import com.metrolist.shared.generated.resources.import_provider_deezer
import com.metrolist.shared.generated.resources.import_provider_deezer_desc
import com.metrolist.shared.generated.resources.import_provider_file
import com.metrolist.shared.generated.resources.import_provider_file_desc
import com.metrolist.shared.generated.resources.import_provider_spotify
import com.metrolist.shared.generated.resources.import_provider_spotify_desc
import com.metrolist.shared.generated.resources.import_provider_tidal
import com.metrolist.shared.generated.resources.import_provider_tidal_desc
import com.metrolist.shared.generated.resources.import_provider_youtube
import com.metrolist.shared.generated.resources.import_provider_youtube_desc
import com.metrolist.shared.ui.components.glassCardBorder
import com.metrolist.shared.ui.components.glassCardColor
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

enum class PlaylistImportProvider(
    val title: StringResource,
    val description: StringResource,
    /** Badge colour; brand logos are deliberately not bundled. */
    val color: Color,
) {
    SPOTIFY(Res.string.import_provider_spotify, Res.string.import_provider_spotify_desc, Color(0xFF1DB954)),
    APPLE_MUSIC(Res.string.import_provider_apple_music, Res.string.import_provider_apple_music_desc, Color(0xFFFA486A)),
    YOUTUBE_MUSIC(Res.string.import_provider_youtube, Res.string.import_provider_youtube_desc, Color(0xFFFF3D3D)),
    DEEZER(Res.string.import_provider_deezer, Res.string.import_provider_deezer_desc, Color(0xFFA238FF)),
    TIDAL(Res.string.import_provider_tidal, Res.string.import_provider_tidal_desc, Color(0xFF2B8CA8)),
    AMAZON_MUSIC(Res.string.import_provider_amazon, Res.string.import_provider_amazon_desc, Color(0xFF25A7D9)),
    FILE(Res.string.import_provider_file, Res.string.import_provider_file_desc, Color(0xFF7C8798)),
}

/** Lets the user pick an import source without leaving the current screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistImportSourceSheet(
    enabled: Boolean,
    onPick: (PlaylistImportProvider) -> Unit,
    onDismiss: () -> Unit,
) {
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(Res.string.import_playlist),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
            PlaylistImportProvider.entries.forEach { provider ->
                SourceRow(provider, enabled) { onPick(provider) }
            }
        }
    }
}

@Composable
private fun SourceRow(
    provider: PlaylistImportProvider,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.38f)
                .clip(shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = shape,
        color = glassCardColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        border = glassCardBorder(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val title = stringResource(provider.title)
            Box(
                modifier =
                    Modifier
                        .size(42.dp)
                        .background(provider.color.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (provider == PlaylistImportProvider.FILE) {
                    Icon(MetrolistIcons.Outlined.Description, contentDescription = null, tint = provider.color)
                } else {
                    Icon(MetrolistIcons.Outlined.MusicNote, contentDescription = null, tint = provider.color)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(provider.description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
