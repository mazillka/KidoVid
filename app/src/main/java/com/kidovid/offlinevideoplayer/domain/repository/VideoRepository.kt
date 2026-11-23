package com.kidovid.offlinevideoplayer.domain.repository

import android.content.Context
import com.kidovid.offlinevideoplayer.data.scanner.ScanUpdate
import com.kidovid.offlinevideoplayer.domain.model.FREE_FAVORITE_LIMIT
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import kotlinx.coroutines.flow.Flow

interface VideoRepository {
    fun observeAllVideos(): Flow<List<VideoItem>>
    suspend fun getAllVideos(): List<VideoItem>
    suspend fun getFavoriteVideos(): List<VideoItem>
    suspend fun getFavoriteCount(): Int
    fun observeFavoriteVideos(): Flow<List<VideoItem>>
    suspend fun updateFavorite(filePath: String, isFavorite: Boolean)

    /** Toggles favorite status, enforcing the free-tier favorite limit. Returns false if blocked by the limit. */
    suspend fun toggleFavoriteWithLimit(video: VideoItem, isPremium: Boolean, freeLimit: Int = FREE_FAVORITE_LIMIT): Boolean
    suspend fun updateProgress(filePath: String, position: Long, duration: Long)
    suspend fun updatePreviewTimestamp(filePath: String, timestamp: Long)
    suspend fun updateHidden(filePath: String, isHidden: Boolean)
    suspend fun insertVideo(video: VideoItem)
    suspend fun deleteVideo(filePath: String)
    suspend fun getVideo(filePath: String): VideoItem?
    suspend fun getVideosByPaths(paths: List<String>): List<VideoItem>
    
    // Scanner functions
    fun scanCategories(context: Context, folders: Set<String>, isPremium: Boolean, forceRegenerate: Boolean = false): Flow<ScanUpdate>
    suspend fun getThumbnailCacheSize(context: Context): Long
    suspend fun cleanupUnusedThumbnails(context: Context)
}
