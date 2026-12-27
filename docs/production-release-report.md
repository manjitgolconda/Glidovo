# Glidovo v1.0.0 — Production Release & GitHub Deployment Report

> **Date:** 2026-12-27 IST  
> **Application:** **Glidovo** (`com.glidovo.remote`) · **Version:** `1.0.0` (`versionCode = 1`)  
> **Developer & Organisation:** **Manjit Golconda** · **ManjitGolconda Labs** (Software Engineering, Hyderabad, Telangana, India)  
> **GitHub Repository:** `https://github.com/manjitgolconda/Glidovo`  
> **Direct Latest APK URL:** `https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk`

## 1. Branding & UI Cleanup
- Removed all upstream branding, original developer cards, original repository buttons, duplicate Credits screens, and obsolete upstream `release/HID-Remote-v1.0.0.apk` / `docs/assets/*` files from the primary product UI and repository.
- Replaced with **Glidovo** (`Wireless control. Effortless connectivity.`), **Manjit Golconda**, **ManjitGolconda Labs**, and the new pure AMOLED black + white cursor + red signal arcs logo/icon.
- Preserved all legally required MIT licence text, original copyright, and third-party Apache 2.0 notices in root `LICENSE`, `NOTICE`, and the bundled APK asset `assets/licenses/THIRD_PARTY_NOTICES.txt` (`2,450` bytes, accessible via **About Glidovo → Legal Information**).

## 2. Newly Implemented Production Features
- **Redesigned About Glidovo (`AboutGlidovoScreen`):** Premium AMOLED card with logo, tagline, dynamic version & build number, developer card, **Check for Updates**, **Share Glidovo**, **GitHub Repository**, **Report an Issue**, **Privacy Policy**, and **Legal Information**.
- **Share Glidovo (`ShareGlidovoSection` + `GlidovoShareHelper`):**
  - **Share with Friends** — native Android Sharesheet (`ACTION_SEND`, `Intent.createChooser`) with exact Glidovo message and official download URL.
  - **Copy Download Link** — one-tap clipboard copy with confirmation Snackbar.
  - **Share via QR Code** — local ZXing QR bitmap generation (zero network calls), in-app preview dialog, **Save QR** via scoped `MediaStore` (zero storage permissions), and **Share QR** via `FileProvider`.
  - **Share APK** — secure `FileProvider` APK sharing with automatic split-APK fallback to the official download link.
- **Manual In-App Update Checker (`GlidovoUpdateChecker`):** On-demand GitHub Releases API check with ETag caching, SemVer comparison, inline release notes, download size, **Download Update** button, rate-limit handling, and graceful offline/404 handling.
- **Automated Release Pipeline (`.github/workflows/release.yml`):** Tag-triggered (`v*.*.*`) GitHub Actions workflow covering lint, unit tests, release build, secret-based APK signing, `apksigner verify`, `Glidovo.apk` rename, SHA-256 generation, GitHub Release publishing, and unauthenticated URL verification.
- **Polished Documentation:** `README.md` with fresh Roborazzi screenshots from `docs/screenshots/`, `PRIVACY.md`, and updated `.gitignore` keeping APKs and keystores out of Git.

## 3. Build, Test, Lint & Security Results
- `lintDebug`: **PASS** — **`0` errors**, **`0` `UnusedResources`**, `20` warnings
- `recordRoborazziDebug`: **PASS** — **14 / 14** fresh screenshots exported
- `testDebugUnitTest`: **PASS** — **70 / 70 passed**, `0` failed, `0` errors, `0` skipped
- `assembleDebug assembleRelease`: **PASS**
  - `Glidovo-v1.0.0-debug.apk`: `58,513,436` bytes (`55.80 MB`, `com.glidovo.remote.debug`)
  - `Glidovo-v1.0.0-release-unsigned.apk`: `2,667,565` bytes (`2.54 MB`, `com.glidovo.remote`)
- **Security & Privacy Audit:**
  - `allowBackup="false"` enforced.
  - `FileProvider` is `exported="false"` exposing only `cache/shared_apks` and `cache/shared_qr`.
  - Permissions restricted strictly to Bluetooth (`CONNECT`, `SCAN` `neverForLocation`, `ADVERTISE` + legacy ≤30), `VIBRATE`, and manual-update `INTERNET`. Zero storage/camera/mic/contacts/background-location permissions.
  - Zero signing keystores, passwords, tokens, or secrets committed to Git.

## 4. Remaining Manual Steps (Signing & First Public Release)
1. **Sign `Glidovo.apk` locally** using your existing keystore (never commit or share the password):
   ```powershell
   & "C:\Users\Lenovo\AppData\Local\Android\Sdk\build-tools\36.1.0\apksigner.bat" sign --ks D:\AirLink\airlink-release.jks --ks-key-alias upload --out D:\AirLink\app\build\outputs\apk\release\Glidovo.apk D:\AirLink\app\build\outputs\apk\release\Glidovo-v1.0.0-release-unsigned.apk
   & "C:\Users\Lenovo\AppData\Local\Android\Sdk\build-tools\36.1.0\apksigner.bat" verify --verbose D:\AirLink\app\build\outputs\apk\release\Glidovo.apk
   Get-FileHash D:\AirLink\app\build\outputs\apk\release\Glidovo.apk -Algorithm SHA256
   ```
2. **Publish `v1.0.0` Release** so `https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk` goes live immediately:
   - Upload `Glidovo.apk` and `Glidovo.apk.sha256` on GitHub under **Releases → Draft a new release → tag `v1.0.0`**, OR
   - Add Actions secrets (`SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`) and push tag `v1.0.0` to trigger `.github/workflows/release.yml` automatically.
3. **Physical Hardware Verification:** Test Bluetooth HID pairing, Share Glidovo flows, QR scanning, and manual Update Checker on Android hardware with Windows 11.
