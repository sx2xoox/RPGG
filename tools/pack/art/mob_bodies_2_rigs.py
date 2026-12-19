"""R rigs (hidden-base display bodies) of mob bodies batch 2 (docs/modules/mob_bodies.md §5.3 유리 사구, §5.4 침묵의 설원),
plus Isera's H+P set (3D head, back fan and skirt parts on the visible evoker; §4.5 alternative - no base swap).

Model grammar = mob_bodies_common.Body (cosmetic_models): feet on y = 0, facing -Z, x centred on 8, +x = the body's right,
16 units = 1 block, coordinates in -16..32, rotations on one axis in 22.5 degree steps, every face tintindex 0 (hurt tint).

Authoring scale per builder (content ``body.parts[].scale`` / ``at`` follow from it, blocks at base scale 1):
  base units   drawn for the vanilla body at scale 1 -> part scale 1.0, the rig multiplies by the mob's scale
               (scorpions, wraiths, sand breeze, Isera's parts)
  final size   drawn at the in-game size of the mob's content scale -> part scale 1 / content scale
               (sand burrower 2.6, rime wing 1.2) so the texel density matches vanilla mobs
  ``k``        the prism matriarch is the scorpion drawn 1.3x bigger (more texels, crown cluster) at part scale 1.3 / 2.1
A part's model centre (8, 8, 8) sits at ``at``; ``at.y`` = 0.5 x part scale puts model y = 0 on the ground.

Builders return Body objects (frames: main, walk a/b or b, atk / up/down). ``rigs()`` lists everything this module draws.
"""
from __future__ import annotations

import math

import mob_bodies_common as mb
from mob_bodies_common import Body, flat, over, shade


def pal():
    return mb.palette()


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


# ============================================================================================ glass wraith family
GLASS = "frost.1@175"
GLASS_HI = "cyan.5@205"
GLASS_LO = "frost.0@190"
CRACK = "parch.5@235"


def glass(face, x, y, w, h):
    """Sky glass: translucent body, lit rims (top row / up face), a darker bottom row, sparse bright crack ticks."""
    if face == "up":
        return GLASS_HI
    if face == "down":
        return GLASS_LO
    if y == 0:
        return GLASS_HI
    if h >= 4 and y == h - 1:
        return GLASS_LO
    if (x * 3 + y * 5) % 11 == 0:
        return CRACK
    return GLASS


def face_pane(trim):
    """The face: a flat pane of cracked glass with a dark figure caught inside (head and shoulders), rim ``trim``."""
    rows = [
        "TTTTTTTT",
        "Tgg/gggT",
        "Tg.kk.gT",
        "Tg/kk.gT",
        "Tgkkkk/T",
        "Tkkkkkkg",
        "TkkkkkkT",
        "TTTTTTTT",
    ]
    keys = {"T": trim, "g": GLASS, ".": GLASS_HI, "/": CRACK, "k": "ink.1@225"}

    def f(face, x, y, w, h):
        if face in ("north", "south"):
            r = rows[min(7, y * 8 // h)]
            xx = min(7, x * 8 // w)
            if face == "south":
                xx = 7 - xx
            return keys[r[xx]]
        return trim
    return f


def wraith(ident, note, lord=False, tex=128):
    """Armless upper body of sky glass on a hidden vex: a broad glass chest narrowing to the waist, a cracked face
    pane with the shadow of the trapped person inside, three broken shard tails hanging below. The lord adds a fan
    cape of five mirror shards behind the shoulders and a gold-rimmed pane. Frames: main, b (shards sway), atk
    (leaning in, shards flared)."""
    b = Body(ident, pal(), note, tex=tex)
    trim = "gold.3" if lord else "frost.2"
    for name in ("main", "b", "atk"):
        b.pose(name)
        atk = name == "atk"
        sway = 22.5 if name == "b" else 0
        lean = ("x", -22.5, (8, 7, 8)) if atk else None
        b.box((4.5, 8, 6.5), (11.5, 12.5, 9.5), glass, rot=lean, name="chest", key="chest")
        b.box((3.25, 11.5, 6.25), (12.75, 13.5, 9.75), glass, rot=lean, name="shoulders", key="shoulders")
        b.box((5.5, 6, 7), (10.5, 8, 9), glass, rot=lean, name="waist", key="waist")
        b.box((7, 13.5, 7.25), (9, 14.25, 8.75), glass, rot=lean, name="neck", key="neck")
        # the face pane, tilted a little forward when lunging
        b.box((4.5, 14, 7.4), (11.5, 20, 8.6), face_pane(trim), rot=lean, name="pane", key="pane")
        # shard tails: three broken glass blades under the waist (outer two splay; b sways them, atk flares)
        for i, (x0, w, h, ang) in enumerate(((6, 1.5, 6.5, 22.5), (7.25, 1.5, 7.5, 0), (8.5, 1.5, 6, -22.5))):
            a = ang * (2 if atk and ang else 1) + (sway if i != 1 else -sway)
            a = max(-45, min(45, a))
            piv = (x0 + w / 2, 6.5, 8)
            b.box((x0, 6.5 - h, 7.5), (x0 + w, 6.5, 8.5), glass, rot=("z", a, piv) if a else None, name=f"shard{i}",
                  key=f"shard{h}")
            b.box((x0 + 0.4, 6.5 - h - 1.0, 7.75), (x0 + w - 0.4, 6.5 - h, 8.25), flat(GLASS_HI),
                  rot=("z", a, piv) if a else None, name=f"shard_tip{i}", key="shard_tip")
        # loose glass chips floating at the shoulders (they drift on b)
        dy = 0.75 if name == "b" else 0
        b.box((2, 13 + dy, 7.5), (3, 14 + dy, 8.5), flat(GLASS_HI), name="chip_r", key="chip")
        b.box((13, 12.5 - dy, 7.5), (14, 13.5 - dy, 8.5), flat(GLASS_HI), name="chip_l", key="chip")
        if lord:
            # fan cape: five mirror shards standing behind the shoulders, fanned like an open hand of cards
            fan_piv = (8, 8, 10.25)
            def mirror(f, x, y, w, h):
                if f == "up" or (f in ("north", "south") and y == 0):
                    return "parch.5"                                    # bright top edge
                if f in ("east", "west"):
                    return "vio.4"
                if f == "south":
                    return "frost.2" if (x + y) % 4 else "parch.5"
                return "frost.1" if x < w - 1 else "frost.2"            # mirror face, one bright facet column
            for j, ang in enumerate((-45, -22.5, 0, 22.5, 45)):
                hgt = 12 if ang == 0 else (10.5 if abs(ang) < 45 else 8.5)
                b.box((6.5, 8, 9.9), (9.5, 8 + hgt, 10.6), mirror, rot=("z", ang, fan_piv) if ang else None,
                      name=f"fan{j}", key=f"fan{hgt}")
                b.box((7.25, 8 + hgt, 10.0), (8.75, 9.5 + hgt, 10.5), flat("parch.5"),
                      rot=("z", ang, fan_piv) if ang else None, name=f"fan_tip{j}", key="fan_tip")
    return b


def wraith_shard():
    """Two broken mirror-glass shards orbiting the wraith lord (the part spins round its own centre, the shards sit
    13 units out on either side). Each shard is a thin translucent pane stepped to a jagged point at both ends, the
    panes tilted opposite ways so the pair never lines up into a plank while it turns: sky glass faces with a bright
    diagonal glint, every edge a bright rim (no grey or opaque face from any angle)."""
    b = Body("wraith_shard", pal(), "wraith lord: two orbiting broken glass shards (spinning part)")
    b.pose("main")

    def pane(f, x, y, w, h):
        if f in ("north", "south"):
            if x == 0 or x == w - 1 or y == 0:
                return GLASS_HI                                         # bright rim
            if (x + y) % 4 == 1:
                return CRACK                                            # diagonal glint
            return GLASS
        return GLASS_HI                                                 # thin edges catch the light
    # (y0, y1, x offset from the shard's left, width): jagged steps from a short stub to the long point
    steps = ((2.5, 4.0, 1.0, 2.0), (4.0, 7.0, 0.0, 4.0), (7.0, 9.5, 0.5, 3.0), (9.5, 11.5, 1.5, 2.0),
             (11.5, 13.0, 2.25, 1.0))
    for i, x in enumerate((-6.5, 20.5)):
        rot = ("z", 22.5, (x + 2, 8, 8)) if i else ("x", 22.5, (x + 2, 8, 8))
        for k, (y0, y1, dx, w) in enumerate(steps):
            xx = x + (dx if i else 4 - dx - w)                           # the second shard is mirrored
            b.box((xx, y0, 7.75), (xx + w, y1, 8.25), pane, rot=rot, name=f"shard{i}_{k}", key=f"s{k}")
    return b


# ============================================================================================ sand breeze
BRASS = ["bronze.1", "bronze.2", "bronze.3"]


def sand_breeze_mask():
    """The laughing festival mask in the eye of the whirl: brass face with closed, arched (smiling) eyes, a wide grin
    with up-turned corners, red-lacquered cheeks, a sun-ray crest on the brow and a crack running from the right brow
    down to the chin. Below it a thin twisting sand tail down to the ground. Frames: main, b (tail twists), atk (eyes
    and grin blaze with the charge - a glowing overlay just in front of the face)."""
    b = Body("sand_breeze_mask", pal(), "sand breeze: cracked laughing brass festival mask with a sand tail")
    face_rows = [
        "..bBBBBb..",
        ".bBBHBBBb.",
        "bBBHBBBcBb",
        "BBBBBBcBBB",
        "BkkBBBckkB",
        "kBBkBcBBBk",
        "BBBBBcBBBB",
        "rrBBcBBBrr",
        "BkBBcBBBkB",
        "BBkkkkkkBB",
        ".bBkkkkBb.",
        "..bBcBBb..",
    ]
    glow_rows = [r.replace("B", ".").replace("b", ".").replace("H", ".").replace("c", ".").replace("r", ".")
                 for r in face_rows]
    keys = {"B": "gold.3", "b": "gold.2", "H": "gold.4", "k": "ink.0", "c": "ink.2", "r": "cloth.2", ".": None}

    def grid(rows, kmap):
        def f(face, x, y, w, h):
            if face == "north":
                r = rows[min(len(rows) - 1, y * len(rows) // h)]
                return kmap[r[min(9, x * 10 // w)]]
            if face == "up":
                return "gold.4"
            if face == "down":
                return "gold.1"
            if face == "south":
                return "gold.2"
            return "gold.4" if y == 0 else "gold.3"
        return f

    sand = lambda f, x, y, w, h: "parch.4" if f == "up" or y == 0 else ("dye_ochre.2" if (x + y) % 3 == 0 else "parch.3")  # noqa: E731
    for name in ("main", "b", "atk"):
        b.pose(name)
        b.box((3, 17, 6.5), (13, 29, 8.5), grid(face_rows, keys), name="mask", key="mask")
        if name == "atk":
            b.box((3, 17, 6.4), (13, 29, 6.45), grid(glow_rows, {"k": "lightning.2", ".": None}), faces=("north",),
                  name="blaze", key="blaze", glow=15)
        # cheeks bulge
        b.box((3.5, 20, 6), (5.5, 22, 6.5), shade(["gold.2", "gold.3", "gold.4"]), name="cheek_r", key="cheek")
        b.box((10.5, 20, 6), (12.5, 22, 6.5), shade(["gold.2", "gold.3", "gold.4"]), name="cheek_l", key="cheek")
        # sun-ray crest on the brow
        for i, ang in enumerate((-45, -22.5, 0, 22.5, 45)):
            hgt = 3.5 if ang == 0 else 2.5
            b.box((7.5, 28.5, 7), (8.5, 28.5 + hgt, 7.75), shade(["gold.2", "gold.3", "gold.4"]),
                  rot=("z", ang, (8, 28, 7.4)) if ang else None, name=f"ray{i}", key=f"ray{hgt}")
        # tail: puffs stepping down and twisting (b mirrors the offsets)
        tw = -1 if name == "b" else 1
        for i, (y0, w, dx) in enumerate(((11, 3.5, 0.5), (7.5, 3, -0.75), (4, 2.5, 1), (1, 2, -0.5), (-0.5, 1.5, 0.25))):
            x0 = 8 - w / 2 + dx * tw
            b.box((x0, y0, 8 - w / 2), (x0 + w, y0 + 3.5, 8 + w / 2), sand, name=f"tail{i}", key=f"tail{w}")
    return b


def sand_breeze_ring(i):
    """One of the three counter-rotating sand bands (octagon of eight band segments, two of them missing so the spin
    reads; bright and dark streaks run along the band). Radius 7 / 5.5 / 4 for rings 0 (top) to 2 (bottom)."""
    r = (7.0, 5.5, 4.0)[i]
    b = Body(f"sand_breeze_ring_{i}", pal(), f"sand breeze: sand band ring {i} (spinning part)")
    b.pose("main")

    def band(face, x, y, w, h):
        if face == "up":
            return "parch.4"
        if face == "down":
            return "dye_ochre.1"
        if y == 0:
            return "parch.4"
        if (x + 2 * y) % 5 == 0:
            return "dye_ochre.2"                                        # dark streak
        if (x + 2 * y) % 5 == 2:
            return "parch.5"                                            # bright streak
        return "parch.3"
    seg = 2 * r * math.tan(math.radians(22.5)) + 0.5                    # side length of the octagon (+overlap)
    th, hgt = 1.25, 2.0 if i < 2 else 1.5
    missing = ((1, 5), (2, 7), (3, 6))[i]
    for k in range(8):
        if k in missing:
            continue
        ang = k * 45
        cx = 8 + r * math.sin(math.radians(ang))
        cz = 8 - r * math.cos(math.radians(ang))
        # segment k: tangent to the circle; even k axis-aligned, odd k turned 45 degrees about y
        base_ang = ang if k % 2 == 0 else ang - 45
        if base_ang % 180 == 0:
            frm, to = (cx - seg / 2, 7, cz - th / 2), (cx + seg / 2, 7 + hgt, cz + th / 2)
        else:
            frm, to = (cx - th / 2, 7, cz - seg / 2), (cx + th / 2, 7 + hgt, cz + seg / 2)
        rot = ("y", -45, (cx, 8, cz)) if k % 2 else None
        b.box(frm, to, band, rot=rot, name=f"seg{k}", key=f"seg{round(seg, 2)}")
    # a few grains flung off the band
    b.box((8 + r + 1, 8.5, 7.5), (8 + r + 2, 9.5, 8.5), flat("parch.4"), name="grain0", key="grain")
    b.box((8 - r - 2.5, 7, 9), (8 - r - 1.5, 8, 10), flat("parch.3"), name="grain1", key="grain2")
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


# ============================================================================================ rime wing
def rime_wing():
    """Snowstorm wraith on a hidden phantom (drawn at the 1.2 content scale): white translucent cloth wings whose
    outer edges break into stepped snowflake flecks, no body but a long frost crystal core (cool light - its one
    accent), three ragged cloth tatters trailing behind. Frames: main (glide), up, down."""
    b = Body("rime_wing", pal(), "rime wing: white translucent cloth wings, frost crystal core", tex=128)
    CL, CL_HI, CL_LO = "parch.5@205", "frost.2@215", "frost.1@195"

    def cloth(face, x, y, w, h):
        if face == "up":
            return CL_HI if y % 3 == 0 else CL                          # weave lines across the span
        if face == "down":
            return CL_LO if y % 3 == 0 else "frost.2@190"
        return CL_HI

    def core(face, x, y, w, h):
        if face == "up":
            return "cyan.5"
        if face == "down":
            return "frost.0"
        if x == 0 or y == 0:
            return "cyan.5"
        return "frost.1" if (x + y) % 3 else "frost.2"

    def wing(sign, ang):
        sx = 9.5 if sign > 0 else 6.5
        piv = (sx, 8, 8)
        r = ("z", ang * sign, piv) if ang else None

        def seg(x0, x1, z0, z1, nm, key, y0=7.75, y1=8.25):
            lo, hi = (x0, x1) if sign > 0 else (16 - x1, 16 - x0)
            b.box((lo, y0, z0), (hi, y1, z1), cloth, rot=r, name=f"{nm}{sign}", key=key)
        seg(9.5, 16, 3.5, 13, "inner", "inner")
        seg(16, 22, 4.5, 12, "mid", "mid")
        seg(22, 26, 5.5, 10.5, "outer", "outer")
        # stepped trailing edge breaking into flecks (snowflake scatter): detached squares beyond the edge
        for j, (x, z) in enumerate(((26.5, 6.5), (26.75, 9.0), (23.5, 12.75), (19.5, 13.5), (28, 8), (25, 13.75))):
            sz = 1.25 if j < 4 else 0.75
            seg(x, x + sz, z, z + sz, f"fleck{j}_", f"fleck{sz}", 7.75, 8.25)

    for name, ang in (("main", 0), ("up", 45), ("down", -22.5)):
        b.pose(name)
        # crystal core: a long hexagonal-ish prism with pointed ends (front and back)
        b.box((6, 6, 2.5), (10, 10, 12.5), core, name="core", key="core", glow=10)
        b.box((7, 7, -0.5), (9, 9, 2.5), core, name="core_front", key="core_f", glow=10)
        b.box((7.5, 7.5, 12), (8.5, 8.5, 15), core, name="core_back", key="core_b", glow=10)
        b.box((7.5, 10, 4.5), (8.5, 11.5, 10.5), core, name="core_ridge", key="core_r", glow=10)
        wing(1, ang)
        wing(-1, ang)
        # tatters trailing behind, waving with the beat
        for k, (x, ln) in enumerate(((6.5, 6), (7.75, 8), (9, 5.5))):
            t = (22.5 if (k % 2 == 0) == (name == "up") else -22.5) if name != "main" else 0
            b.box((x, 7.75, 12), (x + 0.75, 8.25, 12 + ln), cloth, rot=("x", t, (x, 8, 12)) if t else None,
                  name=f"tatter{k}", key=f"tatter{ln}")
    return b


# ============================================================================================ Mirror Queen Isera (R)
# Hidden evoker (no base swap: an invisible evoker draws nothing of its own), three rig parts in base units - the
# 1.6 boss scale multiplies them:
#   isera_body  feet on the ground: bell dress of white silk over a sandstone underskirt, gold-inlaid bodice with
#               a mirror diamond, bell sleeves, the mirror sceptre in her right hand, a sandstone cape sewn with
#               mirror sequins flaring at the back. Frames: main, a / b (hem sways), atk (sceptre thrust forward,
#               left arm flung out).
#   isera_head  neck part (turns with the evoker's head): warm brown face, long dark hair with gold beads, the
#               right half of the face behind a cracked mirror mask, a gold circlet with five broken mirror shards
#               (glow 12 - the boss's one lit accent).
#   isera_cape  the 16-block silhouette: a fan of seven broken mirror shards hovering behind her shoulders,
#               gold-backed, prism glints on the glass.
SILK, SILK_LIT, SILK_FOLD, SILK_DEEP = "dye_linen.3", "parch.5", "dye_linen.2", "dye_linen.1"
DSAND_LIT, DSAND, DSAND_FOLD = "dye_ochre.3", "parch.3", "dye_ochre.2"
SKIN = ["skin_c.0", "skin_c.1", "skin_c.2", "skin_c.3"]
HAIR = ["hair_dark.0", "hair_dark.1", "hair_dark.2", "hair_dark.3"]
GOLD = ["gold.2", "gold.3", "gold.4"]
MIRROR = {"glass": "frost.1", "mid": "cyan.4", "deep": "cyan.3", "glint": "frost.2", "white": "parch.5",
          "prism": "vio.4"}
# skirt tiers: (y0, y1, half width x, half depth z) - half-texel steps so the bell reads smooth, not as tiers
SKIRT = [(12.0, 14.5, 3.5, 2.5), (10.0, 12.0, 4.0, 3.0), (8.0, 10.0, 4.5, 3.5), (6.0, 8.0, 5.0, 4.0),
         (4.0, 6.0, 5.5, 4.5), (2.0, 4.0, 6.0, 5.0), (0.0, 2.0, 6.5, 5.5)]


def _skirt_paint(y1):
    """One skirt tier, painted by absolute height so the seven tiers read as one bell: vertical pleats of white
    silk darkening toward the hem, a gold embroidered hem row, and on the front the overskirt parting in an
    inverted V over the sandstone underskirt (gold edges on the opening)."""
    def f(face, x, y, w, h):
        ya = y1 - y - 0.5                                               # absolute height of this texel row
        if face == "up":
            return SILK_FOLD                                            # 0.5 rim, painted down a step so the
            #                                                             lit top face matches the shaded front
        if face == "down":
            return "dye_linen.0"
        if ya < 0.75:
            return "gold.3" if x % 2 else "gold.2"                      # embroidered hem
        if face == "north":
            half = (14.5 - ya) * 0.24                                   # the opening widens toward the hem
            d = abs(x + 0.5 - w / 2)
            if d < half - 0.5:
                return DSAND_FOLD if x % 2 else DSAND_LIT                 # underskirt pleats
            if d < half + 0.5:
                return "gold.3"                                         # gold edge of the opening
        deep = ya < 5
        fold = x % 3 == 0
        if ya > 13.5:
            return SILK_LIT
        if fold:
            return SILK_DEEP if deep else SILK_FOLD
        return SILK_FOLD if deep and x % 3 == 1 else SILK
    return f


def _arm(b, side, pose, name):
    """Sleeve + bell cuff + hand. side = +1 right (+x), -1 left. pose: 'rest' (hanging, turned 22.5 out),
    'thrust' (right arm straight forward at shoulder height), 'fling' (left arm out sideways)."""
    sx = 12.0 if side > 0 else 4.0                                      # shoulder joint x
    sleeve = lambda f, x, y, w, h: SILK_LIT if f == "up" or y == 0 else (SILK_FOLD if x == w - 1 else SILK)  # noqa: E731

    def cuff(f, x, y, w, h):
        if f == "down":
            return DSAND_FOLD                                            # sandstone lining inside the bell
        if f == "up":
            return SILK
        if y == h - 1:
            return "gold.3"                                             # gold edge
        return SILK_FOLD if x % 3 == 0 else SILK
    hand = shade(SKIN)
    if pose == "rest":
        rot = ("z", 22.5 * side, (sx, 22.5, 8))
        x0 = sx - 0.5 if side > 0 else sx - 2.0
        b.box((x0, 16.5, 6.75), (x0 + 2.5, 22.5, 9.25), sleeve, rot=rot, name=f"{name}_sleeve", key="sleeve")
        b.box((x0 - 0.5, 13.5, 6.25), (x0 + 3.0, 16.5, 9.75), cuff, rot=rot, name=f"{name}_cuff", key="cuff")
        b.box((x0 + 0.25, 12.0, 7.0), (x0 + 2.25, 13.5, 9.0), hand, rot=rot, name=f"{name}_hand", key="hand")
    elif pose == "thrust":                                              # forward along -z at shoulder height
        x0 = sx - 0.5
        b.box((x0, 20.0, 1.5), (x0 + 2.5, 22.5, 8.5), sleeve, name=f"{name}_sleeve", key="sleeve_f")
        b.box((x0 - 0.5, 19.5, -1.5), (x0 + 3.0, 23.0, 1.5), cuff, name=f"{name}_cuff", key="cuff_f")
        b.box((x0 + 0.25, 20.25, -3.0), (x0 + 2.25, 22.25, -1.5), hand, name=f"{name}_hand", key="hand_f")
    else:                                                               # fling: out along -x at shoulder height
        b.box((-2.0, 20.0, 6.75), (sx, 22.5, 9.25), sleeve, name=f"{name}_sleeve", key="sleeve_s")
        b.box((-5.0, 19.5, 6.25), (-2.0, 23.0, 9.75), cuff, name=f"{name}_cuff", key="cuff_s")
        b.box((-6.5, 20.25, 7.0), (-5.0, 22.25, 9.0), hand, name=f"{name}_hand", key="hand_s")


def _sceptre(b, base, lean=None):
    """The mirror sceptre: a gold shaft, a gold claw mount and a broken prism mirror crystal on top (bright, not
    lit - the crown carries the boss glow). ``base`` = (x, y, z) of the shaft foot; ``lean`` = rot tuple."""
    x, y, z = base
    gold = shade(GOLD)
    b.box((x, y, z), (x + 1, y + 18, z + 1), gold, rot=lean, name="sceptre_shaft", key="sc_shaft")
    b.box((x - 0.75, y + 17.5, z - 0.75), (x + 1.75, y + 19, z + 1.75), gold, rot=lean, name="sceptre_mount",
          key="sc_mount")

    def prism(f, xx, yy, w, h):
        if f == "up" or (f in ("north", "south") and xx == 0):
            return MIRROR["white"]
        return {"north": MIRROR["glass"], "south": MIRROR["mid"], "east": MIRROR["prism"],
                "west": MIRROR["glint"]}.get(f, MIRROR["deep"])
    b.box((x - 0.5, y + 19, z - 0.5), (x + 1.5, y + 22, z + 1.5), prism, rot=lean, name="sceptre_gem", key="sc_gem")
    b.box((x, y + 22, z), (x + 1, y + 23.5, z + 1), prism, rot=lean, name="sceptre_tip", key="sc_tip")


def isera_body():
    """at: [0, 0.5, 0] (model y 0 = the ground). Hidden evoker, base units (boss scale 1.6 multiplies it)."""
    b = Body("isera_body", pal(), "Mirror Queen Isera: white silk bell dress over a sandstone underskirt, gold-inlaid "
             "bodice, bell sleeves, mirror sceptre, mirror-sequinned sandstone cape", tex=128)
    rows = ["SgsssgS", "SSgsgSS", "SSSgSSS", "SSgMgSS", "SgMWMgS", "SSgMgSS", "SSSgSSS", "LSSSSSL"]
    keys = {"S": SILK, "L": SILK_FOLD, "g": "gold.3", "s": SKIN[2], "M": MIRROR["glass"], "W": MIRROR["white"]}

    def bodice(f, x, y, w, h):
        if f == "north":
            return keys[rows[min(7, y * 8 // h)][min(6, x * 7 // w)]]
        if f == "south":
            return "gold.3" if (x + y) % 4 == 0 else SILK               # back lacing
        if f == "up":
            return SILK_LIT
        return SILK_FOLD if y == h - 1 else SILK

    def cape_out(f, x, y, w, h):
        if f == "north":
            return SILK_FOLD if x % 3 == 0 else SILK                    # white silk lining
        if f in ("up", "down", "east", "west"):
            return "gold.3"                                             # gold-bound edges
        if y == h - 1:
            return "gold.3"                                             # gold hem
        if (x + y) % 4 == 0 and (x - y) % 4 == 0:
            return MIRROR["glint"] if (x // 4 + y // 4) % 2 else MIRROR["white"]   # mirror sequin lattice
        if x % 4 == 0:
            return DSAND_FOLD                                           # hanging folds
        return DSAND_LIT if y < 2 else DSAND

    for name in ("main", "a", "b", "atk"):
        b.pose(name)
        sway = {"a": 0.5, "b": -0.5}.get(name, 0.0)
        # skirt: seven half-texel steps (the lowest three sway on the walk frames)
        for i, (y0, y1, hw, hd) in enumerate(SKIRT):
            dx = sway if i >= 4 else 0.0
            b.box((8 - hw + dx, y0, 8 - hd), (8 + hw + dx, y1, 8 + hd), _skirt_paint(y1), name=f"skirt{i}",
                  key=f"skirt{i}")
        # sash with a gold buckle, bodice, shoulders, neck
        sash = lambda f, x, y, w, h: ("gold.4" if f == "north" and abs(x + 0.5 - w / 2) < 1 else  # noqa: E731
                                      (DSAND_LIT if f == "up" or y == 0 else DSAND_FOLD))
        b.box((4.75, 13.75, 5.25), (11.25, 15.25, 10.75), sash, name="sash", key="sash")
        b.box((4.5, 15.0, 6.0), (11.5, 22.5, 10.0), bodice, name="bodice", key="bodice")
        b.box((4.0, 21.5, 5.75), (12.0, 23.0, 10.25), lambda f, x, y, w, h: SILK_LIT if f == "up" else
              ("gold.3" if y == h - 1 else SILK), name="shoulders", key="shoulders")
        b.box((7.0, 22.5, 7.0), (9.0, 24.5, 9.0), shade(SKIN), name="neck", key="neck")
        # cape: upper panel straight down the back, lower panel flaring backward over the train
        b.box((4.25, 21.5, 9.9), (5.25, 23.25, 10.6), shade(GOLD), name="clasp_r", key="clasp")
        b.box((10.75, 21.5, 9.9), (11.75, 23.25, 10.6), shade(GOLD), name="clasp_l", key="clasp")
        b.box((3.5, 12.0, 10.25), (12.5, 23.0, 11.0), cape_out, name="cape_upper", key="cape_u")
        flare = -22.5 if name != "atk" else -45
        b.box((2.0 - sway, -1.0, 11.0), (14.0 - sway, 12.0, 11.75), cape_out,
              rot=("x", flare, (8 - sway, 12.0, 11.375)), name="cape_lower", key="cape_l")
        # arms and the sceptre
        if name == "atk":
            _arm(b, 1, "thrust", "arm_r")
            _arm(b, -1, "fling", "arm_l")
            _sceptre(b, (12.75, 8.0, -2.75), lean=("x", -45, (13.25, 21.25, -2.25)))
        else:
            _arm(b, 1, "rest", "arm_r")
            _arm(b, -1, "rest", "arm_l")
            _sceptre(b, (16.0, 1.5, 7.5))
    return b


def isera_head():
    """at: [0, 2.0, 0], neck [0, 1.5, 0] (model y 0 = the neck at 24 px; it turns with the evoker's head). Head 8 x 8
    x 8 at x 4..12, y 0.5..8.5, z 4..12 (face north)."""
    b = Body("isera_head", pal(), "Mirror Queen Isera: face, long dark hair, cracked half mirror mask, gold circlet "
             "with five mirror shards (glow)", tex=64)
    b.pose("main")
    # face: warm brown skin, dark brows, two dark eyes with a gold glint (the right one hides behind the mask)
    face_rows = ["HHHHHHHH", "HhssssHH", "sbbssbbs", "sewssews", "ssssssss", "sssnnsss", "sssmmsss", "Sssssss5"]
    fk = {"H": HAIR[1], "h": HAIR[2], "s": SKIN[2], "S": SKIN[1], "5": SKIN[1], "b": HAIR[0], "e": "ink.1",
          "w": "gold.4", "n": SKIN[1], "m": "cloth.2"}

    def head(f, x, y, w, h):
        if f == "north":
            return fk[face_rows[min(7, y * 8 // h)][min(7, x * 8 // w)]]
        if f == "up":
            return HAIR[2] if (x + y) % 3 else HAIR[1]
        if f == "down":
            return SKIN[1]
        if y < 2:
            return HAIR[1]
        return SKIN[1] if f in ("east", "west") and y >= 2 and x < 2 else HAIR[1]
    b.box((4, 0.5, 4), (12, 8.5, 12), head, name="head", key="head")
    # hair: cap, side locks to the shoulders, long back hair with gold beads, a parted fringe
    hair = lambda f, x, y, w, h: HAIR[3] if f == "up" else (HAIR[2] if x % 2 == 0 else HAIR[1])  # noqa: E731
    b.box((3.6, 7.4, 3.6), (12.4, 9.0, 12.4), hair, name="hair_cap", key="hair_cap")
    b.box((3.6, -2.5, 5.0), (4.4, 7.5, 12.4), hair, name="lock_r", key="lock")
    b.box((11.6, -2.5, 5.0), (12.4, 7.5, 12.4), hair, name="lock_l", key="lock")
    b.box((4.4, -6.0, 11.6), (11.6, 7.5, 12.5), lambda f, x, y, w, h: ("gold.4" if y in (6, 11) and x % 3 == 1 else
          hair(f, x, y, w, h)), name="hair_back", key="hair_back")
    b.box((4.4, 7.0, 3.7), (7.6, 7.6, 4.0), flat(HAIR[2]), name="fringe_r", key="fringe")
    b.box((8.4, 7.0, 3.7), (11.6, 7.6, 4.0), flat(HAIR[2]), name="fringe_l", key="fringe")
    # cracked mirror mask over the right half of the face (model +x = her right), gold rim
    mrows = ["GGGG", "MmWG", "M/mG", "WMMG", "M/MG", "GmMG", "GGG."]
    mk = {"G": "gold.3", "M": MIRROR["glass"], "m": MIRROR["mid"], "W": MIRROR["white"], "/": MIRROR["deep"],
          ".": None}

    def mask(f, x, y, w, h):
        if f == "north":
            return mk[mrows[min(6, y * 7 // h)][min(3, x * 4 // w)]] or "gold.3"
        return "gold.2"
    b.box((8.0, 2.5, 3.45), (12.35, 7.25, 4.0), mask, name="mask", key="mask")
    # gold circlet: a thin ring round the hair cap (not a lid), five broken mirror shards standing on it
    ring = shade(GOLD)
    b.box((3.4, 8.6, 3.4), (12.6, 9.6, 3.9), ring, name="ring_f", key="ring_fb")
    b.box((3.4, 8.6, 12.1), (12.6, 9.6, 12.6), ring, name="ring_b", key="ring_fb")
    b.box((3.4, 8.6, 3.9), (3.9, 9.6, 12.1), ring, name="ring_r", key="ring_s")
    b.box((12.1, 8.6, 3.9), (12.6, 9.6, 12.1), ring, name="ring_l", key="ring_s")

    def shard(f, x, y, w, h):
        if f == "up" or (f in ("north", "south") and x == 0):
            return MIRROR["white"]
        if f == "east":
            return MIRROR["prism"]
        if f == "south":
            return MIRROR["mid"]
        return MIRROR["glass"] if f == "north" else MIRROR["glint"]
    # (x, z, width, height, lean): tall over the brow, flanking pair leaning out, small pair at the temples
    for i, (x, z, w, hgt, lean) in enumerate(((7.0, 3.2, 2.0, 5.0, None), (4.6, 3.3, 1.6, 3.5, ("z", 22.5)),
                                              (9.8, 3.3, 1.6, 3.5, ("z", -22.5)), (3.2, 6.6, 1.4, 2.5, ("z", 22.5)),
                                              (11.4, 6.6, 1.4, 2.5, ("z", -22.5)))):
        rot = (lean[0], lean[1], (x + w / 2, 9.6, z + 0.5)) if lean else None
        b.box((x, 9.4, z), (x + w, 9.4 + hgt * 0.6, z + 1.0), shard, rot=rot, name=f"crown{i}", key=f"cr{i}",
              glow=12)
        b.box((x + w * 0.25, 9.4 + hgt * 0.6, z + 0.15), (x + w * 0.75, 9.4 + hgt, z + 0.85), shard, rot=rot,
              name=f"crown_tip{i}", key=f"crt{i}", glow=12)
    return b


def isera_cape():
    """at: [0, 1.875, 0] (model y 0 = the shoulder line at 22 px). A half-wheel of five broad broken mirror panes
    hovering behind her shoulders (z 14.5, clear of the turning head), radiating 45 degrees apart from a gold boss:
    up behind the crown, out over each shoulder and level to each side - her 16-block silhouette (a bright fan over
    a bell). Each pane: gold frame, sky mirror brightening toward the broken tip, two parallel white glints and one
    violet prism texel; bright gold backs and edges, so no side reads as a grey slat."""
    b = Body("isera_cape", pal(), "Mirror Queen Isera: half-wheel of five broken mirror panes behind the shoulders",
             tex=128)
    b.pose("main")
    Z0, Z1 = 14.5, 15.25
    piv = (8.0, 3.0, (Z0 + Z1) / 2)

    def mirror(f, x, y, w, h):
        if f == "south":
            if x == 0 or x == w - 1:
                return "gold.2"                                         # bevel
            return "gold.4" if x == w // 2 else "gold.3"                # gold back with a bright rib
        if f in ("east", "west", "up", "down"):
            return "gold.3"
        if x == 0 or x == w - 1:
            return "gold.3"                                             # gold frame
        t = y / max(1, h - 1)                                           # 0 = outer (tip) end of the step
        d = (x + y) % 6
        if d == 0 or d == 2:
            return MIRROR["white"]                                      # two parallel diagonal glints
        if x == w - 2 and y == h // 2:
            return MIRROR["prism"]
        return MIRROR["glint"] if t < 0.3 else (MIRROR["glass"] if t < 0.75 else MIRROR["mid"])

    def blade(ang, ln, k, wide):
        """A pane from the boss outward along ``ang`` (0 = up, + = her right): three tapering steps ending in an
        off-centre broken point. 0 / 45 use vertical boxes, 90 a horizontal one."""
        steps = ((0.0, 0.6, wide), (0.6, 0.88, wide * 0.7), (0.88, 1.0, wide * 0.4))
        a = abs(ang)
        for j, (t0, t1, w) in enumerate(steps):
            off = (0.5 * j) * (1 if k % 2 else -1)                      # the break runs off-centre
            if a <= 45:
                frm = (8 - w / 2 + off, 3.0 + 2.0 + ln * t0, Z0)
                to = (8 + w / 2 + off, 3.0 + 2.0 + ln * t1, Z1)
                rot = ("z", -ang, piv) if ang else None                  # +ang leans toward her right (+x)
            else:
                sgn = 1 if ang > 0 else -1
                x0, x1 = 8 + sgn * (2.0 + ln * t0), 8 + sgn * (2.0 + ln * t1)
                frm = (min(x0, x1), 3.0 - w / 2 + off, Z0)
                to = (max(x0, x1), 3.0 + w / 2 + off, Z1)
                rot = None
            b.box(frm, to, mirror, rot=rot, name=f"pane{k}_{j}", key=f"pn{k}_{j}")
    for k, (ang, ln, wide) in enumerate(((0, 13.0, 5.0), (45, 12.0, 4.5), (-45, 12.0, 4.5), (90, 10.0, 4.0),
                                         (-90, 10.0, 4.0))):
        blade(ang, ln, k, wide)
    # the gold boss the panes radiate from, a mirror stone at its centre
    b.box((5.5, 0.5, Z0 - 0.25), (10.5, 5.5, Z1 + 0.25), shade(GOLD), name="boss", key="boss")
    b.box((7.0, 2.0, Z0 - 0.5), (9.0, 4.0, Z0 - 0.25), flat(MIRROR["white"]), name="boss_gem", key="boss_gem")
    return b


def rigs():
    return [
        scorpion("prism_scorpion", SAND, "prism scorpion: sandstone segmented scorpion, three prism crystals, raised "
                 "glass-sting tail, big claws"),
        scorpion("prism_scorpion_dusk", DUSK, "dusk prism scorpion: red-sand carapace, orange and red crystals"),
        scorpion("prism_matriarch", MATRIARCH, "prism matriarch: seven-crystal crown, forked glass sting, gold claw "
                 "trim", k=1.3, crown=True, tex=256, zc=-17.0),
        wraith("glass_wraith", "glass wraith: armless sky-glass torso, cracked face pane with a trapped shadow, shard "
               "tails"),
        wraith("wraith_lord", "wraith lord: glass torso, gold-rimmed pane, fan cape of five mirror shards", lord=True),
        wraith_shard(),
        sand_breeze_mask(), sand_breeze_ring(0), sand_breeze_ring(1), sand_breeze_ring(2),
        sand_burrower(),
        rime_wing(),
        isera_body(), isera_head(), isera_cape(),
    ]


def heads():
    return []
