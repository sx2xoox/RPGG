#!/usr/bin/env python3
"""Generates the in-game QA scripts for the hero armor sets (docs/ART.md "방어구 디자인 언어"):
tools/client/scripts/armor_hero_g<2|3>.yml.

    python3 tools/client/scripts/gen_armor_hero.py
    sed "s/ResonaAHQA/ResonaAH$RANDOM/" tools/client/scripts/armor_hero_g2.yml > /tmp/a.yml
    python3 tools/client/session.py --script /tmp/a.yml --lock-timeout 6000

Pieces are made with vanilla commands and the same components the plugin writes (ItemStacks): chest / legs /
boots carry ``equippable{asset_id: resona:<asset>}``, the hero helmets carry ``equippable{slot: head}`` with no
asset id plus ``item_model`` (the 3D head item), and the cantor wearer gets the ``__cantor`` asset / model.
So the check needs only the built pack. Stages:
1. QA player wears each set: third person back (F5) and front (F5 again), HUD hidden;
2. survival inventory with the set worn and all 16 pieces in the inventory (icons at this GUI scale, paper doll),
   a tooltip-free capture and one per hotbar piece held in first person;
3. a row of Mannequins (vanguard, cantor, light, robe) turned front / 3-4 front / side / back / 3-4 back, seen
   from 3, 10 and 25 blocks, plus a crouching cantor (cloak) and the pieces lying on the ground;
4. the plugin path: /rpgitem give pieces worn by a cantor, then by a vanguard after a class change.
Captures: resourcepack/build/screens/armor_hero/g<scale>/. Platform x/z 6100..6140, y 99, removed at the end.
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
PX, PY, PZ = 6108, 100, 6108
SIZES = {2: (1280, 720), 3: (1920, 1080)}
CREATE = {2: [(533, 227), (533, 191), (641, 371), (569, 371)], 3: [(800, 341), (800, 287), (962, 557), (854, 557)]}
CARRIER = {"head": "leather_helmet", "chest": "leather_chestplate", "legs": "leather_leggings",
           "feet": "leather_boots"}
SLOTNAME = {"head": "helmet", "chest": "chest", "legs": "legs", "feet": "boots"}
# set label -> (weight, equipment asset, model suffix)
SETS = [("vanguard", "heavy", "tundra_heavy", ""), ("cantor", "heavy", "tundra_heavy__cantor", "__cantor"),
        ("light", "light", "tundra_light", ""), ("robe", "robe", "tundra_robe", "")]
HEAD_3D = {"heavy", "heavy__cantor", "light", "robe"}


def model(weight, slot, suffix):
    base = f"armor/{weight}_{SLOTNAME[slot]}_tundra"
    # only the helmet and the chest have a cantor icon / model; legs and boots keep the base icon
    return base + (suffix if suffix and slot in ("head", "chest") else "")


def components(weight, asset, suffix, slot):
    comp = {"minecraft:item_model": f"resona:{model(weight, slot, suffix)}"}
    if slot == "head":
        comp["minecraft:equippable"] = {"slot": "head"}
    else:
        comp["minecraft:equippable"] = {"slot": slot, "asset_id": f"resona:{asset}"}
    return comp


def snbt(v):
    if isinstance(v, dict):
        return "{" + ",".join(f'{k if k.isidentifier() else chr(34) + k + chr(34)}:{snbt(x)}' for k, x in v.items()) + "}"
    if isinstance(v, str):
        return '"' + v + '"'
    return str(v)


def item_arg(weight, asset, suffix, slot):
    comp = components(weight, asset, suffix, slot)
    inner = ",".join(f"{k}={snbt(v)}" for k, v in comp.items())
    return f"minecraft:{CARRIER[slot]}[{inner}]"


def item_nbt(weight, asset, suffix, slot):
    return (f'{{id:"minecraft:{CARRIER[slot]}",count:1,components:'
            f'{snbt(components(weight, asset, suffix, slot))}}}')


def wear(s):
    _, weight, asset, suffix = s
    dest = {"head": "armor.head", "chest": "armor.chest", "legs": "armor.legs", "feet": "armor.feet"}
    return [f"item replace entity {{player}} {dest[sl]} with {item_arg(weight, asset, suffix, sl)}" for sl in CARRIER]


def summon_row(yaw, z, spacing=1.6, crouch_cantor=False, tag="ah_qa"):
    cmds = [f"tp @e[type=mannequin,tag={tag}] ~ -200 ~", f"kill @e[type=mannequin,tag={tag}]"]
    n = len(SETS)
    for i, (label, weight, asset, suffix) in enumerate(SETS):
        x = PX + 0.5 + (i - (n - 1) / 2) * spacing
        eq = ",".join(f"{sl}:{item_nbt(weight, asset, suffix, sl)}" for sl in CARRIER)
        pose = ',pose:"crouching"' if crouch_cantor and label == "cantor" else ""
        cmds.append(f'summon mannequin {x:.2f} {PY} {z:.2f} {{Tags:["{tag}"],Rotation:[{yaw}f,0f],immovable:1b,'
                    f'hide_description:1b{pose},equipment:{{{eq}}}}}')
    return cmds


def cam(x, y, z, yaw, pitch):
    return {"server": [f"tp {{player}} {x:.2f} {y:.2f} {z:.2f} {yaw} {pitch}"]}


def script(g):
    W, H = SIZES[g]
    steps = [{"wait_join": 300}, {"wait": 8}]
    for x, y in CREATE[g]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait_log": {"source": "server", "pattern": "Character|캐릭터|loaded|selected", "timeout": 20,
                            "required": False}}, {"wait": 4}]
    steps += [
        {"server": ["gamemode spectator {player}", "gamerule spawn_mobs false",
                    f"forceload add {PX - 8} {PZ - 8} {PX + 8} {PZ + 40}",
                    f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 40} grass_block",
                    f"fill {PX - 8} {PY} {PZ - 8} {PX + 8} {PY + 6} {PZ + 40} air",
                    f"tp {{player}} {PX} {PY} {PZ} 0 10", "time set noon", "weather clear",
                    "effect give {player} night_vision 9999 0 true"]},
        {"wait_world": 180},
        {"server": ["gamemode creative {player}", "clear {player}", f"tp {{player}} {PX + 0.5} {PY} {PZ + 0.5} 200 12"]},
        {"wait": 3}, {"key": "F1"}, {"key": "F5"}, {"wait": 1.5},
    ]
    # 1) third person back, then front
    for view in ("back", "front"):
        for s in SETS:
            steps += [{"server": wear(s)}, {"wait": 1.5}, {"screenshot": f"player_{view}_{s[0]}"}]
        steps += [{"key": "F5"}, {"wait": 1.5}]
    steps += [{"key": "F1"}, {"wait": 1}]
    # 2) survival inventory: every piece in the inventory, one set worn
    give = []
    slot = 9
    for label, weight, asset, suffix in SETS:
        for sl in CARRIER:
            give.append(f"item replace entity {{player}} inventory.{slot - 9} with {item_arg(weight, asset, suffix, sl)}")
            slot += 1
    hot = [f"item replace entity {{player}} hotbar.{i} with {item_arg(w, a, sfx, 'head')}"
           for i, (_, w, a, sfx) in enumerate(SETS)]
    hot += [f"item replace entity {{player}} hotbar.{4 + i} with {item_arg(w, a, sfx, 'chest')}"
            for i, (_, w, a, sfx) in enumerate(SETS)]
    left, top = (W / g - 176) / 2, (H / g - 166) / 2
    survival = ["gamemode survival {player}", "effect give {player} resistance 9999 4 true"]
    for s in (SETS[0], SETS[1]):
        steps += [{"server": ["clear {player}"] + wear(s) + give + hot + survival}, {"wait": 1}, "clear_chat",
                  {"key": "e"}, {"wait": 2}]
        steps += [{"move": [int((left - 60) * g), int((top + 30) * g)]}, {"wait": 1},
                  {"screenshot": f"inventory_{s[0]}"}]
        # tooltip-free close-up crops are taken from the same capture; also hover the worn helmet slot
        steps += [{"move": [int((left + 8 + 8) * g), int((top + 8 + 8) * g)]}, {"wait": 1},
                  {"screenshot": f"inventory_{s[0]}_hover_helmet"}]
        steps += [{"key": "Escape"}, {"wait": 1}]
    # first person: hold each hotbar piece (icon in hand)
    steps += [cam(PX + 0.5, PY, PZ + 0.5, 0, 20), {"wait": 1}]
    for i in range(8):
        steps += [{"key": str(i + 1)}, {"wait": 1.2}, {"screenshot": f"first_person_hotbar{i + 1}"}]
    steps += [{"server": ["clear {player}", "gamemode spectator {player}"]}, {"key": "F1"}, {"wait": 1}]
    # 3) mannequin rows at three distances
    z = PZ + 5.5
    for yaw, label in ((180, "front"), (145, "q_front"), (90, "side"), (0, "back"), (35, "q_back")):
        steps += [{"server": summon_row(yaw, z)}, {"wait": 1.5}]
        for dist in (3, 10, 25):
            steps += [cam(PX + 0.5, PY + (0.2 if dist == 3 else 1.0), z - dist, 0, 8 if dist == 3 else 4),
                      {"wait": 2.2}, {"screenshot": f"row_{label}_{dist}m"}]
        if label in ("front", "back", "side"):
            for i in range(len(SETS)):
                x = PX + 0.5 + (i - (len(SETS) - 1) / 2) * 1.6
                steps += [cam(x, PY + 0.3, z - 2.1, 0, 10), {"wait": 1.5},
                          {"screenshot": f"close_{label}_{SETS[i][0]}"}]
    # crouching cantor (cloak flare) from behind and from the side
    for yaw, label in ((0, "back"), (90, "side")):
        steps += [{"server": summon_row(yaw, z, crouch_cantor=True)}, {"wait": 1.5},
                  cam(PX + 0.5 - 0.8, PY + 0.3, z - 2.6, 0, 12), {"wait": 2}, {"screenshot": f"crouch_cantor_{label}"}]
    # pieces on the ground
    ground = [f"tp @e[type=mannequin,tag=ah_qa] ~ -200 ~", "kill @e[type=mannequin,tag=ah_qa]"]
    for i, (label, weight, asset, suffix) in enumerate(SETS):
        for j, sl in enumerate(CARRIER):
            ground.append(f"summon item {PX - 1.2 + j * 0.8:.2f} {PY} {z - 1.0 + i * 0.8:.2f} "
                          f"{{Item:{item_nbt(weight, asset, suffix, sl)},PickupDelay:32767,Age:-32768,NoGravity:1b,"
                          f"Motion:[0d,0d,0d],Tags:[\"ah_qa\"]}}")
    steps += [{"server": ground}, cam(PX + 0.5, PY + 1.6, z - 3.4, 0, 38), {"wait": 2.5},
              {"screenshot": "ground_items"}]
    # 4) the plugin path: real items from /rpgitem give, worn by a cantor, then the same pieces after a class
    #    change (ItemStacks picks the __cantor model / asset and leaves the 3D helmets without an asset id)
    pieces = ["heavy_helmet_tundra", "heavy_chest_tundra", "heavy_legs_tundra", "heavy_boots_tundra"]
    dest = ["armor.head", "armor.chest", "armor.legs", "armor.feet"]
    steps += [{"server": ["kill @e[type=item,tag=ah_qa]", "kill @e[type=mannequin,tag=ah_qa]", "clear {player}",
                          "gamemode creative {player}", "rpgclass setclass {player} cantor",
                          "rpgclass setlevel {player} 50"] + [f"rpgitem give {{player}} {it}" for it in pieces]},
              {"wait": 3},
              {"server": [f"item replace entity {{player}} {d} from entity {{player}} hotbar.{i}"
                          for i, d in enumerate(dest)] + [f"item replace entity {{player}} hotbar.{i} with air"
                                                          for i in range(4)]
                         + [f"tp {{player}} {PX + 0.5} {PY} {PZ + 0.5} 200 12"]},
              {"wait": 3}, "clear_chat", {"key": "F5"}, {"wait": 2}, {"screenshot": "plugin_cantor_back"},
              {"key": "F5"}, {"wait": 2}, {"screenshot": "plugin_cantor_front"},
              {"server": ["rpgclass setclass {player} vanguard", "rpgclass setlevel {player} 49",
                          "rpgclass setlevel {player} 50"]},
              {"wait": 3}, "clear_chat", {"screenshot": "plugin_vanguard_front"}, {"key": "F5"}, {"wait": 1}]
    steps += [{"key": "F1"},
              {"server": ["kill @e[type=item,tag=ah_qa]", "kill @e[type=mannequin,tag=ah_qa]", "clear {player}",
                          f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 40} air",
                          f"forceload remove {PX - 8} {PZ - 8} {PX + 8} {PZ + 40}"]}]
    return {
        "name": f"armor_hero/g{g}",
        "client": {"size": f"{W}x{H}", "gui_scale": g, "install_pack": "yes", "render_distance": 4,
                   "lang": "ko_kr", "username": "ResonaAHQA"},
        "server": {"op": True},
        "steps": steps,
    }


def main():
    for g in (2, 3):
        path = HERE / f"armor_hero_g{g}.yml"
        head = ("# GENERATED by tools/client/scripts/gen_armor_hero.py - hero armor in-game QA (third person, inventory,\n"
                "# first person, Mannequin rows at 3/10/25 blocks, crouching cloak, ground). Run with a fresh account.\n")
        path.write_text(head + yaml.safe_dump(script(g), sort_keys=False, allow_unicode=True, width=600),
                        encoding="utf-8")
        print(path)


if __name__ == "__main__":
    main()
