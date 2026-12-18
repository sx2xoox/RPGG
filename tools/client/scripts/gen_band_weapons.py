#!/usr/bin/env python3
"""In-game review script for the band weapons in 3D (tools/pack/art/band_weapons.py, docs/ART.md "무기 3D 전파").

    python3 tools/client/scripts/gen_band_weapons.py --part a      # 1280x720 GUI 2: every group + bow draws + icons
    python3 tools/client/scripts/gen_band_weapons.py --part g3     # 1920x1080 GUI 3: icons only
    python3 tools/client/session.py --script tools/client/scripts/band_weapons_a.yml --lock-timeout 6000

Reuses the step builders of gen_hero_weapons.py (first person per item, mannequins at 3 / 10 / 25 blocks
front + both sides + back, ground + item frames, survival inventory) on groups of four: three bands of each
family (low / mid / high) plus a legendary or set weapon, then every A/B/C legendary and set weapon.
Each part also shows every weapon icon in the survival inventory (three pages of 36).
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

W = lambda *ids: [f"weapon/{i}" for i in ids]  # noqa: E731
GROUPS = {
    "greatsword": W("greatsword_fields", "greatsword_mire", "greatsword_resonant", "bellwarden_oath_weapon"),
    "sword_shield": W("sword_shield_rustwood", "sword_shield_deep", "sword_shield_belfry", "sword_shield_resonant"),
    "daggers": W("daggers_fields", "daggers_rustwood", "daggers_deep", "daggers_resonant"),
    "bow": W("bow_fields", "bow_tundra", "bow_belfry", "windrunner_weapon"),
    "staff": W("staff_fields", "staff_rustwood", "staff_deep", "staff_belfry"),
    "bellstaff": W("bellstaff_dunes", "bellstaff_tundra", "bellstaff_deep", "bellstaff_resonant"),
    "bellhammer": W("bellhammer_fields", "bellhammer_mire", "bellhammer_belfry", "bellhammer_resonant"),
    "tome": W("tome_fields", "tome_rustwood", "tome_belfry", "tome_resonant"),
    "whip": W("whip_fields", "whip_mire", "whip_resonant", "dune_thunder"),
    "chain_sickle": W("chain_sickle_rustwood", "chain_sickle_tundra", "chain_sickle_resonant", "mire_reaper"),
    "war_fan": W("war_fan_fields", "war_fan_deep", "war_fan_belfry", "last_dance"),
    "twin_fans": W("twin_fans_fields", "twin_fans_tundra", "twin_fans_belfry", "snowfall_duet"),
    "legend_1": W("breaking_note", "pilgrims_breeze", "first_toll", "frozen_vow"),
    "legend_2": W("bellsplitter", "whisper_of_wind", "glass_tear", "silent_volley"),
    "legend_3": W("prism_heart", "ashen_hymn", "eye_of_hollow", "dawn_bell"),
    "legend_4": W("mire_requiem", "last_toll", "prism_sage_weapon", "ashen_choir_weapon"),
    # r2: re-check of the fixes made after the r1 GUI 2 run
    "fix": W("twin_fans_tundra", "snowfall_duet", "bellstaff_tundra", "twin_fans_deep"),
}
PARTS = {
    # one long GUI 2 session (every group + bow draws + icons), then a short GUI 3 session (icons only)
    "a": (list(GROUPS), ["weapon/bow_belfry", "weapon/windrunner_weapon", "weapon/bow_resonant"], "1280x720", 2),
    "g3": (["fix"], ["weapon/windrunner_weapon"], "1920x1080", 3),
}
FAMS = ["greatsword", "sword_shield", "daggers", "bow", "staff", "bellstaff", "bellhammer", "tome", "whip",
        "chain_sickle", "war_fan", "twin_fans"]
BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]
EXTRA = W("bellwarden_oath_weapon", "windrunner_weapon", "first_toll", "frozen_vow", "bellsplitter", "whisper_of_wind",
          "glass_tear", "silent_volley", "prism_heart", "ashen_hymn", "eye_of_hollow", "dawn_bell", "mire_requiem",
          "last_toll", "prism_sage_weapon", "ashen_choir_weapon", "dune_thunder", "breaking_note", "mire_reaper",
          "pilgrims_breeze", "snowfall_duet", "last_dance")


def all_icons():
    return [f"weapon/{f}_{b}" for f in FAMS for b in BANDS] + EXTRA


def inventory_pages(tag):
    items = all_icons()
    steps = []
    for page in range(0, len(items), 36):
        chunk = items[page:page + 36]
        cmds = ["clear {player}", "gamemode survival {player}"]
        for i, it in enumerate(chunk):
            slot = f"hotbar.{i}" if i < 9 else f"inventory.{i - 9}"
            mat = "bow" if "bow_" in it or "windrunner" in it or it in ("weapon/whisper_of_wind", "weapon/glass_tear",
                                                                     "weapon/silent_volley") else "iron_sword"
            cmds.append(f'item replace entity {{player}} {slot} with {mat}[item_model="resona:{it}"]')
        n = page // 36 + 1
        steps += [{"server": cmds}, {"wait": 1.5}, {"key": "1"}, {"wait": 1}, {"key": "e"}, {"wait": 2},
                  {"move": [8, 8]}, {"wait": 0.5}, {"move": [4, 4]}, {"wait": 0.5},
                  {"screenshot": f"icons_{tag}_page{n}"}, {"key": "Escape"}, {"wait": 1}]
    steps += [{"server": ["clear {player}", "gamemode creative {player}"]}]
    return steps


def bow_steps(it):
    lab = it.split("/")[-1]
    steps = [{"server": ["gamemode creative {player}", "clear {player}",
                         f'item replace entity {{player}} hotbar.0 with bow[item_model="resona:{it}"]',
                         "item replace entity {player} inventory.0 with arrow 16",
                         f"tp {{player}} {GH.PX} {GH.PY} {GH.PZ} 0 8"]}, {"key": "1"}, {"wait": 1.5}]
    steps += [{"mouse": {"button": "right", "state": "down"}}, {"wait": 0.35}, {"screenshot": f"{lab}_draw_fp_early"},
              {"wait": 1.4}, {"screenshot": f"{lab}_draw_fp_full"},
              {"key": "F5"}, {"wait": 1.0}, {"screenshot": f"{lab}_draw_tp_back"},
              {"key": "F5"}, {"wait": 1.0}, {"screenshot": f"{lab}_draw_tp_front"},
              {"key": "F5"}, {"mouse": {"button": "right", "state": "up"}}, {"wait": 1.0},
              {"server": ["clear {player}"]}]
    return steps


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--part", choices=sorted(PARTS), required=True)
    ap.add_argument("--user", default=f"BandQA{random.randint(10000, 99999)}")
    a = ap.parse_args(argv)
    groups, bows, size, gui = PARTS[a.part]
    GH.GROUPS.update(GROUPS)
    sc = GH.script(a.user, [], f"weapon3d/{a.part}", size, gui)
    tail = sc["steps"].pop()                       # the clean-up step stays last
    steps = sc["steps"] + inventory_pages(a.part)
    for g in groups:
        steps += GH.group_steps(g, GROUPS[g])
    for b in bows:
        steps += bow_steps(b)
    sc["steps"] = steps + [tail]
    path = HERE / f"band_weapons_{a.part}.yml"
    head = "# GENERATED by tools/client/scripts/gen_band_weapons.py - band weapon 3D in-game review. Do not edit by hand.\n"
    path.write_text(head + yaml.safe_dump(sc, sort_keys=False, allow_unicode=True, width=220), encoding="utf-8")
    print(path.relative_to(HERE.parent.parent.parent))


if __name__ == "__main__":
    main()
