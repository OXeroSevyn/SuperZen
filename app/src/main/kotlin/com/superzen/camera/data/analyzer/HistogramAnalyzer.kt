package com.superzen.camera.data.analyzer

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.nio.ByteBuffer

/**
 * ImageAnalysis.Analyzer for calculating real-time RGB histogram
 */
class HistogramAnalyzer(
    private val onHistogramCalculated: (FloatArray, FloatArray, FloatArray) -> Unit
) : ImageAnalysis.Analyzer {

    private val scope = CoroutineScope(Dispatchers.Default)
    private var lastAnalyzedTimestamp = 0L

    override fun analyze(image: ImageProxy) {
        val currentTimestamp = System.currentTimeMillis()
        // Throttle to ~15fps
        if (currentTimestamp - lastAnalyzedTimestamp < 66) {
            image.close()
            return
        }
        lastAnalyzedTimestamp = currentTimestamp

        val planes = image.planes
        // YUV_420_888 format
        // Y plane is index 0. We can approximate luminance histogram from Y plane.
        // For RGB histogram, we need to convert YUV to RGB which is expensive.
        // Let's stick to Luminance (Exposure) histogram for performance, or use a simplified RGB sampling.

        // If we really want RGB, we need to convert.
        // For Pro mode exposure feedback, Luminance is usually sufficient and faster.
        // But user asked for "RGB histogram".
        
        // Let's implement a fast YUV -> RGB sampling for histogram.
        
        scope.launch {
            try {
                // Calculate histograms
                val bins = 256
                val redHist = FloatArray(bins)
                val greenHist = FloatArray(bins)
                val blueHist = FloatArray(bins)

                val yBuffer = planes[0].buffer
                val uBuffer = planes[1].buffer
                val vBuffer = planes[2].buffer

                val yPixelStride = planes[0].pixelStride
                val yRowStride = planes[0].rowStride
                val uPixelStride = planes[1].pixelStride
                val uRowStride = planes[1].rowStride
                val vPixelStride = planes[2].pixelStride
                val vRowStride = planes[2].rowStride

                val width = image.width
                val height = image.height
                
                // Sample every 16th pixel for performance (downsample 4x4)
                val step = 4

                for (y in 0 until height step step) {
                    for (x in 0 until width step step) {
                        val yIndex = y * yRowStride + x * yPixelStride
                        val uIndex = (y / 2) * uRowStride + (x / 2) * uPixelStride
                        val vIndex = (y / 2) * vRowStride + (x / 2) * vPixelStride

                        // Safety check
                        if (yIndex >= yBuffer.limit() || uIndex >= uBuffer.limit() || vIndex >= vBuffer.limit()) continue

                        val Y = (yBuffer.get(yIndex).toInt() and 0xFF)
                        val U = (uBuffer.get(uIndex).toInt() and 0xFF) - 128
                        val V = (vBuffer.get(vIndex).toInt() and 0xFF) - 128

                        // YUV to RGB conversion (integer approximation)
                        var R = (Y + 1.370705 * V).toInt()
                        var G = (Y - 0.337633 * U - 0.698001 * V).toInt()
                        var B = (Y + 1.732446 * U).toInt()

                        R = R.coerceIn(0, 255)
                        G = G.coerceIn(0, 255)
                        B = B.coerceIn(0, 255)

                        redHist[R]++
                        greenHist[G]++
                        blueHist[B]++
                    }
                }

                // Normalize
                val totalPixels = (width / step) * (height / step)
                for (i in 0 until bins) {
                    redHist[i] /= totalPixels.toFloat()
                    greenHist[i] /= totalPixels.toFloat()
                    blueHist[i] /= totalPixels.toFloat()
                }

                onHistogramCalculated(redHist, greenHist, blueHist)
            } catch (e: Exception) {
                // Ignore
            } finally {
                image.close()
            }
        }
    }
}
