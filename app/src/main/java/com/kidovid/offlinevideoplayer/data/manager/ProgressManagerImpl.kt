package com.kidovid.offlinevideoplayer.data.manager

import com.kidovid.offlinevideoplayer.data.local.ProgressDao
import com.kidovid.offlinevideoplayer.data.local.ProgressEntity
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProgressManagerImpl @Inject constructor(
    private val videoDao: VideoDao,
    private val progressDao: ProgressDao
) : ProgressManager {

    override suspend fun saveProgress(filePath: String, position: Long, duration: Long) = withContext(Dispatchers.IO) {
        // Videos that have never been played have no progress row yet - fall back to inserting one.
        if (progressDao.updateProgress(filePath, position, duration) == 0) {
            progressDao.insertIfAbsent(ProgressEntity(filePath, position, duration))
        }
    }

    override suspend fun getProgress(filePath: String): Pair<Long, Long> = withContext(Dispatchers.IO) {
        val progress = progressDao.getProgress(filePath)
        val duration = progress?.duration?.takeIf { it > 0 } ?: videoDao.getVideo(filePath)?.duration ?: 0L
        Pair(progress?.lastPosition ?: 0L, duration)
    }

    override suspend fun savePreviewTimestamp(filePath: String, timestamp: Long) = withContext(Dispatchers.IO) {
        if (progressDao.updatePreviewTimestamp(filePath, timestamp) == 0) {
            progressDao.insertIfAbsent(ProgressEntity(filePath, previewTimestamp = timestamp))
        }
    }

    override suspend fun getPreviewTimestamp(filePath: String): Long = withContext(Dispatchers.IO) {
        progressDao.getProgress(filePath)?.previewTimestamp ?: -1L
    }
}
