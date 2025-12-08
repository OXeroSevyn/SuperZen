package com.superzen.camera.presentation.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superzen.camera.domain.model.ProSettings
import java.util.Locale
import kotlin.math.ln
import kotlin.math.exp

private enum class ActiveParameter {
    ISO, SHUTTER, FOCUS, WB, APERTURE
}

/**
 * Enhanced pro controls panel matching the new Ruler/Tape design
 * Supports ISO (50-6400), Shutter (1/4000-30s), WB (2000K-8000K), Focus, Aperture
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
    if (!isVisible) return

    var activeParameter by remember { mutableStateOf(ActiveParameter.ISO) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.85f)) // Slightly darker for contrast
            .padding(vertical = 16.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        
        // --- Top: Value Readout and Slider ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            
            // 1. Auto Toggle & Slider Row
            Row(
                modifier = Modifier.fillMaxWidth().height(90.dp), // Slightly compact
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // Auto Toggle Button
                val isAuto = when (activeParameter) {
                    ActiveParameter.ISO -> currentSettings.iso == null
                    ActiveParameter.SHUTTER -> currentSettings.shutterSpeed == null
                    ActiveParameter.FOCUS -> currentSettings.focusDistance == null
                    ActiveParameter.WB -> currentSettings.whiteBalanceTemp == null
                    ActiveParameter.APERTURE -> currentSettings.aperture == null
                }
                
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (isAuto) accentColor else Color.White.copy(alpha = 0.2f))
                        .clickable {
                            // Toggle Auto implies setting value to null
                            val newSettings = when (activeParameter) {
                                ActiveParameter.ISO -> currentSettings.copy(iso = null)
                                ActiveParameter.SHUTTER -> currentSettings.copy(shutterSpeed = null)
                                ActiveParameter.FOCUS -> currentSettings.copy(focusDistance = null)
                                ActiveParameter.WB -> currentSettings.copy(whiteBalanceTemp = null, whiteBalanceTint = null)
                                ActiveParameter.APERTURE -> currentSettings.copy(aperture = null)
                            }
                            onSettingsChanged(newSettings)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "A",
                        color = if (isAuto) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                
                Spacer(modifier = Modifier.width(16.dp))
                
                // Ruler Slider
                Box(modifier = Modifier.weight(1f)) {
                    when (activeParameter) {
                        ActiveParameter.ISO -> {
                            // ISO 50 - 6400 (Logarithmic feel usually, but linear step is fine for now)
                            val minIso = 50
                            val maxIso = 6400
                            
                            // Map ISO to "steps of 50" 
                            val minVal = minIso / 50f // 1.0
                            val maxVal = maxIso / 50f // 128.0
                            val currentIso = currentSettings.iso ?: minIso
                            val currentVal = currentIso / 50f
                            
                            RulerSlider(
                                value = currentVal,
                                onValueChange = { 
                                    val newIso = (it * 50).toInt().coerceIn(minIso, maxIso)
                                    onSettingsChanged(currentSettings.copy(iso = newIso)) 
                                },
                                range = minVal..maxVal,
                                stepsPerUnit = 1, 
                                pixelsPerUnit = 15.dp, // Compact ticks
                                labelFormatter = { 
                                    val iso = (it * 50).toInt()
                                    if (iso % 100 == 0 || iso == 50) "$iso" else "" // Show labels for 100s, 50
                                },
                                accentColor = accentColor
                            )
                        }
                        ActiveParameter.SHUTTER -> {
                            // Shutter: 1/4000s (250us) to 30s
                            // Range: 250,000 ns to 30,000,000,000 ns
                            val minNanos = 250_000L // 1/4000
                            val maxNanos = 30_000_000_000L // 30s
                            
                            val minLog = ln(minNanos.toDouble())
                            val maxLog = ln(maxNanos.toDouble())
                            
                            val currentNanos = (currentSettings.shutterSpeed ?: 16_666_666L).coerceIn(minNanos, maxNanos)
                            val currentLog = ln(currentNanos.toDouble())
                            
                            val rawSliderVal = ((currentLog - minLog) / (maxLog - minLog) * 100).toFloat()
                            val sliderVal = rawSliderVal.coerceIn(0f, 100f)

                            if (!sliderVal.isNaN()) {
                                RulerSlider(
                                    value = sliderVal,
                                    onValueChange = { sliderPos ->
                                        if (!sliderPos.isNaN()) {
                                            val pct = sliderPos / 100f
                                            val targetLog = minLog + pct * (maxLog - minLog)
                                            val targetNanos = exp(targetLog).toLong()
                                            onSettingsChanged(currentSettings.copy(shutterSpeed = targetNanos))
                                        }
                                    },
                                    range = 0f..100f,
                                    stepsPerUnit = 2,
                                    pixelsPerUnit = 12.dp,
                                    labelFormatter = { sliderPos ->
                                        if (sliderPos.isNaN()) "--" else {
                                            val pct = sliderPos / 100f
                                            val targetLog = minLog + pct * (maxLog - minLog)
                                            val targetNanos = exp(targetLog).toLong()
                                            formatShutterSpeed(targetNanos)
                                        }
                                    },
                                    accentColor = accentColor
                                )
                            }
                        }
                        ActiveParameter.FOCUS -> {
                           // Focus usually 0.0 (Inf) to 1.0 (Macro) or vice versa in Camera2
                           // LENS_FOCUS_DISTANCE: 0.0 is infinity. Low non-zero is far. High is near.
                           // Let's assume range 0f..10f for standard mobile macro.
                           val current = currentSettings.focusDistance ?: 0f // Default to infinity (0)
                           
                           RulerSlider(
                                value = current,
                                onValueChange = { onSettingsChanged(currentSettings.copy(focusDistance = it)) },
                                range = 0f..10.0f, // 0=Inf, 10=Macro
                                stepsPerUnit = 2, 
                                pixelsPerUnit = 40.dp,
                                labelFormatter = { 
                                    if (it < 0.1f) "Inf" else String.format("%.1f", it)
                                },
                                accentColor = accentColor
                            )
                        }
                        ActiveParameter.WB -> {
                             // Range: 2000K to 8000K
                             val minK = 2000f
                             val maxK = 8000f
                             
                             val currentK = currentSettings.whiteBalanceTemp?.toFloat() ?: 5000f
                             
                             // Map: 2000 -> 20.0, 8000 -> 80.0
                             val minVal = 20f
                             val maxVal = 80f
                             val currentVal = currentK / 100f
                             
                             RulerSlider(
                                value = currentVal,
                                onValueChange = { 
                                    val newK = (it * 100).toInt().coerceIn(2000, 8000)
                                    onSettingsChanged(currentSettings.copy(whiteBalanceTemp = newK))
                                },
                                range = minVal..maxVal,
                                stepsPerUnit = 1, // 100K steps
                                pixelsPerUnit = 20.dp,
                                labelFormatter = { "${(it * 100).toInt()}K" },
                                accentColor = accentColor
                             )
                        }
                        ActiveParameter.APERTURE -> {
                            // If hardware supports only fixed, this might be just one value or handled upstream.
                            // If variable aperture (e.g. f/1.5, f/2.4), we should snap to them.
                            // For this UI, let's assume we slide through indices or values.
                            // Since we don't have the list locally here easily without passing it, 
                            // we'll assume a generic slider f/1.4 to f/16 and clamping happens or user sees available.
                            // Ideally, we pass available apertures list.
                            
                            // Placeholder generic range
                            val current = currentSettings.aperture ?: 1.8f
                            
                             RulerSlider(
                                value = current,
                                onValueChange = { onSettingsChanged(currentSettings.copy(aperture = it)) },
                                range = 1.0f..16.0f,
                                stepsPerUnit = 2,
                                pixelsPerUnit = 40.dp,
                                labelFormatter = { "f/${String.format("%.1f", it)}" },
                                accentColor = accentColor
                             )
                        }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))

        // --- Bottom: Selector Buttons ---
        Row(
            modifier = Modifier.fillMaxWidth().height(60.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ParameterButton(label = "ISO", isSelected = activeParameter == ActiveParameter.ISO) { activeParameter = ActiveParameter.ISO }
            ParameterButton(label = "S", isSelected = activeParameter == ActiveParameter.SHUTTER) { activeParameter = ActiveParameter.SHUTTER }
            ParameterButton(label = "WB", isSelected = activeParameter == ActiveParameter.WB) { activeParameter = ActiveParameter.WB }
            ParameterButton(label = "Focus", icon = Icons.Default.CenterFocusStrong, isSelected = activeParameter == ActiveParameter.FOCUS) { activeParameter = ActiveParameter.FOCUS }
            ParameterButton(label = "f/", icon = Icons.Default.Camera, isSelected = activeParameter == ActiveParameter.APERTURE) { activeParameter = ActiveParameter.APERTURE }
        }
    }
}

@Composable
private fun ParameterButton(
    label: String,
    icon: ImageVector? = null,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp) // Compact
            .clip(CircleShape)
            .background(if (isSelected) Color.White else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) Color.Black else Color.White
            )
        } else {
            Text(
                text = label,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = if (isSelected) Color.Black else Color.White
            )
        }
    }
}

private fun formatShutterSpeed(nanoseconds: Long): String {
    val seconds = nanoseconds / 1_000_000_000.0
    return when {
        seconds >= 1.0 -> String.format("%.0fs", seconds) // 1s, 2s, 30s
        seconds >= 0.1 -> String.format("1/%.0f", 1.0 / seconds) // 1/2, 1/4
        else -> String.format("1/%.0f", 1.0 / seconds) // 1/60, 1/4000
    }
}
