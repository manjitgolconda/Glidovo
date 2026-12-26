# AirLink — Optional Wi-Fi Protocol Architecture

> **Status**: Protocol & Windows receiver source implemented; default Android Bluetooth build declares **zero `INTERNET` permission**. Native Windows `.exe` compilation requires `.NET 8` Windows Desktop SDK (absent on current build host).

## Wire Format (Big-Endian)
| Offset | Size | Field | Description |
|---:|---:|---|---|
| 0 | 4 | `magic` | ASCII `"AL01"` |
| 4 | 1 | `version` | `1` |
| 5 | 1 | `type` | `1=MOUSE_MOVE`, `2=MOUSE_BUTTON`, `3=KEY_EVENT`, `4=CONSUMER_KEY`, `5=HEARTBEAT`, `6=RELEASE_ALL`, `7=ACK` |
| 6 | 1 | `flags` | Reserved bitflags |
| 7 | 1 | `reserved` | `0x00` |
| 8 | 4 | `sequence` | Monotonic sequence ID |
| 12 | 8 | `timestampUs` | Sender monotonic timestamp (µs) |
| 20 | N | `payload` | Max 256 bytes |

## Security Controls
1. **No custom crypto**: `AES-256-GCM` (`AES/GCM/NoPadding` on Android; `System.Security.Cryptography.AesGcm` on Windows), 12-byte random nonce, 128-bit authentication tag.
2. **Key derivation**: `PBKDF2-HMAC-SHA256` with 100,000 iterations and ≥16-byte salt.
3. **Explicit approval**: Windows receiver prompts the user before accepting any unknown peer IP.
4. **Tamper rejection**: Invalid GCM tags are silently dropped.
5. **Stale/duplicate protection**: `SequenceTracker` drops stale/duplicate motion datagrams while deduplicating reliable button/key packets across a 256-entry window.
6. **Dead-man failsafe**: `UdpReceiverServer` releases all held inputs after `1500 ms` silence or manual Disconnect.
7. **Zero remote shell**: Only explicit mouse/keyboard input reports are accepted.

## Bluetooth vs Wi-Fi Benchmark Plan
Once a physical Nothing Phone (2) and `.NET 8` SDK are available:
- Compare P50/P95/P99 end-to-end latency via 240 fps camera under identical movement traces.
- Compare battery drain over 30-minute continuous sessions.
- Keep **Bluetooth HID** as the zero-setup, zero-`INTERNET` default.
