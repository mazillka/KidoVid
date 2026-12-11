package com.kidovid.offlinevideoplayer.presentation.player

import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hands the chosen video and its playlist from the home screen to the player screen.
 * A whole playlist is too large to pass as a navigation argument.
 */
@Singleton
class PlaybackQueue @Inject constructor() {
    var video: VideoItem? = null
        private set
    var playlistPaths: List<String> = emptyList()
        private set

    fun set(video: VideoItem, playlist: List<VideoItem>) {
        this.video = video
        playlistPaths = playlist.map { it.filePath }
    }
}
