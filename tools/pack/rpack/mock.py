"""Preview-only rendering helpers: GUI nine-slice compositing and Minecraft-like text.

Text is rendered with the vanilla ascii bitmap font read from the local client assets *for previews
only* (never packed). Falls back to a tiny built-in renderer if the assets are missing.
"""
from __future__ import annotations

from pathlib import Path

import numpy as np
from PIL import Image

VANILLA = Path("/home/user/mcclient/assets/assets/minecraft")


def nine_slice(img: Image.Image, w: int, h: int, border: int, stretch_inner: bool = True) -> Image.Image:
    """Mimics GuiGraphics nine-slice blitting: corners fixed, edges tiled, centre stretched/tiled."""
    sw, sh = img.size
    b = border
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    src = img.convert("RGBA")

    def tile(region, tw, th):
        rw, rh = region.size
        t = Image.new("RGBA", (tw, th))
        for yy in range(0, th, rh):
            for xx in range(0, tw, rw):
                t.paste(region, (xx, yy))
        return t

    cw, ch = sw - 2 * b, sh - 2 * b
    iw, ih = w - 2 * b, h - 2 * b
    # corners
    out.paste(src.crop((0, 0, b, b)), (0, 0))
    out.paste(src.crop((sw - b, 0, sw, b)), (w - b, 0))
    out.paste(src.crop((0, sh - b, b, sh)), (0, h - b))
    out.paste(src.crop((sw - b, sh - b, sw, sh)), (w - b, h - b))
    if iw > 0:
        out.paste(tile(src.crop((b, 0, b + cw, b)), iw, b), (b, 0))
        out.paste(tile(src.crop((b, sh - b, b + cw, sh)), iw, b), (b, h - b))
    if ih > 0:
        out.paste(tile(src.crop((0, b, b, b + ch)), b, ih), (0, b))
        out.paste(tile(src.crop((sw - b, b, sw, b + ch)), b, ih), (w - b, b))
    if iw > 0 and ih > 0:
        center = src.crop((b, b, b + cw, b + ch))
        center = center.resize((iw, ih), Image.NEAREST) if stretch_inner else tile(center, iw, ih)
        out.paste(center, (b, b))
    return out


def over(dst: Image.Image, src: Image.Image, x: int, y: int):
    dst.alpha_composite(src, (x, y))


class McFont:
    """Renders text using vanilla ascii.png metrics (8x8 cells, advance = glyph width + 1)."""

    def __init__(self):
        self.ok = (VANILLA / "textures/font/ascii.png").exists()
        if self.ok:
            self.sheet = Image.open(VANILLA / "textures/font/ascii.png").convert("RGBA")
            a = np.asarray(self.sheet)[..., 3]
            self.widths = {}
            for code in range(256):
                cx, cy = (code % 16) * 8, (code // 16) * 8
                cell = a[cy:cy + 8, cx:cx + 8]
                cols = np.where(cell.any(axis=0))[0]
                self.widths[code] = (int(cols[-1]) + 1) if len(cols) else 0
            self.widths[32] = 3

    def width(self, text: str) -> int:
        return sum(self.widths.get(ord(c), 5) + 1 for c in text) if self.ok else len(text) * 6

    def draw(self, dst: Image.Image, x: int, y: int, text: str, color=(255, 255, 255), shadow=True, bold=False):
        if not self.ok:
            return
        for pass_, (dx, col) in enumerate(((1, tuple(int(c * 0.25) for c in color)), (0, color))):
            if pass_ == 0 and not shadow:
                continue
            cx = x
            for ch in text:
                code = ord(ch)
                if code > 255:
                    code = ord("?")
                sx, sy = (code % 16) * 8, (code // 16) * 8
                glyph = self.sheet.crop((sx, sy, sx + 8, sy + 8))
                arr = np.asarray(glyph).copy()
                m = arr[..., 3] > 0
                arr[m, 0], arr[m, 1], arr[m, 2] = col[0], col[1], col[2]
                g = Image.fromarray(arr, "RGBA")
                dst.alpha_composite(g, (cx + dx, y + dx))
                if bold:
                    dst.alpha_composite(g, (cx + dx + 1, y + dx))
                cx += self.widths.get(code, 5) + 1 + (1 if bold else 0)
