# Glidovo — Final Testing & Verification Report

> **Date:** 2026-12-27 IST  
> **Application:** `Glidovo` (`com.glidovo.remote`) · **Version:** `1.0.0` (`versionCode = 1`)  
> **Toolchain:** JDK `21` | Android SDK `36.1` | AGP `9.1.1` | Gradle `9.3.1`

## 1. Automated Build, Test & Lint Results

| Gradle Task | Exit Code | Duration | Result |
|---|---:|---:|---|
| `testDebugUnitTest --no-daemon` | `0` | `2m 28s` | **PASS** — **63 / 63 passed**, `0` failed, `0` errors, `0` skipped |
| `lintDebug --no-daemon` | `0` | `1m 11s` | **PASS** — **`0` errors**, **`0` `UnusedResources`**, `18` warnings |
| `assembleDebug assembleRelease --no-daemon` | `0` | `2m 26s` | **PASS** — both APKs built cleanly (R8 minification + resource shrinking on release) |

*(Note: Roborazzi finalize task was skipped during standard `testDebugUnitTest`; all 14 Compose UI screenshot tests executed and passed in-memory. Pass `recordRoborazziDebug` to export fresh PNGs.)*

## 2. APK Output & Metadata Verification (`aapt2 dump badging`)

| Artifact | Path | Size | Package ID | Version | App Label | `INTERNET` | Bundled Licence |
|---|---|---:|---|---|---|---|---|
| **Debug APK** | `app/build/outputs/apk/debug/Glidovo-v1.0.0-debug.apk` | `57,942,407` bytes (`55.26 MB`) | `com.glidovo.remote.debug` | `1.0.0-debug` (`1`) | `Glidovo` | **Absent** | Yes |
| **Release APK (unsigned)** | `app/build/outputs/apk/release/Glidovo-v1.0.0-release-unsigned.apk` | `2,664,745` bytes (`2.54 MB`) | `com.glidovo.remote` | `1.0.0` (`1`) | `Glidovo` | **Absent** | `assets/licenses/UPSTREAM_HID_REMOTE_LICENSE.txt` (`1,116` bytes) |

## 3. Branding & Privacy Acceptance Matrix

| Requirement | Status |
|---|---|
| App name is `Glidovo` across manifest, strings, SDP, UI, and APK badging | **VERIFIED** |
| Developer is `Manjit Golconda`, Organisation is `ManjitGolconda Labs` | **VERIFIED** |
| Version retrieved dynamically from `BuildConfig.VERSION_NAME` | **VERIFIED** |
| No previous developer profile shown as Manjit Golconda's profile | **VERIFIED** |
| No active support / bug / feature / update link points to upstream | **VERIFIED** |
| No incorrect share URL remains | **VERIFIED** |
| Unconfigured external links return `null`, stay hidden, and never crash | **VERIFIED** |
| Original MIT licence preserved verbatim and accessible in-app & in APK assets | **VERIFIED** |
| Zero `INTERNET` permission in debug and release APKs | **VERIFIED** |
| Bluetooth HID descriptor, report IDs, QoS, mouse, keyboard, and air mouse code unaffected | **VERIFIED** (all unit, stress & protocol tests pass) |

## 4. Outstanding Defects & External Verification Items
- **Automated defects:** None (`0` test failures, `0` lint errors).
- **Release signing:** Requires local interactive execution of `apksigner.bat` with the developer's keystore (credentials intentionally not stored or exposed in this report).
- **Physical hardware verification (post-rebrand):** Live install, launcher icon/label check, and Windows 11 Bluetooth pairing under the new `Glidovo` (`com.glidovo.remote`) identity are pending user installation.
