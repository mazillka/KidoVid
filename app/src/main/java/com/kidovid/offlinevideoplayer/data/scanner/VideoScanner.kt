package com.kidovid.offlinevideoplayer.data.scanner

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoEntity
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.domain.model.VideoCategory
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

class VideoScanner(
    private val videoDao: VideoDao,
    private val settingsManager: SettingsManager
) {
    private val VIDEO_WITHOUT_PREMIUM = 10

    private val PARALLEL_WORKERS = 4
    private val THUMBNAIL_QUALITY = 60
    private val DB_CHUNK_SIZE = 500

    private val supportedExtensions = setOf("mp4", "mkv", "avi", "mov", "webm", "m4v", "3gp", "ts", "flv", "wmv")

    fun scanCategories(context: Context, rootUris: Set<String>, isPremium: Boolean): Flow<ScanUpdate> = flow {
        var totalVideosFound = 0

        Log.d("VideoScanner", "Starting scan for ${rootUris.size} root folders (Premium: $isPremium)")

        if (rootUris.isEmpty()) {
            emit(ScanUpdate.Progress(0, 0, ""))
            return@flow
        }

        emit(ScanUpdate.Progress(0, 0, context.getString(R.string.scanning_searching)))

        // Phase 1: Collect all file references
        val allFilesToProcess = mutableListOf<Pair<Any, String>>()
        val otherCategoryName = context.getString(R.string.category_other)

        for (uriString in rootUris) {
            yield()
            try {
                if (uriString.startsWith("content://")) {
                    val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(uriString))
                    if (rootDoc != null && rootDoc.exists() && rootDoc.isDirectory) {
                        val rootCategoryName = rootDoc.name ?: otherCategoryName
                        collectFilesFromDocument(context, rootDoc, allFilesToProcess, rootCategoryName, otherCategoryName)
                    }
                } else {
                    val rootFile = File(uriString)
                    if (rootFile.exists() && rootFile.isDirectory) {
                        val rootCategoryName = rootFile.name ?: otherCategoryName
                        collectFilesFromRawPath(context, rootFile, allFilesToProcess, rootCategoryName, otherCategoryName)
                    }
                }
            } catch (e: Exception) {
                Log.e("VideoScanner", "Error counting files in $uriString", e)
            }
        }

        val totalToProcess = allFilesToProcess.size
        
        // Phase 2: Deduplication and Cache building
        val allExistingVideos = videoDao.getAllVideos()
        val existingPaths = allExistingVideos.associateBy { it.filePath }

        val uniqueFilesToProcess = mutableListOf<Pair<Any, String>>()
        val seenSignatures = mutableSetOf<String>()

        for (item in allFilesToProcess) {
            val fileObj = item.first
            val path = if (fileObj is DocumentFile) fileObj.uri.toString() else (fileObj as File).absolutePath
            val name = if (fileObj is DocumentFile) fileObj.name ?: "" else (fileObj as File).name
            val size = if (fileObj is DocumentFile) fileObj.length() else (fileObj as File).length()
            val signature = "${name}_${size}"
            
            if (seenSignatures.add(signature)) {
                uniqueFilesToProcess.add(item)
            }
        }

        val allPathsSet = uniqueFilesToProcess.map { (f, _) -> 
            if (f is DocumentFile) f.uri.toString() else (f as File).absolutePath 
        }.toSet()

        // Cleanup stale entries
        val pathsToDelete = allExistingVideos.filter { it.filePath !in allPathsSet }.map { it.filePath }
        if (pathsToDelete.isNotEmpty()) {
            for (chunk in pathsToDelete.chunked(DB_CHUNK_SIZE)) {
                videoDao.deleteVideosByPaths(chunk)
            }
        }

        val dbCache = buildDbCache(videoDao, allPathsSet.toList())

        // Phase 3: Processing
        val isRandom = settingsManager.isRandomPreviewsEnabled()
        val batches = uniqueFilesToProcess.chunked(PARALLEL_WORKERS)
        var processedCount = 0

        for (batch in batches) {
            yield()
            
            // Check non-premium limit AT START OF BATCH
            if (!isPremium && totalVideosFound >= VIDEO_WITHOUT_PREMIUM) break

            val results = coroutineScope {
                batch.map { (fileObj, categoryName) ->
                    async {
                        try {
                            val path = if (fileObj is DocumentFile) fileObj.uri.toString() else (fileObj as File).absolutePath
                            val cached = dbCache[path]
                            val lastModified = if (fileObj is DocumentFile) fileObj.lastModified() else (fileObj as File).lastModified()
                            
                            val existingEntity = existingPaths[path]
                            // Thumbnails live in cacheDir, which the OS / "Clear cache" can wipe; regenerate if the file is gone.
                            val thumbOk = cached != null && (cached.thumbnail.isEmpty() || File(cached.thumbnail).exists())
                            if (cached != null && thumbOk && existingEntity?.lastModified == lastModified) {
                                Triple(cached, categoryName, null as VideoEntity?)
                            } else {
                                val (item, entity) = createVideoItem(context, fileObj, isRandom, categoryName, existingEntity)
                                Triple(item, categoryName, entity)
                            }
                        } catch (e: Exception) {
                            Log.e("VideoScanner", "Error processing file", e)
                            null
                        }
                    }
                }.awaitAll()
            }

            val newEntities = mutableListOf<VideoEntity>()
            var currentFolderName = ""

            for (result in results) {
                if (result == null) continue
                
                // Enforce limit INSIDE batch loop too
                if (!isPremium && totalVideosFound >= VIDEO_WITHOUT_PREMIUM) break

                val (videoItem, categoryName, newEntity) = result
                currentFolderName = categoryName
                totalVideosFound++

                if (newEntity != null) {
                    newEntities.add(newEntity)
                }
            }

            if (newEntities.isNotEmpty()) {
                videoDao.insertVideos(newEntities)
            }

            processedCount += batch.size
            emit(ScanUpdate.Progress(processedCount.coerceAtMost(totalToProcess), totalToProcess, currentFolderName))
        }

        emit(ScanUpdate.Progress(totalToProcess, totalToProcess, ""))
    }.flowOn(Dispatchers.IO)

    private suspend fun buildDbCache(videoDao: VideoDao, paths: List<String>): Map<String, VideoItem> {
        if (paths.isEmpty()) return emptyMap()
        val cache = HashMap<String, VideoItem>(paths.size)
        for (chunk in paths.chunked(DB_CHUNK_SIZE)) {
            val entities = videoDao.getVideosByPaths(chunk)
            for (entity in entities) {
                cache[entity.filePath] = VideoItem(
                    filePath = entity.filePath,
                    title = entity.title,
                    thumbnail = entity.thumbnail,
                    lastPosition = entity.lastPosition,
                    duration = entity.duration,
                    previewTimestamp = entity.previewTimestamp,
                    isFavorite = entity.isFavorite,
                    fileSize = entity.fileSize,
                    isHidden = entity.isHidden,
                    folderPath = entity.folderPath,
                    categoryName = entity.categoryName
                )
            }
        }
        return cache
    }

    private fun createVideoItem(
        context: Context,
        fileObj: Any,
        isRandom: Boolean,
        categoryName: String,
        existingEntity: VideoEntity? = null
    ): Pair<VideoItem, VideoEntity> {
        val preservedFavorite = existingEntity?.isFavorite ?: false
        val preservedHidden = existingEntity?.isHidden ?: false
        val preservedPosition = existingEntity?.lastPosition ?: 0L

        return if (fileObj is DocumentFile) {
            val path = fileObj.uri.toString()
            val (duration, thumbPath) = extractDurationAndThumbnail(context, fileObj.uri, path, isRandom)
            val parentUri = fileObj.parentFile?.uri?.toString() ?: ""
            val item = VideoItem(
                filePath = path,
                title = fileObj.name ?: "Video",
                thumbnail = thumbPath ?: "",
                lastPosition = preservedPosition,
                duration = duration,
                previewTimestamp = 0L,
                isFavorite = preservedFavorite,
                fileSize = fileObj.length(),
                isHidden = preservedHidden,
                folderPath = parentUri,
                categoryName = categoryName
            )
            val entity = VideoEntity(
                filePath = path,
                title = item.title,
                thumbnail = item.thumbnail,
                lastPosition = preservedPosition,
                duration = duration,
                previewTimestamp = 0L,
                folderPath = parentUri,
                lastModified = fileObj.lastModified(),
                categoryName = categoryName,
                isFavorite = preservedFavorite,
                fileSize = fileObj.length(),
                isHidden = preservedHidden
            )
            item to entity
        } else {
            val file = fileObj as File
            val (duration, thumbPath) = extractDurationAndThumbnail(context, Uri.fromFile(file), file.absolutePath, isRandom)
            val parentPath = file.parent ?: ""
            val item = VideoItem(
                filePath = file.absolutePath,
                title = file.name,
                thumbnail = thumbPath ?: "",
                lastPosition = preservedPosition,
                duration = duration,
                previewTimestamp = 0L,
                isFavorite = preservedFavorite,
                fileSize = file.length(),
                isHidden = preservedHidden,
                folderPath = parentPath,
                categoryName = categoryName
            )
            val entity = VideoEntity(
                filePath = file.absolutePath,
                title = item.title,
                thumbnail = item.thumbnail,
                lastPosition = preservedPosition,
                duration = duration,
                previewTimestamp = 0L,
                folderPath = parentPath,
                lastModified = file.lastModified(),
                categoryName = categoryName,
                isFavorite = preservedFavorite,
                fileSize = file.length(),
                isHidden = preservedHidden
            )
            item to entity
        }
    }

    private fun collectFilesFromDocument(
        context: Context,
        directory: DocumentFile,
        result: MutableList<Pair<Any, String>>,
        rootCategoryName: String,
        fallbackName: String
    ) {
        directory.listFiles().forEach { file ->
            if (file.isDirectory) {
                val categoryName = file.name ?: fallbackName
                collectAllVideosUnder(file, result, categoryName)
            } else {
                if (extensionsMatch(file.name?.lowercase(Locale.ROOT) ?: "")) {
                    result.add(file to rootCategoryName)
                }
            }
        }
    }

    private fun collectAllVideosUnder(directory: DocumentFile, result: MutableList<Pair<Any, String>>, categoryName: String) {
        directory.listFiles().forEach { file ->
            if (file.isDirectory) {
                collectAllVideosUnder(file, result, categoryName)
            } else {
                if (extensionsMatch(file.name?.lowercase(Locale.ROOT) ?: "")) {
                    result.add(file to categoryName)
                }
            }
        }
    }

    private fun collectFilesFromRawPath(
        context: Context,
        directory: File,
        result: MutableList<Pair<Any, String>>,
        rootCategoryName: String,
        fallbackName: String
    ) {
        directory.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                collectAllVideosUnderRaw(file, result, file.name ?: fallbackName)
            } else {
                if (extensionsMatch(file.name.lowercase(Locale.ROOT))) {
                    result.add(file to rootCategoryName)
                }
            }
        }
    }

    private fun collectAllVideosUnderRaw(directory: File, result: MutableList<Pair<Any, String>>, categoryName: String) {
        directory.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                collectAllVideosUnderRaw(file, result, categoryName)
            } else {
                if (extensionsMatch(file.name.lowercase(Locale.ROOT))) {
                    result.add(file to categoryName)
                }
            }
        }
    }

    private fun extractDurationAndThumbnail(context: Context, uri: Uri, path: String, isRandom: Boolean): Pair<Long, String?> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L

            var bitmap: Bitmap? = null
            if (duration > 0) {
                val attempts = if (isRandom) 3 else 2
                for (i in 0 until attempts) {
                    val timeUs = if (isRandom) (0..duration).random() * 1000 else (duration * (0.1 + i * 0.15) * 1000).toLong()
                    val tempBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        try { retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 480, 270) }
                        catch (e: Exception) { retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) }
                    } else {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } ?: retriever.frameAtTime
                    
                    if (tempBitmap != null) {
                        if (isBitmapMeaningful(tempBitmap) || i == attempts - 1) {
                            bitmap = tempBitmap
                            break
                        } else tempBitmap.recycle()
                    }
                }
            } else {
                bitmap = retriever.getFrameAtTime(1000000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: retriever.frameAtTime
            }

            var thumbPath: String? = null
            bitmap?.let {
                val scaled = if (it.width > 480 || it.height > 270) {
                    val aspectRatio = it.width.toFloat() / it.height
                    val (w, h) = if (aspectRatio > 1) 480 to (480 / aspectRatio).toInt() else (270 * aspectRatio).toInt() to 270
                    Bitmap.createScaledBitmap(it, w, h, true).also { s -> if (s !== it) it.recycle() }
                } else it

                val suffix = if (isRandom) "_${System.currentTimeMillis()}" else ""
                val thumbFile = File(context.cacheDir, "thumb_${path.hashCode()}$suffix.webp")
                thumbFile.outputStream().use { out ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        scaled.compress(Bitmap.CompressFormat.WEBP_LOSSY, THUMBNAIL_QUALITY, out)
                    } else {
                        @Suppress("DEPRECATION")
                        scaled.compress(Bitmap.CompressFormat.WEBP, THUMBNAIL_QUALITY, out)
                    }
                }
                if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
                thumbPath = thumbFile.absolutePath
            }
            Pair(duration, thumbPath)
        } catch (e: Exception) {
            Log.e("VideoScanner", "Metadata extraction failed for $path", e)
            Pair(0L, null)
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun isBitmapMeaningful(bitmap: Bitmap): Boolean {
        val width = bitmap.width
        val height = bitmap.height
        var totalBrightness = 0L
        for (i in 1..5) {
            for (j in 1..5) {
                val pixel = bitmap.getPixel(width * i / 6, height * j / 6)
                totalBrightness += (((pixel shr 16) and 0xFF) + ((pixel shr 8) and 0xFF) + (pixel and 0xFF)) / 3
            }
        }
        return (totalBrightness / 25) > 35
    }

    private fun extensionsMatch(name: String): Boolean {
        val dotIndex = name.lastIndexOf('.')
        return if (dotIndex < 0) false else supportedExtensions.contains(name.substring(dotIndex + 1).lowercase())
    }

    suspend fun cleanupUnusedThumbnails(context: Context) {
        val activeThumbnails = videoDao.getAllVideos().map { it.thumbnail }.toSet()
        context.cacheDir.listFiles { file -> 
            file.name.startsWith("thumb_") && (file.name.endsWith(".jpg") || file.name.endsWith(".webp"))
        }?.forEach { file ->
            if (file.absolutePath !in activeThumbnails) file.delete()
        }
    }

    fun getThumbnailCacheSize(context: Context): Long {
        return context.cacheDir.listFiles { file ->
            file.name.startsWith("thumb_") && (file.name.endsWith(".jpg") || file.name.endsWith(".webp"))
        }?.sumOf { it.length() } ?: 0L
    }
}
