# AirLink — Final Test & Verification Report

> **Date**: 2026-12-27 IST (`2026-12-26T20:28Z`)  
> **Branch**: `feature/airlink-development`  
> **JDK**: OpenJDK `21.0.13.1 LTS` | **SDK**: Android `36.1` | **Gradle**: `9.3.1`

---

## 1. Build & Quality Gates

| Task | Exit Code | Time | Result | Artifact / Detail |
|---|---:|---:|---|---|
| `assembleDebug` | `0` | `76.7s` | **PASS** | `app/build/outputs/apk/debug/app-debug.apk` (`58,022,179` bytes / `55.33 MB`) |
| `assembleRelease` (unsigned R8) | `0` | `205.0s` | **PASS** | `app/build/outputs/apk/release/app-release-unsigned.apk` (`2,421,296` bytes / `2.31 MB`) |
| `testDebugUnitTest` | `0` | `122.9s` | **PASS** | **54 / 54 passed, 0 failed, 0 errors, 0 skipped** |
| `lintDebug` | `0` | `98.4s` | **PASS** | **0 errors**, **0 `UnusedResources`**, 17 dependency-version warnings only |

### Baseline Comparison (`upstream-baseline` `041413f` → AirLink M5)
| Metric | Upstream `hid-remote` | AirLink | Delta |
|---|---:|---:|---|
| `lintDebug` Errors | `2` | **`0`** | Fixed (`KI-001`, `KI-002`) |
| `lintDebug` Warnings | `71` (52 unused strings) | **`17`** (version hints only) | `-54` warnings |
| Release APK Size | `2,393,118` bytes (`2.28 MB`) | **`2,421,296` bytes (`2.31 MB`)** | `+28 KB` (`+1.17%`) |
| Unit / Stress / UI Tests | `36` | **`54`** | `+18` tests |
| `INTERNET` Permission | None | **None** | Verified by automated test |

---

## 2. Test Suite Breakdown (54 / 54 Passed)

| Suite | Tests | Failures | Errors | Skipped | Time (s) | Scope |
|---|---:|---:|---:|---:|---:|---|
| `AirLinkUiScreenshotTest` | 11 | 0 | 0 | 0 | 45.256 | Welcome, Touchpad, Keyboard, Full Keyboard, Media+Timer, Settings, Air Mouse, Diagnostics, Gestures, Shortcuts, More |
| `ExampleRobolectricTest` | 1 | 0 | 0 | 0 | 9.741 | App name `"AirLink"` resource check |
| `GestureEngineTest` | 6 | 0 | 0 | 0 | 0.014 | Instant tap, double tap, palm reject, multi-finger lift safety, pinch zoom, 3/4-finger swipes |
| `GyroPointerV2Test` | 7 | 0 | 0 | 0 | 0.021 | Dead zone, axes, residuals, calibration, 8 Hz tremor filter (One Euro & EMA vs raw), 4 rotations, NaN/gap |
| `HidReportSenderAndBenchmarkTest` | 2 | 0 | 0 | 0 | 0.357 | Dual-lane click preemption w/ key-up guard + 10k-frame benchmark |
| `HidReportsTest` | 9 | 0 | 0 | 0 | 0.017 | Descriptor validation, chunk splitting, diagonal preservation, zero-alloc `encode*Into` |
| `PointerAcceleratorV2Test` | 10 | 0 | 0 | 0 | 0.037 | Sub-count accumulation, rate independence, X/Y sens, modes, profiles, dead zone, NaN safety, scroll, TextDiff, HostOs |
| `SettingsRepositoryTest` | 1 | 0 | 0 | 0 | 0.323 | Full AirLink settings persistence round-trip & reset retention rules |
| `StressAndProtocolTest` | 7 | 0 | 0 | 0 | 1.479 | 10k×4 profiles, 1k clicks, 100 reconnects, 6k-char queue pressure, concurrent transitions, AES-256-GCM + SequenceTracker, NO-`INTERNET` manifest check |
| **TOTAL** | **54** | **0** | **0** | **0** | **57.245** | **100% PASS** |

---

## 3. Simulation vs Hardware Verification Matrix
- **Automated JVM / Robolectric / Stress / Screenshot / Crypto / Privacy**: **`VERIFIED`**
- **Physical Nothing Phone (2) ↔ Lenovo 82K1 Windows 11 BT pairing, sleep/wake, rotation, battery, 240 fps glass-to-cursor latency**: **`IMPLEMENTED — HARDWARE VERIFICATION PENDING`** (no Android device attached via ADB on build host)
- **Windows C# Receiver `.exe` compilation**: **`BLOCKED`** (`.NET` SDK CLI absent on host; complete C# source provided under `windows-receiver/`)


---

## 4. Physical Device Verification — Nothing Phone (2) (`a6da1b27`)

- **Device**: `Nothing AIN065` (`product:PongIND`, `device:Pong`)
- **OS / SDK**: Android 16 (SDK 36), Nothing OS `B4.1-261014-1615`
- **Display**: `1080×2412` @ `120.0 Hz` (`60 / 90 / 120 Hz` modes)
- **Gyroscope**: `STMicro lsm6dso Gyroscope Non-wakeup` (verified present)

### Executed On-Device Checks
| Check | Result | Exact Evidence |
|---|---|---|
| `adb install -r app-debug.apk` | **PASS** | `Performing Streamed Install → Success` |
| `connectedDebugAndroidTest` | **PASS** | `1/1 passed` on `AIN065 - 16` (`BUILD SUCCESSFUL in 1m 47s`) |
| Cold Launch (`am start -W`) | **PASS** | `615 ms` (`WaitTime: 616 ms`) initial run; `740 ms` post-test reinstall; zero crashes |
| Bluetooth HID Profile Registration | **VERIFIED** | `BluetoothHidManager: HID Device profile proxy connected` → `onAppStatusChanged: registered=true` (`45 ms`) |
| 120 Hz Touchpad Swipes (`gfxinfo`, 290 frames) | **VERIFIED** | P50 `7 ms`, P90 `11 ms`, P95 `15 ms`, P99 `30 ms`, Janky `7/290 (2.41%)`, Missed Vsync `4` |
| Memory (`meminfo`, debug APK) | **VERIFIED** | `Java Heap: 12.92 MB`, `Native Heap: 14.15 MB`, `TOTAL PSS: 109.93 MB` |
| Paired Windows 11 Live Cursor / E2E Latency | **PENDING USER PAIRING** | Lenovo PC not yet bonded on phone; AirLink is installed and open on phone screen |
