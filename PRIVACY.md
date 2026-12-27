# Glidovo — Privacy Policy

**Effective Date:** December 27, 2026  
**Developer:** Manjit Golconda · **Organisation:** ManjitGolconda Labs (Hyderabad, Telangana, India)

## Data & Network Usage
- **Bluetooth HID Mode:** Inputs travel directly over Bluetooth to your paired device with zero network traffic.
- **Wi-Fi / Hotspot Mode (GLV2):** Inputs travel directly across your local network or hotspot between your phone and Glidovo Desktop Receiver using end-to-end `AES-256-GCM` encryption (ephemeral ECDH P-256 key exchange). Nothing is sent to any cloud server.
- **No Tracking, Ads, or Accounts:** Zero advertising SDKs, analytics trackers, crash reporters, or telemetry.
- **Update Checks:** GitHub Releases API (`api.github.com/repos/manjitgolconda/Glidovo/releases/latest`) is contacted at most once every 6 hours on launch (to show an optional in-app update popup) and when you manually tap **Check for Updates**. Zero personal data is sent, and offline errors are silently ignored.

## Permissions
- **Bluetooth (`CONNECT`, `SCAN` `neverForLocation`, `ADVERTISE` + legacy ≤30):** Direct HID mouse/keyboard/media connectivity.
- **Network (`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`):** Local Wi-Fi/Hotspot receiver discovery, encrypted GLV2 control, and manual update checks.
- **Camera (`CAMERA`, optional):** Requested **only** when you tap **Scan QR Code** to pair with Glidovo Desktop Receiver.
- **Vibration (`VIBRATE`):** Optional tactile haptics.
- **Zero Storage / Contacts / Microphone / Background Location permissions.**

## Local Storage
- Settings, shortcuts, snippets, and encrypted trusted device keys stay strictly on-device (`allowBackup="false"`).
- Typed text and passwords are never logged or persisted.

## Contact
https://github.com/manjitgolconda/Glidovo/issues
