#!/usr/bin/env python3
"""Remade mob bodies of the Whispering Fields (docs/modules/mob_remake.md §3.1, §6).

Every body is one complete standalone model - head with a face, body, limbs, weapon / props - drawn in
mob_remake_kit_fr (hierarchical poses, shaded painters). Variants come from the same builder with another palette.

    python3 tools/pack/art/mob_remake_fields.py            # models, atlases, items yml, content body blocks, sheets
    python3 tools/pack/art/mob_remake_fields.py --no-content
    python3 tools/pack/art/mob_remake_fields.py --only field_bandit

Writes resourcepack/models/mob_body/<id>_body{,_a,_b,_atk}.json, resourcepack/textures/item/mob_body/<id>_body.png,
resourcepack/items/mob_remake_fields.yml and resourcepack/build/previews/mob_remake/frames_fields.png.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))

import mob_remake_kit_fr as k  # noqa: E402
from mob_remake_kit_fr import (Rig, arm, edge, hstripes, lay, leg, mat, on, pts, rag, ramp, rivets, rows,  # noqa: E402,F401
                               solid, straw, vstripes, weave)

RP = ROOT / "resourcepack"
DECL = RP / "items" / "mob_remake_fields.yml"
PREV = RP / "build" / "previews" / "mob_remake"
MOBS = ROOT / "plugin" / "src" / "main" / "resources" / "content" / "mobs"
HEADER = """Remade Whispering Fields mob bodies (tools/pack/art/mob_remake_fields.py, docs/modules/mob_remake.md).
One complete model per mob: head, body, limbs and weapon in every frame. Generated - edit the script."""

WALK = ("main", "a", "b", "atk")
STRAW = ["parch.1", "parch.2", "parch.3", "parch.2", "dye_ochre.2", "parch.3"]
SKIN = ramp("skin_c", 0, 1, 2, 3)


# ============================================================================================ heads
def bandit_head(r: Rig, cx, y0, cz, skin, hair, scarf, eye="ink.1", glint="parch.5", scar=False, w=6, h=7, d=6,
                name="head", hood=None):
    """Gaunt human head: hair (or a burlap hood with an open face), deep brow shadow, two eyes with a glint,
    scarf over nose and mouth knotted behind."""
    x0, z0 = cx - w / 2, cz - d / 2
    eyes = rows({"_": {"h": hair[1], "b": skin[0], "e": eye, "g": glint, "x": "hp.1"},
                 "rows": ["hhhhhh", "hbbbbh", "bgebeg" if not scar else "bgexeg", "......"], "y": 0})
    r.box((x0, y0, z0), (x0 + w, y0 + h, z0 + d), mat(skin, lay(eyes, on(("east", "west"), lambda x, y, W, H: hair[1] if y < 2 or x >= W - 2 else None),
                                                           on("south", lambda x, y, W, H: hair[1] if y < H - 2 else None))),
          name=name)
    if hood:
        # burlap hood: a shell around the head whose front is only a frame (the face shows through), peak behind
        def hood_face(face, x, y, W, H):
            if face == "north":
                if y == 0 or x == 0 or x == W - 1 or y == 1 and x in (1, W - 2):
                    return hood[-1] if y == 0 else hood[1]
                return ""
            return None
        r.box((x0 - 0.6, y0 + 1.5, z0 - 0.6), (x0 + w + 0.6, y0 + h + 0.8, z0 + d + 0.6),
              mat(hood, lay(hood_face, vstripes(hood[0], 3, 1), hstripes(hood[1], 4))), name=f"{name}_hood")
        with r.rot("x", 22.5, (cx, y0 + h, z0 + d)):
            r.box((cx - 2, y0 + h - 1.5, z0 + d - 0.4), (cx + 2, y0 + h + 1.2, z0 + d + 3.2), mat(hood, rag(1, 1)),
                  name=f"{name}_peak")
    else:
        r.box((x0 - 0.3, y0 + h - 1.5, z0 - 0.3), (x0 + w + 0.3, y0 + h + 0.8, z0 + d + 0.3),
              mat(hair, lay(vstripes(hair[0], 2), rag(1, 1, ("north",)))), name=f"{name}_hair")
        r.box((cx - 1, y0 + h + 0.8, cz - 1), (cx + 1.5, y0 + h + 1.6, cz + 1.5), mat(hair), name=f"{name}_tuft")
    # brow ridge shadow
    r.box((x0 - 0.05, y0 + h - 2.6, z0 - 0.3), (x0 + w + 0.05, y0 + h - 2, z0 + 0.1), solid(hair[0]), name=f"{name}_brow")
    # scarf wrapped over the lower face, knot behind
    S = mat(scarf, lay(hstripes(scarf[0], 3), vstripes(scarf[1], 4, 2)))
    r.box((x0 - 0.35, y0 - 0.2, z0 - 0.5), (x0 + w + 0.35, y0 + 2.8, z0 + d + 0.35), S, name=f"{name}_scarf")
    r.box((cx - 1, y0 + 0.3, z0 + d + 0.3), (cx + 1, y0 + 2.4, z0 + d + 1.3), mat(scarf), name=f"{name}_knot")
    return x0, z0


def tails(r: Rig, cx, y, z, scarf, sway=0, name="tail"):
    with r.rot("x", 22.5 + sway, (cx, y, z)):
        r.box((cx - 1.4, y - 5, z), (cx - 0.2, y, z + 0.6), mat(scarf, rag(1, 1)), name=f"{name}_l")
    with r.rot("x", 45 + sway, (cx, y, z)):
        r.box((cx + 0.2, y - 4, z), (cx + 1.4, y, z + 0.6), mat(scarf, rag(1, 1)), name=f"{name}_r")


# ============================================================================================ weapons
def sickle_blade(steel, wood, wrap):
    """Long sickle-knife held along the forearm axis (blade below the fist at rest, forward when thrusting)."""
    def hold(r: Rig, cx, y, cz):
        r.box((cx - 0.5, y - 4.5, cz - 0.5), (cx + 0.5, y + 1.6, cz + 0.5), mat(wood, hstripes(wrap, 2)), name="w_handle")
        r.box((cx - 0.8, y - 5.2, cz - 0.9), (cx + 0.8, y - 4.4, cz + 0.9), mat(["steel.0", "steel.1", "steel.2"]), name="w_guard")
        # blade: straight spine then a forward hook (the edge faces front)
        r.box((cx - 0.25, y - 10.5, cz - 0.4), (cx + 0.25, y - 5.2, cz + 0.8), mat(steel, edge(steel[-1], ("north",), top=False, bottom=False)),
              name="w_blade")
        r.box((cx - 0.25, y - 12, cz - 2.6), (cx + 0.25, y - 10.5, cz + 0.8), mat(steel), name="w_hook")
        r.box((cx - 0.25, y - 11.2, cz - 3.6), (cx + 0.25, y - 9.6, cz - 2.6), mat(steel, top=steel[-1]), name="w_tip")
    return hold


# ============================================================================================ field_bandit
BANDIT = {"skin": SKIN, "hair": ramp("hair_brown", 0, 1, 2, 3), "scarf": ramp("hp", 0, 1, 2),
          "vest": ramp("leather", 0, 1, 2, 3), "shirt": ramp("dye_linen", 0, 1, 2), "pants": ramp("dye_ochre", 0, 1, 2),
          "wrap": ramp("parch", 1, 2, 3), "boot": ramp("leather", 0, 1, 2), "straw": STRAW,
          "steel": ramp("steel", 0, 1, 2, 3), "wood": ramp("wood", 0, 1, 2), "rope": "parch.3",
          "hood": ["leather.1", "dye_ochre.1", "dye_ochre.2", "parch.2"]}


def thatch(refs, dark, binding):
    """Thatch panel: vertical strands (shadow / mid / sunlit every 3 texels), a cord binding on row 1, tufted
    ragged bottom (longer and shorter strand ends)."""
    def f(face, x, y, w, h):
        if face == "up":
            return refs[2] if x % 2 else refs[1]
        if face == "down":
            return dark
        if y >= h - 1 and x % 3 == 0 or y >= h - 2 and x % 5 == 2:
            return ""
        if y == 1 and h >= 4:
            return binding
        if y == 0:
            return refs[2]
        col = (refs[0], refs[1], refs[2])[(x + (y // 4)) % 3]
        if y >= h - 2:
            return refs[0] if col == refs[1] else col
        return col
    return f


def mino(r: Rig, cx, top, cz, d, tiers, refs, dark, binding="leather.1", name="mino", flare=22.5):
    """Straw rain-cape (mino): overlapping thatch tiers, each wider and lower, side panels flared out, open front.
    tiers: [(width, height, back thickness, front opening from the front face)]."""
    y = top
    p = mat([dark] + refs[:3], thatch(refs, dark, binding))
    for i, (tw, th, tb, fo) in enumerate(tiers):
        x0, x1 = cx - tw / 2, cx + tw / 2
        zf, zb = cz - d / 2 + fo, cz + d / 2
        r.box((x0, y - th, zb - 0.3), (x1, y, zb + tb), p, name=f"{name}{i}_back")
        with r.rot("z", -flare, (x0 + 1, y, cz)):
            r.box((x0, y - th, zf), (x0 + 1.2, y, zb), p, name=f"{name}{i}_side_l")
        with r.rot("z", flare, (x1 - 1, y, cz)):
            r.box((x1 - 1.2, y - th, zf), (x1, y, zb), p, name=f"{name}{i}_side_r")
        y -= th * 0.7
    # collar knot on the chest
    r.box((cx - 3.5, top - 1.4, cz - d / 2 - 0.3), (cx + 3.5, top, cz + d / 2 + 0.3), mat([dark] + refs[:3]), name=f"{name}_collar")


def field_bandit(ident="field_bandit", c=BANDIT, note=None):
    r = Rig(f"{ident}_body", note or f"{ident}: lean highwayman in a straw rain-cape, red half-face scarf, sickle-knife",
            tex=128)
    skin, vest, pants = c["skin"], c["vest"], c["pants"]
    wrapped = mat(c["wrap"], hstripes(c["wrap"][0], 2))
    boot = mat(c["boot"], top=c["boot"][1])
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        drop = -2.5 if atk else 0
        # legs: puttee-wrapped shins, cloth thighs, long boots
        if atk:
            with r.move((0, 0, 3)):
                leg(r, 5.2, 7.6, 6.8, 9.2, 12.5, 6.5, 45, -45, mat(pants), wrapped, boot, name="leg_l")
                leg(r, 8.4, 10.8, 6.8, 9.2, 12.5, 6.5, -45, 0, mat(pants), wrapped, boot, name="leg_r")
        else:
            leg(r, 5.2, 7.6, 6.8, 9.2, 12.5, 6.5, sw, -22.5 if sw < 0 else 0, mat(pants), wrapped, boot, name="leg_l")
            leg(r, 8.4, 10.8, 6.8, 9.2, 12.5, 6.5, -sw, -22.5 if sw > 0 else 0, mat(pants), wrapped, boot, name="leg_r")
        with r.move((0, drop - 1, 3 if atk else 0)), r.rot("x", -22.5 if atk else 0, (8, 13, 8)):
            # pelvis + rope belt with a pouch
            r.box((4.8, 12, 6.2), (11.2, 15, 9.8), mat(pants, vstripes(pants[0], 3)), name="pelvis")
            r.box((4.6, 14, 6), (11.4, 15, 10), mat(["parch.1", "parch.2", "parch.3"], vstripes("parch.1", 2)), name="belt")
            r.box((9.6, 12.2, 5.4), (11.2, 14.2, 6.4), mat(c["vest"]), name="pouch")
            # chest: linen shirt under a laced leather vest, slight hunch
            with r.rot("x", 0, (8, 15, 8)):
                r.box((4.6, 15, 6.2), (11.4, 23.5, 9.8), mat(c["shirt"]), name="shirt")
                r.box((4.4, 16, 5.9), (7.4, 23.4, 10.1), mat(vest, lay(rivets(vest[3], 3, 3, 1, 1, ("north",)), vstripes(vest[1], 3))),
                      name="vest_l")
                r.box((8.6, 16, 5.9), (11.6, 23.4, 10.1), mat(vest, lay(rivets(vest[3], 3, 3, 1, 1, ("north",)), vstripes(vest[1], 3))),
                      name="vest_r")
                r.box((4.4, 16, 9.0), (11.6, 23.4, 10.1), mat(vest, hstripes(vest[1], 3)), name="vest_back")
                # straw cape over the shoulders and back
                mino(r, 8, 23.6, 8, 4.4, [(9.5, 5, 1.0, 1.0), (10.5, 5.5, 1.2, 2.2), (10, 6.5, 1.4, 3.0)], c["straw"], "parch.0", flare=0 if atk else 22.5)
                # head (bowed a little when lunging so it still looks forward)
                with r.rot("x", 22.5 if atk else 0, (8, 24, 8)):
                    r.box((7, 23.4, 7), (9, 25, 9), mat(skin), name="neck")
                    bandit_head(r, 8, 24.6, 7.6, skin, c["hair"], c["scarf"], hood=c.get("hood"))
                    tails(r, 8, 27, 10.9, c["scarf"], sway=sw / 2 if not atk else 20)
                # arms: left free, right holds the sickle-knife
                lsw, rsw = (-sw, sw) if not atk else (-45, 112.5)
                arm(r, 2.6, 4.6, 7, 9, 23.5, 18, 13.5, lsw, 22.5 if not atk else 45, mat(c["shirt"]), mat(skin),
                    mat(skin), 2, name="arm_l", cuff=mat(c["wrap"]))
                arm(r, 11.4, 13.4, 7, 9, 23.5, 18, 13.5, rsw, 22.5 if not atk else 0, mat(c["shirt"]), mat(skin),
                    mat(skin), 2, name="arm_r", cuff=mat(c["wrap"]), hold=sickle_blade(c["steel"], c["wood"], "leather.1"))
    k.ground(r)
    return r


# ============================================================================================ field_bandit_archer
ARCHER = {"skin": ramp("skin_b", 0, 1, 2, 3), "hair": ramp("hair_auburn", 0, 1, 2, 3), "scarf": ramp("hp", 0, 1, 2),
          "jerkin": ramp("leather", 0, 1, 2, 3), "shirt": ramp("dye_moss", 0, 1, 2, 3), "pants": ramp("dye_linen", 0, 1, 2),
          "wrap": ramp("parch", 1, 2, 3), "boot": ramp("leather", 0, 1, 2), "straw": STRAW,
          "wood": ramp("wood", 0, 1, 2, 3), "steel": ramp("steel", 0, 1, 2, 3)}


def straw_hat(r: Rig, cx, y, cz, brim, refs, band, name="hat", droop=True):
    """Wide straw hat: woven brim (rings of light / dark straw, frayed rim), tall crown with a red band."""
    def brim_p(face, x, y_, w, h):
        if face in ("up", "down"):
            d = min(x, y_, w - 1 - x, h - 1 - y_)
            if d == 0 and (x + y_) % 3 == 0:
                return ""
            ring = d % 2
            return (refs[2] if ring else refs[1]) if face == "up" else refs[0]
        return refs[1]
    r.box((cx - brim / 2, y, cz - brim / 2), (cx + brim / 2, y + 0.8, cz + brim / 2), brim_p, name=f"{name}_brim")
    if droop:  # front and back rims bent down a little
        r.box((cx - brim / 2 + 1, y - 0.8, cz - brim / 2), (cx + brim / 2 - 1, y, cz - brim / 2 + 0.8), mat(refs[:3]),
              name=f"{name}_rim_f")
        r.box((cx - brim / 2 + 1, y - 0.8, cz + brim / 2 - 0.8), (cx + brim / 2 - 1, y, cz + brim / 2), mat(refs[:3]),
              name=f"{name}_rim_b")
    r.box((cx - 3, y + 0.8, cz - 3), (cx + 3, y + 3.6, cz + 3), mat(refs[:3], lay(hstripes(refs[0], 2), vstripes(refs[2], 3, 1))),
          name=f"{name}_crown")
    r.box((cx - 3.2, y + 0.8, cz - 3.2), (cx + 3.2, y + 1.8, cz + 3.2), mat(band), name=f"{name}_band")
    r.box((cx - 2.5, y + 3.6, cz - 2.5), (cx + 2.5, y + 4.1, cz + 2.5), mat(refs[1:4]), name=f"{name}_top")


def crossbow(c, aim=False):
    """Crossbow gripped by the right fist: stock along the forearm (butt toward the elbow), prod and bolt ahead."""
    wood, steel = c["wood"], c["steel"]

    def hold(r: Rig, cx, y, cz):
        sx = 8.0  # stock on the body centre line
        r.box((cx - 1.2, y - 1.0, cz - 0.9), (cx + 0.6, y + 1.0, cz + 0.9), mat(c["skin"]), name="xb_grip_hand")
        r.box((sx - 0.8, y - 7, cz - 0.9), (sx + 0.8, y + 5.5, cz + 0.6), mat(wood, hstripes(wood[1], 3)), name="xb_stock")
        r.box((sx - 1.0, y + 3.5, cz - 1.0), (sx + 1.0, y + 6.5, cz + 1.4), mat(wood), name="xb_butt")
        r.box((sx - 0.5, y - 1, cz + 0.6), (sx + 0.5, y + 1, cz + 1.8), mat(steel), name="xb_trigger")
        # prod: two swept arms, steel tips, string back to the latch
        for side, sgn in (("l", -1), ("r", 1)):
            x0, x1 = (sx - 6.5, sx) if sgn < 0 else (sx, sx + 6.5)
            with r.rot("z", 0, (sx, y - 6, cz)), r.rot("x", 0, (sx, y, cz)):
                with r.rot("y", 0, (sx, y - 6, cz)):
                    r.box((x0, y - 6.8, cz - 0.9), (x1, y - 5.8, cz + 0.2), mat(wood[1:]), name=f"xb_prod_{side}")
            tip = sx + sgn * 6.5
            r.box((tip - 0.6, y - 7.2, cz - 1.1), (tip + 0.6, y - 5.4, cz + 0.4), mat(steel), name=f"xb_tip_{side}")
            r.box((min(tip, sx) , y - 5.6, cz - 0.2), (max(tip, sx), y - 5.3, cz + 0.1), solid("parch.4"),
                  name=f"xb_string_{side}")
        r.box((sx - 0.3, y - 8.5, cz - 1.4), (sx + 0.3, y - 1.5, cz - 0.8), mat(["wood.2", "wood.3", "parch.4"]), name="xb_bolt")
        r.box((sx - 0.5, y - 9.4, cz - 1.6), (sx + 0.5, y - 8.4, cz - 0.6), mat(steel), name="xb_bolthead")
    return hold


def left_palm(c):
    def hold(r: Rig, cx, y, cz):
        r.box((cx, y - 2.2, cz - 0.9), (cx + 3.6, y - 0.4, cz + 0.9), mat(c["skin"]), name="palm_l")
    return hold


def sheaf_quiver(r: Rig, x, y, z, c, name="quiver"):
    """Bolts bundled like a wheat sheaf: straw-wrapped body tied twice, fletchings fanning out on top."""
    with r.rot("z", -22.5, (x, y, z)):
        r.box((x - 1.6, y - 8, z - 1.4), (x + 1.6, y, z + 1.4), mat(c["straw"][:4], straw(c["straw"])), name=f"{name}_body")
        for i, yy in enumerate((y - 2, y - 6)):
            r.box((x - 1.8, yy - 0.7, z - 1.6), (x + 1.8, yy, z + 1.6), mat(["leather.0", "leather.1", "leather.2"]),
                  name=f"{name}_tie{i}")
        for i, dx in enumerate((-1.0, 0.0, 1.0)):
            r.box((x + dx - 0.25, y, z - 0.25 + 0.3 * i), (x + dx + 0.25, y + 3, z + 0.25 + 0.3 * i),
                  solid("wood.3"), name=f"{name}_shaft{i}")
            r.box((x + dx - 0.5, y + 2, z - 0.6 + 0.3 * i), (x + dx + 0.5, y + 3.6, z + 0.6 + 0.3 * i),
                  mat(["hp.0", "hp.1", "parch.4"]), name=f"{name}_fletch{i}")


def field_bandit_archer(ident="field_bandit_archer", c=ARCHER):
    r = Rig(f"{ident}_body", f"{ident}: squat crossbowman, wide straw hat, sheaf quiver, kneels to aim", tex=128)
    skin, pants = c["skin"], c["pants"]
    wrapped = mat(c["wrap"], hstripes(c["wrap"][0], 2))
    boot = mat(c["boot"], top=c["boot"][1])
    jer = mat(c["jerkin"], lay(rivets("gold.2", 4, 3, 1, 1, ("north",)), hstripes(c["jerkin"][1], 3)))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        if atk:  # kneel: right knee on the ground, left foot planted forward
            leg(r, 5.2, 7.8, 6.6, 9.4, 6.5, 0.5, 90, -90, mat(pants), wrapped, boot, name="leg_l", toe=1.6)
            with r.move((0, -6, 0)):
                leg(r, 8.2, 10.8, 6.6, 9.4, 12.5, 6.5, 0, -90, mat(pants), wrapped, boot, name="leg_r", toe=1.6)
        else:
            leg(r, 5.2, 7.8, 6.6, 9.4, 12, 6, sw, -22.5 if sw < 0 else 0, mat(pants), wrapped, boot, name="leg_l", toe=1.6)
            leg(r, 8.2, 10.8, 6.6, 9.4, 12, 6, -sw, -22.5 if sw > 0 else 0, mat(pants), wrapped, boot, name="leg_r", toe=1.6)
        with r.move((0, -6 if atk else 0, 0)):
            r.box((4.6, 11, 6), (11.4, 14, 10), mat(pants, vstripes(pants[0], 3)), name="pelvis")
            r.box((4.4, 13.5, 5.8), (11.6, 14.5, 10.2), mat(["leather.0", "leather.1", "leather.2"]), name="belt")
            r.box((4.2, 14, 5.6), (11.8, 21.5, 10.4), jer, name="jerkin")
            r.box((4.6, 21.5, 6), (11.4, 22.5, 10), mat(c["shirt"]), name="collar")
            r.box((3.8, 10.5, 5.4), (12.2, 14.5, 10.6), mat(c["jerkin"], rag(1, 1)), name="skirt")
            sheaf_quiver(r, 10, 22, 11.4, c)
            with r.rot("x", 0, (8, 22, 8)):
                r.box((7, 21.5, 7), (9, 23, 9), mat(skin), name="neck")
                bandit_head(r, 8, 22.8, 7.8, skin, c["hair"], c["scarf"], w=6, h=6, d=6)
                straw_hat(r, 8, 27.4, 7.8, 15, c["straw"], ramp("hp", 0, 1, 2))
            sa, be = (90, 0) if atk else (0, 90)
            arm(r, 2.6, 4.4, 7, 9, 21.5, 16.5, 12, sa, be, mat(c["shirt"]), mat(c["shirt"]), mat(skin), 2,
                name="arm_l", cuff=mat(c["jerkin"]), hold=left_palm(c))
            arm(r, 11.6, 13.4, 7, 9, 21.5, 16.5, 12, sa, be, mat(c["shirt"]), mat(c["shirt"]), mat(skin), 2,
                name="arm_r", cuff=mat(c["jerkin"]), hold=crossbow(c, atk))
    k.ground(r)
    return r


# ============================================================================================ breeze_hawk
HAWK = {"back": ["leather.0", "leather.1", "parch.1", "parch.2"], "belly": ["parch.2", "parch.3", "parch.4", "parch.5"],
        "bar": "leather.1", "beak": ["ink.2", "steel.1", "parch.3"], "eye": "gold.4", "pupil": "ink.0",
        "talon": ["ink.1", "dye_ochre.2", "gold.3"], "tip": ["ink.2", "leather.0", "leather.1"]}


def breeze_hawk(ident="breeze_hawk", c=HAWK):
    """Big field hawk, final size (part scale 1.43 x 0.7): thick body, hooked beak, golden eyes, broad wings whose
    primaries are hollow pipe-quills (open slots between them), fanned barred tail; dive folds the wings."""
    r = Rig(f"{ident}_body", f"{ident}: big field hawk, pipe-quill primaries with slots, barred fan tail, dive pose",
            tex=128)
    back = mat(c["back"], lay(on("up", lambda x, y, w, h: c["bar"] if y % 3 == 2 else None)), bottom=c["belly"][1])
    belly = mat(c["belly"], on(SIDES_ + ("down",), lambda x, y, w, h: c["bar"] if (y % 3 == 1 and x % 2 == 0) else None))
    covert = mat(c["back"], lay(on("up", lambda x, y, w, h: c["bar"] if (x + y) % 4 == 0 else None),
                                on("down", lambda x, y, w, h: c["belly"][2] if x % 2 else c["belly"][1])))
    quill = mat(c["tip"] + ["parch.2"], lay(on("up", lambda x, y, w, h: "parch.1" if y % 3 == 0 else None),
                                            on("down", lambda x, y, w, h: c["belly"][1] if y % 3 else c["bar"])))
    frames = {"main": (0, 0), "up": (22.5, 22.5), "down": (-22.5, -22.5), "atk": (0, 0)}
    for fr, (w1, w2) in frames.items():
        r.frame(fr)
        dive = fr == "atk"
        Y = 9  # body axis height
        with r.rot("x", 22.5 if dive else 0, (8, Y, 8)):
            # body: chest, back, belly
            r.box((5, Y - 3, 2), (11, Y + 3, 13), back, name="body")
            r.box((5.4, Y - 3.6, 3), (10.6, Y - 0.5, 11), belly, name="breast")
            # head: rounded skull, brow shelf, hooked beak, eyes on the sides + front
            eyes = rows({"_": {"e": c["eye"], "p": c["pupil"], "b": "leather.0"}, "rows": ["b....b", "ep..pe"], "y": 1})
            r.box((5.5, Y - 1.5, -2.5), (10.5, Y + 3.5, 2.5), mat(c["back"], lay(eyes, on(("east", "west"), lambda x, y, w, h:
                  c["pupil"] if (x, y) == (1, 2) else c["eye"] if (x, y) in ((1, 1), (2, 2), (0, 2)) else None))),
                  name="head")
            r.box((5.3, Y + 2.2, -2.8), (10.7, Y + 3.0, 0.5), solid("leather.0"), name="brow")
            r.box((6.8, Y - 0.5, -4.5), (9.2, Y + 1.8, -2.5), mat(c["beak"]), name="beak")
            r.box((7.1, Y - 1.8, -5.2), (8.9, Y + 0.2, -3.8), mat(c["beak"][:2] + ["ink.3"]), name="beak_hook")
            r.box((5.6, Y - 1.6, -1.4), (10.4, Y - 0.6, 1.5), solid(c["belly"][3]), name="throat")
            # tail fan: three barred feathers spreading
            for i, ang in enumerate((-22.5, 0, 22.5)):
                with r.rot("y", ang, (8, Y, 13)):
                    r.box((6.6, Y - 0.4, 12.5), (9.4, Y + 0.6, 20), mat(c["tip"] + ["parch.2"], on(("up", "down"), lambda x, y, w, h:
                          c["bar"] if y % 3 == 2 else ("parch.2" if x == 1 else None))), name=f"tail{i}")
            # talons: tucked under in flight, thrust forward in the dive
            for side, x in (("l", 6), ("r", 9)):
                with r.rot("x", 90 if dive else 22.5, (x + 0.5, Y - 3, 9)):
                    r.box((x - 0.2, Y - 6, 8.4), (x + 1.2, Y - 3, 9.6), mat(c["talon"]), name=f"shank_{side}")
                    r.box((x - 0.5, Y - 7, 7.4), (x + 1.5, Y - 6, 9.8), mat(c["talon"]), name=f"foot_{side}")
                    r.box((x - 0.4, Y - 7.8, 7.0), (x + 1.4, Y - 7.0, 7.8), solid("ink.1"), name=f"claw_{side}")
            # wings: inner arm + outer hand with five hollow pipe quills and open slots between them
            for side, sgn in (("l", -1), ("r", 1)):
                xr = 5 if sgn < 0 else 11
                fold = dive
                w_in = (-45 if sgn < 0 else 45) if fold else (-w1 if sgn < 0 else w1)
                with r.rot("z", w_in * (1 if not fold else 1), (xr, Y + 1, 6)):
                    if fold:
                        # folded: wing laid back along the body flank
                        with r.rot("y", -sgn * 0, (xr, Y + 1, 6)):
                            x0, x1 = (xr - 2, xr) if sgn < 0 else (xr, xr + 2)
                            r.box((x0, Y - 1, 3), (x1, Y + 3, 16), covert, name=f"wing_in_{side}")
                            r.box((x0 + 0.3 * sgn, Y - 0.5, 14), (x1 + 0.3 * sgn, Y + 2.5, 22), quill, name=f"wing_out_{side}")
                        continue
                    x0, x1 = (xr - 8, xr) if sgn < 0 else (xr, xr + 8)
                    r.box((x0, Y, 3.5), (x1, Y + 1.6, 11.5), covert, name=f"wing_in_{side}")
                    xe = x0 if sgn < 0 else x1
                    with r.rot("z", -w2 if sgn < 0 else w2, (xe, Y + 0.8, 6)):
                        hx0, hx1 = (xe - 6, xe) if sgn < 0 else (xe, xe + 6)
                        r.box((hx0, Y + 0.1, 3.5), (hx1, Y + 1.3, 10.5), covert, name=f"wing_mid_{side}")
                        tip = hx0 if sgn < 0 else hx1
                        for i in range(5):  # pipe quills fanning back, slots between
                            z0 = 3.5 + i * 1.6
                            ln = 6.5 - abs(i - 1) * 0.7
                            qx0, qx1 = (tip - ln, tip + 0.5) if sgn < 0 else (tip - 0.5, tip + ln)
                            r.box((qx0, Y + 0.3, z0), (qx1, Y + 1.1, z0 + 1.0), quill, name=f"quill{i}_{side}")
    k.ground(r, floating=True)
    return r


SIDES_ = ("north", "south", "east", "west")


# ============================================================================================ song_boar
BOAR = {"hide": ["leather.0", "leather.1", "leather.2", "leather.3"], "bristle": "hair_brown.0",
        "belly": ["leather.1", "parch.1", "parch.2"], "snout": ["cloth.1", "cloth.2", "cloth.3"],
        "sac": ["cloth.2", "cloth.3", "parch.4", "parch.5"], "reed": ["dye_ochre.1", "dye_ochre.2", "parch.3", "parch.4"],
        "reed_tip": "leather.1", "tusk": ["parch.3", "parch.4", "parch.5"], "hole": "ink.1", "hoof": ["ink.1", "ink.2", "ink.3"],
        "eye": "ink.0", "glint": "parch.5", "trim": None}


def song_boar(ident="song_boar", c=BOAR, king=False):
    """Low, long reed-bed boar: humped shoulders, short legs, long tapering snout, a throat sac that swells
    (the 'song'), reed crest down the back, pipe tusks with holes. Attack: head down, tusks forward, sac full."""
    r = Rig(f"{ident}_body", f"{ident}: low long reed-bed boar, swelling throat sac, reed crest, pipe tusks", tex=128)
    hide = mat(c["hide"], lay(on(SIDES_, lambda x, y, w, h: c["hide"][1] if (x % 4 == 1 and 0 < y < h - 2 and y % 3 != 2) else None),
                              on("up", lambda x, y, w, h: c["hide"][2] if (x + y) % 4 == 0 else None)),
               bottom=c["belly"][1])
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": -22.5}[fr]
        hoof = mat(c["hoof"])
        legs = [(4.0, 7.0, 0.5, 3.5, 7, 3.5, 1, hide, mat(c["hide"][:3]), hoof, 0),
                (9.0, 12.0, 0.5, 3.5, 7, 3.5, -1, hide, mat(c["hide"][:3]), hoof, 0),
                (4.2, 7.2, 14, 17, 7, 3.5, -1, hide, mat(c["hide"][:3]), hoof, 22.5 if atk else 0),
                (8.8, 11.8, 14, 17, 7, 3.5, 1, hide, mat(c["hide"][:3]), hoof, 22.5 if atk else 0)]
        k.quad_legs(r, legs, sw if not atk else 0)
        # body: humped shoulders, long barrel, tucked rump
        r.box((3.2, 6, -1), (12.8, 15, 7), hide, name="shoulders")
        r.box((3.6, 5.5, 6), (12.4, 13.5, 16), hide, name="barrel")
        r.box((4.2, 6, 15.5), (11.8, 12.5, 18.5), hide, name="rump")
        r.box((7.4, 10, 18.4), (8.6, 11, 21), mat(c["hide"][:3]), name="tail")
        r.box((7.0, 8.5, 20.5), (9.0, 10.5, 21.5), solid(c["bristle"]), name="tail_tuft")
        # reed crest standing on the spine (tall at the hump, shorter to the rump)
        for i, (z, hgt) in enumerate(((-0.5, 9), (1.5, 11), (3.5, 10), (5.5, 8), (8, 6.5), (10.5, 5), (13, 4))):
            x = 7.4 if i % 2 else 8.0
            ang = -22.5 if i % 3 == 0 else (22.5 if i % 3 == 1 else 0)
            base = 15 if z < 7 else 13.5
            if king:
                hgt *= 1.6
            with r.rot("x", 22.5, (x + 0.4, base, z)), r.rot("z", ang * 0.0, (x + 0.4, base, z)):
                r.box((x, base - 1, z), (x + 0.9, base + hgt, z + 0.9), mat(c["reed"], hstripes(c["reed"][0], 4)), name=f"reed{i}")
                r.box((x - 0.2, base + hgt - 2, z - 0.4), (x + 1.1, base + hgt, z + 1.3), mat([c["reed_tip"], "leather.2", "parch.2"]),
                      name=f"reed_tip{i}")
        # head: long tapering skull + snout disc, floppy ears, small eyes
        with r.rot("x", 22.5 if atk else 0, (8, 11, 0)):
            eye = pts({(1, 1): c["eye"], (0, 1): c["glint"]}, ("east",))
            eye2 = pts({(-2, 1): c["eye"], (-1, 1): c["glint"]}, ("west",))
            r.box((4.4, 6.5, -6), (11.6, 13.5, 0.5), mat(c["hide"], lay(eye, eye2, vstripes(c["bristle"], 3, 2))), name="skull")
            r.box((5.4, 6.8, -10.5), (10.6, 11.5, -5.5), mat(c["hide"]), name="muzzle")
            snout = rows({"_": {"o": c["hole"], "s": c["snout"][1]}, "rows": ["....", ".o.o"], "y": 1})
            r.box((5.6, 7.0, -12), (10.4, 11.4, -10.4), mat(c["snout"], snout), name="snout")
            r.box((4.2, 12, -3.5), (6.2, 14.5, -1.5), mat(c["hide"], rag(1, 1)), name="ear_l")
            r.box((9.8, 12, -3.5), (11.8, 14.5, -1.5), mat(c["hide"], rag(1, 1)), name="ear_r")
            with r.rot("x", -22.5, (5, 13, -2.5)):
                r.box((3.4, 13.5, -3.2), (5.4, 15.5, -1.8), mat(c["hide"]), name="ear_tip_l")
            with r.rot("x", -22.5, (11, 13, -2.5)):
                r.box((10.6, 13.5, -3.2), (12.6, 15.5, -1.8), mat(c["hide"]), name="ear_tip_r")
            # pipe tusks: hollow ivory tubes curving up out of the jaw, three dark holes each
            tusk = mat(c["tusk"], on(SIDES_, lambda x, y, w, h: c["hole"] if (x == 0 and y in (1, 3)) else None))
            for side, x in (("l", 4.6), ("r", 10.2)):
                r.box((x, 6.5, -9.8), (x + 1.2, 8.0, -8.6), mat(c["tusk"]), name=f"tusk_root_{side}")
                with r.rot("x", 22.5 if not atk else 67.5, (x + 0.6, 7.5, -9.2)):
                    r.box((x, 7.5, -9.8), (x + 1.2, 12.5, -8.6), tusk, name=f"tusk_{side}")
                    if c.get("trim"):
                        r.box((x - 0.15, 11.5, -9.95), (x + 1.35, 12.6, -8.45), solid(c["trim"]), name=f"tusk_ring_{side}")
            # throat sac: swells for the song / charge
            sz = 1.6 if atk else 0.0
            r.box((5.0, 3.8 - sz * 0.6, -7.5 - sz * 0.5), (11.0, 7.2, -1.0 + sz * 0.3),
                  mat(c["sac"], on(SIDES_, lambda x, y, w, h: c["sac"][0] if (x + y) % 4 == 0 else None)), name="sac")
            if king:
                king_face(r, c)
    k.ground(r)
    return r


def king_face(r, c):
    """Reed king extras on the head: hanging moss beard and a crown of pipe reeds (holes, varied heights)."""
    for i, (x, ln) in enumerate(((5.6, 6), (7.0, 8), (8.4, 7.5), (9.8, 5.5))):
        r.box((x, 6.6 - ln, -8.5), (x + 1.4, 7.0, -6.5), mat(c["moss"], rag(1, 1)), name=f"beard{i}")
    for i, (x, z, h) in enumerate(((4.8, -4.5, 7), (6.4, -5, 9.5), (8.0, -5.2, 11), (9.6, -5, 9), (11.0, -4.5, 6.5),
                                   (5.6, -1.5, 8), (10.4, -1.5, 8))):
        r.box((x - 0.6, 13.3, z - 0.6), (x + 0.6, 13.3 + h, z + 0.6),
              mat(c["reed"], on(SIDES_, lambda X, Y, W, H: c["hole"] if Y % 3 == 1 and X == 0 else None)), name=f"crown{i}")
    r.box((4.4, 13.0, -6.0), (11.6, 14.0, -0.5), mat(["leather.0", "leather.1", "leather.2"]), name="crown_band")
    r.box((10.6, 7.0, -10.2), (11.6, 9.0, -9.0), solid(c["accent"]), name="tusk_knot")


# ============================================================================================ reed_wisp
WISP = {"reed": ["dye_ochre.1", "dye_ochre.2", "parch.2", "parch.3"], "reed_dark": "leather.1",
        "leaf": ["dye_moss.1", "dye_moss.2", "dye_moss.3", "xp.3"], "core": ["lightning.0", "lightning.1", "lightning.2"],
        "cord": ["leather.0", "leather.1", "leather.2"], "eye": "ink.1", "hole": "ink.1"}


def reed_wisp(ident="reed_wisp", c=WISP):
    """Floating cage of bowed reed stalks bound top and bottom, a lightning seed with a face glowing inside, two
    hollow reed-pipe arms with holes, leaf tassels trailing below. Cast: stalks splay open, pipes lift, sparks."""
    r = Rig(f"{ident}_body", f"{ident}: bowed reed cage around a glowing lightning seed with a face, reed-pipe arms",
            tex=128)
    reed = mat(c["reed"], hstripes(c["reed"][0], 4))
    pipe = mat(c["reed"], on(SIDES_, lambda x, y, w, h: c["hole"] if (y % 3 == 1 and x == w // 2) else None))
    leaf = mat(c["leaf"], rag(1, 1))
    core_face = rows({"_": {"e": c["eye"], "m": "lightning.0"}, "rows": ["e..e", "....", ".mm."], "y": 1})
    for fr in ("main", "b", "atk"):
        r.frame(fr)
        cast = fr == "atk"
        sway = 22.5 if fr == "b" else 0
        Y0, Y1 = 4, 19  # cage bottom / top
        # glowing seed with a face, held in the middle
        cs = 0.6 if cast else 0
        r.box((6 - cs, 9 - cs, 6 - cs), (10 + cs, 14 + cs, 10 + cs), mat(c["core"], core_face), name="core", glow=15)
        r.box((6.6, 14 + cs, 6.6), (9.4, 15 + cs, 9.4), mat(c["core"]), name="core_tip", glow=15)
        # four bowed stalks (lower / middle / upper) on the cardinal sides, four straight on the diagonals
        bow = 45 if cast else 22.5
        for i, (dx, dz) in enumerate(((0, -1), (1, 0), (0, 1), (-1, 0))):
            axis = "x" if dx == 0 else "z"
            sgn = (dz if dx == 0 else -dx)
            bx, bz = 8 + dx * 3.5, 8 + dz * 3.5
            with r.rot(axis, -bow * sgn if axis == "x" else bow * sgn, (bx, Y0, bz)):
                r.box((bx - 0.5, Y0, bz - 0.5), (bx + 0.5, Y0 + 5.5, bz + 0.5), reed, name=f"stalk{i}_lo")
            mx, mz = 8 + dx * (3.5 + (2.1 if not cast else 3.9)), 8 + dz * (3.5 + (2.1 if not cast else 3.9))
            r.box((mx - 0.5, Y0 + 5, mz - 0.5), (mx + 0.5, Y0 + 10, mz + 0.5), reed, name=f"stalk{i}_mid")
            with r.rot(axis, bow * sgn if axis == "x" else -bow * sgn, (bx, Y1, bz)):
                r.box((bx - 0.5, Y1 - 5.5, bz - 0.5), (bx + 0.5, Y1 + (2.5 if cast else 0), bz + 0.5), reed, name=f"stalk{i}_hi")
        for i, (dx, dz) in enumerate(((1, 1), (1, -1), (-1, 1), (-1, -1))):
            x, z = 8 + dx * 3.2, 8 + dz * 3.2
            r.box((x - 0.4, Y0 + 1, z - 0.4), (x + 0.4, Y1 - 1, z + 0.4), mat(["leather.1"] + c["reed"][:3]), name=f"rib{i}")
        # bindings and the leafy top knot
        r.box((5.2, Y0 - 1, 5.2), (10.8, Y0 + 0.6, 10.8), mat(c["cord"], vstripes(c["cord"][0], 2)), name="bind_lo")
        r.box((5.2, Y1 - 0.6, 5.2), (10.8, Y1 + 1, 10.8), mat(c["cord"], vstripes(c["cord"][0], 2)), name="bind_hi")
        for i, (ang, ax) in enumerate(((-22.5, "z"), (22.5, "z"), (-22.5, "x"), (22.5, "x"))):
            with r.rot(ax, ang * (2 if cast else 1), (8, Y1 + 1, 8)):
                r.box((7.4, Y1 + 1, 7.4), (8.6, Y1 + 7 - i % 2, 8.6), leaf, name=f"top_leaf{i}")
        # reed-pipe arms bound to the cage sides
        for side, sgn in (("l", -1), ("r", 1)):
            px = 8 + sgn * 6.2
            lift = (67.5 if cast else 22.5) * -sgn
            with r.rot("x", sway * sgn, (px, 15, 8)), r.rot("z", lift * -1, (px, 15, 8)):
                r.box((px - 0.8, 6.5, 7.2), (px + 0.8, 15.5, 8.8), pipe, name=f"pipe_{side}")
                r.box((px - 1.0, 14.5, 7.0), (px + 1.0, 15.7, 9.0), mat(c["cord"]), name=f"pipe_bind_{side}")
                r.box((px - 0.6, 3.5, 7.6), (px + 0.6, 6.5, 8.4), leaf, name=f"pipe_tassel_{side}")
        # leaf tails trailing under the cage
        for i, (x, ln) in enumerate(((7, 4.5), (9, 3.5))):
            with r.rot("x", 22.5 + (sway if i else -sway) * 0.0 + (22.5 if fr == "b" and i else 0), (x + 0.5, Y0 - 1, 8)):
                r.box((x, Y0 - 1 - ln, 7.6), (x + 1, Y0 - 1, 8.4), leaf, name=f"tail{i}")
        if cast:  # sparks around the seed
            for i, (x, y, z) in enumerate(((3, 16, 6), (13, 12, 10), (5, 6, 11), (11, 18, 5))):
                r.box((x, y, z), (x + 0.8, y + 0.8, z + 0.8), mat(c["core"]), name=f"spark{i}", glow=15)
    k.ground(r, floating=True)
    return r


# ============================================================================================ scarecrow_sentinel
CROW = {"sack": ["parch.0", "parch.1", "parch.2", "parch.3"], "stitch": "ink.2", "patch": ["cloth.0", "cloth.1", "cloth.2"],
        "patch2": ["dye_moss.1", "dye_moss.2", "dye_moss.3"], "pants": ["dye_ochre.0", "dye_ochre.1", "dye_ochre.2", "dye_ochre.3"],
        "straw": STRAW, "wood": ["wood.0", "wood.1", "wood.2", "wood.3"], "rope": ["leather.1", "parch.2", "parch.3"],
        "feather": ["ink.0", "ink.1", "ink.3", "dye_indigo.1"], "tine": ["steel.0", "steel.1", "steel.2"]}


def straw_tuft(r: Rig, c, x, y, z, n=3, length=2.5, down=True, name="tuft"):
    for i in range(n):
        ang = (-22.5, 0, 22.5, 45, -45)[i % 5]
        with r.rot("z", ang, (x, y, z)):
            y0, y1 = (y - length, y) if down else (y, y + length)
            r.box((x - 0.3 + (i - 1) * 0.6, y0, z - 0.3), (x + 0.3 + (i - 1) * 0.6, y1, z + 0.3),
                  solid(c["straw"][i % 3 + 1]), name=f"{name}{i}")


def scarecrow_sentinel(ident="scarecrow_sentinel", c=CROW):
    """Scarecrow walking tied to its cross-stake: stuffed burlap body with patches and stitches, sack head with
    cross-stitched X eyes and a stitched grin, crow feathers in the topknot, rake hands at the ends of the
    crossbar, a crow perched on the bar. Attack: the bar twists into a rake swipe and straw bursts out."""
    r = Rig(f"{ident}_body", f"{ident}: cross-staked scarecrow, sack head with X eyes, rake hands, perched crow", tex=128)
    sack = mat(c["sack"], lay(on(SIDES_, lambda x, y, w, h: c["stitch"] if (x == w // 2 and y % 2 == 0) else None),
                              hstripes(c["sack"][1], 3)))
    pants = mat(c["pants"], lay(on(SIDES_, lambda x, y, w, h: c["patch2"][1] if (1 <= x <= 2 and 2 <= y <= 4) else None),
                                vstripes(c["pants"][1], 3)))
    wood = mat(c["wood"], vstripes(c["wood"][1], 2))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        hop = 1.0 if fr in ("a", "b") else 0
        # stuffed legs ending in straw feet
        for side, x0, ph in (("l", 5.4, 1), ("r", 8.6, -1)):
            with r.rot("x", sw * ph, (x0 + 1, 11, 8)):
                r.box((x0, 2.5, 6.8), (x0 + 2.2, 11.2, 9.2), pants, name=f"leg_{side}")
                r.box((x0 - 0.3, 2.0, 6.5), (x0 + 2.5, 3.2, 9.5), mat(c["rope"]), name=f"ankle_{side}")
                r.box((x0 - 0.2, 0, 5.8), (x0 + 2.4, 2.2, 9.4), mat(c["straw"][:4], straw(c["straw"])), name=f"foot_{side}")
        with r.move((0, hop - 1.2, 0)):
            # stake pole behind the body, top above the head
            r.box((7.2, 8, 10.2), (8.8, 31.5, 11.8), wood, name="pole")
            r.box((6.9, 30.2, 9.9), (9.1, 30.8, 12.1), mat(c["rope"]), name="pole_cap")
            # stuffed burlap torso with patches, rope belt, straw bursting at the waist
            r.box((4.4, 12, 5.8), (11.6, 22, 10.4), mat(c["sack"], lay(
                on("north", lambda x, y, w, h: c["patch"][1] if (1 <= x <= 3 and 2 <= y <= 4) else (
                    c["stitch"] if (x in (0, 4) and 1 <= y <= 5 and y % 2 == 0 and x < 5) else None)),
                on(SIDES_, lambda x, y, w, h: c["stitch"] if (x == w - 2 and y % 2 == 1) else None),
                hstripes(c["sack"][1], 3))), name="torso")
            r.box((4.2, 12.5, 5.6), (11.8, 13.5, 10.6), mat(c["rope"]), name="belt")
            straw_tuft(r, c, 5.0, 12.5, 6.0, 3, 2.2, name="waist_tuft")
            straw_tuft(r, c, 11.0, 12.5, 6.0, 3, 2.2, name="waist_tuft_r")
            if atk:  # straw bursts out of the seams
                for i, (ax, ang, x, y, z) in enumerate((("z", 45, 4.4, 18, 7), ("z", -45, 11.6, 17, 7), ("x", -45, 8, 19, 5.8),
                                                       ("x", 45, 8, 16, 10.4), ("z", 22.5, 4.4, 14, 9), ("z", -22.5, 11.6, 20, 9))):
                    with r.rot(ax, ang, (x, y, z)):
                        r.box((x - 0.4, y, z - 0.4), (x + 0.4, y + 5, z + 0.4), solid(c["straw"][i % 4]), name=f"burst{i}")
                        r.box((x - 0.9, y + 3.5, z - 0.9), (x + 0.9, y + 5.5, z + 0.9), mat(c["straw"][:4], straw(c["straw"])),
                              name=f"burst_end{i}")
            # crossbar with tied sleeves and rake hands; twists into a swipe when attacking
            with r.rot("y", -22.5 if atk else 0, (8, 21, 9)):
                r.box((-2.5, 20.2, 9.4), (18.5, 21.8, 11.0), wood, name="crossbar")
                for side, x0, x1 in (("l", -1.5, 4.6), ("r", 11.4, 17.5)):
                    r.box((x0, 19.2, 8.0), (x1, 22.6, 11.2), sack, name=f"sleeve_{side}")
                    for j, xx in enumerate((x0 + 1.2, x1 - 1.8)):
                        r.box((xx, 18.9, 7.7), (xx + 0.8, 22.9, 11.5), mat(c["rope"]), name=f"tie_{side}{j}")
                    end = x0 if side == "l" else x1
                    straw_tuft(r, c, end, 19.4, 9.6, 3, 2.0, name=f"cuff_tuft_{side}")
                # rakes: handle out of the cuff, head with four tines pointing down-forward
                for side, sgn in (("l", -1), ("r", 1)):
                    ex = -2.5 if sgn < 0 else 18.5
                    with r.rot("x", 45 if atk else 22.5, (ex, 20, 9.6)):
                        r.box((ex - 0.6, 20.4, 3.5), (ex + 0.6, 21.6, 9.6), wood, name=f"rake_handle_{side}")
                        r.box((ex - 2.6, 20.2, 2.8), (ex + 2.6, 21.8, 3.8), mat(c["tine"]), name=f"rake_head_{side}")
                        for t in range(4):
                            tx = ex - 2.3 + t * 1.5
                            r.box((tx, 17.5, 2.9), (tx + 0.6, 20.4, 3.6), mat(c["tine"]), name=f"tine_{side}{t}")
                # a crow perched on the left end of the bar
                cx = 0.5
                r.box((cx - 1.2, 21.8, 9.0), (cx + 1.2, 24.4, 12.4), mat(c["feather"]), name="crow_body")
                r.box((cx - 1.0, 24.0, 8.0), (cx + 1.0, 26.0, 10.2), mat(c["feather"], pts({(0, 1): "gold.3", (-1, 1): "gold.3"},
                      ("north", "east", "west"))), name="crow_head")
                r.box((cx - 0.4, 24.4, 6.6), (cx + 0.4, 25.2, 8.0), solid("ink.3"), name="crow_beak")
                with r.rot("x", 22.5, (cx, 22.4, 12.4)):
                    r.box((cx - 0.8, 21.6, 12.2), (cx + 0.8, 22.4, 15.0), mat(c["feather"]), name="crow_tail")
            # neck rope with straw flaring, sack head with stitched face, feathers in the topknot
            straw_tuft(r, c, 8, 22.0, 6.5, 5, 2.0, down=False, name="neck_tuft")
            r.box((6.6, 21.8, 6.6), (9.4, 23.0, 9.4), mat(c["rope"]), name="neck")
            face = rows({"_": {"x": "ink.1", "m": c["stitch"], "s": c["sack"][0], "w": "parch.4"},
                         "rows": ["xx...xx", "xw...wx", ".......", "mmmmmmm", ".m.m.m."], "y": 1})
            with r.rot("x", 22.5 if atk else 0, (8, 23, 8)):
                r.box((4.5, 22.8, 4.5), (11.5, 29.6, 11.5), mat(c["sack"], lay(face, hstripes(c["sack"][1], 3))), name="head")
                r.box((6.2, 29.6, 6.2), (9.8, 30.8, 9.8), mat(c["sack"]), name="topknot")
                r.box((5.9, 29.3, 5.9), (10.1, 30.0, 10.1), mat(c["rope"]), name="topknot_tie")
                for i, (ax, ang, x) in enumerate((("z", -22.5, 7.4), ("x", 22.5, 8.2), ("z", 22.5, 9.0))):
                    with r.rot(ax, ang, (x, 30.6, 8)):
                        r.box((x - 0.5, 30.4, 7.6), (x + 0.5, 31.9, 8.4), mat(c["feather"]), name=f"feather{i}")
    k.ground(r)
    return r


# ============================================================================================ bandit_captain
CAPTAIN = {"skin": ramp("skin_d", 0, 1, 2, 3), "hair": ramp("hair_dark", 0, 1, 2, 3), "scarf": ramp("hp", 0, 1, 2),
           "coat": ramp("leather", 0, 1, 2, 3), "plate": ramp("steel", 0, 1, 2, 3), "fur": ramp("hair_grey", 0, 1, 2, 3),
           "pants": ramp("dye_slate", 0, 1, 2), "boot": ramp("leather", 0, 1, 2), "hat": ["ink.2", "ink.4", "leather.1", "leather.2"],
           "gold": ramp("gold", 1, 2, 3, 4), "bone": ["parch.3", "parch.4", "parch.5"], "steel": ramp("steel", 0, 1, 2, 3),
           "wood": ramp("wood", 0, 1, 2)}


def falchion(c):
    def hold(r: Rig, cx, y, cz):
        r.box((cx - 0.5, y - 1.5, cz - 0.5), (cx + 0.5, y + 1.8, cz + 0.5), mat(c["wood"], hstripes("leather.0", 2)), name="f_grip")
        r.box((cx - 0.7, y - 2.4, cz - 1.8), (cx + 0.7, y - 1.5, cz + 1.8), mat(c["gold"]), name="f_guard")
        r.box((cx - 0.3, y - 11, cz - 1.4), (cx + 0.3, y - 2.4, cz + 1.0), mat(c["steel"], edge(c["steel"][3], ("east", "west"), top=False, bottom=False, sides=True)),
              name="f_blade")
        r.box((cx - 0.3, y - 12.4, cz - 2.4), (cx + 0.3, y - 9.0, cz + 0.6), mat(c["steel"]), name="f_belly")
    return hold


def whistle_hand(c):
    def hold(r: Rig, cx, y, cz):
        r.box((cx - 0.4, y - 3.2, cz - 0.4), (cx + 0.4, y - 0.8, cz + 0.4), mat(c["bone"]), name="whistle_held")
        r.box((cx - 0.5, y - 3.8, cz - 0.5), (cx + 0.5, y - 3.2, cz + 0.5), solid(c["gold"][3]), name="whistle_tip")
    return hold


def bandit_captain(ident="bandit_captain", c=CAPTAIN):
    """Heavy-set bandit chief: a stolen knight's cuirass worn back to front (spine ridge and buckles in front), grey
    fur mantle over the shoulders, black-bearded face with an eye patch under a feathered tricorn, bone whistle on a
    gold cord, falchion. Attack: blows the whistle while the falchion thrusts."""
    r = Rig(f"{ident}_body", f"{ident}: bandit chief, cuirass worn backwards, fur mantle, eye patch, tricorn, whistle", tex=128)
    r.fit = 0.92
    skin, plate = c["skin"], c["plate"]
    boot = mat(c["boot"], top=c["boot"][1])
    cuirass = mat(plate, lay(on("north", lambda x, y, w, h: plate[3] if x == w // 2 else (plate[1] if x in (w // 2 - 1, w // 2 + 1) else None)),
                             on(SIDES_, lambda x, y, w, h: "leather.1" if y in (3, 7) else None),
                             on("north", lambda x, y, w, h: c["gold"][3] if (y in (3, 7) and x in (1, w - 2)) else None)))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        if atk:
            with r.move((0, 0, 2)):
                leg(r, 4.8, 7.6, 6.4, 9.6, 12.5, 6.5, 45, -45, mat(c["pants"]), mat(c["pants"]), boot, name="leg_l", toe=2.2)
                leg(r, 8.4, 11.2, 6.4, 9.6, 12.5, 6.5, -22.5, 0, mat(c["pants"]), mat(c["pants"]), boot, name="leg_r", toe=2.2)
        else:
            leg(r, 4.8, 7.6, 6.4, 9.6, 12.5, 6.5, sw, -22.5 if sw < 0 else 0, mat(c["pants"]), mat(c["pants"]), boot, name="leg_l", toe=2.2)
            leg(r, 8.4, 11.2, 6.4, 9.6, 12.5, 6.5, -sw, -22.5 if sw > 0 else 0, mat(c["pants"]), mat(c["pants"]), boot, name="leg_r", toe=2.2)
        with r.move((0, -1 if atk else 0, 2 if atk else 0)), r.rot("x", -22.5 if atk else 0, (8, 12.5, 8)):
            r.box((4.2, 11.5, 5.8), (11.8, 15, 10.2), mat(c["coat"]), name="hips")
            r.box((3.8, 9.5, 5.4), (12.2, 14, 10.6), mat(c["coat"], lay(rag(2, 1), vstripes(c["coat"][1], 3))), name="coat_skirt")
            r.box((4.0, 14, 5.6), (12.0, 15.4, 10.4), mat(c["scarf"], vstripes(c["scarf"][0], 3)), name="sash")
            r.box((3.8, 15, 5.4), (12.2, 23, 10.6), mat(c["coat"]), name="chest")
            r.box((4.0, 15.8, 4.9), (12.0, 22.8, 7.0), cuirass, name="cuirass")
            # fur mantle
            r.box((2.4, 21, 5.0), (13.6, 25, 11.4), mat(c["fur"], lay(rag(1, 1), vstripes(c["fur"][1], 2))), name="mantle")
            r.box((3.0, 18, 9.6), (13.0, 21.5, 11.4), mat(c["fur"], rag(1, 1)), name="mantle_back")
            # bone whistle on a gold cord
            if not atk:
                r.box((7.8, 18.5, 4.6), (8.2, 22, 4.9), solid(c["gold"][2]), name="cord")
                r.box((7.5, 17, 4.3), (8.5, 19, 4.9), mat(c["bone"]), name="whistle")
            with r.rot("x", 22.5 if atk else 0, (8, 24, 8)):
                r.box((6.8, 23.5, 6.8), (9.2, 25, 9.2), mat(skin), name="neck")
                face = rows({"_": {"e": "ink.1", "g": "parch.5", "p": "ink.0", "b": c["hair"][1], "n": skin[1]},
                             "rows": ["bbbbbb", "pp.ge.", "pp....", "..nn..", "bbbbbb", "bbbbbb"], "y": 0})
                r.box((5, 24.6, 4.8), (11, 30.4, 10.8), mat(skin, lay(face, on(("east", "west", "south"), lambda x, y, w, h:
                      c["hair"][1] if y >= h - 3 or y < 1 else None))), name="head")
                r.box((5.0, 28.6, 4.6), (7.2, 28.9, 10.9), solid("ink.0"), name="patch_strap")
                r.box((5.6, 23.4, 4.2), (10.4, 26.6, 6.0), mat(c["hair"], vstripes(c["hair"][0], 2)), name="beard")
                # tricorn: low crown, three upturned brim edges, a long red-and-gold feather
                r.box((4.2, 30.0, 4.0), (11.8, 30.8, 11.6), mat(c["hat"]), name="hat_brim")
                r.box((5.0, 30.8, 4.8), (11.0, 31.9, 10.8), mat(c["hat"], hstripes(c["gold"][2], 2)), name="hat_crown")
                for i, (x0, z0, x1, z1) in enumerate(((3.8, 3.6, 12.2, 4.4), (3.8, 4.4, 4.6, 11.8), (11.4, 4.4, 12.2, 11.8))):
                    r.box((x0, 30.4, z0), (x1, 31.8, z1), mat(c["hat"]), name=f"hat_flap{i}")
                with r.rot("x", 45, (11.5, 31, 9)):
                    r.box((11.0, 30.8, 8.6), (12.0, 31.6, 15.5), mat(["hp.0", "hp.1", "gold.3"], hstripes("gold.4", 2)), name="feather")
            sa_l, be_l = (45, 112.5) if atk else (-sw, 22.5)
            arm(r, 1.8, 3.8, 7, 9.4, 23.5, 18, 13.5, sa_l, be_l, mat(c["coat"]), mat(c["coat"]), mat(skin), 2.2,
                name="arm_l", cuff=mat(c["fur"]), hold=whistle_hand(c) if atk else None)
            arm(r, 12.2, 14.2, 7, 9.4, 23.5, 18, 13.5, 112.5 if atk else sw, 0 if atk else 22.5, mat(c["coat"]), mat(c["coat"]),
                mat(skin), 2.2, name="arm_r", cuff=mat(c["fur"]), hold=falchion(c))
    k.ground(r)
    return r


# ============================================================================================ old_ram
RAM = {"fleece": ["parch.2", "parch.3", "parch.4", "parch.5"], "face": ["leather.0", "leather.1", "leather.2", "leather.3"],
       "muzzle": ["parch.2", "parch.3", "parch.4"], "horn": ["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"],
       "ridge": "dye_linen.0", "crack": "ink.1", "hoof": ["ink.1", "ink.2", "ink.3"], "eye": "gold.3", "pupil": "ink.0",
       "bell": ["gold.1", "gold.2", "gold.3", "gold.4"], "verd": "cyan.2"}


def curls(c):
    """2x2 fleece curls: lit lump, mid ring, shaded corner (regular, no noise)."""
    f = c["fleece"]

    def p(face, x, y, w, h):
        if face == "down":
            return f[0]
        u, v = x % 3, y % 3
        if (x // 3 + y // 3) % 2:
            u = (u + 1) % 3
        return {0: f[3], 1: f[2], 2: f[1]}[max(u, v)] if face != "up" else (f[3] if (u + v) % 3 else f[2])
    return p


def ram_horn(r: Rig, x0, x1, cy, cz, c, side, cracked=False):
    """Spiral horn in the y-z plane beside the head: seven segments winding back, down and forward, shrinking."""
    segs = [(0, 4.2, 3.4), (45, 4.6, 3.2), (90, 4.6, 3.0), (135, 4.2, 2.8), (180, 3.6, 2.6), (225, 3.0, 2.3), (270, 2.4, 2.0)]
    rad = [4.5, 4.6, 4.5, 4.2, 3.8, 3.3, 2.7]
    import math as _m
    for i, ((ang, ln, th), R) in enumerate(zip(segs, rad)):
        a = _m.radians(ang)
        # spiral starts on top of the head going back, then down behind, forward under, up
        py, pz = cy + R * _m.cos(a), cz + R * _m.sin(a)
        ridges = on(SIDES_ + ("up", "down"), lambda X, Y, W, H: c["ridge"] if Y % 2 == 0 and 0 < Y < H - 1 else None)
        paint = mat(c["horn"], lay(ridges, on(("east", "west"), lambda X, Y, W, H: c["crack"] if (cracked and i == 2 and X == W // 2) else None)))
        with r.rot("x", ang, (0, py, pz)):
            r.box((x0, py - th / 2, pz - ln / 2), (x1, py + th / 2, pz + ln / 2), paint, name=f"horn_{side}{i}")
    if cracked:  # a small bell hangs from the crack
        py, pz = cy + rad[2] * _m.cos(_m.radians(90)), cz + rad[2] * _m.sin(_m.radians(90))
        xm = (x0 + x1) / 2
        r.box((xm - 0.2, py - 3.4, pz - 0.2), (xm + 0.2, py - 1.4, pz + 0.2), solid("steel.1"), name="bell_chain")
        r.box((xm - 1.1, py - 5.6, pz - 1.1), (xm + 1.1, py - 3.4, pz + 1.1), mat(c["bell"]), name="bell")
        r.box((xm - 1.4, py - 5.9, pz - 1.4), (xm + 1.4, py - 5.3, pz + 1.4), mat(c["bell"]), name="bell_lip")


def old_ram(ident="old_ram", c=RAM):
    """Huge field ram: lumpy cream fleece with a shoulder hump and a thick ruff, long dark face with gold eyes and
    a pale muzzle, two spiral horns in the body model - the left one cracked with a bell hanging from the crack.
    Attack (horn charge / stomp): head down, horns forward, forelegs braced."""
    r = Rig(f"{ident}_body", f"{ident}: huge field ram, lumpy fleece hump, spiral horns, cracked left horn with a bell", tex=128)
    fleece = curls(c)
    leg_p = mat(c["face"], vstripes(c["face"][1], 2))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        hoof = mat(c["hoof"])
        fb = -22.5 if atk else 0
        legs = [(3.6, 6.4, 1.0, 3.8, 8, 4, 1, fleece, leg_p, hoof, 0), (9.6, 12.4, 1.0, 3.8, 8, 4, -1, fleece, leg_p, hoof, 0),
                (3.8, 6.6, 14.0, 16.8, 8, 4, -1, fleece, leg_p, hoof, 0), (9.4, 12.2, 14.0, 16.8, 8, 4, 1, fleece, leg_p, hoof, 0)]
        if atk:
            with r.rot("x", 22.5, (8, 8, 2)):
                k.quad_legs(r, legs[:2], 0, name="fleg")
            k.quad_legs(r, legs[2:], 0, name="hleg")
        else:
            k.quad_legs(r, legs, sw)
        # body: barrel, shoulder hump, ruff, lumps
        r.box((2.6, 7, -0.5), (13.4, 17, 18), fleece, name="barrel")
        r.box((3.2, 15.5, 0), (12.8, 19.5, 8), fleece, name="hump")
        r.box((3.8, 17, 9), (12.2, 18.6, 15), fleece, name="back_lump")
        r.box((2.2, 9, 3), (3.0, 15, 13), fleece, name="side_lump_l")
        r.box((13.0, 9, 3), (13.8, 15, 13), fleece, name="side_lump_r")
        r.box((6.8, 12, 17.8), (9.2, 15.5, 19.6), fleece, name="tail")
        # neck + head
        with r.rot("x", 45 if atk else 0, (8, 14, 0)):
            r.box((3.6, 9, -4.5), (12.4, 18, 1), fleece, name="ruff")
            eye = lambda sd: pts({(1, 2): c["eye"], (2, 2): c["pupil"], (1, 1): c["face"][0], (2, 1): c["face"][0]}, (sd,))
            r.box((5.0, 10, -10), (11.0, 17, -3.5), mat(c["face"], lay(eye("east"), eye("west"),
                  rows({"_": {"b": c["face"][0]}, "rows": ["b....b"], "y": 1}))), name="head")
            r.box((5.6, 9.2, -13), (10.4, 14.0, -9.6), mat(c["muzzle"], pts({(1, 2): "ink.2", (-2, 2): "ink.2"}, ("north",))), name="muzzle")
            r.box((5.4, 15.5, -9.4), (10.6, 18.0, -4.0), fleece, name="forelock")
            for side, x0 in (("l", 2.6), ("r", 11.4)):
                r.box((x0, 13.5, -6.5), (x0 + 2.0, 14.8, -5.0), mat(c["face"]), name=f"ear_{side}")
            ram_horn(r, 2.0, 5.0, 15.5, -5.5, c, "l", cracked=True)
            ram_horn(r, 11.0, 14.0, 15.5, -5.5, c, "r")
    k.ground(r)
    return r


# ============================================================================================ bandit_king_bran
BRAN = {"skin": ramp("skin_d", 0, 1, 2, 3), "beard": ramp("hair_auburn", 0, 1, 2, 3), "helm": ramp("rust", 0, 1, 2, 3),
        "iron": ramp("steel", 0, 1, 2, 3), "strap": ramp("leather", 0, 1, 2, 3), "sash": ramp("hp", 0, 1, 2, 3),
        "pants": ramp("dye_ochre", 0, 1, 2, 3), "boot": ramp("leather", 0, 1, 2), "rope": ["parch.1", "parch.2", "parch.3"],
        "wood": ramp("wood", 0, 1, 2, 3), "banner": ramp("hp", 0, 1, 2, 3), "eye": "legendary.3",
        "gold": ramp("gold", 1, 2, 3, 4)}


def cleaver(c):
    def hold(r: Rig, cx, y, cz):
        r.box((cx - 0.6, y - 2, cz - 0.6), (cx + 0.6, y + 2.2, cz + 0.6), mat(c["wood"], hstripes(c["rope"][0], 2)), name="cl_grip")
        r.box((cx - 0.5, y - 13, cz - 4.5), (cx + 0.5, y - 2, cz + 0.8),
              mat(c["iron"], lay(edge(c["iron"][3], ("east", "west"), top=False, bottom=True, sides=False),
                                 on(("east", "west"), lambda x, y_, w, h: c["helm"][2] if (x + y_) % 7 == 0 else None),
                                 on(("east", "west"), lambda x, y_, w, h: c["iron"][0] if (x == w - 2 and y_ == 2) else None))),
              name="cl_blade")
        r.box((cx - 0.6, y - 13.2, cz + 0.4), (cx + 0.6, y - 2, cz + 1.2), mat(c["iron"][:3]), name="cl_spine")
    return hold


def bandit_king_bran(ident="bandit_king_bran", c=BRAN):
    """Bandit king, a former dock porter (3+ blocks at content scale 1.5): barrel chest under crossed porter straps,
    rope-wrapped bare forearms, red sash, rusted open helm with nose guard and broken crest over a red beard and
    ember eyes, cart-wheel shield on the left arm, butcher cleaver, banner spear on the back. Attack: cleaver
    raised overhead, shield forward."""
    r = Rig(f"{ident}_body", f"{ident}: porter bandit king, cart-wheel shield, cleaver, rusted helm, banner spear", tex=256)
    r.fit = 0.8
    skin = c["skin"]
    boot = mat(c["boot"], top=c["boot"][1])
    pants = mat(c["pants"], vstripes(c["pants"][1], 3))
    rope = mat(c["rope"], hstripes(c["rope"][0], 2))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        ls, rs = (22.5, -22.5) if atk else (sw, -sw)
        leg(r, 3.8, 7.4, 6.0, 10.0, 12, 6, ls, -22.5 if ls < 0 else 0, pants, pants, boot, name="leg_l", toe=2.4, boot_h=3)
        leg(r, 8.6, 12.2, 6.0, 10.0, 12, 6, rs, -22.5 if rs < 0 else 0, pants, pants, boot, name="leg_r", toe=2.4, boot_h=3)
        with r.move((0, -0.5 if atk else 0, 0)):
            r.box((3.4, 11, 5.4), (12.6, 15, 10.6), pants, name="hips")
            r.box((3.0, 13.5, 4.8), (13.0, 16, 11.2), mat(c["sash"], vstripes(c["sash"][1], 3)), name="sash")
            r.box((11.6, 9.0, 4.8), (12.8, 14, 6.0), mat(c["sash"], rag(1, 1)), name="sash_tail")
            r.box((2.8, 15.5, 4.6), (13.2, 25, 11.4), mat(skin, on("north", lambda x, y, w, h: skin[1] if (x == w // 2 and 2 < y < 7) else None)),
                  name="chest")
            r.box((3.0, 15.0, 4.0), (13.0, 19, 9.0), mat(skin), name="belly")
            # crossed porter straps with a gold buckle where they meet
            for i, ang in enumerate((45, -45)):
                with r.rot("z", ang, (8, 20.5, 4.4)):
                    r.box((7.2, 13.5, 4.1), (8.8, 27.5, 4.8), mat(c["strap"], rivets(c["iron"][3], 2, 3, 0, 1, ("north",))), name=f"strap{i}")
            r.box((7.0, 19.5, 3.8), (9.0, 21.5, 4.4), mat(c["gold"]), name="buckle")
            # banner spear on the back
            r.box((10.0, 4, 11.4), (11.2, 31.6, 12.6), mat(c["wood"], vstripes(c["wood"][1], 2)), name="spear_pole")
            r.box((9.9, 28.6, 11.3), (11.3, 29.6, 12.7), mat(c["iron"]), name="spear_collar")
            for i, (y0, y1, x0) in enumerate(((19, 28.4, 11.2), (16, 22, 11.2))):
                r.box((x0, y0, 11.7), (x0 + (6.5 if i == 0 else 4.5), y1, 12.3),
                      mat(c["banner"], lay(rag(1, 1), on(("north", "south"), lambda x, y, w, h: c["gold"][2] if (x + y) % 5 == 0 and y < h - 2 else None))),
                      name=f"banner{i}")
            # head: rusted open helm, nose guard, cheek plates, broken crest; red beard, ember eyes
            with r.rot("x", 22.5 if atk else 0, (8, 25, 8)):
                r.box((6.4, 24.5, 6.4), (9.6, 26, 9.6), mat(skin), name="neck")
                face = rows({"_": {"e": c["eye"], "b": skin[0], "n": skin[1]}, "rows": ["bbbbbb", "be..eb", "..nn.."], "y": 1})
                r.box((5, 25.5, 4.8), (11, 31, 10.8), mat(skin, face), name="head", glow=0)
                r.box((5.8, 27.5, 4.6), (6.8, 28.3, 4.8), solid(c["eye"]), name="eye_l", glow=15)
                r.box((9.2, 27.5, 4.6), (10.2, 28.3, 4.8), solid(c["eye"]), name="eye_r", glow=15)
                r.box((5.2, 24.2, 4.2), (10.8, 27.0, 6.6), mat(c["beard"], vstripes(c["beard"][0], 2)), name="beard")
                r.box((4.6, 29.0, 4.4), (11.4, 31.8, 11.2), mat(c["helm"], lay(hstripes(c["helm"][1], 2), rivets(c["helm"][3], 3, 2, 1, 1))),
                      name="helm")
                r.box((7.6, 26.5, 4.0), (8.4, 30.0, 4.6), mat(c["helm"]), name="nose_guard")
                r.box((4.4, 26.0, 5.0), (5.2, 29.2, 9.5), mat(c["helm"]), name="cheek_l")
                r.box((10.8, 26.0, 5.0), (11.6, 29.2, 9.5), mat(c["helm"]), name="cheek_r")
                r.box((7.4, 31.6, 6.5), (8.6, 32.0, 10.5), mat(c["iron"]), name="crest_stub")
            # left arm: cart-wheel shield strapped to the forearm
            def wheel(r_, cx, y, cz):
                k.disc(r_, (cx - 2.2, y + 3.5, cz), 6.5, 1.2, mat(c["wood"], hstripes(c["wood"][1], 3)), axis="x", name="wheel",
                       spokes=(mat(c["wood"][1:]), 3), hub=mat(c["iron"]), hub_r=1.4)
                k.disc(r_, (cx - 2.4, y + 3.5, cz), 7.0, 0.6, mat(c["iron"], rivets(c["iron"][3], 3, 3)), axis="x", name="wheel_rim")
            arm(r, 0.4, 2.8, 6.6, 9.8, 25, 19, 14, 45 if atk else -sw * 0.5 if False else (-22.5 if sw > 0 else 22.5 if sw < 0 else 0),
                45 if atk else 22.5, mat(skin), rope, mat(skin), 2.6, name="arm_l", hold=wheel)
            arm(r, 13.2, 15.6, 6.6, 9.8, 25, 19, 14, 90 if atk else (22.5 if sw > 0 else -22.5 if sw < 0 else 0),
                22.5, mat(skin), rope, mat(skin), 2.6, name="arm_r", hold=cleaver(c))
    k.ground(r)
    return r


# ============================================================================================ bandit_duelist
DUELIST = {"skin": ramp("skin_a", 0, 1, 2, 3), "hair": ramp("hair_blond", 0, 1, 2, 3), "scarf": ramp("hp", 0, 1, 2),
           "shirt": ["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"], "vest": ramp("ink", 2, 3, 4, 5),
           "cape": ramp("cloth", 0, 1, 2, 3), "pants": ramp("leather", 0, 1, 2), "boot": ramp("ink", 1, 2, 3),
           "cap": ramp("cloth", 0, 1, 2), "steel": ramp("steel", 1, 2, 3), "gold": ramp("gold", 1, 2, 3, 4)}


def rapier(c):
    def hold(r: Rig, cx, y, cz):
        r.box((cx - 0.4, y - 1.4, cz - 0.4), (cx + 0.4, y + 1.6, cz + 0.4), mat(["leather.0", "leather.1", "leather.2"]), name="r_grip")
        r.box((cx - 1.2, y - 2.6, cz - 1.2), (cx + 1.2, y - 1.4, cz + 1.2), mat(c["gold"]), name="r_cup")
        r.box((cx - 0.6, y + 1.6, cz - 0.6), (cx + 0.6, y + 2.4, cz + 0.6), mat(c["gold"]), name="r_pommel")
        r.box((cx - 0.2, y - 16.5, cz - 0.3), (cx + 0.2, y - 2.6, cz + 0.3), mat(c["steel"]), name="r_blade")
    return hold


def bandit_duelist(ident="bandit_duelist", c=DUELIST):
    """One-armed duelist: empty left sleeve knotted at the shoulder under a half cape, white shirt, black vest, red
    neck scarf, flat cap with a red feather, a scar across the face, long rapier with a gold cup hilt held en garde.
    Attack: a deep fencing lunge, blade level."""
    r = Rig(f"{ident}_body", f"{ident}: one-armed duelist, knotted left sleeve, half cape, rapier en garde, lunge", tex=128)
    r.fit = 0.9
    skin = c["skin"]
    boot = mat(c["boot"], top=c["boot"][1])
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        zb = 8 if atk else 3  # whole figure sits back so the blade stays inside the model space
        with r.move((0, 0, zb)):
            if atk:
                leg(r, 8.4, 10.6, 7.0, 9.2, 12.5, 6.5, 67.5, -67.5, mat(c["pants"]), mat(c["pants"]), boot, name="leg_r", toe=2.2)
                leg(r, 5.4, 7.6, 7.0, 9.2, 12.5, 6.5, -45, 0, mat(c["pants"]), mat(c["pants"]), boot, name="leg_l", toe=2.2)
            else:
                leg(r, 5.4, 7.6, 7.0, 9.2, 12.5, 6.5, -sw, -22.5 if sw > 0 else 0, mat(c["pants"]), mat(c["pants"]), boot, name="leg_l", toe=2.2)
                leg(r, 8.4, 10.6, 7.0, 9.2, 12.5, 6.5, sw, -22.5 if sw < 0 else 0, mat(c["pants"]), mat(c["pants"]), boot, name="leg_r", toe=2.2)
            with r.move((0, -3 if atk else 0, -1.5 if atk else 0)), r.rot("x", -22.5 if atk else 0, (8, 12.5, 8)):
                r.box((5.0, 11.5, 6.4), (11.0, 14.5, 9.6), mat(c["pants"]), name="hips")
                r.box((4.8, 13.8, 6.2), (11.2, 14.8, 9.8), mat(["leather.0", "leather.1", "gold.2"]), name="belt")
                r.box((5.0, 14.5, 6.4), (11.0, 22.5, 9.6), mat(c["shirt"]), name="shirt")
                r.box((4.8, 15, 6.1), (11.2, 22.2, 9.9), mat(c["vest"], lay(on("north", lambda x, y, w, h: "" if 2 <= x <= w - 3 else None),
                      rivets(c["gold"][2], 9, 2, 1, 1, ("north",)))), name="vest")
                r.box((6.0, 21.5, 5.8), (10.0, 23.2, 9.0), mat(c["scarf"]), name="scarf")
                # left side: shoulder stub with a knotted empty sleeve, half cape over it
                r.box((3.4, 19.8, 6.8), (5.0, 22.5, 9.2), mat(c["shirt"]), name="stub")
                r.box((3.0, 18.4, 7.2), (4.6, 20.0, 8.8), mat(c["shirt"][:3]), name="sleeve_knot")
                r.box((3.4, 16.6, 7.5), (4.4, 18.6, 8.5), mat(c["shirt"][:3], rag(1, 1)), name="sleeve_end")
                r.box((2.6, 12.5, 6.0), (6.4, 23.4, 10.6), mat(c["cape"], lay(rag(1, 1), on(SIDES_, lambda x, y, w, h: c["gold"][2] if y == 1 else None))),
                      name="cape", faces=("north", "south", "west", "up", "down", "east"))
                with r.rot("x", 22.5 if atk else 0, (8, 23, 8)):
                    r.box((7.0, 22.5, 7.0), (9.0, 24, 9.0), mat(skin), name="neck")
                    face = rows({"_": {"e": "ink.1", "g": "parch.5", "x": "hp.1", "b": c["hair"][1], "n": skin[1]},
                                 "rows": ["bbbbbb", "x.....", ".xge.e", "...x..", "..nnx.", "......"], "y": 0})
                    r.box((5.2, 23.6, 5.2), (10.8, 29.4, 10.8), mat(skin, lay(face, on(("east", "west", "south"), lambda x, y, w, h:
                          c["hair"][2] if y < 3 else None))), name="head")
                    r.box((4.8, 28.4, 4.4), (11.2, 29.6, 11.2), mat(c["cap"]), name="cap_band")
                    r.box((5.0, 29.6, 3.6), (11.0, 30.6, 11.0), mat(c["cap"], hstripes(c["cap"][0], 2)), name="cap_top")
                    with r.rot("x", 45, (10.2, 30, 9)):
                        r.box((9.8, 29.6, 8.6), (10.6, 30.4, 14.0), mat(["hp.0", "hp.1", "hp.2"]), name="feather")
                if atk:
                    sa, be = 112.5, 0
                else:
                    sa, be = {"main": (22.5, 67.5), "a": (0, 67.5), "b": (45, 45)}[fr]
                arm(r, 11.0, 12.8, 7.2, 9.0, 22.5, 17.5, 13, sa, be, mat(c["shirt"]), mat(c["shirt"]), mat(skin), 2,
                    name="arm_r", cuff=mat(c["shirt"][1:]), hold=rapier(c))
    k.ground(r)
    return r


# ============================================================================================ variants / rares
GILDED = dict(BOAR, reed=["gold.1", "gold.2", "gold.3", "gold.4"], reed_tip="legendary.2", trim="gold.4",
              hide=["leather.0", "leather.1", "dye_ochre.1", "dye_ochre.2"])
REED_KING = dict(BOAR, hide=["wood.0", "dye_ochre.1", "dye_ochre.2", "parch.2"], bristle="wood.0", reed=["dye_ochre.1", "dye_ochre.2", "parch.3", "parch.4"],
                 moss=["dye_moss.0", "dye_moss.1", "dye_moss.2", "dye_moss.3"], accent="vio.3", eye="cyan.4", glint="cyan.5",
                 hoof=["wood.0", "wood.1", "wood.2"], snout=["wood.1", "wood.2", "wood.3"], tusk=["dye_linen.1", "dye_linen.2", "dye_linen.3"], sac=["dye_moss.1", "dye_moss.2", "dye_moss.3", "xp.3"])


def song_boar_gilded():
    return song_boar("song_boar_gilded", GILDED)


def rare_reed_king():
    return song_boar("rare_reed_king", REED_KING, king=True)


# ============================================================================================ registry
# id -> (builder, part scale, content file, body extras)
BUILD = {
    "field_bandit": (field_bandit, 1.0, "01_fields.yml", {"shadow": 0.45}),
    "field_bandit_archer": (field_bandit_archer, 1.0, "01_fields.yml", {"shadow": 0.45}),
    "breeze_hawk": (breeze_hawk, 1.43, "01_fields.yml", {"shadow": 0.3, "extra": "pitch: true",
                    "walk": ["mob_body/breeze_hawk_body", "mob_body/breeze_hawk_body_up", "mob_body/breeze_hawk_body",
                             "mob_body/breeze_hawk_body_down"]}),
    "song_boar": (song_boar, 1.0, "01_fields.yml", {"shadow": 0.7}),
    "reed_wisp": (reed_wisp, 0.833, "01_fields.yml", {"shadow": 0.2, "extra": "bob: 0.08",
                  "walk": ["mob_body/reed_wisp_body", "mob_body/reed_wisp_body_b"]}),
    "scarecrow_sentinel": (scarecrow_sentinel, 1.0, "01_fields.yml", {"shadow": 0.45}),
    "bandit_captain": (bandit_captain, 1.0, "01_fields.yml", {"shadow": 0.5}),
    "old_ram": (old_ram, 1.0, "01_fields.yml", {"shadow": 0.6}),
    "bandit_king_bran": (bandit_king_bran, 1.0, "01_fields.yml", {"shadow": 0.6, "extra": "plate_lift: 0.5"}),
    "bandit_duelist": (bandit_duelist, 1.0, "09_variants.yml", {"shadow": 0.45}),
    "song_boar_gilded": (song_boar_gilded, 1.0, "09_variants.yml", {"shadow": 0.7}),
    "rare_reed_king": (rare_reed_king, 1.0, "10_rares.yml", {"shadow": 0.8}),
}


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", nargs="*")
    ap.add_argument("--no-content", action="store_true")
    ap.add_argument("--cell", type=int, default=300)
    a = ap.parse_args(argv)
    ids = a.only or list(BUILD)
    bodies = []
    for ident in ids:
        fn, ps, f, ex = BUILD[ident]
        b = k.build(fn)
        bodies.append(b)
        if not a.no_content:
            frames = list(b.frames)
            y = k.body_yaml(b.id, ps / b.scale_fit, frames, shadow=ex.get("shadow", 0.45), extra=ex.get("extra", ""),
                            walk=ex.get("walk"), attack=ex.get("attack", "atk"), parts_extra=ex.get("parts", ""))
            k.set_body(MOBS / f, ident, y)
    if a.only:  # partial run: keep declarations of the others
        all_b = [k.build(BUILD[i][0]) for i in BUILD]
        k.write(all_b, DECL, HEADER)
    else:
        k.write(bodies, DECL, HEADER)
    k.frames_sheet(bodies, PREV / "frames_fields.png")
    print(k.zoom(bodies, PREV / "zoom_fields.png", cell=a.cell))
    print(f"{len(bodies)} bodies, {sum(len(b.frames) for b in bodies)} models")


if __name__ == "__main__":
    sys.exit(main())
