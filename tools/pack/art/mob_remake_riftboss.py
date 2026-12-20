#!/usr/bin/env python3
"""Rift guardians (docs/modules/mob_remake.md §8, content/mobs/12_rift_guardians.yml, content/rifts/themes.yml).

One guardian per rift theme plus a wanderer that turns up in any of them. Every one is a standalone rig with the head
baked in (mob_remake.md §4) and a silhouette that reads from across the last room:

``rift_millstone``        맷돌지기 (meadow_ruins)    a dressed millstone stood on edge as the whole chest, grain hopper for
                          a head, two stone arms on a yoke and the old horse-mill sweep pole jutting out of its back.
``rift_winch``            사슬 감개 (rusted_grove)    a rusted capstan drum on three girder legs, chain wound round it, a
                          crane jib out front with the lantern that serves as its eye; cast = four chains out in a cross.
``rift_mirror_tailor``    유리 재단사 (glass_halls)   a dressmaker's form on long legs, a pincushion head stuck with pins and
                          one glass monocle, shears for a right hand, a tape measure round the neck; cast = holds up a mirror.
``rift_crypt_warden``     묘실 노병 (frozen_crypt)    an old frost-bitten soldier in a kettle helm with an icicle beard, a
                          coffin lid strapped to the left arm as a shield, a grave spade; cast = lid planted, crouched behind.
``rift_sluice_root``      뿌리 수문지기 (ash_marsh)   a wooden sluice gate walking on the roots that grew through it, gate
                          wheel for a face, leeches on the planks, murk spilling out underneath; cast = gate up, roots down.
``rift_choir_conductor``  성당 지휘자 (void_cathedral) a tall robed choirmaster, white ruff, singing mask, a violet halo of
                          nothing behind the head, a baton and loose hymn sheets; cast = arms spread, sheets ringed.
``rift_tongueless_bell``  추 없는 종 (belfry)         a great cracked bell carried on four iron bracket legs off its yoke,
                          no clapper, only a frayed rope stub in the dark mouth; cast = lifted high, mouth breathing silence.
``rift_veil_fold``        장막 자락 (any theme)       a theatre curtain hanging from a rod in the air, a face and two hands
                          pressing through the cloth from behind; cast = the curtain parts on the dark behind it.

Frames: main, a / b (walk, played a-main-b-main), atk, cast (channel pose, phase 1 ``frames: cast``).

Run: python3 tools/pack/art/mob_remake_riftboss.py [--no-preview] [--content] [id ...]
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent))

import mob_remake_kit_bv as kb  # noqa: E402
from mob_remake_kit_bv import (Rig, border, decal, flat, hbands, lit_flat, mat, spots, streaks, tips, vbands,  # noqa: E402,F401
                               H, SIDES, FACES, bell, bell_paint, GOLD, IRON, STEEL, BRONZE, VIO, INK)

ROOT = HERE.parents[2]
RP = ROOT / "resourcepack"
ITEMS = RP / "items" / "mob_remake_riftboss.yml"
PREV = RP / "build" / "previews" / "bosses"
HEADER = ("Rift guardians (tools/pack/art/mob_remake_riftboss.py, docs/modules/mob_remake.md §8): one standalone rig per\n"
          "guardian, head and props baked into every frame; cast = channel pose.")

STONE = ["ash.1", "ash.2", "ash.3", "ash.4"]
STONE_D = ["dye_slate.0", "dye_slate.1", "ash.1", "ash.2"]
WOOD = ["wood.0", "wood.1", "wood.2", "wood.3"]
WOOD_WET = ["wood.0", "wood.1", "dye_moss.0", "wood.2"]
RUST = ["rust.0", "rust.1", "rust.2", "rust.3"]
STRAW = ["dye_ochre.1", "dye_ochre.2", "dye_ochre.3", "parch.4"]
LINEN = ["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"]
GLASS = ["cyan.2@160", "cyan.3@170", "cyan.4@180", "parch.5@200"]
CUSHION = ["fire.0", "dye_ochre.0", "rust.1", "rust.2"]
FROST = ["dye_slate.1", "dye_slate.2", "frost.0", "frost.1"]
ICE = ["frost.0@200", "frost.1@210", "frost.2@220", "parch.5@230"]
ROOT_P = ["leather.0", "leather.1", "wood.0", "dye_moss.1"]
MURK = ["dye_moss.0@150", "dye_moss.1@160", "ink.2@150", "dye_moss.2@170"]
ROBE = ["ink.1", "ink.2", "ink.3", "ink.4"]
WINE = ["vio.0", "vio.1", "fire.0", "vio.2"]
PAPER = ["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"]

WALK = {"main": (0, 0), "a": (22.5, -22.5), "b": (-22.5, 22.5), "atk": (22.5, -22.5), "cast": (0, 0)}


def disc(r, c, rad, thick, axis, paint, name, glow=0, paint2=None):
    """Octagonal disc / prism: a square and the same square turned 45 degrees about ``axis`` (the disc normal)."""
    s = rad * 2 * 0.83
    size = {"x": (thick, s, s), "y": (s, thick, s), "z": (s, s, thick)}[axis]
    r.obox(c, size, paint, axis=axis, ang=0, name=name, glow=glow)
    r.obox(c, size, paint2 or paint, axis=axis, ang=45, name=name + "r", glow=glow)


def chain_paint():
    return mat(IRON, hbands("steel.2", 2, 0, SIDES), lambda f, x, y, w, h: "rust.1" if H(x, y, 13) % 5 == 0 else None)


def leg(r, hip, swing, thigh, shin, w, paint, foot, foot_size, name, bend=0.0):
    """Thigh + shin from ``hip`` swung ``swing`` degrees (yz plane, + forward), a foot block under the ankle."""
    knee = r.seg(hip, swing, thigh, w, w, paint, name=name + "t", ext=0.3)
    import math
    c = abs(math.cos(math.radians(swing - bend))) or 1.0
    shin = min(shin, (knee[1] - 0.4) / c)
    ank = r.seg(knee, swing - bend, shin, w * 0.85, w * 0.85, paint, name=name + "s", ext=0.2)
    fw, fh, fl = foot_size
    r.box((ank[0] - fw / 2, max(0.0, ank[1] - fh * 0.5), ank[2] - fl * 0.65), (ank[0] + fw / 2, max(0.0, ank[1] - fh * 0.5) + fh,
          ank[2] + fl * 0.35), foot, name=name + "f")
    return ank


def check(r):
    bad = []
    for fr, els in r.b.frames.items():
        for e in els:
            if any(v < -16.001 or v > 32.001 for v in (*e["from"], *e["to"])):
                bad.append((fr, e.get("name", "?")))
    if bad:
        raise SystemExit(f"{r.mob}: outside -16..32: {bad[:8]}")


# =========================================================================================== 맷돌지기
def rift_millstone():
    r = Rig("rift_millstone", "millstone keeper: dressed millstone chest, grain hopper head, stone arms on a yoke, "
            "horse-mill sweep pole out of the back", tex=256, feet=-16.0)
    for fr, (sl, sr) in WALK.items():
        r.frame(fr)
        stone = mat(STONE, spots("ash.0", 11, SIDES, 5), lambda f, x, y, w, h: "dye_moss.2" if f in SIDES and y >= h - 2 and H(x, y, 4) % 3 == 0 else None)
        # millstone dress: furrows only on the front square, a pale worn ring, the turned square plain so the face reads round
        dress = lambda k: (lambda f, x, y, w, h: ("ash.0" if k and abs(x - y) % 6 == 0 and 2 < x < w - 3 else
                                                  ("ash.4" if f in ("north", "south") and k and (x in (2, w - 3) or y in (2, h - 3)) else None))
                           if f in ("north", "south") else None)  # noqa: E731
        lean = -22.5 if fr == "atk" else 0.0
        # ---- legs
        for s, sw in ((-1, sl), (1, sr)):
            leg(r, (8 + s * 4.5, 12.0, 10.0), sw, 6.5, 5.5, 4.5, stone, mat(STONE_D), (6.0, 2.5, 7.5), f"leg{s}")
        r.box((1.5, 10.0, 6.0), (14.5, 14.5, 14.0), mat(STONE_D, hbands("ash.0", 3, 0, SIDES)), name="pelvis")
        with r.lean((8, 13.0, 10.0), lean):
            # ---- the millstone: grinding face to the front, grooves dressed in two directions, iron rynd over the eye
            c = (8, 25.0, 9.5)
            r.obox(c, (18.0, 18.0, 6.0), mat(STONE, dress(1)), axis="z", ang=0, name="stone")
            r.obox(c, (18.0, 18.0, 6.0), mat(STONE, dress(0)), axis="z", ang=45, name="stoner")
            r.obox((8, 25.0, 6.4), (5.0, 5.0, 0.4), flat("ink.0"), name="eye")
            r.box((3.5, 24.3, 5.9), (12.5, 25.7, 6.3), mat(IRON), name="rynd")
            hot = fr == "cast"
            for s in (-1, 1):
                r.box((8 + s * 1.3 - 0.5, 26.0, 5.9), (8 + s * 1.3 + 0.5, 27.0, 6.1), flat("gold.5" if hot else "gold.4"), name=f"glint{s}", glow=15)
            # iron hoop round the rim
            r.obox(c, (19.0, 19.0, 1.2), mat(IRON), axis="z", ang=0, name="hoop")
            # wooden axle out the back, the horse-mill sweep pole
            r.box((7.0, 24.0, 12.0), (9.0, 26.0, 16.0), mat(WOOD), name="axle")
            r.box((7.2, 25.5, 15.0), (8.8, 27.0, 29.0), mat(WOOD, hbands("wood.0", 4, 0, SIDES)), axis="x", ang=22.5,
                  origin=(8, 26.0, 15.0), name="sweep")
            # ---- hopper head: wooden funnel, wheat bristling out of it, a straw fringe
            hop = mat(WOOD, border("wood.0", SIDES, "tb"), vbands("wood.0", 3, 1, SIDES))
            r.box((5.0, 33.5, 7.0), (11.0, 36.0, 12.0), hop, name="hopper0")
            r.box((3.5, 36.0, 5.5), (12.5, 39.5, 13.5), hop, name="hopper1")
            for i, (x, z, hgt) in enumerate(((5.0, 7.0, 3.0), (7.5, 9.0, 4.5), (10.0, 7.5, 3.5), (6.0, 11.5, 2.5), (11.0, 11.0, 3.0), (8.5, 6.5, 2.0))):
                r.box((x - 0.6, 39.5, z - 0.6), (x + 0.6, 39.5 + hgt, z + 0.6), mat(STRAW, tips("gold.4", 1, SIDES)), name=f"wheat{i}")
            r.box((3.0, 35.0, 5.0), (13.0, 36.0, 14.0), mat(STRAW, tips("dye_ochre.0", 1, SIDES)), name="fringe")
            # ---- yoke and arms
            r.box((-3.0, 31.0, 11.0), (19.0, 33.0, 13.0), mat(WOOD, border("wood.0", SIDES, "tb")), name="yoke")
            for s in (-1, 1):
                sh = (8 + s * 11.0, 30.0, 10.0)
                r.obox(sh, (6.0, 6.0, 6.0), stone, name=f"shoulder{s}")
                if fr == "atk":
                    ua, fa = 67.5, 90.0
                elif fr == "cast":
                    ua, fa = 22.5, 157.5
                else:
                    ua, fa = (sr if s < 0 else sl) * 0.5, (sr if s < 0 else sl) * 0.5 + 22.5
                el = r.seg(sh, ua, 8.0, 4.5, 4.5, stone, name=f"upper{s}", ext=0.3)
                hd = r.seg(el, fa, 7.0, 4.0, 4.0, stone, name=f"fore{s}", ext=0.3)
                r.obox(hd, (5.5, 5.5, 5.5), mat(STONE_D, spots("ash.0", 5, SIDES, 2)), name=f"fist{s}")
                r.box((sh[0] - 3.2, sh[1] - 1.0, sh[2] - 3.2), (sh[0] + 3.2, sh[1], sh[2] + 3.2), mat(WOOD), name=f"cuff{s}")
        if fr == "cast":
            # chaff whirling round the waist
            ch = mat(["parch.3@140", "parch.4@150", "dye_ochre.2@150", "parch.5@160"])
            for i, (x0, z0, x1, z1) in enumerate(((-6, -5, 22, -4), (-6, 23, 22, 24), (-7, -5, -6, 24), (22, -5, 23, 24))):
                r.box((x0, 16.0 + i % 2, z0), (x1, 16.5 + i % 2, z1), ch, name=f"chaff{i}")
    return r


# =========================================================================================== 사슬 감개
def rift_winch():
    r = Rig("rift_winch", "chain winch: rusted capstan drum on three girder legs, chain wound round it, crane jib with "
            "a lantern eye", tex=256, feet=-16.0)
    for fr, (sl, sr) in WALK.items():
        r.frame(fr)
        rust = mat(RUST, spots("rust.0", 6, SIDES, 2), lambda f, x, y, w, h: "steel.1" if f in SIDES and H(x, y, 6) % 11 == 0 else None)
        girder = mat(IRON, vbands("ink.1", 3, 1, SIDES), border("rust.2", SIDES, "lr"))
        chain = chain_paint()
        # ---- tripod girder legs (front pair, back one)
        for i, (x, z, sw) in enumerate(((1.0, 4.0, sl), (15.0, 4.0, sr), (8.0, 17.0, -sl * 0.5))):
            hip = (x, 16.0, z)
            out = -22.5 if i == 0 else (22.5 if i == 1 else 0.0)
            knee = r.seg(hip, out, 8.0, 3.0, 3.0, girder, plane="xy", name=f"thigh{i}", ext=0.3)
            with r.lean(knee, sw):
                ank = r.seg(knee, 0, knee[1] - 0.6, 2.6, 2.6, girder, name=f"shin{i}", ext=0.2)
                r.box((ank[0] - 2.5, 0.0, ank[2] - 3.0), (ank[0] + 2.5, 1.5, ank[2] + 2.5), mat(IRON, border("steel.2", SIDES, "t")), name=f"foot{i}")
            disc(r, knee, 1.8, 3.4, "z", mat(BRONZE), f"knee{i}")
        # ---- drum with chain wound round it, two flanges
        c = (8, 23.0, 10.0)
        disc(r, (8, 16.0, 10.0), 9.5, 2.0, "y", mat(IRON, border("steel.2", SIDES, "tb")), "flange0")
        disc(r, c, 7.5, 13.0, "y", rust, "drum")
        disc(r, (8, 23.0, 10.0), 8.0, 9.0, "y", mat(IRON, hbands("steel.2", 2, 0, SIDES), hbands("ink.0", 2, 1, SIDES)), "wound")
        disc(r, (8, 30.0, 10.0), 9.5, 2.0, "y", mat(IRON, border("steel.2", SIDES, "tb")), "flange1")
        # ratchet crown and pawl
        disc(r, (8, 32.5, 10.0), 5.5, 3.0, "y", mat(BRONZE, vbands("bronze.0", 2, 0, SIDES)), "ratchet")
        r.box((12.0, 31.5, 4.0), (14.0, 34.0, 7.0), mat(IRON), name="pawl")
        # ---- crane jib and the lantern eye
        jib = mat(IRON, vbands("rust.1", 4, 0, SIDES))
        tip = r.seg((8, 33.5, 8.0), 112.5, 13.0, 2.2, 2.2, jib, name="jib")
        r.box((tip[0] - 0.4, tip[1] - 3.5, tip[2] - 0.4), (tip[0] + 0.4, tip[1], tip[2] + 0.4), chain, name="lanternhook")
        lc = (tip[0], tip[1] - 6.0, tip[2])
        hot = fr in ("atk", "cast")
        r.box((lc[0] - 2.2, lc[1] - 2.5, lc[2] - 2.2), (lc[0] + 2.2, lc[1] + 2.5, lc[2] + 2.2),
              mat(["gold.4", "gold.5", "gold.5", "parch.5"] if hot else ["gold.3", "gold.4", "gold.4", "gold.5"], vbands("ink.1", 2, 0, SIDES)),
              name="lantern", glow=15)
        r.box((lc[0] - 2.7, lc[1] + 2.5, lc[2] - 2.7), (lc[0] + 2.7, lc[1] + 3.5, lc[2] + 2.7), mat(IRON), name="lanterncap")
        r.box((lc[0] - 2.7, lc[1] - 3.3, lc[2] - 2.7), (lc[0] + 2.7, lc[1] - 2.5, lc[2] + 2.7), mat(IRON), name="lanternbase")
        # ---- crank handles on both sides (the arms)
        for s in (-1, 1):
            hub = (8 + s * 9.5, 25.0, 10.0)
            disc(r, hub, 2.0, 2.0, "x", mat(BRONZE), f"crankhub{s}")
            ang = 157.5 if (fr == "atk" and s > 0) else (90.0 if fr == "cast" else 45.0 + (sl if s < 0 else sr))
            end = r.seg(hub, ang, 8.0, 2.0, 2.0, mat(IRON), name=f"crank{s}")
            r.box((end[0] - (0 if s > 0 else 3.5), end[1] - 1.0, end[2] - 1.0), (end[0] + (3.5 if s > 0 else 0), end[1] + 1.0, end[2] + 1.0),
                  mat(WOOD), name=f"handle{s}")
        # ---- chains
        hook = mat(STEEL, lambda f, x, y, w, h: "steel.3" if y == 0 else None)
        if fr == "cast":
            for i, (dx, dz, ln) in enumerate(((1, 0, 18.5), (-1, 0, 18.5), (0, -1, 22.0), (0, 1, 18.5))):
                x0, z0 = 8 + dx * 8.0, 10.0 + dz * 8.0
                x1, z1 = 8 + dx * (8.0 + ln - 8.0 + 4.0), 10.0 + dz * (ln - 4.0 + 4.0)
                lo = (min(x0, x1) - 0.6 if dz else min(x0, x1), 22.4, min(z0, z1) - (0 if dz else 0.6))
                hi = (max(x0, x1) + 0.6 if dz else max(x0, x1), 23.6, max(z0, z1) + (0 if dz else 0.6))
                r.box(lo, hi, chain, name=f"cchain{i}", glow=6)
                hx, hz = (x1, z1)
                r.box((hx - 1.2, 21.5, hz - 1.2), (hx + 1.2, 24.5, hz + 1.2), hook, name=f"chook{i}")
        else:
            for s in (-1, 1):
                x = 8 + s * 4.0
                if fr == "atk" and s > 0:
                    r.box((x - 0.6, 21.4, -15.0), (x + 0.6, 22.6, 2.5), chain, name=f"chain{s}")
                    r.box((x - 1.5, 20.0, -15.5), (x + 1.5, 23.0, -13.0), hook, name=f"hook{s}")
                else:
                    sw = (sl if s < 0 else sr) * 0.5
                    end = r.seg((x, 20.0, 2.0), sw, 13.0, 1.2, 1.2, chain, name=f"chain{s}")
                    r.box((end[0] - 1.5, end[1] - 2.0, end[2] - 1.5), (end[0] + 1.5, end[1] + 0.5, end[2] + 1.5), hook, name=f"hook{s}")
    return r


# =========================================================================================== 유리 재단사
def rift_mirror_tailor():
    r = Rig("rift_mirror_tailor", "glass tailor: dress form torso on long legs, pincushion head with pins and a glass "
            "monocle, shears for a hand, tape measure", tex=256, feet=-16.0)
    for fr, (sl, sr) in WALK.items():
        r.frame(fr)
        form = mat(LINEN, lambda f, x, y, w, h: "dye_linen.0" if f in ("north", "south") and x == w // 2 else None,
                   lambda f, x, y, w, h: "ink.2" if f in SIDES and H(x, y, 9) % 23 == 0 else None)
        trous = mat(["ink.1", "ink.2", "dye_indigo.0", "dye_indigo.1"], vbands("ink.0", 4, 2, SIDES))
        # ---- long legs, polished shoes
        for s, sw in ((-1, sl), (1, sr)):
            leg(r, (8 + s * 2.2, 17.0, 9.0), sw, 8.5, 8.0, 2.6, trous, mat(["ink.0", "ink.1", "ink.2", "steel.2"]), (3.0, 1.5, 5.0), f"leg{s}")
        lean = -22.5 if fr == "atk" else 0.0
        with r.lean((8, 17.0, 9.0), lean):
            # ---- dress form: hip flare, waist, chest, wooden neck knob
            r.box((3.5, 16.0, 5.5), (12.5, 20.0, 12.5), form, name="hips")
            r.box((5.0, 20.0, 6.5), (11.0, 24.0, 11.5), form, name="waist")
            r.box((3.0, 24.0, 5.0), (13.0, 31.0, 13.0), form, name="chest")
            r.box((2.5, 29.5, 4.5), (13.5, 31.5, 13.5), mat(LINEN, border("dye_linen.0", SIDES, "tb")), name="bust")
            r.box((7.0, 31.0, 8.0), (9.0, 33.0, 10.0), mat(WOOD), name="neckknob")
            # glass epaulettes
            for s in (-1, 1):
                r.obox((8 + s * 5.8, 31.8, 9.0), (3.0, 1.5, 5.0), mat(GLASS), axis="z", ang=22.5 * s, name=f"epaulette{s}")
            # pins stuck in the form
            for i, (x, y) in enumerate(((5.0, 27.0), (10.5, 26.0), (6.5, 22.0), (9.0, 18.0))):
                r.box((x - 0.15, y - 0.15, 3.0), (x + 0.15, y + 0.15, 5.0), flat("steel.3"), name=f"pin{i}")
                r.box((x - 0.4, y - 0.4, 2.6), (x + 0.4, y + 0.4, 3.2), flat("fire.2"), name=f"pinhead{i}")
            # ---- tape measure round the neck, hanging down both sides of the chest
            tape = mat(["gold.3", "gold.4", "gold.4", "parch.5"], lambda f, x, y, w, h: "ink.1" if y % 2 == 0 and x == 0 else None)
            r.box((5.0, 31.0, 4.7), (11.0, 31.8, 5.2), tape, name="tapeneck")
            r.box((5.0, 22.0, 4.6), (6.0, 31.0, 5.0), tape, name="tapel")
            r.box((10.0, 24.5, 4.6), (11.0, 31.0, 5.0), tape, name="taper")
            # ---- pincushion head bristling with pins, one glass monocle
            hc = (8, 37.0, 9.0)
            cush = mat(CUSHION, lambda f, x, y, w, h: "gold.3" if f in SIDES and y in (0, h - 1) else None,
                       lambda f, x, y, w, h: "rust.0" if f in SIDES and (x + y) % 3 == 0 else None)
            r.box((hc[0] - 3.5, hc[1] - 3.5, hc[2] - 3.5), (hc[0] + 3.5, hc[1] + 3.5, hc[2] + 3.5), cush, name="cushion")
            r.box((hc[0] - 4.0, hc[1] - 1.0, hc[2] - 4.0), (hc[0] + 4.0, hc[1] + 1.0, hc[2] + 4.0), mat(CUSHION), name="cushionbulge")
            pins = ((-2.0, 3.5, -1.0, 180), (1.5, 3.5, 1.0, 180), (0.0, 3.5, -2.5, 157.5), (-3.5, 1.0, 0.5, 112.5), (3.5, 2.0, -0.5, 112.5),
                    (2.0, 3.5, 2.5, 157.5), (-1.0, 3.5, 2.0, 180))
            for i, (px, py, pz, a) in enumerate(pins):
                base = (hc[0] + px, hc[1] + py, hc[2] + pz)
                if a == 112.5:
                    end = r.seg(base, 180 - 67.5 * (1 if px > 0 else -1), 3.0, 0.3, 0.3, flat("steel.3"), plane="xy", name=f"hpin{i}")
                else:
                    end = r.seg(base, a, 3.0, 0.3, 0.3, flat("steel.3"), name=f"hpin{i}")
                r.obox(end, (0.9, 0.9, 0.9), flat(("cyan.4", "fire.2", "gold.4")[i % 3]), name=f"hpinhd{i}", glow=6)
            r.obox((hc[0] + 1.6, hc[1] + 0.5, hc[2] - 4.2), (2.6, 2.6, 0.4), mat(GLASS), name="monocle", glow=12)
            r.obox((hc[0] + 1.6, hc[1] + 0.5, hc[2] - 4.4), (3.2, 3.2, 0.2), flat("gold.3"), name="monoclerim")
            r.box((hc[0] + 1.4, hc[1] - 4.0, hc[2] - 4.3), (hc[0] + 1.7, hc[1] - 0.8, hc[2] - 4.1), flat("gold.3"), name="monoclecord")
            # ---- arms (thin, dark sleeves)
            sleeve = mat(["ink.1", "ink.2", "dye_indigo.0", "dye_indigo.1"])
            for s in (-1, 1):
                sh = (8 + s * 6.3, 29.5, 9.0)
                if fr == "cast":
                    el = r.seg(sh, 135.0, 6.0, 2.2, 2.2, sleeve, name=f"upper{s}", ext=0.2)
                    hd = r.seg(el, 157.5, 5.0, 2.0, 2.0, sleeve, name=f"fore{s}", ext=0.2)
                elif fr == "atk" and s > 0:
                    el = r.seg(sh, 90.0, 6.0, 2.2, 2.2, sleeve, name=f"upper{s}", ext=0.2)
                    hd = r.seg(el, 90.0, 5.0, 2.0, 2.0, sleeve, name=f"fore{s}", ext=0.2)
                else:
                    sw = (sr if s < 0 else sl) * 0.5
                    el = r.seg(sh, sw, 6.0, 2.2, 2.2, sleeve, name=f"upper{s}", ext=0.2)
                    hd = r.seg(el, sw + (45.0 if s > 0 else 22.5), 5.0, 2.0, 2.0, sleeve, name=f"fore{s}", ext=0.2)
                r.obox(hd, (1.8, 1.8, 1.8), mat(["hair_grey.1", "hair_grey.2", "dye_linen.1", "dye_linen.2"]), name=f"hand{s}")
                if s > 0 and fr != "cast":
                    # shears: two long blades out of the hand, open in the idle pose, shut on the snip
                    blade = mat(STEEL, lambda f, x, y, w, h: "steel.3" if x == 0 else None)
                    ang = 90.0 if fr == "atk" else 67.5
                    open_ = 0.0 if fr == "atk" else 22.5
                    r.obox(hd, (2.6, 1.2, 2.6), mat(GOLD), name="shearloop")
                    bl = 8.5 if fr == "atk" else 11.0
                    r.seg(hd, ang - open_, bl, 0.8, 1.6, blade, name="bladea")
                    r.seg(hd, ang + open_, bl, 0.8, 1.6, blade, name="bladeb")
            if fr == "cast":
                # holds up a long mirror in a gilt frame over the head
                r.box((1.0, 38.5, 2.0), (15.0, 47.0, 3.0), mat(GLASS, lambda f, x, y, w, h: "parch.5@220" if f == "north" and (x - y) % 7 == 0 else None),
                      name="mirror", glow=10)
                r.box((0.5, 47.0, 1.7), (15.5, 48.0, 3.3), mat(GOLD), name="mirrortop")
                r.box((0.5, 37.8, 1.7), (15.5, 38.6, 3.3), mat(GOLD), name="mirrorbot")
                for s in (-1, 1):
                    r.box((8 + s * 7.25 - 0.5, 38.6, 1.7), (8 + s * 7.25 + 0.5, 47.0, 3.3), mat(GOLD), name=f"mirrorside{s}")
    return r


# =========================================================================================== 묘실 노병
def rift_crypt_warden():
    r = Rig("rift_crypt_warden", "crypt warden: frost-bitten old soldier, kettle helm, icicle beard, coffin lid shield, "
            "grave spade", tex=256, feet=-16.0)
    for fr, (sl, sr) in WALK.items():
        r.frame(fr)
        plate = mat(FROST, border("frost.2", SIDES, "t"), lambda f, x, y, w, h: "steel.0" if f in SIDES and H(x, y, 3) % 9 == 0 else None)
        cloth = mat(["ink.1", "ink.2", "dye_indigo.0", "dye_slate.0"], tips("ink.0", 2, SIDES), lambda f, x, y, w, h: "frost.1" if f == "up" else None)
        crouch = fr == "cast"
        hip_y = 14.5 if not crouch else 12.0
        for s, sw in ((-1, sl), (1, sr)):
            if crouch:
                leg(r, (8 + s * 2.6, hip_y, 10.0), 45.0 if s < 0 else -22.5, 6.5, 7.0, 3.4, plate, mat(IRON), (3.8, 2.0, 5.5), f"leg{s}",
                    bend=67.5 if s < 0 else -22.5)
            else:
                leg(r, (8 + s * 2.6, hip_y, 10.0), sw, 7.0, 7.0, 3.4, plate, mat(IRON), (3.8, 2.0, 5.5), f"leg{s}")
        lean = -22.5 if fr == "atk" else 0.0
        with r.lean((8, hip_y, 10.0), lean):
            y0 = hip_y
            # tattered tabard and cloak
            r.box((3.0, y0 - 3.5, 7.0), (13.0, y0 + 2.0, 13.0), cloth, name="skirt")
            r.box((2.0, y0 - 6.0, 13.0), (14.0, y0 + 13.0, 14.5), cloth, name="cloak")
            r.box((3.0, y0 + 1.0, 6.5), (13.0, y0 + 11.5, 13.0), plate, name="cuirass")
            r.box((5.5, y0 + 2.0, 6.2), (10.5, y0 + 10.0, 6.6), mat(["dye_indigo.0", "dye_indigo.1", "dye_indigo.1", "frost.1"]), name="tabard")
            r.box((2.5, y0 + 1.0, 6.3), (13.5, y0 + 2.2, 13.2), mat(LEATHER_P := ["leather.0", "leather.1", "leather.2", "gold.2"]), name="belt")
            # pauldrons with icicles
            for s in (-1, 1):
                r.box((8 + s * 6.5 - 2.5, y0 + 10.0, 6.0), (8 + s * 6.5 + 2.5, y0 + 13.0, 13.5), plate, name=f"pauldron{s}")
                for j in range(3):
                    x = 8 + s * 6.5 - 1.5 + j * 1.5
                    r.box((x - 0.3, y0 + 8.0 + (j % 2), 6.3), (x + 0.3, y0 + 10.0, 6.9), mat(ICE), name=f"icicle{s}{j}")
            # ---- kettle helm, dark face, pale eyes, icicle beard
            hy = y0 + 12.5
            r.box((4.5, hy, 6.5), (11.5, hy + 6.5, 12.5), mat(["ink.0", "ink.1", "ink.1", "ink.2"]), name="face")
            for s in (-1, 1):
                r.box((8 + s * 1.6 - 0.6, hy + 3.5, 6.3), (8 + s * 1.6 + 0.6, hy + 4.3, 6.5), flat("frost.2"), name=f"eye{s}", glow=13)
            r.box((5.0, hy - 2.5, 6.2), (11.0, hy + 2.5, 7.0), mat(ICE, tips("parch.5@230", 1, SIDES)), name="beard")
            r.box((6.5, hy - 4.5, 6.4), (9.5, hy - 2.5, 6.9), mat(ICE), name="beardtip")
            r.box((3.0, hy + 5.0, 5.0), (13.0, hy + 6.0, 14.0), mat(IRON, border("frost.1", SIDES, "tb")), name="brim")
            r.box((4.5, hy + 6.0, 6.5), (11.5, hy + 9.0, 12.5), mat(IRON, hbands("frost.1", 3, 0, SIDES)), name="crown")
            r.box((7.5, hy + 9.0, 9.0), (8.5, hy + 10.5, 10.0), mat(IRON), name="crownknob")
            # ---- left arm: coffin lid shield
            shl = (1.5, y0 + 10.5, 9.5)
            coffin = mat(WOOD, border("wood.0", SIDES, "tblr"), lambda f, x, y, w, h: "frost.1" if f in SIDES and y >= h - 2 else None,
                         decal(["......", "......", "..GG..", "GGGGGG", "..GG..", "..GG..", "..GG..", "......"], {"G": "steel.2"}, "north"))
            if crouch:
                cz, cy, cx = -4.0, 11.0, 6.0
                r.seg(shl, 67.5, 6.0, 2.6, 2.6, plate, name="upperl", ext=0.2)
            else:
                cz, cy = 5.0 if fr != "atk" else 4.0, y0 + 2.0
                cx = -1.5
                r.seg(shl, 22.5, 6.0, 2.6, 2.6, plate, name="upperl", ext=0.2)
            # coffin outline: narrow foot, wide shoulder, narrower head
            wide = 9.0 if crouch else 2.0
            if crouch:
                r.box((cx - 5.0, cy - 9.0, cz - 1.0), (cx + 5.0, cy + 4.0, cz + 1.0), coffin, name="lid")
                r.box((cx - 4.0, cy + 4.0, cz - 1.0), (cx + 4.0, cy + 8.0, cz + 1.0), mat(WOOD, border("wood.0", SIDES, "t")), name="lidhead")
                r.box((cx - 3.5, cy - 11.0, cz - 1.0), (cx + 3.5, cy - 9.0, cz + 1.0), mat(WOOD), name="lidfoot")
                r.box((cx - 5.3, cy - 1.0, cz - 1.3), (cx + 5.3, cy, cz + 1.3), mat(IRON), name="lidband")
            else:
                r.box((cx - 1.0, cy - 9.0, cz - 5.0), (cx + 1.0, cy + 4.0, cz + 5.0), coffin, name="lid")
                r.box((cx - 1.0, cy + 4.0, cz - 4.0), (cx + 1.0, cy + 8.0, cz + 4.0), mat(WOOD, border("wood.0", SIDES, "t")), name="lidhead")
                r.box((cx - 1.0, cy - 11.0, cz - 3.5), (cx + 1.0, cy - 9.0, cz + 3.5), mat(WOOD), name="lidfoot")
                r.box((cx - 1.3, cy - 1.0, cz - 5.3), (cx + 1.3, cy, cz + 5.3), mat(IRON), name="lidband")
            del wide
            # ---- right arm: grave spade
            shr = (14.5, y0 + 10.5, 9.5)
            if fr == "atk":
                ua, fa = 180.0, 157.5
            elif crouch:
                ua, fa = 45.0, 90.0
            else:
                ua, fa = sl * 0.5, 45.0
            el = r.seg(shr, ua, 5.5, 2.6, 2.6, plate, name="upperr", ext=0.2)
            hd = r.seg(el, fa, 5.0, 2.4, 2.4, plate, name="forer", ext=0.2)
            r.obox(hd, (2.6, 2.6, 2.6), mat(IRON), name="gauntlet")
            haft_ang = fa + 90.0 if fr != "atk" else 180.0
            if fr == "atk":
                top = r.seg(hd, 180.0, 9.0, 1.0, 1.0, mat(WOOD), name="haft")
                bl0 = top
                blade_ang = 180.0
            else:
                r.seg(hd, haft_ang + 180.0, 3.0, 1.0, 1.0, mat(WOOD), name="haftend")
                bl0 = r.seg(hd, haft_ang if fr != "cast" else 180.0, 11.0 if fr != "cast" else 6.0, 1.0, 1.0, mat(WOOD), name="haft")
                blade_ang = haft_ang if fr != "cast" else 180.0
            r.seg(bl0, blade_ang, 5.5, 4.0, 0.8, mat(IRON, lambda f, x, y, w, h: "steel.3" if y == h - 1 else None,
                                                       lambda f, x, y, w, h: "frost.1" if H(x, y, 5) % 6 == 0 else None), name="spade")
    return r


# =========================================================================================== 뿌리 수문지기
def rift_sluice_root():
    r = Rig("rift_sluice_root", "sluice root: wooden sluice gate walking on the roots grown through it, gate wheel face, "
            "leeches, murk spilling out", tex=256, feet=-16.0)
    for fr, (sl, sr) in WALK.items():
        r.frame(fr)
        post = mat(WOOD_WET, vbands("wood.0", 3, 1, SIDES), lambda f, x, y, w, h: "dye_moss.2" if f in SIDES and y < 4 and H(x, y, 2) % 2 == 0 else None)
        root = mat(ROOT_P, streaks("leather.0", 2, SIDES), lambda f, x, y, w, h: "dye_moss.2" if f == "up" else None)
        plank = mat(WOOD_WET, hbands("wood.0", 3, 0, SIDES), lambda f, x, y, w, h: "dye_moss.1" if f in SIDES and H(x, y, 8) % 7 == 0 else None)
        lift = 4.0 if fr == "cast" else 0.0
        # ---- root legs: four roots splayed out of the gate bottom
        for i, (x, z, sw, out) in enumerate(((1.0, 6.0, sl, -22.5), (15.0, 6.0, sr, 22.5), (1.0, 13.0, -sl, -22.5), (15.0, 13.0, -sr, 22.5))):
            hip = (x, 11.0, z)
            if fr == "cast":
                end = r.seg(hip, out * 2, 7.0, 3.0, 3.0, root, plane="xy", name=f"root{i}", ext=0.3)
                end2 = r.seg(end, out * 0.5, max(1.0, end[1] - 0.8), 2.4, 2.4, root, plane="xy", name=f"rootb{i}", ext=0.2)
            else:
                knee = r.seg(hip, out * 2, 6.0, 3.0, 3.0, root, plane="xy", name=f"root{i}", ext=0.3)
                with r.lean(knee, sw * 0.75):
                    end2 = r.seg(knee, 0, max(1.0, knee[1] - 0.8), 2.4, 2.4, root, name=f"rootb{i}", ext=0.2)
            r.box((end2[0] - 2.5, 0.0, end2[2] - 2.5), (end2[0] + 2.5, 1.2, end2[2] + 2.5), mat(ROOT_P), name=f"rootfoot{i}")
        # ---- frame posts, sill, crossbeam
        r.box((-1.0, 9.0, 7.0), (2.5, 37.0, 12.0), post, name="postl")
        r.box((13.5, 9.0, 7.0), (17.0, 37.0, 12.0), post, name="postr")
        r.box((-1.5, 9.0, 6.5), (17.5, 12.0, 12.5), mat(WOOD_WET, border("wood.0", SIDES, "t")), name="sill")
        r.box((-2.0, 34.0, 6.5), (18.0, 37.5, 12.5), mat(WOOD_WET, border("wood.0", SIDES, "tb")), name="beam")
        # ---- the gate: planks with iron bands, leeches stuck on, lifts on the cast
        r.box((2.5, 12.0 + lift, 8.0), (13.5, 28.0 + lift, 11.0), plank, name="gate")
        for j, y in enumerate((15.0, 24.0)):
            r.box((2.3, y + lift, 7.7), (13.7, y + 1.2 + lift, 11.3), mat(RUST), name=f"band{j}")
        for j, (x, y) in enumerate(((5.0, 19.0), (10.5, 21.5), (7.5, 14.0))):
            r.box((x - 1.0, y - 2.0 + lift, 7.2), (x + 1.0, y + 1.0 + lift, 8.0), mat(["ink.0", "ink.1", "ink.1", "fire.0"], tips("fire.1", 1, SIDES)), name=f"leech{j}")
        if lift:
            r.box((2.5, 12.0, 8.5), (13.5, 16.0, 10.5), lit_flat("dye_moss.2", "dye_moss.3"), name="gap", glow=12)
        # murk spilling out under the gate
        r.box((2.5, 2.0, 6.0), (13.5, 12.0, 7.0), mat(MURK), name="spill")
        r.box((1.5, 0.0, 1.0), (14.5, 1.0, 7.0), mat(MURK), name="pool")
        # ---- the gate wheel face on the crossbeam, a green eye in the hub
        wc = (8, 31.0 + lift * 0.5, 6.0)
        disc(r, wc, 5.0, 1.2, "z", mat(WOOD, border("wood.0", SIDES, "tblr")), "wheel")
        for k, ang in enumerate((0, 45, 90, 135)):
            r.obox(wc, (0.8, 10.0, 1.6), mat(WOOD), axis="z", ang=ang, name=f"spoke{k}")
        r.obox((wc[0], wc[1], wc[2] - 0.9), (2.6, 2.6, 0.6), lit_flat("dye_moss.2", "dye_moss.3"), name="eye", glow=15)
        r.box((7.3, 31.0 + lift * 0.5, 5.0), (8.7, 34.0, 5.4), mat(RUST), name="stem")
        # roots wrapping the posts and bursting through the top of the beam
        for s in (-1, 1):
            x = 0.75 if s < 0 else 15.25
            r.box((x - 2.2, 18.0, 6.6), (x + 2.2, 20.0, 12.4), root, name=f"wrap{s}")
            r.box((x - 2.2, 27.0, 6.6), (x + 2.2, 28.5, 12.4), root, name=f"wrapb{s}")
            r.seg((x, 37.0, 9.5), 180 - 22.5 * s, 6.0, 2.2, 2.2, root, plane="xy", name=f"crown{s}")
        r.seg((8, 37.0, 10.0), 180.0, 4.5, 2.0, 2.0, root, name="crownmid")
        # ---- root lashes (arms) hanging from the beam ends
        for s in (-1, 1):
            base = (8 + s * 10.5, 35.0, 9.5)
            if fr == "atk" and s > 0:
                a1, a2, a3 = 157.5, 112.5, 67.5
            elif fr == "cast":
                a1, a2, a3 = 0.0, 0.0, 0.0
            else:
                sw = (sl if s < 0 else sr) * 0.5
                a1, a2, a3 = sw, sw + 22.5, sw + 45.0
            p1 = r.seg(base, a1, 9.0, 2.6, 2.6, root, name=f"lash{s}", ext=0.3)
            p2 = r.seg(p1, a2, 8.0, 2.2, 2.2, root, name=f"lashb{s}", ext=0.2)
            if fr == "cast":
                r.box((p2[0] - 1.5, 0.0, p2[2] - 1.5), (p2[0] + 1.5, 1.0, p2[2] + 1.5), mat(ROOT_P), name=f"plunge{s}")
            else:
                for k, da in enumerate((-22.5, 0.0, 22.5)):
                    r.seg((p2[0] + (k - 1) * 0.9, p2[1], p2[2]), a3 + da, 4.0, 0.9, 0.9, root, name=f"claw{s}{k}")
    return r


# =========================================================================================== 성당 지휘자
def rift_choir_conductor():
    r = Rig("rift_choir_conductor", "choir conductor: tall robed choirmaster, white ruff, singing mask, violet halo of "
            "nothing, baton, loose hymn sheets", tex=256, feet=-16.0)
    for fr, (sl, sr) in WALK.items():
        r.frame(fr)
        robe = mat(ROBE, vbands("ink.0", 3, 1, SIDES), border("vio.2", SIDES, "b"))
        sway = sl * 0.04
        # ---- floor robe in four tiers, feet peeking out
        for s, sw in ((-1, sl), (1, sr)):
            r.box((8 + s * 2.2 - 1.3, 0.0, 6.0 - sw * 0.08), (8 + s * 2.2 + 1.3, 1.5, 10.5 - sw * 0.08), mat(["ink.0", "ink.1", "ink.1", "gold.2"]), name=f"shoe{s}")
        tiers = [(9.0, 7.0, 7.0), (10.0, 8.0, 7.0), (11.0, 9.0, 6.0), (12.0, 10.0, 6.0)]
        y = 32.0
        for i, (w, d, h) in enumerate(tiers):
            xo = sway * i
            r.box((8 - w / 2 + xo, y - h, 9 - d / 2), (8 + w / 2 + xo, y, 9 + d / 2), robe, name=f"robe{i}")
            y -= h
        r.box((8 - 6.25 + sway * 3, 0.8, 9 - 5.25), (8 + 6.25 + sway * 3, 1.8, 9 + 5.25), mat(VIO, border("gold.3", SIDES, "t")), name="hem")
        r.box((7.0, 2.0, 3.8), (9.0, 30.0, 4.6), mat(["vio.1", "vio.2", "vio.2", "vio.3"]), name="stole")
        r.box((3.5, 21.0, 4.3), (12.5, 22.5, 13.8), mat(GOLD), name="cord")
        # ---- shoulders, ruff, mask, halo
        r.box((2.5, 29.0, 5.0), (13.5, 33.0, 13.0), robe, name="shoulders")
        ruff = mat(PAPER, vbands("dye_linen.0", 2, 0, SIDES))
        r.box((3.5, 33.0, 5.0), (12.5, 35.0, 13.0), ruff, name="ruff")
        r.box((4.5, 35.0, 6.0), (11.5, 36.0, 12.0), ruff, name="ruff2")
        hc = (8, 39.5, 9.0)
        mask = decal([".......", ".......", ".KK.KK.", ".......", ".......", "...K...", "..KKK..", "...K...", "......."],
                     {"K": "ink.0"}, "north", top=0)
        r.box((hc[0] - 3.0, hc[1] - 3.5, hc[2] - 3.0), (hc[0] + 3.0, hc[1] + 3.5, hc[2] + 3.0), mat(PAPER, mask), name="mask")
        r.box((hc[0] - 3.4, hc[1] + 1.5, hc[2] - 2.5), (hc[0] + 3.4, hc[1] + 4.5, hc[2] + 3.4), mat(ROBE), name="cap")
        r.box((hc[0] - 2.0, hc[1] + 4.5, hc[2] - 1.5), (hc[0] + 2.0, hc[1] + 5.5, hc[2] + 2.5), mat(ROBE), name="captop")
        glow_h = "vio.4" if fr == "cast" else "vio.3"
        halo = mat([glow_h, glow_h, "vio.4", "parch.5"])
        hz = hc[2] + 4.2
        r.box((hc[0] - 6.0, hc[1] + 5.0, hz), (hc[0] + 6.0, hc[1] + 6.0, hz + 0.6), halo, name="halot", glow=14)
        r.box((hc[0] - 6.0, hc[1] - 4.0, hz), (hc[0] + 6.0, hc[1] - 3.0, hz + 0.6), halo, name="halob", glow=14)
        r.box((hc[0] - 6.0, hc[1] - 3.0, hz), (hc[0] - 5.0, hc[1] + 5.0, hz + 0.6), halo, name="halol", glow=14)
        r.box((hc[0] + 5.0, hc[1] - 3.0, hz), (hc[0] + 6.0, hc[1] + 5.0, hz + 0.6), halo, name="halor", glow=14)
        r.box((hc[0] - 5.0, hc[1] - 3.0, hz + 0.3), (hc[0] + 5.0, hc[1] + 5.0, hz + 0.5), flat("ink.0"), name="halovoid")
        # ---- arms in wide sleeves: baton right, open palm left
        sleeve = mat(ROBE, border("vio.2", SIDES, "b"))
        hand = mat(PAPER)
        for s in (-1, 1):
            sh = (8 + s * 6.5, 31.0, 9.0)
            if fr == "cast":
                el = r.seg(sh, 135.0 * s, 6.5, 3.2, 3.2, sleeve, plane="xy", name=f"upper{s}", ext=0.2)
                hd = r.seg(el, 157.5 * s, 5.5, 2.8, 2.8, sleeve, plane="xy", name=f"fore{s}", ext=0.2)
            elif fr == "atk" and s > 0:
                el = r.seg(sh, 180.0, 6.5, 3.2, 3.2, sleeve, name=f"upper{s}", ext=0.2)
                hd = r.seg(el, 157.5, 5.5, 2.8, 2.8, sleeve, name=f"fore{s}", ext=0.2)
            else:
                el = r.seg(sh, 22.5, 6.5, 3.2, 3.2, sleeve, name=f"upper{s}", ext=0.2)
                hd = r.seg(el, 67.5 + (sl if s > 0 else 0) * 0.5, 5.5, 2.8, 2.8, sleeve, name=f"fore{s}", ext=0.2)
            r.obox(hd, (2.0, 2.0, 2.0), hand, name=f"hand{s}")
            if s > 0:
                ang = 135.0 if fr == "atk" else (180.0 if fr == "cast" else 112.5)
                tip = r.seg(hd, ang, 8.0 if fr not in ("atk", "cast") else 4.5, 0.5, 0.5, flat("parch.5"), name="baton")
                r.obox(tip, (0.8, 0.8, 0.8), flat("vio.4"), name="batontip", glow=15)
        # ---- loose hymn sheets: three near the shoulders, ringed wide on the cast
        sheet = mat(PAPER, lambda f, x, y, w, h: "ink.2" if f in ("north", "south", "up", "down") and y % 2 == 1 and 0 < x < w - 1 else None)
        pts = ((-3.0, 36.0, 6.0, 22.5), (19.0, 34.0, 8.0, -22.5), (-1.5, 27.0, 13.0, 45.0)) if fr != "cast" else \
            ((-9.0, 30.0, 9.0, 22.5), (25.0, 30.0, 9.0, -22.5), (8.0, 30.0, -8.0, 0.0), (-5.0, 24.0, -3.0, 45.0), (21.0, 24.0, -3.0, -45.0))
        for i, (x, y2, z, a) in enumerate(pts):
            r.obox((x, y2, z), (3.5, 4.5, 0.3), sheet, axis="y", ang=a, name=f"sheet{i}", glow=4)
    return r


# =========================================================================================== 추 없는 종
def rift_tongueless_bell():
    r = Rig("rift_tongueless_bell", "tongueless bell: great cracked bell on four iron bracket legs off its yoke, no "
            "clapper, a frayed rope stub in the dark mouth", tex=256, feet=-16.0)
    for fr, (sl, sr) in WALK.items():
        r.frame(fr)
        lift = 3.0 if fr == "cast" else 0.0
        tilt = -22.5 if fr == "atk" else 0.0
        bracket = mat(IRON, border("steel.2", SIDES, "t"), lambda f, x, y, w, h: "rust.1" if H(x, y, 9) % 6 == 0 else None)
        top_y = 40.0 + lift
        # ---- four bracket legs from the yoke ends: out, then down to the ground
        for i, (s, z, sw) in enumerate(((-1, 3.0, sl), (1, 3.0, sr), (-1, 15.0, -sl), (1, 15.0, -sr))):
            hip = (8 + s * 11.0, top_y - 2.0, z)
            knee = r.seg(hip, -45.0 * s if fr != "cast" else -22.5 * s, 9.0 if fr != "cast" else 7.0, 2.8, 2.8, bracket, plane="xy", name=f"brk{i}", ext=0.3)
            with r.lean(knee, sw * 0.75):
                ank = r.seg(knee, 0.0, max(1.0, knee[1] - 0.8), 2.4, 2.4, bracket, name=f"leg{i}", ext=0.2)
                r.box((ank[0] - 2.2, 0.0, ank[2] - 2.6), (ank[0] + 2.2, 1.5, ank[2] + 2.2), mat(IRON, border("steel.2", SIDES, "t")), name=f"foot{i}")
            disc(r, knee, 1.8, 3.0, "z", mat(BRONZE), f"knee{i}")
        with r.lean((8, top_y, 9.0), tilt):
            # ---- yoke: headstock beam with iron straps
            r.box((-4.0, top_y - 3.5, 6.5), (20.0, top_y, 11.5), mat(["wood.0", "wood.1", "wood.1", "wood.2"], border("wood.0", SIDES, "tb")), name="yoke")
            for s in (-1, 1):
                r.box((8 + s * 4.0 - 0.8, top_y - 6.0, 6.2), (8 + s * 4.0 + 0.8, top_y + 0.3, 11.8), mat(IRON), name=f"strap{s}")
            # ---- the bell: cracked, an inscription band, two pale sound holes, dark mouth, rope stub
            crackp = "vio.4" if fr == "cast" else "vio.3"
            bp = bell_paint(BRONZE, True, "gold.3", crack=crackp)
            lip_c = bell(r, (8, top_y - 3.5, 9.0), 30.0, 20.0, bp, mat(BRONZE, border("gold.3", SIDES, "t")), name="bell",
                         hollow=flat("ink.0"))
            for s in (-1, 1):
                r.box((8 + s * 3.5 - 1.0, top_y - 14.0, -1.6), (8 + s * 3.5 + 1.0, top_y - 11.0, -1.0), flat("parch.4"), name=f"hole{s}", glow=12)
            r.box((1.5, top_y - 20.5, -1.9), (14.5, top_y - 19.0, -1.2), mat(GOLD, lambda f, x, y, w, h: "gold.1" if x % 3 == 0 else None), name="script")
            r.box((7.6, top_y - 24.0, -2.0), (8.4, top_y - 7.0, -1.4), flat(crackp), name="crack", glow=12)
            r.box((7.2, lip_c[1] - 4.0, 8.4), (8.8, lip_c[1] + 0.5, 9.6), mat(["leather.0", "leather.1", "dye_ochre.1", "dye_ochre.2"],
                  tips("dye_ochre.3", 1, SIDES)), name="rope")
        if fr == "cast":
            ring = mat(["ink.1@120", "ink.2@130", "vio.1@130", "vio.2@140"])
            r.box((-6.0, 2.0, -5.0), (22.0, 2.5, 23.0), ring, name="hush", glow=6)
    return r


# =========================================================================================== 장막 자락
def rift_veil_fold():
    r = Rig("rift_veil_fold", "veil fold: theatre curtain hanging from a rod in the air, a face and two hands pressing "
            "through the cloth from behind", tex=256, feet=-16.0)
    for fr, (sl, sr) in WALK.items():
        r.frame(fr)
        cloth = mat(WINE, vbands("vio.0", 2, 0, SIDES), lambda f, x, y, w, h: "fire.0" if f in SIDES and H(x, y, 4) % 13 == 0 else None)
        cloth2 = mat(["vio.0", "vio.1", "vio.1", "vio.2"], vbands("ink.1", 2, 1, SIDES))
        hem = mat(GOLD, tips("gold.1", 1, SIDES))
        top = 44.0
        # ---- curtain rod with finials and rings
        r.box((-6.0, top, 8.4), (22.0, top + 1.2, 9.6), mat(IRON), name="rod")
        for s in (-1, 1):
            r.obox((8 + s * 14.5, top + 0.6, 9.0), (2.0, 2.0, 2.0), mat(GOLD), name=f"finial{s}")
        part = 4.0 if fr == "cast" else 0.0
        # ---- pleated panels: alternating depth, swaying from the hip of the cloth on the walk
        xs = [-4.0, 0.0, 4.0, 8.0, 12.0, 16.0]
        sway = {"main": 0.0, "a": 22.5, "b": -22.5, "atk": -22.5, "cast": 0.0}[fr]
        for i, x0 in enumerate(xs[:-1]):
            x1 = xs[i + 1]
            dx = -part if i < 2 or (i == 2 and part) else (part if i > 2 else 0)
            if fr == "cast" and i == 2:
                continue
            ln = 36.0 - abs(i - 2) * 2.0
            z = 8.0 if i % 2 else 9.5
            p = cloth if i % 2 == 0 else cloth2
            r.box((x0 + 0.5 + dx, top - 0.5, z - 0.5), (x1 + 0.5 + dx, top + 0.4, z + 1.5), mat(GOLD), name=f"ring{i}")
            with r.lean((8, top - 14.0, 9.0), sway, "z"):
                r.box((x0 + dx, top - 14.0, z - 1.0), (x1 + dx, top, z + 1.0), p, name=f"pleat{i}")
                low = r.pt((0, top - ln, 0))[1]
                if True:
                    r.box((x0 + dx, top - ln + 1.0, z - 1.0), (x1 + dx, top - 14.0, z + 1.0), p, name=f"pleatlow{i}")
                    r.box((x0 + dx - 0.2, top - ln, z - 1.2), (x1 + dx + 0.2, top - ln + 1.2, z + 1.2), hem, name=f"fringe{i}")
                    # torn tips under the hem
                    r.box((x0 + dx + 1.0, top - ln - 2.5 - (i % 2), z - 0.5), (x0 + dx + 2.5, top - ln, z + 0.5), p, name=f"tatter{i}")
                del low
        if fr == "cast":
            # the gap: dark behind, a few points of light
            r.box((0.5, top - 32.0, 10.0), (15.5, top - 1.0, 11.0), flat("ink.0"), name="behind")
            for k, (x, y) in enumerate(((3.0, 30.0), (12.0, 22.0), (6.0, 17.0), (10.0, 36.0), (4.5, 24.0))):
                r.box((x - 0.4, y - 0.4, 9.6), (x + 0.4, y + 0.4, 10.0), flat("vio.4" if k % 2 else "parch.5"), name=f"star{k}", glow=15)
            for k, (x, y) in enumerate(((5.5, 31.0), (10.5, 31.0))):
                r.box((x - 0.8, y - 0.5, 9.4), (x + 0.8, y + 0.5, 9.8), flat("vio.4"), name=f"stare{k}", glow=15)
        else:
            # ---- the face pressing through: brow, cheekbones, eye dents with a violet seam, open mouth
            fz = 6.6
            face = mat(WINE, lambda f, x, y, w, h: "vio.2" if f == "north" and y == 0 else None)
            r.box((4.5, 27.0, fz), (11.5, 35.0, 8.0), face, name="face")
            r.box((5.0, 33.0, fz - 0.6), (11.0, 34.5, fz), mat(WINE), name="brow")
            r.box((7.4, 29.0, fz - 1.0), (8.6, 33.0, fz), mat(WINE), name="nose")
            for s in (-1, 1):
                r.box((8 + s * 2.0 - 1.0, 31.0, fz - 0.15), (8 + s * 2.0 + 1.0, 32.2, fz + 0.05), flat("ink.0"), name=f"eye{s}")
                r.box((8 + s * 2.0 - 0.6, 31.3, fz - 0.25), (8 + s * 2.0 + 0.6, 31.8, fz - 0.1), flat("vio.4"), name=f"seam{s}", glow=13)
            r.box((6.5, 27.5, fz - 0.15), (9.5, 29.0, fz + 0.05), flat("ink.0"), name="mouth")
            # ---- two hands pressing out at chest height (one thrust forward on the sweep)
            for s in (-1, 1):
                hx = 8 + s * 5.5
                if fr == "atk" and s > 0:
                    r.box((hx - 2.0, 19.0, -2.0), (hx + 2.0, 23.5, 7.0), mat(WINE), name=f"push{s}")
                    for k in range(4):
                        r.box((hx - 1.8 + k * 1.0, 23.5, -2.0), (hx - 1.1 + k * 1.0, 26.0, -0.5), mat(WINE), name=f"finger{s}{k}")
                else:
                    r.box((hx - 2.0, 19.0, fz - 0.5), (hx + 2.0, 23.5, 8.0), mat(WINE), name=f"push{s}")
                    for k in range(4):
                        r.box((hx - 1.8 + k * 1.0, 23.5, fz - 0.2), (hx - 1.1 + k * 1.0, 26.0, 8.0), mat(WINE), name=f"finger{s}{k}")
    return r


# =========================================================================================== registry
ORDER = (rift_millstone, rift_winch, rift_mirror_tailor, rift_crypt_warden, rift_sluice_root, rift_choir_conductor,
         rift_tongueless_bell, rift_veil_fold)
OPTS = {
    "rift_millstone": {"shadow": 1.0, "plate_lift": 0.4},
    "rift_winch": {"shadow": 1.0, "plate_lift": 0.4},
    "rift_mirror_tailor": {"shadow": 0.7, "plate_lift": 0.3},
    "rift_crypt_warden": {"shadow": 0.8, "plate_lift": 0.3},
    "rift_sluice_root": {"shadow": 1.0, "plate_lift": 0.4},
    "rift_choir_conductor": {"shadow": 0.8, "plate_lift": 0.3},
    "rift_tongueless_bell": {"shadow": 1.1, "plate_lift": 0.4},
    "rift_veil_fold": {"shadow": 0.6, "plate_lift": 0.3, "bob": 0.12},
}


def builds():
    out = []
    for fn in ORDER:
        r = fn()
        check(r)
        out.append((r, dict(OPTS[r.mob], walk=["a", "main", "b", "main"], attack="atk")))
    return out


def composite(ids, out, title, cell=380):
    import preview_mobs as pm
    mobs = [m for m in pm.load_mobs() if m[0] in ids]
    mobs.sort(key=lambda m: ids.index(m[0]))
    return pm.sheet(mobs, out, title, (cell, cell))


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
        kb.apply_content(bl)
    if not a.no_preview:
        pick = [r for r in rigs if not a.only or r.mob in a.only]
        print(kb.sheet(pick, PREV / "riftboss_frames.png", scale=4, size=(240, 240)))
        print(composite([r.mob for r in pick], PREV / "riftboss_sheet.png", "rift guardians - composite as assembled in game, grey = 2-block player"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
