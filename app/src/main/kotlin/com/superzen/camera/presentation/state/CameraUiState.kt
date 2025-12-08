package com.superzen.camera.presentation.state

import android.net.Uri
import com.superzen.camera.domain.model.*

/**
 * UI state for the camera screen
 */
data class CameraUiState(
    // Lens & Camera
    val availableLenses: List<CameraLens> = emptyList(),
    val selectedLens: CameraLens? = null,
    val currentCapabilities: CameraCapabilities? = null,
    val zoomLevel: Float = 1f,
    val cameraFacing: Int = android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK,
    val selectedVideoQuality: VideoQuality? = null,
    
    // Mode & Settings
    val currentMode: CameraMode = CameraMode.PHOTO,
    val flashMode: FlashMode = FlashMode.OFF,
    val proSettings: ProSettings = ProSettings(),
    
    // UI State
    val isProControlsVisible: Boolean = false,
    val isZoomSliderVisible: Boolean = false,
    val isRecording: Boolean = false,
    
    // General Settings
    val isGeneralSettingsVisible: Boolean = false,
    val isGridEnabled: Boolean = false,
    val isLevelerEnabled: Boolean = false,
    val isQrScanEnabled: Boolean = false, // If true, enables generic QR scanning in Photo mode too? Or just enables Scan mode availability? Let's assume generic overlay for now.
    val isHistogramEnabled: Boolean = false, // Explicit toggle for histogram
    val accentColor: AccentColor = AccentColor.GOLD,
    
    // Permissions
    val hasCameraPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
    
    // Feedback
    val lastCapturedMedia: Uri? = null,
    val errorMessage: String? = null,
    val isLoading: Boolean = false,
    
    // Scanning & Analysis
    val detectedBarcodes: List<com.google.mlkit.vision.barcode.common.Barcode> = emptyList(),
    val scannedDocumentUris: List<android.net.Uri> = emptyList(),
    val histogramData: Triple<FloatArray, FloatArray, FloatArray>? = null
)

/**
 * Accent color options
 */
enum class AccentColor(val color: androidx.compose.ui.graphics.Color) {
    GOLD(androidx.compose.ui.graphics.Color(0xFFFFD700)),
    CYAN(androidx.compose.ui.graphics.Color(0xFF00F5FF)),
    MAGENTA(androidx.compose.ui.graphics.Color(0xFFFF00FF))
}

/**
 * UI events from user interactions
 */
sealed class CameraUiEvent {
    data class LensSelected(val lens: CameraLens) : CameraUiEvent()
    data class ModeChanged(val mode: CameraMode) : CameraUiEvent()
    data class FlashModeChanged(val mode: FlashMode) : CameraUiEvent()
    data class ProSettingsChanged(val settings: ProSettings) : CameraUiEvent()
    data class ZoomChanged(val zoom: Float) : CameraUiEvent()

    data class AccentColorChanged(val color: AccentColor) : CameraUiEvent()
    data class VideoQualitySelected(val quality: VideoQuality) : CameraUiEvent()
    
    object CapturePhoto : CameraUiEvent()
    object ToggleVideoRecording : CameraUiEvent()
    object ToggleProControls : CameraUiEvent()
    data class SetZoomSliderVisibility(val visible: Boolean) : CameraUiEvent()
    
    // Settings Events
    object ToggleGeneralSettings : CameraUiEvent()
    data class SetGridEnabled(val enabled: Boolean) : CameraUiEvent()
    data class SetLevelerEnabled(val enabled: Boolean) : CameraUiEvent()
    data class SetQrScanEnabled(val enabled: Boolean) : CameraUiEvent()
    data class SetHistogramEnabled(val enabled: Boolean) : CameraUiEvent()
    
    object SwitchCamera : CameraUiEvent()
    object DismissError : CameraUiEvent()
    
    // Scan
    object ScanDocument : CameraUiEvent()
    data class DocumentScanned(val uris: List<android.net.Uri>) : CameraUiEvent()
}
