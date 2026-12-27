package com.glidovo.remote.features.shortcuts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.glidovo.remote.core.hid.HidKeyCodes
import com.glidovo.remote.core.settings.CustomShortcut
import com.glidovo.remote.core.settings.HostOs
import com.glidovo.remote.core.settings.ShortcutAction
import com.glidovo.remote.core.settings.describe
import com.glidovo.remote.core.settings.describeCombo
import com.glidovo.remote.core.settings.superKeyLabel
import com.glidovo.remote.ui.components.AppCard
import com.glidovo.remote.ui.components.IconAction
import com.glidovo.remote.ui.components.PrimaryButton
import com.glidovo.remote.ui.components.ScreenHeader
import com.glidovo.remote.ui.components.SectionTitle
import com.glidovo.remote.ui.components.bounceClick
import com.glidovo.remote.ui.theme.AppTheme
import java.util.UUID

private val QUICK_ACTIONS = listOf(
    ShortcutAction.MINIMIZE_ALL,
    ShortcutAction.SHOW_DESKTOP,
    ShortcutAction.TASK_MANAGER,
    ShortcutAction.SCREENSHOT,
    ShortcutAction.SWITCH_APP,
    ShortcutAction.FILE_EXPLORER,
    ShortcutAction.LOCK_SCREEN,
    ShortcutAction.TASK_VIEW
)

private val AVAILABLE_KEYS: List<Pair<String, Byte>> = listOf(
    "A" to HidKeyCodes.KEY_A, "B" to HidKeyCodes.KEY_B, "C" to HidKeyCodes.KEY_C,
    "D" to HidKeyCodes.KEY_D, "E" to HidKeyCodes.KEY_E, "F" to HidKeyCodes.KEY_F,
    "G" to HidKeyCodes.KEY_G, "L" to HidKeyCodes.KEY_L, "M" to HidKeyCodes.KEY_M,
    "N" to HidKeyCodes.KEY_N, "P" to HidKeyCodes.KEY_P, "R" to HidKeyCodes.KEY_R,
    "S" to HidKeyCodes.KEY_S, "T" to HidKeyCodes.KEY_T, "V" to HidKeyCodes.KEY_V,
    "W" to HidKeyCodes.KEY_W, "X" to HidKeyCodes.KEY_X, "Z" to HidKeyCodes.KEY_Z,
    "Tab" to HidKeyCodes.KEY_TAB, "Esc" to HidKeyCodes.KEY_ESCAPE, "Del" to HidKeyCodes.KEY_DELETE,
    "PrtSc" to HidKeyCodes.KEY_SYSRQ, "F4" to HidKeyCodes.KEY_F4, "F5" to HidKeyCodes.KEY_F5,
    "F11" to HidKeyCodes.KEY_F11, "F12" to HidKeyCodes.KEY_F12
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShortcutEditorScreen(
    hostOs: HostOs,
    customShortcuts: List<CustomShortcut>,
    onTriggerAction: (ShortcutAction) -> Unit,
    onTriggerCustom: (CustomShortcut) -> Unit,
    onSaveCustom: (CustomShortcut) -> Unit,
    onDeleteCustom: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = AppTheme.colors
    var label by remember { mutableStateOf("") }
    var mods by remember { mutableIntStateOf(HidKeyCodes.MOD_LEFT_CTRL.toInt()) }
    var selectedKeyIdx by remember { mutableIntStateOf(0) }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("shortcut_editor_screen")
    ) {
        ScreenHeader(
            title = "Shortcuts",
            subtitle = "Explicit tap-to-send · ${hostOs.label}",
            onBack = onBack
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column {
                    SectionTitle("Quick System Actions")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QUICK_ACTIONS.forEach { action ->
                            Column(
                                Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surface)
                                    .border(1.dp, colors.outline, RoundedCornerShape(16.dp))
                                    .bounceClick { onTriggerAction(action) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(action.label, style = MaterialTheme.typography.titleSmall, color = colors.text)
                                Text(hostOs.describe(action), style = MaterialTheme.typography.bodySmall, color = colors.accent)
                            }
                        }
                    }
                }

                Column {
                    SectionTitle("Custom Shortcuts (${customShortcuts.size})")
                    if (customShortcuts.isEmpty()) {
                        AppCard(Modifier.fillMaxWidth()) {
                            Text(
                                "No custom shortcuts yet. Create one below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            customShortcuts.forEach { sc ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(colors.surface)
                                        .border(1.dp, colors.outline, RoundedCornerShape(18.dp))
                                        .bounceClick(pressedScale = 0.98f) { onTriggerCustom(sc) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(sc.label, style = MaterialTheme.typography.titleSmall, color = colors.text)
                                        Text(describeCombo(sc.modifiers, sc.keyCode, hostOs), style = MaterialTheme.typography.bodySmall, color = colors.accent)
                                    }
                                    IconAction(Icons.Rounded.Delete, "Delete shortcut", { onDeleteCustom(sc.id) }, size = 36.dp, tint = colors.danger)
                                }
                            }
                        }
                    }
                }

                Column {
                    SectionTitle("Create Custom Shortcut")
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            placeholder = { Text("Shortcut name (e.g. Terminal)", color = colors.textMuted) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.surfaceHigh,
                                unfocusedContainerColor = colors.surfaceHigh,
                                focusedBorderColor = colors.accent,
                                unfocusedBorderColor = colors.outline,
                                focusedTextColor = colors.text,
                                unfocusedTextColor = colors.text,
                                cursorColor = colors.accent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Modifiers", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModToggleChip("Ctrl", HidKeyCodes.MOD_LEFT_CTRL.toInt(), mods) { mods = it }
                            ModToggleChip("Alt", HidKeyCodes.MOD_LEFT_ALT.toInt(), mods) { mods = it }
                            ModToggleChip("Shift", HidKeyCodes.MOD_LEFT_SHIFT.toInt(), mods) { mods = it }
                            ModToggleChip(hostOs.superKeyLabel, HidKeyCodes.MOD_LEFT_GUI.toInt(), mods) { mods = it }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Key", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AVAILABLE_KEYS.forEachIndexed { idx, (name, _) ->
                                val selected = idx == selectedKeyIdx
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) colors.accent else colors.surfaceHigh)
                                        .border(1.dp, if (selected) colors.accent else colors.outline, RoundedCornerShape(12.dp))
                                        .bounceClick { selectedKeyIdx = idx }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(name, style = MaterialTheme.typography.labelMedium, color = if (selected) colors.onAccent else colors.text)
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        val chosenKey = AVAILABLE_KEYS[selectedKeyIdx].second
                        PrimaryButton(
                            text = "Save (${describeCombo(mods, chosenKey, hostOs)})",
                            icon = Icons.Rounded.Add,
                            enabled = label.isNotBlank(),
                            onClick = {
                                onSaveCustom(
                                    CustomShortcut(
                                        id = UUID.randomUUID().toString(),
                                        label = label.trim(),
                                        modifiers = mods,
                                        keyCode = chosenKey
                                    )
                                )
                                label = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ModToggleChip(label: String, bit: Int, currentMask: Int, onChange: (Int) -> Unit) {
    val colors = AppTheme.colors
    val active = (currentMask and bit) != 0
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) colors.accentSoft else colors.surfaceHigh)
            .border(1.dp, if (active) colors.accent else colors.outline, RoundedCornerShape(50))
            .bounceClick {
                onChange(if (active) currentMask and bit.inv() else currentMask or bit)
            }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) colors.accent else colors.textSecondary)
    }
}
