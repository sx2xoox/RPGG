#!/usr/bin/env python3
"""Region 4 "침묵의 설원" (Hushed Tundra) monster remake (docs/modules/mob_remake.md §3.4, progress §6).

All 14 tundra monsters are rebuilt as one complete original rig model each (head with face, body, limbs, weapons
and props baked into every frame - no vanilla body, no neck part). Variants share their base builder with a palette
/ feature change.

Material language (mob_bodies.md §3.1, band T): frost white and blue shadow, cold steel, indigo cloth, grey fur, ice
crystals; motifs: icicle tips, bell-shaped helms, long fur manes, snow heaped on top.

Run: python3 tools/pack/art/mob_remake_tundra.py [--no-preview] [--content]
"""
from __future__ import annotations

import argparse
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import mob_remake_kit_dt as k  # noqa: E402
from mob_remake_kit_dt import (Rig, border, chain, decal, flat, hbands, lit_flat, mat, on, rime, spots,  # noqa: E402,F401
                               streaks, tips, vbands, wraps)

ROOT = HERE.parents[2]
RP = ROOT / "resourcepack"
ITEMS = RP / "items" / "mob_remake_tundra.yml"
PREV = RP / "build" / "previews" / "mob_remake"
HEADER = ("Tundra monster remake (tools/pack/art/mob_remake_tundra.py, docs/modules/mob_remake.md): one standalone rig\n"
          "model per monster, head / limbs / props baked into every frame.")

ICE = ["frost.0@215", "cyan.3@205", "frost.1@210", "frost.2@230"]
ICE_SOLID = ["frost.0", "cyan.3", "frost.1", "frost.2"]
SNOW = ["dye_slate.3", "frost.1", "frost.2", "parch.5"]
STEEL = ["steel.0", "steel.1", "steel.2", "steel.3"]
INDIGO = ["dye_indigo.0", "dye_indigo.1", "dye_indigo.2", "dye_indigo.3"]
GREY = ["hair_grey.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"]
GOLD = ["gold.1", "gold.2", "gold.3", "gold.4"]


def icicle(r, top, ln, w=0.75, name="ic", ang=0, plane="yz", glow=0):
    """A hanging (ang 0) or pointing icicle: a wide root and a thin tip."""
    a = r.seg(top, ang, ln * 0.6, w, w, lit_flat("frost.0@225", "frost.2@235"), plane=plane, name=name, glow=glow)
    r.seg(a, ang, ln * 0.4, w * 0.5, w * 0.5, flat("frost.2@235"), plane=plane, name=name + "t", glow=glow)


def ice_spike(r, base, h, w=1.25, lean=0, axis="x", name="sp"):
    """Upright ice crystal: column + point, translucent with a bright facet."""
    def col(face, x, y, ww, hh):
        if face == "up" or (x == 0 and face in ("north", "west")):
            return "frost.2@235"
        if hh >= 3 and y == hh - 1:
            return "cyan.2@225"
        return "frost.1@215" if face in ("north", "west") else "cyan.3@210"
    with r.lean(base, lean, axis):
        bh = h * 0.65
        r.obox((base[0], base[1] + bh / 2, base[2]), (w, bh, w), col, name=name)
        r.obox((base[0], base[1] + bh + (h - bh) / 2, base[2]), (w * 0.5, h - bh, w * 0.5), flat("frost.2@235"), name=name + "t")


def fur(c, *extra, back=None):
    """Shaggy fur: streaks, ragged tip row, a darker back stripe on the up face."""
    return mat(c, *extra, on("up", lambda x, y, w, h: back if back and 1 <= x < w - 1 else None),
               streaks(c[1], 3, k.SIDES, start=2, k=4), tips(c[0], 2, k.SIDES, rows=1))


# =========================================================================================== frost wolf
WOLF = {"fur": GREY, "back": "dye_slate.1", "belly": ["dye_linen.1", "dye_linen.2", "dye_linen.3", "frost.2"],
        "muzzle": ["dye_slate.3", "frost.1", "frost.2", "parch.5"], "eye": "cyan.5", "nose": "ink.1",
        "leg": ["hair_grey.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"], "trim": None, "alpha": False}
WOLF_BLACK = dict(WOLF, fur=["ink.2", "ink.3", "hair_dark.2", "hair_dark.3"], back="ink.1",
                  belly=["hair_dark.1", "hair_dark.2", "hair_dark.3", "dye_slate.2"],
                  muzzle=["ink.3", "dye_slate.1", "dye_slate.2", "frost.1"], eye="gold.4",
                  leg=["ink.1", "ink.2", "ink.3", "hair_dark.2"])
WOLF_ALPHA = dict(WOLF, fur=["dye_slate.0", "hair_grey.1", "hair_grey.2", "hair_grey.3"], trim="gold.3", alpha=True)


def frost_wolf(mob, c, note):
    """Frost wolf (§7 polish - no vanilla wolf): a lean, long-legged hunter carried low. Shoulders under a frozen
    mane - a collar of ice shards fanning out around the neck - and a hunched spine of ice plates running to a long,
    low, whip-like tail with an ice tip; a long narrow wedge head held below the shoulders, ears swept flat back
    along the skull, ice brow ridges over pale glowing eyes, a frost-white tapering muzzle whose breath froze into
    fangs; big splayed snowshoe paws (it is known only by its tracks). Alpha: bigger mane and ridge, ice-tooth
    necklace with a gold bead, scar, left ear bitten off. Frames: rest, a/b stalk pairs, atk lunge bite."""
    r = Rig(mob, note, tex=256)
    F = fur(c["fur"], back=c["back"])
    ruff = mat(c["fur"], streaks(c["fur"][1], 3, k.SIDES, start=1, k=7), tips(c["fur"][1], 2, k.SIDES, rows=1),
               on("up", lambda x, y, w, h: c["back"] if (x + y) % 3 == 0 else None))
    belly = mat(c["belly"], tips(c["belly"][1], 2, k.SIDES))
    leg = mat(c["leg"], tips(c["leg"][0], 2, k.SIDES))
    paw = mat(["ink.2", "ink.3", c["leg"][0], c["leg"][1]],
              lambda f, x, y, w, h: "ink.2" if f == "up" and y == 0 and x % 2 == 1 else None)
    A = c["alpha"]
    poses = {"main": (0, 0, 0, 0, 0, False), "a": (22.5, -22.5, -22.5, 22.5, 0, False),
             "b": (-22.5, 22.5, 22.5, -22.5, 0, False), "atk": (67.5, 45, -45, -45, -22.5, True)}
    for fr, (fl, frr, hl, hr, pitch, bite) in poses.items():
        r.frame(fr)
        with r.lean((8, 10, 6), pitch):
            # lean deep chest, tucked waist, narrow hips (higher than a dog's: long legs)
            r.box((5.0, 9.0, -0.5), (11.0, 16.0, 6.0), F, name="chest")
            r.box((5.75, 8.5, 0.5), (10.25, 9.5, 5.5), belly, name="brisket")
            r.box((5.75, 10.5, 5.5), (10.25, 15.0, 11.0), F, axis="x", ang=22.5, name="waist")
            r.box((5.5, 10.0, 10.0), (10.5, 14.5, 15.0), F, name="hips")
            # frozen mane: fur collar + a fan of ice shards around the neck
            mw = 1.0 if not A else 1.75
            r.box((4.5 - mw * 0.4, 11.0, -2.5), (11.5 + mw * 0.4, 17.0 + mw * 0.4, 2.5), ruff, name="ruff")
            for i, (dx, dy, ax, ln) in enumerate(((-3.5, 2.5, "z", 4.0), (3.5, 2.5, "z", 4.0), (-4.25, -0.5, "z", 3.5),
                                                  (4.25, -0.5, "z", 3.5), (-2.0, 4.5, "z", 4.5), (2.0, 4.5, "z", 4.5),
                                                  (0.0, 5.25, "x", 5.0))):
                ang = (-45 if dx > 0 else 45) if ax == "z" and abs(dx) > 3 else (-22.5 if dx > 0 else 22.5) if ax == "z" else 22.5
                ice_spike(r, (8 + dx, 13.0 + dy, -0.5), ln * (1.25 if A else 1.0), 1.25, ang, ax, f"mane{i}")
            # hunched spine of ice plates swept back to the tail
            for i, (z, y0, h) in enumerate(((3.0, 16.5, 3.0), (5.5, 15.75, 2.5), (8.0, 15.0, 2.0), (10.5, 14.5, 1.75),
                                            (13.0, 14.5, 1.25))):
                ice_spike(r, (8, y0, z), h * (1.2 if A else 1.0), 1.25, 45, "x", f"ridge{i}")
            head_at = r.pt((8, 11.5, -2.0))
            fl_top = [r.pt((6.5, 10.0, 2.0)), r.pt((9.5, 10.0, 2.0))]
            hl_top = [r.pt((6.5, 11.5, 12.5)), r.pt((9.5, 11.5, 12.5))]
            tail_top = r.pt((8, 13.0, 15.0))
            if A:  # ice-tooth necklace on a cord, gold bead
                for i, x in enumerate((5.0, 6.5, 8.0, 9.5, 11.0)):
                    r.box((x - 0.35, 9.5 - (1.0 if i == 2 else 0.5), -3.0), (x + 0.35, 10.5, -2.5),
                          lit_flat("frost.1", "parch.5"), name=f"tooth{i}")
                r.box((4.5, 10.25, -3.0), (11.5, 10.75, -2.5), flat("leather.1"), name="cord")
                r.box((7.5, 8.5, -3.25), (8.5, 9.5, -2.5), lit_flat("gold.2", "gold.4"), name="bead")
        hx, hy, hz = head_at
        with r.lean((8, hy, hz), pitch + (22.5 if bite else 0)):
            # long narrow wedge skull, held low
            eyes = decal(["E...E", "K...K"], {"E": c["eye"], "K": "ink.2"}, "north", top=0)
            scar = (lambda f, x, y, w, h: "hp.0" if f == "north" and A and x == 3 and y in (0, 1, 2) else None)
            skull = mat(c["fur"], scar, eyes, on("up", lambda x, y, w, h: c["back"] if x == 2 else None))
            r.box((5.5, hy - 2.0, hz - 5.0), (10.5, hy + 2.5, hz + 0.5), skull, name="skull")
            r.box((5.25, hy + 1.5, hz - 5.25), (10.75, hy + 2.25, hz - 3.5), lit_flat("frost.1@225", "frost.2@235"), name="brow")
            for i, x in enumerate((6.0, 9.0)):
                r.box((x, hy + 0.5, hz - 5.25), (x + 1.0, hy + 1.25, hz - 5.0), flat(c["eye"]), name=f"eyeglow{i}", glow=10)
            mz = mat(c["muzzle"], lambda f, x, y, w, h: c["muzzle"][1] if f in ("east", "west") and y == h - 1 else None)
            r.box((6.25, hy - 2.0, hz - 9.0), (9.75, hy + 1.0, hz - 4.75), mz, name="muzzle")
            r.box((6.75, hy - 1.75, hz - 12.0), (9.25, hy + 0.25, hz - 8.75), mz, name="snout")
            r.box((7.25, hy - 0.5, hz - 12.5), (8.75, hy + 0.5, hz - 11.75), lit_flat("ink.1", "ink.3"), name="nose")
            with r.lean((8, hy - 2.0, hz - 5.0), -45 if bite else 0):
                r.box((6.5, hy - 3.0, hz - 11.25), (9.5, hy - 2.0, hz - 5.0), mat(c["muzzle"]), name="jaw")
                for i, x in enumerate((6.75, 8.0, 9.0)):
                    icicle(r, (x, hy - 3.0, hz - 7.0 - i * 1.0), 1.75 + (i % 2), 0.6, name=f"breath{i}")
            for i, x in enumerate((6.75, 8.75)):
                r.box((x, hy - 2.75, hz - 11.5), (x + 0.5, hy - 2.0, hz - 11.0), flat("parch.5"), name=f"fang{i}")
            # ears swept flat back along the skull
            for s in (-1, 1):
                x0 = 5.5 if s < 0 else 9.0
                if A and s < 0:
                    r.box((x0, hy + 2.25, hz - 1.5), (x0 + 1.5, hy + 3.0, hz), mat(["hp.0", c["fur"][0], c["fur"][1], c["fur"][2]]), name="stump")
                    continue
                with r.lean((x0 + 0.75, hy + 2.0, hz - 1.0), 67.5):
                    r.box((x0, hy + 1.75, hz - 1.75), (x0 + 1.5, hy + 6.0, hz - 0.25),
                          mat(c["fur"], lambda f, x, y, w, h: "ink.3" if f == "north" and y >= 1 else None), name=f"ear{s}")
        for i, (s, sw) in enumerate(((-1, fl), (1, frr))):
            p = fl_top[i]
            if fr == "atk":
                end = chain(r, p, [(sw, 5.0, 2.5, 2.75, leg), (sw - 22.5, 4.5, 2.0, 2.0, leg)], name=f"fl{s}")
                r.obox((end[0], end[1], end[2] - 0.75), (3.5, 1.25, 4.0), paw, name=f"fpaw{s}")
            else:
                end = chain(r, p, [(sw, 5.0, 2.5, 2.75, leg), (sw * 0.5, None, 2.0, 2.0, leg)], name=f"fl{s}", ground=1.25)
                r.box((end[0] - 1.75, 0, end[2] - 3.0), (end[0] + 1.75, 1.25, end[2] + 1.0), paw, name=f"fpaw{s}")
        for i, (s, sw) in enumerate(((-1, hl), (1, hr))):
            p = hl_top[i]
            if fr == "atk":
                end = chain(r, p, [(22.5 + sw * 0.5, 4.5, 3.0, 3.25, F), (-45 + sw, 4.0, 2.0, 2.0, leg), (-22.5 + sw, 3.5, 2.0, 2.0, leg)], name=f"hl{s}")
                r.obox(end, (3.25, 1.25, 4.0), paw, name=f"hpaw{s}", axis="x", ang=-45)
            else:
                end = chain(r, p, [(22.5 + sw, 4.5, 3.0, 3.25, F), (-45 + sw, 4.0, 2.0, 2.0, leg), (sw * 0.5, None, 2.0, 2.0, leg)],
                            name=f"hl{s}", ground=1.25)
                r.box((end[0] - 1.625, 0, end[2] - 3.0), (end[0] + 1.625, 1.25, end[2] + 0.75), paw, name=f"hpaw{s}")
        # long low whip tail with an ice tip
        wag = {"a": 22.5, "b": -22.5}.get(fr, 0)
        with r.lean(tail_top, wag, "y"):
            t1 = r.seg(tail_top, -112.5 if fr != "atk" else -90, 4.5, 2.25, 2.25, F, name="tail0", ext=0.3)
            t2 = r.seg(t1, -90, 4.0, 1.75, 1.75, fur(c["fur"]), name="tail1", ext=0.3)
            t3 = r.seg(t2, -67.5, 3.0, 1.25, 1.25, fur(c["fur"]), name="tail2", ext=0.2)
            icicle(r, t3, 2.5, 1.0, name="tailice", ang=-67.5)
    return r


# =========================================================================================== snow stalker
STALKER = {"fur": ["hair_grey.0", "hair_grey.1", "hair_grey.2", "dye_linen.2"], "mask": ["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"],
           "eye": "cyan.5", "crack": None, "snow": SNOW}
STALKER_ELDER = dict(STALKER, fur=["dye_linen.0", "parch.1", "parch.2", "parch.3"], mask=["parch.1", "parch.2", "parch.3", "parch.4"],
                     eye="frost.1", crack="gold.3")


def snow_stalker(mob, c, note):
    """Backward-walking beast: a hulking body carried on very long knuckle-walking forearms, short hind legs whose feet
    point BACKWARD (its tracks run both ways), a snow drift heaped on the sloping back, a shaggy belly fringe, and a
    bone-white skull mask for a face with deep sockets and cold pupils. Elder: yellowed fur, the mask cracked and
    mended with gold. Frames: rest, a/b knuckle gait, atk rearing maul (arms flung up)."""
    r = Rig(mob, note, tex=256, feet=-12.0)
    F = fur(c["fur"])
    fringe = mat(c["fur"], tips(c["fur"][0], 1, k.SIDES, rows=2), streaks(c["fur"][1], 2, k.SIDES, start=0, k=2))
    snow = mat(c["snow"], tips(c["snow"][1], 3, k.SIDES, rows=1))
    knuck = mat(["ink.2", "ink.3", "dye_slate.1", "dye_slate.2"])
    poses = {"main": (0, 0, 0, 0, 0), "a": (22.5, -22.5, -22.5, 22.5, 0), "b": (-22.5, 22.5, 22.5, -22.5, 0),
             "atk": (157.5, 135, 0, 0, 45)}
    for fr, (al, ar, ll, lr, rear) in poses.items():
        r.frame(fr)
        hip = (8, 10.0, 17.0)
        with r.lean(hip, rear):
            r.box((3.0, 11.0, -2.0), (13.0, 21.0, 7.0), F, name="shoulders")
            r.box((3.75, 9.0, 6.0), (12.25, 18.0, 13.0), F, axis="x", ang=22.5, name="mid")
            r.box((4.5, 7.5, 12.0), (11.5, 14.5, 20.0), F, name="rump")
            for i, (x0, x1, z0, z1, y1) in enumerate(((4.0, 12.0, -1.0, 6.5, 7.0), (5.0, 11.0, 6.5, 12.5, 5.5), (5.5, 10.5, 12.5, 18.5, 5.0))):
                r.box((x0, y1, z0), (x1, y1 + 4.5, z1), fringe, name=f"fringe{i}")
            # snow drift on the back: heaped lumps
            for i, (x0, x1, y0, z0, z1, hh) in enumerate(((3.5, 12.5, 21.0, -1.5, 6.0, 2.0), (4.5, 11.0, 23.0, 0.0, 4.5, 1.5),
                                                          (4.25, 11.75, 18.25, 6.5, 12.0, 2.0), (5.0, 11.0, 14.5, 12.5, 18.0, 1.75))):
                r.box((x0, y0, z0), (x1, y0 + hh, z1), snow, name=f"snow{i}")
            r.box((10.0, 23.0, 1.5), (11.5, 26.0, 3.0), flat("wood.1"), name="twig")
            head_at = r.pt((8, 13.0, -2.0))
            sh = [r.pt((2.5, 18.0, 2.0)), r.pt((13.5, 18.0, 2.0))]
            hp_ = [r.pt((5.25, 10.0, 16.5)), r.pt((10.75, 10.0, 16.5))]
        hx, hy, hz = head_at
        with r.lean((8, hy, hz), rear * 0.5):
            mrows = ["........", ".KKK.KKK", ".KEK.KEK", ".KKK.KKK", "....N...", "...NNN..", ".TTTTTT.", "........"]
            crack = (lambda f, x, y, w, h: c["crack"] if c["crack"] and f == "north" and ((x == 6 and y <= 2) or (x == 7 and 2 <= y <= 4)) else None)
            mask = mat(c["mask"], crack, decal(mrows, {"K": "ink.1", "E": c["eye"], "N": "ink.2", "T": "parch.5"}, "north", top=0),
                       lambda f, x, y, w, h: c["mask"][1] if f in ("east", "west") and y % 3 == 0 else None)
            r.box((4.0, hy - 4.0, hz - 7.0), (12.0, hy + 4.0, hz - 1.0), mask, name="mask")
            for i, x in enumerate((5.5, 9.5)):
                r.box((x, hy + 0.5, hz - 7.25), (x + 1.0, hy + 1.5, hz - 7.0), flat(c["eye"]), name=f"pupil{i}", glow=11)
            r.box((3.25, hy - 3.0, hz - 3.0), (12.75, hy + 5.0, hz + 2.0), fringe, name="hood")
            for i, x in enumerate((3.0, 12.0)):
                r.box((x, hy + 3.0, hz - 4.5), (x + 1.0, hy + 6.5, hz - 3.0), mat(c["mask"]), axis="z", ang=22.5 if i else -22.5, name=f"horn{i}")
        # long knuckle-walking forearms
        for i, (s, sw) in enumerate(((-1, al), (1, ar))):
            p = sh[i]
            if fr == "atk":
                end = chain(r, p, [(sw, 8.0, 4.5, 4.5, F), (sw + 22.5, 7.0, 3.75, 3.75, fringe)], name=f"arm{s}")
                r.obox(end, (4.5, 2.5, 4.5), knuck, name=f"fist{s}")
                for j, dx in enumerate((-1.25, 0.0, 1.25)):
                    r.seg((end[0] + dx, end[1], end[2]), sw + 22.5, 2.5, 0.75, 0.75, lit_flat("ink.3", "dye_linen.2"), name=f"claw{s}{j}")
            else:
                end = chain(r, p, [(sw, 8.5, 4.5, 4.5, F), (sw * 0.5, None, 3.75, 3.75, fringe)], name=f"arm{s}", ground=2.0)
                r.box((end[0] - 2.25, 0, end[2] - 2.5), (end[0] + 2.25, 2.25, end[2] + 2.0), knuck, name=f"fist{s}")
                for j, dx in enumerate((-1.25, 0.0, 1.25)):
                    r.box((end[0] + dx - 0.375, 0, end[2] - 3.5), (end[0] + dx + 0.375, 0.75, end[2] - 2.5),
                          lit_flat("ink.3", "dye_linen.2"), name=f"claw{s}{j}")
        # short hind legs, feet turned backward
        for i, (s, sw) in enumerate(((-1, ll), (1, lr))):
            p = hp_[i]
            if fr == "atk":
                end = chain(r, p, [(-22.5, 4.5, 4.0, 4.5, F), (22.5, None, 3.25, 3.25, fringe)], name=f"leg{s}", ground=1.5)
            else:
                end = chain(r, p, [(sw, 4.5, 4.0, 4.5, F), (sw * 0.5, None, 3.25, 3.25, fringe)], name=f"leg{s}", ground=1.5)
            r.box((end[0] - 1.75, 0, end[2] - 1.0), (end[0] + 1.75, 1.5, end[2] + 4.0), knuck, name=f"foot{s}")
            for j, dx in enumerate((-1.0, 0.0, 1.0)):
                r.box((end[0] + dx - 0.375, 0, end[2] + 4.0), (end[0] + dx + 0.375, 0.75, end[2] + 5.0),
                      lit_flat("ink.3", "dye_linen.2"), name=f"toe{s}{j}")
    return r


# =========================================================================================== frosthorn goat
GOAT = {"fur": ["dye_slate.2", "hair_grey.2", "hair_grey.3", "dye_linen.3"], "skirt": ["dye_slate.1", "dye_slate.2", "hair_grey.2", "hair_grey.3"],
        "face": ["hair_grey.1", "hair_grey.2", "hair_grey.3", "dye_linen.3"], "eye": "legendary.2", "hoof": ["ink.2", "ink.3", "ink.4", "dye_slate.1"],
        "scream": False, "trim": None, "old": False}
GOAT_SCREAMER = dict(GOAT, fur=["dye_slate.0", "dye_slate.1", "dye_slate.2", "hair_grey.2"],
                     skirt=["ink.4", "dye_slate.0", "dye_slate.1", "dye_slate.2"],
                     face=["dye_slate.1", "dye_slate.2", "hair_grey.2", "hair_grey.3"], scream=True, trim="gold.3")
OLD_HORN = dict(GOAT, fur=["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"], skirt=["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"],
                face=["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"], eye="frost.2", old=True, trim="vio.3")


def horn(r, root, side, scale=1.0, name="horn", broken=False):
    """Swept-back curling ice horn from ``root`` (side -1 left / +1 right): up, back, down and forward in a spiral,
    icicles dripping from the curl."""
    hp = mat(["cyan.2@225", "cyan.3@220", "frost.1@225", "frost.2@235"], hbands("frost.2@235", 2, 0, k.SIDES))
    if broken:
        r.seg(root, 180, 2.0 * scale, 2.0 * scale, 2.0 * scale, hp, name=name + "0")
        r.obox((root[0], root[1] + 2.0 * scale, root[2]), (2.25 * scale, 0.5, 2.25 * scale), flat("frost.2"), name=name + "cap")
        return
    p = root
    path = ((180, 3.0, 2.5), (-135, 3.0, 2.25), (-90, 3.0, 2.0), (-45, 3.0, 1.75), (0, 2.5, 1.5), (45, 2.0, 1.25))
    with r.lean(root, -22.5 * side, "y"):
        for i, (ang, ln, w) in enumerate(path):
            q = r.seg(p, ang, ln * scale, w * scale, w * scale, hp, name=f"{name}{i}", ext=0.3)
            p = q
            if i in (2, 3):
                icicle(r, p, 2.0 * scale, 0.6 * scale, name=f"{name}ic{i}")
        r.obox(p, (1.0 * scale, 1.0 * scale, 1.0 * scale), flat("frost.2@240"), name=name + "tip")
    return p


def goat(mob, c, note):
    """Frosthorn goat: a stocky barrel body hidden under a long shaggy fur skirt that hangs almost to the hooves, a
    long face with a beard and bar-pupil eyes, two great ice horns curling back with icicles dripping. Screamer: dark
    coat, jaw dropped in a frozen scream, gold ear tag. Old horn (champion): white elder spirit with ONE huge horn
    (the other broken), an indigo banner with a violet edge tied to it, a long beard, snow and a sapling on its back.
    Frames: rest, a/b trot, atk horn charge (head down, horns forward)."""
    r = Rig(mob, note, tex=256, feet=-4.0)
    F = fur(c["fur"])
    skirt = mat(c["skirt"], streaks(c["skirt"][0], 3, k.SIDES, start=2, k=3), tips(c["skirt"][3], 2, k.SIDES, rows=1))
    hoof = mat(c["hoof"])
    poses = {"main": (0, 0, 0, 0, 0), "a": (22.5, -22.5, -22.5, 22.5, 0), "b": (-22.5, 22.5, 22.5, -22.5, 0),
             "atk": (-22.5, -22.5, -45, -45, -22.5)}
    for fr, (fl, frr, hl, hr, pitch) in poses.items():
        r.frame(fr)
        with r.lean((8, 9, 7), pitch):
            # rounded barrel (corner-inset boxes), deep chest, shoulder hump, tucked loins
            r.box((4.25, 8.5, 0.5), (11.75, 15.0, 13.5), F, name="barrel")
            r.box((5.0, 7.75, -0.25), (11.0, 15.75, 14.25), F, name="barrel_r")
            r.box((4.5, 7.0, -1.25), (11.5, 14.0, 4.5), F, name="chest")
            r.box((5.0, 14.5, -1.5), (11.0, 17.5, 5.0), F, name="withers")
            r.box((6.0, 17.0, -0.5), (10.0, 18.25, 3.5), F, name="hump")
            # shaggy coat: staggered locks fanning out from the flanks (bell-shaped from the front), long at the chest,
            # shorter toward the rump - a sloping hem instead of a flat skirt plate
            for i, z in enumerate((-0.5, 1.75, 4.0, 6.25, 8.5, 10.75, 13.0)):
                ln = 9.0 - i * 0.55 + (0.75 if i % 2 else 0)
                for side, x, ang in (("l", 4.0, 22.5), ("r", 12.0, -22.5)):
                    with r.lean((x, 14.0, z), ang if i % 3 else ang * 0, "z"):
                        r.box((x - 0.75, 14.0 - ln, z), (x + 0.75, 14.25, z + 2.0), skirt, name=f"lock{side}{i}")
            for i, x in enumerate((4.5, 6.5, 8.5, 10.5)):
                r.box((x - 1.0, 13.0 - (9.0, 10.5, 10.0, 8.5)[i], -2.25), (x + 1.0, 13.25, -0.75), skirt, name=f"lockf{i}")
                r.box((x - 1.0, 13.0 - (4.5, 5.5, 5.0, 4.0)[i], 14.0), (x + 1.0, 13.25, 15.25), skirt, name=f"lockb{i}")
            r.box((6.75, 12.0, 14.5), (9.25, 15.0, 16.5), F, name="tail")
            if c["old"]:
                r.box((4.5, 15.5, 2.0), (11.5, 17.0, 12.0), mat(SNOW, tips("frost.1", 3, k.SIDES)), name="backsnow")
                r.box((7.5, 17.0, 6.5), (8.5, 19.0, 7.5), flat("wood.1"), name="sapling")
                for i, (y, w) in enumerate(((19.0, 3.0), (20.5, 2.25), (22.0, 1.25))):
                    r.box((8 - w / 2, y, 7 - w / 2), (8 + w / 2, y + 1.75, 7 + w / 2), mat(["dye_moss.0", "dye_moss.1", "dye_moss.2", "frost.2"]),
                          name=f"pine{i}")
            neck = r.pt(r.seg((8, 13.0, 0.5), 157.5, 4.0, 4.0, 4.0, F, name="neck", ext=0.5))
            legs_top = [r.pt((6.0, 8.0, 2.0)), r.pt((10.0, 8.0, 2.0)), r.pt((6.0, 8.0, 12.0)), r.pt((10.0, 8.0, 12.0))]
        hx, hy, hz = neck
        hp = pitch + (-45 if fr == "atk" else -22.5)
        with r.lean((8, hy, hz), hp):
            eyes = decal(["......", "E....E", "......"], {"E": c["eye"]}, "north", top=0)
            face = mat(c["face"], eyes, lambda f, x, y, w, h: "ink.2" if f in ("east", "west") and y == 1 and x <= 1 else None)
            r.box((5.75, hy - 1.0, hz - 4.0), (10.25, hy + 4.0, hz + 1.0), face, name="skull")
            for i, x in enumerate((5.5, 10.0)):
                r.box((x, hy + 2.75, hz - 3.0), (x + 0.5, hy + 3.25, hz - 2.0), flat(c["eye"]), name=f"pupilbar{i}")
            r.box((6.5, hy - 1.5, hz - 9.0), (9.5, hy + 2.0, hz - 3.75), mat(c["face"], lambda f, x, y, w, h: c["face"][0] if f == "north" and y >= h - 2 else None), name="snout")
            r.box((7.0, hy + 0.5, hz - 9.25), (9.0, hy + 1.25, hz - 9.0), flat("ink.2"), name="nostrils")
            jaw = -45 if c["scream"] else 0
            with r.lean((8, hy - 1.0, hz - 4.0), jaw):
                r.box((6.75, hy - 2.25, hz - 8.5), (9.25, hy - 1.25, hz - 4.0), mat(c["face"]), name="jaw")
                beard_l = 6.0 if c["old"] else 3.5
                r.box((7.0, hy - 2.25 - beard_l, hz - 7.0), (9.0, hy - 2.25, hz - 5.0), mat(c["skirt"], tips(c["skirt"][3], 1, k.SIDES)), name="beard")
            if c["scream"]:
                r.box((6.75, hy - 1.5, hz - 8.75), (9.25, hy - 1.0, hz - 4.5), flat("hp.0"), name="throat")
                for i, x in enumerate((7.0, 8.5)):
                    icicle(r, (x, hy - 1.5, hz - 8.5), 1.25, 0.5, name=f"scream{i}")
            # ears out sideways
            for s in (-1, 1):
                x = 5.75 if s < 0 else 10.25
                r.seg((x, hy + 2.5, hz - 1.0), 90 * s if False else (-90 if s < 0 else 90), 2.5, 1.0, 1.25, mat(c["face"]), plane="xy",
                      name=f"ear{s}")
            if c["trim"] and not c["old"]:
                r.box((11.75, hy + 2.0, hz - 1.5), (12.5, hy + 3.0, hz - 0.75), lit_flat("gold.2", "gold.4"), name="eartag")
            # horns
            sc = 1.0 if not c["old"] else 1.35
            if c["old"]:
                horn(r, (6.75, hy + 4.0, hz - 1.5), -1, 1.0, "hornl", broken=True)
                tip = horn(r, (9.25, hy + 4.0, hz - 1.5), 1, sc, "hornr")
            else:
                horn(r, (6.75, hy + 4.0, hz - 1.5), -1, sc, "hornl")
                horn(r, (9.25, hy + 4.0, hz - 1.5), 1, sc, "hornr")
            banner_base = r.pt((9.25 + 1.5, hy + 8.5, hz + 2.0))
        if c["old"]:
            # the banner tied to the horn: pole up from the curl, indigo cloth, violet edge
            base = banner_base
            top = r.seg(base, 180, 7.0, 0.75, 0.75, mat(["wood.0", "wood.1", "wood.2", "wood.3"]), name="pole")
            wave = 22.5 if fr in ("a", "atk") else 0
            with r.lean(top, wave, "y"):
                r.box((top[0] - 0.25, top[1] - 6.0, top[2]), (top[0] + 0.25, top[1] - 0.5, top[2] + 6.0),
                      mat(INDIGO, border(c["trim"], k.SIDES, "tbr"), decal(["...", ".W.", "WWW", ".W."], {"W": "frost.2"}, "east", top=1)),
                      name="banner")
            r.box((base[0] - 0.75, base[1] - 0.5, base[2] - 0.75), (base[0] + 0.75, base[1] + 1.0, base[2] + 0.75), flat("leather.1"), name="lashing")
        # slim legs below the skirt
        for i, sw in enumerate((fl, frr, hl, hr)):
            p = legs_top[i]
            end = chain(r, p, [(sw, None, 2.0, 2.0, mat(c["skirt"]))], name=f"leg{i}", ground=1.25)
            r.box((end[0] - 1.25, 0, end[2] - 1.5), (end[0] + 1.25, 1.25, end[2] + 1.25), hoof, name=f"hoof{i}")
    return r


# =========================================================================================== hushed knights
KNIGHT = {"plate": STEEL, "tabard": INDIGO, "trim": None, "eye": "cyan.5", "cape": None, "crest": False, "king": False}
CAPTAIN = dict(KNIGHT, trim="gold.3", cape=INDIGO, crest=True)
ORVIN = dict(KNIGHT, plate=["steel.0", "steel.1", "steel.2", "frost.1"], trim="gold.3", cape=GREY, king=True, eye="frost.2")


def plate(c, *extra):
    """Cold steel plate: frost rime on the top edge, a lit rim, rivet dots, darker lower third."""
    return mat(c["plate"], *extra, rime("frost.2", k.SIDES, rows=1),
               lambda f, x, y, w, h: c["plate"][0] if f in k.SIDES and w >= 4 and h >= 4 and y == h - 2 and x % 3 == 1 else None)


def bell_helm(r, nk, c, big=1.0, name="helm"):
    """Bell-shaped great helm with the mouth stitched shut: a dome, a flared bell skirt, an eye slit with cold pupils,
    cross stitches over the mouth grille."""
    nx, ny, nz = nk
    cy = ny + 3.5 * big
    w = 6.5 * big
    face = decal(["........", "KKKKKKKK", "K.E..E.K", "........", ".X.X.X..", "SSSSSSS.", ".X.X.X.."],
                 {"K": "ink.1", "E": c["eye"], "X": "ink.2", "S": "steel.0"}, "north", top=1)
    H = plate(c, face, border(c["trim"], ("north",), "b") if c["trim"] else (lambda *a: None))
    r.box((8 - w / 2, cy - 3.5 * big, nz - w / 2), (8 + w / 2, cy + 3.0 * big, nz + w / 2), H, name=name)
    r.box((8 - w / 2 - 0.75 * big, cy - 4.25 * big, nz - w / 2 - 0.75 * big), (8 + w / 2 + 0.75 * big, cy - 2.5 * big, nz + w / 2 + 0.75 * big),
          plate(c, border(c["trim"], k.SIDES, "b") if c["trim"] else (lambda *a: None)), name=name + "flare")
    r.box((8 - w / 2 + 1.0 * big, cy + 3.0 * big, nz - w / 2 + 1.0 * big), (8 + w / 2 - 1.0 * big, cy + 4.5 * big, nz + w / 2 - 1.0 * big),
          plate(c), name=name + "dome")
    r.box((7.5, cy + 4.5 * big, nz - 0.5), (8.5, cy + 5.5 * big, nz + 0.5), mat(c["plate"]), name=name + "knob")
    return cy


def knight(mob, c, note, tex=256):
    """Hushed knight: a gaunt frosted plate knight whose bell helm is part of the body, the mouth grille stitched shut,
    an indigo tabard with the order's emblem scratched off, a long sword. Captain: cape, frozen plume crest, gold trim.
    King Orvin (boss): far bigger, a shaggy fur mantle, a crown of gold and icicles on the bell helm, a broken ice
    throne back strapped on with a glowing core, a glacier greatsword. Frames: rest, a/b march, atk (knight: lunge
    thrust; captain / king: two-handed overhead blow)."""
    king = c["king"]
    big = 1.35 if king else 1.0
    r = Rig(mob, note, tex=tex, feet=-15.0 if king else (-7.0 if c["crest"] else -3.0))
    P_ = plate(c)
    scratch = decal(["..X..", ".X.X.", "XX.XX", ".XX..", "..X.."], {"X": c["tabard"][3]}, "north", top=2)
    tab = mat(c["tabard"], scratch, border(c["trim"] or c["tabard"][0], ("north", "south"), "lr"), tips(c["tabard"][0], 2, k.SIDES))
    chest = plate(c, decal(["........", ".KKKKKK.", "..KKKK.."], {"K": c["plate"][1]}, "north", top=3))
    S = {"foot": (3.0 * big, 1.5 * big, 4.25 * big), "shin": 6.0 * big, "shin_w": 2.75 * big, "thigh": 6.0 * big,
         "thigh_w": 3.0 * big, "leg_gap": 2.0 * big, "pelvis": (7.0 * big, 2.5 * big, 4.5 * big),
         "torso": (8.5 * big, 8.5 * big, 4.75 * big), "waist": 6.5 * big, "upper": 5.5 * big, "upper_w": 2.75 * big,
         "fore": 5.5 * big, "fore_w": 2.5 * big, "hand": (2.5 * big, 2.5 * big, 2.5 * big), "neck": 1.0, "neck_w": 3.0 * big}
    P = {"thigh": P_, "shin": P_, "foot": plate(c), "pelvis": P_, "waist": tab, "torso": chest, "upper": P_,
         "fore": P_, "hand": mat(["steel.0", "steel.1", "steel.2", "steel.2"]), "neck": mat(["ink.2", "ink.3", "steel.0", "steel.1"]),
         "knee": plate(c), "shoulder": plate(c, border(c["trim"], k.SIDES, "b") if c["trim"] else (lambda *a: None))}
    overhead = c["cape"] is not None
    poses = {
        "main": {"leg_l": (0, 0), "leg_r": (0, 0), "arm_l": (0, 0), "arm_r": (22.5, 67.5), "head": (0, 0)},
        "a": {"leg_l": (22.5, 0), "leg_r": (-22.5, -22.5), "arm_l": (-22.5, -22.5), "arm_r": (22.5, 67.5), "head": (0, 0)},
        "b": {"leg_l": (-22.5, -22.5), "leg_r": (22.5, 0), "arm_l": (22.5, 22.5), "arm_r": (0, 45), "head": (0, 0)},
        "atk": ({"leg_l": (22.5, 0), "leg_r": (-22.5, -22.5), "arm_l": (135, 157.5) if king else (157.5, 180), "arm_r": (135, 157.5) if king else (157.5, 180), "head": (0, 0), "lean": 0}
                if overhead else
                {"leg_l": (45, 0), "leg_r": (-22.5, -22.5), "arm_l": (-22.5, -22.5), "arm_r": (90, 90), "head": (0, 0), "lean": -22.5}),
    }
    for fr, pose in poses.items():
        r.frame(fr)

        def head(r, pts):
            cy = bell_helm(r, pts["neck"], c, big)
            nz = pts["neck"][2]
            if c["crest"]:
                for i, (z, h) in enumerate(((-2.0, 3.0), (-0.5, 4.5), (1.0, 4.0), (2.5, 2.5))):
                    ice_spike(r, (8, cy + 4.25, nz + z), h, 1.0, 22.5, "x", f"crest{i}")
            if king:
                # crown: gold band with icicle points
                w = 6.5 * big + 1.0
                r.box((8 - w / 2, cy + 2.25 * big, nz - w / 2), (8 + w / 2, cy + 3.5 * big, nz + w / 2),
                      mat(GOLD, border("gold.4", k.SIDES, "t")), name="crownband")
                for i, (x, z) in enumerate(((8 - w / 2 + 0.5, nz - w / 2 + 0.5), (8, nz - w / 2 + 0.5), (8 + w / 2 - 0.5, nz - w / 2 + 0.5),
                                            (8 - w / 2 + 0.5, nz + w / 2 - 0.5), (8 + w / 2 - 0.5, nz + w / 2 - 0.5))):
                    ice_spike(r, (x, cy + 3.5 * big, z), 3.5 if i == 1 else 2.5, 1.0, 0, "x", f"crownsp{i}")

        def under(r, pts):
            hy, z = pts["hip"][1], pts["hip"][2]
            # tabard panels front and back, plate tassets at the sides
            r.box((8 - 2.5 * big, hy - 6.0 * big, z - 2.75 * big), (8 + 2.5 * big, hy + 1.0, z - 2.25 * big), tab, name="tabf")
            r.box((8 - 2.5 * big, hy - 5.5 * big, z + 2.25 * big), (8 + 2.5 * big, hy + 1.0, z + 2.75 * big), tab, name="tabb")
            for s in (-1, 1):
                x = 8 + s * 3.75 * big
                r.box((x - 1.0 * big, hy - 3.0 * big, z - 2.0 * big), (x + 1.0 * big, hy + 1.0, z + 2.0 * big), P_, name=f"tasset{s}")

        def over(r, pts, fr=fr):
            tt = pts["torso_top"]
            z = pts["hip"][2]
            with r.lean(pts["hip"], pose.get("lean", 0)):
                for s in (-1, 1):
                    x = 8 + s * (4.25 * big + 0.5)
                    r.box((x - 2.0 * big, tt - 2.0 * big, z - 2.75 * big), (x + 2.0 * big, tt + 0.75 * big, z + 2.75 * big),
                          plate(c, border(c["trim"], k.SIDES, "b") if c["trim"] else (lambda *a: None)), name=f"pauldron{s}")
                    if king:
                        r.box((x - 2.5 * big, tt - 0.5, z - 3.25 * big), (x + 2.5 * big, tt + 2.0 * big, z + 3.25 * big),
                              fur(GREY), name=f"mantle{s}")
                if c["cape"]:
                    sway = {"a": -22.5, "b": 0, "atk": -22.5}.get(fr, 0)
                    with r.lean((8, tt, z + 2.75 * big), sway):
                        r.box((8 - 4.5 * big, 2.0 if not king else 3.0, z + 2.5 * big), (8 + 4.5 * big, tt + 0.5, z + 3.5 * big),
                              fur(GREY) if king else mat(c["cape"], vbands(c["cape"][1], 3, 1, k.SIDES), tips(c["cape"][0], 2, k.SIDES),
                                                       border(c["trim"], ("south",), "b")), name="cape")
                if king:
                    # the broken ice throne strapped to the back: a tall jagged slab, a glowing core
                    zb = z + 4.0 * big
                    r.box((0.0, tt - 12.0, zb), (16.0, tt + 7.0, zb + 2.5), mat(ICE_SOLID, border("frost.2", k.SIDES),
                          lambda f, x, y, w, h: "cyan.2" if f in ("north", "south") and (x + y) % 5 == 0 else None), name="throne")
                    r.box((-1.0, tt - 2.0, zb - 0.5), (1.5, tt + 9.0, zb + 3.0), mat(ICE_SOLID), name="thronearml")
                    r.box((14.5, tt - 2.0, zb - 0.5), (17.0, tt + 9.0, zb + 3.0), mat(ICE_SOLID), name="thronearmr")
                    for i, (x, h) in enumerate(((1.0, 3.5), (4.5, 5.0), (8.0, 6.0), (11.5, 4.5), (15.0, 3.0))):
                        ice_spike(r, (x, tt + 7.0, zb + 1.25), h, 2.0, (-22.5 if x < 8 else 22.5) if x != 8 else 0, "z", f"throne{i}")
                    r.box((6.0, tt - 2.0, zb - 0.5), (10.0, tt + 2.0, zb + 0.5), lit_flat("frost.0", "frost.2"), name="core", glow=15)
                    r.box((3.0, tt - 3.0, z + 2.5 * big), (13.0, tt - 1.75, zb), flat("leather.1"), name="strap")
            # sword in the right hand (knight: long sword; king: glacier greatsword)
            hx, hy, hz = pts["hand_r"]
            d = pts["dir_r"]
            ang = math.degrees(math.atan2(-d[2], -d[1])) if (d[1] or d[2]) else 0
            if king:
                blade_p = mat(["cyan.2@225", "cyan.3@215", "frost.1@220", "frost.2@235"], border("frost.2@240", k.SIDES, "lr"))
                blen, bw = 18.0, 2.5
            else:
                blade_p = mat(STEEL, border("frost.2", k.SIDES, "lr"), lambda f, x, y, w, h: "steel.1" if f in ("east", "west") and x == w // 2 else None)
                blen, bw = 13.0, 1.5
            if fr == "atk" and overhead:
                sa = -45 if not king else -67.5
            elif fr == "atk":
                sa = 45
                blen = 10.0
            else:
                sa = (45 if fr != "b" else 22.5) if not king else (22.5 if fr != "b" else 0)
            ca = math.cos(math.radians(sa))
            if ca > 0.1:
                blen = min(blen, (hy - 0.75) / ca)
            r.obox((hx, hy, hz), (2.5 * big, 0.75 * big, 2.5 * big) if True else None, mat(GOLD if c["trim"] else STEEL), axis="x", ang=sa - 90, name="guard")
            r.seg((hx, hy, hz), sa - 180, 3.0 * big, 1.0, 1.0, mat(["leather.0", "leather.1", "leather.2", "leather.3"]), name="grip")
            r.seg((hx, hy, hz), sa, blen, 0.75 if not king else 1.25, bw, blade_p, name="blade", glow=8 if king else 0)
        k.biped(r, S, pose, P, head=head, under=under, over=over)
    return r


# =========================================================================================== frozen chorister
def chorister(mob, note):
    """Frozen chorister: an indigo choir robe under a white frosted surplice, a wide bell collar, hymn sheets frozen to
    the chest and skirt, the head thrown into song with the mouth frozen wide open and icicles growing out of it, a
    frozen hymnal in hand. Frames: rest, a/b shuffle (robe sways), atk = cast (arms flung wide and up, head back)."""
    r = Rig(mob, note, tex=256, feet=-6.0)
    robe = mat(INDIGO, vbands("dye_indigo.1", 3, 1, k.SIDES), rime("frost.1", k.SIDES), tips("frost.2", 3, k.SIDES))
    surplice = mat(["dye_slate.3", "dye_linen.2", "dye_linen.3", "frost.2"], vbands("dye_linen.2", 2, 0, k.SIDES), tips("frost.1", 2, k.SIDES))
    sheet = mat(["dye_linen.2", "dye_linen.3", "parch.5", "parch.5"], lambda f, x, y, w, h: "ink.2" if f == "north" and y % 2 == 1 and 0 < x < w - 1 else None)
    skin = mat(["dye_slate.1", "dye_slate.2", "dye_slate.3", "frost.1"])
    S = {"no_legs": True, "shin": 6.0, "thigh": 6.0, "pelvis": (6.5, 2.5, 4.5), "torso": (7.5, 8.0, 4.5), "waist": 6.5,
         "upper": 5.5, "upper_w": 2.5, "fore": 5.0, "fore_w": 2.5, "hand": (2.0, 2.25, 2.0), "neck": 1.0, "neck_w": 2.5}
    P = {"thigh": robe, "shin": robe, "foot": robe, "pelvis": surplice, "waist": surplice, "torso": surplice, "upper": surplice,
         "fore": surplice, "hand": skin, "neck": skin}
    poses = {"main": {"head": (0, 0), "arm_l": (45, 67.5), "arm_r": (22.5, 22.5)},
             "a": {"head": (0, 22.5), "arm_l": (45, 67.5), "arm_r": (0, 0)},
             "b": {"head": (0, -22.5), "arm_l": (45, 67.5), "arm_r": (45, 22.5)},
             "atk": {"head": (22.5, 0), "arm_l": ("xy", 135, 157.5), "arm_r": ("xy", 135, 157.5)}}

    def head(r, pts):
        nx, ny, nz = pts["neck"]
        cy = ny + 3.25
        face = decal(["......", ".WW.WW", ".KE.EK", "......", "..KK..", ".KKKK.", ".KKKK.", "..KK.."],
                     {"W": "frost.2", "K": "ink.1", "E": "parch.5"}, "north", top=0)
        r.box((5.0, cy - 3.75, nz - 3.0), (11.0, cy + 3.25, nz + 3.0), mat(["dye_slate.1", "dye_slate.2", "dye_slate.3", "frost.1"], face), name="head")
        r.box((4.75, cy + 1.75, nz - 3.25), (11.25, cy + 4.0, nz + 3.25), mat(INDIGO, rime("frost.2", k.SIDES, 1)), name="cap")
        for i, (x, ln) in enumerate(((7.25, 3.5), (8.25, 4.5), (9.0, 2.5))):
            icicle(r, (x, cy - 2.5, nz - 3.25), ln, 0.75, name=f"mouthice{i}")

    for fr, pose in poses.items():
        r.frame(fr)
        sway = {"a": 0.5, "b": -0.5}.get(fr, 0.0)

        def over(r, pts, fr=fr, sway=sway):
            hy, z = pts["hip"][1], pts["hip"][2]
            for i, (y1, y0, w, d) in enumerate(((hy + 0.5, hy - 6.0, 8.0, 6.0), (hy - 6.0, 0.0, 10.0, 8.0))):
                xo = sway * (i + 1)
                r.box((8 - w / 2 + xo, y0, z - d / 2), (8 + w / 2 + xo, y1, z + d / 2), robe, name=f"robe{i}")
            # surplice hem over the robe, frozen sheets on the chest and skirt
            r.box((3.75, hy - 3.0, z - 3.25), (12.25, hy + 1.0, z + 3.25), surplice, name="surhem")
            tt = pts["torso_top"]
            r.box((5.0 + sway, 3.0, z - 4.25), (8.0 + sway, 7.0, z - 4.0), sheet, name="sheet1")
            r.box((8.75, tt - 6.0, z - 2.5), (11.0, tt - 3.0, z - 2.25), sheet, name="sheet2")
            # wide bell collar
            r.box((3.0, tt - 1.0, z - 3.75), (13.0, tt + 0.75, z + 3.75), mat(["dye_slate.3", "dye_linen.3", "frost.2", "parch.5"],
                  tips("dye_linen.2", 2, k.SIDES), rime("parch.5", k.SIDES)), name="collar")
            # frozen hymnal in the left hand (open on the cast)
            hx, hy2, hz = pts["hand_l"]
            book = mat(["dye_indigo.0", "dye_indigo.1", "gold.2", "gold.3"])
            if fr == "atk":
                r.box((hx - 2.5, hy2 + 1.0, hz - 1.5), (hx + 0.5, hy2 + 1.75, hz + 1.5), sheet, name="bookopen")
            else:
                r.box((hx - 0.75, hy2 - 2.0, hz - 2.0), (hx + 0.75, hy2 + 1.5, hz + 1.0), book, name="book")
                r.box((hx - 0.5, hy2 - 1.75, hz - 2.25), (hx + 0.5, hy2 + 1.25, hz - 2.0), flat("parch.4"), name="pages")
            # ice shards ring the head on the cast
            if fr == "atk":
                for i, (x, y, zz) in enumerate(((3.0, tt + 9.0, z), (13.0, tt + 9.0, z), (8.0, tt + 12.0, z + 1.0))):
                    ice_spike(r, (x, y, zz), 2.5, 1.0, 22.5 * (i - 1), "z", f"castice{i}")
        k.biped(r, S, pose, P, head=head, over=over)
    return r


# =========================================================================================== frostbitten pilgrim
def pilgrim(mob, note):
    """Frostbitten pilgrim: bent under a snow-capped bedroll, a fur-rimmed hood frozen stiff onto the head, a grey-blue
    frostbitten face with an icicled beard, a quilted travel coat, the field pilgrims' wildflower token at the neck,
    a tall crooked staff with a small bronze bell. Frames: rest, a/b shuffle on the staff, atk overhead staff blow."""
    r = Rig(mob, note, tex=256, feet=-9.0)
    coat = mat(["leather.0", "leather.1", "leather.2", "leather.3"], hbands("leather.1", 3, 1, k.SIDES), rime("frost.2", k.SIDES), tips("leather.0", 2, k.SIDES))
    quilt = mat(INDIGO, hbands("dye_indigo.1", 2, 0, k.SIDES), rime("frost.1", k.SIDES))
    wrap = mat(GREY, wraps("hair_grey.1", 3, k.SIDES))
    boots = mat(["leather.0", "leather.0", "leather.1", "leather.2"], rime("frost.2", k.SIDES))
    furrim = mat(["dye_linen.1", "dye_linen.2", "dye_linen.3", "frost.2"], tips("dye_linen.1", 1, k.SIDES), streaks("dye_linen.1", 2, k.SIDES, start=1))
    S = {"foot": (2.5, 1.5, 3.75), "shin": 5.5, "shin_w": 2.5, "thigh": 5.5, "thigh_w": 3.0, "leg_gap": 2.0, "pelvis": (7.5, 2.5, 5.0),
         "torso": (8.0, 7.5, 5.0), "waist": 7.0, "upper": 5.0, "upper_w": 2.75, "fore": 5.0, "fore_w": 2.5, "hand": (2.25, 2.25, 2.25),
         "neck": 1.0, "neck_w": 3.0, "neck_ang": -45, "neck_z": -0.75}
    P = {"thigh": quilt, "shin": wrap, "foot": boots, "pelvis": coat, "waist": coat, "torso": coat, "upper": coat, "fore": coat,
         "hand": mat(["leather.0", "leather.1", "leather.2", "leather.2"]), "neck": furrim, "shoulder": coat}
    poses = {"main": {"leg_l": (0, -22.5), "leg_r": (22.5, 0), "lean": -22.5, "head": (22.5, 0), "arm_l": (22.5, 45), "arm_r": (45, 67.5)},
             "a": {"leg_l": (22.5, 0), "leg_r": (-22.5, -22.5), "lean": -22.5, "head": (22.5, 0), "arm_l": (0, 22.5), "arm_r": (67.5, 67.5)},
             "b": {"leg_l": (-22.5, -22.5), "leg_r": (22.5, 0), "lean": -22.5, "head": (22.5, 0), "arm_l": (45, 45), "arm_r": (45, 45)},
             "atk": {"leg_l": (45, 0), "leg_r": (-22.5, -22.5), "lean": 0, "head": (0, 0), "arm_l": (22.5, 45), "arm_r": (157.5, 157.5)}}

    def head(r, pts):
        nx, ny, nz = pts["neck"]
        cy, cz = ny + 3.0, nz - 0.75
        face = decal(["......", ".KE.EK", "......", "..NN..", "......"], {"K": "dye_slate.0", "E": "ink.1", "N": "dye_slate.1"}, "north", top=1)
        r.box((5.25, cy - 3.0, cz - 3.0), (10.75, cy + 2.75, cz + 2.75), mat(["dye_slate.1", "dye_slate.2", "dye_slate.3", "frost.1"], face), name="face")
        # frosted beard with icicles
        r.box((5.5, cy - 5.5, cz - 3.5), (10.5, cy - 1.25, cz - 1.0), mat(["dye_linen.2", "dye_linen.3", "frost.1", "frost.2"],
              tips("frost.2", 1, k.SIDES)), name="beard")
        for i, x in enumerate((6.25, 8.0, 9.5)):
            icicle(r, (x, cy - 5.5, cz - 3.0), 1.5 + (i % 2), 0.6, name=f"beardice{i}")
        # stiff frozen hood with a fur rim, snow on its crown
        r.box((4.25, cy - 3.5, cz - 2.75), (11.75, cy + 3.75, cz + 4.0), mat(["leather.0", "leather.1", "leather.2", "leather.3"],
              rime("frost.2", k.SIDES, 1)), faces=("up", "south", "east", "west", "down"), name="hood")
        r.box((3.75, cy + 2.75, cz - 3.75), (12.25, cy + 4.25, cz - 2.5), furrim, name="rimtop")
        r.box((3.75, cy - 3.75, cz - 3.75), (5.0, cy + 2.75, cz - 2.5), furrim, name="riml")
        r.box((11.0, cy - 3.75, cz - 3.75), (12.25, cy + 2.75, cz - 2.5), furrim, name="rimr")
        r.box((5.0, cy + 3.75, cz - 1.5), (11.0, cy + 4.75, cz + 3.0), mat(SNOW), name="hoodsnow")

    for fr, pose in poses.items():
        r.frame(fr)

        def under(r, pts):
            hy, z = pts["hip"][1], pts["hip"][2]
            for i, (x0, x1, z0, z1, ln) in enumerate(((4.0, 12.0, z - 3.0, z - 2.25, 5.0), (4.0, 12.0, z + 2.25, z + 3.0, 5.5),
                                                     (3.5, 4.25, z - 2.5, z + 2.5, 4.5), (11.75, 12.5, z - 2.5, z + 2.5, 4.5))):
                r.box((x0, hy - ln, z0), (x1, hy + 1.0, z1), coat, name=f"coattail{i}")
            r.box((3.75, hy + 0.5, z - 2.75), (12.25, hy + 1.75, z + 2.75), mat(["leather.0", "leather.1", "bronze.1", "bronze.2"]), name="belt")

        def over(r, pts, fr=fr):
            with r.lean(pts["hip"], pose["lean"]):
                tt = pts["torso_top"]
                z = pts["hip"][2]
                # bedroll pack with snow on top
                r.box((4.0, tt - 6.0, z + 2.5), (12.0, tt - 1.0, z + 6.0), mat(["dye_moss.0", "dye_moss.1", "dye_moss.2", "dye_moss.3"],
                      vbands("dye_moss.0", 3, 0, k.SIDES)), name="pack")
                r.box((3.0, tt - 0.5, z + 2.5), (13.0, tt + 2.0, z + 5.5), mat(["wood.1", "dye_ochre.1", "dye_ochre.2", "dye_ochre.3"],
                      vbands("leather.1", 4, 1, k.SIDES)), name="bedroll")
                r.box((3.5, tt + 2.0, z + 3.0), (12.5, tt + 3.0, z + 5.0), mat(SNOW), name="packsnow")
                # wildflower token at the neck: the one warm colour
                r.box((7.5, tt - 2.5, z - 2.75), (8.5, tt - 1.5, z - 2.5), lit_flat("cloth.2", "cloth.3"), name="token")
                r.box((7.75, tt - 1.5, z - 2.75), (8.25, tt - 0.5, z - 2.6), flat("dye_moss.2"), name="tokenstem")
            # staff: tall, crooked at the top, a small bronze bell hung on the hook
            hx, hy, hz = pts["hand_r"]
            if fr == "atk":
                top = r.seg((hx, hy, hz), 135, 9.0, 1.0, 1.0, mat(["wood.0", "wood.1", "wood.2", "wood.3"]), name="staff")
                r.seg((hx, hy, hz), -45, 4.0, 1.0, 1.0, mat(["wood.0", "wood.1", "wood.2", "wood.3"]), name="staffb")
                hook = r.seg(top, 90, 2.0, 1.0, 1.0, mat(["wood.0", "wood.1", "wood.2", "wood.3"]), name="hook")
            else:
                top = r.seg((hx, hy, hz), 180, 9.0, 1.0, 1.0, mat(["wood.0", "wood.1", "wood.2", "wood.3"]), name="staff")
                bot = (hx, max(0.0, hy - hy), hz)
                r.box((hx - 0.5, 0.0, hz - 0.5), (hx + 0.5, hy, hz + 0.5), mat(["wood.0", "wood.1", "wood.2", "wood.3"]), name="staffb")
                hook = r.seg(top, 112.5, 2.25, 1.0, 1.0, mat(["wood.0", "wood.1", "wood.2", "wood.3"]), name="hook")
            r.box((hook[0] - 0.75, hook[1] - 2.5, hook[2] - 0.75), (hook[0] + 0.75, hook[1] - 0.5, hook[2] + 0.75),
                  mat(["bronze.0", "bronze.1", "bronze.2", "bronze.3"]), name="bell")
        k.biped(r, S, pose, P, head=head, under=under, over=over)
    return r


# =========================================================================================== rime wing
def rime_wing(mob, note):
    """Blizzard wraith bird: a solid body wrapped in a mantle of frost feathers, a bird skull head with a long bone
    beak and glowing sockets, broad layered wings whose feather tips end in icicles, a fanned tail, dangling talons.
    Frames: up / down wing beat (flight), atk swoop (wings swept back, talons thrown forward)."""
    r = Rig(mob, note, tex=256)
    feather = mat(["dye_indigo.0", "dye_indigo.1", "dye_slate.2", "dye_slate.3"], hbands("dye_slate.1", 2, 0, k.SIDES), tips("frost.1", 2, k.SIDES))
    mantle = mat(["dye_slate.1", "dye_slate.2", "dye_slate.3", "frost.1"], tips("frost.2", 1, k.SIDES, rows=1), streaks("dye_slate.1", 2, k.SIDES, start=1))
    bone = mat(["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"])
    for fr, (wa, wb, talon) in (("up", (135, 157.5, 0)), ("down", (67.5, 45, 0)), ("atk", (112.5, 135, 1))):
        r.frame(fr)
        # body + feather mantle
        r.box((4.75, 4.5, 2.5), (11.25, 10.5, 13.0), feather, name="body")
        r.box((3.75, 6.0, 0.5), (12.25, 12.0, 7.5), mantle, name="mantle")
        r.box((5.0, 3.25, 2.5), (11.0, 5.0, 10.5), mat(["dye_slate.2", "dye_slate.3", "frost.1", "frost.2"]), name="breast")
        # frost ruff around the skull: shaggy collar of icy feathers (gives the front view its mass)
        r.box((4.25, 5.0, -1.0), (11.75, 12.5, 2.0), mantle, name="ruff")
        for i, (x, ln) in enumerate(((4.75, 3.0), (6.75, 4.0), (8.75, 4.0), (10.75, 3.0))):
            r.box((x - 0.5, 5.25 - ln, -0.75), (x + 1.0, 5.25, 1.25), mantle, name=f"ruffl{i}")
        for i, x in enumerate((5.25, 10.75)):
            icicle(r, (x, 2.25, 0.25), 2.0, 0.6, name=f"ruffic{i}")
        # skull head with long beak
        sk = decal(["......", ".KK.KK", ".KE.EK", "......"], {"K": "ink.1", "E": "cyan.5"}, "north", top=0)
        r.box((5.5, 7.5, -2.5), (10.5, 12.0, 2.0), mat(["dye_linen.1", "dye_linen.2", "dye_linen.3", "parch.5"], sk), name="skull")
        for i, x in enumerate((6.25, 8.75)):
            r.box((x, 10.0, -2.75), (x + 1.0, 10.75, -2.5), flat("cyan.5"), name=f"glow{i}", glow=12)
        r.box((6.75, 8.0, -7.0), (9.25, 10.0, -2.5), bone, name="beak")
        r.box((7.25, 7.25, -8.5), (8.75, 9.25, -7.0), lit_flat("dye_linen.1", "parch.5"), axis="x", ang=-22.5, name="beaktip")
        r.box((7.0, 7.25, -6.0), (9.0, 8.0, -2.5), mat(["dye_linen.0", "dye_linen.1", "dye_linen.2", "dye_linen.3"]), name="lowerbeak")
        r.box((5.25, 11.0, -1.0), (10.75, 13.0, 3.0), mantle, name="crest")
        # wings: inner and outer panel, icicle feather tips
        for s in (-1, 1):
            sh = (8 + s * 5.5, 9.0, 6.0)
            el = r.seg(sh, wa * s, 9.0, 2.5, 9.0, feather, plane="xy", name=f"wingin{s}", ext=0.3)
            r.seg((sh[0], sh[1], sh[2] - 1.5), wa * s, 6.5, 3.5, 5.0, mantle, plane="xy", name=f"covert{s}", ext=0.3)
            tip = r.seg(el, wb * s, 9.0, 1.75, 7.0, mantle, plane="xy", name=f"wingout{s}", ext=0.3)
            for j, dz in enumerate((-2.0, 0.0, 2.0)):
                icicle(r, (tip[0], tip[1], tip[2] + dz + 0.5), 3.0, 0.75, name=f"wtip{s}{j}", ang=wb * s, plane="xy")
            if fr == "atk":
                pass
        # fanned tail
        for i, ang in enumerate((-22.5, 0, 22.5)):
            with r.lean((8, 7.5, 12.5), ang, "y"):
                r.box((7.0, 7.0, 12.5), (9.0, 8.0, 19.0), feather, name=f"tail{i}")
        # talons: dangling, thrown forward on the swoop
        for s in (-1, 1):
            p = (8 + s * 1.75, 5.0, 8.0)
            a1 = 45 if talon else -22.5
            end = r.seg(p, a1, 3.5, 1.0, 1.0, mat(["ink.3", "ink.4", "dye_slate.1", "dye_slate.2"]), name=f"leg{s}")
            for j, dx in enumerate((-0.6, 0.6)):
                r.seg((end[0] + dx, end[1], end[2]), a1 + 45, 1.75, 0.5, 0.5, lit_flat("ink.2", "dye_linen.2"), name=f"talon{s}{j}")
    return r


# humanoid mass pass (docs/modules/mob_remake.md §7): mob -> (width x, depth z, content height factor)
HUMANOID_MASS = {
    "hushed_knight": (1.3, 1.25, 1.08),
    "hushed_captain": (1.28, 1.22, 1.05),
    "frozen_chorister": (1.25, 1.2, 1.0),
    "frostbitten_pilgrim": (1.3, 1.25, 1.06),
}
k.mb.MASS.update({f"{m}_rm": v[:2] for m, v in HUMANOID_MASS.items()})


# =========================================================================================== registry
def builds():
    W = {"shadow": 0.4, "walk": ["a", "main", "b", "main"]}
    return [
        (frost_wolf("frost_wolf", WOLF, "frost wolf: high shaggy shoulders, icicle ridge, frozen-breath muzzle"), dict(W)),
        (frost_wolf("frost_wolf_black", WOLF_BLACK, "black frost wolf: black coat, gold eyes"), dict(W)),
        (frost_wolf("pack_alpha", WOLF_ALPHA, "pack alpha: big ruff, ice-tooth necklace, scar, missing ear"), dict(W)),
        (knight("hushed_knight", KNIGHT, "hushed knight: frosted plate, stitched bell helm, scratched tabard, long sword"),
         {"shadow": 0.45}),
        (knight("hushed_captain", CAPTAIN, "hushed captain: cape, frozen plume crest, gold trim"),
         {"shadow": 0.45, "plate_lift": 0.35}),
        (knight("silent_king_orvin", ORVIN, "silent king orvin: fur mantle, ice crown helm, ice throne back, glacier "
                "greatsword"), {"shadow": 0.6, "plate_lift": 0.6, "walk": ["a", "main", "b", "main"]}),
        (snow_stalker("snow_stalker", STALKER, "snow stalker: knuckle-walking beast, backward feet, snow drift back, "
                      "skull mask"), {"shadow": 0.6, "walk": ["a", "main", "b", "main"]}),
        (snow_stalker("snow_stalker_elder", STALKER_ELDER, "elder stalker: yellowed fur, gold-mended cracked mask"),
         {"shadow": 0.6, "walk": ["a", "main", "b", "main"]}),
        (chorister("frozen_chorister", "frozen chorister: indigo robe, surplice, bell collar, mouth frozen open with "
                   "icicles, hymnal"), {"shadow": 0.45}),
        (goat("frosthorn_goat", GOAT, "frosthorn goat: shaggy skirt coat, curling ice horns with icicles"),
         {"shadow": 0.45, "vanilla_horns": False}),
        (goat("frosthorn_goat_screamer", GOAT_SCREAMER, "screamer goat: dark coat, jaw frozen open, gold ear tag"),
         {"shadow": 0.45, "vanilla_horns": False}),
        (goat("rare_old_horn", OLD_HORN, "old horn: white elder goat spirit, one great horn with a banner, sapling"),
         {"shadow": 0.5, "vanilla_horns": False}),
        (rime_wing("rime_wing", "rime wing: frost-feather bird wraith, skull beak, icicle wingtips"),
         {"shadow": 0.0, "pitch": True, "y": 0.25, "walk": ["up", "down"], "attack": "atk", "death": "fade"}),
        (pilgrim("frostbitten_pilgrim", "frostbitten pilgrim: frozen fur hood, icicle beard, bedroll, bell staff, "
                 "wildflower token"), {"shadow": 0.45}),
    ]


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-preview", action="store_true")
    ap.add_argument("--content", action="store_true")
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
        print(k.sheet(rigs, PREV / "tundra_frames.png"))
    return 0


if __name__ == "__main__":
    sys.exit(main())
