#!/usr/bin/env python3
"""Weapons carried by the custom rig bodies (mob_bodies_custom.py), 2026-12-20.

User rule: a monster shows nothing vanilla. A hand item on the hidden base entity renders on the invisible vanilla
arm with the vanilla swing (a floating axe / crossbow beside the rig), so every weapon and held object is now 3D
geometry baked into the rig frames at the rig's own fist: it follows the walk swing and the attack chop of the frame.
The base keeps no visible item (MobFactory hides it; only the bow/crossbow the vanilla ranged goals need stays, drawn
with the empty ``mob/hidden`` model).

Grammar (same as the rig): model units, feet y = 0, facing -Z, x centred on 8, the rig's right hand on +X. A weapon is
drawn in its own frame at the fist: ``u`` runs from the grip along the weapon (direction ``w``: the arm swing angle
convention of ``limb()``, 0 = straight down, 90 = forward, 180 = up), ``v`` across it (+v = back/spine, -v = the
cutting edge, which leads a chop). Blades are thin in X, so the edge faces forward and the flat faces sideways
(docs/feedback/weapons_hold.md): a sword never reads as a wide plate from the front. Element rotations stay on the
22.5 degree grid within +-45 (the rig's angle set); any direction on that grid is a base axis plus one rotation.

``place()`` tries the preferred angle first and then its neighbours until every element fits the model range
(-16..32) and stays above the ground, so long weapons tilt instead of being cut. Weapons are carried low and tilted
forward along the arm at rest, chopped forward in the attack frame; polearms and staffs are held mid-shaft upright.
"""
from __future__ import annotations

import math

from cosmetic_models import flat, over, pts, ramp, shade  # noqa: F401

STEP = 22.5


def _d(w):
    """Unit direction (dy, dz) of angle ``w`` (0 = down, 90 = forward/-Z, 180 = up)."""
    r = math.radians(w)
    return -math.cos(r), -math.sin(r)


def _rot(dy, dz, theta):
    c, s = math.cos(math.radians(theta)), math.sin(math.radians(theta))
    return dy * c - dz * s, dy * s + dz * c


class Grip:
    """Draws (or, with ``b=None``, only measures) one weapon at a fist in the weapon's local frame."""

    def __init__(self, b, x, y, z, w, tag):
        self.b, self.x, self.y, self.z, self.w, self.tag = b, x, y, z, w, tag
        self.lo = [99.0, 99.0, 99.0]
        self.hi = [-99.0, -99.0, -99.0]
        self.raw = (99.0, -99.0)

    def at(self, u, v, w=None):
        """World (y, z) of local point (u, v) along direction ``w`` (default: the weapon's)."""
        w = self.w if w is None else w
        du, dv = _d(w), _d(w + 90)
        return self.y + u * du[0] + v * dv[0], self.z + u * du[1] + v * dv[1]

    def _emit(self, frm, to, paint, rot, name, glow):
        corners = [(x, y, z) for x in (frm[0], to[0]) for y in (frm[1], to[1]) for z in (frm[2], to[2])]
        for v in list(frm) + list(to):  # the unrotated box must be in range too (the model loader checks it)
            self.raw = (min(self.raw[0], v), max(self.raw[1], v))
        if rot:
            axis, ang, (ox, oy, oz) = rot
            out = []
            for x, y, z in corners:
                if axis == "x":
                    dy, dz = _rot(y - oy, z - oz, ang)
                    out.append((x, oy + dy, oz + dz))
                else:  # y axis: rotate x/z
                    c, s = math.cos(math.radians(ang)), math.sin(math.radians(ang))
                    dx, dz = x - ox, z - oz
                    out.append((ox + dx * c + dz * s, y, oz - dx * s + dz * c))
            corners = out
        for p in corners:
            for i in range(3):
                self.lo[i] = min(self.lo[i], p[i])
                self.hi[i] = max(self.hi[i], p[i])
        if self.b is not None:
            self.b.box(frm, to, paint, rot=rot, name=f"{self.tag}_{name}", key=f"{self.tag}_{name}", glow=glow)

    def rect(self, u0, u1, v0, v1, xw, paint, name, origin=(0.0, 0.0), phi=0.0, direction=None, xo=0.0, glow=0):
        """Box from u0..u1 along the weapon and v0..v1 across it, ``xw`` thick in X (centred on the fist + ``xo``).
        ``origin`` is a local point of the weapon frame the box starts from, ``phi`` turns the box relative to the
        weapon (hooks, bow limbs), ``direction`` gives an absolute angle instead (0 = hanging by gravity)."""
        oy, oz = self.at(*origin)
        w = direction if direction is not None else self.w + phi
        assert abs(w / STEP - round(w / STEP)) < 1e-6, f"{self.tag}/{name}: angle {w} off the 22.5 grid"
        x0 = self.x + xo - xw / 2
        best = None
        # a 45 degree direction can start from either neighbouring axis: take the one whose unrotated box is in range
        for beta in sorted({90 * math.floor(w / 90 + 1e-9), 90 * math.ceil(w / 90 - 1e-9)}):
            theta = w - beta
            if abs(theta) > 45:
                continue
            dU, dV = _d(beta), _d(beta + 90)
            ys = [oy + u * dU[0] + v * dV[0] for u in (u0, u1) for v in (v0, v1)]
            zs = [oz + u * dU[1] + v * dV[1] for u in (u0, u1) for v in (v0, v1)]
            frm = (x0, min(ys), min(zs))
            to = (x0 + xw, max(ys), max(zs))
            over_ = max(0.0, -16 - min(frm), max(to) - 32)
            if best is None or over_ < best[0]:
                best = (over_, theta, frm, to)
        _, theta, frm, to = best
        theta = round(theta, 4)
        rot = ("x", theta, (self.x, oy, oz)) if theta else None
        self._emit(frm, to, paint, rot, name, glow)

    def block(self, frm, to, paint, name, rot=None, glow=0):
        """Axis-aligned box in world model units (hanging pouches, crossbow prods)."""
        self._emit(frm, to, paint, rot, name, glow)

    def fits(self, floor):
        return (all(v >= -15.9 for v in self.lo) and all(v <= 31.9 for v in self.hi) and self.lo[1] >= floor
                and self.raw[0] >= -15.9 and self.raw[1] <= 31.9)


def place(b, build, hand, prefs, frame, tag, floor=0.4):
    """Draws ``build(grip, frame)`` at ``hand`` with the first angle of ``prefs`` (then neighbours) that fits."""
    x, y, z = hand
    tried = []
    for p in prefs:
        for d in (0, STEP, -STEP, 2 * STEP, -2 * STEP, 3 * STEP, -3 * STEP):
            w = p + d
            if w in tried:
                continue
            tried.append(w)
            g = Grip(None, x, y, z, w, tag)
            build(g, frame)
            if g.fits(floor):
                build(Grip(b, x, y, z, w, tag), frame)
                return w
    raise ValueError(f"{tag}: no angle fits the model range at hand {hand} (tried {tried})")


# ============================================================================================ palettes
def S(*refs):
    return shade(list(refs))


STEEL = S("steel.0", "steel.1", "steel.2", "steel.3")
DARK_STEEL = S("ink.1", "steel.0", "steel.1", "steel.2")
EDGE = S("steel.2", "steel.3", "ui.3")
WOOD = S("wood.0", "wood.1", "wood.2", "wood.3")
ASH_WOOD = S("ash.1", "ash.2", "ash.3", "ash.4")
LEATHER = S("leather.0", "leather.1", "leather.2", "leather.3")
BRONZE = S("bronze.0", "bronze.1", "bronze.2", "bronze.3")
GOLD = S("gold.1", "gold.2", "gold.3", "gold.4")
INK = S("ink.0", "ink.1", "ink.2", "ink.3")
RUST = S("rust.0", "rust.1", "rust.2", "rust.3")
NAVY = S("dye_indigo.0", "dye_indigo.1", "dye_indigo.2", "dye_indigo.3")
VIOLET = S("vio.0", "vio.1", "vio.2", "vio.3")
FROST = S("frost.0", "frost.1", "frost.2")
LINEN = S("dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3")
ROPE = S("dye_ochre.1", "dye_ochre.2", "dye_ochre.3")
CLOTH_RED = S("hp.0", "hp.1", "hp.2")


def _wrap(paint, light, every=2):
    """Grip wrap: diagonal-free bands every ``every`` texels along the long side faces."""
    def f(face, x, y, w, h):
        long_y = h >= w
        v = y if long_y else x
        if face in ("north", "south", "east", "west") and v % every == 0:
            return light
        return paint(face, x, y, w, h)
    return f


# ============================================================================================ weapons
# Every builder draws in the local frame: grip centred on u = 0, blade/head toward +u, edge toward -v.

def dagger(g, frame):
    """Field bandit's curved dagger: swept-back iron blade with a rust bloom by the spine, bronze guard,
    cloth-wrapped grip, bronze pommel."""
    g.rect(-3.2, -2.0, -0.8, 0.8, 1.5, BRONZE, "pommel")
    g.rect(-2.0, 1.8, -0.55, 0.55, 1.0, _wrap(LEATHER, "dye_linen.1"), "grip")
    g.rect(1.8, 2.7, -1.9, 1.5, 1.7, BRONZE, "guard")
    g.rect(2.7, 7.8, -1.0, 0.7, 0.6, STEEL, "blade")
    g.rect(2.7, 7.8, -1.3, -1.0, 0.45, EDGE, "edge")
    g.rect(3.6, 5.6, 0.45, 0.75, 0.65, RUST, "rust")
    # tip swept back toward the spine
    g.rect(0, 2.6, -1.1, 0.4, 0.55, STEEL, "tip", origin=(7.8, 0.0), phi=STEP)


def cleaver_axe(g, frame):
    """Bandit captain's butcher-cleaver axe: rectangular iron slab with chipped edge, rust run from the spine,
    iron collar, leather-wrapped ash haft."""
    g.rect(-3.5, 11.5, -0.6, 0.6, 1.1, WOOD, "haft")
    g.rect(-1.5, 2.5, -0.75, 0.75, 1.3, _wrap(LEATHER, "leather.3"), "wrap")
    g.rect(6.8, 7.6, -0.9, 0.9, 1.5, DARK_STEEL, "collar")
    g.rect(7.6, 11.6, -5.0, 0.9, 0.8, STEEL, "slab")
    g.rect(7.6, 11.6, -5.6, -5.0, 0.6, EDGE, "edge")
    g.rect(8.6, 9.4, -5.7, -4.9, 0.85, S("ink.1", "ink.2"), "chip0")
    g.rect(10.4, 11.0, -5.7, -5.1, 0.85, S("ink.1", "ink.2"), "chip1")
    g.rect(7.6, 11.6, 0.3, 0.9, 0.9, RUST, "spine_rust")
    g.rect(8.2, 8.9, -2.4, -0.2, 0.9, RUST, "rust_run")


def bran_cleaver(g, frame):
    """Bran's two-handed kitchen cleaver: broad squared slab (honed edge, dark spine, hanging hole), black
    bolster with gold rivets, leather grip, red rag tied below the bolster."""
    g.rect(-4.0, 4.6, -0.7, 0.7, 1.3, _wrap(LEATHER, "leather.3"), "grip")
    g.rect(-4.8, -4.0, -1.0, 1.0, 1.6, GOLD, "cap")
    g.rect(4.6, 6.2, -1.5, 1.5, 1.8, INK, "bolster")
    g.rect(5.1, 5.7, 0.4, 1.0, 2.0, GOLD, "rivet")
    g.rect(6.2, 15.6, -6.2, 1.2, 0.9, STEEL, "slab")
    g.rect(6.2, 15.6, -6.8, -6.2, 0.7, EDGE, "edge")
    g.rect(6.2, 15.6, 0.6, 1.6, 1.1, DARK_STEEL, "spine")
    g.rect(13.2, 14.6, -0.8, 0.4, 1.05, S("ink.0", "ink.1"), "hole")
    # red rag knotted under the bolster, hanging by gravity
    g.rect(0, 3.4, -0.6, 0.6, 1.0, CLOTH_RED, "rag", origin=(4.2, -0.9), direction=0)


def felling_axe(g, frame):
    """Rusted logger's felling axe: narrow wedge head of pitted dark iron with a bright honed bit, rust from the
    eye, long hickory haft with a leather wrap and a flared knob."""
    g.rect(-4.6, 13.8, -0.6, 0.6, 1.1, WOOD, "haft")
    g.rect(-5.4, -4.6, -0.9, 0.9, 1.4, WOOD, "knob")
    g.rect(-2.0, 2.0, -0.75, 0.75, 1.3, _wrap(LEATHER, "leather.3"), "wrap")
    g.rect(10.6, 13.8, -1.2, 1.8, 1.4, DARK_STEEL, "eye")
    g.rect(10.9, 13.5, -4.4, -1.2, 1.0, DARK_STEEL, "cheek")
    g.rect(10.2, 14.2, -5.6, -4.4, 0.8, STEEL, "bit")
    g.rect(10.2, 14.2, -6.1, -5.6, 0.6, EDGE, "edge")
    g.rect(11.4, 12.8, -3.4, -1.0, 1.1, RUST, "rust")


def greataxe(g, frame):
    """Logger foreman's rusted greataxe: long bearded head of corroded iron, saw-tooth honed edge, bronze collar,
    ash haft."""
    g.rect(-6.0, 15.5, -0.7, 0.7, 1.3, WOOD, "haft")
    g.rect(-6.8, -6.0, -1.0, 1.0, 1.6, BRONZE, "butt")
    g.rect(-2.5, 2.5, -0.85, 0.85, 1.5, _wrap(LEATHER, "leather.3"), "wrap")
    g.rect(10.4, 11.4, -1.0, 1.0, 1.8, BRONZE, "collar")
    g.rect(11.4, 15.6, -2.4, 1.6, 1.6, RUST, "eye")
    g.rect(11.8, 15.2, -5.6, -2.4, 1.1, RUST, "cheek")
    g.rect(9.6, 16.0, -7.4, -5.6, 0.9, DARK_STEEL, "beard")
    for i in range(4):  # saw-tooth honed edge
        u = 9.8 + i * 1.6
        g.rect(u, u + 0.9, -8.2, -7.4, 0.7, EDGE, f"tooth{i}")
    g.rect(12.2, 13.4, -4.6, -2.6, 1.2, S("rust.2", "rust.3"), "bloom")


def longsword(g, frame):
    """Hushed knight's slim longsword: dark cold steel with hoarfrost up the edge, short steel cross guard,
    navy grip, frost pommel."""
    g.rect(-3.6, -2.6, -0.8, 0.8, 1.4, FROST, "pommel")
    g.rect(-2.6, 2.0, -0.5, 0.5, 0.95, _wrap(NAVY, "dye_indigo.3"), "grip")
    g.rect(2.0, 2.9, -2.6, 2.6, 1.5, STEEL, "guard")
    g.rect(2.9, 14.0, -0.8, 0.8, 0.6, DARK_STEEL, "blade")
    g.rect(2.9, 14.0, -1.15, -0.8, 0.45, FROST, "frost_edge")
    g.rect(3.4, 12.0, -0.15, 0.15, 0.7, S("steel.1", "steel.2"), "fuller")
    g.rect(0, 2.0, -0.5, 0.5, 0.5, DARK_STEEL, "tip", origin=(14.0, 0.0))


def greatsword(g, frame):
    """Hushed captain's frost-steel greatsword: broad blade with an ice rim and a pale frost fuller, long cross
    guard with an inlaid frost bell, two-hand navy grip. Carried heavy."""
    g.rect(-5.2, -4.0, -1.0, 1.0, 1.6, STEEL, "pommel")
    g.rect(-4.0, 2.4, -0.6, 0.6, 1.1, _wrap(NAVY, "dye_indigo.3"), "grip")
    g.rect(2.4, 3.6, -3.8, 3.8, 1.8, STEEL, "guard")
    g.rect(2.2, 3.8, -0.9, 0.9, 2.0, FROST, "bell", glow=6)
    g.rect(3.6, 15.4, -1.6, 1.6, 0.8, STEEL, "blade")
    g.rect(3.6, 15.4, -2.1, -1.6, 0.6, FROST, "ice_edge")
    g.rect(3.6, 15.4, 1.6, 2.0, 0.6, S("frost.0", "frost.1"), "ice_spine")
    g.rect(4.4, 13.2, -0.35, 0.35, 0.95, S("frost.1", "frost.2"), "fuller")
    g.rect(0, 2.2, -1.1, 1.1, 0.7, STEEL, "tip", origin=(15.4, 0.0))


def orvin_blade(g, frame):
    """Silent King Orvin's blade: dark king's steel with ice crystals growing from the spine, gold crown guard,
    violet grip, gold pommel with a glowing ice drop."""
    g.rect(-4.4, -3.0, -1.0, 1.0, 1.6, GOLD, "pommel")
    g.rect(-4.9, -4.4, -0.5, 0.5, 1.0, FROST, "ice_drop", glow=10)
    g.rect(-3.0, 2.2, -0.55, 0.55, 1.0, _wrap(VIOLET, "vio.3"), "grip")
    g.rect(2.2, 3.2, -3.2, 3.2, 1.7, GOLD, "guard")
    for i, vv in enumerate((-2.6, 0.0, 2.6)):  # crown prongs on the guard
        g.rect(3.2, 4.2, vv - 0.45, vv + 0.45, 1.2, GOLD, f"prong{i}")
    g.rect(3.2, 15.6, -1.1, 1.1, 0.7, DARK_STEEL, "blade")
    g.rect(3.2, 15.6, -1.5, -1.1, 0.5, EDGE, "edge")
    for i, u in enumerate((6.0, 9.4, 12.6)):  # ice crystals on the spine
        g.rect(0, 2.4 - i * 0.4, -0.5, 0.5, 0.9, FROST, f"crystal{i}", origin=(u, 1.1), phi=45, glow=8)
    g.rect(0, 2.0, -0.7, 0.7, 0.6, DARK_STEEL, "tip", origin=(15.6, 0.0))


def pitchfork(g, frame):
    """Scarecrow's straw pitchfork: long spruce haft lashed to the straw hand, twine-bound socket, three bent
    iron tines."""
    g.rect(-21.5, 1.6, -0.6, 0.6, 1.1, WOOD, "haft")
    g.rect(-1.4, 1.4, -0.9, 0.9, 1.5, ROPE, "lashing")
    g.rect(1.6, 3.0, -0.9, 0.9, 1.4, _wrap(ROPE, "dye_ochre.1", 1), "socket")
    g.rect(3.0, 3.8, -2.6, 2.6, 0.8, DARK_STEEL, "bar")
    for i, vv in enumerate((-2.2, 0.0, 2.2)):
        g.rect(3.8, 6.4 if i == 1 else 5.8, vv - 0.4, vv + 0.4, 0.7, STEEL, f"tine{i}")


def bow(g, frame, limb, accent, grip, glow_core=None, recurve=False, length=10.0):
    """A bow held vertical in the fist (the weapon frame points up: w = 180, +v = back toward the archer).
    The limbs bend back toward the archer; the string runs tip to tip, drawn back with a nocked arrow while the
    archer shoots (attack frame)."""
    seg = length / 2
    g.rect(-1.8, 1.8, -0.75, 0.75, 1.2, grip, "grip")
    if glow_core:
        g.rect(-0.9, 0.9, -1.05, -0.75, 0.9, flat(glow_core), "core", glow=12)
    tips = []
    for sgn, nm in ((1, "up"), (-1, "lo")):
        # inner limb straight, outer limb bent back 22.5 deg
        u0 = sgn * 1.8
        g.rect(0, seg, -0.55, 0.55, 0.9, limb, f"limb_{nm}0", origin=(u0, 0.0), phi=0 if sgn > 0 else 180)
        tip0 = (u0 + sgn * seg, 0.0)
        bend = STEP if sgn > 0 else 180 - STEP
        g.rect(0, seg, -0.5, 0.5, 0.8, limb, f"limb_{nm}1", origin=tip0, phi=bend)
        # end of the bent limb in local (u, v): bend 22.5 back
        k = seg * math.cos(math.radians(STEP))
        tip = (tip0[0] + sgn * k, seg * math.sin(math.radians(STEP)))
        if recurve:  # tips flick forward again
            g.rect(0, 1.8, -0.45, 0.45, 0.75, accent, f"recurve_{nm}", origin=tip, phi=(-STEP if sgn > 0 else 180 + STEP))
        else:
            g.rect(-0.6, 0.6, -0.6, 0.6, 1.0, accent, f"nock_{nm}", origin=tip)
        tips.append(tip)
    string = S("dye_linen.2", "dye_linen.3")
    tv = tips[0][1]
    if frame == "atk":
        # string drawn back to the nock point, arrow nocked across the grip
        pull = tips[0][0] * math.tan(math.radians(STEP))
        for (tu, _), nm in zip(tips, ("up", "lo")):
            g.rect(0, abs(tu) / math.cos(math.radians(STEP)), -0.15, 0.15, 0.3, string, f"string_{nm}",
                   origin=(tu, tv), phi=(180 - STEP if tu > 0 else STEP))
        nock_v = tv + pull
        g.rect(-0.25, 0.25, -1.6, nock_v + 0.6, 0.4, WOOD, "arrow", xo=0.6)
        g.rect(-0.55, 0.55, -3.0, -1.6, 0.6, STEEL, "arrowhead", xo=0.6)
        g.rect(-0.7, 0.7, nock_v - 1.6, nock_v, 0.25, S("hp.1", "hp.2"), "fletch", xo=0.6)
    else:
        g.rect(tips[1][0], tips[0][0], tv - 0.15, tv + 0.15, 0.3, string, "string")


def rust_longbow(g, frame):
    """Rust sentry's iron-oak longbow: dark oak limbs banded with rusted iron, leather grip."""
    bow(g, frame, S("wood.0", "wood.1", "wood.2"), RUST, _wrap(LEATHER, "leather.3"), length=10.4)


def glass_bow(g, frame):
    """Dune sniper's sea-glass recurve: frost-glass limbs, brass grip, recurved tips."""
    bow(g, frame, S("cyan.2", "cyan.3", "cyan.4"), BRONZE, BRONZE, recurve=True, length=8.4)


def void_bow(g, frame):
    """Abyss archer's void bow: ink limbs with violet seams, a glowing void core at the grip."""
    bow(g, frame, S("ink.1", "ink.2", "vio.1", "vio.2"), VIOLET, INK, glow_core="void.1", recurve=True, length=8.6)


def pilgrim_staff(g, frame):
    """Frostbitten pilgrim's ash staff: crook top with a small bronze bell on a cord, rime on the lit side,
    indigo cloth grip. Held mid-shaft, standing."""
    g.rect(-13.0, 11.0, -0.6, 0.6, 1.1, ASH_WOOD, "shaft")
    g.rect(-2.0, 2.0, -0.8, 0.8, 1.4, _wrap(NAVY, "dye_indigo.3"), "grip")
    g.rect(-13.0, 11.0, 0.6, 0.9, 0.9, FROST, "rime")
    g.rect(0, 3.0, -0.6, 0.6, 1.0, ASH_WOOD, "crook0", origin=(11.0, 0.0), phi=-45)
    g.rect(0, 2.4, -0.55, 0.55, 0.95, ASH_WOOD, "crook1", origin=(13.1, -2.1), phi=-135)
    g.rect(0, 1.4, -0.15, 0.15, 0.3, ROPE, "cord", origin=(12.0, -3.6), direction=0)
    g.rect(0, 1.8, -0.9, 0.9, 1.6, BRONZE, "bell", origin=(10.6, -3.6), direction=0)


def bog_hook(g, frame):
    """Bogkeeper's hook pole: mangrove pole with a rope grip and a rusted iron hook bent back at the top.
    Held mid-shaft."""
    g.rect(-11.0, 11.5, -0.6, 0.6, 1.1, WOOD, "pole")
    g.rect(-2.2, 2.2, -0.8, 0.8, 1.4, _wrap(ROPE, "dye_ochre.1"), "rope")
    g.rect(11.0, 12.2, -0.8, 0.8, 1.3, DARK_STEEL, "ferrule")
    g.rect(0, 2.6, -0.5, 0.5, 0.9, RUST, "hook0", origin=(12.2, 0.0))
    g.rect(0, 2.6, -0.45, 0.45, 0.85, RUST, "hook1", origin=(14.6, 0.0), phi=67.5)
    g.rect(0, 2.2, -0.4, 0.4, 0.8, RUST, "hook2", origin=(15.6, 2.3), phi=157.5)


def bell_clapper(g, frame):
    """Ash bellringer's club: a heavy sooty bell clapper with an ember crack, bolted to a charred club with an iron
    band and a rope grip."""
    g.rect(-3.0, 8.0, -0.75, 0.75, 1.3, S("ash.0", "ash.1", "ash.2"), "club")
    g.rect(-2.0, 2.0, -0.9, 0.9, 1.5, _wrap(ROPE, "dye_ochre.1"), "rope")
    g.rect(6.4, 7.4, -1.0, 1.0, 1.7, DARK_STEEL, "band")
    g.rect(8.0, 9.0, -1.4, 1.4, 2.2, S("ash.0", "ash.1", "ash.2", "ash.3"), "neck")
    g.rect(9.0, 12.6, -2.0, 2.0, 2.8, S("ink.1", "ash.1", "ash.2", "ash.3"), "clapper")
    g.rect(12.6, 13.6, -1.4, 1.4, 2.2, S("ash.0", "ash.1", "ash.2"), "cap")
    g.rect(13.6, 14.4, -0.5, 0.5, 0.8, DARK_STEEL, "loop")
    g.rect(9.6, 12.0, -2.05, -1.75, 2.9, flat("fire.1"), "ember", glow=13)


def harpoon(g, frame):
    """Mire hunter's harpoon: ash-grey shaft, barbed steel head with two back-swept hooks, rope lashing and a loose
    coil. Held mid-shaft."""
    g.rect(-13.0, 9.0, -0.55, 0.55, 1.0, S("wood.1", "wood.2", "wood.3", "parch.2"), "shaft")
    for i, u in enumerate((-1.6, 0.8, 7.8)):
        g.rect(u, u + 1.0, -0.75, 0.75, 1.3, ROPE, f"lash{i}")
    g.rect(9.0, 11.0, -0.8, 0.8, 1.2, STEEL, "socket")
    g.rect(11.0, 13.4, -0.55, 0.55, 0.8, STEEL, "head")
    g.rect(0, 1.6, -0.35, 0.35, 0.6, EDGE, "point", origin=(13.4, 0.0))
    g.rect(0, 2.2, -0.35, 0.35, 0.7, STEEL, "barb_a", origin=(12.2, 0.5), phi=157.5)
    g.rect(0, 2.2, -0.35, 0.35, 0.7, STEEL, "barb_b", origin=(12.2, -0.5), phi=-157.5)
    g.rect(0, 3.0, -0.6, 0.6, 1.6, ROPE, "coil", origin=(-1.0, -0.6), direction=0, xo=0.4)


def miner_pick(g, frame):
    """Entranced miner's pickaxe: worn iron head split by a fresh crack with a violet glint, ash handle bound with
    dark cord."""
    g.rect(-3.0, 10.0, -0.6, 0.6, 1.1, WOOD, "haft")
    g.rect(-1.6, 1.6, -0.75, 0.75, 1.3, _wrap(INK, "ink.3"), "cord")
    g.rect(9.2, 10.8, -1.0, 1.0, 1.6, DARK_STEEL, "eye")
    g.rect(9.4, 10.6, -5.0, -1.0, 1.0, STEEL, "pick_front")
    g.rect(0, 1.8, -0.5, 0.5, 0.8, STEEL, "pick_point", origin=(9.9, -5.0), phi=-112.5)
    g.rect(9.4, 10.6, 1.0, 4.2, 1.0, STEEL, "pick_back")
    g.rect(0, 1.6, -0.5, 0.5, 0.8, STEEL, "back_point", origin=(9.9, 4.2), phi=112.5)
    g.rect(9.5, 10.5, -3.2, -2.6, 1.05, flat("vio.3"), "crack", glow=11)


def hush_axe(g, frame):
    """Order of Hush battle axe: bearded black-iron head with a notched beard and a polished edge, engraved gold
    bell at the eye, back spike, black haft with gold ferrules."""
    g.rect(-3.6, 13.6, -0.6, 0.6, 1.1, INK, "haft")
    for i, u in enumerate((-3.6, 2.4)):
        g.rect(u, u + 0.8, -0.8, 0.8, 1.4, GOLD, f"ferrule{i}")
    g.rect(10.0, 13.6, -1.0, 1.0, 1.5, INK, "eye")
    g.rect(10.4, 13.4, -4.2, -1.0, 0.9, DARK_STEEL, "cheek")
    g.rect(8.6, 13.8, -5.8, -4.2, 0.8, DARK_STEEL, "beard")
    g.rect(9.2, 10.0, -5.9, -5.2, 0.85, S("ink.0", "ink.1"), "notch")
    g.rect(8.6, 13.8, -6.3, -5.8, 0.6, EDGE, "edge")
    g.rect(11.2, 12.4, -0.9, 0.3, 1.7, GOLD, "bell")
    g.rect(0, 2.6, -0.45, 0.45, 0.8, DARK_STEEL, "spike", origin=(11.8, 1.0), phi=90)


def executioner_axe(g, frame):
    """Hush executioner's half-moon axe: one broad D-shaped black-iron blade with a polished rim, ink back plate and
    two gold rivets, dark wooden haft, black cloth knotted below the head."""
    g.rect(-5.0, 15.0, -0.7, 0.7, 1.3, WOOD, "haft")
    g.rect(-2.4, 2.4, -0.85, 0.85, 1.5, _wrap(INK, "ink.3"), "wrap")
    g.rect(9.0, 15.0, -1.6, 0.9, 1.5, INK, "plate")
    # half moon: stacked rows, widest at the rim
    for i, (v0, v1, u0, u1) in enumerate(((-3.6, -1.6, 9.4, 14.6), (-5.6, -3.6, 8.4, 15.6), (-7.2, -5.6, 8.6, 15.4))):
        g.rect(u0, u1, v0, v1, 0.9, DARK_STEEL, f"moon{i}")
    g.rect(9.2, 14.8, -7.8, -7.2, 0.7, EDGE, "rim")
    for i, u in enumerate((10.4, 13.4)):
        g.rect(u, u + 0.8, -1.2, -0.4, 1.7, GOLD, f"rivet{i}")
    g.rect(0, 3.6, -0.7, 0.7, 1.1, INK, "cloth", origin=(8.4, 0.9), direction=0)


def halberd(g, frame):
    """Hush vanguard's halberd: black pole with two gold rings and a gold cap, steel top spike, flared axe bit and
    back hook with a small gold bell. Held mid-shaft."""
    g.rect(-13.5, 10.5, -0.6, 0.6, 1.1, INK, "pole")
    g.rect(-14.3, -13.5, -0.8, 0.8, 1.4, GOLD, "cap")
    for i, u in enumerate((-1.8, 1.4)):
        g.rect(u, u + 0.7, -0.8, 0.8, 1.4, GOLD, f"ring{i}")
    g.rect(10.5, 12.0, -0.8, 0.8, 1.3, DARK_STEEL, "socket")
    g.rect(12.0, 15.2, -0.5, 0.5, 0.8, STEEL, "spike")
    g.rect(0, 1.6, -0.3, 0.3, 0.6, EDGE, "spike_tip", origin=(15.2, 0.0))
    g.rect(8.6, 12.0, -4.6, -0.8, 0.8, DARK_STEEL, "bit")
    g.rect(7.8, 12.8, -5.4, -4.6, 0.6, EDGE, "bit_edge")
    g.rect(10.0, 11.2, 0.8, 3.0, 0.8, DARK_STEEL, "hook")
    g.rect(0, 1.2, -0.4, 0.4, 0.8, DARK_STEEL, "hook_tip", origin=(10.6, 3.0), phi=-45)
    g.rect(0, 1.4, -0.7, 0.7, 1.2, GOLD, "bell", origin=(10.0, 2.6), direction=0)


def scourge(g, frame):
    """Zealot flagellant's scourge: short black handle with a steel ferrule, three leather cords with red knotted
    barbs. The cords hang at rest and lash out along the swing in the attack frame."""
    g.rect(-2.4, 3.8, -0.6, 0.6, 1.1, _wrap(INK, "ink.3"), "handle")
    g.rect(3.8, 5.0, -0.8, 0.8, 1.4, STEEL, "ferrule")
    for i, xo in enumerate((-0.8, 0.0, 0.8)):
        if frame == "atk":
            g.rect(0, 6.0 - abs(xo), -0.25, 0.25, 0.5, LEATHER, f"cord{i}", origin=(5.0, 0.0), phi=xo * 28.125, xo=xo)
        else:
            g.rect(0, 6.0 - abs(xo), -0.25, 0.25, 0.5, LEATHER, f"cord{i}", origin=(5.0, 0.0), direction=0, xo=xo)
    # knots ride at the cord ends (drawn as the last third of each cord in red)
    for i, xo in enumerate((-0.8, 0.0, 0.8)):
        if frame == "atk":
            g.rect(4.0 - abs(xo), 6.0 - abs(xo), -0.45, 0.45, 0.8, CLOTH_RED, f"barb{i}", origin=(5.0, 0.0),
                   phi=xo * 28.125, xo=xo)
        else:
            g.rect(4.0 - abs(xo), 6.0 - abs(xo), -0.45, 0.45, 0.8, CLOTH_RED, f"barb{i}", origin=(5.0, 0.0),
                   direction=0, xo=xo)


def waterskin(g, frame):
    """Dune ghoul's empty waterskin hanging from the fist: flat sun-cracked goatskin pouch with a stitched border
    and a salt tide-line, brass ring at the neck, loose cord."""
    x, y, z = g.x, g.y, g.z
    g.block((x - 0.2, y - 2.2, z - 0.2), (x + 0.2, y - 0.4, z + 0.2), ROPE, "cord")
    g.block((x - 0.8, y - 2.9, z - 0.8), (x + 0.8, y - 2.2, z + 0.8), BRONZE, "ring")
    g.block((x - 0.6, y - 3.8, z - 1.0), (x + 0.6, y - 2.9, z + 1.0), LEATHER, "neck")
    pouch = over(S("leather.0", "leather.1", "leather.2"),
                 {f: (lambda px, py, w, h: "leather.3" if px in (0, w - 1) or py == h - 1 else
                      ("dye_linen.2" if py == h // 2 else None)) for f in ("east", "west")})
    g.block((x - 0.75, y - 9.6, z - 2.6), (x + 0.75, y - 3.8, z + 2.2), pouch, "pouch")
    g.block((x - 0.3, y - 9.0, z + 2.2), (x + 0.3, y - 4.4, z + 2.8), S("leather.0", "leather.1"), "flap")


def hymnal(g, frame):
    """Frozen chorister's hymnal, frozen shut: navy cover with steel corner caps, a frosted bell emblem, rimed page
    block and a sheet of ice over the lower corner with two icicles. Held upright in the fist."""
    x, y, z = g.x, g.y, g.z
    x0 = x + 1.0  # the book stands on the inner side of the fist, spine toward the body
    cover = over(NAVY, {"west": pts({(2, 2): "frost.2", (1, 3): "frost.1", (2, 3): "frost.2", (3, 3): "frost.1"}),
                        "east": pts({(2, 2): "frost.2", (1, 3): "frost.1", (2, 3): "frost.2", (3, 3): "frost.1"})})
    g.block((x0 - 1.0, y - 2.4, z - 3.2), (x0 + 1.0, y + 3.4, z + 1.2), cover, "cover")
    g.block((x0 - 0.7, y - 2.1, z - 3.5), (x0 + 0.7, y + 3.1, z - 3.2), S("dye_linen.2", "dye_linen.3"), "pages")
    for i, (yy, zz) in enumerate(((y + 2.6, z - 3.4), (y - 2.6, z - 3.4), (y + 2.6, z + 0.6))):
        g.block((x0 - 1.15, yy, zz), (x0 + 1.15, yy + 0.8, zz + 0.8), STEEL, f"cap{i}")
    g.block((x0 - 1.2, y - 2.6, z - 3.6), (x0 + 1.2, y - 0.6, z - 1.6), S("frost.0", "frost.1", "frost.2"), "ice")
    for i, zz in enumerate((z - 3.2, z - 2.2)):
        g.block((x0 - 0.25, y - 3.8 + i * 0.4, zz), (x0 + 0.25, y - 2.6, zz + 0.5), FROST, f"icicle{i}")


def crossbow(g, frame, main, trim, accent):
    """A crossbow levelled at the fist (the rig's aiming arms): stock along -Z, prod across X at the front with
    its tips swept back, string drawn to the nut and a bolt in the groove. ``main``/``trim`` are colour ramps."""
    x, y, z = g.x, g.y, g.z
    cx = x - 1.6  # the stock runs just inside the right fist; the prod reaches over the left one
    wood, metal = S(*main), S(*trim)
    g.block((cx - 0.8, y - 1.2, z - 9.0), (cx + 0.8, y + 0.4, z + 3.0), wood, "stock")
    g.block((cx - 0.9, y - 2.6, z + 0.6), (cx + 0.9, y - 1.2, z + 3.4), wood, "butt")
    g.block((cx - 0.4, y - 2.4, z - 3.4), (cx + 0.4, y - 1.2, z - 1.8), metal, "trigger")
    g.block((cx - 5.0, y - 0.4, z - 9.4), (cx + 5.0, y + 0.6, z - 8.2), metal, "prod")
    g.block((cx - 0.9, y - 0.9, z - 9.8), (cx + 0.9, y + 0.9, z - 8.0), flat(accent), "lathe_cap")
    for sgn, nm in ((-1, "l"), (1, "r")):
        ox = cx + sgn * 5.0
        g.block((min(ox, ox + sgn * 2.6), y - 0.35, z - 9.3), (max(ox, ox + sgn * 2.6), y + 0.55, z - 8.3), metal,
                f"tip_{nm}", rot=("y", -sgn * STEP, (ox, y, z - 8.8)))
    string = S("dye_linen.2", "dye_linen.3")
    for sgn, nm in ((-1, "l"), (1, "r")):  # from the nut out to the swept-back prod tips
        g.block((min(cx, cx + sgn * 8.0), y + 0.3, z - 4.3), (max(cx, cx + sgn * 8.0), y + 0.5, z - 4.1), string,
                f"string_{nm}", rot=("y", sgn * STEP, (cx, y + 0.4, z - 4.2)))
    g.block((cx - 0.25, y + 0.4, z - 10.6), (cx + 0.25, y + 0.9, z - 4.0), WOOD, "bolt")
    g.block((cx - 0.45, y + 0.3, z - 11.6), (cx + 0.45, y + 1.0, z - 10.6), STEEL, "bolt_head")


# ============================================================================================ table
# mob id -> (builder, hand "r"/"l", style). style: "blade" (carried low along the arm, chopped forward),
# "heavy" (carried lower), "pole" (held mid-shaft upright), "bow" (vertical in the bow hand), "hang" (gravity),
# "level" (crossbow), "fork" (lashed upright to the scarecrow's straw hand)
WEAPONS = {
    "field_bandit": (dagger, "r", "blade"),
    "bandit_duelist": (dagger, "r", "blade"),
    "bandit_captain": (cleaver_axe, "r", "blade"),
    "bandit_king_bran": (bran_cleaver, "r", "heavy"),
    "scarecrow_sentinel": (pitchfork, "r", "fork"),
    "rusted_logger": (felling_axe, "r", "blade"),
    "logger_veteran": (felling_axe, "r", "blade"),
    "logger_foreman": (greataxe, "r", "heavy"),
    "rust_sentry": (rust_longbow, "l", "bow"),
    "dune_sniper": (glass_bow, "l", "bow"),
    "abyss_archer": (void_bow, "l", "bow"),
    "hushed_knight": (longsword, "r", "blade"),
    "hushed_captain": (greatsword, "r", "heavy"),
    "silent_king_orvin": (orvin_blade, "r", "heavy"),
    "frostbitten_pilgrim": (pilgrim_staff, "r", "pole"),
    "ash_bogkeeper": (bog_hook, "r", "pole"),
    "ash_bellringer": (bell_clapper, "r", "blade"),
    "mire_hunter": (harpoon, "r", "pole"),
    "entranced_miner": (miner_pick, "r", "blade"),
    "miner_foreman_lost": (miner_pick, "r", "blade"),
    "hush_zealot": (hush_axe, "r", "blade"),
    "rare_bell_thief": (hush_axe, "r", "blade"),
    "zealot_flagellant": (scourge, "r", "blade"),
    "hush_executioner": (executioner_axe, "r", "heavy"),
    "hush_vanguard": (halberd, "r", "pole"),
    "dune_ghoul": (waterskin, "l", "hang"),
    "frozen_chorister": (hymnal, "l", "hang"),
    "field_bandit_archer": (crossbow, "r", "level"),
    "hush_crossbowman": (crossbow, "r", "level"),
}


def prefs(style, arm, frame):
    """Preferred weapon angles for an arm swung ``arm`` degrees in ``frame`` (first that fits wins)."""
    if style == "blade":
        return [arm + 22.5] if frame == "atk" else [arm + 67.5]
    if style == "heavy":
        return [arm + 0.0, arm + 22.5] if frame == "atk" else [arm + 45, arm + 67.5]
    if style == "pole":
        return [arm + 22.5, 112.5] if frame == "atk" else [157.5, 180]
    if style == "fork":
        return [157.5] if frame == "atk" else [180]
    return [180]


def draw(b, ident, frame, hand_l, hand_r, angles, colours=None):
    """Draws mob ``ident``'s weapon into the current frame of rig ``b`` (no-op for unarmed mobs).

    ``hand_*`` are the fist centres, ``angles`` the (left, right) arm swing of the frame."""
    spec = WEAPONS.get(ident)
    if spec is None:
        return None
    build, side, style = spec
    hand = hand_r if side == "r" else hand_l
    arm = angles[1] if side == "r" else angles[0]
    if style == "level":
        main, trim, accent = colours
        crossbow(Grip(b, *hand, 90, ident), frame, main, trim, accent)
        return 90
    if style == "hang":
        build(Grip(b, *hand, 0, ident), frame)
        return 0
    floor = 0.0 if style in ("pole", "fork") else 0.4
    return place(b, build, hand, prefs(style, arm, frame), frame, ident, floor=floor)
