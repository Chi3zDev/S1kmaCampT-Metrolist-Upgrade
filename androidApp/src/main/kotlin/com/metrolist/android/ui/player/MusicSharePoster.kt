package com.metrolist.android.ui.player

import com.metrolist.shared.viewmodels.PlayerViewModel.QueueItemUiModel
import com.metrolist.shared.viewmodels.PlayerViewModel.SongUiModel

internal data class MusicShareRequest(
    val song: SongUiModel,
    val positionMs: Long,
    val durationMs: Long,
    val playing: Boolean,
    val queue: List<QueueItemUiModel> = emptyList(),
)
