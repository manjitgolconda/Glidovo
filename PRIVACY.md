# Glidovo — Privacy Policy

**Effective Date:** December 27, 2026  
**Developer:** Manjit Golconda · **Organisation:** ManjitGolconda Labs (Hyderabad, Telangana, India)

## Overview
Glidovo is designed to keep your input, settings, and device information private.

## Data Collection & Network Usage
- **Bluetooth HID Input:** All mouse, touchpad, keyboard, air mouse, and media remote events are sent directly from your phone to your paired host device over Bluetooth. They are never routed through any cloud server.
- **No Accounts, Ads, or Analytics:** Glidovo does not include advertising SDKs, analytics trackers, telemetry services, or user accounts.
- **Manual Update Checks Only:** Glidovo declares the Android `INTERNET` permission strictly for manual, user-initiated checks against the official GitHub Releases API (`https://api.github.com/repos/manjitgolconda/Glidovo/releases/latest`) when you tap **Check for Updates** in **About Glidovo**. No background network requests are performed.

## Local Storage & Backups
- Preferences, saved text snippets, custom shortcuts, and your last paired Bluetooth address are stored locally on your device using Android `SharedPreferences`.
- Cloud auto-backup is disabled (`allowBackup="false"`).

## Permissions
- **Bluetooth (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE` / legacy equivalents):** Required to register as a Bluetooth HID device and connect to paired computers or TVs. `BLUETOOTH_SCAN` carries `neverForLocation`.
- **Vibration (`VIBRATE`):** Used for optional tactile feedback on clicks and keys.
- **Internet (`INTERNET`):** Used solely for manual update checks from the official GitHub repository.
- **No Storage Permission Required:** Saving or sharing QR codes and APKs uses scoped `MediaStore` and `FileProvider`.

## Contact
If you have privacy questions or issues, please open an issue at:
https://github.com/manjitgolconda/Glidovo/issues
