# Completion gate

The exact 150-item inventory comes from the latest completion order. The [checklist](../TOOL_IMPLEMENTATION_CHECKLIST.md) shows implementation and verification progress by ID. The [verification matrix](../TOOL_VERIFICATION_REPORT.md) separates processor assertions, Android verification and missing workflows.

The final APK and AAB are deferred until the acceptance gate is met. Previously built 1.0.2 artifacts do not include the subsequent source-only completion work. Gradle compile and test tasks may create internal intermediates.

## Offline model dependencies

Offline OCR (030) has no bundled engine or language models and remains missing. Offline speech recognition (094) uses the system on-device recognizer on Android 12 or later. Offline text to speech (093) selects a system voice that reports local synthesis. Each workflow needs the appropriate installed Hindi or English language pack and compatible device engine. No speech pack is bundled or downloaded by the app. The app's model storage footprint is zero. Device language pack licensing and installed size depend on its provider and have not been measured. These workflows still need airplane-mode device verification. Camera barcode decoding uses local ZXing and does not supply OCR.

## Processor constraints

PDF output uses the Android PDFBox port. PDF inputs are limited to 64 MiB cumulatively and document operations to 500 pages. PDF split produces one PDF per page in a ZIP, capped at 100 pages. Password removal requires PDF owner access. Text extraction works on a selectable text layer. Image-only pages need the missing OCR workflow.

Media remuxing currently supports H.264 or H.265 video and AAC audio. Video trimming starts at a previous sync frame and reports the actual boundary. Codec conversion and re-encoding require further workflows.

File encryption uses salted PBKDF2-HMAC-SHA256 and AES-256-GCM with a versioned header. Encrypted input and output are capped at 32 MiB of clear data. Authentication failure discards the temporary result.

Live camera tests must exercise permission denial and approval, both scanner routes, frame decoding on physical hardware, torch availability, copy and share. Scanner payloads are displayed as text and never trigger navigation.

## Dependency references

- [CameraX release notes](https://developer.android.com/jetpack/androidx/releases/camera)
- [PDFBox-Android project and distribution](https://github.com/TomRoush/PdfBox-Android)
- [RE2/J 1.8 Maven metadata](https://central.sonatype.com/artifact/com.google.re2j/re2j)

- [Android speech recognition API](https://developer.android.com/reference/android/speech/SpeechRecognizer)
- [Android text-to-speech voice selection](https://developer.android.com/reference/android/speech/tts/TextToSpeech.Engine)
