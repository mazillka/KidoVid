package com.example.kids_friendly_video_player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kids_friendly_video_player.ui.theme.*

@Composable
fun KidsTopBar(
    categories: List<VideoCategory>,
    selectedCategory: VideoCategory?,
    onCategorySelected: (VideoCategory?) -> Unit,
    onSettingsClicked: () -> Unit
) {
    val otherCategory = categories.find { it.name.equals("Other", ignoreCase = true) }
    val filteredCategories = categories.filter { !it.name.equals("Other", ignoreCase = true) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 16.dp)
        ) {
            // 1. All
            item {
                CategoryChip(
                    text = "All",
                    icon = Icons.Rounded.Looks, // Rainbow-like icon
                    isSelected = selectedCategory == null,
                    onClick = { onCategorySelected(null) }
                )
            }

            // 2. Other (immediately after All)
            if (otherCategory != null) {
                item {
                    CategoryChip(
                        text = otherCategory.name,
                        icon = getCategoryIcon(otherCategory.name),
                        isSelected = selectedCategory == otherCategory,
                        onClick = { onCategorySelected(otherCategory) }
                    )
                }
            }

            // 3. Main categories
            items(filteredCategories) { category ->
                CategoryChip(
                    text = category.name,
                    icon = getCategoryIcon(category.name),
                    isSelected = selectedCategory == category,
                    onClick = { onCategorySelected(category) }
                )
            }
            
            // 4. Settings (last)
            item {
                IconButton(
                    onClick = onSettingsClicked,
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.White.copy(alpha = 0.1f), CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = Color.White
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
    Surface(
        modifier = Modifier.clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) Color.White else Color(0xFF1E215C) // Deep blue background
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = if (isSelected) Color.Black else Color.White
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                color = if (isSelected) Color.Black else Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        }
    }
}

private fun getCategoryIcon(name: String): ImageVector {
    return when (name.lowercase()) {
        "shows" -> Icons.Rounded.Movie
        "music" -> Icons.Rounded.MusicNote
        "learning" -> Icons.Rounded.Lightbulb
        "explore" -> Icons.Rounded.Explore
        "other" -> Icons.Rounded.Folder
        else -> Icons.Rounded.Category
    }
}
