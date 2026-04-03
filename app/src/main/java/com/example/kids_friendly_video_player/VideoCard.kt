package com.example.kids_friendly_video_player

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.decode.VideoFrameDecoder
import coil.request.CachePolicy
import coil.request.videoFrameMillis
import coil.size.Precision
import coil.size.Size
import com.example.kids_friendly_video_player.ui.theme.KidsRed
import com.example.kids_friendly_video_player.ui.theme.DarkCardBackground
import java.util.Locale

@Composable
fun VideoCard(
    video: VideoItem, 
    getPlaylist: () -> List<VideoItem>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    // Interaction state for scale effect
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    
    // Use State directly in graphicsLayer to avoid recomposing the entire card during animation
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) 1.02f else 1f, 
        label = "scale"
    )

    val progress = remember(video.lastPosition, video.duration) {
        if (video.duration > 0) video.lastPosition.toFloat() / video.duration else 0f
    }

    // Optimized ImageRequest for low-end hardware
    val imageRequest = remember(video.filePath, video.previewTimestamp) {
        ImageRequest.Builder(context)
            .data(video.filePath)
            .decoderFactory(VideoFrameDecoder.Factory())
            .videoFrameMillis(video.previewTimestamp)
            .size(Size(320, 180)) 
            .bitmapConfig(Bitmap.Config.RGB_565) // 50% less memory than ARGB_8888
            .precision(Precision.INEXACT)        // Faster loading, less CPU
            .allowHardware(true)                 // Use GPU memory
            .crossfade(true)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
                clip = true
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null 
            ) {
                val intent = Intent(context, PlayerActivity::class.java).apply {
                    putExtra("video", video)
                    val playlist = getPlaylist()
                    if (playlist.isNotEmpty()) {
                        putExtra("playlist", ArrayList(playlist))
                    }
                }
                context.startActivity(intent)
            }
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkCardBackground),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = video.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // Timestamp / Duration Badge
                if (video.duration > 0) {
                    val durationText = remember(video.duration) {
                        val totalSeconds = video.duration / 1000
                        val minutes = totalSeconds / 60
                        val seconds = totalSeconds % 60
                        String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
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
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = video.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
