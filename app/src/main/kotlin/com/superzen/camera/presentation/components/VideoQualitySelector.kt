package com.superzen.camera.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superzen.camera.domain.model.VideoQuality

@Composable
fun VideoQualitySelector(
    supportedQualities: List<VideoQuality>,
    selectedQuality: VideoQuality?,
    onQualitySelected: (VideoQuality) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    if (supportedQualities.isEmpty() || selectedQuality == null) return

    // Group by resolution logic or just list them all?
    // Let's list simplified: "4K 60", "4K 30", "1080p 60"...
    // Cycle through them on tap? Or show a list?
    // Cycle is cleaner for quick toggle.

    val label = formatQualityLabel(selectedQuality)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable {
                // Cycle to next quality
                val currentIndex = supportedQualities.indexOf(selectedQuality)
                val nextIndex = (currentIndex + 1) % supportedQualities.size
                onQualitySelected(supportedQualities[nextIndex])
            }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = accentColor,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

private fun formatQualityLabel(quality: VideoQuality): String {
    val res = when {
        quality.width >= 3840 -> "4K"
        quality.width >= 1920 -> "FHD"
        quality.width >= 1280 -> "HD"
        else -> "SD"
    }
    return "$res ${quality.fps}"
}
