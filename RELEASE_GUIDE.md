# 📦 Release Guide - SuperZen Camera App

## Current Release: v1.0.0

### ✅ Tag Created and Pushed
A git tag `v1.0.0` has been created and pushed to GitHub.

## 🚀 How to Create a GitHub Release with APK

### Option 1: Via GitHub Web Interface (RECOMMENDED)

1. **Go to your repository**: https://github.com/OXeroSevyn/SuperZen

2. **Navigate to Releases**:
   - Click on "Releases" in the right sidebar
   - Or go to: https://github.com/OXeroSevyn/SuperZen/releases

3. **Create New Release**:
   - Click "Draft a new release"
   - Select tag: `v1.0.0`
   - Release title: `SuperZen v1.0.0 - Simplified UI`
   - Description:
     ```
     ## 🎉 SuperZen Camera v1.0.0
     
     ### ✨ Features
     - Clean, simplified UI (removed glass effects)
     - Fixed camera initialization bug
     - Photo capture with multiple lenses
     - Video recording
     - Pro mode with manual controls
     - QR/Barcode scanner
     - Document scanner
     
     ### 🐛 Bug Fixes
     - Fixed camera preview not showing on app start
     - Improved permission handling
     
     ### 📱 Installation
     Download the APK below and install on your Android device.
     ```

4. **Upload APK**:
   - Drag and drop `SuperZen-v1.0.0.apk` from your project folder
   - Or click "Attach binaries" and select the file
   - Location: `c:\Subham\aiappsnew\SuperZen\SuperZen-v1.0.0.apk`

5. **Publish**:
   - Click "Publish release"

### Option 2: Via GitHub CLI (if installed)

```bash
gh release create v1.0.0 SuperZen-v1.0.0.apk \
  --title "SuperZen v1.0.0 - Simplified UI" \
  --notes "Clean camera app with simplified UI and bug fixes"
```

## 📍 APK Location

The release APK is located at:
```
c:\Subham\aiappsnew\SuperZen\SuperZen-v1.0.0.apk
```

## ⚠️ Why NOT Add APK to Git Directly?

### Problems with APKs in Git:
1. **Large file size** (10-50+ MB) bloats repository
2. **Binary files** don't compress well in Git
3. **Every version** is stored forever, making repo huge
4. **Slow cloning** and pulling for everyone
5. **Not designed** for binary file versioning

### Better Alternatives:
✅ **GitHub Releases** - Upload APKs as release assets (RECOMMENDED)
✅ **Git LFS** - Large File Storage for binaries
✅ **Separate branch** - Create a `releases` branch just for APKs
✅ **External hosting** - Use Google Drive, Dropbox, or Firebase App Distribution

## 🔄 Future Releases

When you want to create a new release:

1. **Build the APK**:
   ```bash
   ./gradlew assembleDebug
   # or for release:
   ./gradlew assembleRelease
   ```

2. **Create and push tag**:
   ```bash
   git tag -a v1.1.0 -m "Version 1.1.0 - Description"
   git push origin v1.1.0
   ```

3. **Copy APK**:
   ```bash
   Copy-Item "app\build\outputs\apk\debug\app-debug.apk" -Destination "SuperZen-v1.1.0.apk"
   ```

4. **Create GitHub Release** and upload the APK

## 📊 Version History

- **v1.0.0** (2025-12-06): Initial release with simplified UI and camera fixes

---

**Note**: The APK file `SuperZen-v1.0.0.apk` is ready in your project folder for upload to GitHub Releases!
