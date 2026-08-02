package com.kidovid.offlinevideoplayer.presentation.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class VideoCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun videoCardDisplaysTitleDurationAndProgress() {
        setVideoCard(video(lastPosition = 30_000L, duration = 60_000L))

        composeRule.onNodeWithText("Test Video").assertIsDisplayed()
        composeRule.onNodeWithText("1:00").assertIsDisplayed()
        composeRule.onNodeWithTag("video_progress", useUnmergedTree = true).assertExists()
    }

    @Test
    fun videoCardHidesSmallProgressAndFavoriteWhenDisabled() {
        setVideoCard(
            video(lastPosition = 1_000L, duration = 60_000L),
            showFavorites = false
        )

        composeRule.onNodeWithTag("video_progress", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("favorite_button").assertDoesNotExist()
    }

    @Test
    fun cardAndFavoriteClicksInvokeIndependentCallbacks() {
        var cardClicks = 0
        var favoriteClicks = 0
        setVideoCard(
            video(),
            onClick = { cardClicks++ },
            onFavorite = { favoriteClicks++ }
        )

        composeRule.onNodeWithTag("favorite_button").performClick()
        composeRule.onNodeWithTag("video_card").performClick()

        assertEquals(1, favoriteClicks)
        assertEquals(1, cardClicks)
    }

    private fun setVideoCard(
        video: VideoItem,
        showFavorites: Boolean = true,
        onClick: () -> Unit = {},
        onFavorite: () -> Unit = {}
    ) {
        composeRule.setContent {
            KidsFriendlyVideoPlayerTheme {
                VideoCard(
                    video = video,
                    getPlaylist = { listOf(video) },
                    isPremium = false,
                    showFavorites = showFavorites,
                    onClickOverride = onClick,
                    onFavoriteToggle = onFavorite
                )
            }
        }
    }

    private fun video(
        lastPosition: Long = 0L,
        duration: Long = 60_000L
    ) = VideoItem(
        filePath = "content://test/video.mp4",
        title = "Test Video",
        thumbnail = "",
        lastPosition = lastPosition,
        duration = duration,
        categoryName = "Learning"
    )
}
