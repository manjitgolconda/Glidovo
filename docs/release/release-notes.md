# Glidovo v1.0.0 — Release Notes & Comparison

> **Developer:** Manjit Golconda · **Organisation:** ManjitGolconda Labs (Hyderabad, Telangana, India)  
> **Copyright:** Copyright © 2026 Manjit Golconda (for original modifications and additions)  
> **Upstream Base:** `prajwal032004/hid-remote` v1.0.0 (`041413f2aee6b558312af9b399284c94fe4c02ec`), MIT License  
> **Attribution:** Full MIT License text and copyright notice for **Prajwal A B (`github.com/prajwal032004`)** are preserved in `LICENSE`, `NOTICE`, and inside the app under **Settings → About → Open-Source Licences**.

## Identity & Engineering Summary

| Area | Upstream `hid-remote` v1.0.0 | Glidovo v1.0.0 |
|---|---|---|
| Application Name | `HID Remote` | **`Glidovo`** |
| Tagline | — | **`Precision Beyond Touch.`** |
| Package / App ID | `io.github.prajwal032004.hidremote` | **`com.glidovo.remote`** |
| Developer / Org | Prajwal A B | **Manjit Golconda · ManjitGolconda Labs** |
| Theme / Palette | Cyan `#22D3EE` / Dark Blue `#0A0E17` | **AMOLED `#000000`, `#101010`, `#181818`, `#292929`, White `#FFFFFF`, Signal Red `#FF3131`** |
| Bluetooth SDP | HID Remote | **`Glidovo` / `Glidovo Wireless Mouse and Keyboard` / `ManjitGolconda Labs`** |
| About & Legal UI | Links pointed to upstream repo | **Dedicated About Card, Developer Card, 11-row safe Links, Privacy Policy, Open-Source Licences, Credits** |
| External Links | Hardcoded upstream URLs | **Centralised in `AppInfo.kt`; unconfigured links hidden (zero upstream fallback)** |
| Update Checker | None (previously linked upstream releases) | **No upstream endpoint; hidden until verified Glidovo repo is configured** |
| APK Output Naming | `app-debug.apk` / `app-release-unsigned.apk` | **`Glidovo-v1.0.0-debug.apk` / `Glidovo-v1.0.0-release-unsigned.apk`** |
| Backup Privacy | `allowBackup="true"` | **`allowBackup="false"`** |
| `INTERNET` Permission | None | **None** (enforced by automated tests) |

## Signing Configuration
Release builds read signing credentials from `keystore.properties` (git-ignored) or CI environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). Without credentials configured for Gradle, `assembleRelease` outputs an unsigned R8-shrunk APK that can be signed separately with `apksigner.bat`.
