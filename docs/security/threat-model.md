# Glidovo — Security Threat Model & Controls

| Threat | Mitigation Implemented in GLV2 v1.1.0 |
|---|---|
| **Unauthorized remote control** | All input requires prior QR/PIN pairing + explicit desktop approval dialog + encrypted session authentication. Unauthenticated packets are dropped silently. |
| **Man-in-the-middle (MITM) & eavesdropping** | Ephemeral NIST P-256 ECDH (`secp256r1`) + HKDF-SHA256 forward-secret directional keys + `AES-256-GCM` authenticated encryption on both TCP and UDP channels. |
| **PIN brute-force** | 6-digit CSPRNG PIN combined with 16-byte salt via `PBKDF2-HMAC-SHA256` (100,000 iterations; PIN never used as encryption key). Rate-limited: 5 failures trigger 60 s lockout + code rotation. |
| **Replay attacks & packet injection** | TCP uses strictly monotonic 64-bit per-direction counters inside AES-GCM nonces (`AAD = "GLV2" + ver + sessionId`). UDP uses wrap-safe 32-bit `SequenceTracker` with header AAD. |
| **Stolen trust credentials at rest** | Android encrypts `trustKey` with **Android Keystore (`AES/GCM/NoPadding`)**. Windows encrypts `trusted_devices.dat` with **Windows DPAPI (`CurrentUser` scope)**. |
| **Stuck keys / mouse drag on disconnect** | `HybridReceiverServer` tracks every held button & VK key and executes `ReleaseAllInputs()` on disconnect, revoke, stop, or 3000 ms watchdog timeout. |
| **Arbitrary remote command execution** | **None.** `SYSTEM_ACTION` accepts only 8 fixed enum values (`Lock`, `ShowDesktop`, `SwitchApp`, `TaskManager`, `Screenshot`, `Sleep`, `Restart`, `Shutdown`). Disruptive actions require UI confirmation. |
| **Public internet exposure** | Zero router port forwarding, zero cloud relay, zero telemetry. Pairing tokens expire in 120 s. Users can revoke any trusted device instantly. |
| **Sensitive logging** | PINs, QR tokens, `trustKey`, typed text, and session keys are never logged. |
| **Windows privilege escalation** | Receiver runs entirely in user space (no admin required); startup entry uses `HKCU`. Does not bypass UAC or secure desktop boundaries. |

*(Note: Windows executables are currently unsigned — users should verify `SHA256SUMS.txt`. Add an Authenticode code-signing certificate in CI when available.)*
