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

        Log.d("VideoScanner", "Starting scan for ${rootUris.size} root folders")

        if (rootUris.isEmpty()) {
            emit(ScanUpdate.Progress(0, 0, ""))
            return@flow
        }

        emit(ScanUpdate.Progress(0, 0, context.getString(R.string.scanning_searching)))

        // Phase 1: Collect all file references (fast, no I/O per file)
        val allFilesToProcess = mutableListOf<Pair<Any, String>>()

        for (uriString in rootUris) {
            yield()
            try {
                if (uriString.startsWith("content://")) {
                    val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(uriString))
                    if (rootDoc != null && rootDoc.exists() && rootDoc.isDirectory) {
                        val rootCategoryName = rootDoc.name ?: ""
                        Log.d("VideoScanner", "Scanning DocumentTree: $rootCategoryName")
                        collectFilesFromDocument(context, rootDoc, allFilesToProcess, rootCategoryName)
                    } else {
                        Log.w("VideoScanner", "DocumentTree invalid or not a directory: $uriString")
                    }
                } else {
                    val rootFile = File(uriString)
                    if (rootFile.exists() && rootFile.isDirectory) {
                        Log.d("VideoScanner", "Scanning Raw Path: ${rootFile.name}")
                        collectFilesFromRawPath(context, rootFile, allFilesToProcess, rootFile.name)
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

        // Fetch all existing videos to preserve metadata and cleanup
        val allExistingVideos = videoDao.getAllVideos()
        val existingPaths = allExistingVideos.map { it.filePath }.toSet()

        // --- Deduplication Phase ---
        val uniqueFilesToProcess = mutableListOf<Pair<Any, String>>()
        val seenSignatures = mutableSetOf<String>()

        // 1. Prioritize files that are already in the database
        val remainingFiles = mutableListOf<Pair<Any, String>>()
        for (item in allFilesToProcess) {
            val fileObj = item.first
            val path = if (fileObj is DocumentFile) fileObj.uri.toString() else (fileObj as File).absolutePath
            
            if (path in existingPaths) {
                val name = if (fileObj is DocumentFile) fileObj.name ?: "" else (fileObj as File).name
                val size = if (fileObj is DocumentFile) fileObj.length() else (fileObj as File).length()
                val signature = "${name}_${size}"
                
                if (seenSignatures.add(signature)) {
                    uniqueFilesToProcess.add(item)
                }
            } else {
                remainingFiles.add(item)
            }
        }

        // 2. Process remaining (new) files
        for (item in remainingFiles) {
            val fileObj = item.first
            val name = if (fileObj is DocumentFile) fileObj.name ?: "" else (fileObj as File).name
            val size = if (fileObj is DocumentFile) fileObj.length() else (fileObj as File).length()
            val signature = "${name}_${size}"
            
            if (seenSignatures.add(signature)) {
                uniqueFilesToProcess.add(item)
            } else {
                Log.d("VideoScanner", "Skipped duplicate file: $name ($size bytes)")
            }
        }

        val uniqueTotal = uniqueFilesToProcess.size
        Log.d("VideoScanner", "Found $uniqueTotal unique videos to process after deduplication")

        // Phase 2: Bulk-load DB cache to avoid N individual SELECT queries
        val allPaths = uniqueFilesToProcess.map { (fileObj, _) ->
            if (fileObj is DocumentFile) fileObj.uri.toString() else (fileObj as File).absolutePath
        }
        val uniquePathsSet = allPaths.toSet()
        val dbCache = buildDbCache(videoDao, allPaths)
        Log.d("VideoScanner", "DB cache loaded: ${dbCache.size} existing entries")

        // --- Cleanup Phase: Delete removed/duplicated files from DB ---
        val pathsToDelete = allExistingVideos.filter { it.filePath !in uniquePathsSet }.map { it.filePath }
        if (pathsToDelete.isNotEmpty()) {
            Log.d("VideoScanner", "Cleaning up ${pathsToDelete.size} stale/duplicate entries from DB")
            for (chunk in pathsToDelete.chunked(DB_CHUNK_SIZE)) {
                videoDao.deleteVideosByPaths(chunk)
            }
        }

        // Phase 3: Process videos in parallel batches
        val categoriesMap = mutableMapOf<String, MutableList<VideoItem>>()
        val isRandom = settingsManager.isRandomPreviewsEnabled()

        val batches = uniqueFilesToProcess.chunked(PARALLEL_WORKERS)
        var processedCount = 0

        for (batch in batches) {
            yield()

            // Check non-premium limit
            if (!isPremium && totalVideosFound >= VIDEO_WITHOUT_PREMIUM) break

            val results = coroutineScope {
                batch.map { (fileObj, categoryName) ->
                    async {
                        try {
                            val path = if (fileObj is DocumentFile) fileObj.uri.toString() else (fileObj as File).absolutePath
                            val cached = dbCache[path]
                            if (cached != null) {
                                Triple(cached, categoryName, null as VideoEntity?)
                            } else {
                                val (item, entity) = createVideoItem(context, fileObj, isRandom, categoryName)
                                Triple(item, categoryName, entity)
                            }
                        } catch (e: Exception) {
                            Log.e("VideoScanner", "Error processing file", e)
                            null
                        }
                    }
                }.awaitAll()
            }

            // Collect results and batch-insert new entities
            val newEntities = mutableListOf<VideoEntity>()
            var currentFolderName = ""

            for (result in results) {
                if (result == null) continue
                if (!isPremium && totalVideosFound >= VIDEO_WITHOUT_PREMIUM) break

                val (videoItem, categoryName, newEntity) = result
                currentFolderName = categoryName

                val list = categoriesMap.getOrPut(categoryName) { mutableListOf() }
                list.add(videoItem)
                totalVideosFound++

                if (newEntity != null) {
                    newEntities.add(newEntity)
                }
            }

            // Batch insert new entities into DB
            if (newEntities.isNotEmpty()) {
                try {
                    videoDao.insertVideos(newEntities)
                } catch (e: Exception) {
                    Log.e("VideoScanner", "Batch insert failed, falling back to individual inserts", e)
                    for (entity in newEntities) {
                        try { videoDao.insertVideo(entity) } catch (_: Exception) {}
                    }
                }
            }

            processedCount += batch.size

            // Emit progress once per batch (throttled)
            emit(ScanUpdate.Progress(processedCount.coerceAtMost(totalToProcess), totalToProcess, currentFolderName))

            // Emit category updates for categories affected by this batch
            val affectedCategories = batch.map { it.second }.distinct()
            for (catName in affectedCategories) {
                categoriesMap[catName]?.let { videos ->
                    emit(ScanUpdate.CategoryFound(VideoCategory(catName, videos.toList())))
                }
            }
        }

        emit(ScanUpdate.Progress(totalToProcess, totalToProcess, ""))
    }.flowOn(Dispatchers.IO)

    /**
     * Build a path -> VideoItem cache from the database in bulk.
     * Chunks queries to stay within Room's bind-variable limit.
     */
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

    /**
     * Create a VideoItem + VideoEntity for a new (uncached) file.
     * Handles both DocumentFile and raw File types.
     */
    private fun createVideoItem(context: Context, fileObj: Any, isRandom: Boolean, categoryName: String): Pair<VideoItem, VideoEntity> {
        return if (fileObj is DocumentFile) {
            val path = fileObj.uri.toString()
            val (duration, thumbPath) = extractDurationAndThumbnail(context, fileObj.uri, path, isRandom)
            val item = VideoItem(
                filePath = path,
                title = fileObj.name ?: "",
                thumbnail = thumbPath ?: "",
                lastPosition = 0L,
                duration = duration,
                previewTimestamp = 0L,
                isFavorite = false,
                fileSize = fileObj.length(),
                isHidden = false,
                folderPath = fileObj.parentFile?.uri?.toString() ?: "",
                categoryName = categoryName
            )
            val entity = VideoEntity(
                filePath = path,
                title = item.title,
                thumbnail = item.thumbnail,
                lastPosition = 0L,
                duration = duration,
                previewTimestamp = 0L,
                folderPath = fileObj.parentFile?.uri?.toString() ?: "",
                lastModified = fileObj.lastModified(),
                categoryName = categoryName,
                isFavorite = false,
                fileSize = fileObj.length(),
                isHidden = false
            )
            item to entity
        } else {
            val file = fileObj as File
            val (duration, thumbPath) = extractDurationAndThumbnail(context, Uri.fromFile(file), file.absolutePath, isRandom)
            val item = VideoItem(
                filePath = file.absolutePath,
                title = file.name,
                thumbnail = thumbPath ?: "",
                lastPosition = 0L,
                duration = duration,
                previewTimestamp = 0L,
                isFavorite = false,
                fileSize = file.length(),
                isHidden = false,
                folderPath = file.parent ?: "",
                categoryName = categoryName
            )
            val entity = VideoEntity(
                filePath = file.absolutePath,
                title = item.title,
                thumbnail = item.thumbnail,
                lastPosition = 0L,
                duration = duration,
                previewTimestamp = 0L,
                folderPath = file.parent ?: "",
                lastModified = file.lastModified(),
                categoryName = categoryName,
                isFavorite = false,
                fileSize = file.length(),
                isHidden = false
            )
            item to entity
        }
    }

    // --- File collection (unchanged logic, cleaned up extension parameter) ---

    private fun collectFilesFromDocument(
        context: Context,
        directory: DocumentFile,
        result: MutableList<Pair<Any, String>>,
        rootCategoryName: String
    ) {
        directory.listFiles().forEach { file ->
            if (file.isDirectory) {
                val categoryName = file.name ?: ""
                collectAllVideosUnder(file, result, categoryName)
            } else {
                val name = file.name?.lowercase(Locale.ROOT) ?: ""
                if (extensionsMatch(name)) {
                    result.add(file to rootCategoryName)
                }
            }
        }
    }

    private fun collectAllVideosUnder(
        directory: DocumentFile,
        result: MutableList<Pair<Any, String>>,
        categoryName: String
    ) {
        directory.listFiles().forEach { file ->
            if (file.isDirectory) {
                collectAllVideosUnder(file, result, categoryName)
            } else {
                val name = file.name?.lowercase(Locale.ROOT) ?: ""
                if (extensionsMatch(name)) {
                    result.add(file to categoryName)
                }
            }
        }
    }

    private fun collectFilesFromRawPath(
        context: Context,
        directory: File,
        result: MutableList<Pair<Any, String>>,
        rootCategoryName: String
    ) {
        directory.listFiles()?.forEach { file ->
            if (file.isDirectory) {
                collectAllVideosUnderRaw(file, result, file.name)
            } else {
                if (extensionsMatch(file.name.lowercase(Locale.ROOT))) {
                    result.add(file to rootCategoryName)
                }
            }
        }
    }

    private fun collectAllVideosUnderRaw(
        directory: File,
        result: MutableList<Pair<Any, String>>,
        categoryName: String
    ) {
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

    // --- Metadata extraction ---

    private fun extractDurationAndThumbnail(context: Context, uri: Uri, path: String, isRandom: Boolean): Pair<Long, String?> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val duration = durationStr?.toLong() ?: 0L

            var bitmap: Bitmap? = null
            var finalTimeUs = 1000000L

            if (duration > 0) {
                // Try up to 3 times to find a "meaningful" (non-black) frame
                val attempts = if (isRandom) 3 else 2
                for (i in 0 until attempts) {
                    val timeUs = if (isRandom) {
                        (0..duration).random() * 1000
                    } else {
                        val factors = listOf(0.1, 0.25, 0.5)
                        (duration * factors[i.coerceAtMost(factors.size - 1)] * 1000).toLong()
                    }
                    
                    val tempBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        // API 27+: Extract scaled frame directly for better performance
                        try {
                            retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 480, 270)
                        } catch (e: Exception) {
                            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        }
                    } else {
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } ?: retriever.frameAtTime
                    
                    if (tempBitmap != null) {
                        if (isBitmapMeaningful(tempBitmap)) {
                            bitmap = tempBitmap
                            finalTimeUs = timeUs
                            break
                        } else {
                            if (i == attempts - 1) {
                                bitmap = tempBitmap
                                finalTimeUs = timeUs
                            } else {
                                tempBitmap.recycle()
                            }
                        }
                    }
                }
            } else {
                bitmap = retriever.getFrameAtTime(1000000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
            }

            var thumbPath: String? = null
            bitmap?.let {
                // Scale down if not already scaled by getScaledFrameAtTime
                val scaled = if (it.width > 480 || it.height > 270) {
                    val aspectRatio = it.width.toFloat() / it.height
                    val (w, h) = if (aspectRatio > 1) {
                        480 to (480 / aspectRatio).toInt()
                    } else {
                        (270 * aspectRatio).toInt() to 270
                    }
                    Bitmap.createScaledBitmap(it, w, h, true).also { s ->
                        if (s !== it) it.recycle()
                    }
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
            retriever.release()
        }
    }

    /**
     * Simple check to see if a bitmap is "meaningful" (not just black/very dark)
     */
    private fun isBitmapMeaningful(bitmap: Bitmap): Boolean {
        val width = bitmap.width
        val height = bitmap.height
        
        // Sample 25 points to calculate average brightness
        var totalBrightness = 0L
        val sampleCount = 25
        
        for (i in 1..5) {
            for (j in 1..5) {
                val x = (width * i / 6)
                val y = (height * j / 6)
                val pixel = bitmap.getPixel(x, y)
                
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                
                totalBrightness += (r + g + b) / 3
            }
        }
        
        val averageBrightness = totalBrightness / sampleCount
        // Threshold: 35 is generally enough to avoid solid black or very dark gradients
        return averageBrightness > 35
    }

    private fun extensionsMatch(name: String): Boolean {
        val dotIndex = name.lastIndexOf('.')
        if (dotIndex < 0) return false
        return supportedExtensions.contains(name.substring(dotIndex + 1))
    }

    /**
     * Deletes thumbnails for videos that are no longer tracked in the database.
     */
    suspend fun cleanupUnusedThumbnails(context: Context) {
        val allVideos = videoDao.getAllVideos()
        val activeThumbnails = allVideos.map { it.thumbnail }.toSet()

        val cacheDir = context.cacheDir
        val thumbFiles = cacheDir.listFiles { file -> 
            file.name.startsWith("thumb_") && (file.name.endsWith(".jpg") || file.name.endsWith(".webp"))
        }

        thumbFiles?.forEach { file ->
            if (!activeThumbnails.contains(file.absolutePath)) {
                Log.d("VideoScanner", "Cleaning up unused thumbnail: ${file.name}")
                file.delete()
            }
        }
    }

    /**
     * Calculates the total size of all thumbnails in the cache directory.
     */
    fun getThumbnailCacheSize(context: Context): Long {
        val cacheDir = context.cacheDir
        val thumbFiles = cacheDir.listFiles { file ->
            file.name.startsWith("thumb_") && (file.name.endsWith(".jpg") || file.name.endsWith(".webp"))
        }
        return thumbFiles?.sumOf { it.length() } ?: 0L
    }
}
