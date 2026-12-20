#!/usr/bin/env python3
"""Generates the basic-attack / skill-effects QA script (before/after comparison).

    python3 tools/client/scripts/gen_effects_qa.py before
    python3 tools/client/session.py --script tools/client/scripts/effects_qa_before.yml --deploy-plugin

Per class: setclass + weapon, third-person camera facing three training dummies,
basic attack (left click; bow = draw and release), then two representative skills
via /rpgclass castskill. Day pass for everything, night pass for basic + one skill.
Captures: resourcepack/build/screens/effects_qa/<before|after>/.
"""
from __future__ import annotations

import sys
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
PX, PY, PZ = 6008, 100, 6004

# class: (weapon item, [day skills], night skill, basic kind)
CLASSES = {
    "vanguard": ("greatsword_fields", ["earth_cleave", "whirlwind"], "earth_cleave", "click"),
    "seeker": ("bow_fields", ["piercing_shot", "arrow_rain"], "piercing_shot", "bow"),
    "arcanist": ("staff_fields", ["fireball", "frost_lance"], "fireball", "click"),
    "cantor": ("bellhammer_fields", ["holy_smite", "echo_wave"], "echo_wave", "click"),
    "lasher": ("whip_fields", ["air_crack", "thunderclap"], "air_crack", "click"),
    "dancer": ("war_fan_fields", ["wind_blade", "whirling_petals"], "wind_blade", "click"),
}
# extra basic-attack families worth one frame each (day only): class, weapon, label
EXTRA_BASICS = [
    ("vanguard", "sword_shield_fields", "sword_shield"),
    ("seeker", "daggers_fields", "daggers"),
    ("arcanist", "tome_fields", "tome"),
    ("cantor", "bellstaff_fields", "bellstaff"),
    ("lasher", "chain_sickle_fields", "chain_sickle"),
    ("dancer", "twin_fans_fields", "twin_fans"),
]

DUMMY_CLEANUP = ([f"tp {{player}} {PX} {PY} {PZ + 8} 180 0"]
                 + ["execute as {player} run rpgcombat dummy remove"] * 8)


def dummy_steps():
    steps = [{"server": DUMMY_CLEANUP}, {"wait": 1}]
    cmds = []
    for dx, dz in ((-2, 4), (0, 5), (2, 4)):
        cmds += [f"tp {{player}} {PX + dx} {PY} {PZ + dz} 0 0",
                 "execute as {player} run rpgcombat dummy spawn 90"]
    cmds.append(f"tp {{player}} {PX} {PY} {PZ} 0 16")
    steps += [{"server": cmds}, {"wait": 1.5}]
    return steps


def basic_steps(cls, kind, label):
    if kind == "bow":
        return [{"mouse": {"button": "right", "state": "down"}}, {"wait": 1.3},
                {"mouse": {"button": "right", "state": "up"}}, {"wait": 0.35},
                {"screenshot": label}, {"wait": 1.6}]
    # harness input latency is ~0.3 s: at 0.22 the swing has not landed yet
    return [{"click": "left"}, {"wait": 0.45}, {"screenshot": label}, {"wait": 1.4}]


def cast_steps(skill, label, wait=0.28):
    return [{"server": [f"rpgclass castskill {{player}} {skill}"]}, {"wait": wait},
            {"screenshot": label}, {"wait": 2.0}]


def class_setup(cls, weapon):
    return [{"server": [f"rpgclass setclass {{player}} {cls}", f"rpgclass setlevel {{player}} 90",
                        "clear {player}", f"rpgitem give {{player}} {weapon} 90",
                        f"tp {{player}} {PX} {PY} {PZ} 0 16",
                        "effect give {player} resistance 9999 4 true",
                        "effect give {player} saturation 9999 1 true"]},
            {"wait": 1.2}, {"key": "1"}, {"wait": 0.6}, {"key": "f"}, {"wait": 0.8}]  # enter resonance stance: basics need it


def script(tag):
    steps = [
        {"wait_join": 300},
        {"wait": 8},
        {"screenshot": "select"},
        {"click": {"button": "left", "x": 533, "y": 227}}, {"wait": 3},
        {"click": {"button": "left", "x": 784, "y": 370}}, {"wait": 3},
        {"click": {"button": "left", "x": 532, "y": 190}}, {"wait": 3},
        {"click": {"button": "left", "x": 641, "y": 371}}, {"wait": 3},
        {"click": {"button": "left", "x": 569, "y": 371}}, {"wait": 6},
        {"server": ["fill -4 -63 -4 4 -63 4 grass_block keep", "gamerule spawn_mobs false",
                    "gamerule fall_damage false", "forceload add 5976 5976 6040 6040",
                    "fill 5976 99 5976 6040 99 6040 grass_block",
                    "fill 5976 100 5976 6040 106 6040 air",
                    "fill 5976 107 5976 6040 113 6040 air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}",
                    f"tp {{player}} {PX} {PY} {PZ} 0 16", "gamemode creative {player}",
                    "time set noon", "gamerule advance_time false", "weather clear",
                    "effect give {player} resistance 9999 4 true"]},
        {"wait": 4},
        {"wait_world": 150},
    ]
    steps += dummy_steps()
    steps += [{"server": ["gamemode survival {player}"]}, {"wait": 1},
              {"key": "F5"}, {"wait": 1}]  # rear third person for every frame
    # day pass
    for cls, (weapon, skills, _night, kind) in CLASSES.items():
        steps += class_setup(cls, weapon)
        steps += basic_steps(cls, kind, f"day_{cls}_basic")
        for sk in skills:
            steps += cast_steps(sk, f"day_{cls}_{sk}")
    for cls, weapon, label in EXTRA_BASICS:
        steps += class_setup(cls, weapon)
        steps += basic_steps(cls, "click", f"day_basic_{label}")
    # night pass
    steps += [{"server": ["time set midnight"]}, {"wait": 1.5}]
    for cls, (weapon, _skills, night, kind) in CLASSES.items():
        steps += class_setup(cls, weapon)
        steps += basic_steps(cls, kind, f"night_{cls}_basic")
        steps += cast_steps(night, f"night_{cls}_{night}")
    steps += [{"key": "F5"}, {"key": "F5"},
              {"server": DUMMY_CLEANUP + ["gamemode creative {player}", "clear {player}",
                                          "time set noon", "gamerule advance_time true",
                                          "gamerule fall_damage true"]},
              {"wait": 1}]
    return {
        "name": f"effects_qa/{tag}",
        "client": {"size": "1280x720", "gui_scale": 2, "install_pack": "yes",
                   "render_distance": 4, "lang": "ko_kr",
                   "username": "EffectsQa" + tag.capitalize()[:6],
                   "join": "[::1]:25599"},
        "server": {"op": True},
        "steps": steps,
    }


if __name__ == "__main__":
    tag = sys.argv[1] if len(sys.argv) > 1 else "before"
    out = HERE / f"effects_qa_{tag}.yml"
    out.write_text("# GENERATED by tools/client/scripts/gen_effects_qa.py - basic/skill effects QA.\n"
                   + yaml.safe_dump(script(tag), allow_unicode=True, sort_keys=False), encoding="utf-8")
    print(out)
