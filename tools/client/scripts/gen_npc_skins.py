#!/usr/bin/env python3
"""Real-client review script for the NPC skins (docs/modules/npc_presentation.md §3, SKINS track).

    python3 tools/client/scripts/gen_npc_skins.py [--run r1]       # -> npc_skins_<run>_g2.yml, npc_skins_<run>_g3.yml
    python3 tools/client/session.py --script tools/client/scripts/npc_skins_r1_g2.yml --deploy-plugin --lock-timeout 6000

Two parts:
1. Line-up: every skin in resourcepack/npc_skins.yml on vanilla mannequins (profile texture resona:entity/npc/<id>,
   the same data the plugin writes), dressed like content/npcs (hats and hand items as paper + item_model, RESONA
   armour as a leather carrier + minecraft:equippable, child scale) in rows of 12 on a grass platform, front and back,
   at 3, 8 and 16 blocks; noon, then midnight lit (light blocks like a town square) and unlit.
2. Plugin path: /rpgnpc tp <npc> for a few placed NPCs (their real spot, nameplate, equipment) at 3, 8, 16 blocks.

GUI 2 runs everything; GUI 3 (1920x1080) runs a short pass with the HUD on. Results:
resourcepack/build/screens/npc/skins/<run>/g<S>/.
"""
from __future__ import annotations

import argparse
import random
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parents[3]
HERE = Path(__file__).resolve().parent
CONTENT = ROOT / "plugin" / "src" / "main" / "resources" / "content"
PX, PY, PZ = 7208, 100, 7208
ROW_Z = PZ + 6.5
SPACING = 1.5
PER_ROW = 12
SIZES = {2: (1280, 720), 3: (1920, 1080)}
CREATE = {2: [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]}
CREATE[3] = [(int(x * 1.5), int(y * 1.5)) for x, y in CREATE[2]]
VANILLA_CARRIER = {"chest": "leather_chestplate", "legs": "leather_leggings", "feet": "leather_boots"}
SLOT_NBT = {"main_hand": "mainhand", "off_hand": "offhand", "head": "head", "chest": "chest", "legs": "legs", "feet": "feet"}
# hub NPCs only: the field NPCs (isu, seel, popo...) have no spot until the field zones are built
PLUGIN_NPCS = ["zaha", "ivan", "mira", "lu", "tobi", "kasim", "garon"]


def load():
    skins = yaml.safe_load((ROOT / "resourcepack" / "npc_skins.yml").read_text(encoding="utf-8"))["skins"]
    npcs = {}
    for p in sorted((CONTENT / "npcs").glob("*.yml")):
        for k, v in (yaml.safe_load(p.read_text(encoding="utf-8")) or {}).items():
            if isinstance(v, dict):
                npcs[k] = v
    assets = {}
    for p in sorted((CONTENT / "items").glob("*.yml")):
        for k, v in (yaml.safe_load(p.read_text(encoding="utf-8")) or {}).items():
            if isinstance(v, dict) and v.get("equipment_asset"):
                assets[k] = v["equipment_asset"]
    return skins, npcs, assets


def item_nbt(slot, eq, assets):
    if "material" in eq:
        return f'{{id:"minecraft:{eq["material"].lower()}",count:1}}'
    if "model" in eq:
        return f'{{id:"minecraft:paper",count:1,components:{{"minecraft:item_model":"resona:{eq["model"]}"}}}}'
    ident = eq["item"]
    if slot in VANILLA_CARRIER and ident in assets:
        return (f'{{id:"minecraft:{VANILLA_CARRIER[slot]}",count:1,components:{{"minecraft:equippable":'
                f'{{slot:"{slot}",asset_id:"resona:{assets[ident]}"}}}}}}')
    kind = "armor" if slot == "head" else "weapon"
    return f'{{id:"minecraft:paper",count:1,components:{{"minecraft:item_model":"resona:{kind}/{ident}"}}}}'


def summon(ident, d, npc, assets, x, yaw):
    eq = []
    for slot, e in ((npc or {}).get("equipment") or {}).items():
        eq.append(f"{SLOT_NBT[slot]}:{item_nbt(slot, e, assets)}")
    eqs = f",equipment:{{{','.join(eq)}}}" if eq else ""
    scale = (npc or {}).get("scale")
    attr = f',attributes:[{{id:"minecraft:scale",base:{scale}}}]' if scale else ""
    return (f'summon mannequin {x:.2f} {PY} {ROW_Z} {{Tags:["skin_qa"],Rotation:[{yaw}f,0f],immovable:1b,'
            f'hide_description:1b,profile:{{texture:"resona:entity/npc/{ident}",model:"{d["model"]}"}}{eqs}{attr}}}')


def row_x(n):
    return [PX + 0.5 + (i - (n - 1) / 2) * SPACING for i in range(n)]


def cam(x, z, yaw, pitch, y=PY):
    return {"server": [f"tp {{player}} {x:.2f} {y} {z:.2f} {yaw} {pitch}"]}


def summon_row(ids, skins, npcs, assets, yaw):
    cmds = ["tp @e[type=mannequin,tag=skin_qa] ~ -200 ~", "kill @e[type=mannequin,tag=skin_qa]"]
    for x, ident in zip(row_x(len(ids)), ids):
        cmds.append(summon(ident, skins[ident], npcs.get(ident), assets, x, yaw))
    return cmds


def lineup_steps(rows, skins, npcs, assets, full=True):
    steps = []
    for r, ids in enumerate(rows):
        xs = row_x(len(ids))
        tag = f"row{r + 1}"
        for yaw, view in ((180, "front"), (0, "back")):
            steps += [{"server": summon_row(ids, skins, npcs, assets, yaw)}, {"wait": 3.5}]
            # 3 blocks: groups of four
            for i in range(0, len(ids), 4):
                grp = xs[i:i + 4]
                cx = sum(grp) / len(grp)
                steps += [cam(cx, ROW_Z - 3, 0, 8), {"wait": 1.5},
                          {"screenshot": f"{tag}_{view}_3m_{'_'.join(ids[i:i + 4])}"}]
                if not full:
                    break
            steps += [cam(PX + 0.5, ROW_Z - 8, 0, 5), {"wait": 1.5}, {"screenshot": f"{tag}_{view}_8m"}]
            if full or view == "front":
                steps += [cam(PX + 0.5, ROW_Z - 16, 0, 3), {"wait": 1.5}, {"screenshot": f"{tag}_{view}_16m"}]
        if full:
            steps += [{"server": summon_row(ids, skins, npcs, assets, 120)}, {"wait": 2},
                      cam(PX + 0.5, ROW_Z - 8, 0, 5), {"wait": 1.5}, {"screenshot": f"{tag}_side_8m"}]
    return steps


def night_steps(rows, skins, npcs, assets):
    lights = [f"setblock {int(x)} {PY + 3} {int(ROW_Z) - 1} light[level=13]" for x in range(PX - 9, PX + 11, 4)]
    unlights = [f"setblock {int(x)} {PY + 3} {int(ROW_Z) - 1} air" for x in range(PX - 9, PX + 11, 4)]
    steps = [{"server": ["time set midnight", "effect clear {player} night_vision"] + lights}, {"wait": 3}]
    for r, ids in enumerate(rows):
        xs = row_x(len(ids))
        steps += [{"server": summon_row(ids, skins, npcs, assets, 180)}, {"wait": 2},
                  cam(sum(xs[:4]) / len(xs[:4]), ROW_Z - 3, 0, 8), {"wait": 3}, {"screenshot": f"night_lit_row{r + 1}_3m"},
                  cam(PX + 0.5, ROW_Z - 8, 0, 5), {"wait": 1.5}, {"screenshot": f"night_lit_row{r + 1}_8m"},
                  cam(PX + 0.5, ROW_Z - 16, 0, 3), {"wait": 1.5}, {"screenshot": f"night_lit_row{r + 1}_16m"}]
    steps += [{"server": unlights}, {"wait": 3},
              {"server": summon_row(rows[0], skins, npcs, assets, 180)}, {"wait": 2},
              cam(PX + 0.5, ROW_Z - 8, 0, 5), {"wait": 1.5}, {"screenshot": "night_dark_row1_8m"}]
    return steps


def plugin_steps(names):
    """The real plugin path: /rpgnpc tp leaves the camera facing the NPC; step back along the view (3 m), then back
    and up over stalls and walls (8 m, 16 m). Spectator so the camera never lands in water or a wall."""
    steps = [{"server": ["time set noon", "gamemode spectator {player}"]}, {"wait": 2}]
    for n in names:
        steps += [{"chat": f"/rpgnpc tp {n}"}, {"wait": 4}]
        for back, up, pitch, label in ((1, 0, 5, "03"), (6, 2, 14, "08"), (13, 4, 12, "16")):
            steps += [{"chat": f"/rpgnpc tp {n}"}, {"wait": 2},
                      {"server": [f"execute as {{player}} at @s run tp @s ^ ^ ^-{back}",
                                  f"execute as {{player}} at @s run tp @s ~ ~{up} ~ ~ {pitch}"]},
                      {"wait": 3}, "clear_chat", {"wait": 0.5}, {"screenshot": f"plugin_{n}_{label}"}]
    return steps


def script(run, g, rows, skins, npcs, assets, plugin=True):
    W, H = SIZES[g]
    user = f"SkinQA{random.randint(10000, 99999)}"
    steps = [{"wait_join": 300}, {"wait": 8}, {"screenshot": "select"}]
    for x, y in CREATE[g]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait_log": {"source": "server", "pattern": "Character|캐릭터|loaded|selected", "timeout": 20,
                            "required": False}}, {"wait": 4},
              # a fresh character starts the arrival tutorial (dialogue screen); close it, then skip the tutorial
              {"key": "Escape"}, {"wait": 2}, {"server": ["rpgtutorial skip {player}"]}, {"wait": 3},
              {"screenshot": "in_world"}]
    platform = [f"forceload add {PX - 24} {PZ - 24} {PX + 24} {PZ + 24}",
                f"fill {PX - 24} {PY - 1} {PZ - 24} {PX + 24} {PY - 1} {PZ + 24} grass_block",
                f"fill {PX - 24} {PY} {PZ - 24} {PX + 24} {PY + 8} {PZ + 24} air"]
    steps += [{"server": ["gamerule spawn_mobs false", "gamerule advance_time false", "gamemode spectator {player}"]
               + platform + [f"tp {{player}} {PX} {PY} {PZ} 0 5", "time set noon", "weather clear"]},
              {"wait": 3}, {"wait_world": 180}]
    if g == 2:
        steps += [{"key": "F1"}, {"wait": 1}]
        steps += lineup_steps(rows, skins, npcs, assets, full=True)
        steps += night_steps(rows, skins, npcs, assets)
        steps += [{"key": "F1"}, {"wait": 1}, {"server": ["time set noon", "gamemode creative {player}"]}]
        steps += plugin_steps(PLUGIN_NPCS if plugin else [])
    else:
        # HUD on: creative, an empty hotbar slot selected so the held whip does not cover the line-up
        steps += [{"server": ["gamemode creative {player}"]}, {"wait": 1}, {"key": "4"}, {"wait": 0.5}]
        steps += lineup_steps(rows[:1], skins, npcs, assets, full=False)
        steps += plugin_steps(PLUGIN_NPCS[:3] if plugin else [])
    steps += [{"server": ["tp @e[type=mannequin,tag=skin_qa] ~ -200 ~", "kill @e[type=mannequin,tag=skin_qa]",
                          f"fill {PX - 24} {PY - 1} {PZ - 24} {PX + 24} {PY + 8} {PZ + 24} air",
                          f"forceload remove {PX - 24} {PZ - 24} {PX + 24} {PZ + 24}",
                          "gamerule advance_time true", "gamerule spawn_mobs true", "time set noon"]}]
    # command feedback is cleared before every capture (except the first two, which show the join itself)
    out = []
    for st in steps:
        if isinstance(st, dict) and "screenshot" in st and st["screenshot"] not in ("select", "in_world") \
                and (not out or out[-2:-1] != ["clear_chat"]):
            out += ["clear_chat", {"wait": 0.3}]
        out.append(st)
    steps = out
    return {
        "name": f"npc/skins/{run}/g{g}",
        "client": {"size": f"{W}x{H}", "gui_scale": g, "install_pack": "yes", "render_distance": 6, "lang": "ko_kr",
                   "username": user},
        "server": {"op": True},
        "steps": steps,
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--run", default="r1")
    ap.add_argument("--only", nargs="*", help="only these skins in the line-up")
    ap.add_argument("--no-plugin", action="store_true", help="skip the real plugin NPC shots")
    ap.add_argument("--join", help="server address for a private server copy, e.g. localhost:25573")
    ap.add_argument("--game-dir", help="client game dir for a private run")
    args = ap.parse_args()
    skins, npcs, assets = load()
    ids = [i for i in skins if not args.only or i in args.only]
    rows = [ids[i:i + PER_ROW] for i in range(0, len(ids), PER_ROW)]
    for g in (2, 3):
        out = HERE / f"npc_skins_{args.run.replace('/', '_')}_g{g}.yml"
        doc = script(args.run, g, rows, skins, npcs, assets, plugin=not args.no_plugin)
        if args.join:
            doc["client"]["join"] = args.join
        if args.game_dir:
            doc["client"]["game_dir"] = args.game_dir
        out.write_text("# GENERATED by tools/client/scripts/gen_npc_skins.py - SKINS review. Do not edit by hand.\n"
                       + yaml.safe_dump(doc, sort_keys=False, allow_unicode=True, width=200), encoding="utf-8")
        print(out.relative_to(ROOT), len(doc["steps"]), "steps")


if __name__ == "__main__":
    main()
