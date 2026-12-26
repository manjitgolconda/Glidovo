# 10 — UI/UX & Theme Analysis

> Sources: `app/src/main/java/com/example/ui/` (15 files), `app/src/main/res/`.

---

## 1. Screen Inventory (Verified)

| Screen / Component | File | Lines | Purpose | Responsive Support |
|---|---|---:|---|---|
| `WelcomeScreen` | `WelcomeScreen.kt` | 189 | Staggered-reveal first-run onboarding + Nearby devices prompt | Centered `maxWidth 560.dp`, scrollable |
| `RemoteScreen` | `MainActivity.kt` | — | Root screen: `ConnectionStatusBar`, optional warning card, `TouchpadView`, `MouseButtonsBar`, optional `RemoteKeyboardSheet` | Side-by-side when `landscape && width >= 560.dp`; stacked otherwise |
| `DevicesScreen` | `DevicesScreen.kt` | 503 | Current host card, OS-specific pairing steps, discoverable trigger, paired hosts list | Centered `maxWidth 720.dp` |
| `HelpScreen` | `DevicesScreen.kt` | — | Expandable FAQ cards (7 topics) | Centered `maxWidth 720.dp` |
| `FullKeyboardScreen` | `FullKeyboardScreen.kt` | 293 | Landscape 6-row PC keyboard + optional 30% side touchpad; auto-hides system bars | Split enabled at `maxWidth >= 640.dp` |
| `MediaRemoteScreen` | `MediaRemoteScreen.kt` | 337 | Nav pills, circular D-pad, VOL/TRACK rockers, Play/Mute/Stop, Presentation clicker, Brightness/Search/Fullscreen | 2-column landscape at `width >= 560.dp` |
| `SettingsScreen` | `SettingsDialog.kt` (misnamed!) | 606 | Hero, Host OS, Pointer, Scrolling, Gestures, Full Keyboard, Connection, Appearance, General, About + Links | 2-column at `maxWidth >= 840.dp` |

---

## 2. Current Design System vs AirLink Target Design

| Token | Upstream Default | Upstream AMOLED | **AirLink Target (Nothing OS Inspired)** |
|---|---|---|---|
| Background | `#0A0E17` | `#000000` | **`#000000`** (AMOLED Black default) |
| Surface | `#121826` | `#0B0D12` | **`#101010`** |
| Elevated Surface | `#1A2233` / `#243048` | `#14171F` / `#1E2330` | **`#191919`** |
| Primary Text | `#F1F5F9` | `#F1F5F9` | **`#FFFFFF`** |
| Secondary Text | `#A7B1C4` | `#A7B1C4` | **`#929292`** |
| Primary Accent | `#22D3EE` (Cyan) | `#22D3EE` | **`#FF3131`** (Signal Red) |
| Connected Green | `#34D399` | `#34D399` | **`#36E58C`** |
| Typography | `FontFamily.Default` | `FontFamily.Default` | Crisp high-contrast geometric sans + monospace metrics |

---

## 3. UI/UX Defects & Improvements

1. **[Verified — P2] Broken Monochrome Launcher Icon**: `mipmap-anydpi-v26/ic_launcher.xml` & `ic_launcher_round.xml` reference `@drawable/ic_launcher_foreground` instead of `@drawable/ic_launcher_monochrome`. Android 13+ themed icons render poorly.
2. **[Verified — P2] Template Names**: `Theme.MyApplication` (`themes.xml`, `AndroidManifest.xml`), `MyApplicationTheme` (`Theme.kt`).
3. **[Verified — P2] Hardcoded English Strings**: 52 unused string resources in `strings.xml` cause 52 `UnusedResources` lint warnings.
4. **[Verified — P3] Missing Dedicated Bottom Navigation**: Navigation uses icon buttons in the top status bar (`Media`, `Keyboard`, `Settings`, tap chip → `Devices`). AirLink requires clean bottom navigation: **Mouse · Keyboard · Air Mouse · Media · More**.
5. **[Verified — P3] No Diagnostics Screen**: No view for measured P50/P95/P99 app latency, report rate, queue depth, failed sends, or sensor rate.
6. **[Verified — P3] No Reduced-Effects Mode**: Cannot turn off animations/dot-grid/glow for maximum responsiveness.
7. **[Verified — P3] Deprecated Icons**: `Icons.Rounded.BluetoothSearching` (×2), `Icons.Rounded.KeyboardArrowLeft`, `Icons.Rounded.KeyboardArrowRight`.
8. **[Verified — P3] `ConnectionStatusBar.kt:101`**: Clicking status chip on `NotSupported` opens Devices instead of retrying.
