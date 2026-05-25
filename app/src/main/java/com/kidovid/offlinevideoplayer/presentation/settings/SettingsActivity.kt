package com.kidovid.offlinevideoplayer.presentation.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.kidovid.offlinevideoplayer.BuildConfig
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.manager.BillingManager
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SettingsActivity : ComponentActivity() {

    @Inject
    lateinit var settingsManager: SettingsManager

    private val viewModel: SettingsViewModel by viewModels()
    private lateinit var billingManager: BillingManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        billingManager = BillingManager(this, settingsManager)

        setContent {
            val state by viewModel.uiState.collectAsState()
            val currentTheme = if (state.isPremium) state.themeMode else ThemeMode.COLOR

            val folderPickerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocumentTree()
            ) { uri: Uri? ->
                uri?.let { treeUri ->
                    try {
                        contentResolver.takePersistableUriPermission(
                            treeUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                        viewModel.addFolder(treeUri.toString())
                    } catch (e: Exception) {
                        Log.e("SettingsActivity", "Failed to add folder", e)
                    }
                }
            }

            KidsFriendlyVideoPlayerTheme(themeMode = currentTheme) {
                SettingsScreen(
                    state = state,
                    onBack = { finish() },
                    onAddFolderClick = {
                        try {
                            folderPickerLauncher.launch(null)
                        } catch (e: Exception) {
                            Log.e("SettingsActivity", "Failed to launch folder picker", e)
                            Toast.makeText(this, R.string.file_picker_not_found, Toast.LENGTH_LONG).show()
                        }
                    },
                    onRemoveFolder = { viewModel.removeFolder(it) },
                    onGridColumnsPortraitChanged = { viewModel.setGridColumnsPortrait(it) },
                    onGridColumnsLandscapeChanged = { viewModel.setGridColumnsLandscape(it) },
                    onThemeModeChanged = { viewModel.setThemeMode(it) },
                    onPremiumChanged = {
                        if (BuildConfig.IS_TEST_MODE) {
                            viewModel.setPremium(it)
                        } else {
                            billingManager.launchBillingFlow(this)
                        }
                    },
                    onRestorePurchase = { 
                        billingManager.restorePurchases()
                        Toast.makeText(this, "Checking for previous purchases...", Toast.LENGTH_SHORT).show()
                    },
                    onSleepTimerChanged = { viewModel.setSleepTimer(it) },
                    onRandomPreviewsChanged = { viewModel.setRandomPreviews(it) },
                    onShowPlayerArrowsChanged = { viewModel.setShowPlayerArrows(it) },
                    onStickyTopBarChanged = { viewModel.setStickyTopBar(it) },
                    onShowFavoritesChanged = { viewModel.setShowFavorites(it) },
                    onShowCastChanged = { viewModel.setShowCast(it) },
                    onShowLockSettingChanged = { viewModel.setShowLockSetting(it) },
                    onDailyTimeLimitChanged = { viewModel.setDailyTimeLimit(it) },
                    onToggleFolderHidden = { viewModel.toggleFolderHidden(it) },
                    onToggleVideoHidden = { viewModel.toggleVideoHidden(it) },
                    onClearUsageStats = { viewModel.clearUsageStats() },
                    onClearCache = { 
                        viewModel.cleanupCache()
                        Toast.makeText(this, R.string.cache_cleared, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::billingManager.isInitialized) {
            billingManager.destroy()
        }
    }
}
