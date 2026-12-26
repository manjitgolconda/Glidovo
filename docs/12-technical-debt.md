# 12 — Technical Debt & Risk Register

> Every finding cites exact file paths and line numbers from `upstream-baseline` (`041413f2aee6b558312af9b399284c94fe4c02ec`).

---

## P0 — Build / Lint / Privacy / Input Safety

| ID | Location | Evidence | Impact | Recommended Fix |
|---|---|---|---|---|
| TD-01 | `MainActivity.kt:114` | `lintDebug` Error `MissingPermission`: `startActivity(Intent(ACTION_REQUEST_ENABLE))` without checking `BLUETOOTH_CONNECT` | Fails `lintDebug` (`exit=1`); `SecurityException` on API 31+ | Check `BLUETOOTH_CONNECT` before firing intent, keep `try/catch (SecurityException)` |
| TD-02 | `TouchpadView.kt:126` | `lintDebug` Error `WrongConstant`: `requestUnbufferedDispatch(InputDevice.SOURCE_TOUCHSCREEN)` | Fails `lintDebug` (`exit=1`) | Pass `InputDevice.SOURCE_CLASS_POINTER` (verify unbuffered dispatch behavior & clear lint error) |

---

## P1 — Latency, Queueing, Stuck-Input & Sensor Precision

| ID | Location | Evidence | Impact | Recommended Fix |
|---|---|---|---|---|
| TD-03 | `HidReportSender.kt:55, 252-270` | Single `ops` `ArrayDeque` holds clicks, button transitions, keys, consumer keys, and multi-second `typeKeys()` batches | **Head-of-line blocking**: clicking or releasing a drag during 200-char clipboard typing stalls ~4.4 s | Split into priority lane (`urgentOps`: button holds, clicks, releases) + bulk lane (`typingOps`) with `cancelTyping()` |
| TD-04 | `HidReportSender.kt:287-297` | `repeat(2) { ...; SystemClock.sleep(SEND_RETRY_DELAY_MS) }` | Sleeps 3 ms synchronously on `hid-tx` looper — **even after attempt #2 fails** | Skip sleep on final attempt; add drop/retry counters; evaluate non-blocking retry |
| TD-05 | `TouchpadView.kt:381-387` | `pendingTap = scope.launch { delay(200L); tap(1,1) }` when `tapToClick && tapToDrag` | Every single 1-finger click lags by 200 ms | Configurable double-tap window; instant click when tap-drag disabled or instant-down mode selected |
| TD-06 | `TouchpadView.kt:265-278` & `HidReports.kt:15-56` | `filter`, `map`, `ByteArray(...)`, `List<MouseChunk>` allocated on every touch event / 8 ms flush | GC pressure at 120–240 Hz causes micro-stutter | Pre-allocated `ByteArray` scratch buffers in `HidReportSender`; index loops in `TouchpadView` |
| TD-07 | `HidRemoteViewModel.kt:225`, `GyroPointer.kt:1-70` | Gyro registered on main looper; fixed X/Z axes (no rotation compensation); no bias calibration; no One Euro/EMA filter; no `isFinite()` guard | Drifts, breaks in landscape, jitters with hand tremor, wastes main-thread budget | Orientation-compensated `GyroPointer` v2 with One Euro + EMA, auto/manual bias calibration, background handler option, `NaN`/Inf guard |
| TD-08 | `TouchpadView.kt:116-119, 250-355` | No palm rejection; inline 220-line gesture logic; snapshot state mutated inside `pointerInput` loop | Palm touches trigger cursor jumps; hard to unit test | Extract pure deterministic `GestureEngine` with palm rejection, pinch-to-zoom, 4-finger gestures, and full JVM tests |

---

## P2 — Architecture, Maintainability, Branding & Lint Warnings

| ID | Location | Evidence | Impact | Recommended Fix |
|---|---|---|---|---|
| TD-09 | `HidRemoteViewModel.kt` (539 lines) | Monolithic God-ViewModel | Tight coupling across BT, HID, sensors, settings, navigation, haptics | Extract coordinators/engines under `core/*` and slim down ViewModel(s) |
| TD-10 | `PointerAccelerator.kt:85-97` | `ScrollAccumulator` buried in `PointerAccelerator.kt`; README inaccurately claims it's a separate file | Confusing layout & missing features (X/Y sens, dead zone, smoothing, profiles) | Separate cleanly and add configurable profiles |
| TD-11 | `SettingsDialog.kt` | Contains full-screen `SettingsScreen`, not a dialog | Misleading filename | Rename/place in `features/settings/SettingsScreen.kt` |
| TD-12 | `mipmap-anydpi-v26/ic_launcher*.xml` | `<monochrome>` points to `@drawable/ic_launcher_foreground` instead of `@drawable/ic_launcher_monochrome` | Broken Android 13+ themed icon; unused `ic_launcher_monochrome.xml` | Fix with new AirLink adaptive + monochrome icon in `mipmap-anydpi/` (also resolves `ObsoleteSdkInt`) |
| TD-13 | `AndroidManifest.xml:23, 36`, `backup_rules.xml`, `data_extraction_rules.xml` | `allowBackup="true"` with empty template XML; `RedundantLabel` warning | Minor privacy/lint issues | Set explicit backup rules (or disable backup for sensitive pairing prefs) and remove redundant activity label |
| TD-14 | `strings.xml:8-58` | 52 unused string resources (`UnusedResources` lint warnings) | Lint noise | Clean up / wire strings properly during AirLink UI rebuild |
| TD-15 | `SettingsRepository.kt:12`, `BluetoothHidManager.kt:279-285`, `Theme.kt:26`, `themes.xml:4` | Leftover names: `hid_remote_prefs`, `"HID Remote"` SDP, `MyApplicationTheme`, `Theme.MyApplication` | Stale branding | Rebrand to AirLink (`airlink_prefs`, `"AirLink"`, `AirLinkTheme`, `Theme.AirLink`) with optional one-time prefs migration |
| TD-16 | `HidRemoteViewModel.kt:61` | Uses deprecated `Vibrator` service | API deprecation on API 31+ | Use `VibratorManager` on API 31+ with fallback |
| TD-17 | `HidConstants.kt` | Missing numpad keycode constants (`0x53`–`0x63`) | Cannot build numpad tab without magic bytes | Add named constants (`LOGICAL_MAXIMUM 0x65` already covers them!) |

---

## P3 — Minor Deprecations & Polish

| ID | Location | Evidence | Impact | Recommended Fix |
|---|---|---|---|---|
| TD-18 | `DevicesScreen.kt:139, 281`, `MediaRemoteScreen.kt:198, 203` | 4 deprecated non-AutoMirrored Material icons | Compiler warnings | Switch to `Icons.AutoMirrored.Rounded.*` |
| TD-19 | `ConnectionStatusBar.kt:101` | Clicking status chip on `NotSupported` opens Devices instead of retrying | Minor UX inconsistency | Route `NotSupported` to `onRetry()` (or show clear explanation) |
| TD-20 | `HidRemoteViewModel.kt:162` | Calls `sender.move(0, 0)` on zero output | Minor redundant call | Short-circuit if `out.dx == 0 && out.dy == 0` |
