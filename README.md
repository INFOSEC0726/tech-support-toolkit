<p align="center"><img src="Icon.png" alt="Official TECH SUPPORT Toolkit logo" width="136"></p>

# TECH SUPPORT Toolkit

**Always ready to help you.**

An offline-first Android utility collection from **TECH SUPPORT**. It brings everyday document, image, file, developer and calculation tasks into a single app.

## Why it exists

A simple task such as compressing an image or splitting a file often sends users through multiple apps or upload forms. Toolkit runs supported processing on the device and uses Android’s document picker when the user chooses to import or export a file.

## What works today

The source registers **115 tools**. **100 have passing processor evidence**. The [categorized catalog](docs/TOOLS.md#tools-with-passing-processor-evidence) lists every one, and the [150-item verification matrix](TOOL_VERIFICATION_REPORT.md) identifies the 15 implemented routes needing further verification and 35 missing routes. Processor evidence includes JVM assertions and earlier Android output checks. Device coverage varies by tool. The supplied logo contains a 150+ graphic; the inventory above reports the actual source and verification counts.

- PDF merge, split, page editing, metadata editing and password protection.
- Image transforms, ZIP/GZIP creation, file comparison, authenticated encryption and checksum-verified split/join.
- Text utilities, calculators, unit conversions and developer tools such as JSON and regex evaluation.
- QR and barcode image generation with round-trip tests. Decoder tests cover seven formats. Camera, torch and image-picker workflows still need Android acceptance testing.
- English and Hindi interfaces, light and dark themes, favourites and recent tools. Play In-App Updates are separate from local processing.

## Stack and architecture

Kotlin, Jetpack Compose, Material 3, Android Storage Access Framework, CameraX, ZXing, PDFBox-Android, Gson, RE2/J, Play In-App Updates and Gradle Kotlin DSL. A single Android module routes from the tool registry to Compose workspaces and local processors. [Architecture](docs/ARCHITECTURE.md)

Camera and microphone access are requested when the relevant tool starts. The source manifest declares no Internet permission. Shared exports use scoped content URIs, Android backup is disabled, and AES-GCM protects the dedicated encryption outputs. [Security](SECURITY.md) · [Privacy](PRIVACY.md)

## Install and build

Use Android Studio with SDK 36 and Android Gradle Plugin 9.5.1-compatible Java. The project uses Gradle 9.6.0 and targets Android 16, with Android 8.0 as the minimum. The verification environment uses Android Studio’s bundled JDK. Set `ANDROID_HOME` or configure the SDK in Android Studio. A first build may download dependencies.

```bash
git clone https://github.com/INFOSEC0726/tech-support-toolkit.git
cd tech-support-toolkit
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use `.\gradlew.bat`. Download the [runnable debug-signed challenge preview](https://github.com/INFOSEC0726/tech-support-toolkit/releases/tag/codex-preview-v1.0.2) for a test device or emulator. A differently signed installation of the same package needs a separate test device or profile. [Build guide](BUILD_INSTRUCTIONS.md) · [Test report](docs/TEST_REPORT.md)

## App screenshots

The images show the earlier emulator build, version 1.0.2.

| Dashboard | ZIP workspace | Image resize |
| --- | --- | --- |
| <img src="docs/screenshots/1.0.2/dashboard-light.png" alt="Dashboard" width="210"> | <img src="docs/screenshots/1.0.2/zip-result.png" alt="ZIP result" width="210"> | <img src="docs/screenshots/1.0.2/image-resized-result.png" alt="Image resize result" width="210"> |

## Build with Codex

OpenAI Codex contributed to the Kotlin processors, Compose workflows, test fixtures, emulator checks and project documentation. The roadmap prioritizes hardware scanner and speech validation, remaining media and PDF tools, offline OCR, and Play-managed update verification. [Challenge submission draft and 80-second demo script](docs/CHALLENGE_SUBMISSION.md)

Prepared for the **OpenAI × GeeksforGeeks Build with Codex Challenge**.

**TECH SUPPORT** · Founder & CEO **Sonpal Singh** · Established **7 October 2024**
[techsupportedu.in](https://techsupportedu.in) · [info@techsupportedu.in](mailto:info@techsupportedu.in)
