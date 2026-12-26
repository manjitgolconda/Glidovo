# 02 — Dependency & SDK Inventory

> Source: `D:\AirLink\gradle\libs.versions.toml`, `D:\AirLink\app\build.gradle.kts`, `D:\AirLink\settings.gradle.kts`, `D:\AirLink\gradle\wrapper\gradle-wrapper.properties`, `D:\AirLink\gradle.properties`

---

## 1. Build System & SDK Requirements

| Property | Value |
|---|---|
| Gradle Wrapper | `9.3.1` (`gradle-9.3.1-bin.zip`) |
| AGP (`com.android.application`) | `9.1.1` (newer available: `9.5.3`) |
| Kotlin Compose Plugin | `2.2.10` (newer available: `2.5.0`) |
| Foojay Resolver Plugin | `1.0.0` |
| `compileSdk` | `36` (`minorApiLevel = 1` → Android 36.1) |
| `targetSdk` | `36` |
| `minSdk` | `28` (Android 9.0 Pie — minimum for `BluetoothHidDevice`) |
| `sourceCompatibility` / `targetCompatibility` | `JavaVersion.VERSION_11` |
| `namespace` | `com.example` |
| `applicationId` | `io.github.prajwal032004.hidremote` (debug suffix `.debug`) |
| `versionCode` / `versionName` | `1` / `"1.0.0"` (debug suffix `-debug`) |
| `buildFeatures` | `compose = true`, `buildConfig = true` |
| `dependenciesInfo` | `includeInApk = false`, `includeInBundle = false` |
| `testOptions` | `unitTests.isIncludeAndroidResources = true` |
| Gradle Flags | `-Xmx4g`, `parallel=true`, `nonTransitiveRClass=true`, `caching=true`, `configuration-cache=true`, `workers.max=4`, `kotlin.compiler.execution.strategy=in-process` |

---

## 2. Plugins

| Alias | Plugin ID | Version | Scope |
|---|---|---|---|
| `android-application` | `com.android.application` | `9.1.1` | `:app` |
| `kotlin-compose` | `org.jetbrains.kotlin.plugin.compose` | `2.2.10` | `:app` |
| `roborazzi` | `io.github.takahirom.roborazzi` | `1.59.0` | `:app` |

---

## 3. Libraries & Dependencies

| Scope | Coordinate | Version | Purpose | Newer (Lint) |
|---|---|---|---|---|
| `implementation` | `androidx.compose:compose-bom` | `2024.09.00` | Compose BOM alignment | `2026.12.00` |
| `implementation` | `androidx.activity:activity-compose` | `1.10.1` | Edge-to-edge, `setContent`, activity result launchers | `1.13.1` |
| `implementation` | `androidx.compose.material:material-icons-core` | BOM | Core Material icons | — |
| `implementation` | `androidx.compose.material:material-icons-extended` | BOM | Extended Material Rounded icons (note: R8 shrinks in release; large in debug APK) | — |
| `implementation` | `androidx.compose.material3:material3` | BOM | Material 3 components & theme | — |
| `implementation` | `androidx.compose.ui:ui` | BOM | Compose UI runtime | — |
| `implementation` | `androidx.compose.ui:ui-graphics` | BOM | Graphics/Canvas/Brush | — |
| `implementation` | `androidx.compose.ui:ui-tooling-preview` | BOM | Preview annotations | — |
| `implementation` | `androidx.core:core-ktx` | `1.18.0` | `ContextCompat`, `WindowCompat` | `1.20.0` |
| `implementation` | `androidx.lifecycle:lifecycle-runtime-compose` | `2.8.7` | `collectAsStateWithLifecycle`, `LifecycleEventEffect` | `2.11.1` |
| `implementation` | `androidx.lifecycle:lifecycle-runtime-ktx` | `2.8.7` | Lifecycle extensions | `2.11.1` |
| `implementation` | `androidx.lifecycle:lifecycle-viewmodel-compose` | `2.8.7` | `viewModel()` | `2.11.1` |
| `implementation` | `org.jetbrains.kotlinx:kotlinx-coroutines-android` | `1.10.2` | Coroutines/Flow Android dispatcher | `1.11.0` |
| `testImplementation` | `androidx.compose.ui:ui-test-junit4` | BOM | Compose UI test rule | — |
| `testImplementation` | `androidx.test:core` | `1.6.1` | `ApplicationProvider` | `1.7.0` |
| `testImplementation` | `androidx.test.ext:junit` | `1.3.0` | AndroidX JUnit4 | — |
| `testImplementation` | `junit:junit` | `4.13.2` | JUnit 4 runner | — |
| `testImplementation` | `org.jetbrains.kotlinx:kotlinx-coroutines-test` | `1.10.2` | Coroutine testing | `1.11.0` |
| `testImplementation` | `org.robolectric:robolectric` | `4.16.1` | Host JVM Android SDK 36 simulation | `4.18.1` |
| `testImplementation` | `io.github.takahirom.roborazzi:roborazzi` | `1.59.0` | Screenshot capture | `1.84.0` |
| `testImplementation` | `io.github.takahirom.roborazzi:roborazzi-compose` | `1.59.0` | Compose screenshot support | `1.84.0` |
| `testImplementation` | `io.github.takahirom.roborazzi:roborazzi-junit-rule` | `1.59.0` | Screenshot JUnit rule | `1.84.0` |
| `androidTestImplementation` | `androidx.compose.ui:ui-test-junit4` | BOM | Instrumented Compose tests | — |
| `androidTestImplementation` | `androidx.test.espresso:espresso-core` | `3.7.0` | Espresso | — |
| `androidTestImplementation` | `androidx.test.ext:junit` | `1.3.0` | AndroidX JUnit4 | — |
| `androidTestImplementation` | `androidx.test:runner` | `1.6.2` | Instrumentation runner | `1.7.0` |
| `debugImplementation` | `androidx.compose.ui:ui-test-manifest` | BOM | Compose test manifest | — |
| `debugImplementation` | `androidx.compose.ui:ui-tooling` | BOM | Compose tooling | — |

> **Upgrade Policy**: Keep AGP `9.1.1`, Kotlin `2.2.10`, Compose BOM `2024.09.00`, Robolectric `4.16.1`, and Roborazzi `1.59.0` stable during initial AirLink refactor to avoid introducing unrelated breaking changes or invalidating screenshot infrastructure. Only add dependencies when clearly justified (none required for core Bluetooth HID/input/sensor work).

---

## 4. Permissions & Hardware Features (`AndroidManifest.xml`)

| Permission / Feature | Max SDK | Purpose |
|---|---|---|
| `android.permission.BLUETOOTH` | `30` | Legacy BT access |
| `android.permission.BLUETOOTH_ADMIN` | `30` | Legacy BT admin |
| `android.permission.ACCESS_FINE_LOCATION` | `30` | Legacy BT discovery requirement |
| `android.permission.BLUETOOTH_CONNECT` | — | Android 12+ bonded devices & HID connect |
| `android.permission.BLUETOOTH_SCAN` (`neverForLocation`) | — | Android 12+ BT scan |
| `android.permission.BLUETOOTH_ADVERTISE` | — | Android 12+ discoverability |
| `android.permission.VIBRATE` | — | Haptic feedback |
| `android.hardware.bluetooth` (`required="true"`) | — | Hardware requirement |
| `android.permission.INTERNET` | **NOT DECLARED** | Zero network access in Bluetooth-only mode |

---

## 5. Attribution & Licensing

- Original repository (`hid-remote`) is MIT licensed: `Copyright (c) 2026 Prajwal A B (github.com/prajwal032004)`.
- Full `LICENSE` text and third-party attribution must be retained in AirLink.
- All AndroidX / Kotlin / Coroutines / Robolectric / Roborazzi libraries are Apache 2.0; JUnit 4 is EPL 1.0.
