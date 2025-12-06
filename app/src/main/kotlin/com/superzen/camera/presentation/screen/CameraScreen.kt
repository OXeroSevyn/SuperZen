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
        CameraPreview(
            onSurfaceProviderReady = onBindCamera,
            modifier = Modifier.fillMaxSize()
        )
        
        // QR/Barcode Overlay (SCAN mode)
        if (uiState.currentMode == CameraMode.SCAN) {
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
            
            // Settings button (opens pro controls in PRO mode)
            if (uiState.currentMode == CameraMode.PRO) {
                SettingsButton(
                    onClick = { onEvent(CameraUiEvent.ToggleProControls) },
                    accentColor = uiState.accentColor.color
                )
            }
        }
        
        // Lens Switcher (centered, middle-bottom area)
        if (uiState.availableLenses.isNotEmpty()) {
            LensSwitcher(
                lenses = uiState.availableLenses,
                selectedLens = uiState.selectedLens,
                onLensSelected = { lens ->
                    onEvent(CameraUiEvent.LensSelected(lens))
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 180.dp),
                accentColor = uiState.accentColor.color
            )
        }
        
        // Bottom Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Document Scanner Button (SCAN mode only)
            if (uiState.currentMode == CameraMode.SCAN) {
                DocumentScanButton(
                    onScanResult = { uris ->
                        onEvent(CameraUiEvent.DocumentScanned(uris))
                    },
                    onError = { error ->
                        // Show error via snackbar (by updating state via event if we had one, or local state)
                        // For now we assume happy path or add an event to show error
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
        
        // Pro Controls Panel (slides up from bottom)
        if (uiState.currentMode == CameraMode.PRO) {
            ProControlsPanel(
                isVisible = uiState.isProControlsVisible,
                currentSettings = uiState.proSettings,
                isoRange = uiState.currentCapabilities?.supportedIsoRange,
                shutterSpeedRange = uiState.currentCapabilities?.supportedExposureTimeRange,
                onSettingsChanged = { settings ->
                    onEvent(CameraUiEvent.ProSettingsChanged(settings))
                },
                onDismiss = { onEvent(CameraUiEvent.ToggleProControls) },
                modifier = Modifier.align(Alignment.BottomCenter),
                accentColor = uiState.accentColor.color
            )
        }

        // Real-time Histogram (Pro Mode)
        if (uiState.currentMode == CameraMode.PRO && uiState.isProControlsVisible) {
            HistogramOverlay(
                histogramData = uiState.histogramData,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 100.dp, end = 16.dp)
            )
        }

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

