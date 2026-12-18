"""Mob bodies batch 3: display-rig bodies (technique R) of the Ashen Mire and the Hollow Deep
(docs/modules/mob_bodies.md §5.5-5.6). Imported by mob_bodies_3.py (run that). Every builder returns a
mob_bodies_common.Body.

Authoring scale (batch 1 rule, ART.md "원본 몬스터 몸체"): a rig body is drawn so that 16 units = 1 block at part scale
1; content sets the part ``scale`` and the ``at`` height = (8 - foot y) * scale / 16. Front = -Z, model +X = the body's
right, light from above, no noise (regular patterns only), one accent per body (§3.2).

Band M (Ashen Mire): soot (ash ramp), ember cracks (fire), sulphur yellow (lightning.0 / gold.3), mud and mangrove
browns (leather, wood), verdigris bell shards (cyan low steps); drooping, sagging masses, bell shapes.
Band Dp (Hollow Deep): deepslate (dye_slate, ink), violet void (vio) = discord, for the enemies only; long tendrils,
holes, amethyst clusters, glowing cracks.
"""
from __future__ import annotations

import mob_bodies_common as mb
from mob_bodies_common import Body, flat, over, pts, shade

SIDES4 = ("north", "south", "east", "west")


def pal():
    return mb.palette()


def line_px(pts_):
    """Rasterises a polyline (list of (x, y) texel points) into a set of texels (4-connected steps)."""
    out = set()
    for (x0, y0), (x1, y1) in zip(pts_, pts_[1:]):
        x, y = x0, y0
        out.add((x, y))
        while (x, y) != (x1, y1):
            if abs(x1 - x) >= abs(y1 - y):
                x += 1 if x1 > x else -1
            else:
                y += 1 if y1 > y else -1
            out.add((x, y))
    return out


def crack_paint(lines, core, edge):
    """Glow-plate painter: texels on ``lines`` (sets of (x, y), negative = from the right / bottom) get ``core``;
    their 4-neighbours on the same plate get ``edge`` (the crack's cooler rim); everything else is empty."""
    def f(x, y, w, h):
        def on(px, py):
            for s in lines:
                for (lx, ly) in s:
                    if (lx if lx >= 0 else w + lx) == px and (ly if ly >= 0 else h + ly) == py:
                        return True
            return False
        if on(x, y):
            return core
        if edge and any(on(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            return edge
        return None
    return f


def plate(b, frm, to, face, paint, name, glow=15, key=None):
    """A zero-thickness overlay plate showing one face only (cracks, rims, eyes)."""
    b.box(frm, to, lambda f, x, y, w, h: paint(x, y, w, h), faces=(face,), name=name, glow=glow, key=key)


# ============================================================================================ ember_ooze (+ swollen)
OIL = {"top": "ink.2", "side": "ink.1", "low": "ink.0", "lit": "ash.1", "gloss": "ash.3"}


def ember_ooze(ident="ember_ooze", swollen=False):
    """A slumped lump of black bell oil (opaque): a wide low skirt pooling on the ground, a sagging body set a little
    back, an off-centre lump on top, oil drips running down over the skirt, one glossy highlight stroke, thin ember
    cracks glowing through (light 15 plates, 1 texel lines with hot spots at the forks). Drawn for a size-1 cube at
    part scale 0.37 (22 units wide, like rust_ooze). ``swollen``: two blisters bulge out of the flanks, the body
    rides higher and the cracks are twice as wide (part scale 0.42)."""
    note = ("swollen ember ooze: bloated bell-oil lump, blisters on both flanks, wide ember cracks" if swollen
            else "ember ooze: sagging black bell-oil lump, oil drips, one gloss stroke, glowing ember cracks")
    b = Body(ident, pal(), note, tex=256 if swollen else 128)
    c = OIL

    def oil(gloss=False):
        def f(face, x, y, w, h):
            if face == "up":
                if gloss and x == 3 and 2 <= y <= h - 6:
                    return c["gloss"]                                    # the one glossy stroke
                return c["top"]
            if face == "down":
                return c["low"]
            if y == 0:
                return c["lit"]
            if y >= h - 1:
                return c["low"]
            return c["side"]
        return f

    b.pose("main")
    k = 1 if swollen else 0
    lo, hi = -3 - k, 19 + k
    body_top = 15 + 2 * k
    def rounded(x0, y0, z0, x1, y1, z1, paint, name, cut=2):
        """Two crossed boxes: a block with its four vertical edges cut off (reads as a soft lump, not a crate)."""
        b.box((x0, y0, z0 + cut), (x1, y1, z1 - cut), paint, name=f"{name}_x")
        b.box((x0 + cut, y0, z0), (x1 - cut, y1, z1), paint, name=f"{name}_z")
    # skirt: the oil pooling out around the base (low and wide)
    rounded(lo, 0, lo, hi, 3, hi, oil(), "skirt", cut=3)
    # sagging body: narrower, set back a little (the lump slumps forward over the skirt)
    rounded(lo + 1.5, 2, lo + 1, hi - 1.5, body_top, hi - 2, oil(True), "body")
    # top lump, set back, its front lip drooping forward over the body
    rounded(lo + 4, body_top, lo + 4, hi - 4, body_top + 4, hi - 4, oil(), "lump")
    b.box((lo + 5, body_top + 1.5, lo + 2.5), (hi - 5, body_top + 3.5, lo + 5), oil(), rot=("x", -22.5, (8, body_top + 3.5, lo + 5)),
          name="lip")
    # drips running down the body's front and sides onto the skirt
    for i, (x, y0) in enumerate(((2, 6), (7, 9), (13, 5), (17, 8))):
        x0 = lo + x
        b.box((x0, 3, lo + 0.6), (x0 + 2, y0 + 3, lo + 1), over(flat(c["side"]), {"north": pts({(0, 0): c["lit"], (1, 0): c["lit"]})}),
              name=f"drip_n{i}", key=f"drip{y0}")
    for i, (z, y0) in enumerate(((3, 7), (11, 5))):
        z0 = lo + z
        b.box((hi - 1.5, 3, z0), (hi - 1.1, y0 + 3, z0 + 2), flat(c["side"]), name=f"drip_e{i}", key=f"dripe{y0}")
        b.box((lo + 1.1, 3, z0 + 3), (lo + 1.5, y0 + 2, z0 + 5), flat(c["side"]), name=f"drip_w{i}", key=f"dripw{y0}")
    if swollen:
        for side, x0 in (("e", hi - 1.5), ("w", lo - 1.5)):
            b.box((x0, 5, 3), (x0 + 3, 12, 11), oil(), name=f"blister_{side}")
            b.box((x0 + 0.5, 12, 4), (x0 + 2.5, 13, 10), oil(), name=f"blister_{side}_top")
    # ember cracks on the body faces (1 texel lines, hot spots where they fork)
    core, hot = "fire.1", "fire.2"
    bw = (hi - 1.5) - (lo + 1.5)
    bh = body_top - 3
    bd = (hi - 2) - (lo + 1)

    def cracks(lines, spots):
        sets = [line_px(l) for l in lines]
        if swollen:
            sets = [s | {(x + 1, y) for x, y in s} for s in sets]

        def f(x, y, w, h):
            if (x, y) in spots:
                return hot
            for s_ in sets:
                if (x, y) in s_:
                    return core
            return None
        return f
    e = 0.05
    x0, x1, z0, z1 = lo + 1.5, hi - 1.5, lo + 1, hi - 2
    plate(b, (x0, 3, z0 - e), (x1, body_top, z0 - e), "north",
          cracks([[(4, bh - 1), (5, bh - 4), (8, bh - 6), (9, bh - 9)], [(8, bh - 6), (12, bh - 7), (14, bh - 10)]],
                 {(8, bh - 6)}), "crack_n")
    plate(b, (x0, 3, z1 + e), (x1, body_top, z1 + e), "south",
          cracks([[(3, bh - 2), (6, bh - 5), (6, bh - 8)], [(12, bh - 1), (13, bh - 4), (16, bh - 6)]], {(6, bh - 5)}), "crack_s")
    plate(b, (x1 + e, 3, z0), (x1 + e, body_top, z1), "east",
          cracks([[(3, bh - 1), (6, bh - 4), (7, bh - 8)], [(6, bh - 4), (11, bh - 5), (13, bh - 9)]], {(6, bh - 4)}), "crack_e")
    plate(b, (x0 - e, 3, z0), (x0 - e, body_top, z1), "west",
          cracks([[(4, bh - 2), (8, bh - 5), (9, bh - 9)], [(13, bh - 1), (14, bh - 5)]], {(8, bh - 5)}), "crack_w")
    plate(b, (x0, body_top + e, z0), (x1, body_top + e, z1), "up",
          cracks([[(2, 2), (4, 4), (5, 7)], [(bw - 3, bd - 2), (bw - 5, bd - 4)]], set()), "crack_top")
    return b


# ============================================================================================ null_ooze (+ clear)
def null_ooze(ident="null_ooze", clear=False):
    """Stone-swallowing ooze. Null: a translucent grey-black skin whose inside is an opaque, unlit black cube (where
    you should see through, you see nothing), half-swallowed deepslate chunks sticking out of the black, a 1 px violet
    rim on every edge of the skin. Clear (09): clear grey skin, no black core, cyan ore chunks dissolving inside.
    Inner elements come first: item faces are not sorted, the translucent skin must be drawn last."""
    note = ("clear ooze: clear grey translucent skin, cyan ore chunks dissolving inside" if clear
            else "null ooze: translucent grey-black skin over an unlit black core, swallowed stones, violet edge rim")
    b = Body(ident, pal(), note, tex=128)
    slate = ["dye_slate.0", "dye_slate.1", "dye_slate.2"]
    b.pose("main")
    if clear:
        ore = over(shade(slate), {f: (lambda x, y, w, h: "cyan.3" if (x + 2 * y) % 4 == 0 else ("cyan.2" if (x + 2 * y) % 4 == 2 and y % 2 else None))
                                  for f in ("north", "south", "east", "west", "up")})
        b.box((2, 3, 3), (8, 8, 8), ore, name="ore0", key="ore")
        b.box((9, 9, 7), (13, 13, 11), ore, rot=("y", 22.5, (11, 11, 9)), name="ore1", key="ore")
        b.box((5, 13, 10), (8, 16, 13), ore, rot=("x", 22.5, (6.5, 14.5, 11.5)), name="ore2", key="ore")
        for i, (x, y, z) in enumerate(((10, 4, 3), (4, 10, 12), (12, 15, 4), (7, 6, 13), (13, 7, 13))):
            b.box((x, y, z), (x + 1, y + 1, z + 1), flat("cyan.3" if i % 2 else "cyan.4"), name=f"bit{i}", key="bit")
        skin, lit, low, rim = "steel.2@105", "steel.3@140", "steel.1@140", "steel.3@200"
    else:
        b.box((2, 3, 2), (14, 15, 14), flat("ink.0"), name="void_core")   # unlit: one tone on every face
        stone = shade(slate)
        b.box((0.5, 10, 1), (4.5, 14, 5), stone, rot=("y", 22.5, (2.5, 12, 3)), name="stone0", key="stone")
        b.box((11, 3.5, 10.5), (15.5, 7.5, 15), stone, rot=("x", -22.5, (13, 5.5, 12.5)), name="stone1", key="stone")
        b.box((6, 14, 6), (10, 16.5, 10), stone, rot=("y", 45, (8, 15, 8)), name="stone2", key="stone_s")
        skin, lit, low, rim = "ash.2@120", "ash.3@150", "ash.1@160", "vio.3"

    def skin_p(face, x, y, w, h):
        edge = x in (0, w - 1) or y in (0, h - 1)
        if face in SIDES4 and edge:
            return rim
        if face == "up":
            if x in (0, w - 1) or y in (0, h - 1):
                return rim
            return lit if (x in (3, 4) and 3 <= y <= 8) else skin       # one glossy stroke
        if face == "down":
            return low
        if y >= h - 3:
            return low
        if y <= 2:
            return lit
        return skin
    b.box((-3, 0, -3), (19, 20, 19), skin_p, name="skin")
    return b


# ============================================================================================ ash_crow (+ scarlet)
CROW = {"body": "ash.1", "lit": "ash.2", "dark": "ash.0", "tip": "ash.4", "tip2": "ash.3", "beak": "ink.2",
        "beak_lit": "ink.4", "eye": "fire.1", "leg": "ink.3", "crest": None, "crest_lit": None}
CROW_SCARLET = dict(CROW, crest="hp.1", crest_lit="hp.2")


def ash_crow(ident="ash_crow", c=CROW):
    """Soot crow (parrot base, drawn at final size for content scale 1.5 -> part scale 0.667): ash-grey feathers whose
    tips break into a lighter stair-step (ash blowing off), a heavy black beak, ember eyes (the accent, light 15).
    Frames: perch (rest), up / down (flying, body level, wings spread), atk (talons forward, wings raised)."""
    b = Body(ident, pal(), f"{ident}: soot crow, ash-stepped feather tips, heavy black beak, ember eyes"
             + (", scarlet head crest" if c["crest"] else ""), tex=128)

    def feathers(face, x, y, w, h):
        """Body plumage: plain ash, a lit top row and a dark bottom row on the sides."""
        if face == "up":
            return c["lit"]
        if face == "down":
            return c["dark"]
        if h >= 3 and y == 0:
            return c["lit"]
        if h >= 3 and y == h - 1:
            return c["dark"]
        return c["body"]

    def head_p(face, x, y, w, h):
        if c["crest"] and (face == "up" or (face in SIDES4 and y == 0)):
            return c["crest_lit"] if face == "up" else c["crest"]
        if face == "up":
            return c["lit"]
        if face == "down":
            return c["dark"]
        return c["body"] if y > 0 else c["lit"]

    def wing_p(face, x, y, w, h, tips_along="x"):
        """Wing: dark primaries, the trailing edge breaks into an ash stair (lighter tips, every other feather)."""
        if face == "up":
            t = y if tips_along == "x" else x
            if t >= h - 2 and (x // 2) % 2 == 0:
                return c["tip"]
            if t >= h - 3:
                return c["tip2"]
            return c["body"] if (x // 2) % 2 else c["lit"]
        if face == "down":
            return c["dark"] if (x // 2) % 2 else c["body"]
        return c["dark"]

    def folded(face, x, y, w, h):
        """Folded wing: dark primaries in 2-row bands, the trailing end breaks into the ash stair."""
        if face in ("east", "west"):
            back = x if face == "east" else w - 1 - x                     # 0 = rear end of the wing
            if back <= 1 and (y + back) % 2 == 0:
                return c["tip"]
            if back <= 2 and (y + back) % 2 == 1:
                return c["tip2"]
            if y == 0:
                return c["lit"]
            return c["body"] if (y // 2) % 2 == 0 else c["dark"]
        if face == "up":
            return c["lit"]
        return c["dark"]

    def beak_p(face, x, y, w, h):
        if face == "up":
            return c["beak_lit"]
        if face == "down":
            return "ink.1"
        return c["beak"] if y > 0 else c["beak_lit"]

    def eyes(b_, hx0, hx1, ey, ez):
        for nm, x in (("eye_r", hx1 + 0.05), ("eye_l", hx0 - 0.05)):
            face = "east" if x > 8 else "west"
            plate(b_, (x, ey, ez), (x, ey + 1, ez + 1), face, lambda X, Y, W, H: c["eye"], nm, key="eye")

    # ---- perch: body leaning up at the chest, tail and wing tips sloping down behind (the perched-bird diagonal)
    b.pose("perch")
    for i, x in enumerate((6.5, 8.5)):
        b.box((x, 0, 7.5), (x + 1, 3.5, 8.5), flat(c["leg"]), name=f"leg{i}", key="leg")
        b.box((x - 0.25, 0, 5.5), (x + 1.25, 0.75, 9), flat(c["leg"]), name=f"toe{i}", key="toe")
    lean = ("x", 22.5, (8, 4, 8.5))
    b.box((5, 3, 5), (11, 10, 12), feathers, rot=lean, name="body", key="body")
    b.box((5.5, 4, 4), (10.5, 9.5, 5), feathers, rot=lean, name="chest", key="chest")
    b.box((4.5, 4.5, 5.5), (5, 10, 14.5), folded, rot=lean, name="wing_l", key="wfold")
    b.box((11, 4.5, 5.5), (11.5, 10, 14.5), folded, rot=lean, name="wing_r", key="wfold")
    b.box((6.5, 4, 12), (9.5, 5, 18), over(flat(c["body"]), {"up": lambda x, y, w, h: c["tip"] if y >= h - 1 and x % 2 == 0 else None}),
          rot=("x", 45, (8, 4.5, 12)), name="tail", key="tail")
    b.box((5.5, 10, 2.5), (10.5, 15, 7.5), head_p, name="head", key="head")
    b.box((7, 11, -0.5), (9, 13.5, 2.5), beak_p, name="beak", key="beak")
    b.box((7.25, 10.5, -0.5), (8.75, 11, 0.5), flat(c["beak"]), name="beak_hook", key="beak_hook")
    b.box((7.25, 10.25, 0.5), (8.75, 11, 2.5), flat("ink.1"), name="beak_low", key="beak_low")
    eyes(b, 5.5, 10.5, 12.5, 4)
    if c["crest"]:
        b.box((7, 15, 3), (9, 17, 7), head_p, rot=("x", -22.5, (8, 15, 5)), name="crest", key="crest")

    # ---- flying: body level, head forward, wings spread (up / down / atk)
    for name, ang, atk in (("up", 45, False), ("down", -22.5, False), ("atk", 45, True)):
        b.pose(name)
        tilt = ("x", -22.5, (8, 7, 8)) if atk else None                   # attack: body rears back, talons out
        b.box((5, 5, 4), (11, 11, 13), feathers, rot=tilt, name="body", key="body_f")
        b.box((5.5, 7, 0), (10.5, 12, 4.5), head_p, rot=tilt, name="head", key="head")
        b.box((7, 8, -3), (9, 10.5, 0), beak_p, rot=tilt, name="beak", key="beak")
        eyes(b, 5.5, 10.5, 9.5, 1.5)
        if c["crest"]:
            b.box((7, 12, 1), (9, 14, 5), head_p, rot=("x", -22.5, (8, 12, 3)), name="crest", key="crest")
        b.box((6, 6, 13), (10, 7, 19), over(flat(c["body"]), {"up": lambda x, y, w, h: c["tip"] if y >= h - 1 and x % 2 == 0 else None}),
              name="tail", key="tail_f")
        if atk:
            for i, x in enumerate((6.5, 8.5)):
                b.box((x, 2, 3), (x + 1, 6, 4), flat(c["leg"]), rot=("x", -45, (x + 0.5, 6, 3.5)), name=f"leg{i}", key="leg_a")
                b.box((x - 0.5, 1.5, 0.5), (x + 1.5, 2.5, 2.5), flat(c["leg"]), name=f"talon{i}", key="talon")
        else:
            for i, x in enumerate((6.5, 8.5)):
                b.box((x, 5, 12), (x + 1, 6, 15), flat(c["leg"]), name=f"leg{i}", key="leg_t")
        for sign in (1, -1):
            piv = (11 if sign > 0 else 5, 10, 8)
            r = ("z", ang * sign, piv)

            def seg(x0, x1, z0, z1, k, nm):
                lo_, hi_ = (x0, x1) if sign > 0 else (16 - x1, 16 - x0)
                b.box((lo_, 9.5, z0), (hi_, 10.5, z1), wing_p, rot=r, name=f"{nm}{sign}", key=k)
            seg(11, 17, 5, 12, "w_in", "wing_in")
            seg(17, 22, 5.5, 11.5, "w_out", "wing_out")
            for i, (z0, z1) in enumerate(((5.5, 7), (7.5, 9), (9.5, 11))):
                seg(22, 25 - i * 0.5, z0, z1, "w_prim", f"prim{i}_")
    return b


# ============================================================================================ bog_leech
def bog_leech():
    """Horse leech (silverfish base, final size for content scale 2.0 -> part scale 0.5): a flat segmented body grey
    green on top, mud brown underneath, two sulphur stripes down the back, a front sucker ringed with teeth and a wide
    rear sucker. Frames a / b: inchworm gait (a = hunched up and short, b = stretched long and flat), atk = the front
    third reared up, the sucker gaping."""
    b = Body("bog_leech", pal(), "bog leech: flat segmented grey-green leech, two sulphur stripes, toothed front sucker",
             tex=128)
    top, side, belly, lit, seam = "dye_moss.1", "ash.2", "leather.1", "dye_moss.2", "ash.1"
    sulf = "lightning.0"

    def seg_p(face, x, y, w, h):
        if face == "up":
            if x in (w // 2 - 2, w // 2 + 1) and w >= 5:
                return sulf                                               # the two sulphur stripes
            if y == 0:
                return seam                                               # ring furrow between segments
            return lit if y == 1 else top
        if face == "down":
            return belly
        if face in ("east", "west"):
            if y == h - 1:
                return belly
            if y == 0:
                return lit
            return side if x % 4 else seam
        if y == h - 1:
            return belly
        return top if y == 0 else side

    def sucker_front(open_):
        def f(face, x, y, w, h):
            if face == "north":
                cx, cy = (w - 1) / 2, (h - 1) / 2
                d = max(abs(x - cx) * (h / w), abs(y - cy))
                if d <= 0.8 + (0.6 if open_ else 0):
                    return "ink.0"                                        # gullet
                if d <= 1.6 + (0.6 if open_ else 0):
                    return "parch.4" if (x + y) % 2 == 0 else "cloth.0"  # ring of teeth
                return "cloth.1" if d <= 2.4 + (0.6 if open_ else 0) else side
            return seg_p(face, x, y, w, h)
        return f

    widths = [5, 7, 8, 8, 7, 6]

    def body(dz_list, dy_list, rots, h=4.5, gaps=0.0):
        z = 0.0
        for i, wd in enumerate(widths):
            ln = 4 + gaps
            x0 = 8 - wd / 2
            r = rots[i]
            b.box((x0, dy_list[i], z + dz_list[i]), (x0 + wd, dy_list[i] + (h if i not in (0, 5) else h - 1), z + dz_list[i] + ln),
                  seg_p, rot=r, name=f"seg{i}", key=f"seg{i}_{h}")
            z += ln
        return z

    b.pose("main")
    body([0] * 6, [0] * 6, [None] * 6)
    b.box((5, 0.25, -2), (11, 4.25, 0), sucker_front(False), name="sucker", key="sucker")
    b.box((4, 0, 23), (12, 1.5, 26.5), seg_p, name="rear", key="rear")

    b.pose("a")                                                            # hunched: the middle rises in an arch
    dz = [3, 3, 2.5, 1.5, 0.5, 0]
    dy = [0, 0.5, 3, 3, 0.5, 0]
    rots = [None, ("x", 22.5, (8, 2, 7)), None, None, ("x", -22.5, (8, 2, 17)), None]
    body(dz, dy, rots)
    b.box((5, 0.25, 1), (11, 4.25, 3), sucker_front(False), name="sucker", key="sucker")
    b.box((4, 0, 23), (12, 1.5, 26.5), seg_p, name="rear", key="rear")

    b.pose("b")                                                            # stretched: long, low, sucker forward
    body([-2, -1.5, -1, -0.5, 0, 0.5], [0] * 6, [None] * 6, h=3.5)
    b.box((5, 0.25, -4), (11, 3.75, -2), sucker_front(False), name="sucker", key="sucker_b")
    b.box((4, 0, 23.5), (12, 1.5, 27), seg_p, name="rear", key="rear")

    b.pose("atk")                                                          # front third reared up, sucker gaping
    piv = (8, 0, 8)
    rr = ("x", 45, piv)
    for i, wd in enumerate(widths):
        x0 = 8 - wd / 2
        z0 = i * 4
        b.box((x0, 0, z0), (x0 + wd, 4.5 if i not in (0, 5) else 3.5, z0 + 4), seg_p, rot=rr if i < 2 else None,
              name=f"seg{i}", key=f"seg{i}_4.5")
    b.box((4.5, -0.25, -2.5), (11.5, 4.75, 0), sucker_front(True), rot=rr, name="sucker", key="sucker_o")
    b.box((4, 0, 23), (12, 1.5, 26.5), seg_p, name="rear", key="rear")
    return b


# ============================================================================================ Hollow Deep shared
SLATE = {"lit": "dye_slate.2", "base": "dye_slate.1", "dark": "dye_slate.0", "line": "ink.2", "low": "ink.1"}


def strata(face, x, y, w, h, c=SLATE, every=4):
    """Deepslate grain: horizontal strata (a darker line every ``every`` rows, offset per face width so faces do not
    line up into a grid), a lit top row, a dark foot row. Up faces: slate with a regular dark fleck lattice."""
    if face == "up":
        return c["dark"] if (x * 3 + y * 5) % 11 == 0 else c["lit"]
    if face == "down":
        return c["low"]
    if h >= 3 and y == 0:
        return c["lit"]
    if h >= 3 and y == h - 1:
        return c["line"]
    if y % every == every - 1 and (x + (y // every) * 3) % 5 != 4:
        return c["dark"]                                                # broken strata line (a gap every 5)
    return c["base"]


def tendril_skin(face, x, y, w, h):
    """Tentacle arms: darker slate ringed every third row (segmented), dark underside."""
    if face in ("up", "down"):
        return "ink.1"
    if y % 3 == 2:
        return "ink.2"
    return "dye_slate.0" if x % 2 else "dye_slate.1"


def hole_face(ring="vio.3", rim="dye_slate.2", core="ink.0", base=None):
    """North face of a hollow head: slate border, a round violet ring, a black core (the face is a hole)."""
    def f(face, x, y, w, h):
        if face != "north":
            return (base or strata)(face, x, y, w, h)
        cx, cy = (w - 1) / 2, (h - 1) / 2
        d = max(abs(x - cx), abs(y - cy))
        corner = abs(x - cx) + abs(y - cy) > (w - 1) * 0.75
        if d <= cx - 2 and not (abs(x - cx) + abs(y - cy) > cx - 1):
            return core
        if d <= cx - 1 and not corner:
            return ring
        return rim if y == 0 else strata(face, x, y, w, h)
    return f


def hole_glow(w, h, ring="vio.3"):
    """The glowing ring plate in front of a hole face (same layout as hole_face)."""
    def f(x, y, W, H):
        cx, cy = (W - 1) / 2, (H - 1) / 2
        d = max(abs(x - cx), abs(y - cy))
        corner = abs(x - cx) + abs(y - cy) > (W - 1) * 0.75
        inner = d <= cx - 2 and not (abs(x - cx) + abs(y - cy) > cx - 1)
        if d <= cx - 1 and not corner and not inner:
            return ring
        return None
    return f


def tendril_figure(b, ox=0.0, oz=0.0, frame="main", face_dir="north", rot=None, legs=True, arms=(True, True),
                   neck_band=None, head_h=7, prefix="", torso_paint=None):
    """One hollow figure (feet at y = -12, head top at 29): long legs, narrow torso with wide shoulders, a hole for a
    face, tentacle arms hanging to the ground with split tips. ``rot`` (axis, angle, pivot) tilts the whole figure
    (tendril_mass side figures); legs swing and tentacles sway per frame (main / a / b / atk)."""
    P = prefix

    def R(local):
        return rot if rot else local

    sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[frame]
    if legs:
        for i, x in enumerate((5.5, 8.5)):
            ph = 1 if i == 0 else -1
            piv = (ox + x + 1, 7, oz + 8)
            b.box((ox + x, -12, oz + 7), (ox + x + 2, 7, oz + 9), strata, rot=("x", sw * ph, piv) if sw else None,
                  name=f"{P}leg{i}", key="leg")
            b.box((ox + x - 0.25, -12, oz + 6.5), (ox + x + 2.25, -10.5, oz + 9.25), flat("ink.2"),
                  rot=("x", sw * ph, piv) if sw else None, name=f"{P}foot{i}", key="foot")
        b.box((ox + 5, 6, oz + 6.5), (ox + 11, 9, oz + 9.5), strata, rot=rot, name=f"{P}hips", key="hips")
    b.box((ox + 4.5, 9, oz + 6), (ox + 11.5, 17, oz + 10), torso_paint or strata, rot=rot, name=f"{P}torso", key="torso")
    b.box((ox + 3.5, 16, oz + 5.5), (ox + 12.5, 20, oz + 10.5), strata, rot=rot, name=f"{P}chest", key="chest")
    b.box((ox + 7, 20, oz + 7), (ox + 9, 22, oz + 9), strata, rot=rot, name=f"{P}neck", key="neck")
    if neck_band:
        b.box((ox + 6.5, 20.5, oz + 6.5), (ox + 9.5, 21.5, oz + 9.5), flat(neck_band), rot=rot, name=f"{P}band")
    hy0, hy1 = 22, 22 + head_h
    hf = hole_face()
    if face_dir == "north":
        paint = hf
    else:                                                               # the hole on a side face
        def paint(face, x, y, w, h, _d=face_dir):
            return hf("north", x, y, w, h) if face == _d else strata(face, x, y, w, h)
    hz = oz - 1 if face_dir == "north" else oz                         # hunched: the head juts forward
    b.box((ox + 4.5, hy0, hz + 4.5), (ox + 11.5, hy1, hz + 11.5), paint, rot=rot, name=f"{P}head", key=f"head_{face_dir}{head_h}")
    e = 0.05
    if face_dir == "north":
        plate(b, (ox + 4.5, hy0, hz + 4.5 - e), (ox + 11.5, hy1, hz + 4.5 - e), "north", hole_glow(7, head_h), f"{P}hole",
              glow=12, key=f"hole{head_h}")
    elif face_dir == "east":
        plate(b, (ox + 11.5 + e, hy0, oz + 4.5), (ox + 11.5 + e, hy1, oz + 11.5), "east", hole_glow(7, head_h), f"{P}hole",
              glow=12, key=f"holee{head_h}")
    else:
        plate(b, (ox + 4.5 - e, hy0, oz + 4.5), (ox + 4.5 - e, hy1, oz + 11.5), "west", hole_glow(7, head_h), f"{P}hole",
              glow=12, key=f"holew{head_h}")
    # tentacle arms: upper arm from the shoulder, lower tentacle splayed out, two-pronged tip
    sway = {"main": (22.5, -22.5), "a": (22.5, 0), "b": (0, -22.5), "atk": (0, 0)}[frame]
    for side, (x0, x1) in enumerate(((12.5, 14.5), (1.5, 3.5))):
        if not arms[side]:
            continue
        sign = 1 if side == 0 else -1
        shoulder = (ox + (x0 + x1) / 2, 19, oz + 8)
        if frame == "atk":
            r_up = r_lo = rot or ("x", 45, shoulder)
        else:
            r_up = rot
            r_lo = rot or (("z", sway[side], (ox + (x0 + x1) / 2, 6, oz + 8)) if sway[side] else None)
        b.box((ox + x0, 6, oz + 7), (ox + x1, 19, oz + 9), tendril_skin, rot=r_up, name=f"{P}arm{side}", key="arm")
        b.box((ox + x0 + 0.25, -9, oz + 7.25), (ox + x1 - 0.25, 6, oz + 8.75), tendril_skin, rot=r_lo,
              name=f"{P}tent{side}", key="tent")
        b.box((ox + x0 + 0.25, -11, oz + 7.25), (ox + x0 + 0.85, -9, oz + 8.75), flat("ink.1"), rot=r_lo,
              name=f"{P}tip{side}a", key="tip")
        b.box((ox + x1 - 0.85, -11, oz + 7.25), (ox + x1 - 0.25, -9, oz + 8.75), flat("ink.1"), rot=r_lo,
              name=f"{P}tip{side}b", key="tip")


# ============================================================================================ hollow_tendril
def hollow_tendril():
    """From afar a person: a tall thin grey-black figure grained like deepslate, tentacle arms hanging from the
    shoulders to the ground with split tips, and a hole where the face should be (violet ring, black core, light 12).
    Enderman base (scale 1); feet at y = -12 -> content at y 1.25, scale 1."""
    b = Body("hollow_tendril", pal(), "hollow tendril: tall deepslate figure, tentacle arms to the ground, a violet-ringed hole for a face",
             tex=128)
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        tendril_figure(b, frame=fr)
    return b


# ============================================================================================ tendril_mass
def tendril_mass():
    """Three hollow figures grown into one: the middle one stands, two upper bodies lean out of its shoulders, each
    face hole looking another way (front, right, left), bound at the waist by a small gold ring (the elite mark).
    Drawn at scale-1 size (content scale 1.6 -> part scale 1)."""
    b = Body("tendril_mass", pal(), "tendril mass: three hollow figures fused, holes facing three ways, gold ring at the waist",
             tex=256)
    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        tendril_figure(b, frame=fr, arms=(False, False))
        # side figures: torsos and heads only (no legs), leaning out of the shoulders
        tendril_figure(b, ox=6, oz=1, frame=fr if fr != "atk" else "main", face_dir="east",
                       rot=("z", -22.5, (12, 9, 9)), legs=False, arms=(True, False), prefix="r_")
        tendril_figure(b, ox=-6, oz=-1, frame=fr if fr != "atk" else "main", face_dir="west",
                       rot=("z", 22.5, (4, 9, 7)), legs=False, arms=(False, True), prefix="l_")
        # the centre figure's own arms reach forward on the attack only
        if fr == "atk":
            for side, (x0, x1) in enumerate(((10.5, 12.5), (3.5, 5.5))):
                sh = ((x0 + x1) / 2, 17, 8)
                b.box((x0, 4, 7), (x1, 17, 9), tendril_skin, rot=("x", 45, sh), name=f"c_arm{side}", key="arm")
                b.box((x0 + 0.25, -11, 7.25), (x1 - 0.25, 4, 8.75), tendril_skin, rot=("x", 45, sh), name=f"c_tent{side}", key="tent")
        # gold binding ring around the waist
        b.box((2.5, 9.5, 5), (13.5, 10.75, 11), over(flat("gold.3"), {s: (lambda x, y, w, h: "gold.4" if y == 0 else None) for s in SIDES4}),
              faces=SIDES4 + ("up",), name="ring", key="ring")
    return b


# ============================================================================================ rare_lamp_eater
def lamp_eater():
    """Rare champion: a taller hollow figure whose belly is a translucent skin with three swallowed miner lamps
    showing through - one still burning cyan (light 15), two gone grey -, a long torn mouth under the face hole running
    ear to ear with bone teeth, and a torn violet rag knotted at the neck (the rare mark). Content scale 1.4."""
    b = Body("lamp_eater", pal(), "lamp eater: hollow figure, translucent belly with three swallowed miner lamps (one cyan), torn mouth",
             tex=256)

    def lamp(x, y, z, lit):
        glass = "cyan.4" if lit else "dye_slate.2"
        frame = "bronze.2" if lit else "steel.1"
        g = 15 if lit else 0
        b.box((x, y, z), (x + 2.5, y + 3, z + 2.5), over(flat(glass), {s: (lambda X, Y, W, H, fr=frame: fr if X in (0, W - 1) else None)
              for s in SIDES4}), name=f"lamp{x}_{y}", glow=g)
        b.box((x - 0.25, y + 3, z - 0.25), (x + 2.75, y + 3.75, z + 2.75), flat(frame), name=f"lamp_cap{x}_{y}")
        b.box((x + 0.75, y + 3.75, z + 1), (x + 1.75, y + 4.5, z + 1.5), flat(frame), name=f"lamp_hook{x}_{y}")

    def mouth_head(face, x, y, w, h):
        # head 7 wide x 9 tall: the hole in the upper part, the torn mouth across row 6-7, teeth on its edges
        if face == "north":
            if y <= 5:
                return hole_face()(face, x, y, w, 6)
            if y == 6:
                return "parch.4" if x % 2 == 0 else "ink.0"
            if y == 7:
                return "ink.0" if x % 2 == 0 else "parch.3"
            return strata(face, x, y, w, h)
        if face in ("east", "west") and y in (6, 7):
            front = x if face == "west" else w - 1 - x                    # mouth tears back to the ears
            if front <= 3:
                return "ink.0" if (y == 6) == (front % 2 == 1) else "parch.3"
        return strata(face, x, y, w, h)

    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        # swallowed lamps first (opaque), the translucent belly skin after them
        lamp(5, 10, 7.5, True)
        lamp(8.5, 12.5, 7, False)
        lamp(6.5, 14.5, 8, False)
        tendril_figure(b, frame=fr, head_h=9, neck_band="vio.2",
                       torso_paint=lambda face, x, y, w, h: ("dye_slate.1@120" if face == "north" and 0 < x < w - 1 and 0 < y < h - 1
                                                              else strata(face, x, y, w, h)))
        # replace the plain head with the torn-mouth head: drawn over it, slightly larger
        b.box((4.4, 22, 3.4), (11.6, 31, 10.6), mouth_head, name="mouth_head", key="mouth_head")
        plate(b, (4.4, 25, 3.3), (11.6, 31, 3.3), "north", hole_glow(7, 6), "mouth_hole", glow=12, key="mouth_hole")
        # torn rag ends hanging from the neck knot
        b.box((9.5, 17.5, 5.9), (10.5, 20.5, 6.1), flat("vio.2"), rot=("z", -22.5, (10, 20.5, 6)), name="rag", key="rag")
    # the tendril figure's own 7-tall head sits inside the torn-mouth head; drop it (and its plate) from every frame
    for fr, els in b.frames.items():
        b.frames[fr] = [e for e in els if e["name"] not in ("head", "hole")]
    return b


# ============================================================================================ hollow_crawler
def hollow_crawler():
    """Wall spider: a small slate body held high on eight legs three times its length - knees well above the body,
    shins down to tips that stop a hair above the ground (the lore) - and one violet crack across its back (light 12).
    Spider base drawn at scale-1 size (content scale 1.3 -> part scale 1). Middle legs stand out sideways, front and
    back pairs reach forward and back (one rotation axis per element). Frames a / b lift alternate feet, atk raises the
    front pair."""
    b = Body("hollow_crawler", pal(), "hollow crawler: small slate spider on very long high-kneed legs, violet back crack",
             tex=128)
    leg_c = {"lit": "dye_slate.1", "base": "dye_slate.0", "dark": "ink.2", "line": "ink.1", "low": "ink.1"}

    def legp(face, x, y, w, h):
        if face in ("up",):
            return "dye_slate.1"
        if face == "down":
            return "ink.1"
        return "dye_slate.0" if (y // 3) % 2 == 0 else "ink.3"

    def joint(face, x, y, w, h):
        return "ink.1"

    L1, L2 = 10.0, 16.8                                                   # femur, shin (units)

    def side_leg(i, z, sign, lift, raise_=False):
        """Sideways leg in the x-y plane from a hip on the body's flank (sign +1 = right, +x)."""
        hx = 11 if sign > 0 else 5
        piv = (hx, 9, z + 0.5)
        x0, x1 = (hx, hx + L1) if sign > 0 else (hx - L1, hx)
        b.box((x0, 8.5, z), (x1, 9.5, z + 1), legp, rot=("z", 45 * sign, piv), name=f"femur{i}", key="femur")
        kx = hx + sign * L1 * 0.7071
        ky = 9 + L1 * 0.7071
        b.box((kx - 0.75, ky - 0.75, z - 0.25), (kx + 0.75, ky + 0.75, z + 1.25), joint, name=f"knee{i}", key="knee")
        ang = (45 if lift else 22.5) * sign
        b.box((kx - 0.5, ky - L2, z), (kx + 0.5, ky, z + 1), legp, rot=("z", ang, (kx, ky, z + 0.5)), name=f"shin{i}", key="shin")

    def axial_leg(i, x, sign, lift, raise_=False):
        """Front (sign -1) or back (+1) leg in the y-z plane, from a hip at the body's front / back corner."""
        hz = 4 if sign < 0 else 14
        piv = (x + 0.5, 9, hz)
        z0, z1 = (hz - L1, hz) if sign < 0 else (hz, hz + L1)
        fem_ang = 45 * (-sign)                                            # +x rotation raises the front (-z)
        b.box((x, 8.5, z0), (x + 1, 9.5, z1), legp, rot=("x", fem_ang, piv), name=f"femur{i}", key="femur_ax")
        kz = hz + sign * L1 * 0.7071
        ky = 9 + L1 * 0.7071
        b.box((x - 0.25, ky - 0.75, kz - 0.75), (x + 1.25, ky + 0.75, kz + 0.75), joint, name=f"knee{i}", key="knee")
        if raise_:
            ang = 45 * (-sign)                                            # shin swung up and forward
            b.box((x, ky, kz - 0.5), (x + 1, ky + L2 * 0.8, kz + 0.5), legp, rot=("x", -ang, (x + 0.5, ky, kz)),
                  name=f"shin{i}", key="shin_up")
            return
        ang = (45 if lift else 22.5) * (-sign)
        b.box((x, ky - L2, kz - 0.5), (x + 1, ky, kz + 0.5), legp, rot=("x", ang, (x + 0.5, ky, kz)), name=f"shin{i}", key="shin")

    def body_paint(face, x, y, w, h):
        return strata(face, x, y, w, h, every=3)

    for fr in ("main", "a", "b", "atk"):
        b.pose(fr)
        lifts = {"main": set(), "a": {0, 3, 5, 6}, "b": {1, 2, 4, 7}, "atk": set()}[fr]
        b.box((5.5, 7.5, 3), (10.5, 10.5, 8), body_paint, name="head", key="cephalo")
        b.box((5, 7, 8), (11, 11.5, 15), body_paint, name="abdomen", key="abdomen")
        # eyes: a row of tiny violet-black beads on the front
        b.box((6.5, 9, 2.9), (9.5, 9.75, 3), lambda f, x, y, w, h: "vio.1" if x % 2 == 0 else "ink.0", faces=("north",), name="eyes")
        b.box((6.5, 7, 2), (7.25, 8.5, 3), flat("ink.2"), name="fang_r", key="fang")
        b.box((8.75, 7, 2), (9.5, 8.5, 3), flat("ink.2"), name="fang_l", key="fang")
        axial_leg(0, 9.5, -1, 0 in lifts, raise_=(fr == "atk"))           # front right
        axial_leg(1, 5.5, -1, 1 in lifts, raise_=(fr == "atk"))           # front left
        side_leg(2, 6.5, 1, 2 in lifts)
        side_leg(3, 6.5, -1, 3 in lifts)
        side_leg(4, 10.5, 1, 4 in lifts)
        side_leg(5, 10.5, -1, 5 in lifts)
        axial_leg(6, 9.5, 1, 6 in lifts)
        axial_leg(7, 5.5, 1, 7 in lifts)
        crack = [line_px([(1, 1), (2, 3), (3, 3), (4, 5)])]
        plate(b, (5, 11.55, 8), (11, 11.55, 15), "up", crack_paint(crack, "vio.3", "vio.1"), "crack", glow=12, key="crack")
    return b


# ============================================================================================ hollow_boar (+ pale)
BOAR = {"top": "dye_slate.1", "side": "dye_slate.0", "lit": "dye_slate.2", "belly": "ink.2", "stripe": "ink.3",
        "snout": "ink.3", "nostril": "ink.0", "hoof": "ink.1", "ear": "dye_slate.0", "ear_in": "ink.3"}
BOAR_PALE = {"top": "dye_linen.3", "side": "dye_linen.2", "lit": "parch.5", "belly": "dye_linen.1", "stripe": None,
             "snout": "cloth.3", "nostril": "cloth.0", "hoof": "ink.3", "ear": "dye_linen.2", "ear_in": "cloth.3"}


def hollow_boar(ident="hollow_boar", c=BOAR):
    """Cliff boar: an eyeless slate-black boar (the face is smooth where the eyes should be), a row of amethyst crystal
    clusters along the spine (the accent, light 7), tusks that curve down and then hook forward. The same body grammar
    as the fields' song boar (low, long, heavy head), a different material. Zoglin base at scale 1. Pale (09): hairless
    white skin, pink snout and ear insides. Frames a / b (gait), atk (head down, tusks forward)."""
    b = Body(ident, pal(), f"{ident}: eyeless slate boar, amethyst spine crystals, down-hooked tusks"
             + (" (hairless white skin)" if c is BOAR_PALE else ""), tex=128)

    def hide(face, x, y, w, h):
        if face == "up":
            return c["lit"] if (x + y) % 4 else c["top"]
        if face == "down":
            return c["belly"]
        if h >= 3 and y == 0:
            return c["lit"]
        if h >= 3 and y == h - 1:
            return c["belly"]
        if c["stripe"] and x % 3 == 1 and 0 < y < h - 2 and y % 4 != 3:
            return c["stripe"]                                            # coarse bristle strokes
        return c["side"]

    def head_p(face, x, y, w, h):
        return hide(face, x, y, w, h) if face != "north" else (c["side"] if y else c["lit"])

    def snout_p(face, x, y, w, h):
        if face == "north":
            if y == h - 2 and x in (1, w - 2):
                return c["nostril"]
            return c["snout"]
        return hide(face, x, y, w, h)

    def tusk(face, x, y, w, h):
        if face == "up":
            return "parch.5"
        if face == "down":
            return "parch.2"
        return "parch.4" if y == 0 else "parch.3"

    def crystal(face, x, y, w, h):
        if face == "up":
            return "vio.4"
        if face == "down":
            return "vio.1"
        if y == 0:
            return "vio.4"
        return "vio.3" if x == 0 else "vio.2"

    def legs_(sw, front_brace=False):
        for i, (x, z) in enumerate(((3.5, 2), (9.5, 2), (3.5, 14), (9.5, 14))):
            ph = 1 if i in (0, 3) else -1
            ang = 0 if front_brace and i < 2 else sw * ph
            piv = (x + 1.5, 7, z + 1.5)
            b.box((x, 0, z), (x + 3, 7, z + 3), hide, rot=("x", ang, piv) if ang else None, name=f"leg{i}", key="leg")
            b.box((x - 0.1, 0, z - 0.1), (x + 3.1, 1.25, z + 3.1), flat(c["hoof"]), rot=("x", ang, piv) if ang else None,
                  name=f"hoof{i}", key="hoof")

    for fr, sw in (("main", 0), ("a", 22.5), ("b", -22.5), ("atk", 0)):
        b.pose(fr)
        legs_(sw, front_brace=(fr == "atk"))
        b.box((3, 6, 1), (13, 15, 18), hide, name="torso", key="torso")
        b.box((3.5, 14, 2), (12.5, 17, 9), hide, name="hump", key="hump")       # heavy shoulders
        b.box((6.5, 9, 18), (9.5, 12, 19.5), hide, name="tail", key="tail")
        hr = ("x", -22.5, (8, 11, 1)) if fr == "atk" else None                # attack: head down, tusks forward
        b.box((4, 5, -6), (12, 13, 1), head_p, rot=hr, name="head", key="head")
        b.box((5.5, 5, -9), (10.5, 9, -6), snout_p, rot=hr, name="snout", key="snout")
        for i, x in enumerate((3.5, 11.5)):
            b.box((x, 11, -2), (x + 1, 14, 0), over(flat(c["ear"]), {"north": lambda X, Y, W, H: c["ear_in"]}),
                  rot=hr, name=f"ear{i}", key="ear")
        for i, x in enumerate((4.5, 10.5)):                                   # tusks: down from the mouth, then hooked forward
            b.box((x, 2.5, -8), (x + 1, 6, -7), tusk, rot=hr, name=f"tusk{i}", key="tusk")
            b.box((x, 2, -10), (x + 1, 3, -7.5), tusk, rot=hr, name=f"tusk_hook{i}", key="tusk_hook")
        # amethyst crystals along the spine, tallest over the shoulders
        for i, (z, hgt, tilt) in enumerate(((3, 6, -22.5), (6.5, 7, 22.5), (10, 5, -22.5), (13, 4, 22.5), (15.5, 3, 0))):
            y0 = 17 if z < 9 else 15
            r = ("z", tilt, (8, y0, z + 0.75)) if tilt else None
            b.box((7.25, y0 - 0.5, z), (8.75, y0 + hgt, z + 1.5), crystal, rot=r, name=f"crys{i}", glow=7, key=f"crys{hgt}")
            b.box((6, y0 - 0.5, z + 0.5), (7, y0 + hgt * 0.5, z + 1.5), crystal, rot=("x", 22.5, (6.5, y0, z + 1)),
                  name=f"crys_s{i}", glow=7, key="crys_s")
    return b


# ============================================================================================ devourer_amur (+ maw)
def amur():
    """Boss of the Hollow Deep, the pit's owner: a wide low back you would take for the cave floor - overlapping
    deepslate plates, dripstone spikes and amethyst clusters growing on it -, two heavy forelegs with bone claws, the
    rear dragging on the ground. The maw is its own part (amur_maw). Ravager base drawn at scale-1 size (content scale
    1.5 -> part scale 1). Frames: rest, a / b (forelegs heave in turn)."""
    b = Body("amur", pal(), "devourer amur: wide low deepslate back with dripstone and amethyst, heavy forelegs, rear dragging",
             tex=256)

    def tile(face, x, y, w, h):
        if face == "up":
            if x in (0, w - 1) or y in (0, h - 1):
                return "ink.2"                                              # plate edge
            return "dye_slate.2" if (x + y) % 5 else "dye_slate.1"
        if face == "down":
            return "ink.1"
        return "dye_slate.1" if y == 0 else "ink.3"

    def drip(face, x, y, w, h):
        if face == "up":
            return "parch.2"
        if face == "down":
            return "leather.0"
        if y == 0:
            return "parch.2"
        return "leather.2" if (y // 2) % 2 == 0 else "parch.1"

    def crystal(face, x, y, w, h):
        if face == "up":
            return "vio.4"
        if face == "down":
            return "vio.1"
        if y == 0:
            return "vio.4"
        return "vio.3" if x == 0 else "vio.2"

    def claw(face, x, y, w, h):
        return "parch.4" if face == "up" or y == 0 else "parch.2"

    def body(fr):
        # hull: three stacked, cut-cornered slabs (high at the front, sloping down to the dragging rear)
        def slab(x0, y0, z0, x1, y1, z1, nm, cut=3):
            b.box((x0, y0, z0 + cut), (x1, y1, z1 - cut), strata, name=f"{nm}_x")
            b.box((x0 + cut, y0, z0), (x1 - cut, y1, z1), strata, name=f"{nm}_z")
        slab(-7, 0, 12, 23, 6, 32, "rear")
        slab(-6, 3, 1, 22, 12, 22, "mid")
        slab(-4, 10, 0, 20, 15, 13, "front", cut=2)
        # floor plates laid over the back (overlapping, offset heights)
        for i, (x, z, y) in enumerate(((-4, 2, 15), (4, 1, 15.5), (12, 3, 15), (-5, 13, 12), (3, 12, 12.5), (11, 14, 12),
                                       (-5, 22, 6), (4, 23, 6.5), (13, 21, 6))):
            b.box((x, y - 1, z), (x + 8, y + 0.5, z + 7.5), tile, name=f"plate{i}", key="plate")
        # dripstone spikes (tapering stacks) and amethyst clusters growing out of the back
        for i, (x, z, y, hgt) in enumerate(((0, 6, 15.5, 7), (15, 15, 12.5, 6), (2, 25, 6.5, 5))):
            b.box((x, y, z), (x + 3, y + hgt * 0.45, z + 3), drip, name=f"drip{i}a", key=f"dripa{hgt}")
            b.box((x + 0.75, y + hgt * 0.45, z + 0.75), (x + 2.25, y + hgt * 0.8, z + 2.25), drip, name=f"drip{i}b", key=f"dripb{hgt}")
            b.box((x + 1.1, y + hgt * 0.8, z + 1.1), (x + 1.9, y + hgt, z + 1.9), flat("parch.3"), name=f"drip{i}c", key=f"dripc{hgt}")
        for i, (x, z, y) in enumerate(((10, 5, 15.5), (-3, 15, 12.5), (16, 25, 6.5))):
            b.box((x, y - 0.5, z), (x + 2, y + 6, z + 2), crystal, rot=("z", 22.5, (x + 1, y, z + 1)), name=f"am{i}a", glow=7, key="am_a")
            b.box((x + 2, y - 0.5, z + 0.5), (x + 3.5, y + 4, z + 2), crystal, rot=("x", -22.5, (x + 2.75, y, z + 1.25)),
                  name=f"am{i}b", glow=7, key="am_b")
            b.box((x - 1.5, y - 0.5, z + 1), (x, y + 3, z + 2.5), crystal, rot=("z", -22.5, (x - 0.75, y, z + 1.75)),
                  name=f"am{i}c", glow=7, key="am_c")
        # forelegs heaving in turn (a / b), bone claws
        sw = {"main": 0, "a": 22.5, "b": -22.5}[fr]
        for i, x in enumerate((-5, 15)):
            ph = 1 if i == 0 else -1
            piv = (x + 3, 9, 6)
            r = ("x", sw * ph, piv) if sw else None
            b.box((x, 0, 3), (x + 6, 10, 9), strata, rot=r, name=f"fore{i}", key="fore")
            for k in range(3):
                b.box((x + 0.5 + k * 2, 0, 1), (x + 1.5 + k * 2, 1.5, 3), claw, rot=r, name=f"claw{i}{k}", key="claw")
    for fr in ("main", "a", "b"):
        b.pose(fr)
        body(fr)
    return b


def amur_maw():
    """Amur's maw: a huge round mouth on the front of the body - a thick deepslate lip, three rings of bone teeth
    stepping inward and deeper, violet light in the throat (the boss accent, light 15). ``open`` (attack): the lip
    stays, the tooth rings fold out to the rim and the throat light swells."""
    b = Body("amur_maw", pal(), "amur maw: round deepslate lip, three rings of bone teeth, violet throat light (open on attack)",
             tex=128)

    def lip(face, x, y, w, h):
        if face in ("north",):
            return "dye_slate.2" if (x + y) % 3 else "dye_slate.1"
        return strata(face, x, y, w, h)

    def tooth(face, x, y, w, h):
        if face == "up":
            return "parch.5"
        if face == "down":
            return "parch.2"
        return "parch.4" if y == 0 else "parch.3"

    def ring_frame(r, z0, z1, thick, paint, nm, cut=None):
        """Square ring of half-size r (outer) centred on (8, 8); its corners are stepped in by ``cut`` with one
        square block per corner (a stepped octagon - reads round at distance, no rotated blocks sticking out)."""
        cut = thick if cut is None else cut
        b.box((8 - r + cut, 8 + r - thick, z0), (8 + r - cut, 8 + r, z1), paint, name=f"{nm}_t", key=f"{nm}h")
        b.box((8 - r + cut, 8 - r, z0), (8 + r - cut, 8 - r + thick, z1), paint, name=f"{nm}_b", key=f"{nm}h")
        b.box((8 - r, 8 - r + cut, z0), (8 - r + thick, 8 + r - cut, z1), paint, name=f"{nm}_l", key=f"{nm}v")
        b.box((8 + r - thick, 8 - r + cut, z0), (8 + r, 8 + r - cut, z1), paint, name=f"{nm}_r", key=f"{nm}v")
        h = cut / 2
        for sx in (-1, 1):
            for sy in (-1, 1):
                cx, cy = 8 + sx * (r - cut + h / 2 + 0.25), 8 + sy * (r - cut + h / 2 + 0.25)
                b.box((cx - h, cy - h, z0), (cx + h, cy + h, z1), paint, name=f"{nm}_c{sx}{sy}", key=f"{nm}c")

    def teeth(r, z, t, nm, wd=1.0, gap=3.0):
        """Fangs pointing inward from a square of half-size r at depth z: a wide root and a narrow tip, every ``gap``
        units along each side, corners skipped."""
        n = 0
        span = 2 * r - 5
        cnt = max(1, int(span // gap) + 1)
        steps = [8 - span / 2 + i * (span / max(1, cnt - 1)) for i in range(cnt)] if cnt > 1 else [8]
        for s_ in steps:
            for (x0, y0, x1, y1, xt0, yt0, xt1, yt1) in (
                    (s_ - wd / 2, 8 + r - t * 0.6, s_ + wd / 2, 8 + r, s_ - wd / 4, 8 + r - t, s_ + wd / 4, 8 + r - t * 0.6),
                    (s_ - wd / 2, 8 - r, s_ + wd / 2, 8 - r + t * 0.6, s_ - wd / 4, 8 - r + t * 0.6, s_ + wd / 4, 8 - r + t),
                    (8 - r, s_ - wd / 2, 8 - r + t * 0.6, s_ + wd / 2, 8 - r + t * 0.6, s_ - wd / 4, 8 - r + t, s_ + wd / 4),
                    (8 + r - t * 0.6, s_ - wd / 2, 8 + r, s_ + wd / 2, 8 + r - t, s_ - wd / 4, 8 + r - t * 0.6, s_ + wd / 4)):
                b.box((x0, y0, z), (x1, y1, z + 1), tooth, name=f"{nm}{n}", key=f"{nm}r")
                b.box((xt0, yt0, z + 0.1), (xt1, yt1, z + 0.9), tooth, name=f"{nm}{n}t", key=f"{nm}t")
                n += 1

    for fr in ("main", "open"):
        b.pose(fr)
        op = fr == "open"
        # throat: violet light at the back (glows), black around it
        tr = 5 if op else 3
        b.box((8 - tr, 8 - tr, 13), (8 + tr, 8 + tr, 13.5),
              lambda f, x, y, w, h: ("vio.4" if max(abs(x - (w - 1) / 2), abs(y - (h - 1) / 2)) < 1.5 else "vio.3")
              if f == "north" else "vio.1", name="throat", glow=15, key=f"throat{tr}")
        b.box((-1, -1, 13.5), (17, 17, 14), flat("ink.0"), name="gullet")
        # tooth rings stepping inward and deeper (open: folded out to the rim, shallower)
        rings = (((8.5, 5, 4, 1.6, 3.4), (7, 8, 3.2, 1.3, 3.0), (5.5, 11, 2.5, 1.0, 2.6)) if not op else
                 ((9.5, 4.5, 1.8, 1.6, 3.4), (9, 6.5, 1.6, 1.3, 3.0), (8.5, 8.5, 1.4, 1.0, 2.6)))
        for k, (r, z, t, wd, gap) in enumerate(rings):
            ring_frame(r + 0.75, z - 0.5, z + 1.5, 1.25, strata, f"gum{k}", cut=2)
            teeth(r, z, t, f"t{k}_", wd, gap)
        # the lip: thick slate ring in front
        ring_frame(11, 2, 6, 3, lip, "lip", cut=4)
    return b


def rigs():
    return [
        ember_ooze(), ember_ooze("ember_ooze_swollen", swollen=True),
        null_ooze(), null_ooze("null_ooze_clear", clear=True),
        ash_crow(), ash_crow("ash_crow_scarlet", CROW_SCARLET),
        bog_leech(),
        hollow_tendril(), tendril_mass(), lamp_eater(),
        hollow_crawler(),
        hollow_boar(), hollow_boar("hollow_boar_pale", BOAR_PALE),
        amur(), amur_maw(),
    ]
