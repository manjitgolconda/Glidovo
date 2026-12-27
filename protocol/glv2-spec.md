# Glidovo Local Network Protocol v2 (GLV2)

**Status:** Production v1.1.0  
**Author:** Manjit Golconda · **ManjitGolconda Labs**  
**Default Ports:** TCP `48720` (control + reliable input), UDP `48720` (high-frequency pointer), UDP `48721` (hotspot discovery fallback), mDNS `224.0.0.251:5353` (`_glidovo._tcp.local.`)

---

## 1. Architecture Overview

GLV2 uses a **hybrid dual-channel transport**:
- **TCP (`48720`)**: Encrypted, ordered, reliable channel for handshake, pairing, mouse buttons, keyboard HID reports, consumer media keys, Unicode text, system actions, heartbeats, and disconnect.
- **UDP (`48720`)**: Encrypted, low-latency datagram channel for high-frequency relative pointer movement and scroll deltas. Automatically falls back to TCP if UDP is blocked by a firewall or hotspot.

No plaintext or unauthenticated input commands are ever accepted or executed.

---

## 2. Discovery

### 2.1 mDNS / DNS-SD
- Service type: `_glidovo._tcp.local.`
- Port: configured TCP port (`48720` default)
- TXT records:
  - `name` — display name (e.g. `DESKTOP-ABC`)
  - `ver` — receiver version (`1.1.0`)
  - `proto` — protocol version (`2`)
  - `os` — operating system (`Windows`)
  - `caps` — comma-separated capability flags (`mouse,kb,media,unicode,sys,udp`)
  - `id` — stable random 128-bit hex server identifier

### 2.2 Hotspot UDP Discovery Beacon (`48721`)
When mDNS multicast is blocked (e.g., Windows Mobile Hotspot / Android Hotspot), the Android client sends a broadcast/subnet UDP probe containing ASCII `GLV2_DISCOVER`. The desktop receiver replies with UTF-8 JSON:
```json
{
  "v": 2,
  "id": "<serverId>",
  "n": "<deviceName>",
  "os": "Windows",
  "ver": "1.1.0",
  "p": 48720,
  "caps": "mouse,kb,media,unicode,sys,udp"
}
```
Discovery never scans arbitrary ports or public IPs.

---

## 3. TCP Framing & Cryptographic Handshake

All TCP messages use a **4-byte big-endian unsigned length prefix** (`1 <= len <= 65536`).

### 3.1 Handshake Messages (JSON UTF-8, pre-encryption)
1. **ClientHello** (`Client -> Server`):
```json
{
  "t": "hello",
  "v": 2,
  "cid": "<deviceId>",
  "cn": "<deviceName>",
  "cpk": "<base64 SPKI DER ECDH P-256 public key>",
  "cnonce": "<base64 16-byte CSPRNG nonce>",
  "mode": "qr" | "pin" | "trusted"
}
```
2. **ServerHello** (`Server -> Client`):
```json
{
  "t": "hello_ok",
  "v": 2,
  "sid": "<serverId>",
  "sn": "<serverName>",
  "os": "Windows",
  "ver": "1.1.0",
  "spk": "<base64 SPKI DER ECDH P-256 public key>",
  "snonce": "<base64 16-byte CSPRNG nonce>",
  "salt": "<base64 16-byte salt (for mode=pin)>",
  "sess": "<base64 8-byte sessionId>",
  "caps": "mouse,kb,media,unicode,sys,udp"
}
```
Or `{"t":"err","code":"...","msg":"..."}` on protocol mismatch, lockout, or invalid request.

### 3.2 Key Derivation (Forward-Secret ECDH P-256 + HKDF-SHA256)
- `sharedSecret = ECDH_P256(localPriv, peerPubSPKI)`
- `transcriptHash = SHA256(cpk || spk || cnonce || snonce || sessionId)`
- `salt = cnonce || snonce`
- `keyMaterial = HKDF-SHA256(ikm=sharedSecret, salt=salt, info="GLV2-KEYS-v2", length=96)`
  - `tcpClientToServerKey` = bytes `[0..32)`
  - `tcpServerToClientKey` = bytes `[32..64)`
  - `udpSessionKey` = bytes `[64..96)`

### 3.3 Mutual Authentication
- **`mode = "qr"`**: `authKey = base64Decode(qrToken)` (16 random bytes, 120 s TTL). Client sends `HMAC-SHA256(authKey, transcriptHash)`. Server verifies with constant-time compare, requires explicit user approval, and issues a CSPRNG 32-byte `trustKey` encrypted under the session key.
- **`mode = "pin"`**: `authKey = PBKDF2-HMAC-SHA256(pin, serverSalt, iterations=100000, len=32)`. The 6-digit PIN is **never** used directly as an encryption key. Client sends `HMAC-SHA256(authKey, transcriptHash)`. Server enforces rate limiting (5 failures → 60 s lockout) and explicit user approval, then issues encrypted `trustKey`.
- **`mode = "trusted"`**: `authKey = storedTrustKey` (stored in Android Keystore on Android, Windows DPAPI on Windows). Instant zero-prompt mutual authentication via `HMAC-SHA256(authKey, transcriptHash)`. Rejected immediately if the device was revoked.

3. **ClientAuth** (`Client -> Server`):
```json
{ "t": "auth", "mac": "<base64 HMAC-SHA256>" }
```
4. **ServerAuthOk** (`Server -> Client`, encrypted with `tcpServerToClientKey`? **No**: sent as the **first encrypted TCP binary frame** with `type = 11 (CAPABILITIES)` carrying JSON `{"trustKey":"<b64?>","udpPort":48720,"caps":"..."}` so `trustKey` is never transmitted in plaintext!).

---

## 4. Encrypted TCP Binary Frame Format

After `ClientAuth`, every TCP frame payload is:
- `counter`: `uint64_be` (monotonic per direction, starting at `0`, incremented by `1` per frame)
- `nonce` (12 bytes): `[dir:4 (0x00000001 C->S, 0x00000002 S->C)][counter:8]`
- `aad` (13 bytes): `["GLV2":4][ver:1=2][sessionId:8]`
- Wire bytes (inside 4-byte TCP length prefix): `[counter:8][aesGcmCiphertext + 16-byte tag]`
- Plaintext bytes: `[msgType:1][flags:1][seq:4][payload:N]`

### Message Types
| Code | Name | Payload |
|---:|---|---|
| `1` | `MOUSE_MOVE` | `[dx:int16_be][dy:int16_be][wheel:int16_be][pan:int16_be]` (8 bytes, TCP fallback) |
| `2` | `MOUSE_BUTTON` | `[buttonMask:1]` (bit0=L, bit1=R, bit2=M, bit3=X1, bit4=X2) |
| `3` | `KEY_REPORT` | `[modifiers:1][reserved:1][key1..key6:6]` (standard 8-byte USB HID keyboard report) |
| `4` | `CONSUMER_KEY` | `[usage:uint16_be]` (USB HID Consumer Page `0x0C` usage; `0` = release) |
| `5` | `UNICODE_TEXT` | UTF-8 bytes (max 4096 bytes) |
| `6` | `SYSTEM_ACTION` | `[actionCode:1]` (`1=Lock`, `2=ShowDesktop`, `3=SwitchApp`, `4=TaskManager`, `5=Screenshot`, `6=Sleep`, `7=Restart`, `8=Shutdown`) |
| `7` | `HEARTBEAT_PING` | `[clientNanoTs:int64_be]` (8 bytes) |
| `8` | `HEARTBEAT_PONG` | `[echoedClientNanoTs:int64_be][udpReceived:uint32_be][udpDropped:uint32_be]` (16 bytes) |
| `9` | `RELEASE_ALL` | Empty — releases all held mouse buttons & keys |
| `10` | `DISCONNECT` | Empty — graceful disconnect + releases all inputs |
| `11` | `CAPABILITIES` | UTF-8 JSON (initial auth confirmation + optional encrypted `trustKey`) |
| `12` | `ERROR` | UTF-8 JSON `{"code":"...","msg":"..."}` |

---

## 5. Encrypted UDP High-Frequency Pointer Format (`48720`)

- Header (20 bytes, used as AAD):
  `[magic:4 "GLV2"][ver:1=2][flags:1][reserved:2][sessionId:8][seq:4]`
- Nonce (12 bytes): `[0x00, 0x00, 0x00, 0x03][seq_uint64_be:8]` (unique per packet in session)
- Plaintext (16 bytes):
  `[timestampUs:int64_be][dx:int16_be][dy:int16_be][wheel:int16_be][pan:int16_be]`
- Wire datagram: `[header:20][ciphertext:16][tag:16]` = **52 bytes total**!
- Receiver validates `sessionId`, decrypts with `udpSessionKey`, rejects stale/duplicate `seq` via wrap-safe 32-bit `SequenceTracker`, and injects motion immediately.

---

## 6. Failsafe & Security Guarantees
- **Dead-man watchdog**: Receiver calls `ReleaseAllInputs()` after `3000 ms` without a valid packet or immediately upon TCP close / disconnect / revoke.
- **Zero arbitrary shell execution**: Only fixed enumerated `SYSTEM_ACTION` codes are accepted.
- **No replay or downgrade**: Strict protocol version `2`, deterministic counter nonces, per-session ephemeral ECDH P-256 keys, and `SequenceTracker`.
- **No sensitive logging**: PINs, QR tokens, `trustKey`, typed text, and session keys are never written to logs.
