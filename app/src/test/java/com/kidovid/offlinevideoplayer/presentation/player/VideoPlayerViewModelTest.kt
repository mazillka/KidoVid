package com.kidovid.offlinevideoplayer.presentation.player

import androidx.lifecycle.SavedStateHandle
import com.kidovid.offlinevideoplayer.data.manager.ProgressManager
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.manager.UsageManager
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.domain.repository.VideoRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VideoPlayerViewModelTest {

    private val videoRepository = mockk<VideoRepository>()
    private val settingsManager = mockk<SettingsManager>()
    private val progressManager = mockk<ProgressManager>()
    private val usageManager = mockk<UsageManager>(relaxed = true)
    private val testDispatcher = StandardTestDispatcher()

    private val video = VideoItem(
        filePath = "content://test/video.mp4",
        title = "Test Video",
        thumbnail = "",
        duration = 60_000L
    )

    private fun buildViewModel(savedStateHandle: SavedStateHandle) = VideoPlayerViewModel(
        savedStateHandle,
        videoRepository,
        settingsManager,
        progressManager,
        usageManager
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { settingsManager.isPremium() } returns false
        every { settingsManager.isShowPlayerArrowsEnabled() } returns true
        every { settingsManager.isShowFavoritesEnabled() } returns true
        every { settingsManager.isShowCastEnabled() } returns true
        every { settingsManager.isShowLockEnabled() } returns true
        coEvery { progressManager.getProgress(any()) } returns Pair(5_000L, 60_000L)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // Regression test for a race condition: currentVideo used to be set only inside
    // init {}'s viewModelScope.launch, which resolves progressManager.getProgress()
    // asynchronously. The very first Compose frame observed currentVideo == null before
    // that coroutine ran, tripping a "no video, finish the activity" guard and closing
    // the player before it ever showed anything. currentVideo must be non-null
    // synchronously, before the test dispatcher is ever advanced.
    @Test
    fun `currentVideo is populated synchronously before the progress coroutine runs`() {
        val savedStateHandle = SavedStateHandle(mapOf("video" to video))

        val viewModel = buildViewModel(savedStateHandle)

        val state = viewModel.uiState.value
        assertNotNull(state.currentVideo)
        assertEquals(video.filePath, state.currentVideo?.filePath)
    }

    @Test
    fun `currentVideo stays null when no video was passed in`() {
        val viewModel = buildViewModel(SavedStateHandle())

        assertNull(viewModel.uiState.value.currentVideo)
    }
}
