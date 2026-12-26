# 01 — Original Baseline Build Report (`hid-remote` `main`)

> **Commit**: `041413f2aee6b558312af9b399284c94fe4c02ec` (unmodified `main`)  
> **JDK**: OpenJDK `21.0.13.1 LTS` (`C:\Users\Lenovo\AppData\Local\Tools\jdk-21`)  
> **Android SDK**: `platforms/android-36.1`, `build-tools/36.1.0`  
> **Gradle**: `9.3.1` (`--no-daemon --stacktrace`)  
> **Date**: 2026-12-27 IST (`2026-12-26T19:37Z`–`19:47Z`)

---

## 1. Execution Summary

| Gradle Task | Exit Code | Wall-Clock Time | Result | Notes |
|---|---:|---:|---|---|
| `.\gradlew.bat assembleDebug --no-daemon --stacktrace` | `0` | `322.0s` (Gradle reports `5m 21s`) | **PASS** | Cold run: downloaded Gradle 9.3.1 & Maven artifacts; 37 actionable tasks |
| `.\gradlew.bat testDebugUnitTest --no-daemon --stacktrace` | `0` | `140.1s` (Gradle reports `2m 19s`) | **PASS** | **36 tests, 0 failures, 0 errors, 0 skipped** (includes Robolectric + Roborazzi) |
| `.\gradlew.bat lintDebug --no-daemon --stacktrace` | `1` | `107.3s` (Gradle reports `1m 46s`) | **FAIL (2 Errors, 71 Warnings)** | 73 total issues in `lint-results-debug.xml` |

---

## 2. Build Artifacts

| Artifact | Path | Size (bytes) | Size (MB) |
|---|---|---:|---:|
| Baseline Debug APK | `D:\AirLink\app\build\outputs\apk\debug\app-debug.apk` | `56,913,066` | `54.28 MB` |
| Metadata | `D:\AirLink\app\build\outputs\apk\debug\output-metadata.json` | `429` | — |
| Upstream Signed Release APK | `D:\AirLink\release\HID-Remote-v1.0.0.apk` | `2,393,118` | `2.28 MB` |

**SHA-256 of `release/HID-Remote-v1.0.0.apk`**: `de15d16abe8d961f68dd0b4484c43f76c00544f39a5eadcf14f3741bda3e5000` (matches `.sha256` file verbatim).

---

## 3. Unit & Screenshot Test Breakdown

| Test Suite | Tests | Failures | Errors | Skipped | Time (s) |
|---|---:|---:|---:|---:|---:|
| `com.example.ExampleRobolectricTest` | 1 | 0 | 0 | 0 | 31.193 |
| `com.example.ExampleUnitTest` | 1 | 0 | 0 | 0 | 0.004 |
| `com.example.GreetingScreenshotTest` | 1 | 0 | 0 | 0 | 7.282 |
| `com.example.GyroPointerTest` | 5 | 0 | 0 | 0 | 0.007 |
| `com.example.HidReportsTest` | 8 | 0 | 0 | 0 | 0.009 |
| `com.example.InputProcessingTest` | 7 | 0 | 0 | 0 | 0.012 |
| `com.example.ReadmeScreenshotTest` | 9 | 0 | 0 | 0 | 3.244 |
| `com.example.RemoteUiScreenshotTest` | 4 | 0 | 0 | 0 | 0.641 |
| **TOTAL** | **36** | **0** | **0** | **0** | **42.392** |

---

## 4. Kotlin Compiler Warnings (Verified)

During `:app:compileDebugKotlin`:
1. `DevicesScreen.kt:139:52` — `Icons.Rounded.BluetoothSearching` deprecated (use `Icons.AutoMirrored.Rounded.BluetoothSearching`)
2. `DevicesScreen.kt:281:37` — `Icons.Rounded.BluetoothSearching` deprecated
3. `MediaRemoteScreen.kt:198:32` — `Icons.Rounded.KeyboardArrowLeft` deprecated (use `Icons.AutoMirrored.Rounded.KeyboardArrowLeft`)
4. `MediaRemoteScreen.kt:203:32` — `Icons.Rounded.KeyboardArrowRight` deprecated (use `Icons.AutoMirrored.Rounded.KeyboardArrowRight`)

Also emitted during packaging:
- `stripDebugDebugSymbols`: `Unable to strip the following libraries, packaging them as they are: libandroidx.graphics.path.so.`
- SDK XML warning: `This version only understands SDK XML versions up to 3 but an SDK XML file of version 4 was encountered.` (benign mismatch with command-line tools r24).

---

## 5. Android Lint Findings (Exact XML Summary)

**Total**: `73` issues — **`2` Errors**, **`71` Warnings**.

### Errors (2) — Cause `lintDebug` Exit Code `1`
1. **`[Error] MissingPermission`** — `app/src/main/java/com/example/MainActivity.kt:114`  
   `startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))` requires checking `BLUETOOTH_CONNECT` or handling `SecurityException`.
2. **`[Error] WrongConstant`** — `app/src/main/java/com/example/ui/components/TouchpadView.kt:126`  
   `view.requestUnbufferedDispatch(InputDevice.SOURCE_TOUCHSCREEN)` triggers Lint `WrongConstant` expecting `SOURCE_CLASS_*` (`InputDevice.SOURCE_CLASS_POINTER`). *(Note: `SOURCE_TOUCHSCREEN = 0x1002` contains `SOURCE_CLASS_POINTER = 0x0002`, and Android's API accepts `SOURCE_TOUCHSCREEN` at runtime; however, Android Lint flags it as an error against SDK 36.1 metadata.)*

### Warnings Grouped (71)
| Lint ID | Severity | Count | Location |
|---|---|---:|---|
| `UnusedResources` | Warning | 52 | `app/src/main/res/values/strings.xml` (lines 8–58) & unused resources |
| `GradleDependency` | Warning | 8 | `gradle/libs.versions.toml` (core-ktx, activity-compose, compose-bom, lifecycle ×3, test-core, runner) |
| `NewerVersionAvailable` | Warning | 8 | `gradle/libs.versions.toml` (kotlin-compose 2.5.0, coroutines 1.11.0 ×2, robolectric 4.18.1, roborazzi 1.84.0 ×4) |
| `AndroidGradlePluginVersion` | Warning | 1 | `gradle/libs.versions.toml:2` (AGP 9.1.1 → 9.5.3) |
| `ObsoleteSdkInt` | Warning | 1 | `app/src/main/res/mipmap-anydpi-v26` (`minSdk = 28`) |
| `RedundantLabel` | Warning | 1 | `app/src/main/AndroidManifest.xml:36` (`android:label` on `MainActivity` duplicates `<application>`) |
