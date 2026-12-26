# 11 — Feature Inventory & Gap Matrix

> Compares upstream `hid-remote` v1.0.0 (**Verified**) against AirLink target requirements.

| Feature | Upstream `hid-remote` v1.0.0 | AirLink Target | Priority |
|---|---|---|---|
| Bluetooth HID Mouse (5-button, X/Y, wheel, pan) | VERIFIED | Preserve + optimize | P0 |
| Bluetooth HID Keyboard (6KRO + LED Caps Lock sync) | VERIFIED | Preserve + add numpad | P0 |
| Bluetooth Consumer Control (media/volume/brightness) | VERIFIED | Preserve + enhance | P1 |
| Zero `INTERNET` permission (BT-only) | VERIFIED | Preserve as default flavor | P0 |
| Auto-reconnect + exponential backoff + 60s BG suspend | VERIFIED | Preserve + expose diagnostics | P0 |
| OS-aware shortcuts (Windows/macOS/Linux/Android TV) | VERIFIED | Preserve + custom shortcut editor | P1 |
| Velocity-based pointer acceleration + sub-count residuals | VERIFIED | Upgrade (4 profiles, X/Y sens, dead zone, smoothing) | P0 |
| Report pacing & motion coalescing | VERIFIED (hardcoded 8 ms) | Configurable per profile + priority lane | P0 |
| 1-finger move/tap/double-tap/tap-drag | VERIFIED (200 ms tap delay) | Configurable double-tap window & instant tap mode | P1 |
| 2-finger tap/scroll/inertia/axis lock | VERIFIED | Add pinch-to-zoom + configurable params | P1 |
| 3-finger tap/swipes (task view, desktop, virtual desktops) | VERIFIED | Preserve + customizable | P1 |
| 4-finger gestures | MISSING | Add configurable 4-finger gestures | P2 |
| Palm rejection | MISSING | Add size/area/tool-type rejection | P1 |
| Gyroscope Air Mouse | VERIFIED (basic) | Add One Euro/EMA filter, orientation comp, calibration, recenter, hold/tap modes | P1 |
| Compact 4-tab keyboard (`Keys`/`Fn`/`Shortcuts`/`Type`) | VERIFIED | Preserve + Numpad + custom shortcuts | P1 |
| Full landscape keyboard + side touchpad | VERIFIED | Preserve + Nothing OS theme | P1 |
| Live typing (`TextDiff`), clipboard type, snippets (30 max) | VERIFIED | Preserve + cancel typing | P1 |
| Media & TV remote + Presentation clicker | VERIFIED | Add presentation timer + air mouse shortcut | P1 |
| Original AirLink branding, icon, splash, AMOLED `#000000`/`#FF3131` | MISSING | Implement | P1 |
| Bottom navigation (Mouse/Keyboard/Air Mouse/Media/More) | MISSING | Implement | P1 |
| Diagnostics screen (real measured app metrics, P50/P95/P99) | MISSING | Implement | P0 |
| Gesture config & tutorial screen | MISSING | Implement | P2 |
| Performance profiles (Balanced / Ultra / Precision / Battery) | MISSING | Implement | P0 |
| Reduced-effects / zero-animation mode | MISSING | Implement | P2 |
| Optional Wi-Fi mode (UDP + auth encryption + Windows C# receiver) | MISSING | Modular design & client; C# build blocked on host (`dotnet` SDK absent) | P2 |
| Stress tests (10k moves, 1k clicks, 100 reconnects, queue pressure) | MISSING | Implement in M4 | P0 |
