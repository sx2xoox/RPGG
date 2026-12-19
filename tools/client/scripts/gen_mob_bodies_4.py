#!/usr/bin/env python3
"""Generates the real-client QA script for mob bodies batch 4 (docs/modules/mob_bodies.md §5.7, §6.5).

    python3 tools/client/scripts/gen_mob_bodies_4.py
    sed "s/ResonaMB4QA/ResonaMB4$RANDOM/" tools/client/scripts/mob_bodies_4_g2.yml > /tmp/mb4.yml
    python3 tools/client/session.py --script /tmp/mb4.yml --deploy-plugin --install-pack yes --lock-timeout 6000

Live /rpgmob spawns (the real content path: EquipSpec asset / 3D head / hand model / body rig through MobFactory),
frozen with NoAI for the idle shots: every mob at 3 blocks (front; back for cloaks, hoods and back parts), each row at
8 and 16 blocks, day and night. Then AI back on with the player in survival (resistance 5: no damage) standing 4 blocks
in front of the row: the mobs close in and hit (melee hits and casts trigger the rig attack frames) - shots while they
come (16 m / 8 m) and at the player, day and night. Results: resourcepack/build/screens/polish/mobs4/impl/.
"""
from __future__ import annotations

import argparse
import math
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]

PX, PY, PZ = 6800, 100, 6620
# zone row -> (ground block, gap between mobs, [(mob id, level, rank)])
# levels are 1: the look does not depend on level, and level 85+ mobs killed the fresh level-1 camera account in the
# attack phase (every later shot was the death screen)
ROWS = {
    "cult": ("polished_blackstone_bricks", 3.0, [("hush_zealot", 1, None), ("zealot_flagellant", 1, None),
                                                 ("rare_bell_thief", 1, None), ("hush_cantor", 1, None),
                                                 ("grand_cantor", 1, None), ("hush_crossbowman", 1, None)]),
    "heavies": ("polished_blackstone_bricks", 4.5, [("hush_executioner", 1, None), ("hush_vanguard", 1, None),
                                                    ("archbishop_serban", 1, None)]),
    "rigs": ("polished_blackstone_bricks", 5.0, [("bell_ember", 1, None), ("bell_ember_cold", 1, None),
                                                 ("hush_echo", 1, None), ("belfry_gargoyle", 1, None),
                                                 ("belfry_gargoyle_moss", 1, None)]),
    "boss": ("polished_blackstone_bricks", 6.0, [("herald_of_silence", 1, None)]),
}
BACK = {"hush_zealot", "zealot_flagellant", "rare_bell_thief", "hush_cantor", "grand_cantor", "hush_crossbowman",
        "hush_executioner", "hush_vanguard", "archbishop_serban", "belfry_gargoyle", "belfry_gargoyle_moss",
        "herald_of_silence", "bell_ember"}
# extra distance for the 3 m shot of big bodies (camera stays 3 blocks from the body's front, not its centre)
NEAR = {"archbishop_serban": 3.5, "hush_vanguard": 3.3, "belfry_gargoyle": 4.0, "belfry_gargoyle_moss": 4.0,
        "herald_of_silence": 5.0}
RIGS = ("bell_ember", "bell_ember_cold", "hush_echo", "belfry_gargoyle", "belfry_gargoyle_moss", "herald_of_silence")
PITCH = {"herald_of_silence": -25, "archbishop_serban": -4, "hush_vanguard": 2, "grand_cantor": 6,
         "belfry_gargoyle": 0, "belfry_gargoyle_moss": 0, "bell_ember": 0, "bell_ember_cold": 0, "hush_echo": 2}
# camera height offsets for the 3 m shots (flyers hover a little, the world boss is 7 blocks tall)
CAM_Y = {"herald_of_silence": 0.0}


def xs(n, gap):
    # slots on block centres: /rpgmob spawn puts the mob on the centre of the block the player looks at
    return [math.floor(PX + 0.5 + (i - (n - 1) / 2) * gap) + 0.5 for i in range(n)]


def script(rows=None, name="polish/mobs4/impl"):
    rows = rows or ROWS
    steps = [
        {"wait_join": 900},  # a loaded machine takes 5+ minutes to load the pack
        {"wait": 8},
        # character creation (fresh account): same clicks as mob_visuals_g2 / gen_mob_bodies_2
        {"click": {"button": "left", "x": 533, "y": 227}}, {"wait": 3},
        {"click": {"button": "left", "x": 533, "y": 191}}, {"wait": 3},
        {"click": {"button": "left", "x": 641, "y": 371}}, {"wait": 3},
        {"click": {"button": "left", "x": 569, "y": 371}}, {"wait": 6},
        {"server": ["gamemode creative {player}", "gamerule spawn_mobs false", "gamerule advance_time false",
                    f"forceload add {PX - 20} {PZ - 28} {PX + 20} {PZ + 10}",
                    f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY - 1} {PZ + 10} polished_blackstone_bricks",
                    f"fill {PX - 20} {PY} {PZ - 28} {PX + 20} {PY + 14} {PZ + 10} air",
                    f"tp {{player}} {PX} {PY} {PZ - 8} 0 5"]},
        {"wait_world": 300},
        {"server": ["time set noon", "weather clear", "rpgmob killall", "gamerule send_command_feedback false",
                    "gamerule log_admin_commands false",
                    # leftovers of other sessions in a copied world (stray displays) out of the camera's way
                    f"execute positioned {PX} {PY} {PZ - 9} run kill @e[type=!player,distance=..40]"]},
    ]
    row_z = PZ + 0.5
    for zone, (ground, gap, mobs) in rows.items():
        cmds = ["gamemode creative {player}", f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY - 1} {PZ + 10} {ground}"]
        pos = xs(len(mobs), gap)
        for (mid, lvl, rank), x in zip(mobs, pos):
            # look straight down: /rpgmob spawn ray-casts from the eye and, on a level look into open air, puts the
            # mob 3 blocks ahead, which is exactly the camera spot of the 3 m shot (the grey wall in the first runs)
            cmds.append(f"tp {{player}} {x} {PY} {row_z} 180 90")
            cmds.append(f"execute as {{player}} run rpgmob spawn {mid} {lvl}" + (f" {rank}" if rank else ""))
            # freeze on the spot right away, before it strolls off its slot
            cmds.append(f"execute positioned {x} {PY} {row_z} as @e[distance=..1.5,type=!player,type=!item_display,"
                        "type=!text_display] run data merge entity @s {NoAI:1b,Rotation:[180f,0f]}")
        cmds.append(f"tp {{player}} {PX} {PY} {PZ - 8} 0 5")
        steps += [{"server": cmds}, {"wait": 2},
                  {"server": [f"execute positioned {PX} {PY} {PZ} as @e[distance=..18,type=!player,type=!item_display,"
                              "type=!text_display] run data merge entity @s {NoAI:1b,Rotation:[180f,0f]}"]}, {"wait": 3},
                  {"clear_chat": None}]
        for tod in ("day", "night"):
            steps.append({"server": ["time set noon" if tod == "day" else "time set midnight"]})
            steps.append({"wait": 2})
            for (mid, _, _), x in zip(mobs, pos):
                d = NEAR.get(mid, 3.0)
                pt = PITCH.get(mid, 12)
                steps += [{"server": [f"tp {{player}} {x} {PY} {row_z - d} 0 {pt}"]}, {"wait": 1.5},
                          {"screenshot": f"{zone}_{mid}_3m_{tod}_idle"}]
                if tod == "day" and mid in BACK:
                    steps += [{"server": [f"tp {{player}} {x} {PY} {row_z + d} 180 {pt}"]}, {"wait": 1.5},
                              {"screenshot": f"{zone}_{mid}_3m_back"}]
            for dist in (8, 16):
                pitch = (-18 if dist == 8 else -6) if zone == "boss" else (6 if dist == 8 else 3)
                steps += [{"server": [f"tp {{player}} {PX + 0.5} {PY} {row_z - dist} 0 {pitch}"]},
                          {"wait": 2.5}, {"screenshot": f"{zone}_row_{dist}m_{tod}_idle"}]
        # rig hurt tint (frozen, day)
        steps.append({"server": ["time set noon"]})
        for (mid, _, _), x in zip(mobs, pos):
            if mid not in RIGS:
                continue
            steps += [{"server": [f"tp {{player}} {x} {PY + 0.3} {row_z - NEAR.get(mid, 3.0) - 0.5} 0 12"]},
                      {"wait": 1.5},
                      {"server": [f"execute positioned {x} {PY} {row_z} run damage @e[distance=..1.5,"
                                  "type=!player,type=!item_display,type=!text_display,limit=1] 1 minecraft:generic"]},
                      {"screenshot": f"{zone}_{mid}_hurt"}]
        # attacking: AI back on, the player (survival, no damage) 16 then 4 blocks in front of the row
        steps += [{"server": ["time set noon", f"tp {{player}} {PX + 0.5} {PY} {row_z - 16} 0 3",
                              "gamemode survival {player}", "effect give {player} resistance 120 4 true",
                              "effect give {player} regeneration 120 4 true",
                              "effect give {player} fire_resistance 120 0 true",
                              f"execute positioned {PX} {PY} {PZ} as @e[distance=..18,type=!player,type=!item_display,"
                              "type=!text_display] run data merge entity @s {NoAI:0b}"]},
                  {"wait": 1.5}, {"screenshot": f"{zone}_row_16m_day_attack"},
                  {"server": [f"tp {{player}} {PX + 0.5} {PY} {row_z - 8} 0 6"]},
                  {"wait": 1.2}, {"screenshot": f"{zone}_row_8m_day_attack"},
                  {"server": [f"tp {{player}} {PX + 0.5} {PY} {row_z - 4} 0 15"]},
                  {"wait": 2.5}, {"screenshot": f"{zone}_attack_3m_day"},
                  {"wait": 0.5}, {"screenshot": f"{zone}_attack_3m_day2"},
                  {"wait": 0.5}, {"screenshot": f"{zone}_attack_3m_day3"},
                  {"server": ["time set midnight"]}, {"wait": 1.0}, {"screenshot": f"{zone}_attack_3m_night"},
                  {"wait": 0.6}, {"screenshot": f"{zone}_attack_3m_night2"},
                  {"server": [f"tp {{player}} {PX + 0.5} {PY} {row_z - 12} 0 6"]},
                  {"wait": 0.6}, {"screenshot": f"{zone}_attack_8m_night"},
                  # death: the rig bodies topple over 10 ticks and leave nothing behind
                  {"server": ["gamemode creative {player}", f"execute positioned {PX} {PY} {PZ} run kill @e[distance=..20,"
                              "type=!player,type=!item_display,type=!text_display]"]},
                  {"wait": 0.3}, {"screenshot": f"{zone}_row_death"},
                  {"wait": 2.0}, {"screenshot": f"{zone}_row_after_death_clean"},
                  # if the camera died anyway: press "respawn" (a harmless left click in the world otherwise)
                  {"click": {"button": "left", "x": 640, "y": 343}}, {"wait": 2},
                  {"server": ["rpgmob killall", "kill @e[type=arrow]",
                              "kill @e[type=item]", "time set noon"]}, {"wait": 2}]
    steps += [{"server": ["rpgmob killall", "gamerule spawn_mobs true", "gamerule advance_time true",
                          "gamerule send_command_feedback true", "gamerule log_admin_commands true",
                          f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY + 14} {PZ + 10} air",
                          f"forceload remove {PX - 20} {PZ - 28} {PX + 20} {PZ + 10}"]}, {"wait": 1}]
    return {
        "name": name,
        "client": {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 4, "lang": "ko_kr",
                   "username": "ResonaMB4QA"},
        "server": {"op": True, "setup": ["gamemode creative {player}"]},
        "steps": steps,
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", help="comma-separated rows (cult,heavies,rigs,boss) -> mob_bodies_4_<rows>_g2.yml, "
                                   "results in polish/mobs4/impl/<rows>/ (a loaded machine kills long client runs)")
    a = ap.parse_args()
    if a.only:
        tag = "_".join(a.only.split(","))
        path = HERE / f"mob_bodies_4_{tag}_g2.yml"
        data = script({k: ROWS[k] for k in a.only.split(",")}, f"polish/mobs4/impl/{tag}")
    else:
        path, data = HERE / "mob_bodies_4_g2.yml", script()
    head = ("# GENERATED by tools/client/scripts/gen_mob_bodies_4.py - mob bodies batch 4 in-game QA. Run with a fresh\n"
            "# account (sed the username) and --deploy-plugin so PackModels sees the batch 4 models and assets.\n")
    path.write_text(head + yaml.safe_dump(data, sort_keys=False, allow_unicode=True, width=240), encoding="utf-8")
    print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
