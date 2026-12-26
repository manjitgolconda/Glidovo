# 14 — Latency Analysis & Pacing Engineering

> Sources: `HidReportSender.kt`, `TouchpadView.kt`, `GestureEngine.kt`, `PointerAccelerator.kt`, `AirMouseController.kt`.

---

## 1. Stage-by-Stage Pipeline Breakdown

```text
Finger Move → Android Digitizer → unbufferedDispatch(SOURCE_CLASS_POINTER)
  → GestureEngine.processFrame()           [~0.7 µs P95 JVM sim]
  → PointerAccelerator.process()           [~0.3 µs P95 JVM sim]
  → HidReportSender.addMotion()            [coalescing + profile pacing: 4/8/16 ms]
  → HidReports.encodeMouseInto(mouseBuf)   [~0.1 µs P95 JVM sim, zero-alloc]
  → BluetoothHidDevice.sendReport()        [Binder IPC — measure on device]
  → BT Controller / L2CAP Interrupt        [typical 7.5–15 ms interval — measure on device]
  → Windows 11 HID Driver → Display VSync  [measure via 240 fps video]
```

---

## 2. Optimizations Implemented in Milestone 2

| Defect | Before (Upstream `hid-remote`) | After (AirLink M2) | Verification |
|---|---|---|---|
| **Head-of-line blocking** (`KI-003`) | Single shared `ops` queue; clicking during 200-char clipboard typing stalled ~4.4 s | Dual-lane queue (`urgentOps` + `bulkOps`, capped `4096`), `bulkKeyActive` guarantees key-up before preemption, `cancelTyping()` | Covered by `HidReportSenderAndBenchmarkTest` |
| **Trailing retry sleep** (`KI-004`) | `SystemClock.sleep(3)` ran even after attempt #2 failed | Sleeps only *between* attempts; final failure records metric immediately | Code verified in `HidReportSender.kt` |
| **Per-event GC churn** (`KI-006`) | `filter`/`map` list allocs in `TouchpadView`; `ByteArray` & `List<MouseChunk>` allocs per flush | Reused `ArrayList<PointerSample>`, pre-allocated `mouseBuf[5]` / `keyboardBuf[8]` / `consumerBuf[2]`, inline `forEachMotionChunk` | `HidReportsTest` + 10k-frame benchmark |
| **200 ms tap lag** (`KI-005`) | Hardcoded `200 ms` delay whenever `tapToDrag` enabled | Default reduced to `160 ms` and **0 ms instant tap** when `tapToDrag` off OR `doubleTapWindowMs == 0` | `GestureEngineTest` |
| **Gyro on main thread** (`KI-007`) | `SensorManager` delivered gyro events on UI main looper | Dedicated `airlink-gyro` `HandlerThread` started only when air mouse active; stopped immediately when inactive | `AirMouseController.kt` |
| **Hardcoded 8 ms pacing** (`KI-009`) | Fixed `MOTION_INTERVAL_MS = 8L` | Configurable `motionIntervalMs` driven by 4 `PerformanceProfile`s (`4 / 8 / 8 / 16 ms`) | `PointerAcceleratorV2Test` |
| **`SOURCE_TOUCHSCREEN` Lint Error** (`KI-002`) | Failed `lintDebug` with `WrongConstant` | Switched to `InputDevice.SOURCE_CLASS_POINTER` (API 30+); `lintDebug` exits 0 | Verified by `lintDebug` |

---

## 3. Why Report Pacing Is NOT Removed Blindly

- Android's `BluetoothHidDevice.sendReport()` is asynchronous over L2CAP Interrupt channels, typically constrained by Classic Bluetooth polling intervals (`7.5 ms`–`15 ms`).
- Removing pacing completely floods the controller TX buffer on 120–240 Hz phones, increasing `sendReport()` rejections, retry sleeps, bursty cursor jumps, and battery drain.
- **AirLink strategy**: Keep coalescing + profile-selectable pacing (`ULTRA_RESPONSIVE = 4 ms` to test whether 250 Hz improves freshness on Nothing Phone (2) ↔ Windows 11, `BALANCED = 8 ms`, `PRECISION = 8 ms`, `BATTERY_SAVER = 16 ms`). Evaluate empirically during physical hardware testing.
