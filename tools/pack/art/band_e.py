"""Band weapons, second drawing of four families: whip, war fan, twin fans, tome (bows: band_f.py).

What changed against band_b / band_c, and why (user feedback: "the design quality of the weapons falls short"):
  whip       a thong carried in two coils under the hand with the cracker hanging free, instead of one thin S curve;
             every region has its own thong (cable, scales, vertebrae, thorn, tentacle, bells, floating shards)
  war fan    a folding fan as one is really held: bare ribs between rivet and leaf, a pleated leaf whose folds stand
             in and out, ribs running out into points, heavy outer sticks. The sticks start at the rivet, the
             very end of the fan, as on the icon: no handle below it (user feedback), the hand holds that end
  twin fans  one such fan per hand (``<id>_main`` / ``<id>_offhand``, shown by item/equip/OffhandShieldDisplay); the
             butterfly of both stays on the ground and in frames
  tome       an open book: swelling page blocks with writing, a leaf turning over, the region's sign floating above
"""
from __future__ import annotations

import math

from band_reg import *  # noqa: F401,F403
from band_reg import reg

LAC = ["ink.0", "ink.1", "ink.3", "ink.5"]
BONE = ["parch.2", "parch.3", "parch.4", "parch.5"]
SILK_RED = ["hp.0", "hp.1", "hp.2", "hp.3"]


def across(t):
    """(offset from the segment's axis in half widths, signed so + is the lit side; distance along the axis; box)."""
    b = t.box
    c = [(b.frm[i] + b.to[i]) / 2 for i in range(3)]
    d = [b.to[i] - b.frm[i] for i in range(3)]
    flat_axis = 0 if (b.rot and b.rot[0] == "x") or (not b.rot and d[0] <= d[2]) else 2
    other = 2 if flat_axis == 0 else 0
    ang = math.radians(b.rot[1]) if b.rot else 0.0
    if d[1] >= d[other]:                                  # long axis = Y
        s, along, half = (t.x, t.y, t.z)[other] - c[other], t.y - c[1], d[other] / 2
        # local +other axis after rotation, its upward part
        up = -math.sin(ang) if other == 2 else math.sin(ang)
        lit = up * 0.8 - math.cos(ang) * 0.6
    else:
        s, along, half = t.y - c[1], (t.x, t.y, t.z)[other] - c[other], d[1] / 2
        lit = math.cos(ang)
    return s / max(half, 1e-6) * (1 if lit >= 0 else -1), along


def tube(ramp, base=1, plait=0.0, dark=None):
    """A round rod: lit along its upper side, dark along its under side, unbroken from segment to segment."""
    def f(t):
        v, a = across(t)
        i = base + (1 if v > 0.34 else -1 if v < -0.34 else 0)
        if t.d == "down":
            i = base - 1
        if plait and ((a + v * 0.5) / plait) % 1.0 < 0.34:
            i -= 1
        return dark if dark and i < 0 else clamp(ramp, i)
    return f


def lay(m, pts, t0, t1, mat_at, xs=None, name="c", over=0.32, xk=1.0, emission=0):
    """Tapering rod along pts (z, y); mat_at(i, n); xs(k) = x of the axis at fraction k."""
    n = len(pts) - 1
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        k = i / max(1, n - 1)
        th = t0 + (t1 - t0) * k
        mat = mat_at(i, n)
        if mat is None:
            continue
        seg(m, a, b, th, mat, x=xs(k) if xs else 8.0, xt=th * xk, over=over, name=f"{name}{i}", emission=emission)


def turned(m, cy, cz, w, h, d, mat, x=8.0, rot=45, name="g", emission=0):
    return m.add((x - d / 2, cy - h / 2, cz - w / 2), (x + d / 2, cy + h / 2, cz + w / 2), mat,
                 rot=("x", rot, (x, cy, cz)) if rot else None, name=name, emission=emission)


def drum(m, y0, y1, r, mat, name="drum"):
    """Eight-sided collar round the stock axis."""
    k = r * 0.4142
    m.add((8 - r, y0, 8 - k), (8 + r, y1, 8 + k), mat, name=name)
    m.add((8 - k, y0, 8 - r), (8 + k, y1, 8 + r), mat, name=name + "b")
    q = r * 0.7071
    m.add((8 - q, y0 + 0.02, 8 - q), (8 + q, y1 - 0.02, 8 + q), mat, name=name + "c")


# ============================================================================ whip
WHIP_HOLD = (8.0, -1.5, 8.0)
_C33, _S33 = math.cos(math.radians(33)), math.sin(math.radians(33))


def fu(f, u):
    """World plane of the third-person hold (forward, up) from the ferrule -> model (z, y): the coils hang plumb."""
    return (8 - f * _S33 + u * _C33, 5 + f * _C33 + u * _S33)


COIL = [(0, 0), (1.7, 0.5), (3.7, -0.4), (5.3, -2.6), (5.6, -5.4), (4.2, -8.0), (1.4, -9.4), (-1.6, -8.8), (-3.4, -6.5),
        (-3.3, -3.6), (-1.3, -1.6), (1.4, -1.2), (3.8, -2.5), (4.6, -4.9), (4.0, -7.2), (2.0, -9.0), (-0.7, -10.2),
        (-2.6, -11.9), (-2.5, -14.0), (-0.8, -15.0), (0.7, -14.2)]


def coil_x(k):
    if _STRIKE is not None:
        return 8.0
    return 8.0 + 1.0 * math.sin(math.pi * min(1.0, k * 2.4)) - 1.5 * max(0.0, k - 0.42)


# ---- the strike: while the whip lashes out, the coiled thong is replaced by these poses, one per tick (docs/ART.md
# "채찍 휘두르기"). World plane (forward, up) from the ferrule; the hand itself turns during the swing, so each pose is
# turned back by the hand's pitch at that tick, separately for first person (the hand tips forward) and third person
# (the arm lifts).
STRIKE = [
    [(0, 0), (-1, 5), (-4, 10), (-9, 13), (-15, 13), (-20, 10), (-23, 5)],                      # thrown back overhead
    [(0, 0), (2, 6), (6, 11), (12, 13), (17, 11), (18, 7), (15, 4), (10, 4)],                   # the loop rolls forward
    [(0, 0), (6, 4), (13, 6.5), (20, 7), (26, 5), (27, 2), (24, 0.6)],
    [(0, 0), (9, 1.4), (18, 1.7), (25, 1.2), (31, 0.2)],                                        # full reach: the crack
    [(0, 0), (8, 0.4), (16, 1.6), (22, -0.6), (28, -3.4)],
    [(0, 0), (6, -1.4), (11, -1.2), (16, -5), (20, -10), (24, -10.5)],                          # falls and is drawn in
    [(0, 0), (3.4, -0.6), (6.6, -4), (7.6, -9), (4.6, -13), (0, -13.6), (-3, -10.6), (-2.6, -7)],
]
FP_TILT = (78, 78, 72, 60, 42, 24, 6)
TP_LIFT = (84, 80, 62, 44, 28, 14, 0)
_STRIKE = None


def strike_points(frame, first):
    t = math.radians(FP_TILT[frame] + 20 if first else TP_LIFT[frame])
    c, s = math.cos(t), math.sin(t)
    pts = []
    for f, u in STRIKE[frame]:
        if first:
            hf, hu = f * c - u * s, f * s + u * c
            pts.append((8 - hf, 5 + hu))
        else:
            pts.append(fu(f * c + u * s, -f * s + u * c))
    k = 1.0
    while any(not -12.5 <= v <= 28.4 for z, y in pts for v in (8 + (z - 8) * k, 5 + (y - 5) * k)):
        k -= 0.02
    return [(8 + (z - 8) * k, 5 + (y - 5) * k) for z, y in pts]


def strikes(fn):
    """Every strike pose of a whip drawn by ``fn``: [(suffix, model)], first person then third person."""
    global _STRIKE
    out = []
    try:
        for first in (True, False):
            for i in range(len(STRIKE)):
                _STRIKE = strike_points(i, first)
                out.append((f"_strike_{'fp' if first else 'tp'}{i}", fn()[0]))
    finally:
        _STRIKE = None
    return out


def resample(ctrl, n):
    """n points evenly spaced along the smooth curve through ``ctrl``."""
    fine = catmull(ctrl, step=0.2)
    acc = [0.0]
    for a, b in zip(fine, fine[1:]):
        acc.append(acc[-1] + math.dist(a, b))
    out, j = [], 0
    for i in range(n):
        d = acc[-1] * i / (n - 1)
        while j < len(fine) - 2 and acc[j + 1] < d:
            j += 1
        k = (d - acc[j]) / max(acc[j + 1] - acc[j], 1e-9)
        out.append(tuple(fine[j][q] + (fine[j + 1][q] - fine[j][q]) * min(1, k) for q in (0, 1)))
    return out


def coil(m, mat_at, t0=1.5, t1=0.6, step=1.75, name="thong", emission=0, xk=1.0, over=0.32):
    pts = catmull([fu(*p) for p in COIL], step=step)
    if _STRIKE is not None:                      # fewer, longer links; ornaments keep counting along the coil's points
        n = len(pts)
        lay(m, resample(_STRIKE, 17), t0, t1, mat_at, xs=coil_x, name=name, emission=emission, xk=xk, over=over)
        return resample(_STRIKE, n)
    lay(m, pts, t0, t1, mat_at, xs=coil_x, name=name, emission=emission, xk=xk, over=over)
    return pts


def where(pts, i, off=0.0):
    """Point i of the thong moved ``off`` to its outer side, its x and its thickness fraction."""
    n = len(pts) - 1
    a, b = pts[max(0, i - 1)], pts[min(n, i + 1)]
    L = math.dist(a, b) or 1
    nz, ny = (b[1] - a[1]) / L, -(b[0] - a[0]) / L
    return (pts[i][0] + nz * off, pts[i][1] + ny * off), coil_x(i / n), (nz, ny)


def handle(m, grip, pommel, collar, accent, r=0.85, y0=-6.0, y1=3.4):
    """Swelling eight-sided stock, wrapped, between a pommel and a collar."""
    drum(m, y0, y0 + 2.2, r + 0.12, grip, "stock_low")
    drum(m, y0 + 2.2, y1 - 2.4, r - 0.08, grip, "stock_mid")
    drum(m, y1 - 2.4, y1, r + 0.1, grip, "stock_top")
    drum(m, y0 - 0.5, y0, r + 0.45, collar, "ring_low")
    drum(m, y1, y1 + 0.6, r + 0.5, collar, "ring_top")
    m.add((7.15, y1 + 0.6, 7.15), (8.85, 5.6, 8.85), accent, name="neck")
    pommel(m, y0 - 0.5)


def ball(mat, r=1.0, tip=None):
    def f(m, y):
        turned(m, y - r, 8, 1.7 * r, 1.7 * r, 1.7 * r, mat, name="pommel")
        if tip:
            turned(m, y - r, 8, 0.8 * r, 0.8 * r, 1.95 * r, tip, name="pommel_eye")
    return f


@reg("whip_fields", "whip", "c")
def whip_fields():
    """Drover's whip: plaited calf leather in two coils, bound at the joints, a frayed twine cracker, hickory stock."""
    m = HModel("whip_fields")
    pts = coil(m, lambda i, n: tube(TAN, 1, plait=0.9) if i < n - 2 else tube(TWINE, 2))
    for i in (5, 13, 20):
        p, x, _ = where(pts, i)
        turned(m, p[1], p[0], 1.7, 1.7, 1.5, tube(TWINE, 2), x=x, name=f"bind{i}")
    (z, y), x, _ = where(pts, len(pts) - 1)
    for k, a in enumerate((-35, 0, 35)):
        q = (z + 1.8 * math.sin(math.radians(a + 60)), y + 1.8 * math.cos(math.radians(a + 60)))
        seg(m, (z, y), q, 0.35, flat("parch.4" if k == 1 else "parch.3"), x=x, xt=0.3, name=f"fray{k}")
    handle(m, wrap(LEATHER, 2, pitch=1.0, lean=0.6), ball(grain(WOOD, 2)), metal(BRONZE, 2), tube(TWINE, 2))
    m.hold = WHIP_HOLD
    return m, "Band whip (fields): coiled plaited calf leather, twine bindings and cracker, wrapped hickory stock"


@reg("whip_rustwood", "whip", "c")
def whip_rustwood():
    """Winch cable: twisted steel wire with rust blooming in the lay, barbed hooks, a cog pommel, a spiked end weight."""
    m = HModel("whip_rustwood")
    CABLE = ["ink.3", "steel.1", "steel.2", "steel.3"]
    pts = coil(m, lambda i, n: tube(RUST if i % 5 == 3 else CABLE, 1, plait=0.7), t1=0.75)
    for i in range(4, len(pts) - 3, 4):
        p, x, nv = where(pts, i, 0.4)
        q = (p[0] + nv[0] * 1.5 + nv[1] * 0.5, p[1] + nv[1] * 1.5 - nv[0] * 0.5)
        seg(m, p, q, 0.5, lambda t: "steel.3" if t.edge_top else "steel.2", x=x, xt=0.35, over=0.05, name=f"barb{i}")
    (z, y), x, _ = where(pts, len(pts) - 1)
    turned(m, y, z, 1.6, 1.6, 1.6, metal(RUST, 2), x=x, name="weight")
    for k, (dz, dy) in enumerate(((1.7, 0), (-1.7, 0), (0, 1.7), (0, -1.7))):
        seg(m, (z, y), (z + dz, y + dy), 0.45, flat("steel.3"), x=x, xt=0.45, over=0, name=f"spike{k}")
    handle(m, wrap(DARKLEATHER, 2, pitch=1.25, lean=0.4),
           lambda mm, y0: gear(mm, y0 - 1.2, 8.0, 1.5, metal(RUST, 2), xt=1.4, teeth=8, name="cog"), metal(RUST, 2), tube(CABLE, 2))
    m.hold = WHIP_HOLD
    return m, "Band whip (rustwood): steel winch cable with rust bloom and barbs, spiked weight, cog pommel"


@reg("whip_dunes", "whip", "c")
def whip_dunes():
    """Sun viper: a scaled body banded gold and sand; the snake's head bites the stock, its rattle is the cracker."""
    m = HModel("whip_dunes")

    def scales(i):
        band = i % 4 == 1

        def f(t):
            v, a = across(t)
            if abs(v) < 0.34:
                return "bronze.2" if band else ("gold.4" if (int(a * 2) + i) % 2 else "gold.3")
            return ("bronze.3" if band else "gold.5") if v > 0 else ("bronze.0" if band else "gold.2")
        return f
    pts = coil(m, lambda i, n: scales(i), t0=1.7, t1=0.7)
    for k in range(4):                                   # rattle
        (z, y), x, _ = where(pts, len(pts) - 1)
        turned(m, y + 0.55 * k, z + 0.5 * k, 1.35 - 0.2 * k, 0.75, 1.2 - 0.18 * k, metal(BONE, 2), x=x, rot=-40, name=f"rattle{k}")
    handle(m, wrap(SAND, 2, pitch=0.8, lean=0.5), ball(crystal, 0.95), metal(GOLD, 3), metal(GOLD, 3))
    # head: jaws round the collar, eyes of sea glass
    m.add((6.7, 3.6, 6.5), (9.3, 5.6, 9.5), lambda t: "gold.5" if t.d == "up" or t.edge_top else ("bronze.2" if (t.r + t.c) % 4 == 3 else "gold.3"),
          rot=("x", -12, (8, 4.6, 8)), name="head")
    for x in (6.55, 9.45):
        m.add((x - 0.2, 4.5, 7.0), (x + 0.2, 5.1, 7.7), flat("cyan.4"), emission=8, name=f"eye{x}")
    for z in (6.9, 9.1):
        m.add((7.6, 2.4, z - 0.2), (8.4, 3.7, z + 0.2), flat("parch.5"), name=f"fang{z}")
    m.hold = WHIP_HOLD
    return m, "Band whip (dunes): sun viper, gold and bronze scales, sea-glass eyes, bone rattle for a cracker"


@reg("whip_tundra", "whip", "c")
def whip_tundra():
    """Spine of a frost wolf: one vertebra per link with a spur on its back, sinew between them, a blade of old ice."""
    m = HModel("whip_tundra")
    pts = coil(m, lambda i, n: tube(BLUE, 1), t0=0.7, t1=0.45, name="sinew")
    n = len(pts) - 1
    for i in range(1, n):
        p, x, nv = where(pts, i)
        s = 1.55 - 0.75 * i / n
        ang = math.degrees(math.atan2(pts[min(n, i + 1)][0] - pts[i - 1][0], pts[min(n, i + 1)][1] - pts[i - 1][1]))
        while ang > 45:
            ang -= 90
        while ang < -45:
            ang += 90
        turned(m, p[1], p[0], s, s, s, lambda t: "parch.5" if t.edge_top or t.d == "up" else ("parch.3" if t.edge_bottom else "parch.4"),
               x=x, rot=round(ang, 2), name=f"bone{i}")
        if i % 2:
            q = (p[0] + nv[0] * (s + 0.5), p[1] + nv[1] * (s + 0.5))
            seg(m, p, q, 0.4 * s, flat("parch.4"), x=x, xt=0.4, over=0, name=f"spur{i}")
    (z, y), x, _ = where(pts, n)
    seg(m, (z, y), (z + 2.6, y + 1.6), 1.0, ice, x=x, xt=0.6, name="shard", emission=5)
    seg(m, (z + 1.9, y + 1.1), (z + 3.6, y + 2.7), 0.5, flat("holy.2"), x=x, xt=0.35, name="shard_tip", emission=5)
    handle(m, wrap(BLUE, 1, pitch=1.0, lean=0.5), ball(ice, 1.0, flat("holy.2")), metal(BONE, 2), tube(BONE, 2))
    for z in (5.9, 10.1):
        seg(m, (8, 3.7), (z, 5.4), 0.7, metal(BONE, 2), x=8, xt=0.7, over=0, name=f"horn{z}")
    m.hold = WHIP_HOLD
    return m, "Band whip (tundra): frost wolf spine, one vertebra per link, ice blade, horned collar"


@reg("whip_mire", "whip", "c")
def whip_mire():
    """Charred briar: bark that never went out - embers glow in the cracks, thorns along the outer curve."""
    m = HModel("whip_mire")

    def bark(i):
        def f(t):
            v, a = across(t)
            if abs(v) < 0.5 and (int(a * 2) + i * 3) % 7 == 0:
                return "fire.2"
            if abs(v) < 0.5 and (int(a * 2) + i * 3) % 7 in (1, 6):
                return "fire.0"
            return "ash.2" if v > 0.34 else ("ash.0" if v < -0.34 else "ash.1")
        return f
    pts = coil(m, lambda i, n: bark(i), t0=1.7, t1=0.65)
    for i in range(2, len(pts) - 2, 2):
        p, x, nv = where(pts, i, 0.35)
        w = 1.2 - 0.5 * i / len(pts)
        q = (p[0] + nv[0] * w - nv[1] * 0.4, p[1] + nv[1] * w + nv[0] * 0.4)
        seg(m, p, q, 0.45, flat("ash.3" if i % 4 else "fire.1"), x=x, xt=0.4, over=0.05, name=f"thorn{i}")
    (z, y), x, _ = where(pts, len(pts) - 1)
    turned(m, y, z, 1.5, 1.5, 1.2, lambda t: "fire.2" if (t.r + t.c) % 2 else "fire.1", x=x, name="ember", emission=12)
    turned(m, y + 0.9, z + 0.9, 0.8, 0.8, 0.7, flat("fire.2"), x=x, name="ember_b", emission=12)
    handle(m, wrap(SOOT, 2, pitch=1.4, lean=0.8), ball(metal(SOOT, 3), 1.0, flat("fire.1")), metal(SOOT, 3), bark(1))
    for z in (6.4, 9.6):
        seg(m, (8, 2.0), (z, 5.0), 0.6, tube(SOOT, 2), x=8, xt=1.6, over=0, name=f"root{z}")
    m.hold = WHIP_HOLD
    return m, "Band whip (mire): charred briar with embers in the bark, thorns, live coal cracker"


@reg("whip_deep", "whip", "c")
def whip_deep():
    """Lantern squid arm: pale suckers down the inside, glowing freckles, a club at the end that curls back."""
    m = HModel("whip_deep")

    def skin(i):
        def f(t):
            v, a = across(t)
            if v < -0.34:
                return "vio.4" if (int(a * 2) % 2) == 0 else "vio.1"
            if v > 0.34:
                return "vio.3"
            return "vio.5" if (int(a * 2) + i) % 6 == 0 else "vio.2"
        return f
    pts = coil(m, lambda i, n: skin(i), t0=1.9, t1=0.65)
    (z, y), x, _ = where(pts, len(pts) - 1)
    seg(m, (z, y), (z + 1.7, y + 1.2), 1.5, skin(0), x=x, xt=1.0, name="club")
    seg(m, (z + 1.6, y + 1.1), (z + 1.6, y + 2.9), 0.8, skin(3), x=x, xt=0.8, name="club_tip")
    for i in (4, 9, 14):
        p, xx, _ = where(pts, i)
        turned(m, p[1], p[0], 0.7, 0.7, 2.2, flat("vio.5"), x=xx, name=f"lamp{i}", emission=11)
    handle(m, wrap(VLEATHER, 1, pitch=0.9, lean=0.7), ball(gem(["vio.1", "vio.2", "vio.3", "vio.4", "vio.5"], "vio.5"), 1.05),
           metal(VSTEEL, 3), skin(2))
    for k, z in enumerate((6.6, 9.4)):
        seg(m, (z, 4.4), (z + (-1.4 if k == 0 else 1.4), 2.0), 0.6, skin(k), x=8, xt=0.6, name=f"finger{k}")
    m.hold = WHIP_HOLD
    return m, "Band whip (deep): lantern squid arm with suckers and glowing freckles, void gem pommel"


def small_bell(m, y, z, x, s, mat, clapper, name):
    m.add((x - 0.5 * s, y - 0.2 * s, z - 0.5 * s), (x + 0.5 * s, y + 0.9 * s, z + 0.5 * s), mat, name=f"{name}_dome")
    m.add((x - 0.8 * s, y - 0.8 * s, z - 0.8 * s), (x + 0.8 * s, y - 0.2 * s, z + 0.8 * s), mat, name=f"{name}_lip")
    m.add((x - 0.25 * s, y - 1.2 * s, z - 0.25 * s), (x + 0.25 * s, y - 0.8 * s, z + 0.25 * s), clapper, name=f"{name}_clap")


@reg("whip_belfry", "whip", "c")
def whip_belfry():
    """Bell pull: black silk rope with a gold strand twisted through it, small bells on the coils, a tassel of gold."""
    m = HModel("whip_belfry")

    def rope(i):
        def f(t):
            v, a = across(t)
            if (a + v * 0.55 + i * 0.6) % 1.9 < 0.55:
                return "gold.5" if v > 0.2 else ("gold.4" if v > -0.4 else "gold.2")
            return "ink.4" if v > 0.34 else ("ink.0" if v < -0.34 else "ink.2")
        return f
    pts = coil(m, lambda i, n: rope(i), t0=1.6, t1=0.75)
    for i in (5, 11, 16):
        p, x, _ = where(pts, i)
        small_bell(m, p[1] - 1.3, p[0], x, 1.0, metal(GOLD, 4), flat("hp.2"), f"bell{i}")
    (z, y), x, _ = where(pts, len(pts) - 1)
    turned(m, y, z, 1.3, 1.3, 1.3, metal(GOLD, 4), x=x, name="knot")
    for k, a in enumerate((20, 50, 80)):
        q = (z + 2.4 * math.sin(math.radians(a)), y + 2.4 * math.cos(math.radians(a)))
        seg(m, (z, y), q, 0.5, flat("gold.4" if k % 2 else "gold.5"), x=x, xt=0.5, name=f"tuft{k}")
    handle(m, overlay(metal(LAC, 2), when(lambda t: t.side and int(t.y * 2) % 5 == 0, flat("gold.3"))),
           lambda mm, y0: small_bell(mm, y0 - 0.9, 8, 8, 1.4, metal(GOLD, 4), flat("hp.2"), "pommel"), metal(GOLD, 4), rope(0))
    m.hold = WHIP_HOLD
    return m, "Band whip (belfry): black silk bell rope with a gold strand, small bells, gold tassel"


@reg("whip_resonant", "whip", "c")
def whip_resonant():
    """Song made solid: crystal lozenges hang in the air one after another along a thread of light."""
    m = HModel("whip_resonant")
    pts = coil(m, lambda i, n: flat("cyan.5"), t0=0.4, t1=0.35, name="thread", emission=13)
    n = len(pts) - 1
    for i in range(1, n + 1):
        p, x, _ = where(pts, i)
        a, b = pts[i - 1], pts[min(n, i + 1)]
        L = math.dist(a, b) or 1
        d = ((b[0] - a[0]) / L, (b[1] - a[1]) / L)
        s = 1.9 - 0.9 * i / n
        gold = i % 4 == 0
        mat = metal(WGOLD, 3) if gold else (lambda t: "cyan.5" if across(t)[0] > 0.2 else ("cyan.4" if across(t)[0] > -0.4 else "cyan.3"))
        seg(m, (p[0] - d[0] * 0.55, p[1] - d[1] * 0.55), (p[0] + d[0] * 0.55, p[1] + d[1] * 0.55), s * (0.75 if gold else 0.95), mat,
            x=x, xt=s * 0.8, over=0, name=f"shard{i}", emission=0 if gold else 6)
    (z, y), x, _ = where(pts, n)
    seg(m, (z, y), (z + 2.8, y + 1.7), 1.2, crystal, x=x, xt=0.7, name="point", emission=9)
    seg(m, (z + 2.2, y + 1.3), (z + 4.0, y + 2.5), 0.6, flat("cyan.5"), x=x, xt=0.4, name="point_tip", emission=9)
    handle(m, wrap(CREAM, 1, pitch=0.9, lean=0.5), ball(crystal, 1.15, flat("cyan.5")), metal(WGOLD, 3), metal(WGOLD, 2))
    for z in (5.6, 10.4):
        seg(m, (8, 3.6), (z, 5.6), 0.7, metal(WGOLD, 3), x=8, xt=0.6, over=0, name=f"wing{z}")
    m.hold = WHIP_HOLD
    return m, "Band whip (resonant): crystal lozenges strung on light, white gold wings at the collar"


@reg("dune_thunder", "whip", "c", icon="item/weapon_c/icon/dune_thunder")
def dune_thunder():
    """Dune Thunder (legendary): a storm caught in black glass - lightning forks out of the coil at every turn."""
    m = HModel("dune_thunder")

    def storm(i):
        def f(t):
            v, a = across(t)
            z = abs(((a * 1.1 + i * 0.9) % 2.4) - 1.2) - 0.6
            if abs(v - z) < 0.3:
                return "lightning.2" if v > 0 else "lightning.1"
            return "ink.5" if v > 0.34 else ("ink.0" if v < -0.34 else "ink.2")
        return f
    pts = coil(m, lambda i, n: storm(i), t0=1.8, t1=0.75, emission=4)
    for k, i in enumerate(range(3, len(pts) - 3, 4)):
        p, x, nv = where(pts, i, 0.4)
        d = (nv[1], -nv[0])
        a = (p[0] + nv[0] * 1.1 + d[0] * 0.7, p[1] + nv[1] * 1.1 + d[1] * 0.7)
        b = (a[0] + nv[0] * 0.5 - d[0] * 0.8, a[1] + nv[1] * 0.5 - d[1] * 0.8)
        c = (b[0] + nv[0] * 1.3 + d[0] * 0.5, b[1] + nv[1] * 1.3 + d[1] * 0.5)
        for j, (q, r) in enumerate(((p, a), (a, b), (b, c))):
            seg(m, q, r, 0.42 - 0.06 * j, flat("lightning.1" if j == 0 else "lightning.2"), x=x, xt=0.35, over=0.08, name=f"fork{k}{j}", emission=14)
    (z, y), x, _ = where(pts, len(pts) - 1)
    turned(m, y, z, 1.9, 1.9, 1.5, lambda t: "holy.2" if t.r == 0 else "lightning.2", x=x, name="spark", emission=15)
    for k, a in enumerate((10, 60, 110)):
        q = (z + 2.5 * math.sin(math.radians(a)), y + 2.5 * math.cos(math.radians(a)))
        seg(m, (z, y), q, 0.45, flat("lightning.2"), x=x, xt=0.35, name=f"bolt{k}", emission=15)
    handle(m, wrap(SAND, 2, pitch=0.8, lean=0.6), ball(gem(["lightning.0", "lightning.1", "lightning.2"], "holy.2"), 1.2), metal(GOLD, 4), metal(GOLD, 4))
    for z in (5.6, 10.4):
        seg(m, (8, 3.4), (z, 5.0), 0.8, metal(GOLD, 4), x=8, xt=0.7, over=0, name=f"horn{z}")
        seg(m, (z, 4.8), (z + (0.5 if z > 8 else -0.5), 6.8), 0.5, metal(GOLD, 4), x=8, xt=0.5, over=0.1, name=f"horntip{z}")
    m.hold = WHIP_HOLD
    return m, "Legendary whip (Dune Thunder): storm caught in black glass, lightning forking from every turn of the coil"


@reg("breaking_note", "whip", "c", icon="item/weapon_c/icon/breaking_note")
def breaking_note():
    """The Breaking Note (legendary): a stave wound into a whip, gold notes standing on it, a tuning fork at its end."""
    m = HModel("breaking_note")

    def stave(i):
        def f(t):
            v, a = across(t)
            return "gold.3" if abs(abs(v) - 0.45) < 0.17 else ("holy.2" if v > 0.6 else ("parch.3" if v < -0.6 else "parch.5"))
        return f
    pts = coil(m, lambda i, n: stave(i), t0=1.7, t1=0.8)
    for k, i in enumerate(range(3, len(pts) - 3, 3)):
        p, x, nv = where(pts, i, 0.5)
        h = 2.4 - 0.05 * i
        q = (p[0] + nv[0] * h, p[1] + nv[1] * h)
        seg(m, p, q, 0.32, flat("gold.3"), x=x, xt=0.32, over=0, name=f"stem{k}")
        turned(m, q[1], q[0], 0.95, 0.95, 0.8, flat("cyan.4" if k % 2 else "gold.5"), x=x, name=f"note{k}", emission=10 if k % 2 else 0)
    (z, y), x, _ = where(pts, len(pts) - 1)
    turned(m, y, z, 1.3, 1.3, 1.2, metal(WGOLD, 3), x=x, name="fork_root")
    for k, o in enumerate((-0.75, 0.75)):
        seg(m, (z + 0.4 + o * 0.6, y + 0.4 - o * 0.6), (z + 2.6 + o * 0.6, y + 2.6 - o * 0.6), 0.5, flat("cyan.5"), x=x, xt=0.6, over=0.1, name=f"prong{k}", emission=12)
    handle(m, wrap(CREAM, 1, pitch=0.8, lean=0.5), lambda mm, y0: small_bell(mm, y0 - 0.9, 8, 8, 1.4, metal(WGOLD, 3), flat("cyan.5"), "pommel"), metal(WGOLD, 3), metal(WGOLD, 3))
    m.hold = WHIP_HOLD
    return m, "Legendary whip (The Breaking Note): a stave wound into a coil, gold and crystal notes, tuning fork cracker"


# ============================================================================ fans
FPY = 1.0                       # the rivet: the very end of the fan, nothing hangs below it but the tassel
FAN_HOLD = (8.0, FPY + 2.0, 8.0)  # the hand closes on the gathered sticks right above the rivet


def fan_leaf(m, R, rin, half, n, paint, *, px=8.0, py=FPY, pz=8.0, zig=0.34, name="leaf", emission=0, thick=0.3, back=None):
    """Pleated leaf from rin to R: n plates over +-half degrees, folds standing in and out. paint(i, r, u, z, y, t)
    -> colour or None; u -1..1 across the plate. ``back``: painter of the far side."""
    step = 2 * half / n
    w = 2 * R * math.tan(math.radians(step / 2)) + 0.12
    for i in range(n):
        phi = -half + step * (i + 0.5)
        sn, cs = math.sin(math.radians(phi)), math.cos(math.radians(phi))

        def mat(t, i=i, sn=sn, cs=cs):
            if t.d not in ("east", "west"):
                return None
            _, y, z = world(t)
            dz, dy = z - pz, y - py
            r = dz * sn + dy * cs
            s = dz * cs - dy * sn
            hw = max(0.3, r * math.tan(math.radians(step / 2)) + 0.12)
            if abs(s) > hw + 0.2 or r > R or r < rin:
                return None
            return (back if back and t.d == "east" else paint)(i, r, max(-1.0, min(1.0, s / hw)), dz, dy, t)
        b = seg(m, (pz + sn * rin, py + cs * rin), (pz + sn * R, py + cs * R), w, mat,
                x=px + (zig if i % 2 else -zig) + 0.012 * i, xt=thick, over=0.0, name=f"{name}{i}", emission=emission)
        b.shade = False


def fan_ribs(m, R, half, n, mat, *, px=8.0, py=FPY, pz=8.0, w=0.55, xt=1.15, name="rib", tip=None, leaf=None):
    """Sticks between the plates. ``leaf`` = (rin, rim): the stick shows up to the leaf's foot and again past its
    rim, so the picture on the leaf stays whole; None = the stick runs over the leaf (wing fingers)."""
    step = 2 * half / n
    for i in range(1, n):
        phi = math.radians(-half + step * i)
        q = (pz + math.sin(phi) * R, py + math.cos(phi) * R)
        for k, (a, b) in enumerate([(0.0, R)] if leaf is None else [(0.0, min(R, leaf[0] + 0.8)), (leaf[1] - 0.5, R)]):
            if b - a > 0.3:
                seg(m, (pz + math.sin(phi) * a, py + math.cos(phi) * a), (pz + math.sin(phi) * b, py + math.cos(phi) * b), w, mat,
                    x=px, xt=xt - 0.02 * (i % 3), over=0, name=f"{name}{i}{k}")
        if tip:
            tip(m, i, phi, q, px)


def fan_guards(m, R, half, mat, *, px=8.0, py=FPY, pz=8.0, w=1.25, xt=1.5, name="guard", deco=None):
    for k, sg in enumerate((-1, 1)):
        phi = math.radians(sg * half)
        q = (pz + math.sin(phi) * R, py + math.cos(phi) * R)
        seg(m, (pz, py), q, w, mat, x=px, xt=xt, over=0.1, name=f"{name}{k}")
        if deco:
            deco(m, k, phi, px)


def on_ray(phi, r, pz=8.0, py=FPY):
    return (pz + math.sin(phi) * r, py + math.cos(phi) * r)


def fan_butt(m, ring_mat, rivet, cord, tail, *, px=8.0, py=FPY, pz=8.0, eye=None):
    """The end of the fan: the sticks meet on the rivet and stop there (no handle); a short tassel swings from it."""
    turned(m, py, pz, 2.5, 2.5, 2.0, ring_mat, x=px, name="hub")
    turned(m, py, pz, 1.4, 1.4, 2.4, rivet, x=px, name="rivet", emission=eye or 0)
    seg(m, (pz - 0.6, py - 0.9), (pz - 1.7, py - 2.3), 0.35, flat(cord), x=px, xt=0.35, name="cord")
    turned(m, py - 2.6, pz - 1.9, 0.9, 0.9, 0.9, ring_mat, x=px, name="bead")
    seg(m, (pz - 2.0, py - 3.0), (pz - 2.7, py - 5.0), 0.9, tail, x=px, xt=0.7, name="tail")


def strands(a, b):
    return lambda t: a if t.c % 2 else b


def pleat(a, b):
    """Lit and shaded side of a fold."""
    return lambda i, u: a if (u < 0) == (i % 2 == 0) else b


def blade_tip(mat, L=2.2, w=0.75, emission=0):
    def f(m, i, phi, q, px):
        e = (q[0] + math.sin(phi) * L, q[1] + math.cos(phi) * L)
        seg(m, q, e, w, mat, x=px, xt=0.55, over=0.05, name=f"tip{i}", emission=emission)
        e2 = (q[0] + math.sin(phi) * (L + 0.9), q[1] + math.cos(phi) * (L + 0.9))
        seg(m, e, e2, w * 0.5, mat, x=px, xt=0.35, over=0.0, name=f"tipb{i}", emission=emission)
    return f


def scallop(r, u, R, depth):
    return r > R - depth * u * u


def disc(z, y, cz, cy, r):
    return (z - cz) ** 2 + (y - cy) ** 2 <= r * r


def fan_spec(region):
    """One region's fan as a function of (model, R, half, n, centre): the war fan draws it large, the twin fans twice."""
    return FANS[region]


FANS: dict = {}


def fan_design(region):
    def deco(fn):
        FANS[region] = fn
        return fn
    return deco


@fan_design("fields")
def f_fields(m, R, half, n, c, small):
    paper, shade = pleat("parch.5", "parch.4"), pleat("hp.2", "hp.1")
    reed = pleat("uncommon.1", "uncommon.0")

    def paint(i, r, u, z, y, t):
        if r > R - 0.7:
            return "hp.1"
        if r < rin + 0.7:
            return "wood.2"
        if disc(z, y, R * 0.3, R * 0.68, R * 0.17):
            return shade(i, u)
        for zz, lean, top in ((-0.62, 0.25, 0.8), (-0.48, 0.12, 0.92), (-0.36, 0.3, 0.72), (-0.2, 0.05, 0.62)):
            x0 = zz * R + (y - R * 0.35) * lean * 0.5
            if y < top * R and abs(z - x0) < 0.32:
                return "gold.3" if y > top * R - 1.6 else reed(i, u)
        return paper(i, u)
    rin = R * 0.42
    fan_leaf(m, R, rin, half, n, paint, **c)
    fan_ribs(m, R + 0.9, half, n, tube(ASHWOOD, 1), leaf=(rin, R), **c)
    fan_guards(m, R + 0.7, half, grain(ASHWOOD, 1, seed=2), **c, deco=lambda mm, k, p, px: [
        turned(mm, on_ray(p, r, c["pz"], c["py"])[1], on_ray(p, r, c["pz"], c["py"])[0], 0.8, 0.8, 1.9, flat("bronze.3"), x=px, name=f"peg{k}{r}")
        for r in (R * 0.45, R * 0.9)])
    fan_butt(m, metal(BRONZE, 2), flat("bronze.3"), "hp.1", strands("hp.2", "hp.1"), **c)


@fan_design("rustwood")
def f_rustwood(m, R, half, n, c, small):
    def paint(i, r, u, z, y, t):
        tooth = R - 1.6 * abs(u + 0.35 if u < -0.35 else (u + 0.35) / 1.35)
        if r > tooth:
            return None
        if r > tooth - 0.6:
            return "steel.3"
        if (i * 7 + int(r * 2) * 3) % 17 < 3 and r < R - 2:
            return "rust.3" if u < 0 else "rust.2"
        if abs(r - R * 0.62) < 0.3:
            return "rust.1"
        lit = (u < 0) == (i % 2 == 0)
        return ("steel.2" if lit else "steel.1") if r > R * 0.62 else ("rust.2" if lit else "rust.1")
    fan_leaf(m, R, R * 0.36, half, n, paint, thick=0.4, **c)
    fan_ribs(m, R * 0.8, half, n, tube(["ink.2", "ink.4", "steel.1", "steel.2"], 1), **c, tip=lambda mm, i, p, q, px: turned(
        mm, q[1], q[0], 0.9, 0.9, 1.7, flat("bronze.3"), x=px, name=f"bolt{i}"))
    fan_guards(m, R + 0.6, half, metal(RUST, 2), **c)
    fan_butt(m, metal(RUST, 2), flat("steel.3"), "steel.1", strands("steel.2", "steel.1"), **c)
    gear(m, c["py"], c["pz"], 1.9, metal(STEEL, 2), x=c["px"], xt=1.7, teeth=8, name="cog")


@fan_design("dunes")
def f_dunes(m, R, half, n, c, small):
    gold, sand = pleat("gold.4", "gold.3"), pleat("parch.4", "parch.3")

    def paint(i, r, u, z, y, t):
        if scallop(r, u, R, 1.3):
            return None
        if scallop(r, u, R - 0.6, 1.3):
            return "gold.5"
        d = math.hypot(z, y - R * 0.66)
        if d < R * 0.13:
            return "holy.2" if d < R * 0.07 else "gold.5"
        a = math.atan2(z, y - R * 0.66) / (math.pi / 6)
        if d < R * 0.3 and abs(a - round(a)) < 0.42 - d / R * 0.9:
            return "legendary.2" if u < 0 else "legendary.1"
        if r < R * 0.5:
            return None if (abs(u) < 0.55 and int(r * 2) % 5 in (1, 2, 3)) else gold(i, u)
        if abs(r - R * 0.88) < 0.3:
            return "cyan.3"
        return sand(i, u)
    fan_leaf(m, R, R * 0.36, half, n, paint, **c)
    fan_ribs(m, R - 0.6, half, n, tube(GOLD, 3), leaf=(R * 0.5, R), **c, tip=lambda mm, i, p, q, px: turned(
        mm, q[1], q[0], 0.85, 0.85, 1.4, gem(GLASS, "holy.2"), x=px, name=f"glass{i}", emission=4))
    fan_guards(m, R + 0.7, half, metal(GOLD, 3), **c)
    fan_butt(m, metal(GOLD, 3), gem(GLASS, "holy.2"), "gold.3", strands("parch.4", "gold.3"), **c)


@fan_design("tundra")
def f_tundra(m, R, half, n, c, small):
    def paint(i, r, u, z, y, t):
        # one snow-owl feather per plate: rounded end, quill, barbs in steps, blue at the root
        end = R - (0.4 if i % 2 else 1.6)
        if r > end - 1.7 * u * u:
            return None
        if abs(u) < 0.14:
            return "frost.1"
        if r > end - 1.7 * u * u - 0.6:
            return "holy.2"
        if r < R * 0.52:
            return "mp.2" if u < 0 else "mp.1"
        if r < R * 0.6:
            return "frost.1"
        if int((r + abs(u) * 1.5) * 2) % 7 == 0:
            return "frost.1"
        return "frost.2" if u < 0 else "physical.2"
    fan_leaf(m, R, R * 0.34, half, n, paint, zig=0.42, **c)
    fan_ribs(m, R * 0.6, half, n, tube(BONE, 2), **c, tip=lambda mm, i, p, q, px: turned(
        mm, q[1], q[0], 0.8, 0.8, 1.5, ice, x=px, name=f"ice{i}", emission=4))
    fan_guards(m, R + 0.4, half, metal(FROSTSTEEL, 2), **c)
    fan_butt(m, metal(FROSTSTEEL, 2), ice, "mp.1", strands("frost.2", "physical.2"), **c, eye=6)


@fan_design("mire")
def f_mire(m, R, half, n, c, small):
    def paint(i, r, u, z, y, t):
        # bat wing: membrane hanging between the fingers, burnt through at the hem
        edge = R - 2.6 * (1 - u * u)
        if r > edge:
            return None
        if r > edge - 0.55:
            return "fire.2" if (i * 3 + int((u + 1) * 4)) % 3 else "fire.1"
        if r > edge - 1.2:
            return "fire.0"
        if abs(r - R * 0.55 - 1.2 * u * u) < 0.28:
            return "ash.0"
        if (i * 5 + int(r * 2) + int((u + 1) * 3)) % 23 == 0:
            return "fire.1"
        return ("ash.2" if (u < 0) == (i % 2 == 0) else "ash.1")
    fan_leaf(m, R, R * 0.3, half, n, paint, **c)
    fan_ribs(m, R + 0.3, half, n, tube(SOOT, 3), w=0.7, **c, tip=blade_tip(flat("ash.3"), 1.0, 0.6))
    fan_guards(m, R + 1.6, half, tube(SOOT, 3), w=1.1, **c)
    fan_butt(m, metal(SOOT, 3), flat("fire.2"), "ash.2", strands("fire.1", "fire.0"), **c, eye=12)


@fan_design("deep")
def f_deep(m, R, half, n, c, small):
    def paint(i, r, u, z, y, t):
        # lantern moth: eye spots on both halves, veins, a pale hem
        if scallop(r, u, R, 1.6):
            return None
        if scallop(r, u, R - 0.6, 1.6):
            return "vio.4"
        for cz in (-0.45, 0.45):
            d = math.hypot(z - cz * R, y - R * 0.62)
            if d < R * 0.045:
                return "vio.5"
            if d < R * 0.1:
                return "ink.1"
            if d < R * 0.145:
                return "cyan.4"
            if d < R * 0.19:
                return "vio.3"
        if abs(u) > 0.8:
            return "vio.1"
        if r > R - 2.6 and int((u + 1) * 2) % 2 == 0:
            return "vio.3"
        return "vio.2" if (u < 0) == (i % 2 == 0) else "vio.1"
    fan_leaf(m, R, R * 0.32, half, n, paint, **c)
    fan_ribs(m, R - 0.4, half, n, tube(VSTEEL, 3), leaf=(R * 0.32, R), **c)
    fan_guards(m, R + 0.5, half, tube(VSTEEL, 3), **c, deco=lambda mm, k, p, px: seg(
        mm, on_ray(p, R + 0.4, c["pz"], c["py"]), on_ray(p + (0.22 if k else -0.22), R + 3.2, c["pz"], c["py"]), 0.5, flat("vio.4"), x=px, xt=0.4, name=f"feeler{k}"))
    fan_butt(m, metal(VSTEEL, 3), flat("vio.5"), "vio.3", strands("vio.4", "vio.2"), **c, eye=10)


@fan_design("belfry")
def f_belfry(m, R, half, n, c, small):
    lac = pleat("ink.3", "ink.1")

    def paint(i, r, u, z, y, t):
        if r > R - 0.6:
            return "gold.5"
        if R - 1.6 < r < R - 1.1:
            return "gold.3"
        # five staff lines with notes on them
        for k in range(5):
            if abs(r - (R * 0.56 + k * R * 0.062)) < 0.22:
                return "gold.3"
        note = ((-0.5, 0.60), (-0.26, 0.74), (0.02, 0.62), (0.28, 0.80), (0.52, 0.66))
        a = math.atan2(z, y)
        for q, rr in note:
            aa = q * math.radians(half) * 1.35
            dz, dr = (a - aa) * r, r - rr * R
            if dz * dz * 0.6 + dr * dr < 0.42:
                return "gold.5"
            if 0.45 < dz < 0.95 and 0 < dr < 2.3:
                return "gold.5"
        if r < R * 0.47:
            return "hp.1" if (u < 0) == (i % 2 == 0) else "hp.0"
        return lac(i, u)
    fan_leaf(m, R, R * 0.38, half, n, paint, **c)
    fan_ribs(m, R + 1.0, half, n, tube(GOLD, 3), leaf=(R * 0.38, R), **c)
    fan_guards(m, R + 0.6, half, overlay(metal(LAC, 2), when(lambda t: t.d in ("east", "west") and (t.r + t.c) % 6 == 0, flat("gold.4"))), **c,
               deco=lambda mm, k, p, px: small_bell(mm, on_ray(p, R, c["pz"], c["py"])[1] - 1.8, on_ray(p, R, c["pz"], c["py"])[0], px, 0.95,
                                                    metal(GOLD, 4), flat("hp.2"), f"bell{k}"))
    fan_butt(m, metal(GOLD, 4), gem(RUBY, "hp.3"), "hp.1", strands("hp.2", "hp.1"), **c)


@fan_design("resonant")
def f_resonant(m, R, half, n, c, small):
    def paint(i, r, u, z, y, t):
        # each plate a cut crystal blade: bevelled point, bright spine, gold setting at its foot
        end = R - (0.0 if i % 2 else 1.8)
        if r > end - 2.4 * abs(u):
            return None
        if r > end - 2.4 * abs(u) - 0.55:
            return "cyan.5"
        if r < R * 0.46:
            return "gold.5" if u < 0 else "gold.4"
        if r < R * 0.5:
            return "holy.2"
        if abs(u) < 0.16:
            return "cyan.5"
        band = (r * 0.9 + u * 1.4) % 5.2
        if band < 0.6:
            return "cyan.5" if u < 0 else "cyan.4"
        return "cyan.4" if u < 0 else "cyan.3"
    fan_leaf(m, R, R * 0.34, half, n, paint, zig=0.45, thick=0.4, emission=5, **c)
    fan_ribs(m, R * 0.5, half, n, tube(WGOLD, 3), **c, tip=lambda mm, i, p, q, px: turned(
        mm, q[1], q[0], 0.85, 0.85, 1.6, flat("cyan.5"), x=px, name=f"star{i}", emission=11))
    fan_guards(m, R + 0.5, half, metal(WGOLD, 3), **c)
    fan_butt(m, metal(WGOLD, 3), crystal, "gold.4", strands("cyan.5", "cyan.4"), **c, eye=11)


REGIONS = ("fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant")
FAN_NOTE = {
    "fields": "reeds under a red sun on oiled paper, ash ribs, red tassel", "rustwood": "saw-toothed iron plates bolted round a cog",
    "dunes": "gold sunburst with pierced foot and sea-glass tips", "tundra": "snow-owl feathers on bone ribs, frost steel sticks",
    "mire": "burning bat wing stretched on charred fingers", "deep": "lantern moth wing with eye spots and feelers",
    "belfry": "black lacquer with a gold stave, bells on the outer sticks", "resonant": "crystal blades set in white gold"}

for _r in REGIONS:
    def _war(r=_r):
        m = HModel(f"war_fan_{r}")
        FANS[r](m, 18.0, 62.0, 11, dict(px=8.0, py=FPY, pz=8.0), False)
        m.hold = FAN_HOLD
        return m, f"Band war fan ({r}): {FAN_NOTE[r]}"
    reg(f"war_fan_{_r}", "war_fan", "c")(_war)


def twin_of(ident, region_fn, note, icon=None, batch="c"):
    def pair():
        """On the ground and in frames: both fans crossed at the rivet, one behind the other."""
        m = HModel(ident)
        for k, (pz, px) in enumerate(((3.0, 7.0), (13.0, 9.4))):
            region_fn(m, 13.5, 50.0, 7, dict(px=px, py=1.0, pz=pz), True)
        m.hold = FAN_HOLD
        return m, f"Band twin fans: {note}"

    def one():
        m = HModel(ident + "_main")
        region_fn(m, 14.5, 56.0, 8, dict(px=8.0, py=FPY, pz=8.0), True)
        m.hold = FAN_HOLD
        return m
    reg(ident, "twin_fans", batch, icon=icon)(pair)
    from band_reg import DESIGNS
    DESIGNS[ident]["single"] = one


for _r in REGIONS:
    twin_of(f"twin_fans_{_r}", FANS[_r], f"({_r}) {FAN_NOTE[_r]}, one in each hand")


# ---------------------------------------------------------------------------- fans: legendaries
def f_pilgrim(m, R, half, n, c, small):
    """Pilgrim's Breeze: spring branch in blossom across green silk, living twigs for sticks."""
    silk = pleat("uncommon.3", "holy.2")
    BR = [(-0.62, 0.42), (-0.36, 0.62), (-0.05, 0.68), (0.25, 0.84), (0.5, 0.78)]
    FL = [(-0.5, 0.62, "mythic.3"), (-0.3, 0.8, "mythic.2"), (-0.02, 0.55, "mythic.3"), (0.12, 0.84, "mythic.2"),
          (0.38, 0.68, "mythic.3"), (0.6, 0.6, "mythic.2"), (-0.66, 0.6, "mythic.2")]

    def paint(i, r, u, z, y, t):
        if scallop(r, u, R, 1.2):
            return None
        for fz, fy, col in FL:
            d = math.hypot(z - fz * R, y - fy * R)
            if d < 0.4:
                return "gold.5"
            if d < 1.15:
                return col
        for (az, ay), (bz, by) in zip(BR, BR[1:]):
            if az * R <= z <= bz * R:
                k = (z - az * R) / ((bz - az) * R)
                if abs(y - (ay + (by - ay) * k) * R) < 0.42:
                    return "wood.2"
        if scallop(r, u, R - 0.6, 1.2):
            return "uncommon.2"
        if r < R * 0.47:
            return "uncommon.1" if u < 0 else "uncommon.0"
        return silk(i, u)
    fan_leaf(m, R, R * 0.36, half, n, paint, **c)
    fan_ribs(m, R + 0.4, half, n, tube(WOOD, 2), leaf=(R * 0.36, R), **c, tip=lambda mm, i, p, q, px: (i % 2 == 0) and turned(
        mm, q[1] + 0.4, q[0], 1.3, 0.9, 0.5, flat("uncommon.2"), x=px, name=f"bud{i}"))
    fan_guards(m, R + 1.0, half, grain(WOOD, 2, seed=1), **c, deco=lambda mm, k, p, px: [
        seg(mm, on_ray(p, rr), on_ray(p + (0.16 if k else -0.16), rr + 1.8), 0.9, lambda t: "uncommon.2" if t.edge_top else "uncommon.1", x=px, xt=0.4, name=f"leaf{k}{rr}")
        for rr in (R * 0.5, R * 0.75, R)])
    fan_butt(m, metal(BRONZE, 3), flat("mythic.3"), "uncommon.1", strands("mythic.3", "mythic.2"), **c)


def f_last_dance(m, R, half, n, c, small):
    """Last Dance: a night of black silk, the gold dancer turning in its middle, her sleeves running to both sticks."""
    silk = pleat("ink.3", "ink.1")

    def paint(i, r, u, z, y, t):
        q, h = z / R, y / R
        if scallop(r, u, R, 1.0):
            return None
        if scallop(r, u, R - 0.6, 1.0):
            return "gold.5"
        if scallop(r, u, R - 1.5, 1.0) and not scallop(r, u, R - 1.1, 1.0):
            return "gold.3"
        if math.hypot(q, h - 0.86) < 0.05:
            return "gold.5"
        if 0.72 < h < 0.81 and abs(q) < 0.035:
            return "gold.5"
        if 0.45 < h <= 0.72 and abs(q - 0.03 * math.sin(h * 20)) < 0.035 + (0.72 - h) * 0.5:
            return "hp.2" if h < 0.6 and int((q + 1) * 40) % 3 == 0 else ("gold.5" if q < 0 else "gold.4")
        arm = 0.77 + 0.09 * math.sin(abs(q) * 9)
        if 0.03 < abs(q) < 0.62 and abs(h - arm + abs(q) * 0.42) < 0.022 + abs(q) * 0.03:
            return "hp.2" if abs(q) > 0.3 else "gold.5"
        if r < R * 0.44:
            return "hp.1" if u < 0 else "hp.0"
        return silk(i, u)
    fan_leaf(m, R, R * 0.36, half, n, paint, **c)
    fan_ribs(m, R + 0.2, half, n, tube(GOLD, 3), leaf=(R * 0.36, R), **c, tip=blade_tip(lambda t: "gold.5" if t.c == 0 else "gold.4", 1.1, 0.6))
    fan_guards(m, R + 1.6, half, overlay(metal(GOLD, 3), when(lambda t: t.d in ("east", "west") and t.c == t.w // 2, flat("hp.2"))), **c)
    fan_butt(m, metal(GOLD, 4), gem(RUBY, "hp.3"), "hp.1", strands("hp.2", "hp.1"), **c)


def f_snowfall(m, R, half, n, c, small):
    """Snowfall Duet: night-blue silk with six-armed snowflakes falling over a white ridge."""
    sky = pleat("mp.1", "mp.0")

    def paint(i, r, u, z, y, t):
        if scallop(r, u, R, 1.4):
            return None
        if scallop(r, u, R - 0.6, 1.4):
            return "holy.2"
        for fz, fy, s in ((-0.4, 0.72, 1.9), (0.12, 0.8, 1.5), (0.48, 0.62, 2.0), (-0.1, 0.58, 1.0), (-0.68, 0.5, 1.2)):
            dz, dy = z - fz * R, y - fy * R
            d = math.hypot(dz, dy)
            a = math.degrees(math.atan2(dz, dy)) % 60
            if d < s and (min(a, 60 - a) / 57.3 * d < 0.27 or (abs(d - s * 0.6) < 0.26 and min(a, 60 - a) < 17)):
                return "holy.2"
        if y < R * (0.42 + 0.06 * math.sin(z * 1.3)) + 0.7 and r > R * 0.38:
            return "frost.2" if u < 0 else "frost.1"
        return sky(i, u)
    fan_leaf(m, R, R * 0.36, half, n, paint, **c)
    fan_ribs(m, R + 0.2, half, n, tube(FROSTSTEEL, 3), leaf=(R * 0.36, R), **c, tip=blade_tip(ice, 0.9, 0.6, emission=5))
    fan_guards(m, R + 1.0, half, metal(FROSTSTEEL, 2), **c)
    fan_butt(m, metal(FROSTSTEEL, 3), ice, "mp.2", strands("holy.2", "frost.1"), **c, eye=9)


for _i, _f, _n in (("pilgrims_breeze", f_pilgrim, "blossoming branch over spring silk, budding twig sticks"),
                   ("last_dance", f_last_dance, "gold dancer on black silk, her red sleeves running to both sticks")):
    def _leg(i=_i, f=_f, n=_n):
        m = HModel(i)
        f(m, 18.5, 64.0, 11, dict(px=8.0, py=FPY, pz=8.0), False)
        m.hold = FAN_HOLD
        return m, f"Legendary war fan: {n}"
    reg(_i, "war_fan", "c", icon=f"item/weapon_c/icon/{_i}")(_leg)
twin_of("snowfall_duet", f_snowfall, "(legendary) snowflakes over a white ridge on night-blue silk", icon="item/weapon_c/icon/snowfall_duet")


# ============================================================================ tome
TOME_HOLD = (8.0, 1.5, 8.0)
TY0, TY1 = 0.0, 13.5
OPEN = 21.0
HINGE = (9.0, 8.0)


def half_box(m, sg, frm, to, mat, name, emission=0, ang=OPEN, shade=True):
    """Box on one half of the open book, given flat (z measured outward from the hinge), then swung towards the reader."""
    (x0, y0, a), (x1, y1, b) = frm, to
    z0, z1 = (8 + a, 8 + b) if sg > 0 else (8 - b, 8 - a)
    return m.add((x0, y0, z0), (x1, y1, z1), mat, rot=("y", -ang * sg, (HINGE[0], 0, HINGE[1])), name=f"{name}{'r' if sg > 0 else 'l'}",
                 emission=emission, shade=shade)


def script(ink, accent, paper=("parch.5", "parch.4"), art=None, edge="parch.3"):
    """A written page as the reader sees it; ``art(u, v)`` draws a picture (u 0..1 from the hinge, v 0..1 down)."""
    def f(t):
        if t.d != "west":
            if t.d == "east":
                return None
            return paper[1] if (t.c + t.r) % 2 else edge
        far = t.u if t.box.name.endswith("l") else 1 - t.u       # 0 at the fore edge
        if far < 0.05 or t.edge_bottom or t.edge_top:
            return edge
        if far > 0.94:
            return "parch.2"                                      # gutter shadow
        if art:
            v = art(1 - far, t.v)
            if v:
                return v
        if t.r % 3 == 1 and 0.12 < far < 0.86 and 0.08 < t.v < 0.94:
            k = (t.r * 7 + t.c * 3) % 11
            if k in (0, 5):
                return None or paper[0]
            return accent if t.r < 6 and far > 0.66 else ink
        return paper[0] if far < 0.55 else paper[1]
    return f


def tome(ident, *, cover, spine, metal_mat, ribbon, left, right, sign, pages=None, lines=("parch.3", "hp.1"), emblem=None, extra=None):
    m = HModel(ident)
    for sg, art in ((-1, left), (1, right)):
        half_box(m, sg, (9.0, TY0, 0.2), (9.7, TY1, 9.6), cover, "cover")
        half_box(m, sg, (8.1, TY0 + 0.6, 0.0), (9.0, TY1 - 0.6, 8.9), script(lines[0], lines[1], art=art), "pages_a")
        half_box(m, sg, (7.6, TY0 + 0.7, 0.0), (8.1, TY1 - 0.7, 8.4), script(lines[0], lines[1], art=art), "pages_b")
        half_box(m, sg, (7.2, TY0 + 0.8, 0.0), (7.6, TY1 - 0.8, 7.2), script(lines[0], lines[1], art=art), "pages_c")
        for y in (TY0 - 0.15, TY1 - 1.65):
            half_box(m, sg, (8.85, y, 8.2), (9.85, y + 1.8, 9.8), metal_mat, f"corner{y:.0f}")
        if emblem:
            emblem(m, sg)
    # a leaf caught turning
    half_box(m, 1, (7.0, TY0 + 1.0, 0.1), (7.12, TY1 - 1.0, 7.6), lambda t: None if t.d not in ("east", "west") else
             ("parch.3" if t.edge_top or t.edge_bottom else ("parch.4" if t.r % 3 == 1 and 2 < t.c < t.w - 3 and (t.r * 5 + t.c) % 7 else "parch.5")),
             "leaf", ang=43)
    m.add((9.0, TY0 - 0.1, 7.1), (10.3, TY1 + 0.1, 8.9), spine, name="spine")
    for y in (1.6, 6.4, 11.2):
        m.add((9.9, y, 6.85), (10.6, y + 0.8, 9.15), metal_mat, name=f"band{y}")
    seg(m, (8.3, 1.0), (8.9, -2.8), 0.9, ribbon, x=7.6, xt=0.25, name="ribbon")
    seg(m, (8.9, -2.6), (8.5, -4.2), 0.9, ribbon, x=7.6, xt=0.25, name="ribbon_b")
    sign(m)
    if extra:
        extra(m)
    m.hold = TOME_HOLD
    return m


def ledge(base, light, dark, line=None):
    """Tooled cover: lit rim, dark foot, an inlaid frame."""
    def f(t):
        if t.d in ("east", "west"):
            if t.edge_top:
                return light
            if t.edge_bottom:
                return dark
            if line and (t.r in (2, t.h - 3) or t.c in (2, t.w - 3)) and 2 <= t.r <= t.h - 3 and 2 <= t.c <= t.w - 3:
                return line
            return base
        return light if t.d == "up" else dark
    return f


SX, SY = 3.6, 9.6              # where the sign floats: in front of the upper pages


def glyph(rows, keys, emission=12, cell=0.5, y=SY, x=SX, z=8.0, d=0.5):
    """Sign floating over the pages, from a small pixel drawing (one box per run)."""
    def f(m):
        h, w = len(rows), len(rows[0])
        for r, row in enumerate(rows):
            c = 0
            while c < w:
                ch = row[c]
                e = c
                while e < w and row[e] == ch:
                    e += 1
                if ch != ".":
                    # the reader looks along +X: screen left is -Z ... +Z right
                    m.add((x - d / 2, y + (h / 2 - r - 1) * cell, z + (c - w / 2) * cell),
                          (x + d / 2, y + (h / 2 - r) * cell, z + (e - w / 2) * cell), flat(keys[ch]), name=f"sign{r}_{c}", emission=emission, shade=False)
                c = e
    return f


def motes(col, pts, emission=12, s=0.5):
    def f(m):
        for k, (y, z) in enumerate(pts):
            turned(m, y, z, s, s, s, flat(col), x=SX + 0.6 * (k % 3), name=f"mote{k}", emission=emission)
    return f


def both(*fs):
    return lambda m: [f(m) for f in fs]


def ring_art(col, hot, cu=0.5, cv=0.36, r=0.3):
    def f(u, v):
        d = math.hypot((u - cu) * 0.72, v - cv)
        if abs(d - r * 0.75) < 0.028:
            return col
        if d < r * 0.28:
            return hot
        return None
    return f


def big_initial(col):
    return lambda u, v: col if 0.66 < u < 0.9 and 0.08 < v < 0.26 and not (0.74 < u < 0.82 and 0.12 < v < 0.2) else None


def boss(mat, eye, emission=0):
    def f(m, sg):
        half_box(m, sg, (9.7, 4.6, 2.9), (10.1, 8.9, 7.0), mat, "boss")
        half_box(m, sg, (10.1, 5.7, 4.0), (10.45, 7.8, 5.9), eye, "boss_eye", emission=emission)
    return f


@reg("tome_fields", "tome", "b")
def tome_fields():
    m = tome("tome_fields", cover=ledge("leather.2", "leather.3", "leather.0", "parch.3"), spine=metal(LEATHER, 1), metal_mat=metal(BRONZE, 2),
             ribbon=tone(SILK_RED, 2), left=ring_art("fire.0", "fire.1"), right=big_initial("hp.2"),
             sign=both(glyph(["...a...", "..aa...", "..aba..", ".abbaa.", ".abcba.", "aabccba", ".abcba.", "..aba.."],
                             {"a": "fire.0", "b": "fire.1", "c": "fire.2"}), motes("fire.2", [(13.2, 7.2), (12.4, 9.6), (7.4, 6.0), (8.2, 10.4)])),
             emblem=boss(metal(LEATHER, 2), flat("fire.1"), 6))
    return m, "Band tome (fields): open hedge book in calf leather, a flame dancing over the page"


@reg("tome_rustwood", "tome", "b")
def tome_rustwood():
    def cog(m):
        gear(m, SY, 8.0, 1.7, metal(STEEL, 2), x=SX, xt=0.7, teeth=8, name="sign_cog")
        turned(m, SY, 8.0, 1.0, 1.0, 1.0, flat("fire.2"), x=SX, name="sign_core", emission=12)
        gear(m, SY - 2.4, 10.4, 1.0, metal(RUST, 2), x=SX + 0.2, xt=0.6, teeth=6, name="sign_cog_b")

    def draft(u, v):
        d = math.hypot((u - 0.5) * 0.72, v - 0.4)
        return "rust.2" if abs(d - 0.22) < 0.03 or abs(d - 0.1) < 0.025 or (abs(v - 0.4) < 0.02 and u < 0.95) else None
    m = tome("tome_rustwood", cover=ledge("rust.2", "rust.3", "rust.0", "steel.1"), spine=metal(DARKLEATHER, 2), metal_mat=metal(STEEL, 2),
             ribbon=tone(["ink.3", "steel.1", "steel.2"], 1), left=draft, right=draft, sign=cog, lines=("rust.3", "steel.1"),
             emblem=lambda mm, sg: [half_box(mm, sg, (9.7, y, z), (10.05, y + 0.8, z + 0.8), flat("steel.3"), f"rivet{y}{z}")
                                    for y in (2.0, 10.6) for z in (1.6, 7.0)])
    return m, "Band tome (rustwood): foundry ledger in rusted plate, cogs turning over a draughtsman's page"


@reg("tome_dunes", "tome", "b")
def tome_dunes():
    def sun(u, v):
        dz, dy = (u - 0.5) * 0.72, v - 0.4
        d = math.hypot(dz, dy)
        a = math.degrees(math.atan2(dz, dy)) % 45
        return "gold.4" if d < 0.1 else ("gold.3" if 0.13 < d < 0.24 and min(a, 45 - a) < 8 else None)

    def prism(m):
        turned(m, SY, 8.0, 2.2, 2.2, 1.6, crystal, x=SX, name="prism", emission=9)
        for k, col in enumerate(("hp.2", "legendary.2", "gold.5", "uncommon.2", "mp.2", "vio.3")):
            seg(m, (9.4, SY - 0.2 - 0.12 * k), (13.4, SY + 1.4 - 0.62 * k), 0.42, flat(col), x=SX + 0.02 * k, xt=0.25, over=0, name=f"ray{k}", emission=11)
        seg(m, (3.2, SY + 1.0), (6.8, SY + 0.2), 0.4, flat("holy.2"), x=SX, xt=0.25, over=0, name="ray_in", emission=13)
    m = tome("tome_dunes", cover=ledge("parch.3", "parch.5", "parch.1", "gold.4"), spine=metal(GOLD, 2), metal_mat=metal(GOLD, 3),
             ribbon=tone(SAND, 2), left=sun, right=sun, sign=prism, lines=("bronze.3", "gold.2"), emblem=boss(metal(GOLD, 3), crystal, 6))
    return m, "Band tome (dunes): sun almanac bound in parchment and gold, a prism splitting light above the page"


@reg("tome_tundra", "tome", "b")
def tome_tundra():
    flake_ = ["...a...", ".a.a.a.", "..aba..", "aabcbaa", "..aba..", ".a.a.a.", "...a..."]
    m = tome("tome_tundra", cover=ledge("mp.1", "mp.2", "mp.0", "frost.2"), spine=metal(BLUE, 2), metal_mat=metal(FROSTSTEEL, 3),
             ribbon=tone(["mp.1", "mp.2", "frost.1"], 1), left=ring_art("frost.0", "mp.2"), right=big_initial("mp.1"), lines=("frost.0", "mp.1"),
             sign=both(glyph(flake_, {"a": "frost.2", "b": "frost.1", "c": "holy.2"}, cell=0.62),
                       motes("holy.2", [(13.4, 6.4), (12.8, 10.2), (6.6, 5.4), (7.2, 11.0), (5.2, 8.6)])),
             emblem=boss(metal(FROSTSTEEL, 2), ice, 5),
             extra=lambda mm: [mm.add((8.9, -1.4 - 0.5 * (k % 2), z), (9.6, 0.1, z + 0.8), ice, name=f"icicle{k}") for k, z in enumerate((0.8, 3.0, 12.4, 14.4))])
    return m, "Band tome (tundra): choir book in blue hide, frost steel fittings, a snowflake turning over the page"


@reg("tome_mire", "tome", "b")
def tome_mire():
    def burnt(u, v):
        e = 0.12 + 0.05 * math.sin(v * 23) + 0.03 * math.sin(v * 51)
        if 1 - u < e:
            return "ash.1"
        if 1 - u < e + 0.05:
            return "fire.1"
        return None
    eye = ["..aaaaa..", ".abbbbba.", "abbcdcbba", "abbcdcbba", ".abbbbba.", "..aaaaa.."]
    m = tome("tome_mire", cover=ledge("ash.1", "ash.3", "ash.0", "fire.0"), spine=metal(SOOT, 2), metal_mat=metal(SOOT, 3),
             ribbon=lambda t: "fire.1" if t.edge_bottom else "ash.2", left=burnt, right=burnt, lines=("ash.2", "fire.0"),
             sign=both(glyph(eye, {"a": "fire.0", "b": "fire.2", "c": "fire.1", "d": "ink.0"}),
                       motes("fire.2", [(12.6, 6.6), (13.4, 8.8), (12.0, 10.6), (6.8, 6.2)])),
             emblem=boss(metal(SOOT, 3), flat("fire.2"), 11))
    return m, "Band tome (mire): scorched ledger whose pages still smoulder, a burning eye above them"


@reg("tome_deep", "tome", "b")
def tome_deep():
    def stars(u, v):
        for a, b in ((0.3, 0.3), (0.5, 0.2), (0.7, 0.36), (0.42, 0.5), (0.62, 0.62)):
            if abs(u - a) < 0.05 and abs(v - b) < 0.035:
                return "vio.5"
        return "vio.1" if v < 0.72 and 0.12 < u < 0.92 else None
    moon = ["..aaa...", ".aab....", "aab.....", "aab...c.", "aab.....", ".aab..a.", "..aaaa.."]
    m = tome("tome_deep", cover=ledge("vio.1", "vio.3", "vio.0", "vio.4"), spine=metal(VSTEEL, 2), metal_mat=metal(VSTEEL, 4),
             ribbon=tone(VLEATHER, 2), left=stars, right=stars, lines=("vio.3", "vio.2"),
             sign=both(glyph(moon, {"a": "vio.5", "b": "vio.4", "c": "cyan.5"}, cell=0.6), motes("vio.4", [(12.8, 9.6), (7.0, 5.6), (11.6, 5.2), (6.6, 10.8)])),
             emblem=boss(metal(VSTEEL, 3), flat("vio.4"), 10))
    return m, "Band tome (deep): book of the sunken sky, night painted over the pages, a crescent hanging above"


@reg("tome_belfry", "tome", "b")
def tome_belfry():
    def stave(u, v):
        for b in (0.2, 0.62):
            for k in range(4):
                if abs(v - b - 0.045 * k) < 0.012 and 0.08 < u < 0.92:
                    return "gold.2"
            for a, k in ((0.25, 1), (0.45, 3), (0.65, 0), (0.82, 2)):
                if abs(u - a) < 0.045 and abs(v - b - 0.045 * k + 0.01) < 0.028:
                    return "ink.1"
        return "parch.5" if 0.08 < u < 0.92 and 0.12 < v < 0.9 else None
    m = tome("tome_belfry", cover=ledge("ink.2", "ink.5", "ink.0", "gold.4"), spine=metal(LAC, 2), metal_mat=metal(GOLD, 4),
             ribbon=tone(SILK_RED, 2), left=stave, right=stave, lines=("gold.2", "hp.1"),
             sign=both(lambda mm: small_bell(mm, SY, 8.0, SX, 2.1, lambda t: "gold.5" if t.edge_left or t.d == "up" else ("gold.3" if t.u < 0.6 else "gold.2"), flat("hp.2"), "sign"),
                       motes("gold.5", [(12.6, 5.8), (12.6, 10.2), (8.4, 4.8), (8.4, 11.2)])),
             emblem=boss(metal(GOLD, 4), gem(RUBY, "hp.3")))
    return m, "Band tome (belfry): black hymnal with gold fittings open at a stave, a bell sounding above it"


@reg("tome_resonant", "tome", "b")
def tome_resonant():
    def halo(m):
        octagon_ring(m, SY, 8.0, 2.9, 0.5, metal(WGOLD, 4), x=SX + 0.3, xt=0.5, name="halo", emission=5)
        turned(m, SY, 8.0, 2.0, 2.0, 1.4, crystal, x=SX, name="heart", emission=12)
        turned(m, SY, 8.0, 1.0, 1.0, 1.8, flat("cyan.5"), x=SX, rot=0, name="heart_core", emission=14)
        for k, a in enumerate((25, 115, 205, 295)):
            z, y = 8 + 4.3 * math.sin(math.radians(a)), SY + 4.3 * math.cos(math.radians(a))
            turned(m, y, z, 0.9, 0.9, 0.7, crystal, x=SX, name=f"moon{k}", emission=9)
    m = tome("tome_resonant", cover=ledge("parch.4", "holy.2", "parch.2", "gold.5"), spine=metal(WGOLD, 2), metal_mat=metal(WGOLD, 3),
             ribbon=tone(CRYSTAL, 2), left=ring_art("cyan.3", "cyan.4"), right=ring_art("cyan.3", "cyan.4"), sign=halo, lines=("cyan.4", "gold.3"),
             emblem=boss(metal(WGOLD, 3), crystal, 10))
    return m, "Band tome (resonant): white codex in pale gold, a crystal heart ringed by its own echo"
