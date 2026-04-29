package com.kidovid.offlinevideoplayer.data.manager

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.kidovid.offlinevideoplayer.BuildConfig
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode

interface SettingsManager {
    fun isPremium(): Boolean
    fun setPremium(premium: Boolean)
    fun getSleepTimer(): Int
    fun setSleepTimer(minutes: Int)
    fun setThemeMode(mode: ThemeMode)
    fun getThemeMode(): ThemeMode
    fun addRootFolder(uri: String)
    fun removeRootFolder(uri: String)
    fun getRootFolders(): Set<String>
    fun setGridColumnsPortrait(columns: Int)
    fun getGridColumnsPortrait(): Int
    fun setGridColumnsLandscape(columns: Int)
    fun getGridColumnsLandscape(): Int
    fun isRandomPreviewsEnabled(): Boolean
    fun setRandomPreviewsEnabled(enabled: Boolean)
    fun isShowPlayerArrowsEnabled(): Boolean
    fun setShowPlayerArrowsEnabled(enabled: Boolean)
    fun isStickyTopBarEnabled(): Boolean
    fun setStickyTopBarEnabled(enabled: Boolean)
}

class SettingsManagerImpl(private val context: Context) : SettingsManager {

    private val PREFS_NAME = "settings_prefs"
    private val KEY_ROOT_FOLDERS = "root_folders"
    private val KEY_GRID_COLUMNS_PORTRAIT = "grid_columns_portrait"
    private val KEY_GRID_COLUMNS_LANDSCAPE = "grid_columns_landscape"
    private val KEY_THEME_MODE = "theme_mode" // 0: Dark, 1: Light, 2: OLED, 3: Color
    private val KEY_IS_PREMIUM = "is_premium"
    private val KEY_SLEEP_TIMER = "sleep_timer_minutes"
    private val KEY_RANDOM_PREVIEWS = "random_previews"
    private val KEY_SHOW_PLAYER_ARROWS = "show_player_arrows"
    private val KEY_STICKY_TOP_BAR = "sticky_top_bar"

    private var cachedPrefs: SharedPreferences? = null

    private fun getPrefs(): SharedPreferences {
        return cachedPrefs ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also {
            cachedPrefs = it
        }
    }

    override fun isPremium(): Boolean {
        return getPrefs().getBoolean(KEY_IS_PREMIUM, BuildConfig.IS_TEST_MODE)
    }

    override fun setPremium(premium: Boolean) {
        getPrefs().edit { putBoolean(KEY_IS_PREMIUM, premium) }
    }

    override fun getSleepTimer(): Int {
        return getPrefs().getInt(KEY_SLEEP_TIMER, 0)
    }

    override fun setSleepTimer(minutes: Int) {
        getPrefs().edit { putInt(KEY_SLEEP_TIMER, minutes) }
    }

    override fun setThemeMode(mode: ThemeMode) {
        getPrefs().edit { putInt(KEY_THEME_MODE, mode.ordinal) }
    }

    override fun getThemeMode(): ThemeMode {
        val ordinal = getPrefs().getInt(KEY_THEME_MODE, ThemeMode.COLOR.ordinal)
        return ThemeMode.entries.toTypedArray().getOrElse(ordinal) { ThemeMode.COLOR }
    }

    override fun addRootFolder(uri: String) {
        val folders = getRootFolders().toMutableSet()
        folders.add(uri)
        getPrefs().edit { putStringSet(KEY_ROOT_FOLDERS, folders) }
    }

    override fun removeRootFolder(uri: String) {
        val folders = getRootFolders().toMutableSet()
        folders.remove(uri)
        getPrefs().edit { putStringSet(KEY_ROOT_FOLDERS, folders) }
    }

    override fun getRootFolders(): Set<String> {
        val folders = getPrefs().getStringSet(KEY_ROOT_FOLDERS, null)
        if (folders == null) {
            return emptySet()
        }
        return folders
    }

    override fun setGridColumnsPortrait(columns: Int) {
        getPrefs().edit { putInt(KEY_GRID_COLUMNS_PORTRAIT, columns) }
    }

    override fun getGridColumnsPortrait(): Int {
        return getPrefs().getInt(KEY_GRID_COLUMNS_PORTRAIT, 0)
    }

    override fun setGridColumnsLandscape(columns: Int) {
        getPrefs().edit { putInt(KEY_GRID_COLUMNS_LANDSCAPE, columns) }
    }

    override fun getGridColumnsLandscape(): Int {
        return getPrefs().getInt(KEY_GRID_COLUMNS_LANDSCAPE, 0)
    }

    override fun isRandomPreviewsEnabled(): Boolean {
        return getPrefs().getBoolean(KEY_RANDOM_PREVIEWS, true)
    }

    override fun setRandomPreviewsEnabled(enabled: Boolean) {
        getPrefs().edit { putBoolean(KEY_RANDOM_PREVIEWS, enabled) }
    }

    override fun isShowPlayerArrowsEnabled(): Boolean {
        return getPrefs().getBoolean(KEY_SHOW_PLAYER_ARROWS, true)
    }

    override fun setShowPlayerArrowsEnabled(enabled: Boolean) {
        getPrefs().edit { putBoolean(KEY_SHOW_PLAYER_ARROWS, enabled) }
    }

    override fun isStickyTopBarEnabled(): Boolean {
        return getPrefs().getBoolean(KEY_STICKY_TOP_BAR, true)
    }

    override fun setStickyTopBarEnabled(enabled: Boolean) {
        getPrefs().edit { putBoolean(KEY_STICKY_TOP_BAR, enabled) }
    }
}
