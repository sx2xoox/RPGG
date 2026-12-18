#!/usr/bin/env python3
"""Mob bodies batch 1: Whispering Fields (band F) + Rustwood (band R) (docs/modules/mob_bodies.md §5.1, §5.2).

    python3 tools/pack/art/mob_bodies_1.py            # models, atlases, shells, item + equipment yml, previews
    python3 tools/pack/art/mob_bodies_1.py --check    # build in memory only
    python3 tools/pack/build.py --strict              # then rebuild the plugin jar (bundled pack) and --deploy-plugin

Writes
    resourcepack/models/mob_body/<name>[_<frame>].json, resourcepack/textures/item/mob_body/<name>.png
    resourcepack/sprites/equipment/mob_<id>{,_legs,_wings,_wolf}.yml, resourcepack/sprites/item/mob_body/<weapon>.yml (item id mob/<weapon>)
    resourcepack/items/mob_bodies_1.yml, resourcepack/equipment/mob_bodies_1.yml
    resourcepack/build/previews/mob_bodies/1/*.png

Band R (Rustwood) material language (§3.1): rust, copper (bronze ramp), dark wrought iron (steel.0-1), dark oak
(wood), one amber bulb accent (gold.4 / legendary.2). Band F (Fields): straw (parch), leather, moss, spruce, cheap red
cloth. Light from above; patterns are regular (no noise); one accent colour per body (§3.2).
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402
from mob_bodies_common import (SIDES, Body, Shell, flat, over, pts, ramp, shade)  # noqa: E402

ITEMS = ROOT / "resourcepack" / "items" / "mob_bodies_1.yml"
EQUIP = ROOT / "resourcepack" / "equipment" / "mob_bodies_1.yml"
WEAPON_SPRITES = ROOT / "resourcepack" / "sprites" / "item" / "mob_body"  # not item/mob: mob_visuals.py wipes that folder
PREV = mb.PREVIEWS / "1"

# ------------------------------------------------------------------------------------------ shared material painters
IRON = ["steel.0", "steel.1", "steel.2"]          # wrought-iron bark (dark, never the bright steel.3)
RUST = ["rust.0", "rust.1", "rust.2", "rust.3"]
AMBER = "legendary.2"                              # the one accent of band R bodies (amber bulb)
AMBER_HI = "legendary.3"


def bark(face, x, y, w, h, rust_cols=(1,), seed=0):
    """Wrought-iron bark: vertical grooves every 3 columns (brick-offset every 4 rows), rust blooms along fixed
    columns, lit top row on side faces, ringed cut on up faces."""
    if face == "up":
        return "steel.2" if (x + y + seed) % 3 else "steel.1"
    if face == "down":
        return "steel.0"
    if h >= 3 and y == 0:
        return "steel.2"
    band = (y // 4) % 2
    col = (x + seed + (0 if band == 0 else 1)) % 3
    if col == 0:
        return "ink.2"                              # groove
    if (x + seed) % 5 in rust_cols and (y + x) % 6 < 3:
        return "rust.2" if (y // 3) % 2 == 0 else "rust.1"   # rust bloom running down a ridge
    return "steel.1" if col == 1 else "steel.0"


def rings(base_dark, base_mid, base_lit):
    """Cut-branch / stump top: concentric rings around the centre (regular, no noise)."""
    def f(x, y, w, h):
        cx, cy = (w - 1) / 2, (h - 1) / 2
        r = max(abs(x - cx), abs(y - cy))
        if r >= max(cx, cy) - 0.01:
            return "steel.1"                         # bark rim
        return base_lit if int(r) % 2 == 0 else base_mid
    return f


# ============================================================================================ rusted_logger (S + P)
def rusted_logger_shell(ident="rusted_logger", veteran=False):
    s = Shell(ident, "Rusted logger (Rustwood, zombie): rust-stained canvas work coat, iron-bark scabs\n"
              "creeping over both shoulders, leather gloves and belt, patched canvas trousers, hobnail boots."
              + ("\nVeteran: verdigris blooming through the rust, a brass name plate on the chest (twenty years)." if veteran else ""))
    C = ["parch.1", "parch.2", "parch.3"]         # canvas dark / base / lit
    stain = lambda x, y: "rust.1" if (x * 2 + y) % 7 == 0 and y > 2 else None  # noqa: E731

    # --- coat body (humanoid, +1.0): canvas, centre placket with wooden toggles, belt, rust drip under the bark
    def coat_front(x, y, w, h):
        if y == 0:
            return "parch.3" if x not in (3, 4) else "parch.1"      # collar opening
        if y in (8, 9):                                               # belt
            if x in (3, 4):
                return "bronze.3" if y == 8 else "bronze.1"           # buckle
            return "leather.1" if y == 8 else "leather.0"
        if x == 4 and y < 8:
            return "parch.1"                                          # placket seam
        if x == 3 and y in (2, 5):
            return "wood.1"                                           # toggle
        if x <= 1 and y <= 3:
            return bark("north", x, y, 2, 4)                          # bark scab from the right shoulder
        if x <= 1 and 4 <= y <= 6 and (y - 4) <= 1 - x:
            return "rust.2" if x == 0 else "rust.1"                  # rust running out from under the scab
        if y >= 10:
            return "parch.1" if x % 3 == 0 else "parch.2"            # coat skirt with pleats
        if x in (6, 7) and y in (3, 4):
            return "parch.1" if y == 3 else "parch.2"                # chest pocket flap
        return "parch.2"
    s.face("humanoid", "body", "front", coat_front)

    def coat_back(x, y, w, h):
        if y in (8, 9):
            return "leather.1" if y == 8 else "leather.0"
        if y <= 4 and x >= 5:                                          # bark climbing over the right shoulder blade
            return bark("north", x, y, 3, 5, seed=1)
        if y <= 3 and x == 4:
            return "rust.1"
        if y >= 10:
            return "parch.1" if x % 3 == 0 else "parch.2"
        if x in (3, 4) and 1 <= y <= 7:
            return "parch.1" if x == 3 else "parch.2"                 # back seam
        return "parch.2"
    s.face("humanoid", "body", "back", coat_back)

    def coat_side(right):
        def f(x, y, w, h):
            if y in (8, 9):
                return "leather.1" if y == 8 else "leather.0"
            if right and y <= 5:
                return bark("east", x, y, w, 6, seed=2)
            if y == 0:
                return "parch.3"
            if y >= 10:
                return "parch.1" if x % 2 == 0 else "parch.2"
            return "parch.2" if x else "parch.1"
        return f
    s.face("humanoid", "body", "right", coat_side(True))
    s.face("humanoid", "body", "left", coat_side(False))
    s.face("humanoid", "body", "top", lambda x, y, w, h: "steel.2" if x <= 2 else "parch.3")
    s.face("humanoid", "body", "bottom", lambda x, y, w, h: "parch.1")

    # --- sleeves (both arms share the region): bark pauldron on the shoulder, rolled canvas, leather gloves
    def sleeve(face):
        def f(x, y, w, h):
            if y >= 9:                                                 # glove (3 rows) + cuff line
                return "leather.3" if y == 9 else ("leather.2" if y < 11 else "leather.1")
            if y == 8:
                return "parch.3"                                       # rolled cuff
            if y <= 2 and face in ("right", "front", "back"):
                return bark("east", x, y, w, 3, seed=3)                 # bark crusting the shoulder top
            if face == "right" and y in (3, 4) and x in (1, 2):
                return "rust.1"
            if face == "front" and x == 3 and 3 <= y <= 7:
                return "parch.1"                                       # sleeve seam
            return "parch.2"
        return f
    for face in ("right", "front", "left", "back"):
        s.face("humanoid", "arm", face, sleeve(face))
    s.face("humanoid", "arm", "top", lambda x, y, w, h: "steel.2" if (x + y) % 3 else "steel.1")
    s.face("humanoid", "arm", "bottom", lambda x, y, w, h: "leather.1")   # the hand (palm) - no green showing

    # --- boots (humanoid layer, legs region, +1.0): lower 4 rows, hobnail sole
    def boot(face):
        def f(x, y, w, h):
            if y < 8:
                return None
            if y == 8:
                return "leather.2"                                     # boot top
            if y == 11:
                return "ink.2" if face != "front" else "leather.0"     # sole
            if face == "front" and y in (9, 10) and x in (1, 2):
                return "ink.2" if y == 9 else "leather.1"              # lacing
            return "leather.2" if y < 10 else "leather.1"
        return f
    for face in ("right", "front", "left", "back"):
        s.face("humanoid", "leg", face, boot(face))
    s.face("humanoid", "leg", "bottom", lambda x, y, w, h: "ink.2")

    # --- trousers (humanoid_leggings): waist under the coat skirt, canvas legs with a leather knee patch
    def waist(face):
        def f(x, y, w, h):
            if y < 9:
                return None
            return "dye_ochre.2" if y == 9 else "dye_ochre.1"
        return f
    for face in ("right", "front", "left", "back"):
        s.face("humanoid_leggings", "body", face, waist(face))

    def trouser(face):
        def f(x, y, w, h):
            if face == "front" and 4 <= y <= 6 and 0 <= x <= 3:
                return "leather.2" if y == 4 else "leather.1"         # knee patch
            if face == "right" and y in (2, 3) and x in (1, 2):
                return "rust.1"                                        # rust hand-wipe on the thigh
            if y == 0:
                return "dye_ochre.2"
            if face == "front" and x == 3:
                return "dye_ochre.0"                                   # outer seam
            return "dye_ochre.1"
        return f
    for face in ("right", "front", "left", "back"):
        s.face("humanoid_leggings", "leg", face, trouser(face))
    s.face("humanoid_leggings", "leg", "top", lambda x, y, w, h: "dye_ochre.1")
    if veteran:
        for layer, g in s.grid.items():
            for row in g:
                for i, r in enumerate(row):
                    if r == "rust.1":
                        row[i] = "cyan.1"                               # verdigris bloom
                    elif r == "rust.2":
                        row[i] = "cyan.2"
        # brass name plate over the chest pocket (body front starts at u 20, v 20)
        g = s.grid["humanoid"]
        for x in (25, 26):
            g[23][x] = "bronze.3"
            g[24][x] = "bronze.1"
    return s


def logger_head(ident="rusted_logger_head", veteran=False):
    """Logger's buffalo-plaid earflap cap over an undead face half eaten by iron bark (amber eye in the crack).
    veteran: the bark covers the whole face, verdigris bloom, brass badge on the cap."""
    pal = mb.palette()
    b = Body(ident, pal, ("veteran logger head: face fully barked, verdigris" if veteran else
                         "rusted logger head: plaid earflap cap, half face iron bark, amber eye"), kind="head")
    b.pose("main")

    # face cube just outside the head (covers the zombie face completely)
    def face(f, x, y, w, h):
        if f == "up":
            return "hair_dark.1"
        if f == "down":
            return "ink.2"
        if f == "north":
            # wearer's right half (viewer's left on the north face) = skin, left half = bark
            barked = veteran or x >= 4
            if barked:
                if (x, y) in ((5, 4),):
                    return AMBER_HI
                if (x, y) in ((5, 3), (6, 4), (5, 5), (4, 4)) and not veteran:
                    return "ink.1"                                    # crack around the eye
                if veteran and (x, y) in ((2, 4), (5, 4)):
                    return AMBER if x == 2 else AMBER_HI
                if veteran and y in (4,) and x in (1, 3, 4, 6):
                    return "ink.1"
                if veteran and (x + y) % 5 == 0:
                    return "cyan.1"                                   # verdigris
                return bark("north", x, y, w, h, seed=0)
            # pale undead skin side
            if y in (3, 4) and x == 2:
                return "ink.1" if y == 4 else "ash.2"                 # sunken eye
            if y == 6 and 1 <= x <= 3:
                return "ash.1"                                        # grim mouth
            if y == 7:
                return "ash.2"                                        # stubble jaw
            if x == 3 and y == 5:
                return "ash.3"
            return "dye_slate.3" if y < 6 else "ash.3"
        if f == "east" and not veteran:                               # wearer's right side: hair under the cap
            return "hair_dark.2" if y < 5 else "ash.3"
        if veteran or f == "west":
            return bark(f, x, y, w, h, seed=1)
        return "hair_dark.1" if (x + y) % 3 else "hair_dark.2"
    b.box((3.75, 3.75, 3.75), (12.25, 12.25, 12.25), face, name="face")

    # cap crown: buffalo plaid (rust / ink 2-texel checks with a thin crossing line)
    def plaid(f, x, y, w, h):
        if f == "down":
            return None
        if f == "up":
            a, c = x % 3 == 1, y % 3 == 1
            return "ink.2" if a and c else ("rust.0" if a or c else ("rust.2" if (x // 3 + y // 3) % 2 else "rust.1"))
        if y == h - 1:
            return "ink.2"                                            # band
        if x % 3 == 1:
            return "ink.2" if y == 1 else "rust.0"                    # plaid: dark warp lines crossing a dark weft row
        if y == 1:
            return "rust.0"
        return "rust.2" if y == 0 else "rust.1"
    b.box((3.5, 11.5, 3.5), (12.5, 14.5, 12.5), plaid, name="crown")
    # turned-up fur brim at the front and the earflaps (grey-brown pile)
    fur = ramp("hair_brown", 1, 2, 3)

    def pile(f, x, y, w, h):
        if f == "up":
            return "hair_brown.3" if x % 2 == 0 else "hair_brown.2"
        if f == "down":
            return "hair_brown.0"
        if y == 0:
            return "hair_brown.3" if x % 2 == 0 else "hair_brown.2"
        return "hair_brown.1" if (x + y) % 3 == 0 else "hair_brown.2"
    b.box((3.25, 11, 3.0), (12.75, 13, 4.0), pile, name="brim")
    b.box((2.75, 6.5, 5.5), (3.75, 12, 10.5), pile, name="flap_r")
    b.box((12.25, 6.5, 5.5), (13.25, 12, 10.5), pile, name="flap_l")
    b.box((2.75, 5.5, 7), (3.5, 6.5, 9), flat("leather.1"), name="tie_r")
    b.box((12.5, 5.5, 7), (13.25, 6.5, 9), flat("leather.1"), name="tie_l")
    if veteran:
        b.box((7, 12, 3.25), (9, 13.5, 3.5), over(flat("bronze.3"), {"north": pts({(0, 0): "gold.4", (1, 1): "bronze.1"})}),
              name="badge")
    return b


def rusted_logger_bark():
    """P part on the right shoulder: an iron-bark lump with a broken branch stub, rust seeping out (asymmetry)."""
    b = Body("rusted_logger_bark", mb.palette(), "rusted logger: iron-bark growth with a broken branch on the right shoulder")
    b.pose("main")
    b.box((4, 0, 5), (12, 4, 11), lambda f, x, y, w, h: bark(f, x, y, w, h, seed=2), name="lump")
    b.box((5, 4, 6), (10, 6, 10), lambda f, x, y, w, h: bark(f, x, y, w, h, seed=0), name="lump_top")
    # broken branch stub angled up and back, with a ringed cut end
    cut = rings("wood.1", "wood.2", "wood.3")

    def stub(f, x, y, w, h):
        if f == "up":
            return cut(x, y, w, h)
        return bark(f, x, y, w, h, seed=1)
    b.box((6.5, 5, 7), (9, 11, 9.5), stub, rot=("z", -22.5, (7.75, 5, 8.25)), name="stub")
    b.box((8, 3, 10), (10.5, 5, 13), lambda f, x, y, w, h: bark(f, x, y, w, h, seed=2), rot=("x", 22.5, (9.25, 4, 10)),
          name="burl")
    return b


# ============================================================================================ cog_hound (W)
def cog_hound_coat(ident="cog_hound", soot=False):
    s = Shell(ident, "Logging-camp hound (Rustwood, wolf): rusted leather work cover over the shoulders and back,\n"
              "iron-studded collar, rust stains on the back, riveted iron brow plate" + (", soot-black smears." if soot else "."))
    T = mb.WOLF
    L = ["leather.0", "leather.1", "leather.2", "leather.3"]

    def blot(x, y):
        """rust stains on fixed spots of the back (not random), or soot for the variant"""
        if soot and (x + 2 * y) % 5 == 0:
            return "ink.2"
        if (x, y % 5) in ((1, 1), (2, 1), (1, 2), (4, 3), (4, 4), (3, 4)):
            return "rust.2" if y % 2 else "rust.1"
        return None

    # body box: back = top of the wolf (36, 20) 6x9, rows from the head end; sides (18, 20), (30, 20); belly (24, 20)
    def back(x, y, w, h):
        if x in (0, w - 1):
            return "bronze.2" if y % 2 == 0 else "leather.0"        # riveted edge
        r = blot(x, y)
        if r:
            return r
        return "leather.2" if (y % 3) else "leather.1"              # stitched panel lines across the back
    s.face("wolf_body", "body", "back", back, T)

    def flank(x, y, w, h):
        if x >= 4:                                                    # cover hangs 4 of 6 rows down the flank
            return None
        if x == 3:
            return "leather.0" if y % 2 else "bronze.1"              # hem with rivets
        r = blot(x + 1, y)
        return r or ("leather.2" if x == 0 else "leather.1")
    # side faces run along the body: x = height (0 = top edge next to the back), y = length (0 = head end)
    s.face("wolf_body", "body", "right", lambda x, y, w, h: flank(w - 1 - x, y, w, h), T)
    s.face("wolf_body", "body", "left", flank, T)
    s.face("wolf_body", "body", "bottom", lambda x, y, w, h: "leather.1" if y <= 1 else None, T)   # tail end lip

    # mane (shoulders): leather cape; collar across the front of the chest and the first row of every side
    def cape_top(x, y, w, h):
        if y == 0:
            return "steel.2" if x % 2 == 0 else "ink.2"              # collar studs (top of the neck)
        if y == 1:
            return "leather.0"
        return "leather.3" if y == 2 else ("leather.2" if (x + y) % 4 else "leather.1")
    s.face("wolf_body", "mane", "back", cape_top, T)

    def cape_side(x, y, w, h):
        # x = height across the side (0 = top), y = length (0 = front)
        if y == 0:
            return "steel.2" if x % 2 == 0 else "ink.2"
        if y == 1:
            return "leather.0"
        if x >= 5:
            return "leather.0" if x == 5 else None                   # cape hem, chest fur shows below
        return "leather.2" if x else "leather.3"
    s.face("wolf_body", "mane", "right", lambda x, y, w, h: cape_side(w - 1 - x, y, w, h), T)
    s.face("wolf_body", "mane", "left", cape_side, T)

    def chest(x, y, w, h):
        # front face of the shoulders (under the head): the collar band with a bronze ring
        if y in (0, 1) and (x, y) != (3, 1):
            return "steel.2" if (x % 2 == 0) == (y == 0) else "ink.2"
        if (x, y) in ((3, 1), (4, 1), (3, 2), (4, 2)):
            return "bronze.3" if y == 1 else "bronze.1"              # leash ring
        return None
    s.face("wolf_body", "mane", "top", chest, T)

    # head: riveted iron brow plate over the skull, cheek straps
    def brow(x, y, w, h):
        if y <= 2:
            return "steel.1" if x % 2 else "steel.2"
        if y == 3:
            return "steel.0"
        return None
    s.face("wolf_body", "head", "top", lambda x, y, w, h: "steel.2" if x % 3 else "steel.1", T)
    s.face("wolf_body", "head", "front", lambda x, y, w, h: ("steel.1" if y == 0 else None), T)
    s.face("wolf_body", "head", "right", lambda x, y, w, h: "leather.1" if y == 3 else ("steel.1" if y == 0 else None), T)
    s.face("wolf_body", "head", "left", lambda x, y, w, h: "leather.1" if y == 3 else ("steel.1" if y == 0 else None), T)
    s.face("wolf_body", "head", "back", lambda x, y, w, h: "steel.1" if y <= 1 else None, T)
    # leg wraps: leather band below the shoulder
    for face in ("right", "front", "left", "back"):
        s.face("wolf_body", "leg", face, lambda x, y, w, h: ("leather.1" if y == 1 else "leather.2") if 1 <= y <= 2 else None, T)
    return s


# ============================================================================================ rust_golem (R)
def rust_golem():
    """A golem that passes for an old iron-oak: hunched trunk, two lopped branches on the shoulders, root arms to the
    ground, one amber bulb eye in a chest crack. Final size ~2 blocks (iron golem x0.75): model 1 unit = 1/16 block."""
    b = Body("rust_golem", mb.palette(), "rust golem: hunched iron-oak trunk, lopped branches, root arms, amber chest bulb", tex=128)
    for name, swing, arms in (("main", 0, 0), ("a", 22.5, -22.5), ("b", -22.5, 22.5), ("atk", 0, None)):
        b.pose(name)
        # root legs (stumps) with flared feet
        for i, (x0, ph) in enumerate(((3, 1), (9, -1))):
            ang = swing * ph
            b.box((x0, 1.5, 6), (x0 + 4, 8, 10.5), lambda f, x, y, w, h: bark(f, x, y, w, h, seed=i),
                  rot=("x", ang, (x0 + 2, 8, 8.25)), name=f"leg{i}", key="leg")
            b.box((x0 - 0.5, 0, 5), (x0 + 4.5, 2, 11.5), lambda f, x, y, w, h: bark(f, x, y, w, h, seed=i + 1)
                  if f != "up" else "steel.1", rot=("x", ang, (x0 + 2, 8, 8.25)), name=f"foot{i}", key="foot")
        # lower trunk
        b.box((3, 8, 5), (13, 19, 12), lambda f, x, y, w, h: bark(f, x, y, w, h, seed=0), name="trunk", key="trunk")
        # upper trunk hunched forward
        def chest(f, x, y, w, h):
            if f == "north":
                if x in (5, 6) and 2 <= y <= 8:
                    return "ink.1"                                  # the chest crack
                if x in (4, 7) and 3 <= y <= 7:
                    return "rust.2" if y % 2 else "rust.1"         # rust weeping from the crack
            return bark(f, x, y, w, h, seed=2)
        b.box((2, 18, 4), (14, 28, 12), chest, rot=("x", -22.5, (8, 18, 8)), name="chest", key="chest")
        # amber bulb inside the crack
        b.box((6.75, 22.5, 3.6), (8.25, 24, 4.6), over(flat(AMBER), {"north": pts({(0, 0): AMBER_HI})}),
              rot=("x", -22.5, (8, 18, 8)), glow=15, name="bulb", key="bulb")
        # stump head: a sawn-off crown with growth rings, knot
        cut = rings("wood.1", "wood.2", "wood.3")
        b.box((4.5, 27, 3), (11.5, 30, 9), lambda f, x, y, w, h: cut(x, y, w, h) if f == "up" else bark(f, x, y, w, h, seed=1),
              rot=("x", -22.5, (8, 18, 8)), name="crown", key="crown")
        # lopped branches on both shoulders (angled out and up), ringed cut ends
        for side, (x0, ang) in enumerate(((0.5, 22.5), (12.5, -22.5))):
            b.box((x0, 24, 6), (x0 + 3, 31, 9), lambda f, x, y, w, h: cut(x, y, w, h) if f == "up" else bark(f, x, y, w, h, seed=side),
                  rot=("z", ang, (x0 + 1.5, 24, 7.5)), name=f"branch{side}", key="branch")
        # root arms: hanging from the shoulders to the ground, splayed root fingers
        for side, x0 in enumerate((-1.5, 13.5)):
            a = arms if arms is not None else 45                     # +x rotation swings a hanging arm forward
            if arms is not None and side == 1:
                a = -arms
            piv = (x0 + 2, 25, 8)
            b.box((x0, 12, 6), (x0 + 4, 25, 10), lambda f, x, y, w, h: bark(f, x, y, w, h, seed=side + 2),
                  rot=("x", a, piv), name=f"arm{side}", key="arm")
            b.box((x0 - 0.5, 3, 5.5), (x0 + 4.5, 12, 10.5), lambda f, x, y, w, h: bark(f, x, y, w, h, seed=side),
                  rot=("x", a, piv), name=f"fore{side}", key="fore")
            for k, (dx, dz) in enumerate(((-0.5, 5.0), (1.5, 4.5), (3.5, 5.0))):
                b.box((x0 + dx, 0.5, dz), (x0 + dx + 1.5, 3, dz + 1.5), flat("steel.0"),
                      rot=("x", a, piv), name=f"root{side}{k}", key="root")
    return b


# ============================================================================================ old_ram (P)
def curls(f, x, y, w, h):
    """Curly fleece: 3x3 curl bumps in offset rows (lit crown, mid body, shaded underside), light from above."""
    if f == "down":
        return "parch.2"
    cx, cy = (x + (y // 3) % 2 * 1) % 3, y % 3
    if f == "up":
        return "parch.5" if (cx, cy) == (1, 1) else ("parch.3" if (cx, cy) == (2, 2) else "parch.4")
    if h >= 3 and y == h - 1:
        return "parch.2" if cx != 1 else "parch.3"                # shaded hem
    if cy == 0:
        return "parch.5" if cx == 1 else "parch.4"
    if cy == 2:
        return "parch.3" if cx != 1 else "parch.2"
    return "parch.4"


def old_ram_fleece():
    """Thick cream fleece blanket over the goat's back (model y 0 = 12 px above the goat's feet, front at z 0), with a
    ruff over the shoulders."""
    b = Body("old_ram_fleece", mb.palette(), "old ram: thick cream curly fleece over back and shoulders")
    b.pose("main")
    b.box((2, 0, 1), (14, 7, 18), curls, name="back")
    b.box((2.5, 3, -1.5), (13.5, 9, 6), curls, name="ruff")
    b.box((3, 7, 9), (13, 8, 16), curls, name="crown")              # thicker crown along the spine
    b.box((5.5, 1, 18), (10.5, 5, 20), curls, name="rump")          # tail tuft
    return b


def old_ram_horns():
    """Heavy curled ivory ram horns rising from the crown (model y 9 = top of the goat's skull), sweeping back, down
    past the cheeks and forward again; the left horn is split by a deep crack with a small bell chime caught in it."""
    b = Body("old_ram_horns", mb.palette(), "old ram: big curled ivory horns, cracked left horn with a tiny bell chime")
    b.pose("main")

    def horn(cracked):
        def f(face, x, y, w, h):
            if face == "down":
                return "parch.1"
            if cracked and face in ("north", "south", "west", "east", "up") and x == w // 2:
                return "ink.2" if face != "up" else "ink.1"           # the crack runs the whole horn
            if face == "up":
                return "parch.4" if y % 2 == 0 else "parch.3"
            # ridged growth rings across the horn, lit top edge
            if y == 0 and h >= 3:
                return "parch.4"
            return "parch.3" if (x + y) % 2 == 0 and y % 2 == 1 else "parch.2" if y % 2 == 1 else "parch.3"
        return f

    # segments of the right horn (model +X = the body's right: item displays turn the model 180 degrees), mirrored
    segs = [  # (from, to): root -> sweep back/out -> down -> forward -> tip
        ((9.0, 8.5, 6.5), (12.0, 12.0, 10.0)),
        ((11.0, 9.5, 9.0), (14.5, 13.0, 13.0)),
        ((12.0, 5.0, 10.0), (15.5, 10.5, 13.5)),
        ((12.0, 2.5, 6.5), (15.5, 6.0, 11.0)),
        ((12.5, 3.0, 3.5), (15.0, 5.5, 7.0)),
        ((12.75, 4.5, 2.5), (14.75, 6.5, 4.0)),
    ]
    for side in (0, 1):
        for i, (fr, to) in enumerate(segs):
            paint = horn(cracked=side == 1 and i in (1, 2))          # side 1 = model -X = the ram's left
            if side == 1:                                            # mirror across x = 8
                fr, to = (16 - to[0], fr[1], fr[2]), (16 - fr[0], to[1], to[2])
            b.box(fr, to, paint, name=f"horn{side}_{i}", key=f"horn{side}_{i}")
    # the chime caught in the cracked horn: a short cord and a small gold bell below the curl
    b.box((2.0, 1.0, 11.25), (2.5, 2.5, 11.75), flat("ink.2"), name="cord")
    b.box((1.25, -1.0, 10.5), (3.25, 1.0, 12.5), over(shade(["gold.2", "gold.3", "gold.4"]), {
        "north": pts({(0, 1): "gold.1", (1, 1): "gold.1"})}), name="bell")
    return b


# ============================================================================================ hand models (2D)
WEAPONS = {
    "rust_felling_axe": (
        "Rusted logger's single-bit felling axe: narrow wedge head of pitted dark iron with a bright honed bit, rust\n"
        "running from the eye, long hickory haft with a leather grip wrap and a flared knob. Carrier iron_axe.",
        {"o": "ink.1", "A": "steel.3", "B": "steel.2", "C": "steel.1", "D": "steel.0", "R": "rust.1", "r": "rust.2",
         "w": "wood.3", "W": "wood.2", "X": "wood.1", "L": "leather.2", "l": "leather.1"},
        [
            "......oo........",
            ".....oAAo.......",
            "....oABCDo......",
            "....oABrCDooo...",
            "...oABBRDowWo...",
            "...oABCDowWXo...",
            "....oAoDowXo....",
            ".....o.owWXo....",
            "......owWXo.....",
            ".....owWXo......",
            "....owWXo.......",
            "...olLXo........",
            "..olLlo.........",
            ".owWXo..........",
            "owWXo...........",
            ".ooo............",
        ]),
}


def all_weapons():
    import mob_bodies_1_shells as sh
    return {**WEAPONS, "scarecrow_pitchfork": sh.pitchfork_rows(), **sh.longbow_frames()}


def write_weapons():
    WEAPON_SPRITES.mkdir(parents=True, exist_ok=True)
    for name, (note, keys, rows) in all_weapons().items():
        used = sorted({c for r in rows for c in r if c != "."})
        lines = [f"# mob/{name} - " + note.splitlines()[0], *[f"# {l}" for l in note.splitlines()[1:]],
                 "# Generated by tools/pack/art/mob_bodies_1.py (hand-drawn rows); edit there and re-run.", "keys:"]
        lines += [f'  "{k}": {keys[k]}' for k in used]
        lines.append("pixels: |")
        lines += ["  " + r for r in rows]
        (WEAPON_SPRITES / f"{name}.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")


# ============================================================================================ main
def bodies():
    import mob_bodies_1_bandits as bd
    import mob_bodies_1_rigs as rigs
    import mob_bodies_1_shells as sh
    return [rusted_logger_bark(), rust_golem(), old_ram_fleece(), old_ram_horns()] + rigs.rigs() + sh.parts() + bd.parts()


def heads():
    import mob_bodies_1_bandits as bd
    import mob_bodies_1_shells as sh
    return {"rusted_logger": logger_head(), "logger_veteran": logger_head("logger_veteran_head", veteran=True),
            **sh.heads(), **bd.heads()}


def shells():
    import mob_bodies_1_shells as sh
    return [rusted_logger_shell(), rusted_logger_shell("logger_veteran", veteran=True), cog_hound_coat(),
            cog_hound_coat("cog_hound_soot", soot=True)] + sh.shells()


HEADER = """Mob bodies batch 1 (docs/modules/mob_bodies.md §5.1-5.2): 3D rig parts, 3D heads and new hand models.
Written by tools/pack/art/mob_bodies_1.py: edit there. Every face has tintindex 0 and the tint below, so the rig can
turn a hidden-base body red while it is hurt (custom_model_data colour; default white = untinted)."""

EQUIP_HEADER = """Mob shells batch 1 (docs/modules/mob_bodies.md §4.1): equipment assets resona:mob_<id> worn by content mobs
(equipment.<slot>.asset). Sprites resourcepack/sprites/equipment/mob_<id>*.yml, written by tools/pack/art/mob_bodies_1.py."""


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--no-preview", action="store_true")
    a = ap.parse_args(argv)
    bs = bodies()
    hs = heads()
    ss = shells()
    pal = mb.palette()
    if a.check:
        print(f"OK (check): {len(bs)} bodies, {len(hs)} heads, {len(ss)} shells")
        return 0
    all_bodies = bs + list(hs.values())
    mb.write_bodies(all_bodies, ITEMS, HEADER)
    # hand models: flat handheld sprites appended to the same declaration
    write_weapons()
    with ITEMS.open("a", encoding="utf-8") as f:
        for name in all_weapons():
            if name.startswith("rust_longbow"):
                continue
            f.write(f"  mob/{name}: {{type: handheld, texture: {{sprite: item/mob_body/{name}}}}}\n")
        f.write("  mob/rust_longbow:\n    type: bow\n    texture: {sprite: item/mob_body/rust_longbow}\n    pulling:\n"
                + "".join(f"      - {{sprite: item/mob_body/rust_longbow_pulling_{i}}}\n" for i in range(3)))
    mb.write_shells(ss, EQUIP, EQUIP_HEADER)
    if not a.no_preview:
        for old in PREV.glob("bodies*.png"):
            old.unlink()
        for i in range(0, len(bs), 4):
            mb.body_sheet(bs[i:i + 4], PREV / f"bodies_{i // 4 + 1}.png")
        mb.body_sheet(list(hs.values()), PREV / "heads.png", scale=14, size=(200, 200))
        mb.humanoid_sheet([s for s in ss if "humanoid" in s.grid], pal, hs, PREV / "shells.png")
        mb.wolf_sheet([s for s in ss if "wolf_body" in s.grid], pal, PREV / "coats.png")
    print(f"wrote {len(all_bodies)} models, {len(ss)} shells, {len(all_weapons())} hand sprites")
    return 0


if __name__ == "__main__":
    sys.exit(main())
