package com.superzen.camera.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.superzen.camera.domain.model.CameraCapabilities
import com.superzen.camera.domain.model.CameraLens

/**
 * Debug overlay showing camera information
 */
@Composable
fun CameraDebugOverlay(
    currentLens: CameraLens?,
    capabilities: CameraCapabilities?,
    zoomLevel: Float,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(16.dp)
            .width(280.dp)
            .background(
                color = Color.Black.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "📊 Camera Debug",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            fontFamily = FontFamily.Monospace
        )

        currentLens?.let { lens ->
            DebugRow("Lens", lens.displayName)
            DebugRow("Focal", "${lens.focalLength ?: "N/A"}mm")
            DebugRow("Physical", if (lens.isPhysicalLens) "Yes" else "No")
            DebugRow("Zoom", String.format("%.2fx", zoomLevel))
        }

        capabilities?.let { caps ->
            caps.supportedIsoRange?.let { range ->
                DebugRow("ISO Range", "${range.first}-${range.last}")
            }
            DebugRow("Manual", if (caps.supportsManualControl) "Yes" else "No")
            DebugRow("RAW", if (caps.supportsRaw) "Yes" else "No")
            DebugRow("HDR10+", if (caps.supportsHdr10Plus) "Yes" else "No")
        }
    }
}

@Composable
private fun DebugRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label:",
            fontSize = 10.sp,
            color = Color.White.copy(alpha = 0.6f),
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = value,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.9f),
            fontFamily = FontFamily.Monospace
        )
    }
}

/**
 * Minimal recording indicator
 */
@Composable
fun RecordingIndicator(
    isRecording: Boolean,
    duration: String = "00:00",
    modifier: Modifier = Modifier
) {
    if (isRecording) {
        Row(
            modifier = modifier
                .padding(16.dp)
                .background(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Red recording dot
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(Color.Red, shape = CircleShape)
            )

            Text(
                text = duration,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

/**
 * Overlay for detected barcodes
 */
@Composable
fun BarcodeOverlay(
    barcodes: List<com.google.mlkit.vision.barcode.common.Barcode>,
    modifier: Modifier = Modifier
) {
    if (barcodes.isNotEmpty()) {
        val barcode = barcodes.firstOrNull()
        barcode?.rawValue?.let { value ->
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(bottom = 200.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .background(
                            color = Color.Black.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "🔗 Detected",
                        fontSize = 12.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = value.take(50) + if (value.length > 50) "..." else "",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/**
 * Overlay for RGB Histogram in Pro Mode
 */
@Composable
fun HistogramOverlay(
    histogramData: Triple<FloatArray, FloatArray, FloatArray>?,
    modifier: Modifier = Modifier
) {
    if (histogramData == null) return

    val (red, green, blue) = histogramData
    
    Box(
        modifier = modifier
            .width(140.dp)
            .height(90.dp)
            .padding(8.dp)
            .background(
                color = Color.Black.copy(alpha = 0.6f),
                shape = RoundedCornerShape(8.dp)
            )
    ) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val w = size.width
            val h = size.height
            val step = w / 256f

            // Draw Red
            val redPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h)
                for (i in red.indices) {
                    val value = (red[i] * 20).coerceAtMost(1f)
                    lineTo(i * step, h - (value * h))
                }
                lineTo(w, h)
            }
            drawPath(redPath, Color.Red.copy(alpha = 0.6f))
            
            // Draw Green
            val greenPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h)
                for (i in green.indices) {
                    val value = (green[i] * 20).coerceAtMost(1f)
                    lineTo(i * step, h - (value * h))
                }
                lineTo(w, h)
            }
            drawPath(greenPath, Color.Green.copy(alpha = 0.6f))

            // Draw Blue
            val bluePath = androidx.compose.ui.graphics.Path().apply {
                moveTo(0f, h)
                for (i in blue.indices) {
                    val value = (blue[i] * 20).coerceAtMost(1f)
                    lineTo(i * step, h - (value * h))
                }
                lineTo(w, h)
            }
            drawPath(bluePath, Color.Blue.copy(alpha = 0.6f))
            
            drawLine(
                Color.White.copy(alpha = 0.3f),
                start = androidx.compose.ui.geometry.Offset(0f, h),
                end = androidx.compose.ui.geometry.Offset(w, h)
            )
        }
    }
}
