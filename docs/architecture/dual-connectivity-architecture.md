# Glidovo — Dual-Connectivity Architecture

```text
Glidovo Android App (Kotlin / Jetpack Compose)
    │
    ▼
Unified Input Event Layer (`HidReportSender` dual-lane TX thread)
    │
    ▼
ConnectionManager (exclusive transport routing + releaseAll-on-switch)
    ├── BluetoothTransport ──► BluetoothHidManager (HID Report IDs 1/2/3, zero-overhead)
    └── WiFiTransport (GLV2) ─► DeviceDiscoveryManager (mDNS `_glidovo._tcp.` + UDP `48721`)
                                 SecurityManager (Android Keystore AES-256-GCM trust store)
                                 NetworkPerformanceMonitor (real monotonic RTT & loss)
                                        │
                            ECDH P-256 + HKDF-SHA256 + AES-256-GCM
                             TCP `48720` (reliable) + UDP `48720` (pointer)
                                        │
                                        ▼
Glidovo Desktop Receiver (C# / .NET 8 Windows)
    ├── MdnsDiscoveryAdvertiser (`_glidovo._tcp.local.` + UDP `48721`)
    ├── PairingManager (QR token + 6-digit PIN + PBKDF2 + rate limiting)
    ├── TrustedDeviceStore (Windows DPAPI CurrentUser encrypted store)
    ├── HybridReceiverServer (TCP + UDP + 3000 ms dead-man failsafe)
    └── IPlatformInputController
            └── Win32SendInputController (Windows SendInput, held-input tracker)
```

## Key Design Decisions
- **Zero Bluetooth Regression:** `BluetoothTransport` wraps the untouched `BluetoothHidManager` via a nullable `transportOverride` delegate.
- **Exclusive Transport Guarantee:** `ConnectionManager.selectMode()` always executes `releaseAll()` on the outgoing transport before activating the new one — preventing duplicate injection and stuck keys/buttons.
- **Cross-Platform Desktop Boundary:** `IPlatformInputController` isolates Win32 `SendInput` cleanly so Linux (`uinput`/`XTest`) and macOS (`CGEvent`) backends can be added later without modifying networking, pairing, or protocol code.
- **Hotspot Compatibility:** Never assumes a fixed IP or router mDNS; combines `NsdManager` with a scoped UDP `48721` beacon probe plus QR and manual IP pairing.
