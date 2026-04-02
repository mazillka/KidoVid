package com.example.kids_friendly_video_player

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object SettingsManager {
    private const val PREFS_NAME = "settings_prefs"
    private const val KEY_ROOT_FOLDERS = "root_folders"
    private const val KEY_GRID_COLUMNS_PORTRAIT = "grid_columns_portrait"
    private const val KEY_GRID_COLUMNS_LANDSCAPE = "grid_columns_landscape"
    private const val KEY_HORIZONTAL_SCROLL = "horizontal_scroll"

    private var cachedPrefs: SharedPreferences? = null

    private fun getPrefs(context: Context): SharedPreferences {
        return cachedPrefs ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also {
            cachedPrefs = it
        }
    }

    fun addRootFolder(context: Context, uri: String) {
        val folders = getRootFolders(context).toMutableSet()
        folders.add(uri)
        getPrefs(context).edit { putStringSet(KEY_ROOT_FOLDERS, folders) }
    }

    fun removeRootFolder(context: Context, uri: String) {
        val folders = getRootFolders(context).toMutableSet()
        folders.remove(uri)
        getPrefs(context).edit { putStringSet(KEY_ROOT_FOLDERS, folders) }
    }

    fun getRootFolders(context: Context): Set<String> {
        return getPrefs(context).getStringSet(KEY_ROOT_FOLDERS, emptySet()) ?: emptySet()
    }

    fun setGridColumnsPortrait(context: Context, columns: Int) {
        getPrefs(context).edit { putInt(KEY_GRID_COLUMNS_PORTRAIT, columns) }
    }

    fun getGridColumnsPortrait(context: Context): Int {
        return getPrefs(context).getInt(KEY_GRID_COLUMNS_PORTRAIT, 0)
    }

    fun setGridColumnsLandscape(context: Context, columns: Int) {
        getPrefs(context).edit { putInt(KEY_GRID_COLUMNS_LANDSCAPE, columns) }
    }

    fun getGridColumnsLandscape(context: Context): Int {
        return getPrefs(context).getInt(KEY_GRID_COLUMNS_LANDSCAPE, 0)
    }

    fun setHorizontalScroll(context: Context, horizontal: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_HORIZONTAL_SCROLL, horizontal) }
    }

    fun isHorizontalScroll(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_HORIZONTAL_SCROLL, false)
    }
}
