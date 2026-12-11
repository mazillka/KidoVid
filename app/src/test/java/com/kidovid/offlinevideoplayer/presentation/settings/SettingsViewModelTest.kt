package com.kidovid.offlinevideoplayer.presentation.settings

import android.app.Application
import com.kidovid.offlinevideoplayer.data.local.CategoryUsageStats
import com.kidovid.offlinevideoplayer.data.local.VideoUsageStats
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.manager.TimeLimitManager
import com.kidovid.offlinevideoplayer.data.manager.UsageManager
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.domain.repository.VideoRepository
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val application = mockk<Application>(relaxed = true)
    private val settingsManager = mockk<SettingsManager>(relaxed = true)
    private val usageManager = mockk<UsageManager>(relaxed = true)
    private val timeLimitManager = mockk<TimeLimitManager>(relaxed = true)
    private val videoRepository = mockk<VideoRepository>(relaxed = true)
    private val dispatcher = StandardTestDispatcher()
    private var hiddenFolders = emptySet<String>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { settingsManager.getThemeMode() } returns ThemeMode.COLOR
        every { settingsManager.getRootFolders() } returns setOf("folder")
        every { settingsManager.isPremium() } returns false
        every { settingsManager.isRandomPreviewsEnabled() } returns true
        every { settingsManager.getSleepTimer() } returns 0
        every { settingsManager.isShowPlayerArrowsEnabled() } returns true
        every { settingsManager.getGridColumnsPortrait() } returns 3
        every { settingsManager.getGridColumnsLandscape() } returns 5
        every { settingsManager.isStickyTopBarEnabled() } returns true
        every { settingsManager.isShowFavoritesEnabled() } returns true
        every { settingsManager.isShowCastEnabled() } returns true
        every { settingsManager.isShowLockEnabled() } returns true
        every { settingsManager.isAutoplayNextEnabled() } returns true
        every { settingsManager.getDailyTimeLimit() } returns 30
        every { settingsManager.getHiddenFolders() } answers { hiddenFolders }
        every { settingsManager.getCategoryImages() } returns emptyMap()
        every { settingsManager.addHiddenFolder(any()) } answers {
            hiddenFolders = hiddenFolders + firstArg<String>()
        }
        every { settingsManager.removeHiddenFolder(any()) } answers {
            hiddenFolders = hiddenFolders - firstArg<String>()
        }
        every { videoRepository.observeAllVideos() } returns flowOf(emptyList())
        every { videoRepository.scanCategories(any(), any(), any()) } returns emptyFlow()
        coEvery { videoRepository.getThumbnailCacheSize(any()) } returns 1L
        coEvery { usageManager.getTopVideos() } returns emptyList()
        coEvery { usageManager.getCategoryStats() } returns emptyList()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state mirrors persisted settings`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(ThemeMode.COLOR, state.themeMode)
        assertEquals(setOf("folder"), state.folders)
        assertFalse(state.isPremium)
        assertEquals(3, state.gridColumnsPortrait)
        assertEquals(5, state.gridColumnsLandscape)
        assertEquals(30, state.dailyTimeLimit)
        assertEquals(1L, state.cacheSize)
    }

    @Test
    fun `setting appearance values persists and updates state synchronously`() {
        val viewModel = viewModel()

        viewModel.setThemeMode(ThemeMode.DARK)
        viewModel.setSleepTimer(15)
        viewModel.setRandomPreviews(false)
        viewModel.setGridColumnsPortrait(4)
        viewModel.setGridColumnsLandscape(6)

        val state = viewModel.uiState.value
        assertEquals(ThemeMode.DARK, state.themeMode)
        assertEquals(15, state.sleepTimer)
        assertFalse(state.randomPreviews)
        assertEquals(4, state.gridColumnsPortrait)
        assertEquals(6, state.gridColumnsLandscape)
        verify { settingsManager.setThemeMode(ThemeMode.DARK) }
        verify { settingsManager.setSleepTimer(15) }
    }

    @Test
    fun `regenerateThumbnails forces a rescan then cleans up old files`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.regenerateThumbnails()
        advanceUntilIdle()

        verify { videoRepository.scanCategories(any(), setOf("folder"), any(), true) }
        coVerify { videoRepository.cleanupUnusedThumbnails(any()) }
        assertFalse(viewModel.uiState.value.isRegeneratingThumbnails)
    }

    @Test
    fun `setCategoryImage persists and updates state`() = runTest(dispatcher) {
        every { settingsManager.setCategoryImage(any(), any()) } returns Unit
        every { settingsManager.getCategoryImages() } returns mapOf("Cartoons" to "content://img")
        val viewModel = viewModel()

        viewModel.setCategoryImage("Cartoons", "content://img")

        verify { settingsManager.setCategoryImage("Cartoons", "content://img") }
        assertEquals("content://img", viewModel.uiState.value.categoryImages["Cartoons"])
    }

    @Test
    fun `premium upgrade starts an unrestricted rescan`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.setPremium(true)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isPremium)
        verify { settingsManager.setPremium(true) }
        verify { videoRepository.scanCategories(any(), setOf("folder"), true) }
    }

    @Test
    fun `remaining non premium does not start premium rescan`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.setPremium(false)
        advanceUntilIdle()

        verify(exactly = 0) { videoRepository.scanCategories(any(), any(), true) }
    }

    @Test
    fun `toggleFolderHidden adds then removes the folder`() {
        val viewModel = viewModel()

        viewModel.toggleFolderHidden("folder")
        assertEquals(setOf("folder"), viewModel.uiState.value.hiddenFolders)

        viewModel.toggleFolderHidden("folder")
        assertTrue(viewModel.uiState.value.hiddenFolders.isEmpty())
    }

    @Test
    fun `setting daily limit rechecks active time limit`() {
        val viewModel = viewModel()

        viewModel.setDailyTimeLimit(45)

        assertEquals(45, viewModel.uiState.value.dailyTimeLimit)
        verify { settingsManager.setDailyTimeLimit(45) }
        verify { timeLimitManager.checkLimit() }
    }

    @Test
    fun `toggleVideoHidden writes opposite hidden state`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val video = VideoItem("video", "Video", "", isHidden = false)

        viewModel.toggleVideoHidden(video)
        advanceUntilIdle()

        coVerify { videoRepository.updateHidden("video", true) }
    }

    @Test
    fun `clearUsageStats clears storage and reloads aggregates`() = runTest(dispatcher) {
        val top = listOf(VideoUsageStats("video", "Video", "Learning", 5_000L, 2))
        val categories = listOf(CategoryUsageStats("Learning", 5_000L))
        coEvery { usageManager.getTopVideos() } returnsMany listOf(emptyList(), top)
        coEvery { usageManager.getCategoryStats() } returnsMany listOf(emptyList(), categories)
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.clearUsageStats()
        advanceUntilIdle()

        coVerify { usageManager.clearUsage() }
        assertEquals(top, viewModel.uiState.value.topVideos)
        assertEquals(categories, viewModel.uiState.value.categoryStats)
    }

    @Test
    fun `cleanupCache refreshes cache size after deletion`() = runTest(dispatcher) {
        coEvery { videoRepository.getThumbnailCacheSize(any()) } returnsMany listOf(1L, 2L)
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.cleanupCache()
        advanceUntilIdle()

        coVerify { videoRepository.cleanupUnusedThumbnails(any()) }
        assertEquals(2L, viewModel.uiState.value.cacheSize)
    }

    private fun viewModel() = SettingsViewModel(
        application,
        settingsManager,
        usageManager,
        timeLimitManager,
        videoRepository,
        dispatcher
    )
}
