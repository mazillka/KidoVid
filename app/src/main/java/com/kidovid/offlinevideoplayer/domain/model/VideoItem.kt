package com.kidovid.offlinevideoplayer.domain.model

import androidx.compose.runtime.Immutable
import java.io.Serializable

@Immutable
data class VideoItem(
    val filePath: String,
    val title: String,
    val thumbnail: String,
    val lastPosition: Long = 0,
    val duration: Long = 0,
    val previewTimestamp: Long = -1L,
    val isFavorite: Boolean = false,
    val fileSize: Long = 0L,
    val isHidden: Boolean = false,
    val folderPath: String = "",
    val categoryName: String = ""
) : Serializable
