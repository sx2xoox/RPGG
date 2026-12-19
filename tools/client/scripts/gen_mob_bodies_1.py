#!/usr/bin/env python3
"""Generates the real-client QA script for mob bodies batch 1 (docs/modules/mob_bodies.md §5.1-5.2, §6.3).

    python3 tools/client/scripts/gen_mob_bodies_1.py [--reps]
    sed "s/ResonaMB1QA/ResonaMB1$RANDOM/" tools/client/scripts/mob_bodies_1_g2.yml > /tmp/mb1.yml
    python3 tools/client/session.py --script /tmp/mb1.yml --deploy-plugin --install-pack yes --lock-timeout 6000

--only bandits,fields writes mob_bodies_1_bandits_fields_g2.yml with those rows only (re-checks after a fix).
--reps writes mob_bodies_1_reps_g2.yml with the four technique representatives only (rusted_logger S, cog_hound W,
rust_golem R, old_ram P; plan §6.3 step 3).

Live /rpgmob spawns (the real content path: EquipSpec asset / 3D head / hand model through MobFactory, body rigs
through BodyRigs), frozen with NoAI for the idle shots (the rig parts are excluded from the NoAI merge): every mob at
3 blocks (front and side), each zone row at 8 and 16 blocks, day and night; then AI back on in survival with resistance
so the melee mobs reach the camera and attack (rig attack frames, head-following horns); then hurt tint and death
(topple) of the rig bodies. Results: resourcepack/build/screens/polish/mobs1/impl/.
"""
from __future__ import annotations

import argparse
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]

PX, PY, PZ = 6600, 100, 6300
GAP = 3.0
ALL_ROWS = {
    "fields": [("echo_rat", 3, None), ("echo_rat_white", 4, None), ("field_bandit_archer", 5, None),
               ("breeze_hawk", 6, None), ("song_boar", 6, None), ("song_boar_gilded", 7, None),
               ("reed_wisp", 7, None), ("scarecrow_sentinel", 8, None), ("old_ram", 10, None),
               ("rare_reed_king", 10, None)],
    "rustwood": [("rust_golem", 16, None), ("cog_spider", 16, None), ("rare_saw_mother", 20, None),
                 ("rust_ooze", 16, None), ("rust_ooze_verdigris", 18, None), ("rusted_logger", 18, None),
                 ("logger_veteran", 20, None), ("logger_foreman", 22, None)],
    "bandits": [("field_bandit", 5, None), ("bandit_duelist", 6, None), ("bandit_captain", 11, None),
                ("bandit_king_bran", 12, None)],
    "rustwood2": [("clockwork_beetle", 18, None), ("cog_hound", 20, None), ("cog_hound_soot", 20, None),
                  ("rust_sentry", 20, None), ("scrap_colossus", 24, None), ("cog_queen_clocara", 25, None)],
}
REPS = {"fields": [("old_ram", 10, None)],
        "rustwood": [("rusted_logger", 18, None), ("cog_hound", 20, None), ("rust_golem", 16, None)]}
GROUND = {"fields": "grass_block", "rustwood": "podzol", "rustwood2": "coarse_dirt"}
# rig bodies whose hurt tint and death topple get their own shots
RIGS = ("rust_golem", "old_ram", "cog_spider", "echo_rat", "field_bandit")


def xs(n):
    return [PX + 0.5 + (i - (n - 1) / 2) * GAP for i in range(n)]


def freeze(on):
    return (f"execute positioned {PX} {PY} {PZ} as @e[distance=..20,type=!player,type=!item_display,"
            f"type=!text_display] run data merge entity @s {{NoAI:{1 if on else 0}b"
            + (",Rotation:[180f,0f]}" if on else "}"))


def script(rows, name):
    steps = [
        {"wait_join": 900},  # the shared box can take minutes to start a client
        {"wait": 8},
        # character creation (fresh account): same clicks as mob_visuals_g2
        {"click": {"button": "left", "x": 533, "y": 227}}, {"wait": 3},
        {"click": {"button": "left", "x": 533, "y": 191}}, {"wait": 3},
        {"click": {"button": "left", "x": 641, "y": 371}}, {"wait": 3},
        {"click": {"button": "left", "x": 569, "y": 371}}, {"wait": 6},
        {"server": ["gamemode creative {player}", "gamerule spawn_mobs false", "gamerule advance_time false",
                    f"forceload add {PX - 20} {PZ - 28} {PX + 20} {PZ + 8}",
                    f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY - 1} {PZ + 8} grass_block",
                    f"fill {PX - 20} {PY} {PZ - 28} {PX + 20} {PY + 10} {PZ + 8} air",
                    f"tp {{player}} {PX} {PY} {PZ - 8} 0 5"]},
        {"wait_world": 400},
        {"server": ["time set noon", "weather clear", "rpgmob killall", "effect give {player} night_vision 1 0 true",
                    "gamerule send_command_feedback false", "gamerule log_admin_commands false"]},
        {"clear_chat": None},
    ]
    row_z = PZ + 0.5
    for zone, mobs in rows.items():
        ground = GROUND.get(zone, "grass_block")
        cmds = ["gamemode creative {player}", f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY - 1} {PZ + 8} {ground}"]
        for (mid, lvl, rank), x in zip(mobs, xs(len(mobs))):
            # /rpgmob spawn puts the mob 3 blocks ahead of the player (no block in the way): stand 3 blocks behind
            # the slot facing it, then freeze that mob on the same tick so it cannot wander off its slot
            cmds.append(f"tp {{player}} {x} {PY} {row_z + 3} 180 0")
            cmds.append(f"execute as {{player}} run rpgmob spawn {mid} {lvl}" + (f" {rank}" if rank else ""))
            cmds.append(f"execute positioned {x} {PY} {row_z} run data merge entity @e[distance=..1.5,type=!player,"
                        "type=!item_display,type=!text_display,sort=nearest,limit=1] {NoAI:1b,Rotation:[180f,0f]}")
        cmds.append(f"tp {{player}} {PX} {PY} {PZ - 8} 0 5")
        steps += [{"server": cmds}, {"wait": 2}, {"server": [freeze(True)]}, {"wait": 2}, {"clear_chat": None}]
        for tod in ("day", "night"):
            steps.append({"server": ["time set noon" if tod == "day" else "time set midnight"]})
            steps.append({"wait": 2})
            for (mid, _, _), x in zip(mobs, xs(len(mobs))):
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
        for (mid, _, _), x in zip(mobs, xs(len(mobs))):
            if mid not in RIGS:
                continue
            steps += [{"server": [f"tp {{player}} {x} {PY + 0.3} {row_z - 3.5} 0 12"]}, {"wait": 1.5},
                      {"server": [f"execute positioned {x} {PY} {row_z} run damage @e[distance=..1.5,"
                                  "type=!player,type=!item_display,type=!text_display,limit=1] 1 minecraft:generic"]},
                      {"screenshot": f"{zone}_{mid}_hurt"}]
        # attacking: AI back on, survival with resistance; melee mobs walk up and hit the camera
        cam_z = row_z - 7
        steps += [{"server": ["time set noon", f"tp {{player}} {PX + 0.5} {PY} {cam_z} 0 8", freeze(False),
                              "gamemode survival {player}", "effect give {player} resistance 90 4 true",
                              "effect give {player} regeneration 90 4 true"]},
                  {"wait": 1.0}, {"screenshot": f"{zone}_row_attack_far_day"},
                  {"wait": 2.5}, {"screenshot": f"{zone}_row_attack_close_day"},
                  {"wait": 1.0}, {"screenshot": f"{zone}_row_attack_close_day2"},
                  {"wait": 0.6}, {"screenshot": f"{zone}_row_attack_close_day3"},
                  {"server": ["time set midnight"]}, {"wait": 1.5}, {"screenshot": f"{zone}_row_attack_close_night"},
                  {"server": ["gamemode creative {player}", "time set noon", f"tp {{player}} {PX + 0.5} {PY + 2} {cam_z - 4} 0 25"]},
                  {"wait": 1.0}, {"screenshot": f"{zone}_row_after_attack_overview"},
                  # death: kill everything near the row; the rig bodies topple over 10 ticks
                  {"server": [f"execute positioned {PX} {PY} {PZ} run kill @e[distance=..20,type=!player,"
                              "type=!item_display,type=!text_display]"]},
                  {"wait": 0.3}, {"screenshot": f"{zone}_row_death"},
                  {"wait": 2.0}, {"screenshot": f"{zone}_row_after_death_clean"},
                  {"server": ["rpgmob killall", "kill @e[type=arrow]"]}, {"wait": 2}]
    steps += [{"server": ["rpgmob killall", "gamerule spawn_mobs true", "gamerule advance_time true",
                          "gamerule send_command_feedback true", "gamerule log_admin_commands true",
                          f"fill {PX - 20} {PY - 1} {PZ - 28} {PX + 20} {PY + 10} {PZ + 8} air",
                          f"forceload remove {PX - 20} {PZ - 28} {PX + 20} {PZ + 8}"]}, {"wait": 1}]
    return {
        "name": name,
        "client": {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 4, "lang": "ko_kr",
                   "username": "ResonaMB1QA"},
        "server": {"op": True, "setup": ["gamemode creative {player}"]},
        "steps": steps,
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--reps", action="store_true")
    ap.add_argument("--only", help="comma-separated rows (e.g. bandits,fields) -> mob_bodies_1_<rows>_g2.yml")
    a = ap.parse_args()
    if a.only:
        rows = {k: ALL_ROWS[k] for k in a.only.split(",")}
        tag = "_".join(rows)
        path, data = HERE / f"mob_bodies_1_{tag}_g2.yml", script(rows, f"polish/mobs1/impl/{tag}")
    elif a.reps:
        path, data = HERE / "mob_bodies_1_reps_g2.yml", script(REPS, "polish/mobs1/impl/reps")
    else:
        path, data = HERE / "mob_bodies_1_g2.yml", script(ALL_ROWS, "polish/mobs1/impl")
    head = ("# GENERATED by tools/client/scripts/gen_mob_bodies_1.py - mob bodies batch 1 in-game QA. Run with a fresh\n"
            "# account (sed the username) and --deploy-plugin so PackModels sees the batch 1 models and assets.\n")
    path.write_text(head + yaml.safe_dump(data, sort_keys=False, allow_unicode=True, width=240), encoding="utf-8")
    print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
