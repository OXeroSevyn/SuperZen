package com.superzen.camera.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.util.Locale

/**
 * Custom Ruler/Tape style slider for precision zoom control.
 * Wraps the generic RulerSlider.
 */
@Composable
fun ZoomSlider(
    currentZoom: Float,
    onZoomChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
    minZoom: Float = 2f,
    maxZoom: Float = 10f,
    accentColor: Color = Color.White
) {
    RulerSlider(
        value = currentZoom.coerceIn(minZoom, maxZoom),
        onValueChange = onZoomChanged,
        range = minZoom..maxZoom,
        stepsPerUnit = 10, // 0.1 increments
        modifier = modifier
            .width(300.dp)
            .padding(vertical = 16.dp),
        accentColor = accentColor,
        labelFormatter = { "${String.format(Locale.US, "%.1f", it)}x" }
    )
}
