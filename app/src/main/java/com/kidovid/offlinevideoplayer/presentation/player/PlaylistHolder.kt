package com.kidovid.offlinevideoplayer.presentation.player
import com.kidovid.offlinevideoplayer.domain.model.VideoItem

/**
 * A simple singleton to hold the current playlist to avoid TransactionTooLargeException
 * when passing large lists through Intent extras.
 */
object PlaylistHolder {
    var playlist: List<VideoItem> = emptyList()
}
