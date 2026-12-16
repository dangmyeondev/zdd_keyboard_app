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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zdd.keyconfig.protocol.HidKeyTable
import com.zdd.keyconfig.protocol.KeySlotConfig
import com.zdd.keyconfig.protocol.MacroBudget
import com.zdd.keyconfig.protocol.MacroStep
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MacroEditorSection(
    slot: KeySlotConfig,
    budget: MacroBudget,
    onAddStep: (MacroStep) -> Unit,
    onAppendAscii: (String) -> Unit,
    onRemoveStep: (Int) -> Unit,
    onMoveStep: (Int, Int) -> Unit,
    onClearSteps: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddStepDialog by remember { mutableStateOf(false) }
    var showTextDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // CH552 DataFlash Budget Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "하드웨어 플래시 메모리 잔량 (전체 키 공용)",
                    style = MaterialTheme.typography.titleMedium
                )
                BudgetBar("일반 키 시퀀스", budget.usedKeys, budget.maxKeys)
                BudgetBar("매크로 조합키 (Ctrl/Shift/Alt/Win)", budget.usedModifiers, budget.maxModifiers)
                BudgetBar("지연 시간 (Delay)", budget.usedDelays, budget.maxDelays)
            }
        }

        // Quick Add Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { showAddStepDialog = true },
                modifier = Modifier.weight(1f),
                shape = CircleShape
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("단계 추가")
            }
            FilledTonalButton(
                onClick = { showTextDialog = true },
                modifier = Modifier.weight(1f),
                shape = CircleShape
            ) {
                Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("텍스트 변환")
            }
        }

        // Macro Steps List
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "매크로 시퀀스 (${slot.macroSteps.size}단계)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (slot.macroSteps.isNotEmpty()) {
                        TextButton(onClick = onClearSteps) {
                            Text("전체 삭제")
                        }
                    }
                }

                if (slot.macroSteps.isEmpty()) {
                    Text(
                        text = "아직 등록된 매크로 단계가 없습니다.\n'단계 추가' 또는 '텍스트 변환'을 눌러 순차 입력을 구성하세요.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    slot.macroSteps.forEachIndexed { index, step ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = HidKeyTable.formatCombo(step.hidCode, step.modifiers),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    if (step.delayTenths > 0) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.tertiary
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "실행 전 지연 ${step.delayTenths / 10.0}초",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                    }
                                }
                                if (index > 0) {
                                    IconButton(onClick = { onMoveStep(index, index - 1) }) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "위로")
                                    }
                                }
                                if (index < slot.macroSteps.lastIndex) {
                                    IconButton(onClick = { onMoveStep(index, index + 1) }) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "아래로")
                                    }
                                }
                                IconButton(onClick = { onRemoveStep(index) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "삭제",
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

    if (showAddStepDialog) {
        AddMacroStepDialog(
            onDismiss = { showAddStepDialog = false },
            onConfirm = { step ->
                onAddStep(step)
                showAddStepDialog = false
            }
        )
    }

    if (showTextDialog) {
        AsciiMacroDialog(
            onDismiss = { showTextDialog = false },
            onConfirm = { txt ->
                onAppendAscii(txt)
                showTextDialog = false
            }
        )
    }
}

@Composable
private fun BudgetBar(label: String, used: Int, max: Int) {
    val ratio = (used.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                "$used / $max",
                style = MaterialTheme.typography.labelLarge,
                color = if (used >= max) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = if (used >= max) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddMacroStepDialog(
    onDismiss: () -> Unit,
    onConfirm: (MacroStep) -> Unit
) {
    var selectedModifiers by remember { mutableIntStateOf(0) }
    var selectedCode by remember { mutableIntStateOf(0x04) } // 'A'
    var delayTenths by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Keyboard, contentDescription = null) },
        title = { Text("매크로 단계 추가") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "조합키 (선택)",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HidKeyTable.modifiers.take(4).forEach { mod ->
                        val active = (selectedModifiers and mod.mask) != 0
                        FilterChip(
                            selected = active,
                            onClick = { selectedModifiers = selectedModifiers xor mod.mask },
                            label = { Text(mod.shortLabel) }
                        )
                    }
                }

                Text(
                    text = "실행 전 지연: ${if (delayTenths == 0) "없음" else "${delayTenths / 10.0}초"}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = delayTenths.toFloat(),
                    onValueChange = { delayTenths = it.roundToInt().coerceIn(0, 50) },
                    valueRange = 0f..50f
                )

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("키 필터 (예: Enter, C, Space)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val filtered = HidKeyTable.keys.filter {
                    val q = query.trim().lowercase()
                    q.isEmpty() || it.shortLabel.lowercase().contains(q) || it.searchTerms.lowercase().contains(q)
                }.take(18)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filtered.forEach { k ->
                        FilterChip(
                            selected = selectedCode == k.code,
                            onClick = { selectedCode = k.code },
                            label = { Text(k.shortLabel) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(MacroStep(hidCode = selectedCode, modifiers = selectedModifiers, delayTenths = delayTenths))
            }) {
                Text("추가")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("취소")
            }
        }
    )
}

@Composable
private fun AsciiMacroDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.TextFields, contentDescription = null) },
        title = { Text("영문/숫자 텍스트 → 매크로 변환") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "입력한 영문·숫자·기호 문자열을 한 글자씩 매크로 단계로 변환합니다. (대문자/특수문자는 Shift 조합 자동 추가, 최대 34자)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("입력할 텍스트") },
                    placeholder = { Text("예: Hello World!") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank()
            ) {
                Text("변환 추가")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소")
            }
        }
    )
}
