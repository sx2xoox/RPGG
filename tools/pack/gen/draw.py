"""Shared pixel-art drawing helpers for generators.

Everything here draws with palette colors only. Shading is directional (light from the top-left)
and computed *after* mirroring, so mirrored ornaments keep a consistent light direction.
"""
from __future__ import annotations

import numpy as np
from PIL import Image


class Canvas:
    def __init__(self, w: int, h: int, palette):
        self.w, self.h = w, h
        self.pal = palette
        self.a = np.zeros((h, w, 4), dtype=np.uint8)

    def c(self, ref, alpha=None):
        if isinstance(ref, tuple):
            return ref if len(ref) == 4 else (*ref, 255 if alpha is None else alpha)
        return self.pal.rgba(ref, alpha)

    def px(self, x, y, ref, alpha=None):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.a[y, x] = self.c(ref, alpha)

    def blend(self, x, y, ref, alpha):
        """Alpha-composites a palette color over the existing pixel and snaps to the nearest
        palette color when the destination is opaque (keeps palette discipline)."""
        if not (0 <= x < self.w and 0 <= y < self.h):
            return
        r, g, b, _ = self.c(ref)
        dst = self.a[y, x].astype(float)
        if dst[3] == 0:
            self.a[y, x] = (r, g, b, alpha)
            return
        t = alpha / 255.0
        mix = (dst[:3] * (1 - t) + np.array([r, g, b]) * t)
        self.a[y, x] = (*self.pal.nearest(mix), int(dst[3]))

    def rect(self, x0, y0, x1, y1, ref, alpha=None):
        """Fills the inclusive rectangle."""
        x0, x1 = max(0, x0), min(self.w - 1, x1)
        y0, y1 = max(0, y0), min(self.h - 1, y1)
        if x0 <= x1 and y0 <= y1:
            self.a[y0:y1 + 1, x0:x1 + 1] = self.c(ref, alpha)

    def hline(self, x0, x1, y, ref, alpha=None):
        self.rect(x0, y, x1, y, ref, alpha)

    def vline(self, x, y0, y1, ref, alpha=None):
        self.rect(x, y0, x, y1, ref, alpha)

    def image(self) -> Image.Image:
        return Image.fromarray(self.a.copy(), "RGBA")

    def paste(self, img: Image.Image, x: int, y: int):
        src = np.asarray(img.convert("RGBA"))
        h, w = src.shape[:2]
        for yy in range(h):
            for xx in range(w):
                if src[yy, xx, 3]:
                    self.px(x + xx, y + yy, tuple(int(v) for v in src[yy, xx]))


def parse_grid(rows: list[str]) -> np.ndarray:
    w = max(len(r) for r in rows)
    return np.array([list(r.ljust(w, ".")) for r in rows])


def mirror(grid: np.ndarray, fx: bool, fy: bool) -> np.ndarray:
    g = grid
    if fx:
        g = g[:, ::-1]
    if fy:
        g = g[::-1, :]
    return g


def bevel_tones(mask: np.ndarray) -> np.ndarray:
    """Directional bevel for a solid region (light from top-left).

    Returns per-pixel tone: 3 = highlight, 2 = base, 1 = shade, 0 = deep shade (concave/bottom-right
    corner pixels). Pixels exposed on the top/left get highlight, bottom/right get shade.
    """
    h, w = mask.shape
    pad = np.pad(mask, 1, constant_values=False)
    up = ~pad[0:h, 1:w + 1]
    left = ~pad[1:h + 1, 0:w]
    down = ~pad[2:h + 2, 1:w + 1]
    right = ~pad[1:h + 1, 2:w + 2]
    ul = ~pad[0:h, 0:w]
    dr = ~pad[2:h + 2, 2:w + 2]
    score = up.astype(int) + left - down - right
    tone = np.full(mask.shape, 2)
    tone[score > 0] = 3
    tone[score < 0] = 1
    # diagonal-only exposure (rounded corners) nudges tone
    tone[(score == 0) & ul & ~dr] = 3
    tone[(score == 0) & dr & ~ul] = 1
    tone[(down & right) & ~(up | left)] = 0
    tone[~mask] = -1
    return tone


def gem_tones(mask: np.ndarray) -> np.ndarray:
    """Faceted gem shading: 4 = specular, 3 light, 2 base, 1 shade, 0 deep (light from top-left)."""
    tone = np.full(mask.shape, -1)
    ys, xs = np.nonzero(mask)
    if len(xs) == 0:
        return tone
    # light gradient across the gem's own bounding box along the (1,1) diagonal
    s = xs + ys
    lo, hi = s.min(), s.max()
    span = max(1, hi - lo)
    for x, y, v in zip(xs, ys, s):
        t = (v - lo) / span
        if t < 0.25:
            tone[y, x] = 3
        elif t < 0.6:
            tone[y, x] = 2
        elif t < 0.9:
            tone[y, x] = 1
        else:
            tone[y, x] = 0
    if len(xs) == 1:
        tone[ys[0], xs[0]] = 3
        return tone
    # specular: the top-left-most pixel that is not on the outer silhouette edge when possible
    order = sorted(zip(s, ys, xs))
    pick = None
    for _, y, x in order:
        interior = all(0 <= y + dy < mask.shape[0] and 0 <= x + dx < mask.shape[1] and mask[y + dy, x + dx]
                       for dy, dx in ((-1, 0), (0, -1)))
        if interior:
            pick = (y, x)
            break
    if pick is None:
        pick = (order[0][1], order[0][2])
    tone[pick] = 4
    if len(xs) <= 4:
        # tiny gems: only one deep-shade pixel max, keep them readable
        pass
    return tone


def upscale(img: Image.Image, k: int) -> Image.Image:
    return img.resize((img.width * k, img.height * k), Image.NEAREST)
