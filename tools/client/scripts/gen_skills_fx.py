#!/usr/bin/env python3
"""Generates the in-game QA script for the skills-fx art batch: tools/client/scripts/skills_fx_g2.yml.

    python3 tools/client/scripts/gen_skills_fx.py
    python3 tools/client/session.py --script tools/client/scripts/skills_fx_g2.yml

One session (1280x720, GUI 2, ko_kr). Fresh character through the select screen, then:
1. FX showcase: every fx/* model of the batch as item displays with the billboard the plugin uses
   (spin: false -> center, spin / show -> fixed), from the front and from above.
2. HUD glyphs: all 60 icon.skill.* glyphs printed in chat (font resona:icons), spec icons in the hotbar.
3. Per class (vanguard, seeker, arcanist, cantor): /rpgclass setclass + setlevel 90 + setspec, learn
   five skills, open /skills (menu + tooltips), equip the five into the bar, enter the stance (F with the
   class weapon) -> stance HUD screenshot, cast the skills with fx at a training dummy (first person for
   projectiles / zones, third person for the ultimates' show models), then the other spec's menu.
Captures: resourcepack/build/screens/skills_fx/g2/.
"""
from __future__ import annotations

import json
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent.parent
W, H, G = 1280, 720, 2
K = 1.0          # pointer scale: coordinates below are for 1280x720 at GUI 2 (GUI space 640x360)
PX, PY, PZ = 6008, 100, 6004
LIST = [1, 2, 3, 4, 5, 6, 7, 10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25]
BAR = [37, 38, 39, 40, 41]

CLASSES = {
    # class: (weapon, spec shown, other spec, learn+bar (list indices), casts [(slot key, label, wait, third person)])
    "vanguard": ("greatsword_fields", "breaker", "guardian", [0, 3, 5, 9, 8],
                 [("1", "earth_cleave", 0.5, False), ("5", "titans_fall_a", 0.5, True), (None, "titans_fall_b", 0.9, True)]),
    "seeker": ("bow_fields", "trapper", "sniper", [0, 2, 5, 11, 8],
               [("3", "snare_trap", 1.0, False), ("4", "blast_trap", 1.0, False), ("5", "storm_of_arrows", 1.2, True)]),
    "arcanist": ("staff_fields", "chronomancer", "elementalist", [0, 1, 5, 11, 8],
                 [("1", "fireball", 0.35, False), ("2", "frost_lance", 0.2, False), ("3", "time_warp", 1.0, False),
                  ("5", "singularity", 0.8, True)]),
    "cantor": ("bellhammer_fields", "judicator", "hymnist", [0, 2, 7, 11, 8],
               [("3", "guardian_totem", 1.2, False), ("5", "grand_toll_a", 0.6, True), (None, "grand_toll_b", 0.8, True)]),
}
# skills cast through /rpgclass castskill as a fallback when the stance cast cannot (resource, target rules)
FX_SKILLS = {"vanguard": ["titans_fall"], "seeker": ["snare_trap", "blast_trap", "storm_of_arrows"],
             "arcanist": ["fireball", "frost_lance", "time_warp", "singularity"],
             "cantor": ["guardian_totem", "grand_toll"]}

FX = [  # model, billboard, scale, x offset, z offset, y offset, yaw
    ("fx/fireball", "center", 0.8, -4.0, 4, 1.2, 0),
    ("fx/frost_lance", "fixed", 0.9, -2.0, 4, 1.2, 90),
    ("fx/snare_trap", "center", 0.9, 0.0, 4, 0.15, 0),
    ("fx/blast_trap", "center", 0.7, 2.0, 4, 0.1, 0),
    ("fx/guardian_totem", "center", 1.2, 4.0, 4, 0.6, 0),
    ("fx/time_warp", "fixed", 1.4, -3.0, 7, 0.4, 0),
    ("fx/ult/titan_crater", "fixed", 2.0, 0.0, 7, 0.05, 0),
    ("fx/ult/arrow_sigil", "fixed", 2.0, 3.0, 7, 0.05, 0),
    ("fx/ult/toll_wave", "fixed", 2.0, 6.0, 7, 0.1, 0),
]
FX_ULT = [
    ("fx/ult/titan_blade", "fixed", 1.4, -5.0, 7, 2.6, 0),
    ("fx/ult/sky_bow", "fixed", 1.3, -1.8, 7, 2.6, 0),
    ("fx/ult/singularity_core", "fixed", 1.4, 1.5, 7, 1.8, 0),
    ("fx/ult/singularity_ring", "fixed", 0.8, 1.5, 6, 1.8, 30),
    ("fx/ult/grand_bell", "fixed", 1.4, 5.0, 7, 2.2, 0),
]


# training dummies are persistent mannequins; "dummy remove" takes the nearest one within 5 blocks of the
# player, so stand on the dummy spot (PZ + 8) and repeat (also clears leftovers of interrupted runs)
DUMMY_CLEANUP = ([f"tp {{player}} {PX} {PY} {PZ + 8} 180 0"]
                 + ["execute as {player} run rpgcombat dummy remove"] * 6)


def slot_xy(slot):
    return 496 + 36 * (slot % 9), 190 + 36 * (slot // 9)


def click(slot, button="left"):
    x, y = slot_xy(slot)
    return [{"click": {"button": button, "x": x, "y": y}}, {"wait": 0.6}]


def display_cmd(model, bill, scale, dx, dz, dy, yaw):
    import math
    a = math.radians(yaw) / 2
    q = f"[0f,{math.sin(a):.4f}f,0f,{math.cos(a):.4f}f]"
    return (f"summon item_display {PX + dx:.2f} {PY + dy:.2f} {PZ + dz:.2f} {{Tags:[\"sfx_qa\"],billboard:\"{bill}\","
            f"brightness:{{sky:15,block:15}},item_display:\"fixed\",transformation:{{left_rotation:{q},"
            f"right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[{scale}f,{scale}f,{scale}f]}},"
            f"item:{{id:\"minecraft:paper\",count:1,components:{{\"minecraft:item_model\":\"resona:{model}\"}}}}}}")


def fx_steps():
    tp = f"tp {{player}} {PX} {PY} {PZ} 0 20"
    steps = [{"server": [tp, "clear {player}"] + [display_cmd(*f) for f in FX]}, {"wait": 3},
             {"screenshot": "fx_front"},
             {"server": [f"tp {{player}} {PX} {PY + 5} {PZ - 1} 0 40"]}, {"wait": 2}, {"screenshot": "fx_above"},
             {"server": [f"tp {{player}} {PX + 7} {PY + 2} {PZ + 2} 50 25"]}, {"wait": 2}, {"screenshot": "fx_side"},
             {"server": ["kill @e[tag=sfx_qa]", f"tp {{player}} {PX} {PY} {PZ - 2} 0 -12"]
              + [display_cmd(*f) for f in FX_ULT]}, {"wait": 3}, {"screenshot": "fx_ult_front"},
             {"server": ["execute as @e[tag=sfx_qa] run data merge entity @s {transformation:{left_rotation:"
                         "[0f,0.3827f,0f,0.9239f]}}"]}, {"wait": 2}, {"screenshot": "fx_ult_turned"},
             {"server": ["kill @e[tag=sfx_qa]"]}]
    return steps


def glyph_steps():
    sys_path = ROOT / "tools" / "pack" / "art"
    import sys
    sys.path.insert(0, str(sys_path))
    import skill_icons as si
    man = json.loads((ROOT / "resourcepack" / "build" / "manifest.json").read_text(encoding="utf-8"))
    glyphs = man["glyphs"]
    cp = lambda i: chr(int(glyphs[f"icon.skill.{i}"]["codepoint"][2:], 16))
    lines = []
    for cls in ("vanguard", "seeker", "arcanist", "cantor"):
        ids = [cp(i) for i in si.ORDER[cls]]
        lines += [ids[:8], ids[8:]]            # 8 + 7 per line: one class row never wraps in the chat box
    specs = list(si.ORDER["spec"])
    cmds = ["clear {player}", "gamemode survival {player}"]
    cmds += [f'give {{player}} paper[item_model="resona:gui/spec/{s}"]' for s in specs]
    # one component per glyph (font resona:icons) + a default-font space: the icons font has no space glyph
    tell = ["tellraw {player} [{text:\"\"}," + ",".join(f'{{text:"{g}",font:"resona:icons"}},{{text:" ",font:"minecraft:default"}}' for g in l) + "]"
            for l in lines]
    return [{"server": cmds}, {"wait": 2}, "clear_chat", {"server": tell}, {"wait": 1}, {"screenshot": "glyphs_chat"},
            {"key": "e"}, {"wait": 2}, {"move": [8, 8]}, {"screenshot": "spec_icons_inventory"}, {"key": "Escape"},
            {"wait": 1}, {"server": ["gamemode creative {player}", "clear {player}"]}]


def class_steps(cls):
    weapon, spec, other, picks, casts = CLASSES[cls]
    from_dummy = f"tp {{player}} {PX} {PY} {PZ - 1} 0 8"
    steps = [{"server": [f"rpgclass setclass {{player}} {cls}", f"rpgclass setlevel {{player}} 90",
                         f"rpgclass setspec {{player}} {spec}", "clear {player}", "kill @e[tag=sfx_qa]",
                         f"tp {{player}} {PX} {PY} {PZ + 8} 180 0"] + DUMMY_CLEANUP},
             {"wait": 1.5},
             {"server": ["execute as {player} run rpgcombat dummy spawn 90", from_dummy, "gamemode survival {player}",
                         f"rpgitem give {{player}} {weapon} 90", "effect give {player} resistance 9999 4 true",
                         "effect give {player} saturation 9999 1 true"]},
             {"wait": 1.5}]
    # open /skills, learn the five with right-clicks (skill points from level 90; no casts, so no cooldowns)
    steps += ["clear_chat", {"chat": "/skills"}, {"wait": 2.5}, {"move": [1180, 80]}, {"wait": 0.5},
              {"screenshot": f"{cls}_menu_unlearned"}]
    for idx in picks:
        steps += click(LIST[idx], "right")
    steps += [{"move": [1180, 80]}, {"wait": 0.6}, {"screenshot": f"{cls}_menu"}]
    x, y = slot_xy(LIST[picks[0]])
    steps += [{"move": [x, y]}, {"wait": 1}, {"screenshot": f"{cls}_menu_tooltip_skill"}]
    x, y = slot_xy(LIST[8])
    steps += [{"move": [x, y]}, {"wait": 1}, {"screenshot": f"{cls}_menu_tooltip_ult"}]
    for j, idx in enumerate(picks):
        steps += click(LIST[idx]) + click(BAR[j])
    steps += [{"move": [1180, 80]}, {"wait": 0.8}, {"screenshot": f"{cls}_menu_equipped"}, {"key": "Escape"}, {"wait": 1},
              {"key": "1"}, {"wait": 0.6}, {"key": "f"}, {"wait": 1.5}, {"screenshot": f"{cls}_stance_hud"}]
    third = False
    for key, label, wait, tp in casts:
        if tp and not third:
            steps += [{"key": "F5"}, {"wait": 0.8}]
            third = True
        if key:
            steps += [{"key": key}, {"wait": wait}, {"screenshot": f"{cls}_cast_{label}"}, {"wait": 1.4}]
        else:
            steps += [{"wait": wait}, {"screenshot": f"{cls}_cast_{label}"}, {"wait": 1.0}]
    if third:
        steps += [{"key": "F5"}, {"key": "F5"}, {"wait": 0.5}]
    steps += [{"wait": 1}, {"screenshot": f"{cls}_stance_hud_cooldowns"}]
    # fallback: casts through the command (the player's own aim), framed the same way
    steps += [{"key": "F5"}, {"wait": 0.5}]
    for sk in FX_SKILLS[cls]:
        w = 0.7 if sk not in ("fireball", "frost_lance") else 0.3
        steps += [{"server": [f"rpgclass castskill {{player}} {sk}"]}, {"wait": w}, {"screenshot": f"{cls}_cmd_{sk}"},
                  {"wait": 2.2}]
    steps += [{"key": "F5"}, {"key": "F5"}, {"wait": 0.5}]
    # the other spec's skills in the menu
    steps += [{"key": "f"}, {"wait": 0.5}, {"server": [f"rpgclass setspec {{player}} {other}"]}, {"wait": 1},
              {"chat": "/skills"}, {"wait": 2.5}, {"move": [1180, 80]}, {"wait": 0.5},
              {"screenshot": f"{cls}_menu_{other}"}, {"key": "Escape"}, {"wait": 1}]
    return steps


def _skill_ids(cls, spec):
    d = yaml.safe_load((ROOT / "plugin/src/main/resources/content/classes/classes.yml").read_text(encoding="utf-8"))[cls]
    return list(d["skills"]) + [d["ultimate"]] + list(d["specs"][spec]["skills"])


def script(user, classes=None, fx=True, glyphs=True):
    steps = [
        {"wait_join": 300},
        {"wait": 8},
        {"screenshot": "select"},
        # new character: empty slot -> class list page 2 -> first class -> confirm -> confirm (as weapons_c)
        {"click": {"button": "left", "x": 533, "y": 227}}, {"wait": 3},
        {"click": {"button": "left", "x": 784, "y": 370}}, {"wait": 3},
        {"click": {"button": "left", "x": 532, "y": 190}}, {"wait": 3},
        {"click": {"button": "left", "x": 641, "y": 371}}, {"wait": 3},
        {"click": {"button": "left", "x": 569, "y": 371}}, {"wait": 6},
        # 65x65 platform (leaps and dashes stay on it), no fall damage
        {"server": ["fill -4 -63 -4 4 -63 4 grass_block keep", "gamerule spawn_mobs false", "gamerule fall_damage false",
                    "forceload add 5976 5976 6040 6040", "fill 5976 99 5976 6040 99 6040 grass_block",
                    "fill 5976 100 5976 6040 106 6040 air", "fill 5976 107 5976 6040 113 6040 air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}",
                    f"tp {{player}} {PX} {PY} {PZ} 0 10", "gamemode creative {player}", "time set noon",
                    "gamerule advance_time false", "weather clear", "effect give {player} resistance 9999 4 true"]},
        {"wait": 4},
        {"wait_world": 150},
        {"server": ["rpgclass setlevel {player} 90"]},
        {"wait": 1},
    ]
    if fx:
        steps += fx_steps()
    if glyphs:
        steps += glyph_steps()
    for cls in CLASSES:
        if classes and cls not in classes:
            continue
        steps += class_steps(cls)
    steps += [{"server": ["kill @e[tag=sfx_qa]"] + DUMMY_CLEANUP + [
                          "gamemode creative {player}", "clear {player}", "fill 5976 99 5976 6040 99 6040 air",
                          "gamerule advance_time true", "gamerule fall_damage true",
                          "forceload remove 5976 5976 6040 6040"]}]
    if K != 1:     # same 640x360 GUI space (e.g. 1920x1080 at GUI 3): scale pointer coordinates
        for st in steps:
            if isinstance(st, dict) and isinstance(st.get("click"), dict):
                st["click"]["x"], st["click"]["y"] = round(st["click"]["x"] * K), round(st["click"]["y"] * K)
            if isinstance(st, dict) and "move" in st:
                st["move"] = [round(v * K) for v in st["move"]]
    tag = f"g{G}" if (W, H) == (1280, 720) else f"{W}x{H}_g{G}"
    return {
        "name": f"skills_fx/{tag}" if not classes else f"skills_fx/adhoc_{tag}",
        "client": {"size": f"{W}x{H}", "gui_scale": G, "install_pack": "yes", "render_distance": 4,
                   "lang": "ko_kr", "username": user},
        "server": {"op": True},
        "steps": steps,
    }


def main(argv=None):
    import argparse
    import random
    ap = argparse.ArgumentParser()
    ap.add_argument("--user", default=f"SkillsFx{random.randint(10000, 99999)}")
    ap.add_argument("--size", default="1280x720", help="client size; with --gui it must give a 640x360 GUI space")
    ap.add_argument("--gui", type=int, default=2)
    ap.add_argument("--classes", nargs="*", help="only these classes (writes skills_fx_adhoc_g2.yml)")
    ap.add_argument("--no-fx", action="store_true")
    ap.add_argument("--no-glyphs", action="store_true")
    a = ap.parse_args(argv)
    global W, H, G, K
    W, H = (int(v) for v in a.size.split("x"))
    G = a.gui
    assert W // G == 640 and H // G == 360, "pointer coordinates are authored for a 640x360 GUI space"
    K = G / 2
    tag = f"g{G}" if (W, H) == (1280, 720) else f"{W}x{H}_g{G}"
    path = HERE / (f"skills_fx_adhoc_{tag}.yml" if a.classes is not None else f"skills_fx_{tag}.yml")
    head = ("# GENERATED by tools/client/scripts/gen_skills_fx.py - skills-fx batch in-game QA "
            "(fx displays, skill glyphs, skill menu, stance HUD, casts). Do not edit by hand.\n")
    body = script(a.user, a.classes, not a.no_fx, not a.no_glyphs)
    path.write_text(head + yaml.safe_dump(body, sort_keys=False, allow_unicode=True, width=200), encoding="utf-8")
    print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
