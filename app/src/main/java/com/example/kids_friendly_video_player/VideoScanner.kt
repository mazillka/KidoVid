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
                        findVideosInDocumentRecursively(context, fileDoc, supportedExtensions, videos)
                        
                        if (videos.isNotEmpty()) {
                            emit(VideoCategory(name = fileDoc.name ?: "Unknown", videos = videos))
                        }
                    } else if (fileDoc.isFile) {
                        val name = fileDoc.name?.lowercase(Locale.ROOT) ?: ""
                        if (extensionsMatch(name, supportedExtensions)) {
                            rootVideos.add(createVideoItem(context, fileDoc))
                        }
                    }
                }

                if (rootVideos.isNotEmpty()) {
                    emit(VideoCategory(name = "Other", videos = rootVideos))
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun createVideoItem(context: Context, fileDoc: DocumentFile): VideoItem {
        val filePath = fileDoc.uri.toString()
        val progress = ProgressManager.getProgress(context, filePath)
        var preview = ProgressManager.getPreviewTimestamp(context, filePath)
        var duration = progress.second

        if (preview == -1L) {
            if (duration <= 0) {
                duration = getDuration(context, fileDoc.uri)
                ProgressManager.saveProgress(context, filePath, progress.first, duration)
            }
            preview = if (duration > 0) duration / 2 else 1000L
            ProgressManager.savePreviewTimestamp(context, filePath, preview)
        }
        
        return VideoItem(
            filePath = filePath,
            title = fileDoc.name?.substringBeforeLast(".") ?: "Unknown",
            thumbnail = filePath,
            lastPosition = progress.first,
            duration = duration,
            previewTimestamp = preview
        )
    }

    private fun getDuration(context: Context, uri: Uri): Long {
        var retriever: MediaMetadataRetriever? = null
        return try {
            retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val time = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            time?.toLong() ?: 0L
        } catch (e: Exception) {
            0L
        } finally {
            try {
                retriever?.release()
            } catch (e: Exception) {}
        }
    }

    private fun extensionsMatch(fileName: String, extensions: List<String>): Boolean {
        val dotIndex = fileName.lastIndexOf('.')
        if (dotIndex == -1) return false
        val ext = fileName.substring(dotIndex + 1)
        return extensions.contains(ext)
    }

    private fun findVideosInDocumentRecursively(
        context: Context,
        directory: DocumentFile,
        extensions: List<String>,
        result: MutableList<VideoItem>
    ) {
        directory.listFiles().forEach { fileDoc ->
            if (fileDoc.isDirectory) {
                findVideosInDocumentRecursively(context, fileDoc, extensions, result)
            } else if (fileDoc.isFile) {
                val name = fileDoc.name?.lowercase(Locale.ROOT) ?: ""
                if (extensionsMatch(name, extensions)) {
                    result.add(createVideoItem(context, fileDoc))
                }
            }
        }
    }
}
