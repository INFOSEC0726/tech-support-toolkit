# Build and install

Install Android SDK 36, SDK Build Tools 36.0.0 and a JDK compatible with Gradle 9.6. AGP 9.5 has a JDK 17 minimum. The verification build uses Android Studio's bundled JDK 25. Set Android Studio's SDK path or set `ANDROID_HOME` and `JAVA_HOME` before building.

From PowerShell at the project root:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:bundleRelease
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.techsupport.toolkit/.MainActivity
```

Use `--offline` when the required dependencies are already cached. The debug APK is signed with the local Android debug key. Release outputs require your own signing configuration before distribution.
## Challenge preview download

Download the [1.0.2 debug-signed APK](https://github.com/INFOSEC0726/tech-support-toolkit/releases/tag/codex-preview-v1.0.2) on an API 26 or newer test device. To install over ADB, use `adb install -r tech-support-toolkit-1.0.2-debug.apk`. Use a device or emulator without a differently signed copy of the package. The release page provides its SHA-256. The APK is a GitHub challenge preview and is separate from the Play distribution.
