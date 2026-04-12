package com.kidoplay.videoplayer.presentation.player
import com.kidoplay.videoplayer.R
import com.kidoplay.videoplayer.data.local.*
import com.kidoplay.videoplayer.data.manager.*
import com.kidoplay.videoplayer.data.scanner.*
import com.kidoplay.videoplayer.domain.model.*
import com.kidoplay.videoplayer.presentation.main.*
import com.kidoplay.videoplayer.presentation.player.*
import com.kidoplay.videoplayer.presentation.settings.*
import com.kidoplay.videoplayer.presentation.components.*

/**
 * A simple singleton to hold the current playlist to avoid TransactionTooLargeException
 * when passing large lists through Intent extras.
 */
object PlaylistHolder {
    var playlist: List<VideoItem> = emptyList()
}
