package com.superzen.camera.domain.model

/**
 * Represents a physical camera lens with its characteristics
 */
data class CameraLens(
    val id: String,
    val displayName: String,
    val zoomFactor: Float,
    val focalLength: Float? = null,
    val isPhysicalLens: Boolean = true,
    val lensFacing: Int // CameraCharacteristics.LENS_FACING_BACK or FRONT
)

/**
 * Camera modes
 */
enum class CameraMode {
    PHOTO,
    VIDEO,
    PRO,
    SCAN,
    NIGHT
}

/**
 * Flash modes
 */
enum class FlashMode {
    OFF,
    ON,
    AUTO
}

/**
 * Video quality settings
 */
data class VideoQuality(
    val width: Int,
    val height: Int,
    val fps: Int,
    val codec: VideoCodec
)

enum class VideoCodec {
    H264,
    H265
}

/**
 * Pro mode settings
 */
data class ProSettings(
    val iso: Int? = null,              // null = auto
    val shutterSpeed: Long? = null,     // nanoseconds, null = auto
    val focusDistance: Float? = null,   // 0.0 to 1.0, null = auto
    val whiteBalanceTemp: Int? = null,  // Kelvin, null = auto
    val whiteBalanceTint: Int? = null,   // null = auto
    val aperture: Float? = null         // f-number, null = auto
)

/**
 * Camera capabilities for a specific lens
 */
data class CameraCapabilities(
    val lensId: String,
    val supportedIsoRange: IntRange?,
    val supportedExposureTimeRange: LongRange?,
    val supportedFocusRange: ClosedFloatingPointRange<Float>?,
    val supportedApertures: List<Float>?, // Available f-numbers
    val supportsManualControl: Boolean,
    val supportsRaw: Boolean,
    val supportsHdr10Plus: Boolean,
    val supportedVideoQualities: List<VideoQuality>
)
