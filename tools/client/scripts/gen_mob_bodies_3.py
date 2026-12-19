#!/usr/bin/env python3
"""Generates the real-client QA script for mob bodies batch 3 (docs/modules/mob_bodies.md §5.5-5.6, §6.3).

    python3 tools/client/scripts/gen_mob_bodies_3.py
    sed "s/ResonaMB3QA/ResonaMB3$RANDOM/" tools/client/scripts/mob_bodies_3_g2.yml > /tmp/mb3.yml
    python3 tools/client/session.py --script /tmp/mb3.yml --deploy-plugin --install-pack yes --lock-timeout 6000

Live /rpgmob spawns (the real content path: EquipSpec asset / 3D head / hand model / body rig through MobFactory),
frozen with NoAI for the idle shots: every mob at 3 blocks (front; back for cloaks, hoods and back parts), each row at
8 and 16 blocks, day and night. Then AI back on with the player in survival (resistance 5: no damage) standing 4 blocks
in front of the row: the mobs close in and hit (melee hits and casts trigger the rig attack frames) - shots while they
come (16 m / 8 m) and at the player, day and night. Results: resourcepack/build/screens/polish/mobs3/impl/.
"""
from __future__ import annotations

import sys
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]

PX, PY, PZ = 6600, 100, 6620
# zone row -> (ground block, gap between mobs, [(mob id, level, rank)])
ROWS = {
    "mire_folk": ("mud", 3.0, [("ash_bogkeeper", 60, None), ("mire_hunter", 66, None), ("ash_bellringer", 62, None)]),
    "mire_toads": ("mud", 4.5, [("plague_toad", 60, None), ("plague_toad_pale", 60, None), ("toad_mother", 66, None),
                                ("rare_toad_king", 68, None)]),
    "mire_small": ("mud", 3.5, [("ember_ooze", 60, None), ("ember_ooze_swollen", 60, None), ("ash_crow", 60, None),
                                ("ash_crow_scarlet", 60, None), ("bog_leech", 58, None)]),
    "deep_figures": ("deepslate_tiles", 4.0, [("hollow_tendril", 74, None), ("tendril_mass", 82, None),
                                              ("rare_lamp_eater", 83, None)]),
    "deep_folk": ("deepslate_tiles", 3.0, [("entranced_miner", 74, None), ("miner_foreman_lost", 74, None),
                                           ("abyss_archer", 78, None)]),
    "deep_beasts": ("deepslate_tiles", 4.0, [("hollow_crawler", 74, None), ("null_ooze", 74, None),
                                             ("null_ooze_clear", 74, None), ("hollow_boar", 78, None),
                                             ("hollow_boar_pale", 78, None)]),
    "deep_boss": ("deepslate_tiles", 6.0, [("devourer_amur", 85, None)]),
    "mire_casters": ("mud", 4.0, [("mire_witch", 60, None), ("bog_matron_hessa", 70, None)]),
    "deep_casters": ("deepslate_tiles", 3.5, [("abyss_priest", 74, None), ("abyss_hierarch", 82, None)]),
}
BACK = {"mire_hunter", "ash_bellringer", "ash_bogkeeper", "toad_mother", "rare_toad_king", "plague_toad",
        "entranced_miner", "abyss_archer", "rare_lamp_eater", "tendril_mass", "hollow_boar", "devourer_amur",
        "bog_leech", "ash_crow", "mire_witch", "bog_matron_hessa", "abyss_priest", "abyss_hierarch"}
# extra distance for the 3 m shot of big bodies (camera stays 3 blocks from the body's front, not its centre)
NEAR = {"toad_mother": 4.0, "rare_toad_king": 4.0, "tendril_mass": 4.5, "rare_lamp_eater": 4.0,
        "devourer_amur": 6.0, "hollow_boar": 3.5, "hollow_boar_pale": 3.5, "bog_matron_hessa": 4.5,
        "abyss_hierarch": 3.5}
RIGS = ("ember_ooze", "ash_crow", "bog_leech", "hollow_tendril", "tendril_mass", "rare_lamp_eater", "hollow_crawler",
        "null_ooze", "hollow_boar", "devourer_amur")
PITCH = {"tendril_mass": -8, "rare_lamp_eater": -5, "hollow_tendril": -5, "devourer_amur": 8, "mire_witch": -4,
         "bog_matron_hessa": -10, "abyss_priest": 2, "abyss_hierarch": -4}


def xs(n, gap):
    return [PX + 0.5 + (i - (n - 1) / 2) * gap for i in range(n)]


def script(only=None):
    steps = [
        {"wait_join": 300},
        {"wait": 8},
        # character creation (fresh account): same clicks as mob_visuals_g2 / gen_mob_bodies_2
        {"click": {"button": "left", "x": 533, "y": 227}}, {"wait": 3},
        {"click": {"button": "left", "x": 533, "y": 191}}, {"wait": 3},
        {"click": {"button": "left", "x": 641, "y": 371}}, {"wait": 3},
        {"click": {"button": "left", "x": 569, "y": 371}}, {"wait": 6},
        {"server": ["gamemode creative {player}", "gamerule spawn_mobs false", "gamerule advance_time false",
                    f"forceload add {PX - 20} {PZ - 28} {PX + 20} {PZ + 10}",
                    f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY - 1} {PZ + 10} mud",
                    f"fill {PX - 20} {PY} {PZ - 28} {PX + 20} {PY + 10} {PZ + 10} air",
                    f"tp {{player}} {PX} {PY} {PZ - 8} 0 5"]},
        {"wait_world": 180},
        {"server": ["time set noon", "weather clear", "rpgmob killall"]},
    ]
    row_z = PZ + 0.5
    for zone, (ground, gap, mobs) in ROWS.items():
        if only and zone not in only:
            continue
        cmds = ["gamemode creative {player}", f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY - 1} {PZ + 10} {ground}"]
        pos = xs(len(mobs), gap)
        for (mid, lvl, rank), x in zip(mobs, pos):
            cmds.append(f"tp {{player}} {x} {PY} {row_z} 180 0")
            cmds.append(f"execute as {{player}} run rpgmob spawn {mid} {lvl}" + (f" {rank}" if rank else ""))
            # freeze on the spot right away: on a slow server the mob otherwise strolls off its slot (or into the
            # camera position of the 3 m shot) before the delayed freeze below
            cmds.append(f"execute positioned {x} {PY} {row_z} as @e[distance=..1.5,type=!player,type=!item_display,"
                        "type=!text_display] run data merge entity @s {NoAI:1b,Rotation:[180f,0f]}")
        cmds.append(f"tp {{player}} {PX} {PY} {PZ - 8} 0 5")
        steps += [{"server": cmds}, {"wait": 2},
                  {"server": [f"execute positioned {PX} {PY} {PZ} as @e[distance=..18,type=!player,type=!item_display,"
                              "type=!text_display] run data merge entity @s {NoAI:1b,Rotation:[180f,0f]}"]}, {"wait": 3}]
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
                steps += [{"server": [f"tp {{player}} {PX + 0.5} {PY} {row_z - dist} 0 {6 if dist == 8 else 3}"]},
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
                  {"server": [f"tp {{player}} {PX + 0.5} {PY} {row_z - 18} 0 3"]},
                  {"wait": 0.6}, {"screenshot": f"{zone}_attack_16m_night"},
                  # death: the rig bodies topple over 10 ticks and leave nothing behind
                  {"server": ["gamemode creative {player}", f"execute positioned {PX} {PY} {PZ} run kill @e[distance=..20,"
                              "type=!player,type=!item_display,type=!text_display]"]},
                  {"wait": 0.3}, {"screenshot": f"{zone}_row_death"},
                  {"wait": 2.0}, {"screenshot": f"{zone}_row_after_death_clean"},
                  {"server": ["rpgmob killall", "kill @e[type=arrow]",
                              "kill @e[type=item]", "time set noon"]}, {"wait": 2}]
    steps += [{"server": ["rpgmob killall", "gamerule spawn_mobs true", "gamerule advance_time true",
                          f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY + 10} {PZ + 10} air",
                          f"forceload remove {PX - 20} {PZ - 28} {PX + 20} {PZ + 10}"]}, {"wait": 1}]
    return {
        "name": "polish/mobs3/impl",
        "client": {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 4, "lang": "ko_kr",
                   "username": "ResonaMB3QA"},
        "server": {"op": True, "setup": ["gamemode creative {player}"]},
        "steps": steps,
    }


def main():
    # optional: row names -> a partial script (mob_bodies_3_<rows>_g2.yml) for re-shooting only those rows
    only = sys.argv[1:]
    path = HERE / (f"mob_bodies_3_{'_'.join(only)}_g2.yml" if only else "mob_bodies_3_g2.yml")
    head = ("# GENERATED by tools/client/scripts/gen_mob_bodies_3.py - mob bodies batch 3 in-game QA. Run with a fresh\n"
            "# account (sed the username) and --deploy-plugin so PackModels sees the batch 3 models and assets.\n")
    path.write_text(head + yaml.safe_dump(script(only), sort_keys=False, allow_unicode=True, width=240), encoding="utf-8")
    print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
