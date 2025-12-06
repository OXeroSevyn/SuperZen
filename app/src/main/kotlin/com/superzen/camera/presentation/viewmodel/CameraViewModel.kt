package com.superzen.camera.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.superzen.camera.domain.model.*
import com.superzen.camera.domain.repository.ICameraRepository
import com.superzen.camera.presentation.state.AccentColor
import com.superzen.camera.presentation.state.CameraUiEvent
import com.superzen.camera.presentation.state.CameraUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "CameraViewModel"

/**
 * ViewModel for camera screen
 * Manages camera state and coordinates with repository
 */
@HiltViewModel
class CameraViewModel @Inject constructor(
    private val cameraRepository: ICameraRepository
) : ViewModel() {

    // UI State
    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    init {
        observeZoomLevel()
    }

    /**
     * Initialize camera and load available lenses
     */
    fun initializeCamera(hasCameraPermission: Boolean, hasAudioPermission: Boolean) {
        _uiState.update { 
            it.copy(
                hasCameraPermission = hasCameraPermission,
                hasAudioPermission = hasAudioPermission
            )
        }

        if (hasCameraPermission) {
            loadAvailableLenses()
        }
    }

    /**
     * Load available camera lenses
     */
    private fun loadAvailableLenses() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            
            try {
                val lenses = cameraRepository.getAvailableLenses()
                
                // Select default lens (1x if available)
                val defaultLens = lenses.firstOrNull { it.displayName == "1x" }
                    ?: lenses.firstOrNull()

                _uiState.update { 
                    it.copy(
                        availableLenses = lenses,
                        selectedLens = defaultLens,
                        isLoading = false
                    )
                }

                // Load capabilities for selected lens
                defaultLens?.let { loadLensCapabilities(it.id) }

                Log.d(TAG, "Loaded ${lenses.size} lenses, selected: ${defaultLens?.displayName}")
            } catch (e: Exception) {
                Log.e(TAG, "Error loading lenses", e)
                _uiState.update { 
                    it.copy(
                        errorMessage = "Failed to load camera lenses: ${e.message}",
                        isLoading = false
                    )
                }
            }
        }
    }

    /**
     * Load capabilities for a specific lens
     */
    private fun loadLensCapabilities(lensId: String) {
        viewModelScope.launch {
            try {
                val capabilities = cameraRepository.getLensCapabilities(lensId)
                _uiState.update { it.copy(currentCapabilities = capabilities) }
                
                Log.d(TAG, "Capabilities for $lensId: $capabilities")
            } catch (e: Exception) {
                Log.e(TAG, "Error loading capabilities for $lensId", e)
            }
        }
    }

    /**
     * Observe zoom level from repository
     */
    private fun observeZoomLevel() {
        viewModelScope.launch {
            cameraRepository.observeZoomLevel()
                .collect { zoom ->
                    _uiState.update { it.copy(zoomLevel = zoom) }
                }
        }
    }

    /**
     * Handle UI events
     */
    fun onEvent(event: CameraUiEvent) {
        when (event) {
            is CameraUiEvent.LensSelected -> selectLens(event.lens)
            is CameraUiEvent.ModeChanged -> changeMode(event.mode)
            is CameraUiEvent.FlashModeChanged -> changeFlashMode(event.mode)
            is CameraUiEvent.ProSettingsChanged -> updateProSettings(event.settings)
            is CameraUiEvent.ZoomChanged -> changeZoom(event.zoom)
            is CameraUiEvent.AccentColorChanged -> changeAccentColor(event.color)
            is CameraUiEvent.CapturePhoto -> capturePhoto()
            is CameraUiEvent.ToggleVideoRecording -> toggleVideoRecording()
            is CameraUiEvent.ToggleProControls -> toggleProControls()
            is CameraUiEvent.SwitchCamera -> switchCamera()
            is CameraUiEvent.DismissError -> dismissError()
            is CameraUiEvent.ScanDocument -> { /* No-op, handled by UI */ }
            is CameraUiEvent.DocumentScanned -> onDocumentScanned(event.uris)
        }
    }

    private fun onDocumentScanned(uris: List<android.net.Uri>) {
        _uiState.update { 
            it.copy(
                scannedDocumentUris = uris,
                lastCapturedMedia = uris.firstOrNull() // Show preview of first page
            )
        }
    }

    /**
     * Select a camera lens
     */
    private fun selectLens(lens: CameraLens) {
        viewModelScope.launch {
            try {
                cameraRepository.switchLens(lens)
                    .onSuccess {
                        _uiState.update { it.copy(selectedLens = lens) }
                        loadLensCapabilities(lens.id)
                        Log.d(TAG, "Switched to lens: ${lens.displayName}")
                    }
                    .onFailure { error ->
                        Log.e(TAG, "Failed to switch lens", error)
                        _uiState.update { 
                            it.copy(errorMessage = "Failed to switch lens: ${error.message}")
                        }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Error switching lens", e)
            }
        }
    }



    /**
     * Change flash mode
     */
    private fun changeFlashMode(mode: FlashMode) {
        viewModelScope.launch {
            try {
                cameraRepository.setFlashMode(mode)
                    .onSuccess {
                        _uiState.update { it.copy(flashMode = mode) }
                        Log.d(TAG, "Flash mode: $mode")
                    }
                    .onFailure { error ->
                        Log.e(TAG, "Failed to set flash mode", error)
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Error setting flash mode", e)
            }
        }
    }

    /**
     * Update pro mode settings
     */
    private fun updateProSettings(settings: ProSettings) {
        viewModelScope.launch {
            try {
                cameraRepository.setProSettings(settings)
                    .onSuccess {
                        _uiState.update { it.copy(proSettings = settings) }
                        Log.d(TAG, "Pro settings updated: $settings")
                    }
                    .onFailure { error ->
                        Log.e(TAG, "Failed to update pro settings", error)
                        _uiState.update { 
                            it.copy(errorMessage = "Failed to apply settings: ${error.message}")
                        }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Error updating pro settings", e)
            }
        }
    }

    /**
     * Change zoom level
     */
    private fun changeZoom(zoom: Float) {
        viewModelScope.launch {
            try {
                cameraRepository.setZoomLevel(zoom)
                    .onSuccess {
                        // State is updated via observeZoomLevel()
                    }
                    .onFailure { error ->
                        Log.e(TAG, "Failed to set zoom", error)
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Error setting zoom", e)
            }
        }
    }

    /**
     * Change accent color
     */
    private fun changeAccentColor(color: AccentColor) {
        _uiState.update { it.copy(accentColor = color) }
    }

    /**
     * Capture a photo
     */
    private fun capturePhoto() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            
            try {
                cameraRepository.capturePhoto()
                    .onSuccess { uri ->
                        _uiState.update { 
                            it.copy(
                                lastCapturedMedia = uri,
                                isLoading = false
                            )
                        }
                        Log.d(TAG, "Photo captured: $uri")
                    }
                    .onFailure { error ->
                        Log.e(TAG, "Photo capture failed", error)
                        _uiState.update { 
                            it.copy(
                                errorMessage = "Failed to capture photo: ${error.message}",
                                isLoading = false
                            )
                        }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Error capturing photo", e)
                _uiState.update { 
                    it.copy(
                        errorMessage = "Error: ${e.message}",
                        isLoading = false
                    )
                }
            }
        }
    }

    /**
     * Toggle video recording
     */
    private fun toggleVideoRecording() {
        val currentState = _uiState.value
        
        if (!currentState.hasAudioPermission && !currentState.isRecording) {
            _uiState.update { 
                it.copy(errorMessage = "Audio permission required for video recording")
            }
            return
        }

        viewModelScope.launch {
            if (currentState.isRecording) {
                // Stop recording
                try {
                    cameraRepository.stopVideoRecording()
                        .onSuccess { uri ->
                            _uiState.update { 
                                it.copy(
                                    isRecording = false,
                                    lastCapturedMedia = uri
                                )
                            }
                            Log.d(TAG, "Video saved: $uri")
                        }
                        .onFailure { error ->
                            Log.e(TAG, "Failed to stop recording", error)
                            _uiState.update { 
                                it.copy(
                                    isRecording = false,
                                    errorMessage = "Failed to save video: ${error.message}"
                                )
                            }
                        }
                } catch (e: Exception) {
                    Log.e(TAG, "Error stopping recording", e)
                    _uiState.update { it.copy(isRecording = false) }
                }
            } else {
                // Start recording
                try {
                    val quality = VideoQuality(1920, 1080, 30, VideoCodec.H264)
                    cameraRepository.startVideoRecording(quality)
                        .onSuccess {
                            _uiState.update { it.copy(isRecording = true) }
                            Log.d(TAG, "Video recording started")
                        }
                        .onFailure { error ->
                            Log.e(TAG, "Failed to start recording", error)
                            _uiState.update { 
                                it.copy(errorMessage = "Failed to start recording: ${error.message}")
                            }
                        }
                } catch (e: Exception) {
                    Log.e(TAG, "Error starting recording", e)
                    _uiState.update { 
                        it.copy(errorMessage = "Error: ${e.message}")
                    }
                }
            }
        }
    }

    /**
     * Toggle pro controls visibility
     */
    private fun toggleProControls() {
        _uiState.update { 
            it.copy(isProControlsVisible = !it.isProControlsVisible)
        }
    }

    /**
     * Bind camera preview
     */
    fun bindCameraPreview(
        lifecycleOwner: androidx.lifecycle.LifecycleOwner,
        surfaceProvider: androidx.camera.core.Preview.SurfaceProvider
    ) {
        viewModelScope.launch {
            try {
                // Initialize analyzer based on mode
                val mode = _uiState.value.currentMode
                val analyzer = when (mode) {
                    CameraMode.SCAN -> com.superzen.camera.data.analyzer.BarcodeAnalyzer { barcodes ->
                        _uiState.update { it.copy(detectedBarcodes = barcodes) }
                    }
                    CameraMode.PRO -> com.superzen.camera.data.analyzer.HistogramAnalyzer { r, g, b ->
                        _uiState.update { it.copy(histogramData = Triple(r, g, b)) }
                    }
                    else -> null
                }
                
                if (analyzer != null) {
                    cameraRepository.setImageAnalyzer(analyzer)
                }

                cameraRepository.bindCamera(lifecycleOwner, surfaceProvider)
                    .onFailure { error ->
                        Log.e(TAG, "Failed to bind camera", error)
                        _uiState.update { 
                            it.copy(errorMessage = "Failed to start camera: ${error.message}")
                        }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Error in bindCameraPreview", e)
            }
        }
    }

    /**
     * Change camera mode
     */
    private fun changeMode(mode: CameraMode) {
        viewModelScope.launch {
            try {
                // Determine if we need to rebind for scanning
                val needsRebind = (_uiState.value.currentMode == CameraMode.SCAN) != (mode == CameraMode.SCAN)

                cameraRepository.setCameraMode(mode)
                    .onSuccess {
                        _uiState.update { 
                            it.copy(
                                currentMode = mode,
                                isProControlsVisible = false,
                                detectedBarcodes = emptyList() // Clear barcodes on mode change
                            )
                        }
                        
                        // If switching to/from SCAN mode, we might need to rebind efficiently
                        // For now, let the user flow handle it, or we could trigger a rebind event
                        
                        Log.d(TAG, "Changed mode to: $mode")
                    }
                    .onFailure { error ->
                        Log.e(TAG, "Failed to change mode", error)
                        _uiState.update { 
                            it.copy(errorMessage = "Failed to change mode: ${error.message}")
                        }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Error changing mode", e)
            }
        }
    }

    /**
     * Switch between front and back camera
     */
    private fun switchCamera() {
        // TODO: Implement front camera support
        Log.d(TAG, "Switch camera not yet implemented")
    }

    /**
     * Dismiss error message
     */
    private fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
