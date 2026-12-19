"""Band weapons, batch A families: greatsword, sword and shield, daggers, bow (+ the batch A set weapons).

Family frames follow the hero weapon of the family (hero_designs.py): same hold point, blade length and
asymmetric-ornament slot, so hero_display.PRESETS fits every band. Band = material language and structure
step (docs/ART.md "밴드 진행 규칙"): fields/rustwood honest parts, dunes/tundra refined + element parts,
mire/deep deformed shapes + one glowing line, belfry ornament structure, resonant detached floating parts.
"""
from __future__ import annotations

import math

from band_reg import *  # noqa: F401,F403
from band_reg import reg, ICONS

# ============================================================================ shared greatsword parts
GS_HOLD = (8.0, -4.0, 8.0)


def blade3(m, y0, y1, z0, z1, edge, flat_, spine=None, spine_w=2.5, spine_y1=None, xt=(0.6, 1.1, 1.6), name="blade"):
    """Three-layer blade: sharpened edge (thinnest, full width), flat (1 unit in from each edge), spine."""
    m.add((8 - xt[0] / 2, y0, z0), (8 + xt[0] / 2, y1, z1), edge, name=f"{name}_edge")
    m.add((8 - xt[1] / 2, y0, z0 + 1), (8 + xt[1] / 2, y1, z1 - 1), flat_, name=f"{name}_flat")
    if spine:
        zc = (z0 + z1) / 2
        m.add((8 - xt[2] / 2, y0, zc - spine_w / 2), (8 + xt[2] / 2, spine_y1 or y1 - 4, zc + spine_w / 2), spine,
              name=f"{name}_spine")


def tip3(m, yc, half, edge, flat_, xt=(0.6, 1.1, 1.6), spine=None, spine_y=None, zc=8.0):
    """Diamond point (90 degrees - heavy blades) continuing the three layers."""
    diamond(m, yc, zc, half, xt[0] - 0.12, edge, name="tip_edge")
    diamond(m, yc, zc, half - 1.0, xt[1] - 0.12, flat_, name="tip_flat")
    if spine:
        diamond(m, spine_y, zc, 1.25, xt[2] - 0.12, spine, name="tip_spine")


def flat_line(ramp, base=2, line=1, lit=3):
    """Blade flat: shadow line where the bevel meets the flat, plain field otherwise."""
    def f(t):
        if t.d in ("east", "west"):
            if t.c in (0, t.w - 1):
                return clamp(ramp, line)
            return clamp(ramp, base)
        return clamp(ramp, lit)
    return f


def fuller(ramp, base=2, groove=1, z0=7.25, z1=8.75, y1=99.0, lit=3):
    """Blade flat with a dark fuller groove (lit lower lip) between z0..z1."""
    def f(t):
        if t.d in ("east", "west"):
            if t.c in (0, t.w - 1):
                return clamp(ramp, groove)
            if z0 <= t.z <= z1 and t.y < y1:
                return clamp(ramp, groove) if t.z < (z0 + z1) / 2 + 0.3 else clamp(ramp, base + 1)
            return clamp(ramp, base)
        return clamp(ramp, lit)
    return f


def curve_chain(m, pts, t0, t1, mat, x=8.0, xt0=None, xt1=None, name="c", over=0.3, emission=0):
    n = len(pts) - 1
    out = []
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        k = i / max(1, n - 1)
        th = t0 + (t1 - t0) * k
        xt = (xt0 if xt0 is not None else th) + ((xt1 if xt1 is not None else th) - (xt0 if xt0 is not None else th)) * k
        out.append(seg(m, a, b, th, mat, x=x, xt=xt, over=over, name=f"{name}{i}", emission=emission))
    return out


def grip2(m, y0, y1, mat, r=0.9, ring_mat=None, ring_y=None, name="grip"):
    """Two-hand grip; optional ring between the hands."""
    m.add((8 - r, y0, 8 - r), (8 + r, y1, 8 + r), mat, name=name)
    if ring_mat is not None and ring_y is not None:
        ring(m, ring_y - 0.375, ring_y + 0.375, r + 0.2, ring_mat, name=f"{name}_ring")


def hang_strap(m, z, y_top, length, mat, end_mat=None, x=8.0, w=0.6, name="strap"):
    m.add((x - 0.3, y_top - length, z - w / 2), (x + 0.3, y_top, z + w / 2), mat, name=name)
    if end_mat:
        m.add((x - 0.4, y_top - length - 0.8, z - w / 2 - 0.1), (x + 0.4, y_top - length, z + w / 2 + 0.1), end_mat,
              name=f"{name}_end")


# ---------------------------------------------------------------------------- greatsword_fields
@reg("greatsword_fields", "greatsword", "a")
def greatsword_fields():
    """Farmhand's greatsword: broad plain iron blade (one shadow line, no fuller), ash-wood crossbar pegged
    with iron caps, an iron collar over the blade root, tan leather grip split by a twine ring, an octagonal
    iron disc pommel; a leather thong knotted round the left crossbar end."""
    m = HModel("greatsword_fields")
    W = grain(ASHWOOD, 1, axis="z", seed=1)
    # pommel: octagonal disc seen face-on in hand, peen knob
    octo(m, (7.0, -13.0, 6.25), (9.0, -10.0, 9.75), metal(IRON, 2), "x", name="pommel")
    m.add((7.5, -13.75, 7.5), (8.5, -13.0, 8.5), metal(IRON, 3), name="peen")
    grip2(m, -10.0, -1.5, wrap(TAN, 1, pitch=1.5, lean=0.6), r=0.9, ring_mat=wrap(TWINE, 2, pitch=0.5, lean=0.0), ring_y=-6.0)
    # crossbar: straight ash bar, iron end caps (pegs show on the broad faces)
    m.add((6.9, -1.5, 2.5), (9.1, 0.5, 13.5), W, name="crossbar")
    for z0, nm in ((1.75, "cap_l"), (13.5, "cap_r")):
        m.add((6.75, -1.7, z0), (9.25, 0.7, z0 + 0.75), metal(IRON, 2), name=nm)
    for zz in (5.0, 11.0):
        m.add((6.7, -0.75, zz - 0.3), (9.3, -0.15, zz + 0.3), flat("steel.1"), name=f"peg{zz}")
    m.add((7.0, 0.5, 6.0), (9.0, 2.0, 10.0), metal(IRON, 2), name="collar")
    # blade: plain broad iron (edge + flat with one shadow line), 90-degree point
    blade3(m, 1.0, 25.5, 4.5, 11.5, edge_bevel(IRON, 4.5, 11.5, band=0.75, base=3, hot=3), flat_line(IRON, 3, 2, 4))
    tip3(m, 25.5, 3.5, diamond_bevel(IRON, 3, 3), metal(IRON, 3, rim=False))
    # leather thong knotted on the left crossbar end (asymmetry)
    m.add((6.65, -1.75, 3.0), (9.35, 0.75, 3.6), tone(LEATHER, 1), name="thong_knot")
    seg(m, (3.3, -1.6), (2.6, -4.4), 0.5, tone(LEATHER, 2), xt=0.4, name="thong_a")
    seg(m, (3.4, -1.6), (3.9, -3.8), 0.5, tone(LEATHER, 1), xt=0.4, name="thong_b")
    m.hold = GS_HOLD
    return m, "Band greatsword (fields): broad plain iron blade, pegged ash crossbar, iron disc pommel, leather thong"


def rust_bloom(blobs, base=("steel.1", "steel.2", "steel.3")):
    """Steel going to rust: plain steel flat, rust blooms at fixed (y, z, r) spots - rust.1 core, rust.2 ring,
    one rust.3 texel catching the light on top - and a short drip running down from each bloom."""
    def f(t):
        if t.d in ("east", "west"):
            for (by, bz, r) in blobs:
                d = math.hypot((t.y - by), (t.z - bz))
                if d < r * 0.55:
                    return "rust.1"
                if d < r:
                    return "rust.3" if (t.y > by and abs(t.z - bz) < 0.3) else "rust.2"
                if abs(t.z - bz) < 0.26 and by - r - 1.6 < t.y < by - r + 0.2:
                    return "rust.1"
            if t.c in (0, t.w - 1):
                return base[0]
            return base[1]
        return base[2]
    return f


# ---------------------------------------------------------------------------- greatsword_rustwood
@reg("greatsword_rustwood", "greatsword", "a")
def greatsword_rustwood():
    """Rustwood greatsword: corroded iron blade (rust drips from the guard, pits) with a bright honed edge and
    a saw-toothed back on the +Z edge, a bolted bronze guard block with square bolt heads, a cog pommel seen
    face-on, dark leather grip; a small cog bolted to the left guard end."""
    m = HModel("greatsword_rustwood")
    gear(m, -12.2, 8.0, 2.0, metal(RUST, 2), x=8.0, xt=1.4, teeth=8, name="pommel_gear")
    m.add((7.0, -12.9, 7.3), (9.0, -11.5, 8.7), flat("bronze.3"), name="pommel_axle")
    grip2(m, -10.0, -1.5, wrap(DARKLEATHER, 2, pitch=1.25, lean=0.7), r=0.9, ring_mat=metal(BRONZE, 2), ring_y=-6.0)
    # bolted bronze guard: thick block + flat arms, bolt heads on both faces
    m.add((6.4, -1.5, 5.5), (9.6, 1.25, 10.5), metal(BRONZE, 2), name="guard_block")
    m.add((6.9, -1.0, 2.5), (9.1, 0.75, 13.5), metal(BRONZE, 1), name="guard_arms")
    for zz in (3.4, 6.4, 9.6, 12.6):
        m.add((6.25, -0.5, zz - 0.35), (9.75, 0.2, zz + 0.35), flat("steel.2"), name=f"bolt{zz}")
    BL = rust_bloom(((6.0, 9.6, 1.3), (12.5, 6.6, 1.0), (17.5, 9.2, 0.9), (21.5, 7.0, 1.1), (3.0, 7.2, 0.8)))

    def edge(t):
        if t.d in ("east", "west") and (t.z < 5.2 or t.z > 10.8):
            return "steel.3" if (t.z < 4.8 or t.z > 11.2) else "steel.2"
        return BL(t)
    blade3(m, 1.25, 25.0, 4.5, 11.5, edge, BL, xt=(0.6, 1.2, 1.6))
    tip3(m, 25.0, 3.5, diamond_bevel(STEEL, 2, 3), metal(RUST, 1, rim=False))
    # saw teeth on the back (+Z) edge, pointing toward the tip
    for k, yy in enumerate((7.0, 10.0, 13.0, 16.0, 19.0)):
        seg(m, (11.3, yy - 0.9), (12.6, yy + 0.4), 0.8, metal(STEEL, 2, rim=False), xt=0.5, over=0.1, name=f"tooth{k}")
    # bolted cog on the left guard end (asymmetry)
    gear(m, 0.0, 2.3, 1.3, metal(RUST, 2), x=8.0, xt=2.4, teeth=6, name="side_cog")
    m.add((6.6, -0.35, 1.95), (9.4, 0.35, 2.65), flat("bronze.3"), name="side_cog_bolt")
    m.hold = GS_HOLD
    return m, "Band greatsword (rustwood): corroded iron blade with saw back, bolted bronze guard, cog pommel"


# ---------------------------------------------------------------------------- greatsword_dunes
def _belly(y, y0, y1, w0, wmax, ypk):
    """Half width of a bellied blade at y: w0 at the root, widest wmax at ypk, closing to 0 at y1."""
    if y < ypk:
        k = (y - y0) / (ypk - y0)
        return w0 + (wmax - w0) * math.sin(k * math.pi / 2)
    k = (y - ypk) / (y1 - ypk)
    return wmax * math.cos(k * math.pi / 2) ** 0.8


def rows_blade(m, y0, y1, half, xt, mat, zc=8.0, step=0.5, name="row", min_hw=0.25):
    """Stack of boxes, one per ``step`` of height, half width half(y) quantised to texels (merged runs)."""
    runs = []
    y = y0
    while y < y1 - 1e-6:
        hw = max(min_hw, math.floor(half(y + step / 2) * 2 + 0.5) / 2)
        if runs and runs[-1][2] == hw:
            runs[-1][1] = y + step
        else:
            runs.append([y, y + step, hw])
        y += step
    for a, b, hw in runs:
        m.add((8 - xt / 2, a, zc - hw), (8 + xt / 2, b, zc + hw), mat, name=f"{name}{a:g}")
    return runs


@reg("greatsword_dunes", "greatsword", "a")
def greatsword_dunes():
    """Dune glass greatsword: a bellied sea-glass blade (narrow at the root, widest two thirds up) cast round
    a bronze core that stops short of the point, a sun glint line across the glass, a bronze crescent guard
    whose horns sweep up toward the blade, sand-cloth grip, an amber bead pommel in a bronze cup; an amber
    bead and sand tassel hang from the left horn."""
    m = HModel("greatsword_dunes")
    y0, y1 = 1.0, 28.0
    half = lambda y: _belly(y, y0, y1, 2.25, 4.25, 18.5)

    def glass(t):
        if t.d not in ("east", "west"):
            return "frost.1"
        hw = half(t.y)
        u = abs(t.z - 8.0)
        if u > hw - 0.5:
            return "frost.2"                           # bright honed glass edge
        if abs((t.z - 8.0) + (t.y - 15.0) * 0.5) < 0.3 and 10 < t.y < 24:
            return "holy.2"                            # sun glint across the face
        return "cyan.4" if u > hw - 1.25 else "cyan.3"
    rows_blade(m, y0, y1, half, 0.6, glass, name="glass")
    rows_blade(m, y0, 22.0, lambda y: min(1.0, half(y) - 1.5) if half(y) > 2.0 else 0.25, 1.3,
               metal(BRONZE, 2, rim=False), name="core")
    # crescent guard: two horns sweeping up toward the blade
    m.add((6.6, -1.25, 6.0), (9.4, 1.0, 10.0), metal(BRONZE, 2), name="guard_block")
    for sgn, nm in ((1, "r"), (-1, "l")):
        pts = catmull([(8 + sgn * 1.8, 0.0), (8 + sgn * 4.5, -0.4), (8 + sgn * 6.4, 0.9), (8 + sgn * 6.6, 3.4)], step=1.4)
        curve_chain(m, pts, 1.5, 0.8, metal(["bronze.1", "bronze.2", "bronze.3", "gold.4"], 2), xt0=2.0, xt1=1.2, name=f"horn_{nm}")
    m.add((6.8, 0.6, 7.25), (9.2, 1.6, 8.75), gem(AMBER, "legendary.3"), name="guard_amber")
    grip2(m, -10.0, -1.25, wrap(SAND, 1, pitch=0.9, lean=0.5), r=0.85, ring_mat=metal(BRONZE, 2), ring_y=-6.0)
    # amber bead pommel in a bronze cup
    m.add((7.0, -11.0, 7.0), (9.0, -10.0, 9.0), metal(BRONZE, 2), name="pommel_cup")
    diamond(m, -12.3, 8.0, 1.6, 1.9, gem(AMBER, "legendary.3"), name="pommel_amber")
    m.add((7.6, -14.4, 7.6), (8.4, -13.6, 8.4), metal(BRONZE, 3), name="pommel_knob")
    # amber bead + tassel from the left horn (asymmetry)
    seg(m, (1.4, 3.0), (1.2, 0.6), 0.35, flat("parch.3"), xt=0.35, name="tassel_cord")
    diamond(m, 0.1, 1.2, 0.8, 1.0, gem(AMBER, "legendary.3"), name="tassel_bead")
    m.add((7.6, -3.0, 0.8), (8.4, -0.6, 1.6), wrap(SAND, 2, pitch=0.5, lean=0.0), name="tassel")
    m.hold = GS_HOLD
    return m, "Band greatsword (dunes): bellied sea-glass blade on a bronze core, crescent guard, amber pommel"


# ---------------------------------------------------------------------------- greatsword_tundra
@reg("greatsword_tundra", "greatsword", "a")
def greatsword_tundra():
    """Frost greatsword: frost-steel blade with an ice-filled fuller, two ice crystals grown onto the edges
    near the point (one per edge, staggered), a straight frost-steel guard ending in ice finials, blue
    cord grip, a faceted ice diamond pommel; an icicle hangs from the left finial."""
    m = HModel("greatsword_tundra")
    FS = FROSTSTEEL

    def flatf(t):
        if t.d in ("east", "west"):
            if t.c in (0, t.w - 1):
                return "steel.1"
            if 7.25 <= t.z <= 8.75 and 3.0 < t.y < 22.0:
                return "frost.1" if t.z < 8.0 else "frost.2"
            return "steel.3"
        return "frost.2"
    blade3(m, 1.0, 26.0, 4.75, 11.25, edge_bevel(FS, 4.75, 11.25, band=0.75, base=2, hot=3), flatf)
    tip3(m, 26.0, 3.25, diamond_bevel(FS, 2, 3), metal(FS, 2, rim=False))
    # ice crystals grown on the edges (attached, staggered)
    for zc, yc, s, nm in ((4.6, 18.5, 1.4, "frost_l"), (11.4, 21.5, 1.2, "frost_r")):
        diamond(m, yc, zc, s, 1.0, ice, name=nm)
        diamond(m, yc + s * 0.9, zc + (-0.6 if zc < 8 else 0.6), s * 0.55, 0.7, ice, name=nm + "_b")
    # guard: straight bar + block + ice finials
    m.add((7.2, -1.0, 3.25), (8.8, 0.5, 12.75), metal(FS, 2), name="guard_bar")
    m.add((6.7, -1.4, 6.5), (9.3, 1.0, 9.5), metal(FS, 2), name="guard_block")
    m.add((6.55, -0.9, 7.4), (9.45, 0.4, 8.6), gem(["mp.0", "mp.1", "mp.2", "mp.3"], "holy.2"), name="guard_stone")
    for zc, nm in ((2.6, "l"), (13.4, "r")):
        diamond(m, -0.25, zc, 1.25, 1.5, gem(ICE, "holy.2"), name=f"finial_{nm}")
    grip2(m, -10.0, -1.4, wrap(BLUE, 2, pitch=1.0, lean=0.5), r=0.85, ring_mat=metal(STEEL, 2), ring_y=-6.0)
    m.add((7.2, -11.0, 7.2), (8.8, -10.0, 8.8), metal(STEEL, 2), name="pommel_collar")
    diamond(m, -12.6, 8.0, 1.7, 1.6, gem(ICE, "holy.2"), name="pommel_ice")
    m.add((7.6, -15.0, 7.65), (8.4, -14.0, 8.35), gem(ICE, "holy.2"), name="pommel_point")
    # icicle from the left finial (asymmetry): tapering stack
    for i, (y0, y1, r) in enumerate(((-1.75, -0.75, 0.55), (-3.0, -1.75, 0.4), (-4.25, -3.0, 0.25))):
        m.add((8 - r, y0, 2.6 - r), (8 + r, y1, 2.6 + r), ice, name=f"icicle{i}")
    m.hold = GS_HOLD
    return m, "Band greatsword (tundra): frost-steel blade, ice fuller, edge crystals, ice finials and pommel, icicle"


# ---------------------------------------------------------------------------- greatsword_mire
@reg("greatsword_mire", "greatsword", "a")
def greatsword_mire():
    """Soot greatsword: an angular soot-steel blade ending in a clipped chisel point (stepped cut on the +Z
    side), one ember line glowing along the -Z edge, a charred spine, a heavy ash-steel guard with drooping
    quillons, charred cloth grip and a small ash bell pommel; a strip of burnt cloth hangs from the left."""
    m = HModel("greatsword_mire")
    SO = ["ink.3", "ash.1", "ash.2", "ash.3", "ash.4"]

    def edge(t):
        if t.d in ("east", "west"):
            if t.z < 4.9:
                return "fire.1" if t.z < 4.6 else "fire.0"
            if t.z > 11.1:
                return "ash.4"
            return "ash.2"
        return "ash.3"

    def spine(t):
        if t.d in ("east", "west"):
            if t.c == 0:
                return "ash.3"
            if t.c == t.w - 1:
                return "ash.1"
            return "ash.2"
        return "ash.3"
    y1 = 22.5
    m.add((7.7, 1.0, 4.5), (8.3, y1, 11.5), edge, name="blade_edge")
    m.add((7.75, 1.0, 4.25), (8.25, y1, 4.5), flat("fire.1"), emission=6, name="ember_edge")
    m.add((7.45, 1.0, 5.5), (8.55, y1, 10.5), flat_line(SO, 2, 1, 3), name="blade_flat")
    m.add((7.2, 1.0, 7.0), (8.8, y1 - 1.0, 10.0), spine, name="blade_spine")
    # clipped point: the +Z side is cut back at a steep diagonal, the -Z (ember) edge runs on straight
    for i in range(14):
        ya = y1 + 0.5 * i
        z1 = 11.5 - 0.75 * (i + 1)
        z0 = 4.5 + max(0.0, 0.5 * (i - 8))
        if z1 - z0 < 0.5:
            break
        m.add((7.7, ya, z0), (8.3, ya + 0.5, z1), edge, name=f"clip{i}")
        m.add((7.75, ya, z0 - 0.25), (8.25, ya + 0.5, z0), flat("fire.1"), emission=6, name=f"clip_ember{i}")
        if z1 - z0 > 2.0:
            m.add((7.45, ya, z0 + 1.0), (8.55, ya + 0.5, z1 - 0.75), flat_line(SO, 2, 1, 3), name=f"clip_flat{i}")
    # heavy guard with drooping quillons
    m.add((6.4, -1.5, 5.0), (9.6, 1.0, 11.0), metal(SO, 2), name="guard_block")
    for sgn, nm in ((1, "r"), (-1, "l")):
        pts = [(8 + sgn * 2.8, 0.0), (8 + sgn * 5.2, -0.3), (8 + sgn * 6.6, -1.6)]
        curve_chain(m, pts, 1.5, 1.1, metal(SO, 3), xt0=2.2, xt1=1.6, name=f"quillon_{nm}")
    grip2(m, -10.0, -1.5, wrap(["ink.2", "ash.1", "cloth.0", "ash.2"], 1, pitch=1.0, lean=0.9), r=0.9,
          ring_mat=metal(SO, 3), ring_y=-6.0)
    bell(m, 8.0, -14.6, 8.0, 3.2, 3.6, metal(SO, 3), lip=metal(["ash.1", "ash.2", "gold.2", "gold.3"], 2), name="pommel_bell")
    m.add((7.0, -11.0, 7.0), (9.0, -10.0, 9.0), metal(SO, 2), name="pommel_neck")
    # burnt cloth strip from the left (asymmetry), singed end glowing faintly
    m.add((6.5, -1.6, 2.0), (9.5, -0.6, 2.8), tone(CLOTH, 0), name="cloth_tie")
    seg(m, (2.2, -1.2), (1.6, -4.0), 0.9, tone(["ink.2", "cloth.0", "cloth.1"], 1), xt=0.3, name="cloth_a")
    seg(m, (1.6, -4.0), (2.0, -5.6), 0.8, by_face(tone(CLOTH, 0), side=lambda t: "fire.0" if t.r > t.h - 2 else "cloth.0"),
        xt=0.3, name="cloth_b")
    m.hold = GS_HOLD
    return m, "Band greatsword (mire): angular soot blade with a clipped point and ember edge, ash bell pommel"


# ---------------------------------------------------------------------------- greatsword_deep
@reg("greatsword_deep", "greatsword", "a")
def greatsword_deep():
    """Abyssal greatsword: void-steel blade split by one glowing violet crack with two void nodes, two
    hooked barbs on the +Z edge pointing back at the hand, a guard of two tentacles curling down (the left
    one longer, ending in a curl), violet leather grip, a void orb pommel with a glowing slit."""
    m = HModel("greatsword_deep")
    VS = VSTEEL

    def flatf(t):
        if t.d in ("east", "west"):
            if t.c in (0, t.w - 1):
                return "ink.1"
            return "vio.1" if t.z < 8 else "ink.4"
        return "steel.1"
    blade3(m, 1.0, 26.0, 4.5, 11.5, edge_bevel(["ink.1", "vio.0", "vio.1", "vio.2", "vio.3"], 4.5, 11.5, band=0.75, base=1, hot=2),
           flatf)
    tip3(m, 26.0, 3.5, diamond_bevel(["ink.1", "vio.0", "vio.1", "vio.2", "vio.3"], 1, 2), metal(VS, 2, rim=False))
    # one crack line (zig in z) + two nodes, both faces
    pts = [(8.0, 3.0), (7.6, 8.0), (8.4, 12.5), (7.8, 17.5), (8.2, 22.5)]
    for x in (7.38, 8.62):
        for i, (a, b) in enumerate(zip(pts, pts[1:])):
            seg(m, a, b, 0.5, flat("vio.4"), x=x, xt=0.12, over=0.15, name=f"crack{x}_{i}", emission=10)
        for k, (zz, yy) in enumerate((pts[1], pts[3])):
            diamond(m, yy, zz, 0.9, 0.12, flat("void.2"), x=x + (0.02 if x > 8 else -0.02), name=f"node{x}_{k}", emission=11)
    # hooked barbs on +Z edge pointing back
    for k, yy in enumerate((15.0, 20.0)):
        seg(m, (11.2, yy), (13.0, yy - 1.8), 0.9, metal(VS, 3, rim=False), xt=0.6, name=f"barb{k}")
        diamond(m, yy - 1.9, 13.1, 0.55, 0.6, flat("vio.3"), name=f"barb_tip{k}")
    # tentacle guard
    m.add((6.6, -1.25, 6.0), (9.4, 1.0, 10.0), metal(VS, 3), name="guard_block")
    for sgn, ctrl, nm in ((1, [(10.0, 0.0), (12.6, 0.4), (14.0, -1.2), (13.2, -2.6)], "r"),
                          (-1, [(6.0, 0.0), (3.4, 0.6), (1.6, -1.0), (1.6, -3.6), (2.8, -4.8), (3.6, -4.0)], "l")):
        pts = catmull(ctrl, step=1.2)
        n = len(pts) - 1
        for i, (a, b) in enumerate(zip(pts, pts[1:])):
            th = 1.6 - 1.0 * i / max(1, n - 1)
            seg(m, a, b, th, by_face(tone(VLEATHER, 1 + i % 2), up=tone(VLEATHER, 3)),
                xt=th + 0.4, over=0.3, name=f"tentacle_{nm}{i}")
        for k in range(1, n, 2):          # suckers on both broad faces
            (za, ya) = pts[k]
            hx = (1.6 - 1.0 * k / max(1, n - 1) + 0.4) / 2
            for x0 in (8 - hx - 0.2, 8 + hx - 0.05):
                m.add((x0, ya - 0.25, za - 0.25), (x0 + 0.25, ya + 0.25, za + 0.25), flat("vio.3"), name=f"sucker_{nm}{k}_{x0:.2f}")
    grip2(m, -10.0, -1.25, wrap(VLEATHER, 1, pitch=1.25, lean=0.7), r=0.9, ring_mat=metal(VS, 3), ring_y=-6.0)
    octo(m, (6.7, -13.6, 6.7), (9.3, -10.6, 9.3), metal(VS, 2), "x", name="orb")
    m.add((6.6, -12.4, 7.55), (9.4, -11.8, 8.45), flat("vio.4"), emission=11, name="orb_slit")
    m.add((7.4, -10.6, 7.4), (8.6, -10.0, 8.6), metal(VS, 3), name="orb_neck")
    m.hold = GS_HOLD
    return m, "Band greatsword (deep): void-steel blade with a glowing crack, hooked barbs, tentacle guard, void orb"


# ---------------------------------------------------------------------------- greatsword_resonant
@reg("greatsword_resonant", "greatsword", "a")
def greatsword_resonant():
    """Resonant greatsword: a faceted crystal blade (raised central ridge facet, lit/shaded halves) seated in
    a gold socket, a gold resonance ring floating round the blade above the guard (it touches nothing), a
    gold guard whose ends carry floating crystals, cream grip with gold rings, a gold ring pommel holding a
    floating cyan gem; a loose crystal shard floats to the left of the guard."""
    m = HModel("greatsword_resonant")
    Gm = metal(GOLD, 3)

    def cedge(t):
        if t.d in ("east", "west"):
            return "cyan.5" if (t.z < 4.9 or t.z > 11.1) else "cyan.4"
        return "cyan.5"

    def cflat(t):
        if t.d in ("east", "west"):
            if t.c in (0, t.w - 1):
                return "cyan.2"
            return "cyan.4" if t.z < 8.0 else "cyan.3"
        return "cyan.4"

    def ridge(t):
        if t.d in ("east", "west"):
            return "cyan.5" if t.z < 8.0 else "cyan.3"
        return "cyan.5"
    blade3(m, 2.0, 26.0, 4.5, 11.5, cedge, cflat, ridge, spine_w=1.5, spine_y1=24.0, xt=(0.6, 1.2, 1.9))
    tip3(m, 26.0, 3.5, cedge, cflat, xt=(0.6, 1.2, 1.9), spine=ridge, spine_y=24.0)
    # gold socket the crystal sits in, inside a ring guard (the resonance ring of the band sprite)
    m.add((6.9, 0.25, 5.5), (9.1, 2.25, 10.5), engraved(GOLD, 2), name="socket")
    m.add((6.7, -1.0, 6.75), (9.3, 0.25, 9.25), Gm, name="socket_neck")
    octagon_ring(m, 1.0, 8.0, 3.6, 0.75, Gm, x=8.0, xt=1.1, name="ring", n=12, phase=0)
    # crystals floating clear of the ring on both sides
    for zc, nm in ((2.9, "l"), (13.1, "r")):
        diamond(m, 1.0, zc, 0.95, 1.1, crystal, name=f"float_{nm}", emission=12)
    grip2(m, -10.0, -1.0, wrap(CREAM, 1, pitch=1.0, lean=0.5), r=0.85, ring_mat=Gm, ring_y=-6.0)
    ring(m, -10.6, -10.0, 1.05, Gm, name="ferrule_low")
    # ring pommel with floating gem
    octagon_ring(m, -12.9, 8.0, 1.9, 0.5, Gm, x=8.0, xt=1.0, name="pommel_ring", n=8, phase=22.5)
    diamond(m, -12.9, 8.0, 0.75, 1.2, crystal, name="pommel_gem", emission=12)
    # loose shard floating to the left (asymmetry)
    m.add((7.55, -4.6, 2.3), (8.45, -2.4, 3.3), crystal, rot=("x", 22.5, (8.0, -3.5, 2.8)), emission=12, name="shard")
    m.hold = GS_HOLD
    return m, "Band greatsword (resonant): faceted crystal blade, floating gold resonance ring, floating crystals"


# ============================================================================ sword and shield
SS_HOLD = (8.0, -3.0, 8.0)
SX = 9.0      # inner (back) plane of every shield: the shield rides on the far side of the sword (+X)


def shape_round(r):
    return lambda v: math.sqrt(max(0.0, r * r - (v - r) ** 2))


def shape_heater(w, H, straight=0.42):
    def f(v):
        if v < H * straight:
            return w
        k = (v - H * straight) / (H * (1 - straight))
        return w * math.sqrt(max(0.0, 1 - k ** 1.6))
    return f


def shield(m, cz, top, H, half, front, back=None, rim=("steel.3", "steel.2"), xs=SX, depth=1.0, name="shield"):
    """Shield plate built from texel rows: half(v) = half width at depth v below the top edge. ``front(t, v, u, hw)``
    paints the +X face (seen by people in front of the holder), ``back`` the -X face (the holder sees it);
    rim texels follow the outline. Returns the row list and a lookup hq(v)."""
    rows = []
    for i in range(int(H * 2)):
        v = i * 0.5
        hw = max(0.5, math.floor(half(v + 0.25) * 2 + 0.5) / 2)
        if rows and rows[-1][2] == hw:
            rows[-1][1] = v + 0.5
        else:
            rows.append([v, v + 0.5, hw])

    def hq(v):
        for a, b, hw in rows:
            if a <= v < b:
                return hw
        return 0.0

    def planks(t, v, u, hw):
        col = int((t.z - cz + 8) // 2.5)
        if ((t.z - cz + 8) % 2.5) < 0.5:
            return "wood.0"
        return "wood.2" if col % 2 else "wood.1"
    back = back or planks

    def mat(t):
        v = top - t.y
        u = abs(t.z - cz)
        hw = hq(v)
        edge = u > hw - 0.5 or v < 0.5 or hq(v + 0.5) < u + 0.25 or hq(v - 0.5) < u + 0.25
        if t.d in ("east", "west"):
            if edge:
                return rim[0] if (t.z < cz and v < H * 0.6) or v < 0.5 else rim[1]
            return front(t, v, u, hw) if t.d == "east" else back(t, v, u, hw)
        if t.d == "up":
            return rim[0]
        if t.d == "down":
            return rim[1]
        return rim[1]
    for a, b, hw in rows:
        m.add((xs, top - b, cz - hw), (xs + depth, top - a, cz + hw), mat, name=f"{name}_row{a:g}")
    return rows, hq


def straps(m, cz, ys, ramp=LEATHER, buckle=BRONZE, xs=SX, name="strap"):
    for yy in ys:
        m.add((xs - 0.35, yy - 0.5, cz - 3.0), (xs, yy + 0.5, cz + 3.0), by_face(tone(ramp, 1), up=tone(ramp, 2)), name=f"{name}{yy:g}")
        m.add((xs - 0.5, yy - 0.6, cz + 1.5), (xs - 0.2, yy + 0.6, cz + 2.2), metal(buckle, 2), name=f"{name}_buckle{yy:g}")


def arming_sword(m, blade_edge, blade_core, guard, grip, pommel, y1=21.0, hw=1.5, tip="step", core_y1=None, name="sword"):
    """One-hand sword on the family frame: grip -6.25..0, guard at 0.5..1.5, blade 2..y1, point above."""
    m.add((7.3, -6.25, 7.3), (8.7, 0.0, 8.7), grip, name=f"{name}_grip")
    ring(m, -0.25, 0.5, 0.95, guard, name=f"{name}_ferrule")
    m.add((7.75, 2.0, 8 - hw), (8.25, y1, 8 + hw), blade_edge, name=f"{name}_edge")
    m.add((7.6, 2.0, 8 - hw + 1.0), (8.4, core_y1 or y1 - 1.0, 8 + hw - 1.0), blade_core, name=f"{name}_core")
    if tip == "step":
        for i, w in enumerate((hw - 0.5, (hw - 0.5) / 2)):
            m.add((7.75, y1 + i, 8 - w), (8.25, y1 + i + 1, 8 + w), blade_edge, name=f"{name}_tip{i}")
        m.add((7.8, y1 + 2.0, 7.75), (8.2, y1 + 2.5, 8.25), blade_edge, name=f"{name}_point")
    elif tip == "diamond":
        diamond(m, y1, 8.0, hw, 0.45, blade_edge, name=f"{name}_tip")
    return m


# ---------------------------------------------------------------------------- sword_shield_fields
@reg("sword_shield_fields", "sword_shield", "a")
def sword_shield_fields():
    """Militia kit: a plain iron short sword (wooden grip, flat iron bar guard, wooden pommel peg) with a round
    plank buckler: three ash planks with dark seams under an iron rim nailed every few texels, a domed iron
    boss; on the back a single leather hand strap."""
    m = HModel("sword_shield_fields")
    cz, top, r = 8.0, 4.5, 5.5

    def face(t, v, u, hw):
        d = math.hypot(t.z - cz, (top - r) - t.y)
        if d > r - 1.0:
            return "steel.2" if (int((math.degrees(math.atan2(t.z - cz, t.y - (top - r))) + 360) / 30) % 2 == 0
                                 and r - 0.75 < d) else "steel.1"
        x = (t.z - cz + 6) % 3.5
        if x < 0.5:
            return "wood.0"
        return ("wood.2" if int((t.z - cz + 6) // 3.5) % 2 else "wood.3")
    shield(m, cz, top, 2 * r, shape_round(r), face, rim=("steel.2", "steel.1"))
    # iron boss
    octo(m, (SX + 1.0, top - r - 1.25, cz - 1.25), (SX + 1.7, top - r + 1.25, cz + 1.25), metal(IRON, 3), "x", name="boss")
    m.add((SX + 1.7, top - r - 0.5, cz - 0.5), (SX + 2.0, top - r + 0.5, cz + 0.5), flat("steel.3"), name="boss_cap")
    m.add((SX - 0.4, top - r - 0.75, cz - 1.75), (SX, top - r + 0.75, cz + 1.75), by_face(tone(LEATHER, 1), up=tone(LEATHER, 2)), name="hand_strap")
    def core(t):
        return "steel.2" if t.d in ("east", "west") else "steel.3"
    arming_sword(m, edge_bevel(IRON, 6.5, 9.5, band=0.5, base=3, hot=3), core, metal(IRON, 2),
                 grain(WOOD, 2, seed=2), None, y1=19.5)
    m.add((7.0, 0.5, 5.5), (9.0, 1.5, 10.5), metal(IRON, 2), name="guard_bar")
    m.add((7.2, -7.75, 7.2), (8.8, -6.25, 8.8), grain(WOOD, 2, seed=1), name="pommel")
    m.add((7.5, -8.25, 7.5), (8.5, -7.75, 8.5), metal(IRON, 2), name="pommel_peg")
    m.hold = SS_HOLD
    return m, "Band sword and shield (fields): plain iron short sword, round plank buckler with an iron rim and boss"


# ---------------------------------------------------------------------------- sword_shield_rustwood
@reg("sword_shield_rustwood", "sword_shield", "a")
def sword_shield_rustwood():
    """Scrapyard kit: a rust-bloomed steel sword with a bolted bronze guard and cog pommel, carried with an iron
    heater shield gone to rust - rivets round the rim, rust drips under them, and a raised bronze cog boss
    with a steel axle; leather straps behind."""
    m = HModel("sword_shield_rustwood")
    cz, top, H = 8.0, 5.0, 14.5
    sy = top - 5.0

    def face(t, v, u, hw):
        if u > hw - 1.0:
            # rivet ring 1 texel inside the rim, every 3 units, with a drip below each
            k = (t.y * 2 + (t.z - cz) * 2) % 6
            return "steel.2" if k < 1 else "rust.1"
        a = (t.z * 7 + int(top - t.y) * 3) % 11
        col = int((t.z - cz) * 2) % 5
        if col == 0 and 1.0 < v < 2.0 + (t.z % 3):
            return "rust.1"                                    # drips from the top rivets
        if a == 0 and v > 4:
            return "rust.3"
        return "rust.2" if v < H * 0.3 else ("rust.1" if v > H * 0.8 else "rust.2")
    shield(m, cz, top, H, shape_heater(5.0, H), face, rim=("steel.2", "steel.1"), back=None)
    gear(m, sy, cz, 2.4, metal(BRONZE, 2), x=SX + 1.4, xt=0.8, teeth=8, name="cog")
    m.add((SX + 1.8, sy - 0.6, cz - 0.6), (SX + 2.2, sy + 0.6, cz + 0.6), metal(STEEL, 3), name="axle")
    straps(m, cz, (sy + 1.5, sy - 3.5))
    BL = rust_bloom(((6.0, 7.3, 0.7), (11.5, 8.8, 0.6), (16.5, 7.4, 0.6)))
    arming_sword(m, edge_bevel(STEEL, 6.5, 9.5, band=0.5, base=2, hot=3), BL, metal(BRONZE, 2),
                 wrap(DARKLEATHER, 2, pitch=1.0, lean=0.6), None, y1=20.0)
    m.add((6.8, 0.25, 5.25), (9.2, 1.75, 10.75), metal(BRONZE, 2), name="guard_bar")
    for zz in (5.75, 10.25):
        m.add((6.65, 0.7, zz - 0.3), (9.35, 1.3, zz + 0.3), flat("steel.2"), name=f"guard_bolt{zz}")
    gear(m, -7.6, 8.0, 1.25, metal(RUST, 2), x=8.0, xt=1.2, teeth=6, name="pommel_cog")
    m.hold = SS_HOLD
    return m, "Band sword and shield (rustwood): rust-bloomed sword, rusted iron heater shield with a bronze cog boss"


# ---------------------------------------------------------------------------- sword_shield_dunes
@reg("sword_shield_dunes", "sword_shield", "a")
def sword_shield_dunes():
    """Mirror guard: a sea-glass sword on a bronze hilt (crescent guard, amber pommel) with a round mirror
    shield - polished sea glass in a stepped bronze rim, a sun glint and a bronze sun disc with eight rays at
    the centre; the back is sand cloth over wood."""
    m = HModel("sword_shield_dunes")
    cz, top, r = 8.0, 5.0, 6.0
    cy = top - r

    def face(t, v, u, hw):
        d = math.hypot(t.z - cz, t.y - cy)
        if d > r - 1.0:
            return "bronze.3" if t.y > cy else "bronze.2"
        if d > r - 1.5:
            return "bronze.1"
        if abs((t.z - cz) + (t.y - cy) - 2.0) < 0.35 and d > 2.6:
            return "holy.2"
        ang = math.degrees(math.atan2(t.z - cz, t.y - cy)) % 45
        if d < 1.4:
            return "gold.4"
        if d < 3.0 and (ang < 7 or ang > 38):
            return "gold.3"
        return "cyan.4" if (t.z - cz) - (t.y - cy) < 0 else "cyan.3"

    def back(t, v, u, hw):
        return "parch.2" if int((t.y + t.z) * 2) % 4 else "parch.1"
    shield(m, cz, top, 2 * r, shape_round(r), face, back=back, rim=("bronze.3", "bronze.2"))
    octo(m, (SX + 1.0, cy - 0.9, cz - 0.9), (SX + 1.5, cy + 0.9, cz + 0.9), metal(GOLD, 3), "x", name="sun_boss")
    straps(m, cz, (cy + 1.5, cy - 2.5), ramp=TAN)

    def glass(t):
        if t.d in ("east", "west"):
            return "frost.2" if t.c in (0, t.w - 1) else ("cyan.4" if t.z < 8 else "cyan.3")
        return "frost.1"
    arming_sword(m, glass, metal(BRONZE, 2, rim=False), metal(BRONZE, 2), wrap(SAND, 1, pitch=0.75, lean=0.5),
                 None, y1=20.0, hw=1.75, core_y1=14.0)
    for sgn, nm in ((1, "r"), (-1, "l")):
        pts = catmull([(8 + sgn * 0.9, 1.0), (8 + sgn * 2.8, 0.6), (8 + sgn * 3.9, 1.6), (8 + sgn * 3.9, 3.0)], step=1.0)
        curve_chain(m, pts, 1.0, 0.6, metal(BRONZE, 2), xt0=1.4, xt1=1.0, name=f"crescent_{nm}")
    m.add((7.2, 0.25, 7.0), (8.8, 1.75, 9.0), metal(BRONZE, 2), name="guard_block")
    diamond(m, -7.4, 8.0, 1.2, 1.4, gem(AMBER, "legendary.3"), name="pommel_amber")
    m.hold = SS_HOLD
    return m, "Band sword and shield (dunes): sea-glass sword on a bronze hilt, round glass mirror shield with a sun disc"


# ---------------------------------------------------------------------------- sword_shield_mire
@reg("sword_shield_mire", "sword_shield", "a")
def sword_shield_mire():
    """Pyre warden: a soot-steel sword with one ember line down the blade, carried with a charred heater shield
    - scorched planks under an ash-iron rim, burnt through at the lower corner, and a cracked bronze bell
    riveted on as the boss with embers glowing in the crack."""
    m = HModel("sword_shield_mire")
    cz, top, H = 8.0, 5.0, 14.5
    sy = top - 5.5

    def face(t, v, u, hw):
        col = int((t.z - cz + 8) // 2.5)
        if ((t.z - cz + 8) % 2.5) < 0.5:
            return "ink.2"
        if v > H * 0.72 and t.z > cz:
            return "fire.0" if (v + t.z) % 2 < 0.6 else "ash.0"          # burnt-through corner, embers in the char
        return "ash.2" if col % 2 else "ash.1"
    shield(m, cz, top, H, shape_heater(5.0, H), face, rim=("ash.3", "ash.2"), back=lambda t, v, u, hw: "ash.1" if int(t.z * 2) % 5 else "ink.3")
    bell(m, SX + 1.9, sy - 2.0, cz, 3.4, 3.6, metal(BRONZE, 2), lip=metal(BRONZE, 3), name="boss_bell")
    m.add((SX + 2.65, sy - 1.6, cz - 0.2), (SX + 2.75, sy + 1.4, cz + 0.2), flat("fire.1"), emission=8, name="bell_crack")
    straps(m, cz, (sy + 2.0, sy - 3.5), ramp=["ink.2", "ash.1", "ash.2", "ash.3"])
    SO = ["ink.3", "ash.1", "ash.2", "ash.3", "ash.4"]

    def core(t):
        if t.d in ("east", "west"):
            return "fire.1" if 7.5 < t.z < 8.0 and t.y < 18 else "ash.2"
        return "ash.3"
    arming_sword(m, edge_bevel(SO, 6.5, 9.5, band=0.5, base=3, hot=3), core, metal(SO, 3),
                 wrap(["ink.2", "ash.1", "cloth.0", "ash.2"], 1, pitch=1.0, lean=0.9), None, y1=20.0)
    m.add((6.9, 0.25, 5.5), (9.1, 1.75, 10.5), metal(SO, 2), name="guard_bar")
    bell(m, 8.0, -9.0, 8.0, 2.2, 2.6, metal(SO, 3), name="pommel_bell")
    m.hold = SS_HOLD
    return m, "Band sword and shield (mire): soot sword with an ember line, charred heater shield with a cracked bronze bell boss"


# ---------------------------------------------------------------------------- sword_shield_deep
@reg("sword_shield_deep", "sword_shield", "a")
def sword_shield_deep():
    """Abyss watch: a void-steel sword whose fuller is a violet crack, with a tall almond shield of overlapping
    void-steel scales - pointed at both ends like the lidded violet eye (glowing iris, slit pupil) it carries
    high up, so the sword never covers it. The lower point runs longer than the upper (r11: the old round
    shield behind the hilt read as a frying pan with the grip as its handle)."""
    m = HModel("sword_shield_deep")
    cz, top, H = 8.0, 7.5, 17.0

    def almond(v):
        k = v / H
        peak = 0.4
        q = k / peak if k < peak else 1 - (k - peak) / (1 - peak)
        return 4.75 * math.sin(math.pi / 2 * max(0.0, q)) ** 0.8

    # r12 (vanguard critic r2: in daylight the ink-black scales read as a pinecone, the eye only at night): the
    # scales are void steel in violet, lit on their upper lip, so the shield is purple at any light; a raised
    # violet ridge runs down the long axis and frames the eye, which is twice the size, bright-irised on a dark
    # almond so it reads in daylight and glows at night.
    def face(t, v, u, hw):
        row = int((top - t.y) // 1.5)
        k = ((t.z - cz) + (0.75 if row % 2 else 0)) % 1.5
        if k < 0.5:
            return "ink.1"                                 # scale seams
        return "vio.2" if (top - t.y) % 1.5 < 0.5 else "vio.1"

    def back(t, v, u, hw):
        return "vio.1" if int(t.z * 2) % 4 else "ink.3"
    shield(m, cz, top, H, almond, face, back=back, rim=("vio.3", "vio.2"))
    ey, ez = 2.9, cz

    def eye(t):
        if t.d != "east":
            return "ink.1"
        uu = (t.c + 0.5) / t.w * 2 - 1
        vv = (t.r + 0.5) / t.h * 2 - 1
        e = abs(uu) ** 1.6 + abs(vv * 1.1) ** 1.6
        if e > 1.0:
            return None
        ir = (uu / 0.8) ** 2 + (vv / 1.0) ** 2            # big iris: only a one-texel dark lid line stays
        if ir >= 1.0:                                      # (fix1: at play distance the dark almond swallowed it)
            return "ink.0"
        if t.c == t.w // 2 and abs(vv) < 0.7:
            return "ink.0"                                 # slit pupil, one texel wide
        if t.c == t.w // 2 - 2 and t.r == t.h // 2 - 2:
            return "vio.5"                                 # catch light
        return "vio.3" if ir > 0.7 else "vio.4"
    m.add((SX + 1.0, ey - 1.9, ez - 3.1), (SX + 1.35, ey + 1.9, ez + 3.1), eye, emission=13, name="eye")
    m.add((SX + 1.0, ey + 1.75, ez - 2.6), (SX + 1.55, ey + 2.25, ez + 2.6), metal(VSTEEL, 3), name="lid")
    ridge = by_face(flat("vio.3"), up=flat("vio.4"), down=flat("vio.2"))
    m.add((SX + 1.0, ey + 2.25, cz - 0.4), (SX + 1.5, top - 0.75, cz + 0.4), ridge, name="ridge_up")
    m.add((SX + 1.0, top - H + 1.0, cz - 0.4), (SX + 1.5, ey - 1.9, cz + 0.4), ridge, name="ridge_low")
    straps(m, cz, (1.0, -3.5), ramp=VLEATHER, buckle=["ink.1", "vio.0", "steel.0", "steel.1"])

    def core(t):
        if t.d in ("east", "west"):
            return "vio.4" if abs(t.z - 8.0) < 0.26 and 3 < t.y < 17 else "ink.4"
        return "steel.1"
    VE = ["ink.1", "vio.0", "vio.1", "vio.2", "vio.3"]
    arming_sword(m, edge_bevel(VE, 6.5, 9.5, band=0.5, base=2, hot=3), core, metal(VSTEEL, 3),
                 wrap(VLEATHER, 1, pitch=1.0, lean=0.7), None, y1=20.0)
    # hooked guard: one quillon hooks up, the other down
    m.add((7.0, 0.25, 6.5), (9.0, 1.75, 9.5), metal(VSTEEL, 3), name="guard_block")
    seg(m, (9.3, 1.0), (11.2, 2.6), 0.9, metal(VSTEEL, 3), xt=1.2, name="hook_up")
    seg(m, (6.7, 1.0), (4.8, -0.6), 0.9, metal(VSTEEL, 3), xt=1.2, name="hook_down")
    octo(m, (7.0, -8.25, 7.0), (9.0, -6.25, 9.0), metal(VSTEEL, 2), "x", name="pommel_orb")
    m.add((6.9, -7.45, 7.6), (9.1, -7.05, 8.4), flat("vio.4"), emission=10, name="pommel_slit")
    m.hold = SS_HOLD
    return m, "Band sword and shield (deep): void sword with a crack fuller, tall scaled almond shield with a lidded violet eye"


# icon redrawn to the r11 almond shield (same sword, outline and colours as the reviewed band icon; the round
# shield became the pointed almond with the lidded eye high up, matching the 3D)
ICONS["sword_shield_deep"] = ([
    "...owwo.........",
    "..owSSyo....oo..",
    ".owSsSSyo..oABo.",
    ".owSMMMSyooABo..",
    "owSvVxVvSoAEDo..",
    "owSSvxvSoAeDo...",
    "owSsooSoAEDo....",
    "owSSggoAEDo.....",
    "owSsSghBDyo.....",
    ".owSoohhyo......",
    ".owSsWWjjo......",
    ".oweeWSyjo......",
    "..owEESyo.......",
    "..owSSyo........",
    "...owyo.........",
    "....oo..........",
], {"o": "ink.1", "w": "vio.2", "y": "vio.1", "S": "ink.3", "s": "ink.4", "M": "steel.1", "v": "vio.3", "V": "vio.4", "x": "ink.0", "A": "steel.2", "B": "steel.1", "D": "vio.1", "E": "vio.3", "e": "void.2", "g": "steel.2", "h": "steel.1", "j": "steel.0", "W": "vio.1"})


# ---------------------------------------------------------------------------- sword_shield_belfry
@reg("sword_shield_belfry", "sword_shield", "a")
def sword_shield_belfry():
    """Belfry guard: a bright steel sword with a gold-inlaid fuller, gold guard and a ruby bell pommel, carried
    with a steel heater shield: engraved gold rim, a raised gold bell device (lip, waist, crown, clapper) over
    a gold bend, two gold rivets; leather straps behind."""
    m = HModel("sword_shield_belfry")
    cz, top, H = 8.0, 5.0, 15.0
    sy = top - 6.0

    def face(t, v, u, hw):
        if u > hw - 1.0 or v < 1.0:
            return "gold.4" if (t.z < cz or v < 1.0) else "gold.3"
        if u > hw - 1.5:
            return "gold.1"
        return "steel.3" if (t.z - cz) - (t.y - sy) * 0.3 < -1.5 else "steel.2"
    shield(m, cz, top, H, shape_heater(5.0, H, 0.45), face, rim=("gold.4", "gold.3"))
    # gold bell device standing on the face (mouth down), clapper below
    BX = SX + 1.0
    for i, (y0, y1, hw) in enumerate(((sy - 3.0, sy - 2.4, 2.6), (sy - 2.4, sy - 0.6, 2.1), (sy - 0.6, sy + 1.0, 1.75),
                                      (sy + 1.0, sy + 1.8, 1.2), (sy + 1.8, sy + 2.4, 0.5))):
        m.add((BX, y0, cz - hw), (BX + 0.5 + (0.2 if i == 0 else 0), y1, cz + hw), metal(GOLD, 3 if i == 0 else 2), name=f"device{i}")
    m.add((BX, sy - 4.0, cz - 0.4), (BX + 0.5, sy - 3.0, cz + 0.4), metal(GOLD, 3), name="device_clapper")
    for zz in (cz - 3.0, cz + 3.0):
        m.add((BX, top - 2.25, zz - 0.35), (BX + 0.4, top - 1.55, zz + 0.35), flat("gold.4"), name=f"rivet{zz:g}")
    straps(m, cz, (sy + 1.5, sy - 3.5))

    def core(t):
        if t.d in ("east", "west"):
            if abs(t.z - 8.0) < 0.26 and 3.5 < t.y < 17:
                return "gold.4"
            return "steel.3"
        return "physical.1"
    arming_sword(m, edge_bevel(BRIGHT, 6.5, 9.5, band=0.5, base=2, hot=3), core, metal(GOLD, 3),
                 wrap(DARKLEATHER, 2, pitch=1.0, lean=0.5), None, y1=20.5)
    m.add((7.0, 0.25, 5.0), (9.0, 1.75, 11.0), engraved(GOLD, 2), name="guard_bar")
    for zc in (4.6, 11.4):
        m.add((7.2, 0.0, zc - 0.5), (8.8, 2.0, zc + 0.5), metal(GOLD, 3), name=f"guard_knob{zc}")
    bell(m, 8.0, -9.4, 8.0, 2.4, 2.8, metal(GOLD, 3), lip=metal(GOLD, 2), name="pommel_bell")
    m.add((6.7, -8.6, 7.5), (9.3, -7.6, 8.5), gem(RUBY, "hp.3"), name="pommel_ruby")
    m.hold = SS_HOLD
    return m, "Band sword and shield (belfry): gold-inlaid steel sword, steel heater shield with a raised gold bell device"


# ---------------------------------------------------------------------------- sword_shield_resonant
@reg("sword_shield_resonant", "sword_shield", "a")
def sword_shield_resonant():
    """Resonant ward: a crystal sword in a gold hilt, and a shield that is a crystal pane in a gold frame - four
    facets meeting at the centre, a gold resonance ring standing proud of the pane on short posts, a cyan gem
    floating in the ring's centre (it touches nothing)."""
    m = HModel("sword_shield_resonant")
    cz, top, H = 8.0, 5.0, 14.0
    cy = top - 5.5

    def face(t, v, u, hw):
        if u > hw - 1.0 or v < 1.0:
            return "gold.4" if t.z < cz else "gold.3"
        dz, dy = t.z - cz, t.y - cy
        if abs(abs(dz) - abs(dy)) < 0.3:
            return "cyan.5"                                     # facet ridges
        if abs(dy) > abs(dz):
            return "cyan.4" if dy > 0 else "cyan.2"
        return "cyan.3" if dz > 0 else "cyan.4"
    shield(m, cz, top, H, shape_heater(5.0, H, 0.35), face, rim=("gold.4", "gold.3"))
    for (pz, py) in ((cz, cy + 3.3), (cz, cy - 3.3), (cz - 3.3, cy), (cz + 3.3, cy)):
        m.add((SX + 1.0, py - 0.3, pz - 0.3), (SX + 1.6, py + 0.3, pz + 0.3), metal(GOLD, 2), name=f"post{pz}_{py}")
    octagon_ring(m, cy, cz, 3.3, 0.6, metal(GOLD, 3, rim=False), x=SX + 1.8, xt=0.5, name="ring", n=12, phase=0)
    diamond(m, cy, cz, 1.2, 0.8, crystal, x=SX + 1.9, name="float_gem", emission=12)
    straps(m, cz, (cy + 1.5, cy - 3.5), ramp=CREAM, buckle=GOLD)

    def cedge(t):
        if t.d in ("east", "west"):
            return "cyan.5" if t.c in (0, t.w - 1) else "cyan.4"
        return "cyan.5"
    arming_sword(m, cedge, lambda t: ("cyan.5" if t.z < 8 else "cyan.3") if t.d in ("east", "west") else "cyan.4",
                 metal(GOLD, 3), wrap(CREAM, 1, pitch=1.0, lean=0.5), None, y1=20.5)
    m.add((7.1, 0.25, 5.5), (8.9, 1.75, 10.5), metal(GOLD, 3), name="guard_bar")
    for zc, nm in ((4.2, "l"), (11.8, "r")):
        diamond(m, 1.0, zc, 0.8, 0.9, crystal, name=f"float_{nm}", emission=12)
    octagon_ring(m, -8.0, 8.0, 1.4, 0.45, metal(GOLD, 3), x=8.0, xt=0.9, name="pommel_ring", n=8, phase=22.5)
    diamond(m, -8.0, 8.0, 0.55, 0.9, crystal, name="pommel_gem", emission=12)
    m.hold = SS_HOLD
    return m, "Band sword and shield (resonant): crystal sword, faceted crystal shield with a raised gold ring and floating gem"


# ============================================================================ daggers
# Family frame (hero daggers_mire): one dagger held point up (base y 7), its twin hangs point down from the
# fist (base y -7.5) on a cord between the pommels; the whole model is shifted up 1 and held at (8, 6, 8).
DG_HOLD = (8.0, 6.0, 8.0)


def _lo(a, b):
    return (min(a, b), max(a, b))


def dagger_hilt(m, base_y, sgn, name, grip, guard, pommel, guard_w=(6.6, 9.4), grip_len=2.9):
    Y = lambda d: base_y + sgn * d
    a, b = _lo(Y(-grip_len - 0.5), Y(-0.5))
    m.add((7.35, a, 7.35), (8.65, b, 8.65), grip, name=f"{name}_grip")
    a, b = _lo(Y(-0.5), Y(0.0))
    m.add((7.2, a, 7.2), (8.8, b, 8.8), guard, name=f"{name}_ferrule")
    a, b = _lo(Y(0.0), Y(0.9))
    m.add((7.4, a, guard_w[0]), (8.6, b, guard_w[1]), guard, name=f"{name}_guard")
    if pommel:
        pommel(m, Y(-grip_len - 0.5), sgn, name)
    return Y


def pair(m, one, cord=None):
    """Both daggers + the joining cord, family placement."""
    one(m, 7.0, +1, "upper", 9.0)
    one(m, -7.5, -1, "lower", 8.0)
    if cord:
        cord(m)
    m.shift(dy=1.0)
    m.hold = DG_HOLD


def cord_knots(m, mat, knot):
    pts = [(8.0, 2.0), (7.6, 0.9), (7.3, -0.4), (7.5, -1.6), (8.0, -2.5)]
    for i, (p, q) in enumerate(zip(pts, pts[1:])):
        seg(m, p, q, 0.45, mat(i), xt=0.45, over=0.15, name=f"cord{i}")
    for i, (zz, yy) in enumerate(pts[1:-1]):
        m.add((7.6, yy - 0.35, zz - 0.4), (8.4, yy + 0.35, zz + 0.4), knot, name=f"knot{i}")


def cord_chain(m, face, edge):
    pts = [(8.0, 2.2), (7.5, 1.0), (7.2, -0.3), (7.4, -1.5), (8.0, -2.6)]
    chain(m, pts, mat_face=face, mat_edge=edge, t=0.9, name="chain")


# ---------------------------------------------------------------------------- daggers_fields
@reg("daggers_fields", "daggers", "a")
def daggers_fields():
    """Rat-catcher's pair: short single-edged iron knives (straight back, the edge sweeping up into the point),
    an iron bolster, ash handles bound with twine at the butt, a twine cord with two knots between them."""
    m = HModel("daggers_fields")

    def one(m, base, sgn, name, L):
        Y = dagger_hilt(m, base, sgn, name, grain(ASHWOOD, 1, seed=3), metal(IRON, 2), None, guard_w=(7.0, 9.0))
        a, b = _lo(Y(-3.4), Y(-2.4))
        m.add((7.25, a, 7.25), (8.75, b, 8.75), wrap(TWINE, 2, pitch=0.5, lean=0.0), name=f"{name}_bind")
        # blade: back straight at z 9, edge curving from z 6.3 up to the point. fix2 (vanguard critic 2, issue 6):
        # six 2.2-deep steps read in first person as a jagged grey strip, the flat lost behind the step tops; ten finer
        # steps and a slightly wider root (6.6 -> 6.3) give a smooth edge curve and a readable flat
        n = 10
        for i in range(n):
            d0, d1 = 0.9 + L * i / n, 0.9 + L * (i + 1) / n
            k = (i + 0.5) / n
            ze = 6.3 + 2.5 * k ** 2.2
            a, b = _lo(Y(d0), Y(d1))
            m.add((7.75, a, ze), (8.25, b, 9.0 - 0.15 * k), edge_bevel(IRON, ze, 9.0, band=0.4, base=3, hot=3), name=f"{name}_blade{i}")
            if 9.0 - ze > 1.4:
                m.add((7.6, a, ze + 0.75), (8.4, b, 8.9), flat_line(IRON, 3, 2, 4), name=f"{name}_back{i}")
    pair(m, one, lambda m: cord_knots(m, lambda i: tone(TWINE, 1 + i % 2), tone(TWINE, 2)))
    return m, "Band daggers (fields): rat-catcher iron knives on ash handles, twine cord"


# ---------------------------------------------------------------------------- daggers_rustwood
@reg("daggers_rustwood", "daggers", "a")
def daggers_rustwood():
    """Spider-leg claws: each blade is three jointed iron segments bending toward +Z with bronze knuckle pins,
    the last segment a hooked rust-bitten claw; riveted iron hilts, a rusted chain between the pommels."""
    m = HModel("daggers_rustwood")

    def one(m, base, sgn, name, L):
        def pom(m, y, sgn, name):
            a, b = _lo(y, y - sgn * 1.0)
            gear(m, (a + b) / 2, 8.0, 0.9, metal(RUST, 2), x=8.0, xt=1.3, teeth=6, name=f"{name}_pommel")
        Y = dagger_hilt(m, base, sgn, name, wrap(DARKLEATHER, 2, pitch=0.75, lean=0.6), metal(RUST, 2), pom)
        joints = [(8.0, 0.9), (8.5, 3.8), (9.6, 6.6), (10.0, L - 0.2)]
        for i, ((za, da), (zb, db)) in enumerate(zip(joints, joints[1:])):
            th = 1.4 - 0.3 * i
            seg(m, (za, Y(da)), (zb, Y(db)), th, by_face(metal(STEEL, 2), side=lambda t: ("rust.2" if t.c == 0 else "rust.1")
                                                                      if (t.v > 0.72 or t.v < 0.12) else
                                                                      ("steel.3" if t.c == 0 else "steel.2" if t.c < t.w - 1 else "steel.1")),
                xt=0.7, over=0.2, name=f"{name}_leg{i}")
            if i < 2:
                m.add((7.2, Y(db) - 0.45, zb - 0.45), (8.8, Y(db) + 0.45, zb + 0.45), metal(BRONZE, 2), name=f"{name}_pin{i}")
        # hooked claw tip curling back toward -Z
        seg(m, (10.0, Y(L - 0.2)), (9.0, Y(L + 1.0)), 0.6, metal(STEEL, 3), xt=0.5, over=0.15, name=f"{name}_claw")
    pair(m, one, lambda m: cord_chain(m, ("rust.1", "rust.2"), metal(RUST, 1)))
    return m, "Band daggers (rustwood): jointed spider-leg claws with bronze knuckle pins, rusted chain"


# ---------------------------------------------------------------------------- daggers_dunes
@reg("daggers_dunes", "daggers", "a")
def daggers_dunes():
    """Glass stingers: a long tapering sea-glass needle per dagger rising out of an amber venom sac held in a
    bronze cage (faint glow), bronze crescent guards, sand-wrapped grips, a sand cord with a glass bead."""
    m = HModel("daggers_dunes")

    def one(m, base, sgn, name, L):
        def pom(m, y, sgn, name):
            a, b = _lo(y, y - sgn * 1.0)
            diamond(m, (a + b) / 2, 8.0, 0.8, 1.2, metal(BRONZE, 3, rim=False), name=f"{name}_pommel")
        Y = dagger_hilt(m, base, sgn, name, wrap(SAND, 1, pitch=0.6, lean=0.5), metal(BRONZE, 2), pom, guard_w=(6.8, 9.2))
        for sg2 in (1, -1):
            seg(m, (8 + sg2 * 1.0, Y(0.5)), (8 + sg2 * 1.9, Y(1.4)), 0.6, metal(BRONZE, 3), xt=0.9, name=f"{name}_horn{sg2}")
        # amber venom sac caged in bronze
        a, b = _lo(Y(0.9), Y(2.7))
        m.add((7.2, a, 7.2), (8.8, b, 8.8), gem(AMBER, "legendary.3"), emission=4, name=f"{name}_sac")
        for zz in (7.05, 8.65):
            m.add((7.05, a, zz), (8.95, b, zz + 0.3), flat("bronze.2"), name=f"{name}_cage{zz}")
        # glass needle
        n = 5
        for i in range(n):
            d0, d1 = 2.7 + (L - 1.6) * i / n, 2.7 + (L - 1.6) * (i + 1) / n
            hw = 0.75 * (1 - i / n) + 0.25
            a, b = _lo(Y(d0), Y(d1))
            m.add((8 - hw * 0.8, a, 8 - hw), (8 + hw * 0.8, b, 8 + hw),
                  lambda t: "frost.2" if t.c == 0 else ("cyan.4" if t.c < t.w - 1 else "cyan.3"), name=f"{name}_needle{i}")
    def cord(m):
        cord_knots(m, lambda i: tone(TWINE, 2 if i % 2 else 1), gem(SEAGLASS, "frost.2"))
    pair(m, one, cord)
    return m, "Band daggers (dunes): sea-glass stinger needles over caged amber venom sacs, sand cord"


# ---------------------------------------------------------------------------- daggers_tundra
@reg("daggers_tundra", "daggers", "a")
def daggers_tundra():
    """Ivory fangs: each blade is a curved ivory fang (wide root, sweeping toward +Z, a lit ridge), set in a
    frost-steel cup with a fur collar, blue cord grips, frost pommel studs, a blue cord between them."""
    m = HModel("daggers_tundra")

    def one(m, base, sgn, name, L):
        def pom(m, y, sgn, name):
            a, b = _lo(y, y - sgn * 0.8)
            m.add((7.4, a, 7.4), (8.6, b, 8.6), gem(ICE, "holy.2"), name=f"{name}_pommel")
        Y = dagger_hilt(m, base, sgn, name, wrap(BLUE, 2, pitch=0.75, lean=0.5), metal(FROSTSTEEL, 2), pom, guard_w=(7.0, 9.0))
        a, b = _lo(Y(0.1), Y(0.9))
        m.add((7.1, a, 6.6), (8.9, b, 9.4), lambda t: "parch.5" if t.r == 0 else ("parch.4" if (t.c % 2) else "parch.3"),
              name=f"{name}_fur")
        pts = catmull([(8.0, 0.9), (8.2, 3.0), (8.9, 5.6), (10.2, L - 0.4), (11.2, L + 0.6)], step=1.1)
        n = len(pts) - 1
        for i, (p, q) in enumerate(zip(pts, pts[1:])):
            th = 2.0 - 1.6 * i / max(1, n - 1)
            seg(m, (p[0], Y(p[1])), (q[0], Y(q[1])), th,
                lambda t: ("parch.5" if t.c == 0 or t.r == 0 else ("parch.4" if t.c < t.w - 1 else "parch.2")) if t.side else "parch.4",
                xt=min(1.2, th), over=0.3, name=f"{name}_fang{i}")
    pair(m, one, lambda m: cord_knots(m, lambda i: tone(BLUE, 1 + i % 2), tone(["parch.3", "parch.4", "parch.5"], 1)))
    return m, "Band daggers (tundra): curved ivory fangs in frost-steel cups with fur collars, blue cord"


# ---------------------------------------------------------------------------- daggers_deep
@reg("daggers_deep", "daggers", "a")
def daggers_deep():
    """Tentacle blades: each blade a tapering violet tentacle that curls at the tip, a row of pale suckers on
    the inner curve, rooted in a void-steel collar; violet grips, slit-eye pommels, a void chain between."""
    m = HModel("daggers_deep")

    def one(m, base, sgn, name, L):
        def pom(m, y, sgn, name):
            a, b = _lo(y, y - sgn * 1.2)
            octo(m, (7.2, a, 7.2), (8.8, b, 8.8), metal(VSTEEL, 2), "x", name=f"{name}_pommel")
            m.add((7.1, (a + b) / 2 - 0.15, 7.7), (8.9, (a + b) / 2 + 0.15, 8.3), flat("vio.4"), emission=9, name=f"{name}_slit")
        Y = dagger_hilt(m, base, sgn, name, wrap(VLEATHER, 1, pitch=0.75, lean=0.7), metal(VSTEEL, 3), pom, guard_w=(6.9, 9.1))
        pts = catmull([(8.0, 0.9), (7.6, 3.4), (8.4, 6.0), (9.6, L - 1.0), (10.0, L + 0.4), (9.2, L + 0.9)], step=1.0)
        n = len(pts) - 1
        for i, (p, q) in enumerate(zip(pts, pts[1:])):
            th = 1.8 - 1.35 * i / max(1, n - 1)
            seg(m, (p[0], Y(p[1])), (q[0], Y(q[1])), th,
                by_face(tone(VLEATHER, 2 if i % 2 else 1), up=tone(VLEATHER, 3)), xt=th, over=0.3, name=f"{name}_tent{i}")
            if 1 <= i < n - 2 and i % 2 == 0:
                for x0 in (8 - th / 2 - 0.15, 8 + th / 2 - 0.1):
                    m.add((x0, Y(p[1]) - 0.25, p[0] - 0.25 - th * 0.2), (x0 + 0.25, Y(p[1]) + 0.25, p[0] + 0.25 - th * 0.2),
                          flat("vio.4"), name=f"{name}_sucker{i}_{x0:.2f}")
    pair(m, one, lambda m: cord_chain(m, ("vio.1", "steel.1"), metal(["ink.2", "vio.0", "steel.0"], 1)))
    return m, "Band daggers (deep): curling violet tentacle blades with suckers, void chain"


# ---------------------------------------------------------------------------- daggers_belfry
@reg("daggers_belfry", "daggers", "a")
def daggers_belfry():
    """Belfry stilettos: square needle blades (turned 45 degrees, bright steel, gold-lined root), long gold
    cross guards with knobbed ends, black grips wound with gold wire, gold bell-shaped pommels, a violet silk
    tassel at each pommel and a gold chain between."""
    m = HModel("daggers_belfry")

    def one(m, base, sgn, name, L):
        def pom(m, y, sgn, name):
            bell(m, 8.0, y - sgn * 1.4 if sgn > 0 else y + 0.2, 8.0, 1.6, 1.6, metal(GOLD, 3), name=f"{name}_pommel",
                 mouth_down=sgn > 0)
        Y = dagger_hilt(m, base, sgn, name, wrap(["ink.1", "ink.3", "gold.2", "gold.3"], 1, pitch=0.5, lean=0.8),
                        metal(GOLD, 3), pom, guard_w=(4.6, 11.4))
        for zc in (4.4, 11.6):
            a, b = _lo(Y(-0.2), Y(1.1))
            m.add((7.3, a, zc - 0.45), (8.7, b, zc + 0.45), metal(GOLD, 3), name=f"{name}_knob{zc}")
        n = 5
        for i in range(n):
            d0, d1 = 0.9 + L * i / n, 0.9 + L * (i + 1) / n
            h = 0.65 * (1 - i / n) + 0.2
            a, b = _lo(Y(d0), Y(d1))
            m.add((8 - h, a, 8 - h), (8 + h, b, 8 + h), lambda t, i=i: ("gold.4" if i == 0 and t.c % 2 == 0 else
                                                                   ("physical.1" if t.c < t.w / 2 else "steel.2")),
                  rot=("y", 45, (8.0, (a + b) / 2, 8.0)), name=f"{name}_needle{i}")
    def cord(m):
        cord_chain(m, ("gold.2", "gold.4"), metal(GOLD, 2))
        # violet tassel on the lower pommel's side
        seg(m, (8.6, -2.0), (9.6, -3.6), 0.35, flat("vio.2"), xt=0.35, name="tassel_cord")
        m.add((9.25, -6.0, 9.25), (10.05, -3.6, 10.05), wrap(["vio.1", "vio.2", "vio.3", "vio.4"], 2, pitch=0.5, lean=0.0),
              name="tassel")
    pair(m, one, cord)
    return m, "Band daggers (belfry): square steel needle stilettos, long gold cross guards, gold chain and violet tassel"


# ---------------------------------------------------------------------------- daggers_resonant
@reg("daggers_resonant", "daggers", "a")
def daggers_resonant():
    """Resonant shards: crystal blades (widest a third up, faceted) in gold hilts with ring pommels; no cord -
    the second dagger floats point-down a hand's width under the fist, held by resonance (the gap is the
    design), a small gold ring floating between the two pommels."""
    m = HModel("daggers_resonant")

    def one(m, base, sgn, name, L):
        def pom(m, y, sgn, name):
            a, b = _lo(y, y - sgn * 1.4)
            octagon_ring(m, (a + b) / 2, 8.0, 0.8, 0.4, metal(GOLD, 3), x=8.0, xt=0.8, name=f"{name}_pring", n=8, phase=22.5)
        Y = dagger_hilt(m, base, sgn, name, wrap(CREAM, 1, pitch=0.6, lean=0.5), metal(GOLD, 3), pom, guard_w=(6.6, 9.4))
        n = 6
        for i in range(n):
            d0, d1 = 0.9 + L * i / n, 0.9 + L * (i + 1) / n
            k = (i + 0.5) / n
            hw = 1.6 * (math.sin(min(1.0, k / 0.35) * math.pi / 2) if k < 0.35 else (1 - (k - 0.35) / 0.65) ** 0.9) + 0.25
            a, b = _lo(Y(d0), Y(d1))
            m.add((7.7, a, 8 - hw), (8.3, b, 8 + hw), crystal, name=f"{name}_shard{i}")
            if hw > 0.8:
                m.add((7.5, a, 7.6), (8.5, b, 8.4), lambda t: "cyan.5" if t.z < 8 else "cyan.3", name=f"{name}_ridge{i}")
    def floats(m):
        octagon_ring(m, -0.2, 8.0, 0.9, 0.35, metal(GOLD, 3, rim=False), x=8.0, xt=0.5, name="float_ring", n=8, phase=22.5)
        diamond(m, -0.2, 8.0, 0.4, 0.6, crystal, name="float_gem", emission=12)
    pair(m, one, floats)
    return m, "Band daggers (resonant): faceted crystal shards in gold hilts, the second blade floating under the fist"


# ============================================================================ bows
# Bows keep the vanilla bow layout (XY plane, grip at (4, 11.5), hero bow_dunes frame): s runs along the
# limbs toward the upper-right tip, n toward the belly / arrow tip. Draw states bend the outer limbs back.
_SQ = math.sqrt(0.5)
_C = (7.55, 7.95)
BOW_HOLD = (4.0, 11.5, 8.0)


def bp(s, n):
    return (_C[0] + s * _SQ - n * _SQ, _C[1] + s * _SQ + n * _SQ)


DRAW = {None: 0.0, 0: 2.6, 1: 3.8, 2: 5.0}
FLEX = {None: 0.0, 0: 0.5, 1: 0.8, 2: 1.1}


def bow(ident, pull, *, profile, limb_mat, t0=1.6, t1=0.7, zt=1.0, belly=None, riser=(3.2, 2.2, 1.6), riser_mat=None,
        grip_mat=None, grip=(-1.6, 1.2), shelf_mat=None, tip=None, string="parch.4", string_emit=0, arrow=None,
        extra=None, skip_root=2, step=1.3):
    """Generic bow on the family frame. profile: [(s, n)] of the upper limb centre line from the riser out (the
    lower limb mirrors it). limb_mat(i, n, sg) -> material. tip(m, (x, y), sg, name). arrow = (shaft, head, fletch).
    extra(m, limbs, pull) adds band ornaments; limbs = {sg: [(s, n) points]}."""
    m = HModel(ident if pull is None else f"{ident}_pulling_{pull}")
    flex = FLEX[pull]
    draw = DRAW[pull]
    L = profile[-1][0]

    def limb(sg):
        out = []
        for s, n in profile:
            k = max(0.0, (s - L * 0.45) / (L * 0.55))
            out.append((sg * s * (1 - flex * 0.02), n - flex * 1.1 * k ** 1.3))
        return out
    limbs = {}
    for sg, nm in ((1, "up"), (-1, "low")):
        cl = catmull(limb(sg), step=step)
        limbs[sg] = cl
        nseg = len(cl) - 1
        for i, (a, b) in enumerate(zip(cl, cl[1:])):
            if i < skip_root:
                continue
            k = i / max(1, nseg - 1)
            th = t0 + (t1 - t0) * k
            seg_xy(m, bp(*a), bp(*b), th, limb_mat(i, nseg, sg), z=8.0, zt=zt, over=0.3, name=f"limb_{nm}{i}")
            if belly:
                oa, ob = bp(a[0], a[1] - th * 0.42), bp(b[0], b[1] - th * 0.42)
                seg_xy(m, oa, ob, 0.35, belly, z=8.0, zt=zt + 0.2, over=0.3, name=f"belly_{nm}{i}")
        if tip:
            tip(m, bp(*cl[-1]), sg, nm)
    rl, rw, rz = riser
    rn = profile[0][1]
    seg_xy(m, bp(-rl, rn), bp(rl, rn), rw, riser_mat, z=8.0, zt=rz, over=0.0, name="riser")
    if grip_mat:
        seg_xy(m, bp(grip[0], rn + 0.3), bp(grip[1], rn + 0.3), rw - 0.1, grip_mat, z=8.0, zt=rz + 0.3, over=0.0, name="grip")
    if shelf_mat:
        seg_xy(m, bp(1.2, rn - 0.4), bp(2.6, rn - 0.4), 1.0, shelf_mat, z=8.0, zt=rz + 0.5, over=0.0, name="shelf")
    up, lo = bp(*limbs[1][-1]), bp(*limbs[-1][-1])
    tip_n = limbs[1][-1][1]
    mid = bp(0.0, tip_n - 0.6 - draw * 1.6) if pull is not None else ((up[0] + lo[0]) / 2, (up[1] + lo[1]) / 2)
    SM = flat(string)
    seg_xy(m, up, mid, 0.3, SM, z=8.0, zt=0.3, over=0.1, name="string_up", emission=string_emit)
    seg_xy(m, mid, lo, 0.3, SM, z=8.0, zt=0.3, over=0.1, name="string_low", emission=string_emit)
    if pull is not None:
        shaft, head, fl = arrow or ("wood.2", "steel.2", "parch.4")
        nb = tip_n - 0.6 - draw * 1.6
        seg_xy(m, bp(0.0, nb), bp(0.0, rn + 4.6), 0.4, flat(shaft), z=8.0, zt=0.4, over=0.0, name="arrow")
        hx, hy = bp(0.0, rn + 5.2)
        m.add((hx - 0.6, hy - 0.6, 7.7), (hx + 0.6, hy + 0.6, 8.3), flat(head), rot=("z", 45, (hx, hy, 8.0)), name="arrow_head")
        seg_xy(m, bp(0.0, nb + 0.3), bp(0.0, nb + 2.0), 1.0, flat(fl), z=8.0, zt=0.2, over=0.0, name="fletch")
    if extra:
        extra(m, limbs, pull)
    m.hold = BOW_HOLD
    return m


def bow_reg(ident, comment, **kw):
    """Register a bow whose spec is fixed (kw) - the builder takes the draw state."""
    def fn(pull):
        return bow(ident, pull, **kw), (comment if pull is None else f"{comment} - draw state {pull}")
    reg(ident, "bow", "a")(fn)


def at(limbs, sg, frac):
    """Point (s, n) at fraction ``frac`` along limb sg."""
    pts = limbs[sg]
    return pts[min(len(pts) - 1, int(frac * (len(pts) - 1)))]


# ---------------------------------------------------------------------------- bow_fields
def _fields_tip(m, p, sg, nm):
    x, y = p
    m.add((x - 0.6, y - 0.6, 7.4), (x + 0.6, y + 0.6, 8.6), wrap(TWINE, 2, pitch=0.5, lean=0.0, axis="x"),
          rot=("z", 45, (x, y, 8.0)), name=f"nock_{nm}")


def _fields_extra(m, limbs, pull):
    # two twine whippings on each limb (where a self bow is bound against splitting)
    for sg in (1, -1):
        s, n = at(limbs, sg, 0.45)
        x, y = bp(s, n)
        m.add((x - 0.55, y - 0.55, 7.3), (x + 0.55, y + 0.55, 8.7), wrap(TWINE, 2, pitch=0.5, lean=0.0, axis="x"),
              rot=("z", 45, (x, y, 8.0)), name=f"whip{sg}")


bow_reg("bow_fields", "Band bow (fields): short ash self bow, twine grip and whippings, plain nocks",
        profile=[(0.0, 4.4), (2.6, 4.3), (5.2, 3.6), (7.6, 2.4), (9.6, 0.9), (10.8, -0.1)],
        limb_mat=lambda i, n, sg: grain(ASHWOOD, 1, axis="x", seed=i), t0=1.5, t1=0.8,
        riser=(2.4, 1.9, 1.4), riser_mat=grain(ASHWOOD, 1, axis="x"), grip_mat=wrap(TWINE, 1, pitch=0.75, lean=0.0, axis="x"),
        grip=(-1.4, 1.0), tip=_fields_tip, string="parch.3", arrow=("wood.2", "steel.2", "parch.4"), extra=_fields_extra)


# ---------------------------------------------------------------------------- bow_rustwood
def _rust_tip(m, p, sg, nm):
    x, y = p
    m.add((x - 0.7, y - 0.7, 7.3), (x + 0.7, y + 0.7, 8.7), metal(RUST, 2), rot=("z", 45, (x, y, 8.0)), name=f"cap_{nm}")


def _rust_extra(m, limbs, pull):
    # an iron vine winding the length of each limb (alternating faces) + a tendril curl near each tip
    for sg in (1, -1):
        pts = limbs[sg][2:]
        for i, (a, b) in enumerate(zip(pts, pts[1:])):
            z = 8.65 if i % 2 else 7.35
            seg_xy(m, bp(a[0], a[1] + 0.55), bp(b[0], b[1] - 0.45), 0.35, flat("uncommon.0" if i % 3 else "ink.4"), z=z, zt=0.3,
                   over=0.1, name=f"vine{sg}_{i}")
        s, n = at(limbs, sg, 0.72)
        c = catmull([(s, n + 0.5), (s + sg * 0.6, n + 1.6), (s + sg * 1.6, n + 1.7), (s + sg * 1.6, n + 1.0)], step=0.6)
        for i, (a, b) in enumerate(zip(c, c[1:])):
            seg_xy(m, bp(*a), bp(*b), 0.3, flat("uncommon.1"), z=8.0, zt=0.3, over=0.1, name=f"tendril{sg}_{i}")
    for sv in (-2.6, 2.6):
        a, b = bp(sv - 0.3, 5.0), bp(sv + 0.3, 5.0)
        seg_xy(m, a, b, 2.4, metal(RUST, 2), z=8.0, zt=1.9, over=0.0, name=f"band{sv}")


bow_reg("bow_rustwood", "Band bow (rustwood): black-iron longbow wound with an iron vine, tendril curls, rust caps",
        profile=[(0.0, 5.0), (2.8, 4.9), (6.0, 4.0), (9.0, 2.6), (11.4, 1.2), (12.8, 0.6)],
        limb_mat=lambda i, n, sg: metal(["ink.2", "ink.3", "ink.5", "steel.1"], 2), t0=1.4, t1=0.75,
        riser=(3.0, 2.1, 1.6), riser_mat=metal(BLACKIRON, 2), grip_mat=wrap(DARKLEATHER, 2, pitch=0.75, lean=0.0, axis="x"),
        tip=_rust_tip, string="steel.2", arrow=("wood.1", "steel.1", "rust.2"), extra=_rust_extra)


# ---------------------------------------------------------------------------- bow_tundra
def _bone(i, n, sg):
    def f(t):
        if t.d in ("up", "down"):
            return "parch.4"
        if i % 3 == 0 and (t.c in (0, t.w - 1)):
            return "parch.2"                                   # joint lines between the bone segments
        return "parch.5" if t.r == 0 else ("parch.4" if t.r < t.h - 1 else "parch.3")
    return f


def _tundra_tip(m, p, sg, nm):
    x, y = p
    m.add((x - 0.75, y - 0.75, 7.25), (x + 0.75, y + 0.75, 8.75), gem(ICE, "holy.2"), rot=("z", 45, (x, y, 8.0)), name=f"frost_{nm}")
    m.add((x - 0.35, y - 0.35, 7.1), (x + 0.35, y + 0.35, 8.9), flat("holy.2"), rot=("z", 45, (x, y, 8.0)), name=f"frost_hot_{nm}")


def _tundra_extra(m, limbs, pull):
    # bone knuckles along each limb and frost rings threaded on the string near the nocks
    for sg in (1, -1):
        for fr in (0.35, 0.65):
            s, n = at(limbs, sg, fr)
            x, y = bp(s, n)
            m.add((x - 0.7, y - 0.7, 7.35), (x + 0.7, y + 0.7, 8.65), tone(IVORY, 2), rot=("z", 45, (x, y, 8.0)), name=f"knuckle{sg}{fr}")
    up, lo = bp(*limbs[1][-1]), bp(*limbs[-1][-1])
    tip_n = limbs[1][-1][1]
    mid = bp(0.0, tip_n - 0.6 - DRAW[pull] * 1.6) if pull is not None else ((up[0] + lo[0]) / 2, (up[1] + lo[1]) / 2)
    for end, nm in ((up, "u"), (lo, "l")):
        x, y = end[0] + (mid[0] - end[0]) * 0.16, end[1] + (mid[1] - end[1]) * 0.16
        m.add((x - 0.45, y - 0.45, 7.6), (x + 0.45, y + 0.45, 8.4), flat("frost.1"), name=f"ring_{nm}")


bow_reg("bow_tundra", "Band bow (tundra): bone-white segmented limbs, bone knuckles, ice tips, frost rings on the string",
        profile=[(0.0, 5.0), (2.6, 4.9), (5.4, 4.1), (8.0, 2.8), (10.2, 1.6), (11.8, 1.4)],
        limb_mat=_bone, t0=1.55, t1=0.8, belly=metal(BLUE, 2, rim=False),
        riser=(3.0, 2.2, 1.6), riser_mat=metal(FROSTSTEEL, 2), grip_mat=wrap(BLUE, 2, pitch=0.75, lean=0.0, axis="x"),
        tip=_tundra_tip, string="frost.2", arrow=("parch.3", "frost.2", "holy.2"), extra=_tundra_extra)


# ---------------------------------------------------------------------------- bow_mire
def _char(i, n, sg):
    def f(t):
        if t.d in ("up", "down"):
            return "ash.2"
        return "ash.3" if t.r == 0 else ("ash.2" if t.r < t.h - 1 else "ash.1")
    return f


def _mire_tip(m, p, sg, nm):
    x, y = p
    m.add((x - 0.7, y - 0.7, 7.3), (x + 0.7, y + 0.7, 8.7), metal(SOOT, 3), rot=("z", 45, (x, y, 8.0)), name=f"cap_{nm}")
    m.add((x - 0.3, y - 0.3, 7.15), (x + 0.3, y + 0.3, 8.85), flat("fire.1"), rot=("z", 45, (x, y, 8.0)), emission=6, name=f"ember_{nm}")


def _mire_extra(m, limbs, pull):
    for sg in (1, -1):
        # one ember crack per limb: a short glowing split along the limb on both faces
        pts = limbs[sg]
        i = int(0.55 * (len(pts) - 1))
        a, b = pts[i], pts[i + 1]
        for z in (7.38, 8.42):
            seg_xy(m, bp(a[0], a[1] + 0.1), bp(b[0], b[1] + 0.1), 0.3, flat("fire.1"), z=z + 0.1, zt=0.2, over=0.4,
                   emission=6, name=f"ember{sg}{z}")


bow_reg("bow_mire", "Band bow (mire): charred longbow with glowing embers in the char, soot caps, cloth grip",
        profile=[(0.0, 5.0), (2.8, 4.9), (6.0, 4.0), (9.0, 2.6), (11.4, 1.3), (12.8, 0.8)],
        limb_mat=_char, t0=1.5, t1=0.8, riser=(3.0, 2.2, 1.6), riser_mat=metal(SOOT, 2),
        grip_mat=wrap(["ink.2", "ash.1", "cloth.0", "ash.2"], 1, pitch=0.75, lean=0.0, axis="x"),
        tip=_mire_tip, string="ash.4", arrow=("ash.2", "fire.1", "ash.3"), extra=_mire_extra)


# ---------------------------------------------------------------------------- bow_deep
def _tent(i, n, sg):
    return by_face(tone(VLEATHER, 2 if i % 2 else 1), up=tone(VLEATHER, 3), down=tone(VLEATHER, 0))


def _deep_extra(m, limbs, pull):
    for sg in (1, -1):
        s, n = limbs[sg][-1]
        c = catmull([(s, n), (s + sg * 0.6, n - 1.0), (s + sg * 0.1, n - 1.9), (s - sg * 0.6, n - 1.5)], step=0.6)
        for i, (a, b) in enumerate(zip(c, c[1:])):
            seg_xy(m, bp(*a), bp(*b), 0.6 - 0.08 * i, tone(VLEATHER, 2), z=8.0, zt=0.7, over=0.15, name=f"curl{sg}_{i}")
        for fr in (0.3, 0.5, 0.7):
            s2, n2 = at(limbs, sg, fr)
            x, y = bp(s2, n2 - 0.55)
            for z in (7.42, 8.38):
                m.add((x - 0.28, y - 0.28, z), (x + 0.28, y + 0.28, z + 0.2), flat("vio.4"), name=f"sucker{sg}{fr}{z}")
    # void eye on the riser
    x, y = bp(-2.4, 5.0)
    for z in (7.1, 8.7):
        m.add((x - 0.5, y - 0.5, z), (x + 0.5, y + 0.5, z + 0.2), flat("vio.4"), rot=("z", 45, (x, y, z + 0.1)), emission=10, name=f"eye{z}")


bow_reg("bow_deep", "Band bow (deep): tentacle limbs with suckers curling at the tips, void-light string, riser eye",
        profile=[(0.0, 5.0), (2.6, 4.8), (5.4, 3.9), (8.0, 2.6), (10.2, 1.6), (11.4, 1.4)],
        limb_mat=_tent, t0=1.8, t1=0.65, zt=1.2, riser=(3.0, 2.2, 1.8), riser_mat=metal(VSTEEL, 2),
        grip_mat=wrap(VLEATHER, 1, pitch=0.75, lean=0.0, axis="x"), string="vio.4", string_emit=8,
        arrow=("ink.4", "vio.3", "vio.2"), extra=_deep_extra)


# ---------------------------------------------------------------------------- bow_belfry
def _belfry_limb(i, n, sg):
    if i % 4 == 2:
        return engraved(GOLD, 2)
    return metal(BRIGHT, 2)


def _belfry_tip(m, p, sg, nm):
    x, y = p
    m.add((x - 0.75, y - 0.75, 7.25), (x + 0.75, y + 0.75, 8.75), metal(GOLD, 3), rot=("z", 45, (x, y, 8.0)), name=f"finial_{nm}")


def _belfry_extra(m, limbs, pull):
    # small gold bell hanging under the grip (asymmetry) and a ruby set in the riser
    gx, gy = bp(-1.8, 6.2)
    m.add((gx - 0.2, gy - 1.6, 7.8), (gx + 0.2, gy, 8.2), flat("gold.2"), name="bell_link")
    bell(m, gx, gy - 3.4, 8.0, 1.5, 1.8, metal(GOLD, 3), lip=metal(GOLD, 2), name="hang_bell", depth=1.5)
    x, y = bp(2.0, 5.0)
    m.add((x - 0.55, y - 0.55, 7.0), (x + 0.55, y + 0.55, 9.0), gem(RUBY, "hp.3"), rot=("z", 45, (x, y, 8.0)), name="ruby")


bow_reg("bow_belfry", "Band bow (belfry): bright steel recurve with engraved gold bands, gold riser, ruby, a bell under the grip",
        profile=[(0.0, 5.0), (2.6, 4.9), (5.4, 4.2), (8.0, 3.0), (10.0, 2.0), (11.4, 2.2), (12.4, 3.0)],
        limb_mat=_belfry_limb, t0=1.5, t1=0.75, belly=metal(GOLD, 2, rim=False),
        riser=(3.2, 2.2, 1.6), riser_mat=engraved(GOLD, 2), grip_mat=wrap(DARKLEATHER, 2, pitch=0.75, lean=0.0, axis="x"),
        shelf_mat=metal(STEEL, 3), tip=_belfry_tip, string="parch.5", arrow=("ink.4", "physical.1", "hp.2"), extra=_belfry_extra)


# ---------------------------------------------------------------------------- bow_resonant
def _res_limb(i, n, sg):
    return metal(GOLD, 3, rim=False)


def _res_tip(m, p, sg, nm):
    x, y = p
    # the tip crystal floats a little beyond the limb end
    d = 1.0
    x2, y2 = x + sg * d * _SQ, y + sg * d * _SQ
    m.add((x2 - 0.75, y2 - 0.75, 7.25), (x2 + 0.75, y2 + 0.75, 8.75), crystal, rot=("z", 45, (x2, y2, 8.0)), emission=12, name=f"float_{nm}")
    m.add((x - 0.35, y - 0.35, 7.6), (x + 0.35, y + 0.35, 8.4), metal(GOLD, 3), name=f"nock_{nm}")


def _res_extra(m, limbs, pull):
    # crystal plates riding just off the back of each limb (a gap between plate and gold core), gold ring on the riser
    for sg in (1, -1):
        pts = limbs[sg]
        for k, fr in enumerate((0.3, 0.5, 0.7)):
            i = int(fr * (len(pts) - 1))
            a, b = pts[i], pts[min(len(pts) - 1, i + 1)]
            seg_xy(m, bp(a[0], a[1] + 1.15), bp(b[0], b[1] + 1.15), 0.7, crystal, z=8.0, zt=0.9, over=0.35, name=f"plate{sg}{k}")
    x, y = bp(0.0, 6.6)
    octagon_ring_xy(m, x, y, 1.3, 0.35, metal(GOLD, 3, rim=False), z=8.0, zt=0.5, name="riser_ring")


def octagon_ring_xy(m, cx, cy, r, t, mat, z=8.0, zt=0.5, name="ring", n=8):
    pts = [(cx + r * math.sin(math.radians(22.5 + i * 45)), cy + r * math.cos(math.radians(22.5 + i * 45))) for i in range(n + 1)]
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        seg_xy(m, a, b, t, mat, z=z, zt=zt, over=t / 2, name=f"{name}{i}")


bow_reg("bow_resonant", "Band bow (resonant): gold-core recurve with floating crystal plates and tips, cyan resonance string",
        profile=[(0.0, 5.0), (2.6, 4.9), (5.4, 4.2), (8.0, 3.0), (10.0, 2.1), (11.4, 2.3), (12.2, 3.0)],
        limb_mat=_res_limb, t0=1.2, t1=0.6, riser=(3.0, 2.0, 1.5), riser_mat=engraved(GOLD, 2),
        grip_mat=wrap(CREAM, 1, pitch=0.75, lean=0.0, axis="x"), tip=_res_tip, string="cyan.5", string_emit=8,
        arrow=("gold.3", "cyan.5", "cyan.4"), extra=_res_extra)


# ---------------------------------------------------------------------------- windrunner_weapon (set bow)
def _wind_extra(m, limbs, pull):
    # set-teal leather bands along the limbs, a wind ribbon trailing from under the upper tip, a feather charm
    for sg in (1, -1):
        for fr in (0.25, 0.55, 0.85):
            s, n = at(limbs, sg, fr)
            x, y = bp(s, n)
            m.add((x - 0.55, y - 0.55, 7.35), (x + 0.55, y + 0.55, 8.65), metal(SETC, 2, rim=False), rot=("z", 45, (x, y, 8.0)),
                  name=f"band{sg}{fr}")
    s, n = at(limbs, 1, 0.9)
    c = catmull([(s, n - 0.3), (s - 1.2, n - 1.6), (s - 0.6, n - 3.2), (s - 1.8, n - 4.6)], step=0.8)
    for i, (a, b) in enumerate(zip(c, c[1:])):
        seg_xy(m, bp(*a), bp(*b), 0.7 - 0.08 * i, flat("set.2" if i % 2 else "set.1"), z=8.6, zt=0.2, over=0.2, name=f"ribbon{i}")
    gx, gy = bp(-0.6, 6.3)
    m.add((gx - 0.15, gy - 1.4, 8.6), (gx + 0.15, gy, 8.9), flat("parch.3"), name="charm_cord")
    seg_xy(m, (gx, gy - 1.4), (gx - 0.6, gy - 3.6), 0.8, by_face(flat("parch.5"), side=lambda t: "parch.4" if t.c == 0 else "parch.5"),
           z=8.75, zt=0.2, over=0.1, name="feather")
    seg_xy(m, (gx, gy - 1.4), (gx - 0.55, gy - 3.4), 0.2, flat("set.2"), z=8.9, zt=0.1, over=0.0, name="feather_rachis")


def _wind_tip(m, p, sg, nm):
    x, y = p
    m.add((x - 0.6, y - 0.6, 7.4), (x + 0.6, y + 0.6, 8.6), metal(SETC, 2), rot=("z", 45, (x, y, 8.0)), name=f"nock_{nm}")


reg_wind = bow_reg("windrunner_weapon", "Set bow (windrunner): dark yew longbow with teal leather bands, wind ribbon, feather charm",
                   profile=[(0.0, 5.0), (2.8, 4.9), (6.0, 4.1), (9.0, 2.7), (11.4, 1.4), (12.9, 0.9)],
                   limb_mat=lambda i, n, sg: grain(["wood.0", "wood.1", "wood.2", "leather.2"], 1, axis="x", seed=i), t0=1.5, t1=0.75,
                   riser=(3.0, 2.2, 1.6), riser_mat=grain(["wood.0", "wood.1", "wood.2", "leather.2"], 1, axis="x"),
                   grip_mat=wrap(SETC, 1, pitch=0.75, lean=0.0, axis="x"), tip=_wind_tip, string="parch.4",
                   arrow=("wood.2", "steel.2", "set.2"), extra=_wind_extra)


# ============================================================================ set greatsword
@reg("bellwarden_oath_weapon", "greatsword", "a")
def bellwarden_oath_weapon():
    """Bellwarden's oath blade (set): bright steel greatsword whose broad fuller is filled with teal set enamel
    (the oath groove) between gold lines, a bronze guard drooping like the shoulders of a bell with a small
    bronze bell under the left shoulder, teal cord grip with gold rings, a gold ring pommel round a set gem."""
    m = HModel("bellwarden_oath_weapon")

    def flatf(t):
        if t.d in ("east", "west"):
            if t.c in (0, t.w - 1):
                return "steel.1"
            if 6.9 <= t.z <= 9.1 and 3.0 < t.y < 21.5:
                if t.z < 7.3 or t.z > 8.7:
                    return "gold.3"
                return "set.2" if t.z < 8.0 else "set.1"
            return "steel.3"
        return "physical.1"
    blade3(m, 1.0, 25.5, 4.75, 11.25, edge_bevel(BRIGHT, 4.75, 11.25, band=0.75, base=2, hot=3), flatf)
    tip3(m, 25.5, 3.25, diamond_bevel(BRIGHT, 2, 3), metal(BRIGHT, 2, rim=False))
    # bell-shoulder guard: centre block, arms drooping and flaring at the ends (a bell's shoulder + lip)
    m.add((6.5, -1.5, 6.0), (9.5, 1.0, 10.0), metal(BRONZE, 2), name="guard_block")
    for sgn, nm in ((1, "r"), (-1, "l")):
        pts = catmull([(8 + sgn * 1.8, 0.2), (8 + sgn * 4.0, 0.0), (8 + sgn * 5.6, -0.8), (8 + sgn * 6.4, -2.2)], step=1.3)
        curve_chain(m, pts, 1.6, 1.2, metal(BRONZE, 2), xt0=2.4, xt1=1.8, name=f"shoulder_{nm}")
        ex, ey = pts[-1]
        m.add((6.9, ey - 0.9, ex - 1.0), (9.1, ey - 0.2, ex + 1.0), metal(BRONZE, 3), name=f"lip_{nm}")
    m.add((6.4, -1.0, 7.25), (9.6, 0.5, 8.75), gem(SETC, "set.3"), name="guard_gem")
    m.add((7.75, -2.4, 3.15), (8.25, -1.2, 3.65), flat("bronze.2"), name="bell_link")
    bell(m, 8.0, -4.5, 3.4, 1.5, 2.1, metal(BRONZE, 3), lip=metal(BRONZE, 2), name="hang_bell", depth=1.5)
    grip2(m, -10.0, -1.5, wrap(SETC, 1, pitch=1.0, lean=0.5), r=0.85, ring_mat=metal(GOLD, 3), ring_y=-6.0)
    ring(m, -10.5, -9.75, 1.05, metal(GOLD, 3), name="ferrule_low")
    octagon_ring(m, -12.6, 8.0, 1.9, 0.55, metal(GOLD, 3), x=8.0, xt=1.2, name="pommel_ring", n=8, phase=22.5)
    diamond(m, -12.6, 8.0, 0.9, 1.5, gem(SETC, "set.3"), name="pommel_gem")
    m.hold = GS_HOLD
    return m, "Set greatsword (bellwarden oath): teal enamel oath fuller, bronze bell-shoulder guard with a small bell, ring pommel"
