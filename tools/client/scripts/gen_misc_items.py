#!/usr/bin/env python3
"""Generates the in-game QA scripts for batch misc-items (accessories, relics, materials, forge items, potions,
currency piles, gems, GUI buttons): tools/client/scripts/misc_items_<group>_g<2|3>.yml.

    python3 tools/client/scripts/gen_misc_items.py
    sed "s/ResonaMIQA/ResonaMI$RANDOM/" tools/client/scripts/misc_items_jewelry_g2.yml > /tmp/m.yml
    python3 tools/client/session.py --script /tmp/m.yml
    (misc_items_all_g<S>.yml runs every group in one session - one server lock instead of six.)

Items are placed with vanilla ``item replace`` + an ``item_model`` component (paper carrier), so the check does
not depend on the plugin jar bundling the newest pack. Per group: survival inventory (hotbar + main grid), a few
tooltips, one item held in first person and one in third person (F5), the group's first items lying on the
ground and hanging in item frames. Captures: resourcepack/build/screens/misc_items/<group>_g<scale>/.
"""
from __future__ import annotations

import sys
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "tools" / "pack" / "art"))
sys.path.insert(0, str(ROOT / "tools" / "pack"))
import misc_items  # noqa: E402

CONTENT = ROOT / "plugin" / "src" / "main" / "resources" / "content" / "items"
PX, PY, PZ = 6208, 100, 6108
SIZES = {2: (1280, 720), 3: (1920, 1080)}
CREATE = {2: [(533, 227), (533, 191), (641, 371), (569, 371)], 3: [(800, 341), (800, 287), (962, 557), (854, 557)]}


def names():
    out = {}
    for f in ("accessories.yml", "materials.yml", "potions.yml", "forge.yml", "gems.yml", "profession_materials.yml",
              "profession_goods.yml"):
        data = yaml.safe_load((CONTENT / f).read_text(encoding="utf-8")) or {}
        for k, v in data.items():
            if not isinstance(v, dict):
                continue
            model = v.get("model") or f"{'accessory' if v.get('category') == 'accessory' else v.get('category')}/{k}"
            out[model] = v.get("name", k)
    return out


NAMES = names()


def groups():
    ids = misc_items.expected_ids()
    m = misc_items
    jewelry = [i for i in ids if i.startswith(("accessory/", "relic/"))]
    mats = [i for i in ids if i.startswith(("material/", "scroll/")) and i[9:] not in
            m.PROF_METALS + m.PROF_NATURE + m.PROF_FISH + m.PROF_FOOD and "_tonic_" not in i]
    prof_a = [f"material/{x}" for x in m.PROF_METALS] + [f"material/{x}" for x in m.PROF_NATURE[:8]]
    prof_b = [f"material/{x}" for x in m.PROF_NATURE[8:] + m.PROF_FISH]
    prof_c = [f"material/{x}" for x in m.PROF_FOOD] + [f"profession/{p}" for p in m.PROFESSIONS]
    prof_d = [i for i in ids if "_tonic_" in i]
    menus_a = [f"gui/{b}" for b in m.MENU_BUTTONS if b.split("/")[0] in ("quest", "journal")] + \
        [i for i in ids if i.startswith("gui/talent_")]
    menus_b = [f"gui/{b}" for b in m.MENU_BUTTONS if b.split("/")[0] not in ("quest", "journal")]
    pots = [i for i in ids if i.startswith(("consumable/", "currency/"))]
    gems = [i for i in ids if i.startswith("gem/")]
    gui = [i for i in ids if i.startswith("gui/") and i not in menus_a + menus_b] + [f"gui/slot_{s}" for s in
                                                       ("helmet", "chest", "legs", "boots", "main_hand", "ring",
                                                        "amulet", "relic")] + ["gui/slot_locked", "gui/equipment_stats",
                                                                               "gui/info"]
    return {"jewelry": jewelry, "materials": mats, "potions": pots, "gems_a": gems[:30], "gems_b": gems[30:],
            "gui": gui, "prof_a": prof_a, "prof_b": prof_b, "prof_c": prof_c, "prof_d": prof_d,
            "menus_a": menus_a, "menus_b": menus_b}


# second-pass review (art-director critique): the groups added or redrawn in that pass, one session
REVIEW = ("materials", "gui", "prof_a", "prof_b", "prof_c", "prof_d", "menus_a", "menus_b")


def style(mid):
    if mid.startswith("gem/"):
        g = int(mid.rsplit("_", 1)[1])
        return ["common", "common", "common", "uncommon", "uncommon", "rare", "rare", "epic", "legendary", "mythic"][g - 1]
    if mid.startswith(("relic/", "accessory/")):
        band = mid.rsplit("_", 1)[1]
        return {"fields": "common", "rustwood": "uncommon", "dunes": "rare", "tundra": "rare", "mire": "epic",
                "deep": "epic", "belfry": "legendary", "resonant": "mythic"}[band]
    return "common"


def stack_arg(mid):
    nm = NAMES.get(mid, mid).replace('"', "")
    return (f'minecraft:paper[minecraft:item_model="resona:{mid}",minecraft:item_name="{nm}",'
            f'minecraft:tooltip_style="resona:{style(mid)}"]')


def stack_nbt(mid):
    return f'{{id:"minecraft:paper",count:1,components:{{"minecraft:item_model":"resona:{mid}"}}}}'


def setup_steps(g):
    platform = f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} grass_block"
    steps = [{"wait_join": 300}, {"wait": 8}]
    for x, y in CREATE[g]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait_log": {"source": "server", "pattern": "Character|캐릭터|loaded|selected", "timeout": 20,
                            "required": False}}, {"wait": 4}]
    steps += [
        {"server": ["gamemode spectator {player}", "gamerule spawn_mobs false",
                    f"forceload add {PX - 8} {PZ - 8} {PX + 8} {PZ + 8}", platform,
                    f"fill {PX - 8} {PY} {PZ - 8} {PX + 8} {PY + 6} {PZ + 8} air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}", f"tp {{player}} {PX} {PY} {PZ} 0 10"]},
        {"wait": 4},
        {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 10", "time set noon", "weather clear",
                    "effect give {player} night_vision 9999 0 true"]},
        {"wait_world": 180},
    ]
    return steps


def group_steps(items, g, prefix=""):
    """Inventory, tooltips, first/third person, ground and item frames for one group; screenshots get prefix."""
    W, H = SIZES[g]
    platform = f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} grass_block"
    steps = [{"server": [f"tp {{player}} {PX} {PY} {PZ} 0 10", "gamemode creative {player}", "clear {player}"]},
             {"wait": 3}]
    cmds = []
    for i, it in enumerate(items[:36]):
        dest = f"hotbar.{i}" if i < 9 else f"inventory.{i - 9}"
        cmds.append(f"item replace entity {{player}} {dest} with {stack_arg(it)}")
    for i in range(0, len(cmds), 10):
        steps += [{"server": cmds[i:i + 10]}, {"wait": 1}]
    steps += [{"server": ["gamemode survival {player}", "effect give {player} resistance 9999 4 true",
                          "effect give {player} regeneration 9999 4 true"]}, {"wait": 2}]
    steps += [{"key": "1"}, {"wait": 1.5}, {"screenshot": prefix + "hold_fp_1"},
              {"key": "4"}, {"wait": 1.5}, {"screenshot": prefix + "hold_fp_4"},
              {"key": "F5"}, {"wait": 1.5}, {"screenshot": prefix + "hold_tp_back"}, {"key": "F5"}, {"wait": 1.5},
              {"screenshot": prefix + "hold_tp_front"}, {"key": "F5"}, {"wait": 1}]
    steps += [{"key": "e"}, {"wait": 2}, {"move": [8, 8]}, {"screenshot": prefix + "inventory"}]
    left = (W / g - 176) / 2
    top = (H / g - 166) / 2
    for i in [0, 3, 8, 12, 20, 27, 35]:
        if i >= len(items):
            continue
        if i < 9:
            x, y = left + 8 + 18 * i + 8, top + 142 + 8
        else:
            j = i - 9
            x, y = left + 8 + 18 * (j % 9) + 8, top + 84 + 18 * (j // 9) + 8
        steps += [{"move": [int(x * g), int(y * g)]}, {"wait": 1}, {"screenshot": prefix + f"tooltip_{items[i].replace('/', '_')}"}]
    steps += [{"key": "Escape"}, {"wait": 1}, {"server": ["gamemode creative {player}"]}]
    row = items[:9]
    n = len(row)
    xs = [PX + 0.5 + (i - (n - 1) / 2) * 0.8 for i in range(n)]
    cmds = [platform, f"tp {{player}} {PX} {PY} {PZ} 0 10",
            f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} stone"]
    for x, it in zip(xs, row):
        cmds.append(f"summon item {x:.2f} {PY} {PZ + 2.2} {{Tags:[\"mi_qa\"],PickupDelay:32767,Age:-32768,"
                    f"Item:{stack_nbt(it)}}}")
    for i, it in enumerate(items[9:27]):
        cmds.append(f"summon item_frame {PX - 4 + (i % 9)} {PY + 1 + i // 9} {PZ + 4} "
                    f"{{Tags:[\"mi_qa\"],Facing:2b,Fixed:1b,Invisible:0b,Item:{stack_nbt(it)}}}")
    steps += [{"server": cmds}, {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 35"]}, {"wait": 3},
              {"screenshot": prefix + "ground"}, {"server": [f"tp {{player}} {PX} {PY} {PZ + 1} 0 5"]}, {"wait": 2},
              {"screenshot": prefix + "frames"}]
    steps += [{"server": ["kill @e[tag=mi_qa]", f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} air",
                          "clear {player}"]}, {"wait": 1}]
    return steps


CLEANUP = [{"server": [f"fill {PX - 8} {PY - 1} {PZ - 8} {PX + 8} {PY - 1} {PZ + 8} air",
                       f"forceload remove {PX - 8} {PZ - 8} {PX + 8} {PZ + 8}"]}]


def script(group, items, g):
    """One group per session (misc_items_<group>_g<S>); group "all" runs every group in one session."""
    W, H = SIZES[g]
    steps = setup_steps(g)
    if group in ("all", "review"):
        for name, its in groups().items():
            if group == "all" or name in REVIEW:
                steps += group_steps(its, g, prefix=f"{name}_")
    else:
        steps += group_steps(items, g)
    steps += CLEANUP
    return {
        "name": f"misc_items/{group}_g{g}",
        "client": {"size": f"{W}x{H}", "gui_scale": g, "install_pack": "yes", "render_distance": 4,
                   "lang": "ko_kr", "username": "ResonaMIQA"},
        "server": {"op": True},
        "steps": steps,
    }


def main():
    for group, items in list(groups().items()) + [("all", []), ("review", [])]:
        for g in (2, 3):
            path = HERE / f"misc_items_{group}_g{g}.yml"
            head = ("# GENERATED by tools/client/scripts/gen_misc_items.py - misc-items in-game QA (inventory, tooltips,\n"
                    "# first/third person, ground, item frames). Run with a fresh account (sed the username).\n")
            path.write_text(head + yaml.safe_dump(script(group, items, g), sort_keys=False, allow_unicode=True,
                                                  width=240), encoding="utf-8")
            print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
