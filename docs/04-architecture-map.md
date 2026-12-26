# 04 — Architecture Map & Lifecycle Diagrams

> Sources: `MainActivity.kt`, `HidRemoteViewModel.kt`, `BluetoothHidManager.kt`, `HidReportSender.kt`, `SettingsRepository.kt`.

---

## 1. Complete Application Architecture (Verified)

```mermaid
flowchart TB
    subgraph UI["UI Layer (Jetpack Compose / Main Thread)"]
        MA["MainActivity\n(Edge-to-Edge, Launchers, Lifecycle)"]
        WS["WelcomeScreen"]
        CSB["ConnectionStatusBar"]
        CWC["CompatibilityWarningCard"]
        TP["TouchpadView\n(pointerInput + unbuffered dispatch)"]
        MBB["MouseButtonsBar\n(Left / Wheel / Right / DragLock)"]
        RKS["RemoteKeyboardSheet\n(Keys / Fn / Shortcuts / Type)"]
        FKS["FullKeyboardScreen\n(Landscape 6-row + split pad)"]
        MRS["MediaRemoteScreen\n(D-pad / Media / Slides)"]
        DS["DevicesScreen & HelpScreen"]
        SS["SettingsScreen\n(file: SettingsDialog.kt)"]
    end

    subgraph VM["State & Orchestration"]
        HFVM["HidRemoteViewModel\n(539 lines, AndroidViewModel)"]
    end

    subgraph INPUT["Input & Sensor Pipeline"]
        PA["PointerAccelerator\n(dp -> counts + residual)"]
        SA["ScrollAccumulator\n(dp -> ticks + residual)"]
        GP["GyroPointer\n(rad/s -> counts + dead zone)"]
        TD["TextDiff\n(old/new -> backspaces + text)"]
    end

    subgraph DATA["Model & Persistence"]
        SR["SettingsRepository\n(SharedPreferences: hid_remote_prefs)"]
        US["UserSettings + AccentColor"]
        HO["HostOs + ShortcutAction matrix"]
    end

    subgraph HID["HID Engine"]
        CM["CharToHidMapper\n(ASCII -> Mod+Key)"]
        HC["HidConstants\n(Report Descriptor IDs 1/2/3)"]
        HR["HidReports\n(ByteArray encoders + splitMotion)"]
        HRS["HidReportSender\n(hid-tx HandlerThread)"]
    end

    subgraph BT["Bluetooth Engine"]
        BHM["BluetoothHidManager\n(Main-thread state machine)"]
        API["Android BluetoothHidDevice API\n(Binder IPC)"]
    end

    MA --> HFVM
    TP & MBB & CSB & RKS & FKS & MRS & DS & SS & WS --> HFVM
    HFVM --> PA & SA & GP & TD
    HFVM --> SR --> US
    HFVM --> HO
    HFVM --> CM
    HFVM --> HRS
    HRS --> HR --> HC
    HRS --> BHM
    HFVM --> BHM
    BHM --> API
```

---

## 2. Threading Model (Verified)

| Thread / Executor | Owner | Work Performed | Synchronization |
|---|---|---|---|
| `main` (UI Thread) | Android / Compose | Touch events (`pointerInput`), `Gesture` logic, `PointerAccelerator`, `ScrollAccumulator`, `SensorEventListener.onSensorChanged` (**gyro!**), `HidRemoteViewModel`, `BluetoothHidManager` state transitions, `SharedPreferences.apply()` | Single-threaded confinement for BT state & pointer math |
| `callbackExecutor` (1 thread) | `BluetoothHidManager` | Receives `BluetoothHidDevice.Callback` binder calls, re-posts `onAppStatusChanged`, `onConnectionStateChanged`, `onVirtualCableUnplug` to `mainHandler`. **Note**: `onGetReport`, `onSetReport`, `onInterruptData` execute directly on this thread and read `@Volatile hidDevice` | `@Volatile` on `hidDevice` & `connectedDevice` |
| `hid-tx` (`HandlerThread`, `THREAD_PRIORITY_URGENT_DISPLAY`) | `HidReportSender` | Coalesced motion flushes, ordered op queue draining, `proxy.sendReport()`, retries (`SystemClock.sleep(3)`), idle `syncState()` | `synchronized(lock)` for `pendingX/Y/W/P` + `flushScheduled` |
| `viewModelScope` (`Dispatchers.Main.immediate`) | `HidRemoteViewModel` | Collects `settings`, `connectionState`, delays `BACKGROUND_GRACE_MS = 60_000L` | Coroutine structured concurrency |

---

## 3. Application & HID Lifecycle Diagram (Verified)

```mermaid
sequenceDiagram
    participant OS as Android Activity Lifecycle
    participant MA as MainActivity
    participant VM as HidRemoteViewModel
    participant BHM as BluetoothHidManager
    participant TX as HidReportSender (hid-tx)
    participant SYS as BluetoothHidDevice Service

    OS->>MA: onCreate()
    MA->>VM: viewModel() init
    VM->>BHM: initialize()
    BHM->>SYS: getProfileProxy(HID_DEVICE)
    SYS-->>BHM: onServiceConnected(proxy)
    BHM->>SYS: registerApp(SDP, null, QOS_OUT, callbackExecutor, hidCallback)
    SYS-->>BHM: onAppStatusChanged(plugged, true)

    OS->>MA: ON_START
    MA->>VM: onAppForegrounded()
    VM->>BHM: initialize() (cancels backgroundJob)

    OS->>MA: ON_RESUME
    MA->>VM: retryInitialization()

    Note over OS,SYS: User leaves app (Home / App Switch / Rotation dialog)
    OS->>MA: ON_STOP
    MA->>VM: onAppBackgrounded()
    VM->>VM: release physicalButtons, dragLock, tapDrag, modifiers, airMouse
    VM->>TX: releaseAll() (zeroes all reports)
    VM->>VM: delay(60_000 ms) unless stayConnectedInBackground
    VM->>BHM: suspend()
    BHM->>SYS: disconnect(dev) + unregisterApp() + closeProfileProxy()

    OS->>MA: Activity destroyed / Process cleared
    VM->>BHM: onCleared() -> cleanup()
    BHM->>TX: shutdown() (quitSafely)
    BHM->>BHM: unregisterReceiver + callbackExecutor.shutdown()
```

---

## 4. Defect & Improvement Notes

- **[Verified]** **God-ViewModel**: `HidRemoteViewModel` (539 lines) couples Bluetooth orchestration, input processing, sensor management, haptics, settings, navigation backstack, and clipboard/snippets.
- **[Verified]** **`ON_STOP` drops drag state**: `MainActivity.kt:166` calls `onAppBackgrounded()` on every `ON_STOP`, immediately releasing `isDragLockActive`, `isTapDragActive`, `modifiers`, and `airMouse` even for transient system overlays (e.g., permission or discoverability dialogs).
- **[Proposed]** Modularize AirLink into `core/{bluetooth,hid,input,gesture,sensors,performance,settings}`, `features/{touchpad,keyboard,airmouse,media,presentation,devices,settings}`, and `ui/{components,screens,theme,navigation}` while keeping the tested Bluetooth core intact.
