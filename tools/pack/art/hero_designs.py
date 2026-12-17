"""Hero weapon designs (one per weapon family). Each builder returns (HModel, comment).

Coordinates: model units, 2 texels per unit (hero_kit.D). The weapon stands up +Y, the grip is centred on
x = z = 8, the broad side lies in the YZ plane (seen by the camera in hand), X is thickness.
"""
from __future__ import annotations

from hero_kit import HModel, metal, flat, tone, wrap, grain, gem, by_face, overlay, when, seg, seg_xy, diamond, catmull, clamp

DESIGNS: dict = {}


def design(ident):
    def deco(fn):
        DESIGNS[ident] = fn
        return fn
    return deco


# ---------------------------------------------------------------------------- calibration (temporary)
@design("calib_axes")
def calib_axes():
    m = HModel("calib_axes")
    m.add((7, 0, 7), (9, 8, 9), flat("common.2"), name="grip")
    m.add((9, 3, 7.5), (18, 5, 8.5), flat("hp.2"), name="+x")
    m.add((7.5, 8, 7.5), (8.5, 24, 8.5), flat("xp.2"), name="+y")
    m.add((7.5, 3, 9), (8.5, 5, 20), flat("mp.2"), name="+z")
    m.add((7.5, 3, 2), (8.5, 5, 7), flat("lightning.1"), name="-z")
    m.add((7.5, -6, 7.5), (8.5, 0, 8.5), flat("vio.4"), name="-y")
    return m, "calibration axes"


# ---------------------------------------------------------------------------- shared ramps (palette refs, dark -> light)
STEEL = ["steel.0", "steel.1", "steel.2", "steel.3", "physical.2"]
BRIGHT = ["steel.1", "steel.2", "steel.3", "physical.1", "physical.2"]
GOLD = ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]
RUBY = ["hp.0", "hp.1", "hp.2", "hp.3"]
LEATHER = ["leather.0", "leather.1", "leather.2", "leather.3"]
DARKLEATHER = ["ink.2", "leather.0", "leather.1", "leather.2"]
BLACKIRON = ["ink.1", "ink.3", "ink.5", "ink.6", "steel.2"]
WOOD = ["wood.0", "wood.1", "wood.2", "wood.3"]
BRONZE = ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
RUST = ["rust.0", "rust.1", "rust.2", "rust.3"]
ASH = ["ash.0", "ash.1", "ash.2", "ash.3", "ash.4"]
CYAN = ["cyan.1", "cyan.2", "cyan.3", "cyan.4", "cyan.5"]
VIO = ["vio.0", "vio.1", "vio.2", "vio.3", "vio.4"]
FROST = ["mp.1", "frost.0", "frost.1", "frost.2"]
ICE = ["frost.0", "frost.1", "frost.2", "holy.2"]
SAND = ["parch.1", "parch.2", "parch.3", "parch.4"]
CLOTH = ["cloth.0", "cloth.1", "cloth.2", "cloth.3"]
EMBER = ["fire.0", "fire.1", "fire.2"]
GREEN = ["uncommon.0", "uncommon.1", "uncommon.2", "uncommon.3"]


def inset(m, frm, to, mat, d=0.06, **k):
    """Box shrunk by d on X (keeps coplanar overlaps from z-fighting)."""
    return m.add((frm[0] + d, frm[1], frm[2]), (to[0] - d, to[1], to[2]), mat, **k)


def edge_bevel(ramp, z_lo, z_hi, band=0.5, base=2, hot=3, tip=None):
    """Sharpened blade layer: the outer ``band`` units on both edges hot, the rest base."""
    def f(t):
        if t.d in ("up", "down", "north", "south"):
            return clamp(ramp, hot)
        if t.z < z_lo + band or t.z > z_hi - band:
            return clamp(ramp, hot + 1 if (t.z < z_lo + band / 2 or t.z > z_hi - band / 2) else hot)
        return clamp(ramp, base)
    return f


def diamond_bevel(ramp, base=2, hot=3):
    """Rotated-square blade tip: border texels (the cutting edges) hot, the inside base."""
    def f(t):
        if t.d in ("up", "down", "north", "south"):
            return clamp(ramp, hot)
        if t.c <= 0 or t.r <= 0 or t.c >= t.w - 1 or t.r >= t.h - 1:
            return clamp(ramp, hot + 1)
        if t.c <= 1 or t.r <= 1:
            return clamp(ramp, hot)
        return clamp(ramp, base)
    return f


def engraved(ramp, base=2):
    """Engraved gold: a dark incised border one texel in from every side-face edge, lit outer rim."""
    def f(t):
        if t.d == "up":
            return clamp(ramp, base + 2)
        if t.d == "down":
            return clamp(ramp, base - 1)
        if t.w >= 5 and t.h >= 5 and (t.c in (1, t.w - 2) or t.r in (1, t.h - 2)) and 1 <= t.c <= t.w - 2 and 1 <= t.r <= t.h - 2:
            return clamp(ramp, base - 1)
        if t.r == 0 or t.c == 0:
            return clamp(ramp, base + 1)
        if t.r == t.h - 1 or t.c == t.w - 1:
            return clamp(ramp, base - 1)
        return clamp(ramp, base)
    return f


def bell(m, x, y, z, w, h, mat, lip=None, name="bell", mouth_down=True, depth=None):
    """Small solid bell (crown, shoulder, waist, flared lip). (x, y, z) = centre of the mouth; w = lip width."""
    lip = lip or mat
    dx = (depth or w) / 2
    s = 1 if mouth_down else -1
    hz = w / 2
    parts = [  # (y from mouth, height, half width factor)
        (0.0, 0.5, 1.0),
        (0.5, h * 0.45, 0.8),
        (0.5 + h * 0.45, h * 0.35, 0.68),
        (0.5 + h * 0.8, h * 0.2 - 0.5 + 0.5, 0.45),
    ]
    out = []
    for i, (oy, hh, f) in enumerate(parts):
        y0 = y + s * oy
        y1 = y + s * (oy + hh)
        lo, hi = min(y0, y1), max(y0, y1)
        out.append(m.add((x - dx * f, lo, z - hz * f), (x + dx * f, hi, z + hz * f), lip if i == 0 else mat,
                         name=f"{name}_{i}"))
    return out


def ring(m, y0, y1, r, mat, x=8.0, z=8.0, name="ring"):
    return m.add((x - r, y0, z - r), (x + r, y1, z + r), mat, name=name)


# ---------------------------------------------------------------------------- 1. GREATSWORD - belfry
@design("greatsword_belfry")
def greatsword_belfry():
    """Belfry knight's greatsword: heavy, broad parallel blade with a gold-inlaid spine groove, a gold bell
    escutcheon over the ricasso, a wide flared gold guard (a small bell hangs from the left quillon only),
    a two-hand leather grip split by a gold ring, and a ruby-set bell pommel."""
    m = HModel("greatsword_belfry")
    G = engraved(GOLD, 2)
    Gm = metal(GOLD, 3)
    # --- pommel: gold bell, mouth down, ruby cabochons on both broad faces, clapper knob below
    m.add((7.5, -15.5, 7.5), (8.5, -14.5, 8.5), metal(GOLD, 2), name="clapper")
    m.add((6.25, -14.5, 5.75), (9.75, -13.75, 10.25), metal(GOLD, 2), name="pommel_lip")
    m.add((6.5, -13.75, 6.25), (9.5, -11.25, 9.75), G, name="pommel_body")
    m.add((6.85, -11.25, 6.75), (9.15, -10.25, 9.25), Gm, name="pommel_shoulder")
    for x0, x1, nm in ((9.5, 10.0, "ruby_e"), (6.0, 6.5, "ruby_w")):
        m.add((x0, -13.25, 7.25), (x1, -11.75, 8.75), gem(RUBY, "hp.3"), name=nm)
    # --- grip: dark leather spiral wrap, gold ferrules and a centre ring between the two hands
    m.add((7.1, -10.25, 7.1), (8.9, -1.5, 8.9), wrap(DARKLEATHER, 2, pitch=1.25, lean=0.6), name="grip")
    ring(m, -10.5, -9.75, 1.15, Gm, name="ferrule_low")
    ring(m, -6.25, -5.5, 1.1, Gm, name="grip_ring")
    ring(m, -2.0, -1.25, 1.15, Gm, name="ferrule_high")
    # --- guard: engraved centre block, quillons, upswept tips with knobs
    m.add((6.25, -1.25, 5.25), (9.75, 1.0, 10.75), G, name="guard_block")
    # quillons: straight root, then a curve sweeping up into a knob (segment chain)
    for sgn, nm in ((1, "r"), (-1, "l")):
        pts = catmull([(8 + sgn * 2.5, 0.0), (8 + sgn * 5.5, 0.0), (8 + sgn * 7.2, 0.6), (8 + sgn * 7.9, 2.4)], step=1.6)
        for i, (a, b) in enumerate(zip(pts, pts[1:])):
            th = 1.5 - 0.1 * i
            seg(m, a, b, th, Gm, xt=2.5 - 0.1 * i, over=0.35, name=f"quillon_{nm}{i}")
        ex, ey = pts[-1]
        m.add((6.9, ey - 0.2, ex - 0.9), (9.1, ey + 1.6, ex + 0.9), metal(GOLD, 3), name=f"knob_{nm}")
    # hanging bell on the left quillon only (asymmetry, the band's motif)
    m.add((7.75, -2.25, 3.25), (8.25, -0.75, 3.75), flat("gold.2"), name="bell_link")
    bell(m, 8.0, -4.6, 3.5, 1.6, 2.4, metal(GOLD, 3), lip=metal(GOLD, 2), name="hang_bell", depth=1.6)
    # --- blade: three layers (sharpened edge, flat, proud spine) + diamond tips
    Y0, YC = 1.0, 27.5
    m.add((7.7, Y0, 4.0), (8.3, YC, 12.0), edge_bevel(STEEL, 4.0, 12.0, band=1.0, base=3, hot=3), name="blade_edge")

    def flat_face(t):
        if t.d in ("east", "west"):
            if t.c in (0, t.w - 1):
                return "steel.1"          # shadow line where the bevel meets the flat
            return "steel.2"
        return "steel.3"
    m.add((7.45, Y0, 5.0), (8.55, YC, 11.0), flat_face, name="blade_flat")

    def spine(t):
        if t.d in ("east", "west"):
            if t.c in (0, t.w - 1):
                return "physical.1"
            if t.y < 3.6 or t.y > 22.5:
                return "steel.2"
            if t.c == 1:
                return "gold.1"
            return "gold.3" if t.c == t.w - 2 else "gold.4"
        return "steel.3"
    m.add((7.2, Y0, 6.75), (8.8, 23.5, 9.25), spine, name="blade_spine")
    diamond(m, YC, 8.0, 4.0, 0.6 - 0.12, diamond_bevel(STEEL, 3, 3), name="tip_edge")
    diamond(m, YC, 8.0, 3.0, 1.1 - 0.12, metal(STEEL, 2, rim=False), name="tip_flat")
    diamond(m, 23.5, 8.0, 1.25, 1.6 - 0.12, flat("steel.3"), name="tip_spine")
    # --- gold bell escutcheon over the ricasso (both faces): plate + domed top
    m.add((6.95, 1.0, 6.0), (9.05, 3.5, 10.0), G, name="escutcheon")
    diamond(m, 3.5, 8.0, 2.0, 2.1 - 0.12, metal(GOLD, 3, rim=False), name="escutcheon_dome")
    m.add((6.85, 2.0, 7.4), (9.15, 3.2, 8.6), gem(RUBY, "hp.3"), name="escutcheon_ruby")
    # parrying lugs above the ricasso (the two-hander's silhouette mark), steel, thick as the flat
    for zc, nm in ((3.4, "lug_l"), (12.6, "lug_r")):
        diamond(m, 5.0, zc, 1.1, 0.9, metal(STEEL, 3, rim=False), name=nm)
    m.hold = (8.0, -4.0, 8.0)      # upper hand (just below the centre ring)
    return m, "Hero greatsword (belfry): broad gold-inlaid blade, flared gold guard with a hanging bell, ruby bell pommel"


LACQUER = ["ink.1", "ink.2", "ink.3", "ink.5"]


def octagon_ring(m, cy, cz, r, t, mat, x=8.0, xt=0.75, name="halo", emission=0, n=8, phase=22.5):
    """Polygon ring in the YZ plane (n segments) - a resonance halo / ring seen face-on in hand."""
    import math
    pts = [(cz + r * math.sin(math.radians(phase + i * 360 / n)), cy + r * math.cos(math.radians(phase + i * 360 / n)))
           for i in range(n + 1)]
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        seg(m, a, b, t, mat, x=x, xt=xt, over=t / 2, name=f"{name}{i}", emission=emission)
    return pts


def spiral_inlay(base_ramp, inlay, base=2, pitch=3.0):
    """Lacquer with a thin gold spiral line (one texel) - reads as inlay, not as a wrap."""
    def f(t):
        if t.d in ("up", "down"):
            return clamp(base_ramp, base)
        across = t.z if t.d in ("east", "west") else t.x
        k = (t.y + across * 0.75) / pitch
        if (k - int(k // 1)) % 1 < 0.17:
            return inlay
        if t.edge_top and t.h >= 3:
            return clamp(base_ramp, base + 1)
        return clamp(base_ramp, base)
    return f


# ---------------------------------------------------------------------------- 5. STAFF - resonant
@design("staff_resonant")
def staff_resonant():
    """Resonant staff (magic): black lacquer shaft with a gold spiral inlay, cream grip, a gold U cradle whose
    claws do not touch the floating cyan crystal, and a gold resonance halo around the crystal."""
    m = HModel("staff_resonant")
    Gm = metal(GOLD, 3)
    G = engraved(GOLD, 2)
    # butt spike + engraved ferrule
    m.add((7.5, -15.5, 7.5), (8.5, -14.0, 8.5), metal(GOLD, 2), name="butt_tip")
    m.add((7.0, -14.0, 7.0), (9.0, -11.5, 9.0), G, name="butt_ferrule")
    # shaft
    m.add((7.25, -11.5, 7.25), (8.75, 18.0, 8.75), metal(["ink.3", "ink.4", "ink.5", "ink.6"], 2), name="shaft")
    for yy in (-8.0, 8.5, 15.5):
        ring(m, yy, yy + 0.5, 0.9, Gm, name=f"inlay_{yy}")
    # grip: cream leather wrap between gold rings
    m.add((7.0, -2.0, 7.0), (9.0, 5.5, 9.0), wrap(SAND, 2, pitch=1.0, lean=0.5), name="grip")
    ring(m, -2.75, -2.0, 1.15, Gm, name="grip_ring_low")
    ring(m, 5.5, 6.25, 1.15, Gm, name="grip_ring_high")
    ring(m, 12.0, 12.5, 0.95, Gm, name="shaft_ring")
    # collar: stepped, widening into the cradle
    m.add((6.75, 18.0, 6.75), (9.25, 19.0, 9.25), G, name="collar_low")
    m.add((6.5, 19.0, 6.0), (9.5, 20.0, 10.0), Gm, name="collar_high")
    # U cradle: two arms out and up, claw tips turning in (never touching the crystal)
    for sgn, nm in ((1, "r"), (-1, "l")):
        pts = catmull([(8 + sgn * 1.6, 19.6), (8 + sgn * 3.3, 20.8), (8 + sgn * 3.6, 23.6), (8 + sgn * 2.6, 25.6)], step=1.4)
        for i, (a, b) in enumerate(zip(pts, pts[1:])):
            seg(m, a, b, 1.0 if i < len(pts) - 2 else 0.75, Gm, xt=1.5 - 0.06 * i, over=0.3, name=f"cradle_{nm}{i}")
    # floating crystal: square cross-section turned 45 degrees about Y, stepped points top and bottom
    C = lambda t: ("cyan.5" if (t.d == "up" or t.r < 2) else "cyan.4" if t.c < t.w // 2 else "cyan.3")
    for y0, y1, h, nm in ((21.6, 22.4, 0.5, "cr_b2"), (22.4, 23.4, 1.1, "cr_b1"), (23.4, 28.4, 1.6, "cr_core"),
                          (28.4, 29.4, 1.1, "cr_t1"), (29.4, 30.4, 0.5, "cr_t2")):
        m.add((8 - h, y0, 8 - h), (8 + h, y1, 8 + h), C, rot=("y", 45, (8, (y0 + y1) / 2, 8)), emission=13, name=nm)
    # resonance halo: gold octagon around the crystal + four cyan glints on it
    pts = octagon_ring(m, 25.8, 8.0, 5.5, 0.5, metal(GOLD, 3, rim=False), x=7.4, xt=0.5, name="halo", n=12, phase=0)
    for i in (0, 3, 9):
        za, ya = pts[i]
        diamond(m, ya, za, 0.65, 0.9, flat("cyan.4"), x=7.4, name=f"glint{i}", emission=12)
    m.hold = (8.0, 1.5, 8.0)
    return m, "Hero staff (resonant): lacquer + gold spiral shaft, gold U cradle, floating cyan crystal in a gold halo"


def pits(ramp, base=2, spots=(), hole="ink.1"):
    """Corroded metal: lit/shaded bevel rows (metal) plus fixed corrosion pits at model (y, z) / (y, x)
    positions - a dark texel with a lit texel below it (the pit's lower rim catches the light)."""
    mt = metal(ramp, base)

    def f(t):
        a = t.z if t.d in ("east", "west") else t.x
        for (py, pa) in spots:
            if abs(t.y - py) < 0.26 and abs(a - pa) < 0.26:
                return hole
            if abs(t.y - (py - 0.5)) < 0.26 and abs(a - pa) < 0.26:
                return clamp(ramp, base + 1)
        return mt(t)
    return f


def rusted_iron(spots=(), seed=0):
    """Corroded iron: dark iron base, rust bloom in fixed patches and short rust drips running down from
    the upper edge of side faces, plus corrosion pits (dark texel, lit lower rim)."""
    IRON = ["ink.3", "ink.4", "steel.0", "steel.1"]

    def f(t):
        a = t.z if t.d in ("east", "west") else t.x
        for (py, pa) in spots:
            if abs(t.y - py) < 0.26 and abs(a - pa) < 0.26:
                return "ink.1"
            if abs(t.y - (py - 0.5)) < 0.26 and abs(a - pa) < 0.26:
                return "rust.3"
        if t.d == "up":
            return "rust.2" if (t.c * 7 + t.r * 3 + seed) % 5 < 2 else "steel.1"
        if t.d == "down":
            return "ink.2"
        h = (t.c * 7 + seed * 5) % 10
        if h in (0, 4, 7) and t.r < 2 + (t.c * 3 + seed) % 5:
            return "rust.2" if t.r == 0 else "rust.1"      # rust drip running down from the upper edge
        if t.h >= 4 and t.r >= t.h - 1:
            return "rust.1"                                   # rust collects on the lower edge
        if t.edge_top and t.h >= 3:
            return "steel.1"
        return "steel.0"
    return f


def gear(m, cy, cz, r, mat, x=8.0, xt=1.0, teeth=8, name="gear", plane="yz"):
    """Cog: hub square + square turned 45 degrees + square teeth around (in the YZ plane, axis X;
    plane='xz' lays it flat around the Y axis)."""
    import math
    if plane == "yz":
        m.add((x - xt / 2, cy - r * 0.72, cz - r * 0.72), (x + xt / 2, cy + r * 0.72, cz + r * 0.72), mat, name=f"{name}_hub")
        m.add((x - xt / 2 + 0.04, cy - r * 0.72, cz - r * 0.72), (x + xt / 2 - 0.04, cy + r * 0.72, cz + r * 0.72), mat,
              rot=("x", 45, (x, cy, cz)), name=f"{name}_hub45")
        for i in range(teeth):
            a = math.radians(i * 360 / teeth)
            zc, yc = cz + r * math.sin(a), cy + r * math.cos(a)
            seg(m, (cz + (r - 0.6) * math.sin(a), cy + (r - 0.6) * math.cos(a)), (zc + 0.35 * math.sin(a), yc + 0.35 * math.cos(a)),
                0.8, mat, x=x, xt=xt - 0.1, over=0.0, name=f"{name}_t{i}")
    else:
        m.add((x - r * 0.72, cy - xt / 2, cz - r * 0.72), (x + r * 0.72, cy + xt / 2, cz + r * 0.72), mat, name=f"{name}_hub")
        m.add((x - r * 0.72, cy - xt / 2 + 0.04, cz - r * 0.72), (x + r * 0.72, cy + xt / 2 - 0.04, cz + r * 0.72), mat,
              rot=("y", 45, (x, cy, cz)), name=f"{name}_hub45")
        for i in range(teeth):
            ang = i * 360 / teeth
            a = math.radians(ang)
            xc, zc = x + r * math.cos(a), cz + r * math.sin(a)
            rr = ((ang + 45) % 90) - 45
            m.add((xc - 0.45, cy - xt / 2 + 0.05, zc - 0.45), (xc + 0.45, cy + xt / 2 - 0.05, zc + 0.45), mat,
                  rot=("y", rr, (xc, cy, zc)) if abs(rr) > 0.1 else None, name=f"{name}_t{i}")


def octo(m, frm, to, mat, axis, name, emission=0):
    """Box plus the same box turned 45 degrees about its long axis: an octagonal section (bell bodies)."""
    m.add(frm, to, mat, name=name, emission=emission)
    c = tuple((frm[i] + to[i]) / 2 for i in range(3))
    k = 0.83
    idx = {"x": 0, "y": 1, "z": 2}[axis]
    f2 = tuple(frm[i] if i == idx else c[i] - (c[i] - frm[i]) * k for i in range(3))
    t2 = tuple(to[i] if i == idx else c[i] + (to[i] - c[i]) * k for i in range(3))
    f2 = tuple(v + (0.03 if i == idx else 0) for i, v in enumerate(f2))
    t2 = tuple(v - (0.03 if i == idx else 0) for i, v in enumerate(t2))
    m.add(f2, t2, mat, rot=(axis, 45, c), name=name + "_45", emission=emission)


# ---------------------------------------------------------------------------- 6. TOME - deep
@design("tome_deep")
def tome_deep():
    """Abyssal tome (magic): violet leather boards over a thick page block, raised spine bands, void-steel
    corner caps, a lidded void eye on the front board, a chain belted round the book whose loose end hangs
    from the lower corner with a hook."""
    m = HModel("tome_deep")
    LV = ["vio.0", "vio.1", "vio.2", "vio.3"]
    VSTEEL = ["ink.1", "vio.0", "steel.0", "steel.1", "steel.2"]

    def board(t):
        if t.d in ("east", "west"):
            if t.c == 0 or t.r == 0:
                return "vio.2"
            if t.c == t.w - 1 or t.r == t.h - 1:
                return "vio.0"
            if t.c == 2 or t.r == 2 or t.c == t.w - 3 or t.r == t.h - 3:
                return "vio.0"          # blind-tooled frame line
            return "vio.1"
        return "vio.2" if t.d == "up" else "vio.1"
    Y0, Y1, Z0, Z1 = 0.0, 13.0, 3.5, 12.5
    m.add((5.75, Y0, Z0), (6.5, Y1, Z1), board, name="board_back")
    m.add((9.5, Y0, Z0), (10.25, Y1, Z1), board, name="board_front")

    def pages(t):
        if t.d in ("up", "down", "south"):
            return "parch.4" if (int(t.x * 2) % 2 == 0) else "parch.3"
        return "parch.2"
    m.add((6.5, Y0 + 0.5, Z0 + 0.25), (9.5, Y1 - 0.5, Z1 - 0.5), pages, name="pages")
    # spine (north side) with raised bands
    m.add((5.75, Y0, 3.0), (10.25, Y1, 3.5), metal(LV, 2), name="spine")
    for yy in (1.5, 4.75, 8.0, 11.25):
        m.add((6.0, yy, 2.6), (10.0, yy + 0.75, 3.1), metal(LV, 3), name=f"band{yy}")
    # void-steel corner caps on the fore edge (both boards)
    for yy, nm in ((Y0 - 0.1, "low"), (Y1 - 1.75, "high")):
        m.add((5.6, yy, Z1 - 1.75), (10.4, yy + 1.85, Z1 + 0.15), metal(VSTEEL, 3), name=f"cap_{nm}")
    # lidded void eye (raised almond boss on the front board)
    diamond(m, 7.5, 8.0, 2.9, 0.4, metal(VSTEEL, 3, rim=False), x=10.45, name="eye_plate")

    def eye(t):
        if t.d not in ("east", "west"):
            return "steel.1"
        u = (t.c + 0.5) / t.w * 2 - 1
        v = (t.r + 0.5) / t.h * 2 - 1
        e = u * u + (v * 1.15) ** 2 + 0.35 * abs(u) * (1 - abs(u))   # almond (pointed corners)
        if e > 1.0:
            return None
        if e > 0.72:
            return "ink.1" if v > 0 else "vio.1"      # heavy upper lid line, dark lower lid
        if abs(u) < 0.12:
            return "ink.0"                             # slit pupil
        if u * u + v * v < 0.30:
            return "vio.4" if (u < 0 and v < 0) else "vio.3"
        return "vio.2"
    m.add((10.65, 6.25, 5.75), (10.95, 8.75, 10.25), eye, emission=11, name="eye")
    # chain belt around the book at y = 3 (links alternate face-on / edge-on)
    def link_face(t):
        if t.c in (0, t.w - 1) or t.r in (0, t.h - 1):
            return "steel.2" if t.r == 0 else "steel.1"
        return None
    z = 3.4
    i = 0
    while z < Z1 + 0.2:
        if i % 2 == 0:
            m.add((10.25, 2.3, z), (10.6, 3.7, z + 1.4), link_face, name=f"chain_f{i}")
        else:
            m.add((10.3, 2.8, z - 0.2), (10.55, 3.2, z + 1.6), metal(["steel.0", "steel.1", "steel.2"], 1), name=f"chain_f{i}")
        z += 1.2
        i += 1
    # the eye and the belt show on both boards (the book is seen from either side in hand)
    for b in [b for b in m.boxes if b.name in ("eye_plate", "eye") or b.name.startswith("chain_f")]:
        rot = (b.rot[0], b.rot[1], (16 - b.rot[2][0], b.rot[2][1], b.rot[2][2])) if b.rot else None
        m.add((16 - b.to[0], b.frm[1], b.frm[2]), (16 - b.frm[0], b.to[1], b.to[2]), b.mat, rot=rot,
              emission=b.emission, name=b.name + "_w")
    m.add((5.6, 2.65, 3.2), (10.4, 3.35, 3.5), metal(["steel.0", "steel.1", "steel.2"], 1), name="chain_spine")
    m.add((6.0, 2.65, Z1 + 0.0), (10.25, 3.35, Z1 + 0.35), metal(["steel.0", "steel.1", "steel.2"], 1), name="chain_edge")
    # loose end: hangs from the lower fore corner, five links and a hook
    y = 2.3
    for k in range(5):
        if k % 2 == 0:
            m.add((9.95, y - 1.4, Z1 - 0.2), (10.3, y, Z1 + 1.2), link_face, name=f"hang{k}")
        else:
            m.add((10.0, y - 1.6, Z1 + 0.3), (10.25, y + 0.2, Z1 + 0.7), metal(["steel.0", "steel.1", "steel.2"], 1), name=f"hang{k}")
        y -= 1.2
    seg(m, (Z1 + 0.5, y + 0.2), (Z1 + 0.5, y - 1.2), 0.45, metal(VIO, 3), x=10.1, xt=0.45, name="hook_a")
    seg(m, (Z1 + 0.5, y - 1.2), (Z1 - 0.6, y - 1.9), 0.45, metal(VIO, 3), x=10.1, xt=0.45, name="hook_b")
    seg(m, (Z1 - 0.6, y - 1.9), (Z1 - 1.1, y - 1.1), 0.45, metal(VIO, 4), x=10.1, xt=0.45, name="hook_c")
    m.hold = (8.0, 4.0, 8.0)
    return m, "Hero tome (deep): violet leather boards, raised spine bands, void-steel caps, lidded void eye, chain belt with a hanging hook"


# ---------------------------------------------------------------------------- 7. BELLHAMMER - rustwood
@design("bellhammer_rustwood")
def bellhammer_rustwood():
    """Rustwood bellhammer (heavy): a corroded iron bell standing mouth-down on the haft as a mace head (raised
    sound-bow ring, rust drips and pits), a cog finial and spike on the crown, a riveted steel-tube haft with a
    gear collar, leather grip and a cog pommel."""
    m = HModel("bellhammer_rustwood")
    TUBE = ["steel.0", "steel.1", "steel.2", "steel.3"]
    # pommel cog + grip
    gear(m, -9.2, 8.0, 1.9, metal(RUST, 2), plane="xz", xt=1.2, name="pommel_gear")
    m.add((7.4, -10.4, 7.4), (8.6, -9.8, 8.6), metal(TUBE, 2), name="pommel_cap")
    m.add((7.1, -8.6, 7.1), (8.9, -0.5, 8.9), wrap(LEATHER, 1, pitch=1.5, lean=0.8), name="grip")
    ring(m, -0.75, 0.0, 1.1, metal(TUBE, 2), name="grip_collar")
    # steel tube haft with rust pits and riveted bands
    rust_haft = pits(TUBE, 2, spots=((3.0, 8.4), (7.5, 7.7), (11.0, 8.2)))
    m.add((7.3, 0.0, 7.3), (8.7, 15.5, 8.7), rust_haft, name="haft")
    for yy in (3.5, 9.0):
        m.add((7.0, yy, 7.0), (9.0, yy + 1.0, 9.0), metal(RUST, 2), name=f"band{yy}")
        for zz in (7.4, 8.6):
            m.add((9.0, yy + 0.25, zz - 0.25), (9.25, yy + 0.75, zz + 0.25), flat("steel.3"), name=f"rivet{yy}_{zz}")
    gear(m, 13.6, 8.0, 2.1, metal(RUST, 2), plane="xz", xt=1.0, name="collar_gear")
    # head: corroded iron bell standing on the haft (bell mace), mouth down over the socket
    BR = rusted_iron(spots=((22.5, 4.0), (19.6, 11.8), (17.8, 5.1), (21.2, 11.0), (24.6, 9.2)))
    layers = ((14.6, 15.6, 5.8), (15.6, 16.8, 5.2), (16.8, 18.2, 4.6), (18.2, 22.8, 4.15), (22.8, 24.0, 3.8),
              (24.0, 25.0, 3.1), (25.0, 25.8, 2.0))
    for i, (y0, y1, r) in enumerate(layers):
        mat = BR if i else by_face(metal(RUST, 1), down=lambda t: "ink.0" if (1 <= t.c < t.w - 1 and 1 <= t.r < t.h - 1) else "rust.1")
        octo(m, (8 - r, y0, 8 - r), (8 + r, y1, 8 + r), mat, "y", name=f"bell{i}")
    octo(m, (8 - 5.95, 15.6, 8 - 5.95), (8 + 5.95, 16.2, 8 + 5.95), metal(RUST, 2), "y", name="lip_band")
    m.add((7.0, 14.8, 7.0), (9.0, 15.6, 9.0), metal(TUBE, 2), name="socket")
    # crown: cog finial and a short spike on top
    gear(m, 26.3, 8.0, 1.8, metal(TUBE, 3), plane="xz", xt=0.9, name="crown_gear")
    for i, (y0, y1, r) in enumerate(((25.8, 26.9, 0.8), (26.9, 28.4, 0.55), (28.4, 29.6, 0.3))):
        m.add((8 - r, y0, 8 - r), (8 + r, y1, 8 + r), metal(TUBE, 2), name=f"spike{i}")
    m.hold = (8.0, -4.0, 8.0)
    return m, "Hero bellhammer (rustwood): corroded iron bell mace head, cog finial, riveted steel-tube haft, gear collar"


# ---------------------------------------------------------------------------- 8. BELLSTAFF - fields
@design("bellstaff_fields")
def bellstaff_fields():
    """Fields bellstaff (support, low band - honest materials, no glow): a knotted ash branch whose top is bent
    into a gallows arm, twine-lashed at the bend, a bronze handbell on a twine loop, a tied sprig of song grass."""
    m = HModel("bellstaff_fields")
    ASHW = ["wood.1", "wood.2", "wood.3", "parch.2"]
    TW = ["parch.1", "parch.2", "parch.3", "parch.4"]
    # branch: slightly bent segments, thinning upward
    pts = [(8.0, -15.0), (8.15, -6.0), (7.8, 4.0), (8.1, 14.0), (7.9, 22.5), (8.3, 26.5)]
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        seg(m, a, b, 1.75 - 0.1 * i, grain(ASHW, 1, seed=i), xt=1.75 - 0.1 * i, over=0.4, name=f"branch{i}")
    # knots (stub of a cut twig, and a living leaf pair)
    seg(m, (8.0, 9.0), (9.6, 10.6), 0.8, grain(ASHW, 1), name="twig_stub")
    m.add((7.6, 10.3, 9.4), (8.4, 10.9, 10.0), flat("wood.3"), name="twig_cut")
    for k, (a, b) in enumerate((((7.4, 16.0), (5.6, 17.6)), ((7.5, 16.4), (6.0, 18.8)))):
        seg(m, a, b, 0.9, metal(GREEN, 2, rim=False), xt=0.35, name=f"leaf{k}")
    # gallows arm out to +Z with a knob end, lashed with twine at the bend
    seg(m, (8.0, 26.2), (13.8, 27.4), 1.4, grain(ASHW, 1, axis="z"), xt=1.4, over=0.5, name="arm")
    m.add((7.15, 26.4, 13.3), (8.85, 28.2, 15.0), grain(ASHW, 1), name="arm_knob")
    m.add((6.95, 24.6, 6.95), (9.05, 27.0, 9.05), wrap(TW, 2, pitch=0.75, lean=0.0), name="lashing")
    seg(m, (8.6, 26.6), (10.4, 24.8), 0.5, flat("parch.3"), name="lash_brace")
    # twine loop + bronze bell (octagonal body, mouth down) with a clapper
    m.add((7.75, 23.2, 13.4), (8.25, 27.0, 13.9), flat("parch.3"), name="loop")
    BZ = metal(BRONZE, 2)
    bz, by = 13.65, 17.8
    for i, (y0, y1, r) in enumerate(((by, by + 0.6, 2.4), (by + 0.6, by + 2.2, 2.0), (by + 2.2, by + 3.6, 1.65),
                                     (by + 3.6, by + 4.4, 1.15), (by + 4.4, by + 5.0, 0.6))):
        octo(m, (8 - r, y0, bz - r), (8 + r, y1, bz + r), metal(BRONZE, 3) if i == 0 else BZ, "y", name=f"bell{i}")
    m.add((7.6, by - 0.9, bz - 0.4), (8.4, by + 0.1, bz + 0.4), metal(BRONZE, 1), name="clapper")
    # grip: twine wrap where the hand goes
    m.add((7.0, -2.5, 7.0), (9.0, 4.5, 9.0), wrap(TW, 2, pitch=1.0, lean=0.6), name="grip")
    # song-grass sprig tied under the lashing (two stalks, seed heads)
    for k, (a, b) in enumerate((((7.2, 24.8), (4.6, 28.6)), ((7.3, 24.6), (5.6, 29.4)))):
        seg(m, a, b, 0.35, flat("xp.1" if k else "parch.3"), x=8.9, xt=0.35, name=f"grass{k}")
    m.add((8.75, 28.2, 4.0), (9.1, 29.5, 4.9), flat("parch.4"), name="seed_a", rot=("x", -22.5, (8.9, 28.8, 4.45)))
    m.add((8.75, 29.0, 5.1), (9.1, 30.3, 5.9), flat("xp.2"), name="seed_b", rot=("x", -22.5, (8.9, 29.6, 5.5)))
    # iron-shod foot
    m.add((7.0, -15.6, 7.0), (9.0, -13.6, 9.0), metal(STEEL, 2), name="foot")
    m.hold = (8.0, 1.0, 8.0)
    return m, "Hero bellstaff (fields): knotted ash branch, twine-lashed gallows arm, bronze handbell, song-grass sprig"


from hero_kit import fan, world  # noqa: E402


def taper_chain(m, pts, t0, t1, mat_at, x=8.0, name="thong", xt_scale=1.0, over=0.3, emission=0):
    """Segment chain along pts with the cross-section tapering t0 -> t1; mat_at(i, n) picks each segment's material."""
    n = len(pts) - 1
    out = []
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = t0 + (t1 - t0) * i / max(1, n - 1)
        out.append(seg(m, a, b, th, mat_at(i, n), x=x, xt=th * xt_scale, over=over, name=f"{name}{i}", emission=emission))
    return out


# ---------------------------------------------------------------------------- 9. WHIP - belfry
@design("whip_belfry")
def whip_belfry():
    """Belfry whip (light, reach): black braided thong in an S, gold rings every few plaits, ending in a lead
    plumb weight; a short stiff stock wrapped in black leather, gold ferrule, ruby-set gold knob."""
    m = HModel("whip_belfry")
    Gm = metal(GOLD, 3)
    BRAID = ["ink.2", "ink.3", "ink.5", "ink.6"]
    # knob + ruby
    m.add((7.0, -8.5, 7.0), (9.0, -6.5, 9.0), engraved(GOLD, 2), name="knob")
    m.add((7.5, -9.25, 7.5), (8.5, -8.5, 8.5), metal(GOLD, 2), name="knob_cap")
    m.add((6.6, -8.1, 7.4), (9.4, -6.9, 8.6), gem(RUBY, "hp.3"), name="ruby")
    # stock
    m.add((7.2, -6.5, 7.2), (8.8, 3.5, 8.8), wrap(BRAID, 2, pitch=1.0, lean=1.0), name="stock")
    ring(m, -1.75, -1.25, 0.95, Gm, name="stock_ring")
    m.add((6.95, 3.5, 6.95), (9.05, 5.0, 9.05), engraved(GOLD, 2), name="ferrule")
    # thong: S-curve, tapering, plaited (alternating tones); gold ring on every 3rd joint
    pts = catmull([(8.0, 5.0), (8.6, 10.0), (11.6, 14.5), (13.4, 19.5), (12.0, 24.5), (8.2, 27.4), (4.6, 26.6),
                   (3.0, 23.6), (3.6, 20.4)], step=1.6)
    plait = lambda i, n: wrap(BRAID, 2 if i % 2 else 1, pitch=0.75, lean=1.0)
    taper_chain(m, pts, 1.3, 0.55, plait, name="thong")
    for k in range(4, len(pts) - 2, 6):
        (za, ya), (zb, yb) = pts[k], pts[k + 1]
        th = 1.3 + (0.55 - 1.3) * k / (len(pts) - 2) + 0.35
        seg(m, (za, ya), ((za + zb) / 2, (ya + yb) / 2), th, Gm, xt=th, over=0.0, name=f"gring{k}")
    # lead plumb: teardrop, dark grey, pointing along the last segment
    LEAD = ["ink.3", "steel.0", "steel.1", "steel.2"]
    (za, ya), (zb, yb) = pts[-2], pts[-1]
    dz, dy = zb - za, yb - ya
    L = (dz * dz + dy * dy) ** 0.5
    ux, uy = dz / L, dy / L
    for k, (off, th) in enumerate(((0.2, 1.0), (0.9, 1.5), (1.7, 1.35), (2.4, 0.8))):
        c0 = (zb + ux * off, yb + uy * off)
        c1 = (zb + ux * (off + 0.8), yb + uy * (off + 0.8))
        seg(m, c0, c1, th, metal(LEAD, 2), xt=th, over=0.0, name=f"plumb{k}")
    m.hold = (8.0, -1.5, 8.0)
    return m, "Hero whip (belfry): black plaited thong with gold rings, lead plumb tip, ruby-set gold knob"


# ---------------------------------------------------------------------------- 10. CHAIN SICKLE - deep
@design("chain_sickle_deep")
def chain_sickle_deep():
    """Abyssal chain sickle (light, hook): void-steel hooked blade with barbs on the inner edge and a violet
    cutting edge, a back spur, a cord-wrapped haft, and a real chain (links alternating plane) sagging from
    the pommel ring to a spiked weight split by a violet glowing crack."""
    m = HModel("chain_sickle_deep")
    VS = ["ink.1", "vio.0", "ink.4", "steel.1", "steel.2"]
    # haft
    m.add((7.2, -5.0, 7.2), (8.8, 9.5, 8.8), wrap(["ink.2", "vio.1", "vio.2", "vio.3"], 1, pitch=1.25, lean=0.7), name="haft")
    m.add((7.0, 9.5, 7.0), (9.0, 11.5, 9.0), metal(VS, 3), name="socket")
    m.add((7.0, -6.0, 7.0), (9.0, -5.0, 9.0), metal(VS, 3), name="butt")
    # blade: from the socket out to +Z, curving down into a hook
    pts = catmull([(8.0, 11.0), (11.0, 11.6), (14.0, 11.0), (16.3, 9.2), (17.4, 6.6), (17.2, 4.6)], step=1.4)

    def blade_mat(i, n):
        def f(t):
            if t.d in ("north", "south", "up", "down"):
                return "steel.2"
            # lower (inner) edge bright violet steel, upper back dark
            yy = t.v
            if yy > 0.72:
                return "vio.4" if yy > 0.86 else "vio.3"
            if yy < 0.2:
                return "ink.5"
            return "vio.1" if (t.c + i) % 7 else "vio.2"
        return f
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = 2.6 - 1.6 * i / (len(pts) - 2)
        seg(m, a, b, th, blade_mat(i, len(pts)), xt=0.8, over=0.35, name=f"blade{i}")
    # barbs along the inner edge (small diamonds pointing back toward the haft)
    for k, (zc, yc) in enumerate(((11.6, 10.0), (14.0, 9.6), (15.9, 7.9))):
        diamond(m, yc, zc, 0.75, 0.6, flat("vio.3"), name=f"barb{k}")
    # back spur
    seg(m, (8.2, 11.0), (5.2, 12.6), 1.1, metal(VS, 3), xt=0.8, name="spur")
    diamond(m, 12.6, 5.0, 0.7, 0.7, flat("vio.4"), name="spur_tip")
    # pommel ring (face-on)
    def link(t):
        if t.c in (0, t.w - 1) or t.r in (0, t.h - 1):
            return "steel.2" if t.r == 0 else ("steel.1" if t.c == 0 else "vio.1")
        return None
    m.add((7.8, -7.6, 7.1), (8.2, -6.0, 8.9), link, name="pommel_ring")
    # chain: sag down and toward -Z, links alternate face-on (YZ) / edge-on (XY)
    cpts = catmull([(8.0, -7.4), (7.4, -10.0), (6.0, -12.0), (4.0, -13.0), (2.0, -12.4)], step=1.25)
    for i, (a, b) in enumerate(zip(cpts, cpts[1:])):
        if i % 2 == 0:
            seg(m, a, b, 1.0, link, x=8.0, xt=0.4, over=0.25, name=f"link{i}")
        else:
            seg(m, a, b, 0.4, metal(["ink.2", "steel.0", "steel.1"], 1), x=8.0, xt=1.0, over=0.25, name=f"link{i}")
    # weight: spiked void orb with a glowing crack
    wz, wy = 1.0, -12.2
    octo(m, (7.0, wy - 1.0, wz - 1.0), (9.0, wy + 1.0, wz + 1.0), metal(VS, 2), "x", name="weight")
    m.add((6.9, wy - 0.2, wz - 1.05), (9.1, wy + 0.2, wz + 1.05), flat("vio.4"), emission=10, name="crack")
    for k, (dz, dy) in enumerate(((0, 1.6), (0, -1.6), (-1.6, 0))):
        diamond(m, wy + dy, wz + dz, 0.55, 0.7, flat("steel.2"), name=f"wspike{k}")
    m.hold = (8.0, 2.0, 8.0)
    return m, "Hero chain sickle (deep): barbed void-steel hook with a violet edge, real chain to a cracked spiked weight"


import math  # noqa: E402


# ---------------------------------------------------------------------------- 11. WAR FAN - rustwood
@design("war_fan_rustwood")
def war_fan_rustwood():
    """Rustwood iron war fan (tessen): eleven blackened iron plates riveted on steel ribs, a rust rim with
    saw teeth on every third rib, a cog painted across the plates, heavy guard sticks (one with a blade
    catcher hook), a gear rivet at the pivot and a leather-wrapped closed-stick grip."""
    m = HModel("war_fan_rustwood")
    pz, py = 8.0, 6.0
    R, rin = 14.0, 4.2
    n, a0, a1 = 11, -62.0, 62.0
    step = (a1 - a0) / (n - 1)

    def leaf(i, r, p, z, y, t):
        fold = t.c == (0 if t.d == "west" else t.w - 1)
        if r > R - 1.1:
            return "rust.3" if fold else ("rust.2" if r > R - 0.55 else "rust.1")
        if r < rin + 0.6:
            return "steel.2" if fold else "steel.1"
        if fold:
            return "steel.1"
        # painted cog across the plates
        gz, gy = pz, py + 9.2
        gr = math.hypot(z - gz, y - gy)
        ga = math.degrees(math.atan2(z - gz, y - gy)) % 45
        if gr < 0.9:
            return "bronze.3"
        if 1.6 < gr < 2.5 or (2.5 <= gr < 3.1 and 12 < ga < 33):
            return "bronze.2" if (z < gz) else "bronze.1"
        return "ink.4" if i % 2 else "ink.5"
    fan(m, (pz, py), R, a0, a1, n, leaf, x0=7.0, dx=0.2, t=0.3, name="plate", edge="steel.1", whole=True)
    # saw teeth beyond the rim on every third rib
    for i in range(1, n, 3):
        ph = math.radians(a0 + step * i)
        tz, ty = pz + math.sin(ph) * (R + 0.4), py + math.cos(ph) * (R + 0.4)
        diamond(m, ty, tz, 0.9, 0.5, metal(STEEL, 3, rim=False), x=7.0 + 0.2 * i, name=f"tooth{i}")
    # guard sticks (front and back), heavy steel; the front one carries a blade-catcher hook
    GS = metal(STEEL, 2)
    for ang, x, nm in ((a0, 6.65, "guard_back"), (a1, 7.0 + 0.2 * (n - 1) + 0.35, "guard_front")):
        tip = (pz + math.sin(math.radians(ang)) * (R + 0.2), py + math.cos(math.radians(ang)) * (R + 0.2))
        seg(m, (pz, py), tip, 1.1, GS, x=x, xt=0.6, over=0.4, name=nm)
        for rr in (6.0, 10.5):
            rz, ry = pz + math.sin(math.radians(ang)) * rr, py + math.cos(math.radians(ang)) * rr
            m.add((x - 0.45, ry - 0.3, rz - 0.3), (x + 0.45, ry + 0.3, rz + 0.3), flat("rust.3"), name=f"{nm}_rivet{rr}")
    hz, hy = pz + math.sin(math.radians(a1)) * 9.0, py + math.cos(math.radians(a1)) * 9.0
    seg(m, (hz, hy), (hz + 1.6, hy + 1.9), 0.8, GS, x=9.35, xt=0.6, name="catcher")
    # pivot gear rivet (axis X) through the stack
    gear(m, py, pz, 1.25, metal(RUST, 2), x=8.0, xt=3.4, teeth=8, name="pivot_gear")
    m.add((6.3, py - 0.45, pz - 0.45), (9.7, py + 0.45, pz + 0.45), flat("bronze.3"), name="pivot_pin")
    # closed-stick grip below the pivot
    m.add((6.9, -4.5, 7.0), (9.1, py - 0.6, 9.0), wrap(LEATHER, 1, pitch=1.25, lean=0.7), name="grip")
    m.add((6.7, -5.5, 6.8), (9.3, -4.5, 9.2), metal(STEEL, 2), name="grip_cap")
    m.add((7.75, -6.6, 7.4), (8.25, -5.5, 8.6), metal(RUST, 2), name="cap_loop")
    m.hold = (8.0, 0.0, 8.0)
    return m, "Hero war fan (rustwood): blackened iron plates on steel ribs, rust rim with saw teeth, cog emblem, gear pivot"


# ---------------------------------------------------------------------------- 12. TWIN FANS - resonant
@design("twin_fans_resonant")
def twin_fans_resonant():
    """Resonant twin fans (light, paired): two small fans opened away from each other from one shared pivot
    (a butterfly silhouette), cyan silk with a gold rim and an inner gold line, a resonance crystal at every
    rib tip, gold sticks, the two grips bound by a cyan cord with a gold bead tassel."""
    m = HModel("twin_fans_resonant")
    pz, py = 8.0, 5.0
    R, rin = 11.0, 3.2

    def leaf_for(a0, a1, n):
        step = (a1 - a0) / (n - 1)

        def leaf(i, r, p, z, y, t):
            fold = t.c == (0 if t.d == "west" else t.w - 1)
            if r > R - 0.7:
                return "gold.5" if fold else ("gold.4" if r > R - 0.35 else "gold.3")
            if r < rin + 0.5:
                return "gold.2"
            if abs(r - (rin + 1.6)) < 0.3:
                return "gold.3"
            if fold:
                return "cyan.5"
            # resonance rings painted on the silk (two arcs)
            if abs(r - 7.6) < 0.25:
                return "cyan.5"
            return "cyan.4" if i % 2 else "cyan.3"
        return leaf
    for k, (a0, a1, x0, dx) in enumerate(((-100.0, -12.0, 6.6, -0.18), (12.0, 100.0, 9.4, 0.18))):
        n = 7
        fan(m, (pz, py), R, a0, a1, n, leaf_for(a0, a1, n), x0=x0, dx=dx, t=0.28, name=f"fan{k}", edge="gold.2", whole=True)
        step = (a1 - a0) / (n - 1)
        for i in range(n):
            ph = math.radians(a0 + step * i)
            tz, ty = pz + math.sin(ph) * (R + 0.35), py + math.cos(ph) * (R + 0.35)
            diamond(m, ty, tz, 0.6, 0.6, flat("cyan.5" if i % 2 else "cyan.4"), x=x0 + dx * i, emission=12, name=f"tip{k}_{i}")
        for ang, nm in ((a0, "outer"), (a1, "inner")):
            tip = (pz + math.sin(math.radians(ang)) * R, py + math.cos(math.radians(ang)) * R)
            xs = x0 - dx * 1.5 if nm == "outer" else x0 + dx * (n + 0.5)
            seg(m, (pz, py), tip, 0.8, metal(GOLD, 3), x=xs, xt=0.45, over=0.3, name=f"stick{k}_{nm}")
    # shared pivot (gold) with a cyan crystal cap
    m.add((5.6, py - 0.7, pz - 0.7), (10.4, py + 0.7, pz + 0.7), metal(GOLD, 3), name="pivot")
    diamond(m, py, pz, 0.9, 5.2, flat("cyan.4"), emission=12, name="pivot_gem")
    # the two closed-stick grips, side by side, bound together by a cyan cord
    m.add((6.3, -4.0, 7.1), (7.7, py - 0.7, 8.9), metal(GOLD, 2), name="grip_a")
    m.add((8.3, -4.0, 7.1), (9.7, py - 0.7, 8.9), metal(GOLD, 2), name="grip_b")
    m.add((6.1, -0.5, 6.9), (9.9, 1.5, 9.1), wrap(CYAN, 2, pitch=0.5, lean=0.0), name="cord")
    seg(m, (8.6, -0.2), (9.6, -3.4), 0.5, flat("cyan.3"), x=10.0, xt=0.4, name="tassel_cord")
    diamond(m, -3.9, 9.7, 0.7, 0.9, metal(GOLD, 3, rim=False), x=10.0, name="tassel_bead")
    seg(m, (9.7, -4.5), (9.9, -6.6), 0.7, flat("cyan.4"), x=10.0, xt=0.5, name="tassel")
    m.hold = (8.0, -1.5, 8.0)
    return m, "Hero twin fans (resonant): two cyan silk fans opened from one pivot, gold rims, crystal rib tips, cord-bound grips"


# ---------------------------------------------------------------------------- 4. BOW - dunes
# Bows keep the vanilla bow layout (XY plane, limbs on the x = y diagonal bulging to the upper left, string on
# the diagonal, arrow tip to the upper left) so the vanilla bow hand poses and draw animation apply
# (weapons_a_3d.BOW_DISPLAY, grip at model (4, 11.5)). Local frame: s along the limbs, n toward the belly.
_A = (math.sqrt(0.5), math.sqrt(0.5))      # +s  (toward the upper-right tip)
_B = (-math.sqrt(0.5), math.sqrt(0.5))     # +n  (toward the bulge / arrow tip)
_C = (7.55, 7.95)                           # string centre at rest


def _bp(s, n):
    return (_C[0] + s * _A[0] + n * _B[0], _C[1] + s * _A[1] + n * _B[1])


def bow_dunes(pull=None):
    """Dunes recurve (ranged): sandstone riser with a bronze arrow shelf and sand-cloth grip, laminated
    sand-gold limbs (dark bronze belly stripe) that bend back and recurve at the tips, sea-glass tip knobs
    holding the string nocks, a sand tassel on the lower limb. pull = None / 0 / 1 / 2 (draw states)."""
    ident = "bow_dunes" if pull is None else f"bow_dunes_pulling_{pull}"
    m = HModel(ident)
    draw = {None: 0.0, 0: 2.6, 1: 3.8, 2: 5.0}[pull]
    flex = {None: 0.0, 0: 0.5, 1: 0.8, 2: 1.1}[pull]
    # limb centre line (s, n): riser at n = 5, limbs back to n ~ 1.8, tips recurve forward to n ~ 3
    def limb(sg):
        pts = [(0.0, 5.0), (2.6, 4.9), (5.4, 4.2), (8.0, 3.0 - flex * 0.6), (10.0, 2.0 - flex), (11.4, 2.2 - flex),
               (12.4, 3.2 - flex * 0.8)]
        return [(sg * s * (1 - flex * 0.02), n) for s, n in pts]
    LAM = ["bronze.1", "gold.2", "gold.3", "parch.4"]
    BELLY = ["bronze.0", "bronze.1", "bronze.2"]
    for sg, nm in ((1, "up"), (-1, "low")):
        cl = catmull(limb(sg), step=1.3)
        for i, (a, b) in enumerate(zip(cl, cl[1:])):
            if i < 2:
                continue      # riser covers the root
            th = 1.6 - 0.07 * i
            pa, pb = _bp(*a), _bp(*b)
            seg_xy(m, pa, pb, th, metal(LAM, 2), z=8.0, zt=1.0, over=0.3, name=f"limb_{nm}{i}")
            # belly lamination: thin darker strip on the string side
            oa = _bp(a[0], a[1] - th * 0.42)
            ob = _bp(b[0], b[1] - th * 0.42)
            seg_xy(m, oa, ob, 0.35, metal(BELLY, 1, rim=False), z=8.0, zt=1.2, over=0.3, name=f"belly_{nm}{i}")
        # sea-glass tip knob at the recurve end + nock
        tz = cl[-1]
        tx, ty = _bp(*tz)
        m.add((tx - 0.75, ty - 0.75, 7.25), (tx + 0.75, ty + 0.75, 8.75), gem(["frost.0", "frost.1", "frost.2", "holy.2"], "holy.2"),
              rot=("z", 45, (tx, ty, 8.0)), name=f"glass_{nm}")
    # riser: sandstone block along the limb axis, bronze shelf, sand-cloth grip
    SANDSTONE = ["parch.1", "parch.2", "parch.3", "parch.4"]
    r0, r1 = _bp(-3.2, 5.0), _bp(3.2, 5.0)
    seg_xy(m, r0, r1, 2.2, metal(SANDSTONE, 2), z=8.0, zt=1.6, over=0.0, name="riser")
    g0, g1 = _bp(-1.6, 5.3), _bp(1.2, 5.3)
    seg_xy(m, g0, g1, 2.1, wrap(SAND, 1, pitch=0.75, lean=0.0, axis="x"), z=8.0, zt=1.9, over=0.0, name="grip")
    s0, s1 = _bp(1.2, 4.6), _bp(2.6, 4.6)
    seg_xy(m, s0, s1, 1.0, metal(BRONZE, 2), z=8.0, zt=2.1, over=0.0, name="shelf")
    for sv in (-3.4, 3.4):
        b0, b1 = _bp(sv - 0.35, 5.0), _bp(sv + 0.35, 5.0)
        seg_xy(m, b0, b1, 2.5, metal(BRONZE, 2), z=8.0, zt=1.9, over=0.0, name=f"riser_band{sv}")
    # sea-glass window in the riser (both faces)
    w0, w1 = _bp(-2.9, 5.0), _bp(-2.0, 5.0)
    seg_xy(m, w0, w1, 1.0, flat("frost.1"), z=8.0, zt=1.75, over=0.0, name="riser_glass")
    # string: nock to nock, pulled back to n = -draw at the centre
    up = _bp(*catmull(limb(1), step=1.3)[-1])
    lo = _bp(*catmull(limb(-1), step=1.3)[-1])
    tip_n = catmull(limb(1), step=1.3)[-1][1]
    mid = _bp(0.0, tip_n - 0.6 - draw * 1.6) if pull is not None else ((up[0] + lo[0]) / 2, (up[1] + lo[1]) / 2)
    STR = flat("parch.4")
    seg_xy(m, up, mid, 0.3, STR, z=8.0, zt=0.3, over=0.1, name="string_up")
    seg_xy(m, mid, lo, 0.3, STR, z=8.0, zt=0.3, over=0.1, name="string_low")
    # sand tassel hanging from the lower limb root
    t0 = _bp(-4.4, 4.6)
    seg_xy(m, t0, (t0[0] - 0.4, t0[1] - 2.6), 0.6, flat("parch.2"), z=8.9, zt=0.4, name="tassel_cord")
    m.add((t0[0] - 1.05, t0[1] - 4.4, 8.6), (t0[0] + 0.25, t0[1] - 2.6, 9.2), wrap(SAND, 2, pitch=0.5, lean=0), name="tassel")
    # nocked arrow while drawing: shaft along -n .. +n through the shelf, glass head, sand fletching
    if pull is not None:
        nb = tip_n - 0.6 - draw * 1.6
        a0, a1 = _bp(0.0, nb), _bp(0.0, 9.6)
        seg_xy(m, a0, a1, 0.4, flat("wood.2"), z=8.0, zt=0.4, over=0.0, name="arrow")
        hx, hy = _bp(0.0, 10.2)
        m.add((hx - 0.6, hy - 0.6, 7.7), (hx + 0.6, hy + 0.6, 8.3), flat("frost.2"), rot=("z", 45, (hx, hy, 8.0)), name="arrow_head")
        f0, f1 = _bp(0.0, nb + 0.3), _bp(0.0, nb + 2.0)
        seg_xy(m, f0, f1, 1.0, flat("parch.4"), z=8.0, zt=0.2, over=0.0, name="fletch")
    m.hold = (4.0, 11.5, 8.0)
    return m


@design("bow_dunes")
def _bow_dunes():
    return bow_dunes(None), "Hero bow (dunes): sandstone riser, laminated sand-gold recurve limbs, sea-glass tips, sand tassel"


for _p in (0, 1, 2):
    DESIGNS[f"bow_dunes_pulling_{_p}"] = (lambda p=_p: (bow_dunes(p), f"Hero bow (dunes) draw state {p}"))




# ---------------------------------------------------------------------------- 2. SWORD + SHIELD - tundra
# The shield rides on the far side of the sword (+X = away from the camera in first person, the outside of
# the sword arm in third person): in first person the player sees the sword in front of the shield's
# planked back; in third person, the ground and item frames the blue face with the white frost oath shows.
SHIELD_X = 9.0          # inner (back) face plane of the shield; the face plate sits at SHIELD_X .. +1


def _kite_half(v, H):
    """Half width of the kite at depth v below the top edge (quantised to whole texels)."""
    if v < 5.0:
        hw = 5.0 - 0.012 * v * v
    else:
        k = (v - 5.0) / (H - 5.0)
        hw = 4.7 * (1 - k ** 1.25)
    return max(0.5, math.floor(hw * 2 + 0.5) / 2)


def kite_shield(m, cz, top, H, xs, name="shield"):
    rows = []
    for i in range(int(H * 2)):
        v = i * 0.5
        hw = _kite_half(v + 0.25, H)
        if rows and rows[-1][2] == hw:
            rows[-1][1] = v + 0.5
        else:
            rows.append([v, v + 0.5, hw])

    def hq(v):
        for a, b, hw in rows:
            if a <= v < b:
                return hw
        return 0.0
    sy = top - 5.5                          # snowflake / boss centre (on a texel boundary)

    def snow(t):
        a = (t.z - cz) * 2                  # texel-centre coordinates (half integers)
        b = (t.y - sy) * 2
        aa, bb = abs(a), abs(b)
        arm = (aa < 1 and bb <= 7.5) or (bb < 1 and aa <= 7.5)
        tip = arm and max(aa, bb) > 6.5
        diag = aa == bb and 2.5 <= aa <= 3.5
        branch = False
        for p, q in ((aa, bb), (bb, aa)):        # V branches on the four axis arms
            if (p, q) in ((1.5, 4.5), (2.5, 5.5)):
                branch = True
        if tip:
            return "frost.1"
        if arm or diag or branch:
            return "holy.2"
        return None

    def face(front):
        def f(t):
            v = top - t.y
            u = abs(t.z - cz)
            hw = hq(v)
            rim = u > hw - 0.5 or v < 0.5 or hq(v + 0.5) < u + 0.25 or hq(v - 0.5) < u + 0.25
            if rim:
                return "steel.3" if (t.z < cz and v < H * 0.6) or v < 0.5 else "steel.2"
            if front:
                s = snow(t)
                if s:
                    return s
                if v < 1.0 or hq(v - 0.5) < u + 0.75:
                    return "rare.3" if v < 1.0 else "rare.2"
                return "rare.2" if v < H * 0.45 else "rare.1"
            # back: vertical planks with dark seams
            col = int((t.z - cz + 6) // 2.5)
            if abs(((t.z - cz + 6) % 2.5)) < 0.5:
                return "wood.0"
            return "wood.2" if col % 2 else "wood.1"
        return f
    front_d, back_d = "east", "west"

    def mat(t):
        if t.d == front_d:
            return face(True)(t)
        if t.d == back_d:
            return face(False)(t)
        if t.d == "up":
            return "steel.3"
        if t.d == "down":
            return "steel.1"
        return "steel.2"
    for a, b, hw in rows:
        m.add((xs, top - b, cz - hw), (xs + 1.0, top - a, cz + hw), mat, name=f"{name}_row{a:g}")
    # steel boss over the oath, ridge down to the point, frost studs at the shoulders
    m.add((xs + 1.0, sy - 0.75, cz - 0.75), (xs + 1.75, sy + 0.75, cz + 0.75), metal(BRIGHT, 2), name=f"{name}_boss")
    m.add((xs + 1.75, sy - 0.25, cz - 0.25), (xs + 2.0, sy + 0.25, cz + 0.25), flat("holy.2"), name=f"{name}_boss_cap")
    m.add((xs + 1.0, top - H + 1.5, cz - 0.25), (xs + 1.4, sy - 4.0, cz + 0.25), metal(STEEL, 3), name=f"{name}_ridge")
    for zz in (cz - 3.75, cz + 3.75):
        m.add((xs + 1.0, top - 1.5, zz - 0.25), (xs + 1.4, top - 1.0, zz + 0.25), flat("frost.2"), name=f"{name}_stud{zz:g}")
    # back: two leather enarmes straps with bronze buckles (the forearm goes through them)
    for yy in (sy + 1.5, sy - 3.5):
        m.add((xs - 0.35, yy - 0.5, cz - 3.0), (xs, yy + 0.5, cz + 3.0), by_face(tone(LEATHER, 1), up=tone(LEATHER, 2)), name=f"{name}_strap{yy:g}")
        m.add((xs - 0.5, yy - 0.6, cz + 1.5), (xs - 0.2, yy + 0.6, cz + 2.2), metal(BRONZE, 2), name=f"{name}_buckle{yy:g}")


@design("sword_shield_tundra")
def sword_shield_tundra():
    """Frost oath (tundra): a light arming sword of pale frost steel (acute stepped point, frost fuller,
    straight guard with ice-crystal finials, blue wrapped grip, faceted ice pommel) carried with a blue kite
    shield strapped behind it: white eight-arm frost oath round a steel boss, ridge to the point, planked back."""
    m = HModel("sword_shield_tundra")
    FROSTSTEEL = ["steel.1", "steel.2", "steel.3", "frost.2", "physical.2"]
    # --- shield first (far side)
    kite_shield(m, 8.0, 5.0, 16.0, SHIELD_X)
    # --- pommel: faceted ice crystal on a steel collar
    m.add((7.4, -7.0, 7.4), (8.6, -6.25, 8.6), metal(STEEL, 2), name="pommel_collar")
    diamond(m, -8.1, 8.0, 1.35, 1.3, gem(ICE, "holy.2"), name="pommel_ice")
    m.add((7.7, -10.0, 7.75), (8.3, -9.1, 8.25), gem(ICE, "holy.2"), name="pommel_point")
    # --- grip: blue cord wrap between steel ferrules
    m.add((7.3, -6.25, 7.3), (8.7, 0.0, 8.7), wrap(["ink.2", "mp.0", "mp.1", "mp.2"], 2, pitch=1.0, lean=0.5), name="grip")
    ring(m, -0.25, 0.5, 0.95, metal(STEEL, 2), name="ferrule")
    # --- guard: straight bar, a blue stone in the block, ice finials
    m.add((7.25, 0.5, 4.25), (8.75, 1.5, 11.75), metal(FROSTSTEEL, 2), name="guard_bar")
    m.add((7.0, 0.25, 7.0), (9.0, 2.0, 9.0), metal(FROSTSTEEL, 2), name="guard_block")
    m.add((6.8, 0.75, 7.5), (9.2, 1.75, 8.5), gem(["mp.0", "mp.1", "mp.2", "mp.3"], "holy.2"), name="guard_stone")
    for zc, nm in ((3.75, "l"), (12.25, "r")):
        diamond(m, 1.0, zc, 1.0, 1.2, gem(ICE, "holy.2"), name=f"finial_{nm}")
    # --- blade: edge layer, fuller layer, stepped acute point
    Y0, Y1 = 2.0, 21.0
    def edge(t):
        if t.d in ("east", "west"):
            if t.c in (0, t.w - 1):
                return "frost.2"
            return "steel.3"
        return "frost.2"
    m.add((7.75, Y0, 6.5), (8.25, Y1, 9.5), edge, name="blade_edge")

    def fuller(t):
        if t.d in ("east", "west"):
            return "frost.1" if t.y < Y1 - 3 else "steel.3"
        return "steel.3"
    m.add((7.6, Y0, 7.5), (8.4, Y1 - 1.0, 8.5), fuller, name="blade_fuller")
    for i, hw in enumerate((1.0, 0.5)):
        m.add((7.75, Y1 + i * 1.0, 8 - hw), (8.25, Y1 + (i + 1) * 1.0, 8 + hw), edge, name=f"tip{i}")
    m.add((7.8, Y1 + 2.0, 7.75), (8.2, Y1 + 2.5, 8.25), flat("frost.2"), name="tip_point")
    # ricasso collar: frost-steel langets over the blade root
    m.add((7.45, 1.5, 7.0), (8.55, 3.5, 9.0), metal(FROSTSTEEL, 2), name="langet")
    m.hold = (8.0, -3.0, 8.0)
    return m, "Hero sword and shield (tundra): frost-steel arming sword with ice pommel, blue kite shield with white frost oath"


# ---------------------------------------------------------------------------- 3. DAGGERS - mire
def kris(m, base_y, sgn, name, length=9.0):
    """Wavy soot-steel kris pointing along sgn*Y from base_y: asymmetric ganja (guard) with a hooked spur,
    a venom-green groove down the wave, cloth-wrapped grip, bronze toad-head pommel with green eyes."""
    SOOT = ["ink.2", "ink.3", "ash.1", "ash.2", "ash.3"]
    Y = lambda d: base_y + sgn * d
    lo = lambda a, b: (min(a, b), max(a, b))
    # pommel (toad head) + eyes
    a, b = lo(Y(-4.6), Y(-3.4))
    m.add((7.1, a, 7.2), (8.9, b, 8.8), metal(BRONZE, 2), name=f"{name}_pommel")
    a, b = lo(Y(-4.3), Y(-3.8))
    m.add((6.9, a, 7.4), (9.1, b, 7.9), flat("xp.2"), name=f"{name}_eyes", emission=6)
    a, b = lo(Y(-5.0), Y(-4.6))
    m.add((7.5, a, 7.5), (8.5, b, 8.5), metal(BRONZE, 1), name=f"{name}_pommel_cap")
    # grip: grey-green cloth wrap
    a, b = lo(Y(-3.4), Y(-0.5))
    m.add((7.35, a, 7.35), (8.65, b, 8.65), wrap(["ink.2", "uncommon.0", "leather.1", "leather.2"], 2, pitch=0.75, lean=0.5), name=f"{name}_grip")
    a, b = lo(Y(-0.5), Y(0.0))
    m.add((7.2, a, 7.2), (8.8, b, 8.8), metal(BRONZE, 2), name=f"{name}_ferrule")
    # ganja: asymmetric, long spur on +Z hooking back toward the hand
    a, b = lo(Y(0.0), Y(1.0))
    m.add((7.4, a, 6.25), (8.6, b, 10.5), metal(SOOT, 3), name=f"{name}_ganja")
    seg(m, (10.5, Y(0.5)), (11.4, Y(-0.6)), 0.8, metal(SOOT, 3), xt=1.0, over=0.2, name=f"{name}_spur")
    # wavy blade: segment chain with a venom groove chain on top (both faces)
    def blade(t):                    # soot steel, honed edges bright, a dark line inside each edge
        if t.d in ("east", "west"):
            if t.c in (0, t.w - 1):
                return "ash.4"
            if t.w >= 4 and t.c in (1, t.w - 2):
                return "ash.1"
            return "ash.2"
        return "ash.3"
    pts = []
    n = 7
    for i in range(n + 1):
        d = 1.0 + length * i / n
        z = 8.0 + (0.55 * math.sin(i * math.pi / 2 + 0.3) if i < n else 0.0)
        pts.append((z, Y(d)))
    for i, (p, q) in enumerate(zip(pts, pts[1:])):
        t = 1.7 - 1.15 * i / (n - 1)
        seg(m, p, q, t, blade, xt=0.5, over=0.3, name=f"{name}_blade{i}")
        if 1 <= i < n - 2:
            seg(m, p, q, 0.5, flat("xp.1"), xt=0.62, over=0.1, name=f"{name}_venom{i}", emission=4)


@design("daggers_mire")
def daggers_mire():
    """Plague-toad twin krises (mire): two wavy soot-steel krises joined pommel to pommel by a knotted cord;
    one is held, the other hangs point-down from the fist, so the pair reads at any distance. Venom grooves
    glow faintly green; asymmetric hooked guards; bronze toad-head pommels with green eyes."""
    m = HModel("daggers_mire")
    kris(m, 7.0, +1, "upper")
    kris(m, -7.5, -1, "lower", length=8.0)
    # cord between the pommels: three knotted links of dark cord, slightly swung to -Z
    pts = [(8.0, 2.0), (7.6, 0.9), (7.3, -0.4), (7.5, -1.6), (8.0, -2.5)]
    for i, (p, q) in enumerate(zip(pts, pts[1:])):
        seg(m, p, q, 0.45, tone(["ink.2", "ink.3", "leather.0"], 1 + i % 2), xt=0.45, over=0.15, name=f"cord{i}")
    for i, (zz, yy) in enumerate(pts[1:-1]):
        m.add((8.0 - 0.4, yy - 0.35, zz - 0.4), (8.0 + 0.4, yy + 0.35, zz + 0.4), tone(["ink.2", "leather.0", "leather.1"], 1), name=f"knot{i}")
    m.shift(dy=1.0)
    m.hold = (8.0, 6.0, 8.0)
    return m, "Hero daggers (mire): twin wavy krises linked pommel to pommel, venom-green grooves, toad-head pommels"
