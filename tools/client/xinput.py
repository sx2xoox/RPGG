"""Dependency-free X11 input injection (XTest via ctypes) and screen capture for the QA harness.

No xdotool needed: libX11 + libXtst are present in the container. Captures use Pillow's
XCB grabber (ImageGrab with xdisplay=...).
"""
from __future__ import annotations

import ctypes as C
import time

from PIL import ImageGrab

_x11 = C.CDLL("libX11.so.6")
_xtst = C.CDLL("libXtst.so.6")
_x11.XOpenDisplay.restype = C.c_void_p
_x11.XOpenDisplay.argtypes = [C.c_char_p]
_x11.XStringToKeysym.restype = C.c_ulong
_x11.XStringToKeysym.argtypes = [C.c_char_p]
_x11.XKeysymToKeycode.restype = C.c_ubyte
_x11.XKeysymToKeycode.argtypes = [C.c_void_p, C.c_ulong]
_x11.XFlush.argtypes = [C.c_void_p]
_x11.XSync.argtypes = [C.c_void_p, C.c_int]
_x11.XCloseDisplay.argtypes = [C.c_void_p]
_x11.XDisplayKeycodes.argtypes = [C.c_void_p, C.POINTER(C.c_int), C.POINTER(C.c_int)]
_x11.XGetKeyboardMapping.restype = C.POINTER(C.c_ulong)
_x11.XGetKeyboardMapping.argtypes = [C.c_void_p, C.c_ubyte, C.c_int, C.POINTER(C.c_int)]
_x11.XChangeKeyboardMapping.argtypes = [C.c_void_p, C.c_int, C.c_int, C.POINTER(C.c_ulong), C.c_int]
_x11.XFree.argtypes = [C.c_void_p]
_xtst.XTestFakeKeyEvent.argtypes = [C.c_void_p, C.c_uint, C.c_int, C.c_ulong]
_xtst.XTestFakeButtonEvent.argtypes = [C.c_void_p, C.c_uint, C.c_int, C.c_ulong]
_xtst.XTestFakeMotionEvent.argtypes = [C.c_void_p, C.c_int, C.c_int, C.c_int, C.c_ulong]
_xtst.XTestFakeRelativeMotionEvent.argtypes = [C.c_void_p, C.c_int, C.c_int, C.c_ulong]

# Friendly names -> X keysym names.
ALIASES = {
    "enter": "Return", "return": "Return", "esc": "Escape", "escape": "Escape", "space": "space",
    "tab": "Tab", "shift": "Shift_L", "ctrl": "Control_L", "alt": "Alt_L", "backspace": "BackSpace",
    "up": "Up", "down": "Down", "left": "Left", "right": "Right", "slash": "slash", "/": "slash",
    " ": "space", ".": "period", ",": "comma", "-": "minus", "_": "underscore", ":": "colon",
    "~": "asciitilde", "^": "asciicircum", "=": "equal", "@": "at", "!": "exclam", "#": "numbersign",
    "\"": "quotedbl", "'": "apostrophe", "[": "bracketleft", "]": "bracketright", "{": "braceleft",
    "}": "braceright", "+": "plus", "*": "asterisk", "(": "parenleft", ")": "parenright",
    ";": "semicolon", "<": "less", ">": "greater", "?": "question", "|": "bar", "\\": "backslash",
    "$": "dollar", "%": "percent", "&": "ampersand",
}
SHIFTED = set('ABCDEFGHIJKLMNOPQRSTUVWXYZ~!@#$%^&*()_+{}|:"<>?')
BUTTONS = {"left": 1, "middle": 2, "right": 3, "wheel_up": 4, "wheel_down": 5}


class XInput:
    def __init__(self, display: int):
        self.display_name = f":{display}"
        self.dpy = _x11.XOpenDisplay(self.display_name.encode())
        if not self.dpy:
            raise RuntimeError(f"cannot open X display {self.display_name}")

    def close(self):
        if self.dpy:
            _x11.XCloseDisplay(self.dpy)
            self.dpy = None

    def _keycode(self, name: str) -> int:
        sym = ALIASES.get(name, ALIASES.get(name.lower(), name) if len(name) > 1 else name)
        ks = _x11.XStringToKeysym(sym.encode())
        if not ks:
            raise ValueError(f"unknown key {name!r}")
        kc = _x11.XKeysymToKeycode(self.dpy, ks)
        if not kc:
            raise ValueError(f"no keycode for {name!r}")
        return kc

    def _flush(self):
        _x11.XSync(self.dpy, 0)

    def key_down(self, name: str):
        _xtst.XTestFakeKeyEvent(self.dpy, self._keycode(name), 1, 0)
        self._flush()

    def key_up(self, name: str):
        _xtst.XTestFakeKeyEvent(self.dpy, self._keycode(name), 0, 0)
        self._flush()

    def key(self, name: str, hold: float = 0.08):
        """Press a key or a chord like 'shift+e'. Held for `hold` seconds: the game polls input
        once per frame, so at low software-rendered FPS a key must stay down for >1 frame."""
        parts = name.split("+") if len(name) > 1 else [name]
        for p in parts:
            self.key_down(p)
        time.sleep(hold)
        for p in reversed(parts):
            self.key_up(p)

    def _scratch_keycode(self) -> int:
        """A keycode with no keysyms bound, used to type characters missing from the keymap
        (Korean, symbols) - the same trick xdotool uses."""
        if getattr(self, "_scratch", None):
            return self._scratch
        lo, hi = C.c_int(), C.c_int()
        _x11.XDisplayKeycodes(self.dpy, C.byref(lo), C.byref(hi))
        per = C.c_int()
        n = hi.value - lo.value + 1
        m = _x11.XGetKeyboardMapping(self.dpy, lo.value, n, C.byref(per))
        try:
            for i in range(n - 1, -1, -1):
                if all(m[i * per.value + j] == 0 for j in range(per.value)):
                    self._scratch = lo.value + i
                    return self._scratch
        finally:
            _x11.XFree(m)
        raise RuntimeError("no free keycode for unicode typing")

    def _type_unicode(self, ch: str):
        kc = self._scratch_keycode()
        sym = (C.c_ulong * 2)(0x01000000 + ord(ch), 0x01000000 + ord(ch))
        _x11.XChangeKeyboardMapping(self.dpy, kc, 2, sym, 1)
        self._flush()
        time.sleep(0.05)  # let the client process MappingNotify before the key event
        _xtst.XTestFakeKeyEvent(self.dpy, kc, 1, 0)
        _xtst.XTestFakeKeyEvent(self.dpy, kc, 0, 0)
        self._flush()
        time.sleep(0.05)
        _x11.XChangeKeyboardMapping(self.dpy, kc, 2, (C.c_ulong * 2)(0, 0), 1)
        self._flush()

    def type_text(self, text: str, delay: float = 0.03):
        for ch in text:
            if not (ch.isascii() and (ch.isalnum() or ch in ALIASES)):
                self._type_unicode(ch)
                time.sleep(delay)
                continue
            kc = self._keycode(ch.lower() if ch.isalpha() else ch)
            shift = ch in SHIFTED
            if shift:
                _xtst.XTestFakeKeyEvent(self.dpy, self._keycode("Shift_L"), 1, 0)
            _xtst.XTestFakeKeyEvent(self.dpy, kc, 1, 0)
            _xtst.XTestFakeKeyEvent(self.dpy, kc, 0, 0)
            if shift:
                _xtst.XTestFakeKeyEvent(self.dpy, self._keycode("Shift_L"), 0, 0)
            self._flush()
            time.sleep(delay)

    def move(self, x: int, y: int):
        _xtst.XTestFakeMotionEvent(self.dpy, -1, int(x), int(y), 0)
        self._flush()

    def move_relative(self, dx: int, dy: int):
        _xtst.XTestFakeRelativeMotionEvent(self.dpy, int(dx), int(dy), 0)
        self._flush()

    def click(self, button: str | int = "left", x: int | None = None, y: int | None = None, hold: float = 0.1):
        if x is not None and y is not None:
            self.move(x, y)
            time.sleep(0.05)
        b = BUTTONS.get(button, button) if isinstance(button, str) else button
        _xtst.XTestFakeButtonEvent(self.dpy, int(b), 1, 0)
        self._flush()
        time.sleep(hold)
        _xtst.XTestFakeButtonEvent(self.dpy, int(b), 0, 0)
        self._flush()

    def button(self, button: str | int = "left", down: bool = True):
        """Press (down=True) or release one mouse button; pair with a later call to release it."""
        b = BUTTONS.get(button, button) if isinstance(button, str) else button
        _xtst.XTestFakeButtonEvent(self.dpy, int(b), 1 if down else 0, 0)
        self._flush()

    def screenshot(self, path: str, crop=None):
        img = ImageGrab.grab(xdisplay=self.display_name)
        if crop:
            img = img.crop(crop)
        img.save(path)
        return img
