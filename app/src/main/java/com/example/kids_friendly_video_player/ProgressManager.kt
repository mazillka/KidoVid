package com.example.kids_friendly_video_player

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object ProgressManager {
    private const val PREFS_NAME = "video_progress_prefs"
    private var cachedPrefs: SharedPreferences? = null

    private fun getPrefs(context: Context): SharedPreferences {
        return cachedPrefs ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also {
            cachedPrefs = it
        }
    }

    fun saveProgress(context: Context, filePath: String, position: Long, duration: Long) {
        getPrefs(context).edit {
            putLong("${filePath}_pos", position)
                .putLong("${filePath}_dur", duration)
        }
    }

    fun getProgress(context: Context, filePath: String): Pair<Long, Long> {
        val prefs = getPrefs(context)
        val pos = prefs.getLong("${filePath}_pos", 0L)
        val dur = prefs.getLong("${filePath}_dur", 0L)
        return Pair(pos, dur)
    }

    fun savePreviewTimestamp(context: Context, filePath: String, timestamp: Long) {
        getPrefs(context).edit { putLong("${filePath}_preview", timestamp) }
    }

    fun getPreviewTimestamp(context: Context, filePath: String): Long {
        return getPrefs(context).getLong("${filePath}_preview", -1L)
    }
}
