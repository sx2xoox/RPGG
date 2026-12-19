#!/usr/bin/env python3
"""Real-client check of the appearance & collection review fixes (docs/modules/diversity_cosmetics.md §2, §4-§6, §10).

    python3 tools/client/scripts/gen_cosmetic_fix.py            # -> cosmetic_fix_g2.yml
    python3 tools/client/session.py --script tools/client/scripts/cosmetic_fix_g2.yml --deploy-plugin --lock-timeout 6000

What it shows, in order (captures: resourcepack/build/screens/diversity/cosmetics/fix/):
  1. holding gear does not unlock looks (collection ledger stays at 0 after the gear lands in the bag)
  2. wearing it unlocks them, announced by one batched toast; the ledger shows the counts on screen
  3. an unlock while a menu is open waits until the menu closes (no toast stack over the screen)
  4. a wardrobe look on the worn chest, then the chest dropped from its armor slot: the item on the ground is the real
     item again (the server log gets the dropped stack's item_model)
  5. a hover pet (no position bob, transform lift only)
  6. the mount screen with the one shared speed, the redrawn clockwork stag next to the brass horse
  7. riding off a 13-block ledge without resistance: fall damage reaches the rider and the rider is put down
  8. a swing from the saddle at a pig: the attack is cancelled and the rider is put down
"""
from __future__ import annotations

import random
from pathlib import Path

import yaml

from gen_cosmetic_impl import (CREATE, DEST, FIELDS, LIGHT, chat_shot, click, goto, hover, me, open_screen, shot,
                               third_person)

HERE = Path(__file__).resolve().parent


def setup():
    steps = [{"wait_join": 300}, {"wait": 15}]
    for x, y in CREATE:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait": 6}, {"server": ["rpgtutorial skip {player}"]}, {"wait": 3},
              {"server": ["gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear",
                          "rpgclass setclass {player} lasher", "rpgclass setlevel {player} 20", "clear {player}",
                          "gamemode survival {player}", "rpgcosmetic reset {player}",
                          "effect give {player} saturation 9999 1 true", "effect give {player} resistance 9999 4 true",
                          "effect give {player} regeneration 9999 2 true", "effect clear {player} night_vision"]},
              goto(*FIELDS), {"wait": 3}, {"wait_world": 150}, {"server": [me("rpgmob killall 80")]}]
    return steps


def unlock_rule():
    s = [{"server": ["clear {player}"] + [f"rpgitem give {{player}} {it}" for it in LIGHT]
          + ["rpgitem give {player} whip_fields 20"]}, {"wait": 3},
         # 1. in the bag only: nothing unlocks
         {"key": "e"}, {"wait": 1.2}, {"move": [8, 8]}, {"wait": 0.4}, {"screenshot": "bag_gear_not_worn"}, {"key": "Escape"},
         {"wait": 1}, *open_screen("/collection", "ledger_after_pickup"), *hover(0, "ledger_after_pickup_appearance_tip"),
         {"key": "Escape"}, {"wait": 1},
         # 2. wear it: one toast for the batch
         {"server": [f"item replace entity {{player}} {d} from entity {{player}} hotbar.{i}" for i, d in enumerate(DEST)]
          + [f"item replace entity {{player}} hotbar.{i} with air" for i in range(4)]
          + ["item replace entity {player} hotbar.0 from entity {player} hotbar.4",
             "item replace entity {player} hotbar.4 with air"]},
         {"key": "1"}, {"wait": 1.0}, *shot("worn_toast_batched"), {"wait": 1.2}, {"screenshot": "worn_toast_later"},
         *chat_shot("worn_chat"),
         *open_screen("/collection", "ledger_after_wearing"), *hover(0, "ledger_after_wearing_appearance_tip"),
         *hover(3, "ledger_row_cell_tip"), *hover(27, "ledger_mount_tip"),
         # 3. a new look while the menu is open: no toast yet; it shows after closing
         {"server": ["rpgitem give {player} light_chest_rustwood"]}, {"wait": 1.5},
         {"server": ["item replace entity {player} armor.chest from entity {player} hotbar.1"]}, {"wait": 1.5},
         {"move": [8, 8]}, {"wait": 0.4}, {"screenshot": "menu_open_no_toast"},
         {"key": "Escape"}, {"wait": 0.8}, *shot("menu_closed_toast")]
    return s


def dropped_look():
    s = [{"server": ["rpgcosmetic grant {player} appearance all"]}, {"wait": 1},
         *open_screen("/wardrobe", "wardrobe"), *click(9), *click(4), {"move": [8, 8]}, {"wait": 0.5},
         {"screenshot": "wardrobe_chest_look_applied"}, {"key": "Escape"}, {"wait": 1.5},
         {"server": ["data get entity {player} equipment.chest.components.\"minecraft:item_model\""]},
         {"key": "e"}, {"wait": 1.2}, {"move": [495, 258]}, {"wait": 0.9}, {"screenshot": "worn_chest_look_tip"},
         {"key": "q"}, {"wait": 1.0}, {"key": "Escape"}, {"wait": 1.0},
         {"server": ["execute as {player} at @s run data get entity @e[type=item,limit=1,sort=nearest] "
                     "Item.components.\"minecraft:item_model\"",
                     "execute as {player} at @s run data get entity @e[type=item,limit=1,sort=nearest] "
                     "Item.components.\"minecraft:custom_name\""]},
         {"look": [0, 60]}, {"wait": 1.2}, *shot("dropped_chest_on_ground")]
    return s


def hover_pet():
    s = [{"server": ["rpgcosmetic grant {player} pet all"]}, {"wait": 1}, {"chat": "/pet reedpipe_finch"}, {"wait": 3},
         {"look": [30, 12]}, {"key": "F1"}, {"key": "F5"}, {"key": "F5"}, {"wait": 1.0}, {"screenshot": "pet_hover_a"},
         {"wait": 1.4}, {"screenshot": "pet_hover_b"}, {"key": "F5"}, {"key": "F1"}, {"wait": 0.5}]
    return s


def mounts():
    s = [{"server": ["rpgcosmetic grant {player} mount all", me("rpgmob killall 80")]}, {"wait": 1},
         *open_screen("/mount", "mount_screen"), *hover(2, "mount_tile_tip"), *hover(4, "mount_tile_stag_tip"),
         {"key": "Escape"}, {"wait": 1}]
    for mid in ["clockwork_stag", "brass_horse"]:
        s += [{"look": [60, 12]}, {"chat": f"/mount {mid}"}, {"wait": 3.0},
              *third_person(f"mount_{mid}_back", f"mount_{mid}_front", None), {"key": {"key": "shift", "hold": 0.4}}, {"wait": 1}]
    # mount screen through E while riding (the horse inventory never opens)
    s += [{"chat": "/mount reed_ram"}, {"wait": 3.0}, {"key": "e"}, {"wait": 1.5}, {"move": [8, 8]}, {"wait": 0.5},
          {"screenshot": "mount_e_key_screen"}, {"key": "Escape"}, {"wait": 0.8},
          {"key": {"key": "shift", "hold": 0.4}}, {"wait": 5}]
    return s


def fall():
    # a 3x5 stone ledge 13 blocks up; aim south (+z), summon, ride off the edge with resistance cleared
    s = [{"look": [0, 10]},
         {"server": [me("fill ~-1 ~12 ~-1 ~1 ~12 ~3 minecraft:stone"), me("tp @s ~ ~13 ~"),
                     "effect clear {player} resistance", "effect clear {player} regeneration"]}, {"wait": 2},
         *shot("fall_on_ledge"), {"chat": "/mount reed_ram"}, {"wait": 3.0}, {"key": "F5"}, {"wait": 0.6},
         {"screenshot": "fall_mounted_on_ledge"},
         {"keystate": {"key": "w", "state": "down"}}, {"wait": 1.6}, {"keystate": {"key": "w", "state": "up"}},
         {"wait": 1.4}, {"screenshot": "fall_landed"}, {"key": "F5"}, {"key": "F5"}, {"wait": 0.3}, *shot("fall_landed_hud", False),
         *chat_shot("fall_chat"),
         {"server": ["effect give {player} resistance 9999 4 true", "effect give {player} regeneration 9999 2 true",
                     me("fill ~-6 ~-1 ~-6 ~6 ~16 ~6 minecraft:air replace minecraft:stone")]}, {"wait": 5}]
    return s


def attack_from_saddle():
    s = [{"look": [0, 40]}, {"chat": "/mount reed_ram"}, {"wait": 3.0},
         {"server": [me("summon minecraft:pig ^ ^ ^2 {NoAI:1b,Silent:1b}")]}, {"wait": 1.0},
         *shot("attack_mounted_pig_ahead"), {"click": "left"}, {"wait": 0.5}, *shot("attack_dismounted", False),
         *chat_shot("attack_chat"), {"server": [me("kill @e[type=pig,distance=..6]")]}]
    return s


def build():
    steps = setup() + unlock_rule() + dropped_look() + hover_pet() + mounts() + fall() + attack_from_saddle()
    steps += [{"server": ["gamerule spawn_mobs true", "gamerule advance_time true"]}]
    client = {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 6, "lang": "ko_kr",
              "username": f"CosFix{random.randint(10000, 99999)}"}
    return {"name": "diversity/cosmetics/fix", "client": client, "server": {"op": True}, "steps": steps}


def main():
    doc = build()
    out = HERE / "cosmetic_fix_g2.yml"
    out.write_text("# GENERATED by tools/client/scripts/gen_cosmetic_fix.py. Do not edit by hand.\n"
                   + yaml.safe_dump(doc, allow_unicode=True, sort_keys=False), encoding="utf-8")
    print(out, len(doc["steps"]), "steps")


if __name__ == "__main__":
    main()
