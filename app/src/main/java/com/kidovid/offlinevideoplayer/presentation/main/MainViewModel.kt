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
        observeFavorites()
        loadFromDatabaseAndScan()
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
        // Restart favorites/scan based on new premium status
        observeFavorites()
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

    private fun observeFavorites() {
        viewModelScope.launch {
            videoDao.observeFavoriteVideos().collect { favorites ->
                _uiState.update { current ->
                    val favoritesToDisplay = if (!current.isPremium) favorites.take(3) else favorites
                    val favoriteFilePaths = favoritesToDisplay.map { it.filePath }.toSet()
                    val favoriteCategoryName = context.getString(R.string.category_favorite)

                    val favoriteCategory = if (favoritesToDisplay.isNotEmpty()) {
                        VideoCategory(
                            name = favoriteCategoryName,
                            videos = favoritesToDisplay.map { entity ->
                                VideoItem(
                                    filePath = entity.filePath,
                                    title = entity.title,
                                    thumbnail = entity.thumbnail,
                                    lastPosition = entity.lastPosition,
                                    duration = entity.duration,
                                    previewTimestamp = entity.previewTimestamp,
                                    isFavorite = entity.isFavorite
                                )
                            }
                        )
                    } else null

                    val mutableCategories = current.categories.toMutableList()
                    val mutableAllVideos = current.allVideos.toMutableList()
                    
                    // Update star state for all categories
                    for (i in mutableCategories.indices) {
                        val cat = mutableCategories[i]
                        if (cat.name == favoriteCategoryName) continue

                        val updatedVideos = cat.videos.map { video ->
                            val shouldBeFavorite = favoriteFilePaths.contains(video.filePath)
                            if (video.isFavorite != shouldBeFavorite) {
                                video.copy(isFavorite = shouldBeFavorite)
                            } else video
                        }
                        if (updatedVideos != cat.videos) {
                            mutableCategories[i] = cat.copy(videos = updatedVideos)
                        }
                    }

                    // Update star state for allVideos
                    for (i in mutableAllVideos.indices) {
                        val video = mutableAllVideos[i]
                        val shouldBeFavorite = favoriteFilePaths.contains(video.filePath)
                        if (video.isFavorite != shouldBeFavorite) {
                            mutableAllVideos[i] = video.copy(isFavorite = shouldBeFavorite)
                        }
                    }

                    // Handle Favorites category position
                    val index = mutableCategories.indexOfFirst { it.name == favoriteCategoryName }
                    var newSelected = current.selectedCategory
                    if (favoriteCategory == null) {
                        if (index != -1) {
                            mutableCategories.removeAt(index)
                            if (current.selectedCategory?.name == favoriteCategoryName) {
                                newSelected = null
                            }
                        }
                    } else {
                        if (index != -1) {
                            mutableCategories[index] = favoriteCategory
                            if (current.selectedCategory?.name == favoriteCategoryName) {
                                newSelected = favoriteCategory
                            }
                        } else {
                            mutableCategories.add(0, favoriteCategory)
                        }
                    }

                    current.copy(
                        categories = mutableCategories,
                        allVideos = mutableAllVideos,
                        selectedCategory = newSelected
                    )
                }
            }
        }
    }

    private fun loadFromDatabaseAndScan() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val allVideosEntities = videoDao.getAllVideos()
            if (allVideosEntities.isNotEmpty()) {
                val allItems = allVideosEntities.map { entity ->
                    VideoItem(
                        filePath = entity.filePath,
                        title = entity.title,
                        thumbnail = entity.thumbnail,
                        lastPosition = entity.lastPosition,
                        duration = entity.duration,
                        previewTimestamp = entity.previewTimestamp,
                        isFavorite = entity.isFavorite
                    )
                }

                val categories = allVideosEntities.groupBy { it.categoryName }
                    .filterKeys { 
                        it.isNotEmpty() && !it.equals(context.getString(R.string.category_all), ignoreCase = true)
                    } // Hide unknown/empty or "All" categories
                    .map { (name, entities) ->
                        VideoCategory(
                            name = name,
                            videos = entities.map { entity ->
                                VideoItem(
                                    filePath = entity.filePath,
                                    title = entity.title,
                                    thumbnail = entity.thumbnail,
                                    lastPosition = entity.lastPosition,
                                    duration = entity.duration,
                                    previewTimestamp = entity.previewTimestamp,
                                    isFavorite = entity.isFavorite
                                )
                            }
                        )
                    }
                    .sortedBy { it.name }
                
                _uiState.update { it.copy(
                    categories = categories,
                    allVideos = allItems,
                    isLoading = false,
                    isInitialLoad = false
                ) }
                // Background scan without blocking UI
                refreshScan(showLoading = false)
            } else {
                // First launch or no videos, show loading
                refreshScan(showLoading = true)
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
                                    if (update.category.name.equals(context.getString(R.string.category_all), ignoreCase = true)) {
                                        return@update current
                                    }

                                    val mutableCategories = current.categories.toMutableList()
                                    val mutableAllVideos = current.allVideos.toMutableList()

                                    // Update categories
                                    if (update.category.name.isNotEmpty()) {
                                        val index = mutableCategories.indexOfFirst { it.name == update.category.name }
                                        if (index != -1) {
                                            mutableCategories[index] = update.category
                                        } else {
                                            mutableCategories.add(update.category)
                                        }

                                        // Re-sort categories (keep Favorite at 0 if it exists)
                                        val favoriteCategoryName = context.getString(R.string.category_favorite)
                                        val favoriteCat = mutableCategories.find { it.name == favoriteCategoryName }
                                        
                                        val othersSorted = mutableCategories
                                            .filter { it.name != favoriteCategoryName }
                                            .sortedBy { it.name }
                                        
                                        mutableCategories.clear()
                                        favoriteCat?.let { mutableCategories.add(it) }
                                        mutableCategories.addAll(othersSorted)
                                    }

                                    // Update allVideos
                                    update.category.videos.forEach { newVideo ->
                                        val index = mutableAllVideos.indexOfFirst { it.filePath == newVideo.filePath }
                                        if (index != -1) {
                                            mutableAllVideos[index] = newVideo
                                        } else {
                                            mutableAllVideos.add(newVideo)
                                        }
                                    }

                                    current.copy(
                                        categories = mutableCategories,
                                        allVideos = mutableAllVideos
                                    )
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
