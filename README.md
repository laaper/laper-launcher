# Laper Launcher

An Android Home launcher with an iOS-inspired Liquid Glass visual style.

## First MVP
- Registers as a real Android Home launcher
- Finds installed launchable apps
- Opens apps from the launcher
- Searches installed apps by name
- Gradient wallpaper and translucent glass-inspired panels
- GitHub Actions workflow builds a debug APK

## Build
Every push to `main` starts the Android APK workflow. You can also start it manually from the Actions tab.

Download the artifact named **Laper-Launcher-debug** from a successful workflow run.

## Technical details
- Application ID: `com.laper.launcher`
- Kotlin and Jetpack Compose
- Minimum Android version: Android 8.0 (API 26)
- Target SDK: 35

This is an early MVP. Widgets, real app icons, drag-and-drop layout, wallpaper picker, and premium features are planned for later updates.
