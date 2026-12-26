package com.manjit.airlink.features.airmouse

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.manjit.airlink.core.sensors.AirMouseActivationMode
import com.manjit.airlink.core.sensors.GyroFilterMode
import com.manjit.airlink.core.settings.ShortcutAction
import com.manjit.airlink.core.settings.UserSettings
import com.manjit.airlink.ui.components.AppCard
import com.manjit.airlink.ui.components.IconBadge
import com.manjit.airlink.ui.components.PrimaryButton
import com.manjit.airlink.ui.components.SectionTitle
import com.manjit.airlink.ui.components.SegmentedControl
import com.manjit.airlink.ui.components.SettingSliderRow
import com.manjit.airlink.ui.components.bounceClick
import com.manjit.airlink.ui.theme.AppTheme
import java.util.Locale

@Composable
fun AirMouseScreen(
    isAvailable: Boolean,
    isConnected: Boolean,
    isActive: Boolean,
    isCalibrating: Boolean,
    settings: UserSettings,
    onToggleActive: () -> Unit,
    onSetActive: (Boolean) -> Unit,
    onRecenter: () -> Unit,
    onCalibrate: () -> Unit,
    onClick: (fingers: Int) -> Unit,
    onShortcut: (ShortcutAction) -> Unit,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val mode = settings.airMouseActivationMode
    val curSetActive by rememberUpdatedState(onSetActive)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("air_mouse_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isAvailable) {
                AppCard(Modifier.fillMaxWidth(), borderColor = colors.warning.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Warning, colors.warning)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Gyroscope unavailable", style = MaterialTheme.typography.titleSmall, color = colors.text)
                            Text(
                                "This device does not expose a hardware gyroscope for air mouse tracking.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Activation mode selector
            SegmentedControl(
                options = listOf("Toggle", "Hold", "Laser"),
                selectedIndex = mode.ordinal,
                onSelect = { idx ->
                    val next = AirMouseActivationMode.entries[idx]
                    onUpdateSettings { it.copy(airMouseActivationMode = next) }
                    if (isActive && next == AirMouseActivationMode.HOLD) onSetActive(false)
                },
                height = 38.dp
            )

            // Main Air Mouse control pad
            val ringColor by animateColorAsState(
                targetValue = when {
                    isActive -> colors.accent
                    isConnected -> colors.success.copy(alpha = 0.45f)
                    else -> colors.outlineStrong
                },
                animationSpec = tween(if (settings.reducedEffects) 0 else 200),
                label = "air_ring"
            )
            val padModifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(colors.surface)
                .border(1.5.dp, ringColor, RoundedCornerShape(28.dp))
                .let { base ->
                    if (mode == AirMouseActivationMode.HOLD && isAvailable && isConnected) {
                        base.pointerInput(mode, isConnected) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false).consume()
                                curSetActive(true)
                                try {
                                    waitForUpOrCancellation()?.consume()
                                } finally {
                                    curSetActive(false)
                                }
                            }
                        }
                    } else {
                        base.bounceClick(enabled = isAvailable, pressedScale = 0.98f) { onToggleActive() }
                    }
                }

            Box(modifier = padModifier, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
                    Box(
                        Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(if (isActive) colors.accent.copy(alpha = 0.18f) else colors.surfaceHigh)
                            .border(2.dp, ringColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Sensors,
                            contentDescription = null,
                            tint = if (isActive) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        when {
                            !isConnected -> "Connect to a host first"
                            isActive -> "AIR MOUSE ACTIVE"
                            mode == AirMouseActivationMode.HOLD -> "Hold here to aim"
                            mode == AirMouseActivationMode.PRESENTATION -> "Tap for presentation pointer"
                            else -> "Tap to activate air mouse"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isActive) colors.accent else colors.text
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Point the top edge toward the screen · Works in portrait & landscape",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Mouse click buttons for pointing
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = "Left Click",
                    onClick = { onClick(1) },
                    tonal = true,
                    modifier = Modifier.weight(1.2f)
                )
                PrimaryButton(
                    text = "Mid",
                    onClick = { onClick(3) },
                    tonal = true,
                    modifier = Modifier.weight(0.7f)
                )
                PrimaryButton(
                    text = "Right Click",
                    onClick = { onClick(2) },
                    tonal = true,
                    modifier = Modifier.weight(1.2f)
                )
            }

            if (mode == AirMouseActivationMode.PRESENTATION) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = "Prev Slide",
                        icon = Icons.Rounded.ChevronLeft,
                        tonal = true,
                        onClick = { onShortcut(ShortcutAction.SLIDE_PREV) },
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryButton(
                        text = "Next Slide",
                        icon = Icons.Rounded.ChevronRight,
                        onClick = { onShortcut(ShortcutAction.SLIDE_NEXT) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Recenter & Calibrate
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = "Recenter",
                    icon = Icons.Rounded.CenterFocusStrong,
                    tonal = true,
                    onClick = onRecenter,
                    modifier = Modifier.weight(1f)
                )
                PrimaryButton(
                    text = if (isCalibrating) "Calibrating…" else "Calibrate",
                    icon = Icons.Rounded.Tune,
                    tonal = !isCalibrating,
                    onClick = onCalibrate,
                    enabled = isAvailable && !isCalibrating,
                    modifier = Modifier.weight(1f)
                )
            }

            // Tuning Card
            Column {
                SectionTitle("Gyroscope Tuning")
                AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(Icons.Rounded.FilterList, colors.accent, size = 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Tremor filter", style = MaterialTheme.typography.titleSmall, color = colors.text)
                            Text("One Euro adapts speed; EMA saves battery", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                        }
                    }
                    SegmentedControl(
                        options = GyroFilterMode.entries.map { it.label },
                        selectedIndex = settings.gyroFilterMode.ordinal,
                        onSelect = { idx ->
                            onUpdateSettings { it.copy(gyroFilterMode = GyroFilterMode.entries[idx]) }
                        },
                        height = 36.dp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )

                    var speed by remember(settings.airMouseSensitivity) { mutableFloatStateOf(settings.airMouseSensitivity) }
                    SettingSliderRow(
                        icon = Icons.Rounded.Speed,
                        title = "Air mouse speed",
                        valueLabel = String.format(Locale.US, "%.1f×", speed),
                        value = speed,
                        valueRange = 0.3f..3.0f,
                        steps = 26,
                        onValueChange = { speed = it },
                        onValueChangeFinished = { onUpdateSettings { it.copy(airMouseSensitivity = speed) } }
                    )

                    var dz by remember(settings.gyroDeadZoneRadS) { mutableFloatStateOf(settings.gyroDeadZoneRadS) }
                    SettingSliderRow(
                        icon = Icons.Rounded.Tune,
                        title = "Dead zone",
                        valueLabel = String.format(Locale.US, "%.3f rad/s", dz),
                        value = dz,
                        valueRange = 0.0f..0.12f,
                        steps = 23,
                        onValueChange = { dz = it },
                        onValueChangeFinished = { onUpdateSettings { it.copy(gyroDeadZoneRadS = dz) } }
                    )
                }
            }
        }
    }
}
