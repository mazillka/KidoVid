package com.kidovid.offlinevideoplayer.presentation.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.di.IoDispatcher
import com.kidovid.offlinevideoplayer.data.local.VideoDao
import com.kidovid.offlinevideoplayer.data.local.VideoEntity
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.scanner.ScanUpdate
import com.kidovid.offlinevideoplayer.data.scanner.VideoScanner
import com.kidovid.offlinevideoplayer.domain.model.FREE_FAVORITE_LIMIT
import com.kidovid.offlinevideoplayer.domain.model.FREE_VIDEO_LIMIT
import com.kidovid.offlinevideoplayer.domain.model.VideoCategory
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class MainUiState(
    val themeMode: ThemeMode = ThemeMode.COLOR,
    val folders: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val isInitialLoad: Boolean = true,
    val categories: List<VideoCategory> = emptyList(),
    val allVideos: List<VideoItem> = emptyList(),
    val selectedCategory: VideoCategory? = null,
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
    val categoryImages: Map<String, String> = emptyMap(),
    val userAgeStatus: com.kidovid.offlinevideoplayer.data.manager.UserAgeStatus = com.kidovid.offlinevideoplayer.data.manager.UserAgeStatus.NOT_APPLICABLE,
)


@HiltViewModel
class MainViewModel @Inject constructor(
    application: Application,
    private val videoRepository: com.kidovid.offlinevideoplayer.domain.repository.VideoRepository,
    private val settingsManager: com.kidovid.offlinevideoplayer.data.manager.SettingsManager,
    private val ageSignalsManager: com.kidovid.offlinevideoplayer.data.manager.AgeSignalsManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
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
            hiddenFolders = settingsManager.getHiddenFolders(),
            categoryImages = settingsManager.getCategoryImages()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _hiddenFolders = MutableStateFlow(settingsManager.getHiddenFolders())

    init {
        observeDatabaseAndScan()
        updateCacheSize()
        observeAgeSignals()
    }

    private fun observeAgeSignals() {
        viewModelScope.launch {
            ageSignalsManager.refreshAgeSignals()
            ageSignalsManager.ageSignalInfo.collect { info ->
                _uiState.update { it.copy(userAgeStatus = info.status) }
            }
        }
    }

    fun setPermissionGranted(granted: Boolean) {
        _uiState.update { it.copy(hasPermission = granted) }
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
        refreshSettings()
        refreshScan(showLoading = true)
    }

    fun setPremium(isPremium: Boolean) {
        settingsManager.setPremium(isPremium)
        refreshSettings()
    }

    fun refreshSettings() {
        val hiddenFolders = settingsManager.getHiddenFolders()
        _hiddenFolders.value = hiddenFolders
        
        val oldPremium = _uiState.value.isPremium
        val newPremium = settingsManager.isPremium()
        val foldersChanged = _uiState.value.folders != settingsManager.getRootFolders()

        _uiState.update { it.copy(
            themeMode = settingsManager.getThemeMode(),
            folders = settingsManager.getRootFolders(),
            isPremium = newPremium,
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
            hiddenFolders = hiddenFolders,
            categoryImages = settingsManager.getCategoryImages()
        ) }

        // If user just got premium, trigger a scan to unlock all videos
        // Folders can be added/removed in Settings; resync the library so removed folders disappear.
        if ((newPremium && !oldPremium) || foldersChanged) {
            refreshScan(showLoading = true)
        }
    }

    fun clearLoading() {
        _uiState.update { it.copy(isLoading = false) }
    }

    private fun updateCacheSize() {
        viewModelScope.launch(ioDispatcher) {
            val size = videoRepository.getThumbnailCacheSize(context)
            _uiState.update { it.copy(cacheSize = size) }
        }
    }

    fun onSplashFinished() {
        _uiState.update { it.copy(showAnimatedSplash = false) }
    }

    private var initialLoadDone = false

    // Cache of the last computed category structure so that emissions where only
    // per-item fields (e.g. playback position autosaved every few seconds) changed
    // can skip the groupBy/sort recompute below and just patch item data in place.
    private data class VideoStructureKey(
        val categoryName: String,
        val isFavorite: Boolean,
        val isHidden: Boolean,
        val folderPath: String
    )

    private data class StructureContext(
        val showFavorites: Boolean,
        val isPremium: Boolean,
        val hiddenFolders: Set<String>
    )

    private var lastStructureKeys: Map<String, VideoStructureKey> = emptyMap()
    private var lastStructureContext: StructureContext? = null
    private var lastVisibleItems: List<VideoItem> = emptyList()
    private var lastFinalCategories: List<VideoCategory> = emptyList()

    private fun observeDatabaseAndScan() {
        viewModelScope.launch(ioDispatcher) {
            combine(
                videoRepository.observeAllVideos(),
                _hiddenFolders
            ) { allVideos, _ ->
                allVideos
            }.collect { allVideos ->
                updateUiWithVideos(allVideos)

                if (!initialLoadDone) {
                    initialLoadDone = true
                    refreshScan(showLoading = allVideos.isEmpty())
                }
            }
        }
    }

    // Playback position/duration live in a separate progress table that isn't wired into
    // observeAllVideos() (see VideoDatabase.kt), so the grid won't pick up a freshly-saved
    // position on its own. Call this when returning to the grid (e.g. from the player) to
    // patch the currently displayed items with up-to-date progress without a full recompute.
    fun refreshProgress() {
        viewModelScope.launch(ioDispatcher) {
            val paths = lastVisibleItems.map { it.filePath }
            if (paths.isEmpty()) return@launch
            val refreshed = videoRepository.getVideosByPaths(paths).associateBy { it.filePath }
            if (refreshed.isEmpty()) return@launch

            val patchedVisible = lastVisibleItems.map { refreshed[it.filePath] ?: it }
            val patchedCategories = lastFinalCategories.map { category ->
                category.copy(videos = category.videos.map { refreshed[it.filePath] ?: it })
            }
            lastVisibleItems = patchedVisible
            lastFinalCategories = patchedCategories

            _uiState.update { current ->
                var newSelected = current.selectedCategory
                if (newSelected != null) {
                    newSelected = patchedCategories.find { it.name == newSelected.name }
                }
                current.copy(
                    categories = patchedCategories,
                    allVideos = patchedVisible,
                    selectedCategory = newSelected
                )
            }
        }
    }

    fun toggleFavorite(video: VideoItem, onLimitReached: () -> Unit) {
        viewModelScope.launch(ioDispatcher) {
            val toggled = videoRepository.toggleFavoriteWithLimit(video, _uiState.value.isPremium)
            if (!toggled) {
                withContext(Dispatchers.Main) {
                    onLimitReached()
                }
            }
        }
    }

    private fun updateUiWithVideos(dbItems: List<VideoItem>) {
        // Videos indexed while premium stay in the DB after it lapses; enforce the free cap here too.
        val allItems = if (_uiState.value.isPremium) dbItems else dbItems.take(FREE_VIDEO_LIMIT)
        val isPremium = _uiState.value.isPremium
        val hiddenFolders = settingsManager.getHiddenFolders()
        val showFavorites = _uiState.value.showFavorites
        val structureContext = StructureContext(showFavorites, isPremium, hiddenFolders)

        val newStructureKeys = allItems.associate {
            it.filePath to VideoStructureKey(it.categoryName, it.isFavorite, it.isHidden, it.folderPath)
        }

        val canUseFastPath = structureContext == lastStructureContext && newStructureKeys == lastStructureKeys

        val visibleItems: List<VideoItem>
        val finalCategories: List<VideoCategory>

        if (canUseFastPath) {
            // Only per-item fields (playback position, thumbnail, preview timestamp, etc.)
            // changed - membership/grouping is identical, so patch items in place instead
            // of re-running groupBy/sort over the whole library.
            val itemsByPath = allItems.associateBy { it.filePath }
            visibleItems = lastVisibleItems.map { itemsByPath.getValue(it.filePath) }
            finalCategories = lastFinalCategories.map { category ->
                category.copy(videos = category.videos.map { itemsByPath.getValue(it.filePath) })
            }
        } else {
            val favoriteCategoryName = context.getString(R.string.category_favorite)
            visibleItems = allItems.filter { !it.isHidden && !hiddenFolders.contains(it.folderPath) }

            val favorites = if (showFavorites) visibleItems.filter { it.isFavorite } else emptyList()
            val favoritesToDisplay = if (!isPremium) favorites.take(FREE_FAVORITE_LIMIT) else favorites

            val favoriteCategory = if (showFavorites && favoritesToDisplay.isNotEmpty()) {
                VideoCategory(
                    name = favoriteCategoryName,
                    videos = favoritesToDisplay
                )
            } else null

            val categories = visibleItems.groupBy { it.categoryName }
                .filterKeys {
                    it.isNotEmpty() && !it.equals(context.getString(R.string.category_all), ignoreCase = true)
                }
                .map { (name, videos) ->
                    VideoCategory(name = name, videos = videos)
                }
                .sortedBy { it.name }
                .toList()

            finalCategories = favoriteCategory?.let { categories.toMutableList().apply { add(0, it) } } ?: categories
        }

        lastStructureKeys = newStructureKeys
        lastStructureContext = structureContext
        lastVisibleItems = visibleItems
        lastFinalCategories = finalCategories

        _uiState.update { current ->
            var newSelected = current.selectedCategory
            if (newSelected != null) {
                newSelected = finalCategories.find { it.name == newSelected.name }
            }

            current.copy(
                categories = finalCategories,
                allVideos = visibleItems,
                selectedCategory = newSelected,
                isLoading = if (!initialLoadDone && dbItems.isNotEmpty()) false else current.isLoading,
                isInitialLoad = false,
                hiddenFolders = hiddenFolders
            )
        }
    }

    private var scanJob: Job? = null

    fun rescan() = refreshScan(showLoading = true)

    private fun refreshScan(showLoading: Boolean = false) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val folders = _uiState.value.folders
            if (folders.isEmpty()) {
                videoRepository.scanCategories(context, folders, _uiState.value.isPremium).collect {}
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
                val progressThrottleInterval = 200L

                videoRepository.scanCategories(context, folders, _uiState.value.isPremium)
                    .collect { update ->
                        when (update) {
                            is ScanUpdate.Progress -> {
                                val currentTime = System.currentTimeMillis()
                                val isFinished = (update.processed >= update.total && update.total > 0)
                                
                                if (isFinished || (currentTime - lastProgressUpdateMillis >= progressThrottleInterval)) {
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
                            is ScanUpdate.CategoryFound -> {}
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
