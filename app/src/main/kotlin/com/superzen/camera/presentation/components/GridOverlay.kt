package com.superzen.camera.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Renders a 3x3 grid overlay
 */
@Composable
fun GridOverlay(
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = 0.5f)
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        
        // Vertical lines
        val x1 = width / 3f
        val x2 = x1 * 2f
        
        drawLine(
            color = color,
            start = Offset(x1, 0f),
            end = Offset(x1, height),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = color,
            start = Offset(x2, 0f),
            end = Offset(x2, height),
            strokeWidth = 1.dp.toPx()
        )
        
        // Horizontal lines
        val y1 = height / 3f
        val y2 = y1 * 2f
        
        drawLine(
            color = color,
            start = Offset(0f, y1),
            end = Offset(width, y1),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = color,
            start = Offset(0f, y2),
            end = Offset(width, y2),
            strokeWidth = 1.dp.toPx()
        )
    }
}
