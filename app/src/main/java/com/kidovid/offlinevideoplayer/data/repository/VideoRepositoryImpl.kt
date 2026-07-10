package com.kidovid.offlinevideoplayer.data.repository

import android.content.Context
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
    private val videoScanner: VideoScanner
) : VideoRepository {

    private fun VideoEntity.toVideoItem(): VideoItem {
        return VideoItem(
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
        return videoDao.observeAllVideos().map { list -> list.map { it.toVideoItem() } }
    }

    override suspend fun getAllVideos(): List<VideoItem> {
        return videoDao.getAllVideos().map { it.toVideoItem() }
    }

    override suspend fun getFavoriteVideos(): List<VideoItem> {
        return videoDao.getFavoriteVideos().map { it.toVideoItem() }
    }

    override suspend fun getFavoriteCount(): Int {
        return videoDao.getFavoriteCount()
    }

    override fun observeFavoriteVideos(): Flow<List<VideoItem>> {
        return videoDao.observeFavoriteVideos().map { list -> list.map { it.toVideoItem() } }
    }

    override suspend fun updateFavorite(filePath: String, isFavorite: Boolean) {
        videoDao.updateFavorite(filePath, isFavorite)
    }

    override suspend fun toggleFavoriteWithLimit(video: VideoItem, isPremium: Boolean, freeLimit: Int): Boolean {
        if (!video.isFavorite && !isPremium && videoDao.getFavoriteCount() >= freeLimit) {
            return false
        }
        videoDao.updateFavorite(video.filePath, !video.isFavorite)
        return true
    }

    override suspend fun updateProgress(filePath: String, position: Long, duration: Long) {
        videoDao.updateProgress(filePath, position, duration)
    }

    override suspend fun updatePreviewTimestamp(filePath: String, timestamp: Long) {
        videoDao.updatePreviewTimestamp(filePath, timestamp)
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
    }

    override suspend fun getVideo(filePath: String): VideoItem? {
        return videoDao.getVideo(filePath)?.toVideoItem()
    }

    override suspend fun getVideosByPaths(paths: List<String>): List<VideoItem> {
        return videoDao.getVideosByPaths(paths).map { it.toVideoItem() }
    }

    override fun scanCategories(
        context: Context,
        folders: Set<String>,
        isPremium: Boolean
    ): Flow<ScanUpdate> {
        return videoScanner.scanCategories(context, folders, isPremium)
    }

    override suspend fun getThumbnailCacheSize(context: Context): Long {
        return videoScanner.getThumbnailCacheSize(context)
    }

    override suspend fun cleanupUnusedThumbnails(context: Context) {
        videoScanner.cleanupUnusedThumbnails(context)
    }
}
