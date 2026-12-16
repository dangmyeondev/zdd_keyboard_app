# ZDD Single-Key / Custom Macro Keyboard (`5131:2019`) USB HID Protocol

Reverse-engineered from the live connected device (`VID 0x5131`, `PID 0x2019`, `REV_0101`) and cross-verified against the WCH CH552 `RGB-Version` / `CustomKeyboard` firmware and official ZDD user manual.

---

## 1. USB Device & Interface Descriptors

- **Vendor ID (`VID`)**: `0x5131` (`20785`)
- **Product ID (`PID`)**: `0x2019` (`8217`)
- **bcdDevice**: `0x0101`
- **USB Class**: Composite HID Device (`4` interfaces)

| Interface | Class / SubClass / Protocol | Usage Page / Usage | Endpoints | Report Format | Purpose |
|---|---|---|---|---|---|
| `MI_00` (`0`) | `03 / 01 / 01` (Boot Keyboard) | `0x0001 / 0x0006` | EP `0x81` IN (8 B) | `[modifier, 0x00, k1..k6]` | Standard USB Keyboard output |
| `MI_01` (`1`) | `03 / 00 / 00` (Vendor HID) | `0xFF00 / 0x0001` | EP `0x02` OUT (64 B), EP `0x82` IN (64 B) | **Raw 64 B** (no Report ID) | Configuration & ACK channel |
| `MI_02` (`2`) | `03 / 01 / 02` (Boot Mouse) | `0x0001 / 0x0002` | EP `0x83` IN (4 B) | `[buttons, dx, dy, wheel]` | Mouse button output |
| `MI_03` (`3`) | `03 / 01 / 02` (Consumer) | `0x000C / 0x0001` | EP `0x84` IN (1 B) | `[bitmask]` | Media / Consumer keys |

### Transport Framing Difference (Android vs Windows)
- **Android USB Host (`UsbDeviceConnection.bulkTransfer`)**: Sends and receives **64 bytes** directly over `MI_01` interrupt endpoints (`EP 0x02` OUT / `EP 0x82` IN). Byte `0` is the opcode (`0x01..0x0F`).
- **Windows HID API (`WriteFile` / `ReadFile`)**: Prepends a `0x00` Report ID byte (making a **65-byte** buffer), so byte `0` is `0x00` and byte `1` is the opcode (`0x01..0x0F`).

---

## 2. Physical Key Slot Mapping (10-Slot Matrix)

The firmware maintains a 10-slot configuration table (`KEY1`..`KEY10`, indices `0..9`):

| Slot | 0-Based Index | CH552 Pin (`RGB-Version` / Base) | Notes |
|---|---|---|---|
| `KEY1` | `0` | `P3^2` | Default key `1` (`0x1E`) |
| **`KEY2`** | **`1`** | **`P1^4`** | **Official ZDD 1-Key hardware switch slot** (default `2` / `0x1F`) |
| `KEY3` | `2` | `P1^5` | |
| `KEY4` | `3` | `P1^6` | |
| `KEY5` | `4` | `P1^7` (`RLED2` in RGB) | |
| `KEY6` | `5` | `P3^1` (`GLED2` in RGB) | |
| `KEY7` | `6` | `P3^0` (`BLED2` in RGB) | |
| `KEY8` | `7` | `P1^1` (`RLED1` in RGB) | |
| `KEY9` | `8` | `P3^3` (`GLED1` in RGB) | |
| `KEY10` | `9` | `P3^4` (`BLED1` in RGB) | |

---

## 3. Command Opcodes (64-Byte Payload on `MI_01`)

All write commands return a 64-byte ACK packet:
```
55 55 55 <cmd> 00 00 ... (64 bytes total)
```

| Cmd | Name | Payload Layout (Byte `0` = Cmd, `1..63` = Data) | DataFlash Offset | ACK |
|---|---|---|---|---|
| `0x01` | `SET_KEY_CODE` | `pkt[1..10]` = `KEY_CODE[0..9]` (USB HID Page `0x07` usage IDs) | `0..9` | `55 55 55 01` |
| `0x02` | `SET_SP_KEY_CODE` | `pkt[1..10]` = `SP_KEY_CODE[0..9]` (modifier bitmask) | `10..19` | `55 55 55 02` |
| `0x03` | `SET_MACRO_STATUS` | `pkt[1]` = `hi` (`bit0`=KEY9 macro, `bit1`=KEY10 macro, `bit2`=**`LED_ENABLE`**), `pkt[2]` = `lo` (`bit0..7`=KEY1..KEY8 macro) | `20..21` | `55 55 55 03` |
| `0x04` | `SET_MACRO_SPLIT` | `pkt[1..11]` = `MARCO_SPLIT_INDX[0..10]` (`pkt[1]=0x00`, `pkt[2..11]`=cumulative end index per macro key, unused filled with total length) | `22..32` | `55 55 55 04` |
| `0x05` | `SET_MACRO_SP_CODE` | `pkt[1..10]` = `MARCO_SPE_KEYCODE[0..9]` (modifier bitmasks for macro steps) | `33..42` | `55 55 55 05` |
| `0x06` | `SET_MACRO_SP_INDX` | `pkt[1..10]` = `MARCO_SPE_KEYINDX[0..9]` (0-based step index in `MARCO_KEYCODE`) | `43..52` | `55 55 55 06` |
| `0x07` | `SET_MACRO_KEYCODE` | `pkt[1..34]` = `MARCO_KEYCODE[0..33]` (concatenated HID keycodes) | `53..86` | `55 55 55 07` |
| `0x08` | `SET_MOUSE_CODE` | `pkt[1..10]` = `MOUSE_CODE[0..9]` (`0x01` Left, `0x02` Right, `0x04` Middle) | `87..96` | `55 55 55 08` |
| `0x09` | `SET_MEDIA_CODE` | `pkt[1..10]` = `MEDIA_CODE[0..9]` (1-byte Consumer bitmask) | `97..106` | `55 55 55 09` |
| `0x0A` | `SET_MACRO_DELAY` | `pkt[1..10]` = `MARCO_DELAY[0..9]` (in `100ms` units: `1..250` = `0.1s..25.0s`) | `107..116` | `55 55 55 0A` |
| `0x0B` | `SET_MACRO_DELAY_INDX` | `pkt[1..10]` = `MARCO_DELAY_INDX[0..9]` (0-based step index in `MARCO_KEYCODE`) | `117..126` | `55 55 55 0B` |
| `0x0C` | `PING` | Any padding | — | `55 55 55 0C` |
| `0x0D` | `GET_VERSION` | `pkt[1..63] = 0x00` | — | `01 00 00 ...` |
| `0x0F` | `SET_LED` | `pkt[1] = 0x01` (ON) or `0x00` (OFF); updates bit 2 (`0x04`) of `DataFlash[20]` | `20..21` | `55 55 55 0F` |

> **Note on `0x0E` (Modifier Delay Level)**: Only present on custom community firmware (`TabbycatPie/CustomKeyboard` `main` branch). Stock `RGB-Version` hardware ignores `0x0E` without sending an ACK, so clients must not require `0x0E`.

---

## 4. Bitmasks & Consumer Codes

### Modifier Bitmask (`SP_KEY_CODE` & `MARCO_SPE_KEYCODE`)
- `0x01`: Left Ctrl
- `0x02`: Left Shift
- `0x04`: Left Alt
- `0x08`: Left Win / Command
- `0x10`: Right Ctrl
- `0x20`: Right Shift
- `0x40`: Right Alt
- `0x80`: Right Win / Command

### Mouse Bitmask (`MOUSE_CODE`)
- `0x01`: Left Click
- `0x02`: Right Click
- `0x04`: Middle Click

### Media / Consumer Bitmask (`MEDIA_CODE`, `MI_03` Report)
- `0x01`: Volume Down (`0x00EA`)
- `0x02`: Volume Up (`0x00E9`)
- `0x04`: Play / Pause (`0x00CD`)
- `0x08`: Previous Track (`0x00B6`)
- `0x10`: Next Track (`0x00B5`)
- `0x20`: Mute (`0x00E2`)
- `0x40`: Calculator (`0x0192`)
- `0x80`: Sleep (`0x0034`)

---

## 5. Hardware Limits & Notes

1. **Flash Capacity (Shared Across All 10 Slots)**:
   - Max **34** total macro keystrokes (`MARCO_KEYCODE[34]`)
   - Max **10** macro modifier entries (`MARCO_SPE_KEYCODE[10]`)
   - Max **10** macro delay entries (`MARCO_DELAY[10]`, each `0.1s`–`25.0s`)
2. **Write-Only Configuration**: The firmware does not expose a DataFlash readback opcode (`0x01..0x0B` are write-only). Host/mobile configurators must store the active configuration locally.
3. **USB-C Cable Note**: Like many CH552 boards, if a USB-C receptacle lacks CC pull-down resistors, use a USB-A to USB-C cable with an OTG adapter or a USB-A OTG hub on Android if C-to-C fails to enumerate.
