#!/usr/bin/env python3
"""Generates the in-game QA scripts for the worn armor equipment assets (batch armor-worn):
tools/client/scripts/armor_worn_<heavy|light|robe|sets>_g<2|3>.yml.

    python3 tools/client/scripts/gen_armor_worn.py
    sed "s/ResonaAWQA/ResonaAW$RANDOM/" tools/client/scripts/armor_worn_heavy_g2.yml > /tmp/a.yml
    python3 tools/client/session.py --script /tmp/a.yml

Equipment is put on with vanilla commands (leather carrier + ``minecraft:equippable`` with
``asset_id: resona:<id>``, the same component ItemStacks writes), so the check only needs the built pack.
Stages, per group:
1. the QA player wears every full set of the group: third person back view (F5) and front view (F5 again),
   HUD hidden (F1); then the survival inventory model with the cursor left / right of it;
2. a row of Mannequins, one per set, summoned at body yaw 180 (front), 145 (3/4 front), 90 (right side),
   270 (left side), 0 (back), 35 (3/4 back); an overview each, plus close-ups of pairs for front / 3/4 / back.
Captures: resourcepack/build/screens/armor_worn/<group>_g<scale>/. The platform (x/z 6100..6116, y 99) is built
at the start and removed at the end.
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]
SETS = ["set_bellwarden_oath", "set_windrunner", "set_prism_sage", "set_ashen_choir"]
SLOTS = [("head", "armor.head", "leather_helmet"), ("chest", "armor.chest", "leather_chestplate"),
         ("legs", "armor.legs", "leather_leggings"), ("feet", "armor.feet", "leather_boots")]
PX, PY, PZ = 6108, 100, 6108
SIZES = {2: (1280, 720), 3: (1920, 1080)}
CREATE = {2: [(533, 227), (533, 191), (641, 371), (569, 371)], 3: [(800, 341), (800, 287), (962, 557), (854, 557)]}
ROW_Z = PZ + 4.5          # mannequin row
SPACING = {8: 1.4, 4: 1.7}


def groups():
    g = {w: [f"{b}_{w}" for b in BANDS] for w in ("heavy", "light", "robe")}
    g["sets"] = list(SETS)
    return g


def piece(asset, slot, carrier):
    return f'minecraft:{carrier}[minecraft:equippable={{slot:"{slot}",asset_id:"resona:{asset}"}}]'


def piece_nbt(asset, slot, carrier):
    return (f'{{id:"minecraft:{carrier}",count:1,components:{{"minecraft:equippable":'
            f'{{slot:"{slot}",asset_id:"resona:{asset}"}}}}}}')


def wear(asset):
    return [f"item replace entity {{player}} {dest} with {piece(asset, slot, carrier)}" for slot, dest, carrier in SLOTS]


def row_x(n):
    s = SPACING[n]
    return [PX + 0.5 + (i - (n - 1) / 2) * s for i in range(n)]


def summon_row(assets, yaw):
    # the previous row is dropped into the void first: killing in place leaves death poofs in the next capture
    cmds = ["tp @e[type=mannequin,tag=aw_qa] ~ -200 ~", "kill @e[type=mannequin,tag=aw_qa]"]
    for x, a in zip(row_x(len(assets)), assets):
        eq = ",".join(f"{slot}:{piece_nbt(a, slot, carrier)}" for slot, _, carrier in SLOTS)
        cmds.append(f"summon mannequin {x:.2f} {PY} {ROW_Z} {{Tags:[\"aw_qa\"],Rotation:[{yaw}f,0f],immovable:1b,"
                    f"hide_description:1b,equipment:{{{eq}}}}}")
    return cmds


def cam(x, z, yaw, pitch):
    return {"server": [f"tp {{player}} {x:.2f} {PY} {z:.2f} {yaw} {pitch}"]}


def script(group, assets, g):
    W, H = SIZES[g]
    n = len(assets)
    platform = f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} grass_block"
    steps = [{"wait_join": 300}, {"wait": 8}]
    for x, y in CREATE[g]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait_log": {"source": "server", "pattern": "Character|캐릭터|loaded|selected", "timeout": 20,
                            "required": False}}, {"wait": 4}]
    steps += [
        {"server": ["gamemode spectator {player}", "fill -4 -63 -4 4 -63 4 grass_block keep",
                    "gamerule spawn_mobs false", f"forceload add {PX - 8} {PZ - 8} {PX + 8} {PZ + 8}",
                    platform, f"fill {PX - 8} {PY} {PZ - 8} {PX + 8} {PY + 6} {PZ + 8} air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}", f"tp {{player}} {PX} {PY} {PZ} 0 10"]},
        {"wait": 4},
        {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 10", "time set noon", "weather clear",
                    "effect give {player} night_vision 9999 0 true"]},
        {"wait_world": 180},
        {"server": ["gamemode creative {player}", "clear {player}",
                    f"tp {{player}} {PX + 0.5} {PY} {PZ + 0.5} 200 12"]},
        {"wait": 3},
        {"key": "F1"}, {"key": "F5"}, {"wait": 1.5},
    ]
    # 1) QA player, third person back then front
    for view in ("back", "front"):
        for a in assets:
            steps += [{"server": wear(a)}, {"wait": 1.5}, {"screenshot": f"player_{view}_{a}"}]
        steps += [{"key": "F5"}, {"wait": 1.5}]
    steps += [{"key": "F1"}, {"wait": 1}]          # now back in first person, HUD on
    # inventory model, first asset of the group worn
    left, top = (W / g - 176) / 2, (H / g - 166) / 2
    cy = int((top + 30) * g)
    survival = ["gamemode survival {player}", "effect give {player} resistance 9999 4 true"]
    steps += [{"server": wear(assets[0]) + survival}, {"wait": 1}, "clear_chat", {"key": "e"}, {"wait": 2}]
    for label, x in (("left", left - 60), ("center", left + 51), ("right", left + 176 + 60)):
        steps += [{"move": [int(x * g), cy]}, {"wait": 1}, {"screenshot": f"inventory_{assets[0]}_{label}"}]
    steps += [{"key": "Escape"}, {"wait": 1}, {"server": ["clear {player}", "gamemode spectator {player}"]},
              {"key": "F1"}, {"wait": 1}]
    # 2) Mannequin rows
    xs = row_x(n)
    far = ROW_Z - (6.2 if n == 8 else 4.6)
    near = ROW_Z - 2.7
    pairs = [(xs[i] + xs[i + 1]) / 2 for i in range(0, n, 2)]
    for yaw, label, close in ((180, "front", True), (145, "q_front", True), (90, "right", False),
                              (270, "left", False), (0, "back", True), (35, "q_back", False)):
        steps += [{"server": summon_row(assets, yaw)}, cam(PX + 0.5, far, 0, 6), {"wait": 2.5},
                  {"screenshot": f"row_{label}"}]
        if close:
            for i, x in enumerate(pairs):
                steps += [cam(x, near, 0, 12), {"wait": 1.5}, {"screenshot": f"row_{label}_{assets[2 * i]}"}]
    steps += [{"key": "F1"},
              {"server": ["kill @e[type=mannequin,tag=aw_qa]", "clear {player}",
                          f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} air",
                          f"forceload remove {PX - 8} {PZ - 8} {PX + 8} {PZ + 8}"]}]
    return {
        "name": f"armor_worn/{group}_g{g}",
        "client": {"size": f"{W}x{H}", "gui_scale": g, "install_pack": "yes", "render_distance": 4,
                   "lang": "ko_kr", "username": "ResonaAWQA"},
        "server": {"op": True},
        "steps": steps,
    }


def main():
    for group, assets in groups().items():
        for g in (2, 3):
            path = HERE / f"armor_worn_{group}_g{g}.yml"
            head = ("# GENERATED by tools/client/scripts/gen_armor_worn.py - worn armor in-game QA (QA player third\n"
                    "# person, inventory model, Mannequin rows). Run with a fresh account (sed the username), see the generator.\n")
            path.write_text(head + yaml.safe_dump(script(group, assets, g), sort_keys=False, allow_unicode=True,
                                                  width=400), encoding="utf-8")
            print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
