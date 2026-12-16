package com.zdd.keyconfig.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zdd.keyconfig.data.ConfigRepository
import com.zdd.keyconfig.protocol.HidKeyTable
import com.zdd.keyconfig.protocol.KeyMode
import com.zdd.keyconfig.protocol.KeySlotConfig
import com.zdd.keyconfig.protocol.KeyboardConfig
import com.zdd.keyconfig.protocol.LayoutPreset
import com.zdd.keyconfig.protocol.MacroStep
import com.zdd.keyconfig.protocol.SavedPreset
import com.zdd.keyconfig.usb.FlashProgress
import com.zdd.keyconfig.usb.UsbConnectionState
import com.zdd.keyconfig.usb.ZddUsbManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class MainUiState(
    val config: KeyboardConfig = KeyboardConfig(),
    val presets: List<SavedPreset> = emptyList(),
    val connectionState: UsbConnectionState = UsbConnectionState.Disconnected,
    val isFlashing: Boolean = false,
    val flashProgress: FlashProgress? = null,
    val lastFlashSuccess: Boolean? = null,
    val keySearchQuery: String = "",
    val selectedCategoryOrdinal: Int? = null, // null = all
    val showRightModifiers: Boolean = false,
    val testLog: List<String> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ConfigRepository(application)
    val usbManager = ZddUsbManager(application)

    private val _uiState = MutableStateFlow(
        MainUiState(
            config = repository.loadConfig(),
            presets = repository.loadAllPresets()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        usbManager.register()
        viewModelScope.launch {
            usbManager.connectionState.collect { conn ->
                _uiState.update { it.copy(connectionState = conn) }
            }
        }
    }

    override fun onCleared() {
        usbManager.unregister()
        super.onCleared()
    }

    fun scanUsb() {
        usbManager.scanAndConnect(requestPermissionIfNeeded = true)
    }

    fun pingAndReadVersion() {
        viewModelScope.launch {
            val res = usbManager.pingAndReadVersion()
            res.onSuccess { (ok, ver) ->
                val msg = if (ok) "장치 응답 확인 완료 (Firmware v$ver)" else "Ping 응답 이상 (Firmware v$ver)"
                _messages.tryEmit(msg)
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "USB 진단 실패")
            }
        }
    }

    fun selectLayout(layout: LayoutPreset) {
        updateConfig { cfg ->
            val nextActive = if (cfg.activeSlotIndex in layout.slotIndices) {
                cfg.activeSlotIndex
            } else {
                layout.slotIndices.first()
            }
            cfg.copy(activeLayout = layout, activeSlotIndex = nextActive)
        }
    }

    fun selectSlot(slotIndex: Int) {
        updateConfig { cfg -> cfg.copy(activeSlotIndex = slotIndex.coerceIn(0, KeyboardConfig.TOTAL_SLOTS - 1)) }
    }

    fun setMode(mode: KeyMode) {
        updateActiveSlot { slot ->
            when (mode) {
                KeyMode.KEY -> if (slot.hidCode == 0 && slot.modifiers == 0) {
                    slot.copy(mode = KeyMode.KEY, hidCode = 0x1F)
                } else {
                    slot.copy(mode = KeyMode.KEY)
                }
                KeyMode.MACRO -> slot.copy(mode = KeyMode.MACRO)
                KeyMode.MOUSE -> slot.copy(mode = KeyMode.MOUSE, mouseMask = if (slot.mouseMask == 0) 0x01 else slot.mouseMask)
                KeyMode.MEDIA -> slot.copy(mode = KeyMode.MEDIA, mediaMask = if (slot.mediaMask == 0) 0x04 else slot.mediaMask)
                KeyMode.NONE -> slot.copy(mode = KeyMode.NONE)
            }
        }
    }

    fun toggleModifier(mask: Int) {
        updateActiveSlot { slot ->
            val next = slot.modifiers xor mask
            slot.copy(mode = KeyMode.KEY, modifiers = next)
        }
    }

    fun clearModifiers() {
        updateActiveSlot { slot -> slot.copy(modifiers = 0) }
    }

    fun selectHidKey(hidCode: Int) {
        updateActiveSlot { slot -> slot.copy(mode = KeyMode.KEY, hidCode = hidCode) }
    }

    fun applyQuickShortcut(hidCode: Int, modifiers: Int) {
        updateActiveSlot { slot ->
            slot.copy(mode = KeyMode.KEY, hidCode = hidCode, modifiers = modifiers)
        }
    }

    fun selectMouseButton(mouseMask: Int) {
        updateActiveSlot { slot -> slot.copy(mode = KeyMode.MOUSE, mouseMask = mouseMask) }
    }

    fun selectMediaButton(mediaMask: Int) {
        updateActiveSlot { slot -> slot.copy(mode = KeyMode.MEDIA, mediaMask = mediaMask) }
    }

    fun addMacroStep(step: MacroStep) {
        val currentCfg = _uiState.value.config
        val budget = currentCfg.calculateMacroBudget()
        if (budget.usedKeys >= budget.maxKeys) {
            _messages.tryEmit("매크로 전체 키 제한(최대 ${budget.maxKeys}개)에 도달했습니다.")
            return
        }
        if (step.modifiers != 0 && budget.usedModifiers >= budget.maxModifiers) {
            _messages.tryEmit("매크로 조합키 제한(최대 ${budget.maxModifiers}개)에 도달했습니다.")
            return
        }
        if (step.delayTenths > 0 && budget.usedDelays >= budget.maxDelays) {
            _messages.tryEmit("매크로 지연(Delay) 제한(최대 ${budget.maxDelays}개)에 도달했습니다.")
            return
        }
        updateActiveSlot { slot ->
            slot.copy(mode = KeyMode.MACRO, macroSteps = slot.macroSteps + step)
        }
    }

    fun appendAsciiMacro(text: String) {
        val steps = HidKeyTable.asciiToMacroSteps(text)
        if (steps.isEmpty()) {
            _messages.tryEmit("변환할 영문/숫자/기호가 없습니다.")
            return
        }
        val currentCfg = _uiState.value.config
        val budget = currentCfg.calculateMacroBudget()
        val addMods = steps.count { it.modifiers != 0 }
        if (budget.usedKeys + steps.size > budget.maxKeys) {
            _messages.tryEmit("남은 매크로 키 슬롯(${budget.maxKeys - budget.usedKeys}개)을 초과합니다.")
            return
        }
        if (budget.usedModifiers + addMods > budget.maxModifiers) {
            _messages.tryEmit("대문자/기호 Shift 조합키가 남은 한도(${budget.maxModifiers - budget.usedModifiers}개)를 초과합니다.")
            return
        }
        updateActiveSlot { slot ->
            slot.copy(mode = KeyMode.MACRO, macroSteps = slot.macroSteps + steps)
        }
        _messages.tryEmit("${steps.size}개 매크로 단계를 추가했습니다.")
    }

    fun removeMacroStep(index: Int) {
        updateActiveSlot { slot ->
            val list = slot.macroSteps.toMutableList()
            if (index in list.indices) list.removeAt(index)
            slot.copy(macroSteps = list)
        }
    }

    fun moveMacroStep(fromIndex: Int, toIndex: Int) {
        updateActiveSlot { slot ->
            val list = slot.macroSteps.toMutableList()
            if (fromIndex in list.indices && toIndex in list.indices) {
                val item = list.removeAt(fromIndex)
                list.add(toIndex, item)
            }
            slot.copy(macroSteps = list)
        }
    }

    fun clearMacroSteps() {
        updateActiveSlot { slot -> slot.copy(macroSteps = emptyList()) }
    }

    fun toggleLed(enabled: Boolean) {
        updateConfig { it.copy(ledEnabled = enabled) }
        if (_uiState.value.connectionState is UsbConnectionState.Connected) {
            viewModelScope.launch {
                usbManager.setLed(enabled)
                    .onSuccess { _messages.tryEmit("LED ${if (enabled) "켜짐" else "꺼짐"} 적용 완료") }
                    .onFailure { _messages.tryEmit(it.message ?: "LED 제어 실패") }
            }
        }
    }

    fun flashToKeyboard() {
        val state = _uiState.value
        if (state.isFlashing) return
        val budget = state.config.calculateMacroBudget()
        if (!budget.isWithinLimits) {
            _messages.tryEmit("하드웨어 매크로 용량 한도를 초과했습니다.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isFlashing = true, flashProgress = FlashProgress(0, 12, "연결 확인 중...")) }
            val result = usbManager.flashConfig(state.config) { progress ->
                _uiState.update { it.copy(flashProgress = progress) }
            }
            result.onSuccess {
                _uiState.update {
                    it.copy(isFlashing = false, flashProgress = null, lastFlashSuccess = true)
                }
                _messages.tryEmit("키보드 메모리에 영구 저장되었습니다! (12/12 ACK)")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isFlashing = false, flashProgress = null, lastFlashSuccess = false)
                }
                _messages.tryEmit(err.message ?: "전송 중 오류가 발생했습니다.")
            }
        }
    }

    fun applyPreset(preset: SavedPreset) {
        updateActiveSlot { preset.config }
        _messages.tryEmit("'${preset.name}' 프리셋을 불러왔습니다. [키보드에 적용]을 눌러 저장하세요.")
    }

    fun saveCurrentAsPreset(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val active = _uiState.value.config.activeSlot
        val newPreset = SavedPreset(
            id = "user_${UUID.randomUUID()}",
            name = trimmed,
            subtitle = active.primaryLabel(),
            config = active,
            isBuiltIn = false
        )
        val next = _uiState.value.presets + newPreset
        repository.saveCustomPresets(next)
        _uiState.update { it.copy(presets = next) }
        _messages.tryEmit("프리셋 '$trimmed' 저장 완료")
    }

    fun deletePreset(id: String) {
        val next = _uiState.value.presets.filterNot { it.id == id && !it.isBuiltIn }
        repository.saveCustomPresets(next)
        _uiState.update { it.copy(presets = next) }
    }

    fun restoreFactoryDefault() {
        updateConfig {
            KeyboardConfig(
                slots = KeyboardConfig.defaultSlots(),
                ledEnabled = true,
                activeLayout = it.activeLayout,
                activeSlotIndex = it.activeSlotIndex
            )
        }
        _messages.tryEmit("기본 설정(KEY1=1, KEY2=2, LED=ON)으로 초기화했습니다.")
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(keySearchQuery = query) }
    }

    fun updateSelectedCategory(ordinal: Int?) {
        _uiState.update { it.copy(selectedCategoryOrdinal = ordinal) }
    }

    fun toggleShowRightModifiers() {
        _uiState.update { it.copy(showRightModifiers = !it.showRightModifiers) }
    }

    fun appendTestLog(entry: String) {
        _uiState.update {
            it.copy(testLog = (listOf(entry) + it.testLog).take(30))
        }
    }

    fun clearTestLog() {
        _uiState.update { it.copy(testLog = emptyList()) }
    }

    private fun updateActiveSlot(transform: (KeySlotConfig) -> KeySlotConfig) {
        updateConfig { cfg ->
            val current = cfg.activeSlot
            cfg.withUpdatedSlot(cfg.activeSlotIndex, transform(current))
        }
    }

    private fun updateConfig(transform: (KeyboardConfig) -> KeyboardConfig) {
        _uiState.update { state ->
            val updated = transform(state.config)
            repository.saveConfig(updated)
            state.copy(config = updated, lastFlashSuccess = null)
        }
    }
}
