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
import com.kidovid.offlinevideoplayer.di.IoDispatcher
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanner
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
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
    val autoplayNext: Boolean = true,
    val dailyTimeLimit: Int = 0,
    val hiddenFolders: Set<String> = emptySet(),
    val cacheSize: Long = 0L,
    val topVideos: List<VideoUsageStats> = emptyList(),
    val categoryStats: List<CategoryUsageStats> = emptyList(),
    val allVideos: List<VideoItem> = emptyList(),
    val categoryImages: Map<String, String> = emptyMap(),
    val isRegeneratingThumbnails: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    private val settingsManager: SettingsManager,
    private val usageManager: UsageManager,
    private val timeLimitManager: TimeLimitManager,
    private val videoRepository: com.kidovid.offlinevideoplayer.domain.repository.VideoRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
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
            autoplayNext = settingsManager.isAutoplayNextEnabled(),
            dailyTimeLimit = settingsManager.getDailyTimeLimit(),
            hiddenFolders = settingsManager.getHiddenFolders(),
            categoryImages = settingsManager.getCategoryImages()
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refreshUsageStats()
        updateCacheSize()
        loadAllVideos()
    }

    private fun loadAllVideos() {
        viewModelScope.launch(ioDispatcher) {
            videoRepository.observeAllVideos().collect { items ->
                _uiState.update { it.copy(allVideos = items) }
            }
        }
    }

    fun addFolder(uriString: String) {
        settingsManager.addRootFolder(uriString)
        _uiState.update { it.copy(folders = settingsManager.getRootFolders()) }
        
        // Trigger immediate scan for the new folder
        viewModelScope.launch(ioDispatcher) {
            videoRepository.scanCategories(context, settingsManager.getRootFolders(), settingsManager.isPremium())
                .collect {}
        }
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
        val oldPremium = settingsManager.isPremium()
        settingsManager.setPremium(isPremium)
        _uiState.update { it.copy(isPremium = isPremium) }
        
        // If user just got premium, trigger a scan to unlock restricted videos
        if (isPremium && !oldPremium) {
            viewModelScope.launch(ioDispatcher) {
                videoRepository.scanCategories(context, settingsManager.getRootFolders(), true)
                    .collect {}
            }
        }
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

    fun setAutoplayNext(enabled: Boolean) {
        settingsManager.setAutoplayNextEnabled(enabled)
        _uiState.update { it.copy(autoplayNext = enabled) }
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
        viewModelScope.launch(ioDispatcher) {
            videoRepository.updateHidden(video.filePath, !video.isHidden)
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

    fun setCategoryImage(categoryName: String, uri: String?) {
        settingsManager.setCategoryImage(categoryName, uri)
        _uiState.update { it.copy(categoryImages = settingsManager.getCategoryImages()) }
    }

    fun regenerateThumbnails() {
        if (_uiState.value.isRegeneratingThumbnails) return
        _uiState.update { it.copy(isRegeneratingThumbnails = true) }
        viewModelScope.launch(ioDispatcher) {
            try {
                videoRepository.scanCategories(context, settingsManager.getRootFolders(), settingsManager.isPremium(), forceRegenerate = true)
                    .collect {}
                videoRepository.cleanupUnusedThumbnails(context)
            } finally {
                _uiState.update { it.copy(isRegeneratingThumbnails = false) }
                updateCacheSize()
            }
        }
    }

    fun cleanupCache() {
        viewModelScope.launch(ioDispatcher) {
            videoRepository.cleanupUnusedThumbnails(context)
            updateCacheSize()
        }
    }

    fun updateCacheSize() {
        viewModelScope.launch(ioDispatcher) {
            val size = videoRepository.getThumbnailCacheSize(context)
            _uiState.update { it.copy(cacheSize = size) }
        }
    }
}
