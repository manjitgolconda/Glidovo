package com.glidovo.remote.viewmodel

import android.app.Application
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.glidovo.remote.BuildConfig
import com.glidovo.remote.core.bluetooth.BluetoothDeviceModel
import com.glidovo.remote.core.bluetooth.BluetoothDiagnostics
import com.glidovo.remote.core.bluetooth.BluetoothHidManager
import com.glidovo.remote.core.bluetooth.HidConnectionState
import com.glidovo.remote.core.gesture.SwipeDirection
import com.glidovo.remote.core.hid.CharToHidMapper
import com.glidovo.remote.core.hid.HidMouseButtons
import com.glidovo.remote.core.input.PerformanceProfile
import com.glidovo.remote.core.input.PointerAccelerator
import com.glidovo.remote.core.input.ScrollAccumulator
import com.glidovo.remote.core.input.TextDiff
import com.glidovo.remote.core.performance.PerformanceMetrics
import com.glidovo.remote.core.performance.PerformanceSnapshot
import com.glidovo.remote.core.settings.CustomShortcut
import com.glidovo.remote.core.settings.HostCommand
import com.glidovo.remote.core.settings.SettingsRepository
import com.glidovo.remote.core.settings.ShortcutAction
import com.glidovo.remote.core.settings.UserSettings
import com.glidovo.remote.core.settings.commandFor
import com.glidovo.remote.core.hid.HidReportSender
import com.glidovo.remote.core.transport.BluetoothTransport
import com.glidovo.remote.core.transport.ConnectionManager
import com.glidovo.remote.core.transport.ConnectionMode
import com.glidovo.remote.core.transport.GlidovoSystemAction
import com.glidovo.remote.core.transport.TransportMetrics
import com.glidovo.remote.core.update.GlidovoUpdateChecker
import com.glidovo.remote.core.update.ReleaseInfo
import com.glidovo.remote.core.update.UpdateCheckResult
import com.glidovo.remote.core.wifi.DeviceDiscoveryManager
import com.glidovo.remote.core.wifi.DiscoveredDesktop
import com.glidovo.remote.core.wifi.PairingQrPayload
import com.glidovo.remote.core.wifi.SecurityManager
import com.glidovo.remote.core.wifi.TrustedWifiHost
import com.glidovo.remote.core.wifi.WiFiTransport
import com.glidovo.remote.core.wifi.WifiConnectionState
import com.glidovo.remote.features.airmouse.AirMouseController
import com.glidovo.remote.ui.navigation.AppScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch

/** Sticky modifier state: one-shot modifiers clear after the next key or click; locked ones stay. */
data class ModifierState(val oneShot: Int = 0, val locked: Int = 0) {
    val active: Int get() = oneShot or locked
}

class GlidovoViewModel(application: Application) : AndroidViewModel(application) {

    val metrics = PerformanceMetrics()
    private val hidManager = BluetoothHidManager(application, metrics)
    private val sender = hidManager.sender
    private val settingsRepository = SettingsRepository(application)

    // Unified dual-connectivity (Bluetooth HID + GLV2 Wi-Fi / Hotspot)
    private val wifiSecurityManager = SecurityManager(application)
    val bluetoothTransport = BluetoothTransport(hidManager)
    val wifiTransport = WiFiTransport(application, wifiSecurityManager, viewModelScope)
    val discoveryManager = DeviceDiscoveryManager(application, viewModelScope)
    val connectionManager = ConnectionManager(bluetoothTransport, wifiTransport)

    val selectedConnectionMode: StateFlow<ConnectionMode> = connectionManager.selectedMode
    val wifiState: StateFlow<WifiConnectionState> = wifiTransport.state
    val wifiMetrics: StateFlow<TransportMetrics> = wifiTransport.metrics
    val bluetoothMetrics: StateFlow<TransportMetrics> = bluetoothTransport.metrics
    val discoveredDesktops: StateFlow<List<DiscoveredDesktop>> = discoveryManager.devices
    val isScanningWifi: StateFlow<Boolean> = discoveryManager.isScanning
    val discoveryDiagnostic: StateFlow<String?> = discoveryManager.diagnosticMessage

    private val _trustedWifiHosts = MutableStateFlow(wifiSecurityManager.listTrustedHosts())
    val trustedWifiHosts: StateFlow<List<TrustedWifiHost>> = _trustedWifiHosts.asStateFlow()

    private val _availableUpdate = MutableStateFlow<ReleaseInfo?>(null)
    val availableUpdate: StateFlow<ReleaseInfo?> = _availableUpdate.asStateFlow()
    private var isCheckingForUpdate = false

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        application.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        application.getSystemService(Vibrator::class.java)
    }

    val airMouseController = AirMouseController(application) { dx, dy ->
        sender.move(dx, dy)
    }

    val connectionState: StateFlow<HidConnectionState> = hidManager.connectionState
    val pairedDevices: StateFlow<List<BluetoothDeviceModel>> = hidManager.pairedDevices
    val settings: StateFlow<UserSettings> = settingsRepository.settings
    val capsLockOn: StateFlow<Boolean> = hidManager.capsLockOn
    val bluetoothDiagnostics: StateFlow<BluetoothDiagnostics> = hidManager.diagnostics

    private val localMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = merge(hidManager.events, wifiTransport.events, localMessages)
        .shareIn(viewModelScope, SharingStarted.Eagerly)

    private val backStack = ArrayDeque<AppScreen>()
    private val _screen = MutableStateFlow(AppScreen.REMOTE)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _isKeyboardOpen = MutableStateFlow(false)
    val isKeyboardOpen: StateFlow<Boolean> = _isKeyboardOpen.asStateFlow()

    private val _isDragLockActive = MutableStateFlow(false)
    val isDragLockActive: StateFlow<Boolean> = _isDragLockActive.asStateFlow()

    private val _isTapDragActive = MutableStateFlow(false)
    val isTapDragActive: StateFlow<Boolean> = _isTapDragActive.asStateFlow()

    private val _modifiers = MutableStateFlow(ModifierState())
    val modifiers: StateFlow<ModifierState> = _modifiers.asStateFlow()

    val isAirMouseAvailable: Boolean = airMouseController.isAvailable
    val isAirMouseActive: StateFlow<Boolean> = airMouseController.isActive
    val isAirMouseCalibrating: StateFlow<Boolean> = airMouseController.isCalibrating

    private val accelerator = PointerAccelerator()
    private val verticalScroll = ScrollAccumulator()
    private val horizontalScroll = ScrollAccumulator()
    private var physicalButtons = 0
    private var backgroundJob: Job? = null

    init {
        hidManager.transportOverride = object : HidReportSender.Transport {
            override fun isReady(): Boolean = connectionManager.isReady()
            override fun send(reportId: Byte, data: ByteArray): Boolean = connectionManager.send(reportId, data)
        }
        connectionManager.selectMode(settings.value.preferredConnectionMode)
        hidManager.initialize()

        viewModelScope.launch {
            settings.collect { s ->
                val sensX = s.mouseSensitivity
                val sensY = if (s.independentAxisSensitivity) s.mouseSensitivityY else s.mouseSensitivity
                accelerator.sensitivityX = sensX
                accelerator.sensitivityY = sensY
                accelerator.acceleration = s.accelerationCurve
                accelerator.pointerMode = s.pointerMode
                accelerator.smoothingMode = s.smoothingMode
                accelerator.deadZoneDp = s.deadZoneDp
                accelerator.precisionScale = s.performanceProfile.precisionScale
                sender.motionIntervalMs = s.performanceProfile.motionIntervalMs

                airMouseController.configure(
                    sensitivity = s.airMouseSensitivity,
                    deadZoneRadS = s.gyroDeadZoneRadS,
                    filterMode = s.gyroFilterMode,
                    samplingUs = s.performanceProfile.gyroSamplingUs
                )

                val dpPerTick = SCROLL_DP_PER_TICK / s.scrollSensitivity.coerceAtLeast(0.1f)
                verticalScroll.dpPerTick = dpPerTick
                horizontalScroll.dpPerTick = dpPerTick
            }
        }

        viewModelScope.launch {
            settings
                .map { if (it.autoReconnect) it.lastConnectedDeviceAddress else null }
                .distinctUntilChanged()
                .collect { hidManager.setReconnectTarget(it) }
        }

        viewModelScope.launch {
            connectionState.collect { state ->
                bluetoothTransport.updateFromState(state)
                if (state is HidConnectionState.Connected) {
                    settingsRepository.setLastConnectedDevice(state.address)
                } else if (connectionManager.selectedMode.value == ConnectionMode.BLUETOOTH) {
                    physicalButtons = 0
                    _isDragLockActive.value = false
                    _isTapDragActive.value = false
                    _modifiers.value = ModifierState()
                    airMouseController.setActive(false)
                }
            }
        }

        viewModelScope.launch {
            wifiState.collect { state ->
                if (state is WifiConnectionState.Connected) {
                    _trustedWifiHosts.value = wifiSecurityManager.listTrustedHosts()
                    if (connectionManager.selectedMode.value == ConnectionMode.BLUETOOTH) {
                        connectionManager.selectMode(state.mode)
                    }
                } else if (state is WifiConnectionState.Error) {
                    localMessages.tryEmit(state.message)
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Dual Connectivity (Bluetooth / Wi-Fi / Hotspot)
    // ------------------------------------------------------------------

    fun selectConnectionMode(mode: ConnectionMode) {
        connectionManager.selectMode(mode)
        wifiTransport.setConnectionMode(mode)
        updateSettings { it.copy(preferredConnectionMode = mode) }
        if (mode == ConnectionMode.WIFI || mode == ConnectionMode.HOTSPOT) {
            discoveryManager.startDiscovery()
        } else {
            discoveryManager.stopDiscovery()
        }
    }

    fun startWifiDiscovery() {
        discoveryManager.startDiscovery()
    }

    fun connectWifiWithQr(rawJson: String) {
        val payload = PairingQrPayload.parse(rawJson)
        if (payload == null) {
            localMessages.tryEmit("Invalid Glidovo pairing QR code.")
            return
        }
        val mode = if (connectionManager.selectedMode.value == ConnectionMode.HOTSPOT) ConnectionMode.HOTSPOT else ConnectionMode.WIFI
        connectionManager.selectMode(mode)
        wifiTransport.connectWithQr(payload, mode)
    }

    fun connectWifiWithPin(host: String, port: Int, pin: String, label: String = host) {
        val mode = if (connectionManager.selectedMode.value == ConnectionMode.HOTSPOT) ConnectionMode.HOTSPOT else ConnectionMode.WIFI
        connectionManager.selectMode(mode)
        wifiTransport.connectWithPin(host, port, pin, label, mode)
    }

    fun connectTrustedWifi(trusted: TrustedWifiHost) {
        val mode = if (connectionManager.selectedMode.value == ConnectionMode.HOTSPOT) ConnectionMode.HOTSPOT else ConnectionMode.WIFI
        connectionManager.selectMode(mode)
        wifiTransport.connectTrusted(trusted, mode)
    }

    fun disconnectWifi() {
        wifiTransport.disconnect()
    }

    fun revokeTrustedWifi(serverId: String) {
        val current = wifiState.value as? WifiConnectionState.Connected
        if (current?.serverId == serverId) wifiTransport.disconnect()
        wifiSecurityManager.removeTrustedHost(serverId)
        _trustedWifiHosts.value = wifiSecurityManager.listTrustedHosts()
        localMessages.tryEmit("Trusted computer removed")
    }

    fun sendSystemAction(action: GlidovoSystemAction) {
        if (connectionManager.selectedMode.value != ConnectionMode.BLUETOOTH && wifiTransport.isReady) {
            haptic(Haptic.CLICK)
            wifiTransport.sendSystemAction(action)
            return
        }
        // Fallback to standard HID shortcut for Bluetooth hosts where applicable
        val mapped = when (action) {
            GlidovoSystemAction.LOCK -> ShortcutAction.LOCK_SCREEN
            GlidovoSystemAction.SHOW_DESKTOP -> ShortcutAction.SHOW_DESKTOP
            GlidovoSystemAction.SWITCH_APP -> ShortcutAction.SWITCH_APP
            GlidovoSystemAction.TASK_MANAGER -> ShortcutAction.TASK_MANAGER
            GlidovoSystemAction.SCREENSHOT -> ShortcutAction.SCREENSHOT
            else -> null
        }
        if (mapped != null) performShortcut(mapped)
        else localMessages.tryEmit("${action.label} requires Wi-Fi / Hotspot Desktop Receiver")
    }

    fun isAnyHostConnected(): Boolean =
        connectionState.value is HidConnectionState.Connected || wifiState.value is WifiConnectionState.Connected

    // ------------------------------------------------------------------
    // Performance & Diagnostics
    // ------------------------------------------------------------------

    fun performanceSnapshot(): PerformanceSnapshot = metrics.snapshot()

    fun resetPerformanceMetrics() {
        metrics.reset()
        localMessages.tryEmit("Diagnostics reset")
    }

    fun selectPerformanceProfile(profile: PerformanceProfile) {
        updateSettings {
            it.copy(
                performanceProfile = profile,
                accelerationCurve = profile.defaultAcceleration,
                smoothingMode = profile.smoothingMode,
                gyroFilterMode = profile.gyroFilterMode
            )
        }
    }

    // ------------------------------------------------------------------
    // Touchpad
    // ------------------------------------------------------------------

    fun onPointerDown() {
        accelerator.reset()
        verticalScroll.reset()
        horizontalScroll.reset()
    }

    fun onPointerMove(dxDp: Float, dyDp: Float, eventTimeMs: Long) {
        val t0 = System.nanoTime()
        val out = accelerator.process(dxDp, dyDp, eventTimeMs)
        metrics.recordTouchProcessing(System.nanoTime() - t0)
        if (out.dx != 0 || out.dy != 0) {
            sender.move(out.dx, out.dy)
        }
    }

    fun onScroll(dxDp: Float, dyDp: Float) {
        val natural = if (settings.value.naturalScroll) 1f else -1f
        val wheel = verticalScroll.add(dyDp * natural)
        val pan = horizontalScroll.add(-dxDp * natural)
        if (wheel != 0 || pan != 0) sender.scroll(wheel, pan)
    }

    fun onWheelScroll(dyDp: Float) {
        val ticks = verticalScroll.add(-dyDp)
        if (ticks != 0) sender.scroll(ticks, 0)
    }

    fun onTap(fingers: Int, count: Int = 1) {
        if (fingers >= 4) {
            performShortcut(settings.value.fourFingerTapAction)
            return
        }
        val mask = when (fingers) {
            1 -> HidMouseButtons.LEFT
            2 -> HidMouseButtons.RIGHT
            else -> HidMouseButtons.MIDDLE
        }
        haptic(Haptic.CLICK)
        sender.click(mask.toInt(), count)
        consumeOneShotModifiers()
    }

    fun onLongPress() {
        if (settings.value.longPressRightClick) {
            haptic(Haptic.HEAVY)
            sender.click(HidMouseButtons.RIGHT.toInt(), 1)
            consumeOneShotModifiers()
        }
    }

    fun onPinchZoom(zoomIn: Boolean) {
        performShortcut(if (zoomIn) ShortcutAction.ZOOM_IN else ShortcutAction.ZOOM_OUT)
    }

    fun setTapDrag(active: Boolean) {
        if (_isTapDragActive.value == active) return
        _isTapDragActive.value = active
        if (active) haptic(Haptic.CLICK)
        pushHeldButtons()
        if (!active) consumeOneShotModifiers()
    }

    fun onMultiSwipe(fingers: Int, direction: SwipeDirection) {
        val action = when (fingers) {
            3 -> when (direction) {
                SwipeDirection.UP -> ShortcutAction.TASK_VIEW
                SwipeDirection.DOWN -> ShortcutAction.SHOW_DESKTOP
                SwipeDirection.LEFT -> ShortcutAction.DESKTOP_RIGHT
                SwipeDirection.RIGHT -> ShortcutAction.DESKTOP_LEFT
            }
            else -> when (direction) {
                SwipeDirection.UP -> ShortcutAction.TASK_VIEW
                SwipeDirection.DOWN -> ShortcutAction.MINIMIZE_ALL
                SwipeDirection.LEFT -> ShortcutAction.SWITCH_APP
                SwipeDirection.RIGHT -> ShortcutAction.SWITCH_APP
            }
        }
        performShortcut(action)
    }

    // ------------------------------------------------------------------
    // Air mouse (gyroscope pointer)
    // ------------------------------------------------------------------

    fun toggleAirMouse() {
        if (!isAirMouseActive.value && connectionState.value !is HidConnectionState.Connected) {
            localMessages.tryEmit("Connect to a host first")
            return
        }
        val active = airMouseController.setActive(!isAirMouseActive.value)
        if (active) {
            haptic(Haptic.HEAVY)
            localMessages.tryEmit("Air mouse active · point top of phone at screen")
        }
    }

    fun setAirMouseActive(active: Boolean) {
        if (active && connectionState.value !is HidConnectionState.Connected) return
        if (airMouseController.setActive(active) && active) haptic(Haptic.CLICK)
    }

    fun recenterAirMouse() {
        airMouseController.recenter()
        haptic(Haptic.TICK)
    }

    fun calibrateAirMouse() {
        airMouseController.calibrate()
        haptic(Haptic.CLICK)
        localMessages.tryEmit("Hold phone still for 0.5s to calibrate gyro…")
    }

    // ------------------------------------------------------------------
    // Physical mouse buttons bar
    // ------------------------------------------------------------------

    fun onBarButton(leftSlot: Boolean, pressed: Boolean) {
        val primary = leftSlot != settings.value.leftHandedMode
        val mask = (if (primary) HidMouseButtons.LEFT else HidMouseButtons.RIGHT).toInt()
        setPhysical(mask, pressed)
    }

    fun onMiddleClick() {
        haptic(Haptic.CLICK)
        sender.click(HidMouseButtons.MIDDLE.toInt())
    }

    private fun setPhysical(mask: Int, pressed: Boolean) {
        physicalButtons = if (pressed) physicalButtons or mask else physicalButtons and mask.inv()
        if (pressed) haptic(Haptic.CLICK)
        pushHeldButtons()
        if (!pressed) consumeOneShotModifiers()
    }

    fun toggleDragLock() {
        _isDragLockActive.value = !_isDragLockActive.value
        haptic(Haptic.HEAVY)
        pushHeldButtons()
    }

    private fun pushHeldButtons() {
        var mask = physicalButtons
        if (_isDragLockActive.value || _isTapDragActive.value) mask = mask or HidMouseButtons.LEFT.toInt()
        sender.setHeldButtons(mask)
    }

    // ------------------------------------------------------------------
    // Keyboard & Shortcuts
    // ------------------------------------------------------------------

    fun sendKey(modifier: Byte, keyCode: Byte) {
        haptic(Haptic.TICK)
        sender.tapKey(modifier.toInt(), keyCode)
        consumeOneShotModifiers()
    }

    fun sendConsumerKey(usage: Int) {
        haptic(Haptic.TICK)
        sender.tapConsumer(usage)
    }

    fun toggleModifier(modifier: Byte) {
        val bit = modifier.toInt() and 0xFF
        val m = _modifiers.value
        _modifiers.value = when {
            m.locked and bit != 0 -> m.copy(locked = m.locked and bit.inv())
            m.oneShot and bit != 0 -> m.copy(oneShot = m.oneShot and bit.inv())
            else -> m.copy(oneShot = m.oneShot or bit)
        }
        haptic(Haptic.TICK)
        sender.setStickyModifiers(_modifiers.value.active)
    }

    fun lockModifier(modifier: Byte) {
        val bit = modifier.toInt() and 0xFF
        val m = _modifiers.value
        _modifiers.value = if (m.locked and bit != 0) {
            m.copy(locked = m.locked and bit.inv(), oneShot = m.oneShot and bit.inv())
        } else {
            m.copy(locked = m.locked or bit, oneShot = m.oneShot and bit.inv())
        }
        haptic(Haptic.HEAVY)
        sender.setStickyModifiers(_modifiers.value.active)
    }

    fun clearModifiers() {
        _modifiers.value = ModifierState()
        sender.setStickyModifiers(0)
    }

    private fun consumeOneShotModifiers() {
        val m = _modifiers.value
        if (m.oneShot == 0) return
        _modifiers.value = m.copy(oneShot = 0)
        sender.setStickyModifiers(m.locked)
    }

    fun sendText(text: String, onComplete: (() -> Unit)? = null) {
        val events = text.mapNotNull { CharToHidMapper.mapChar(it) }
        if (events.isEmpty()) {
            onComplete?.invoke()
            return
        }
        sender.typeKeys(events) {
            onComplete?.let { done -> viewModelScope.launch { done() } }
        }
    }

    fun cancelTyping() {
        sender.cancelTyping()
        localMessages.tryEmit("Typing cancelled")
    }

    fun streamTextChange(old: String, new: String) {
        val keystrokes = TextDiff.keystrokes(old, new)
        if (keystrokes.isNotEmpty()) sendText(keystrokes)
    }

    fun typeClipboard(text: String?) {
        if (text.isNullOrEmpty()) {
            localMessages.tryEmit("The phone's clipboard is empty")
            return
        }
        if (connectionState.value !is HidConnectionState.Connected) {
            localMessages.tryEmit("Connect to a host first")
            return
        }
        val typable = text.count { CharToHidMapper.mapChar(it) != null }
        sendText(text)
        val skipped = text.length - typable
        localMessages.tryEmit(
            if (skipped > 0) "Typing $typable characters ($skipped unsupported skipped)" else "Typing $typable characters"
        )
    }

    fun typeSnippet(text: String) {
        if (connectionState.value !is HidConnectionState.Connected) {
            localMessages.tryEmit("Connect to a host first")
            return
        }
        sendText(text)
    }

    fun saveSnippet(text: String) {
        val snippet = text.trim()
        if (snippet.isEmpty()) return
        val current = settings.value.snippets
        if (snippet in current) {
            localMessages.tryEmit("Already saved")
            return
        }
        updateSettings { it.copy(snippets = (listOf(snippet) + current).take(MAX_SNIPPETS)) }
        localMessages.tryEmit("Snippet saved")
    }

    fun deleteSnippet(text: String) {
        updateSettings { s -> s.copy(snippets = s.snippets.filterNot { it == text }) }
        localMessages.tryEmit("Snippet removed")
    }

    fun saveCustomShortcut(shortcut: CustomShortcut) {
        updateSettings { s -> s.copy(customShortcuts = (s.customShortcuts + shortcut).take(MAX_CUSTOM_SHORTCUTS)) }
        localMessages.tryEmit("Shortcut saved")
    }

    fun deleteCustomShortcut(id: String) {
        updateSettings { s -> s.copy(customShortcuts = s.customShortcuts.filterNot { it.id == id }) }
    }

    fun completeOnboarding() {
        updateSettings { it.copy(onboardingDone = true) }
    }

    fun performShortcut(action: ShortcutAction) {
        val os = settings.value.hostOs
        when (val command = os.commandFor(action)) {
            is HostCommand.Key -> {
                haptic(Haptic.CLICK)
                sender.tapKey(command.modifiers, command.keyCode)
            }
            is HostCommand.Consumer -> {
                haptic(Haptic.CLICK)
                sender.tapConsumer(command.usage)
            }
            null -> localMessages.tryEmit("Not available on ${os.label}")
        }
    }

    // ------------------------------------------------------------------
    // Navigation & Connection
    // ------------------------------------------------------------------

    fun navigate(to: AppScreen) {
        if (_screen.value == to) return
        if (to == AppScreen.REMOTE) {
            backStack.clear()
        } else {
            backStack.addLast(_screen.value)
        }
        if (to == AppScreen.DEVICES) hidManager.refreshPairedDevices()
        _screen.value = to
    }

    fun navigateBack(): Boolean {
        if (_screen.value == AppScreen.REMOTE) return false
        _screen.value = backStack.removeLastOrNull() ?: AppScreen.REMOTE
        return true
    }

    fun refreshDevices() {
        hidManager.refreshPairedDevices()
    }

    fun toggleKeyboard() {
        _isKeyboardOpen.value = !_isKeyboardOpen.value
    }

    fun setKeyboardOpen(open: Boolean) {
        _isKeyboardOpen.value = open
    }

    fun connectDevice(device: BluetoothDevice) {
        if (_screen.value == AppScreen.DEVICES) navigateBack()
        hidManager.connect(device)
    }

    fun disconnect() {
        hidManager.disconnect()
    }

    fun retryInitialization() {
        hidManager.initialize()
    }

    fun discoverableIntent(): Intent = hidManager.discoverableIntent()

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        settingsRepository.updateSettings(transform(settings.value))
    }

    fun showMessage(message: String) {
        localMessages.tryEmit(message)
    }

    fun resetSettings() {
        settingsRepository.resetToDefaults()
        localMessages.tryEmit("Settings restored to defaults")
    }

    fun onAppForegrounded() {
        backgroundJob?.cancel()
        backgroundJob = null
        hidManager.initialize()
        checkForUpdateIfDue()
    }

    fun checkForUpdateIfDue(force: Boolean = false) {
        if (isCheckingForUpdate) return
        val now = System.currentTimeMillis()
        val last = settings.value.lastUpdateCheckMs
        if (!force && last > 0L && now >= last && now - last < UPDATE_CHECK_INTERVAL_MS) return

        isCheckingForUpdate = true
        updateSettings { it.copy(lastUpdateCheckMs = now) }
        viewModelScope.launch {
            try {
                when (val result = GlidovoUpdateChecker.checkForUpdates(BuildConfig.VERSION_NAME)) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        val rel = result.release
                        if (force || rel.tagName != settings.value.dismissedUpdateTag) {
                            _availableUpdate.value = rel
                        }
                    }
                    else -> {
                        // Silently ignore offline, rate-limit, up-to-date, or server errors on launch checks.
                    }
                }
            } finally {
                isCheckingForUpdate = false
            }
        }
    }

    fun dismissUpdatePopup(skipVersion: Boolean) {
        val tag = _availableUpdate.value?.tagName
        if (skipVersion && !tag.isNullOrBlank()) {
            updateSettings { it.copy(dismissedUpdateTag = tag) }
        }
        _availableUpdate.value = null
    }

    fun onAppBackgrounded() {
        physicalButtons = 0
        _isDragLockActive.value = false
        _isTapDragActive.value = false
        _modifiers.value = ModifierState()
        airMouseController.setActive(false)
        sender.releaseAll()

        backgroundJob?.cancel()
        val connected = connectionState.value is HidConnectionState.Connected
        if (connected && settings.value.stayConnectedInBackground) return
        backgroundJob = viewModelScope.launch {
            delay(BACKGROUND_GRACE_MS)
            hidManager.suspend()
        }
    }

    private enum class Haptic { TICK, CLICK, HEAVY }

    private fun haptic(kind: Haptic) {
        if (!settings.value.hapticFeedback) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                v.vibrate(
                    VibrationEffect.createPredefined(
                        when (kind) {
                            Haptic.TICK -> VibrationEffect.EFFECT_TICK
                            Haptic.CLICK -> VibrationEffect.EFFECT_CLICK
                            Haptic.HEAVY -> VibrationEffect.EFFECT_HEAVY_CLICK
                        }
                    )
                )
            } else {
                val ms = when (kind) {
                    Haptic.TICK -> 8L
                    Haptic.CLICK -> 15L
                    Haptic.HEAVY -> 30L
                }
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        discoveryManager.stopDiscovery()
        wifiTransport.cleanup()
        airMouseController.stop()
        hidManager.cleanup()
    }

    companion object {
        const val SCROLL_DP_PER_TICK = 14f
        const val BACKGROUND_GRACE_MS = 60_000L
        const val MAX_SNIPPETS = 30
        const val MAX_CUSTOM_SHORTCUTS = 24
        const val UPDATE_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
    }
}
