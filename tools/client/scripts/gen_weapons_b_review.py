#!/usr/bin/env python3
"""Art-director review script for weapons batch B (docs/ART.md "무기 배치 B"): every staff, bellstaff, bellhammer
and tome band model, the six legendaries, the two set weapons and the resonant quiver, seen the way players see them.

    python3 tools/client/scripts/gen_weapons_b_review.py [--gui 2|3] [--groups st bs bh tm leg]
    python3 tools/client/session.py --script tools/client/scripts/weapons_b_review_g2.yml --lock-timeout 7000

Per group of 8 item models (vanilla carriers with minecraft:item_model; the quiver on an arrow): first person
per hotbar slot; mannequins at 3 blocks (front, right, back,
left) and 10 blocks; the items on the ground and in item frames; the survival inventory. A final section
gives the real RPG items (/rpgitem give) and hovers their tooltips.
Output: resourcepack/build/screens/weapons_b/review_g<gui>/. Platform x/z 6500..6530, y 99 (removed at the end).
"""
from __future__ import annotations

import argparse
import random
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
PX, PY, PZ = 6510, 100, 6505
BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]
BOWS: set = set()
GROUPS = {
    "st": [f"staff_{b}" for b in BANDS],
    "bs": [f"bellstaff_{b}" for b in BANDS],
    "bh": [f"bellhammer_{b}" for b in BANDS],
    "tm": [f"tome_{b}" for b in BANDS],
    "q": ["resonant_quiver"],
    "leg": ["prism_heart", "ashen_hymn", "eye_of_hollow", "prism_sage_weapon",
            "dawn_bell", "mire_requiem", "last_toll", "ashen_choir_weapon"],
}
LEVEL = {"prism_heart": 30, "ashen_hymn": 60, "eye_of_hollow": 75, "dawn_bell": 30, "mire_requiem": 60,
         "last_toll": 90, "prism_sage_weapon": 60, "ashen_choir_weapon": 60}
LEVEL.update({f"{f}_{b}": lv for f in ("staff", "bellstaff", "bellhammer", "tome")
              for b, lv in zip(BANDS, [5, 18, 30, 45, 60, 75, 90, 100])})
# character creation clicks (empty slot -> page 2 -> lasher -> confirm x2), per client size / GUI scale
CREATE = {
    (1280, 2): [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)],
    (1920, 3): [(800, 341), (800, 287), (962, 557), (854, 557)],
}


def is_bow(it):
    return it.startswith("bow_") or it in BOWS


def mat(it):
    return "arrow" if it == "resonant_quiver" else "iron_sword"


def model(it):
    return "ammo/resonant_quiver" if it == "resonant_quiver" else f"weapon/{it}"


def stack(it):
    return f'{{id:"minecraft:{mat(it)}",count:1,components:{{"minecraft:item_model":"resona:{model(it)}"}}}}'


def group_steps(g, items, W, H, gui):
    plat = f"fill {PX - 12} {PY - 1} {PZ - 6} {PX + 12} {PY - 1} {PZ + 24} grass_block"
    s = [{"server": ["gamemode creative {player}", "time set noon", "clear {player}", plat, f"tp {{player}} {PX + 0.5} {PY} {PZ + 0.5} 0 8"]},
         {"wait": 1},
         {"server": [f'item replace entity {{player}} hotbar.{i} with {mat(it)}[item_model="resona:{model(it)}"]'
                     for i, it in enumerate(items)]},
         {"wait": 2}]
    for i, it in enumerate(items):
        s += [{"key": str(i + 1)}, {"wait": 1.5}, {"screenshot": f"{g}_fp_{i + 1}_{it}"}]
        if is_bow(it):
            # toggleUse: one right click starts drawing, the next one looses the arrow
            s += [{"click": "right"}, {"wait": 0.25}, {"screenshot": f"{g}_fp_{i + 1}_{it}_draw_a"},
                  {"wait": 0.5}, {"screenshot": f"{g}_fp_{i + 1}_{it}_draw_b"},
                  {"wait": 1.0}, {"screenshot": f"{g}_fp_{i + 1}_{it}_draw_c"},
                  {"click": "right"}, {"wait": 0.8},
                  {"key": "F5"}, {"key": "F5"}, {"wait": 1.2}, {"screenshot": f"{g}_self_{i + 1}_{it}_rest"},
                  {"click": "right"}, {"wait": 1.5}, {"screenshot": f"{g}_self_{i + 1}_{it}_drawn"},
                  {"click": "right"}, {"wait": 0.5}, {"key": "F5"}, {"wait": 1},
                  {"server": ["kill @e[type=arrow,distance=..80]"]}]
    s += [{"key": "9"}]
    n = len(items)
    for dist in (3, 10):
        gap = 1.1 if dist == 3 else 1.3
        xs = [PX + 0.5 + (i - (n - 1) / 2) * gap for i in range(n)]
        cmds = ["kill @e[type=mannequin,tag=wb_rev]"]
        for x, it in zip(xs, items):
            cmds.append(f"summon mannequin {x:.2f} {PY} {PZ + dist} {{Tags:[\"wb_rev\"],Rotation:[180f,0f],immovable:1b,"
                        f"hide_description:1b,equipment:{{mainhand:{stack(it)}}}}}")
        pitch = 12 if dist == 3 else 4
        s += [{"server": cmds}, {"server": [f"tp {{player}} {PX + 0.5} {PY} {PZ} 0 {pitch}"]}, {"wait": 3},
              {"screenshot": f"{g}_tp{dist}_front"}]
        if dist == 3:
            for rot, lab in ((90, "side_r"), (0, "back"), (-90, "side_l")):
                s += [{"server": [f"execute as @e[type=mannequin,tag=wb_rev] run data merge entity @s {{Rotation:[{rot}f,0f]}}"]},
                      {"wait": 2}, {"screenshot": f"{g}_tp3_{lab}"}]
            # close-up of the middle pair from the front-left (3/4 view)
            s += [{"server": ["execute as @e[type=mannequin,tag=wb_rev] run data merge entity @s {Rotation:[150f,0f]}",
                              f"tp {{player}} {PX - 1.5} {PY} {PZ + 1.2} -25 18"]}, {"wait": 2},
                  {"screenshot": f"{g}_tp3_quarter"}]
    s += [{"server": ["kill @e[type=mannequin,tag=wb_rev]"]}]
    xs = [PX + 0.5 + (i - (n - 1) / 2) * 1.25 for i in range(n)]
    cmds = [f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} stone"]
    for x, it in zip(xs, items):
        cmds.append(f"summon item {x:.2f} {PY} {PZ + 2.2} {{Tags:[\"wb_rev\"],PickupDelay:32767,Age:-32768,Item:{stack(it)}}}")
        cmds.append(f"summon item_frame {int(x // 1)} {PY + 1} {PZ + 4} {{Tags:[\"wb_rev\"],Facing:2b,Fixed:1b,Item:{stack(it)}}}")
    s += [{"server": cmds}, {"server": [f"tp {{player}} {PX + 0.5} {PY} {PZ} 0 35"]}, {"wait": 3},
          {"screenshot": f"{g}_ground_frames"},
          {"server": [f"tp {{player}} {PX + 0.5} {PY + 0.6} {PZ + 0.6} 0 62"]}, {"wait": 2},
          {"screenshot": f"{g}_ground_close"}]
    s += [{"server": ["kill @e[tag=wb_rev]", f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} air"]}]
    s += [{"server": ["gamemode survival {player}"]}, {"wait": 1}, {"key": "e"}, {"wait": 2},
          {"move": [8, 8]}, {"screenshot": f"{g}_inventory"}, {"key": "Escape"}, {"wait": 1}]
    return s


def tooltip_steps(items, W, H, gui):
    s = [{"server": ["gamemode survival {player}", "clear {player}"]}, {"wait": 1},
         {"server": [f"rpgitem give {{player}} {it} {LEVEL[it]}" for it in items]}, {"wait": 2},
         {"key": "e"}, {"wait": 2}, {"move": [8, 8]}, {"screenshot": "rpg_inventory"}]
    left = (W / gui - 176) / 2
    top = (H / gui - 166) / 2
    for i, it in enumerate(items[:9]):
        x = int((left + 8 + 18 * i + 8) * gui)
        y = int((top + 142 + 8) * gui)
        s += [{"move": [x, y]}, {"wait": 1}, {"screenshot": f"tooltip_{i + 1}_{it}"}]
    s += [{"key": "Escape"}, {"wait": 1}]
    return s


def script(user, groups, gui, size):
    W, H = map(int, size.split("x"))
    steps = [{"wait_join": 300}, {"wait": 8}, {"screenshot": "select"}]
    for x, y in CREATE[(W, gui)]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [
        {"wait": 4},
        {"server": ["gamerule spawn_mobs false", "gamerule fall_damage false",
                    f"forceload add {PX - 16} {PZ - 16} {PX + 16} {PZ + 32}",
                    f"fill {PX - 12} {PY - 1} {PZ - 6} {PX + 12} {PY - 1} {PZ + 24} grass_block",
                    f"fill {PX - 12} {PY} {PZ - 6} {PX + 12} {PY + 6} {PZ + 24} air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}", f"tp {{player}} {PX + 0.5} {PY} {PZ + 0.5} 0 10",
                    "gamemode creative {player}", "time set noon", "weather clear",
                    "effect give {player} resistance 9999 4 true"]},
        {"wait": 4},
        {"wait_world": 150},
    ]
    for g in groups:
        steps += group_steps(g, GROUPS[g], W, H, gui)
    steps += tooltip_steps(GROUPS["leg"] + ["staff_tundra"], W, H, gui)
    steps += [{"server": ["kill @e[tag=wb_rev]", "kill @e[type=arrow,distance=..80]", "gamemode creative {player}",
                          "clear {player}",
                          f"fill {PX - 12} {PY - 1} {PZ - 6} {PX + 12} {PY - 1} {PZ + 24} air",
                          f"forceload remove {PX - 16} {PZ - 16} {PX + 16} {PZ + 32}"]}]
    # console commands echo into chat for ops: clear it right before every in-world capture
    out = []
    for st in steps:
        if "screenshot" in st and not any(k in str(st["screenshot"]) for k in ("inventory", "tooltip", "select")):
            out.append({"clear_chat": None})
        out.append(st)
    steps = out
    return {"name": f"weapons_b/review_g{gui}",
            "client": {"size": size, "gui_scale": gui, "install_pack": "yes", "render_distance": 4,
                       "lang": "ko_kr", "username": user, "options": {"toggleUse": "true"}},
            "server": {"op": True}, "steps": steps}


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--groups", nargs="*", default=list(GROUPS))
    ap.add_argument("--gui", type=int, default=2)
    ap.add_argument("--user", default=f"ResonaWB{random.randint(10000, 99999)}")
    a = ap.parse_args(argv)
    size = "1280x720" if a.gui == 2 else "1920x1080"
    path = HERE / f"weapons_b_review_g{a.gui}.yml"
    head = ("# GENERATED by tools/client/scripts/gen_weapons_b_review.py - weapons batch B art-director review "
            "(fresh account per generation). Do not edit by hand.\n")
    path.write_text(head + yaml.safe_dump(script(a.user, a.groups, a.gui, size), sort_keys=False,
                                          allow_unicode=True, width=220), encoding="utf-8")
    print(path.relative_to(HERE.parent.parent.parent))


if __name__ == "__main__":
    main()
