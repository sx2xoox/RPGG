#!/usr/bin/env python3
"""Generates the real-client QA script for mob bodies batch 2 (docs/modules/mob_bodies.md §5.3-5.4, §6.3, §6.4).

    python3 tools/client/scripts/gen_mob_bodies_2.py                 # all rows -> mob_bodies_2_g2.yml
    python3 tools/client/scripts/gen_mob_bodies_2.py --rigs          # R rigs + Isera only -> mob_bodies_2_rigs_g2.yml
    python3 tools/client/scripts/gen_mob_bodies_2.py --rest          # S / W / P rows only -> mob_bodies_2_rest_g2.yml
    python3 tools/client/scripts/gen_mob_bodies_2.py --rows spirits --out polish/mobs2/fix   # one or more rows
    sed "s/ResonaMB2QA/ResonaMB2$RANDOM/" tools/client/scripts/mob_bodies_2_rigs_g2.yml > /tmp/mb2.yml
    python3 tools/client/session.py --script /tmp/mb2.yml --deploy-plugin --install-pack yes --lock-timeout 6000

Live /rpgmob spawns (the real content path: EquipSpec asset / 3D head / hand model through MobFactory, body rigs
through BodyRigs), frozen with NoAI for the idle shots (the rig parts are excluded from the NoAI merge): every mob at
3 blocks (front and side), each zone row at 8 and 16 blocks, day and night; then AI back on in survival with resistance
so the melee mobs reach the camera and attack (rig attack frames, head-following horns); then hurt tint and death
(topple) of the rig bodies. Results: resourcepack/build/screens/polish/mobs2/impl/{rigs,rest}/.
"""
from __future__ import annotations

import argparse
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]

PX, PY, PZ = 6600, 100, 6400
GAP = 3.0
RIG_ROWS = {
    "dunes_rigs": [("prism_scorpion", 30, None), ("prism_scorpion_dusk", 30, None), ("prism_matriarch", 38, None),
                   ("sand_burrower", 34, None), ("sand_breeze", 32, None)],
    "spirits": [("glass_wraith", 30, None), ("wraith_lord", 38, None), ("rime_wing", 48, None),
                ("mirror_queen_isera", 40, None)],
}
REST_ROWS = {
    "dunes": [("dune_ghoul", 30, None), ("dune_ghoul_waterbearer", 30, None), ("rare_salt_widow", 38, None),
              ("dune_sniper", 30, None), ("glass_jackal", 30, None), ("glass_jackal_spotted", 30, None)],
    "tundra": [("hushed_knight", 46, None), ("hushed_captain", 50, None), ("silent_king_orvin", 55, None),
               ("frozen_chorister", 46, None), ("frostbitten_pilgrim", 46, None)],
    "tundra_beasts": [("frost_wolf", 44, None), ("frost_wolf_black", 44, None), ("pack_alpha", 50, None),
                      ("snow_stalker", 46, None), ("snow_stalker_elder", 46, None)],
    "tundra_goats": [("frosthorn_goat", 44, None), ("frosthorn_goat_screamer", 44, None), ("rare_old_horn", 50, None)],
}
MESH_WAIT = 150   # seconds after the first settled frame before the first row (spectator, so nothing falls)
GROUND = {"dunes_rigs": "sand", "spirits": "sand", "dunes": "sand"}
GAPS = {"dunes_rigs": 4.5, "spirits": 4.5}
# rig bodies whose hurt tint gets its own shot
RIGS = ("prism_scorpion", "prism_matriarch", "sand_burrower", "sand_breeze", "glass_wraith", "wraith_lord", "rime_wing",
        "mirror_queen_isera")


def xs(n, gap=GAP):
    return [PX + 0.5 + (i - (n - 1) / 2) * gap for i in range(n)]


def freeze(on):
    return (f"execute positioned {PX} {PY} {PZ} as @e[distance=..20,type=!player,type=!item_display,"
            f"type=!text_display] run data merge entity @s {{NoAI:{1 if on else 0}b"
            + (",Rotation:[180f,0f]}" if on else "}"))


def script(rows, name):
    steps = [
        {"wait_join": 300},
        {"wait": 8},
        # character creation (fresh account): same clicks as mob_visuals_g2
        {"click": {"button": "left", "x": 533, "y": 227}}, {"wait": 3},
        {"click": {"button": "left", "x": 533, "y": 191}}, {"wait": 3},
        {"click": {"button": "left", "x": 641, "y": 371}}, {"wait": 3},
        {"click": {"button": "left", "x": 569, "y": 371}}, {"wait": 6},
        # spectator for every idle shot: on a loaded box the client meshes the platform minutes after the teleport,
        # and a creative player falls through it to the seabed (every shot = sky); a spectator just hangs there
        {"server": ["gamemode spectator {player}", "gamerule spawn_mobs false", "gamerule advance_time false",
                    f"forceload add {PX - 20} {PZ - 28} {PX + 20} {PZ + 8}",
                    f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY - 1} {PZ + 8} grass_block",
                    f"fill {PX - 20} {PY} {PZ - 28} {PX + 20} {PY + 10} {PZ + 8} air",
                    f"tp {{player}} {PX} {PY} {PZ - 8} 0 5"]},
        {"wait_world": 180},
        # a loaded box keeps meshing chunks after the screen first settles (about 2 min at load 30+): wait it out
        {"wait": MESH_WAIT},
        {"server": ["time set noon", "weather clear", "rpgmob killall", "effect give {player} night_vision 1 0 true"]},
    ]
    row_z = PZ + 0.5
    for zone, mobs in rows.items():
        ground = GROUND.get(zone, "snow_block")
        cmds = ["gamemode spectator {player}", f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY - 1} {PZ + 8} {ground}"]
        for (mid, lvl, rank), x in zip(mobs, xs(len(mobs), GAPS.get(zone, GAP))):
            cmds.append(f"tp {{player}} {x} {PY} {row_z} 180 0")
            cmds.append(f"execute as {{player}} run rpgmob spawn {mid} {lvl}" + (f" {rank}" if rank else ""))
        cmds.append(f"tp {{player}} {PX} {PY} {PZ - 8} 0 5")
        steps += [{"server": cmds}, {"wait": 2}, {"server": [freeze(True)]}, {"wait": 2}]
        for tod in ("day", "night"):
            steps.append({"server": ["time set noon" if tod == "day" else "time set midnight"]})
            steps.append({"wait": 2})
            for (mid, _, _), x in zip(mobs, xs(len(mobs), GAPS.get(zone, GAP))):
                steps += [{"server": [f"tp {{player}} {x} {PY + 0.3} {row_z - 3} 0 12"]}, {"wait": 1.5},
                          {"screenshot": f"{zone}_{mid}_3m_{tod}_idle"}]
                if tod == "day":
                    steps += [{"server": [f"tp {{player}} {x - 3} {PY + 0.3} {row_z - 0.5} -90 10"]}, {"wait": 1.5},
                              {"screenshot": f"{zone}_{mid}_3m_side"},
                              {"server": [f"tp {{player}} {x + 1.8} {PY + 1.2} {row_z + 2.2} 140 25"]}, {"wait": 1.5},
                              {"screenshot": f"{zone}_{mid}_3m_back"}]
            for dist in (8, 16):
                steps += [{"server": [f"tp {{player}} {PX + 0.5} {PY} {row_z - dist} 0 {6 if dist == 8 else 3}"]},
                          {"wait": 2.5}, {"screenshot": f"{zone}_row_{dist}m_{tod}_idle"}]
        # rig hurt tint and death topple (frozen, day)
        steps.append({"server": ["time set noon"]})
        for (mid, _, _), x in zip(mobs, xs(len(mobs), GAPS.get(zone, GAP))):
            if mid not in RIGS:
                continue
            steps += [{"server": [f"tp {{player}} {x} {PY + 0.3} {row_z - 3.5} 0 12"]}, {"wait": 1.5},
                      {"server": [f"execute positioned {x} {PY} {row_z} run damage @e[distance=..2.5,"
                                  "type=!player,type=!item_display,type=!text_display,sort=nearest,limit=1] 1 minecraft:generic"]},
                      {"screenshot": f"{zone}_{mid}_hurt"}]
        # attacking: AI back on, survival with resistance; melee mobs walk up and hit the camera
        cam_z = row_z - 7
        steps += [{"server": ["time set noon", f"tp {{player}} {PX + 0.5} {PY} {cam_z} 0 8", freeze(False),
                              "gamemode survival {player}", "effect give {player} resistance 90 4 true",
                              "effect give {player} regeneration 90 4 true"]},
                  {"wait": 1.0}, {"screenshot": f"{zone}_row_attack_far_day"},
                  {"wait": 1.2}, {"screenshot": f"{zone}_row_attack_mid_day"},
                  {"wait": 2.5}, {"screenshot": f"{zone}_row_attack_close_day"},
                  {"wait": 1.0}, {"screenshot": f"{zone}_row_attack_close_day2"},
                  {"wait": 0.6}, {"screenshot": f"{zone}_row_attack_close_day3"},
                  {"server": ["time set midnight"]}, {"wait": 1.5}, {"screenshot": f"{zone}_row_attack_close_night"},
                  {"server": ["gamemode spectator {player}", "time set noon", f"tp {{player}} {PX + 0.5} {PY + 2} {cam_z - 4} 0 25"]},
                  {"wait": 1.0}, {"screenshot": f"{zone}_row_after_attack_overview"},
                  # death: kill everything near the row; the rig bodies topple over 10 ticks
                  {"server": [f"execute positioned {PX} {PY} {PZ} run kill @e[distance=..20,type=!player,"
                              "type=!item_display,type=!text_display]"]},
                  {"wait": 0.3}, {"screenshot": f"{zone}_row_death"},
                  {"wait": 2.0}, {"screenshot": f"{zone}_row_after_death_clean"},
                  {"server": ["rpgmob killall", "kill @e[type=arrow]"]}, {"wait": 2}]
    steps += [{"server": ["rpgmob killall", "gamerule spawn_mobs true", "gamerule advance_time true",
                          f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY + 10} {PZ + 8} air",
                          f"forceload remove {PX - 20} {PZ - 28} {PX + 20} {PZ + 8}"]}, {"wait": 1}]
    return {
        "name": name,
        "client": {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 4, "lang": "ko_kr",
                   "username": "ResonaMB2QA"},
        "server": {"op": True, "setup": ["gamemode spectator {player}"]},
        "steps": steps,
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--rigs", action="store_true")
    ap.add_argument("--rest", action="store_true")
    ap.add_argument("--rows", help="comma list of row names (e.g. spirits,tundra_beasts) -> mob_bodies_2_<rows>_g2.yml")
    ap.add_argument("--out", default="polish/mobs2/impl", help="screenshot folder under resourcepack/build/screens")
    a = ap.parse_args()
    if a.rows:
        allrows = {**RIG_ROWS, **REST_ROWS}
        pick = {r: allrows[r] for r in a.rows.split(",")}
        tag = a.rows.replace(",", "_")
        path, data = HERE / f"mob_bodies_2_{tag}_g2.yml", script(pick, f"{a.out}/{tag}")
    elif a.rigs:
        path, data = HERE / "mob_bodies_2_rigs_g2.yml", script(RIG_ROWS, "polish/mobs2/impl/rigs")
    elif a.rest:
        path, data = HERE / "mob_bodies_2_rest_g2.yml", script(REST_ROWS, "polish/mobs2/impl/rest")
    else:
        path, data = HERE / "mob_bodies_2_g2.yml", script({**RIG_ROWS, **REST_ROWS}, "polish/mobs2/impl")
    head = ("# GENERATED by tools/client/scripts/gen_mob_bodies_2.py - mob bodies batch 2 in-game QA. Run with a fresh\n"
            "# account (sed the username) and --deploy-plugin so PackModels sees the batch 2 models and assets.\n")
    path.write_text(head + yaml.safe_dump(data, sort_keys=False, allow_unicode=True, width=240), encoding="utf-8")
    print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
