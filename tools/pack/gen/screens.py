"""Screen framework art (gg.resona.ui.screen): panel frames, title flourishes, plates, cards, crests.

Glyphs are declared in resourcepack/glyphs/screen.yml (single pieces) and screen_rows.yml (pieces that
sit on a slot row, with variants ``@r1..@r5`` shifted 18 px per row). Asset names are listed in
docs/modules/screen.md; keep them stable (the plugin refers to them by name, see ``Art.java``).

Coordinates below are GUI pixels relative to the chest's top-left (x 0..175), like the plugin's
``Grid``. Panels are 304 px wide (chest x -64..239) and split into two 152 px halves ``.l`` / ``.r``
because the client's glyph atlas pages are 256 px wide.

Panels (docs/ART.md §6 ink-panel vocabulary, one motif place per screen: the title flourish with the
resonance arcs; the rail medallion is the second):

* ``frame.full``             chest 6 rows, covers the player inventory (limbo screens: inventories are
                             empty). Header lintel y 4..15 + gold hairline 16, content tray 17..124,
                             ornamental rail 125..138 whose left slate inlay swallows the vanilla
                             "Inventory" label (#404040 at (8, 128), see LABEL_INK), lower text tray 139..217.
* ``frame.inventory``        wide upper panel (y 0..130) over a standard 176 px inventory section with
                             the brass label plate; for screens shown in the world.
* ``frame.input``            anvil (176x166) covering its inventory: transparent hole where the anvil's
                             name field is drawn (59..168, 20..35), wells for its three slots, rail at
                             y 70..81 swallowing the label (at (8, 72)), lower text tray.
* ``frame.input_inventory``  anvil with the player inventory visible.

The anvil's name field sprite (``container/anvil/text_field[_disabled]``) is re-skinned in ink so the
typed text sits in a dark recess.
"""
from __future__ import annotations

import math

import numpy as np
import yaml
from PIL import Image

from . import screen_crests
from .draw import Canvas, bevel_tones, gem_tones
from .menu_kit import BODY, BODY_LIT, BODY_SHADE, BODY_DARK, METAL, Painter

OX = 64                      # chest x 0 -> panel canvas x 64
PW = 304
HALF = 152
CHEST_H = 222                # 6-row chest
ANVIL_H = 166
TRAY = "ink.2"               # content tray floor (text panels)
LINTEL = "ink.1"             # header floor (title text)


def mk(w: int, h: int, pal) -> Painter:
    p = Painter(1, pal)
    p.a = np.zeros((h, w, 4), dtype=np.uint8)
    p.w, p.h = w, h
    return p


def erode(m: np.ndarray) -> np.ndarray:
    p = np.pad(m, 1)
    return m & p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:]


def chamfer(m: np.ndarray, n: int = 2):
    """Cuts the convex corners of a mask by a diagonal of n pixels (vanilla-like rounded corners)."""
    h, w = m.shape
    out = m.copy()
    for y in range(h):
        for x in range(w):
            if not m[y, x]:
                continue
            for dx, dy in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
                ax = 0
                while ax <= n and 0 <= x + dx * (ax + 1) < w and m[y, x + dx * (ax + 1)]:
                    ax += 1
                ay = 0
                while ay <= n and 0 <= y + dy * (ay + 1) < h and m[y + dy * (ay + 1), x]:
                    ay += 1
                if ax + ay < n:
                    xx, yy = x + dx * (ax + 1), y + dy * (ay + 1)
                    if not (0 <= xx < w and 0 <= yy < h) or not m[yy, xx]:
                        out[y, x] = False
    return out


def paint_rings(cv: Canvas, mask: np.ndarray, tones):
    """Concentric rings inside ``mask``; ``tones[k]`` = (lit, dim, mid) for ring k (light top-left).
    The rest is filled with the last ring's mid tone."""
    lv = [mask]
    for _ in range(len(tones)):
        lv.append(erode(lv[-1]))
    h, w = mask.shape
    for k, (lit, dim, mid) in enumerate(tones):
        ring = lv[k] & ~lv[k + 1]
        level = lv[k]
        ys, xs = np.nonzero(ring)
        for y, x in zip(ys, xs):
            up = y == 0 or not level[y - 1, x]
            left = x == 0 or not level[y, x - 1]
            down = y == h - 1 or not level[y + 1, x]
            right = x == w - 1 or not level[y, x + 1]
            ul, dr = (up or left), (down or right)
            cv.px(x, y, mid if (ul and dr) else (lit if ul else dim))
    ys, xs = np.nonzero(lv[-1])
    for y, x in zip(ys, xs):
        cv.px(x, y, tones[-1][2])
    return lv


FRAME_TONES = (
    ("ink.1", "ink.1", "ink.1"),
    ("gold.3", "gold.1", "gold.2"),
    ("ink.0", "ink.0", "ink.0"),
    (BODY_LIT, BODY_SHADE, BODY),
    (BODY, BODY, BODY),
)


def paint_frame(cv: Canvas, mask: np.ndarray):
    """Ink outline, engraved gold line (lit top/left), ink rim and a bevelled plate inside ``mask``."""
    paint_rings(cv, mask, FRAME_TONES)


# ------------------------------------------------------------------------------------------ ornaments
def corner_filigree(p: Painter, x, y, fx, fy, arm=22, gem="cyan"):
    """Gold corner bracket over the frame's gold line: 2 px arms with lozenge terminals and a gem stud. (x, y) = outer corner pixel, fx/fy = 1 for right/bottom corners.
    Drawn in final orientation so the light stays top-left."""
    sx, sy = (-1 if fx else 1), (-1 if fy else 1)
    top_lit = not fy          # horizontal arm on the top edge is lit, bottom edge is shaded
    left_lit = not fx
    for t in range(3, arm):
        X = x + sx * t
        # horizontal arm: rows 1..2 from the edge
        p.px(X, y + sy * 0, "ink.1")
        p.px(X, y + sy * 1, "gold.4" if top_lit else "gold.2")
        p.px(X, y + sy * 2, "gold.2" if top_lit else "gold.1")
        p.px(X, y + sy * 3, "ink.1")
        Y = y + sy * t
        p.px(x + sx * 0, Y, "ink.1")
        p.px(x + sx * 1, Y, "gold.4" if left_lit else "gold.2")
        p.px(x + sx * 2, Y, "gold.2" if left_lit else "gold.1")
        p.px(x + sx * 3, Y, "ink.1")
    # lozenge terminals at the arm ends
    p.diamond(x + sx * arm, y + sy * 2 - (1 if fy else 0) + (0 if fy else -1) + 1, 1, "gold")
    p.diamond(x + sx * 2 - (1 if fx else 0) + (0 if fx else -1) + 1, y + sy * arm, 1, "gold")
    p.diamond(x + sx * 3, y + sy * 3, 3, "gold", gem, 1)


def frame_corners(p: Painter, w, h, gem="cyan", arm=22):
    corner_filigree(p, 0, 0, 0, 0, arm, gem)
    corner_filigree(p, w - 1, 0, 1, 0, arm, gem)
    corner_filigree(p, 0, h - 1, 0, 1, arm, gem)
    corner_filigree(p, w - 1, h - 1, 1, 1, arm, gem)


def tray(p: Painter, x0, y0, x1, y1, floor=TRAY):
    """Recessed tray: shadow rim top/left (two tones), lit lip bottom/right."""
    p.rect(x0, y0, x1, y1, floor)
    p.hline(x0, x1, y0, "ink.0")
    p.vline(x0, y0, y1, "ink.0")
    p.hline(x0 + 1, x1 - 1, y0 + 1, "ink.1")
    p.vline(x0 + 1, y0 + 1, y1 - 1, "ink.1")
    p.hline(x0 + 1, x1, y1, BODY_LIT)
    p.vline(x1, y0 + 1, y1, BODY_LIT)


def lintel(p: Painter, x0, x1):
    """Header band y 4..15 (title text 5..15) with an engraved gold hairline at y 16."""
    p.rect(x0, 4, x1, 15, LINTEL)
    p.hline(x0, x1, 3, "ink.0")
    p.hline(x0 + 1, x1 - 1, 16, "gold.1")
    p.px(x0, 16, "ink.1")
    p.px(x1, 16, "ink.1")
    for cx in (x0 + 3, x1 - 3):
        p.px(cx, 16, "gold.2")


def wire(p: Painter, x0, x1, y, lit=True):
    """Inlaid gold wire on a dark band: 1 px gold with a darker under-line."""
    p.hline(x0, x1, y, "gold.3" if lit else "gold.2")
    p.hline(x0, x1, y + 1, "gold.1")


# The vanilla container label "Inventory" is drawn by the client at a fixed spot with ARGB 0xFF404040 and no
# shadow (AbstractContainerScreen.extractLabels). On panels that cover the player inventory it labels nothing,
# so the rail swallows it: the label lands on a slate inlay whose face is exactly that colour, which makes
# the text invisible in every client language (no lang override needed, other GUIs keep their label).
LABEL_INK = "label.0"          # #404040, palette.yml core.label
SLATE_SHADE = "ash.1"
SLATE_LIT = "ash.2"
LABEL_ROOM = 56              # slate face from chest x 5 to 60 (+ 4 px point): en "Inventory" ends at 57


def cartouche_mask(w, h=10, point_right=True):
    """Face of a pointed cartouche: w px body plus a 4 px point (same outline as the brass name plate)."""
    m = np.zeros((h, w + 5), dtype=bool)
    m[:, :w] = True
    for j in range(h):
        n = int((h - 1) / 2 - abs(j - (h - 1) / 2))      # 0..4 extra pixels on this row
        m[j, w:w + n] = True
    return m if point_right else m[:, ::-1]


def slate(p: Painter, x, y, w, point_right=True):
    """Slate cartouche in a gold rim: body w px from x (rows y..y+9) plus a 4 px point toward the centre.
    The face is flat LABEL_INK so the vanilla label vanishes into it; the rim is lit top/left."""
    m = cartouche_mask(w, 10, point_right)
    h, mw = m.shape
    x0 = x if point_right else x - (mw - w)
    pm = np.pad(m, 1)
    grown = pm.copy()
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            grown |= np.roll(np.roll(pm, dy, 0), dx, 1)
    ring = grown & ~pm
    face_below = np.roll(pm, -1, 0)          # face pixel directly below
    face_right = np.roll(pm, -1, 1)          # face pixel directly right
    for j, i in zip(*np.nonzero(ring)):
        p.px(x0 - 1 + i, y - 1 + j, "gold.3" if (face_below[j, i] or face_right[j, i]) else "gold.1")
    for j, i in zip(*np.nonzero(pm)):
        # face rows y+1..y+8 carry the label glyphs and stay flat; the first row is in shade, the last lit
        tone = SLATE_SHADE if j == 1 else SLATE_LIT if j == h else LABEL_INK
        if i == 1 or (j > 1 and not pm[j, i - 1]):
            tone = SLATE_SHADE if j < h else tone
        p.px(x0 - 1 + i, y - 1 + j, tone)


def rail(p: Painter, x0, x1, y0, y1, label_y, medallion=True):
    """Ornamental band between the upper panel and the lower one, on panels that hide the player
    inventory: two slate inlays (the left one swallows the vanilla label, text rows label_y..label_y+8,
    see LABEL_INK) joined by gold wire, centre medallion, end studs."""
    p.rect(x0, y0, x1, y1, "ink.3")
    p.hline(x0, x1, y0, "ink.0")
    p.hline(x0, x1, y0 + 1, BODY_LIT)
    p.hline(x0, x1, y1 - 1, "ink.2")
    p.hline(x0, x1, y1, "ink.0")
    mid = (y0 + y1) // 2
    cx = PW // 2
    sy = label_y - 1
    lx0 = OX + 5                                        # chest x 5..60, point to 64
    lx1 = lx0 + LABEL_ROOM + 4
    rx1 = PW - 1 - lx0                                  # mirrored, pointing left
    rx0 = PW - 1 - lx1
    slate(p, lx0, sy, LABEL_ROOM, True)
    slate(p, rx1 - LABEL_ROOM + 1, sy, LABEL_ROOM, False)
    wire(p, x0 + 9, lx0 - 4, mid)
    wire(p, rx1 + 4, x1 - 9, mid)
    if medallion:
        wire(p, lx1 + 3, cx - 8, mid)
        wire(p, cx + 7, rx0 - 3, mid)
        p.diamond(cx, mid, 4, "gold", "cyan", 2)
    else:
        wire(p, lx1 + 3, rx0 - 3, mid)
    for ex in (x0 + 5, x1 - 5):
        p.diamond(ex, mid, 2, "gold", "cyan", 0)


def wells_inventory(p: Painter, y):
    """Player inventory section (3 rows + hotbar) at chest y, centre 176 px."""
    p.tray(OX + 6, y - 1, OX + 169, y + 54)
    p.tray(OX + 6, y + 57, OX + 169, y + 76)
    for r in range(3):
        for c in range(9):
            p.well(OX + 7 + 18 * c, y + 18 * r)
    for c in range(9):
        p.well(OX + 7 + 18 * c, y + 58)


def label_plate(p: Painter, y):
    """Brass plate behind the vanilla inventory label (text rows y+1..y+8) and an engraved rule."""
    p.name_plate(OX + 5, y, 60)
    mid = y + 4
    p.hline(OX + 72, OX + 165, mid, "ink.1")
    p.hline(OX + 72, OX + 165, mid + 1, BODY_LIT)
    p.diamond(OX + 167, mid, 2, "gold", "cyan", 0)


def split(img: Image.Image):
    return img.crop((0, 0, HALF, img.height)), img.crop((HALF, 0, PW, img.height))


# ------------------------------------------------------------------------------------------ panels
def frame_full(pal) -> Image.Image:
    p = mk(PW, CHEST_H, pal)
    m = chamfer(np.ones((CHEST_H, PW), dtype=bool))
    paint_frame(p, m)
    lintel(p, 4, PW - 5)
    tray(p, 4, 17, PW - 5, 124)           # content: rows 0..5 (y 17..124)
    rail(p, 4, PW - 5, 125, 138, 128)
    tray(p, 4, 139, PW - 5, 217)          # lower text (tops 142..202)
    frame_corners(p, PW, CHEST_H)
    p.diamond(PW // 2, CHEST_H - 2, 2, "gold", "cyan", 0)
    return p.image()


def frame_inventory(pal) -> Image.Image:
    p = mk(PW, CHEST_H, pal)
    m = np.zeros((CHEST_H, PW), dtype=bool)
    m[0:131, :] = True
    m[:, OX:OX + 176] = True
    m = chamfer(m)
    paint_frame(p, m)
    lintel(p, 4, PW - 5)
    tray(p, 4, 17, PW - 5, 124)
    label_plate(p, 127)
    wells_inventory(p, 138)
    frame_corners(p, PW, 131)
    for x in (OX + 3, OX + 172):
        p.diamond(x, CHEST_H - 4, 2, "gold")
    return p.image()


FIELD = (59, 20, 168, 35)    # anvil name field (text_field sprite 110x16)
ANVIL_SLOTS = ((26, 46), (75, 46), (133, 46))


def ornate_at(p: Painter, X, Y, gem="cyan"):
    p.bevel_rect(X - 3, Y - 3, X + 20, Y + 20, "ink.1", "ink.1")
    p.bevel_rect(X - 2, Y - 2, X + 19, Y + 19, "gold.3", "gold.1", corner="gold.2")
    p.bevel_rect(X - 1, Y - 1, X + 18, Y + 18, "gold.2", "gold.0", corner="gold.1")
    p.well(X, Y)
    for cx, cy in ((X - 2, Y - 2), (X + 19, Y - 2), (X - 2, Y + 19), (X + 19, Y + 19)):
        p.diamond(cx, cy, 2, "gold", gem, 0)


def anvil_top(p: Painter, full: bool):
    lintel(p, 4, PW - 5)
    bottom = 69 if full else 68
    tray(p, 4, 17, PW - 5, bottom)
    fx0, fy0, fx1, fy1 = FIELD
    x0, x1 = OX + fx0, OX + fx1
    # gold ring around the field with corner studs
    p.bevel_rect(x0 - 3, fy0 - 3, x1 + 3, fy1 + 3, "ink.1", "ink.1")
    p.bevel_rect(x0 - 2, fy0 - 2, x1 + 2, fy1 + 2, "gold.3", "gold.1", corner="gold.2")
    p.bevel_rect(x0 - 1, fy0 - 1, x1 + 1, fy1 + 1, "gold.2", "gold.0", corner="gold.1")
    for cx in (x0 - 2, x1 + 2):
        p.diamond(cx, (fy0 + fy1) // 2, 2, "gold", "cyan", 0)
    sx, sy = ANVIL_SLOTS[0]
    ornate_at(p, OX + sx, sy)
    p.seat(OX + ANVIL_SLOTS[1][0], ANVIL_SLOTS[1][1])
    p.seat(OX + ANVIL_SLOTS[2][0], ANVIL_SLOTS[2][1], active=True)
    cy = 46 + 9
    p.groove_h(OX + 50, OX + 72, cy)
    p.arrow_right(OX + 96, OX + 129, cy)
    p.a[fy0:fy1 + 1, x0:x1 + 1] = 0


def frame_input(pal) -> Image.Image:
    p = mk(PW, ANVIL_H, pal)
    m = chamfer(np.ones((ANVIL_H, PW), dtype=bool))
    paint_frame(p, m)
    rail(p, 4, PW - 5, 70, 81, 72, medallion=True)
    tray(p, 4, 82, PW - 5, ANVIL_H - 5)
    frame_corners(p, PW, ANVIL_H)
    p.diamond(PW // 2, ANVIL_H - 2, 2, "gold", "cyan", 0)
    anvil_top(p, True)
    return p.image()


def frame_input_inventory(pal) -> Image.Image:
    p = mk(PW, ANVIL_H, pal)
    m = np.zeros((ANVIL_H, PW), dtype=bool)
    m[0:75, :] = True
    m[:, OX:OX + 176] = True
    m = chamfer(m)
    paint_frame(p, m)
    label_plate(p, 71)
    wells_inventory(p, 84)
    frame_corners(p, PW, 75)
    anvil_top(p, False)
    return p.image()


# ------------------------------------------------------------------------------------------ title
FLOURISH_W = 46
FLOURISH_SHORT_W = 16
FLOURISH_H = 12              # y 4..15 (header floor)


def flourish(pal, long: bool, left: bool):
    """Title ornament beside the heading: a gem stud next to the text, then (long variant) a gold wire
    that tapers from 2 px to 1 px with a small lozenge and a gem terminal. Drawn for the right side and
    mirrored for the left, with the wire's lit line kept on top (light from the top-left)."""
    w = FLOURISH_W if long else FLOURISH_SHORT_W
    p = mk(w, FLOURISH_H, pal)
    cy = 6                      # text centre (title glyph rows 5..15 -> local 1..11)

    def X(i):
        return (w - 1 - i) if left else i

    p.diamond(X(3), cy, 3, "gold", "cyan", 1)
    if long:
        for i in range(7, w - 5):
            p.px(X(i), cy, "gold.3")
            if i < 22:
                p.px(X(i), cy + 1, "gold.1")
        p.diamond(X(22), cy, 1, "gold")
        p.diamond(X(w - 3), cy, 2, "gold", "cyan", 0)
    else:
        for i in range(7, w - 3):
            p.px(X(i), cy, "gold.3")
            p.px(X(i), cy + 1, "gold.1")
        p.diamond(X(w - 2), cy, 1, "gold")
    return p.image()


# ------------------------------------------------------------------------------------------ pieces
def well(pal):
    p = mk(18, 18, pal)
    p.well(0, 0)
    return p.image()


def seat(pal, active):
    p = mk(18, 18, pal)
    p.seat(0, 0, active=active)
    return p.image()


def ornate(pal):
    """28x28 focus frame; the well is at (5, 5) -> draw at slotX - 5."""
    p = mk(28, 28, pal)
    ornate_at(p, 5, 5)
    return p.image()


def plate_mask(w, h, cut=2):
    m = np.ones((h, w), dtype=bool)
    for j in range(h):
        for i in range(w):
            if min(i + j, w - 1 - i + j, i + h - 1 - j, (w - 1 - i) + (h - 1 - j)) < cut:
                m[j, i] = False
    return m


def raised_plate(p: Painter, x, y, w, h, lit, mid, dim, face, face_lit, cut=2):
    m = plate_mask(w, h, cut)
    e1 = erode(m)
    e2 = erode(e1)
    for j in range(h):
        for i in range(w):
            if not m[j, i]:
                continue
            X, Y = x + i, y + j
            if not e1[j, i]:
                p.px(X, Y, "ink.1")
            elif not e2[j, i]:
                up = not e1[j - 1, i] if j > 0 else True
                left = not e1[j, i - 1] if i > 0 else True
                down = not e1[j + 1, i] if j < h - 1 else True
                right = not e1[j, i + 1] if i < w - 1 else True
                ul, dr = up or left, down or right
                p.px(X, Y, mid if (ul and dr) else (lit if ul else dim))
            else:
                p.px(X, Y, face)
    if face_lit:
        for i in range(3, w - 3):
            if e2[2, i]:
                p.px(x + i, y + 2, face_lit)


BUTTON_STYLES = {
    # rim lit / mid / dim, face, face lit line, underline (end, line), stud metal, stud gem
    "": ("gold.2", "gold.1", "gold.0", "ink.3", "ink.4", None, "gold", None),
    "primary": ("gold.4", "gold.3", "gold.1", "ink.3", "ink.5", ("cyan.2", "cyan.3"), "gold", "cyan"),
    "danger": ("hp.3", "hp.2", "hp.0", "ink.2", "ink.3", ("hp.0", "hp.1"), "hp", None),
    "disabled": ("ink.5", "ink.4", "ink.3", "ink.2", None, None, None, None),
}


def button(pal, cells, style):
    w = 18 * cells
    p = mk(w, 18, pal)
    lit, mid, dim, face, face_lit, under, stud, gem = BUTTON_STYLES[style]
    raised_plate(p, 0, 0, w, 18, lit, mid, dim, face, face_lit)
    if under:
        a, b = under
        p.hline(7, w - 8, 15, b)
        p.px(6, 15, a)
        p.px(w - 7, 15, a)
    if stud:
        for cx in (5, w - 6):
            p.diamond(cx, 8, 1, stud, None)
            if gem:
                p.px(cx, 8, f"{gem}.4")
    return p.image()


OPTION_W = 164               # chest x 6..169


def option(pal, selected):
    """Choice bar: icon well (slot column 0), label plate, engraved chevron at the right end."""
    p = mk(OPTION_W, 18, pal)
    if selected:
        raised_plate(p, 0, 0, OPTION_W, 18, "gold.3", "gold.2", "gold.1", "ink.3", "ink.5")
        p.hline(22, OPTION_W - 8, 15, "cyan.2")
    else:
        raised_plate(p, 0, 0, OPTION_W, 18, "ink.6", "ink.5", "ink.2", "ink.3", "ink.4")
    p.well(1, 0)
    # chevron marker
    cx = OPTION_W - 8
    for k in range(4):
        p.px(cx - 2 + k, 9 - 3 + k, "gold.3")
        p.px(cx - 2 + k, 9 + 3 - k, "gold.2")
    p.px(cx + 1, 9, "gold.3")
    return p.image()


CHOICE_W = 82                # icon well + label plate + marker (4 slot cells + 10 px of the gap)


def choice(pal, selected):
    """Pick plate (e.g. starting weapon): icon well in the first cell, label plate over three cells
    (label x 21..78), a jewel in the top-right rim (cyan when selected, empty steel otherwise)."""
    p = mk(CHOICE_W, 18, pal)
    if selected:
        raised_plate(p, 0, 0, CHOICE_W, 18, "gold.4", "gold.3", "gold.1", "ink.3", "ink.5")
        p.hline(21, CHOICE_W - 5, 15, "cyan.3")
        p.px(20, 15, "cyan.2")
        p.px(CHOICE_W - 4, 15, "cyan.2")
    else:
        raised_plate(p, 0, 0, CHOICE_W, 18, "ink.6", "ink.5", "ink.2", "ink.3", "ink.4")
    p.well(0, 0)
    # marker jewel set into the top-right rim (clear of the label rows 5..13)
    cx, cy = CHOICE_W - 6, 2
    if selected:
        p.diamond(cx, cy, 2, "gold", "cyan", 1)
    else:
        p.diamond(cx, cy, 2, "steel", None)
        p.px(cx, cy, "ink.2")
    return p.image()


CARD_W = 145                 # chest x -58..86 (left) / 90..234 (right), symmetric about x 88
CARD_H = 36
CREST_BAY = 35               # crest bay (incl. its separator) at the card's inner end


def card(pal, side, selected=False):
    """Class card over two slot rows. Left card: text toward the outer (left) end, crest bay at the inner
    end (crest at chest x 52..83); the right card mirrors it (crest at 93..124). ``selected`` (character
    select): gold rim inside the plate edge and a cyan rule with a cyan gem (cyan = the player's pick)."""
    p = mk(CARD_W, CARD_H, pal)
    raised_plate(p, 0, 0, CARD_W, CARD_H, BODY_LIT, "ink.4", "ink.1", "ink.3", "ink.4", cut=3)
    if selected:
        m = plate_mask(CARD_W, CARD_H, 3)
        inner = erode(m)
        ring = inner & ~erode(inner)
        for y, x in zip(*np.nonzero(ring)):
            up = not inner[y - 1, x] or not inner[y, x - 1]
            p.px(x, y, "gold.3" if up else "gold.1")
    if side == "l":
        bx0, bx1 = CARD_W - CREST_BAY + 1, CARD_W - 3
        sep = bx0 - 1
    else:
        bx0, bx1 = 2, CREST_BAY - 2
        sep = bx1 + 1
    # crest bay: darker recess behind the crest with a gold-lipped edge toward the text
    p.rect(bx0, 3, bx1, CARD_H - 4, "ink.2")
    p.hline(bx0, bx1, 3, "ink.1")
    p.vline(sep, 3, CARD_H - 4, "ink.1")
    p.vline(sep + (-1 if side == "l" else 1), 4, CARD_H - 5, "gold.1")
    p.px(sep + (-1 if side == "l" else 1), 3, "gold.2")
    p.px(sep + (-1 if side == "l" else 1), CARD_H - 4, "gold.0")
    # engraved rule between name and epithet (text block side)
    ry = 18
    rule, rule_lit = ("cyan.2", "cyan.4") if selected else ("ink.2", BODY_LIT)
    if side == "l":
        rx0, rx1 = 30, sep - 8
        p.hline(rx0, rx1, ry, rule)
        p.hline(rx0, rx1, ry + 1, rule_lit if not selected else "cyan.1")
        p.diamond(rx1 + 3, ry, 1, "gold", "cyan" if selected else None, 0)
    else:
        rx0, rx1 = sep + 8, CARD_W - 31
        p.hline(rx0, rx1, ry, rule)
        p.hline(rx0, rx1, ry + 1, rule_lit if not selected else "cyan.1")
        p.diamond(rx0 - 3, ry, 1, "gold", "cyan" if selected else None, 0)
    return p.image()


def card_accent(pal):
    """Light bar tinted by the class colour (Canvas.glyph tint), drawn on the card's outer edge."""
    p = mk(2, 24, pal)
    p.vline(0, 0, 23, "parch.5")
    p.vline(1, 0, 23, "parch.4")
    return p.image()


DIVIDER_W = 252              # chest x -38..213 (centred on 88; glyphs must fit a 256 px atlas page)


def divider(pal):
    p = mk(DIVIDER_W, 5, pal)
    c = DIVIDER_W // 2
    p.hline(6, c - 8, 2, "ink.1")
    p.hline(6, c - 8, 3, BODY_LIT)
    p.hline(c + 8, DIVIDER_W - 7, 2, "ink.1")
    p.hline(c + 8, DIVIDER_W - 7, 3, BODY_LIT)
    p.diamond(c, 2, 2, "gold", "cyan", 0)
    p.px(c - 5, 2, "cyan.2")
    p.px(c + 4, 2, "cyan.2")
    p.diamond(3, 2, 1, "gold")
    p.diamond(DIVIDER_W - 4, 2, 1, "gold")
    return p.image()


WING_W, WING_H = 52, 105


def wing(pal):
    """Engraved side panel for the wings of list screens (52x105, chest x -57 / 182, y 19..123): a recess
    one tone below the tray with a dim gold inner line, a gold spine with lozenges and a gem medallion at
    its middle, and small corner brackets. Symmetric, so one image serves both wings."""
    w, h = WING_W, WING_H
    p = mk(w, h, pal)
    tray(p, 0, 0, w - 1, h - 1, floor="ink.1")
    # dim inner line (engraved, not inlaid): keeps the wing quieter than the option bars
    p.hline(4, w - 5, 4, "gold.1")
    p.hline(4, w - 5, h - 5, "gold.0")
    p.vline(4, 4, h - 5, "gold.1")
    p.vline(w - 5, 4, h - 5, "gold.0")
    cx, cy = w // 2 - 1, h // 2
    # spine: two wire runs broken by the medallion and the lozenges
    for y0, y1 in ((12, cy - 26), (cy - 20, cy - 10), (cy + 10, cy + 20), (cy + 26, h - 13)):
        p.gold_v(cx, y0, y1)
    for y in (cy - 23, cy + 23):
        p.diamond(cx, y, 3, "gold", "cyan", 0)
    p.diamond(cx, 9, 2, "gold")
    p.diamond(cx, h - 10, 2, "gold")
    # medallion: double ring of gold around a cyan gem, with short side arms
    p.diamond(cx, cy, 9, "gold")
    p.diamond(cx, cy, 6, "gold", "cyan", 4)
    for sx in (-1, 1):
        x0, x1 = sorted((cx + sx * 11, cx + sx * 17))
        p.gold_h(x0, x1, cy)
        p.diamond(cx + sx * 19, cy, 1, "gold")
    # corner brackets on the inner line
    for x, y, fx, fy in ((4, 4, 0, 0), (w - 5, 4, 1, 0), (4, h - 5, 0, 1), (w - 5, h - 5, 1, 1)):
        sx, sy = (-1 if fx else 1), (-1 if fy else 1)
        for t in range(0, 7):
            p.px(x + sx * t, y, "gold.3" if not fy else "gold.2")
            p.px(x, y + sy * t, "gold.3" if not fx else "gold.2")
        p.px(x + sx, y + sy, "gold.2")
    return p.image()


def portrait_frame(pal):
    """56x56 frame; the 48x48 portrait sits at (4, 4). Gold double frame, gem studs, keystone."""
    p = mk(56, 60, pal)
    p.bevel_rect(0, 0, 55, 55, "ink.1", "ink.1")
    p.bevel_rect(1, 1, 54, 54, "gold.4", "gold.1", corner="gold.2")
    p.bevel_rect(2, 2, 53, 53, "gold.2", "gold.0", corner="gold.1")
    p.bevel_rect(3, 3, 52, 52, "ink.0", "ink.0")
    p.rect(4, 4, 51, 51, "ink.1")
    for cx, cy in ((2, 2), (53, 2), (2, 53), (53, 53)):
        p.diamond(cx, cy, 3, "gold", "cyan", 1)
    # keystone below the frame
    p.diamond(28, 55, 3, "gold", "cyan", 1)
    p.diamond(27, 55, 3, "gold", "cyan", 1)
    return p.image()


def portrait_unknown(pal):
    """Hooded silhouette on a dark backdrop (fallback for speakers without portrait art)."""
    p = mk(48, 48, pal)
    p.rect(0, 0, 47, 47, "ink.2")
    for j in range(48):
        for i in range(48):
            d = ((i - 24) ** 2 + (j - 20) ** 2) ** 0.5
            if d < 20:
                p.px(i, j, "ink.2" if d > 14 else "ink.3")
    head = np.zeros((48, 48), dtype=bool)
    for j in range(48):
        for i in range(48):
            if ((i - 24) / 8.5) ** 2 + ((j - 19) / 10) ** 2 <= 1:
                head[j, i] = True
            if j >= 31 and abs(i - 24) <= 6 + (j - 31) * 1.4:
                head[j, i] = True
    tone = bevel_tones(head)
    ramp = ["ink.4", "ink.4", "ink.5", "ink.6"]
    for j in range(48):
        for i in range(48):
            if head[j, i]:
                p.px(i, j, ramp[tone[j, i]] if tone[j, i] >= 0 else "ink.4")
    for j in range(15, 27):
        for i in range(18, 31):
            if ((i - 24) / 5.5) ** 2 + ((j - 21) / 6) ** 2 <= 1:
                p.px(i, j, "ink.1")
    p.px(21, 20, "cyan.3")
    p.px(27, 20, "cyan.3")
    return p.image()


SPEAKER_W = 130


def speaker_plate(pal):
    """Name plate behind the speaker's name in the header (chest x -56..69, y 2..17): dark plate with a
    gold rim (lit top/left), a dark inner line between rim and name, and a pointed right end; clear of
    the frame's corner ornament. The name (heading face, top 5) sits at x -49 with 1 px of floor above
    and the inner line below."""
    w, h = SPEAKER_W, 16
    p = mk(w, h, pal)
    m = np.zeros((h, w), dtype=bool)
    for j in range(h):
        cut = int(abs(j - 7.5))                    # 0..7
        m[j, 4:w - 1 - cut] = True
    m[0, 4] = m[h - 1, 4] = False                 # softened left corners
    paint_rings(p, m, (("gold.3", "gold.1", "gold.2"), ("ink.0", "ink.0", "ink.0"), ("ink.1", "ink.1", "ink.1")))
    return p.image()


BANNER_W, BANNER_H = 56, 100


def banner(pal, ramp):
    """Class banner: gold rod, cloth in the class ramp with an embroidered gold border, swallow tail
    with tassels. The crest (32x32) is drawn over it at banner (12, 14)."""
    p = mk(BANNER_W, BANNER_H + 4, pal)
    lo, mid, hi = f"{ramp}.0", f"{ramp}.1", f"{ramp}.2"
    x0, x1, y0, y1 = 5, 50, 0, BANNER_H - 6
    notch = 9
    w = x1 - x0 + 1
    cx = (x0 + x1) / 2
    mask = np.zeros((p.h, p.w), dtype=bool)
    for y in range(y0 + 2, y1 + 1):
        depth = y1 - y
        for x in range(x0, x1 + 1):
            if depth < notch and abs(x - cx) < (notch - depth) * (w / 2) / notch:
                continue
            mask[y, x] = True
    tone = bevel_tones(mask)
    ys, xs = np.nonzero(mask)
    for y, x in zip(ys, xs):
        p.px(x, y, hi if tone[y, x] == 3 else (lo if tone[y, x] <= 1 else mid))
    # soft vertical fold shading: right third one step darker (two flat tones)
    for y, x in zip(ys, xs):
        if x >= x1 - 12 and tone[y, x] == 2 and x < x1 - 1:
            p.px(x, y, lo if (x >= x1 - 4) else mid)
    # embroidered border: gold stitch line 3 px inside the edges, following the tail
    for y in range(y0 + 5, y1 + 1):
        row = np.nonzero(mask[y])[0]
        if len(row) == 0:
            continue
        if y1 - y < notch + 1:
            continue
        p.px(row[0] + 3, y, "gold.3")
        p.px(row[-1] - 3, y, "gold.2")
    p.hline(x0 + 3, x1 - 3, y0 + 5, "gold.3")
    # tail stitch
    for y in range(y1 - notch - 1, y1 + 1):
        row = np.nonzero(mask[y])[0]
        if len(row) == 0:
            continue
        segs = np.split(row, np.where(np.diff(row) != 1)[0] + 1)
        for s in segs:
            if len(s) >= 6:
                p.px(s[0] + 3, y, "gold.3")
                p.px(s[-1] - 3, y, "gold.2")
    p.hline(x0 + 3, x1 - 3, y1 - notch - 1, "gold.2")
    # embroidered diamonds under the crest
    for k, yy in enumerate((54, 63, 72)):
        p.diamond(int(cx), yy, 2 if k != 1 else 3, "gold", "cyan" if k == 1 else None, 1 if k == 1 else 0)
    pad = np.pad(mask, 1)
    near = (pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]) & ~mask
    ys, xs = np.nonzero(near)
    for y, x in zip(ys, xs):
        if y >= y0 + 2:
            p.px(x, y, "ink.1")
    # tassels at the two tail points
    for tx in (x0, x1):
        bottom = np.nonzero(mask[:, tx])[0].max()
        for k in range(1, 5):
            p.px(tx, bottom + k, "gold.3" if k < 3 else "gold.2")
        p.px(tx, bottom + 1, "gold.4")
        p.px(tx - 1, bottom + 4, "ink.1")
        p.px(tx + 1, bottom + 4, "ink.1")
        p.px(tx, bottom + 5, "ink.1")
    # gold rod with finials
    p.hline(x0 - 3, x1 + 3, y0, "ink.1")
    p.hline(x0 - 3, x1 + 3, y0 + 1, "gold.4")
    p.hline(x0 - 3, x1 + 3, y0 + 2, "gold.2")
    p.hline(x0 - 3, x1 + 3, y0 + 3, "ink.1")
    for fx in (x0 - 3, x1 + 3):
        p.diamond(fx, y0 + 1, 2, "gold", "cyan", 0)
    return p.image()


MEDAL = 46


def medallion(pal, danger=False):
    """Round medallion (46x46) behind a crest: ink outline, bevelled gold ring with eight studs, dark
    inner disc with an engraved ring. Danger = violet studs and a red inner ring."""
    p = mk(MEDAL, MEDAL, pal)
    c = (MEDAL - 1) / 2
    gem = "vio" if danger else "cyan"
    for j in range(MEDAL):
        for i in range(MEDAL):
            d = math.hypot(i - c, j - c)
            ang = math.atan2(j - c, i - c)
            lit = math.cos(ang + math.radians(135))
            if d > 22.6:
                continue
            if d > 21.6:
                p.px(i, j, "ink.1")
            elif d > 19.4:
                p.px(i, j, "gold.4" if lit > 0.6 else "gold.3" if lit > -0.1 else "gold.2" if lit > -0.7 else "gold.1")
            elif d > 18.4:
                p.px(i, j, "ink.1")
            elif d > 17.4:
                p.px(i, j, ("hp.1" if lit > -0.2 else "hp.0") if danger else ("ink.4" if lit < -0.2 else "ink.0"))
            else:
                p.px(i, j, "ink.1" if (lit > 0.3 and d > 15.5) else "ink.2")
    for k in range(8):
        a = math.radians(45 * k - 90)
        sx = int(round(c + 20.6 * math.cos(a)))
        sy = int(round(c + 20.6 * math.sin(a)))
        p.diamond(sx, sy, 1, "gold", None)
        p.px(sx, sy, f"{gem}.4" if k % 2 == 0 else "gold.4")
    return p.image()


FACTS_W, FACTS_H = 228, 37


def facts(pal):
    """Recessed fact panel behind three body lines (tops 34, 46, 58 -> y 32..68): darker floor, dotted
    separators between the rows, a darker label column."""
    p = mk(FACTS_W, FACTS_H, pal)
    tray(p, 0, 0, FACTS_W - 1, FACTS_H - 1, floor="ink.1")
    for ry in (12, 24):
        for x in range(4, FACTS_W - 4, 2):
            p.px(x, ry, "ink.3")
    return p.image()


TABLE_W = 284
TABLE_H = 61


def table(pal, rows=4):
    """Summary table in the lower panel (chest x -54..229, y 140..200): header row (text top 142) over a
    gold rule, then ``rows`` striped rows of 12 px (text tops 154, 166, ...)."""
    p = mk(TABLE_W, TABLE_H, pal)
    p.hline(2, TABLE_W - 3, 12, "gold.1")
    p.hline(2, TABLE_W - 3, 13, "ink.1")
    p.diamond(1, 12, 1, "gold")
    p.diamond(TABLE_W - 2, 12, 1, "gold")
    for k in range(rows):
        y0 = 13 + 12 * k + 1
        if k % 2 == 0:
            p.rect(2, y0, TABLE_W - 3, y0 + 11, "ink.3")
    return p.image()


def table_halves(img: Image.Image):
    """The table is wider than an atlas page: two 142 px halves (chest x -54 and 88)."""
    h = TABLE_W // 2
    return img.crop((0, 0, h, img.height)), img.crop((h, 0, TABLE_W, img.height))


def navbar(pal):
    """Footer rail behind the button row (chest x 6..169): recessed tray with an engraved groove."""
    w = 164
    p = mk(w, 18, pal)
    p.rect(0, 1, w - 1, 16, "ink.1")
    p.hline(0, w - 1, 1, "ink.0")
    p.hline(0, w - 1, 16, BODY_LIT)
    p.hline(2, w - 3, 8, "ink.2")
    p.hline(2, w - 3, 9, "ink.3")
    return p.image()


def blank(pal):
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def option_bullet(pal):
    """Choice marker item (16x16): gold diamond with a cyan gem, a short wire to the right."""
    p = mk(16, 16, pal)
    p.diamond(7, 8, 4, "gold", "cyan", 2)
    p.px(13, 8, "gold.3")
    p.px(14, 8, "gold.2")
    return p.image()


def damage_bars(ctx, pal):
    """Bar pieces of the damage graph (grey, tinted by the plugin): screen rows 14 px high, sidebar lines 8 px."""
    shades = {"bar": [150] + [232, 214, 202, 192, 184, 178, 172, 166, 160, 152, 142] + [112, 84],
              "live": [225, 205, 192, 182, 172, 162, 128, 0]}
    for kind, col in shades.items():
        for w in (1, 2, 4, 8, 16, 32, 64, 128):
            a = np.zeros((len(col), w, 4), dtype=np.uint8)
            a[..., :3] = np.array(col, dtype=np.uint8)[:, None, None]
            a[..., 3] = np.where(np.array(col) > 0, 255, 0)[:, None]
            ctx.gen_images[f"damage/{kind}_{w}"] = Image.fromarray(a)
            for v in ("", "_r1", "_r2", "_r3", "_r4", "_r5"):          # greys, tinted at run time
                ctx.palette_exempt.add(f"assets/resona/textures/font/screen/damage/{kind}/{w}{v}.png")
    ctx.gen_glyphs.append({"font": "screen", "glyphs": {f"damage.live.{w}": {"gen": f"damage/live_{w}", "ascent": 8, "preview_group": "damage"}
                                                       for w in (1, 2, 4, 8, 16, 32, 64, 128)}})


def text_field(pal, enabled):
    p = mk(110, 16, pal)
    p.rect(0, 0, 109, 15, "ink.1" if enabled else "ink.0")
    p.hline(0, 109, 0, "ink.0")
    p.vline(0, 0, 15, "ink.0")
    p.hline(1, 109, 15, "ink.2" if enabled else "ink.1")
    p.vline(109, 1, 15, "ink.2" if enabled else "ink.1")
    return p.image()


# ------------------------------------------------------------------------------------------ build
def class_ramps(ctx) -> dict[str, str]:
    path = ctx.root / "plugin/src/main/resources/content/classes/classes.yml"
    with open(path, encoding="utf-8") as f:
        data = yaml.safe_load(f) or {}
    return {cid: str(c.get("color", "common")) for cid, c in data.items() if isinstance(c, dict)}


def generate(ctx):
    pal = ctx.palette
    g = ctx.gen_images
    for name, fn in (("full", frame_full), ("inventory", frame_inventory), ("input", frame_input),
                     ("input_inventory", frame_input_inventory)):
        left, right = split(fn(pal))
        g[f"screen/frame/{name}_l"] = left
        g[f"screen/frame/{name}_r"] = right
    for long in (True, False):
        for left in (True, False):
            g[f"screen/title/{'flourish' if long else 'flourish_short'}_{'l' if left else 'r'}"] = flourish(pal, long, left)
    g["screen/well"] = well(pal)
    g["screen/seat"] = seat(pal, False)
    g["screen/seat_active"] = seat(pal, True)
    g["screen/ornate"] = ornate(pal)
    for cells in (3, 5):
        for style in BUTTON_STYLES:
            g[f"screen/button_{cells}{'_' + style if style else ''}"] = button(pal, cells, style)
    g["screen/option"] = option(pal, False)
    damage_bars(ctx, pal)
    g["screen/option_selected"] = option(pal, True)
    g["screen/choice"] = choice(pal, False)
    g["screen/choice_selected"] = choice(pal, True)
    g["screen/card_l"] = card(pal, "l")
    g["screen/card_r"] = card(pal, "r")
    g["screen/card_l_selected"] = card(pal, "l", True)
    g["screen/card_r_selected"] = card(pal, "r", True)
    g["screen/card_accent"] = card_accent(pal)
    g["screen/divider"] = divider(pal)
    g["screen/navbar"] = navbar(pal)
    g["screen/facts"] = facts(pal)
    tl, tr = table_halves(table(pal))
    g["screen/table_l"] = tl
    g["screen/table_r"] = tr
    g["screen/portrait_frame"] = portrait_frame(pal)
    g["screen/wing"] = wing(pal)
    g["screen/portrait_unknown"] = portrait_unknown(pal)
    g["screen/speaker"] = speaker_plate(pal)
    g["screen/medallion"] = medallion(pal, False)
    g["screen/medallion_danger"] = medallion(pal, True)
    ramps = class_ramps(ctx)
    for ramp in sorted(set(ramps.values())):
        g[f"screen/banner/{ramp}"] = banner(pal, ramp)
    for cid, ramp in ramps.items():
        crest = g.get(f"gui/class/{cid}")
        if crest is not None:
            g[f"screen/emblem/{cid}"] = crest
        g[f"screen/crest/{cid}"] = screen_crests.crest(pal, cid, ramp)
    g["screen/crest/empty"] = screen_crests.crest_empty(pal)
    g["screen/crest/locked"] = screen_crests.crest_locked(pal)
    g["screen/item/blank"] = blank(pal)
    g["screen/item/option"] = option_bullet(pal)
    for name, img in g.items():
        if name.startswith("screen/") and (img.width > 256 or img.height > 256):
            raise ValueError(f"{name} is {img.width}x{img.height}: the client drops glyphs larger than a 256 px atlas page")
    ctx.put_png("assets/minecraft/textures/gui/sprites/container/anvil/text_field.png", text_field(pal, True))
    ctx.put_png("assets/minecraft/textures/gui/sprites/container/anvil/text_field_disabled.png", text_field(pal, False))
