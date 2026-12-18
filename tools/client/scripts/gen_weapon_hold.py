#!/usr/bin/env python3
"""In-game review of how weapons are HELD in third person (docs/feedback/weapons_hold.md, hero_display.THIRD_PERSON).

    python3 tools/client/scripts/gen_weapon_hold.py [--name weapon3d/hold_r8] [--size 1280x720 --gui 2]
    python3 tools/client/session.py --script tools/client/scripts/weapon_hold.yml --lock-timeout 6000

Per group of four (hero + bands + legendaries of the families that changed): mannequins at 3 blocks in the main hand
(front, right side, back, left side, 3/4 front-right), the same in the off hand (front, both sides), 10 and 25 blocks;
then the player's own body in third person (F5 back + front, a swing frame) with a greatsword, a sword and shield and
a chain sickle, and first person for the same items (must be unchanged by third-person fixes).
"""
from __future__ import annotations

import argparse
import random
import sys
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import gen_hero_weapons as GH  # noqa: E402

PX, PY, PZ = GH.PX, GH.PY, GH.PZ
W = lambda *ids: [f"weapon/{i}" for i in ids]  # noqa: E731
GROUPS = {
    "gs_a": W("greatsword_belfry", "greatsword_fields", "greatsword_resonant", "first_toll"),
    "gs_b": W("bellwarden_oath_weapon", "frozen_vow", "bellsplitter", "greatsword_deep"),
    "ss": W("sword_shield_tundra", "sword_shield_fields", "sword_shield_belfry", "sword_shield_resonant"),
    "dg": W("daggers_mire", "daggers_fields", "daggers_deep", "daggers_resonant"),
    "cs": W("chain_sickle_deep", "chain_sickle_rustwood", "chain_sickle_resonant", "mire_reaper"),
    "fist": W("staff_resonant", "bellstaff_fields", "bellhammer_rustwood", "whip_belfry"),
    "face": W("tome_deep", "war_fan_rustwood", "twin_fans_resonant", "pilgrims_breeze"),
    # r9: legendaries redesigned in the r8 critique (+ the re-tinted tundra bell)
    "leg": W("dune_thunder", "breaking_note", "pilgrims_breeze", "bellstaff_tundra"),
}
OWN = W("greatsword_belfry", "sword_shield_tundra", "daggers_mire", "chain_sickle_deep", "bellhammer_rustwood",
        "war_fan_rustwood")


def mannequins(items, dist, gap, hand="mainhand"):
    n = len(items)
    xs = [PX + 0.5 + (i - (n - 1) / 2) * gap for i in range(n)]
    cmds = ["kill @e[type=mannequin,tag=hw_qa]"]
    for x, it in zip(xs, items):
        cmds.append(f"summon mannequin {x:.2f} {PY} {PZ + dist} {{Tags:[\"hw_qa\"],Rotation:[180f,0f],immovable:1b,"
                    f"hide_description:1b,equipment:{{{hand}:{GH.stack(it)}}}}}")
    return cmds


def rot(r):
    return {"server": [f"execute as @e[type=mannequin,tag=hw_qa] run data merge entity @s {{Rotation:[{r}f,0f]}}"]}


def group_steps(g, items):
    steps = [{"server": ["gamemode creative {player}", "clear {player}", f"tp {{player}} {PX + 0.5} {PY} {PZ} 0 12"]}]
    steps += [{"server": mannequins(items, 3, 1.1)}, {"wait": 3}, {"screenshot": f"{g}_tp3_front"}]
    for r, lab in ((90, "side_r"), (0, "back"), (-90, "side_l"), (135, "q_front_r"), (-135, "q_front_l")):
        steps += [rot(r), {"wait": 2}, {"screenshot": f"{g}_tp3_{lab}"}]
    steps += [{"server": mannequins(items, 3, 1.1, "offhand")}, {"wait": 3}, {"screenshot": f"{g}_tp3_off_front"}]
    for r, lab in ((-90, "off_side_l"), (90, "off_side_r")):
        steps += [rot(r), {"wait": 2}, {"screenshot": f"{g}_tp3_{lab}"}]
    for dist in (10, 25):
        steps += [{"server": mannequins(items, dist, 1.3)}, {"server": [f"tp {{player}} {PX + 0.5} {PY} {PZ} 0 4"]},
                  {"wait": 3}, {"screenshot": f"{g}_tp{dist}_front"}]
    steps += [{"server": ["kill @e[type=mannequin,tag=hw_qa]"]}]
    return steps


def own_steps(items):
    steps = [{"server": ["gamemode creative {player}", "clear {player}", f"tp {{player}} {PX + 0.5} {PY} {PZ} 0 8"]},
             {"wait": 1},
             {"server": [f'item replace entity {{player}} hotbar.{i} with iron_sword[item_model="resona:{it}"]'
                         for i, it in enumerate(items)]}, {"wait": 2}]
    for i, it in enumerate(items):
        lab = it.split("/")[-1]
        steps += [{"key": str(i + 1)}, {"wait": 1.5}, {"screenshot": f"own_fp_{lab}"},
                  {"key": "F5"}, {"wait": 1.2}, {"screenshot": f"own_back_{lab}"},
                  {"key": "F5"}, {"wait": 1.2}, {"screenshot": f"own_front_{lab}"},
                  {"mouse": {"button": "left", "state": "down"}}, {"wait": 0.12},
                  {"screenshot": f"own_front_swing_{lab}"}, {"mouse": {"button": "left", "state": "up"}},
                  {"key": "F5"}, {"wait": 1.0}]
    steps += [{"server": ["clear {player}"]}]
    return steps


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--name", default="weapon3d/hold_r8")
    ap.add_argument("--size", default="1280x720")
    ap.add_argument("--gui", type=int, default=2)
    ap.add_argument("--groups", nargs="*", default=list(GROUPS))
    ap.add_argument("--no-own", action="store_true")
    ap.add_argument("--own", nargs="*", help="items for the own-body pass (default OWN)")
    ap.add_argument("--detail", nargs="*", default=[],
                    help="groups to also run through gen_hero_weapons' full pass (first person + swing + off hand, "
                         "ground + item frames, inventory)")
    ap.add_argument("--out", default="weapon_hold.yml")
    ap.add_argument("--user", default=f"HoldQA{random.randint(10000, 99999)}")
    a = ap.parse_args(argv)
    sc = GH.script(a.user, [], a.name, a.size, a.gui)
    tail = sc["steps"].pop()
    steps = sc["steps"]
    # a stone wall behind the mannequins at 3 blocks gives a neutral backdrop for the silhouettes
    for g in a.groups:
        steps += group_steps(g, GROUPS[g])
    for g in a.detail:
        steps += GH.group_steps(g, GROUPS[g], extended=True)
    if not a.no_own:
        steps += own_steps(W(*a.own) if a.own else OWN)
    sc["steps"] = steps + [tail]
    path = HERE / a.out
    head = "# GENERATED by tools/client/scripts/gen_weapon_hold.py - third-person hold review. Do not edit by hand.\n"
    path.write_text(head + yaml.safe_dump(sc, sort_keys=False, allow_unicode=True, width=220), encoding="utf-8")
    print(path.relative_to(HERE.parent.parent.parent))


if __name__ == "__main__":
    main()
