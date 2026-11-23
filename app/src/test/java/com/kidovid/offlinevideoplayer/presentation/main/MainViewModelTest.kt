package com.kidovid.offlinevideoplayer.presentation.main

import android.app.Application
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.manager.AgeSignalInfo
import com.kidovid.offlinevideoplayer.data.manager.AgeSignalsManager
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.data.manager.UserAgeStatus
import com.kidovid.offlinevideoplayer.data.scanner.ScanUpdate
import com.kidovid.offlinevideoplayer.domain.model.FREE_FAVORITE_LIMIT
import com.kidovid.offlinevideoplayer.domain.model.FREE_VIDEO_LIMIT
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.domain.repository.VideoRepository
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
class MainViewModelTest {
    private val application = mockk<Application>(relaxed = true)
    private val videoRepository = mockk<VideoRepository>(relaxed = true)
    private val settingsManager = mockk<SettingsManager>()
    private val ageSignalsManager = mockk<AgeSignalsManager>(relaxed = true)
    private val testDispatcher = StandardTestDispatcher()
    private val ageInfo = MutableStateFlow(AgeSignalInfo())
    private var hiddenFolders = emptySet<String>()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { settingsManager.getThemeMode() } returns ThemeMode.COLOR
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
        every { settingsManager.getHiddenFolders() } answers { hiddenFolders }
        every { settingsManager.getCategoryImages() } returns emptyMap()
        every { videoRepository.observeAllVideos() } returns flowOf(emptyList())
        every { videoRepository.scanCategories(any(), any(), any()) } returns emptyFlow()
        coEvery { videoRepository.getThumbnailCacheSize(any()) } returns 0L
        every { ageSignalsManager.ageSignalInfo } returns ageInfo
        every { application.getString(R.string.category_favorite) } returns "Favorite"
        every { application.getString(R.string.category_all) } returns "All"
        every { application.getString(eq(R.string.scanning_folder), any()) } returns "Scanning"
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `updateUiWithVideos filters hidden videos and folders`() {
        hiddenFolders = setOf("hidden-folder")
        val viewModel = viewModel()
        val videos = listOf(
            video("visible", folder = "shown"),
            video("hidden-video", hidden = true, folder = "shown"),
            video("hidden-folder-video", folder = "hidden-folder")
        )

        applyVideos(viewModel, videos)

        assertEquals(listOf("visible"), viewModel.uiState.value.allVideos.map { it.filePath })
    }

    @Test
    fun `updateUiWithVideos groups and sorts categories`() {
        val viewModel = viewModel()

        applyVideos(
            viewModel,
            listOf(
                video("b", category = "Zebra"),
                video("a1", category = "Alpha"),
                video("a2", category = "Alpha")
            )
        )

        assertEquals(listOf("Alpha", "Zebra"), viewModel.uiState.value.categories.map { it.name })
        assertEquals(2, viewModel.uiState.value.categories.first().videos.size)
    }

    @Test
    fun `free users see at most the free favorite limit in the favorite category`() {
        val viewModel = viewModel()
        val total = FREE_FAVORITE_LIMIT + 2
        val favorites = (1..total).map { video("favorite-$it", favorite = true) }

        applyVideos(viewModel, favorites)

        val favoriteCategory = viewModel.uiState.value.categories.first()
        assertEquals("Favorite", favoriteCategory.name)
        assertEquals(FREE_FAVORITE_LIMIT, favoriteCategory.videos.size)
        assertEquals(total, viewModel.uiState.value.allVideos.size)
    }

    @Test
    fun `free users see only the free video limit even if more are stored`() {
        val viewModel = viewModel()

        applyVideos(viewModel, (1..FREE_VIDEO_LIMIT + 5).map { video("video-$it") })

        assertEquals(FREE_VIDEO_LIMIT, viewModel.uiState.value.allVideos.size)
    }

    @Test
    fun `premium users see every favorite`() {
        every { settingsManager.isPremium() } returns true
        val viewModel = viewModel()

        applyVideos(viewModel, (1..5).map { video("favorite-$it", favorite = true) })

        assertEquals(5, viewModel.uiState.value.categories.first().videos.size)
    }

    @Test
    fun `favorite category is omitted when setting is disabled`() {
        every { settingsManager.isShowFavoritesEnabled() } returns false
        val viewModel = viewModel()

        applyVideos(viewModel, listOf(video("favorite", favorite = true)))

        assertTrue(viewModel.uiState.value.categories.none { it.name == "Favorite" })
    }

    @Test
    fun `selecting all videos increments shuffle trigger`() {
        val viewModel = viewModel()
        val before = viewModel.uiState.value.shuffleTrigger

        viewModel.selectCategory(null)

        assertEquals(before + 1, viewModel.uiState.value.shuffleTrigger)
    }

    @Test
    fun `blocked favorite invokes limit callback`() = runTest(testDispatcher) {
        coEvery { videoRepository.toggleFavoriteWithLimit(any(), false) } returns false
        val viewModel = viewModel()
        var callbackCalled = false

        viewModel.toggleFavorite(video("video")) { callbackCalled = true }
        advanceUntilIdle()

        assertTrue(callbackCalled)
    }

    @Test
    fun `refreshProgress patches visible videos and selected category`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        val original = video("video", category = "Learning").copy(lastPosition = 0L)
        advanceUntilIdle()
        applyVideos(viewModel, listOf(original))
        viewModel.selectCategory(viewModel.uiState.value.categories.single())
        coEvery { videoRepository.getVideosByPaths(listOf("video")) } returns
            listOf(original.copy(lastPosition = 9_000L))

        viewModel.refreshProgress()
        advanceUntilIdle()

        assertEquals(9_000L, viewModel.uiState.value.allVideos.single().lastPosition)
        assertEquals(9_000L, viewModel.uiState.value.selectedCategory?.videos?.single()?.lastPosition)
    }

    @Test
    fun `completed scan progress is reflected and loading clears`() = runTest(testDispatcher) {
        every { settingsManager.getRootFolders() } returns setOf("folder")
        every { videoRepository.scanCategories(any(), setOf("folder"), false) } returns
            flowOf(ScanUpdate.Progress(4, 4, "Learning"))
        val viewModel = viewModel()

        advanceUntilIdle()

        assertEquals(4, viewModel.uiState.value.scanProcessed)
        assertEquals(4, viewModel.uiState.value.scanTotal)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `age signal updates user status`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        ageInfo.value = AgeSignalInfo(status = UserAgeStatus.CHILD)
        advanceUntilIdle()

        assertEquals(UserAgeStatus.CHILD, viewModel.uiState.value.userAgeStatus)
    }

    @Test
    fun `simple screen events update state`() {
        val viewModel = viewModel()

        viewModel.setPermissionGranted(true)
        viewModel.setShowLock(true)
        viewModel.onSplashFinished()

        assertTrue(viewModel.uiState.value.hasPermission)
        assertTrue(viewModel.uiState.value.showLock)
        assertFalse(viewModel.uiState.value.showAnimatedSplash)
    }

    private fun viewModel() = MainViewModel(
        application,
        videoRepository,
        settingsManager,
        ageSignalsManager,
        testDispatcher
    )

    private fun applyVideos(viewModel: MainViewModel, videos: List<VideoItem>) {
        val method = viewModel.javaClass.getDeclaredMethod("updateUiWithVideos", List::class.java)
        method.isAccessible = true
        method.invoke(viewModel, videos)
    }

    private fun video(
        path: String,
        category: String = "Learning",
        favorite: Boolean = false,
        hidden: Boolean = false,
        folder: String = "folder"
    ) = VideoItem(
        filePath = path,
        title = path,
        thumbnail = "",
        duration = 60_000L,
        isFavorite = favorite,
        isHidden = hidden,
        folderPath = folder,
        categoryName = category
    )
}
