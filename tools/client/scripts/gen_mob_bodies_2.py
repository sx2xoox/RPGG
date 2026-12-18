#!/usr/bin/env python3
"""Generates the real-client QA script for mob bodies batch 2 (docs/modules/mob_bodies.md §5.3-5.4, §6.3).

    python3 tools/client/scripts/gen_mob_bodies_2.py
    sed "s/ResonaMB2QA/ResonaMB2$RANDOM/" tools/client/scripts/mob_bodies_2_g2.yml > /tmp/mb2.yml
    python3 tools/client/session.py --script /tmp/mb2.yml --deploy-plugin --install-pack yes --lock-timeout 6000

Live /rpgmob spawns (the real content path: EquipSpec asset / 3D head model / hand model through MobFactory), frozen
with NoAI for the idle shots: every mob at 3 blocks (front, and back for the cloaks), each zone row at 8 and 16 blocks,
day and night; then AI back on behind a barrier wall in survival for the attacking shots (close and from 16 blocks).
Results: resourcepack/build/screens/polish/mobs2/impl/.
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]

PX, PY, PZ = 6600, 100, 6400
GAP = 3.0
ROWS = {
    "dunes": [("dune_ghoul", 30, None), ("dune_ghoul_waterbearer", 30, None), ("rare_salt_widow", 38, None),
              ("dune_sniper", 30, None), ("glass_jackal", 30, None), ("glass_jackal_spotted", 30, None)],
    "tundra": [("hushed_knight", 46, None), ("hushed_captain", 50, None), ("silent_king_orvin", 55, None),
               ("frozen_chorister", 46, None), ("frostbitten_pilgrim", 46, None)],
    "tundra_beasts": [("frost_wolf", 44, None), ("frost_wolf_black", 44, None), ("pack_alpha", 50, None),
                      ("snow_stalker", 46, None), ("snow_stalker_elder", 46, None)],
    "tundra_goats": [("frosthorn_goat", 44, None), ("frosthorn_goat_screamer", 44, None), ("rare_old_horn", 50, None)],
}
BACK = {"hushed_captain", "silent_king_orvin", "dune_ghoul", "frozen_chorister", "rare_salt_widow",
        "dune_ghoul_waterbearer", "snow_stalker", "snow_stalker_elder", "pack_alpha", "rare_old_horn"}
TAG = "mb2_qa"


def xs(n):
    return [PX + 0.5 + (i - (n - 1) / 2) * GAP for i in range(n)]


def script():
    steps = [
        {"wait_join": 300},
        {"server": ["gamemode creative {player}", "gamerule spawn_mobs false", "gamerule advance_time false",
                    f"forceload add {PX - 16} {PZ - 24} {PX + 16} {PZ + 8}",
                    f"fill {PX - 16} {PY - 1} {PZ - 24} {PX + 16} {PY - 1} {PZ + 8} sand",
                    f"fill {PX - 16} {PY} {PZ - 24} {PX + 16} {PY + 8} {PZ + 8} air",
                    f"tp {{player}} {PX} {PY} {PZ - 8} 0 5"]},
        {"wait_world": 180},
        {"server": ["time set noon", "weather clear", "rpgmob killall"]},
    ]
    row_z = PZ + 0.5
    for zone, mobs in ROWS.items():
        ground = "sand" if zone == "dunes" else "snow_block"
        cmds = ["gamemode creative {player}", f"fill {PX - 16} {PY - 1} {PZ - 24} {PX + 16} {PY - 1} {PZ + 8} {ground}"]
        for (mid, lvl, rank), x in zip(mobs, xs(len(mobs))):
            # spawn facing the camera (-Z), then freeze
            cmds.append(f"tp {{player}} {x} {PY} {row_z} 180 0")
            cmds.append(f"execute as {{player}} run rpgmob spawn {mid} {lvl}" + (f" {rank}" if rank else ""))
        cmds.append(f"tp {{player}} {PX} {PY} {PZ - 8} 0 5")
        steps += [{"server": cmds}, {"wait": 2},
                  {"server": [f"execute positioned {PX} {PY} {PZ} as @e[distance=..14,type=!player] run "
                              "data merge entity @s {NoAI:1b,Rotation:[180f,0f]}"]}, {"wait": 2}]
        for tod in ("day", "night"):
            steps.append({"server": ["time set noon" if tod == "day" else "time set midnight"]})
            steps.append({"wait": 2})
            for (mid, _, _), x in zip(mobs, xs(len(mobs))):
                steps += [{"server": [f"tp {{player}} {x} {PY} {row_z - 3} 0 12"]}, {"wait": 1.5},
                          {"screenshot": f"{zone}_{mid}_3m_{tod}_idle"}]
                if tod == "day" and mid in BACK:
                    steps += [{"server": [f"tp {{player}} {x} {PY} {row_z + 3} 180 12"]}, {"wait": 1.5},
                              {"screenshot": f"{zone}_{mid}_3m_back"}]
            for dist in (8, 16):
                steps += [{"server": [f"tp {{player}} {PX + 0.5} {PY} {row_z - dist} 0 {6 if dist == 8 else 3}"]},
                          {"wait": 2.5}, {"screenshot": f"{zone}_row_{dist}m_{tod}_idle"}]
        # attacking: AI back on, barrier wall 4 blocks before the camera, survival
        cam_z = row_z - 8
        steps += [{"server": ["time set noon", f"tp {{player}} {PX + 0.5} {PY} {cam_z - 8} 0 3",
                              f"fill {PX - 16} {PY} {cam_z - 4} {PX + 16} {PY + 5} {cam_z - 4} barrier",
                              f"execute positioned {PX} {PY} {PZ} as @e[distance=..14,type=!player] run "
                              "data merge entity @s {NoAI:0b}",
                              "gamemode survival {player}", "effect give {player} resistance 60 4 true",
                              "effect give {player} regeneration 60 4 true"]},
                  {"wait": 1.0}, {"screenshot": f"{zone}_row_16m_day_attack"},
                  {"wait": 3.0}, {"screenshot": f"{zone}_row_attack_close_day"},
                  {"wait": 1.2}, {"screenshot": f"{zone}_row_attack_close_day2"},
                  {"server": ["time set midnight"]}, {"wait": 1.5}, {"screenshot": f"{zone}_row_attack_close_night"},
                  {"server": ["gamemode creative {player}", "rpgmob killall", "kill @e[type=arrow]",
                              f"fill {PX - 16} {PY} {cam_z - 4} {PX + 16} {PY + 5} {cam_z - 4} air",
                              "time set noon"]}, {"wait": 2}]
    steps += [{"server": ["rpgmob killall", "gamerule spawn_mobs true", "gamerule advance_time true",
                          f"fill {PX - 16} {PY - 1} {PZ - 24} {PX + 16} {PY + 8} {PZ + 8} air",
                          f"forceload remove {PX - 16} {PZ - 24} {PX + 16} {PZ + 8}"]}, {"wait": 1}]
    return {
        "name": "polish/mobs2/impl",
        "client": {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 4, "lang": "ko_kr",
                   "username": "ResonaMB2QA"},
        "server": {"op": True, "setup": ["gamemode creative {player}"]},
        "steps": steps,
    }


def main():
    path = HERE / "mob_bodies_2_g2.yml"
    head = ("# GENERATED by tools/client/scripts/gen_mob_bodies_2.py - mob bodies batch 2 in-game QA. Run with a fresh\n"
            "# account (sed the username) and --deploy-plugin so PackModels sees the batch 2 models and assets.\n")
    path.write_text(head + yaml.safe_dump(script(), sort_keys=False, allow_unicode=True, width=240), encoding="utf-8")
    print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
