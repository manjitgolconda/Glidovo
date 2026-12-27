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


---

## AirLink M3 — Phases 7–8 (2026-12-27 IST / 2026-12-26T20:16Z)

Branch: `feature/airlink-development`.

### Added / Changed
- **Navigation (`ui/navigation/AppScreen.kt`)**: Added 5-tab `BottomTab` (`Mouse`, `Keyboard`, `Air Mouse`, `Media`, `More`) and `AppScreen` destinations (`DIAGNOSTICS`, `GESTURES`, `SHORTCUTS`).
- **New Screens**:
  - `features/airmouse/AirMouseScreen.kt`: Hardware availability banner, `Toggle / Hold / Laser` activation modes, live Signal Red active ring, Left/Mid/Right click bar, presentation slide controls, Recenter & Calibrate buttons, inline filter (`One Euro` / `EMA` / `Raw`), speed & dead-zone sliders.
  - `features/diagnostics/DiagnosticsScreen.kt`: Live 500 ms polling of `PerformanceMetrics.snapshot()` (P50/P95/P99 µs/ms), throughput/queue gauges, `BluetoothDiagnostics`, Reset button, and explicit notice separating local app timing from Windows arrival.
  - `features/gestures/GestureConfigScreen.kt`: Configurable tap/drag/double-tap window (`0 ms = instant`–`300 ms`), long-press right-click + duration, pinch-to-zoom, palm rejection, 4-finger tap action, plus gesture tutorial explicitly marking `HID MOUSE` vs `SHORTCUT`.
  - `features/shortcuts/ShortcutEditorScreen.kt`: Explicit tap-to-send Windows quick actions grid + custom shortcut CRUD creator (Ctrl/Alt/Shift/Win + key picker).
  - `ui/screens/MoreScreen.kt`: Hub linking Devices, Full Keyboard, Custom Shortcuts, Gestures, Live Diagnostics, Settings, Help, and MIT attribution.
- **Enhanced Screens**:
  - `features/keyboard/KeyboardPanel.kt`: Added **Num** (numpad) tab (`KEY_NUMLOCK`, `KEY_KP_*`), rendered saved custom shortcuts inside `Shortcuts` tab, added **Cancel queued typing** action.
  - `features/media/MediaRemoteScreen.kt`: Added monotonic **Presentation Timer** (`MM:SS`, Play/Pause/Reset), Air Mouse pointer quick toggle, and `showBack` option for tab embedding.
  - `features/devices/ConnectionStatusBar.kt`: Added active **Performance Profile pill** (tap cycles `Balanced → Ultra → Precision → Battery`).
  - `features/settings/SettingsScreen.kt`: Added **Performance Profile**, **Pointer Mode**, **Adaptive Smoothing**, independent X/Y sensitivity, touch dead-zone slider, dot-grid toggle, reduced-effects toggle, and links to Diagnostics/Gestures/Shortcuts.
  - `MainActivity.kt`: Wired sleek matte Nothing OS `AirLinkBottomBar` (`#101010` surface, `#FF3131` active highlight) and all new `AppScreen` routes.
- **Tests**:
  - Expanded `AirLinkUiScreenshotTest.kt` to 11 screenshot tests (all 5 new screens rendered).
  - Added `SettingsRepositoryTest.kt` verifying full persistence round-trip & `resetToDefaults()` retention rules.

### Verification (Exact Observed Results)
- `.\gradlew.bat assembleDebug --no-daemon`: **PASS (`exit=0`)** (`1m 11s`, `app-debug.apk` = `57,743,283` bytes, 0 compiler warnings).
- `.\gradlew.bat testDebugUnitTest --no-daemon`: **PASS (`exit=0`)** (`50s`, **47/47 tests passed, 0 failures, 0 errors, 0 skipped**).
- `.\gradlew.bat lintDebug --no-daemon`: **PASS (`exit=0`)** (`1m 07s`, **0 errors**, **0 `UnusedResources`**, 17 dependency-version warnings only).


---

## AirLink M4–M5 — Phases 9–12 (2026-12-27 IST / 2026-12-26T20:28Z)

Branch: `feature/airlink-development`.

### Added / Changed
- **Phase 9 Optional Wi-Fi Protocol & Windows Receiver Source**:
  - Added `core/wifi/AirLinkWifiProtocol.kt` (framed `AL01` binary codec, `SequenceTracker`, `AES/GCM/NoPadding` 256-bit authenticated encryption + `PBKDF2WithHmacSHA256` 100k iterations; zero `INTERNET` permission added to Android manifest).
  - Added `windows-receiver/` C# / .NET 8 WinForms tray receiver source (`AirLinkReceiver.csproj`, `AirLinkPacket.cs`, `AesGcmCipher.cs`, `Win32SendInput.cs`, `UdpReceiverServer.cs`, `TrayApplicationContext.cs`, `Program.cs`, `README.md`). Native `.exe` build blocked by absent `.NET` SDK CLI on host.
- **Phase 10 Stress, Crypto & Privacy Tests**:
  - Added `StressAndProtocolTest.kt` (7 tests: 10k moves × 4 profiles, 1k click cycles, 100 reconnect cycles, 6k-char queue pressure, concurrent mixed transitions, AES-256-GCM round-trip + tamper rejection + `SequenceTracker`, default manifest NO-`INTERNET` privacy assertion).
- **Phase 12 Structured Documentation & Delivery**:
  - Created `docs/user-guide/installation-and-pairing.md`, `docs/development/developer-guide.md`, `docs/architecture/wifi-protocol.md`, `docs/release/release-notes.md`.
  - Updated `README.md`, `REQUIREMENTS.md`, `ROADMAP.md`, `KNOWN_ISSUES.md`, `STATE.md`.
  - Created `TEST_REPORT.md` and `PERFORMANCE_REPORT.md` with exact observed outputs.

### Final Verification (Exact Observed Results)
- `.\gradlew.bat assembleDebug --no-daemon`: **PASS (`exit=0`)** (`76.7s`, `app-debug.apk` = `58,022,179` bytes).
- `.\gradlew.bat assembleRelease --no-daemon`: **PASS (`exit=0`)** (`205.0s`, `app-release-unsigned.apk` = `2,421,296` bytes, unsigned R8-minified + resource-shrunk + `lintVitalRelease`).
- `.\gradlew.bat testDebugUnitTest --no-daemon`: **PASS (`exit=0`)** (`122.9s`, **54/54 tests passed, 0 failures, 0 errors, 0 skipped**).
- `.\gradlew.bat lintDebug --no-daemon`: **PASS (`exit=0`)** (`98.4s`, **0 errors**, **0 `UnusedResources`**, 17 dependency-version hints only).
- Isolation check: `main` == `upstream-baseline` == `041413f2aee6b558312af9b399284c94fe4c02ec`; `d:\intrusence-main` clean/untouched.


---

## Physical Device Verification — Nothing Phone (2) (2026-12-27 IST / 2026-12-26T20:42Z)

Branch: `feature/airlink-development`.
- Verified physical install, cold launch (`615 ms` initial / `740 ms` reinstall), `connectedDebugAndroidTest` (`1/1` PASS on `AIN065 - 16`, `1m 47s`), live Android 16 Bluetooth HID registration (`onAppStatusChanged: registered=true` in `45 ms`, zero crashes), `gfxinfo` (`P50=7ms, P90=11ms, P95=15ms, P99=30ms`, `2.41%` jank across 290 frames), and `meminfo` (`TOTAL PSS 109.93 MB`, debug APK) on **Nothing Phone (2)** (`AIN065`, Nothing OS `B4.1-261014-1615`, `1080×2412 @ 120 Hz`, `STMicro lsm6dso` gyroscope).
- Reinstalled & launched AirLink (`com.manjit.airlink.debug`) on-device for live Windows 11 pairing test.

---

## Glidovo v1.0.0 — Complete Rebranding & Identity Migration (2026-12-27 IST)
- Migrated package/namespace/applicationId to **`com.glidovo.remote`** and dynamic APK naming to `Glidovo-v1.0.0-{debug,release-unsigned}.apk`.
- Centralised authoritative metadata & validated external link getters in `AppInfo.kt` (`Glidovo`, `Precision Beyond Touch.`, `Manjit Golconda`, `ManjitGolconda Labs`, `Hyderabad, Telangana, India`).
- Eliminated all active upstream redirects (`prajwal032004/hid-remote`) from `AboutLinks` and `WelcomeScreen`; unconfigured external links stay hidden with zero upstream fallback.
- Rebuilt **Settings → About** with Application Information Card, Developer Card, and 11-row Application Links card; added dedicated **Privacy Policy**, **Open-Source Licences**, and **Credits** screens.
- Bundled verbatim upstream MIT licence at `app/src/main/assets/licenses/UPSTREAM_HID_REMOTE_LICENSE.txt` and added `NOTICE`.
- Updated Bluetooth HID SDP identity to `Glidovo` / `Glidovo Wireless Mouse and Keyboard` / `ManjitGolconda Labs` without modifying HID descriptors or QoS.
- Renamed legacy internal symbols (`GlidovoViewModel`, `GlidovoTheme`, `GlidovoApp`, `GlidovoBottomBar`, `GlidovoWifiProtocol`, `GlidovoUiScreenshotTest`).
- Added `GlidovoBrandingAndConfigTest` and 3 new Compose screenshot tests (63/63 tests PASS, 0 lint errors, 0 `UnusedResources`).
- Generated `docs/branding-audit.md`, `docs/developer-configuration.md`, `docs/branding-migration-report.md`, `docs/licence-verification.md`, and `docs/final-testing-report.md`.

---

## Glidovo v1.1.0 — Dual-Connectivity (Bluetooth + Wi-Fi + Hotspot) & Desktop Receiver (2026-12-27 IST)
- Implemented **GLV2** local-network protocol (`protocol/glv2-spec.md`): ephemeral ECDH P-256 + HKDF-SHA256 + `AES-256-GCM`, TCP `48720` reliable channel, UDP `48720` high-frequency pointer channel, mDNS `_glidovo._tcp.local.` + UDP `48721` hotspot discovery.
- Built native **Glidovo Desktop Receiver** (C# / .NET 8 WinForms under `desktop/`): Win32 `SendInput` controller with stuck-input failsafe (`3000 ms` watchdog), DPAPI encrypted trust store, QR/PIN pairing with PBKDF2 + brute-force lockout, HKCU startup toggle, AMOLED dashboard & system tray, and update checker.
- Added Android unified transport architecture (`ConnectionMode`, `InputEvent`, `InputTransport`, `BluetoothTransport`, `WiFiTransport`, `ConnectionManager`, `NetworkPerformanceMonitor`, `SecurityManager` w/ Android Keystore, `DeviceDiscoveryManager`).
- Added **Connections** (`Bluetooth / Wi-Fi / Hotspot`, QR scanner, Manual IP + PIN, Trusted Hosts, live RTT/loss dashboard, Desktop Receiver download card) and **System Controls** (confirmation for Sleep/Restart/Shutdown) screens.
- Added `.github/workflows/desktop.yml` and updated `.github/workflows/release.yml` for `Glidovo.apk` + `Glidovo-Receiver-Windows-x64.exe` + `SHA256SUMS.txt`.
- Verified locally: Desktop `7/7` xUnit tests (including live TCP+UDP loopback), Android `75/75` unit tests, `0` lint errors, `0` `UnusedResources`, `16/16` screenshots, and both release artifacts built.

---

## Glidovo v1.1.1 — Automatic In-App Update Popup (2026-12-27 IST)
- Added throttled (6-hour) foreground launch check and AMOLED **Update Available** dialog with **Download Update**, **Later**, and **Skip** controls.
- Persisted `dismissedUpdateTag` and `lastUpdateCheckMs` locally; offline/error responses are ignored silently.

---

## Glidovo v1.2.0 — Bluetooth-Only Streamline & Cursor Responsiveness Rollback (2026-12-27 IST)
- **Selective cursor-pipeline rollback (Option A, from `041413f`):**
  - Restored direct zero-allocation `awaitEachGesture` touch loop and `InputDevice.SOURCE_TOUCHSCREEN` unbuffered dispatch in `TouchpadView.kt` (eliminating 8–16 ms VSync batching and per-event `GestureConfig` / `PointerSample` allocations).
  - Restored zero-lag default `SmoothingMode.OFF` in `UserSettings` and `PerformanceProfile` (`BALANCED`, `PRECISION`), with a one-time `cursor_smoothing_migrated_v120` migration resetting legacy `ADAPTIVE_LIGHT` defaults to `OFF` while preserving all user and OTA preferences.
  - Gated `System.nanoTime()` and `PerformanceMetrics` ring-buffer locks behind `metrics.enabled` (off by default, auto-enabled only while `DiagnosticsScreen` is open).
- **Removed Wi-Fi, Hotspot & Desktop Receiver:**
  - Removed Wi-Fi mode, Hotspot mode, System Controls screen, GLV2 protocol, and the Windows Desktop Receiver (`desktop/`) to keep Glidovo lean and focused on zero-setup Bluetooth HID.
  - Removed `CAMERA`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, `ACCESS_NETWORK_STATE`, and `zxing-android-embedded` dependency (keeping `zxing-core` for Share Glidovo QR generation and `INTERNET` solely for GitHub Releases update checks).
  - Removed the Windows build job from `.github/workflows/release.yml` and deleted `.github/workflows/desktop.yml` and obsolete Wi-Fi/desktop documentation.
- **Preserved 100% of `v1.1.1` OTA Update System:**
  - Kept automatic 6-hour launch check, AMOLED **Update Available** pop-up (`Download Update`, `Later`, `Skip`), manual **Check for Updates**, GitHub Releases API integration, ETag caching, Share Glidovo suite, and About/Privacy/Legal screens unchanged.
