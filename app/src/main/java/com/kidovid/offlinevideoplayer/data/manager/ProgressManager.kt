package com.kidovid.offlinevideoplayer.data.manager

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

    /**
     * Creates a safe, compact key from a file path using hashCode.
     * Raw file paths (especially content:// URIs) can contain special characters
     * that are problematic as SharedPreferences keys.
     */
    private fun safeKey(filePath: String): String = "v_${filePath.hashCode()}"

    suspend fun saveProgress(context: Context, filePath: String, position: Long, duration: Long) = withContext(Dispatchers.IO) {
        val key = safeKey(filePath)
        getPrefs(context).edit {
            putLong("${key}_pos", position)
            putLong("${key}_dur", duration)
        }
    }

    suspend fun getProgress(context: Context, filePath: String): Pair<Long, Long> = withContext(Dispatchers.IO) {
        val prefs = getPrefs(context)
        val key = safeKey(filePath)
        var pos = prefs.getLong("${key}_pos", 0L)
        var dur = prefs.getLong("${key}_dur", 0L)

        // Migrate from legacy raw-path keys if new key has no data
        if (pos == 0L && dur == 0L) {
            val legacyPos = prefs.getLong("${filePath}_pos", 0L)
            val legacyDur = prefs.getLong("${filePath}_dur", 0L)
            if (legacyPos > 0L || legacyDur > 0L) {
                pos = legacyPos
                dur = legacyDur
                prefs.edit {
                    putLong("${key}_pos", pos)
                    putLong("${key}_dur", dur)
                    remove("${filePath}_pos")
                    remove("${filePath}_dur")
                }
            }
        }

        Pair(pos, dur)
    }

    suspend fun savePreviewTimestamp(context: Context, filePath: String, timestamp: Long) = withContext(Dispatchers.IO) {
        val key = safeKey(filePath)
        getPrefs(context).edit { putLong("${key}_preview", timestamp) }
    }

    suspend fun getPreviewTimestamp(context: Context, filePath: String): Long = withContext(Dispatchers.IO) {
        val prefs = getPrefs(context)
        val key = safeKey(filePath)
        var value = prefs.getLong("${key}_preview", -1L)

        // Migrate from legacy raw-path keys
        if (value == -1L) {
            val legacyValue = prefs.getLong("${filePath}_preview", -1L)
            if (legacyValue != -1L) {
                value = legacyValue
                prefs.edit {
                    putLong("${key}_preview", value)
                    remove("${filePath}_preview")
                }
            }
        }

        value
    }

    /**
     * Remove progress entries for videos that are no longer tracked.
     * Call this alongside thumbnail cleanup to prevent SharedPreferences bloat.
     */
    suspend fun cleanupOrphanedEntries(context: Context, activeFilePaths: Set<String>) = withContext(Dispatchers.IO) {
        val prefs = getPrefs(context)
        val activeKeys = activeFilePaths.map { safeKey(it) }.toSet()
        val allKeys = prefs.all.keys
        val suffixes = listOf("_pos", "_dur", "_preview")

        val keysToRemove = allKeys.filter { prefKey ->
            // Only process keys that have one of our known suffixes
            val suffix = suffixes.firstOrNull { prefKey.endsWith(it) } ?: return@filter false
            val baseKey = prefKey.removeSuffix(suffix)
            // Remove if the base key starts with our prefix but isn't in active set
            baseKey.startsWith("v_") && !activeKeys.contains(baseKey)
        }

        if (keysToRemove.isNotEmpty()) {
            prefs.edit {
                keysToRemove.forEach { remove(it) }
            }
        }
    }
}
