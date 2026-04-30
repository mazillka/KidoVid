package com.kidovid.offlinevideoplayer.data.manager

import com.kidovid.offlinevideoplayer.data.local.VideoDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ProgressManagerImpl(
    private val videoDao: VideoDao
) : ProgressManager {

    override suspend fun saveProgress(filePath: String, position: Long, duration: Long) = withContext(Dispatchers.IO) {
        videoDao.updateProgress(filePath, position, duration)
    }

    override suspend fun getProgress(filePath: String): Pair<Long, Long> = withContext(Dispatchers.IO) {
        val video = videoDao.getVideo(filePath)
        Pair(video?.lastPosition ?: 0L, video?.duration ?: 0L)
    }

    override suspend fun savePreviewTimestamp(filePath: String, timestamp: Long) = withContext(Dispatchers.IO) {
        videoDao.updatePreviewTimestamp(filePath, timestamp)
    }

    override suspend fun getPreviewTimestamp(filePath: String): Long = withContext(Dispatchers.IO) {
        videoDao.getVideo(filePath)?.previewTimestamp ?: -1L
    }
}
