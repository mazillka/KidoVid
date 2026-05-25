package com.kidovid.offlinevideoplayer.presentation.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kidovid.offlinevideoplayer.data.local.CategoryUsageStats
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoUsageStats
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.manager.TimeLimitManager
import com.kidovid.offlinevideoplayer.data.manager.UsageManager
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanner
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.COLOR,
    val folders: Set<String> = emptySet(),
    val isPremium: Boolean = false,
    val randomPreviews: Boolean = false,
    val sleepTimer: Int = 0,
    val showPlayerArrows: Boolean = true,
    val gridColumnsPortrait: Int = 0,
    val gridColumnsLandscape: Int = 0,
    val stickyTopBar: Boolean = true,
    val showFavorites: Boolean = true,
    val showCast: Boolean = true,
    val showLockSetting: Boolean = true,
    val dailyTimeLimit: Int = 0,
    val hiddenFolders: Set<String> = emptySet(),
    val cacheSize: Long = 0L,
    val topVideos: List<VideoUsageStats> = emptyList(),
    val categoryStats: List<CategoryUsageStats> = emptyList(),
    val allVideos: List<VideoItem> = emptyList()
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    private val settingsManager: SettingsManager,
    private val usageManager: UsageManager,
    private val timeLimitManager: TimeLimitManager,
    private val videoScanner: VideoScanner,
    private val videoDao: VideoDao
) : AndroidViewModel(application) {

    private val context get() = getApplication<Application>()

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            themeMode = settingsManager.getThemeMode(),
            folders = settingsManager.getRootFolders(),
            isPremium = settingsManager.isPremium(),
            randomPreviews = settingsManager.isRandomPreviewsEnabled(),
            sleepTimer = settingsManager.getSleepTimer(),
            showPlayerArrows = settingsManager.isShowPlayerArrowsEnabled(),
            gridColumnsPortrait = settingsManager.getGridColumnsPortrait(),
            gridColumnsLandscape = settingsManager.getGridColumnsLandscape(),
            stickyTopBar = settingsManager.isStickyTopBarEnabled(),
            showFavorites = settingsManager.isShowFavoritesEnabled(),
            showCast = settingsManager.isShowCastEnabled(),
            showLockSetting = settingsManager.isShowLockEnabled(),
            dailyTimeLimit = settingsManager.getDailyTimeLimit(),
            hiddenFolders = settingsManager.getHiddenFolders()
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refreshUsageStats()
        updateCacheSize()
        loadAllVideos()
    }

    private fun loadAllVideos() {
        viewModelScope.launch(Dispatchers.IO) {
            videoDao.observeAllVideos().collect { entities ->
                val items = entities.map { entity ->
                    VideoItem(
                        filePath = entity.filePath,
                        title = entity.title,
                        thumbnail = entity.thumbnail,
                        lastPosition = entity.lastPosition,
                        duration = entity.duration,
                        previewTimestamp = entity.previewTimestamp,
                        isFavorite = entity.isFavorite,
                        fileSize = entity.fileSize,
                        isHidden = entity.isHidden,
                        folderPath = entity.folderPath,
                        categoryName = entity.categoryName
                    )
                }
                _uiState.update { it.copy(allVideos = items) }
            }
        }
    }

    fun addFolder(uriString: String) {
        settingsManager.addRootFolder(uriString)
        _uiState.update { it.copy(folders = settingsManager.getRootFolders()) }
    }

    fun removeFolder(uriString: String) {
        settingsManager.removeRootFolder(uriString)
        _uiState.update { it.copy(folders = settingsManager.getRootFolders()) }
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsManager.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setPremium(isPremium: Boolean) {
        settingsManager.setPremium(isPremium)
        _uiState.update { it.copy(isPremium = isPremium) }
    }

    fun setSleepTimer(timer: Int) {
        settingsManager.setSleepTimer(timer)
        _uiState.update { it.copy(sleepTimer = timer) }
    }

    fun setRandomPreviews(random: Boolean) {
        settingsManager.setRandomPreviewsEnabled(random)
        _uiState.update { it.copy(randomPreviews = random) }
    }

    fun setShowPlayerArrows(show: Boolean) {
        settingsManager.setShowPlayerArrowsEnabled(show)
        _uiState.update { it.copy(showPlayerArrows = show) }
    }

    fun setGridColumnsPortrait(columns: Int) {
        settingsManager.setGridColumnsPortrait(columns)
        _uiState.update { it.copy(gridColumnsPortrait = columns) }
    }

    fun setGridColumnsLandscape(columns: Int) {
        settingsManager.setGridColumnsLandscape(columns)
        _uiState.update { it.copy(gridColumnsLandscape = columns) }
    }

    fun setStickyTopBar(sticky: Boolean) {
        settingsManager.setStickyTopBarEnabled(sticky)
        _uiState.update { it.copy(stickyTopBar = sticky) }
    }

    fun setShowFavorites(show: Boolean) {
        settingsManager.setShowFavoritesEnabled(show)
        _uiState.update { it.copy(showFavorites = show) }
    }

    fun setShowCast(show: Boolean) {
        settingsManager.setShowCastEnabled(show)
        _uiState.update { it.copy(showCast = show) }
    }

    fun setShowLockSetting(show: Boolean) {
        settingsManager.setShowLockEnabled(show)
        _uiState.update { it.copy(showLockSetting = show) }
    }

    fun setDailyTimeLimit(minutes: Int) {
        settingsManager.setDailyTimeLimit(minutes)
        _uiState.update { it.copy(dailyTimeLimit = minutes) }
        timeLimitManager.checkLimit()
    }

    fun toggleFolderHidden(folderUri: String) {
        val currentHidden = settingsManager.getHiddenFolders()
        if (currentHidden.contains(folderUri)) {
            settingsManager.removeHiddenFolder(folderUri)
        } else {
            settingsManager.addHiddenFolder(folderUri)
        }
        _uiState.update { it.copy(hiddenFolders = settingsManager.getHiddenFolders()) }
    }

    fun toggleVideoHidden(video: VideoItem) {
        viewModelScope.launch(Dispatchers.IO) {
            videoDao.updateHidden(video.filePath, !video.isHidden)
        }
    }

    fun refreshUsageStats() {
        viewModelScope.launch {
            val topVideos = usageManager.getTopVideos()
            val categoryStats = usageManager.getCategoryStats()
            _uiState.update { it.copy(topVideos = topVideos, categoryStats = categoryStats) }
        }
    }

    fun clearUsageStats() {
        viewModelScope.launch {
            usageManager.clearUsage()
            refreshUsageStats()
        }
    }

    fun cleanupCache() {
        viewModelScope.launch(Dispatchers.IO) {
            videoScanner.cleanupUnusedThumbnails(context)
            updateCacheSize()
        }
    }

    fun updateCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val size = videoScanner.getThumbnailCacheSize(context)
            _uiState.update { it.copy(cacheSize = size) }
        }
    }
}
