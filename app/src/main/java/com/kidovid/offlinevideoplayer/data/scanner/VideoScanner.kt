package com.kidovid.offlinevideoplayer.data.scanner

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoDatabase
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

object VideoScanner {

    private const val PARALLEL_WORKERS = 4
    private const val THUMBNAIL_QUALITY = 60
    private const val DB_CHUNK_SIZE = 500

    private val supportedExtensions = setOf("mp4", "mkv", "avi", "mov", "webm", "m4v", "3gp", "ts", "flv", "wmv")

    fun scanCategories(context: Context, rootUris: Set<String>, isPremium: Boolean): Flow<ScanUpdate> = flow {
        val database = VideoDatabase.getDatabase(context)
        val videoDao = database.videoDao()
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
                        val rootCategoryName = rootDoc.name ?: context.getString(R.string.unknown_name)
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

        // Phase 2: Bulk-load DB cache to avoid N individual SELECT queries
        val allPaths = allFilesToProcess.map { (fileObj, _) ->
            if (fileObj is DocumentFile) fileObj.uri.toString() else (fileObj as File).absolutePath
        }
        val dbCache = buildDbCache(videoDao, allPaths)
        Log.d("VideoScanner", "DB cache loaded: ${dbCache.size} existing entries")

        // Phase 3: Process videos in parallel batches
        val categoriesMap = mutableMapOf<String, MutableList<VideoItem>>()
        val isRandom = SettingsManager.isRandomPreviewsEnabled(context)

        val batches = allFilesToProcess.chunked(PARALLEL_WORKERS)
        var processedCount = 0

        for (batch in batches) {
            yield()

            // Check non-premium limit
            if (!isPremium && totalVideosFound >= 10) break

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
                if (!isPremium && totalVideosFound >= 7) break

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
                    isFavorite = entity.isFavorite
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
                title = fileObj.name ?: context.getString(R.string.unknown_name),
                thumbnail = thumbPath ?: "",
                lastPosition = 0L,
                duration = duration,
                previewTimestamp = 0L,
                isFavorite = false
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
                isFavorite = false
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
                isFavorite = false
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
                isFavorite = false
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
                val categoryName = file.name ?: context.getString(R.string.unknown_name)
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

            val timeUs = if (isRandom && duration > 0) {
                (0..duration).random() * 1000
            } else {
                1000000L
            }

            val bitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime

            var thumbPath: String? = null
            bitmap?.let {
                // Scale down the bitmap to reduce I/O and storage
                val scaled = if (it.width > 320 || it.height > 180) {
                    val aspectRatio = it.width.toFloat() / it.height
                    val (w, h) = if (aspectRatio > 1) {
                        320 to (320 / aspectRatio).toInt()
                    } else {
                        (180 * aspectRatio).toInt() to 180
                    }
                    Bitmap.createScaledBitmap(it, w, h, true).also { scaled ->
                        if (scaled !== it) it.recycle()
                    }
                } else it

                val suffix = if (isRandom) "_${System.currentTimeMillis()}" else ""
                val thumbFile = File(context.cacheDir, "thumb_${path.hashCode()}$suffix.jpg")
                thumbFile.outputStream().use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, THUMBNAIL_QUALITY, out)
                }
                if (scaled !== bitmap) scaled.recycle()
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

    private fun extensionsMatch(name: String): Boolean {
        val dotIndex = name.lastIndexOf('.')
        if (dotIndex < 0) return false
        return supportedExtensions.contains(name.substring(dotIndex + 1))
    }
}
