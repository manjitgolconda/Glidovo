# AirLink — Requirements Matrix (GSD)

| ID | Requirement | Priority | Milestone | Status |
|---|---|---|---|---|
| R0 | Clone upstream, preserve baseline, audit toolchain, build/test/lint original | P0 | M1 (Phase 0) | **VERIFIED** |
| R1 | Complete source-level reverse engineering docs (10 reports + 8 Mermaid diagrams) | P0 | M1 (Phase 1) | **VERIFIED** |
| R2 | Debug-only monotonic latency instrumentation (P50/P95/P99) + benchmarking guide | P0 | M2 (Phase 2) | **VERIFIED** |
| R3 | Rebrand & modularize into `com.manjit.airlink` with original icon, splash, MIT attribution | P0 | M2 (Phase 3) | **VERIFIED** |
| R4 | High-performance mouse engine: 4 profiles, X/Y sens, adaptive smoothing, zero-alloc buffers, dual-lane priority queue, configurable pacing | P0 | M2 (Phase 4) | **IMPLEMENTED — HARDWARE VERIFICATION PENDING** |
| R5 | Deterministic gesture state machine: 1–4 finger gestures, instant tap option, pinch-zoom, palm-rejection hook, tutorial | P1 | M2–M3 (Phase 5) | **IMPLEMENTED — HARDWARE VERIFICATION PENDING** |
| R6 | Enhanced air mouse: One Euro/EMA/Raw, auto+manual calibration, orientation compensation, recenter, Toggle/Hold/Laser modes | P1 | M2–M3 (Phase 6) | **IMPLEMENTED — HARDWARE VERIFICATION PENDING** |
| R7 | Extended functionality: numpad, custom shortcut editor, presentation timer, media controls, cancel typing | P1 | M3 (Phase 7) | **VERIFIED** |
| R8 | Nothing OS AMOLED UI (`#000000`/`#101010`/`#191919`/`#FF3131`/`#36E58C`), 5-tab bottom nav, Diagnostics, Reduced-effects toggle | P1 | M3 (Phase 8) | **VERIFIED** |
| R9 | Optional Wi-Fi AES-256-GCM protocol + Windows C# receiver source (zero-`INTERNET` default preserved) | P2 | M4 (Phase 9) | **PARTIALLY IMPLEMENTED** (`.exe` build blocked: `dotnet` SDK absent) |
| R10 | Unit, screenshot, crypto, privacy, and stress tests (10k×4 moves, 1k clicks, 100 reconnects, queue pressure, concurrent transitions) | P0 | M4 (Phase 10) | **VERIFIED** (`54/54` PASS) |
| R11 | Ralph Loop P0–P3 defect triage & resolution (0 Lint Errors, 0 UnusedResources) | P0 | Continuous | **VERIFIED** |
| R12 | Final artifacts: debug APK, unsigned release APK, structured `docs/`, `README.md`, `CHANGELOG.md`, `TEST_REPORT.md`, `PERFORMANCE_REPORT.md` | P0 | M5 (Phase 12) | **VERIFIED** |
