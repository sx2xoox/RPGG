"""Vanilla workstation screens (assets/minecraft/textures/gui/container/... + their sub-sprites).

Batch "vanilla-rest" (docs/ART.md §16): anvil, smithing table, grindstone, enchanting table, brewing stand,
beacon, villager/wandering-trader merchant, loom, stonecutter, cartography table. Every screen uses the ink
panel vocabulary of §6/§15 (frame + corner gems, recessed wells, brass name plates behind the fixed #404040
vanilla labels) and gets ONE station motif that says what the table is for (§1: motifs in 1-2 places):

    anvil         steel anvil + hammer inlay (top-left, where vanilla draws its hammer)
    smithing      bronze forge niche behind the armour-stand preview + tongs-and-ingot inlay
    grindstone    whetstone wheel between two oak posts, the two input wells set into the wheel
    enchanting    lectern alcove behind the floating book (cyan resonance glow on the sill)
    brewing       copper still: pipes from the ingredient well into the three flask wells
    beacon        resonance tower: tier steps beside each power row, crowned spire on the secondary panel
    merchant      ledger tray for the offers + gold balance-scale inlay
    loom          oak loom frame with warp threads around the three input wells, banner rod in the preview niche
    stonecutter   saw-blade inlay under the input well
    cartography   parchment desk with an engraved compass rose under the map preview

Geometry is taken from the 26.4 client (``*Screen`` classes: label positions, sprite blits) and the slot
positions of the vanilla textures (wells = the 18x18 #373737 boxes). Labels drawn by the client:

    title          (titleLabelX, titleLabelY), #404040, no shadow -> brass plate
    "Inventory"    (inventoryLabelX, imageHeight - 94) -> brass plate + engraved rule
    beacon         "Primary/Secondary Power" centred at x 62/169, y 10, #E0E0E0 -> dark panels
    merchant       title centred at 187, "Trades" centred at 53, inventory label at (107, 72)

All sprite sizes equal the vanilla ones (blitSprite stretches otherwise).
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

from .draw import Canvas, bevel_tones, gem_tones
from .gui_icons import ghost
from .menu_kit import BODY, BODY_DARK, BODY_LIT, BODY_SHADE, GEM, GOLD_DIM, GOLD_LIT, GOLD_MID, METAL, Painter
from .menus import bell_emblem
from .vanilla_gui import arrow_mask, big_well, flame_mask

TEX = "assets/minecraft/textures/gui"
SPR = TEX + "/sprites"


# ============================================================================================ kit
def mk(w: int, h: int, pal) -> Painter:
    p = Painter(1, pal)
    p.a = np.zeros((h, w, 4), dtype=np.uint8)
    p.w, p.h = w, h
    return p


def mask(rows) -> np.ndarray:
    w = max(len(r) for r in rows)
    return np.array([[c not in ". " for c in r.ljust(w)] for r in rows])


class Sheet(Painter):
    """Painter with an arbitrary size: the ink panel frame of §6 for any vanilla screen."""

    def __init__(self, w: int, h: int, pal):
        Canvas.__init__(self, w, h, pal)
        self.rows = 3

    # ------------------------------------------------------------------ frame
    def frame(self):
        w, h = self.w, self.h
        self.rect(0, 0, w - 1, h - 1, BODY)
        self.bevel_rect(0, 0, w - 1, h - 1, "ink.1", "ink.1")
        self.bevel_rect(1, 1, w - 2, h - 2, GOLD_LIT, GOLD_DIM, corner=GOLD_MID)
        self.bevel_rect(2, 2, w - 3, h - 3, "ink.0", "ink.0")
        self.bevel_rect(3, 3, w - 4, h - 4, BODY_LIT, BODY_SHADE)
        for x, y in ((0, 0), (1, 0), (0, 1), (w - 1, 0), (w - 2, 0), (w - 1, 1),
                     (0, h - 1), (1, h - 1), (0, h - 2), (w - 1, h - 1), (w - 2, h - 1), (w - 1, h - 2)):
            self.a[y, x] = 0
        for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            self.px(x, y, "ink.1")

    def corners(self, gem="cyan"):
        w, h = self.w, self.h
        arm = 13
        for fx, fy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            for t in range(4, arm):
                x = t if not fx else w - 1 - t
                y = 1 if not fy else h - 2
                self.px(x, y, "ink.1")
                self.px(x, y + (1 if not fy else -1), GOLD_LIT if not fy else GOLD_MID)
                self.px(x, y + (2 if not fy else -2), "ink.1")
                x2 = 1 if not fx else w - 2
                y2 = t if not fy else h - 1 - t
                self.px(x2, y2, "ink.1")
                self.px(x2 + (1 if not fx else -1), y2, GOLD_LIT if not fx else GOLD_MID)
                self.px(x2 + (2 if not fx else -2), y2, "ink.1")
            self.px(arm if not fx else w - 1 - arm, 2 if not fy else h - 3, "ink.1")
            self.px(2 if not fx else w - 3, arm if not fy else h - 1 - arm, "ink.1")
            self.diamond(3 if not fx else w - 4, 3 if not fy else h - 4, 3, "gold", gem, 1)

    # ------------------------------------------------------------------ inventory
    def inventory_at(self, x: int, y: int):
        """Player inventory wells for the client's slot item positions (x, y) (= addStandardInventorySlots
        arguments): 3 rows, hotbar 58 px lower. Wells are the 18x18 boxes one pixel up-left of the items."""
        x, y = x - 1, y - 1
        self.tray(x - 1, y - 1, x + 162, y + 54)
        self.tray(x - 1, y + 57, x + 162, y + 76)
        for r in range(3):
            for c in range(9):
                self.well(x + 18 * c, y + 18 * r)
        for c in range(9):
            self.well(x + 18 * c, y + 58)

    # ------------------------------------------------------------------ labels
    def label(self, x, y, w, rule_to=None):
        """Brass plate behind a vanilla label whose text top is y + 1 (text x = plate x + 3), plus an
        engraved rule with a gold stud running to ``rule_to``."""
        self.name_plate(x, y, w)
        if rule_to:
            ry = y + 4
            x0 = x + w + 7
            if rule_to - x0 > 6:
                self.hline(x0, rule_to, ry, "ink.1")
                self.hline(x0, rule_to, ry + 1, BODY_LIT)
                self.diamond(rule_to + 3, ry, 2, "gold")

    def center_plate(self, cx, y, w):
        """Symmetric brass plate (pointed at both ends) for a centred vanilla label; text rows y+1..y+8."""
        x0, x1 = cx - w // 2, cx - w // 2 + w - 1
        self.rect(x0, y, x1, y + 9, "gold.3")
        self.hline(x0, x1, y, "gold.4")
        self.hline(x0, x1, y + 9, "gold.2")
        self.hline(x0, x1, y - 1, "ink.1")
        self.hline(x0, x1, y + 10, "ink.1")
        for j in range(10):
            n = int(4.5 - abs(j - 4.5))
            for k in range(n):
                self.px(x1 + 1 + k, y + j, "gold.3" if j < 5 else "gold.2")
                self.px(x0 - 1 - k, y + j, "gold.4" if j < 5 else "gold.3")
            self.px(x1 + 1 + n, y + j, "ink.1")
            self.px(x0 - 1 - n, y + j, "ink.1")
        self.px(x1 + 1, y, "gold.4")
        self.px(x0 - 1, y + 9, "gold.3")

    def inv_label(self, y, rule_to=None, w=46):
        """Plate behind the vanilla "Inventory" label drawn at (8, y)."""
        self.label(5, y - 1, w, rule_to if rule_to is not None else self.w - 12)

    # ------------------------------------------------------------------ wells
    def ring_well(self, x, y, metal="gold"):
        ramp = METAL[metal]
        self.bevel_rect(x - 2, y - 2, x + 19, y + 19, "ink.1", "ink.1")
        self.bevel_rect(x - 1, y - 1, x + 18, y + 18, ramp[3], ramp[1], corner=ramp[2])
        self.well(x, y)

    def big(self, x, y, metal="gold"):
        big_well(self, x, y, metal)

    def engrave(self, m, x, y):
        self.deboss(m, x, y, floor="ink.1", shadow="ink.0")

    def arrow(self, x, y):
        """Engraved 24x16 progress arrow channel (same silhouette as the furnace arrow)."""
        self.engrave(arrow_mask(), x, y)

    def plus(self, cx, cy):
        m = np.zeros((11, 11), dtype=bool)
        m[4:7, :] = True
        m[:, 4:7] = True
        self.engrave(m, cx - 5, cy - 5)

    def recess(self, x0, y0, x1, y1, floor="ink.1"):
        """Deep display recess (inclusive): ink outline, shadowed top/left, lit lip bottom/right."""
        self.rect(x0, y0, x1, y1, floor)
        self.bevel_rect(x0, y0, x1, y1, "ink.0", BODY_LIT)
        self.hline(x0 + 1, x1 - 1, y0 + 1, "ink.0")
        self.vline(x0 + 1, y0 + 1, y1 - 1, "ink.0")

    def trim_recess(self, x0, y0, x1, y1, metal="gold", floor="ink.1"):
        ramp = METAL[metal]
        self.bevel_rect(x0 - 2, y0 - 2, x1 + 2, y1 + 2, "ink.1", "ink.1")
        self.bevel_rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, ramp[2], ramp[0], corner=ramp[1])
        self.recess(x0, y0, x1, y1, floor)

    def inlay_rows(self, rows, x, y, metal="gold"):
        self.inlay(mask(rows), x, y, metal)

    def paint(self, rows, x, y, keys):
        """Hand-placed pixel block with explicit colours ('.' / ' ' transparent)."""
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch not in ". ":
                    self.px(x + i, y + j, keys[ch])

    def outline_of(self, m, x, y, ref="ink.1"):
        pad = np.pad(m, 1)
        near = pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]
        hh, ww = m.shape
        for j in range(-1, hh + 1):
            for i in range(-1, ww + 1):
                inside = 0 <= j < hh and 0 <= i < ww and m[j, i]
                if inside:
                    continue
                touch = False
                for dj, di in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    jj, ii = j + dj, i + di
                    if 0 <= jj < hh and 0 <= ii < ww and m[jj, ii]:
                        touch = True
                if touch:
                    self.px(x + i, y + j, ref)


def on256(img: Image.Image, w=256, h=256) -> Image.Image:
    c = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    c.paste(img, (0, 0))
    return c


def finish(p: Sheet, gem="cyan") -> Image.Image:
    p.corners(gem)
    return p.image()


# ============================================================================================ emblems
ANVIL = [
    "......##################",
    "..######################",
    "....####################",
    ".........###########....",
    "..........#########.....",
    "..........#########.....",
    ".........###########....",
    ".......###############..",
    "......#################.",
]
HAMMER_HEAD = [
    ".####.",
    "######",
    "######",
    "######",
    ".####.",
]


def diag_tool(p: Sheet, x, y, n, head, head_metal="steel", handle=("wood.3", "wood.2", "wood.1"), thick=3):
    """Tool on a 1:1 diagonal: handle from (x, y) going up-right for n px, a head of ``head`` px laid
    perpendicular across the top end (thick px wide), steel inlay with outline; light from the top-left."""
    hm = np.zeros((n + head + 6, n + head + 6), dtype=bool)
    ox, oy = 2, n + 2
    for k in range(n):
        hm[oy - k, ox + k] = True
        hm[oy - k, ox + k + 1] = True
    tx, ty = ox + n, oy - n
    # head: a solid rectangle rotated 45 deg (long axis along (1, 1), across the handle's (1, -1)), sampled
    # in rotated coordinates so both pixel parities are filled (a lattice walk left a checkerboard of holes)
    yy, xx = np.mgrid[0:hm.shape[0], 0:hm.shape[1]]
    a = ((xx - tx) + (yy - ty)) / 2.0
    b = ((xx - tx) - (yy - ty)) / 2.0
    head_m = (a >= -head / 2.0) & (a < head / 2.0) & (b >= -thick / 2.0) & (b < thick / 2.0 - 0.5)
    handle_m = hm & ~head_m
    full = handle_m | head_m
    p.outline_of(full, x - ox, y - oy)
    tone = bevel_tones(handle_m)
    for yy, xx in zip(*np.nonzero(handle_m)):
        p.px(x - ox + xx, y - oy + yy, handle[0] if tone[yy, xx] >= 3 else handle[1] if tone[yy, xx] == 2 else handle[2])
    ramp = METAL[head_metal]
    tone = bevel_tones(head_m)
    for yy, xx in zip(*np.nonzero(head_m)):
        p.px(x - ox + xx, y - oy + yy, ramp[[0, 1, 2, 3][tone[yy, xx]]] if tone[yy, xx] >= 0 else ramp[2])


def shade_faces(p: Sheet, m, x, y, ramp, outline=True):
    """Solid metal body with a 4-step directional ramp: base = ramp[2] (not the highlight), lit top/left
    edges ramp[3], shaded bottom/right ramp[1], concave corners ramp[0]. Large bodies keep a mid tone."""
    m = np.asarray(m, dtype=bool)
    if outline:
        p.outline_of(m, x, y)
    tone = bevel_tones(m)
    for yy, xx in zip(*np.nonzero(m)):
        p.px(x + xx, y + yy, ramp[tone[yy, xx]])


STEEL4 = ("steel.0", "steel.1", "steel.2", "steel.3")


def anvil_emblem(p: Sheet, x, y):
    """Steel anvil with a smith's hammer leaning across it (top-left of the anvil screen). The anvil has a
    lit striking face, a mid-steel body, a cast shadow under the face onto the waist and a shaded foot."""
    diag_tool(p, x + 14, y + 13, 9, 7)
    m = mask(ANVIL)
    shade_faces(p, m, x, y + 14, STEEL4)
    p.hline(x + 7, x + 21, y + 14, "ui.3")          # striking face glint
    p.hline(x + 3, x + 6, y + 15, "steel.3")        # horn top
    p.hline(x + 10, x + 20, y + 17, "steel.1")      # shadow of the face on the waist
    p.vline(x + 10, y + 18, y + 19, "steel.3")      # lit left edge of the waist
    p.hline(x + 8, x + 20, y + 21, "steel.3")       # top of the foot


INGOT = [              # hand-placed white-hot ingot on the anvil: lit top face, glowing front, cooler right end
    "..oooooooooooo..",
    ".o554444444443o.",
    "o33333333333332o",
    "o32222222222211o",
    "oooooooooooooooo",
]
INGOT_KEYS = {"o": "ink.1", "5": "gold.5", "4": "fire.2", "3": "fire.1", "2": "fire.0", "1": "bronze.1"}


def smith_emblem(p: Sheet, x, y):
    """Glowing ingot struck by a hammer, three sparks (smithing table, top-left); the ingot sits on a short
    steel anvil face so the heat reads as forging, not as a loaf."""
    p.paint(INGOT, x + 1, y + 14, INGOT_KEYS)
    face = mask(["####################", ".##################.", "....###########....."])
    shade_faces(p, face, x - 1, y + 20, STEEL4)
    p.hline(x, x + 17, y + 20, "steel.3")
    diag_tool(p, x + 1, y + 11, 7, 7)
    for sx, sy, c in ((x + 17, y + 10, "gold.5"), (x + 20, y + 13, "fire.2"), (x + 19, y + 7, "fire.1")):
        p.px(sx, sy, c)


SCALES = [
    # balance: finial, beam, cords, two pans, pillar and foot (gold inlay mask)
    ".........##.........",
    "....############....",
    "...#....##.....#....",
    "..#.#...##....#.#...",
    ".#...#..##...#...#..",
    "#.....#.##..#.....#.",
    "#######.##..#######.",
    ".#####..##...#####..",
    ".........##.........",
    "........####........",
    "......########......",
]


# ============================================================================================ ghosts
GHOST = {
    "potion": [
        "...####...",
        "...#..#...",
        "...####...",
        "....##....",
        "...####...",
        "..######..",
        ".########.",
        "##########",
        "##########",
        "##########",
        ".########.",
        "..######..",
    ],
    "brewing_fuel": [
        "....#.....",
        "....##....",
        "...###....",
        "...####.#.",
        "..#####.##",
        "..########",
        ".####.####",
        ".###..####",
        "####...###",
        "###....###",
        "###.....##",
        ".##....##.",
        "..######..",
    ],
    "lapis_lazuli": [
        "....##....",
        "...####...",
        "..######..",
        ".########.",
        "##########",
        "##########",
        ".########.",
        "..######..",
        "...####...",
        "....##....",
    ],
    "banner": [
        "############",
        ".##########.",
        ".##########.",
        ".##########.",
        ".##########.",
        ".##########.",
        ".##########.",
        ".##########.",
        ".####..####.",
        ".###....###.",
        ".##......##.",
    ],
    "dye": [
        "....##....",
        "...####...",
        "...####...",
        "..######..",
        ".########.",
        ".########.",
        "##########",
        "##########",
        ".########.",
        "..######..",
    ],
    "banner_pattern": [
        "##########",
        "##########",
        "##......##",
        "##.####.##",
        "##.#..#.##",
        "##.####.##",
        "##......##",
        "##########",
        "##########",
        "#.#.#.#.#.",
    ],
    "smithing_template_armor_trim": [
        "..########..",
        ".##########.",
        "###......###",
        "##..####..##",
        "##.######.##",
        "##.##..##.##",
        "##.######.##",
        "##..####..##",
        "###......###",
        ".##########.",
        "..########..",
    ],
    "smithing_template_netherite_upgrade": [
        "..########..",
        ".##########.",
        "###......###",
        "##....##..##",
        "##...###..##",
        "##..##.##.##",
        "##.##...####",
        "##..........",
        "###......###",
        ".##########.",
        "..########..",
    ],
    "ingot": [
        "....########",
        "...#########",
        "..##########",
        ".##########.",
        "##########..",
    ],
    "diamond": [
        "..######..",
        ".########.",
        "##########",
        ".########.",
        "..######..",
        "...####...",
        "....##....",
    ],
    "emerald": [
        "...####...",
        "..######..",
        ".########.",
        ".########.",
        ".########.",
        ".########.",
        "..######..",
        "...####...",
    ],
    "quartz": [
        ".....##...",
        "....####..",
        "...######.",
        "..#######.",
        ".########.",
        "########..",
        ".######...",
        "..####....",
    ],
    "redstone_dust": [
        "..#....#..",
        ".###..##..",
        "..#######.",
        "..######..",
        ".#######..",
        "########..",
        ".##..###..",
        "......#...",
    ],
    "amethyst_shard": [
        ".......##",
        "......###",
        ".....###.",
        "....####.",
        "...####..",
        "..####...",
        ".####....",
        "####.....",
        ".##......",
    ],
    "sword": [
        "..........##",
        ".........###",
        "........###.",
        ".......###..",
        "......###...",
        ".....###....",
        "#...###.....",
        "##.###......",
        ".####.......",
        "..##........",
        ".####.......",
        "##..##......",
    ],
    "axe": [
        ".....####...",
        "....######..",
        "...#######..",
        "...########.",
        "....#######.",
        "....##.###..",
        "...##.......",
        "..##........",
        ".##.........",
        "##..........",
    ],
    "pickaxe": [
        "...######...",
        ".##########.",
        "##...##...##",
        "#....##....#",
        ".....##.....",
        ".....##.....",
        ".....##.....",
        ".....##.....",
        ".....##.....",
        ".....##.....",
    ],
    "hoe": [
        "....######..",
        "...#######..",
        "........##..",
        ".......##...",
        "......##....",
        ".....##.....",
        "....##......",
        "...##.......",
        "..##........",
        ".##.........",
    ],
    "shovel": [
        ".......####.",
        "......#####.",
        "......#####.",
        ".......###..",
        "......##....",
        ".....##.....",
        "....##......",
        "...##.......",
        "..##........",
        ".##.........",
    ],
    "spear": [
        "..........##",
        ".........###",
        "........####",
        ".......###..",
        "......##....",
        ".....##.....",
        "....##......",
        "...##.......",
        "..##........",
        ".##.........",
    ],
}


# ============================================================================================ shared sprites
def error_cross(pal, w=28, h=21) -> Image.Image:
    """Red seal cross over the engraved arrow (blocked combine): 2 px bars in the hp ramp, ink outline.
    Transparent elsewhere so the engraved channel below stays visible."""
    cv = mk(w, h, pal)
    m = np.zeros((h, w), dtype=bool)
    cx, cy, r = (w - 1) / 2, (h - 1) / 2, min(w, h) // 2 - 2
    for t in np.linspace(-r, r, 400):
        for s in (1, -1):
            x, y = cx + t, cy + s * t
            for ox in (0, 1):
                xi, yi = int(round(x - 0.5)) + ox, int(round(y))
                if 0 <= xi < w and 0 <= yi < h:
                    m[yi, xi] = True
    tone = bevel_tones(m)
    ramp = ["hp.0", "hp.1", "hp.2", "hp.3"]
    cv.outline_of = Sheet.outline_of.__get__(cv)
    cv.outline_of(m, 0, 0)
    for j in range(h):
        for i in range(w):
            if m[j, i]:
                cv.px(i, j, ramp[tone[j, i]] if tone[j, i] >= 0 else ramp[2])
    return cv.image()


def scroller(pal, w, h, enabled=True) -> Image.Image:
    """Grip for list scrollbars (loom/stonecutter/creative 12x15, merchant 6x27): gold plate with an
    engraved grip; disabled = iron."""
    cv = mk(w, h, pal)
    ramp = METAL["gold"] if enabled else ["ink.3", "ink.4", "ink.5", "ink.6", "ink.6"]
    cv.rect(0, 0, w - 1, h - 1, ramp[2])
    cv.bevel_rect(0, 0, w - 1, h - 1, "ink.1", "ink.1")
    cv.bevel_rect(1, 1, w - 2, h - 2, ramp[3], ramp[0], corner=ramp[1])
    for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        cv.a[y, x] = 0
    mid = h // 2
    for dy in (-2, 0, 2):
        cv.hline(2, w - 3, mid + dy, ramp[0])
        cv.hline(2, w - 3, mid + dy + 1, ramp[3] if enabled else ramp[4])
    return cv.image()


def track(p: Sheet, x0, y0, x1, y1):
    """Recessed scrollbar track (inclusive)."""
    p.rect(x0, y0, x1, y1, "ink.1")
    p.bevel_rect(x0, y0, x1, y1, "ink.0", BODY_LIT)


# ============================================================================================ anvil
def anvil(pal) -> Image.Image:
    p = Sheet(176, 166, pal)
    p.frame()
    anvil_emblem(p, 12, 10)
    p.label(57, 5, 30, rule_to=164)             # title "모루" at (60, 6)
    # name field sprite covers (59, 20)-(168, 35): give it a recessed bed one pixel larger
    p.recess(58, 19, 169, 36)
    p.tray(24, 44, 154, 65)
    p.well(26, 46)
    p.plus(59, 55)
    p.well(75, 46)
    p.arrow(101, 47)
    p.ring_well(133, 46)
    # no rule after "가방": the client right-aligns the repair-cost line (with its own dark box) at
    # (168, 69) and it grows leftwards past x 90 for two-digit costs and "너무 비쌉니다!"
    p.inv_label(72, rule_to=False)
    p.inventory_at(8, 84)
    return finish(p)


# ============================================================================================ smithing
def forge_niche(p: Sheet, x0, y0, x1, y1):
    """Bronze-framed forge niche behind the armour-stand preview: deep ink back wall, ember glow along the
    floor, riveted bronze lintel and posts, small stone plinth."""
    p.recess(x0, y0, x1, y1, "ink.1")
    for x in range(x0 + 2, x1 - 1):
        p.px(x, y0 + 2, "ink.0")
    # ember glow: two rows of warm light at the back floor (fire ramp, alpha-free palette tones)
    for x in range(x0 + 2, x1 - 1):
        p.px(x, y1 - 10, "rust.0")
        p.px(x, y1 - 9, "rust.1")
    # plinth (stone): 3 rows
    p.rect(x0 + 6, y1 - 7, x1 - 6, y1 - 3, "ash.2")
    p.hline(x0 + 6, x1 - 6, y1 - 7, "ash.4")
    p.hline(x0 + 6, x1 - 6, y1 - 6, "ash.3")
    p.vline(x1 - 6, y1 - 6, y1 - 3, "ash.1")
    p.hline(x0 + 6, x1 - 6, y1 - 3, "ash.1")
    p.bevel_rect(x0 + 5, y1 - 8, x1 - 5, y1 - 2, "ink.0", "ink.0")
    # bronze posts and lintel (outside the recess)
    ramp = METAL["bronze"]
    for x in (x0 - 3, x1 + 1):
        p.rect(x, y0 - 1, x + 2, y1 + 1, ramp[1])
        p.vline(x, y0 - 1, y1 + 1, ramp[2])
        p.vline(x + 2, y0 - 1, y1 + 1, ramp[0])
        p.vline(x - 1, y0 - 3, y1 + 2, "ink.1")
        p.vline(x + 3, y0 - 3, y1 + 2, "ink.1")
        for ry in range(y0 + 4, y1, 12):
            p.px(x + 1, ry, ramp[3])
    p.rect(x0 - 3, y0 - 4, x1 + 3, y0 - 2, ramp[2])
    p.hline(x0 - 3, x1 + 3, y0 - 4, ramp[3])
    p.hline(x0 - 3, x1 + 3, y0 - 2, ramp[1])
    p.hline(x0 - 4, x1 + 4, y0 - 5, "ink.1")
    p.hline(x0 - 4, x1 + 4, y0 - 1, "ink.1")
    p.vline(x0 - 4, y0 - 5, y0 - 1, "ink.1")
    p.vline(x1 + 4, y0 - 5, y0 - 1, "ink.1")
    for rx in (x0 - 1, (x0 + x1) // 2, x1 + 1):
        p.px(rx, y0 - 3, ramp[3])
    p.diamond((x0 + x1) // 2, y0 - 3, 1, "gold", None)


def smithing(pal) -> Image.Image:
    p = Sheet(176, 166, pal)
    p.frame()
    smith_emblem(p, 12, 9)
    p.label(41, 14, 46)                          # title "단조대" at (44, 15)
    p.tray(5, 45, 62, 66)
    for x in (7, 25, 43):
        p.well(x, 47)
    p.arrow(67, 48)
    p.ring_well(97, 47)
    forge_niche(p, 122, 21, 160, 77)
    p.inv_label(72, rule_to=108)
    p.inventory_at(8, 84)
    return finish(p)


# ============================================================================================ grindstone
def grindstone_wheel(p: Sheet):
    """Oak frame with two posts and a whetstone wheel between them; the input wells sit on the wheel."""
    cx, cy, r = 56.5, 37.0, 23.5
    # wheel (ash ramp stone): rim ring + face, light from the top-left
    for y in range(11, 64):
        for x in range(30, 84):
            d = math.hypot(x - cx, y - cy)
            if d > r + 1:
                continue
            if d > r:
                p.px(x, y, "ink.1")
                continue
            ang = math.atan2(y - cy, x - cx)
            lit = math.cos(ang + math.radians(135))
            if d > r - 2:
                p.px(x, y, "ash.4" if lit > 0.45 else "ash.3" if lit > -0.35 else "ash.2")
            elif d > r - 3:
                p.px(x, y, "ash.1")
            else:
                p.px(x, y, "ash.3" if lit > 0.6 and d > r - 6 else "ash.2")
    # grit ring engraved on the face
    for t in range(0, 360, 2):
        a = math.radians(t)
        x, y = int(round(cx + (r - 7) * math.cos(a))), int(round(cy + (r - 7) * math.sin(a)))
        lit = math.cos(a + math.radians(135))
        p.px(x, y, "ash.1" if lit > 0 else "ash.3")
    # oak posts (left and right) with a crossbar foot
    ramp = ["wood.0", "wood.1", "wood.2", "wood.3"]
    for x0 in (30, 76):
        p.rect(x0, 26, x0 + 7, 71, ramp[1])
        p.vline(x0 + 1, 26, 70, ramp[3])
        p.vline(x0 + 2, 26, 70, ramp[2])
        p.vline(x0 + 6, 27, 71, ramp[0])
        p.bevel_rect(x0 - 1, 25, x0 + 8, 72, "ink.1", "ink.1")
        p.hline(x0, x0 + 7, 26, ramp[3])
        # iron band
        for y in (33, 60):
            p.hline(x0, x0 + 7, y, "steel.2")
            p.hline(x0, x0 + 7, y + 1, "steel.1")
            p.px(x0 + 3, y, "steel.3")
    # iron axle from the posts into the wheel hub
    for x in list(range(38, 47)) + list(range(67, 76)):
        p.px(x, 36, "steel.3")
        p.px(x, 37, "steel.1")
        p.px(x, 35, "ink.1")
        p.px(x, 38, "ink.1")
    p.well(48, 18)
    p.well(48, 39)


def grindstone(pal) -> Image.Image:
    p = Sheet(176, 166, pal)
    p.frame()
    p.label(5, 5, 30, rule_to=None)              # title "숫돌" at (8, 6)
    p.hline(92, 164, 10, "ink.1")
    p.hline(92, 164, 11, BODY_LIT)
    p.diamond(167, 10, 2, "gold")
    grindstone_wheel(p)
    p.arrow(94, 33)
    p.ring_well(128, 33)
    p.inv_label(72)
    p.inventory_at(8, 84)
    return finish(p)


# ============================================================================================ enchanting
def lectern_alcove(p: Sheet, x0, y0, x1, y1):
    """Alcove behind the floating enchanting book: segmental arch, deep back wall, gold arch hairline with a
    cyan keystone, cyan resonance glow on the sill (the client draws the book inside (14,14)-(52,45))."""
    cx = (x0 + x1) / 2
    hw = (x1 - x0) / 2 + 0.5
    R = hw * 1.25
    cy = y0 + R
    spring = cy - math.sqrt(R * R - hw * hw)
    m = np.zeros((p.h, p.w), dtype=bool)
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if y >= spring or math.hypot(x + 0.5 - (cx + 0.5), y - cy) <= R:
                m[y, x] = True
    p.outline_of(m[y0 - 1:y1 + 2, x0 - 1:x1 + 2], x0 - 1, y0 - 1)
    pad = np.pad(m, 1)
    inner = m & pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:]
    pad2 = np.pad(inner, 1)
    inner2 = inner & pad2[:-2, 1:-1] & pad2[2:, 1:-1] & pad2[1:-1, :-2] & pad2[1:-1, 2:]
    ys, xs = np.nonzero(m)
    for y, x in zip(ys, xs):
        if not inner[y, x]:
            p.px(x, y, GOLD_LIT if (x < cx and y < y1 - 3) else GOLD_DIM)
        elif not inner2[y, x]:
            p.px(x, y, "ink.0")
        else:
            p.px(x, y, "ink.1" if y >= y1 - 8 else "ink.0")
    # sill glow (resonance) and stone sill
    for x in range(x0 + 2, x1 - 1):
        p.px(x, y1 - 4, "cyan.1")
        p.px(x, y1 - 3, "cyan.2" if abs(x - cx) < hw - 6 else "cyan.1")
    p.hline(x0 + 1, x1 - 1, y1 - 2, "ink.0")
    p.diamond(int(round(cx)), y0, 1, "gold", "cyan", 0)


def enchanting(pal) -> Image.Image:
    p = Sheet(176, 166, pal)
    p.frame()
    p.label(5, 5, 46)                            # title at (8, 6)
    lectern_alcove(p, 12, 17, 54, 44)
    p.tray(12, 45, 53, 65)
    p.well(14, 46)
    p.well(34, 46)
    # option column (three 108x19 buttons at (60, 14 + 19 i)) on a recessed rail
    p.recess(58, 12, 169, 72)
    p.inv_label(72, rule_to=None)
    p.inventory_at(8, 84)
    return finish(p)


def enchant_slot(pal, state) -> Image.Image:
    """108x19 option strip. Text colours are fixed by the client: active #685E4A (needs a light ground),
    hovered #FFFF80 (needs a dark ground), disabled #342F25 (faint on aged parchment)."""
    w, h = 108, 19
    cv = mk(w, h, pal)
    if state == "normal":
        face, lit, dim, trim = "parch.3", "parch.4", "parch.2", ("gold.3", "gold.1")
    elif state == "hover":
        face, lit, dim, trim = "cyan.1", "cyan.2", "cyan.0", ("gold.5", "gold.2")
    else:
        face, lit, dim, trim = "parch.0", "parch.1", "ink.4", ("ink.6", "ink.4")
    cv.rect(0, 0, w - 1, h - 1, face)
    cv.bevel_rect(0, 0, w - 1, h - 1, trim[0], trim[1])
    cv.bevel_rect(1, 1, w - 2, h - 2, lit, dim)
    # level medallion seat (x 1..16): slightly darker disc behind the 16x16 level sprite
    for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        cv.px(x, y, "ink.1")
    if state == "hover":
        cv.hline(18, w - 4, h - 3, "cyan.3")
    return cv.image()


def enchant_level(pal, n, enabled) -> Image.Image:
    """Level medallions 1-3: gold-ringed resonance gem with n engraved pips (disabled: iron, dark gem)."""
    cv = mk(16, 16, pal)
    cx = cy = 7.5
    ring = METAL["gold"] if enabled else ["ink.3", "ink.4", "ink.5", "ink.6", "ink.6"]
    gem = GEM["cyan"] if enabled else ["ink.1", "ink.2", "ink.3", "ink.4", "ink.5"]
    gm = np.zeros((16, 16), dtype=bool)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            ang = math.atan2(y - cy, x - cx)
            lit = math.cos(ang + math.radians(135))
            if d <= 7.4 and d > 6.4:
                cv.px(x, y, "ink.1")
            elif d <= 6.4 and d > 4.6:
                cv.px(x, y, ring[3] if lit > 0.5 else ring[2] if lit > -0.3 else ring[1] if lit > -0.8 else ring[0])
            elif d <= 4.6 and d > 3.8:
                cv.px(x, y, "ink.1")
            elif d <= 3.8:
                gm[y, x] = True
    gt = gem_tones(gm)
    for y in range(16):
        for x in range(16):
            if gm[y, x]:
                cv.px(x, y, gem[gt[y, x]])
    # pips on the ring top (n = 1..3), engraved dark
    pips = {1: [(7, 2)], 2: [(5, 2), (10, 2)], 3: [(4, 3), (7, 1), (11, 3)]}[n]
    for x, y in pips:
        cv.px(x, y, "ink.1")
        cv.px(x + 1, y, "ink.1")
        cv.px(x, y + 1, ring[4] if enabled else "ink.5")
    return cv.image()


# ============================================================================================ brewing
def brewing(pal) -> Image.Image:
    p = Sheet(176, 166, pal)
    p.frame()
    p.center_plate(88, 5, 60)                    # title centred
    # fuel well + engraved fuel gauge (sprite 18x4 at (60, 44))
    p.ring_well(16, 16, "bronze")
    # copper pipes: ingredient well -> three flask wells (engraved channel with a copper inlay)
    pipe = np.zeros((p.h, p.w), dtype=bool)
    pipe[34:46, 86:88] = True                    # down from the ingredient well
    pipe[44:46, 63:111] = True                   # manifold
    pipe[44:51, 63:65] = True                    # to the left flask
    pipe[44:51, 109:111] = True                  # to the right flask
    pipe[44:58, 86:88] = True                    # to the middle flask
    pipe[24:26, 36:46] = True                    # fuel line: out of the fuel well
    pipe[24:47, 44:46] = True                    #   down
    pipe[45:47, 44:59] = True                    #   into the fuel gauge
    ys, xs = np.nonzero(pipe)
    tone = bevel_tones(pipe)
    ramp = METAL["bronze"]
    for y, x in zip(ys, xs):
        p.px(x, y, ramp[2] if tone[y, x] >= 3 else ramp[1] if tone[y, x] == 2 else ramp[0])
    p.outline_of(pipe, 0, 0)
    for x, y in ((86, 44), (63, 44), (109, 44)):
        p.diamond(x + 1 if x == 86 else x + 1, y + 1, 1, "bronze")
    # fuel gauge channel, bubbles column, brew arrow channel
    gauge = np.zeros((4, 18), dtype=bool)
    gauge[:, :] = True
    p.engrave(gauge, 60, 44)
    p.engrave(bubbles_mask(), 63, 14)
    p.engrave(brew_mask(), 97, 16)
    p.well(78, 16)
    for x, y in ((55, 50), (78, 57), (101, 50)):
        p.well(x, y)
    p.inv_label(72)
    p.inventory_at(8, 84)
    return finish(p)


def brew_mask() -> np.ndarray:
    m = np.zeros((28, 9), dtype=bool)
    m[0:20, 3:6] = True
    for k in range(8):
        half = 4 - k * 0.55
        m[20 + k, int(round(4 - half)):int(round(4 + half)) + 1] = True
    return m


BUBBLES = [
    "....##......",
    "...#..#.....",
    "...#..#.....",
    "....##......",
    "........##..",
    ".......#..#.",
    "........##..",
    "..##........",
    ".#..#.......",
    ".#..#.......",
    "..##........",
    "......##....",
    ".....#..#...",
    "......##....",
    "...##.......",
    "..#..#......",
    "...##.......",
    "........#...",
    ".......#.#..",
    "........#...",
    "....##......",
    "...#..#.....",
    "....##......",
    "........##..",
    ".......#..#.",
    "........##..",
    ".....##.....",
    "....#..#....",
    ".....##.....",
]


def bubbles_mask() -> np.ndarray:
    m = mask(BUBBLES)
    # the engraved column is a solid rounded channel the bubbles rise through
    ch = np.zeros_like(m)
    ch[:, 1:11] = True
    ch[0, 1] = ch[0, 10] = ch[-1, 1] = ch[-1, 10] = False
    return ch


def bubbles_sprite(pal) -> Image.Image:
    cv = mk(12, 29, pal)
    for j, row in enumerate(BUBBLES):
        for i, ch in enumerate(row):
            if ch == "#":
                top_left = (j > 0 and BUBBLES[j - 1][i] != "#") or (i > 0 and row[i - 1] != "#")
                cv.px(i, j, "cyan.5" if top_left and j < 26 else "cyan.3")
    return cv.image()


def brew_sprite(pal) -> Image.Image:
    cv = mk(9, 28, pal)
    m = brew_mask()
    tone = bevel_tones(m)
    ramp = ["gold.1", "gold.2", "gold.3", "gold.4"]
    for j in range(28):
        for i in range(9):
            if m[j, i]:
                cv.px(i, j, ramp[tone[j, i]] if tone[j, i] >= 0 else ramp[2])
    return cv.image()


def fuel_sprite(pal) -> Image.Image:
    cv = mk(18, 4, pal)
    for x in range(18):
        cv.px(x, 0, "fire.2")
        cv.px(x, 1, "fire.1")
        cv.px(x, 2, "fire.1")
        cv.px(x, 3, "fire.0")
    return cv.image()


# ============================================================================================ beacon
def tier_steps(p: Sheet, cx, base_y, n, crowned=False):
    """Stepped resonance tower of n gold courses (inlay) with a cyan beam spark on top."""
    rows = []
    for k in range(n):
        half = 2 + 3 * k
        rows.append((half, 4))
    y = base_y
    m_all = []
    for k in reversed(range(n)):
        half, hgt = rows[k]
        y -= hgt
        m_all.append((cx - half, y, 2 * half + 1, hgt))
    hh = base_y - y
    ww = max(w for _, _, w, _ in m_all)
    x0 = cx - ww // 2
    m = np.zeros((hh, ww), dtype=bool)
    for (xx, yy, w, hgt) in m_all:
        m[yy - y:yy - y + hgt, xx - x0:xx - x0 + w] = True
    # mid-gold body (a raised inlay is all highlight at this size): lit ledges, shaded right faces
    shade_faces(p, m, x0, y, ("gold.1", "gold.2", "gold.3", "gold.4"))
    # course joints (m_all runs bottom course first): the lower course's top row is a lit ledge where it is
    # exposed and a shaded seam under the course above; one block joint per course, glint on the cap
    for i in range(1, len(m_all)):
        ux, uy, uw, uh = m_all[i]
        lx, ly, lw, lh = m_all[i - 1]
        p.hline(lx + 1, ux - 1, ly, "gold.4")
        p.hline(ux + uw, lx + lw - 2, ly, "gold.3")
        p.hline(ux, ux + uw - 1, ly, "gold.2")
    for i, (xx, yy, w, hgt) in enumerate(m_all):
        if w > 7:
            p.vline(cx + (w // 4 if i % 2 else -(w // 4)), yy + 1, yy + hgt - 2, "gold.2")
    cap = m_all[-1]
    p.px(cap[0], cap[1], "gold.5")
    # beam spark
    top = y
    p.px(cx, top - 1, "cyan.4")
    p.px(cx, top - 2, "cyan.5" if crowned else "cyan.3")
    if crowned:
        for k in range(3, 9):
            p.px(cx, top - k, "cyan.3" if k < 6 else "cyan.2")
        p.px(cx - 1, top - 3, "cyan.2")
        p.px(cx + 1, top - 3, "cyan.2")


def beacon(pal) -> Image.Image:
    p = Sheet(230, 219, pal)
    p.frame()
    # two dark power panels (labels at y 10, #E0E0E0, centred on 62 / 169)
    for x0, x1 in ((9, 114), (117, 220)):
        p.trim_recess(x0 + 1, 8, x1 - 1, 97, "gold", "ink.1")
        p.hline(x0 + 3, x1 - 3, 20, "ink.0")
        p.hline(x0 + 3, x1 - 3, 21, "ink.3")
    # tier markers beside the three primary rows (buttons at y 22 / 47 / 72, x 53..98)
    for k, y in enumerate((22, 47, 72)):
        tier_steps(p, 31, y + 19, k + 1)
    # secondary: crowned four-course spire left of the two buttons (x 144..189, y 47)
    tier_steps(p, 167, 43, 3, crowned=True)
    # payment rail: five accepted items at (20/41/63/86/108, 109) on a tray, studs between, arrow to the well
    p.tray(17, 106, 127, 127)
    for x in (37, 59, 82, 104):
        p.diamond(x + 1, 116, 1, "gold")
    p.ring_well(135, 109)
    # confirm / cancel seats under the buttons (22x22 at (164,107) / (190,107))
    p.inventory_at(36, 137)
    return finish(p)


def beacon_button(pal, state) -> Image.Image:
    w = h = 22
    cv = mk(w, h, pal)
    if state == "normal":
        trim, face, under = ("gold.3", "gold.1", "gold.2"), "ink.3", None
    elif state == "hover":
        trim, face, under = ("gold.5", "gold.2", "gold.3"), "ink.4", "cyan.3"
    elif state == "selected":
        trim, face, under = ("cyan.4", "cyan.2", "cyan.3"), "cyan.0", None
    else:
        trim, face, under = ("ink.6", "ink.4", "ink.5"), "ink.2", None
    cv.rect(0, 0, w - 1, h - 1, face)
    cv.bevel_rect(0, 0, w - 1, h - 1, "ink.1", "ink.1")
    cv.bevel_rect(1, 1, w - 2, h - 2, trim[0], trim[1], corner=trim[2])
    if state == "selected":
        cv.bevel_rect(2, 2, w - 3, h - 3, "ink.0", "cyan.1")
    else:
        cv.bevel_rect(2, 2, w - 3, h - 3, "ink.5" if state != "disabled" else "ink.3", "ink.2")
    if under:
        cv.hline(3, w - 4, h - 3, under)
    for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        cv.a[y, x] = 0
    for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
        cv.px(x, y, "ink.1")
    return cv.image()


CHECK18 = [
    "..............oo",
    ".............o4o",
    "............o43o",
    "...........o43o.",
    "..oo......o43o..",
    ".o4o.....o43o...",
    "o343o...o43o....",
    ".o343o.o43o.....",
    "..o3434432o.....",
    "...o34432o......",
    "....o332o.......",
    ".....o2o........",
    "......o.........",
]
CROSS18 = [
    ".oo.......oo.",
    "o43o.....o43o",
    "o343o...o343o",
    ".o343o.o343o.",
    "..o34343432o.",
    "...o343432o..",
    "....o3432o...",
    "...o343432o..",
    "..o3432o342o.",
    ".o342o.o3432o",
    "o342o...o321o",
    "o21o.....o21o",
    ".oo.......oo.",
]


def mark(pal, rows, ramp) -> Image.Image:
    cv = mk(18, 18, pal)
    keys = {"o": "ink.1", "4": ramp[3], "3": ramp[2], "2": ramp[1], "1": ramp[0]}
    h, w = len(rows), max(len(r) for r in rows)
    ox, oy = (18 - w) // 2, (18 - h) // 2
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch != ".":
                cv.px(ox + i, oy + j, keys[ch])
    return cv.image()


# ============================================================================================ merchant
def merchant(pal) -> Image.Image:
    p = Sheet(276, 166, pal)
    p.frame()
    # trades ledger: label "거래 목록" centred at 53 (y 6), offer buttons 88x20 from (5, 18), scroller 94..99
    p.center_plate(53, 5, 44)
    p.rect(3, 16, 101, 159, BODY_DARK)
    p.bevel_rect(3, 16, 101, 159, "ink.1", BODY_LIT)
    p.rect(4, 17, 92, 158, "ink.1")
    p.bevel_rect(4, 17, 92, 158, "ink.0", "ink.2")
    track(p, 93, 17, 100, 158)
    # title plate centred at 187 (title + " - " + level), xp bar (102x5) at (136, 16) on an engraved bed
    p.center_plate(187, 4, 120)
    p.rect(135, 15, 238, 21, "ink.1")
    p.bevel_rect(135, 15, 238, 21, "ink.0", BODY_LIT)
    # trade wells + arrow + result
    p.tray(133, 34, 180, 55)
    p.well(135, 36)
    p.well(161, 36)
    p.arrow(184, 37)
    p.big(215, 32)
    # balance-scale motif (under the result, right side)
    p.inlay_rows(SCALES, 246, 40, "gold")
    p.label(104, 71, 46, rule_to=258)            # "Inventory" label at (107, 72)
    p.inventory_at(108, 84)
    return finish(p)


def trade_arrow(pal, ok=True) -> Image.Image:
    cv = mk(10, 9, pal)
    m = mask([
        ".....#....",
        ".....##...",
        "#########.",
        "##########",
        "#########.",
        ".....##...",
        ".....#....",
    ])
    tone = bevel_tones(m)
    ramp = ["gold.1", "gold.2", "gold.3", "gold.4"] if ok else ["ink.3", "ink.4", "ink.5", "ink.6"]
    for j in range(7):
        for i in range(10):
            if m[j, i]:
                cv.px(i, j + 1, ramp[tone[j, i]] if tone[j, i] >= 0 else ramp[2])
    if not ok:
        for k in range(7):
            cv.px(2 + k, 1 + k, "hp.2")
            cv.px(8 - k, 1 + k, "hp.2")
            cv.px(3 + k, 1 + k, "hp.1") if k < 6 else None
    return cv.image()


def xp_bar(pal, kind) -> Image.Image:
    cv = mk(102, 5, pal)
    if kind == "background":
        cv.rect(0, 0, 101, 4, "ink.1")
        cv.hline(0, 101, 0, "ink.0")
        cv.hline(0, 101, 4, "ink.3")
        for k in range(1, 5):
            x = int(round(k * 101 / 5))
            cv.vline(x, 1, 3, "ink.0")
    else:
        ramp = ["xp.0", "xp.1", "xp.2", "xp.3"] if kind == "current" else ["cyan.1", "cyan.2", "cyan.3", "cyan.4"]
        for x in range(102):
            cv.px(x, 0, ramp[1])
            cv.px(x, 1, ramp[3])
            cv.px(x, 2, ramp[2])
            cv.px(x, 3, ramp[1])
            cv.px(x, 4, ramp[0])
    return cv.image()


def strike(pal) -> Image.Image:
    cv = mk(9, 2, pal)
    cv.hline(0, 8, 0, "hp.2")
    cv.hline(0, 8, 1, "hp.0")
    return cv.image()


# ============================================================================================ loom
def loom_frame(p: Sheet):
    """Oak loom around the three input wells (8,22)-(52,63): two posts, breast beam and cloth beam, warp
    threads (cloth ramp) running between the beams behind the wells."""
    ramp = ["wood.0", "wood.1", "wood.2", "wood.3"]
    x0, y0, x1, y1 = 8, 21, 52, 64
    # warp field
    p.rect(x0 + 3, y0 + 4, x1 - 3, y1 - 4, "ink.1")
    for x in range(x0 + 4, x1 - 3, 3):
        p.vline(x, y0 + 4, y1 - 4, "cloth.1")
    p.hline(x0 + 3, x1 - 3, y0 + 4, "ink.0")
    # beams (top/bottom) and posts
    for y in (y0, y1 - 3):
        p.rect(x0, y, x1, y + 3, ramp[1])
        p.hline(x0, x1, y, ramp[3])
        p.hline(x0, x1, y + 1, ramp[2])
        p.hline(x0, x1, y + 3, ramp[0])
    for x in (x0, x1 - 2):
        p.rect(x, y0, x + 2, y1, ramp[1])
        p.vline(x, y0, y1, ramp[3])
        p.vline(x + 2, y0 + 1, y1, ramp[0])
    p.bevel_rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, "ink.1", "ink.1")
    for cx, cy in ((x0 + 1, y0 + 1), (x1 - 1, y0 + 1), (x0 + 1, y1 - 1), (x1 - 1, y1 - 1)):
        p.px(cx, cy, "gold.3")
    for x, y in ((12, 25), (32, 25), (22, 44)):
        p.well(x, y)


def banner_niche(p: Sheet, x0, y0, x1, y1):
    p.recess(x0, y0, x1, y1, "ink.1")
    # gold hanging rod across the top with finials
    p.hline(x0 - 1, x1 + 1, y0 + 2, "gold.3")
    p.hline(x0 - 1, x1 + 1, y0 + 3, "gold.1")
    p.diamond(x0 - 1, y0 + 2, 1, "gold")
    p.diamond(x1 + 1, y0 + 2, 1, "gold")


def loom(pal) -> Image.Image:
    p = Sheet(176, 166, pal)
    p.frame()
    p.label(5, 3, 30, rule_to=None)              # title "베틀" at (8, 4)
    loom_frame(p)
    p.recess(58, 11, 117, 70)                    # pattern grid 4x4 x 14 px at (60, 13)
    track(p, 118, 12, 131, 69)
    banner_niche(p, 140, 7, 160, 47)
    p.big(138, 52)
    p.inv_label(72, rule_to=128)                 # stops before the result frame (138, 52)-(163, 77)
    p.inventory_at(8, 84)
    return finish(p)


def pattern_tile(pal, state) -> Image.Image:
    """14x14 pattern button: the client draws the banner-pattern preview inside (x+2..x+11)."""
    cv = mk(14, 14, pal)
    if state == "normal":
        face, lit, dim = "parch.3", "parch.4", "parch.1"
    elif state == "hover":
        face, lit, dim = "parch.4", "parch.5", "gold.2"
    else:
        face, lit, dim = "cyan.2", "cyan.4", "cyan.1"
    cv.rect(0, 0, 13, 13, face)
    cv.bevel_rect(0, 0, 13, 13, lit, dim)
    if state == "selected":
        cv.bevel_rect(0, 0, 13, 13, "cyan.4", "cyan.1")
    return cv.image()


# ============================================================================================ stonecutter
def saw_blade(p: Sheet, cx, cy, r=8):
    m = np.zeros((2 * r + 5, 2 * r + 5), dtype=bool)
    c = r + 2
    for y in range(2 * r + 5):
        for x in range(2 * r + 5):
            d = math.hypot(x - c, y - c)
            a = math.degrees(math.atan2(y - c, x - c)) % 360
            tooth = (a % 30) < 12                  # ratchet teeth: 12 deg on, 18 deg off
            if d <= r - 0.5 or (d <= r + 1.5 and tooth):
                m[y, x] = True
    hole = np.zeros_like(m)
    groove = np.zeros_like(m)
    for y in range(2 * r + 5):
        for x in range(2 * r + 5):
            d = math.hypot(x - c, y - c)
            if d <= 1.6:
                hole[y, x] = True
            elif 3.6 <= d < 4.6:
                groove[y, x] = True
    # mid-steel disc (a raised inlay would be all highlight at this size), engraved hub ring, dark arbor hole
    shade_faces(p, m & ~hole, cx - c, cy - c, STEEL4)
    for y, x in zip(*np.nonzero(groove & m)):
        lit = (x - c) + (y - c) > 0               # lower-right side of the groove catches the light
        p.px(cx - c + x, cy - c + y, "steel.3" if lit else "steel.1")
    for y, x in zip(*np.nonzero(hole)):
        p.px(cx - c + x, cy - c + y, "ink.1")


def stonecutter(pal) -> Image.Image:
    p = Sheet(176, 166, pal)
    p.frame()
    p.label(5, 4, 46, rule_to=None)              # title "석공대" at (8, 5)
    p.ring_well(19, 32)
    saw_blade(p, 28, 61, 7)
    p.recess(50, 13, 117, 70)                    # recipe grid 4 x 3 of 16x18 at (52, 15)
    track(p, 118, 14, 131, 69)
    p.big(138, 28)
    p.inv_label(72)
    p.inventory_at(8, 84)
    return finish(p)


def recipe_tile(pal, state) -> Image.Image:
    """16x18 stonecutter result button (item drawn at +0,+1)."""
    cv = mk(16, 18, pal)
    if state == "normal":
        face, lit, dim = "ink.3", "ink.5", "ink.1"
    elif state == "hover":
        face, lit, dim = "ink.4", "gold.4", "gold.1"
    else:
        face, lit, dim = "cyan.1", "cyan.4", "cyan.0"
    cv.rect(0, 0, 15, 17, face)
    cv.bevel_rect(0, 0, 15, 17, lit, dim)
    return cv.image()


# ============================================================================================ cartography
def compass_rose(p: Sheet, cx, cy):
    """Engraved compass rose on the desk (seen only while no map is on the table)."""
    star = np.zeros((25, 25), dtype=bool)
    c = 12
    for y in range(25):
        for x in range(25):
            dx, dy = abs(x - c), abs(y - c)
            if (dx <= 1 and dy <= 11 - dx * 3) or (dy <= 1 and dx <= 11 - dy * 3):
                star[y, x] = True
            if dx + dy <= 5 and dx <= 3 and dy <= 3:
                star[y, x] = True
    p.deboss(star, cx - c, cy - c, floor="parch.1", shadow="parch.0", lip="parch.4")
    for t in range(0, 360, 3):
        a = math.radians(t)
        x, y = int(round(cx + 17 * math.cos(a))), int(round(cy + 17 * math.sin(a)))
        p.px(x, y, "parch.1")


def cartography(pal) -> Image.Image:
    p = Sheet(176, 166, pal)
    p.frame()
    p.label(5, 3, 50, rule_to=None)              # title "지도 제작대" (45 px) at (8, 4); tip ends x 59, desk at 66
    p.tray(12, 12, 33, 70)
    p.well(14, 14)
    p.plus(22, 41)
    p.well(14, 51)
    p.arrow(37, 33)
    # desk: parchment inset where the map preview sprites are drawn (67,13)-(132,78)
    p.trim_recess(66, 12, 133, 79, "bronze", "parch.3")
    p.rect(68, 14, 132, 78, "parch.3")
    p.bevel_rect(68, 14, 132, 78, "parch.2", "parch.4")
    compass_rose(p, 100, 46)
    p.big(140, 34)
    p.inv_label(72, rule_to=False)               # the desk runs down to y 79: a rule at y 75 would cut it
    p.inventory_at(8, 84)
    return finish(p)


def map_sheet(pal, w, h, offset=0, scaled=False) -> Image.Image:
    cv = mk(w, h, pal)
    def sheet(x0, y0, x1, y1):
        cv.rect(x0, y0, x1, y1, "parch.4")
        cv.bevel_rect(x0, y0, x1, y1, "ink.1", "ink.1")
        cv.bevel_rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, "parch.5", "parch.2", corner="parch.3")
        # corner pins
        for px, py in ((x0 + 3, y0 + 3), (x1 - 3, y0 + 3), (x0 + 3, y1 - 3), (x1 - 3, y1 - 3)):
            cv.px(px, py, "bronze.2")
            cv.px(px + 1, py + 1, "bronze.0")
    if offset:
        sheet(0, offset, w - 1 - offset, h - 1)
        sheet(offset, 0, w - 1, h - 1 - offset)
    else:
        sheet(0, 0, w - 1, h - 1)
    if scaled:
        for t in range(10, w - 10, 2):
            cv.px(t, 10, "parch.1")
            cv.px(t, h - 11, "parch.1")
        for t in range(10, h - 10, 2):
            cv.px(10, t, "parch.1")
            cv.px(w - 11, t, "parch.1")
    return cv.image()


def lock_icon(pal) -> Image.Image:
    cv = mk(10, 14, pal)
    rows = [
        "..oooooo..",
        ".o433332o.",
        "o43oooo32o",
        "o3o....o2o",
        "o3o....o2o",
        "oooooooooo",
        "o44444433o",
        "o43333332o",
        "o4332o332o",
        "o433ooo32o",
        "o4332o332o",
        "o43333322o",
        "o32222221o",
        "oooooooooo",
    ]
    keys = {"o": "ink.1", "4": "gold.4", "3": "gold.3", "2": "gold.2", "1": "gold.1"}
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch != ".":
                cv.px(i, j, keys[ch])
    return cv.image()


# ============================================================================================ generate
SCREENS = {
    "anvil": anvil, "smithing": smithing, "grindstone": grindstone, "enchanting_table": enchanting,
    "brewing_stand": brewing, "beacon": beacon, "loom": loom, "stonecutter": stonecutter,
    "cartography_table": cartography,
}


def generate(ctx):
    pal = ctx.palette
    for name, fn in SCREENS.items():
        im = fn(pal)
        ctx.put_png(f"{TEX}/container/{name}.png", on256(im))
        ctx.add_preview("vanilla_stations", name, im)
    vill = merchant(pal)
    ctx.put_png(f"{TEX}/container/villager.png", on256(vill, 512, 256))
    ctx.add_preview("vanilla_stations", "villager", vill)

    err = error_cross(pal)
    for k in ("anvil", "smithing", "grindstone", "cartography_table"):
        ctx.put_png(f"{SPR}/container/{k}/error.png", err)
    ctx.put_png(f"{SPR}/container/villager/out_of_stock.png", err)
    ctx.put_png(f"{SPR}/container/loom/error.png", error_cross(pal, 26, 26))

    # enchanting
    for st, n in (("normal", "enchantment_slot"), ("hover", "enchantment_slot_highlighted"),
                  ("disabled", "enchantment_slot_disabled")):
        ctx.put_png(f"{SPR}/container/enchanting_table/{n}.png", enchant_slot(pal, st))
    for k in (1, 2, 3):
        ctx.put_png(f"{SPR}/container/enchanting_table/level_{k}.png", enchant_level(pal, k, True))
        ctx.put_png(f"{SPR}/container/enchanting_table/level_{k}_disabled.png", enchant_level(pal, k, False))
    # brewing
    ctx.put_png(f"{SPR}/container/brewing_stand/bubbles.png", bubbles_sprite(pal))
    ctx.put_png(f"{SPR}/container/brewing_stand/brew_progress.png", brew_sprite(pal))
    ctx.put_png(f"{SPR}/container/brewing_stand/fuel_length.png", fuel_sprite(pal))
    # beacon
    for st in ("normal", "hover", "selected", "disabled"):
        n = {"normal": "button", "hover": "button_highlighted", "selected": "button_selected",
             "disabled": "button_disabled"}[st]
        ctx.put_png(f"{SPR}/container/beacon/{n}.png", beacon_button(pal, st))
    ctx.put_png(f"{SPR}/container/beacon/confirm.png", mark(pal, CHECK18, ["xp.0", "xp.1", "xp.2", "xp.3"]))
    ctx.put_png(f"{SPR}/container/beacon/cancel.png", mark(pal, CROSS18, ["hp.0", "hp.1", "hp.2", "hp.3"]))
    # merchant
    ctx.put_png(f"{SPR}/container/villager/trade_arrow.png", trade_arrow(pal, True))
    ctx.put_png(f"{SPR}/container/villager/trade_arrow_out_of_stock.png", trade_arrow(pal, False))
    ctx.put_png(f"{SPR}/container/villager/discount_strikethrough.png", strike(pal))
    for kind in ("background", "current", "result"):
        ctx.put_png(f"{SPR}/container/villager/experience_bar_{kind}.png", xp_bar(pal, kind))
    ctx.put_png(f"{SPR}/container/villager/scroller.png", scroller(pal, 6, 27, True))
    ctx.put_png(f"{SPR}/container/villager/scroller_disabled.png", scroller(pal, 6, 27, False))
    # loom / stonecutter lists
    for st, n in (("normal", "pattern"), ("hover", "pattern_highlighted"), ("selected", "pattern_selected")):
        ctx.put_png(f"{SPR}/container/loom/{n}.png", pattern_tile(pal, st))
    for st, n in (("normal", "recipe"), ("hover", "recipe_highlighted"), ("selected", "recipe_selected")):
        ctx.put_png(f"{SPR}/container/stonecutter/{n}.png", recipe_tile(pal, st))
    for k in ("loom", "stonecutter", "creative_inventory"):
        ctx.put_png(f"{SPR}/container/{k}/scroller.png", scroller(pal, 12, 15, True))
        ctx.put_png(f"{SPR}/container/{k}/scroller_disabled.png", scroller(pal, 12, 15, False))
    # cartography
    ctx.put_png(f"{SPR}/container/cartography_table/map.png", map_sheet(pal, 66, 66))
    ctx.put_png(f"{SPR}/container/cartography_table/scaled_map.png", map_sheet(pal, 66, 66, scaled=True))
    ctx.put_png(f"{SPR}/container/cartography_table/duplicated_map.png", map_sheet(pal, 50, 66, offset=0))
    ctx.put_png(f"{SPR}/container/cartography_table/locked.png", lock_icon(pal))
    # empty-slot ghosts used by these stations
    for name, rows in GHOST.items():
        ctx.put_png(f"{SPR}/container/slot/{name}.png", ghost(pal, rows))
