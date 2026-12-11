package com.kidovid.offlinevideoplayer.presentation.main

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.domain.model.VideoCategory
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.presentation.components.KidsTopBar
import com.kidovid.offlinevideoplayer.presentation.components.ParentalLockDialog
import com.kidovid.offlinevideoplayer.presentation.components.VideoCard
import com.kidovid.offlinevideoplayer.data.manager.UserAgeStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlin.time.Duration.Companion.minutes

@Composable
fun MainScreen(
    state: MainUiState,
    hasPermission: Boolean,
    onPermissionLaunch: () -> Unit,
    onFolderPickerLaunch: () -> Unit,
    onShowSettings: () -> Unit,
    onCategorySelected: (VideoCategory?) -> Unit,
    onShowLock: (Boolean) -> Unit,
    onRefresh: () -> Unit = {},
    onClearLoading: () -> Unit,
    onSplashFinished: () -> Unit,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onFavoriteToggle: (VideoItem) -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isTablet = configuration.smallestScreenWidthDp >= 600
    val columns = if (isLandscape) state.gridColumnsLandscape else state.gridColumnsPortrait

    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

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
                val displayVideos by produceState(
                    emptyList<VideoItem>(),
                    state.selectedCategory,
                    state.shuffleTrigger,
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
                        .padding(paddingValues)
                ) {
                    if (state.stickyTopBar) {
                        KidsTopBar(
                            categories = state.categories,
                            selectedCategory = state.selectedCategory,
                            onCategorySelected = onCategorySelected,
                            onSettingsClicked = { onShowLock(true) },
                            onRefreshClicked = onRefresh,
                            categoryImages = state.categoryImages,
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
                                            onRefreshClicked = onRefresh,
                                            categoryImages = state.categoryImages,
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
                                        onClick = { onPlayVideo(video, getPlaylist()) },
                                        showFavorites = state.showFavorites,
                                        modifier = Modifier.fillMaxWidth(),
                                        onFavoriteToggle = {
                                            onFavoriteToggle(video)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(
                                                    if (!video.isFavorite) resources.getString(R.string.added_to_favorite) else resources.getString(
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
                            onShowSettings()
                        },
                        isVerifiedAdult = state.userAgeStatus == UserAgeStatus.VERIFIED_ADULT,
                        parentPinHash = state.parentPinHash
                    )
                }

                if (state.userAgeStatus == UserAgeStatus.UNKNOWN_NEED_VERIFICATION) {
                    LaunchedEffect(Unit) {
                        Toast.makeText(
                            context,
                            "Google Play requires age verification in your region. Please visit Play Store to resolve.",
                            Toast.LENGTH_LONG
                        ).show()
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
        onCategorySelected = {},
        onShowLock = {},
        onClearLoading = {},
        onSplashFinished = {},
        onPlayVideo = { _, _ -> },
        onFavoriteToggle = {}
    )
}
