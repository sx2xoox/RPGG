"""Band weapons, batch B families: staff, bellstaff, bellhammer, tome (see band_weapons.py).

Family frames = the hero weapons (hero_designs.py): staff_resonant (butt -15.5, shaft to 18, head above, hold
(8, 1.5, 8)), bellstaff_fields (shaft to 26.5, gallows arm to +Z, bell hanging at z 13.6), bellhammer_rustwood
(grip -8.6..-0.5, haft to 15.5, bell head mouth-down 14.6..26, hold (8, -4, 8)), tome_deep (boards y 0..13,
z 3..12.5, ornaments hang from the lower fore corner, hold (8, 4, 8)).
"""
from __future__ import annotations

import math

from band_reg import *  # noqa: F401,F403
from band_reg import reg
from band_a import curve_chain

STAFF_HOLD = (8.0, 1.5, 8.0)


def shaft(m, y0, y1, mat, r=0.75, name="shaft"):
    return m.add((8 - r, y0, 8 - r), (8 + r, y1, 8 + r), mat, name=name)


def bent(m, pts, t0, t1, matf, name="branch", over=0.4):
    n = len(pts) - 1
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = t0 + (t1 - t0) * i / max(1, n - 1)
        seg(m, a, b, th, matf(i), xt=th, over=over, name=f"{name}{i}")


def flame(m, x, y, z, h=3.0, w=1.2, emission=10, tip="ash.4", name="flame"):
    """Stacked flame: wide hot base, narrowing body, a pale tip (turned 45 degrees about Y so it reads round)."""
    parts = ((0.0, 0.35, 1.0, "fire.2"), (0.35, 0.65, 0.75, "fire.1"), (0.65, 0.88, 0.45, "fire.1"), (0.88, 1.0, 0.25, tip))
    for i, (a, b, f, c) in enumerate(parts):
        hw = w * f / 2
        m.add((x - hw, y + h * a, z - hw), (x + hw, y + h * b, z + hw), flat(c), rot=("y", 45, (x, y + h * (a + b) / 2, z)),
              emission=emission, name=f"{name}{i}")


# ---------------------------------------------------------------------------- staff_fields
@reg("staff_fields", "staff", "b")
def staff_fields():
    """Hedge-witch staff: a crooked ash branch bound with twine at the grip, splitting at the top into an
    upright prong and a side prong; an ember sits in the fork on a twist of twine (painted, it does not
    glow - low band), a pair of leaves grows from the side prong; iron-shod foot."""
    m = HModel("staff_fields")
    pts = [(8.0, -15.0), (8.2, -6.0), (7.8, 4.0), (8.15, 13.0), (7.9, 19.0)]
    bent(m, pts, 1.6, 1.4, lambda i: grain(ASHWOOD, 1, seed=i), name="branch")
    m.add((7.0, -15.6, 7.0), (9.0, -13.6, 9.0), metal(IRON, 2), name="foot")
    m.add((7.05, -2.0, 7.05), (8.95, 5.0, 8.95), wrap(TWINE, 2, pitch=1.0, lean=0.6), name="grip")
    # fork: upright prong leaning -Z, side prong out to +Z and up
    bent(m, [(7.9, 19.0), (7.2, 23.0), (6.6, 27.0), (6.8, 29.2)], 1.3, 0.8, lambda i: grain(ASHWOOD, 1, seed=i + 2), name="prong_up")
    bent(m, [(8.0, 19.2), (10.0, 21.6), (11.8, 24.6), (12.2, 26.8)], 1.2, 0.7, lambda i: grain(ASHWOOD, 1, seed=i + 5), name="prong_side")
    m.add((7.0, 18.2, 7.0), (9.0, 20.0, 9.0), wrap(TWINE, 2, pitch=0.5, lean=0.0), name="fork_lash")
    # ember on a twist of twine between the prongs
    m.add((7.4, 21.0, 8.6), (8.6, 21.6, 9.8), flat("parch.2"), name="ember_nest")
    for i, (y0, y1, h, c) in enumerate(((21.6, 22.6, 0.8, "fire.0"), (22.6, 23.6, 0.65, "fire.1"), (23.6, 24.4, 0.4, "fire.2"))):
        m.add((8 - h, y0, 9.2 - h), (8 + h, y1, 9.2 + h), flat(c), rot=("y", 45, (8.0, (y0 + y1) / 2, 9.2)), name=f"ember{i}")
    for k, (a, b) in enumerate((((12.0, 26.4), (14.2, 28.2)), ((12.1, 26.0), (14.6, 25.6)))):
        seg(m, a, b, 1.0, metal(GREEN, 2, rim=False), xt=0.35, name=f"leaf{k}")
    m.hold = STAFF_HOLD
    return m, "Band staff (fields): crooked forked ash branch, ember in the fork, leaf pair, twine grip"


# ---------------------------------------------------------------------------- staff_rustwood
@reg("staff_rustwood", "staff", "b")
def staff_rustwood():
    """Foundry staff: a black-iron rod with riveted rust bands, a riveted collar, and a big rust cog wheel
    standing on an axle fork at the top (seen face-on in hand), its bronze hub painted with a forge glow
    (no light - low band); a smaller cog meshes with it on the -Z side."""
    m = HModel("staff_rustwood")
    shaft(m, -14.0, 20.0, metal(BLACKIRON, 2), r=0.7)
    m.add((7.4, -15.5, 7.4), (8.6, -14.0, 8.6), metal(RUST, 2), name="butt")
    for yy in (-9.0, 9.0, 15.0):
        m.add((7.05, yy, 7.05), (8.95, yy + 1.0, 8.95), metal(RUST, 2), name=f"band{yy}")
    m.add((7.0, -2.0, 7.0), (9.0, 5.0, 9.0), wrap(DARKLEATHER, 2, pitch=1.0, lean=0.6), name="grip")
    # axle fork
    m.add((6.8, 19.0, 6.6), (9.2, 20.5, 9.4), metal(BLACKIRON, 3), name="collar")
    for x0 in (6.5, 8.9):
        m.add((x0, 20.5, 7.5), (x0 + 0.6, 25.6, 8.5), metal(BLACKIRON, 2), name=f"fork{x0}")
    # open cog wheel: rim ring, ten teeth, four spokes (reads as a wheel, not a blob)
    octagon_ring(m, 25.0, 8.0, 3.5, 0.9, metal(RUST, 2, rim=False), x=8.0, xt=1.2, name="wheel_rim", n=10, phase=0)
    for i in range(10):
        a = math.radians(i * 36 + 18)
        seg(m, (8 + 3.7 * math.sin(a), 25 + 3.7 * math.cos(a)), (8 + 4.7 * math.sin(a), 25 + 4.7 * math.cos(a)), 0.9,
            metal(RUST, 3, rim=False), xt=1.0, over=0.0, name=f"wheel_tooth{i}")
    for i in range(4):
        a = math.radians(i * 90 + 45)
        seg(m, (8.0, 25.0), (8 + 3.2 * math.sin(a), 25 + 3.2 * math.cos(a)), 0.6, metal(BLACKIRON, 3), xt=0.9, over=0.0,
            name=f"spoke{i}")
    m.add((7.1, 24.1, 7.1), (8.9, 25.9, 8.9), lambda t: "fire.2" if (t.side and 1 <= t.c < t.w - 1 and 1 <= t.r < t.h - 1) else "bronze.2",
          name="hub")
    m.add((6.2, 24.6, 7.6), (9.8, 25.4, 8.4), flat("bronze.3"), name="axle")
    gear(m, 21.0, 3.6, 1.6, metal(BRONZE, 2), x=8.0, xt=1.0, teeth=7, name="small_cog")
    m.hold = STAFF_HOLD
    return m, "Band staff (rustwood): black-iron rod with rust bands, big rust cog wheel on an axle fork"


# ---------------------------------------------------------------------------- staff_dunes
@reg("staff_dunes", "staff", "b")
def staff_dunes():
    """Prism staff: a brass rod with sand-cloth grip, a sandstone cup at the top and four gold claws (two on the
    broad faces, two on the sides) gripping a long prism turned 45 degrees; the prism's lower facet splits
    the light into a red-yellow-blue band (painted)."""
    m = HModel("staff_dunes")
    BR = ["bronze.1", "gold.2", "gold.3", "gold.4"]
    shaft(m, -14.0, 19.0, metal(BR, 2), r=0.7)
    m.add((7.4, -15.5, 7.4), (8.6, -14.0, 8.6), metal(GOLD, 2), name="butt")
    m.add((7.0, -2.0, 7.0), (9.0, 5.0, 9.0), wrap(SAND, 1, pitch=0.9, lean=0.5), name="grip")
    for yy in (-2.6, 5.0):
        ring(m, yy, yy + 0.6, 1.15, metal(GOLD, 3), name=f"ring{yy}")
    m.add((6.6, 18.5, 6.6), (9.4, 20.0, 9.4), metal(SAND, 2), name="cup")
    m.add((6.3, 20.0, 6.3), (9.7, 20.6, 9.7), metal(GOLD, 3), name="cup_rim")

    def prism(t):
        if t.d == "up":
            return "holy.2"
        if t.d == "down":
            return "cyan.2"
        if t.v > 0.8:
            return ("hp.2", "lightning.1", "mp.2")[min(2, int(t.u * 3))]
        return "frost.2" if t.c < t.w / 2 else "cyan.4"
    m.add((7.0, 20.4, 7.0), (9.0, 29.6, 9.0), prism, rot=("y", 45, (8.0, 25.0, 8.0)), name="prism")
    m.add((7.4, 29.6, 7.4), (8.6, 30.6, 8.6), flat("frost.2"), rot=("y", 45, (8.0, 30.1, 8.0)), name="prism_tip")
    for (dz, dx) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        z0, x0 = 8 + dz * 1.9, 8 + dx * 1.9
        for i, (ya, yb, inset) in enumerate(((20.2, 22.4, 0.0), (22.4, 24.6, 0.45))):
            zc, xc = z0 - dz * inset, x0 - dx * inset
            m.add((xc - 0.4, ya, zc - 0.4), (xc + 0.4, yb, zc + 0.4), metal(GOLD, 3), name=f"claw{dz}{dx}{i}")
    m.hold = STAFF_HOLD
    return m, "Band staff (dunes): brass rod, sandstone cup, four gold claws gripping a long light-splitting prism"


# ---------------------------------------------------------------------------- staff_tundra
@reg("staff_tundra", "staff", "b")
def staff_tundra():
    """Rime staff: a frost-steel shaft with blue cord grip and frost rings, a crown cup at the top holding three
    faceted ice shards - a tall one upright and two shorter ones splayed out to each side - and ice beads
    on the cup rim."""
    m = HModel("staff_tundra")
    shaft(m, -14.0, 19.0, metal(FROSTSTEEL, 2), r=0.7)
    m.add((7.4, -15.5, 7.4), (8.6, -14.0, 8.6), gem(ICE, "holy.2"), name="butt")
    m.add((7.0, -2.0, 7.0), (9.0, 5.0, 9.0), wrap(BLUE, 2, pitch=1.0, lean=0.5), name="grip")
    for yy in (-8.0, 10.0):
        ring(m, yy, yy + 0.5, 0.95, metal(FROSTSTEEL, 3), name=f"ring{yy}")
    m.add((6.6, 18.5, 5.6), (9.4, 20.0, 10.4), metal(FROSTSTEEL, 2), name="cup")
    m.add((6.4, 20.0, 5.2), (9.6, 20.6, 10.8), metal(FROSTSTEEL, 3), name="cup_rim")

    def shard(cz, cy, ang, L, w, nm):
        rad = math.radians(ang)
        tip = (cz + math.sin(rad) * L, cy + math.cos(rad) * L)
        seg(m, (cz, cy), tip, w, ice, xt=w, over=0.0, name=nm)
        seg(m, ((cz + tip[0]) / 2, (cy + tip[1]) / 2), tip, w * 0.55, flat("holy.2"), xt=w * 1.05, over=0.0, name=nm + "_hot")
        diamond(m, tip[1], tip[0], w * 0.55, w * 0.9, ice, name=nm + "_pt")
    shard(8.0, 20.4, 0, 8.6, 1.8, "shard_c")
    shard(6.2, 20.4, -28, 6.0, 1.4, "shard_l")
    shard(9.8, 20.4, 28, 6.0, 1.4, "shard_r")
    for zz in (5.6, 10.4):
        diamond(m, 20.4, zz, 0.55, 1.0, gem(ICE, "holy.2"), name=f"bead{zz}")
    m.hold = STAFF_HOLD
    return m, "Band staff (tundra): frost-steel shaft, crown cup with three splayed faceted ice shards"


# ---------------------------------------------------------------------------- staff_mire
@reg("staff_mire", "staff", "b")
def staff_mire():
    """Pyre staff: a charred rod split by one ember crack along its upper half, ending in an open iron brazier
    (four ribs on a ring) holding a heap of embers and an ash-tipped flame; soot-cloth grip, iron foot."""
    m = HModel("staff_mire")

    def rod(t):
        if t.d in ("east", "west") and t.c == t.w // 2 and t.y > 6.0:
            return "fire.1"
        return clamp(SOOT, 3 if t.c == 0 else 2)
    shaft(m, -14.0, 19.5, rod, r=0.75)
    m.add((7.4, -15.5, 7.4), (8.6, -14.0, 8.6), metal(SOOT, 3), name="butt")
    m.add((7.0, -2.0, 7.0), (9.0, 5.0, 9.0), wrap(["ink.2", "ash.1", "cloth.0", "ash.2"], 1, pitch=1.0, lean=0.9), name="grip")
    m.add((6.6, 19.5, 6.6), (9.4, 20.5, 9.4), metal(SOOT, 3), name="bowl_base")
    m.add((6.0, 20.5, 5.0), (10.0, 21.5, 11.0), metal(SOOT, 2), name="bowl")
    for i, (y0, y1, h, c) in enumerate(((21.5, 22.3, 1.9, "fire.0"), (22.3, 22.9, 1.3, "fire.1"))):
        m.add((8 - h, y0, 8 - h), (8 + h, y1, 8 + h), flat(c), rot=("y", 45, (8.0, (y0 + y1) / 2, 8.0)), emission=6 + 2 * i, name=f"embers{i}")
    for zc in (4.8, 11.2):
        seg(m, (zc + (0.4 if zc < 8 else -0.4), 21.0), (zc + (-0.6 if zc < 8 else 0.6), 25.4), 0.6, metal(SOOT, 3), xt=0.6, name=f"rib{zc}")
    for xc in (5.6, 10.4):
        seg(m, (8.0, 21.0), (8.0, 25.2), 0.6, metal(SOOT, 3), x=xc, xt=0.6, name=f"rib_x{xc}")
    octagon_ring(m, 25.4, 8.0, 3.4, 0.45, metal(SOOT, 3), x=8.0, xt=0.5, name="rim", n=8, phase=22.5)
    flame(m, 8.0, 22.9, 8.0, h=6.0, w=2.6, emission=12, name="flame")
    m.hold = STAFF_HOLD
    return m, "Band staff (mire): charred rod with an ember crack, open iron brazier with embers and an ash-tipped flame"


# ---------------------------------------------------------------------------- staff_deep
@reg("staff_deep", "staff", "b")
def staff_deep():
    """Abyss staff: a void-steel rod that splits into two prongs at the top with a shard of abyss crystal wedged
    between them (glowing), two violet tentacles coiling up the prongs from the collar; violet grip."""
    m = HModel("staff_deep")
    shaft(m, -14.0, 19.0, metal(VSTEEL, 3), r=0.7)
    m.add((7.4, -15.5, 7.4), (8.6, -14.0, 8.6), flat("vio.2"), name="butt")
    m.add((7.0, -2.0, 7.0), (9.0, 5.0, 9.0), wrap(VLEATHER, 1, pitch=1.0, lean=0.7), name="grip")
    m.add((6.8, 18.5, 6.8), (9.2, 20.0, 9.2), metal(VSTEEL, 3), name="collar")
    for sgn, nm in ((1, "r"), (-1, "l")):
        bent(m, [(8 + sgn * 0.6, 19.6), (8 + sgn * 2.4, 22.4), (8 + sgn * 2.6, 26.4), (8 + sgn * 1.6, 29.0)], 1.1, 0.7,
             lambda i: metal(VSTEEL, 3), name=f"prong_{nm}", over=0.3)

    def abyss(t):
        if t.d == "up" or t.r == 0:
            return "vio.5"
        return "vio.4" if t.c < t.w / 2 else "vio.3"
    m.add((7.0, 21.6, 7.0), (9.0, 28.8, 9.0), abyss, rot=("y", 45, (8.0, 25.2, 8.0)), emission=12, name="shard")
    m.add((7.5, 28.8, 7.5), (8.5, 30.4, 8.5), flat("vio.5"), rot=("y", 45, (8.0, 29.6, 8.0)), emission=12, name="shard_tip")
    m.add((7.5, 20.0, 7.5), (8.5, 21.6, 8.5), flat("vio.3"), rot=("y", 45, (8.0, 20.8, 8.0)), emission=12, name="shard_root")
    for sgn, nm in ((1, "r"), (-1, "l")):
        pts = catmull([(8 + sgn * 0.8, 19.4), (8 + sgn * 2.6, 20.8), (8 + sgn * 3.6, 23.4), (8 + sgn * 2.6, 25.6), (8 + sgn * 3.4, 27.2),
                       (8 + sgn * 4.4, 26.6)], step=1.0)
        curve_chain(m, pts, 0.8, 0.35, by_face(tone(VLEATHER, 2), up=tone(VLEATHER, 3)), x=8.0 + sgn * 0.3, name=f"tent_{nm}")
    m.hold = STAFF_HOLD
    return m, "Band staff (deep): void-steel rod split into two prongs round a glowing abyss shard, coiling tentacles"


# ---------------------------------------------------------------------------- staff_belfry
@reg("staff_belfry", "staff", "b")
def staff_belfry():
    """Silence sceptre: a black-iron shaft with engraved gold rings, an engraved gold diamond frame standing on
    a gold collar, a violet silence gem held in it by four claw prongs, a gold finial spike above and a small
    gold bell hanging from the frame's lower right corner."""
    m = HModel("staff_belfry")
    shaft(m, -14.0, 19.0, metal(BLACKIRON, 2), r=0.7)
    m.add((7.3, -15.5, 7.3), (8.7, -14.0, 8.7), metal(GOLD, 2), name="butt")
    m.add((7.0, -2.0, 7.0), (9.0, 5.0, 9.0), wrap(DARKLEATHER, 2, pitch=1.0, lean=0.5), name="grip")
    for yy in (-2.6, 5.0, 11.0):
        ring(m, yy, yy + 0.7, 1.05, engraved(GOLD, 2), name=f"ring{yy}")
    m.add((6.8, 18.5, 6.8), (9.2, 20.0, 9.2), engraved(GOLD, 2), name="collar")
    cy = 24.8
    pts = [(8.0, cy - 4.6), (12.6, cy), (8.0, cy + 4.6), (3.4, cy), (8.0, cy - 4.6)]
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        seg(m, a, b, 1.1, engraved(GOLD, 2), xt=1.4, over=0.55, name=f"frame{i}")

    def silence(t):
        if t.d == "up" or (t.r == 0 and t.c < t.w - 1):
            return "vio.4"
        if t.c + t.r < 2:
            return "vio.5"
        return "vio.3" if t.c < t.w / 2 else "vio.2"
    diamond(m, cy, 8.0, 2.2, 1.6, silence, name="gem", emission=6)
    for (dz, dy) in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        m.add((7.1, cy + dy * 2.2 - 0.4, 8 + dz * 2.2 - 0.4), (8.9, cy + dy * 2.2 + 0.4, 8 + dz * 2.2 + 0.4), metal(GOLD, 3), name=f"prong{dz}{dy}")
    for i, (y0, y1, r) in enumerate(((cy + 4.8, cy + 5.6, 0.7), (cy + 5.6, cy + 6.6, 0.45), (cy + 6.6, cy + 7.2, 0.2))):
        m.add((8 - r, y0, 8 - r), (8 + r, y1, 8 + r), metal(GOLD, 3), name=f"spike{i}")
    m.add((7.8, cy - 2.6, 10.9), (8.2, cy - 1.6, 11.3), flat("gold.2"), name="bell_link")
    bell(m, 8.0, cy - 4.4, 11.1, 1.4, 1.8, metal(GOLD, 3), lip=metal(GOLD, 2), name="hang_bell", depth=1.4)
    m.hold = STAFF_HOLD
    return m, "Band staff (belfry): black-iron shaft, engraved gold diamond frame, prong-set violet silence gem, hanging bell"


# ============================================================================ bellstaff
BS_HOLD = (8.0, 1.0, 8.0)
BZ = 13.6       # z of the hanging bell (hero bellstaff_fields gallows arm)


def octo_bell(m, x, by, z, layers, mats, name="bell"):
    """Bell from octagonal layers [(dy0, dy1, r)] above the mouth at by; mats(i) -> material."""
    out = []
    for i, (y0, y1, r) in enumerate(layers):
        octo(m, (x - r, by + y0, z - r), (x + r, by + y1, z + r), mats(i), "y", name=f"{name}{i}")
    return out


BELL_L = ((0.0, 0.6, 2.4), (0.6, 2.2, 2.0), (2.2, 3.6, 1.65), (3.6, 4.4, 1.15), (4.4, 5.0, 0.6))


def staff_shaft(m, mat, grip, y1=26.0, foot=None, name="rod"):
    m.add((7.3, -14.0, 7.3), (8.7, y1, 8.7), mat, name=name)
    m.add((7.0, -2.5, 7.0), (9.0, 4.5, 9.0), grip, name="grip")
    m.add((7.0, -15.6, 7.0), (9.0, -14.0, 9.0), foot or metal(STEEL, 2), name="foot")


@reg("bellstaff_rustwood", "bellstaff", "b")
def bellstaff_rustwood():
    """Foundry bellstaff: a black-iron rod with rust bands, the gallows arm a flat iron bar bolted on through a
    bronze cog at the bend (with a diagonal brace), a short chain carrying a rust-red iron bell with a raised
    iron band at the sound bow and a fixed rust drip."""
    m = HModel("bellstaff_rustwood")
    staff_shaft(m, metal(BLACKIRON, 2), wrap(DARKLEATHER, 2, pitch=1.0, lean=0.6), y1=27.5)
    for yy in (-9.0, 9.0, 18.0):
        m.add((7.1, yy, 7.1), (8.9, yy + 0.8, 8.9), metal(RUST, 2), name=f"band{yy}")
    m.add((7.4, 26.2, 8.0), (8.6, 27.4, 14.8), metal(BLACKIRON, 3), name="arm")
    gear(m, 26.8, 8.0, 1.8, metal(BRONZE, 2), x=8.0, xt=1.8, teeth=8, name="cog")
    m.add((6.9, 26.4, 7.6), (9.1, 27.2, 8.4), flat("steel.2"), name="cog_bolt")
    seg(m, (8.6, 22.6), (12.0, 26.4), 0.6, metal(BLACKIRON, 2), xt=0.7, name="brace")
    chain(m, [(BZ, 26.2), (BZ, 25.0), (BZ, 23.8), (BZ, 22.8)], mat_face=("steel.1", "steel.2"), mat_edge=metal(STEEL, 1), t=0.8)
    BR = rusted_iron(spots=((19.0, 13.0), (20.4, 14.6)), seed=2)
    octo_bell(m, 8.0, 17.6, BZ, BELL_L, lambda i: metal(RUST, 2) if i == 0 else BR)
    octo(m, (8 - 2.55, 18.2, BZ - 2.55), (8 + 2.55, 18.8, BZ + 2.55), metal(STEEL, 2), "y", name="iron_band")
    m.add((7.6, 16.6, BZ - 0.4), (8.4, 17.7, BZ + 0.4), metal(STEEL, 1), name="clapper")
    m.hold = BS_HOLD
    return m, "Band bellstaff (rustwood): black-iron rod, bolted iron arm with a bronze cog, chained rust-red iron bell"


@reg("bellstaff_dunes", "bellstaff", "b")
def bellstaff_dunes():
    """Caravan bellstaff: a brass rod, the gallows arm a curved brass hook ending in a sun knob, a sand tassel
    tied under the arm, and a sea-glass bell with a brass crown and lip ring hanging on a cord; amber clapper."""
    m = HModel("bellstaff_dunes")
    BR = ["bronze.1", "gold.2", "gold.3", "gold.4"]
    staff_shaft(m, metal(BR, 2), wrap(SAND, 1, pitch=0.9, lean=0.5), y1=26.0, foot=metal(GOLD, 2))
    pts = catmull([(8.0, 25.0), (9.0, 27.6), (11.6, 28.6), (14.0, 27.6), (14.8, 26.4)], step=1.0)
    curve_chain(m, pts, 1.2, 0.9, metal(BR, 2), name="hook")
    diamond(m, 26.2, 15.0, 0.8, 1.2, metal(GOLD, 3, rim=False), name="sun_knob")
    m.add((7.8, 23.6, BZ - 0.2), (8.2, 27.8, BZ + 0.2), flat("parch.3"), name="cord")
    octo_bell(m, 8.0, 17.8, BZ, BELL_L, lambda i: metal(BR, 3) if i in (0, 4) else
              (lambda t: "frost.2" if t.c == 1 else ("cyan.4" if t.c < t.w / 2 else "cyan.3")))
    m.add((7.6, 16.8, BZ - 0.4), (8.4, 17.9, BZ + 0.4), gem(AMBER, "legendary.3"), name="clapper")
    m.add((7.75, 22.0, 10.8), (8.25, 26.2, 11.2), flat("parch.3"), name="tassel_cord")
    m.add((7.4, 19.4, 10.6), (8.6, 22.0, 11.4), wrap(SAND, 2, pitch=0.5, lean=0.0), name="tassel")
    m.hold = BS_HOLD
    return m, "Band bellstaff (dunes): brass rod with a curved hook arm, sand tassel, sea-glass bell with brass crown"


ICEBELL = ["frost.0", "cyan.3", "frost.1", "frost.2"]


@reg("bellstaff_tundra", "bellstaff", "b")
def bellstaff_tundra():
    """Sleigh bellstaff: a frost-steel rod, a straight steel arm with snow lying on it and three icicles under
    it, and a round sleigh bell (crotal: a ball with a slot) of pale frost steel hung on a blue cord."""
    m = HModel("bellstaff_tundra")
    staff_shaft(m, metal(FROSTSTEEL, 2), wrap(BLUE, 2, pitch=1.0, lean=0.5), y1=27.0, foot=gem(ICE, "holy.2"))
    m.add((7.35, 25.8, 8.0), (8.65, 27.0, 15.0), metal(FROSTSTEEL, 2), name="arm")
    m.add((7.15, 27.0, 7.4), (8.85, 27.6, 15.2), flat("holy.2"), name="snow")
    m.add((7.1, 27.0, 7.1), (8.9, 28.2, 8.9), flat("holy.2"), name="snow_cap")
    for zz, L in ((9.8, 1.6), (11.4, 2.4), (15.0, 1.4)):
        for i, (dy, r) in enumerate(((0.0, 0.45), (L * 0.5, 0.3), (L, 0.15))):
            m.add((8 - r, 25.8 - dy - 0.7, zz - r), (8 + r, 25.8 - dy, zz + r), ice, name=f"icicle{zz}_{i}")
    m.add((7.8, 21.8, BZ - 0.2), (8.2, 25.8, BZ + 0.2), flat("mp.1"), name="cord")
    by = 19.4
    # five octagonal layers so the ball reads round in hand (three read as a box in game - r1)
    layers = ((-2.2, -1.6, 1.0), (-1.6, -0.9, 1.8), (-0.9, 0.9, 2.2), (0.9, 1.6, 1.8), (1.6, 2.2, 1.0))
    for i, (y0, y1, r) in enumerate(layers):
        # ice-blue like the reviewed band icon (r8: the frost-steel grey read as a different bell from the icon)
        octo(m, (8 - r, by + y0, BZ - r), (8 + r, by + y1, BZ + r),
             metal(ICEBELL, 1) if i < 2 else metal(ICEBELL, 2), "y", name=f"crotal{i}")
    # the slot: a dark slit across the lower half, both ways, and the round sound hole under it
    m.add((8 - 2.25, by - 0.75, BZ - 0.25), (8 + 2.25, by - 0.35, BZ + 0.25), flat("ink.2"), name="crotal_slot")
    m.add((8 - 0.25, by - 0.75, BZ - 2.25), (8 + 0.25, by - 0.35, BZ + 2.25), flat("ink.2"), name="crotal_slot2")
    m.add((7.5, by - 2.25, BZ - 0.5), (8.5, by - 2.15, BZ + 0.5), flat("ink.2"), name="crotal_hole")
    # one small glint on the shoulder facing the holder
    m.add((8 - 1.88, by + 1.0, BZ - 1.0), (8 - 1.7, by + 1.45, BZ - 0.4), flat("holy.2"), name="crotal_glint")
    m.add((7.6, by + 2.2, BZ - 0.4), (8.4, by + 2.6, BZ + 0.4), metal(FROSTSTEEL, 2), name="crotal_eye")
    m.hold = BS_HOLD
    return m, "Band bellstaff (tundra): frost-steel rod, snow-laden arm with icicles, round frost-steel sleigh bell"


@reg("bellstaff_mire", "bellstaff", "b")
def bellstaff_mire():
    """Pyre bellstaff: a soot rod with an ember crack, a drooping soot-iron arm, and an ash-grey bell split by a
    glowing ember crack from crown to lip, its gilt lip ring scorched; it hangs on a short soot chain."""
    m = HModel("bellstaff_mire")

    def rod(t):
        if t.d in ("east", "west") and t.c == t.w // 2 and 10.0 < t.y < 20.0:
            return "fire.1"
        return clamp(SOOT, 3 if t.c == 0 else 2)
    staff_shaft(m, rod, wrap(["ink.2", "ash.1", "cloth.0", "ash.2"], 1, pitch=1.0, lean=0.9), y1=26.5, foot=metal(SOOT, 3))
    pts = [(8.0, 26.0), (11.0, 26.8), (14.0, 26.0), (14.6, 25.0)]
    curve_chain(m, pts, 1.2, 1.0, metal(SOOT, 3), name="arm")
    chain(m, [(BZ, 25.0), (BZ, 23.9), (BZ, 22.8)], mat_face=("ash.2", "ash.3"), mat_edge=metal(SOOT, 2), t=0.8)
    by = 17.6

    def ashbell(t):
        if t.side and abs(t.u - 0.45) < 0.12:
            return "fire.1"
        return metal(ASH, 3)(t)
    octo_bell(m, 8.0, by, BZ, BELL_L, lambda i: metal(["ash.2", "gold.1", "gold.2", "gold.3"], 2) if i == 0 else ashbell)
    m.add((7.6, by - 1.0, BZ - 0.4), (8.4, by + 0.1, BZ + 0.4), metal(SOOT, 2), name="clapper")
    m.hold = BS_HOLD
    return m, "Band bellstaff (mire): soot rod and drooping arm, ash bell split by an ember crack, scorched gilt lip"


@reg("bellstaff_deep", "bellstaff", "b")
def bellstaff_deep():
    """Abyss lantern: a void-steel rod whose top curls over into a shepherd's crook toward +Z, a violet lantern
    bell hanging from the crook's end, and a drop of cyan light held under its mouth (the lure; it glows)."""
    m = HModel("bellstaff_deep")
    staff_shaft(m, metal(VSTEEL, 3), wrap(VLEATHER, 1, pitch=1.0, lean=0.7), y1=24.0, foot=flat("vio.2"))
    pts = catmull([(8.0, 23.6), (8.2, 26.6), (10.2, 28.8), (12.8, 28.8), (14.4, 27.4), (14.4, 25.6), (13.6, 24.8)], step=1.0)
    curve_chain(m, pts, 1.3, 0.8, metal(VSTEEL, 3), name="crook")
    m.add((7.8, 21.8, BZ - 0.2), (8.2, 25.0, BZ + 0.2), flat("vio.1"), name="tether")
    octo_bell(m, 8.0, 17.6, BZ, BELL_L, lambda i: metal(VIO, 3) if i == 0 else metal(VIO, 2))
    diamond(m, 15.8, BZ, 0.9, 0.9, flat("cyan.5"), name="lure", emission=13)
    diamond(m, 15.8, BZ, 0.5, 1.3, flat("cyan.4"), name="lure_core", emission=13)
    m.hold = BS_HOLD
    return m, "Band bellstaff (deep): void-steel crook, violet lantern bell, glowing cyan lure under its mouth"


@reg("bellstaff_belfry", "bellstaff", "b")
def bellstaff_belfry():
    """Belfry bellstaff: a black-iron rod with engraved gold rings; the arm carries a small gold belfry - two
    posts under a stepped gold roof with a finial - and the gold bell hangs inside it."""
    m = HModel("bellstaff_belfry")
    staff_shaft(m, metal(BLACKIRON, 2), wrap(DARKLEATHER, 2, pitch=1.0, lean=0.5), y1=26.0, foot=metal(GOLD, 2))
    for yy in (-2.9, 4.5, 12.0):
        ring(m, yy, yy + 0.6, 1.0, engraved(GOLD, 2), name=f"ring{yy}")
    m.add((7.3, 24.8, 8.0), (8.7, 26.0, 16.2), engraved(GOLD, 2), name="arm")
    for zz in (10.6, 16.6):
        m.add((7.5, 17.0, zz - 0.4), (8.5, 24.8, zz + 0.4), metal(GOLD, 3), name=f"post{zz}")
    m.add((7.5, 16.4, 10.0), (8.5, 17.0, 17.2), metal(GOLD, 2), name="sill")
    for i, (y0, y1, hw) in enumerate(((26.0, 26.8, 4.2), (26.8, 27.6, 3.2), (27.6, 28.4, 2.0), (28.4, 29.2, 0.9))):
        m.add((6.6 + i * 0.25, y0, BZ - hw), (9.4 - i * 0.25, y1, BZ + hw), engraved(GOLD, 2) if i == 0 else metal(GOLD, 3), name=f"roof{i}")
    m.add((7.75, 29.2, BZ - 0.25), (8.25, 30.6, BZ + 0.25), metal(GOLD, 3), name="finial")
    octo_bell(m, 8.0, 18.4, BZ, ((0.0, 0.6, 2.2), (0.6, 2.0, 1.85), (2.0, 3.3, 1.5), (3.3, 4.0, 1.05), (4.0, 4.6, 0.55)),
              lambda i: metal(GOLD, 3) if i == 0 else engraved(GOLD, 2) if i == 1 else metal(GOLD, 3))
    m.add((7.8, 23.0, BZ - 0.2), (8.2, 24.8, BZ + 0.2), flat("gold.2"), name="bell_hook")
    m.add((7.6, 17.4, BZ - 0.4), (8.4, 18.5, BZ + 0.4), metal(GOLD, 2), name="clapper")
    m.hold = BS_HOLD
    return m, "Band bellstaff (belfry): black-iron rod, a little gold belfry with a stepped roof, gold bell inside"


@reg("bellstaff_resonant", "bellstaff", "b")
def bellstaff_resonant():
    """Resonant bellstaff: a gold rod, a gold crescent rising from the arm end, and a cyan crystal bell floating
    under the crescent's horn (no cord - it hangs in the air), a crystal finial on the rod top and a gold
    resonance ring floating round the bell's waist."""
    m = HModel("bellstaff_resonant")
    staff_shaft(m, metal(GOLD, 3), wrap(CREAM, 1, pitch=1.0, lean=0.5), y1=26.0, foot=metal(GOLD, 2))
    for yy in (-2.9, 4.5):
        ring(m, yy, yy + 0.6, 1.0, engraved(GOLD, 2), name=f"ring{yy}")
    m.add((7.4, 24.8, 8.0), (8.6, 25.8, 13.0), metal(GOLD, 3), name="arm")
    pts = catmull([(12.6, 25.4), (14.6, 26.4), (15.6, 28.4), (15.0, 30.2), (13.6, 30.8)], step=0.9)
    curve_chain(m, pts, 1.0, 0.5, metal(GOLD, 3), name="crescent")
    diamond(m, 27.4, 8.0, 1.0, 1.2, crystal, name="finial", emission=12)
    m.add((7.4, 26.0, 7.4), (8.6, 26.4, 8.6), metal(GOLD, 3), name="finial_seat")
    octo_bell(m, 8.0, 17.4, BZ, BELL_L, lambda i: crystal)
    octagon_ring(m, 20.0, BZ, 3.0, 0.4, metal(GOLD, 3, rim=False), x=8.0, xt=0.5, name="waist_ring", n=10, phase=0)
    for b in m.boxes:
        if b.name.startswith("bell"):
            b.emission = 9
    m.hold = BS_HOLD
    return m, "Band bellstaff (resonant): gold rod and crescent, a floating cyan crystal bell circled by a gold ring"


# ============================================================================ bellhammer
BH_HOLD = (8.0, -4.0, 8.0)
HEAD = ((14.6, 15.6, 5.8), (15.6, 16.8, 5.2), (16.8, 18.2, 4.6), (18.2, 22.8, 4.15), (22.8, 24.0, 3.8), (24.0, 25.0, 3.1),
        (25.0, 25.8, 2.0))


def mouth_down(base):
    """Material for the lowest bell layer: the dark mouth seen from below, lip colour elsewhere."""
    return by_face(base, down=lambda t: "ink.0" if (1 <= t.c < t.w - 1 and 1 <= t.r < t.h - 1) else None)


def head(m, layers, mats, name="bell"):
    for i, (y0, y1, r) in enumerate(layers):
        mat = mats(i)
        if i == 0:
            mat = mouth_down(mat)
        octo(m, (8 - r, y0, 8 - r), (8 + r, y1, 8 + r), mat, "y", name=f"{name}{i}")


def hammer_haft(m, grip, haft, pommel=None, socket=None, haft_r=0.7, top=15.5):
    m.add((7.1, -8.6, 7.1), (8.9, -0.5, 8.9), grip, name="grip")
    m.add((8 - haft_r, -0.5, 8 - haft_r), (8 + haft_r, top, 8 + haft_r), haft, name="haft")
    m.add((7.0, 14.6, 7.0), (9.0, 15.6, 9.0), socket or haft, name="socket")
    if pommel:
        pommel(m)


@reg("bellhammer_fields", "bellhammer", "b")
def bellhammer_fields():
    """Field bell mace: an ash haft with twine grip and an iron foot, a bronze bell head (mouth down over the
    socket) with a riveted iron band round the sound bow, a twine loop knotted through the crown."""
    m = HModel("bellhammer_fields")
    hammer_haft(m, wrap(TWINE, 2, pitch=1.0, lean=0.6), grain(ASHWOOD, 1, seed=4),
                pommel=lambda m: m.add((7.0, -10.2, 7.0), (9.0, -8.6, 9.0), metal(IRON, 2), name="foot"),
                socket=metal(IRON, 2))
    ring(m, -0.9, -0.3, 1.05, metal(IRON, 2), name="collar")
    head(m, HEAD, lambda i: metal(BRONZE, 3) if i == 0 else metal(BRONZE, 2))
    octo(m, (8 - 4.75, 17.0, 8 - 4.75), (8 + 4.75, 18.0, 8 + 4.75), metal(IRON, 2), "y", name="iron_band")
    for k in range(8):
        a = math.radians(k * 45 + 22.5)
        x, z = 8 + 4.65 * math.cos(a), 8 + 4.65 * math.sin(a)
        m.add((x - 0.3, 17.2, z - 0.3), (x + 0.3, 17.8, z + 0.3), flat("steel.3"), name=f"rivet{k}")
    # twine loop through the crown + knot
    m.add((7.75, 25.8, 6.6), (8.25, 28.0, 7.1), flat("parch.3"), name="loop_a")
    m.add((7.75, 25.8, 8.9), (8.25, 28.0, 9.4), flat("parch.3"), name="loop_b")
    m.add((7.75, 27.6, 6.6), (8.25, 28.1, 9.4), flat("parch.3"), name="loop_top")
    m.add((7.5, 25.6, 7.5), (8.5, 26.4, 8.5), flat("parch.2"), name="knot")
    m.hold = BH_HOLD
    return m, "Band bellhammer (fields): ash haft, bronze bell head with a riveted iron band, twine loop on the crown"


@reg("bellhammer_dunes", "bellhammer", "b")
def bellhammer_dunes():
    """Hourglass maul: the head is an hourglass standing on the haft - brass base lip, a sea-glass lower bulb
    with amber sand heaped in it, a brass waist ring, a glass upper bulb with the sand that is left near its
    neck and a thin running stream, a brass cap; brass haft, sand grip."""
    m = HModel("bellhammer_dunes")
    BR = ["bronze.1", "gold.2", "gold.3", "gold.4"]
    hammer_haft(m, wrap(SAND, 1, pitch=0.9, lean=0.5), metal(BR, 2),
                pommel=lambda m: m.add((7.0, -10.2, 7.0), (9.0, -8.6, 9.0), metal(GOLD, 3), name="pommel"), socket=metal(BR, 3))

    def glass(level, above):
        def f(t):
            if t.d in ("up", "down"):
                return "cyan.3"
            sand = t.y < level if not above else t.y > level
            if sand:
                return "legendary.2" if t.c < t.w / 2 else "legendary.1"
            return "frost.2" if t.c == 1 else ("cyan.4" if t.c < t.w / 2 else "cyan.3")
        return f
    octo(m, (8 - 5.4, 14.6, 8 - 5.4), (8 + 5.4, 15.6, 8 + 5.4), mouth_down(metal(BR, 3)), "y", name="base_lip")
    for i, (y0, y1, r) in enumerate(((15.6, 17.2, 4.6), (17.2, 18.8, 3.6), (18.8, 19.8, 2.2))):
        octo(m, (8 - r, y0, 8 - r), (8 + r, y1, 8 + r), glass(17.6, False), "y", name=f"low{i}")
    octo(m, (8 - 2.0, 19.8, 8 - 2.0), (8 + 2.0, 20.8, 8 + 2.0), metal(BR, 3), "y", name="waist")
    for i, (y0, y1, r) in enumerate(((20.8, 21.8, 2.2), (21.8, 23.4, 3.6), (23.4, 25.0, 4.6))):
        octo(m, (8 - r, y0, 8 - r), (8 + r, y1, 8 + r), glass(23.6, True) if i else glass(99, True), "y", name=f"up{i}")
    octo(m, (8 - 5.0, 25.0, 8 - 5.0), (8 + 5.0, 26.0, 8 + 5.0), metal(BR, 3), "y", name="cap")
    m.add((7.6, 26.0, 7.6), (8.4, 27.4, 8.4), metal(GOLD, 3), name="cap_knob")
    for x0 in (5.4, 10.3):
        m.add((x0, 15.6, 7.7), (x0 + 0.3, 25.0, 8.3), metal(BR, 2), name=f"post{x0}")
    m.hold = BH_HOLD
    return m, "Band bellhammer (dunes): hourglass head - brass lip, waist and cap, sea-glass bulbs with amber sand"


@reg("bellhammer_tundra", "bellhammer", "b")
def bellhammer_tundra():
    """Ice bell maul: an ice bell head (pale, faceted), snow heaped on the crown and lying on the shoulders, a
    frost-steel lip band and two icicles hanging under the lip on the -Z side; frost-steel haft, blue grip."""
    m = HModel("bellhammer_tundra")
    hammer_haft(m, wrap(BLUE, 2, pitch=1.0, lean=0.5), metal(FROSTSTEEL, 2),
                pommel=lambda m: diamond(m, -9.6, 8.0, 1.2, 1.4, gem(ICE, "holy.2"), name="pommel"), socket=metal(FROSTSTEEL, 2))
    head(m, HEAD, lambda i: metal(FROSTSTEEL, 2) if i == 0 else ice)
    octo(m, (8 - 4.0, 24.0, 8 - 4.0), (8 + 4.0, 24.6, 8 + 4.0), flat("holy.2"), "y", name="snow_shoulder")
    for i, (y0, y1, r) in enumerate(((25.8, 26.8, 2.3), (26.8, 27.6, 1.5), (27.6, 28.2, 0.7))):
        octo(m, (8 - r, y0, 8 - r), (8 + r, y1, 8 + r), by_face(flat("holy.2"), side=lambda t: "holy.1" if t.r == t.h - 1 else "holy.2"),
             "y", name=f"snow{i}")
    for zz, L in ((3.4, 2.6), (5.4, 1.6)):
        for i, (dy, r) in enumerate(((0.0, 0.5), (L * 0.5, 0.32), (L, 0.16))):
            m.add((8 - r, 14.6 - dy - 0.8, zz - r), (8 + r, 14.6 - dy, zz + r), ice, name=f"icicle{zz}_{i}")
    m.hold = BH_HOLD
    return m, "Band bellhammer (tundra): faceted ice bell head under heaped snow, frost-steel lip, two icicles"


@reg("bellhammer_mire", "bellhammer", "b")
def bellhammer_mire():
    """Pyre bell maul: an ash-grey bell head split from crown to lip by a glowing ember crack on both broad sides,
    a gilt band round the sound bow broken away on the +Z side, a soot haft with an ember line, cloth grip."""
    m = HModel("bellhammer_mire")
    hammer_haft(m, wrap(["ink.2", "ash.1", "cloth.0", "ash.2"], 1, pitch=1.0, lean=0.9), metal(SOOT, 2),
                pommel=lambda m: bell(m, 8.0, -10.6, 8.0, 2.4, 2.2, metal(SOOT, 3), name="pommel_bell"), socket=metal(SOOT, 3))
    head(m, HEAD, lambda i: metal(ASH, 2) if i == 0 else metal(ASH, 3))
    # ember crack: one glowing strip per head layer on both broad faces, stepping in z like a zigzag split
    zs = (9.9, 9.3, 10.1, 9.4, 9.9, 9.3, 9.1)     # off the octagon's vertex strip so it sits on the visible flat
    for i, (y0, y1, r) in enumerate(HEAD):
        if i == 0:
            continue
        for x0 in (8 - r - 0.06, 8 + r - 0.04):
            m.add((x0, y0, zs[i] - 0.3), (x0 + 0.1, y1, zs[i] + 0.3), flat("fire.1" if i % 2 else "fire.2"), emission=9,
                  name=f"crack{i}_{x0:.1f}")
            if i < len(HEAD) - 1:
                za, zb = sorted((zs[i], zs[i + 1]))
                m.add((x0, y1 - 0.3, za - 0.3), (x0 + 0.1, y1 + 0.3, zb + 0.3), flat("fire.1"), emission=9, name=f"crackj{i}_{x0:.1f}")
    # broken gilt band: an arc of segments round the sound bow, missing on +Z
    for k in range(8):
        a = math.radians(k * 45 + 22.5)
        if 30 < (k * 45 + 22.5) < 130:
            continue
        x, z = 8 + 4.75 * math.cos(a), 8 + 4.75 * math.sin(a)
        m.add((x - 1.0, 16.9, z - 1.0), (x + 1.0, 17.7, z + 1.0), metal(GOLD, 3), rot=("y", 45 if k % 2 else 0, (x, 17.3, z)) if k % 2 else None,
              name=f"gilt{k}")
    m.hold = BH_HOLD
    return m, "Band bellhammer (mire): ash bell head split by an ember crack, broken gilt band, soot haft"


@reg("bellhammer_deep", "bellhammer", "b")
def bellhammer_deep():
    """Abyss bell maul: a violet bell head with a crown of three void-steel spikes, and void light welling out
    of the mouth and running down onto the socket in three glowing drips; void-steel haft with a violet grip."""
    m = HModel("bellhammer_deep")
    hammer_haft(m, wrap(VLEATHER, 1, pitch=1.0, lean=0.7), metal(VSTEEL, 3),
                pommel=lambda m: octo(m, (7.0, -10.6, 7.0), (9.0, -8.6, 9.0), metal(VSTEEL, 2), "x", name="pommel"),
                socket=metal(VSTEEL, 3))
    head(m, HEAD, lambda i: metal(VIO, 3) if i == 0 else metal(VIO, 2))
    for k, (dz, dx, h) in enumerate(((0, 0, 4.0), (-1.4, 0, 2.6), (1.4, 0, 2.6))):
        for i, (y0, y1, r) in enumerate(((25.8, 25.8 + h * 0.4, 0.7), (25.8 + h * 0.4, 25.8 + h * 0.75, 0.45), (25.8 + h * 0.75, 25.8 + h, 0.2))):
            m.add((8 + dx - r, y0, 8 + dz - r), (8 + dx + r, y1, 8 + dz + r), metal(VSTEEL, 3), name=f"spike{k}_{i}")
    # void light: a glowing pool in the mouth and drips running down (no outline - it is light)
    m.add((5.0, 14.4, 5.0), (11.0, 14.7, 11.0), flat("vio.4"), emission=12, name="pool")
    for k, (x, z, L) in enumerate(((7.0, 9.2, 2.6), (9.1, 7.0, 1.6), (8.2, 6.6, 3.4))):
        m.add((x - 0.3, 14.4 - L, z - 0.3), (x + 0.3, 14.4, z + 0.3), flat("vio.4"), emission=12, name=f"drip{k}")
        m.add((x - 0.4, 14.4 - L - 0.5, z - 0.4), (x + 0.4, 14.4 - L, z + 0.4), flat("vio.5"), emission=12, name=f"drop{k}")
    m.hold = BH_HOLD
    return m, "Band bellhammer (deep): violet bell head with a three-spike void crown, void light dripping from the mouth"


@reg("bellhammer_belfry", "bellhammer", "b")
def bellhammer_belfry():
    """Belfry maul: a gold bell head with an engraved band round the waist, a ruby set on each broad face of the
    band, a steel spire rising from the crown in three stepped stages, black-iron haft with gold rings."""
    m = HModel("bellhammer_belfry")
    hammer_haft(m, wrap(DARKLEATHER, 2, pitch=1.0, lean=0.5), metal(BLACKIRON, 2),
                pommel=lambda m: bell(m, 8.0, -10.8, 8.0, 2.6, 2.4, metal(GOLD, 3), lip=metal(GOLD, 2), name="pommel_bell"),
                socket=engraved(GOLD, 2))
    for yy in (2.0, 9.0):
        ring(m, yy, yy + 0.6, 0.95, metal(GOLD, 3), name=f"ring{yy}")
    head(m, HEAD, lambda i: metal(GOLD, 3) if i in (0, 2) else metal(GOLD, 2))
    octo(m, (8 - 4.3, 19.6, 8 - 4.3), (8 + 4.3, 21.4, 8 + 4.3), engraved(GOLD, 2), "y", name="engraved_band")
    for x0, x1 in ((3.4, 3.8), (12.2, 12.6)):
        m.add((x0, 19.8, 7.2), (x1, 21.2, 8.8), gem(RUBY, "hp.3"), name=f"ruby{x0}")
    for i, (y0, y1, r) in enumerate(((25.8, 27.0, 1.0), (27.0, 28.6, 0.7), (28.6, 30.0, 0.45), (30.0, 31.2, 0.2))):
        octo(m, (8 - r, y0, 8 - r), (8 + r, y1, 8 + r), metal(BRIGHT, 2), "y", name=f"spire{i}")
    m.add((7.3, 26.6, 7.3), (8.7, 27.0, 8.7), metal(GOLD, 3), name="spire_ring")
    m.hold = BH_HOLD
    return m, "Band bellhammer (belfry): gold bell head with an engraved ruby-set band, stepped steel spire"


@reg("bellhammer_resonant", "bellhammer", "b")
def bellhammer_resonant():
    """Resonant maul: a faceted cyan crystal bell head held on a gold socket, two gold bands floating clear round
    the sound bow and the shoulder (they touch nothing), a floating crystal point above the crown; gold haft."""
    m = HModel("bellhammer_resonant")
    hammer_haft(m, wrap(CREAM, 1, pitch=1.0, lean=0.5), metal(GOLD, 3),
                pommel=lambda m: diamond(m, -9.6, 8.0, 1.1, 1.3, crystal, name="pommel", emission=12), socket=engraved(GOLD, 2))
    head(m, HEAD, lambda i: crystal)
    for b in m.boxes:
        if b.name.startswith("bell"):
            b.emission = 7
    octagon_xz = lambda y, r, nm: [m.add((8 - r, y, 8 - r), (8 + r, y + 0.5, 8 + r), metal(GOLD, 3, rim=False), name=nm),
                                    m.add((8 - r * 0.83, y + 0.02, 8 - r * 0.83), (8 + r * 0.83, y + 0.48, 8 + r * 0.83),
                                          metal(GOLD, 3, rim=False), rot=("y", 45, (8, y, 8)), name=nm + "_45")]
    # hollow floating bands: four bars each (a square ring) turned to octagons
    for y, r, nm in ((16.4, 6.4, "band_low"), (24.0, 4.6, "band_high")):
        for rot in (0, 45):
            for (fx, tx, fz, tz) in ((-r, r, -r, -r + 0.5), (-r, r, r - 0.5, r), (-r, -r + 0.5, -r, r), (r - 0.5, r, -r, r)):
                m.add((8 + fx, y, 8 + fz), (8 + tx, y + 0.5, 8 + tz), metal(GOLD, 3, rim=False),
                      rot=("y", 45, (8, y + 0.25, 8)) if rot else None, name=f"{nm}{rot}_{fx}{fz}")
    del octagon_xz
    diamond(m, 28.0, 8.0, 1.2, 1.2, crystal, name="float_point", emission=12)
    m.hold = BH_HOLD
    return m, "Band bellhammer (resonant): faceted crystal bell head, two floating gold bands, floating crystal point"


# ============================================================================ tome
TOME_HOLD = (8.0, 4.0, 8.0)
Y0, Y1, Z0, Z1 = 0.0, 13.0, 3.5, 12.5


def board_mat(base, light, dark, line=None, frame=2):
    """Cover board: lit top/left edge, dark bottom/right, optional tooled frame line ``frame`` texels in."""
    def f(t):
        if t.d in ("east", "west"):
            if t.c == 0 or t.r == 0:
                return light
            if t.c == t.w - 1 or t.r == t.h - 1:
                return dark
            if line and (t.c == frame or t.r == frame or t.c == t.w - 1 - frame or t.r == t.h - 1 - frame):
                return line
            return base
        return light if t.d == "up" else base
    return f


def pages_mat(a="parch.4", b="parch.3", side="parch.2"):
    def f(t):
        if t.d in ("up", "down", "south"):
            return a if (int(t.x * 2) % 2 == 0) else b
        return side
    return f


def book(m, board, spine, bands=None, pages=None, spine_ramp=None):
    m.add((5.75, Y0, Z0), (6.5, Y1, Z1), board, name="board_back")
    m.add((9.5, Y0, Z0), (10.25, Y1, Z1), board, name="board_front")
    m.add((6.5, Y0 + 0.5, Z0 + 0.25), (9.5, Y1 - 0.5, Z1 - 0.5), pages or pages_mat(), name="pages")
    m.add((5.75, Y0, 3.0), (10.25, Y1, 3.5), spine, name="spine")
    for yy in (bands or ()):
        m.add((6.0, yy, 2.6), (10.0, yy + 0.75, 3.1), metal(spine_ramp, 3) if spine_ramp else spine, name=f"band{yy}")


def both_boards(m, start):
    """Mirror every box added since ``start`` that sits on the front board (x > 10) onto the back board."""
    for b in list(m.boxes[start:]):
        rot = (b.rot[0], b.rot[1], (16 - b.rot[2][0], b.rot[2][1], b.rot[2][2])) if b.rot else None
        m.add((16 - b.to[0], b.frm[1], b.frm[2]), (16 - b.frm[0], b.to[1], b.to[2]), b.mat, rot=rot, emission=b.emission,
              shade=b.shade, name=b.name + "_w")


def corners(m, mat, size=1.75):
    for yy, nm in ((Y0 - 0.1, "low"), (Y1 - size, "high")):
        m.add((5.6, yy, Z1 - size), (10.4, yy + size + 0.1, Z1 + 0.15), mat, name=f"cap_{nm}")


@reg("tome_fields", "tome", "b")
def tome_fields():
    """Hedge book: brown calf boards with a blind-tooled frame and stitched corners, an ember device raised on
    both covers (leather boss with a painted flame), a twine tie wrapped round the fore edge, and a red cloth
    bookmark ribbon hanging out of the bottom."""
    m = HModel("tome_fields")
    book(m, board_mat("leather.2", "leather.3", "leather.0", line="leather.1"), metal(LEATHER, 2), bands=(1.5, 5.5, 9.5),
         spine_ramp=LEATHER)
    s = len(m.boxes)
    diamond(m, 7.6, 8.0, 2.3, 0.3, metal(LEATHER, 2, rim=False), x=10.4, name="boss")

    # ember device: a teardrop flame built from rows (wide hot base, tapering tip), on the leather boss
    for i, (y0, y1, hw, c) in enumerate(((5.6, 6.4, 1.0, "fire.0"), (6.4, 7.4, 1.25, "fire.1"), (7.4, 8.2, 1.0, "fire.1"),
                                         (8.2, 8.9, 0.6, "fire.2"), (8.9, 9.6, 0.3, "fire.2"))):
        m.add((10.5, y0, 8.0 - hw), (10.7, y1, 8.0 + hw), flat(c), name=f"ember{i}")
    m.add((10.7, 6.4, 7.6), (10.8, 7.6, 8.4), flat("fire.2"), name="ember_core")
    both_boards(m, s)
    m.add((10.25, 5.8, Z1 - 0.1), (10.55, 6.6, Z1 + 0.35), flat("parch.3"), name="tie_front")
    m.add((5.45, 5.8, Z1 - 0.1), (5.75, 6.6, Z1 + 0.35), flat("parch.3"), name="tie_back")
    m.add((5.6, 5.8, Z1 + 0.0), (10.4, 6.6, Z1 + 0.35), flat("parch.2"), name="tie_edge")
    m.add((7.75, -2.6, 9.8), (8.25, 0.5, 10.6), by_face(tone(CLOTH, 2), side=lambda t: "cloth.1" if t.r > t.h - 2 else "cloth.2"),
          name="ribbon")
    m.hold = TOME_HOLD
    return m, "Band tome (fields): calf boards with a raised ember device, twine tie, cloth bookmark ribbon"


@reg("tome_rustwood", "tome", "b")
def tome_rustwood():
    """Foundry ledger: rusted iron plates riveted onto leather boards, a raised cog on both covers, an iron hasp
    hinged across the fore edge, and a short chain hanging from the lower corner with an iron key."""
    m = HModel("tome_rustwood")
    book(m, board_mat("rust.2", "rust.3", "rust.0", line="rust.1"), metal(DARKLEATHER, 2), bands=(1.5, 5.5, 9.5), spine_ramp=RUST)
    s = len(m.boxes)
    for yy in (0.8, 12.2):
        for zz in (4.3, 11.7):
            m.add((10.25, yy - 0.3, zz - 0.3), (10.55, yy + 0.3, zz + 0.3), flat("steel.2"), name=f"rivet{yy}{zz}")
    gear(m, 6.8, 7.8, 2.0, metal(STEEL, 2), x=10.5, xt=0.4, teeth=8, name="cog")
    m.add((10.55, 6.3, 7.3), (10.8, 7.3, 8.3), flat("bronze.3"), name="cog_pin")
    both_boards(m, s)
    m.add((5.5, 5.6, Z1 - 0.9), (10.5, 7.4, Z1 + 0.35), metal(STEEL, 2), name="hasp")
    m.add((10.5, 6.1, Z1 - 0.6), (10.8, 6.9, Z1 + 0.1), flat("rust.2"), name="hasp_pin")
    chain(m, [(Z1 - 0.3, 0.2), (Z1 - 0.1, -1.0), (Z1 + 0.1, -2.2), (Z1 + 0.2, -3.2)], x=10.0,
          mat_face=("steel.1", "steel.2"), mat_edge=metal(STEEL, 1), t=0.8, name="key_chain")
    m.add((9.8, -5.6, Z1 - 0.1), (10.2, -3.4, Z1 + 0.5), metal(STEEL, 2), name="key_shank")
    m.add((9.8, -5.6, Z1 + 0.5), (10.2, -4.9, Z1 + 1.3), metal(STEEL, 2), name="key_bit")
    m.hold = TOME_HOLD
    return m, "Band tome (rustwood): riveted rusted iron covers with a raised cog, iron hasp, chained key"


@reg("tome_dunes", "tome", "b")
def tome_dunes():
    """Sun ledger: sun-bleached parchment boards with gold corner caps, a prism set in a gold mount on both
    covers (splitting light into a painted band), a gold clasp, and a sand tassel hanging from the spine foot."""
    m = HModel("tome_dunes")
    book(m, board_mat("parch.3", "parch.4", "parch.1", line="parch.2"), metal(SAND, 2), bands=(1.5, 5.5, 9.5), spine_ramp=GOLD)
    corners(m, metal(GOLD, 3))
    s = len(m.boxes)
    diamond(m, 7.2, 7.8, 2.2, 0.3, metal(GOLD, 3, rim=False), x=10.4, name="mount")

    def prism(t):
        if t.d != "east":
            return "frost.1"
        if t.r >= t.h - 1:
            return ("hp.2", "lightning.1", "mp.2")[min(2, int(t.u * 3))]
        return "frost.2" if t.c < t.w / 2 else "cyan.4"
    m.add((10.55, 5.4, 7.0), (10.95, 9.0, 8.6), prism, name="prism")
    both_boards(m, s)
    m.add((5.55, 6.0, Z1 - 0.6), (10.45, 7.2, Z1 + 0.3), metal(GOLD, 3), name="clasp")
    m.add((7.8, -2.2, 3.0), (8.2, 0.2, 3.4), flat("parch.3"), name="tassel_cord")
    m.add((7.4, -4.6, 2.8), (8.6, -2.2, 3.6), wrap(SAND, 2, pitch=0.5, lean=0.0), name="tassel")
    m.hold = TOME_HOLD
    return m, "Band tome (dunes): sun-bleached parchment boards, gold corners, mounted prism, sand tassel"


@reg("tome_tundra", "tome", "b")
def tome_tundra():
    """Winter hymnal: frost-blue boards with a raised stave of three silver lines and one eighth note on both
    covers, snow lying along the top edge, frost-steel corner caps and an icicle hanging from the lower corner."""
    m = HModel("tome_tundra")
    book(m, board_mat("mp.1", "mp.2", "mp.0", line="rare.1"), metal(BLUE, 2), bands=(1.5, 5.5, 9.5), spine_ramp=FROSTSTEEL)
    corners(m, metal(FROSTSTEEL, 3), size=1.5)
    s = len(m.boxes)
    for yy in (5.0, 6.75, 8.5):
        m.add((10.25, yy, 4.6), (10.45, yy + 0.4, 11.4), flat("frost.2"), name=f"stave{yy}")
    m.add((10.25, 5.0, 8.2), (10.6, 9.8, 8.6), flat("holy.2"), name="note_stem")
    m.add((10.25, 4.4, 7.0), (10.65, 5.6, 8.6), flat("holy.2"), name="note_head")
    m.add((10.25, 9.0, 8.6), (10.6, 9.8, 9.8), flat("holy.2"), name="note_flag")
    both_boards(m, s)
    m.add((5.6, Y1, Z0 - 0.3), (10.4, Y1 + 0.6, Z1 + 0.1), by_face(flat("holy.2"), side=lambda t: "holy.1" if t.r == t.h - 1 else "holy.2"),
          name="snow")
    for i, (dy, r) in enumerate(((0.0, 0.5), (1.2, 0.32), (2.2, 0.16))):
        m.add((10.0 - r, Y0 - dy - 1.0, Z1 - 0.6 - r), (10.0 + r, Y0 - dy, Z1 - 0.6 + r), ice, name=f"icicle{i}")
    m.hold = TOME_HOLD
    return m, "Band tome (tundra): frost-blue boards with a raised stave and note, snow on top, icicle"


@reg("tome_mire", "tome", "b")
def tome_mire():
    """Pyre psalter: ash-grey cloth boards scorched dark at the fore corners (embers smouldering in the char),
    a gold bell device raised on both covers, an iron spine, and a scorched ribbon hanging from the bottom."""
    m = HModel("tome_mire")

    def ashboard(t):
        if t.d in ("east", "west"):
            dz = Z1 - t.z
            corner = (t.y < 2.2 or t.y > Y1 - 2.2) and dz < 2.2 and (dz + min(t.y, Y1 - t.y)) < 2.8
            if corner:
                return "fire.0" if (int(t.y * 2) + int(t.z * 2)) % 5 == 0 else "ash.0"
        return board_mat("ash.2", "ash.3", "ash.1", line="ash.1")(t)
    book(m, ashboard, metal(SOOT, 2), bands=(1.5, 5.5, 9.5), spine_ramp=SOOT)
    s = len(m.boxes)
    BX = 10.25
    for i, (y0, y1, hw) in enumerate(((4.6, 5.2, 2.2), (5.2, 6.8, 1.8), (6.8, 8.2, 1.5), (8.2, 8.8, 1.0), (8.8, 9.3, 0.45))):
        m.add((BX, y0, 8.0 - hw), (BX + 0.35 + (0.15 if i == 0 else 0), y1, 8.0 + hw), metal(GOLD, 3 if i == 0 else 2), name=f"bell{i}")
    m.add((BX, 3.8, 7.6), (BX + 0.35, 4.6, 8.4), metal(GOLD, 3), name="clapper")
    both_boards(m, s)
    m.add((7.75, -3.0, 9.8), (8.25, 0.5, 10.6), by_face(tone(CLOTH, 1), side=lambda t: ("fire.0" if t.r == t.h - 1 else "ash.0")
                                                       if t.r > t.h - 3 else "cloth.1"), name="ribbon")
    m.hold = TOME_HOLD
    return m, "Band tome (mire): scorched ash cloth boards with smouldering corners, raised gold bell, burnt ribbon"


@reg("tome_belfry", "tome", "b")
def tome_belfry():
    """Book of silence: black boards framed in raised gold strips, a gold bell-tower device on both covers, gold
    corner caps, and a gold hasp closed by a violet padlock that hangs from the fore edge on a short shackle."""
    m = HModel("tome_belfry")
    book(m, board_mat("ink.3", "ink.5", "ink.1"), metal(BLACKIRON, 2), bands=(1.5, 5.5, 9.5), spine_ramp=GOLD)
    corners(m, metal(GOLD, 3), size=1.5)
    s = len(m.boxes)
    for (y0, y1, z0, z1) in ((1.0, 1.5, 4.6, 11.4), (11.5, 12.0, 4.6, 11.4), (1.0, 12.0, 4.6, 5.1), (1.0, 12.0, 10.9, 11.4)):
        m.add((10.25, y0, z0), (10.5, y1, z1), metal(GOLD, 3, rim=False), name=f"frame{y0}{z0}")
    m.add((10.25, 3.4, 7.2), (10.6, 9.0, 8.8), engraved(GOLD, 2), name="tower")
    m.add((10.25, 9.0, 7.5), (10.6, 10.4, 8.5), metal(GOLD, 3), name="tower_roof")
    m.add((10.6, 6.2, 7.6), (10.75, 7.4, 8.4), flat("ink.1"), name="tower_window")
    both_boards(m, s)
    m.add((5.55, 6.0, Z1 - 0.8), (10.45, 7.2, Z1 + 0.3), metal(GOLD, 3), name="hasp")
    m.add((7.6, 4.4, Z1 + 0.3), (8.4, 6.4, Z1 + 0.7), metal(GOLD, 2), name="shackle")

    def lock(t):
        if t.d in ("east", "west"):
            if abs(t.u - 0.5) < 0.18 and 0.3 < t.v < 0.7:
                return "ink.0"
            return "vio.3" if t.r < 1 else "vio.2"
        return "vio.3"
    m.add((7.0, 2.2, Z1 + 0.2), (9.0, 4.4, Z1 + 1.0), lock, name="padlock")
    m.hold = TOME_HOLD
    return m, "Band tome (belfry): black boards in raised gold frames, gold bell-tower device, violet padlock"


@reg("tome_resonant", "tome", "b")
def tome_resonant():
    """Resonant codex: cream boards in gold frames, a cyan crystal floating just off each cover inside a raised
    gold ring (posts at the ring, a gap round the crystal), gold corners and a gold clasp; a small crystal shard
    floats below the lower fore corner."""
    m = HModel("tome_resonant")
    book(m, board_mat("parch.4", "parch.5", "parch.2", line="gold.3"), metal(CREAM, 2), bands=(1.5, 5.5, 9.5), spine_ramp=GOLD)
    corners(m, metal(GOLD, 3), size=1.5)
    s = len(m.boxes)
    octagon_ring(m, 6.8, 8.0, 2.9, 0.5, metal(GOLD, 3, rim=False), x=10.5, xt=0.45, name="ring", n=10, phase=0)
    diamond(m, 6.8, 8.0, 1.6, 0.4, crystal, x=10.95, name="crystal", emission=12)
    both_boards(m, s)
    m.add((5.55, 6.0, Z1 - 0.6), (10.45, 7.2, Z1 + 0.3), metal(GOLD, 3), name="clasp")
    diamond(m, -1.6, Z1 - 0.4, 0.8, 0.9, crystal, x=8.0, name="float_shard", emission=12)
    m.hold = TOME_HOLD
    return m, "Band tome (resonant): cream boards in gold frames, crystal floating in a gold ring on each cover"
