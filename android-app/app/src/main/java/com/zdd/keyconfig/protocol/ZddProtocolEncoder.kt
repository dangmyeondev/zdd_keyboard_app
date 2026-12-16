package com.zdd.keyconfig.protocol

/**
 * Pure Kotlin encoder for the ZDD / CH552 CustomKeyboard (VID 0x5131, PID 0x2019)
 * 64-byte raw USB HID configuration protocol (Interface 1 / Usage Page 0xFF00).
 *
 * Android UsbDeviceConnection.bulkTransfer writes 64-byte packets directly WITHOUT a leading
 * Report ID byte (byte 0 = command opcode).
 */
object ZddProtocolEncoder {
    const val VID = 0x5131
    const val PID = 0x2019
    const val PACKET_SIZE = 64
    const val MAX_SLOTS = 10
    const val MAX_MACRO_KEYS = 34
    const val MAX_MACRO_MODIFIERS = 10
    const val MAX_MACRO_DELAYS = 10

    const val CMD_SET_KEY_CODE: Byte = 0x01
    const val CMD_SET_SP_KEY_CODE: Byte = 0x02
    const val CMD_SET_MACRO_STATUS: Byte = 0x03
    const val CMD_SET_MACRO_SPLIT: Byte = 0x04
    const val CMD_SET_MACRO_SP_CODE: Byte = 0x05
    const val CMD_SET_MACRO_SP_INDX: Byte = 0x06
    const val CMD_SET_MACRO_KEYCODE: Byte = 0x07
    const val CMD_SET_MOUSE_CODE: Byte = 0x08
    const val CMD_SET_MEDIA_CODE: Byte = 0x09
    const val CMD_SET_MACRO_DELAY: Byte = 0x0A
    const val CMD_SET_MACRO_DELAY_INDX: Byte = 0x0B
    const val CMD_PING: Byte = 0x0C
    const val CMD_GET_VERSION: Byte = 0x0D
    const val CMD_SET_LED: Byte = 0x0F

    fun encodePingFrame(): ByteArray = ByteArray(PACKET_SIZE).apply {
        this[0] = CMD_PING
        for (i in 1..10) this[i] = 0x05
    }

    fun encodeVersionFrame(): ByteArray = ByteArray(PACKET_SIZE).apply {
        this[0] = CMD_GET_VERSION
    }

    fun encodeLedFrame(enabled: Boolean): ByteArray = ByteArray(PACKET_SIZE).apply {
        this[0] = CMD_SET_LED
        this[1] = if (enabled) 0x01 else 0x00
    }

    fun isValidAck(response: ByteArray, expectedCmd: Byte): Boolean {
        return response.size >= 4 &&
            response[0] == 0x55.toByte() &&
            response[1] == 0x55.toByte() &&
            response[2] == 0x55.toByte() &&
            response[3] == expectedCmd
    }

    fun parseFirmwareVersion(response: ByteArray): Int {
        return if (response.isNotEmpty()) response[0].toInt() and 0xFF else -1
    }

    /**
     * Validates and encodes the entire 10-slot configuration + LED state into the 12 raw 64-byte
     * packets expected by the CH552 RGB-Version firmware.
     */
    fun encodeConfigFrames(config: KeyboardConfig): List<ByteArray> {
        val slots = (0 until MAX_SLOTS).map { idx ->
            config.slots.getOrElse(idx) { KeySlotConfig(mode = KeyMode.NONE, hidCode = 0) }
        }

        val normalCodes = ByteArray(MAX_SLOTS)
        val spCodes = ByteArray(MAX_SLOTS)
        val mouseCodes = ByteArray(MAX_SLOTS)
        val mediaCodes = ByteArray(MAX_SLOTS)

        val macroKeys = mutableListOf<Byte>()
        val macroSplitEndIndices = mutableListOf<Byte>()
        val macroSpCodes = mutableListOf<Byte>()
        val macroSpIndices = mutableListOf<Byte>()
        val macroDelays = mutableListOf<Byte>()
        val macroDelayIndices = mutableListOf<Byte>()

        var macroLo = 0
        var macroHi = 0

        for (slotIdx in 0 until MAX_SLOTS) {
            val slot = slots[slotIdx]
            when (slot.mode) {
                KeyMode.KEY -> {
                    normalCodes[slotIdx] = (slot.hidCode and 0xFF).toByte()
                    spCodes[slotIdx] = (slot.modifiers and 0xFF).toByte()
                }
                KeyMode.MOUSE -> {
                    mouseCodes[slotIdx] = (slot.mouseMask and 0xFF).toByte()
                }
                KeyMode.MEDIA -> {
                    mediaCodes[slotIdx] = (slot.mediaMask and 0xFF).toByte()
                }
                KeyMode.MACRO -> {
                    if (slot.macroSteps.isNotEmpty()) {
                        if (slotIdx < 8) {
                            macroLo = macroLo or (1 shl slotIdx)
                        } else {
                            macroHi = macroHi or (1 shl (slotIdx - 8))
                        }
                        for (step in slot.macroSteps) {
                            val stepPosition = macroKeys.size
                            require(stepPosition < MAX_MACRO_KEYS) {
                                "매크로 총 키 개수가 최대 ${MAX_MACRO_KEYS}개를 초과했습니다."
                            }
                            macroKeys.add((step.hidCode and 0xFF).toByte())

                            if (step.modifiers != 0) {
                                require(macroSpCodes.size < MAX_MACRO_MODIFIERS) {
                                    "매크로 조합키(Modifier) 개수가 최대 ${MAX_MACRO_MODIFIERS}개를 초과했습니다."
                                }
                                macroSpCodes.add((step.modifiers and 0xFF).toByte())
                                macroSpIndices.add(stepPosition.toByte())
                            }

                            if (step.delayTenths > 0) {
                                require(macroDelays.size < MAX_MACRO_DELAYS) {
                                    "매크로 지연(Delay) 개수가 최대 ${MAX_MACRO_DELAYS}개를 초과했습니다."
                                }
                                val clamped = step.delayTenths.coerceIn(1, 250)
                                macroDelays.add(clamped.toByte())
                                macroDelayIndices.add(stepPosition.toByte())
                            }
                        }
                        macroSplitEndIndices.add(macroKeys.size.toByte())
                    }
                }
                KeyMode.NONE -> {
                    // Zeroed by default
                }
            }
        }

        // Preserve LED_ENABLE bit (0x04) in DataFlash[20] on RGB-Version / LED-Version firmware
        if (config.ledEnabled) {
            macroHi = macroHi or 0x04
        }

        val frameNormal = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_KEY_CODE
            normalCodes.copyInto(this, destinationOffset = 1)
        }
        val frameSp = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_SP_KEY_CODE
            spCodes.copyInto(this, destinationOffset = 1)
        }
        val frameMacroStatus = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_MACRO_STATUS
            this[1] = (macroHi and 0xFF).toByte()
            this[2] = (macroLo and 0xFF).toByte()
        }
        val frameMacroSplit = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_MACRO_SPLIT
            this[1] = 0x00 // MARCO_SPLIT_INDX[0] = 0
            val totalMacroLen = macroKeys.size.toByte()
            for (slot in 0 until MAX_SLOTS) {
                this[2 + slot] = if (slot < macroSplitEndIndices.size) {
                    macroSplitEndIndices[slot]
                } else {
                    totalMacroLen
                }
            }
        }
        val frameMacroSpCode = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_MACRO_SP_CODE
            macroSpCodes.forEachIndexed { idx, b -> this[1 + idx] = b }
        }
        val frameMacroSpIndx = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_MACRO_SP_INDX
            macroSpIndices.forEachIndexed { idx, b -> this[1 + idx] = b }
        }
        val frameMouse = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_MOUSE_CODE
            mouseCodes.copyInto(this, destinationOffset = 1)
        }
        val frameMedia = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_MEDIA_CODE
            mediaCodes.copyInto(this, destinationOffset = 1)
        }
        val frameDelay = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_MACRO_DELAY
            macroDelays.forEachIndexed { idx, b -> this[1 + idx] = b }
        }
        val frameDelayIndx = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_MACRO_DELAY_INDX
            macroDelayIndices.forEachIndexed { idx, b -> this[1 + idx] = b }
        }
        val frameMacroKeys = ByteArray(PACKET_SIZE).apply {
            this[0] = CMD_SET_MACRO_KEYCODE
            macroKeys.forEachIndexed { idx, b -> this[1 + idx] = b }
        }
        val frameLed = encodeLedFrame(config.ledEnabled)

        return listOf(
            frameNormal,
            frameSp,
            frameMacroStatus,
            frameMacroSplit,
            frameMacroSpCode,
            frameMacroSpIndx,
            frameMouse,
            frameMedia,
            frameDelay,
            frameDelayIndx,
            frameMacroKeys,
            frameLed
        )
    }
}
