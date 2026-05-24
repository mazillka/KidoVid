package com.kidovid.offlinevideoplayer.presentation.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.kidovid.offlinevideoplayer.BuildConfig
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.manager.BillingManager
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.domain.model.VideoCategory
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.presentation.components.KidsTopBar
import com.kidovid.offlinevideoplayer.presentation.components.ParentalLockDialog
import com.kidovid.offlinevideoplayer.presentation.components.VideoCard
import com.kidovid.offlinevideoplayer.presentation.settings.SettingsScreen
import com.kidovid.offlinevideoplayer.data.manager.TimeLimitManager
import com.kidovid.offlinevideoplayer.ui.theme.DarkBackground
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import com.kidovid.offlinevideoplayer.ui.theme.KidsPurple
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private lateinit var billingManager: BillingManager

    @Inject
    lateinit var settingsManager: SettingsManager

    @Inject
    lateinit var timeLimitManager: TimeLimitManager

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        billingManager = BillingManager(this, settingsManager)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        setContent {
            val context = LocalContext.current
            val state by viewModel.uiState.collectAsState()
            val isTimeLimitReached by timeLimitManager.isTimeLimitReached.collectAsState()

            if (isTimeLimitReached) {
                TimeLimitScreen()
            } else {
                var hasPermission by remember {
                    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Manifest.permission.READ_MEDIA_VIDEO
                    } else {
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    }
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            context,
                            permission
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }

                // Sleep timer end-time is stored via rememberSaveable so it
                // survives orientation/configuration changes without resetting.
                val sleepTimerEndTime = rememberSaveable(state.sleepTimer) {
                    if (state.sleepTimer > 0)
                        System.currentTimeMillis() + state.sleepTimer * 60 * 1000L
                    else 0L
                }

                LaunchedEffect(sleepTimerEndTime) {
                    if (sleepTimerEndTime > 0L) {
                        val remaining = sleepTimerEndTime - System.currentTimeMillis()
                        if (remaining <= 0L) {
                            (context as? AppCompatActivity)?.finish()
                            return@LaunchedEffect
                        }

                        val warningThreshold = 60_000L // 1 minute warning
                        if (remaining > warningThreshold) {
                            delay(remaining - warningThreshold)
                            withContext(Dispatchers.Main) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.sleep_timer_warning),
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                            delay(warningThreshold)
                        } else {
                            delay(remaining)
                        }
                        (context as? AppCompatActivity)?.finish()
                    }
                }

                val folderPickerLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocumentTree()
                ) { uri: Uri? ->
                    uri?.let { treeUri ->
                        try {
                            context.contentResolver.takePersistableUriPermission(
                                treeUri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                            viewModel.addFolder(treeUri.toString())
                        } catch (e: Exception) {
                            Log.e("KidsVideoPlayer", "Failed to add folder", e)
                        }
                    }
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { isGranted ->
                    hasPermission = isGranted
                    viewModel.setPermissionGranted(isGranted)
                    try {
                        folderPickerLauncher.launch(null)
                    } catch (e: Exception) {
                        Log.e("KidsVideoPlayer", "Failed to launch folder picker", e)
                        Toast.makeText(context, R.string.file_picker_not_found, Toast.LENGTH_LONG)
                            .show()
                    }
                }

                LaunchedEffect(hasPermission) {
                    viewModel.setPermissionGranted(hasPermission)
                }

                val isPremiumOwned by billingManager.isPremiumOwned.collectAsState()
                LaunchedEffect(isPremiumOwned) {
                    if (isPremiumOwned != state.isPremium) {
                        viewModel.setPremium(isPremiumOwned)
                    }
                }

                splashScreen.setKeepOnScreenCondition { false }

                MainScreen(
                    state = state,
                    hasPermission = hasPermission,
                    onPermissionLaunch = {
                        val permission =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Manifest.permission.READ_MEDIA_VIDEO
                            } else {
                                Manifest.permission.READ_EXTERNAL_STORAGE
                            }
                        permissionLauncher.launch(permission)
                    },
                    onFolderPickerLaunch = {
                        try {
                            folderPickerLauncher.launch(null)
                        } catch (e: Exception) {
                            Log.e("KidsVideoPlayer", "Failed to launch folder picker", e)
                            Toast.makeText(
                                context,
                                R.string.file_picker_not_found,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onShowSettings = { viewModel.setShowSettings(it) },
                    onRemoveFolder = { viewModel.removeFolder(it) },
                    onThemeModeChanged = { viewModel.setThemeMode(it) },
                    onPremiumChanged = {
                        if (BuildConfig.IS_TEST_MODE) {
                            viewModel.setPremium(it)
                        } else {
                            billingManager.launchBillingFlow(this@MainActivity)
                        }
                    },
                    onSleepTimerChanged = { viewModel.setSleepTimer(it) },
                    onRandomPreviewsChanged = { viewModel.setRandomPreviews(it) },
                    onShowPlayerArrowsChanged = { viewModel.setShowPlayerArrows(it) },
                    onStickyTopBarChanged = { viewModel.setStickyTopBar(it) },
                    onCategorySelected = { viewModel.selectCategory(it) },
                    onShowLock = { viewModel.setShowLock(it) },
                    onClearLoading = { viewModel.clearLoading() },
                    onGridColumnsPortraitChanged = {
                        viewModel.setGridColumnsPortrait(it)
                    },
                    onGridColumnsLandscapeChanged = {
                        viewModel.setGridColumnsLandscape(it)
                    },
                    onRestorePurchase = {
                        billingManager.restorePurchases()
                        Toast.makeText(
                            context,
                            "Checking for previous purchases...",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onSplashFinished = { viewModel.onSplashFinished() },
                    onClearCache = {
                        viewModel.cleanupCache()
                        Toast.makeText(context, R.string.cache_cleared, Toast.LENGTH_SHORT).show()
                    },
                    onShowFavoritesChanged = { viewModel.setShowFavorites(it) },
                    onShowCastChanged = { viewModel.setShowCast(it) },
                    onShowLockSettingChanged = { viewModel.setShowLockSetting(it) },
                    onDailyTimeLimitChanged = { viewModel.setDailyTimeLimit(it) },
                    hiddenFolders = state.hiddenFolders,
                    onToggleFolderHidden = { viewModel.toggleFolderHidden(it) },
                    onToggleVideoHidden = { viewModel.toggleVideoHidden(it) },
                    topVideos = state.topVideos,
                    categoryStats = state.categoryStats,
                    onClearUsageStats = { viewModel.clearUsageStats() }
                )
            }
        }
    }

    override fun onStart() {
            super.onStart()
            timeLimitManager.startTracking()
        }

        override fun onStop() {
            super.onStop()
            timeLimitManager.stopTracking()
        }

        override fun onWindowFocusChanged(hasFocus: Boolean) {
            super.onWindowFocusChanged(hasFocus)
            if (hasFocus) {
                hideSystemBars()
            }
        }

        private fun hideSystemBars() {
            val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
            windowInsetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            windowInsetsController.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.attributes.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        override fun onDestroy() {
            super.onDestroy()
            if (::billingManager.isInitialized) {
                billingManager.destroy()
            }
        }
    }

    @Composable
    fun VerticalScrollbar(
        gridState: LazyGridState,
        modifier: Modifier = Modifier
    ) {
        val scrollbarAlpha by animateFloatAsState(
            targetValue = if (gridState.isScrollInProgress) 1f else 0f,
            animationSpec = tween(durationMillis = 500),
            label = "scrollbar_alpha"
        )

        if (scrollbarAlpha > 0f) {
            Canvas(modifier = modifier.width(8.dp).alpha(scrollbarAlpha)) {
                val totalItems = gridState.layoutInfo.totalItemsCount
                if (totalItems > 0) {
                    val visibleItemsInfo = gridState.layoutInfo.visibleItemsInfo
                    if (visibleItemsInfo.isNotEmpty()) {
                        val firstVisibleItemIndex = visibleItemsInfo.first().index
                        val lastVisibleItemIndex = visibleItemsInfo.last().index
                        val visibleItemsCount = lastVisibleItemIndex - firstVisibleItemIndex + 1

                        val viewportHeight = size.height
                        val scrollbarHeight =
                            (visibleItemsCount.toFloat() / totalItems) * viewportHeight
                        val scrollbarOffsetY =
                            (firstVisibleItemIndex.toFloat() / totalItems) * viewportHeight

                        drawRoundRect(
                            color = Color.Gray,
                            topLeft = Offset(x = 0f, y = scrollbarOffsetY),
                            size = Size(width = size.width, height = scrollbarHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            alpha = 0.6f
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun TimeLimitScreen() {
        KidsFriendlyVideoPlayerTheme(themeMode = ThemeMode.COLOR) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "⏰",
                        style = MaterialTheme.typography.displayLarge,
                        fontSize = 100.sp
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = stringResource(R.string.time_to_rest),
                        style = MaterialTheme.typography.headlineLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.time_limit_reached_desc),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }

    @Composable
    fun MainScreen(
        state: MainUiState,
        hasPermission: Boolean,
        onPermissionLaunch: () -> Unit,
        onFolderPickerLaunch: () -> Unit,
        onShowSettings: (Boolean) -> Unit,
        onRemoveFolder: (String) -> Unit,
        onThemeModeChanged: (ThemeMode) -> Unit,
        onPremiumChanged: (Boolean) -> Unit,
        onSleepTimerChanged: (Int) -> Unit,
        onRandomPreviewsChanged: (Boolean) -> Unit,
        onShowPlayerArrowsChanged: (Boolean) -> Unit,
        onStickyTopBarChanged: (Boolean) -> Unit,
        onCategorySelected: (VideoCategory?) -> Unit,
        onShowLock: (Boolean) -> Unit,
        onClearLoading: () -> Unit,
        onGridColumnsPortraitChanged: (Int) -> Unit,
        onGridColumnsLandscapeChanged: (Int) -> Unit,
        onRestorePurchase: () -> Unit,
        onSplashFinished: () -> Unit,
        onClearCache: () -> Unit,
        onShowFavoritesChanged: (Boolean) -> Unit,
        onShowCastChanged: (Boolean) -> Unit,
        onShowLockSettingChanged: (Boolean) -> Unit,
        onDailyTimeLimitChanged: (Int) -> Unit,
        hiddenFolders: Set<String>,
        onToggleFolderHidden: (String) -> Unit,
        onToggleVideoHidden: (VideoItem) -> Unit,
        topVideos: List<com.kidovid.offlinevideoplayer.data.local.VideoUsageStats>,
        categoryStats: List<com.kidovid.offlinevideoplayer.data.local.CategoryUsageStats>,
        onClearUsageStats: () -> Unit
    ) {
        val context = LocalContext.current
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val isTablet = configuration.smallestScreenWidthDp >= 600
        val columns = if (isLandscape) state.gridColumnsLandscape else state.gridColumnsPortrait
        val currentTheme = if (state.isPremium) state.themeMode else ThemeMode.COLOR

        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        KidsFriendlyVideoPlayerTheme(themeMode = currentTheme) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp)
                    ) { paddingValues: PaddingValues ->
                        if (state.showSettings) {
                            BackHandler {
                                onShowSettings(false)
                            }
                            SettingsScreen(
                                onBack = { onShowSettings(false) },
                                folders = state.folders,
                                onRemoveFolder = onRemoveFolder,
                                onAddFolderClick = {
                                    if (hasPermission) {
                                        onFolderPickerLaunch()
                                    } else {
                                        onPermissionLaunch()
                                    }
                                },
                                gridColumnsPortrait = state.gridColumnsPortrait,
                                onGridColumnsPortraitChanged = onGridColumnsPortraitChanged,
                                gridColumnsLandscape = state.gridColumnsLandscape,
                                onGridColumnsLandscapeChanged = onGridColumnsLandscapeChanged,
                                themeMode = state.themeMode,
                                onThemeModeChanged = {
                                    onThemeModeChanged(it)
                                },
                                isPremium = state.isPremium,
                                onPremiumChanged = onPremiumChanged,
                                onRestorePurchase = onRestorePurchase,
                                sleepTimer = state.sleepTimer,
                                onSleepTimerChanged = {
                                    onSleepTimerChanged(it)
                                },
                                randomPreviews = state.randomPreviews,
                                onRandomPreviewsChanged = {
                                    onRandomPreviewsChanged(it)
                                },
                                showFavorites = state.showFavorites,
                                onShowFavoritesChanged = onShowFavoritesChanged,
                                showCast = state.showCast,
                                onShowCastChanged = onShowCastChanged,
                                showLockSetting = state.showLockSetting,
                                onShowLockSettingChanged = onShowLockSettingChanged,
                                dailyTimeLimit = state.dailyTimeLimit,
                                onDailyTimeLimitChanged = onDailyTimeLimitChanged,
                                hiddenFolders = hiddenFolders,
                                onToggleFolderHidden = onToggleFolderHidden,
                                allVideos = state.allVideos,
                                onToggleVideoHidden = onToggleVideoHidden,
                                topVideos = topVideos,
                                categoryStats = categoryStats,
                                onClearUsageStats = onClearUsageStats,
                                showPlayerArrows = state.showPlayerArrows,
                                onShowPlayerArrowsChanged = onShowPlayerArrowsChanged,
                                stickyTopBar = state.stickyTopBar,
                                onStickyTopBarChanged = onStickyTopBarChanged,
                                cacheSize = state.cacheSize,
                                onClearCache = onClearCache
                            )
                        } else {
                            val displayVideos by produceState(
                                emptyList<VideoItem>(),
                                state.selectedCategory,
                                state.shuffleTrigger,
                                state.categories,
                                state.allVideos
                            ) {
                                value = withContext(Dispatchers.Default) {
                                    if (state.selectedCategory == null) {
                                        state.allVideos.distinctBy { it.filePath }.shuffled()
                                    } else {
                                        state.selectedCategory.videos
                                    }
                                }
                            }

                            val gridState = rememberLazyGridState()
                            val getPlaylist: () -> List<VideoItem> =
                                remember(displayVideos) { { displayVideos } }

                            LaunchedEffect(displayVideos) {
                                gridState.scrollToItem(0)
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                            ) {
                                if (state.stickyTopBar) {
                                    KidsTopBar(
                                        categories = state.categories,
                                        selectedCategory = state.selectedCategory,
                                        onCategorySelected = onCategorySelected,
                                        onSettingsClicked = { onShowLock(true) },
                                        isTablet = isTablet
                                    )
                                }

                                if (state.folders.isEmpty() && !state.isLoading) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(32.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = stringResource(R.string.welcome_title),
                                            fontSize = 32.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = stringResource(R.string.welcome_desc),
                                            fontSize = 18.sp,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onBackground.copy(
                                                alpha = 0.7f
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(32.dp))
                                        Button(
                                            onClick = {
                                                if (hasPermission) {
                                                    onFolderPickerLaunch()
                                                } else {
                                                    onPermissionLaunch()
                                                }
                                            },
                                            modifier = Modifier.height(56.dp),
                                            shape = RoundedCornerShape(28.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary
                                            )
                                        ) {
                                            Text(
                                                stringResource(R.string.btn_select_folder),
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        LazyVerticalGrid(
                                            state = gridState,
                                            columns = if (columns == 0) GridCells.Adaptive(
                                                minSize = 240.dp
                                            ) else GridCells.Fixed(columns),
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(24.dp)
                                        ) {
                                            if (!state.stickyTopBar) {
                                                item(span = { GridItemSpan(maxLineSpan) }) {
                                                    KidsTopBar(
                                                        categories = state.categories,
                                                        selectedCategory = state.selectedCategory,
                                                        onCategorySelected = onCategorySelected,
                                                        onSettingsClicked = { onShowLock(true) },
                                                        isTablet = isTablet
                                                    )
                                                }
                                            }

                                            if (state.categories.isEmpty() && !state.isLoading) {
                                                item(
                                                    span = { GridItemSpan(maxLineSpan) },
                                                    key = "empty_state"
                                                ) {
                                                    Box(
                                                        modifier = Modifier.fillMaxWidth()
                                                            .padding(top = 100.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            stringResource(R.string.no_folders_added),
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            color = MaterialTheme.colorScheme.onBackground,
                                                            modifier = Modifier.clickable {
                                                                onShowLock(true)
                                                            },
                                                            textAlign = TextAlign.Center
                                                        )
                                                    }
                                                }
                                            }

                                            items(
                                                items = displayVideos,
                                                key = { it.filePath },
                                                contentType = { "video" }
                                            ) { video ->
                                                VideoCard(
                                                    video = video,
                                                    getPlaylist = getPlaylist,
                                                    isPremium = state.isPremium,
                                                    showFavorites = state.showFavorites,
                                                    modifier = Modifier
                                                        .fillMaxWidth(),
                                                    onFavoriteLimitReached = {
                                                        Toast.makeText(
                                                            context,
                                                            R.string.premium_limit_favorites,
                                                            Toast.LENGTH_LONG
                                                        ).show()
                                                    },
                                                    onFavoriteChanged = { isFav ->
                                                        scope.launch {
                                                            snackbarHostState.currentSnackbarData?.dismiss()
                                                            snackbarHostState.showSnackbar(
                                                                if (isFav) context.getString(R.string.added_to_favorite) else context.getString(
                                                                    R.string.removed_from_favorite
                                                                ),
                                                                duration = SnackbarDuration.Short
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                        }

                                        VerticalScrollbar(
                                            gridState = gridState,
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .fillMaxHeight()
                                                .padding(vertical = 16.dp, horizontal = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (state.showLock) {
                                ParentalLockDialog(
                                    onDismiss = { onShowLock(false) },
                                    onUnlocked = {
                                        onShowLock(false)
                                        onShowSettings(true)
                                    }
                                )
                            }
                        }

                        if (state.isLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    if (state.scanTotal > 0) {
                                        CircularProgressIndicator(
                                            progress = { state.scanProcessed.toFloat() / state.scanTotal },
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(84.dp),
                                            strokeWidth = 8.dp,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        )
                                    } else {
                                        CircularProgressIndicator(
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(84.dp),
                                            strokeWidth = 8.dp,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        )
                                    }

                                    Spacer(Modifier.height(24.dp))

                                    if (state.scanProcessed > 0) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            stringResource(
                                                R.string.parsing_progress,
                                                state.scanProcessed,
                                                state.scanTotal
                                            ),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    if (state.scanStatusText.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            state.scanStatusText,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 32.dp)
                                        )
                                    }

                                    if (state.scanProcessed > 0) {
                                        Spacer(Modifier.height(32.dp))
                                        Button(onClick = { onClearLoading() }) {
                                            Text(stringResource(R.string.label_show_results))
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = state.showAnimatedSplash,
                            enter = fadeIn(),
                            exit = fadeOut(animationSpec = tween(durationMillis = 800))
                        ) {
                            AnimatedSplashScreen(onAnimationFinished = onSplashFinished)
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun AnimatedSplashScreen(onAnimationFinished: () -> Unit) {
        val infiniteTransition = rememberInfiniteTransition(label = "splashTransition")

        val scale by infiniteTransition.animateFloat(
            initialValue = 0.8f,
            targetValue = 1.1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale"
        )

        val bounce by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = -30f,
            animationSpec = infiniteRepeatable(
                animation = tween(600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bounce"
        )

        LaunchedEffect(Unit) {
            delay(2500) // Show for 2.5 seconds
            onAnimationFinished()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(DarkBackground, KidsPurple)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier
                        .size(240.dp)
                        .scale(scale)
                        .graphicsLayer(translationY = bounce)
                )
            }
        }
    }

    @Preview(showBackground = true, name = "Main Activity Preview")
    @Composable
    fun MainActivityPreview() {
        MainScreen(
            state = MainUiState(
                folders = setOf("Movies", "Cartoons"),
                categories = listOf(
                    VideoCategory(
                        "Movies", listOf(
                            VideoItem(
                                "path1",
                                "Movie 1",
                                thumbnail = "https://picsum.photos/seed/1/400/300",
                                duration = 120000
                            ),
                            VideoItem(
                                "path2",
                                "Movie 2",
                                thumbnail = "https://picsum.photos/seed/2/400/300",
                                duration = 150000
                            )
                        )
                    ),
                    VideoCategory(
                        "Cartoons", listOf(
                            VideoItem(
                                "path3",
                                "Cartoon 1",
                                thumbnail = "https://picsum.photos/seed/3/400/300",
                                duration = 60000
                            )
                        )
                    )
                ),
                isLoading = false,
                showAnimatedSplash = false
            ),
            hasPermission = true,
            onPermissionLaunch = {},
            onFolderPickerLaunch = {},
            onShowSettings = {},
            onRemoveFolder = {},
            onThemeModeChanged = {},
            onPremiumChanged = {},
            onRestorePurchase = {},
            onSleepTimerChanged = {},
            onRandomPreviewsChanged = {},
            onShowPlayerArrowsChanged = {},
            onStickyTopBarChanged = {},
            onCategorySelected = {},
            onShowLock = {},
            onClearLoading = {},
            onGridColumnsPortraitChanged = {},
            onGridColumnsLandscapeChanged = {},
            onSplashFinished = {},
            onClearCache = {},
            onShowFavoritesChanged = {},
            onShowCastChanged = {},
            onShowLockSettingChanged = {},
            onDailyTimeLimitChanged = {},
            hiddenFolders = emptySet(),
            onToggleFolderHidden = {},
            onToggleVideoHidden = {},
            topVideos = emptyList<com.kidovid.offlinevideoplayer.data.local.VideoUsageStats>(),
            categoryStats = emptyList<com.kidovid.offlinevideoplayer.data.local.CategoryUsageStats>(),
            onClearUsageStats = {}
        )
    }
