package com.example.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.domain.BlockTarget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatCountdown(remainingMillis: Long): String {
    val totalSeconds = (remainingMillis / 1000L).coerceAtLeast(0L)
    val days = totalSeconds / 86400L
    val hours = (totalSeconds % 86400L) / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (days > 0) {
        String.format(Locale.US, "%dd %02d:%02d:%02d", days, hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}

fun formatTimestamp(millis: Long): String {
    val formatter = SimpleDateFormat("MM/dd HH:mm:ss", Locale.getDefault())
    return formatter.format(Date(millis))
}

fun iconForTarget(target: BlockTarget): ImageVector {
    return when (target) {
        BlockTarget.YOUTUBE_SHORTS -> Icons.Rounded.PlayCircle
        BlockTarget.INSTAGRAM_REELS -> Icons.Rounded.Movie
        BlockTarget.INSTAGRAM_STORIES -> Icons.Rounded.ViewCarousel
        BlockTarget.INSTAGRAM_PHOTOS -> Icons.Rounded.PhotoLibrary
        BlockTarget.X_TIMELINE -> Icons.Rounded.DynamicFeed
        BlockTarget.GOOGLE_DISCOVER -> Icons.Rounded.AutoAwesomeMosaic
    }
}
