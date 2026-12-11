package com.kidovid.offlinevideoplayer.presentation.settings

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.kidovid.offlinevideoplayer.BuildConfig
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsTheAppVersion() {
        showSettings()

        composeRule.onNodeWithText(BuildConfig.VERSION_NAME, substring = true).assertExists()
    }

    @Test
    fun recreateThumbnailsRowCallsBack() {
        var calls = 0
        showSettings(onRegenerateThumbnails = { calls++ })

        composeRule.onNodeWithText("Re-create Thumbnails").performScrollTo().performClick()

        assertEquals(1, calls)
    }

    @Test
    fun recreateThumbnailsIgnoresTapsWhileRunning() {
        var calls = 0
        showSettings(
            state = SettingsUiState(isRegeneratingThumbnails = true),
            onRegenerateThumbnails = { calls++ }
        )

        composeRule.onNodeWithText("Re-creating thumbnails…").performScrollTo().performClick()

        assertEquals(0, calls)
    }

    private fun showSettings(
        state: SettingsUiState = SettingsUiState(),
        onRegenerateThumbnails: () -> Unit = {}
    ) {
        composeRule.setContent {
            KidsFriendlyVideoPlayerTheme {
                SettingsScreen(
                    state = state,
                    onBack = {},
                    onAddFolderClick = {},
                    onRemoveFolder = {},
                    onGridColumnsPortraitChanged = {},
                    onGridColumnsLandscapeChanged = {},
                    onThemeModeChanged = {},
                    onPremiumChanged = {},
                    onRestorePurchase = {},
                    onSleepTimerChanged = {},
                    onRandomPreviewsChanged = {},
                    onShowPlayerArrowsChanged = {},
                    onStickyTopBarChanged = {},
                    onShowFavoritesChanged = {},
                    onShowCastChanged = {},
                    onShowLockSettingChanged = {},
                    onAutoplayNextChanged = {},
                    onDailyTimeLimitChanged = {},
                    onToggleFolderHidden = {},
                    onToggleVideoHidden = {},
                    onClearUsageStats = {},
                    onClearCache = {},
                    onRegenerateThumbnails = onRegenerateThumbnails,
                    onPickCategoryImage = {},
                    onClearCategoryImage = {}
                )
            }
        }
    }
}
