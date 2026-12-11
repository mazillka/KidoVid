package com.kidovid.offlinevideoplayer.presentation.components

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kidovid.offlinevideoplayer.R
import com.kidovid.offlinevideoplayer.presentation.util.focusHighlight
import com.kidovid.offlinevideoplayer.domain.model.VideoCategory

@Composable
fun KidsTopBar(
    categories: List<VideoCategory>,
    selectedCategory: VideoCategory?,
    onCategorySelected: (VideoCategory?) -> Unit,
    onSettingsClicked: () -> Unit,
    onRefreshClicked: () -> Unit = {},
    categoryImages: Map<String, String> = emptyMap(),
    isTablet: Boolean = false
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = if (isLandscape) 6.dp else 16.dp, 
                bottom = if (isLandscape) 10.dp else 20.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 20.dp)
        ) {
            // 1. All
            item {
                CategoryChip(
                    text = stringResource(R.string.category_all),
                    icon = Icons.Rounded.WbSunny,
                    isSelected = selectedCategory == null,
                    onClick = { onCategorySelected(null) },
                    isTablet = isTablet
                )
            }

            // 2. Folder-based categories
            items(categories) { category ->
                CategoryChip(
                    text = category.name,
                    icon = getCategoryIcon(category.name, context),
                    imageUri = categoryImages[category.name],
                    isSelected = selectedCategory == category,
                    onClick = { onCategorySelected(category) },
                    isTablet = isTablet
                )
            }
            
            // 3. Refresh (rescans folders, regenerating missing thumbnails)
            item {
                val buttonSize = if (isTablet) 56.dp else 64.dp
                Surface(
                    onClick = onRefreshClicked,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f),
                    modifier = Modifier.focusHighlight(CircleShape).size(buttonSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.content_desc_refresh),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(if (isTablet) 28.dp else 32.dp)
                        )
                    }
                }
            }

            // 4. Settings
            item {
                val settingsSize = if (isTablet) 56.dp else 64.dp
                val iconSize = if (isTablet) 28.dp else 32.dp

                Surface(
                    onClick = onSettingsClicked,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f),
                    modifier = Modifier.focusHighlight(CircleShape).size(settingsSize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.content_desc_settings),
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryChip(
    text: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    isTablet: Boolean = false,
    imageUri: String? = null
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    
    val cornerRadius = if (isTablet) 12.dp else 16.dp
    
    val chipShape = RoundedCornerShape(if (isLandscape) 12.dp else cornerRadius)
    Surface(
        onClick = onClick,
        modifier = Modifier.focusHighlight(chipShape),
        shape = chipShape,
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        tonalElevation = if (isSelected) 8.dp else 2.dp,
        shadowElevation = if (isSelected) 4.dp else 1.dp
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (isTablet) 14.dp else 16.dp, 
                vertical = if (isTablet) 12.dp else 14.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (imageUri != null) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(if (isTablet) 28.dp else 36.dp).clip(CircleShape)
                )
            } else Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(if (isTablet) 24.dp else 32.dp),
                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(if (isLandscape) 10.dp else 12.dp))
            Text(
                text = text,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (isTablet) 14.sp else (if (isLandscape) 14.sp else 16.sp)
            )
        }
    }
}

fun getCategoryIcon(name: String, context: Context): ImageVector {
    val lowerName = name.lowercase()
    
    return when {
        lowerName.contains("kids") || lowerName.contains("children") -> Icons.Rounded.Star
        lowerName.contains("cartoon") || lowerName.contains("show") || lowerName.contains("movie") -> Icons.Rounded.Movie
        lowerName.contains("music") || lowerName.contains("song") -> Icons.Rounded.MusicNote
        lowerName.contains("learn") || lowerName.contains("abc") || lowerName.contains("school") -> Icons.Rounded.Lightbulb
        lowerName.contains("explore") || lowerName.contains("world") || lowerName.contains("nature") -> Icons.Rounded.Explore
        lowerName.contains("favorite") -> Icons.Rounded.Star
        else -> {
            val shows = context.getString(R.string.category_shows).lowercase()
            val music = context.getString(R.string.category_music).lowercase()
            val learning = context.getString(R.string.category_learning).lowercase()
            val explore = context.getString(R.string.category_explore).lowercase()
            val favorite = context.getString(R.string.category_favorite).lowercase()

            when (lowerName) {
                shows -> Icons.Rounded.Movie
                music -> Icons.Rounded.MusicNote
                learning -> Icons.Rounded.Lightbulb
                explore -> Icons.Rounded.Explore
                favorite -> Icons.Rounded.Star
                else -> Icons.Rounded.Folder
            }
        }
    }
}
