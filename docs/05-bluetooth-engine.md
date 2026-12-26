# 05 — Bluetooth Engine Deep Dive

> Source: `app/src/main/java/com/example/bluetooth/BluetoothHidManager.kt` (752 lines), `BluetoothModels.kt` (40 lines).

---

## 1. Component Overview

| Aspect | Detail | Status |
|---|---|---|
| Profile | `BluetoothProfile.HID_DEVICE` (`SUBCLASS1_COMBO`) | Verified |
| SDP Name / Description / Provider | `"HID Remote"` / `"Bluetooth Mouse & Keyboard"` / `"HID Remote"` (`BluetoothHidManager.kt:279-285`) | Verified (needs AirLink rebrand) |
| QoS Outgoing (`QOS_OUT`) | `SERVICE_BEST_EFFORT`, tokenRate `800`, tokenBucket `9`, peakBandwidth `0`, latency `11250 µs`, delayVariation `MAX` (`lines 58-65`) | Verified |
| QoS Incoming | `null` (intentionally omitted — fixed incoming QoS breaks some Windows BT drivers) | Verified |
| `CONNECT_TIMEOUT_MS` | `30_000L` (Windows first-time driver install can exceed 10 s) | Verified |
| `RECONNECT_DELAYS_MS` | `[1500, 3000, 6000, 12000, 20000]` ms (5 exponential-like attempts, 42.5 s total) | Verified |
| `REREGISTER_DELAY_MS` | `1_500L * attempt` (up to `MAX_REREGISTER_ATTEMPTS = 3`) | Verified |
| `PROXY_RETRY_DELAY_MS` | `1_000L` | Verified |
| `DISCOVERABLE_SECONDS` | `300` (5 minutes) | Verified |
| Permissions (API 31+) | Checks `BLUETOOTH_CONNECT` (`lines 317-323`). Note: `BLUETOOTH_SCAN` & `BLUETOOTH_ADVERTISE` requested by UI but not checked inside `hasRequiredPermissions()` | Verified |
| Broadcasts | `ACTION_STATE_CHANGED`, `ACTION_BOND_STATE_CHANGED` with `ContextCompat.RECEIVER_EXPORTED` (`lines 222-226`) | Verified |
| `onSetProtocol` | Intentionally **not overridden** to avoid duplicate handshake dropping Windows/TV links (`lines 207-209`) | Verified |
| `onSetReport` | Updates `_capsLockOn` on `REPORT_TYPE_OUTPUT` + `REPORT_ID_KEYBOARD` and replies `ERROR_RSP_SUCCESS` (`lines 193-202`) | Verified |
| `onGetReport` | Replies with `HidReports.emptyReport(id)` for `REPORT_TYPE_INPUT`; otherwise `ERROR_RSP_UNSUPPORTED_REQ` / `ERROR_RSP_INVALID_RPT_ID` (`lines 177-191`) | Verified |
| `onVirtualCableUnplug` | Cancels reconnect if targeting that device and dispatches `STATE_DISCONNECTED` (`lines 211-217`) | Verified |

---

## 2. Bluetooth Connection State Machine (Verified)

```mermaid
stateDiagram-v2
    [*] --> Initializing
    Initializing --> NotSupported : adapter == null OR getProfileProxy() == false
    Initializing --> BluetoothOff : !adapter.isEnabled
    Initializing --> PermissionsRequired : !BLUETOOTH_CONNECT (API 31+)
    Initializing --> Registering : proxy connected -> registerApp()

    BluetoothOff --> Initializing : ACTION_STATE_CHANGED(ON) & !suspended
    PermissionsRequired --> Initializing : ON_RESUME / retryInitialization()

    Registering --> ReadyToConnect : onAppStatusChanged(true) & no plugged/pending
    Registering --> Connecting : onAppStatusChanged(true) & pendingConnect != null
    Registering --> Connected : onAppStatusChanged(true) & plugged != null
    Registering --> Registering : registerApp()==false or unregistered (attempt <= 3, delay 1.5s*n)
    Registering --> Error : MAX_REREGISTER_ATTEMPTS exceeded / exception

    ReadyToConnect --> Connecting : connect(dev) OR autoReconnect timer
    Connecting --> Connected : onConnectionStateChanged(CONNECTED)
    Connecting --> ReadyToConnect : connect()==false / DISCONNECTED / 30s timeout
    Connecting --> Disconnecting : disconnect()

    Connected --> Disconnecting : disconnect() OR switch host (pendingConnect set)
    Connected --> ReadyToConnect : unexpected DISCONNECTED (starts reconnect if matches target)
    Disconnecting --> ReadyToConnect : DISCONNECTED (or starts pendingConnect)

    ReadyToConnect --> BluetoothOff : STATE_TURNING_OFF / STATE_OFF
    Connected --> BluetoothOff : STATE_TURNING_OFF / STATE_OFF
    Connecting --> BluetoothOff : STATE_TURNING_OFF / STATE_OFF

    Error --> Initializing : retryInitialization()
```

---

## 3. Lifecycle & Safety Mechanics

- **[Verified]** **Phone HID Host Pause**: While registered as a `BluetoothHidDevice`, Android pauses the phone's *own* Bluetooth keyboards, mice, and game controllers. `suspend()` (`lines 433-470`) unregisters and closes the proxy after 60 s in background (unless `stayConnectedInBackground` is enabled).
- **[Verified]** **Host Switching**: Calling `connect(newDevice)` while connected sets `pendingConnect = newDevice`, `userDisconnecting = true`, disconnects the old host, and connects `newDevice` upon receiving `STATE_DISCONNECTED` (`lines 382-394`, `543-548`).
- **[Verified]** **Auto-Reconnect Timing**: After `onAppStatusChanged(true)`, waits `RECONNECT_DELAYS_MS[0] = 1500 ms` before initiating `connect()` so hosts that auto-connect to known keyboards don't collide in simultaneous Bluetooth paging (`lines 498-503`).
- **[Verified]** **Clean All-Keys-Up**: Calls `sender.releaseAll()` on connect, disconnect, unexpected disconnect, suspend, and Bluetooth off.

---

## 4. Defects & Proposed Improvements

1. **[Verified — P2]** Hardcoded SDP strings (`"HID Remote"`). **[Proposed]** Rename to `"AirLink"`, `"AirLink Wireless Input"`, `"AirLink"` while preserving `SUBCLASS1_COMBO` and identical report descriptor bytes.
2. **[Verified — P2]** `hasRequiredPermissions()` only checks `BLUETOOTH_CONNECT` (ignores `BLUETOOTH_ADVERTISE` before discoverability). **[Proposed]** Keep `BLUETOOTH_CONNECT` as the connection gate (so pairing/connecting works) and add a dedicated helper for `BLUETOOTH_ADVERTISE`.
3. **[Verified — P2]** No connection diagnostics counters exposed (connect attempts, failures, last disconnect reason, last error timestamp). **[Proposed]** Expose read-only `BluetoothDiagnostics` `StateFlow` for the Diagnostics screen.
4. **[Verified — P2]** `onInterruptData` and `onSetReport` both call `handleLedReport`, and `BluetoothHidManager.kt:648` handles optional leading report-ID byte (`if (data.size >= 2 && data[0] == id)`). This is defensive and should be preserved and unit-tested.
5. **[Inferred]** `QOS_OUT` latency field is `11250 µs` (11.25 ms, standard BT HID 9×1.25 ms slot interval). **[Proposed]** Do not alter `QOS_OUT` blindly — test empirically on Nothing Phone (2) ↔ Lenovo Windows 11 before considering tighter intervals (e.g., `7500 µs`), because Windows Bluetooth stacks may reject or ignore aggressive QoS values.
