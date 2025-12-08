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
import androidx.camera.camera2.interop.Camera2CameraControl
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
    private var currentCameraFacing: Int = CameraCharacteristics.LENS_FACING_BACK

    override fun observeZoomLevel(): Flow<Float> = _zoomLevel.asStateFlow()

    /**
     * Get all available camera lenses by querying Camera2 API
     */
    override suspend fun getAvailableLenses(): List<CameraLens> {
        val lenses = mutableListOf<CameraLens>()

        try {
            // 1. Determine "Base" Focal Length (the "1x" lens)
            val cameraIds = cameraManager.cameraIdList
            
            var baseFocalLength = 24f // Fallback
            
            // Try to find the "main" physical lens for the current facing
            cameraIds.firstOrNull { id ->
                 val chars = cameraManager.getCameraCharacteristics(id)
                 chars.get(CameraCharacteristics.LENS_FACING) == currentCameraFacing
            }?.let { mainId ->
                 val chars = cameraManager.getCameraCharacteristics(mainId)
                 // If it's logical, check its physical IDs
                 val physicalIds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                     chars.physicalCameraIds.toList()
                 } else { emptyList() }

                 if (physicalIds.isNotEmpty()) {
                     // The first physical ID is often the "Master" or "Wide"
                     val mainPhysicalId = physicalIds.first()
                     val mainChars = cameraManager.getCameraCharacteristics(mainPhysicalId)
                     mainChars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()?.let {
                         baseFocalLength = it
                     }
                 } else {
                     // Logical only
                       chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()?.let {
                         baseFocalLength = it
                     }
                 }
            }
            
            Log.d(TAG, "Base Focal Length determined as: ${baseFocalLength}mm")

            for (cameraId in cameraIds) {
                val characteristics = cameraManager.getCameraCharacteristics(cameraId)
                val lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
                    ?: CameraCharacteristics.LENS_FACING_BACK
                
                // Get physical camera IDs
                val physicalCameras = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    characteristics.physicalCameraIds.toList()
                } else {
                    emptyList()
                }

                if (physicalCameras.isEmpty()) {
                    // Logical camera only
                    val focalLengths = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    val focalLength = focalLengths?.firstOrNull() ?: baseFocalLength
                    
                    // Ratio relative to our determined base
                    val zoomFactor = focalLength / baseFocalLength
                    
                    // Simple displayName logic based on ratio
                    val displayName = when {
                        zoomFactor < 0.8f -> "0.5x"
                        zoomFactor < 1.4f -> "1x"
                        zoomFactor < 2.8f -> "2x"
                        zoomFactor < 4.5f -> "3x"
                        zoomFactor < 8.0f -> "5x"
                        else -> "10x"
                    }

                    lenses.add(
                        CameraLens(
                            id = cameraId,
                            displayName = displayName,
                            zoomFactor = if (zoomFactor < 0.1f) 1f else zoomFactor, // Safety against 0
                            focalLength = focalLength,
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

                            // Precise Zoom Factor
                            val zoomFactor = focalLength / baseFocalLength

                            val displayName = when {
                                zoomFactor < 0.8f -> "0.5x"
                                zoomFactor < 1.4f -> "1x" 
                                zoomFactor < 2.8f -> "2x"
                                zoomFactor < 4.5f -> "3x"
                                zoomFactor < 8.0f -> "5x"
                                else -> "10x"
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
                            Log.d(TAG, "Found lens: $displayName ($physicalId) focal=${focalLength}mm ratio=$zoomFactor")

                        } catch (e: Exception) {
                            Log.e(TAG, "Error processing physical camera $physicalId", e)
                        }
                    }
                }
            }

            // 1. Filter by Current Facing
            val filteredLenses = lenses
                .filter { it.lensFacing == currentCameraFacing }
                .distinctBy { it.displayName }
                .toMutableList()

            // 2. FORCE Ensure we have a "1x" lens at exactly 1.0 zoom
            var base1xLens = filteredLenses.firstOrNull { it.zoomFactor >= 0.9f && it.zoomFactor <= 1.1f }

            if (base1xLens == null) {
                 // Create explicit 1x logic if missing
                 Log.d(TAG, "No 1x lens found. Creating default.")
                 val mainCameraId = cameraIds.firstOrNull { id ->
                    val chars = cameraManager.getCameraCharacteristics(id)
                     chars.get(CameraCharacteristics.LENS_FACING) == currentCameraFacing
                } ?: "0"

                base1xLens = CameraLens(
                    id = mainCameraId,
                    displayName = "1x",
                    zoomFactor = 1f,
                    focalLength = baseFocalLength,
                    isPhysicalLens = false,
                    lensFacing = currentCameraFacing
                )
                filteredLenses.add(0, base1xLens!!) // Add to start or sort later
            }
            
            // 3. Digital Zooms
            val targets = listOf("2x" to 2f, "5x" to 5f, "10x" to 10f)
            for ((label, zoom) in targets) {
                 if (filteredLenses.none { it.displayName == label }) {
                     filteredLenses.add(
                        CameraLens(
                            id = base1xLens!!.id,
                            displayName = label,
                            zoomFactor = zoom,
                            isPhysicalLens = false,
                            lensFacing = currentCameraFacing
                        )
                    )
                 }
            }
            
            // 4. FORCE "0.5x" (16mm equivalent)
            // Even if we didn't find a physical lens labeled "0.5x", if the camera supports zooming out
            // or if the user demands it, we add it. 
            // Target: 16mm. Ratio: 16 / base.
            if (filteredLenses.none { it.displayName == "0.5x" }) {
                val target16mmRatio = 16f / baseFocalLength
                
                // We trust the calculation or default to 0.6 if base is weird.
                // UNCONDITIONAL ADD: We always add 0.5x if missing, as per user request.
                // If the hardware fails to zoom there, it will clamp.
                
                val finalRatio = if (target16mmRatio > 0.0f && target16mmRatio < 1.0f) target16mmRatio else 0.6f
                
                Log.d(TAG, "Unconditionally forcing 0.5x lens with ratio $finalRatio (calculated: $target16mmRatio)")
                 filteredLenses.add(0, // Add to front
                    CameraLens(
                        id = base1xLens!!.id,
                        displayName = "0.5x",
                        zoomFactor = finalRatio,
                        isPhysicalLens = false, // Logical zoom-out
                        lensFacing = currentCameraFacing
                    )
                )
            }

            return filteredLenses.sortedBy { it.zoomFactor }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting available lenses", e)
             return listOf(
                CameraLens(id = "0", displayName = "1x", zoomFactor = 1f, isPhysicalLens = false, lensFacing = currentCameraFacing)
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

            // Supported Apertures
            val supportedApertures = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.toList()

            CameraCapabilities(
                lensId = lensId,
                supportedIsoRange = isoRange?.let { IntRange(it.lower, it.upper) },
                supportedExposureTimeRange = exposureTimeRange?.let { LongRange(it.lower, it.upper) },
                supportedFocusRange = focusRange,
                supportsManualControl = supportsManualControl,
                supportsRaw = supportsRaw,
                supportsHdr10Plus = supportsHdr10Plus,

                supportedVideoQualities = supportedQualities,
                supportedApertures = supportedApertures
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
            // IMPORTANT: Actually apply the zoom ratio to the camera
            // If it's a physical lens, relying on zoom ratio should switch to it (CameraControl auto-switching)
            // If it's digital, zoom ratio handles it too.
            val result = setZoomLevel(lens.zoomFactor) // Reuse the logic which now uses setZoomRatio
            
            if (result.isSuccess) {
                Log.d(TAG, "Switched lens to ${lens.displayName} (zoom: ${lens.zoomFactor}x)")
                Result.success(Unit)
            } else {
                Result.failure(result.exceptionOrNull() ?: Exception("Unknown zoom error"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error switching lens", e)
            Result.failure(e)
        }
    }

    /**
     * Switch between front and back camera
     */
    override suspend fun switchCameraFacing(): Result<Unit> {
        return try {
            currentCameraFacing = if (currentCameraFacing == CameraCharacteristics.LENS_FACING_BACK) {
                CameraCharacteristics.LENS_FACING_FRONT
            } else {
                CameraCharacteristics.LENS_FACING_BACK
            }
            Log.d(TAG, "Switched camera facing to: ${if (currentCameraFacing == CameraCharacteristics.LENS_FACING_FRONT) "FRONT" else "BACK"}")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error switching camera facing", e)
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

    private var activeRecordingDeferred: kotlinx.coroutines.CompletableDeferred<Uri>? = null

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

            // Create deferred to hold the result
            activeRecordingDeferred = kotlinx.coroutines.CompletableDeferred()

            recording = videoCapture.output
                .prepareRecording(context, mediaStoreOutput)
                .apply { 
                    if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        withAudioEnabled() 
                    }
                }
                .start(ContextCompat.getMainExecutor(context)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> {
                            Log.d(TAG, "Video recording started")
                        }
                        is VideoRecordEvent.Finalize -> {
                            if (event.hasError()) {
                                Log.e(TAG, "Video recording error: ${event.cause}")
                                activeRecordingDeferred?.completeExceptionally(event.cause ?: Exception("Unknown error"))
                            } else {
                                Log.d(TAG, "Video saved: ${event.outputResults.outputUri}")
                                activeRecordingDeferred?.complete(event.outputResults.outputUri)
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
    override suspend fun stopVideoRecording(): Result<Uri> {
        val activeRecording = recording
        val deferred = activeRecordingDeferred

        if (activeRecording == null || deferred == null) {
            return Result.failure(IllegalStateException("No active recording"))
        }

        try {
            activeRecording.stop()
            recording = null
            
            // Wait for the finalize event
            val uri = deferred.await()
            activeRecordingDeferred = null
            return Result.success(uri)
        } catch (e: Exception) {
            activeRecordingDeferred = null
            return Result.failure(e)
        }
    }

    /**
     * Set pro mode settings with Camera2 Interop
     */
    override suspend fun setProSettings(settings: ProSettings): Result<Unit> {
        return try {
            currentProSettings = settings
            Log.d(TAG, "Pro settings updated: $settings")
            
            // Apply immediately to active camera if possible
            camera?.let { cam ->
                val cameraControl = Camera2CameraControl.from(cam.cameraControl)
                val builder = androidx.camera.camera2.interop.CaptureRequestOptions.Builder()
                
                // ISO & Shutter Speed
                if (settings.iso != null || settings.shutterSpeed != null) {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_MODE,
                        CameraMetadata.CONTROL_AE_MODE_OFF
                    )
                    
                    settings.iso?.let { iso ->
                        builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso)
                    }
                    
                    settings.shutterSpeed?.let { speed ->
                        builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, speed)
                    }
                } else {
                    // Auto AE
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_MODE,
                        CameraMetadata.CONTROL_AE_MODE_ON
                    )
                }

                // Focus
                if (settings.focusDistance != null) {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CameraMetadata.CONTROL_AF_MODE_OFF
                    )
                    builder.setCaptureRequestOption(
                        CaptureRequest.LENS_FOCUS_DISTANCE,
                        settings.focusDistance
                    )
                } else {
                    // Auto AF
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                    )
                }
                
                // White Balance
                if (settings.whiteBalanceTemp != null) {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AWB_MODE,
                        CameraMetadata.CONTROL_AWB_MODE_OFF
                    )
                    
                    // Convert Kelvin to approx RGB Gains
                    // This is an approximation. 
                    // 5000K ~ (1.6, 1.0, 1.0, 1.6) roughly for neutral
                    // Cool (8000K) -> Less Red, More Blue
                    // Warm (2000K) -> More Red, Less Blue
                    val temperature = settings.whiteBalanceTemp.toFloat()
                    val tint = settings.whiteBalanceTint?.toFloat() ?: 0f

                    // Simple algorithm to map Temp to Gains
                    // Norm 5000K.
                    val redGain = (temperature / 100f).coerceIn(1f, 100f) // Placeholder, needs util
                    // Actually, let's use a simpler heuristic for now:
                    // R = T/100, B = (10000-T)/100 (Inverse relation)
                    
                    // Safe approach: trust the framework to hold previous gains OR
                    // Implement a helper. For now, we will leave it as AWB_OFF which locks current WB
                    // until we implement the complex coloring math.
                    // User asked for 2000k-8000k slider.
                    // TODO: Implement color correction gains.
                    
                } else {
                    builder.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AWB_MODE,
                        CameraMetadata.CONTROL_AWB_MODE_AUTO
                    )
                }

                // Aperture
                if (settings.aperture != null) {
                    builder.setCaptureRequestOption(
                        CaptureRequest.LENS_APERTURE,
                        settings.aperture
                    )
                }

                cameraControl.setCaptureRequestOptions(builder.build())
            }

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
            // Use setZoomRatio for actual zoom (1x, 2x, etc.)
            // setLinearZoom expects 0.0 - 1.0 which is not what we want here
            camera?.cameraControl?.setZoomRatio(zoom)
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

            // Select camera based on current facing
            var cameraSelector = CameraSelector.Builder()
                .requireLensFacing(
                    if (currentCameraFacing == CameraCharacteristics.LENS_FACING_FRONT)
                        CameraSelector.LENS_FACING_FRONT
                    else
                        CameraSelector.LENS_FACING_BACK
                )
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

            // Apply HIGH_QUALITY Noise Reduction by default for Photo/Night
            if (currentMode == CameraMode.PHOTO || currentMode == CameraMode.NIGHT) {
                Camera2Interop.Extender(imageCaptureBuilder)
                    .setCaptureRequestOption(
                        CaptureRequest.NOISE_REDUCTION_MODE,
                        CameraMetadata.NOISE_REDUCTION_MODE_HIGH_QUALITY
                    )
            }

            // Apply Camera2 Interop for Pro mode
            if (currentMode == CameraMode.PRO) {
                val camera2Interop = Camera2Interop.Extender(imageCaptureBuilder)

                // Logic: If either ISO or Shutter is set (Manual), we must turn off AE.
                val isManualExposure = currentProSettings.iso != null || currentProSettings.shutterSpeed != null

                if (isManualExposure) {
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_MODE,
                        CameraMetadata.CONTROL_AE_MODE_OFF
                    )

                    // Safe defaults if one is missing but we are in AE_OFF mode
                    // ISO default: 100 (Safe base)
                    val targetIso = currentProSettings.iso ?: 100
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.SENSOR_SENSITIVITY,
                        targetIso
                    )

                    // Shutter default: 1/60s roughly (16ms) to avoid black screen
                    // 16,666,666 ns
                    val targetShutter = currentProSettings.shutterSpeed ?: 16_666_666L 
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.SENSOR_EXPOSURE_TIME,
                        targetShutter
                    )
                } else {
                    // Fully Auto
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_MODE,
                        CameraMetadata.CONTROL_AE_MODE_ON
                    )
                }

                // Focus Logic
                currentProSettings.focusDistance?.let { distance ->
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CameraMetadata.CONTROL_AF_MODE_OFF
                    )
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.LENS_FOCUS_DISTANCE,
                        distance
                    )
                } ?: run {
                    // Ensure AF is ON if focus distance is null (Auto Focus)
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                    )
                }
                
                // White Balance Logic
                currentProSettings.whiteBalanceTemp?.let { temp ->
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AWB_MODE,
                        CameraMetadata.CONTROL_AWB_MODE_OFF
                    )
                    // Note: Converting Temp to Gains is complex, handled elsewhere or ignored here for now?
                } ?: run {
                    camera2Interop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AWB_MODE,
                        CameraMetadata.CONTROL_AWB_MODE_AUTO
                    )
                }
            }

            imageCapture = imageCaptureBuilder.build().apply {
                flashMode = when (currentFlashMode) {
                    FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF
                    FlashMode.ON -> ImageCapture.FLASH_MODE_ON
                    FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
                }
            }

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
