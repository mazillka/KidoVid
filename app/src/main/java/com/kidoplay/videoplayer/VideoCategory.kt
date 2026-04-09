package com.kidoplay.videoplayer

import androidx.compose.runtime.Immutable

@Immutable
data class VideoCategory(
    val name: String,
    val videos: List<VideoItem>
)
