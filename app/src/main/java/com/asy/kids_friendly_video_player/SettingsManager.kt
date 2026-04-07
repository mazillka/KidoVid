package com.asy.kids_friendly_video_player

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object SettingsManager {
    private const val PREFS_NAME = "settings_prefs"
    private const val KEY_ROOT_FOLDERS = "root_folders"
    private const val KEY_GRID_COLUMNS_PORTRAIT = "grid_columns_portrait"
    private const val KEY_GRID_COLUMNS_LANDSCAPE = "grid_columns_landscape"
    private const val KEY_HORIZONTAL_SCROLL = "horizontal_scroll"
    private const val KEY_THEME_MODE = "theme_mode" // 0: Dark, 1: Light, 2: OLED, 3: Color

    private var cachedPrefs: SharedPreferences? = null

    enum class ThemeMode {
        DARK, LIGHT, OLED, COLOR
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return cachedPrefs ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also {
            cachedPrefs = it
        }
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        getPrefs(context).edit { putInt(KEY_THEME_MODE, mode.ordinal) }
    }

    fun getThemeMode(context: Context): ThemeMode {
        val ordinal = getPrefs(context).getInt(KEY_THEME_MODE, ThemeMode.COLOR.ordinal)
        return ThemeMode.entries.toTypedArray().getOrElse(ordinal) { ThemeMode.COLOR }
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
        val folders = getPrefs(context).getStringSet(KEY_ROOT_FOLDERS, null)
        if (folders == null) {
            return emptySet()
        }
        return folders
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
}
