package com.superzen.camera.presentation.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Liquid Glass overlay component with semi-transparent background and blur effect
 * 
 * @param modifier Modifier to be applied to the container
 * @param cornerRadius Corner radius for the glass overlay
 * @param blurRadius Blur radius (only works on Android 12+)
 * @param backgroundColor Semi-transparent background color
 * @param borderColor Border color for the glass effect
 * @param borderWidth Border width
 * @param content Content to be displayed inside the glass overlay
 */
@Composable
fun GlassOverlay(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    blurRadius: Dp = 16.dp,
    backgroundColor: Color = Color(0x40000000), // Semi-transparent black
    borderColor: Color = Color(0x30FFFFFF),     // Semi-transparent white
    borderWidth: Dp = 1.dp,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    
    Box(modifier = modifier) {
        // 1. Background Layer (Blurred)
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.blur(blurRadius)
                    } else {
                        Modifier
                    }
                )
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            backgroundColor.copy(alpha = backgroundColor.alpha * 1.2f),
                            backgroundColor
                        )
                    ),
                    shape = shape
                )
        )

        // 2. Border Layer (Unblurred)
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                     width = borderWidth,
                     brush = Brush.verticalGradient(
                         colors = listOf(
                             borderColor,
                             borderColor.copy(alpha = borderColor.alpha * 0.5f)
                         )
                     ),
                     shape = shape
                )
                .clip(shape)
        )

        // 3. Content Layer (Unblurred)
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * Glass card with elevation-like shadow effect
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    GlassOverlay(
        modifier = modifier,
        cornerRadius = cornerRadius,
        backgroundColor = Color(0x50000000),
        borderColor = Color(0x40FFFFFF),
        borderWidth = 1.5.dp,
        content = content
    )
}

/**
 * Glass button with subtle highlight
 */
@Composable
fun GlassButton(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 12.dp,
    isSelected: Boolean = false,
    accentColor: Color = Color(0xFFFFD700),
    content: @Composable () -> Unit
) {
    val backgroundColor = if (isSelected) {
        Color(0x60FFFFFF) // Brighter when selected
    } else {
        Color(0x30FFFFFF) // Dim when not selected
    }
    
    val borderColor = if (isSelected) {
        accentColor.copy(alpha = 0.8f)
    } else {
        Color(0x20FFFFFF)
    }
    
    val modifierWithClick = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    
    GlassOverlay(
        modifier = modifierWithClick,
        cornerRadius = cornerRadius,
        backgroundColor = backgroundColor,
        borderColor = borderColor,
        borderWidth = if (isSelected) 2.dp else 1.dp,
        blurRadius = 12.dp,
        content = content
    )
}
