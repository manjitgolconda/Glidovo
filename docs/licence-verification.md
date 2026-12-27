# Glidovo — Licence Verification Report

> **Date:** 2026-12-27 IST

## Compliance Status: **PASS**

| Check | Status | Evidence |
|---|---|---|
| Root `LICENSE` preserved verbatim | **PASS** | `d:\AirLink\LICENSE` untouched — retains `Copyright (c) 2026 Prajwal A B (github.com/prajwal032004)` and full MIT License text |
| Upstream MIT licence bundled inside APK | **PASS** | `app/src/main/assets/licenses/UPSTREAM_HID_REMOTE_LICENSE.txt` (verified verbatim copy & automated test) |
| Separate copyright for original modifications | **PASS** | `NOTICE` file + `AppInfo.COPYRIGHT_NOTICE` (`Copyright © 2026 Manjit Golconda — ManjitGolconda Labs`) |
| In-app Open-Source Licences screen | **PASS** | **Settings → About → Open-Source Licences** (also in **More**) displays Glidovo copyright, **Original Project Acknowledgements** (`HID Remote`, `Prajwal A B`, `https://github.com/prajwal032004/hid-remote`, `MIT License`), verbatim MIT text loaded from APK assets, and Apache 2.0 library notices |
| In-app Credits screen | **PASS** | **Settings → About → Credits** credits both Manjit Golconda / ManjitGolconda Labs and upstream `HID Remote` (`Prajwal A B`) |
| No false authorship claim | **PASS** | Original MIT copyright and upstream repository remain clearly attributed in legal screens and docs; never presented as Manjit Golconda's profile |

## Third-Party Runtime Dependencies (Apache License 2.0)
- AndroidX Core KTX, Activity Compose, Lifecycle Runtime/ViewModel Compose
- Jetpack Compose BOM, UI, Graphics, Material 3, Material Icons Core & Extended
- Kotlin Standard Library & Kotlinx Coroutines Android

*(Test-only dependencies: JUnit 4 [EPL], AndroidX Test/Espresso [Apache 2.0], Robolectric [MIT], Roborazzi [Apache 2.0].)*
