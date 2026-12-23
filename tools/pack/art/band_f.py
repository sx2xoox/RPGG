"""Bows, second drawing (first one: band_a.py). One engine - smooth tapering limbs with a lit back and a dark belly,
a swelling riser with a waist for the hand, a string that lies on the limb where a recurve touches it - and a
different silhouette per region: hunting recurve, leaf-spring bow with cams, horn bow, antlers, briar, curling
arms, lyre, wings."""
from __future__ import annotations

import math

from band_reg import *  # noqa: F401,F403
from band_reg import reg
from band_a import bp, BOW_HOLD
from band_e import tube, across, small_bell, LAC, BONE, SILK_RED

PULL = {None: 0.0, 0: 3.4, 1: 5.4, 2: 7.4}
BEND = {None: 0.0, 0: 0.5, 1: 0.8, 2: 1.1}


def limb_line(profile, sg, pull, step=1.0):
    L = profile[-1][0]
    f = BEND[pull]
    out = []
    for s, n in profile:
        k = max(0.0, (s - L * 0.3) / (L * 0.7))
        out.append((sg * (s - f * 0.55 * k), n - f * 1.9 * k ** 1.25))
    return catmull(out, step=step)


def rod(m, pts, t0, t1, z0, z1, mat, name, off=0.0, over=0.3, emission=0, z=8.0, ease=1.0):
    """Tapering bar along pts (s, n), moved ``off`` (fraction of its thickness) toward the back (+n)."""
    n = len(pts) - 1
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        k = (i / max(1, n - 1)) ** ease
        th = t0 + (t1 - t0) * k
        ds, dn = b[0] - a[0], b[1] - a[1]
        L = math.hypot(ds, dn) or 1
        # normal on the +n side
        ns, nn = -dn / L, ds / L
        if nn < 0:
            ns, nn = -ns, -nn
        o = off(k) if callable(off) else off
        mm = mat(i, n) if getattr(mat, "per", False) else mat
        if mm is None:
            continue
        seg_xy(m, bp(a[0] + ns * o, a[1] + nn * o), bp(b[0] + ns * o, b[1] + nn * o), th, mm, z=z, zt=z0 + (z1 - z0) * k,
               over=over, name=f"{name}{i}", emission=emission)


def per(f):
    f.per = True
    return f


def spot(m, s, n, w, d, mat, name, rot=45, emission=0, z=8.0):
    x, y = bp(s, n)
    m.add((x - w / 2, y - w / 2, z - d / 2), (x + w / 2, y + w / 2, z + d / 2), mat, rot=("z", rot, (x, y, z)) if rot else None,
          name=name, emission=emission)


def riser(m, mat, grip, *, half=3.4, waist=1.5, swell=2.3, end=1.5, depth=1.9, n0=5.0, trim=None, bend=0.0):
    k_ = 9
    pts = [(-half + 2 * half * i / k_, n0 - bend * ((-1 + 2 * i / k_) ** 2)) for i in range(k_ + 1)]
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        u = abs((a[0] + b[0]) / 2) / half
        th = waist + (swell - waist) * max(0.0, 1 - abs(u - 0.55) / 0.4) if u < 0.95 else end
        if u > 0.75:
            th = end + (swell - end) * (1 - u) / 0.25
        hand = u < 0.36
        seg_xy(m, bp(*a), bp(*b), waist if hand else th, grip if hand else mat, z=8.0, zt=depth + (0.25 if hand else 0), over=0.12, name=f"riser{i}")
    if trim:
        for s in (-half * 0.4, half * 0.4):
            seg_xy(m, bp(s - 0.25, n0), bp(s + 0.25, n0), waist + 0.6, trim, z=8.0, zt=depth + 0.6, over=0, name=f"trim{s:.0f}")


def string_on(m, limbs, pull, col, emission=0, w=0.3, inset=0.5, double=0.0):
    """String: lies on the belly from the nock to where the limb is nearest the archer, then runs free."""
    ends = {}
    for sg in (1, -1):
        pts = limbs[sg]
        j = min(range(len(pts) // 2, len(pts)), key=lambda i: pts[i][1])
        ends[sg] = (pts[j][0], pts[j][1] - inset)
        for i in range(j, len(pts) - 1):
            seg_xy(m, bp(pts[i][0], pts[i][1] - inset * 0.8), bp(pts[i + 1][0], pts[i + 1][1] - inset * 0.8 * (1 - (i + 1 - j) / (len(pts) - j))), w, flat(col),
                   z=8.0, zt=w, over=0.05, name=f"string_wrap{sg}{i}", emission=emission)
    base = min(ends[1][1], ends[-1][1])
    mid = (0.0, base - PULL[pull] * 0.98)
    for dz in ((-double, double) if double else (0.0,)):
        for sg in (1, -1):
            seg_xy(m, bp(*ends[sg]), bp(*mid), w, flat(col), z=8.0 + dz, zt=w, over=0.05, name=f"string{sg}{dz}", emission=emission)
    if pull is None:
        seg_xy(m, bp(-0.7, base), bp(0.7, base), w + 0.18, flat("ink.4"), z=8.0, zt=w + 0.18, over=0, name="serving")
    return mid


def arrow_on(m, mid, shaft, head, fletch, n0=5.0, glow=0):
    tip = n0 + 5.4
    seg_xy(m, bp(0, mid[1]), bp(0, tip), 0.45, flat(shaft), z=8.0, zt=0.45, over=0, name="arrow")
    spot(m, 0, tip + 0.3, 1.25, 0.5, flat(head), "arrow_head", emission=glow)
    seg_xy(m, bp(0, tip + 0.2), bp(0, tip + 1.8), 0.55, flat(head), z=8.0, zt=0.4, over=0, name="arrow_point", emission=glow)
    seg_xy(m, bp(0, mid[1] + 0.5), bp(0, mid[1] + 2.9), 1.5, by_face(flat(fletch), side=lambda t: fletch if t.r % 2 else None), z=8.0, zt=0.2, over=0, name="fletch")
    seg_xy(m, bp(0, mid[1] + 0.5), bp(0, mid[1] + 2.9), 0.2, flat(fletch), z=8.0, zt=1.5, over=0, name="fletch_b")


def bow2(ident, comment, *, profile, build, string="parch.4", emit=0, arrow=("wood.2", "steel.3", "parch.5"), lower=None, step=1.0, w=0.3,
         inset=0.5, double=0.0, glow=0, icon=None, n0=5.0):
    def fn(pull):
        m = HModel(ident if pull is None else f"{ident}_pulling_{pull}")
        limbs = {1: limb_line(profile, 1, pull, step), -1: limb_line(lower or profile, -1, pull, step)}
        build(m, limbs, pull)
        mid = string_on(m, limbs, pull, string, emit, w, inset, double)
        if pull is not None:
            arrow_on(m, mid, *arrow, n0=n0, glow=glow)
        m.hold = BOW_HOLD
        return m, comment if pull is None else f"{comment} - draw state {pull}"
    kw = {"icon": icon} if icon else {}
    reg(ident, "bow", "a", **kw)(fn)


def pt(limbs, sg, fr, off=0.0):
    """Point at fraction fr of a limb, ``off`` toward the back; with the unit direction and back normal (s, n)."""
    p = limbs[sg]
    f = fr * (len(p) - 1)
    i = min(len(p) - 2, int(f))
    a, b = p[i], p[i + 1]
    k = f - i
    L = math.hypot(b[0] - a[0], b[1] - a[1]) or 1
    d = ((b[0] - a[0]) / L, (b[1] - a[1]) / L)
    nv = (-d[1], d[0]) if d[0] > 0 else (d[1], -d[0])
    return (a[0] + (b[0] - a[0]) * k + nv[0] * off, a[1] + (b[1] - a[1]) * k + nv[1] * off), d, nv


def cuff(m, limbs, sg, fr, t, d, mat, name, half=0.35, emission=0):
    (s, n), dv, _ = pt(limbs, sg, fr)
    seg_xy(m, bp(s - dv[0] * half, n - dv[1] * half), bp(s + dv[0] * half, n + dv[1] * half), t, mat, z=8.0, zt=d, over=0, name=name, emission=emission)


def quill(m, s, n, ang, L, w, vane, tip, rachis, name, z=8.75, emission=0):
    """Feather hanging from (s, n) in screen directions: ang degrees from straight down, clockwise."""
    x, y = bp(s, n)
    a = math.radians(ang)
    q = (x + math.sin(a) * L, y - math.cos(a) * L)
    q2 = (x + math.sin(a) * (L + w), y - math.cos(a) * (L + w))
    seg_xy(m, (x, y), q, w, vane, z=z, zt=0.2, over=0, name=name, emission=emission)
    seg_xy(m, q, q2, w * 0.6, tip, z=z, zt=0.2, over=0.05, name=name + "t", emission=emission)
    seg_xy(m, (x, y), q, 0.22, rachis, z=z, zt=0.32, over=0, name=name + "r")


RECURVE = [(0, 5.0), (2.6, 4.9), (4.8, 4.3), (7.0, 3.1), (9.0, 1.8), (10.8, 1.1), (12.3, 1.5), (13.4, 2.7)]


# ---------------------------------------------------------------------------- fields
def _fields(m, limbs, pull):
    for sg in (1, -1):
        rod(m, limbs[sg][2:], 1.45, 0.75, 1.5, 0.9, tube(ASHWOOD, 2), f"limb{sg}")
        rod(m, limbs[sg][2:], 0.4, 0.3, 1.6, 1.0, flat("leather.1"), f"belly{sg}", off=lambda k: -0.62 + 0.3 * k)
        for k, fr in enumerate((0.34, 0.42, 0.72)):
            cuff(m, limbs, sg, fr, 1.45 - 0.45 * fr, 1.75 - 0.5 * fr, tube(TWINE, 2) if k else tone(SILK_RED, 1), f"bind{sg}{k}", half=0.32)
        spot(m, *limbs[sg][-1], 0.95, 1.1, metal(BONE, 2), f"nock{sg}")
    riser(m, tube(WOOD, 2), wrap(LEATHER, 2, pitch=0.7, lean=0.3, axis="x"), trim=tube(TWINE, 2))
    quill(m, -3.0, 4.6, 8, 3.0, 1.1, flat("parch.5"), flat("hp.2"), flat("leather.1"), "feather_a")
    quill(m, -2.7, 4.3, -16, 2.4, 0.9, flat("parch.4"), flat("wood.1"), flat("leather.1"), "feather_b", z=8.95)


bow2("bow_fields", "Band bow (fields): ash hunting recurve, leather grip, red and twine bindings, two pheasant feathers", profile=RECURVE,
     build=_fields, string="parch.4", arrow=("wood.2", "steel.3", "parch.5"))


# ---------------------------------------------------------------------------- rustwood
def _rustwood(m, limbs, pull):
    PL = ["steel.0", "steel.1", "steel.2", "steel.3"]
    for sg in (1, -1):
        p = limbs[sg]
        n = len(p)
        rod(m, p[2:], 0.7, 0.6, 1.7, 1.3, tube(PL, 2), f"leafa{sg}")
        rod(m, p[1:int(n * 0.78)], 0.6, 0.5, 1.6, 1.4, tube(RUST, 2), f"leafb{sg}", off=0.72)
        rod(m, p[1:int(n * 0.56)], 0.6, 0.5, 1.5, 1.3, tube(PL, 1), f"leafc{sg}", off=1.36)
        rod(m, p[1:int(n * 0.36)], 0.55, 0.5, 1.4, 1.2, tube(RUST, 2), f"leafd{sg}", off=1.96)
        for fr in (0.3, 0.52):
            cuff(m, limbs, sg, fr, 2.3 if fr < 0.4 else 1.9, 2.1, metal(["ink.2", "ink.4", "steel.1", "steel.2"], 2), f"clamp{sg}{fr}", half=0.38)
        x, y = bp(*p[-1])
        cog_xy(m, x, y, 1.55, metal(RUST, 2), 1.0, f"cam{sg}")
        spot(m, *p[-1], 0.9, 1.5, metal(PL, 3), f"axle{sg}", rot=0)
    riser(m, metal(["ink.2", "ink.4", "steel.1", "steel.2"], 2), wrap(DARKLEATHER, 2, pitch=0.8, lean=0.3, axis="x"), waist=1.6, swell=2.7, trim=metal(RUST, 2))
    for s in (-2.5, 2.5):
        spot(m, s, 5.0, 0.7, 2.3, flat("bronze.3"), f"rivet{s:.0f}", rot=0)


def cog_xy(m, x, y, r, mat, d, name, teeth=8, z=8.0):
    s = r * 1.42
    for k in range(2):
        m.add((x - s / 2, y - s / 2, z - d / 2 - 0.02 * k), (x + s / 2, y + s / 2, z + d / 2 + 0.02 * k), mat, rot=("z", 45, (x, y, z)) if k else None, name=f"{name}_{k}")
    for k in range(teeth):
        a = 2 * math.pi * (k + 0.5) / teeth
        seg_xy(m, (x + math.cos(a) * r * 0.8, y + math.sin(a) * r * 0.8), (x + math.cos(a) * r * 1.35, y + math.sin(a) * r * 1.35), 0.55, mat, z=z, zt=d * 0.8, over=0,
               name=f"{name}_t{k}")


bow2("bow_rustwood", "Band bow (rustwood): stacked leaf-spring limbs in clamps, cog cams at the tips, twin steel cables",
     profile=[(0, 5.0), (2.8, 4.7), (5.4, 3.8), (7.8, 2.5), (10.0, 1.2), (11.8, 0.4)], build=_rustwood, string="steel.3", double=0.4, w=0.25,
     arrow=("steel.1", "rust.3", "rust.2"))


# ---------------------------------------------------------------------------- dunes
def _dunes(m, limbs, pull):
    @per
    def horn(i, n):
        return tube(["leather.0", "leather.1", "wood.2", "wood.3"], 1) if i % 4 else metal(GOLD, 4)
    for sg in (1, -1):
        rod(m, limbs[sg][2:], 1.7, 0.7, 1.7, 0.9, horn, f"limb{sg}")
        rod(m, limbs[sg][2:-2], 0.5, 0.35, 1.3, 0.8, flat("gold.4"), f"back{sg}", off=lambda k: 0.95 - 0.5 * k)
        p = limbs[sg][-1]
        spot(m, *p, 1.5, 1.2, crystal, f"glass{sg}", emission=5)
        cuff(m, limbs, sg, 0.93, 1.25, 1.3, metal(GOLD, 4), f"cap{sg}", half=0.5)
    riser(m, metal(GOLD, 3), wrap(SAND, 2, pitch=0.7, lean=0.3, axis="x"), trim=metal(GOLD, 4))
    # sun rising over the riser
    x, y = bp(0.0, 7.2)
    for k in range(5):
        a = math.radians(135 + (k - 2) * 34)
        L = 2.5 if k % 2 == 0 else 1.8
        seg_xy(m, (x + math.cos(a) * 1.0, y + math.sin(a) * 1.0), (x + math.cos(a) * L, y + math.sin(a) * L), 0.55, flat("gold.4" if k % 2 else "gold.5"), z=8.0, zt=0.6, over=0, name=f"ray{k}")
    spot(m, 0.0, 7.0, 1.9, 1.1, metal(GOLD, 4), "sun")
    spot(m, 0.0, 7.0, 1.0, 1.5, flat("holy.2"), "sun_eye", emission=6)


bow2("bow_dunes", "Band bow (dunes): horn composite with gold back and rings, sun over the riser, sea-glass tips",
     profile=[(0, 5.0), (2.4, 5.1), (4.6, 4.9), (6.8, 3.7), (8.4, 2.0), (9.8, 0.8), (11.4, 0.9), (12.6, 2.2), (13.0, 3.8)], build=_dunes,
     string="gold.5", arrow=("wood.2", "cyan.4", "gold.4"))


# ---------------------------------------------------------------------------- tundra
def _tundra(m, limbs, pull):
    for sg in (1, -1):
        rod(m, limbs[sg][2:], 1.5, 0.6, 1.5, 0.8, tube(BONE, 2), f"beam{sg}")
        for k, (fr, L) in enumerate(((0.34, 2.6), (0.56, 3.3), (0.77, 2.5))):
            (s, n), d, nv = pt(limbs, sg, fr)
            q1 = (s + nv[0] * L * 0.55 + d[0] * L * 0.2, n + nv[1] * L * 0.55 + d[1] * L * 0.2)
            q2 = (s + nv[0] * L + d[0] * L * 0.7, n + nv[1] * L + d[1] * L * 0.7)
            seg_xy(m, bp(s, n), bp(*q1), 0.95, tube(BONE, 2), z=8.0, zt=0.9, over=0.15, name=f"tine{sg}{k}")
            seg_xy(m, bp(*q1), bp(*q2), 0.55, tube(BONE, 3), z=8.0, zt=0.55, over=0.1, name=f"tinetip{sg}{k}")
        cuff(m, limbs, sg, 0.24, 1.9, 1.9, metal(FROSTSTEEL, 3), f"collar{sg}", half=0.4)
        (s, n), d, nv = pt(limbs, sg, 1.0)
        seg_xy(m, bp(s, n), bp(s + d[0] * 1.6, n + d[1] * 1.6), 0.9, ice, z=8.0, zt=0.8, over=0.2, name=f"icetip{sg}", emission=5)
    riser(m, metal(FROSTSTEEL, 2), wrap(BLUE, 2, pitch=0.7, lean=0.3, axis="x"), trim=metal(BONE, 2))
    spot(m, 2.3, 5.0, 1.0, 2.4, ice, "gem", emission=6)
    for k, (s, L) in enumerate(((-3.0, 1.5), (-2.4, 2.2), (-1.8, 1.3))):
        x, y = bp(s, 4.2)
        m.add((x - 0.3, y - L, 7.7), (x + 0.3, y, 8.3), ice, name=f"icicle{k}")


bow2("bow_tundra", "Band bow (tundra): pair of stag antlers with their tines, frost steel riser, ice tips and icicles",
     profile=[(0, 5.0), (2.6, 4.8), (5.0, 4.0), (7.4, 2.7), (9.6, 1.5), (11.4, 1.0), (12.4, 1.5)], build=_tundra, string="frost.2",
     arrow=("parch.4", "frost.2", "holy.2"))


# ---------------------------------------------------------------------------- mire
def _mire(m, limbs, pull):
    for sg in (1, -1):
        p = limbs[sg]
        n = len(p) - 1
        twist = [[(s + 0, k + o * 0.5 * math.cos(i * 0.95) * (1 - 0.5 * i / n)) for i, (s, k) in enumerate(p)] for o in (1, -1)]
        for j, line in enumerate(twist):
            for i in range(1, n):
                z = 8.0 + (0.42 if j else -0.42) * math.sin(i * 0.95)
                th = 1.05 - 0.5 * i / n
                seg_xy(m, bp(*line[i]), bp(*line[i + 1]), th, tube(["ash.0", "ash.1", "ash.2", "ash.3"], 1 + j), z=z, zt=th, over=0.3, name=f"vine{sg}{j}_{i}")
        rod(m, p[2:-3], 0.4, 0.3, 0.6, 0.4, flat("fire.2"), f"ember{sg}", emission=11)
        for k, (fr, L) in enumerate(((0.28, 1.7), (0.45, 1.5), (0.62, 1.3), (0.8, 1.0))):
            (s, a), d, nv = pt(limbs, sg, fr, 0.3)
            f = 1 if k % 2 == 0 else 0.7
            seg_xy(m, bp(s, a), bp(s + nv[0] * L * f + d[0] * L * 0.6, a + nv[1] * L * f + d[1] * L * 0.6), 0.5, flat("ash.3"), z=8.0, zt=0.5, over=0.1, name=f"thorn{sg}{k}")
        spot(m, *p[-1], 1.1, 1.0, lambda t: "fire.2" if t.r else "fire.1", f"coal{sg}", emission=12)
    riser(m, tube(["ash.0", "ash.1", "ash.2", "ash.3"], 1), wrap(SOOT, 2, pitch=0.9, lean=0.5, axis="x"), trim=metal(SOOT, 3), swell=2.5)
    spot(m, 2.2, 5.0, 0.9, 2.3, flat("fire.2"), "heart", emission=12)


bow2("bow_mire", "Band bow (mire): two charred briars wound round each other, embers alive between them, coal tips",
     profile=[(0, 5.0), (2.8, 4.9), (5.8, 4.2), (8.6, 2.9), (11.0, 1.4), (12.8, 0.2)], build=_mire, string="ash.4", arrow=("ash.2", "fire.2", "fire.0"), glow=10)


# ---------------------------------------------------------------------------- deep
def _deep(m, limbs, pull):
    def skin(t):
        v, a = across(t)
        if v < -0.34:
            return "vio.4" if int(a * 2) % 2 == 0 else "vio.1"
        return "vio.3" if v > 0.34 else ("vio.5" if (int(a * 2 + t.x * 2)) % 7 == 0 else "vio.2")
    for sg in (1, -1):
        rod(m, limbs[sg][2:], 1.9, 0.75, 1.9, 0.9, skin, f"arm{sg}")
        (s, n), d, nv = pt(limbs, sg, 1.0)
        c = catmull([(s, n), (s + sg * 1.1, n + 1.0), (s + sg * 1.0, n + 2.4), (s - sg * 0.3, n + 2.9), (s - sg * 1.1, n + 2.0), (s - sg * 0.6, n + 1.3)], step=0.7)
        rod(m, c, 0.8, 0.4, 0.8, 0.5, skin, f"curl{sg}", over=0.2)
        for k, fr in enumerate((0.36, 0.58, 0.8)):
            (s2, n2), _, _ = pt(limbs, sg, fr)
            spot(m, s2, n2, 0.6, 2.1 - 0.9 * fr, flat("vio.5"), f"lamp{sg}{k}", emission=11)
    riser(m, metal(VSTEEL, 3), wrap(VLEATHER, 1, pitch=0.7, lean=0.4, axis="x"), trim=metal(VSTEEL, 4), swell=2.7)
    spot(m, 2.1, 5.0, 1.6, 2.3, flat("vio.1"), "eye")
    spot(m, 2.1, 5.0, 1.0, 2.6, flat("vio.5"), "iris", emission=12)
    spot(m, 2.1, 5.0, 0.4, 2.8, flat("ink.0"), "pupil", rot=0)


bow2("bow_deep", "Band bow (deep): two lantern squid arms curling at the ends, glowing freckles, an eye above the grip",
     profile=[(0, 5.0), (2.6, 4.8), (5.0, 4.1), (7.2, 2.9), (9.2, 1.6), (11.0, 0.9), (12.4, 1.3)], build=_deep, string="vio.4", emit=9,
     arrow=("vio.1", "vio.5", "vio.3"), glow=10)


# ---------------------------------------------------------------------------- belfry
def _belfry(m, limbs, pull):
    @per
    def lac(i, n):
        return metal(GOLD, 4) if i % 5 == 3 else tube(["ink.0", "ink.1", "ink.3", "ink.5"], 1)
    for sg in (1, -1):
        rod(m, limbs[sg][2:], 1.5, 0.8, 1.6, 1.0, lac, f"limb{sg}")
        rod(m, limbs[sg][1:], 0.45, 0.4, 1.8, 1.1, tube(GOLD, 3), f"gilt{sg}", off=lambda k: 0.85 - 0.35 * k)
        (s, n), d, nv = pt(limbs, sg, 1.0)
        c = catmull([(s, n), (s + sg * 0.7, n + 1.3), (s - sg * 0.1, n + 2.6), (s - sg * 1.5, n + 2.5), (s - sg * 1.8, n + 1.3), (s - sg * 0.9, n + 0.9)], step=0.7)
        rod(m, c, 0.85, 0.5, 1.0, 0.7, tube(GOLD, 3), f"scroll{sg}", over=0.2)
        # a lyre's inner strings between scroll and riser
        for k, (o, a) in enumerate(((1.4, 0.72), (2.3, 0.6), (3.2, 0.48))):
            (s1, n1), _, _ = pt(limbs, sg, a, 0.4)
            seg_xy(m, bp(s1, n1), bp(sg * (1.6 + 0.25 * k), 6.3 + 0.35 * k), 0.16, flat("gold.5"), z=8.0, zt=0.16, over=0, name=f"lyre{sg}{k}")
    riser(m, metal(GOLD, 3), wrap(LACQUER, 1, pitch=0.7, lean=0.3, axis="x"), trim=metal(GOLD, 4), swell=2.5)
    seg_xy(m, bp(-2.4, 6.6), bp(2.4, 6.6), 0.7, metal(GOLD, 4), z=8.0, zt=0.9, over=0, name="yoke")
    spot(m, 0, 6.7, 1.3, 1.5, gem(RUBY, "hp.3"), "ruby")
    s, n = limbs[-1][-1]
    x, y = bp(s - 1.2, n + 0.4)
    m.add((x - 0.12, y - 1.3, 7.88), (x + 0.12, y, 8.12), flat("gold.2"), name="bell_cord")
    small_bell(m, y - 2.2, 8.0, x, 1.05, metal(GOLD, 4), flat("hp.2"), "bell")


bow2("bow_belfry", "Band bow (belfry): lyre bow in black lacquer and gilt, scrolled tips, inner strings, ruby and a bell",
     profile=[(0, 5.0), (2.4, 4.9), (4.6, 4.4), (6.8, 3.2), (8.6, 1.8), (10.2, 0.9), (11.8, 1.0), (13.0, 2.2)], build=_belfry, string="parch.5",
     arrow=("ink.2", "gold.5", "hp.2"))


# ---------------------------------------------------------------------------- resonant
def _resonant(m, limbs, pull):
    def feather(t):
        v, _ = across(t)
        return "cyan.5" if v > 0.3 else ("cyan.4" if v > -0.4 else "cyan.3")
    for sg in (1, -1):
        rod(m, limbs[sg][2:], 1.25, 0.6, 1.4, 0.8, tube(WGOLD, 3), f"core{sg}")
        for k, (fr, L) in enumerate(((0.26, 2.0), (0.4, 2.9), (0.54, 3.6), (0.68, 3.9), (0.82, 3.6), (0.95, 3.0))):
            (s, n), d, nv = pt(limbs, sg, fr, 0.75)
            a = 0.75 + 0.12 * k                             # feathers sweep back along the limb
            v = (nv[0] * 0.6 + d[0] * a, nv[1] * 0.6 + d[1] * a)
            h = math.hypot(*v)
            v = (v[0] / h, v[1] / h)
            q = (s + v[0] * L * 0.75, n + v[1] * L * 0.75)
            seg_xy(m, bp(s, n), bp(*q), 1.0, feather, z=8.0 + (0.18 if k % 2 else -0.18), zt=0.5, over=0, name=f"quill{sg}{k}", emission=7)
            seg_xy(m, bp(*q), bp(s + v[0] * L, n + v[1] * L), 0.55, flat("cyan.5"), z=8.0 + (0.18 if k % 2 else -0.18), zt=0.4, over=0.1, name=f"quilltip{sg}{k}", emission=9)
        spot(m, *limbs[sg][-1], 0.9, 1.0, flat("cyan.5"), f"star{sg}", emission=13)
    riser(m, metal(WGOLD, 3), wrap(CREAM, 1, pitch=0.7, lean=0.3, axis="x"), trim=metal(WGOLD, 4), swell=2.4)
    spot(m, 0, 7.0, 1.7, 1.2, crystal, "heart", emission=12)
    spot(m, 0, 7.0, 0.8, 1.6, flat("cyan.5"), "heart_core", emission=14)


bow2("bow_resonant", "Band bow (resonant): pair of wings, crystal feathers on a white gold bone, a string of light",
     profile=[(0, 5.0), (2.6, 5.0), (5.0, 4.5), (7.2, 3.4), (9.2, 2.0), (11.0, 1.1), (12.8, 1.0)], build=_resonant, string="cyan.5", emit=13,
     arrow=("gold.5", "cyan.5", "cyan.4"), glow=12)


# ---------------------------------------------------------------------------- set: windrunner
def _wind(m, limbs, pull):
    YEW = ["wood.0", "wood.1", "wood.2", "leather.3"]
    for sg in (1, -1):
        rod(m, limbs[sg][2:], 1.4, 0.7, 1.5, 0.9, tube(YEW, 2), f"limb{sg}")
        rod(m, limbs[sg][2:-2], 0.4, 0.3, 1.2, 0.8, flat("set.2"), f"inlay{sg}", off=lambda k: 0.75 - 0.35 * k)
        # a second, split limb runs over the first like a gust and rejoins it
        a, b = pt(limbs, sg, 0.2, 0.8)[0], pt(limbs, sg, 0.8, 0.5)[0]
        c = catmull([a, pt(limbs, sg, 0.38, 2.3)[0], pt(limbs, sg, 0.6, 2.2)[0], b], step=1.0)
        rod(m, c, 0.6, 0.45, 0.7, 0.5, tube(SETC, 2), f"gust{sg}", over=0.2)
        for fr in (0.2, 0.82):
            cuff(m, limbs, sg, fr, 1.8 - 0.7 * fr, 1.9 - 0.6 * fr, metal(SETC, 3), f"band{sg}{fr}", half=0.35)
        spot(m, *limbs[sg][-1], 1.0, 1.1, metal(SETC, 3), f"nock{sg}")
    riser(m, tube(YEW, 2), wrap(SETC, 1, pitch=0.7, lean=0.3, axis="x"), trim=metal(GOLD, 3))
    for k, (a, L) in enumerate(((20, 3.6), (-4, 4.2), (-28, 3.2))):
        quill(m, -2.7, 4.6, a, L, 1.05, flat("parch.5" if k != 1 else "holy.2"), flat("set.2"), flat("set.1"), f"feather{k}", z=8.6 + 0.2 * k)


bow2("windrunner_weapon", "Set bow (windrunner): yew recurve with a second limb running over it like a gust, teal bands, three white feathers",
     profile=RECURVE, build=_wind, string="set.3", arrow=("wood.2", "set.3", "set.2"))
