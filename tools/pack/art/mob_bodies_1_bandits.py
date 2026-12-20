"""Mob bodies batch 1: the Fields bandits on piglin_brute bases (docs/modules/mob_bodies.md §4.5 swap, approved
2026-12-19): 3D heads plus display parts over the swap shells (mob_bodies_swap.py). Heads carry wide side flaps
that bury the piglin ears and a wide nose box that buries the snout. Imported by mob_bodies_1.py (run that).

Illager head (8 x 10 x 8 texels): in head-model space x 4..12, y 4..14, z 4..12, face = north (z = 4); the nose is
x 7..9, y 3..7, z 2..4. A face that stays visible (duelist, Bran) is painted on the model, so the vindicator's own
grey face never shows through a seam. Band F (Fields) palette: leather, straw (parch), moss, spruce (wood), cheap red
cloth; one accent per body (§3.2).
"""
from __future__ import annotations

import mob_bodies_common as mb
from mob_bodies_common import Body, flat, over, pts, shade

SKIN = ["skin_a.1", "skin_a.2"]                    # human skin: shade, base (no illager grey after the swap)
LEATHER = ["leather.0", "leather.1", "leather.2"]
CLOTH = ["cloth.0", "cloth.1", "cloth.2"]           # the Fields bandits' faded red
MASK = ["dye_linen.0", "dye_linen.1", "dye_linen.2"]  # dusty linen nose cloth
FUR = ["hair_grey.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"]


def pal():
    return mb.palette()


def lit_side(ramp):
    """Side-face shading (ART.md §3): top row lit, bottom row dark, the rest the base tone."""
    dark, base, hi = ramp[0], ramp[1], ramp[2]

    def f(face, x, y, w, h):
        if face == "up":
            return hi
        if face == "down":
            return dark
        if y == 0:
            return hi
        if y == h - 1 and h > 2:
            return dark
        return base
    return f


def eye_row(x, w, pupil="dye_moss.0"):
    """Illager eyes on an 8-wide face row: white then the dark iris toward the nose (x 1-2 and 5-6)."""
    if x in (1, 6):
        return "parch.5"
    if x in (2, 5):
        return pupil
    return SKIN[1]


def nose(b, paint, rot=None):
    """Cover the piglin snout (z 3..4, y 4..8) with a wider human nose box."""
    b.box((5.7, 2.8, 1.8), (10.3, 7.6, 4.0), paint, faces=("north", "east", "west", "down", "up"), rot=rot, name="nose")


def ear_flaps(b, paint):
    """Wide side flaps burying the piglin ears (x -0.6..3.5 / 12.5..16.6, y 5.2..10, z 6..10)."""
    b.box((-0.8, 4.8, 5.4), (3.8, 10.8, 10.6), paint, name="ear_flap_l", key="ear_flap")
    b.box((12.2, 4.8, 5.4), (16.8, 10.8, 10.6), paint, name="ear_flap_r", key="ear_flap")


def scarf_tails(b, z=12.25, y_top=10.5, ramp=CLOTH):
    """Red knot at the back of the head with two short tails hanging down (the Fields bandit mark)."""
    b.box((6.9, y_top - 1.5, z), (9.1, y_top, z + 0.9), shade(ramp), name="knot")
    b.box((6.6, y_top - 6.5, z + 0.3), (7.6, y_top - 1.2, z + 0.8),
          over(flat(ramp[1]), {"north": lambda x, y, w, h: ramp[0] if y == h - 1 else None}),
          rot=("x", 22.5, (7.1, y_top - 1.2, z + 0.55)), name="tail_l")
    b.box((8.4, y_top - 5.5, z + 0.3), (9.4, y_top - 1.2, z + 0.8),
          over(flat(ramp[1]), {"north": lambda x, y, w, h: ramp[0] if y == h - 1 else None}),
          rot=("x", 22.5, (8.9, y_top - 1.2, z + 0.55)), name="tail_r")


# ============================================================================================ field_bandit
def field_bandit_head():
    """Leather hood with a dusty linen nose cloth: only the eyes show. The red knot sits at the back of the head."""
    b = Body("field_bandit_head", pal(), "field bandit head: leather hood, dusty linen nose cloth (eyes only), red knot behind",
             kind="head")
    b.pose("main")
    L = LEATHER

    def hood(f, x, y, w, h):
        if f == "north":
            if y <= 2:
                return L[2] if y == 0 else L[1]                         # hood brow
            if y == 3:
                return L[0] if x in (0, w - 1) else SKIN[0]             # shadowed brow under the hood
            if y == 4:
                return L[0] if x in (0, w - 1) else eye_row(x, w)
            # nose cloth over the lower face: folds every other row, darker under the chin
            if x in (0, w - 1):
                return L[1]
            return MASK[0] if y == h - 1 else (MASK[2] if y == 5 else MASK[1])
        if f == "down":
            return L[0]
        if f == "up":
            return L[2] if (x + y) % 3 else L[1]
        # sides and back: stitched seam down the middle of the back, lit top row
        if f == "south" and x == w // 2 and 1 <= y <= h - 2:
            return L[0]
        if y == 0:
            return L[2]
        if y == h - 1:
            return L[0]
        return L[1]
    b.box((3.75, 3.75, 3.75), (12.25, 14.25, 12.25), hood, name="hood")
    # cloth drape hanging below the chin in front (silhouette: a masked face, not a bare chin)
    b.box((4.0, 2.5, 3.35), (12.0, 4.5, 3.75), over(flat(MASK[1]), {
        "north": lambda x, y, w, h: MASK[0] if y == h - 1 and x % 2 == 0 else None}), name="drape")
    nose(b, lambda f, x, y, w, h: MASK[2] if f == "up" else (MASK[0] if f == "down" else MASK[1]))
    # hood crown fold (a soft point toward the back)
    b.box((5.0, 14.25, 6.0), (11.0, 15.0, 12.0), lit_side(L), name="crown")
    ear_flaps(b, lit_side(L))
    scarf_tails(b)
    return b


# ============================================================================================ bandit_captain
def bandit_captain_head():
    """Wide-brimmed leather hat with a long feather sweeping back, gold buckle on the band (the elite gold touch), the
    same nose cloth as his men, a bone whistle on a cord under the chin."""
    b = Body("bandit_captain_head", pal(), "bandit captain head: feathered wide hat, gold buckle, nose cloth, bone whistle",
             kind="head")
    b.pose("main")
    L = LEATHER

    def face(f, x, y, w, h):
        if f == "north":
            if y <= 1:
                return SKIN[0]                                          # shadow under the brim
            if y == 2:
                return "hair_brown.1" if x in (1, 2, 5, 6) else SKIN[1]  # brows
            if y == 3:
                return eye_row(x, w)
            if y == 4:
                return SKIN[1] if 2 < x < 5 else MASK[2]
            return MASK[0] if y == h - 1 else MASK[1]
        if f == "down":
            return MASK[0]
        if y >= 4:
            return MASK[1] if f != "south" else "hair_brown.1"
        return "hair_brown.1" if y >= 1 else SKIN[0]                    # hair under the hat at the sides and back
    b.box((3.75, 3.75, 3.75), (12.25, 13.75, 12.25), face, name="face")
    nose(b, lambda f, x, y, w, h: MASK[2] if f == "up" else MASK[1])
    b.box((4.0, 2.75, 3.35), (12.0, 4.25, 3.75), flat(MASK[0]), name="drape")
    hat = lit_side(L)
    b.box((4.25, 13.5, 4.25), (11.75, 17.5, 11.75), over(hat, {
        "up": lambda x, y, w, h: L[1] if x == w // 2 else None}), name="crown")        # creased crown
    b.box((4.15, 13.5, 4.15), (11.85, 14.5, 11.85), flat("leather.3"), name="band")
    b.box((6.9, 13.4, 3.95), (9.1, 14.6, 4.2), over(flat("gold.3"), {"north": pts({(1, 0): "gold.4"})}), name="buckle")
    brim = over(flat(L[1]), {"up": lambda x, y, w, h: L[2] if min(x, y, w - 1 - x, h - 1 - y) == 0 else None,
                             "down": lambda x, y, w, h: L[0]})
    b.box((0.5, 13.25, 2.5), (15.5, 14.0, 14.5), brim, name="brim")
    b.box((0.5, 13.25, 0.5), (15.5, 14.0, 2.5), brim, rot=("x", 22.5, (8, 13.6, 2.5)), name="brim_front")   # snap-brim
    # feather: tucked in the band on the left, sweeping up and back
    feather = over(flat(FUR[3]), {s: (lambda x, y, w, h: "cloth.2" if y >= h - 2 else (FUR[2] if x == 0 else None))
                                  for s in ("north", "south", "east", "west")})
    b.box((11.7, 14.0, 8.0), (12.4, 21.5, 9.2), feather, rot=("x", -45, (12.05, 14.0, 8.6)), name="feather")
    b.box((11.6, 14.0, 7.6), (12.5, 15.5, 9.6), flat(FUR[2]), name="quill")
    # bone whistle on a cord under the chin
    b.box((7.6, 1.0, 3.2), (8.4, 2.75, 3.6), flat("leather.0"), name="cord")
    b.box((7.3, 0.0, 2.6), (8.7, 1.2, 4.0), over(flat("parch.4"), {"down": lambda x, y, w, h: "parch.2"}), name="whistle")
    ear_flaps(b, over(flat("hair_brown.1"), {"north": lambda x, y, w, h: MASK[1] if y >= h - 3 else None}))
    return b


# ============================================================================================ bandit_duelist
def bandit_duelist_head():
    """Flat moss cap with a short bill; the face is bare: a diagonal scar from the right brow across the nose bridge to
    the left cheek (the duel he lost an arm in)."""
    b = Body("bandit_duelist_head", pal(), "bandit duelist head: flat moss cap, bare face with a diagonal scar", kind="head")
    b.pose("main")
    scar = {(1, 2), (2, 3), (3, 4), (4, 5), (5, 6), (6, 7)}

    def face(f, x, y, w, h):
        if f == "north":
            if (x, y) in scar:
                return "cloth.3" if y < 4 else "cloth.2"                # pale pink scar (lit on top)
            if y == 0:
                return "hair_dark.2"
            if y == 2:
                return "hair_dark.1" if x in (1, 2, 5, 6) else SKIN[1]   # heavy brows
            if y == 3:
                return eye_row(x, w)
            if y >= h - 2:
                return SKIN[0] if (x + y) % 2 == 0 else SKIN[1]        # stubble on the chin
            return SKIN[1]
        if f == "down":
            return SKIN[0]
        if f == "up":
            return "hair_dark.1"
        if y <= 2 or f == "south":
            return "hair_dark.1" if y < h - 3 else SKIN[0]              # hair at the back, neck skin
        return SKIN[1] if y >= 3 else "hair_dark.1"
    b.box((3.75, 3.75, 3.75), (12.25, 13.75, 12.25), face, name="face")
    nose(b, lambda f, x, y, w, h: "cloth.3" if (f == "north" and y == 1) else (SKIN[0] if f == "down" else SKIN[1]))
    M = ["dye_moss.0", "dye_moss.1", "dye_moss.2", "dye_moss.3"]
    cap = over(lit_side(M), {"up": lambda x, y, w, h: M[1] if x in (2, w - 3) else M[2]})
    b.box((3.5, 13.25, 3.75), (12.5, 15.25, 12.75), cap, name="cap")
    b.box((4.0, 15.25, 4.5), (12.0, 15.75, 12.5), flat(M[2]), name="cap_top")       # soft crown sagging forward
    b.box((4.25, 13.25, 1.25), (11.75, 13.9, 3.75), over(flat(M[1]), {"down": lambda x, y, w, h: M[0]}),
          rot=("x", 22.5, (8, 13.5, 3.75)), name="bill")
    b.box((7.5, 15.75, 7.5), (8.5, 16.25, 8.5), flat("leather.1"), name="button")
    ear_flaps(b, over(flat("hair_dark.1"), {"north": lambda x, y, w, h: SKIN[1] if y >= h - 2 else None}))
    return b


# ============================================================================================ bandit_king_bran
def bran_head():
    """Bran shows his face, unlike his men: a broken, crooked nose, a short brown beard, a red bandana knotted over
    the head with the tails behind."""
    b = Body("bran_head", pal(), "Bran head: crooked broken nose, short beard, red bandana knotted behind", kind="head")
    b.pose("main")
    HB = ["hair_brown.0", "hair_brown.1", "hair_brown.2", "hair_brown.3"]

    def face(f, x, y, w, h):
        if f == "north":
            if y <= 1:
                return CLOTH[2] if y == 0 else CLOTH[1]                 # bandana brow
            if y == 2:
                return HB[1] if x in (1, 2, 5, 6) else SKIN[1]          # brows
            if y == 3:
                if x == 6:
                    return "dye_slate.1"                                # old black eye on his left
                return eye_row(x, w)
            if y == 4:
                return SKIN[0] if x in (1, 6) else SKIN[1]
            if y == 5:
                return HB[2] if x in (1, 2, 5, 6) else SKIN[1]          # moustache
            if y == 6:
                return "ink.3" if 2 < x < 5 else HB[1]                  # mouth in the beard
            return HB[1] if (x + y) % 2 else HB[2]                      # short beard
        if f == "down":
            return HB[0]
        if f == "up":
            return CLOTH[2] if (x + y) % 2 else CLOTH[1]
        if y <= 2:
            return CLOTH[2] if y == 0 else CLOTH[1]
        if y >= 5 and f != "south":
            return HB[1]                                                # sideburns into the beard
        return HB[0] if f == "south" else SKIN[1]
    b.box((3.75, 3.75, 3.75), (12.25, 13.75, 12.25), face, name="face")
    # bandana cap over the crown
    b.box((3.6, 11.5, 3.6), (12.4, 14.25, 12.4), over(lit_side(CLOTH), {
        "north": lambda x, y, w, h: "parch.4" if (x + y) % 4 == 0 and y > 0 else None,   # faded white dots
        "east": lambda x, y, w, h: "parch.4" if (x + y) % 4 == 0 and y > 0 else None,
        "west": lambda x, y, w, h: "parch.4" if (x + y) % 4 == 0 and y > 0 else None}), name="bandana")
    scarf_tails(b, z=12.3, y_top=12.5)
    # broken nose: the vanilla nose covered by a crooked, bumped one
    skin_nose = lambda f, x, y, w, h: (SKIN[0] if f in ("down", "west") else  # noqa: E731
                                       ("dye_slate.1" if f == "north" and y == 1 else SKIN[1]))
    nose(b, skin_nose, rot=("z", -22.5, (8, 7.2, 3)))
    b.box((7.2, 5.6, 1.6), (8.8, 6.4, 2.0), flat(SKIN[0]), name="nose_bump")
    ear_flaps(b, over(flat(HB[1]), {"north": lambda x, y, w, h: SKIN[1] if y >= h - 3 else None}))
    return b


def bran_frame():
    """Porter's A-frame on Bran's back (P): two spruce poles, three crossbars, a stolen strongbox lashed on, shoulder
    straps, and a red rag flag on a tall pole: the boss silhouette at 16 blocks (accent: the flag).
    Model point (8, 8, 8) sits on the content `at` (mid-back); +Z is behind the body."""
    b = Body("bran_frame", pal(), "Bran frame: porter's A-frame, stolen strongbox, red rag flag on a tall pole", tex=128)
    b.pose("main")
    W = ["wood.0", "wood.1", "wood.2", "wood.3"]
    pole = over(lit_side(W), {s: (lambda x, y, w, h: W[0] if y % 7 == 6 else None) for s in ("north", "south", "east", "west")})
    b.box((2.5, -1.0, 7.4), (4.0, 22.0, 8.9), pole, name="pole_r")
    b.box((12.0, -1.0, 7.4), (13.5, 22.0, 8.9), pole, name="pole_l")
    for i, y in enumerate((1.0, 10.0, 19.0)):
        b.box((4.0, y, 7.6), (12.0, y + 1.25, 8.7), lit_side(W), name=f"bar{i}", key="bar")
    # strongbox: dark planks, iron corner straps, a copper lock (the loot)
    def box(f, x, y, w, h):
        if f == "up":
            return W[2] if y % 3 else W[1]
        if f == "down":
            return W[0]
        if x in (0, w - 1) or y in (0, h - 1):
            return "steel.1" if not (y == 0) else "steel.2"            # iron edging
        if f == "south" and x == w // 2 and h // 2 - 1 <= y <= h // 2:
            return "bronze.3" if y == h // 2 - 1 else "bronze.1"       # lock plate
        return W[1] if (y // 2) % 2 == 0 else W[0]                      # planks
    b.box((3.5, 3.0, 8.9), (12.5, 11.5, 15.5), box, name="strongbox")
    # lashing rope around the box
    b.box((3.3, 7.0, 8.8), (12.7, 7.75, 15.7), flat("parch.2"), faces=("south", "east", "west", "up"), name="rope")
    # shoulder straps running forward over the shoulders
    for x0, nm in ((4.25, "strap_r"), (10.25, "strap_l")):
        b.box((x0, 14.5, 1.5), (x0 + 1.5, 15.5, 7.4), over(flat("leather.1"), {"up": lambda x, y, w, h: "leather.2"}), name=nm)
    # flag pole lashed to the left pole, red rag flag (frayed tail, one tear)
    b.box((13.5, 14.0, 7.6), (14.5, 31.5, 8.6), lit_side(W), name="flag_pole")
    b.box((13.1, 31.0, 7.2), (14.9, 31.9, 9.0), flat("bronze.2"), name="finial")

    def rag(f, x, y, w, h):
        if f in ("up", "down"):
            return CLOTH[0]
        if x >= w - 2 and y % 2 == 1:
            return None                                                 # frayed tail
        if x == w - 4 and 2 <= y <= 3:
            return None                                                 # tear
        if y == 0:
            return CLOTH[2]
        return "hp.1" if (x + y) % 5 else CLOTH[1]
    b.box((14.5, 23.5, 7.85), (23.5, 30.5, 8.35), rag, name="flag")
    return b


# ============================================================================================ captain mantle (P)
def bandit_captain_mantle():
    """The captain's grey wolf-pelt mantle over the shoulders (bigger than his men's leather capelet = the elite's one
    larger mass), the wolf's head lying on the right shoulder, the red scarf knotted in front, two tails behind."""
    b = Body("bandit_captain_mantle", pal(), "bandit captain mantle: grey wolf pelt over the shoulders, wolf head on the right shoulder, red scarf", tex=128)
    b.pose("main")

    def pelt(f, x, y, w, h):
        if f == "up":
            return FUR[2] if (x + y) % 3 else FUR[3]
        if f == "down":
            return FUR[0]
        if y == h - 1:
            return FUR[1] if x % 2 else None                            # ragged fur hem
        if y == 0:
            return FUR[3]
        return FUR[2] if (x // 2 + y) % 3 else FUR[1]
    b.box((1.0, 6.0, 3.5), (15.0, 10.5, 12.5), pelt, name="pelt")
    b.box((2.0, 1.5, 11.0), (14.0, 7.0, 12.5), pelt, name="pelt_back")          # hangs down the back
    # wolf head on the right shoulder: snout forward, ears up
    head = over(lit_side(FUR), {"north": pts({(1, 1): "ink.1", (3, 1): "ink.1"})})
    b.box((0.5, 9.5, 4.0), (5.0, 12.5, 8.5), head, name="wolf_head")
    b.box((1.5, 9.5, 2.0), (4.0, 11.25, 4.0), over(flat(FUR[2]), {"north": pts({(1, 0): "ink.1"})}), name="wolf_snout")
    b.box((0.75, 12.5, 6.5), (1.75, 13.75, 7.5), flat(FUR[1]), name="ear_r", key="ear")
    b.box((3.75, 12.5, 6.5), (4.75, 13.75, 7.5), flat(FUR[1]), name="ear_l", key="ear")
    b.box((4.5, 9.5, 4.5), (11.5, 11.0, 11.5), shade(CLOTH), name="scarf")
    b.box((7.0, 8.0, 3.2), (9.0, 10.0, 3.8), flat(CLOTH[2]), name="knot")
    return b


def heads():
    return {"field_bandit": field_bandit_head(), "bandit_captain": bandit_captain_head(),
            "bandit_duelist": bandit_duelist_head(), "bandit_king_bran": bran_head()}


def parts():
    return [bran_frame(), bandit_captain_mantle()]
