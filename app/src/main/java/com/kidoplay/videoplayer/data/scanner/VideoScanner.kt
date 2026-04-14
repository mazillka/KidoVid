package com.kidoplay.videoplayer.data.scanner

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.kidoplay.videoplayer.R
import com.kidoplay.videoplayer.data.local.*
import com.kidoplay.videoplayer.data.manager.*
import com.kidoplay.videoplayer.data.scanner.*
import com.kidoplay.videoplayer.domain.model.*
import com.kidoplay.videoplayer.presentation.components.*
import com.kidoplay.videoplayer.presentation.main.*
import com.kidoplay.videoplayer.presentation.player.*
import com.kidoplay.videoplayer.presentation.settings.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.yield
import java.io.File
import java.util.Locale

sealed class ScanUpdate {
    data class Progress(val processed: Int, val total: Int, val currentFolderName: String) : ScanUpdate()
    data class CategoryFound(val category: VideoCategory) : ScanUpdate()
}

object VideoScanner {
    fun scanCategories(context: Context, isPremium: Boolean): Flow<ScanUpdate> = flow {
        val supportedExtensions = listOf("mp4", "mkv", "avi", "mov", "webm")
        val rootUris = SettingsManager.getRootFolders(context)
        val database = VideoDatabase.getDatabase(context)
        val videoDao = database.videoDao()
        var totalVideosFound = 0

        Log.d("VideoScanner", "Starting scan for ${rootUris.size} root folders")

        if (rootUris.isEmpty()) {
            emit(ScanUpdate.Progress(0, 0, ""))
            return@flow
        }

        val allFilesToProcess = mutableListOf<Pair<Any, String>>() 
        
        for (uriString in rootUris) {
            yield()
            try {
                if (uriString.startsWith("content://")) {
                    val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(uriString))
                    if (rootDoc != null && rootDoc.exists() && rootDoc.isDirectory) {
                        val rootCategoryName = rootDoc.name ?: context.getString(R.string.unknown_name)
                        Log.d("VideoScanner", "Scanning DocumentTree: $rootCategoryName")
                        collectFilesFromDocument(context, rootDoc, supportedExtensions, allFilesToProcess, rootCategoryName)
                    } else {
                        Log.w("VideoScanner", "DocumentTree invalid or not a directory: $uriString")
                    }
                } else {
                    val rootFile = File(uriString)
                    if (rootFile.exists() && rootFile.isDirectory) {
                        Log.d("VideoScanner", "Scanning Raw Path: ${rootFile.name}")
                        collectFilesFromRawPath(context, rootFile, supportedExtensions, allFilesToProcess, rootFile.name)
                    } else {
                        Log.w("VideoScanner", "Raw path invalid or not a directory: $uriString")
                    }
                }
            } catch (e: Exception) {
                Log.e("VideoScanner", "Error counting files in $uriString", e)
            }
        }

        val totalToProcess = allFilesToProcess.size
        Log.d("VideoScanner", "Found $totalToProcess videos to process")
        val categoriesMap = mutableMapOf<String, MutableList<VideoItem>>()

        allFilesToProcess.forEachIndexed { index, pair ->
            yield()
            val (fileObj, categoryName) = pair
            
            if (!isPremium && totalVideosFound >= 7) {
                // We've reached the limit, but we should still emit progress or just finish
                return@forEachIndexed 
            }

            try {
                val videoItem = if (fileObj is DocumentFile) {
                    createOrGetVideoItem(context, fileObj, videoDao)
                } else {
                    createOrGetVideoItemFromFile(context, fileObj as File, videoDao)
                }
                
                val list = categoriesMap.getOrPut(categoryName) { mutableListOf() }
                list.add(videoItem)
                totalVideosFound++

                // Emit category update immediately when a new video is added
                // This allows the UI to update incrementally
                emit(ScanUpdate.CategoryFound(VideoCategory(categoryName, list.toList())))
                
            } catch (e: Exception) {
                Log.e("VideoScanner", "Error processing file", e)
            }
            
            emit(ScanUpdate.Progress(index + 1, totalToProcess, categoryName))
        }

        emit(ScanUpdate.Progress(totalToProcess, totalToProcess, ""))
    }.flowOn(Dispatchers.IO)

    private fun collectFilesFromDocument(
        context: Context,
        directory: DocumentFile,
        extensions: List<String>,
        result: MutableList<Pair<Any, String>>,
        rootCategoryName: String
    ) {
        directory.listFiles().forEach { file ->
            if (file.isDirectory) {
                val categoryName = file.name ?: context.getString(R.string.unknown_name)
                collectAllVideosUnder(file, extensions, result, categoryName)
            } else {
                val name = file.name?.lowercase(Locale.ROOT) ?: ""
                if (extensionsMatch(name, extensions)) {
                    result.add(file to rootCategoryName)
                }
            }
        }
    }

    private fun collectAllVideosUnder(
        directory: DocumentFile,
        extensions: List<String>,
        result: MutableList<Pair<Any, String>>,
        categoryName: String
    ) {
        directory.listFiles().forEach { file ->
            if (file.isDirectory) {
                collectAllVideosUnder(file, extensions, result, categoryName)
            } else {
                val name = file.name?.lowercase(Locale.ROOT) ?: ""
                if (extensionsMatch(name, extensions)) {
                    result.add(file to categoryName)
                }
            }
        }
    }

    private fun collectFilesFromRawPath(
        context: Context,
        directory: File,
        extensions: List<String>,
        result: MutableList<Pair<Any, String>>,
        rootCategoryName: String
    ) {
        directory.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                collectAllVideosUnderRaw(file, extensions, result, file.name)
            } else {
                if (extensionsMatch(file.name.lowercase(Locale.ROOT), extensions)) {
                    result.add(file to rootCategoryName)
                }
            }
        }
    }

    private fun collectAllVideosUnderRaw(
        directory: File,
        extensions: List<String>,
        result: MutableList<Pair<Any, String>>,
        categoryName: String
    ) {
        directory.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                collectAllVideosUnderRaw(file, extensions, result, categoryName)
            } else {
                if (extensionsMatch(file.name.lowercase(Locale.ROOT), extensions)) {
                    result.add(file to categoryName)
                }
            }
        }
    }

    private suspend fun createOrGetVideoItemFromFile(context: Context, file: File, videoDao: VideoDao): VideoItem {
        val existing = videoDao.getVideo(file.absolutePath)
        if (existing != null) {
            return VideoItem(
                filePath = existing.filePath,
                title = existing.title,
                thumbnail = existing.thumbnail,
                lastPosition = existing.lastPosition,
                duration = existing.duration,
                previewTimestamp = existing.previewTimestamp,
                isFavorite = existing.isFavorite
            )
        }

        val (duration, thumbPath) = extractDurationAndThumbnail(context, Uri.fromFile(file), file.absolutePath)
        val newItem = VideoItem(
            filePath = file.absolutePath,
            title = file.name,
            thumbnail = thumbPath ?: "",
            lastPosition = 0L,
            duration = duration,
            previewTimestamp = 0L,
            isFavorite = false
        )
        videoDao.insertVideo(
            VideoEntity(
                filePath = newItem.filePath,
                title = newItem.title,
                thumbnail = newItem.thumbnail,
                lastPosition = newItem.lastPosition,
                duration = newItem.duration,
                previewTimestamp = newItem.previewTimestamp,
                folderPath = file.parent ?: "",
                lastModified = file.lastModified(),
                isFavorite = newItem.isFavorite
            )
        )
        return newItem
    }

    private suspend fun createOrGetVideoItem(context: Context, docFile: DocumentFile, videoDao: VideoDao): VideoItem {
        val path = docFile.uri.toString()
        val existing = videoDao.getVideo(path)
        if (existing != null) {
            return VideoItem(
                filePath = existing.filePath,
                title = existing.title,
                thumbnail = existing.thumbnail,
                lastPosition = existing.lastPosition,
                duration = existing.duration,
                previewTimestamp = existing.previewTimestamp,
                isFavorite = existing.isFavorite
            )
        }

        val (duration, thumbPath) = extractDurationAndThumbnail(context, docFile.uri, path)
        val newItem = VideoItem(
            filePath = path,
            title = docFile.name ?: context.getString(R.string.unknown_name),
            thumbnail = thumbPath ?: "",
            lastPosition = 0L,
            duration = duration,
            previewTimestamp = 0L,
            isFavorite = false
        )
        videoDao.insertVideo(
            VideoEntity(
                filePath = path,
                title = newItem.title,
                thumbnail = newItem.thumbnail,
                lastPosition = newItem.lastPosition,
                duration = newItem.duration,
                previewTimestamp = newItem.previewTimestamp,
                folderPath = docFile.parentFile?.uri?.toString() ?: "",
                lastModified = docFile.lastModified(),
                isFavorite = newItem.isFavorite
            )
        )
        return newItem
    }

    private fun extractDurationAndThumbnail(context: Context, uri: Uri, path: String): Pair<Long, String?> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val duration = durationStr?.toLong() ?: 0L
            
            val isRandom = SettingsManager.isRandomPreviewsEnabled(context)
            val timeUs = if (isRandom && duration > 0) {
                (0..duration).random() * 1000
            } else {
                1000000L
            }
            
            val bitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            
            var thumbPath: String? = null
            bitmap?.let {
                // Use a unique name if random to avoid cache hits if we want to refresh
                val suffix = if (isRandom) "_${System.currentTimeMillis()}" else ""
                val thumbFile = File(context.cacheDir, "thumb_${path.hashCode()}$suffix.jpg")
                thumbFile.outputStream().use { out ->
                    it.compress(Bitmap.CompressFormat.JPEG, 75, out)
                }
                thumbPath = thumbFile.absolutePath
            }
            Pair(duration, thumbPath)
        } catch (e: Exception) {
            Log.e("VideoScanner", "Metadata extraction failed for $path", e)
            Pair(0L, null)
        } finally {
            retriever.release()
        }
    }

    private fun extensionsMatch(name: String, extensions: List<String>): Boolean {
        for (ext in extensions) {
            if (name.endsWith(".$ext")) return true
        }
        return false
    }
}
