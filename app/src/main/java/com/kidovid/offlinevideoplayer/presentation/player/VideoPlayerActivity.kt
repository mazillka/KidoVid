package com.kidovid.offlinevideoplayer.presentation.player

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.net.toUri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.mediarouter.app.MediaRouteButton
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Precision
import com.google.android.gms.cast.framework.CastButtonFactory
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.manager.ProgressManager
import com.kidovid.offlinevideoplayer.data.manager.TimeLimitManager
import com.kidovid.offlinevideoplayer.data.manager.UsageManager
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.presentation.components.VideoCard
import com.kidovid.offlinevideoplayer.presentation.components.VideoOverlay
import com.kidovid.offlinevideoplayer.presentation.util.hideSystemBars
import com.kidovid.offlinevideoplayer.presentation.util.showFavoriteLimitReachedToast
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

// Playback buffering: videos are local files, so playback can start almost immediately,
// while the larger min/max buffers absorb slow storage (USB, external SD, SAF).
private const val MIN_BUFFER_MS = 15_000
private const val MAX_BUFFER_MS = 30_000
private const val START_PLAYBACK_BUFFER_MS = 500
private const val REBUFFER_PLAYBACK_BUFFER_MS = 1_000

/** How often the watched position is saved while a video plays. */
private const val PROGRESS_SAVE_INTERVAL_MS = 10_000L

/** How long the player controls stay visible without interaction. */
private const val OVERLAY_AUTO_HIDE_MS = 5_000L

@AndroidEntryPoint
class VideoPlayerActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null

    @Inject
    lateinit var timeLimitManager: TimeLimitManager

    private val viewModel: VideoPlayerViewModel by viewModels()

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }


    @OptIn(UnstableApi::class)
    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize CastContext to avoid crash on first use of MediaRouteButton
        try {
            com.google.android.gms.cast.framework.CastContext.getSharedInstance(this)
        } catch (e: Exception) {
            android.util.Log.e("VideoPlayerActivity", "CastContext initialization failed", e)
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBars()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        setContent {
            val isTimeLimitReached by timeLimitManager.isTimeLimitReached.collectAsState()
            if (isTimeLimitReached) {
                LaunchedEffect(Unit) {
                    finish()
                }
            }

            val isTimeRunningLow by timeLimitManager.isTimeRunningLow.collectAsState()
            LaunchedEffect(isTimeRunningLow) {
                if (isTimeRunningLow) {
                    Toast.makeText(this@VideoPlayerActivity, R.string.toast_time_running_low, Toast.LENGTH_LONG).show()
                }
            }

            val state by viewModel.uiState.collectAsState()
            val currentVideo = state.currentVideo
            if (currentVideo == null) {
                LaunchedEffect(Unit) { finish() }
                return@setContent
            }
            val playlist = state.playlist
            val isFavorite = state.isFavorite
            val isPlaying = state.isPlaying
            val showOverlay = state.showOverlay
            val isLocked = state.isLocked
            val currentPosition = state.currentPosition
            val totalDuration = state.totalDuration
            val showArrows = state.showPlayerArrows
            val showFavoritesSetting = state.showFavorites
            val showCastSetting = state.showCast
            val showLockSetting = state.showLockSetting

            KidsFriendlyVideoPlayerTheme(themeMode = ThemeMode.OLED) {
                val context = LocalContext.current
                val resources = LocalResources.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val configuration = LocalConfiguration.current
                val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                val isTablet = configuration.smallestScreenWidthDp >= 600
                val isPremium = state.isPremium

                val watchTime = remember { WatchTimeTracker() }
                // Listeners/observers outlive recompositions, so read the *current* video.
                val latestVideo by rememberUpdatedState(currentVideo)

                val portraitListState = rememberLazyListState()
                val landscapeListState = rememberLazyListState()
                val isInteracting = portraitListState.isScrollInProgress || landscapeListState.isScrollInProgress
                
                val playerWeight by animateFloatAsState(
                    targetValue = if (showOverlay) 0.4f else 0.999f,
                    animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioLowBouncy),
                    label = "playerWeight"
                )
                
                val scope = rememberCoroutineScope()

                LaunchedEffect(isLocked, showOverlay) {
                    hideSystemBars()
                }

                LaunchedEffect(isLocked) {
                    requestedOrientation = if (isLocked) {
                        ActivityInfo.SCREEN_ORIENTATION_LOCKED
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                    }
                }

                BackHandler(enabled = isLocked) {
                    Toast.makeText(context, resources.getString(R.string.toast_screen_locked), Toast.LENGTH_SHORT).show()
                }

                val exoPlayer = remember {
                    // Playback source is always a local file or a persisted SAF content:// URI,
                    // never a network stream, so we keep the fast startup (low
                    // bufferForPlaybackMs) but raise min/maxBufferMs well above the old
                    // streaming-style values to absorb slow storage (USB/external SD/SAF)
                    // without visibly stuttering mid-playback.
                    val loadControl = DefaultLoadControl.Builder()
                        .setBufferDurationsMs(
                            /* minBufferMs          */ MIN_BUFFER_MS,
                            /* maxBufferMs          */ MAX_BUFFER_MS,
                            /* bufferForPlaybackMs  */ START_PLAYBACK_BUFFER_MS,
                            /* bufferForPlaybackAfterRebufferMs */ REBUFFER_PLAYBACK_BUFFER_MS
                        )
                        .setPrioritizeTimeOverSizeThresholds(true)
                        .build()

                    ExoPlayer.Builder(context)
                        .setLoadControl(loadControl)
                        .build()
                }.also { player = it }

                LaunchedEffect(currentVideo.filePath) {
                    try {
                        val uri = if (currentVideo.filePath.startsWith("content://")) {
                            currentVideo.filePath.toUri()
                        } else {
                            Uri.fromFile(File(currentVideo.filePath))
                        }
                        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
                        exoPlayer.seekTo(currentVideo.lastPosition)
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = isPlaying
                    } catch (e: Exception) {
                        Log.e("PlayerActivity", "Error initializing player", e)
                    }
                }

                val playVideo: (VideoItem) -> Unit = { video ->
                    viewModel.recordUsage(currentVideo, watchTime.takeWatchedMs())

                    val posToSave = if (exoPlayer.playbackState == Player.STATE_ENDED) 0L else exoPlayer.currentPosition
                    viewModel.savePlaybackProgress(posToSave, exoPlayer.duration)

                    viewModel.onVideoSelected(video)
                    viewModel.setShowOverlay(false)
                }

                val playNext = {
                    viewModel.playNext()
                }

                val playPrev = {
                    viewModel.playPrev()
                }

                DisposableEffect(exoPlayer) {
                    val listener = object : Player.Listener {
                        override fun onIsPlayingChanged(playing: Boolean) {
                            watchTime.onPlayingChanged(playing)
                            viewModel.setPlaying(playing)
                            if (!playing && exoPlayer.playbackState != Player.STATE_ENDED) {
                                viewModel.setShowOverlay(true)
                            }
                        }

                        override fun onPlaybackStateChanged(state: Int) {
                            if (state == Player.STATE_READY) {
                                viewModel.updatePosition(exoPlayer.currentPosition, exoPlayer.duration)
                            } else if (state == Player.STATE_ENDED) {
                                viewModel.recordUsage(latestVideo, watchTime.takeWatchedMs())
                                if (viewModel.uiState.value.autoplayNext) playNext()
                                viewModel.savePlaybackProgress(0L, exoPlayer.duration)
                                viewModel.setShowOverlay(true)
                            }
                        }

                        override fun onPlayerError(error: PlaybackException) {
                            // A corrupt or deleted file would otherwise leave a blank screen.
                            Log.e("PlayerActivity", "Playback failed for ${latestVideo.filePath}", error)
                            Toast.makeText(context, R.string.toast_video_cannot_play, Toast.LENGTH_SHORT).show()
                            viewModel.setShowOverlay(true)
                            playNext()
                        }
                    }
                    exoPlayer.addListener(listener)
                    onDispose {
                        exoPlayer.removeListener(listener)
                    }
                }

                LaunchedEffect(exoPlayer, currentVideo.filePath) {
                    while (true) {
                        delay(PROGRESS_SAVE_INTERVAL_MS)
                        if (exoPlayer.duration > 0) {
                            val pos = exoPlayer.currentPosition
                            val dur = exoPlayer.duration
                            viewModel.updatePosition(pos, dur)
                            if (exoPlayer.isPlaying) {
                                viewModel.savePlaybackProgress(pos, dur)
                            }
                        }
                    }
                }

                LaunchedEffect(showOverlay, isPlaying, isInteracting) {
                    if (showOverlay && isPlaying && !isInteracting) {
                        delay(OVERLAY_AUTO_HIDE_MS)
                        viewModel.setShowOverlay(false)
                    }
                }

                LaunchedEffect(isPlaying) {
                    if (isPlaying) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_PAUSE -> {
                                viewModel.recordUsage(latestVideo, watchTime.takeWatchedMs())

                                val posToSave = if (exoPlayer.playbackState == Player.STATE_ENDED) 0L else exoPlayer.currentPosition
                                viewModel.savePlaybackProgress(posToSave, exoPlayer.duration)
                                exoPlayer.pause()
                            }
                            else -> {}
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        exoPlayer.release()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (isLandscape) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        viewModel.setShowOverlay(!showOverlay)
                                    }
                            ) {
                                AndroidView(
                                    factory = {
                                        PlayerView(it).apply {
                                            this.player = exoPlayer
                                            useController = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            AnimatedVisibility(
                                visible = showOverlay,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                VideoOverlay(
                                    currentVideo = currentVideo,
                                    isPlaying = isPlaying,
                                    isFavorite = isFavorite,
                                    onFavoriteToggle = {
                                        viewModel.toggleFavorite(currentVideo, onLimitReached = {
                                            context.showFavoriteLimitReachedToast()
                                        })
                                    },
                                    currentPosition = currentPosition,
                                    totalDuration = totalDuration,
                                    onPlayPause = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                    onSeek = { pos -> 
                                        viewModel.updatePosition(pos, exoPlayer.duration)
                                        exoPlayer.seekTo(pos) 
                                    },
                                    onPrev = playPrev,
                                    onNext = playNext,
                                    showArrows = showArrows,
                                    onBack = { finish() },
                                    isLandscape = true,
                                    isTablet = isTablet,
                                    isPremium = isPremium,
                                    playlist = playlist,
                                    landscapeListState = landscapeListState,
                                    onVideoSelected = playVideo,
                                    isLocked = isLocked,
                                    onLockClick = { 
                                        viewModel.setLocked(!isLocked)
                                        if (!isLocked) {
                                            Toast.makeText(context, resources.getString(R.string.toast_screen_locked), Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    showFavorites = showFavoritesSetting,
                                    showCast = showCastSetting,
                                    showLock = showLockSetting
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(playerWeight.coerceAtLeast(0.01f))
                                    .background(Color.Black)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        viewModel.setShowOverlay(!showOverlay)
                                    }
                            ) {
                                AndroidView(
                                    factory = {
                                        PlayerView(it).apply {
                                            this.player = exoPlayer
                                            useController = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                this@Column.AnimatedVisibility(
                                    visible = showOverlay,
                                    enter = fadeIn(),
                                    exit = fadeOut(),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    VideoOverlay(
                                        currentVideo = currentVideo,
                                        isPlaying = isPlaying,
                                        isFavorite = isFavorite,
                                        onFavoriteToggle = {
                                            viewModel.toggleFavorite(currentVideo, onLimitReached = {
                                                context.showFavoriteLimitReachedToast()
                                            })
                                        },
                                        currentPosition = currentPosition,
                                        totalDuration = totalDuration,
                                        onPlayPause = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                        onSeek = { pos -> 
                                            viewModel.updatePosition(pos, exoPlayer.duration)
                                            exoPlayer.seekTo(pos) 
                                        },
                                        onPrev = playPrev,
                                        onNext = playNext,
                                        showArrows = showArrows,
                                        onBack = { finish() },
                                        isLandscape = false,
                                        isPremium = isPremium,
                                        playlist = emptyList(),
                                        onVideoSelected = {},
                                        isLocked = isLocked,
                                        onLockClick = { 
                                            viewModel.setLocked(!isLocked)
                                            if (!isLocked) {
                                                Toast.makeText(context, resources.getString(R.string.toast_screen_locked), Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        showFavorites = showFavoritesSetting,
                                        showCast = showCastSetting,
                                        showLock = showLockSetting
                                    )
                                }
                            }

                            this@Column.AnimatedVisibility(
                                visible = showOverlay && !isLocked,
                                enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) + fadeIn(),
                                exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) + fadeOut(),
                                modifier = Modifier.weight((1f - playerWeight).coerceAtLeast(0.01f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.Black)
                                ) {
                                    Text(
                                        stringResource(R.string.label_more_videos),
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                    
                                    val playlistState = remember(playlist) { playlist }
                                    LazyColumn(
                                        state = portraitListState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        items(
                                            items = playlistState,
                                            key = { it.filePath },
                                            contentType = { "video" }
                                        ) { video ->
                                            VideoCard(
                                                video = video,
                                                getPlaylist = { playlistState },
                                                isPremium = isPremium,
                                                showFavorites = showFavoritesSetting,
                                                modifier = Modifier.fillMaxWidth(),
                                                onClickOverride = { playVideo(video) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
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
}

@Preview(showBackground = true, name = "Landscape Video Player Preview", widthDp = 800, heightDp = 400)
@Composable
fun VideoPlayerLandscapePreview() {
    KidsFriendlyVideoPlayerTheme(themeMode = ThemeMode.OLED) {
        androidx.compose.animation.AnimatedVisibility(visible = true) {
            VideoOverlay(
                currentVideo = VideoItem("path", "Sample Video", thumbnail = "", duration = 120000),
                isPlaying = true,
                isFavorite = true,
                onFavoriteToggle = {},
                currentPosition = 30000,
                totalDuration = 120000,
                onPlayPause = {},
                onSeek = {},
                onPrev = {},
                onNext = {},
                showArrows = true,
                onBack = {},
                isLandscape = true,
                isTablet = false,
                playlist = listOf(
                    VideoItem("path1", "Video 1", thumbnail = "", duration = 60000),
                    VideoItem("path2", "Video 2", thumbnail = "", duration = 180000)
                ),
                onVideoSelected = {},
                isPremium = true
            )
        }
    }
}
