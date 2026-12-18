"""Menu backgrounds the plugin asked for but the pack lacked (font ``resona:menu_extra``, declared in
resourcepack/glyphs/menu_extra.yml), the tab-list logo ``tab.logo`` and the disabled tier-stepper badges
``gui/arrow_up_disabled`` / ``gui/arrow_down_disabled`` (rift gate). docs/ART.md "빠진 아트 보충".

A separate font keeps the code points of the shared ``resona:menu`` font unchanged (like menu_cosmetic /
menu_activity). Layouts use the same Painter vocabulary and shared frame as menus.py (``menus.base``); the slot
maps follow the menus' Java classes (named per layout) and the module docs (social.md §11.1, profession.md
§11.1, dungeon.md §10-11).
"""
from __future__ import annotations

import math

import numpy as np

from . import menus
from .menu_kit import METAL, Painter, slot_xy
from .menus import G, NAV6, center, side_posts, srect

METAL.setdefault("rift", ["vio.1", "vio.2", "vio.3", "vio.4", "vio.5"])
METAL.setdefault("wood", ["wood.0", "wood.1", "wood.2", "wood.3", "parch.4"])

EXTRA: dict[str, dict] = {}


def layout(name, rows, slots=None):
    def deco(fn):
        EXTRA[name] = {"rows": rows, "draw": fn, "slots": slots or {}}
        return fn
    return deco


def build_layout(name, pal):
    spec = EXTRA[name]
    p = Painter(spec["rows"], pal)
    menus.base(p, spec["draw"])
    return p.image()


# ------------------------------------------------------------------------------------------- symbols
SYM = {
    "party": [          # two people, the front one overlapping (same drawing as gui/feature/party)
        "..##......",
        ".####..##.",
        ".####.####",
        "..##..####",
        ".......##.",
        ".####.....",
        "#####.###.",
        "####.#####",
        "###.######",
        "###.######",
    ],
    "pin": ["##", "##"],
    "quill": [
        ".......##",
        "......###",
        ".....###.",
        "....###..",
        "...###...",
        "..###....",
        ".##......",
        "#........",
    ],
    "fork": [           # "one or the other": a double-headed arrow
        "..#.....#..",
        ".##.....##.",
        "###########",
        ".##.....##.",
        "..#.....#..",
    ],
    "hourglass": [
        "#######",
        ".#...#.",
        "..#.#..",
        "...#...",
        "..#.#..",
        ".#...#.",
        "#######",
    ],
    "laurel": [
        "#.",
        "##",
        ".#",
        "#.",
        "##",
        ".#",
        "#.",
        "##",
        ".#",
    ],
}

DIG = {**menus.DIGITS,
       "0": ["###", "#.#", "#.#", "#.#", "###"],
       "7": ["###", "..#", ".#.", ".#.", ".#."]}


def number(p, text, x, y, mode="deboss", **kw):
    """Engraved number with 1 px between 3x5 digits (left edge at x)."""
    for k, ch in enumerate(text):
        p.glyph(DIG[ch], x + 4 * k, y, mode=mode, **kw)


def pins(p, xs, y):
    """Red-headed pins (2x2 hp heads with a lit corner and an ink rim)."""
    for x in xs:
        p.rect(x - 1, y - 1, x + 2, y + 2, "ink.1")
        p.px(x, y, "hp.3")
        p.px(x + 1, y, "hp.2")
        p.px(x, y + 1, "hp.2")
        p.px(x + 1, y + 1, "hp.1")


# ======================================================================================= party finder
# PartyFinderMenu: listings 10-16, 19-25, 28-34 (22 = "no listings" note), 45 back, 48 / 50 pages, 49 page,
# 53 help. A notice board: wooden frame round a parchment sheet holding the 21 postings, two red pins.
@layout("party_finder", 6, {**{i: "item" for i in (10, 11, 12, 20, 21)}, 45: "button:gui/back",
                            48: "button:gui/arrow_prev", 49: "button:gui/sort", 50: "button:gui/arrow_next",
                            53: "button:gui/info"})
def _party_finder(p: Painter):
    x0, y0, x1, y1 = srect(10, 34)
    # wooden board frame (3 px) round a parchment sheet
    p.rect(x0 - 6, y0 - 6, x1 + 6, y1 + 6, "ink.1")
    p.rect(x0 - 5, y0 - 5, x1 + 5, y1 + 5, "wood.1")
    p.bevel_rect(x0 - 5, y0 - 5, x1 + 5, y1 + 5, "wood.3", "wood.0", corner="wood.1")
    p.bevel_rect(x0 - 4, y0 - 4, x1 + 4, y1 + 4, "wood.2", "wood.1")
    p.parchment(x0 - 3, y0 - 3, x1 + 3, y1 + 3)
    p.well_tray([r * 9 + c for r in (1, 2, 3) for c in range(1, 8)])
    pins(p, (x0 - 1, x1), y0 - 2)
    # header row: a carved two-figure sign between two short engraved rules
    cx, cy = center(4)
    p.center_glyph(SYM["party"], cx, cy - 2, mode="inlay", metal="gold")
    p.groove_h(x0 + 4, cx - 12, cy - 2)
    p.groove_h(cx + 11, x1 - 4, cy - 2)
    p.diamond(x0 + 2, cy - 2, 1, "gold")
    p.diamond(x1 - 2, cy - 2, 1, "gold")
    # row 4: a shelf ledge under the board with a quill resting on it
    ly = slot_xy(36)[1] + 9
    p.groove_h(x0 - 2, x1 + 2, ly)
    p.glyph(SYM["quill"], x1 - 22, ly - 9, mode="inlay", metal="wood")
    p.nav_bar(NAV6)


# ========================================================================================= guild bank
# GuildBankMenu: storage 0-44, 45 back, 48 / 50 tab arrows, 49 tab number, 51 daily limit, 52 locked tab, 53 help.
# The personal vault (menu.bg.bank) in guild blue and gold: a gold-trimmed tray, blue-gem corner studs and a small
# guild tower engraved on the footer rail between the tab arrows.
@layout("guild_bank", 6, {**{i: "item" for i in range(0, 45, 4)}, 45: "button:gui/back", 48: "button:gui/arrow_prev",
                          49: "button:gui/sort", 50: "button:gui/arrow_next", 51: "button:gui/info",
                          52: "button:gui/slot_locked", 53: "button:gui/info"})
def _guild_bank(p: Painter):
    p.well_tray(list(range(45)), metal="gold")
    x0, y0, x1, y1 = srect(0, 44)
    for x, y in ((x0 - 2, y0 - 2), (x1 + 2, y0 - 2), (x0 - 2, y1 + 2), (x1 + 2, y1 + 2)):
        p.diamond(x, y, 2, "gold", "mp", 0)
    p.nav_bar({45: "seat", 48: "prev", 49: "seat", 50: "next", 51: "seat", 52: "seat", 53: "seat"})
    for i in (46, 47):
        cx, cy = center(i)
        p.diamond(cx, cy - 1, 3 if i == 46 else 2, "gold", "mp" if i == 46 else None, 1)


# ===================================================================================== guild progress
# GuildProgressMenu: 4 guild crest, 10-16 weekly goals, 28-34 / 37-43 perks, 45 back, 48 / 50 perk pages,
# 49 reset timer, 53 help.
@layout("guild_progress", 6, {4: "item", **{i: "item" for i in (10, 11, 12, 28, 29, 30, 37)},
                              45: "button:gui/back", 48: "button:gui/arrow_prev", 49: "button:gui/sort",
                              50: "button:gui/arrow_next", 53: "button:gui/info"})
def _guild_progress(p: Painter):
    x, y = slot_xy(4)
    p.banner(x - 34, x - 6, y - 1, y + 15, ("mp.0", "mp.1", "mp.2"), notch=4)
    p.banner(x + 23, x + 51, y - 1, y + 15, ("mp.0", "mp.1", "mp.2"), notch=4)
    p.ornate(4)
    # weekly goals: one gold-trimmed tray with a progress rail engraved under the wells (a bar, read left to right)
    gx0, gy0, gx1, gy1 = srect(10, 16)
    p.trim_tray(gx0 - 1, gy0 - 1, gx1 + 1, gy1 + 3)
    p.slots(range(10, 17))
    p.rect(gx0, gy1 + 1, gx1, gy1 + 2, "ink.1")
    for xx in range(gx0 + 1, gx1):
        p.px(xx, gy1 + 1, "xp.1" if xx < gx0 + (gx1 - gx0) * 3 // 7 else "ink.2")
    for c in range(1, 7):
        xx = slot_xy(10 + c)[0]
        p.px(xx, gy1 + 1, "ink.0")
    # row 2: divider with the guild tower inlaid
    cy = center(22)[1]
    p.groove_h(14, 162, cy)
    p.diamond(center(22)[0], cy, 4, "gold", "mp", 2)
    p.diamond(14, cy, 1, "gold")
    p.diamond(162, cy, 1, "gold")
    side_posts(p, (0, 8), 3, 4)
    p.well_tray([r * 9 + c for r in (3, 4) for c in range(1, 8)], metal="gold")
    p.nav_bar(NAV6)


# ========================================================================================== guild log
# GuildLogMenu: entries 0-44 (22 = "empty" note), 45 back, 48 / 50 pages, 49 page, 53 help. A ledger: parchment
# sheet ruled under each row of entries, a red margin line down the left.
@layout("guild_log", 6, {**{i: "item" for i in range(0, 27, 2)}, 45: "button:gui/back", 48: "button:gui/arrow_prev",
                         49: "button:gui/sort", 50: "button:gui/arrow_next", 53: "button:gui/info"})
def _guild_log(p: Painter):
    x0, y0, x1, y1 = srect(0, 44)
    p.parchment(x0 - 3, y0 - 2, x1 + 3, y1 + 2)
    p.well_tray(list(range(45)))
    # ledger rules on the parchment strips outside the tray (left / right margins) per row
    for r in range(5):
        yy = slot_xy(9 * r)[1] + 17
        for xx in (x0 - 2, x1 + 2):
            p.px(xx, yy, "parch.1")
    p.vline(x0 - 2, y0, y1, "hp.1")
    p.nav_bar(NAV6)


# ================================================================================= profession mastery
# MasteryMenu: per tier r = 0..3 a marker at r*9+1 (milestone 25/50/75/100 engraved beside it) and two choices at
# r*9+3 / r*9+5 with an "or" fork between; markers joined by a vertical rail. 45 back, 49 profession, 53 help.
MASTERY_STEPS = ("25", "50", "75", "100")


@layout("profession_mastery", 6, {1: "button:gui/toggle_on", 3: "item", 5: "item", 10: "button:gui/slot_locked",
                                  12: "item", 14: "item", 45: "button:gui/back", 49: "item", 53: "button:gui/info"})
def _profession_mastery(p: Painter):
    x0, y0, x1, y1 = srect(0, 35)
    # warm workbench: a wood-trimmed leather panel behind the ladder
    p.rect(x0 - 2, y0 - 1, x1 + 2, y1 + 1, "leather.0")
    p.bevel_rect(x0 - 3, y0 - 2, x1 + 3, y1 + 2, "wood.3", "wood.0", corner="wood.1")
    p.bevel_rect(x0 - 4, y0 - 3, x1 + 4, y1 + 3, "ink.1", "ink.1")
    for yy in range(y0, y1 + 1, 6):
        p.hline(x0 - 1, x1 + 1, yy, "leather.1")
    mx = center(1)[0]
    p.rect(mx - 1, center(1)[1], mx + 1, center(28)[1], "ink.1")
    p.vline(mx, center(1)[1], center(28)[1], "gold.2")
    for r in range(4):
        b = 9 * r
        p.round_slot(b + 1, gem_ring="gold")
        number(p, MASTERY_STEPS[r], slot_xy(b)[0] + (3 if len(MASTERY_STEPS[r]) == 2 else 1), center(b)[1] - 2,
               mode="inlay", metal="gold")
        # rail from the marker to the fork, then the two choice wells
        cy = center(b)[1]
        p.rect(slot_xy(b + 2)[0], cy - 1, slot_xy(b + 2)[0] + 17, cy + 1, "ink.1")
        p.hline(slot_xy(b + 2)[0], slot_xy(b + 2)[0] + 17, cy, "gold.2")
        p.well_tray([b + 3])
        p.well_tray([b + 5])
        p.center_glyph(SYM["fork"], center(b + 4)[0], cy, mode="inlay", metal="gold")
        # right side: the tier's dots (one per tier reached) on the leather
        for k in range(r + 1):
            p.diamond(slot_xy(b + 6)[0] + 6 + 7 * k, cy, 1, "bronze")
    p.nav_bar({45: "seat", 49: "seat", 53: "seat"})


# =============================================================================================== rift
# RiftGateMenu: row 0 modifiers 2 / 6 (3 / 5 when more than two), 4 season; row 1 tier 13 with steppers 10 / 11 /
# 15 / 16; row 2 random 18 + themes 19-26; row 3 party 29-33; row 4 record 38, leaderboard 42; 45 close, 49 open,
# 53 guide. Dark amethyst slab split by a glowing rift seam; crystal studs in the margins.
@layout("rift", 6, {2: "item", 4: "button:gui/rift/season", 6: "item", 10: "button:gui/arrow_down",
                    11: "button:gui/arrow_down", 13: "button:gui/rift/keystone", 15: "button:gui/arrow_up",
                    16: "button:gui/arrow_up", 18: "button:gui/rift/theme/random", 19: "item", 20: "item", 21: "item",
                    29: "item", 30: "item", 38: "button:gui/rift/record", 42: "button:gui/rift/leaderboard",
                    45: "button:gui/close", 49: "button:gui/rift/start", 53: "button:gui/info"})
def _rift(p: Painter):
    # slab: violet-black plate over the container area with a jagged seam down the middle
    x0, y0, x1, y1 = 4, 16, 171, 17 + 18 * 5 - 1
    p.rect(x0, y0, x1, y1, "vio.0")
    seam = []
    x = 88
    for yy in range(y0, y1 + 1):
        x += (1 if (yy * 7) % 5 == 0 else -1 if (yy * 3) % 7 == 0 else 0)
        seam.append((x, yy))
    for (sx, yy) in seam:
        p.px(sx - 1, yy, "vio.2")
        p.px(sx, yy, "vio.4")
        p.px(sx + 1, yy, "vio.1")
    # crystal studs in the free cells of row 0 / row 1 / row 4
    for i in (0, 8, 9, 17, 36, 44):
        cx, cy = center(i)
        p.diamond(cx, cy, 3, "rift", "cyan", 1)
    # row 0: modifier medal sockets, season hourglass socket
    for i in (2, 3, 5, 6):
        p.round_slot(i, gem_ring="rift")
    p.round_slot(4, gem_ring="gold")
    # row 1: tier diamond with gold frame, stepper notches
    p.ornate(13, metal="gold", gem="cyan")
    for i in (10, 11, 15, 16):
        p.seat_slot(i, metal="rift")
    for i in (12, 14):
        cx, cy = center(i)
        p.center_glyph(["#..", "##.", "###", "##.", "#.."] if i == 14 else ["..#", ".##", "###", ".##", "..#"],
                       cx, cy, mode="inlay", metal="rift")
    # row 2: theme windows (random first, framed in vio)
    tx0, ty0, tx1, ty1 = srect(18, 26)
    p.trim_tray(tx0, ty0 - 1, tx1, ty1 + 1, metal="rift")
    p.slots(range(18, 27))
    xx, yy = slot_xy(18)
    p.bevel_rect(xx, yy, xx + 17, yy + 17, "vio.4", "vio.2")
    # row 3: five party pedestals
    for i in range(29, 34):
        p.round_slot(i, gem_ring="steel")
    # row 4: record / leaderboard plaques
    for i in (38, 42):
        p.seat_slot(i, metal="gold")
    p.center_glyph(SYM["hourglass"], center(40)[0], center(40)[1], mode="deboss", floor="vio.0", shadow="ink.1",
                   lip="vio.2")
    # footer: open-rift button framed in glowing violet
    p.nav_bar({45: "seat", 53: "seat"})
    xx, yy = slot_xy(49)
    p.bevel_rect(xx - 3, yy - 1, xx + 20, yy + 18, "ink.1", "ink.1")
    p.bevel_rect(xx - 2, yy, xx + 19, yy + 17, "vio.4", "vio.2", corner="vio.3")
    p.seat(xx, yy, active=True, metal="rift")


# =================================================================================== rift leaderboard
# LeaderboardMenu: class tabs 1-3 / 5-7 (party size tabs 2-6), entries 10-16, 19-25, 28-34, 37-43 (top three:
# 10 / 11 / 12), 45 back, 46 / 47 mode tabs, 48 / 50 seasons, 49 my record, 53 help.
@layout("rift_leaderboard", 6, {1: "button:gui/class/vanguard", 2: "button:gui/class/seeker", 10: "button:gui/rift/rank_1",
                                11: "button:gui/rift/rank_2", 12: "button:gui/rift/rank_3", 13: "button:gui/rift/rank",
                                45: "button:gui/back", 46: "item", 47: "item", 48: "button:gui/arrow_prev",
                                49: "button:gui/rift/record", 50: "button:gui/arrow_next", 53: "button:gui/info"})
def _rift_leaderboard(p: Painter):
    # tab strip
    tx0, ty0, tx1, ty1 = srect(1, 7)
    p.tray(tx0 - 1, ty0 - 1, tx1 + 1, ty1 + 1)
    for i in range(1, 8):
        p.seat_slot(i)
    # laurel pillars in columns 0 / 8 of rows 1-4
    for c in (0, 8):
        x, ya = slot_xy(9 + c)
        _, yb = slot_xy(36 + c)
        yb += 17
        p.plate(x, ya, x + 17, yb, inner=False)
        p.groove_v(x + 8, ya + 4, yb - 4)
        for k in range(4):
            yy = ya + 6 + 18 * k
            p.glyph(SYM["laurel"], x + 5, yy, mode="inlay", metal="xp")
            p.glyph([r[::-1] for r in SYM["laurel"]], x + 10, yy, mode="inlay", metal="xp")
        p.diamond(x + 8, ya + 2, 1, "gold")
        p.diamond(x + 8, yb - 2, 1, "gold")
    p.well_tray([r * 9 + c for r in (1, 2, 3, 4) for c in range(1, 8)], metal="steel")
    for i, metal in ((10, "gold"), (11, "steel"), (12, "bronze")):
        x, y = slot_xy(i)
        ramp = METAL[metal]
        p.bevel_rect(x, y, x + 17, y + 17, ramp[3], ramp[1], corner=ramp[2])
    p.nav_bar({45: "seat", 46: "seat", 47: "seat", 48: "prev", 49: "seat", 50: "next", 53: "seat"})


# ============================================================================================ tab logo
# 96 x 14, ascent 13 (top 6 px above the logo's text line, inside the empty first header line): "RESONA" in
# engraved gold capitals, the O as a cracked bell ring with a cyan core, a resonance arc pair on each side.
LETTERS = {
    "R": ["#####.", "##..##", "##..##", "#####.", "##.##.", "##..##", "##..##"],
    "E": ["######", "##....", "##....", "#####.", "##....", "##....", "######"],
    "S": [".####.", "##..##", "##....", ".####.", "....##", "##..##", ".####."],
    "N": ["##..##", "###.##", "######", "##.###", "##..##", "##..##", "##..##"],
    "A": ["..##..", ".####.", "##..##", "##..##", "######", "##..##", "##..##"],
}


def tab_logo(pal):
    from .draw import Canvas, bevel_tones
    W, H = 96, 14
    cv = Canvas(W, H, pal)
    word = "RES?NA"
    widths = [6 if ch != "?" else 9 for ch in word]
    gap = 2
    total = sum(widths) + gap * (len(word) - 1)
    x = (W - total) // 2
    top = 3
    mask = np.zeros((H, W), dtype=bool)
    ring = None
    for ch, w in zip(word, widths):
        if ch == "?":
            ring = (x + 4, top + 3)
        else:
            for j, row in enumerate(LETTERS[ch]):
                for i, c in enumerate(row):
                    if c == "#":
                        mask[top + j, x + i] = True
        x += w + gap
    # O = bell ring 9x9 around (cx, cy): outer radius 4.6, inner 2.4, crack notch at top right
    cx, cy = ring
    for j in range(H):
        for i in range(W):
            d = math.hypot(i - cx, j - cy)
            if 2.4 < d <= 4.6 and not (i == cx + 1 and j <= cy - 3):
                mask[j, i] = True
    tone = bevel_tones(mask)
    ramp = ["gold.1", "gold.2", "gold.3", "gold.4"]
    pad = np.pad(mask, 1)
    near = (pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]) & ~mask
    for j in range(H):
        for i in range(W):
            if near[j, i]:
                cv.px(i, j, "ink.1")
            if mask[j, i]:
                t = tone[j, i]
                cv.px(i, j, ramp[min(3, t + 1)] if t >= 0 else ramp[1])
    # drop shadow one pixel down-right on the outline's lower edge (reads on the bright tab background)
    for j in range(H - 1, 0, -1):
        for i in range(W - 1, 0, -1):
            if not mask[j, i] and not near[j, i] and (mask[j - 1, i - 1] or near[j - 1, i - 1]):
                cv.px(i, j, "ink.0", 140)
    # cyan core of the bell ring
    cv.px(cx, cy, "cyan.4")
    cv.px(cx - 1, cy, "cyan.3")
    cv.px(cx, cy - 1, "cyan.5")
    cv.px(cx, cy + 1, "cyan.2")
    cv.px(cx + 1, cy, "cyan.2")
    # resonance arcs, two on each side, centred on the cap height
    lx0 = (W - total) // 2
    rx1 = lx0 + total - 1
    my = top + 3
    for side, base_x in ((-1, lx0 - 3), (1, rx1 + 3)):
        for k, (col, r) in enumerate((("cyan.3", 0), ("cyan.2", 3))):
            xx = base_x + side * r
            for dy in range(-3, 4):
                bend = 1 if abs(dy) >= 2 else 0
                cv.px(xx - side * bend, my + dy, col)
    return cv.image()


def generate(ctx):
    pal = ctx.palette
    for name in EXTRA:
        ctx.gen_images[f"menu_extra/{name}"] = build_layout(name, pal)
    ctx.gen_images["tab/logo"] = tab_logo(pal)
    from . import gui_icons
    for d in ("up", "down"):
        ctx.gen_images[f"gui/arrow_{d}_disabled"] = gui_icons.badge(pal, "dark", f"arrow_{d}", "steel", None)
