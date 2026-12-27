# Glidovo — Installation & Pairing Guide

## Requirements
- **Phone**: Android 9.0 (Pie) or newer with Bluetooth HID Device profile support.
- **Computer**: Windows 10/11, macOS, Linux, ChromeOS, or Android TV.
- **No PC software required** for Bluetooth HID mode.

## Installing the APK
Via ADB (USB debugging enabled):
```powershell
adb install -r D:\AirLink\app\build\outputs\apk\debug\Glidovo-v1.0.0-debug.apk
```
Or copy the APK to your phone and install via Files (allow *Install unknown apps*).

## Pairing with Windows 11 (Critical Order)
> Always initiate pairing **from Windows**, not from Android's Bluetooth menu, so Windows detects the composite Keyboard + Mouse + Consumer HID descriptor.

1. Open **Glidovo** on your phone, tap **Get started**, and allow **Nearby devices**.
2. Tap the status bar → **Devices** → **Make phone discoverable**.
3. On Windows 11: **Settings → Bluetooth & devices → Add device → Bluetooth**.
4. Select your phone and confirm the pairing PIN on both screens.
5. Wait up to 30 s on first connection while Windows installs HID drivers.

## Using Air Mouse
1. Open the **Air Mouse** tab in the bottom bar.
2. Tap **Calibrate** and hold the phone still for 0.5 s to learn gyroscope bias.
3. Choose **Toggle**, **Hold**, or **Laser** (adds Prev/Next slide buttons).
4. Tap **Recenter** anytime to clear filter residuals.
5. Use **One Euro** filter (default) for adaptive tremor smoothing, **EMA** for battery saving, or **Raw**.

## Troubleshooting
- **Paired but cursor/keys do nothing**: Remove the phone in Windows *Bluetooth & devices*, open Glidovo, make discoverable, and re-pair from Windows.
- **Phone's own BT keyboard/controller paused**: Android disables the phone's HID Host role while an HID Device app is active. Glidovo releases registration 60 s after leaving the app (unless *Stay connected in background* is ON).
- **Wrong typed symbols**: Set the Windows keyboard layout to **English (US)**.
