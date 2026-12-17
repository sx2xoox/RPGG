#!/usr/bin/env python3
"""Weapons batch B - FIRST-PASS 3D legendary / set weapons (16 px/block flat-ramp boxes). SUPERSEDED.

The shipped models are built by tools/pack/art/legendary_b.py (hero-weapon standard, 32 px/block). This
script is kept for its display constants (STAFF_DISPLAY etc., read by hero_display) and as history; it only
writes models when asked explicitly, so a plain run can no longer overwrite the hero-standard models:

    python3 tools/pack/art/weapons_b_models.py                 # previews only (build/previews/weapons_b/3d_*)
    python3 tools/pack/art/weapons_b_models.py --legacy-write  # old behaviour: overwrite models + atlases

Outputs
    resourcepack/models/weapon_b/<id>.json         Blockbench JSON (elements, display, 16 px/block)
    resourcepack/sprites/item/weapon_b/3d/<id>.yml  texture atlas (palette keys)
    resourcepack/build/previews/weapons_b/3d_<id>.png  side / front / 3-4 views, x6

Every model is built standing up the Y axis with the grip centred on x = z = 8 around y = 0..8;
display transforms (shared per family below) put it in the hand, on the ground, in frames.
Inventory icons are separate 16x16 sprites (tools/pack/art/weapons_b.py, ICONS).
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from wb_common import PREVIEW, ROOT, SPRITES, load_palette  # noqa: E402
from wb_model import Model, render, write_model  # noqa: E402

MODEL_DIR = ROOT / "resourcepack" / "models" / "weapon_b"
TEX_DIR = "item/weapon_b/3d"

# ---------------------------------------------------------------------------- painters
def wrap(light, dark):
    """Spiral cloth/leather wrap: 1-texel shadow line every third texel, stepping one texel per column
    (reads as a helical binding, not noise)."""
    def f(w, h):
        return [[dark if y % 3 == 2 else light for x in range(w)] for y in range(h)]
    return f


def bands(ramp_rows):
    """Face painted row by row from a list of refs (top -> bottom), repeated/cut to height."""
    def f(w, h):
        return [[ramp_rows[min(y, len(ramp_rows) - 1)]] * w for y in range(h)]
    return f


def solid(ref):
    return lambda w, h: [[ref] * w for _ in range(h)]


def grid(rows, keys):
    def f(w, h):
        assert len(rows) == h and all(len(r) == w for r in rows), (len(rows), h, w, rows)
        return [[keys.get(c) if c != "." else None for c in r] for r in rows]
    return f


def all_faces(fn):
    return {d: fn for d in ("north", "east", "south", "west", "up", "down")}


def sides(fn, up=None, down=None):
    d = {k: fn for k in ("north", "east", "south", "west")}
    if up:
        d["up"] = up
    if down:
        d["down"] = down
    return d


# ---------------------------------------------------------------------------- displays
# Staffs: held like a long staff (upright, tip forward a little), first person diagonal across the view.
# Display transforms calibrated in the 26.4 client (tools/client/scripts/weapons_b_legend.yml): the staffs
# are ~46 texels tall, so they need much smaller hand scales than a 16 px item. First person leans the staff
# 20 degrees toward the screen centre so the head sits in the lower-right third; third person holds it
# upright like a walking staff. GUI / item frame / shelf use the 16x16 icon (icon_contexts in weapons_b.yml).
STAFF_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 90, 10], "translation": [0, 4, 1.5], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [0, -90, -10], "translation": [0, 4, 1.5], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, 90, -20], "translation": [0, 1, 0], "scale": [0.42, 0.42, 0.42]},
    "firstperson_lefthand": {"rotation": [0, -90, 20], "translation": [0, 1, 0], "scale": [0.42, 0.42, 0.42]},
    "ground": {"rotation": [0, 0, 90], "translation": [0, 2, 0], "scale": [0.45, 0.45, 0.45]},
    "gui": {"rotation": [0, 90, -45], "translation": [0, 0, 0], "scale": [0.42, 0.42, 0.42]},
    "fixed": {"rotation": [0, 90, -45], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
    "head": {"rotation": [0, 90, 0], "translation": [0, 4, 0], "scale": [0.8, 0.8, 0.8]},
}
HAMMER_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, 90, 10], "translation": [0, 3, 1], "scale": [0.7, 0.7, 0.7]},
    "thirdperson_lefthand": {"rotation": [0, -90, -10], "translation": [0, 3, 1], "scale": [0.7, 0.7, 0.7]},
    "firstperson_righthand": {"rotation": [0, 90, -20], "translation": [0, 0.5, 0], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [0, -90, 20], "translation": [0, 0.5, 0], "scale": [0.45, 0.45, 0.45]},
    "ground": {"rotation": [0, 0, 90], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "gui": {"rotation": [0, 90, -45], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 90, -45], "translation": [0, 0, 0], "scale": [0.7, 0.7, 0.7]},
    "head": {"rotation": [0, 90, 0], "translation": [0, 4, 0], "scale": [0.8, 0.8, 0.8]},
}


# ---------------------------------------------------------------------------- PRISM HEART (staff, Glass Dunes)
def prism_heart():
    m = Model("prism_heart")
    brass = ["bronze.0", "bronze.1", "bronze.2", "bronze.3"]
    gold = ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]
    # butt spike + cap
    m.add((7.5, -14, 7.5), (8.5, -12, 8.5), gold, name="butt_spike")
    m.add((6.5, -12, 6.5), (9.5, -10, 9.5), gold, name="butt_cap")
    # shaft with two gold rings
    m.add((7, -10, 7), (9, 18, 9), brass, name="shaft")
    m.add((6.5, 10, 6.5), (9.5, 11, 9.5), gold, name="shaft_ring_a")
    m.add((6.5, 13, 6.5), (9.5, 14, 9.5), gold, name="shaft_ring_b")
    # grip: sand cloth wrap with gold rings
    m.add((6.5, -3, 6.5), (9.5, 5, 9.5), None, faces=sides(wrap("parch.3", "parch.2"), up=solid("parch.3"), down=solid("parch.1")), name="grip")
    m.add((6.25, 5, 6.25), (9.75, 6, 9.75), gold, name="grip_ring_top")
    m.add((6.25, -4, 6.25), (9.75, -3, 9.75), gold, name="grip_ring_bottom")
    # collar
    m.add((6, 17, 6), (10, 18, 10), gold, name="collar_ring")
    m.add((6.5, 18, 6.5), (9.5, 20, 9.5), gold, name="collar")
    # four prongs, leaning out then hooking in around the crystal
    for name, frm, to, axis, ang, org in (
        ("prong_n_low", (7.5, 19, 5), (8.5, 24, 6), "x", -22.5, (8, 19, 5.5)),
        ("prong_s_low", (7.5, 19, 10), (8.5, 24, 11), "x", 22.5, (8, 19, 10.5)),
        ("prong_w_low", (5, 19, 7.5), (6, 24, 8.5), "z", 22.5, (5.5, 19, 8)),
        ("prong_e_low", (10, 19, 7.5), (11, 24, 8.5), "z", -22.5, (10.5, 19, 8)),
    ):
        m.add(frm, to, gold, rot=(axis, ang, org), name=name)
    for name, frm, to, axis, ang, org in (
        ("prong_n_tip", (7.5, 23.5, 4.2), (8.5, 28, 5.2), "x", 22.5, (8, 23.5, 4.7)),
        ("prong_s_tip", (7.5, 23.5, 10.8), (8.5, 28, 11.8), "x", -22.5, (8, 23.5, 11.3)),
        ("prong_w_tip", (4.2, 23.5, 7.5), (5.2, 28, 8.5), "z", -22.5, (4.7, 23.5, 8)),
        ("prong_e_tip", (10.8, 23.5, 7.5), (11.8, 28, 8.5), "z", 22.5, (11.3, 23.5, 8)),
    ):
        m.add(frm, to, gold, rot=(axis, ang, org), name=name)
    # the prism heart: a tall diamond crystal turned 45 degrees, glowing core, spectral facets
    spec = {"w": "frost.2", "W": "cyan.5", "f": "frost.1", "c": "cyan.3", "C": "cyan.2",
            "r": "hp.2", "o": "fire.1", "y": "lightning.1", "g": "xp.2", "b": "mp.2", "v": "epic.2"}
    face_a = grid(["Wwf", "wwf", "wfy", "foc", "rcc", "ccC"], spec)
    face_b = grid(["wff", "wfg", "fbc", "vcc", "ccC", "cCC"], spec)
    m.add((6.5, 20.5, 6.5), (9.5, 26.5, 9.5), None, rot=("y", 45, (8, 23.5, 8)), emission=12,
          faces={"north": face_a, "south": face_a, "east": face_b, "west": face_b,
                 "up": solid("frost.2"), "down": solid("cyan.2")}, name="crystal")
    m.add((7, 26.5, 7), (9, 28.5, 9), None, rot=("y", 45, (8, 27.5, 8)), emission=12,
          faces=sides(bands(["cyan.5", "frost.2"]), up=solid("cyan.5"), down=solid("frost.1")), name="crystal_tip")
    m.add((7.5, 28.5, 7.5), (8.5, 29.5, 8.5), None, emission=12, faces=all_faces(solid("cyan.5")), name="crystal_point")
    m.add((7, 19.5, 7), (9, 20.5, 9), None, rot=("y", 45, (8, 20, 8)), emission=12,
          faces=all_faces(solid("cyan.2")), name="crystal_base")
    m.display = STAFF_DISPLAY
    return m, "Prism Heart - brass staff, sand-cloth grip, four gold claws holding a glowing spectral prism."


# ---------------------------------------------------------------------------- shared parts
def ring(m, y, half, ramp, h=1, name="ring", cx=8, cz=8):
    return m.add((cx - half, y, cz - half), (cx + half, y + h, cz + half), ramp, name=name)


def rays(m, cx, cy, cz, inner, length, ramp, axis="x", n=8, thick=1, name="ray", emission=0):
    """Radial rays in the plane perpendicular to `axis` (x: YZ plane), n = 4 or 8."""
    out = []
    t = thick / 2
    for i in range(n):
        ang = (0, 45)[i % 2] if n == 8 else 0
        k = i // 2 if n == 8 else i
        # four base directions in the plane: +a, +b, -a, -b ; odd rays rotated 45 about the axis
        if axis == "x":
            dirs = [((cx - t, cy + inner, cz - t), (cx + t, cy + inner + length, cz + t)),
                    ((cx - t, cy - t, cz + inner), (cx + t, cy + t, cz + inner + length)),
                    ((cx - t, cy - inner - length, cz - t), (cx + t, cy - inner, cz + t)),
                    ((cx - t, cy - t, cz - inner - length), (cx + t, cy + t, cz - inner))]
        else:  # axis z: XY plane
            dirs = [((cx - t, cy + inner, cz - t), (cx + t, cy + inner + length, cz + t)),
                    ((cx + inner, cy - t, cz - t), (cx + inner + length, cy + t, cz + t)),
                    ((cx - t, cy - inner - length, cz - t), (cx + t, cy - inner, cz + t)),
                    ((cx - inner - length, cy - t, cz - t), (cx - inner, cy + t, cz + t))]
        frm, to = dirs[k % 4]
        rot = (axis, 45, (cx, cy, cz)) if ang else None
        out.append(m.add(frm, to, ramp, rot=rot, name=f"{name}_{i}", emission=emission))
    return out


def bell_x(m, x0, cy, cz, ramp, lip_ramp, mouth="ink.0", scale=1.0, name="bell", clapper=None, emission=0):
    """Bell lying along +X (crown at x0, mouth facing +X). Returns x of the lip face."""
    s = scale
    parts = [  # (length along x, half-size)
        (1 * s, 1.0 * s, "crown"),
        (1 * s, 2.5 * s, "dome"),
        (1 * s, 3.0 * s, "shoulder"),
        (2 * s, 2.75 * s, "waist"),
        (1 * s, 3.25 * s, "flare"),
    ]
    x = x0
    for ln, hs, nm in parts:
        m.add((x, cy - hs, cz - hs), (x + ln, cy + hs, cz + hs), ramp, name=f"{name}_{nm}",
              faces={"east": "skip"} if nm != "flare" else {}, emission=emission)
        x += ln
    hs = 4.0 * s
    t = 1.0 * s
    # lip: square ring (4 bars) around a recessed dark mouth
    m.add((x, cy + hs - t, cz - hs), (x + t, cy + hs, cz + hs), lip_ramp, name=f"{name}_lip_top")
    m.add((x, cy - hs, cz - hs), (x + t, cy - hs + t, cz + hs), lip_ramp, name=f"{name}_lip_bottom")
    m.add((x, cy - hs + t, cz - hs), (x + t, cy + hs - t, cz - hs + t), lip_ramp, name=f"{name}_lip_north")
    m.add((x, cy - hs + t, cz + hs - t), (x + t, cy + hs - t, cz + hs), lip_ramp, name=f"{name}_lip_south")
    m.add((x - 0.01, cy - hs + t, cz - hs + t), (x + 0.2, cy + hs - t, cz + hs - t), None,
          faces={"east": solid(mouth)}, name=f"{name}_mouth")
    if clapper:
        m.add((x - 0.5, cy - 0.75 * s, cz - 0.75 * s), (x + 1.5 * s, cy + 0.75 * s, cz + 0.75 * s), clapper,
              name=f"{name}_clapper")
    return x + t


# ---------------------------------------------------------------------------- ASHEN HYMN (staff, Ashen Mire)
def ashen_hymn():
    m = Model("ashen_hymn")
    char = ["ash.0", "ash.1", "ash.2", "ash.3"]
    iron = ["ink.1", "ink.3", "ink.5", "ash.3"]
    gold = ["gold.1", "gold.2", "gold.3", "gold.4"]
    m.add((7.5, -14, 7.5), (8.5, -12, 8.5), iron, name="butt_spike")
    m.add((6.5, -12, 6.5), (9.5, -10, 9.5), iron, name="butt_cap")
    m.add((7, -10, 7), (9, 18, 9), None, faces=sides(bands(["ash.2"] + ["ash.1"] * 26 + ["ash.0"]), up=solid("ash.2"),
          down=solid("ash.0")), name="shaft")
    # ember seams burning through the charred wood
    for y in (-6, 9, 14):
        m.add((6.9, y, 7.6), (7.1, y + 2, 8.4), None, faces={"west": solid("fire.0")}, emission=9, name=f"ember_{y}")
    m.add((6.5, -3, 6.5), (9.5, 5, 9.5), None, faces=sides(wrap("cloth.1", "cloth.0"), up=solid("cloth.1"), down=solid("cloth.0")),
          name="grip")
    ring(m, 5, 1.75, iron, name="grip_ring_top")
    ring(m, -4, 1.75, iron, name="grip_ring_bottom")
    # censer cup
    ring(m, 17, 2.5, iron, h=1, name="cup_base")
    ring(m, 18, 3, iron, h=2, name="cup")
    m.add((4.5, 20, 4.5), (11.5, 21, 11.5), gold, name="cup_rim")
    # lancet arch (cathedral window) of soot iron over the cup
    for z0, nm in ((4.5, "n"), (10.5, "s")):
        m.add((4.5, 21, z0), (5.5, 27, z0 + 1), iron, name=f"post_w_{nm}")
        m.add((10.5, 21, z0), (11.5, 27, z0 + 1), iron, name=f"post_e_{nm}")
        m.add((5, 26.2, z0), (6, 31, z0 + 1), iron, rot=("z", -22.5, (5.5, 27, z0)), name=f"arch_w_{nm}")
        m.add((10, 26.2, z0), (11, 31, z0 + 1), iron, rot=("z", 22.5, (10.5, 27, z0)), name=f"arch_e_{nm}")
    m.add((7.5, 30.5, 4.5), (8.5, 32, 11.5), gold, name="arch_keystone")
    # the hymn flame: orange heart, grey ash tongues
    m.add((6.5, 21, 6.5), (9.5, 24, 9.5), None, emission=14,
          faces=sides(bands(["fire.2", "fire.1", "fire.1"]), up=solid("fire.2"), down=solid("fire.0")), name="flame_core")
    m.add((7, 24, 7), (9, 27, 9), None, emission=12,
          faces=sides(bands(["ash.4", "fire.1", "fire.1"]), up=solid("ash.4"), down=solid("fire.1")), name="flame_mid")
    m.add((7.5, 27, 7.5), (8.5, 29, 8.5), None, emission=8, faces=all_faces(solid("ash.4")), name="flame_tip")
    m.add((6, 22.5, 7.5), (7, 25.5, 8.5), None, emission=10,
          faces=sides(bands(["ash.4", "fire.1", "fire.0"]), up=solid("ash.4"), down=solid("fire.0")), name="flame_left")
    m.add((9, 22, 7.5), (10, 24.5, 8.5), None, emission=10,
          faces=sides(bands(["ash.3", "fire.1", "fire.0"]), up=solid("ash.3"), down=solid("fire.0")), name="flame_right")
    m.display = STAFF_DISPLAY
    return m, "Ashen Hymn - charred staff with ember seams, soot-iron censer under a lancet arch, grey-tipped hymn flame."


# ---------------------------------------------------------------------------- EYE OF HOLLOW (staff, Hollow Deep)
def eye_of_hollow():
    m = Model("eye_of_hollow")
    vsteel = ["ink.1", "vio.0", "vio.1", "vio.2"]
    claw = ["vio.0", "vio.1", "vio.2", "vio.3"]
    m.add((7.5, -14, 7.5), (8.5, -11, 8.5), claw, name="butt_spike")
    m.add((6.5, -11, 6.5), (9.5, -9, 9.5), vsteel, name="butt_cap")
    m.add((7, -9, 7), (9, 19, 9), vsteel, name="shaft")
    # twisting ridge: small offset blocks stepping around the shaft
    for i, y in enumerate(range(-7, 18, 3)):
        side = i % 4
        frm, to = [((6.5, y, 7), (7, y + 2, 9)), ((7, y, 6.5), (9, y + 2, 7)),
                   ((9, y, 7), (9.5, y + 2, 9)), ((7, y, 9), (9, y + 2, 9.5))][side]
        m.add(frm, to, claw, name=f"twist_{i}")
    m.add((6.5, -3, 6.5), (9.5, 5, 9.5), None, faces=sides(wrap("ink.4", "ink.2"), up=solid("ink.4"), down=solid("ink.2")),
          name="grip")
    ring(m, 18, 2, claw, name="collar")
    # three claws curling up around the eye
    for i, (frm, to, axis, ang, org) in enumerate((
        ((7.5, 19, 4.5), (8.5, 25, 5.5), "x", -22.5, (8, 19, 5)),
        ((4.5, 19, 9.5), (5.5, 25, 10.5), "z", 22.5, (5, 19, 10)),
        ((10.5, 19, 9.5), (11.5, 25, 10.5), "z", -22.5, (11, 19, 10)),
    )):
        m.add(frm, to, claw, rot=(axis, ang, org), name=f"claw_{i}_low")
    for i, (frm, to, axis, ang, org) in enumerate((
        ((7.5, 24, 3.2), (8.5, 29, 4.2), "x", 22.5, (8, 24, 3.7)),
        ((3.2, 24, 9.5), (4.2, 29, 10.5), "z", -22.5, (3.7, 24, 10)),
        ((11.8, 24, 9.5), (12.8, 29, 10.5), "z", 22.5, (12.3, 24, 10)),
    )):
        m.add(frm, to, claw, rot=(axis, ang, org), name=f"claw_{i}_tip")
    # the eye: rounded voxel orb, iris on all four sides
    iris = grid(["lvl", "v0v", "lvl"], {"l": "void.1", "v": "void.2", "0": "ink.0"})
    m.add((5.5, 22.5, 6.5), (10.5, 25.5, 9.5), None, emission=6,
          faces=sides(bands(["vio.3", "vio.2", "vio.1"]), up=solid("vio.3"), down=solid("vio.0")), name="orb_x")
    m.add((6.5, 21.5, 6.5), (9.5, 26.5, 9.5), None, emission=6,
          faces=sides(bands(["vio.3", "vio.2", "vio.2", "vio.1", "vio.0"]), up=solid("vio.3"), down=solid("vio.0")), name="orb_y")
    m.add((6.5, 22.5, 5.5), (9.5, 25.5, 10.5), None, emission=13,
          faces={"north": iris, "south": iris, "up": solid("vio.3"), "down": solid("vio.0"),
                 "east": bands(["vio.3", "vio.2", "vio.1"]), "west": bands(["vio.3", "vio.2", "vio.1"])}, name="orb_z")
    m.add((5.4, 22.5, 6.5), (5.6, 25.5, 9.5), None, emission=13, faces={"west": iris}, name="iris_w")
    m.add((10.4, 22.5, 6.5), (10.6, 25.5, 9.5), None, emission=13, faces={"east": iris}, name="iris_e")
    m.display = STAFF_DISPLAY
    return m, "Eye of Hollow - twisted void-steel staff, three violet claws gripping a glowing eye that looks every way."


# ---------------------------------------------------------------------------- PRISM SAGE (set staff)
def prism_sage_weapon():
    m = Model("prism_sage_weapon")
    white = ["parch.2", "parch.3", "parch.4", "parch.5"]
    gold = ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]
    m.add((7.5, -14, 7.5), (8.5, -12, 8.5), gold, name="butt_spike")
    m.add((6.5, -12, 6.5), (9.5, -10, 9.5), gold, name="butt_cap")
    m.add((7, -10, 7), (9, 19, 9), white, name="shaft")
    m.add((6.5, -3, 6.5), (9.5, 5, 9.5), None, faces=sides(wrap("cloth.2", "cloth.1"), up=solid("cloth.2"), down=solid("cloth.1")),
          name="grip")
    for y in (-4, 5, 11, 15):
        ring(m, y, 1.75, gold, name=f"band_{y}")
    ring(m, 18, 2, gold, name="collar")
    m.add((7.5, 19, 7.5), (8.5, 21, 8.5), gold, name="neck")
    # vertical gold ring (octagon in the XY plane) - an astrolabe band
    cy, r = 26.0, 5.0
    m.add((8 - 2, cy + r - 1, 7.5), (8 + 2, cy + r, 8.5), gold, name="ring_top")
    m.add((8 - 2, cy - r, 7.5), (8 + 2, cy - r + 1, 8.5), gold, name="ring_bottom")
    m.add((8 - r, cy - 2, 7.5), (8 - r + 1, cy + 2, 8.5), gold, name="ring_west")
    m.add((8 + r - 1, cy - 2, 7.5), (8 + r, cy + 2, 8.5), gold, name="ring_east")
    for i, (dx, dy) in enumerate(((-1, 1), (1, 1), (1, -1), (-1, -1))):
        x, y = 8 + dx * 3.5, cy + dy * 3.5
        m.add((x - 2.25, y - 0.5, 7.5), (x + 2.25, y + 0.5, 8.5), gold, rot=("z", -45 if dx * dy > 0 else 45, (x, y, 8)),
              name=f"ring_corner_{i}")
    # triangular prism: a box turned 45 deg about Z shows a diamond; spectral facets
    spec = {"w": "frost.2", "W": "cyan.5", "f": "frost.1", "c": "cyan.3",
            "r": "hp.2", "o": "fire.1", "y": "lightning.1", "g": "xp.2", "b": "mp.2", "v": "epic.2"}
    tri = grid(["Wwf", "wfc", "fcc"], spec)
    tri2 = grid(["roy", "ogb", "ybv"], spec)
    m.add((6.5, cy - 1.5, 6.5), (9.5, cy + 1.5, 9.5), None, rot=("z", 45, (8, cy, 8)), emission=13,
          faces={"north": tri, "south": tri, "east": tri2, "west": tri2, "up": tri2, "down": tri}, name="prism")
    # three spectral beads hanging inside the ring
    for i, (x, col) in enumerate(((6, "hp.2"), (8, "lightning.1"), (10, "mp.2"))):
        m.add((x - 0.5, cy - 4, 7.5), (x + 0.5, cy - 3, 8.5), None, emission=10, faces=all_faces(solid(col)), name=f"bead_{i}")
    m.add((7.5, cy + 5, 7.5), (8.5, cy + 6, 8.5), gold, name="finial")
    swap_xz(m)   # ring faces the viewer in the held poses (see swap_xz)
    m.display = STAFF_DISPLAY
    return m, "Prism Sage staff (set) - white-gold staff with set cloth, gold astrolabe ring holding a floating spectral prism."


def swap_xz(m, start=0):
    """Mirror boxes[start:] across the x=z diagonal (bell axis X -> Z). Used for the bellhammer heads so
    that the bell shows its profile (not its mouth) in the held poses: in the hand transforms the model's
    +X points along the view direction, +Z across it."""
    fmap = {"east": "south", "south": "east", "west": "north", "north": "west", "up": "up", "down": "down"}
    for b in m.boxes[start:]:
        b.frm = (b.frm[2], b.frm[1], b.frm[0])
        b.to = (b.to[2], b.to[1], b.to[0])
        tr = lambda g: ["".join(r[i] for r in g) for i in range(len(g[0]))] if isinstance(g, list) else g
        b.faces = {fmap[d]: (tr(v) if d in ("up", "down") else v) for d, v in b.faces.items()}
        b.tone = {fmap[d]: v for d, v in b.tone.items()}
        if b.rot:
            axis, ang, o = b.rot
            b.rot = ({"x": "z", "z": "x", "y": "y"}[axis], -ang, (o[2], o[1], o[0]))


# ---------------------------------------------------------------------------- bellhammers
def hammer_haft(m, ramp, grip, y_top=21, bands_ramp=None, wrap_cols=None, pommel=None):
    m.add((7, -8, 7), (9, y_top, 9), ramp, name="haft")
    if wrap_cols:
        m.add((6.5, -4, 6.5), (9.5, 6, 9.5), None, faces=sides(wrap(*wrap_cols), up=solid(wrap_cols[0]), down=solid(wrap_cols[1])),
              name="grip")
    if bands_ramp:
        ring(m, 6, 1.75, bands_ramp, name="grip_band_top")
        ring(m, -5, 1.75, bands_ramp, name="grip_band_bottom")
    if pommel:
        m.add((6.5, -10, 6.5), (9.5, -8, 9.5), pommel, name="pommel")
        m.add((7.5, -11, 7.5), (8.5, -10, 8.5), pommel, name="pommel_tip")


def dawn_bell():
    m = Model("dawn_bell")
    wood = ["wood.1", "wood.2", "wood.3", "parch.3"]
    gold = ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]
    holy = ["holy.0", "holy.1", "holy.2"]
    hammer_haft(m, wood, None, y_top=20, bands_ramp=gold, wrap_cols=("parch.4", "parch.2"), pommel=gold)
    ring(m, 18, 1.5, gold, h=2, name="socket")
    lip = bell_x(m, 2, 24, 8, gold, gold, mouth="gold.0", scale=0.85, name="bell", clapper=gold)
    # sunrise: rays fanning around the crown end
    rays(m, 2.5, 24, 8, 2.0, 2.5, holy, axis="x", n=8, name="ray", emission=12)
    m.add((1, 23, 7), (2, 25, 9), gold, name="crown_cap")
    swap_xz(m)
    m.display = HAMMER_DISPLAY
    return m, "Dawn Bell - pale ash haft with gold fittings, small gilded bell head ringed by dawn rays at the crown."


def mire_requiem():
    m = Model("mire_requiem")
    iron = ["ink.1", "ink.3", "ash.2", "ash.3"]
    rust = ["rust.0", "rust.1", "rust.2", "rust.3"]
    hammer_haft(m, iron, None, y_top=20, bands_ramp=rust, wrap_cols=("leather.1", "leather.0"), pommel=rust)
    ring(m, 17, 2, rust, h=3, name="socket")
    lip = bell_x(m, 1, 24, 8, rust, iron, mouth="ink.0", scale=1.0, name="bell", clapper=iron)
    # two small dead bells hanging on chains under the head
    for i, (x, drop) in enumerate(((4, 5), (8.5, 3.5))):
        y0 = 24 - 4
        m.add((x - 0.25, y0 - drop, 7.75), (x + 0.25, y0, 8.25), None, faces=sides(solid("ink.4")), name=f"chain_{i}")
        yb = y0 - drop
        m.add((x - 1, yb - 2, 7), (x + 1, yb, 9), rust, name=f"small_bell_{i}")
        m.add((x - 1.5, yb - 2.5, 6.5), (x + 1.5, yb - 2, 9.5), iron, name=f"small_lip_{i}")
    # rust spike on the crown side
    m.add((0, 23.5, 7.5), (1, 24.5, 8.5), iron, name="crown_spike")
    swap_xz(m)
    m.display = HAMMER_DISPLAY
    return m, "Mire Requiem - black iron haft, rusted funeral bell head with two dead bells swinging beneath on chains."


def last_toll():
    m = Model("last_toll")
    iron = ["ink.1", "ink.3", "ink.5", "ash.3"]
    gold = ["gold.1", "gold.2", "gold.3", "gold.4", "gold.5"]
    m.add((7, -10, 7), (9, 19, 9), iron, name="haft")
    m.add((6.5, -6, 6.5), (9.5, 6, 9.5), None, faces=sides(wrap("ink.4", "ink.2"), up=solid("ink.4"), down=solid("ink.2")), name="grip")
    for y in (-7, 6, 10, 14):
        ring(m, y, 1.75, gold, name=f"band_{y}")
    m.add((6.5, -12, 6.5), (9.5, -10, 9.5), gold, name="pommel")
    m.add((7.5, -14, 7.5), (8.5, -12, 8.5), gold, name="pommel_tip")
    ring(m, 17, 2.5, gold, h=3, name="socket")
    lip = bell_x(m, 0, 25, 8, gold, gold, mouth="ink.0", scale=1.25, name="bell", clapper=iron)
    # the crack: glowing resonance seam running across the bell body (on both faces)
    crack = grid(["..c.", ".cC.", ".C..", "cC..", "C..."], {"c": "cyan.4", "C": "cyan.5"})
    m.add((4.2, 22, 4.15), (8.2, 27, 4.25), None, faces={"north": crack}, emission=15, name="crack_n")
    m.add((4.2, 22, 11.75), (8.2, 27, 11.85), None, faces={"south": crack}, emission=15, name="crack_s")
    m.add((4.2, 28.6, 6), (7.2, 28.8, 9), None, faces={"up": grid(["..C", ".c.", "C.."], {"c": "cyan.4", "C": "cyan.5"})},
          emission=15, name="crack_up")
    m.add((-1.5, 24, 7), (0, 26, 9), gold, name="crown_spike")
    m.add((-3, 24.5, 7.5), (-1.5, 25.5, 8.5), gold, name="crown_point")
    swap_xz(m)
    m.display = HAMMER_DISPLAY
    return m, "Last Toll - black iron and gold haft, great gilded bell head split by a glowing resonance crack."


def ashen_choir_weapon():
    m = Model("ashen_choir_weapon")
    steel = ["ash.0", "ash.1", "ash.2", "ash.3"]
    holy = ["holy.0", "holy.1", "holy.2"]
    hammer_haft(m, steel, None, y_top=20, bands_ramp=["gold.1", "gold.2", "gold.3", "holy.1"],
                wrap_cols=("parch.4", "parch.2"), pommel=steel)
    ring(m, 17, 2, steel, h=3, name="socket")
    lip = bell_x(m, 2, 24, 8, steel, ["gold.1", "gold.2", "gold.3", "holy.1"], mouth="ink.0", scale=1.0, name="bell",
                 clapper=["gold.1", "gold.2", "gold.3", "holy.1"])
    # holy band around the waist + choir flame at the crown
    m.add((5.9, 20.9, 4.9), (6.9, 27.1, 11.1), ["gold.1", "gold.2", "gold.3", "holy.1"], name="waist_band")
    m.add((0.5, 23, 7), (2, 25, 9), None, emission=13,
          faces=sides(bands(["holy.2", "holy.1"]), up=solid("holy.2"), down=solid("holy.0")), name="flame_core")
    m.add((-1, 23.5, 7.5), (0.5, 24.5, 8.5), None, emission=11, faces=all_faces(solid("holy.1")), name="flame_tip")
    swap_xz(m)
    m.display = HAMMER_DISPLAY
    return m, "Ashen Choir bellhammer (set) - soot-steel haft and bell, white-gold bands, a holy flame at the crown."


MODELS = {"prism_heart": prism_heart, "ashen_hymn": ashen_hymn, "eye_of_hollow": eye_of_hollow,
          "prism_sage_weapon": prism_sage_weapon, "dawn_bell": dawn_bell, "mire_requiem": mire_requiem,
          "last_toll": last_toll, "ashen_choir_weapon": ashen_choir_weapon}



def main(argv):
    pal = load_palette()
    only = [a for a in argv if not a.startswith("-")]
    write = "--legacy-write" in argv
    from PIL import Image
    for ident, fn in MODELS.items():
        if only and ident not in only:
            continue
        m, comment = fn()
        m.build(pal)
        if write:
            write_model(m, MODEL_DIR / f"{ident}.json", f"resona:item/weapon/{ident}")
            p = SPRITES / f"{TEX_DIR}/{ident}.yml"
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(m.sprite_text(f"weapon/{ident} (3D) - {comment}"), encoding="utf-8")
        views = [render(m, pal, (0, 0, 0)), render(m, pal, (0, 90, 0)), render(m, pal, (25, -45, 0)),
                 render(m, pal, (-20, 30, 0)), render(m, pal, (60, 20, 0))]
        W = sum(v.width for v in views) + m.image.width * 6 + 40
        H = max(max(v.height for v in views), m.image.height * 6) + 16
        sheet = Image.new("RGBA", (W, H), (20, 18, 20, 255))
        x = 8
        for v in views:
            sheet.alpha_composite(v, (x, 8))
            x += v.width + 4
        sheet.alpha_composite(m.image.resize((m.image.width * 6, m.image.height * 6), Image.NEAREST), (x + 8, 8))
        PREVIEW.mkdir(parents=True, exist_ok=True)
        out = PREVIEW / f"3d_{ident}.png"
        sheet.save(out)
        print(out, f"{len(m.boxes)} elements, atlas {m.size}px")


if __name__ == "__main__":
    main(sys.argv[1:])
