package com.asy.kids_friendly_video_player

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun KidsTopBar(
    categories: List<VideoCategory>,
    selectedCategory: VideoCategory?,
    onCategorySelected: (VideoCategory?) -> Unit,
    onSettingsClicked: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val otherCategoryName = stringResource(R.string.category_other)
    val otherCategory = categories.find { it.name.equals(otherCategoryName, ignoreCase = true) }
    val filteredCategories = categories.filter { !it.name.equals(otherCategoryName, ignoreCase = true) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = if (isLandscape) 8.dp else 16.dp, 
                bottom = if (isLandscape) 12.dp else 24.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 16.dp)
        ) {
            // 1. All
            item {
                CategoryChip(
                    text = stringResource(R.string.category_all),
                    icon = Icons.Rounded.WbSunny,
                    isSelected = selectedCategory == null,
                    onClick = { onCategorySelected(null) }
                )
            }

            // 2. Other (immediately after All)
            if (otherCategory != null) {
                item {
                    CategoryChip(
                        text = otherCategory.name,
                        icon = getCategoryIcon(otherCategory.name, context),
                        isSelected = selectedCategory == otherCategory,
                        onClick = { onCategorySelected(otherCategory) }
                    )
                }
            }

            // 3. Main categories
            items(filteredCategories) { category ->
                CategoryChip(
                    text = category.name,
                    icon = getCategoryIcon(category.name, context),
                    isSelected = selectedCategory == category,
                    onClick = { onCategorySelected(category) }
                )
            }
            
            // 4. Settings (last)
            item {
                IconButton(
                    onClick = onSettingsClicked,
                    modifier = Modifier
                        .size(if (isLandscape) 40.dp else 48.dp)
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f), CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.content_desc_settings),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(if (isLandscape) 20.dp else 24.dp)
                    )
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
    onClick: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    
    Surface(
        modifier = Modifier.clickable { onClick() },
        shape = RoundedCornerShape(if (isLandscape) 12.dp else 14.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (isLandscape) 16.dp else 20.dp, 
                vertical = if (isLandscape) 8.dp else 10.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(if (isLandscape) 22.dp else 26.dp),
                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(if (isLandscape) 8.dp else 10.dp))
            Text(
                text = text,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = if (isLandscape) 15.sp else 17.sp
            )
        }
    }
}

private fun getCategoryIcon(name: String, context: android.content.Context): ImageVector {
    val shows = context.getString(R.string.category_shows).lowercase()
    val music = context.getString(R.string.category_music).lowercase()
    val learning = context.getString(R.string.category_learning).lowercase()
    val explore = context.getString(R.string.category_explore).lowercase()
    val other = context.getString(R.string.category_other).lowercase()
    val favorite = context.getString(R.string.category_favorite).lowercase()

    return when (name.lowercase()) {
        shows -> Icons.Rounded.Movie
        music -> Icons.Rounded.MusicNote
        learning -> Icons.Rounded.Lightbulb
        explore -> Icons.Rounded.Explore
        other -> Icons.Rounded.Folder
        favorite -> Icons.Rounded.Star
        else -> Icons.Rounded.Folder
    }
}
