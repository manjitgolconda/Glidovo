# AirLink — Known Issues & Defect Tracker (Ralph Loop)

> Severity: **P0** (build/privacy/uncontrolled input), **P1** (connection/stuck input/major perf regression), **P2** (gestures/usability/debt), **P3** (visual/minor).

| ID | Sev | Area | Finding (Source Evidence) | Status | Target |
|---|---|---|---|---|---|
| KI-001 | P0 | Lint / Security | `MainActivity.kt:114` calls `startActivity(Intent(ACTION_REQUEST_ENABLE))` without explicit `BLUETOOTH_CONNECT` check (`lintDebug` Error `MissingPermission`) | OPEN | M2 |
| KI-002 | P0 | Lint / Input | `TouchpadView.kt:126` triggers `WrongConstant` Lint Error on `view.requestUnbufferedDispatch(InputDevice.SOURCE_TOUCHSCREEN)` (SDK 36.1 metadata expects `SOURCE_CLASS_*`; verify runtime semantics) | OPEN | M2 |
| KI-003 | P1 | Perf / HID Queue | `HidReportSender.kt:252-270` uses a single `ops` queue shared by mouse clicks, held buttons, keyboard taps, consumer keys, and multi-second `typeKeys()` clipboard typing (**head-of-line blocking**: clicks freeze while typing a long string) | OPEN | M2 |
| KI-004 | P1 | Perf / HID TX | `HidReportSender.kt:287-297` runs `SystemClock.sleep(3)` synchronously inside `hid-tx` looper on send failure — **including after the final retry attempt**, adding avoidable stall | OPEN | M2 |
| KI-005 | P1 | Perf / Touch Latency | `TouchpadView.kt:381-387` delays every single 1-finger tap by `DOUBLE_TAP_WINDOW_MS = 200L` ms when `tapToClick && tapToDrag` (both default `true`) | OPEN | M2 |
| KI-006 | P1 | Perf / GC | `TouchpadView.kt:265-269` & `HidReports.kt:15-56` allocate `List`s and `ByteArray`s per touch event at 120–240 Hz | OPEN | M2 |
| KI-007 | P1 | Sensors / Air Mouse | `HidRemoteViewModel.kt:225` registers gyroscope on main looper with `SENSOR_DELAY_GAME`; `GyroPointer.kt` has no orientation compensation, no bias calibration, no One Euro Filter, and ignores `event.accuracy` | OPEN | M2 |
| KI-008 | P1 | Gesture / Palm | `TouchpadView.kt` has no palm rejection (`touchMajor`/`size`/`toolType`), no 4-finger gestures, no pinch-to-zoom, and uses Compose snapshot state (`isScrolling`, `isTouching`) inside the `pointerInput` hot loop | OPEN | M2 |
| KI-009 | P2 | Input / Config | `PointerAccelerator.kt` lacks independent X/Y sensitivity, dead-zone config, adaptive smoothing toggle, and 4 selectable performance profiles (`MOTION_INTERVAL_MS = 8L` hardcoded) | OPEN | M2 |
| KI-010 | P2 | Architecture | `HidRemoteViewModel.kt` is a 539-line monolith; `SettingsDialog.kt` is misnamed (it is `SettingsScreen`); `ScrollAccumulator` lives inside `PointerAccelerator.kt` | OPEN | M2 |
| KI-011 | P2 | Branding / Assets | `ic_launcher.xml` & `ic_launcher_round.xml` point `<monochrome>` to `@drawable/ic_launcher_foreground` instead of `@drawable/ic_launcher_monochrome`; `Theme.MyApplication` template name; `hid_remote_prefs` | OPEN | M2 |
| KI-012 | P2 | Resources / Lint | 52 `UnusedResources` warnings in `strings.xml`; `ObsoleteSdkInt` on `mipmap-anydpi-v26` (`minSdk=28`); `RedundantLabel` on `MainActivity` | OPEN | M2–M3 |
| KI-013 | P2 | Backup / Privacy | `AndroidManifest.xml:23` sets `android:allowBackup="true"` with empty template `backup_rules.xml` & `data_extraction_rules.xml` | OPEN | M2 |
| KI-014 | P2 | Haptics | `HidRemoteViewModel.kt:61` uses deprecated `Vibrator` service instead of `VibratorManager` on API 31+ | OPEN | M2 |
| KI-015 | P2 | HID / Keyboard | `HidConstants.kt` lacks numpad keycode constants (`0x53`–`0x63`, already covered by descriptor `LOGICAL_MAXIMUM 0x65`) and custom shortcut editor | OPEN | M3 |
| KI-016 | P2 | Environment | `dotnet` SDK CLI is not installed on host (only shared runtime `10.0.1`), blocking native compilation of the optional Windows C# receiver | BLOCKED (Host) | M4 |
| KI-017 | P2 | Environment | No Android device connected via ADB (`adb devices -l` empty); physical Bluetooth/latency benchmarks require Nothing Phone (2) + Windows 11 laptop | BLOCKED (Hardware) | M5 |
| KI-018 | P2 | Environment | Host Node.js `v26.4.0` unsupported by `rea-agents` v7.2.0 CLI (`22.x >=22.23.4`, `24.x >=24.22.1`, `26.12.1+`) | DOCUMENTED | — |
| KI-019 | P3 | UI Deprecations | 4 Kotlin deprecation warnings: `Icons.Rounded.BluetoothSearching` (×2 `DevicesScreen.kt`), `KeyboardArrowLeft`/`KeyboardArrowRight` (`MediaRemoteScreen.kt`) | OPEN | M3 |
| KI-020 | P3 | UX | `ConnectionStatusBar.kt:101` does not route `NotSupported` clicks to retry (opens Devices picker) | OPEN | M3 |
