# AirLink — Developer Guide

## Architecture Overview
Package root: `com.manjit.airlink`
- `core/bluetooth/` — `BluetoothHidManager`, `BluetoothModels` (`BluetoothDiagnostics`, `HidConnectionState`)
- `core/hid/` — `HidConstants` (byte-identical descriptor + Numpad codes), `HidReports` (zero-alloc encoders), `HidReportSender` (dual-lane priority queue), `CharToHidMapper`
- `core/input/` — `PerformanceProfile` (4 presets), `PointerAccelerator`, `ScrollAccumulator`, `TextDiff`
- `core/gesture/` — `GestureConfig`, `GestureEngine` (pure Kotlin state machine)
- `core/sensors/` — `OneEuroFilter`, `EmaFilter`, `GyroPointer` (orientation + calibration)
- `core/performance/` — `PerformanceMetrics` (`System.nanoTime()` ring buffers)
- `core/settings/` — `UserSettings`, `SettingsRepository`, `HostOs`, `AppInfo`
- `core/wifi/` — `AirLinkWifiProtocol` (optional framed UDP codec + AES-256-GCM + PBKDF2-SHA256)
- `features/` — `airmouse/`, `devices/`, `diagnostics/`, `gestures/`, `keyboard/`, `media/`, `settings/`, `shortcuts/`, `touchpad/`
- `ui/` — `components/`, `navigation/`, `screens/`, `theme/`
- `viewmodel/` — `AirLinkViewModel`
- `windows-receiver/` — Optional C# / .NET 8 Windows tray receiver source

## Build & Test Commands (Windows PowerShell)
```powershell
$env:JAVA_HOME = "C:\Users\Lenovo\AppData\Local\Tools\jdk-21"
$env:ANDROID_HOME = "C:\Users\Lenovo\AppData\Local\Android\Sdk"
cd D:\AirLink

.\gradlew.bat assembleDebug --no-daemon       # Debug APK
.\gradlew.bat assembleRelease --no-daemon     # Unsigned R8-shrunk APK
.\gradlew.bat testDebugUnitTest --no-daemon   # Unit, stress, screenshot, crypto, privacy tests
.\gradlew.bat lintDebug --no-daemon           # Android Lint (0 errors required)
```

## Privacy Guarantee
The default Android manifest (`app/src/main/AndroidManifest.xml`) MUST NEVER declare `android.permission.INTERNET`. This invariant is enforced automatically by `StressAndProtocolTest.privacy default build manifest declares NO INTERNET permission`.

## Physical-Device Benchmarking
See `docs/13-performance-baseline.md` for ADB, Perfetto, HCI snoop, and 240 fps slow-motion video procedures.
