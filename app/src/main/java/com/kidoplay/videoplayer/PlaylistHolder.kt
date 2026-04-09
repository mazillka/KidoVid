package com.kidoplay.videoplayer

/**
 * A simple singleton to hold the current playlist to avoid TransactionTooLargeException
 * when passing large lists through Intent extras.
 */
object PlaylistHolder {
    var playlist: List<VideoItem> = emptyList()
}
