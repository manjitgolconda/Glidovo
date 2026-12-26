# 06 — HID Report Engine & Keyboard Processing

> Sources: `HidConstants.kt` (251 lines), `HidReports.kt` (64 lines), `HidReportSender.kt` (301 lines), `CharToHidMapper.kt` (73 lines), `TextDiff.kt` (19 lines), `HostOs.kt` (205 lines).

---

## 1. Composite HID Report Descriptor (Verified)

Total descriptor defines **3 Application Collections** (validated by `HidReportsTest`):

| Report ID | Type | Payload Bytes | Layout | Descriptor Details |
|---:|---|---:|---|---|
| `1` | Mouse | `5` | `[buttons(5b)+pad(3b), X(i8), Y(i8), Wheel(i8), AC_Pan(i8)]` | 5 buttons (`0x01`–`0x10`), relative axes `-127..127` |
| `2` | Keyboard | `8` | `[modifiers(8b), reserved(8b), key1..key6]` | 6KRO, usages `0x00..0x65`, **1-byte Output LED report** (Num/Caps/Scroll/Compose/Kana + 3b pad) |
| `3` | Consumer | `2` | `[usageLow, usageHigh]` | Little-endian 16-bit array usage `0x0000..0x03FF` |

> **CRITICAL**: Hosts cache the HID descriptor at pairing time. **Do NOT alter Report IDs or field layouts** — existing Windows pairings stay valid! Note that numpad keycodes (`0x53`–`0x63`) already fit inside `LOGICAL_MAXIMUM (0x65)`, so adding numpad keys requires zero descriptor changes!

---

## 2. HID Report Transmission Flow (Verified)

```mermaid
sequenceDiagram
    participant Caller as UI / ViewModel / Gyro
    participant Lock as Motion Accumulator (lock)
    participant TX as HidReportSender (hid-tx)
    participant Enc as HidReports
    participant BT as BluetoothHidDevice.sendReport()

    Caller->>TX: move(dx, dy) / scroll(w, p)
    TX->>TX: if (!transport.isReady()) return
    TX->>Lock: synchronized { pendingX/Y/W/P += delta }
    TX->>TX: wait = MOTION_INTERVAL_MS(8) - (now - lastMouseSendAt)
    TX->>TX: post / postDelayed(flushRunnable, wait)

    Note over TX,BT: Coalesced motion flush
    TX->>Lock: synchronized { grab & zero pending* }
    TX->>Enc: splitMotion(x, y, w, p) -> chunks (<=127)
    loop each chunk
        TX->>Enc: mouse(buttons, dx, dy, w, p) [allocates ByteArray(5)]
        TX->>BT: sendReport(ID=1, bytes) [up to 2 attempts, sleep(3ms) on fail]
        TX->>TX: lastMouseSendAt = uptimeMillis()
    end

    Note over TX,BT: Single shared ops queue (buttons + keys + consumer)
    Caller->>TX: click() / setHeldButtons() / tapKey() / typeKeys() / tapConsumer()
    TX->>TX: handler.post { ops.addAll(...); if (!draining) drain() }
    TX->>TX: drain(): flushMotion() -> op.action() -> postDelayed(gapAfterMs)
    TX->>TX: when idle -> postDelayed(syncState, 60ms)
```

---

## 3. Keyboard Input Processing Flow (Verified)

```mermaid
flowchart LR
    A["Soft Key / FullKeyboard / Fn"] --> B["CharToHidMapper.mapChar(c)\nor direct HidKeyCodes"]
    C["Live TextField (IME / Voice)"] --> D["TextDiff.keystrokes(old, new)\n(\\b deletions + suffix)"]
    E["Clipboard / Snippets"] --> B
    D --> B
    B --> F["HidReportSender.tapKey / typeKeys"]
    F --> G["Modifier preamble report\n(if mods != 0 && not already held)"]
    G --> H["Key Down report\n(hold 14 ms)"]
    H --> I["Key Up report\n(gap 8 ms)"]
    I --> J["Idle Sync after 60 ms\n(prevents stuck auto-repeat)"]
```

---

## 4. Verified Timing Constants (`HidReportSender.kt:28-36`)

| Constant | Value | Purpose | Risk If Removed Blindly |
|---|---:|---|---|
| `MOTION_INTERVAL_MS` | `8L` (~125 Hz) | Coalesces motion bursts | BT link congestion & increased jitter/drops |
| `CLICK_HOLD_MS` | `16L` | Ensures host OS registers button down before up | Hosts may drop zero-duration clicks |
| `MULTI_CLICK_GAP_MS` | `50L` | Separates double/triple clicks | Hosts may merge clicks |
| `KEY_HOLD_MS` | `14L` | Ensures host registers key press | Lost characters on Windows/TV |
| `KEY_GAP_MS` | `8L` | Separates consecutive keystrokes | Merged/dropped repeats |
| `CONSUMER_HOLD_MS` | `40L` | Media key press duration | Ignored volume/play presses on TVs/PCs |
| `SYNC_DELAY_MS` | `60L` | Resends settled key/button state once idle | Stuck keys if last key-up dropped |
| `SEND_RETRY_DELAY_MS` | `3L` | Wait before retrying rejected `sendReport()` | Immediate retry hits same full TX buffer |

---

## 5. Defects Identified

1. **[Verified — P1] Head-of-Line Blocking (`HidReportSender.kt:55, 252-270`)**: `typeKeys()` appends `2 * N` sequential ops (e.g., 200 chars = ~4.4 s!) onto the **exact same `ops` queue** as `setHeldButtons()`, `click()`, and `tapConsumer()`. Any click or drag release during clipboard typing stalls until typing finishes.
   - **[Proposed Fix]** Introduce a **priority lane** (`urgentOps`) for mouse button state changes & clicks, preempting/interleaving bulk `typingOps` cleanly (while still keeping keyboard key-up before next key-down). Also add a `cancelTyping()` action.
2. **[Verified — P1] Unnecessary Trailing Sleep (`HidReportSender.kt:287-297`)**: On attempt #2 failure (`attempt == 1`), `send()` executes `SystemClock.sleep(3)` even though the loop immediately exits. Also `SystemClock.sleep()` blocks `hid-tx` instead of non-blocking `postDelayed` backoff or counting drops cleanly.
3. **[Verified — P1] Per-Report Allocations (`HidReports.kt:15-56`)**: `mouse()`, `keyboard()`, `consumer()`, and `splitMotion()` allocate fresh `ByteArray` / `List` objects on every single report flush.
   - **[Proposed Fix]** Add reusable pre-allocated scratch buffers inside `HidReportSender` (`mouseBuf[5]`, `kbdBuf[8]`, `consumerBuf[2]`) and zero-alloc chunk iteration.
4. **[Verified — P2] `CharToHidMapper.kt` ASCII-only**: Maps US-English printable ASCII plus `\n`, `\t`, `\b`; unsupported Unicode characters are silently skipped (`typeClipboard` reports count). Keep explicit warning to user.
5. **[Verified — P2] Missing Numpad Constants**: `HidConstants.kt` stops before `KEY_NUMLOCK (0x53)`–`KEY_KP_PERIOD (0x63)`, though the descriptor allows up to `0x65`.
6. **[Verified — P2] `send()` ignores `return` value telemetry**: Drops/retries are only logged at `Log.v` / `Log.w`. No counters for P50/P95/P99 latency, queue depth, submit rate, or failure count.
