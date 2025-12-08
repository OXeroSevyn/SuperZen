package com.superzen.camera.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/**
 * Generic Ruler/Tape style slider.
 * 
 * @param value Current value.
 * @param onValueChange Callback for value change.
 * @param range The range of valid values (e.g., 2f..10f).
 * @param stepsPerUnit Number of visual ticks per integer unit (e.g., 10 ticks between 1.0 and 2.0).
 * @param pixelsPerUnit Width in DP for one integer unit.
 * @param labelFormatter Function to format the label text.
 */
@Composable
fun RulerSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..100f,
    stepsPerUnit: Int = 10,
    pixelsPerUnit: Dp = 60.dp,
    accentColor: Color = Color.White,
    height: Dp = 60.dp,
    labelFormatter: (Float) -> String = { String.format(Locale.US, "%.1f", it) }
) {
    val density = LocalDensity.current
    
    val pixelsPerUnitPx = with(density) { pixelsPerUnit.toPx() }
    val step = 1f / stepsPerUnit
    val minVal = range.start
    val maxVal = range.endInclusive
    
    fun valToOffset(v: Float): Float {
        return (v - minVal) * pixelsPerUnitPx
    }
    
    fun offsetToVal(o: Float): Float {
        return (o / pixelsPerUnitPx) + minVal
    }
    
    val maxOffset = valToOffset(maxVal)
    
    // Internal state to track drag
    var rawOffset by remember(value) { mutableStateOf(valToOffset(value)) }
    
    // Drag logic
    val draggableState = rememberDraggableState { delta ->
        val newOffset = (rawOffset - delta).coerceIn(0f, maxOffset)
        rawOffset = newOffset
        onValueChange(offsetToVal(newOffset))
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Current Value Indicator
        Text(
            text = labelFormatter(value),
            color = Color.Yellow,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val currentHeight = size.height
                val midX = width / 2f
                
                // Draw Center Indicator
                drawLine(
                    color = accentColor,
                    start = Offset(midX, 10f),
                    end = Offset(midX, currentHeight - 10f),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                
                // Draw Ticks
                val viewStartPx = rawOffset - midX
                // val viewEndPx = rawOffset + midX
                
                // Calculate first visible tick index
                val firstTickIndex = ((viewStartPx / pixelsPerUnitPx) * stepsPerUnit).toInt().coerceAtLeast(0)
                
                var currentIndex = firstTickIndex
                
                // Safety: Limit max iterations to prevent accidental infinite loops
                var iterationCount = 0
                val maxIterations = 2000
                
                while (iterationCount < maxIterations) {
                    val tickValue = minVal + (currentIndex * step)
                    if (tickValue > maxVal + (step/2)) break
                    
                    val pixelPosStart = valToOffset(tickValue)
                    val screenX = midX + (pixelPosStart - rawOffset)
                    
                    // Optimization: Break if we are past the right edge
                    if (screenX > width + 50f) break 
                    
                    if (screenX >= -50f && !screenX.isNaN()) {
                        // Tick Style
                        val isMajor = (currentIndex % stepsPerUnit) == 0
                        val isSemiMajor = (currentIndex % (stepsPerUnit / 2)) == 0
                        
                        val tickH = when {
                            isMajor -> currentHeight * 0.5f
                            isSemiMajor -> currentHeight * 0.35f
                            else -> currentHeight * 0.2f
                        }
                        
                        val tickC = if (isMajor) Color.White else Color.White.copy(alpha = 0.5f)
                        val tickW = if (isMajor) 2.dp.toPx() else 1.dp.toPx()
                        
                        val yStart = (currentHeight - tickH) / 2f
                        val yEnd = yStart + tickH
                        
                        drawLine(
                            color = tickC,
                            start = Offset(screenX, yStart),
                            end = Offset(screenX, yEnd),
                            strokeWidth = tickW,
                            cap = StrokeCap.Round
                        )
                    }
                    
                    currentIndex++
                    iterationCount++
                }
            }
        }
    }
}
