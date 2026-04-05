package com.example.kids_friendly_video_player

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.util.Locale

object VideoScanner {
    fun scanCategories(context: Context): Flow<VideoCategory> = flow {
        val supportedExtensions = listOf("mp4", "mkv", "avi", "mov", "webm")
        val rootUris = SettingsManager.getRootFolders(context)
        val database = VideoDatabase.getDatabase(context)
        val videoDao = database.videoDao()

        for (uriString in rootUris) {
            val rootUri = Uri.parse(uriString)
            try {
                context.contentResolver.takePersistableUriPermission(
                    rootUri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
            }

            val rootDoc = DocumentFile.fromTreeUri(context, rootUri)
            
            if (rootDoc != null && rootDoc.isDirectory) {
                val rootVideos = mutableListOf<VideoItem>()
                val files = rootDoc.listFiles()
                
                for (fileDoc in files) {
                    if (fileDoc.isDirectory) {
                        val videos = mutableListOf<VideoItem>()
                        findVideosInDocumentRecursively(context, fileDoc, supportedExtensions, videos, videoDao)
                        
                        if (videos.isNotEmpty()) {
                            emit(VideoCategory(name = fileDoc.name ?: "Unknown", videos = videos))
                        }
                    } else if (fileDoc.isFile) {
                        val name = fileDoc.name?.lowercase(Locale.ROOT) ?: ""
                        if (extensionsMatch(name, supportedExtensions)) {
                            rootVideos.add(createOrGetVideoItem(context, fileDoc, videoDao))
                        }
                    }
                }

                if (rootVideos.isNotEmpty()) {
                    emit(VideoCategory(name = "Other", videos = rootVideos))
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun createOrGetVideoItem(
        context: Context, 
        fileDoc: DocumentFile, 
        videoDao: VideoDao
    ): VideoItem {
        val filePath = fileDoc.uri.toString()
        val lastModified = fileDoc.lastModified()
        
        // Cache hit — return as-is (may show placeholder if thumb not yet extracted)
        val cached = videoDao.getVideo(filePath)
        if (cached != null && cached.lastModified == lastModified) {
            return VideoItem(
                filePath = cached.filePath,
                title = cached.title,
                thumbnail = cached.thumbnail,
                lastPosition = cached.lastPosition,
                duration = cached.duration,
                previewTimestamp = cached.previewTimestamp
            )
        }

        // Not in cache or file changed — extract metadata in one retriever pass
        val progress = ProgressManager.getProgress(context, filePath)

        val (duration, actualThumb) = extractDurationAndThumbnail(context, fileDoc.uri, filePath)
        val preview = if (duration > 0) duration / 2 else 1000L

        val videoItem = VideoItem(
            filePath = filePath,
            title = fileDoc.name?.substringBeforeLast(".") ?: "Unknown",
            thumbnail = actualThumb ?: filePath,
            lastPosition = progress.first,
            duration = duration,
            previewTimestamp = preview
        )

        videoDao.insertVideo(VideoEntity(
            filePath = videoItem.filePath,
            title = videoItem.title,
            thumbnail = videoItem.thumbnail,
            lastPosition = videoItem.lastPosition,
            duration = videoItem.duration,
            previewTimestamp = videoItem.previewTimestamp,
            folderPath = fileDoc.parentFile?.uri?.toString() ?: "",
            lastModified = lastModified
        ))

        return videoItem
    }

    /**
     * Opens MediaMetadataRetriever ONCE to extract both duration and a thumbnail frame.
     * Previously this was two separate retriever opens (getDuration + extractAndSaveThumbnail).
     */
    private fun extractDurationAndThumbnail(context: Context, uri: Uri, filePath: String): Pair<Long, String?> {
        var retriever: MediaMetadataRetriever? = null
        return try {
            retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)

            val time = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val duration = time?.toLong() ?: 0L
            val previewTimeUs = if (duration > 0) (duration / 2) * 1000L else 1_000_000L

            val bitmap = retriever.getFrameAtTime(previewTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            val thumbPath = if (bitmap != null) {
                // Scale down to thumbnail dimensions BEFORE saving.
                // Without this, we'd save the raw video frame at full resolution
                // (e.g. 1920×1080 = ~500KB JPG). At 320×180 it's ~20-35KB —
                // a 15x reduction that makes disk reads and JPEG decoding dramatically
                // faster, especially on slow eMMC storage found in low-end devices.
                val targetW = 320
                val targetH = 180
                val scaled = if (bitmap.width > targetW || bitmap.height > targetH) {
                    val scale = minOf(targetW.toFloat() / bitmap.width, targetH.toFloat() / bitmap.height)
                    val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
                    val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
                    val s = android.graphics.Bitmap.createScaledBitmap(bitmap, w, h, false)
                    bitmap.recycle()
                    s
                } else bitmap

                val thumbsDir = java.io.File(context.cacheDir, "video_thumbs")
                if (!thumbsDir.exists()) thumbsDir.mkdirs()
                val thumbFile = java.io.File(thumbsDir, "${filePath.hashCode()}.jpg")
                thumbFile.outputStream().use { out ->
                    // Quality 72: ~30% smaller than 85, imperceptible for thumbnails
                    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 72, out)
                }
                scaled.recycle()
                thumbFile.absolutePath
            } else null

            Pair(duration, thumbPath)
        } catch (e: Exception) {
            Pair(0L, null)
        } finally {
            try { retriever?.release() } catch (e: Exception) {}
        }
    }

    private fun extensionsMatch(fileName: String, extensions: List<String>): Boolean {
        val dotIndex = fileName.lastIndexOf('.')
        if (dotIndex == -1) return false
        val ext = fileName.substring(dotIndex + 1)
        return extensions.contains(ext)
    }

    private suspend fun findVideosInDocumentRecursively(
        context: Context,
        directory: DocumentFile,
        extensions: List<String>,
        result: MutableList<VideoItem>,
        videoDao: VideoDao
    ) {
        directory.listFiles().forEach { fileDoc ->
            if (fileDoc.isDirectory) {
                findVideosInDocumentRecursively(context, fileDoc, extensions, result, videoDao)
            } else if (fileDoc.isFile) {
                val name = fileDoc.name?.lowercase(Locale.ROOT) ?: ""
                if (extensionsMatch(name, extensions)) {
                    result.add(createOrGetVideoItem(context, fileDoc, videoDao))
                }
            }
        }
    }
}
