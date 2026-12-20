"""HUD dialogue box art (docs/modules/hud_dialogue.md §4, §5.2, §16): the NPC dialogue drawn on the action-bar line
over the live game view, font ``resona:hud_dialogue``.

    python3 tools/pack/gen/hud_dialogue.py --write-decl   rewrite resourcepack/glyphs/hud_dialogue.yml
    python3 tools/pack/gen/hud_dialogue.py --preview      resourcepack/build/previews/hud_dialogue.png (+ hud_dialogue/*)

Coordinates (§3): x = GUI px from the screen centre, ``b`` = distance of a row from the screen bottom (row y = H - b).
A bitmap glyph whose top row is at H - b has ascent ``b - 65``. Every piece keeps its right-most column opaque (the
advance is the last opaque column + 1, ``rpack/fonts.py``): the plugin trusts ``glyphs.json`` widths only.

Pieces and where they sit (box-local row r of the main box = 112 - b, column c = x + 158):

* ``box.l`` / ``box.r``    316x74 box (x -158..157, b 112..39) split in two 158 px halves (atlas pages are 256 px).
  Layered ink frame: ink outline, engraved gold line (lit top/left), dark rim, inner bevel; translucent ink floor;
  header rule at row 6 (the name tab sits on it), hint rail below rows 52/53 on a darker footer floor; corner
  filigree with cyan studs. Both rules run under the portrait frame so the layout without a portrait (§4.2) reads
  the same; the hint rule stops short of the "next" arrow (x 140) with a lozenge terminal.
* ``portrait_frame``       56x56 gold double frame, the 48x48 portrait (``screen.portrait.<id>@dlg``) at +4,+4.
* ``tab.left/mid_<n>/right`` name tab (16 rows, b 120..105): opaque ink plate with a gold rim, square left end, pointed
  right end. Mid runs are uniform columns so any width is a sum of runs.
* ``next_0/next_1``        9x7 gold "more" arrow (two ascents, the box bobs it), ``end`` 9x7 lozenge "last page".
* ``key.*``                key chips (height 11) for the hint line: keycaps with a 3x5 label, mouse chips.
* ``choices.*``            choice box (158 wide, x 0..157): caps 158x5, rows 158x14 in three states. Rows carry the
                           empty number chip (number text centred on x 11), the selection bar with its cyan underline
                           and chevron, the lock of a locked choice.
* ``card.*``               9x9 quest card markers (kind, objective, reward) in front of body lines 1-3.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image

if __package__ in (None, ""):
    _HERE = Path(__file__).resolve().parent
    sys.path.insert(0, str(_HERE.parent))
    __package__ = "gen"

from .draw import bevel_tones  # noqa: E402
from .screens import corner_filigree, erode, mk, paint_rings, plate_mask  # noqa: E402

FONT = "hud_dialogue"
PREFIX = "hud.dialogue."
GEN = "hud_dialogue/"          # generator image ids (gen: hud_dialogue/<piece>)

FLOOR = "ink.2"                # box floor (translucent)
FLOOR_A = 232                  # about 91 %: the world shows through a little, text stays readable on snow and sky
FOOT = "ink.1"                 # footer floor under the hint rail (darker: DIM text keeps 3.5:1)

BOX_W, BOX_H, HALF = 316, 74, 158
CH_W = 158                     # choice box width (x 0..157)
ROW_H = 14


def asc(b_top: int) -> int:
    """Ascent of a glyph whose top row is at H - b on the action-bar line (§3)."""
    return b_top - 65


# ============================================================================================ shared bits
FRAME = (
    ("ink.1", "ink.1", "ink.1"),          # outline
    ("gold.3", "gold.1", "gold.2"),       # engraved gold line, lit top/left
    ("ink.0", "ink.0", "ink.0"),          # dark rim
    ("ink.3", "ink.1", "ink.2"),          # inner bevel of the floor (lit top/left)
)


def floor_fill(p, mask, ref=FLOOR, alpha=FLOOR_A):
    ys, xs = np.nonzero(mask)
    for y, x in zip(ys, xs):
        p.px(x, y, ref, alpha)


def framed(w, h, cut=2):
    """Canvas with the layered ink frame around a translucent floor; returns (painter, floor mask)."""
    p = mk(w, h, p_pal())
    m = plate_mask(w, h, cut)
    lv = paint_rings(p, m, FRAME)
    floor_fill(p, lv[len(FRAME)])
    return p, lv[len(FRAME)]


_PAL = None


def p_pal():
    return _PAL


def groove(p, x0, x1, y, dark="ink.1", lit="ink.3"):
    """Engraved rule: shadow line with a lit lip below."""
    p.hline(x0, x1, y, dark)
    p.hline(x0, x1, y + 1, lit)


def lozenge(p, cx, cy, gem=None):
    """Small gold lozenge (radius 1) with an ink outline: rule terminals."""
    p.diamond(cx, cy, 1, "gold", gem, 0)


# 3x5 pixel font for key labels (parch.5 on the keycap face)
GLYPH5 = {
    "F": ["###", "#..", "##.", "#..", "#.."],
    "S": [".##", "#..", ".#.", "..#", "##."],
    "H": ["#.#", "#.#", "###", "#.#", "#.#"],
    "I": ["###", ".#.", ".#.", ".#.", "###"],
    "T": ["###", ".#.", ".#.", ".#.", ".#."],
    "1": [".#.", "##.", ".#.", ".#.", "###"],
    "4": ["#.#", "#.#", "###", "..#", "..#"],
    "-": ["..", "..", "##", "..", ".."],
}


def label5(p, x, y, text, ink, shade=None):
    """Draws a 3x5 label; ``shade`` = 1 px drop shade below each stroke (engraved look on light faces)."""
    for ch in text:
        g = GLYPH5[ch]
        for j, r in enumerate(g):
            for i, c in enumerate(r):
                if c == "#":
                    if shade and (j + 1 >= len(g) or g[j + 1][i] != "#"):
                        p.px(x + i, y + j + 1, shade)
                    p.px(x + i, y + j, ink)
        x += len(g[0]) + 1
    return x


def label5_width(text):
    return sum(len(GLYPH5[c][0]) for c in text) + len(text) - 1


# ============================================================================================ main box
def box():
    """The 316x74 box (box-local rows: r = 112 - b)."""
    w, h = BOX_W, BOX_H
    p, inner = framed(w, h)
    # footer floor: rows 54 .. inner bottom (the hint chips sit at rows 57..67)
    ys, xs = np.nonzero(inner)
    for y, x in zip(ys, xs):
        if y >= 54:
            p.px(x, y, FOOT, FLOOR_A)
    # header rule (row 6/7): the name tab sits on it, the portrait frame hangs from it
    groove(p, 8, w - 9, 6, "ink.1", "ink.3")
    # hint rail (rows 52/53): engraved rule ending in lozenges; stops before the "next" arrow at x 140 (col 298)
    groove(p, 9, 291, 52, "ink.1", "ink.3")
    lozenge(p, 7, 52)
    lozenge(p, 293, 52)
    # corner filigree (frame band rows/cols 0..3) with cyan studs
    for x, y, fx, fy in ((0, 0, 0, 0), (w - 1, 0, 1, 0), (0, h - 1, 0, 1), (w - 1, h - 1, 1, 1)):
        corner_filigree(p, x, y, fx, fy, arm=14, gem="cyan")
    return p.image()


def portrait_frame():
    """56x56 gold double frame; the 48x48 portrait covers (4..51, 4..51)."""
    p = mk(56, 56, p_pal())
    p.bevel_rect(0, 0, 55, 55, "ink.1", "ink.1")
    p.bevel_rect(1, 1, 54, 54, "gold.4", "gold.1", corner="gold.2")
    p.bevel_rect(2, 2, 53, 53, "gold.2", "gold.0", corner="gold.1")
    p.bevel_rect(3, 3, 52, 52, "ink.0", "ink.0")
    p.rect(4, 4, 51, 51, "ink.1")
    # corner jewels: a 2x2 cyan gem at each inner corner of the band, the gold around it lit like the frame
    for x0, y0 in ((2, 2), (52, 2), (2, 52), (52, 52)):
        p.px(x0, y0, "cyan.5" if (x0, y0) == (2, 2) else "cyan.4")
        p.px(x0 + 1, y0, "cyan.4" if x0 == 2 else "cyan.3")
        p.px(x0, y0 + 1, "cyan.3" if y0 == 2 else "cyan.2")
        p.px(x0 + 1, y0 + 1, "cyan.2" if (x0, y0) != (52, 52) else "cyan.1")
        for dx, dy in ((-1, -1), (2, -1), (-1, 2), (2, 2)):
            p.px(x0 + dx, y0 + dy, "gold.5" if (dx < 0 and dy < 0) else "gold.3")
    return p.image()


# ============================================================================================ name tab
TAB_H = 16
TAB_L, TAB_R = 8, 14


def _tab_canvas(mid=40):
    w = TAB_L + mid + TAB_R
    p = mk(w, TAB_H, p_pal())
    m = np.zeros((TAB_H, w), dtype=bool)
    for j in range(TAB_H):
        cut = int(abs(j - 7.5))                    # 0..7: pointed right end (rows 7, 8 reach the last column)
        m[j, 0:w - cut] = True
    m[0, 0] = m[0, 1] = m[1, 0] = False            # chamfered left corners
    m[TAB_H - 1, 0] = m[TAB_H - 1, 1] = m[TAB_H - 2, 0] = False
    paint_rings(p, m, (("ink.1", "ink.1", "ink.1"), ("gold.4", "gold.2", "gold.3"),
                       ("ink.0", "ink.0", "ink.0"), ("ink.1", "ink.1", "ink.1")))
    # gem set into the point
    px = w - TAB_R + 5
    p.diamond(px, 7, 1, "gold", "cyan", 0)
    p.px(px, 8, "gold.2")
    return p.image(), w


def tab_pieces():
    img, w = _tab_canvas()
    left = img.crop((0, 0, TAB_L, TAB_H))
    col = img.crop((TAB_L + 12, 0, TAB_L + 13, TAB_H))
    right = img.crop((w - TAB_R, 0, w, TAB_H))
    mids = {}
    for n in (1, 2, 4, 8, 16, 32, 64, 128):
        mids[n] = col.resize((n, TAB_H), Image.NEAREST)
    return left, mids, right


# ============================================================================================ small markers
def next_arrow():
    """9x7 gold arrow: two flat rows then the point (light top-left)."""
    p = mk(9, 7, p_pal())
    rows = ["ooooooooo",
            "o5444443o",
            "o4333321o",
            ".o33221o.",
            "..o321o..",
            "...o1o...",
            "....o...."]
    keys = {"o": "ink.1", "5": "gold.5", "4": "gold.4", "3": "gold.3", "2": "gold.2", "1": "gold.1"}
    p.stamp(rows, 0, 0, keys)
    return p.image()


def end_mark():
    """9x7 gold lozenge with a cyan gem: "last page" (no more text, no choices)."""
    p = mk(9, 7, p_pal())
    rows = ["...oGo...",
            "..oGgdo..",
            ".oGgcddo.",
            "oGgcCkdDo",
            ".odgkdDo.",
            "..odDDo..",
            "...oDo..."]
    keys = {"o": "ink.1", "G": "gold.4", "g": "gold.3", "d": "gold.2", "D": "gold.1",
            "c": "cyan.4", "C": "cyan.5", "k": "cyan.2"}
    p.stamp(rows, 0, 0, keys)
    return p.image()


# ============================================================================================ key chips
KEY_H = 11


def keycap(label, w):
    """Raised keycap: ink outline, gold rim (lit top/left), ink face with a lit top line, label in 3x5."""
    p = mk(w, KEY_H, p_pal())
    m = plate_mask(w, KEY_H, 1)
    lv = paint_rings(p, m, (("ink.1", "ink.1", "ink.1"), ("gold.3", "gold.1", "gold.2"), ("ink.4", "ink.3", "ink.3")))
    face = lv[3]
    ys, xs = np.nonzero(face)
    for y, x in zip(ys, xs):
        p.px(x, y, "ink.3")
    # face highlight on its first row
    for x in range(3, w - 3):
        if face[2, x]:
            p.px(x, 2, "ink.4")
    tw = label5_width(label)
    x0 = 2 + (w - 4 - tw) // 2 + ((w - 4 - tw) % 2)
    label5(p, x0, 3, label, "parch.5", shade="ink.1")
    return p.image()


def mouse_chip(kind):
    """9x11 mouse icon (light body, ink outline, light from the top-left). ``lmb`` / ``rmb`` light that button in gold,
    ``wheel`` lights the wheel in cyan."""
    rows = ["..ooooo..",
            ".oLLoRRo.",
            "oLLLwRRRo",
            "oLLLwRRRo",
            "oLLLwRRRo",
            "ossssssso",
            "oPpppppbo",
            "oPpppppbo",
            "oppppppbo",
            ".obbbbbo.",
            "..ooooo.."]
    keys = {"o": "ink.1", "s": "parch.2", "P": "parch.5", "p": "parch.4", "b": "parch.3"}
    lit = {"L": ("gold.4", "gold.3"), "R": ("gold.4", "gold.3")}
    p = mk(9, KEY_H, p_pal())
    for j, r in enumerate(rows):
        for i, ch in enumerate(r):
            if ch in keys:
                p.px(i, j, keys[ch])
            elif ch in "LR":
                on = (ch == "L" and kind == "lmb") or (ch == "R" and kind == "rmb")
                top = j == 1 or (j == 2 and i in (1, 7))
                if on:
                    p.px(i, j, "gold.5" if top else ("gold.4" if j < 4 else "gold.3"))
                else:
                    p.px(i, j, "parch.5" if top else ("parch.4" if i < 4 else "parch.3"))
            elif ch == "w":
                if kind == "wheel":
                    p.px(i, j, "cyan.5" if j == 2 else ("cyan.4" if j == 3 else "cyan.3"))
                else:
                    p.px(i, j, "parch.2")
    if kind == "wheel":
        p.px(4, 1, "cyan.2")      # wheel shows through the button seam
        p.px(4, 5, "cyan.2")
    return p.image()


KEYS = {   # name -> (image builder, width)  (§16)
    "f": (lambda: keycap("F", 11), 11),
    "shift": (lambda: keycap("SHIFT", 26), 26),
    "1_4": (lambda: keycap("1-4", 18), 18),
    "wheel": (lambda: mouse_chip("wheel"), 9),
    "lmb": (lambda: mouse_chip("lmb"), 9),
    "rmb": (lambda: mouse_chip("rmb"), 9),
}


# ============================================================================================ choice box
CHIP_X0, CHIP_X1 = 6, 16       # number chip columns (centre x 11)
BAR_X0, BAR_X1 = 6, 153        # selection bar: the lit number chip is its left end


def _sides(p, h):
    """Left/right walls of the choice box (the same four rings as the caps)."""
    for y in range(h):
        for i, (lit, dim, _mid) in enumerate(FRAME):
            p.px(i, y, lit)
            p.px(CH_W - 1 - i, y, dim)


def choice_row(state):
    """One choice row (158x14): ``n`` normal, ``s`` selected, ``d`` locked. Text: number centred on x 11, label from
    x 20 (rows 2..10); row 13 is the rule between rows."""
    p = mk(CH_W, ROW_H, p_pal())
    _sides(p, ROW_H)
    for y in range(ROW_H):
        for x in range(4, CH_W - 4):
            p.px(x, y, FLOOR, FLOOR_A)
    # rule between rows (under the label column)
    for x in range(20, CH_W - 7):
        p.px(x, ROW_H - 1, "ink.1", 220)
    if state == "s":
        bw, bh = BAR_X1 - BAR_X0 + 1, 13
        m = plate_mask(bw, bh, 1)
        lv = [m, erode(m)]
        lv.append(erode(lv[1]))
        for j in range(bh):
            for i in range(bw):
                if not m[j, i]:
                    continue
                X, Y = BAR_X0 + i, j
                if not lv[1][j, i]:
                    up = j == 0 or not m[j - 1, i]
                    left = i == 0 or not m[j, i - 1]
                    p.px(X, Y, "gold.4" if (up or left) else "gold.2")
                elif not lv[2][j, i]:
                    p.px(X, Y, "ink.3")
                    p.blend(X, Y, "cyan.1", 96)             # hover glow (ART.md §6 buttons)
                else:
                    p.px(X, Y, "ink.3")
        # cyan underline in the bottom rim under the label
        p.hline(20, BAR_X1 - 12, 12, "cyan.3")
        p.px(19, 12, "cyan.2")
        p.px(BAR_X1 - 11, 12, "cyan.2")
        # chevron at the right end (rows 3..9)
        cx = BAR_X1 - 7
        for k in range(4):
            p.px(cx + k, 3 + k, "gold.5" if k == 0 else "gold.4")
            p.px(cx + k, 9 - k, "gold.3")
            p.px(cx + k - 1, 3 + k, "gold.4")
            p.px(cx + k - 1, 9 - k, "gold.2")
        p.px(cx + 3, 6, "gold.4")
        p.px(cx + 2, 6, "gold.3")
    # number chip: socket rows 0..12 (number rows 2..10 sit with 1 px of face above and below)
    cw = CHIP_X1 - CHIP_X0 + 1
    if state == "s":
        rim, face, top = ("gold.4", "gold.2", "gold.3"), "cyan.0", "cyan.1"
    elif state == "d":
        rim, face, top = ("ink.5", "ink.4", "ink.4"), "ink.2", None
    else:
        rim, face, top = ("gold.3", "gold.1", "gold.2"), "ink.1", "ink.2"
    m = plate_mask(cw, 13, 1)
    sub = mk(cw, 13, p_pal())
    lv = paint_rings(sub, m, (rim, (face, face, face)))
    if top:
        for x in range(1, cw - 1):
            if lv[1][1, x]:
                sub.px(x, 1, top)
    p.paste(sub.image(), CHIP_X0, 0)
    if state == "d":
        # padlock at the right end (cols 147..153, rows 2..10) in muted ink: shackle above a keyhole body
        rows = ["..sss..",
                ".s...s.",
                ".s...s.",
                "ooooooo",
                "oLLLLlo",
                "oLLkLlo",
                "oLlkllo",
                "olllldo",
                "ooooooo"]
        keys = {"o": "ink.1", "s": "ink.5", "L": "ink.6", "l": "ink.5", "d": "ink.4", "k": "ink.1"}
        p.stamp(rows, CH_W - 11, 2, keys)
    return p.image()


def choice_cap(top):
    """158x5 cap: the frame's four rings, chamfered corners, gold corner studs; the top cap has a centre gem."""
    w, h = CH_W, 5
    p = mk(w, h, p_pal())
    m = plate_mask(w, 2 * h + 4, 2)
    m = m[:h] if top else m[-h:]
    lv = [m]
    for _ in range(len(FRAME)):
        lv.append(erode(lv[-1]))
    # erode() treats the cut edge as outside: rebuild rings against the full shape instead
    full = plate_mask(w, 2 * h + 4, 2)
    levels = [full]
    for _ in range(len(FRAME)):
        levels.append(erode(levels[-1]))
    sl = slice(0, h) if top else slice(-h, None)
    H2 = full.shape[0]
    for k, (lit, dim, mid) in enumerate(FRAME):
        ring = (levels[k] & ~levels[k + 1])[sl]
        level = levels[k]
        ys, xs = np.nonzero(ring)
        off = 0 if top else H2 - h
        for y, x in zip(ys, xs):
            Y = y + off
            up = Y == 0 or not level[Y - 1, x]
            left = x == 0 or not level[Y, x - 1]
            down = Y == H2 - 1 or not level[Y + 1, x]
            right = x == w - 1 or not level[Y, x + 1]
            ul, dr = (up or left), (down or right)
            p.px(x, y, mid if (ul and dr) else (lit if ul else dim))
    inner = levels[len(FRAME)][sl]
    floor_fill(p, inner)
    if top:
        p.diamond(w // 2, 1, 2, "gold", "cyan", 0)
        for cx in (w // 2 - 6, w // 2 + 5):
            p.px(cx, 1, "gold.4")
    return p.image()


# ============================================================================================ quest card markers
def _icon(rows, keys):
    p = mk(9, 9, p_pal())
    p.stamp(rows, 0, 0, keys)
    return p.image()


CARD_KEYS = {
    "o": "ink.1",
    # gold
    "Y": "gold.5", "G": "gold.4", "g": "gold.3", "d": "gold.2", "D": "gold.1",
    # red leather (main)
    "R": "cloth.3", "r": "cloth.2", "q": "cloth.1",
    # parchment
    "P": "parch.5", "p": "parch.4", "b": "parch.3", "B": "parch.2",
    # green (daily) / red (bounty) / cyan
    "E": "uncommon.3", "e": "uncommon.2", "f": "uncommon.1",
    "H": "hp.3", "h": "hp.2", "j": "hp.1",
    "C": "cyan.4", "c": "cyan.3", "k": "cyan.2",
    # wood
    "W": "wood.3", "w": "wood.2", "v": "wood.1",
}

CARDS = {
    # main quest: red leather book with gilt corners and a small bell on the cover
    "main": ["ooooooooo",
             "oGRRRRRgo",
             "oRrrGrrqo",
             "oRrGYgrqo",
             "oRrGggrqo",
             "oRgggggqo",
             "oRrrdrrqo",
             "ogqqqqqDo",
             "ooooooooo"],
    # side quest: rolled scroll tied with a cord
    "side": [".ooooooo.",
             "oPpppppbo",
             "obooooobo",
             ".oPpppbo.",
             ".oPphhbo.",
             ".oPpjhbo.",
             "obooooobo",
             "oPpppbbBo",
             ".ooooooo."],
    # daily: pinned note with a green border
    "daily": ["...oo....",
              "..oeEo...",
              "ooofeoooo",
              "oEPPPPPeo",
              "oEpbbbpeo",
              "oEPPPPPeo",
              "oEpbbppeo",
              "oeeeeeefo",
              "ooooooooo"],
    # bounty: pinned notice with a red seal
    "bounty": ["...oo....",
               "..ojHo...",
               "ooojhoooo",
               "oPPPPPPbo",
               "opbbbbpbo",
               "oPPPoHobo",
               "opbohHhoo",
               "oPbbojoBo",
               "ooooooooo"],
    # objective: target rings with a cyan centre
    "objective": ["..ooooo..",
                  ".oGgggdo.",
                  "oGooooodo",
                  "ogoCcCodo",
                  "ogocCkodo",
                  "ogoCkkodo",
                  "odoooooDo",
                  ".oddddDo.",
                  "..ooooo.."],
    # reward: small chest with a gold band and lock
    "reward": [".ooooooo.",
               "oWWWWWWwo",
               "oWwwwwwvo",
               "oGGGYGGdo",
               "oooogoooo",
               "oWwwdwwvo",
               "oWwwwwwvo",
               "owvvvvvvo",
               "ooooooooo"],
}


# ============================================================================================ registry
def pieces(pal):
    """[(glyph name, gen id, image, ascent)] for every glyph of the contract (§16)."""
    global _PAL
    _PAL = pal
    out = []

    def add(name, img, ascent):
        out.append((PREFIX + name, GEN + name.replace(".", "/"), img, ascent))

    bx = box()
    add("box.l", bx.crop((0, 0, HALF, BOX_H)), asc(112))
    add("box.r", bx.crop((HALF, 0, BOX_W, BOX_H)), asc(112))
    add("portrait_frame", portrait_frame(), asc(105))
    left, mids, right = tab_pieces()
    add("tab.left", left, asc(120))
    for n, im in mids.items():
        add(f"tab.mid_{n}", im, asc(120))
    add("tab.right", right, asc(120))
    arrow = next_arrow()
    add("next_0", arrow, asc(64))
    add("next_1", arrow.copy(), asc(63))
    add("end", end_mark(), asc(64))
    for key, (fn, w) in KEYS.items():
        img = fn()
        assert img.width == w, (key, img.width)
        add(f"key.{key}", img, asc(55))
    add("choices.bottom", choice_cap(False), asc(126))
    cap = choice_cap(True)
    for n in range(1, 5):
        add(f"choices.top_{n}", cap.copy(), asc(131 + 14 * n))
    rows = {st: choice_row(st) for st in ("n", "s", "d")}
    for k in range(4):
        a = asc(140 + 14 * k)
        add(f"choices.row_{k}", rows["n"].copy(), a)
        add(f"choices.row_{k}.selected", rows["s"].copy(), a)
        add(f"choices.row_{k}.locked", rows["d"].copy(), a)
    for kind in ("main", "side", "daily", "bounty"):
        add(f"card.{kind}", _icon(CARDS[kind], CARD_KEYS), asc(101))
    add("card.objective", _icon(CARDS["objective"], CARD_KEYS), asc(88))
    add("card.reward", _icon(CARDS["reward"], CARD_KEYS), asc(75))
    for name, _gid, img, _a in out:
        if img.width > 256 or img.height > 256:
            raise ValueError(f"{name} is {img.width}x{img.height}: glyphs over 256 px are dropped by the client")
        a = np.asarray(img)[..., 3]
        if not a[:, -1].any():
            raise ValueError(f"{name}: right-most column is transparent (advance would be short, §16)")
    return out


def generate(ctx):
    for _name, gid, img, _a in pieces(ctx.palette):
        ctx.gen_images[gid] = img


# ============================================================================================ declaration
DECL_HEAD = """# HUD dialogue box (docs/modules/hud_dialogue.md §4, §16), font resona:hud_dialogue, drawn on the action-bar line.
# WRITTEN by `python3 tools/pack/gen/hud_dialogue.py --write-decl` - do not edit by hand (art: tools/pack/gen/hud_dialogue.py).
# ascent = b - 65 where b = distance of the glyph's top row from the screen bottom (§3). Names, sizes and ascents are
# the contract with gg.resona.hud.dialogue (§16): change the spec table first.
"""


def write_decl(root: Path) -> int:
    from rpack.palette import Palette
    pal = Palette(root / "resourcepack" / "palette.yml")
    lines = [DECL_HEAD.rstrip("\n"), f"font: {FONT}", "glyphs:"]
    ps = pieces(pal)
    for name, gid, _img, a in sorted(ps, key=lambda t: t[0]):
        group = ".".join(name.split(".")[:3]) if name.count(".") >= 2 else name
        lines.append(f"  {name}: {{gen: {gid}, ascent: {a}, preview_group: hud.dialogue}}")
    (root / "resourcepack" / "glyphs" / "hud_dialogue.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")
    return len(ps)


# ============================================================================================ preview
# Composites the box over real client screenshots (F1 views from other tracks, preview only, never packed) exactly
# the way the client lays out one action-bar line: zero-width line centred at W/2, glyph top = H - 72 + 7 - ascent,
# Galmuri line font with top t: Hangul top = H - 78 + t (§3). Text is Galmuri rendered without anti-aliasing (the
# client draws these pixel fonts 1:1 with oversample 1). Text colours = Palette names of the plugin.
SCALE = 2
BACKDROPS = {   # key -> screenshot (1280x720, F1) relative to resourcepack/build/screens
    "day": "fields_v3/06_ram_from_road.png",
    "night": "hub_v5/02_night_harbour.png",
    "room": "fields_v3/13_interior_chief.png",
    "quay": "hub_v3/11_mole_walk.png",
}
SIZES = ((320, 240), (640, 360))
TEXT_COLORS = {"primary": "gold.4", "text": "ui.3", "muted": "ui.2", "dim": "ui.1", "error": "feedback.0",
               "secondary": "cyan.4", "gold": "currency.0"}
HOTBAR_ITEMS = ["item/iron_sword", "item/bow", "item/bread", None, "item/compass_00", None, None, "item/map", None]


class _Fonts:
    def __init__(self, root):
        from PIL import ImageFont
        d = root / "resourcepack" / "fonts" / "screen"
        self.body = ImageFont.truetype(str(d / "galmuri9.ttf"), 10)
        self.heading = ImageFont.truetype(str(d / "galmuri11.ttf"), 12)

    def width(self, face, s):
        return int(round((self.body if face == "body" else self.heading).getlength(s)))


class _Line:
    """One action-bar line (pen x relative to the screen centre)."""

    def __init__(self, ctx, fonts, pal):
        self.ctx, self.fonts, self.pal = ctx, fonts, pal
        self.items = []

    def glyph(self, x, name):
        if name not in self.ctx.glyphs:
            raise KeyError(f"glyph {name} missing from the build")
        self.items.append(("g", name, x))
        return x + self.ctx.glyphs[name]["width"]

    def text(self, x, b_top, s, color, face="body"):
        """Text whose Hangul top is at H - b_top (font top t = 78 - b_top)."""
        self.items.append(("t", (s, color, face, b_top), x))
        return x + self.fonts.width(face, s)

    def portrait(self, x, pid):
        self.items.append(("p", pid, x))

    def render(self, W, H):
        from PIL import ImageDraw
        layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        top0 = H - 72
        for kind, payload, x in self.items:
            if kind == "g":
                rec = self.ctx.glyphs[payload]
                img = _texture(self.ctx, payload)
                layer.alpha_composite(img, (W // 2 + x, top0 + 7 - rec["ascent"]))
            elif kind == "p":
                img = self.ctx.gen_images[f"portrait/{payload.replace('.', '/')}"]
                layer.alpha_composite(img, (W // 2 + x, H - 101))
            else:
                s, color, face, b_top = payload
                font = self.fonts.body if face == "body" else self.fonts.heading
                tmp = Image.new("L", (W, H), 0)
                d = ImageDraw.Draw(tmp)
                d.fontmode = "1"
                d.text((W // 2 + x, H - b_top - 1), s, font=font, fill=255)
                col = Image.new("RGBA", (W, H), self.pal.rgba(TEXT_COLORS.get(color, color)))
                col.putalpha(tmp)
                layer.alpha_composite(col)
        return layer


def _texture(ctx, name):
    base = name.split("@")[0]
    font = ctx.glyphs[name]["font"].split(":")[1]
    if "@" in name:
        font = font.rsplit("_", 1)[0]
    return ctx.images[f"assets/resona/textures/font/{font}/{base.replace('.', '/')}.png"]



def _backdrop(root, key, W, H):
    """Screenshot at SCALE x the GUI size: 640x360 = the 1280x720 shot; 320x240 = a 4:3 crop scaled to 640x480."""
    path = root / "resourcepack" / "build" / "screens" / BACKDROPS[key]
    if path.exists():
        img = Image.open(path).convert("RGBA")
        if (W, H) == (320, 240):
            img = img.crop((160, 0, 1120, 720)).resize((W * SCALE, H * SCALE), Image.LANCZOS)
        else:
            img = img.resize((W * SCALE, H * SCALE), Image.LANCZOS)
        return img
    sky = Image.new("RGBA", (W * SCALE, H * SCALE), (120, 160, 230, 255) if key in ("day", "quay") else (14, 14, 22, 255))
    return sky


def _vanilla_bottom(ctx, W, H):
    """Hotbar, selection, XP bar and level number at GUI scale 1 (pack sprites; vanilla item textures for the mock)."""
    from rpack.mock import VANILLA
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))

    def spr(rel):
        p = f"assets/minecraft/textures/gui/sprites/{rel}.png"
        return ctx.images[p] if p in ctx.images else Image.new("RGBA", (1, 1))

    x0 = W // 2 - 91
    layer.alpha_composite(spr("hud/hotbar"), (x0, H - 22))
    for i, it in enumerate(HOTBAR_ITEMS):
        p = VANILLA / "textures" / f"{it}.png" if it else None
        if p and p.exists():
            layer.alpha_composite(Image.open(p).convert("RGBA").crop((0, 0, 16, 16)), (x0 + 3 + i * 20, H - 19))
    layer.alpha_composite(spr("hud/hotbar_selection"), (x0 - 1 + 20 * 6, H - 23))
    layer.alpha_composite(spr("hud/experience_bar_background"), (x0, H - 29))
    fg = spr("hud/experience_bar_progress")
    layer.alpha_composite(fg.crop((0, 0, int(fg.width * 0.37), fg.height)), (x0, H - 29))
    # crosshair
    ch = spr("hud/crosshair")
    layer.alpha_composite(ch, (W // 2 - ch.width // 2, H // 2 - ch.height // 2))
    return layer


# ------------------------------------------------------------------------------------------ layout (§4)
BODY_X, BODY_W = -88, 232
BODY_X_NP, BODY_W_NP = -148, 292
LINE_B = (101, 88, 75)
HINT_B, HINT_END = 54, 149


def _wrap(fonts, text, width):
    out, cur = [], ""
    for word in text.split(" "):
        cand = word if not cur else cur + " " + word
        if fonts.width("body", cand) <= width:
            cur = cand
            continue
        if cur:
            out.append(cur)
        cur = word
        while fonts.width("body", cur) > width:          # a word longer than the line: cut between letters
            k = len(cur)
            while k > 1 and fonts.width("body", cur[:k]) > width:
                k -= 1
            out.append(cur[:k])
            cur = cur[k:]
    if cur:
        out.append(cur)
    return out


def _ellipsis(fonts, s, width, face="body"):
    if fonts.width(face, s) <= width:
        return s
    while s and fonts.width(face, s + "…") > width:
        s = s[:-1]
    return s + "…"


def _chip_w(ctx, key):
    return ctx.glyphs[PREFIX + "key." + key]["width"] - 1


def _hint(line, ctx, fonts, items, end=HINT_END):
    """Right-aligned hint row: [(chip keys..., label)], chip-label gap 3, between groups 6 (§4.1)."""
    widths = []
    for keys, label in items:
        w = sum(_chip_w(ctx, k) for k in keys) + 2 * (len(keys) - 1)
        if label:
            w += 3 + fonts.width("body", label) - 1
        widths.append(w)
    total = sum(widths) + 6 * (len(items) - 1)
    x = end - total + 1
    for (keys, label), w in zip(items, widths):
        cx = x
        for i, k in enumerate(keys):
            line.glyph(cx, PREFIX + "key." + k)
            cx += _chip_w(ctx, k) + 2
        if label:
            line.text(cx - 2 + 3, HINT_B, label, "muted")
        x += w + 6
    return end - total + 1


def _tab(line, ctx, fonts, x0, name, role):
    """Name tab: left cap, mid runs, pointed right end; role/place inside the tab, ellipsis before x 151."""
    nx = x0 + 8
    nw = fonts.width("heading", name)
    room = 151 - 14 - 4 - nx                      # last tab column <= 151
    rw = 0
    if role:
        role = _ellipsis(fonts, role, room - nw - 5)
        rw = fonts.width("body", role)
    mid = nw + ((5 + rw) if role else 0) + 4
    line.glyph(x0, PREFIX + "tab.left")
    cx, rem = nx, mid
    for n in (128, 64, 32, 16, 8, 4, 2, 1):
        while rem >= n:
            line.glyph(cx, PREFIX + f"tab.mid_{n}")
            cx += n
            rem -= n
    line.glyph(cx, PREFIX + "tab.right")
    line.text(nx, 118, name, "primary", "heading")
    if role:
        line.text(nx + nw + 5, 116, role, "muted")
    return cx + 13


def _choices(line, ctx, fonts, choices, selected):
    """choices = [(label, locked)] top to bottom; row k = n - 1 - i (§4.3)."""
    n = len(choices)
    line.glyph(0, PREFIX + "choices.bottom")
    for i, (label, locked) in enumerate(choices):
        k = n - 1 - i
        state = ".selected" if i == selected else (".locked" if locked else "")
        line.glyph(0, PREFIX + f"choices.row_{k}{state}")
    line.glyph(0, PREFIX + f"choices.top_{n}")
    for i, (label, locked) in enumerate(choices):
        k = n - 1 - i
        b = 138 + 14 * k
        num = str(i + 1)
        ink = fonts.width("body", num) - 1
        line.text(11 - ink // 2 - (ink % 2 == 0), b, num, "dim" if locked else "primary")
        color = "dim" if locked else ("primary" if i == selected else "text")
        if isinstance(label, tuple):
            label, color = label[0], (label[1] if not locked and i != selected else color)
        txt = _ellipsis(fonts, label + (" (잠김)" if locked else ""), 128)
        line.text(20, b, txt, color)


def scene(ctx, fonts, pal, st):
    """One dialogue state as a list of line items."""
    line = _Line(ctx, fonts, pal)
    has_p = st.get("portrait") is not None
    line.glyph(-158, PREFIX + "box.l")
    line.glyph(0, PREFIX + "box.r")
    if has_p:
        line.glyph(-152, PREFIX + "portrait_frame")
        line.portrait(-148, st["portrait"])
    _tab(line, ctx, fonts, -92 if has_p else -152, st["name"], st.get("role"))
    bx, bw = (BODY_X, BODY_W) if has_p else (BODY_X_NP, BODY_W_NP)
    if "card" in st:
        for b, (marker, segs) in zip(LINE_B, st["card"]):
            line.glyph(bx, PREFIX + "card." + marker)
            x = bx + 9 + 3
            for seg, color in segs:
                if color == "icon":
                    x = line.glyph(x, seg)
                else:
                    x = line.text(x, b, seg, color)
    else:
        lines = _wrap(fonts, st["text"], bw)[:3]
        shown = st.get("typed")
        for b, s in zip(LINE_B, lines):
            if shown is not None:
                s, shown = s[:max(0, shown)], shown - len(s)
            line.text(bx, b, s, "text")
    if st.get("mark"):
        line.glyph(140, PREFIX + st["mark"])
    if st.get("note"):
        line.text(-88 if has_p else -148, HINT_B, _ellipsis(fonts, st["note"][0], 195), st["note"][1])
    _hint(line, ctx, fonts, st["hint"])
    if st.get("choices"):
        _choices(line, ctx, fonts, st["choices"], st.get("selected", 0))
    return line


H_CHOOSE = [(["wheel"], "고르기"), (["1_4"], None), (["f"], "확인"), (["shift"], "떠나기")]
STATES = [
    ("deckhand", "갑판장 초상화 · 첫 상륙 제안", "quay", dict(
        portrait="deckhand", name="갑판장", role="연락선 · 루멘 항구 도착",
        text="다 왔어. 저기 저 불 보이지? 루멘 등대야. 항구 사람들은 이백 년째 안 꺼졌다고 우기는데, 나는 안 믿어.",
        choices=[("항구부터 보고 내릴게.", False), ("바로 내릴게.", False), (("안내는 필요 없어.", "muted"), False)],
        selected=0, hint=H_CHOOSE)),
    ("choose", "선택지 4줄 · 1번 강조", "day", dict(
        portrait="brita.worry", name="브리타", role="갈대피리 마을 촌장 · 길섶 신전 앞",
        text="어서 와. 항구에서 왔지? 칼 찬 걸 보니 그려. …아니면 그냥 지나가는 길이여? 어느 쪽이든 앉아. 서 있으면 다리 아퍼.",
        choices=[("마을은 어디 있어?", False), ("곳간 들쥐", False), ("멈춘 물레", True), (("또 올게.", "muted"), False)],
        selected=0, hint=H_CHOOSE)),
    ("locked", "잠긴 선택지 강조 · 설명 줄", "night", dict(
        portrait="brita", name="브리타", role="갈대피리 마을 촌장 · 길섶 신전 앞",
        text="북쪽 길이 막힌 지 두 달이여. 밀가루 한 포대에 3골드 20. 항구에선 그 두 배를 받는다더구먼.",
        choices=[("마을은 어디 있어?", False), ("멈춘 물레", True), ("그 매듭 끈은 뭐야?", False), (("또 올게.", "muted"), False)],
        selected=1, note=("레벨 3 이상 · 지금 레벨 2", "dim"), hint=[(["f"], "확인")])),
    ("waiting", "기다림 · 다음 쪽 화살표", "room", dict(
        portrait="brita.smile", name="브리타", role="갈대피리 마을 촌장 · 길섶 신전 앞",
        text="갈대피리 마을은 저 북쪽 언덕 너머여. 바람이 불면 갈대가 피리 소리를 내서 그렇게 불러. 지금은 길목에 도적들이 앉아 있어서 내가 신전까지 나와 있는 거고.",
        mark="next_0", hint=[(["f"], "다음"), (["shift"], "떠나기")])),
    ("typing", "타자 중", "quay", dict(
        portrait="brita", name="브리타", role="갈대피리 마을 촌장 · 길섶 신전 앞",
        text="장부 대신이여. 매듭 하나가 밀 한 포대. 우리 할머니가 글을 몰라서 이렇게 셌거든. 나는 글을 아는데도 이게 더 편혀.",
        typed=31, hint=[(["f"], "넘기기"), (["shift"], "떠나기")])),
    ("noportrait", "초상화 없음 · 마지막 쪽", "night", dict(
        portrait=None, name="해설",
        text="길섶 신전의 종이 낮게 울린다. 바람이 갈대밭을 한 번 쓸고 지나가자, 북쪽 언덕 너머에서 피리 같은 소리가 들려온다.",
        mark="end", hint=[(["f"], "닫기")])),
    ("longtab", "긴 역할·장소 탭 (줄임)", "day", dict(
        portrait="brita", name="브리타", role="갈대피리 마을 촌장 · 길섶 신전 앞 큰 느티나무 그늘 아래 돌의자",
        text="도적들은 종이 장부를 쓴다더구먼. 글 아는 도적이라니. 세상 참 별일이여.",
        mark="next_0", hint=[(["f"], "다음"), (["shift"], "떠나기")])),
    ("confirm", "확인 (예/아니요) · 취소 강조", "room", dict(
        portrait="brita", name="브리타", role="갈대피리 마을 촌장 · 길섶 신전 앞",
        text="모든 스킬 랭크를 되돌리고 포인트를 돌려받음. 비용 500 골드 · 보유 1,240",
        choices=[(("초기화", "error"), False), ("취소", False)], selected=1, hint=H_CHOOSE)),
    ("card", "의뢰 카드", "quay", dict(
        portrait="brita.worry", name="브리타", role="갈대피리 마을 촌장 · 길섶 신전 앞",
        card=[("main", [("곳간 들쥐", "primary")]), ("objective", [("메아리 들쥐 처치 0/8", "text"), ("  +1", "muted")]),
              ("reward", [("경험치 340 · ", "text"), ("icon.currency.gold@dlg3", "icon"), ("19", "gold"),
                          (" · 물건 1개", "text")])],
        choices=[("수락", False), ("거절", False)], selected=0, hint=H_CHOOSE)),
]


def compose(ctx, fonts, root, state, size):
    W, H = size
    key, label, bg, st = state
    base = _backdrop(root, bg, W, H)
    gui = _vanilla_bottom(ctx, W, H)
    gui.alpha_composite(scene(ctx, fonts, ctx.palette, st).render(W, H))
    base.alpha_composite(gui.resize((W * SCALE, H * SCALE), Image.NEAREST))
    return base, gui


def _pieces_sheet(ctx, mc, path, k=4):
    """Every glyph of the contract at x4 on a sky / dusk / cave strip, with name, size, ascent and advance."""
    items = [(n, _texture(ctx, n), ctx.glyphs[n]) for n, *_ in pieces(ctx.palette)
             if not (n.endswith(("row_1", "row_2", "row_3")) or ".row_1." in n or ".row_2." in n or ".row_3." in n
                     or n.endswith(("top_2", "top_3", "top_4")) or "mid_" in n and not n.endswith("mid_16"))]
    W, pad = 1360, 12
    bgs = [(118, 160, 228), (64, 52, 60), (14, 12, 16)]
    pos, x, y, rh = [], pad, pad + 26, 0
    for n, img, rec in items:
        label = n.replace(PREFIX, "") + f" {img.width}x{img.height} a{rec['ascent']} w{rec['width']}"
        w, h = max(img.width * k, mc.width(label) * 2 + 4), img.height * k + 24
        if x + w > W - pad:
            x, y, rh = pad, y + rh + pad, 0
        pos.append((x, y, n, img, rec))
        x += w + pad
        rh = max(rh, h)
    sheet = Image.new("RGBA", (W, y + rh + pad), ctx.palette.rgba("ink.1"))
    a = np.asarray(sheet).copy()
    for i, c in enumerate(bgs):
        a[:, i * W // 3:(i + 1) * W // 3, :3] = c
    sheet = Image.fromarray(a, "RGBA")

    def cap(text, x, y, col=(237, 230, 214)):
        w = max(1, mc.width(text) + 1)
        im = Image.new("RGBA", (w, 10), (0, 0, 0, 0))
        mc.draw(im, 0, 0, text, col)
        sheet.alpha_composite(im.resize((w * 2, 20), Image.NEAREST), (x, y))

    cap("hud.dialogue x4  (sky | dusk | cave)  name  WxH  ascent  advance", pad, 6, (242, 196, 109))
    for x, y, n, img, rec in pos:
        sheet.alpha_composite(img.resize((img.width * k, img.height * k), Image.NEAREST), (x, y))
        label = n.replace(PREFIX, "") + f" {img.width}x{img.height} a{rec['ascent']} w{rec['width']}"
        cap(label, x, y + img.height * k + 2)
    sheet.save(path)


def render(root: Path):
    sys.path.insert(0, str(root / "tools" / "pack"))
    import build as packbuild
    from rpack.mock import McFont
    ctx = packbuild.run(check=True)
    errs = [i for i in ctx.issues if i.level == "error"]
    if errs:
        return [f"error: {i.msg}" for i in errs]
    missing = [n for n, *_ in pieces(ctx.palette) if n not in ctx.glyphs]
    if missing:
        return [f"error: glyph missing from the build: {n}" for n in missing]
    fonts = _Fonts(root)
    out = root / "resourcepack" / "build" / "previews"
    sub = out / "hud_dialogue"
    sub.mkdir(parents=True, exist_ok=True)
    mc = McFont()
    pad, lab = 16, 26
    col_w = [s[0] * SCALE for s in SIZES]
    row_h = max(s[1] for s in SIZES) * SCALE
    sheet = Image.new("RGBA", (sum(col_w) + pad * 3, (row_h + lab + pad) * len(STATES) + pad + 30),
                      ctx.palette.rgba("ink.1"))

    def caption(text, x, y, color="ui.3"):
        w = max(1, mc.width(text) + 1)
        im = Image.new("RGBA", (w, 10), (0, 0, 0, 0))
        mc.draw(im, 0, 0, text, ctx.palette.rgba(color)[:3])
        sheet.alpha_composite(im.resize((w * 2, 20), Image.NEAREST), (x, y))

    caption("hud_dialogue  (GUI 320x240 | 640x360, x2)", pad, 8, "gold.4")
    lines = []
    y = pad + 30
    for state in STATES:
        x = pad
        for size in SIZES:
            img, gui = compose(ctx, fonts, root, state, size)
            sheet.alpha_composite(img, (x, y + lab))
            name = f"{state[0]}_{size[0]}x{size[1]}"
            img.save(sub / f"{name}.png")
            W, H = size
            # 1:1 GUI crop around the box, x4, for pixel review
            box_crop = gui.crop((W // 2 - 162, H - 190, W // 2 + 162, H - 36))
            box_crop.resize((box_crop.width * 4, box_crop.height * 4), Image.NEAREST).save(sub / f"{name}_box_x4.png")
            x += size[0] * SCALE + pad
        caption(state[0], pad, y + 4)
        y += row_h + lab + pad
    sheet.save(out / "hud_dialogue.png")
    _pieces_sheet(ctx, mc, out / "hud_dialogue_pieces_x4.png")
    lines.append(f"{(out / 'hud_dialogue.png').relative_to(root)} {sheet.width}x{sheet.height}, {len(STATES)} states x {len(SIZES)} sizes")
    lines.append(f"{sub.relative_to(root)}/ per-state screens and x4 box crops")
    return lines


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--write-decl", action="store_true", help="rewrite resourcepack/glyphs/hud_dialogue.yml")
    ap.add_argument("--preview", action="store_true", help="write resourcepack/build/previews/hud_dialogue.png")
    args = ap.parse_args(argv)
    root = Path(__file__).resolve().parents[3]
    sys.path.insert(0, str(root / "tools" / "pack"))
    if args.write_decl:
        print(f"hud_dialogue.yml: {write_decl(root)} glyphs")
    if args.preview:
        for line in render(root):
            print(line)
    if not (args.write_decl or args.preview):
        ap.print_help()
    return 0


if __name__ == "__main__":
    sys.exit(main())
