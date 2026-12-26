# AirLink — Known Issues & Defect Tracker (Ralph Loop)

> Severity: **P0** (build/privacy/uncontrolled input), **P1** (connection/stuck input/major perf regression), **P2** (gestures/usability/debt), **P3** (visual/minor).

| ID | Sev | Area | Finding (Source Evidence) | Status | Target |
|---|---|---|---|---|---|
| KI-001 | P0 | Lint / Security | `MainActivity.kt` `ACTION_REQUEST_ENABLE` missing `BLUETOOTH_CONNECT` check | **FIXED (M2)** | — |
| KI-002 | P0 | Lint / Input | `TouchpadView.kt` `WrongConstant` on `requestUnbufferedDispatch` → switched to `SOURCE_CLASS_POINTER` | **FIXED (M2)** | — |
| KI-003 | P1 | Perf / HID Queue | Head-of-line blocking in `HidReportSender` → dual-lane `urgentOps` / `bulkOps` + `cancelTyping()` | **FIXED (M2)** | — |
| KI-004 | P1 | Perf / HID TX | Trailing `SystemClock.sleep(3)` after final retry failure | **FIXED (M2)** | — |
| KI-005 | P1 | Perf / Touch Latency | Hardcoded 200 ms tap lag → default 160 ms + 0 ms instant tap option | **FIXED (M2)** | — |
| KI-006 | P1 | Perf / GC | Hot-path `filter`/`map` & `ByteArray`/`List` allocs → reused buffers + inline `forEachMotionChunk` | **FIXED (M2)** | — |
| KI-007 | P1 | Sensors / Air Mouse | Gyro on main looper, no orientation/calibration/One Euro filter → `AirMouseController` + `GyroPointer` v2 | **FIXED (M2)** | — |
| KI-008 | P1 | Gesture / Palm | `GestureEngine` has palm flag, pinch zoom, 3/4-finger gestures. Compose `PointerInputChange` lacks raw `MotionEvent.touchMajor`, so physical palm-area extraction remains pending | **PARTIALLY FIXED (M2)** | Hardware pass |
| KI-009 | P2 | Input / Config | 4 `PerformanceProfile`s, independent X/Y sens, dead zone, smoothing modes, `PointerMode` | **FIXED (M2)** | — |
| KI-010 | P2 | Architecture | Modularized `core/*`, `features/*`, `ui/*`, renamed `SettingsScreen.kt`, extracted `ScrollAccumulator.kt` | **FIXED (M2)** | — |
| KI-011 | P2 | Branding / Assets | Original AirLink adaptive + monochrome icon, `Theme.AirLink`, `airlink_prefs` | **FIXED (M2)** | — |
| KI-012 | P2 | Resources / Lint | Cleaned `strings.xml`/`colors.xml`, moved icons to `mipmap-anydpi/`, removed `RedundantLabel` (`0` unused resources) | **FIXED (M2–M3)** | — |
| KI-013 | P2 | Backup / Privacy | `allowBackup="false"` + explicit `sharedpref` exclusions | **FIXED (M2)** | — |
| KI-014 | P2 | Haptics | `VibratorManager` on API 31+ with fallback & `hasVibrator()` guard | **FIXED (M2)** | — |
| KI-015 | P2 | HID / Keyboard | Numpad keycode constants + UI tab + custom shortcut editor implemented | **FIXED (M3)** | — |
| KI-016 | P2 | Environment | `dotnet` SDK CLI not installed on host (only shared runtime `10.0.1`); Windows C# receiver **source complete**, `.exe` build blocked on host | **BLOCKED (Host)** | External |
| KI-017 | P2 | Environment | No Android device connected via ADB (`adb devices -l` empty); physical Bluetooth/latency benchmarks pending | **BLOCKED (Hardware)** | External |
| KI-018 | P2 | Environment | Host Node.js `v26.4.0` unsupported by `rea-agents` v7.2.0 CLI | DOCUMENTED | — |
| KI-019 | P3 | UI Deprecations | 4 deprecated non-AutoMirrored Material icons replaced | **FIXED (M2)** | — |
| KI-020 | P3 | UX | `ConnectionStatusBar` routes `NotSupported` clicks to `onRetry()` | **FIXED (M2)** | — |
| KI-021 | P3 | Touch / UX | Bottom nav, Air Mouse screen, Diagnostics, Presentation timer, Gesture config & tutorial, Shortcut editor, Profile switcher UI implemented | **FIXED (M3)** | — |
| KI-022 | P3 | Dependencies | 17 Lint dependency/AGP version update warnings intentionally held back to preserve toolchain stability | DOCUMENTED | Future |
