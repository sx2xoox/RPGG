#!/usr/bin/env python3
"""In-game QA for the lasher / dancer advanced-kit art: skill icons, ultimate FX models, casts.

    python3 tools/client/scripts/gen_adv_art.py            # writes tools/client/scripts/adv_art_g2.yml
    python3 tools/client/session.py --script tools/client/scripts/adv_art_g2.yml --deploy-plugin --lock-timeout 6000

One session (1280x720, GUI 2, ko_kr), fresh character through the select screen, then:
1. FX showcase: fx/ult/great_whip, fx/ult/great_sickle, fx/ult/guard_fan as item displays (billboard fixed, the
   way SkillRuntime.show spawns them), front and side.
2. HUD glyphs: the 14 new icon.skill.* glyphs in chat.
3. Per spec (binder, thunderlash, bladedancer, rhythmist): setclass + level 90 + setspec, /skills menu
   (spec skills + ultimate, tooltips), equip spec skills + ultimate, stance HUD, cast each at three training
   dummies in third person (two captures per cast), then the talent screen and the spec screen.
4. Weapon variants of the ultimates: chain sickle (great_sickle) and twin fans (guard_fan at the aimed spot).
Captures: resourcepack/build/screens/followup/advanced/art/<tag>/.
"""
from __future__ import annotations

import json
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent.parent
PX, PY, PZ = 6008, 100, 6004
LIST = [1, 2, 3, 4, 5, 6, 7, 10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25]
BAR = [37, 38, 39, 40, 41]
NEW = ["lashing_snare", "tether", "cinch", "lightning_lash", "shock_burst", "finisher", "first_crack",
       "gust_cut", "counter_dance", "gale_flurry", "keep_time", "rhythm_cheer", "onrush", "twelve_fans"]

# spec: (class, weapon, casts [(bar key, label, distance to the dummies, aim framing, waits for the captures)])
# aim framing: "dir" looks 25 degrees down the cast line (shapes are flattened, the camera rises to show the ground),
# "enemy" looks at the middle dummy (the raycast needs it), "ground" looks at the dummies' feet (the ground point).
SPECS = {
    "binder": ("lasher", "whip_fields", [("1", "lashing_snare", 4, "dir", (0.15, 0.4)),
                                         ("2", "tether", 6, "enemy", (0.3, 1.5)),
                                         ("3", "cinch", 6, "ground", (0.3, 0.5, 0.5)),
                                         ("4", "first_crack", 6, "dir", (0.55, 0.3, 0.5))]),
    "thunderlash": ("lasher", "whip_fields", [("1", "lightning_lash", 7, "dir", (0.15, 0.4)),
                                              ("2", "shock_burst", 6, "enemy", (0.15, 0.4)),
                                              ("3", "finisher", 6, "dir", (0.15, 0.4))]),
    "bladedancer": ("dancer", "war_fan_fields", [("1", "gust_cut", 4, "dir", (0.15, 0.4)),
                                                 ("2", "counter_dance", 3, "dir", (0.3, 1.0)),
                                                 ("3", "gale_flurry", 3, "enemy", (0.2, 0.5)),
                                                 ("4", "twelve_fans", 3, "dir", (0.6, 0.8, 1.2))]),
    "rhythmist": ("dancer", "war_fan_fields", [("1", "keep_time", 4, "dir", (0.2, 0.6)),
                                               ("2", "rhythm_cheer", 4, "dir", (0.2, 0.6)),
                                               ("3", "onrush", 9, "ground", (0.35, 0.5))]),
}
FX = [  # model, scale, x offset, z offset, y offset, yaw
    ("fx/ult/great_whip", 1.0, -3.5, 4, 1.6, 90),
    ("fx/ult/great_sickle", 0.9, 0.5, 4, 1.2, 0),
    ("fx/ult/guard_fan", 1.4, 3.5, 4, 1.2, 0),
]
DUMMY_SPOTS = [(-2, 0), (0, 1), (2, 0)]       # around (PX, PZ + 8)


def slot_xy(slot):
    return 496 + 36 * (slot % 9), 190 + 36 * (slot // 9)


def click(slot, button="left"):
    x, y = slot_xy(slot)
    return [{"click": {"button": button, "x": x, "y": y}}, {"wait": 0.6}]


def hover(slot, name):
    x, y = slot_xy(slot)
    return [{"move": [x, y]}, {"wait": 1}, {"screenshot": name}]


def display_cmd(model, scale, dx, dz, dy, yaw):
    import math
    a = math.radians(yaw) / 2
    q = f"[0f,{math.sin(a):.4f}f,0f,{math.cos(a):.4f}f]"
    return (f"summon item_display {PX + dx:.2f} {PY + dy:.2f} {PZ + dz:.2f} {{Tags:[\"adv_qa\"],billboard:\"fixed\","
            f"brightness:{{sky:15,block:15}},item_display:\"fixed\",transformation:{{left_rotation:{q},"
            f"right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[{scale}f,{scale}f,{scale}f]}},"
            f"item:{{id:\"minecraft:paper\",count:1,components:{{\"minecraft:item_model\":\"resona:{model}\"}}}}}}")


def dummies_clear():
    out = []
    for dx, dz in DUMMY_SPOTS:
        out += [f"tp {{player}} {PX + dx} {PY} {PZ + 8 + dz} 180 0", "execute as {player} run rpgcombat dummy remove",
                "execute as {player} run rpgcombat dummy remove"]
    return out


def dummies_spawn():
    out = []
    for dx, dz in DUMMY_SPOTS:
        out += [f"tp {{player}} {PX + dx} {PY} {PZ + 8 + dz} 180 0", "execute as {player} run rpgcombat dummy spawn 90"]
    return out


def stand(dist, aim="enemy"):
    """Third person framing: player `dist` blocks in front of the middle dummy, facing it (see SPECS for `aim`)."""
    if aim == "dir":
        return f"execute as {{player}} run tp @s {PX} {PY} {PZ + 9 - dist} 0 25"
    y = PY if aim == "ground" else PY + 1
    return (f"execute as {{player}} run tp @s {PX} {PY} {PZ + 9 - dist} facing {PX} {y} {PZ + 9}")


def fx_steps():
    return [{"server": [f"tp {{player}} {PX} {PY} {PZ - 2} 0 5", "kill @e[tag=adv_qa]"] + [display_cmd(*f) for f in FX]},
            {"wait": 3}, {"screenshot": "fx_front"},
            {"server": [f"tp {{player}} {PX + 8} {PY + 1} {PZ + 4} 90 5"]}, {"wait": 2}, {"screenshot": "fx_side"},
            {"server": [f"tp {{player}} {PX + 0.5} {PY + 5} {PZ + 4} 0 90"]}, {"wait": 2}, {"screenshot": "fx_above"},
            {"server": ["kill @e[tag=adv_qa]"]}]


def glyph_steps():
    man = json.loads((ROOT / "resourcepack" / "build" / "manifest.json").read_text(encoding="utf-8"))
    g = man["glyphs"]
    cp = lambda i: chr(int(g[f"icon.skill.{i}"]["codepoint"][2:], 16))
    lines = [[cp(i) for i in NEW[:7]], [cp(i) for i in NEW[7:]]]
    tell = ["tellraw {player} [{text:\"\"}," + ",".join(f'{{text:"{c}",font:"resona:icons"}},{{text:" ",font:"minecraft:default"}}'
                                                     for c in l) + "]" for l in lines]
    return ["clear_chat", {"server": tell}, {"wait": 1}, {"screenshot": "glyphs_chat"}]


def spec_steps(spec):
    cls, weapon, casts = SPECS[spec]
    steps = [{"server": [f"rpgclass setclass {{player}} {cls}", "rpgclass setlevel {player} 90",
                         f"rpgclass setspec {{player}} {spec}", "clear {player}", "kill @e[tag=adv_qa]",
                         "gamemode creative {player}"] + dummies_clear() + dummies_spawn()
                        + [stand(6), "gamemode survival {player}", f"rpgitem give {{player}} {weapon} 90",
                           "effect give {player} saturation 9999 1 true", "rpgcombat heal {player}"]},
             {"wait": 1.5}, "clear_chat", {"chat": "/skills"}, {"wait": 2.5}, {"move": [1180, 80]}, {"wait": 0.5},
             {"screenshot": f"{spec}_menu_unlearned"}]
    picks = [9, 10, 11, 8]
    for idx in picks:
        steps += click(LIST[idx], "right")
    steps += [{"move": [1180, 80]}, {"wait": 0.6}, {"screenshot": f"{spec}_menu"}]
    for idx in picks:
        steps += hover(LIST[idx], f"{spec}_tip_{idx}")
    for j, idx in enumerate(picks):
        steps += click(LIST[idx]) + click(BAR[j])
    steps += [{"move": [1180, 80]}, {"wait": 0.8}, {"screenshot": f"{spec}_menu_equipped"}]
    steps += hover(BAR[0], f"{spec}_bar1_tip")
    steps += [{"key": "Escape"}, {"wait": 1}, {"key": "1"}, {"wait": 0.6}, {"key": "f"}, {"wait": 1.5},
              {"screenshot": f"{spec}_stance_hud"}, {"key": "F5"}, {"wait": 0.8}]
    for key, label, dist, aim, waits in casts:
        # gaps stay well under stance.auto-exit-seconds (6 s idle leaves the stance)
        steps += [{"server": [stand(dist, aim), "rpgclass cooldowns {player}", "rpgcombat heal {player}"]}, {"wait": 0.8},
                  {"key": key}]
        for k, w in enumerate(waits):
            steps += [{"wait": w}, {"screenshot": f"{spec}_cast_{label}_{k}"}]
        steps += [{"wait": 0.6}]
    steps += [{"key": "F5"}, {"key": "F5"}, {"wait": 0.5}, {"screenshot": f"{spec}_after_casts_hud"},
              {"key": "f"}, {"wait": 0.5}]
    # talents and spec screens (out of combat)
    steps += [{"wait": 12}, "clear_chat", {"chat": "/특성"}, {"wait": 2.5}, {"move": [1180, 80]}, {"wait": 0.5},
              {"screenshot": f"{spec}_talents"}, {"key": "Escape"}, {"wait": 1}]
    return steps


def variant_steps():
    """Ultimates with the second weapon family: chain sickle (great_sickle), twin fans (guard_fan on the aimed spot)."""
    return [
        {"server": ["rpgclass setclass {player} lasher", "rpgclass setlevel {player} 90", "rpgclass setspec {player} binder",
                    "clear {player}", "rpgitem give {player} chain_sickle_fields 90", stand(4, "dir"),
                    "rpgcombat heal {player}"]},
        {"wait": 1}, {"key": "1"}, {"wait": 0.4}, {"key": "F5"}, {"wait": 0.6},
        {"server": ["rpgclass castskill {player} first_crack"]},
        {"wait": 0.6}, {"screenshot": "variant_first_crack_sickle_0"}, {"wait": 0.5},
        {"screenshot": "variant_first_crack_sickle_1"}, {"wait": 0.5}, {"screenshot": "variant_first_crack_sickle_2"},
        {"wait": 2.5},
        {"server": ["rpgclass setclass {player} dancer", "rpgclass setlevel {player} 90",
                    "rpgclass setspec {player} rhythmist", "clear {player}", "rpgitem give {player} twin_fans_fields 90",
                    f"execute as {{player}} run tp @s {PX} {PY} {PZ - 2} facing {PX} {PY} {PZ + 6}",
                    "rpgcombat heal {player}"]},
        {"wait": 1}, {"key": "1"}, {"wait": 0.4},
        {"server": ["rpgclass castskill {player} twelve_fans"]},
        {"wait": 0.9}, {"screenshot": "variant_twelve_fans_twin_0"}, {"wait": 0.9},
        {"screenshot": "variant_twelve_fans_twin_1"}, {"wait": 1.4}, {"screenshot": "variant_twelve_fans_twin_2"},
        {"wait": 2}, {"key": "F5"}, {"key": "F5"}, {"wait": 0.5},
    ]


def script(user, specs=None, fx=True, variants=True, tag="g2"):
    steps = [
        {"wait_join": 300}, {"wait": 8}, {"screenshot": "select"},
        {"click": {"button": "left", "x": 533, "y": 227}}, {"wait": 3},
        {"click": {"button": "left", "x": 784, "y": 370}}, {"wait": 3},
        {"click": {"button": "left", "x": 532, "y": 190}}, {"wait": 3},
        {"click": {"button": "left", "x": 641, "y": 371}}, {"wait": 3},
        {"click": {"button": "left", "x": 569, "y": 371}}, {"wait": 6},
        # the first-landing tutorial dialog would hold the screen and freeze movement
        {"server": ["rpgtutorial skip {player}"]}, {"wait": 2}, {"key": "Escape"}, {"wait": 2},
        {"server": ["gamerule spawn_mobs false", "gamerule fall_damage false",
                    "forceload add 5976 5976 6040 6040", "fill 5976 99 5976 6040 99 6040 grass_block",
                    "fill 5976 100 5976 6040 106 6040 air", "fill 5976 107 5976 6040 113 6040 air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}", f"tp {{player}} {PX} {PY} {PZ} 0 10",
                    "gamemode creative {player}", "time set noon", "gamerule advance_time false", "weather clear"]},
        {"wait": 4}, {"wait_world": 150},
    ]
    if fx:
        steps += fx_steps()
        steps += glyph_steps()
    for spec in SPECS:
        if specs and spec not in specs:
            continue
        steps += spec_steps(spec)
    if variants:
        steps += variant_steps()
    steps += [{"server": ["kill @e[tag=adv_qa]", "gamemode creative {player}"] + dummies_clear() + [
        "clear {player}", "fill 5976 99 5976 6040 99 6040 air", "gamerule advance_time true", "gamerule fall_damage true",
        "gamerule spawn_mobs true", "forceload remove 5976 5976 6040 6040"]}]
    return {
        "name": f"followup/advanced/art/{tag}",
        "client": {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 4,
                   "lang": "ko_kr", "username": user},
        "server": {"op": True},
        "steps": steps,
    }


def main(argv=None):
    import argparse
    import random
    ap = argparse.ArgumentParser()
    ap.add_argument("--user", default=f"AdvArt{random.randint(10000, 99999)}")
    ap.add_argument("--specs", nargs="*")
    ap.add_argument("--no-fx", action="store_true")
    ap.add_argument("--no-variants", action="store_true")
    ap.add_argument("--tag", help="run name: screens under followup/advanced/art/<tag>, script adv_art_<tag>.yml")
    a = ap.parse_args(argv)
    tag = a.tag or ("adhoc_g2" if a.specs else "g2")
    name = f"adv_art_{tag}.yml"
    head = ("# GENERATED by tools/client/scripts/gen_adv_art.py - lasher / dancer advanced-kit art in-game QA. "
            "Do not edit by hand.\n")
    body = script(a.user, a.specs, not a.no_fx, not a.no_variants, tag)
    (HERE / name).write_text(head + yaml.safe_dump(body, sort_keys=False, allow_unicode=True, width=200), encoding="utf-8")
    print((HERE / name).relative_to(ROOT))


if __name__ == "__main__":
    main()
