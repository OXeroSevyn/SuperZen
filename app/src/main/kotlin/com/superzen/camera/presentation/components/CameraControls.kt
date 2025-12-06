package com.superzen.camera.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.superzen.camera.domain.model.FlashMode

/**
 * Simple shutter button
 */
@Composable
fun ShutterButton(
    onClick: () -> Unit,
    isRecording: Boolean = false,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    var isPressed by remember { mutableStateOf(false) }
    
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "shutter_scale"
    )
    
    Box(
        modifier = modifier
            .size(72.dp)
            .scale(scale)
            .clip(CircleShape)
            .clickable(
                onClick = {
                    isPressed = true
                    onClick()
                    isPressed = false
                },
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            )
            .background(
                color = if (isRecording) Color.Red else Color.White,
                shape = CircleShape
            )
            .border(
                width = 3.dp,
                color = Color.White.copy(alpha = 0.5f),
                shape = CircleShape
            )
    )
}

/**
 * Simple icon button
 */
@Composable
fun SimpleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    tint: Color = Color.White
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .background(
                color = if (isSelected) Color.White.copy(alpha = 0.3f) else Color.Transparent,
                shape = CircleShape
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(28.dp)
        )
    }
}

/**
 * Flash mode toggle button
 */
@Composable
fun FlashButton(
    flashMode: FlashMode,
    onFlashModeChanged: (FlashMode) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    val icon = when (flashMode) {
        FlashMode.OFF -> Icons.Default.FlashOff
        FlashMode.ON -> Icons.Default.FlashOn
        FlashMode.AUTO -> Icons.Default.FlashAuto
    }
    
    SimpleIconButton(
        icon = icon,
        contentDescription = "Flash: ${flashMode.name}",
        onClick = {
            val nextMode = when (flashMode) {
                FlashMode.OFF -> FlashMode.AUTO
                FlashMode.AUTO -> FlashMode.ON
                FlashMode.ON -> FlashMode.OFF
            }
            onFlashModeChanged(nextMode)
        },
        modifier = modifier,
        isSelected = flashMode != FlashMode.OFF,
        tint = if (flashMode != FlashMode.OFF) accentColor else Color.White
    )
}

/**
 * Settings button
 */
@Composable
fun SettingsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    SimpleIconButton(
        icon = Icons.Default.Settings,
        contentDescription = "Settings",
        onClick = onClick,
        modifier = modifier,
        tint = accentColor
    )
}

/**
 * Gallery button
 */
@Composable
fun GalleryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    SimpleIconButton(
        icon = Icons.Default.PhotoLibrary,
        contentDescription = "Gallery",
        onClick = onClick,
        modifier = modifier,
        tint = accentColor
    )
}

/**
 * Switch camera button
 */
@Composable
fun SwitchCameraButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    SimpleIconButton(
        icon = Icons.Default.Cameraswitch,
        contentDescription = "Switch Camera",
        onClick = onClick,
        modifier = modifier,
        tint = accentColor
    )
}

/**
 * Complete camera control bar
 */
@Composable
fun CameraControlBar(
    onShutterClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onSwitchCamera: () -> Unit,
    isRecording: Boolean = false,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        GalleryButton(
            onClick = onGalleryClick,
            accentColor = accentColor
        )
        
        ShutterButton(
            onClick = onShutterClick,
            isRecording = isRecording,
            accentColor = accentColor
        )
        
        SwitchCameraButton(
            onClick = onSwitchCamera,
            accentColor = accentColor
        )
    }
}
