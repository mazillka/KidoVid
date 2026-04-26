package com.kidovid.offlinevideoplayer.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class VideoCategory(
    val name: String,
    val videos: List<VideoItem>
)
