"""W coats of mob bodies batch 2 (docs/modules/mob_bodies.md §5.3-5.4): ``wolf_body`` equipment layers
resona:mob_<id> drawn over the whole wolf (26.4 WolfModel at +0.2, mob_bodies_common.WOLF).

The coat covers every face, so the wolf's look never depends on the vanilla variant the server rolls for the biome.
Two texels stay open on the face (the eyes), so the vanilla eyes and the angry-eye swap still show through.

Face orientation (as in mob_bodies_1.cog_hound_coat): body ``back`` = the top of the wolf, rows from the head end;
body / mane sides: x = height (left face x 0 = top edge, right face mirrored), y = length (0 = head end);
mane ``back`` = top of the shoulders (row 0 = neck), mane ``top`` = the chest under the head; head ``front`` = face
(eyes on row 2, columns 1 and 4), the nose box sits on rows 3-5 of the face.
"""
from __future__ import annotations

import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402
from mob_bodies_common import Shell  # noqa: E402

T = mb.WOLF
EYES = ((1, 2), (4, 2))


class Fur:
    """Colour roles of one coat: top (back line), side, belly, shade (guard-hair streaks), dark (nose, ear tips)."""

    def __init__(self, top, top_lit, side, side_lit, belly, shade, dark, muzzle=None):
        self.top, self.top_lit, self.side, self.side_lit = top, top_lit, side, side_lit
        self.belly, self.shade, self.dark = belly, shade, dark
        self.muzzle = muzzle or belly


def streak(x, y, cols=(1, 4), length=3):
    """Guard-hair streaks in a brick rhythm (never random): short runs on fixed columns, offset every band."""
    band = (y // length) % 2
    return (x % 6) in (cols if band == 0 else tuple((c + 2) % 6 for c in cols)) and y % length != length - 1


def coat(ident, note, f: Fur, spine=None, spots=None, rim=None, ruff=None, torn_ear=False, whiskers=None):
    """spine(x, y, w, h) -> ref|None over the back line; spots(x, y) -> ref|None over the flanks and back;
    rim = frost on every upward edge; ruff = (lit, base) long mane from neck to shoulders; whiskers = ice ref."""
    s = Shell(ident, note)

    def over(*fns):
        def g(x, y, w, h):
            for fn in fns:
                if fn is None:
                    continue
                r = fn(x, y, w, h)
                if r:
                    return r
            return None
        return g

    spot = (lambda x, y, w, h: spots(x, y)) if spots else None

    # ---- body (barrel): back line, flanks shading to the belly, belly
    def back(x, y, w, h):
        if rim and x in (0, w - 1) and y % 3 == 0:
            return rim
        return f.top_lit if x in (2, 3) and y % 4 == 0 else (f.shade if streak(x, y) else f.top)
    s.face("wolf_body", "body", "back", over(spine, spot, back), T)

    def flank(x, y, w, h):          # x = height, 0 = next to the back
        if x == 0:
            return f.top
        if x >= 5:
            return f.belly
        if x == 4:
            return f.side_lit
        return f.shade if x == 1 and y % 3 == 1 else f.side
    s.face("wolf_body", "body", "left", over(spot, flank), T)
    s.face("wolf_body", "body", "right", over(spot and (lambda x, y, w, h: spots(w - 1 - x, y)),
                                             lambda x, y, w, h: flank(w - 1 - x, y, w, h)), T)
    s.face("wolf_body", "body", "front", lambda x, y, w, h: f.belly if (x + y) % 3 else f.side_lit, T)   # belly
    s.face("wolf_body", "body", "top", lambda x, y, w, h: f.side, T)                                         # chest end
    s.face("wolf_body", "body", "bottom", lambda x, y, w, h: f.top if y < 2 else f.side, T)                 # tail end

    # ---- mane (shoulders): longer, lighter fur; a ruff for the frost wolves
    lit, base = ruff or (f.top_lit, f.top)

    def mane_back(x, y, w, h):      # top of the shoulders, row 0 = neck
        if rim and y == 0:
            return rim
        if ruff:
            return lit if (x + (y // 2)) % 3 else base
        return f.top_lit if y == 0 else (f.shade if streak(x, y, (2, 5)) else f.top)
    s.face("wolf_body", "mane", "back", over(spine, mane_back), T)

    def mane_side(x, y, w, h):      # x = height (0 = top), y = length (0 = front)
        if rim and x == 0:
            return rim
        if ruff:
            if x >= 5:              # the long ruff hangs past the barrel line: ragged hem
                return base if (y % 2 == 0) else None
            return lit if (x + y) % 3 else base
        if x >= 5:
            return f.belly
        return f.side_lit if x == 0 else f.side
    s.face("wolf_body", "mane", "left", mane_side, T)
    s.face("wolf_body", "mane", "right", lambda x, y, w, h: mane_side(w - 1 - x, y, w, h), T)
    s.face("wolf_body", "mane", "top", lambda x, y, w, h: (lit if (x + y) % 2 else base) if ruff
           else (f.belly if y >= 2 else f.side_lit), T)                                                    # chest
    s.face("wolf_body", "mane", "front", lambda x, y, w, h: f.belly, T)
    s.face("wolf_body", "mane", "bottom", lambda x, y, w, h: f.side, T)

    # ---- head: darker brow, muzzle, open eyes
    def face_front(x, y, w, h):
        if (x, y) in EYES:
            return None
        if y <= 1:
            return f.top_lit if y == 0 else f.top
        if y == 2:
            return f.shade if x in (0, 5) else f.side
        return f.muzzle if 1 <= x <= 4 else f.side
    s.face("wolf_body", "head", "front", face_front, T)
    s.face("wolf_body", "head", "top", lambda x, y, w, h: (rim if rim and y == 3 else
                                                            (f.shade if streak(x, y, (2,), 2) else f.top_lit)), T)
    side = lambda x, y, w, h: f.top if y <= 1 else (f.side if y <= 3 else f.muzzle)  # noqa: E731
    s.face("wolf_body", "head", "left", side, T)
    s.face("wolf_body", "head", "right", side, T)
    s.face("wolf_body", "head", "back", lambda x, y, w, h: f.top if y <= 2 else f.side, T)
    s.face("wolf_body", "head", "bottom", lambda x, y, w, h: f.belly, T)

    # ---- nose (muzzle box): dark nose tip on the front, lighter chin, optional ice whiskers on the sides
    s.face("wolf_body", "nose", "front", lambda x, y, w, h: f.dark if y == 0 else f.muzzle, T)
    s.face("wolf_body", "nose", "top", lambda x, y, w, h: f.dark if y == 0 else (f.top if x == 1 else f.side), T)

    def nose_side(x, y, w, h):      # x = length (towards the face), y = height
        if whiskers and y == 2 and x in (0, 2):
            return whiskers
        if whiskers and y == 1 and x == 1:
            return whiskers
        return f.side if y == 0 else f.muzzle
    s.face("wolf_body", "nose", "left", nose_side, T)
    s.face("wolf_body", "nose", "right", lambda x, y, w, h: nose_side(w - 1 - x, y, w, h), T)
    s.face("wolf_body", "nose", "bottom", lambda x, y, w, h: f.belly, T)

    # ---- ears: dark tips (row 0) - the pack alpha's right ear is torn (one texel missing, a scar edge)
    def ear(face, x, y, w, h):
        if face == "top":
            return rim or f.top
        return f.dark if y == 0 else f.top
    s.box("wolf_body", "ear", ear, T)
    if torn_ear:
        u, v, w, h = mb.face_rects(*T["ear"])["front"]
        s.grid["wolf_body"][v][u + 1] = None
        s.grid["wolf_body"][v + 1][u + 1] = "skin_c.1"

    # ---- legs: fur, darker paws
    def legf(face):
        body = {"front": f.side_lit, "back": f.shade}.get(face, f.side)

        def g(x, y, w, h):
            if y == 7:
                return f.dark if face == "front" else f.shade      # paw
            if y == 0:
                return f.top
            return body
        return g
    for face in ("right", "front", "left", "back"):
        s.face("wolf_body", "leg", face, legf(face), T)
    s.face("wolf_body", "leg", "bottom", lambda x, y, w, h: f.dark, T)
    s.face("wolf_body", "leg", "top", lambda x, y, w, h: f.side, T)

    # ---- tail: brush with a dark (or frosted) tip
    def tailf(x, y, w, h):
        if y >= 6:
            return rim or f.dark
        return f.top_lit if y % 3 == 0 else f.top
    for face in ("right", "front", "left", "back", "top"):
        s.face("wolf_body", "tail", face, tailf, T)
    s.face("wolf_body", "tail", "bottom", lambda x, y, w, h: rim or f.dark, T)
    return s


# ============================================================================================ the coats
JACKAL = Fur(top="dye_ochre.2", top_lit="dye_ochre.3", side="parch.3", side_lit="parch.4", belly="parch.4",
             shade="dye_ochre.1", dark="ink.1", muzzle="parch.5")


def glass_spine(x, y, w, h):
    """Glass-dust spines along the back line: sky and white points on the two centre columns, every other row."""
    if x in (2, 3) and y % 2 == (x - 2):
        return "cyan.5" if y % 4 < 2 else "cyan.4"
    return None


def mane_spine(x, y, w, h):
    if x in (3, 4) and y % 2 == (x - 3):
        return "cyan.5" if y % 4 < 2 else "cyan.4"
    return None


def jackal_spine(x, y, w, h):
    # body back is 6 wide, mane back 8 wide: centre columns differ
    return glass_spine(x, y, w, h) if w == 6 else mane_spine(x, y, w, h)


def brown_spots(x, y):
    """Fixed spot pattern (two spots per 6x9 face), never random."""
    if (x, y) in ((1, 1), (2, 1), (1, 2), (4, 4), (4, 5), (3, 5), (1, 7), (2, 7)):
        return "leather.1"
    return None


FROST = Fur(top="hair_grey.2", top_lit="hair_grey.3", side="hair_grey.3", side_lit="physical.1",
            belly="physical.1", shade="hair_grey.1", dark="ink.1", muzzle="physical.1")
BLACK = Fur(top="ink.2", top_lit="ink.4", side="ink.3", side_lit="ink.5", belly="ink.4",
            shade="ink.1", dark="ink.0", muzzle="ink.4")
ALPHA = Fur(top="hair_grey.1", top_lit="hair_grey.2", side="hair_grey.2", side_lit="hair_grey.3",
            belly="hair_grey.3", shade="ink.5", dark="ink.1", muzzle="hair_grey.3")


def all_wolves():
    return [
        coat("glass_jackal",
             "Glass jackal (Dunes, wolf x0.9): sand fur darker along the back, a line of glass-dust spines (sky and\n"
             "white points) down the spine from the neck to the tail, black ear tips and nose, pale muzzle.",
             JACKAL, spine=jackal_spine),
        coat("glass_jackal_spotted",
             "Spotted glass jackal (variant, elite): the glass jackal's coat with brown spots on the back and flanks.",
             JACKAL, spine=jackal_spine, spots=brown_spots),
        coat("frost_wolf",
             "Frost wolf (Tundra, wolf x1.1): hoarfrosted grey-white fur, a long white ruff from the neck over the\n"
             "shoulders (the snow line on top), ice whiskers at the corners of the mouth, frost-tipped tail.",
             FROST, ruff=("physical.2", "physical.1"), rim="frost.2", whiskers="frost.1"),
        coat("frost_wolf_black",
             "Black frost wolf (variant, elite): black fur with frost on every upward edge (back line, ruff top,\n"
             "ears, tail tip) and ice whiskers.",
             BLACK, ruff=("ink.4", "ink.3"), rim="frost.1", whiskers="frost.2"),
        coat("pack_alpha",
             "Pack alpha (Tundra, wolf x1.6, elite): an old grey frost wolf, darker than the pack, heavy ruff, frost\n"
             "rim, ice whiskers, a torn right ear. The trap-chain collar is the P part mob_body/pack_alpha_collar.",
             ALPHA, ruff=("hair_grey.3", "hair_grey.2"), rim="frost.2", whiskers="frost.1", torn_ear=True),
    ]
