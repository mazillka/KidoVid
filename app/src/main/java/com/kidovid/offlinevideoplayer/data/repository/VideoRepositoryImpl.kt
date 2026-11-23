package com.kidovid.offlinevideoplayer.data.repository

import android.content.Context
import com.kidovid.offlinevideoplayer.data.local.ProgressDao
import com.kidovid.offlinevideoplayer.data.local.ProgressEntity
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoEntity
import com.kidovid.offlinevideoplayer.data.scanner.ScanUpdate
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanner
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.domain.repository.VideoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VideoRepositoryImpl @Inject constructor(
    private val videoDao: VideoDao,
    private val progressDao: ProgressDao,
    private val videoScanner: VideoScanner
) : VideoRepository {

    // Playback position/duration/previewTimestamp live in ProgressEntity (see VideoDatabase.kt
    // for why) - fall back to the VideoEntity's own (scan-time) duration when no progress row
    // exists yet, e.g. a video that has never been played.
    private fun VideoEntity.toVideoItem(progress: ProgressEntity?): VideoItem {
        return VideoItem(
            filePath = filePath,
            title = title,
            thumbnail = thumbnail,
            lastPosition = progress?.lastPosition ?: 0L,
            duration = progress?.duration?.takeIf { it > 0 } ?: duration,
            previewTimestamp = progress?.previewTimestamp ?: previewTimestamp,
            isFavorite = isFavorite,
            fileSize = fileSize,
            isHidden = isHidden,
            folderPath = folderPath,
            categoryName = categoryName
        )
    }

    private fun VideoItem.toVideoEntity(lastModified: Long = 0L): VideoEntity {
        return VideoEntity(
            filePath = filePath,
            title = title,
            thumbnail = thumbnail,
            lastPosition = lastPosition,
            duration = duration,
            previewTimestamp = previewTimestamp,
            isFavorite = isFavorite,
            fileSize = fileSize,
            isHidden = isHidden,
            folderPath = folderPath,
            categoryName = categoryName,
            lastModified = lastModified
        )
    }

    override fun observeAllVideos(): Flow<List<VideoItem>> {
        // The progress join is a one-shot lookup per emission of the *videos* table -
        // writes to the progress table alone do not re-trigger this flow.
        return videoDao.observeAllVideos().map { list ->
            val progressByPath = progressDao.getAllProgress().associateBy { it.filePath }
            list.map { it.toVideoItem(progressByPath[it.filePath]) }
        }
    }

    override suspend fun getAllVideos(): List<VideoItem> {
        val progressByPath = progressDao.getAllProgress().associateBy { it.filePath }
        return videoDao.getAllVideos().map { it.toVideoItem(progressByPath[it.filePath]) }
    }

    override suspend fun getFavoriteVideos(): List<VideoItem> {
        val entities = videoDao.getFavoriteVideos()
        val progressByPath = progressDao.getProgressByPaths(entities.map { it.filePath }).associateBy { it.filePath }
        return entities.map { it.toVideoItem(progressByPath[it.filePath]) }
    }

    override suspend fun getFavoriteCount(): Int {
        return videoDao.getFavoriteCount()
    }

    override fun observeFavoriteVideos(): Flow<List<VideoItem>> {
        return videoDao.observeFavoriteVideos().map { list ->
            val progressByPath = progressDao.getProgressByPaths(list.map { it.filePath }).associateBy { it.filePath }
            list.map { it.toVideoItem(progressByPath[it.filePath]) }
        }
    }

    override suspend fun updateFavorite(filePath: String, isFavorite: Boolean) {
        videoDao.updateFavorite(filePath, isFavorite)
    }

    override suspend fun toggleFavoriteWithLimit(video: VideoItem, isPremium: Boolean, freeLimit: Int): Boolean {
        if (!video.isFavorite && !isPremium) {
            return videoDao.favoriteIfUnderLimit(video.filePath, freeLimit) > 0
        }
        videoDao.updateFavorite(video.filePath, !video.isFavorite)
        return true
    }

    override suspend fun updateProgress(filePath: String, position: Long, duration: Long) {
        if (progressDao.updateProgress(filePath, position, duration) == 0) {
            progressDao.insertIfAbsent(ProgressEntity(filePath, position, duration))
        }
    }

    override suspend fun updatePreviewTimestamp(filePath: String, timestamp: Long) {
        if (progressDao.updatePreviewTimestamp(filePath, timestamp) == 0) {
            progressDao.insertIfAbsent(ProgressEntity(filePath, previewTimestamp = timestamp))
        }
    }

    override suspend fun updateHidden(filePath: String, isHidden: Boolean) {
        videoDao.updateHidden(filePath, isHidden)
    }

    override suspend fun insertVideo(video: VideoItem) {
        val existing = videoDao.getVideo(video.filePath)
        videoDao.insertVideo(video.toVideoEntity(existing?.lastModified ?: 0L))
    }

    override suspend fun deleteVideo(filePath: String) {
        videoDao.deleteVideo(filePath)
        progressDao.deleteProgress(filePath)
    }

    override suspend fun getVideo(filePath: String): VideoItem? {
        val entity = videoDao.getVideo(filePath) ?: return null
        return entity.toVideoItem(progressDao.getProgress(filePath))
    }

    override suspend fun getVideosByPaths(paths: List<String>): List<VideoItem> {
        val entities = videoDao.getVideosByPaths(paths)
        val progressByPath = progressDao.getProgressByPaths(paths).associateBy { it.filePath }
        return entities.map { it.toVideoItem(progressByPath[it.filePath]) }
    }

    override fun scanCategories(
        context: Context,
        folders: Set<String>,
        isPremium: Boolean,
        forceRegenerate: Boolean
    ): Flow<ScanUpdate> {
        return videoScanner.scanCategories(context, folders, isPremium, forceRegenerate)
    }

    override suspend fun getThumbnailCacheSize(context: Context): Long {
        return videoScanner.getThumbnailCacheSize(context)
    }

    override suspend fun cleanupUnusedThumbnails(context: Context) {
        videoScanner.cleanupUnusedThumbnails(context)
    }
}
