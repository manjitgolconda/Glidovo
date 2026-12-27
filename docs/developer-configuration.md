# Glidovo — Developer Configuration Guide

All active application branding, developer metadata, Bluetooth HID identity, and external destinations are centralised in a single Kotlin object:

[`app/src/main/java/com/glidovo/remote/core/settings/AppInfo.kt`](../app/src/main/java/com/glidovo/remote/core/settings/AppInfo.kt)

## Configurable External Fields

By default, all unverified external fields are left empty (`""`). While blank:
- The corresponding link rows in **Settings → About → Application Links** are **hidden** automatically.
- **Check for Updates** is hidden — Glidovo never checks or recommends upstream `hid-remote` releases.
- `AppInfo.openExternalUri()` safely ignores null, blank, or invalid URLs without crashing.
- The **Share Glidovo** dialog sends only verified Glidovo text without any upstream URL.

| Constant in `AppInfo.kt` | Example Value | What It Enables |
|---|---|---|
| `GITHUB_USERNAME` | `"your-github-handle"` | **Developer Profile** row (`https://github.com/<user>`) |
| `GITHUB_REPOSITORY` | `"your-handle/glidovo"` | **Source Code**, **Check for Updates** (`/releases`), **Report a Bug**, **Suggest a Feature**, and Share fallback URL |
| `DEVELOPER_EMAIL` | `"contact@example.com"` | **Contact Developer** row (`mailto:...`) |
| `WEBSITE_URL` | `"https://example.com"` | **Organisation** row and tappable badge on WelcomeScreen |
| `PRIVACY_POLICY_URL` | `"https://example.com/privacy"` | Optional **View online privacy policy** button inside the Privacy Policy screen |
| `PLAY_STORE_URL` | `"https://play.google.com/store/apps/details?id=com.glidovo.remote"` | Preferred URL appended to **Share Glidovo** text |
| `DOWNLOAD_URL` | `"https://example.com/glidovo/download"` | Secondary URL for **Share Glidovo** if `PLAY_STORE_URL` is blank |

## Identity Constants (Pre-Configured)

| Constant | Current Value |
|---|---|
| `APP_NAME` | `"Glidovo"` |
| `TAGLINE` | `"Precision Beyond Touch."` |
| `DEVELOPER_NAME` | `"Manjit Golconda"` |
| `ORGANISATION` | `"ManjitGolconda Labs"` |
| `DEVELOPER_ROLE` | `"Developer & Maintainer"` |
| `ORGANISATIONAL_UNIT` | `"Software Engineering"` |
| `LOCATION` | `"Hyderabad, India"` |
| `FULL_LOCATION` | `"Hyderabad, Telangana, India"` |
| `HID_NAME` | `"Glidovo"` |
| `HID_DESCRIPTION` | `"Glidovo Wireless Mouse and Keyboard"` |
| `HID_PROVIDER` | `"ManjitGolconda Labs"` |

## Localised UI Strings
User-facing labels, subtitles, and descriptions live in [`app/src/main/res/values/strings.xml`](../app/src/main/res/values/strings.xml). Add translations under `res/values-<locale>/strings.xml` as needed.

## Security & Signing Reminders
- Never commit `keystore.properties`, `*.jks`, `*.keystore`, or passwords.
- Never add `android.permission.INTERNET` to `app/src/main/AndroidManifest.xml` — opening external links via `Intent.ACTION_VIEW` does not require `INTERNET`.
- Do not modify `UPSTREAM_*` legal attribution constants or delete `LICENSE` / `assets/licenses/UPSTREAM_HID_REMOTE_LICENSE.txt`.
