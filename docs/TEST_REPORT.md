# Submission QA report

Verified 13 December 2026. Package `com.techsupport.toolkit`, version 1.0.2 (3), min SDK 26 and target SDK 36. The package, version and signing configuration were preserved.

| Check | Actual evidence |
| --- | --- |
| JVM | **90 passed, 0 failures**. Includes processor fixtures, QR and barcode decoding for seven requested formats, and four Play update policy tests. |
| Android instrumentation | **9 passed** on the Pixel 7 Pro API 37 emulator in airplane mode with Wi-Fi disabled. Includes PDF text extraction, image transformations, real media fixture processing, and QR/Code 128 PNG input through the scanner image processor. |
| App startup | The verified APK installed and cold-launched on the emulator. The dashboard displayed 100 tested engines. |
| Android lint | Passed with zero errors and 51 SARIF findings. The Android API 30 haptic warning disappeared after adding an API 26–29 fallback. The initial offline lint attempt lacked a cached dependency. The online retry resolved it. |
| Debug build | Both debug APKs assembled. The app APK passed signature verification and its anonymous GitHub download matched the tested file. |
| Prior device UX evidence | ZIP and resized PNG exports reopened with expected contents in earlier emulator UI tests. |
| CI | The first runner lacked SDK tooling. A follow-up commit provisions the SDK. The repaired [PR run](https://github.com/INFOSEC0726/tech-support-toolkit/actions/runs/49133678346) passed on a clean runner and uploaded both the APK and test/lint artifacts. |

Source for the tested preview APK: `affd4a91ac1d3bd7e406ffe2d7221473f2f8687c`. [Public release and installation notes](https://github.com/INFOSEC0726/tech-support-toolkit/releases/tag/codex-preview-v1.0.2).

```text
SHA-256  240f3f85d8364f68c75142911b7bb5e6af520c015374f9150f4b94487db24d59
Bytes    22245297
```

## Security and privacy

- The staged index and reachable Git history were scanned for common credential forms, private key markers and sensitive filenames. No matches were found in the publication scan. The local `Key` file is excluded. Scoped scans have limited detection coverage.
- Source declares camera and microphone permissions for opt-in workflows. Camera and microphone hardware are optional features. No Internet permission is declared in the source manifest. The app disables backup and shares through a non-exported cache-scoped FileProvider.
- Lint flagged trust managers in the transitive Bouncy Castle 1.72 JAR. The app source review found no application trust-manager implementation. Dependency advisory and reachability review remain production follow-up.
- No historical commits predate the source import in the available checkout. The scan covers reachable history from that import.

## Remaining device evidence

Live camera, torch, settings and permission transitions still need representative hardware. Android image decoding is covered by instrumentation; the operating-system picker flow still needs a manual acceptance run. On-device speech needs the required language pack. Play policy tests passed; real update delivery, installation and restart need authorization and a Play-distributed build pair. See [the existing Play update test report](../PLAY_UPDATE_TEST_REPORT.md).
