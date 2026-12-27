<p align="center">
  <img src="docs/assets/glidovo-logo.png" alt="Glidovo Logo" width="128" />
</p>

<h1 align="center">Glidovo</h1>

<p align="center">
  <strong>Wireless control. Effortless connectivity.</strong><br/>
  A fast, lightweight Bluetooth HID wireless mouse, touchpad, keyboard, air mouse, and media remote controller for Android — with zero desktop software required.
</p>

<p align="center">
  <a href="https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk">
    <img src="https://img.shields.io/badge/Download%20Android-Glidovo.apk-FF3131?style=for-the-badge&logo=android&logoColor=white" alt="Download Glidovo APK" />
  </a>
  <a href="https://github.com/manjitgolconda/Glidovo/releases/latest">
    <img src="https://img.shields.io/badge/Version-1.2.0-292929?style=for-the-badge" alt="Version 1.2.0" />
  </a>
  <a href="https://github.com/manjitgolconda/Glidovo/issues">
    <img src="https://img.shields.io/badge/Issues-Report%20Bug-292929?style=for-the-badge&logo=github" alt="Report Issue" />
  </a>
</p>

---

## Screenshots

| Touchpad | Air Mouse | Keyboard | Media Remote | About Glidovo |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/touchpad.png" width="150" /> | <img src="docs/screenshots/air_mouse.png" width="150" /> | <img src="docs/screenshots/keyboard_sheet.png" width="150" /> | <img src="docs/screenshots/media_remote.png" width="150" /> | <img src="docs/screenshots/about_glidovo.png" width="150" /> |

---

## Key Features
- **Zero-Setup Bluetooth HID:** Works directly with Windows, macOS, Linux, and Android TV over standard Bluetooth HID (`Report IDs 1/2/3`) — no companion desktop app required.
- **Precision Touchpad & Gestures:** 1–4 finger gestures, instant tap (`0 ms` option), drag-lock, axis-locked 2-finger scroll with momentum, pinch-to-zoom, and palm rejection.
- **Gyroscope Air Mouse:** Dedicated `glidovo-gyro` thread with One Euro / EMA / Raw smoothing, 4-way rotation compensation, auto/manual calibration, and `Toggle / Hold / Laser` modes.
- **Full Keyboard & Media Remote:** Compact keyboard with Keys, Fn, Shortcuts, Num, and Type tabs, full landscape keyboard with optional side touchpad, media D-pad, and live presentation timer.
- **Built-In Sharing & Automatic Update Popup:** Android Sharesheet, copy download link, local QR code generator/saver/sharer, `FileProvider` APK share, and a throttled (6-hour) in-app update popup backed by the official GitHub Releases API.
- **AMOLED Black, White & Red UI:** High-contrast minimalist design tailored for OLED displays.

## Downloads & Requirements
- **Android App:** [Glidovo.apk](https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk) — Android 9.0 (API 28)+.
- **Verify Checksums:** [SHA256SUMS.txt](https://github.com/manjitgolconda/Glidovo/releases/latest/download/SHA256SUMS.txt).

## Quick Setup (Bluetooth HID)
1. Open **Glidovo**, tap **Get started**, and allow **Nearby devices**.
2. Open **Devices → Make phone discoverable**.
3. On Windows 11: **Settings → Bluetooth & devices → Add device → Bluetooth** and pair from Windows.

## Documentation
- [Privacy Policy](PRIVACY.md)
- [Changelog](CHANGELOG.md)
- [Developer Configuration](docs/developer-configuration.md)

## Troubleshooting
- **Bluetooth paired, but cursor/keys do nothing:** Remove the phone from Windows *Bluetooth & devices*, make Glidovo discoverable, and re-pair from Windows.
- **Wrong typed symbols:** Set the host keyboard layout to **English (US)**.

## Developer
**Manjit Golconda** — Developer & Maintainer  
**ManjitGolconda Labs** (Software Engineering)  
Hyderabad, Telangana, India

## Licence & Third-Party Notices
- Original modifications and additions: **© 2026 Manjit Golconda** — [ManjitGolconda Labs](https://github.com/manjitgolconda/Glidovo).
- Inherited upstream code and third-party libraries are governed by their respective licences; see [LICENSE](LICENSE), [NOTICE](NOTICE), and [`THIRD_PARTY_NOTICES.txt`](app/src/main/assets/licenses/THIRD_PARTY_NOTICES.txt).
