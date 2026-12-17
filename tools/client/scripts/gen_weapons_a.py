#!/usr/bin/env python3
"""Generates the in-game QA scripts for weapons batch A (tools/client/scripts/weapons_a_*.yml).

    python3 tools/client/scripts/gen_weapons_a.py
    python3 tools/client/session.py --script tools/client/scripts/weapons_a_<group>_g<scale>.yml

Each script: real items via /rpgitem give (rolled rarity, tooltip) in the hotbar -> first-person
hold shots; a row of mannequins (player model, third-person right hand) holding the same items from
the front and from the side; the items lying on the ground and in item frames; the survival inventory
with a tooltip hovered per item. Captures: resourcepack/build/screens/weapons_a/<group>_g<scale>/.
The test platform (x/z 6000..6016, y 99) is built at the start and removed at the end.
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
W, H = 1280, 720
BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]
ILVL = dict(zip(BANDS, [5, 18, 30, 45, 60, 75, 90, 100]))
LEGEND = {"first_toll": 30, "frozen_vow": 45, "bellsplitter": 90, "whisper_of_wind": 30, "glass_tear": 60,
          "silent_volley": 90, "bellwarden_oath_weapon": 60, "windrunner_weapon": 60}
MAT = {"greatsword": "iron_sword", "sword_shield": "iron_sword", "daggers": "iron_sword", "bow": "bow"}

GROUPS = {
    "greatsword": [f"greatsword_{b}" for b in BANDS],
    "sword_shield": [f"sword_shield_{b}" for b in BANDS],
    "daggers": [f"daggers_{b}" for b in BANDS],
    "bow": [f"bow_{b}" for b in BANDS],
    "legendary": list(LEGEND),
}
PX, PY, PZ = 6008, 100, 6008


def material(item):
    if item.startswith("bow") or item in ("whisper_of_wind", "glass_tear", "silent_volley", "windrunner_weapon"):
        return "bow"
    return "iron_sword"


def level(item):
    if item in LEGEND:
        return LEGEND[item]
    return ILVL[item.rsplit("_", 1)[1]]


def stack(item):
    return (f'{{id:"minecraft:{material(item)}",count:1,components:{{"minecraft:item_model":"resona:weapon/{item}"}}}}')


def script(group, items, g):
    name = f"weapons_a/{group}_g{g}"
    steps = [
        {"wait_join": 300},
        {"server": ["fill -4 -63 -4 4 -63 4 grass_block keep",          # world spawn floor (void kills the QA player)
                    "gamerule spawn_mobs false", "forceload add 6000 6000 6016 6016",
                    "fill 6000 99 6000 6016 99 6016 grass_block", "fill 6000 100 6000 6016 106 6016 air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}", f"tp {{player}} {PX} {PY} {PZ} 0 10",
                    "gamemode creative {player}"]},
        {"wait": 8},
    ]
    if g == 2:
        # the QA account loses its character whenever the test server is reset: create one (clicks for
        # 1280x720 GUI 2, see qa_art_character.yml). Harmless in-world clicks when a character exists.
        steps += [{"click": {"button": "left", "x": 532, "y": 226}}, {"wait": 3},
                  {"click": {"button": "left", "x": 486, "y": 488}}, {"wait": 3},
                  {"click": {"button": "left", "x": 639, "y": 548}}, {"wait": 3},
                  {"click": {"button": "left", "x": 481, "y": 688}}, {"wait": 6}]
    steps += [
        {"wait": 14},                                               # character load may move the player
        {"click": {"button": "left", "x": W // 2, "y": 344}},     # respawn (lands on the platform spawnpoint)
        {"wait": 4},
        {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 10"]},
        {"wait": 6},
        {"click": {"button": "left", "x": W // 2, "y": 344}},
        {"wait": 3},
        {"server": ["gamemode creative {player}", "clear {player}", "time set noon", "weather clear",
                    f"tp {{player}} {PX} {PY} {PZ} 0 10"]},
        {"wait": 4},
        {"wait_world": 120},
        {"server": [f"rpgitem give {{player}} {it} {level(it)}" for it in items]},
        {"wait": 2},
    ]
    # first person
    platform = f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} grass_block"
    steps += [{"server": [platform, f"tp {{player}} {PX} {PY} {PZ} 0 10"]}, {"wait": 2}]
    for i, it in enumerate(items):
        steps += [{"key": str(i + 1)}, {"wait": 1.5}, {"screenshot": f"fp_{i + 1}_{it}"}]
    steps += [{"key": "9"}]
    # mannequins: a row facing the camera, 2.6 blocks away
    n = len(items)
    xs = [PX + 0.5 + (i - (n - 1) / 2) * 1.25 for i in range(n)]
    cmds = []
    for x, it in zip(xs, items):
        cmds.append(f"summon mannequin {x:.2f} {PY} {PZ + 4.2} {{Tags:[\"wa_qa\"],Rotation:[180f,0f],"
                    f"equipment:{{mainhand:{stack(it)}}}}}")
    steps += [{"server": [platform] + cmds}, {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 12"]}, {"wait": 3}, {"screenshot": "tp_front"}]
    steps += [{"server": ["execute as @e[tag=wa_qa] run data merge entity @s {Rotation:[90f,0f]}"]},
              {"wait": 2}, {"screenshot": "tp_side"}]
    steps += [{"server": ["execute as @e[tag=wa_qa] run data merge entity @s {Rotation:[-90f,0f]}"]},
              {"wait": 2}, {"screenshot": "tp_side_left"}]
    steps += [{"server": ["kill @e[tag=wa_qa]"]}]
    # ground items + item frames on a back wall
    cmds = [platform, f"tp {{player}} {PX} {PY} {PZ} 0 10", f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} stone"]
    for x, it in zip(xs, items):
        cmds.append(f"summon item {x:.2f} {PY} {PZ + 2.2} {{Tags:[\"wa_qa\"],PickupDelay:32767,Age:-32768,Item:{stack(it)}}}")
        cmds.append(f"summon item_frame {int(x // 1)} {PY + 1} {PZ + 4} {{Tags:[\"wa_qa\"],Facing:2b,Fixed:1b,Item:{stack(it)}}}")
    steps += [{"server": cmds}, {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 35"]}, {"wait": 3}, {"screenshot": "ground_frames"}]
    steps += [{"server": ["kill @e[tag=wa_qa]", f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} air"]}]
    # survival inventory + tooltips
    steps += [{"server": ["gamemode survival {player}"]}, {"wait": 1}, {"key": "e"}, {"wait": 2},
              {"move": [8, 8]}, {"screenshot": "inventory"}]
    left = (W / g - 176) / 2
    top = (H / g - 166) / 2
    for i, it in enumerate(items):
        x = int((left + 8 + 18 * i + 8) * g)
        y = int((top + 142 + 8) * g)
        steps += [{"move": [x, y]}, {"wait": 1}, {"screenshot": f"tooltip_{i + 1}_{it}"}]
    steps += [{"key": "Escape"}, {"wait": 1}]
    steps += [{"server": ["gamemode creative {player}", "clear {player}", "fill 6000 99 6000 6016 99 6016 air",
                          "forceload remove 6000 6000 6016 6016"]}]
    return {
        "name": name,
        "client": {"size": f"{W}x{H}", "gui_scale": g, "install_pack": "yes", "render_distance": 4,
                   "lang": "ko_kr", "username": "ResonaArtQA"},
        "server": {"op": True},
        "steps": steps,
    }


def main(argv=None):
    import argparse
    ap = argparse.ArgumentParser()
    ap.add_argument("--adhoc", nargs="*", help="write weapons_a_adhoc_g2.yml for these item ids only")
    a = ap.parse_args(argv)
    groups = {"adhoc": a.adhoc} if a.adhoc else GROUPS
    for group, items in groups.items():
        for g in ((2,) if a.adhoc else (2, 3)):
            doc = script(group, items, g)
            path = HERE / f"weapons_a_{group}_g{g}.yml"
            head = ("# GENERATED by tools/client/scripts/gen_weapons_a.py - weapons batch A in-game QA "
                    "(first person, mannequins, ground, item frames, inventory tooltips). Do not edit by hand.\n")
            path.write_text(head + yaml.safe_dump(doc, sort_keys=False, allow_unicode=True, width=200), encoding="utf-8")
            print(path.relative_to(HERE.parent.parent.parent))


if __name__ == "__main__":
    main()
