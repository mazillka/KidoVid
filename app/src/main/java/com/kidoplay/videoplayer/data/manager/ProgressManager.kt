package com.kidoplay.videoplayer.data.manager
import com.kidoplay.videoplayer.R
import com.kidoplay.videoplayer.data.local.*
import com.kidoplay.videoplayer.data.manager.*
import com.kidoplay.videoplayer.data.scanner.*
import com.kidoplay.videoplayer.domain.model.*
import com.kidoplay.videoplayer.presentation.main.*
import com.kidoplay.videoplayer.presentation.player.*
import com.kidoplay.videoplayer.presentation.settings.*
import com.kidoplay.videoplayer.presentation.components.*

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ProgressManager {
    private const val PREFS_NAME = "video_progress_prefs"
    private var cachedPrefs: SharedPreferences? = null

    private fun getPrefs(context: Context): SharedPreferences {
        return cachedPrefs ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also {
            cachedPrefs = it
        }
    }

    suspend fun saveProgress(context: Context, filePath: String, position: Long, duration: Long) = withContext(Dispatchers.IO) {
        getPrefs(context).edit {
            putLong("${filePath}_pos", position)
            putLong("${filePath}_dur", duration)
        }
    }

    suspend fun getProgress(context: Context, filePath: String): Pair<Long, Long> = withContext(Dispatchers.IO) {
        val prefs = getPrefs(context)
        val pos = prefs.getLong("${filePath}_pos", 0L)
        val dur = prefs.getLong("${filePath}_dur", 0L)
        Pair(pos, dur)
    }

    suspend fun savePreviewTimestamp(context: Context, filePath: String, timestamp: Long) = withContext(Dispatchers.IO) {
        getPrefs(context).edit { putLong("${filePath}_preview", timestamp) }
    }

    suspend fun getPreviewTimestamp(context: Context, filePath: String): Long = withContext(Dispatchers.IO) {
        getPrefs(context).getLong("${filePath}_preview", -1L)
    }
}
