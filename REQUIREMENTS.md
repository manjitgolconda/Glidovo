# AirLink — Requirements Matrix (GSD)

## Status Legend
- `VERIFIED` — Implemented, compiled, and verified by automated checks (or hardware if specified)
- `IMPLEMENTED — HARDWARE VERIFICATION PENDING` — Code + automated tests pass; requires real phone/PC Bluetooth verification
- `PARTIALLY IMPLEMENTED` — Subset complete
- `BLOCKED` — External prerequisite missing (documented)
- `NOT STARTED` — Pending milestone

## Phase Requirements

| ID | Requirement | Priority | Target Milestone | Status |
|---|---|---|---|---|
| R0 | Clone upstream, preserve baseline, audit toolchain, build/test/lint original | P0 | M1 (Phase 0) | VERIFIED |
| R1 | Complete source-level reverse engineering docs (10 reports + 8 Mermaid diagrams) | P0 | M1 (Phase 1) | VERIFIED |
| R2 | Debug-only monotonic latency instrumentation (P50/P95/P99) + benchmarking guide | P0 | M2 (Phase 2) | NOT STARTED |
| R3 | Rebrand & modularize into `com.manjit.airlink` with original icon, splash, MIT attribution | P0 | M2 (Phase 3) | NOT STARTED |
| R4 | High-performance mouse engine: 4 profiles, X/Y sensitivity, adaptive smoothing, zero-alloc report buffers, dual-lane priority queue (buttons/motion vs text typing), configurable pacing | P0 | M2 (Phase 4) | NOT STARTED |
| R5 | Deterministic gesture state machine: 1–4 finger gestures, double-tap, long-press, pinch-zoom, palm rejection, configurable timeouts, zero false single clicks | P1 | M2 (Phase 5) | NOT STARTED |
| R6 | Enhanced air mouse: One Euro Filter vs EMA selectable, auto/manual calibration, orientation compensation, recenter button, hold/tap activate, presentation pointer | P1 | M2 (Phase 6) | NOT STARTED |
| R7 | Extended functionality: numpad, custom shortcut profiles, presentation timer, media fullscreen/controls, keyboard shortcuts | P1 | M3 (Phase 7) | NOT STARTED |
| R8 | Nothing OS-inspired AMOLED UI redesign (`#000000`/`#101010`/`#191919`/`#FF3131`/`#36E58C`), bottom nav (Mouse/Keyboard/Air Mouse/Media/More), Diagnostics, Gesture/Shortcut editors, reduced-effects mode | P1 | M3 (Phase 8) | NOT STARTED |
| R9 | Optional local-network Wi-Fi protocol design & modular client (flavor without `INTERNET` preserved); Windows C# receiver | P2 | M4 (Phase 9) | PARTIALLY BLOCKED (`dotnet` SDK CLI absent on host) |
| R10 | Comprehensive unit, stress (10k moves, 1k clicks, 100 reconnects, queue pressure, concurrent transitions), Robolectric & Roborazzi tests | P0 | M4 (Phase 10) | NOT STARTED |
| R11 | Ralph Loop P0–P3 defect triage & resolution (incl. baseline Lint errors & unused strings) | P0 | Continuous (M1–M5) | IN PROGRESS |
| R12 | Final artifacts: debug APK, structured `docs/`, release config, guides, `CHANGELOG.md`, `TEST_REPORT.md`, `PERFORMANCE_REPORT.md` | P0 | M5 (Phase 12) | NOT STARTED |
