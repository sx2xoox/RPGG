"""Legacy display rigs still worn by content mobs (docs/modules/mob_bodies.md, docs/modules/mob_remake.md §7).

Every other batch 1-4 / custom rig was replaced by the region remakes (mob_remake_<region>.py) and removed in the
2026-12-20 polish pass; what is left here is the five families the remake kept as they were:
  echo_rat (+ white)                      fields         (was mob_bodies_1_rigs.py)
  prism_scorpion (+ dusk), prism_matriarch, sand_burrower   dunes (was mob_bodies_2_rigs.py)
  bell_ember (+ cold), bell_ember_shard (+ cold)            belfry (was mob_bodies_4_rigs.py)

Model grammar: mob_bodies_common.Body (feet on y = 0, facing -Z, x centred on 8, 16 units = 1 block at part scale 1,
coordinates -16..32, every face tintindex 0 for the rig hurt flash). Run:
  python3 tools/pack/art/mob_bodies_legacy.py            models + atlases + items/mob_bodies_legacy.yml + preview
  python3 tools/pack/art/mob_bodies_legacy.py --check    build only
"""
from __future__ import annotations

import argparse
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402
from mob_bodies_common import Body, flat, over, pts, shade  # noqa: E402

ITEMS = ROOT / "resourcepack" / "items" / "mob_bodies_legacy.yml"
PREV = ROOT / "resourcepack" / "build" / "previews" / "mob_bodies" / "legacy"
HEADER = """Legacy mob rigs (docs/modules/mob_bodies.md, mob_remake.md §7): echo rats, prism scorpions, sand burrower, bell
embers. Written by tools/pack/art/mob_bodies_legacy.py: edit there. Every face carries tintindex 0 + the
custom_model_data tint (rig hurt flash)."""


def pal():
    return mb.palette()



# ============================================================================================ shared painters
def faces(base, **marks):
    """base painter + per-face mark functions fn(x, y, w, h) -> ref | None (``sides`` applies to all four sides)."""
    m = {}
    if "sides" in marks:
        for s in ("north", "south", "east", "west"):
            m[s] = marks["sides"]
    for k, v in marks.items():
        if k != "sides":
            m[k] = v
    return over(base, m)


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



# ============================================================================================ prism scorpion family
SAND = {"lit": "parch.4", "top": "parch.3", "side": "parch.2", "low": "dye_ochre.1", "belly": "rust.1",
        "seam": "dye_ochre.1", "ridge": "parch.5", "leg": "parch.2", "leg_lit": "parch.3", "joint": "dye_ochre.2",
        "eye": "ink.0", "fang": "ink.2",
        # prism faces: white / sky / violet (D band), the deep edge under each crystal
        "c_up": "parch.5", "c_a": "frost.1", "c_b": "vio.4", "c_c": "frost.2", "c_edge": "vio.2", "sting": "frost.1",
        "sting_hi": "frost.2", "trim": None}
DUSK = dict(SAND, lit="dye_ochre.3", top="rust.3", side="rust.2", low="rust.1", belly="rust.0", seam="rust.1",
            ridge="legendary.3", leg="rust.2", leg_lit="dye_ochre.3", joint="rust.1",
            c_up="fire.2", c_a="fire.1", c_b="hp.2", c_c="legendary.3", c_edge="hp.1", sting="fire.1",
            sting_hi="fire.2")
MATRIARCH = dict(SAND, trim="gold.3")


class Scaled:
    """Box writer that scales a base-units drawing by ``k`` around (8, 0, zc) (the prism matriarch)."""

    def __init__(self, b, k=1.0, zc=-4.0):
        self.b, self.k, self.zc = b, k, zc

    def p(self, v):
        x, y, z = v
        return (8 + (x - 8) * self.k, y * self.k, self.zc + (z - self.zc) * self.k)

    def box(self, frm, to, paint, rot=None, name="", key=None, glow=0, faces=mb.FACES):
        r = (rot[0], rot[1], self.p(rot[2])) if rot else None
        return self.b.box(self.p(frm), self.p(to), paint, faces=faces, rot=r, name=name, key=key, glow=glow)


def carapace(c, ridge=True):
    """Sandstone plate: lit top with a pale centre ridge, sides with a lit top row, the red-sand shadow along the
    bottom two rows, belly dark."""
    def f(face, x, y, w, h):
        if face == "up":
            if ridge and w >= 6 and x in (w // 2 - 1, w // 2):
                return c["ridge"]
            if y == 0 or y == h - 1:
                return c["top"]                                         # plate seam front/back
            return c["lit"]
        if face == "down":
            return c["belly"]
        if y == 0:
            return c["lit"]
        if h >= 4 and y >= h - 1:
            return c["belly"]
        if h >= 4 and y == h - 2:
            return c["low"]
        return c["side"]
    return f


def crystal(S, c, x, z, w, h, base_y, lean=None, name="cr", key=None):
    """Prism crystal: a w x w column (each side face a different prism colour, deep edge at the foot) capped by a
    half-width point. ``lean`` = (axis, angle) around the foot centre."""
    rot = (lean[0], lean[1], (x + w / 2, base_y, z + w / 2)) if lean else None
    side = {"north": c["c_a"], "west": c["c_up"], "south": c["c_c"], "east": c["c_b"]}

    def col(face, xx, yy, ww, hh):
        if face == "up":
            return c["c_up"]
        if face == "down":
            return c["c_edge"]
        if hh >= 3 and yy == hh - 1:
            return c["c_edge"]
        if ww >= 2 and xx == 0 and face in ("north", "south"):
            return c["c_up"]                                            # bright facet edge
        return side[face]
    body_h = h - max(1.0, h / 3)
    S.box((x, base_y, z), (x + w, base_y + body_h, z + w), col, rot=rot, name=name, key=key)
    t = w / 4

    def tip(face, xx, yy, ww, hh):
        return c["c_up"] if face in ("up", "west", "north") else side.get(face, c["c_c"])
    S.box((x + t, base_y + body_h, z + t), (x + w - t, base_y + h, z + w - t), tip, rot=rot, name=name + "_tip",
          key=None if key is None else key + "_tip")


# tail path in the y-z plane: (direction angle from +z (back) towards +y (up), length); 22.5-degree steps. The
# rest pose curls up from the abdomen and over the back in one even arc; the strike throws it over the head.
TAIL_REST = [(45, 3.0), (67.5, 3.0), (90, 3.0), (112.5, 3.0), (135, 2.75), (157.5, 2.5)]
TAIL_ATK = [(67.5, 3.0), (90, 3.25), (112.5, 3.25), (135, 3.25), (157.5, 3.0), (180, 3.0)]


def _seg(S, z0, y0, ang, ln, w, paint, name, key, x=8.0):
    """A w x w box of length ``ln`` (+0.5 overlap) starting at (z0, y0) and running along ``ang`` (22.5-degree
    steps): boxes along z cover 0-45 / 135-180 degrees, boxes along y the steeper directions, each turned at most 45
    degrees about x through its centre. Returns the end point."""
    dz, dy = math.cos(math.radians(ang)), math.sin(math.radians(ang))
    mz, my = z0 + dz * ln / 2, y0 + dy * ln / 2
    h, L = w / 2, (ln + 0.5) / 2
    a = ang % 180
    if a <= 45 or a >= 135:
        phi = -(a if a <= 45 else a - 180)
        frm, to = (x - h, my - h, mz - L), (x + h, my + h, mz + L)
    else:
        phi = 90 - a
        frm, to = (x - h, my - L, mz - h), (x + h, my + L, mz + h)
    S.box(frm, to, paint, rot=("x", phi, (x, my, mz)) if phi else None, name=name, key=key)
    return z0 + dz * ln, y0 + dy * ln


def tail(S, c, path, sting_dir, start=(15.0, 6.0), widths=(3.25, 3.25, 3.0, 3.0, 2.75, 2.75), fork=False):
    """Metasoma: segments along ``path`` in one smooth curl (22.5-degree turns), each joint a flush, darker ring so
    the bends close without knobs; a rounded telson bulb and a curved glass aculeus - its root along ``sting_dir``
    (225 = forward-down at rest, 247.5 = stabbing down on the strike) bending into a straight-down point.
    ``fork`` = two-pronged crystal sting (matriarch)."""
    z, y = start
    seg = carapace(c, ridge=False)
    ring = shade([c["seam"], c["joint"], c["side"]])
    for i, (ang, ln) in enumerate(path):
        w = widths[min(i, len(widths) - 1)]
        z1, y1 = _seg(S, z, y, ang, ln, w, seg, f"tail{i}", f"tail{w}_{ln}_{ang % 180 <= 45 or ang % 180 >= 135}")
        if i < len(path) - 1:
            j = w / 2 - 0.05                                            # flush ring: closes the bend, no knob
            S.box((8 - j, y1 - j, z1 - j), (8 + j, y1 + j, z1 + j), ring, name=f"tail_joint{i}", key=f"tj{w}")
        z, y = z1, y1
    # telson: a rounded venom bulb (core + narrower caps), glass aculeus curving down out of its front
    S.box((6.25, y - 1.75, z - 1.5), (9.75, y + 1.5, z + 1.75), carapace(c, ridge=False), name="telson",
          key="telson")
    S.box((6.75, y - 2.25, z - 1.0), (9.25, y + 2.0, z + 1.25), shade([c["low"], c["side"], c["top"]]),
          name="telson_cap", key="telson_cap")
    sting_paint = lambda f, xx, yy, ww, hh: c["sting_hi"] if f in ("up", "west", "north") or yy == 0 else c["sting"]  # noqa: E731
    for dx in ((-1.0, 1.0) if fork else (0.0,)):
        bz, by = z - 1.5 * (1 if sting_dir == 225 else 0.6), y - 1.25
        ez, ey = _seg(S, bz, by, sting_dir, 3.0, 1.25, sting_paint, f"sting{dx}", f"sting{sting_dir}", x=8 + dx)
        _seg(S, ez, ey, 270, 2.25, 0.75, flat(c["sting_hi"]), f"sting_pt{dx}", "sting_pt", x=8 + dx)


def claw(S, c, side, open_):
    """Pedipalp: upper arm angled forward and out, a broad palm and two fingers (open for the attack)."""
    sx = 1 if side > 0 else -1
    ax = 12 if side > 0 else 4                                          # shoulder on the prosoma's front corner
    arm = carapace(c, ridge=False)
    # upper arm (forward, turned 22.5 out)
    S.box((ax - 1, 4.5, -6), (ax + 1, 6.5, -1), arm, rot=("y", -22.5 * sx, (ax, 5.5, -1)), name=f"arm{side}",
          key="arm")
    # palm: outside the arm end
    px = ax + 1.9 * sx
    trim = c["trim"]

    def palm(face, x, y, w, h):
        if trim and face in ("up", "north", "east", "west") and (y == 0 or (face == "up" and x in (0, w - 1))):
            return trim                                                 # gold rim (matriarch)
        return arm(face, x, y, w, h)
    S.box((px - 2.25, 3.5, -11), (px + 2.25, 7.5, -6), palm, name=f"palm{side}", key="palm")
    # fingers: fixed (inner) and movable (outer); open = turned apart around their roots
    fin = carapace(c, ridge=False)
    a = 22.5 if open_ else 0
    for k, (x0, x1) in enumerate(((px - 2.0, px - 0.5), (px + 0.5, px + 2.0))):
        inner = (k == 0) == (side > 0)
        ang = (a if inner else -a) * (1 if side > 0 else 1)
        S.box((x0, 4.0, -15), (x1, 6.5, -11), fin, rot=("y", ang if side > 0 else -ang, ((x0 + x1) / 2, 5, -11)),
              name=f"finger{side}{k}", key="finger")
        S.box((x0 + 0.25, 4.25, -15.75), (x1 - 0.25, 5.5, -15), flat(c["seam"]),
              rot=("y", ang if side > 0 else -ang, ((x0 + x1) / 2, 5, -11)), name=f"fingertip{side}{k}", key="ftip")


def scorpion_legs(S, c, step):
    """Four pairs of thin sandstone legs: upper segment out and up 22.5 degrees, a dark joint, the lower segment
    down to the ground splayed outward. Walk frames shift alternate legs forward and back."""
    up = shade([c["low"], c["leg"], c["leg_lit"]])
    for side in (-1, 1):
        for i, z in enumerate((0.0, 3.0, 6.0, 9.0)):
            ph = 1 if (i % 2 == 0) == (side > 0) else -1
            dz = step * ph
            px = 12.5 if side > 0 else 3.5
            ln = 5.0 - abs(i - 1.5) * 0.4
            ua = 22.5 if side > 0 else -22.5
            x0, x1 = (px, px + ln) if side > 0 else (px - ln, px)
            S.box((x0, 5.5, z + dz), (x1, 6.5, z + 1 + dz), up, rot=("z", ua, (px, 6, z + 0.5 + dz)), name=f"lu{side}{i}",
                  key=f"lu{ln}")
            kx = px + ln * math.cos(math.radians(22.5)) * side
            ky = 6 + ln * math.sin(math.radians(22.5))
            S.box((kx - 0.75, ky - 0.75, z - 0.25 + dz), (kx + 0.75, ky + 0.75, z + 1.25 + dz),
                  shade([c["low"], c["joint"], c["leg"]]), name=f"lk{side}{i}", key="lk")
            lo = ky / math.cos(math.radians(22.5))
            S.box((kx - 0.5, ky - lo, z + 0.1 + dz), (kx + 0.5, ky, z + 0.9 + dz),
                  over(up, {f: (lambda X, Y, W, H: c["low"] if Y >= H - 2 else None) for f in mb.SIDES}),
                  rot=("z", ua, (kx, ky, z + 0.5 + dz)), name=f"ll{side}{i}", key=f"ll{round(lo, 2)}")


def scorpion(ident, c, note, k=1.0, crown=False, tex=128, zc=-4.0):
    """Sand-coloured segmented scorpion on a spider base: prosoma with the eye row, four mesosoma plates, three
    (or the matriarch's seven-crystal crown) prism crystals on the back, two big pedipalp claws, a five-segment tail
    raised high over the back ending in a glass sting. Frames: main, a, b (gait), atk (tail strikes forward over the
    head, claws open)."""
    b = Body(ident, pal(), note, tex=tex)
    S = Scaled(b, k, zc)
    plate = carapace(c)
    for name, step, atk in (("main", 0, False), ("a", 1.25, False), ("b", -1.25, False), ("atk", 0, True)):
        b.pose(name)
        # prosoma + eye row
        eyes = {"north": lambda x, y, w, h: (c["eye"] if y in (1, 2) and x in (1, 2, w - 3, w - 2) else
                                            ("parch.5" if y == 0 and x in (2, w - 3) else None))}
        S.box((4, 3, -3), (12, 8, 4), over(plate, eyes), name="prosoma", key="prosoma")
        S.box((6, 3, -4), (7.5, 4.75, -3), flat(c["fang"]), name="chel_l", key="chel")
        S.box((8.5, 3, -4), (10, 4.75, -3), flat(c["fang"]), name="chel_r", key="chel")
        # mesosoma plates, widest in the middle
        for i, (z0, x0, h0) in enumerate(((4, 3, 8.5), (7, 2.5, 9), (10, 3, 8.75), (13, 4, 8))):
            S.box((x0, 3, z0), (16 - x0, h0, z0 + 3.25), plate, name=f"meso{i}", key=f"meso{i}")
        # crystals on the back
        if crown:
            # seven-crystal cluster: a ring of six leaning outward round a tall centre spire
            crystal(S, c, 7, 8.5, 2.5, 9, 8.75, None, "crown_c", "cc")
            for j, (x, z, h, lean) in enumerate(((4.5, 6.5, 6, ("z", 22.5)), (9.5, 6.5, 6, ("z", -22.5)),
                                                 (4.25, 10.5, 5, ("z", 22.5)), (10, 10.5, 5, ("z", -22.5)),
                                                 (7.25, 5.25, 5, ("x", -22.5)), (7.25, 12, 6, ("x", 22.5)))):
                crystal(S, c, x, z, 2, h, 8.5, lean, f"crown{j}", f"cr{h}")
        else:
            crystal(S, c, 7, 8, 2.5, 7, 8.75, ("x", 22.5), "cr_mid", "crm")
            crystal(S, c, 4.25, 5.5, 2, 5, 8.25, ("z", 22.5), "cr_l", "crs")
            crystal(S, c, 9.75, 10.5, 2, 5.5, 8.5, ("z", -22.5), "cr_r", "crs2")
        tail(S, c, TAIL_ATK if atk else TAIL_REST, 247.5 if atk else 225, fork=crown)
        claw(S, c, 1, atk)
        claw(S, c, -1, atk)
        scorpion_legs(S, c, step)
    return b



# ============================================================================================ sand burrower
def sand_burrower():
    """Seven-segment sand worm (~2.4 blocks long at its 2.6 content scale, drawn at final size): sandstone back,
    red-sandstone underside, sand caked on the lower third as if half buried, a round mouth on the front of the head
    segment ringed with glass teeth (a star seen from the front). Frames: main, a, b (S curve), atk (head reared,
    teeth flared open)."""
    b = Body("sand_burrower", pal(), "sand burrower: seven-segment sand worm, glass-toothed round mouth", tex=128)
    segs = [  # (length, width, height)
        (6, 10, 9), (5.5, 11, 10), (5.5, 11.5, 10), (5.5, 11, 9.5), (5, 9.5, 8.5), (4.5, 8, 7), (4, 6, 5)]

    def plate(face, x, y, w, h):
        if face == "up":
            if y == 0:
                return "rust.2"                                         # seam to the segment in front
            return "parch.4" if x in (w // 2 - 1, w // 2) else "parch.3"
        if face == "down":
            return "rust.1"
        if face in ("east", "west") and x == (w - 1 if face == "east" else 0) and y < h - max(2, h // 3):
            return "rust.1"                                             # seam column at the segment's front edge
        if y == 0:
            return "parch.4"
        if y >= h - max(2, h // 3):                                       # caked sand on the lower third
            if y == h - max(2, h // 3) and x % 3 == 1:
                return "dye_ochre.3"                                    # ragged top edge of the cake
            return "parch.3" if (x + y) % 4 else "parch.2"
        if y == 1:
            return "dye_ochre.3"
        return "rust.2" if face in ("north", "south") and (x == 0 or x == w - 1) else "dye_ochre.2"

    def mouth(face, x, y, w, h):
        if face == "north":
            cx, cy = (w - 1) / 2, (h - 1) / 2 - 0.5
            d = math.hypot(x - cx, (y - cy) * 1.1)
            if d < 2.2:
                return "ink.0"
            if d < 3.2:
                return "rust.0"
        return plate(face, x, y, w, h)

    for name in ("main", "a", "b", "atk"):
        b.pose(name)
        curve = {"main": [0] * 7, "a": [0, 0.75, 1.5, 1.25, 0, -1.25, -1.75],
                 "b": [0, -0.75, -1.5, -1.25, 0, 1.25, 1.75], "atk": [0] * 7}[name]
        turn = {"main": [0] * 7, "a": [0, 22.5, 0, -22.5, -22.5, 0, 22.5],
                "b": [0, -22.5, 0, 22.5, 22.5, 0, -22.5], "atk": [0] * 7}[name]
        z = -10.0
        for i, (ln, w, h) in enumerate(segs):
            dx = curve[i]
            x0 = 8 - w / 2 + dx
            y0 = 0
            rot = None
            if name == "atk" and i == 0:
                rot = ("x", 22.5, (8, 0, z + ln))                       # head reared up off the ground
            elif turn[i]:
                rot = ("y", turn[i], (8 + dx, h / 2, z + ln / 2))
            paint = mouth if i == 0 else plate
            b.box((x0, y0, z), (x0 + w, y0 + h, z + ln + 0.5), paint, rot=rot, name=f"seg{i}", key=f"seg{i}")
            b.box((x0 + 1.5, y0 + h, z + 0.75), (x0 + w - 1.5, y0 + h + 1.25, z + ln - 0.25), shade(["dye_ochre.2", "parch.3", "parch.4"]),
                  rot=rot, name=f"dome{i}", key=f"dome{i}")
            if i == 0:
                # glass teeth round the mouth: eight points, a star from the front (flared out on atk)
                cy = h / 2 + 0.25
                for t in range(8):
                    a = math.radians(t * 45)
                    rr = 3.5 if name != "atk" else 4.1
                    tx, ty = 8 + dx + rr * math.sin(a), cy + rr * math.cos(a)
                    tooth = lambda f, X, Y, W, H: "parch.5" if f in ("up", "north") else "frost.1"  # noqa: E731
                    big = t % 2 == 0
                    s = 0.85 if big else 0.6
                    ln_t = 2.5 if big else 1.5
                    b.box((tx - s, ty - s, z - ln_t), (tx + s, ty + s, z + 0.25), tooth, rot=rot, name=f"tooth{t}",
                          key=f"tooth{big}")
            z += ln
        # little tail spike
        b.box((7.25 + curve[6], 1, z), (8.75 + curve[6], 3, z + 2.5), plate, name="tail_tip", key="tail_tip")
    return b



BRONZE = ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
GOLD = ["gold.1", "gold.2", "gold.3", "gold.4"]
STONE = ["ink.1", "ink.2", "ink.3", "steel.0"]


def verdigris(cols=(1, 5), dark="cyan.1", lit="cyan.2"):
    """Verdigris runs down fixed columns from the top edge (longer every other column), lit head of each run."""
    def m(x, y, w, h):
        for i, c in enumerate(cols):
            if x % 8 == c:
                run = h * (0.7 if i % 2 == 0 else 0.45)
                if y < run:
                    return lit if y == 0 else dark
        return None
    return m


# ============================================================================================ bell ember
def bell_ember(ident="bell_ember", cold=False):
    """A piece of the broken great bell that never cooled: a small whole-bell silhouette (lip, sound bow, waist,
    shoulder, crown) torn open down the front and broken off at one shoulder; the tear shows the bell's insides glowing
    like a forge (fire - the one accent), hot cracks run from it, embers trail below. Bell bronze with an engraved gold
    band and verdigris runs. ``cold``: verdigris-heavy, the insides glow ice blue."""
    glow = ["frost.0", "frost.1", "frost.2"] if cold else ["fire.0", "fire.1", "fire.2"]
    body = ["bronze.0", "cyan.1", "cyan.2", "bronze.3"] if cold else ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
    note = ("cold bell shard: verdigris bell bronze torn open, ice-blue glowing insides" if cold
            else "bell ember: small bell torn open down the front, glowing insides, hot cracks, ember tail")
    b = Body(ident, pal(), note, tex=128)
    green = verdigris((3,), "cyan.1" if not cold else "bronze.1", "cyan.2" if not cold else "bronze.2")

    def tier_paint(hole_rows=(), band=False):
        def north(x, y, w, h):
            c = (w - 1) / 2
            for yy, lo, hi in hole_rows:
                if y == yy and lo <= x - c <= hi:
                    return "ink.0"                             # the tear (the glow box sits in it)
            if band and y == 0:
                return "gold.3" if x % 2 else "gold.2"
            return green(x, y, w, h)

        def side(x, y, w, h):
            if band and y == 0:
                return "gold.3" if x % 2 else "gold.2"
            return green(x, y, w, h)
        return faces(shade(body), north=north, east=side, west=side, south=side)
    for name, tail in (("main", 0), ("b", 1), ("atk", 2)):
        b.pose(name)
        # whole-bell silhouette (the right shoulder and crown broken off)
        b.box((1.5, 1.0, 1.5), (14.5, 3.0, 14.5), faces(shade(body), sides=lambda x, y, w, h: "gold.3" if y == 0 else None),
              name="lip", key="lip")
        b.box((2.0, 3.0, 2.0), (14.0, 5.0, 14.0), tier_paint([(0, -1.5, 2.5), (1, -2.5, 3.5)], band=True),
              name="bow", key="bow")
        b.box((3.0, 5.0, 3.0), (13.0, 10.0, 13.0), tier_paint([(0, -3, 3.5), (1, -3, 3), (2, -2, 3), (3, -1, 2), (4, 0, 2)]),
              name="waist", key="waist")
        b.box((3.6, 10.0, 3.6), (12.4, 13.0, 12.4), tier_paint([(0, 0, 1.5), (1, 0.5, 1.5)]), name="upper", key="upper")
        b.box((4.4, 13.0, 4.4), (9.0, 14.6, 11.6), shade(body), name="shoulder", key="shoulder")
        b.box((5.4, 14.6, 6.0), (8.4, 16.0, 10.0), shade(body), name="crown", key="crown")
        # broken shoulder: the glowing cut where the right half of the top came away
        b.box((9.0, 13.0, 4.4), (12.4, 13.5, 11.6), flat(glow[1]), glow=15, name="cut", key="cut")
        b.box((8.4, 14.6, 6.0), (9.0, 16.0, 10.0), flat(glow[1]), glow=15, name="cut2", key="cut2")
        # the glowing insides seen through the tear, and the hot cracks running out of it
        inner = glow[2] if tail == 2 else glow[1]
        b.box((6.4, 4.2, 2.75), (10.6, 9.6, 3.05), faces(flat(inner), north=lambda x, y, w, h: glow[2] if y in (2, 3) else None),
              glow=15, name="insides", key=f"insides{tail == 2}")
        b.box((6.4, 3.0, 1.75), (8.4, 4.0, 2.05), flat(glow[1]), glow=15, name="crack0", key="crack0")
        b.box((10.4, 9.8, 3.35), (11.2, 11.6, 3.65), flat(glow[1]), glow=15, name="crack1", key="crack1")
        if tail == 2:
            # attack: the broken top and the tear flare up
            for i, (x0, y0, z0, hgt) in enumerate(((9.4, 13.5, 6.0, 3.0), (10.8, 13.5, 8.8, 4.0), (7.6, 9.8, 2.2, 2.0))):
                b.box((x0, y0, z0), (x0 + 1.6, y0 + hgt, z0 + 1.6), flat(glow[2] if i % 2 else glow[1]), glow=15,
                      name=f"flame{i}", key=f"flame{i}")
        # ember tail below (flickers between the rest and walk frames, flares on attack)
        drops = ((7, -1.5, 2.0), (8.4, -4.2, 1.4), (7.2, -6.4, 0.9)) if tail != 1 else \
            ((8.2, -1.2, 2.0), (7.0, -3.8, 1.4), (8.3, -6.0, 0.9))
        if tail == 2:
            drops = ((6.6, -2.0, 2.6), (8.6, -5.0, 1.8), (7.0, -8.0, 1.2), (9.0, -10.0, 0.8))
        for i, (cx, cy, s) in enumerate(drops):
            col = glow[1] if i == 0 else (glow[2] if i == 1 else glow[0])
            b.box((cx - s / 2, cy - s / 2, 6.5 - s / 2), (cx + s / 2, cy + s / 2, 6.5 + s / 2), flat(col), glow=15,
                  name=f"ember{i}", key=f"ember{i}")
    return b


def bell_ember_shard(ident="bell_ember_shard", cold=False):
    """Three small bell-bronze chips orbiting the shard (the part spins), each with a glowing broken edge."""
    glow = "frost.1" if cold else "fire.1"
    body = ["bronze.0", "cyan.1", "cyan.2", "bronze.3"] if cold else BRONZE
    b = Body(ident, pal(), ("cold " if cold else "") + "bell ember chips: three orbiting bronze chips with glowing edges")
    b.pose("main")
    for i in range(3):
        a = math.radians(i * 120 + 15)
        cx, cz = 8 + 9 * math.cos(a), 8 + 9 * math.sin(a)
        cy = 8 + (-2.5, 1.5, 4.0)[i]
        b.box((cx - 1.2, cy - 1.6, cz - 0.5), (cx + 1.2, cy + 1.6, cz + 0.5), shade(body),
              rot=("y", (22.5, -22.5, 45)[i], (cx, cy, cz)), name=f"chip{i}", key="chip")
        b.box((cx - 1.2, cy + 1.6, cz - 0.5), (cx + 1.2, cy + 2.0, cz + 0.5), flat(glow),
              rot=("y", (22.5, -22.5, 45)[i], (cx, cy, cz)), glow=15, name=f"edge{i}", key="edge")
    return b




def rigs():
    return [echo_rat(), echo_rat("echo_rat_white", RAT_WHITE, wheat=True),
            scorpion("prism_scorpion", SAND, "prism scorpion: sandstone segmented scorpion, three prism crystals, raised "
                     "glass-sting tail, big claws"),
            scorpion("prism_scorpion_dusk", DUSK, "dusk prism scorpion: red-sand carapace, orange and red crystals"),
            scorpion("prism_matriarch", MATRIARCH, "prism matriarch: seven-crystal crown, forked glass sting, gold claw "
                     "trim", k=1.3, crown=True, tex=256, zc=-17.0),
            sand_burrower(),
            bell_ember(), bell_ember("bell_ember_cold", cold=True), bell_ember_shard(),
            bell_ember_shard("bell_ember_shard_cold", cold=True)]


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--no-preview", action="store_true")
    a = ap.parse_args(argv)
    bs = rigs()
    if a.check:
        print(f"OK (check): {len(bs)} rigs")
        return 0
    mb.write_bodies(bs, ITEMS, HEADER)
    if not a.no_preview:
        PREV.mkdir(parents=True, exist_ok=True)
        for i in range(0, len(bs), 4):
            mb.body_sheet(bs[i:i + 4], PREV / f"rigs_{i // 4 + 1}.png")
    print(f"wrote {len(bs)} rigs")
    return 0


if __name__ == "__main__":
    sys.exit(main())
