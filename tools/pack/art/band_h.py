"""Band weapons, second drawing of the staffs and chain sickles.

band_a..c gave the staffs small heads on a long pole, and the eight chain sickles one hook in eight colours. Here every
region has its own head and its own cutting edge; the frames (grip, hold, length) stay those of band_b and band_c.
Sickle: haft along +Y, blade out to +Z, the weight on its chain at the lower -Z side.
"""
from __future__ import annotations

import math

from band_reg import *  # noqa: F401,F403
from band_reg import reg
from band_b import STAFF_HOLD
from band_c import CS_HOLD, CHAIN
from band_e import turned, tube, drum, small_bell, LAC, BONE, SILK_RED


# ============================================================================ shared parts
def arc(m, pts, width, paint, xt, name="arc", emission=0, step=1.2, side="steel.2", over=0.35, smooth=True, skip=lambda u: False):
    """Ribbon along ``pts``. ``width(u)``; ``paint(u, a, s)``: u 0..1 along it, a -1 outer rim .. 1 inner rim, s units along."""
    P = catmull(pts, step=step) if smooth else pts
    n = len(P) - 1
    turn = sum((b[0] - a[0]) * (c[1] - b[1]) - (b[1] - a[1]) * (c[0] - b[0]) for a, b, c in zip(P, P[1:], P[2:]))
    sg = 1 if turn > 0 else -1
    for i, (p, q) in enumerate(zip(P, P[1:])):
        u0 = (i + 0.5) / n
        if skip(u0):
            continue
        w = width(u0)
        L = math.dist(p, q) or 1e-6
        dz, dy = (q[0] - p[0]) / L, (q[1] - p[1]) / L

        def mat(t, p=p, dz=dz, dy=dy, w=w, i=i, L=L):
            if t.d not in ("east", "west"):
                return side
            _, y, z = world(t)
            along = (z - p[0]) * dz + (y - p[1]) * dy
            a = sg * (dz * (y - p[1]) - dy * (z - p[0])) / (w / 2)
            return paint((i + min(1, max(0, along / L))) / n, a, i * step + along)
        seg(m, p, q, w, mat, xt=xt(u0) if callable(xt) else xt, over=over, name=f"{name}{i}", emission=emission)
    return P


def ringed(m, cy, cz, r, w, paint, xt, n=16, a0=0.0, a1=360.0, **kw):
    pts = [(cz + r * math.sin(math.radians(a0 + (a1 - a0) * i / n)), cy + r * math.cos(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + 1)]
    return arc(m, pts, lambda u: w, paint, xt, smooth=False, over=0.2, **kw)


def rim(ramp, i=2):
    """Metal ribbon: lit outer rim, dark inner rim."""
    return lambda u, a, s: clamp(ramp, i + 1 if a < -0.35 else i - 1 if a > 0.35 else i)


def pole(m, mat, grip, collar, top=16.0, r=0.8, bands=(-9.0, 10.5)):
    drum(m, -14.0, 1.0, r, mat, "rod_low")
    drum(m, 1.0, top, r - 0.04, mat, "rod_top")
    drum(m, -2.5, 4.5, r + 0.28, grip, "grip")
    for y in (-2.9, 4.5):
        drum(m, y, y + 0.5, r + 0.5, collar, f"collar{y:g}")
    for y in bands:
        drum(m, y, y + 0.8, r + 0.3, collar, f"band{y:g}")
    drum(m, -15.6, -13.8, r + 0.35, collar, "foot")


# ============================================================================ staffs
@reg("staff_fields", "staff", "b")
def staff_fields():
    m = HModel("staff_fields")
    bark = tube(["wood.0", "wood.1", "wood.2", "wood.3"], 2)
    pole(m, grain(["wood.0", "wood.1", "wood.2", "wood.3"], 2, seed=3), wrap(TWINE, 2, pitch=0.9, lean=0.8), wrap(TWINE, 1, pitch=0.6, lean=0.3), top=17)
    arc(m, [(8, 15), (9.8, 18), (13.2, 20.5), (14, 24.6), (11.4, 28.2), (7.8, 28.6), (6.2, 26.6)], lambda u: 2.1 - 1.3 * u, lambda u, a, s: "wood.3" if a < -0.3 else "wood.1" if a > 0.3 else "wood.2", lambda u: 2 - 1.1 * u, name="crook", side="wood.2")
    seg(m, (8, 14.5), (5.2, 18.6), 1.5, bark, name="fork0")
    seg(m, (5.2, 18.6), (3.0, 20.2), 1.2, bark, name="fork1")
    seg(m, (5.2, 18.6), (5.4, 22.0), 1.0, bark, name="fork2")
    seg(m, (6.6, 26.6), (8.6, 24.8), 0.45, flat("xp.1"), xt=0.45, name="vine")
    for z, y, r, k in ((14.5, 26.6, 20, 1.0), (14.8, 21.4, 70, 0.9), (2.3, 20.8, -30, 1.0), (5.3, 22.6, 15, 0.9), (11.9, 29.3, 35, 0.8), (3.7, 18.9, -65, 0.7)):
        turned(m, y, z, 1.8 * k, 2.4 * k, 0.5, lambda t: "xp.2" if t.c < t.w / 2 else "xp.1", rot=0 if abs(r) < 25 else math.copysign(35, r), name=f"leaf{z}")
    turned(m, 23.3, 9.6, 3.6, 3.6, 2.2, gem(AMBER, "holy.2"), name="seed", emission=9)
    turned(m, 23.3, 9.6, 2.9, 2.9, 2.6, gem(AMBER, "holy.2"), rot=0, name="seed_in", emission=9)
    m.hold = STAFF_HOLD
    return m, "Staff (fields): living crook in leaf, an amber seed hanging in its curl"


@reg("staff_rustwood", "staff", "b")
def staff_rustwood():
    m = HModel("staff_rustwood")
    iron = metal(["ink.2", "ink.4", "ink.5", "steel.1", "steel.2"], 2)
    pole(m, iron, wrap(DARKLEATHER, 2, pitch=1.0, lean=0.6), metal(RUST, 2), top=18)
    cy, cz = 23.4, 8.0
    ringed(m, cy, cz, 5.2, 1.5, lambda u, a, s: "rust.3" if a < -0.3 else "rust.1" if a > 0.4 else "rust.2", 1.7, n=16, name="wheel", side="rust.1")
    for i in range(12):
        a = math.radians(i * 30)
        seg(m, (cz + 5.6 * math.sin(a), cy + 5.6 * math.cos(a)), (cz + 7.1 * math.sin(a), cy + 7.1 * math.cos(a)), 1.5, lambda t: "rust.3" if t.r < 2 else "rust.2", xt=1.5, over=0, name=f"tooth{i}")
    for i in range(3):
        a = math.radians(i * 60 + 30)
        seg(m, (cz - 4.8 * math.sin(a), cy - 4.8 * math.cos(a)), (cz + 4.8 * math.sin(a), cy + 4.8 * math.cos(a)), 0.8, metal(BRONZE, 2), xt=0.9 + 0.05 * i, over=0, name=f"spoke{i}")
    turned(m, cy, cz, 3.6, 3.6, 2.4, metal(BRONZE, 3), name="lamp")
    turned(m, cy, cz, 2.2, 2.2, 2.8, flat("fire.2"), name="lamp_fire", emission=12)
    gear(m, 16.6, 11.6, 2.1, metal(BRONZE, 2), xt=1.3, teeth=8, name="pinion")
    turned(m, 16.6, 11.6, 1.2, 1.2, 1.8, flat("ink.4"), name="axle")
    seg(m, (8, 14.2), (11.4, 16.4), 0.9, iron, xt=0.9, name="arm")
    for y0, y1 in ((9.0, 15.0),):
        m.add((7.6, y0, 6.0), (8.4, y1, 6.8), metal(BRONZE, 2), name="pipe")
        m.add((7.5, y1 - 0.4, 5.8), (8.5, y1 + 0.6, 7.4), metal(BRONZE, 3), name="valve")
    m.hold = STAFF_HOLD
    return m, "Staff (rustwood): a mill wheel with a lamp burning in its hub, driven by a bronze pinion"


@reg("staff_dunes", "staff", "b")
def staff_dunes():
    m = HModel("staff_dunes")
    pole(m, metal(GOLD, 2), wrap(SAND, 2, pitch=0.9, lean=0.6), metal(GOLD, 3), top=18)
    cy, cz = 23.6, 8.0
    for i in range(16):
        a = math.radians(i * 22.5)
        R = 7.9 if i % 2 == 0 else 6.2
        if i == 8:
            continue
        seg(m, (cz + 4.2 * math.sin(a), cy + 4.2 * math.cos(a)), (cz + R * math.sin(a), cy + R * math.cos(a)), 1.4 if i % 2 == 0 else 0.9,
            metal(GOLD, 3 if i % 2 == 0 else 2), xt=0.9 if i % 2 == 0 else 0.6, over=0, name=f"ray{i}")
    ringed(m, cy, cz, 4.4, 1.3, rim(GOLD, 3), 2.0, n=16, name="disc", side="gold.3")
    lens = lambda t: "holy.2" if t.c + t.r in (2, 3) else ("cyan.5" if t.c + t.r < t.w * 0.8 else "cyan.4" if t.c + t.r < t.w * 1.4 else "cyan.3")
    turned(m, cy, cz, 5.6, 5.6, 1.0, lens, rot=0, name="lens", emission=8)
    turned(m, cy, cz, 5.6, 5.6, 0.9, lens, name="lens_b", emission=8)
    turned(m, cy, cz, 1.8, 1.8, 1.6, gem(AMBER, "holy.2"), name="pupil", emission=10)
    arc(m, [(3.4, 19.4), (4.6, 16.6), (8, 15.4), (11.4, 16.6), (12.6, 19.4)], lambda u: 1.3, rim(GOLD, 3), 1.5, name="cradle", side="gold.3")
    for sg in (-1, 1):
        seg(m, (8 + sg * 4.4, 18.6), (8 + sg * 4.6, 13.4), 0.8, lambda t: ("legendary.1" if t.c else "hp.2") if t.r > 3 else "gold.4", xt=0.5, name=f"tassel{sg}")
    m.hold = STAFF_HOLD
    return m, "Staff (dunes): a rayed sun disc round a lens of sea glass, silk tassels"


@reg("staff_tundra", "staff", "b")
def staff_tundra():
    m = HModel("staff_tundra")
    pole(m, metal(FROSTSTEEL, 2), wrap(BLUE, 2, pitch=0.9, lean=0.6), metal(FROSTSTEEL, 3), top=17)
    bone = tube(BONE, 2)
    for sg in (-1, 1):
        arc(m, [(8 + sg * .3, 15.6), (8 + sg * 3.4, 17.6), (8 + sg * 6.0, 20.4), (8 + sg * 6.6, 24.6), (8 + sg * 5.0, 28.6)], lambda u: 1.7 - 0.9 * u,
            lambda u, a, s: "parch.5" if a < -0.2 else "parch.3" if a > 0.45 else "parch.4", lambda u: 1.6 - .8 * u, name=f"antler{sg}", side="parch.4")
        for a, b, c, d in ((3.6, 17.8, 3.0, 21.0), (6.1, 20.6, 7.9, 23.4), (6.6, 24.4, 4.4, 26.0), (6.1, 26.4, 7.6, 29.4)):
            seg(m, (8 + sg * a, b), (8 + sg * c, d), 0.9, bone, xt=0.9, name=f"tine{sg}{a}")
        seg(m, (8 + sg * 5.2, 19.4), (8 + sg * 5.2, 16.6), 0.7, ice, xt=0.7, name=f"icicle{sg}", emission=4)

    def shard(t):
        k = t.c / t.w
        return "holy.2" if t.r < 2 or k < 0.2 else "frost.2" if k < 0.5 else "frost.1" if k < 0.8 else "frost.0"
    m.add((7.0, 19.4, 6.6), (9.0, 28.4, 9.4), shard, name="ice", emission=8)
    turned(m, 28.4, 8, 1.98, 1.98, 1.8, shard, name="ice_top", emission=8)
    turned(m, 19.4, 8, 1.98, 1.98, 1.8, shard, name="ice_foot", emission=8)
    for sg, h in ((-1, 24.8), (1, 23.0)):
        m.add((7.4, 20.4, 8 + sg * 1.9 - .6), (8.6, h, 8 + sg * 1.9 + .6), shard, name=f"side{sg}", emission=6)
    drum(m, 15.8, 17.4, 1.7, metal(FROSTSTEEL, 3), "crown")
    m.hold = STAFF_HOLD
    return m, "Staff (tundra): a snow stag's antlers round a standing shard of old ice"


@reg("staff_mire", "staff", "b")
def staff_mire():
    m = HModel("staff_mire")

    def rod(t):
        if t.y > 6 and t.side and abs((t.x if t.d in ("north", "south") else t.z) - 8 - 0.4 * math.sin(t.y * 1.1)) < 0.27:
            return "fire.1"
        return clamp(SOOT, 3 if (int(t.y * 2) * 3 + t.c) % 7 else 2)
    pole(m, rod, wrap(["ink.1", "ink.3", "ash.2", "ash.3"], 1, pitch=1.1, lean=0.9), metal(SOOT, 3), top=17, bands=(-9.0,))
    claw = lambda u, a, s: ("fire.1" if a > 0.3 and u > 0.25 else "ash.3" if a < -0.3 else "ash.1")
    for sg, pts in ((1, [(8.2, 15), (11.8, 17), (14.6, 20.6), (14.0, 25.4), (11.2, 29.4)]), (-1, [(7.8, 15), (4.4, 16.6), (1.8, 19.8), (2.2, 24.0), (4.6, 27.0)])):
        arc(m, pts, lambda u: 2.0 - 1.3 * u, claw, lambda u: 2.0 - 1.2 * u, name=f"claw{sg}", side="ash.2")
    for a, b in (((13.9, 19.0), (16.4, 19.8)), ((14.4, 24.2), (16.6, 26.2)), ((2.2, 19.4), (-0.4, 21.0)), ((8.4, 15.6), (9.6, 19.0))):
        seg(m, a, b, 0.8, metal(SOOT, 3), xt=0.8, name=f"thorn{a[0]}")
    turned(m, 21.8, 8.2, 5.0, 5.0, 3.0, lambda t: "ash.1" if (t.r * 3 + t.c * 5) % 7 == 0 else "fire.0" if (t.r + t.c) % 3 == 0 else "fire.1", name="coal", emission=10)
    turned(m, 21.8, 8.2, 3.0, 3.0, 3.4, flat("fire.2"), rot=0, name="coal_heart", emission=13)
    for z, y, h, c in ((8.2, 26.4, 3.0, "fire.1"), (7.0, 25.4, 2.0, "fire.0"), (9.4, 25.6, 2.4, "fire.2"), (8.3, 29.0, 1.4, "fire.0")):
        turned(m, y, z, 1.0, h, 0.8, flat(c), rot=0, name=f"flame{z}{y}", emission=13)
    m.hold = STAFF_HOLD
    return m, "Staff (mire): a charred claw closing on a burning coal"


@reg("staff_deep", "staff", "b")
def staff_deep():
    m = HModel("staff_deep")
    pole(m, metal(VSTEEL, 2), wrap(VLEATHER, 1, pitch=0.9, lean=0.7), metal(VSTEEL, 3), top=17)
    skin = lambda u, a, s: ("vio.5" if a > 0.45 and int(s / 1.1) % 2 == 0 else "vio.4" if a < -0.45 else "vio.2" if a > 0.2 else "vio.3")
    arc(m, [(8, 13), (10.2, 16), (14.2, 19.0), (15.0, 24.4), (11.6, 29.0), (6.2, 29.4), (2.6, 26.0), (3.0, 22.4)], lambda u: 2.7 - 1.7 * u, skin,
        lambda u: 2.4 - 1.5 * u, name="arm", side="vio.2")
    arc(m, [(8, 13.6), (5.4, 16.4), (2.2, 17.2), (1.0, 19.6), (2.4, 20.8)], lambda u: 1.7 - 1.0 * u, skin, lambda u: 1.6 - .8 * u, name="arm_b", side="vio.2")
    turned(m, 22.8, 8.8, 5.2, 5.2, 2.6, lambda t: "vio.2" if t.r in (0, t.h - 1) or t.c in (0, t.w - 1) else "vio.5" if t.r + t.c < 9 else "vio.4", name="eye", emission=10)
    turned(m, 22.8, 8.8, 4.4, 4.4, 2.9, lambda t: "vio.5" if t.r + t.c < 8 else "vio.4", rot=0, name="eye_in", emission=11)
    m.add((6.4, 21.0, 8.4), (9.6, 24.6, 9.2), flat("ink.0"), name="pupil")
    m.add((6.38, 23.6, 9.2), (9.62, 24.2, 9.8), flat("holy.2"), name="glint", emission=12)
    m.hold = STAFF_HOLD
    return m, "Staff (deep): a great arm out of the dark curled round an open eye"


@reg("staff_belfry", "staff", "b")
def staff_belfry():
    m = HModel("staff_belfry")
    pole(m, overlay(metal(LAC, 2), when(lambda t: t.side and int(t.y * 2) % 9 == 0, flat("gold.2"))), wrap(DARKLEATHER, 2, pitch=1.0, lean=0.5), metal(GOLD, 3), top=17)
    cy, cz = 23.2, 8.0
    glass = [("hp.2", "hp.1"), ("legendary.2", "legendary.1"), ("cyan.4", "cyan.3"), ("vio.4", "vio.3"), ("hp.2", "hp.1"), ("legendary.2", "legendary.1"), ("cyan.4", "cyan.3"), ("vio.4", "vio.3")]
    for i in range(8):
        a = math.radians(i * 45 + 22.5)
        c1, c2 = glass[i]
        turned(m, cy + 3.3 * math.cos(a), cz + 3.3 * math.sin(a), 2.5, 2.5, 0.8, lambda t, c1=c1, c2=c2: c1 if t.r + t.c < t.w else c2, rot=0 if i % 2 else 45, name=f"pane{i}", emission=8)
        b = math.radians(i * 45)
        seg(m, (cz + 1.4 * math.sin(b), cy + 1.4 * math.cos(b)), (cz + 5.4 * math.sin(b), cy + 5.4 * math.cos(b)), 0.6, metal(GOLD, 3), xt=1.3 + 0.03 * i, over=0, name=f"lead{i}")
    ringed(m, cy, cz, 5.7, 1.5, rim(GOLD, 3), 1.9, n=16, name="rose", side="gold.3")
    turned(m, cy, cz, 2.2, 2.2, 2.2, gem(RUBY, "hp.3"), name="heart", emission=8)
    for i in range(4):
        a = math.radians(i * 90)
        if i != 2:
            turned(m, cy + 7.0 * math.cos(a), cz + 7.0 * math.sin(a), 1.7, 1.7, 1.5, metal(GOLD, 4), name=f"stud{i}")
    for sg in (-1, 1):
        small_bell(m, 15.2, 8 + sg * 4.2, 8.0, 1.4, metal(GOLD, 3), flat("hp.2"), f"bell{sg}")
        seg(m, (8 + sg * 4.2, 16.2), (8 + sg * 4.0, 18.8), 0.4, flat("gold.3"), xt=0.4, name=f"cord{sg}")
    drum(m, 15.4, 17.4, 1.6, metal(GOLD, 4), "crown")
    m.hold = STAFF_HOLD
    return m, "Staff (belfry): a rose window of coloured glass in a gold ring, two small bells"


@reg("staff_resonant", "staff", "b")
def staff_resonant():
    m = HModel("staff_resonant")
    pole(m, metal(WGOLD, 2), wrap(CREAM, 1, pitch=0.9, lean=0.6), metal(WGOLD, 3), top=16)
    cy, cz = 23.4, 8.0
    gold = rim(WGOLD, 3)
    ringed(m, cy, cz, 6.9, 1.2, gold, 1.5, n=10, a0=25, a1=165, name="halo_r", side="gold.4", emission=2)
    ringed(m, cy, cz, 6.9, 1.2, gold, 1.5, n=10, a0=195, a1=335, name="halo_l", side="gold.4", emission=2)
    for a in (25, 165, 195, 335):
        r = math.radians(a)
        turned(m, cy + 6.9 * math.cos(r), cz + 6.9 * math.sin(r), 1.7, 1.7, 1.9, crystal, name=f"node{a}", emission=9)

    def prism(t):
        k = t.c / t.w
        return "holy.2" if t.r < 2 or (t.r + t.c) % 9 == 0 else "cyan.5" if k < 0.5 else "cyan.4" if k < 0.8 else "cyan.3"
    m.add((6.7, 20.2, 6.5), (9.3, 26.8, 9.5), prism, name="core", emission=11)
    turned(m, 26.8, 8, 2.12, 2.12, 2.4, prism, name="core_top", emission=11)
    turned(m, 20.2, 8, 2.12, 2.12, 2.4, prism, name="core_foot", emission=11)
    for a, d, k in ((60, 4.2, 1.5), (120, 4.2, 1.1), (240, 4.2, 1.5), (300, 4.2, 1.1), (0, 7.1, 1.4)):
        r = math.radians(a)
        turned(m, cy + d * math.cos(r), cz + d * math.sin(r), k * .8, k * 1.5, 0.9, crystal, rot=0, name=f"mote{a}", emission=10)
    for sg in (-1, 1):
        seg(m, (8 + sg * .4, 15.0), (8 + sg * 3.2, 17.2), 1.1, metal(WGOLD, 3), xt=1.2, name=f"stem{sg}")
    m.hold = STAFF_HOLD
    return m, "Staff (resonant): a broken halo with a crystal hanging free inside it"


# ============================================================================ chain sickles
def haft(m, mat, collar, top=9.5):
    drum(m, -5.0, 2.2, 0.95, mat, "haft_low")
    drum(m, 2.2, top, 0.9, mat, "haft")
    drum(m, -6.0, -5.0, 1.3, collar, "butt")
    drum(m, top - 0.6, top + 1.6, 1.35, collar, "socket")
    drum(m, 3.4, 4.0, 1.15, collar, "band")


def links(m, face, edge):
    chain(m, catmull(CHAIN, step=1.25), mat_face=face, mat_edge=edge, t=1.0, name="link")


def honed(back, body, dark, edge, hot):
    """Sickle paint: rim along the back, a dark hollow, a bright honed inner edge."""
    return lambda u, a, s: back if a < -0.55 else hot if a > 0.7 else edge if a > 0.35 else dark if a > 0.05 else body


W = (1.0, -12.2)      # the weight at the end of the chain (z, y)


@reg("chain_sickle_fields", "chain_sickle", "c")
def chain_sickle_fields():
    m = HModel("chain_sickle_fields")
    haft(m, grain(ASHWOOD, 2, seed=6), metal(IRON, 3))
    arc(m, [(7.6, 10.4), (10.6, 12.8), (14.6, 13.0), (17.8, 10.4), (18.8, 6.4), (18.0, 3.2)], lambda u: 3.8 * (1 - u) ** 0.6 + 0.6,
        honed("steel.1", "steel.2", "steel.1", "steel.3", "physical.2"), lambda u: 1.1 - 0.5 * u, name="blade", step=1.0)
    for z, y in ((9.4, 12.0), (11.4, 13.0)):
        turned(m, y, z, 0.9, 0.9, 1.6, flat("gold.4"), name=f"rivet{z}")
    seg(m, (7.4, 7.6), (5.4, 5.0), 1.2, lambda t: "hp.2" if t.c else "hp.1", xt=0.4, name="rag")
    turned(m, 7.9, 8, 2.4, 1.2, 2.5, flat("hp.1"), rot=0, name="rag_knot")
    P = catmull(CHAIN, step=1.0)
    for i, (a, b) in enumerate(zip(P, P[1:])):
        seg(m, a, b, 0.8, wrap(TWINE, 1 + i % 2, pitch=0.5, lean=1.0), xt=0.8, over=0.2, name=f"rope{i}")
    turned(m, W[1], W[0], 2.6, 2.6, 2.4, metal(["ink.4", "ash.2", "ash.3", "ash.4"], 2), rot=0, name="stone")
    turned(m, W[1], W[0], 2.6, 2.6, 2.0, metal(["ink.4", "ash.2", "ash.3", "ash.4"], 2), name="stone_b")
    m.add((6.7, W[1] - .3, W[0] - 1.6), (9.3, W[1] + .3, W[0] + 1.6), flat("parch.3"), name="net_h")
    m.add((6.7, W[1] - 1.6, W[0] - .3), (9.3, W[1] + 1.6, W[0] + .3), flat("parch.2"), name="net_v")
    m.hold = CS_HOLD
    return m, "Chain sickle (fields): broad reaper's blade, red rag, river stone in a rope net"


@reg("chain_sickle_rustwood", "chain_sickle", "c")
def chain_sickle_rustwood():
    m = HModel("chain_sickle_rustwood")
    haft(m, metal(["ink.2", "ink.4", "ink.5", "steel.1", "steel.2"], 2), metal(RUST, 2))
    cz, cy, R = 13.4, 9.0, 5.2                                             # half a mill saw, teeth outward
    P = ringed(m, cy, cz, R, 3.0, lambda u, a, s: "steel.3" if a < -0.6 else "rust.2" if (int(s * 0.7) * 5) % 4 == 0 else "steel.1" if a > 0.5 else "steel.2", 0.9, n=14, a0=-80, a1=160, name="saw", side="steel.2")
    for i in range(0, 14):
        a = math.radians(-74 + i * 17.5)
        b = a + 0.2
        seg(m, (cz + (R + 1.2) * math.sin(a), cy + (R + 1.2) * math.cos(a)), (cz + (R + 3.0) * math.sin(b), cy + (R + 3.0) * math.cos(b)), 1.1,
            lambda t: "physical.2" if t.r < 2 else "steel.3", xt=0.6, over=0.1, name=f"tooth{i}")
    gear(m, cy + 1.6, 8.0, 2.1, metal(RUST, 2), xt=2.4, teeth=8, name="hub")
    turned(m, cy + 1.6, 8, 1.4, 1.4, 3.0, metal(BRONZE, 3), name="bolt")
    links(m, ("rust.1", "rust.2"), metal(RUST, 1))
    gear(m, W[1], W[0], 2.1, metal(RUST, 3), xt=1.6, teeth=8, name="weight")
    turned(m, W[1], W[0], 1.2, 1.2, 2.0, metal(BRONZE, 3), name="weight_bolt")
    m.hold = CS_HOLD
    return m, "Chain sickle (rustwood): half a mill saw on a cog, a cog for a weight"


@reg("chain_sickle_dunes", "chain_sickle", "c")
def chain_sickle_dunes():
    m = HModel("chain_sickle_dunes")
    haft(m, wrap(SAND, 2, pitch=0.9, lean=0.6), metal(GOLD, 3))
    cz, cy = 13.6, 11.0                                                   # a crescent moon, both horns forward
    pts = [(cz + 5.4 * math.sin(math.radians(a)), cy + 5.4 * math.cos(math.radians(a))) for a in range(40, -221, -20)]
    pts = pts[::-1]

    def paint(u, a, s):
        if a > 0.55:
            return "holy.2"
        if abs(a) < 0.32 and 0.16 < u < 0.84:
            return "cyan.5" if int(s) % 4 == 0 else "cyan.4"
        return "gold.5" if a < -0.6 else "gold.4" if a < 0.2 else "gold.3"
    arc(m, pts, lambda u: 0.7 + 3.4 * math.sin(u * math.pi) ** 0.8, paint, lambda u: 0.6 + 0.8 * math.sin(u * math.pi), name="moon", side="gold.4", smooth=False, over=0.4, emission=2)
    turned(m, 11.0, 14.6, 1.8, 1.8, 0.8, gem(AMBER, "holy.2"), name="star", emission=10)
    turned(m, 11.0, 14.6, 1.6, 1.6, 0.9, gem(AMBER, "holy.2"), rot=0, name="star_b", emission=10)
    seg(m, (11.4, 11.0), (14.0, 11.0), 0.3, flat("gold.4"), xt=0.3, name="star_wire")
    links(m, ("gold.4", "gold.3"), metal(GOLD, 2))
    for i in range(8):
        a = math.radians(i * 45)
        seg(m, (W[0] + 1.0 * math.sin(a), W[1] + 1.0 * math.cos(a)), (W[0] + 2.5 * math.sin(a), W[1] + 2.5 * math.cos(a)), 0.8, metal(GOLD, 3 - i % 2), xt=0.8, over=0, name=f"ray{i}")
    turned(m, W[1], W[0], 2.2, 2.2, 1.6, metal(GOLD, 4), rot=0, name="sun")
    turned(m, W[1], W[0], 1.2, 1.2, 2.0, crystal, name="sun_glass", emission=7)
    m.hold = CS_HOLD
    return m, "Chain sickle (dunes): a gold crescent moon inlaid with sea glass, a star in its horns, a sun for a weight"


@reg("chain_sickle_tundra", "chain_sickle", "c")
def chain_sickle_tundra():
    m = HModel("chain_sickle_tundra")
    haft(m, wrap(BLUE, 2, pitch=0.9, lean=0.6), metal(FROSTSTEEL, 2))
    arc(m, [(7.8, 10.6), (11.0, 13.0), (15.0, 12.6), (18.0, 9.4), (18.8, 4.6)], lambda u: 3.2 * (1 - u) ** 0.7 + 0.5,
        lambda u, a, s: "holy.2" if a > 0.6 else ("frost.2" if (int(s * 1.3 + a) % 3) else "holy.2") if a > 0 else "frost.1" if a > -0.5 else "mp.2", lambda u: 1.3 - .7 * u, name="fang", side="frost.2", emission=4)
    arc(m, [(8.6, 9.0), (11.4, 9.6), (13.6, 7.8), (14.2, 4.6)], lambda u: 1.9 * (1 - u) + 0.5,
        lambda u, a, s: "parch.5" if a < -0.1 else "parch.4" if a < 0.5 else "parch.3", lambda u: 1.4 - .8 * u, name="tusk", side="parch.4")
    for z, y, a, b in ((10.4, 14.0, 9.6, 16.6), (13.6, 14.4, 14.0, 17.0), (16.8, 12.6, 18.6, 14.6)):
        seg(m, (z, y), (a, b), 1.0, ice, xt=0.8, name=f"spike{z}", emission=4)
    turned(m, 10.6, 8, 2.6, 2.6, 3.0, ice, name="heart", emission=6)
    links(m, ("frost.2", "steel.3"), metal(FROSTSTEEL, 2))
    turned(m, W[1], W[0], 2.6, 2.6, 2.2, ice, name="lump", emission=5)
    turned(m, W[1], W[0], 2.4, 2.4, 2.6, ice, rot=0, name="lump_b", emission=5)
    m.hold = CS_HOLD
    return m, "Chain sickle (tundra): a fang of ice over a mammoth tusk, a lump of blue ice for a weight"


@reg("chain_sickle_mire", "chain_sickle", "c")
def chain_sickle_mire():
    m = HModel("chain_sickle_mire")
    haft(m, wrap(["ink.1", "ink.3", "ash.2", "ash.3"], 1, pitch=1.1, lean=0.9), metal(SOOT, 3))

    def burnt(u, a, s):
        if abs(a - 0.45 * math.sin(s * 0.9)) < 0.2:
            return "fire.2"
        if abs(a - 0.45 * math.sin(s * 0.9)) < 0.42:
            return "fire.0"
        return "ash.4" if a > 0.7 else "ash.3" if a < -0.6 else "ash.2" if a < 0 else "ash.1"
    P = arc(m, [(6.4, 10.4), (9.6, 13.2), (14.0, 13.6), (17.4, 11.0), (18.4, 7.4)], lambda u: 3.8 - 1.0 * u, burnt, lambda u: 1.2 - 0.3 * u, name="blade", side="ash.2", emission=3)
    e = P[-1]
    for k, (dz, dy) in enumerate(((-1.1, -1.9), (0.2, -1.2), (1.1, -2.4))):                # snapped end, still hot
        seg(m, (e[0] + dz * .6, e[1]), (e[0] + dz, e[1] + dy), 0.9, flat("fire.1" if k % 2 else "fire.2"), xt=0.7, name=f"snap{k}", emission=11)
    for z, y, a, b in ((8.0, 13.2, 6.6, 16.0), (11.4, 15.0, 11.4, 17.6), (15.2, 14.6, 16.8, 17.0)):
        seg(m, (z, y), (a, b), 1.0, metal(SOOT, 3), xt=0.9, name=f"thorn{z}")
    links(m, ("ash.2", "ash.3"), metal(SOOT, 2))
    for y in (-14.0, -10.8):
        turned(m, y, W[0], 3.2, 0.7, 2.6, metal(SOOT, 3), rot=0, name=f"cage{y}")
    for z in (-0.3, 2.3):
        for x in (7.0, 9.0):
            m.add((x - .25, -13.8, z - .25), (x + .25, -11.0, z + .25), metal(SOOT, 3), name=f"bar{z}{x}")
    turned(m, -12.4, W[0], 1.7, 2.0, 1.5, flat("fire.2"), rot=0, name="coal", emission=13)
    m.hold = CS_HOLD
    return m, "Chain sickle (mire): burnt blade snapped at the end and still glowing, a caged coal"


@reg("chain_sickle_deep", "chain_sickle", "c")
def chain_sickle_deep():
    m = HModel("chain_sickle_deep")
    haft(m, wrap(VLEATHER, 1, pitch=0.9, lean=0.7), metal(VSTEEL, 3))
    arc(m, [(7.6, 9.6), (9.6, 13.4), (14.0, 15.0), (18.2, 12.6), (19.4, 8.0), (17.2, 4.4), (14.0, 4.6), (13.2, 7.0)], lambda u: 3.4 - 2.7 * u ** 0.8,
        lambda u, a, s: "vio.5" if a > 0.55 and int(s / 1.0) % 2 == 0 else "vio.4" if a < -0.5 or a > 0.6 else "vio.3" if a < 0.1 else "vio.2", lambda u: 1.7 - 1.0 * u, name="arm", side="vio.3", emission=3)
    turned(m, 11.0, 8.2, 3.0, 3.0, 2.8, metal(VSTEEL, 3), name="lid")
    turned(m, 11.0, 8.2, 2.0, 2.0, 3.2, flat("vio.5"), name="eye", emission=11)
    m.add((6.3, 10.0, 7.95), (9.7, 12.0, 8.45), flat("ink.0"), name="pupil")
    links(m, ("vio.3", "vio.2"), metal(VSTEEL, 2))
    turned(m, W[1] + 0.6, W[0], 3.0, 2.0, 2.6, lambda t: "vio.4" if t.r == 0 else "vio.3", rot=0, name="jelly", emission=7)
    turned(m, W[1] + 1.6, W[0], 1.8, 0.8, 1.8, flat("vio.4"), rot=0, name="jelly_top", emission=7)
    for i, z in enumerate((-0.2, 1.0, 2.2)):
        seg(m, (z, W[1] - 0.4), (z + 0.4 * (i - 1), W[1] - 2.8 - (i == 1) * 0.6), 0.5, flat("vio.4" if i % 2 else "vio.5"), xt=0.5, name=f"feeler{i}", emission=5)
    m.hold = CS_HOLD
    return m, "Chain sickle (deep): a hunting arm that curls in on itself, an eye at the root, a jellyfish weight"


@reg("chain_sickle_belfry", "chain_sickle", "c")
def chain_sickle_belfry():
    m = HModel("chain_sickle_belfry")
    haft(m, overlay(metal(LAC, 2), when(lambda t: t.side and int(t.y * 2) % 6 == 0, flat("gold.3"))), metal(GOLD, 3))

    def paint(u, a, s):
        if a < -0.62:
            return "gold.5"
        if a > 0.45:
            return "physical.2" if a > 0.72 else "steel.3"
        if abs(a + 0.1) < 0.4 and u < 0.8:
            k = s % 2.2
            return "gold.4" if abs(a + 0.1) > 0.3 or k < 0.6 else "ink.1"
        return "steel.2"
    arc(m, [(7.0, 10.6), (10.6, 13.8), (15.0, 14.0), (18.6, 10.8), (19.6, 5.6), (18.6, 2.2)], lambda u: 3.7 * (1 - u) ** 0.65 + 0.5, paint, lambda u: 1.2 - 0.6 * u, name="blade", side="gold.3")
    seg(m, (7.6, 11.6), (4.0, 14.2), 1.3, metal(GOLD, 3), xt=1.2, name="beak")
    turned(m, 14.6, 3.6, 1.6, 1.6, 1.5, gem(RUBY, "hp.3"), name="beak_ruby")
    small_bell(m, 6.4, 13.2, 8.0, 1.3, metal(GOLD, 4), flat("hp.2"), "chime")
    seg(m, (13.2, 7.4), (13.2, 11.8), 0.35, flat("gold.3"), xt=0.35, name="chime_cord")
    links(m, ("gold.4", "gold.2"), metal(GOLD, 2))
    for i, (a, b, r) in enumerate(((-10.6, -11.6, 0.9), (-11.6, -13.0, 1.5), (-13.0, -13.8, 2.1))):
        turned(m, (a + b) / 2, W[0], 2 * r, a - b, 2 * r, metal(GOLD, 3 if i < 2 else 4), rot=0, name=f"bell{i}")
    turned(m, -14.2, W[0], 0.9, 0.9, 0.9, flat("hp.2"), rot=0, name="bell_clap")
    m.hold = CS_HOLD
    return m, "Chain sickle (belfry): gold-backed blade pierced with a stave, a hanging chime, a bell for a weight"


@reg("chain_sickle_resonant", "chain_sickle", "c")
def chain_sickle_resonant():
    m = HModel("chain_sickle_resonant")
    haft(m, wrap(CREAM, 1, pitch=0.9, lean=0.6), metal(WGOLD, 3))
    curve = [(8.0, 11.0), (11.0, 14.0), (15.0, 14.4), (18.6, 11.4), (19.6, 6.4), (18.4, 2.6)]
    arc(m, curve, lambda u: 0.45, lambda u, a, s: "holy.2", 0.4, name="thread", side="holy.2", emission=13)
    gaps = (0.24, 0.47, 0.7)
    arc(m, curve, lambda u: 3.6 * (1 - u) ** 0.6 + 0.6 if not any(0 < u - g < 0.12 for g in gaps) else 2.6 * (1 - u) ** 0.6 + 0.5,
        lambda u, a, s: "holy.2" if a > 0.6 or (s + a) % 3.6 < 0.5 else "cyan.5" if a > 0 else "cyan.4" if a > -0.6 else "cyan.3", lambda u: 1.1 - .5 * u, name="shard", side="cyan.5",
        emission=10, step=0.9, over=0.1, skip=lambda u: any(abs(u - g) < 0.035 for g in gaps))
    octagon_ring(m, 11.0, 8.0, 2.7, 0.7, metal(WGOLD, 3), xt=1.4, name="halo", emission=3)
    turned(m, 11.0, 8.0, 2.0, 2.0, 1.9, crystal, name="heart", emission=10)
    links(m, ("gold.5", "gold.4"), metal(WGOLD, 2))
    octagon_ring(m, W[1], W[0], 2.2, 0.6, metal(WGOLD, 3), xt=1.0, name="orbit", emission=3)
    turned(m, W[1], W[0], 1.7, 1.7, 1.5, crystal, name="orbit_core", emission=10)
    m.hold = CS_HOLD
    return m, "Chain sickle (resonant): shards of crystal strung on a thread of light, halo and ringed weight"
