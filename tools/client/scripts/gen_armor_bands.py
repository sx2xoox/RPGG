#!/usr/bin/env python3
"""Generates the in-game QA scripts for the band armor and the item sets (docs/ART.md "밴드 전개"):
tools/client/scripts/armor_bands_g<2|3>.yml.

    python3 tools/client/scripts/gen_armor_bands.py
    sed "s/ResonaABQA/ResonaAB$RANDOM/" tools/client/scripts/armor_bands_g2.yml > /tmp/a.yml
    python3 tools/client/session.py --script /tmp/a.yml --lock-timeout 6000

Same component recipe as gen_armor_hero.py (the plugin's ItemStacks): chest / legs / boots carry
``equippable{asset_id}``, helmets are 3D head items (``equippable{slot: head}`` + ``item_model``), the cantor
wearer gets the ``__cantor`` asset / model. 7 bands x (vanguard, cantor, light, robe) + the 4 item sets = 32
wearers. Stages:
1. inventory pages (every icon at this GUI scale, one wearer on the paper doll), first person holding pieces;
2. g2 only: all 32 Mannequins in one line seen front / side / back from 25 blocks, halves from 10 blocks, and
   each group of four from 3 blocks; a crouching cantor row; pieces lying on the ground;
3. g2 only: plugin path, /rpgitem give rustwood heavy pieces worn by a cantor (generic __cantor pick).
Captures: resourcepack/build/screens/armor_bands/g<scale>/. Platform x 6760..6840, z 6790..6840, y 99, removed at
the end.
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
PX, PY, PZ = 6800, 100, 6800
SIZES = {2: (1280, 720), 3: (1920, 1080)}
CREATE = {2: [(533, 227), (533, 191), (641, 371), (569, 371)], 3: [(800, 341), (800, 287), (962, 557), (854, 557)]}
CARRIER = {"head": "leather_helmet", "chest": "leather_chestplate", "legs": "leather_leggings",
           "feet": "leather_boots"}
SLOTNAME = {"head": "helmet", "chest": "chest", "legs": "legs", "feet": "boots"}
BANDS = ["fields", "rustwood", "dunes", "mire", "deep", "belfry", "resonant"]
ITEM_SETS = ["bellwarden_oath", "windrunner", "prism_sage", "ashen_choir"]
TAG = "ab_qa"


def wearers():
    """(group, label, {slot: item model}, asset) for every wearer, groups of four."""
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


def summon(ws, yaw, z, spacing, crouch=False):
    cmds = clear_row()
    n = len(ws)
    for i, (_, label, models, asset) in enumerate(ws):
        x = PX + 0.5 + (i - (n - 1) / 2) * spacing
        eq = ",".join(f"{sl}:{item_nbt(models, asset, sl)}" for sl in CARRIER)
        pose = ',pose:"crouching"' if crouch and label == "cantor" else ""
        cmds.append(f'summon mannequin {x:.2f} {PY} {z:.2f} {{Tags:["{TAG}"],Rotation:[{yaw}f,0f],immovable:1b,'
                    f'hide_description:1b{pose},equipment:{{{eq}}}}}')
    return cmds


def cam(x, y, z, yaw, pitch):
    return {"server": [f"tp {{player}} {x:.2f} {y:.2f} {z:.2f} {yaw} {pitch}"]}


def pieces():
    """Every distinct icon: (models, asset, slot); cantor legs / boots reuse the vanguard icon."""
    seen, out = set(), []
    for _, _, models, asset in W_ALL:
        for sl in CARRIER:
            if models[sl] not in seen:
                seen.add(models[sl])
                out.append((models, asset, sl))
    return out


def script(g):
    W, H = SIZES[g]
    steps = [{"wait_join": 300}, {"wait": 8}]
    for x, y in CREATE[g]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait_log": {"source": "server", "pattern": "Character|캐릭터|loaded|selected", "timeout": 20,
                            "required": False}}, {"wait": 4}]
    x0, x1, z0, z1 = PX - 40, PX + 40, PZ - 10, PZ + 40
    steps += [
        {"server": ["gamemode spectator {player}", "gamerule spawn_mobs false",
                    f"forceload add {x0} {z0} {x1} {z1}",
                    f"fill {x0} {PY - 1} {z0} {x1} {PY - 1} {z1} grass_block",
                    f"fill {x0} {PY} {z0} {x1} {PY + 6} {z1} air",
                    f"tp {{player}} {PX} {PY} {PZ} 0 10", "time set noon", "weather clear",
                    "effect give {player} night_vision 9999 0 true"]},
        {"wait_world": 180},
        {"server": ["gamemode creative {player}", "clear {player}"]}, {"wait": 2},
    ]
    # 1) inventory pages: 36 icons per page (27 main + 9 hotbar), a wearer of the page on the paper doll
    ps = pieces()
    left, top = (W / g - 176) / 2, (H / g - 166) / 2
    survival = ["gamemode survival {player}", "effect give {player} resistance 9999 4 true"]
    for page in range((len(ps) + 35) // 36):
        chunk = ps[page * 36:(page + 1) * 36]
        give = []
        for i, (models, asset, sl) in enumerate(chunk):
            dest = f"inventory.{i}" if i < 27 else f"hotbar.{i - 27}"
            give.append(f"item replace entity {{player}} {dest} with {item_arg(models, asset, sl)}")
        worn = W_ALL[min(page * 9 + 1, len(W_ALL) - 1)]
        steps += [{"server": ["clear {player}"] + wear(worn) + give + survival}, {"wait": 1}, "clear_chat",
                  {"key": "e"}, {"wait": 2}, {"move": [int((left - 60) * g), int((top + 30) * g)]}, {"wait": 1},
                  {"screenshot": f"inventory_p{page + 1}"}, {"key": "Escape"}, {"wait": 1}]
        if page == 0:
            # first person: a helmet, a cantor chest and a robe piece in hand
            steps += [cam(PX + 0.5, PY, PZ + 0.5, 0, 20), {"wait": 1}]
            for k in (1, 6, 9):
                steps += [{"key": str(k)}, {"wait": 1.2}, {"screenshot": f"first_person_p1_slot{k}"}]
    if g != 2:
        steps += [{"server": ["clear {player}", f"fill {x0} {PY - 1} {z0} {x1} {PY - 1} {z1} air",
                              f"forceload remove {x0} {z0} {x1} {z1}"]}]
        return finish(g, W, H, steps)
    steps += [{"server": ["clear {player}", "gamemode spectator {player}"]}, {"key": "F1"}, {"wait": 1}]
    z = PZ + 5.5
    views = ((180, "front"), (90, "side"), (0, "back"))
    # 2a) all 32 in one line from 25 blocks, halves from 10
    for yaw, label in views:
        steps += [{"server": summon(W_ALL, yaw, z, 1.25)}, {"wait": 2.5},
                  cam(PX + 0.5, PY + 1.6, z - 25, 0, 3), {"wait": 3}, {"screenshot": f"all_{label}_25m"}]
        for h, dx in (("a", -10.0), ("b", 10.0)):
            steps += [cam(PX + 0.5 + dx, PY + 1.0, z - 10, 0, 4), {"wait": 2.5},
                      {"screenshot": f"half{h}_{label}_10m"}]
    # 2b) each group of four from 3 blocks (front / side / back), plus 3/4 front
    for grp in GROUPS:
        ws = [w for w in W_ALL if w[0] == grp]
        for yaw, label in views + ((145, "q_front"),):
            steps += [{"server": summon(ws, yaw, z, 1.6)}, {"wait": 1.5},
                      cam(PX + 0.5, PY + 0.2, z - 3, 0, 8), {"wait": 2}, {"screenshot": f"{grp}_{label}_3m"}]
    # crouching cantors (cloak flare), from behind
    cantors = [w for w in W_ALL if w[1] == "cantor"]
    steps += [{"server": summon(cantors, 0, z, 1.4, crouch=True)}, {"wait": 1.5},
              cam(PX + 0.5, PY + 0.6, z - 5.5, 0, 10), {"wait": 2}, {"screenshot": "crouch_cantors_back"}]
    # pieces on the ground: helmets and chests of the vanguard / robe of each band + sets
    ground = clear_row()
    picks = [w for w in W_ALL if w[1] in ("vanguard", "robe") or w[0] == "sets"]
    for i, (_, _, models, asset) in enumerate(picks):
        for j, sl in enumerate(("head", "chest")):
            gx, gz = PX - 4.5 + (i % 9) * 1.1, z - 1.5 + (i // 9) * 1.6 + j * 0.7
            ground.append(f"summon item {gx:.2f} {PY} {gz:.2f} {{Item:{item_nbt(models, asset, sl)},PickupDelay:32767,"
                          f"Age:-32768,NoGravity:1b,Motion:[0d,0d,0d],Tags:[\"{TAG}\"]}}")
    steps += [{"server": ground}, cam(PX + 0.5, PY + 3.2, z - 5.0, 0, 42), {"wait": 2.5},
              {"screenshot": "ground_items"}]
    # 3) plugin path: rustwood heavy from /rpgitem worn by a cantor -> rustwood __cantor helm + cloak
    its = ["heavy_helmet_rustwood", "heavy_chest_rustwood", "heavy_legs_rustwood", "heavy_boots_rustwood"]
    dest = ["armor.head", "armor.chest", "armor.legs", "armor.feet"]
    steps += [{"key": "F1"},
              {"server": [f"kill @e[type=item,tag={TAG}]"] + clear_row() + ["clear {player}",
                          "gamemode creative {player}", "rpgclass setclass {player} cantor",
                          "rpgclass setlevel {player} 50"] + [f"rpgitem give {{player}} {it}" for it in its]},
              {"wait": 3},
              {"server": [f"item replace entity {{player}} {d} from entity {{player}} hotbar.{i}"
                          for i, d in enumerate(dest)] + [f"item replace entity {{player}} hotbar.{i} with air"
                                                          for i in range(4)]
                         + [f"tp {{player}} {PX + 0.5} {PY} {PZ + 0.5} 200 12"]},
              {"wait": 3}, "clear_chat", {"key": "F1"}, {"key": "F5"}, {"wait": 2},
              {"screenshot": "plugin_cantor_rustwood_back"}, {"key": "F5"}, {"wait": 2},
              {"screenshot": "plugin_cantor_rustwood_front"}, {"key": "F5"}, {"key": "F1"}, {"wait": 1}]
    steps += [{"server": [f"kill @e[type=item,tag={TAG}]"] + clear_row() + ["clear {player}",
                          f"fill {x0} {PY - 1} {z0} {x1} {PY - 1} {z1} air",
                          f"forceload remove {x0} {z0} {x1} {z1}"]}]
    return finish(g, W, H, steps)


def finish(g, W, H, steps):
    return {
        "name": f"armor_bands/g{g}",
        "client": {"size": f"{W}x{H}", "gui_scale": g, "install_pack": "yes", "render_distance": 6,
                   "lang": "ko_kr", "username": "ResonaABQA"},
        "server": {"op": True},
        "steps": steps,
    }


def main():
    for g in (2, 3):
        path = HERE / f"armor_bands_g{g}.yml"
        head = ("# GENERATED by tools/client/scripts/gen_armor_bands.py - band armor + item set in-game QA (inventory\n"
                "# pages, first person, 32 Mannequins at 25/10/3 blocks, crouching cantors, ground, plugin path).\n")
        path.write_text(head + yaml.safe_dump(script(g), sort_keys=False, allow_unicode=True, width=600),
                        encoding="utf-8")
        print(path)


if __name__ == "__main__":
    main()
