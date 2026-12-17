"""Master palette loader (resourcepack/palette.yml).

Colors are referenced as "<ramp>.<index>" (e.g. "ink.1"), optionally with an alpha suffix
"@<0-255>" (e.g. "cyan.3@96"). Raw hex ("#rrggbb" / "#rrggbbaa") is accepted but reported as
off-palette by validation unless it matches a palette entry.
"""
from __future__ import annotations

import re

import yaml

ALIASES = {"crystal": "cyan"}

_REF = re.compile(r"^([a-z_]+)\.(\d+)(?:@(\d{1,3}))?$")
_HEX = re.compile(r"^#([0-9a-fA-F]{6})([0-9a-fA-F]{2})?$")


def hex_rgb(h: str) -> tuple[int, int, int]:
    h = h.lstrip("#")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)


class PaletteError(ValueError):
    pass


class Palette:
    def __init__(self, path):
        with open(path, encoding="utf-8") as f:
            data = yaml.safe_load(f)
        self.groups: dict[str, list[str]] = {}
        self.ramps: dict[str, list[tuple[int, int, int]]] = {}
        for group, ramps in data.items():
            self.groups[group] = list(ramps)
            for name, values in ramps.items():
                if name in self.ramps:
                    raise PaletteError(f"duplicate ramp name '{name}'")
                self.ramps[name] = [hex_rgb(v) for v in values]
        self.rgb_set = {c for ramp in self.ramps.values() for c in ramp}
        self._names = {}
        for name, ramp in self.ramps.items():
            for i, c in enumerate(ramp):
                self._names.setdefault(c, f"{name}.{i}")

    def ramp(self, name: str) -> list[tuple[int, int, int]]:
        name = ALIASES.get(name, name)
        if name not in self.ramps:
            raise PaletteError(f"unknown ramp '{name}'")
        return self.ramps[name]

    def rgb(self, ref: str) -> tuple[int, int, int]:
        return self.rgba(ref)[:3]

    def rgba(self, ref: str, alpha: int | None = None) -> tuple[int, int, int, int]:
        """Resolves a color reference to RGBA."""
        ref = ref.strip()
        if ref in ("clear", "none", "transparent"):
            return (0, 0, 0, 0)
        m = _REF.match(ref)
        if m:
            ramp = self.ramp(m.group(1))
            idx = int(m.group(2))
            if idx >= len(ramp):
                raise PaletteError(f"'{ref}': ramp '{m.group(1)}' has {len(ramp)} entries")
            a = int(m.group(3)) if m.group(3) else 255
            if alpha is not None:
                a = alpha
            if not 0 <= a <= 255:
                raise PaletteError(f"'{ref}': alpha out of range")
            return (*ramp[idx], a)
        m = _HEX.match(ref)
        if m:
            r, g, b = hex_rgb(m.group(1))
            a = int(m.group(2), 16) if m.group(2) else 255
            if alpha is not None:
                a = alpha
            return (r, g, b, a)
        raise PaletteError(f"bad color reference '{ref}'")

    def name_of(self, rgb) -> str | None:
        return self._names.get(tuple(rgb[:3]))

    def contains(self, rgb) -> bool:
        return tuple(rgb[:3]) in self.rgb_set

    def nearest(self, rgb) -> tuple[int, int, int]:
        r, g, b = rgb[:3]
        return min(self.rgb_set, key=lambda c: (c[0] - r) ** 2 * 3 + (c[1] - g) ** 2 * 4 + (c[2] - b) ** 2 * 2)
