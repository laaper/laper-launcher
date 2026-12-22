# Laper Launcher

An Android Home launcher with an iOS-inspired Liquid Glass visual style.

## Current features
- Registers as a real Android Home launcher
- Discovers installed launchable apps and displays their real icons
- Opens apps and searches the app library by name
- Live clock and date
- Favorites dock with long-press add/remove controls
- App library view
- Five built-in gradient wallpaper themes
- Custom photo wallpaper selection from the system photo picker, saved across launches
- Phone Care panel with RAM/storage overview and Android storage/battery settings shortcuts
- Saves wallpaper and favorites between launches
- Translucent glass-inspired panels
- GitHub Actions builds a debug APK on every push to `main`

## Build and install
Every push to `main` starts the Android APK workflow. You can also start it manually from the Actions tab.

After a successful run, open its Artifacts section and download **Laper-Launcher-debug**. Extract the ZIP and install the APK on an Android device. To use it as the Home app, choose Laper Launcher when Android asks which Home app to use.

## Technical details
- Application ID: `com.laper.launcher`
- Kotlin and Jetpack Compose
- Minimum Android version: Android 8.0 (API 26)
- Target SDK: 35

## In development
Custom photo wallpapers, widgets, drag-and-drop home-screen placement, app hiding, icon packs, and a properly tested release build are not implemented yet. Premium billing and advertising are not enabled in this development build.
