package com.kidovid.offlinevideoplayer.presentation.main

import android.app.Application
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.domain.repository.VideoRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val application = mockk<Application>(relaxed = true)
    private val videoRepository = mockk<VideoRepository>()
    private val settingsManager = mockk<SettingsManager>()
    private val ageSignalsManager = mockk<com.kidovid.offlinevideoplayer.data.manager.AgeSignalsManager>(relaxed = true)
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        
        every { settingsManager.getThemeMode() } returns mockk()
        every { settingsManager.getRootFolders() } returns emptySet()
        every { settingsManager.isPremium() } returns false
        every { settingsManager.isRandomPreviewsEnabled() } returns false
        every { settingsManager.getSleepTimer() } returns 0
        every { settingsManager.isShowPlayerArrowsEnabled() } returns true
        every { settingsManager.getGridColumnsPortrait() } returns 0
        every { settingsManager.getGridColumnsLandscape() } returns 0
        every { settingsManager.isStickyTopBarEnabled() } returns true
        every { settingsManager.isShowFavoritesEnabled() } returns true
        every { settingsManager.isShowCastEnabled() } returns true
        every { settingsManager.isShowLockEnabled() } returns true
        every { settingsManager.getDailyTimeLimit() } returns 0
        every { settingsManager.getHiddenFolders() } returns emptySet()
        
        every { videoRepository.observeAllVideos() } returns flowOf(emptyList())
        every { application.getString(any()) } returns "Favorites"
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `updateUiWithVideos should filter hidden videos`() {
        val viewModel = MainViewModel(application, videoRepository, settingsManager, ageSignalsManager)
        
        val allVideos = listOf(
            VideoItem("p1", "V1", "", isHidden = false, categoryName = "Cat1"),
            VideoItem("p2", "V2", "", isHidden = true, categoryName = "Cat1")
        )

        // updateUiWithVideos is private, but it's called internally when observeDatabaseAndScan collects
        // Since we mock observeAllVideos to empty list in setup, we might need to adjust or use reflection
        // to call updateUiWithVideos directly for pure logic testing.
        
        val method = viewModel.javaClass.getDeclaredMethod("updateUiWithVideos", List::class.java)
        method.isAccessible = true
        method.invoke(viewModel, allVideos)

        val state = viewModel.uiState.value
        assertEquals(1, state.allVideos.size)
        assertEquals("V1", state.allVideos[0].title)
    }

    @Test
    fun `updateUiWithVideos should group by category`() {
        val viewModel = MainViewModel(application, videoRepository, settingsManager, ageSignalsManager)
        
        val allVideos = listOf(
            VideoItem("p1", "V1", "", categoryName = "Cat1"),
            VideoItem("p2", "V2", "", categoryName = "Cat2"),
            VideoItem("p3", "V3", "", categoryName = "Cat1")
        )
        
        val method = viewModel.javaClass.getDeclaredMethod("updateUiWithVideos", List::class.java)
        method.isAccessible = true
        method.invoke(viewModel, allVideos)

        val state = viewModel.uiState.value
        assertEquals(2, state.categories.size)
        assertEquals("Cat1", state.categories[0].name)
        assertEquals(2, state.categories[0].videos.size)
    }
}
