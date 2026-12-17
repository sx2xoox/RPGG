"""Registry + shared parts for the band weapons (band_weapons.py).

``reg(ident, family, batch, icon=...)`` registers a builder. Builders return (HModel, comment); bow builders
take the draw state (None / 0 / 1 / 2). ``ICONS`` holds icons redrawn to the 3D silhouette (rows, keys);
every other weapon keeps its reviewed band sprite as the inventory icon.
"""
from __future__ import annotations

import math

from hero_kit import HModel, metal, flat, tone, wrap, grain, gem, by_face, overlay, when, seg, seg_xy, diamond, catmull, clamp, fan, world  # noqa: F401
from hero_designs import (STEEL, BRIGHT, GOLD, RUBY, LEATHER, DARKLEATHER, BLACKIRON, WOOD, BRONZE, RUST, ASH, CYAN, VIO,  # noqa: F401
                          FROST, ICE, SAND, CLOTH, EMBER, GREEN, LACQUER, inset, edge_bevel, diamond_bevel, engraved, bell,
                          ring, octagon_ring, pits, rusted_iron, gear, octo, taper_chain)

DESIGNS: dict = {}
ICONS: dict = {}

ICON_DIR = {"a": "item/weapon", "b": "item/weapon_b", "c": "item/weapon_c"}


def reg(ident, family, batch, icon=None, particle=None):
    def deco(fn):
        DESIGNS[ident] = {"fn": fn, "family": family, "batch": batch,
                          "icon": icon or f"{ICON_DIR[batch]}/{ident}", "particle": particle}
        return fn
    return deco


# ---------------------------------------------------------------------------- extra ramps
IRON = ["ink.3", "ink.5", "steel.1", "steel.2", "steel.3"]          # plain grey iron (fields)
ASHWOOD = ["wood.1", "wood.2", "wood.3", "parch.2"]
TWINE = ["parch.1", "parch.2", "parch.3", "parch.4"]
TAN = ["leather.1", "leather.2", "leather.3", "parch.3"]
SOOT = ["ink.2", "ink.3", "ash.1", "ash.2", "ash.3"]
VSTEEL = ["ink.1", "vio.0", "ink.4", "steel.1", "steel.2"]
VLEATHER = ["vio.0", "vio.1", "vio.2", "vio.3"]
GLASS = ["cyan.2", "frost.0", "frost.1", "frost.2"]
SEAGLASS = ["cyan.2", "cyan.3", "cyan.4", "frost.1"]
AMBER = ["legendary.0", "legendary.1", "legendary.2", "legendary.3"]
BLUE = ["ink.2", "mp.0", "mp.1", "mp.2"]
IVORY = ["parch.2", "parch.3", "parch.4", "parch.5"]
CREAM = ["parch.3", "parch.4", "parch.5", "holy.2"]
FROSTSTEEL = ["steel.1", "steel.2", "steel.3", "frost.2", "physical.2"]
WGOLD = ["gold.2", "gold.3", "gold.4", "gold.5", "holy.2"]          # white gold (pale, high band)
CRYSTAL = ["cyan.2", "cyan.3", "cyan.4", "cyan.5"]
SETC = ["set.0", "set.1", "set.2", "set.3"]


def crystal(t):
    """Faceted cyan crystal: lit upper facet, mid body, dark lower-right facet, a hot top row."""
    if t.d == "up":
        return "cyan.5"
    if t.d == "down":
        return "cyan.2"
    if t.r == 0:
        return "cyan.5"
    if t.c < t.w / 2:
        return "cyan.4"
    return "cyan.3"


def ice(t):
    if t.d == "up":
        return "holy.2"
    if t.d == "down":
        return "frost.0"
    if t.r == 0 or t.c == 0:
        return "frost.2"
    return "frost.1" if t.c < t.w - 1 else "frost.0"


def emberline(t):
    return "fire.2" if (t.r + t.c) % 3 == 0 else "fire.1"


def chain(m, pts, x=8.0, mat_face=None, mat_edge=None, t=1.0, name="link", emission=0):
    """Chain along pts (z, y): links alternate face-on (hollow, YZ) and edge-on (XY)."""
    def link(tx):
        if tx.c in (0, tx.w - 1) or tx.r in (0, tx.h - 1):
            return mat_face[1] if tx.r == 0 else mat_face[0]
        return None
    out = []
    for i, (a, b) in enumerate(zip(pts, pts[1:])):
        if i % 2 == 0:
            out.append(seg(m, a, b, t, link, x=x, xt=0.4, over=0.25, name=f"{name}{i}", emission=emission))
        else:
            out.append(seg(m, a, b, 0.4, mat_edge, x=x, xt=t, over=0.25, name=f"{name}{i}"))
    return out


def mirror_x(m, names_or_pred, cx=8.0, suffix="_w"):
    """Duplicate matching boxes mirrored through x = cx (ornaments on both broad faces)."""
    pred = names_or_pred if callable(names_or_pred) else (lambda b: b.name in names_or_pred)
    for b in [b for b in m.boxes if pred(b)]:
        rot = None
        if b.rot:
            ax, ang, o = b.rot
            rot = (ax, ang if ax == "x" else -ang, (2 * cx - o[0], o[1], o[2]))
        m.add((2 * cx - b.to[0], b.frm[1], b.frm[2]), (2 * cx - b.frm[0], b.to[1], b.to[2]), b.mat, rot=rot,
              emission=b.emission, shade=b.shade, name=b.name + suffix)
