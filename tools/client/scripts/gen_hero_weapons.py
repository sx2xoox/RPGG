#!/usr/bin/env python3
"""In-game review script for the hero weapons (tools/pack/art/hero_weapons.py, docs/ART.md "영웅 무기").

    python3 tools/client/scripts/gen_hero_weapons.py [--groups a b] [--name hero/g2] [--gui 2]
    python3 tools/client/session.py --script tools/client/scripts/hero_weapons_g2.yml --lock-timeout 6000

Per group of up to 8 item models (vanilla items carrying minecraft:item_model, so no RPG data is needed):
first person per item (hotbar), then mannequins holding them at 3, 10 and 25 blocks (front, right side,
back, left side), the items on the ground and in item frames, and the survival inventory (hotbar icons).
The test platform (x/z 6300..6340, y 99) is built at the start and removed at the end.
"""
from __future__ import annotations

import argparse
import random
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
PX, PY, PZ = 6320, 100, 6310

HERO = ["greatsword_belfry", "sword_shield_tundra", "daggers_mire", "bow_dunes", "staff_resonant", "tome_deep",
        "bellhammer_rustwood", "bellstaff_fields", "whip_belfry", "chain_sickle_deep", "war_fan_rustwood",
        "twin_fans_resonant"]
GROUPS = {
    "extra": ["weapon/frozen_vow", "weapon/bellsplitter"],
    "hero_a": [f"weapon/{h}" for h in HERO[:6]] + ["weapon/first_toll"],
    "hero_b": [f"weapon/{h}" for h in HERO[6:]],
    # groups of four: all four mannequins fit the 3-block frame from every side (r5 onward)
    "h1": [f"weapon/{h}" for h in HERO[0:4]],
    "h2": [f"weapon/{h}" for h in HERO[4:8]],
    "h3": [f"weapon/{h}" for h in HERO[8:12]],
    "legend": ["weapon/first_toll", "weapon/frozen_vow", "weapon/bellsplitter"],
    # r6 re-check: whip third-person spin, swing frames of one heavy / magic / light / fan family
    "r6": ["weapon/whip_belfry", "weapon/greatsword_belfry", "weapon/bellhammer_rustwood", "weapon/twin_fans_resonant"],
}


def stack(model, mat="iron_sword"):
    return f'{{id:"minecraft:{mat}",count:1,components:{{"minecraft:item_model":"resona:{model}"}}}}'


def bow_draw_steps():
    """Draw the hero bow for real (bow base item, creative needs no arrows): first person while drawing and at
    full draw, then the player's own body in third person (back and front) at full draw."""
    it = "weapon/bow_dunes"
    # creative (survival without arrows cannot draw - r5) and an arrow in the inventory either way
    steps = [{"server": ["gamemode creative {player}", "clear {player}",
                         f'item replace entity {{player}} hotbar.0 with bow[item_model="resona:{it}"]',
                         "item replace entity {player} inventory.0 with arrow 16",
                         f"tp {{player}} {PX} {PY} {PZ} 0 8"]}, {"key": "1"}, {"wait": 1.5}]
    steps += [{"mouse": {"button": "right", "state": "down"}}, {"wait": 0.35}, {"screenshot": "bow_draw_fp_early"},
              {"wait": 1.4}, {"screenshot": "bow_draw_fp_full"},
              {"key": "F5"}, {"wait": 1.0}, {"screenshot": "bow_draw_tp_back"},
              {"key": "F5"}, {"wait": 1.0}, {"screenshot": "bow_draw_tp_front"},
              {"key": "F5"}, {"mouse": {"button": "right", "state": "up"}}, {"wait": 1.0}]
    # own body in third person holding each hero weapon is covered by the mannequins; one F5 pass for the bow at rest
    steps += [{"key": "F5"}, {"wait": 1.0}, {"screenshot": "bow_rest_tp_back"}, {"key": "F5"}, {"key": "F5"}, {"wait": 0.5},
              {"server": ["clear {player}"]}]
    return steps


def inventory_steps():
    """Every hero icon (and the three legendary greatswords) in the survival inventory + hotbar."""
    items = [f"weapon/{h}" for h in HERO] + GROUPS["legend"]
    cmds = ["clear {player}", "gamemode survival {player}"]
    for i, it in enumerate(items):
        slot = f"hotbar.{i}" if i < 9 else f"inventory.{i - 9}"
        cmds.append(f'item replace entity {{player}} {slot} with iron_sword[item_model="resona:{it}"]')
    return [{"server": cmds}, {"wait": 1.5}, {"key": "1"}, {"wait": 1}, {"screenshot": "icons_hotbar"},
            {"key": "e"}, {"wait": 2}, {"move": [8, 8]}, {"screenshot": "icons_inventory"}, {"key": "Escape"},
            {"wait": 1}, {"server": ["clear {player}", "gamemode creative {player}"]}]


def group_steps(group, items, extended=False):
    plat = f"fill {PX - 12} {PY - 1} {PZ - 6} {PX + 12} {PY - 1} {PZ + 30} grass_block"
    steps = [{"server": ["gamemode creative {player}", "clear {player}", plat, f"tp {{player}} {PX} {PY} {PZ} 0 8"]},
             {"wait": 1},
             {"server": [f'item replace entity {{player}} hotbar.{i} with iron_sword[item_model="resona:{it}"]'
                         for i, it in enumerate(items)]},
             {"wait": 2}]
    for i, it in enumerate(items):
        lab = it.split('/')[-1]
        steps += [{"key": str(i + 1)}, {"wait": 1.5}, {"screenshot": f"{group}_fp_{i + 1}_{lab}"}]
        if extended:
            # mid-swing frame (attack swing is 6 ticks; the capture lands inside it)
            # (a 50 ms click can fall between two client frames at ~19 FPS and never register - r5)
            steps += [{"mouse": {"button": "left", "state": "down"}}, {"wait": 0.12},
                      {"screenshot": f"{group}_fp_{i + 1}_{lab}_swing"}, {"mouse": {"button": "left", "state": "up"}},
                      {"wait": 1}]
    if extended:
        steps += [{"key": "9"}]
        for i, it in enumerate(items):
            lab = it.split('/')[-1]
            steps += [{"server": [f'item replace entity {{player}} weapon.offhand with iron_sword[item_model="resona:{it}"]']},
                      {"wait": 1.5}, {"screenshot": f"{group}_fp_left_{i + 1}_{lab}"}]
        steps += [{"server": ["item replace entity {player} weapon.offhand with air"]}]
    steps += [{"key": "9"}, {"server": ["item replace entity {player} hotbar.8 with air"]}]
    n = len(items)
    for dist in (3, 10, 25):
        gap = 1.1 if dist == 3 else 1.3
        xs = [PX + 0.5 + (i - (n - 1) / 2) * gap for i in range(n)]
        cmds = ["kill @e[type=mannequin,tag=hw_qa]"]
        for x, it in zip(xs, items):
            cmds.append(f"summon mannequin {x:.2f} {PY} {PZ + dist} {{Tags:[\"hw_qa\"],Rotation:[180f,0f],immovable:1b,"
                        f"hide_description:1b,equipment:{{mainhand:{stack(it)}}}}}")
        pitch = 12 if dist == 3 else 4
        steps += [{"server": cmds}, {"server": [f"tp {{player}} {PX + 0.5} {PY} {PZ} 0 {pitch}"]}, {"wait": 3},
                  {"screenshot": f"{group}_tp{dist}_front"}]
        if dist == 3:
            for rot, lab in ((90, "side_r"), (0, "back"), (-90, "side_l")):
                steps += [{"server": [f"execute as @e[type=mannequin,tag=hw_qa] run data merge entity @s {{Rotation:[{rot}f,0f]}}"]},
                          {"wait": 2}, {"screenshot": f"{group}_tp3_{lab}"}]
            if extended:
                # same mannequins with the weapon moved to the off hand (thirdperson_lefthand)
                sel = "@e[type=mannequin,tag=hw_qa]"
                steps += [{"server": [f"execute as {sel} run item replace entity @s weapon.offhand from entity @s weapon.mainhand",
                                      f"execute as {sel} run item replace entity @s weapon.mainhand with air"]}]
                for rot, lab in ((180, "front"), (-90, "side_l"), (90, "side_r")):
                    steps += [{"server": [f"execute as {sel} run data merge entity @s {{Rotation:[{rot}f,0f]}}"]},
                              {"wait": 2}, {"screenshot": f"{group}_tp3_left_{lab}"}]
    steps += [{"server": ["kill @e[type=mannequin,tag=hw_qa]"]}]
    xs = [PX + 0.5 + (i - (n - 1) / 2) * 1.25 for i in range(n)]
    cmds = [f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} stone"]
    for x, it in zip(xs, items):
        cmds.append(f"summon item {x:.2f} {PY} {PZ + 2.2} {{Tags:[\"hw_qa\"],PickupDelay:32767,Age:-32768,Item:{stack(it)}}}")
        cmds.append(f"summon item_frame {int(x // 1)} {PY + 1} {PZ + 4} {{Tags:[\"hw_qa\"],Facing:2b,Fixed:1b,Item:{stack(it)}}}")
    steps += [{"server": cmds}, {"server": [f"tp {{player}} {PX + 0.5} {PY} {PZ} 0 35"]}, {"wait": 3},
              {"screenshot": f"{group}_ground_frames"}]
    steps += [{"server": ["kill @e[tag=hw_qa]", f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} air"]}]
    steps += [{"server": ["gamemode survival {player}"]}, {"wait": 1}, {"key": "e"}, {"wait": 2},
              {"move": [8, 8]}, {"screenshot": f"{group}_inventory"}, {"key": "Escape"}, {"wait": 1}]
    return steps


def script(user, groups, name, size, gui, extended=False, bow=False, inventory=False):
    k = int(size.split("x")[0]) / 1280          # select-screen clicks were measured at 1280x720 GUI 2
    c = lambda x, y: {"button": "left", "x": round(x * k), "y": round(y * k)}
    steps = [
        {"wait_join": 300},
        {"wait": 8},
        {"screenshot": "select"},
        # new character through the select screen (1280x720, GUI 2): empty slot -> page 2 -> lasher -> confirm x2
        {"click": c(533, 227)}, {"wait": 3},
        {"click": c(784, 370)}, {"wait": 3},
        {"click": c(532, 190)}, {"wait": 3},
        {"click": c(641, 371)}, {"wait": 3},
        {"click": c(569, 371)}, {"wait": 6},
        {"server": ["gamerule spawn_mobs false", "gamerule fall_damage false",
                    f"forceload add {PX - 16} {PZ - 16} {PX + 16} {PZ + 32}",
                    f"fill {PX - 12} {PY - 1} {PZ - 6} {PX + 12} {PY - 1} {PZ + 30} grass_block",
                    f"fill {PX - 12} {PY} {PZ - 6} {PX + 12} {PY + 6} {PZ + 30} air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}", f"tp {{player}} {PX} {PY} {PZ} 0 10",
                    "gamemode creative {player}", "time set noon", "weather clear",
                    "effect give {player} resistance 9999 4 true"]},
        {"wait": 4},
        {"wait_world": 150},
    ]
    if inventory:
        steps += inventory_steps()
    for g in groups:
        steps += group_steps(g, GROUPS[g], extended)
    if bow:
        steps += bow_draw_steps()
    steps += [{"server": ["kill @e[tag=hw_qa]", "gamemode creative {player}", "clear {player}",
                          f"fill {PX - 12} {PY - 1} {PZ - 6} {PX + 12} {PY - 1} {PZ + 30} air",
                          f"forceload remove {PX - 16} {PZ - 16} {PX + 16} {PZ + 32}"]}]
    return {"name": name, "client": {"size": size, "gui_scale": gui, "install_pack": "yes", "render_distance": 4,
                                     "lang": "ko_kr", "username": user},
            "server": {"op": True}, "steps": steps}


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--groups", nargs="*", default=["hero_a", "hero_b"])
    ap.add_argument("--name", default="hero/g2")
    ap.add_argument("--gui", type=int, default=2)
    ap.add_argument("--out", default="hero_weapons_g2.yml")
    ap.add_argument("--user", default=f"HeroQA{random.randint(10000, 99999)}")
    ap.add_argument("--size", default="1280x720", help="1920x1080 with --gui 3 keeps the GUI-2 click layout (x1.5)")
    ap.add_argument("--extended", action="store_true", help="also swing frames, left hand (first + third person)")
    ap.add_argument("--bow", action="store_true", help="draw the hero bow for real (first + own third person)")
    ap.add_argument("--inventory", action="store_true", help="all hero icons in the survival inventory first")
    a = ap.parse_args(argv)
    path = HERE / a.out
    head = "# GENERATED by tools/client/scripts/gen_hero_weapons.py - hero weapon in-game review. Do not edit by hand.\n"
    path.write_text(head + yaml.safe_dump(script(a.user, a.groups, a.name, a.size, a.gui, a.extended, a.bow,
                                                                 a.inventory), sort_keys=False,
                                          allow_unicode=True, width=220), encoding="utf-8")
    print(path.relative_to(HERE.parent.parent.parent))


if __name__ == "__main__":
    main()
