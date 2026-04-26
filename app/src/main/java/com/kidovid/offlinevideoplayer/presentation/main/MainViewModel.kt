package com.kidovid.offlinevideoplayer.presentation.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.VideoDatabase
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.scanner.ScanUpdate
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
    val hasPermission: Boolean = false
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
            sleepTimer = SettingsManager.getSleepTimer(context)
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        observeFavorites()
        loadFromDatabaseAndScan()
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
    
    fun clearLoading() {
        _uiState.update { it.copy(isLoading = false) }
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
                        selectedCategory = newSelected
                    )
                }
            }
        }
    }

    private fun loadFromDatabaseAndScan() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val allVideos = videoDao.getAllVideos()
            if (allVideos.isNotEmpty()) {
                val categories = allVideos.groupBy { it.categoryName }.map { (name, entities) ->
                    VideoCategory(
                        name = if (name.isEmpty()) context.getString(R.string.unknown_name) else name,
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
                
                _uiState.update { it.copy(
                    categories = categories,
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
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val folders = _uiState.value.folders
            if (folders.isEmpty()) {
                _uiState.update { 
                    val favoriteCategoryName = context.getString(R.string.category_favorite)
                    it.copy(
                        isLoading = false,
                        isInitialLoad = false,
                        categories = it.categories.filter { cat -> cat.name == favoriteCategoryName }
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
                                    val mutableCategories = current.categories.toMutableList()
                                    val index = mutableCategories.indexOfFirst { it.name == update.category.name }
                                    if (index != -1) {
                                        mutableCategories[index] = update.category
                                    } else {
                                        mutableCategories.add(update.category)
                                    }
                                    current.copy(categories = mutableCategories)
                                }
                            }
                        }
                    }
            } finally {
                if (scanJob == coroutineContext[Job]) {
                    _uiState.update { it.copy(isLoading = false, isInitialLoad = false) }
                }
            }
        }
    }
}
