#!/usr/bin/env python3
"""
Live PC reference & verification tool for ZDD Custom Keyboard (VID 0x5131, PID 0x2019).
Uses Windows SetupAPI / HID via ctypes (zero external dependencies).
"""

import argparse
import ctypes
import ctypes.wintypes as wt
import sys
from typing import List, Optional, Tuple

VID = 0x5131
PID = 0x2019

# HID Usage Page 0x07 keycodes (subset for CLI testing + factory defaults)
HID_KEYS = {
    "none": 0x00,
    "a": 0x04, "b": 0x05, "c": 0x06, "d": 0x07, "e": 0x08, "f": 0x09,
    "g": 0x0A, "h": 0x0B, "i": 0x0C, "j": 0x0D, "k": 0x0E, "l": 0x0F,
    "m": 0x10, "n": 0x11, "o": 0x12, "p": 0x13, "q": 0x14, "r": 0x15,
    "s": 0x16, "t": 0x17, "u": 0x18, "v": 0x19, "w": 0x1A, "x": 0x1B,
    "y": 0x1C, "z": 0x1D,
    "1": 0x1E, "2": 0x1F, "3": 0x20, "4": 0x21, "5": 0x22,
    "6": 0x23, "7": 0x24, "8": 0x25, "9": 0x26, "0": 0x27,
    "enter": 0x28, "esc": 0x29, "backspace": 0x2A, "tab": 0x2B, "space": 0x2C,
    "f1": 0x3A, "f2": 0x3B, "f3": 0x3C, "f4": 0x3D, "f5": 0x3E, "f6": 0x3F,
    "f7": 0x40, "f8": 0x41, "f9": 0x42, "f10": 0x43, "f11": 0x44, "f12": 0x45,
    "f13": 0x68, "f14": 0x69, "f15": 0x6A, "f16": 0x6B,
}

MODIFIERS = {
    "lctrl": 0x01, "ctrl": 0x01,
    "lshift": 0x02, "shift": 0x02,
    "lalt": 0x04, "alt": 0x04,
    "lwin": 0x08, "win": 0x08,
    "rctrl": 0x10, "rshift": 0x20, "ralt": 0x40, "rwin": 0x80,
}


class GUID(ctypes.Structure):
    _fields_ = [
        ("Data1", wt.DWORD),
        ("Data2", wt.WORD),
        ("Data3", wt.WORD),
        ("Data4", ctypes.c_ubyte * 8),
    ]


class SP_DEVICE_INTERFACE_DATA(ctypes.Structure):
    _fields_ = [
        ("cbSize", wt.DWORD),
        ("InterfaceClassGuid", GUID),
        ("Flags", wt.DWORD),
        ("Reserved", ctypes.c_void_p),
    ]


class OVERLAPPED(ctypes.Structure):
    _fields_ = [
        ("Internal", ctypes.c_void_p),
        ("InternalHigh", ctypes.c_void_p),
        ("Offset", wt.DWORD),
        ("OffsetHigh", wt.DWORD),
        ("hEvent", ctypes.c_void_p),
    ]


class HIDD_ATTRIBUTES(ctypes.Structure):
    _fields_ = [
        ("Size", wt.DWORD),
        ("VendorID", wt.USHORT),
        ("ProductID", wt.USHORT),
        ("VersionNumber", wt.USHORT),
    ]


def _setup_winapi():
    setupapi = ctypes.windll.setupapi
    hid = ctypes.windll.hid
    kernel32 = ctypes.windll.kernel32

    setupapi.SetupDiGetClassDevsW.argtypes = [ctypes.POINTER(GUID), wt.LPCWSTR, wt.HWND, wt.DWORD]
    setupapi.SetupDiGetClassDevsW.restype = ctypes.c_void_p
    setupapi.SetupDiEnumDeviceInterfaces.argtypes = [
        ctypes.c_void_p, ctypes.c_void_p, ctypes.POINTER(GUID), wt.DWORD, ctypes.POINTER(SP_DEVICE_INTERFACE_DATA)
    ]
    setupapi.SetupDiEnumDeviceInterfaces.restype = wt.BOOL
    setupapi.SetupDiGetDeviceInterfaceDetailW.argtypes = [
        ctypes.c_void_p, ctypes.POINTER(SP_DEVICE_INTERFACE_DATA), ctypes.c_void_p,
        wt.DWORD, ctypes.POINTER(wt.DWORD), ctypes.c_void_p
    ]
    setupapi.SetupDiGetDeviceInterfaceDetailW.restype = wt.BOOL
    setupapi.SetupDiDestroyDeviceInfoList.argtypes = [ctypes.c_void_p]

    kernel32.CreateFileW.argtypes = [wt.LPCWSTR, wt.DWORD, wt.DWORD, ctypes.c_void_p, wt.DWORD, wt.DWORD, ctypes.c_void_p]
    kernel32.CreateFileW.restype = ctypes.c_void_p
    kernel32.CloseHandle.argtypes = [ctypes.c_void_p]
    kernel32.CreateEventW.argtypes = [ctypes.c_void_p, wt.BOOL, wt.BOOL, wt.LPCWSTR]
    kernel32.CreateEventW.restype = ctypes.c_void_p
    kernel32.WriteFile.argtypes = [ctypes.c_void_p, ctypes.c_void_p, wt.DWORD, ctypes.POINTER(wt.DWORD), ctypes.POINTER(OVERLAPPED)]
    kernel32.WriteFile.restype = wt.BOOL
    kernel32.ReadFile.argtypes = [ctypes.c_void_p, ctypes.c_void_p, wt.DWORD, ctypes.POINTER(wt.DWORD), ctypes.POINTER(OVERLAPPED)]
    kernel32.ReadFile.restype = wt.BOOL
    kernel32.WaitForSingleObject.argtypes = [ctypes.c_void_p, wt.DWORD]
    kernel32.WaitForSingleObject.restype = wt.DWORD
    kernel32.GetOverlappedResult.argtypes = [ctypes.c_void_p, ctypes.POINTER(OVERLAPPED), ctypes.POINTER(wt.DWORD), wt.BOOL]
    kernel32.GetOverlappedResult.restype = wt.BOOL
    kernel32.CancelIo.argtypes = [ctypes.c_void_p]

    hid.HidD_GetAttributes.argtypes = [ctypes.c_void_p, ctypes.POINTER(HIDD_ATTRIBUTES)]
    hid.HidD_GetAttributes.restype = wt.BOOL
    return setupapi, hid, kernel32


class WinHidVendorChannel:
    def __init__(self, vid: int = VID, pid: int = PID):
        self.setupapi, self.hid, self.kernel32 = _setup_winapi()
        self.vid = vid
        self.pid = pid
        self.handle = None
        self.path = self._find_mi01_path()
        if not self.path:
            raise RuntimeError(f"Device VID={vid:04X} PID={pid:04X} MI_01 not found")
        self.handle = self.kernel32.CreateFileW(
            self.path,
            0xC0000000,  # GENERIC_READ | GENERIC_WRITE
            3,           # FILE_SHARE_READ | FILE_SHARE_WRITE
            None,
            3,           # OPEN_EXISTING
            0x40000000,  # FILE_FLAG_OVERLAPPED
            None,
        )
        if self.handle == ctypes.c_void_p(-1).value:
            raise RuntimeError(f"CreateFileW failed: {self.kernel32.GetLastError()}")

    def _find_mi01_path(self) -> Optional[str]:
        hid_guid = GUID()
        self.hid.HidD_GetHidGuid(ctypes.byref(hid_guid))
        hdev = self.setupapi.SetupDiGetClassDevsW(ctypes.byref(hid_guid), None, None, 0x12)
        idx = 0
        found = None
        needle = f"vid_{self.vid:04x}&pid_{self.pid:04x}&mi_01"
        try:
            while True:
                ifdata = SP_DEVICE_INTERFACE_DATA()
                ifdata.cbSize = ctypes.sizeof(SP_DEVICE_INTERFACE_DATA)
                if not self.setupapi.SetupDiEnumDeviceInterfaces(hdev, None, ctypes.byref(hid_guid), idx, ctypes.byref(ifdata)):
                    break
                idx += 1
                req = wt.DWORD(0)
                self.setupapi.SetupDiGetDeviceInterfaceDetailW(hdev, ctypes.byref(ifdata), None, 0, ctypes.byref(req), None)
                buf = ctypes.create_string_buffer(req.value)
                ctypes.cast(buf, ctypes.POINTER(wt.DWORD))[0] = 8 if ctypes.sizeof(ctypes.c_void_p) == 8 else 6
                if self.setupapi.SetupDiGetDeviceInterfaceDetailW(hdev, ctypes.byref(ifdata), buf, req.value, None, None):
                    path = ctypes.wstring_at(ctypes.addressof(buf) + 4)
                    if needle in path.lower():
                        found = path
                        break
        finally:
            self.setupapi.SetupDiDestroyDeviceInfoList(hdev)
        return found

    def get_attributes(self) -> Tuple[int, int, int]:
        attr = HIDD_ATTRIBUTES()
        attr.Size = ctypes.sizeof(HIDD_ATTRIBUTES)
        self.hid.HidD_GetAttributes(self.handle, ctypes.byref(attr))
        return attr.VendorID, attr.ProductID, attr.VersionNumber

    def xfer(self, frame64: bytes, timeout_ms: int = 500) -> bytes:
        assert len(frame64) == 64
        out = (ctypes.c_ubyte * 65)()
        out[0] = 0x00  # Windows HID Report ID prefix
        for i, b in enumerate(frame64):
            out[1 + i] = b

        ev_w = self.kernel32.CreateEventW(None, True, False, None)
        ov_w = OVERLAPPED(hEvent=ev_w)
        written = wt.DWORD(0)
        ok = self.kernel32.WriteFile(self.handle, out, 65, ctypes.byref(written), ctypes.byref(ov_w))
        if not ok:
            err = self.kernel32.GetLastError()
            if err == 997:
                self.kernel32.WaitForSingleObject(ev_w, timeout_ms)
                self.kernel32.GetOverlappedResult(self.handle, ctypes.byref(ov_w), ctypes.byref(written), False)
            else:
                self.kernel32.CloseHandle(ev_w)
                raise RuntimeError(f"WriteFile error {err}")
        self.kernel32.CloseHandle(ev_w)

        inp = (ctypes.c_ubyte * 65)()
        ev_r = self.kernel32.CreateEventW(None, True, False, None)
        ov_r = OVERLAPPED(hEvent=ev_r)
        read_n = wt.DWORD(0)
        ok = self.kernel32.ReadFile(self.handle, inp, 65, ctypes.byref(read_n), ctypes.byref(ov_r))
        if not ok:
            err = self.kernel32.GetLastError()
            if err == 997:
                if self.kernel32.WaitForSingleObject(ev_r, timeout_ms) == 0:
                    self.kernel32.GetOverlappedResult(self.handle, ctypes.byref(ov_r), ctypes.byref(read_n), False)
                else:
                    self.kernel32.CancelIo(self.handle)
            else:
                self.kernel32.CloseHandle(ev_r)
                raise RuntimeError(f"ReadFile error {err}")
        self.kernel32.CloseHandle(ev_r)
        if read_n.value <= 1:
            return b""
        return bytes(inp[1:read_n.value])

    def close(self):
        if self.handle is not None:
            self.kernel32.CloseHandle(self.handle)
            self.handle = None


def make_frame(cmd: int, payload: bytes = b"") -> bytes:
    buf = bytearray(64)
    buf[0] = cmd & 0xFF
    for i, b in enumerate(payload[:63]):
        buf[1 + i] = b
    return bytes(buf)


def build_key_frames(key_codes: List[int], sp_codes: List[int], led_enabled: bool = True) -> List[bytes]:
    assert len(key_codes) == 10 and len(sp_codes) == 10
    hi = 0x04 if led_enabled else 0x00
    return [
        make_frame(0x01, bytes(key_codes)),
        make_frame(0x02, bytes(sp_codes)),
        make_frame(0x03, bytes([hi, 0x00])),
        make_frame(0x04, bytes(11)),
        make_frame(0x05, bytes(10)),
        make_frame(0x06, bytes(10)),
        make_frame(0x08, bytes(10)),
        make_frame(0x09, bytes(10)),
        make_frame(0x0A, bytes(10)),
        make_frame(0x0B, bytes(10)),
        make_frame(0x07, bytes(34)),
        make_frame(0x0F, bytes([0x01 if led_enabled else 0x00])),
    ]


def verify_ack(resp: bytes, expected_cmd: int) -> bool:
    return len(resp) >= 4 and resp[0] == 0x55 and resp[1] == 0x55 and resp[2] == 0x55 and resp[3] == expected_cmd


def main():
    parser = argparse.ArgumentParser(description="ZDD Keyboard (5131:2019) Protocol Tool")
    parser.add_argument("--info", action="store_true", help="Print USB attributes, ping, and firmware version")
    parser.add_argument("--ping", action="store_true", help="Send 0x0C ping")
    parser.add_argument("--led", choices=["on", "off"], help="Set LED on/off (0x0F)")
    parser.add_argument("--set-key", help="Set slot key (e.g. '2', 'enter', 'c', 'f13')")
    parser.add_argument("--mods", default="", help="Comma-separated modifiers (e.g. 'lctrl,lshift')")
    parser.add_argument("--slot", type=int, default=2, choices=range(1, 11), help="1-based slot index (default 2 = KEY2 for 1-key)")
    parser.add_argument("--restore-default", action="store_true", help="Restore factory default (KEY1=1, KEY2=2, LED=ON)")
    args = parser.parse_args()

    dev = WinHidVendorChannel()
    try:
        vid, pid, ver = dev.get_attributes()
        if args.info:
            print(f"Device: VID={vid:04X} PID={pid:04X} bcdDevice={ver:04X}")
            ping_resp = dev.xfer(make_frame(0x0C, b"\x05" * 10))
            print(f"Ping (0x0C): {'ACK OK (55 55 55 0C)' if verify_ack(ping_resp, 0x0C) else ping_resp[:8].hex(' ')}")
            ver_resp = dev.xfer(make_frame(0x0D))
            fw_ver = ver_resp[0] if ver_resp else -1
            print(f"Firmware Version (0x0D): {fw_ver}")

        if args.ping:
            resp = dev.xfer(make_frame(0x0C))
            ok = verify_ack(resp, 0x0C)
            print(f"Ping 0x0C -> {'OK' if ok else 'FAIL'}: {resp[:4].hex(' ')}")
            if not ok:
                sys.exit(1)

        if args.led:
            val = 0x01 if args.led == "on" else 0x00
            resp = dev.xfer(make_frame(0x0F, bytes([val])))
            ok = verify_ack(resp, 0x0F)
            print(f"LED {args.led.upper()} (0x0F) -> {'OK' if ok else 'FAIL'}: {resp[:4].hex(' ')}")
            if not ok:
                sys.exit(1)

        if args.restore_default or args.set_key:
            keys = [0] * 10
            sps = [0] * 10
            if args.restore_default:
                keys[0] = HID_KEYS["1"]
                keys[1] = HID_KEYS["2"]
                keys[2] = HID_KEYS["3"]
            if args.set_key:
                k_name = args.set_key.lower()
                if k_name not in HID_KEYS:
                    raise ValueError(f"Unknown key name: {args.set_key}")
                mod_mask = 0
                for m in [x.strip().lower() for x in args.mods.split(",") if x.strip()]:
                    mod_mask |= MODIFIERS[m]
                keys[args.slot - 1] = HID_KEYS[k_name]
                sps[args.slot - 1] = mod_mask

            frames = build_key_frames(keys, sps, led_enabled=True)
            for idx, frame in enumerate(frames, start=1):
                cmd = frame[0]
                resp = dev.xfer(frame)
                ok = verify_ack(resp, cmd)
                print(f"  [{idx:02d}/{len(frames)}] cmd=0x{cmd:02X} -> {'ACK OK' if ok else 'FAIL'} ({resp[:4].hex(' ')})")
                if not ok:
                    sys.exit(1)
            print("Configuration flashed successfully.")
    finally:
        dev.close()


if __name__ == "__main__":
    main()
