# TECH SUPPORT Toolkit contributor and agent guide

## Project and boundaries

TECH SUPPORT Toolkit is an offline-first Android utility collection. The package is `com.techsupport.toolkit`. Preserve the package, Gradle version fields, and signing setup unless an authorized release task explicitly changes them. Release publication, GitHub visibility changes, and project licensing each require explicit owner approval.

## Architecture and stack

This is a single Android Gradle module using Kotlin, Jetpack Compose, Material 3, coroutines and the Android SDK. Gradle Wrapper pins the Gradle distribution. `Tools.kt` composes registered tools, `ToolRegistry.kt` defines routes and evidence categories, and `MainActivity.kt` owns navigation and local preferences. Tool screens dispatch work to local processors. CameraX and ZXing provide scanning. PDFBox-Android handles PDF editing, while Android media and document APIs handle supported file workflows. Play Core handles update checks independently of tool processing.

| Path | Purpose |
| --- | --- |
| `app/src/main/java/com/techsupport/toolkit/` | Compose screens, registry, processors and platform adapters |
| `app/src/main/res/` | Themes, official icon resources and scoped FileProvider paths |
| `app/src/test/` | JVM processor and policy assertions |
| `app/src/androidTest/` | Android fixture tests |
| `docs/` | Architecture, challenge material, capture indexes and evidence |
| `gradle/wrapper/` | Pinned Gradle bootstrap |

## Workflow and commands

Read the affected tool, tests and verification row before editing. Use stable mandatory IDs and a unique route. Reuse the existing picker, dispatcher, storage and result components when their behavior fits. Keep changes small and commits focused. Verify with the Gradle wrapper and record the exact command and outcome.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
.\gradlew.bat :app:compileDebugAndroidTestKotlin
.\gradlew.bat :app:connectedDebugAndroidTest
```

Use `./gradlew` on Unix-like systems. The connected command requires a running emulator or attached device. Add `--offline` only when dependencies are cached. Verify permission, lifecycle, navigation and exported files on Android where applicable. Keep signed release material out of the checkout.

## Implementation standards

- Use readable Kotlin, typed states and bounded inputs. Separate UI state from actual processing within the existing module.
- Keep blocking I/O and expensive processing off the main dispatcher. Preserve cancellation and remove partial temporary results.
- Use the Storage Access Framework for user-selected documents. Use scoped content URIs for sharing and close streams, camera frames and codecs.
- Ask for camera or microphone permission only when its feature starts. Keep image-based scanning usable without camera permission. Display decoded payloads as text and require explicit user action to copy or share.
- Keep credentials, keystores, test account details and private screenshots out of commits and logs. Use synthetic fixtures. Keep Android backup disabled for locally stored preferences and notes.
- Retain English and Hindi labels, dark and light themes, scalable text, accessible descriptions, and official vector artwork. Check layout with long translations and larger font scales.
- Validate format and range errors, distinguish permission failures from unsupported inputs, and report processing failures with a useful recovery message. Avoid disclosing document contents or passwords.
- Pin dependency versions, use declared Maven repositories, review licenses and transitive permissions, and record why a dependency is needed.
- Preserve the Play update flow as an independent integration. Local policy and sideload tests cannot validate Play delivery.

## Definition of done

A tool change has a genuine processor, registered route and usable input/output workflow. Relevant positive and negative tests pass, output files reopen, affected device paths are exercised, and the verification matrix reflects the evidence level. A contribution includes focused code, documentation updates, a reviewable commit, and a clean secrets scan. See [contribution guide](CONTRIBUTING.md) and [security policy](SECURITY.md).
