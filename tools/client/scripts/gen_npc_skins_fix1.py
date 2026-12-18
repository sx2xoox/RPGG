#!/usr/bin/env python3
"""Real-client check of the SKINS fix pass (docs/modules/npc_presentation.md §3, critic1 issues).

    python3 tools/client/scripts/gen_npc_skins_fix1.py            # -> npc_skins_fix1_g2.yml
    python3 tools/client/session.py --script tools/client/scripts/npc_skins_fix1_g2.yml --deploy-plugin --lock-timeout 6000

1. Line-up (vanilla mannequins dressed from content/npcs, as gen_npc_skins.py): every skin front, back and side at
   3/8/16 blocks, face close-ups three at a time, kasim/zaha/lupo/isu/ivan portraits, then midnight lit.
2. Plugin path, after the hub rebuilt (HubManager.VERSION): the stall merchants, the indoor NPCs and the training
   yard from the front, the side and up close, day and night.

Results: resourcepack/build/screens/npc/skins/fix1/g2/.
"""
from __future__ import annotations

import argparse
import random
from pathlib import Path

import yaml

import gen_npc_skins as base

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
PX, PY, PZ, ROW_Z = base.PX, base.PY, base.PZ, base.ROW_Z
PER_ROW = 13
PLUGIN_DAY = ["garon", "emi", "pio", "ben", "rahim", "masa", "cecil", "orban", "felix", "nuri", "ivan", "zaha",
              "mira", "kasim", "lu", "tobi"]
PLUGIN_NIGHT = ["garon", "pio", "zaha", "kasim", "ivan", "mira"]
PORTRAITS = ["kasim", "zaha", "lupo", "isu", "ivan", "pippin", "tobi", "ibra", "selma"]


def npcsel(n):
    return f'@e[type=minecraft:mannequin,limit=1,nbt={{BukkitValues:{{"resona:npc_id":"{n}"}}}}]'


def kill():
    return ["tp @e[type=mannequin,tag=skin_qa] ~ -200 ~", "kill @e[type=mannequin,tag=skin_qa]"]


def summon_at(ids, skins, npcs, assets, xs, yaw):
    return kill() + [base.summon(i, skins[i], npcs.get(i), assets, x, yaw) for i, x in zip(ids, xs)]


def row_x(n, spacing=base.SPACING):
    return [PX + 0.5 + (i - (n - 1) / 2) * spacing for i in range(n)]


def lineup(rows, skins, npcs, assets):
    steps = []
    for r, ids in enumerate(rows):
        xs = row_x(len(ids))
        tag = f"row{r + 1}"
        for yaw, view in ((180, "front"), (0, "back")):
            steps += [{"server": summon_at(ids, skins, npcs, assets, xs, yaw)}, {"wait": 3.5}]
            for i in range(0, len(ids), 4):
                grp = xs[i:i + 4]
                steps += [base.cam(sum(grp) / len(grp), ROW_Z - 3, 0, 8), {"wait": 1.5},
                          {"screenshot": f"{tag}_{view}_3m_{'_'.join(ids[i:i + 4])}"}]
            steps += [base.cam(PX + 0.5, ROW_Z - 8, 0, 5), {"wait": 1.5}, {"screenshot": f"{tag}_{view}_8m"}]
            if view == "front":
                steps += [base.cam(PX + 0.5, ROW_Z - 16, 0, 3), {"wait": 1.5}, {"screenshot": f"{tag}_{view}_16m"}]
        steps += [{"server": summon_at(ids, skins, npcs, assets, xs, 120)}, {"wait": 2},
                  base.cam(PX + 0.5, ROW_Z - 8, 0, 5), {"wait": 1.5}, {"screenshot": f"{tag}_side_8m"}]
    return steps


def faces(ids, skins, npcs, assets, prefix="face", per=3, dist=1.7):
    """Three skins 1.1 blocks apart, camera at eye height in front (faces fill the frame)."""
    steps = []
    for i in range(0, len(ids), per):
        grp = ids[i:i + per]
        xs = row_x(len(grp), 1.1)
        steps += [{"server": summon_at(grp, skins, npcs, assets, xs, 180)}, {"wait": 2.5},
                  base.cam(PX + 0.5, ROW_Z - dist, 0, 4), {"wait": 1.5}, {"screenshot": f"{prefix}_{'_'.join(grp)}"}]
    return steps


def portraits(ids, skins, npcs, assets, prefix):
    """One skin alone: face at 1.2 blocks, then the whole figure at 3 blocks, front and three-quarter."""
    steps = []
    for n in ids:
        steps += [{"server": summon_at([n], skins, npcs, assets, [PX + 0.5], 180)}, {"wait": 2.5},
                  base.cam(PX + 0.5, ROW_Z - 1.2, 0, 2), {"wait": 1.5}, {"screenshot": f"{prefix}_{n}_face"},
                  base.cam(PX + 0.5, ROW_Z - 3, 0, 14), {"wait": 1.2}, {"screenshot": f"{prefix}_{n}_3m"},
                  {"server": summon_at([n], skins, npcs, assets, [PX + 0.5], 140)}, {"wait": 1.5},
                  {"screenshot": f"{prefix}_{n}_3m_quarter"}]
    return steps


def lift():
    return ["execute as {player} at @s run execute if block ~ ~1.6 ~ minecraft:water run tp @s ~ ~1 ~"] * 3


def world(n, tag, angles):
    """Camera placed around the real NPC (spectator: walls and stalls do not block it), facing its eyes."""
    s = [{"chat": f"/rpgnpc tp {n}"}, {"wait": 4}]
    for yaw, dist, h in angles:
        place = (f"execute as {{player}} at {npcsel(n)} rotated ~{yaw} 0 positioned ^ ^ ^{dist} "
                 f"run tp @s ~ ~{h} ~ facing entity {npcsel(n)} eyes")
        s += [{"server": [place, *lift()]}, {"wait": 3}, "clear_chat", {"wait": 0.3},
              {"screenshot": f"{tag}_{n}_y{yaw}_{dist:02d}"}]
    return s


def script(run, rows, ids, skins, npcs, assets):
    W, H = base.SIZES[2]
    user = f"SkinFix{random.randint(10000, 99999)}"
    steps = [{"wait_join": 300}, {"wait": 8}, {"screenshot": "select"}]
    for x, y in base.CREATE[2]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait": 6}, {"key": "Escape"}, {"wait": 2}, {"server": ["rpgtutorial skip {player}"]}, {"wait": 3},
              {"key": {"key": "shift", "hold": 0.6}}, {"wait": 2}, {"screenshot": "in_world"}]
    platform = [f"forceload add {PX - 24} {PZ - 24} {PX + 24} {PZ + 24}",
                f"fill {PX - 24} {PY - 1} {PZ - 24} {PX + 24} {PY - 1} {PZ + 24} grass_block",
                f"fill {PX - 24} {PY} {PZ - 24} {PX + 24} {PY + 8} {PZ + 24} air"]
    steps += [{"server": ["gamerule spawn_mobs false", "gamerule advance_time false", "gamemode spectator {player}"]
               + platform + [f"tp {{player}} {PX} {PY} {PZ} 0 5", "time set noon", "weather clear",
                             "effect clear {player} night_vision"]},
              {"wait": 3}, {"wait_world": 180}, {"key": "F1"}, {"wait": 1}]
    steps += lineup(rows, skins, npcs, assets)
    steps += faces(ids, skins, npcs, assets)
    steps += portraits(PORTRAITS, skins, npcs, assets, "day")
    lights = [f"setblock {x} {PY + 3} {int(ROW_Z) - 1} light[level=13]" for x in range(PX - 9, PX + 11, 4)]
    steps += [{"server": ["time set midnight"] + lights}, {"wait": 3}]
    steps += portraits(["kasim", "zaha", "lupo", "isu"], skins, npcs, assets, "night")
    for r, row in enumerate(rows):
        xs = row_x(len(row))
        steps += [{"server": summon_at(row, skins, npcs, assets, xs, 180)}, {"wait": 2.5},
                  base.cam(PX + 0.5, ROW_Z - 8, 0, 5), {"wait": 1.5}, {"screenshot": f"night_row{r + 1}_8m"}]
    steps += [{"server": kill() + [f"fill {PX - 24} {PY - 1} {PZ - 24} {PX + 24} {PY + 8} {PZ + 24} air",
                                   f"forceload remove {PX - 24} {PZ - 24} {PX + 24} {PZ + 24}", "time set noon"]},
              {"wait": 2}]
    # the plugin NPCs stand where the hub put them; the hub rebuild (HubManager.VERSION) runs at boot and is long done
    # by now (the line-up takes over ten minutes); server.log has "Build 'hub' done" to confirm
    steps += [{"server": ["gamemode spectator {player}"]}, {"wait": 2}]
    full = [(0, 3, 0.0), (0, 8, 0.6), (0, 16, 2.0), (55, 5, 0.3), (180, 3, 0.0)]
    for n in PLUGIN_DAY:
        steps += world(n, "day", full)
    steps += [{"server": ["time set midnight"]}, {"wait": 3}]
    for n in PLUGIN_NIGHT:
        steps += world(n, "night", [(0, 3, 0.0), (0, 8, 0.6)])
    steps += [{"key": "F1"}, {"wait": 1}, {"server": ["gamemode creative {player}", "time set noon"]}, {"wait": 2}]
    # HUD on: the dummy plates and ivan's plate in the yard
    steps += world("ivan", "hud", [(0, 8, 0.6), (0, 4, 0.3), (25, 6, 0.4)])
    steps += [{"server": ["gamerule advance_time true", "gamerule spawn_mobs true", "time set noon"]}]
    out = []
    for st in steps:
        if isinstance(st, dict) and "screenshot" in st and st["screenshot"] not in ("select", "in_world") \
                and (not out or out[-2:-1] != ["clear_chat"]) and out[-1:] != [{"wait": 0.3}]:
            out += ["clear_chat", {"wait": 0.3}]
        out.append(st)
    return {
        "name": f"npc/skins/{run}/g2",
        "client": {"size": f"{W}x{H}", "gui_scale": 2, "install_pack": "yes", "render_distance": 6, "lang": "ko_kr",
                   "username": user},
        "server": {"op": True},
        "steps": out,
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--run", default="fix1")
    ap.add_argument("--only", nargs="*", help="only these skins in the line-up")
    args = ap.parse_args()
    skins, npcs, assets = base.load()
    ids = [i for i in skins if not args.only or i in args.only]
    rows = [ids[i:i + PER_ROW] for i in range(0, len(ids), PER_ROW)]
    doc = script(args.run, rows, ids, skins, npcs, assets)
    out = HERE / f"npc_skins_{args.run}_g2.yml"
    out.write_text("# GENERATED by tools/client/scripts/gen_npc_skins_fix1.py - SKINS fix review. Do not edit by hand.\n"
                   + yaml.safe_dump(doc, sort_keys=False, allow_unicode=True, width=200), encoding="utf-8")
    print(out.relative_to(ROOT), len(doc["steps"]), "steps")


if __name__ == "__main__":
    main()
