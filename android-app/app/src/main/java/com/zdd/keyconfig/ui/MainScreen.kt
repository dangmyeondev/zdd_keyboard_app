package com.zdd.keyconfig.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.UsbOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zdd.keyconfig.protocol.KeyMode
import com.zdd.keyconfig.ui.components.KeyEditorSection
import com.zdd.keyconfig.ui.components.KeycapHeroCard
import com.zdd.keyconfig.ui.components.LiveTestBottomSheet
import com.zdd.keyconfig.ui.components.MacroEditorSection
import com.zdd.keyconfig.ui.components.MediaEditorSection
import com.zdd.keyconfig.ui.components.MouseEditorSection
import com.zdd.keyconfig.ui.components.PresetBottomSheet
import com.zdd.keyconfig.ui.components.SlotSettingsBottomSheet
import com.zdd.keyconfig.ui.theme.ExpressiveSuccess
import com.zdd.keyconfig.usb.UsbConnectionState

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var showPresetSheet by remember { mutableStateOf(false) }
    var showTestSheet by remember { mutableStateOf(false) }
    var showSlotSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("숏컷 키보드 스튜디오") },
                subtitle = {
                    val sub = when (val c = state.connectionState) {
                        is UsbConnectionState.Connected -> {
                            val ver = c.firmwareVersion?.let { " · FW v$it" } ?: ""
                            "USB 연결됨 · ${c.deviceName}$ver"
                        }
                        is UsbConnectionState.PermissionRequired -> "USB 권한 승인 대기 중"
                        is UsbConnectionState.Disconnected -> "USB OTG로 5131:2019 키보드를 연결하세요"
                        is UsbConnectionState.Error -> c.message
                    }
                    Text(sub)
                },
                actions = {
                    ConnectionStatusPill(
                        connectionState = state.connectionState,
                        onClick = viewModel::scanUsb
                    )
                    IconButton(onClick = { showSlotSheet = true }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "슬롯 및 USB 진단")
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            ExpressiveBottomActionDock(
                isFlashing = state.isFlashing,
                flashStepLabel = state.flashProgress?.let { "${it.currentStep}/${it.totalSteps} ${it.label}" },
                lastFlashSuccess = state.lastFlashSuccess,
                isConnected = state.connectionState is UsbConnectionState.Connected,
                onFlashClick = {
                    if (state.connectionState is UsbConnectionState.Connected) {
                        viewModel.flashToKeyboard()
                    } else {
                        viewModel.scanUsb()
                    }
                },
                onOpenPresets = { showPresetSheet = true },
                onOpenTest = { showTestSheet = true }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            KeycapHeroCard(
                config = state.config,
                onSelectSlot = viewModel::selectSlot,
                onToggleLed = viewModel::toggleLed,
                onOpenLayoutSettings = { showSlotSheet = true }
            )

            // Material 3 Expressive connected ToggleButton Group for Mode switching
            ExpressiveModeSelector(
                selectedMode = state.config.activeSlot.mode,
                onSelectMode = viewModel::setMode
            )

            AnimatedContent(
                targetState = state.config.activeSlot.mode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "modeEditor"
            ) { mode ->
                when (mode) {
                    KeyMode.KEY -> KeyEditorSection(
                        slot = state.config.activeSlot,
                        searchQuery = state.keySearchQuery,
                        selectedCategoryOrdinal = state.selectedCategoryOrdinal,
                        showRightModifiers = state.showRightModifiers,
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onSelectCategory = viewModel::updateSelectedCategory,
                        onToggleShowRightModifiers = viewModel::toggleShowRightModifiers,
                        onToggleModifier = viewModel::toggleModifier,
                        onClearModifiers = viewModel::clearModifiers,
                        onSelectHidKey = viewModel::selectHidKey,
                        onApplyQuickShortcut = viewModel::applyQuickShortcut
                    )
                    KeyMode.MACRO -> MacroEditorSection(
                        slot = state.config.activeSlot,
                        budget = state.config.calculateMacroBudget(),
                        onAddStep = viewModel::addMacroStep,
                        onAppendAscii = viewModel::appendAsciiMacro,
                        onRemoveStep = viewModel::removeMacroStep,
                        onMoveStep = viewModel::moveMacroStep,
                        onClearSteps = viewModel::clearMacroSteps
                    )
                    KeyMode.MOUSE -> MouseEditorSection(
                        slot = state.config.activeSlot,
                        onSelectMouse = viewModel::selectMouseButton
                    )
                    KeyMode.MEDIA -> MediaEditorSection(
                        slot = state.config.activeSlot,
                        onSelectMedia = viewModel::selectMediaButton
                    )
                    KeyMode.NONE -> Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("이 슬롯은 비활성화(미설정) 상태입니다.", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "상단 모드 버튼에서 단축키, 매크로, 마우스 또는 미디어를 선택해 할당하세요.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showPresetSheet) {
        PresetBottomSheet(
            presets = state.presets,
            onDismiss = { showPresetSheet = false },
            onApplyPreset = viewModel::applyPreset,
            onSaveCurrentPreset = viewModel::saveCurrentAsPreset,
            onDeletePreset = viewModel::deletePreset
        )
    }

    if (showTestSheet) {
        LiveTestBottomSheet(
            testLog = state.testLog,
            onAppendLog = viewModel::appendTestLog,
            onClearLog = viewModel::clearTestLog,
            onDismiss = { showTestSheet = false }
        )
    }

    if (showSlotSheet) {
        SlotSettingsBottomSheet(
            config = state.config,
            onSelectLayout = viewModel::selectLayout,
            onSelectSlot = viewModel::selectSlot,
            onPingAndVersion = viewModel::pingAndReadVersion,
            onRestoreDefault = viewModel::restoreFactoryDefault,
            onDismiss = { showSlotSheet = false }
        )
    }
}

@Composable
private fun ConnectionStatusPill(
    connectionState: UsbConnectionState,
    onClick: () -> Unit
) {
    val isConnected = connectionState is UsbConnectionState.Connected
    val isPerm = connectionState is UsbConnectionState.PermissionRequired
    val bg by animateColorAsState(
        targetValue = when {
            isConnected -> MaterialTheme.colorScheme.tertiaryContainer
            isPerm -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "connBg"
    )
    val fg = when {
        isConnected -> MaterialTheme.colorScheme.onTertiaryContainer
        isPerm -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isConnected) Icons.Rounded.Usb else Icons.Rounded.UsbOff,
                contentDescription = "USB 상태",
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = when {
                    isConnected -> "연결됨"
                    isPerm -> "권한 필요"
                    else -> "재검색"
                },
                style = MaterialTheme.typography.labelMedium,
                color = fg
            )
        }
    }
}

@Composable
private fun ExpressiveModeSelector(
    selectedMode: KeyMode,
    onSelectMode: (KeyMode) -> Unit
) {
    val modes = listOf(
        Triple(KeyMode.KEY, "단축키", Icons.Rounded.Keyboard),
        Triple(KeyMode.MACRO, "매크로", Icons.Rounded.AutoAwesome),
        Triple(KeyMode.MOUSE, "마우스", Icons.Rounded.Mouse),
        Triple(KeyMode.MEDIA, "미디어", Icons.Rounded.MusicNote)
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        modes.forEachIndexed { index, (mode, label, icon) ->
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            ToggleButton(
                checked = selectedMode == mode,
                onCheckedChange = { onSelectMode(mode) },
                shapes = shapes,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp)
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ExpressiveBottomActionDock(
    isFlashing: Boolean,
    flashStepLabel: String?,
    lastFlashSuccess: Boolean?,
    isConnected: Boolean,
    onFlashClick: () -> Unit,
    onOpenPresets: () -> Unit,
    onOpenTest: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isFlashing && flashStepLabel != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    LoadingIndicator(modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = flashStepLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenPresets,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Box(
                        modifier = Modifier.padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Bookmarks, contentDescription = "프리셋")
                    }
                }

                Surface(
                    onClick = onOpenTest,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Box(
                        modifier = Modifier.padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Science, contentDescription = "키 테스트")
                    }
                }

                Button(
                    onClick = onFlashClick,
                    enabled = !isFlashing,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (lastFlashSuccess == true) {
                            ExpressiveSuccess
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    if (isFlashing) {
                        LoadingIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("전송 중...", style = MaterialTheme.typography.labelLarge)
                    } else if (!isConnected) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("USB 키보드 연결하기", style = MaterialTheme.typography.labelLarge)
                    } else if (lastFlashSuccess == true) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("저장 완료! 다시 적용", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(Icons.Rounded.Bolt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("키보드에 적용 (Flash)", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
