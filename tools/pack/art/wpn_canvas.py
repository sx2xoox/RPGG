"""Tiny pixel-art canvas used by the weapon authoring scripts (weapons batch A).

Drawings are made of palette keys on a 16x16 (or any size) grid. Geometry helpers work in the
diagonal frame used by every Minecraft hand-held item: ``d = x - y`` runs along the blade (grip at the
bottom-left, tip at the top-right) and ``t = x + y`` runs across it (small t = upper-left edge, which
faces the top-left light; large t = lower-right edge, in shadow).

``Canvas.sprite_yaml()`` writes the palette-indexed text sprite consumed by tools/pack/build.py; the
YAML is the shipped source, this module only helps place pixels consistently.
"""
from __future__ import annotations

OUTLINE = "o"


class Canvas:
    def __init__(self, keys: dict, w: int = 16, h: int = 16):
        self.w, self.h = w, h
        self.keys = dict(keys)
        self.keys.setdefault(OUTLINE, "ink.1")
        self.px = [[None] * w for _ in range(h)]
        self.no_outline = set()      # pixels that must stay transparent
        self.force_outline = set()   # pixels that get an outline even without a filled neighbour

    # ---------------------------------------------------------------- basic
    def inside(self, x, y):
        return 0 <= x < self.w and 0 <= y < self.h

    def set(self, x, y, k):
        if self.inside(x, y):
            self.px[y][x] = k

    def get(self, x, y):
        return self.px[y][x] if self.inside(x, y) else None

    def clear(self, x, y):
        self.set(x, y, None)

    def paint(self, rows: list[str], x0: int = 0, y0: int = 0):
        """Stamps a hand-drawn block; '.' leaves the pixel untouched, '_' clears it, '*' forces outline."""
        for dy, row in enumerate(rows):
            for dx, ch in enumerate(row):
                x, y = x0 + dx, y0 + dy
                if ch == ".":
                    continue
                if ch == "_":
                    self.clear(x, y)
                    self.no_outline.add((x, y))
                elif ch == "*":
                    self.force_outline.add((x, y))
                else:
                    self.set(x, y, ch)

    def diag(self, d0, d1, t0, t1, key):
        """Fills every pixel with d0 <= x-y <= d1 and t0 <= x+y <= t1. key may be a callable (d, t) -> key."""
        for y in range(self.h):
            for x in range(self.w):
                d, t = x - y, x + y
                if d0 <= d <= d1 and t0 <= t <= t1:
                    k = key(d, t) if callable(key) else key
                    if k is not None:
                        self.set(x, y, k)

    def line(self, x0, y0, x1, y1, key):
        """Bresenham line (inclusive)."""
        dx, dy = abs(x1 - x0), -abs(y1 - y0)
        sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
        err = dx + dy
        while True:
            self.set(x0, y0, key)
            if x0 == x1 and y0 == y1:
                break
            e2 = 2 * err
            if e2 >= dy:
                err += dy
                x0 += sx
            if e2 <= dx:
                err += dx
                y0 += sy

    def pts(self, pts, key):
        for x, y in pts:
            self.set(x, y, key)

    def recolor(self, src, dst, region=None):
        for y in range(self.h):
            for x in range(self.w):
                if self.px[y][x] == src and (region is None or region(x, y)):
                    self.px[y][x] = dst

    def copy(self):
        c = Canvas(self.keys, self.w, self.h)
        c.px = [row[:] for row in self.px]
        c.no_outline = set(self.no_outline)
        c.force_outline = set(self.force_outline)
        return c

    def overlay(self, other: "Canvas", dx=0, dy=0):
        for y in range(other.h):
            for x in range(other.w):
                k = other.px[y][x]
                if k is not None:
                    self.set(x + dx, y + dy, k)
        self.keys.update(other.keys)

    # ---------------------------------------------------------------- outline
    def outlined(self, diagonal_corners: bool = False) -> "Canvas":
        """Returns a copy with a 1px ink.1 outline around every filled pixel (4-neighbour)."""
        c = self.copy()
        for y in range(self.h):
            for x in range(self.w):
                if self.px[y][x] is not None or (x, y) in self.no_outline:
                    continue
                nb = [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]
                if diagonal_corners:
                    nb += [(x + 1, y + 1), (x - 1, y - 1), (x + 1, y - 1), (x - 1, y + 1)]
                if (x, y) in self.force_outline or any(
                        self.get(*p) not in (None, OUTLINE) for p in nb):
                    c.px[y][x] = OUTLINE
        return c

    # ---------------------------------------------------------------- export
    def rows(self) -> list[str]:
        return ["".join(k if k else "." for k in row) for row in self.px]

    def sprite_yaml(self, comment: str) -> str:
        used = {k for row in self.px for k in row if k}
        keys = {k: v for k, v in self.keys.items() if k in used}
        out = [f"# {line}" for line in comment.strip().splitlines()]
        out.append("# Generated by tools/pack/art/weapons_a.py (hand-placed parts); edit there and re-run.")
        out.append("keys:")
        for k in sorted(keys, key=lambda s: (not s.isalpha(), s.lower(), s)):
            out.append(f'  "{k}": {keys[k]}')
        out.append("pixels: |")
        for r in self.rows():
            out.append("  " + r)
        return "\n".join(out) + "\n"
