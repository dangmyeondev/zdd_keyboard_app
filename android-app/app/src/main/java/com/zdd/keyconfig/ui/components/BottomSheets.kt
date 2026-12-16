package com.zdd.keyconfig.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.zdd.keyconfig.protocol.KeyboardConfig
import com.zdd.keyconfig.protocol.LayoutPreset
import com.zdd.keyconfig.protocol.SavedPreset

@Composable
fun PresetBottomSheet(
    presets: List<SavedPreset>,
    onDismiss: () -> Unit,
    onApplyPreset: (SavedPreset) -> Unit,
    onSaveCurrentPreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit
) {
    var presetName by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "단축키 프리셋",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "자주 사용하는 설정을 저장하거나 즉시 불러와 적용할 수 있습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    placeholder = { Text("현재 설정을 새 프리셋으로 저장...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                )
                FilledTonalButton(
                    onClick = {
                        onSaveCurrentPreset(presetName)
                        presetName = ""
                    },
                    enabled = presetName.isNotBlank(),
                    shape = CircleShape
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("저장")
                }
            }

            HorizontalDivider()

            presets.forEach { preset ->
                Surface(
                    onClick = {
                        onApplyPreset(preset)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!preset.isBuiltIn) {
                            IconButton(onClick = { onDeletePreset(preset.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "프리셋 삭제",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveTestBottomSheet(
    testLog: List<String>,
    onAppendLog: (String) -> Unit,
    onClearLog: () -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "실시간 키 입력 테스트",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (testLog.isNotEmpty()) {
                    TextButton(onClick = onClearLog) {
                        Text("기록 지우기")
                    }
                }
            }
            Text(
                text = "아래 입력창이 포커스된 상태에서 물리 버튼을 누르면 HID 키보드/매크로 입력을 즉시 확인할 수 있습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = inputText,
                onValueChange = { next ->
                    if (next.length > inputText.length) {
                        val added = next.substring(inputText.length)
                        onAppendLog("텍스트 입력: \"$added\"")
                    }
                    inputText = next
                },
                label = { Text("테스트 입력 영역") },
                placeholder = { Text("여기를 누른 뒤 키보드 버튼을 눌러보세요") },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown) {
                            val mods = buildList {
                                if (keyEvent.nativeKeyEvent.isCtrlPressed) add("Ctrl")
                                if (keyEvent.nativeKeyEvent.isShiftPressed) add("Shift")
                                if (keyEvent.nativeKeyEvent.isAltPressed) add("Alt")
                                if (keyEvent.nativeKeyEvent.isMetaPressed) add("Win")
                            }
                            val modStr = if (mods.isEmpty()) "" else mods.joinToString("+") + "+"
                            onAppendLog("KeyDown: $modStr${keyEvent.key} (scan=${keyEvent.nativeKeyEvent.scanCode})")
                        }
                        false
                    },
                shape = RoundedCornerShape(18.dp)
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (testLog.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Keyboard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "아직 감지된 입력이 없습니다.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        testLog.forEach { line ->
                            Text(
                                text = "• $line",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SlotSettingsBottomSheet(
    config: KeyboardConfig,
    onSelectLayout: (LayoutPreset) -> Unit,
    onSelectSlot: (Int) -> Unit,
    onPingAndVersion: () -> Unit,
    onRestoreDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "하드웨어 슬롯 및 USB 진단",
                style = MaterialTheme.typography.headlineSmall
            )

            Text(
                text = "키보드 레이아웃",
                style = MaterialTheme.typography.titleMedium
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LayoutPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = config.activeLayout == preset,
                        onClick = { onSelectLayout(preset) },
                        label = { Text(preset.label) },
                        shape = CircleShape
                    )
                }
            }

            Text(
                text = "편집할 물리 슬롯 (ZDD 싱글 키는 기본 KEY2 사용)",
                style = MaterialTheme.typography.titleMedium
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (idx in 0 until KeyboardConfig.TOTAL_SLOTS) {
                    FilterChip(
                        selected = config.activeSlotIndex == idx,
                        onClick = { onSelectSlot(idx) },
                        label = { Text(if (idx == 1) "KEY2 (기본)" else "KEY${idx + 1}") },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPingAndVersion,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                ) {
                    Icon(Icons.Rounded.Usb, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("USB Ping/버전")
                }
                OutlinedButton(
                    onClick = onRestoreDefault,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("기본값 복원")
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "OTG 연결 팁: 일부 CH552 보드 USB-C 포트는 CC 저항이 없어 C-to-C 케이블에서 인식되지 않습니다. 인식이 안 될 경우 USB-A to C 케이블과 OTG 젠더를 사용해 주세요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}
