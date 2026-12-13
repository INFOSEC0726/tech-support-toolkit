# Build and install

Install Android SDK 36, SDK Build Tools 36.0.0 and a JDK compatible with Gradle 9.6. AGP 9.5 has a JDK 17 minimum. The verification build uses Android Studio's bundled JDK 25. Set Android Studio's SDK path or set `ANDROID_HOME` and `JAVA_HOME` before building.

From PowerShell at the project root:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:bundleRelease
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.techsupport.toolkit/.MainActivity
```

Use `--offline` when the required dependencies are already cached. The debug APK is signed with the local Android debug key. Release outputs require your own signing configuration before distribution.