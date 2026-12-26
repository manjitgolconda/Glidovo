# 13 — Performance Baseline & Benchmarking Procedure

> **Honesty Notice**: No physical Android device was attached via ADB during Milestone 1–2 (`adb devices -l` empty). All latency measurements below are **explicitly labelled** as **Host JVM Simulation** vs **Pending Physical Hardware**.

---

## 1. Latency Layer Separation

| Layer | Definition | Measurable Here? |
|---|---|---|
| **A. App-Side Processing Latency** | Touch event → `GestureEngine` → `PointerAccelerator` → `HidReports.encodeMouseInto` | **Yes** — Measured via `PerformanceMetrics` (`System.nanoTime()`) |
| **B. Android Transport Submission** | Duration of `BluetoothHidDevice.sendReport()` binder call | **No** (mock transport in JVM tests; requires real BT stack on phone) |
| **C. Over-the-Air Bluetooth Transport** | Android HCI controller → RF link (connection interval 7.5–15 ms) → Windows BT radio | **No** (requires physical Nothing Phone (2) ↔ Lenovo Windows 11 + HCI snoop / high-speed camera) |
| **D. End-to-End Visible Cursor Latency** | Physical finger move on glass → visible pixel change on Windows laptop display | **No** (requires physical hardware + high-speed camera / photodiode) |

---

## 2. Host JVM Simulation Baseline (10,000 Frames, `ULTRA_RESPONSIVE`)

Measured by `HidReportSenderAndBenchmarkTest` on host Lenovo 82K1 (Windows 11, i5-11320H, OpenJDK 21.0.13.1 LTS, Robolectric SDK 36):

| Pipeline Stage | P50 (µs) | P95 (µs) | P99 (µs) | Notes |
|---|---:|---:|---:|---|
| `GestureEngine.processFrame` | `0.30` | `0.40` | `0.50` | Reused `ArrayList<PointerSample>`, zero `filter`/`map` allocs |
| `PointerAccelerator.process` | `0.10` | `0.10` | `0.10` | Velocity EMA, noise gate, residual accumulation |
| `HidReports.encodeMouseInto` | `0.00` | `0.10` | `0.10` | Pre-allocated 5-byte `ByteArray` scratch buffer (`<100 ns` quantum) |
| **Total Simulated Events** | — | — | — | `10,000 / 10,000` input events → `10,000` mouse reports generated |

> **Engineering Target Check**: App-side processing target is `< 5,000 µs (5 ms) P95`. On Host JVM, combined stages total **~0.6 µs P95** (over 8,000× under budget). Real Nothing Phone (2) ARM numbers will be higher due to Compose frame scheduling, touch driver dispatch, and Binder IPC — **must be measured on hardware before claiming device-side target attainment**.

---

## 3. Reproducible Physical-Device Benchmarking Procedure

For Nothing Phone (2) (Nothing OS 4, 120 Hz) ↔ Lenovo 82K1 (Windows 11):

1. **Install Debug Build**:
   ```powershell
   adb install -r D:\AirLink\app\build\outputs\apk\debug\app-debug.apk
   ```
2. **Enable Bluetooth HCI Snoop Log** on Nothing Phone (2): Developer Options → *Enable Bluetooth HCI snoop log* (for transport interval inspection in Wireshark).
3. **Measure App Processing & `sendReport()` Interval** via AirLink Diagnostics screen (`PerformanceMetrics.snapshot()`) across 60 seconds of continuous figure-8 swipes for each profile:
   - `ULTRA_RESPONSIVE` (`4 ms` pacing)
   - `BALANCED` (`8 ms` pacing)
   - `PRECISION` (`8 ms` pacing, linear + smooth)
   - `BATTERY_SAVER` (`16 ms` pacing)
4. **Capture Perfetto / System Trace**:
   ```powershell
   adb shell perfetto -t 15s -o /data/misc/perfetto-traces/airlink.perfetto-trace gfx input view sched freq
   ```
5. **Measure Memory & GC Churn**:
   ```powershell
   adb shell dumpsys meminfo com.manjit.airlink.debug
   ```
6. **Measure End-to-End Glass-to-Cursor Latency**: Record phone touchscreen + laptop display side-by-side at 240 fps slow-motion video, count frames between finger movement onset and first visible cursor pixel delta (`frames × 4.17 ms`).
7. **Record Windows BT Connection Interval**: Open captured `btsnoop_hci.log` in Wireshark, filter `bthid`, inspect delta-time distribution between consecutive HID Input Report `0x01` packets.
