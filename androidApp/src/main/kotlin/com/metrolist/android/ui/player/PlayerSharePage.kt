package com.metrolist.android.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.utils.shareImage
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.ui.components.lyrics.PlayerShareDialog
import org.jetbrains.compose.resources.stringResource

/** The page that previews the player image and shares it; it is the same page as the lyrics share one. */
@Composable
internal fun PlayerSharePage(
    request: MusicShareRequest,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val shareLabel = stringResource(Res.string.share)
    val artists = remember(request) { request.song.artists.joinToString(", ") { it.name } }
    PlayerShareDialog(
        title = request.song.title,
        artist = artists,
        artworkUrl = request.song.displayThumbnail,
        positionMs = request.positionMs,
        durationMs = request.durationMs,
        onExport = { image -> shareImage(context, image, shareLabel) },
        onDismiss = onDismiss,
    )
}
