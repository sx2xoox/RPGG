"""Menu background drawing kit (geometry + ink-panel vocabulary). Layouts live in menus.py.

Menu backgrounds (glyphs ``menu.bg.*``, font ``resona:menu``).

A menu background is one title-font glyph that covers the whole chest GUI. ``Menu.title`` renders
``Space(-8) + glyph + Space(-width + 8) + title`` and the container title is drawn at GUI (8, 6), so
with ascent 13 the glyph's top-left lands exactly on the GUI's top-left (see docs/ART.md §9).

Geometry (verified against 26.4 ``ContainerScreen`` / ``ChestMenu``), all in GUI pixels:

    width                176
    drawn height         18 * rows + 113  (vanilla blits rows*18+17 + 96)
    container slot i     well top-left (7 + 18 * (i % 9), 17 + 18 * (i // 9)), 18 x 18
    title text           (8, 6), colour from the plugin (white)
    "Inventory" label    (8, 18 * rows + 20), vanilla colour #404040, no shadow
    player inventory     wells from y = 18 * rows + 30 (3 rows), hotbar wells at y = 18 * rows + 88

Every background is fully opaque over the vanilla texture's opaque area so the vanilla grey never
shows. Layouts are declared in ``LAYOUTS`` with a small vocabulary (see ``Painter``) and documented
in docs/ART.md "메뉴 레이아웃".
"""
from __future__ import annotations

import math

import numpy as np

from .draw import Canvas, bevel_tones, gem_tones, parse_grid

W = 176


def height(rows: int) -> int:
    return 18 * rows + 113


def slot_xy(i: int) -> tuple[int, int]:
    """Top-left of the 18x18 well of container slot i."""
    return 7 + 18 * (i % 9), 17 + 18 * (i // 9)


# ---------------------------------------------------------------------------------------------- style
BODY = "ink.4"          # filler plate surface
BODY_LIT = "ink.5"      # plate bevel / lit lips
BODY_SHADE = "ink.3"    # plate bevel shade
BODY_DARK = "ink.2"     # recessed tray floor around wells
HEADER = "ink.2"        # title band
GOLD_LIT, GOLD_MID, GOLD_DIM = "gold.3", "gold.2", "gold.1"
WELL_SHADOW, WELL_SHADOW2, WELL_FLOOR, WELL_LIP, WELL_CORNER = "ink.0", "ink.1", "ink.2", "ink.5", "ink.4"

METAL = {
    "gold": ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"],
    "old_gold": ["gold.0", "gold.1", "gold.2", "gold.3", "gold.4"],
    "steel": ["steel.0", "steel.1", "steel.2", "steel.3", "ui.3"],
    "bronze": ["bronze.0", "bronze.1", "bronze.2", "bronze.3", "gold.5"],
    "crystal": ["cyan.1", "cyan.2", "cyan.3", "cyan.4", "cyan.5"],
    "xp": ["xp.0", "xp.1", "xp.2", "xp.3", "parch.5"],
    "hp": ["hp.0", "hp.1", "hp.2", "hp.3", "parch.5"],
    # carved ring (well convention: shade top-left, lit lip bottom-right) - an empty node seat that recedes
    "groove": ["ink.5", "ink.4", "ink.1", "ink.0", "ink.0"],
}
GEM = {
    "cyan": ["cyan.1", "cyan.2", "cyan.3", "cyan.4", "cyan.5"],
    "vio": ["vio.1", "vio.2", "vio.3", "vio.4", "vio.5"],
    "gold": ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"],
    "hp": ["hp.0", "hp.1", "hp.2", "hp.3", "parch.5"],
    "xp": ["xp.0", "xp.1", "xp.2", "xp.3", "parch.5"],
    "mp": ["mp.0", "mp.1", "mp.2", "mp.3", "parch.5"],
}


class Painter(Canvas):
    """Canvas with the RESONA ink-panel vocabulary."""

    def __init__(self, rows: int, pal):
        super().__init__(W, height(rows), pal)
        self.rows = rows
        self.inv_y = 18 * rows + 30

    # ------------------------------------------------------------------ primitives
    def bevel_rect(self, x0, y0, x1, y1, lit, dim, corner=None):
        """1 px rectangle line: top/left ``lit``, bottom/right ``dim`` (light from the top-left)."""
        self.hline(x0, x1, y0, lit)
        self.vline(x0, y0, y1, lit)
        self.hline(x0, x1, y1, dim)
        self.vline(x1, y0, y1, dim)
        if corner:
            self.px(x1, y0, corner)
            self.px(x0, y1, corner)

    def stamp(self, rows, x, y, keys):
        """Hand-placed pixel block. ``keys`` maps characters to palette refs; '.' is skipped."""
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != "." and ch != " ":
                    self.px(x + i, y + j, keys[ch])

    def diamond(self, cx, cy, r, metal="gold", gem=None, gr=1, outline=True):
        """Bevelled diamond plate (radius r) with an optional faceted gem (radius gr)."""
        size = 2 * r + 3
        yy, xx = np.mgrid[0:size, 0:size]
        d = np.abs(xx - (r + 1)) + np.abs(yy - (r + 1))
        plate = d <= r
        gm = (d <= gr) if gem else np.zeros_like(plate)
        mt = bevel_tones(plate & ~gm)
        gt = gem_tones(gm)
        ramp = METAL[metal]
        for j in range(size):
            for i in range(size):
                X, Y = cx - r - 1 + i, cy - r - 1 + j
                if gm[j, i]:
                    self.px(X, Y, GEM[gem][gt[j, i]])
                elif plate[j, i]:
                    self.px(X, Y, ramp[[0, 1, 2, 3][mt[j, i]]] if mt[j, i] >= 0 else ramp[2])
                elif outline and d[j, i] == r + 1:
                    self.px(X, Y, "ink.1")

    # ------------------------------------------------------------------ masks
    def deboss(self, mask, x, y, floor="ink.2", shadow="ink.1", lip=None):
        """Carves a symbol into the plate: shadowed top/left inner edge, lit lip below/right."""
        lip = lip or BODY_LIT
        m = np.asarray(mask, dtype=bool)
        h, w = m.shape
        pad = np.pad(m, 1)
        for j in range(-1, h + 1):
            for i in range(-1, w + 1):
                inside = pad[j + 1, i + 1]
                up, left = pad[j, i + 1], pad[j + 1, i]
                if inside:
                    self.px(x + i, y + j, shadow if (not up or not left) else floor)
                elif up or left:
                    self.px(x + i, y + j, lip)

    def inlay(self, mask, x, y, metal="gold", outline="ink.1"):
        """Raised metal symbol: directional bevel (light top-left) with an outline."""
        m = np.asarray(mask, dtype=bool)
        tone = bevel_tones(m)
        ramp = METAL[metal]
        h, w = m.shape
        if outline:
            pad = np.pad(m, 1)
            near = pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]
            for j in range(h):
                for i in range(w):
                    if near[j, i] and not m[j, i]:
                        self.px(x + i, y + j, outline)
            # outline also one pixel beyond the mask box
            for j in range(-1, h + 1):
                for i in range(-1, w + 1):
                    if 0 <= j < h and 0 <= i < w:
                        continue
                    jj, ii = min(max(j, 0), h - 1), min(max(i, 0), w - 1)
                    if m[jj, ii] and (abs(j - jj) + abs(i - ii)) == 1:
                        self.px(x + i, y + j, outline)
        for j in range(h):
            for i in range(w):
                if m[j, i]:
                    self.px(x + i, y + j, ramp[tone[j, i] + 1 if tone[j, i] < 3 else 3])

    def glyph(self, rows, x, y, mode="deboss", **kw):
        mask = np.array([[c not in ". " for c in r.ljust(max(len(q) for q in rows))] for r in rows])
        (self.deboss if mode == "deboss" else self.inlay)(mask, x, y, **kw)

    def center_glyph(self, rows, cx, cy, mode="deboss", **kw):
        h, w = len(rows), max(len(r) for r in rows)
        self.glyph(rows, cx - w // 2, cy - h // 2, mode, **kw)

    # ------------------------------------------------------------------ lines
    def groove_h(self, x0, x1, y):
        """Engraved horizontal line (dark cut + lit lip below)."""
        self.hline(x0, x1, y, "ink.2")
        self.hline(x0, x1, y + 1, BODY_LIT)

    def groove_v(self, x, y0, y1):
        self.vline(x, y0, y1, "ink.2")
        self.vline(x + 1, y0, y1, BODY_LIT)

    def gold_h(self, x0, x1, y):
        """Inlaid gold wire, 1 px, with ink edges above/below."""
        self.hline(x0, x1, y - 1, "ink.1")
        self.hline(x0, x1, y, GOLD_MID)
        self.hline(x0, x1, y + 1, "ink.1")

    def gold_v(self, x, y0, y1):
        self.vline(x - 1, y0, y1, "ink.1")
        self.vline(x, y0, y1, GOLD_MID)
        self.vline(x + 1, y0, y1, "ink.1")

    def arrow_right(self, x0, x1, cy):
        """Engraved channel arrow pointing right, 7 px tall head."""
        self.rect(x0, cy - 1, x1 - 4, cy + 1, "ink.2")
        self.hline(x0, x1 - 4, cy - 1, "ink.1")
        self.hline(x0, x1 - 4, cy + 2, BODY_LIT)
        for k in range(4):
            self.vline(x1 - 4 + k, cy - 3 + k, cy + 3 - k, "ink.2")
            self.px(x1 - 4 + k, cy - 3 + k, "ink.1")
            self.px(x1 - 4 + k, cy + 4 - k, BODY_LIT)
        self.px(x1, cy, "ink.1")
        self.px(x1 + 1, cy, BODY_LIT)

    # ------------------------------------------------------------------ sockets
    def seat(self, x, y, active=False, metal="gold"):
        """Raised button seat (18x18, chamfered) for button items."""
        ramp = METAL[metal]
        lit, mid, dim = (ramp[3], ramp[2], ramp[1]) if active else (ramp[2], ramp[1], ramp[0])
        inside = np.ones((18, 18), dtype=bool)
        for j in range(18):
            for i in range(18):
                if min(i + j, 17 - i + j, i + 17 - j, 34 - i - j) < 2:
                    inside[j, i] = False
        pad = np.pad(inside, 1)
        edge = inside & ~(pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:])
        pad2 = np.pad(inside & ~edge, 1)
        rim = (inside & ~edge) & ~(pad2[:-2, 1:-1] & pad2[2:, 1:-1] & pad2[1:-1, :-2] & pad2[1:-1, 2:])
        for j in range(18):
            for i in range(18):
                X, Y = x + i, y + j
                if not inside[j, i]:
                    continue
                if edge[j, i]:
                    self.px(X, Y, "ink.1")
                elif rim[j, i]:
                    s = i + j
                    self.px(X, Y, lit if s < 17 else (mid if s == 17 else dim))
                else:
                    up_rim = rim[j - 1, i] or edge[j - 1, i]
                    left_rim = rim[j, i - 1] or edge[j, i - 1]
                    self.px(X, Y, "ink.0" if (up_rim or left_rim) else "ink.1")
        if active:
            for i in range(4, 14):
                self.px(x + i, y + 15, "cyan.2")
            self.px(x + 3, y + 15, "cyan.1")
            self.px(x + 14, y + 15, "cyan.1")

    def seat_slot(self, i, **kw):
        self.seat(*slot_xy(i), **kw)

    def round_socket(self, x, y, gem_ring="gold", floor=("ink.1", "ink.2", "ink.0", "ink.1")):
        """Circular socket for talent nodes, gems and stars. ``floor`` = (shadow, base, inner rim, outline)."""
        cx = cy = 8.5
        ramp = METAL[gem_ring]
        for j in range(18):
            for i in range(18):
                d = math.hypot(i - cx, j - cy)
                X, Y = x + i, y + j
                if d > 9.2:
                    continue
                if d > 8.2:
                    self.px(X, Y, floor[3])
                elif d > 7.1:
                    ang = math.atan2(j - cy, i - cx)
                    lit = math.cos(ang + math.radians(135))
                    self.px(X, Y, ramp[3] if lit > 0.55 else ramp[2] if lit > -0.2 else ramp[1] if lit > -0.75 else ramp[0])
                elif d > 6.2:
                    self.px(X, Y, floor[2])
                else:
                    ang = math.atan2(j - cy, i - cx)
                    lit = math.cos(ang + math.radians(135))
                    self.px(X, Y, floor[0] if (lit > 0.3 and d > 4.5) else floor[1])

    def round_slot(self, i, **kw):
        self.round_socket(*slot_xy(i), **kw)

    def ornate(self, i, metal="gold", gem="cyan"):
        """Ornamental frame around a focus well (uses 3 px of the neighbouring filler cells)."""
        x, y = slot_xy(i)
        ramp = METAL[metal]
        self.bevel_rect(x - 3, y - 3, x + 20, y + 20, "ink.1", "ink.1")
        self.bevel_rect(x - 2, y - 2, x + 19, y + 19, ramp[2], ramp[0], corner=ramp[1])
        self.bevel_rect(x - 1, y - 1, x + 18, y + 18, ramp[3], ramp[1], corner=ramp[2])
        self.well(x, y)
        for cx, cy in ((x - 2, y - 2), (x + 19, y - 2), (x - 2, y + 19), (x + 19, y + 19)):
            self.diamond(cx, cy, 2, metal, gem if gem else None, 0)

    # ------------------------------------------------------------------ regions
    def plate(self, x0, y0, x1, y1, inner=True):
        """Raised plate (bevel lit top/left) with an engraved inner border."""
        self.rect(x0, y0, x1, y1, BODY)
        self.bevel_rect(x0, y0, x1, y1, BODY_LIT, BODY_SHADE)
        if inner and x1 - x0 > 8 and y1 - y0 > 8:
            self.bevel_rect(x0 + 2, y0 + 2, x1 - 2, y1 - 2, "ink.2", BODY_LIT)

    def parchment(self, x0, y0, x1, y1):
        """Parchment sheet with ink outline and lit/shaded edges."""
        self.rect(x0, y0, x1, y1, "parch.3")
        self.bevel_rect(x0, y0, x1, y1, "ink.1", "ink.1")
        self.bevel_rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, "parch.4", "parch.2", corner="parch.3")
        for xx, yy in ((x0, y0), (x1, y0), (x0, y1), (x1, y1)):
            self.a[yy, xx] = self.c(BODY)
        for xx, yy in ((x0 + 1, y0 + 1), (x1 - 1, y0 + 1), (x0 + 1, y1 - 1), (x1 - 1, y1 - 1)):
            self.px(xx, yy, "ink.1")

    def nav_bar(self, used):
        """Footer row (the last container row) as a recessed rail with button seats at ``used``.
        Kinds: "seat", "active" (current tab, cyan underline), "prev" / "next" (page seats: a dim chevron is
        engraved in the seat floor, so a menu with one page shows a readable "no page" state instead of an
        empty hole; the 16x16 arrow badge covers it when the page exists)."""
        r = self.rows - 1
        y = 17 + 18 * r
        self.rect(4, y, W - 5, y + 17, BODY)
        self.groove_h(4, W - 5, y + 8)
        for c in range(9):
            i = r * 9 + c
            if i in used:
                self.seat_slot(i, active=used[i] == "active")
                if used[i] in ("prev", "next"):
                    self.engraved_chevron(*slot_xy(i), left=used[i] == "prev")

    def engraved_chevron(self, x, y, left):
        """Dim chevron cut into a seat floor (18x18 seat at x, y): ink.0 cut with an ink.4 lit lower lip
        (light from the top-left), 4x7 px, centred on the seat floor."""
        cx, cy = x + 9, y + 8
        cut = set()
        for k in range(4):
            dx = k - 2 if left else 2 - k          # tip at k = 0
            cut.add((cx + dx - (0 if left else 1), cy - k))
            cut.add((cx + dx - (0 if left else 1), cy + k))
        for (px, py) in sorted(cut):
            self.px(px, py, "ink.0")
        for (px, py) in sorted(cut):
            if (px, py + 1) not in cut:
                self.px(px, py + 1, "ink.4")

    def trim_tray(self, x0, y0, x1, y1, metal="gold"):
        """Tray with a metal trim ring outside the recess (needs 2 px of free space around)."""
        ramp = METAL[metal]
        self.bevel_rect(x0 - 2, y0 - 2, x1 + 2, y1 + 2, "ink.1", "ink.1")
        self.bevel_rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, ramp[2], ramp[0], corner=ramp[1])
        self.tray(x0, y0, x1, y1)

    def well_tray(self, idx, metal=None):
        """Wells for every slot in idx inside one tray covering their bounding box."""
        xs = [slot_xy(i)[0] for i in idx]
        ys = [slot_xy(i)[1] for i in idx]
        x0, y0, x1, y1 = min(xs) - 1, min(ys) - 1, max(xs) + 18, max(ys) + 18
        if metal:
            self.trim_tray(x0, y0, x1, y1, metal)
        else:
            self.tray(x0, y0, x1, y1)
        self.slots(idx)

    def line(self, x0, y0, x1, y1, ref, skip=None):
        """Bresenham line; ``skip(x, y)`` -> True leaves a pixel untouched."""
        dx, dy = abs(x1 - x0), -abs(y1 - y0)
        sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
        err = dx + dy
        while True:
            if not (skip and skip(x0, y0)):
                self.px(x0, y0, ref)
            if x0 == x1 and y0 == y1:
                break
            e2 = 2 * err
            if e2 >= dy:
                err += dy
                x0 += sx
            if e2 <= dx:
                err += dx
                y0 += sy

    def banner(self, x0, x1, y0, y1, cloth, notch=5, embroider=True):
        """Hanging cloth banner: gold rod at y0, gold-trimmed edges, embroidered diamond chain in the
        side strips, swallow-tail bottom. ``cloth`` = (shade, base, lit) palette refs."""
        lo, mid, hi = cloth
        w = x1 - x0 + 1
        cx = (x0 + x1) / 2
        mask = np.zeros((self.h, self.w), dtype=bool)
        for y in range(y0 + 2, y1 + 1):
            depth = y1 - y
            for x in range(x0, x1 + 1):
                if depth < notch and abs(x + 0.5 - (cx + 0.5)) < (notch - depth) * (w / 2) / notch:
                    continue
                mask[y, x] = True
        tone = bevel_tones(mask)
        ys, xs = np.nonzero(mask)
        for y, x in zip(ys, xs):
            self.px(x, y, hi if tone[y, x] == 3 else (lo if tone[y, x] <= 1 else mid))
        # gold trim one pixel inside each vertical edge, following the tail
        for y in range(y0 + 3, y1 + 1):
            row = np.nonzero(mask[y, x0:x1 + 1])[0]
            if len(row) == 0:
                continue
            left, right = x0 + row[0] + 1, x0 + row[-1] - 1
            if y1 - y < notch:
                continue
            self.px(left + 1, y, "gold.2")
            self.px(right - 1, y, "gold.1")
        if embroider:
            for y in range(y0 + 8, y1 - notch - 2, 9):
                for xx in (x0 + 5, x1 - 5):
                    for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1)):
                        self.px(xx + dx, y + dy, hi)
                    self.px(xx, y, "gold.3")
        pad = np.pad(mask, 1)
        near = (pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]) & ~mask
        ys, xs = np.nonzero(near)
        for y, x in zip(ys, xs):
            if y >= y0 + 2:
                self.px(x, y, "ink.1")
        # gold rod with finials
        self.hline(x0 - 2, x1 + 2, y0, "ink.1")
        self.hline(x0 - 2, x1 + 2, y0 + 1, "gold.3")
        self.hline(x0 - 2, x1 + 2, y0 + 2, "gold.1")
        self.hline(x0 - 2, x1 + 2, y0 + 3, "ink.1")
        for fx in (x0 - 3, x1 + 3):
            self.diamond(fx, y0 + 1, 1, "gold")

    # ------------------------------------------------------------------ frame
    def frame(self):
        """Outer frame: ink outline, 1 px engraved gold line (lit top/left), ink.0 rim, raised plate."""
        h = self.h
        self.rect(0, 0, W - 1, h - 1, BODY)
        self.bevel_rect(0, 0, W - 1, h - 1, "ink.1", "ink.1")
        self.bevel_rect(1, 1, W - 2, h - 2, GOLD_LIT, GOLD_DIM, corner=GOLD_MID)
        self.bevel_rect(2, 2, W - 3, h - 3, "ink.0", "ink.0")
        self.bevel_rect(3, 3, W - 4, h - 4, BODY_LIT, BODY_SHADE)
        # vanilla-shaped corner chamfer (the same 3 pixels vanilla leaves transparent)
        for x, y in ((0, 0), (1, 0), (0, 1), (W - 1, 0), (W - 2, 0), (W - 1, 1),
                     (0, h - 1), (1, h - 1), (0, h - 2), (W - 1, h - 1), (W - 2, h - 1), (W - 1, h - 2)):
            self.a[y, x] = 0
        for x, y in ((1, 1), (W - 2, 1), (1, h - 2), (W - 2, h - 2)):
            self.px(x, y, "ink.1")

    def corners(self, gem="cyan"):
        """Gold corner brackets with a diamond gem stud on each corner."""
        h = self.h
        arm = 13
        for fx, fy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            # bracket arms run along the gold line (rows/cols 1..2), drawn in final orientation so the
            # light stays top-left
            for t in range(4, arm):
                x = t if not fx else W - 1 - t
                y = 1 if not fy else h - 2
                self.px(x, y, "ink.1")
                self.px(x, y + (1 if not fy else -1), GOLD_LIT if not fy else GOLD_MID)
                self.px(x, y + (2 if not fy else -2), "ink.1")
                x2 = 1 if not fx else W - 2
                y2 = t if not fy else h - 1 - t
                self.px(x2, y2, "ink.1")
                self.px(x2 + (1 if not fx else -1), y2, GOLD_LIT if not fx else GOLD_MID)
                self.px(x2 + (2 if not fx else -2), y2, "ink.1")
            # arm terminals: small lozenge tips
            tx = arm if not fx else W - 1 - arm
            ty = 2 if not fy else h - 3
            self.px(tx, ty, "ink.1")
            tx2 = 2 if not fx else W - 3
            ty2 = arm if not fy else h - 1 - arm
            self.px(tx2, ty2, "ink.1")
            cx = 3 if not fx else W - 4
            cy = 3 if not fy else h - 4
            self.diamond(cx, cy, 3, "gold", gem, 1)

    def header(self):
        """Title band: a darker recess behind the title text (rows 4..14) with a gold hairline below."""
        self.rect(4, 4, W - 5, 14, HEADER)
        self.hline(4, W - 5, 4, "ink.1")
        self.hline(4, W - 5, 15, "ink.0")

    def tray(self, x0, y0, x1, y1):
        """Recessed tray (inclusive outer rect). The 1 px rim: top/left shadow, bottom/right lit lip."""
        self.rect(x0, y0, x1, y1, BODY_DARK)
        self.bevel_rect(x0, y0, x1, y1, "ink.1", BODY_LIT)

    def slot_tray(self, i0, cols, rows):
        x, y = slot_xy(i0)
        self.tray(x - 1, y - 1, x + 18 * cols, y + 18 * rows)

    # ------------------------------------------------------------------ slots
    def well(self, x, y):
        """Recessed 18x18 item well (top-left at x, y)."""
        self.rect(x + 1, y + 1, x + 16, y + 16, WELL_FLOOR)
        self.hline(x, x + 16, y, WELL_SHADOW)
        self.vline(x, y, y + 16, WELL_SHADOW)
        self.hline(x + 1, x + 16, y + 1, WELL_SHADOW2)
        self.vline(x + 1, y + 1, y + 16, WELL_SHADOW2)
        self.hline(x + 1, x + 17, y + 17, WELL_LIP)
        self.vline(x + 17, y + 1, y + 17, WELL_LIP)
        self.px(x + 17, y, WELL_CORNER)
        self.px(x, y + 17, WELL_CORNER)

    def slot(self, i):
        self.well(*slot_xy(i))

    def slots(self, idx):
        for i in idx:
            self.slot(i)

    # ------------------------------------------------------------------ player inventory
    def separator(self):
        """Band between the container and the player inventory, with the label plate."""
        y0 = 18 * self.rows + 17     # first row below the container wells
        self.name_plate(5, y0 + 2, 60)
        # engraved rule from the plate to the right edge
        mid = y0 + 6
        self.hline(68, W - 6, mid, "ink.1")
        self.hline(68, W - 6, mid + 1, BODY_LIT)
        self.diamond(W - 9, mid, 2, "gold")

    def name_plate(self, x, y, w):
        """Brass plate, 10 px tall, behind dark vanilla label text (text rows y+1..y+8).
        Outline is shared with the surroundings: ink.1 above, tray rim below."""
        x1 = x + w - 1
        self.rect(x, y, x1, y + 9, "gold.3")
        self.hline(x + 1, x1 - 1, y, "gold.4")
        self.vline(x, y, y + 8, "gold.4")
        self.hline(x + 1, x1, y + 9, "gold.2")
        self.vline(x1, y + 1, y + 9, "gold.2")
        self.px(x, y + 9, "gold.3")
        self.px(x1, y, "gold.3")
        self.hline(x, x1, y - 1, "ink.1")
        self.hline(x, x1, y + 10, "ink.1")
        self.vline(x - 1, y, y + 9, "ink.1")
        self.vline(x1 + 1, y, y + 9, "ink.1")
        # pointed right end
        for j in range(10):
            n = int(4.5 - abs(j - 4.5))      # 0..4 extra pixels to the right on this row
            for k in range(n):
                self.px(x1 + 1 + k, y + j, "gold.3" if j < 5 else "gold.2")
            self.px(x1 + 1 + n, y + j, "ink.1")
        self.px(x1 + 1, y, "gold.4")

    def player_inventory(self):
        y = self.inv_y
        self.tray(6, y - 1, W - 7, y + 54)
        self.tray(6, y + 57, W - 7, y + 76)
        for r in range(3):
            for c in range(9):
                self.well(7 + 18 * c, y + 18 * r)
        for c in range(9):
            self.well(7 + 18 * c, y + 58)


