package com.zdd.keyconfig.protocol

import kotlinx.serialization.Serializable

@Serializable
enum class KeyMode(val label: String) {
    KEY("단축키"),
    MACRO("매크로"),
    MOUSE("마우스"),
    MEDIA("미디어"),
    NONE("없음")
}

@Serializable
data class MacroStep(
    val hidCode: Int,
    val modifiers: Int = 0,
    val delayTenths: Int = 0 // 0 = no delay, 1..250 = 0.1s..25.0s
) {
    fun summary(): String {
        val keyPart = HidKeyTable.formatCombo(hidCode, modifiers)
        return if (delayTenths > 0) {
            "지연 ${delayTenths / 10.0}s → $keyPart"
        } else {
            keyPart
        }
    }
}

@Serializable
data class KeySlotConfig(
    val mode: KeyMode = KeyMode.KEY,
    val hidCode: Int = 0x1F, // Default '2' for KEY2
    val modifiers: Int = 0,
    val mouseMask: Int = 0x01,
    val mediaMask: Int = 0x04,
    val macroSteps: List<MacroStep> = emptyList()
) {
    fun primaryLabel(): String = when (mode) {
        KeyMode.KEY -> HidKeyTable.formatCombo(hidCode, modifiers)
        KeyMode.MACRO -> if (macroSteps.isEmpty()) "빈 매크로" else "매크로 (${macroSteps.size}단계)"
        KeyMode.MOUSE -> HidKeyTable.formatMouse(mouseMask)
        KeyMode.MEDIA -> HidKeyTable.formatMedia(mediaMask)
        KeyMode.NONE -> "미설정"
    }

    fun shortCapLabel(): String = when (mode) {
        KeyMode.KEY -> {
            val mods = HidKeyTable.formatModifierMask(modifiers)
            val key = HidKeyTable.findKey(hidCode)?.shortLabel
            when {
                mods.isNotEmpty() && key != null -> "${mods.joinToString("+")}+$key"
                mods.isNotEmpty() -> mods.joinToString("+")
                key != null -> key
                else -> "NONE"
            }
        }
        KeyMode.MACRO -> "MACRO×${macroSteps.size}"
        KeyMode.MOUSE -> when (mouseMask) {
            0x01 -> "L-CLICK"
            0x02 -> "R-CLICK"
            0x04 -> "M-CLICK"
            else -> "MOUSE"
        }
        KeyMode.MEDIA -> when (mediaMask) {
            0x01 -> "VOL -"
            0x02 -> "VOL +"
            0x04 -> "PLAY/PAUSE"
            0x08 -> "PREV"
            0x10 -> "NEXT"
            0x20 -> "MUTE"
            0x40 -> "CALC"
            0x80 -> "SLEEP"
            else -> "MEDIA"
        }
        KeyMode.NONE -> "OFF"
    }
}

@Serializable
enum class LayoutPreset(
    val label: String,
    val slotIndices: List<Int>
) {
    SINGLE_KEY("싱글 키 (기본 KEY2)", listOf(1)),
    TWO_KEY("2키 패드", listOf(0, 1)),
    THREE_KEY("3키 패드", listOf(0, 1, 2)),
    FOUR_KEY("4키 패드", listOf(0, 1, 2, 3)),
    SIX_KEY("6키 패드", listOf(0, 1, 2, 3, 4, 5)),
    TEN_KEY("전체 10슬롯", (0..9).toList())
}

@Serializable
data class KeyboardConfig(
    val slots: List<KeySlotConfig> = defaultSlots(),
    val ledEnabled: Boolean = true,
    val activeLayout: LayoutPreset = LayoutPreset.SINGLE_KEY,
    val activeSlotIndex: Int = 1 // Official ZDD 1-key PCB uses KEY2 (0-based index 1)
) {
    val activeSlot: KeySlotConfig
        get() = slots.getOrElse(activeSlotIndex) { KeySlotConfig(mode = KeyMode.NONE, hidCode = 0) }

    fun withUpdatedSlot(index: Int, updated: KeySlotConfig): KeyboardConfig {
        val next = slots.toMutableList()
        while (next.size < TOTAL_SLOTS) next.add(KeySlotConfig(mode = KeyMode.NONE, hidCode = 0))
        if (index in next.indices) next[index] = updated
        return copy(slots = next)
    }

    fun calculateMacroBudget(): MacroBudget {
        var usedKeys = 0
        var usedMods = 0
        var usedDelays = 0
        for (slot in slots) {
            if (slot.mode == KeyMode.MACRO) {
                for (step in slot.macroSteps) {
                    if (step.hidCode != 0) usedKeys++
                    if (step.modifiers != 0) usedMods++
                    if (step.delayTenths > 0) usedDelays++
                }
            }
        }
        return MacroBudget(
            usedKeys = usedKeys,
            usedModifiers = usedMods,
            usedDelays = usedDelays
        )
    }

    companion object {
        const val TOTAL_SLOTS = 10

        fun defaultSlots(): List<KeySlotConfig> = List(TOTAL_SLOTS) { idx ->
            when (idx) {
                0 -> KeySlotConfig(mode = KeyMode.KEY, hidCode = 0x1E) // '1'
                1 -> KeySlotConfig(mode = KeyMode.KEY, hidCode = 0x1F) // '2' (1-key default)
                2 -> KeySlotConfig(mode = KeyMode.KEY, hidCode = 0x20) // '3'
                else -> KeySlotConfig(mode = KeyMode.NONE, hidCode = 0x00)
            }
        }
    }
}

data class MacroBudget(
    val usedKeys: Int,
    val maxKeys: Int = 34,
    val usedModifiers: Int,
    val maxModifiers: Int = 10,
    val usedDelays: Int,
    val maxDelays: Int = 10
) {
    val isWithinLimits: Boolean
        get() = usedKeys <= maxKeys && usedModifiers <= maxModifiers && usedDelays <= maxDelays
}

@Serializable
data class SavedPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val config: KeySlotConfig,
    val isBuiltIn: Boolean = false
)

object BuiltInPresets {
    val list: List<SavedPreset> = listOf(
        SavedPreset(
            id = "builtin_copy",
            name = "복사",
            subtitle = "Ctrl + C",
            config = KeySlotConfig(mode = KeyMode.KEY, hidCode = 0x06, modifiers = HidKeyTable.MOD_LCTRL),
            isBuiltIn = true
        ),
        SavedPreset(
            id = "builtin_paste",
            name = "붙여넣기",
            subtitle = "Ctrl + V",
            config = KeySlotConfig(mode = KeyMode.KEY, hidCode = 0x19, modifiers = HidKeyTable.MOD_LCTRL),
            isBuiltIn = true
        ),
        SavedPreset(
            id = "builtin_screenshot",
            name = "화면 캡처",
            subtitle = "Win + Shift + S",
            config = KeySlotConfig(
                mode = KeyMode.KEY,
                hidCode = 0x16,
                modifiers = HidKeyTable.MOD_LWIN or HidKeyTable.MOD_LSHIFT
            ),
            isBuiltIn = true
        ),
        SavedPreset(
            id = "builtin_mute",
            name = "음소거",
            subtitle = "미디어 Mute",
            config = KeySlotConfig(mode = KeyMode.MEDIA, mediaMask = 0x20),
            isBuiltIn = true
        ),
        SavedPreset(
            id = "builtin_play",
            name = "재생 / 일시정지",
            subtitle = "미디어 Play/Pause",
            config = KeySlotConfig(mode = KeyMode.MEDIA, mediaMask = 0x04),
            isBuiltIn = true
        ),
        SavedPreset(
            id = "builtin_enter",
            name = "엔터 (Enter)",
            subtitle = "단일 Enter 키",
            config = KeySlotConfig(mode = KeyMode.KEY, hidCode = 0x28),
            isBuiltIn = true
        ),
        SavedPreset(
            id = "builtin_f13",
            name = "전용 단축키 F13",
            subtitle = "충돌 없는 Push-to-Talk / 매크로 트리거",
            config = KeySlotConfig(mode = KeyMode.KEY, hidCode = 0x68),
            isBuiltIn = true
        )
    )
}
