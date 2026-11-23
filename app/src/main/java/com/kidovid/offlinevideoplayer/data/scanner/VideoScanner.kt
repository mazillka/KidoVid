package com.kidovid.offlinevideoplayer.data.scanner

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.graphics.get
import androidx.core.graphics.scale
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoEntity
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.domain.model.FREE_VIDEO_LIMIT
import com.kidovid.offlinevideoplayer.domain.model.VideoCategory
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

/**
 * Finds videos in the folders a parent selected, keeps the database in sync with them,
 * and creates preview thumbnails. Progress is reported through [scanCategories].
 */
class VideoScanner(
    private val videoDao: VideoDao,
    private val settingsManager: SettingsManager
) {

    /** A video found on disk, together with the category (folder name) it belongs to. */
    private class FoundVideo(val file: ScanFile, val categoryName: String)

    /** Result of handling one video: [newEntity] is null when the stored entry is still valid. */
    private class ScanResult(val categoryName: String, val newEntity: VideoEntity?)

    fun scanCategories(
        context: Context,
        rootUris: Set<String>,
        isPremium: Boolean,
        forceRegenerate: Boolean = false
    ): Flow<ScanUpdate> = flow {
        Log.d(LOG_TAG, "Starting scan for ${rootUris.size} root folders (Premium: $isPremium)")

        if (rootUris.isEmpty()) {
            // Last folder removed: drop everything that was indexed from it.
            deleteIndexedVideos(videoDao.getAllPaths())
            emit(ScanUpdate.Progress(0, 0, ""))
            return@flow
        }

        emit(ScanUpdate.Progress(0, 0, context.getString(R.string.scanning_searching)))

        val allFound = findVideos(context, rootUris)
        val totalToProcess = allFound.size
        val videos = withoutDuplicates(allFound)

        val currentPaths = videos.map { it.file.path }.toSet()
        deleteIndexedVideos(videoDao.getAllPaths().filter { it !in currentPaths })
        val existingByPath = loadExisting(currentPaths.toList())

        val isRandom = settingsManager.isRandomPreviewsEnabled()
        var totalVideosFound = 0
        var processedCount = 0

        for (batch in videos.chunked(PARALLEL_WORKERS)) {
            yield()
            if (isOverFreeLimit(isPremium, totalVideosFound)) break

            val results = processBatch(context, batch, existingByPath, isRandom, forceRegenerate)

            val newEntities = mutableListOf<VideoEntity>()
            var currentFolderName = ""
            for (result in results) {
                if (isOverFreeLimit(isPremium, totalVideosFound)) break
                currentFolderName = result.categoryName
                totalVideosFound++
                result.newEntity?.let(newEntities::add)
            }
            if (newEntities.isNotEmpty()) videoDao.insertVideos(newEntities)

            processedCount += batch.size
            emit(ScanUpdate.Progress(processedCount.coerceAtMost(totalToProcess), totalToProcess, currentFolderName))
        }

        emit(ScanUpdate.Progress(totalToProcess, totalToProcess, ""))
    }.flowOn(Dispatchers.IO)

    private fun isOverFreeLimit(isPremium: Boolean, videosFound: Int) =
        !isPremium && videosFound >= FREE_VIDEO_LIMIT

    // region Finding videos

    private suspend fun findVideos(context: Context, rootUris: Set<String>): List<FoundVideo> {
        val found = mutableListOf<FoundVideo>()
        val otherCategoryName = context.getString(R.string.category_other)
        for (uriString in rootUris) {
            yield()
            try {
                val root = openRoot(context, uriString) ?: continue
                collectVideos(root, root.name ?: otherCategoryName, otherCategoryName, found)
            } catch (e: Exception) {
                Log.e(LOG_TAG, "Error counting files in $uriString", e)
            }
        }
        return found
    }

    /** Opens a selected root, either a SAF tree URI or a legacy file path. Null if it is not a folder. */
    private fun openRoot(context: Context, uriString: String): ScanFile? {
        val root: ScanFile = if (uriString.startsWith(CONTENT_URI_PREFIX)) {
            DocumentScanFile(DocumentFile.fromTreeUri(context, uriString.toUri()) ?: return null)
        } else {
            PathScanFile(File(uriString))
        }
        return root.takeIf { it.exists && it.isDirectory }
    }

    /** Videos directly in the root belong to the root's category; each subfolder is its own category. */
    private fun collectVideos(root: ScanFile, rootCategoryName: String, fallbackName: String, found: MutableList<FoundVideo>) {
        for (child in root.children()) {
            if (child.isDirectory) {
                collectVideosUnder(child, child.name ?: fallbackName, found)
            } else if (child.isVideo()) {
                found.add(FoundVideo(child, rootCategoryName))
            }
        }
    }

    /** Videos at any depth inside a subfolder all share that subfolder's category. */
    private fun collectVideosUnder(directory: ScanFile, categoryName: String, found: MutableList<FoundVideo>) {
        for (child in directory.children()) {
            if (child.isDirectory) {
                collectVideosUnder(child, categoryName, found)
            } else if (child.isVideo()) {
                found.add(FoundVideo(child, categoryName))
            }
        }
    }

    private fun ScanFile.isVideo() = extensionsMatch(name.orEmpty().lowercase(Locale.ROOT))

    private fun extensionsMatch(name: String): Boolean {
        val dotIndex = name.lastIndexOf('.')
        return if (dotIndex < 0) false else SUPPORTED_EXTENSIONS.contains(name.substring(dotIndex + 1).lowercase())
    }

    /** The same video reachable through two folders is kept once. Files are equal if name and size match. */
    private fun withoutDuplicates(videos: List<FoundVideo>): List<FoundVideo> {
        val seenSignatures = mutableSetOf<String>()
        return videos.filter { seenSignatures.add("${it.file.name.orEmpty()}_${it.file.size}") }
    }

    // endregion

    // region Database sync

    private suspend fun deleteIndexedVideos(paths: List<String>) {
        for (chunk in paths.chunked(DB_CHUNK_SIZE)) videoDao.deleteVideosByPaths(chunk)
    }

    private suspend fun loadExisting(paths: List<String>): Map<String, VideoEntity> {
        val result = HashMap<String, VideoEntity>(paths.size)
        for (chunk in paths.chunked(DB_CHUNK_SIZE)) {
            for (entity in videoDao.getVideosByPaths(chunk)) result[entity.filePath] = entity
        }
        return result
    }

    // endregion

    // region Processing videos

    /** Handles up to [PARALLEL_WORKERS] videos at the same time. A video that fails is skipped. */
    private suspend fun processBatch(
        context: Context,
        batch: List<FoundVideo>,
        existingByPath: Map<String, VideoEntity>,
        isRandom: Boolean,
        forceRegenerate: Boolean
    ): List<ScanResult> = coroutineScope {
        batch.map { video ->
            async {
                try {
                    processVideo(context, video, existingByPath[video.file.path], isRandom, forceRegenerate)
                } catch (e: Exception) {
                    Log.e(LOG_TAG, "Error processing file", e)
                    null
                }
            }
        }.awaitAll().filterNotNull()
    }

    private fun processVideo(
        context: Context,
        video: FoundVideo,
        existing: VideoEntity?,
        isRandom: Boolean,
        forceRegenerate: Boolean
    ): ScanResult {
        val isUpToDate = !forceRegenerate &&
            existing != null &&
            existing.lastModified == video.file.lastModified &&
            hasUsableThumbnail(existing)
        val entity = if (isUpToDate) null else createVideoEntity(context, video, existing, isRandom, forceRegenerate)
        return ScanResult(video.categoryName, entity)
    }

    /** Thumbnails live in cacheDir, which the OS or "Clear cache" can wipe, so check the file still exists. */
    private fun hasUsableThumbnail(entity: VideoEntity) =
        entity.thumbnail.isEmpty() || File(entity.thumbnail).exists()

    /** Builds a fresh entry, keeping what the parent or child already set (favorite, hidden, position). */
    private fun createVideoEntity(
        context: Context,
        video: FoundVideo,
        existing: VideoEntity?,
        isRandom: Boolean,
        uniqueThumbName: Boolean
    ): VideoEntity {
        val file = video.file
        val (duration, thumbnailPath) = extractDurationAndThumbnail(context, file.uri, file.path, isRandom, uniqueThumbName)
        return VideoEntity(
            filePath = file.path,
            title = file.name ?: DEFAULT_VIDEO_TITLE,
            thumbnail = thumbnailPath.orEmpty(),
            lastPosition = existing?.lastPosition ?: 0L,
            duration = duration,
            previewTimestamp = 0L,
            folderPath = file.parentPath,
            lastModified = file.lastModified,
            categoryName = video.categoryName,
            isFavorite = existing?.isFavorite ?: false,
            fileSize = file.size,
            isHidden = existing?.isHidden ?: false
        )
    }

    // endregion

    // region Thumbnails

    private fun extractDurationAndThumbnail(
        context: Context,
        uri: Uri,
        path: String,
        isRandom: Boolean,
        uniqueName: Boolean = false
    ): Pair<Long, String?> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
            val frame = pickFrame(retriever, duration, isRandom)
            // A unique file name also busts Coil's cache, which is keyed by file path.
            val thumbnailPath = frame?.let { saveThumbnail(context, it, path, isRandom || uniqueName) }
            Pair(duration, thumbnailPath)
        } catch (e: Exception) {
            Log.e(LOG_TAG, "Metadata extraction failed for $path", e)
            Pair(0L, null)
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    /**
     * Picks a frame that shows something recognizable. Dark frames (black screens, intro logos) are
     * skipped, but the last attempt is always accepted so every video gets a preview.
     */
    private fun pickFrame(retriever: MediaMetadataRetriever, durationMs: Long, isRandom: Boolean): Bitmap? {
        if (durationMs <= 0) {
            return retriever.getFrameAtTime(UNKNOWN_DURATION_FRAME_TIME_US, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
        }

        val attempts = if (isRandom) RANDOM_FRAME_ATTEMPTS else FIXED_FRAME_ATTEMPTS
        for (attempt in 0 until attempts) {
            val frame = grabFrame(retriever, frameTimeUs(durationMs, attempt, isRandom)) ?: continue
            if (isBitmapMeaningful(frame) || attempt == attempts - 1) return frame
            frame.recycle()
        }
        return null
    }

    private fun frameTimeUs(durationMs: Long, attempt: Int, isRandom: Boolean): Long =
        if (isRandom) {
            (0..durationMs).random() * MICROS_PER_MILLI
        } else {
            (durationMs * (FIRST_FRAME_FRACTION + attempt * FRAME_FRACTION_STEP) * MICROS_PER_MILLI).toLong()
        }

    private fun grabFrame(retriever: MediaMetadataRetriever, timeUs: Long): Bitmap? {
        val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            try {
                retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, THUMBNAIL_MAX_WIDTH_PX, THUMBNAIL_MAX_HEIGHT_PX)
            } catch (e: Exception) {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } else {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
        return frame ?: retriever.frameAtTime
    }

    private fun saveThumbnail(context: Context, frame: Bitmap, videoPath: String, uniqueName: Boolean): String {
        val scaled = scaleToFit(frame)
        val suffix = if (uniqueName) "_${System.currentTimeMillis()}" else ""
        val file = File(context.cacheDir, "$THUMBNAIL_FILE_PREFIX${videoPath.hashCode()}$suffix$THUMBNAIL_FILE_EXTENSION")
        file.outputStream().use { out -> scaled.compress(thumbnailFormat(), THUMBNAIL_QUALITY, out) }
        if (scaled !== frame && !scaled.isRecycled) scaled.recycle()
        return file.absolutePath
    }

    /** Shrinks the frame to fit inside the thumbnail size, keeping its proportions. */
    private fun scaleToFit(bitmap: Bitmap): Bitmap {
        if (bitmap.width <= THUMBNAIL_MAX_WIDTH_PX && bitmap.height <= THUMBNAIL_MAX_HEIGHT_PX) return bitmap
        val aspectRatio = bitmap.width.toFloat() / bitmap.height
        val (width, height) = if (aspectRatio > 1) {
            THUMBNAIL_MAX_WIDTH_PX to (THUMBNAIL_MAX_WIDTH_PX / aspectRatio).toInt()
        } else {
            (THUMBNAIL_MAX_HEIGHT_PX * aspectRatio).toInt() to THUMBNAIL_MAX_HEIGHT_PX
        }
        return bitmap.scale(width, height).also { if (it !== bitmap) bitmap.recycle() }
    }

    @Suppress("DEPRECATION")
    private fun thumbnailFormat() =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP

    /** Samples a grid of pixels and treats the frame as meaningful if it is not mostly dark. */
    private fun isBitmapMeaningful(bitmap: Bitmap): Boolean {
        val cells = BRIGHTNESS_GRID_SIZE + 1
        var totalBrightness = 0L
        for (column in 1..BRIGHTNESS_GRID_SIZE) {
            for (row in 1..BRIGHTNESS_GRID_SIZE) {
                totalBrightness += averageChannel(bitmap[bitmap.width * column / cells, bitmap.height * row / cells])
            }
        }
        return (totalBrightness / (BRIGHTNESS_GRID_SIZE * BRIGHTNESS_GRID_SIZE)) > MIN_MEANINGFUL_BRIGHTNESS
    }

    private fun averageChannel(pixel: Int): Int {
        val red = (pixel shr RED_SHIFT) and CHANNEL_MASK
        val green = (pixel shr GREEN_SHIFT) and CHANNEL_MASK
        val blue = pixel and CHANNEL_MASK
        return (red + green + blue) / COLOR_CHANNELS
    }

    suspend fun cleanupUnusedThumbnails(context: Context) {
        val activeThumbnails = videoDao.getAllThumbnails().toSet()
        thumbnailFiles(context)
            .filter { it.absolutePath !in activeThumbnails }
            .forEach { it.delete() }
    }

    fun getThumbnailCacheSize(context: Context): Long = thumbnailFiles(context).sumOf { it.length() }

    private fun thumbnailFiles(context: Context): List<File> =
        context.cacheDir.listFiles { file ->
            file.name.startsWith(THUMBNAIL_FILE_PREFIX) &&
                (file.name.endsWith(THUMBNAIL_FILE_EXTENSION) || file.name.endsWith(LEGACY_THUMBNAIL_EXTENSION))
        }.orEmpty().toList()

    // endregion

    private companion object {
        const val LOG_TAG = "VideoScanner"
        const val CONTENT_URI_PREFIX = "content://"
        const val DEFAULT_VIDEO_TITLE = "Video"

        const val PARALLEL_WORKERS = 4
        const val DB_CHUNK_SIZE = 500

        const val THUMBNAIL_QUALITY = 60
        const val THUMBNAIL_MAX_WIDTH_PX = 480
        const val THUMBNAIL_MAX_HEIGHT_PX = 270
        const val THUMBNAIL_FILE_PREFIX = "thumb_"
        const val THUMBNAIL_FILE_EXTENSION = ".webp"
        const val LEGACY_THUMBNAIL_EXTENSION = ".jpg"

        const val RANDOM_FRAME_ATTEMPTS = 3
        const val FIXED_FRAME_ATTEMPTS = 2
        const val FIRST_FRAME_FRACTION = 0.1
        const val FRAME_FRACTION_STEP = 0.15
        const val MICROS_PER_MILLI = 1000L
        const val UNKNOWN_DURATION_FRAME_TIME_US = 1_000_000L

        // Brightness check: sample a 5 x 5 grid; an average channel value of 35 (out of 255) or less is "dark".
        const val BRIGHTNESS_GRID_SIZE = 5
        const val MIN_MEANINGFUL_BRIGHTNESS = 35
        const val RED_SHIFT = 16
        const val GREEN_SHIFT = 8
        const val CHANNEL_MASK = 0xFF
        const val COLOR_CHANNELS = 3

        val SUPPORTED_EXTENSIONS = setOf("mp4", "mkv", "avi", "mov", "webm", "m4v", "3gp", "ts", "flv", "wmv")
    }
}

/**
 * A file or folder the scanner can read, whether it comes from the storage access framework
 * (a `content://` tree) or from a plain file path on older Android versions.
 */
private sealed interface ScanFile {
    val name: String?
    val exists: Boolean
    val isDirectory: Boolean
    val uri: Uri
    val path: String
    val size: Long
    val lastModified: Long
    val parentPath: String

    fun children(): List<ScanFile>
}

private class DocumentScanFile(private val document: DocumentFile) : ScanFile {
    override val name: String? get() = document.name
    override val exists: Boolean get() = document.exists()
    override val isDirectory: Boolean get() = document.isDirectory
    override val uri: Uri get() = document.uri
    override val path: String get() = document.uri.toString()
    override val size: Long get() = document.length()
    override val lastModified: Long get() = document.lastModified()
    override val parentPath: String get() = document.parentFile?.uri?.toString().orEmpty()

    override fun children(): List<ScanFile> = document.listFiles().map(::DocumentScanFile)
}

private class PathScanFile(private val file: File) : ScanFile {
    override val name: String? get() = file.name
    override val exists: Boolean get() = file.exists()
    override val isDirectory: Boolean get() = file.isDirectory
    override val uri: Uri get() = Uri.fromFile(file)
    override val path: String get() = file.absolutePath
    override val size: Long get() = file.length()
    override val lastModified: Long get() = file.lastModified()
    override val parentPath: String get() = file.parent.orEmpty()

    override fun children(): List<ScanFile> = file.listFiles().orEmpty().map(::PathScanFile)
}
