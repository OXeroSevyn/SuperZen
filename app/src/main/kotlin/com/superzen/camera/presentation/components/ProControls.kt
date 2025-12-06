package com.superzen.camera.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superzen.camera.domain.model.ProSettings

/**
 * Simple pro controls panel
 */
@Composable
fun ProControlsPanel(
    isVisible: Boolean,
    currentSettings: ProSettings,
    isoRange: IntRange?,
    shutterSpeedRange: LongRange?,
    onSettingsChanged: (ProSettings) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        ),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(
                    color = Color.Black.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pro Controls",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White
                    )
                }
            }
            
            // ISO Control
            if (isoRange != null) {
                IsoControl(
                    currentIso = currentSettings.iso,
                    isoRange = isoRange,
                    onIsoChanged = { iso ->
                        onSettingsChanged(currentSettings.copy(iso = iso))
                    },
                    accentColor = accentColor
                )
            }
            
            // Shutter Speed Control
            if (shutterSpeedRange != null) {
                ShutterSpeedControl(
                    currentShutterSpeed = currentSettings.shutterSpeed,
                    shutterSpeedRange = shutterSpeedRange,
                    onShutterSpeedChanged = { speed ->
                        onSettingsChanged(currentSettings.copy(shutterSpeed = speed))
                    },
                    accentColor = accentColor
                )
            }
            
            // Focus Distance Control
            FocusControl(
                currentFocusDistance = currentSettings.focusDistance,
                onFocusDistanceChanged = { distance ->
                    onSettingsChanged(currentSettings.copy(focusDistance = distance))
                },
                accentColor = accentColor
            )
            
            // Reset to Auto button
            TextButton(
                onClick = {
                    onSettingsChanged(
                        ProSettings(
                            iso = null,
                            shutterSpeed = null,
                            focusDistance = null,
                            whiteBalanceTemp = null,
                            whiteBalanceTint = null
                        )
                    )
                },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "Reset to Auto",
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun IsoControl(
    currentIso: Int?,
    isoRange: IntRange,
    onIsoChanged: (Int?) -> Unit,
    accentColor: Color
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ISO",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f)
            )
            Text(
                text = currentIso?.toString() ?: "Auto",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
        
        Slider(
            value = currentIso?.toFloat() ?: isoRange.first.toFloat(),
            onValueChange = { value -> onIsoChanged(value.toInt()) },
            valueRange = isoRange.first.toFloat()..isoRange.last.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor.copy(alpha = 0.7f),
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            )
        )
    }
}

@Composable
private fun ShutterSpeedControl(
    currentShutterSpeed: Long?,
    shutterSpeedRange: LongRange,
    onShutterSpeedChanged: (Long?) -> Unit,
    accentColor: Color
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Shutter Speed",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f)
            )
            Text(
                text = currentShutterSpeed?.let { formatShutterSpeed(it) } ?: "Auto",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
        
        Slider(
            value = currentShutterSpeed?.toFloat() ?: shutterSpeedRange.first.toFloat(),
            onValueChange = { value -> onShutterSpeedChanged(value.toLong()) },
            valueRange = shutterSpeedRange.first.toFloat()..shutterSpeedRange.last.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor.copy(alpha = 0.7f),
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            )
        )
    }
}

@Composable
private fun FocusControl(
    currentFocusDistance: Float?,
    onFocusDistanceChanged: (Float?) -> Unit,
    accentColor: Color
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Focus",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.9f)
            )
            Text(
                text = currentFocusDistance?.let { String.format("%.2f", it) } ?: "Auto",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
        
        Slider(
            value = currentFocusDistance ?: 0f,
            onValueChange = { value -> onFocusDistanceChanged(value) },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor.copy(alpha = 0.7f),
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            )
        )
    }
}

/**
 * Format shutter speed from nanoseconds to readable format
 */
private fun formatShutterSpeed(nanoseconds: Long): String {
    val seconds = nanoseconds / 1_000_000_000.0
    return when {
        seconds >= 1.0 -> String.format("%.1fs", seconds)
        seconds >= 0.1 -> String.format("1/%.0f", 1.0 / seconds)
        else -> String.format("1/%.0f", 1.0 / seconds)
    }
}
