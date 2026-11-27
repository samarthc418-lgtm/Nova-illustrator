# NOVA VECTOR

**NOVA VECTOR — A Professional Mobile Vector Design Studio.**  
Published by **Samarth Chougule**.

A GitHub-ready native Android project (Java) with a working vector-editor foundation.

## Build on GitHub (phone-friendly)

1. Create a new GitHub repository.
2. Extract `NOVA_VECTOR_ADVANCED_PROJECT.zip` on your device.
3. Upload **all extracted files and folders** to the repository root. Keep the `.github` folder.
4. Commit to `main` (or `master`).
5. Open **Actions** → **NOVA VECTOR Android Build**.
6. When the workflow finishes, open the run and download **NOVA-VECTOR-debug-apk** from Artifacts.
7. Extract the artifact ZIP and install the APK on your Android device.

The workflow builds a debug APK with JDK 17 and Android SDK. For signed releases, add these GitHub Actions repository secrets: `ANDROID_KEYSTORE_BASE64` (base64-encoded keystore file), `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`. The workflow then builds and uploads a signed release APK. Never commit your keystore or passwords.

## Current working editor foundation

- Native Android app, minimum Android 6.0 (API 23)
- Dark editor workspace and artboard/grid
- Rectangle, ellipse, line, freehand path, text insertion
- Touch selection and drag-to-move
- Object color selection
- Undo/redo, delete, clear
- Basic object/layer listing and add-layer action
- Save project JSON to app-specific storage
- Export artboard to PNG using Android document picker
- Branding and publisher credit

## Engineering scope and limitations

This is an initial functional editor foundation, **not a completed Illustrator-class product**. Advanced features in the master specification—including full Bezier node editing, path boolean operations, pressure-sensitive/custom brush engines, rich typography/font import, mesh gradients, complete blend modes/effects, SVG/PDF import, editable project reopening, multi-artboard workflows, and complete layer/group management—are not implemented in this version. They require additional development and testing. The interface does not expose nonfunctional placeholder controls for those features.

## Project layout

```text
.
├── .github/workflows/build-apk.yml
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       └── java/com/nova/vector/MainActivity.java
├── build.gradle
├── gradle.properties
├── settings.gradle
└── README.md
```

## Local build

Requires JDK 17, Android SDK Platform 35, and Gradle 8.9:

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.
