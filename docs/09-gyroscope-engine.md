# 09 — Gyroscope Engine (Air Mouse) Analysis

> Sources: `app/src/main/java/com/example/input/GyroPointer.kt` (70 lines), `app/src/main/java/com/example/viewmodel/HidRemoteViewModel.kt:207-232`.

---

## 1. Gyroscope Processing Pipeline (Verified)

```mermaid
flowchart LR
    S["Sensor.TYPE_GYROSCOPE\n(SENSOR_DELAY_GAME)"] --> L["gyroListener.onSensorChanged\n(MAIN THREAD)"]
    L --> P["GyroPointer.process(\n  pitch = values[0],\n  yaw = values[2],\n  timestampNs = event.timestamp\n)"]
    P --> DT["dt = clamp((ts - lastTs)/1e9, 0, 0.05s)"]
    DT --> DZ["Soft Dead Zone\n(|rate| - 0.035 rad/s)"]
    DZ --> B["Boost\n(1 + 0.8 * min(1, mag/4.0))"]
    B --> R["Sub-count Residuals\n(residualX/Y += -shaped * 900 * sens * dt)"]
    R --> M["if (dx != 0 || dy != 0)\n  sender.move(dx, dy)"]
```

---

## 2. Verified Implementation Parameters (`GyroPointer.kt`)

| Constant | Value | Meaning |
|---|---:|---|
| `DEAD_ZONE_RAD_S` | `0.035f` | ~2.0°/s tremor/drift floor (subtracted, not hard-gated) |
| `COUNTS_PER_RAD` | `900f` | ~15.7 mouse counts per degree at `sensitivity = 1.0` |
| `BOOST` | `0.8f` | Up to 1.8× speed boost for fast sweeps |
| `BOOST_FULL_RAD_S` | `4f` | Full boost reached at 4 rad/s (~229°/s) |
| `MAX_DT_S` | `0.05f` | Clamps gaps > 50 ms so resume never jumps the cursor |

---

## 3. Verified Defects & Proposed AirLink Enhancements

| Issue | Severity | Source Evidence | Proposed Improvement |
|---|---|---|---|
| **No orientation compensation** | **P1** | `HidRemoteViewModel.kt:95` always passes `event.values[0]` (pitch) & `event.values[2]` (yaw) regardless of display rotation (`0°/90°/180°/270°`) | Remap X/Y/Z axes by `Surface.ROTATION_*` for portrait & landscape air mouse |
| **Main-thread sensor delivery** | **P1** | `HidRemoteViewModel.kt:225` calls `registerListener(listener, sensor, SENSOR_DELAY_GAME)` without background `Handler` | Use dedicated lightweight `HandlerThread` or configurable sampling rate (`BATTERY_SAVER` = `SENSOR_DELAY_UI`, `BALANCED` = `SENSOR_DELAY_GAME`, `ULTRA_RESPONSIVE` = `SENSOR_DELAY_FASTEST` capped safely) |
| **No bias / drift calibration** | **P1** | `GyroPointer.kt` relies purely on static `0.035 rad/s` dead zone | Add automatic stationary bias estimation + manual "Calibrate" button + "Recenter" action |
| **No tremor filter choice** | **P2** | `GyroPointer.kt` has no smoothing filter | Implement **One Euro Filter** (adaptive speed-aware low-pass) AND **EMA** option, benchmarked via unit tests for step responsiveness vs tremor attenuation |
| **Ignores `NaN` / `Infinity` & `accuracy`** | **P2** | `GyroPointer.kt:34` does not guard non-finite values; `onAccuracyChanged` is a no-op | Reject non-finite inputs (`!rate.isFinite()`); surface low-accuracy hint |
| **Only toggle activation** | **P2** | `toggleAirMouse()` only toggles on/off | Support **Tap-to-activate**, **Hold-to-activate**, and **Presentation pointer mode** |
| **No graceful cleanup on disconnect** | Verified OK | `HidRemoteViewModel.kt:138` calls `setAirMouse(false)` on disconnect and `onAppBackgrounded()` and `onCleared()` | Preserve this excellent lifecycle guard |
