package com.kidovid.offlinevideoplayer.presentation.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.VideoDatabase
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.scanner.ScanUpdate
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanWorker
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanner
import com.kidovid.offlinevideoplayer.domain.model.VideoCategory
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val themeMode: SettingsManager.ThemeMode = SettingsManager.ThemeMode.COLOR,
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
    val showPlayerArrows: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val context get() = getApplication<Application>()
    private val videoDao = VideoDatabase.getDatabase(context).videoDao()

    private val _uiState = MutableStateFlow(
        MainUiState(
            themeMode = SettingsManager.getThemeMode(context),
            folders = SettingsManager.getRootFolders(context),
            isPremium = SettingsManager.isPremium(context),
            randomPreviews = SettingsManager.isRandomPreviewsEnabled(context),
            sleepTimer = SettingsManager.getSleepTimer(context),
            showPlayerArrows = SettingsManager.isShowPlayerArrowsEnabled(context)
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        observeDatabaseAndScan()
        updateCacheSize()
    }

    fun setPermissionGranted(granted: Boolean) {
        _uiState.update { it.copy(hasPermission = granted) }
    }

    fun setShowSettings(show: Boolean) {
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
        SettingsManager.addRootFolder(context, uriString)
        _uiState.update { it.copy(
            folders = SettingsManager.getRootFolders(context),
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

    fun setThemeMode(mode: SettingsManager.ThemeMode) {
        SettingsManager.setThemeMode(context, mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setPremium(isPremium: Boolean) {
        SettingsManager.setPremium(context, isPremium)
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
        SettingsManager.setSleepTimer(context, timer)
        _uiState.update { it.copy(sleepTimer = timer) }
    }

    fun setRandomPreviews(random: Boolean) {
        SettingsManager.setRandomPreviewsEnabled(context, random)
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
        SettingsManager.setShowPlayerArrowsEnabled(context, show)
        _uiState.update { it.copy(showPlayerArrows = show) }
    }
    
    fun clearLoading() {
        _uiState.update { it.copy(isLoading = false) }
    }

    fun cleanupCache() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            VideoScanner.cleanupUnusedThumbnails(context)
            updateCacheSize()
        }
    }

    private fun updateCacheSize() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val size = VideoScanner.getThumbnailCacheSize(context)
            _uiState.update { it.copy(cacheSize = size) }
        }
    }

    fun onSplashFinished() {
        _uiState.update { it.copy(showAnimatedSplash = false) }
    }

    private var initialLoadDone = false

    private fun observeDatabaseAndScan() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            videoDao.observeAllVideos().collect { allVideosEntities ->
                val isPremium = _uiState.value.isPremium
                val favoriteCategoryName = context.getString(R.string.category_favorite)

                val allItems = allVideosEntities.map { entity ->
                    VideoItem(
                        filePath = entity.filePath,
                        title = entity.title,
                        thumbnail = entity.thumbnail,
                        lastPosition = entity.lastPosition,
                        duration = entity.duration,
                        previewTimestamp = entity.previewTimestamp,
                        isFavorite = entity.isFavorite,
                        fileSize = entity.fileSize
                    )
                }

                // Handle favorites
                val favorites = allItems.filter { it.isFavorite }
                val favoritesToDisplay = if (!isPremium) favorites.take(3) else favorites
                
                val favoriteCategory = if (favoritesToDisplay.isNotEmpty()) {
                    VideoCategory(
                        name = favoriteCategoryName,
                        videos = favoritesToDisplay
                    )
                } else null

                // Create a fast lookup for category name
                val categoryMap = allVideosEntities.associate { it.filePath to it.categoryName }
                
                // Handle standard categories
                val categories = allItems.groupBy { categoryMap[it.filePath] ?: "" }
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
                        allVideos = allItems,
                        selectedCategory = newSelected,
                        isLoading = if (!initialLoadDone && allVideosEntities.isNotEmpty()) false else current.isLoading,
                        isInitialLoad = false
                    )
                }

                if (!initialLoadDone) {
                    initialLoadDone = true
                    refreshScan(showLoading = allVideosEntities.isEmpty())
                }
            }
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
                VideoScanner.scanCategories(context, folders, _uiState.value.isPremium)
                    .collect { update ->
                        _uiState.update { current ->
                            when (update) {
                                is ScanUpdate.Progress -> {
                                    current.copy(
                                        scanProcessed = update.processed,
                                        scanTotal = update.total,
                                        scanStatusText = if (update.currentFolderName.isNotEmpty()) {
                                            context.getString(R.string.scanning_folder, update.currentFolderName)
                                        } else ""
                                    )
                                }
                                is ScanUpdate.CategoryFound -> {
                                    // With observeAllVideos, reactive UI updates come directly from Room.
                                    // We only need to return current state here to avoid duplication.
                                    current
                                }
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
