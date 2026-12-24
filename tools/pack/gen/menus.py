"""Menu backgrounds: glyphs ``menu.bg.<layout>`` (font ``resona:menu``, declared in
resourcepack/glyphs/menu.yml) drawn with the kit in menu_kit.py.

Each layout declares ``rows`` and a ``draw(p)`` function painting the container area; the frame,
header, separator, player inventory and corner ornaments are shared (``base``). Slot maps (what each
container slot index is for) are documented in docs/ART.md "메뉴 레이아웃" and mirrored in each
layout's ``slots`` table, which tools/pack/preview_menus.py uses to place sample items/buttons.
"""
from __future__ import annotations

import math

import numpy as np

from .menu_kit import BODY_LIT, W, Painter, height, slot_xy  # noqa: F401  (re-exported for previews)


def srect(i0: int, i1: int) -> tuple[int, int, int, int]:
    """Inclusive pixel rect spanning the wells of slots i0 (top-left) .. i1 (bottom-right)."""
    x0, y0 = slot_xy(i0)
    x1, y1 = slot_xy(i1)
    return x0, y0, x1 + 17, y1 + 17


def center(i: int) -> tuple[int, int]:
    x, y = slot_xy(i)
    return x + 9, y + 9


# ---------------------------------------------------------------------------------- engraved glyphs
# '#' = carved (deboss) or inlaid metal. Hand placed; read at 1x.
G = {
    "helm": [
        "..#####..",
        ".#.....#.",
        "#.......#",
        "#.##.##.#",
        "#.......#",
        "#..#.#..#",
        ".#.#.#.#.",
        ".##...##.",
    ],
    "chest": [
        "##.....##",
        "#.#...#.#",
        "#..###..#",
        ".#.....#.",
        ".#..#..#.",
        ".#..#..#.",
        ".#.....#.",
        "..#####..",
    ],
    "legs": [
        "#######",
        "#.....#",
        "#..#..#",
        "#.#.#.#",
        "#.#.#.#",
        "#.#.#.#",
        "#.#.#.#",
        "###.###",
    ],
    "boots": [
        ".###.....",
        ".#.#.....",
        ".#.#.....",
        ".#.#.....",
        ".#..##...",
        "#.....##.",
        "#.......#",
        "#########",
    ],
    "amulet": [
        "#.....#",
        ".#...#.",
        "..#.#..",
        "...#...",
        "..#.#..",
        ".#...#.",
        "..#.#..",
        "...#...",
    ],
    "ring": [
        "..#.#..",
        "...#...",
        ".#####.",
        "#.....#",
        "#.....#",
        "#.....#",
        ".#...#.",
        "..###..",
    ],
    "relic": [
        "...#...",
        "..#.#..",
        ".#...#.",
        "#..#..#",
        ".#...#.",
        "..#.#..",
        "...#...",
        "..###..",
    ],
    # crest symbols (solid, inlaid gold on the main-menu medallions), 9x9
    "crest_sword": [
        "........#",
        ".......##",
        "......##.",
        ".....##..",
        "#...##...",
        ".#.##....",
        "..##.....",
        ".#..#....",
        "#........",
    ],
    "crest_star": [
        "....#....",
        "....#....",
        "...###...",
        "#########",
        ".#######.",
        "..#####..",
        "..##.##..",
        ".##...##.",
        ".#.....#.",
    ],
    "crest_compass": [
        "....#....",
        "...###...",
        "...#.#...",
        "..##.##..",
        "###...###",
        "..##.##..",
        "...#.#...",
        "...###...",
        "....#....",
    ],
    "crest_banner": [
        "#########",
        ".#######.",
        ".##...##.",
        ".##.#.##.",
        ".##...##.",
        ".#######.",
        ".###.###.",
        ".##...##.",
        ".#.....#.",
    ],
}


# ----------------------------------------------------------------------------------------- registry
def base(p: Painter, content):
    p.frame()
    p.header()
    content(p)
    p.separator()
    p.player_inventory()
    p.corners()


LAYOUTS: dict[str, dict] = {}


def layout(name, rows, slots=None, title=None, hover=None):
    """Registers a layout. ``slots``: {slot: "item" | "button:<gui model>"} - preview placement only."""
    def deco(fn):
        LAYOUTS[name] = {"rows": rows, "draw": fn, "slots": slots or {}, "mock_title": title or name.title(),
                         "mock_hover": hover}
        return fn
    return deco


def build_layout(name: str, pal):
    spec = LAYOUTS[name]
    p = Painter(spec["rows"], pal)
    base(p, spec["draw"])
    return p.image()


def generate(ctx):
    for name in LAYOUTS:
        ctx.gen_images[f"menu/{name}"] = build_layout(name, ctx.palette)


# ======================================================================================== generic
for _r in range(1, 7):
    def _generic(p, r=_r):
        p.slot_tray(0, 9, r)
        p.slots(range(r * 9))
    LAYOUTS[f"generic_{_r}"] = {"rows": _r, "draw": _generic, "mock_title": "Storage", "mock_hover": None,
                                "slots": {i: "item" for i in range(0, _r * 9, 4)}}


# ======================================================================================== confirm
@layout("confirm", 3, {11: "button:gui/confirm", 13: "item", 15: "button:gui/cancel"}, "Are you sure?")
def _confirm(p: Painter):
    x0, y0, x1, y1 = srect(0, 26)
    p.plate(x0 - 1, y0 - 1, x1 + 1, y1 + 1)
    cx, cy = center(13)
    p.gold_h(x0 + 8, x1 - 8, cy)
    p.diamond(x0 + 8, cy, 2, "gold")
    p.diamond(x1 - 8, cy, 2, "gold")
    p.seat_slot(11)
    p.seat_slot(15)
    p.ornate(13)


# ====================================================================================== equipment
EQUIP_LEFT = {1: "helm", 10: "chest", 19: "legs", 28: "boots"}
EQUIP_RIGHT = {7: "amulet", 16: "ring", 25: "ring", 34: "relic"}

# Paper-doll figure: half widths per row (span [88 - hw, 87 + hw]); arms and legs drawn separately.
FIG_X = 88
FIG_HEAD = [3, 4, 5, 5, 5, 5, 5, 5, 5, 4, 4, 3]              # rows 0..11
FIG_NECK = [2, 2]
FIG_TORSO = [8, 11, 12, 12, 11, 10, 10, 10, 10, 9, 9, 8, 8, 8, 8, 8, 9, 9, 9, 9, 9, 9]
FIG_H = 66


def figure_mask():
    h = FIG_H
    m = np.zeros((h, W), dtype=bool)

    def span(y, l, r):
        if 0 <= y < h:
            m[y, max(0, l):min(W, r + 1)] = True

    y = 0
    for hw in FIG_HEAD:
        span(y, FIG_X - hw, FIG_X - 1 + hw)
        y += 1
    for hw in FIG_NECK:
        span(y, FIG_X - hw, FIG_X - 1 + hw)
        y += 1
    torso_top = y
    for hw in FIG_TORSO:
        span(y, FIG_X - hw, FIG_X - 1 + hw)
        y += 1
    hips = y
    for k in range(0, 25):                       # arms hang slightly outward, fist at the end
        yy = torso_top + 4 + k
        out = 13 + (k // 8)
        w = 3 if k < 21 else 4
        span(yy, FIG_X - out, FIG_X - out + w - 1)
        span(yy, FIG_X - 1 + out - w + 1, FIG_X - 1 + out)
    for k in range(0, h - hips):                 # legs with a 2 px gap, boots turned outward
        yy = hips + k
        outer = 9 if k < 5 else (8 if k < 14 else 7)
        if k >= h - hips - 4:
            outer = 8 + (1 if k >= h - hips - 2 else 0)
        span(yy, FIG_X - outer, FIG_X - 2)
        span(yy, FIG_X + 1, FIG_X - 1 + outer)
    return m


def draw_figure(p: Painter, y0: int):
    """Resonant silhouette: dark recessed body, cyan rim line (brighter on the lit top/left), a faint
    inner glow on the shaded side and the resonance core on the sternum."""
    m = figure_mask()
    h = m.shape[0]
    pad = np.pad(m, 1)
    for j in range(-1, h + 1):
        for i in range(1, W - 1):
            inside = pad[j + 1, i + 1]
            n = (pad[j, i + 1], pad[j + 2, i + 1] if j + 2 <= h + 1 else False, pad[j + 1, i], pad[j + 1, i + 2])
            X, Y = i, y0 + j
            if inside:
                up, down, left, right = n
                if not right or not down:
                    p.px(X, Y, "cyan.0")
                else:
                    p.px(X, Y, "ink.1")
            elif any(n):
                up, down, left, right = n      # neighbour inside in that direction
                lit = down or right            # pixel sits above/left of the body
                p.px(X, Y, "cyan.3" if lit and not (up or left) else "cyan.2")
    p.diamond(FIG_X, y0 + 22, 2, "gold", "cyan", 1)


@layout("equipment", 6, {1: "button:gui/slot_helmet", 10: "button:gui/slot_chest", 19: "button:gui/slot_legs",
                         28: "button:gui/slot_boots", 7: "button:gui/slot_amulet", 16: "button:gui/slot_ring",
                         25: "item", 34: "button:gui/slot_relic", 40: "item",
                         45: "button:gui/back", 49: "button:gui/equipment_stats", 53: "button:gui/info"}, "Equipment")
def _equipment(p: Painter):
    x0, y0, x1, y1 = srect(2, 33)
    p.plate(x0 - 2, y0 - 1, x1 + 2, y1 + 1, inner=False)
    draw_figure(p, 18)
    for i, g in EQUIP_LEFT.items():
        cx, cy = center(i)
        p.center_glyph(G[g], cx - 18, cy)
        p.well(*slot_xy(i))
        p.gold_h(cx + 9, 66, cy)
        p.diamond(67, cy, 1, "gold")
    for i, g in EQUIP_RIGHT.items():
        cx, cy = center(i)
        p.center_glyph(G[g], cx + 18, cy)
        p.well(*slot_xy(i))
        p.gold_h(109, cx - 10, cy)
        p.diamond(108, cy, 1, "gold")
    p.ornate(40)
    # 45: back to the hub when opened from it, close otherwise (EquipmentMenu)
    p.nav_bar({45: "seat", 49: "seat", 53: "seat"})


# =========================================================================================== main
MAIN_PILLARS = {1: ("crest_sword", "hp"), 3: ("crest_star", "cyan"), 5: ("crest_compass", "xp"),
                7: ("crest_banner", "mp")}


def medallion(p: Painter, i: int, symbol, gem):
    x, y = slot_xy(i)
    ramp = {"hp": ["hp.0", "hp.1"], "cyan": ["cyan.0", "cyan.1"], "xp": ["xp.0", "xp.1"],
            "mp": ["mp.0", "mp.1"]}[gem]
    c = 8.5
    for j in range(18):
        for k in range(18):
            d = math.hypot(k - c, j - c)
            X, Y = x + k, y + j
            if d > 9.2:
                continue
            lit = math.cos(math.atan2(j - c, k - c) + math.radians(135))
            if d > 8.2:
                p.px(X, Y, "ink.1")
            elif d > 7.1:
                p.px(X, Y, "gold.4" if lit > 0.55 else "gold.3" if lit > -0.2 else "gold.2" if lit > -0.75 else "gold.1")
            elif d > 6.2:
                p.px(X, Y, "ink.1")
            else:
                p.px(X, Y, ramp[1] if lit > 0.1 else ramp[0])
    p.glyph(G[symbol], x + 5, y + 5, mode="inlay")


BANNER_CLOTH = {"hp": ("hp.0", "hp.1", "hp.2"), "cyan": ("cyan.0", "cyan.1", "cyan.2"),
                "xp": ("xp.0", "xp.1", "xp.2"), "mp": ("mp.0", "mp.1", "mp.2")}
BANNER_DARK = {"hp": ("ink.1", "hp.0", "hp.1"), "cyan": ("ink.1", "cyan.0", "cyan.1"),
               "xp": ("ink.1", "xp.0", "xp.1"), "mp": ("ink.1", "mp.0", "mp.1")}

BELL = [
    "...##...",
    "..####..",
    "..####..",
    ".######.",
    ".######.",
    ".######.",
    "########",
    "...##...",
]


def bell_emblem(p: Painter, cx: int, cy: int, arcs=True):
    """Small gold bell with two cyan resonance arcs on each side (header/centre motif)."""
    p.glyph(BELL, cx - 4, cy - 4, mode="inlay")
    for side in ((-1, 1) if arcs else ()):
        for r, col in ((7, "cyan.3"), (10, "cyan.2")):
            for dy in range(-2, 3):
                x = cx - 1 + side * int(round(math.sqrt(max(0, r * r - dy * dy * 4))))
                if side > 0:
                    x += 1
                p.px(x, cy + dy, col)


@layout("main", 6, {10: "button:gui/feature/character", 19: "button:gui/feature/equipment",
                    28: "button:gui/feature/skills", 37: "button:gui/feature/talents",
                    12: "button:gui/feature/constellation", 21: "button:gui/feature/season",
                    30: "button:gui/feature/achievements", 39: "button:gui/feature/reputation",
                    14: "button:gui/feature/journal", 23: "button:gui/feature/codex",
                    32: "button:gui/feature/waystones", 41: "button:gui/feature/market",
                    16: "button:gui/feature/party", 25: "button:gui/feature/guild", 34: "button:gui/feature/mail",
                    43: "button:gui/feature/bank", 45: "button:gui/feature/character_select",
                    47: "button:gui/feature/wardrobe", 48: "button:gui/feature/map", 49: "item",
                    50: "button:gui/feature/activities", 51: "button:gui/feature/collection",
                    53: "button:gui/feature/settings"}, "Resona")
def _main(p: Painter):
    p.nav_bar({45: "seat", 53: "seat"})
    for c, (sym, gem) in MAIN_PILLARS.items():
        x, y = slot_xy(c)
        p.banner(x - 2, x + 19, y + 1, 17 + 18 * 5 + 5, BANNER_DARK[gem], notch=6, embroider=False)
        medallion(p, c, sym, gem)
        for r in range(1, 5):
            p.seat_slot(c + 9 * r)
    # the bottom row's seats sit between the banner tails; drawn last so their rims stay whole
    for s in (47, 48, 50, 51):
        p.seat_slot(s)
    bell_emblem(p, 88, 26, arcs=False)
    p.ornate(49)


# ====================================================================================== tabs etc.
NAV6 = {45: "seat", 48: "prev", 49: "seat", 50: "next", 53: "seat"}

DIGITS = {
    "1": [".#.", "##.", ".#.", ".#.", "###"],
    "2": ["##.", "..#", ".#.", "#..", "###"],
    "3": ["##.", "..#", ".#.", "..#", "##."],
    "4": ["#.#", "#.#", "###", "..#", "..#"],
    "5": ["###", "#..", "##.", "..#", "##."],
}
ROMAN = {
    "I": ["#", "#", "#", "#", "#"],
    "II": ["#.#", "#.#", "#.#", "#.#", "#.#"],
    "III": ["#.#.#", "#.#.#", "#.#.#", "#.#.#", "#.#.#"],
    "IV": ["#.#...#", "#.#...#", "#..#.#.", "#..#.#.", "#...#.."],
    "V": ["#...#", "#...#", ".#.#.", ".#.#.", "..#.."],
    "VI": ["#...#.#", "#...#.#", ".#.#..#", ".#.#..#", "..#...#"],
}


def side_posts(p: Painter, cols, r0, r1):
    """Carved posts in filler columns: plate with a vertical groove and diamond studs."""
    for c in cols:
        x, y0 = slot_xy(c + 9 * r0)
        _, y1 = slot_xy(c + 9 * r1)
        y1 += 17
        p.plate(x, y0, x + 17, y1, inner=False)
        p.groove_v(x + 8, y0 + 6, y1 - 6)
        p.diamond(x + 8, y0 + 3, 1, "gold")
        p.diamond(x + 8, y1 - 3, 1, "gold")


def catalog(p: Painter, emblem, gem="cyan", parchment=False):
    """Tab column (col 0, rows 0-4), divider with medallion (col 1) and a 7x5 grid (cols 2-8)."""
    for r in range(5):
        p.seat_slot(9 * r)
    x, y = slot_xy(1)
    p.gold_v(x + 8, y + 18, 17 + 18 * 5 - 3)
    p.diamond(x + 8, 17 + 18 * 5 - 3, 2, "gold")
    medallion(p, 1, emblem, gem)
    grid = [r * 9 + c for r in range(5) for c in range(2, 9)]
    if parchment:
        x0, y0, x1, y1 = srect(2, 44)
        p.parchment(x0 - 3, y0 - 2, x1 + 3, y1 + 2)
        p.well_tray(grid)
    else:
        p.well_tray(grid, metal="gold")


# =================================================================================== character_select
ALCOVES = [1, 2, 3, 5, 6, 7]


@layout("character_select", 6, {10: "item", 11: "item", 12: "item", 14: "item",
                                19: "button:gui/class/vanguard", 20: "button:gui/class/seeker",
                                21: "button:gui/class/arcanist", 23: "button:gui/class/cantor",
                                15: "button:gui/slot_locked", 16: "button:gui/slot_locked",
                                45: "button:gui/back", 49: "button:gui/confirm", 53: "button:gui/cancel"},
        "Choose your Resonant")
def _character_select(p: Painter):
    for group in ((1, 3), (5, 7)):
        x0, y0, _, _ = srect(group[0], group[0])
        x1 = slot_xy(group[1])[0] + 17
        p.plate(x0 - 3, y0 + 1, x1 + 3, 17 + 18 * 4 + 6, inner=False)
    for n, c in enumerate(ALCOVES):
        x, y = slot_xy(c)
        # arch niche: dark recess with a round top inside row 0, cyan glow at the floor of the niche
        for j in range(0, 18 * 3 - 3):
            for i in range(1, 17):
                yy = y + 3 + j
                if j < 8:
                    dx = i - 8.5
                    if dx * dx + (j - 8) ** 2 > 7.6 ** 2:
                        continue
                p.px(x + i, yy, "ink.1")
        for i in range(1, 17):
            for j in range(0, 9):
                dx = i - 8.5
                d = math.hypot(dx, j - 8)
                if 7.6 < d <= 8.7 and j < 9:
                    p.px(x + i, y + 3 + j, "gold.3" if dx < 0 else "gold.2")
        p.vline(x + 1, y + 11, y + 18 * 3 - 1, "gold.3")
        p.vline(x + 16, y + 11, y + 18 * 3 - 1, "gold.1")
        p.slot(9 + c)
        p.round_slot(18 + c)
        # plinth with the character slot numeral
        py = slot_xy(27 + c)[1]
        p.rect(x, py + 2, x + 17, py + 15, "ink.3")
        p.bevel_rect(x, py + 2, x + 17, py + 15, "ink.5", "ink.2")
        num = ["I", "II", "III", "IV", "V", "VI"][n]
        p.center_glyph(ROMAN[num], x + 9, py + 9, mode="inlay")
    # central pillar with the bell
    x, y = slot_xy(4)
    p.plate(x + 1, y - 1, x + 16, 17 + 18 * 4 + 6)
    bell_emblem(p, x + 9, y + 27, arcs=False)
    p.diamond(x + 9, y + 45, 2, "gold", "cyan", 1)
    p.nav_bar({45: "seat", 49: "active", 53: "seat"})


# ======================================================================================= character
CHAR_CATEGORIES = {7: "crest_sword", 16: "shield", 25: "heart", 34: "flame", 43: "boot"}
G.update({
    "shield": [
        "#######",
        "#.....#",
        "#..#..#",
        "#.###.#",
        "#..#..#",
        ".#...#.",
        "..#.#..",
        "...#...",
    ],
    "heart": [
        ".##.##.",
        "#..#..#",
        "#.....#",
        "#.....#",
        ".#...#.",
        "..#.#..",
        "...#...",
    ],
    "flame": [
        "...#...",
        "..#.#..",
        ".#..#..",
        ".#.#.#.",
        "#.#..#.",
        "#..#..#",
        ".#...#.",
        "..###..",
    ],
    "boot": [
        "..###..",
        "..#.#..",
        "..#.#..",
        "..#..#.",
        ".#...##",
        "#.....#",
        "#######",
    ],
})


@layout("character", 6, {10: "item", 28: "button:gui/class/arcanist", 37: "item",
                         4: "item", 13: "item", 22: "item", 31: "item", 40: "item",
                         5: "button:gui/arrow_up", 14: "button:gui/arrow_up", 23: "button:gui/arrow_up",
                         7: "item", 16: "item", 25: "item", 34: "item", 43: "item",
                         45: "button:gui/back", 49: "button:gui/cancel", 53: "button:gui/info"}, "Character")
def _character(p: Painter):
    # portrait panel
    x0, y0, x1, y1 = srect(0, 38)
    p.plate(x0 - 2, y0 - 1, x1 + 2, y1 + 1)
    p.ornate(10)
    p.round_slot(28)
    p.slot(37)
    cx = center(10)[0]
    p.gold_v(cx, center(10)[1] + 13, center(28)[1] - 10)
    p.gold_v(cx, center(28)[1] + 10, center(37)[1] - 10)
    # primary stats: icon wells + allocate seats
    x, y = slot_xy(4)
    p.trim_tray(x - 1, y - 1, x + 36, y + 18 * 5, "gold")
    for r in range(5):
        p.slot(4 + 9 * r)
        p.seat_slot(5 + 9 * r)
    # secondary categories with engraved category glyphs
    for i, g in CHAR_CATEGORIES.items():
        cx, cy = center(i)
        p.center_glyph(G[g], cx + 18, cy)
        p.center_glyph(G[g], cx - 18, cy) if False else None
        p.slot(i)
    x, y = slot_xy(6)
    p.groove_v(x + 8, y + 2, 17 + 18 * 5 - 3)
    p.nav_bar({45: "seat", 49: "seat", 53: "seat"})


# ========================================================================================== skills
@layout("skills", 6, {**{i: "item" for i in (1, 2, 3, 4, 5, 10, 11, 12, 19)},
                      37: "item", 38: "item", 39: "item", 43: "item",
                      45: "button:gui/back", 48: "button:gui/attribute/open", 49: "button:gui/feature/skills",
                      50: "button:gui/feature/talents", 53: "button:gui/info"}, "Skills")
def _skills(p: Painter):
    side_posts(p, (0, 8), 0, 2)
    p.well_tray([r * 9 + c for r in range(3) for c in range(1, 8)], metal="gold")
    # equipped bar: key numerals engraved above each socket
    y = slot_xy(27)[1]
    p.groove_h(4, W - 5, y + 2)
    for n, c in enumerate(range(1, 6)):
        cx, _ = center(27 + c)
        p.center_glyph(DIGITS[str(n + 1)], cx, y + 11, mode="inlay")
    cx, _ = center(27 + 7)
    p.diamond(cx, y + 11, 3, "gold", "cyan", 1)
    x0, y0 = slot_xy(37)
    p.trim_tray(x0 - 1, y0 - 1, x0 + 18 * 5, y0 + 18, "gold")
    p.slots(range(37, 42))
    x, y = slot_xy(43)
    p.trim_tray(x - 1, y - 1, x + 18, y + 18, "crystal")
    p.slot(43)
    # SkillMenu: 45 back, 49 points / reset, 50 talents, 53 cast settings - one page, so no page seats
    p.nav_bar({45: "seat", 48: "seat", 49: "seat", 50: "seat", 53: "seat"})


# ========================================================================================= talents
TALENT_COLS = (0, 2, 4, 6, 8)


@layout("talents", 6, {**{r * 9 + c: "item" for r in range(5) for c in TALENT_COLS if (r + c) % 3},
                       45: "button:gui/back", 48: "button:gui/arrow_prev", 49: "button:gui/info",
                       50: "button:gui/arrow_next", 53: "button:gui/info"}, "Talents")
def _talents(p: Painter):
    for r in range(5):
        y = center(9 * r)[1]
        for c in (1, 3, 5, 7):
            x = slot_xy(9 * r + c)[0]
            p.groove_h(x - 1, x + 18, y)
            p.diamond(x + 8, y, 1, "gold")
    for c in TALENT_COLS:
        x, _ = center(c)
        for r in range(4):
            yb = slot_xy(9 * (r + 1) + c)[1]
            p.rect(x - 1, yb - 3, x, yb + 2, "gold.2")
            p.vline(x - 2, yb - 3, yb + 2, "ink.1")
            p.vline(x + 1, yb - 3, yb + 2, "ink.1")
        for r in range(5):
            # No sockets: every page (base tiers, spec columns, synergy) leaves some of these 25 seats empty, and
            # an empty socket - gold or carved - read as "a node goes here" (dancer/lasher trees, UI gaps pass).
            # The seat is a junction of the lattice instead: the groove and the gold bar run through it and cross
            # at a small diamond. A node icon (16 px, own rim) covers the knot; an empty seat reads as connector.
            talent_junction(p, 9 * r + c, up=r > 0, down=r < 4, left=c > 0, right=c < 8)
    p.nav_bar(NAV6)


def talent_junction(p: Painter, i: int, up: bool, down: bool, left: bool, right: bool):
    """Lattice crossing in a talent seat: the engraved row groove and the gold column bar continue through the
    cell (only toward neighbouring seats) and meet at a gold diamond knot."""
    x, y = slot_xy(i)
    cx, _ = center(i % 9)
    cy = center(i)[1]
    if left or right:
        p.groove_h(x - 1 if left else cx, x + 18 if right else cx, cy)
    if up or down:
        y0, y1 = (y - 1 if up else cy), (y + 18 if down else cy)
        p.rect(cx - 1, y0, cx, y1, "gold.2")
        p.vline(cx - 2, y0, y1, "ink.1")
        p.vline(cx + 1, y0, y1, "ink.1")
    p.diamond(cx, cy, 2, "gold")


# ============================================================================================ shop
@layout("shop", 6, {**{i: "item" for i in (1, 2, 3, 4, 10, 11, 20, 21, 22, 29)}, 37: "item", 38: "item",
                    43: "button:gui/confirm", 45: "button:gui/back", 48: "button:gui/arrow_prev",
                    49: "item", 50: "button:gui/arrow_next", 53: "button:gui/info"}, "Merchant")
def _shop(p: Painter):
    side_posts(p, (0, 8), 0, 3)
    p.well_tray([r * 9 + c for r in range(4) for c in range(1, 8)], metal="gold")
    y = slot_xy(36)[1]
    p.well_tray(list(range(37, 42)))
    p.diamond(center(42)[0], center(42)[1], 2, "gold")
    p.seat_slot(43)
    p.nav_bar(NAV6)


# =========================================================================================== forge
FORGE_TABS = {"enhance": 46, "gems": 47, "reforge": 51, "salvage": 52}


def forge(p: Painter, mode: str):
    x0, y0, x1, y1 = srect(0, 44)
    left_io = mode != "salvage"
    if left_io:
        p.ornate(19)
        p.arrow_right(slot_xy(19)[0] + 22, slot_xy(21)[0] - 4, center(19)[1])
    p.ornate(25)
    p.arrow_right(slot_xy(23)[0] + 22, slot_xy(25)[0] - 5, center(25)[1])
    p.slot(38)
    p.seat_slot(40, active=True)
    p.slot(42)
    for i in (39, 41):
        p.diamond(center(i)[0], center(i)[1], 1, "gold")
    used = {45: "seat", 49: "seat", 53: "seat"}
    for m, i in FORGE_TABS.items():
        used[i] = "active" if m == mode else "seat"
    p.nav_bar(used)


FORGE_SLOTS = {19: "item", 25: "item", 38: "item", 40: "button:gui/confirm", 42: "item",
               45: "button:gui/back", 46: "button:gui/feature/forge_enhance", 47: "button:gui/feature/forge_gems",
               49: "button:gui/info", 51: "button:gui/feature/forge_reforge",
               52: "button:gui/feature/forge_salvage", 53: "button:gui/info"}

ANVIL = [
    "############...",
    ".##############",
    "..##########...",
    "....######.....",
    ".....####......",
    "....######.....",
    "..##########...",
]


@layout("forge_enhance", 6, {**FORGE_SLOTS, 13: "item", 22: "item"}, "Forge - Enhance")
def _forge_enhance(p: Painter):
    forge(p, "enhance")
    p.seat_slot(13)
    p.round_slot(22)
    cx, cy = center(31)
    p.center_glyph(ANVIL, cx, cy, mode="inlay")


@layout("forge_gems", 6, {**FORGE_SLOTS, 21: "item", 22: "item", 31: "item"}, "Forge - Gems")
def _forge_gems(p: Painter):
    forge(p, "gems")
    for i in (21, 22, 23):
        p.round_slot(i)
    p.diamond(center(13)[0], center(13)[1] + 2, 4, "gold", "cyan", 2)
    p.seat_slot(31)


@layout("forge_reforge", 6, {**FORGE_SLOTS, 4: "item", 13: "item", 22: "item"}, "Forge - Reforge")
def _forge_reforge(p: Painter):
    forge(p, "reforge")
    x, y = slot_xy(4)
    p.trim_tray(x - 1, y - 1, x + 18, y + 18 * 4, "gold")
    p.slots((4, 13, 22, 31))


@layout("forge_salvage", 6, {**FORGE_SLOTS, 12: "item", 13: "item", 21: "item", 10: "button:gui/rarity/common",
                             19: "button:gui/rarity/uncommon", 28: "button:gui/rarity/rare"}, "Forge - Salvage")
def _forge_salvage(p: Painter):
    forge(p, "salvage")
    p.well_tray([r * 9 + c for r in (1, 2, 3) for c in (3, 4, 5)], metal="gold")
    x, y = slot_xy(10)
    p.plate(x - 2, y - 2, x + 19, y + 18 * 3 + 1)
    for i in (10, 19, 28):
        p.seat_slot(i)


# ======================================================================================== crafting
@layout("crafting", 6, {**{i: "item" for i in (0, 1, 2, 3, 9, 10, 11)}, 5: "item", 6: "item", 14: "item",
                        32: "button:gui/arrow_down", 33: "item", 34: "button:gui/arrow_up", 42: "button:gui/confirm",
                        45: "button:gui/back", 48: "button:gui/arrow_prev", 49: "button:gui/info",
                        50: "button:gui/arrow_next", 53: "button:gui/info"}, "Crafting")
def _crafting(p: Painter):
    p.well_tray([r * 9 + c for r in range(5) for c in range(4)], metal="gold")
    x, _ = center(4)
    p.gold_v(x, 19, 17 + 18 * 5 - 3)
    p.diamond(x, 19, 2, "gold", "cyan", 1)
    p.diamond(x, 17 + 18 * 5 - 3, 2, "gold")
    p.well_tray([5, 6, 7, 14, 15, 16])
    cx = center(24)[0]
    yb = slot_xy(24)[1]
    # downward arrow from the ingredients to the result
    p.rect(cx - 1, yb + 1, cx + 1, yb + 10, "ink.2")
    p.vline(cx - 2, yb + 1, yb + 10, "ink.1")
    p.vline(cx + 2, yb + 1, yb + 10, "ink.5")
    for k in range(4):
        p.hline(cx - 3 + k, cx + 3 - k, yb + 11 + k, "ink.2")
        p.px(cx - 4 + k, yb + 11 + k, "ink.1")
        p.px(cx + 4 - k, yb + 11 + k, "ink.5")
    p.ornate(33)
    p.seat_slot(32)
    p.seat_slot(34)
    p.seat_slot(42, active=True)
    p.nav_bar(NAV6)



# ===================================================================================== professions
G.update({
    "sprig": [
        ".....###.",
        "....#####",
        "...##.###",
        "..##.###.",
        ".##.##...",
        ".#.##....",
        "..#......",
        ".#.......",
        "#........",
    ],
    "hammer": [   # smith's hammer on a diagonal haft (the upright "T" mallet read as a stool)
        ".....##..",
        "....####.",
        ".....####",
        "....#.##.",
        "...#.....",
        "..#......",
        ".#.......",
        "#........",
        ".........",
    ],
})
PROF_GATHER = (10, 12, 14, 16)
PROF_CRAFT = (28, 30, 32, 34)


@layout("professions", 6, {**{i: "item" for i in PROF_GATHER + PROF_CRAFT}, 19: "button:gui/perk_pips/2_1",
                           21: "button:gui/perk_pips/0_1", 23: "button:gui/perk_pips/4_0", 37: "button:gui/perk_pips/0_0",
                           39: "button:gui/perk_pips/1_0",
                           45: "button:gui/back", 47: "button:gui/slot_locked", 49: "button:gui/equipment_stats",
                           51: "button:gui/slot_locked", 53: "button:gui/info"}, "Professions")
def _professions(p: Painter):
    """ProfessionMenu: gathering emblems 10-16 (even) over their trait sockets 19-25, crafting 28-34 over
    37-43; 47 / 51 food and elixir buff sockets on the footer rail, 45 back, 49 summary, 53 help.
    One gold-trimmed tray holds both bands; a raised badge outside it on each band (green sprig =
    gathering, bronze hammer = crafting) and a matching gem on the right tell the two kinds apart before
    any icon is hovered."""
    x0, y0, x1, y1 = srect(10, 43)
    p.trim_tray(x0 - 1, y0 - 1, x1 + 1, y1 + 1)
    for (emblems, badge, metal, gem) in ((PROF_GATHER, "sprig", "xp", "xp"), (PROF_CRAFT, "hammer", "bronze", "gold")):
        p.slots(emblems)
        for i in emblems:
            p.round_slot(i + 9, gem_ring="bronze")
        band_y = slot_xy(emblems[0] + 9)[1]          # the seam between the emblem and trait rows
        p.center_glyph(G[badge], center(emblems[0] - 1)[0], band_y, mode="inlay", metal=metal)
        p.diamond(center(emblems[-1] + 1)[0], band_y, 4, "gold", gem, 2)
    # seam between the two bands: an engraved line with a gold stud at each end
    ys = slot_xy(28)[1] - 1
    p.groove_h(x0 + 1, x1 - 1, ys)
    # footer: buff sockets between the nav seats
    p.nav_bar({45: "seat", 49: "seat", 53: "seat"})
    for i in (47, 51):
        p.round_slot(i, gem_ring="gold")

# ============================================================================================ bank
@layout("bank", 6, {**{i: "item" for i in range(0, 45, 3)}, 45: "button:gui/back", 46: "button:gui/feature/bank",
                    47: "button:gui/feature/guild", 48: "button:gui/arrow_prev", 49: "item",
                    50: "button:gui/arrow_next", 51: "button:gui/sort", 52: "button:gui/slot_locked",
                    53: "button:gui/info"}, "Vault")
def _bank(p: Painter):
    p.well_tray(list(range(45)), metal="steel")
    x0, y0, x1, y1 = srect(0, 44)
    for x, y in ((x0 - 2, y0 - 2), (x1 + 2, y0 - 2), (x0 - 2, y1 + 2), (x1 + 2, y1 + 2)):
        p.diamond(x, y, 2, "steel")
    p.nav_bar({45: "seat", 46: "active", 47: "seat", 48: "prev", 49: "seat", 50: "next", 51: "seat",
               52: "seat", 53: "seat"})


# ============================================================================================ mail
@layout("mail", 6, {1: "item", 3: "item", 4: "item", 8: "button:gui/confirm", 10: "item", 12: "item",
                    17: "button:gui/confirm", 19: "item", 26: "button:gui/confirm",
                    45: "button:gui/back", 47: "button:gui/confirm", 48: "button:gui/arrow_prev",
                    49: "item", 50: "button:gui/arrow_next", 53: "button:gui/info"}, "Mailbox")
def _mail(p: Painter):
    for r in range(5):
        x0, y0, x1, y1 = srect(9 * r, 9 * r + 8)
        p.parchment(x0 - 2, y0 + 1, x1 + 2, y1 - 1)
        # empty seal impression (debossed ring on the parchment). A red wax seal here read as "five letters"
        # in an empty mailbox; the real seal item (gui/mail/seal, 15x13) covers this ring when a letter exists.
        cx, cy = center(9 * r)
        for j in range(-4, 5):
            for i in range(-4, 5):
                d = math.hypot(i, j)
                if d <= 4.3:
                    if d > 3.4:
                        p.px(cx + i, cy + j, "parch.1" if (-i - j) >= 0 else "parch.2")
                    elif d > 2.4 and (-i - j) > 1:
                        p.px(cx + i, cy + j, "parch.2")
                    else:
                        p.px(cx + i, cy + j, "parch.3")
        p.slot(9 * r + 1)
        cxa, cya = center(9 * r + 2)
        for k in range(-5, 4):
            p.px(cxa + k, cya, "parch.1")
        for k in range(3):
            p.px(cxa + 3 - k, cya - k - 1, "parch.1")
            p.px(cxa + 3 - k, cya + k + 1, "parch.1")
        xs, ys = slot_xy(9 * r + 3)
        p.tray(xs - 1, ys - 1, xs + 18 * 5, ys + 18)
        p.slots(range(9 * r + 3, 9 * r + 8))
        p.seat_slot(9 * r + 8)
    p.nav_bar({45: "seat", 47: "seat", 48: "prev", 49: "seat", 50: "next", 53: "seat"})


# ========================================================================== market / codex / achievements
G.update({
    "scales": [
        "....#....",
        ".#######.",
        ".#..#..#.",
        "#.#.#.#.#",
        "###.#.###",
        "....#....",
        "....#....",
        "..#####..",
        ".#######.",
    ],
    "book": [
        ".###.###.",
        "#...#...#",
        "#.#.#.#.#",
        "#...#...#",
        "#.#.#.#.#",
        "#...#...#",
        "#.#.#.#.#",
        "####.####",
        ".........",
    ],
    "trophy": [
        "#########",
        "#.#####.#",
        "#.#####.#",
        ".#######.",
        "..#####..",
        "...###...",
        "....#....",
        "..#####..",
        ".#######.",
    ],
})

CATALOG_SLOTS = {0: "button:gui/feature/codex", 9: "button:gui/feature/achievements", 18: "item",
                 27: "item", 36: "item", **{i: "item" for i in (2, 3, 4, 11, 12, 13, 20, 21, 29)},
                 45: "button:gui/back", 48: "button:gui/arrow_prev", 49: "item",
                 50: "button:gui/arrow_next", 53: "button:gui/info"}


@layout("market", 6, {**CATALOG_SLOTS, 46: "item", 47: "item", 51: "button:gui/sort"}, "Market")
def _market(p: Painter):
    catalog(p, "scales", "cyan")
    p.nav_bar({**NAV6, 46: "seat", 47: "seat", 51: "seat"})


@layout("codex", 6, CATALOG_SLOTS, "Codex")
def _codex(p: Painter):
    catalog(p, "book", "xp", parchment=True)
    p.nav_bar(NAV6)


@layout("achievements", 6, CATALOG_SLOTS, "Achievements")
def _achievements(p: Painter):
    catalog(p, "trophy", "hp")
    p.nav_bar(NAV6)


# ========================================================================================= journal
@layout("journal", 6, {4: "button:gui/feature/journal", 13: "item", 22: "item", 31: "item", 40: "item",
                       1: "item", 2: "item", 3: "item", 10: "item", 11: "item",
                       15: "item", 32: "item", 33: "item", 42: "button:gui/confirm", 44: "button:gui/cancel",
                       45: "button:gui/back", 48: "button:gui/arrow_prev", 49: "item",
                       50: "button:gui/arrow_next", 53: "button:gui/info"}, "Journal")
def _journal(p: Painter):
    lx0, ly0, lx1, ly1 = srect(0, 39)
    rx0, _, rx1, _ = srect(5, 44)
    # leather cover behind both pages
    p.rect(4, ly0 - 1, W - 5, ly1 + 3, "leather.1")
    p.bevel_rect(4, ly0 - 1, W - 5, ly1 + 3, "leather.2", "leather.0")
    p.hline(5, W - 6, ly1 + 3, "ink.1")
    p.parchment(5, ly0, lx1 + 2, ly1 + 1)
    p.parchment(rx0 - 2, ly0, W - 6, ly1 + 1)
    # ribbon bookmark on the left page margin
    x = 12
    rb = ly0 + 46
    for y in range(ly0, rb - 2):
        p.px(x - 2, y, "ink.1")
        p.px(x - 1, y, "hp.2")
        p.px(x, y, "hp.1")
        p.px(x + 1, y, "hp.1")
        p.px(x + 2, y, "hp.0")
        p.px(x + 3, y, "ink.1")
    for k in range(3):
        for dx in range(-1, 3):
            if (dx < 0.5 and dx >= -1 + k) or (dx > 0.5 and dx <= 2 - k):
                p.px(x + dx, rb - 2 + k, "hp.1" if dx < 2 else "hp.0")
        p.px(x - 1 + k, rb - 2 + k, "ink.1") if k else None
    for y in range(rb - 2, rb + 1):
        p.px(x, y, "parch.3")
        p.px(x + 1, y, "parch.3")
    p.px(x, rb - 2, "ink.1")
    p.px(x + 1, rb - 2, "ink.1")
    p.well_tray([r * 9 + c for r in range(5) for c in range(1, 4)])
    # spine with tab seats
    sx = slot_xy(4)[0]
    p.rect(sx - 1, ly0 - 1, sx + 18, ly1 + 3, "leather.0")
    p.vline(sx - 1, ly0 - 1, ly1 + 3, "ink.1")
    p.vline(sx + 18, ly0 - 1, ly1 + 3, "ink.1")
    for r in range(5):
        p.seat_slot(4 + 9 * r)
    # right page: selected quest, ruled lines, rewards, actions
    p.ornate(15)
    for k, yy in enumerate((center(15)[1] - 6, center(15)[1], center(15)[1] + 6)):
        p.hline(rx0 + 2, slot_xy(15)[0] - 6, yy, "parch.2")
        p.hline(slot_xy(15)[0] + 24, rx1 - 2, yy, "parch.2")
    p.gold_h(rx0 + 2, rx1 - 2, slot_xy(24)[1] + 12)
    p.diamond((rx0 + rx1) // 2, slot_xy(24)[1] + 12, 2, "gold", "cyan", 1)
    p.well_tray([32, 33, 34, 35], metal="gold")
    p.seat_slot(42)
    p.seat_slot(44)
    p.nav_bar(NAV6)


# =================================================================================== constellation
CONST_NODES = [4, 12, 14, 20, 22, 24, 28, 31, 34, 36, 38, 40, 42, 44]
CONST_EDGES = [(4, 12), (4, 14), (12, 20), (14, 24), (20, 28), (24, 34), (28, 36), (34, 44), (36, 38),
               (38, 40), (40, 42), (42, 44), (12, 22), (14, 22), (22, 31), (31, 40)]
STARS = [(12, 22), (30, 47), (47, 19), (60, 70), (64, 99), (112, 21), (126, 52), (139, 33), (150, 64),
         (163, 90), (20, 86), (98, 47), (80, 64), (110, 81), (22, 58), (160, 20), (58, 30), (122, 101),
         (38, 102), (96, 98)]


@layout("constellation", 6, {**{i: "item" for i in (4, 12, 14, 22, 20)}, 45: "button:gui/back",
                             46: "button:gui/feature/constellation", 47: "item", 49: "item",
                             53: "button:gui/info"}, "Constellation")
def _constellation(p: Painter):
    x0, y0, x1, y1 = srect(0, 44)
    p.rect(x0 - 3, y0 - 2, x1 + 3, y1 + 2, "ink.0")
    p.bevel_rect(x0 - 3, y0 - 2, x1 + 3, y1 + 2, "ink.1", BODY_LIT)
    # faint nebula band along the diagonal (two flat tones, no gradients)
    for y in range(y0, y1 + 1):
        for x in range(x0 - 2, x1 + 3):
            t = (x - x0) - (y - y0) * 1.6
            if abs(t - 60) < 22:
                p.px(x, y, "ink.1")
            if abs(t - 60) < 9:
                p.px(x, y, "cyan.0")
    for sx, sy in STARS:
        X, Y = x0 + sx - 7, y0 + sy - 17
        if (sx + sy) % 3 == 0:
            p.px(X, Y, "cyan.4")
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                p.px(X + dx, Y + dy, "cyan.1")
        else:
            p.px(X, Y, "cyan.2" if (sx * sy) % 2 else "parch.4")

    # No fixed sockets or edges: boards are data-driven and the menu scrolls a 9x5 view over them, so the
    # node icons (resona:gui/constellation/<kind>_<state>) carry their own dark rims
    # (docs/modules/progression.md 7.2). CONST_NODES / CONST_EDGES are kept only as the old layout record.
    used = {45: "seat", 49: "seat", 53: "seat"}
    for k, i in enumerate((46, 47, 48, 50, 51, 52)):
        used[i] = "active" if k == 0 else "seat"
    p.nav_bar(used)


# ====================================================================================== reputation
FACTIONS = {1: ("ink.1", "cloth.0", "cloth.1"), 4: ("ink.1", "cyan.0", "cyan.1"),
            7: ("ink.1", "xp.0", "xp.1")}


@layout("reputation", 6, {1: "item", 4: "item", 7: "item", 10: "item", 13: "item", 16: "item", 19: "item",
                          22: "item", 45: "button:gui/back", 53: "button:gui/info"}, "Reputation")
def _reputation(p: Painter):
    for c, cloth in FACTIONS.items():
        x, y = slot_xy(c)
        p.banner(x - 14, x + 31, y + 2, 17 + 18 * 5 + 3, cloth, notch=7)
        p.ornate(c)
        x0, y0 = slot_xy(c + 9)
        p.trim_tray(x0 - 1, y0 - 1, x0 + 18, y0 + 18 * 4, "gold")
        p.slots([c + 9 * r for r in range(1, 5)])
    p.nav_bar({45: "seat", 53: "seat"})


# ========================================================================================== season
@layout("season", 6, {4: "item", **{i: "item" for i in (9, 10, 11, 12, 27, 28, 37, 38, 39)},
                      **{i: "button:gui/season_progress" for i in (18, 19, 20)},
                      45: "button:gui/back", 48: "button:gui/arrow_prev", 49: "item",
                      50: "button:gui/arrow_next", 53: "button:gui/info"}, "Season")
def _season(p: Painter):
    p.ornate(4)
    cy = center(4)[1]
    for side in (-1, 1):
        x0 = 88 + side * 14
        x1 = 88 + side * 76
        p.gold_h(min(x0, x1), max(x0, x1), cy)
        p.diamond(x1, cy, 2, "gold", "cyan", 1)
    p.well_tray(list(range(9, 18)), metal="gold")
    # progress rail through row 2: a recessed channel the plugin fills with progress items
    x0, y0, x1, y1 = srect(18, 26)
    p.rect(x0, y0 + 4, x1, y1 - 4, "ink.1")
    p.bevel_rect(x0, y0 + 4, x1, y1 - 4, "ink.0", BODY_LIT)
    for i in range(18, 27):
        cx, cy2 = center(i)
        p.diamond(cx, cy2, 3, "gold")
    p.well_tray(list(range(27, 36)), metal="crystal")
    p.well_tray(list(range(37, 44)))
    for i in (36, 44):
        p.diamond(center(i)[0], center(i)[1], 2, "gold")
    p.nav_bar(NAV6)


# =========================================================================================== party
G["crown"] = [
    "#..#..#",
    "##.#.##",
    "#######",
    "#.#.#.#",
    "#######",
]


@layout("party", 6, {9: "item", 11: "item", 13: "item", 18: "button:gui/class/vanguard",
                     20: "button:gui/class/cantor", 22: "button:gui/class/seeker",
                     29: "button:gui/feature/party", 31: "item", 33: "item",
                     38: "button:gui/confirm", 40: "button:gui/feature/party", 42: "button:gui/cancel",
                     45: "button:gui/back", 53: "button:gui/info"}, "Party")
def _party(p: Painter):
    for k, c in enumerate((0, 2, 4, 6, 8)):
        p.ornate(9 + c, gem="cyan" if k else "gold")
        p.round_slot(18 + c)
    p.center_glyph(G["crown"], center(0)[0], center(0)[1] + 4, mode="inlay")
    for r in (3, 4):
        x0, y0, x1, y1 = srect(9 * r + 2, 9 * r + 6)
        p.groove_h(x0 + 18, x1 - 18, center(9 * r)[1])
        for c in (2, 4, 6):
            p.seat_slot(9 * r + c)
    p.nav_bar({45: "seat", 53: "seat"})


# =========================================================================================== guild
@layout("guild", 6, {4: "item", **{i: "item" for i in (10, 11, 12, 13, 19, 20)},
                     37: "button:gui/feature/bank", 38: "button:gui/feature/talents", 39: "button:gui/feature/season",
                     41: "button:gui/feature/reputation", 42: "button:gui/feature/mail",
                     43: "button:gui/feature/settings",
                     45: "button:gui/back", 48: "button:gui/arrow_prev", 49: "item",
                     50: "button:gui/arrow_next", 53: "button:gui/info"}, "Guild")
def _guild(p: Painter):
    x, y = slot_xy(4)
    p.banner(x - 34, x - 6, y - 1, y + 15, ("mp.0", "mp.1", "mp.2"), notch=4)
    p.banner(x + 23, x + 51, y - 1, y + 15, ("mp.0", "mp.1", "mp.2"), notch=4)
    p.ornate(4)
    side_posts(p, (0, 8), 1, 3)
    p.well_tray([r * 9 + c for r in (1, 2, 3) for c in range(1, 8)], metal="gold")
    for i in (37, 38, 39, 41, 42, 43):
        p.seat_slot(i)
    p.diamond(center(40)[0], center(40)[1], 3, "gold", "mp", 1)
    p.nav_bar(NAV6)


# ========================================================================================= friends
# FriendsMenu: friends 7x4 (10-16 ... 37-43), 4 summary, 45 back, 46 add, 47 blocked list, 48/49/50 pages,
# 51 social settings, 53 help (52 unused: no seat). On generic_6 the 45 empty wells read as a broken chest.
@layout("friends", 6, {4: "item", **{i: "item" for i in (10, 11, 12, 20, 21)},
                       45: "button:gui/back", 46: "button:gui/feature/character", 47: "button:gui/slot_locked",
                       48: "button:gui/arrow_prev", 49: "button:gui/page", 50: "button:gui/arrow_next",
                       51: "button:gui/feature/settings", 53: "button:gui/info"}, "Friends")
def _friends(p: Painter):
    x, y = slot_xy(4)
    p.banner(x - 34, x - 6, y - 1, y + 15, ("cyan.1", "cyan.2", "cyan.3"), notch=4)
    p.banner(x + 23, x + 51, y - 1, y + 15, ("cyan.1", "cyan.2", "cyan.3"), notch=4)
    p.ornate(4)
    side_posts(p, (0, 8), 1, 4)
    p.well_tray([r * 9 + c for r in (1, 2, 3, 4) for c in range(1, 8)], metal="steel")
    p.nav_bar({45: "seat", 46: "seat", 47: "seat", 48: "prev", 49: "seat", 50: "next", 51: "seat", 53: "seat"})


# ======================================================================================= waystones
WAYSTONES = {  # slot -> region
    2: "hushed_tundra", 3: "hushed_tundra", 7: "fallen_belfry", 16: "fallen_belfry",
    13: "hollow_deep", 22: "hollow_deep", 19: "rustwood", 28: "rustwood",
    24: "glass_dunes", 33: "glass_dunes", 30: "whispering_fields", 31: "whispering_fields",
    36: "ashen_mire", 37: "ashen_mire", 40: "lumen_harbor", 41: "lumen_harbor",
}


@layout("waystones", 6, {2: "item", 13: "item", 40: "item", 41: "item", 30: "item", 7: "item",
                         45: "button:gui/back", 49: "item", 53: "button:gui/info"}, "Waystones")
def _waystones(p: Painter):
    from .worldmap import draw_map, lens_socket
    x0, y0, x1, y1 = srect(0, 44)
    draw_map(p, x0 - 3, y0 - 2, x1 + 3, y1 + 2)
    for i in WAYSTONES:
        lens_socket(p, *slot_xy(i), p.pal)
    p.nav_bar({45: "seat", 49: "seat", 53: "seat"})


# ========================================================================================= settings
@layout("settings", 5, {1: "item", 3: "button:gui/toggle_on", 5: "item", 7: "button:gui/toggle_off",
                        10: "item", 12: "button:gui/toggle_on", 36: "button:gui/back", 40: "button:gui/cancel",
                        44: "button:gui/info"}, "Settings")
def _settings(p: Painter):
    for r in range(4):
        for c in (1, 5):
            i = 9 * r + c
            p.slot(i)
            cx, cy = center(i)
            for x in range(cx + 11, cx + 26, 2):
                p.px(x, cy, "ink.2")
                p.px(x, cy + 1, BODY_LIT)
            p.seat_slot(i + 2)
    x, _ = center(4)
    p.groove_v(x, 19, 17 + 18 * 4 - 3)
    p.nav_bar({36: "seat", 39: "prev", 40: "seat", 41: "next", 44: "seat"})


# ============================================================================================ trade
TRADE_LEFT = [r * 9 + c for r in range(4) for c in range(4)]
TRADE_RIGHT = [r * 9 + c for r in range(4) for c in range(5, 9)]
G["exchange"] = [
    "....#....",
    ".....#...",
    "#########",
    ".....#...",
    "....#....",
    ".........",
    "...#.....",
    "..#......",
    "#########",
    "..#......",
    "...#.....",
]


@layout("trade", 6, {0: "item", 1: "item", 9: "item", 5: "item", 6: "item", 36: "item",
                     38: "button:gui/confirm", 40: "item", 42: "item", 44: "item",
                     45: "button:gui/cancel", 49: "button:gui/confirm", 53: "button:gui/info"}, "Trade")
def _trade(p: Painter):
    p.well_tray(TRADE_LEFT, metal="gold")
    p.well_tray(TRADE_RIGHT, metal="steel")
    cx, _ = center(4)
    p.groove_v(cx, 19, 17 + 18 * 4 - 3)
    p.center_glyph(G["exchange"], cx, center(22)[1] - 9, mode="inlay")
    p.seat_slot(36)
    p.round_slot(38)
    p.round_slot(40, gem_ring="crystal")
    p.round_slot(42, gem_ring="steel")
    p.seat_slot(44, metal="steel")
    p.nav_bar({45: "seat", 49: "active", 53: "seat"})
