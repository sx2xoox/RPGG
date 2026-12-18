"""Vanilla GUI reskin (assets/minecraft/textures/gui/...): the screens a player sees without a plugin menu.

* ``container/inventory.png``   survival inventory (176x166): ink panel, gold trim, portrait alcove with a
  resonance pedestal behind the player model, brass label plate behind the vanilla "Crafting" label
  (colour #404040, fixed), crafting tray, engraved arrow, gold-ringed result well.
* ``container/generic_54.png``  chests / barrels / ender chests (1-6 rows, blitted in two parts:
  rows*18+17 px from v=0, then 96 px from v=126). Brass plates behind the title and "Inventory" labels.
* ``sprites/hud/hotbar*``        hotbar, selection frame, off-hand slot.
* ``sprites/container/slot_highlight_{back,front}``  hover highlight (gold).
* ``sprites/container/slot/{helmet,chestplate,leggings,boots,shield}``  empty armour-slot ghosts.
* ``sprites/recipe_book/button[_highlighted]``  recipe book toggle.
* ``sprites/container/inventory/effect_background[_ambient]``, ``sprites/hud/effect_background[_ambient]``
* ``sprites/tooltip/{background,frame}``  default tooltip (items without tooltip_style, widget tooltips)
  = the ``common`` RESONA style.

Geometry verified against the 26.4 client (InventoryScreen: title at (97, 6), recipe button at
(104, height/2 - 22) = GUI (104, 61), player model scissor (26, 8)-(75, 78); ContainerScreen: two-part blit,
labels at (8, 6) and (8, rows*18 + 20); Gui: hotbar 182x22 at (W/2-91, H-22), items at x+3+20i / H-19,
selection 24x23 at (x-1+20i, H-23); slot highlight 24x24 nine-slice border 4 around the 16x16 item).
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

from . import tooltips
from .draw import Canvas, bevel_tones, gem_tones
from .gui_icons import GHOSTS, ghost
from .menus import bell_emblem
from .menu_kit import BODY, BODY_LIT, BODY_SHADE, GOLD_DIM, GOLD_LIT, GOLD_MID, METAL, W, Painter

TEX = "assets/minecraft/textures/gui"
SPR = TEX + "/sprites"


def mk(w: int, h: int, pal) -> Painter:
    """Small transparent canvas with the Painter vocabulary."""
    p = Painter(1, pal)
    p.a = np.zeros((h, w, 4), dtype=np.uint8)
    p.w, p.h = w, h
    return p


class Panel(Painter):
    """Painter with an arbitrary height (the vanilla inventory is 166 px tall)."""

    def __init__(self, h: int, pal, rows: int = 3):
        Canvas.__init__(self, W, h, pal)
        self.rows = rows
        self.inv_y = h - 83          # 166 - 83 = 83 (inventory), 221 - 83 = 138 = 18*6 + 30 (chest)

    def label_plate(self, x, y, w):
        """Brass name plate (menu_kit.name_plate) for a dark vanilla label whose text top is y + 1."""
        self.name_plate(x, y, w)

    def ring_well(self, x, y, metal="gold"):
        """Well with a 1 px metal ring and outline just outside it (fits a 2 px margin)."""
        ramp = METAL[metal]
        self.bevel_rect(x - 2, y - 2, x + 19, y + 19, "ink.1", "ink.1")
        self.bevel_rect(x - 1, y - 1, x + 18, y + 18, ramp[3], ramp[1], corner=ramp[2])
        self.well(x, y)

    def separator_at(self, label_y: int):
        """Brass plate behind the vanilla "Inventory" label drawn at (8, label_y) + engraved rule."""
        self.name_plate(5, label_y - 1, 60)
        self.hline(68, W - 12, label_y + 3, "ink.1")
        self.hline(68, W - 12, label_y + 4, BODY_LIT)
        self.diamond(W - 9, label_y + 3, 2, "gold")

    def rule(self, x0, x1, y, stud=True):
        """Engraved horizontal rule ending in a small gold diamond stud."""
        self.hline(x0, x1, y, "ink.1")
        self.hline(x0, x1, y + 1, BODY_LIT)
        if stud:
            self.diamond(x1 + 3, y, 2, "gold")


# ============================================================================== survival inventory
def portrait_alcove(p: Panel, x0, y0, x1, y1):
    """Arched alcove behind the player model: deep ink back wall, gold arch hairline with a keystone gem,
    a floor strip and a round gold-rimmed dais with a cyan resonance circle under the feet.
    Light from the top-left: rim shadow on the top/left, lit lip on the right jamb and the sill."""
    cx = (x0 + x1) / 2
    r = (x1 - x0) / 2                    # semicircular head
    top = y0 + r

    def inside(x, y, inset=0.0):
        if x < x0 + inset or x > x1 - inset or y > y1 - inset or y < y0 + inset:
            return False
        return y >= top or math.hypot(x - cx, y - top) <= r - inset + 0.35

    floor = y1 - 15
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if not inside(x, y):
                continue
            if not inside(x, y, 1.0):
                lit = (x > cx and y > top) or y == y1
                p.px(x, y, BODY_LIT if lit else "ink.0")
            elif y < floor or (y == floor and (x + y) % 2 == 0):
                p.px(x, y, "ink.0")
            else:
                p.px(x, y, "ink.1")
    for y in range(y0, int(top) + 6):
        for x in range(x0, x1 + 1):
            if inside(x, y, 1.0) and not inside(x, y, 2.0):
                p.px(x, y, GOLD_MID if x <= cx else GOLD_DIM)
    p.diamond(int(round(cx)), y0 + 1, 2, "gold", "cyan", 0)

    dais(p, int(round(cx)), y1 - 11)


# hand-tuned dais silhouette: (row, half-width, role)
DAIS_ROWS = [(0, 9, "back"), (1, 14, "face"), (2, 16, "face"), (3, 17, "face"), (4, 17, "face"),
             (5, 17, "lip"), (6, 17, "front"), (7, 16, "front"), (8, 14, "base")]


def dais(p: Panel, c: int, y0: int):
    """Round stone dais with a gold lip and a cyan resonance ring, seen slightly from above."""
    hw = {r: w for r, w, _ in DAIS_ROWS}
    for r, w, role in DAIS_ROWS:
        y = y0 + r
        for x in range(c - w, c + w + 1):
            left = x < c
            end = x in (c - w, c + w)
            if role == "back":
                col = "ink.5" if x <= c + 3 else "ink.4"
            elif role == "face":
                col = "ink.4" if x < c - 2 else "ink.3"
                if end or (r == 1 and abs(x - c) >= w - 1):
                    col = "ink.5" if left else "ink.4"          # rim of the top face
            elif role == "lip":
                col = "gold.3" if x < c - 6 else ("gold.2" if x <= c + 8 else "gold.1")
            elif role == "front":
                col = "ink.2" if x < c + 6 else "ink.1"
            else:
                col = "ink.0"
            if role in ("lip", "front") and end:
                col = "ink.0"
            p.px(x, y, col)
        # outline the sides where the silhouette steps out (front face is darker than the floor otherwise)
        prev = hw.get(r - 1, -1)
        if role in ("front", "base") or r >= 3:
            p.px(c - w - 1, y, "ink.0")
            p.px(c + w + 1, y, "ink.0")
        elif w > prev:
            pass
    # resonance ring: ellipse rx 11, two rows tall at the sides (rows 2-3), arcs on rows 1 and 4
    for x in range(c - 8, c + 9):
        p.px(x, y0 + 1, "cyan.3" if x < c else "cyan.2")
        p.px(x, y0 + 4, "cyan.2" if x < c else "cyan.1")
    for d in (9, 10, 11):
        for r in (2, 3):
            p.px(c - d, y0 + r, "cyan.3" if r == 2 else "cyan.2")
            p.px(c + d, y0 + r, "cyan.2" if r == 2 else "cyan.1")
    for d in (9,):
        p.px(c - d, y0 + 1, "ink.4")
        p.px(c + d, y0 + 1, "ink.3")


def inventory(pal) -> Image.Image:
    p = Panel(166, pal)
    p.frame()
    # armour column
    p.tray(6, 6, 25, 79)
    for k in range(4):
        p.well(7, 7 + 18 * k)
    # portrait alcove (model scissor 26..75 x 8..78)
    portrait_alcove(p, 26, 6, 74, 79)
    # off-hand slot
    p.tray(75, 60, 94, 79)
    p.well(76, 61)
    # crafting: brass plate behind the label (text top y 6), 2x2 tray, arrow, ringed result well
    p.label_plate(95, 5, 52)
    p.tray(96, 16, 133, 53)
    for x, y in ((97, 17), (115, 17), (97, 35), (115, 35)):
        p.well(x, y)
    p.arrow_right(136, 148, 35)
    p.ring_well(153, 27)
    p.diamond(162, 24, 1, "gold")
    p.diamond(162, 47, 1, "gold")
    # resonance motif (bell + arcs) in the free area right of the recipe button (104..123, 61..78)
    bell_emblem(p, 148, 69)
    # player inventory + hotbar (vanilla rows y = 83 + 18r, hotbar y = 141)
    p.player_inventory()
    p.corners()
    return p.image()


# ============================================================================== chests
def generic_54(pal) -> Image.Image:
    p = Panel(221, pal, rows=6)
    p.frame()
    # title plate (text at (8, 6)): 86 px covers "Large Chest"/"Ender Chest"/Korean names, rule to the right
    p.label_plate(5, 5, 86)
    p.rule(98, W - 12, 10)
    p.slot_tray(0, 9, 6)
    p.slots(range(54))
    p.separator()
    p.player_inventory()
    p.corners()
    img = p.image()                                   # 176 x 221 as drawn for six rows
    out = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    out.paste(img.crop((0, 0, W, 125)), (0, 0))       # top part: rows*18 + 17 rows from v = 0
    out.paste(img.crop((0, 125, W, 126)), (0, 125))   # spare row (never sampled)
    out.paste(img.crop((0, 125, W, 221)), (0, 126))   # bottom part: 96 rows from v = 126
    return out


# ============================================================================== crafting table / furnaces
ARROW_MASK = None


def arrow_mask() -> np.ndarray:
    """24x16 progress arrow (shaft 4 px, head 10 px): shared by the engraved channel and the lit sprite."""
    m = np.zeros((16, 24), dtype=bool)
    m[6:10, 0:14] = True
    for k in range(10):
        half = 8 - k * 0.8
        m[int(round(8 - half)):int(round(8 + half)), 14 + k] = True
    return m


FLAME = [
    "......d.......",
    ".....dd.......",
    ".....drd...d..",
    "....drrd..dd..",
    "...drrrd.drd..",
    "...drordddrd..",
    "..droorrrrrd..",
    "..drooorrrrd..",
    ".drooyyoorrrd.",
    ".droyyyyoorrd.",
    ".droyyyyyoord.",
    ".drooyyyyoord.",
    "..drooyyoord..",
    "...dddddddd...",
]
FLAME_KEYS = {"d": "fire.0", "r": "fire.1", "o": "fire.2", "y": "holy.1"}


def flame_mask() -> np.ndarray:
    return np.array([[c != "." for c in row] for row in FLAME])


def big_well(p: Painter, x: int, y: int, metal="gold"):
    """26x26 result box (vanilla geometry): ink outline, metal ring, 22x22 recessed well, corner studs."""
    ramp = METAL[metal]
    p.bevel_rect(x, y, x + 25, y + 25, "ink.1", "ink.1")
    p.bevel_rect(x + 1, y + 1, x + 24, y + 24, ramp[3], ramp[1], corner=ramp[2])
    p.rect(x + 2, y + 2, x + 23, y + 23, "ink.2")
    p.hline(x + 2, x + 23, y + 2, "ink.0")
    p.vline(x + 2, y + 2, y + 23, "ink.0")
    p.hline(x + 3, x + 23, y + 3, "ink.1")
    p.vline(x + 3, y + 3, y + 23, "ink.1")
    p.hline(x + 3, x + 23, y + 23, BODY_LIT)
    p.vline(x + 23, y + 3, y + 23, BODY_LIT)
    for cx, cy in ((x + 1, y + 1), (x + 24, y + 1), (x + 1, y + 24), (x + 24, y + 24)):
        p.diamond(cx, cy, 1, metal)


def engraved(p: Painter, mask: np.ndarray, x: int, y: int):
    """Engraved (debossed) channel for a progress sprite: floor ink.1, top/left shadow ink.0, lit lip."""
    p.deboss(mask, x, y, floor="ink.1", shadow="ink.0")


def crafting_table(pal) -> Image.Image:
    p = Panel(166, pal)
    p.frame()
    p.label_plate(26, 5, 56)                      # title at (29, 6)
    p.rule(88, 160, 10)
    p.tray(28, 15, 83, 70)
    for r in range(3):
        for c in range(3):
            p.well(29 + 18 * c, 16 + 18 * r)
    engraved(p, arrow_mask(), 90, 35)
    big_well(p, 119, 30)
    p.separator_at(72)
    p.player_inventory()
    p.corners()
    return p.image()


def furnace(pal) -> Image.Image:
    p = Panel(166, pal)
    p.frame()
    # title is centred: plate centred on x = 88
    p.label_plate(58, 5, 56)
    p.tray(54, 15, 73, 34)
    p.well(55, 16)
    p.tray(54, 51, 73, 70)
    p.well(55, 52)
    engraved(p, flame_mask(), 56, 36)
    engraved(p, arrow_mask(), 79, 34)
    big_well(p, 111, 30)
    p.separator_at(72)
    p.player_inventory()
    p.corners()
    return p.image()


def shulker_box(pal) -> Image.Image:
    p = Panel(166, pal)
    p.frame()
    p.label_plate(5, 5, 86)
    p.rule(98, W - 12, 10)
    p.tray(6, 16, W - 7, 71)
    for r in range(3):
        for c in range(9):
            p.well(7 + 18 * c, 17 + 18 * r)
    p.separator_at(73)
    p.player_inventory()
    p.corners()
    return p.image()


def dispenser(pal) -> Image.Image:
    p = Panel(166, pal)
    p.frame()
    p.label_plate(58, 5, 56)                      # centred title
    p.tray(60, 15, 115, 70)
    for r in range(3):
        for c in range(3):
            p.well(61 + 18 * c, 16 + 18 * r)
    p.separator_at(72)
    p.player_inventory()
    p.corners()
    return p.image()


def hopper(pal) -> Image.Image:
    p = Panel(133, pal)
    p.frame()
    p.label_plate(5, 5, 86)
    p.rule(98, W - 12, 10)
    p.tray(42, 18, 133, 37)
    for c in range(5):
        p.well(43 + 18 * c, 19)
    p.separator_at(39)
    p.player_inventory()
    p.corners()
    return p.image()


def burn_progress(pal) -> Image.Image:
    cv = mk(24, 16, pal)
    m = arrow_mask()
    tone = bevel_tones(m)
    ramp = ["gold.1", "gold.2", "gold.3", "gold.4"]
    for j in range(16):
        for i in range(24):
            if m[j, i]:
                cv.px(i, j, ramp[tone[j, i]] if tone[j, i] >= 0 else ramp[2])
    return cv.image()


def lit_progress(pal) -> Image.Image:
    cv = mk(14, 14, pal)
    for j, row in enumerate(FLAME):
        for i, ch in enumerate(row):
            if ch != ".":
                cv.px(i, j, FLAME_KEYS[ch])
    return cv.image()


# ============================================================================== hotbar
def hotbar(pal) -> Image.Image:
    cv = mk(182, 22, pal)
    cv.rect(0, 0, 181, 21, BODY)
    cv.bevel_rect(0, 0, 181, 21, "ink.1", "ink.1")
    cv.bevel_rect(1, 1, 180, 20, GOLD_LIT, GOLD_DIM, corner=GOLD_MID)
    for x, y in ((0, 0), (181, 0), (0, 21), (181, 21)):
        cv.a[y, x] = 0
    for i in range(9):
        x = 2 + 20 * i
        cv.well(x, 2)
        if i < 8:
            # divider between wells: raised ink post with a tiny gold stud in the middle
            cv.vline(x + 18, 2, 19, BODY_LIT)
            cv.vline(x + 19, 2, 19, BODY_SHADE)
    # wells are slightly translucent so the world reads through, like vanilla
    a = cv.a
    floor = np.all(a[..., :3] == np.array(pal.rgb("ink.2")), axis=-1)
    a[floor, 3] = 220
    return cv.image()


def hotbar_selection(pal) -> Image.Image:
    cv = mk(24, 23, pal)
    # outline
    cv.hline(1, 22, 0, "ink.1")
    cv.hline(1, 22, 22, "ink.1")
    cv.vline(0, 1, 21, "ink.1")
    cv.vline(23, 1, 21, "ink.1")
    # bright gold ring (2 px top/left/right, 1 px bottom: the sprite is 23 px tall)
    cv.bevel_rect(1, 1, 22, 21, "gold.5", "gold.2", corner="gold.3")
    cv.hline(2, 21, 2, "gold.4")
    cv.vline(2, 2, 20, "gold.4")
    cv.vline(21, 2, 20, "gold.2")
    cv.px(21, 2, "gold.3")
    # inner glow on the well edge
    for x in range(3, 21):
        cv.px(x, 3, "gold.4", 110)
        cv.px(x, 20, "gold.3", 70)
    for y in range(4, 20):
        cv.px(3, y, "gold.4", 110)
        cv.px(20, y, "gold.3", 70)
    # corner studs
    for x, y in ((1, 1), (22, 1), (1, 21), (22, 21)):
        cv.px(x, y, "gold.5" if (x, y) == (1, 1) else "gold.3")
    # top centre: tiny cyan gem notch (2 px wide, the sprite has an even width)
    cv.px(11, 0, "ink.1")
    cv.px(12, 0, "ink.1")
    cv.px(11, 1, "cyan.4")
    cv.px(12, 1, "cyan.3")
    cv.px(11, 2, "cyan.3")
    cv.px(12, 2, "cyan.2")
    cv.px(10, 1, "ink.1")
    cv.px(13, 1, "ink.1")
    return cv.image()


def offhand(pal, left: bool) -> Image.Image:
    cv = mk(29, 24, pal)
    x0 = 0 if left else 7
    cv.rect(x0, 1, x0 + 21, 22, BODY)
    cv.bevel_rect(x0, 1, x0 + 21, 22, "ink.1", "ink.1")
    cv.bevel_rect(x0 + 1, 2, x0 + 20, 21, GOLD_LIT, GOLD_DIM, corner=GOLD_MID)
    for x, y in ((x0, 1), (x0 + 21, 1), (x0, 22), (x0 + 21, 22)):
        cv.a[y, x] = 0
    cv.well(x0 + 2, 3)
    a = cv.a
    floor = np.all(a[..., :3] == np.array(pal.rgb("ink.2")), axis=-1)
    a[floor, 3] = 220
    return cv.image()


# ============================================================================== small sprites
def slot_highlight(pal, front: bool) -> Image.Image:
    """Hover reticle. The client draws both sprites over the container labels (= the whole panel of a
    plugin screen, whose art and text live in the title), on every hovered slot, empty or not. So there is
    no fill and no edge line: only four gold corner brackets on the well edge (3..20) with a cyan inner
    pixel (ART §6 hover = bright gold + cyan). Arms are 4 px, so on a slot row they stay in y 17..20 /
    31..34 of the row and never touch text centred on the row (glyphs 22..30)."""
    cv = mk(24, 24, pal)
    if not front:
        return cv.image()
    for (x, y, dx, dy) in ((3, 3, 1, 1), (20, 3, -1, 1), (3, 20, 1, -1), (20, 20, -1, -1)):
        tone = "gold.5" if (dx, dy) == (1, 1) else ("gold.3" if (dx, dy) == (-1, -1) else "gold.4")
        for k in range(4):
            cv.px(x + dx * k, y, tone, 240)
            cv.px(x, y + dy * k, tone, 240)
        cv.px(x + dx, y + dy, "cyan.4", 230)
    return cv.image()


SHIELD_GHOST = [
    "############",
    "############",
    "############",
    "############",
    "############",
    "############",
    ".##########.",
    ".##########.",
    "..########..",
    "...######...",
    "....####....",
    ".....##.....",
]


def recipe_button(pal, hover: bool) -> Image.Image:
    p = mk(20, 18, pal)
    ramp = METAL["gold"]
    lit, mid, dim = (ramp[4], ramp[3], ramp[1]) if hover else (ramp[3], ramp[2], ramp[0])
    p.rect(1, 1, 18, 16, "ink.3")
    p.bevel_rect(0, 0, 19, 17, "ink.1", "ink.1")
    p.bevel_rect(1, 1, 18, 16, lit, dim, corner=mid)
    p.bevel_rect(2, 2, 17, 15, "ink.4", "ink.2")
    for x, y in ((0, 0), (19, 0), (0, 17), (19, 17)):
        p.a[y, x] = 0
    # closed tome (front cover, page block visible on the right and bottom), gold fittings, cyan gem
    bx, by = 4, 3
    p.rect(bx + 1, by + 1, bx + 8, by + 8, "leather.2")
    p.hline(bx + 1, bx + 8, by + 1, "leather.3")
    p.vline(bx + 2, by + 1, by + 8, "leather.3")
    p.hline(bx + 2, bx + 8, by + 8, "leather.1")
    p.vline(bx + 8, by + 2, by + 8, "leather.1")
    p.vline(bx + 1, by + 1, by + 8, "leather.0")          # spine edge
    for yy in (by + 2, by + 7):
        p.px(bx + 1, yy, "gold.3")
    for xx, yy, t in ((bx + 8, by + 1, "gold.4"), (bx + 7, by + 1, "gold.3"), (bx + 8, by + 2, "gold.3"),
                      (bx + 8, by + 8, "gold.2"), (bx + 7, by + 8, "gold.2"), (bx + 8, by + 7, "gold.2")):
        p.px(xx, yy, t)
    for xx, yy, t in ((bx + 5, by + 3, "cyan.5"), (bx + 4, by + 4, "cyan.4"), (bx + 5, by + 4, "cyan.3"),
                      (bx + 6, by + 4, "cyan.2"), (bx + 5, by + 5, "cyan.1")):
        p.px(xx, yy, t)
    p.vline(bx + 9, by + 1, by + 9, "parch.4")               # page block
    p.hline(bx + 1, bx + 9, by + 9, "parch.3")
    p.px(bx + 9, by + 9, "parch.2")
    p.hline(bx + 1, bx + 8, by, "ink.1")                     # outlines
    p.vline(bx, by + 1, by + 9, "ink.1")
    p.vline(bx + 10, by + 1, by + 10, "ink.1")
    p.hline(bx + 1, bx + 10, by + 10, "ink.1")
    p.px(bx + 9, by, "ink.1")
    if hover:
        for x in range(3, 17):
            p.px(x, 14, "cyan.2")
    return p.image()


def effect_bg(pal, size, ambient: bool) -> Image.Image:
    """Status-effect box: ink plate, 1 px gold (or steel when ambient/beacon) trim, chamfered corners."""
    cv = mk(size, size, pal)
    s = size - 1
    trim = ("steel.3", "steel.1", "steel.2") if ambient else (GOLD_LIT, GOLD_DIM, GOLD_MID)
    cv.rect(0, 0, s, s, "ink.2", 236)
    cv.bevel_rect(0, 0, s, s, "ink.1", "ink.1")
    cv.bevel_rect(1, 1, s - 1, s - 1, trim[0], trim[1], corner=trim[2])
    cv.bevel_rect(2, 2, s - 2, s - 2, "ink.0", "ink.3")
    for x, y in ((0, 0), (s, 0), (0, s), (s, s)):
        cv.a[y, x] = 0
    return cv.image()


# ============================================================================== generate
def generate(ctx):
    pal = ctx.palette
    inv = inventory(pal)
    canvas = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    canvas.paste(inv, (0, 0))
    ctx.put_png(f"{TEX}/container/inventory.png", canvas)
    ctx.add_preview("vanilla_gui", "inventory", inv)

    chest = generic_54(pal)
    ctx.put_png(f"{TEX}/container/generic_54.png", chest)
    ctx.add_preview("vanilla_gui", "generic_54", chest.crop((0, 0, W, 222)))

    for name, fn in (("crafting_table", crafting_table), ("furnace", furnace), ("smoker", furnace),
                     ("blast_furnace", furnace), ("shulker_box", shulker_box), ("dispenser", dispenser),
                     ("hopper", hopper)):
        im = fn(pal)
        c = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
        c.paste(im, (0, 0))
        ctx.put_png(f"{TEX}/container/{name}.png", c)
        if name in ("crafting_table", "furnace", "shulker_box", "dispenser", "hopper"):
            ctx.add_preview("vanilla_gui", name, im)
    for kind in ("furnace", "smoker", "blast_furnace"):
        ctx.put_png(f"{SPR}/container/{kind}/burn_progress.png", burn_progress(pal))
        ctx.put_png(f"{SPR}/container/{kind}/lit_progress.png", lit_progress(pal))

    ctx.put_png(f"{SPR}/hud/hotbar.png", hotbar(pal))
    ctx.put_png(f"{SPR}/hud/hotbar_selection.png", hotbar_selection(pal))
    ctx.put_png(f"{SPR}/hud/hotbar_offhand_left.png", offhand(pal, True))
    ctx.put_png(f"{SPR}/hud/hotbar_offhand_right.png", offhand(pal, False))
    ctx.add_preview("vanilla_gui", "hotbar", hotbar(pal), selection=hotbar_selection(pal))

    nine24 = {"gui": {"scaling": {"type": "nine_slice", "width": 24, "height": 24, "border": 4}}}
    ctx.put_png(f"{SPR}/container/slot_highlight_back.png", slot_highlight(pal, False), nine24)
    ctx.put_png(f"{SPR}/container/slot_highlight_front.png", slot_highlight(pal, True), nine24)

    for vanilla, ours in (("helmet", "helmet"), ("chestplate", "chest"), ("leggings", "legs"), ("boots", "boots")):
        ctx.put_png(f"{SPR}/container/slot/{vanilla}.png", ghost(pal, GHOSTS[ours]))
    ctx.put_png(f"{SPR}/container/slot/shield.png", ghost(pal, SHIELD_GHOST))

    ctx.put_png(f"{SPR}/recipe_book/button.png", recipe_button(pal, False))
    ctx.put_png(f"{SPR}/recipe_book/button_highlighted.png", recipe_button(pal, True))

    nine32 = {"gui": {"scaling": {"type": "nine_slice", "width": 32, "height": 32, "border": 4}}}
    ctx.put_png(f"{SPR}/container/inventory/effect_background.png", effect_bg(pal, 32, False), nine32)
    ctx.put_png(f"{SPR}/container/inventory/effect_background_ambient.png", effect_bg(pal, 32, True), nine32)
    ctx.put_png(f"{SPR}/hud/effect_background.png", effect_bg(pal, 24, False))
    ctx.put_png(f"{SPR}/hud/effect_background_ambient.png", effect_bg(pal, 24, True))

    # default tooltip = RESONA common style
    bg = tooltips.build_background(pal)
    frame = tooltips.build_frame(pal, tooltips.STYLES["common"])
    ctx.put_png(f"{SPR}/tooltip/background.png", bg, {
        "gui": {"scaling": {"type": "nine_slice", "width": tooltips.SIZE, "height": tooltips.SIZE,
                            "border": tooltips.BG_BORDER, "stretch_inner": True}}})
    ctx.put_png(f"{SPR}/tooltip/frame.png", frame, {
        "gui": {"scaling": {"type": "nine_slice", "width": tooltips.SIZE, "height": tooltips.SIZE,
                            "border": tooltips.BORDER, "stretch_inner": True}}})
