#!/usr/bin/env python3
"""Generates the in-game QA script for weapons batch C (lasher / dancer): tools/client/scripts/weapons_c_g2.yml.

    python3 tools/client/scripts/gen_weapons_c.py
    python3 tools/client/session.py --script tools/client/scripts/weapons_c_g2.yml

One session, five groups (whip, chain_sickle, war_fan, twin_fans, legendary). Per group: real items via
/rpgitem give in the hotbar -> first-person hold shots; mannequins (player model, third-person right
hand) holding the same items from the front and both sides; the items on the ground and in item frames;
the survival inventory with a tooltip hovered per item. Last, the FX display models (fx/twin_fan,
fx/tornado, fx/wind_crescent) as spinning item displays. Captures: resourcepack/build/screens/weapons_c/g2/.

A fresh username each run gets a new character through the select screen (clicks for 1280x720, GUI 2,
six-class list). The test platform (x/z 6000..6016, y 99) is built at the start and removed at the end.
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
W, H, G = 1280, 720, 2
BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]
ILVL = dict(zip(BANDS, [5, 18, 30, 45, 60, 75, 90, 100]))
LEGEND = {"dune_thunder": 30, "breaking_note": 90, "mire_reaper": 60, "pilgrims_breeze": 30, "snowfall_duet": 60,
          "last_dance": 90}
MAT = {"whip": "leather", "chain_sickle": "diamond_hoe", "war_fan": "feather", "twin_fans": "paper",
       "dune_thunder": "leather", "breaking_note": "leather", "mire_reaper": "diamond_hoe",
       "pilgrims_breeze": "feather", "snowfall_duet": "paper", "last_dance": "feather"}
GROUPS = {
    "whip": [f"whip_{b}" for b in BANDS],
    "chain_sickle": [f"chain_sickle_{b}" for b in BANDS],
    "war_fan": [f"war_fan_{b}" for b in BANDS],
    "twin_fans": [f"twin_fans_{b}" for b in BANDS],
    "legendary": list(LEGEND),
}
PX, PY, PZ = 6008, 100, 6008


def material(item):
    for k, v in MAT.items():
        if item.startswith(k):
            return v
    return "paper"


def level(item):
    return LEGEND.get(item) or ILVL[item.rsplit("_", 1)[1]]


def stack(item, model=None):
    return (f'{{id:"minecraft:{material(item)}",count:1,components:{{"minecraft:item_model":"resona:{model or "weapon/" + item}"}}}}')


def group_steps(group, items):
    platform = f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} grass_block"
    steps = [{"server": ["gamemode creative {player}", "clear {player}", platform, f"tp {{player}} {PX} {PY} {PZ} 0 10"]},
             {"wait": 1},
             {"server": [f"rpgitem give {{player}} {it} {level(it)}" for it in items]},
             {"wait": 2}]
    for i, it in enumerate(items):
        steps += [{"key": str(i + 1)}, {"wait": 1.5}, {"screenshot": f"{group}_fp_{i + 1}_{it}"}]
    steps += [{"key": "9"}]
    n = len(items)
    xs = [PX + 0.5 + (i - (n - 1) / 2) * 1.25 for i in range(n)]
    cmds = [platform]
    for x, it in zip(xs, items):
        cmds.append(f"summon mannequin {x:.2f} {PY} {PZ + 4.2} {{Tags:[\"wc_qa\"],Rotation:[180f,0f],"
                    f"equipment:{{mainhand:{stack(it)}}}}}")
    steps += [{"server": cmds}, {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 12"]}, {"wait": 3},
              {"screenshot": f"{group}_tp_front"}]
    steps += [{"server": ["execute as @e[tag=wc_qa] run data merge entity @s {Rotation:[90f,0f]}"]},
              {"wait": 2}, {"screenshot": f"{group}_tp_side"}]
    steps += [{"server": ["execute as @e[tag=wc_qa] run data merge entity @s {Rotation:[-90f,0f]}"]},
              {"wait": 2}, {"screenshot": f"{group}_tp_side_left"}]
    steps += [{"server": ["kill @e[tag=wc_qa]"]}]
    cmds = [platform, f"tp {{player}} {PX} {PY} {PZ} 0 10", f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} stone"]
    for x, it in zip(xs, items):
        cmds.append(f"summon item {x:.2f} {PY} {PZ + 2.2} {{Tags:[\"wc_qa\"],PickupDelay:32767,Age:-32768,Item:{stack(it)}}}")
        cmds.append(f"summon item_frame {int(x // 1)} {PY + 1} {PZ + 4} {{Tags:[\"wc_qa\"],Facing:2b,Fixed:1b,Item:{stack(it)}}}")
    steps += [{"server": cmds}, {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 35"]}, {"wait": 3},
              {"screenshot": f"{group}_ground_frames"}]
    steps += [{"server": ["kill @e[tag=wc_qa]", f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} air"]}]
    steps += [{"server": ["gamemode survival {player}"]}, {"wait": 1}, {"key": "e"}, {"wait": 2},
              {"move": [8, 8]}, {"screenshot": f"{group}_inventory"}]
    left = (W / G - 176) / 2
    top = (H / G - 166) / 2
    for i, it in enumerate(items):
        x = int((left + 8 + 18 * i + 8) * G)
        y = int((top + 142 + 8) * G)
        steps += [{"move": [x, y]}, {"wait": 1}, {"screenshot": f"{group}_tooltip_{i + 1}_{it}"}]
    steps += [{"key": "Escape"}, {"wait": 1}]
    return steps


def fx_steps():
    cmds = [f"tp {{player}} {PX} {PY} {PZ} 0 15", "gamemode creative {player}"]
    for i, (model, mat, scale) in enumerate((("fx/twin_fan", "paper", 0.6), ("fx/tornado", "white_wool", 1.2),
                                             ("fx/wind_crescent", "paper", 1.0))):
        x = PX - 1.5 + i * 2
        bill = "center" if model == "fx/wind_crescent" else "fixed"
        cmds.append(f"summon item_display {x:.1f} {PY + 1.2} {PZ + 3.5} {{Tags:[\"wc_qa\"],billboard:\"{bill}\","
                    f"item_display:\"fixed\",transformation:{{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
                    f"translation:[0f,0f,0f],scale:[{scale}f,{scale}f,{scale}f]}},"
                    f"item:{{id:\"minecraft:{mat}\",count:1,components:{{\"minecraft:item_model\":\"resona:{model}\"}}}}}}")
    turn = "execute as @e[tag=wc_qa,type=item_display] run data merge entity @s {transformation:{left_rotation:[0f,0.3827f,0f,0.9239f]}}"
    return [{"server": cmds}, {"wait": 3}, {"screenshot": "fx_displays"},
            {"server": [turn]}, {"wait": 2}, {"screenshot": "fx_displays_turned"},
            {"server": [f"tp {{player}} {PX} {PY + 3} {PZ} 0 40"]}, {"wait": 2}, {"screenshot": "fx_displays_above"},
            {"server": ["kill @e[tag=wc_qa]"]}]


def icon_steps():
    """Skill / spec item models in the inventory and the HUD skill glyphs printed in chat (codepoints read
    from resourcepack/build/manifest.json - regenerate after a pack build)."""
    import json
    sys_path = HERE.parent.parent.parent / "tools" / "pack" / "art"
    import sys
    sys.path.insert(0, str(sys_path))
    import skill_icons_c as sic
    man = json.loads((HERE.parent.parent.parent / "resourcepack" / "build" / "manifest.json").read_text(encoding="utf-8"))
    glyphs = man["glyphs"]
    models = [f"skill/{k}" for k in sic.SKILLS] + [f"gui/spec/{k}" for k in sic.SPECS]
    cmds = ["clear {player}", "gamemode survival {player}"]
    cmds += [f'give {{player}} paper[item_model="resona:{mdl}"]' for mdl in models]
    line = lambda ids: "".join(chr(int(glyphs[f"icon.skill.{i}"]["codepoint"][2:], 16)) + " " for i in ids)
    las = [k for k, v in sic.SKILLS.items() if v[0] == "lasher"]
    dan = [k for k, v in sic.SKILLS.items() if v[0] == "dancer"]
    cl = ["clear_chat"]
    return ([{"server": cmds}, {"wait": 2}] + cl +
            [{"server": [f'tellraw {{player}} {{text:"{line(las)}",font:"resona:icons"}}',
                         f'tellraw {{player}} {{text:"{line(dan)}",font:"resona:icons"}}']}, {"wait": 1},
             {"screenshot": "icons_chat"}, {"key": "e"}, {"wait": 2}, {"move": [8, 8]}, {"screenshot": "icons_inventory"},
             {"key": "Escape"}, {"wait": 1}])


def script(user, groups=None, icons=True):
    steps = [
        {"wait_join": 300},
        {"wait": 8},
        {"screenshot": "select"},
        # new character: empty slot -> class list page 2 -> lasher -> confirm -> confirm
        {"click": {"button": "left", "x": 533, "y": 227}}, {"wait": 3},
        {"click": {"button": "left", "x": 784, "y": 370}}, {"wait": 3},
        {"click": {"button": "left", "x": 532, "y": 190}}, {"wait": 3},
        {"click": {"button": "left", "x": 641, "y": 371}}, {"wait": 3},
        {"click": {"button": "left", "x": 569, "y": 371}}, {"wait": 6},
        {"server": ["fill -4 -63 -4 4 -63 4 grass_block keep", "gamerule spawn_mobs false",
                    "forceload add 6000 6000 6016 6016", "fill 6000 99 6000 6016 99 6016 grass_block",
                    "fill 6000 100 6000 6016 106 6016 air", f"spawnpoint {{player}} {PX} {PY} {PZ}",
                    f"tp {{player}} {PX} {PY} {PZ} 0 10", "gamemode creative {player}", "time set noon",
                    "weather clear", "effect give {player} resistance 9999 4 true"]},
        {"wait": 4},
        {"wait_world": 150},
        {"server": [f"rpgclass setlevel {{player}} 90"]},
        {"wait": 1},
    ]
    for group, items in GROUPS.items():
        if groups and group not in groups:
            continue
        steps += group_steps(group, items)
    steps += fx_steps()
    if icons:
        steps += icon_steps()
    steps += [{"server": ["gamemode creative {player}", "clear {player}", "fill 6000 99 6000 6016 99 6016 air",
                          "forceload remove 6000 6000 6016 6016"]}]
    return {
        "name": "weapons_c/g2" if not groups else "weapons_c/adhoc_g2",
        "client": {"size": f"{W}x{H}", "gui_scale": G, "install_pack": "yes", "render_distance": 4,
                   "lang": "ko_kr", "username": user},
        "server": {"op": True},
        "steps": steps,
    }


def main(argv=None):
    import argparse
    import random
    ap = argparse.ArgumentParser()
    ap.add_argument("--user", default=f"WeaponsC{random.randint(10000, 99999)}")
    ap.add_argument("--groups", nargs="*", help="only these weapon groups (writes weapons_c_adhoc_g2.yml)")
    a = ap.parse_args(argv)
    path = HERE / ("weapons_c_adhoc_g2.yml" if a.groups is not None else "weapons_c_g2.yml")
    head = ("# GENERATED by tools/client/scripts/gen_weapons_c.py - weapons batch C in-game QA "
            "(first person, mannequins, ground, item frames, inventory tooltips, FX displays). Do not edit by hand.\n")
    path.write_text(head + yaml.safe_dump(script(a.user, a.groups), sort_keys=False, allow_unicode=True, width=200), encoding="utf-8")
    print(path.relative_to(HERE.parent.parent.parent))


if __name__ == "__main__":
    main()
