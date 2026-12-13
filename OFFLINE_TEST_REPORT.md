# Offline test report

On 12 December 2026, the revised debug APK was installed on the Pixel 7 Pro emulator running Android API 37. With airplane mode enabled and Wi-Fi off, the app launched, Standard Calculator displayed `5` for `2+3`, and Settings and About were accessible. The update area showed that Google Play could not check for updates while the calculator and browsing remained available.

The revised JVM suite passed 63 tests with zero failures. The APK declares no INTERNET permission. Google Play handles the optional store update check independently.

Android engine results appear in the tool verification matrix. Full device, codec, accessibility, and per-tool export verification remain pending.

The four Android processors were verified offline in three instrumentation tests. A synthetic two-page PDF was counted and its blue second page rendered. A compressed JPEG was reopened at its expected dimensions, and a PNG extracted from a generated MP4 was decoded. Invalid page, quality and timestamp values were rejected.

The calculator result was also saved through Android's system document picker. The exported Downloads/toolkit-result.txt file contained the expected value 5.

The installed 1.0.2 image resizer also opened the synthetic source, exported a PNG through the system document picker, and the pulled file reopened at exactly 512 × 512 pixels.
