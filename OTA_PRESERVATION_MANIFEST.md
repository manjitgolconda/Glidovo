# Glidovo — OTA Update Preservation Manifest

**Captured From:** `main` at `c6458b631d5fc4eaed722c0e464dae5ff7d92317` (`v1.1.1`, `versionCode = 3`)  
**Backup Branch:** `backup/pre-selective-rollback` (`8fa69e68bc8a8a4788b1d3e49cfa41cc59493480`)  
**Visual Baseline Screenshot:** [`docs/screenshots/update_available_dialog_baseline.png`](docs/screenshots/update_available_dialog_baseline.png)  
**Package ID:** `com.glidovo.remote`  
**Signing Keystore:** Local production release keystore (`airlink-release.jks`, alias `upload`, git-ignored; credentials never recorded)

> Every component listed below MUST remain functionally and visually identical after the selective rollback.

---

## 1. Update-Related Source Files & Symbols

| File | Key Symbols & Responsibilities |
| --- | --- |
| `app/src/main/java/com/glidovo/remote/core/update/GlidovoUpdateChecker.kt` | `ReleaseInfo`, `UpdateCheckResult` (`UpdateAvailable`, `UpToDate`, `NoReleasePublished`, `RateLimited`, `Error`), `compareSemVer(current, latest)`, `parseReleaseJson(jsonText, currentVersion)`, `suspend fun checkForUpdates(currentVersion)`. Uses `HttpURLConnection` on `Dispatchers.IO`, `8_000 ms` connect/read timeouts, `Accept: application/vnd.github+json`, `User-Agent: Glidovo-Android/<ver>`, and `If-None-Match` ETag caching (`cachedETag`, `cachedResult`). |
| `app/src/main/java/com/glidovo/remote/features/about/UpdateDialog.kt` | `@Composable fun UpdateAvailableDialog(release, currentVersion, onDownload, onLater, onSkip)`. Non-intrusive AMOLED `Dialog` (`usePlatformDefaultWidth = false`), `widthIn(max = 420.dp)`, `26.dp` rounded card, `#101010` surface with subtle top `#FF3131` gradient (`0.14f`), `1.dp` `#292929` outline, `IconBadge(Icons.Rounded.SystemUpdate, colors.accent, 48.dp)`, bold `"Update Available"` title, `"v$cleanCurrent → ${release.tagName}"`, optional release date & MB size metadata, scrollable release notes box (`heightIn(max = 200.dp)`), primary red `"Download Update"` button (`Icons.Rounded.Download`), `"Skip"` and `"Later"` text buttons. Test tags: `update_available_dialog`, `update_dialog_download`, `update_dialog_skip`, `update_dialog_later`. |
| `app/src/main/java/com/glidovo/remote/features/about/AboutSubScreens.kt` | `AboutGlidovoScreen` (manual **Check for Updates** row with `CircularProgressIndicator` and inline `UpdateStatusCard` showing `UpdateAvailable` / `UpToDate` / `NoReleasePublished` / `RateLimited` / `Error`), `PrivacyPolicyScreen` (update-check disclosure bullet), and `LegalInformationScreen` (bundled `THIRD_PARTY_NOTICES.txt` viewer). |
| `app/src/main/java/com/glidovo/remote/viewmodel/GlidovoViewModel.kt` | `_availableUpdate` / `availableUpdate: StateFlow<ReleaseInfo?>`, `isCheckingForUpdate`, `UPDATE_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L` (6 hours), `checkForUpdateIfDue(force: Boolean = false)` (silently ignores offline/rate-limit/error/up-to-date on automatic launch checks, skips versions matching `dismissedUpdateTag`, guards clock rollback), `dismissUpdatePopup(skipVersion: Boolean)`, and `onAppForegrounded()` trigger. |
| `app/src/main/java/com/glidovo/remote/MainActivity.kt` | Collects `availableUpdate` via `collectAsStateWithLifecycle()`. Renders `UpdateAvailableDialog` when `settings.onboardingDone && availableUpdate != null`. **Download Update** dismisses dialog and opens `pendingUpdate.downloadUrl` via `AppInfo.openExternalUri(context, ...)`; **Later** calls `dismissUpdatePopup(false)`; **Skip** calls `dismissUpdatePopup(true)`. |
| `app/src/main/java/com/glidovo/remote/core/settings/UserSettings.kt` | `dismissedUpdateTag: String? = null`, `lastUpdateCheckMs: Long = 0L`. |
| `app/src/main/java/com/glidovo/remote/core/settings/SettingsRepository.kt` | `PREFS_NAME = "glidovo_prefs"`, `KEY_DISMISSED_UPDATE_TAG = "dismissed_update_tag"`, `KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms"`. Both reset to defaults (`null`, `0L`) inside `resetToDefaults()`. |
| `app/src/main/java/com/glidovo/remote/core/settings/AppInfo.kt` | `GITHUB_USERNAME = "manjitgolconda"`, `GITHUB_REPOSITORY = "manjitgolconda/Glidovo"`, `APK_ASSET_NAME = "Glidovo.apk"`, `REPOSITORY_URL`, `RELEASES_URL`, `LATEST_RELEASE_API_URL = "https://api.github.com/repos/manjitgolconda/Glidovo/releases/latest"`, `DIRECT_APK_DOWNLOAD_URL = "https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk"`, `ISSUES_URL`, `PRIVACY_POLICY_URL`, `THIRD_PARTY_NOTICES_ASSET`, `buildShareText()`, `openExternalUri(context, uriString)`. |

---

## 2. Shared Files (Update Logic + Input/App Logic)

These files contain **both** OTA update code and input/navigation/app code. **Never overwrite them blindly** during rollback — merge selectively:

1. `app/src/main/java/com/glidovo/remote/MainActivity.kt`
2. `app/src/main/java/com/glidovo/remote/viewmodel/GlidovoViewModel.kt`
3. `app/src/main/java/com/glidovo/remote/core/settings/UserSettings.kt`
4. `app/src/main/java/com/glidovo/remote/core/settings/SettingsRepository.kt`
5. `app/src/main/AndroidManifest.xml`
6. `app/build.gradle.kts`
7. `PRIVACY.md`

---

## 3. Android Manifest, Permissions & FileProvider

- **Required for OTA:** `<uses-permission android:name="android.permission.INTERNET" />`
- **FileProvider:** `androidx.core.content.FileProvider` with `authorities="${applicationId}.fileprovider"`, `exported="false"`, `grantUriPermissions="true"`, paths in `app/src/main/res/xml/file_paths.xml` (`shared_apks/`, `shared_qr/` — used by Share Glidovo).
- **Backup Policy:** `android:allowBackup="false"`
- **No `REQUEST_INSTALL_PACKAGES`:** Downloads hand off cleanly to the system browser / installer via `ACTION_VIEW` on the official HTTPS GitHub Releases APK URL, preserving Android's built-in download progress, installation confirmation, and APK signing verification.
- **No background workers / notification channels / foreground services** are used by the OTA system.

---

## 4. Gradle, Versioning & CI/CD Release Configuration

- **Version rule:** Current live public release is `v1.1.1` (`versionCode = 3`). The restored maintenance release MUST use `versionCode >= 4` (proposed: `v1.2.0`, `versionCode = 4`) so existing installs receive it via the in-app update pop-up without uninstalling or losing settings.
- **`app/build.gradle.kts`:**
  - `namespace = "com.glidovo.remote"`, `applicationId = "com.glidovo.remote"`
  - `buildFeatures { compose = true; buildConfig = true }`
  - `base { archivesName.set("Glidovo-v${android.defaultConfig.versionName}") }`
  - Signing config loaded from git-ignored `keystore.properties` or CI env vars (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
- **`.github/workflows/release.yml`:**
  - Triggered by semantic tags `v*.*.*` or `workflow_dispatch`.
  - Runs `:app:lintDebug :app:testDebugUnitTest :app:assembleRelease --no-daemon`, signs & verifies `Glidovo.apk`, generates `SHA256SUMS.txt`, creates `--latest` GitHub Release, verifies public download URL via `curl -fIL`.
- **Release Asset Naming:**
  - Android APK: `Glidovo.apk`
  - Permanent latest URL: `https://github.com/manjitgolconda/Glidovo/releases/latest/download/Glidovo.apk`
  - Checksums: `SHA256SUMS.txt`

---

## 5. OTA Tests & Visual Baseline

- `app/src/test/java/com/glidovo/remote/GlidovoUpdateCheckerTest.kt` (SemVer comparison, JSON parsing, draft/prerelease skipping, up-to-date/fallback URL, malformed JSON)
- `app/src/test/java/com/glidovo/remote/SettingsRepositoryTest.kt` (`dismissedUpdateTag` and `lastUpdateCheckMs` persistence + reset)
- `app/src/test/java/com/glidovo/remote/GlidovoUiScreenshotTest.kt` (`update_available_dialog_renders`)
- Visual baseline image: `docs/screenshots/update_available_dialog_baseline.png`

---

## 6. Honest Implementation Scope Note

**Currently implemented and preserved:**
- Automatic throttled foreground check (6-hour interval, ETag-cached, silent on offline/errors).
- Non-intrusive AMOLED **Update Available** pop-up with **Download Update**, **Later**, and **Skip** (persisted).
- Manual **Check for Updates** in **About Glidovo** with spinner and inline status card.
- SemVer comparison, release notes, date & asset size display.
- Browser handoff to the official signed HTTPS `Glidovo.apk` URL (where Android handles download progress, unknown-app install permission, confirmation, and signature verification).
- Full GitHub Releases API & release workflow integration.

**Intentionally not present in the current implementation (and NOT added during rollback):**
- No in-app `DownloadManager` / `WorkManager` background download service.
- No custom in-app download progress bar or silent installer (`REQUEST_INSTALL_PACKAGES`).
- No update notification channel.
- No standalone client-side SHA-256 check inside the app (Android verifies the APK signature during install; `SHA256SUMS.txt` is published on GitHub Releases for manual verification).
