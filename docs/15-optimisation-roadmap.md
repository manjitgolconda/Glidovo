# 15 — Optimisation Roadmap & Performance Profiles

## 1. Selectable Performance Profiles (`PerformanceProfile.kt`)

| Profile | Motion Interval | Default Accel | Precision Scale | Pointer Smoothing | Gyro Filter | Gyro Sampling | Best For |
|---|---:|---:|---:|---|---|---:|---|
| **Balanced** | `8 ms` (~125 Hz) | `1.25×` | `0.72` | Adaptive Light | One Euro | `10 ms` (100 Hz) | Everyday desktop use |
| **Ultra** | `4 ms` (up to 250 Hz) | `1.15×` | `0.85` | Off (raw) | One Euro | `5 ms` (200 Hz) | Minimum avoidable lag |
| **Precision** | `8 ms` (~125 Hz) | `1.00×` (linear) | `0.65` | Adaptive Smooth | One Euro | `10 ms` (100 Hz) | Pixel-accurate editing/CAD |
| **Battery** | `16 ms` (~62 Hz) | `1.25×` | `0.72` | Off | EMA | `33 ms` (30 Hz) | Long travel / slide sessions |

---

## 2. Remaining Optimization Phases

1. **Milestone 3 (UI & Responsiveness)**:
   - Expose **Reduced Effects** toggle directly in Quick Settings / Appearance (disables dot-grid glow, radial gradients, and transition animations).
   - Add live **Diagnostics Screen** reading `PerformanceMetrics.snapshot()` + `BluetoothDiagnostics` (clearly labelled *App-side only*).
   - Keep pointer processing strictly isolated from Compose UI animations.
2. **Milestone 4 (Optional Wi-Fi High-Performance Mode)**:
   - Compare UDP local-network transport (with authenticated encryption + sequence numbers + reliable button channel) against Classic Bluetooth HID once real hardware is connected.
   - Preserve the zero-`INTERNET` Bluetooth-only flavor as default!
3. **Milestone 5 (Hardware Tuning)**:
   - Benchmark `4 ms` vs `8 ms` vs `12 ms` vs `16 ms` pacing on Nothing Phone (2) ↔ Lenovo 82K1.
   - Benchmark `QOS_OUT` latency (`11250 µs` vs `7500 µs`) strictly on real Windows 11 BT stack — never ship an untested change.
   - Evaluate whether Android `MotionEvent.getTouchMajor()` via `pointerInteropFilter` improves palm rejection on Nothing Phone (2).
