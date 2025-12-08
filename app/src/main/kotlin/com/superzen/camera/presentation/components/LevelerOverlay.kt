package com.superzen.camera.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Leveler overlay (Visual Placeholder for now, can be wired to sensors)
 */
@Composable
fun LevelerOverlay(
    modifier: Modifier = Modifier,
    roll: Float = 0f, // Rotation around Z axis (tilting phone left/right)
    pitch: Float = 0f, // Tiliting phone forward/back
    color: Color = Color.Yellow
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val length = 100.dp.toPx()
        
        // Central Crosshair
        drawLine(
            color = Color.White.copy(alpha = 0.5f),
            start = Offset(cx - 20.dp.toPx(), cy),
            end = Offset(cx + 20.dp.toPx(), cy),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color.White.copy(alpha = 0.5f),
            start = Offset(cx, cy - 20.dp.toPx()),
            end = Offset(cx, cy + 20.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )

        // Moving Horizon Line (based on roll)
        // Convert roll to radians
        val rollRad = Math.toRadians(roll.toDouble())
        
        // Calculate line end points relative to center
        val startX = cx - length * cos(-rollRad).toFloat()
        val startY = cy - length * sin(-rollRad).toFloat()
        val endX = cx + length * cos(-rollRad).toFloat()
        val endY = cy + length * sin(-rollRad).toFloat()
        
        // Draw Horizon Line
        val isLevel = kotlin.math.abs(roll) < 1.0f
        val lineColor = if (isLevel) Color.Green else color
        
        drawLine(
            color = lineColor,
            start = Offset(startX, startY),
            end = Offset(endX, endY),
            strokeWidth = 2.dp.toPx()
        )
        
        // Pitch indicator (Bubble moving up/down?) - Keeping simple for now
    }
}
