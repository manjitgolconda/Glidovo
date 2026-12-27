# Glidovo — Project-Wide Branding Audit

> **Audit Date:** 2026-12-27 IST  
> **Scope:** Full repository inspection (`app/src`, `app/build.gradle.kts`, `settings.gradle.kts`, `.github`, `docs/user-guide`, `docs/development`, `docs/release`, `LICENSE`, `NOTICE`, `README.md`, tests, and resources).

## Classification Legend
1. **Active application branding** — visible app name, tagline, UI labels, icons, APK filenames.
2. **Developer identity** — author, organisation, role, location, copyright notices.
3. **External operational link** — GitHub profile, repo, releases/updates, bug report, feature request, share text, browser intents.
4. **Technical identifier** — `applicationId`, `namespace`, package paths, ViewModel/Theme names, SharedPreferences, thread names, CI artifact names.
5. **Required legal attribution** — verbatim upstream MIT `LICENSE`, copyright, `Open-Source Licences` & `Credits` screens.
6. **Historical documentation** — earlier `CHANGELOG.md` entries and reverse-engineering audit docs (`docs/00-*` through `docs/15-*`).
7. **Third-party dependency reference** — Gradle wrapper URLs, AndroidX/Kotlin/Jetpack/Robolectric references.

## Findings & Resolution Table

| # | File Path | Existing Value | Classification | Action / Replacement | Reason |
|---:|---|---|---|---|---|
| 1 | `app/build.gradle.kts` | `namespace` / `applicationId = "com.glidovo_mg.remote"` | 4. Technical identifier | `com.glidovo.remote` + `base.archivesName = "Glidovo-v1.0.0"` | Align with official Glidovo identity and dynamic APK naming |
| 2 | `settings.gradle.kts` | `rootProject.name = "Glidovo.mg"` | 4. Technical identifier | `rootProject.name = "Glidovo"` | Official application name |
| 3 | `app/src/main/res/values/strings.xml` | `app_name = "Glidovo.mg"`, minimal strings | 1. Active application branding | `app_name = "Glidovo"`, `app_tagline = "Precision Beyond Touch."`, plus About/Developer/Links/Legal strings | Centralise localised user-facing text |
| 4 | `app/src/main/java/.../core/settings/AppInfo.kt` | `APP_NAME = "Glidovo.mg"`, `AUTHOR = "ManjitGolconda Labs"`, upstream URL used broadly | 2. Developer identity / 3. External operational link | Full authoritative `AppInfo` with empty configurable external fields, null-safe getters, safe `openExternalUri()`, and isolated upstream legal constants | Single source of truth; prevents upstream fallback |
| 5 | `app/src/main/java/.../features/settings/SettingsScreen.kt` | `AboutLinks` pointed Developer, Source, Updates, and Bug Report to `AppInfo.UPSTREAM_REPO_URL` (`prajwal032004/hid-remote`) | 3. External operational link (**P0**) | Rebuilt About Card + Developer Card (`Manjit Golconda`, `ManjitGolconda Labs`, `Hyderabad, India`) + 11 safe Application Links rows; external rows hidden when unconfigured | Eliminates misattributed profile, support, and update links |
| 6 | `app/src/main/java/.../ui/components/WelcomeScreen.kt` | Footer pill opened `AppInfo.UPSTREAM_REPO_URL` on tap | 3. External operational link (**P0**) | Removed upstream link click handler; only clickable when `AppInfo.websiteUrl != null` | Prevents redirecting new users to upstream repo |
| 7 | `app/src/main/java/.../ui/screens/MoreScreen.kt` | Footer credited upstream directly and lacked legal/privacy entries | 1. Active application branding | Updated footer to `Glidovo`, `Precision Beyond Touch.`, `ManjitGolconda Labs`, `Copyright © 2026 Manjit Golconda`; added Privacy Policy & Open-Source Licences rows | Consistent identity and accessible legal screens |
| 8 | `app/src/main/java/.../core/bluetooth/BluetoothHidManager.kt` | SDP used `APP_NAME` / `"$APP_NAME — $TAGLINE"` / `DEVELOPER`; KDoc said `"AirLink"` | 1. Active application branding / 4. Technical identifier | SDP uses `AppInfo.HID_NAME = "Glidovo"`, `HID_DESCRIPTION = "Glidovo Wireless Mouse and Keyboard"`, `HID_PROVIDER = "ManjitGolconda Labs"`; KDoc updated | Exact Bluetooth identity without altering HID descriptor/QoS |
| 9 | `app/src/main/java/.../core/settings/SettingsRepository.kt` | `PREFS_NAME = "glidovo_mg_prefs"` | 4. Technical identifier | `PREFS_NAME = "glidovo_prefs"` with legacy fallback chain (`glidovo_mg_prefs`, `airlink_prefs`, `hid_remote_prefs`) | Clean prefs name while preserving existing user data |
| 10 | `app/src/main/java/.../viewmodel/AirLinkViewModel.kt` | Filename & class `AirLinkViewModel` | 4. Technical identifier | Renamed to `GlidovoViewModel.kt` / `GlidovoViewModel` | Removes legacy internal branding |
| 11 | `app/src/main/java/.../ui/theme/Theme.kt` | `AirLinkTheme` | 4. Technical identifier | Renamed to `GlidovoTheme` | Removes legacy internal branding |
| 12 | `app/src/main/java/.../MainActivity.kt` | `AirLinkApp`, `AirLinkBottomBar`, `AirLinkViewModel`, `AirLinkTheme` | 4. Technical identifier | `GlidovoApp`, `GlidovoBottomBar`, `GlidovoViewModel`, `GlidovoTheme`; wired `PRIVACY_POLICY`, `LICENCES`, `CREDITS` | Clean identity and navigation |
| 13 | `app/src/main/java/.../core/wifi/AirLinkWifiProtocol.kt` | Filename `AirLinkWifiProtocol.kt` | 4. Technical identifier | Renamed to `GlidovoWifiProtocol.kt` (protocol wire compatibility retained) | Clean filename |
| 14 | `app/src/main/java/.../ui/theme/Color.kt` | Slightly different neutral grays | 1. Active application branding | Set `#000000`, `#101010`, `#181818`, `#292929`, `#FFFFFF`, `#A0A0A0`, `#FF3131` | Matches exact Glidovo AMOLED palette |
| 15 | `app/src/main/java/.../features/airmouse/AirMouseController.kt` | KDoc referenced `airlink-gyro` | 4. Technical identifier | Updated KDoc to `glidovo-gyro` (code already uses `glidovo-gyro`) | Matches runtime thread name |
| 16 | `app/src/main/java/.../core/hid/HidReportSender.kt`, `PointerAccelerator.kt` | KDoc referenced `AirLink` | 4. Technical identifier | Updated KDoc to `Glidovo` | Removes stale doc labels |
| 17 | `app/src/main/res/drawable/ic_launcher_{background,monochrome}.xml` | Comments referenced `Glidovo.mg` | 1. Active application branding | Updated comments to `Glidovo` | Consistency |
| 18 | `.github/workflows/android.yml` | Artifact name `hid-remote-debug-apk` | 4. Technical identifier | `glidovo-debug-apk` | Correct CI artifact branding |
| 19 | `app/src/test/.../AirLinkUiScreenshotTest.kt` | Filename/class/output path referenced `AirLink` | 4. Technical identifier | Renamed to `GlidovoUiScreenshotTest.kt`, output `build/outputs/glidovo-screenshots/`, added 3 new screen tests | Clean test suite |
| 20 | `app/src/test/.../ExampleRobolectricTest.kt`, `SettingsRepositoryTest.kt` | Asserted `Glidovo.mg`, `com.glidovo_mg.remote.debug`, `hello@airlink` | 4. Technical identifier | Updated assertions to `Glidovo`, `com.glidovo.remote.debug`, `Manjit Golconda`, `ManjitGolconda Labs`, `hello@glidovo` | Accurate automated verification |
| 21 | `LICENSE` & `assets/licenses/UPSTREAM_HID_REMOTE_LICENSE.txt` | `Copyright (c) 2026 Prajwal A B (github.com/prajwal032004)` | 5. Required legal attribution | **Preserved verbatim** + bundled inside APK assets + `NOTICE` added | MIT License legal compliance |
| 22 | `docs/00-*` through `docs/15-*`, earlier `CHANGELOG.md` entries | References to upstream `hid-remote` and earlier AirLink milestones | 6. Historical documentation | **Intentionally retained** | Preserves accurate engineering & audit history |
| 23 | `gradlew`, `gradlew.bat`, `gradle.properties`, `libs.versions.toml` | Gradle/Apache/Jetpack/Robolectric URLs | 7. Third-party dependency reference | **Intentionally retained** | Required build & dependency metadata |
