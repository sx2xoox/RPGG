"""Vanilla panels and menu chrome (batch "vanilla-rest", docs/ART.md §16).

* creative inventory: ``container/creative_inventory/tab_{items,item_search,inventory}.png`` (195x136) and the
  28 tab sprites ``tab_{top,bottom}_{selected,unselected}_{1..7}`` (26x32)
* recipe book: ``recipe_book.png`` (147x166 blitted from (1, 1)) and every ``sprites/recipe_book/*`` sprite
  except the toggle button (vanilla_gui)
* advancements: ``advancements/window.png`` (252x140, transparent viewport (9,18)-(242,130)), boxes, frames, tabs
* menu chrome: ``menu_background`` / ``menu_list_background`` (+ ``inworld_``), header/footer separators,
  ``popup/background``, ``social_interactions/background``, ``dialog/warning_button*``,
  ``widget/{cross_button,page_forward,page_backward}*``

Tabs (creative, recipe book, advancements) share one generator: the tab is the panel frame of §6 (ink outline,
gold trim, ink.0 line, lit/shaded bevel; light from the top-left) folded around a tab. A selected tab is drawn
over the panel by the client and its last rows overlap the panel frame: there the panel lines turn into the tab
sides so the tab opens into the panel. Unselected tabs are drawn behind the panel: darker fill, dim trim, set back
from the far edge.

All sizes are the vanilla sizes (blitSprite stretches otherwise); nine-slice borders are written with each sprite.
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

from .menu_kit import BODY, BODY_DARK, BODY_LIT, BODY_SHADE, GOLD_DIM, GOLD_LIT, GOLD_MID, METAL
from .menus import bell_emblem
from .vanilla_stations import CHECK18, CROSS18, Sheet, mark, mask, mk, on256, track
from .vanilla_widgets import button, nine, toast_panel

TEX = "assets/minecraft/textures/gui"
SPR = TEX + "/sprites"


# ============================================================================================ tabs
LIT_LINES = ["ink.1", GOLD_LIT, "ink.0", BODY_LIT]
DIM_LINES = ["ink.1", GOLD_DIM, "ink.0", BODY_SHADE]
CORNER = ["ink.1", GOLD_MID, "ink.0", BODY]
UN_LIT = ["ink.1", "gold.1", "ink.3"]
UN_DIM = ["ink.1", "gold.0", "ink.1"]
UN_CORNER = ["ink.1", "gold.0", "ink.2"]


def tab_sprite(pal, w, h, joint, selected, depth=4, inset=2, cut=0, flush=()) -> Image.Image:
    """One tab. ``joint`` = side touching the panel ('bottom' for tabs above it, 'top', 'right', 'left').
    ``depth`` = rows/columns overlapping the panel frame (selected tabs), ``inset`` = how far an unselected tab
    is set back from the far edge, ``cut`` = transparent strip at the joint of an unselected tab (recipe book),
    ``flush`` = sides that continue the panel's outer edge straight (first/last tab of a row)."""
    cv = mk(w, h, pal)
    # local frame: u along the tab (0 = far edge .. L-1 = joint), v across (0 = first side .. S-1)
    if joint in ("bottom", "top"):
        L, S = h, w
    else:
        L, S = w, h

    def to_xy(u, v):
        if joint == "bottom":
            return v, u
        if joint == "top":
            return v, h - 1 - u
        if joint == "right":
            return u, v
        return w - 1 - u, v

    # which physical edge is each local edge (decides lit / dim lines)
    far_lit = joint in ("bottom", "right")            # far edge is the top or the left edge
    side0_lit = True                                   # v = 0 side is the left (or top) edge: lit
    panel_lit = joint in ("bottom", "right")          # panel edge under the joint: top or left -> lit
    flush0 = ("start" in flush)
    flush1 = ("end" in flush)
    f0 = 0 if selected else inset
    j0 = L - (depth if selected else 0)              # first u inside the panel frame (selected)
    u_end = L - (0 if selected else cut)
    lines = (LIT_LINES, DIM_LINES, CORNER) if selected else (UN_LIT, UN_DIM, UN_CORNER)
    nl = len(lines[0])
    fill = BODY if selected else BODY_DARK
    P = LIT_LINES if panel_lit else DIM_LINES

    for u in range(f0, u_end):
        for v in range(S):
            x, y = to_xy(u, v)
            df = u - f0
            d0, d1 = v, S - 1 - v
            side_set = {0: lines[0] if side0_lit else lines[1], 1: lines[1] if side0_lit else lines[0]}
            far_set = lines[0] if far_lit else lines[1]
            # chamfered far corners
            dm = min(d0, d1)
            if (df == 0 and dm <= 1) or (df == 1 and dm == 0):
                continue
            if df == 1 and dm == 1:
                cv.px(x, y, "ink.1")
                continue
            if selected and u >= j0:
                k = u - j0                            # 0 = panel outer line
                col = None
                for d, fl, st in ((d0, flush0, side_set[0]), (d1, flush1, side_set[1])):
                    if d < nl:
                        if fl or d >= k:
                            col = st[d]
                        else:
                            col = P[k]
                        break
                cv.px(x, y, col or fill)
                continue
            r = min(df, d0, d1)
            if r < nl:
                if r == df and (r == d0 or r == d1):
                    side = 0 if r == d0 else 1
                    a, b = far_set[r], side_set[side][r]
                    col = a if a == b else lines[2][r]
                elif r == df:
                    col = far_set[r]
                else:
                    col = side_set[0 if r == d0 else 1][r]
                cv.px(x, y, col)
            else:
                cv.px(x, y, fill)
    return cv.image()


# ============================================================================================ creative
def creative_frame(pal) -> Sheet:
    """195x136 panel. No corner gems: the first/last tab of each row covers the panel corners."""
    p = Sheet(195, 136, pal)
    p.frame()
    return p


def creative_grid(p: Sheet, rows=5):
    p.tray(7, 16, 170, 17 + 18 * rows)
    for r in range(rows):
        for c in range(9):
            p.well(8 + 18 * c, 17 + 18 * r)


def creative_hotbar(p: Sheet):
    p.tray(7, 110, 170, 129)
    for c in range(9):
        p.well(8 + 18 * c, 111)


def creative_items(pal, search=False) -> Image.Image:
    p = creative_frame(pal)
    if search:
        p.label(5, 5, 60)                         # "아이템 검색" at (8, 6)
        # borderless white search EditBox at (82, 6) 80x9: dark bed with a gold lip
        p.recess(80, 4, 169, 15, floor="ink.0")
        p.hline(81, 168, 15, GOLD_DIM)
        p.diamond(174, 9, 2, "gold")
    else:
        p.label(5, 5, 74, rule_to=180)            # tab title at (8, 6)
    creative_grid(p, 5)
    creative_hotbar(p)
    track(p, 174, 17, 187, 128)
    return on256(p.image())


def model_alcove(p: Sheet, x0, y0, x1, y1):
    """Arched niche behind the creative player model (72,5)-(105,49): ink back wall, gold arch hairline with a
    cyan keystone, a cyan resonance ring on the floor."""
    cx = (x0 + x1) / 2
    r = (x1 - x0) / 2

    def inside(x, y, inset=0.0):
        if x < x0 + inset or x > x1 - inset or y > y1 - inset or y < y0 + inset:
            return False
        return y >= y0 + r or math.hypot(x - cx, y - (y0 + r)) <= r - inset + 0.35

    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if not inside(x, y):
                continue
            if not inside(x, y, 1.0):
                lit = (x > cx and y > y0 + r) or y == y1
                p.px(x, y, BODY_LIT if lit else "ink.0")
            elif not inside(x, y, 2.0) and y < y0 + r + 6:
                p.px(x, y, GOLD_MID if x <= cx else GOLD_DIM)
            else:
                p.px(x, y, "ink.0" if y < y1 - 6 else "ink.1")
    # floor ring (ellipse), lit front arc
    c = int(round(cx))
    fy = y1 - 4
    for dx in range(-11, 12):
        t = math.sqrt(max(0.0, 1 - (dx / 11.5) ** 2))
        p.px(c + dx, fy - int(round(2 * t)), "cyan.1")
        p.px(c + dx, fy + int(round(2 * t)), "cyan.3" if abs(dx) < 8 else "cyan.2")
    p.diamond(c, y0 + 1, 2, "gold", "cyan", 0)


def trash_well(p: Sheet, x, y):
    """Destroy-item slot: well with a red (hp) ring and an engraved X on the floor."""
    p.bevel_rect(x - 1, y - 1, x + 18, y + 18, "hp.1", "hp.0", corner="hp.1")
    p.well(x, y)
    for i in range(4, 14):
        p.px(x + i, y + i, "ink.1")
        p.px(x + 17 - i, y + i, "ink.1")


def creative_inventory(pal) -> Image.Image:
    p = creative_frame(pal)
    # armour column pairs (53,5)/(53,32) and (107,5)/(107,32), offhand (34,19)
    for x in (53, 107):
        p.tray(x - 1, 4, x + 18, 50)
        p.well(x, 5)
        p.well(x, 32)
        p.hline(x + 2, x + 15, 27, "ink.1")
        p.hline(x + 2, x + 15, 28, BODY_LIT)
    p.tray(33, 18, 52, 37)
    p.well(34, 19)
    model_alcove(p, 72, 5, 105, 49)
    bell_emblem(p, 157, 27)
    creative_grid_rows = 3
    p.tray(7, 52, 170, 53 + 18 * creative_grid_rows)
    for r in range(creative_grid_rows):
        for c in range(9):
            p.well(8 + 18 * c, 53 + 18 * r)
    creative_hotbar(p)
    trash_well(p, 172, 111)
    return on256(p.image())


def creative_tabs(ctx, pal):
    for row, joint in (("top", "bottom"), ("bottom", "top")):
        for i in range(1, 8):
            flush = ("start",) if i == 1 else (("end",) if i == 7 else ())
            for sel in (False, True):
                img = tab_sprite(pal, 26, 32, joint, sel, depth=4, inset=2, flush=flush)
                state = "selected" if sel else "unselected"
                ctx.put_png(f"{SPR}/container/creative_inventory/tab_{row}_{state}_{i}.png", img)


# ============================================================================================ recipe book
MAGNIFIER = [
    "..####....",
    ".#....#...",
    "#......#..",
    "#......#..",
    "#......#..",
    "#......#..",
    ".#....#...",
    "..####....",
]


def magnifier(p: Sheet, x, y):
    """Search glass: gold rim, cyan lens with a glint, oak handle to the lower right."""
    rim = mask(MAGNIFIER)
    lens = np.zeros_like(rim)
    for j in range(1, 7):
        for i in range(1, 7):
            if math.hypot(i - 3.5, j - 3.5) < 3.0:
                lens[j, i] = True
    lens &= ~rim
    for j in range(rim.shape[0]):
        for i in range(rim.shape[1]):
            if rim[j, i]:
                p.px(x + i, y + j, "gold.4" if (i + j) < 6 else ("gold.3" if (i + j) < 9 else "gold.2"))
            elif lens[j, i]:
                p.px(x + i, y + j, "cyan.4" if j < 3 else ("cyan.3" if j < 5 else "cyan.2"))
    p.px(x + 2, y + 2, "cyan.5")
    p.px(x + 3, y + 2, "cyan.5")
    p.px(x + 2, y + 3, "cyan.5")
    # outline
    pad = np.pad(rim | lens, 1)
    for j in range(-1, 9):
        for i in range(-1, 9):
            inside = 0 <= j < 8 and 0 <= i < 8 and (rim | lens)[j, i]
            if not inside and pad[j:j + 3, i:i + 3].any():
                p.px(x + i, y + j, "ink.1")
    for t in range(4):
        hx, hy = x + 7 + t, y + 7 + t
        p.px(hx, hy, "wood.3" if t < 2 else "wood.2")
        p.px(hx + 1, hy, "wood.1")
        p.px(hx, hy + 1, "ink.1")
        p.px(hx + 1, hy + 1, "ink.1")
        p.px(hx + 2, hy, "ink.1")


def recipe_book(pal) -> Image.Image:
    p = Sheet(147, 166, pal)
    p.frame()
    w, h = p.w, p.h
    magnifier(p, 10, 15)
    p.recess(24, 12, 106, 27, floor="ink.0")         # search field sprite at (25,13) 81x14
    p.recess(109, 11, 136, 28, floor="ink.0")        # filter toggle at (110,12) 26x16
    # recipe grid (11,31) 5x4 x 25 px
    p.trim_recess(9, 30, 137, 132, "old_gold")
    # page band: arrows at (38,137) / (93,137) 12x17, page number centred between them (white)
    p.tray(36, 136, 107, 155)
    p.recess(53, 139, 90, 152, floor="ink.0")
    # right corner gems only: selected tabs cover the left edge
    arm = 13
    for fy in (0, 1):
        for t in range(4, arm):
            x = w - 1 - t
            y = 1 if not fy else h - 2
            p.px(x, y, "ink.1")
            p.px(x, y + (1 if not fy else -1), GOLD_LIT if not fy else GOLD_MID)
            p.px(x, y + (2 if not fy else -2), "ink.1")
            y2 = t if not fy else h - 1 - t
            p.px(w - 2, y2, "ink.1")
            p.px(w - 3, y2, GOLD_MID)
            p.px(w - 4, y2, "ink.1")
        p.diamond(w - 4, 3 if not fy else h - 4, 3, "gold", "cyan", 1)
    c = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    c.paste(p.image(), (1, 1))
    return c


def recipe_tile(pal, kind, many) -> Image.Image:
    """25x25 recipe button. craftable = gold trim on a raised ink tile; uncraftable = red trim, sunk tile.
    ``many`` = a second card behind (several recipes): offset outline on the right and bottom."""
    cv = mk(25, 25, pal)
    s = 22 if many else 24
    if many:
        # back card
        cv.rect(2, 2, 24, 24, "ink.2")
        cv.bevel_rect(2, 2, 24, 24, "ink.1", "ink.1")
        ramp = ("gold.1", "gold.0") if kind == "craftable" else ("hp.0", "hp.0")
        cv.vline(23, 3, 23, ramp[1])
        cv.hline(3, 23, 23, ramp[1])
        cv.a[24, 2] = 0
        cv.a[2, 24] = 0
        cv.a[24, 24] = 0
    if kind == "craftable":
        trim, fill, lit, shade = ("gold.3", "gold.1"), "ink.3", "ink.5", "ink.2"
    else:
        trim, fill, lit, shade = ("hp.1", "hp.0"), "ink.2", "ink.3", "ink.1"
    cv.rect(0, 0, s, s, fill)
    cv.bevel_rect(0, 0, s, s, "ink.1", "ink.1")
    cv.bevel_rect(1, 1, s - 1, s - 1, trim[0], trim[1])
    cv.bevel_rect(2, 2, s - 2, s - 2, lit, shade)
    for x, y in ((0, 0), (s, 0), (0, s), (s, s)):
        cv.a[y, x] = 0
    for x, y in ((1, 1), (s - 1, 1), (1, s - 1), (s - 1, s - 1)):
        cv.px(x, y, "ink.1")
    return cv.image()


def recipe_highlight(pal, front) -> Image.Image:
    cv = mk(25, 25, pal)
    if not front:
        cv.rect(3, 3, 21, 21, "gold.4", 46)
        return cv.image()
    for (x, y, dx, dy) in ((0, 0, 1, 1), (24, 0, -1, 1), (0, 24, 1, -1), (24, 24, -1, -1)):
        for t in range(5):
            cv.px(x + dx * t, y, "gold.4")
            cv.px(x, y + dy * t, "gold.4")
        cv.px(x + dx, y + dy, "gold.5")
    return cv.image()


def overlay_panel(pal) -> Image.Image:
    """Popup behind the alternative recipes (nine-slice 32, border 4)."""
    cv = mk(32, 32, pal)
    cv.rect(0, 0, 31, 31, "ink.2")
    cv.bevel_rect(0, 0, 31, 31, "ink.1", "ink.1")
    cv.bevel_rect(1, 1, 30, 30, GOLD_LIT, GOLD_DIM, corner=GOLD_MID)
    cv.bevel_rect(2, 2, 29, 29, "ink.0", "ink.3")
    for x, y in ((0, 0), (31, 0), (0, 31), (31, 31)):
        cv.a[y, x] = 0
    for x, y in ((1, 1), (30, 1), (1, 30), (30, 30)):
        cv.px(x, y, "ink.1")
    return cv.image()


OVERLAY_STATES = {
    #                trim (lit, dim)        fill     cells
    "normal":       (("gold.3", "gold.1"), "ink.3", "ink.1"),
    "highlighted":  (("gold.5", "gold.2"), "ink.4", "cyan.1"),
    "disabled":     (("hp.1", "hp.0"), "ink.2", "ink.1"),
    "disabled_highlighted": (("hp.2", "hp.1"), "ink.3", "ink.0"),
}


def recipe_overlay(pal, furnace, state) -> Image.Image:
    """24x24 alternative-recipe button. Ingredients are drawn by the client at 0.375 scale at (3 + 7c, 3 + 7r):
    a 3x3 grid of 6x6 engraved cells (crafting) or one centred cell (furnace)."""
    trim, fill, cell = OVERLAY_STATES[state]
    cv = mk(24, 24, pal)
    cv.rect(0, 0, 23, 23, fill)
    cv.bevel_rect(0, 0, 23, 23, "ink.1", "ink.1")
    cv.bevel_rect(1, 1, 22, 22, trim[0], trim[1])
    for x, y in ((0, 0), (23, 0), (0, 23), (23, 23)):
        cv.a[y, x] = 0
    cells = [(1, 1)] if furnace else [(c, r) for r in range(3) for c in range(3)]
    for c, r in cells:
        x0, y0 = 3 + 7 * c, 3 + 7 * r
        cv.rect(x0, y0, x0 + 5, y0 + 5, cell)
        cv.hline(x0, x0 + 5, y0, "ink.0")
        cv.vline(x0, y0, y0 + 5, "ink.0")
        cv.hline(x0, x0 + 6, y0 + 6, BODY_LIT if "disabled" not in state else "ink.3")
        cv.vline(x0 + 6, y0, y0 + 6, BODY_LIT if "disabled" not in state else "ink.3")
    if furnace:
        # flame under the single cell
        for dx, top in ((-2, 19), (-1, 18), (0, 17), (1, 18), (2, 19)):
            for y in range(top, 21):
                cv.px(12 + dx, y, "fire.1" if y > top else "fire.2")
    return cv.image()


FUNNEL = [
    "#########",
    ".#######.",
    "..#####..",
    "...###...",
    "...###...",
    "...###...",
    "....#....",
]


def filter_button(pal, furnace, enabled, hover) -> Image.Image:
    """26x16 "craftable only" toggle: ink button, a filter funnel (cyan = on, iron = off) and the station
    glyph (3x3 grid / flame) on the right."""
    p = mk(26, 16, pal)
    lit, dim, corner = (("gold.5", "gold.2", "gold.3") if hover else ("gold.3", "gold.1", "gold.2"))
    p.rect(0, 0, 25, 15, "ink.4" if hover else "ink.3")
    p.bevel_rect(0, 0, 25, 15, "ink.1", "ink.1")
    p.bevel_rect(1, 1, 24, 14, lit, dim, corner=corner)
    for x, y in ((0, 0), (25, 0), (0, 15), (25, 15)):
        p.a[y, x] = 0
    p.inlay(mask(FUNNEL), 3, 4, "crystal" if enabled else "steel")
    if furnace:
        fl = mask([
            "..#...",
            "..##..",
            ".####.",
            ".####.",
            "######",
            ".####.",
        ])
        p.inlay(fl, 16, 4, "hp" if enabled else "steel")
    else:
        g = np.zeros((7, 7), dtype=bool)
        g[[0, 3, 6], :] = True
        g[:, [0, 3, 6]] = True
        p.inlay(g, 15, 4, "gold" if enabled else "steel")
    return p.image()


PAGE_ARROW = [
    "#.....",
    "##....",
    "###...",
    "####..",
    "#####.",
    "######",
    "#####.",
    "####..",
    "###...",
    "##....",
    "#.....",
]


def page_arrow(pal, w, h, forward, hover, rows=PAGE_ARROW) -> Image.Image:
    """Gold page-turn arrowhead with an ink outline (recipe book 12x17, book/list 23x13)."""
    p = mk(w, h, pal)
    m = mask(rows)
    if not forward:
        m = m[:, ::-1]
    mh, mw = m.shape
    x, y = (w - mw) // 2, (h - mh) // 2
    p.inlay(m, x, y, "gold" if not hover else "crystal")
    return p.image()


def page_widget_arrow(pal, forward, hover) -> Image.Image:
    """23x13 book/list page button: shaft + head."""
    rows = [
        "............#.......",
        "............##......",
        "............###.....",
        "################....",
        "#################...",
        "##################..",
        "#################...",
        "################....",
        "............###.....",
        "............##......",
        "............#.......",
    ]
    return page_arrow(pal, 23, 13, forward, hover, rows)


# ============================================================================================ advancements
def adv_window(pal) -> Image.Image:
    p = Sheet(252, 140, pal)
    p.frame()
    p.label(5, 5, 60, rule_to=236)                   # selected tab title at (8, 6), up to "마인크래프트"
    # viewport (9,18)-(242,130): gold hairline and ink.0 shadow around it, then cut it out
    p.bevel_rect(6, 15, 245, 133, "ink.1", "ink.1")
    p.bevel_rect(7, 16, 244, 132, GOLD_DIM, GOLD_LIT, corner=GOLD_MID)
    p.bevel_rect(8, 17, 243, 131, "ink.0", "ink.0")
    # no corner gems: tabs can sit on any side of the window and cover its corners
    a = p.a
    a[18:131, 9:243] = 0
    return on256(p.image())


def adv_tabs(ctx, pal):
    specs = {
        "above": (28, 32, "bottom", ("left", "middle", "right")),
        "below": (28, 32, "top", ("left", "middle", "right")),
        "left": (32, 28, "right", ("top", "middle", "bottom")),
        "right": (32, 28, "left", ("top", "middle", "bottom")),
    }
    for side, (w, h, joint, places) in specs.items():
        for place in places:
            flush = ("start",) if place in ("left", "top") else (("end",) if place in ("right", "bottom") else ())
            for sel in (False, True):
                img = tab_sprite(pal, w, h, joint, sel, depth=4, inset=4, flush=flush)
                suffix = "_selected" if sel else ""
                ctx.put_png(f"{SPR}/advancements/tab_{side}_{place}{suffix}.png", img)


def frame_shape(kind) -> np.ndarray:
    """26x26 silhouette of an advancement frame: task = chamfered square, goal = rounded octagon,
    challenge = square with four thorn points at the corners."""
    yy, xx = np.mgrid[0:26, 0:26]
    cx = cy = 12.5
    if kind == "task":
        m = (xx >= 1) & (xx <= 24) & (yy >= 1) & (yy <= 24)
        m &= (np.abs(xx - cx) + np.abs(yy - cy)) <= 22.5
    elif kind == "goal":
        m = (np.abs(xx - cx) <= 11.5) & (np.abs(yy - cy) <= 11.5) & (np.abs(xx - cx) + np.abs(yy - cy) <= 17)
    else:
        # eight-point star: square + diamond (points at the edge midpoints)
        sq = (xx >= 3) & (xx <= 22) & (yy >= 3) & (yy <= 22)
        dia = (np.abs(xx - cx) + np.abs(yy - cy)) <= 12.5
        m = sq | dia
    return m


def adv_frame(pal, kind, obtained) -> Image.Image:
    cv = mk(26, 26, pal)
    m = frame_shape(kind)
    if obtained:
        ramp = METAL["gold"]
    else:
        ramp = ["ink.3", "ink.4", "ink.5", "ink.6", "ui.2"]
    pad = np.pad(m, 1)
    edge = m & ~(pad[:-2, 1:-1] & pad[2:, 1:-1] & pad[1:-1, :-2] & pad[1:-1, 2:])
    pad2 = np.pad(m & ~edge, 1)
    ring = (m & ~edge) & ~(pad2[:-2, 1:-1] & pad2[2:, 1:-1] & pad2[1:-1, :-2] & pad2[1:-1, 2:])
    inner = m & ~edge & ~ring
    pad3 = np.pad(inner, 1)
    ring2 = inner & ~(pad3[:-2, 1:-1] & pad3[2:, 1:-1] & pad3[1:-1, :-2] & pad3[1:-1, 2:])
    for j in range(26):
        for i in range(26):
            if not m[j, i]:
                continue
            lit = (i + j) < 25
            if edge[j, i]:
                cv.px(i, j, "ink.1")
            elif ring[j, i]:
                cv.px(i, j, ramp[3] if lit else ramp[1])
            elif ring2[j, i]:
                cv.px(i, j, ramp[1] if lit else ramp[2])
            else:
                cv.px(i, j, "ink.2" if obtained else "ink.1")
    if kind == "challenge":
        # gems on the four star points (cyan when obtained)
        for x, y in ((12, 1), (13, 1), (1, 12), (1, 13), (24, 12), (24, 13), (12, 24), (13, 24)):
            lit = (x + y) < 25
            cv.px(x, y, ("cyan.4" if lit else "cyan.2") if obtained else (ramp[3] if lit else ramp[1]))
    if kind == "goal" and obtained:
        for x, y in ((12, 1), (13, 1), (12, 24), (13, 24), (1, 12), (1, 13), (24, 12), (24, 13)):
            cv.px(x, y, "gold.4" if (x + y) < 25 else "gold.2")
    return cv.image()


def adv_box(pal, kind) -> Image.Image:
    """200x26 nine-slice (border 10) hover bar / description box. obtained = gold trim on a dark-gold fill,
    unobtained = iron trim on ink, title_box (description) = ink with dim gold trim."""
    cv = mk(200, 26, pal)
    if kind == "obtained":
        trim, fill, lit, shade = ("gold.4", "gold.2"), "gold.0", "gold.1", "ink.1"
    elif kind == "unobtained":
        trim, fill, lit, shade = ("ink.6", "ink.4"), "ink.3", "ink.4", "ink.2"
    else:
        trim, fill, lit, shade = ("gold.2", "gold.0"), "ink.1", "ink.2", "ink.0"
    cv.rect(0, 0, 199, 25, fill)
    cv.bevel_rect(0, 0, 199, 25, "ink.1", "ink.1")
    cv.bevel_rect(1, 1, 198, 24, trim[0], trim[1])
    cv.bevel_rect(2, 2, 197, 23, lit, shade)
    for x, y in ((0, 0), (199, 0), (0, 25), (199, 25)):
        cv.a[y, x] = 0
    for x, y in ((1, 1), (198, 1), (1, 24), (198, 24)):
        cv.px(x, y, "ink.1")
    return cv.image()


# ============================================================================================ menu chrome
def lattice_tile(pal, base, alpha, line, stud="gold.1") -> Image.Image:
    """32x32 menu background (blitted at 1 texel per GUI pixel): a warm ink veil with a quiet diamond lattice.
    Lattice and veil share one alpha and the lattice is only one ramp step lighter, so over a bright sky or
    panorama it reads as an engraved texture in the veil, not as a wire fence laid over the world
    (an opaque-ish darker line on a thin veil did exactly that in game). Gold studs on the crossings."""
    cv = mk(32, 32, pal)
    for y in range(32):
        for x in range(32):
            on = (x + y) % 32 == 0 or (x - y) % 32 == 0
            cv.px(x, y, line if on else base, alpha)
    for x, y in ((0, 0), (16, 16)):
        cv.px(x, y, stud, alpha)
    return cv.image()


def plain_tile(pal, ref, alpha) -> Image.Image:
    cv = mk(32, 32, pal)
    cv.rect(0, 0, 31, 31, ref, alpha)
    return cv.image()


def separator(pal, header) -> Image.Image:
    """32x2 list separator: ink line + dim gold line (gold faces the list), a brighter gold stud every 32 px."""
    cv = mk(32, 2, pal)
    dark, gold = (0, 1) if header else (1, 0)
    cv.hline(0, 31, dark, "ink.0", 220)
    cv.hline(0, 31, gold, "gold.1", 230)
    cv.hline(15, 16, gold, "gold.3", 255)
    return cv.image()


def popup_panel(pal, w=236, h=34) -> Image.Image:
    cv = mk(w, h, pal)
    cv.rect(0, 0, w - 1, h - 1, "ink.2")
    cv.bevel_rect(0, 0, w - 1, h - 1, "ink.1", "ink.1")
    cv.bevel_rect(1, 1, w - 2, h - 2, GOLD_LIT, GOLD_DIM, corner=GOLD_MID)
    cv.bevel_rect(2, 2, w - 3, h - 3, "ink.0", "ink.3")
    for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        cv.a[y, x] = 0
    for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
        cv.px(x, y, "ink.1")
    # gold rivets in the four corners (inside the 6 px nine-slice border)
    for x, y in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)):
        cv.px(x, y, "gold.3")
    return cv.image()


WARNING = [
    ".....#.....",
    "....###....",
    "....#.#....",
    "...##.##...",
    "...##.##...",
    "..###.###..",
    "..#######..",
    ".####.####.",
    "###########",
]


def warning_button(pal, state) -> Image.Image:
    p = button(pal, state, 20, 20)
    m = mask(WARNING)
    p.inlay(m, 4, 5, "gold" if state != "disabled" else "steel")
    return p.image()


def cross_button(pal, hover) -> Image.Image:
    p = button(pal, "hover" if hover else "normal", 14, 14)
    x = np.zeros((6, 6), dtype=bool)
    for i in range(6):
        x[i, i] = x[i, 5 - i] = True
    p.inlay(x, 4, 4, "hp" if hover else "steel")
    return p.image()


# ============================================================================================ pause menu icons
# Hand-placed icons for the pause screen's icon buttons (drawn centred on the kit's ink button). The vanilla
# icons are flat white figures that look pasted onto the brass-and-ink kit; these are parchment figures and a
# gold heart / red-shell beetle / parchment speech scroll with the ink outline and top-left light of §3–4.
ICON_KEYS = {
    "o": "ink.1",
    "5": "parch.5", "4": "parch.4", "3": "parch.3", "2": "parch.2", "1": "parch.1",
    "G": "gold.5", "g": "gold.4", "h": "gold.3", "d": "gold.2",
    "R": "hp.3", "r": "hp.2", "q": "hp.1", "Q": "hp.0",
    "s": "steel.2", "S": "steel.1", "k": "ink.4",
    "C": "cyan.3", "c": "cyan.5",
}

FRIENDS = [            # 16x16: a friend (the gold heart is stamped over the shoulder, see FRIEND_HEART)
    "................",
    "...oooo.........",
    "..o5544o........",
    ".o554443o.......",
    ".o544443o.......",
    ".o444433o.......",
    "..o4333o........",
    "..ooooooo.......",
    ".o5544443o......",
    "o554444433o.....",
    "o544444333o.....",
    "o444443332o.....",
    "o444433322o.....",
    "ooooooooooo.....",
    "................",
    "................",
]
FRIEND_HEART = [       # stamped at (7, 7): outlined heart with 3 px lobes (2 px lobes read as a "V" at 1x)
    ".ooo.ooo.",
    "oGggoggho",
    "oGgggggho",
    "oggggghdo",
    ".ogggdho.",
    "..oghdo..",
    "...odo...",
    "....o....",
]

OTHERS = [             # 16x16: three people, the front one lit, the two behind in shade
    "................",
    "......oooo......",
    ".ooo.o5544o.ooo.",
    "o332o554443o332o",
    "o322o544443o322o",
    "o221o444433o221o",
    ".ooo.o4333o.ooo.",
    "o33oooooooooo33o",
    "o3o5544444433o3o",
    "o2o5444444433o2o",
    "o2o4444444332o2o",
    "o1o4444443322o1o",
    "oooooooooooooooo",
    "................",
    "................",
    "................",
]

BUG = [                # 13x13: red-shell beetle (bug report)
    "..S.......S..",
    "...S.....S...",
    "....ooooo....",
    "...okkkkko...",
    "SS.ooooooo.SS",
    "..oRRrorrqo..",
    "SoRRrrorrqqoS",
    ".orrrrorqqQo.",
    "SorrrrorqqQoS",
    ".oqrrrorqQQo.",
    "S.oqqqoqQQo.S",
    "...ooooooo...",
    "..S.......S..",
]

FEEDBACK = [           # 20x20: parchment speech scroll (feedback)
    "....................",
    "....................",
    "....................",
    "...oooooooooooooo...",
    "..o55555555555544o..",
    "..o54444444444443o..",
    "..o54oooooooooo43o..",
    "..o44444444444433o..",
    "..o44ooooooooo433o..",
    "..o44444444444333o..",
    "..o44oooooo444332o..",
    "..o43333333333322o..",
    "...oo3ooooooooooo...",
    "....o3o.............",
    "....o2o.............",
    ".....oo.............",
    "....................",
    "....................",
    "....................",
    "....................",
]


def icon(pal, rows, *overlays) -> Image.Image:
    w = max(len(r) for r in rows)
    assert all(len(r) == w for r in rows), "ragged icon rows"
    cv = mk(w, len(rows), pal)
    cv.stamp(rows, 0, 0, ICON_KEYS)
    for o_rows, ox, oy in overlays:
        cv.stamp(o_rows, ox, oy, ICON_KEYS)
    return cv.image()


# ============================================================================================ friends / social (26.4)
# The 26.4 social-interactions and friends screens (pause menu icon buttons) draw friends/* sprites, not
# social_interactions/background: the window, the list fill, the list separator, the page tabs and the toast.
def friends_window(pal, w=236, h=34, border=8, body="ink.1") -> Image.Image:
    """Window frame (nine-slice border 8): ink outline, gold trim, ink band with corner rivets, then a recessed
    inner edge (shadow top/left, lit lip bottom/right) around the content area."""
    cv = mk(w, h, pal)
    cv.rect(0, 0, w - 1, h - 1, "ink.2")
    cv.bevel_rect(0, 0, w - 1, h - 1, "ink.1", "ink.1")
    cv.bevel_rect(1, 1, w - 2, h - 2, GOLD_LIT, GOLD_DIM, corner=GOLD_MID)
    cv.bevel_rect(2, 2, w - 3, h - 3, "ink.3", "ink.1")
    e = border - 2
    cv.bevel_rect(e, e, w - 1 - e, h - 1 - e, "ink.0", "ink.3")
    cv.rect(e + 1, e + 1, w - 2 - e, h - 2 - e, body)
    for x, y in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        cv.a[y, x] = 0
    for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
        cv.px(x, y, "ink.1")
    r = (border - 2) // 2 + 1
    for x, y in ((r, r), (w - 1 - r, r), (r, h - 1 - r), (w - 1 - r, h - 1 - r)):
        cv.px(x, y, "gold.3")
        cv.px(x + 1, y + 1, "gold.1")
    return cv.image()


def friends_tab(pal, state) -> Image.Image:
    """200x20 page tab. normal / highlighted keep a 3 px border; selected / focused are 1 px border sprites."""
    cv = mk(200, 20, pal)
    if state in ("normal", "highlighted"):
        fill, lit, dim = ("ink.2", "gold.1", "gold.0") if state == "normal" else ("ink.3", GOLD_LIT, GOLD_DIM)
        cv.rect(0, 0, 199, 19, fill)
        cv.bevel_rect(0, 0, 199, 19, "ink.1", "ink.1")
        cv.bevel_rect(1, 1, 198, 18, lit, dim)
        cv.bevel_rect(2, 2, 197, 17, "ink.4" if state == "highlighted" else "ink.3", "ink.1")
    else:
        edge = "gold.4" if state == "selected" else "gold.5"
        cv.rect(0, 0, 199, 19, "ink.1" if state == "selected" else "ink.3")
        cv.bevel_rect(0, 0, 199, 19, edge, "gold.2" if state == "selected" else "gold.3")
    return cv.image()


def flat_tile(pal, ref) -> Image.Image:
    cv = mk(16, 16, pal)
    cv.rect(0, 0, 15, 15, ref)
    return cv.image()


PROFILE = [            # 16x16 parchment bust (friend list entries, search field)
    "................",
    "......oooo......",
    ".....o5544o.....",
    "....o554443o....",
    "....o544443o....",
    "....o444433o....",
    ".....o4333o.....",
    "....oooooooo....",
    "...o55444443o...",
    "..o5544444433o..",
    "..o5444444332o..",
    "..o4444443322o..",
    "..oooooooooooo..",
    "................",
    "................",
    "................",
]
PRESENCE_DOT = [".oo.", "ocCo", "oCCo", ".oo."]   # resonance-cyan "online" gem, stamped at (11, 10)

LETTER = [             # 15x15 sealed letter with a red wax seal (send friend request)
    "...............",
    "...............",
    "ooooooooooooooo",
    "o5o444444444o3o",
    "o45o4444444o33o",
    "o445o44444o333o",
    "o4445o444o3333o",
    "o44445oRo33332o",
    "o4444oRrqo3322o",
    "o44444oqo33322o",
    "o4444433333222o",
    "o3333333332222o",
    "ooooooooooooooo",
    "...............",
    "...............",
]


def cancel_icon(pal) -> Image.Image:
    """16x16 red ring with a bar (withdraw a friend request): hp-ramp metal with top-left light."""
    cv = mk(16, 16, pal)
    yy, xx = np.mgrid[0:16, 0:16]
    d = np.hypot(xx - 7.5, yy - 7.5)
    ring = (d <= 6.3) & (d >= 4.3)
    bar = (np.abs((xx - 7.5) - (yy - 7.5)) <= 1.0) & (d < 5.0)
    m = ring | bar
    pad = np.pad(m, 1)
    near = pad[:-2, 1:-1] | pad[2:, 1:-1] | pad[1:-1, :-2] | pad[1:-1, 2:]
    for y, x in zip(*np.nonzero(near & ~m)):
        cv.px(x, y, "ink.1")
    from .draw import bevel_tones
    tone = bevel_tones(m)
    ramp = ("hp.0", "hp.1", "hp.2", "hp.3")
    for y, x in zip(*np.nonzero(m)):
        cv.px(x, y, ramp[tone[y, x]])
    return cv.image()


# ============================================================================================ generate
def generate(ctx):
    pal = ctx.palette
    put = ctx.put_png

    # creative inventory
    put(f"{TEX}/container/creative_inventory/tab_items.png", creative_items(pal))
    put(f"{TEX}/container/creative_inventory/tab_item_search.png", creative_items(pal, search=True))
    put(f"{TEX}/container/creative_inventory/tab_inventory.png", creative_inventory(pal))
    creative_tabs(ctx, pal)

    # recipe book
    put(f"{TEX}/recipe_book.png", recipe_book(pal))
    rb = f"{SPR}/recipe_book"
    put(f"{rb}/tab.png", tab_sprite(pal, 35, 27, "right", False, inset=0, cut=5))
    put(f"{rb}/tab_selected.png", tab_sprite(pal, 35, 27, "right", True, depth=3))
    for kind in ("craftable", "uncraftable"):
        put(f"{rb}/slot_{kind}.png", recipe_tile(pal, kind, False))
        put(f"{rb}/slot_many_{kind}.png", recipe_tile(pal, kind, True))
    put(f"{rb}/slot_highlight_back.png", recipe_highlight(pal, False))
    put(f"{rb}/slot_highlight_front.png", recipe_highlight(pal, True))
    put(f"{rb}/overlay_recipe.png", overlay_panel(pal), nine(32, 32, 4))
    for st in OVERLAY_STATES:
        suf = "" if st == "normal" else "_" + st
        put(f"{rb}/crafting_overlay{suf}.png", recipe_overlay(pal, False, st))
        put(f"{rb}/furnace_overlay{suf}.png", recipe_overlay(pal, True, st))
    for furnace in (False, True):
        pre = "furnace_filter" if furnace else "filter"
        for en in (True, False):
            for hv in (False, True):
                name = f"{pre}_{'enabled' if en else 'disabled'}{'_highlighted' if hv else ''}"
                put(f"{rb}/{name}.png", filter_button(pal, furnace, en, hv))
    for fw in (True, False):
        for hv in (False, True):
            name = f"page_{'forward' if fw else 'backward'}{'_highlighted' if hv else ''}"
            put(f"{rb}/{name}.png", page_arrow(pal, 12, 17, fw, hv))
            put(f"{SPR}/widget/{name}.png", page_widget_arrow(pal, fw, hv))

    # advancements
    put(f"{TEX}/advancements/window.png", adv_window(pal))
    adv_tabs(ctx, pal)
    for kind in ("task", "goal", "challenge"):
        for ob in (True, False):
            put(f"{SPR}/advancements/{kind}_frame_{'obtained' if ob else 'unobtained'}.png",
                adv_frame(pal, kind, ob))
    for kind in ("obtained", "unobtained"):
        put(f"{SPR}/advancements/box_{kind}.png", adv_box(pal, kind), nine(200, 26, 10))
    put(f"{SPR}/advancements/title_box.png", adv_box(pal, "title"), nine(200, 26, 10))

    # menu chrome
    # veil strength: white widget/screen titles (#FFFFFF, shadowed) must stay legible over a noon sky
    put(f"{TEX}/menu_background.png", lattice_tile(pal, "ink.0", 205, "ink.2"))
    put(f"{TEX}/inworld_menu_background.png", lattice_tile(pal, "ink.0", 175, "ink.1", stud="gold.0"))
    put(f"{TEX}/menu_list_background.png", plain_tile(pal, "ink.1", 170))
    put(f"{TEX}/inworld_menu_list_background.png", plain_tile(pal, "ink.1", 150))
    for pre in ("", "inworld_"):
        put(f"{TEX}/{pre}header_separator.png", separator(pal, True))
        put(f"{TEX}/{pre}footer_separator.png", separator(pal, False))
    put(f"{SPR}/popup/background.png", popup_panel(pal), nine(236, 34, 6))
    put(f"{SPR}/social_interactions/background.png", popup_panel(pal), nine(236, 34, 6))
    for st, suf in (("normal", ""), ("hover", "_highlighted"), ("disabled", "_disabled")):
        put(f"{SPR}/dialog/warning_button{suf}.png", warning_button(pal, st))
    put(f"{SPR}/widget/cross_button.png", cross_button(pal, False))
    put(f"{SPR}/widget/cross_button_highlighted.png", cross_button(pal, True))
    put(f"{SPR}/friends/friends.png", icon(pal, FRIENDS, (FRIEND_HEART, 7, 7)))
    put(f"{SPR}/friends/background.png", friends_window(pal), nine(236, 34, 8))
    put(f"{SPR}/friends/background_dark.png", friends_window(pal, border=6, body="ink.0"), nine(236, 34, 6))
    put(f"{SPR}/friends/background_light.png", flat_tile(pal, "ink.2"))
    put(f"{SPR}/friends/list_separator_top.png", separator(pal, True))
    for st, suf, b in (("normal", "", 3), ("highlighted", "_highlighted", 3), ("selected", "_selected", 1),
                       ("focused", "_focused", 1)):
        put(f"{SPR}/friends/tab{suf}.png", friends_tab(pal, st), nine(200, 20, b))
    put(f"{SPR}/friends/toast_background.png", toast_panel(pal, 160, 32).image(), nine(160, 32, 4))
    put(f"{SPR}/friends/profile.png", icon(pal, PROFILE))
    put(f"{SPR}/friends/profile_highlighted.png", icon(pal, [r.replace("o", "h") for r in PROFILE]))
    put(f"{SPR}/friends/sort_presence.png", icon(pal, PROFILE, (PRESENCE_DOT, 11, 10)))
    put(f"{SPR}/friends/send_request.png", icon(pal, LETTER))
    put(f"{SPR}/friends/cancel.png", cancel_icon(pal))
    put(f"{SPR}/friends/accept.png", mark(pal, CHECK18, ["xp.0", "xp.1", "xp.2", "xp.3"]))
    put(f"{SPR}/friends/accept_highlighted.png", mark(pal, CHECK18, ["xp.1", "xp.2", "xp.3", "parch.5"]))
    put(f"{SPR}/friends/reject.png", mark(pal, CROSS18, ["hp.0", "hp.1", "hp.2", "hp.3"]))
    put(f"{SPR}/friends/reject_highlighted.png", mark(pal, CROSS18, ["hp.1", "hp.2", "hp.3", "parch.5"]))
    put(f"{SPR}/pause_menu/other_players.png", icon(pal, OTHERS))
    put(f"{SPR}/pause_menu/bug.png", icon(pal, BUG))
    put(f"{SPR}/pause_menu/feedback.png", icon(pal, FEEDBACK))
