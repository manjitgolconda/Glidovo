package com.glidovo.remote

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glidovo.remote.core.bluetooth.HidConnectionState
import com.glidovo.remote.core.input.PerformanceProfile
import com.glidovo.remote.core.settings.AppInfo
import com.glidovo.remote.core.settings.UserSettings
import com.glidovo.remote.features.about.AboutGlidovoScreen
import com.glidovo.remote.features.about.LegalInformationScreen
import com.glidovo.remote.features.about.PrivacyPolicyScreen
import com.glidovo.remote.features.about.UpdateAvailableDialog
import com.glidovo.remote.features.airmouse.AirMouseScreen
import com.glidovo.remote.features.devices.CompatibilityWarningCard
import com.glidovo.remote.features.devices.ConnectionStatusBar
import com.glidovo.remote.features.devices.DevicesScreen
import com.glidovo.remote.features.devices.HelpScreen
import com.glidovo.remote.features.diagnostics.DiagnosticsScreen
import com.glidovo.remote.features.gestures.GestureConfigScreen
import com.glidovo.remote.features.keyboard.FullKeyboardScreen
import com.glidovo.remote.features.keyboard.RemoteKeyboardSheet
import com.glidovo.remote.features.media.MediaRemoteScreen
import com.glidovo.remote.features.settings.SettingsScreen
import com.glidovo.remote.features.shortcuts.ShortcutEditorScreen
import com.glidovo.remote.features.system.SystemControlsScreen
import com.glidovo.remote.features.wifi.WifiConnectionScreen
import com.glidovo.remote.features.touchpad.MouseButtonsBar
import com.glidovo.remote.features.touchpad.TouchpadView
import com.glidovo.remote.ui.components.IconAction
import com.glidovo.remote.ui.components.WelcomeScreen
import com.glidovo.remote.ui.navigation.AppScreen
import com.glidovo.remote.ui.navigation.BottomTab
import com.glidovo.remote.ui.screens.MoreScreen
import com.glidovo.remote.ui.theme.GlidovoTheme
import com.glidovo.remote.ui.theme.AppTheme
import com.glidovo.remote.ui.theme.EmphasizedEasing
import com.glidovo.remote.viewmodel.GlidovoViewModel
import com.glidovo.remote.viewmodel.ModifierState

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val viewModel: GlidovoViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            GlidovoTheme(accent = settings.accent, amoled = settings.amoledBlack) {
                GlidovoApp(
                    viewModel = viewModel,
                    onEnableBluetoothRequested = { requestEnableBluetooth() }
                )
            }
        }
    }

    private fun requestEnableBluetooth() {
        val canConnect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!canConnect) return
        try {
            startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }
}

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun GlidovoApp(
    viewModel: GlidovoViewModel = viewModel(),
    onEnableBluetoothRequested: () -> Unit
) {
    val colors = AppTheme.colors
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val btDiagnostics by viewModel.bluetoothDiagnostics.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val modifierState by viewModel.modifiers.collectAsStateWithLifecycle()
    val capsLockOn by viewModel.capsLockOn.collectAsStateWithLifecycle()
    val isDragLockActive by viewModel.isDragLockActive.collectAsStateWithLifecycle()
    val isTapDragActive by viewModel.isTapDragActive.collectAsStateWithLifecycle()
    val isAirMouseActive by viewModel.isAirMouseActive.collectAsStateWithLifecycle()
    val isAirMouseCalibrating by viewModel.isAirMouseCalibrating.collectAsStateWithLifecycle()
    val selectedConnectionMode by viewModel.selectedConnectionMode.collectAsStateWithLifecycle()
    val wifiState by viewModel.wifiState.collectAsStateWithLifecycle()
    val wifiMetrics by viewModel.wifiMetrics.collectAsStateWithLifecycle()
    val discoveredDesktops by viewModel.discoveredDesktops.collectAsStateWithLifecycle()
    val trustedWifiHosts by viewModel.trustedWifiHosts.collectAsStateWithLifecycle()
    val isScanningWifi by viewModel.isScanningWifi.collectAsStateWithLifecycle()
    val discoveryDiagnostic by viewModel.discoveryDiagnostic.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    val view = LocalView.current
    DisposableEffect(view, settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onAppForegrounded() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onAppBackgrounded() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.retryInitialization() }

    BackHandler(enabled = screen != AppScreen.REMOTE) { viewModel.navigateBack() }

    val context = LocalContext.current
    val isPhone = LocalConfiguration.current.smallestScreenWidthDp < 600
    val fullKeyboard = screen == AppScreen.KEYBOARD
    DisposableEffect(fullKeyboard, settings.landscapeFullKeyboard, isPhone) {
        val activity = context.findActivity()
        val window = activity?.window
        if (fullKeyboard && activity != null && window != null) {
            if (isPhone && settings.landscapeFullKeyboard) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (fullKeyboard && activity != null && window != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.retryInitialization()
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_CANCELED) {
            viewModel.showMessage("Visible for 5 minutes. Now add this phone from the computer's Bluetooth settings.")
        }
    }

    fun requestPermissions() {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
        permissionsLauncher.launch(permissions)
    }

    val retry: () -> Unit = {
        when (connectionState) {
            HidConnectionState.BluetoothOff -> onEnableBluetoothRequested()
            HidConnectionState.PermissionsRequired -> requestPermissions()
            else -> viewModel.retryInitialization()
        }
    }

    val touchpad: @Composable (Modifier, Boolean, Boolean) -> Unit = { modifier, compact, showButtons ->
        Column(modifier) {
            Box(Modifier.weight(1f)) {
                TouchpadView(
                    isConnected = connectionState is HidConnectionState.Connected,
                    isDragLockActive = isDragLockActive,
                    isTapDragActive = isTapDragActive,
                    tapToClick = settings.tapToClick,
                    tapToDrag = settings.tapToDrag,
                    scrollInertia = settings.scrollInertia,
                    onPointerDown = { viewModel.onPointerDown() },
                    onPointerMove = { dx, dy, t -> viewModel.onPointerMove(dx, dy, t) },
                    onScroll = { dx, dy -> viewModel.onScroll(dx, dy) },
                    onTap = { fingers, count -> viewModel.onTap(fingers, count) },
                    onTapDrag = { viewModel.setTapDrag(it) },
                    onSwipe = { viewModel.onMultiSwipe(3, it) },
                    onMultiSwipe = { f, dir -> viewModel.onMultiSwipe(f, dir) },
                    onLongPress = { viewModel.onLongPress() },
                    onPinchZoom = { viewModel.onPinchZoom(it) },
                    onGestureTimingNs = { viewModel.metrics.recordGestureRecognition(it) },
                    doubleTapWindowMs = settings.doubleTapWindowMs,
                    longPressMs = settings.longPressMs,
                    longPressRightClick = settings.longPressRightClick,
                    pinchToZoom = settings.pinchToZoom,
                    palmRejection = settings.palmRejection,
                    showDotGrid = settings.showDotGrid,
                    reducedEffects = settings.reducedEffects,
                    modifier = Modifier.fillMaxSize()
                )
                if (viewModel.isAirMouseAvailable && connectionState is HidConnectionState.Connected) {
                    IconAction(
                        Icons.Rounded.Sensors,
                        if (isAirMouseActive) "Turn off air mouse" else "Turn on air mouse",
                        { viewModel.toggleAirMouse() },
                        active = isAirMouseActive,
                        size = if (compact) 38.dp else 44.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    )
                }
            }
            if (settings.showMouseButtons && showButtons) {
                Spacer(Modifier.height(8.dp))
                MouseButtonsBar(
                    leftHandedMode = settings.leftHandedMode,
                    isDragLockActive = isDragLockActive,
                    onSlotPress = { leftSlot, pressed -> viewModel.onBarButton(leftSlot, pressed) },
                    onMiddleClick = { viewModel.onMiddleClick() },
                    onWheelScroll = { viewModel.onWheelScroll(it) },
                    onToggleDragLock = { viewModel.toggleDragLock() },
                    buttonHeight = if (compact) 46.dp else 60.dp,
                    compact = compact
                )
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        AnimatedContent(
            targetState = settings.onboardingDone,
            transitionSpec = {
                val dur = if (settings.reducedEffects) 0 else 280
                (fadeIn(tween(dur)) + scaleIn(tween(dur, easing = EmphasizedEasing), initialScale = if (settings.reducedEffects) 1f else 0.97f)) togetherWith
                    fadeOut(tween(dur / 2))
            },
            label = "onboarding"
        ) { onboarded ->
            if (!onboarded) {
                WelcomeScreen(onGetStarted = {
                    viewModel.completeOnboarding()
                    requestPermissions()
                })
            } else {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        val spec = if (settings.reducedEffects) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else if (targetState == AppScreen.KEYBOARD || initialState == AppScreen.KEYBOARD) {
                            (fadeIn(tween(200, 30)) + scaleIn(tween(260, easing = EmphasizedEasing), initialScale = 0.96f)) togetherWith
                                fadeOut(tween(110))
                        } else {
                            val forward = targetState.depth > initialState.depth
                            val dir = if (forward) 1 else -1
                            (slideInHorizontally(tween(280, easing = EmphasizedEasing)) { w -> dir * w / 4 } + fadeIn(tween(200, 30))) togetherWith
                                (slideOutHorizontally(tween(280, easing = EmphasizedEasing)) { w -> -dir * w / 10 } + fadeOut(tween(120)))
                        }
                        spec.apply { targetContentZIndex = targetState.depth.toFloat() }
                    },
                    label = "screen"
                ) { target ->
                    when (target) {
                        AppScreen.REMOTE -> RemoteScreen(
                            viewModel = viewModel,
                            connectionState = connectionState,
                            modifierState = modifierState,
                            capsLockOn = capsLockOn,
                            settings = settings,
                            isAirMouseActive = isAirMouseActive,
                            isAirMouseCalibrating = isAirMouseCalibrating,
                            onRetry = retry,
                            onEnableBluetooth = onEnableBluetoothRequested,
                            onRequestPermissions = { requestPermissions() },
                            onTypeClipboard = { viewModel.typeClipboard(clipboard.getText()?.text) },
                            touchpad = touchpad
                        )
                        AppScreen.DEVICES -> DevicesScreen(
                            pairedDevices = pairedDevices,
                            connectionState = connectionState,
                            hostOs = settings.hostOs,
                            lastDeviceAddress = settings.lastConnectedDeviceAddress,
                            onSelectDevice = { viewModel.connectDevice(it) },
                            onDisconnect = { viewModel.disconnect() },
                            onRefresh = { viewModel.refreshDevices() },
                            onMakeDiscoverable = {
                                try {
                                    discoverableLauncher.launch(viewModel.discoverableIntent())
                                } catch (_: Exception) {
                                    viewModel.showMessage("Couldn't make the phone discoverable. Use Bluetooth settings instead.")
                                }
                            },
                            onOpenHelp = { viewModel.navigate(AppScreen.HELP) },
                            onBack = { viewModel.navigateBack() }
                        )
                        AppScreen.WIFI -> WifiConnectionScreen(
                            selectedMode = selectedConnectionMode,
                            wifiState = wifiState,
                            wifiMetrics = wifiMetrics,
                            discovered = discoveredDesktops,
                            trustedHosts = trustedWifiHosts,
                            isScanning = isScanningWifi,
                            diagnosticMessage = discoveryDiagnostic,
                            onSelectMode = { viewModel.selectConnectionMode(it) },
                            onRefresh = { viewModel.startWifiDiscovery() },
                            onOpenBluetoothDevices = { viewModel.navigate(AppScreen.DEVICES) },
                            onQrScanned = { viewModel.connectWifiWithQr(it) },
                            onConnectPin = { h, p, pin, label -> viewModel.connectWifiWithPin(h, p, pin, label) },
                            onConnectTrusted = { viewModel.connectTrustedWifi(it) },
                            onDisconnectWifi = { viewModel.disconnectWifi() },
                            onRevokeTrusted = { viewModel.revokeTrustedWifi(it) },
                            onMessage = { viewModel.showMessage(it) },
                            onBack = { viewModel.navigateBack() }
                        )
                        AppScreen.SYSTEM_CONTROLS -> SystemControlsScreen(
                            onAction = { viewModel.sendSystemAction(it) },
                            onBack = { viewModel.navigateBack() }
                        )
                        AppScreen.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onUpdate = { viewModel.updateSettings(it) },
                            onReset = { viewModel.resetSettings() },
                            onOpenHelp = { viewModel.navigate(AppScreen.HELP) },
                            onBack = { viewModel.navigateBack() },
                            onSelectProfile = { viewModel.selectPerformanceProfile(it) },
                            onOpenGestures = { viewModel.navigate(AppScreen.GESTURES) },
                            onOpenShortcuts = { viewModel.navigate(AppScreen.SHORTCUTS) },
                            onOpenDiagnostics = { viewModel.navigate(AppScreen.DIAGNOSTICS) },
                            onOpenAbout = { viewModel.navigate(AppScreen.ABOUT) },
                            onShowMessage = { viewModel.showMessage(it) }
                        )
                        AppScreen.KEYBOARD -> FullKeyboardScreen(
                            connectionState = connectionState,
                            modifierState = modifierState,
                            capsLockOn = capsLockOn,
                            hostOs = settings.hostOs,
                            showTouchpad = settings.fullKeyboardTouchpad,
                            onToggleTouchpad = { viewModel.updateSettings { it.copy(fullKeyboardTouchpad = !it.fullKeyboardTouchpad) } },
                            onToggleModifier = { viewModel.toggleModifier(it) },
                            onLockModifier = { viewModel.lockModifier(it) },
                            onSendKey = { mod, key -> viewModel.sendKey(mod, key) },
                            onClose = { viewModel.navigateBack() },
                            touchpad = { modifier -> touchpad(modifier, true, true) }
                        )
                        AppScreen.DIAGNOSTICS -> DiagnosticsScreen(
                            bluetoothDiagnostics = btDiagnostics,
                            onSample = { viewModel.performanceSnapshot() },
                            onReset = { viewModel.resetPerformanceMetrics() },
                            onBack = { viewModel.navigateBack() }
                        )
                        AppScreen.GESTURES -> GestureConfigScreen(
                            settings = settings,
                            onUpdate = { viewModel.updateSettings(it) },
                            onBack = { viewModel.navigateBack() }
                        )
                        AppScreen.SHORTCUTS -> ShortcutEditorScreen(
                            hostOs = settings.hostOs,
                            customShortcuts = settings.customShortcuts,
                            onTriggerAction = { viewModel.performShortcut(it) },
                            onTriggerCustom = { viewModel.sendKey(it.modifiers.toByte(), it.keyCode) },
                            onSaveCustom = { viewModel.saveCustomShortcut(it) },
                            onDeleteCustom = { viewModel.deleteCustomShortcut(it) },
                            onBack = { viewModel.navigateBack() }
                        )
                        AppScreen.HELP -> HelpScreen(onBack = { viewModel.navigateBack() })
                        AppScreen.ABOUT -> AboutGlidovoScreen(
                            onOpenPrivacyPolicy = { viewModel.navigate(AppScreen.PRIVACY_POLICY) },
                            onOpenLegal = { viewModel.navigate(AppScreen.LEGAL) },
                            onBack = { viewModel.navigateBack() }
                        )
                        AppScreen.PRIVACY_POLICY -> PrivacyPolicyScreen(onBack = { viewModel.navigateBack() })
                        AppScreen.LEGAL -> LegalInformationScreen(onBack = { viewModel.navigateBack() })
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 84.dp, start = 12.dp, end = 12.dp)
                .widthIn(max = 560.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = colors.surfaceHigher,
                contentColor = colors.text,
                actionColor = colors.accent,
                shape = RoundedCornerShape(18.dp)
            )
        }

        val pendingUpdate = availableUpdate
        if (settings.onboardingDone && pendingUpdate != null) {
            UpdateAvailableDialog(
                release = pendingUpdate,
                currentVersion = BuildConfig.VERSION_NAME,
                onDownload = {
                    viewModel.dismissUpdatePopup(skipVersion = false)
                    AppInfo.openExternalUri(context, pendingUpdate.downloadUrl)
                },
                onLater = { viewModel.dismissUpdatePopup(skipVersion = false) },
                onSkip = { viewModel.dismissUpdatePopup(skipVersion = true) }
            )
        }
    }
}

@Composable
private fun RemoteScreen(
    viewModel: GlidovoViewModel,
    connectionState: HidConnectionState,
    modifierState: ModifierState,
    capsLockOn: Boolean,
    settings: UserSettings,
    isAirMouseActive: Boolean,
    isAirMouseCalibrating: Boolean,
    onRetry: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onRequestPermissions: () -> Unit,
    onTypeClipboard: () -> Unit,
    touchpad: @Composable (Modifier, Boolean, Boolean) -> Unit
) {
    var activeTab by rememberSaveable { mutableStateOf(BottomTab.MOUSE) }
    val isWarningState = connectionState is HidConnectionState.BluetoothOff ||
        connectionState is HidConnectionState.PermissionsRequired ||
        connectionState is HidConnectionState.NotSupported ||
        connectionState is HidConnectionState.Error

    fun cycleProfile() {
        val entries = PerformanceProfile.entries
        val next = entries[(settings.performanceProfile.ordinal + 1) % entries.size]
        viewModel.selectPerformanceProfile(next)
        viewModel.showMessage("Profile: ${next.label} (${next.motionIntervalMs} ms pacing)")
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val shortScreen = maxHeight < 520.dp
        val keyHeight = if (maxHeight < 700.dp) 40.dp else 46.dp

        Column(Modifier.fillMaxSize()) {
            ConnectionStatusBar(
                connectionState = connectionState,
                isKeyboardOpen = activeTab == BottomTab.KEYBOARD,
                onToggleKeyboard = {
                    activeTab = if (activeTab == BottomTab.KEYBOARD) BottomTab.MOUSE else BottomTab.KEYBOARD
                },
                onOpenSettings = { viewModel.navigate(AppScreen.SETTINGS) },
                onOpenDevicePicker = { viewModel.navigate(AppScreen.DEVICES) },
                onOpenMedia = { activeTab = BottomTab.MEDIA },
                onRetry = onRetry,
                compact = shortScreen,
                activeProfile = settings.performanceProfile,
                onCycleProfile = { cycleProfile() },
                showLegacyShortcuts = false
            )

            AnimatedVisibility(
                visible = isWarningState,
                enter = fadeIn(tween(200)) + expandVertically(spring(stiffness = 500f)),
                exit = fadeOut(tween(120)) + shrinkVertically(spring(stiffness = 600f))
            ) {
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CompatibilityWarningCard(
                        state = connectionState,
                        onRequestEnableBluetooth = onEnableBluetooth,
                        onRequestPermissions = onRequestPermissions,
                        onRetry = { viewModel.retryInitialization() },
                        modifier = Modifier.widthIn(max = 640.dp)
                    )
                }
            }

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (activeTab) {
                    BottomTab.MOUSE -> Box(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        touchpad(Modifier.fillMaxSize().widthIn(max = 900.dp), shortScreen, true)
                    }

                    BottomTab.KEYBOARD -> Column(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!shortScreen) {
                            touchpad(Modifier.weight(1f).widthIn(max = 900.dp), true, false)
                            Spacer(Modifier.height(8.dp))
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        RemoteKeyboardSheet(
                            modifierState = modifierState,
                            capsLockOn = capsLockOn,
                            hostOs = settings.hostOs,
                            onToggleModifier = { viewModel.toggleModifier(it) },
                            onLockModifier = { viewModel.lockModifier(it) },
                            onClearModifiers = { viewModel.clearModifiers() },
                            onSendKey = { mod, key -> viewModel.sendKey(mod, key) },
                            onSendConsumerKey = { viewModel.sendConsumerKey(it) },
                            onShortcut = { viewModel.performShortcut(it) },
                            onSendText = { text, done -> viewModel.sendText(text, done) },
                            onStreamText = { old, new -> viewModel.streamTextChange(old, new) },
                            onTypeClipboard = onTypeClipboard,
                            onExpand = { viewModel.navigate(AppScreen.KEYBOARD) },
                            onClose = { activeTab = BottomTab.MOUSE },
                            modifier = Modifier.widthIn(max = 900.dp).fillMaxWidth(),
                            keyHeight = keyHeight,
                            snippets = settings.snippets,
                            onTypeSnippet = { viewModel.typeSnippet(it) },
                            onSaveSnippet = { viewModel.saveSnippet(it) },
                            onDeleteSnippet = { viewModel.deleteSnippet(it) },
                            customShortcuts = settings.customShortcuts,
                            onTriggerCustomShortcut = { viewModel.sendKey(it.modifiers.toByte(), it.keyCode) },
                            onCancelTyping = { viewModel.cancelTyping() }
                        )
                    }

                    BottomTab.AIR_MOUSE -> AirMouseScreen(
                        isAvailable = viewModel.isAirMouseAvailable,
                        isConnected = connectionState is HidConnectionState.Connected,
                        isActive = isAirMouseActive,
                        isCalibrating = isAirMouseCalibrating,
                        settings = settings,
                        onToggleActive = { viewModel.toggleAirMouse() },
                        onSetActive = { viewModel.setAirMouseActive(it) },
                        onRecenter = { viewModel.recenterAirMouse() },
                        onCalibrate = { viewModel.calibrateAirMouse() },
                        onClick = { fingers -> viewModel.onTap(fingers, 1) },
                        onShortcut = { viewModel.performShortcut(it) },
                        onUpdateSettings = { viewModel.updateSettings(it) }
                    )

                    BottomTab.MEDIA -> MediaRemoteScreen(
                        connectionState = connectionState,
                        hostOs = settings.hostOs,
                        onSendKey = { mod, key -> viewModel.sendKey(mod, key) },
                        onSendConsumerKey = { viewModel.sendConsumerKey(it) },
                        onShortcut = { viewModel.performShortcut(it) },
                        onBack = { activeTab = BottomTab.MOUSE },
                        showBack = false,
                        isAirMouseAvailable = viewModel.isAirMouseAvailable,
                        isAirMouseActive = isAirMouseActive,
                        onToggleAirMouse = { viewModel.toggleAirMouse() }
                    )

                    BottomTab.MORE -> MoreScreen(
                        onNavigate = { viewModel.navigate(it) }
                    )
                }
            }

            GlidovoBottomBar(
                activeTab = activeTab,
                onSelect = { activeTab = it },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun GlidovoBottomBar(
    activeTab: BottomTab,
    onSelect: (BottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surface)
            .border(1.dp, colors.outline, RoundedCornerShape(24.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag("bottom_nav_bar"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val icon: ImageVector = when (tab) {
                BottomTab.MOUSE -> Icons.Rounded.Mouse
                BottomTab.KEYBOARD -> Icons.Rounded.Keyboard
                BottomTab.AIR_MOUSE -> Icons.Rounded.Sensors
                BottomTab.MEDIA -> Icons.Rounded.SettingsRemote
                BottomTab.MORE -> Icons.Rounded.MoreHoriz
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) colors.accentSoft else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelect(tab) }
                    .padding(vertical = 6.dp)
                    .testTag("nav_${tab.name.lowercase()}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tab.label,
                    tint = if (selected) colors.accent else colors.textSecondary,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) colors.accent else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
