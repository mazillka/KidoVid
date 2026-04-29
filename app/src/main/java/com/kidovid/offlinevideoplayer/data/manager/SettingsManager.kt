package com.kidovid.offlinevideoplayer.data.manager

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.kidovid.offlinevideoplayer.BuildConfig

object SettingsManager {
    private const val PREFS_NAME = "settings_prefs"
    private const val KEY_ROOT_FOLDERS = "root_folders"
    private const val KEY_GRID_COLUMNS_PORTRAIT = "grid_columns_portrait"
    private const val KEY_GRID_COLUMNS_LANDSCAPE = "grid_columns_landscape"
    private const val KEY_THEME_MODE = "theme_mode" // 0: Dark, 1: Light, 2: OLED, 3: Color
    private const val KEY_IS_PREMIUM = "is_premium"
    private const val KEY_SLEEP_TIMER = "sleep_timer_minutes"
    private const val KEY_RANDOM_PREVIEWS = "random_previews"
    private const val KEY_SHOW_PLAYER_ARROWS = "show_player_arrows"

    private var cachedPrefs: SharedPreferences? = null

    enum class ThemeMode {
        DARK, LIGHT, OLED, COLOR
    }

    private fun getPrefs(context: Context): SharedPreferences {
        return cachedPrefs ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also {
            cachedPrefs = it
        }
    }

    fun isPremium(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_IS_PREMIUM, BuildConfig.IS_TEST_MODE)
    }

    fun setPremium(context: Context, premium: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_IS_PREMIUM, premium) }
    }

    fun getSleepTimer(context: Context): Int {
        return getPrefs(context).getInt(KEY_SLEEP_TIMER, 0)
    }

    fun setSleepTimer(context: Context, minutes: Int) {
        getPrefs(context).edit { putInt(KEY_SLEEP_TIMER, minutes) }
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

    fun isRandomPreviewsEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_RANDOM_PREVIEWS, true)
    }

    fun setRandomPreviewsEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_RANDOM_PREVIEWS, enabled) }
    }

    fun isShowPlayerArrowsEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_SHOW_PLAYER_ARROWS, true)
    }

    fun setShowPlayerArrowsEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit { putBoolean(KEY_SHOW_PLAYER_ARROWS, enabled) }
    }
}
