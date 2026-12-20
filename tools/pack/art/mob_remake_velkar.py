#!/usr/bin/env python3
"""Final boss 벨카르 (Velkar, 적막왕) model (docs/modules/mob_remake.md §6, batch 4).

Lore (WORLD.md §25, content/codex/lore_ch6_7.yml lore_velkar_voice / lore_velkar_king, quest_chapters.md ch7): the day
after the Day of Silence a man walked barefoot over the shards of the fallen great bell and swallowed the last piece
bare-handed - weeping, "the face of someone for whom it is too loud". The shard lodged in his throat and has sung
there for two hundred years; he cannot speak; the silent world the cult preaches is what HE wants. Cultists pray with a
hand on the throat, mimicking him.

Design (the game's climax - the biggest, most elaborate body in the game, ~4.5 blocks at the mob's scale 1.6):
- silhouette: a towering gaunt king in a floor-length black mantle that flares into a wide triangle, inside a broken
  ring of the great bell's own lip worn as a high collar, a jagged crown of bell-bronze shards, a broken halo of shards
  hanging behind his head, a great bell clapper carried as a sceptre-mace;
- focal point: the resonance shard in his throat, white-cyan light (the only cyan on him) with cracks running from it
  over neck and chest; thin cyan tear tracks run from his deep eyes (he is still crying);
- the left hand clutches the throat (the gesture the cult copies), bare feet under the hem (he came barefoot);
- palette: cult black and violet, engraved gold, bell bronze with verdigris, ashen skin.
Phase 2 (``p2*`` frames - the shard tears out of him): he hovers off the ground with the mantle torn to ribbons, a
cluster of crystals bursting from the throat and chest, cracks of light all over, the crown shattered into floating
pieces, head thrown back in a silent scream with light in the mouth, arms spread, the halo blown apart.

Frames: main (rest), a / b (walk, 4-beat with rest), atk (clapper swung overhead), cast (left hand torn from the
throat and thrust out, the shard flaring), p2 / p2_a / p2_b (phase-2 hover), p2_atk (phase-2 blast, both arms forward).
The rig plays main / a / b / atk; ``cast`` and ``p2*`` are declared for the fight's phase / cast presentation.

Run: python3 tools/pack/art/mob_remake_velkar.py [--no-preview] [--content]
"""
from __future__ import annotations

import argparse
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_remake_kit_bv as kb  # noqa: E402
from mob_remake_kit_bv import (Rig, border, decal, flat, hbands, lit_flat, mat, spots, streaks, tips, vbands,  # noqa: E402,F401
                               H, SIDES, FACES, figure, robe, bell, bell_paint, shard, skel, ang_of,
                               INK, ROBE, IRON, GOLD, VIO, BRONZE, VERD)

ROOT = HERE.parents[2]
RP = ROOT / "resourcepack"
ITEMS = RP / "items" / "mob_remake_velkar.yml"
PREV = RP / "build" / "previews" / "mob_remake"
HEADER = ("Final boss Velkar (tools/pack/art/mob_remake_velkar.py, docs/modules/mob_remake.md): one standalone rig model,\n"
          "head / limbs / props baked into every frame; p2* = phase-2 look, cast = channel pose.")

ASH = ["hair_grey.0", "hair_grey.1", "dye_linen.0", "dye_linen.1"]          # ashen skin
HAIR = ["ink.1", "ink.2", "hair_grey.0", "hair_grey.1"]
SHARD = ["cyan.3", "cyan.4", "cyan.5", "parch.5"]
MANTLE = ["ink.0", "ink.1", "ink.2", "ink.4"]


def crack(rows_only=False, k=0, dense=3):
    """Cyan crack lines (branching, from the top edge downward) on north faces."""
    def o(f, x, y, w, h):
        if f not in ("north",):
            return None
        for i in range(dense):
            c0 = (w // 2) + (i - dense // 2) * max(2, w // (dense + 1))
            path = c0 + ((y + i) // 2) * (1 if i % 2 else -1) * (1 if H(i, k) % 2 else -1)
            if x == path and y < h * (0.45 + 0.15 * (i % 2)):
                return "cyan.4" if y % 3 else "cyan.5"
        return None
    return o


def crystal(r, base, ang, ln, w, name, axis="x", glow=15):
    """A resonance crystal: a glowing white-cyan column and a narrower tip along yz (axis x) / xy (axis z) angle."""
    plane = "yz" if axis == "x" else "xy"
    col = mat(SHARD, lambda f, x, y, ww, hh: "parch.5" if f in ("up", "north", "west") and x == 0 else None)
    m = r.seg(base, ang, ln * 0.65, w, w, col, plane=plane, name=name, glow=glow)
    r.seg(m, ang, ln * 0.35, w * 0.55, w * 0.55, flat("parch.5"), plane=plane, name=name + "t", glow=glow)


def velkar():
    r = Rig("velkar", "velkar, king of silence: shard-throated gaunt king, broken bell collar, shard crown, clapper "
            "sceptre, broken halo; p2 = the shard bursting out", tex=512, feet=-16.0)
    skin = mat(ASH, lambda f, x, y, w, h: "hair_grey.0" if f in SIDES and x % 3 == 0 and y > h // 2 else None)
    robe_p = mat(ROBE, lambda f, x, y, w, h: "gold.3" if f == "north" and abs(x - w // 2) <= 0 else None,
                 lambda f, x, y, w, h: ROBE[0] if f in SIDES and H(x, w, 3) % 5 == 0 and y > 0 else None,
                 lambda f, x, y, w, h: "gold.2" if f in SIDES and h >= 6 and y == h - 2 else None)
    chest_p1 = mat(ROBE, crack(k=1, dense=3), lambda f, x, y, w, h: "gold.3" if f == "north" and y == h - 1 else None,
                   lambda f, x, y, w, h: "vio.2" if f == "north" and (x in (1, w - 2)) else None)
    chest_p2 = mat(["ink.1", "ink.2", "vio.1", "vio.2"], crack(k=2, dense=5), lambda f, x, y, w, h: "cyan.3" if f in ("east", "west") and (x + y) % 6 == 0 else None)
    sleeve = mat(ROBE, border("gold.3", SIDES, "b"), lambda f, x, y, w, h: "vio.2" if f in SIDES and y == h - 2 else None)
    S = skel(1.2, thigh=6.5, shin=6.5, torso=(13.0, 11.0, 7.5), waist=11.0, pelvis=(11.0, 2.5, 7.0), upper=7.0, upper_w=4.0,
             fore=6.5, fore_w=3.75, hand=(3.75, 3.75, 3.75), neck=1.5, neck_w=4.0, foot=(3.5, 1.5, 5.0), shoulder_in=0.75)

    frames = {
        # name: (pose, phase2, lift)
        "main": ({"arm_l": ("free", 45, 135), "arm_r": (0, 22.5)}, False, 0.0),
        "a": ({"arm_l": ("free", 45, 135), "arm_r": (0, 22.5), "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5)}, False, 0.0),
        "b": ({"arm_l": ("free", 45, 135), "arm_r": (0, 0), "leg_l": (-22.5, -22.5), "leg_r": (22.5, 0)}, False, 0.0),
        "atk": ({"arm_l": ("free", 45, 135), "arm_r": (112.5, 135), "lean": -22.5, "head": (0, 0),
                 "leg_l": (22.5, 0), "leg_r": (-22.5, -22.5)}, False, 0.0),
        "cast": ({"arm_l": (90, 90), "arm_r": (67.5, 112.5), "head": (-22.5, 0)}, False, 0.0),
        "p2": ({"arm_l": ("xy", 67.5, 67.5), "arm_r": ("xy", 67.5, 67.5), "head": (-22.5, 0), "leg_l": (22.5, 0), "leg_r": (0, -22.5)}, True, 2.0),
        "p2_a": ({"arm_l": ("xy", 45, 45), "arm_r": ("xy", 67.5, 67.5), "head": (-22.5, 0), "leg_l": (0, 0), "leg_r": (22.5, 0)}, True, 2.75),
        "p2_b": ({"arm_l": ("xy", 67.5, 67.5), "arm_r": ("xy", 45, 45), "head": (-22.5, 0), "leg_l": (22.5, 22.5), "leg_r": (0, -22.5)}, True, 1.25),
        "p2_atk": ({"arm_l": (67.5, 90), "arm_r": (67.5, 90), "lean": -22.5, "head": (0, 0), "leg_l": (22.5, 0), "leg_r": (0, -22.5)}, True, 2.0),
    }
    for fr, (pose, p2, lift) in frames.items():
        r.frame(fr)
        r.feet = -16.0 + lift
        sway = {"a": 1.5, "b": -1.5, "p2_a": 1.0, "p2_b": -1.0}.get(fr, 0.0)
        cast = fr in ("cast", "p2_atk")
        P = {"thigh": mat(ROBE), "shin": skin, "foot": skin, "pelvis": robe_p, "waist": robe_p,
             "torso": chest_p2 if p2 else chest_p1, "upper": sleeve, "fore": sleeve, "hand": skin, "neck": skin,
             "shoulder": mat(ROBE)}

        def head(r, pts, p2=p2, fr=fr):
            nx, ny, nz = pts["neck"]
            cy = ny + 5.5
            mouth = "...LLLL..." if not p2 else "..MMMMMM.."
            face = decal(["..........", "..........", "BBB....BBB", ".KKK..KKK.", ".KKK..KKK.", "..T....T..",
                          "C.T....T.C", "C..T..T..C", "..........", mouth, "..........." if not p2 else "..MMMMMM..",
                          ".........."],
                         {"B": "ink.2", "K": "ink.0", "T": "cyan.3", "C": "hair_grey.0", "M": "ink.0", "L": "ink.1"},
                         "north", top=0)
            fcrack = [crack(k=5, dense=2)] if p2 else []
            r.box((3.0, cy - 6.0, nz - 5.0), (13.0, cy + 5.5, nz + 5.0), mat(ASH, face, *fcrack), name="head")
            # heavy brow ridge over deep sockets, gaunt cheekbones, long jaw
            r.box((2.75, cy + 1.25, nz - 5.6), (13.25, cy + 2.5, nz - 4.5), mat(ASH, border("hair_grey.0", SIDES, "b")), name="brow")
            r.box((2.5, cy - 3.0, nz - 4.0), (3.25, cy + 0.75, nz + 2.0), mat(ASH), name="cheekl")
            r.box((12.75, cy - 3.0, nz - 4.0), (13.5, cy + 0.75, nz + 2.0), mat(ASH), name="cheekr")
            r.box((4.5, cy - 7.0, nz - 4.75), (11.5, cy - 5.5, nz + 1.0), mat(ASH), name="jaw")
            # glowing pinpoint eyes in the sockets, tear tracks of light (he is still crying)
            for s_ in (-1, 1):
                ex = 8 + s_ * 2.75
                r.box((ex - 0.5, cy - 0.25, nz - 5.15), (ex + 0.5, cy + 0.6, nz - 5.0), flat("parch.5" if p2 else "cyan.5"), name=f"eye{s_}", glow=15)
                r.box((ex - 0.25, cy - 5.0, nz - 5.1), (ex + 0.25, cy - 0.5, nz - 5.0), flat("cyan.4"), name=f"tear{s_}", glow=12)
            if p2:
                r.box((5.0, cy - 5.25, nz - 5.1), (11.0, cy - 2.75, nz - 5.0), flat("cyan.5"), name="screamlight", glow=15)
            # long iron-grey hair falling behind
            hair = mat(HAIR, streaks("ink.1", 3, SIDES, start=2, k=4), tips("ink.1", 2, SIDES))
            r.box((2.5, cy - 10.0, nz - 2.0), (13.5, cy + 6.0, nz + 5.75), hair, faces=("up", "south", "east", "west"), name="hair")
            # crown: gold band, five tall shard points of the great bell (shattered and floating in phase 2)
            r.box((2.5, cy + 4.25, nz - 5.25), (13.5, cy + 6.0, nz + 5.25), mat(GOLD, border("gold.4", SIDES, "t"),
                  lambda f, x, y, w, h: "cyan.4" if f == "north" and x == w // 2 and y == 1 else None), name="crownband")
            spikes = ((3.75, -4.25, 4.0, 22.5), (5.75, -4.75, 5.0, 0), (8.0, -4.75, 5.75, 0), (10.25, -4.75, 4.5, 0), (12.25, -4.25, 3.5, -22.5))
            for i, (x, dz, h, a) in enumerate(spikes):
                if p2 and i in (1, 4):
                    continue
                up = (1.0 + (i % 2) * 1.0) if p2 else 0.0
                h = h * 0.6 if p2 else h
                y0 = cy + 6.0 + up
                with r.lean((x, y0, nz + dz), a + (22.5 if p2 and i % 2 == 0 else 0), "z"):
                    r.box((x - 0.9, y0, nz + dz - 0.6), (x + 0.9, y0 + h * 0.62, nz + dz + 0.6),
                          mat(BRONZE, lambda f, x_, y, w, hh: "cyan.2" if f in SIDES and y >= hh - 2 else None,
                              lambda f, x_, y, w, hh: "bronze.3" if f in SIDES and x_ == 0 else None), name=f"crown{i}")
                    r.box((x - 0.45, y0 + h * 0.62, nz + dz - 0.35), (x + 0.45, y0 + h, nz + dz + 0.35), lit_flat("gold.3", "gold.5"),
                          name=f"crownt{i}")

        def over(r, pts, fr=fr, p2=p2, sway=sway, cast=cast, lift=lift):
            z = pts["hip"][2]
            hy = pts["hip"][1]
            tt = pts["torso_top"]
            lean = pose.get("lean", 0)
            # ---- inner robe to the floor, gold hem, bare feet peek out
            robe(r, hy + 1.0, z, [(12.5, 8.5, 5.0), (14.0, 10.0, 5.5), (15.5, 11.5, 99)], robe_p, sway=sway,
                 hem=mat(GOLD, vbands("gold.1", 3, 0, SIDES)), split=not p2)
            # ---- mantle: side panels flaring out from the shoulders to the floor (a great triangle) + trailing back
            mant = mat(MANTLE, lambda f, x, y, w, hh: "vio.1" if f in SIDES and H(x, w, 9) % 5 == 0 and y > 1 else None,
                       lambda f, x, y, w, hh: "gold.3" if f in SIDES and hh >= 6 and y == hh - 2 else None,
                       lambda f, x, y, w, hh: "ink.4" if f in SIDES and y == 0 else None, tips("ink.0", 2, SIDES))
            lining = mat(VIO, lambda f, x, y, w, h: "vio.3" if y < 2 else None, tips("vio.0", 2, SIDES))
            ln = tt + 0.5
            for s_ in (-1, 1):
                top = (8 + s_ * 7.0, tt + 0.5, z)
                with r.lean(top, 22.5 * s_, "z"):
                    if p2:
                        for j in range(3):
                            ll = ln - 3.0 - (H(j, s_ + 3) % 4) * 2.0
                            zz = z - 4.5 + j * 3.75
                            r.box((top[0] - 0.75, top[1] - ll, zz), (top[0] + 0.75, top[1], zz + 3.25), mant, name=f"mside{s_}{j}")
                    else:
                        r.box((top[0] - 0.75, top[1] - ln + 0.5, z - 4.5), (top[0] + 0.75, top[1], z + 6.5), mant, name=f"mside{s_}")
                        r.box((top[0] - 0.8 + 0.6 * s_, top[1] - ln + 0.5, z - 4.8), (top[0] + 0.8 + 0.6 * s_, top[1], z - 4.2), lining, name=f"mline{s_}")
            back_top = (8, tt + 0.5, z + 5.0)
            with r.lean(back_top, -22.5 + (sway * 0 if not p2 else 0)):
                if p2:
                    for j in range(5):
                        ll = ln - 2.0 - (H(j, 7) % 5) * 2.0
                        x0 = 1.0 + j * 2.8 + sway * 0.5
                        r.box((x0, back_top[1] - ll, z + 5.0), (x0 + 2.4, back_top[1], z + 6.5), mant, name=f"tatter{j}")
                else:
                    r.box((1.0 + sway * 0.4, back_top[1] - ln + 0.5, z + 5.0), (15.0 + sway * 0.4, back_top[1], z + 6.5), mant, name="mback")
            if not p2:
                # the train: a wide trailing hem behind him, closing the triangle between the flared panels
                train = mat(MANTLE, lambda f, x, y, w, hh: "gold.3" if f in SIDES and y == hh - 2 else None,
                            lambda f, x, y, w, hh: "vio.1" if f in SIDES and H(x, w, 5) % 6 == 0 and y > 0 else None, tips("ink.0", 2, SIDES))
                r.box((-4.0 + sway * 0.5, 0.0, z + 8.0), (20.0 + sway * 0.5, 9.0, z + 10.0), train, name="train")
                r.box((-1.0 + sway * 0.3, 9.0, z + 6.5), (17.0 + sway * 0.3, 16.0, z + 8.5), train, name="train2")
            if not p2:
                # silent gold bells sewn along the front edges of the mantle
                for s_ in (-1, 1):
                    for q in range(3):
                        t = 0.45 + q * 0.2
                        x = 8 + s_ * (7.0 + math.sin(math.radians(22.5)) * ln * t)
                        y = tt + 0.5 - math.cos(math.radians(22.5)) * ln * t
                        bell(r, (x, y, z - 5.0), 1.75, 1.5, paint=mat(GOLD), name=f"hembell{s_}{q}")
            # ---- the broken half of the great bell worn behind the head like a cowl, its lip a collar
            with r.lean(pts["hip"], lean):
                bp = bell_paint(BRONZE, True, "gold.3")
                inner = mat(["ink.0", "ink.1", "bronze.0", "bronze.1"], lambda f, x, y, w, h: "cyan.3" if p2 and f == "north" and (x * 3 + y) % 7 == 0 else None)
                cy0 = tt - 1.0
                split = 2.0 if p2 else 0.0
                tilt = 22.5 if p2 else 0.0
                for s_ in (-1, 1):
                    piv = (8 + s_ * 1.0, cy0, z + 5.0)
                    with r.lean(piv, -tilt * s_ * 0.5 * 0 + (tilt * -s_ if p2 else 0), "z"):
                        xo = s_ * split
                        # stacked tiers of the bell profile (half bell: only the back half and the sides)
                        for i, (y0, y1, hw, dz0) in enumerate(((cy0, cy0 + 3.0, 10.0, -5.5), (cy0 + 3.0, cy0 + 8.0, 8.5, -2.5),
                                                                 (cy0 + 8.0, cy0 + 13.5, 7.25, -0.5), (cy0 + 13.5, cy0 + 16.0, 5.0, 1.5))):
                            xa, xb = (8 - hw, 8 - 0.0) if s_ < 0 else (8.0, 8 + hw)
                            r.box((xa + xo, y0, z + 5.5), (xb + xo, y1, z + 7.5), bp, name=f"hb{s_}{i}")
                            # side wall of that tier, wrapping forward
                            sx = (8 - hw) if s_ < 0 else (8 + hw - 1.75)
                            r.box((sx + xo, y0, z + dz0), (sx + 1.75 + xo, y1, z + 5.5), bp, name=f"hs{s_}{i}")
                            # dark hollow inside (seen round the head)
                            r.box((xa + xo + (0.5 if s_ < 0 else 0), y0, z + 5.2), (xb + xo - (0.5 if s_ > 0 else 0), y1, z + 5.5), inner,
                                  name=f"hin{s_}{i}")
                        r.box(((8 - 3.5 if s_ < 0 else 8.0) + xo, cy0 + 16.0, z + 4.0), ((8.0 if s_ < 0 else 8 + 3.5) + xo, cy0 + 17.0, z + 7.5),
                              mat(BRONZE), name=f"hcrown{s_}")
                # flared lip resting on the shoulders (front left broken away)
                r.box((-1.5, cy0 - 1.0, z - 1.0), (17.5, cy0 + 0.25, z + 7.5), mat(BRONZE, border("gold.3", SIDES, "b")), name="lipback")
                r.box((8.5, cy0 - 1.0, z - 5.75), (17.5, cy0 + 0.25, z - 1.0), mat(BRONZE, border("gold.3", SIDES, "b")), name="lipfront")
                r.box((8.3, cy0 - 1.1, z - 5.9), (8.9, cy0 + 0.4, z - 1.0), flat("gold.4"), name="lipbreak")
                # the resonance shard lodged in the throat - the focal point
                nb = pts["neck_base"]
                if not p2:
                    r.box((nb[0] + 0.25, nb[1] + 0.25, nb[2] - 4.0), (nb[0] + 3.25, nb[1] + 4.25, nb[2] - 1.75),
                          mat(SHARD, lambda f, x, y, w, h: "parch.5" if x == 0 or y == 0 else None), name="shard", glow=15)
                    r.box((nb[0] + 1.15, nb[1] + 4.25, nb[2] - 3.5), (nb[0] + 2.35, nb[1] + 5.5, nb[2] - 2.25), flat("parch.5"), name="shardtip", glow=15)
                    for s_ in (-1, 1):
                        r.box((nb[0] + s_ * 2.25 - 0.25, nb[1] - 1.5, nb[2] - 2.6), (nb[0] + s_ * 2.25 + 0.25, nb[1] + 2.5, nb[2] - 2.3),
                              flat("cyan.4"), name=f"vein{s_}", glow=12)
                    if cast:
                        r.box((nb[0] - 2.25, nb[1] - 0.75, nb[2] - 5.5), (nb[0] + 2.25, nb[1] + 4.75, nb[2] - 3.5),
                              mat(["cyan.4@160", "cyan.5@165", "parch.5@180", "parch.5@190"]), name="flare", glow=15)
                else:
                    base = (nb[0], nb[1] + 1.0, nb[2] - 2.5)
                    r.box((base[0] - 2.5, base[1] - 4.0, base[2] - 0.75), (base[0] + 2.5, base[1] + 2.5, base[2] + 1.0),
                          mat(SHARD), name="burstcore", glow=15)
                    crystal(r, base, 135, 7.0, 2.0, "cr0")
                    crystal(r, (base[0] - 2.0, base[1], base[2]), 202.5, 6.0, 1.75, "cr1", axis="z")
                    crystal(r, (base[0] + 2.0, base[1], base[2]), 157.5, 6.0, 1.75, "cr2", axis="z")
                    crystal(r, (base[0] - 1.0, base[1] - 3.0, base[2]), 112.5, 5.0, 1.5, "cr3")
                    crystal(r, (base[0] + 1.5, base[1] - 4.5, base[2]), 135, 4.0, 1.25, "cr4", axis="z")
                    crystal(r, (base[0] - 2.5, base[1] - 1.0, base[2] + 0.5), 225, 5.5, 1.5, "cr5", axis="z")
            # ---- hanging bell sleeves under the forearms
            for sfx in ("l", "r"):
                el, hd = pts["elbow_" + sfx], pts["hand_" + sfx]
                mx, my, mz = ((el[0] + hd[0]) / 2, (el[1] + hd[1]) / 2, (el[2] + hd[2]) / 2)
                r.box((mx - 2.75, my - 5.5, mz - 2.75), (mx + 2.75, my - 0.5, mz + 2.75),
                      mat(ROBE, border("gold.3", SIDES, "b"), lambda f, x, y, w, h: "vio.2" if f in SIDES and y == h - 2 else None,
                          tips("ink.1", 2, SIDES)), name=f"cuff{sfx}")
            # ---- the great clapper: rest / walk = leaning on it, ball on the floor; atk = swung overhead
            if not p2:
                hx, hy2, hz = pts["hand_r"]
                rod = mat(IRON, hbands("steel.2", 4, 0, SIDES))
                ballp = bell_paint(BRONZE, True, "gold.3")
                if fr in ("atk", "cast"):
                    ang = 225 if fr == "atk" else 180
                    top = r.seg((hx, hy2, hz), ang, 10.0, 1.5, 1.5, rod, name="rod")
                    with kb.held(r, top, ang):
                        tx, ty, tz = top
                        r.box((tx - 2.75, ty - 0.5, tz - 2.75), (tx + 2.75, ty + 5.0, tz + 2.75), ballp, name="ball")
                        r.box((tx - 3.0, ty + 1.5, tz - 3.0), (tx + 3.0, ty + 2.5, tz + 3.0), mat(GOLD), name="ballband")
                        r.box((tx - 1.0, ty - 2.5, tz - 1.0), (tx + 1.0, ty - 0.5, tz + 1.0), mat(GOLD), name="collet")
                else:
                    drag = {"a": 1.5, "b": -1.0}.get(fr, 0.0)
                    bx, bz = hx + 0.5, hz - 1.0 + drag
                    r.box((bx - 3.0, 0.0, bz - 3.0), (bx + 3.0, 5.5, bz + 3.0), ballp, name="ball")
                    r.box((bx - 3.25, 2.0, bz - 3.25), (bx + 3.25, 3.0, bz + 3.25), mat(GOLD), name="ballband")
                    r.box((bx - 1.0, 5.5, bz - 1.0), (bx + 1.0, 7.0, bz + 1.0), mat(GOLD), name="collet")
                    r.box((bx - 0.75, 7.0, bz - 0.75), (bx + 0.75, hy2 + 3.0, bz + 0.75), rod, name="rod")
                    r.box((bx - 1.25, hy2 + 3.0, bz - 1.25), (bx + 1.25, hy2 + 4.5, bz + 1.25), mat(IRON), name="rodloop")
            else:
                for sfx in ("l", "r"):
                    hx, hy2, hz = pts["hand_" + sfx]
                    r.box((hx - 1.25, hy2 - 1.25, hz - 2.5), (hx + 1.25, hy2 + 1.25, hz - 1.9), flat("cyan.5"), name=f"palm{sfx}", glow=15)
                    if fr == "p2_atk":
                        crystal(r, (hx, hy2, hz - 2.0), 112.5, 3.0, 1.25, f"pcr{sfx}")
        figure(r, S, pose, P, head=head, over=over)
    r.feet = -16.0
    return r


def velkar_orbit():
    """Spin part: ten pieces of the great bell (bronze, verdigris, two glowing cyan slivers) circling the king."""
    r = Rig("velkar_orbit", "velkar orbit: great-bell fragments and resonance slivers circling the king", tex=128, feet=-16.0)
    r.frame("main")
    for i in range(10):
        a = math.radians(i * 36 + 5)
        rad = 20.0 + (i % 2) * 2.0
        x, z = 8 + math.sin(a) * rad, 8 + math.cos(a) * rad
        y = 22.0 + (i % 4) * 3.0 - 16.0 + 16.0
        if i in (3, 8):
            r.obox((x, y, z), (1.25, 3.5, 1.25), mat(SHARD), name=f"sliver{i}", glow=15)
        else:
            shard(r, (x, y, z), (3.5 - (i % 2), 4.0, 1.25), ang=22.5 * (1 if i % 2 else -1), axis="z",
                  tone=BRONZE if i % 3 else VERD, name=f"o{i}")
    return r


def builds():
    v = velkar()
    o = velkar_orbit()
    return [
        (v, {"shadow": 0.8, "plate_lift": 1.0, "walk": ["a", "main", "b", "main"], "attack": "atk",
             "extra": [f"{{model: {o.mid()}, at: [0, 1.5, 0], scale: 1.0, spin: 30}}"]}),
        (o, None),
    ]


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-preview", action="store_true")
    ap.add_argument("--content", action="store_true")
    a = ap.parse_args(argv)
    bl = builds()
    rigs = [b for b, _ in bl]
    kb.write(rigs, ITEMS, HEADER)
    for r in rigs:
        print(r.mob, kb.count(r))
    if a.content:
        kb.apply_content([(b, o) for b, o in bl if o is not None])
    if not a.no_preview:
        print(kb.sheet(rigs[:1], PREV / "velkar_frames.png", scale=5, size=(300, 300)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
