package com.example.kids_friendly_video_player

import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import coil.decode.VideoFrameDecoder
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import coil.size.Precision
import coil.size.Size
import kotlinx.coroutines.delay
import java.util.Locale

class PlayerActivity : ComponentActivity() {
    private var player: ExoPlayer? = null

    @OptIn(UnstableApi::class)
    @Suppress("DEPRECATION", "UNCHECKED_CAST")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        val initialVideo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("video", VideoItem::class.java)
        } else {
            intent.getSerializableExtra("video") as? VideoItem
        }
        
        val playlist = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("playlist", ArrayList::class.java) as? List<VideoItem> ?: emptyList()
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra("playlist") as? List<VideoItem> ?: emptyList()
        }

        if (initialVideo == null) {
            finish()
            return
        }

        setContent {
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val configuration = LocalConfiguration.current
            val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            
            var isPlaying by remember { mutableStateOf(true) }
            var showOverlay by remember { mutableStateOf(false) }
            var currentVideo by remember { mutableStateOf(initialVideo) }
            
            var currentPosition by remember { mutableLongStateOf(0L) }
            var totalDuration by remember { mutableLongStateOf(0L) }
            
            val exoPlayer = remember {
                // Low-end memory tuning: Reduce buffer sizes
                val loadControl = DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        15000, // Min buffer 15s
                        30000, // Max buffer 30s
                        500,   // Buffer for playback 0.5s
                        1000   // Buffer for re-playback 1s
                    ).build()

                ExoPlayer.Builder(context)
                    .setLoadControl(loadControl)
                    .build().apply {
                        val progress = ProgressManager.getProgress(context, currentVideo.filePath)
                        setMediaItem(MediaItem.fromUri(currentVideo.filePath))
                        seekTo(progress.first)
                        prepare()
                        playWhenReady = true
                    }
            }.also { player = it }

            // Common logic for selecting a video
            val playVideo = { video: VideoItem ->
                ProgressManager.saveProgress(
                    context, 
                    currentVideo.filePath, 
                    exoPlayer.currentPosition, 
                    exoPlayer.duration
                )
                val progress = ProgressManager.getProgress(context, video.filePath)
                exoPlayer.setMediaItem(MediaItem.fromUri(video.filePath))
                exoPlayer.seekTo(progress.first)
                exoPlayer.prepare()
                exoPlayer.play()
                currentVideo = video
                showOverlay = false
            }

            // ExoPlayer Listener for auto-next
            LaunchedEffect(exoPlayer, playlist) {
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
                            val currentIndex = playlist.indexOfFirst { it.filePath == currentVideo.filePath }
                            if (currentIndex != -1 && currentIndex < playlist.size - 1) {
                                val nextVideo = playlist[currentIndex + 1]
                                playVideo(nextVideo)
                            } else {
                                showOverlay = true
                            }
                        }
                    }
                }
                exoPlayer.addListener(listener)
            }

            // Sync progress - Increased interval for low-end hardware (less storage pressure)
            LaunchedEffect(exoPlayer, currentVideo) {
                while (true) {
                    currentPosition = exoPlayer.currentPosition
                    if (exoPlayer.duration > 0) {
                        totalDuration = exoPlayer.duration
                    }
                    if (isPlaying) {
                        ProgressManager.saveProgress(
                            context, 
                            currentVideo.filePath, 
                            currentPosition, 
                            totalDuration
                        )
                    }
                    delay(2000) // Increased from 500ms
                }
            }

            LaunchedEffect(showOverlay, isPlaying) {
                if (showOverlay && isPlaying) {
                    delay(5000)
                    showOverlay = false
                }
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_PAUSE) {
                        ProgressManager.saveProgress(
                            context, 
                            currentVideo.filePath, 
                            exoPlayer.currentPosition, 
                            exoPlayer.duration
                        )
                        exoPlayer.pause()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    exoPlayer.release()
                }
            }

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
                            currentPosition = currentPosition,
                            totalDuration = totalDuration,
                            onPlayPause = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                            onSeek = { 
                                currentPosition = it
                                exoPlayer.seekTo(it) 
                            },
                            onBack = { finish() },
                            isLandscape = true,
                            playlist = playlist,
                            onVideoSelected = playVideo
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
                    val columnScope = this
                    // Player Section
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(if (showOverlay) 0.4f else 1f)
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

                        columnScope.AnimatedVisibility(
                            visible = showOverlay,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            VideoOverlay(
                                currentVideo = currentVideo,
                                isPlaying = isPlaying,
                                currentPosition = currentPosition,
                                totalDuration = totalDuration,
                                onPlayPause = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                onSeek = { 
                                    currentPosition = it
                                    exoPlayer.seekTo(it) 
                                },
                                onBack = { finish() },
                                isLandscape = false,
                                playlist = emptyList(), // No playlist inside the player overlay for portrait
                                onVideoSelected = {}
                            )
                        }
                    }

                    // Portrait List below the player
                    columnScope.AnimatedVisibility(
                        visible = showOverlay,
                        enter = androidx.compose.animation.expandVertically() + fadeIn(),
                        exit = androidx.compose.animation.shrinkVertically() + fadeOut(),
                        modifier = Modifier.weight(0.6f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Black)
                        ) {
                            Text(
                                "More videos",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(16.dp)
                            )
                            
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(playlist, key = { it.filePath }) { video ->
                                    Box(modifier = Modifier.clickable { playVideo(video) }) {
                                        VideoCard(video, { playlist })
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

@Composable
fun VideoOverlay(
    currentVideo: VideoItem,
    isPlaying: Boolean,
    currentPosition: Long,
    totalDuration: Long,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onBack: () -> Unit,
    isLandscape: Boolean,
    modifier: Modifier = Modifier,
    playlist: List<VideoItem> = emptyList(),
    onVideoSelected: (VideoItem) -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(32.dp))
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
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            if (isLandscape && playlist.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    items(playlist, key = { it.filePath }) { video ->
                        LandscapePlaylistItem(
                            video = video, 
                            isSelected = video.filePath == currentVideo.filePath,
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
                IconButton(onClick = onPlayPause) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(formatTime(currentPosition), color = Color.White, fontSize = 14.sp)
                
                Slider(
                    value = currentPosition.toFloat(),
                    onValueChange = { onSeek(it.toLong()) },
                    valueRange = 0f..maxOf(1f, totalDuration.toFloat()),
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.Red,
                        activeTrackColor = Color.Red,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                    )
                )
                
                Text(formatTime(totalDuration), color = Color.White, fontSize = 14.sp)
            }
        }
    }
}

private fun formatTime(millis: Long): String {
    val totalSeconds = millis / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
}

@OptIn(UnstableApi::class)
@Composable
fun LandscapePlaylistItem(video: VideoItem, isSelected: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val imageRequest = remember(video.filePath, video.previewTimestamp) {
        ImageRequest.Builder(context)
            .data(video.filePath)
            .decoderFactory(VideoFrameDecoder.Factory())
            .videoFrameMillis(video.previewTimestamp)
            .size(Size(320, 180))
            .bitmapConfig(Bitmap.Config.RGB_565) // Memory optimization
            .precision(Precision.INEXACT)        // Performance optimization
            .allowHardware(true)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    Column(
        modifier = Modifier.width(180.dp)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clickable { onClick() },
            shape = RoundedCornerShape(12.dp),
            border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, Color.Red) else null
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                
                val durationText = remember(video.duration) { formatTime(video.duration) }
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
