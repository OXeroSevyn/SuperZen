package com.superzen.camera.domain.repository

import android.net.Uri
import com.superzen.camera.domain.model.*
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for camera operations
 */
interface ICameraRepository {
    /**
     * Get available camera lenses
     */
    suspend fun getAvailableLenses(): List<CameraLens>

    /**
     * Get capabilities for a specific lens
     */
    suspend fun getLensCapabilities(lensId: String): CameraCapabilities?

    /**
     * Switch to a different camera lens
     */
    suspend fun switchLens(lens: CameraLens): Result<Unit>

    /**
     * Set camera mode
     */
    suspend fun setCameraMode(mode: CameraMode): Result<Unit>

    /**
     * Set flash mode
     */
    suspend fun setFlashMode(mode: FlashMode): Result<Unit>

    /**
     * Capture a photo
     */
    suspend fun capturePhoto(): Result<Uri>

    /**
     * Start video recording
     */
    suspend fun startVideoRecording(quality: VideoQuality): Result<Unit>

    /**
     * Stop video recording
     */
    suspend fun stopVideoRecording(): Result<Uri>

    /**
     * Set pro mode settings (ISO, shutter speed, etc.)
     */
    suspend fun setProSettings(settings: ProSettings): Result<Unit>

    /**
     * Observe current zoom level
     */
    fun observeZoomLevel(): Flow<Float>

    /**
     * Set zoom level
     */
    suspend fun setZoomLevel(zoom: Float): Result<Unit>
    /**
     * Bind camera to lifecycle and surface
     */
    suspend fun bindCamera(
        lifecycleOwner: androidx.lifecycle.LifecycleOwner,
        surfaceProvider: androidx.camera.core.Preview.SurfaceProvider
    ): Result<Unit>

    /**
     * Set image analyzer for scanning
     */
    fun setImageAnalyzer(analyzer: androidx.camera.core.ImageAnalysis.Analyzer)

    /**
     * Switch between front and back camera
     */
    suspend fun switchCameraFacing(): Result<Unit>
}
