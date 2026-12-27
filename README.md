<p align="center">
  <img src="docs/assets/glidovo-logo.png" alt="Glidovo Logo" width="128" />
</p>

<h1 align="center">Glidovo</h1>

<p align="center">
  <strong>Wireless control. Effortless connectivity.</strong><br/>
  A fast, modern dual-connectivity Bluetooth HID &amp; encrypted Wi-Fi / Hotspot wireless mouse, touchpad, keyboard, air mouse, and remote controller for Android and Windows.
</p>

<p align="center">
  <a href="https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk">
    <img src="https://img.shields.io/badge/Download%20Android-Glidovo.apk-FF3131?style=for-the-badge&logo=android&logoColor=white" alt="Download Glidovo APK" />
  </a>
  <a href="https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo-Receiver-Windows-x64.exe">
    <img src="https://img.shields.io/badge/Download%20Windows-Desktop%20Receiver-181818?style=for-the-badge&logo=windows&logoColor=white" alt="Download Glidovo Desktop Receiver" />
  </a>
  <a href="https://github.com/manjitgolconda/Glidovo/releases/latest">
    <img src="https://img.shields.io/badge/Version-1.1.0-292929?style=for-the-badge" alt="Version 1.1.0" />
  </a>
  <a href="https://github.com/manjitgolconda/Glidovo/issues">
    <img src="https://img.shields.io/badge/Issues-Report%20Bug-292929?style=for-the-badge&logo=github" alt="Report Issue" />
  </a>
</p>

---

## Screenshots

| Touchpad | Connections (BT / Wi-Fi / Hotspot) | Air Mouse | System Controls | About Glidovo |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/touchpad.png" width="150" /> | <img src="docs/screenshots/wifi_connection.png" width="150" /> | <img src="docs/screenshots/air_mouse.png" width="150" /> | <img src="docs/screenshots/system_controls.png" width="150" /> | <img src="docs/screenshots/about_glidovo.png" width="150" /> |

---

## Key Features
- **Dual Connectivity (`Bluetooth HID` + `Wi-Fi` + `Hotspot`):**
  - **Bluetooth Mode:** Works out of the box with zero desktop software (`Report IDs 1/2/3`).
  - **Wi-Fi Mode:** High-performance local-network control via the **GLV2** protocol (`TCP 48720` reliable + `UDP 48720` pointer datagrams, forward-secret ECDH P-256 + HKDF-SHA256 + `AES-256-GCM`).
  - **Hotspot Mode:** Direct phone-to-PC control without an external router using mDNS + scoped `UDP 48721` discovery, QR code pairing, or manual IP + 6-digit PIN.
- **Glidovo Desktop Receiver (Windows 10/11, C# / .NET 8):** Lightweight system tray + dark AMOLED dashboard, native Win32 `SendInput`, QR/PIN pairing, DPAPI-encrypted trusted device store, launch-at-startup option (`HKCU`), and a `3000 ms` dead-man failsafe releasing all held keys/buttons on disconnect.
- **Precision Touchpad & Gestures:** 1–4 finger gestures, instant tap (`0 ms` option), drag-lock, axis-locked 2-finger scroll with momentum, pinch-to-zoom, and palm rejection.
- **Gyroscope Air Mouse:** Dedicated `glidovo-gyro` thread with One Euro / EMA / Raw smoothing, 4-way rotation compensation, auto/manual calibration, and `Toggle / Hold / Laser` modes.
- **Full Keyboard, Media & System Controls:** 5-tab compact keyboard, full landscape keyboard, media D-pad, live presentation timer, Unicode text input over Wi-Fi, and safe System Controls (Lock, Desktop, Switch Apps, Task Manager, Screenshot, Sleep/Restart/Shutdown with confirmation).
- **Built-In Sharing & Manual Updates:** Android Sharesheet, copy download link, local QR code generator/saver/sharer, `FileProvider` APK share, and manual GitHub Releases API update checker.
- **AMOLED Black, White & Red UI:** High-contrast minimalist design tailored for OLED displays.

## Downloads & Requirements
- **Android App:** [Glidovo.apk](https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk) — Android 9.0 (API 28)+.
- **Windows Desktop Receiver:** [Glidovo-Receiver-Windows-x64.exe](https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo-Receiver-Windows-x64.exe) — Windows 10/11 (x64, self-contained; verify `SHA256SUMS.txt`).
- **Verify Checksums:** [SHA256SUMS.txt](https://github.com/manjitgolconda/Glidovo/releases/latest/download/SHA256SUMS.txt).

## Quick Setup

### Option A — Bluetooth HID (No PC Software)
1. Open **Glidovo**, tap **Get started**, and allow **Nearby devices**.
2. Open **Devices → Make phone discoverable**.
3. On Windows 11: **Settings → Bluetooth & devices → Add device → Bluetooth** and pair from Windows.

### Option B — Wi-Fi or Hotspot (GLV2 Encrypted)
1. Run **`Glidovo-Receiver-Windows-x64.exe`** on your Windows PC and allow Private network access (TCP/UDP `48720`, UDP `48721`).
2. In Glidovo, open **More → Wi-Fi & Hotspot** and pick **Wi-Fi** or **Hotspot**.
3. Tap **Scan QR Code** (point at the receiver dashboard QR), tap a discovered PC to pair with the **6-digit PIN**, or tap **Enter IP**.
4. Approve the pairing dialog on Windows — future reconnects authenticate automatically via Android Keystore & Windows DPAPI.

## Documentation
- [GLV2 Protocol Specification](protocol/glv2-spec.md)
- [Dual-Connectivity Architecture](docs/architecture/dual-connectivity-architecture.md)
- [Security Threat Model](docs/security/threat-model.md)
- [v1.1.0 Release & Verification Report](docs/wifi-release-report.md)
- [Privacy Policy](PRIVACY.md)

## Troubleshooting
- **Wi-Fi PC not discovered:** Ensure phone and PC are on the same network/hotspot and Windows Firewall permits TCP/UDP `48720` and UDP `48721`, or pair directly via **Scan QR Code** / **Enter IP**.
- **Bluetooth paired, but cursor/keys do nothing:** Remove the phone from Windows *Bluetooth & devices*, make Glidovo discoverable, and re-pair from Windows.
- **Wrong typed symbols (Bluetooth):** Set the host keyboard layout to **English (US)**.

## Developer
**Manjit Golconda** — Developer & Maintainer  
**ManjitGolconda Labs** (Software Engineering)  
Hyderabad, Telangana, India

## Licence & Third-Party Notices
- Original modifications and additions: **© 2026 Manjit Golconda** — [ManjitGolconda Labs](https://github.com/manjitgolconda/Glidovo).
- Inherited upstream code and third-party libraries are governed by their respective licences; see [LICENSE](LICENSE), [NOTICE](NOTICE), and [`THIRD_PARTY_NOTICES.txt`](app/src/main/assets/licenses/THIRD_PARTY_NOTICES.txt).
