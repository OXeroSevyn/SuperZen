package com.superzen.camera.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superzen.camera.domain.model.CameraLens

/**
 * Simple lens switcher
 */
@Composable
fun LensSwitcher(
    lenses: List<CameraLens>,
    selectedLens: CameraLens?,
    onLensSelected: (CameraLens) -> Unit,
    onZoomDataToggle: ((Boolean) -> Unit)? = null, // Optional callback for zoom slider toggle
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    // Filter to show only lenses <= 2x
    val visibleLenses = lenses.filter { it.zoomFactor <= 2.0f }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        visibleLenses.forEach { lens ->
            LensButton(
                lens = lens,
                isSelected = lens.id == selectedLens?.id,
                onClick = { onLensSelected(lens) },
                onLongClick = if (lens.zoomFactor == 2.0f) { { onZoomDataToggle?.invoke(true) } } else null,
                accentColor = accentColor
            )
        }
    }
}

/**
 * Individual lens button with optional long click
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LensButton(
    lens: CameraLens,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    accentColor: Color
) {
    val buttonSize by animateDpAsState(
        targetValue = if (isSelected) 56.dp else 48.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "lens_button_size"
    )
    
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                interactionSource = remember { MutableInteractionSource() },
                indication = null // Custom ripple if needed, null for now to match style
            )
            .background(
                color = if (isSelected) Color.White.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.1f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = lens.displayName,
            fontSize = if (isSelected) 16.sp else 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f)
        )
    }
}
