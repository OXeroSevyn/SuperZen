# SuperZen 📸

A professional native Android camera application with **Modern Minimalist** UI design.

## 🎯 Project Overview

- **Language**: Kotlin
- **JDK**: Java 21
- **Min SDK**: 26 (Android 8.0)
- **Target SDK**: 34
- **Architecture**: MVVM with Clean Architecture
- **DI**: Hilt
- **UI**: Jetpack Compose (Material3)
- **Design System**: Modern Minimalist (Clean, High Contrast)

## ✨ Features

### Camera Capabilities
- 📷 **Multi-Lens Support**: Dynamic lens switching (0.5x, 1x, 5x, 10x)
- 🎥 **Video Recording**: H.264 (AVC) and H.265 (HEVC) support
- 🎬 **Quality Options**: 720p, 1080p, 4K @ 24/30/60 FPS
- 🌈 **HDR10+ Support**: 10-bit HDR video (on supported devices)

### Pro Mode
- 🎚️ **Manual ISO** control
- ⏱️ **Shutter Speed** adjustment
- 🎯 **Manual Focus** distance
- 🌡️ **White Balance**: Temperature and Tint sliders
- 📊 **Real-time RGB Histogram**

### AI Features (Google ML Kit)
- 📱 **QR/Barcode Scanner**: Auto-detect and overlay bounding boxes
- 📄 **Document Scanner**: Integrated ML Kit document scanning
- 🌙 **Night Mode**: Enhanced low-light photography

### UI Design
- 💎 **Minimalist Theme**: Clean, distraction-free controls with high contrast
- 🎨 **Accent Colors**: Gold, Cyan, Magenta
- 🌑 **Dark Mode First**: Optimized for OLED displays
- ⚡ **Physics-based Animations**: Spring animations, not linear tweens
- 🏝️ **Floating Island UI**: Clean, distraction-free interface

## 📂 Project Structure

```
app/src/main/kotlin/com/superzen/camera/
├── data/
│   └── repository/
│       └── CameraRepository.kt          # CameraX + Camera2 Interop
├── domain/
│   ├── model/
│   │   └── CameraModels.kt              # Domain models
│   └── repository/
│       └── ICameraRepository.kt         # Repository interface
├── di/
│   └── RepositoryModule.kt              # Hilt DI module
└── presentation/
    ├── theme/
    │   ├── Color.kt
    │   ├── Theme.kt
    │   └── Type.kt
    └── MainActivity.kt
```

## 🔧 Development Phases

### Phase 1: COMPLETE ✅

**Build Configuration & Camera Engine**
- ✅ `libs.versions.toml` with all dependencies
- ✅ `build.gradle.kts` with Java 21 support
- ✅ CameraRepository with Camera2 Interop
- ✅ Physical lens detection
- ✅ Pro mode infrastructure (ISO, Shutter, Focus)
- ✅ Video recording with H.264/H.265
- ✅ HDR10+ detection
- ✅ Domain models & architecture

### Phase 2: COMPLETE ✅

**Liquid Glass UI Components**
- ✅ `GlassOverlay` - Core glassmorphism component with blur
- ✅ `LensSwitcher` - Animated circular lens buttons
- ✅ `ProControls` - Slide-out panel with sliders
- ✅ `ModeSelector` - Floating island mode switcher
- ✅ `CameraControls` - Shutter, flash, gallery buttons
- ✅ `CameraPreview` - Viewfinder wrapper
- ✅ `CameraScreen` - Complete UI assembly
- ✅ Spring-based physics animations throughout
- ✅ Accent color theming system

### Phase 3: COMPLETE ✅

**View Model & Logic**
- ✅ `CameraViewModel` with state management
- ✅ Connect UI to repository
- ✅ Permissions handling with Accompanist
- ✅ Live camera preview
- ✅ Photo/video capture implementation

### Phase 4: COMPLETE ✅

**ML & Advanced Features**
- ✅ QR/Barcode scanning with overlay
- ✅ Document scanner integration
- ✅ Video recording UI
- ✅ Night mode implementation
- ✅ Real-time histogram

### Phase 5: COMPLETE ✅

**Refinement & UI Simplification**
- ✅ Simplified UI (Moved away from Glassmorphism)
- ✅ Improved Animations (Lens switching, Shutter)
- ✅ Performance Optimizations

## 🛠️ Technical Highlights

### Camera2 Interop Strategy
```kotlin
// Detect physical lenses
val physicalCameras = characteristics.physicalCameraIds
for (physicalId in physicalCameras) {
    val focalLength = getFocalLength(physicalId)
    // Map to zoom factors: <24mm = 0.5x, <50mm = 1x, etc.
}

// Pro controls via Camera2Interop
val camera2Interop = Camera2Interop.Extender(imageCaptureBuilder)
camera2Interop.setCaptureRequestOption(
    CaptureRequest.SENSOR_SENSITIVITY, isoValue
)
```

### HDR10+ Detection
```kotlin
val dynamicRangeProfiles = characteristics.get(
    CameraCharacteristics.REQUEST_AVAILABLE_DYNAMIC_RANGE_PROFILES
)
val supportsHdr10Plus = dynamicRangeProfiles?.supportedProfiles
    ?.contains(DynamicRangeProfiles.HDR10_PLUS) == true
```

## 📸 Lens Detection Logic

The app intelligently detects physical camera lenses:

| Focal Length | Label | Zoom Factor | Type |
|--------------|-------|-------------|------|
| < 24mm | 0.5x | 0.5 | Ultra-wide |
| 24-50mm | 1x | 1.0 | Wide |
| 50-100mm | 5x | 5.0 | Telephoto |
| > 100mm | 10x | 10.0 | Super Tele |

## 📋 Requirements

- Android Studio Ladybug or newer
- Android SDK 34
- JDK 21
- Physical Android device with Camera2 API support

## 🔐 Permissions

```xml
<uses-permission android:name="android.permission.CAMERA" />
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
<uses-permission android:name="android.permission.READ_MEDIA_VIDEO" />
```

## 📄 License

This project is a demonstration of advanced Android camera development.

---

**Built with ❤️ using Jetpack Compose & CameraX**
