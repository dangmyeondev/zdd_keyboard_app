package com.zdd.keyconfig.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zdd.keyconfig.protocol.HidKeyTable
import com.zdd.keyconfig.protocol.KeyCategory
import com.zdd.keyconfig.protocol.KeySlotConfig

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyEditorSection(
    slot: KeySlotConfig,
    searchQuery: String,
    selectedCategoryOrdinal: Int?,
    showRightModifiers: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (Int?) -> Unit,
    onToggleShowRightModifiers: () -> Unit,
    onToggleModifier: (Int) -> Unit,
    onClearModifiers: () -> Unit,
    onSelectHidKey: (Int) -> Unit,
    onApplyQuickShortcut: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick Shortcuts strip
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "자주 쓰는 단축키",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quicks = listOf(
                        Triple("Ctrl+C", 0x06, HidKeyTable.MOD_LCTRL),
                        Triple("Ctrl+V", 0x19, HidKeyTable.MOD_LCTRL),
                        Triple("Ctrl+Z", 0x1D, HidKeyTable.MOD_LCTRL),
                        Triple("Win+Shift+S", 0x16, HidKeyTable.MOD_LWIN or HidKeyTable.MOD_LSHIFT),
                        Triple("Alt+Tab", 0x2B, HidKeyTable.MOD_LALT),
                        Triple("Enter", 0x28, 0),
                        Triple("Esc", 0x29, 0),
                        Triple("F13", 0x68, 0)
                    )
                    quicks.forEach { (title, code, mods) ->
                        val active = slot.hidCode == code && slot.modifiers == mods
                        FilterChip(
                            selected = active,
                            onClick = { onApplyQuickShortcut(code, mods) },
                            label = { Text(title, fontWeight = FontWeight.SemiBold) },
                            shape = CircleShape
                        )
                    }
                }
            }
        }

        // Modifiers card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "조합키 (Modifier)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onToggleShowRightModifiers) {
                            Text(if (showRightModifiers) "좌측만 보기" else "우측 키 포함")
                        }
                        if (slot.modifiers != 0) {
                            TextButton(onClick = onClearModifiers) {
                                Text("해제")
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HidKeyTable.modifiers
                        .filter { showRightModifiers || !it.isRight }
                        .forEach { mod ->
                            val selected = (slot.modifiers and mod.mask) != 0
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleModifier(mod.mask) },
                                label = { Text(mod.shortLabel) },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                                        )
                                    }
                                } else null,
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                }
            }
        }

        // Key picker card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "기본 키 선택 (HID Usage)",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("키 검색 (예: Enter, F13, Space, C)") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Backspace, contentDescription = "검색어 지우기")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryOrdinal == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("전체") },
                        shape = CircleShape
                    )
                    KeyCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryOrdinal == cat.ordinal,
                            onClick = { onSelectCategory(cat.ordinal) },
                            label = { Text(cat.label) },
                            shape = CircleShape
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val query = searchQuery.trim().lowercase()
                val filteredKeys = HidKeyTable.keys.filter { k ->
                    val matchesCategory = selectedCategoryOrdinal == null || k.category.ordinal == selectedCategoryOrdinal
                    val matchesQuery = query.isEmpty() ||
                        k.label.lowercase().contains(query) ||
                        k.shortLabel.lowercase().contains(query) ||
                        k.searchTerms.lowercase().contains(query)
                    matchesCategory && matchesQuery
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Option for modifier-only key (e.g. lone Ctrl/Win)
                    val noneSelected = slot.hidCode == 0
                    KeyCapGridChip(
                        label = "없음(조합만)",
                        selected = noneSelected,
                        onClick = { onSelectHidKey(0) }
                    )
                    filteredKeys.forEach { keyDef ->
                        KeyCapGridChip(
                            label = keyDef.shortLabel,
                            selected = slot.hidCode == keyDef.code,
                            onClick = { onSelectHidKey(keyDef.code) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyCapGridChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "keychipBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "keychipFg"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(if (selected) 18.dp else 13.dp),
        color = bg,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primaryContainer) else null
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
