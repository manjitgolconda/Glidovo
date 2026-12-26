package com.manjit.airlink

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
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.manjit.airlink.core.bluetooth.HidConnectionState
import com.manjit.airlink.core.settings.UserSettings
import com.manjit.airlink.features.devices.CompatibilityWarningCard
import com.manjit.airlink.features.devices.ConnectionStatusBar
import com.manjit.airlink.features.devices.DevicesScreen
import com.manjit.airlink.features.devices.HelpScreen
import com.manjit.airlink.features.keyboard.FullKeyboardScreen
import com.manjit.airlink.features.keyboard.RemoteKeyboardSheet
import com.manjit.airlink.features.media.MediaRemoteScreen
import com.manjit.airlink.features.settings.SettingsScreen
import com.manjit.airlink.features.touchpad.MouseButtonsBar
import com.manjit.airlink.features.touchpad.TouchpadView
import com.manjit.airlink.ui.components.IconAction
import com.manjit.airlink.ui.components.WelcomeScreen
import com.manjit.airlink.ui.navigation.AppScreen
import com.manjit.airlink.ui.theme.AirLinkTheme
import com.manjit.airlink.ui.theme.AppTheme
import com.manjit.airlink.ui.theme.EmphasizedEasing
import com.manjit.airlink.viewmodel.AirLinkViewModel
import com.manjit.airlink.viewmodel.ModifierState

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val viewModel: AirLinkViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            AirLinkTheme(accent = settings.accent, amoled = settings.amoledBlack) {
                AirLinkApp(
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
fun AirLinkApp(
    viewModel: AirLinkViewModel = viewModel(),
    onEnableBluetoothRequested: () -> Unit
) {
    val colors = AppTheme.colors
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val modifierState by viewModel.modifiers.collectAsStateWithLifecycle()
    val capsLockOn by viewModel.capsLockOn.collectAsStateWithLifecycle()
    val isDragLockActive by viewModel.isDragLockActive.collectAsStateWithLifecycle()
    val isTapDragActive by viewModel.isTapDragActive.collectAsStateWithLifecycle()
    val isAirMouseActive by viewModel.isAirMouseActive.collectAsStateWithLifecycle()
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
                val dur = if (settings.reducedEffects) 0 else 320
                (fadeIn(tween(dur, delayMillis = if (settings.reducedEffects) 0 else 60)) + scaleIn(tween(dur, easing = EmphasizedEasing), initialScale = if (settings.reducedEffects) 1f else 0.96f)) togetherWith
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
                            (fadeIn(tween(220, delayMillis = 40)) + scaleIn(tween(300, easing = EmphasizedEasing), initialScale = 0.95f)) togetherWith
                                fadeOut(tween(120))
                        } else {
                            val forward = targetState.depth > initialState.depth
                            val dir = if (forward) 1 else -1
                            (slideInHorizontally(tween(320, easing = EmphasizedEasing)) { w -> dir * w / 4 } + fadeIn(tween(220, delayMillis = 40))) togetherWith
                                (slideOutHorizontally(tween(320, easing = EmphasizedEasing)) { w -> -dir * w / 10 } + fadeOut(tween(140)))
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
                        AppScreen.SETTINGS -> SettingsScreen(
                            settings = settings,
                            onUpdate = { viewModel.updateSettings(it) },
                            onReset = { viewModel.resetSettings() },
                            onOpenHelp = { viewModel.navigate(AppScreen.HELP) },
                            onBack = { viewModel.navigateBack() }
                        )
                        AppScreen.MEDIA -> MediaRemoteScreen(
                            connectionState = connectionState,
                            hostOs = settings.hostOs,
                            onSendKey = { mod, key -> viewModel.sendKey(mod, key) },
                            onSendConsumerKey = { viewModel.sendConsumerKey(it) },
                            onShortcut = { viewModel.performShortcut(it) },
                            onBack = { viewModel.navigateBack() }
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
                        AppScreen.DIAGNOSTICS, AppScreen.HELP -> HelpScreen(onBack = { viewModel.navigateBack() })
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(12.dp)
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
    }
}

@Composable
private fun RemoteScreen(
    viewModel: AirLinkViewModel,
    connectionState: HidConnectionState,
    modifierState: ModifierState,
    capsLockOn: Boolean,
    settings: UserSettings,
    onRetry: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onRequestPermissions: () -> Unit,
    onTypeClipboard: () -> Unit,
    touchpad: @Composable (Modifier, Boolean, Boolean) -> Unit
) {
    val isKeyboardOpen by viewModel.isKeyboardOpen.collectAsStateWithLifecycle()
    val isWarningState = connectionState is HidConnectionState.BluetoothOff ||
        connectionState is HidConnectionState.PermissionsRequired ||
        connectionState is HidConnectionState.NotSupported ||
        connectionState is HidConnectionState.Error

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val landscape = maxWidth > maxHeight && maxWidth >= 560.dp
        val shortScreen = maxHeight < 480.dp
        val screenHeight = maxHeight
        val screenWidth = maxWidth

        val keyboard: @Composable (Modifier, Dp) -> Unit = { modifier, keyHeight ->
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
                onClose = { viewModel.setKeyboardOpen(false) },
                modifier = modifier,
                keyHeight = keyHeight,
                snippets = settings.snippets,
                onTypeSnippet = { viewModel.typeSnippet(it) },
                onSaveSnippet = { viewModel.saveSnippet(it) },
                onDeleteSnippet = { viewModel.deleteSnippet(it) }
            )
        }

        Column(Modifier.fillMaxSize()) {
            ConnectionStatusBar(
                connectionState = connectionState,
                isKeyboardOpen = isKeyboardOpen,
                onToggleKeyboard = { viewModel.toggleKeyboard() },
                onOpenSettings = { viewModel.navigate(AppScreen.SETTINGS) },
                onOpenDevicePicker = { viewModel.navigate(AppScreen.DEVICES) },
                onOpenMedia = { viewModel.navigate(AppScreen.MEDIA) },
                onRetry = onRetry,
                compact = shortScreen
            )

            AnimatedVisibility(
                visible = isWarningState,
                enter = fadeIn(tween(220)) + expandVertically(spring(stiffness = 500f)),
                exit = fadeOut(tween(140)) + shrinkVertically(spring(stiffness = 600f))
            ) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                    CompatibilityWarningCard(
                        state = connectionState,
                        onRequestEnableBluetooth = onEnableBluetooth,
                        onRequestPermissions = onRequestPermissions,
                        onRetry = { viewModel.retryInitialization() },
                        modifier = Modifier.widthIn(max = 640.dp)
                    )
                }
            }

            if (landscape) {
                val keyHeight = ((screenHeight - 76.dp - 136.dp) / 5).coerceIn(30.dp, 46.dp)
                Row(
                    Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                ) {
                    touchpad(Modifier.weight(1f).fillMaxHeight(), shortScreen, true)
                    AnimatedVisibility(
                        visible = isKeyboardOpen,
                        enter = fadeIn(tween(200, 40)) + expandHorizontally(tween(300, easing = EmphasizedEasing)),
                        exit = fadeOut(tween(120)) + shrinkHorizontally(tween(260, easing = EmphasizedEasing))
                    ) {
                        Row(Modifier.fillMaxHeight()) {
                            Spacer(Modifier.width(12.dp))
                            keyboard(
                                Modifier.width(min(screenWidth * 0.56f, 640.dp)).fillMaxHeight(),
                                keyHeight
                            )
                        }
                    }
                }
            } else {
                val keyHeight = if (screenHeight < 700.dp) 40.dp else 46.dp
                val buttonsFit = !isKeyboardOpen || screenHeight >= 640.dp
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    touchpad(Modifier.weight(1f).widthIn(max = 900.dp), false, buttonsFit)
                    AnimatedVisibility(
                        visible = isKeyboardOpen,
                        enter = fadeIn(tween(200, 40)) + expandVertically(tween(300, easing = EmphasizedEasing), expandFrom = Alignment.Top),
                        exit = fadeOut(tween(120)) + shrinkVertically(tween(240, easing = EmphasizedEasing), shrinkTowards = Alignment.Top)
                    ) {
                        Column(Modifier.widthIn(max = 900.dp)) {
                            Spacer(Modifier.height(8.dp))
                            keyboard(Modifier.fillMaxWidth(), keyHeight)
                        }
                    }
                }
            }
        }
    }
}
