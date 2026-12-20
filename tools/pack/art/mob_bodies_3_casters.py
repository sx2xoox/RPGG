"""Mob bodies batch 3: the four casters of the Ashen Mire and the Hollow Deep (docs/modules/mob_bodies.md §5.5-5.6,
§6.5) - the witches ``mire_witch`` and ``bog_matron_hessa`` (vanilla witch) and the evokers ``abyss_priest`` and
``abyss_hierarch``. Imported by mob_bodies_3.py (run that).

Base swap approved 2026-12-19 (§4.5): casters ride zombie_villager bases with swap shells
(mob_bodies_swap.py) under the robe/dress parts; the witch neck parts now carry painted custom faces so no
zombie-villager face shows.
  evokers  3D head (head slot; IllagerRenderer draws it) + robe part over the vanilla illager body (the cult robe
           grammar of mob_bodies_4_cult.robe, so the deep sect and the belfry cult read as one order) + a hand model
           (shown while casting).
  witches  The witch draws no head item and no armor, so everything is a display part. Its body is the villager
           model at 0.9375 (same proportions as the illager, so the cult robe fits it): a dress part over the robe and
           the folded arms, and a neck part (rig ``neck`` pivot) that turns with the head and buries the vanilla hat.
           The witch's held item renders inside the folded arms, which the dress covers, so the bowl and the ladle are
           part of the dress, held at the sleeve cuffs.

Neck parts are authored in witch texels like the robes (x, z centred on 8, -z = face) but shifted down by 18 texels so
the tall hats stay inside the model's -16..32 range: model y = texel y - 18. Content: ``at`` y = 26 texels (model centre)
* 0.9375 / 16 = 1.5234375, ``neck`` y = 24 texels (the head pivot) * 0.9375 / 16 = 1.40625, part scale 0.9375.
Vanilla witch head x 4..12, y 24..34, z 4..12; hat brim x 3..13, z 3..13, y 32..34; hat tiers stepping back and up to
y ~44.5 at z 9..11.5 (WitchModel hat, hat2, hat3, hat4).
"""
from __future__ import annotations

import math

import mob_bodies_common as mb
from mob_bodies_common import Body, flat, over, shade

import mob_bodies_4_cult as cult

BLACK = ["ink.1", "ink.2", "ink.3", "ink.4"]
SILVER = ["steel.1", "steel.2", "steel.3", "ash.4"]
SLATE = ["dye_slate.0", "dye_slate.1", "dye_slate.2", "dye_slate.3"]
GOLD = ["gold.1", "gold.2", "gold.3", "gold.4"]
VIO = ["vio.0", "vio.1", "vio.2", "vio.3"]
MOSS = ["ink.2", "dye_moss.0", "dye_moss.1", "dye_moss.2"]        # the witch's mossy dress, dark -> lit
LINEN = ["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"]
WOOD = ["wood.0", "wood.1", "wood.2", "wood.3"]
IRON = ["ink.1", "steel.0", "steel.1", "steel.2"]
GREY = ["hair_grey.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"]
WOOL = ["ink.1", "ink.2", "ink.3", "ash.1"]                          # Hessa's black shawl, ash-dusted on top
CAP = ["ash.1", "ash.2", "ash.3", "ash.4"]                           # the ink cap's sooty white

SIDES4 = ("north", "south", "east", "west")
TY = 18      # neck parts: model y = texel y - TY


def pal():
    return mb.palette()


def faces(base, **marks):
    return cult.faces(base, **marks)


def B(p):
    """texel point -> basket model point (shift y by 8)."""
    x, y, z = p
    return (x, y - 8, z)


def T(p):
    """texel point -> neck-part model point (shift y)."""
    x, y, z = p
    return (x, y - TY, z)


def ring(cx, cy, hole=0, rings=(), gap="ink.2", outer=None):
    """Concentric rounded-square rings painter fn(x, y, w, h): r = Chebyshev distance from (cx, cy) with the corners
    rounded off (|dx| == |dy| == r is a gap pixel). ``hole``: r <= hole is the black hole; ``rings``: {r: ref}."""
    rr = dict(rings)

    def f(x, y, w, h):
        dx, dy = abs(x - cx), abs(y - cy)
        r = max(dx, dy)
        if r <= hole:
            return "ink.0"
        if r in rr:
            if dx == dy and r > 1:
                return gap
            return rr[r]
        if outer is not None and r > max(rr or [0]):
            return outer
        return None
    return f


# ============================================================================================ evoker heads
def veil(x, y, w, h):
    """8 x 10 silver-thread veil over the face: a black hole ringed twice in silver thread, the gauze black."""
    cx, cy = w // 2 - 0.5, 4.5
    dx, dy = abs(x - cx), abs(y - cy)
    r = max(dx, dy)
    if r <= 0.5:
        return "ink.0"                                   # the hole the sect prays into
    if r == 1.5:
        return "ink.2" if dx == dy else "steel.3"        # inner ring, corners rounded off
    if r == 3.5 and y <= 8:
        return "ink.2" if dx == dy else ("steel.2" if y < 6 else "steel.1")
    if y == h - 1:
        return "steel.2" if x % 2 == 0 else "ink.1"      # beaded silver fringe
    return "ink.2"


def abyss_priest_head(ident="abyss_priest_head", hierarch=False):
    """Deep sect priest: black hood with the face hidden behind a silver-thread veil (a black hole ringed twice), a
    slate stole collar. ``hierarch``: the hood rises into a tall mitre whose front carries the sect's big hole emblem
    (silver rings round a hole that glows violet at its rim), a gold ring at the peak (the elite's gold point)."""
    note = ("abyss hierarch head: veiled black hood rising into a tall mitre, big silver hole emblem, gold ring at the peak"
            if hierarchy_flag(hierarch) else "abyss priest head: black hood, face hidden by a silver-thread veil with a ringed hole")
    b = Body(ident, pal(), note, kind="head", tex=128)
    b.pose("main")
    b.box((3.4, 3.0, 3.6), (12.6, 14.8, 12.6), faces(shade(BLACK), sides=cult.folds("ink.2", 3)), name="hood")
    cult.hood_frame(b, BLACK, top=14.8)
    b.box((4.4, 2.2, 1.7), (11.6, 12.6, 2.4), over(shade(BLACK), {"north": veil}), name="veil")
    # silver thread stitched round the hood lip
    for i, (x0, x1) in enumerate(((3.1, 3.3), (12.7, 12.9))):
        b.box((x0, 3.4, 2.3), (x1, 12.6, 3.6), flat("steel.2"), name=f"lip_thread{i}", key="lip_thread")
    b.box((2.8, 1.2, 2.8), (13.2, 3.2, 13.2), faces(shade(SLATE), sides=lambda x, y, w, h: "steel.3" if y == 0 else (
        "dye_slate.1" if x % 3 == 0 else None)), name="collar")
    if not hierarch:
        # a small silver ring on the hood's crown back, the sect's mark seen from behind
        b.box((6.0, 9.0, 12.6), (10.0, 13.0, 12.9), over(flat("ink.2"), {"south": ring(1.5, 1.5, rings={1: "steel.3"})}),
              name="back_mark")
        return b

    def tier(x, y, w, h):
        return "ink.2" if (x % 3 == 1 and 0 < y < h - 1) else None
    b.box((4.0, 14.6, 4.2), (12.0, 19.8, 12.0), faces(shade(BLACK), sides=tier), name="mitre0")
    b.box((4.9, 19.8, 5.0), (11.1, 23.2, 11.4), faces(shade(BLACK), sides=tier), name="mitre1")
    b.box((6.0, 23.2, 6.2), (10.0, 25.0, 10.4), shade(BLACK), name="mitre2")
    # silver piping up the mitre's front and back edges
    for i, (z0, z1) in enumerate(((3.9, 4.2), (12.0, 12.3))):
        b.box((7.6, 14.8, z0), (8.4, 19.8, z1), flat("steel.3" if i == 0 else "steel.2"), name=f"pipe{i}", key="pipe")
    # the big hole emblem on the mitre front: two silver rings round a black hole with a violet glowing rim
    def emblem(x, y, w, h):
        cx, cy = 3, 3
        dx, dy = abs(x - cx), abs(y - cy)
        r = max(dx, dy)
        if r == 0:
            return "ink.0"
        if r == 1:
            return "vio.3" if dx != dy else "vio.2"
        if r == 2:
            return "ink.1"
        if r == 3:
            return "ink.2" if dx == dy else "steel.3"
        return "ink.2"
    b.box((4.5, 14.9, 3.6), (11.5, 21.9, 4.1), over(shade(SILVER), {"north": emblem}), name="emblem")
    b.box((6.8, 16.8, 3.4), (9.2, 19.2, 3.7), flat("vio.3"), name="emblem_glow", glow=8)
    # gold ring at the peak: an upright loop (hole through north/south)
    b.box((7.0, 25.0, 7.6), (9.0, 27.0, 8.6), over(shade(GOLD), {"north": lambda x, y, w, h: "ink.0" if (x, y) == (1, 1) else None,
                                                                  "south": lambda x, y, w, h: "ink.0" if (x, y) == (1, 1) else None}),
          name="gold_ring")
    return b


def hierarchy_flag(v):
    return bool(v)


# ============================================================================================ evoker robes (P)
def abyss_robe(ident="abyss_priest_robe", hierarch=False):
    """Deep sect robe: the cult's black robe cut (mob_bodies_4_cult.robe) embroidered in silver thread instead of the
    belfry's gold - a ringed hole on the chest, a column of small ringed holes down the skirt - with a slate stole down
    both sides and slate sleeve cuffs. The hierarch adds a long black cape edged in silver and a silver clasp."""
    def mantle_front(x, y, w, h):
        c = w // 2
        if x in (2, 3, w - 4, w - 3):
            return "dye_slate.3" if y == 0 else ("dye_slate.1" if x in (2, w - 3) else "dye_slate.2")
        dx, dy = abs(x - c), abs(y - 3)
        r = max(dx, dy)
        if r <= 1:
            return "ink.0"                               # the hole
        if r == 2:
            return "ink.2" if dx == dy else "steel.3"
        if r == 4 and dy <= 3:
            return "ink.2" if dx == dy else "steel.1"
        return None

    def skirt_front(x, y, w, h):
        c = w // 2
        if x in (0, 1, w - 2, w - 1):
            return "dye_slate.3" if y == 0 else ("dye_slate.1" if x in (0, w - 1) else "dye_slate.2")
        if y == h - 1:
            return "steel.2"
        # small ringed holes down the middle, every 4 rows
        if abs(x - c) <= 1 and y >= 1:
            k = (y - 1) % 4
            if k == 3:
                return None
            if x == c and k == 1:
                return "ink.0"
            return "steel.2" if k != 1 or x != c else None
        return cult.folds("ink.1", 4)(x, y, w, h)

    def side(x, y, w, h):
        return cult.folds("ink.1", 4)(x, y, w, h)

    def cape_paint(face, x, y, w, h):
        if face == "south":
            if x in (0, w - 1) or y == h - 1:
                return "steel.2"                          # silver edge
            return "ink.1" if x % 3 == 0 else "ink.2"
        if face in ("east", "west"):
            return "steel.2"
        return shade(BLACK)(face, x, y, w, h)

    def clasp(b):
        b.box((7.0, 22.8, 0.4), (9.0, 24.4, 1.0), over(shade(SILVER), {"north": lambda x, y, w, h: "ink.0" if (x, y) == (1, 0) else None}),
              name="clasp")
    if hierarch:
        note = "abyss hierarch robe: black robe with silver ringed-hole embroidery, slate stole, long silver-edged black cape"
        return cult.robe(ident, note, BLACK, mantle_front=mantle_front, skirt_front=skirt_front, mantle_side=side,
                         hem=6.0, cuff=SLATE, cape=(cape_paint, 0.6), extra=clasp)
    note = "abyss priest robe: black robe with silver ringed-hole embroidery, slate stole and cuffs"
    return cult.robe(ident, note, BLACK, mantle_front=mantle_front, skirt_front=skirt_front, mantle_side=side,
                     hem=6.5, cuff=SLATE)


# ============================================================================================ witch neck parts
def mire_witch_cap():
    """Mire witch hat: a tall shaggy ink-cap mushroom pulled over the head (it buries the vanilla witch hat). Sooty
    white with darker upturned scales in rows, a brown crown, the rim melting into black ink drips (lower and ragged on
    the sides and back, clear of the eyes in front), five small glowing orange mushroom lights - the one accent - and
    long grey hair hanging from under it."""
    b = Body("mire_witch_cap", pal(), "mire witch hat: tall shaggy ink-cap mushroom, ink-drip rim, glowing orange spots, grey hair",
             tex=128)
    b.pose("main")

    def face(face_, x, y, w, h):                               # painted custom face over the zombie-villager head
        if face_ == "north":
            if y == 2 and x in (1, 2, 5, 6):
                return "hair_grey.1"                           # grey brows
            if y == 3 and x in (1, 2, 5, 6):
                return "ink.0" if x in (2, 5) else "parch.5"   # eyes
            if y == 6 and 2 <= x <= 5:
                return "leather.0"                             # thin mouth
            if x in (0, w - 1):
                return "skin_a.0"
            return "skin_a.1"
        if face_ == "down":
            return "skin_a.0"
        return "hair_grey.1" if face_ == "south" else "skin_a.1"
    b.box(T((3.7, 23.7, 3.7)), T((12.3, 31.9, 12.3)), face, name="face")
    b.box(T((7.0, 25.4, 2.3)), T((9.0, 28.6, 3.8)), shade(["skin_a.0", "skin_a.1", "skin_a.2"]), name="nose")
    b.box(T((9.2, 25.8, 3.2)), T((9.9, 26.5, 3.9)), flat("leather.1"), name="wart")

    def scales(x, y, w, h):
        # upturned scales like shingles: every third row a staggered row of lit tufts, each with a shadow under it
        k = y % 3
        off = (y // 3) % 2 * 2
        if y == 0:
            return None
        if k == 1 and (x + off) % 4 in (0, 1):
            return "ash.4"
        if k == 2 and (x + off) % 4 in (0, 1):
            return "ash.1"
        return None

    def tierp(rim_dark=False):
        def f(face, x, y, w, h):
            if face == "up":
                return "ash.3" if (x + y) % 4 else "ash.4"
            if face == "down":
                return "ink.1"
            if rim_dark and y >= h - 2:
                # the gill edge turning to ink: dark lower rows, drips every few texels
                if y == h - 1:
                    return "ink.0" if x % 3 != 1 else "ink.1"
                return "ink.2" if x % 4 in (0, 3) else "ash.1"
            s = scales(x, y, w, h)
            return s or ("ash.3" if y == 0 else "ash.2")
        return f
    # bell tiers (texel coords); each tier steps back a little like the hat under it, a thin shoulder band between
    # tiers rounds the steps off
    b.box(T((2.2, 31.6, 2.0)), T((13.8, 37.0, 14.0)), tierp(rim_dark=True), name="bell0")
    b.box(T((2.6, 37.0, 2.5)), T((13.4, 37.8, 13.8)), tierp(), name="shoulder0")
    b.box(T((3.0, 37.8, 3.0)), T((13.0, 41.0, 13.6)), tierp(), name="bell1")
    b.box(T((3.6, 41.0, 3.7)), T((12.4, 41.8, 13.4)), tierp(), name="shoulder1")
    b.box(T((4.2, 41.8, 4.4)), T((11.8, 44.2, 13.2)), tierp(), name="bell2")

    def crown(face, x, y, w, h):
        if face == "up":
            if 1 <= x <= w - 2 and 1 <= y <= h - 2:
                return "leather.3" if abs(x - w / 2 + 0.5) < 1.2 and abs(y - h / 2 + 0.5) < 1.6 else "leather.2"
            return "leather.1"
        if face == "down":
            return "ink.1"
        return "leather.2" if y == 0 else "leather.1"
    b.box(T((4.8, 44.2, 5.2)), T((11.2, 45.0, 12.8)), crown, name="crown_edge")
    b.box(T((5.6, 45.0, 6.2)), T((10.4, 46.4, 12.2)), crown, name="crown")
    # drooping skirt of the cap on the sides and back (the front stays clear of the eyes)
    def skirt(face, x, y, w, h):
        if face == "up":
            return "ash.2"
        if y == h - 1:
            return "ink.0" if x % 2 == 0 else "ink.1"
        if y == h - 2:
            return "ink.2" if x % 3 == 0 else "ash.1"
        return "ash.2" if (x + y) % 4 else "ash.1"
    b.box(T((2.0, 29.0, 3.4)), T((3.0, 31.8, 14.0)), skirt, name="skirt_l", key="skirt_side")
    b.box(T((13.0, 29.0, 3.4)), T((14.0, 31.8, 14.0)), skirt, name="skirt_r", key="skirt_side")
    b.box(T((2.0, 28.4, 13.2)), T((14.0, 31.8, 14.2)), skirt, name="skirt_b")
    # ink drips hanging below the rim (front corners and sides, lengths 1-2)
    for i, (x, z, ln) in enumerate(((2.0, 4.6, 1.4), (2.0, 9.2, 2.0), (13.0, 6.8, 1.6), (13.0, 11.4, 1.2),
                                    (5.0, 13.2, 1.8), (9.6, 13.2, 1.3), (12.2, 13.2, 2.0))):
        b.box(T((x, 29.0 - ln if x in (2.0, 13.0) else 28.4 - ln, z)), T((x + 1.0, 29.0 if x in (2.0, 13.0) else 28.4, z + 1.0)),
              lambda f, X, Y, W, H: "ink.0" if Y == H - 1 else "ink.1", name=f"drip{i}")
    for i, (x0, x1) in enumerate(((3.6, 4.6), (11.4, 12.4))):
        b.box(T((x0, 30.6, 1.6)), T((x1, 31.6, 2.0)), flat("ink.1"), name=f"drip_front{i}", key="drip_front")
    # glowing orange mushroom lights (small bumps), the accent
    for i, p in enumerate(((5.2, 34.6, 1.6), (10.0, 38.4, 2.6), (13.4, 35.0, 8.0), (2.4, 39.0, 9.0), (7.6, 40.2, 13.2))):
        x, y, z = p
        b.box(T((x, y, z)), T((x + 1.0, y + 1.0, z + 0.6 if z < 8 or z > 12 else z + 1.0)),
              lambda f, X, Y, W, H: "fire.2" if f == "up" else "fire.1", name=f"light{i}", key="light", glow=12)

    # long grey hair from under the cap: locks framing the face and a fall down the back of the head
    def hair(face, x, y, w, h):
        if face == "up":
            return "hair_grey.2"
        if face == "down":
            return "hair_grey.0"
        if y == h - 1:
            return "hair_grey.1" if x % 2 else "hair_grey.0"
        return "hair_grey.3" if x % 3 == 0 else ("hair_grey.1" if x % 3 == 2 else "hair_grey.2")
    b.box(T((3.0, 25.4, 4.2)), T((4.0, 31.6, 8.6)), hair, name="lock_l", key="lock")
    b.box(T((12.0, 25.4, 4.2)), T((13.0, 31.6, 8.6)), hair, name="lock_r", key="lock")
    b.box(T((3.4, 25.8, 12.1)), T((12.6, 28.6, 13.3)), hair, name="hair_back")
    return b


def hessa_head():
    """Hessa's head: a black wool shawl wrapped over her hat - round the crown, down both cheeks and the nape - rising to
    a soft peak that flops back, an ash-white headband tied on the left with a sprig of dried herbs in it. Her painted aged face
    fills the opening (no vanilla face after the swap)."""
    b = Body("hessa_head", pal(), "hessa head: black wool shawl wrapped over the hat, flopped peak, white headband, herbs",
             tex=128)
    b.pose("main")

    def face(face_, x, y, w, h):                               # painted aged face, ember eyes (boss accent)
        if face_ == "north":
            if y == 2 and x in (1, 2, 5, 6):
                return "hair_grey.3"                           # white brows
            if y == 3 and x in (1, 2, 5, 6):
                return "fire.1" if x in (2, 5) else "ink.0"    # ember eyes
            if y == 4 and x in (1, 2, 5, 6):
                return "skin_a.1"                              # bags
            if y == 6 and 2 <= x <= 5:
                return "leather.0"                             # mouth
            if y >= 7:
                return "skin_a.1" if (x + y) % 2 else "skin_a.2"
            if x in (0, w - 1):
                return "skin_a.1"
            return "skin_a.2"
        if face_ == "down":
            return "skin_a.1"
        return "hair_grey.2" if face_ == "south" else "skin_a.2"
    b.box(T((3.7, 23.7, 3.7)), T((12.3, 31.9, 12.3)), face, name="face")
    b.box(T((7.0, 25.4, 2.3)), T((9.0, 28.6, 3.8)), shade(["skin_a.1", "skin_a.2", "skin_a.3"]), name="nose")

    def wool(face, x, y, w, h):
        if face == "up":
            return "ash.1" if (x + y) % 5 == 0 else "ink.4"
        if face == "down":
            return "ink.1"
        if h >= 3 and y == 0:
            return "ink.4"
        if (x + 2 * y) % 5 == 0:
            return "ink.2"                                 # knit ribs
        return "ink.3"

    def fringe(face, x, y, w, h):
        if face == "down":
            return "ink.1"
        if y == h - 1:
            return "ash.2" if x % 2 == 0 else "ink.2"      # ash-grey fringe
        return wool(face, x, y, w, h)
    b.box(T((2.4, 31.2, 2.6)), T((13.6, 36.0, 14.0)), wool, name="wrap")
    b.box(T((2.4, 26.0, 3.2)), T((3.6, 31.2, 13.6)), fringe, name="drape_l", key="drape")
    b.box(T((12.4, 26.0, 3.2)), T((13.6, 31.2, 13.6)), fringe, name="drape_r", key="drape")
    b.box(T((2.4, 26.6, 12.6)), T((13.6, 31.2, 14.0)), fringe, name="drape_b")
    # peak over the vanilla hat, stepping back, the tip flopped backwards
    b.box(T((3.6, 36.0, 4.0)), T((12.4, 40.0, 13.6)), wool, name="peak0")
    b.box(T((5.0, 40.0, 5.8)), T((11.0, 43.0, 13.0)), wool, name="peak1")
    b.box(T((6.4, 43.0, 7.6)), T((9.6, 45.0, 13.2)), wool, name="peak2")
    b.box(T((6.8, 42.2, 12.4)), T((9.2, 44.2, 16.6)), fringe, rot=("x", -22.5, T((8, 44.2, 12.8))), name="flop")
    # ash-white headband across the forehead, knot on the left
    def band(face, x, y, w, h):
        if face == "up":
            return "dye_linen.3"
        if face == "down":
            return "dye_linen.0"
        if y == 0:
            return "dye_linen.3"
        return "dye_linen.1" if x % 4 == 0 else "dye_linen.2"
    b.box(T((2.2, 31.2, 2.2)), T((13.8, 32.8, 14.2)), band, name="band")
    b.box(T((1.4, 30.4, 6.0)), T((2.4, 32.4, 8.0)), band, name="knot")
    b.box(T((1.6, 28.6, 7.0)), T((2.2, 30.4, 8.4)), flat("dye_linen.1"), name="knot_tail")
    # dried herb sprig tucked in the band on the left
    for i, (z, ln, ref) in enumerate(((5.2, 4.0, "dye_moss.2"), (6.2, 5.0, "parch.2"), (7.2, 3.4, "dye_moss.1"))):
        b.box(T((1.8, 32.0, z)), T((2.4, 32.0 + ln, z + 0.6)), lambda f, X, Y, W, H, r=ref: "parch.3" if Y == 0 else r,
              rot=("z", 22.5, T((2.1, 32.0, z))), name=f"herb{i}", key=f"herb{i}")
    return b


# ============================================================================================ witch dresses (P)
def vial(b, name, x, y, z, liquid):
    """A small potion vial hanging from a belt: glass with coloured liquid, a cork."""
    b.box((x, y, z), (x + 1.4, y + 2.0, z + 1.4), over(shade(liquid), {s: (lambda X, Y, W, H: "frost.2@200" if Y == 0 else None)
                                                                      for s in SIDES4}), name=name)
    b.box((x + 0.4, y + 2.0, z + 0.4), (x + 1.0, y + 2.6, z + 1.0), flat("wood.2"), name=name + "_cork", key="cork")


def mire_witch_dress():
    """Mire witch dress: a mossy wool shawl over a mud-dark dress down to the ankles, a dirty linen apron stained moss
    green and mud brown at the hem, a rope belt with four potion vials, a ragged hem; a steaming wooden bowl held in
    both sleeves (her hand item), long grey braids down the back."""
    def shawl(x, y, w, h):
        c = w // 2
        # the shawl's two edges crossing into a V on the chest, lit edge line
        if abs(x - c) == y // 1 - 1 and 1 <= y <= 6:
            return "dye_moss.3"
        if y == 0:
            return "dye_moss.3"
        # a patch on the left shoulder with cross stitches
        if 2 <= x <= 5 and 1 <= y <= 4:
            if x in (2, 5) or y in (1, 4):
                return "leather.1"
            return "leather.2" if (x + y) % 2 else "parch.1"
        return "dye_moss.1" if (x + y) % 5 == 0 else None

    def apron(x, y, w, h):
        lo, hi = 2, w - 3
        if lo <= x <= hi:
            if y == 0:
                return "dye_linen.2"
            if y >= h - 2:
                return "leather.1" if (x + y) % 3 else "dye_moss.1"    # mud-soaked hem
            if y >= h - 4 and (x * 3 + y) % 5 < 2:
                return "dye_moss.1"                                     # moss stain creeping up
            if (x, y) in ((lo + 1, 3), (lo + 2, 3), (hi - 1, 6)):
                return "leather.1"                                      # mud splashes
            return "dye_linen.0" if x in (lo, hi) else "dye_linen.1"
        return cult.folds("ink.2", 3)(x, y, w, h)

    def belt(face, x, y, w, h):
        return "parch.2" if (x + y) % 2 else "parch.1"

    def extra(b):
        # potion vials on the belt: sulphur, verdigris, sulphur, bog green
        for i, (x, z, liq) in enumerate(((3.0, 1.8, ["lightning.0", "lightning.0", "lightning.1"]),
                                         (5.0, 1.6, ["cyan.0", "cyan.1", "cyan.2"]),
                                         (10.6, 1.6, ["lightning.0", "lightning.0", "lightning.1"]),
                                         (13.4, 5.0, ["dye_moss.0", "dye_moss.1", "dye_moss.2"]))):
            vial(b, f"vial{i}", x, 9.6, z, liq)
        # steaming bowl held at the cuffs
        def bowl(face, x, y, w, h):
            if face == "up":
                return "dye_moss.2" if (x + y) % 3 else "lightning.0"    # the brew's surface
            if face == "down":
                return "wood.0"
            if y == 0:
                return "wood.3"
            return "wood.1" if x % 3 == 0 else "wood.2"
        b.box((5.0, 15.4, -2.8), (11.0, 17.4, 0.4), bowl, name="bowl")
        b.box((5.6, 14.8, -2.2), (10.4, 15.4, -0.2), flat("wood.1"), name="bowl_foot")
        for i, (x0, y0, z0, h, a) in enumerate(((6.2, 17.6, -1.8, 1.8, 130), (8.4, 18.4, -1.4, 2.2, 105),
                                                (7.2, 20.4, -1.0, 1.4, 80))):
            b.box((x0, y0, z0), (x0 + 1.2, y0 + h, z0 + 1.0), flat(f"ash.4@{a}"), name=f"steam{i}")
        # ragged hem: strips of different lengths below the skirt
        for i, (x, z, ln) in enumerate(((2.6, 2.4, 1.2), (5.2, 2.4, 1.8), (8.0, 2.4, 1.0), (10.6, 2.4, 1.6),
                                        (12.6, 6.0, 1.4), (2.0, 9.0, 1.7), (6.0, 13.2, 1.3), (10.2, 13.2, 1.9))):
            b.box((x, 2.3 - ln, z), (x + 1.4, 2.4, z + 0.8 if z < 3 or z > 12 else z + 1.4),
                  lambda f, X, Y, W, H: "ink.2" if Y == H - 1 else "dye_moss.0", name=f"tatter{i}")
        # two grey braids down the back, tied with twine
        for i, x in enumerate((5.2, 9.4)):
            b.box((x, 14.6, 12.1), (x + 1.4, 24.6, 13.1),
                  lambda f, X, Y, W, H: ("hair_grey.3" if (Y // 2 + X) % 2 else "hair_grey.1") if f in SIDES4 else "hair_grey.2",
                  name=f"braid{i}", key="braid")
            b.box((x - 0.1, 14.0, 12.0), (x + 1.5, 15.0, 13.2), flat("leather.2"), name=f"twine{i}", key="twine")
    return cult.robe("mire_witch_dress", "mire witch dress: mossy shawl, mud dress, stained apron, potion belt, steaming bowl",
                     MOSS, mantle_front=shawl, mantle_back=cult.folds("ink.2", 4, 2), skirt_front=apron, hem=2.4,
                     wide_skirt=True, sash=belt, cowl=False, cuff=["ink.2", "dye_moss.0", "dye_moss.1", "dye_moss.3"],
                     extra=extra)


def hessa_robe():
    """Hessa's dress: a black wool shawl over the shoulders (ash-grey fringe) and a black dress to the ankles under a
    midwife's long apron - ash-white linen smudged with ash and old red-brown stains, a white bib on the chest - and
    an iron ladle held upright in her right sleeve, embers glowing in its bowl (the boss accent)."""
    def mantle_front(x, y, w, h):
        c = w // 2
        if c - 2 <= x <= c + 2 and 2 <= y:
            if (x, y) in ((c + 1, 4), (c + 2, 5), (c - 1, 7)):
                return "rust.1"                                         # old stains
            return "dye_linen.3" if y == 2 else ("dye_linen.1" if x in (c - 2, c + 2) else "dye_linen.2")
        if y == 0:
            return "ink.4"
        return "ink.2" if (x + 2 * y) % 5 == 0 else None

    def apron(x, y, w, h):
        lo, hi = 1, w - 2
        if lo <= x <= hi:
            if y == 0:
                return "dye_linen.3"
            if y == h - 1:
                return "dye_linen.0"
            # designed stains: a red-brown smear lower left, a hand-wipe on the right, ash smudges
            if (x, y) in ((lo + 1, h - 3), (lo + 2, h - 3), (lo + 1, h - 4), (lo + 2, h - 2)):
                return "rust.1"
            if (x, y) in ((hi - 2, 3), (hi - 1, 3), (hi - 2, 4), (hi - 1, 4), (hi - 1, 5)):
                return "hp.0"
            if (x, y) in ((lo + 4, 2), (lo + 5, 2), (lo + 5, 6), (hi - 3, h - 3)):
                return "ash.3"
            return "dye_linen.1" if x in (lo, hi) else "dye_linen.2"
        return None

    def hem(x, y, w, h):
        return cult.folds("ink.1", 4)(x, y, w, h)

    def tie(face, x, y, w, h):
        if face == "north":
            return "dye_linen.2"
        return "dye_linen.1" if x % 3 else "dye_linen.0"

    def extra(b):
        # iron ladle held upright in the right sleeve
        b.box((15.4, 8.6, -1.2), (16.4, 26.6, -0.2), shade(IRON), name="ladle_handle")
        b.box((15.2, 16.0, -1.4), (16.6, 17.8, 0.4), shade(WOOD), name="ladle_grip")
        def cup(face, x, y, w, h):
            if face == "up":
                return "ink.0"
            if face == "down":
                return "ink.1"
            if y == 0:
                return "steel.2"
            return "steel.1" if x % 3 else "steel.0"
        b.box((14.2, 26.4, -2.6), (18.0, 28.8, 1.2), cup, name="ladle_cup")
        b.box((14.6, 28.4, -2.2), (17.6, 29.0, 0.8), lambda f, X, Y, W, H: "fire.2" if (X + Y) % 3 else "fire.1",
              name="embers", glow=15)
        b.box((15.4, 29.0, -1.6), (16.4, 29.8, -0.6), flat("fire.2"), name="ember_up", glow=15)
        b.box((16.4, 29.0, -0.6), (17.0, 29.6, 0.0), flat("fire.1"), name="ember_up2", glow=15)
        # apron tie ends hanging at the back
        for i, x in enumerate((7.0, 8.6)):
            b.box((x, 8.8, 13.0), (x + 1.2, 12.0, 13.6), flat("dye_linen.1"), name=f"tie_end{i}", key="tie_end")
        # the shawl's fringe hanging below the mantle hem in front and at the back
        for i, (x, z) in enumerate([(xx, 0.5) for xx in (0.0, 2.0, 4.0, 12.0, 14.0, 16.0)] +
                                   [(xx, 12.2) for xx in (1.0, 4.0, 7.0, 10.0, 13.0)]):
            b.box((x - 0.3, 13.2, z), (x + 0.3, 14.4, z + 0.3), flat("ash.2"), name=f"fringe{i}", key="fringe")
    return cult.robe("hessa_robe", "hessa robe: black shawl with ash fringe, black dress, stained midwife apron, ember ladle",
                     WOOL, mantle_front=mantle_front, mantle_side=hem, skirt_front=apron, hem=2.4, wide_skirt=True,
                     sash=tie, cowl=False, cuff=WOOL, extra=extra)


def hessa_basket():
    """The big herb basket on Hessa's back (her 16-block silhouette): woven willow with a braided rim, stuffed with
    bundles of dried herbs standing above her shoulders, a green bottle, a rolled linen, a small bronze bell on the
    rim; leather straps over both shoulders. Authored in witch texels shifted down by 8 (model y = texel y - 8, the
    herbs stand to texel y 37.6): content ``at`` y = 16 texels * 0.9375 / 16 = 0.9375."""
    b = Body("hessa_basket", pal(), "hessa basket: woven willow back basket, dried herb bundles, bottle, linen roll, bell",
             tex=128)
    b.pose("main")

    def weave(face, x, y, w, h):
        if face == "up":
            return "wood.1"
        if face == "down":
            return "wood.0"
        if x % 3 == 0:
            return "wood.0"                                   # stakes
        if (y + (x // 3)) % 2 == 0:
            return "wood.3" if y % 4 == 0 else "wood.2"       # over
        return "wood.1"                                       # under
    b.box(B((2.8, 11.0, 13.2)), B((13.2, 25.4, 20.0)), weave, name="basket")
    b.box(B((3.2, 10.4, 13.6)), B((12.8, 11.0, 19.6)), flat("wood.0"), name="base")

    def rim(face, x, y, w, h):
        if face == "up":
            return "wood.3" if (x + y) % 2 else "wood.2"
        return "wood.3" if (x + y) % 2 else "wood.1"
    b.box(B((2.4, 24.8, 12.8)), B((13.6, 26.4, 20.4)), rim, name="rim")
    b.box(B((2.4, 15.0, 12.8)), B((13.6, 16.0, 20.4)), rim, name="band")
    # straps: over the shoulders and down the front of the shawl
    def strap(face, x, y, w, h):
        return "leather.2" if y == 0 or face == "up" else "leather.1"
    for i, x0 in enumerate((3.6, 11.0)):
        b.box(B((x0, 24.8, 0.3)), B((x0 + 1.4, 25.6, 13.0)), strap, name=f"strap_top{i}", key="strap_top")
        b.box(B((x0, 18.2, 0.3)), B((x0 + 1.4, 24.8, 0.9)), strap, name=f"strap_front{i}", key="strap_front")
        b.box(B((x0 + 0.3, 18.6, 0.1)), B((x0 + 1.1, 19.4, 0.3)), flat("bronze.2"), name=f"buckle{i}", key="buckle")

    # herb bundles: a tied sheaf of stalks with two stalks splaying out to each side, dry seed heads at the tips
    def stalk(ref_lo, ref_hi):
        return lambda face, x, y, w, h: ref_hi if (face == "up" or y < 2) else ref_lo
    bundles = ((4.2, 16.4, 33.0, "dye_moss.1", "dye_ochre.2"), (7.4, 17.6, 37.0, "dye_moss.2", "parch.3"),
               (10.8, 16.8, 32.4, "dye_moss.1", "dye_ochre.3"), (6.2, 18.8, 30.6, "leather.2", "parch.2"))
    for i, (x, z, top, lo, hi) in enumerate(bundles):
        b.box(B((x + 0.3, 25.0, z + 0.3)), B((x + 1.3, top, z + 1.3)), stalk(lo, hi), name=f"bundle{i}")
        for j, ang in enumerate((-22.5, 22.5)):
            b.box(B((x + 0.5, 26.6, z + 0.5)), B((x + 1.1, top - 1.6, z + 1.1)), stalk(lo, hi),
                  rot=("z", ang, B((x + 0.8, 26.6, z + 0.8))), name=f"bundle{i}_side{j}", key=f"bundle{i}_side")
        b.box(B((x + 0.5, 26.6, z + 0.5)), B((x + 1.1, top - 2.4, z + 1.1)), stalk(lo, hi),
              rot=("x", 22.5, B((x + 0.8, 26.6, z + 0.8))), name=f"bundle{i}_back", key=f"bundle{i}_back")
        b.box(B((x + 0.1, 26.8, z + 0.1)), B((x + 1.5, 27.6, z + 1.5)), flat("parch.1"), name=f"bundle_tie{i}", key="bundle_tie")
    # a green bottle and a rolled linen
    b.box(B((11.4, 25.6, 18.4)), B((12.8, 29.6, 19.8)), over(shade(["cyan.0", "xp.0", "xp.1"]), {s: (lambda X, Y, W, H: "frost.2@210" if X == 0 else None) for s in SIDES4}),
          name="bottle")
    b.box(B((11.7, 29.6, 18.7)), B((12.5, 30.6, 19.5)), flat("wood.2"), name="bottle_cork")
    b.box(B((3.0, 25.8, 14.4)), B((12.0, 27.4, 16.0)), lambda f, X, Y, W, H: "dye_linen.3" if (f == "up" or Y == 0) else "dye_linen.1",
          name="linen_roll")
    # small bronze bell hanging from the rim on her right
    b.box(B((13.6, 23.6, 16.2)), B((14.2, 25.0, 16.8)), flat("ink.3"), name="bell_cord")
    b.box(B((13.4, 21.4, 15.6)), B((15.4, 23.6, 17.6)), shade(["bronze.1", "bronze.2", "bronze.3", "gold.4"]), name="bell")
    b.box(B((14.1, 20.8, 16.3)), B((14.7, 21.4, 16.9)), flat("ink.2"), name="clapper")
    return b


# ============================================================================================ hands
def hand_rows():
    """void_censer: the deep priest's censer, a perforated slate disc with a hole ringed in silver and a violet glow
    inside, hanging from a chain; grip ring bottom-left."""
    return {
        "void_censer": ("Deep sect censer: a slate disc pierced by a hole ringed in silver, violet light inside, on a short\n"
                        "chain with a grip ring. Carrier stick (shown while the priest casts).",
                        {"o": "ink.1", "T": "steel.3", "S": "steel.2", "s": "steel.1", "k": "ink.0", "v": "vio.3",
                         "V": "vio.2", "d": "dye_slate.2", "D": "dye_slate.1", "c": "steel.2", "C": "steel.1"},
                        ["................",
                         "........oooo....",
                         ".......odTTdo...",
                         "......odSoosDo..",
                         "......oTokkoDo..",
                         "......oSkvVkso..",
                         "......oSkVvkso..",
                         "......odokkoDo..",
                         ".......odssDo...",
                         "......c.oooo....",
                         ".....C..........",
                         "....c...........",
                         "..oC............",
                         ".oSo............",
                         ".oso............",
                         "..o............."]),
    }


# ============================================================================================ collections
def heads():
    """3D heads keyed by mob id (head slot)."""
    return {"abyss_priest": abyss_priest_head(), "abyss_hierarch": abyss_priest_head("abyss_hierarch_head", hierarch=True)}


def parts():
    return [abyss_robe(), abyss_robe("abyss_hierarch_robe", hierarch=True), mire_witch_cap(), mire_witch_dress(),
            hessa_head(), hessa_robe(), hessa_basket()]
