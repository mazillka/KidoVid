package com.kidovid.offlinevideoplayer.presentation.player

import androidx.lifecycle.SavedStateHandle
import com.kidovid.offlinevideoplayer.data.manager.ProgressManager
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.manager.UsageManager
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.domain.repository.VideoRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VideoPlayerViewModelTest {
    private val videoRepository = mockk<VideoRepository>(relaxed = true)
    private val settingsManager = mockk<SettingsManager>()
    private val progressManager = mockk<ProgressManager>(relaxed = true)
    private val usageManager = mockk<UsageManager>(relaxed = true)
    private val testDispatcher = StandardTestDispatcher()

    private val first = video("first", isFavorite = false)
    private val second = video("second", isFavorite = true)

    private fun buildViewModel(savedStateHandle: SavedStateHandle) = VideoPlayerViewModel(
        savedStateHandle,
        videoRepository,
        settingsManager,
        progressManager,
        usageManager,
        PlaybackQueue(),
        testDispatcher
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { settingsManager.isShowPlayerArrowsEnabled() } returns true
        every { settingsManager.isShowFavoritesEnabled() } returns true
        every { settingsManager.isShowCastEnabled() } returns true
        every { settingsManager.isShowLockEnabled() } returns true
        every { settingsManager.isAutoplayNextEnabled() } returns true
        coEvery { progressManager.getProgress(any()) } returns (5_000L to 60_000L)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `currentVideo is populated synchronously before the progress coroutine runs`() {
        val viewModel = buildViewModel(SavedStateHandle(mapOf("video" to first)))

        val state = viewModel.uiState.value

        assertNotNull(state.currentVideo)
        assertEquals(first.filePath, state.currentVideo?.filePath)
    }

    @Test
    fun `currentVideo stays null when no video was passed in`() {
        val viewModel = buildViewModel(SavedStateHandle())

        assertNull(viewModel.uiState.value.currentVideo)
    }

    @Test
    fun `initial progress replaces stale intent progress asynchronously`() = runTest(testDispatcher) {
        val viewModel = buildViewModel(SavedStateHandle(mapOf("video" to first)))

        advanceUntilIdle()

        assertEquals(5_000L, viewModel.uiState.value.currentPosition)
        assertEquals(60_000L, viewModel.uiState.value.currentVideo?.duration)
    }

    @Test
    fun `playlist follows intent path order and skips missing videos`() = runTest(testDispatcher) {
        coEvery { videoRepository.getVideosByPaths(listOf("first", "missing", "second")) } returns
            listOf(second, first)
        val handle = SavedStateHandle(
            mapOf(
                "video" to first,
                "playlist_paths" to arrayListOf("first", "missing", "second")
            )
        )

        val viewModel = buildViewModel(handle)
        advanceUntilIdle()

        assertEquals(listOf("first", "second"), viewModel.uiState.value.playlist.map { it.filePath })
    }

    @Test
    fun `playNext selects next video saves state and hides overlay`() = runTest(testDispatcher) {
        coEvery { videoRepository.getVideosByPaths(any()) } returns listOf(first, second)
        coEvery { progressManager.getProgress("second") } returns (7_000L to 70_000L)
        val handle = SavedStateHandle(
            mapOf("video" to first, "playlist_paths" to arrayListOf("first", "second"))
        )
        val viewModel = buildViewModel(handle)
        advanceUntilIdle()
        viewModel.setShowOverlay(true)

        viewModel.playNext()
        advanceUntilIdle()

        assertEquals("second", viewModel.uiState.value.currentVideo?.filePath)
        assertEquals(7_000L, viewModel.uiState.value.currentPosition)
        assertFalse(viewModel.uiState.value.showOverlay)
        assertEquals("second", handle.get<VideoItem>("video")?.filePath)
    }

    @Test
    fun `playPrev at first item leaves selection unchanged`() = runTest(testDispatcher) {
        coEvery { videoRepository.getVideosByPaths(any()) } returns listOf(first, second)
        val viewModel = buildViewModel(
            SavedStateHandle(mapOf("video" to first, "playlist_paths" to arrayListOf("first", "second")))
        )
        advanceUntilIdle()

        viewModel.playPrev()
        advanceUntilIdle()

        assertEquals("first", viewModel.uiState.value.currentVideo?.filePath)
    }

    @Test
    fun `playNext at last item leaves selection unchanged`() = runTest(testDispatcher) {
        coEvery { videoRepository.getVideosByPaths(any()) } returns listOf(first, second)
        val viewModel = buildViewModel(
            SavedStateHandle(mapOf("video" to second, "playlist_paths" to arrayListOf("first", "second")))
        )
        advanceUntilIdle()

        viewModel.playNext()
        advanceUntilIdle()

        assertEquals("second", viewModel.uiState.value.currentVideo?.filePath)
    }

    @Test
    fun `savePlaybackProgress writes current video progress`() = runTest(testDispatcher) {
        val viewModel = buildViewModel(SavedStateHandle(mapOf("video" to first)))

        viewModel.savePlaybackProgress(12_000L, 60_000L)
        advanceUntilIdle()

        coVerify { progressManager.saveProgress("first", 12_000L, 60_000L) }
    }

    @Test
    fun `savePlaybackProgress does nothing without a current video`() = runTest(testDispatcher) {
        val viewModel = buildViewModel(SavedStateHandle())

        viewModel.savePlaybackProgress(12_000L, 60_000L)
        advanceUntilIdle()

        coVerify(exactly = 0) { progressManager.saveProgress(any(), any(), any()) }
    }

    @Test
    fun `successful favorite toggle updates current video state`() = runTest(testDispatcher) {
        coEvery { videoRepository.toggleFavorite(first) } returns Unit
        val viewModel = buildViewModel(SavedStateHandle(mapOf("video" to first)))
        advanceUntilIdle()

        viewModel.toggleFavorite(first)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isFavorite)
        assertTrue(viewModel.uiState.value.currentVideo?.isFavorite == true)
    }

    @Test
    fun `recordUsage forwards video category and watched duration`() = runTest(testDispatcher) {
        val viewModel = buildViewModel(SavedStateHandle(mapOf("video" to first)))

        viewModel.recordUsage(first, 9_000L)
        advanceUntilIdle()

        coVerify { usageManager.recordUsage(first, "Learning", 9_000L) }
    }

    @Test
    fun `simple player actions update observable state`() {
        val viewModel = buildViewModel(SavedStateHandle(mapOf("video" to first)))

        viewModel.setPlaying(true)
        viewModel.setLocked(true)
        viewModel.setShowOverlay(false)
        viewModel.updatePosition(3_000L, 50_000L)

        val state = viewModel.uiState.value
        assertTrue(state.isPlaying)
        assertTrue(state.isLocked)
        assertFalse(state.showOverlay)
        assertEquals(3_000L, state.currentPosition)
        assertEquals(50_000L, state.totalDuration)
    }

    private fun video(path: String, isFavorite: Boolean) = VideoItem(
        filePath = path,
        title = path,
        thumbnail = "",
        duration = 60_000L,
        isFavorite = isFavorite,
        folderPath = "folder",
        categoryName = "Learning"
    )

    @Test
    fun `a fresh start takes the video and playlist from the playback queue`() = runTest(testDispatcher) {
        val queue = PlaybackQueue().apply { set(second, listOf(first, second)) }
        coEvery { videoRepository.getVideosByPaths(any()) } returns listOf(first, second)
        val viewModel = VideoPlayerViewModel(
            SavedStateHandle(), videoRepository, settingsManager, progressManager, usageManager, queue, testDispatcher
        )
        advanceUntilIdle()

        assertEquals(second.filePath, viewModel.uiState.value.currentVideo?.filePath)
        assertEquals(listOf(first.filePath, second.filePath), viewModel.uiState.value.playlist.map { it.filePath })
    }
}
