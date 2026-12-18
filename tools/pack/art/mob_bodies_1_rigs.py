"""Mob bodies batch 1: display-rig bodies (technique R) of the Fields and Rustwood (docs/modules/mob_bodies.md §5.1-5.2).
Imported by mob_bodies_1.py (run that). Every builder returns a mob_bodies_common.Body.

Authoring scale: rig bodies are drawn at their final in-game size (16 units = 1 block at the mob's content scale), so
the texel density matches vanilla mobs; content sets the part ``scale`` to 1 / (content scale) and ``at`` height to
(8 - foot y) * scale / 16. Front = -Z, model +X = the body's right, light from above.
"""
from __future__ import annotations

import mob_bodies_common as mb
from mob_bodies_common import Body, flat, over, pts, shade

AMBER, AMBER_HI = "legendary.2", "legendary.3"


def pal():
    return mb.palette()


def fur(top, side, belly, lit=None, stripe=None):
    """Fur coat: lit back, side tone with a lit top row and a shaded bottom row, belly underneath; ``stripe`` = a
    darker ref drawn as regular vertical strokes every 3 texels on the sides (bristles)."""
    def f(face, x, y, w, h):
        if face == "up":
            return lit or top
        if face == "down":
            return belly
        if h >= 3 and y == 0:
            return lit or top
        if h >= 3 and y == h - 1:
            return belly
        if stripe and x % 3 == 1 and 0 < y < h - 1 and y % 4 != 3:
            return stripe                                               # bristle strokes, 3 long, regular
        return side
    return f


def legs4(b, xs, zs, size, height, paint, swing, key="leg", foot=None, y0=0.0):
    """Four legs (front pair at zs[0], back pair at zs[1]) swinging in diagonal pairs around their hips."""
    w, d = size
    for i, (x, z) in enumerate(((xs[0], zs[0]), (xs[1], zs[0]), (xs[0], zs[1]), (xs[1], zs[1]))):
        ph = 1 if i in (0, 3) else -1
        piv = (x + w / 2, y0 + height, z + d / 2)
        b.box((x, y0, z), (x + w, y0 + height, z + d), paint, rot=("x", swing * ph, piv), name=f"{key}{i}", key=key)
        if foot:
            b.box((x - 0.01, y0, z - 0.01), (x + w + 0.01, y0 + 1, z + d + 0.01), flat(foot), rot=("x", swing * ph, piv),
                  name=f"{key}_foot{i}", key=f"{key}_foot")


# ============================================================================================ echo_rat (+ white)
RAT = {"back": "leather.2", "lit": "leather.3", "side": "parch.2", "belly": "parch.4", "stripe": None,
       "ear": "leather.2", "inner": "cloth.3", "rim": "frost.1", "eye": "ink.1", "tail": "cloth.2", "nose": "cloth.3",
       "tooth": "parch.5"}
RAT_WHITE = {"back": "dye_linen.3", "lit": "parch.5", "side": "dye_linen.2", "belly": "parch.5", "stripe": None,
             "ear": "dye_linen.3", "inner": "cloth.3", "rim": "frost.1", "eye": "hp.2", "tail": "cloth.3", "nose": "cloth.3",
             "tooth": "parch.5"}


def echo_rat(ident="echo_rat", c=RAT, wheat=False):
    """Plump field rat (~1.1 blocks long): two big round listening ears and a long S tail curling up behind."""
    b = Body(ident, pal(), f"{ident}: plump field rat, big round ears (rim of wind blue), long S tail curling up behind"
             + ("; snow-white fur, red eyes, a wheat ear stuck in the left ear" if wheat else ""))
    coat = fur(c["back"], c["side"], c["belly"], c["lit"], c["stripe"])

    def head_paint(face, x, y, w, h):
        if face in ("east", "west") and y == 1 and x == 1:
            return c["eye"]
        return coat(face, x, y, w, h)

    def ear(face, x, y, w, h):
        if face in ("north", "south") and (x, y) in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
            return None                                               # rounded ear
        if face == "north" and 0 < x < w - 1 and 0 < y < h - 1:
            return c["inner"]
        if face == "up" or (face in ("north", "south") and y == 0):
            return c["rim"]
        return c["ear"]

    for name, sw, tail, atk in (("main", 0, 0, False), ("a", 22.5, 22.5, False), ("b", -22.5, -22.5, False),
                                ("atk", 0, 0, True)):
        b.pose(name)
        hy = 1.5 if atk else 0                                        # rearing: head and chest up
        b.box((4, 1, 7), (12, 8, 15), coat, name="rump", key="rump")
        b.box((4.5, 1.5 + hy * 0.5, 2), (11.5, 7.5 + hy * 0.5, 8), coat, name="chest", key="chest")
        b.box((5, 2.5 + hy, -2.5), (11, 7.5 + hy, 2.5), head_paint, name="head", key="head")
        b.box((6, 2.5 + hy, -5), (10, 5.5 + hy, -2.5), over(coat, {"north": pts({(1, 0): c["nose"], (2, 0): c["nose"]})}),
              name="snout", key="snout")
        b.box((7, 1.5 + hy, -4.4), (9, 2.5 + hy, -3.9), flat(c["tooth"]), name="teeth", key="teeth")
        if atk:                                                       # open mouth: the lower teeth too
            b.box((7, 0.5 + hy, -4.0), (9, 1.5 + hy, -3.5), flat(c["tooth"]), name="teeth_low", key="teeth")
        b.box((3, 7 + hy, -0.5), (7, 12 + hy, 0.5), ear, name="ear_l", key="ear")
        b.box((9, 7 + hy, -0.5), (13, 12 + hy, 0.5), ear, name="ear_r", key="ear")
        if wheat:                                                     # wheat ear stuck in the (body) left ear
            b.box((3.25, 10 + hy, 0.5), (3.75, 15 + hy, 1), flat("parch.3"), rot=("z", 22.5, (3.5, 10 + hy, 0.75)),
                  name="wheat_stalk")
            b.box((2.5, 13 + hy, 0.25), (3.5, 16 + hy, 1.25), over(flat("gold.3"), {s: (lambda x, y, w, h: "gold.4" if y % 2 == 0 else None)
                  for s in ("north", "south", "east", "west")}), rot=("z", 22.5, (3.5, 10 + hy, 0.75)), name="wheat_head")
        # front legs (raised for the attack) and hind legs
        fs = -45 if atk else sw
        for i, x in enumerate((5, 9)):
            ph = 1 if i == 0 else -1
            ang = fs if atk else fs * ph
            piv = (x + 1, 4 + hy, 4)
            b.box((x, 0 + hy * 1.5, 3), (x + 2, 4 + hy, 5), coat, rot=("x", ang, piv), name=f"fleg{i}", key="fleg")
            b.box((x - 0.25, 0 + hy * 1.5, 2.5), (x + 2.25, 1 + hy * 1.5, 5), flat(c["nose"]), rot=("x", ang, piv),
                  name=f"paw{i}", key="paw")
        for i, x in enumerate((4.5, 9.5)):
            ph = -1 if i == 0 else 1
            piv = (x + 1, 4, 12)
            b.box((x, 0, 10.5), (x + 2, 4, 13.5), coat, rot=("x", sw * ph, piv), name=f"hleg{i}", key="hleg")
        # S tail: out behind, up, curl forward, tip up (the tail sways with the gait around its root)
        t = ("y", tail, (8, 3.5, 15))
        tp = flat(c["tail"])
        b.box((7.5, 3, 14.5), (8.5, 4, 19), tp, rot=t, name="tail0", key="tail0")
        b.box((7.5, 3, 18.5), (8.5, 10, 19.5), tp, rot=t, name="tail1", key="tail1")
        b.box((7.5, 9.5, 16), (8.5, 10.5, 19.5), tp, rot=t, name="tail2", key="tail2")
        b.box((7.5, 10, 15.5), (8.5, 13, 16.5), tp, rot=t, name="tail3", key="tail3")
    return b


# ============================================================================================ breeze_hawk
def breeze_hawk():
    """Field hawk (~1.6 block wingspan): straw back, cream belly, three open slots between the primaries (the wind
    whistles through), fanned tail. Frames: glide, wings up, wings down, dive (wings folded back)."""
    b = Body("breeze_hawk", pal(), "breeze hawk: straw back, cream belly, slotted primaries, fan tail", tex=128)
    back = ["leather.1", "parch.2", "parch.3"]
    body = over(shade(back, belly="parch.4"), {"north": pts({(0, 1): "ink.1", (-1, 1): "ink.1"})})

    def feather(face, x, y, w, h):
        if face == "up":
            return "parch.2" if x % 2 == 0 else "parch.1"
        if face == "down":
            return "parch.4" if (x // 2) % 2 == 0 else "parch.3"
        return "leather.1"

    def tip(face, x, y, w, h):
        if face == "up":
            return "leather.1" if z_bar(x, y) else "parch.2"
        if face == "down":
            return "leather.0" if z_bar(x, y) else "parch.3"
        return "leather.0"

    def z_bar(x, y):
        return y % 3 == 2                                              # dark barring across each primary

    def wing(sign, ang, fold=False):
        # sign +1: model +X (body right); inner wing from the shoulder, outer arm, then 4 primaries with 3 slots
        sx = 10 if sign > 0 else 6
        piv = (sx, 6.5, 6)
        if fold:
            # folded along the body, tips past the tail
            x0, x1 = (10, 11) if sign > 0 else (5, 6)
            b.box((x0, 4.5, 2), (x1, 7.5, 14), feather, rot=("y", -22.5 * sign, (sx, 6, 3)), name=f"wing{sign}", key="wfold")
            return
        r = ("z", ang * sign, piv)

        def seg(x0, x1, z0, z1, paint, nm, k):
            lo, hi = (x0, x1) if sign > 0 else (16 - x1, 16 - x0)
            b.box((lo, 6, z0), (hi, 7, z1), paint, rot=r, name=f"{nm}{sign}", key=k)
        seg(10, 15, 3, 10, feather, "inner", "winner")
        seg(15, 20, 3.5, 9, feather, "outer", "wouter")
        for i, (z0, z1) in enumerate(((3.5, 4.5), (5, 6), (6.5, 7.5), (8, 9))):
            seg(20, 24 - abs(i - 1.5) * 0.5, z0, z1, tip, f"prim{i}_", "wprim")
    for name, ang, fold in (("main", 0, False), ("up", 22.5, False), ("down", -22.5, False), ("dive", 0, True)):
        b.pose(name)
        b.box((6, 3, 2), (10, 7, 11), body, name="body", key="body")
        b.box((6.5, 4, -1.5), (9.5, 7.5, 2), over(shade(back, belly="parch.4"), {
            "east": pts({(1, 1): "ink.1"}), "west": pts({(1, 1): "ink.1"})}), name="head", key="head")
        b.box((7.5, 4, -3), (8.5, 6.5, -1.5), over(flat("dye_ochre.2"), {"north": pts({(0, -1): "ink.2"})}),
              name="beak", key="beak")
        # fan tail: narrow root, wide barred fan
        b.box((6.5, 4.5, 11), (9.5, 5.5, 13), feather, name="tail_root", key="tail_root")
        b.box((5, 4.5, 13), (11, 5.5, 17), over(feather, {"up": lambda x, y, w, h: "leather.1" if y % 2 == 1 else None}),
              name="tail_fan", key="tail_fan")
        b.box((7, 2, 6), (7.75, 3, 8), flat("dye_ochre.1"), name="talon_l", key="talon")
        b.box((8.25, 2, 6), (9, 3, 8), flat("dye_ochre.1"), name="talon_r", key="talon")
        wing(+1, ang, fold)
        wing(-1, ang, fold)
    return b


# ============================================================================================ song_boar family
BOAR = {"top": "leather.2", "lit": "leather.3", "side": "leather.1", "belly": "leather.0", "stripe": "leather.0",
        "mane": "hair_brown.1", "mane_lit": "hair_brown.2", "tusk": "parch.4", "tusk_rim": "parch.2", "snout": "cloth.2",
        "face": None}
BOAR_GILDED = dict(BOAR, mane="gold.2", mane_lit="gold.3", tusk_rim="gold.3")
BOAR_KING = dict(BOAR, top="leather.1", lit="leather.2", side="leather.0", belly="ink.3", stripe="ink.3",
                 face="parch.5", tusk_rim="vio.3")


def song_boar(ident="song_boar", c=BOAR, reeds=3, note=""):
    """Low long boar (1.4 x 0.9 blocks): stiff two-tone bristles, a dry reed bundle standing in the mane, short
    pipe-shaped tusks with three finger holes (its snort whistles). Frames a/b, atk = head down."""
    b = Body(ident, pal(), note or f"{ident}: low long field boar, reed bundle in the mane, pipe tusks", tex=128)
    coat = fur(c["top"], c["side"], c["belly"], c["lit"], c["stripe"])
    face = fur(c["face"], c["face"], c["face"], c["face"]) if c["face"] else coat

    def mane(face_, x, y, w, h):
        if face_ == "down":
            return None
        if face_ == "up":
            return c["mane_lit"] if x % 2 == 0 else c["mane"]
        if y == 0 and x % 2 == 1:
            return None                                                 # ragged bristle crest
        return c["mane_lit"] if y <= 1 else c["mane"]

    def tusk(face_, x, y, w, h):
        if face_ == "north" and x == 0 and y in (1, 3, 5) and h >= 6:
            return "ink.2"                                              # the three finger holes
        if y == 0:
            return c["tusk_rim"]                                        # rim (gold on the gilded boar, violet cord on the king)
        return c["tusk"] if face_ != "down" else "parch.2"

    def reed(face_, x, y, w, h):
        if face_ == "up":
            return "parch.4"
        if y <= 2:
            return "dye_ochre.2" if y % 2 == 0 else "dye_ochre.1"     # seed head
        return "parch.3" if face_ in ("north", "east") else "parch.2"

    for name, sw, atk in (("main", 0, False), ("a", 22.5, False), ("b", -22.5, False), ("atk", 0, True)):
        b.pose(name)
        b.box((2, 5, -2), (14, 13, 16), coat, name="body", key="body")
        b.box((2.5, 4, 9), (13.5, 12.5, 16.5), coat, name="haunch", key="haunch")
        for k in range(6):                                              # bristle crest: tufts of alternating height
            z = -3 + k * 2.5
            hgt = 3.5 if k % 2 == 0 else 2.5
            b.box((6.5, 12.5, z), (9.5, 13 + hgt, z + 2.5), mane, name=f"mane{k}", key=f"mane{hgt}")
        hr = ("x", -22.5 if atk else 0, (8, 9, -2))                     # head down for the charge
        b.box((4, 3.5, -9), (12, 11, -1.5), face, rot=hr, name="head", key="head")
        b.box((5.5, 3.5, -12), (10.5, 7.5, -9), over(face, {"north": lambda x, y, w, h: c["snout"] if 0 < y < h - 1 else None}),
              rot=hr, name="snout", key="snout")
        b.box((3.5, 9.5, -6), (5, 12, -4.5), coat, rot=hr, name="ear_l", key="ear")
        b.box((11, 9.5, -6), (12.5, 12, -4.5), coat, rot=hr, name="ear_r", key="ear")
        b.box((4, 4, -11.5), (5.5, 10, -10), tusk, rot=hr, name="tusk_l", key="tusk")
        b.box((10.5, 4, -11.5), (12, 10, -10), tusk, rot=hr, name="tusk_r", key="tusk")
        b.box((6.5, 9.5, -9.05), (9.5, 10.5, -9), over(flat(c["side"]), {"north": pts({(0, 0): "ink.1", (2, 0): "ink.1"})}),
              rot=hr, name="brow", key="brow")
        # reed bundle tied in the mane over the shoulders
        heights = (8, 11, 9, 10, 8)[:reeds] if reeds <= 5 else (12, 15, 10, 14, 16, 11, 13, 12)[:reeds]
        if reeds > 5:                                                   # the reed bed's clump of root mat and moss
            b.box((5, 12.5, -2.5), (11, 14.5, 6.5), over(fur("dye_moss.2", "dye_moss.1", "dye_moss.0", "dye_moss.3"), {}),
                  name="clump", key="clump")
        for i, hgt in enumerate(heights):
            x = 6.5 + (i % 3) * 1.25 - (0.6 if reeds > 3 else 0)
            z = -1 + (i // 3) * (3.5 if reeds > 5 else 1.25)
            b.box((x, 13, z), (x + 1, 13 + hgt, z + 1), reed, name=f"reed{i}", key=f"reed{hgt}")
        b.box((6.25, 15.5, -1.25), (9.75, 16.5, 0.25 + (3.5 if reeds > 5 else 1.25)), flat("dye_moss.2"), name="cord", key="cord")
        b.box((7.5, 10, 16), (8.5, 13, 17), flat(c["side"]), name="tail", key="tail")
        legs4(b, (3, 10), (0, 11), (3, 3), 5, coat, sw, foot="ink.2")
    return b


# ============================================================================================ reed_wisp
def reed_wisp():
    """Five bound reed pipes of different lengths drifting in the air, a pale lightning glow in every finger hole,
    two loose reed-leaf tails hanging below. No humanoid shape. Frames: rest, b (tails sway), cast (holes blaze)."""
    b = Body("reed_wisp", pal(), "reed wisp: five floating bound reed pipes, glowing finger holes, two leaf tails")

    def pipe(lit):
        def f(face, x, y, w, h):
            if face == "up":
                return "ink.2"                                          # open pipe end
            if face == "down":
                return "parch.1"
            if y == 0:
                return "parch.4"
            if face in ("north", "east") and x == w // 2:
                return "parch.3"
            return "parch.2" if (y // 4) % 2 == 0 else "parch.3"        # node rings every 4 texels
        return f

    def leaf(face, x, y, w, h):
        return "dye_moss.3" if face == "up" or y == 0 else ("dye_moss.2" if x % 2 == 0 else "dye_moss.1")

    for name, tail, cast in (("main", 0, False), ("b", 22.5, False), ("cast", 0, True)):
        b.pose(name)
        glow = "lightning.2" if cast else "lightning.1"
        lengths = (10, 14, 16, 12, 9)
        for i, ln in enumerate(lengths):
            x = 5 + i * 1.25
            y0 = 7 + (16 - ln) / 2
            b.box((x, y0, 7.4), (x + 1.25, y0 + ln, 8.6), pipe(cast), name=f"pipe{i}", key=f"pipe{ln}")
            for k in range(2 if ln < 12 else 3):                       # finger holes, glowing
                hy = y0 + ln - 3 - k * 3
                b.box((x + 0.25, hy, 7.35), (x + 1.0, hy + 1, 7.4), flat(glow), glow=15, name=f"hole{i}{k}",
                      key="hole_c" if cast else "hole")
        b.box((4.75, 12, 7.2), (11.5, 13, 8.8), flat("dye_moss.1"), name="bind_hi", key="bind")
        b.box((4.75, 9, 7.2), (11.5, 10, 8.8), flat("dye_moss.1"), name="bind_lo", key="bind")
        if cast:
            b.box((6.5, 10, 7.6), (9.5, 18, 8.4), flat("lightning.2@120"), glow=15, name="glow_core")
        for i, (x, ang) in enumerate(((6.5, tail), (9, -tail))):
            r = ("z", ang, (x + 0.5, 8, 8))
            b.box((x, 2, 7.75), (x + 1, 8, 8.25), leaf, rot=r, name=f"leaf{i}", key="leaf")
            b.box((x + (0.5 if i else -0.5), 0, 7.75), (x + (1.5 if i else 0.5), 2.5, 8.25), leaf, rot=r,
                  name=f"leaf_tip{i}", key="leaf_tip")
    return b


# ============================================================================================ cog_spider family
def gear_face(teeth_every=2, hub="ink.2", body="bronze.2", lit="bronze.3"):
    """Vertical gear disc seen from the side: teeth cut out of the rim, spokes, dark hub."""
    def f(face, x, y, w, h):
        if face in ("north", "south", "up", "down"):
            return body
        cx, cy = (w - 1) / 2, (h - 1) / 2
        r = max(abs(x - cx), abs(y - cy))
        rim = max(cx, cy)
        if r > rim - 0.6:
            return (lit if y < cy else body) if (x + y) % teeth_every == 0 else None   # teeth
        if r < 1:
            return hub
        if abs(x - cx) < 0.6 or abs(y - cy) < 0.6:
            return body                                                 # spokes
        return "bronze.1" if r > rim - 1.6 else None
    return f


def case_paint(trim=None):
    """Exposed-copper clock case: lit lid, rivets along the seam row, verdigris along the bottom edge."""
    def f(face, x, y, w, h):
        if face == "up":
            if trim and (x in (0, w - 1) or y in (0, h - 1)):
                return trim
            return "bronze.3" if (x + y) % 4 else "bronze.2"
        if face == "down":
            return "bronze.0"
        if y == 1:
            return "gold.3" if x % 3 == 1 else "bronze.1"               # lid seam with rivets
        if y == 0:
            return trim or "bronze.3"
        if y == h - 1:
            return "cyan.1"
        return "bronze.2"
    return f


def spider_legs(b, step, atk, saw=False):
    """8 legs: thin iron upper bar out of the body side, copper joint ball, lower bar down to the ground (splayed).
    Walk frames shift alternate legs forward and back; atk raises the front pair."""
    iron = flat("steel.0") if not saw else None

    def saw_paint(face, x, y, w, h):
        if face in ("east", "west") and y == h - 1 and x % 2 == 0:
            return None                                                 # saw teeth along the lower edge
        if face == "up":
            return "steel.3"
        return "steel.2" if y < h - 1 else "steel.1"
    for side in (-1, 1):
        for i, z in enumerate((-1, 2.5, 6, 9.5)):
            ph = 1 if (i % 2 == 0) == (side > 0) else -1
            dz = step * ph
            raise_ = atk and i == 0
            # upper bar: out of the body side and up 22.5 degrees to the knee (+x rotation sign follows the side)
            lift = 3 if raise_ else 0
            up_ang = (22.5 if side > 0 else -22.5) * (2 if raise_ else 1)
            if side > 0:
                xa, xb, px = 13, 19, 13
            else:
                xa, xb, px = -3, 3, 3
            b.box((xa, 7.5, z + dz), (xb, 8.5, z + 1 + dz), iron or saw_paint, rot=("z", up_ang, (px, 8, z + 0.5 + dz)),
                  name=f"up{side}{i}", key="lup")
            import math
            kx = px + 6 * math.cos(math.radians(abs(up_ang))) * side
            ky = 8 + 6 * math.sin(math.radians(abs(up_ang)))
            b.box((kx - 1, ky - 1, z - 0.5 + dz), (kx + 1, ky + 1, z + 1.5 + dz),
                  shade(["bronze.1", "bronze.2", "bronze.3"]), name=f"joint{side}{i}", key="joint")
            # lower bar: from the knee down to the ground, splayed outwards
            ln = ky if not raise_ else ky - 3
            w2 = 0.25 if saw else 0.5
            dz0, dz1 = (-1, 2) if saw else (0, 1)
            ang = (22.5 if side > 0 else -22.5) if not raise_ else (45 if side > 0 else -45)
            b.box((kx - w2, ky - ln, z + dz0 + dz), (kx + w2, ky, z + dz1 + dz), iron or saw_paint,
                  rot=("z", ang, (kx, ky, z + 0.5 + dz)), name=f"low{side}{i}", key=("llow_saw" if saw else "llow") + ("r" if raise_ else ""))


def cog_spider(ident="cog_spider", saw=False, trim=None, babies=0):
    """Clockwork spider: exposed-copper clock case body, two gears standing on the back, eight thin iron legs with
    copper joint balls, four amber bulb eyes. No hair. Frames a/b, atk (front legs up)."""
    note = ("rare saw mother: every leg a felling-saw blade, three baby cog spiders riding the back, violet trim"
            if saw else "cog spider: copper clock case body, two back gears, thin iron legs, four amber eyes")
    b = Body(ident, pal(), note, tex=128)
    for name, step, atk in (("main", 0, False), ("a", 1.5, False), ("b", -1.5, False), ("atk", 0, True)):
        b.pose(name)
        b.box((3, 4, 4), (13, 10, 16), case_paint(trim), name="case", key="case")
        b.box((4, 10, 5), (12, 11, 15), over(shade(["bronze.2", "bronze.3"]), {
            "up": lambda x, y, w, h: "gold.3" if (x, y) == (w // 2, h // 2) else None}), name="lid", key="lid")
        hy = 1.5 if atk else 0
        b.box((4.5, 4 + hy, -2), (11.5, 9 + hy, 4), over(case_paint(trim), {
            "north": lambda x, y, w, h: (AMBER_HI if y == 2 else AMBER) if y in (2, 3) and x in (1, 2, 4, 5) else None}),
              name="head", key="head")
        b.box((5.5, 3 + hy, -3), (6.5, 5 + hy, -2), flat("steel.1"), name="fang_l", key="fang")
        b.box((9.5, 3 + hy, -3), (10.5, 5 + hy, -2), flat("steel.1"), name="fang_r", key="fang")
        b.box((7.5, 11, 5.5), (8.5, 19, 13.5), gear_face(), name="gear_big", key="gear_big")
        b.box((6, 11, 11), (7, 16, 16), gear_face(), name="gear_small", key="gear_small")
        b.box((7.25, 4, 16), (8.75, 6, 17.5), flat("steel.1"), name="spinneret", key="spinneret")
        spider_legs(b, step, atk, saw)
        for k in range(babies):                                         # baby cog spiders riding the case
            x0, z0 = (3.5, 9.5, 5.5)[k], (12, 13, 6.5)[k]
            b.box((x0, 10, z0), (x0 + 2.5, 11.5, z0 + 2.5), case_paint(), name=f"baby{k}", key="baby")
            b.box((x0 - 0.75, 10, z0 + 1), (x0 + 3.25, 10.5, z0 + 1.5), flat("steel.0"), name=f"baby_legs{k}", key="baby_legs")
            b.box((x0 + 0.5, 11.5, z0 + 0.75), (x0 + 2, 13, z0 + 0.95), gear_face(), name=f"baby_gear{k}", key="baby_gear")
    return b


# ============================================================================================ rust_ooze (+ verdigris)
def rust_ooze(ident="rust_ooze", verdigris=False):
    """Translucent orange rust-water blob with rusted nails, a bolt and a small gear floating inside (opaque core),
    a rust drip band around the bottom. Drawn for a size-1 slime at part scale 0.33 (22 units = 0.45 block)."""
    note = ("verdigris ooze: translucent green-blue copper water, copper coins inside" if verdigris
            else "rust ooze: translucent rust water blob, nails, bolt and gear floating inside")
    b = Body(ident, pal(), note, tex=128)
    if verdigris:
        shell_c, lit_c, dark_c, band = "cyan.2@150", "cyan.3@170", "cyan.1@170", "cyan.1"
    else:
        shell_c, lit_c, dark_c, band = "rust.3@140", "legendary.3@170", "rust.2@170", "rust.1"

    def shell(face, x, y, w, h):
        if face == "up":
            return lit_c if (x in (2, 3) and 2 <= y <= 6) else shell_c   # a glossy highlight stroke
        if face == "down":
            return dark_c
        if y == 0:
            return lit_c
        if y >= h - 2:
            return dark_c
        return shell_c
    b.pose("main")
    if verdigris:
        for i, (x, y, z, rot) in enumerate(((3, 5, 4, 22.5), (8, 9, 7, -22.5), (5, 13, 10, 0))):
            b.box((x, y, z), (x + 5, y + 5, z + 1), over(gear_face(teeth_every=99, hub="bronze.1", body="bronze.3",
                  lit="gold.4"), {}), rot=("y", rot, (x + 2.5, y, z + 0.5)), name=f"coin{i}", key="coin")
    else:
        b.box((4, 3, 5), (5, 12, 6), flat("steel.1"), rot=("z", 22.5, (4.5, 7, 5.5)), name="nail0", key="nail")
        b.box((3.5, 11.5, 4.5), (5.5, 12.5, 6.5), flat("steel.2"), rot=("z", 22.5, (4.5, 7, 5.5)), name="nail0h", key="nailh")
        b.box((11, 4, 10), (12, 13, 11), flat("rust.1"), rot=("x", -22.5, (11.5, 8, 10.5)), name="nail1", key="nail")
        b.box((7, 6, 8), (10, 9, 11), over(shade(["steel.0", "steel.1", "steel.2"]), {"up": pts({(1, 1): "ink.2"})}),
              name="bolt", key="bolt")
        b.box((8, 12, 3), (13, 17, 4), gear_face(body="rust.2", lit="rust.3", hub="ink.2"), name="gear", key="gear")
    b.box((-3, 0, -3), (19, 20, 19), shell, name="shell")
    b.box((-3.5, 0, -3.5), (19.5, 2, 19.5), over(flat(band), {s: (lambda x, y, w, h: None if y == 1 and x % 4 == 2 else None)
          for s in ("north",)}), name="drip")
    return b


# ============================================================================================ clockwork_beetle
def clockwork_beetle():
    """Rusted copper beetle (~1 block long): two wing-case plates split by a centre seam, short iron legs, red-orange
    eyes. The wind-up key is its own spinning part (clockwork_key). Angular, not the round brass pet."""
    b = Body("clockwork_beetle", pal(), "clockwork beetle: angular rusted copper wing cases, iron legs, ember eyes")

    def plate(face, x, y, w, h):
        if face == "up":
            if x == w - 1:
                return "ink.2"                                          # centre seam
            return "bronze.2" if y % 4 else "bronze.1"
        if face == "down":
            return "steel.0"
        if y == 0:
            return "bronze.3"
        if y == h - 1:
            return "rust.1"
        return "rust.2" if x % 4 == 1 else "bronze.2"
    for name, sw in (("main", 0), ("a", 22.5), ("b", -22.5)):
        b.pose(name)
        b.box((3, 2, 1), (8, 7, 15), plate, name="case_r", key="case")
        b.box((8, 2, 1), (13, 7, 15), lambda f, x, y, w, h: plate(f, w - 1 - x, y, w, h), name="case_l", key="case_l")
        b.box((4, 6.5, 2), (12, 7.5, 13), over(flat("bronze.2"), {"up": lambda x, y, w, h: "ink.2" if x in (3, 4) else None}),
              name="ridge", key="ridge")
        b.box((5, 1.5, -2.5), (11, 5.5, 1), over(shade(["steel.0", "steel.1", "steel.2"]), {
            "north": lambda x, y, w, h: ("fire.1" if y == 1 else "fire.0") if y in (1, 2) and x in (0, 1, 4, 5) else None}),
              name="head", key="head")
        b.box((6, 2, -4.5), (7, 3, -2.5), flat("steel.2"), rot=("y", 22.5, (6.5, 2.5, -2.5)), name="mandible_l", key="mand")
        b.box((9, 2, -4.5), (10, 3, -2.5), flat("steel.2"), rot=("y", -22.5, (9.5, 2.5, -2.5)), name="mandible_r", key="mand")
        for i, z in enumerate((2, 7, 12)):
            ph = 1 if i % 2 == 0 else -1
            b.box((1.5, 0, z), (3, 3, z + 1), flat("steel.0"), rot=("x", sw * ph, (2.25, 3, z + 0.5)), name=f"legl{i}", key="bleg")
            b.box((13, 0, z), (14.5, 3, z + 1), flat("steel.0"), rot=("x", -sw * ph, (13.75, 3, z + 0.5)), name=f"legr{i}", key="bleg")
    return b


def clockwork_key():
    """The beetle's big wind-up key: iron stem and a flat two-lobed bow with cut-out finger holes (spins)."""
    b = Body("clockwork_key", pal(), "clockwork beetle wind-up key: iron stem, two-lobed bow")
    b.pose("main")

    def bow(face, x, y, w, h):
        if face in ("north", "south"):
            cx = w / 2
            lobe = 0 if x < cx else 1
            lx = x - (0 if lobe == 0 else cx)
            if 1 <= lx <= 2 and 1 <= y <= 2:
                return None                                             # finger hole
            if (lx in (0, cx - 1)) and y in (0, h - 1):
                return None                                             # rounded corners
            return "steel.3" if y == 0 else ("steel.2" if y < h - 1 else "steel.1")
        return "steel.1"
    b.box((7.5, 0, 7.5), (8.5, 5, 8.5), shade(["steel.0", "steel.1", "steel.2"]), name="stem")
    b.box((7, 1, 7), (9, 2, 9), flat("bronze.2"), name="collar")
    b.box((4, 5, 7.6), (12, 9, 8.4), bow, name="bow")
    return b


# ============================================================================================ golems
def bark(face, x, y, w, h, seed=0, rust=True):
    if face == "up":
        return "steel.2" if (x + y + seed) % 3 else "steel.1"
    if face == "down":
        return "steel.0"
    if h >= 3 and y == 0:
        return "steel.2"
    col = (x + seed + (0 if (y // 4) % 2 == 0 else 1)) % 3
    if col == 0:
        return "ink.2"
    if rust and (x + seed) % 5 == 1 and (y + x) % 6 < 3:
        return "rust.2" if (y // 3) % 2 == 0 else "rust.1"
    return "steel.1" if col == 1 else "steel.0"


def plates(face, x, y, w, h, gold_row=None):
    """Riveted iron plates: rivet rows every 4 texels, rust under the rivets, lit top row."""
    if face == "up":
        return "steel.2"
    if face == "down":
        return "steel.0"
    if gold_row is not None and y == gold_row:
        return "gold.3" if x % 2 == 0 else "gold.1"
    if y == 0:
        return "steel.3"
    if y % 5 == 0:
        return "steel.3" if x % 4 == 1 else "steel.0"                  # plate seam with rivets
    if y % 5 == 1 and x % 4 == 1:
        return "rust.2"                                                 # rust run under each rivet
    return "steel.1"


def scrap_colossus():
    """Three fallen golems fused into one lopsided body (~3.3 blocks): a thick iron-oak golem arm on the right, a thin
    mechanical arm with a claw on the left, a second face (amber bulb) sunk in the chest, the wreck of a third head on
    the left shoulder, one gold rivet band. Feet at y = -8 (the model spans -8..32)."""
    b = Body("scrap_colossus", pal(), "scrap colossus: lopsided fused golems, oak arm / claw arm, chest face, shoulder wreck",
             tex=128)
    for name, sw, atk in (("main", 0, False), ("a", 22.5, False), ("b", -22.5, False), ("atk", 0, True)):
        b.pose(name)
        # legs: right a bark stump, left a riveted piston
        b.box((9, -8, 5), (14, 5, 11), lambda f, x, y, w, h: bark(f, x, y, w, h, 1), rot=("x", sw, (11.5, 5, 8)),
              name="leg_r", key="leg_r")
        b.box((9, -8, 4), (14.5, -6, 12), lambda f, x, y, w, h: bark(f, x, y, w, h, 2), rot=("x", sw, (11.5, 5, 8)),
              name="foot_r", key="foot_r")
        b.box((2.5, -8, 5.5), (6.5, 5, 10.5), plates, rot=("x", -sw, (4.5, 5, 8)), name="leg_l", key="leg_l")
        b.box((2, -8, 4.5), (7, -6.5, 11.5), flat("steel.0"), rot=("x", -sw, (4.5, 5, 8)), name="foot_l", key="foot_l")
        # torso: a riveted iron trunk with a bark half on the right
        b.box((1, 4, 3), (15, 22, 14), lambda f, x, y, w, h: (bark(f, x, y, w, h, 0) if (f == "east" or (f in ("north", "south", "up") and x >= w // 2 + (1 if f == "north" else 0)) and f != "south")
                                                              else plates(f, x, y, w, h, gold_row=15 if f in ("north", "west", "south") else None)),
              name="torso", key="torso")

        def chest_face(f, x, y, w, h):
            if f == "north":
                if (x, y) in ((1, 1), (2, 1)):
                    return AMBER_HI
                if y == 1 and x in (0, 3):
                    return "ink.1"
                if y == 3 and 1 <= x <= 2:
                    return "ink.2"
            return plates(f, x, y, w, h)
        b.box((4, 11, 2.4), (8, 16, 3.05), chest_face, name="chest_face", key="chest_face")
        b.box((5, 12, 2.3), (7, 13, 2.45), flat(AMBER_HI), glow=15, name="chest_eye", key="chest_eye")
        # main head: riveted bucket head with one amber slit, set low between the shoulders
        hr = ("x", -22.5 if atk else 0, (8, 22, 8))
        b.box((5, 21, 3.5), (11, 28, 10), over(plates, {"north": lambda x, y, w, h: AMBER if y == 3 and 1 <= x <= 4 else None}),
              rot=hr, name="head", key="head")
        b.box((6, 23.5, 3.4), (10, 24.5, 3.5), flat(AMBER), glow=12, rot=hr, name="slit", key="slit")
        # third head wreck on the left shoulder (cracked dome, dark socket)
        b.box((0, 21, 7), (5, 25, 12), over(plates, {"north": pts({(1, 1): "ink.1", (2, 1): "ink.2"})}),
              rot=("z", 22.5, (2.5, 21, 9.5)), name="wreck", key="wreck")
        # right arm: thick iron-oak golem arm to the knees
        ar = ("x", 45 if atk else -sw, (17.5, 21, 8.5))
        b.box((15, 3, 5), (21, 22, 12), lambda f, x, y, w, h: bark(f, x, y, w, h, 2), rot=ar, name="arm_r", key="arm_r")
        b.box((14.5, -2, 4.5), (21.5, 4, 12.5), lambda f, x, y, w, h: bark(f, x, y, w, h, 1), rot=ar, name="fist_r", key="fist_r")
        # left arm: thin mechanical arm with a two-finger claw
        al = ("x", 45 if atk else sw, (-1, 20, 8))
        b.box((-2.5, 9, 6.5), (0.5, 21, 9.5), plates, rot=al, name="arm_l", key="arm_l")
        b.box((-3, 13, 6), (1, 15, 10), flat("bronze.2"), rot=al, name="elbow_l", key="elbow_l")
        b.box((-3, 4, 5.5), (-1.5, 9, 7), flat("steel.2"), rot=al, name="claw0", key="claw")
        b.box((-0.5, 4, 9), (1, 9, 10.5), flat("steel.2"), rot=al, name="claw1", key="claw")
    return b


# ============================================================================================ cog_queen_clocara
def clocara():
    """Boss queen of the cog spiders (~4.2 blocks wide): a broad copper body, saw-blade leg tips, a half ring of gear
    teeth standing over the head like a crown (separate spinning part), the lattice egg basket behind (separate part)."""
    b = Body("clocara", pal(), "cog queen clocara: broad copper clock body, saw-tipped legs", tex=128)
    for name, step, atk in (("main", 0, False), ("a", 2, False), ("b", -2, False), ("atk", 0, True)):
        b.pose(name)
        b.box((1, 5, 3), (15, 13, 17), case_paint("gold.3"), name="body", key="body")
        b.box((2, 13, 4), (14, 14.5, 16), over(shade(["bronze.2", "bronze.3"]), {
            "up": lambda x, y, w, h: "gold.3" if (x + y) % 6 == 0 else None}), name="dome", key="dome")
        hy = 2 if atk else 0
        b.box((3, 5 + hy, -5), (13, 12 + hy, 3), over(case_paint("gold.3"), {
            "north": lambda x, y, w, h: (AMBER_HI if y == 2 else AMBER) if y in (2, 3) and x in (1, 2, 4, 5, 7, 8) else None}),
              name="head", key="head")
        b.box((5, 4 + hy, -7), (6.5, 7 + hy, -5), flat("steel.2"), rot=("y", 22.5, (5.75, 5, -5)), name="fang_l", key="fang")
        b.box((9.5, 4 + hy, -7), (11, 7 + hy, -5), flat("steel.2"), rot=("y", -22.5, (10.25, 5, -5)), name="fang_r", key="fang")
        for side in (-1, 1):
            for i, z in enumerate((-3, 2, 7, 12)):
                ph = 1 if (i % 2 == 0) == (side > 0) else -1
                dz = step * ph
                up = 6 if (atk and i == 0) else 0
                import math
                ua = (22.5 if side > 0 else -22.5) * (2 if up else 1)
                px = 15 if side > 0 else 1
                xa, xb = (15, 23) if side > 0 else (-7, 1)
                b.box((xa, 10, z + dz), (xb, 11.5, z + 1.5 + dz), plates, rot=("z", ua, (px, 10.75, z + 0.75 + dz)),
                      name=f"up{side}{i}", key="cup")
                kx = px + 8 * math.cos(math.radians(abs(ua))) * side
                ky = 10.75 + 8 * math.sin(math.radians(abs(ua)))
                b.box((kx - 1.5, ky - 1.5, z - 0.75 + dz), (kx + 1.5, ky + 1.5, z + 2.25 + dz),
                      shade(["bronze.1", "bronze.2", "bronze.3"]), name=f"joint{side}{i}", key="cjoint")
                lx = (kx - 0.5, kx + 0.5)
                ang = (22.5 if side > 0 else -22.5) * (2 if up else 1)
                piv = (kx, ky, z + 0.75 + dz)
                lo_y = ky - 10 if not up else ky - 7
                b.box((lx[0], lo_y + 3, z + dz), (lx[1], ky, z + 1.5 + dz), flat("steel.0"), rot=("z", ang, piv),
                      name=f"low{side}{i}", key="clow" + ("u" if up else ""))

                def saw(face, x, y, w, h):
                    if face in ("north", "south") and y == h - 1 and x % 2 == 1:
                        return None
                    return "steel.3" if y == 0 else "steel.2"
                b.box((lx[0] - 0.25, lo_y, z - 0.75 + dz), (lx[1] + 0.25, lo_y + 3.5, z + 2.25 + dz), saw, rot=("z", ang, piv),
                      name=f"saw{side}{i}", key="csaw")
    return b


def clocara_sac():
    """The queen's lattice egg basket: copper bars in a grid around six gear eggs with amber bulb cores (glow)."""
    b = Body("clocara_sac", pal(), "clocara egg basket: copper lattice around six glowing gear eggs", tex=64)
    b.pose("main")

    def lattice(face, x, y, w, h):
        if x % 3 == 0 or y % 3 == 0:
            return "bronze.3" if y % 3 == 0 and face != "down" else "bronze.2"
        return None
    for i in range(6):
        x = 3 + (i % 3) * 3.5
        y = 3 + (i // 3) * 4.5
        b.box((x, y, 6.5), (x + 3, y + 3, 9.5), over(shade(["bronze.1", "bronze.2", "bronze.3"]), {
            "north": pts({(1, 1): AMBER_HI}), "south": pts({(1, 1): AMBER_HI})}), name=f"egg{i}", key="egg")
        b.box((x + 1, y + 1, 6.4), (x + 2, y + 2, 9.6), flat(AMBER), glow=15, name=f"core{i}", key="core")
    b.box((1.5, 1, 4.5), (14.5, 13, 11.5), lattice, name="basket")
    b.box((1, 0, 4), (15, 1, 12), flat("bronze.1"), name="base")
    return b


def clocara_gear():
    """Half ring of gear teeth standing like a crown over the queen's head (slow spin around its vertical axis)."""
    b = Body("clocara_gear", pal(), "clocara crown: ring of upright gear teeth, gold rim, spins slowly", tex=64)
    b.pose("main")
    import math
    for i in range(8):
        a = i * math.pi / 4
        cx, cz = 8 + 5 * math.cos(a), 8 + 5 * math.sin(a)
        hgt = 4 if i % 2 == 0 else 2.5
        b.box((cx - 1, 6, cz - 1), (cx + 1, 6 + hgt, cz + 1), over(shade(["bronze.1", "bronze.2", "gold.3"]), {}),
              name=f"tooth{i}", key=f"tooth{hgt}")
    b.box((3, 5, 3), (13, 6, 13), over(flat("gold.2"), {"up": lambda x, y, w, h: None if 2 <= x <= 7 and 2 <= y <= 7 else ("gold.3" if (x + y) % 2 else "gold.2")}),
          name="ring")
    return b


def rigs():
    return [
        echo_rat(), echo_rat("echo_rat_white", RAT_WHITE, wheat=True),
        breeze_hawk(),
        song_boar(reeds=5), song_boar("song_boar_gilded", c=BOAR_GILDED, reeds=5, note="gilded song boar: sunset-wheat mane, gold-rimmed tusks"),
        song_boar("reed_king", BOAR_KING, reeds=8, note="rare reed king: a reed bed growing on the back, white bristle face, violet tusk cord"),
        reed_wisp(),
        cog_spider(), cog_spider("saw_mother", saw=True, trim="vio.3", babies=3),
        rust_ooze(), rust_ooze("rust_ooze_verdigris", verdigris=True),
        clockwork_beetle(), clockwork_key(),
        scrap_colossus(),
        clocara(), clocara_sac(), clocara_gear(),
    ]
