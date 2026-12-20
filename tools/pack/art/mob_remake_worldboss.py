#!/usr/bin/env python3
"""Post-ending world bosses (docs/modules/mob_remake.md §8, content/mobs/08_world_bosses.yml).

Four things that woke when the great bell rang once (content/endings/velkar.yml), one per region, each a standalone
rig model with its head baked in (mob_remake.md §4: no neck part, no vanilla silhouette):

``sawmill_ox``   제재소 황소 (rustwood)  a walking log-hauling steam engine: octagonal boiler, two chimney stacks curved
                 out like horns, amber lamp eyes over a cowcatcher jaw, four outrigger piston legs, a saw boom folded
                 over the head like a crest. atk = the boom swung flat to one side (saw spinning level), cast = a
                 cross bar with a blade at each end (the two-blade sweep).
``dune_whale``   모래고래 큰등 (dunes)    a sand whale ploughing through a dune: wide low head with glass baleen, a row of
                 tall prism spines along the back, broad flippers, the fluke arched up out of the sand wake.
``ferry_crane``  나루 두루미 (mire)      an ash crane three times a man: stilt legs with backward knees, long spear beak,
                 red crown, black-tipped wings, the stolen ferry lantern hanging from its neck on a rope.
``pit_catcher``  받는 놈 (deep)          a hunched heap of two hundred years of dropped stones bound with knotted rope and
                 brass name tags, a well-rim head with miners' lamp eyes, enormous cupped stone palms.

Frames: main, a / b (walk, played a-main-b-main), atk, cast (channel pose, phase ``frames: cast``) and the last
phase look p3 / p3_a / p3_b / p3_atk (``boss.phases[].frames``, mob.md §3.3). Boxes that look different in p3 are
named differently so they get their own texels (one atlas per body, mob_remake.md §4.2).

Run: python3 tools/pack/art/mob_remake_worldboss.py [--no-preview] [--content] [id ...]
"""
from __future__ import annotations

import argparse
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent))

import mob_remake_kit_bv as kb  # noqa: E402
from mob_remake_kit_bv import (Rig, border, decal, flat, hbands, lit_flat, mat, spots, streaks, tips, vbands,  # noqa: E402,F401
                               H, SIDES, FACES, bell, bell_paint, shard, GOLD, IRON, STEEL, BRONZE, VERD, VIO, INK)

ROOT = HERE.parents[2]
RP = ROOT / "resourcepack"
ITEMS = RP / "items" / "mob_remake_worldboss.yml"
PREV = RP / "build" / "previews" / "bosses"
HEADER = ("Post-ending world bosses (tools/pack/art/mob_remake_worldboss.py, docs/modules/mob_remake.md §8): one standalone\n"
          "rig per boss, head and props baked into every frame; cast = channel pose, p3* = last-phase look.")

RUST = ["rust.0", "rust.1", "rust.2", "rust.3"]
WOOD = ["wood.0", "wood.1", "wood.2", "wood.3"]
SAND = ["dye_ochre.1", "dye_ochre.2", "parch.3", "parch.4"]
HIDE = ["dye_slate.0", "dye_slate.1", "leather.1", "leather.2"]
BELLY = ["parch.2", "parch.3", "parch.4", "parch.5"]
GLASS = ["cyan.2@170", "cyan.3@175", "cyan.4@185", "parch.5@200"]
GLASS_HOT = ["cyan.3", "cyan.4", "cyan.5", "parch.5"]
ASHF = ["ash.1", "ash.2", "ash.3", "ash.4"]           # ash-grey plumage
BLACKF = ["ink.1", "ink.2", "ink.3", "ink.4"]
ROPE = ["leather.0", "leather.1", "dye_ochre.1", "dye_ochre.2"]
STONE = ["ash.0", "ash.1", "ash.2", "ash.3"]
STONE2 = ["dye_slate.0", "dye_slate.1", "dye_slate.2", "dye_slate.3"]
HOTSEAM = "fire.2"


def disc(r, c, rad, thick, axis, paint, name, glow=0, paint2=None):
    """Octagonal disc / prism: a square and the same square turned 45 degrees about ``axis`` (the disc normal)."""
    s = rad * 2 * 0.83
    size = {"x": (thick, s, s), "y": (s, thick, s), "z": (s, s, thick)}[axis]
    r.obox(c, size, paint, axis=axis, ang=0, name=name, glow=glow)
    r.obox(c, size, paint2 or paint, axis=axis, ang=45, name=name + "r", glow=glow)


def saw_paint(hot=False):
    tooth = "fire.2" if hot else "steel.3"
    return mat(STEEL, lambda f, x, y, w, h: tooth if (x in (0, w - 1) or y in (0, h - 1)) and (x + y) % 2 == 0 else None,
               lambda f, x, y, w, h: "rust.1" if H(x, y, 41) % 9 == 0 else None)


def check(r):
    """Elements must stay inside the model space (-16..32 on every axis)."""
    bad = []
    for fr, els in r.b.frames.items():
        for e in els:
            for v in (*e["from"], *e["to"]):
                if v < -16.001 or v > 32.001:
                    bad.append((fr, e.get("name", "?"), e["from"], e["to"]))
                    break
    if bad:
        for b in bad[:12]:
            print("  OUT OF RANGE", r.mob, b)
        raise SystemExit(f"{r.mob}: {len(bad)} element(s) outside -16..32")


# =========================================================================================== 제재소 황소
def sawmill_ox():
    r = Rig("sawmill_ox", "sawmill ox: walking log-hauling steam engine, chimney horns, lamp eyes, cowcatcher jaw, "
            "piston legs, saw boom crest", tex=512, feet=-16.0)
    frames = {  # name: (legs swing fl, fr, bl, br), boom pose, hot
        "main": ((0, 0, 0, 0), "crest", False),
        "a": ((22.5, -22.5, -22.5, 22.5), "crest", False),
        "b": ((-22.5, 22.5, 22.5, -22.5), "crest", False),
        "atk": ((22.5, -22.5, 0, 0), "side", False),
        "cast": ((0, 0, 0, 0), "cross", False),
        "p3": ((0, 0, 0, 0), "crest", True),
        "p3_a": ((22.5, -22.5, -22.5, 22.5), "crest", True),
        "p3_b": ((-22.5, 22.5, 22.5, -22.5), "crest", True),
        "p3_atk": ((22.5, -22.5, 0, 0), "side", True),
    }
    for fr, (legs, boom, hot) in frames.items():
        r.frame(fr)
        h = "H" if hot else ""
        seam = (lambda f, x, y, w, hh: HOTSEAM if f in SIDES and (x % 6 == 3) and H(x, y, 3) % 3 else None) if hot else \
            (lambda f, x, y, w, hh: None)
        boiler = mat(RUST, seam, lambda f, x, y, w, hh: "rust.0" if f in SIDES and y % 5 == 4 else None,
                     lambda f, x, y, w, hh: "steel.1" if f in SIDES and y % 5 == 0 and x % 3 == 1 else None,
                     lambda f, x, y, w, hh: "dye_moss.2" if f in SIDES and H(x, y, 17) % 29 == 0 else None)
        iron = mat(IRON, lambda f, x, y, w, hh: "steel.2" if f in SIDES and x % 4 == 1 and y % 4 == 1 else None)
        copper = mat(BRONZE, vbands("bronze.0", 4, 1, SIDES), lambda f, x, y, w, hh: "cyan.1" if f in SIDES and H(x, y, 5) % 7 == 0 else None)
        # ---- boiler: octagonal prism along z, three copper bands, smokebox front
        disc(r, (8, 22, 9), 8.0, 22, "z", boiler, "boiler" + h)
        for i, z in enumerate((0.5, 9.0, 17.5)):
            disc(r, (8, 22, z), 8.6, 1.5, "z", copper, f"band{i}")
        face = decal(["...............", "...............", "...............", "...............",
                      "..KKK.....KKK..", ".K...K...K...K.", "..KKK.....KKK..", "...............",
                      "...............", "....GGGGGGG....", "....G.G.G.G....", "....GGGGGGG....", "...............",
                      "..............."], {"K": "ink.1", "G": "ink.0"}, "north", top=0)
        disc(r, (8, 22, -2.5), 7.5, 3.0, "z", mat(IRON, face), "smokebox")
        # amber lamp eyes, firebox grate mouth (glow), brow plate
        for s in (-1, 1):
            x = 8 + s * 3.75
            r.box((x - 1.6, 23.4, -4.6), (x + 1.6, 26.6, -3.8), lit_flat("gold.4", "gold.5"), name=f"lamp{s}", glow=15)
            r.box((x - 2.2, 22.8, -4.3), (x + 2.2, 27.2, -3.9), mat(BRONZE), name=f"lampring{s}")
        r.box((4.5, 17.0, -4.4), (11.5, 19.5, -3.9), mat(["fire.0", "fire.1", "fire.2", "gold.5"] if hot else ["fire.0", "fire.1", "fire.1", "fire.2"],
              vbands("ink.0", 2, 0, FACES)), name="grate" + h, glow=15 if hot else 11)
        r.box((2.5, 27.5, -4.8), (13.5, 29.0, -2.5), mat(IRON, border("steel.2", SIDES, "t")), name="brow")
        # ---- cowcatcher jaw: raked iron bars under the smokebox
        with r.lean((8, 14.0, -3.0), -22.5):
            r.box((1.0, 7.0, -7.0), (15.0, 15.0, -4.5), mat(IRON, vbands("ink.0", 2, 0, SIDES)), name="plow")
            r.box((3.0, 5.5, -8.5), (13.0, 8.0, -5.5), mat(IRON, border("steel.2", SIDES, "t")), name="plowlip")
        r.box((2.0, 13.0, -4.0), (14.0, 15.0, 0.0), iron, name="buffer")
        # hanging drag chains
        for s in (-1, 1):
            r.box((8 + s * 5.5 - 0.5, 8.0, -6.0), (8 + s * 5.5 + 0.5, 13.0, -5.0), mat(IRON, hbands("ink.0", 2, 0, SIDES)), name=f"chain{s}")
        # ---- chimney horns: lower stack tilted out, upper stack curving further, glowing in p3
        for s in (-1, 1):
            base = (8 + s * 4.5, 28.5, 2.0)
            mid = r.seg(base, 180 - 22.5 * s, 7.0, 3.5, 3.5, mat(IRON, hbands("steel.2", 3, 0, SIDES)), plane="xy", name=f"stack{s}")
            top = r.seg(mid, 180 - 67.5 * s, 6.0, 3.0, 3.0, mat(IRON, hbands("steel.2", 3, 1, SIDES)), plane="xy", name=f"stackb{s}")
            r.obox(top, (4.0, 1.5, 4.0), mat(BRONZE), axis="z", ang=-67.5 * s, name=f"stackcap{s}")
            if hot:
                r.obox(top, (2.6, 1.7, 2.6), flat("fire.2"), axis="z", ang=-67.5 * s, name=f"stackfire{s}", glow=15)
        # ---- rear: coal hopper with coals, firebox glow, log cradle
        r.box((2.0, 26.0, 18.0), (14.0, 32.0, 24.0), mat(IRON, border("steel.2", SIDES, "t")), name="hopper")
        r.box((3.0, 32.0, 19.0), (13.0, 33.0, 23.0), mat(["ink.0", "ink.1", "fire.1" if hot else "ink.2", "fire.2" if hot else "ink.3"]),
              name="coal" + h, glow=10 if hot else 0)
        r.box((4.0, 14.0, 20.0), (12.0, 19.0, 21.0), lit_flat("fire.1", "fire.2"), name="firebox" + h, glow=15 if hot else 9)
        for i, (y, z) in enumerate(((31.5, 12.0), (31.5, 15.0), (34.0, 13.5))):
            disc(r, (8, y, z), 1.6, 18.0, "x", mat(WOOD, lambda f, x, yy, w, hh: "wood.3" if f in ("east", "west") and (x + yy) % 3 == 0 else None),
                 f"log{i}")
        r.box((-1.5, 30.0, 11.0), (17.5, 30.8, 12.0), mat(IRON), name="logstrap")
        # side nameplates (the last shift's tags)
        for s in (-1, 1):
            x = 8 + s * 7.0
            r.box((x - 0.4 + (0.2 if s > 0 else -0.2), 19.0, 5.0), (x + 0.4 + (0.2 if s > 0 else -0.2), 22.0, 12.0),
                  mat(GOLD, hbands("gold.1", 2, 0, SIDES)), name=f"plate{s}")
        # pressure gauge on the right shoulder (needle in the red in p3)
        disc(r, (14.0, 28.5, 3.0), 1.6, 1.0, "x", mat(["parch.3", "parch.4", "parch.5", "parch.5"],
             lambda f, x, y, w, hh: ("fire.2" if hot else "ink.0") if x == w // 2 else None), "gauge" + h)
        # ---- legs: outrigger arms, knee drums, swinging pistons, pad feet
        for i, ((s, z), sw) in enumerate(zip(((-1, 1.0), (1, 1.0), (-1, 16.5), (1, 16.5)), legs)):
            hip = (8 + s * 7.0, 17.0, z)
            knee = (8 + s * 12.0, 18.5, z)
            r.box((min(hip[0], knee[0]) - 0.5, 16.5, z - 2.0), (max(hip[0], knee[0]) + 0.5, 20.5, z + 2.0), iron, name=f"outrig{i}")
            disc(r, knee, 2.6, 4.6, "x", mat(BRONZE), f"knee{i}")
            mid = r.seg(knee, sw, 9.0, 4.5, 4.5, mat(IRON, hbands("steel.2", 4, 0, SIDES)), name=f"sleeve{i}", ext=0.3)
            foot = r.seg(mid, sw, max(1.0, mid[1] - 1.5), 2.75, 2.75, mat(STEEL), name=f"rod{i}")
            r.box((foot[0] - 3.5, 0.0, foot[2] - 4.0), (foot[0] + 3.5, 2.0, foot[2] + 4.0), mat(IRON, border("steel.2", SIDES, "t")), name=f"pad{i}")
        # ---- saw boom
        pivot = (8, 31.0, 9.0)
        r.obox(pivot, (5.0, 3.0, 5.0), mat(BRONZE), name="turret")
        arm = mat(IRON, hbands("steel.2", 3, 0, SIDES))
        sp = saw_paint(hot)
        if boom == "crest":
            m = r.seg(pivot, 135, 7.0, 3.0, 3.0, arm, name="boom1")
            hub = r.seg(m, 90, 10.0, 2.6, 2.6, arm, name="boom2")
            disc(r, hub, 7.0, 1.0, "x", sp, "saw" + h, glow=8 if hot else 0)
            r.obox(hub, (2.0, 2.6, 2.6), mat(BRONZE), name="hub")
        elif boom == "side":
            m = r.seg(pivot, -112.5, 8.0, 3.0, 3.0, arm, plane="xy", name="boom1")
            hub = r.seg(m, -90, 9.0, 2.6, 2.6, arm, plane="xy", name="boom2")
            disc(r, hub, 7.0, 1.0, "y", sp, "saw" + h, glow=8 if hot else 0)
            r.obox(hub, (2.6, 2.0, 2.6), mat(BRONZE), name="hub")
            # motion streaks of the spinning blade
            r.box((hub[0] - 6.5, hub[1] - 0.2, hub[2] - 8.5), (hub[0] + 6.5, hub[1] + 0.2, hub[2] - 7.0),
                  mat(["steel.3@120", "steel.3@130", "parch.5@140", "parch.5@150"]), name="blur")
        else:  # cross: a bar over the turret with a level blade at each end
            r.box((-6.0, 33.0, 7.8), (22.0, 35.0, 10.2), arm, name="crossbar")
            for s in (-1, 1):
                hub = (8 + s * 15.0, 34.0, 9.0)
                disc(r, hub, 6.5, 1.0, "y", saw_paint(True), f"csaw{s}", glow=10)
                r.obox(hub, (2.4, 2.0, 2.4), mat(BRONZE), name=f"chub{s}")
    return r


# =========================================================================================== 모래고래 큰등
def dune_whale():
    r = Rig("dune_whale", "dune whale: sand whale ploughing a dune, glass baleen, prism spine ridge, flippers, arched "
            "fluke, sand wake", tex=512, feet=-16.0)
    frames = {  # name: (body pitch, flipper swing, mouth open, spines raised, hot)
        "main": (0, 0, 0, False, False), "a": (-5, 22.5, 0, False, False), "b": (5, -22.5, 0, False, False),
        "atk": (0, 45, 1, False, False), "cast": (0, 0, 0, True, False),
        "p3": (0, 0, 0, True, True), "p3_a": (-5, 22.5, 0, True, True), "p3_b": (5, -22.5, 0, True, True),
        "p3_atk": (0, 45, 1, True, True),
    }
    for fr, (pitch, flip, mouth, raised, hot) in frames.items():
        r.frame(fr)
        h = "H" if hot else ""
        hide = mat(HIDE, spots("dye_slate.0", 7, SIDES, k=3), lambda f, x, y, w, hh: "parch.4" if f in SIDES and H(x, y, 23) % 31 == 0 else None,
                   streaks("dye_ochre.1", 5, SIDES, start=1, k=2))
        belly = mat(BELLY, hbands("parch.2", 2, 0, SIDES))
        sand = mat(SAND, spots("parch.5", 5, FACES, k=7), lambda f, x, y, w, hh: "dye_ochre.0" if f in SIDES and y >= hh - 1 else None)
        glass = mat(GLASS_HOT if hot else GLASS, lambda f, x, y, w, hh: "parch.5" if f in ("north", "west", "up") and x == 0 else None,
                    lambda f, x, y, w, hh: ("fire.2" if hot else "cyan.5") if f in SIDES and hot and x == w // 2 and y < hh - 1 else None)
        # ---- sand wake mound (the whale ploughs through it: the lower body is hidden)
        sway = {"a": 1.0, "b": -1.0}.get(fr.replace("p3_", "").replace("p3", "main"), 0.0)
        r.box((-9.0 + sway, 0.0, -2.0), (25.0 + sway, 5.0, 28.0), sand, name="wake")
        r.box((-14.0 + sway, 0.0, 3.0), (30.0 + sway, 2.5, 23.0), sand, name="wake2")
        r.box((-4.0 - sway, 0.0, -9.0), (20.0 - sway, 3.5, -1.0), sand, name="bow")
        with r.lean((8, 5.0, 23.0), pitch):
            # ---- body: long hump in three overlapping blocks, belly plates on the flanks
            r.box((-3.0, 4.0, -2.0), (19.0, 22.0, 12.0), hide, name="chest")
            r.box((-2.0, 6.0, 11.0), (18.0, 25.0, 21.0), hide, name="hump")
            r.box((0.5, 5.0, 20.0), (15.5, 19.0, 28.0), hide, name="rump")
            for s in (-1, 1):
                x0 = -3.6 if s < 0 else 18.6
                r.box((min(x0, x0 + 1.0 * s), 5.0, -1.0), (max(x0, x0 + 1.0 * s), 12.0, 19.0), belly, name=f"flank{s}")
            # salt crust on the back
            r.box((0.0, 24.6, 12.0), (16.0, 25.8, 20.0), mat(["parch.3", "parch.4", "parch.5", "parch.5"], spots("dye_ochre.2", 4, FACES, k=11)), name="crust")
            # ---- head: wide flat skull, baleen, jaw
            hp = 22.5 if mouth else 0.0
            with r.lean((8, 16.0, -2.0), hp):
                r.box((-4.0, 13.0, -12.0), (20.0, 21.0, -1.0), hide, name="skull")
                r.box((-2.5, 21.0, -9.5), (18.5, 23.0, -1.0), hide, name="brow")
                # eyes on the sides, small and amber under heavy lids
                for s in (-1, 1):
                    x = -4.15 if s < 0 else 19.85
                    r.box((x, 15.5, -8.0), (x + 0.3, 17.5, -5.5), lit_flat("gold.3", "gold.5"), name=f"eye{s}", glow=12)
                    r.box((x - 0.2 if s < 0 else x, 17.5, -8.5), (x + 0.5 if s < 0 else x + 0.7, 18.5, -5.0), mat(HIDE), name=f"lid{s}")
                # glass baleen hanging from the upper jaw (front and sides)
                bal = mat(GLASS_HOT if hot else GLASS, vbands("parch.5", 2, 0, SIDES))
                r.box((-3.0, 9.5, -11.6), (19.0, 13.0, -10.4), bal, name="baleenf" + h, glow=6 if hot else 0)
                for s in (-1, 1):
                    x = -3.4 if s < 0 else 18.2
                    r.box((x, 9.5, -10.5), (x + 1.2, 13.0, -2.0), bal, name=f"baleen{s}" + h, glow=6 if hot else 0)
            # lower jaw: drops open in the attack (rearing bite)
            jp = -22.5 if mouth else 0.0
            with r.lean((8, 9.0, -2.0), jp):
                r.box((-3.5, 6.0, -11.5), (19.5, 9.5, -1.0), belly, name="jaw")
                r.box((-3.0, 9.5, -11.0), (19.0, 10.0, -1.5), flat("leather.0" if not mouth else "hp.0"), name="tongue")
            # ---- prism spine ridge along the back (raised + glowing when casting / in p3)
            spines = ((2.0, 7.0, 7.0), (6.5, 9.5, 9.0), (11.0, 12.0, 11.0), (15.5, 10.5, 9.5), (20.0, 8.0, 7.5))
            for i, (z, ht, _) in enumerate(spines):
                ht = ht * (1.25 if raised else 1.0)
                base_y = 22.0 if z < 11 else 24.5 if z < 21 else 18.5
                for k_, (dx, sc) in enumerate(((0.0, 1.0), (-3.0, 0.6), (3.0, 0.6))):
                    hh_ = ht * sc
                    with r.lean((8 + dx, base_y, z), (-22.5 if dx < 0 else 22.5 if dx > 0 else 0), "z"):
                        r.box((8 + dx - 1.3 * sc - 0.2, base_y, z - 1.5 * sc), (8 + dx + 1.3 * sc + 0.2, base_y + hh_, z + 1.5 * sc), glass,
                              name=f"spine{i}{k_}" + h, glow=(14 if hot else 9) if (raised and k_ == 0) else (6 if hot else 0))
            # ---- flippers: broad paddles planted in the sand
            for s in (-1, 1):
                root = (8 + s * 11.0, 11.5, 2.0)
                with r.lean(root, flip, "x"):
                    with r.lean(root, -45 * s, "z"):
                        r.box((root[0] - 1.5, root[1] - 11.0, root[2] - 4.5), (root[0] + 1.5, root[1], root[2] + 4.5),
                              mat(HIDE, border("dye_slate.0", SIDES, "b"), lambda f, x, y, w, hh: "parch.4" if f in ("up",) else None), name=f"flip{s}")
            # ---- tail stock and fluke arching up behind
            with r.lean((8, 12.0, 25.0), -45):
                r.box((3.0, 9.0, 23.0), (13.0, 16.0, 29.5), hide, name="stock")
            with r.lean((8, 19.0, 26.0), -45):
                r.box((-6.0, 20.0, 24.0), (22.0, 22.5, 29.5), mat(HIDE, border("dye_slate.0", SIDES, "tb")), name="fluke")
                r.box((4.0, 18.0, 24.0), (12.0, 20.5, 29.0), hide, name="flukeroot")
    return r


# =========================================================================================== 나루 두루미
def ferry_crane():
    r = Rig("ferry_crane", "ferry crane: ash crane on stilt legs, spear beak, red crown, black-tipped wings, stolen "
            "ferry lantern on a rope", tex=512, feet=-16.0)
    frames = {  # name: (leg_l (thigh, shin), leg_r, neck pose, wings, hot)
        "main": ((0, 0), (0, 0), "rest", "fold", False),
        "a": ((-22.5, 22.5), (0, 0), "rest", "fold", False),
        "b": ((0, 0), (-22.5, 22.5), "rest", "fold", False),
        "atk": ((22.5, -22.5), (0, 0), "strike", "half", False),
        "cast": ((0, 0), (0, 0), "high", "spread", False),
        "p3": ((0, 0), (0, 0), "rest", "half", True),
        "p3_a": ((-22.5, 22.5), (0, 0), "rest", "half", True),
        "p3_b": ((0, 0), (-22.5, 22.5), "rest", "half", True),
        "p3_atk": ((22.5, -22.5), (0, 0), "strike", "spread", True),
    }
    for fr, (ll, lr, neck, wings, hot) in frames.items():
        r.frame(fr)
        h = "H" if hot else ""
        ember = (lambda f, x, y, w, hh: ("fire.2" if H(x, y, 9) % 3 else "gold.5") if f in SIDES and H(x, y, 13) % 11 == 0 else None) if hot else \
            (lambda f, x, y, w, hh: None)
        plume = mat(ASHF, ember, streaks("ash.1", 3, SIDES, start=1, k=5), tips("ash.0", 2, SIDES))
        tipsp = mat(BLACKF, ember, tips("ink.0", 2, SIDES))
        legp = mat(["ink.1", "ink.2", "leather.0", "leather.1"], hbands("ink.1", 3, 0, SIDES))
        # ---- stilt legs with backward knees, long toes in the ash water
        hip_y = 22.0
        for s, (t, sh) in ((-1, ll), (1, lr)):
            hip = (8 + s * 2.5, hip_y, 10.0)
            knee = r.seg(hip, t, 8.0, 2.2, 2.2, plume if t == 0 else plume, name=f"thigh{s}")
            r.obox(knee, (2.6, 2.6, 2.6), mat(["ink.1", "ink.2", "ink.3", "ink.3"]), name=f"knee{s}")
            ank = r.seg(knee, sh, max(2.0, knee[1] - 1.0), 1.4, 1.4, legp, name=f"shank{s}")
            fx, fz = ank[0], ank[2]
            for j, (ax, az) in enumerate(((0, -4.0), (-2.5, -2.5), (2.5, -2.5), (0, 2.5))):
                r.box((fx + min(0, ax) - 0.4, 0.0, fz + min(0, az) - 0.4), (fx + max(0, ax) + 0.4, 0.8, fz + max(0, az) + 0.4), legp, name=f"toe{s}{j}")
        # ash puddle with two lily pads round the feet
        r.box((-6.0, 0.0, -2.0), (22.0, 0.4, 20.0), mat(["ink.1@170", "ash.0@170", "ash.1@170", "ash.1@170"]), name="puddle")
        for i, (x, z) in enumerate(((0.0, 1.0), (17.0, 16.0))):
            r.box((x - 2.0, 0.4, z - 2.0), (x + 2.0, 0.6, z + 2.0), mat(["dye_moss.1", "dye_moss.2", "dye_moss.3", "dye_moss.3"]), name=f"lily{i}")
        # ---- body: egg-shaped plumage, tail bustle of long black-tipped plumes
        r.box((2.0, 21.0, 2.0), (14.0, 31.0, 19.0), plume, name="body")
        r.box((3.0, 30.0, 4.0), (13.0, 33.0, 16.0), plume, name="back")
        r.box((3.5, 19.5, 5.0), (12.5, 22.0, 16.0), plume, name="belly")
        with r.lean((8, 27.0, 19.0), -45):
            r.box((3.0, 22.0, 18.0), (13.0, 30.0, 28.0), tipsp, name="bustle")
            r.box((4.5, 23.0, 25.0), (11.5, 29.0, 30.0), tipsp, name="bustle2")
        # ---- wings
        wp = mat(ASHF, ember, streaks("ash.1", 2, SIDES, start=0, k=8))
        for s in (-1, 1):
            if wings == "fold":
                r.box((8 + s * 6.0 - 1.0, 22.0, 3.0), (8 + s * 6.0 + 1.0, 31.5, 19.0), wp, name=f"wfold{s}")
                r.box((8 + s * 6.0 - 1.1, 20.0, 12.0), (8 + s * 6.0 + 1.1, 27.0, 23.0), tipsp, name=f"wtipf{s}")
            else:
                ang = 67.5 if wings == "half" else 112.5
                root = (8 + s * 6.0, 30.0, 10.0)
                with r.lean(root, -ang * s, "z"):
                    x0, x1 = (root[0], root[0] + 13.0) if s > 0 else (root[0] - 13.0, root[0])
                    r.box((x0, root[1] - 1.0, 3.0), (x1, root[1] + 1.0, 17.0), wp, name=f"wopen{s}")
                    tx0, tx1 = (x1 - 0.5, x1 + 6.0) if s > 0 else (x0 - 6.0, x0 + 0.5)
                    r.box((tx0, root[1] - 0.9, 4.0), (tx1, root[1] + 0.9, 19.0), tipsp, name=f"wtip{s}")
        # ---- neck and head
        nb = (8, 31.0, 4.0)
        fe = mat(["parch.3", "parch.4", "parch.5", "parch.5"])   # pale throat
        if neck == "rest":
            n1 = r.seg(nb, 157.5, 6.0, 3.0, 3.0, plume, name="neck1")
            n2 = r.seg(n1, 180.0, 5.0, 2.6, 2.6, fe, name="neck2")
            head, hp_ = n2, 0
        elif neck == "high":
            n1 = r.seg(nb, 180.0, 6.0, 3.0, 3.0, plume, name="neck1")
            n2 = r.seg(n1, 202.5, 5.0, 2.6, 2.6, fe, name="neck2")
            head, hp_ = n2, 22.5
        else:  # strike: neck thrown forward and down, beak lancing
            n1 = r.seg(nb, 135.0, 5.0, 3.0, 3.0, plume, name="neck1")
            n2 = r.seg(n1, 112.5, 4.5, 2.6, 2.6, fe, name="neck2")
            head, hp_ = n2, -22.5
        hx, hy, hz = head
        with r.lean(head, hp_):
            r.box((hx - 2.5, hy - 0.5, hz - 3.5), (hx + 2.5, hy + 4.0, hz + 2.5),
                  mat(BLACKF, decal(["....", ".WW.", "...."], {"W": "parch.5"}, "east", top=1),
                      decal(["....", ".WW.", "...."], {"W": "parch.5"}, "west", top=1)), name="head")
            r.box((hx - 2.0, hy + 4.0, hz - 2.5), (hx + 2.0, hy + 4.8, hz + 1.0), flat("hp.2"), name="crown", glow=6)
            for s in (-1, 1):
                r.box((hx + s * 2.55 - 0.15, hy + 1.6, hz - 2.4), (hx + s * 2.55 + 0.15, hy + 2.6, hz - 1.4), flat("gold.5"), name=f"ceye{s}", glow=12)
            tip = max(hz - 14.5, -15.5)
            r.box((hx - 1.0, hy + 0.3, tip), (hx + 1.0, hy + 2.0, hz - 3.5),
                  mat(["dye_ochre.0", "dye_ochre.1", "dye_ochre.2", "dye_ochre.3"], border("ink.1", SIDES, "b")), name="beak")
            r.box((hx - 0.7, hy - 0.2, tip + 2.0), (hx + 0.7, hy + 0.3, hz - 3.5), flat("dye_ochre.0"), name="beakl")
        # ---- the ferry lantern on a rope round the neck
        r.box((5.0, 30.0, 0.5), (11.0, 31.0, 3.0), mat(ROPE), name="noose")
        lx, ly, lz = (8.0, 25.5, -0.5)
        r.box((lx - 0.25, ly + 2.0, lz - 0.25), (lx + 0.25, 30.0, lz + 0.25), mat(ROPE), name="rope")
        r.box((lx - 1.6, ly - 1.5, lz - 1.6), (lx + 1.6, ly + 2.0, lz + 1.6), mat(IRON, border("steel.2", SIDES, "tb")), name="lantern")
        r.box((lx - 1.1, ly - 1.0, lz - 1.7), (lx + 1.1, ly + 1.5, lz + 1.7), lit_flat("gold.4", "gold.5") if not hot else lit_flat("fire.2", "gold.5"),
              name="flame" + h, glow=15)
        r.box((lx - 1.0, ly + 2.0, lz - 1.0), (lx + 1.0, ly + 2.6, lz + 1.0), mat(BRONZE), name="lantop")
        # paper slips with names tied to the rope
        for i, (dx, ln) in enumerate(((-2.2, 3.5), (2.0, 4.5))):
            r.box((8 + dx - 0.5, 30.0 - ln, 0.8), (8 + dx + 0.5, 30.0, 1.0), mat(["parch.3", "parch.4", "parch.4", "parch.5"],
                  hbands("ink.2", 2, 1, ("north", "south"))), name=f"slip{i}")
    return r


# =========================================================================================== 받는 놈
def pit_catcher():
    r = Rig("pit_catcher", "pit catcher: hunched heap of dropped stones bound with rope and brass name tags, well-rim "
            "head with miners' lamp eyes, enormous cupped stone palms", tex=512, feet=-16.0)
    frames = {  # name: (arm pose, leg swing l/r, hot)
        "main": ("knuckle", (0, 0), False), "a": ("knuckle_a", (22.5, -22.5), False), "b": ("knuckle_b", (-22.5, 22.5), False),
        "atk": ("raise", (0, 0), False), "cast": ("hold", (0, 0), False),
        "p3": ("knuckle", (0, 0), True), "p3_a": ("knuckle_a", (22.5, -22.5), True), "p3_b": ("knuckle_b", (-22.5, 22.5), True),
        "p3_atk": ("raise", (0, 0), True),
    }
    for fr, (arms, legs, hot) in frames.items():
        r.frame(fr)
        h = "H" if hot else ""
        crack = (lambda f, x, y, w, hh: "cyan.4" if f in SIDES and abs(x - (w // 2) - ((y // 2) % 3 - 1)) == 0 and H(x, 1, 7) % 2 == 0 else None) if hot else \
            (lambda f, x, y, w, hh: None)
        tally = lambda f, x, y, w, hh: "parch.4" if f in ("north", "east", "west") and y % 6 in (2, 3) and x % 2 == 0 and H(x // 6, y // 6, 5) % 3 == 0 and x % 6 < 4 else None  # noqa: E731
        heap = mat(STONE, crack, tally, lambda f, x, y, w, hh: "ash.1" if f in SIDES and (H(x // 3, y // 3, 1) % 6 == 0) else None,
                   lambda f, x, y, w, hh: "ash.3" if f in SIDES and (H(x // 3, y // 3, 2) % 7 == 0) else None)
        heap2 = mat(STONE2, crack, tally, lambda f, x, y, w, hh: "dye_slate.1" if f in SIDES and (H(x // 3, y // 3, 4) % 7 == 0) else None)
        rope = mat(ROPE, wraps("leather.0", 3, SIDES))
        tag = mat(GOLD, border("gold.1", SIDES, "tb"))
        # ---- short thick legs of piled stone
        for s, sw in ((-1, legs[0]), (1, legs[1])):
            hip = (8 + s * 5.0, 12.0, 14.0)
            with r.lean(hip, sw):
                r.box((hip[0] - 3.5, 2.5, 10.5), (hip[0] + 3.5, 13.0, 17.5), heap2, name=f"leg{s}")
                r.box((hip[0] - 4.5, 0.0, 9.0), (hip[0] + 4.5, 3.0, 18.5), heap, name=f"foot{s}")
                r.box((hip[0] - 3.8, 6.0, 10.2), (hip[0] + 3.8, 7.2, 17.8), rope, name=f"legrope{s}")
        # ---- hunched torso: pelvis heap, great back hump leaning forward
        r.box((1.0, 10.0, 9.0), (15.0, 17.0, 20.0), heap, name="pelvis")
        with r.lean((8, 16.0, 14.0), 22.5):
            r.box((-2.0, 16.0, 4.0), (18.0, 30.0, 20.0), heap2, name="torso")
            r.box((0.0, 29.0, 6.0), (16.0, 35.0, 20.0), heap, name="hump")
            r.box((-1.0, 22.0, 3.8), (17.0, 23.5, 20.2), rope, name="beltrope")
            r.box((3.0, 34.5, 8.0), (13.0, 38.0, 18.0), heap2, name="crest")
            # what it has carried: rope coils, a broken bucket, dangling brass name tags
            r.box((2.0, 35.0, 16.0), (8.0, 37.0, 21.0), rope, name="coil")
            r.box((10.0, 35.0, 15.0), (15.0, 40.0, 20.0), mat(WOOD, hbands("steel.1", 3, 0, SIDES)), name="bucket")
            for i, (x, z, ln) in enumerate(((0.5, 7.0, 5.0), (4.0, 3.6, 3.5), (12.0, 3.6, 4.5), (15.5, 9.0, 6.0), (8.0, 3.6, 2.5))):
                r.box((x - 0.15, 22.0 - ln, z - 0.15), (x + 0.15, 22.0, z + 0.15), mat(ROPE), name=f"tagcord{i}")
                r.box((x - 0.8, 22.0 - ln - 1.6, z - 0.25), (x + 0.8, 22.0 - ln, z + 0.25), tag, name=f"tag{i}", glow=4)
            # ---- head: a well rim of stones sunk between the shoulders, dark inside, lamp eyes
            hc = (8, 28.0, 2.0)
            rim = mat(STONE, crack, lambda f, x, y, w, hh: "ash.0" if f in SIDES and x % 3 == 0 else None)
            r.box((hc[0] - 6.0, hc[1] - 5.0, hc[2] - 5.0), (hc[0] + 6.0, hc[1] + 5.0, hc[2] + 4.0), rim, name="rim")
            r.box((hc[0] - 4.5, hc[1] - 3.5, hc[2] - 5.3), (hc[0] + 4.5, hc[1] + 3.5, hc[2] - 4.9), flat("ink.0"), name="hollow")
            eyes = ((-2.5, 1.0, "cyan.5"), (2.5, 1.0, "cyan.5"), (0.0, -1.5, "gold.4"), (-3.2, -2.0, "cyan.3"), (3.0, -2.2, "cyan.3"))
            for i, (ex, ey, col) in enumerate(eyes):
                big = 0.9 if i < 2 else 0.6
                r.box((hc[0] + ex - big, hc[1] + ey - big, hc[2] - 5.5), (hc[0] + ex + big, hc[1] + ey + big, hc[2] - 5.2),
                      flat("parch.5" if hot and i < 2 else col), name=f"lamp{i}" + h, glow=15 if i < 3 else 10)
            r.box((hc[0] - 6.6, hc[1] + 4.0, hc[2] - 5.6), (hc[0] + 6.6, hc[1] + 5.6, hc[2] + 4.6), mat(STONE2), name="rimcap")
            shl, shr = (-3.0, 27.0, 9.0), (19.0, 27.0, 9.0)
        # ---- arms: long stone arms ending in enormous cupped palms (shoulders follow the hunch approximately)
        for s, sh in ((-1, (-2.5, 27.5, 4.5)), (1, (18.5, 27.5, 4.5))):
            r.obox(sh, (7.0, 7.0, 7.0), heap, name=f"shoulder{s}")
            if arms.startswith("knuckle"):
                sw = {"knuckle_a": 22.5 * s, "knuckle_b": -22.5 * s}.get(arms, 0.0)
                el = r.seg(sh, 22.5 + sw, 10.0, 5.0, 5.0, heap2, name=f"upper{s}", ext=0.3)
                hd = r.seg(el, 0 + sw, 9.0, 4.6, 4.6, heap2, name=f"fore{s}", ext=0.3)
                palm_c, palm_ang, cup = (hd[0], max(3.0, hd[1] - 1.5), hd[2] - 1.0), 0.0, "down"
            elif arms == "raise":
                el = r.seg(sh, 157.5, 10.0, 5.0, 5.0, heap2, name=f"upper{s}", ext=0.3)
                hd = r.seg(el, 180.0, 4.0, 4.6, 4.6, heap2, name=f"fore{s}", ext=0.3)
                palm_c, palm_ang, cup = (hd[0] - s * 0.5, hd[1] + 2.0, hd[2]), 0.0, "up"
            else:  # hold: palms cupped together at the chest around a glowing stone
                el = r.seg(sh, 67.5, 9.0, 5.0, 5.0, heap2, name=f"upper{s}", ext=0.3)
                hd = r.seg(el, 135.0, 6.0, 4.6, 4.6, heap2, name=f"fore{s}", ext=0.3)
                palm_c, palm_ang, cup = (8 + s * 4.5, hd[1], hd[2] - 2.0), 0.0, "in"
            px, py, pz = palm_c
            if cup == "down":
                r.box((px - 5.0, py - 3.0, pz - 5.5), (px + 5.0, py + 2.0, pz + 4.5), heap, name=f"palm{s}")
                for j in range(3):
                    r.box((px - 4.5 + j * 3.3, 0.0, pz - 7.0), (px - 2.0 + j * 3.3, py - 1.0, pz - 4.5), heap2, name=f"finger{s}{j}")
            elif cup == "up":
                r.box((px - 5.5, py - 1.5, pz - 5.5), (px + 5.5, py + 1.5, pz + 5.5), heap, name=f"palm{s}")
                for j, (dx, dz) in enumerate(((-4.5, -4.5), (4.5, -4.5), (0.0, 4.6))):
                    r.box((px + dx - 1.2, py + 1.5, pz + dz - 1.2), (px + dx + 1.2, py + 4.6, pz + dz + 1.2), heap2, name=f"finger{s}{j}")
                if s > 0:
                    r.box((px - 3.5, py + 1.5, pz - 3.5), (px + 3.5, py + 4.8, pz + 3.5), mat(STONE, tally), name="caught")
            else:
                r.box((px - 3.5, py - 4.5, pz - 4.0), (px + 3.5, py + 3.5, pz + 4.0), heap, name=f"palm{s}")
                if s > 0:
                    r.box((5.0, py - 2.5, pz - 2.5), (11.0, py + 2.5, pz + 2.5), mat(["cyan.3", "cyan.4", "cyan.5", "parch.5"]), name="heldstone", glow=15)
            r.box((hd[0] - 2.9, hd[1] - 0.6 if cup != "up" else hd[1] - 1.0, hd[2] - 2.9), (hd[0] + 2.9, hd[1] + 0.8, hd[2] + 2.9), rope, name=f"wrist{s}")
    return r


def wraps(ref, every=4, faces=SIDES, slope=1, offset=0):
    return kb.k.wraps(ref, every, faces, slope, offset)


# =========================================================================================== registry
def builds():
    out = []
    for fn, opts in ((sawmill_ox, {"shadow": 1.2, "plate_lift": 0.6}),
                     (dune_whale, {"shadow": 1.4, "plate_lift": 0.4}),
                     (ferry_crane, {"shadow": 0.9, "plate_lift": 0.4}),
                     (pit_catcher, {"shadow": 1.2, "plate_lift": 0.4})):
        r = fn()
        check(r)
        out.append((r, dict(opts, walk=["a", "main", "b", "main"], attack="atk")))
    return out


def composite(ids, out, title, cell=420):
    """Composite sheet as the game assembles the mobs (tools/pack/preview_mobs.py, same placement math)."""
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
        print(kb.sheet(pick, PREV / "worldboss_frames.png", scale=4, size=(260, 260)))
        ids = [r.mob for r in pick] + (["herald_of_silence"] if not a.only else [])
        print(composite(ids, PREV / "worldboss_sheet.png", "post-ending world bosses - composite as assembled in game, grey = 2-block player"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
