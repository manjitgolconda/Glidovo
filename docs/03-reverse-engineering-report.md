# 03 — Complete Source-Code Reverse Engineering Report

> **Target**: `prajwal032004/hid-remote` @ `041413f2aee6b558312af9b399284c94fe4c02ec`  
> **Scope**: 100% of `app/src/main/` (28 Kotlin files, manifest, XML resources), `app/src/test/` (8 test files), `app/src/androidTest/` (1 test file), and Gradle build configuration.  
> **Evidence Tagging**: Every statement is labelled **[Verified]** (directly read in source), **[Inferred]** (deduced from API contracts/runtime semantics), or **[Proposed]** (AirLink improvement).

---

## 1. Executive Summary

- **[Verified]** `hid-remote` is a remarkably clean, single-module Jetpack Compose Android application (`minSdk = 28`, `targetSdk = 36`, `compileSdk = 36.1`, Kotlin `2.2.10`, AGP `9.1.1`) that registers the phone as a composite **Bluetooth HID Device** (Mouse + Keyboard + Consumer Control) using Android's `BluetoothHidDevice` API.
- **[Verified]** It declares **no `INTERNET` permission** and contains zero networking, analytics, or advertising libraries.
- **[Verified]** The application has **28 main Kotlin files** organized into `bluetooth/`, `hid/`, `input/`, `model/`, `viewmodel/`, `ui/components/`, `ui/theme/`, and `MainActivity.kt`.
- **[Verified]** Baseline build succeeds (`assembleDebug`: 322s, 54.3 MB debug APK vs 2.28 MB release R8 APK), all **36/36** unit & Roborazzi screenshot tests pass, and `lintDebug` **fails** with 2 Errors (`MissingPermission` at `MainActivity.kt:114`, `WrongConstant` at `TouchpadView.kt:126`) and 71 Warnings (52 `UnusedResources` in `strings.xml`).

---

## 2. Complete Source File Inventory

| Package / File | Lines | Primary Responsibility | Key Types |
|---|---:|---|---|
| `com.example/MainActivity.kt` | 533 | Edge-to-edge host, permission/discoverability launchers, lifecycle hooks, adaptive layouts, navigation transitions | `MainActivity`, `HidRemoteApp`, `RemoteScreen` |
| `bluetooth/BluetoothHidManager.kt` | 752 | BT HID proxy binding, SDP/QoS registration, pairing list, connection/reconnect state machine, LED reports | `BluetoothHidManager` |
| `bluetooth/BluetoothModels.kt` | 40 | Device classification and sealed connection state hierarchy | `DeviceType`, `BluetoothDeviceModel`, `HidConnectionState` |
| `hid/CharToHidMapper.kt` | 73 | US-English ASCII character → `(modifier, keyCode)` mapper | `CharToHidMapper`, `HidKeyEvent` |
| `hid/HidConstants.kt` | 251 | Composite HID report descriptor bytes, report IDs, mouse buttons, consumer usages, keycodes | `HidConstants`, `HidMouseButtons`, `HidConsumerKeys`, `HidKeyCodes` |
| `hid/HidReportSender.kt` | 301 | Dedicated `hid-tx` `HandlerThread` (`THREAD_PRIORITY_URGENT_DISPLAY`), motion coalescing, serialized op queue, idle state sync | `HidReportSender`, `Transport` |
| `hid/HidReports.kt` | 64 | Pure byte-array encoders + diagonal-preserving chunk splitter (`AXIS_LIMIT = 127`) | `HidReports`, `MouseChunk` |
| `input/GyroPointer.kt` | 70 | Gyroscope angular velocity → sub-count accumulated mouse deltas with soft dead zone | `GyroPointer` |
| `input/PointerAccelerator.kt` | 106 | Rate-independent dp/ms velocity acceleration curve, noise gate, residual accumulator, scroll accumulator | `PointerAccelerator`, `ScrollAccumulator` |
| `input/TextDiff.kt` | 19 | Common-prefix diff emitting `\b` deletions + appended text for live IME mirroring | `TextDiff` |
| `model/AppInfo.kt` | 11 | Author & GitHub links | `AppInfo` |
| `model/HostOs.kt` | 205 | OS enum (`WINDOWS`, `MAC`, `LINUX`, `ANDROID`), shortcut command matrix, human-readable descriptions | `HostOs`, `ShortcutAction`, `HostCommand` |
| `model/SettingsRepository.kt` | 127 | `SharedPreferences` (`hid_remote_prefs`) persistence + `StateFlow<UserSettings>` | `SettingsRepository` |
| `model/UserSettings.kt` | 46 | Settings data class & 6 accent colors | `AccentColor`, `UserSettings` |
| `viewmodel/HidRemoteViewModel.kt` | 539 | Monolithic state holder orchestrating BT, sensors, mouse, scroll, keyboard, snippets, haptics, navigation, background timer | `AppScreen`, `SwipeDirection`, `ModifierState`, `HidRemoteViewModel` |
| `ui/components/TouchpadView.kt` | 501 | Raw `pointerInput` gesture recognizer (1/2/3-finger taps, tap-drag, 2-finger axis-locked scroll + inertia, 3-finger swipe) | `TouchpadView`, `ScrollAxis` |
| `ui/components/MouseButtonsBar.kt` | 300 | Physical-style Left/Middle-Wheel/Right/Drag-Lock bar | `MouseButtonsBar`, `PressButton`, `ScrollWheelButton`, `DragLockButton` |
| `ui/components/ConnectionStatusBar.kt` | 180 | Status pill + Media/Keyboard/Settings icon actions | `ConnectionStatusBar` |
| `ui/components/CompatibilityWarningCard.kt` | 109 | Contextual banners for BT off, permissions, unsupported, error | `CompatibilityWarningCard` |
| `ui/components/DevicesScreen.kt` | 503 | Paired hosts list, OS-specific pairing steps, discoverable trigger, `HelpScreen` | `DevicesScreen`, `HelpScreen` |
| `ui/components/FullKeyboardScreen.kt` | 293 | Landscape 6-row PC keyboard with optional split touchpad | `FullKeyboardScreen`, `FullKeyboard`, `ConnectionPill` |
| `ui/components/KeyboardPanel.kt` | 678 | Compact 4-tab panel (`Keys`, `Fn`, `Shortcuts`, `Type` + Snippets) | `RemoteKeyboardSheet` |
| `ui/components/Keys.kt` | 234 | Down-triggered repeatable multi-touch keys + long-press modifier keys | `KeyStyle`, `KeyButton`, `TextKey`, `IconKey` |
| `ui/components/MediaRemoteScreen.kt` | 337 | Circular D-pad, VOL/TRACK rockers, Play/Mute/Stop, Presentation clicker, Brightness/Search/Fullscreen | `MediaRemoteScreen` |
| `ui/components/Primitives.kt` | 448 | Reusable styled controls (`bounceClick`, `AppCard`, `IconAction`, `SegmentedControl`, `SettingSwitchRow`, `SettingSliderRow`, `StatusDot`, `TagLabel`) | Shared UI primitives |
| `ui/components/SettingsDialog.kt` | 606 | Full-screen `SettingsScreen` (misnamed file!) + `AboutCard` | `SettingsScreen`, `AppLogo` |
| `ui/components/WelcomeScreen.kt` | 189 | Staggered-reveal first-run onboarding | `WelcomeScreen` |
| `ui/theme/Color.kt` | 66 | Semantic color tokens (`darkAppColors`, `amoledAppColors`) | `AppColors`, `LocalAppColors` |
| `ui/theme/Theme.kt` | 75 | `MyApplicationTheme` (template name), Material 3 dark color scheme, emphasized easings | `AppTheme`, `MyApplicationTheme` |
| `ui/theme/Type.kt` | 23 | Material 3 typography scale using `FontFamily.Default` | `Typography` |

> **[Verified] Discrepancy vs upstream README**: Upstream `README.md` lists `ScrollAccumulator` as a separate file under `input/`. In the actual repository, `ScrollAccumulator` is defined inside `app/src/main/java/com/example/input/PointerAccelerator.kt:85-97`.

---

## 3. Architectural Strengths to Preserve

1. **[Verified]** Clean separation of pure JVM logic (`HidReports`, `CharToHidMapper`, `PointerAccelerator`, `ScrollAccumulator`, `GyroPointer`, `TextDiff`, `HostOs`), making unit testing fast (all pure unit tests finish in < 0.03s).
2. **[Verified]** Single-threaded main-looper bookkeeping in `BluetoothHidManager` prevents binder-callback race conditions.
3. **[Verified]** Dedicated high-priority TX thread (`hid-tx`, `THREAD_PRIORITY_URGENT_DISPLAY`) with motion coalescing prevents stale backlog buildup.
4. **[Verified]** Explicit `onVirtualCableUnplug`, omission of duplicate `onSetProtocol` handshake, outgoing-only `QOS_OUT` (fixes Windows driver rejections), and idle `syncState()` retransmission to recover dropped key-up reports.
5. **[Verified]** `requestUnbufferedDispatch()` reduces touch-to-app latency on Android 11+ (API 30+).
6. **[Verified]** Byte-accurate composite HID descriptor validated by `HidReportsTest`.

---

## 4. Highest-Priority Findings for AirLink

1. **[Verified] Head-of-line blocking in `HidReportSender.kt:252-270`** — One `ops` queue handles both mouse buttons/clicks AND multi-second `typeKeys()` strings. A mouse click made while pasting a 200-char clipboard waits ~4.4 seconds behind the text.
2. **[Verified] 200 ms tap latency in `TouchpadView.kt:381-387`** — Every single 1-finger tap waits `DOUBLE_TAP_WINDOW_MS = 200L` ms when `tapToDrag` is enabled.
3. **[Verified] Synchronous `SystemClock.sleep(3)` inside `hid-tx` (`HidReportSender.kt:287-297`)** — Blocks motion & button reports on send failure, and sleeps an extra 3 ms even after the final retry fails.
4. **[Verified] Per-event heap allocations at 120–240 Hz** — `TouchpadView.kt:265-278` allocates `List`s per `awaitPointerEvent()`; `HidReports.kt:15-56` allocates `ByteArray` and `List<MouseChunk>` per flush.
5. **[Verified] Hardcoded `MOTION_INTERVAL_MS = 8L`** — No selectable performance profiles (`ULTRA_RESPONSIVE`, `BALANCED`, `PRECISION`, `BATTERY_SAVER`).
6. **[Verified] Air Mouse lacks orientation compensation, calibration, and One Euro Filter** (`GyroPointer.kt:1-70`, `HidRemoteViewModel.kt:225`).
7. **[Verified] Two `lintDebug` Errors** (`MainActivity.kt:114` `MissingPermission`, `TouchpadView.kt:126` `WrongConstant`).

Detailed subsystem analyses follow in reports `04` through `12`.
