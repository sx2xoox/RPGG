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
    """Big field hawk (§7 polish: volume from every side): deep keel-chested body with a mantle of back feathers, big
    hooded head with a hooked beak and golden eyes, gull-bent wings (inner wing raised, hand level) built in three
    layers - thick arm, covert row, five hollow pipe-quill primaries stepped in height with open slots - and a wide
    barred fan tail. Flap frames swing the whole wing up / down; the dive folds the wings back and thrusts the talons."""
    r = Rig(f"{ident}_body", f"{ident}: big field hawk, gull-bent layered wings, pipe-quill primaries, fan tail, dive pose",
            tex=128)
    back = mat(c["back"], lay(on("up", lambda x, y, w, h: c["bar"] if y % 3 == 2 else None)), bottom=c["belly"][1])
    belly = mat(c["belly"], on(SIDES_ + ("down",), lambda x, y, w, h: c["bar"] if (y % 3 == 1 and x % 2 == 0) else None))
    covert = mat(c["back"], lay(on("up", lambda x, y, w, h: c["bar"] if (x + y) % 4 == 0 else None),
                                on("down", lambda x, y, w, h: c["belly"][2] if x % 2 else c["belly"][1]),
                                on(SIDES_, lambda x, y, w, h: c["belly"][2] if y == h - 1 else None)))
    scap = mat(c["back"][1:] + ["parch.3"], on("up", lambda x, y, w, h: c["back"][0] if x % 2 == 0 and y % 2 == 0 else None))
    quill = mat(c["tip"] + ["parch.2"], lay(on("up", lambda x, y, w, h: "parch.1" if y % 3 == 0 else None),
                                            on("down", lambda x, y, w, h: c["belly"][1] if y % 3 else c["bar"])))
    frames = {"main": (22.5, -45), "up": (45, -22.5), "down": (-22.5, 0), "atk": (0, 0)}
    for fr, (w1, w2) in frames.items():
        r.frame(fr)
        dive = fr == "atk"
        Y = 10  # body axis height
        with r.rot("x", 22.5 if dive else 0, (8, Y, 8)):
            r.box((4.6, Y - 3.4, 1.6), (11.4, Y + 3.2, 13.4), back, name="body")
            r.box((5.0, Y - 4.8, 2.4), (11.0, Y - 1.0, 11.0), belly, name="breast")
            r.box((5.8, Y - 5.6, 3.4), (10.2, Y - 3.0, 9.0), belly, name="keel")
            r.box((5.0, Y + 2.6, 3.0), (11.0, Y + 4.0, 11.0), scap, name="mantle")
            r.box((5.8, Y + 1.0, 12.4), (10.2, Y + 2.6, 15.0), back, name="rump")
            # head: big rounded skull with a brow hood, hooked beak, eyes front + sides
            eyes = rows({"_": {"e": c["eye"], "p": c["pupil"], "b": "leather.0"}, "rows": ["b......b", "ep....pe"], "y": 1})
            side_eye = on(("east", "west"), lambda x, y, w, h: c["pupil"] if (x, y) == (1, 2) else
                          c["eye"] if (x, y) in ((1, 1), (2, 2), (0, 2)) else None)
            r.box((4.8, Y - 1.8, -3.4), (11.2, Y + 4.4, 2.6), mat(c["back"], lay(eyes, side_eye)), name="head")
            r.box((4.6, Y + 3.0, -3.8), (11.4, Y + 4.0, 0.6), solid("leather.0"), name="brow")
            r.box((6.6, Y - 0.6, -5.6), (9.4, Y + 2.2, -3.4), mat(c["beak"]), name="beak")
            r.box((7.0, Y - 2.0, -6.4), (9.0, Y + 0.4, -4.8), mat(c["beak"][:2] + ["ink.3"]), name="beak_hook")
            r.box((5.2, Y - 2.6, -2.6), (10.8, Y - 0.6, 1.8), solid(c["belly"][3]), name="throat")
            # tail fan: five barred feathers spreading
            for i, ang in enumerate((-45, -22.5, 0, 22.5, 45)):
                dx = (i - 2) * 0.9 if dive else 0  # the dive closes the fan (no second rotation axis under the pitch)
                with r.rot("y", 0 if dive else ang, (8, Y + 1, 14)):
                    r.box((6.4 + dx, Y + 0.6 - abs(i - 2) * 0.2, 13.5), (9.6 + dx, Y + 1.6 - abs(i - 2) * 0.2, 22.5 - abs(i - 2) * 1.2),
                          mat(c["tip"] + ["parch.2"], on(("up", "down"), lambda x, y, w, h: c["bar"] if y % 3 == 2 else
                              ("parch.2" if x == 1 else None))), name=f"tail{i}")
            # talons: tucked under in flight, thrust forward in the dive
            for side, x in (("l", 5.8), ("r", 9.0)):
                with r.rot("x", 90 if dive else 22.5, (x + 0.6, Y - 3, 9)):
                    r.box((x - 0.2, Y - 6.4, 8.3), (x + 1.4, Y - 3, 9.7), mat(c["belly"]), name=f"thigh_{side}")
                    r.box((x - 0.6, Y - 7.4, 7.2), (x + 1.8, Y - 6.4, 9.9), mat(c["talon"]), name=f"foot_{side}")
                    r.box((x - 0.5, Y - 8.2, 6.7), (x + 1.7, Y - 7.4, 7.6), solid("ink.1"), name=f"claw_{side}")
            # wings: arm (thick) -> hand; covert row over the arm, stepped pipe quills with slots
            for side, sgn in (("l", -1), ("r", 1)):
                xr = 4.8 if sgn < 0 else 11.2
                if dive:  # folded back along the flanks, tips crossing over the tail
                    x0, x1 = (xr - 2.2, xr) if sgn < 0 else (xr, xr + 2.2)
                    r.box((x0, Y - 1.4, 2.0), (x1, Y + 3.4, 15.0), covert, name=f"wing_in_{side}")
                    r.box((x0 - 0.8 * sgn, Y - 0.6, 13.5), (x1 - 0.8 * sgn, Y + 2.6, 23.0), quill, name=f"wing_out_{side}")
                    continue
                with r.rot("z", w1 if sgn > 0 else -w1, (xr, Y + 1, 6)):
                    x0, x1 = (xr - 8.5, xr) if sgn < 0 else (xr, xr + 8.5)
                    r.box((x0, Y - 0.4, 2.6), (x1, Y + 2.2, 12.0), covert, name=f"wing_in_{side}")
                    r.box((x0, Y + 2.2, 3.2), (x1 - 1.0 * sgn if sgn > 0 else x1, Y + 3.0, 9.0), scap, name=f"covert_{side}")
                    xe = x0 if sgn < 0 else x1
                    with r.rot("z", w2 if sgn > 0 else -w2, (xe, Y + 0.9, 6)):
                        hx0, hx1 = (xe - 6.5, xe) if sgn < 0 else (xe, xe + 6.5)
                        r.box((hx0, Y - 0.1, 2.8), (hx1, Y + 1.7, 11.0), covert, name=f"wing_mid_{side}")
                        tip = hx0 if sgn < 0 else hx1
                        for i in range(5):  # pipe quills fanning back, stepped down, slots between
                            z0 = 2.8 + i * 1.75
                            ln = 7.0 - abs(i - 1) * 0.8
                            dy = -i * 0.25
                            qx0, qx1 = (tip - ln, tip + 0.5) if sgn < 0 else (tip - 0.5, tip + ln)
                            r.box((qx0, Y + 0.2 + dy, z0), (qx1, Y + 1.3 + dy, z0 + 1.1), quill, name=f"quill{i}_{side}")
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
    """Reed-bed boar (§7 polish, no hoglin box): a wedge body - tall humped shoulders with a bristle mane falling to
    narrow low hips - on short thin legs, a long tapering snout, ears laid back, a round throat sac that swells like a
    bullfrog's (the 'song'), and a pan-pipe crest: a graduated row of hollow reeds bound with cord standing over the
    shoulders. Attack: body pitched forward, head down with pipe tusks out, sac fully blown, hind legs kicking back.
    The reed king (king=True) adds a hanging moss mane, gnarled root feet, a pipe-reed crown and a longer crest."""
    r = Rig(f"{ident}_body", f"{ident}: wedge-bodied reed boar, pan-pipe crest, swelling throat sac, pipe tusks", tex=128)
    H = c["hide"]
    hide = mat(H, lay(on(SIDES_, lambda x, y, w, h: H[1] if (0 < y < h - 1 and (x + y) % 5 == 0) else
                         H[3] if (0 < y < h - 2 and (x + y) % 5 == 1 and y % 2 == 0) else None),
                      on("up", lambda x, y, w, h: c["bristle"] if x % 2 == 0 else None)), bottom=c["belly"][1])
    belly = mat(c["belly"], vstripes(c["belly"][0], 3))
    mane = mat([c["bristle"], c["bristle"], H[0], H[1]], lay(on(SIDES_, lambda x, y, w, h: H[1] if x % 2 else None), rag(1, 1)))
    reed = mat(c["reed"], lay(hstripes(c["reed"][0], 4), on("up", lambda x, y, w, h: c["hole"])))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        hoof = mat(c["hoof"])
        shin = mat(H[:3])
        # legs: short and thin; the attack braces the forelegs and kicks the hind legs back
        fl = [(4.4, 6.8, 0.6, 3.0, 6.5, 3.2, 1, hide, shin, hoof, 0), (9.2, 11.6, 0.6, 3.0, 6.5, 3.2, -1, hide, shin, hoof, 0)]
        hl = [(5.0, 7.4, 13.6, 16.0, 7.0, 3.6, -1, hide, shin, hoof, 0), (8.6, 11.0, 13.6, 16.0, 7.0, 3.6, 1, hide, shin, hoof, 0)]
        for l in fl:
            k.quad_legs(r, [l[:6] + (1 if atk else l[6],) + l[7:]], 22.5 if atk else sw, name=f"fleg{l[0]:.0f}")
        with r.rot("x", -22.5 if atk else 0, (8, 3, 2)):  # the hind legs hang on the pitched body
            for l in hl:
                k.quad_legs(r, [l[:6] + (1 if atk else l[6],) + l[7:]], -22.5 if atk else sw, name=f"hleg{l[0]:.0f}")
        if king:  # gnarled root feet: splayed toes over the hooves
            for i, (x, z) in enumerate(((5.6, 1.8), (10.4, 1.8), (6.2, 14.8), (9.8, 14.8))):
                if atk and z > 10:
                    continue
                for j, (dx, dz) in enumerate(((-1.6, -0.6), (1.6, -0.6), (0, -1.8))):
                    r.box((x + dx - 0.6, 0, z + dz - 0.6), (x + dx + 0.6, 0.9, z + dz + 0.6), mat(c["hoof"]), name=f"root{i}{j}")
        lean = 22.5 if atk else 0
        with r.rot("x", -lean, (8, 3, 2)):
            # wedge body: tall shoulders -> narrow low hips (corner-inset boxes round it off)
            r.box((3.4, 5.0, -1.0), (12.6, 15.0, 7.0), hide, name="chest")
            r.box((4.3, 4.4, -1.6), (11.7, 16.2, 6.4), hide, name="chest_r")
            r.box((4.0, 5.4, 6.5), (12.0, 13.6, 12.5), hide, name="mid")
            r.box((4.8, 6.0, 12.0), (11.2, 12.2, 16.8), hide, name="hips")
            r.box((5.6, 6.6, 16.4), (10.4, 11.2, 18.0), hide, name="rump")
            r.box((5.0, 4.6, 0.0), (11.0, 5.6, 12.0), belly, name="belly")
            r.box((7.5, 9.2, 17.8), (8.5, 10.2, 20.4), shin, name="tail")
            r.box((7.0, 8.0, 20.2), (9.0, 10.4, 21.2), mat(c["reed"]), name="tail_tuft")
            # bristle mane from the crown over the hump
            r.box((6.6, 15.6, -2.2), (9.4, 17.6, 6.0), mane, name="mane")
            r.box((7.0, 13.2, 6.0), (9.0, 14.8, 11.0), mane, name="mane_back")
            # pan-pipe crest: graduated hollow reeds, bound with cord
            crest = [(-0.6, 10), (0.8, 9), (2.2, 8), (3.6, 7), (5.0, 6), (6.4, 5), (7.8, 4)]
            if king:
                crest = [(z, hh * 1.5) for z, hh in crest] + [(9.2, 4.5), (10.6, 3.5)]
            with r.rot("x", 22.5, (8, 15.5, 3)):
                for i, (z, hh) in enumerate(crest):
                    x0 = 7.45 if i % 2 else 7.35
                    r.box((x0, 14.5, z), (x0 + 1.2, 15.5 + hh, z + 1.2), reed, name=f"reed{i}")
                    r.box((x0 - 0.15, 15.5 + hh - 1.0, z - 0.15), (x0 + 1.35, 15.5 + hh - 0.5, z + 1.35),
                          solid(c["reed_tip"]), name=f"reed_ring{i}")
                zb = crest[-1][0] + 1.3
                r.box((7.1, 17.0, -0.8), (8.9, 18.0, zb), mat(["leather.0", "leather.1", "leather.2"]), name="cord")
                if c.get("trim"):
                    r.box((7.0, 18.6, -0.9), (9.0, 19.2, zb * 0.6), solid(c["trim"]), name="cord_gold")
            if king:  # moss mane hanging from the chest and flanks
                for i, (x, z, ln) in enumerate(((3.2, 0.5, 6), (3.0, 3.5, 5), (12.0, 0.5, 6), (12.2, 3.5, 5), (5.0, -1.8, 7),
                                                (7.4, -2.0, 8), (9.8, -1.8, 7))):
                    r.box((x, 12.0 - ln, z), (x + 1.4, 12.5, z + 1.4), mat(c["moss"], rag(1, 1)), name=f"moss{i}")
            # head: long tapering skull, snout disc, laid-back ears
            with r.rot("x", 22.5 if atk else 0, (8, 10, -1)):
                eye = pts({(1, 1): c["eye"], (0, 1): c["glint"], (1, 0): H[0]}, ("east",))
                eye2 = pts({(-2, 1): c["eye"], (-1, 1): c["glint"], (-2, 0): H[0]}, ("west",))
                r.box((4.8, 6.6, -6.5), (11.2, 14.0, -0.5), mat(H, lay(eye, eye2, vstripes(c["bristle"], 3, 2))), name="skull")
                r.box((5.6, 6.4, -10.5), (10.4, 12.0, -6.0), mat(H), name="muzzle")
                r.box((6.4, 6.6, -13.0), (9.6, 10.2, -10.0), mat(H[1:]), name="snout")
                snout = rows({"_": {"o": c["hole"]}, "rows": ["....", ".o.o", "...."], "y": 0})
                r.box((6.1, 6.2, -13.8), (9.9, 10.6, -12.8), mat(c["snout"], snout), name="snout_disc")
                r.box((5.0, 5.6, -9.5), (11.0, 6.8, -2.0), mat(H[:3]), name="jaw")
                for side, x in (("l", 4.4), ("r", 9.6)):
                    with r.rot("x", 45, (x + 1, 13.5, -2.0)):
                        r.box((x, 13.0, -2.6), (x + 2.0, 18.0, -1.4), mat(H, rag(1, 1)), name=f"ear_{side}")
                # pipe tusks: ivory tubes curving up out of the jaw, dark finger holes
                tusk = mat(c["tusk"], on(SIDES_, lambda x, y, w, h: c["hole"] if (x == 0 and y in (1, 3)) else None))
                for side, x in (("l", 4.7), ("r", 10.1)):
                    r.box((x, 6.0, -10.2), (x + 1.2, 7.6, -9.0), mat(c["tusk"]), name=f"tusk_root_{side}")
                    with r.rot("x", 67.5 if atk else 22.5, (x + 0.6, 7.2, -9.6)):
                        r.box((x, 7.2, -10.2), (x + 1.2, 12.6, -9.0), tusk, name=f"tusk_{side}")
                        if c.get("trim"):
                            r.box((x - 0.15, 11.6, -10.35), (x + 1.35, 12.7, -8.85), solid(c["trim"]), name=f"tusk_ring_{side}")
                # throat sac: a round bulb under the jaw, blown full on the charge
                R = 5.2 if atk else 3.6
                sac = mat(c["sac"], on(SIDES_ + ("up", "down"), lambda x, y, w, h: c["sac"][0] if (x + 2 * y) % 5 == 0 else None))
                k.disc(r, (8, 5.6 - (0.8 if atk else 0), -4.8), R, 5.6 if atk else 4.6, sac, axis="x", name="sac")
                if king:
                    for i, (x, ln) in enumerate(((5.8, 6), (7.2, 8), (8.6, 7.5), (9.8, 5.5))):
                        r.box((x, 6.4 - ln, -11.0), (x + 1.3, 6.8, -9.6), mat(c["moss"], rag(1, 1)), name=f"beard{i}")
                    for i, (x, z, hh) in enumerate(((5.0, -5.0, 7), (6.6, -5.6, 9.5), (8.2, -5.8, 11), (9.8, -5.6, 9),
                                                    (11.0, -5.0, 6.5), (5.8, -2.0, 8), (10.2, -2.0, 8))):
                        r.box((x - 0.6, 13.8, z - 0.6), (x + 0.6, 13.8 + hh, z + 0.6),
                              mat(c["reed"], on(SIDES_, lambda X, Y, W, HH: c["hole"] if Y % 3 == 1 and X == 0 else None)), name=f"crown{i}")
                    r.box((4.6, 13.4, -6.6), (11.4, 14.4, -1.0), mat(["leather.0", "leather.1", "leather.2"]), name="crown_band")
                    r.box((10.4, 6.6, -10.6), (11.4, 8.6, -9.4), solid(c["accent"]), name="tusk_knot")
    k.ground(r)
    return r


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
    """Old hill ram (§7 polish, no sheep box): front-heavy like an argali bull - a shaggy cream fleece mantle over the
    shoulders and chest rising to a hump and hanging in fringe locks, bare short-haired brown loins and slim hips, long
    dark legs; head carried low with a Roman-nosed face, a long beard and two massive spiral horns, the left one
    cracked with a bell hanging from the crack (the cry that rang the village bell). Attack: head driven down with
    the horns forward, forelegs braced, hind legs shoving back."""
    r = Rig(f"{ident}_body", f"{ident}: front-heavy old ram, fleece mantle and hump, bare hips, low horned head, cracked horn bell", tex=128)
    fleece = curls(c)
    F = c["face"]
    hide = mat(F, lay(on(SIDES_, lambda x, y, w, h: F[1] if (x % 3 == 0 and y % 2 == 1) else None),
                      on("up", lambda x, y, w, h: F[0] if x == w // 2 else None)), bottom=c["muzzle"][0])
    leg_p = mat(F, vstripes(F[1], 2))
    lock = mat(c["fleece"], lay(rag(1, 1), on(SIDES_, lambda x, y, w, h: c["fleece"][1] if x % 2 else None)))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        hoof = mat(c["hoof"])
        fl = [(4.0, 6.6, 1.2, 3.8, 9, 4.5, 1, hide, leg_p, hoof, 0), (9.4, 12.0, 1.2, 3.8, 9, 4.5, -1, hide, leg_p, hoof, 0)]
        hl = [(4.8, 7.2, 13.8, 16.2, 10, 5.0, -1, hide, leg_p, hoof, 0), (8.8, 11.2, 13.8, 16.2, 10, 5.0, 1, hide, leg_p, hoof, 0)]
        if atk:
            for l in fl:
                k.quad_legs(r, [l[:6] + (1,) + l[7:]], 22.5, name=f"fleg{l[0]:.0f}")
            for l in hl:
                k.quad_legs(r, [l[:6] + (1,) + l[7:]], -22.5, name=f"hleg{l[0]:.0f}")
        else:
            k.quad_legs(r, fl + hl, sw)
        # bare loins and slim hips
        r.box((5.0, 8.6, 8.5), (11.0, 14.6, 17.0), hide, name="loins")
        r.box((5.4, 8.2, 15.0), (10.6, 14.2, 18.2), hide, name="rump")
        r.box((7.2, 12.2, 18.0), (8.8, 14.2, 19.8), mat(F[:3]), name="tail")
        with r.rot("x", -22.5 if atk else 0, (8, 8, 6)):
            # fleece mantle: shoulders + chest, hump, fringe locks
            r.box((2.4, 8.0, -1.6), (13.6, 18.4, 10.4), fleece, name="mantle")
            r.box((3.2, 7.2, -2.4), (12.8, 17.6, 9.6), fleece, name="mantle_r")
            r.box((3.6, 18.0, 0.0), (12.4, 21.0, 7.6), fleece, name="hump")
            r.box((5.0, 20.6, 1.6), (11.0, 22.2, 6.0), fleece, name="hump_top")
            r.box((4.0, 4.8, -3.2), (12.0, 10.0, 1.0), fleece, name="chest")
            for i, z in enumerate((0.5, 3.5, 6.5, 9.0)):
                for side, x in (("l", 2.2), ("r", 12.4)):
                    ln = 3.4 - (i % 2) * 1.0
                    r.box((x, 8.2 - ln, z), (x + 1.4, 8.4, z + 1.6), lock, name=f"lock_{side}{i}")
            for i, x in enumerate((4.4, 6.6, 8.8, 11.0)):
                r.box((x - 0.4, 3.2 + (i % 2), -3.6), (x + 1.0, 5.0, -2.2), lock, name=f"lock_f{i}")
        # head carried low and forward (rams down on the attack)
        with r.rot("x", 45 if atk else 0, (8, 13, -1.5)):
            r.box((4.6, 10.0, -5.0), (11.4, 17.2, 0.5), fleece, name="ruff")
            eye = lambda sd: pts({(1, 2): c["eye"], (2, 2): c["pupil"], (1, 1): F[0], (2, 1): F[0]}, (sd,))  # noqa: E731
            r.box((5.2, 9.2, -10.2), (10.8, 15.6, -3.8), mat(F, lay(eye("east"), eye("west"),
                  rows({"_": {"b": F[0]}, "rows": ["b....b"], "y": 1}))), name="head")
            r.box((5.9, 8.6, -13.0), (10.1, 13.4, -9.8), mat(c["muzzle"], pts({(1, 2): "ink.2", (-2, 2): "ink.2"}, ("north",))),
                  name="muzzle")
            r.box((6.5, 12.8, -12.4), (9.5, 14.6, -9.6), mat(F), name="nose_ridge")
            for i, (x, ln) in enumerate(((6.2, 5.5), (7.6, 7.0), (9.0, 5.5))):
                r.box((x - 0.1, 9.2 - ln, -11.2), (x + 1.3, 9.4, -9.6), lock, name=f"beard{i}")
            r.box((5.4, 15.2, -9.4), (10.6, 17.4, -4.4), fleece, name="forelock")
            for side, x0 in (("l", 2.8), ("r", 11.2)):
                r.box((x0, 12.6, -7.2), (x0 + 2.0, 13.8, -5.6), mat(F), name=f"ear_{side}")
            ram_horn(r, 1.8, 5.2, 15.6, -6.0, c, "l", cracked=True)
            ram_horn(r, 10.8, 14.2, 15.6, -6.0, c, "r")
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
GILDED = dict(BOAR, reed=["gold.1", "gold.2", "gold.3", "gold.4"], reed_tip="legendary.2", trim="gold.4", bristle="gold.2",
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

# humanoid mass pass (docs/modules/mob_remake.md §7): body id -> (width x, depth z, content height factor)
HUMANOID_MASS = {
    "field_bandit": (1.3, 1.25, 1.08),
    "field_bandit_archer": (1.3, 1.25, 1.1),
    "bandit_captain": (1.3, 1.25, 1.08),
    "bandit_duelist": (1.25, 1.2, 1.08),
    "bandit_king_bran": (1.18, 1.15, 1.0),
}
k.mb.MASS.update({f"{m}_body": v[:2] for m, v in HUMANOID_MASS.items()})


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
            y = k.body_yaml(b.id, ps * HUMANOID_MASS.get(ident, (1, 1, 1))[2] / b.scale_fit, frames, shadow=ex.get("shadow", 0.45), extra=ex.get("extra", ""),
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
