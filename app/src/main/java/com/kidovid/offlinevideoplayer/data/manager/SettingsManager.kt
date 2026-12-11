package com.kidovid.offlinevideoplayer.data.manager

import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsManager : TimeLimitStore {
    /**
     * Emits whenever a user setting changes, so screens can re-read settings instead of being told to.
     * Time-limit bookkeeping (usage, last-seen clocks) is saved every minute and does not emit.
     */
    val changes: Flow<Unit>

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


    fun getHiddenFolders(): Set<String>
    fun addHiddenFolder(uri: String)
    fun removeHiddenFolder(uri: String)

    /** Category name -> image URI. */
    fun getCategoryImages(): Map<String, String>
    fun setCategoryImage(categoryName: String, uri: String?)
}
