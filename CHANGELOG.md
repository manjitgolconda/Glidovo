# Changelog

## v1.0.0 — First public release

**Download:** `HID-Remote-v1.0.0.apk` (2.3 MB · Android 9+)

### ✨ Highlights
- **Air mouse** — wave your phone like a laser pointer; the gyroscope moves the cursor. Tap the pad to click. Adjustable speed in Settings.
- **Snippets** — save phrases you type often (emails, addresses, commands) and send them with one tap from the keyboard's *Type* tab.
- **Welcome screen** — a first-run guide that explains the app and sets up the Bluetooth permission.
- **About & links** — author credit, source code, update check, bug reports and one-tap sharing.

### 🖱️ Everything else in the box
- Precision touchpad: velocity-based acceleration, tap / two-finger / three-finger clicks, momentum scrolling, tap-and-drag, drag lock, three-finger swipes.
- Compact keyboard (Keys, Fn, Shortcuts, Type tabs) and a full landscape keyboard with an optional side touchpad.
- Sticky modifiers (tap = one-shot, long-press = lock), live typing with IME corrections, type-the-clipboard.
- Media & TV remote: D-pad, Home/Back/Menu, volume, playback, brightness and a presentation clicker.
- Shortcuts that adapt to Windows, macOS, Linux and Android TV.
- Auto-reconnect, six accent colours, pure-black AMOLED mode, left-handed buttons, haptics.

### 🔒 Privacy & size
- Removed every unused library inherited from the project template (Firebase, Room, Retrofit, OkHttp, Moshi). The app **no longer requests the INTERNET permission**.
- R8 code + resource shrinking: the APK is **2.3 MB**.

### Verify your download
```
SHA-256  de15d16abe8d961f68dd0b4484c43f76c00544f39a5eadcf14f3741bda3e5000
Signer   CN=Prajwal A B, OU=HID Remote, O=prajwal032004
```


---

## AirLink M2 — Phases 2–6 (2026-12-27 IST / 2026-12-26T20:10Z)

Branch: `feature/airlink-development` (from `upstream-baseline` `041413f`).

### Added / Changed
- **Rebrand & Modularization (`com.manjit.airlink`)**:
  - Updated `settings.gradle.kts` (`AirLink`), `app/build.gradle.kts` (`applicationId = "com.manjit.airlink"`, `versionCode = 2`), `AndroidManifest.xml` (`allowBackup="false"`, removed redundant activity label, confirmed **zero `INTERNET` permission**).
  - Created original Nothing-inspired adaptive & monochrome launcher icon (`ic_launcher_background/foreground/monochrome.xml`), moved icons to `res/mipmap-anydpi/` (fixing `ObsoleteSdkInt` and broken `<monochrome>` ref), added `Theme.AirLink` AMOLED `#000000` splash background, cleaned `strings.xml` & `colors.xml` (removed all 52 `UnusedResources` warnings).
  - Reorganized source into `core/{bluetooth,hid,input,gesture,sensors,performance,settings}`, `features/{airmouse,devices,keyboard,media,settings,touchpad}`, `ui/{components,navigation,theme}`, and `viewmodel/AirLinkViewModel.kt`.
- **Phase 2 Performance Instrumentation**:
  - Added `core/performance/PerformanceMetrics.kt` (monotonic `System.nanoTime()` ring buffers, P50/P95/P99 µs stats, queue depth, drop/retry/coalesce counters).
  - Authored `docs/13-performance-baseline.md`, `docs/14-latency-analysis.md`, `docs/15-optimisation-roadmap.md`.
- **Phase 4 High-Performance Mouse & Dual-Lane HID Engine**:
  - Upgraded `HidReportSender` with dual-lane queue (`urgentOps` preempts bulk `typeKeys()` with `bulkKeyActive` key-up safety), `cancelTyping()`, `MAX_BULK_OPS = 4096`, zero-alloc scratch buffers (`encode*Into` / `forEachMotionChunk`), configurable `motionIntervalMs`, and removed trailing retry sleep.
  - Added `PerformanceProfile` (`BALANCED`, `ULTRA_RESPONSIVE`, `PRECISION`, `BATTERY_SAVER`), `PointerMode`, `SmoothingMode`, independent X/Y sensitivity, adjustable dead zone, and `NaN`/Inf safety to `PointerAccelerator`.
  - Preserved `HidConstants.HID_REPORT_DESCRIPTOR` byte-identical; added Numpad keycode constants (`0x53`–`0x63`).
- **Phase 5 Deterministic GestureEngine**:
  - Extracted pure Kotlin `core/gesture/GestureEngine.kt` with instant tap when `tapToDrag` off / `doubleTapWindowMs == 0`, configurable double-tap & long-press windows, 2-finger pinch-to-zoom, 3/4-finger swipes & taps, palm-rejection flag support, and multi-finger safety.
  - Fixed `KI-002` (`WrongConstant` lint error) via `InputDevice.SOURCE_CLASS_POINTER`.
- **Phase 6 Enhanced Air Mouse**:
  - Added `core/sensors/OneEuroFilter.kt` (`ONE_EURO`, `EMA`, `OFF`), orientation-compensated `GyroPointer` (`ROTATION_0/90/180/270`), automatic & manual bias calibration, `recenter()`, and dedicated `airlink-gyro` `HandlerThread` via `AirMouseController`.
- **Defects Resolved**:
  - `KI-001` (`MissingPermission` in `MainActivity.kt`), `KI-002` (`WrongConstant` in `TouchpadView.kt`), `KI-003` (head-of-line blocking), `KI-004` (trailing retry sleep), `KI-005` (configurable tap window / instant tap), `KI-006` (hot-path allocs), `KI-007` (gyro main-thread/filter/calibration/orientation), `KI-009` (profiles & X/Y sens), `KI-011` (icon/theme/prefs branding), `KI-012` (unused strings/obsolete mipmap/label), `KI-013` (`allowBackup="false"`), `KI-014` (`VibratorManager` API 31+), `KI-019` (4 deprecated icons), `KI-020` (`NotSupported` retry click).

### Verification (Exact Observed Results)
- `.\gradlew.bat assembleDebug --no-daemon`: **PASS** (`BUILD SUCCESSFUL in 2m 10s`, `app-debug.apk` = `57,170,844` bytes, 0 Kotlin deprecation warnings).
- `.\gradlew.bat lintDebug --no-daemon`: **PASS (`exit=0`)** — **0 errors**, 19 warnings (17 version hints + 2 colors subsequently removed in `colors.xml`).
- `.\gradlew.bat testDebugUnitTest --no-daemon`: **PASS (`exit=0`)** — **41/41 tests passed, 0 failures, 0 errors, 0 skipped** (including 6 AirLink UI screenshot tests, dual-lane click preemption test, and 10,000-frame Host JVM simulation benchmark).
- Host JVM Simulation Benchmark (10,000 frames, `ULTRA_RESPONSIVE`): Touch+Accel `P50=0.10µs P95=0.10µs P99=0.10µs`, Gesture `P50=0.30µs P95=0.40µs P99=0.50µs`, ReportEncode `P50=0.00µs P95=0.10µs P99=0.10µs` *(simulation only; physical hardware benchmarks pending)*.
