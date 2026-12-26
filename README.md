# AirLink

**Low-latency, privacy-first wireless mouse, precision touchpad, keyboard, air mouse, media remote, and presentation controller for Windows.**

Built on the MIT-licensed [hid-remote](https://github.com/prajwal032004/hid-remote) by **Prajwal A B**, reconstructed and enhanced into **AirLink** (`com.manjit.airlink`) with a Nothing OS-inspired pure AMOLED black interface.

## Highlights
- **Zero-`INTERNET` Privacy**: Pure Bluetooth HID Device profile (`Report IDs 1/2/3`). No ads, no accounts, no analytics, `allowBackup="false"`.
- **Dual-Lane Low-Latency HID Engine**: Urgent mouse clicks and button releases preempt bulk clipboard/snippet typing without ever leaving a key stuck down. Zero-allocation scratch buffers (`encode*Into`).
- **4 Selectable Performance Profiles**: `Balanced (8 ms)` · `Ultra (4 ms)` · `Precision (8 ms linear)` · `Battery (16 ms)`.
- **Deterministic Gesture Engine**: 1–4 finger gestures, instant tap (`0 ms` option), configurable double-tap & long-press windows, 2-finger axis-locked scroll & pinch-to-zoom, palm-rejection support, and in-app tutorial.
- **Enhanced Air Mouse**: Dedicated `airlink-gyro` thread, One Euro / EMA / Raw filters, 4-way display rotation compensation, auto & manual bias calibration, recenter, and `Toggle / Hold / Laser` activation modes.
- **Complete Input Suite**: 5-tab compact keyboard (`Keys / Num / Fn / Shortcuts / Type`), full landscape keyboard with side touchpad, media D-pad, presentation clicker with live timer, and custom shortcut editor.
- **Live Diagnostics**: Real-time measured app-side P50/P95/P99 latency, throughput, queue depth, retries, and Bluetooth diagnostics.
- **Optional Wi-Fi Protocol**: Framed binary protocol with `AES-256-GCM` + `PBKDF2-HMAC-SHA256` (`core/wifi/`) and Windows C# receiver source (`windows-receiver/`). Default Android build stays strictly zero-`INTERNET`.

## Current Verification Status
- **Automated Build / Lint / Unit / Stress / Screenshot Tests**: **PASS** (see [TEST_REPORT.md](TEST_REPORT.md))
- **Host JVM Simulation Performance**: See [PERFORMANCE_REPORT.md](PERFORMANCE_REPORT.md)
- **Physical Hardware Verification**: `IMPLEMENTED — HARDWARE VERIFICATION PENDING` (no phone connected via ADB on build host)
- **Windows C# Receiver `.exe`**: `BLOCKED` (`.NET` SDK CLI absent on build host; complete C# source provided in `windows-receiver/`)

## Build From Source
Requires **JDK 21** and **Android SDK 36.1**:
```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

## Documentation
- [Environment Audit](docs/00-environment-audit.md)
- [Original Build Report](docs/01-original-build-report.md)
- [Dependency Inventory](docs/02-dependency-inventory.md)
- [Reverse Engineering Reports (03–12)](docs/03-reverse-engineering-report.md)
- [Performance & Latency Docs (13–15)](docs/13-performance-baseline.md)
- [Installation & Pairing Guide](docs/user-guide/installation-and-pairing.md)
- [Developer Guide](docs/development/developer-guide.md)
- [Optional Wi-Fi Protocol](docs/architecture/wifi-protocol.md)
- [Release Notes](docs/release/release-notes.md)

## License & Attribution
Released under the **MIT License** — see [LICENSE](LICENSE).  
Original upstream project: **HID Remote** by **Prajwal A B** (`https://github.com/prajwal032004/hid-remote`).
