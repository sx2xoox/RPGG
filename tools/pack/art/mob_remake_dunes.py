#!/usr/bin/env python3
"""Region 3 "유리 사구" (Glass Dunes) monster remake (docs/modules/mob_remake.md §3.3, progress §6).

Every REMAKE-verdict dunes monster is rebuilt as one complete original rig model (head with face, body, limbs,
weapons and props baked into each frame - no vanilla body, no neck part). Variants share their base builder with a
palette / feature change. KEEP: prism_scorpion, prism_scorpion_dusk, prism_matriarch, sand_burrower (untouched).

Material language (mob_bodies.md §3.1, band D): bleached linen, sandstone / red sand ochre, brass, sea glass
(frost / cyan light steps), prism faces (white / sky / violet); motifs: layered cloth wraps, dangling straps,
angular glass crystals.

Run: python3 tools/pack/art/mob_remake_dunes.py [--no-preview] [--content]
  --content  rewrites the ``body:`` sections of these mobs in plugin/src/main/resources/content/mobs/*.yml
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_remake_kit_dt as k  # noqa: E402
from mob_remake_kit_dt import (Rig, border, chain, decal, flat, hbands, lit_flat, mat, on, ramp, rime, spots,  # noqa: E402,F401
                               streaks, tips, vbands, wraps)

ROOT = HERE.parents[2]
RP = ROOT / "resourcepack"
ITEMS = RP / "items" / "mob_remake_dunes.yml"
PREV = RP / "build" / "previews" / "mob_remake"
HEADER = ("Dunes monster remake (tools/pack/art/mob_remake_dunes.py, docs/modules/mob_remake.md): one standalone rig\n"
          "model per monster, head / limbs / props baked into every frame.")

# ------------------------------------------------------------------------------------------- shared tones
GLASS = ["frost.0@200", "cyan.3@190", "frost.1@185", "cyan.5@215"]
GLASS_SOLID = ["cyan.1", "cyan.2", "frost.0", "frost.1", "frost.2"]
PRISM = {"w": "parch.5", "s": "frost.1", "v": "vio.4", "e": "vio.2", "c": "cyan.3", "d": "cyan.2"}
BRASS = ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
LINEN = ["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"]
SAND = ["dye_ochre.0", "dye_ochre.1", "dye_ochre.2", "dye_ochre.3"]


def prism_shard(r, base, h, w=1.25, lean=22.5, axis="x", name="shard", tone="s", back="v"):
    """Angular glass crystal standing on ``base`` (x, y, z): a column with a bright facet and a narrower tip.
    tone = front facet, back = rear / right facets (prism: s + v; sea glass: s + c)."""
    side = {"north": PRISM[tone], "west": PRISM["w"], "south": PRISM[back], "east": PRISM[back]}

    def col(face, x, y, ww, hh):
        if face == "up":
            return PRISM["w"]
        if face == "down" or (hh >= 3 and y == hh - 1):
            return PRISM["e"]
        if x == 0 and face in ("north", "south"):
            return PRISM["w"]
        return side[face]
    bx, by, bz = base
    body_h = h * 0.68
    with r.lean(base, lean, axis):
        r.obox((bx, by + body_h / 2, bz), (w, body_h, w), col, name=name)
        r.obox((bx, by + body_h + (h - body_h) / 2, bz), (w * 0.5, h - body_h, w * 0.5),
               lit_flat(PRISM[tone], PRISM["w"]), name=name + "t")


# =========================================================================================== glass jackal
JACKAL = {
    "fur": ["dye_ochre.1", "dye_ochre.2", "parch.2", "parch.3"],
    "saddle": "ink.4", "saddle_hi": "dye_ochre.1",
    "belly": ["parch.2", "parch.3", "parch.4", "parch.5"],
    "leg": ["dye_ochre.0", "dye_ochre.1", "dye_ochre.2", "parch.2"],
    "ear_in": "hp.0", "nose": "ink.1", "eye": "legendary.2", "glint": "parch.5",
    "spot": None, "trim": None,
}
JACKAL_SPOTTED = dict(JACKAL, fur=["dye_ochre.1", "dye_ochre.2", "dye_ochre.3", "parch.4"], saddle="dye_ochre.0",
                      belly=["parch.3", "parch.4", "dye_linen.3", "parch.5"], spot="ink.4", trim="gold.3",
                      eye="frost.1")


def jackal(mob, c, note):
    """Desert jackal: greyhound-deep chest, tucked waist, long digitigrade legs, huge ears, long snout, a crest of
    sea-glass quills down the spine, a long low black-tipped brush tail. Frames: rest, a/b diagonal gait, atk bite
    lunge (nose down, jaws open, forelegs reaching, hind legs driving)."""
    r = Rig(mob, note, tex=256)
    sp = [spots(c["spot"], 2, ("east", "west", "up"), k=3, size=2)] if c["spot"] else []
    sad = c["saddle"]
    fur = mat(c["fur"], *sp, on("up", lambda x, y, w, h: sad if 1 <= x < w - 1 else c["saddle_hi"]),
              lambda f, x, y, w, h: sad if f in ("east", "west") and y == 0 else (
                  c["saddle_hi"] if f in ("east", "west") and y == 1 and x % 2 == 0 else None),
              streaks(c["fur"][1], 3, ("east", "west"), start=3, k=1),
              tips(c["belly"][2], 2, ("east", "west"), rows=1))
    chest_p = mat(c["fur"], *sp, on("up", lambda x, y, w, h: sad),
                  lambda f, x, y, w, h: (c["belly"][3] if y >= 2 and 1 <= x < w - 1 else c["belly"][2]) if f == "north" else None,
                  lambda f, x, y, w, h: sad if f in ("east", "west") and y == 0 else None,
                  tips(c["belly"][3], 2, ("east", "west", "north"), rows=1))
    belly = mat(c["belly"], tips(c["belly"][3], 2, k.SIDES, rows=1))
    leg = mat(c["leg"], lambda f, x, y, w, h: c["belly"][2] if f == "north" and x == 0 and y > 0 else None)
    paw = mat(["ink.2", "ink.3", "ink.4", "dye_ochre.0"])
    glass_tone = "s"

    poses = {
        #        front L, front R, hind L, hind R (swing deg, + forward), body pitch, head pitch, jaw
        "main": (0, 0, 0, 0, 0, 0, False),
        "a": (22.5, -22.5, -22.5, 22.5, 0, 0, False),
        "b": (-22.5, 22.5, 22.5, -22.5, 0, 0, False),
        "atk": (67.5, 45, -45, -67.5, -22.5, -22.5, True),
    }
    for fr, (fl, frr, hl, hr, pitch, hp, jaw) in poses.items():
        r.frame(fr)
        lift = 1.0 if fr == "atk" else 0.0
        with r.lean((8, 11, 8), pitch):
            # torso: deep chest -> tucked waist -> hips, scruff over the shoulders
            r.box((5.5, 7.5 + lift, -0.5), (10.5, 14.25 + lift, 5.5), chest_p, name="chest")
            r.box((5.75, 13.25 + lift, 0.0), (10.25, 15.0 + lift, 4.5), mat([sad, sad, c["saddle_hi"], c["fur"][1]],
                  tips(c["fur"][0], 2, k.SIDES, rows=1)), name="scruff")
            r.box((6.25, 9.75 + lift, 5.0), (9.75, 13.5 + lift, 11.25), fur, name="waist")
            r.box((5.5, 9.25 + lift, 10.75), (10.5, 14.0 + lift, 16.0), fur, name="hips")
            r.box((6.75, 8.75 + lift, 3.0), (9.25, 9.75 + lift, 9.0), belly, name="belly")
            # sea-glass quill crest along the spine, swept back
            for i, (z, h, y0) in enumerate(((0.75, 3.75, 15.0), (3.25, 4.25, 15.0), (5.75, 3.25, 13.5), (8.25, 2.75, 13.5),
                                            (10.75, 2.75, 14.0), (13.25, 2.0, 14.0))):
                prism_shard(r, (8, y0 + lift - 0.25, z), h, 1.25, 22.5, "x", f"q{i}", "s", "c" if i % 2 == 0 else "d")
            neck_top = r.pt(r.seg((8, 12.25 + lift, 1.25), 135, 5.0, 3.75, 4.0, fur, name="neck", ext=0.75))
            fl_top = [r.pt((6.6, 9.0 + lift, 2.5)), r.pt((9.4, 9.0 + lift, 2.5))]
            hl_top = [r.pt((6.5, 11 + lift, 13.5)), r.pt((9.5, 11 + lift, 13.5))]
            tail_top = r.pt((8, 12.75 + lift, 15.75))
        hx, hy, hz = neck_top
        with r.lean((8, hy, hz), pitch + hp):
            eye = decal([".E.E.", ".K.K."], {"E": c["eye"], "K": "ink.3"}, "north", top=1)
            skull = mat(c["fur"], eye, on("up", lambda x, y, w, h: sad if x == 2 else c["saddle_hi"] if x in (1, 3) else None),
                        lambda f, x, y, w, h: "ink.3" if f in ("east", "west") and y == 2 and x <= 1 else None)
            r.box((5.5, hy - 1.75, hz - 4.25), (10.5, hy + 2.75, hz + 0.75), skull, name="skull")
            # pale cheek ruffs
            r.box((4.75, hy - 2.0, hz - 2.25), (5.5, hy + 0.5, hz + 0.5), mat(c["belly"], tips(c["belly"][1], 2, k.SIDES)), name="cheekl")
            r.box((10.5, hy - 2.0, hz - 2.25), (11.25, hy + 0.5, hz + 0.5), mat(c["belly"], tips(c["belly"][1], 2, k.SIDES)), name="cheekr")
            # long tapering snout, black nose, pale lower jaw (drops open on the bite)
            snout = mat(c["fur"], on("up", lambda x, y, w, h: c["saddle_hi"] if x == 1 else None),
                        lambda f, x, y, w, h: c["belly"][3] if f in ("east", "west", "north") and y >= h - 1 else None)
            r.box((6.5, hy - 1.5, hz - 9.5), (9.5, hy + 1.0, hz - 4.0), snout, name="snout")
            r.box((7.0, hy - 0.25, hz - 10.25), (9.0, hy + 1.0, hz - 9.25), lit_flat("ink.1", "ink.3"), name="nose")
            with r.lean((8, hy - 1.5, hz - 4.0), -22.5 if jaw else 0):
                r.box((6.75, hy - 2.5, hz - 9.25), (9.25, hy - 1.5, hz - 4.0), mat(c["belly"]), name="jaw")
                if jaw:
                    r.box((7.0, hy - 1.75, hz - 9.0), (9.0, hy - 1.5, hz - 4.75), flat("hp.1"), name="tongue")
                    for i, x in enumerate((6.75, 8.75)):
                        r.box((x, hy - 1.5, hz - 9.25), (x + 0.5, hy - 0.75, hz - 8.75), flat("parch.5"), name=f"lfang{i}")
            for i, x in enumerate((6.75, 8.75)):
                r.box((x, hy - 2.25, hz - 9.25), (x + 0.5, hy - 1.5, hz - 8.75), flat("parch.5"), name=f"fang{i}")
            # tall ears tilted outward: dark backs and rims, a darker inner channel
            for s in (-1, 1):
                x0 = 5.25 if s < 0 else 8.75
                inner = lambda f, x, y, w, h: (c["fur"][0] if f == "north" and 1 <= y < h - 1 and x == (1 if s < 0 else 0) else None)
                ear = mat(c["fur"], inner, lambda f, x, y, w, h: sad if (y <= 1 and f != "down") or f == "south" else None)
                with r.lean((x0 + 1, hy + 2.75, hz - 1.5), -22.5 * s, "z"):
                    r.box((x0, hy + 2.5, hz - 2.25), (x0 + 2, hy + 8.0, hz - 0.75), ear, name=f"ear{s}")
            if c["trim"]:
                r.box((11.0, hy + 3.5, hz - 1.75), (11.75, hy + 4.5, hz - 1.0), lit_flat("gold.2", "gold.4"), name="earring")
        # legs: forelegs long and straight, hind legs digitigrade; the walk swings them in diagonal pairs
        for i, (s, sw) in enumerate(((-1, fl), (1, frr))):
            p = fl_top[i]
            if fr == "atk":
                end = chain(r, p, [(sw, 4.5, 2.0, 2.25, leg), (sw - 22.5, 4.5, 1.5, 1.5, leg)], name=f"fl{s}")
                r.obox((end[0], end[1], end[2] - 0.5), (2, 1, 2.5), paw, name=f"fpaw{s}")
            else:
                end = chain(r, p, [(sw, 4.5, 2.0, 2.25, leg), (sw * 0.5, None, 1.5, 1.5, leg)], name=f"fl{s}", ground=1.0)
                r.box((end[0] - 1.0, 0, end[2] - 2.0), (end[0] + 1.0, 1.0, end[2] + 0.5), paw, name=f"fpaw{s}")
        for i, (s, sw) in enumerate(((-1, hl), (1, hr))):
            p = hl_top[i]
            if fr == "atk":
                end = chain(r, p, [(22.5 + sw * 0.5, 4.5, 2.5, 3.25, fur), (-45 + sw, 4.0, 1.75, 1.75, leg),
                                   (-22.5 + sw, 4.0, 1.5, 1.5, leg)], name=f"hl{s}")
                r.obox((end[0], end[1] - 0.25, end[2] + 0.25), (2, 1, 2.5), paw, name=f"hpaw{s}", axis="x", ang=-45)
            else:
                end = chain(r, p, [(22.5 + sw, 4.5, 2.5, 3.25, fur), (-45 + sw, 4.0, 1.75, 1.75, leg),
                                   (sw * 0.5, None, 1.5, 1.5, leg)], name=f"hl{s}", ground=1.0)
                r.box((end[0] - 1.0, 0, end[2] - 2.25), (end[0] + 1.0, 1.0, end[2] + 0.25), paw, name=f"hpaw{s}")
        # long low brush tail, black tip; sways on the walk, streams out behind on the lunge
        tail_p = mat(c["fur"], tips(sad, 1, k.SIDES, rows=1))
        wag = {"a": 22.5, "b": -22.5}.get(fr, 0)
        with r.lean(tail_top, wag, "y"):
            t1 = r.seg(tail_top, -45 if fr != "atk" else -90, 4.5, 1.75, 1.75, mat(c["fur"]), name="tail0", ext=0.3)
            t2 = r.seg(t1, -22.5 if fr != "atk" else -67.5, 5.0, 2.75, 2.75, tail_p, name="tail1", ext=0.3)
            r.seg(t2, -22.5 if fr != "atk" else -67.5, 2.0, 2.25, 2.25, mat(["ink.2", "ink.3", "ink.4", sad]), name="tail2", ext=0.2)
    return r


# =========================================================================================== sand ghoul
def crust(ref, ref2, start=0.55, faces=k.SIDES):
    """Sand crusted onto the lower part of a face with a ragged edge (two tones)."""
    fs = set(faces)

    def o(face, x, y, w, h):
        if face not in fs:
            return None
        edge = int(h * start) + (k.H(x, 5) % 3) - 1
        if y > edge + 1:
            return ref2 if (x + y) % 3 == 0 else ref
        if y == edge + 1:
            return ref
        return None
    return o


GHOUL = {"robe": LINEN, "robe_dark": "dye_linen.0", "crust": "dye_ochre.2", "crust2": "dye_ochre.1",
         "skin": ["parch.0", "parch.1", "parch.2", "parch.3"], "glass": "cyan.4", "glass2": "frost.1",
         "sash": ["dye_ochre.0", "dye_ochre.1", "dye_ochre.2", "dye_ochre.3"], "trim": None}
WATERBEARER = dict(GHOUL, robe=["dye_ochre.0", "dye_ochre.1", "dye_ochre.2", "parch.3"], robe_dark="dye_ochre.0",
                   crust="parch.2", crust2="parch.1", sash=["cloth.0", "cloth.1", "cloth.2", "cloth.3"], trim="gold.3")


def ghoul(mob, c, note, yoke=False):
    """A pilgrim corpse half set in sand: hunched, neck bent forward, the hood dried onto the skull, a torn robe
    window showing ribs turned to glass, sand crusted up the shins and hem, long bony arms; the left hand still
    clutches an empty waterskin (or, waterbearer, both hands on a shoulder yoke with two clay jars).
    Frames: rest shamble, a/b dragging gait (the left leg drags), atk lunging two-handed grab, jaw dropped."""
    r = Rig(mob, note, tex=256)
    skin = mat(c["skin"], lambda f, x, y, w, h: c["skin"][1] if f in k.SIDES and (x + y) % 4 == 0 else None)
    robe = mat(c["robe"], crust(c["crust"], c["crust2"], 0.6), vbands(c["robe"][1], 3, 1, k.SIDES),
               tips(c["robe"][0], 2, k.SIDES, rows=1))
    robe_hi = mat(c["robe"], wraps(c["robe"][1], 6, k.SIDES, slope=-1), tips(c["robe"][1], 2, k.SIDES))
    shin = mat(c["skin"], crust(c["crust"], c["crust2"], 0.0), lambda f, x, y, w, h: c["robe"][1] if y < 2 else None)
    foot = mat(["dye_ochre.0", "dye_ochre.1", c["crust"], "parch.3"])
    window = decal(["........", ".KKKKKK.", ".KKKKKK.", "..KKKKK.", "..KKKK..", "...KK..."],
                   {"K": "ink.1"}, "north", top=0)
    torso = mat(c["robe"], window, wraps(c["robe"][1], 5, ("east", "west", "south")),
                lambda f, x, y, w, h: c["robe"][3] if f == "north" and x == 0 else None)
    sash = mat(c["sash"], tips(c["sash"][0], 2, k.SIDES))
    S = {"foot": (2.25, 1.25, 3.5), "shin": 6.0, "shin_w": 2.0, "thigh": 6.0, "thigh_w": 2.5, "leg_gap": 1.9,
         "pelvis": (6.5, 2.5, 4.25), "torso": (7.5, 8.0, 4.25), "waist": 6.0,
         "upper": 6.0, "upper_w": 2.25, "fore": 6.0, "fore_w": 1.75, "hand": (2.0, 2.75, 2.0),
         "neck": 1.75, "neck_w": 2.25, "neck_ang": -67.5, "neck_z": -0.5}
    P = {"thigh": robe_hi, "shin": shin, "foot": foot, "pelvis": robe, "waist": robe, "torso": torso,
         "upper": robe_hi, "fore": skin, "hand": mat(["parch.0", "parch.1", "parch.2", "ink.4"]), "neck": skin,
         "shoulder": robe_hi}

    def head(r, pts, open_mouth):
        nx, ny, nz = pts["neck"]
        cy, cz = ny + 3.0, nz - 1.25
        mouth = ["..NNN..", ".TTTTT."] if not open_mouth else [".TTTTT.", ".KKKKK."]
        face = decal(["......."] + [".KK.KK.", ".KG.GK.", "...N..."] + mouth[:1] + [mouth[1] if open_mouth else "..TTT.."],
                     {"K": "ink.1", "G": c["glass"], "N": "ink.2", "T": "parch.4"}, "north", top=0)
        r.box((4.5, cy - 3, cz - 3), (11.5, cy + 3, cz + 3), mat(c["skin"], face), name="skull")
        if open_mouth:
            r.box((5.5, cy - 4.25, cz - 3), (10.5, cy - 3, cz + 0.5), mat(c["skin"], decal([".TTT."], {"T": "parch.4"}, "north")),
                  name="jaw")
        # hood dried onto the skull: shell + face rim, the drape falls to the shoulders
        hood = mat(c["robe"], vbands(c["robe"][1], 3, 0, k.SIDES), tips(c["robe"][0], 2, k.SIDES, rows=1))
        r.box((3.75, cy - 3.25, cz - 2.5), (12.25, cy + 3.75, cz + 3.75), hood,
              faces=("south", "east", "west", "up", "down"), name="hood")
        r.box((3.75, cy + 2.5, cz - 3.5), (12.25, cy + 3.75, cz - 2.5), hood, name="hoodrim")
        r.box((3.75, cy - 3.25, cz - 3.5), (4.75, cy + 2.5, cz - 2.5), hood, name="hoodl")
        r.box((11.25, cy - 3.25, cz - 3.5), (12.25, cy + 2.5, cz - 2.5), hood, name="hoodr")
        r.box((4.5, cy - 6.0, cz + 2.25), (11.5, cy - 2.75, cz + 4.25), hood, name="drape")

    def under(r, pts):
        hy = pts["hip"][1]
        z = pts["hip"][2]
        # torn robe skirt to the knees, sand crusted
        for i, (x0, x1, z0, z1, ln) in enumerate(((4.5, 11.5, z - 2.75, z - 2.0, 6.5), (4.5, 11.5, z + 2.0, z + 2.75, 7.0),
                                                 (4.0, 4.75, z - 2.25, z + 2.25, 6.0), (11.25, 12.0, z - 2.25, z + 2.25, 5.5))):
            r.box((x0, hy - ln, z0), (x1, hy + 1.0, z1), robe, name=f"skirt{i}")
        r.box((4.25, hy + 0.75, z - 2.5), (11.75, hy + 2.0, z + 2.5), sash, name="sash")
        r.box((10.5, hy - 2.5, z - 2.75), (11.5, hy + 0.75, z - 2.25), sash, name="sashend")

    poses = {
        "main": {"leg_l": (0, -22.5), "leg_r": (22.5, 0), "lean": -22.5, "head": (22.5, 0),
                 "arm_l": (22.5, 0), "arm_r": (45, 22.5)},
        "a": {"leg_l": (-22.5, -22.5), "leg_r": (22.5, 0), "lean": -22.5, "head": (22.5, 22.5),
              "arm_l": (0, 0), "arm_r": (67.5, 45)},
        "b": {"leg_l": (22.5, 0), "leg_r": (-22.5, -22.5), "lean": -22.5, "head": (22.5, -22.5),
              "arm_l": (45, 22.5), "arm_r": (22.5, 0)},
        "atk": {"leg_l": (-22.5, -22.5), "leg_r": (45, 0), "lean": -22.5, "head": (45, 0),
                "arm_l": (112.5, 90), "arm_r": (112.5, 90)},
    }
    if yoke:
        for fr in ("main", "a", "b"):
            poses[fr]["arm_l"] = ("xy", 45, 135)
            poses[fr]["arm_r"] = ("xy", 45, 135)
            poses[fr]["head"] = (22.5, 0)
    for fr, pose in poses.items():
        r.frame(fr)
        hk = (lambda r, pts, fr=fr: head(r, pts, fr == "atk"))

        def over(r, pts, fr=fr):
            # glass ribs across the torn chest window
            cx, cy, cz = pts["chest"]
            with r.lean(pts["hip"], pose["lean"]):
                tt = pts["torso_top"]
                z0 = pts["hip"][2] - 2.125 - 0.25
                for i in range(3):
                    y = tt - 2.0 - i * 1.5
                    r.box((5.0 + i * 0.5, y - 0.5, z0), (10.5 - i * 0.25, y, z0 + 0.75),
                          lit_flat(c["glass2"], "parch.5") if i % 2 else lit_flat(c["glass"], c["glass2"]),
                          name=f"rib{i}", glow=6)
                r.box((7.75, tt - 6.0, z0 + 0.25), (8.5, tt - 0.75, z0 + 0.75), flat("parch.3"), name="sternum")
                if yoke:
                    # shoulder pole with two clay jars on ropes, brass rings (the elite gold point)
                    ty = tt + 0.5
                    zc = pts["hip"][2] + 0.75
                    r.box((-3.5, ty, zc - 0.75), (19.5, ty + 1.5, zc + 0.75), mat(["wood.0", "wood.1", "wood.2", "wood.3"]),
                          name="pole")
                    swing = {"a": 22.5, "b": -22.5, "atk": -22.5}.get(fr, 0)
                    for s, x in ((-1, -2.25), (1, 18.25)):
                        top = (x, ty, zc)
                        with r.lean(top, swing * s * (1 if fr != "atk" else -1)):
                            r.box((x - 0.25, ty - 4.0, zc - 0.25), (x + 0.25, ty, zc + 0.25), flat("dye_linen.1"), name=f"rope{s}")
                            jar = mat(["dye_ochre.0", "rust.1", "rust.2", "rust.3"], hbands("rust.1", 4, 1),
                                      lambda f, x_, y, w, h: c["trim"] if f in k.SIDES and y == 1 else None)
                            r.box((x - 2.0, ty - 9.5, zc - 2.0), (x + 2.0, ty - 4.0, zc + 2.0), jar, name=f"jar{s}")
                            r.box((x - 1.25, ty - 4.25, zc - 1.25), (x + 1.25, ty - 3.25, zc + 1.25),
                                  mat(["rust.1", "rust.2", "rust.3", "parch.3"]), name=f"jarneck{s}")
                            r.box((x - 1.5, ty - 10.25, zc - 1.5), (x + 1.5, ty - 9.5, zc + 1.5), flat("rust.1"), name=f"jarfoot{s}")
            if not yoke and fr != "atk":
                # the empty waterskin, still clutched
                hx, hy, hz = pts["hand_l"]
                r.box((hx - 0.25, hy - 2.0, hz - 0.25), (hx + 0.25, hy - 0.75, hz + 0.25), flat("leather.1"), name="skincord")
                r.box((hx - 1.75, hy - 6.25, hz - 1.25), (hx + 1.75, hy - 2.0, hz + 1.0),
                      mat(["leather.0", "leather.1", "leather.2", "leather.3"], hbands("leather.1", 3),
                          lambda f, x, y, w, h: "leather.0" if y >= h - 2 and f in k.SIDES else None), name="skin_bag")
                r.box((hx - 0.75, hy - 2.5, hz - 0.5), (hx + 0.75, hy - 1.75, hz + 0.25), flat("wood.2"), name="stopper")
            # long claws on both hands
            for side in ("l", "r"):
                hx, hy, hz = pts["hand_" + side]
                d = pts["dir_" + side]
                for i, dx in enumerate((-0.6, 0.0, 0.6)):
                    p0 = (hx + dx, hy + d[1] * 1.25, hz + d[2] * 1.25)
                    import math as _m
                    ang = _m.degrees(_m.atan2(-d[2], -d[1])) if (d[1] or d[2]) else 0
                    r.seg(p0, ang, 1.5, 0.5, 0.5, flat("parch.4" if i == 1 else "parch.3"), name=f"claw{side}{i}")
        k.biped(r, S, pose, P, head=hk, under=under, over=over)
    return r


# =========================================================================================== dune sniper
SNIPER = {"cloth": ["dye_ochre.1", "dye_ochre.2", "parch.2", "parch.3"], "strip": ["dye_ochre.0", "dye_ochre.1", "parch.1", "parch.2"],
          "wrap": ["leather.0", "leather.1", "leather.2", "leather.3"], "scarf": ["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"]}


def glass_bow(r, grip, up, drawn=None, name="bow"):
    """Long sea-glass bow: brass grip at ``grip``, limbs along ``up`` (yz angle of the upper limb) curving back to
    the tips, a dark string between the tips (or pulled back to ``drawn``)."""
    limb = mat(["cyan.1@230", "cyan.3@215", "frost.0@215", "frost.1@225"])
    tipc = lit_flat("frost.0", "parch.5")
    r.obox(grip, (1.25, 2.5, 1.25), mat(BRASS), axis="x", ang=up - 180, name=name + "grip")
    a = r.seg(grip, up, 5.0, 1.0, 1.25, limb, name=name + "u0", ext=0.2)
    ut = r.seg(a, up + 22.5, 4.5, 0.75, 1.0, limb, name=name + "u1", ext=0.15)
    b = r.seg(grip, up - 180, 5.0, 1.0, 1.25, limb, name=name + "l0", ext=0.2)
    lt = r.seg(b, up - 180 - 22.5, 4.5, 0.75, 1.0, limb, name=name + "l1", ext=0.15)
    r.obox(ut, (1.0, 1.0, 1.0), tipc, name=name + "ut")
    r.obox(lt, (1.0, 1.0, 1.0), tipc, name=name + "lt")
    string = flat("ink.3")
    if drawn is None:
        import math as _m
        dy, dz = ut[1] - lt[1], ut[2] - lt[2]
        ln = _m.hypot(dy, dz)
        ang = _m.degrees(_m.atan2(-dz, dy)) + 180
        r.seg(lt, 180 + _m.degrees(_m.atan2(dz, dy)) * -1 if False else ang - 180 + 180, ln, 0.25, 0.25, string, name=name + "str")
    else:
        for tag, t in (("a", ut), ("b", lt)):
            import math as _m
            dy, dz = drawn[1] - t[1], drawn[2] - t[2]
            ln = _m.hypot(dy, dz)
            ang = _m.degrees(_m.atan2(-dz, -dy))
            r.seg(t, ang, ln, 0.25, 0.25, string, name=name + "str" + tag)
    return ut, lt


def sniper(mob, c, note):
    """Dune ambusher: a lanky shape under layered sand-coloured cloth and hanging strips (lies in the sand), brass
    goggles with sea-glass lenses as the face, a scarf over the mouth, glass-tipped arrows in a back quiver and a long
    sea-glass bow. Frames: rest crouch (bow carried slanted), a/b stalking crouch-walk, atk kneeling full draw."""
    r = Rig(mob, note, tex=256)
    cloth = mat(c["cloth"], vbands(c["cloth"][1], 4, 2, k.SIDES), tips(c["strip"][1], 2, k.SIDES, rows=1))
    wrapl = mat(c["wrap"], wraps(c["wrap"][1], 3, k.SIDES))
    boots = mat(["leather.0", "leather.0", "leather.1", "leather.2"], hbands("leather.0", 99))
    torso = mat(c["cloth"], hbands(c["strip"][1], 3, 1, k.SIDES), lambda f, x, y, w, h: c["strip"][2] if f == "north" and x == w // 2 else None)
    S = {"foot": (2.25, 1.25, 3.75), "shin": 6.5, "shin_w": 2.0, "thigh": 6.5, "thigh_w": 2.5, "leg_gap": 1.9,
         "pelvis": (6.5, 2.5, 4.0), "torso": (7.0, 8.0, 4.0), "waist": 6.0, "upper": 6.0, "upper_w": 2.25,
         "fore": 5.5, "fore_w": 2.0, "hand": (2.0, 2.25, 2.0), "neck": 1.0, "neck_w": 2.5, "neck_ang": -22.5}
    P = {"thigh": cloth, "shin": wrapl, "foot": boots, "pelvis": cloth, "waist": torso, "torso": torso,
         "upper": cloth, "fore": wrapl, "hand": mat(c["wrap"]), "neck": mat(c["scarf"]), "shoulder": cloth}

    def strips(r, x0, x1, y, z, ln, name, every=1.0, lean=22.5, axis="x"):
        n = int((x1 - x0) / every) + 1
        for i in range(n):
            x = x0 + i * every
            L = ln * (0.6 + 0.4 * ((i * 7) % 5) / 4)
            with r.lean((x, y, z), lean, axis):
                r.box((x - 0.375, y - L, z - 0.25), (x + 0.375, y, z + 0.25),
                      mat(c["strip"] if i % 2 else c["cloth"], tips(c["strip"][0], 1, k.SIDES)), name=f"{name}{i}")

    def head(r, pts):
        nx, ny, nz = pts["neck"]
        cy, cz = ny + 3.0, nz - 0.5
        wrapf = mat(c["cloth"], wraps(c["strip"][1], 4, ("east", "west", "south", "up")))
        r.box((5.0, cy - 3.0, cz - 3.0), (11.0, cy + 3.0, cz + 3.0), wrapf, name="headwrap")
        # cowl over the top and back, ragged strips falling from it
        r.box((4.5, cy + 0.5, cz - 3.5), (11.5, cy + 3.75, cz + 3.5), cloth, faces=("up", "south", "east", "west", "north"), name="cowl")
        r.box((4.5, cy - 3.25, cz + 1.0), (11.5, cy + 0.5, cz + 3.75), cloth, name="cowlback")
        strips(r, 4.75, 11.25, cy - 3.0, cz + 3.5, 5.0, "cs", 1.3, 22.5)
        # goggles: strap, brass rims, sea-glass lenses (the face)
        r.box((4.75, cy - 0.25, cz - 3.25), (11.25, cy + 0.75, cz + 3.25), flat("leather.0"), name="strap")
        for s, x in ((-1, 5.25), (1, 8.75)):
            r.box((x - 0.25, cy - 1.5, cz - 3.75), (x + 2.25, cy + 1.25, cz - 3.0), mat(BRASS), name=f"rim{s}")
            lens = decal(["GW", "GG"], {"G": "cyan.4", "W": "parch.5"}, "north", top=0)
            r.box((x + 0.25, cy - 1.0, cz - 4.0), (x + 1.75, cy + 0.75, cz - 3.5), mat(["cyan.2", "cyan.3", "cyan.4", "cyan.5"], lens),
                  name=f"lens{s}", glow=9)
        # scarf over mouth and nose, its tail hanging at the back
        sc = mat(c["scarf"], hbands(c["scarf"][1], 2, 0, ("north", "east", "west")))
        r.box((4.75, cy - 3.25, cz - 3.5), (11.25, cy - 1.25, cz + 1.0), sc, name="scarf")
        r.box((9.0, cy - 7.5, cz + 2.75), (10.5, cy - 2.75, cz + 3.5), sc, name="scarftail")

    poses = {
        "main": {"leg_l": (45, -22.5), "leg_r": (22.5, -45), "lean": -22.5, "head": (22.5, 0),
                 "arm_l": (45, 67.5), "arm_r": (22.5, 0)},
        "a": {"leg_l": (67.5, 0), "leg_r": (0, -45), "lean": -22.5, "head": (22.5, 0),
              "arm_l": (45, 67.5), "arm_r": (45, 22.5)},
        "b": {"leg_l": (0, -45), "leg_r": (67.5, 0), "lean": -22.5, "head": (22.5, 0),
              "arm_l": (22.5, 45), "arm_r": (0, -22.5)},
        "atk": {"leg_l": (90, 0), "leg_r": (0, -90), "lean": 0, "head": (0, 0),
                "arm_l": (90, 90), "arm_r": (67.5, -112.5)},
    }
    for fr, pose in poses.items():
        r.frame(fr)

        def under(r, pts):
            hy, z = pts["hip"][1], pts["hip"][2]
            # layered cloth tails over the hips
            strips(r, 4.5, 11.5, hy + 1.0, z + 2.25, 6.0, "hs", 1.0, 22.5)
            strips(r, 4.75, 11.25, hy + 1.0, z - 2.25, 4.5, "fs", 1.4, -22.5)

        def over(r, pts, fr=fr):
            with r.lean(pts["hip"], pose["lean"]):
                tt = pts["torso_top"]
                z = pts["hip"][2]
                # shoulder mantle of strips + quiver across the back
                strips(r, 3.0, 13.0, tt + 0.25, z + 2.25, 7.0, "ms", 1.25, 22.5)
                r.box((3.25, tt - 1.5, z - 2.5), (12.75, tt + 0.75, z + 2.5), cloth, name="mantle")
                with r.lean((8, tt - 4, z + 3.25), 22.5, "z"):
                    r.box((6.75, tt - 9.0, z + 2.25), (9.25, tt + 0.5, z + 4.5), mat(c["wrap"], hbands(c["wrap"][0], 4, 1)), name="quiver")
                    for i, dx in enumerate((-0.6, 0.3, 0.9)):
                        r.box((7.75 + dx, tt + 0.5, z + 3.0 + i * 0.3), (8.25 + dx, tt + 2.5 + i * 0.5, z + 3.5 + i * 0.3),
                              flat("wood.2"), name=f"shaft{i}")
                        r.box((7.5 + dx, tt + 2.5 + i * 0.5, z + 2.9 + i * 0.3), (8.5 + dx, tt + 3.75 + i * 0.5, z + 3.6 + i * 0.3),
                              lit_flat("cyan.3", "frost.1"), name=f"fletch{i}")
            hl, hr = pts["hand_l"], pts["hand_r"]
            if fr == "atk":
                glass_bow(r, hl, 180, drawn=hr)
                # arrow from the drawing hand past the bow, glass head
                import math as _m
                ln = abs(hr[2] - hl[2]) + 3.0
                r.box((hl[0] - 0.25, hr[1] - 0.25, hl[2] - 3.0), (hl[0] + 0.25, hr[1] + 0.25, hr[2]), flat("wood.2"), name="arrow")
                r.box((hl[0] - 0.5, hr[1] - 0.5, hl[2] - 4.5), (hl[0] + 0.5, hr[1] + 0.5, hl[2] - 3.0), lit_flat("cyan.3", "frost.2"),
                      name="arrowhead", glow=7)
            else:
                glass_bow(r, hl, 157.5 if fr != "b" else 135)
        k.biped(r, S, pose, P, head=head, under=under, over=over)
    return r


# =========================================================================================== salt widow
WIDOW = {"dress": ["ink.1", "ink.2", "ink.3", "ink.5"], "lace": ["dye_slate.0", "dye_slate.1", "dye_slate.2", "dye_slate.3"],
         "salt": "parch.5", "salt2": "dye_linen.3", "salt3": "frost.2", "skin": ["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"],
         "rare": "vio.3"}


def salt_hem(start):
    """Salt crust from the hem up to ``start`` (fraction of the face height from the top), ragged edge, clean tones."""
    def o(face, x, y, w, h):
        if face not in k.SIDES:
            return None
        edge = int(h * start) + (1 if k.H(x, 9) % 3 == 0 else 0) - (1 if k.H(x, 4) % 4 == 0 else 0)
        if y > edge:
            return WIDOW["salt"] if y > edge + 1 or x % 2 else WIDOW["salt2"]
        if y == edge:
            return WIDOW["salt2"] if x % 2 == 0 else None
        return None
    return o


def salt_cluster(r, base, n, name, size=1.25, lean=0, axis="x"):
    """A growth of salt cubes (white / pale frost) round ``base``."""
    bx, by, bz = base
    cols = (WIDOW["salt"], WIDOW["salt3"], WIDOW["salt2"])
    offs = ((0, 0, 0), (0.9, -0.3, 0.5), (-0.8, -0.2, 0.3), (0.3, -0.4, -0.8), (-0.4, 0.2, 0.9))
    with r.lean(base, lean, axis):
        for i in range(n):
            ox, oy, oz = offs[i % len(offs)]
            sz = size * (1.0 if i == 0 else 0.75)
            h = sz * (1.8 if i == 0 else 1.3)
            r.obox((bx + ox, by + oy + h / 2, bz + oz), (sz, h, sz), lit_flat(cols[(i + 1) % 3], cols[i % 3]),
                   name=f"{name}{i}")


def widow(mob, c, note):
    """A widow in black mourning silk turning to salt: crystallised lace veil over a pale weeping face, salt crust
    climbing the floor-length skirt and its trailing train, salt growths on shoulder and hip, a violet mourning brooch
    (champion mark), a dead salt-white bouquet. Frames: rest, a/b gliding sway, atk clawing rush (veil streams)."""
    r = Rig(mob, note, tex=256, feet=-4.0)
    silk = mat(c["dress"], vbands(c["dress"][2], 3, 1, k.SIDES))
    lace = mat(c["lace"], lambda f, x, y, w, h: c["lace"][3] if f in k.SIDES and (x + y) % 2 == 0 and y < 2 else None)
    bodice = mat(c["dress"], decal(["..WW..", "...W..", "..LL.."], {"W": c["salt2"], "L": c["lace"][2]}, "north", top=0),
                 lambda f, x, y, w, h: c["lace"][2] if f == "north" and x in (0, w - 1) else None)
    skin = mat(c["skin"])
    S = {"foot": (2, 1, 3), "shin": 6.0, "shin_w": 2, "thigh": 6.0, "thigh_w": 2.5, "no_legs": True,
         "pelvis": (6.0, 2.5, 4.0), "torso": (6.5, 8.5, 4.0), "waist": 5.0, "upper": 5.5, "upper_w": 2.0,
         "fore": 5.5, "fore_w": 1.75, "hand": (1.75, 2.25, 1.75), "neck": 1.5, "neck_w": 2.0}
    P = {"thigh": silk, "shin": silk, "foot": silk, "pelvis": silk, "waist": bodice, "torso": bodice,
         "upper": lace, "fore": silk, "hand": skin, "neck": skin, "shoulder": silk}

    def head(r, pts, rush):
        nx, ny, nz = pts["neck"]
        cy, cz = ny + 3.0, nz
        face = decal(["......", ".KK.KK", ".KW.WK", ".T...T", ".T.MM.", "......"],
                     {"K": "ink.1", "W": "parch.5", "T": "ink.3", "M": "ink.2"}, "north", top=0)
        r.box((5.25, cy - 3.0, cz - 2.75), (10.75, cy + 3.0, cz + 2.75), mat(c["skin"], face), name="face")
        r.box((6.0, cy - 0.5, cz + 2.5), (10.0, cy + 3.5, cz + 4.5), mat(["ink.1", "ink.2", "ink.3", "ink.4"]), name="bun")
        # crystallised veil: translucent lace shell open at the face, falling to the shoulders (streams back on the rush)
        veil = mat(["dye_slate.0@200", "dye_slate.1@170", "dye_slate.2@150", "parch.4@190"],
                   lambda f, x, y, w, h: "parch.5@225" if f in k.SIDES and x % 2 == 0 and y % 3 == 1 else None,
                   tips("parch.5@235", 2, k.SIDES, rows=1))
        r.box((4.5, cy + 2.25, cz - 3.5), (11.5, cy + 4.0, cz + 3.5), veil, name="veiltop")
        with r.lean((8, cy + 3.0, cz + 2.0), -22.5 if rush else 0):
            r.box((4.25, cy - 9.0, cz - 3.0), (5.0, cy + 3.0, cz + 3.25), veil, name="veill")
            r.box((11.0, cy - 9.0, cz - 3.0), (11.75, cy + 3.0, cz + 3.25), veil, name="veilr")
            r.box((4.25, cy - 10.0, cz + 3.25), (11.75, cy + 3.0, cz + 4.0), veil, name="veilb")
        r.box((5.0, cy + 1.75, cz - 3.75), (11.0, cy + 2.5, cz - 3.0), veil, name="veilrim")
        # salt tiara
        for i, (x, h) in enumerate(((6.0, 1.5), (8.0, 2.5), (10.0, 1.5))):
            r.obox((x, cy + 4.0 + h / 2, cz - 1.5), (1.0, h, 1.0), lit_flat(c["salt3"], c["salt"]), name=f"tiara{i}")

    poses = {
        "main": {"lean": 0, "head": (0, 0), "arm_l": (22.5, 45), "arm_r": (22.5, 67.5)},
        "a": {"lean": 0, "head": (0, 22.5), "arm_l": (0, 22.5), "arm_r": (22.5, 67.5)},
        "b": {"lean": 0, "head": (0, -22.5), "arm_l": (22.5, 45), "arm_r": (0, 45)},
        "atk": {"lean": -22.5, "head": (22.5, 0), "arm_l": (112.5, 90), "arm_r": (90, 67.5)},
    }
    for fr, pose in poses.items():
        r.frame(fr)
        sway = {"a": 0.75, "b": -0.75}.get(fr, 0.0)

        def skirt(r, pts, fr=fr, sway=sway):
            hy, z = pts["hip"][1], pts["hip"][2]
            # floor-length skirt in three widening tiers (never leans: it stands on the floor), the salt crust
            # climbing from the hem with a ragged edge, the train dragged behind
            tiers = ((hy + 0.75, hy - 4.0, 7.5, 5.5, 0.0, None), (hy - 4.0, hy - 8.0, 9.5, 7.5, 0.5, 0.75),
                     (hy - 8.0, 0.0, 11.5, 10.0, 1.5, 0.45))
            for i, (y1, y0, w, d, back, start) in enumerate(tiers):
                ov = [salt_hem(start)] if start is not None else []
                p = mat(c["dress"], *ov, vbands(c["dress"][2], 3, i, k.SIDES), tips(c["dress"][0], 2, k.SIDES))
                xo = sway * (i / 2)
                r.box((8 - w / 2 + xo, y0, z - d / 2 + back * 0.3), (8 + w / 2 + xo, y1, z + d / 2 + back), p, name=f"tier{i}")
            r.box((5.0 + sway, 0.0, z + 5.5), (11.0 + sway, 1.5, z + 11.5), mat(["dye_linen.1", "dye_linen.2", c["salt2"], c["salt"]],
                  salt_hem(0.0)), name="train")
            salt_cluster(r, (13.25 + sway, 2.0, z - 1.5), 4, "hipsalt", 1.5, -22.5, "z")
            salt_cluster(r, (3.25 + sway, 0.5, z + 3.0), 3, "hemsalt", 1.25, 22.5, "z")

        def over(r, pts, fr=fr, skirt=skirt):
            skirt(r, pts)
            with r.lean(pts["hip"], pose["lean"]):
                tt = pts["torso_top"]
                z = pts["hip"][2]
                # salt crust growing out of the left shoulder, lace collar, violet brooch
                salt_cluster(r, (3.75, tt - 0.25, z), 5, "shsalt", 1.5, 22.5, "z")
                r.box((5.25, tt - 1.25, z - 2.5), (10.75, tt + 0.25, z + 2.5), lace, name="collar")
                r.box((7.25, tt - 2.75, z - 2.5), (8.75, tt - 1.25, z - 2.0), lit_flat("vio.2", c["rare"]), name="brooch", glow=8)
            if fr != "atk":
                hx, hy, hz = pts["hand_r"]
                # the dead bouquet: dark stems, salt-white blooms
                r.box((hx - 0.5, hy - 1.5, hz - 0.5), (hx + 0.5, hy + 3.5, hz + 0.5), flat("wood.1"), name="stems")
                for i, (dx, dy, dz) in enumerate(((0, 4.0, 0), (-1.0, 3.25, 0.5), (1.0, 3.5, -0.5), (0.25, 3.0, -1.0))):
                    r.obox((hx + dx, hy + dy, hz + dz), (1.5, 1.25, 1.5), lit_flat(c["salt2"], c["salt"]), name=f"bloom{i}")
            # long pale fingers
            for side in ("l", "r"):
                hx, hy, hz = pts["hand_" + side]
                d = pts["dir_" + side]
                import math as _m
                ang = _m.degrees(_m.atan2(-d[2], -d[1]))
                for i, dx in enumerate((-0.5, 0.5)):
                    r.seg((hx + dx, hy + d[1] * 1.0, hz + d[2] * 1.0), ang, 1.5, 0.5, 0.5, flat(c["skin"][3]), name=f"fing{side}{i}")
        k.biped(r, S, pose, P, head=lambda r, pts, fr=fr: head(r, pts, fr == "atk"), over=over)
    return r


# =========================================================================================== glass wraith
def glass_pane(tone, crack="parch.5@235", a=170):
    """Translucent sea glass with lit rims and sparse bright crack ticks."""
    base = {"cyan": ["cyan.1", "cyan.2", "cyan.3", "cyan.4"], "frost": ["frost.0", "cyan.3", "frost.1", "frost.2"],
            "vio": ["vio.1", "vio.2", "vio.3", "vio.4"], "gold": ["gold.1", "gold.2", "gold.3", "gold.4"]}[tone]
    refs = [f"{r}@{a}" for r in base]

    def ck(face, x, y, w, h):
        if face in k.SIDES and w >= 3 and h >= 3:
            if (x == (y + k.H(w, h, 2) % 3) % w and y % 2 == 0) and k.H(x, y, 5) % 3 == 0:
                return crack
        return None
    return mat(refs, ck)


def mirror_face(eye, rim=None):
    rows = ["......", ".KK.KK", ".KE.EK", "......", ".C..C.", "..CCC."]
    key = {"K": "ink.1", "E": eye, "C": "dye_slate.1"}
    pr = [decal(rows, key, "north", top=0)]
    if rim:
        pr.append(border(rim, ("north",)))
    return mat(["dye_slate.1", "dye_slate.3", "frost.1", "frost.2"], *pr,
               lambda f, x, y, w, h: "frost.2" if f == "north" and x + y == w - 1 else None)


def wraith(mob, note, lord=False):
    """Glass wraith: a cracked sea-glass bottle torso with a sand storm trapped inside, a mirror-shard face on a
    faceted glass skull rising from the broken bottle neck, thin glass arms with long talons, the body trailing off
    into a sand vortex (floats, no legs). Lord: stained-glass mantle fanned behind the shoulders, a prism crown, a gold
    rimmed face, a glowing prism heart. Frames: rest, b (float sway), atk (lunge with talons / lord: beam cast)."""
    r = Rig(mob, note, tex=256, feet=-3.0)
    sand = mat(SAND, hbands("dye_ochre.1", 3, 0, k.SIDES), tips("dye_ochre.0", 2, k.SIDES))
    sand_hi = mat(["dye_ochre.1", "dye_ochre.2", "dye_ochre.3", "parch.4"], hbands("dye_ochre.2", 2, 1, k.SIDES))
    shell = glass_pane("frost", a=115)
    arm = mat(["cyan.1@225", "cyan.2@225", "cyan.3@220", "frost.1@230"])
    talon = lit_flat("frost.0", "parch.5")
    eye = "vio.4" if lord else "cyan.5"
    for fr in ("main", "b", "atk"):
        r.frame(fr)
        tw = {"main": 22.5, "b": -22.5, "atk": 0}[fr]
        lean = -22.5 if (fr == "atk" and not lord) else 0
        # sand vortex tail: stacked turning bands narrowing to the point
        for i, (y0, w, ox, oz) in enumerate(((1.5, 1.5, 0.5, 0.5), (3.0, 2.5, -0.5, 0.75), (4.5, 3.5, 0.5, -0.5),
                                             (6.0, 4.5, -0.25, 0.25), (7.5, 5.5, 0.25, 0.0))):
            sgn = 1 if i % 2 == 0 else -1
            r.box((8 - w / 2 + ox, y0, 8 - w / 2 + oz), (8 + w / 2 + ox, y0 + 1.75, 8 + w / 2 + oz), sand if i % 2 else sand_hi,
                  axis="y", ang=tw * sgn, name=f"vortex{i}")
        with r.lean((8, 9, 8), lean):
            # bottle torso: translucent shell, a sand storm trapped inside, shoulders and the broken neck
            storm = mat(["dye_ochre.2", "dye_ochre.3", "parch.4", "parch.5"], wraps("dye_ochre.2", 3, k.SIDES))
            r.box((8 - 2.25, 9.5, 8 - 1.75), (8 + 2.25, 15.5, 8 + 1.75), storm, axis="y", ang=tw, name="storm")
            if lord:
                r.box((7.0, 11.0, 7.0), (9.0, 13.5, 9.0), lit_flat("holy.0", "holy.2"), name="heart", glow=15)
            r.box((4.0, 9.0, 5.0), (12.0, 17.0, 11.0), shell, name="bottle")
            r.box((5.0, 17.0, 6.0), (11.0, 18.5, 10.0), shell, name="bshoulder")
            r.box((6.0, 18.5, 6.5), (10.0, 19.75, 9.5), glass_pane("frost", a=190), name="bneck")
            for i, (x, z, h) in enumerate(((6.0, 6.5, 1.5), (9.25, 6.5, 2.25), (6.0, 8.75, 2.0), (9.5, 9.0, 1.25))):
                r.box((x, 19.75, z), (x + 0.75, 19.75 + h, z + 0.75), lit_flat("cyan.3@220", "frost.2@235"), name=f"jag{i}")
            # faceted glass skull with the mirror-shard face
            hp = 22.5 if fr == "atk" and not lord else 0
            with r.lean((8, 20.0, 8), hp):
                face = mirror_face(eye, "gold.3" if lord else None)
                r.box((5.25, 20.0, 5.0), (10.75, 25.0, 10.0), face, name="skull")
                r.box((5.75, 25.0, 5.75), (10.25, 25.75, 9.5), lit_flat("frost.0", "frost.2"), name="crownplate")
                r.box((5.0, 20.5, 4.75), (11.0, 21.0, 5.0), flat("dye_slate.1"), name="jawline")
                if lord:
                    for i, (x, h, ln) in enumerate(((5.5, 3.0, 22.5), (7.0, 4.5, 0), (9.0, 4.5, 0), (10.5, 3.0, -22.5))):
                        prism_shard(r, (x + 0.5 if x < 8 else x - 0.5, 25.5, 6.75), h, 1.25, ln, "z", f"crown{i}", "s", "v")
                    prism_shard(r, (8.0, 25.5, 6.5), 6.0, 1.5, 0, "z", "crownc", "s", "v")
            # arms: thin glass, long talons
            if lord and fr == "atk":
                arms = ((-1, 135, 157.5), (1, 135, 157.5))
            elif fr == "atk":
                arms = ((-1, 90, 90), (1, 90, 90))
            elif fr == "b":
                arms = ((-1, 22.5, 45), (1, 45, 67.5))
            else:
                arms = ((-1, 45, 67.5), (1, 22.5, 45))
            for s, ua, fa in arms:
                sh = (8 + s * 4.75, 16.5, 8)
                r.obox(sh, (2.0, 2.0, 2.0), glass_pane("frost", a=200), name=f"sh{s}")
                el = r.seg(sh, ua, 4.25, 1.25, 1.25, arm, name=f"up{s}", ext=0.2)
                hd = r.seg(el, fa, 4.0, 1.25, 1.25, arm, name=f"fo{s}", ext=0.2)
                r.obox(hd, (1.75, 1.5, 1.75), arm, axis="x", ang=fa, name=f"pa{s}")
                for i, spread in enumerate((-22.5, 0, 22.5)):
                    with r.lean(hd, spread, "y"):
                        r.seg(hd, fa, 3.0, 0.5, 0.5, talon, name=f"tal{s}{i}")
            if lord:
                # stained-glass mantle: panes fanned behind the shoulders, lead lines, gold rims
                panes = (("cyan", -45, 6.5), ("vio", -22.5, 8.0), ("gold", 0, 9.0), ("vio", 22.5, 8.0), ("cyan", 45, 6.5))
                for i, (tone, ang, ln) in enumerate(panes):
                    lead = lambda f, x, y, w, h: "gold.1@235" if f in k.SIDES and y % 4 == 3 else None
                    pane = mat([f"{t}@185" for t in {"cyan": ["cyan.1", "cyan.2", "cyan.3", "cyan.4"],
                                                    "vio": ["vio.1", "vio.2", "vio.3", "vio.4"],
                                                    "gold": ["gold.1", "gold.2", "gold.3", "gold.4"]}[tone]], lead,
                               border("gold.3", k.SIDES))
                    base = (8 + ang / 22.5 * 1.25, 16.0, 11.5)
                    with r.lean(base, -ang, "z"):
                        with r.lean(base, 22.5, "x"):
                            r.box((base[0] - 1.5, 16.0, 11.0), (base[0] + 1.5, 16.0 + ln, 11.75), pane, name=f"pane{i}")
                # the prism held aloft between the hands on the cast
                if fr == "atk":
                    prism_shard(r, (8, 27.5, 1.0), 5.0, 2.25, 0, "x", "castprism", "s", "v")
            # loose shards drifting beside the body
            for i, (x, y, z, h) in enumerate(((1.5, 12.0, 9.0, 2.5), (14.5, 10.0, 7.0, 2.0)) if lord else ()):
                yy = y + (0.75 if fr == "b" else 0)
                prism_shard(r, (x, yy, z), h, 1.0, 22.5 * (1 if i % 2 else -1), "z", f"drift{i}", "s", "c")
    return r


def wraith_orbit():
    """Wraith lord's spinning satellite: four mirror shards on a wide ring (spin part)."""
    r = Rig("wraith_lord_orbit", "wraith lord orbit: four mirror shards circling (spin part)", tex=64)
    r.frame("main")
    for i, (x, z) in enumerate(((8, -6), (22, 8), (8, 22), (-6, 8))):
        prism_shard(r, (x, 6.0, z), 5.0, 1.5, 22.5 if i % 2 else -22.5, "x" if i % 2 else "z", f"o{i}", "s", "v")
    return r


# =========================================================================================== laughing whirl
PORCELAIN = ["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"]


def sand_breeze(mob, note):
    """Laughing whirl: a sand funnel twisting up into a hooded cloud that wears a cracked porcelain mask with a huge
    painted grin; two sand streams for arms end in clawed sand hands; spark-yellow pupils glow in the crescent eyes.
    The asymmetric ribbon of sand around it is a separate spinning part. Frames: rest, b (twist), atk (cast: mask
    thrown back laughing, arms flung up, bands flaring)."""
    r = Rig(mob, note, tex=256)
    sand = mat(SAND, hbands("dye_ochre.1", 3, 0, k.SIDES), tips("dye_ochre.0", 2, k.SIDES))
    sand2 = mat(["dye_ochre.1", "dye_ochre.2", "dye_ochre.3", "parch.4"], hbands("dye_ochre.2", 2, 1, k.SIDES),
                tips("dye_ochre.1", 2, k.SIDES))
    for fr in ("main", "b", "atk"):
        r.frame(fr)
        tw = {"main": 22.5, "b": -22.5, "atk": 45}[fr]
        # funnel: twisting stacked bands widening upward
        for i in range(7):
            y0 = 1.0 + i * 2.25
            w = 2.0 + i * 1.15
            ox = (0.75, -0.5, 0.25, -0.75, 0.5, -0.25, 0.0)[i]
            r.box((8 - w / 2 + ox, y0, 8 - w / 2), (8 + w / 2 + ox, y0 + 2.5, 8 + w / 2), sand2 if i % 2 else sand,
                  axis="y", ang=(22.5 if (i % 2 == 0) != (fr == "b") else -22.5) * (2 if fr == "atk" and i > 3 else 1),
                  name=f"fun{i}")
        # sand streaks spiralling up the funnel (asymmetric bands)
        for i, (x, y, z, ang) in enumerate(((4.0, 6.0, 6.0, 45), (12.0, 10.0, 9.0, -45), (3.5, 13.0, 10.0, 22.5))):
            r.box((x - 2.5, y, z - 0.5), (x + 2.5, y + 1.0, z + 0.5), sand2, axis="z", ang=ang if fr != "b" else -ang, name=f"band{i}")
        # hooded cloud head
        laugh = 22.5 if fr == "atk" else 0
        with r.lean((8, 17.5, 8.5), laugh):
            r.box((3.5, 16.5, 5.5), (12.5, 25.5, 12.5), mat(["dye_ochre.1", "dye_ochre.2", "dye_ochre.3", "parch.4"],
                  hbands("dye_ochre.2", 3, 0, k.SIDES), tips("dye_ochre.1", 2, k.SIDES)), name="cloud")
            r.box((4.5, 25.5, 6.5), (11.5, 27.0, 11.5), sand2, name="cloudtop")
            r.box((6.5, 27.0, 8.0), (9.5, 28.5, 10.5), sand, name="cloudtuft")
            # porcelain mask: crescent eyes with spark pupils, a huge grin, painted glaze marks, a crack
            mask_rows = ["........", ".PP..PP.", "PEEPPEEP", "........", "........",
                         "M......M", ".MTTTTM.", "..MMMM.."]
            key = {"P": "cyan.2", "E": "ink.1", "M": "ink.1", "T": "parch.5"}
            mask = mat(PORCELAIN, decal(mask_rows, key, "north", top=0),
                       lambda f, x, y, w, h: "dye_ochre.2" if f == "north" and y in (3, 4) and x in (0, 1, w - 2, w - 1) else None,
                       lambda f, x, y, w, h: "dye_slate.1" if f == "north" and ((x == 5 and y == 0) or (x == 6 and y == 1)) else None)
            r.box((4.0, 17.0, 4.25), (12.0, 25.0, 5.5), mask, name="mask")
            for i, x in enumerate((5.0, 9.0)):
                r.box((x + 0.5, 22.0, 4.0), (x + 1.5, 23.0, 4.25), flat("lightning.1"), name=f"spark{i}", glow=12)
        # sand-stream arms ending in clawed hands
        arms = {"main": ((-1, ("xy", 45, 22.5)), (1, ("xy", 45, 67.5))),
                "b": ((-1, ("xy", 45, 67.5)), (1, ("xy", 45, 22.5))),
                "atk": ((-1, ("xy", 135, 157.5)), (1, ("xy", 135, 157.5)))}[fr]
        for s, (_, ua, fa) in arms:
            sh = (8 + s * 5.5, 16.5, 8.5)
            el = r.seg(sh, ua * s, 4.5, 2.5, 2.5, sand, plane="xy", name=f"aup{s}", ext=0.3)
            hd = r.seg(el, fa * s, 4.0, 1.75, 1.75, sand2, plane="xy", name=f"afo{s}", ext=0.3)
            r.obox(hd, (2.25, 2.25, 2.25), sand, name=f"ahand{s}")
            import math as _m
            for i, dz in enumerate((-0.75, 0.0, 0.75)):
                r.seg((hd[0], hd[1], hd[2] + dz), fa * s + 22.5 * s, 2.0, 0.6, 0.6, flat("dye_ochre.3"), plane="xy", name=f"aclaw{s}{i}")
    return r


def sand_breeze_band():
    """The laughing whirl's spinning sand ribbon: three uneven arcs at different heights (spin part)."""
    r = Rig("sand_breeze_band", "laughing whirl ribbon: three uneven sand arcs (spin part)", tex=64)
    r.frame("main")
    band = mat(["dye_ochre.1@230", "dye_ochre.2@230", "dye_ochre.3@230", "parch.4@235"], tips("dye_ochre.1@220", 2, k.SIDES))
    for i, (x, y, z, w, ang) in enumerate(((8, 4.0, -1.0, 9, 0), (17.5, 8.0, 8, 7, 90), (8, 1.5, 17.0, 6, 0), (-1.5, 6.0, 8, 5, 90))):
        r.box((x - w / 2, y, z - 0.5), (x + w / 2, y + 1.0, z + 0.5), band, axis="y", ang=ang, name=f"arc{i}")
    return r


# =========================================================================================== mirror queen isera
GOLD = ["gold.1", "gold.2", "gold.3", "gold.4"]


def mirror_panel(sky="frost.1"):
    """Mirror-shard panel: silver panes reflecting sky, thin gold leading in a staggered brick of shards."""
    def o(face, x, y, w, h):
        if face not in k.SIDES:
            return None
        row = y // 4
        if y % 4 == 3 or (x + row * 3) % 6 == 5:
            return "gold.2"
        cell = ((x + row * 3) // 6 + row) % 3
        if (x + row * 3) % 6 == 0 and y % 4 == 0:
            return "parch.5"
        return ("dye_slate.3", sky, "frost.2")[cell]
    return mat(["dye_slate.1", "dye_slate.2", "dye_slate.3", "parch.5"], o)


def isera(mob, note):
    """Mirror queen: a tall queen whose bell gown is built of mirror shards in gold leading, a slim gold-trimmed
    bodice with a blazing prism heart, a serene gold mask for a face, long dark hair, a crown of prism spires, a great
    halo of mirror shards behind her head, glass-shard sleeves and a gold sceptre topped with a prism.
    Frames: rest, a/b gliding (4-beat with rest), atk = cast (both arms raised, sceptre high)."""
    r = Rig(mob, note, tex=256, feet=-15.0)
    gold = mat(GOLD)
    bodice = mat(["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"],
                 lambda f, x, y, w, h: "gold.3" if f == "north" and (x in (0, w - 1) or y == h - 1) else None,
                 lambda f, x, y, w, h: "gold.2" if f in ("east", "west") and y % 3 == 0 else None)
    sleeve = mat(["cyan.1@215", "cyan.3@205", "frost.1@210", "frost.2@225"], border("gold.3@240", k.SIDES, "b"))
    S = {"no_legs": True, "shin": 7.0, "thigh": 7.0, "foot": (2, 1, 3), "pelvis": (6.5, 2.5, 4.5), "torso": (7.0, 8.5, 4.5),
         "waist": 5.0, "upper": 6.5, "upper_w": 2.25, "fore": 6.0, "fore_w": 2.0, "hand": (2.0, 2.5, 2.0), "neck": 1.75,
         "neck_w": 2.25}
    P = {"thigh": gold, "shin": gold, "foot": gold, "pelvis": mirror_panel(), "waist": bodice, "torso": bodice,
         "upper": sleeve, "fore": sleeve, "hand": gold, "neck": mat(GOLD), "shoulder": mat(GOLD)}

    def head(r, pts):
        nx, ny, nz = pts["neck"]
        cy, cz = ny + 3.25, nz
        face = decal(["......", ".LL.LL", ".KE.EK", "...N..", "..MM..", "......"],
                     {"L": "gold.4", "K": "gold.0", "E": "parch.5", "N": "gold.2", "M": "hp.1"}, "north", top=0)
        r.box((5.0, cy - 3.25, cz - 3.0), (11.0, cy + 3.25, cz + 3.0), mat(GOLD, face), name="mask")
        r.box((6.5, cy - 0.75, cz - 3.25), (7.5, cy - 0.25, cz - 3.0), flat("parch.5"), name="eyel", glow=15)
        r.box((8.5, cy - 0.75, cz - 3.25), (9.5, cy - 0.25, cz - 3.0), flat("parch.5"), name="eyer", glow=15)
        hair = mat(["ink.1", "ink.2", "ink.3", "vio.1"], vbands("ink.1", 2, 0, k.SIDES))
        r.box((4.5, cy - 2.0, cz - 1.5), (11.5, cy + 3.75, cz + 3.5), hair, faces=("up", "south", "east", "west"), name="hair")
        r.box((5.0, cy - 12.0, cz + 2.5), (11.0, cy - 2.0, cz + 4.0), hair, name="hairfall")
        # crown of prism spires on a gold band
        r.box((4.75, cy + 2.75, cz - 3.25), (11.25, cy + 3.75, cz + 3.25), mat(GOLD, border("gold.4", k.SIDES, "t")), name="band")
        for i, (x, h, ln) in enumerate(((5.75, 3.0, 22.5), (7.0, 4.5, 0), (8.0, 6.0, 0), (9.0, 4.5, 0), (10.25, 3.0, -22.5))):
            prism_shard(r, (x, cy + 3.75, cz - 2.0), h, 1.25 if i != 2 else 1.5, ln, "z", f"crown{i}", "s", "v")

    poses = {
        "main": {"head": (0, 0), "arm_l": (22.5, 45), "arm_r": (22.5, 67.5)},
        "a": {"head": (0, 0), "arm_l": (0, 22.5), "arm_r": (22.5, 67.5)},
        "b": {"head": (0, 0), "arm_l": (22.5, 45), "arm_r": (45, 67.5)},
        "atk": {"head": (22.5, 0), "arm_l": (157.5, 157.5), "arm_r": (157.5, 180)},
    }
    for fr, pose in poses.items():
        r.frame(fr)
        sway = {"a": 0.75, "b": -0.75}.get(fr, 0.0)

        def over(r, pts, fr=fr, sway=sway):
            hy, z = pts["hip"][1], pts["hip"][2]
            # bell gown of mirror shards, three flaring tiers, gold hems
            for i, (y1, y0, w, d) in enumerate(((hy + 0.75, hy - 4.5, 9.0, 7.0), (hy - 4.5, hy - 9.5, 12.5, 10.0),
                                                (hy - 9.5, 0.0, 16.0, 13.0))):
                xo = sway * i / 2
                r.box((8 - w / 2 + xo, y0, z - d / 2), (8 + w / 2 + xo, y1, z + d / 2), mirror_panel("frost.1" if i % 2 else "cyan.4"),
                      name=f"gown{i}")
                r.box((8 - w / 2 - 0.25 + xo, y0, z - d / 2 - 0.25), (8 + w / 2 + 0.25 + xo, y0 + 1.0, z + d / 2 + 0.25),
                      mat(GOLD, vbands("gold.1", 3, 0, k.SIDES)), name=f"hem{i}")
            tt = pts["torso_top"]
            # prism heart, gold collar fan
            r.box((7.0, tt - 4.5, z - 2.75), (9.0, tt - 2.5, z - 2.25), lit_flat("vio.4", "parch.5"), name="heart", glow=15)
            for i, ang in enumerate((-45, -22.5, 0, 22.5, 45)):
                base = (8 + ang / 22.5 * 1.0, tt, z + 1.5)
                with r.lean(base, -ang, "z"):
                    r.box((base[0] - 0.75, tt - 0.5, z + 1.0), (base[0] + 0.75, tt + 4.0, z + 1.75),
                          mat(["dye_slate.2", "dye_slate.3", "frost.1", "parch.5"], border("gold.3", k.SIDES)), name=f"collar{i}")
            # mirror halo behind the head: eight shards round a gold ring
            hc = (8, pts["torso_top"] + 7.0, z + 5.0)
            for i in range(8):
                ang = i * 45
                import math as _m
                cx = hc[0] + _m.sin(_m.radians(ang)) * 8.5
                cy = hc[1] + _m.cos(_m.radians(ang)) * 8.5
                r.box((cx - 1.75, cy - 2.75, hc[2] - 0.4), (cx + 1.75, cy + 2.75, hc[2] + 0.4),
                      mat(["dye_slate.2", "frost.1", "frost.2", "parch.5"], border("gold.3", ("north", "south"), "tb"),
                          lambda f, x, y, w, h: "parch.5" if f in ("north", "south") and x == y else None),
                      axis="z", ang=-ang, name=f"halo{i}")
                r.box((hc[0] + _m.sin(_m.radians(ang + 22.5)) * 6.25 - 0.5, hc[1] + _m.cos(_m.radians(ang + 22.5)) * 6.25 - 0.5, hc[2] - 0.25),
                      (hc[0] + _m.sin(_m.radians(ang + 22.5)) * 6.25 + 0.5, hc[1] + _m.cos(_m.radians(ang + 22.5)) * 6.25 + 0.5, hc[2] + 0.25),
                      flat("gold.3"), name=f"ring{i}")
            # sceptre in the right hand: gold staff, prism head (glows on the cast)
            hx, hy2, hz = pts["hand_r"]
            up = 135 if fr == "atk" else 157.5
            top = r.seg((hx, hy2, hz), up, 7.0 if fr == "atk" else 10.0, 1.0, 1.0, mat(GOLD, hbands("gold.1", 3)), name="staff")
            r.seg((hx, hy2, hz), up - 180, 4.0, 1.0, 1.0, mat(GOLD), name="staffbutt")
            prism_shard(r, top, 4.0, 2.0, up - 180, "x", "sceptre", "s", "v")
            r.obox(top, (2.5, 1.0, 2.5), mat(GOLD), name="sceptrecup")
        k.biped(r, S, pose, P, head=head, over=over)
    return r


# humanoid mass pass (docs/modules/mob_remake.md §7): mob -> (width x, depth z, content height factor)
HUMANOID_MASS = {
    "dune_ghoul": (1.22, 1.2, 1.15),
    "dune_ghoul_waterbearer": (1.22, 1.2, 1.12),
    "dune_sniper": (1.3, 1.25, 1.18),
    "rare_salt_widow": (1.2, 1.15, 1.05),
}
k.mb.MASS.update({f"{m}_rm": v[:2] for m, v in HUMANOID_MASS.items()})


# =========================================================================================== registry
def builds():
    orbit = wraith_orbit()
    queen = isera("mirror_queen_isera", "mirror queen isera: mirror-shard bell gown, gold mask, prism crown, mirror halo, "
                  "prism sceptre")
    band = sand_breeze_band()
    return [
        (wraith("glass_wraith", "glass wraith: cracked bottle torso with trapped sand storm, mirror-shard face, glass "
                "talons, sand vortex tail"), {"shadow": 0.3, "bob": 0.06, "death": "fade", "walk": ["b", "main"]}),
        (wraith("wraith_lord", "wraith lord: bigger glass wraith, stained-glass mantle, prism crown, glowing heart",
                lord=True), {"shadow": 0.3, "bob": 0.06, "death": "fade", "plate_lift": 0.5, "walk": ["b", "main"],
                             "extra": [f"{{model: {orbit.mid()}, at: [0, 0.6, 0], scale: 1.0, spin: 60}}"]}),
        (orbit, None),
        (sand_breeze("sand_breeze", "laughing whirl: sand funnel, hooded sand cloud, grinning porcelain mask, sand "
                     "arms"), {"shadow": 0.4, "plate_lift": 0.3, "walk": ["b", "main"],
                               "extra": [f"{{model: {band.mid()}, at: [0, 0.8, 0], scale: 1.0, spin: -140}}"]}),
        (band, None),
        (queen, {"shadow": 0.55, "plate_lift": 0.6, "walk": ["a", "main", "b", "main"]}),
        (sniper("dune_sniper", SNIPER, "dune ambusher: sand cloth and strips, brass goggles, glass longbow"),
         {"shadow": 0.45}),
        (widow("rare_salt_widow", WIDOW, "salt widow: black mourning dress crusting into salt, crystal veil, violet brooch"),
         {"shadow": 0.5}),
        (ghoul("dune_ghoul", GHOUL, "sand ghoul: hunched pilgrim corpse, hood dried to the skull, glass ribs, empty "
               "waterskin"), {"shadow": 0.45}),
        (ghoul("dune_ghoul_waterbearer", WATERBEARER, "waterbearer ghoul: ochre robe, shoulder yoke with two clay jars, "
               "brass rings", yoke=True), {"shadow": 0.45}),
        (jackal("glass_jackal", JACKAL, "glass jackal: deep-chested desert jackal, huge ears, prism quill crest"),
         {"shadow": 0.4}),
        (jackal("glass_jackal_spotted", JACKAL_SPOTTED, "spotted jackal: dark-spotted pale coat, gold earring"),
         {"shadow": 0.4}),
    ]


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-preview", action="store_true")
    ap.add_argument("--content", action="store_true")
    ap.add_argument("only", nargs="*")
    a = ap.parse_args(argv)
    bl = builds()
    rigs = [b for b, _ in bl]
    k.write(rigs, ITEMS, HEADER)
    for r in rigs:
        print(r.mob, k.count(r))
    if a.content:
        for b, o in bl:
            if o is not None and b.mob in HUMANOID_MASS:
                o["scale"] = round(o.get("scale", 1) * HUMANOID_MASS[b.mob][2], 4)
        k.apply_content([(b, o) for b, o in bl if o is not None])
    if not a.no_preview:
        pick = [r for r in rigs if not a.only or r.mob in a.only]
        print(k.sheet(pick, PREV / "dunes_frames.png"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
