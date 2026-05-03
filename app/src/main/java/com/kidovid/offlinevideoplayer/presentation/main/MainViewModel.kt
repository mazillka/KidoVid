package com.kidovid.offlinevideoplayer.presentation.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.CategoryUsageStats
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoEntity
import com.kidovid.offlinevideoplayer.data.local.VideoUsageStats
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.manager.TimeLimitManager
import com.kidovid.offlinevideoplayer.data.manager.UsageManager
import com.kidovid.offlinevideoplayer.data.scanner.ScanUpdate
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanWorker
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanner
import com.kidovid.offlinevideoplayer.domain.model.VideoCategory
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MainUiState(
    val themeMode: ThemeMode = ThemeMode.COLOR,
    val folders: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val isInitialLoad: Boolean = true,
    val categories: List<VideoCategory> = emptyList(),
    val allVideos: List<VideoItem> = emptyList(),
    val selectedCategory: VideoCategory? = null,
    val showSettings: Boolean = false,
    val showLock: Boolean = false,
    val isPremium: Boolean = false,
    val randomPreviews: Boolean = false,
    val scanProcessed: Int = 0,
    val scanTotal: Int = 0,
    val scanStatusText: String = "",
    val sleepTimer: Int = 0,
    val shuffleTrigger: Int = 0,
    val hasPermission: Boolean = false,
    val showAnimatedSplash: Boolean = true,
    val cacheSize: Long = 0L,
    val showPlayerArrows: Boolean = true,
    val gridColumnsPortrait: Int = 0,
    val gridColumnsLandscape: Int = 0,
    val stickyTopBar: Boolean = true,
    val showFavorites: Boolean = true,
    val showCast: Boolean = true,
    val showLockSetting: Boolean = true,
    val dailyTimeLimit: Int = 0,
    val hiddenFolders: Set<String> = emptySet(),
    val topVideos: List<VideoUsageStats> = emptyList(),
    val categoryStats: List<CategoryUsageStats> = emptyList()
)


@HiltViewModel
class MainViewModel @Inject constructor(
    application: Application,
    private val videoDao: VideoDao,
    private val settingsManager: SettingsManager,
    private val videoScanner: VideoScanner,
    private val timeLimitManager: TimeLimitManager,
    private val usageManager: UsageManager
) : AndroidViewModel(application) {
    private val context get() = getApplication<Application>()

    private val _uiState = MutableStateFlow(
        MainUiState(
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
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _hiddenFolders = MutableStateFlow(settingsManager.getHiddenFolders())

    init {
        observeDatabaseAndScan()
        updateCacheSize()
    }

    fun setPermissionGranted(granted: Boolean) {
        _uiState.update { it.copy(hasPermission = granted) }
    }

    fun setShowSettings(show: Boolean) {
        if (show) refreshUsageStats()
        _uiState.update { it.copy(showSettings = show) }
    }

    fun setShowLock(show: Boolean) {
        _uiState.update { it.copy(showLock = show) }
    }

    fun selectCategory(category: VideoCategory?) {
        _uiState.update { 
            val newShuffle = if (category == null) it.shuffleTrigger + 1 else it.shuffleTrigger
            it.copy(selectedCategory = category, shuffleTrigger = newShuffle) 
        }
    }

    fun addFolder(uriString: String) {
        settingsManager.addRootFolder(uriString)
        _uiState.update { it.copy(
            folders = settingsManager.getRootFolders(),
            isLoading = true,
            scanProcessed = 0,
            scanTotal = 0,
            scanStatusText = ""
        ) }
        refreshScan(showLoading = true)
    }

    fun removeFolder(uriString: String) {
        settingsManager.removeRootFolder(uriString)
        _uiState.update { it.copy(
            folders = settingsManager.getRootFolders(),
            isLoading = true,
            scanProcessed = 0,
            scanTotal = 0,
            scanStatusText = ""
        ) }
        refreshScan(showLoading = true)
    }

    fun updateFolders(newFolders: Set<String>) {
        _uiState.update { it.copy(
            folders = newFolders,
            isLoading = true,
            scanProcessed = 0,
            scanTotal = 0,
            scanStatusText = ""
        ) }
        refreshScan(showLoading = true)
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsManager.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setPremium(isPremium: Boolean) {
        settingsManager.setPremium(isPremium)
        _uiState.update { it.copy(
            isPremium = isPremium,
            isLoading = true,
            scanProcessed = 0,
            scanTotal = 0,
            scanStatusText = ""
        ) }
        // Restart scan based on new premium status
        refreshScan(showLoading = true)
    }

    fun setSleepTimer(timer: Int) {
        settingsManager.setSleepTimer(timer)
        _uiState.update { it.copy(sleepTimer = timer) }
    }

    fun setRandomPreviews(random: Boolean) {
        settingsManager.setRandomPreviewsEnabled(random)
        _uiState.update { it.copy(
            randomPreviews = random,
            isLoading = true,
            scanProcessed = 0,
            scanTotal = 0,
            scanStatusText = ""
        ) }
        // Trigger a rescan if needed, or just let next launch handle it
        refreshScan(showLoading = true)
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

    fun toggleVideoHidden(video: VideoItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val newState = !video.isHidden
            videoDao.updateHidden(video.filePath, newState)
            // Re-update UI manually if needed, or rely on Room observation.
            // Since we observe observeAllVideos, Room will emit new data automatically.
        }
    }

    fun toggleFolderHidden(folderUri: String) {
        val currentHidden = settingsManager.getHiddenFolders()
        if (currentHidden.contains(folderUri)) {
            settingsManager.removeHiddenFolder(folderUri)
        } else {
            settingsManager.addHiddenFolder(folderUri)
        }
        val newHidden = settingsManager.getHiddenFolders()
        _hiddenFolders.value = newHidden
        _uiState.update { it.copy(hiddenFolders = newHidden) }
    }
    
    fun clearLoading() {
        _uiState.update { it.copy(isLoading = false) }
    }

    fun cleanupCache() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            videoScanner.cleanupUnusedThumbnails(context)
            updateCacheSize()
        }
    }

    private fun updateCacheSize() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val size = videoScanner.getThumbnailCacheSize(context)
            _uiState.update { it.copy(cacheSize = size) }
        }
    }

    fun onSplashFinished() {
        _uiState.update { it.copy(showAnimatedSplash = false) }
    }

    private var initialLoadDone = false

    private fun observeDatabaseAndScan() {
        viewModelScope.launch(Dispatchers.IO) {
            combine(
                videoDao.observeAllVideos(),
                _hiddenFolders
            ) { allVideosEntities, _ ->
                allVideosEntities
            }.collect { allVideosEntities ->
                updateUiWithVideos(allVideosEntities)

                if (!initialLoadDone) {
                    initialLoadDone = true
                    refreshScan(showLoading = allVideosEntities.isEmpty())
                }
            }
        }
    }

    private fun updateUiWithVideos(allVideosEntities: List<VideoEntity>) {
        val isPremium = _uiState.value.isPremium
        val favoriteCategoryName = context.getString(R.string.category_favorite)
        val hiddenFolders = settingsManager.getHiddenFolders()

        val allItems = allVideosEntities.map { entity ->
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

        // Filter items for main UI
        val visibleItems = allItems.filter { !it.isHidden && !hiddenFolders.contains(it.folderPath) }

        // Handle favorites
        val showFavorites = _uiState.value.showFavorites
        val favorites = if (showFavorites) visibleItems.filter { it.isFavorite } else emptyList()
        val favoritesToDisplay = if (!isPremium) favorites.take(3) else favorites
        
        val favoriteCategory = if (showFavorites && favoritesToDisplay.isNotEmpty()) {
            VideoCategory(
                name = favoriteCategoryName,
                videos = favoritesToDisplay
            )
        } else null

        // Create a fast lookup for category name
        val categoryMap = allVideosEntities.associate { it.filePath to it.categoryName }
        
        // Handle standard categories
        val categories = visibleItems.groupBy { categoryMap[it.filePath] ?: "" }
            .filterKeys { 
                it.isNotEmpty() && !it.equals(context.getString(R.string.category_all), ignoreCase = true)
            }
            .map { (name, videos) ->
                VideoCategory(name = name, videos = videos)
            }
            .sortedBy { it.name }
            .toMutableList()

        // Prepend favorites category if it exists
        favoriteCategory?.let { categories.add(0, it) }

        _uiState.update { current ->
            // Make sure we keep the selected category reference intact if it still exists
            var newSelected = current.selectedCategory
            if (newSelected != null) {
                newSelected = categories.find { it.name == newSelected?.name }
            }

            current.copy(
                categories = categories,
                allVideos = allItems, // Settings screen needs ALL items to manage hidden ones
                selectedCategory = newSelected,
                isLoading = if (!initialLoadDone && allVideosEntities.isNotEmpty()) false else current.isLoading,
                isInitialLoad = false,
                hiddenFolders = hiddenFolders
            )
        }
    }

    private var scanJob: Job? = null

    private fun refreshScan(showLoading: Boolean = false) {
        // Enqueue background work for persistence
        val scanRequest = OneTimeWorkRequestBuilder<VideoScanWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "VideoScan",
            ExistingWorkPolicy.REPLACE,
            scanRequest
        )

        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val folders = _uiState.value.folders
            if (folders.isEmpty()) {
                _uiState.update { 
                    val favoriteCategoryName = context.getString(R.string.category_favorite)
                    it.copy(
                        isLoading = false,
                        isInitialLoad = false,
                        categories = it.categories.filter { cat -> cat.name == favoriteCategoryName },
                        allVideos = emptyList()
                    )
                }
                return@launch
            }

            // Ensure isLoading is true and reset progress only if showLoading is true
            if (showLoading) {
                _uiState.update { 
                    it.copy(
                        isLoading = true,
                        scanProcessed = 0,
                        scanTotal = 0,
                        scanStatusText = ""
                    )
                }
            }

            try {
                var lastProgressUpdateMillis = 0L
                val progressThrottleInterval = 200L // Emit progress at most every 200ms

                videoScanner.scanCategories(context, folders, _uiState.value.isPremium)
                    .collect { update ->
                        when (update) {
                            is ScanUpdate.Progress -> {
                                val currentTime = System.currentTimeMillis()
                                val isFinished = update.processed >= update.total && update.total > 0
                                
                                if (isFinished || currentTime - lastProgressUpdateMillis >= progressThrottleInterval) {
                                    lastProgressUpdateMillis = currentTime
                                    _uiState.update { current ->
                                        current.copy(
                                            scanProcessed = update.processed,
                                            scanTotal = update.total,
                                            scanStatusText = if (update.currentFolderName.isNotEmpty()) {
                                                context.getString(R.string.scanning_folder, update.currentFolderName)
                                            } else ""
                                        )
                                    }
                                }
                            }
                            is ScanUpdate.CategoryFound -> {
                                // With observeAllVideos, reactive UI updates come directly from Room.
                                // Room observation in observeDatabaseAndScan() handles the UI refresh.
                            }
                        }
                    }
            } finally {
                if (scanJob == coroutineContext[Job]) {
                    _uiState.update { it.copy(isLoading = false, isInitialLoad = false) }
                    updateCacheSize()
                }
            }
        }
    }

}
