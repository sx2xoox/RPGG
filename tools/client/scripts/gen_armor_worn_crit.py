#!/usr/bin/env python3
"""Art-director QA for the worn armor (docs/ART.md "방어구 착용 텍스처 배치" critique): every equipment asset of
docs/modules/item.md §8.4 (8 bands x vanguard / cantor / light / robe + the 4 item sets = 36 wearers), worn by the
QA player and by Mannequins, with the 3D helmets the plugin gives (head items without asset_id).

    python3 tools/client/scripts/gen_armor_worn_crit.py
    sed "s/ResonaAWCQA/ResonaAWC$RANDOM/" tools/client/scripts/armor_worn_crit_g2.yml > /tmp/a.yml
    python3 tools/client/session.py --script /tmp/a.yml --install-pack yes --lock-timeout 6000

g2 (1280x720): per band group of four, Mannequins from 3 blocks in six directions (front, 3/4 front, right, back,
3/4 back, left) + the QA player wearing each set in third person back / front (F5), turned with tp yaw.
g3 (1920x1080): the survival inventory paper doll for every wearer (cursor left / right of the doll rotates it),
third person back / front for one wearer per group, Mannequin groups front / back from 2.5 blocks.
Captures: resourcepack/build/screens/armor_worn/crit_g<S>/. Platform x 7160..7240, z 7190..7240, y 99, removed at
the end. Same component recipe as gen_armor_bands.py (the plugin's ItemStacks).
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
PX, PY, PZ = 7200, 100, 7200
SIZES = {2: (1280, 720), 3: (1920, 1080)}
CREATE = {2: [(533, 227), (533, 191), (641, 371), (569, 371)], 3: [(800, 341), (800, 287), (962, 557), (854, 557)]}
CARRIER = {"head": "leather_helmet", "chest": "leather_chestplate", "legs": "leather_leggings",
           "feet": "leather_boots"}
SLOTNAME = {"head": "helmet", "chest": "chest", "legs": "legs", "feet": "boots"}
BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]
ITEM_SETS = ["bellwarden_oath", "windrunner", "prism_sage", "ashen_choir"]
TAG = "awc_qa"


def wearers():
    out = []
    for b in BANDS:
        for label, w, sfx in (("vanguard", "heavy", ""), ("cantor", "heavy", "__cantor"), ("light", "light", ""),
                              ("robe", "robe", "")):
            models = {sl: f"armor/{w}_{SLOTNAME[sl]}_{b}" + (sfx if sl in ("head", "chest") else "") for sl in CARRIER}
            out.append((b, label, models, f"{b}_{w}{sfx}"))
    for s in ITEM_SETS:
        out.append(("sets", s, {sl: f"armor/{s}_{SLOTNAME[sl]}" for sl in CARRIER}, f"set_{s}"))
    return out


W_ALL = wearers()
GROUPS = BANDS + ["sets"]


def components(models, asset, slot):
    comp = {"minecraft:item_model": f"resona:{models[slot]}"}
    comp["minecraft:equippable"] = ({"slot": "head"} if slot == "head"
                                    else {"slot": slot, "asset_id": f"resona:{asset}"})
    return comp


def snbt(v):
    if isinstance(v, dict):
        return "{" + ",".join(f'{k if k.isidentifier() else chr(34) + k + chr(34)}:{snbt(x)}' for k, x in v.items()) + "}"
    if isinstance(v, str):
        return '"' + v + '"'
    return str(v)


def item_arg(models, asset, slot):
    inner = ",".join(f"{k}={snbt(v)}" for k, v in components(models, asset, slot).items())
    return f"minecraft:{CARRIER[slot]}[{inner}]"


def item_nbt(models, asset, slot):
    return f'{{id:"minecraft:{CARRIER[slot]}",count:1,components:{snbt(components(models, asset, slot))}}}'


def wear(w):
    _, _, models, asset = w
    dest = {"head": "armor.head", "chest": "armor.chest", "legs": "armor.legs", "feet": "armor.feet"}
    return [f"item replace entity {{player}} {dest[sl]} with {item_arg(models, asset, sl)}" for sl in CARRIER]


def clear_row():
    return [f"tp @e[type=mannequin,tag={TAG}] ~ -200 ~", f"kill @e[type=mannequin,tag={TAG}]"]


def summon(ws, yaw, z, spacing):
    cmds = clear_row()
    n = len(ws)
    for i, (_, _label, models, asset) in enumerate(ws):
        x = PX + 0.5 + (i - (n - 1) / 2) * spacing
        eq = ",".join(f"{sl}:{item_nbt(models, asset, sl)}" for sl in CARRIER)
        cmds.append(f'summon mannequin {x:.2f} {PY} {z:.2f} {{Tags:["{TAG}"],Rotation:[{yaw}f,0f],immovable:1b,'
                    f'hide_description:1b,equipment:{{{eq}}}}}')
    return cmds


def cam(x, y, z, yaw, pitch):
    return {"server": [f"tp {{player}} {x:.2f} {y:.2f} {z:.2f} {yaw} {pitch}"]}


VIEWS = ((180, "front"), (145, "q_front"), (90, "right"), (0, "back"), (35, "q_back"), (270, "left"))


def script(g):
    W, H = SIZES[g]
    steps = [{"wait_join": 300}, {"wait": 8}]
    for x, y in CREATE[g]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait_log": {"source": "server", "pattern": "Character|캐릭터|loaded|selected", "timeout": 20,
                            "required": False}}, {"wait": 4}]
    x0, x1, z0, z1 = PX - 40, PX + 40, PZ - 10, PZ + 40
    steps += [
        {"server": ["gamemode spectator {player}", "gamerule spawn_mobs false", "gamerule advance_time false",
                    f"forceload add {x0} {z0} {x1} {z1}",
                    f"fill {x0} {PY - 1} {z0} {x1} {PY - 1} {z1} grass_block",
                    f"fill {x0} {PY} {z0} {x1} {PY + 6} {z1} air",
                    f"tp {{player}} {PX} {PY} {PZ} 0 10", "time set noon", "weather clear",
                    "effect give {player} night_vision 9999 0 true"]},
        {"wait_world": 180},
        {"server": ["gamemode creative {player}", "clear {player}"]}, {"wait": 2},
    ]
    z = PZ + 5.5
    if g == 2:
        steps += [{"key": "F1"}, {"wait": 1}, {"server": ["gamemode spectator {player}"]}]
        for grp in GROUPS:
            ws = [w for w in W_ALL if w[0] == grp]
            for yaw, label in VIEWS:
                steps += [{"server": summon(ws, yaw, z, 1.6)}, {"wait": 1.5},
                          cam(PX + 0.5, PY + 0.2, z - 3, 0, 8), {"wait": 2}, {"screenshot": f"{grp}_{label}_3m"}]
        steps += [{"server": clear_row()}]
        # the QA player in each set, third person: back (camera behind), front (F5 twice); player turned with tp yaw
        steps += [{"server": ["gamemode creative {player}"]}, {"wait": 1}]
        for w in W_ALL:
            grp, label = w[0], w[1]
            steps += [{"server": ["clear {player}"] + wear(w) + [f"tp {{player}} {PX + 0.5} {PY} {PZ + 0.5} 200 12"]},
                      {"wait": 1.5}, {"key": "F5"}, {"wait": 1.5}, {"screenshot": f"player_{grp}_{label}_back"},
                      {"key": "F5"}, {"wait": 1.5}, {"screenshot": f"player_{grp}_{label}_front"},
                      {"server": [f"tp {{player}} {PX + 0.5} {PY} {PZ + 0.5} 290 12"]}, {"wait": 1.2},
                      {"screenshot": f"player_{grp}_{label}_front_turned"}, {"key": "F5"}, {"wait": 1}]
        steps += [{"key": "F1"}]
    else:
        # inventory paper doll for every wearer, cursor to the left and right of the doll (it follows the mouse)
        left, top = (W / g - 176) / 2, (H / g - 166) / 2
        doll = (left + 51, top + 40)
        survival = ["gamemode survival {player}", "effect give {player} resistance 9999 4 true"]
        for w in W_ALL:
            grp, label = w[0], w[1]
            steps += [{"server": ["clear {player}"] + wear(w) + survival}, {"wait": 1}, "clear_chat",
                      {"key": "e"}, {"wait": 1.5},
                      {"move": [int((doll[0] - 70) * g), int((doll[1] - 10) * g)]}, {"wait": 0.8},
                      {"screenshot": {"name": f"doll_{grp}_{label}_l",
                                      "crop": [int(left * g), int(top * g), int((left + 176) * g), int((top + 84) * g)]}},
                      {"move": [int((doll[0] + 120) * g), int((doll[1] + 10) * g)]}, {"wait": 0.8},
                      {"screenshot": {"name": f"doll_{grp}_{label}_r",
                                      "crop": [int(left * g), int(top * g), int((left + 176) * g), int((top + 84) * g)]}},
                      {"key": "Escape"}, {"wait": 0.8}]
        steps += [{"server": ["clear {player}", "gamemode creative {player}"]}, {"key": "F1"}, {"wait": 1}]
        for grp in GROUPS:
            w = [x for x in W_ALL if x[0] == grp][0 if grp != "sets" else 0]
            steps += [{"server": ["clear {player}"] + wear(w) + [f"tp {{player}} {PX + 0.5} {PY} {PZ + 0.5} 200 12"]},
                      {"wait": 1.5}, {"key": "F5"}, {"wait": 1.5}, {"screenshot": f"player_{grp}_{w[1]}_back"},
                      {"key": "F5"}, {"wait": 1.5}, {"screenshot": f"player_{grp}_{w[1]}_front"}, {"key": "F5"},
                      {"wait": 1}]
        steps += [{"server": ["clear {player}", "gamemode spectator {player}"]}]
        for grp in GROUPS:
            ws = [w for w in W_ALL if w[0] == grp]
            for yaw, label in ((180, "front"), (0, "back"), (90, "right")):
                steps += [{"server": summon(ws, yaw, z, 1.3)}, {"wait": 1.5},
                          cam(PX + 0.5, PY + 0.3, z - 2.6, 0, 10), {"wait": 2}, {"screenshot": f"{grp}_{label}_2m"}]
        steps += [{"server": clear_row()}, {"key": "F1"}]
    steps += [{"server": clear_row() + ["clear {player}", f"fill {x0} {PY - 1} {z0} {x1} {PY - 1} {z1} air",
                                        f"forceload remove {x0} {z0} {x1} {z1}"]}]
    return {
        "name": f"armor_worn/crit_g{g}",
        "client": {"size": f"{W}x{H}", "gui_scale": g, "install_pack": "yes", "render_distance": 6,
                   "lang": "ko_kr", "username": "ResonaAWCQA"},
        "server": {"op": True},
        "steps": steps,
    }


def main():
    for g in (2, 3):
        path = HERE / f"armor_worn_crit_g{g}.yml"
        head = ("# GENERATED by tools/client/scripts/gen_armor_worn_crit.py - worn armor art-director QA (36 wearers,\n"
                "# Mannequins in six directions, the QA player in third person, inventory paper doll).\n")
        path.write_text(head + yaml.safe_dump(script(g), sort_keys=False, allow_unicode=True, width=600),
                        encoding="utf-8")
        print(path)


if __name__ == "__main__":
    main()
