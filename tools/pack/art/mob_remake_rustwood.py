#!/usr/bin/env python3
"""Remade mob bodies of the Rustwood (docs/modules/mob_remake.md §3.2, §6).

One complete standalone model per mob (head / face, body, limbs, weapon or tool) drawn with mob_remake_kit_fr;
variants reuse the base builder with another palette. Material language (mob_bodies.md §3.1 band R): rust, copper
in four stages (bronze -> weathered -> verdigris), dark iron, dark oak, amber bulb eyes, gears / rivets / pistons.

    python3 tools/pack/art/mob_remake_rustwood.py [--only id ...] [--no-content] [--cell 300]

Writes resourcepack/models/mob_body/<id>_body{,_a,_b,_atk}.json (+ spin parts), textures, the declaration
resourcepack/items/mob_remake_rustwood.yml and resourcepack/build/previews/mob_remake/zoom_rustwood.png.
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
                               solid, vstripes, weave)

RP = ROOT / "resourcepack"
DECL = RP / "items" / "mob_remake_rustwood.yml"
PREV = RP / "build" / "previews" / "mob_remake"
MOBS = ROOT / "plugin" / "src" / "main" / "resources" / "content" / "mobs"
HEADER = """Remade Rustwood mob bodies (tools/pack/art/mob_remake_rustwood.py, docs/modules/mob_remake.md).
One complete model per mob: head, body, limbs and weapon in every frame. Generated - edit the script."""

WALK = ("main", "a", "b", "atk")
S4 = ("north", "south", "east", "west")
RUST = ramp("rust", 0, 1, 2, 3)
IRON = ramp("steel", 0, 1, 2, 3)
DIRON = ["ink.2", "steel.0", "steel.1", "steel.2"]
COPPER = ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
VERD = ["cyan.0", "cyan.1", "cyan.2", "dye_moss.3"]
OAK = ["wood.0", "wood.1", "wood.2", "wood.3"]
AMBER = ["legendary.1", "legendary.2", "legendary.3"]


def rusty(base, every=5):
    """Metal with regular rust runs: an orange streak below every ``every``-th column."""
    return lay(on(S4, lambda x, y, w, h: "rust.2" if (x % every == 2 and y > h // 3 and y < h - 1) else None),
               on(S4, lambda x, y, w, h: "rust.1" if (x % every == 2 and y == h // 3) else None))


def plate(r_, seam=None):
    return mat(r_, lay(rivets(seam or r_[-1], 3, 4, 1, 1), hstripes(r_[1], 4)))


# ============================================================================================ rust_golem
def rust_golem(ident="rust_golem"):
    """Sawmill engine that stood up (final size via part scale): riveted boiler torso with a glowing firebox,
    chimney head whose furnace slot is its eye, circular-saw right arm, clamp left arm, piston legs, steam pipes."""
    r = Rig(f"{ident}_body", f"{ident}: sawmill engine on piston legs, boiler torso, chimney head eye, saw arm, clamp arm", tex=128)
    boil = mat(RUST, lay(on(S4, lambda x, y, w, h: "bronze.2" if y in (1, h - 3) else None), rusty(RUST),
                         rivets("bronze.3", 3, 20, 1, 1)))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        for side, x0, ph in (("l", 3.5, 1), ("r", 9.0, -1)):
            with r.rot("x", sw * ph, (x0 + 1.75, 12, 8)):
                r.box((x0, 7, 6.2), (x0 + 3.5, 12.5, 9.8), plate(DIRON), name=f"cyl_{side}")
                r.box((x0 + 0.9, 2, 7.1), (x0 + 2.6, 7.2, 8.9), mat(IRON, vstripes(IRON[3], 2)), name=f"rod_{side}")
                r.box((x0 - 0.6, 0, 5.0), (x0 + 4.1, 2.2, 10.5), plate(RUST, "steel.3"), name=f"foot_{side}")
        with r.rot("x", -22.5 if atk else 0, (8, 12, 8)):
            r.box((3.0, 11, 4.2), (13.0, 22, 11.8), boil, name="boiler")
            with r.rot("y", 45, (8, 16.5, 8)):
                r.box((4.6, 11.5, 4.6), (11.4, 21.5, 11.4), mat(RUST, rusty(RUST, 4)), name="boiler_45")
            r.box((5.5, 13, 3.6), (10.5, 17, 4.3), mat(DIRON, edge("bronze.2")), name="firebox")
            r.box((6.3, 13.8, 3.4), (9.7, 16.2, 3.7), mat(AMBER, vstripes("rust.0", 2)), name="fire", glow=12)
            r.box((2.6, 21.5, 3.8), (13.4, 23, 12.2), mat(COPPER, rivets("legendary.3", 2, 9)), name="lid")
            # steam pipes up the back
            for i, x in enumerate((5.0, 10.0)):
                r.box((x, 13, 11.8), (x + 1.4, 25, 13.2), mat(COPPER), name=f"pipe{i}")
            # chimney head with a furnace slot eye
            with r.rot("x", 22.5 if atk else 0, (8, 23, 8)):
                eye = rows({"_": {"e": "legendary.3", "d": "ink.1"}, "rows": ["dddd", "eeee"], "y": 2})
                r.box((5.5, 23, 5.5), (10.5, 29, 10.5), mat(DIRON, lay(eye, rusty(DIRON, 3))), name="chimney")
                r.box((6.0, 25.2, 5.3), (10.0, 26.0, 5.5), solid("legendary.3"), name="eye_glow", glow=15)
                r.box((5.0, 28.5, 5.0), (11.0, 30, 11.0), mat(COPPER), name="chimney_cap")
                r.box((6.2, 30, 6.2), (9.8, 30.5, 9.8), solid("ink.0"), name="flue")
            # left clamp arm
            def clamp(r_, cx, y, cz):
                for j, dz in enumerate((-1.6, 1.0)):
                    r_.box((cx - 0.6, y - 4, cz + dz), (cx + 0.6, y, cz + dz + 0.7), mat(IRON), name=f"jaw{j}")
                r_.box((cx - 0.8, y - 4.6, cz - 1.8), (cx + 0.8, y - 4.0, cz - 0.6), mat(IRON), name="jaw_tip")
            arm(r, 0.6, 3.0, 6.6, 9.4, 22, 16.5, 12, -sw if not atk else 22.5, 22.5, plate(DIRON), mat(RUST, rusty(RUST, 3)),
                mat(DIRON), 1.6, name="arm_l", hold=clamp)
            # right saw arm
            def saw(r_, cx, y, cz):
                k.disc(r_, (cx + 0.8, y - 3.5, cz), 4.6, 0.6, mat(IRON, edge(IRON[3])), axis="x", name="saw", teeth=16,
                       tooth=mat(IRON[1:]), tooth_len=1.0, tooth_w=0.8, hub=mat(COPPER), hub_r=1.0)
            arm(r, 13.0, 15.4, 6.6, 9.4, 22, 16.5, 12, 112.5 if atk else sw, 0 if atk else 22.5, plate(DIRON),
                mat(RUST, rusty(RUST, 3)), mat(DIRON), 1.6, name="arm_r", hold=saw)
    k.ground(r)
    return r


# ============================================================================================ cog_spider
def cog_spider(ident="cog_spider"):
    """Clockwork spider: body is a flat copper gear (16 teeth) with a smaller gear stacked on its hub, six crank
    legs on axles, a head box with four amber eyes and two forward pincers. Pounce: pincers up, body raised."""
    r = Rig(f"{ident}_body", f"{ident}: gear-disc body, stacked hub gear, six crank legs, pincer forelimbs, four amber eyes", tex=128)
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        lift = 1.5 if atk else 0
        with r.move((0, lift, 0)):
            k.disc(r, (8, 7.5, 9), 6.4, 2.4, mat(COPPER, lay(rivets("legendary.3", 3, 3), hstripes("bronze.1", 3))), axis="y",
                   name="gear", teeth=16, tooth=mat(COPPER[:3]), tooth_len=1.2, tooth_w=1.1)
            k.disc(r, (8, 9.6, 9), 3.2, 1.6, mat(VERD), axis="y", name="hub_gear", teeth=8, tooth=mat(VERD[:3]),
                   tooth_len=0.9, tooth_w=0.9, phase=22.5 if fr == "a" else 0)
            r.box((7.2, 10.4, 8.2), (8.8, 11.4, 9.8), mat(IRON), name="spindle")
            r.box((2.0, 6.4, 8.4), (14.0, 7.2, 9.6), mat(IRON), name="axle0")
            r.box((2.6, 6.4, 5.4), (13.4, 7.2, 6.4), mat(IRON), name="axle1")
            r.box((2.6, 6.4, 11.8), (13.4, 7.2, 12.8), mat(IRON), name="axle2")
            # head with four amber eyes
            eyes = rows({"_": {"e": "legendary.3", "d": "ink.1"}, "rows": ["e..e", ".ee."], "y": 0})
            r.box((5.5, 6.0, 0.5), (10.5, 9.6, 3.6), mat(DIRON, eyes), name="head")
            for i, (x, y) in enumerate(((6.0, 8.6), (9.4, 8.6), (6.9, 7.6), (8.5, 7.6))):
                r.box((x, y, 0.3), (x + 0.7, y + 0.6, 0.5), solid("legendary.3"), name=f"eye{i}", glow=15)
            # pincers
            for side, x in (("l", 5.0), ("r", 10.0)):
                with r.rot("x", -45 if atk else 0, (x + 0.5, 7, 1)):
                    r.box((x, 6.4, -3.5), (x + 1.0, 7.4, 1.0), mat(IRON), name=f"pincer_arm_{side}")
                    r.box((x - 0.4, 6.2, -6.5), (x + 1.4, 7.6, -3.5), mat(COPPER), name=f"pincer_{side}")
                    r.box((x + (0.9 if side == "l" else -0.9), 6.4, -6.5), (x + (1.9 if side == "l" else 0.1), 7.4, -5.2),
                          mat(IRON), name=f"pincer_tip_{side}")
            # six legs (tripod gait)
            legs = [((13.4, 7, 5.9), 45, 1), ((14.0, 7, 9.0), 0, -1), ((13.4, 7, 12.3), -45, 1),
                    ((2.6, 7, 5.9), 135, -1), ((2.0, 7, 9.0), 180, 1), ((2.6, 7, 12.3), 225, -1)]
            for i, (root, yaw, ph) in enumerate(legs):
                k.spider_leg(r, root, yaw + sw * ph, 4.5, 7 + lift, mat(DIRON), mat(IRON, vstripes(IRON[3], 2)),
                             knee=mat(COPPER), w=1.1, name=f"leg{i}", lift=0.6)
    k.ground(r)
    return r


# ============================================================================================ rust_ooze
OOZE = {"shell": ["rust.0@215", "rust.1@205", "rust.2@195", "rust.3@185"], "puddle": ["rust.0@210", "rust.1@200", "rust.2@190"],
        "metal": IRON, "gear": COPPER, "eye": "legendary.3", "mouth": "rust.0"}
VERDIGRIS = {"shell": ["cyan.0@215", "cyan.1@205", "cyan.2@195", "cyan.3@185"], "puddle": ["cyan.0@210", "cyan.1@200", "cyan.2@190"],
             "metal": COPPER, "gear": VERD, "eye": "cyan.5", "mouth": "cyan.0"}


def rust_ooze(ident="rust_ooze", c=OOZE):
    """Sagging rust-water blob (§7 polish): a low octagonal dome slumped forward over a wide puddle, a smaller head
    lobe sliding off its front-left with two hex-nut eyes, three base lobes oozing out at the sides, runnels down the
    flanks; nails, a screw and a gear float inside. Attack: the head lobe rears up and lunges forward as a gaping wave
    (nails bared like teeth) while the back sinks."""
    r = Rig(f"{ident}_body", f"{ident}: sagging rust-water blob, head lobe with hex-nut eyes, base lobes, floating junk", tex=256)
    sh = lambda f, x, y, w, h: (c["shell"][3] if f == "up" and (x + y) % 3 else c["shell"][2] if f == "up" else  # noqa: E731
                                c["shell"][0] if f == "down" else c["shell"][3] if (x * 3 + y) % 7 == 0 else c["shell"][2])
    sh_dark = mat(c["shell"][:3])

    def lump(cx, cy, cz, R, th, name, paint=sh):
        k.disc(r, (cx, cy, cz), R, th, paint, axis="y", name=name)

    for fr in ("main", "atk"):
        r.frame(fr)
        atk = fr == "atk"
        lump(8, 0.3, 8.5, 11.5, 0.6, "puddle", mat(c["puddle"]))
        # dome (slumped forward: upper layers drift to -z)
        dome = [(1.6, 3.2, 9.6, 0.0), (4.4, 2.6, 8.8, -0.4), (6.6, 2.0, 7.6, -0.9), (8.4, 1.8, 6.0, -1.3), (9.8, 1.2, 4.0, -1.6)]
        if atk:  # back sinks and spreads, the mass pours forward into the wave
            dome = [(1.4, 2.8, 10.2, -0.5), (3.8, 2.2, 9.0, -1.2), (5.6, 1.6, 7.4, -1.8), (7.0, 1.4, 5.4, -2.2)]
        for i, (y, th, R, dz) in enumerate(dome):
            lump(8, y, 8.5 + dz, R, th, f"dome{i}")
        # base lobes oozing out
        for i, (x, z, R, th) in enumerate(((1.6, 11.0, 3.6, 2.4), (14.6, 6.0, 3.2, 2.0), (10.5, 16.0, 2.8, 1.6))):
            lump(x, th / 2 + 0.6, z, R, th, f"lobe{i}", sh_dark)
        # runnels down the flanks
        for i, (x, z, hgt) in enumerate(((2.0, 6.0, 4.5), (14.0, 10.0, 5.0), (5.5, 2.6, 3.0), (11.0, 2.4, 3.6), (8.0, 15.4, 3.2))):
            r.box((x - 0.6, 0.6, z - 0.6), (x + 0.6, 0.6 + hgt, z + 0.6), mat(c["shell"][1:]), name=f"drip{i}")
        # head lobe: rests on the front-left of the dome / rears up and forward on the attack
        if atk:
            hx, hy, hz = 7.6, 11.5, 2.0
            with r.rot("x", -22.5, (8, 7, 4)):
                lump(8, 8.6, 4.2, 6.0, 2.4, "wave0")
                lump(hx, hy - 1.2, hz + 0.6, 5.2, 2.2, "wave1")
                lump(hx, hy + 0.8, hz, 4.2, 1.8, "wave2")
                lump(hx + 0.4, hy + 2.4, hz + 0.6, 2.6, 1.4, "wave3")
                # gaping mouth with nail teeth
                r.box((5.0, hy - 3.6, hz - 3.4), (10.2, hy - 0.4, hz - 2.6), solid(c["mouth"]), name="maw")
                for j, x in enumerate((5.4, 6.8, 8.2, 9.4)):
                    r.box((x, hy - 1.4, hz - 3.6), (x + 0.5, hy - 0.2, hz - 3.0), mat(c["metal"]), name=f"tooth_up{j}")
                    r.box((x + 0.3, hy - 3.8, hz - 3.6), (x + 0.8, hy - 2.6, hz - 3.0), mat(c["metal"]), name=f"tooth_lo{j}")
                ey, ez = hy + 1.2, hz - 3.2
                for side, x in (("l", 4.6), ("r", 8.8)):
                    r.box((x, ey, ez), (x + 2.2, ey + 2.2, ez + 0.9), mat(c["metal"], rows({"_": {"d": "ink.1"}, "rows": ["d.", ".."], "y": 0})),
                          name=f"nut_{side}")
                    r.box((x + 0.6, ey + 0.6, ez - 0.2), (x + 1.6, ey + 1.6, ez), solid(c["eye"]), name=f"eye_{side}", glow=12)
        else:
            hx, hy, hz = 6.6, 10.2, 4.2
            lump(hx, hy, hz, 5.0, 2.2, "head0")
            lump(hx + 0.3, hy + 1.6, hz + 0.3, 3.4, 1.4, "head1")
            lump(hx + 0.6, hy + 2.7, hz + 0.8, 1.8, 1.0, "head2")
            ey, ez = hy - 0.2, hz - 3.6
            for side, x in (("l", 3.8), ("r", 7.4)):
                r.box((x, ey, ez), (x + 2.0, ey + 2.0, ez + 0.9), mat(c["metal"], rows({"_": {"d": "ink.1"}, "rows": ["d.", ".."], "y": 0})),
                      name=f"nut_{side}")
                r.box((x + 0.55, ey + 0.55, ez - 0.2), (x + 1.45, ey + 1.45, ez), solid(c["eye"]), name=f"eye_{side}", glow=10)
            r.box((5.0, 5.0, 2.0), (10.0, 5.8, 2.6), solid(c["mouth"]), name="mouth")
            r.box((5.6, 4.4, 2.2), (9.4, 5.0, 2.8), solid(c["mouth"]), name="mouth_sag")
        # floating junk (opaque)
        for i, (x, y, z, ax, ang) in enumerate(((5, 3.5, 9, "z", 45), (10.5, 5, 8, "x", 22.5), (7.5, 7, 11, "z", -22.5))):
            with r.rot(ax, ang, (x, y, z)):
                r.box((x - 0.35, y - 2.5, z - 0.35), (x + 0.35, y + 2.5, z + 0.35), mat(c["metal"]), name=f"nail{i}")
                r.box((x - 0.9, y + 2.5, z - 0.9), (x + 0.9, y + 3.0, z + 0.9), mat(c["metal"]), name=f"nailhead{i}")
        with r.rot("z", 22.5, (11, 3, 12)):
            r.box((10.6, 1.4, 11.6), (11.4, 4.6, 12.4), mat(c["metal"], hstripes(c["metal"][0], 2)), name="screw")
        k.disc(r, (9, 3.6, 10.5), 2.4, 0.8, mat(c["gear"]), axis="z", name="gear", teeth=8, tooth=mat(c["gear"][:3]),
               tooth_len=0.7, tooth_w=0.7, phase=22.5)
    return r


# ============================================================================================ logger (+ veteran)
LOGGER = {"skin": ["skin_c.0", "skin_c.1", "skin_c.2", "skin_c.3"], "cap": ["rust.0", "rust.1", "rust.2", "rust.3"],
          "shirt": ["cloth.0", "cloth.1", "cloth.2", "cloth.3"], "check": "ink.3", "pants": ramp("dye_slate", 0, 1, 2, 3),
          "boot": ramp("leather", 0, 1, 2), "brace": ramp("leather", 0, 1, 2), "mask": DIRON, "glass": "legendary.3",
          "iron_arms": ("r",), "iron_leg": False, "badge": None, "scars": False}
VETERAN = dict(LOGGER, iron_arms=("r", "l"), iron_leg=True, badge=ramp("gold", 2, 3, 4), scars=True,
               shirt=["leather.0", "leather.1", "leather.2", "leather.3"])


def plaid(c):
    return mat(c["shirt"], lay(on(S4 + ("up",), lambda x, y, w, h: c["check"] if (x % 4 == 0 or y % 4 == 0) and (x + y) % 2 == 0 else None),
                               on(S4, lambda x, y, w, h: c["shirt"][3] if (x % 4 == 2 and y % 4 == 2) else None)))


def ironlimb():
    return mat(IRON, lay(rivets("steel.3", 2, 3, 0, 1), rusty(IRON, 3)))


def hatchet(r: Rig, cx, y, cz):
    r.box((cx - 0.5, y - 7, cz - 0.5), (cx + 0.5, y + 1.6, cz + 0.5), mat(OAK, hstripes("wood.0", 3)), name="h_haft")
    r.box((cx - 0.5, y - 8.6, cz - 3.4), (cx + 0.5, y - 5.6, cz + 0.6), mat(RUST, lay(edge("steel.2", ("east", "west"), top=False, bottom=False, sides=True))),
          name="h_head")


def rusted_logger(ident="rusted_logger", c=LOGGER):
    """Logger the rust got into: knit cap, iron gas mask with amber goggle lenses and a filter snout, plaid shirt,
    braces, a crosscut saw carried across the shoulders, the right arm (veteran: both arms and a leg) turned to
    riveted iron, hatchet in the iron fist. Attack: overhead hatchet chop."""
    r = Rig(f"{ident}_body", f"{ident}: rust-skinned logger, gas mask with amber lenses, crosscut saw yoke, iron arm, hatchet", tex=128)
    r.fit = 0.95
    skin = mat(c["skin"], on(S4, lambda x, y, w, h: "rust.1" if (x + 2 * y) % 7 == 0 else None))
    boot = mat(c["boot"], top=c["boot"][1])
    pants = mat(c["pants"], vstripes(c["pants"][1], 3))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        lthigh = ironlimb() if c["iron_leg"] else pants
        leg(r, 5.0, 7.6, 6.6, 9.4, 12.5, 6.5, sw if not atk else 22.5, -22.5 if sw < 0 else 0, lthigh,
            ironlimb() if c["iron_leg"] else pants, boot, name="leg_l")
        leg(r, 8.4, 11.0, 6.6, 9.4, 12.5, 6.5, -sw if not atk else -22.5, -22.5 if sw > 0 else 0, pants, pants, boot, name="leg_r")
        with r.rot("x", -22.5, (8, 12.5, 8)):  # shambling hunch
            r.box((4.8, 11.5, 6.2), (11.2, 14.5, 9.8), pants, name="hips")
            r.box((4.6, 14.5, 5.9), (11.4, 23, 10.1), plaid(c), name="shirt")
            for i, x in enumerate((5.4, 9.6)):
                r.box((x, 13.5, 5.6), (x + 1, 23.2, 10.4), mat(c["brace"]), name=f"brace{i}")
            if c["badge"]:
                r.box((5.2, 19.5, 5.4), (6.8, 21.0, 5.7), mat(c["badge"]), name="badge")
            if c["scars"]:
                for i, (x, y) in enumerate(((7.4, 16), (8.8, 18.5))):
                    r.box((x, y, 5.7), (x + 0.6, y + 3, 5.9), solid("rust.2"), name=f"scar{i}")
            # crosscut saw across the shoulders: blade with teeth below, wooden handles out both sides
            r.box((-3.0, 22.5, 10.2), (19.0, 25.0, 10.8), mat(RUST, lay(on(("north", "south"), lambda x, y, w, h:
                  "" if (y == h - 1 and x % 2 == 0) else None), rusty(RUST, 4))), name="saw_blade")
            for i, x in enumerate((-4.2, 18.4)):
                r.box((x, 22.0, 9.8), (x + 1.4, 26.0, 11.2), mat(OAK), name=f"saw_handle{i}")
            r.box((3.0, 22.0, 9.8), (13.0, 23.0, 11.4), mat(c["brace"]), name="saw_strap")
            with r.rot("x", 22.5 if not atk else 45, (8, 23, 8)):
                r.box((7.0, 22.5, 7.0), (9.0, 24, 9.0), skin, name="neck")
                r.box((5.0, 23.6, 5.0), (11.0, 29.4, 11.0), skin, name="head")
                r.box((4.6, 27.6, 4.6), (11.4, 30.6, 11.4), mat(c["cap"], vstripes(c["cap"][1], 2)), name="cap")
                r.box((4.4, 27.4, 4.4), (11.6, 28.4, 11.6), mat(c["cap"][1:]), name="cap_fold")
                r.box((7.2, 30.6, 7.2), (8.8, 31.6, 8.8), mat(c["cap"]), name="cap_bobble")
                # gas mask: plate over the face, goggle lenses, filter snout
                r.box((4.8, 23.4, 4.4), (11.2, 27.8, 6.0), mat(c["mask"], rivets("steel.3", 3, 3)), name="mask")
                for side, x in (("l", 5.4), ("r", 8.6)):
                    r.box((x, 25.6, 4.0), (x + 2.0, 27.4, 4.5), mat(["bronze.1", "bronze.2", "bronze.3"]), name=f"goggle_{side}")
                    r.box((x + 0.4, 25.9, 3.9), (x + 1.6, 27.1, 4.1), solid(c["glass"]), name=f"lens_{side}", glow=12)
                r.box((6.8, 23.2, 2.4), (9.2, 25.4, 4.4), mat(DIRON, hstripes("steel.2", 2)), name="filter")
                r.box((6.6, 23.0, 2.0), (9.4, 25.6, 2.6), mat(COPPER), name="filter_ring")
            la = ironlimb() if "l" in c["iron_arms"] else plaid(c)
            arm(r, 2.6, 4.6, 7, 9, 23, 18, 13.5, 22.5 if atk else -sw, 22.5, la, ironlimb() if "l" in c["iron_arms"] else skin,
                mat(IRON) if "l" in c["iron_arms"] else skin, 2.2, name="arm_l")
            arm(r, 11.4, 13.8, 6.8, 9.2, 23, 18, 13.5, 157.5 if atk else sw, 22.5 if atk else 22.5, ironlimb(), ironlimb(), mat(DIRON),
                2.6, name="arm_r", hold=hatchet)
    k.ground(r)
    return r


def logger_veteran():
    return rusted_logger("logger_veteran", VETERAN)


# ============================================================================================ clockwork_beetle
def clockwork_beetle(ident="clockwork_beetle"):
    """Clockwork scarab (final size via part scale): domed copper shell split in two wing cases, riveted thorax
    plate, clear head with mandibles, amber eyes and long antennae, six crank legs. The wind-up key is a separate
    spinning part. Attack: headbutt - head down, wing cases open on the gears inside."""
    r = Rig(f"{ident}_body", f"{ident}: domed copper scarab, split wing cases, mandibles, antennae, amber eyes", tex=128)
    shell = mat(COPPER, lay(on(("up",), lambda x, y, w, h: "bronze.1" if x == 0 else ("legendary.3" if x == 2 and y % 3 == 0 else None)),
                            on(S4, lambda x, y, w, h: VERD[1] if y == h - 1 else (VERD[2] if y == h - 2 and x % 2 else None))))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        r.box((4.5, 2.0, 3.0), (11.5, 4.0, 14.0), mat(DIRON), name="belly")
        if atk:  # gears exposed when the cases open
            k.disc(r, (8, 5.0, 9.5), 2.6, 1.0, mat(AMBER), axis="y", name="inner_gear", teeth=8, tooth=mat(COPPER[:3]),
                   tooth_len=0.8, tooth_w=0.8)
        for side, x0, x1, sg in (("l", 3.6, 8.0, 1), ("r", 8.0, 12.4, -1)):
            with r.rot("z", (22.5 * sg if atk else 0), (8, 7.5, 9)):
                r.box((x0, 3.0, 5.0), (x1, 7.5, 15.0), shell, name=f"case_{side}")
                r.box((x0 + 0.6 if sg > 0 else x0, 7.5, 6.0), (x1 if sg > 0 else x1 - 0.6, 8.4, 14.0), mat(COPPER), name=f"dome_{side}")
        r.box((4.6, 3.0, 2.4), (11.4, 6.6, 5.2), mat(DIRON, rivets("bronze.3", 2, 2)), name="thorax")
        with r.rot("x", 22.5 if atk else 0, (8, 4, 2.4)):
            eyes = rows({"_": {"e": "legendary.3"}, "rows": ["e..e"], "y": 1})
            r.box((5.6, 2.4, -0.6), (10.4, 5.6, 2.6), mat(DIRON, eyes), name="head")
            for side, x in (("l", 5.4), ("r", 10.0)):
                r.box((x, 4.0, -0.8), (x + 0.6, 4.6, -0.6), solid("legendary.3"), name=f"eye_{side}", glow=15)
                with r.rot("y", (22.5 if side == "l" else -22.5) * (2 if atk else 1), (x + 0.3, 3, -0.4)):
                    r.box((x - 0.2, 2.4, -3.2), (x + 0.8, 3.4, -0.4), mat(IRON), name=f"mandible_{side}")
                with r.rot("x", 45, (x + 0.3, 5.4, 0.2)):
                    r.box((x, 5.4, -0.1), (x + 0.6, 10.5, 0.5), mat(COPPER[:3]), name=f"antenna_{side}")
        legs = [((11.4, 3.2, 4.0), 45, 1), ((11.6, 3.2, 8.0), 0, -1), ((11.4, 3.2, 12.0), -45, 1),
                ((4.6, 3.2, 4.0), 135, -1), ((4.4, 3.2, 8.0), 180, 1), ((4.6, 3.2, 12.0), 225, -1)]
        for i, (root, yaw, ph) in enumerate(legs):
            k.spider_leg(r, root, yaw + sw * ph, 2.6, 3.2, mat(DIRON), mat(IRON), knee=mat(COPPER), w=0.8, name=f"leg{i}")
    k.ground(r)
    return r


def clockwork_beetle_key():
    """The wind-up key (separate part, spins about its shaft): shaft down into the shell, two-loop bow on top."""
    r = Rig("clockwork_beetle_body_key", "clockwork beetle: wind-up key (spin part)", tex=64)
    r.frame("main")
    r.box((7.4, 4, 7.4), (8.6, 9, 8.6), mat(IRON), name="shaft")
    r.box((7.0, 8.6, 7.0), (9.0, 9.4, 9.0), mat(COPPER), name="collar")
    for side, x0, x1 in (("l", 3.5, 7.6), ("r", 8.4, 12.5)):
        r.box((x0, 9.0, 7.5), (x1, 13.0, 8.5), mat(COPPER, on(("north", "south"), lambda x, y, w, h: "" if (0 < x < w - 1 and 0 < y < h - 1) else None)),
              name=f"bow_{side}")
    r.box((7.4, 9.0, 7.4), (8.6, 13.4, 8.6), mat(COPPER), name="bow_mid")
    return r


# ============================================================================================ cog_hound (+ soot)
HOUND = {"bone": IRON, "plate": RUST, "dark": DIRON, "eye": "legendary.3", "heart": AMBER, "tooth": ["steel.2", "steel.3", "parch.5"]}
SOOT = {"bone": ["ink.1", "ink.2", "ink.3", "ash.2"], "plate": ["ash.0", "ash.1", "ash.2", "ash.3"], "dark": ["ink.0", "ink.1", "ink.2", "ink.3"],
        "eye": "fire.1", "heart": ["fire.0", "fire.1", "fire.2"], "tooth": ["ash.2", "ash.3", "ash.4"]}


def cog_hound(ident="cog_hound", c=HOUND):
    """Clockwork hunting hound skeleton: long trap-jaw skull with zig-zag teeth and amber eye sockets, vertebra neck
    carried low, open rib hoops around a glowing gear heart, high haunches on piston legs, chain tail.
    Attack (bite rush): lunges, jaw hinged wide open."""
    r = Rig(f"{ident}_body", f"{ident}: clockwork hound skeleton, trap jaw, rib hoops round a gear heart, piston legs, chain tail", tex=128)
    bone = mat(c["bone"], rivets(c["bone"][3], 3, 3))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        legs = [(5.0, 6.8, 3.0, 4.8, 9, 4.5, 1, mat(c["plate"]), mat(c["bone"]), mat(c["dark"]), 0),
                (9.2, 11.0, 3.0, 4.8, 9, 4.5, -1, mat(c["plate"]), mat(c["bone"]), mat(c["dark"]), 0),
                (5.0, 7.0, 15.0, 17.0, 11, 5.5, -1, mat(c["plate"]), mat(c["bone"]), mat(c["dark"]), 22.5),
                (9.0, 11.0, 15.0, 17.0, 11, 5.5, 1, mat(c["plate"]), mat(c["bone"]), mat(c["dark"]), 22.5)]
        if atk:
            with r.rot("x", 45, (8, 9, 4)):
                k.quad_legs(r, legs[:2], 0, name="fleg")
            with r.rot("x", -22.5, (8, 11, 16)):
                k.quad_legs(r, legs[2:], 0, name="hleg")
        else:
            k.quad_legs(r, legs, sw)
        with r.move((0, -1 if atk else 0, -1.5 if atk else 0)):
            # spine, rib hoops, gear heart, pelvis
            r.box((7.2, 11.5, 2.0), (8.8, 13.0, 17.5), bone, name="spine")
            for i, z in enumerate((3.5, 5.8, 8.1, 10.4)):
                hgt = 5.5 - i * 0.8
                r.box((4.6, 11.8 - hgt, z), (5.6, 12.4, z + 1.2), mat(c["bone"]), name=f"rib{i}_l")
                r.box((10.4, 11.8 - hgt, z), (11.4, 12.4, z + 1.2), mat(c["bone"]), name=f"rib{i}_r")
                r.box((4.6, 11.6, z), (11.4, 12.6, z + 1.2), mat(c["bone"]), name=f"rib{i}_top")
                r.box((6.4, 11.8 - hgt - 0.6, z), (9.6, 11.8 - hgt + 0.4, z + 1.2), mat(c["dark"]), name=f"rib{i}_keel")
            k.disc(r, (8, 9.2, 7.0), 2.4, 1.4, mat(c["heart"]), axis="x", name="heart", teeth=8, tooth=mat(c["heart"]),
                   tooth_len=0.7, tooth_w=0.7, phase=22.5 if fr == "b" else 0)
            r.box((7.4, 8.6, 6.4), (8.6, 9.8, 7.6), solid(c["heart"][2]), name="heart_core", glow=15)
            r.box((4.8, 10.0, 13.5), (11.2, 13.4, 17.5), plate(c["plate"]), name="pelvis")
            r.box((4.4, 11.0, 2.0), (11.6, 13.6, 4.6), plate(c["plate"]), name="shoulder_plate")
            # chain tail
            for i in range(4):
                with r.rot("x", -22.5 - 22.5 * (i // 2), (8, 12.5, 17.5)):
                    r.box((7.4 + (i % 2) * 0.2, 12.0, 17.5 + i * 1.6), (8.6 - (i % 2) * 0.2, 13.0, 19.1 + i * 1.6),
                          mat(c["dark"], on(S4, lambda x, y, w, h: "" if (i % 2 and x == w // 2) else None)), name=f"tail{i}")
            # neck carried low, skull with trap jaw
            with r.rot("x", 22.5 if not atk else 0, (8, 12, 2.5)):
                for i in range(3):
                    r.box((7.0, 11.0 - i * 0.2, 1.4 - i * 1.6), (9.0, 12.8 - i * 0.2, 2.8 - i * 1.6), mat(c["bone"]), name=f"neck{i}")
                hz = -3.5
                sock = rows({"_": {"d": "ink.1", "e": c["eye"]}, "rows": ["dd..dd", "de..ed"], "y": 0})
                r.box((5.0, 9.6, hz - 4.5), (11.0, 13.4, hz + 0.5), mat(c["bone"], sock), name="skull")
                r.box((5.6, 12.2, hz - 4.8), (6.6, 12.8, hz - 4.5), solid(c["eye"]), name="eye_l", glow=15)
                r.box((9.4, 12.2, hz - 4.8), (10.4, 12.8, hz - 4.5), solid(c["eye"]), name="eye_r", glow=15)
                r.box((4.6, 12.8, hz - 3.0), (11.4, 13.8, hz + 0.6), mat(c["plate"]), name="brow_plate")
                r.box((6.0, 9.8, hz - 10.5), (10.0, 12.2, hz - 4.4), mat(c["bone"], rivets(c["bone"][3], 2, 2)), name="upper_jaw")
                for t in range(5):
                    z = hz - 10.3 + t * 1.2
                    for side, x in (("l", 6.0), ("r", 9.4)):
                        r.box((x, 9.0, z), (x + 0.6, 9.8, z + 0.6), mat(c["tooth"]), name=f"tooth_u{t}{side}")
                with r.rot("x", 45 if atk else 0, (8, 9.6, hz - 4.2)):
                    r.box((6.2, 8.2, hz - 10.0), (9.8, 9.6, hz - 4.2), mat(c["dark"]), name="lower_jaw")
                    for t in range(4):
                        z = hz - 9.6 + t * 1.3
                        for side, x in (("l", 6.2), ("r", 9.2)):
                            r.box((x, 9.6, z), (x + 0.6, 10.4, z + 0.6), mat(c["tooth"]), name=f"tooth_l{t}{side}")
                for side, x in (("l", 5.0), ("r", 10.0)):
                    with r.rot("x", -22.5, (x + 0.5, 13.4, hz)):
                        r.box((x, 13.4, hz - 0.6), (x + 1.0, 16.0, hz + 0.6), mat(c["plate"]), name=f"ear_{side}")
    k.ground(r)
    return r


def cog_hound_soot():
    return cog_hound("cog_hound_soot", SOOT)


# ============================================================================================ rust_sentry
SENTRY = {"skin": ["ash.1", "ash.2", "ash.3", "ash.4"], "mail": IRON, "tabard": RUST, "shingle": OAK, "ridge": VERD,
          "flag": ["legendary.0", "legendary.1", "legendary.2", "rust.3"], "bow": OAK, "eye": "legendary.3"}


def longbow(c, drawn):
    def hold(r: Rig, cx, y, cz):
        if not drawn:   # bow hanging vertical beside the leg (local y = world up/down)
            r.box((cx - 0.5, y - 9.5, cz - 0.6), (cx + 0.5, y + 9.5, cz + 0.6), mat(c["bow"], hstripes("wood.0", 3)), name="bow_stave")
            r.box((cx - 0.6, y - 1.2, cz - 0.8), (cx + 0.6, y + 1.2, cz + 0.8), mat(["leather.0", "leather.1", "leather.2"]), name="bow_grip")
            r.box((cx - 0.15, y - 9.2, cz + 1.4), (cx + 0.15, y + 9.2, cz + 1.7), solid("parch.4"), name="bow_string")
            return
        # arm forward: local -z = world up, local +y = toward the archer
        r.box((cx - 0.5, y - 0.6, cz - 9.5), (cx + 0.5, y + 0.6, cz + 9.5), mat(c["bow"], hstripes("wood.0", 3)), name="bow_stave")
        r.box((cx - 0.6, y - 0.8, cz - 1.2), (cx + 0.6, y + 0.8, cz + 1.2), mat(["leather.0", "leather.1", "leather.2"]), name="bow_grip")
        for side, sg in (("u", -1), ("d", 1)):
            with r.rot("x", 22.5 * -sg * 1.0 * (-1), (cx, y, cz + sg * 9.3)):
                pass
            r.box((cx - 0.15, y, cz + sg * 9.2 - (0.15 if sg < 0 else 0)), (cx + 0.15, y + 7, cz + sg * 9.2 + 0.15), solid("parch.4"),
                  name=f"bow_string_{side}")
        r.box((cx - 0.2, y - 3, cz - 0.2), (cx + 0.2, y + 8, cz + 0.2), mat(["wood.2", "wood.3", "parch.4"]), name="arrow")
        r.box((cx - 0.4, y - 4, cz - 0.4), (cx + 0.4, y - 3, cz + 0.4), mat(IRON), name="arrow_head")
        r.box((cx - 0.5, y + 6.5, cz - 0.1), (cx + 0.5, y + 8, cz + 0.1), solid("legendary.2"), name="arrow_fletch")
    return hold


def rust_sentry(ident="rust_sentry", c=SENTRY):
    """Dead watchman still on duty: the watchtower's little shingled roof worn as a helmet (verdigris ridge, pennant
    on top), ash-grey hollow face with amber pin-light eyes, rusty mail under a rust tabard, a tall flagpole on the
    back with a tattered amber flag, a longbow. Attack: full draw, arrow at the cheek."""
    r = Rig(f"{ident}_body", f"{ident}: undead watchman, watchtower-roof helmet, flagpole on the back, longbow draw", tex=128)
    r.fit = 0.95
    mail = mat(c["mail"], lay(weave("steel.1", "steel.2"), rusty(c["mail"], 4)))
    tab = mat(c["tabard"], lay(rag(1, 1), edge("bronze.2", S4, top=False, bottom=False)))
    skin = mat(c["skin"])
    boot = mat(["leather.0", "leather.1", "leather.2"])
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        leg(r, 5.2, 7.4, 6.8, 9.2, 12.5, 6.5, sw if not atk else 0, -22.5 if sw < 0 else 0, mail, skin, boot, name="leg_l")
        leg(r, 8.6, 10.8, 6.8, 9.2, 12.5, 6.5, -sw if not atk else 0, -22.5 if sw > 0 else 0, mail, skin, boot, name="leg_r")
        r.box((5.0, 11.5, 6.4), (11.0, 14.5, 9.6), mail, name="hips")
        r.box((4.8, 14.5, 6.2), (11.2, 22.5, 9.8), mail, name="mail")
        r.box((5.2, 9.5, 5.8), (10.8, 22.0, 6.4), tab, name="tabard_f")
        r.box((5.2, 9.5, 9.6), (10.8, 22.0, 10.2), tab, name="tabard_b")
        r.box((4.8, 13.5, 5.8), (11.2, 14.5, 10.2), mat(["leather.0", "leather.1", "leather.2"]), name="belt")
        # flagpole + tattered flag
        r.box((9.6, 10, 10.2), (10.6, 31.8, 11.2), mat(c["shingle"]), name="pole")
        r.box((10.6, 24.5, 10.4), (16.5, 31.0, 11.0), mat(c["flag"], lay(rag(1, 2), on(("north", "south"), lambda x, y, w, h:
              "bronze.3" if (x == 1 or y == 1) else None))), name="flag")
        r.box((9.4, 31.0, 10.0), (10.8, 31.9, 11.4), mat(COPPER), name="pole_cap")
        # quiver on the right hip
        with r.rot("x", 22.5, (11.6, 14, 9)):
            r.box((11.2, 9, 8.4), (12.8, 16, 10.4), mat(["leather.0", "leather.1", "leather.2"]), name="quiver")
            for i in range(3):
                r.box((11.4 + i * 0.4, 16, 8.8 + i * 0.4), (11.8 + i * 0.4, 17.6, 9.2 + i * 0.4), solid("legendary.2"), name=f"q_fletch{i}")
        with r.rot("x", 0, (8, 23, 8)):
            r.box((7.0, 22.5, 7.0), (9.0, 24, 9.0), skin, name="neck")
            face = rows({"_": {"d": "ink.0", "e": c["eye"], "c": "ash.0", "m": "ink.1"}, "rows": ["dd..dd", "de..ed", "..cc..", ".mmmm."], "y": 1})
            r.box((5.2, 23.6, 5.2), (10.8, 29.0, 10.8), mat(c["skin"], face), name="head")
            r.box((5.8, 26.4, 5.0), (6.8, 27.0, 5.2), solid(c["eye"]), name="eye_l", glow=15)
            r.box((9.2, 26.4, 5.0), (10.2, 27.0, 5.2), solid(c["eye"]), name="eye_r", glow=15)
            # watchtower roof helmet: eaves, two shingle tiers, ridge, pennant
            sh = mat(c["shingle"], lay(hstripes("wood.0", 2), vstripes("wood.1", 3, 1)))
            r.box((3.2, 28.0, 3.2), (12.8, 29.2, 12.8), sh, name="roof0")
            r.box((4.4, 29.2, 4.4), (11.6, 30.2, 11.6), sh, name="roof1")
            r.box((5.6, 30.2, 5.6), (10.4, 31.0, 10.4), sh, name="roof2")
            r.box((7.2, 31.0, 5.0), (8.8, 31.8, 11.0), mat(c["ridge"]), name="ridge")
            for i, (x, z) in enumerate(((3.4, 3.4), (12.0, 3.4), (3.4, 12.0), (12.0, 12.0))):
                r.box((x, 27.2, z), (x + 0.6, 28.0, z + 0.6), mat(c["ridge"]), name=f"eave_post{i}")
        if atk:
            arm(r, 2.8, 4.8, 7, 9, 22.5, 17.5, 13, 90, 0, mail, skin, skin, 2, name="arm_l", hold=longbow(c, True))
            arm(r, 11.2, 13.2, 7, 9, 22.5, 17.5, 13, 90, 157.5, mail, skin, skin, 2, name="arm_r")
        else:
            arm(r, 2.8, 4.8, 7, 9, 22.5, 17.5, 13, -sw, 22.5, mail, skin, skin, 2, name="arm_l", hold=longbow(c, False))
            arm(r, 11.2, 13.2, 7, 9, 22.5, 17.5, 13, sw, 22.5, mail, skin, skin, 2, name="arm_r")
    k.ground(r)
    return r


# ============================================================================================ scrap_colossus
def scrap_colossus(ident="scrap_colossus"):
    """Scrap giant: lopsided torso of welded rust / copper / iron plates, a single big amber eye in a sunk cockpit,
    smokestack on the left shoulder, huge right arm ending in a cart-wheel hammer, small three-prong claw left arm,
    stumpy legs, a brass maker's plate (elite gold). Attack (ground smash): hammer raised high."""
    r = Rig(f"{ident}_body", f"{ident}: lopsided welded scrap giant, cyclops cockpit eye, cart-wheel hammer arm, claw arm, smokestack", tex=256)
    r.fit = 0.9
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        for side, x0, ph in (("l", 3.0, 1), ("r", 8.8, -1)):
            with r.rot("x", sw * ph * 0.0 + (sw * ph if sw else 0), (x0 + 2.2, 10, 8)):
                r.box((x0, 4.5, 5.6), (x0 + 4.4, 10.5, 10.4), plate(DIRON), name=f"thigh_{side}")
                r.box((x0 - 0.8, 0, 4.0), (x0 + 5.2, 4.8, 11.4), plate(RUST, "steel.3"), name=f"foot_{side}")
        with r.rot("x", -22.5 if atk else 0, (8, 10, 8)):
            r.box((1.6, 9.5, 3.6), (14.4, 23.5, 12.4), plate(RUST), name="torso")
            r.box((0.6, 15.0, 4.4), (5.6, 24.5, 11.6), plate(COPPER), name="plate_l")
            r.box((9.6, 18.0, 3.0), (15.4, 25.5, 11.0), plate(DIRON), name="plate_r")
            r.box((3.0, 10.0, 3.0), (9.0, 15.0, 4.0), plate(VERD), name="plate_belly")
            r.box((10.0, 12.5, 3.2), (13.0, 14.5, 3.7), mat(ramp("gold", 1, 2, 3, 4)), name="maker_plate")
            r.box((2.4, 21, 10.5), (4.6, 30.5, 12.7), mat(DIRON, hstripes("rust.1", 3)), name="stack")
            r.box((2.0, 30.0, 10.1), (5.0, 31.0, 13.1), mat(RUST), name="stack_cap")
            # sunk cockpit head with one big eye
            r.box((5.0, 21.5, 2.6), (11.0, 27.0, 8.6), plate(DIRON), name="cockpit")
            r.box((6.0, 22.8, 2.2), (10.0, 26.2, 2.6), mat(COPPER), name="eye_ring")
            r.box((6.8, 23.6, 2.0), (9.2, 25.4, 2.2), solid("legendary.3"), name="eye", glow=15)
            r.box((4.6, 26.6, 2.4), (11.4, 27.6, 8.8), mat(RUST), name="visor")
            # claw arm (left)
            def claw(r_, cx, y, cz):
                for j, (dx, dz) in enumerate(((0, -1.2), (-1.0, 0.8), (1.0, 0.8))):
                    r_.box((cx + dx - 0.4, y - 3.5, cz + dz - 0.4), (cx + dx + 0.4, y, cz + dz + 0.4), mat(IRON), name=f"prong{j}")
            arm(r, -0.6, 2.0, 6.6, 9.4, 21, 15.5, 11, -sw, 22.5, plate(DIRON), mat(RUST), mat(DIRON), 1.8, name="arm_l", hold=claw)
            # hammer arm (right)
            def wheel(r_, cx, y, cz):
                r_.box((cx - 0.8, y - 5, cz - 0.8), (cx + 0.8, y, cz + 0.8), mat(OAK), name="hammer_haft")
                k.disc(r_, (cx, y - 8.5, cz), 5.0, 2.4, mat(OAK, hstripes("wood.1", 2)), axis="x", name="hwheel",
                       spokes=(mat(OAK[1:]), 3), hub=mat(IRON), hub_r=1.4)
                k.disc(r_, (cx, y - 8.5, cz), 5.4, 1.4, mat(IRON, rivets("steel.3", 3, 3)), axis="x", name="hwheel_rim")
            arm(r, 14.0, 18.0, 5.6, 10.4, 23, 16.5, 11.5, 135 if atk else sw * 0.0 + (22.5 if sw > 0 else -22.5 if sw < 0 else 0),
                0 if atk else 22.5, plate(RUST), plate(COPPER), mat(DIRON), 2.4, name="arm_r", hold=wheel)
    k.ground(r)
    return r


# ============================================================================================ logger_foreman
FOREMAN = {"skin": ramp("skin_b", 0, 1, 2, 3), "beard": ramp("hair_brown", 0, 1, 2, 3), "hat": ["dye_ochre.1", "dye_ochre.2", "gold.2", "gold.3"],
           "shirt": ["rust.0", "rust.1", "cloth.1", "cloth.2"], "check": "ink.3", "apron": ramp("leather", 0, 1, 2, 3),
           "pants": ramp("dye_slate", 0, 1, 2), "boot": ramp("leather", 0, 1, 2), "glove": ["leather.1", "leather.2", "leather.3"]}


def felling_axe(r: Rig, cx, y, cz):
    r.box((cx - 0.6, y - 15, cz - 0.6), (cx + 0.6, y + 3, cz + 0.6), mat(OAK, hstripes("wood.0", 4)), name="fa_haft")
    for side, sg in (("f", -1), ("b", 1)):
        z0, z1 = (cz - 4.5, cz - 0.6) if sg < 0 else (cz + 0.6, cz + 4.5)
        r.box((cx - 0.6, y - 17.5, z0), (cx + 0.6, y - 13.5, z1), mat(IRON, lay(edge("steel.3", ("east", "west"), top=False, bottom=False),
              rusty(IRON, 3))), name=f"fa_bit_{side}")
    r.box((cx - 0.9, y - 16.5, cz - 1.0), (cx + 0.9, y - 14.0, cz + 1.0), mat(RUST), name="fa_eye")


def logger_foreman(ident="logger_foreman"):
    """Burly foreman: brass-lamp hard hat (the lamp glows amber), full beard, plaid shirt with rolled sleeves,
    leather apron with the crew's ledger in its pocket, heavy gloves, two-handed double-bit felling axe.
    Attack (felling swing / timber rush): axe hauled up behind the head with both hands."""
    c = FOREMAN
    r = Rig(f"{ident}_body", f"{ident}: burly foreman, lamp hard hat, beard, apron with ledger, double-bit felling axe", tex=128)
    r.fit = 0.88
    boot = mat(c["boot"], top=c["boot"][1])
    pants = mat(c["pants"], vstripes(c["pants"][1], 3))
    shirt = plaid({"shirt": c["shirt"], "check": c["check"]})
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        leg(r, 4.4, 7.6, 6.2, 9.8, 12.5, 6.5, sw if not atk else 22.5, -22.5 if sw < 0 else 0, pants, pants, boot, name="leg_l", toe=2.4)
        leg(r, 8.4, 11.6, 6.2, 9.8, 12.5, 6.5, -sw if not atk else -22.5, -22.5 if sw > 0 else 0, pants, pants, boot, name="leg_r", toe=2.4)
        with r.rot("x", 22.5 if atk else 0, (8, 12.5, 8)):
            r.box((4.0, 11.5, 5.6), (12.0, 15, 10.4), pants, name="hips")
            r.box((3.4, 14.5, 5.0), (12.6, 24, 11.0), shirt, name="chest")
            r.box((4.0, 8.5, 4.4), (12.0, 22.5, 5.2), mat(c["apron"], lay(rag(2, 1), hstripes(c["apron"][1], 4))), name="apron")
            r.box((8.4, 15.0, 4.0), (11.0, 18.2, 4.5), mat(["parch.2", "parch.3", "parch.4"]), name="ledger")
            r.box((3.6, 22.0, 4.4), (12.4, 23.0, 5.4), mat(c["apron"]), name="apron_strap")
            r.box((7.4, 18.5, 4.1), (8.6, 19.7, 4.4), mat(ramp("gold", 2, 3, 4)), name="badge")
            with r.rot("x", -22.5 if atk else 0, (8, 24, 8)):
                r.box((6.8, 23.5, 6.8), (9.2, 25, 9.2), mat(c["skin"]), name="neck")
                face = rows({"_": {"e": "ink.1", "g": "parch.5", "b": c["beard"][1], "n": c["skin"][1]},
                             "rows": ["bbbbbb", "ge..ge", "..nn.."], "y": 1})
                r.box((5.0, 24.6, 4.8), (11.0, 30.0, 10.8), mat(c["skin"], face), name="head")
                r.box((4.8, 23.2, 4.2), (11.2, 27.4, 6.6), mat(c["beard"], vstripes(c["beard"][0], 2)), name="beard")
                r.box((4.4, 28.6, 4.0), (11.6, 30.0, 11.6), mat(c["hat"]), name="hat_brim")
                r.box((5.0, 30.0, 4.8), (11.0, 31.8, 11.0), mat(c["hat"], vstripes(c["hat"][1], 3)), name="hat_dome")
                r.box((6.8, 29.0, 3.4), (9.2, 31.0, 4.4), mat(ramp("bronze", 1, 2, 3)), name="lamp")
                r.box((7.2, 29.4, 3.2), (8.8, 30.6, 3.4), solid("legendary.3"), name="lamp_glow", glow=15)
            sa, be = (157.5, 22.5) if atk else (None, 45)
            arm(r, 0.8, 3.4, 6.6, 9.4, 23.5, 18, 13, sa if atk else -sw, be, shirt, mat(c["skin"]), mat(c["glove"]), 2.6,
                name="arm_l", cuff=mat(c["shirt"]))
            arm(r, 12.6, 15.2, 6.6, 9.4, 23.5, 18, 13, sa if atk else sw, be, shirt, mat(c["skin"]), mat(c["glove"]), 2.6,
                name="arm_r", cuff=mat(c["shirt"]), hold=felling_axe)
    k.ground(r)
    return r


# ============================================================================================ cog_queen_clocara
def clocara(ident="cog_queen_clocara"):
    """Cog queen: her body is a clock-tower dial standing upright - cream face with hour marks, two amber lamp eyes
    at ten and two, a grille mouth at six, glowing hands - set in a copper-and-oak tower case. A crown of verdigris
    spires on top, a gold pendulum swinging beneath, two scythe forelegs and six sickle legs.
    Attack: scythes raised high, pendulum thrown aside."""
    r = Rig(f"{ident}_body", f"{ident}: clock-dial body with lamp eyes, spire crown, pendulum, scythe forelegs, sickle legs", tex=256)
    dial = mat(["parch.2", "parch.3", "parch.4", "parch.5"], lay(
        on(("north",), lambda x, y, w, h: "ink.2" if ((x in (w // 2 - 1, w // 2) and y in (1, h - 2)) or (y in (h // 2 - 1, h // 2) and x in (1, w - 2))) else None),
        on(("north",), lambda x, y, w, h: "bronze.1" if (x == 0 or y == 0 or x == w - 1 or y == h - 1) else None)))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        lift = 1.5 if atk else 0
        with r.move((0, lift, 0)):
            # tower case behind the dial
            r.box((1.0, 7.0, 6.0), (15.0, 23.0, 16.0), mat(OAK, lay(vstripes("wood.0", 3), hstripes("wood.1", 5))), name="case")
            r.box((0.4, 6.0, 5.4), (15.6, 7.4, 16.6), mat(COPPER, rivets("legendary.3", 3, 9)), name="case_foot")
            r.box((0.4, 22.6, 5.4), (15.6, 24.0, 16.6), mat(COPPER, rivets("legendary.3", 3, 9)), name="case_top")
            k.disc(r, (8, 15, 5.4), 9.4, 1.6, mat(COPPER, edge("legendary.3")), axis="z", name="bezel")
            k.disc(r, (8, 15, 4.4), 8.2, 0.6, dial, axis="z", name="dial")
            # eyes at ten and two, grille mouth at six, glowing hands
            for side, x in (("l", 3.6), ("r", 10.4)):
                r.box((x, 17.4, 3.4), (x + 2.0, 19.4, 4.2), mat(["bronze.1", "bronze.2", "bronze.3"]), name=f"lamp_{side}")
                r.box((x + 0.4, 17.8, 3.2), (x + 1.6, 19.0, 3.4), solid("legendary.3"), name=f"eye_{side}", glow=15)
            for i in range(3):
                r.box((6.0 + i * 1.5, 9.4, 3.6), (6.8 + i * 1.5, 12.0, 4.2), solid("ink.1"), name=f"grille{i}")
            with r.rot("z", -45 if atk else 22.5, (8, 15, 3.9)):
                r.box((7.6, 15, 3.6), (8.4, 21.0, 3.9), solid("legendary.2"), name="hand_min", glow=12)
            with r.rot("z", 45 if atk else -45, (8, 15, 3.9)):
                r.box((7.5, 15, 3.5), (8.5, 19.0, 3.8), solid("legendary.3"), name="hand_hr", glow=12)
            r.box((7.2, 14.2, 3.2), (8.8, 15.8, 3.6), mat(COPPER), name="hand_pin")
            # crown of spires
            for i, (x, z, hgt) in enumerate(((2.0, 9.0, 4), (5.0, 8.5, 6), (8.0, 8.0, 8), (11.0, 8.5, 6), (14.0, 9.0, 4))):
                w = 1.4 if hgt < 8 else 2.0
                r.box((x - w, 24, z - w), (x + w, 24 + hgt * 0.5, z + w), mat(VERD, rivets("dye_moss.3", 2, 2)), name=f"spire{i}_base")
                r.box((x - w * 0.55, 24 + hgt * 0.5, z - w * 0.55), (x + w * 0.55, 24 + hgt, z + w * 0.55), mat(VERD), name=f"spire{i}_top")
                r.box((x - 0.3, 24 + hgt, z - 0.3), (x + 0.3, 24 + hgt + 1, z + 0.3), solid("legendary.3"), name=f"spire{i}_tip",
                      glow=10 if i == 2 else 0)
            # pendulum under the case
            pen = {"main": 0, "a": 22.5, "b": -22.5, "atk": 45}[fr]
            with r.rot("z", pen, (8, 7, 11)):
                r.box((7.6, 1.5, 10.6), (8.4, 7.0, 11.4), mat(COPPER), name="pend_rod")
                k.disc(r, (8, 1.8, 11), 1.6, 0.8, mat(ramp("gold", 1, 2, 3, 4)), axis="z", name="pend_bob")
            # scythe forelegs (pointing forward, raised when attacking)
            for side, x in (("l", 1.0), ("r", 13.6)):
                with r.rot("x", -45 if atk else 22.5, (x + 0.7, 14, 6)):
                    r.box((x, 13.2, -4.0), (x + 1.4, 14.6, 6.0), mat(DIRON), name=f"scythe_arm_{side}")
                    r.box((x - 0.2, 12.6, -5.0), (x + 1.6, 15.2, -3.6), mat(COPPER), name=f"scythe_joint_{side}")
                    with r.rot("x", -67.5, (x + 0.7, 14, -4.3)):
                        r.box((x + 0.2, 6.0, -5.0), (x + 1.2, 14.0, -3.6), mat(IRON, edge("steel.3", ("north",), top=False, bottom=False)),
                              name=f"scythe_blade_{side}")
            # six sickle legs
            legs = [((15.0, 10, 8.5), 22.5, 1), ((15.0, 10, 11.5), -22.5, -1), ((15.0, 10, 14.5), -67.5, 1),
                    ((1.0, 10, 8.5), 157.5, -1), ((1.0, 10, 11.5), 202.5, 1), ((1.0, 10, 14.5), 247.5, -1)]
            for i, (root, yaw, ph) in enumerate(legs):
                def hook(r_, jx, jy, jz, i=i):
                    r_.box((jx - 0.4, jy, jz - 0.4), (jx + 2.4, jy + 1.0, jz + 0.4), mat(IRON), name=f"sickle_tip{i}")
                k.spider_leg(r, root, yaw + sw * ph, 6.5, 10 + lift, mat(DIRON, rivets("bronze.2", 3, 9)), mat(IRON, vstripes("steel.3", 2)),
                             knee=mat(COPPER), w=1.4, name=f"leg{i}", claw=hook, lift=1.0)
    k.ground(r)
    return r


def clocara_gear():
    """Gear turning on the queen's back (separate spin part, flat about its centre)."""
    r = Rig("cog_queen_clocara_body_gear", "cog queen: back gear (spin part)", tex=64)
    r.frame("main")
    k.disc(r, (8, 8, 8), 4.6, 1.2, mat(COPPER, rivets("legendary.3", 2, 2)), axis="y", name="g", teeth=16, tooth=mat(COPPER[:3]),
           tooth_len=1.0, tooth_w=0.9, hub=mat(VERD), hub_r=1.2)
    return r


# ============================================================================================ rare_saw_mother
def saw_mother(ident="rare_saw_mother"):
    """Saw mother: her body is a great circular saw standing on edge between two copper hub housings, an amber
    three-eyed head at the front, eight toothed saw-plate legs, three baby cog-bugs riding a cradle on top tied with
    a violet cord (rare). Attack (saw leap): rears, front legs spread, blade tilted forward."""
    r = Rig(f"{ident}_body", f"{ident}: circular-saw body on edge, hub housings, saw-plate legs, babies on her back", tex=256)
    sawleg = mat(IRON, lay(on(("north", "south"), lambda x, y, w, h: "" if (y == h - 1 and x % 2 == 0) else None), rusty(IRON, 4)))
    for fr in WALK:
        r.frame(fr)
        atk = fr == "atk"
        sw = {"main": 0, "a": 22.5, "b": -22.5, "atk": 0}[fr]
        lift = 2 if atk else 0
        with r.move((0, lift, 0)):
            with r.rot("x", -22.5 if atk else 0, (8, 11, 8)):
                k.disc(r, (8, 12, 9), 7.4, 1.0, mat(IRON, lay(edge("steel.3"), rusty(IRON, 4))), axis="x", name="blade", teeth=16,
                       tooth=mat(IRON[1:]), tooth_len=1.4, tooth_w=1.1, phase=22.5 if fr == "a" else 0)
                for side, x in (("l", 5.6), ("r", 10.4)):
                    k.disc(r, (x, 12, 9), 3.6, 2.2, mat(COPPER, rivets("legendary.3", 2, 2)), axis="x", name=f"housing_{side}")
                r.box((5.0, 11.2, 8.2), (11.0, 12.8, 9.8), mat(DIRON), name="axle")
                # head at the front edge
                eyes = rows({"_": {"e": "legendary.3"}, "rows": ["e.e.e"], "y": 1})
                r.box((5.4, 6.4, 0.6), (10.6, 10.4, 4.0), mat(DIRON, eyes), name="head")
                for i, x in enumerate((5.9, 7.7, 9.5)):
                    r.box((x, 8.6, 0.4), (x + 0.6, 9.2, 0.6), solid("legendary.3"), name=f"eye{i}", glow=15)
                for side, x in (("l", 5.6), ("r", 9.6)):
                    r.box((x, 5.6, -1.6), (x + 0.8, 7.0, 1.0), mat(IRON), name=f"fang_{side}")
                # cradle with three babies, violet cord
                r.box((5.0, 19.6, 5.0), (11.0, 20.6, 13.0), mat(OAK), name="cradle")
                r.box((4.8, 20.0, 8.6), (11.2, 20.8, 9.4), solid("vio.3"), name="cord")
                for i, (x, z) in enumerate(((5.4, 5.6), (8.6, 7.4), (6.0, 10.4))):
                    r.box((x, 20.6, z), (x + 2.2, 22.2, z + 2.4), mat(COPPER), name=f"baby{i}")
                    r.box((x + 0.4, 21.0, z - 0.6), (x + 1.8, 21.9, z), mat(DIRON), name=f"baby_head{i}")
                    r.box((x + 0.5, 21.4, z - 0.7), (x + 0.9, 21.7, z - 0.6), solid("legendary.3"), name=f"baby_eye{i}", glow=12)
            legs = [((11.4, 9, 4.0), 45, 1), ((11.4, 9, 7.4), 15, -1), ((11.4, 9, 10.6), -15, 1), ((11.4, 9, 14.0), -45, -1),
                    ((4.6, 9, 4.0), 135, -1), ((4.6, 9, 7.4), 165, 1), ((4.6, 9, 10.6), 195, -1), ((4.6, 9, 14.0), 225, 1)]
            for i, (root, yaw, ph) in enumerate(legs):
                y2 = yaw + (sw * ph if not atk else (22.5 if i in (0, 4) and yaw < 90 else (-22.5 if i == 4 else 0)))
                y2 = round(y2 / 22.5) * 22.5
                k.spider_leg(r, root, y2, 6.0, 9 + lift, sawleg, sawleg, knee=mat(COPPER), w=1.4, name=f"leg{i}", lift=0.8)
    k.ground(r)
    return r


# ============================================================================================ registry
def key_part():
    # clockwork beetle body: part scale 0.385, shell top ~ (y 8.4, z 9.5) in model units; key shaft bottom at key y 4
    ps = 0.385
    return (f"  - {{model: mob_body/clockwork_beetle_body_key, at: [0, {round((8.0 + 4) / 16 * ps, 4)}, "
            f"{round(-(9.5 - 8) / 16 * ps, 4)}], scale: {ps}, spin: 90}}\n")


def gear_part(ps):
    return (f"  - {{model: mob_body/cog_queen_clocara_body_gear, at: [0, {round(24.5 / 16 * ps, 4)}, "
            f"{round(-(13 - 8) / 16 * ps, 4)}], scale: {round(ps, 4)}, spin: 30}}\n")


BUILD = {
    "rust_golem": (rust_golem, 1.333, "02_rustwood.yml", {"shadow": 0.7}),
    "cog_spider": (cog_spider, 1.0, "02_rustwood.yml", {"shadow": 0.6}),
    "rust_ooze": (rust_ooze, 0.37, "02_rustwood.yml", {"shadow": 0.3, "extra": "squash: true\ndeath: fade", "walk": []}),
    "rusted_logger": (rusted_logger, 1.0, "02_rustwood.yml", {"shadow": 0.45}),
    "clockwork_beetle": (clockwork_beetle, 0.385, "02_rustwood.yml", {"shadow": 0.2, "parts": key_part()}),
    "cog_hound": (cog_hound, 1.0, "02_rustwood.yml", {"shadow": 0.4}),
    "rust_sentry": (rust_sentry, 1.0, "02_rustwood.yml", {"shadow": 0.45}),
    "scrap_colossus": (scrap_colossus, 1.365, "02_rustwood.yml", {"shadow": 1.0}),
    "logger_foreman": (logger_foreman, 1.0, "02_rustwood.yml", {"shadow": 0.5}),
    "cog_queen_clocara": (clocara, 0.75, "02_rustwood.yml", {"shadow": 0.8, "extra": "plate_lift: 0.6", "parts": gear_part(0.75)}),
    "cog_hound_soot": (cog_hound_soot, 1.0, "09_variants.yml", {"shadow": 0.4}),
    "rust_ooze_verdigris": (lambda: rust_ooze("rust_ooze_verdigris", VERDIGRIS), 0.37, "09_variants.yml",
                            {"shadow": 0.3, "extra": "squash: true\ndeath: fade", "walk": []}),
    "logger_veteran": (logger_veteran, 1.0, "09_variants.yml", {"shadow": 0.45}),
    "rare_saw_mother": (saw_mother, 1.0, "10_rares.yml", {"shadow": 0.7}),
}
EXTRA = [clockwork_beetle_key, clocara_gear]

# humanoid mass pass (docs/modules/mob_remake.md §7): body id -> (width x, depth z, content height factor)
HUMANOID_MASS = {
    "rusted_logger": (1.3, 1.25, 1.06),
    "rust_sentry": (1.3, 1.25, 1.08),
    "logger_foreman": (1.25, 1.2, 1.0),
    "logger_veteran": (1.3, 1.25, 1.04),
}
k.mb.MASS.update({f"{m}_body": v[:2] for m, v in HUMANOID_MASS.items()})


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", nargs="*")
    ap.add_argument("--no-content", action="store_true")
    ap.add_argument("--cell", type=int, default=300)
    a = ap.parse_args(argv)
    ids = a.only or list(BUILD)
    built = {}
    for ident in BUILD:
        if ident in ids or not a.only:
            built[ident] = k.build(BUILD[ident][0])
    if a.only:
        for ident in BUILD:
            built.setdefault(ident, k.build(BUILD[ident][0]))
    for ident in ids:
        fn, ps, f, ex = BUILD[ident]
        b = built[ident]
        if not a.no_content:
            k.set_body(MOBS / f, ident, k.body_yaml(b.id, ps * HUMANOID_MASS.get(ident, (1, 1, 1))[2] / b.scale_fit, list(b.frames), shadow=ex.get("shadow", 0.45),
                                                     extra=ex.get("extra", ""), walk=ex.get("walk"),
                                                     attack=ex.get("attack", "atk"), parts_extra=ex.get("parts", "")))
    extras = [f() for f in EXTRA]
    k.write(list(built.values()) + extras, DECL, HEADER)
    show = [built[i] for i in ids]
    print(k.zoom(show, PREV / "zoom_rustwood.png", cell=a.cell))
    print(f"{len(built)} bodies + {len(extras)} spin parts, {sum(len(b.frames) for b in built.values())} models")


if __name__ == "__main__":
    sys.exit(main())
