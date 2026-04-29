package com.kidovid.offlinevideoplayer.data.manager

interface ProgressManager {
    suspend fun saveProgress(filePath: String, position: Long, duration: Long)
    suspend fun getProgress(filePath: String): Pair<Long, Long>
    suspend fun savePreviewTimestamp(filePath: String, timestamp: Long)
    suspend fun getPreviewTimestamp(filePath: String): Long
}
