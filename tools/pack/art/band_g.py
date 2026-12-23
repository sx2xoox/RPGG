"""Band weapons, second drawing of the blades: greatsword, the sword of sword and shield, daggers.

What changed against band_a, and why (user feedback: "the design quality of the weapons falls short overall"):
  * a blade is no longer three straight planks. Its outline is a function (``shape``): plough share, saw, scimitar,
    grown ice, snapped executioner's blade, flame blade, bell-tower spire, shards hanging in the air
  * three layers follow that outline (edge, bevel, ridge), the front bevel lit and the back one shaded, so the
    blade reads as ground steel from the side the player sees it
  * daggers: one in each hand (``<id>_main`` / ``<id>_offhand`` as for the twin fans) instead of two tied end to end
One region = one smith: the same idea is cut to three sizes (GREAT, SWORD, DAGGER). -Z is the leading edge.
"""
from __future__ import annotations

import dataclasses
import math

from band_reg import *  # noqa: F401,F403
from band_reg import reg, DESIGNS
from band_e import turned, tube, drum, small_bell, LAC, BONE, SILK_RED
import hero_designs as HD

LIT = ["steel.1", "steel.2", "steel.3", "physical.2"]


@dataclasses.dataclass
class Frame:
    kind: str
    hw: float          # half width of the blade
    y0: float          # root and point of the blade
    y1: float
    gh: float          # half span of the guard
    g0: float          # foot of the grip
    r: float           # grip radius
    t: tuple           # thickness of edge / bevel / ridge
    hold: tuple
    q: float           # outline step

    @property
    def k(self):
        return self.gh / 6.4

    def y(self, v):
        return self.y0 + (self.y1 - self.y0) * v

    def v(self, y):
        return (y - self.y0) / (self.y1 - self.y0)


GREAT = Frame("great", 3.5, 1.0, 29.0, 6.4, -10.5, 0.9, (0.6, 1.3, 2.0), (8.0, -4.0, 8.0), 0.5)
SWORD = Frame("sword", 2.25, 1.0, 22.0, 4.0, -5.4, 0.8, (0.5, 1.0, 1.5), (8.0, -3.0, 8.0), 0.5)
DAGGER = Frame("dagger", 1.75, 0.8, 14.0, 2.9, -4.6, 0.75, (0.45, 0.9, 1.3), (8.0, -2.3, 8.0), 0.25)


@dataclasses.dataclass
class P:
    a: float           # 0 leading edge .. 1 back
    d: float           # distance to the nearer edge
    z: float           # offset from the hilt's axis
    y: float
    v: float           # 0 root .. 1 point
    lit: bool          # leading half
    t: object


def blade(m, F, shape, layers, name="blade", side="steel.3", emission=(0, 0, 0), step=0.5, inset=(0.0, 0.26, 0.6), v0=0.0, v1=1.0):
    """Blade along ``shape(v) -> (lo, hi)`` in half widths (None = gap). ``layers``: painters (P) -> colour, outermost first."""
    n = int((F.y1 - F.y0) / step)
    rows = []
    for i in range(n):
        v = (i + 0.5) / n
        s = shape(v) if v0 <= v < v1 else None
        rows.append((F.y0 + i * step, None if s is None else (s[0] * F.hw, s[1] * F.hw)))
    for L, paint in enumerate(layers):
        if paint is None:
            continue
        th, ins, runs = F.t[L], inset[L], []
        for j, (y, s) in enumerate(rows):
            if s is None:
                continue
            ahead = rows[min(n - 1, j + int(ins * F.hw / step * 1.3))][1]
            if ins and ahead is None:
                continue
            lo, hi = s[0] + ins * F.hw, s[1] - ins * F.hw
            if ins:
                lo, hi = max(lo, ahead[0] + ins * F.hw * 0.7), min(hi, ahead[1] - ins * F.hw * 0.7)
            lo, hi = round(lo / F.q) * F.q, round(hi / F.q) * F.q
            if hi - lo < (F.q if L else 0.5):
                if L:
                    continue
                hi = lo + 0.5
            if runs and runs[-1][1] == y and runs[-1][2:] == [lo, hi]:
                runs[-1][1] = y + step
            else:
                runs.append([y, y + step, lo, hi])

        def mat(t, paint=paint):
            if t.d not in ("east", "west"):
                return side
            v = F.v(t.y)
            s = shape(min(0.999, max(0.0, v))) or (-1, 1)
            lo, hi, z = s[0] * F.hw, s[1] * F.hw, t.z - 8
            a = (z - lo) / max(0.01, hi - lo)
            return paint(P(a, min(z - lo, hi - z), z, t.y, v, a < 0.5, t))
        for ya, yb, lo, hi in runs:
            m.add((8 - th / 2, ya, 8 + lo), (8 + th / 2, yb, 8 + hi), mat, name=f"{name}{L}_{ya:g}", emission=emission[L])


def ground(ramp, i=2):
    """Bevel: lit on the leading side, shaded on the back."""
    return lambda p: clamp(ramp, i + 1) if p.lit else clamp(ramp, i - 1)


def keen(front, back):
    return lambda p: front if p.lit else back


def grip(m, F, mat, collar, y1=0.0):
    r = F.r
    drum(m, F.g0, (F.g0 + y1) / 2, r + 0.08, mat, "grip_low")
    drum(m, (F.g0 + y1) / 2, y1, r - 0.04, mat, "grip_top")
    drum(m, F.g0 - 0.5, F.g0, r + 0.35, collar, "ferrule_low")
    drum(m, F.g0 - 1.5, F.g0 - 0.5, r * 0.7, collar, "neck")
    if F.kind == "great":
        ym = (F.g0 + y1) / 2
        drum(m, ym - 0.4, ym + 0.4, r + 0.3, collar, "grip_ring")


def quillons(m, F, pts, t0, t1, mat, xt=1.5, name="quillon", tip=None, sides=(-1, 1)):
    """Both arms of a guard: pts = [(out, up)] in guard half spans."""
    for sg in sides:
        P2 = catmull([(8 + sg * a * F.gh, F.y0 - 0.5 + b * F.gh) for a, b in pts], step=1.5 * max(0.6, F.k))
        n = len(P2) - 1
        for i, (a, b) in enumerate(zip(P2, P2[1:])):
            th = (t0 + (t1 - t0) * i / max(1, n - 1)) * max(0.55, F.k)
            seg(m, a, b, th, mat, xt=max(0.7, th * xt), over=0.2, name=f"{name}{sg}{i}")
        if tip:
            tip(m, P2[-1], sg)


def block(m, F, mat, w=2.0, h0=-0.8, h1=0.9, x=1.45):
    k = max(0.6, F.k)
    m.add((8 - x * (0.75 + 0.25 * k), F.y0 - 0.5 + h0 * k, 8 - w * k), (8 + x * (0.75 + 0.25 * k), F.y0 - 0.3 + h1 * k, 8 + w * k), mat, name="guard")


def poly(points):
    """Outline through (v, half width) or (v, lo, hi) points, straight between them."""
    pts = [(p[0], -p[1], p[1]) if len(p) == 2 else p for p in points]

    def f(v):
        for a, b in zip(pts, pts[1:]):
            if a[0] <= v <= b[0]:
                k = (v - a[0]) / max(1e-6, b[0] - a[0])
                return a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k
        return pts[-1][1:]
    return f


SMITHS = {}


def smith(region, note):
    def deco(fn):
        SMITHS[region] = (fn, note)
        return fn
    return deco


# ============================================================================ the smiths
@smith("fields", "beaten from a plough share: brass ear of wheat let into the steel, ash quillons, red rag")
def s_fields(m, F):
    shape = poly([(0, 0.72), (0.09, 0.72), (0.13, 1.02), (0.5, 0.92), (0.8, 0.98), (1, 0.0)])

    def ear(p):
        if 0.17 < p.v < 0.66:
            if abs(p.z) < 0.27:
                return "gold.3"
            k = (p.y - abs(p.z) * 0.9) % 2.0
            if p.v > 0.36 and k < 1.05 and abs(p.z) < 1.05:
                return "gold.5" if k < 0.5 else "gold.4"
        return "steel.2" if p.lit else "steel.1"

    def bevel(p):
        if p.v < 0.12:
            return "steel.1"
        dent = (int(p.y * 0.8) * 7 + int((p.z + 9) * 1.1) * 5) % 9 == 0          # hammer marks
        return ("steel.3" if not dent else "steel.2") if p.lit else ("steel.1" if not dent else "steel.2")
    blade(m, F, shape, (keen("physical.2", "steel.2"), bevel, ear))
    quillons(m, F, [(0.2, 0), (0.62, 0.02), (1.0, -0.1)], 1.8, 1.4, grain(ASHWOOD, 2, axis="z"), xt=1.25,
             tip=lambda mm, e, sg: turned(mm, e[1], e[0], 1.7 * max(.6, F.k), 1.7 * max(.6, F.k), 2.2 * max(.6, F.k), metal(IRON, 3), rot=0, name=f"cap{sg}"))
    block(m, F, metal(IRON, 2), w=1.7)
    turned(m, F.y0 - 0.4, 8, 1.4 * F.k + .3, 1.4 * F.k + .3, 3.1 * (0.6 + 0.4 * F.k), flat("gold.4"), name="stud")
    grip(m, F, wrap(TAN, 2, pitch=1.0, lean=0.7), metal(IRON, 3))
    turned(m, F.g0 - 1.6 * (.5 + .5 * F.k), 8, 2.6 * (.5 + .5 * F.k), 2.6 * (.5 + .5 * F.k), 1.9, metal(IRON, 2), name="pommel")
    turned(m, F.g0 - 1.6 * (.5 + .5 * F.k), 8, 1.1, 1.1, 2.2, flat("gold.4"), name="pommel_rivet")
    z = 8 + F.gh * 0.55
    turned(m, F.y0 - 0.5, z, 1.1, 2.3 * max(.6, F.k), 2.6 * max(.65, F.k), flat("hp.1"), rot=0, name="rag")
    seg(m, (z, F.y0 - 1.2), (z + 0.7, F.y0 - 1.2 - 3.0 * F.k), 0.9 * max(.7, F.k), lambda t: "hp.2" if t.c else "hp.1", xt=0.35, name="rag_a")


@smith("rustwood", "mill saw riveted to a rail: raked teeth, rust in the plate, a cog for a guard")
def s_rustwood(m, F):
    teeth = round((F.y1 - F.y0) * 0.72 / 2.4)

    def shape(v):
        s = ((v - 0.1) / 0.76 * teeth) % 1.0
        lo = -0.78 - (0.34 * (1 - s) if 0.1 < v < 0.86 else 0)
        if v < 0.1:
            return -0.72, 0.72
        if v > 0.86:
            return lo + (v - 0.86) / 0.14 * 1.6, 0.86
        return lo, 0.86

    def plate(p):
        if p.v < 0.09:
            return "ink.4"
        for vy, z0, r in ((0.2, 0.35, 1.5), (0.44, -0.2, 1.1), (0.6, 0.45, 1.6), (0.8, 0.0, 1.0)):
            d = math.hypot((p.v - vy) * (F.y1 - F.y0), p.z - z0 * F.hw) / max(0.55, F.k)
            if d < r * 0.6:
                return "rust.1"
            if d < r:
                return "rust.3" if p.z < z0 * F.hw else "rust.2"
        return "steel.2" if p.lit else "steel.1"

    def rail(p):
        k = (p.y - F.y0) % (3.2 * max(.7, F.k))
        if k < 1.0 and abs(p.z - 0.1) < 0.55:
            return "gold.4" if k < 0.5 else "bronze.2"
        return "ink.5" if p.lit else "ink.3"
    blade(m, F, shape, (lambda p: "physical.2" if p.a < 0.18 else ("steel.3" if p.a < 0.3 else "rust.2"), plate, rail), inset=(0, 0.3, 0.62))
    gear(m, F.y0 - 0.6, 8.0, 2.9 * max(.62, F.k), metal(RUST, 2), xt=2.4 * max(.65, F.k), teeth=8, name="cog")
    turned(m, F.y0 - 0.6, 8, 1.8 * max(.6, F.k), 1.8 * max(.6, F.k), 3.0 * max(.65, F.k), metal(BRASSY, 3), name="axle")
    quillons(m, F, [(0.35, 0), (0.7, 0.0), (0.98, 0.0)], 1.2, 1.2, tube(["ink.3", "steel.1", "steel.2", "steel.3"], 1), xt=1.1,
             tip=lambda mm, e, sg: turned(mm, e[1], e[0], 1.5 * max(.6, F.k), 2.0 * max(.6, F.k), 2.0 * max(.6, F.k), metal(BRASSY, 2), rot=0, name=f"nut{sg}"))
    grip(m, F, wrap(DARKLEATHER, 2, pitch=1.2, lean=0.5), metal(RUST, 2))
    gear(m, F.g0 - 1.5, 8.0, 1.5 * (.4 + .6 * F.k), metal(RUST, 3), xt=1.4, teeth=6, name="pommel")


BRASSY = ["bronze.0", "bronze.1", "bronze.2", "bronze.3", "gold.5"]


@smith("dunes", "sun scimitar: gold body, a river of sea glass down it, sun disc and rays at the guard")
def s_dunes(m, F):
    def shape(v):
        c = 0.95 * v * v
        w = 0.62 + 0.5 * math.sin(min(1, v / 0.68) * math.pi / 2)
        if v > 0.68:
            w = 1.12 * math.sqrt(max(0, 1 - ((v - 0.68) / 0.32) ** 1.7))
        return c - w, c + w * 0.62 + (0.12 if 0.6 < v < 0.72 else 0)

    def gold(p):
        if abs((p.y + p.z * 0.6) % 6.5) < 0.6 and p.v > 0.12:
            return "gold.5"
        return "gold.4" if p.lit else "gold.2"

    def glass(p):
        w = (p.y * 0.9 + p.z * 1.6) % 5.0
        return "holy.2" if w < 0.5 else ("cyan.5" if w < 1.3 else ("cyan.4" if p.lit else "cyan.3"))
    blade(m, F, shape, (keen("holy.2", "gold.3"), gold, glass), side="gold.4", emission=(0, 0, 5), inset=(0, 0.24, 0.52))
    for k in range(-3, 4):
        a = math.radians(k * 32)
        R = F.gh * (0.98 if k % 2 == 0 else 0.7)
        if k in (0, -1, 1) and F.kind != "great":
            continue
        cy = F.y0 - 0.6
        seg(m, (8 + math.sin(a) * F.gh * 0.25, cy + math.cos(a) * F.gh * 0.25), (8 + math.sin(a) * R, cy + math.cos(a) * R * (0.55 if abs(k) < 2 else 0.8)),
            1.2 * max(.6, F.k), metal(GOLD, 3 if k % 2 == 0 else 2), xt=1.4 * max(.6, F.k), over=0.1, name=f"ray{k}")
    turned(m, F.y0 - 0.6, 8, 3.6 * max(.62, F.k), 3.6 * max(.62, F.k), 2.5 * max(.65, F.k), metal(GOLD, 4), rot=0, name="sun")
    turned(m, F.y0 - 0.6, 8, 3.4 * max(.62, F.k), 3.4 * max(.62, F.k), 2.4 * max(.65, F.k), metal(GOLD, 3), name="sun_b")
    turned(m, F.y0 - 0.6, 8, 1.7 * max(.62, F.k), 1.7 * max(.62, F.k), 3.0 * max(.65, F.k), gem(AMBER, "holy.2"), name="sun_core", emission=6)
    grip(m, F, wrap(SAND, 2, pitch=0.9, lean=0.6), metal(GOLD, 3))
    turned(m, F.g0 - 1.5, 8, 1.9 * (.5 + .5 * F.k), 1.9 * (.5 + .5 * F.k), 1.7, crystal, name="pommel", emission=5)
    seg(m, (8.4, F.g0 - 1.8), (9.2, F.g0 - 1.8 - 3.0 * max(.6, F.k)), 0.8, lambda t: "hp.2" if t.c else "legendary.1", xt=0.4, name="tassel")


@smith("tundra", "ice that grew round a rune-cut core, held in the antlers of a snow stag")
def s_tundra(m, F):
    shape = poly([(0, -.6, .6), (0.1, -.75, .7), (0.2, -1.12, .74), (0.27, -.82, .8), (0.4, -.98, 1.16), (0.47, -1.02, .84), (0.6, -1.2, .9),
                  (0.67, -.86, .94), (0.76, -.88, 1.08), (0.83, -.74, .72), (1, 0.06, .1)])

    def facet(p):
        k = (p.y * 0.42 + p.z * (0.9 if p.lit else -0.9)) % 3.0
        if k < 0.32:
            return "holy.2"
        return ("frost.2" if k < 1.7 else "frost.1") if p.lit else ("frost.1" if k < 1.9 else "frost.0")

    def core(p):
        r = (p.y - F.y0) % (3.4 * max(.75, F.k))
        for y0, z0, y1, z1 in ((0.3, -.35, 2.0, -.35), (1.2, -.35, 1.9, .45), (0.6, .45, 1.2, -.3)):
            L = math.dist((y0, z0), (y1, z1))
            u = max(0, min(1, ((r - y0) * (y1 - y0) + (p.z - z0) * (z1 - z0)) / L ** 2))
            if math.dist((r, p.z), (y0 + (y1 - y0) * u, z0 + (z1 - z0) * u)) < 0.3 and p.v > 0.06:
                return "holy.2"
        return "mp.2" if p.lit else "mp.1"
    blade(m, F, shape, (keen("holy.2", "frost.2"), facet, core), side="frost.2", emission=(3, 0, 5), inset=(0, 0.24, 0.58))
    bone = tube(BONE, 2)
    quillons(m, F, [(0.15, 0), (0.5, -0.08), (0.88, 0.1), (1.0, 0.55)], 1.7, 0.8, bone, xt=1.2, name="antler")
    for sg in (-1, 1):
        for a, b, c, d in ((0.52, -0.05, 0.56, 0.42), (0.84, 0.08, 1.12, -0.08)):
            seg(m, (8 + sg * a * F.gh, F.y0 - .5 + b * F.gh), (8 + sg * c * F.gh, F.y0 - .5 + d * F.gh), 0.9 * max(.6, F.k), bone, xt=0.9 * max(.6, F.k), name=f"tine{sg}{a}")
    block(m, F, metal(FROSTSTEEL, 2), w=1.5)
    turned(m, F.y0 - 0.4, 8, 1.8 * max(.62, F.k), 1.8 * max(.62, F.k), 3.4 * max(.65, F.k), ice, name="stone", emission=5)
    grip(m, F, wrap(BLUE, 2, pitch=0.9, lean=0.6), metal(FROSTSTEEL, 2))
    turned(m, F.g0 - 1.7, 8, 2.1 * (.5 + .5 * F.k), 2.1 * (.5 + .5 * F.k), 1.7, ice, name="pommel", emission=4)
    turned(m, F.g0 - 2.9, 8, 1.1, 1.1, 1.0, flat("holy.2"), name="pommel_tip", emission=4)


@smith("mire", "executioner's blade that broke in the fire: fresh cracks still burn through the soot")
def s_mire(m, F):
    base = poly([(0, -.8, .8), (0.1, -1.05, .9), (0.84, -1.05, .95), (0.841, -1.05, .95), (1, -.95, -.5)])

    def shape(v):
        lo, hi = base(v)
        for vv, w, dep in ((0.3, 0.03, 0.3), (0.62, 0.045, 0.42), (0.74, 0.02, 0.22)):
            if abs(v - vv) < w:
                hi -= dep * (1 - abs(v - vv) / w)
        for vv, w, dep in ((0.48, 0.03, 0.26),):
            if abs(v - vv) < w:
                lo += dep * (1 - abs(v - vv) / w)
        if v > 0.84:
            hi += 0.16 * math.sin(v * 160)
        return lo, hi
    W = F.hw

    def crack(p):
        z = p.z / W
        main = 0.1 + 0.34 * math.sin(p.v * 14) * (0.4 + p.v)
        d = abs(z - main)
        for v0, sg in ((0.24, -1), (0.42, 1), (0.6, -1), (0.76, 1)):
            if 0 < p.v - v0 < 0.12:
                c0 = 0.1 + 0.34 * math.sin(v0 * 14) * (0.4 + v0)
                d = min(d, abs(z - c0 - sg * (p.v - v0) * 5.5))
        return d * W

    def soot(p):
        d = crack(p)
        if p.v > 0.05 and d < 0.3:
            return "fire.2"
        if p.v > 0.05 and d < 0.8:
            return "fire.0"
        return "ash.3" if p.lit else "ash.1"
    blade(m, F, shape, (lambda p: "ash.4" if p.a < 0.2 else ("fire.1" if p.v > 0.82 and p.a > 0.75 else "ash.2"), soot, None), side="ash.3", emission=(0, 6, 0), inset=(0, 0.22, 0.6))
    iron = metal(SOOT, 3)
    quillons(m, F, [(0.2, 0), (0.6, 0.05), (0.95, -0.28)], 2.0, 1.0, iron, xt=1.2, name="claw",
             tip=lambda mm, e, sg: seg(mm, e, (e[0] + sg * 0.2, e[1] - 1.5 * max(.6, F.k)), 0.7 * max(.7, F.k), flat("fire.1"), xt=0.6, name=f"ember{sg}", emission=11))
    block(m, F, iron, w=2.1)
    for z in (-1.0, 1.0):
        seg(m, (8 + z * 1.6 * F.k, F.y0), (8 + z * 2.6 * F.k, F.y0 + 2.8 * F.k), 0.9 * max(.6, F.k), iron, xt=1.5 * max(.6, F.k), name=f"thorn{z}")
    turned(m, F.y0 - 0.4, 8, 1.5 * max(.62, F.k), 1.5 * max(.62, F.k), 3.3 * max(.65, F.k), flat("fire.2"), name="coal", emission=12)
    grip(m, F, wrap(["ink.1", "ink.3", "ash.2", "ash.3"], 1, pitch=1.1, lean=0.9), iron)
    turned(m, F.g0 - 1.6, 8, 2.2 * (.5 + .5 * F.k), 2.2 * (.5 + .5 * F.k), 1.9, iron, name="pommel")
    turned(m, F.g0 - 1.6, 8, 1.0, 1.0, 2.2, flat("fire.1"), name="pommel_coal", emission=10)


@smith("deep", "flame blade that swims: both edges wave together, an eye opens at its root, squid arms for a guard")
def s_deep(m, F):
    turns = 3.4 if F.kind == "great" else (3.0 if F.kind == "sword" else 2.2)

    def mid(v):
        return 0.24 * math.sin(v * math.pi * 2 * turns) * min(1, v * 6)

    def shape(v):
        w = 0.82 if v < 0.72 else 0.82 * (1 - ((v - 0.72) / 0.28) ** 1.4)
        w += 0.22 * max(0, 1 - v / 0.14)
        return mid(v) - w, mid(v) + w

    def skin(p):
        k = (p.y * 1.0 + abs(p.z) * 0.8) % 3.0
        return ("vio.3" if k > 0.5 else "vio.4") if p.lit else ("vio.1" if k > 0.5 else "vio.2")

    def vein(p):
        z = p.z - mid(max(0, min(1, p.v))) * F.hw
        return "vio.5" if abs(z) < 0.3 else ("vio.4" if p.lit else "vio.3")
    blade(m, F, shape, (keen("vio.5", "vio.4"), skin, vein), side="vio.4", emission=(4, 0, 9), inset=(0, 0.24, 0.6))
    arm = tube(["vio.0", "vio.1", "vio.2", "vio.3"], 2)
    quillons(m, F, [(0.15, 0), (0.55, -0.12), (0.95, 0.06), (0.92, 0.36), (0.66, 0.32)], 2.0, 0.8, arm, xt=1.1, name="arm")
    if F.kind != "dagger":
        quillons(m, F, [(0.12, -0.1), (0.36, -0.3), (0.62, -0.34), (0.7, -0.18)], 1.4, 0.6, arm, xt=1.0, name="feeler")
    for sg in (-1, 1):
        for a, b in ((0.35, -0.1), (0.62, -0.08), (0.86, 0.02)):
            turned(m, F.y0 - .5 + b * F.gh, 8 + sg * a * F.gh, 0.7, 0.7, 2.4 * max(.6, F.k), flat("vio.5"), name=f"sucker{sg}{a}", emission=8)
    turned(m, F.y0 + 0.6 * F.k, 8, 3.8 * max(.62, F.k), 3.8 * max(.62, F.k), 2.4 * max(.65, F.k), metal(VSTEEL, 3), name="lid")
    turned(m, F.y0 + 0.6 * F.k, 8, 2.6 * max(.62, F.k), 2.6 * max(.62, F.k), 2.7 * max(.65, F.k), flat("vio.5"), name="eye", emission=11)
    m.add((8 - 1.5 * max(.65, F.k), F.y0 - 0.6 * F.k, 7.72), (8 + 1.5 * max(.65, F.k), F.y0 + 1.8 * F.k, 8.28), flat("ink.0"), name="pupil")
    grip(m, F, wrap(VLEATHER, 1, pitch=0.9, lean=0.7), metal(VSTEEL, 3))
    turned(m, F.g0 - 1.6, 8, 2.1 * (.5 + .5 * F.k), 2.1 * (.5 + .5 * F.k), 1.8, gem(["vio.1", "vio.2", "vio.3", "vio.4"], "vio.5"), name="pommel", emission=5)


@smith("belfry", "bell-tower spire: long tapering steel with a gold stave let into black enamel, a bell for a hand guard")
def s_belfry(m, F):
    shape = poly([(0, 0.95), (0.05, 1.12), (0.1, 0.98), (0.9, 0.52), (1, 0.0)])

    def stave(p):
        if p.v > 0.8 or p.v < 0.04:
            return "gold.4"
        w = F.hw * 0.42 * (1 - p.v * 0.5)
        if abs(abs(p.z) - w) < 0.27:
            return "gold.4" if p.lit else "gold.3"
        k = int((p.y - F.y0) / (2.7 * max(.7, F.k)))
        yy = (p.y - F.y0) % (2.7 * max(.7, F.k))
        z0 = (-0.45, 0.3, 0.0, 0.45, -0.2)[k % 5] * w
        if math.hypot(yy - 0.7, p.z - z0) < 0.52 or (abs(p.z - z0 - 0.4) < 0.26 and 0.7 < yy < 2.1):
            return "gold.5"
        return "ink.1"
    blade(m, F, shape, (keen("physical.2", "steel.2"), ground(["steel.1", "steel.2", "steel.3", "holy.2"], 1), stave), inset=(0, 0.2, 0.42))
    k = max(.62, F.k)
    # the bell: crown at the blade, its lip open over the hand
    top = F.y0 + 0.9 * k
    for i, (a, b, r) in enumerate(((0.0, 0.9, 1.3), (0.9, 2.0, 1.9), (2.0, 2.7, 2.5))):
        drum(m, top - b * k, top - a * k, r * k, metal(GOLD, 3 if i < 2 else 4), f"bell{i}")
    quillons(m, F, [(0.3, 0.02), (0.65, 0.12), (1.0, 0.0)], 1.4, 1.1, metal(GOLD, 3), xt=1.2, name="arm",
             tip=lambda mm, e, sg: small_bell(mm, e[1] - 1.6 * k, e[0], 8.0, 1.25 * k, metal(GOLD, 4), flat("hp.2"), f"chime{sg}"))
    grip(m, F, overlay(metal(LAC, 2), when(lambda t: t.side and int(t.y * 2) % 5 == 0, flat("gold.3"))), metal(GOLD, 4), y1=F.y0 - 1.6 * k)
    turned(m, F.g0 - 1.6, 8, 2.1 * (.5 + .5 * F.k), 2.1 * (.5 + .5 * F.k), 1.7, metal(GOLD, 4), name="pommel")
    turned(m, F.g0 - 1.6, 8, 1.2, 1.2, 2.0, gem(RUBY, "hp.3"), name="pommel_ruby")
    seg(m, (7.6, F.g0 - 2.4), (6.8, F.g0 - 2.0 - 3.0 * k), 0.8, tone(SILK_RED, 2), xt=0.4, name="ribbon")


@smith("resonant", "a blade of song: crystal shards that never touch, strung on a thread of light inside a white-gold halo")
def s_resonant(m, F):
    cuts = (0.27, 0.52, 0.75)

    def shape(v):
        lo = 0.0
        for i, c in enumerate(cuts + (1.0,)):
            if v < c:
                u = (v - lo) / (c - lo)
                w = (0.98, 1.08, 0.94, 0.8)[i]
                g = 0.035 if i else 0.0
                if v < lo + g:
                    return None
                if i == 3:
                    return -w * (1 - u) ** 0.8, w * (1 - u) ** 0.8
                return -w * (0.72 + 0.28 * min(1, u * 2.2)) * (1 if u < 0.7 else 1 - (u - 0.7) * 1.5), w * (0.5 + 0.5 * min(1, u * 1.5)) * (1 if u < 0.85 else 1 - (u - 0.85) * 2.4)
            lo = c
        return None

    def facet(p):
        k = (p.y * 0.55 - p.z * 0.8) % 4.2
        if k < 0.45:
            return "holy.2"
        return ("cyan.5" if k < 1.8 else "cyan.4") if p.lit else ("cyan.4" if k < 1.6 else "cyan.3")
    blade(m, F, shape, (keen("holy.2", "cyan.5"), facet, lambda p: "holy.2" if abs(p.z) < 0.3 else "cyan.5"), side="cyan.5", emission=(6, 4, 11), inset=(0, 0.26, 0.66))
    m.add((7.75, F.y0, 7.75), (8.25, F.y(0.8), 8.25), flat("holy.2"), name="thread", emission=14)
    k = max(.62, F.k)
    octagon_ring(m, F.y0 + 0.2 * k, 8.0, 3.7 * k, 0.8 * k, metal(WGOLD, 3), xt=1.3 * k, name="halo", emission=3)
    for sg in (-1, 1):
        for j, (a, b, c, d) in enumerate(((0.55, 0.02, 1.0, 0.36), (0.55, -0.1, 0.96, 0.02), (0.5, -0.22, 0.8, -0.26))):
            if j == 2 and F.kind == "dagger":
                continue
            seg(m, (8 + sg * a * F.gh, F.y0 + b * F.gh), (8 + sg * c * F.gh, F.y0 + d * F.gh), (1.2 - 0.2 * j) * k, metal(WGOLD, 3), xt=0.8 * k, name=f"wing{sg}{j}")
    turned(m, F.y0 + 0.2 * k, 8, 2.4 * k, 2.4 * k, 2.2 * k, crystal, name="heart", emission=10)
    grip(m, F, wrap(CREAM, 1, pitch=0.9, lean=0.6), metal(WGOLD, 3), y1=-0.6)
    turned(m, F.g0 - 2.2, 8, 2.0 * (.5 + .5 * F.k), 2.0 * (.5 + .5 * F.k), 1.6, crystal, name="pommel", emission=8)


def s_bellwarden(m, F):
    """Set: the oath blade - bright steel round a teal enamel field, the shoulders of a bronze bell for a guard."""
    shape = poly([(0, 0.8), (0.07, 0.8), (0.1, 1.0), (0.82, 0.86), (1, 0.0)])

    def oath(p):
        w = F.hw * 0.4
        if p.v > 0.72 or p.v < 0.05 or abs(abs(p.z) - w) < 0.27:
            return "gold.4"
        k = (p.y - F.y0) % 4.6
        if abs(p.z) + abs(k - 2.3) * 0.7 < 0.85:
            return "set.3"
        return "set.2" if p.lit else "set.1"
    blade(m, F, shape, (keen("physical.2", "steel.2"), ground(["steel.1", "steel.2", "steel.3", "holy.2"], 1), oath), inset=(0, 0.22, 0.46))
    quillons(m, F, [(0.15, 0.08), (0.5, 0.06), (0.86, -0.12), (1.0, -0.42)], 2.0, 1.4, metal(BRONZE, 3), xt=1.25, name="shoulder",
             tip=lambda mm, e, sg: turned(mm, e[1] - 0.3, e[0], 2.6, 0.9, 2.4, metal(GOLD, 3), rot=0, name=f"lip{sg}"))
    block(m, F, metal(BRONZE, 2), w=2.0)
    turned(m, F.y0 - 0.4, 8, 1.9, 1.9, 3.5, gem(SETC, "set.3"), name="guard_gem", emission=5)
    small_bell(m, F.y0 - 4.4, 8 - F.gh * 0.62, 8.0, 1.3, metal(BRONZE, 3), flat("set.3"), "oath_bell")
    m.add((7.85, F.y0 - 3.3, 7.85 - F.gh * 0.62), (8.15, F.y0 - 0.8, 8.15 - F.gh * 0.62), flat("gold.3"), name="link")
    grip(m, F, wrap(SETC, 1, pitch=1.0, lean=0.6), metal(GOLD, 3))
    octagon_ring(m, F.g0 - 2.4, 8.0, 1.9, 0.6, metal(GOLD, 3), xt=1.2, name="pommel_ring")
    turned(m, F.g0 - 2.4, 8, 1.4, 1.4, 1.5, gem(SETC, "set.3"), name="pommel_gem", emission=4)


# ============================================================================ registration
def _great(region):
    fn, note = SMITHS[region]

    def build():
        m = HModel(f"greatsword_{region}")
        fn(m, GREAT)
        m.hold = GREAT.hold
        return m, f"Band greatsword ({region}): {note}"
    return build


def _shields():
    """The shields of band_a / hero_designs are kept; only the sword beside them is new."""
    out = {r: DESIGNS[f"sword_shield_{r}"]["fn"] for r in SMITHS if f"sword_shield_{r}" in DESIGNS}
    out["tundra"] = HD.DESIGNS["sword_shield_tundra"]
    return out


_OLD = _shields()


def _sword(region):
    fn, note = SMITHS[region]

    def build():
        m = HModel(f"sword_shield_{region}")
        fn(m, SWORD)
        old = _OLD[region]()[0]
        m.boxes += [b for b in old.boxes if b.frm[0] >= 9.0 or "strap" in b.name or "buckle" in b.name]
        m.hold = SWORD.hold
        return m, f"Band sword and shield ({region}): {note}"
    return build


def moved(src, dst, dz, dx=0.0, dy=0.0):
    """Copy of ``src``'s parts beside the axis; their paint still reads the place they were drawn at."""
    for b in src.boxes:
        rot = b.rot and (b.rot[0], b.rot[1], (b.rot[2][0] + dx, b.rot[2][1] + dy, b.rot[2][2] + dz))

        def mat(t, b=b):
            return b.mat(dataclasses.replace(t, x=t.x - dx, y=t.y - dy, z=t.z - dz, box=b))
        dst.add((b.frm[0] + dx, b.frm[1] + dy, b.frm[2] + dz), (b.to[0] + dx, b.to[1] + dy, b.to[2] + dz), mat, rot=rot, emission=b.emission,
                shade=b.shade, name=b.name)


def daggers_of(ident, main, note, second=None, batch="a", icon=None):
    """Registers a pair: ``main`` (and ``second``) build(m) -> one upright dagger on the DAGGER frame."""
    def one(fn, suffix):
        def build():
            m = HModel(ident + suffix)
            fn(m)
            m.hold = DAGGER.hold
            return m
        return build

    def pair():
        m = HModel(ident)
        moved(one(main, "")(), m, -3.2)
        moved(one(second or main, "")(), m, 3.2, dx=0.6)
        m.hold = DAGGER.hold
        return m, f"Daggers: {note}, one in each hand"
    reg(ident, "daggers", batch, icon=icon)(pair)
    DESIGNS[ident]["single"] = one(main, "_main")
    if second:
        DESIGNS[ident]["second"] = one(second, "_second")


for _r, (_fn, _note) in SMITHS.items():
    reg(f"greatsword_{_r}", "greatsword", "a")(_great(_r))
    reg(f"sword_shield_{_r}", "sword_shield", "a")(_sword(_r))
    daggers_of(f"daggers_{_r}", lambda m, f=_fn: f(m, DAGGER), f"({_r}) {_note}")


@reg("bellwarden_oath_weapon", "greatsword", "a")
def bellwarden_oath_weapon():
    m = HModel("bellwarden_oath_weapon")
    s_bellwarden(m, GREAT)
    m.hold = GREAT.hold
    return m, "Set greatsword (bellwarden oath): teal enamel field in bright steel, bronze bell shoulders, small bell, ring pommel"
