package com.superzen.camera.presentation.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * General Settings Panel (Quick Menu)
 */
@Composable
fun GeneralSettingsPanel(
    isVisible: Boolean,
    isGridEnabled: Boolean,
    onGridChanged: (Boolean) -> Unit,
    isLevelerEnabled: Boolean,
    onLevelerChanged: (Boolean) -> Unit,
    isQrScanEnabled: Boolean,
    onQrScanChanged: (Boolean) -> Unit,
    isHistogramEnabled: Boolean,
    onHistogramChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = Color.Black.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
                )
                .padding(24.dp)
                .statusBarsPadding(), // Ensure it respects notch/status bar area
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Settings",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            // Grid Items
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SettingsToggleRow(
                    label = "Grid Lines",
                    icon = Icons.Default.GridOn,
                    isChecked = isGridEnabled,
                    onCheckedChange = onGridChanged,
                    accentColor = accentColor
                )
                
                SettingsToggleRow(
                    label = "Leveler",
                    icon = Icons.Default.ScreenRotation, // Or better icon
                    isChecked = isLevelerEnabled,
                    onCheckedChange = onLevelerChanged,
                    accentColor = accentColor
                )
                
                SettingsToggleRow(
                    label = "QR Scanner",
                    icon = Icons.Default.QrCodeScanner,
                    isChecked = isQrScanEnabled,
                    onCheckedChange = onQrScanChanged,
                    accentColor = accentColor
                )
                
                SettingsToggleRow(
                    label = "Histogram",
                    icon = Icons.Default.BarChart,
                    isChecked = isHistogramEnabled,
                    onCheckedChange = onHistogramChanged,
                    accentColor = accentColor
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Close Button
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.1f))
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Close",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    icon: ImageVector,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!isChecked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }
        
        Switch(
            checked = isChecked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = Color.Gray,
                uncheckedTrackColor = Color.White.copy(alpha = 0.2f)
            )
        )
    }
}
