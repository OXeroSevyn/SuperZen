package com.superzen.camera.data.repository

import android.content.ContentValues
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.DynamicRangeProfiles
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.*
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.superzen.camera.domain.model.*
import com.superzen.camera.domain.repository.ICameraRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

private const val TAG = "CameraRepository"

/**
 * Implementation of ICameraRepository with CameraX + Camera2 Interop
 */
@Singleton
@OptIn(ExperimentalCamera2Interop::class)
class CameraRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : ICameraRepository {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: androidx.camera.core.Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null

    // State
    private val _zoomLevel = MutableStateFlow(1f)
    private var currentLens: CameraLens? = null
    private var currentMode: CameraMode = CameraMode.PHOTO
    private var currentFlashMode: FlashMode = FlashMode.OFF
    private var currentProSettings: ProSettings = ProSettings()

    override fun observeZoomLevel(): Flow<Float> = _zoomLevel.asStateFlow()

    /**
     * Get all available camera lenses by querying Camera2 API
     */
    override suspend fun getAvailableLenses(): List<CameraLens> {
        val lenses = mutableListOf<CameraLens>()

        try {
            val cameraIds = cameraManager.cameraIdList

            for (cameraId in cameraIds) {
                val characteristics = cameraManager.getCameraCharacteristics(cameraId)
                val lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
                    ?: CameraCharacteristics.LENS_FACING_BACK

                // Only process back cameras for now
                if (lensFacing != CameraCharacteristics.LENS_FACING_BACK) continue

                // Get physical camera IDs
                val physicalCameras = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    characteristics.physicalCameraIds.toList()
                } else {
                    emptyList()
                }

                Log.d(TAG, "Camera $cameraId has ${physicalCameras.size} physical cameras")

                if (physicalCameras.isEmpty()) {
                    // Logical camera only - create default lens
                    val focalLengths = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    lenses.add(
                        CameraLens(
                            id = cameraId,
                            displayName = "1x",
                            zoomFactor = 1f,
                            focalLength = focalLengths?.firstOrNull(),
                            isPhysicalLens = false,
                            lensFacing = lensFacing
                        )
                    )
                } else {
                    // Process physical cameras
                    for (physicalId in physicalCameras) {
                        try {
                            val physicalChars = cameraManager.getCameraCharacteristics(physicalId)
                            val focalLengths = physicalChars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                            val focalLength = focalLengths?.firstOrNull() ?: continue

                            // Determine zoom factor based on focal length
                            val (displayName, zoomFactor) = when {
                                focalLength < 24f -> "0.5x" to 0.5f  // Ultra-wide
                                focalLength < 50f -> "1x" to 1f      // Wide
                                focalLength < 100f -> "5x" to 5f     // Tele
                                else -> "10x" to 10f                  // Super Tele
                            }

                            lenses.add(
                                CameraLens(
                                    id = physicalId,
                                    displayName = displayName,
                                    zoomFactor = zoomFactor,
                                    focalLength = focalLength,
                                    isPhysicalLens = true,
                                    lensFacing = lensFacing
                                )
                            )

                            Log.d(TAG, "Found lens: $displayName (focal: ${focalLength}mm)")
                        } catch (e: Exception) {
                            Log.e(TAG, "Error processing physical camera $physicalId", e)
                        }
                    }
                }
            }

            // Fallback: ensure we have at least 0.5x, 1x based on zoom ratios
            if (lenses.isEmpty()) {
                lenses.add(
                    CameraLens(
                        id = "0",
                        displayName = "1x",
                        zoomFactor = 1f,
                        isPhysicalLens = false,
                        lensFacing = CameraCharacteristics.LENS_FACING_BACK
                    )
                )
            }

            // Sort by zoom factor
            return lenses.sortedBy { it.zoomFactor }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting available lenses", e)
            return listOf(
                CameraLens(
                    id = "0",
                    displayName = "1x",
                    zoomFactor = 1f,
                    isPhysicalLens = false,
                    lensFacing = CameraCharacteristics.LENS_FACING_BACK
                )
            )
        }
    }

    /**
     * Get capabilities for a specific lens
     */
    override suspend fun getLensCapabilities(lensId: String): CameraCapabilities? {
        return try {
            val characteristics = cameraManager.getCameraCharacteristics(lensId)

            // ISO range
            val isoRange = characteristics.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)

            // Exposure time range
            val exposureTimeRange = characteristics.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)

            // Focus distance range
            val minFocusDistance = characteristics.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
            val focusRange = if (minFocusDistance > 0f) 0f..minFocusDistance else null

            // Manual control capability
            val availableCapabilities = characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            val supportsManualControl = availableCapabilities?.contains(
                CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR
            ) == true

            // RAW capability
            val supportsRaw = availableCapabilities?.contains(
                CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW
            ) == true

            // HDR10+ support (Android 13+)
            val supportsHdr10Plus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val dynamicRangeProfiles = characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_DYNAMIC_RANGE_PROFILES)
                dynamicRangeProfiles?.supportedProfiles?.contains(DynamicRangeProfiles.HLG10) == true ||
                        dynamicRangeProfiles?.supportedProfiles?.contains(DynamicRangeProfiles.HDR10_PLUS) == true
            } else {
                false
            }

            // Supported video qualities
            val supportedQualities = getSupportedVideoQualities(lensId)

            CameraCapabilities(
                lensId = lensId,
                supportedIsoRange = isoRange?.let { IntRange(it.lower, it.upper) },
                supportedExposureTimeRange = exposureTimeRange?.let { LongRange(it.lower, it.upper) },
                supportedFocusRange = focusRange,
                supportsManualControl = supportsManualControl,
                supportsRaw = supportsRaw,
                supportsHdr10Plus = supportsHdr10Plus,
                supportedVideoQualities = supportedQualities
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error getting lens capabilities", e)
            null
        }
    }

    /**
     * Get supported video qualities for a camera
     */
    private fun getSupportedVideoQualities(cameraId: String): List<VideoQuality> {
        val qualities = mutableListOf<VideoQuality>()
        
        // Check common video profiles
        val profiles = listOf(
            Quality.UHD to "4K",
            Quality.FHD to "1080p",
            Quality.HD to "720p"
        )

        for ((quality, name) in profiles) {
            try {
                // For now, add standard qualities
                // We'll validate these when actually recording
                when (quality) {
                    Quality.UHD -> {
                        qualities.add(VideoQuality(3840, 2160, 24, VideoCodec.H265))
                        qualities.add(VideoQuality(3840, 2160, 30, VideoCodec.H265))
                        qualities.add(VideoQuality(3840, 2160, 60, VideoCodec.H265))
                    }
                    Quality.FHD -> {
                        qualities.add(VideoQuality(1920, 1080, 24, VideoCodec.H264))
                        qualities.add(VideoQuality(1920, 1080, 30, VideoCodec.H264))
                        qualities.add(VideoQuality(1920, 1080, 60, VideoCodec.H264))
                    }
                    Quality.HD -> {
                        qualities.add(VideoQuality(1280, 720, 24, VideoCodec.H264))
                        qualities.add(VideoQuality(1280, 720, 30, VideoCodec.H264))
                        qualities.add(VideoQuality(1280, 720, 60, VideoCodec.H264))
                    }
                    else -> {}
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error checking quality $name", e)
            }
        }

        return qualities
    }

    /**
     * Switch to a specific lens
     */
    override suspend fun switchLens(lens: CameraLens): Result<Unit> {
        return try {
            currentLens = lens
            _zoomLevel.value = lens.zoomFactor
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error switching lens", e)
            Result.failure(e)
        }
    }

    /**
     * Set camera mode
     */
    override suspend fun setCameraMode(mode: CameraMode): Result<Unit> {
        return try {
            currentMode = mode
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error setting camera mode", e)
            Result.failure(e)
        }
    }

    /**
     * Set flash mode
     */
    override suspend fun setFlashMode(mode: FlashMode): Result<Unit> {
        return try {
            currentFlashMode = mode
            imageCapture?.flashMode = when (mode) {
                FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
                FlashMode.ON -> ImageCapture.FLASH_MODE_ON
                FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error setting flash mode", e)
            Result.failure(e)
        }
    }

    /**
     * Capture a photo
     */
    override suspend fun capturePhoto(): Result<Uri> = suspendCancellableCoroutine { continuation ->
        val imageCapture = imageCapture ?: run {
            continuation.resume(Result.failure(IllegalStateException("ImageCapture not initialized")))
            return@suspendCancellableCoroutine
        }

        val name = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss-SSS", Locale.US)
            .format(System.currentTimeMillis())
        
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SuperZen")
        }

        val outputOptions = ImageCapture.OutputFileOptions
            .Builder(context.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            .build()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val uri = output.savedUri ?: Uri.EMPTY
                    Log.d(TAG, "Photo captured successfully: $uri")
                    continuation.resume(Result.success(uri))
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Photo capture failed", exception)
                    continuation.resume(Result.failure(exception))
                }
            }
        )
    }

    /**
     * Start video recording
     */
    override suspend fun startVideoRecording(quality: VideoQuality): Result<Unit> {
        return try {
            val videoCapture = videoCapture ?: return Result.failure(
                IllegalStateException("VideoCapture not initialized")
            )

            val name = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss-SSS", Locale.US)
                .format(System.currentTimeMillis())
            
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/SuperZen")
            }

            val mediaStoreOutput = MediaStoreOutputOptions.Builder(
                context.contentResolver,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            )
                .setContentValues(contentValues)
                .build()

            recording = videoCapture.output
                .prepareRecording(context, mediaStoreOutput)
                .start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> {
                            Log.d(TAG, "Video recording started")
                        }
                        is VideoRecordEvent.Finalize -> {
                            if (event.hasError()) {
                                Log.e(TAG, "Video recording error: ${event.cause}")
                            } else {
                                Log.d(TAG, "Video saved: ${event.outputResults.outputUri}")
                            }
                        }
                    }
                }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error starting video recording", e)
            Result.failure(e)
        }
    }

    /**
     * Stop video recording
     */
    override suspend fun stopVideoRecording(): Result<Uri> = suspendCancellableCoroutine { continuation ->
        val activeRecording = recording

        if (activeRecording == null) {
            continuation.resume(Result.failure(IllegalStateException("No active recording")))
            return@suspendCancellableCoroutine
        }

        // We need to wait for the finalize event
        // This is a simplified version - in production you'd want better event handling
        activeRecording.stop()
        recording = null

        // For now, return a placeholder - we'd need to refactor to properly handle the async event
        continuation.resume(Result.success(Uri.EMPTY))
    }

    /**
     * Set pro mode settings with Camera2 Interop
     */
    override suspend fun setProSettings(settings: ProSettings): Result<Unit> {
        return try {
            currentProSettings = settings
            Log.d(TAG, "Pro settings updated: $settings")
            // Settings will be applied when use cases are bound
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error setting pro settings", e)
            Result.failure(e)
        }
    }

    /**
     * Set zoom level
     */
    override suspend fun setZoomLevel(zoom: Float): Result<Unit> {
        return try {
            camera?.cameraControl?.setLinearZoom(zoom)
            _zoomLevel.value = zoom
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error setting zoom level", e)
            Result.failure(e)
        }
    }

    private var imageAnalysis: ImageAnalysis? = null
    private var currentAnalyzer: ImageAnalysis.Analyzer? = null

    override fun setImageAnalyzer(analyzer: ImageAnalysis.Analyzer) {
        currentAnalyzer = analyzer
        imageAnalysis?.setAnalyzer(ContextCompat.getMainExecutor(context), analyzer)
    }

    /**
     * Bind camera use cases with Camera2 Interop
     */
    override suspend fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider
    ): Result<Unit> {
        return try {
            val cameraProvider = getCameraProvider()

            // Unbind all previous use cases
            cameraProvider.unbindAll()

            // Select camera
            var cameraSelector = CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                .build()

            // Apply Night Mode extension if selected
            if (currentMode == CameraMode.NIGHT) {
                try {
                    val extensionsManager = getExtensionsManager(cameraProvider)
                    if (extensionsManager.isExtensionAvailable(cameraSelector, ExtensionMode.NIGHT)) {
                        cameraSelector = extensionsManager.getExtensionEnabledCameraSelector(
                            cameraSelector, ExtensionMode.NIGHT
                        )
                        Log.d(TAG, "Night mode extension enabled")
                    } else {
                        Log.w(TAG, "Night mode not available")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error enabling night mode", e)
                }
            }

            // Preview use case
            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(surfaceProvider)
                }

            // Image capture use case with Camera2 Interop for Pro controls
            val imageCaptureBuilder = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)

            // Apply Camera2 Interop for Pro mode
            if (currentMode == CameraMode.PRO) {
                val camera2Interop = Camera2Interop.Extender(imageCaptureBuilder)

                currentProSettings.iso?.let { iso ->
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_MODE,
                        CameraMetadata.CONTROL_AE_MODE_OFF
                    )
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.SENSOR_SENSITIVITY,
                        iso
                    )
                }

                currentProSettings.shutterSpeed?.let { speed ->
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.SENSOR_EXPOSURE_TIME,
                        speed
                    )
                }

                currentProSettings.focusDistance?.let { distance ->
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CameraMetadata.CONTROL_AF_MODE_OFF
                    )
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.LENS_FOCUS_DISTANCE,
                        distance
                    )
                }

                currentProSettings.whiteBalanceTemp?.let { temp ->
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AWB_MODE,
                        CameraMetadata.CONTROL_AWB_MODE_OFF
                    )
                }
            }

            imageCapture = imageCaptureBuilder.build()

            // Video capture use case
            val recorder = Recorder.Builder()
                .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
                .build()
            videoCapture = VideoCapture.withOutput(recorder)

            // Bind use cases
            val useCases = mutableListOf<UseCase>(preview)

            if (currentMode == CameraMode.VIDEO) {
                useCases.add(videoCapture!!)
            } else {
                imageCapture?.let { useCases.add(it) }
            }

            // Image Analysis for SCAN or PRO mode
            if (currentMode == CameraMode.SCAN || currentMode == CameraMode.PRO) {
                imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                
                currentAnalyzer?.let { 
                    imageAnalysis?.setAnalyzer(ContextCompat.getMainExecutor(context), it) 
                }
                
                useCases.add(imageAnalysis!!)
            } else {
                imageAnalysis = null
            }

            camera = cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                *useCases.toTypedArray()
            )

            Log.d(TAG, "Camera bound successfully in ${currentMode.name} mode")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error binding camera", e)
            Result.failure(e)
        }
    }

    /**
     * Get or initialize ProcessCameraProvider
     */
    private suspend fun getCameraProvider(): ProcessCameraProvider {
        if (cameraProvider != null) return cameraProvider!!

        return suspendCancellableCoroutine { continuation ->
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener({
                try {
                    val provider = cameraProviderFuture.get()
                    cameraProvider = provider
                    continuation.resume(provider)
                } catch (e: Exception) {
                    Log.e(TAG, "Error getting camera provider", e)
                    throw e
                }
            }, ContextCompat.getMainExecutor(context))
        }
    }

    private var extensionsManager: ExtensionsManager? = null

    /**
     * Get or initialize ExtensionsManager
     */
    private suspend fun getExtensionsManager(provider: ProcessCameraProvider): ExtensionsManager {
        if (extensionsManager != null) return extensionsManager!!

        return suspendCancellableCoroutine { continuation ->
            val extensionsManagerFuture = ExtensionsManager.getInstanceAsync(context, provider)
            extensionsManagerFuture.addListener({
                try {
                    val manager = extensionsManagerFuture.get()
                    extensionsManager = manager
                    continuation.resume(manager)
                } catch (e: Exception) {
                    Log.e(TAG, "Error getting extensions manager", e)
                    throw e
                }
            }, ContextCompat.getMainExecutor(context))
        }
    }
}
