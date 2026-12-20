#!/usr/bin/env python3
"""Fully custom rig bodies for the mobs that still showed a vanilla body (user order 2026-12-20:
"바닐라모델을 이상하게쓰지말고 자체 제작을 해 몬스터").

Targets (55): the 22 shell (S) humanoids whose pose still read as vanilla (zombie arms-forward,
skeleton bow stance, piglin-brute stance), the 2 pillager crossbowmen (H+P), the 7 wolves (W layer),
the 10 part-only animals (P: goat 4, frog 4, polar bear 2), and (2026-12-20, second order
"온리 모델링만으로 자체제작") the last 14 base-swap mobs that still wore a shell + robe/dress part on a
visible piglin_brute / zombie_villager base: 7 melee (bandits, zealots, bell thief - weapon arm chop in
the attack frame, weapon in the fist) and 7 casters (witches, abyss priests, cantors, archbishop - both
arms raised in the cast/attack frame, bell sleeves, long skirt, and the censer/baton/crozier/ladle/bowl
baked into the rig so it follows the raised hand instead of floating at the zombie-villager hand point).
The 8th swapped caster, mirror_queen_isera, already had a hidden-base rig with a cast frame.

Every target gets a display-rig body (`mob_body/<id>_rig{,_a,_b,_atk}`) and `hide_base: true`;
the base entity remains only for AI/hitbox. Back/shoulder parts stay; the equipment shell layers are
removed from content so no vanilla-posed shell is drawn over the rig. Hand weapons are modelled into
the frames at the rig's own fist (mob_bodies_weapons.py) and 3D heads ride as `neck` parts, because a
hidden base still draws its equipment on the invisible vanilla bones (mob_bodies.md §6.11).

Art reuse: humanoid and wolf rigs sample their existing shell sprite (same colours/patterns, new
geometry and pose). Goats, frogs and bears are drawn from the region palette. Movement is frame
alternation (walk a/b, attack) as with the other rigs: quadruped diagonal leg swing + tail sway,
frog hop crouch/extend + tongue attack, bear rear-up attack, humanoid arm/leg swing with segmented
limbs. Crossbowmen keep an aiming stance in every frame with their own modelled crossbow.

Run: python3 tools/pack/art/mob_bodies_custom.py [--no-preview]
"""
from __future__ import annotations

import argparse
import math
import sys
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))

import mob_bodies_common as mb  # noqa: E402
import mob_bodies_weapons as weapons  # noqa: E402
from mob_bodies_common import Body, face_rects, HUMANOID, WOLF, flat, shade, ramp, over, pts  # noqa: E402

RP = ROOT / "resourcepack"
ITEMS = RP / "items" / "mob_bodies_custom.yml"
PREV = RP / "build" / "previews" / "mob_bodies" / "custom"
HEADER = "Fully custom rig bodies (mob_bodies_custom.py) - replaces vanilla-posed shells / wolf layer / part-only animals / swap shells+robes."

# id -> (kind, shell asset or None, note)
HUMANOIDS = {
    "scarecrow_sentinel": ("scarecrow", "mob_scarecrow"),
    "rusted_logger": ("zombie", "mob_rusted_logger"),
    "logger_veteran": ("zombie", "mob_logger_veteran"),
    "logger_foreman": ("brute", "mob_logger_foreman"),
    "dune_ghoul": ("zombie", "mob_dune_ghoul"),
    "dune_ghoul_waterbearer": ("zombie", "mob_dune_ghoul"),
    "rare_salt_widow": ("dress", "mob_salt_widow"),
    "rust_sentry": ("archer", "mob_rust_sentry"),
    "dune_sniper": ("archer", "mob_dune_sniper"),
    "hushed_knight": ("knight", "mob_hushed_knight"),
    "hushed_captain": ("knight", "mob_hushed_captain"),
    "silent_king_orvin": ("knight", "mob_orvin"),
    "frozen_chorister": ("robe", "mob_frozen_chorister"),
    "frostbitten_pilgrim": ("zombie", "mob_frostbitten_pilgrim"),
    "ash_bogkeeper": ("zombie", "mob_ash_bogkeeper"),
    "mire_hunter": ("brute", "mob_mire_hunter"),
    "ash_bellringer": ("robe", "mob_ash_bellringer"),
    "entranced_miner": ("zombie", "mob_entranced_miner"),
    "miner_foreman_lost": ("zombie", "mob_miner_foreman_lost"),
    "abyss_archer": ("archer", "mob_abyss_archer"),
    "hush_executioner": ("brute", "mob_hush_executioner"),
    "hush_vanguard": ("knight", "mob_hush_vanguard"),
    "field_bandit_archer": ("crossbow", None),
    "hush_crossbowman": ("crossbow", None),
    # last 14 visible-base swap mobs (shell + robe part on piglin_brute / zombie_villager)
    "field_bandit": ("melee", "mob_field_bandit"),
    "bandit_duelist": ("melee", "mob_bandit_duelist"),
    "bandit_captain": ("melee_brute", "mob_bandit_captain"),
    "bandit_king_bran": ("melee_brute", "mob_bandit_king_bran"),
    "hush_zealot": ("zealot", "mob_hush_zealot"),
    "zealot_flagellant": ("zealot", "mob_zealot_flagellant"),
    "rare_bell_thief": ("melee", "mob_bell_thief"),
    "mire_witch": ("caster", "mob_mire_witch"),
    "bog_matron_hessa": ("caster_boss", "mob_hessa"),
    "abyss_priest": ("caster", "mob_abyss_priest"),
    "abyss_hierarch": ("caster", "mob_abyss_hierarch"),
    "hush_cantor": ("caster", "mob_hush_cantor"),
    "grand_cantor": ("caster", "mob_grand_cantor"),
    "archbishop_serban": ("caster_boss", "mob_serban"),
}
WOLVES = ["cog_hound", "cog_hound_soot", "glass_jackal", "glass_jackal_spotted",
          "frost_wolf", "frost_wolf_black", "pack_alpha"]
GOATS = ["old_ram", "frosthorn_goat", "frosthorn_goat_screamer", "rare_old_horn"]
FROGS = ["plague_toad", "plague_toad_pale", "toad_mother", "rare_toad_king"]
BEARS = ["snow_stalker", "snow_stalker_elder"]
TARGETS = list(HUMANOIDS) + WOLVES + GOATS + FROGS + BEARS

ANGLES: dict[str, dict[str, float]] = {}  # chosen weapon angle per mob and frame (report)

CROSSBOW_COLOURS = {
    "field_bandit_archer": (ramp("leather", 0, 1, 2), ramp("parch", 1, 2, 3), "hp.1"),
    "hush_crossbowman": (ramp("ink", 1, 2, 3), ramp("dye_slate", 0, 1, 2), "gold.3"),
}
GOAT_COLOURS = {
    "old_ram": (ramp("parch", 2, 3, 4), ramp("leather", 1, 2, 3)),
    "frosthorn_goat": (ramp("hair_grey", 1, 2, 3), ramp("dye_slate", 1, 2, 3)),
    "frosthorn_goat_screamer": (ramp("hair_grey", 0, 1, 2), ramp("dye_slate", 0, 1, 2)),
    "rare_old_horn": (ramp("dye_linen", 1, 2, 3), ramp("hair_grey", 1, 2, 3)),
}
FROG_COLOURS = {
    "plague_toad": (ramp("dye_moss", 0, 1, 2), "dye_ochre.3"),
    "plague_toad_pale": (ramp("dye_moss", 1, 2, 3), "dye_ochre.2"),
    "toad_mother": (ramp("dye_moss", 0, 1, 2), "xp.2"),
    "rare_toad_king": (ramp("dye_moss", 0, 1, 2), "vio.3"),
}
BEAR_COLOURS = {
    "snow_stalker": ramp("dye_linen", 1, 2, 3),
    "snow_stalker_elder": ramp("hair_grey", 1, 2, 3),
}


# ============================================================================================ sprite sampling
def sprite_grid(name):
    """resourcepack/sprites/equipment/<name>.yml -> 32 rows of palette refs (or None)."""
    import yaml
    p = RP / "sprites" / "equipment" / f"{name}.yml"
    if not p.exists():
        return None
    d = yaml.safe_load(p.read_text(encoding="utf-8"))
    keys = d.get("keys") or {}
    rows = (d.get("pixels") or "").splitlines()
    return [[keys.get(ch) for ch in row.ljust(64, ".")[:64]] for row in rows[:32]]


def dominant(grid, fallback="ink.2"):
    c = Counter(r for row in grid for r in row if r) if grid else Counter()
    return c.most_common(1)[0][0] if c else fallback


FACE_MAP = {"north": "front", "south": "back", "west": "right", "east": "left", "up": "top", "down": "bottom"}


def sample_paint(grid, part, table=HUMANOID, fallback="ink.2"):
    """Paint function sampling a shell sprite part face-for-face (scaled to the box face)."""
    rects = face_rects(*table[part])
    dom = dominant(grid, fallback)

    def paint(face, x, y, w, h):
        if not grid:
            return dom
        u, v, rw, rh = rects[FACE_MAP[face]]
        sx = u + min(rw - 1, int(x * rw / max(1, w)))
        sy = v + min(rh - 1, int(y * rh / max(1, h)))
        r = grid[sy][sx] if sy < len(grid) else None
        if r:
            return r
        # nearest painted texel on the same face row, else the shell's dominant colour
        for dx in range(1, rw):
            for xx in (sx - dx, sx + dx):
                if u <= xx < u + rw and grid[sy][xx]:
                    return grid[sy][xx]
        return dom

    return paint


def limb(c, origin, length, width, paint, angle, name, key, end_paint=None, end_size=None):
    """A segmented limb hanging from origin, swung `angle` degrees about X (+ = forward, -Z)."""
    ox, oy, oz = origin
    hw = width / 2
    # model element rotation is capped at +-45; the upper segment uses the clamped angle and the
    # forearm is an axis-aligned box along the true direction (horizontal at 90 = aiming/reaching)
    upper = max(-45, min(45, angle))
    rot = ("x", upper, origin) if upper else None
    c.box((ox - hw, oy - length / 2, oz - hw), (ox + hw, oy, oz + hw), paint, rot=rot, name=name, key=key)
    a = math.radians(angle)
    ua = math.radians(upper)
    my, mz = oy - (length / 2) * math.cos(ua), oz - (length / 2) * math.sin(ua)
    kw = hw + 0.35
    c.box((ox - kw, my - 1.1, mz - kw), (ox + kw, my + 1.1, mz + kw), paint, name=name + "_joint", key=key + "_joint")
    seg = length / 2
    fy, fz = my - (seg / 2) * math.cos(a), mz - (seg / 2) * math.sin(a)
    fh = max(width, seg * abs(math.cos(a)))
    fd = max(width, seg * abs(math.sin(a)))
    c.box((ox - hw, fy - fh / 2, fz - fd / 2), (ox + hw, fy + fh / 2, fz + fd / 2), paint,
          name=name + "_fore", key=key + "_fore")
    ey, ez = my - seg * math.cos(a), mz - seg * math.sin(a)
    es = end_size or width
    c.box((ox - es / 2, ey - es / 2, ez - es / 2 - 0.6), (ox + es / 2, ey + es / 2, ez + es / 2 - 0.6),
          end_paint or paint, name=name + "_end", key=key + "_end")
    return (ox, ey, ez)


# ============================================================================================ humanoids
def humanoid(ident, kind, asset, pal, tex=128):
    grid = sprite_grid(asset) if asset else None
    legs_grid = sprite_grid(asset + "_legs") if asset else None
    wings_grid = sprite_grid(asset + "_wings") if asset else None
    if grid is None and ident in CROSSBOW_COLOURS:
        main, trim, accent = CROSSBOW_COLOURS[ident]
        body_p = over(shade(main), {"north": pts({(3, 2): accent, (4, 2): accent, (3, 3): accent, (4, 3): accent})})
        arm_p, leg_p = shade(main), shade(trim)
        dom = main[1]
    else:
        body_p = sample_paint(grid, "body")
        arm_p = sample_paint(grid, "arm")
        leg_p = sample_paint(legs_grid or grid, "leg")
        dom = dominant(grid)
    cape_p = sample_paint(wings_grid, "body") if wings_grid else None

    thin = kind in ("archer", "knight")
    wide = kind in ("brute", "melee_brute", "caster_boss")
    arm_w = 2.6 if thin else (4.2 if wide else 3.4)
    if kind in ("caster", "caster_boss"):
        arm_w = 3.6  # under the bell-sleeve cuffs
    leg_w = 3.0 if thin else (4.4 if wide else 3.8)
    chest_w = 7.6 if thin else (10.4 if wide else 9.2)

    b = Body(f"{ident}_rig", pal, f"{ident}: fully custom rig body (was vanilla-posed shell)",
             tex=tex)
    # frame -> (arm_l, arm_r, leg_l, leg_r) swing degrees; + forward
    if kind == "scarecrow":
        poses = {"main": (0, 0, 0, 0), "a": (0, 0, 22.5, -22.5), "b": (0, 0, -22.5, 22.5), "atk": (0, 0, 22.5, 0)}
    elif kind == "crossbow":
        poses = {"main": (67.5, 67.5, 22.5, -22.5), "a": (67.5, 67.5, -22.5, 22.5),
                 "b": (67.5, 67.5, 22.5, -22.5), "atk": (90, 90, 22.5, -22.5)}
    elif kind == "archer":
        poses = {"main": (22.5, -22.5, 22.5, -22.5), "a": (-22.5, 22.5, -22.5, 22.5),
                 "b": (22.5, -22.5, 22.5, -22.5), "atk": (90, 45, 22.5, -22.5)}
    elif kind in ("zombie", "dress", "robe"):
        poses = {"main": (45, 22.5, 22.5, -22.5), "a": (22.5, 45, -22.5, 22.5),
                 "b": (45, 22.5, 22.5, -22.5), "atk": (90, 90, 22.5, 0)}
    elif kind in ("melee", "melee_brute", "zealot"):
        # idle neutral, walk = opposite arm/leg swing, atk = weapon (right) arm chopped forward
        # horizontal with a lunge step and the left arm thrown back (the modelled weapon chops with it)
        poses = {"main": (0, 0, 0, 0), "a": (-22.5, 22.5, 22.5, -22.5),
                 "b": (22.5, -22.5, -22.5, 22.5), "atk": (-45, 90, 22.5, -22.5)}
    elif kind in ("caster", "caster_boss"):
        # idle holds the implement slightly forward, walk swings under the skirt,
        # atk/cast = BOTH arms raised up-forward (135 deg) - shown for the whole ability cast
        # (BodyRigs: cast != null) and on every basic-attack shot (MobBrain drive)
        poses = {"main": (22.5, 22.5, 0, 0), "a": (0, 22.5, 22.5, -22.5),
                 "b": (22.5, 0, -22.5, 22.5), "atk": (135, 135, 22.5, -22.5)}
    else:  # knight / brute: weapon arm swings
        poses = {"main": (22.5, -22.5, 22.5, -22.5), "a": (-22.5, 22.5, -22.5, 22.5),
                 "b": (22.5, -22.5, 22.5, -22.5), "atk": (45, 90, 22.5, -22.5)}

    for frame, (al, ar, ll, lr) in poses.items():
        b.pose(frame)
        lean = 22.5 if (kind in ("zombie", "dress") and frame != "atk") else 0
        # legs + boots
        limb(b, (8 - leg_w / 2 - 0.4, 12, 8), 12, leg_w, leg_p, ll, "leg_l", "leg")
        limb(b, (8 + leg_w / 2 + 0.4, 12, 8), 12, leg_w, leg_p, lr, "leg_r", "leg")
        # waist + chest (tapered, not a vanilla slab)
        b.box((8 - chest_w / 2 + 0.8, 11, 6.2), (8 + chest_w / 2 - 0.8, 17.5, 9.8), body_p, name="waist", key="waist")
        b.box((8 - chest_w / 2, 17, 5.6), (8 + chest_w / 2, 25, 10.4), body_p,
              rot=("x", lean, (8, 17, 8)) if lean else None, name="chest", key="chest")
        # shoulder pads / pauldrons
        for sx, nm in ((8 - chest_w / 2 - 0.7, "sh_l"), (8 + chest_w / 2 + 0.7, "sh_r")):
            b.box((sx - 1.5, 23.6, 6.1), (sx + 1.5, 25.9, 9.9), body_p, name=nm, key="shoulder")
        # neck stub under the 3D head
        b.box((6.4, 24.6, 6.4), (9.6, 27.4, 9.6), arm_p, name="neck", key="neck")
        if kind == "crossbow":
            # the pillager head item is only a hat: the rig carries its own masked face under it
            skin = ramp("skin_b", 1, 2, 3)
            face = over(shade(skin), {"north": pts({(1, 2): "ink.0", (4, 2): "ink.0",
                                                    (0, 4): dom, (1, 4): dom, (2, 4): dom, (3, 4): dom, (4, 4): dom, (5, 4): dom,
                                                    (0, 5): dom, (1, 5): dom, (2, 5): dom, (3, 5): dom, (4, 5): dom, (5, 5): dom})})
            b.box((4.9, 25.2, 4.9), (11.1, 31.4, 11.1), face, name="head", key="head")
        if kind == "scarecrow":
            # arms lashed along the cross pole, straw hands; the pitchfork is lashed to the right one
            hand_l, hand_r = (8 - 15 - 1.2, 24.8, 8), (8 + 15 + 1.2, 24.8, 8)
            for sgn, nm in ((-1, "arm_l"), (1, "arm_r")):
                x0 = 8 + sgn * 4
                x1 = 8 + sgn * 15
                b.box((min(x0, x1), 23.4, 6.6), (max(x0, x1), 26.2, 9.4), arm_p, name=nm, key="arm")
                b.box((min(x1, x1 + sgn * 2.4), 22.8, 6.2), (max(x1, x1 + sgn * 2.4), 26.8, 9.8),
                      shade(ramp("dye_ochre", 2, 3)), name=nm + "_straw", key="straw")
        else:
            hand_l = limb(b, (8 - chest_w / 2 - 0.9, 24.4, 8), 11.5, arm_w, arm_p, al, "arm_l", "arm")
            hand_r = limb(b, (8 + chest_w / 2 + 0.9, 24.4, 8), 11.5, arm_w, arm_p, ar, "arm_r", "arm")
        if kind in ("caster", "caster_boss", "zealot"):
            # long robe skirt to the ankles: four flared panels, legs swing in the gaps,
            # feet poke out under the hem on walk frames (replaces the old static robe part)
            for i, (px, pz, rot) in enumerate(((8, 4.6, ("x", 22.5, (8, 13.5, 5.4))),
                                               (8, 11.4, ("x", -22.5, (8, 13.5, 10.6))),
                                               (2.8, 8, ("z", 22.5, (3.4, 13.5, 8))),
                                               (13.2, 8, ("z", -22.5, (12.6, 13.5, 8))))):
                w = 6.4 if i < 2 else 1.4
                d = 1.4 if i < 2 else 6.4
                b.box((px - w / 2, 1.4, pz - d / 2), (px + w / 2, 13.8, pz + d / 2),
                      body_p, rot=rot, name=f"skirt{i}", key="skirt")
            # hem trim band on the front panel
            b.box((5.2, 1.2, 1.6), (10.8, 2.6, 3.0), shade(ramp("gold", 1, 2, 3)) if kind == "zealot"
                  else body_p, rot=("x", 22.5, (8, 13.5, 5.4)), name="hem", key="hem")
        elif kind in ("dress", "robe", "knight") or cape_p:
            # tattered skirt / robe panels around the hips
            for i, (px, pz, rot) in enumerate(((8, 5.2, ("x", 22.5, (8, 13, 5.6))),
                                               (8, 10.8, ("x", -22.5, (8, 13, 10.4))),
                                               (3.4, 8, ("z", 22.5, (3.8, 13, 8))),
                                               (12.6, 8, ("z", -22.5, (12.2, 13, 8))))):
                w = 4.6 if i < 2 else 1.2
                d = 1.2 if i < 2 else 4.6
                b.box((px - w / 2, 5.5, pz - d / 2), (px + w / 2, 13.5, pz + d / 2),
                      cape_p or body_p, rot=rot, name=f"skirt{i}", key="skirt")
        if cape_p:
            # back cloak panel (the old wings layer, now geometry)
            b.box((3.6, 8, 10.2), (12.4, 25.4, 11.4), cape_p, rot=("x", -22.5, (8, 25, 10.4)),
                  name="cloak", key="cloak")
        if kind == "archer":
            # rib slats across the chest front
            for i in range(3):
                y = 19 + i * 2.2
                b.box((5.2, y, 5.0), (10.8, y + 1.1, 5.7), shade(ramp("dye_linen", 1, 2, 3)),
                      name=f"rib{i}", key="rib")
        if kind in ("melee", "melee_brute", "zealot", "caster", "caster_boss"):
            accents(b, ident, kind, frame, hand_l, hand_r, (al, ar))
        # the mob's weapon / held object, modelled into the frame at the rig's own fist (no hand item on the base)
        grip = lambda h: (h[0], h[1], h[2] - 0.6)  # noqa: E731 - the fist box sits 0.6 forward of the limb end
        w = weapons.draw(b, ident, frame, grip(hand_l), grip(hand_r), (al, ar), CROSSBOW_COLOURS.get(ident))
        if w is not None:
            ANGLES.setdefault(ident, {})[frame] = w
    return b


def _front(b, x0, x1, y0, y1, paint, name, z=4.85):
    """Flat accent panel on the chest front (chest box front face is z=5.6, facing -Z)."""
    b.box((x0, y0, z), (x1, y1, z + 0.85), paint, name=name, key=name)


def _implement(b, kind, hand, angle):
    """Caster implement baked into the rig at the right hand, following the arm angle.

    Replaces the main_hand equipment item: on the hidden zombie_villager base the held item
    would float at the vanilla zombie arms-forward hand point, disconnected from the rig arm.
    """
    hx, hy, hz = hand
    a = math.radians(angle)
    # unit vector along the forearm, shoulder -> hand
    dy, dz = -math.cos(a), -math.sin(a)
    if kind == "censer":
        # chain hangs from the fist by gravity in every frame, ball below with a void glow core
        for i in range(3):
            b.box((hx - 0.35, hy - 1.6 - i * 1.3, hz - 1.0), (hx + 0.35, hy - 0.6 - i * 1.3, hz - 0.3),
                  shade(ramp("steel", 0, 1, 2)), name=f"chain{i}", key="chain")
        b.box((hx - 1.5, hy - 7.6, hz - 2.1), (hx + 1.5, hy - 4.9, hz + 0.8),
              shade(ramp("steel", 1, 2, 3)), name="censer", key="censer")
        b.box((hx - 0.8, hy - 6.9, hz - 2.5), (hx + 0.8, hy - 5.6, hz - 2.0),
              flat("vio.3"), name="censer_glow", key="censer_glow", glow=12)
    elif kind in ("baton", "crozier", "ladle"):
        length = {"baton": 7.5, "crozier": 9.5, "ladle": 8.5}[kind]  # crozier capped: raised hand + shaft must stay <= 32
        # stepped shaft along the forearm direction, past the fist
        for i in range(4):
            t = -2.0 + i * (length / 4)
            cx, cy, cz = hx, hy + dy * t, hz - 0.6 + dz * t
            b.box((cx - 0.55, cy - 1.5, cz - 0.55), (cx + 0.55, cy + 1.5, cz + 0.55),
                  shade(ramp("wood", 1, 2, 3)) if kind == "ladle" else shade(ramp("gold", 1, 2, 3)),
                  name=f"shaft{i}", key="shaft")
        tx, ty, tz = hx, hy + dy * (length - 1.5), hz - 0.6 + dz * (length - 1.5)
        if kind == "ladle":
            b.box((tx - 1.7, ty - 1.0, tz - 1.7), (tx + 1.7, ty + 0.6, tz + 1.7),
                  shade(ramp("steel", 1, 2, 3)), name="ladle_cup", key="ladle_cup")
            b.box((tx - 1.1, ty + 0.4, tz - 1.1), (tx + 1.1, ty + 1.1, tz + 1.1),
                  flat("fire.1"), name="ladle_ember", key="ladle_ember", glow=15)
        else:  # bell head
            b.box((tx - 1.6, ty - 1.8, tz - 1.6), (tx + 1.6, ty + 1.4, tz + 1.6),
                  shade(ramp("gold", 2, 3, 4)), name="bell_head", key="bell_head")
            b.box((tx - 0.7, ty + 1.2, tz - 0.7), (tx + 0.7, ty + 1.8, tz + 0.7),
                  flat("vio.3"), name="bell_glow", key="bell_glow", glow=10)
    elif kind == "bowl":
        hx, hy, hz = hand
        b.box((hx - 2.2, hy - 0.8, hz - 2.8), (hx + 2.2, hy + 0.5, hz + 1.6),
              shade(ramp("wood", 1, 2, 3)), name="bowl", key="bowl")
        b.box((hx - 1.6, hy + 0.3, hz - 2.2), (hx + 1.6, hy + 1.0, hz + 1.0),
              flat("xp.1"), name="bowl_brew", key="bowl_brew", glow=8)


def accents(b, ident, kind, frame, hand_l, hand_r, angles):
    """Identity details of the 14 swap mobs, carried over from their robe/dress parts and shells."""
    gold = shade(ramp("gold", 1, 2, 3))
    vio = shade(ramp("vio", 1, 2, 3))
    steel = shade(ramp("steel", 1, 2, 3))
    linen = shade(ramp("dye_linen", 1, 2, 3))
    leather = shade(ramp("leather", 0, 1, 2))
    # belt on every one of the 14 (the shell's waist line, now geometry)
    b.box((3.9, 12.2, 5.2), (12.1, 13.8, 10.8), leather, name="belt", key="belt")
    if kind in ("caster", "caster_boss"):
        # bell-sleeve cuffs around both wrists
        for hand, nm in ((hand_l, "cuff_l"), (hand_r, "cuff_r")):
            hx, hy, hz = hand
            b.box((hx - 2.7, hy - 2.2, hz - 3.2), (hx + 2.7, hy + 2.2, hz + 2.2),
                  shade(ramp("ink", 1, 2, 3)), name=nm, key="cuff")
    if ident == "field_bandit":
        b.box((4.6, 15.5, 4.85), (11.4, 17.3, 5.7), leather, rot=("z", 22.5, (8, 16.4, 5.2)),
              name="strap", key="strap")
        _front(b, 7.3, 8.7, 12.4, 13.6, gold, "buckle")
    elif ident == "bandit_duelist":
        _front(b, 4.4, 11.6, 14.6, 16.4, shade(ramp("dye_moss", 1, 2, 3)), "sash")
        _front(b, 7.3, 8.7, 12.4, 13.6, steel, "buckle")
    elif ident == "bandit_captain":
        _front(b, 4.2, 11.8, 18.5, 24.6, steel, "cuirass")
        _front(b, 4.4, 11.6, 14.8, 16.6, shade(ramp("hp", 0, 1, 2)), "sash")
        _front(b, 7.2, 8.8, 12.3, 13.7, gold, "buckle")
    elif ident == "bandit_king_bran":
        _front(b, 4.0, 12.0, 22.8, 25.4, shade(ramp("parch", 2, 3, 4)), "fur_collar")
        _front(b, 7.0, 9.0, 12.2, 13.8, gold, "buckle")
        for sx in (4.6, 11.4):
            b.box((sx - 0.8, 14.5, 4.9), (sx + 0.8, 16.1, 5.7), gold, name="coin", key="coin")
    elif ident in ("hush_zealot", "zealot_flagellant"):
        _front(b, 7.5, 8.5, 13.8, 24.8, gold, "gold_seam")       # the robe's gold centre seam
        b.box((3.9, 12.2, 5.2), (12.1, 13.8, 10.8), vio, name="vio_belt", key="vio_belt")
        if ident == "zealot_flagellant":
            for i, x in enumerate((5.6, 8.0, 10.4)):              # scourge stripes on the back
                b.box((x - 0.55, 15.0, 10.3), (x + 0.55, 24.2, 11.15),
                      shade(ramp("hp", 0, 1, 2)), name=f"stripe{i}", key="stripe")
    elif ident == "rare_bell_thief":
        for i, x in enumerate((5.4, 8.0, 10.6)):                  # stolen bells on the belt
            b.box((x - 0.85, 10.6, 4.7), (x + 0.85, 12.3, 6.2), gold, name=f"bell{i}", key="bell")
    elif ident == "mire_witch":
        _front(b, 5.0, 11.0, 9.5, 20.5, shade(ramp("parch", 1, 2, 3)), "apron", z=4.4)
        for i, (x, c) in enumerate(((4.3, "cyan.2"), (11.7, "xp.1"))):  # potion bottles at the belt
            b.box((x - 0.8, 10.2, 5.0), (x + 0.8, 12.6, 6.6), flat(c), name=f"bottle{i}",
                  key="bottle", glow=6)
        _implement(b, "bowl", hand_l, angles[0])
    elif ident == "bog_matron_hessa":
        _front(b, 4.8, 11.2, 9.0, 21.0, linen, "apron", z=4.4)
        _front(b, 5.6, 10.4, 21.0, 24.6, shade(ramp("ash", 0, 1, 2)), "shawl")
        _implement(b, "ladle", hand_r, angles[1])
    elif ident in ("abyss_priest", "abyss_hierarch"):
        silver = shade(ramp("dye_slate", 1, 2, 3))
        _front(b, 5.7, 7.1, 12.5, 24.8, silver, "stole_l")        # slate stole strips
        _front(b, 8.9, 10.3, 12.5, 24.8, silver, "stole_r")
        for i, (x, y) in enumerate(((8, 22.6), (6.6, 21.2), (9.4, 21.2), (8, 19.8))):  # ring emblem
            _front(b, x - 0.6, x + 0.6, y - 0.6, y + 0.6, flat("vio.2"), f"ring{i}", z=4.6)
        if ident == "abyss_hierarch":
            b.box((3.4, 6.0, 10.6), (12.6, 25.2, 11.8), shade(ramp("ink", 1, 2, 3)),
                  rot=("x", -22.5, (8, 25, 10.8)), name="cape", key="cape")
        _implement(b, "censer", hand_r, angles[1])
    elif ident in ("hush_cantor", "grand_cantor"):
        _front(b, 5.7, 7.1, 12.5, 24.8, vio, "stole_l")
        _front(b, 8.9, 10.3, 12.5, 24.8, vio, "stole_r")
        for i in range(3):                                        # gold bell buttons
            _front(b, 7.45, 8.55, 16.5 + i * 3.0, 17.6 + i * 3.0, gold, f"button{i}", z=4.6)
        if ident == "grand_cantor":
            b.box((3.4, 6.0, 10.6), (12.6, 25.2, 11.8), vio,
                  rot=("x", -22.5, (8, 25, 10.8)), name="cape", key="cape")
            _implement(b, "baton", hand_r, angles[1])
    elif ident == "archbishop_serban":
        _front(b, 5.2, 10.8, 17.5, 24.8, vio, "vestment")
        _front(b, 5.7, 7.1, 12.5, 24.8, gold, "stole_l", z=4.55)
        _front(b, 8.9, 10.3, 12.5, 24.8, gold, "stole_r", z=4.55)
        _front(b, 7.45, 8.55, 20.2, 22.4, gold, "bell_crest", z=4.5)
        _implement(b, "crozier", hand_r, angles[1])


# ============================================================================================ quadrupeds
def quadruped(b, frame, body_p, leg_p, head_p, *, body_y=7.5, body_w=6.4, body_l=11, leg_h=7.5,
              head_drop=0.0, tail_up=22.5, swing=22.5, ears=True, snout=3.4, mane_p=None, eye="ink.0", leg_w=2.3):
    """One quadruped frame: feet y=0, front -Z, x centred 8. Walk frames swing diagonal legs."""
    phase = {"main": 0, "a": 1, "b": -1, "atk": 0}[frame]
    dip = -1.2 if frame == "atk" else 0
    # torso: chest + rump, slightly tapered
    b.box((8 - body_w / 2, body_y - 2.6 + dip, 8 - body_l / 2), (8 + body_w / 2, body_y + 2.6 + dip, 8 + body_l / 2 - 2),
          body_p, name="chest", key="chest")
    b.box((8 - body_w / 2 + 0.5, body_y - 2.2 + dip, 8 + body_l / 2 - 3.4), (8 + body_w / 2 - 0.5, body_y + 2.4 + dip, 8 + body_l / 2),
          body_p, name="rump", key="rump")
    if mane_p:
        b.box((8 - body_w / 2 - 0.7, body_y - 1.4 + dip, 8 - body_l / 2 - 0.4),
              (8 + body_w / 2 + 0.7, body_y + 3.6 + dip, 8 - body_l / 2 + 3.6), mane_p, name="mane", key="mane")
    # neck + head + snout + ears + eyes
    hy = body_y + 1.6 + dip - head_drop
    hz = 8 - body_l / 2 - 2.2
    b.box((8 - 2.1, hy - 2.4, hz - 1), (8 + 2.1, hy + 2.2, hz + 2.6), head_p, name="head", key="head")
    b.box((8 - 1.3, hy - 2.2, hz - 1 - snout), (8 + 1.3, hy + 0.2, hz - 0.8), head_p, name="snout", key="snout")
    b.box((8 - 0.8, hy - 1.1, hz - 1.2 - snout), (8 + 0.8, hy + 0.1, hz - 0.6 - snout),
          flat("ink.1"), name="nose", key="nose")
    if ears:
        for sx, nm in ((8 - 1.9, "ear_l"), (8 + 1.9, "ear_r")):
            b.box((sx - 0.75, hy + 2.0, hz + 0.6), (sx + 0.75, hy + 4.4, hz + 1.9), head_p,
                  rot=("z", 22.5 if sx < 8 else -22.5, (sx, hy + 2.0, hz + 1.2)), name=nm, key="ear")
    for sx in (8 - 1.35, 8 + 1.35):
        b.box((sx - 0.42, hy + 0.35, hz - 1.35), (sx + 0.42, hy + 1.2, hz - 0.95),
              flat(eye), name="eye", key="eye", glow=6)
    # tail: two segments, sways with the walk phase
    sway = phase * 22.5
    tz = 8 + body_l / 2
    b.box((7.1, body_y + 0.6 + dip, tz - 0.4), (8.9, body_y + 2.4 + dip, tz + 3.4), body_p,
          rot=("x", -tail_up, (8, body_y + 1.4 + dip, tz)), name="tail", key="tail")
    b.box((7.3, body_y - 0.6 + dip, tz + 2.6), (8.7, body_y + 1.6 + dip, tz + 5.2), mane_p or body_p,
          rot=("z", sway, (8, body_y + 1.0 + dip, tz + 2.8)) if sway else None, name="tail_tip", key="tail_tip")
    # legs: diagonal pairs swing together
    for (lx, lz, ph, nm) in ((8 - body_w / 2 + 1.1, 8 - body_l / 2 + 1.6, 1, "leg_fl"),
                             (8 + body_w / 2 - 1.1, 8 - body_l / 2 + 1.6, -1, "leg_fr"),
                             (8 - body_w / 2 + 1.1, 8 + body_l / 2 - 1.8, -1, "leg_bl"),
                             (8 + body_w / 2 - 1.1, 8 + body_l / 2 - 1.8, 1, "leg_br")):
        ang = swing * phase * ph if frame in ("a", "b") else (22.5 if frame == "atk" and ph > 0 else 0)
        limb(b, (lx, leg_h, lz), leg_h, leg_w, leg_p, ang, nm, "leg", end_size=leg_w + 0.5)


def wolf(ident, pal):
    grid = sprite_grid(f"mob_{ident}_wolf")
    body_p = sample_paint(grid, "body", WOLF)
    leg_p = sample_paint(grid, "leg", WOLF)
    head_p = sample_paint(grid, "head", WOLF)
    mane_p = sample_paint(grid, "mane", WOLF)
    eye = "fire.1" if ident.startswith("cog") else ("cyan.3" if "frost" in ident or ident == "pack_alpha" else "gold.3")
    b = Body(f"{ident}_rig", pal, f"{ident}: fully custom wolf rig (was wolf_body layer on vanilla wolf)", tex=128)
    for frame in ("main", "a", "b", "atk"):
        b.pose(frame)
        quadruped(b, frame, body_p, leg_p, head_p, body_y=8.2, body_w=6.2, body_l=11.5, leg_h=7.6,
                  head_drop=2.6 if frame == "atk" else 0, mane_p=mane_p, eye=eye)
        if ident.startswith("glass_jackal"):
            # glass shards along the spine
            for i in range(4):
                z = 3.6 + i * 2.6
                b.box((7.5, 10.6, z), (8.5, 13.4 - i * 0.5, z + 1.1), shade(ramp("cyan", 2, 3, 4)),
                      rot=("x", -22.5, (8, 10.6, z + 0.5)), name=f"shard{i}", key="shard")
        if ident in ("cog_hound", "cog_hound_soot", "pack_alpha"):
            # studded collar ring at the neck
            b.box((4.9, 6.4, 1.2), (11.1, 11.6, 2.6), shade(ramp("steel", 0, 1, 2)), name="collar", key="collar")
    return b


def goat(ident, pal):
    wool, dark = GOAT_COLOURS[ident]
    body_p = over(shade(wool), {"east": lambda x, y, w, h: wool[0] if (x + y) % 3 == 0 else None,
                                "west": lambda x, y, w, h: wool[0] if (x + y) % 3 == 0 else None})
    leg_p, head_p = shade(dark), shade(wool)
    b = Body(f"{ident}_rig", pal, f"{ident}: fully custom goat rig (was vanilla goat + horn parts)", tex=128)
    for frame in ("main", "a", "b", "atk"):
        b.pose(frame)
        quadruped(b, frame, body_p, leg_p, head_p, body_y=11.5, body_w=7.4, body_l=12.5, leg_h=11,
                  head_drop=4.5 if frame == "atk" else 0, tail_up=45, snout=2.6, eye="ink.0")
        # woolly back layer + beard (existing horn/fleece parts stay on top)
        b.box((4.6, 13.6, 2.6), (11.4, 16.2, 13.6), body_p, name="wool", key="wool")
        b.box((7.2, 8.6, -0.6), (8.8, 11.6, 0.8), shade(dark), name="beard", key="beard")
    return b


def frog(ident, pal):
    skin, accent = FROG_COLOURS[ident]
    body_p = over(shade(skin), {"up": lambda x, y, w, h: accent if (x * 7 + y * 3) % 11 == 0 else None})
    belly_p = shade(ramp("dye_linen", 1, 2, 3))
    b = Body(f"{ident}_rig", pal, f"{ident}: fully custom toad rig (was vanilla frog + back parts)", tex=128)
    for frame in ("main", "a", "b", "atk"):
        b.pose(frame)
        hop = 1.6 if frame == "a" else 0          # a = airborne extend, b/main = crouch
        squash = -0.8 if frame in ("main", "b") else 0
        y = 2.6 + hop + squash
        # wide squat body + belly + head merged in front
        b.box((2.8, y, 4.2), (13.2, y + 4.6, 13.4), body_p, name="body", key="body")
        b.box((4.0, y - 0.7, 3.4), (12.0, y + 2.2, 6.4), belly_p, name="belly", key="belly")
        b.box((4.2, y + 2.4, 1.6), (11.8, y + 5.6, 5.6), body_p, name="head", key="head")
        # mouth line
        b.box((4.6, y + 2.9, 1.2), (11.4, y + 3.5, 1.8), flat("ink.1"), name="mouth", key="mouth")
        # eye bumps with accent eyes
        for sx in (5.6, 10.4):
            b.box((sx - 1.5, y + 5.2, 2.2), (sx + 1.5, y + 7.4, 5.0), body_p, name="eye_bump", key="eye_bump")
            b.box((sx - 0.7, y + 5.9, 1.7), (sx + 0.7, y + 7.0, 2.4), flat(accent), name="eye", key="eye", glow=5)
        # hind thighs folded at the sides + webbed feet; front legs
        ext = 3.2 if frame == "a" else 0
        for sgn, nm in ((-1, "hind_l"), (1, "hind_r")):
            cx = 8 + sgn * 5.6
            b.box((cx - 1.9, y - 1.4, 8.6), (cx + 1.9, y + 3.4, 13.8), body_p, name=nm, key="hind")
            b.box((cx - 1.7, 0.1 + hop * 0.4, 6.4 - ext * 0.2), (cx + 1.7, 1.1 + hop * 0.4, 10.6 + ext),
                  body_p, name=nm + "_foot", key="foot")
            fx = 8 + sgn * 3.6
            limb(b, (fx, y + 1.2, 4.6), y + 1.2, 2.0, body_p, 22.5 if frame == "a" else 0, nm + "_front", "front")
        if frame == "atk":
            # tongue lash
            b.box((7.4, y + 2.9, -6.5), (8.6, y + 3.7, 1.6), shade(ramp("hp", 1, 2, 3)), name="tongue", key="tongue")
    return b


def bear(ident, pal):
    fur = BEAR_COLOURS[ident]
    body_p = over(shade(fur), {"east": lambda x, y, w, h: fur[0] if (x + y) % 4 == 0 else None,
                               "west": lambda x, y, w, h: fur[0] if (x + y) % 4 == 0 else None})
    b = Body(f"{ident}_rig", pal, f"{ident}: fully custom bear rig (was vanilla polar bear + parts)", tex=128)
    for frame in ("main", "a", "b", "atk"):
        b.pose(frame)
        if frame == "atk":
            # rear up: front lifted, forelegs raised (existing mask/mane parts stay)
            quadruped(b, frame, body_p, body_p, body_p, body_y=11.5, body_w=10.4, body_l=15, leg_h=8,
                      head_drop=-2.0, snout=3.8, eye="ink.0", leg_w=3.6)
            for sx, nm in ((4.6, "raise_l"), (11.4, "raise_r")):
                limb(b, (sx, 15.5, 2.4), 8.5, 3.4, body_p, 67.5, nm, "raise", end_size=4.0)
        else:
            quadruped(b, frame, body_p, body_p, body_p, body_y=9.8, body_w=10.4, body_l=15, leg_h=8.2,
                      snout=3.8, eye="ink.0", leg_w=3.6)
            # shoulder hump
            b.box((4.2, 12.2, 1.8), (11.8, 15.2, 7.4), body_p, name="hump", key="hump")
    return b


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--no-preview", action="store_true")
    a = ap.parse_args()
    pal = mb.palette()
    bodies = []
    for ident, (kind, asset) in HUMANOIDS.items():
        try:
            bodies.append(humanoid(ident, kind, asset, pal))
        except ValueError as e:  # atlas full (a carried weapon adds faces): next atlas size
            if "atlas full" not in str(e):
                raise
            bodies.append(humanoid(ident, kind, asset, pal, tex=256))
    bodies += [wolf(i, pal) for i in WOLVES]
    bodies += [goat(i, pal) for i in GOATS]
    bodies += [frog(i, pal) for i in FROGS]
    bodies += [bear(i, pal) for i in BEARS]
    assert len(bodies) == 55, len(bodies)
    mb.write_bodies(bodies, ITEMS, HEADER)
    if not a.no_preview:
        PREV.mkdir(parents=True, exist_ok=True)
        for i in range(0, len(bodies), 6):
            mb.body_sheet(bodies[i:i + 6], PREV / f"custom_{i // 6 + 1}.png")
    print(f"wrote {len(bodies)} custom rig bodies ({sum(len(b.frames) for b in bodies)} frames)")


if __name__ == "__main__":
    main()
