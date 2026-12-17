#!/usr/bin/env python3
"""Generates the in-game QA scripts for the armor inventory icons (batch armor-icons):
tools/client/scripts/armor_icons_<heavy|light|robe|sets>_g<2|3>.yml.

    python3 tools/client/scripts/gen_armor_icons.py
    sed "s/ResonaARQA/ResonaAR$RANDOM/" tools/client/scripts/armor_icons_heavy_g2.yml > /tmp/a.yml
    python3 tools/client/session.py --script /tmp/a.yml

The icons are placed with vanilla commands (``item replace`` with an ``item_model`` component) so the check does not
depend on the plugin jar on the test server bundling the newest pack: every piece of the group goes into the
survival inventory (hotbar + main grid) and one band's four pieces into the armor slots, a few tooltips are
hovered (item name + RESONA tooltip style), one piece is held in first person, and one band's pieces lie on the
ground and hang in item frames. Captures: resourcepack/build/screens/armor_icons/<group>_g<scale>/.
The test platform (x/z 6100..6116, y 99) is built at the start and removed at the end.
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
CONTENT = ROOT / "plugin" / "src" / "main" / "resources" / "content" / "items"
BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]
SLOTS = ["helmet", "chest", "legs", "boots"]
SETS = ["bellwarden_oath", "windrunner", "prism_sage", "ashen_choir"]
ARMOR_SLOT = {"helmet": "armor.head", "chest": "armor.chest", "legs": "armor.legs", "boots": "armor.feet"}
CARRIER = {"helmet": "leather_helmet", "chest": "leather_chestplate", "legs": "leather_leggings", "boots": "leather_boots"}
STYLE = dict(zip(BANDS, ["common", "uncommon", "rare", "rare", "epic", "epic", "legendary", "mythic"]))
PX, PY, PZ = 6108, 100, 6108
SIZES = {2: (1280, 720), 3: (1920, 1080)}
# character-creation clicks (fresh account; screen framework chest 176x222): empty slot I -> class list ->
# first class (vanguard) detail -> "choose this class" -> confirm "create". GUI 2 at 1280x720 and GUI 3 at
# 1920x1080 share the same 640x360 GUI space (same flow as screen_a_1280_g2.yml).
CREATE = {2: [(533, 227), (533, 191), (641, 371), (569, 371)], 3: [(800, 341), (800, 287), (962, 557), (854, 557)]}


def names():
    out = {}
    for f in ("armor_heavy.yml", "armor_light.yml", "armor_robe.yml", "set_items.yml"):
        data = yaml.safe_load((CONTENT / f).read_text(encoding="utf-8"))
        for k, v in data.items():
            if isinstance(v, dict) and v.get("category") == "armor":
                out[k] = v.get("name", k)
    return out


NAMES = names()


def groups():
    g = {t: [f"{t}_{s}_{b}" for b in BANDS for s in SLOTS] for t in ("heavy", "light", "robe")}
    g["sets"] = [f"{st}_{s}" for st in SETS for s in SLOTS]
    return g


def style(iid):
    if any(iid.startswith(st) for st in SETS):
        return "set"
    return STYLE[iid.rsplit("_", 1)[1]]


def slot_of(iid):
    for s in SLOTS:
        if f"_{s}" in iid:
            return s
    raise ValueError(iid)


def stack_arg(iid):
    """Item argument for /give and /item replace."""
    nm = NAMES.get(iid, iid).replace('"', "")
    return (f'minecraft:{CARRIER[slot_of(iid)]}[minecraft:item_model="resona:armor/{iid}",'
            f'minecraft:item_name="{nm}",minecraft:tooltip_style="resona:{style(iid)}"]')


def stack_nbt(iid):
    return (f'{{id:"minecraft:{CARRIER[slot_of(iid)]}",count:1,components:'
            f'{{"minecraft:item_model":"resona:armor/{iid}"}}}}')


def script(group, items, g):
    W, H = SIZES[g]
    platform = f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} grass_block"
    steps = [
        {"wait_join": 300},
        {"wait": 8},
    ]
    for x, y in CREATE[g]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait_log": {"source": "server", "pattern": "Character|캐릭터|loaded|selected", "timeout": 20,
                            "required": False}}, {"wait": 4}]
    steps += [
        {"server": ["gamemode spectator {player}", "fill -4 -63 -4 4 -63 4 grass_block keep",
                    "gamerule spawn_mobs false", f"forceload add {PX - 8} {PZ - 8} {PX + 8} {PZ + 8}",
                    platform, f"fill {PX - 8} {PY} {PZ - 8} {PX + 8} {PY + 6} {PZ + 8} air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}", f"tp {{player}} {PX} {PY} {PZ} 0 10"]},
        {"wait": 4},
        {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 10", "time set noon", "weather clear",
                    "effect give {player} night_vision 9999 0 true"]},
        {"wait_world": 180},
        {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 10", "gamemode creative {player}", "clear {player}"]},
        {"wait": 3},
    ]
    # inventory: hotbar 0..8 then main grid 0..26
    cmds = []
    for i, it in enumerate(items[:36]):
        dest = f"hotbar.{i}" if i < 9 else f"inventory.{i - 9}"
        cmds.append(f"item replace entity {{player}} {dest} with {stack_arg(it)}")
    worn = [it for it in items if it.endswith("_resonant") or it.startswith("ashen_choir")][:4]
    if group == "sets":
        worn = [f"bellwarden_oath_{s}" for s in SLOTS]
    for it in worn:
        cmds.append(f"item replace entity {{player}} {ARMOR_SLOT[slot_of(it)]} with {stack_arg(it)}")
    for i in range(0, len(cmds), 10):
        steps += [{"server": cmds[i:i + 10]}, {"wait": 1}]
    steps += [{"server": ["gamemode survival {player}", "effect give {player} resistance 9999 4 true",
                          "effect give {player} regeneration 9999 4 true"]}, {"wait": 2}]
    # first person: hold hotbar 1 (a chest piece) and 3 (boots)
    steps += [{"key": "2"}, {"wait": 1.5}, {"screenshot": "hold_chest_fp"},
              {"key": "4"}, {"wait": 1.5}, {"screenshot": "hold_boots_fp"}]
    # survival inventory + tooltips
    steps += [{"key": "e"}, {"wait": 2}, {"move": [8, 8]}, {"screenshot": "inventory"}]
    left = (W / g - 176) / 2
    top = (H / g - 166) / 2
    hover = [0, 1, 9, 14, 21, 27, 31]
    for i in hover:
        if i >= len(items):
            continue
        if i < 9:
            x, y = left + 8 + 18 * i + 8, top + 142 + 8
        else:
            j = i - 9
            x, y = left + 8 + 18 * (j % 9) + 8, top + 84 + 18 * (j // 9) + 8
        steps += [{"move": [int(x * g), int(y * g)]}, {"wait": 1}, {"screenshot": f"tooltip_{items[i]}"}]
    steps += [{"key": "Escape"}, {"wait": 1}, {"server": ["gamemode creative {player}"]}]
    # ground row + item frames: two bands' (or two sets') four pieces
    row = items[-8:] if group != "sets" else items[:8]
    n = len(row)
    xs = [PX + 0.5 + (i - (n - 1) / 2) * 0.9 for i in range(n)]
    cmds = [platform, f"tp {{player}} {PX} {PY} {PZ} 0 10",
            f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} stone"]
    for x, it in zip(xs, row):
        cmds.append(f"summon item {x:.2f} {PY} {PZ + 2.2} {{Tags:[\"ar_qa\"],PickupDelay:32767,Age:-32768,Item:{stack_nbt(it)}}}")
    for i, it in enumerate(row):
        cmds.append(f"summon item_frame {PX - 4 + i} {PY + 1 + (0 if i < 8 else 1)} {PZ + 4} "
                    f"{{Tags:[\"ar_qa\"],Facing:2b,Fixed:1b,Invisible:0b,Item:{stack_nbt(it)}}}")
    steps += [{"server": cmds}, {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 35"]}, {"wait": 3},
              {"screenshot": "ground_frames"}, {"server": [f"tp {{player}} {PX} {PY} {PZ + 1} 0 8"]}, {"wait": 2},
              {"screenshot": "frames_close"}]
    steps += [{"server": ["kill @e[tag=ar_qa]", f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} air",
                          "clear {player}", f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} air",
                          f"forceload remove {PX - 8} {PZ - 8} {PX + 8} {PZ + 8}"]}]
    return {
        "name": f"armor_icons/{group}_g{g}",
        "client": {"size": f"{W}x{H}", "gui_scale": g, "install_pack": "yes", "render_distance": 4,
                   "lang": "ko_kr", "username": "ResonaARQA"},
        "server": {"op": True},
        "steps": steps,
    }


def main():
    for group, items in groups().items():
        for g in (2, 3):
            path = HERE / f"armor_icons_{group}_g{g}.yml"
            head = ("# GENERATED by tools/client/scripts/gen_armor_icons.py - armor icon in-game QA (inventory, tooltips,\n"
                    "# first person, ground, item frames). Run with a fresh account (sed the username), see the generator.\n")
            path.write_text(head + yaml.safe_dump(script(group, items, g), sort_keys=False, allow_unicode=True,
                                                  width=240), encoding="utf-8")
            print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
