package com.kidovid.offlinevideoplayer.presentation.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kidovid.offlinevideoplayer.data.manager.ProgressManager
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.manager.UsageManager
import com.kidovid.offlinevideoplayer.di.IoDispatcher
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.domain.repository.VideoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class PlayerUiState(
    val currentVideo: VideoItem? = null,
    val playlist: List<VideoItem> = emptyList(),
    val isFavorite: Boolean = false,
    val isPremium: Boolean = false,
    val isPlaying: Boolean = true,
    val showOverlay: Boolean = false,
    val isLocked: Boolean = false,
    val currentPosition: Long = 0L,
    val totalDuration: Long = 0L,
    val showPlayerArrows: Boolean = true,
    val showFavorites: Boolean = true,
    val showCast: Boolean = true,
    val showLockSetting: Boolean = true,
    val autoplayNext: Boolean = true
)

@HiltViewModel
class VideoPlayerViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val videoRepository: VideoRepository,
    private val settingsManager: SettingsManager,
    private val progressManager: ProgressManager,
    private val usageManager: UsageManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val initialVideo: VideoItem? = savedStateHandle["video"]

    private val _uiState = MutableStateFlow(
        PlayerUiState(
            currentVideo = initialVideo,
            isFavorite = initialVideo?.isFavorite ?: false,
            currentPosition = initialVideo?.lastPosition ?: 0L,
            showPlayerArrows = settingsManager.isShowPlayerArrowsEnabled(),
            showFavorites = settingsManager.isShowFavoritesEnabled(),
            showCast = settingsManager.isShowCastEnabled(),
            showLockSetting = settingsManager.isShowLockEnabled(),
            autoplayNext = settingsManager.isAutoplayNextEnabled()
        )
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    init {
        val playlistPaths: ArrayList<String>? = savedStateHandle["playlist_paths"]

        viewModelScope.launch {
            if (initialVideo != null) {
                val progress = progressManager.getProgress(initialVideo.filePath)
                val updatedVideo = initialVideo.copy(lastPosition = progress.first, duration = progress.second)
                _uiState.update { it.copy(currentVideo = updatedVideo, isFavorite = updatedVideo.isFavorite, currentPosition = updatedVideo.lastPosition) }
            }
            if (playlistPaths != null && playlistPaths.isNotEmpty()) {
                val videosMap = videoRepository.getVideosByPaths(playlistPaths).associateBy { it.filePath }
                val orderedPlaylist = playlistPaths.mapNotNull { videosMap[it] }
                _uiState.update { it.copy(playlist = orderedPlaylist) }
            }
        }
    }

    fun setPlaying(playing: Boolean) {
        _uiState.update { it.copy(isPlaying = playing) }
    }

    fun setLocked(locked: Boolean) {
        _uiState.update { it.copy(isLocked = locked) }
    }

    fun setShowOverlay(show: Boolean) {
        _uiState.update { it.copy(showOverlay = show) }
    }

    fun updatePosition(position: Long, duration: Long) {
        _uiState.update { it.copy(currentPosition = position, totalDuration = duration) }
    }

    fun savePlaybackProgress(position: Long, duration: Long) {
        val video = _uiState.value.currentVideo ?: return
        viewModelScope.launch(ioDispatcher) {
            progressManager.saveProgress(video.filePath, position, duration)
        }
    }

    fun toggleFavorite(video: VideoItem, onLimitReached: () -> Unit) {
        viewModelScope.launch(ioDispatcher) {
            val toggled = videoRepository.toggleFavoriteWithLimit(video, settingsManager.isPremium())
            if (!toggled) {
                withContext(Dispatchers.Main) {
                    onLimitReached()
                }
            } else {
                _uiState.update { current ->
                    if (current.currentVideo?.filePath == video.filePath) {
                        current.copy(
                            isFavorite = !video.isFavorite,
                            currentVideo = current.currentVideo.copy(isFavorite = !video.isFavorite)
                        )
                    } else current
                }
            }
        }
    }

    fun recordUsage(video: VideoItem, durationWatched: Long) {
        viewModelScope.launch(ioDispatcher) {
            usageManager.recordUsage(video, video.categoryName, durationWatched)
        }
    }

    fun onVideoSelected(video: VideoItem) {
        viewModelScope.launch {
            val progress = progressManager.getProgress(video.filePath)
            val updatedVideo = video.copy(lastPosition = progress.first, duration = progress.second)
            _uiState.update { it.copy(
                currentVideo = updatedVideo,
                isFavorite = updatedVideo.isFavorite,
                currentPosition = updatedVideo.lastPosition
            ) }
            savedStateHandle["video"] = updatedVideo
        }
    }

    fun playNext() {
        val state = _uiState.value
        val currentVideo = state.currentVideo ?: return
        val playlist = state.playlist
        val currentIndex = playlist.indexOfFirst { it.filePath == currentVideo.filePath }
        if (currentIndex != -1 && currentIndex < playlist.size - 1) {
            onVideoSelected(playlist[currentIndex + 1])
            _uiState.update { it.copy(showOverlay = false) }
        }
    }

    fun playPrev() {
        val state = _uiState.value
        val currentVideo = state.currentVideo ?: return
        val playlist = state.playlist
        val currentIndex = playlist.indexOfFirst { it.filePath == currentVideo.filePath }
        if (currentIndex != -1 && currentIndex > 0) {
            onVideoSelected(playlist[currentIndex - 1])
            _uiState.update { it.copy(showOverlay = false) }
        }
    }
}
