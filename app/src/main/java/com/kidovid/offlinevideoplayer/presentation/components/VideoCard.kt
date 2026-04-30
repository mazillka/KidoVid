package com.kidovid.offlinevideoplayer.presentation.components

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.data.local.VideoDatabase
import com.kidovid.offlinevideoplayer.data.manager.SettingsManager
import com.kidovid.offlinevideoplayer.domain.model.VideoItem
import com.kidovid.offlinevideoplayer.presentation.player.PlaylistHolder
import com.kidovid.offlinevideoplayer.presentation.player.VideoPlayerActivity
import com.kidovid.offlinevideoplayer.ui.theme.KidsRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VideoCard(
    video: VideoItem,
    getPlaylist: () -> List<VideoItem>,
    modifier: Modifier = Modifier,
    isPremium: Boolean,
    showFavorites: Boolean = true,
    onClickOverride: (() -> Unit)? = null,
    onFavoriteLimitReached: (() -> Unit)? = null,
    onFavoriteChanged: ((Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isFavorite by remember(video.filePath, video.isFavorite) { mutableStateOf(video.isFavorite) }
    
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessLow
        ),
        label = "videoCardScale"
    )
    val rotation by animateFloatAsState(
        targetValue = if (isPressed) -2f else 0f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioHighBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "videoCardRotation"
    )

    val progress = remember(video.lastPosition, video.duration) {
        if (video.duration > 0) video.lastPosition.toFloat() / video.duration else 0f
    }

    Column(
        modifier = modifier
            .graphicsLayer(
                scaleX = scale, 
                scaleY = scale,
                rotationZ = rotation
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                if (onClickOverride != null) {
                    onClickOverride()
                } else {
                    val intent = Intent(context, VideoPlayerActivity::class.java).apply {
                        putExtra("video", video)
                        val playlist = getPlaylist()
                        if (playlist.isNotEmpty()) {
                            PlaylistHolder.playlist = playlist
                        }
                    }
                    context.startActivity(intent)
                }
            }
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val imageRequest = remember(video.thumbnail) {
                    ImageRequest.Builder(context)
                        .data(video.thumbnail)
                        .memoryCacheKey(video.thumbnail)
                        .diskCacheKey(video.thumbnail)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .size(Size(320, 180))
                        .bitmapConfig(Bitmap.Config.RGB_565)
                        .precision(Precision.INEXACT)
                        .allowHardware(true)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // Play Icon Overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.05f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        color = Color.White.copy(alpha = 0.8f),
                        shape = CircleShape,
                        shadowElevation = 4.dp
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(8.dp)
                                .fillMaxSize()
                        )
                    }
                }

                // Favorite Star Button
                if (showFavorites) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(36.dp)
                            .clickable {
                                scope.launch {
                                    val currentFavoritesCount = withContext(Dispatchers.IO) {
                                        com.kidovid.offlinevideoplayer.data.local.VideoDatabase.getDatabase(context).videoDao().getFavoriteVideos().size
                                    }
                                    
                                    if (!isFavorite && !isPremium && currentFavoritesCount >= 3) {
                                        onFavoriteLimitReached?.invoke()
                                    } else {
                                        isFavorite = !isFavorite
                                        onFavoriteChanged?.invoke(isFavorite)
                                        withContext(Dispatchers.IO) {
                                            VideoDatabase.Companion.getDatabase(context).videoDao().updateFavorite(video.filePath, isFavorite)
                                        }
                                    }
                                }
                            },
                        color = Color.Black.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                            contentDescription = stringResource(R.string.content_desc_favorite),
                            tint = if (isFavorite) Color(0xFFFFD700) else Color.White,
                            modifier = Modifier.padding(6.dp)
                        )
                    }
                }

                if (video.duration > 0) {
                    val durationText = remember(video.duration) {
                        val totalSeconds = video.duration / 1000
                        val minutes = totalSeconds / 60
                        val seconds = totalSeconds % 60
                        context.getString(R.string.time_format, minutes, seconds)
                    }

                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                        color = Color.Black.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = durationText,
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (progress > 0.05f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Color.White.copy(alpha = 0.3f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .background(KidsRed)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}
