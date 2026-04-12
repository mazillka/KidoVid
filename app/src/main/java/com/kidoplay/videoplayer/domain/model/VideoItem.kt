package com.kidoplay.videoplayer.domain.model
import com.kidoplay.videoplayer.R
import com.kidoplay.videoplayer.data.local.*
import com.kidoplay.videoplayer.data.manager.*
import com.kidoplay.videoplayer.data.scanner.*
import com.kidoplay.videoplayer.domain.model.*
import com.kidoplay.videoplayer.presentation.main.*
import com.kidoplay.videoplayer.presentation.player.*
import com.kidoplay.videoplayer.presentation.settings.*
import com.kidoplay.videoplayer.presentation.components.*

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
    val isFavorite: Boolean = false
) : Serializable
