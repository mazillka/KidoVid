package com.kidovid.offlinevideoplayer.data.manager

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import javax.inject.Inject
import javax.inject.Singleton
import android.content.SharedPreferences
import androidx.core.content.edit
import com.kidovid.offlinevideoplayer.BuildConfig
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode

@Singleton
class SettingsManagerImpl @Inject constructor(@ApplicationContext private val context: Context) : SettingsManager {

    private val PREFS_NAME = "settings_prefs"
    private val KEY_ROOT_FOLDERS = "root_folders"
    private val KEY_GRID_COLUMNS_PORTRAIT = "grid_columns_portrait"
    private val KEY_GRID_COLUMNS_LANDSCAPE = "grid_columns_landscape"
    private val KEY_THEME_MODE = "theme_mode"
    private val KEY_SLEEP_TIMER = "sleep_timer_minutes"
    private val KEY_RANDOM_PREVIEWS = "random_previews"
    private val KEY_SHOW_PLAYER_ARROWS = "show_player_arrows"
    private val KEY_STICKY_TOP_BAR = "sticky_top_bar"
    private val KEY_SHOW_FAVORITES = "show_favorites"
    private val KEY_SHOW_CAST = "show_cast"
    private val KEY_SHOW_LOCK = "show_lock"
    private val KEY_AUTOPLAY_NEXT = "autoplay_next"
    private val KEY_PARENT_PIN_HASH = "parent_pin_hash"
    private val KEY_DAILY_TIME_LIMIT = "daily_time_limit"
    private val KEY_TODAY_TIME_USED = "today_time_used"
    private val KEY_LAST_USAGE_DATE = "last_usage_date"
    private val KEY_LAST_SEEN_WALL = "last_seen_wall"
    private val KEY_LAST_SEEN_ELAPSED = "last_seen_elapsed"
    private val KEY_HIDDEN_FOLDERS = "hidden_folders"
    private val KEY_CATEGORY_IMAGES = "category_images"

    private val timeTrackingKeys =
        setOf(KEY_TODAY_TIME_USED, KEY_LAST_USAGE_DATE, KEY_LAST_SEEN_WALL, KEY_LAST_SEEN_ELAPSED)

    private var cachedPrefs: SharedPreferences? = null

    private fun getPrefs(): SharedPreferences {
        return cachedPrefs ?: context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also {
            cachedPrefs = it
        }
    }

    override val changes: Flow<Unit> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key !in timeTrackingKeys) trySend(Unit)
        }
        val prefs = getPrefs()
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate()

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
        return getPrefs().getStringSet(KEY_ROOT_FOLDERS, null) ?: emptySet()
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

    override fun isShowFavoritesEnabled(): Boolean {
        return getPrefs().getBoolean(KEY_SHOW_FAVORITES, true)
    }

    override fun setShowFavoritesEnabled(enabled: Boolean) {
        getPrefs().edit { putBoolean(KEY_SHOW_FAVORITES, enabled) }
    }

    override fun isShowCastEnabled(): Boolean {
        return getPrefs().getBoolean(KEY_SHOW_CAST, true)
    }

    override fun setShowCastEnabled(enabled: Boolean) {
        getPrefs().edit { putBoolean(KEY_SHOW_CAST, enabled) }
    }

    override fun isShowLockEnabled(): Boolean {
        return getPrefs().getBoolean(KEY_SHOW_LOCK, true)
    }

    override fun setShowLockEnabled(enabled: Boolean) {
        getPrefs().edit { putBoolean(KEY_SHOW_LOCK, enabled) }
    }

    override fun getParentPinHash(): String? = getPrefs().getString(KEY_PARENT_PIN_HASH, null)

    override fun setParentPinHash(hash: String?) {
        getPrefs().edit { if (hash == null) remove(KEY_PARENT_PIN_HASH) else putString(KEY_PARENT_PIN_HASH, hash) }
    }

    override fun isAutoplayNextEnabled(): Boolean {
        return getPrefs().getBoolean(KEY_AUTOPLAY_NEXT, true)
    }

    override fun setAutoplayNextEnabled(enabled: Boolean) {
        getPrefs().edit { putBoolean(KEY_AUTOPLAY_NEXT, enabled) }
    }

    override fun getDailyTimeLimit(): Int {
        return getPrefs().getInt(KEY_DAILY_TIME_LIMIT, 0)
    }

    override fun setDailyTimeLimit(minutes: Int) {
        getPrefs().edit { putInt(KEY_DAILY_TIME_LIMIT, minutes) }
    }

    override fun getTodayTimeUsed(): Long {
        return getPrefs().getLong(KEY_TODAY_TIME_USED, 0L)
    }

    override fun setTodayTimeUsed(millis: Long) {
        getPrefs().edit { putLong(KEY_TODAY_TIME_USED, millis) }
    }

    override fun getLastUsageDate(): String {
        return getPrefs().getString(KEY_LAST_USAGE_DATE, "") ?: ""
    }

    override fun setLastUsageDate(date: String) {
        getPrefs().edit { putString(KEY_LAST_USAGE_DATE, date) }
    }

    override fun getLastSeenWallMillis(): Long = getPrefs().getLong(KEY_LAST_SEEN_WALL, 0L)

    override fun getLastSeenElapsedMillis(): Long = getPrefs().getLong(KEY_LAST_SEEN_ELAPSED, 0L)

    override fun setLastSeen(wallMillis: Long, elapsedMillis: Long) {
        getPrefs().edit {
            putLong(KEY_LAST_SEEN_WALL, wallMillis)
            putLong(KEY_LAST_SEEN_ELAPSED, elapsedMillis)
        }
    }

    override fun getHiddenFolders(): Set<String> {
        return getPrefs().getStringSet(KEY_HIDDEN_FOLDERS, null) ?: emptySet()
    }

    override fun addHiddenFolder(uri: String) {
        val folders = getHiddenFolders().toMutableSet()
        folders.add(uri)
        getPrefs().edit { putStringSet(KEY_HIDDEN_FOLDERS, folders) }
    }

    override fun removeHiddenFolder(uri: String) {
        val folders = getHiddenFolders().toMutableSet()
        folders.remove(uri)
        getPrefs().edit { putStringSet(KEY_HIDDEN_FOLDERS, folders) }
    }

    override fun getCategoryImages(): Map<String, String> {
        val json = org.json.JSONObject(getPrefs().getString(KEY_CATEGORY_IMAGES, null) ?: "{}")
        return json.keys().asSequence().associateWith { json.getString(it) }
    }

    override fun setCategoryImage(categoryName: String, uri: String?) {
        val json = org.json.JSONObject(getPrefs().getString(KEY_CATEGORY_IMAGES, null) ?: "{}")
        if (uri == null) json.remove(categoryName) else json.put(categoryName, uri)
        getPrefs().edit { putString(KEY_CATEGORY_IMAGES, json.toString()) }
    }
}
