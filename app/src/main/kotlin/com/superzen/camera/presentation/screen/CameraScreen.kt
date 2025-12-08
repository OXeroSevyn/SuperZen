package com.superzen.camera.presentation.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.superzen.camera.domain.model.*
import com.superzen.camera.presentation.components.*
import com.superzen.camera.presentation.state.CameraUiEvent
import com.superzen.camera.presentation.viewmodel.CameraViewModel

/**
 * Main camera screen with Liquid Glass UI and ViewModel integration
 */
@Composable
fun CameraScreen(
    modifier: Modifier = Modifier,
    viewModel: CameraViewModel = hiltViewModel()
) {
    // Collect UI state
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Handle permissions
    PermissionWrapper(
        onPermissionsGranted = { hasCamera, hasAudio ->
            viewModel.initializeCamera(hasCamera, hasAudio)
        }
    ) {
        // Camera screen content
        CameraScreenContent(
            uiState = uiState,
        onEvent = viewModel::onEvent,
        onBindCamera = viewModel::bindCameraPreview,
        modifier = modifier
    )
    }
}

/**
 * Camera screen content (shown after permissions are granted)
 */
@Composable
private fun CameraScreenContent(
    uiState: com.superzen.camera.presentation.state.CameraUiState,
    onEvent: (CameraUiEvent) -> Unit,
    onBindCamera: (androidx.lifecycle.LifecycleOwner, androidx.camera.core.Preview.SurfaceProvider) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Camera Preview
        // Keying by cameraFacing AND currentMode forces recomposition (and thus rebinding) when camera switches
        // This is crucial to attach correct use cases (e.g. ImageAnalysis for Pro/Scan)
        key(uiState.cameraFacing, uiState.currentMode) {
            CameraPreview(
                onSurfaceProviderReady = onBindCamera,
                modifier = Modifier.fillMaxSize()
            )
        }
        
        // Grid Overlay
        if (uiState.isGridEnabled) {
            GridOverlay(modifier = Modifier.fillMaxSize())
        }

        // Leveler Overlay
        if (uiState.isLevelerEnabled) {
            LevelerOverlay(
                modifier = Modifier.fillMaxSize(),
                roll = 0f, // TODO: Wire up sensors
                pitch = 0f
            )
        }

        // QR/Barcode Overlay (Generic or Scan mode)
        if (uiState.currentMode == CameraMode.SCAN || uiState.isQrScanEnabled) {
             BarcodeOverlay(
                 barcodes = uiState.detectedBarcodes,
                 modifier = Modifier.align(Alignment.BottomCenter)
             )
        }
        
        // Top Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Flash button
            FlashButton(
                flashMode = uiState.flashMode,
                onFlashModeChanged = { mode ->
                    onEvent(CameraUiEvent.FlashModeChanged(mode))
                },
                accentColor = uiState.accentColor.color
            )
            
            // Settings button (General Settings Menu)
            SettingsButton(
                onClick = { onEvent(CameraUiEvent.ToggleGeneralSettings) },
                accentColor = uiState.accentColor.color
            )
            
            // Video Quality Selector (VIDEO mode only)
            if (uiState.currentMode == CameraMode.VIDEO) {
                VideoQualitySelector(
                    supportedQualities = uiState.currentCapabilities?.supportedVideoQualities ?: emptyList(),
                    selectedQuality = uiState.selectedVideoQuality,
                    onQualitySelected = { quality ->
                        onEvent(CameraUiEvent.VideoQualitySelected(quality))
                    },
                    accentColor = uiState.accentColor.color
                )
            }
        }
        
        // Lens Switcher moved to Bottom Controls Column for better stacking

        
        // Bottom Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 16.dp), // Reduced bottom padding for the dock
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Zoom Slider (Precision Control)
            if (uiState.isZoomSliderVisible) {
                ZoomSlider(
                    currentZoom = uiState.zoomLevel,
                    onZoomChanged = { zoom ->
                        onEvent(CameraUiEvent.ZoomChanged(zoom))
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                    accentColor = uiState.accentColor.color
                )
            }

            // Lens Switcher (Stacked at top of controls)
            if (uiState.availableLenses.isNotEmpty()) {
                LensSwitcher(
                    lenses = uiState.availableLenses,
                    selectedLens = uiState.selectedLens,
                    onLensSelected = { lens ->
                        onEvent(CameraUiEvent.LensSelected(lens))
                    },
                    onZoomDataToggle = { visible ->
                        onEvent(CameraUiEvent.SetZoomSliderVisibility(visible))
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                    accentColor = uiState.accentColor.color
                )
            }

            // Document Scanner Button (SCAN mode only)
            if (uiState.currentMode == CameraMode.SCAN) {
                DocumentScanButton(
                    onScanResult = { uris ->
                        onEvent(CameraUiEvent.DocumentScanned(uris))
                    },
                    onError = { error ->
                        // Show error via snackbar
                    },
                    accentColor = uiState.accentColor.color
                )
            }

            // Mode Selector
            ModeSelector(
                selectedMode = uiState.currentMode,
                onModeSelected = { mode ->
                    onEvent(CameraUiEvent.ModeChanged(mode))
                },
                accentColor = uiState.accentColor.color
            )
            
            // Camera Control Bar
            CameraControlBar(
                onShutterClick = {
                    when (uiState.currentMode) {
                        CameraMode.VIDEO -> onEvent(CameraUiEvent.ToggleVideoRecording)
                        else -> onEvent(CameraUiEvent.CapturePhoto)
                    }
                },
                onGalleryClick = {
                    val mediaUri = uiState.lastCapturedMedia
                    val intent = if (mediaUri != null) {
                        android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                            data = mediaUri
                            flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        }
                    } else {
                        android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                            type = "image/*"
                        }
                    }
                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                         try {
                            val genericIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                type = "image/*"
                            }
                            context.startActivity(genericIntent)
                        } catch (e2: Exception) {}
                    }
                },
                onSwitchCamera = { onEvent(CameraUiEvent.SwitchCamera) },
                isRecording = uiState.isRecording,
                accentColor = uiState.accentColor.color
            )
        }
        
        // Pro Controls Panel (Always visible in Pro Mode)
        if (uiState.currentMode == CameraMode.PRO) {
            ProControlsPanel(
                isVisible = true, // Always visible when in Pro Mode, no separate toggle
                currentSettings = uiState.proSettings,
                isoRange = uiState.currentCapabilities?.supportedIsoRange,
                shutterSpeedRange = uiState.currentCapabilities?.supportedExposureTimeRange,
                onSettingsChanged = { settings ->
                    onEvent(CameraUiEvent.ProSettingsChanged(settings))
                },
                onDismiss = { /* No dismiss for persistent panel, or maybe hide/collapse? */ },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 180.dp), // Lift above bottom bar? or replace?
                // Visual Design Request: "select pro those pro settings should appear... unbind from top"
                // Typically Pro controls sit above the shutter or replace unrelated UI.
                // Let's position it above the Mode Selector/Control Bar so it doesn't cover the shutter.
                accentColor = uiState.accentColor.color
            )
        }

        // Real-time Histogram (Pro Mode)
        if (uiState.isHistogramEnabled) {
            HistogramOverlay(
                histogramData = uiState.histogramData,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 100.dp, end = 16.dp)
            )
        }
        
        // General Settings Panel Overlay
        GeneralSettingsPanel(
            isVisible = uiState.isGeneralSettingsVisible,
            isGridEnabled = uiState.isGridEnabled,
            onGridChanged = { onEvent(CameraUiEvent.SetGridEnabled(it)) },
            isLevelerEnabled = uiState.isLevelerEnabled,
            onLevelerChanged = { onEvent(CameraUiEvent.SetLevelerEnabled(it)) },
            isQrScanEnabled = uiState.isQrScanEnabled,
            onQrScanChanged = { onEvent(CameraUiEvent.SetQrScanEnabled(it)) },
            isHistogramEnabled = uiState.isHistogramEnabled,
            onHistogramChanged = { onEvent(CameraUiEvent.SetHistogramEnabled(it)) },
            onDismiss = { onEvent(CameraUiEvent.ToggleGeneralSettings) },
            modifier = Modifier.align(Alignment.TopCenter),
            accentColor = uiState.accentColor.color
        )

        // Error message snackbar
        uiState.errorMessage?.let { error ->
            Snackbar(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                action = {
                    TextButton(onClick = { onEvent(CameraUiEvent.DismissError) }) {
                        Text("Dismiss", color = uiState.accentColor.color)
                    }
                }
            ) {
                Text(error)
            }
        }
    }
}

