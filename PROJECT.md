# AirLink — Project Overview (GSD)

## Mission
Transform the MIT-licensed open-source Android Bluetooth HID project `prajwal032004/hid-remote` (v1.0.0) into **AirLink** (`com.manjit.airlink`): a high-performance, low-latency, privacy-first wireless mouse, precision touchpad, keyboard, air mouse, multimedia controller, and presentation remote targeting **Nothing Phone (2)** (Nothing OS 4, 120 Hz) ↔ **Lenovo 82K1** (Windows 11, i5-11320H, 16 GB RAM, GTX 1650).

## Core Principles
1. **Evidence-first engineering**: Every architectural claim cites exact source files and lines; never fabricate measurements or hardware test results.
2. **Preserve working Bluetooth compatibility**: Keep the proven HID descriptor layout (`Report ID 1/2/3`) byte-compatible so paired Windows hosts continue working without re-pairing issues.
3. **Zero-compromise privacy**: Default Bluetooth build variant declares **no `INTERNET` permission**; zero analytics, ads, or accounts.
4. **Latency is Priority #1**: Eliminate avoidable processing delays, allocations, head-of-line blocking, and unnecessary tap-window stalls — while preserving button/key release integrity and never blindly removing radio pacing.
5. **Nothing OS aesthetic**: Pure AMOLED black (`#000000`), elevated matte surfaces (`#101010` / `#191919`), crisp white (`#FFFFFF`), muted secondary (`#929292`), Signal Red accent (`#FF3131`), Connected Green (`#36E58C`).
6. **Attribution**: Preserve original MIT License and credit Prajwal A B (`github.com/prajwal032004`).

## Repository & Branches
- **Project Path**: `D:\AirLink` (standalone, isolated from `D:\intrusence-main`)
- **Upstream Baseline Tag**: `upstream-baseline` → `041413f2aee6b558312af9b399284c94fe4c02ec` (`main`)
- **Active Development Branch**: `feature/airlink-development`

