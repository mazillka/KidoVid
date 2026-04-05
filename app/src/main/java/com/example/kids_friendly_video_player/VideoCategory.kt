package com.example.kids_friendly_video_player

import androidx.compose.runtime.Immutable

@Immutable
data class VideoCategory(
    val name: String,
    val videos: List<VideoItem>
)