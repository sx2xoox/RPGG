#!/usr/bin/env python3
"""Modelling kit for the belfry / world boss / Velkar remake (docs/modules/mob_remake.md §4, batch 4).

Builds on ``mob_remake_kit_dt`` (Rig, painters, ``biped``, ``chain``, ``apply_content``) and adds what the belfry
cast needs:

``SKEL``        sturdy humanoid skeleton (player height and presence: broad chest, thick limbs, big hands and feet).
``skel(big)``   the same scaled (elites, bosses).
``robe``        a flaring floor-length robe of stacked tiers that sways with the gait.
``arm2``        a free two-segment arm: upper arm in the yz plane, forearm in the xy plane at the elbow's depth (hands
                at the throat, on the chest, reaching across the body - poses the biped's one-plane arms cannot make).
``bell``        a solid bell (crown, waist, flaring lip) of stacked boxes, any size.
``shard``       a bell-bronze shard with a bright broken edge.
``wing``        a thick bat wing (stone bone arm, three fingers, scalloped membrane panels) flapping about z.
``ang_of``      yz-plane angle of a direction (for weapons that follow the forearm).

Palette language (mob_bodies.md §3.1 band B, WORLD.md §3.8): black iron (ink / steel), engraved gold, cult violet,
bell bronze with verdigris (cyan low steps), weathered tuff / blackstone for masonry.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_remake_kit_dt as k  # noqa: E402,F401
from mob_remake_kit_dt import (Rig, border, chain, decal, flat, hbands, lit_flat, mat, on, spots,  # noqa: E402,F401
                               streaks, tips, vbands, wraps, H, SIDES, FACES, apply_content, biped, sheet, write,
                               count, _q)

# ------------------------------------------------------------------------------------------- tones
INK = ["ink.1", "ink.2", "ink.3", "ink.4", "ink.5"]
ROBE = ["ink.1", "ink.2", "ink.4", "ink.5"]
IRON = ["ink.2", "steel.0", "steel.1", "steel.2"]
STEEL = ["steel.0", "steel.1", "steel.2", "steel.3"]
GOLD = ["gold.1", "gold.2", "gold.3", "gold.4"]
VIO = ["vio.0", "vio.1", "vio.2", "vio.3"]
BRONZE = ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
VERD = ["cyan.0", "cyan.1", "cyan.2", "dye_moss.3"]
LEATHER = ["leather.0", "leather.1", "leather.2", "leather.3"]
STONE = ["ash.1", "ash.2", "ash.3", "ash.4"]
TUFF = ["dye_slate.0", "dye_slate.1", "dye_slate.2", "dye_slate.3"]
SKIN = ["skin_a.0", "skin_a.1", "skin_a.2", "skin_a.3"]
PALE = ["hair_grey.1", "hair_grey.2", "dye_linen.1", "dye_linen.2"]
CLOTH_GREY = ["hair_grey.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"]
PAPER = ["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"]

SKEL = {
    "foot": (3.5, 1.75, 5.0), "shin": 6.5, "shin_w": 3.5, "thigh": 6.5, "thigh_w": 4.0, "leg_gap": 2.5,
    "pelvis": (9.0, 3.0, 6.0), "torso": (10.5, 9.5, 6.0), "waist": 8.5, "shoulder_in": 0.5,
    "upper": 6.0, "upper_w": 3.5, "fore": 5.5, "fore_w": 3.25, "hand": (3.25, 3.25, 3.25),
    "neck": 1.0, "neck_w": 3.5,
}


def skel(big=1.0, **over):
    out = {}
    for key, v in SKEL.items():
        out[key] = tuple(x * big for x in v) if isinstance(v, tuple) else (v * big if key != "shoulder_in" else v)
    out.update(over)
    return out


def ang_of(d):
    """yz-plane angle (0 = down, 90 = forward) of a direction vector."""
    return math.degrees(math.atan2(-d[2], -d[1])) if (d[1] or d[2]) else 0.0


def P_dir(ang):
    a = math.radians(_q(ang))
    return (0.0, -math.cos(a), -math.sin(a))


def along(p, ang, dist):
    d = P_dir(ang)
    return tuple(p[i] + d[i] * dist for i in range(3))


# ------------------------------------------------------------------------------------------- robe
def robe(r, top_y, z, tiers, paint, sway=0.0, hem=None, name="robe", split=False, back_extra=0.0):
    """Floor robe from ``top_y`` down to the ground: ``tiers`` = [(width, depth, height)] top to bottom, each tier one
    box shifted ``sway`` x tier index (gait), an optional hem band on the last tier, ``split`` cuts a dark front slit."""
    y = top_y
    n = len(tiers)
    for i, (w, d, h) in enumerate(tiers):
        y0 = max(0.0, y - h)
        xo = sway * i / max(1, n - 1)
        zb = back_extra * i / max(1, n - 1)
        r.box((8 - w / 2 + xo, y0, z - d / 2), (8 + w / 2 + xo, y, z + d / 2 + zb), paint, name=f"{name}{i}")
        if hem and i == n - 1:
            r.box((8 - w / 2 - 0.25 + xo, y0, z - d / 2 - 0.25), (8 + w / 2 + 0.25 + xo, y0 + 1.0, z + d / 2 + zb + 0.25),
                  hem, name=f"{name}hem")
        if split and i == n - 1:
            r.box((8 - 0.75 + xo, y0, z - d / 2 - 0.1), (8 + 0.75 + xo, y0 + (y - y0) * 0.8, z - d / 2 + 0.4), flat("ink.0"),
                  name=f"{name}slit")
        y = y0
    return y


# ------------------------------------------------------------------------------------------- free arm
def arm2(r, sh, upper_ang, fore_ang_xy, S, P, side, name="arm", fist=True):
    """Upper arm from shoulder ``sh`` along ``upper_ang`` (yz plane), forearm along ``fore_ang_xy`` (xy plane, 0 = down,
    +90 = toward +x) from the elbow. Returns (elbow, hand centre)."""
    r.obox(sh, (S["upper_w"] + 0.6, S["upper_w"] + 0.4, S["upper_w"] + 0.6), P.get("shoulder", P["upper"]),
           name=f"{name}sh{side}")
    el = r.seg(sh, upper_ang, S["upper"], S["upper_w"], S["upper_w"], P["upper"], name=f"{name}up{side}", ext=0.25)
    hd = r.seg(el, fore_ang_xy, S["fore"], S["fore_w"], S["fore_w"], P["fore"], plane="xy", name=f"{name}fo{side}",
               ext=0.25)
    a = math.radians(_q(fore_ang_xy))
    hv = (math.sin(a), -math.cos(a), 0)
    hw, hh, hdp = S["hand"]
    hc = tuple(hd[i] + hv[i] * hh * 0.45 for i in range(3))
    if fist:
        r.obox(hc, (hw, hh, hdp), P["hand"], axis="z", ang=fore_ang_xy - 0, name=f"{name}hd{side}")
    return el, hc


# ------------------------------------------------------------------------------------------- bells and shards
def bell_paint(tone=BRONZE, patina=True, band="gold.3", crack=None):
    ov = []
    if band:
        ov.append(lambda f, x, y, w, h: band if f in SIDES and h >= 4 and y == h - 2 else None)
    if patina:
        ov.append(lambda f, x, y, w, h: ("cyan.1" if H(x, y, 5) % 4 == 0 else "cyan.2")
                  if f in SIDES and y >= 1 and (H(x, 2, 9) % 5 == 0) and y < 2 + H(x, 1, 3) % max(1, h - 1) else None)
    if crack:
        ov.append(lambda f, x, y, w, h: crack if f == "north" and abs(x - w // 2 - (y % 2)) == 0 and y < h - 1 else None)
    return mat(tone, *ov)


def bell(r, top, height, width, paint=None, lip=None, name="bell", hollow=None, glow_mouth=0):
    """Solid bell hanging below ``top`` (x, y, z): crown, shoulder, waist, flared lip. ``hollow``: paint of the dark
    mouth disc at the bottom (seen from below / the front when tilted). Returns the lip centre."""
    paint = paint or bell_paint()
    lip = lip or paint
    tx, ty, tz = top
    hgt = height
    tiers = [(0.18, 0.55, "crown"), (0.10, 0.75, "shoulder"), (0.42, 0.82, "waist"), (0.18, 0.95, "flare"), (0.12, 1.08, "lip")]
    y = ty
    for i, (fh, fw, nm) in enumerate(tiers):
        h = hgt * fh
        w = width * fw
        r.box((tx - w / 2, y - h, tz - w / 2), (tx + w / 2, y, tz + w / 2), lip if nm == "lip" else paint, name=f"{name}{nm}")
        y -= h
    if hollow:
        w = width * 0.85
        r.box((tx - w / 2, y - 0.1, tz - w / 2), (tx + w / 2, y + 0.4, tz + w / 2), hollow, name=f"{name}mouth", glow=glow_mouth)
    return (tx, y, tz)


def shard(r, c, size, ang=0.0, axis="z", tone=BRONZE, edge="gold.4", name="shard", glow=0):
    """Broken bell shard: a thick curved-looking plate with a bright broken edge on top."""
    sx, sy, sz = size
    p = mat(tone, lambda f, x, y, w, h: edge if f in SIDES and y == 0 else None,
            lambda f, x, y, w, h: "cyan.2" if f in SIDES and H(x, y, 11) % 7 == 0 else None)
    r.obox(c, size, p, axis=axis, ang=ang, name=name, glow=glow)


# ------------------------------------------------------------------------------------------- wing
def wing(r, root, side, flap, span, chord, bone, membrane, name="wing", fingers=3, thick=1.25):
    """Bat wing on ``side`` (-1 left / +1 right) hinged at ``root`` (x, y, z), raised ``flap`` degrees (+ up). Built in
    the wing plane (span along x, chord toward +z) and turned about z: an arm bone along the leading edge, finger
    bones running back, scalloped membrane panels between them (thickness ``thick``)."""
    rx, ry, rz = root
    with r.lean(root, -flap * side, "z"):
        x0 = rx
        x1 = rx + side * span
        lo, hi = min(x0, x1), max(x0, x1)
        r.box((lo, ry - bone / 2, rz - bone / 2), (hi, ry + bone / 2, rz + bone / 2), bone_paint(), name=f"{name}arm{side}")
        # knuckle claw at the wrist
        wx = rx + side * span * 0.62
        r.box((wx - 0.9, ry - 0.6, rz - bone / 2 - 1.6), (wx + 0.9, ry + 0.9, rz - bone / 2 + 0.2), flat("ink.2"),
              name=f"{name}claw{side}")
        prev = rx
        for i in range(fingers + 1):
            t = (i + 1) / (fingers + 1)
            fx = rx + side * span * t
            ln = chord * (1.0 - 0.18 * i) if i < fingers else chord * 0.35
            # membrane panel between the previous finger and this one, scalloped: shorter in the middle
            # panels overlap under the fingers so the membrane reads as one sheet from above (§7: no stripes);
            # the finger bones are slim ribs only a little proud of it
            a, b = min(prev, fx) - 0.5, max(prev, fx) + 0.5
            r.box((a, ry - thick / 2, rz + bone / 2 - 0.25), (b, ry + thick / 2, rz + bone / 2 + ln * 0.78), membrane,
                  name=f"{name}mem{i}{side}")
            if i < fingers:
                r.box((fx - 0.5, ry - thick / 2 - 0.2, rz), (fx + 0.5, ry + thick / 2 + 0.2, rz + ln * 0.85), bone_paint(),
                      name=f"{name}fin{i}{side}")
            prev = fx


def bone_paint(tone=None):
    tone = tone or ["ink.1", "ink.2", "ink.3", "ink.4"]
    return mat(tone, lambda f, x, y, w, h: "gold.2" if f in SIDES and H(x, y, 21) % 13 == 0 else None)


# ------------------------------------------------------------------------------------------- faces
def face_box(r, c, size, rows, key, paint, name="head", top=None, glow_eyes=None, **kw):
    """A head box with a pixel face decal on the north face; ``glow_eyes`` = [(x0, y0, x1, y1)] glowing chips placed
    just in front of the face (model units, absolute)."""
    dec = decal(rows, key, "north", top=0 if top is None else top)
    p = mat(paint, dec) if isinstance(paint, list) else paint
    r.obox(c, size, p, name=name, **kw)
    return c


# ------------------------------------------------------------------------------------------- full figure
def figure(r, S, pose, P, head=None, under=None, over=None):
    """``biped`` with richer arms: pose arm_l / arm_r may be (upper, fore) yz, ("xy", upper, fore) sideways (+ =
    outward), ("free", upper_yz, fore_xy) with fore_xy + = toward the body's middle (hand to throat / chest / two-hand
    grips; a 4th item "open" leaves the hand to the caller), or None (no arm: the caller draws it). ``over`` runs after the arms with every hand point."""
    S = dict(k.BIPED, **S)
    pts = biped(r, S, pose, P, head=head, under=under, arms=False)
    for side, key in ((-1, "arm_l"), (1, "arm_r")):
        a = pose.get(key, (0, 0))
        if a is None:
            continue
        shp = pts["sh_l" if side < 0 else "sh_r"]
        sfx = "l" if side < 0 else "r"
        if a[0] == "free":
            fa = a[2] * (-side)
            # ("free", upper, fore, "open"): no fist box - the caller draws a hand with fingers at pts["hand_*"]
            el, hc = arm2(r, shp, a[1], fa, S, P, side, name="arm", fist=not (len(a) > 3 and a[3] == "open"))
            hv = (math.sin(math.radians(_q(fa))), -math.cos(math.radians(_q(fa))), 0)
        else:
            r.obox(shp, (S["upper_w"] + 0.6, S["upper_w"] + 0.4, S["upper_w"] + 0.6), P.get("shoulder", P["upper"]),
                   name=f"shoulder{side}")
            if a[0] == "xy":
                _, ua, fa = a
                el = r.seg(shp, ua * side, S["upper"], S["upper_w"], S["upper_w"], P["upper"], plane="xy",
                           name=f"upper{side}", ext=0.25)
                hd = r.seg(el, fa * side, S["fore"], S["fore_w"], S["fore_w"], P["fore"], plane="xy",
                           name=f"fore{side}", ext=0.25)
                hv = (math.sin(math.radians(_q(fa * side))), -math.cos(math.radians(_q(fa * side))), 0)
                rot = ("z", fa * side)
            else:
                ua, fa = a
                el = r.seg(shp, ua, S["upper"], S["upper_w"], S["upper_w"], P["upper"], name=f"upper{side}", ext=0.25)
                hd = r.seg(el, fa, S["fore"], S["fore_w"], S["fore_w"], P["fore"], name=f"fore{side}", ext=0.25)
                hv = P_dir(fa)
                rot = ("x", fa)
            hw, hh, hdp = S["hand"]
            hc = tuple(hd[i] + hv[i] * hh * 0.45 for i in range(3))
            r.obox(hc, (hw, hh, hdp), P["hand"], axis=rot[0], ang=rot[1], name=f"hand{side}")
        pts["hand_" + sfx] = hc
        pts["elbow_" + sfx] = el
        pts["dir_" + sfx] = hv
    if over:
        over(r, pts)
    return pts


def held(r, hand, ang):
    """Context: local +y runs along yz angle ``ang`` from ``hand`` (weapon space; local -z is the weapon's front when
    ang = 180, i.e. held upright)."""
    return r.lean(hand, ang - 180, "x")
