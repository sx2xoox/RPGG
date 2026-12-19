#!/usr/bin/env python3
"""Real-client check of the adventure review fixes (docs/modules/diversity_world.md §2.4–2.6, §3.5–3.6, §4.3–4.4).

    python3 tools/client/scripts/gen_adventure_fix.py                 # -> adventure_fix_g2.yml
    python3 tools/client/session.py --script tools/client/scripts/adventure_fix_g2.yml --deploy-plugin --lock-timeout 6000

One session (1280x720, GUI 2, ko_kr), fresh character, lasher level 8. Covers: caravan plate (gold trim), cart facing
(shafts toward the mule), the fork vote screen and its outcome, the merchant plate, the shard-fall warning circle and the
crystal choice (guardian), the rustwood gear hazard twist with the journal status line, the treasure reading screen
(worked-out bearing + story line), and the redrawn rune plates with the clue legend.
Captures: resourcepack/build/screens/diversity/world/fix/.
"""
from __future__ import annotations

import argparse
import random
import sys
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from gen_adventure_impl import (FIELDS, NEAR_DISPLAY, NEAR_HIT, RUSTWOOD, aim, chat_shot, face, goto,  # noqa: E402
                                hit_mob, me, near, setup, shot)

MULE = "@e[type=mule,distance=..40,sort=nearest,limit=1]"
MASTER = "@e[type=mannequin,distance=..40,sort=nearest,limit=1]"


def caravan():
    s = [goto(FIELDS[0], FIELDS[1] - 80), {"wait": 3}, {"wait_world": 60},
         {"chat": "/rpgadv event start caravan_fields"}, {"wait": 3}, *shot("caravan_start", clear=False),
         # plate on the mule at plate height, then the cart from the side: shafts must point at the mule
         near(MULE, 3.2, 3.2, "eyes"), {"wait": 1.2}, *shot("caravan_plate"),
         near(MULE, -5.5, 0.5, "feet"), {"wait": 1.2}, *shot("caravan_side_left"),
         near(MULE, 5.5, -0.5, "feet"), {"wait": 1.2}, *shot("caravan_side_right")]
    # the fork comes at 45% of the route; follow the cart and keep looking
    for i in range(6):
        s += [{"wait": 6}, near(MULE, 3.5, 3.5, "eyes"), {"wait": 0.6}]
    s += [*chat_shot("caravan_fork_chat"),
          near(MASTER, 1.8, 1.8, "eyes"), {"wait": 0.8}, {"click": "right"}, {"wait": 2.2}, {"move": [8, 8]},
          {"wait": 0.5}, {"screenshot": "caravan_vote_screen"}, {"key": "Escape"}, {"wait": 1},
          near(MULE, 3.2, 3.2, "eyes"), {"wait": 0.8}, *shot("caravan_plate_fork", clear=False),
          {"wait": 16}, *chat_shot("caravan_chose_chat"),
          {"wait": 20}, near(MULE, 3.2, 3.2, "eyes"), {"wait": 0.8}, *shot("caravan_later", clear=False),
          {"chat": "/rpgadv event win last"}, {"wait": 2}, *chat_shot("caravan_reward_chat"),
          {"server": [me("rpgmob killall 40")]}]
    return s


def merchant():
    return [{"chat": "/rpgadv event start merchant_oso"}, {"wait": 3},
            near(MASTER, 2.4, 2.4, "eyes"), {"wait": 1.5}, *shot("merchant_plate"),
            near(MASTER, 5, 1, "eyes"), {"wait": 1.2}, *shot("merchant_plate_far"),
            {"chat": "/rpgadv event stop last"}, {"wait": 1}]


def shard():
    s = [goto(FIELDS[0] + 30, FIELDS[1] + 30), {"wait": 3}, {"wait_world": 60},
         {"chat": "/rpgadv event start shard_fall_fields"}, {"wait": 3}, face(NEAR_DISPLAY, "feet"),
         {"server": [me("tp @s ~ ~6 ~ ~ 50")]}, {"wait": 1.5}, *shot("shard_warn_circle", clear=False),
         {"wait": 12}, *chat_shot("shard_brace_chat"), {"wait": 6}, face(NEAR_DISPLAY, "feet"), {"wait": 1},
         *shot("shard_landed", clear=False), {"server": ["gamemode creative {player}"]}]
    for i in range(5):
        s += [near(NEAR_HIT, 1.8, 1.8), {"wait": 0.6}, {"click": "right"}, {"wait": 3.6}]
    s += [{"wait": 1.5}, *chat_shot("shard_hum_chat"),
          # wake the crystal: a 3 s hold on the crystal hitbox
          near("@e[type=interaction,distance=..40,sort=nearest,limit=1]", 2.2, 2.2, "eyes"), {"wait": 0.6},
          {"click": "right"}, {"wait": 4}, *shot("shard_guardian", clear=False),
          {"server": ["gamemode survival {player}"]}, *hit_mob(3), *chat_shot("shard_guardian_chat"),
          {"chat": "/rpgadv event win last"}, {"wait": 2}, *chat_shot("shard_reward_chat"),
          {"server": [me("rpgmob killall 40")]}]
    return s


def hazard():
    return [goto(*RUSTWOOD), {"wait": 3}, {"wait_world": 60},
            {"chat": "/rpgadv event start rare_rustwood"}, {"wait": 3}, *chat_shot("hazard_intro_chat"),
            {"wait": 13}, {"server": [me("tp @s ~ ~5 ~ ~ 60")]}, {"wait": 0.8}, *shot("hazard_circles", clear=False),
            {"wait": 1.6}, *shot("hazard_falling", clear=False),
            {"chat": "/adventure"}, {"wait": 2}, {"move": [568, 190]}, {"wait": 1}, {"screenshot": "hazard_journal_status"},
            {"key": "Escape"}, {"wait": 1}, {"chat": "/rpgadv event stop last"}, {"wait": 1},
            {"server": [me("rpgmob killall 40")]}]


def treasure():
    return [goto(FIELDS[0] - 20, FIELDS[1] - 20), {"wait": 3}, {"wait_world": 60},
            {"server": ["clear {player}", "rpgitem give {player} treasure_map_fields 1"]}, {"wait": 1},
            {"key": "1"}, {"click": "right"}, {"wait": 2.5}, {"move": [8, 8]}, {"wait": 0.5},
            {"screenshot": "map_reading"}, {"key": "Escape"}, {"wait": 1},
            {"server": ["clear {player}", "rpgitem give {player} treasure_map_fields 1"]}, {"wait": 1},
            {"key": "1"}, {"click": "right"}, {"wait": 2.5}, {"move": [8, 8]}, {"wait": 0.5},
            {"screenshot": "map_reading_2"}, {"key": "Escape"}, {"wait": 1},
            {"server": ["clear {player}", "rpgitem give {player} whip_fields 8"]}]


def plates():
    pz = "millrace_plates"
    return [{"server": ["gamemode creative {player}"]}, {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 5},
            {"wait_world": 60}, {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 4},
            {"server": [me("tp @s ~ ~4 ~2 facing ~ ~-1 ~-7")]}, {"wait": 1.5}, *shot("plates_overview"),
            {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1.3},
            {"server": [me("tp @s ~ ~1.2 ~-1.5 facing ~ ~-0.4 ~-6")]}, {"wait": 1.2}, *shot("plates_close"),
            {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1.3},
            # the player lands at origin+(0,0,6); the clue tablet stands at origin+(0,0,5), its legend 2.05 above
            {"server": [me("tp @s ~ ~ ~2.4 facing ~ ~2.1 ~-1")]}, {"wait": 1.2}, *shot("plates_clue_legend"),
            {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1.3},
            {"server": [me("tp @s ~ ~ ~0.6")]}, {"wait": 0.5},
            face("@e[type=minecraft:interaction,sort=nearest,limit=1]", "feet"), {"wait": 1}, {"click": "right"},
            {"wait": 1.5},
            *chat_shot("plates_clue_chat"), {"chat": "/rpgadv sites"}, {"wait": 6}, *chat_shot("sites_report_chat"),
            {"server": ["gamemode survival {player}"]}]


PARTS = {"caravan": caravan, "merchant": merchant, "shard": shard, "hazard": hazard, "treasure": treasure,
         "plates": plates}


def build(name, parts, join):
    steps = setup()
    for p in parts:
        steps += PARTS[p]()
    steps += [{"server": ["gamerule spawn_mobs true", "gamerule advance_time true", "rpgadv event clear"]}]
    client = {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 5, "lang": "ko_kr",
              "memory_mb": 1300, "username": f"AdvFix{random.randint(10000, 99999)}"}
    if join:
        client["join"] = join
    return {"name": name, "client": client, "server": {"op": True}, "steps": steps}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--parts", default="plates,treasure,merchant,caravan,shard,hazard")
    ap.add_argument("--join", default=None)
    ap.add_argument("--out", default=None)
    ap.add_argument("--name", default="diversity/world/fix", help="screenshot folder under resourcepack/build/screens")
    ap.add_argument("--game-dir", default=None, help="client game dir (a private copy for a private server)")
    a = ap.parse_args()
    parts = [p for p in a.parts.split(",") if p]
    doc = build(a.name, parts, a.join)
    if a.game_dir:
        doc["client"]["game_dir"] = a.game_dir
    out = Path(a.out) if a.out else HERE / "adventure_fix_g2.yml"
    out.write_text("# GENERATED by tools/client/scripts/gen_adventure_fix.py. Do not edit by hand.\n"
                   + yaml.safe_dump(doc, allow_unicode=True, sort_keys=False), encoding="utf-8")
    print(out, len(doc["steps"]), "steps")


if __name__ == "__main__":
    main()
