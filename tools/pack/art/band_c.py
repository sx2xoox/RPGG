"""Band weapons, batch C families: whip, chain sickle, war fan, twin fans + the six batch C legendaries rebuilt
with the hero kit (see band_weapons.py).

Family frames = the hero weapons: whip_belfry (stock -6.5..3.5, thong hanging from it in the YZ plane, hold (8, -1.5, 8)),
chain_sickle_deep (haft -5..9.5, hooked blade out to +Z, chain sagging to -Z, hold (8, 2, 8)), war_fan_rustwood
(pivot (8, 6), radius 14, +-62 degrees, hold (8, 0, 8)), twin_fans_resonant (two fans from one pivot (8, 5),
radius 11, hold (8, -1.5, 8)).
"""
from __future__ import annotations

import math

from band_reg import *  # noqa: F401,F403
from band_reg import reg, ICONS
from band_a import curve_chain
import hero_icons as HI

# ============================================================================ whip
WHIP_HOLD = (8.0, -1.5, 8.0)
# The thong hangs from the stock instead of standing up in an S (critic: "a stiff shepherd's crook", feedback
# weapons_hold.md): it carries on past the ferrule for a hand's width, rolls over and falls, and its last third lies
# in a loose curl just off the ground. Points are (z, y) in the model's YZ plane. The path is drawn plumb for the
# third-person hold (stock 33 degrees above the horizontal, hero_display THIRD_PERSON["whip"]): world (forward f,
# up u) from the ferrule -> y = 5 + f cos33 + u sin33, z = 8 - f sin33 + u cos33.
THONG = [(8.0, 5.0), (8.0, 8.1), (6.9, 10.0), (4.8, 10.4), (2.1, 9.4), (-0.8, 7.5), (-3.6, 5.2), (-6.3, 3.1), (-9.0, 1.8),
         (-11.1, 2.1), (-12.5, 3.6), (-12.7, 5.3)]


def thong(m, plait, t0=1.3, t1=0.55, pts=None, step=1.6, name="thong"):
    pts = catmull(pts or THONG, step=step)
    taper_chain(m, pts, t0, t1, plait, name=name)
    return pts


def thick_at(pts, k, t0=1.3, t1=0.55):
    return t0 + (t1 - t0) * k / max(1, len(pts) - 2)


def end_dir(pts):
    (za, ya), (zb, yb) = pts[-2], pts[-1]
    L = math.hypot(zb - za, yb - ya)
    return (zb, yb), ((zb - za) / L, (yb - ya) / L)


def along(p, d, off):
    return (p[0] + d[0] * off, p[1] + d[1] * off)


def stock(m, mat, knob, ferrule, y0=-6.5, y1=3.5, r=0.8):
    m.add((8 - r, y0, 8 - r), (8 + r, y1, 8 + r), mat, name="stock")
    knob(m)
    m.add((6.95, y1, 6.95), (9.05, y1 + 1.5, 9.05), ferrule, name="ferrule")


def plaited(ramp, a=1, b=2):
    return lambda i, n: wrap(ramp, b if i % 2 else a, pitch=0.75, lean=1.0)


@reg("whip_fields", "whip", "c")
def whip_fields():
    """Drover's whip: a plaited tan-leather thong (two-tone plait), an ash stock bound in twine with a turned
    knob, a leather keeper at the ferrule, and a frayed twine cracker (three loose strands) at the tip."""
    m = HModel("whip_fields")
    stock(m, grain(ASHWOOD, 1, seed=2), lambda m: m.add((7.0, -8.6, 7.0), (9.0, -6.5, 9.0), grain(ASHWOOD, 2), name="knob"),
          wrap(TAN, 1, pitch=0.5, lean=0.0))
    m.add((7.05, -2.0, 7.05), (8.95, 2.0, 8.95), wrap(TWINE, 2, pitch=0.75, lean=0.6), name="bind")
    pts = thong(m, plaited(TAN, 1, 2))
    p, d = end_dir(pts)
    for k, ang in enumerate((-30, 0, 30)):
        a = math.radians(ang)
        dd = (d[0] * math.cos(a) - d[1] * math.sin(a), d[0] * math.sin(a) + d[1] * math.cos(a))
        seg(m, p, along(p, dd, 2.2), 0.3, flat("parch.3" if k != 1 else "parch.4"), xt=0.3, over=0.0, name=f"cracker{k}")
    m.hold = WHIP_HOLD
    return m, "Band whip (fields): plaited tan leather thong, twine-bound ash stock, frayed twine cracker"


@reg("whip_rustwood", "whip", "c")
def whip_rustwood():
    """Wire lash: the thong is two rust and steel wires twisted together, steel spikes standing out of it every
    few twists, a black-iron stock with a rust cog at the ferrule, ending in a hooked steel barb."""
    m = HModel("whip_rustwood")
    stock(m, metal(BLACKIRON, 2), lambda m: gear(m, -7.4, 8.0, 1.3, metal(RUST, 2), x=8.0, xt=1.6, teeth=6, name="knob"),
          metal(RUST, 2))
    gear(m, 5.4, 8.0, 1.4, metal(BRONZE, 2), plane="xz", xt=0.7, teeth=8, name="ferrule_cog")
    m.add((7.05, -3.0, 7.05), (8.95, 2.0, 8.95), wrap(DARKLEATHER, 2, pitch=1.0, lean=0.6), name="grip")
    twist = lambda i, n: (lambda t: ("rust.2" if ((t.c + t.r + i) // 2) % 2 else "steel.2") if t.side else "rust.1")
    pts = thong(m, twist, t0=1.1, t1=0.5)
    for k in range(3, len(pts) - 2, 3):
        (za, ya), (zb, yb) = pts[k], pts[k + 1]
        nz, ny = -(yb - ya), (zb - za)
        L = math.hypot(nz, ny)
        sg = 1 if (k // 3) % 2 else -1
        tip = (za + sg * nz / L * 1.3, ya + sg * ny / L * 1.3)
        seg(m, (za, ya), tip, 0.45, metal(STEEL, 3, rim=False), xt=0.45, over=0.0, name=f"spike{k}")
    p, d = end_dir(pts)
    q = along(p, d, 1.6)
    seg(m, p, q, 0.6, metal(STEEL, 3), xt=0.5, over=0.1, name="barb")
    seg(m, q, (q[0] - d[1] * 0.9 - d[0] * 0.6, q[1] + d[0] * 0.9 - d[1] * 0.6), 0.45, metal(STEEL, 3), xt=0.45, over=0.1, name="barb_hook")
    m.hold = WHIP_HOLD
    return m, "Band whip (rustwood): twisted rust-and-steel wire thong with spikes, cog ferrule, hooked barb"


@reg("whip_dunes", "whip", "c")
def whip_dunes():
    """Caravan whip: a sand-leather thong with sea-glass beads threaded on it at intervals, a brass stock wound
    with sand cloth and a brass knob, and a long sand tassel at the tip."""
    m = HModel("whip_dunes")
    BR = ["bronze.1", "gold.2", "gold.3", "gold.4"]
    stock(m, metal(BR, 2), lambda m: diamond(m, -7.6, 8.0, 1.3, 1.6, metal(GOLD, 3, rim=False), name="knob"), metal(BR, 3))
    m.add((7.05, -4.0, 7.05), (8.95, 2.0, 8.95), wrap(SAND, 1, pitch=0.9, lean=0.5), name="grip")
    pts = thong(m, plaited(SAND, 1, 2))
    for k in range(3, len(pts) - 1, 4):
        z, y = pts[k]
        th = thick_at(pts, k) + 0.4
        diamond(m, y, z, th * 0.75, th, gem(SEAGLASS, "frost.2"), name=f"bead{k}")
    p, d = end_dir(pts)
    seg(m, p, along(p, d, 0.8), 0.7, metal(BR, 3), xt=0.7, over=0.0, name="tassel_cap")
    seg(m, along(p, d, 0.8), along(p, d, 3.2), 1.0, wrap(SAND, 2, pitch=0.5, lean=0.0), xt=0.8, over=0.0, name="tassel")
    m.hold = WHIP_HOLD
    return m, "Band whip (dunes): sand-leather thong threaded with sea-glass beads, brass stock, sand tassel"


@reg("whip_tundra", "whip", "c")
def whip_tundra():
    """Sled-driver's whip: a white leather thong plaited with a blue strand, a ruff of white fur at the ferrule,
    a blue-wrapped frost-steel stock, and a shard of ice bound on as the tip."""
    m = HModel("whip_tundra")
    stock(m, metal(FROSTSTEEL, 2), lambda m: m.add((7.1, -8.0, 7.1), (8.9, -6.5, 8.9), gem(ICE, "holy.2"), name="knob"),
          metal(FROSTSTEEL, 3))
    m.add((7.05, -5.0, 7.05), (8.95, 2.0, 8.95), wrap(BLUE, 2, pitch=1.0, lean=0.5), name="grip")
    for i, (y0, y1, r) in enumerate(((4.4, 5.4, 1.6), (5.4, 6.2, 1.3))):
        octo(m, (8 - r, y0, 8 - r), (8 + r, y1, 8 + r), lambda t: "parch.5" if (t.c + i) % 2 else "parch.4", "y", name=f"fur{i}")
    pts = thong(m, lambda i, n: wrap(["mp.1", "parch.3", "parch.4", "parch.5"], 2 if i % 2 else 3, pitch=0.75, lean=1.0))
    p, d = end_dir(pts)
    m.add((7.6, p[1] - 0.4, p[0] - 0.4), (8.4, p[1] + 0.4, p[0] + 0.4), flat("mp.1"), name="binding")
    seg(m, p, along(p, d, 2.4), 0.9, ice, xt=0.8, over=0.0, name="ice_tip")
    diamond(m, along(p, d, 2.4)[1], along(p, d, 2.4)[0], 0.5, 0.7, flat("holy.2"), name="ice_point")
    m.hold = WHIP_HOLD
    return m, "Band whip (tundra): white leather thong with a blue strand, fur ruff, ice-shard tip"


@reg("whip_mire", "whip", "c")
def whip_mire():
    """Thorn lash: an ash-grey thong set with black thorns along alternating sides, a soot stock with a charred
    knob, and a smouldering knot at the tip (the one glowing part)."""
    m = HModel("whip_mire")
    stock(m, metal(SOOT, 2), lambda m: octo(m, (7.0, -8.6, 7.0), (9.0, -6.5, 9.0), metal(SOOT, 3), "x", name="knob"), metal(SOOT, 3))
    m.add((7.05, -4.0, 7.05), (8.95, 2.0, 8.95), wrap(["ink.2", "ash.1", "cloth.0", "ash.2"], 1, pitch=1.0, lean=0.9), name="grip")
    pts = thong(m, plaited(ASH, 2, 3))
    for k in range(2, len(pts) - 2, 2):
        (za, ya), (zb, yb) = pts[k], pts[k + 1]
        nz, ny = -(yb - ya), (zb - za)
        L = math.hypot(nz, ny)
        sg = 1 if (k // 2) % 2 else -1
        base = ((za + zb) / 2, (ya + yb) / 2)
        th = thick_at(pts, k)
        tip = (base[0] + sg * nz / L * (th / 2 + 0.9) + (zb - za) / L * 0.5, base[1] + sg * ny / L * (th / 2 + 0.9) + (yb - ya) / L * 0.5)
        seg(m, base, tip, 0.4, by_face(flat("ash.1"), up=flat("ash.3")), xt=0.4, over=0.0, name=f"thorn{k}")
    p, d = end_dir(pts)
    c = along(p, d, 0.6)
    octo(m, (7.4, c[1] - 0.6, c[0] - 0.6), (8.6, c[1] + 0.6, c[0] + 0.6), flat("fire.1"), "x", name="ember_knot", emission=10)
    m.add((7.3, c[1] - 0.25, c[0] - 0.25), (8.7, c[1] + 0.25, c[0] + 0.25), flat("fire.2"), name="ember_core", emission=12)
    m.hold = WHIP_HOLD
    return m, "Band whip (mire): ash thong set with black thorns, soot stock, smouldering ember knot at the tip"


@reg("whip_deep", "whip", "c")
def whip_deep():
    """Tentacle lash: the thong is a single violet tentacle, thick at the root and tapering, a row of pale
    suckers on the inner curve, the tip curled back on itself; a void-steel stock with a slit-eye knob."""
    m = HModel("whip_deep")
    stock(m, metal(VSTEEL, 3), lambda m: (octo(m, (7.0, -8.6, 7.0), (9.0, -6.5, 9.0), metal(VSTEEL, 2), "x", name="knob"),
                                          m.add((6.9, -7.75, 7.6), (9.1, -7.35, 8.4), flat("vio.4"), emission=10, name="knob_slit")),
          metal(VSTEEL, 3))
    m.add((7.05, -4.0, 7.05), (8.95, 2.0, 8.95), wrap(VLEATHER, 1, pitch=1.0, lean=0.7), name="grip")
    pts = THONG[:-1] + [(-12.2, 5.6), (-10.8, 5.9), (-10.1, 4.6), (-10.8, 3.6)]    # the tentacle tip curls back on itself
    pts = thong(m, lambda i, n: by_face(tone(VLEATHER, 2 if i % 2 else 1), up=tone(VLEATHER, 3)), t0=1.8, t1=0.45, pts=pts)
    for k in range(2, len(pts) - 4, 2):
        (za, ya), (zb, yb) = pts[k], pts[k + 1]
        th = thick_at(pts, k, 1.8, 0.45)
        nz, ny = -(yb - ya), (zb - za)
        L = math.hypot(nz, ny)
        cz, cy = (za + zb) / 2 - nz / L * th * 0.3, (ya + yb) / 2 - ny / L * th * 0.3
        for x0 in (8 - th / 2 - 0.12, 8 + th / 2 - 0.13):
            m.add((x0, cy - 0.25, cz - 0.25), (x0 + 0.25, cy + 0.25, cz + 0.25), flat("vio.4"), name=f"sucker{k}_{x0:.2f}")
    m.hold = WHIP_HOLD
    return m, "Band whip (deep): one tapering violet tentacle with suckers, curled tip, void-steel stock"


@reg("whip_resonant", "whip", "c")
def whip_resonant():
    """Resonant lash: a gold cord thong broken into lengths by cyan crystal nodes (each node a faceted bead that
    glows), a gold stock with a crystal knob, and a crystal point floating just beyond the tip."""
    m = HModel("whip_resonant")
    stock(m, metal(GOLD, 3), lambda m: diamond(m, -7.6, 8.0, 1.2, 1.4, crystal, name="knob", emission=12), engraved(GOLD, 2))
    m.add((7.05, -4.0, 7.05), (8.95, 2.0, 8.95), wrap(CREAM, 1, pitch=1.0, lean=0.5), name="grip")
    pts = thong(m, lambda i, n: wrap(GOLD, 3 if i % 2 else 2, pitch=0.75, lean=1.0), t0=1.1, t1=0.5)
    for k in range(3, len(pts) - 1, 3):
        z, y = pts[k]
        th = thick_at(pts, k, 1.1, 0.5) + 0.5
        diamond(m, y, z, th * 0.7, th, crystal, name=f"node{k}", emission=10)
    p, d = end_dir(pts)
    q = along(p, d, 1.4)
    diamond(m, q[1], q[0], 0.7, 0.8, crystal, name="float_point", emission=12)
    m.hold = WHIP_HOLD
    return m, "Band whip (resonant): gold cord thong with glowing crystal nodes, floating crystal point"


# ---------------------------------------------------------------------------- legendary whips
# Legendaries keep the family frame (stock, S thong, hold) but change the thong's STRUCTURE, not its colour:
# dune_thunder's outer half is fused lightning glass with forked spurs, breaking_note's thong is a column of
# bell-metal shards held apart by light, the last ones already floating free (art-director pass r8).
def _normal(pts, k):
    (za, ya), (zb, yb) = pts[k], pts[min(k + 1, len(pts) - 1)]
    L = math.hypot(zb - za, yb - ya) or 1.0
    return (-(yb - ya) / L, (zb - za) / L), ((zb - za) / L, (yb - ya) / L)


def fulgurite(t):
    """Lightning glass: hot white core column, pale yellow body, amber shadow on the lower edge."""
    if t.d == "down" or t.edge_bottom:
        return "lightning.0"
    if t.d == "up" or t.edge_top:
        return "holy.2"
    return "lightning.1" if (t.c + 2 * t.r) % 5 else "lightning.2"


@reg("dune_thunder", "whip", "c", icon="item/weapon_c/icon/dune_thunder")
def dune_thunder():
    """Dune Thunder (legendary): an engraved brass handle wound with sand leather between gold rings, a sand
    plaited thong ringed in gold - and from the middle on the thong is no longer leather but fused lightning
    glass (fulgurite): a glowing pale-yellow glass rope with forked spurs breaking off it on alternate sides,
    ending in a three-way cracker of glass bolts. The silhouette mark is the jagged, forking outer half."""
    m = HModel("dune_thunder")
    BR = ["bronze.1", "gold.2", "gold.3", "gold.4"]
    stock(m, engraved(BR, 2), lambda m: (m.add((6.9, -8.8, 6.9), (9.1, -6.5, 9.1), engraved(GOLD, 2), name="knob"),
                                         m.add((7.5, -9.6, 7.5), (8.5, -8.8, 8.5), metal(GOLD, 3), name="knob_cap"),
                                         m.add((6.6, -8.2, 7.5), (9.4, -7.1, 8.5), gem(["legendary.1", "lightning.1",
                                               "lightning.2", "holy.2"], "holy.2"), name="knob_glass", emission=10)),
          engraved(GOLD, 2))
    m.add((7.05, -5.0, 7.05), (8.95, 2.0, 8.95), wrap(SAND, 1, pitch=0.75, lean=0.6), name="grip")
    for yy in (-5.4, 2.0):
        ring(m, yy, yy + 0.5, 1.05, metal(GOLD, 3), name=f"ring{yy}")
    pts = catmull(THONG, step=1.6)
    n = len(pts) - 1
    cut = int(n * 0.45)                                    # leather -> glass
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = thick_at(pts, i)
        if i < cut:
            seg(m, a, b, th, wrap(SAND, 2 if i % 2 else 1, pitch=0.75, lean=1.0), xt=th, over=0.3, name=f"thong{i}")
        else:
            seg(m, a, b, th + 0.15, fulgurite, xt=th + 0.15, over=0.3, name=f"glass{i}", emission=11)
    for k in range(2, cut, 3):
        (za, ya), (zb, yb) = pts[k], pts[k + 1]
        th = thick_at(pts, k) + 0.35
        seg(m, (za, ya), ((za + zb) / 2, (ya + yb) / 2), th, metal(GOLD, 3), xt=th, over=0.0, name=f"gring{k}")
    # the strike scar where leather turns to glass: a scorched collar
    (za, ya) = pts[cut]
    ring_t = thick_at(pts, cut) + 0.5
    seg(m, pts[cut - 1], (za, ya), ring_t, metal(["ink.2", "ash.1", "legendary.0", "legendary.1"], 2), xt=ring_t, over=0.0,
        name="scorch")
    # forked spurs on alternate sides of the glass: two kinked strokes each, shorter toward the tip
    side = 1
    for k in range(cut + 1, n - 1, 2):
        (nz, ny), (dz, dy) = _normal(pts, k)
        base = pts[k]
        ln = 2.6 - 0.25 * (k - cut)
        mid = (base[0] + (nz * side * 0.8 + dz * 0.4) * ln, base[1] + (ny * side * 0.8 + dy * 0.4) * ln)
        tip = (mid[0] + (nz * side * 0.3 + dz * 0.7) * ln * 0.7, mid[1] + (ny * side * 0.3 + dy * 0.7) * ln * 0.7)
        seg(m, base, mid, 0.5, fulgurite, xt=0.5, over=0.15, name=f"spur{k}a", emission=12)
        seg(m, mid, tip, 0.35, flat("lightning.2"), xt=0.35, over=0.1, name=f"spur{k}b", emission=12)
        side = -side
    p, d = end_dir(pts)
    for k, ang in enumerate((-38, 0, 38)):
        a = math.radians(ang)
        dd = (d[0] * math.cos(a) - d[1] * math.sin(a), d[0] * math.sin(a) + d[1] * math.cos(a))
        q = along(p, dd, 2.0)
        seg(m, p, q, 0.45, fulgurite, xt=0.45, over=0.05, name=f"fork{k}", emission=12)
        diamond(m, q[1], q[0], 0.8, 0.9, lambda t: "holy.2" if t.c + t.r < 2 else "lightning.2", name=f"bolt{k}", emission=14)
    m.hold = WHIP_HOLD
    return m, "Dune Thunder: brass handle, gold-ringed sand thong that turns into forked lightning glass, glass-bolt cracker"


def bell_shard(t):
    """White-gold bell metal: lit rim on top, engraved dark seam on the lower edge, pale body."""
    if t.d == "up" or t.edge_top:
        return "holy.2"
    if t.d == "down" or t.edge_bottom:
        return "gold.3"
    return "gold.5" if t.c % 3 else "gold.4"


@reg("breaking_note", "whip", "c", icon="item/weapon_c/icon/breaking_note")
def breaking_note():
    """Breaking Note (legendary): woven, the story says, from the sound of the silence-day bell cracking. The
    thong is a column of white-gold bell shards strung on a cyan thread of light: each shard is a thick
    bevelled plate, the gaps between them glow, the gaps widen toward the tip and the last shards float free
    of the thread. A cracked bell is the pommel; the tip is the split lip of the bell, parted by a glowing seam."""
    m = HModel("breaking_note")
    stock(m, engraved(WGOLD, 2), lambda m: (bell(m, 8.0, -8.9, 8.0, 2.4, 2.2, metal(WGOLD, 3), name="knob")), engraved(WGOLD, 2))
    # the pommel bell's crack: a glowing line down one face of the bell
    m.add((6.75, -11.0, 8.3), (9.25, -9.2, 8.7), flat("cyan.5"), name="knob_crack", emission=14)
    m.add((7.05, -5.0, 7.05), (8.95, 2.0, 8.95), wrap(CREAM, 1, pitch=0.75, lean=0.5), name="grip")
    pts = catmull(THONG, step=1.6)
    n = len(pts) - 1
    free = n - 3                                           # the last shards float free of the thread
    # thread of light (shows in every gap)
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        if i >= free:
            break
        th = 0.8 - 0.25 * i / n
        seg(m, a, b, th, flat("cyan.5"), xt=th, over=0.2, name=f"thread{i}", emission=15)
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = thick_at(pts, i, 1.55, 0.8) * (1.0 if i % 2 else 0.86)      # uneven shards, not a uniform plait
        gap = 0.3 + 0.25 * i / n                           # fraction of the segment left open
        if i >= free:
            # drift: the shard sits further out along the curve and turned a little off the thread
            (dz, dy) = (b[0] - a[0], b[1] - a[1])
            shift = 0.35 * (i - free + 1)
            a = (a[0] + dz * shift, a[1] + dy * shift)
            b = (b[0] + dz * shift, b[1] + dy * shift)
            gap = 0.45
        q = (a[0] + (b[0] - a[0]) * (1 - gap), a[1] + (b[1] - a[1]) * (1 - gap))
        seg(m, a, q, th, bell_shard, xt=th * 1.15, over=0.0, name=f"shard{i}")
    p, d = end_dir(pts)
    p = (p[0] + d[0] * 1.2, p[1] + d[1] * 1.2)
    nz, ny = -d[1], d[0]
    for sg in (1, -1):
        c = (p[0] + nz * sg * 0.9 + d[0] * 0.9, p[1] + ny * sg * 0.9 + d[1] * 0.9)
        seg(m, (c[0] - d[0] * 0.8, c[1] - d[1] * 0.8), (c[0] + d[0] * 0.8 + nz * sg * 0.6, c[1] + d[1] * 0.8 + ny * sg * 0.6), 1.2,
            metal(WGOLD, 3), xt=1.5, over=0.0, name=f"lip{sg}")
    seg(m, p, along(p, d, 2.0), 0.35, flat("cyan.5"), xt=1.6, over=0.0, name="seam", emission=15)
    m.hold = WHIP_HOLD
    return m, "Breaking Note: white-gold bell shards strung on a glowing thread, the last ones floating free, split bell-lip tip"


# ============================================================================ chain sickle
CS_HOLD = (8.0, 2.0, 8.0)
BLADE = [(8.0, 11.0), (11.0, 11.6), (14.0, 11.0), (16.3, 9.2), (17.4, 6.6), (17.2, 4.6)]
CHAIN = [(8.0, -7.4), (7.4, -10.0), (6.0, -12.0), (4.0, -13.0), (2.0, -12.4)]


def sickle_blade(m, mat_at, t0=2.6, t1=1.0, xt=0.8, pts=None, step=1.4, name="blade"):
    pts = catmull(pts or BLADE, step=step)
    n = len(pts) - 1
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        th = t0 - (t0 - t1) * i / max(1, n - 1)
        seg(m, a, b, th, mat_at(i, n), xt=xt, over=0.35, name=f"{name}{i}")
    return pts


def edge_mat(back, body, edge, hot, spine=None):
    """Sickle blade face: inner (lower) edge honed bright, upper back darker, optional spine strip."""
    def at(i, n):
        def f(t):
            if t.d in ("north", "south", "up", "down"):
                return back
            if t.v > 0.72:
                return hot if t.v > 0.86 else edge
            if t.v < 0.22:
                return spine or back
            return body
        return f
    return at


def sickle_haft(m, haft, socket, butt, ring_face=("steel.2", "steel.1")):
    m.add((7.2, -5.0, 7.2), (8.8, 9.5, 8.8), haft, name="haft")
    m.add((7.0, 9.5, 7.0), (9.0, 11.5, 9.0), socket, name="socket")
    m.add((7.0, -6.0, 7.0), (9.0, -5.0, 9.0), butt, name="butt")

    def link(t):
        if t.c in (0, t.w - 1) or t.r in (0, t.h - 1):
            return ring_face[0] if t.r == 0 else ring_face[1]
        return None
    m.add((7.8, -7.6, 7.1), (8.2, -6.0, 8.9), link, name="pommel_ring")


def sickle_chain(m, face, edge, pts=None, t=1.0):
    pts = catmull(pts or CHAIN, step=1.25)
    chain(m, pts, mat_face=face, mat_edge=edge, t=t, name="link")
    return pts


@reg("chain_sickle_fields", "chain_sickle", "c")
def chain_sickle_fields():
    """Reaper's kama: an ash haft with an iron ferrule, a plain iron sickle blade (honed inner edge), and a
    twisted hemp rope instead of a chain, knotted to a river stone wrapped in twine."""
    m = HModel("chain_sickle_fields")
    sickle_haft(m, grain(ASHWOOD, 1, seed=6), metal(IRON, 2), metal(IRON, 2), ring_face=("steel.2", "steel.1"))
    sickle_blade(m, edge_mat("steel.2", "steel.2", "steel.3", "physical.1", spine="steel.1"))
    pts = catmull(CHAIN, step=1.0)
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        seg(m, a, b, 0.7, wrap(TWINE, 2 if i % 2 else 1, pitch=0.5, lean=1.0), xt=0.7, over=0.2, name=f"rope{i}")
    wz, wy = 1.0, -12.2
    octo(m, (7.0, wy - 1.1, wz - 1.3), (9.0, wy + 1.1, wz + 1.3), metal(["ink.4", "ash.2", "ash.3", "ash.4"], 2), "x", name="stone")
    m.add((6.9, wy - 0.3, wz - 1.35), (9.1, wy + 0.3, wz + 1.35), flat("parch.3"), name="stone_twine")
    m.hold = CS_HOLD
    return m, "Band chain sickle (fields): ash haft, plain iron sickle, hemp rope to a twine-bound river stone"


@reg("chain_sickle_rustwood", "chain_sickle", "c")
def chain_sickle_rustwood():
    """Scrap sickle: a saw-toothed iron hook (teeth on the inner edge raking back toward the haft, rust blooms on
    the flat), a riveted black-iron haft with rust bands, a rusted chain and a cog for a weight."""
    m = HModel("chain_sickle_rustwood")
    sickle_haft(m, metal(BLACKIRON, 2), metal(RUST, 2), metal(RUST, 2), ring_face=("rust.2", "rust.1"))
    for yy in (0.0, 5.0):
        m.add((7.0, yy, 7.0), (9.0, yy + 0.8, 9.0), metal(RUST, 2), name=f"band{yy}")
    pts = sickle_blade(m, lambda i, n: (lambda t: "rust.2" if (t.side and 0.3 < t.v < 0.6 and (t.c + i * 3) % 7 < 2) else
                                        edge_mat("steel.1", "steel.2", "steel.3", "physical.1", spine="steel.1")(i, n)(t)))
    for k in range(1, len(pts) - 2, 2):
        (za, ya), (zb, yb) = pts[k], pts[k + 1]
        th = 2.6 - 1.6 * k / (len(pts) - 2)
        nz, ny = (yb - ya), -(zb - za)
        L = math.hypot(nz, ny)
        base = (za + nz / L * th * 0.45, ya + ny / L * th * 0.45)
        seg(m, base, (base[0] + nz / L * 0.9 - (zb - za) / L * 0.6, base[1] + ny / L * 0.9 - (yb - ya) / L * 0.6), 0.6,
            metal(STEEL, 3, rim=False), xt=0.5, over=0.0, name=f"tooth{k}")
    sickle_chain(m, ("rust.1", "rust.2"), metal(RUST, 1))
    gear(m, -12.2, 1.0, 1.6, metal(RUST, 2), x=8.0, xt=1.4, teeth=8, name="weight")
    m.hold = CS_HOLD
    return m, "Band chain sickle (rustwood): saw-toothed rusting hook, riveted iron haft, rusted chain to a cog weight"


@reg("chain_sickle_dunes", "chain_sickle", "c")
def chain_sickle_dunes():
    """Scorpion sickle: a bronze hook with an amber seam inlaid along the blade, glass beads strung between the
    chain links, and a weight shaped like a scorpion's stinger - a bronze bulb curling into an amber barb."""
    m = HModel("chain_sickle_dunes")
    BR = ["bronze.1", "gold.2", "gold.3", "gold.4"]
    sickle_haft(m, wrap(SAND, 1, pitch=0.9, lean=0.5), metal(BR, 3), metal(BR, 3), ring_face=("gold.3", "gold.2"))

    def at(i, n):
        def f(t):
            if t.d in ("north", "south", "up", "down"):
                return "gold.3"
            if t.v > 0.75:
                return "gold.4"
            if 0.38 < t.v < 0.55:
                return "legendary.2"
            return "gold.2" if t.v < 0.25 else "bronze.2"
        return f
    sickle_blade(m, at)
    pts = sickle_chain(m, ("gold.2", "gold.3"), metal(BR, 2))
    for k in (2, 5):
        z, y = pts[k]
        diamond(m, y, z, 0.55, 0.9, gem(SEAGLASS, "frost.2"), name=f"bead{k}")
    wz, wy = 1.4, -12.6
    octo(m, (7.0, wy - 1.0, wz - 1.0), (9.0, wy + 1.0, wz + 1.0), metal(BR, 2), "x", name="bulb")
    curve_chain(m, catmull([(wz - 0.6, wy - 0.4), (wz - 1.8, wy - 0.2), (wz - 2.2, wy + 1.0), (wz - 1.6, wy + 2.0)], step=0.7), 0.9, 0.4,
                gem(AMBER, "legendary.3"), name="stinger")
    m.hold = CS_HOLD
    return m, "Band chain sickle (dunes): bronze hook with an amber seam, beaded chain, scorpion-stinger weight"


@reg("chain_sickle_tundra", "chain_sickle", "c")
def chain_sickle_tundra():
    """Frost claw: a pale frost-steel hook with an icy inner edge and two ice spurs on its back, a frost flower
    (crossed ice crystals) where the blade meets the socket, a blue cord haft, frost-steel chain, ice weight."""
    m = HModel("chain_sickle_tundra")
    sickle_haft(m, wrap(BLUE, 2, pitch=1.0, lean=0.5), metal(FROSTSTEEL, 2), metal(FROSTSTEEL, 2), ring_face=("frost.2", "steel.2"))
    pts = sickle_blade(m, edge_mat("steel.3", "parch.4", "frost.1", "frost.2", spine="steel.2"))
    for k, i in enumerate((3, 6)):
        za, ya = pts[i]
        diamond(m, ya + 1.5, za + 0.4, 0.8, 0.8, ice, name=f"spur{k}")
    for ang in (0, 45):
        m.add((7.6, 10.2, 8.4), (8.4, 12.6, 10.8), ice, rot=("x", ang if ang else 0.0001, (8.0, 11.4, 9.6)), name=f"flower{ang}")
    sickle_chain(m, ("steel.3", "frost.2"), metal(FROSTSTEEL, 2))
    diamond(m, -12.2, 1.0, 1.6, 1.4, gem(ICE, "holy.2"), name="weight")
    diamond(m, -12.2, 1.0, 0.8, 1.7, flat("holy.2"), name="weight_core")
    m.hold = CS_HOLD
    return m, "Band chain sickle (tundra): frost-steel hook with ice spurs, frost flower at the socket, ice weight"


@reg("chain_sickle_mire", "chain_sickle", "c")
def chain_sickle_mire():
    """Pyre sickle: an ash-steel hook with one ember crack glowing along the blade, a soot haft, a soot chain and
    a little iron censer for a weight with embers glowing through its slots."""
    m = HModel("chain_sickle_mire")
    sickle_haft(m, wrap(["ink.2", "ash.1", "cloth.0", "ash.2"], 1, pitch=1.0, lean=0.9), metal(SOOT, 3), metal(SOOT, 3),
                ring_face=("ash.3", "ash.2"))
    pts = sickle_blade(m, edge_mat("ash.2", "ash.2", "ash.4", "physical.1", spine="ash.1"))
    for i, (a, b) in enumerate(zip(pts[1:-2], pts[2:-1])):
        for x in (7.55, 8.35):
            seg(m, a, b, 0.25, flat("fire.1"), x=x + 0.05, xt=0.1, over=0.1, emission=9, name=f"crack{i}_{x}")
    sickle_chain(m, ("ash.2", "ash.3"), metal(SOOT, 2))
    wz, wy = 1.0, -12.4
    octo(m, (7.0, wy - 1.2, wz - 1.0), (9.0, wy + 1.0, wz + 1.0),
         lambda t: "fire.1" if (t.side and t.r in (2, 3) and t.c % 2 == 1) else metal(SOOT, 3)(t), "y", name="censer")
    m.add((7.4, wy + 1.0, wz - 0.4), (8.6, wy + 1.6, wz + 0.4), metal(SOOT, 3), name="censer_cap")
    m.add((7.5, wy - 0.6, wz - 0.5), (8.5, wy + 0.4, wz + 0.5), flat("fire.2"), emission=10, name="censer_coal")
    m.hold = CS_HOLD
    return m, "Band chain sickle (mire): ash-steel hook with a glowing ember crack, soot chain, smouldering censer weight"


@reg("chain_sickle_belfry", "chain_sickle", "c")
def chain_sickle_belfry():
    """Belfry sickle: a bright steel hook with a gold-capped back, engraved gold socket and gold bands on the
    black haft, a gold chain, and a bell clapper in gold as the weight (a ruby set in its ball)."""
    m = HModel("chain_sickle_belfry")
    sickle_haft(m, wrap(DARKLEATHER, 2, pitch=1.0, lean=0.5), engraved(GOLD, 2), metal(GOLD, 3), ring_face=("gold.4", "gold.2"))
    for yy in (0.5, 5.5):
        ring(m, yy, yy + 0.6, 0.95, metal(GOLD, 3), name=f"ring{yy}")
    pts = sickle_blade(m, edge_mat("steel.3", "steel.3", "physical.1", "physical.2", spine="gold.4"))
    for i, (a, b) in enumerate(zip(pts[:-2], pts[1:-1])):
        th = 2.6 - 1.6 * i / (len(pts) - 2)
        nz, ny = -(b[1] - a[1]), (b[0] - a[0])
        L = math.hypot(nz, ny)
        o = th * 0.42
        seg(m, (a[0] + nz / L * o, a[1] + ny / L * o), (b[0] + nz / L * o, b[1] + ny / L * o), 0.5, metal(GOLD, 3, rim=False),
            xt=1.0, over=0.3, name=f"gold_back{i}")
    sickle_chain(m, ("gold.4", "gold.2"), metal(GOLD, 2))
    wz, wy = 1.2, -12.0
    seg(m, (wz + 0.4, wy + 0.8), (wz - 0.2, wy - 1.0), 0.6, metal(GOLD, 3), xt=0.6, name="clapper_rod")
    octo(m, (7.0, wy - 2.8, wz - 1.4), (9.0, wy - 0.8, wz + 0.6), metal(GOLD, 3), "x", name="clapper_ball")
    m.add((6.85, wy - 2.2, wz - 0.8), (9.15, wy - 1.4, wz + 0.0), gem(RUBY, "hp.3"), name="clapper_ruby")
    m.hold = CS_HOLD
    return m, "Band chain sickle (belfry): bright steel hook with a gold back, gold chain, ruby-set gold clapper weight"


@reg("chain_sickle_resonant", "chain_sickle", "c")
def chain_sickle_resonant():
    """Resonant sickle: a hook of cyan crystal facets set on a gold spine, gold haft and chain, and a crystal
    weight floating a link's length beyond the chain's end inside a gold ring."""
    m = HModel("chain_sickle_resonant")
    sickle_haft(m, wrap(CREAM, 1, pitch=1.0, lean=0.5), engraved(GOLD, 2), metal(GOLD, 3), ring_face=("gold.4", "gold.2"))

    def at(i, n):
        def f(t):
            if t.d in ("north", "south", "up", "down"):
                return "cyan.4"
            if t.v < 0.2:
                return "gold.4"
            if t.v > 0.8:
                return "cyan.5"
            return "cyan.4" if (t.c + i) % 4 < 2 else "cyan.3"
        return f
    sickle_blade(m, at)
    pts = sickle_chain(m, ("gold.4", "gold.2"), metal(GOLD, 2), pts=CHAIN[:-1] + [(3.6, -12.9)])
    octagon_ring(m, -12.6, 1.2, 1.6, 0.4, metal(GOLD, 3, rim=False), x=8.0, xt=0.5, name="weight_ring", n=8, phase=22.5)
    diamond(m, -12.6, 1.2, 0.9, 1.0, crystal, name="weight", emission=12)
    m.hold = CS_HOLD
    return m, "Band chain sickle (resonant): faceted crystal hook on a gold spine, gold chain, floating crystal weight"


@reg("mire_reaper", "chain_sickle", "c", icon="item/weapon_c/icon/mire_reaper")
def mire_reaper():
    """Mire Reaper (legendary): a scorched haft wrapped in leather with soot-iron bands, a broad soot-steel
    crescent (honed inner edge, steel back, rust creeping in from the socket, an ember groove glowing along
    its middle), and a rusted chain whose links alternate plane, ending in a dead bell's clapper."""
    m = HModel("mire_reaper")
    sickle_haft(m, wrap(LEATHER, 1, pitch=1.0, lean=0.7), metal(SOOT, 3), metal(SOOT, 3), ring_face=("rust.2", "rust.1"))
    for yy in (-1.0, 7.0):
        m.add((7.0, yy, 7.0), (9.0, yy + 0.8, 9.0), metal(SOOT, 3), name=f"band{yy}")
    big = [(8.0, 11.0), (11.5, 12.2), (15.0, 11.8), (17.8, 9.6), (19.2, 6.4), (19.0, 3.4), (18.0, 1.8)]

    def at(i, n):
        def f(t):
            if t.d in ("north", "south", "up", "down"):
                return "steel.2"
            if t.v > 0.76:
                return "physical.1" if t.v > 0.88 else "steel.3"
            if t.v < 0.2:
                return "steel.2"
            if i < 3 and (t.c * 3 + int(t.v * 10)) % 5 == 0:
                return "rust.2"
            return "ash.2"
        return f
    pts = sickle_blade(m, at, t0=3.2, t1=1.0, xt=0.9, pts=big)
    for i, (a, b) in enumerate(zip(pts[1:-3], pts[2:-2])):
        for x in (7.48, 8.42):
            seg(m, a, b, 0.3, flat("fire.1"), x=x + 0.05, xt=0.1, over=0.15, emission=10, name=f"groove{i}_{x}")
    seg(m, (8.2, 11.0), (5.4, 12.8), 1.2, metal(SOOT, 3), xt=0.9, name="spur")
    sickle_chain(m, ("rust.2", "rust.1"), metal(RUST, 1))
    wz, wy = 1.2, -12.2
    seg(m, (wz + 0.6, wy + 0.8), (wz, wy - 1.0), 0.6, metal(RUST, 2), xt=0.6, name="clapper_rod")
    octo(m, (7.0, wy - 3.0, wz - 1.1), (9.0, wy - 0.8, wz + 1.1), rusted_iron(spots=((wy - 1.6, wz + 0.4),)), "x", name="clapper")
    m.hold = CS_HOLD
    return m, "Mire Reaper: scorched leather haft, broad soot-steel crescent with an ember groove, rusted chain, dead bell clapper"


# ============================================================================ war fan
WF_HOLD = (8.0, 0.0, 8.0)
WPZ, WPY = 8.0, 6.0


def war_fan(m, leaf, n=11, R=14.0, a0=-62.0, a1=62.0, edge="steel.1", guard=None, guard_xt=0.6, grip=None, cap=None,
            pivot=None, t=0.3, dx=0.2, rivets=None):
    """Frame of the family: n plates fanned a0..a1 round (WPZ, WPY), heavy guard sticks front and back, a pivot,
    the closed-stick grip below. leaf(i, r, phi, z, y, t) paints the plates (see hero_kit.fan, whole=True)."""
    fan(m, (WPZ, WPY), R, a0, a1, n, leaf, x0=7.0, dx=dx, t=t, name="plate", edge=edge, whole=True)
    xs_back, xs_front = 6.65, 7.0 + dx * (n - 1) + 0.35
    if guard:
        for ang, x, nm in ((a0, xs_back, "guard_back"), (a1, xs_front, "guard_front")):
            tip = (WPZ + math.sin(math.radians(ang)) * (R + 0.2), WPY + math.cos(math.radians(ang)) * (R + 0.2))
            seg(m, (WPZ, WPY), tip, 1.1, guard, x=x, xt=guard_xt, over=0.4, name=nm)
            if rivets:
                for rr in (6.0, 10.5):
                    rz, ry = WPZ + math.sin(math.radians(ang)) * rr, WPY + math.cos(math.radians(ang)) * rr
                    m.add((x - 0.45, ry - 0.3, rz - 0.3), (x + 0.45, ry + 0.3, rz + 0.3), rivets, name=f"{nm}_rivet{rr}")
    if pivot:
        pivot(m)
    m.add((6.9, -4.5, 7.0), (9.1, WPY - 0.6, 9.0), grip, name="grip")
    m.add((6.7, -5.5, 6.8), (9.3, -4.5, 9.2), cap or metal(STEEL, 2), name="grip_cap")
    return xs_back, xs_front


def rib_points(n, R, a0, a1, extra=0.4):
    step = (a1 - a0) / (n - 1)
    return [(i, a0 + step * i, (WPZ + math.sin(math.radians(a0 + step * i)) * (R + extra),
                                WPY + math.cos(math.radians(a0 + step * i)) * (R + extra))) for i in range(n)]


def fold(t):
    return t.c == (0 if t.d == "west" else t.w - 1)


def pin_pivot(mat, cap):
    def f(m):
        m.add((6.3, WPY - 0.7, WPZ - 0.7), (9.7, WPY + 0.7, WPZ + 0.7), mat, name="pivot")
        m.add((6.1, WPY - 0.4, WPZ - 0.4), (9.9, WPY + 0.4, WPZ + 0.4), cap, name="pivot_cap")
    return f


@reg("war_fan_fields", "war_fan", "c")
def war_fan_fields():
    """Threshing fan: nine plain iron plates riveted onto ash slats (the wood shows as a broad lower band), a
    twine lacing threaded through the slats near the pivot, plain ash guard sticks pegged with iron, twine grip."""
    m = HModel("war_fan_fields")
    R, rin = 13.5, 4.0

    def leaf(i, r, p, z, y, t):
        f = fold(t)
        if r < rin + 2.4:
            return "wood.3" if f else ("wood.2" if i % 2 else "wood.1")
        if abs(r - (rin + 1.2)) < 0.35:
            return "parch.2"                                  # twine lacing
        if abs(r - (rin + 2.7)) < 0.3:
            return "steel.1"                                  # rivet line where iron meets wood
        if r > R - 0.6:
            return "steel.3"
        return "steel.3" if f else ("steel.2" if i % 2 else "physical.1")
    war_fan(m, leaf, n=9, R=R, a0=-58, a1=58, edge="wood.2", guard=grain(ASHWOOD, 1, seed=3), guard_xt=0.7,
            grip=wrap(TWINE, 2, pitch=1.0, lean=0.6), cap=metal(IRON, 2), pivot=pin_pivot(grain(ASHWOOD, 2), flat("steel.2")),
            rivets=flat("steel.2"))
    m.hold = WF_HOLD
    return m, "Band war fan (fields): ash slats under oiled paper with reed strokes, twine lacing, ash guard sticks"


@reg("war_fan_dunes", "war_fan", "c")
def war_fan_dunes():
    """Sun fan: eleven thin plates alternating gold and bronze, a sun disc with twelve rays chased across them,
    a bright gold rim, bronze guard sticks with sea-glass studs, and a sand-wrapped grip."""
    m = HModel("war_fan_dunes")
    R, rin = 14.0, 4.2

    def leaf(i, r, p, z, y, t):
        f = fold(t)
        if r > R - 0.9:
            return "gold.5" if f else "gold.4"
        if r < rin + 0.5:
            return "bronze.3" if f else "bronze.2"
        sz, sy = WPZ, WPY + 9.0
        d = math.hypot(z - sz, y - sy)
        a = math.degrees(math.atan2(z - sz, y - sy)) % 30
        if d < 1.6:
            return "gold.5"
        if d < 2.2:
            return "gold.2"
        if 2.6 < d < 4.6 and (a < 5 or a > 25):
            return "gold.4"
        if f:
            return "gold.4"
        return "gold.3" if i % 2 else "bronze.2"
    xs = war_fan(m, leaf, guard=metal(BRONZE, 2), grip=wrap(SAND, 1, pitch=0.9, lean=0.5), cap=metal(GOLD, 3),
                 pivot=pin_pivot(metal(GOLD, 3), gem(SEAGLASS, "frost.2")))
    for x, ang in ((xs[0], -62), (xs[1], 62)):
        rz, ry = WPZ + math.sin(math.radians(ang)) * 9.0, WPY + math.cos(math.radians(ang)) * 9.0
        m.add((x - 0.5, ry - 0.45, rz - 0.45), (x + 0.5, ry + 0.45, rz + 0.45), gem(SEAGLASS, "frost.2"), name=f"stud{ang}")
    m.hold = WF_HOLD
    return m, "Band war fan (dunes): gold and bronze plates with a chased sun disc, bronze guards with sea-glass studs"


@reg("war_fan_tundra", "war_fan", "c")
def war_fan_tundra():
    """Snow-owl fan: pale steel plates, the lower third enamelled deep blue, white owl feathers standing past
    the rim at every rib tip (the silhouette mark), frost-steel guard sticks, blue grip."""
    m = HModel("war_fan_tundra")
    R, rin = 13.0, 4.2

    def leaf(i, r, p, z, y, t):
        f = fold(t)
        if r < rin + 0.5:
            return "steel.3" if f else "steel.2"
        if r < rin + 4.0:
            return "rare.2" if f else ("rare.1" if i % 2 else "mp.0")
        if r > R - 0.5:
            return "frost.2"
        return "physical.1" if f else ("steel.3" if i % 2 else "frost.2")
    war_fan(m, leaf, guard=metal(FROSTSTEEL, 2), grip=wrap(BLUE, 2, pitch=1.0, lean=0.5), cap=metal(FROSTSTEEL, 3),
            pivot=pin_pivot(metal(FROSTSTEEL, 3), gem(ICE, "holy.2")))
    for i, ang, (tz, ty) in rib_points(11, 13.0, -62, 62, extra=0.0):
        e = (WPZ + math.sin(math.radians(ang)) * 15.6, WPY + math.cos(math.radians(ang)) * 15.6)
        seg(m, (tz, ty), e, 0.9, lambda t: "parch.5" if t.c == 0 else ("parch.4" if t.r > t.h - 3 else "parch.5"),
            x=7.0 + 0.2 * i, xt=0.25, over=0.0, name=f"feather{i}")
        m.add((6.95 + 0.2 * i, e[1] - 0.25, e[0] - 0.25), (7.05 + 0.2 * i + 0.25, e[1] + 0.25, e[0] + 0.25), flat("ink.4"),
              name=f"feather_tip{i}")
    m.hold = WF_HOLD
    return m, "Band war fan (tundra): pale steel plates with a blue enamel band, white owl feathers past the rim"


@reg("war_fan_mire", "war_fan", "c")
def war_fan_mire():
    """Cinder fan: ash-grey plates scorched darker toward the rim, the rim itself eaten into notches with embers
    glowing along what is left of it, soot-iron guard sticks and a black cloth grip."""
    m = HModel("war_fan_mire")
    R, rin = 14.0, 4.2
    notches = (-40, -8, 30, 52)

    def leaf(i, r, p, z, y, t):
        f = fold(t)
        for nc in notches:
            if abs(p - nc) < 4.5 and r > R - 1.6 + abs(p - nc) * 0.2:
                return None                                    # burnt-through notch
        if r > R - 1.0:
            return "ash.0"
        if r < rin + 0.5:
            return "ash.3" if f else "ash.2"
        if r > R - 3.0:
            return "ash.1" if f else "ink.3"
        return "ash.3" if f else ("ash.2" if i % 2 else "ash.1")
    war_fan(m, leaf, guard=metal(SOOT, 3), grip=wrap(["ink.2", "ash.1", "cloth.0", "ash.2"], 1, pitch=1.0, lean=0.9),
            cap=metal(SOOT, 3), pivot=pin_pivot(metal(SOOT, 3), flat("fire.1")), rivets=flat("ash.4"))
    # glowing ember line along the surviving rim (arc segments in front of and behind the plate stack)
    k = 0
    for a, b in ((-62, -45), (-35, -13), (-3, 25), (35, 47), (57, 62)):
        steps = max(1, int((b - a) / 6))
        for j in range(steps):
            p0, p1 = a + (b - a) * j / steps, a + (b - a) * (j + 1) / steps
            pa = (WPZ + math.sin(math.radians(p0)) * (R - 0.5), WPY + math.cos(math.radians(p0)) * (R - 0.5))
            pb = (WPZ + math.sin(math.radians(p1)) * (R - 0.5), WPY + math.cos(math.radians(p1)) * (R - 0.5))
            for x in (6.75, 9.4):
                seg(m, pa, pb, 0.45, flat("fire.1"), x=x, xt=0.1, over=0.1, emission=8, name=f"ember{k}_{x}")
            k += 1
    m.hold = WF_HOLD
    return m, "Band war fan (mire): scorched ash plates, notched burnt rim with a glowing ember edge, soot guards"


@reg("war_fan_deep", "war_fan", "c")
def war_fan_deep():
    """Abyss fan: black lacquered plates with a violet rim, violet cracks running out from the pivot across the
    plates like veins, void-steel guard sticks, and a void eye glowing in the pivot."""
    m = HModel("war_fan_deep")
    R, rin = 14.0, 4.2

    def leaf(i, r, p, z, y, t):
        f = fold(t)
        if r > R - 0.8:
            return "vio.3" if f else "vio.2"
        if r < rin + 0.5:
            return "ink.4"
        return "ink.3" if f else ("ink.2" if i % 2 else "ink.1")
    war_fan(m, leaf, guard=metal(VSTEEL, 3), grip=wrap(VLEATHER, 1, pitch=1.0, lean=0.7), cap=metal(VSTEEL, 3),
            pivot=pin_pivot(metal(VSTEEL, 2), flat("vio.4")))
    for b in m.boxes:
        if b.name == "pivot_cap":
            b.emission = 11
    # two forked cracks running out from the pivot ring toward the rim, drawn as continuous lines on both faces
    for k, pts in enumerate(([(-30, 5.0), (-26, 7.5), (-33, 10.0), (-29, 12.6)],
                             [(14, 5.0), (19, 7.8), (12, 10.4), (17, 12.8)],
                             [(19, 7.8), (30, 9.6), (34, 11.6)])):
        xy = [(WPZ + math.sin(math.radians(a)) * r, WPY + math.cos(math.radians(a)) * r) for a, r in pts]
        for j, (a, b) in enumerate(zip(xy, xy[1:])):
            for x in (6.75, 9.4):
                seg(m, a, b, 0.4, flat("vio.4"), x=x, xt=0.1, over=0.15, emission=9, name=f"vein{k}_{j}_{x}")
    m.hold = WF_HOLD
    return m, "Band war fan (deep): black lacquer plates veined with violet cracks, violet rim, glowing void eye at the pivot"


@reg("war_fan_belfry", "war_fan", "c")
def war_fan_belfry():
    """Belfry fan: pale steel plates over a black lacquered lower band, an engraved gold rim, ruby rivets on the
    gold guard sticks, and a small gold bell hanging from the tip of each guard (two bells: the silhouette mark)."""
    m = HModel("war_fan_belfry")
    R, rin = 14.0, 4.2

    def leaf(i, r, p, z, y, t):
        f = fold(t)
        if r > R - 1.0:
            return "gold.5" if f else ("gold.4" if r > R - 0.5 else "gold.2")
        if r < rin + 3.6:
            return "ink.4" if f else ("ink.3" if i % 2 else "ink.2")
        if abs(r - (rin + 3.9)) < 0.3:
            return "gold.3"
        return "physical.1" if f else ("steel.3" if i % 2 else "physical.1")
    xs = war_fan(m, leaf, guard=engraved(GOLD, 2), grip=wrap(DARKLEATHER, 2, pitch=1.0, lean=0.5), cap=metal(GOLD, 3),
                 pivot=pin_pivot(metal(GOLD, 3), gem(RUBY, "hp.3")), rivets=gem(RUBY, "hp.3"))
    for x, ang in ((xs[0], -62), (xs[1], 62)):
        tz, ty = WPZ + math.sin(math.radians(ang)) * 14.4, WPY + math.cos(math.radians(ang)) * 14.4
        m.add((x - 0.15, ty - 2.4, tz - 0.15), (x + 0.15, ty, tz + 0.15), flat("gold.2"), name=f"bell_link{ang}")
        bell(m, x, ty - 5.0, tz, 2.2, 2.6, metal(GOLD, 3), lip=metal(GOLD, 2), name=f"bell{ang}", depth=1.6)
        m.add((x - 0.25, ty - 5.6, tz - 0.25), (x + 0.25, ty - 5.0, tz + 0.25), gem(RUBY, "hp.3"), name=f"clapper{ang}")
    m.hold = WF_HOLD
    return m, "Band war fan (belfry): pale steel over black lacquer, engraved gold rim, ruby rivets, a bell at each guard tip"


@reg("war_fan_resonant", "war_fan", "c")
def war_fan_resonant():
    """Resonant fan: cyan crystal plates with lit facet folds, a gold rim and a gold resonance arc across the
    leaf, gold guard sticks, and a crystal floating a little beyond every other rib tip."""
    m = HModel("war_fan_resonant")
    R, rin = 13.6, 4.2

    def leaf(i, r, p, z, y, t):
        f = fold(t)
        if r > R - 0.8:
            return "gold.5" if f else "gold.4"
        if r < rin + 0.5:
            return "gold.3"
        if abs(r - 9.2) < 0.3:
            return "gold.4"
        if f:
            return "cyan.5"
        return "cyan.4" if i % 2 else "cyan.3"
    war_fan(m, leaf, guard=metal(GOLD, 3), grip=wrap(CREAM, 1, pitch=1.0, lean=0.5), cap=metal(GOLD, 3),
            pivot=pin_pivot(metal(GOLD, 3), crystal))
    for i, ang, (tz, ty) in rib_points(11, R, -62, 62, extra=1.4):
        if i % 2 == 0:
            diamond(m, ty, tz, 0.7, 0.7, crystal, x=7.0 + 0.2 * i, name=f"float{i}", emission=12)
    m.hold = WF_HOLD
    return m, "Band war fan (resonant): faceted crystal plates, gold rim and resonance arc, crystals floating past the rim"


@reg("pilgrims_breeze", "war_fan", "c", icon="item/weapon_c/icon/pilgrims_breeze")
def pilgrims_breeze():
    """Pilgrim's Breeze / 첫 춤 (legendary): the first dancer's fan, picked up at the edge of the fields. Thirteen
    pale ash slats under cream silk painted with a meadow that runs across the folds - a band of green grass
    blades rising from the inner rim, wildflowers on tall stalks above it - and the meadow does not stop at the
    rim: five slats run on past the silk as grass stems and seed heads (a ragged, living top edge), and three
    seed tufts drift away on the breeze above the leaf. Carved ash guards, bronze pivot, two green ribbons."""
    m = HModel("pilgrims_breeze")
    R, rin = 14.4, 4.2
    blades = [(-61 + 7.6 * k, 2.6 + 2.2 * abs(math.sin(k * 1.9)) + (1.2 if k % 3 == 0 else 0.0)) for k in range(17)]
    flowers = ((-46, 11.4, "mythic.2"), (-27, 12.6, "lightning.1"), (-8, 11.0, "rare.2"), (12, 12.8, "mythic.3"),
               (31, 11.2, "lightning.1"), (49, 12.4, "rare.2"))

    def grass(p, r):
        for pa, hgt in blades:
            off = abs(p - pa) * math.radians(1) * r                # arc distance from the blade's centre line
            top = rin + 0.6 + hgt
            if r < top and off < 1.1 * (1 - (r - rin) / (top - rin + 0.01)) + 0.2:
                return True
        return False

    def leaf(i, r, p, z, y, t):
        f = fold(t)
        if r < rin + 0.4:
            return "wood.3" if f else "parch.2"
        if r > R - 0.6:
            return "parch.2"
        for (pa, ra, c) in flowers:
            arc = (p - pa) * math.radians(1) * r
            if math.hypot(arc, r - ra) < 0.8:
                return c if math.hypot(arc, r - ra) > 0.3 else "lightning.2"
            if abs(arc) < 0.25 and rin + 3.0 < r < ra - 0.6:
                return "uncommon.1"
        if grass(p, r):
            return "uncommon.2" if f else ("uncommon.1" if i % 2 else "xp.1")
        return "parch.5" if f else ("parch.4" if i % 2 else "holy.2")
    war_fan(m, leaf, n=13, a0=-64, a1=64, R=R, dx=0.17, edge="parch.3", guard=grain(ASHWOOD, 2, seed=1), guard_xt=0.7,
            grip=wrap(ASHWOOD, 2, pitch=1.0, lean=0.6), cap=metal(BRONZE, 2), pivot=pin_pivot(metal(BRONZE, 3), flat("uncommon.2")))
    # grass stems running on past the rim on five slats, each ending in a seed head (wheat ear / reed plume)
    for i, ang, (tz, ty) in rib_points(13, R, -64, 64, extra=-0.2):
        if i not in (2, 4, 7, 9, 11):
            continue
        x = 7.0 + 0.17 * i
        ln = (3.4, 2.2, 4.2, 2.8, 3.6)[(2, 4, 7, 9, 11).index(i)]
        a = math.radians(ang + (4 if i % 2 else -4))            # stems lean a little, like grass in wind
        top = (tz + math.sin(a) * ln, ty + math.cos(a) * ln)
        seg(m, (tz, ty), top, 0.35, flat("uncommon.1"), x=x, xt=0.3, over=0.1, name=f"stem{i}")
        hz, hy = top[0] + math.sin(a) * 0.9, top[1] + math.cos(a) * 0.9
        seg(m, top, (hz, hy), 0.8, lambda t: "gold.4" if t.r % 2 else "parch.4", x=x, xt=0.6, over=0.25, name=f"seed{i}")
    # three seed tufts drifting off the leaf, smaller as they go (the breeze)
    for k, (ang, rr, s) in enumerate(((-18, R + 4.0, 0.75), (-30, R + 6.0, 0.6), (-40, R + 7.6, 0.45))):
        cz, cy = WPZ + math.sin(math.radians(ang)) * rr, WPY + math.cos(math.radians(ang)) * rr
        diamond(m, cy, cz, s, s, flat("holy.2"), x=8.0, name=f"tuft{k}")
        m.add((8.0 - s * 0.9, cy - 0.12, cz - 0.12), (8.0 + s * 0.9, cy + 0.12, cz + 0.12), flat("parch.5"), name=f"tuft{k}_x")
        seg(m, (cz, cy - s * 0.6), (cz + 0.25, cy - s * 0.6 - 0.9), 0.2, flat("parch.3"), xt=0.2, over=0.0, name=f"tuft{k}_seed")
    for k, (pts, x) in enumerate((([(8.6, 5.6), (10.0, 2.6), (9.6, -1.0), (10.8, -4.4), (10.2, -7.4)], 9.95),
                                  ([(7.4, 5.6), (6.4, 3.0), (6.8, 0.0), (5.8, -2.2)], 6.05))):
        cp = catmull(pts, step=1.0)
        for i, (a, b) in enumerate(zip(cp, cp[1:])):
            seg(m, a, b, 0.9 - 0.04 * i, flat("uncommon.2" if (i + k) % 2 else "uncommon.1"), x=x, xt=0.15, over=0.2, name=f"ribbon{k}_{i}")
    m.hold = WF_HOLD
    return m, "Pilgrim's Breeze: meadow-painted silk whose grass runs on past the rim as seed heads, seed tufts drifting off"


# icon redrawn to the r8 3D: the meadow band, flowers at the grass line, two seed-head stems and a seed tuft
# leaving the rim at the top right (from the reviewed batch C icon: same fan outline, hub and ribbon)
ICONS["pilgrims_breeze"] = ([
    "..oooo.....h....",
    ".oRRRRoo..t...w.",
    ".oaaabRRoo...h..",
    ".oaabbbaRRo.t...",
    ".oaabaaaabRo....",
    ".ofabbaaabbro...",
    ".ogabaaybbaaro..",
    ".oGgagabbaubro..",
    ".oGGGgabaaabbro.",
    ".osSsGgbbbfbaro.",
    ".osSsSGGgbaaaaro",
    ".ossSSSGgaaaabro",
    ".osSSssGgbbbbbro",
    "ogvSSSSGGgbbbbro",
    "ogGoooooooooooo.",
    ".oGGGo..........",
], {"R": "wood.3", "r": "wood.1", "a": "parch.5", "b": "parch.3", "G": "uncommon.1", "g": "uncommon.2", "f": "mythic.2",
    "y": "lightning.1", "u": "rare.2", "s": "wood.3", "S": "wood.1", "h": "gold.4", "w": "holy.2", "t": "uncommon.1",
    "v": "gold.4"})


@reg("last_dance", "war_fan", "c", icon="item/weapon_c/icon/last_dance")
def last_dance():
    """Last Dance (legendary): thirteen black lacquer plates, an engraved gold rim and an inner gold line, a gold
    bell tower silhouette rising across the open leaf, ruby rivets on gold guard sticks, a ruby at the pivot and
    a short ruby tassel at the grip."""
    m = HModel("last_dance")
    R, rin = 14.4, 4.2

    def tower(z, y):
        dz = abs(z - WPZ)
        h = y - WPY
        if 4.6 < h < 9.6 and dz < 1.6:
            return not (6.4 < h < 8.2 and dz < 0.6)          # tower body with an open belfry window
        if 9.6 <= h < 12.4 and dz < 1.6 - (h - 9.6) * 0.55:
            return True                                          # spire
        if 3.8 < h <= 4.6 and dz < 2.6:
            return True                                          # base step
        return False

    def leaf(i, r, p, z, y, t):
        f = fold(t)
        if r > R - 1.0:
            return "gold.5" if f else ("gold.4" if r > R - 0.5 else "gold.2")
        if r < rin + 0.5:
            return "gold.3"
        if abs(r - (R - 2.0)) < 0.25:
            return "gold.3"
        if tower(z, y):
            return "gold.4" if z < WPZ else "gold.3"
        return "ink.4" if f else ("ink.3" if i % 2 else "ink.2")
    xs = war_fan(m, leaf, n=13, a0=-64, a1=64, R=R, dx=0.17, edge="ink.4", guard=engraved(GOLD, 2), grip=wrap(LACQUER, 2, pitch=1.0, lean=0.5),
                 cap=metal(GOLD, 3), pivot=pin_pivot(metal(GOLD, 3), gem(RUBY, "hp.3")), rivets=gem(RUBY, "hp.3"))
    m.add((7.75, -7.2, 7.75), (8.25, -5.5, 8.25), flat("hp.1"), name="tassel_cord")
    m.add((7.4, -9.6, 7.4), (8.6, -7.2, 8.6), wrap(RUBY, 2, pitch=0.5, lean=0.0), name="tassel")
    m.hold = WF_HOLD
    return m, "Last Dance: black lacquer plates, engraved gold rim, gold bell tower across the leaf, ruby rivets and tassel"


# ============================================================================ twin fans
# Hero frame (hero_designs.twin_fans_resonant): two small fans opened away from each other from one shared
# pivot (the butterfly silhouette), 7 plates each, the two closed-stick grips bound by a cord with a tassel.
TF_HOLD = (8.0, -1.5, 8.0)
TPZ, TPY = 8.0, 5.0
TF_SIDES = ((-100.0, -12.0, 6.6, -0.18), (12.0, 100.0, 9.4, 0.18))


def twin(m, leaf_for, R=11.0, n=7, edge="wood.1", stick=None, tip=None, pivot=None, pivot_cap=None, grip=None,
         cord=None, tassel=None, t=0.28):
    """leaf_for(k) -> leaf painter of fan k (0 = left/back, 1 = right/front). tip(m, k, i, z, y, x) adds a rib-tip
    ornament. tassel(m) hangs the tassel (default: the hero's cord tassel in the cord material)."""
    for k, (a0, a1, x0, dx) in enumerate(TF_SIDES):
        fan(m, (TPZ, TPY), R, a0, a1, n, leaf_for(k), x0=x0, dx=dx, t=t, name=f"fan{k}", edge=edge, whole=True)
        step = (a1 - a0) / (n - 1)
        if tip:
            for i in range(n):
                ph = math.radians(a0 + step * i)
                tip(m, k, i, TPZ + math.sin(ph) * (R + 0.35), TPY + math.cos(ph) * (R + 0.35), x0 + dx * i)
        for ang, nm in ((a0, "outer"), (a1, "inner")):
            e = (TPZ + math.sin(math.radians(ang)) * R, TPY + math.cos(math.radians(ang)) * R)
            xs = x0 - dx * 1.5 if nm == "outer" else x0 + dx * (n + 0.5)
            seg(m, (TPZ, TPY), e, 0.8, stick, x=xs, xt=0.45, over=0.3, name=f"stick{k}_{nm}")
    m.add((5.6, TPY - 0.7, TPZ - 0.7), (10.4, TPY + 0.7, TPZ + 0.7), pivot, name="pivot")
    if pivot_cap:
        pivot_cap(m)
    m.add((6.3, -4.0, 7.1), (7.7, TPY - 0.7, 8.9), grip, name="grip_a")
    m.add((8.3, -4.0, 7.1), (9.7, TPY - 0.7, 8.9), grip, name="grip_b")
    m.add((6.1, -0.5, 6.9), (9.9, 1.5, 9.1), cord, name="cord")
    if tassel:
        tassel(m)
    m.hold = TF_HOLD


def cord_tassel(cord_flat, bead, tail):
    def f(m):
        seg(m, (8.6, -0.2), (9.6, -3.4), 0.5, flat(cord_flat), x=10.0, xt=0.4, name="tassel_cord")
        diamond(m, -3.9, 9.7, 0.7, 0.9, bead, x=10.0, name="tassel_bead")
        seg(m, (9.7, -4.5), (9.9, -6.6), 0.7, tail, x=10.0, xt=0.5, name="tassel")
    return f


def caps(mat, emission=0):
    def f(m):
        diamond(m, TPY, TPZ, 0.9, 5.2, mat, emission=emission, name="pivot_gem")
    return f


def tfold(t):
    return t.c == (0 if t.d == "west" else t.w - 1)


def local(p, r, pc, rc):
    """(tangential, radial) offset in units of a leaf point from the painted centre (pc deg, rc)."""
    return (p - pc) * math.radians(1) * r, r - rc


# Icon: the hero butterfly, the right fan's silk on its own keys (d/D), tips W, pivot P, cord K, tassel T.
TF_ROWS = [
    "..o.o......o.o..",
    ".oWoWo....oWoWo.",
    "oGGGGGoo.oGGGGGo",
    "oGCcCcGGoGGdDdDo",
    "oGcCcCcGoGdDdDGo",
    ".oGcCcCcGdDdDGo.",
    "oWGCcCcCGDdDdGWo",
    ".oGGcCcbgbdDdGo.",
    "..ooGGcbgbdGGoo.",
    "....ooGgPgGoo...",
    "......ohghoo....",
    "......ohKho.....",
    "......ohghoTo...",
    ".......ohoo.o...",
    "........o.oTo...",
    "...........o....",
]


def tf_icon(ident, keys, edits=None):
    g = [list(r) for r in TF_ROWS]
    for (x, y), ch in (edits or {}).items():
        g[y][x] = ch
    rows = ["".join(r) for r in g]
    full = {"o": "ink.1", **keys}
    used = set("".join(rows)) - {"."}
    missing = used - set(full)
    assert not missing, f"{ident}: icon keys {missing}"
    ICONS[ident] = (rows, {k: v for k, v in full.items() if k in used and k != "o"})


@reg("twin_fans_fields", "twin_fans", "c")
def twin_fans_fields():
    """Festival twin fans: a pair of ash-stick fans, the younger sister's of undyed cotton painted with
    wildflower sprigs, the elder's dyed rose with a cream border; twine binding and a plain twine tassel."""
    m = HModel("twin_fans_fields")
    R, rin = 11.0, 3.2
    sprigs = ((-70, 8.0, "mythic.2"), (-40, 9.2, "lightning.1"), (-24, 7.0, "rare.2"))

    def leaf_for(k):
        def leaf(i, r, p, z, y, t):
            f = tfold(t)
            if r < rin + 0.4:
                return "wood.3" if f else "wood.2"
            if k == 1:                                        # rose fan
                if r > R - 0.9:
                    return "parch.4"
                return "cloth.3" if f else ("cloth.2" if i % 2 else "cloth.3")
            if r > R - 0.6:
                return "parch.3"
            for (pc, rc, col) in sprigs:
                a, b = local(p, r, pc, rc)
                if a * a + b * b < 0.35:
                    return col
                if abs(a) < 0.22 and -2.6 < b < -0.5:
                    return "uncommon.1"
            return "parch.5" if f else ("parch.4" if i % 2 else "parch.5")
        return leaf
    twin(m, leaf_for, R=R, edge="wood.1", stick=grain(ASHWOOD, 2, seed=2), pivot=grain(ASHWOOD, 2),
         pivot_cap=lambda m: m.add((5.4, TPY - 0.35, TPZ - 0.35), (10.6, TPY + 0.35, TPZ + 0.35), flat("steel.2"), name="pin"),
         grip=grain(ASHWOOD, 1, seed=5), cord=wrap(TWINE, 2, pitch=0.5, lean=0.0),
         tassel=cord_tassel("parch.2", flat("wood.2"), wrap(TWINE, 2, pitch=0.6, lean=0.0)))
    tf_icon("twin_fans_fields", {"c": "parch.4", "C": "parch.5", "d": "cloth.2", "D": "cloth.3", "W": "parch.4",
                                 "G": "wood.2", "g": "wood.3", "h": "wood.1", "b": "wood.3", "P": "steel.2",
                                 "K": "parch.2", "T": "parch.3", "f": "mythic.2", "y": "lightning.1", "u": "uncommon.1"},
            {(3, 4): "f", (4, 5): "u", (5, 3): "y", (6, 4): "u", (1, 6): "G", (14, 6): "G"})
    return m, "Band twin fans (fields): wildflower cotton fan and rose-dyed fan on ash sticks, twine binding"


@reg("twin_fans_rustwood", "twin_fans", "c")
def twin_fans_rustwood():
    """Scrapyard twin fans: rust-brown oiled silk on iron sticks, every rib tip filed into a steel saw tooth,
    a cog for the shared pivot, leather-wrapped grips bound with wire."""
    m = HModel("twin_fans_rustwood")
    R, rin = 11.0, 3.2

    def leaf_for(k):
        def leaf(i, r, p, z, y, t):
            f = tfold(t)
            if r > R - 0.7:
                return "steel.2" if f else "steel.1"
            if r < rin + 0.5:
                return "rust.1"
            if abs(r - 7.0) < 0.25:
                return "rust.0"                               # stitched seam
            return "rust.3" if f else ("rust.2" if (i + k) % 2 else "rust.1")
        return leaf

    def tooth(m, k, i, z, y, x):
        diamond(m, y, z, 0.75, 0.4, metal(STEEL, 3, rim=False), x=x, name=f"tooth{k}_{i}")
    twin(m, leaf_for, R=R, edge="ink.3", stick=metal(IRON, 2), tip=tooth, pivot=metal(RUST, 2),
         pivot_cap=lambda m: gear(m, TPY, TPZ, 1.5, metal(STEEL, 2), plane="yz", xt=5.4, name="pivot_gear"),
         grip=wrap(LEATHER, 1, pitch=1.0, lean=0.6), cord=wrap(IRON, 3, pitch=0.5, lean=0.0),
         tassel=cord_tassel("steel.1", metal(RUST, 2, rim=False), flat("leather.2")))
    tf_icon("twin_fans_rustwood", {"c": "rust.1", "C": "rust.2", "d": "rust.2", "D": "rust.3", "W": "steel.3",
                                   "G": "steel.1", "g": "steel.2", "h": "leather.1", "b": "rust.0", "P": "steel.3",
                                   "K": "steel.2", "T": "leather.2"})
    return m, "Band twin fans (rustwood): rust silk on iron sticks, saw-tooth rib tips, cog pivot, wire-bound grips"


@reg("twin_fans_dunes", "twin_fans", "c")
def twin_fans_dunes():
    """Mirage twin fans: sand-gold silk crossed by a spectral band (three thin arcs, sky / gold / rose) like
    the heat shimmer over the dunes, bronze sticks, a glass bead on every rib tip, a sand cord and gold bead."""
    m = HModel("twin_fans_dunes")
    R, rin = 11.0, 3.2

    def leaf_for(k):
        def leaf(i, r, p, z, y, t):
            f = tfold(t)
            if r > R - 0.7:
                return "gold.4" if f else "gold.3"
            if r < rin + 0.5:
                return "bronze.2"
            for rc, col in ((6.6, "frost.1"), (7.2, "gold.5"), (7.8, "cloth.3")):
                if abs(r - rc) < 0.28:
                    return col
            return "parch.4" if f else ("parch.3" if i % 2 else "gold.3")
        return leaf

    def bead(m, k, i, z, y, x):
        diamond(m, y, z, 0.6, 0.6, gem(SEAGLASS, "frost.2"), x=x, name=f"bead{k}_{i}")
    twin(m, leaf_for, edge="bronze.1", stick=metal(BRONZE, 2), tip=bead, pivot=metal(GOLD, 3),
         pivot_cap=caps(gem(SEAGLASS, "frost.2")), grip=wrap(SAND, 1, pitch=0.9, lean=0.5),
         cord=wrap(SAND, 2, pitch=0.5, lean=0.0),
         tassel=cord_tassel("parch.2", metal(GOLD, 3, rim=False), flat("parch.3")))
    tf_icon("twin_fans_dunes", {"c": "parch.3", "C": "gold.3", "d": "parch.3", "D": "gold.3", "W": "cyan.4",
                                "G": "gold.3", "g": "gold.4", "h": "bronze.2", "b": "frost.1", "P": "cyan.4",
                                "K": "parch.2", "T": "gold.4", "s": "frost.1", "r": "cloth.3"},
            {(3, 5): "s", (4, 6): "r", (12, 5): "s", (11, 6): "r"})
    return m, "Band twin fans (dunes): sand-gold silk with a spectral shimmer band, glass beads on the rib tips"


def flake(a, b, s=1.0):
    """Six-armed snowflake cut-out centred on the painted point: three bars at 0 / 60 / 120 degrees."""
    if a * a + b * b > (1.15 * s) ** 2:
        return False
    for ang in (0.0, 60.0, 120.0):
        c, d = math.cos(math.radians(ang)), math.sin(math.radians(ang))
        if abs(-a * d + b * c) < 0.26 * s:
            return True
    return False


@reg("twin_fans_tundra", "twin_fans", "c")
def twin_fans_tundra():
    """Frost twin fans: white silk shading to pale blue at the rim, three blue snowflakes embroidered on each
    leaf, frost-steel sticks, an ice shard on every other rib tip, a blue cord with a frost-steel bead."""
    m = HModel("twin_fans_tundra")
    R, rin = 11.0, 3.2
    flakes = {0: ((-78, 8.2), (-50, 6.0), (-30, 8.6)), 1: ((30, 8.6), (50, 6.0), (78, 8.2))}

    def leaf_for(k):
        def leaf(i, r, p, z, y, t):
            f = tfold(t)
            if r > R - 0.7:
                return "frost.2" if f else "frost.1"
            if r < rin + 0.5:
                return "steel.3"
            for pc, rc in flakes[k]:
                if flake(*local(p, r, pc, rc), s=1.25):
                    return "mp.1"                             # embroidered (a cut-out showed the grass through it - r1)
            if r > R - 2.4:
                return "frost.2" if f else "mp.2"
            return "holy.2" if f else ("parch.5" if i % 2 else "holy.2")
        return leaf

    def shard(m, k, i, z, y, x):
        if i % 2 == 0:
            diamond(m, y + 0.3, z, 0.55, 1.1, ice, x=x, name=f"shard{k}_{i}")
    twin(m, leaf_for, edge="steel.2", stick=metal(FROSTSTEEL, 2), tip=shard, pivot=metal(FROSTSTEEL, 3),
         pivot_cap=caps(ice), grip=wrap(BLUE, 2, pitch=1.0, lean=0.5), cord=wrap(BLUE, 2, pitch=0.5, lean=0.0),
         tassel=cord_tassel("mp.1", metal(FROSTSTEEL, 3, rim=False), flat("frost.1")))
    tf_icon("twin_fans_tundra", {"c": "parch.5", "C": "holy.2", "d": "parch.5", "D": "holy.2", "W": "frost.2",
                                 "G": "frost.1", "g": "steel.3", "h": "steel.2", "b": "mp.2", "P": "frost.2",
                                 "K": "mp.1", "T": "frost.1", "_": "mp.1"},
            {(4, 4): "_", (11, 4): "_", (3, 6): "_", (12, 6): "_"})
    return m, "Band twin fans (tundra): white silk with embroidered blue snowflakes, frost-steel sticks, ice-shard rib tips"


@reg("twin_fans_mire", "twin_fans", "c")
def twin_fans_mire():
    """Cinder twin fans: ash-grey silk eaten by fire from the rim inward (ragged notches), a thin ember line
    glowing along the burnt edge, soot-iron sticks, black cloth grips, a charred tassel."""
    m = HModel("twin_fans_mire")
    R, rin = 11.0, 3.2
    notches = {0: (-88, -60, -34), 1: (26, 52, 80)}

    def eaten(k, p, r):
        for nc in notches[k]:
            if abs(p - nc) < 6 and r > R - 2.4 + abs(p - nc) * 0.3:
                return True
        return False

    def leaf_for(k):
        def leaf(i, r, p, z, y, t):
            f = tfold(t)
            if eaten(k, p, r):
                return None
            if r < rin + 0.5:
                return "ash.3"
            if r > R - 0.8:
                return "ink.2"
            if r > R - 2.0:
                return "ash.1"
            return "ash.3" if f else ("ash.2" if i % 2 else "ash.1")
        return leaf
    twin(m, leaf_for, edge="ink.2", stick=metal(SOOT, 3), pivot=metal(SOOT, 3), pivot_cap=caps(flat("fire.1"), 8),
         grip=wrap(["ink.2", "ash.1", "cloth.0", "ash.2"], 1, pitch=1.0, lean=0.9), cord=wrap(SOOT, 2, pitch=0.5, lean=0.0),
         tassel=cord_tassel("ash.1", flat("ash.2"), flat("ink.3")))
    # ember line on the surviving rim, both fans, both faces
    for k, (a0, a1, x0, dx) in enumerate(TF_SIDES):
        arcs, a = [], a0
        for nc in sorted(notches[k]) + [a1 + 6]:
            if nc - 6 > a:
                arcs.append((a, nc - 6))
            a = nc + 6
        for j, (p0, p1) in enumerate(arcs):
            steps = max(1, int((p1 - p0) / 8))
            for q in range(steps):
                u0, u1 = p0 + (p1 - p0) * q / steps, p0 + (p1 - p0) * (q + 1) / steps
                pa = (TPZ + math.sin(math.radians(u0)) * (R - 0.45), TPY + math.cos(math.radians(u0)) * (R - 0.45))
                pb = (TPZ + math.sin(math.radians(u1)) * (R - 0.45), TPY + math.cos(math.radians(u1)) * (R - 0.45))
                for x in (min(x0, x0 + dx * 6) - 0.15, max(x0, x0 + dx * 6) + 0.45):
                    seg(m, pa, pb, 0.4, flat("fire.1"), x=x, xt=0.1, over=0.1, emission=8, name=f"ember{k}_{j}_{q}_{x:.2f}")
    tf_icon("twin_fans_mire", {"c": "ash.1", "C": "ash.2", "d": "ash.1", "D": "ash.2", "W": "fire.1",
                               "G": "fire.1", "g": "ash.3", "h": "ash.1", "b": "ash.3", "P": "fire.1",
                               "K": "ash.2", "T": "ink.3"},
            {(2, 1): ".", (2, 0): ".", (13, 0): ".", (13, 1): ".", (12, 1): "o", (3, 1): "o"})
    return m, "Band twin fans (mire): fire-eaten ash silk with a glowing ember edge, soot-iron sticks"


@reg("twin_fans_deep", "twin_fans", "c")
def twin_fans_deep():
    """Abyss twin fans: deep violet silk patterned with overlapping fish scales, a black rim, void-steel sticks,
    small violet hooks curling from the outer sticks, a glowing void eye in the pivot, violet cord."""
    m = HModel("twin_fans_deep")
    R, rin = 11.0, 3.2

    def leaf_for(k):
        def leaf(i, r, p, z, y, t):
            f = tfold(t)
            if r > R - 0.7:
                return "ink.2"
            if r < rin + 0.5:
                return "ink.4"
            # two scalloped scale lines across the silk (continuous in the leaf's own polar frame)
            for rc, off in ((6.0, 0.0), (8.5, 0.5)):
                q = (p * math.radians(1) * rc / 2.6 + off) % 1.0
                if abs(r - (rc + 1.0 * (1 - 4 * (q - 0.5) ** 2))) < 0.3:
                    return "vio.3"
            return "vio.1" if f else ("vio.0" if i % 2 else "vio.1")
        return leaf
    twin(m, leaf_for, edge="ink.2", stick=metal(VSTEEL, 3), pivot=metal(VSTEEL, 2), pivot_cap=caps(flat("vio.4"), 11),
         grip=wrap(VLEATHER, 1, pitch=1.0, lean=0.7), cord=wrap(VLEATHER, 2, pitch=0.5, lean=0.0),
         tassel=cord_tassel("vio.2", metal(VSTEEL, 2, rim=False), flat("vio.2")))
    for k, (a0, a1, x0, dx) in enumerate(TF_SIDES):
        ang = a0 if k == 0 else a1
        sgn = -1 if k == 0 else 1
        base = (TPZ + math.sin(math.radians(ang)) * 10.6, TPY + math.cos(math.radians(ang)) * 10.6)
        xs = x0 - dx * 1.5 if k == 0 else x0 + dx * 7.5
        h1 = (base[0] + sgn * 1.4, base[1] - 0.6)
        h2 = (h1[0] + sgn * 0.3, h1[1] - 1.4)
        seg(m, base, h1, 0.5, metal(VSTEEL, 3), x=xs, xt=0.4, name=f"hook{k}_a")
        seg(m, h1, h2, 0.45, flat("vio.3"), x=xs, xt=0.4, name=f"hook{k}_b")
    tf_icon("twin_fans_deep", {"c": "vio.0", "C": "vio.1", "d": "vio.0", "D": "vio.1", "W": "vio.3",
                               "G": "ink.3", "g": "ink.4", "h": "vio.1", "b": "vio.3", "P": "vio.4",
                               "K": "vio.2", "T": "vio.2", "s": "vio.3"},
            {(4, 5): "s", (11, 5): "s"})
    return m, "Band twin fans (deep): violet fish-scale silk, black rims, violet hooks, glowing void eye"


@reg("twin_fans_belfry", "twin_fans", "c")
def twin_fans_belfry():
    """Belfry dancer's twin fans: one black lacquered, one crimson, both with an engraved gold rim and an
    inner gold line, gold sticks, gold rivet bosses at the rib tips, ruby tassels hanging from both grips."""
    m = HModel("twin_fans_belfry")
    R, rin = 11.0, 3.2

    def leaf_for(k):
        def leaf(i, r, p, z, y, t):
            f = tfold(t)
            if r > R - 0.8:
                return "gold.5" if f else ("gold.4" if r > R - 0.4 else "gold.2")
            if r < rin + 0.5:
                return "gold.3"
            if abs(r - (rin + 1.8)) < 0.25:
                return "gold.3"
            if k == 0:
                return "ink.4" if f else ("ink.3" if i % 2 else "ink.2")
            return "hp.2" if f else ("hp.1" if i % 2 else "hp.0")
        return leaf

    def boss(m, k, i, z, y, x):
        if i % 3 == 0:
            m.add((x - 0.3, y - 0.35, z - 0.35), (x + 0.3, y + 0.35, z + 0.35), metal(GOLD, 3, rim=False), name=f"boss{k}_{i}")

    def tassels(m):
        cord_tassel("hp.1", gem(RUBY, "hp.3"), flat("hp.1"))(m)
        seg(m, (7.4, -0.2), (6.4, -3.4), 0.5, flat("hp.1"), x=6.0, xt=0.4, name="tassel2_cord")
        diamond(m, -3.9, 6.3, 0.7, 0.9, gem(RUBY, "hp.3"), x=6.0, name="tassel2_bead")
        seg(m, (6.3, -4.5), (6.1, -6.0), 0.7, flat("hp.0"), x=6.0, xt=0.5, name="tassel2")
    twin(m, leaf_for, edge="gold.2", stick=engraved(GOLD, 2), tip=boss, pivot=metal(GOLD, 3),
         pivot_cap=caps(gem(RUBY, "hp.3")), grip=wrap(LACQUER, 2, pitch=1.0, lean=0.5),
         cord=wrap(GOLD, 2, pitch=0.5, lean=0.0), tassel=tassels)
    tf_icon("twin_fans_belfry", {"c": "ink.2", "C": "ink.3", "d": "hp.0", "D": "hp.1", "W": "gold.5",
                                 "G": "gold.3", "g": "gold.4", "h": "ink.3", "b": "gold.2", "P": "hp.3",
                                 "K": "gold.4", "T": "hp.1"},
            {(5, 12): "T", (4, 13): "o", (5, 13): "o", (5, 14): "T", (4, 14): "o", (6, 14): "o", (5, 15): "o"})
    return m, "Band twin fans (belfry): black and crimson lacquer, engraved gold rims, gold sticks, ruby tassels"


@reg("snowfall_duet", "twin_fans", "c", icon="item/weapon_c/icon/snowfall_duet")
def snowfall_duet():
    """Snowfall Duet (legendary): one white and one pale-sky silk fan on silver sticks, a lace row of
    embroidered snowflakes along each rim, a falling-snow scatter of silver flakes painted on the silk, a frost
    crystal on every rib tip, a white frost cord and a long silver tassel."""
    m = HModel("snowfall_duet")
    R, rin = 11.4, 3.2

    def leaf_for(k):
        def leaf(i, r, p, z, y, t):
            f = tfold(t)
            if r > R - 0.6:
                return "steel.3"
            if r < rin + 0.5:
                return "steel.2"
            # lace: a flake cut in the middle of every plate just inside the rim
            n0, n1 = TF_SIDES[k][0], TF_SIDES[k][1]
            step = (n1 - n0) / 6
            pc = n0 + round((p - n0) / step) * step
            if flake(*local(p, r, pc, R - 2.0), s=0.95):
                return "frost.0" if k == 0 else "mp.1"       # embroidered lace (cut-outs read as green blots over grass)
            if abs(r - (R - 3.4)) < 0.2:
                return "steel.3"
            if (i * 7 + int(r * 2)) % 11 == 0 and 5.0 < r < R - 4.0 and not f:
                return "steel.3"                              # painted flakes
            if k == 0:
                return "holy.2" if f else ("parch.5" if i % 2 else "holy.2")
            return "frost.2" if f else ("frost.1" if i % 2 else "frost.2")
        return leaf

    def crystal_tip(m, k, i, z, y, x):
        diamond(m, y + 0.2, z, 0.55, 0.95, ice, x=x, emission=6, name=f"tip{k}_{i}")
    twin(m, leaf_for, R=R, edge="steel.1", stick=metal(FROSTSTEEL, 3), tip=crystal_tip, pivot=metal(FROSTSTEEL, 3),
         pivot_cap=caps(ice, 8), grip=wrap(FROSTSTEEL, 2, pitch=1.0, lean=0.5), cord=wrap(ICE, 2, pitch=0.5, lean=0.0),
         tassel=lambda m: (cord_tassel("frost.2", metal(FROSTSTEEL, 3, rim=False), flat("steel.3"))(m),
                           seg(m, (9.9, -6.6), (10.0, -8.6), 0.55, flat("frost.2"), x=10.0, xt=0.4, name="tassel_end")))
    tf_icon("snowfall_duet", {"c": "parch.5", "C": "holy.2", "d": "frost.1", "D": "frost.2", "W": "frost.2",
                              "G": "steel.3", "g": "steel.3", "h": "steel.1", "b": "steel.2", "P": "frost.2",
                              "K": "holy.2", "T": "steel.3", "_": "frost.0"},
            {(3, 3): "_", (5, 3): "_", (10, 3): "_", (12, 3): "_", (2, 5): "_", (13, 5): "_"})
    return m, "Snowfall Duet: white and pale-sky silk fans with embroidered snowflake lace rims, frost crystals, silver tassel"
