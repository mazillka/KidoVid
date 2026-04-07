package com.asy.kids_friendly_video_player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.yield
import java.io.File
import java.util.Locale

object VideoScanner {
    fun scanCategories(context: Context): Flow<VideoCategory> = flow {
        val supportedExtensions = listOf("mp4", "mkv", "avi", "mov", "webm")
        val rootUris = SettingsManager.getRootFolders(context)
        val database = VideoDatabase.getDatabase(context)
        val videoDao = database.videoDao()
        val isPremium = SettingsManager.isPremium(context)
        var totalVideosFound = 0

        for (uriString in rootUris) {
            yield()
            
            try {
                if (uriString.startsWith("content://")) {
                    totalVideosFound = scanContentUri(context, uriString, supportedExtensions, videoDao, this, isPremium, totalVideosFound)
                } else {
                    totalVideosFound = scanRawPath(context, uriString, supportedExtensions, videoDao, this, isPremium, totalVideosFound)
                }
            } catch (e: Exception) {
                Log.e("VideoScanner", "Error scanning $uriString", e)
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun scanContentUri(
        context: Context,
        uriString: String,
        supportedExtensions: List<String>,
        videoDao: VideoDao,
        scope: FlowCollector<VideoCategory>,
        isPremium: Boolean,
        currentTotal: Int
    ): Int {
        var total = currentTotal
        val rootUri = Uri.parse(uriString)
        val rootDoc = DocumentFile.fromTreeUri(context, rootUri)
        if (rootDoc != null && rootDoc.exists() && rootDoc.isDirectory) {
            val rootVideos = mutableListOf<VideoItem>()
            val files = rootDoc.listFiles()
            for (fileDoc in files) {
                yield()
                if (!isPremium && total >= 7) break

                if (fileDoc.isDirectory) {
                    val videos = mutableListOf<VideoItem>()
                    total = findVideosInDocumentRecursively(context, fileDoc, supportedExtensions, videos, videoDao, isPremium, total)
                    if (videos.isNotEmpty()) {
                        scope.emit(
                            VideoCategory(
                                name = fileDoc.name ?: context.getString(R.string.unknown_name),
                                videos = videos
                            )
                        )
                    }
                } else if (fileDoc.isFile) {
                    val name = fileDoc.name?.lowercase(Locale.ROOT) ?: ""
                    if (extensionsMatch(name, supportedExtensions)) {
                        rootVideos.add(createOrGetVideoItem(context, fileDoc, videoDao))
                        total++
                    }
                }
            }
            if (rootVideos.isNotEmpty()) {
                scope.emit(VideoCategory(name = context.getString(R.string.category_other), videos = rootVideos))
            }
        }
        return total
    }

    private suspend fun scanRawPath(
        context: Context,
        path: String,
        supportedExtensions: List<String>,
        videoDao: VideoDao,
        scope: FlowCollector<VideoCategory>,
        isPremium: Boolean,
        currentTotal: Int
    ): Int {
        var total = currentTotal
        val rootFile = File(path)
        if (rootFile.exists() && rootFile.isDirectory) {
            val rootVideos = mutableListOf<VideoItem>()
            val files = rootFile.listFiles()
            if (files != null) {
                for (file in files) {
                    yield()
                    if (!isPremium && total >= 7) break

                    if (file.isDirectory) {
                        val videos = mutableListOf<VideoItem>()
                        total = findVideosInRawPathRecursively(context, file, supportedExtensions, videos, videoDao, isPremium, total)
                        if (videos.isNotEmpty()) {
                            scope.emit(VideoCategory(name = file.name, videos = videos))
                        }
                    } else if (file.isFile) {
                        if (extensionsMatch(file.name.lowercase(Locale.ROOT), supportedExtensions)) {
                            rootVideos.add(createOrGetVideoItemFromFile(context, file, videoDao))
                            total++
                        }
                    }
                }
            }
            if (rootVideos.isNotEmpty()) {
                scope.emit(VideoCategory(name = context.getString(R.string.category_other), videos = rootVideos))
            }
        }
        return total
    }

    private suspend fun findVideosInRawPathRecursively(
        context: Context,
        directory: File,
        extensions: List<String>,
        result: MutableList<VideoItem>,
        videoDao: VideoDao,
        isPremium: Boolean,
        currentTotal: Int
    ): Int {
        var total = currentTotal
        val files = directory.listFiles()
        if (files != null) {
            for (file in files) {
                yield()
                if (!isPremium && total >= 7) break
                if (file.isDirectory) {
                    total = findVideosInRawPathRecursively(context, file, extensions, result, videoDao, isPremium, total)
                } else if (file.isFile) {
                    if (extensionsMatch(file.name.lowercase(Locale.ROOT), extensions)) {
                        result.add(createOrGetVideoItemFromFile(context, file, videoDao))
                        total++
                    }
                }
            }
        }
        return total
    }

    private suspend fun createOrGetVideoItemFromFile(
        context: Context,
        file: File,
        videoDao: VideoDao
    ): VideoItem {
        val filePath = file.absolutePath
        val lastModified = file.lastModified()
        
        val cached = videoDao.getVideo(filePath)
        if (cached != null && cached.lastModified == lastModified) {
            return VideoItem(
                filePath = cached.filePath,
                title = cached.title,
                thumbnail = cached.thumbnail,
                lastPosition = cached.lastPosition,
                duration = cached.duration,
                previewTimestamp = cached.previewTimestamp,
                isFavorite = cached.isFavorite
            )
        }

        val progress = ProgressManager.getProgress(context, filePath)
        val uri = Uri.fromFile(file)
        val (duration, actualThumb) = extractDurationAndThumbnail(context, uri, filePath)
        val preview = if (duration > 0) duration / 2 else 1000L

        val videoItem = VideoItem(
            filePath = filePath,
            title = file.nameWithoutExtension,
            thumbnail = actualThumb ?: filePath,
            lastPosition = progress.first,
            duration = duration,
            previewTimestamp = preview,
            isFavorite = cached?.isFavorite ?: false
        )

        videoDao.insertVideo(
            VideoEntity(
                filePath = videoItem.filePath,
                title = videoItem.title,
                thumbnail = videoItem.thumbnail,
                lastPosition = videoItem.lastPosition,
                duration = videoItem.duration,
                previewTimestamp = videoItem.previewTimestamp,
                folderPath = file.parent ?: "",
                lastModified = lastModified,
                isFavorite = videoItem.isFavorite
            )
        )

        return videoItem
    }

    private suspend fun createOrGetVideoItem(
        context: Context, 
        fileDoc: DocumentFile, 
        videoDao: VideoDao
    ): VideoItem {
        val filePath = fileDoc.uri.toString()
        val lastModified = fileDoc.lastModified()
        
        val cached = videoDao.getVideo(filePath)
        if (cached != null && cached.lastModified == lastModified) {
            return VideoItem(
                filePath = cached.filePath,
                title = cached.title,
                thumbnail = cached.thumbnail,
                lastPosition = cached.lastPosition,
                duration = cached.duration,
                previewTimestamp = cached.previewTimestamp,
                isFavorite = cached.isFavorite
            )
        }

        val progress = ProgressManager.getProgress(context, filePath)
        val (duration, actualThumb) = extractDurationAndThumbnail(context, fileDoc.uri, filePath)
        val preview = if (duration > 0) duration / 2 else 1000L

        val videoItem = VideoItem(
            filePath = filePath,
            title = fileDoc.name?.substringBeforeLast(".") ?: context.getString(R.string.unknown_name),
            thumbnail = actualThumb ?: filePath,
            lastPosition = progress.first,
            duration = duration,
            previewTimestamp = preview,
            isFavorite = cached?.isFavorite ?: false
        )

        videoDao.insertVideo(
            VideoEntity(
                filePath = videoItem.filePath,
                title = videoItem.title,
                thumbnail = videoItem.thumbnail,
                lastPosition = videoItem.lastPosition,
                duration = videoItem.duration,
                previewTimestamp = videoItem.previewTimestamp,
                folderPath = fileDoc.parentFile?.uri?.toString() ?: "",
                lastModified = lastModified,
                isFavorite = videoItem.isFavorite
            )
        )

        return videoItem
    }

    private fun extractDurationAndThumbnail(context: Context, uri: Uri, filePath: String): Pair<Long, String?> {
        var retriever: MediaMetadataRetriever? = null
        return try {
            retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)

            val time = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val duration = time?.toLong() ?: 0L
            val previewTimeUs = if (duration > 0) (duration / 2) * 1000L else 1_000_000L

            var bitmap = try {
                retriever.getFrameAtTime(previewTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } catch (e: Exception) { null }

            if (bitmap == null) {
                bitmap = try {
                    retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } catch (e: Exception) { null }
            }

            val thumbPath = if (bitmap != null) {
                val targetW = 320
                val targetH = 180
                val scaled = if (bitmap.width > targetW || bitmap.height > targetH) {
                    val scale = minOf(targetW.toFloat() / bitmap.width, targetH.toFloat() / bitmap.height)
                    val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
                    val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
                    val s = Bitmap.createScaledBitmap(bitmap, w, h, false)
                    bitmap.recycle()
                    s
                } else bitmap

                val thumbsDir = File(context.cacheDir, "video_thumbs")
                if (!thumbsDir.exists()) thumbsDir.mkdirs()
                val thumbFile = File(thumbsDir, "${filePath.hashCode()}.jpg")
                thumbFile.outputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)
                }
                scaled.recycle()
                thumbFile.absolutePath
            } else null

            Pair(duration, thumbPath)
        } catch (e: Throwable) {
            Log.e("VideoScanner", "Retriever error for $filePath", e)
            Pair(0L, null)
        } finally {
            try { retriever?.release() } catch (e: Exception) {}
        }
    }

    private fun extensionsMatch(fileName: String, extensions: List<String>): Boolean {
        val dotIndex = fileName.lastIndexOf('.')
        if (dotIndex == -1) return false
        val ext = fileName.substring(dotIndex + 1).lowercase(Locale.ROOT)
        return extensions.contains(ext)
    }

    private suspend fun findVideosInDocumentRecursively(
        context: Context,
        directory: DocumentFile,
        extensions: List<String>,
        result: MutableList<VideoItem>,
        videoDao: VideoDao,
        isPremium: Boolean,
        currentTotal: Int
    ): Int {
        var total = currentTotal
        val files = directory.listFiles()
        for (fileDoc in files) {
            yield()
            if (!isPremium && total >= 7) break
            if (fileDoc.isDirectory) {
                total = findVideosInDocumentRecursively(context, fileDoc, extensions, result, videoDao, isPremium, total)
            } else if (fileDoc.isFile) {
                val name = fileDoc.name?.lowercase(Locale.ROOT) ?: ""
                if (extensionsMatch(name, extensions)) {
                    result.add(createOrGetVideoItem(context, fileDoc, videoDao))
                    total++
                }
            }
        }
        return total
    }
}
