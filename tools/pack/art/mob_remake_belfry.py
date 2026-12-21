#!/usr/bin/env python3
"""Region 7 "무너진 종탑" (Fallen Belfry) + world boss monster remake (docs/modules/mob_remake.md §3.7, progress §6).

Every REMAKE-verdict belfry monster and the world boss ``herald_of_silence`` is rebuilt as one complete original rig
model (head with face, body, limbs, weapons and props baked into each frame - no vanilla body, no neck part).
Variants share their base builder with a palette / feature change. KEEP: bell_ember, bell_ember_cold (untouched).

Material language (mob_bodies.md §3.1 band B): black iron and cult black cloth (ink / steel), engraved gold, cult
violet, bell bronze with verdigris; motifs: the sewn / stopped mouth (the cult's silence), bells and clappers, gothic
points, long hard verticals, torn mantles.

Run: python3 tools/pack/art/mob_remake_belfry.py [--no-preview] [--content] [ids...]
  --content  rewrites the ``body:`` sections of these mobs in plugin/src/main/resources/content/mobs/*.yml
"""
from __future__ import annotations

import argparse
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_remake_kit_bv as kb  # noqa: E402
from mob_remake_kit_bv import (Rig, border, decal, flat, hbands, lit_flat, mat, on, spots, streaks, tips,  # noqa: E402,F401
                               vbands, wraps, H, SIDES, FACES, figure, held, robe, arm2, bell, bell_paint, shard,
                               wing, bone_paint, skel, along, ang_of,
                               INK, ROBE, IRON, STEEL, GOLD, VIO, BRONZE, VERD, LEATHER, STONE, TUFF, SKIN, PALE,
                               CLOTH_GREY, PAPER)

ROOT = HERE.parents[2]
RP = ROOT / "resourcepack"
ITEMS = RP / "items" / "mob_remake_belfry.yml"
PREV = RP / "build" / "previews" / "mob_remake"
HEADER = ("Belfry + world boss monster remake (tools/pack/art/mob_remake_belfry.py, docs/modules/mob_remake.md): one\n"
          "standalone rig model per monster, head / limbs / props baked into every frame.")

NONE = (lambda *a: None)


def cult_cloth(base=ROBE, trim="gold.3", *extra, fold=True):
    """Matte cult black: vertical fold lines, a gold engraved band two rows above the bottom edge."""
    ov = list(extra)
    if trim:
        ov.append(lambda f, x, y, w, h: trim if f in SIDES and h >= 6 and y == h - 3 else None)
    if fold:
        # folds: a dark crease and a lit ridge beside it every four texels (painted cloth, not a flat box)
        # irregular fold spacing (hash per column) so tiers read as hanging cloth, not planks
        def crease(f, x, y, w, h):
            if f not in SIDES or y == 0 or w < 4:
                return None
            hv = H(x, w, FACES.index(f))
            if hv % 5 == 0:
                return base[0] if y > hv % 3 else None
            if H(x - 1, w, FACES.index(f)) % 5 == 0 and y < h - 1 - hv % 4:
                return base[-1]
            return None
        ov.append(crease)
    return mat(base, *ov)


def gold_trim(tone=GOLD):
    return mat(tone, lambda f, x, y, w, h: "gold.0" if f in SIDES and x % 3 == 2 and h >= 2 and y == h - 1 else None)


def stitched_mask(eye="vio.4", base=("dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.4"), stitch="gold.3"):
    """Bone-white cult mask: deep eye holes with a violet glint, the mouth sewn shut with gold cross stitches."""
    face = decal(["........",
                  ".KK..KK.",
                  ".KE..EK.",
                  "........",
                  "...hh...",
                  ".X.X.X..",
                  "LLLLLLL.",
                  ".X.X.X.."],
                 {"K": "ink.1", "E": eye, "h": base[0], "X": stitch, "L": "ink.2"}, "north", top=0, left=0)
    return mat(list(base), face)


def haft(r, hand, ang, up, down, w, paint, name="haft"):
    top = r.seg(hand, ang, up, w, w, paint, name=name)
    r.seg(hand, ang + 180, down, w, w, paint, name=name + "b")
    return top


WOOD = mat(["wood.0", "wood.1", "wood.2", "wood.3"], hbands("wood.0", 4, 1, SIDES))
GRIP = mat(["leather.0", "leather.1", "leather.2", "leather.3"], hbands("leather.0", 2, 0, SIDES))


# =========================================================================================== zealot / flagellant
ZEALOT = {"robe": ROBE, "sash": VIO, "trim": "gold.3", "flag": False}
FLAGELLANT = {"robe": ["ink.1", "ink.2", "ink.3", "vio.1"], "sash": ["gold.0", "gold.1", "gold.2", "gold.3"],
              "trim": "vio.3", "flag": True}


def zealot(mob, c, note):
    """Cult zealot: a broad, forward-leaning fanatic whose cowl and bone-white mask are one piece with the shoulder
    cape, the mouth sewn shut with gold thread; a long black robe with a gold band, violet sash; the left hand clutches
    the throat (the cult's prayer - mimicking the king who swallowed the shard), the right carries a bearded axe.
    Flagellant (elite): bare scarred torso (red welts on the back), a gold thorn circlet on the cowl, gold rope belt,
    a three-tailed spiked scourge. Frames: rest, a/b stride, atk (zealot: axe raised two-handed for the charge;
    flagellant: scourge whipped overhead, tails flying)."""
    flag = c["flag"]
    r = Rig(mob, note, tex=256, feet=-16.0)
    rb = c["robe"]
    robe_p = cult_cloth(rb, c["trim"])
    skin = mat(["skin_b.0", "skin_b.1", "skin_b.2", "skin_b.3"],
               lambda f, x, y, w, h: ("hp.1" if (x + y) % 4 == 0 else "hp.0") if f == "south" and (x * 2 + y) % 5 == 0 else None,
               lambda f, x, y, w, h: "skin_b.1" if f == "north" and y in (3, 6) and 1 <= x < w - 1 and x % 2 == 0 else None)
    sleeve = mat(rb, tips(rb[0], 2, SIDES))
    S = skel(1.0, torso=(10.5, 9.5, 6.0), pelvis=(9.0, 3.0, 6.0))
    P = {"thigh": mat(rb), "shin": mat(rb), "foot": mat(["ink.0", "ink.1", "ink.2", "leather.1"]),
         "pelvis": robe_p, "waist": skin if flag else robe_p, "torso": skin if flag else robe_p,
         "upper": skin if flag else sleeve, "fore": skin if flag else sleeve,
         "hand": mat(["skin_b.0", "skin_b.1", "skin_b.2", "skin_b.3"]), "neck": mat(rb),
         "shoulder": mat(rb) if not flag else skin}
    poses = {
        "main": {"lean": -22.5 if not flag else 0, "head": (22.5 if not flag else 0, 0), "arm_l": ("free", 45, 135),
                 "arm_r": (22.5, 67.5)},
        "a": {"lean": -22.5 if not flag else 0, "head": (22.5 if not flag else 0, 0), "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5),
              "arm_l": ("free", 45, 135), "arm_r": (45, 90)},
        "b": {"lean": -22.5 if not flag else 0, "head": (22.5 if not flag else 0, 0), "leg_l": (-22.5, -22.5), "leg_r": (22.5, 0),
              "arm_l": ("free", 45, 135), "arm_r": (0, 45)},
        "atk": ({"lean": -22.5, "head": (0, 0), "leg_l": (45, 0), "leg_r": (-22.5, -22.5),
                 "arm_l": (157.5, 180), "arm_r": (157.5, 180)} if not flag else
                {"lean": 0, "head": (0, 0), "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5),
                 "arm_l": ("free", 45, 135), "arm_r": (135, 157.5)}),
    }
    mask = stitched_mask()
    for fr, pose in poses.items():
        r.frame(fr)
        sway = {"a": 1.0, "b": -1.0}.get(fr, 0.0)

        def head(r, pts):
            nx, ny, nz = pts["neck"]
            cy = ny + 4.0
            # cowl: deep hood box, a peak drooping back, the mask set in the opening
            hood = mat(rb, tips(rb[0], 2, SIDES), lambda f, x, y, w, h: rb[3] if f == "north" and (x in (0, w - 1) or y == 0) else None)
            r.box((3.5, cy - 4.5, nz - 4.0), (12.5, cy + 4.5, nz + 4.5), hood, name="hood")
            r.box((5.0, cy + 2.5, nz + 1.0), (11.0, cy + 6.0, nz + 5.5), hood, name="hoodpeak")
            r.box((6.5, cy + 4.5, nz + 4.0), (9.5, cy + 6.5, nz + 7.5), hood, axis="x", ang=-22.5, name="hoodtip")
            r.box((4.5, cy - 3.75, nz - 4.5), (11.5, cy + 3.25, nz - 3.5), mask, name="mask")
            r.box((5.5, cy + 0.25, nz - 4.75), (6.5, cy + 1.25, nz - 4.5), flat("vio.4"), name="eyel", glow=10)
            r.box((9.5, cy + 0.25, nz - 4.75), (10.5, cy + 1.25, nz - 4.5), flat("vio.4"), name="eyer", glow=10)
            if flag:
                # gold thorn circlet round the cowl
                r.box((3.25, cy + 2.0, nz - 4.25), (12.75, cy + 3.0, nz + 4.75), mat(GOLD), faces=("north", "east", "west", "south", "up"),
                      name="thorns")
                for i, x in enumerate((4.0, 6.0, 8.0, 10.0, 12.0)):
                    r.box((x - 0.4, cy + 3.0, nz - 4.5), (x + 0.4, cy + 4.25, nz - 3.75), flat("gold.4"), name=f"thorn{i}")

        def over(r, pts, fr=fr, sway=sway):
            hy, z = pts["hip"][1], pts["hip"][2]
            tt = pts["torso_top"]
            # shoulder cape that the cowl grows out of (head and body one piece)
            with r.lean(pts["hip"], pose.get("lean", 0)):
                cape = mat(rb, tips(rb[0], 2, SIDES), border(c["trim"], SIDES, "b"))
                if not flag:
                    r.box((1.75, tt - 4.5, z - 3.75), (14.25, tt + 1.0, z + 4.0), cape, name="mantle")
                else:
                    # scourged back: torn cloth hangs off one shoulder only
                    r.box((10.0, tt - 6.0, z - 3.5), (14.25, tt + 1.0, z + 3.75), cape, name="mantle")
                # sash knot and hanging ends
                r.box((3.5, pts["waist_y"] - 1.0, z - 3.25), (12.5, pts["waist_y"] + 0.75, z + 3.25),
                      mat(c["sash"], border(c["sash"][3], SIDES, "t")), name="sash")
                r.box((9.0, pts["waist_y"] - 6.0, z - 3.5), (10.5, pts["waist_y"] - 0.75, z - 3.0),
                      mat(c["sash"], tips(c["sash"][0], 1, SIDES)), name="sashend")
            # robe skirt from the hips to the ankles
            robe(r, hy + 1.0, z, [(9.5, 7.0, 4.0), (10.5, 8.0, 4.5), (11.5, 9.0, 99)],
                 cult_cloth(rb, c["trim"]), sway=sway, hem=mat(GOLD) if not flag else mat(VIO), split=True)
            hx, hy2, hz = pts["hand_r"]
            if not flag:
                # bearded axe: dark haft, black iron head, gold edge (two hands overhead on the charge)
                if fr == "atk":
                    ang = 180 - 22.5
                    grip = ((pts["hand_l"][0] + hx) / 2, (pts["hand_l"][1] + hy2) / 2, (pts["hand_l"][2] + hz) / 2)
                    base = grip
                else:
                    ang = ang_of(pts["dir_r"]) + 90
                    base = (hx, hy2, hz)
                with held(r, base, ang):
                    bx, by, bz = base
                    r.box((bx - 0.6, by - 4.0, bz - 0.6), (bx + 0.6, by + 11.0, bz + 0.6), WOOD, name="haft")
                    r.box((bx - 0.75, by + 8.5, bz - 0.75), (bx + 0.75, by + 11.5, bz + 0.75), mat(IRON), name="socket")
                    head_p = mat(IRON, lambda f, x, y, w, h: "steel.3" if f in ("east", "west") and x == 0 else None,
                                 lambda f, x, y, w, h: "gold.3" if f in ("east", "west") and y == h - 1 else None)
                    r.box((bx - 0.5, by + 7.0, bz - 5.0), (bx + 0.5, by + 11.0, bz - 0.75), head_p, name="axehead")
                    r.box((bx - 0.5, by + 5.5, bz - 5.0), (bx + 0.5, by + 7.0, bz - 3.5), head_p, name="axebeard")
                    r.box((bx - 0.6, by + 5.25, bz - 5.6), (bx + 0.6, by + 11.5, bz - 4.9), flat("steel.3"), name="axeedge")
                    r.box((bx - 0.5, by + 9.0, bz + 0.75), (bx + 0.5, by + 10.5, bz + 2.0), mat(IRON), name="axespike")
            else:
                # scourge: wrapped grip, three gold-tipped iron chains with thorn spikes
                ang = ang_of(pts["dir_r"]) + (90 if fr != "atk" else 45)
                with held(r, (hx, hy2, hz), ang):
                    r.box((hx - 0.6, hy2 - 2.5, hz - 0.6), (hx + 0.6, hy2 + 3.0, hz + 0.6), GRIP, name="sgrip")
                    r.box((hx - 0.9, hy2 + 2.75, hz - 0.9), (hx + 0.9, hy2 + 3.75, hz + 0.9), mat(GOLD), name="scap")
                for i, dx in enumerate((-1.25, 0.0, 1.25)):
                    if fr == "atk":
                        t_ang, ln = 22.5 + i * 22.5, 9.0          # tails flung back over the shoulder
                        start = along((hx, hy2, hz), 180, 3.0)
                    else:
                        t_ang, ln = 0 + (i - 1) * 0.0, 8.0 - abs(i - 1) * 1.5
                        start = along((hx, hy2, hz), ang_of(pts["dir_r"]), 2.0)
                    p0 = (start[0] + dx, start[1], start[2])
                    end = r.seg(p0, t_ang if fr != "atk" else 180 + t_ang, ln, 0.6, 0.6,
                                mat(IRON, hbands("steel.2", 2, 0, SIDES)), name=f"tail{i}")
                    r.obox(end, (1.4, 1.4, 1.4), mat(GOLD, lambda f, x, y, w, h: "gold.4" if y == 0 else None), name=f"barb{i}")
                    for j in (0.35, 0.7):
                        q = tuple(p0[m] + (end[m] - p0[m]) * j for m in range(3))
                        r.obox(q, (1.2, 0.5, 1.2), flat("steel.3"), name=f"spike{i}{j}")
                # gold rope belt
                r.box((3.25, pts["waist_y"] - 0.25, z - 3.25), (12.75, pts["waist_y"] + 0.5, z + 3.25), mat(GOLD), name="rope")
        figure(r, S, pose, P, head=head, over=over)
    return r


def along(p, ang, dist):
    return kb.along(p, ang, dist)


# =========================================================================================== cantor / grand cantor
def bell_hood(r, nk, big, rb, trim, glow=0, name="bh"):
    """The cantors' headpiece: a bell-shaped cowl over head and shoulders, a round bronze resonator plate where the
    mouth would be (concentric rings), two narrow eye slits above it."""
    nx, ny, nz = nk
    cy = ny + 3.5 * big
    cowl = mat(rb, hbands(rb[0], 3, 1, SIDES), border(trim, SIDES, "b"))
    # bell profile: dome, waist, flaring lip resting on the shoulders
    r.box((8 - 3.0 * big, cy + 3.0 * big, nz - 3.0 * big), (8 + 3.0 * big, cy + 5.0 * big, nz + 3.0 * big), cowl, name=name + "dome")
    r.box((8 - 4.0 * big, cy - 1.0 * big, nz - 4.0 * big), (8 + 4.0 * big, cy + 3.25 * big, nz + 4.0 * big), cowl, name=name + "waist")
    r.box((8 - 5.0 * big, cy - 4.0 * big, nz - 4.75 * big), (8 + 5.0 * big, cy - 0.75 * big, nz + 5.0 * big), cowl, name=name + "flare")
    r.box((8 - 6.0 * big, cy - 5.25 * big, nz - 5.5 * big), (8 + 6.0 * big, cy - 3.75 * big, nz + 5.75 * big),
          mat(rb, border(trim, SIDES, "tb")), name=name + "lip")
    r.box((7.5, cy + 5.0 * big, nz - 0.5), (8.5, cy + 6.5 * big, nz + 0.5), mat(GOLD), name=name + "knob")
    # eye slits (dark recess + violet glint)
    slit = cy + 1.5 * big
    r.box((8 - 3.0 * big, slit - 0.4, nz - 4.15 * big), (8 - 0.75 * big, slit + 0.6, nz - 4.0 * big), flat("ink.0"), name=name + "sl")
    r.box((8 + 0.75 * big, slit - 0.4, nz - 4.15 * big), (8 + 3.0 * big, slit + 0.6, nz - 4.0 * big), flat("ink.0"), name=name + "sr")
    r.box((8 - 2.25 * big, slit - 0.25, nz - 4.3 * big), (8 - 1.25 * big, slit + 0.45, nz - 4.1 * big), flat("vio.4"), name=name + "el", glow=10)
    r.box((8 + 1.25 * big, slit - 0.25, nz - 4.3 * big), (8 + 2.25 * big, slit + 0.45, nz - 4.1 * big), flat("vio.4"), name=name + "er", glow=10)
    # resonator plate (the voice that makes no sound)
    plate = decal(["..BBB..", ".BKKKB.", "BKbbbKB", "BKbGbKB", "BKbbbKB", ".BKKKB.", "..BBB.."],
                  {"B": "bronze.3", "K": "bronze.1", "b": "bronze.2", "G": "vio.4" if glow else "ink.1"}, "north", top=0)
    r.box((8 - 2.0 * big, cy - 3.5 * big, nz - 5.25 * big), (8 + 2.0 * big, cy + 0.5 * big, nz - 4.5 * big),
          mat(BRONZE, plate), name=name + "plate", glow=glow)
    return cy


def cantor(mob, note, grand=False):
    """Cult cantor: a bell-shaped cowl that covers head and shoulders, a bronze resonator plate instead of a mouth,
    a long black choir robe with a violet stole and gold bell buttons, a hand bell. Grand cantor (elite, 오라클장): a
    pipe-organ frame on the back (eight bronze pipes fanning above the head, gold mouths), a taller gold-rimmed cowl,
    violet mantle and a conductor's baton with a gold bell. Frames: rest, a/b glide, atk = cast (cantor: both arms
    lifted wide, the plate glowing; grand: baton high, the other arm spread)."""
    big = 1.0
    r = Rig(mob, note, tex=256, feet=-16.0)
    rb = ROBE
    trim = "gold.3" if grand else "vio.3"
    robe_p = cult_cloth(rb, "gold.3")
    stole = mat(VIO, border("gold.3", ("north", "south"), "lr"),
                lambda f, x, y, w, h: "gold.4" if f == "north" and y % 4 == 2 and x == w // 2 else None)
    S = skel(1.0, torso=(10.0, 9.5, 6.0))
    sleeve = mat(rb, tips(rb[0], 2, SIDES), border(trim, SIDES, "b"))
    P = {"thigh": mat(rb), "shin": mat(rb), "foot": mat(["ink.0", "ink.1", "ink.2", "ink.3"]), "pelvis": robe_p,
         "waist": robe_p, "torso": robe_p, "upper": sleeve, "fore": sleeve,
         "hand": mat(PALE), "neck": mat(rb), "shoulder": mat(rb)}
    poses = {
        "main": {"arm_l": (22.5, 67.5), "arm_r": ("free", 45, 112.5)},
        "a": {"arm_l": (0, 45), "arm_r": ("free", 45, 112.5), "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5)},
        "b": {"arm_l": (45, 90), "arm_r": ("free", 45, 112.5), "leg_l": (-22.5, -22.5), "leg_r": (22.5, 0)},
        "atk": ({"arm_l": ("xy", 112.5, 135), "arm_r": ("xy", 112.5, 135), "head": (-22.5, 0)} if not grand else
                {"arm_l": ("xy", 90, 112.5), "arm_r": (180, 180), "head": (-22.5, 0)}),
    }
    for fr, pose in poses.items():
        r.frame(fr)
        sway = {"a": 1.0, "b": -1.0}.get(fr, 0.0)
        cast = fr == "atk"

        def head(r, pts, cast=cast):
            bell_hood(r, pts["neck"], 1.15 if grand else 1.0, rb, "gold.3" if grand else "vio.3", glow=12 if cast else 0)
            if grand:
                nx, ny, nz = pts["neck"]
                cy = ny + 4.0
                # oracle mitre-crest: gold fan above the cowl
                for i, (x, h) in enumerate(((6.25, 3.0), (8.0, 4.5), (9.75, 3.0))):
                    r.box((x - 0.6, cy + 6.5, nz - 0.5), (x + 0.6, cy + 6.5 + h, nz + 0.5), mat(GOLD), name=f"crest{i}")

        def over(r, pts, fr=fr, sway=sway, cast=cast):
            hy, z = pts["hip"][1], pts["hip"][2]
            tt = pts["torso_top"]
            robe(r, hy + 1.0, z, [(10.0, 7.0, 4.0), (11.5, 8.5, 5.0), (13.0, 10.0, 99)], robe_p, sway=sway,
                 hem=mat(VIO, border("gold.3", SIDES, "t")))
            # violet stole down the front with gold bell buttons
            r.box((6.75, hy - 6.0, z - 5.1), (9.25, tt - 0.5, z - 2.9), stole, name="stole")
            for i, y in enumerate((tt - 3.0, tt - 6.0, hy - 1.0)):
                r.box((7.4, y - 0.6, z - 5.35), (8.6, y + 0.6, z - 5.0), lit_flat("gold.2", "gold.4"), name=f"button{i}")
            if grand:
                # violet mantle off the shoulders
                with r.lean((8, tt, z + 3.0), -22.5 if fr == "a" else 0):
                    r.box((2.0, 3.0, z + 3.0), (14.0, tt + 0.5, z + 4.0),
                          mat(VIO, vbands("vio.1", 3, 1, SIDES), border("gold.3", SIDES, "b")), name="mantle")
                # pipe-organ frame: a gold-bound bronze chest on the back, pipes fanning above the head
                zb = z + 4.0
                r.box((0.5, tt - 8.0, zb), (15.5, tt + 1.5, zb + 4.0), mat(["wood.0", "wood.1", "wood.2", "wood.3"],
                      border("gold.3", SIDES), vbands("wood.0", 2, 0, SIDES)), name="organbox")
                for i, (x, h) in enumerate(((-2.0, 8.0), (0.75, 11.0), (3.5, 14.0), (6.25, 17.0), (9.75, 17.0),
                                            (12.5, 14.0), (15.25, 11.0), (18.0, 8.0))):
                    pw = 2.5 if i in (3, 4) else 2.25
                    pipe = mat(["bronze.0", "bronze.1", "bronze.2", "bronze.3"], hbands("bronze.1", 5, 2, SIDES),
                               lambda f, x_, y, w, hh: "bronze.3" if f in SIDES and x_ == 0 else None,
                               lambda f, x_, y, w, hh: "cyan.2" if f in SIDES and H(x_, y, 41) % 9 == 0 else None)
                    r.box((x - pw / 2, tt - 3.0, zb + 0.75), (x + pw / 2, tt - 1.0 + h, zb + 0.75 + pw), pipe, name=f"pipe{i}")
                    my = tt - 1.0 + h * 0.62
                    r.box((x - pw / 2 - 0.05, my, zb + 0.8), (x + pw / 2 + 0.05, my + 0.75, zb + 0.95), flat("ink.0"), name=f"pmouth{i}")
                    r.box((x - pw / 2 - 0.2, tt - 1.0 + h - 0.6, zb + 0.8), (x + pw / 2 + 0.2, tt - 1.0 + h, zb + 1.2 + pw),
                          mat(GOLD), name=f"pcap{i}")
                # baton with a gold bell in the right hand
                hx, hy2, hz = pts["hand_r"]
                ang = 180 if fr == "atk" else ang_of(pts["dir_r"]) + 90
                if fr != "atk":
                    ang = 157.5
                top = r.seg((hx, hy2, hz), ang, 8.0, 0.6, 0.6, mat(["ink.1", "ink.2", "ink.3", "gold.2"]), name="baton")
                bell(r, (top[0], top[1] + 1.0, top[2]), 2.5, 2.0, paint=mat(GOLD), name="batonbell",
                     hollow=flat("vio.3" if cast else "ink.0"), glow_mouth=12 if cast else 0)
            else:
                # hand bell in the left hand (bell hanging from the fist)
                hx, hy2, hz = pts["hand_l"]
                r.box((hx - 0.4, hy2 - 2.0, hz - 0.4), (hx + 0.4, hy2 - 0.5, hz + 0.4), WOOD, name="hbhandle")
                bell(r, (hx, hy2 - 2.0, hz), 3.0, 2.5, name="handbell", hollow=flat("ink.0"))
        figure(r, S, pose, P, head=head, over=over)
    return r


# =========================================================================================== executioner
def executioner(mob, note):
    """Executioner (망나니): a huge-shouldered heavy man, a tall black cone hood with only eye holes whose tip droops
    back (a small gold bell on it) and whose skirt falls over the shoulders, a black leather vest with iron buckles,
    bare arms wrapped in stained bandages, heavy boots, a broad square-ended executioner's sword. Frames: rest (both
    hands on the pommel, blade planted in front), a/b march (sword on the shoulder), atk (verdict: sword raised high
    in both hands for the leap slam)."""
    r = Rig(mob, note, tex=256, feet=-16.0)
    skin = mat(["skin_c.0", "skin_c.1", "skin_c.2", "skin_c.3"], wraps("dye_linen.2", 3, SIDES),
               lambda f, x, y, w, h: "hp.0" if f in SIDES and (x * 3 + y * 5) % 17 == 0 else None)
    vest = mat(["ink.1", "ink.2", "leather.0", "leather.1"],
               lambda f, x, y, w, h: "steel.2" if f == "north" and x in (2, w - 3) and y % 3 == 1 else None,
               lambda f, x, y, w, h: "ink.0" if f == "north" and x == w // 2 else None)
    pants = mat(["ink.1", "ink.2", "ink.3", "ink.4"], vbands("ink.1", 3, 0, SIDES))
    boot = mat(["ink.0", "ink.1", "leather.0", "leather.1"], border("steel.1", SIDES, "t"))
    S = skel(1.12, torso=(12.5, 10.5, 7.0), waist=10.0, pelvis=(10.0, 3.0, 6.5), upper_w=4.0, fore_w=3.75,
             hand=(3.75, 3.5, 3.75))
    P = {"thigh": pants, "shin": boot, "foot": boot, "pelvis": mat(["leather.0", "leather.1", "leather.2", "leather.3"]),
         "waist": vest, "torso": vest, "upper": skin, "fore": skin, "hand": mat(["leather.0", "leather.1", "leather.2", "leather.3"]),
         "neck": mat(INK), "knee": boot, "shoulder": skin}
    poses = {
        "main": {"arm_l": ("free", 45, 67.5), "arm_r": ("free", 45, 67.5)},
        "a": {"arm_l": (22.5, 45), "arm_r": (45, 157.5), "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5)},
        "b": {"arm_l": (-22.5, 0), "arm_r": (45, 157.5), "leg_l": (-22.5, -22.5), "leg_r": (22.5, 0)},
        "atk": {"arm_l": (135, 135), "arm_r": (135, 135), "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5), "lean": 22.5,
                "head": (-22.5, 0)},
    }
    blade_p = mat(STEEL, border("steel.3", SIDES, "lr"),
                  lambda f, x, y, w, h: "steel.0" if f in ("east", "west") and x == w // 2 and y < h - 3 else None,
                  lambda f, x, y, w, h: "hp.0" if f in ("east", "west") and y >= h - 3 and (x + y) % 3 == 0 else None)
    for fr, pose in poses.items():
        r.frame(fr)

        def head(r, pts):
            nx, ny, nz = pts["neck"]
            cy = ny + 3.5
            hood = mat(["ink.0", "ink.1", "ink.2", "ink.3"], vbands("ink.0", 4, 1, SIDES))
            eyes = decal(["..........", ".KKK..KKK.", ".KEK..KEK.", "..........",], {"K": "ink.0", "E": "hp.2"}, "north", top=1)
            # skirt of the hood over the shoulders, the face cone, then the tip drooping back
            r.box((2.0, cy - 6.0, nz - 5.0), (14.0, cy - 3.0, nz + 5.25), mat(["ink.0", "ink.1", "ink.2", "ink.3"], tips("ink.0", 2, SIDES)), name="hskirt")
            r.box((3.5, cy - 3.25, nz - 4.25), (12.5, cy + 3.5, nz + 4.5), mat(["ink.0", "ink.1", "ink.2", "ink.3"], eyes), name="hface")
            r.box((4.75, cy + 3.25, nz - 3.0), (11.25, cy + 7.0, nz + 3.75), hood, name="hmid")
            with r.lean((8, cy + 7.0, nz + 0.5), -22.5):
                r.box((6.0, cy + 6.75, nz - 1.5), (10.0, cy + 10.5, nz + 2.75), hood, name="hupper")
            with r.lean((8, cy + 10.0, nz + 2.0), -45):
                r.box((6.75, cy + 9.75, nz + 0.0), (9.25, cy + 13.5, nz + 2.5), hood, name="htip")
                bell(r, (8, cy + 13.0, nz + 1.25), 2.25, 1.75, paint=mat(GOLD), name="hbell", hollow=flat("ink.0"))
            # eye glints
            r.box((5.0, cy + 1.25, nz - 4.5), (6.0, cy + 2.0, nz - 4.3), flat("hp.2"), name="egl", glow=9)
            r.box((10.0, cy + 1.25, nz - 4.5), (11.0, cy + 2.0, nz - 4.3), flat("hp.2"), name="egr", glow=9)

        def over(r, pts, fr=fr):
            z = pts["hip"][2]
            hy = pts["hip"][1]
            # heavy belt with an iron buckle, a leather apron flap
            with r.lean(pts["hip"], pose.get("lean", 0)):
                r.box((1.75, hy + 0.75, z - 3.75), (14.25, hy + 2.75, z + 3.75), mat(["leather.0", "leather.1", "leather.2", "leather.3"]), name="belt")
                r.box((6.5, hy + 0.5, z - 4.0), (9.5, hy + 3.0, z - 3.6), lit_flat("steel.1", "steel.3"), name="buckle")
                r.box((5.0, hy - 6.5, z - 3.75), (11.0, hy + 1.0, z - 3.25), mat(["leather.0", "leather.1", "leather.2", "leather.3"],
                      tips("leather.0", 2, SIDES), lambda f, x, y, w, h: "hp.0" if f == "north" and H(x, y, 4) % 9 == 0 else None), name="apron")
            # executioner's sword: long two-hand grip, straight cross, broad square-ended blade with a hole near the end
            if fr == "main":
                grip = ((pts["hand_l"][0] + pts["hand_r"][0]) / 2, (pts["hand_l"][1] + pts["hand_r"][1]) / 2,
                        min(pts["hand_l"][2], pts["hand_r"][2]) - 0.5)
                ang = 0                    # blade straight down to the ground in front
            elif fr == "atk":
                grip = ((pts["hand_l"][0] + pts["hand_r"][0]) / 2, (pts["hand_l"][1] + pts["hand_r"][1]) / 2 + 1.0,
                        (pts["hand_l"][2] + pts["hand_r"][2]) / 2)
                ang = 225                  # raised overhead, blade over the back
            else:
                grip = pts["hand_r"]
                ang = 225                  # resting on the right shoulder, blade behind
            gx, gy, gz = grip
            blen = 17.0 if fr != "atk" else 12.0
            if ang == 0:
                blen = min(blen, gy - 2.0 - 2.25)
            with held(r, grip, ang):
                r.box((gx - 0.7, gy - 3.0, gz - 0.7), (gx + 0.7, gy + 1.75, gz + 0.7), GRIP, name="sgrip")
                r.box((gx - 1.0, gy - 4.0, gz - 1.0), (gx + 1.0, gy - 3.0, gz + 1.0), mat(IRON), name="pommel")
                r.box((gx - 0.9, gy + 1.75, gz - 4.0), (gx + 0.9, gy + 2.75, gz + 4.0), mat(IRON), name="cross")
                r.box((gx - 0.5, gy + 2.75, gz - 2.25), (gx + 0.5, gy + 2.75 + blen, gz + 2.25), blade_p, name="blade")
                r.box((gx - 0.55, gy + blen - 0.5, gz - 0.75), (gx + 0.55, gy + blen + 1.0, gz + 0.75), flat("ink.0"), name="bladehole")
        figure(r, S, pose, P, head=head, over=over)
    return r


# =========================================================================================== crossbowman
def crossbow(r, grip, ang, drawn=True, name="xb"):
    """Heavy cult crossbow along yz angle ``ang`` from the grip: black iron stock, bronze prod with gold tips, a
    paper-wrapped bolt in the groove."""
    gx, gy, gz = grip
    with held(r, grip, ang):
        stock = mat(["wood.0", "wood.1", "wood.2", "wood.3"], border("ink.1", SIDES, "tb"))
        r.box((gx - 1.1, gy - 5.0, gz - 1.0), (gx + 1.1, gy + 9.0, gz + 1.4), stock, name=name + "stock")
        r.box((gx - 1.1, gy - 5.5, gz - 1.6), (gx + 1.1, gy - 2.5, gz + 1.4), mat(IRON), name=name + "butt")
        r.box((gx - 0.6, gy - 0.5, gz + 1.0), (gx + 0.6, gy + 1.5, gz + 2.5), mat(IRON), name=name + "trigger")
        prod = mat(BRONZE, lambda f, x, y, w, h: "gold.4" if f in SIDES and (x < 1 or x >= w - 1) else None)
        r.box((gx - 8.5, gy + 7.0, gz - 1.25), (gx + 8.5, gy + 8.75, gz + 0.75), prod, name=name + "prod")
        for s_ in (-1, 1):
            r.box((gx + s_ * 8.5 - 0.75, gy + 5.75, gz - 1.25), (gx + s_ * 8.5 + 0.75, gy + 8.75, gz + 0.75), mat(GOLD), name=name + f"ptip{s_}")
        r.box((gx - 1.5, gy + 6.5, gz - 1.4), (gx + 1.5, gy + 9.25, gz + 0.9), mat(IRON), name=name + "nose")
        sy = gy + 3.0 if drawn else gy + 7.25
        r.box((gx - 8.25, sy, gz - 0.4), (gx + 8.25, sy + 0.4, gz - 0.1), flat("dye_linen.3"), name=name + "string")
        if drawn:
            r.box((gx - 0.4, gy + 3.0, gz - 1.6), (gx + 0.4, gy + 10.0, gz - 0.8), mat(PAPER, hbands("ink.3", 3, 0, SIDES)), name=name + "bolt")
            r.box((gx - 0.6, gy + 10.0, gz - 1.8), (gx + 0.6, gy + 11.0, gz - 0.6), flat("steel.2"), name=name + "tip")


def crossbowman(mob, note):
    """Belfry crossbowman: a stocky cult marksman under a bell-shaped iron kettle helm with a wide brim and gold band
    (one piece with the head), the face under it gagged with black cloth, a padded black tunic with violet trim,
    leather bracers, a quiver of paper-wrapped bolts on the back, a heavy crossbow. Frames: rest (crossbow at the hip),
    a/b stride, atk (stock to the shoulder, aiming, rear knee bent)."""
    r = Rig(mob, note, tex=256, feet=-16.0)
    tunic = mat(["ink.1", "ink.2", "ink.3", "ink.5"], hbands("ink.2", 3, 1, SIDES), border("vio.3", ("north",), "lr"))
    pants = mat(["ink.1", "ink.2", "dye_slate.1", "dye_slate.2"])
    bracer = mat(LEATHER, hbands("leather.0", 2, 0, SIDES))
    boot = mat(["ink.0", "leather.0", "leather.1", "leather.2"])
    S = skel(1.0, torso=(10.5, 9.5, 6.5))
    P = {"thigh": pants, "shin": boot, "foot": boot, "pelvis": tunic, "waist": tunic, "torso": tunic,
         "upper": tunic, "fore": bracer, "hand": mat(SKIN), "neck": mat(INK), "knee": boot, "shoulder": tunic}
    poses = {
        "main": {"arm_r": (22.5, 67.5), "arm_l": ("free", 45, 90)},
        "a": {"arm_r": (22.5, 67.5), "arm_l": ("free", 45, 90), "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5)},
        "b": {"arm_r": (22.5, 67.5), "arm_l": ("free", 45, 90), "leg_l": (-22.5, -22.5), "leg_r": (22.5, 0)},
        "atk": {"arm_r": (67.5, 90), "arm_l": (90, 90), "leg_l": (22.5, 0), "leg_r": (-22.5, -45), "head": (0, -22.5)},
    }
    for fr, pose in poses.items():
        r.frame(fr)

        def head(r, pts):
            nx, ny, nz = pts["neck"]
            cy = ny + 3.5
            face = decal(["........", "........", ".BB..BB.", ".WE..EW.", "........", "KKKKKKKK", "KKKKKKKK", "KKKKKKKK"],
                         {"B": "hair_dark.1", "W": "parch.5", "E": "ink.1", "K": "ink.1"}, "north", top=0)
            r.box((4.25, cy - 3.75, nz - 3.75), (11.75, cy + 3.25, nz + 3.75), mat(SKIN, face), name="face")
            r.box((4.0, cy - 3.75, nz - 4.0), (12.0, cy - 0.75, nz + 4.0), mat(["ink.0", "ink.1", "ink.2", "ink.3"],
                  tips("ink.0", 2, SIDES)), faces=("north", "east", "west", "south", "down"), name="gag")
            # bell-shaped kettle helm: crown, flaring bell body, wide brim, gold band, finial
            helm = mat(IRON, lambda f, x, y, w, h: "steel.3" if f in SIDES and x == 1 else None)
            r.box((3.75, cy + 0.75, nz - 4.0), (12.25, cy + 4.25, nz + 4.0), helm, name="hcap")
            r.box((5.0, cy + 4.25, nz - 2.75), (11.0, cy + 6.25, nz + 2.75), helm, name="hdome")
            r.box((1.0, cy + 0.25, nz - 6.75), (15.0, cy + 1.25, nz + 6.75), mat(IRON, border("gold.3", SIDES)), name="hbrim")
            r.box((3.6, cy + 1.25, nz - 4.15), (12.4, cy + 2.0, nz + 4.15), mat(GOLD), name="hband")
            bell(r, (8, cy + 8.0, nz), 1.75, 1.5, paint=mat(GOLD), name="hfin")

        def over(r, pts, fr=fr):
            z = pts["hip"][2]
            tt = pts["torso_top"]
            hy = pts["hip"][1]
            # tunic skirt and belt
            r.box((3.0, hy - 4.5, z - 3.75), (13.0, hy + 1.5, z + 3.75), mat(["ink.1", "ink.2", "ink.3", "ink.5"], tips("ink.1", 2, SIDES),
                  border("vio.3", SIDES, "b")), name="skirt")
            r.box((2.75, hy + 1.0, z - 3.6), (13.25, hy + 2.25, z + 3.6), mat(LEATHER), name="belt")
            # quiver on the back: leather tube, bolts with paper slips sticking out
            with r.lean((8, tt - 4.0, z + 4.0), 22.5, "z"):
                r.box((6.0, tt - 11.0, z + 3.25), (10.0, tt - 1.0, z + 6.75), mat(LEATHER, hbands("leather.0", 4, 1, SIDES),
                      border("gold.2", SIDES, "t")), name="quiver")
                for i, (x, zz) in enumerate(((6.75, 4.25), (8.0, 5.25), (9.25, 4.5), (7.25, 5.9))):
                    r.box((x - 0.35, tt - 1.0, z + zz - 0.35), (x + 0.35, tt + 2.5, z + zz + 0.35), flat("wood.2"), name=f"qbolt{i}")
                    r.box((x - 0.6, tt + 0.5 + i * 0.25, z + zz - 0.6), (x + 0.6, tt + 1.75 + i * 0.25, z + zz + 0.6), mat(PAPER), name=f"qslip{i}")
            r.box((3.0, tt - 2.25, z - 3.5), (13.0, tt - 1.25, z + 3.5), mat(LEATHER), name="qstrap", axis="z", ang=22.5)
            # crossbow (shouldered on the attack)
            if fr == "atk":
                grip = pts["hand_r"]
                crossbow(r, (grip[0] - 1.0, grip[1] + 0.5, grip[2] + 1.0), 90, True)
            else:
                g = pts["hand_r"]
                crossbow(r, (g[0] - 1.5, g[1], g[2]), 90, False)
        figure(r, S, pose, P, head=head, over=over)
    return r


# =========================================================================================== vanguard
def vanguard(mob, note):
    """Renegade knight (변절 기사, elite): heavy black plate engraved with the cult's new oath in gold, a great helm
    shaped like an inverted bell with a cross-shaped visor glowing violet and a small gold bell for a crest,
    pauldrons that flare like bell lips, a violet cult cape, a kite shield whose knightly bell crest is chiselled off
    and cracked through (the broken oath), a long sword. Frames: rest, a/b march, atk (vanguard charge: shield thrust
    forward, body leaning in, sword drawn back low)."""
    r = Rig(mob, note, tex=256, feet=-16.0)
    plate = mat(IRON, lambda f, x, y, w, h: "gold.2" if f in ("north",) and w >= 6 and h >= 6 and y == 2 and x % 2 == 0 else None,
                lambda f, x, y, w, h: "steel.3" if f in SIDES and x == 1 and h >= 3 else None)
    plate_s = mat(IRON, lambda f, x, y, w, h: "steel.3" if f in SIDES and x == 1 else None)
    chest = mat(IRON, decal(["..........", "...GGGG...", "..G.GG.G..", "....GG....", "...G..G...", "....GG...."],
                {"G": "gold.3"}, "north", top=1), lambda f, x, y, w, h: "steel.3" if f in SIDES and x == 1 else None)
    S = skel(1.08, torso=(11.5, 10.0, 7.0), waist=9.0, upper_w=3.75, fore_w=3.5, hand=(3.5, 3.5, 3.5))
    P = {"thigh": plate_s, "shin": plate_s, "foot": plate_s, "pelvis": plate_s, "waist": mat(["ink.1", "ink.2", "vio.1", "vio.2"],
         vbands("vio.0", 2, 0, SIDES)), "torso": chest, "upper": plate_s, "fore": plate_s, "hand": mat(["ink.1", "ink.2", "steel.0", "steel.1"]),
         "neck": mat(INK), "knee": mat(GOLD), "shoulder": plate_s}
    poses = {
        "main": {"arm_l": (22.5, 90), "arm_r": (22.5, 67.5)},
        "a": {"arm_l": (22.5, 90), "arm_r": (22.5, 67.5), "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5)},
        "b": {"arm_l": (22.5, 90), "arm_r": (0, 45), "leg_l": (-22.5, -22.5), "leg_r": (22.5, 0)},
        "atk": {"arm_l": (67.5, 90), "arm_r": (-22.5, -22.5), "leg_l": (45, 0), "leg_r": (-45, -22.5), "lean": -22.5, "head": (0, 0)},
    }
    shield_p = mat(IRON, border("gold.3", ("north",)), border("gold.2", ("east", "west", "up", "down", "south")),
                   decal(["...........", "....BBB....", "...B.B.B...", "...BB.BB...", "..BBB.BBB..", "..B..X..B..",
                          ".....X.....", "....X......", ".....X.....", "....X......", ".....X.....", "...VVVVV...",
                          "....VVV....", ".....V....."],
                         {"B": "bronze.1", "X": "ink.0", "V": "vio.3"}, "north", top=1))
    for fr, pose in poses.items():
        r.frame(fr)

        def head(r, pts):
            nx, ny, nz = pts["neck"]
            cy = ny + 4.0
            visor = decal(["..........", "....KK....", "....KK....", ".KKKKKKKK.", ".KKKKKKKK.", "....KK....", "....KK....",
                           "....KK....", ".........."], {"K": "ink.0"}, "north", top=0)
            helm = mat(IRON, visor, lambda f, x, y, w, h: "gold.3" if f in SIDES and y == h - 1 else None,
                       lambda f, x, y, w, h: "steel.3" if f in SIDES and x == 1 else None)
            r.box((3.5, cy - 4.0, nz - 4.5), (12.5, cy + 4.0, nz + 4.5), helm, name="helm")
            r.box((2.75, cy - 5.25, nz - 5.25), (13.25, cy - 3.5, nz + 5.25), mat(IRON, border("gold.3", SIDES, "b")), name="helmlip")
            r.box((4.75, cy + 4.0, nz - 3.25), (11.25, cy + 5.75, nz + 3.25), mat(IRON), name="helmdome")
            # glowing cross visor
            r.box((5.0, cy + 0.0, nz - 4.65), (11.0, cy + 1.25, nz - 4.5), flat("vio.4"), name="visorh", glow=12)
            r.box((7.4, cy - 2.75, nz - 4.65), (8.6, cy + 2.75, nz - 4.5), flat("vio.4"), name="visorv", glow=12)
            bell(r, (8, cy + 8.0, nz), 2.25, 2.0, paint=mat(GOLD), name="crest", hollow=flat("ink.0"))

        def over(r, pts, fr=fr):
            z = pts["hip"][2]
            tt = pts["torso_top"]
            hy = pts["hip"][1]
            lean = pose.get("lean", 0)
            with r.lean(pts["hip"], lean):
                # bell-lip pauldrons
                for s_ in (-1, 1):
                    x = 8 + s_ * 6.5
                    r.box((x - 2.75, tt - 1.5, z - 3.5), (x + 2.75, tt + 1.25, z + 3.5), plate_s, name=f"paul{s_}")
                    r.box((x - 3.25, tt - 3.0, z - 4.0), (x + 3.25, tt - 1.5, z + 4.0), mat(IRON, border("gold.3", SIDES, "b")), name=f"paullip{s_}")
                # plate tassets and violet cult tabard
                r.box((5.0, hy - 6.5, z - 4.0), (11.0, hy + 1.0, z - 3.5), mat(VIO, border("gold.3", ("north",), "lrb"), tips("vio.0", 2, SIDES)), name="tabard")
                for s_ in (-1, 1):
                    x = 8 + s_ * 4.25
                    r.box((x - 1.5, hy - 3.5, z - 3.5), (x + 1.5, hy + 1.0, z + 3.5), plate_s, name=f"tasset{s_}")
                # violet cape
                with r.lean((8, tt, z + 3.75), -22.5 if fr == "a" else 0):
                    r.box((2.5, 3.0, z + 3.5), (13.5, tt + 0.5, z + 4.5), mat(VIO, vbands("vio.1", 3, 1, SIDES), tips("vio.0", 2, SIDES),
                          border("gold.3", ("south",), "b")), name="cape")
            # kite shield on the left forearm (outside face to -x / front)
            el, hd = pts["elbow_l"], pts["hand_l"]
            mid = tuple((el[i] + hd[i]) / 2 for i in range(3))
            fwd = fr == "atk"
            if fwd:
                c = (mid[0] + 1.5, mid[1], mid[2] - 2.75)
                r.box((c[0] - 5.0, c[1] - 7.5, c[2] - 0.75), (c[0] + 5.0, c[1] + 6.5, c[2] + 0.75), shield_p, name="shield")
            else:
                c = (mid[0] - 2.25, mid[1] - 1.0, mid[2] - 0.5)
                with r.lean(c, 0, "y"):
                    r.box((c[0] - 0.75, c[1] - 7.5, c[2] - 5.0), (c[0] + 0.75, c[1] + 6.5, c[2] + 5.0),
                          mat(IRON, border("gold.3", ("west",)), decal(["...........", "....BBB....", "...B.B.B...", "...BB.BB...",
                              "..BBB.BBB..", "..B..X..B..", ".....X.....", "....X......", ".....X.....", "....X......", ".....X.....",
                              "...VVVVV...", "....VVV....", ".....V....."], {"B": "bronze.1", "X": "ink.0", "V": "vio.3"}, "west", top=1)),
                          name="shield")
            # long sword
            hx, hy2, hz = pts["hand_r"]
            sa = {"main": 45, "a": 45, "b": 22.5, "atk": -22.5}[fr]
            blen = 13.0
            ca = math.cos(math.radians(sa))
            if ca > 0.1:
                blen = min(blen, (hy2 - 1.0) / ca - 2.0)
            with held(r, (hx, hy2, hz), sa + 180):
                r.box((hx - 0.6, hy2 - 0.5, hz - 0.6), (hx + 0.6, hy2 + 3.0, hz + 0.6), GRIP, name="sgrip")
                r.box((hx - 0.9, hy2 + 3.0, hz - 0.9), (hx + 0.9, hy2 + 4.0, hz + 0.9), mat(GOLD), name="pommel")
            with held(r, (hx, hy2, hz), sa):
                r.box((hx - 0.75, hy2 + 0.5, hz - 2.75), (hx + 0.75, hy2 + 1.5, hz + 2.75), mat(GOLD), name="guard")
                r.box((hx - 0.4, hy2 + 1.5, hz - 1.0), (hx + 0.4, hy2 + 1.5 + blen, hz + 1.0), mat(STEEL, border("steel.3", SIDES, "lr"),
                      lambda f, x, y, w, h: "vio.2" if f in ("east", "west") and x == w // 2 and y < h // 2 else None), name="blade")
        figure(r, S, pose, P, head=head, over=over)
    return r


# =========================================================================================== bell thief
def bell_thief(mob, note):
    """Bell thief Mushi (희귀): a low, quick thief in a ragged grey cloak with violet trim (the rare mark), a hood
    pulled over a face masked with a violet rag, bright gold eyes, a stolen bronze bell strapped on the back with
    crossed ropes, three bell clappers hanging from the belt. Frames: rest (crouched, a clapper in hand), a/b scurry,
    atk (clapper_throw: arm cocked back over the head)."""
    r = Rig(mob, note, tex=256, feet=-16.0)
    CG = ["ink.2", "dye_slate.0", "dye_slate.1", "dye_slate.2"]
    cloak = mat(CG, tips("ink.2", 2, SIDES), vbands("dye_slate.0", 3, 1, SIDES))
    trim = border("vio.3", SIDES, "b")
    under_c = mat(["ink.1", "ink.2", "leather.0", "leather.1"])
    wrap = mat(["leather.0", "leather.1", "dye_linen.1", "dye_linen.2"], wraps("leather.0", 3, SIDES))
    S = skel(0.95, torso=(10.0, 9.0, 6.0), thigh=6.5, shin=6.5)
    P = {"thigh": under_c, "shin": wrap, "foot": mat(["ink.0", "leather.0", "leather.1", "leather.2"]), "pelvis": under_c,
         "waist": under_c, "torso": mat(CG, vbands("ink.2", 3, 0, SIDES)), "upper": cloak, "fore": wrap,
         "hand": mat(["skin_d.0", "skin_d.1", "skin_d.2", "skin_d.3"]), "neck": mat(INK), "knee": wrap, "shoulder": cloak}
    crouch = {"leg_l": (45, -22.5), "leg_r": (22.5, -45), "lean": -22.5, "head": (22.5, 0)}
    poses = {
        "main": dict(crouch, arm_l=("xy", 45, 22.5), arm_r=(22.5, 45)),
        "a": dict(crouch, leg_l=(67.5, 0), leg_r=(0, -45), arm_l=("xy", 45, 22.5), arm_r=(45, 90)),
        "b": dict(crouch, leg_l=(0, -45), leg_r=(67.5, 0), arm_l=("xy", 45, 45), arm_r=(0, 22.5)),
        "atk": dict(crouch, leg_l=(45, 0), leg_r=(-22.5, -45), lean=-22.5, arm_l=(90, 90), arm_r=(157.5, 202.5), head=(0, 0)),
    }
    for fr, pose in poses.items():
        r.frame(fr)

        def head(r, pts):
            nx, ny, nz = pts["neck"]
            cy = ny + 3.5
            face = decal(["........", "........", "........", ".KE..EK.", "VVVVVVVV", "VVVVVVVV", "VVVVVVVV"],
                         {"K": "ink.1", "E": "gold.4", "V": "vio.2"}, "north", top=0)
            r.box((4.5, cy - 3.25, nz - 3.75), (11.5, cy + 3.25, nz + 3.25), mat(["skin_d.0", "skin_d.1", "skin_d.2", "skin_d.3"], face), name="face")
            r.box((4.25, cy - 3.5, nz - 4.0), (11.75, cy - 0.5, nz + 2.0), mat(VIO, tips("vio.0", 2, SIDES)), faces=("north", "east", "west", "down"), name="rag")
            r.box((10.5, cy - 6.0, nz - 4.1), (11.5, cy - 3.0, nz - 3.6), mat(VIO, tips("vio.0", 1, SIDES)), name="ragtail")
            # hood with a forward brim, peak falling back
            hood = mat(CG, tips("ink.2", 2, SIDES), vbands("dye_slate.0", 3, 0, SIDES))
            # cowl sides hang to the shoulders, a peaked brim shades the eyes, the point falls down the back
            r.box((3.5, cy - 4.5, nz - 4.5), (12.5, cy + 4.0, nz + 4.5), hood, faces=("east", "west", "up", "south"), name="hood")
            r.box((3.25, cy + 1.75, nz - 5.75), (12.75, cy + 4.25, nz - 4.0), mat(CG, border("vio.3", ("north", "east", "west"), "b")), name="hoodbrim")
            r.box((6.5, cy + 4.0, nz - 5.0), (9.5, cy + 5.5, nz - 2.0), hood, name="hoodpoint")
            r.box((5.5, cy - 2.0, nz + 4.0), (10.5, cy + 3.5, nz + 6.5), hood, axis="x", ang=22.5, name="hoodpeak")
            r.box((5.75, cy + 0.5, nz - 3.9), (6.75, cy + 1.25, nz - 3.8), flat("gold.4"), name="eyel", glow=11)
            r.box((9.25, cy + 0.5, nz - 3.9), (10.25, cy + 1.25, nz - 3.8), flat("gold.4"), name="eyer", glow=11)

        def over(r, pts, fr=fr):
            z = pts["hip"][2]
            hy = pts["hip"][1]
            tt = pts["torso_top"]
            lean = pose.get("lean", 0)
            with r.lean(pts["hip"], lean):
                # cloak over the shoulders down the back to the knees, violet hem
                r.box((2.0, tt - 4.0, z - 3.75), (14.0, tt + 0.75, z + 4.0), mat(CG, tips("ink.2", 2, SIDES), trim), name="cape")
                r.box((2.5, hy - 7.0, z + 3.0), (13.5, tt - 3.0, z + 4.25), mat(CG, vbands("ink.2", 3, 1, SIDES),
                      tips("ink.2", 2, SIDES), trim), name="cloakback")
                back_top = r.pt((8, tt + 4.0, z + 8.0))
                for s_ in (-1, 1):
                    r.box((3.0, tt - 6.0, z - 3.4), (13.0, tt - 5.0, z - 3.1), mat(["wood.1", "wood.2", "dye_linen.1", "dye_linen.2"],
                          hbands("wood.1", 2, 0, SIDES)), axis="z", ang=22.5 * s_, name=f"rope{s_}")
                r.box((3.0, tt + 0.5, z + 3.5), (13.0, tt + 1.5, z + 6.0), mat(["wood.1", "wood.2", "dye_linen.1", "dye_linen.2"]), name="ropeover")
                # belt with three clappers
                r.box((2.75, hy + 0.5, z - 3.5), (13.25, hy + 1.75, z + 3.5), mat(LEATHER), name="belt")
                for i, x in enumerate((3.25, 6.0, 12.5)):
                    r.box((x - 0.3, hy - 2.5, z - 3.9), (x + 0.3, hy + 0.5, z - 3.5), mat(IRON), name=f"crod{i}")
                    r.box((x - 1.0, hy - 4.5, z - 4.6), (x + 1.0, hy - 2.5, z - 2.8), mat(IRON, lambda f, x_, y, w, h: "steel.3" if y == 0 else None), name=f"cball{i}")
            # the stolen bell hangs upright on the back from a yoke over the shoulders (mouth down, verdigris, gold band)
            bt = back_top
            bell(r, (bt[0], bt[1] + 4.0, bt[2] + 0.5), 14.0, 11.0, paint=bell_paint(BRONZE, True, "gold.3"), name="loot",
                 hollow=flat("ink.0"))
            r.box((bt[0] - 0.75, bt[1] + 4.0, bt[2] - 0.25), (bt[0] + 0.75, bt[1] + 5.5, bt[2] + 1.25), mat(IRON), name="lootloop")
            # clapper in the right hand (thrown on the attack)
            hx, hy2, hz = pts["hand_r"]
            d = pts["dir_r"]
            tip = (hx + d[0] * 3.0, hy2 + d[1] * 3.0, hz + d[2] * 3.0)
            r.seg((hx, hy2, hz), ang_of(d), 3.0, 0.75, 0.75, mat(IRON), name="clrod")
            r.obox(tip, (3.0, 3.0, 3.0), mat(IRON, lambda f, x, y, w, h: "steel.3" if y == 0 else None,
                                              lambda f, x, y, w, h: "gold.3" if f in SIDES and y == h - 1 else None), name="clball")
        figure(r, S, pose, P, head=head, over=over)
    return r


# =========================================================================================== archbishop serban
# Remade from the user's concept (docs/concepts/serban_concept.png, docs/modules/mob_remake.md §6.1): "what silence
# takes becomes void". Serban's NAME was erased (lore_serban: the order struck him from its rolls), so only his face
# and his hands are starry void; everything under the vestments - the knight-chaplain's grey plate - stays solid.
SB_PLATE = ["ink.2", "steel.0", "steel.1", "steel.2"]
SB_DARK = ["ink.2", "steel.0", "steel.1", "steel.2"]
SB_VIO = ["ink.2", "vio.0", "vio.1", "vio.2"]
SB_STARS = ["parch.5", "vio.5", "cyan.5", "parch.5", "mythic.3"]


def sb_void(k=0):
    """Starry void (face and hands only): deep indigo-violet nebula, sparse one-texel stars."""
    neb = ["ink.1", "vio.0", "dye_indigo.0", "vio.1", "dye_indigo.1", "epic.0", "vio.1", "dye_indigo.1"]

    def f(face, x, y, w, h):
        fk = FACES.index(face) * 17
        hv = H(x, y, k * 13 + fk)
        if hv % 19 == 0:
            return SB_STARS[(hv >> 6) % len(SB_STARS)]
        n = max(0, H(x // 2, y // 2, k + fk) % 5 + H(x // 3, y // 3, k * 3 + fk) % 4 - 2)
        if face == "down":
            n = 0
        if face == "up":
            n = min(7, n + 2)
        return neb[min(7, n)]
    return f


def plate(tone=SB_PLATE, trim=None, ridge=False, lames=0):
    """Polished grey plate: lit top edge, cool body, a dark lower lip; ``lames`` = overlapping strap rows,
    ``ridge`` = a raised centre line on the front, ``trim`` = gold edge at the bottom."""
    ov = []
    if trim:
        ov.append(lambda f, x, y, w, h: trim if f in SIDES and h >= 2 and y == h - 1 else None)
    if lames:
        ov.append(lambda f, x, y, w, h: "steel.0" if f in SIDES and y % lames == lames - 1 else None)
    if ridge:
        ov.append(lambda f, x, y, w, h: "steel.2" if f == "north" and x == w // 2 else None)
    ov.append(lambda f, x, y, w, h: "steel.2" if f in ("north", "west") and H(x, y, 77) % 23 == 0 else None)
    return mat(tone, *ov)


def chasuble(trim_in=None, k=0):
    """Purple chasuble cloth with gold edging (on the opening side ``trim_in`` = 'l' / 'r' column) and fold lines."""
    def edge(f, x, y, w, h):
        if f in SIDES and h >= 4 and y >= h - 1:
            return "gold.3"
        if f == "north" and trim_in == "l" and x <= 0:
            return "gold.3"
        if f == "north" and trim_in == "r" and x >= w - 1:
            return "gold.3"
        if f == "north" and trim_in and (x == 1 if trim_in == "l" else x == w - 2):
            return "gold.1"
        return None
    fold = lambda f, x, y, w, h: ("vio.1" if H(x, w, k + FACES.index(f)) % 4 == 0 and y > 0 else None) if f in SIDES else None
    return mat(SB_VIO, edge, fold)


def breast_crest():
    """The grey breastplate with the Bellwarden order's bell crest scored out: a dark blued-steel ground, the bell
    only a faint engraved outline, crossed by two shallow knife scratches one tone lighter - a scar in the metal, not a
    sign painted on it."""
    rows = ["....KKK....",
            "...KAAAK...",
            "..KAAAAAK..",
            "..KAAAAAK..",
            ".KAAAAAAAK.",
            ".KAAAAAAAK.",
            "KKKKKKKKKKK",
            ".....K.....",
            "....KKK...."]
    crest = decal(rows, {"K": "steel.0", "A": None}, "north", top=1)

    def gouge(f, x, y, w, h):
        """three scraped-bright cuts, only across the bell itself (the dark fill), so the silhouette stays whole"""
        if f != "north":
            return None
        c = (w - 11) // 2
        xx, yy = x - c, y - 1
        if 0 <= yy < len(rows) and 0 <= xx < 11 and rows[yy][xx] != "." and (xx - yy) in (0, 4):
            return "steel.2"
        return None
    ridge = lambda f, x, y, w, h: "steel.2" if f == "north" and x == w // 2 and y >= 11 else None  # noqa: E731
    return mat(["steel.0", "steel.1", "steel.1", "steel.2"], gouge, crest, ridge,
               lambda f, x, y, w, h: "steel.0" if f in SIDES and (x == 0 or x == w - 1) else None, rim=False)


def blessing_hand(r, hc, forward=False):
    """The raised left hand in the old knight-chaplain's two-finger blessing (the habit of crossing himself): palm to
    the front, index and middle fingers straight up, ring and little fingers folded, thumb across them. Void, drawn a
    size larger than the fist so the gesture reads from across the arena."""
    x, y, z = hc
    vp = sb_void(61)
    r.box((x - 2.1, y - 2.0, z - 1.0), (x + 2.1, y + 1.5, z + 1.0), vp, name="bpalm")
    # index (toward the middle of the body, +x for the left hand) and middle finger up
    for i, (fx, ln) in enumerate(((x + 1.35, 4.0), (x + 0.2, 4.5))):
        r.box((fx - 0.55, y + 1.5, z - 0.7), (fx + 0.55, y + 1.5 + ln, z + 0.5), sb_void(62 + i), name=f"bfin{i}")
    # ring and little folded down over the palm
    for i, fx in enumerate((x - 0.9, x - 1.65)):
        r.box((fx - 0.45, y + 0.5, z - 1.7), (fx + 0.45, y + 1.75, z - 0.8), sb_void(64 + i), name=f"bfold{i}")
    # thumb across the folded fingers
    r.box((x - 1.9, y - 0.25, z - 1.8), (x + 0.4, y + 0.6, z - 0.9), sb_void(66), name="bthumb")
    # a faint violet glint on the fingertips
    r.box((x + 0.2 - 0.55, y + 5.75, z - 0.75), (x + 1.9, y + 6.0, z + 0.55), flat("vio.4"), name="bglint", glow=12)


def sb_crozier(r, hand, ang=180.0, up=20.0, down=None, cast=False):
    """Archbishop's crozier as in the full-length concept: a long dark shaft with spaced gold bands and a gold ferrule;
    above the grip a large bronze lantern knop (a pierced box between two gold collars, dark window slots, a glowing
    core when he channels), a slim neck with curled iron horns, a gold knob, and the bronze bell on top."""
    shaft = mat(["ink.1", "ink.2", "dye_slate.0", "dye_slate.1"], hbands("gold.3", 7, 0, SIDES),
                lambda f, x, y, w, h: "dye_slate.2" if f in SIDES and (x + y) % 3 == 0 else None)
    goldp = mat(["gold.1", "gold.2", "gold.3", "gold.4"], border("gold.1", SIDES, "b"))
    ironp = mat(["ink.1", "ink.2", "steel.0", "steel.1"])
    lantern = mat(BRONZE, lambda f, x, y, w, h: ("vio.4" if cast else "ink.1")
                  if f in SIDES and 1 <= y <= h - 2 and x in (1, w - 2) and w >= 4 else None,
                  lambda f, x, y, w, h: "bronze.1" if f in SIDES and (y == 0 or y == h - 1) else None)
    rise = -math.cos(math.radians(ang))
    if rise > 0.3:
        up = min(up, (31.5 - r.feet - hand[1]) / rise - 17.0)
    top = r.seg(hand, ang, up, 1.5, 1.5, shaft, name="czshaft")
    if down:
        r.seg(hand, ang + 180, down, 1.5, 1.5, shaft, name="czshaftb")
        end = kb.along(hand, ang + 180, down)
        with held(r, end, ang):
            ex, ey, ez = end
            r.box((ex - 1.1, ey - 0.25, ez - 1.1), (ex + 1.1, ey + 2.5, ez + 1.1), goldp, name="czfoot")
    with held(r, top, ang):
        tx, ty, tz = top
        r.box((tx - 1.5, ty - 2.0, tz - 1.5), (tx + 1.5, ty - 0.75, tz + 1.5), goldp, name="czcol0")
        r.box((tx - 2.0, ty - 0.75, tz - 2.0), (tx + 2.0, ty + 0.25, tz + 2.0), goldp, name="czcol1")
        r.box((tx - 2.6, ty + 0.25, tz - 2.6), (tx + 2.6, ty + 5.25, tz + 2.6), lantern, name="czlantern",
              glow=12 if cast else 0)
        r.box((tx - 2.0, ty + 5.25, tz - 2.0), (tx + 2.0, ty + 6.25, tz + 2.0), goldp, name="czcol2")
        r.box((tx - 0.9, ty + 6.25, tz - 0.9), (tx + 0.9, ty + 9.0, tz + 0.9), mat(BRONZE), name="czneck")
        for s_ in (-1, 1):
            r.box((tx + s_ * 0.9, ty + 7.25, tz - 0.4), (tx + s_ * 3.5, ty + 8.0, tz + 0.4), ironp, name=f"czarm{s_}")
            r.box((tx + s_ * 2.75, ty + 8.0, tz - 0.4), (tx + s_ * 3.5, ty + 9.75, tz + 0.4), ironp, name=f"czup{s_}")
            r.box((tx + s_ * 3.5, ty + 9.0, tz - 0.4), (tx + s_ * 4.25, ty + 9.75, tz + 0.4), ironp, name=f"cztip{s_}")
        r.box((tx - 1.4, ty + 9.0, tz - 1.4), (tx + 1.4, ty + 10.25, tz + 1.4), goldp, name="czknob")
        bell(r, (tx, ty + 15.75, tz), 5.5, 4.75, paint=bell_paint(BRONZE, True, "bronze.1"), name="czbell",
             hollow=flat("vio.4" if cast else "ink.0"), glow_mouth=15 if cast else 0)
        r.box((tx - 0.5, ty + 15.75, tz - 0.5), (tx + 0.5, ty + 16.75, tz + 0.5), mat(BRONZE), name="czloop")


def serban(mob, note):
    """Archbishop Serban (boss, ~4.7 blocks): a towering knight-chaplain gone to the cult. Broad grey plate (great
    rounded pauldrons with dark edges, a light breastplate with the Bellwarden crest gouged out, faulds and tassets)
    under a long violet chasuble that falls from the shoulders in an A-line to near the floor, open down the front and
    edged in gold along its vertical edges; a classic tall mitre (two pointed panels, gold edging, one bronze bell
    emblem, a small gold cross at the tip); a starry void face with small, fierce glowing eyes; void hands - the left
    held before the chest in the two-finger blessing, the right out at his side on a heavy bell-caged battle crozier;
    a long violet cape falling from under the pauldrons to the floor.
    Frames: rest, a/b glide, atk (crozier swung forward, the blessing hand thrust out), cast (crozier raised, the
    bell's mouth flaring, the left palm open with violet light)."""
    r = Rig(mob, note, tex=512, feet=-16.0)
    # final-boss proportions: long legs and a tall broad torso under a SMALL head - the menace is in the height, the
    # shoulders and the spreading cape, not in a big head or a big hat
    S = skel(1.0, foot=(4.0, 1.5, 5.5), shin=8.0, shin_w=3.5, thigh=8.25, thigh_w=4.0, leg_gap=2.25,
             pelvis=(10.0, 3.0, 6.5), torso=(12.0, 13.5, 6.5), waist=10.0, shoulder_in=0.75, upper=7.5, upper_w=3.75,
             fore=7.0, fore_w=3.5, hand=(3.5, 3.5, 3.5), neck=0.5, neck_w=3.5)
    dark = plate(SB_DARK)
    sleeve = mat(SB_VIO, lambda f, x, y, w, h: "vio.0" if f in SIDES and x % 3 == 0 and y > 0 else None, rim=False)
    P = {"thigh": dark, "shin": dark, "foot": dark, "pelvis": dark, "waist": dark, "torso": dark,
         "upper": plate(SB_DARK, lames=3), "fore": plate(SB_DARK), "hand": sb_void(71), "neck": sb_void(72),
         "shoulder": sleeve, "knee": dark}
    bless = (22.5, 135, "open")
    poses = {
        "main": {"arm_l": bless, "arm_r": ("xy", 22.5, 22.5)},
        "a": {"arm_l": bless, "arm_r": ("xy", 22.5, 22.5), "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5)},
        "b": {"arm_l": bless, "arm_r": ("xy", 22.5, 22.5), "leg_l": (-22.5, -22.5), "leg_r": (22.5, 0)},
        "atk": {"arm_l": (67.5, 112.5, "open"), "arm_r": (67.5, 90), "leg_l": (22.5, 0), "leg_r": (-22.5, 0)},
        "cast": {"arm_l": (45, 135, "open"), "arm_r": ("xy", 67.5, 157.5), "head": (-22.5, 0)},
    }
    for fr, pose in poses.items():
        r.frame(fr)
        cast = fr == "cast"
        sway = {"a": 1.0, "b": -1.0}.get(fr, 0.0)
        pose = dict(pose)
        if pose["arm_l"][-1] == "open" and pose["arm_l"][0] != "free":
            pose["arm_l"] = pose["arm_l"][:2]

        def head(r, pts, cast=cast):
            nx, ny, nz = pts["neck"]
            cy = ny - 0.25
            hh, hw = 6.5, 3.25
            r.box((8 - hw, cy, nz - hw), (8 + hw, cy + hh, nz + hw), sb_void(73), name="head")
            fz = nz - hw
            # narrow slanted eyes, inner ends low (a glare, not a stare), each with a thin cold-cyan halo, and a dim
            # violet glow sunk into the brow above them
            for s_ in (-1, 1):
                ex = 8 + s_ * 1.5
                r.obox((ex, cy + 3.6, fz - 0.2), (1.9, 0.6, 0.35), flat("parch.5"), axis="z", ang=-s_ * 22.5, name=f"eye{s_}", glow=15)
                r.obox((ex, cy + 3.6, fz - 0.08), (2.5, 1.1, 0.12), flat("cyan.4@150"), axis="z", ang=-s_ * 22.5, name=f"eyeg{s_}", glow=13)
            r.box((8 - 2.75, cy + 4.25, fz - 0.06), (8 + 2.75, cy + 4.75, fz - 0.02), flat("ink.0@200"), name="brow")
            # ---- the mitre: kept to about one head high, narrower than the head, so it crowns him instead of
            # dwarfing him; violet panels with thin gold edging, gold centre orphrey, a gold bell, a small cross
            top = cy + hh
            r.box((8 - hw - 0.15, top - 0.4, nz - hw - 0.15), (8 + hw + 0.15, top + 0.35, nz + hw + 0.15),
                  mat(["gold.1", "gold.2", "gold.2", "gold.3"]), name="mband")
            body = mat(SB_VIO, border("gold.3", ("north", "south"), "lr"), border("gold.3", ("east", "west"), "lr"),
                       lambda f, x, y, w, h: "gold.3" if f in ("north", "south") and abs(x - (w - 1) / 2) < 0.6 else None,
                       rim=False, low=False)
            peak = mat(SB_VIO, border("gold.3", ("north", "south"), "tr"), rim=False, low=False)
            for zc, nm in ((nz - 1.3, "f"), (nz + 1.3, "b")):
                r.box((8 - 2.75, top + 0.35, zc - 1.1), (8 + 2.75, top + 4.0, zc + 1.1), body, name=f"mit{nm}")
                r.obox((8, top + 4.0, zc), (3.9, 3.9, 2.2), peak, axis="z", ang=45, name=f"mpk{nm}")
            bell(r, (8, top + 3.6, nz - 2.45), 2.0, 1.9, paint=mat(["gold.1", "gold.2", "gold.3", "gold.4"]), name="memb")
            r.box((7.7, top + 6.5, nz - 0.3), (8.3, top + 7.75, nz + 0.3), mat(GOLD), name="mcross1", glow=6)
            r.box((7.2, top + 7.0, nz - 0.3), (8.8, top + 7.45, nz + 0.3), mat(GOLD), name="mcross2", glow=6)
            for s_ in (-1, 1):
                x = 8 + s_ * 1.75
                r.box((x - 0.6, cy - 2.5, nz + hw), (x + 0.6, top + 0.3, nz + hw + 0.5), mat(SB_VIO, border("gold.3", SIDES, "b")),
                      name=f"lappet{s_}")

        def over(r, pts, fr=fr, cast=cast, sway=sway):
            z = pts["hip"][2]
            hy = pts["hip"][1]
            tt = pts["torso_top"]
            tz0 = z - 3.5
            # ---- chasuble (as in the full-length concept): back and sides fall straight to the ankles; two front
            # panels hang from the shoulders, flat against the body, leaving only a narrow dark opening down the
            # middle; gold runs down the inner edges and along the hem, with a stitched scroll band above the hem
            mid = hy - 2.5
            fz0, fz1 = z - 4.4, z - 3.4

            def front(inner, hem, w_off=0.0):
                def o(f, x, y, w, h):
                    if f == "north":
                        if (inner == "r" and x >= w - 1) or (inner == "l" and x <= 0):
                            return "gold.3"
                        if hem and y == h - 1:
                            return "gold.3"
                        if hem and h - 4 <= y <= h - 3 and (x + y) % 3 == 0:
                            return "gold.2"
                    if f in ("east", "west") and hem and y == h - 1:
                        return "gold.3"
                    return None
                return mat(SB_VIO, o, lambda f, x, y, w, h: "vio.1" if f == "north" and x % 4 == 2 and y > 0 else None,
                           rim=False, low=False)
            for i, (y1, y0) in enumerate(((tt + 0.5, mid), (mid, 0.25))):
                xo = sway * i
                hem = i == 1
                back = mat(SB_VIO, lambda f, x, y, w_, h, hem=hem: "gold.3" if hem and f in SIDES and y == h - 1 else None,
                           lambda f, x, y, w_, h: "vio.1" if f in SIDES and x % 4 == 1 and y > 0 else None,
                           rim=False, low=False)
                w = (13.5, 15.0)[i]
                dz = (0.0, 0.3)[i]
                r.box((8 - w / 2 + xo, y0, fz1 - dz), (8 + w / 2 + xo, min(y1, tt - 0.5), z + 3.25 + dz), back, name=f"chb{i}")
                gap = (3.0, 3.25)[i]
                for s_, nm in ((-1, "l"), (1, "r")):
                    xa, xb = (8 - w / 2 - 0.25 + xo, 8 - gap + xo) if s_ < 0 else (8 + gap + xo, 8 + w / 2 + 0.25 + xo)
                    r.box((xa, y0, fz0 - dz), (xb, y1, fz1 - dz), front("r" if s_ < 0 else "l", hem), name=f"chf{nm}{i}")
            # what shows in the opening: the dark breastplate with the faint gouged crest, then the dark under-robe
            r.box((8 - 3.25, hy - 1.0, fz0 + 0.3), (8 + 3.25, tt - 0.25, fz1), breast_crest(), name="breast")
            r.box((8 - 3.5, 0.25, fz0 + 0.35), (8 + 3.5, hy - 1.0, fz1), mat(["ink.1", "ink.2", "steel.0", "steel.0"],
                  lambda f, x, y, w, h: "steel.1" if f == "north" and (y % 4 == 3) else None, rim=False, low=False), name="under")
            r.box((8 - 3.25, tt - 0.75, z - 3.0), (8 + 3.25, tt + 1.25, z + 3.0), plate(SB_DARK), name="gorget")
            # gold chain collar hanging in a V from the shoulders
            for k in range(5):
                for s_ in (-1, 1):
                    cx_, cy_ = 8 + s_ * (4.5 - k * 1.0), tt - 0.25 - k * 0.9
                    r.box((cx_ - 0.4, cy_ - 0.4, fz0 - 0.35), (cx_ + 0.4, cy_ + 0.4, fz0 + 0.05), flat("gold.3" if k % 2 else "gold.4"),
                          name=f"chain{k}{s_}")
            r.box((7.3, tt - 5.4, fz0 - 0.45), (8.7, tt - 4.2, fz0 + 0.05), mat(["gold.2", "gold.3", "gold.3", "gold.4"]), name="chainp")
            # ---- pauldrons: two broad rounded lames of violet cloth over plate, dark edges, gold rim
            edge = lambda f, x, y, w, h: ("gold.3" if f in SIDES and y == h - 1 else  # noqa: E731
                                          "vio.0" if (f in SIDES and (x == 0 or x == w - 1)) or (f == "up" and (x == 0 or x == w - 1 or y == 0 or y == h - 1)) else None)
            for s_, key in ((-1, "sh_l"), (1, "sh_r")):
                edge_in = lambda f, x, y, w, h: "vio.0" if f in SIDES and (y == h - 1 or x == 0 or x == w - 1) else None  # noqa: E731
                sx, sy, sz = pts[key]
                ox = s_ * 0.75
                r.box((sx - 2.25 + ox, sy + 2.5, sz - 2.75), (sx + 2.25 + ox, sy + 3.5, sz + 2.75), mat(SB_VIO, edge_in, rim=False), name=f"plc{s_}")
                r.box((sx - 3.5 + ox, sy + 0.25, sz - 3.6), (sx + 3.5 + ox, sy + 2.5, sz + 3.6), mat(SB_VIO, edge_in, rim=False), name=f"pl0{s_}")
                r.box((sx - 3.4 + ox * 1.8, sy - 2.0, sz - 3.5), (sx + 3.4 + ox * 1.8, sy + 0.25, sz + 3.5), mat(SB_VIO, edge_in, rim=False), name=f"pl1{s_}")
                r.box((sx - 3.1 + ox * 2.5, sy - 4.0, sz - 3.25), (sx + 3.1 + ox * 2.5, sy - 2.0, sz + 3.25), mat(SB_VIO, edge, rim=False), name=f"pl2{s_}")
            r.box((8 - 6.0, tt - 1.0, z - 1.0), (8 + 6.0, tt + 1.0, z + 3.5), mat(SB_VIO, rim=False, low=False), name="yoke")
            # gold cuffs at both wrists
            for sfx in ("l", "r"):
                hc, dv = pts["hand_" + sfx], pts["dir_" + sfx]
                wc = tuple(hc[i] - dv[i] * 2.4 for i in range(3))
                ang_ = math.degrees(math.atan2(dv[0], -dv[1])) if abs(dv[2]) < 0.5 else 0.0
                axis_ = "z" if abs(dv[2]) < 0.5 else "x"
                if axis_ == "x":
                    ang_ = math.degrees(math.atan2(-dv[2], -dv[1]))
                r.obox(wc, (4.1, 2.0, 4.1), mat(SB_VIO, lambda f, x, y, w, h: "gold.3" if f in SIDES and y in (0, h - 1) else None,
                       rim=False, low=False), axis=axis_, ang=ang_, name=f"cuff{sfx}")
            # ---- the hands
            hl = pts["hand_l"]
            if fr == "cast":
                hx, hy2, hz = hl
                r.box((hx - 1.6, hy2 - 1.0, hz - 1.6), (hx + 1.6, hy2 + 0.75, hz + 1.6), sb_void(74), name="lpalmup")
                r.obox((hx, hy2 + 2.0, hz), (2.25, 2.25, 2.25), mat(["vio.3", "vio.4", "vio.4", "vio.5"]), axis="y", ang=45,
                       name="palmlight", glow=15)
            else:
                blessing_hand(r, (hl[0], hl[1] - 2.0, hl[2] - 0.5))
            hr = pts["hand_r"]
            r.box((hr[0] - 1.6, hr[1] - 1.6, hr[2] - 1.6), (hr[0] + 1.6, hr[1] + 1.6, hr[2] + 1.6), sb_void(75), name="rfist")
            if fr == "atk":
                sb_crozier(r, hr, ang=180.0, up=3.0, down=8.0)
            elif fr == "cast":
                sb_crozier(r, hr, ang=180.0, up=14.0, down=6.0, cast=True)
            else:
                sb_crozier(r, hr, ang=180.0, up=22.0, down=hr[1] - 1.75)
            # ---- a long violet cape from under the pauldrons to the floor, widening a little toward the hem, with
            # deep vertical folds and a gold hem; it hangs a hand's width off the back so the outline reads as cloth
            cape_hem = lambda f, x, y, w, h: "gold.3" if f in SIDES and y == h - 1 else None  # noqa: E731
            cape_fold = lambda f, x, y, w, h: (("vio.0" if x % 4 == 0 else "vio.1" if x % 4 == 1 else None)  # noqa: E731
                                               if f in ("south", "north") and y > 0 else None)
            cape = mat(SB_VIO, cape_fold, rim=False, low=False)
            cape_low = mat(SB_VIO, cape_hem, cape_fold, rim=False, low=False)
            cape_tiers = ((tt + 1.5, hy, 15.0, 4.25), (hy, 0.0, 18.0, 5.0))
            for i, (y1, y0, w, zb) in enumerate(cape_tiers):
                xo = -sway * 0.5 * i
                r.box((8 - w / 2 + xo, y0, z + 3.0), (8 + w / 2 + xo, y1, z + zb),
                      cape_low if i == 1 else cape, name=f"cape{i}")
        figure(r, S, pose, P, head=head, over=over)
    return r


# =========================================================================================== gargoyle
GARG = {"skin": ["ink.2", "ash.1", "ash.2", "ash.3"], "vein": "gold.3", "membrane": ["ink.2", "vio.1", "ink.4", "vio.2"],
        "eye": "vio.4", "moss": None}
GARG_MOSS = dict(GARG, skin=["ink.2", "ash.1", "ash.2", "ash.3"], moss=["dye_moss.1", "dye_moss.2", "dye_moss.3", "xp.3"],
                 membrane=["ink.2", "dye_moss.0", "ink.4", "dye_moss.1"])


def gargoyle(mob, c, note):
    """Belfry gargoyle: a crouched polished-blackstone grotesque come alive - a heavy chest and shoulders, hunched
    spine ridge, haunches and a long drooping spade tail, a big horned head (heavy brow, violet eyes, fanged jaw, swept
    ram-like horns with gold tips), thick stone-boned bat wings with dark leathery membranes, gold veins through the
    stone. Moss (elite): pale moss patches and hanging moss, a moss ruff and a gold chain collar with a small bell.
    Frames: rest glide, up / down wing beat, atk (dive: claws thrown forward, wings swept up, jaw open)."""
    r = Rig(mob, note, tex=256, feet=0.0)
    moss = c["moss"]
    mo = [spots(moss[2], 3, ("up", "north", "east", "west"), k=7, size=2)] if moss else []
    stone = mat(c["skin"], *mo, lambda f, x, y, w, h: c["vein"] if f in SIDES and (x * 2 + y * 3) % 11 == 0 and y > 0 else None)
    stone_d = mat(c["skin"], *mo)
    claw = lit_flat("ink.0", "ash.3")
    memb = mat(c["membrane"], lambda f, x, y, w, h: c["membrane"][1] if f in ("up", "down") and y >= h - 2 else None,
               lambda f, x, y, w, h: c["membrane"][1] if f in ("up", "down") and (x + 2 * y) % 9 == 0 and y < h - 2 else None,
               lambda f, x, y, w, h: c["membrane"][2] if f in ("up", "down") else None,
               *([spots(moss[1], 4, ("up",), k=3, size=2)] if moss else []))
    frames = {"main": (22.5, 0, False), "up": (45, 0, False), "down": (-22.5, 0, False), "atk": (45, -22.5, True)}
    for fr, (flap, pitch, atk) in frames.items():
        r.frame(fr)
        with r.lean((8, 8, 8), pitch):
            # torso: chest mass, belly, haunches
            r.box((3.5, 4.5, 1.5), (12.5, 12.0, 9.0), stone, name="chest")
            r.box((4.75, 4.25, 8.5), (11.25, 10.5, 14.0), stone, name="belly")
            r.box((4.0, 4.75, 12.5), (12.0, 10.75, 17.0), stone_d, name="haunch")
            r.box((3.0, 9.5, 2.0), (13.0, 13.25, 7.0), stone, name="shoulders")
            r.box((5.0, 3.75, 2.5), (11.0, 4.75, 8.0), mat(["ash.1", "ash.2", "ash.3", "ash.4"], hbands("ash.1", 2, 0, ("east", "west", "north"))), name="breast")
            for i, (z, h) in enumerate(((3.5, 3.0), (7.0, 2.5), (10.5, 2.25), (14.0, 1.75))):
                y0 = 13.25 if i == 0 else 10.5
                r.box((7.25, y0, z - 0.75), (8.75, y0 + h, z + 0.75), claw, axis="x", ang=-22.5, name=f"spine{i}")
            # tail: drooping back, curling at the end, spade tip
            t1 = r.seg((8, 7.5, 16.5), -90, 5.0, 2.5, 2.5, stone_d, name="tail0")
            t2 = r.seg(t1, -67.5 if fr != "up" else -90, 5.0, 2.0, 2.0, stone_d, name="tail1")
            t3 = r.seg(t2, -112.5 if fr != "down" else -67.5, 4.0, 1.5, 1.5, stone_d, name="tail2")
            r.obox(t3, (3.5, 0.75, 3.0), claw, name="tailspade")
            # forelimbs (claws forward on the dive)
            for s_ in (-1, 1):
                x = 8 + s_ * 3.75
                if atk:
                    e = r.seg((x, 7.0, 3.5), 112.5, 5.0, 3.0, 3.0, stone, name=f"farm{s_}")
                    hnd = r.seg(e, 90, 4.0, 2.5, 2.5, stone, name=f"ffore{s_}")
                else:
                    e = r.seg((x, 7.0, 3.5), 22.5, 4.5, 3.0, 3.0, stone, name=f"farm{s_}")
                    hnd = r.seg(e, 135, 4.0, 2.5, 2.5, stone, name=f"ffore{s_}")
                for j, dx in enumerate((-0.9, 0.9)):
                    r.box((hnd[0] + dx - 0.4, hnd[1] - 0.7, hnd[2] - 2.0), (hnd[0] + dx + 0.4, hnd[1] + 0.3, hnd[2] + 0.25), claw, name=f"fclaw{s_}{j}")
                k_ = r.seg((x, 6.5, 14.0), 67.5 if not atk else 22.5, 4.5, 3.25, 3.25, stone_d, name=f"hthigh{s_}")
                f_ = r.seg(k_, -22.5 if not atk else -67.5, 4.0, 2.25, 2.25, stone_d, name=f"hshin{s_}")
                r.box((f_[0] - 1.4, f_[1] - 0.75, f_[2] - 2.25), (f_[0] + 1.4, f_[1] + 0.5, f_[2] + 0.5), claw, name=f"hfoot{s_}")
            # wings from the shoulders: thick bone arm, membrane panels
            for s_ in (-1, 1):
                wing(r, (8 + s_ * 4.75, 11.75, 4.0), s_, flap, 14.0, 10.0, 2.5, memb, name="w", thick=1.5)
            # head: big skull, heavy brow, snout, jaw, ram horns, eyes
            hz = 1.5
            with r.lean((8, 10.0, hz), 22.5 if atk else 0):
                eye = decal(["..........", "BBBBBBBBBB", ".BBE..EBB.", ".........."], {"B": c["skin"][0], "E": c["eye"]}, "north", top=0)
                r.box((4.0, 7.0, hz - 6.0), (12.0, 13.0, hz + 1.0), mat(c["skin"], eye, *mo), name="skull")
                r.box((3.5, 11.25, hz - 6.75), (12.5, 13.5, hz - 2.5), stone, name="brow")
                snout = mat(c["skin"], decal([".K..K."], {"K": "ink.0"}, "north", top=0))
                r.box((5.0, 7.5, hz - 9.25), (11.0, 10.75, hz - 5.75), snout, name="snout")
                fang = flat("dye_linen.3")
                with r.lean((8, 7.5, hz - 1.0), -22.5 if atk else 0):
                    r.box((5.0, 5.25, hz - 8.75), (11.0, 7.5, hz - 0.5), stone_d, name="jaw")
                    r.box((5.5, 7.25, hz - 8.5), (10.5, 7.5, hz - 2.0), flat("hp.0"), name="tongue")
                    for j, x in enumerate((5.5, 9.75)):
                        r.box((x, 7.5, hz - 8.5), (x + 0.75, 8.75, hz - 7.75), fang, name=f"fangl{j}")
                for j, x in enumerate((5.75, 9.5)):
                    r.box((x, 6.5, hz - 9.0), (x + 0.75, 7.5, hz - 8.25), fang, name=f"fangu{j}")
                r.box((5.5, 10.0, hz - 6.1), (7.0, 11.0, hz - 5.9), flat(c["eye"]), name="eyel", glow=13)
                r.box((9.0, 10.0, hz - 6.1), (10.5, 11.0, hz - 5.9), flat(c["eye"]), name="eyer", glow=13)
                for s_ in (-1, 1):
                    x = 8 + s_ * 3.25
                    h1 = r.seg((x, 12.5, hz - 3.0), 180, 3.5, 2.25, 2.25, stone, name=f"horn{s_}")
                    h2 = r.seg(h1, 225, 3.5, 1.75, 1.75, stone, name=f"hornb{s_}")
                    h3 = r.seg(h2, 270, 3.0, 1.25, 1.25, stone_d, name=f"hornc{s_}")
                    r.seg(h3, 315, 1.75, 1.0, 1.0, flat("gold.4"), name=f"horntip{s_}")
                    r.box((x + s_ * 2.0 - 0.75, 9.0, hz - 2.5), (x + s_ * 2.0 + 0.75, 12.0, hz + 0.0), stone_d, name=f"ear{s_}")
                if moss:
                    r.box((4.5, 5.0, hz - 8.0), (11.5, 6.5, hz + 0.5), mat(moss, tips(moss[0], 1, SIDES, rows=1)), name="mossbeard")
                    r.box((5.0, 2.5, hz - 7.5), (6.25, 5.0, hz - 6.25), mat(moss), name="mosshang1")
                    r.box((9.75, 2.0, hz - 6.5), (11.0, 5.0, hz - 5.25), mat(moss), name="mosshang2")
            if moss:
                r.box((2.5, 8.5, 0.0), (13.5, 13.5, 4.5), mat(moss, tips(moss[0], 2, SIDES), streaks(moss[3], 3, SIDES)), name="ruff")
                r.box((3.25, 6.25, -0.5), (12.75, 7.25, 3.5), mat(GOLD, vbands("gold.1", 2, 0, SIDES)), name="collar")
                bell(r, (8, 6.25, -0.75), 2.5, 2.25, paint=mat(GOLD), name="collarbell", hollow=flat("ink.0"))
    return r


# =========================================================================================== hush echo
def echo(mob, note):
    """Wandering last words (떠도는 유언): a volumetric ghost doll - a shrouded head whose face is a deep dark hollow with
    two faint cold eyes and a long open slot of a mouth (still trying to say it), a misty translucent body tapering to
    wisps, a solid bronze bell clapper hanging in the chest like a heart (glowing core), long blank paper scrolls
    streaming from the shoulders and waist like unread letters. Frames: rest, b drift (wisps and scrolls swing), atk
    (lunge: arms reach out, the mouth stretches, the core blazes)."""
    r = Rig(mob, note, tex=256, feet=-6.0)
    mist = mat(["vio.2@160", "frost.0@160", "frost.1@170", "frost.2@185"], tips("vio.3@150", 2, SIDES))
    mist2 = mat(["vio.1@125", "vio.2@130", "frost.0@140", "frost.1@150"], tips("vio.2@115", 2, SIDES))
    shroud = mat(["frost.0@200", "frost.1@205", "frost.2@215", "parch.5@225"], vbands("frost.0@190", 3, 1, SIDES), tips("frost.0@170", 2, SIDES))
    paper = mat(PAPER, lambda f, x, y, w, h: "dye_linen.0" if f in SIDES and y == h - 1 and x % 2 == 0 else None,
                lambda f, x, y, w, h: "dye_linen.1" if f in SIDES and y % 4 == 3 else None)
    for fr in ("main", "b", "atk"):
        r.frame(fr)
        sw = {"b": 1.0, "atk": 0.0}.get(fr, -1.0)
        lean = -22.5 if fr == "atk" else 0
        with r.lean((8, 12, 8), lean):
            # shroud head: a hood of pale cloth round a dark face hollow
            r.box((4.0, 16.5, 4.75), (12.0, 25.0, 11.75), shroud, faces=("up", "east", "west", "south"), name="shroud")
            r.box((4.0, 23.5, 4.0), (12.0, 25.0, 5.0), shroud, name="shroudbrow")
            for s_ in (-1, 1):
                r.box((8 + s_ * 3.5 - 0.5, 16.5, 4.0), (8 + s_ * 3.5 + 0.5, 23.5, 5.0), shroud, name=f"shroudside{s_}")
            r.box((4.5, 16.5, 4.75), (11.5, 23.5, 5.25), flat("ink.0@230"), name="hollow")
            mh = 3.5 if fr == "atk" else 2.25
            r.box((7.0, 17.25, 4.5), (9.0, 17.25 + mh, 4.6), flat("vio.1@230"), name="mouth")
            r.box((5.75, 21.0, 4.5), (6.75, 21.75, 4.6), flat("cyan.4"), name="eyel", glow=12)
            r.box((9.25, 21.0, 4.5), (10.25, 21.75, 4.6), flat("cyan.4"), name="eyer", glow=12)
            # body: chest, waist, wisps
            r.box((4.25, 10.0, 5.0), (11.75, 16.75, 11.0), mist, name="chest")
            r.box((5.0, 4.0, 5.75), (11.0, 10.0, 10.25), mist2, name="waist")
            for i, (x, ln) in enumerate(((6.0, 5.0), (8.0, 7.0), (10.0, 4.5))):
                r.seg((x + sw * 0.5, 4.5, 8.0), 22.5 * sw * (1 if i != 1 else 0.5) - 22.5, ln, 1.75, 1.75, mist2, name=f"wisp{i}")
            # clapper heart: string, rod, bronze ball, glowing core
            r.box((7.75, 13.0, 7.75), (8.25, 16.5, 8.25), flat("dye_linen.1"), name="string")
            r.box((7.4, 10.0, 7.4), (8.6, 13.0, 8.6), mat(BRONZE), name="rod")
            r.box((6.25, 7.5, 6.25), (9.75, 11.0, 9.75), mat(BRONZE, lambda f, x, y, w, h: "gold.4" if y == 0 else None), name="ball")
            r.box((7.0, 8.5, 6.0), (9.0, 10.25, 6.3), flat("cyan.5" if fr == "atk" else "cyan.4"), name="core", glow=15)
            # arms: misty sleeves
            for s_ in (-1, 1):
                sh = (8 + s_ * 4.75, 16.0, 8.0)
                if fr == "atk":
                    e = r.seg(sh, 90, 4.5, 2.25, 2.25, mist, name=f"arm{s_}")
                    r.seg(e, 90, 4.0, 1.75, 1.75, mist2, name=f"hand{s_}")
                else:
                    e = r.seg(sh, 22.5 * sw * s_, 4.5, 2.25, 2.25, mist, name=f"arm{s_}")
                    r.seg(e, 22.5, 3.5, 1.75, 1.75, mist2, name=f"hand{s_}")
            # blank scrolls streaming from the shoulders and the waist (curled ends)
            for i, (x, y, ln, z) in enumerate(((3.25, 16.0, 13.0, 10.5), (12.75, 15.5, 11.0, 10.0), (8.0, 9.0, 9.0, 11.25))):
                ang = -22.5 + sw * 22.5 * (1 if i % 2 else -1) * 0.5
                end = r.seg((x, y, z), ang, ln, 2.25, 0.4, paper, name=f"scroll{i}")
                r.obox(end, (2.5, 1.0, 1.0), mat(PAPER), name=f"scrollcurl{i}")
    return r


# =========================================================================================== herald of silence
def herald(mob, note):
    """Herald of Silence (world boss, ~8 blocks): a bell tower that walks. Legs are stepped stone buttress piers, the
    body is a belfry storey of tuff block with pointed arch openings and the great bronze bell still hanging inside,
    the head is the lantern stage with four open arches and a void eye blazing in its hollow, under a slate spire with
    a broken gold cross; the arms are crenellated rampart walls ending in iron-banded masonry fists. Frames: rest,
    a/b (3-beat with rest) heavy stride, atk (toll_fall: both rampart arms raised overhead, the tower bowing in, the
    eye flaring)."""
    r = Rig(mob, note, tex=512, feet=-16.0)
    block = mat(TUFF, lambda f, x, y, w, h: "dye_slate.0" if f in SIDES and (y % 4 == 3 or (x + (y // 4) * 3) % 6 == 0) else None,
                lambda f, x, y, w, h: "dye_moss.1" if f in SIDES and H(x, y, 31) % 23 == 0 else None)
    block2 = mat(["ash.1", "ash.2", "ash.3", "ash.4"], lambda f, x, y, w, h: "ash.1" if f in SIDES and (y % 3 == 2 or (x + (y // 3) * 2) % 5 == 0) else None)
    slate = mat(["ink.1", "ink.2", "dye_slate.0", "dye_slate.1"], hbands("ink.1", 2, 0, SIDES))
    band = mat(GOLD, vbands("gold.1", 3, 0, SIDES))
    frames = {"main": (0, 0, (22.5, 22.5), (22.5, 22.5), 0), "a": (22.5, -22.5, (0, 22.5), (45, 45), 0),
              "b": (-22.5, 22.5, (45, 45), (0, 22.5), 0), "atk": (22.5, -22.5, (157.5, 180), (157.5, 180), -22.5)}
    for fr, (ll, lr, al, ar, bow) in frames.items():
        r.frame(fr)
        hip_y = 13.0
        # legs: stepped buttress piers
        for s_, sw in ((-1, ll), (1, lr)):
            x = 8 + s_ * 5.0
            with r.lean((x, hip_y, 8), sw):
                r.box((x - 3.0, 3.0, 5.0), (x + 3.0, hip_y + 1.0, 11.0), block, name=f"pier{s_}")
                r.box((x - 3.5, 7.0, 4.0), (x + 3.5, 9.0, 11.5), block2, name=f"pierstep{s_}")
                r.box((x - 4.0, 0.0, 3.0), (x + 4.0, 3.0, 12.0), block2, name=f"plinth{s_}")
                r.box((x - 2.0, 3.0, 2.5), (x + 2.0, 8.0, 4.0), block, name=f"spur{s_}")
        with r.lean((8, hip_y, 8), bow):
            # foundation course + belfry storey
            r.box((-1.0, hip_y - 1.0, 1.0), (17.0, hip_y + 2.0, 15.0), block2, name="course")
            body = mat(TUFF, lambda f, x, y, w, h: "dye_slate.0" if f in SIDES and (y % 4 == 3 or (x + (y // 4) * 3) % 6 == 0) else None,
                       decal(["...................", "...................", "......KKKKKKK......", ".....KK.....KK.....", "....KK.......KK....",
                              "....K.........K....", "....K.........K....", "....K.........K....", "....K.........K....", "....K.........K....",
                              "....K.........K....", "....K.........K....", "....K.........K....", "....K.........K...."],
                             {"K": "ink.2"}, "north", top=0))
            r.box((0.0, hip_y + 2.0, 1.5), (16.0, hip_y + 15.0, 14.5), body, name="storey")
            # the arch opening is a dark recess; the great bell hangs inside, its lip showing
            r.box((4.0, hip_y + 3.0, 1.25), (12.0, hip_y + 11.5, 1.75), flat("ink.0"), name="archvoid")
            bell(r, (8, hip_y + 11.0, 2.75), 8.0, 7.0, paint=bell_paint(BRONZE, True, "gold.3"), name="greatbell",
                 hollow=flat("vio.1"), glow_mouth=8)
            for s_ in (-1, 1):
                x = 8 + s_ * 8.25
                r.box((x - 1.25, hip_y + 1.0, 0.5), (x + 1.25, hip_y + 16.0, 3.0), block2, name=f"rib{s_}")
                r.box((x - 1.25, hip_y + 1.0, 12.0), (x + 1.25, hip_y + 16.0, 14.5), block2, name=f"ribb{s_}")
            r.box((-0.5, hip_y + 14.5, 1.0), (16.5, hip_y + 16.0, 15.0), band, name="band")
            # lantern head with the void eye, spire roof, broken gold cross
            hy0 = hip_y + 16.0
            lant = mat(TUFF, lambda f, x, y, w, h: "ink.0" if f in SIDES and 2 <= x < w - 2 and 1 <= y < h - 1 and not (y == 1 and x in (2, w - 3)) else None)
            r.box((3.0, hy0, 3.5), (13.0, hy0 + 7.0, 12.5), lant, name="lantern")
            r.box((6.0, hy0 + 2.5, 3.25), (10.0, hy0 + 6.0, 3.6), lit_flat("vio.3", "vio.5"), name="eye", glow=15)
            r.box((7.25, hy0 + 3.5, 3.0), (8.75, hy0 + 5.0, 3.3), flat("parch.5"), name="pupil", glow=15)
            r.box((5.0, hy0 + 2.0, 6.0), (11.0, hy0 + 6.5, 10.0), lit_flat("vio.1", "vio.3"), name="eyeglow", glow=10)
            for s_ in (-1, 1):
                x = 8 + s_ * 5.0
                r.box((x - 1.0, hy0, 3.0), (x + 1.0, hy0 + 7.5, 5.0), block2, name=f"lpost{s_}")
            r.box((2.0, hy0 + 7.0, 2.5), (14.0, hy0 + 8.5, 13.5), block2, name="cornice")
            r.box((3.5, hy0 + 8.5, 4.0), (12.5, hy0 + 10.5, 12.0), slate, name="spire1")
            r.box((5.0, hy0 + 10.5, 5.5), (11.0, hy0 + 12.5, 10.5), slate, name="spire2")
            r.box((6.5, hy0 + 12.5, 7.0), (9.5, hy0 + 14.5, 9.0), slate, name="spire3")
            r.box((7.5, hy0 + 14.5, 7.5), (8.5, hy0 + 17.5, 8.5), mat(GOLD), name="cross")
            r.box((6.0, hy0 + 16.0, 7.6), (8.0, hy0 + 16.75, 8.4), mat(GOLD), name="crossarm", axis="z", ang=-22.5)
            sh = {-1: (-2.5, hip_y + 12.5, 8.0), 1: (18.5, hip_y + 12.5, 8.0)}
        # rampart arms (world angles from the bowed shoulders)
        for s_, (ua, fa) in ((-1, al), (1, ar)):
            shp = r.pt(sh[s_]) if False else sh[s_]
            if bow:
                # follow the bow approximately: shoulders move forward/down with the tower
                shp = (shp[0], shp[1] - 1.0, shp[2] - 3.0)
            r.obox(shp, (7.0, 6.0, 8.0), block2, name=f"shoulder{s_}")
            for j, dz in enumerate((-2.5, 0.0, 2.5)):
                r.box((shp[0] - 3.5 + (1.0 if s_ < 0 else 0), shp[1] + 3.0, shp[2] + dz - 0.9),
                      (shp[0] + 3.5 - (1.0 if s_ > 0 else 0), shp[1] + 4.5, shp[2] + dz + 0.9), block2, name=f"merlon{s_}{j}")
            e = r.seg(shp, ua, 9.0, 5.0, 6.0, block, name=f"uarm{s_}")
            f = r.seg(e, fa, 9.0, 6.0, 6.5, block, name=f"farm{s_}")
            hv = kb.P_dir(fa)
            fist = tuple(f[i] + hv[i] * 2.5 for i in range(3))
            r.obox(fist, (7.5, 6.0, 7.5), block2, axis="x", ang=fa, name=f"fist{s_}")
            r.obox(tuple(f[i] + hv[i] * 0.25 for i in range(3)), (8.0, 1.5, 8.0), mat(IRON, vbands("steel.2", 3, 1, SIDES)), axis="x", ang=fa, name=f"fband{s_}")
    return r


def herald_shards():
    """Bell shards orbiting the herald (spin part): eight bronze / verdigris pieces on a ring at chest height."""
    r = Rig("herald_of_silence_shards", "herald shards: bronze bell fragments orbiting the walking tower", tex=128, feet=-16.0)
    r.frame("main")
    for i in range(8):
        a = math.radians(i * 45 + 10)
        x, z = 8 + math.sin(a) * 19.0, 8 + math.cos(a) * 19.0
        y = 22.0 + (i % 3) * 2.5
        shard(r, (x, y - 16.0 + 16.0, z), (3.5 - (i % 2), 4.5, 1.25), ang=22.5 * (1 if i % 2 else -1), axis="z",
              tone=BRONZE if i % 3 else VERD, name=f"s{i}")
    return r


# =========================================================================================== registry
def builds():
    return [
        (zealot("hush_zealot", ZEALOT, "cult zealot: cowl and sewn bone mask grown into the shoulder cape, black robe, "
                "violet sash, hand at the throat, bearded axe"), {"shadow": 0.45, "plate_lift": 0.3}),
        (zealot("zealot_flagellant", FLAGELLANT, "flagellant: bare scarred torso, sewn mask cowl with a gold thorn "
                "circlet, three-tailed spiked scourge"), {"shadow": 0.45, "plate_lift": 0.35}),
        (cantor("hush_cantor", "cult cantor: bell-shaped cowl, bronze resonator plate for a mouth, violet stole, gold "
                "bell buttons, hand bell"), {"shadow": 0.45, "plate_lift": 0.3}),
        (cantor("grand_cantor", "grand cantor: pipe-organ frame on the back, gold-rimmed bell cowl, violet mantle, "
                "bell baton", grand=True), {"shadow": 0.5, "plate_lift": 0.9}),
        (crossbowman("hush_crossbowman", "belfry crossbowman: bell kettle helm with gold band, gagged face, padded black "
                     "tunic, paper-slip bolt quiver, heavy bronze-prod crossbow"), {"shadow": 0.45, "plate_lift": 0.35}),
        (vanguard("hush_vanguard", "renegade knight: inverted-bell great helm with a glowing cross visor, gold oath "
                  "engraving, bell-lip pauldrons, violet cape, cracked oath shield, long sword"), {"shadow": 0.5, "plate_lift": 0.45}),
        (bell_thief("rare_bell_thief", "bell thief Mushi: ragged grey cloak with violet hem, violet rag mask, stolen "
                    "bronze bell on the back, three clappers on the belt"), {"shadow": 0.45, "plate_lift": 0.4}),
        (serban("archbishop_serban", "archbishop serban: knight-chaplain plate under a violet chasuble, defaced order "
                "crest, mitre with bell emblem and cross, starry void face and hands, two-finger blessing, bell crozier, "
                "long violet cape"), {"shadow": 0.8, "plate_lift": 1.3, "scale": 1.15, "walk": ["a", "main", "b", "main"],
                "tail": ["    ambient: {particle: reverse_portal, count: 6, spread: 1.1, speed: 0.02, at: [0, 2.3, -0.3], every: 8}",
                         "    fx:",
                         "      attack: {particle: end_rod, count: 14, speed: 0.12, ring: 0.4, at: [0.48, 2.71, 1.21]}",
                         "      cast: {particle: reverse_portal, count: 24, speed: 0.3, ring: 0.8, at: [0, 2.05, -0.44]}"]}),
        (gargoyle("belfry_gargoyle", GARG, "belfry gargoyle: polished blackstone grotesque, gold veins, horned brow, "
                  "fanged jaw, thick stone-boned bat wings"), {"shadow": 0.6, "pitch": True, "y": 0.4, "walk": ["main", "up", "main", "down"]}),
        (gargoyle("belfry_gargoyle_moss", GARG_MOSS, "moss gargoyle: moss-patched stone, moss ruff and beard, gold "
                  "chain collar with a bell"), {"shadow": 0.6, "pitch": True, "y": 0.4, "walk": ["main", "up", "main", "down"]}),
        (echo("hush_echo", "wandering last words: translucent ghost doll, hollow O mouth, bronze clapper heart, blank "
              "paper strips"), {"shadow": 0.3, "bob": 0.1, "death": "fade", "walk": ["main", "b"]}),
        (herald("herald_of_silence", "herald of silence: walking bell tower, buttress legs, belfry storey with the great "
                "bell inside, lantern head with the void eye, rampart arms"), {"shadow": 1.2, "plate_lift": 0.4,
                "walk": ["a", "main", "b", "main"], "extra": ["{model: mob_body/herald_of_silence_shards_rm, at: [0, 1.5, 0], scale: 1.0, spin: 24}"]}),
        (herald_shards(), None),
        (executioner("hush_executioner", "executioner: tall drooping cone hood with a gold bell, leather vest, bandaged "
                     "bare arms, broad square-ended sword"), {"shadow": 0.5, "plate_lift": 0.6}),
    ]


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-preview", action="store_true")
    ap.add_argument("--content", action="store_true")
    ap.add_argument("only", nargs="*")
    a = ap.parse_args(argv)
    bl = builds()
    rigs = [b for b, _ in bl]
    kb.write(rigs, ITEMS, HEADER)
    for r in rigs:
        print(r.mob, kb.count(r))
    if a.content:
        kb.apply_content([(b, o) for b, o in bl if o is not None])
    if not a.no_preview:
        pick = [r for r in rigs if not a.only or r.mob in a.only]
        print(kb.sheet(pick, PREV / "belfry_frames.png"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
