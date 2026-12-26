# AirLink v1.0.0 — Release Notes & Comparison

> **Upstream Base**: `prajwal032004/hid-remote` v1.0.0 (`041413f2aee6b558312af9b399284c94fe4c02ec`), MIT License  
> **Copyright Notice**: Retains full MIT License attribution to **Prajwal A B (`github.com/prajwal032004`)**.

## Feature & Engineering Comparison

| Area | Upstream `hid-remote` v1.0.0 | AirLink v1.0.0 |
|---|---|---|
| Package / App ID | `io.github.prajwal032004.hidremote` | `com.manjit.airlink` |
| Theme / Branding | Cyan `#22D3EE` / Dark Blue `#0A0E17` | Nothing OS AMOLED `#000000`, `#101010`, `#191919`, Signal Red `#FF3131`, Green `#36E58C` |
| Launcher Icon | Indigo gradient (broken monochrome ref) | Original matte-black dot-ring, white cursor, red arcs + fixed monochrome |
| Lint Status | **2 Errors**, 71 Warnings (52 unused strings) | **0 Errors**, 0 unused resources (17 version hints only) |
| HID Report Queue | Single shared queue (head-of-line blocking) | Dual-lane priority queue (`urgentOps` preempts bulk typing safely) + `cancelTyping()` |
| Report Buffers | New `ByteArray` / `List` per report flush | Reusable scratch buffers + inline `forEachMotionChunk` |
| Performance Profiles | Hardcoded `8 ms` pacing | 4 profiles: `Balanced (8ms)`, `Ultra (4ms)`, `Precision (8ms linear)`, `Battery (16ms)` |
| Pointer Engine | Symmetric sens, fixed dead zone | Independent X/Y sens, 4 `PointerMode`s, 3 `SmoothingMode`s, adjustable dead zone, NaN guard |
| Tap Latency | Fixed `200 ms` delay when tap-drag ON | Configurable `0–300 ms` (`0 ms = instant` click!) |
| Gesture Engine | Inline 220-line Composable code | Pure deterministic `GestureEngine` (1–4 fingers, pinch-zoom, palm flag, tutorial) |
| Air Mouse | Main thread, no orientation/filter/calibration | Dedicated `airlink-gyro` thread, One Euro/EMA/Raw, 4 rotations, auto+manual calibration, Toggle/Hold/Laser modes |
| Keyboard | 4 tabs (`Keys/Fn/Shortcuts/Type`) | 5 tabs (+ **Numpad**), custom shortcuts CRUD, Cancel typing |
| Presentation | Slide buttons only | Slide buttons + live monotonic `MM:SS` timer + Air Mouse shortcut |
| Diagnostics | None | Live P50/P95/P99 app metrics + throughput/queue + `BluetoothDiagnostics` |
| Navigation | Top icon buttons | 5-tab bottom bar (`Mouse · Keyboard · Air Mouse · Media · More`) |
| Optional Wi-Fi Mode | None | AES-256-GCM wire protocol + Windows C# receiver source (`.exe` build requires .NET SDK) |
| Backup Privacy | `allowBackup="true"` (template XML) | `allowBackup="false"` + explicit `sharedpref` exclusions |
| `INTERNET` Permission | None | **None** (verified by automated manifest test) |

## Signing Configuration
Release builds read `keystore.properties` or CI env vars (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). Without credentials, `assembleRelease` produces an **unsigned** R8-shrunk APK. No production signing keys were generated.
