package com.zdd.keyconfig.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZddProtocolEncoderTest {

    @Test
    fun `single key KEY2 encodes slot index 1 with modifier and preserves LED bit`() {
        val config = KeyboardConfig(
            ledEnabled = true,
            activeSlotIndex = 1
        ).withUpdatedSlot(
            1,
            KeySlotConfig(
                mode = KeyMode.KEY,
                hidCode = 0x16, // S
                modifiers = HidKeyTable.MOD_LWIN or HidKeyTable.MOD_LSHIFT
            )
        )

        val frames = ZddProtocolEncoder.encodeConfigFrames(config)
        assertEquals(12, frames.size)
        frames.forEach { assertEquals(64, it.size) }

        val keyFrame = frames[0]
        assertEquals(ZddProtocolEncoder.CMD_SET_KEY_CODE, keyFrame[0])
        assertEquals(0x16.toByte(), keyFrame[1 + 1]) // KEY2 -> payload[1]

        val spFrame = frames[1]
        assertEquals(ZddProtocolEncoder.CMD_SET_SP_KEY_CODE, spFrame[0])
        assertEquals((0x08 or 0x02).toByte(), spFrame[1 + 1])

        val macroStatus = frames[2]
        assertEquals(ZddProtocolEncoder.CMD_SET_MACRO_STATUS, macroStatus[0])
        assertEquals(0x04.toByte(), macroStatus[1]) // LED_ENABLE bit preserved
        assertEquals(0x00.toByte(), macroStatus[2])

        val ledFrame = frames[11]
        assertEquals(ZddProtocolEncoder.CMD_SET_LED, ledFrame[0])
        assertEquals(0x01.toByte(), ledFrame[1])
    }

    @Test
    fun `macro on KEY2 encodes split indices modifiers delays and keycodes`() {
        val macroSteps = listOf(
            MacroStep(hidCode = 0x04, modifiers = HidKeyTable.MOD_LCTRL, delayTenths = 0), // Ctrl+A
            MacroStep(hidCode = 0x06, modifiers = 0, delayTenths = 5), // wait 0.5s then C
            MacroStep(hidCode = 0x28, modifiers = 0, delayTenths = 0)  // Enter
        )
        val config = KeyboardConfig(ledEnabled = false).withUpdatedSlot(
            1,
            KeySlotConfig(mode = KeyMode.MACRO, macroSteps = macroSteps)
        )

        val frames = ZddProtocolEncoder.encodeConfigFrames(config)

        val macroStatus = frames[2]
        assertEquals(0x00.toByte(), macroStatus[1]) // LED off
        assertEquals(0x02.toByte(), macroStatus[2]) // bit 1 = KEY2 is macro

        val splitFrame = frames[3]
        assertEquals(0x00.toByte(), splitFrame[1]) // MARCO_SPLIT_INDX[0] = 0
        assertEquals(0x03.toByte(), splitFrame[2]) // end index 3
        assertEquals(0x03.toByte(), splitFrame[3]) // unused padded with total 3

        val spCodeFrame = frames[4]
        assertEquals(HidKeyTable.MOD_LCTRL.toByte(), spCodeFrame[1])
        val spIdxFrame = frames[5]
        assertEquals(0x00.toByte(), spIdxFrame[1])

        val delayFrame = frames[8]
        assertEquals(0x05.toByte(), delayFrame[1])
        val delayIdxFrame = frames[9]
        assertEquals(0x01.toByte(), delayIdxFrame[1])

        val keycodeFrame = frames[10]
        assertEquals(ZddProtocolEncoder.CMD_SET_MACRO_KEYCODE, keycodeFrame[0])
        assertEquals(0x04.toByte(), keycodeFrame[1])
        assertEquals(0x06.toByte(), keycodeFrame[2])
        assertEquals(0x28.toByte(), keycodeFrame[3])
    }

    @Test
    fun `keys 9 and 10 set high macro bits without overwriting LED bit`() {
        val step = listOf(MacroStep(hidCode = 0x04))
        val config = KeyboardConfig(ledEnabled = true)
            .withUpdatedSlot(8, KeySlotConfig(mode = KeyMode.MACRO, macroSteps = step))
            .withUpdatedSlot(9, KeySlotConfig(mode = KeyMode.MACRO, macroSteps = step))

        val frames = ZddProtocolEncoder.encodeConfigFrames(config)
        val macroStatus = frames[2]
        // hi = bit0 (KEY9) | bit1 (KEY10) | bit2 (LED_ENABLE) = 0x07
        assertEquals(0x07.toByte(), macroStatus[1])
        assertEquals(0x00.toByte(), macroStatus[2])
    }

    @Test
    fun `mouse and media slots encode to commands 0x08 and 0x09`() {
        val config = KeyboardConfig()
            .withUpdatedSlot(0, KeySlotConfig(mode = KeyMode.MOUSE, mouseMask = 0x02))
            .withUpdatedSlot(1, KeySlotConfig(mode = KeyMode.MEDIA, mediaMask = 0x20))

        val frames = ZddProtocolEncoder.encodeConfigFrames(config)
        assertEquals(0x02.toByte(), frames[6][1 + 0]) // CMD 0x08
        assertEquals(0x20.toByte(), frames[7][1 + 1]) // CMD 0x09
    }

    @Test(expected = IllegalArgumentException::class)
    fun `exceeding 34 macro keys throws validation error`() {
        val tooMany = List(35) { MacroStep(hidCode = 0x04) }
        val config = KeyboardConfig().withUpdatedSlot(
            1,
            KeySlotConfig(mode = KeyMode.MACRO, macroSteps = tooMany)
        )
        ZddProtocolEncoder.encodeConfigFrames(config)
    }

    @Test
    fun `ack validation and ascii macro conversion work correctly`() {
        val valid = ByteArray(64).apply {
            this[0] = 0x55
            this[1] = 0x55
            this[2] = 0x55
            this[3] = 0x0F
        }
        assertTrue(ZddProtocolEncoder.isValidAck(valid, 0x0F))
        assertFalse(ZddProtocolEncoder.isValidAck(valid, 0x01))

        val steps = HidKeyTable.asciiToMacroSteps("Hi!")
        assertEquals(3, steps.size)
        assertEquals(0x0B, steps[0].hidCode) // H
        assertEquals(HidKeyTable.MOD_LSHIFT, steps[0].modifiers)
        assertEquals(0x0C, steps[1].hidCode) // i
        assertEquals(0, steps[1].modifiers)
        assertEquals(0x1E, steps[2].hidCode) // !
        assertEquals(HidKeyTable.MOD_LSHIFT, steps[2].modifiers)
    }
}
