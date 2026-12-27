# Glidovo — Branding Migration & Final Audit Report

> **Date:** 2026-12-27 IST  
> **Official Identity:** **Glidovo** (`com.glidovo.remote`) · **Precision Beyond Touch.**  
> **Developer & Organisation:** **Manjit Golconda** · **ManjitGolconda Labs** (Software Engineering, Hyderabad, Telangana, India)  
> **Version:** `1.0.0` (`versionCode = 1`)  
> **Copyright:** Copyright © 2026 Manjit Golconda (for original modifications and additions)

## 1. Completed Scope
- **P0 — Developer Identity & External Links:**
  - Replaced all active upstream redirects (`prajwal032004/hid-remote`) in **Settings → About** and **WelcomeScreen**.
  - Centralised identity, Bluetooth HID SDP labels, and optional external URLs in [`AppInfo.kt`](../app/src/main/java/com/glidovo/remote/core/settings/AppInfo.kt).
  - External links default to empty (`""`) and stay **hidden** until verified developer URLs are supplied — zero fallback to the upstream repository, zero fake URLs, and zero upstream update-checker endpoints.
- **P1 — Application Rebranding & Package Migration:**
  - Migrated all Kotlin source, unit test, and instrumented test packages to `com.glidovo.remote` (old `com/glidovo_mg` folders removed).
  - Renamed legacy internal symbols: `GlidovoViewModel`, `GlidovoTheme`, `GlidovoApp`, `GlidovoBottomBar`, `GlidovoWifiProtocol`, `GlidovoUiScreenshotTest`.
  - Updated `settings.gradle.kts` (`Glidovo`), `app/build.gradle.kts` (`com.glidovo.remote`, `base.archivesName = "Glidovo-v1.0.0"`), `strings.xml`, `BluetoothHidManager` SDP metadata (`Glidovo` / `Glidovo Wireless Mouse and Keyboard` / `ManjitGolconda Labs`), `SettingsRepository` (`glidovo_prefs` with legacy migration chain), and `.github/workflows/android.yml` (`glidovo-debug-apk`).
- **P2 — Rebuilt About, Developer, Links & Legal UI:**
  - Aligned AMOLED palette strictly to `#000000`, `#101010`, `#181818`, `#292929`, `#FFFFFF`, `#A0A0A0`, `#FF3131`.
  - Rebuilt **Settings → About** with the Application Information Card, Developer Card (`Manjit Golconda` / `Developer & Maintainer` / `ManjitGolconda Labs` / `Hyderabad, India`), and 11-row Application Links card (7 conditional external + 4 always-available offline/in-app).
  - Added dedicated **Privacy Policy**, **Open-Source Licences**, and **Credits** screens (`features/about/AboutSubScreens.kt`).
- **P3 — Licence Compliance & Documentation:**
  - Root `LICENSE` preserved verbatim; exact copy bundled inside APK at `assets/licenses/UPSTREAM_HID_REMOTE_LICENSE.txt` (`1,116` bytes).
  - Added `NOTICE` and full documentation suite (`docs/branding-audit.md`, `docs/developer-configuration.md`, `docs/branding-migration-report.md`, `docs/licence-verification.md`, `docs/final-testing-report.md`).
- **P4 — Build, Verification & APK Naming:**
  - Produced `Glidovo-v1.0.0-debug.apk` and `Glidovo-v1.0.0-release-unsigned.apk` with verified `aapt2` metadata and zero `INTERNET` permission.

## 2. Final Recursive Audit — Allowlisted Remaining Matches (`app/src`, `.github`, Gradle)

| Location | Match | Allowlist Reason |
|---|---|---|
| `app/src/main/assets/licenses/UPSTREAM_HID_REMOTE_LICENSE.txt:3` | `Copyright (c) 2026 Prajwal A B (github.com/prajwal032004)` | **Required legal attribution** (verbatim MIT licence inside APK) |
| `app/src/main/java/.../features/about/AboutSubScreens.kt:59` | `Copyright (c) 2026 Prajwal A B (github.com/prajwal032004)` | **Required legal attribution** (fallback if asset read ever fails) |
| `app/src/main/java/.../core/settings/AppInfo.kt:46–49` | `UPSTREAM_PROJECT_NAME`, `UPSTREAM_AUTHOR`, `UPSTREAM_GITHUB_USER`, `UPSTREAM_REPO_URL` | **Required legal attribution** (used exclusively in Licences & Credits) |
| `app/src/main/java/.../core/settings/AppInfo.kt:55–84` | `https://github.com/$it` | **URL builder** for configured Glidovo developer handle/repo (returns `null` while empty) |
| `app/src/main/java/.../core/settings/SettingsRepository.kt:183` | `listOf("glidovo_mg_prefs", "airlink_prefs", "hid_remote_prefs")` | **Technical migration fallback** preserving existing local user preferences |
| `app/src/main/java/.../core/bluetooth/BluetoothHidManager.kt:39`, `HidConstants.kt:7`, `HidReportSender.kt:13`, `GyroPointer.kt:23` | `upstream hid-remote` in KDoc comments | **Historical engineering notes** documenting descriptor/QoS compatibility |
| `app/src/main/java/.../core/wifi/GlidovoWifiProtocol.kt:35` | `windows-receiver/Protocol/AirLinkPacket.cs` | **Technical cross-reference** to optional C# receiver source file |
| `app/src/test/java/.../GlidovoBrandingAndConfigTest.kt:53–73` | `prajwal032004`, `hid-remote`, `AirLink` | **Automated test assertions** verifying non-leakage in share text & MIT preservation |

## 3. Remaining Developer Details to Configure
Fill these in [`AppInfo.kt`](../app/src/main/java/com/glidovo/remote/core/settings/AppInfo.kt) once verified:
- `GITHUB_USERNAME`
- `GITHUB_REPOSITORY`
- `DEVELOPER_EMAIL`
- `WEBSITE_URL`
- `PRIVACY_POLICY_URL`
- `PLAY_STORE_URL` / `DOWNLOAD_URL`

## 4. Remaining Manual Steps
- Sign `app/build/outputs/apk/release/Glidovo-v1.0.0-release-unsigned.apk` locally with your existing keystore using `apksigner.bat` (never share or commit keystore passwords).
- Complete live Windows 11 Bluetooth pairing verification under the new `Glidovo` HID SDP identity.
- Optionally re-run `.\gradlew.bat recordRoborazziDebug` if you want updated PNG snapshots exported to disk.
