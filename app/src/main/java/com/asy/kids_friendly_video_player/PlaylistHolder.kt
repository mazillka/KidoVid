package com.asy.kids_friendly_video_player

/**
 * A simple singleton to hold the current playlist to avoid TransactionTooLargeException
 * when passing large lists through Intent extras.
 */
object PlaylistHolder {
    var playlist: List<VideoItem> = emptyList()
}
