package com.kidovid.offlinevideoplayer.presentation.player

import com.kidovid.offlinevideoplayer.ui.theme.ThemeMode

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.VideoDatabase
import com.kidovid.offlinevideoplayer.data.manager.ProgressManager
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.presentation.components.ParentalLockDialog
import com.kidovid.offlinevideoplayer.presentation.components.VideoCard
import com.kidovid.offlinevideoplayer.ui.theme.KidsFriendlyVideoPlayerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import java.io.File

class VideoPlayerActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null

    private fun hideSystemBars() {
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
    }

    private fun showSystemBars() {
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            @Suppress("DEPRECATION")
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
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

        val initialVideo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("video", VideoItem::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra("video") as? VideoItem
        }
        
        val playlist = PlaylistHolder.playlist

        if (initialVideo == null) {
            finish()
            return
        }

        setContent {
            KidsFriendlyVideoPlayerTheme(themeMode = ThemeMode.OLED) {
                val context = LocalContext.current
                val appContainer = (context.applicationContext as com.kidovid.offlinevideoplayer.App).container
                val settingsManager = appContainer.settingsManager
                val progressManager = appContainer.progressManager
                val lifecycleOwner = LocalLifecycleOwner.current
                val configuration = LocalConfiguration.current
                val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                val isTablet = configuration.smallestScreenWidthDp >= 600
                val showArrows = remember { settingsManager.isShowPlayerArrowsEnabled() }
                val isPremium = remember { settingsManager.isPremium() }

                var isLocked by rememberSaveable { mutableStateOf(false) }
                var isPlaying by remember { mutableStateOf(true) }
                var showOverlay by remember { mutableStateOf(false) }
                var currentVideo by remember { mutableStateOf(initialVideo) }
                var isFavorite by remember { mutableStateOf(currentVideo.isFavorite) }
                
                var currentPosition by remember { mutableLongStateOf(0L) }
                var totalDuration by remember { mutableLongStateOf(0L) }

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
                    if (isLocked) {
                        hideSystemBars()
                    } else {
                        if (showOverlay) {
                            showSystemBars()
                        } else {
                            hideSystemBars()
                        }
                    }
                }

                BackHandler(enabled = isLocked) {
                    Toast.makeText(context, context.getString(R.string.toast_screen_locked), Toast.LENGTH_SHORT).show()
                }
            


            val exoPlayer = remember {
                val loadControl = DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        /* minBufferMs          */ 5_000,
                        /* maxBufferMs          */ 8_000, // Reduced from 12k for low-RAM devices
                        /* bufferForPlaybackMs  */ 500,
                        /* bufferForPlaybackAfterRebufferMs */ 1_000
                    )
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()

                ExoPlayer.Builder(context)
                    .setLoadControl(loadControl)
                    .build()
            }.also { player = it }

            // Initialize player on first launch
            LaunchedEffect(initialVideo) {
                try {
                    val progress = progressManager.getProgress(initialVideo.filePath)
                    val uri = if (initialVideo.filePath.startsWith("content://")) {
                        Uri.parse(initialVideo.filePath)
                    } else {
                        Uri.fromFile(File(initialVideo.filePath))
                    }
                    exoPlayer.setMediaItem(MediaItem.fromUri(uri))
                    exoPlayer.seekTo(progress.first)
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                } catch (e: Exception) {
                    Log.e("PlayerActivity", "Error initializing player", e)
                }
            }

            // Common logic for selecting a video
            val playVideo: (VideoItem) -> Unit = { video ->
                scope.launch {
                    try {
                        val posToSave = if (exoPlayer.playbackState == Player.STATE_ENDED) 0L else exoPlayer.currentPosition
                        progressManager.saveProgress(
                            currentVideo.filePath, 
                            posToSave, 
                            exoPlayer.duration
                        )
                        val progress = progressManager.getProgress(video.filePath)
                        val uri = if (video.filePath.startsWith("content://")) {
                            Uri.parse(video.filePath)
                        } else {
                            Uri.fromFile(File(video.filePath))
                        }
                        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
                        exoPlayer.seekTo(progress.first)
                        exoPlayer.prepare()
                        exoPlayer.play()
                        currentVideo = video
                        isFavorite = video.isFavorite
                        showOverlay = false
                    } catch (e: Exception) {
                        Log.e("PlayerActivity", "Error playing video", e)
                    }
                }
            }

            val playNext = {
                val currentIndex = playlist.indexOfFirst { it.filePath == currentVideo.filePath }
                if (currentIndex != -1 && currentIndex < playlist.size - 1) {
                    playVideo(playlist[currentIndex + 1])
                }
            }

            val playPrev = {
                val currentIndex = playlist.indexOfFirst { it.filePath == currentVideo.filePath }
                if (currentIndex != -1 && currentIndex > 0) {
                    playVideo(playlist[currentIndex - 1])
                }
            }

            // ExoPlayer Listener for auto-next
            DisposableEffect(exoPlayer, playlist) {
                val listener = object : Player.Listener {
                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
                        if (!playing && exoPlayer.playbackState != Player.STATE_ENDED) {
                            showOverlay = true
                        }
                    }

                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_READY) {
                            totalDuration = exoPlayer.duration
                        } else if (state == Player.STATE_ENDED) {
                            playNext()
                            scope.launch {
                                progressManager.saveProgress(currentVideo.filePath, 0L, exoPlayer.duration)
                            }
                            showOverlay = true
                        }
                    }
                }
                exoPlayer.addListener(listener)
                onDispose {
                    exoPlayer.removeListener(listener)
                }
            }

            // Sync progress — runs on main, saves on IO via ProgressManager
            LaunchedEffect(exoPlayer, currentVideo) {
                while (true) {
                    delay(3000)
                    if (exoPlayer.duration > 0) {
                        currentPosition = exoPlayer.currentPosition
                        totalDuration = exoPlayer.duration
                        
                        if (isPlaying) {
                            progressManager.saveProgress(
                                currentVideo.filePath,
                                currentPosition,
                                totalDuration
                            )
                        }
                    }
                }
            }

            LaunchedEffect(showOverlay, isPlaying, isInteracting) {
                if (showOverlay && isPlaying && !isInteracting) {
                    delay(5000)
                    showOverlay = false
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
                    if (event == Lifecycle.Event.ON_PAUSE) {
                        scope.launch {
                            val posToSave = if (exoPlayer.playbackState == Player.STATE_ENDED) 0L else exoPlayer.currentPosition
                            progressManager.saveProgress(
                                currentVideo.filePath, 
                                posToSave,
                                exoPlayer.duration
                            )
                        }
                        exoPlayer.pause()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    exoPlayer.release()
                    PlaylistHolder.playlist = emptyList()
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                if (isLandscape) {
                    // Landscape: Fullscreen player with overlay (Z-order)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    ) {
                        // Player Section - Fullscreen
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    showOverlay = !showOverlay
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

                        // UI Overlay (Controls and Horizontal List)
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
                                    isFavorite = !isFavorite
                                    scope.launch(Dispatchers.IO) {
                                        VideoDatabase.Companion.getDatabase(context).videoDao().updateFavorite(currentVideo.filePath, isFavorite)
                                    }
                                },
                                currentPosition = currentPosition,
                                totalDuration = totalDuration,
                                onPlayPause = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                onSeek = { 
                                    currentPosition = it
                                    exoPlayer.seekTo(it) 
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
                                    isLocked = !isLocked 
                                    if (isLocked) {
                                        Toast.makeText(context, context.getString(R.string.toast_screen_locked), Toast.LENGTH_SHORT).show()
                                    }
                                },
                                showFavorites = remember { settingsManager.isShowFavoritesEnabled() },
                                showCast = remember { settingsManager.isShowCastEnabled() },
                                showLock = remember { settingsManager.isShowLockEnabled() }
                            )
                        }
                    }
                } else {
                    // Portrait Layout: Video at top, List at bottom (not overlapping)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    ) {
                        // Player Section
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(playerWeight.coerceAtLeast(0.01f))
                                .background(Color.Black)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    showOverlay = !showOverlay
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
                                        isFavorite = !isFavorite
                                        scope.launch(Dispatchers.IO) {
                                            VideoDatabase.Companion.getDatabase(context).videoDao().updateFavorite(currentVideo.filePath, isFavorite)
                                        }
                                    },
                                    currentPosition = currentPosition,
                                    totalDuration = totalDuration,
                                    onPlayPause = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                    onSeek = { 
                                        currentPosition = it
                                        exoPlayer.seekTo(it) 
                                    },
                                    onPrev = playPrev,
                                    onNext = playNext,
                                    showArrows = showArrows,
                                    onBack = { finish() },
                                    isLandscape = false,
                                    isPremium = isPremium,
                                    playlist = emptyList(), // No playlist inside the player overlay for portrait
                                    onVideoSelected = {},
                                    isLocked = isLocked,
                                    onLockClick = { 
                                        isLocked = !isLocked 
                                        if (isLocked) {
                                            Toast.makeText(context, context.getString(R.string.toast_screen_locked), Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    showFavorites = remember { settingsManager.isShowFavoritesEnabled() },
                                    showCast = remember { settingsManager.isShowCastEnabled() },
                                    showLock = remember { settingsManager.isShowLockEnabled() }
                                )
                            }
                        }

                        // Portrait List below the player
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
                                            showFavorites = remember { settingsManager.isShowFavoritesEnabled() },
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
}

@OptIn(UnstableApi::class, ExperimentalFoundationApi::class)
@Composable
fun AnimatedVisibilityScope.VideoOverlay(
    currentVideo: VideoItem,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onFavoriteToggle: () -> Unit,
    currentPosition: Long,
    totalDuration: Long,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onBack: () -> Unit,
    isLandscape: Boolean,
    modifier: Modifier = Modifier,
    onPrev: () -> Unit = {},
    onNext: () -> Unit = {},
    showArrows: Boolean = true,
    isTablet: Boolean = false,
    playlist: List<VideoItem> = emptyList(),
    landscapeListState: LazyListState = rememberLazyListState(),
    onVideoSelected: (VideoItem) -> Unit = {},
    isLocked: Boolean = false,
    onLockClick: () -> Unit = {},
    isPremium: Boolean = false,
    showFavorites: Boolean = true,
    showCast: Boolean = true,
    showLock: Boolean = true
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .fillMaxSize()
    ) {
        // Semi-transparent background that also fades
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isLocked) 0.01f else 0.4f))
        )

        // Top Bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .animateEnterExit(
                    enter = slideInVertically { -it },
                    exit = slideOutVertically { -it }
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isLocked) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.content_desc_back),
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = currentVideo.title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (showFavorites) {
                    IconButton(onClick = onFavoriteToggle) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                            contentDescription = stringResource(R.string.content_desc_favorite),
                            tint = if (isFavorite) Color(0xFFFFD700) else Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                if (showCast) {
                    AndroidView(
                        factory = { context ->
                            MediaRouteButton(context).apply {
                                CastButtonFactory.setUpMediaRouteButton(context, this)
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    )
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            if (showLock) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = { onLockClick() }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = stringResource(R.string.content_desc_lock),
                        tint = Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }


        // Bottom Controls
        if (!isLocked) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .animateEnterExit(
                        enter = slideInVertically { it },
                        exit = slideOutVertically { it }
                    )
                    .padding(bottom = 16.dp)
            ) {
                if (isLandscape && playlist.isNotEmpty()) {
                    val playlistState = remember(playlist) { playlist }
                    LazyRow(
                        state = landscapeListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        items(
                            items = playlistState,
                            key = { it.filePath },
                            contentType = { "video" }
                        ) { video ->
                            LandscapePlaylistItem(
                                video = video,
                                isSelected = video.filePath == currentVideo.filePath,
                                isTablet = isTablet,
                                onClick = { onVideoSelected(video) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showArrows) {
                        IconButton(onClick = onPrev) {
                            Icon(
                                imageVector = Icons.Default.SkipPrevious,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    IconButton(onClick = onPlayPause) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    if (showArrows) {
                        IconButton(onClick = onNext) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    Text(formatTime(context, currentPosition), color = Color.White, fontSize = 14.sp)

                    Slider(
                        value = currentPosition.toFloat(),
                        onValueChange = { onSeek(it.toLong()) },
                        valueRange = 0f..maxOf(1f, totalDuration.toFloat()),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.Red,
                            activeTrackColor = Color.Red,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                        )
                    )

                    Text(formatTime(context, totalDuration), color = Color.White, fontSize = 14.sp)
                }
            }
        }
    }
}


private fun formatTime(context: Context, millis: Long): String {
    val totalSeconds = millis / 1000
    val minutes = (totalSeconds / 60).toInt()
    val seconds = (totalSeconds % 60).toInt()
    return context.getString(R.string.time_format, minutes, seconds)
}

@OptIn(UnstableApi::class)
@Composable
fun LandscapePlaylistItem(
    video: VideoItem,
    isSelected: Boolean,
    isTablet: Boolean = false,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        label = "landscapeItemScale"
    )

    val itemWidth = if (isTablet) 280.dp else 180.dp

    val imageRequest = remember(video.thumbnail) {
        ImageRequest.Builder(context)
            .data(video.thumbnail)
            .memoryCacheKey(video.thumbnail)
            .diskCacheKey(video.thumbnail)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .size(if (isTablet) 640 else 320, if (isTablet) 360 else 180)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .precision(Precision.INEXACT)
            .allowHardware(true)
            .build()
    }

    Column(
        modifier = Modifier
            .width(itemWidth)
            .graphicsLayer(scaleX = scale, scaleY = scale)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) { onClick() },
            shape = RoundedCornerShape(12.dp),
            border = if (isSelected) BorderStroke(2.dp, Color.Red) else null
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                
                val durationText = remember(video.duration) { formatTime(context, video.duration) }
                if (video.duration > 0) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                        color = Color.Black.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            durationText, 
                            color = Color.White, 
                            fontSize = 10.sp, 
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Text(
            text = video.title,
            color = Color.White,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
            fontWeight = FontWeight.Bold
        )
    }
}


@Preview(showBackground = true, name = "Landscape Video Player Preview", widthDp = 800, heightDp = 400)
@Composable
fun VideoPlayerLandscapePreview() {
    KidsFriendlyVideoPlayerTheme(themeMode = ThemeMode.OLED) {
        AnimatedVisibility(visible = true) {
            VideoOverlay(
                currentVideo = VideoItem("path", "Sample Video with a very long title that might overflow", thumbnail = "", duration = 120000),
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
                    VideoItem("path2", "Video 2", thumbnail = "", duration = 180000),
                    VideoItem("path3", "Video 3", thumbnail = "", duration = 90000)
                ),
                onVideoSelected = {},
                isPremium = true
            )
        }
    }
}

@Preview(showBackground = true, name = "Landscape Video Player Preview - Tablet", widthDp = 1280, heightDp = 800)
@Composable
fun VideoPlayerLandscapeTabletPreview() {
    KidsFriendlyVideoPlayerTheme(themeMode = ThemeMode.OLED) {
        AnimatedVisibility(visible = true) {
            VideoOverlay(
                currentVideo = VideoItem("path", "Sample Video - Tablet", thumbnail = "", duration = 120000),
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
                isTablet = true,
                playlist = listOf(
                    VideoItem("path1", "Video 1", thumbnail = "", duration = 60000),
                    VideoItem("path2", "Video 2", thumbnail = "", duration = 180000),
                    VideoItem("path3", "Video 3", thumbnail = "", duration = 90000)
                ),
                onVideoSelected = {},
                isPremium = true
            )
        }
    }
}

@Preview(showBackground = true, name = "Portrait Video Player Preview")
@Composable
fun VideoPlayerPortraitPreview() {
    KidsFriendlyVideoPlayerTheme(themeMode = ThemeMode.OLED) {
        AnimatedVisibility(visible = true) {
            VideoOverlay(
                currentVideo = VideoItem("path", "Sample Video", thumbnail = "", duration = 120000),
                isPlaying = false,
                isFavorite = false,
                onFavoriteToggle = {},
                currentPosition = 30000,
                totalDuration = 120000,
                onPlayPause = {},
                onSeek = {},
                onPrev = {},
                onNext = {},
                showArrows = true,
                onBack = {},
                isLandscape = false,
                playlist = emptyList(),
                onVideoSelected = {},
                isPremium = true
            )
        }
    }
}
