#!/usr/bin/env python3
"""Real-client check of the appearance & collection module (docs/modules/diversity_cosmetics.md): main menu tiles,
collection screen, wardrobe looks and dyes on worn armor, companion pets, mounts, unlock items and the token exchange.

    python3 tools/client/scripts/gen_cosmetic_impl.py                        # -> cosmetic_impl_g2.yml (all parts)
    python3 tools/client/scripts/gen_cosmetic_impl.py --part pets            # one part (menus|wardrobe|pets|mounts|ride|unlock)
    python3 tools/client/scripts/gen_cosmetic_impl.py --join localhost:25583 # a private server copy
    python3 tools/client/session.py --script tools/client/scripts/cosmetic_impl_g2.yml --deploy-plugin --lock-timeout 6000

Commands use the English aliases (/menu, /collection, /wardrobe, /pet, /mount): xdotool cannot type Hangul here.
One session (1280x720, GUI 2, ko_kr), fresh character through the select screen, lasher level 20 (light armor) in the
fields ring. Captures: resourcepack/build/screens/diversity/cosmetics/impl/<part>/.
"""
from __future__ import annotations

import argparse
import random
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
CREATE = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]
FIELDS = (230, 40)          # whispering_fields ring, a field zone (mounts allowed)
LIGHT = ["light_helmet_fields", "light_chest_fields", "light_legs_fields", "light_boots_fields"]
DEST = ["armor.head", "armor.chest", "armor.legs", "armor.feet"]


def me(cmd):
    return f"execute as {{player}} at @s run {cmd}"


def slot(i):
    """Centre of chest slot i of a 6-row container at 1280x720, GUI 2."""
    return 496 + 36 * (i % 9), 190 + 36 * (i // 9)


def hover(i, label):
    x, y = slot(i)
    return [{"move": [x, y]}, {"wait": 0.9}, {"screenshot": label}]


def click(i, wait=1.2):
    x, y = slot(i)
    return [{"click": {"button": "left", "x": x, "y": y}}, {"wait": wait}]


def shot(label, clear=True):
    return ([{"clear_chat": None}] if clear else []) + [{"wait": 0.4}, {"screenshot": label}]


def chat_shot(label):
    return [{"key": "t"}, {"wait": 0.8}, {"screenshot": label}, {"key": "Escape"}, {"wait": 0.5}]


def open_screen(cmd, label):
    return [{"chat": cmd}, {"wait": 2}, {"move": [8, 8]}, {"wait": 0.6}, {"screenshot": label}]


def goto(x, z):
    return {"server": [f"spreadplayers {x} {z} 0 1 false {{player}}"]}


def third_person(label_back, label_front, yaw=0):
    """Back and front third-person shots. yaw=None keeps the current view: the look step is a /tp, which also
    puts a rider down, so mounted shots aim before summoning."""
    aim = [] if yaw is None else [{"look": [yaw, 12]}]
    return [*aim, {"key": "F1"}, {"key": "F5"}, {"wait": 1.2}, {"screenshot": label_back},
            {"key": "F5"}, {"wait": 1.2}, {"screenshot": label_front}, {"key": "F5"}, {"key": "F1"}, {"wait": 0.6}]


def wear_light():
    return [{"server": ["clear {player}"] + [f"rpgitem give {{player}} {it}" for it in LIGHT]
             + ["rpgitem give {player} whip_fields 20"]}, {"wait": 2.5},
            {"server": [f"item replace entity {{player}} {d} from entity {{player}} hotbar.{i}" for i, d in enumerate(DEST)]
             + [f"item replace entity {{player}} hotbar.{i} with air" for i in range(4)]
             + ["item replace entity {player} hotbar.0 from entity {player} hotbar.4",
                "item replace entity {player} hotbar.4 with air"]},
            {"wait": 2}, {"key": "1"}]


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
              goto(*FIELDS), {"wait": 3}, {"wait_world": 150}, {"server": [me("rpgmob killall 80")]}, *wear_light(),
              *shot("in_fields")]
    return steps


def menus():
    s = [{"chat": "/menu"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 0.6}, {"screenshot": "hub"},
         *hover(47, "hub_wardrobe_tip"), *hover(51, "hub_collection_tip"), *click(51, 2), {"move": [8, 8]},
         {"wait": 0.6}, {"screenshot": "collection_fresh"}]
    for i, n in [(11, "appearance"), (13, "dye"), (15, "pet"), (29, "mount"), (31, "title"), (33, "exchange"), (49, "info")]:
        s += hover(i, f"collection_fresh_{n}_tip")
    s += [*click(33, 2), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "exchange"}, *hover(20, "exchange_first_tip"),
          {"key": "Escape"}, {"wait": 1}]
    return s


def wardrobe():
    s = [*third_person("before_back", "before_front"),
         {"server": ["rpgcosmetic grant {player} appearance all", "rpgcosmetic grant {player} dye all"]}, {"wait": 1},
         *open_screen("/wardrobe", "wardrobe_helmet")]
    for i, n in [(0, "helmet"), (9, "chest"), (1, "well_helmet")]:
        s += hover(i, f"wardrobe_{n}_tip")
    s += [*click(9), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "wardrobe_chest"}, *hover(4, "wardrobe_chest_look_tip"),
          *click(4), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "wardrobe_chest_applied"},
          *click(18), *click(5), *click(27), *click(5), *click(0), *click(5), {"move": [8, 8]}, {"wait": 0.5},
          {"screenshot": "wardrobe_helmet_applied"},
          {"key": "Escape"}, {"wait": 1.5}, *third_person("look_back", "look_front"),
          {"key": "e"}, {"wait": 1.2}, {"move": [8, 8]}, {"wait": 0.4}, {"screenshot": "inventory_looks"},
          {"move": [495, 258]}, {"wait": 0.9}, {"screenshot": "inventory_chest_look_tip"}, {"key": "Escape"}, {"wait": 1}]
    # dyes: chest well, then a dye; legs well, another dye
    s += [*open_screen("/wardrobe", "wardrobe_again"), *click(10), {"move": [8, 8]}, {"wait": 0.5},
          {"screenshot": "dye_grid_chest"}, *hover(6, "dye_grid_tip"), *click(6), *click(19), *click(11), *click(28),
          *click(3), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "dye_applied"}, {"key": "Escape"}, {"wait": 1.5},
          *third_person("dye_back", "dye_front")]
    # hidden helmet, then take the chest off: the bag copy shows the real item again (looks never stick to items)
    s += [*open_screen("/wardrobe", "wardrobe_third"), *click(3), {"move": [8, 8]}, {"wait": 0.5},
          {"screenshot": "helmet_hidden_menu"}, {"key": "Escape"}, {"wait": 1.5}, *third_person("helmet_hidden_back", "helmet_hidden_front"),
          {"server": ["item replace entity {player} hotbar.5 from entity {player} armor.chest",
                      "item replace entity {player} armor.chest with air"]}, {"wait": 1.5},
          {"key": "e"}, {"wait": 1.2}, {"move": [677, 492]}, {"wait": 0.9}, {"screenshot": "unequipped_chest_tip"},
          {"key": "Escape"}, {"wait": 1}, *third_person("unequipped_back", "unequipped_front")]
    return s


def pets():
    s = [{"server": ["rpgcosmetic grant {player} pet all"]}, {"wait": 1}, *open_screen("/pet", "pets"),
         *hover(2, "pets_first_tip"), *click(2, 2), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "pets_summoned"},
         {"key": "Escape"}, {"wait": 2.5}, *third_person("pet_hover_back", "pet_hover_front", 30)]
    for pid in ["meadow_lamb", "harbor_cat", "glass_gecko", "drift_jelly", "frost_owlet"]:
        s += [{"chat": f"/pet {pid}"}, {"wait": 3}, *third_person(f"pet_{pid}_back", f"pet_{pid}_front", 30)]
    # follow: step forward 8 blocks twice, the cat trails behind
    s += [{"look": [30, 0]}, {"server": [me("tp @s ^ ^ ^8")]}, {"wait": 0.4}, {"key": "F5"}, {"wait": 0.4}, {"screenshot": "pet_follow_catching_up"},
          {"wait": 2.5}, {"screenshot": "pet_follow_caught_up"}, {"key": "F5"}, {"key": "F5"},
          *open_screen("/pet", "pets_with_cat"), *hover(47, "pets_dismiss_tip"), *click(47, 1.5), {"key": "Escape"}, {"wait": 1}, *chat_shot("pet_dismissed_chat")]
    return s


def mounts():
    s = [{"server": ["rpgcosmetic grant {player} mount all", me("rpgmob killall 80")]}, {"wait": 1}, *open_screen("/mount", "mounts"),
         *hover(2, "mounts_first_tip"), {"key": "Escape"}, {"wait": 1}]
    for mid in ["reed_ram", "dune_strider", "clockwork_stag", "frost_wolf", "brass_horse", "mire_buffalo"]:
        s += [{"key": {"key": "shift", "hold": 0.4}}, {"wait": 4.5}, {"look": [60, 12]}, {"chat": f"/mount {mid}"}, {"wait": 0.7},
              *shot(f"mount_{mid}_casting", False), {"wait": 2.5}, *third_person(f"mount_{mid}_back", f"mount_{mid}_front", None)]
    # ride: hold W for two seconds in third person, then take a hit -> forced dismount
    s += [{"key": "F5"}, {"keystate": {"key": "w", "state": "down"}}, {"wait": 1.5}, {"screenshot": "mount_riding"},
          {"wait": 1.0}, {"screenshot": "mount_riding_2"}, {"keystate": {"key": "w", "state": "up"}}, {"key": "F5"}, {"key": "F5"},
          {"server": ["damage {player} 2 minecraft:mob_attack"]}, {"wait": 0.5}, {"key": "F5"}, {"wait": 0.8},
          {"screenshot": "mount_hit_dismount"}, {"key": "F5"}, {"key": "F5"},
          {"chat": "/mount reed_ram"}, {"wait": 0.5}, *chat_shot("mount_cooldown_chat"),
          # E while riding opens the mount screen instead of the horse's inventory
          {"wait": 4.5}, {"chat": "/mount reed_ram"}, {"wait": 2.5}, {"key": "e"}, {"wait": 1.5}, {"move": [8, 8]},
          {"wait": 0.5}, {"screenshot": "mount_e_key_screen"}, {"key": "Escape"}, {"wait": 0.8},
          {"key": {"key": "shift", "hold": 0.4}}, {"wait": 1}, *shot("mount_sneak_off", False)]
    return s


def ride():
    """Short pass: ride with W in third person, a hit while mounted, the forced-dismount cooldown at once."""
    s = [{"server": ["rpgcosmetic grant {player} mount all", me("rpgmob killall 80")]}, {"wait": 1}, {"look": [60, 0]},
         {"chat": "/mount mire_buffalo"}, {"wait": 2.5}, {"key": "F5"}, {"wait": 0.8}, {"screenshot": "ride_mounted"},
         {"keystate": {"key": "w", "state": "down"}}, {"wait": 2.0}, {"screenshot": "ride_moving"},
         {"keystate": {"key": "w", "state": "up"}}, {"wait": 0.5}, {"server": [me("rpgmob killall 80")]},
         {"server": ["damage {player} 2 minecraft:mob_attack"]}, {"wait": 0.4}, {"screenshot": "ride_hit_dismounted"},
         {"key": "F5"}, {"key": "F5"}, {"chat": "/mount mire_buffalo"}, {"wait": 0.4}, {"screenshot": "ride_cooldown_bar"},
         *chat_shot("ride_cooldown_chat")]
    return s


def yawcheck():
    """Back views of two mounts at two headings (pitch 0 and 12)."""
    s = [{"server": ["rpgcosmetic grant {player} mount all", me("rpgmob killall 80")]}, {"wait": 1}]
    for mid, yaw, pitch in [("mire_buffalo", 60, 0), ("reed_ram", 135, 12), ("frost_wolf", -100, 0), ("brass_horse", 0, 12)]:
        s += [{"look": [yaw, pitch]}, {"chat": f"/mount {mid}"}, {"wait": 3}, {"key": "F1"}, {"key": "F5"}, {"wait": 1},
              {"screenshot": f"yaw_{mid}_{yaw}_{pitch}"}, {"key": "F5"}, {"key": "F5"}, {"key": "F1"},
              {"key": {"key": "shift", "hold": 0.4}}, {"wait": 1}]
    return s


def unlock():
    s = [{"server": ["rpgcosmetic revoke {player} pet glass_gecko", "rpgitem give {player} pet_glass_gecko 1"]},
         {"wait": 1.5}, {"key": "e"}, {"wait": 1}, {"move": [8, 8]}, {"wait": 0.4}, {"screenshot": "unlock_item_inv"},
         {"key": "Escape"}, {"wait": 0.8},
         {"key": "2"}, {"wait": 0.6},   # the give lands in hotbar.1 (the whip holds hotbar.0)
         {"click": "right"}, {"wait": 1.5}, *shot("unlock_used", False), *chat_shot("unlock_chat"),
         {"chat": "/collection"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 0.6}, {"screenshot": "collection_after"},
         *hover(15, "collection_after_pet_tip"), *hover(11, "collection_after_appearance_tip"),
         *click(31, 2), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "collection_titles"}, {"key": "Escape"}, {"wait": 1}]
    return s


PARTS = {"menus": menus, "wardrobe": wardrobe, "pets": pets, "mounts": mounts, "ride": ride, "yawcheck": yawcheck, "unlock": unlock}


def build(name, part, join):
    steps = setup()
    for p, fn in PARTS.items():
        if part == "all" or p in part.split(","):
            steps += fn()
    steps += [{"server": ["gamerule spawn_mobs true", "gamerule advance_time true"]}]
    client = {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 6, "lang": "ko_kr",
              "username": f"CosQA{random.randint(10000, 99999)}"}
    if join:
        client["join"] = join
    return {"name": name, "client": client, "server": {"op": True}, "steps": steps}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--part", default="all")
    ap.add_argument("--name", default=None)
    ap.add_argument("--join", default=None)
    ap.add_argument("--out", default=None)
    a = ap.parse_args()
    name = a.name or ("diversity/cosmetics/impl" + ("" if a.part == "all" else "/" + a.part.replace(",", "_")))
    doc = build(name, a.part, a.join)
    out = Path(a.out) if a.out else HERE / ("cosmetic_impl_g2.yml" if a.part == "all" else f"cosmetic_impl_{a.part.replace(',', '_')}_g2.yml")
    out.write_text("# GENERATED by tools/client/scripts/gen_cosmetic_impl.py. Do not edit by hand.\n"
                   + yaml.safe_dump(doc, allow_unicode=True, sort_keys=False), encoding="utf-8")
    print(out, len(doc["steps"]), "steps")


if __name__ == "__main__":
    main()
