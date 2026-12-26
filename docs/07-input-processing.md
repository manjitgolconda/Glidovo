# 07 — Input Processing & Touch-to-Cursor Pipeline

> Sources: `TouchpadView.kt` (501 lines), `PointerAccelerator.kt` (106 lines), `HidRemoteViewModel.kt` (539 lines), `HidReportSender.kt` (301 lines).

---

## 1. End-to-End Touch-to-Cursor Sequence (Verified)

```mermaid
sequenceDiagram
    participant Finger as Digitizer (120/240 Hz)
    participant View as Android View (unbuffered dispatch)
    participant Pad as TouchpadView (pointerInput)
    participant VM as HidRemoteViewModel
    participant Acc as PointerAccelerator
    participant TX as HidReportSender (hid-tx)
    participant BT as BluetoothHidDevice
    participant Win as Windows 11 HID Driver

    Finger->>View: MotionEvent ACTION_MOVE
    Note over View: requestUnbufferedDispatch(SOURCE_TOUCHSCREEN)<br/>(avoids 8-16ms VSync batching; API 30+)
    View->>Pad: awaitPointerEvent()
    Pad->>Pad: pressed = changes.filter { it.pressed } [ALLOC]
    Pad->>Pad: d = position - previousPosition (px)
    Pad->>VM: onPointerMove(d.x / pxPerDp, d.y / pxPerDp, uptimeMillis)
    VM->>Acc: process(dxDp, dyDp, eventTimeMs)
    Acc->>Acc: smoothedSpeed EMA (tau=20ms) + noise gate + smoothstep gain + residuals
    Acc-->>VM: Output(dx, dy)
    VM->>TX: sender.move(dx, dy) [even if 0,0 -> returns early]
    TX->>TX: synchronized add to pendingX/Y + schedule flush (8ms pacing)
    TX->>TX: HidReports.splitMotion -> mouse(buttons, dx, dy, w, p)
    TX->>BT: sendReport(1, bytes)
    BT-->>Win: Bluetooth L2CAP Interrupt Channel -> HID miniport -> cursor move
```

---

## 2. `PointerAccelerator` Analysis (`PointerAccelerator.kt:15-83`)

| Parameter / Formula | Current Value | Behavior |
|---|---|---|
| `BASE_COUNTS_PER_DP` | `2.0f` | 2 mouse counts per dp at `sensitivity = 1.0`, `gain = 1.0` |
| `PRECISION_GAIN` | `0.72f` | Smoothly lowers gain below `0.20 dp/ms` for fine aiming (`smoothstep(0.02, 0.20, speed)`) |
| Acceleration boost | `1 + max(0, (accel - 1) * 3.5) * smoothstep(0.25, 1.6, speed)` | Linear mode when `acceleration == 1.0` |
| `SPEED_SMOOTHING_TAU_MS` | `20f` | Exponential time-constant smoothing of `instantSpeed` (rate-independent across 60/120/240 Hz!) |
| `NOMINAL_FRAME_MS` / `STALE_GAP_MS` | `8f` / `100f` | Prevents huge `dt` or `0` divide-by-zero |
| `NOISE_GATE_DP` / `NOISE_GATE_SPEED` | `0.18f` / `0.03f` | Suppresses resting-finger micro-wobble without adding low-pass lag |
| Sub-count residuals | `residualX`, `residualY` | Carries fractional counts forward; zero rounding loss |

### Verified Limitations
1. **[Verified]** No independent **X/Y sensitivity** (widescreen vs vertical aspect ratio).
2. **[Verified]** No **configurable dead zone** or **adaptive smoothing** option (only speed smoothing, no optional One Euro / EMA position filter for jittery fingers).
3. **[Verified]** No **precision mode** (fixed low gain multiplier regardless of speed) or **high-speed mode**.
4. **[Verified]** `ScrollAccumulator` (`lines 85-97`) uses fixed `dpPerTick = 14f / scrollSensitivity` — no high-resolution wheel support or separate horizontal sensitivity.

---

## 3. Avoidable Latency & Overhead Audit

| Source | File & Line | Impact | Severity |
|---|---|---|---|
| **Unnecessary 200 ms tap delay** | `TouchpadView.kt:381-387` | Delays every single left-click tap by `DOUBLE_TAP_WINDOW_MS = 200L` ms when `tapToClick && tapToDrag` | **P1** |
| **Per-event `List` allocations** | `TouchpadView.kt:265-278` | `filter`, `map`, `filter` on every `ACTION_MOVE` at 120–240 Hz → GC pressure | **P1** |
| **Synchronous retry sleep on `hid-tx`** | `HidReportSender.kt:295` | `SystemClock.sleep(3)` blocks looper even after last retry fails | **P1** |
| **Head-of-line queue blocking** | `HidReportSender.kt:252-270` | Clicks & button releases wait behind long `typeKeys()` sequences | **P1** |
| **Per-report `ByteArray` / `List` allocs** | `HidReports.kt:15-56` | Allocates on every 8 ms flush | **P2** |
| **`touchPoints` Snapshot state churn** | `TouchpadView.kt:116, 269` | Mutates `mutableStateOf(list)` on every move event (draw-phase only, avoids full recompose, still allocates) | **P2** |
| **Hardcoded `MOTION_INTERVAL_MS = 8L`** | `HidReportSender.kt:30` | Cannot tune report pacing per profile or test 4 ms / 8 ms / 12 ms / 16 ms | **P2** |
| **No zero-delta fast check before VM call** | `HidRemoteViewModel.kt:162` | Calls `sender.move(0, 0)` even when `out` is zero (safe, just extra branch/call) | **P3** |

---

## 4. `requestUnbufferedDispatch` Lint Error (`TouchpadView.kt:126`)

- **[Verified]** `lintDebug` reports `[Error] WrongConstant`: `Must be one or more of: InputDevice.SOURCE_CLASS_NONE, ..., SOURCE_CLASS_POINTER, ...`.
- **[Inferred]** Android's `View.requestUnbufferedDispatch(int source)` actually inspects the source mask (and `SOURCE_TOUCHSCREEN = 0x1002` includes `SOURCE_CLASS_POINTER = 0x0002`), whereas the SDK annotation restricts to `SOURCE_CLASS_*`.
- **[Proposed]** Verify exact Android 36.1 behavior: pass `InputDevice.SOURCE_CLASS_POINTER` (or wrap cleanly if targeting touchscreen specifically) so `lintDebug` exits 0 while retaining unbuffered touchscreen dispatch.
