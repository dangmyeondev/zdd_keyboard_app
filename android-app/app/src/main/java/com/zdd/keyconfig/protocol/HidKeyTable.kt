package com.zdd.keyconfig.protocol

enum class KeyCategory(val label: String) {
    ALPHABET("알파벳"),
    NUMBER("숫자"),
    FUNCTION("기능키 F1–F24"),
    NAVIGATION("제어 / 방향"),
    SYMBOL("기호"),
    NUMPAD("넘패드")
}

data class HidKeyDef(
    val code: Int,
    val label: String,
    val shortLabel: String,
    val category: KeyCategory,
    val searchTerms: String = ""
)

data class ModifierDef(
    val mask: Int,
    val label: String,
    val shortLabel: String,
    val isRight: Boolean = false
)

data class MouseDef(
    val mask: Int,
    val label: String,
    val description: String
)

data class MediaDef(
    val mask: Int,
    val label: String,
    val subtitle: String
)

object HidKeyTable {
    const val MOD_LCTRL = 0x01
    const val MOD_LSHIFT = 0x02
    const val MOD_LALT = 0x04
    const val MOD_LWIN = 0x08
    const val MOD_RCTRL = 0x10
    const val MOD_RSHIFT = 0x20
    const val MOD_RALT = 0x40
    const val MOD_RWIN = 0x80

    val modifiers: List<ModifierDef> = listOf(
        ModifierDef(MOD_LCTRL, "Left Ctrl", "Ctrl", false),
        ModifierDef(MOD_LSHIFT, "Left Shift", "Shift", false),
        ModifierDef(MOD_LALT, "Left Alt", "Alt", false),
        ModifierDef(MOD_LWIN, "Left Win / Cmd", "Win", false),
        ModifierDef(MOD_RCTRL, "Right Ctrl", "RCtrl", true),
        ModifierDef(MOD_RSHIFT, "Right Shift", "RShift", true),
        ModifierDef(MOD_RALT, "Right Alt", "RAlt", true),
        ModifierDef(MOD_RWIN, "Right Win / Cmd", "RWin", true)
    )

    val mouseButtons: List<MouseDef> = listOf(
        MouseDef(0x01, "좌클릭", "기본 선택 · 실행"),
        MouseDef(0x02, "우클릭", "컨텍스트 메뉴"),
        MouseDef(0x04, "휠클릭", "가운데 버튼 · 새 탭")
    )

    val mediaButtons: List<MediaDef> = listOf(
        MediaDef(0x04, "재생 / 일시정지", "Play / Pause"),
        MediaDef(0x20, "음소거", "Mute"),
        MediaDef(0x02, "볼륨 크게", "Volume Up"),
        MediaDef(0x01, "볼륨 작게", "Volume Down"),
        MediaDef(0x08, "이전 곡", "Previous Track"),
        MediaDef(0x10, "다음 곡", "Next Track"),
        MediaDef(0x40, "계산기", "Calculator"),
        MediaDef(0x80, "절전 모드", "System Sleep")
    )

    val keys: List<HidKeyDef> = buildList {
        // Alphabet A..Z (0x04..0x1D)
        for (i in 0 until 26) {
            val ch = ('A'.code + i).toChar().toString()
            add(HidKeyDef(0x04 + i, ch, ch, KeyCategory.ALPHABET, ch.lowercase()))
        }

        // Numbers 1..0 (0x1E..0x27)
        val numSymbols = listOf(
            "1!" to "1", "2@" to "2", "3#" to "3", "4$" to "4", "5%" to "5",
            "6^" to "6", "7&" to "7", "8*" to "8", "9(" to "9", "0)" to "0"
        )
        numSymbols.forEachIndexed { idx, (label, short) ->
            add(HidKeyDef(0x1E + idx, label, short, KeyCategory.NUMBER, "$short $label"))
        }

        // Function F1..F12 (0x3A..0x45) & F13..F24 (0x68..0x73)
        for (i in 1..12) {
            add(HidKeyDef(0x3A + (i - 1), "F$i", "F$i", KeyCategory.FUNCTION, "f$i function"))
        }
        for (i in 13..24) {
            add(HidKeyDef(0x68 + (i - 13), "F$i", "F$i", KeyCategory.FUNCTION, "f$i function"))
        }

        // Control & Navigation
        add(HidKeyDef(0x28, "Enter", "Enter", KeyCategory.NAVIGATION, "return 엔터"))
        add(HidKeyDef(0x29, "Esc", "Esc", KeyCategory.NAVIGATION, "escape 취소"))
        add(HidKeyDef(0x2A, "Backspace", "Bksp", KeyCategory.NAVIGATION, "백스페이스 지우기"))
        add(HidKeyDef(0x2B, "Tab", "Tab", KeyCategory.NAVIGATION, "탭"))
        add(HidKeyDef(0x2C, "Space", "Space", KeyCategory.NAVIGATION, "스페이스 공백"))
        add(HidKeyDef(0x39, "Caps Lock", "Caps", KeyCategory.NAVIGATION, "캡스락"))
        add(HidKeyDef(0x65, "Menu / App", "Menu", KeyCategory.NAVIGATION, "컨텍스트 메뉴"))
        add(HidKeyDef(0x46, "Print Screen", "PrtSc", KeyCategory.NAVIGATION, "스크린샷 printscreen"))
        add(HidKeyDef(0x47, "Scroll Lock", "ScrLk", KeyCategory.NAVIGATION, "스크롤락"))
        add(HidKeyDef(0x48, "Pause", "Pause", KeyCategory.NAVIGATION, "break"))
        add(HidKeyDef(0x49, "Insert", "Ins", KeyCategory.NAVIGATION, "인서트"))
        add(HidKeyDef(0x4A, "Home", "Home", KeyCategory.NAVIGATION, "홈"))
        add(HidKeyDef(0x4B, "Page Up", "PgUp", KeyCategory.NAVIGATION, "페이지업"))
        add(HidKeyDef(0x4C, "Delete", "Del", KeyCategory.NAVIGATION, "딜리트 삭제"))
        add(HidKeyDef(0x4D, "End", "End", KeyCategory.NAVIGATION, "엔드"))
        add(HidKeyDef(0x4E, "Page Down", "PgDn", KeyCategory.NAVIGATION, "페이지다운"))
        add(HidKeyDef(0x52, "Arrow Up (↑)", "↑", KeyCategory.NAVIGATION, "위 방향키 up"))
        add(HidKeyDef(0x50, "Arrow Left (←)", "←", KeyCategory.NAVIGATION, "왼쪽 방향키 left"))
        add(HidKeyDef(0x51, "Arrow Down (↓)", "↓", KeyCategory.NAVIGATION, "아래 방향키 down"))
        add(HidKeyDef(0x4F, "Arrow Right (→)", "→", KeyCategory.NAVIGATION, "오른쪽 방향키 right"))

        // Symbols
        add(HidKeyDef(0x2D, "- _", "-", KeyCategory.SYMBOL, "minus hyphen underscore 마이너스"))
        add(HidKeyDef(0x2E, "= +", "=", KeyCategory.SYMBOL, "equal plus 이퀄"))
        add(HidKeyDef(0x2F, "[ {", "[", KeyCategory.SYMBOL, "bracket left 대괄호"))
        add(HidKeyDef(0x30, "] }", "]", KeyCategory.SYMBOL, "bracket right 대괄호"))
        add(HidKeyDef(0x31, "\\ |", "\\", KeyCategory.SYMBOL, "backslash pipe 역슬래시"))
        add(HidKeyDef(0x33, "; :", ";", KeyCategory.SYMBOL, "semicolon colon 세미콜론"))
        add(HidKeyDef(0x34, "' \"", "'", KeyCategory.SYMBOL, "quote apostrophe 따옴표"))
        add(HidKeyDef(0x35, "` ~", "`", KeyCategory.SYMBOL, "grave tilde 백틱 물결"))
        add(HidKeyDef(0x36, ", <", ",", KeyCategory.SYMBOL, "comma 쉼표"))
        add(HidKeyDef(0x37, ". >", ".", KeyCategory.SYMBOL, "period dot 마침표"))
        add(HidKeyDef(0x38, "/ ?", "/", KeyCategory.SYMBOL, "slash question 슬래시"))

        // Numpad
        add(HidKeyDef(0x53, "Num Lock", "NumL", KeyCategory.NUMPAD, "넘락"))
        add(HidKeyDef(0x54, "Num /", "N/", KeyCategory.NUMPAD, "divide"))
        add(HidKeyDef(0x55, "Num *", "N*", KeyCategory.NUMPAD, "multiply"))
        add(HidKeyDef(0x56, "Num -", "N-", KeyCategory.NUMPAD, "subtract"))
        add(HidKeyDef(0x57, "Num +", "N+", KeyCategory.NUMPAD, "add"))
        add(HidKeyDef(0x58, "Num Enter", "NEnt", KeyCategory.NUMPAD, "keypad enter"))
        add(HidKeyDef(0x59, "Num 1", "N1", KeyCategory.NUMPAD, "keypad 1"))
        add(HidKeyDef(0x5A, "Num 2", "N2", KeyCategory.NUMPAD, "keypad 2"))
        add(HidKeyDef(0x5B, "Num 3", "N3", KeyCategory.NUMPAD, "keypad 3"))
        add(HidKeyDef(0x5C, "Num 4", "N4", KeyCategory.NUMPAD, "keypad 4"))
        add(HidKeyDef(0x5D, "Num 5", "N5", KeyCategory.NUMPAD, "keypad 5"))
        add(HidKeyDef(0x5E, "Num 6", "N6", KeyCategory.NUMPAD, "keypad 6"))
        add(HidKeyDef(0x5F, "Num 7", "N7", KeyCategory.NUMPAD, "keypad 7"))
        add(HidKeyDef(0x60, "Num 8", "N8", KeyCategory.NUMPAD, "keypad 8"))
        add(HidKeyDef(0x61, "Num 9", "N9", KeyCategory.NUMPAD, "keypad 9"))
        add(HidKeyDef(0x62, "Num 0", "N0", KeyCategory.NUMPAD, "keypad 0"))
        add(HidKeyDef(0x63, "Num .", "N.", KeyCategory.NUMPAD, "keypad dot"))
    }

    private val keyByCode: Map<Int, HidKeyDef> = keys.associateBy { it.code }

    fun findKey(code: Int): HidKeyDef? = keyByCode[code]

    fun formatModifierMask(mask: Int): List<String> {
        if (mask == 0) return emptyList()
        return buildList {
            if ((mask and MOD_LCTRL) != 0) add("Ctrl")
            if ((mask and MOD_RCTRL) != 0) add("RCtrl")
            if ((mask and MOD_LSHIFT) != 0) add("Shift")
            if ((mask and MOD_RSHIFT) != 0) add("RShift")
            if ((mask and MOD_LALT) != 0) add("Alt")
            if ((mask and MOD_RALT) != 0) add("RAlt")
            if ((mask and MOD_LWIN) != 0) add("Win")
            if ((mask and MOD_RWIN) != 0) add("RWin")
        }
    }

    fun formatCombo(hidCode: Int, modifiers: Int): String {
        val parts = formatModifierMask(modifiers).toMutableList()
        val keyLabel = findKey(hidCode)?.shortLabel
        if (keyLabel != null) {
            parts.add(keyLabel)
        }
        return if (parts.isEmpty()) "미설정" else parts.joinToString(" + ")
    }

    fun formatMouse(mask: Int): String =
        mouseButtons.firstOrNull { it.mask == mask }?.label ?: "미설정"

    fun formatMedia(mask: Int): String =
        mediaButtons.firstOrNull { it.mask == mask }?.label ?: "미설정"

    private val shiftedSymbols: Map<Char, Int> = mapOf(
        '!' to 0x1E, '@' to 0x1F, '#' to 0x20, '$' to 0x21, '%' to 0x22,
        '^' to 0x23, '&' to 0x24, '*' to 0x25, '(' to 0x26, ')' to 0x27,
        '_' to 0x2D, '+' to 0x2E, '{' to 0x2F, '}' to 0x30, '|' to 0x31,
        ':' to 0x33, '"' to 0x34, '~' to 0x35, '<' to 0x36, '>' to 0x37, '?' to 0x38
    )

    private val unshiftedSymbols: Map<Char, Int> = mapOf(
        '-' to 0x2D, '=' to 0x2E, '[' to 0x2F, ']' to 0x30, '\\' to 0x31,
        ';' to 0x33, '\'' to 0x34, '`' to 0x35, ',' to 0x36, '.' to 0x37, '/' to 0x38,
        ' ' to 0x2C, '\t' to 0x2B, '\n' to 0x28
    )

    /**
     * Converts a plain US-ASCII string into CH552 macro steps (automatically applying Left Shift
     * for uppercase letters and shifted punctuation). Unsupported non-ASCII chars are skipped.
     */
    fun asciiToMacroSteps(text: String): List<MacroStep> {
        return text.mapNotNull { ch ->
            when {
                ch in 'a'..'z' -> MacroStep(hidCode = 0x04 + (ch - 'a'), modifiers = 0)
                ch in 'A'..'Z' -> MacroStep(hidCode = 0x04 + (ch - 'A'), modifiers = MOD_LSHIFT)
                ch in '1'..'9' -> MacroStep(hidCode = 0x1E + (ch - '1'), modifiers = 0)
                ch == '0' -> MacroStep(hidCode = 0x27, modifiers = 0)
                ch in unshiftedSymbols -> MacroStep(hidCode = unshiftedSymbols.getValue(ch), modifiers = 0)
                ch in shiftedSymbols -> MacroStep(hidCode = shiftedSymbols.getValue(ch), modifiers = MOD_LSHIFT)
                else -> null
            }
        }
    }
}
