#!/usr/bin/env python3
"""Art-director re-check of the armor inventory icons (batch armor-icons, docs/ART.md "방어구 아이콘 배치").

One session per GUI scale walks all 112 icons (instead of one session per group, see gen_armor_icons.py):

    python3 tools/client/scripts/gen_armor_icons_crit.py
    sed "s/ResonaACQA/ResonaAC$RANDOM/" tools/client/scripts/armor_icons_crit_g2.yml > /tmp/a.yml
    python3 tools/client/session.py --script /tmp/a.yml --lock-timeout 7000

For each group (heavy, light, robe, sets) the survival inventory is filled with the group's pieces and one band /
set is worn - with the real equipment asset (``equippable`` asset_id resona:<band>_<type>), so the paper doll shows
the worn texture next to its icons - then captured with the cursor parked and with a few tooltips. Afterwards the
pieces redrawn in the critique pass (mire / deep plates, robes, sets) lie on the ground and hang in item frames, and a
chest piece is held in first and third person. Captures: resourcepack/build/screens/armor_icons/crit_g<scale>/.
"""
from __future__ import annotations

from pathlib import Path

import yaml

import gen_armor_icons as G

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
SLOT_KEY = {"helmet": "head", "chest": "chest", "legs": "legs", "boots": "feet"}
WORN = {"heavy": "mire", "light": "deep", "robe": "mire"}
SET_ASSET = {st: f"set_{st}" for st in G.SETS}
GROUND = ["heavy_chest_deep", "heavy_legs_deep", "heavy_boots_deep", "heavy_legs_mire", "heavy_boots_mire",
          "light_chest_mire", "light_legs_deep", "light_boots_deep", "robe_helmet_mire", "robe_chest_mire",
          "robe_chest_belfry", "robe_helmet_resonant", "prism_sage_helmet", "windrunner_boots", "ashen_choir_helmet",
          "light_chest_resonant"]


def asset_of(iid):
    for st in G.SETS:
        if iid.startswith(st):
            return SET_ASSET[st]
    t, _s, band = iid.split("_", 2)
    return f"{band}_{t}"


def stack(iid, worn=False):
    base = G.stack_arg(iid)[:-1]
    if worn:
        base += (f',minecraft:equippable={{slot:"{SLOT_KEY[G.slot_of(iid)]}",'
                 f'asset_id:"resona:{asset_of(iid)}"}}')
    return base + "]"


def script(g):
    W, H = G.SIZES[g]
    PX, PY, PZ = G.PX, G.PY, G.PZ
    platform = f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} grass_block"
    steps = [{"wait_join": 300}, {"wait": 8}]
    for x, y in G.CREATE[g]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait_log": {"source": "server", "pattern": "Character|캐릭터|loaded|selected", "timeout": 20,
                            "required": False}}, {"wait": 4}]
    steps += [
        {"server": ["gamemode spectator {player}", "gamerule spawn_mobs false",
                    f"forceload add {PX - 8} {PZ - 8} {PX + 8} {PZ + 8}", platform,
                    f"fill {PX - 8} {PY} {PZ - 8} {PX + 8} {PY + 6} {PZ + 8} air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}", f"tp {{player}} {PX} {PY} {PZ} 0 10"]},
        {"wait": 4},
        {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 10", "time set noon", "weather clear",
                    "effect give {player} night_vision 9999 0 true"]},
        {"wait_world": 180},
    ]
    left = (W / g - 176) / 2
    top = (H / g - 166) / 2

    def slot_px(i):
        if i < 9:
            x, y = left + 8 + 18 * i + 8, top + 142 + 8
        else:
            j = i - 9
            x, y = left + 8 + 18 * (j % 9) + 8, top + 84 + 18 * (j // 9) + 8
        return int(x * g), int(y * g)

    for group, items in G.groups().items():
        cmds = ["clear {player}"]
        for i, it in enumerate(items[:36]):
            dest = f"hotbar.{i}" if i < 9 else f"inventory.{i - 9}"
            cmds.append(f"item replace entity {{player}} {dest} with {stack(it)}")
        if group == "sets":
            worn = [f"windrunner_{s}" for s in G.SLOTS]
        else:
            worn = [f"{group}_{s}_{WORN[group]}" for s in G.SLOTS]
        for it in worn:
            cmds.append(f"item replace entity {{player}} {G.ARMOR_SLOT[G.slot_of(it)]} with {stack(it, True)}")
        steps += [{"server": ["gamemode creative {player}", "time set noon"]}, {"wait": 1}]
        for i in range(0, len(cmds), 10):
            steps += [{"server": cmds[i:i + 10]}, {"wait": 1}]
        steps += [{"server": ["gamemode survival {player}", "effect give {player} resistance 9999 4 true"]},
                  {"wait": 2}, {"key": "e"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 1}, {"move": [10, 10]},
                  {"wait": 1}, {"screenshot": f"{group}_inventory"}]
        for i in ([4, 13, 22, 31] if group != "sets" else [0, 5, 10, 15]):
            if i < len(items):
                steps += [{"move": list(slot_px(i))}, {"wait": 1}, {"screenshot": f"{group}_tooltip_{items[i]}"}]
        steps += [{"key": "Escape"}, {"wait": 1}]

    # held: first and third person (hotbar slot 2 = bellwarden_oath_chest, last group filled = sets)
    steps += [{"server": [f"tp {{player}} {PX} {PY} {PZ} 0 10"]}, {"key": "2"}, {"wait": 1.5},
              {"screenshot": "hold_fp"}, {"key": "F5"}, {"key": "F5"}, {"wait": 1.5}, {"screenshot": "hold_tp_front"},
              {"key": "F5"}, {"wait": 1}]
    # ground + frames: the redrawn pieces
    n = len(GROUND)
    cmds = ["gamemode creative {player}", platform, f"tp {{player}} {PX} {PY} {PZ} 0 10",
            f"fill {PX - 8} {PY} {PZ + 5} {PX + 8} {PY + 3} {PZ + 5} stone"]
    for i, it in enumerate(GROUND):
        x = PX + 0.5 + ((i % 8) - 3.5) * 0.9
        z = PZ + 1.8 + (i // 8) * 0.9
        cmds.append(f"summon item {x:.2f} {PY} {z:.2f} {{Tags:[\"ac_qa\"],PickupDelay:32767,Age:-32768,"
                    f"Item:{G.stack_nbt(it)}}}")
    for i, it in enumerate(GROUND):
        cmds.append(f"summon item_frame {PX - 4 + (i % 8)} {PY + 1 + (i // 8)} {PZ + 4} "
                    f"{{Tags:[\"ac_qa\"],Facing:2b,Fixed:1b,Item:{G.stack_nbt(it)}}}")
    steps += [{"server": cmds[:12]}, {"server": cmds[12:24]}, {"server": cmds[24:]},
              {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 35", "time set noon"]}, {"wait": 3},
              {"screenshot": "ground"}, {"server": [f"tp {{player}} {PX} {PY} {PZ + 1} 0 4"]}, {"wait": 2},
              {"screenshot": "frames"}]
    steps += [{"server": ["kill @e[tag=ac_qa]", f"fill {PX - 8} {PY} {PZ + 5} {PX + 8} {PY + 3} {PZ + 5} air",
                          "clear {player}", f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} air",
                          f"forceload remove {PX - 8} {PZ - 8} {PX + 8} {PZ + 8}"]}]
    return {
        "name": f"armor_icons/crit_g{g}",
        "client": {"size": f"{W}x{H}", "gui_scale": g, "install_pack": "yes", "render_distance": 4,
                   "lang": "ko_kr", "username": "ResonaACQA"},
        "server": {"op": True},
        "steps": steps,
    }


def main():
    for g in (2, 3):
        path = HERE / f"armor_icons_crit_g{g}.yml"
        head = ("# GENERATED by tools/client/scripts/gen_armor_icons_crit.py - armor icon art-director re-check.\n"
                "# Run with a fresh account (sed the username), see the generator.\n")
        path.write_text(head + yaml.safe_dump(script(g), sort_keys=False, allow_unicode=True, width=240),
                        encoding="utf-8")
        print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
