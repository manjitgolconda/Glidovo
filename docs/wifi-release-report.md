# Glidovo v1.1.0 — Dual-Connectivity (Bluetooth + Wi-Fi + Hotspot) & Desktop Receiver Report

> **Date:** 2026-12-27 IST  
> **Android App:** `Glidovo` (`com.glidovo.remote`), `versionCode = 2`, `versionName = "1.1.0"`  
> **Desktop Receiver:** `Glidovo Desktop Receiver` v1.1.0 (`Glidovo-Receiver-Windows-x64.exe`, C# / .NET 8 WinForms, native Win32 `SendInput`)  
> **Protocol:** **GLV2** (Hybrid TCP `48720` reliable + UDP `48720` pointer + mDNS `_glidovo._tcp.local.` + UDP `48721` hotspot discovery)  
> **Scope Completed:** Phases 1–11 (Phase 12 optional Clipboard Sync, File Transfer, and Remote Screen Viewing intentionally deferred)

## 1. Automated Verification Results
| Suite | Result | Details |
|---|---|---|
| **Desktop Receiver (`dotnet test -c Release`)** | **PASS** | **7 / 7 passed**, `0` failed (`641 ms`) — GLV2 codec, ECDH P-256 + HKDF-SHA256, `SequenceTracker`, `PairingManager` lockout/expiry, `HidToWindowsVkMapper`, and **full live TCP+UDP loopback integration test** (QR pair → UDP motion → mouse drag → keyboard → consumer Play/Pause → Unicode text → heartbeat RTT → disconnect failsafe → trusted reconnect) |
| **Desktop Publish (`dotnet publish win-x64`)** | **PASS** | `desktop/publish/Glidovo-Receiver-Windows-x64.exe` (`161,966,336` bytes, self-contained single-file, unsigned) |
| **Android `lintDebug`** | **PASS** | **`0` errors**, **`0` `UnusedResources`**, `22` warnings |
| **Android `recordRoborazziDebug`** | **PASS** | **16 / 16 screenshots** recorded (`wifi_connection.png` and `system_controls.png` visually verified) |
| **Android `testDebugUnitTest`** | **PASS** | **75 / 75 passed**, `0` failed, `0` errors, `0` skipped |
| **Android `assembleDebug assembleRelease`** | **PASS** | `Glidovo-v1.1.0-debug.apk` (`58,982,660` bytes), `Glidovo-v1.1.0-release-unsigned.apk` (`2,975,233` bytes) |

## 2. APK Metadata (`aapt2 dump badging`)
- Package: `com.glidovo.remote` (`versionCode = 2`, `versionName = 1.1.0`, `minSdk = 28`, `targetSdk = 36`)
- Label: `Glidovo`
- Permissions: Bluetooth (`CONNECT`, `SCAN` `neverForLocation`, `ADVERTISE` + legacy ≤30), `VIBRATE`, `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, `CAMERA` (optional, requested only on **Scan QR Code**).
- `allowBackup="false"`, `FileProvider` `exported="false"`.

## 3. Architecture & Documentation Deliverables
- Shared Protocol Spec: [`protocol/glv2-spec.md`](../protocol/glv2-spec.md)
- Dual-Connectivity Architecture: [`docs/architecture/dual-connectivity-architecture.md`](architecture/dual-connectivity-architecture.md)
- Security Threat Model: [`docs/security/threat-model.md`](security/threat-model.md)
- GitHub Workflows: `.github/workflows/desktop.yml`, updated `.github/workflows/release.yml`
- Desktop Source & Tests: `desktop/Glidovo.Desktop.sln`, `desktop/src/Glidovo.Receiver/`, `desktop/tests/Glidovo.Receiver.Tests/`
- Removed obsolete `windows-receiver/`.

## 4. Known Limitations & Unsigned Binary Notice
- **Windows code signing:** `Glidovo-Receiver-Windows-x64.exe` is **not** Authenticode code-signed yet; SmartScreen may show an unknown-publisher warning. Always verify `SHA256SUMS.txt`.
- **Self-contained binary size:** `154.46 MB` (bundles .NET 8 + WinForms runtime so users need zero prerequisites; future optimization can enable `EnableCompressionInSingleFile`).
- **Physical network testing pending:** 2.4 GHz / 5 GHz Wi-Fi RTT benchmarks, Android/Windows mobile hotspot testing, firewall prompt testing, and physical Nothing Phone (2) ↔ Windows 11 end-to-end tests require live hardware (not simulated).
- **Phase 12 deferred:** Clipboard Sync, File Transfer, and Remote Screen Viewing are queued for the next milestone.

## 5. Physical Testing Checklist
- [ ] Run `Glidovo-Receiver-Windows-x64.exe` on Windows 11 and allow Private network firewall prompt (TCP/UDP `48720`, UDP `48721`).
- [ ] Install signed `Glidovo.apk` (`v1.1.0`) on Nothing Phone (2).
- [ ] Test **Bluetooth** mode regression (mouse, keyboard, gestures, media, air mouse).
- [ ] Test **Wi-Fi** discovery (`mDNS` & `UDP`), **QR Code** pairing, **Manual IP + PIN** pairing, and **Trusted** auto-reconnect.
- [ ] Test **Hotspot** mode (phone hotspot ↔ PC, PC hotspot ↔ phone).
- [ ] Verify RTT/packet-loss readout on Connected Device Dashboard (2.4 GHz vs 5 GHz).
- [ ] Verify drag-and-drop & kill Wi-Fi mid-drag/mid-key → zero stuck keys/buttons on PC.
- [ ] Verify **System Controls** (Lock, Desktop, Switch Apps, Task Manager, Screenshot, Sleep/Restart/Shutdown confirmations).
- [ ] Verify **Revoke** on Desktop Receiver immediately disconnects and blocks reconnect.
