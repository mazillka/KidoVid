package com.kidovid.offlinevideoplayer.data.manager

import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode

interface SettingsManager {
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
    fun isShowFavoritesEnabled(): Boolean
    fun setShowFavoritesEnabled(enabled: Boolean)
    fun isShowCastEnabled(): Boolean
    fun setShowCastEnabled(enabled: Boolean)
    fun isShowLockEnabled(): Boolean
    fun setShowLockEnabled(enabled: Boolean)
    /** Whether the player moves on to the next playlist video when one finishes. */
    /** `salt:hash` of the parent PIN, or null when no PIN is set (the math gate is used instead). */
    fun getParentPinHash(): String?
    fun setParentPinHash(hash: String?)
    fun isAutoplayNextEnabled(): Boolean
    fun setAutoplayNextEnabled(enabled: Boolean)

    fun getDailyTimeLimit(): Int
    fun setDailyTimeLimit(minutes: Int)
    fun getTodayTimeUsed(): Long
    fun setTodayTimeUsed(millis: Long)
    fun getLastUsageDate(): String
    fun setLastUsageDate(date: String)
    /** Wall-clock and elapsed-realtime snapshots used to detect clock tampering. */
    fun getLastSeenWallMillis(): Long
    fun getLastSeenElapsedMillis(): Long
    fun setLastSeen(wallMillis: Long, elapsedMillis: Long)

    fun getHiddenFolders(): Set<String>
    fun addHiddenFolder(uri: String)
    fun removeHiddenFolder(uri: String)

    /** Category name -> image URI. */
    fun getCategoryImages(): Map<String, String>
    fun setCategoryImage(categoryName: String, uri: String?)
}
