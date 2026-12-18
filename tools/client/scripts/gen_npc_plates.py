#!/usr/bin/env python3
"""In-game review of the PLATES track (docs/modules/npc_presentation.md §4-§5): NPC name plates and quest markers at
3, 8 and 16 blocks, shrine name plate near/far, training dummy plate (idle and live DPS), dropped item plate;
noon and midnight. GUI scale is a session option (world text does not depend on it).

    python3 tools/client/scripts/gen_npc_plates.py [--name npc/plates/r1]
    python3 tools/client/session.py --script tools/client/scripts/npc_plates.yml --lock-timeout 6000 [--gui-scale 3]
"""
from __future__ import annotations

import argparse
import random
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent

# character creation (same flow as weapon_hold.yml): first class card, name, confirm
CREATE = [
    {"wait": 8},
    {"screenshot": "select"},
    {"click": {"button": "left", "x": 533, "y": 227}}, {"wait": 3},
    {"click": {"button": "left", "x": 784, "y": 370}}, {"wait": 3},
    {"click": {"button": "left", "x": 532, "y": 190}}, {"wait": 3},
    {"click": {"button": "left", "x": 641, "y": 371}}, {"wait": 3},
    {"click": {"button": "left", "x": 569, "y": 371}}, {"wait": 6},
]

NPCS = ["garon", "mira", "ivan", "nuri", "brita", "zaha", "seel", "popo"]


def me(cmd):
    return f"execute as {{player}} at @s run {cmd}"


def shot(label):
    # chat (teleport feedback, /rpgnpc tp lines) would cover the lower left of every frame
    return [{"clear_chat": None}, {"screenshot": label}]


def npc_steps(npc, tag):
    steps = [{"chat": f"/rpgnpc tp {npc}"}, {"wait": 3},
             {"server": [me("tp @s ~ ~ ~ ~ 0"), me("tp @s ^ ^ ^-1"), me("tp @s ~ ~ ~ ~ -12")]}, {"wait": 3},
             *shot(f"{tag}_{npc}_03"),
             {"server": [me("tp @s ~ ~ ~ ~ 0"), me("tp @s ^ ^ ^-5"), me("tp @s ~ ~ ~ ~ -6")]}, {"wait": 3},
             *shot(f"{tag}_{npc}_08"),
             {"server": [me("tp @s ~ ~ ~ ~ 0"), me("tp @s ^ ^ ^-8"), me("tp @s ~ ~ ~ ~ -4")]}, {"wait": 3},
             *shot(f"{tag}_{npc}_16")]
    return steps


def world_steps(tag):
    # flat test pad far from the hub: dummy (idle, then hit) and a dropped item; shrine at lumen_plaza (16, 16)
    s = [{"server": ["forceload add 6304 6294 6336 6342", "fill 6308 99 6304 6332 99 6340 grass_block",
                     "fill 6308 100 6304 6332 106 6340 air", "tp {player} 6320.5 100 6310 0 0"]}, {"wait": 4},
         {"server": [me("rpgcombat dummy spawn 12")]}, {"wait": 2},
         {"server": ["tp {player} 6320.5 100 6313 180 -10"]}, {"wait": 3}, *shot(f"{tag}_dummy_03"),
         {"server": ["tp {player} 6320.5 100 6318 180 -5"]}, {"wait": 3}, *shot(f"{tag}_dummy_08"),
         {"server": ["tp {player} 6320.5 100 6326 180 -3"]}, {"wait": 3}, *shot(f"{tag}_dummy_16"),
         {"server": ["tp {player} 6320.5 100 6312 180 0", "give {player} iron_sword"]}, {"wait": 2},
         {"click": "left"}, {"wait": 1}, {"click": "left"}, {"wait": 1}, {"click": "left"}, {"wait": 1},
         {"server": ["tp {player} 6320.5 100 6313 180 -10"]}, {"wait": 1}, *shot(f"{tag}_dummy_live_03"),
         {"server": [me("rpgcombat dummy remove"), "clear {player}"]},
         {"server": ["execute as {player} positioned 6320.5 100 6322 run rpgitem drop legendary_named 30",
                     "execute as {player} positioned 6318.5 100 6322 run rpgitem drop set_any 30",
                     "execute as {player} positioned 6322.5 100 6322 run rpgitem drop zone_fields_boss 10",
                     "tp {player} 6320.5 100 6319 0 20"]}, {"wait": 3}, *shot(f"{tag}_drop_03"),
         {"server": ["tp {player} 6320.5 100 6314 0 8"]}, {"wait": 3}, *shot(f"{tag}_drop_08"),
         {"server": ["tp {player} 6320.5 100 6306 0 4"]}, {"wait": 3}, *shot(f"{tag}_drop_16"),
         {"server": ["kill @e[type=item,x=6320,y=100,z=6322,distance=..4]", "forceload remove 6304 6294 6336 6342"]},
         # shrine lumen_plaza (keystone at x 16, z 16, hub ground y -60): north side 8 blocks, south side 16 blocks,
         # and 16 blocks north from above the market awnings that block the ground view there
         {"server": ["tp {player} 16.5 -59 8 0 -30"]}, {"wait": 4}, *shot(f"{tag}_shrine_08"),
         {"server": ["tp {player} 16.5 -59 32 180 -16"]}, {"wait": 4}, *shot(f"{tag}_shrine_16"),
         {"server": ["tp {player} 16.5 -50 0 0 -4"]}, {"wait": 4}, *shot(f"{tag}_shrine_16_high")]
    return s


def build(name, npcs, times):
    steps = [{"wait_join": 300}] + CREATE + [
        {"server": ["gamerule spawn_mobs false", "gamemode creative {player}", "time set noon", "weather clear"]},
        {"wait_world": 150}]
    for tag, time in (("day", "noon"), ("night", "midnight")):
        if tag not in times:
            continue
        steps.append({"server": [f"time set {time}"]})
        for n in npcs:
            steps += npc_steps(n, tag)
        steps += world_steps(tag)
    steps.append({"server": ["time set noon"]})
    return {"name": name,
            "client": {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 6, "lang": "ko_kr",
                       "username": f"PlateQA{random.randint(10000, 99999)}"},
            "server": {"op": True},
            "steps": steps}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--name", default="npc/plates/r1")
    ap.add_argument("--out", default=str(HERE / "npc_plates.yml"))
    ap.add_argument("--npcs", default=",".join(NPCS))
    ap.add_argument("--times", default="day,night")
    ap.add_argument("--join", help="server address for a private server copy, e.g. localhost:25574")
    ap.add_argument("--game-dir", help="client game dir for a private run")
    a = ap.parse_args()
    doc = build(a.name, a.npcs.split(","), a.times.split(","))
    if a.join:
        doc["client"]["join"] = a.join
    if a.game_dir:
        doc["client"]["game_dir"] = a.game_dir
    with open(a.out, "w", encoding="utf-8") as f:
        f.write("# GENERATED by tools/client/scripts/gen_npc_plates.py - PLATES review. Do not edit by hand.\n")
        yaml.safe_dump(doc, f, allow_unicode=True, sort_keys=False)
    print(a.out)


if __name__ == "__main__":
    main()
