package com.kidovid.offlinevideoplayer.data.manager

import com.kidovid.offlinevideoplayer.data.local.CategoryUsageStats
import com.kidovid.offlinevideoplayer.data.local.UsageDao
import com.kidovid.offlinevideoplayer.data.local.UsageEntity
import com.kidovid.offlinevideoplayer.data.local.VideoUsageStats
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UsageManager internal constructor(
    private val usageDao: UsageDao,
    private val nowMillis: () -> Long
) {
    @Inject
    constructor(usageDao: UsageDao) : this(usageDao, System::currentTimeMillis)

    suspend fun recordUsage(video: VideoItem, categoryName: String, durationWatched: Long) = withContext(Dispatchers.IO) {
        if (durationWatched < 1000) return@withContext // Ignore sessions shorter than 1 second

        val usage = UsageEntity(
            filePath = video.filePath,
            videoTitle = video.title,
            categoryName = categoryName,
            timestamp = nowMillis(),
            durationWatched = durationWatched
        )
        usageDao.insertUsage(usage)
    }

    suspend fun getTopVideos(limit: Int = 10): List<VideoUsageStats> = withContext(Dispatchers.IO) {
        usageDao.getTopVideos(limit)
    }

    suspend fun getCategoryStats(): List<CategoryUsageStats> = withContext(Dispatchers.IO) {
        usageDao.getCategoryStats()
    }

    suspend fun clearUsage() = withContext(Dispatchers.IO) {
        usageDao.clearAllUsage()
    }
}
