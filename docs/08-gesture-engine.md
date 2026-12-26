# 08 — Gesture Engine Analysis

> Source: `app/src/main/java/com/example/ui/components/TouchpadView.kt` (501 lines), `MouseButtonsBar.kt` (300 lines).

---

## 1. Gesture Recognition State Machine (Verified)

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> OneFingerDown : awaitFirstDown()\n(cancel inertia, reset accelerators)

    OneFingerDown --> TapDragActive : candidate && travel > slop
    OneFingerDown --> CursorMove : maxPointers==1 && prevPressed && delta != 0
    OneFingerDown --> TwoFinger : pressed.size == 2
    OneFingerDown --> MultiFinger3Plus : pressed.size >= 3

    TwoFinger --> TwoFingerScroll : multiTravel > slop\n(axis lock ratio 1.8x: VERTICAL/HORIZONTAL/FREE)
    TwoFinger --> MultiFinger3Plus : pressed.size >= 3

    MultiFinger3Plus --> ThreeFingerSwipe : swipeAccum > 56dp\n(fires once: UP/DOWN/LEFT/RIGHT)

    CursorMove --> GestureEnd : pressed.isEmpty()
    TapDragActive --> GestureEnd : pressed.isEmpty() -> tapDrag(false)
    TwoFingerScroll --> GestureEnd : pressed.isEmpty() -> inertia if v > 0.35 dp/ms
    TwoFinger --> GestureEnd : pressed.isEmpty() -> 2-finger tap if travel<=1.5*slop & dur<300ms
    MultiFinger3Plus --> GestureEnd : pressed.isEmpty() -> 3-finger tap if !swiped & travel<=2*slop & dur<300ms
    ThreeFingerSwipe --> GestureEnd : pressed.isEmpty()

    GestureEnd --> PendingSingleTap : isTap && tapDragEnabled -> delay(200ms)
    PendingSingleTap --> Idle : timer fires -> tap(1,1)
    PendingSingleTap --> OneFingerDown : new down within 200ms & 64dp -> candidate=true
    GestureEnd --> Idle : otherwise
```

---

## 2. Current Gesture Inventory & Mapping (Verified)

| Gesture | Action | Native HID Report or Host Shortcut? | Source Line |
|---|---|---|---|
| 1-finger move | Cursor move | Native HID Mouse Report ID 1 (`dx, dy`) | `TouchpadView.kt:290` |
| 1-finger tap | Left click (delayed 200 ms if tap-drag ON) | Native HID Mouse Report ID 1 (`LEFT`) | `TouchpadView.kt:381-387` |
| 1-finger double tap | Double left click | Native HID Mouse Report ID 1 (`LEFT` × 2) | `TouchpadView.kt:378` |
| Tap + slide (tap-and-drag) | Hold Left + move, release on lift | Native HID Mouse Report ID 1 (`heldButtons = LEFT`) | `TouchpadView.kt:288, 370` |
| 2-finger tap | Right click | Native HID Mouse Report ID 1 (`RIGHT`) | `TouchpadView.kt:396` |
| 2-finger drag | Vertical/horizontal scroll (1.8× axis lock) + inertia | Native HID Mouse Report ID 1 (`wheel, pan`) | `TouchpadView.kt:294-334` |
| 3-finger tap | Middle click | Native HID Mouse Report ID 1 (`MIDDLE`) | `TouchpadView.kt:412` |
| 3-finger swipe ↑ | Task view | **Host shortcut**: Win+Tab (Win) / Ctrl+↑ (Mac) | `HidRemoteViewModel.kt:200` |
| 3-finger swipe ↓ | Show desktop | **Host shortcut**: Win+D (Win) / F11 (Mac) / AC_HOME (Android) | `HidRemoteViewModel.kt:201` |
| 3-finger swipe ← | Desktop right | **Host shortcut**: Ctrl+Win+→ (Win) / Ctrl+→ (Mac) / Ctrl+Alt+→ (Linux) | `HidRemoteViewModel.kt:202` |
| 3-finger swipe → | Desktop left | **Host shortcut**: Ctrl+Win+← (Win) / Ctrl+← (Mac) / Ctrl+Alt+← (Linux) | `HidRemoteViewModel.kt:203` |
| Dedicated scroll strip | Roll down = scroll down (`-dyDp`) | Native HID Mouse Report ID 1 (`wheel`) | `MouseButtonsBar.kt:189` |
| Drag Lock button | Toggle persistent Left button hold | Native HID Mouse Report ID 1 (`heldButtons = LEFT`) | `MouseButtonsBar.kt:267` |

---

## 3. Verified Defects & Gaps

1. **[Verified — P1] 200 ms Single-Tap Delay**: `DOUBLE_TAP_WINDOW_MS = 200L` delays every 1-finger click when `tapToDrag` is on. Users notice sluggish clicking compared to immediate tap-down/up.
   - **[Proposed]** Allow configurable double-tap window (`0–300 ms`), and allow instant click when `tapToDrag` is off (already works) OR make tap-drag configurable separately with a clear trade-off note.
2. **[Verified — P1] No Palm Rejection**: Does not inspect `touchMajor`/`size` or `PointerType.Touch` / contact area to reject resting palms.
3. **[Verified — P1] Compose Snapshot State in Hot Loop**: `TouchpadView.kt:116-119` writes `isScrolling`, `isTouching`, `touchPoints` directly inside `pointerInput`.
4. **[Verified — P2] No Pinch-to-Zoom**: Missing 2-finger pinch spread/contract detection (emulating host `Ctrl + =` / `Ctrl + -` or `Ctrl + Wheel`).
5. **[Verified — P2] No 4-Finger Gestures**: No 4-finger tap or 4-finger swipe actions.
6. **[Verified — P2] Hardcoded Constants**: `TAP_TIMEOUT_MS = 220`, `MULTI_TAP_TIMEOUT_MS = 300`, `DOUBLE_TAP_WINDOW_MS = 200`, `SWIPE_DISTANCE_DP = 56`, `AXIS_LOCK_RATIO = 1.8`, `FLING_DECAY_TAU_MS = 325` are not user-configurable.
7. **[Verified — P2] Tightly Coupled Inside Composable**: All 220 lines of gesture logic live inline inside `TouchpadView`'s `pointerInput(Unit)` lambda, making it hard to unit-test without spinning up Compose UI tests.
   - **[Proposed]** Extract pure deterministic `GestureEngine` into `core/gesture/` with comprehensive JVM unit tests for 1–4 fingers, conflict prevention, palm rejection, pinch-to-zoom, and inertia!
