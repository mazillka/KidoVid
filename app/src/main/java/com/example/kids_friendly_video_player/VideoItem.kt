package com.example.kids_friendly_video_player

import java.io.Serializable

data class VideoItem(
    val filePath: String,
    val title: String,
    val thumbnail: String,
    var lastPosition: Long = 0,
    var duration: Long = 0,
    var previewTimestamp: Long = -1L
) : Serializable