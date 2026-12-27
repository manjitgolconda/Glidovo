# Glidovo — Current State (GSD)

- **Updated**: 2026-12-27 IST
- **Official Identity**: **Glidovo** (`com.glidovo.remote`), `versionCode = 1`, `versionName = "1.0.0"`
- **Developer / Organisation**: Manjit Golconda · ManjitGolconda Labs (Hyderabad, Telangana, India)
- **GitHub Repository**: `https://github.com/manjitgolconda/Glidovo`
- **Verification**:
  - `lintDebug`: **PASS** (`0` errors, `0` `UnusedResources`, `20` warnings)
  - `recordRoborazziDebug`: **PASS** (`14 / 14` fresh screenshots)
  - `testDebugUnitTest`: **PASS** (`70 / 70` passed, `0` failed, `0` errors, `0` skipped)
  - `assembleDebug assembleRelease`: **PASS** (`Glidovo-v1.0.0-debug.apk`, `Glidovo-v1.0.0-release-unsigned.apk`)
- **Remaining Manual Actions**:
  - Sign `Glidovo.apk` locally with existing keystore and publish GitHub Release `v1.0.0` (or configure GitHub Actions signing secrets and push tag `v1.0.0`).
  - Verify live install, Windows 11 Bluetooth pairing, Share Glidovo, QR scanning, and manual Update Checker on a physical Android device.
