# AirLink — Final Performance Report

> **Honesty Notice**: All numbers below are **Host JVM Simulation** measurements collected on Lenovo 82K1 (Windows 11, i5-11320H, OpenJDK 21.0.13.1 LTS, Robolectric SDK 36). Over-the-air Bluetooth latency and visible glass-to-cursor latency on Nothing Phone (2) ↔ Windows 11 **have NOT been fabricated** and remain **pending physical hardware testing**.

---

## 1. Host JVM 10,000-Frame Benchmark (Per Profile)

Measured by `StressAndProtocolTest.stress 10000 movement events across all 4 performance profiles` (`GestureEngine` → `PointerAccelerator` → `HidReports.encodeMouseInto`):

| Profile | Pacing | Touch+Accel P50 (µs) | Touch+Accel P95 (µs) | Touch+Accel P99 (µs) | Gesture P95 (µs) | Encode P95 (µs) | Reports Generated |
|---|---:|---:|---:|---:|---:|---:|---:|
| **BALANCED** | `8 ms` | `0.10` | `0.20` | `0.20` | `0.50` | `0.10` | `10,000` |
| **ULTRA_RESPONSIVE** | `4 ms` | `0.10` | `0.10` | `0.10` | `0.40` | `0.10` | `10,000` |
| **PRECISION** | `8 ms` | `0.10` | `0.20` | `0.30` | `0.60` | `0.10` | `10,000` |
| **BATTERY_SAVER** | `16 ms` | `0.10` | `0.10` | `0.10` | `0.40` | `0.10` | `10,000` |

### Standalone 10k-Frame Run (`HidReportSenderAndBenchmarkTest`, `ULTRA_RESPONSIVE`)
- **Touch+Accel**: `P50 = 0.10 µs`, `P95 = 0.20 µs`, `P99 = 0.40 µs`
- **Gesture**: `P50 = 0.50 µs`, `P95 = 0.80 µs`, `P99 = 1.40 µs`
- **ReportEncode**: `P50 = 0.10 µs`, `P95 = 0.10 µs`, `P99 = 0.20 µs`

---

## 2. Stress Reliability Results (Simulation)
- **1,000 click cycles**: `1,000` press reports, `1,000` release reports, final button byte `0x00` (zero stuck buttons).
- **100 reconnect cycles**: `>= 100` clean zeroed mouse release reports, zero exceptions.
- **6,000-char queue pressure**: Bounded at `<= MAX_BULK_OPS (4096) + 16`; urgent `RIGHT` click preempted bulk typing promptly.
- **50 concurrent mixed transitions** (move + scroll + held button + sticky modifier + key tap + consumer key): settled cleanly to `0 / 0 / 0`.

---

## 3. Target Status
| Target | Status |
|---|---|
| App-side processing `< 5 ms P95` (Host JVM sim) | **VERIFIED** (`~0.7–1.1 µs P95` combined) |
| App-side processing `< 5 ms P95` (Nothing Phone 2) | **HARDWARE VERIFICATION PENDING** |
| End-to-end visible cursor `< 10 ms` (aspirational) | **HARDWARE VERIFICATION PENDING** (requires 240 fps camera + HCI snoop) |
| Zero stuck buttons under simulation | **VERIFIED** |
| Bluetooth vs Wi-Fi real-world comparison | **HARDWARE VERIFICATION PENDING** (`dotnet` SDK + ADB device needed) |
