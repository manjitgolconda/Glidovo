<p align="center">
  <img src="docs/assets/glidovo-logo.png" alt="Glidovo Logo" width="128" />
</p>

<h1 align="center">Glidovo</h1>

<p align="center">
  <strong>Wireless control. Effortless connectivity.</strong><br/>
  A fast, modern Bluetooth wireless mouse, precision touchpad, keyboard, air mouse, and media remote for Android.
</p>

<p align="center">
  <a href="https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk">
    <img src="https://img.shields.io/badge/Download-Glidovo.apk-FF3131?style=for-the-badge&logo=android&logoColor=white" alt="Download Glidovo APK" />
  </a>
  <a href="https://github.com/manjitgolconda/Glidovo/releases/latest">
    <img src="https://img.shields.io/badge/Version-1.0.0-181818?style=for-the-badge" alt="Version 1.0.0" />
  </a>
  <a href="https://github.com/manjitgolconda/Glidovo/issues">
    <img src="https://img.shields.io/badge/Issues-Report%20Bug-292929?style=for-the-badge&logo=github" alt="Report Issue" />
  </a>
</p>

---

## Screenshots

| Touchpad | Keyboard | Air Mouse | Media Remote | About Glidovo |
| :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/touchpad.png" width="160" /> | <img src="docs/screenshots/keyboard_sheet.png" width="160" /> | <img src="docs/screenshots/air_mouse.png" width="160" /> | <img src="docs/screenshots/media_remote.png" width="160" /> | <img src="docs/screenshots/about_glidovo.png" width="160" /> |

---

## Key Features
- **Pure Bluetooth HID — No PC Software Needed:** Connects as a composite Bluetooth keyboard, mouse, and consumer media device (`Report IDs 1/2/3`).
- **Low-Latency Dual-Lane HID Engine:** Urgent clicks and releases preempt bulk typing with zero-allocation scratch buffers and 4 selectable profiles (`Balanced 8 ms`, `Ultra 4 ms`, `Precision 8 ms`, `Battery 16 ms`).
- **Precision Touchpad & Gestures:** 1–4 finger gestures, instant tap (`0 ms` option), tap-to-drag, axis-locked 2-finger scroll with momentum, pinch-to-zoom, and palm rejection.
- **Gyroscope Air Mouse:** Dedicated `glidovo-gyro` sensor thread with One Euro / EMA / Raw smoothing, 4-way rotation compensation, auto & manual calibration, and `Toggle / Hold / Laser` modes.
- **Full Keyboard & Presentation Remote:** 5-tab compact keyboard (`Keys / Num / Fn / Shortcuts / Type`), full landscape keyboard with side pad, media D-pad, live presentation timer, and custom shortcut editor.
- **Built-In Sharing & Manual Updates:** Share via Android Sharesheet, copy direct download link, generate/save/share a local QR code, share the APK via `FileProvider` (with split-APK fallback), and manually check GitHub Releases for updates.
- **AMOLED Black, White & Red UI:** Minimalist high-contrast design tailored for OLED displays.

## Supported Devices & Requirements
- **Android Phone:** Android 9.0 (API 28) or newer with Bluetooth HID Device profile support.
- **Host Devices:** Windows 10/11, macOS, Linux, ChromeOS, and Android TV.

## Installation
1. Download the latest signed release: **[Glidovo.apk](https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk)**
2. Open `Glidovo.apk` on your phone and allow *Install unknown apps* if prompted.
3. Verify the APK checksum using `Glidovo.apk.sha256` attached to each release if desired.

## Connecting via Bluetooth (Windows 11 / PC)
> Always initiate pairing **from the computer**, not from Android's Bluetooth settings, so the host detects the composite Keyboard + Mouse + Media descriptor.

1. Open **Glidovo**, tap **Get started**, and allow **Nearby devices**.
2. Open the status bar → **Devices** → **Make phone discoverable**.
3. On Windows 11: **Settings → Bluetooth & devices → Add device → Bluetooth**.
4. Select your phone and confirm the pairing PIN on both screens.
5. Wait up to 30 seconds on first connection while Windows installs HID drivers.

## Troubleshooting
- **Paired, but cursor/keys do nothing:** Remove the phone from Windows *Bluetooth & devices*, open Glidovo, make discoverable, and re-pair from Windows.
- **Phone's own Bluetooth controller paused:** Android pauses the phone's HID Host role while an HID Device app is active. Glidovo releases registration 60 seconds after you leave the app (unless *Stay connected in background* is enabled).
- **Wrong typed symbols:** Set the host computer's keyboard layout to **English (US)**.

## Privacy
- Zero ads, zero analytics, zero accounts, and `allowBackup="false"`.
- `INTERNET` permission is used **only** when you manually tap **Check for Updates** in **About Glidovo**.
- See [PRIVACY.md](PRIVACY.md) for full details.

## Report an Issue
Found a bug or have a feature suggestion? Open an issue at [github.com/manjitgolconda/Glidovo/issues](https://github.com/manjitgolconda/Glidovo/issues).

## Developer
**Manjit Golconda** — Developer & Maintainer  
**ManjitGolconda Labs** (Software Engineering)  
Hyderabad, Telangana, India

## Licence & Third-Party Notices
- Original modifications and additions: **© 2026 Manjit Golconda** — [ManjitGolconda Labs](https://github.com/manjitgolconda/Glidovo).
- Inherited upstream code and third-party libraries are governed by their respective licences; see [LICENSE](LICENSE), [NOTICE](NOTICE), and the bundled [`THIRD_PARTY_NOTICES.txt`](app/src/main/assets/licenses/THIRD_PARTY_NOTICES.txt).
