# Glidovo — Privacy Policy

**Effective Date:** December 27, 2026  
**Developer:** Manjit Golconda · **Organisation:** ManjitGolconda Labs (Hyderabad, Telangana, India)

## Data & Network Usage
- **Bluetooth HID Mode:** Mouse, keyboard, touchpad, air mouse, and media inputs travel directly over Bluetooth to your paired device with zero server involvement.
- **No Tracking, Ads, or Accounts:** Zero advertising SDKs, analytics trackers, crash reporters, or telemetry.
- **Update Checks:** GitHub Releases API (`api.github.com/repos/manjitgolconda/Glidovo/releases/latest`) is contacted at most once every 6 hours on launch (to show an optional in-app update popup) and when you manually tap **Check for Updates**. Zero personal data is sent, and offline errors are silently ignored.

## Permissions
- **Bluetooth (`CONNECT`, `SCAN` `neverForLocation`, `ADVERTISE` + legacy ≤30):** Direct HID mouse, keyboard, and media connectivity.
- **Internet (`INTERNET`):** Used solely for checking official GitHub Releases updates (at most once every 6 hours on launch and on manual tap).
- **Vibration (`VIBRATE`):** Optional tactile haptics.
- **Zero Camera / Wi-Fi / Storage / Contacts / Microphone / Background Location permissions.**

## Local Storage
- Settings, shortcuts, snippets, update-check throttle/skip state, and your last paired Bluetooth address stay strictly on-device (`allowBackup="false"`).
- Typed text and passwords are never logged or persisted.

## Contact
https://github.com/manjitgolconda/Glidovo/issues
