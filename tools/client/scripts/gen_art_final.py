#!/usr/bin/env python3
"""Final cohesion review of the whole pack in the real 26.4 client (docs/ART.md "최종 통합 검수").

    python3 tools/client/scripts/gen_art_final.py
    python3 tools/client/session.py --script tools/client/scripts/art_final_world_g2.yml --lock-timeout 7200
    python3 tools/client/session.py --script tools/client/scripts/art_final_items_g2.yml --lock-timeout 7200
    python3 tools/client/session.py --script tools/client/scripts/art_final_menus_g2.yml --lock-timeout 7200
    (same with _g3 = 1920x1080 GUI 3; both configs have the same 640x360 GUI space)

Everything goes through the plugin's own paths (real items from /rpgitem give, real menus from the player
commands, real NPCs and dialogues, real /rpgmob spawns), so the screenshots show what a player sees.

* world:  every zone at a different time of day, standing in front of that zone's NPC (HUD + terrain + NPC skin
          + nameplate), its dialogue screen, and the zone's whole bestiary in a line (nameplates, rank badges).
* items:  inventory pages mixing every batch (one row per band, one column per weapon family / armour weight),
          tooltips per rarity, weapons in first and third person, armour on the player and on mannequins,
          ground drops.
* menus:  every player menu / screen the plugin opens (class, progression, forge, social, economy, quest, rift,
          HUD settings, shops, the screen kit previews).
Account ResonaArtQA (already has a character; its level is raised for the shots and set back at the end).
Staging platform x/z 7600 (uncharted ring, removed at the end). Output resourcepack/build/screens/art_final/<part>_g<S>/.
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
PLAYER = "ResonaArtQA"
SIZES = {2: (1280, 720), 3: (1920, 1080)}
GW, GH = 640, 360                    # GUI space of both configs
PX, PY, PZ = 7600, 100, 7600
TAG = "af_qa"

FAMILIES_A = ["greatsword", "sword_shield", "bow", "staff", "bellhammer", "daggers", "tome", "whip", "war_fan"]
FAMILIES_B = ["bellstaff", "chain_sickle", "twin_fans", "greatsword", "bow", "staff", "daggers", "tome", "whip"]
BANDS = ["fields", "rustwood", "dunes", "tundra", "mire", "deep", "belfry", "resonant"]
RARITY_BY_BAND = {"fields": "common", "rustwood": "uncommon", "dunes": "rare", "tundra": "rare", "mire": "epic",
                  "deep": "epic", "belfry": "legendary", "resonant": "mythic"}
ILVL = {"fields": 6, "rustwood": 18, "dunes": 32, "tundra": 46, "mire": 62, "deep": 78, "belfry": 92, "resonant": 105}
LEGENDARY = ["first_toll", "frozen_vow", "bellsplitter", "whisper_of_wind", "glass_tear", "silent_volley",
             "prism_heart", "ashen_hymn", "eye_of_hollow", "dawn_bell", "mire_requiem", "last_toll", "dune_thunder",
             "mire_reaper", "breaking_note", "pilgrims_breeze", "snowfall_duet", "last_dance"]
SETS = ["bellwarden_oath", "windrunner", "prism_sage", "ashen_choir"]

# zone tour: (npc in front of whom we stand, time, label, mobs of the zone)
ZONES = [
    ("mira", "6000", "hub_noon", None, None),
    ("popo", "1000", "fields_morning", "01_fields", (84, -312)),
    ("dorka", "6000", "rustwood_noon", "02_rustwood", (470, 120)),
    ("ibra", "8000", "dunes_afternoon", "03_dunes", (-900, 260)),
    ("norman", "12300", "tundra_dusk", "04_tundra", (220, 1300)),
    ("mor", "13500", "mire_evening", "05_mire", (1700, -420)),
    ("gren", "18000", "deep_midnight", "06_deep", (-1460, -1470)),
    ("seel", "22800", "belfry_dawn", "07_belfry", (2480, 200)),
]
# field NPCs stand next to their waystone (content/waystones); they resolve once that chunk is loaded, so the
# tour first drops the player on the waystone, lets the terrain load, then uses /rpgnpc tp.
HUB_NPCS = ["garon", "orban", "cecil", "lu", "kasim", "haneui"]


def mobs_of(group):
    d = yaml.safe_load((ROOT / f"plugin/src/main/resources/content/mobs/{group}.yml").read_text(encoding="utf-8"))
    return list(d.keys())


def px(gs, gx, gy):
    return {"button": "left", "x": int(gx * gs + gs // 2), "y": int(gy * gs + gs // 2)}


def mv(gs, gx, gy):
    p = px(gs, gx, gy)
    return {"move": [p["x"], p["y"]]}


def inv_slot(n):
    """GUI centre of a survival-inventory slot: 0-8 hotbar, 9-35 main (vanilla InventoryScreen 176x166)."""
    left, top = (GW - 176) // 2, (GH - 166) // 2
    if n < 9:
        return left + 8 + 18 * n + 8, top + 142 + 8
    k = n - 9
    return left + 8 + 18 * (k % 9) + 8, top + 84 + 18 * (k // 9) + 8


def chest_slot(n, rows=6):
    """GUI centre of slot n of a plugin chest menu (vanilla ContainerScreen, 176 x (114 + rows*18))."""
    h = 114 + rows * 18
    left, top = (GW - 176) // 2, (GH - h) // 2
    return left + 8 + 18 * (n % 9) + 8, top + 18 + 18 * (n // 9) + 8


def give(ids):
    out = []
    for spec in ids:
        out.append(f"rpgitem give {{player}} {spec}")
    return out


def batched(cmds, n=9, wait=0.6):
    steps = []
    for i in range(0, len(cmds), n):
        steps += [{"server": cmds[i:i + n]}, {"wait": wait}]
    return steps


def shot(label, park=True):
    s = [{"move": [8, 8]}] if park else []
    return s + [{"wait": 1.2}, {"screenshot": label}]


def head(gs):
    W, H = SIZES[gs]
    return {"size": f"{W}x{H}", "gui_scale": gs, "install_pack": "yes", "render_distance": 4, "lang": "ko_kr",
            "username": PLAYER}


def staging():
    x0, x1, z0, z1 = PX - 24, PX + 24, PZ - 12, PZ + 24
    # leftovers of a run that crashed before unstage() (mannequins, mobs) would stand in every later shot
    return [{"server": [f"forceload add {x0} {z0} {x1} {z1}", f"tp @e[type=mannequin,tag={TAG}] ~ -200 ~",
                        f"kill @e[tag={TAG}]", "rpgmob killall"]}, {"wait": 1},
            {"server": ["gamemode creative {player}", "gamerule spawn_mobs false", "gamerule advance_time false", "weather clear",
                        f"forceload add {x0} {z0} {x1} {z1}",
                        f"fill {x0} {PY - 1} {z0} {x1} {PY - 1} {z1} grass_block",
                        f"fill {x0} {PY} {z0} {x1} {PY + 10} {z1} air",
                        f"fill {x0} {PY - 2} {z0} {x1} {PY - 2} {z1} dirt",
                        f"tp {{player}} {PX}.5 {PY} {PZ}.5 0 10", "time set 6000",
                        "effect give {player} resistance infinite 255 true",
                        "effect give {player} saturation infinite 255 true", "clear {player}"]},
            {"wait": 4}, {"wait_world": 120}]


def unstage():
    x0, x1, z0, z1 = PX - 24, PX + 24, PZ - 12, PZ + 24
    return [{"server": ["rpgmob killall", f"kill @e[tag={TAG}]", "execute at {player} run kill @e[type=item,distance=..80]",
                        f"tp @e[type=mannequin,tag={TAG}] ~ -200 ~",
                        f"fill {x0} {PY - 2} {z0} {x1} {PY + 10} {z1} air",
                        f"forceload remove {x0} {z0} {x1} {z1}", "clear {player}",
                        "rpgclass setlevel {player} 1", "time set 6000", "gamerule advance_time true", "gamemode creative {player}"]},
            {"wait": 2}]


def common_start(gs):
    # a run that died out in a zone leaves the character dead there: press the death screen's respawn button
    # (GUI 320,172 at every size) - in the world that click is only a harmless swing
    return [{"wait_join": 300}, {"wait": 8}, {"server": ["gamemode creative {player}", "rpgmob killall"]},
            {"click": px(gs, 320, 172)}, {"wait": 3},
            {"server": ["gamemode creative {player}", "rpgclass setlevel {player} 60", "gamerule advance_time false",
                        "effect give {player} resistance infinite 255 true"]}, {"wait": 2}]


# ------------------------------------------------------------------------------------------------ world
def world(gs, zones=None, hub=True):
    """zones: subset of ZONES to tour (default all). worldb = the last three zones + hub + bestiary, for reruns after a
    client crash late in the tour."""
    zones = ZONES if zones is None else zones
    steps = common_start(gs)
    # creative: zone mobs ignore the player (plugin damage goes through resistance, the tour died in the mire)
    steps += [{"server": ["clear {player}", "gamemode creative {player}"]
               + give([f"greatsword_tundra {ILVL['tundra']} epic", "health_potion_dunes 5",
                       "mana_potion_dunes 3", "bow_belfry 92 legendary", "whip_fields 6 common"])}]
    steps += [{"key": "1"}]
    for npc, t, label, group, ws in zones:
        steps += [{"server": [f"time set {t}", "weather clear"]}]
        if ws:
            steps += [{"server": [f"spreadplayers {ws[0]} {ws[1]} 0 3 false {{player}}"]}, {"wait": 8},
                      {"wait_world": 90}]
        steps += [{"chat": f"/rpgnpc tp {npc}"}, {"wait": 5}, {"wait_world": 60}, "clear_chat", {"wait": 1.5},
                  {"screenshot": f"{label}_npc_{npc}"}]
        # look back over the terrain with the weapon in hand (HUD over the sky / ground)
        steps += [{"server": ["execute as {player} at @s run tp @s ~ ~ ~ ~180 -6"]}, {"wait": 3},
                  "clear_chat", {"screenshot": f"{label}_hud_terrain"}]
        if npc in ("popo", "norman", "gren"):
            steps += [{"server": [f"rpgclass castskill {{player}} earth_cleave"]}, {"wait": 0.6},
                      {"screenshot": f"{label}_hud_cast"}, {"wait": 2}]
        steps += [{"server": [f"rpgnpc talk {npc} {{player}}"]}, {"wait": 2.5}] + shot(f"{label}_dialogue_{npc}")
        steps += [mv(gs, *chest_slot(46)), {"wait": 1.2}, {"screenshot": f"{label}_dialogue_hover"},
                  {"key": "Escape"}, {"wait": 1.5}]
    # hub residents (skins, hats, nameplates) at noon
    steps += [{"server": ["time set 6000"]}]
    for npc in (HUB_NPCS if hub else ()):
        steps += [{"chat": f"/rpgnpc tp {npc}"}, {"wait": 4}, "clear_chat", {"wait": 1},
                  {"screenshot": f"hub_npc_{npc}"}]
    steps += [{"server": ["rpgnpc talk garon {player}"]}, {"wait": 2.5}] + shot("hub_dialogue_garon")
    steps += [{"key": "Escape"}, {"wait": 1.5}]
    # bestiary: each zone's ten mobs in a line on the staging platform, creative so they stay calm, then frozen
    steps += staging()
    groups = [g for _, _, _, g, _ in ZONES if g] + ["08_world_bosses"]
    for g in groups:
        ids = mobs_of(g)
        lvl = {"01": 6, "02": 18, "03": 32, "04": 46, "05": 62, "06": 78, "07": 92, "08": 100}[g[:2]]
        cmds = ["gamemode creative {player}", "rpgmob killall"]
        n = len(ids)
        sp = 2.6
        for i, mid in enumerate(ids):
            x = PX + 0.5 + (i - (n - 1) / 2) * sp
            z = PZ + 9.5 + (1.5 if i % 2 else 0)
            cmds += [f"tp {{player}} {x:.1f} {PY} {z:.1f} 180 0",
                     f"execute as {{player}} run rpgmob spawn {mid} {lvl}"]
        cmds += [f"tp {{player}} {PX}.5 {PY} {PZ - 4.5} 0 4"]
        steps += batched(cmds, 10, 0.4)
        steps += [{"server": ["execute at {player} run effect give @e[type=!player,distance=..40] slowness 120 255 true"]}, {"wait": 3},
                  "clear_chat", {"key": "F1"}, {"wait": 0.5}, {"screenshot": f"bestiary_{g}_wide"}, {"key": "F1"}]
        # close halves with nameplates
        for half, dx in (("left", -7), ("right", 7)):
            steps += [{"server": [f"tp {{player}} {PX + 0.5 + dx:.1f} {PY} {PZ + 2.5} 0 2"]}, {"wait": 2.5},
                      "clear_chat", {"screenshot": f"bestiary_{g}_{half}"}]
        steps += [{"server": ["rpgmob killall", "execute at {player} run kill @e[type=arrow,distance=..60]"]}, {"wait": 1.5}]
    steps += unstage()
    return steps


# ------------------------------------------------------------------------------------------------ items
def page_rows(rows_spec):
    """rows_spec: four lists of 9 give-specs; row 4 lands in the hotbar, rows 1-3 in the main inventory."""
    hotbar = rows_spec[3]
    main = rows_spec[0] + rows_spec[1] + rows_spec[2]
    return give(hotbar + main)


def weapon_row(band, fams):
    r = RARITY_BY_BAND[band]
    return [f"{f}_{band} {ILVL[band]} {r}" for f in fams]


def armor_row(band):
    r = RARITY_BY_BAND[band]
    lv = ILVL[band]
    return ([f"heavy_{s}_{band} {lv} {r}" for s in ("helmet", "chest", "legs", "boots")]
            + [f"light_{s}_{band} {lv} {r}" for s in ("helmet", "chest")]
            + [f"robe_{s}_{band} {lv} {r}" for s in ("helmet", "chest")] + [f"ring_{band} {lv} {r}"])


PAGES = {
    "mixed": [
        ["dawn_bell", "last_toll", "frozen_vow", "bellwarden_oath_chest", "windrunner_helmet", "prism_sage_weapon",
         "ashen_choir_legs", "amulet_belfry 92 legendary", "relic_tundra 46 rare"],
        ["heavy_helmet_resonant 105 mythic", "light_chest_dunes 32 rare", "robe_legs_mire 62 epic",
         "heavy_boots_fields 6 common", "ring_deep 78 epic", "gem_ruby_3", "gem_sapphire_7", "gem_diamond_10",
         "gem_emerald_5"],
        ["health_potion_belfry 5", "mana_potion_fields 3", "scroll_blessing 2", "reforge_stone_2 4",
         "bell_fragment 12", "frost_fang 7", "silver_ingot 8", "golden_carp_sashimi 2", "steel_fishing_rod"],
        ["greatsword_tundra 46 epic", "sword_shield_fields 6 common", "bow_dunes 32 rare", "staff_mire 62 uncommon",
         "bellhammer_belfry 92 legendary", "daggers_deep 78 epic", "tome_rustwood 18 rare", "whip_resonant 105 mythic",
         "war_fan_tundra 46 rare"],
    ],
    "weapons_a": [weapon_row(b, FAMILIES_A) for b in ("fields", "dunes", "mire", "belfry")],
    "weapons_b": [weapon_row(b, FAMILIES_A) for b in ("rustwood", "tundra", "deep", "resonant")],
    "weapons_c": [weapon_row(b, FAMILIES_B) for b in ("fields", "tundra", "deep", "resonant")],
    "legendary": [LEGENDARY[9:18],
                  [f"{s}_weapon" for s in SETS] + [f"{s}_helmet" for s in SETS] + ["resonant_quiver"],
                  [f"{s}_{p}" for s in SETS[:2] for p in ("chest", "legs")] + [f"{s}_chest" for s in SETS[2:]]
                  + ["prism_sage_boots", "ashen_choir_boots", "windrunner_boots"],
                  LEGENDARY[0:9]],
    # second hand pass: the other nine legendaries in the hotbar
    "legendary2": [[], [], [], LEGENDARY[9:18]],
    "armor_a": [armor_row(b) for b in ("fields", "dunes", "mire", "belfry")],
    "armor_b": [armor_row(b) for b in ("rustwood", "tundra", "deep", "resonant")],
    "misc": [
        [f"gem_{g}_{t}" for g in ("ruby", "topaz", "amethyst") for t in (1, 5, 10)],
        [f"health_potion_{b}" for b in BANDS[:4]] + [f"mana_potion_{b}" for b in BANDS[4:]] + ["resonant_drill"],
        ["wind_feather 4", "rust_bark 6", "glass_sand 9", "prism_shard 3", "silent_ice_core 2", "toad_gland 5",
         "void_tendril 3", "abyss_pearl", "belfry_oil 2"],
        [f"amulet_{b} {ILVL[b]} {RARITY_BY_BAND[b]}" for b in ("fields", "dunes", "mire")]
        + [f"relic_{b} {ILVL[b]} {RARITY_BY_BAND[b]}" for b in ("rustwood", "deep", "belfry")]
        + ["ox_tonic_3", "catfish_stew 3", "bell_metal_ingot 6"],
    ],
}
# tooltips to hover per page (inventory slot numbers: 0-8 hotbar, 9-35 main)
HOVER = {"mixed": [0, 1, 4, 7, 8, 9, 12, 13, 17, 19, 23, 27], "weapons_a": [4, 31], "weapons_b": [8, 26],
         "weapons_c": [0, 2], "legendary": [0, 9, 11, 18, 27], "armor_a": [0, 6, 35], "misc": [9, 18, 0, 3]}


def items(gs):
    steps = common_start(gs) + staging()
    steps += [{"server": ["gamemode survival {player}"]}, {"wait": 1}]
    for name, rows in PAGES.items():
        steps += [{"server": ["clear {player}"]}, {"wait": 0.5}] + batched(page_rows(rows), 9, 0.5)
        if name != "legendary2":
            steps += [{"wait": 1}, {"key": "e"}, {"wait": 2}] + shot(f"inv_{name}")
        else:
            steps += [{"wait": 1}, {"key": "e"}, {"wait": 2}]
        for n in HOVER.get(name, []):
            steps += [mv(gs, *inv_slot(n)), {"wait": 1.2}, {"screenshot": f"inv_{name}_tip{n}"}]
        steps += [{"key": "Escape"}, {"wait": 1}]
        if name in ("weapons_a", "weapons_c", "legendary", "legendary2"):
            # first person for each hotbar slot, third person front for a few
            for k in range(1, 10):
                steps += [{"key": str(k)}, {"wait": 1.3}, "clear_chat", {"screenshot": f"fp_{name}_{k}"}]
            steps += [{"key": "F5"}, {"wait": 0.6}, {"key": "F5"}, {"wait": 1}]
            for k in range(1, 10):
                steps += [{"key": str(k)}, {"wait": 1.3}, {"screenshot": f"tp_front_{name}_{k}"}]
            # F5 cycles first -> back -> front -> first: one press from the front view returns to first person
            steps += [{"key": "F5"}, {"wait": 0.8}, {"key": "1"}, {"wait": 1}]
    # ---- ground drops: drop one of each hotbar stack of the mixed page in front of the player
    steps += [{"server": ["clear {player}"]}, {"wait": 0.5}] + batched(page_rows(PAGES["mixed"]), 9, 0.5)
    steps += [{"look": [0, 30]}, {"wait": 1}]
    for k in range(1, 10):
        steps += [{"key": str(k)}, {"wait": 0.4}, {"key": "q"}, {"wait": 0.5},
                  {"server": [f"execute as {{player}} at @s run tp @s ~ ~ ~ {(k - 5) * 9} 30"]}, {"wait": 0.3}]
    steps += [{"look": [0, 45]}, {"wait": 3}, "clear_chat", {"screenshot": "ground_drops_hotbar"}]
    steps += [{"server": ["time set 18000"]}, {"wait": 2.5}, {"screenshot": "ground_drops_night"},
              {"server": ["time set 6000", "execute at {player} run kill @e[type=item,distance=..30]"]}, {"wait": 1}]
    steps += worn(gs)
    steps += unstage()
    return steps


def worn(gs):
    """Armour on bodies: the player in five sets (front / back / inventory doll), then a mannequin line."""
    steps = []
    # ---- armour worn by the player (third person front + back)
    wears = [("heavy_belfry", [f"heavy_{s}_belfry 92 legendary" for s in ("helmet", "chest", "legs", "boots")]),
             ("light_dunes", [f"light_{s}_dunes 32 rare" for s in ("helmet", "chest", "legs", "boots")]),
             ("robe_deep", [f"robe_{s}_deep 78 epic" for s in ("helmet", "chest", "legs", "boots")]),
             ("set_bellwarden", [f"bellwarden_oath_{s}" for s in ("helmet", "chest", "legs", "boots")]),
             ("set_prism_sage", [f"prism_sage_{s}" for s in ("helmet", "chest", "legs", "boots")])]
    dest = ["armor.head", "armor.chest", "armor.legs", "armor.feet"]
    steps += [{"server": [f"tp {{player}} {PX}.5 {PY} {PZ}.5 0 10"]}, {"wait": 1}]
    for label, specs in wears:
        # the plugin takes off armour the class may not wear (light / robe on a vanguard): switch class first.
        # armour above the wearer level is also taken off (EquipmentManager LEVEL check): max level for the shots
        # rpgitem give lands a tick later: give, wait, then move the pieces from the hotbar onto the body
        cls = {"heavy_belfry": "vanguard", "light_dunes": "seeker", "robe_deep": "arcanist",
               "set_bellwarden": "vanguard", "set_prism_sage": "arcanist"}[label]
        steps += [{"server": [f"rpgclass setclass {{player}} {cls}", "rpgclass setlevel {player} 100"]}, {"wait": 2}]
        steps += [{"server": ["execute at {player} run kill @e[type=item,distance=..30]", "clear {player}"] + give(specs)},
                  {"wait": 1.2},
                  {"server": [f"item replace entity {{player}} {d} from entity {{player}} hotbar.{i}" for i, d in enumerate(dest)]
                   + [f"item replace entity {{player}} hotbar.{i} with air" for i in range(4)]}, {"wait": 0.8}]
        cmds = give([{"heavy_belfry": "greatsword_belfry 92 legendary", "light_dunes": "daggers_dunes 32 rare",
                   "robe_deep": "staff_deep 78 epic", "set_bellwarden": "bellwarden_oath_weapon",
                   "set_prism_sage": "prism_sage_weapon"}[label]])
        steps += [{"server": cmds}, {"wait": 1}, {"key": "1"}, {"key": "F5"}, {"wait": 0.5}, {"key": "F5"},
                  {"wait": 1.5}, "clear_chat", {"screenshot": f"worn_{label}_front"},
                  {"key": "F5"}, {"wait": 0.5}, {"key": "F5"}, {"wait": 1.5},
                  {"screenshot": f"worn_{label}_back"}, {"key": "F5"}, {"wait": 0.5}, {"key": "F5"}, {"wait": 0.5}]
        steps += [{"key": "e"}, {"wait": 2}] + shot(f"worn_{label}_doll") + [{"key": "Escape"}, {"wait": 1}]
    steps += [{"server": ["rpgclass setclass {player} vanguard", "rpgclass setlevel {player} 60"]}, {"wait": 2}]
    # ---- mannequin line: every band x weight + the four sets, real plugin items copied onto the bodies
    lineup = [(f"heavy_{b}", [f"heavy_{s}_{b} {ILVL[b]} {RARITY_BY_BAND[b]}" for s in ("helmet", "chest", "legs", "boots")])
              for b in ("fields", "tundra", "belfry", "resonant")]
    lineup += [(f"light_{b}", [f"light_{s}_{b} {ILVL[b]} {RARITY_BY_BAND[b]}" for s in ("helmet", "chest", "legs", "boots")])
               for b in ("rustwood", "dunes", "deep")]
    lineup += [(f"robe_{b}", [f"robe_{s}_{b} {ILVL[b]} {RARITY_BY_BAND[b]}" for s in ("helmet", "chest", "legs", "boots")])
               for b in ("fields", "mire", "belfry")]
    lineup += [(f"set_{s}", [f"{s}_{p}" for p in ("helmet", "chest", "legs", "boots")]) for s in SETS]
    n = len(lineup)
    sp = 1.5
    cmds = ["gamemode creative {player}", f"tp {{player}} {PX}.5 {PY} {PZ - 6}.5 0 0"]
    for i, (label, specs) in enumerate(lineup):
        x = PX + 0.5 + (i - (n - 1) / 2) * sp
        cmds.append(f'summon mannequin {x:.2f} {PY} {PZ + 6.5} {{Tags:["{TAG}","{TAG}_{i}"],Rotation:[180f,0f],'
                    f'immovable:1b,hide_description:1b}}')
    steps += batched(cmds, 10, 0.4)
    for i, (label, specs) in enumerate(lineup):
        steps += [{"server": ["clear {player}"] + give(specs)}, {"wait": 1.0},
                  {"server": [f"item replace entity @e[type=mannequin,tag={TAG}_{i},limit=1] {d} from entity {{player}} hotbar.{j}"
                              for j, d in enumerate(dest)]}, {"wait": 0.4}]
    steps += [{"server": ["clear {player}", f"tp {{player}} {PX}.5 {PY} {PZ - 7}.5 0 3"]}, {"wait": 3}, {"key": "F1"},
              {"wait": 0.5}, {"screenshot": "mannequins_wide"}]
    for part in range(4):
        x = PX + 0.5 + (part * 5 + 2 - (n - 1) / 2) * sp
        steps += [{"server": [f"tp {{player}} {x:.2f} {PY} {PZ + 2.2} 0 6"]}, {"wait": 2.5},
                  {"screenshot": f"mannequins_close_{part}"}]
    steps += [{"server": [f"tp {{player}} {PX}.5 {PY} {PZ + 11.5} 180 3"]}, {"wait": 2.5},
              {"screenshot": "mannequins_back_wide"},
              {"server": ["time set 18000", f"tp {{player}} {PX}.5 {PY} {PZ - 7}.5 0 3"]}, {"wait": 2.5},
              {"screenshot": "mannequins_night"}, {"key": "F1"}]
    return steps


# ------------------------------------------------------------------------------------------------ menus
MENU_CMDS = [
    ("skills", "/skills"), ("talents", "/talents"), ("spec", "/spec"), ("equipment", "/rpgitem equipment {player}"),
    ("quest", "/quest"), ("constellation", "/constellation"), ("codex", "/codex"), ("achievements", "/achievements"),
    ("titles", "/titles"), ("reputation", "/reputation"), ("season", "/season"), ("professions", "/professions"),
    ("forge", "/forge"), ("gems", "/gems"), ("reforge", "/reforge"), ("salvage", "/salvage"),
    ("party", "/party"), ("guild", "/guild"), ("friend", "/friend"), ("rift", "/rift"), ("hud", "/hud"),
    ("mail", "/mail"), ("bank", "/bank"), ("market", "/market"),
]
SHOPS = ["apothecary", "forge_supplier", "outfitter", "quartermaster", "rift_trader"]
SCREENS = ["dialogue", "dialogue_short", "dialogue_end", "choice", "confirm", "danger", "input", "input_full"]
# slots to hover in every chest menu: a top-left content slot, the centre, bottom nav back / help
MENU_HOVER = [10, 22, 45, 49]


def menus(gs):
    steps = common_start(gs)
    # inside the harbour (safe town) so bank / market open; carry a few real items for forge / salvage
    steps += [{"server": ["clear {player}", "gamemode adventure {player}", "time set 6000",
                          "rpgeco set {player} gold 125000", "rpgeco set {player} shard 340"]
              + give(["greatsword_belfry 92 legendary", "ring_deep 78 epic", "gem_ruby_5 3", "reforge_stone_2 4",
                      "scroll_protection 2", "bow_dunes 32 rare", "health_potion_mire 5"])},
              {"chat": "/rpgnpc tp cecil"}, {"wait": 6}, {"wait_world": 90}]
    for label, cmd in MENU_CMDS:
        steps += ["clear_chat", {"chat": cmd}, {"wait": 2.5}] + shot(f"menu_{label}")
        for n in MENU_HOVER:
            steps += [mv(gs, *chest_slot(n)), {"wait": 1.1}, {"screenshot": f"menu_{label}_tip{n}"}]
        steps += [{"key": "Escape"}, {"wait": 1.2}, "clear_chat"]
    for s in SHOPS:
        steps += [{"server": [f"rpgeco shop {s} {{player}}"]}, {"wait": 2.5}] + shot(f"shop_{s}")
        for n in (10, 12):
            steps += [mv(gs, *chest_slot(n)), {"wait": 1.1}, {"screenshot": f"shop_{s}_tip{n}"}]
        steps += [{"key": "Escape"}, {"wait": 1.2}]
    for k in SCREENS:
        steps += [{"server": [f"rpgscreen {k} {{player}}"]}, {"wait": 2.5}] + shot(f"screen_{k}")
        steps += [mv(gs, *chest_slot(48)), {"wait": 1.1}, {"screenshot": f"screen_{k}_hover"},
                  {"key": "Escape"}, {"wait": 1.2}]
    # vanilla screens next to them: survival inventory with plugin items, pause menu
    steps += [{"key": "e"}, {"wait": 2}] + shot("vanilla_inventory") + [{"key": "Escape"}, {"wait": 1},
                                                                        {"key": "Escape"}, {"wait": 2}]
    steps += shot("vanilla_pause") + [{"key": "Escape"}, {"wait": 1}]
    steps += [{"server": ["clear {player}", "rpgclass setlevel {player} 1", "gamemode creative {player}"]}, {"wait": 1}]
    return steps


# ------------------------------------------------------------------------------------------ progression
PROG_SETUP = [
    "rpgprog paragon {player} 8",
    "rpgprog achievement grant {player} combat_first_hunt", "rpgprog achievement grant {player} combat_kill_ledger 2",
    "rpgprog achievement grant {player} combat_big_bones 1", "rpgprog achievement grant {player} combat_boss_hunt 3",
    "rpgprog achievement grant {player} explore_ground 3", "rpgprog achievement grant {player} explore_sights 1",
    "rpgprog achievement grant {player} econ_earned 2", "rpgprog achievement grant {player} social_party",
    "rpgprog achievement grant {player} rift_cleared 1",
    "rpgprog codex lore {player} lore_first_toll", "rpgprog codex lore {player} lore_lumen_lighthouse",
    "rpgprog codex lore {player} lore_iron_oak", "rpgprog title grant {player} t_ten_thousand",
    "rpgprog title grant {player} t_big_game", "rpgprog reputation set {player} bellwardens 2600",
    "rpgprog reputation set {player} glass_consortium 700", "rpgprog season points {player} 1400",
]


def prog(gs):
    """Progression menus with real progress: constellation nodes, codex tabs, achievements, titles,
    reputation and season rails (docs/modules/progression.md 7)."""
    steps = common_start(gs)
    steps += [{"server": ["clear {player}", "gamemode adventure {player}", "time set 6000"]},
              {"chat": "/rpgnpc tp cecil"}, {"wait": 6}, {"wait_world": 90}]
    steps += batched(PROG_SETUP, n=6, wait=1.0) + [{"wait": 2}, "clear_chat"]

    def tip(label, slots):
        out = []
        for n in slots:
            out += [mv(gs, *chest_slot(n)), {"wait": 1.0}, {"screenshot": f"{label}_tip{n}"}]
        return out

    def click(n):
        return [{"click": px(gs, *chest_slot(n))}, {"wait": 1.6}]

    steps += [{"chat": "/constellation"}, {"wait": 2.5}] + shot("constellation") + tip("constellation", (22, 13, 31, 49))
    steps += [{"key": "Escape"}, {"wait": 1.2}, "clear_chat"]
    steps += [{"chat": "/codex"}, {"wait": 2.5}] + shot("codex_monsters") + tip("codex_monsters", (2, 0))
    for n, name in ((9, "items"), (18, "places"), (27, "lore")):
        steps += click(n) + shot(f"codex_{name}") + tip(f"codex_{name}", (2,))
    steps += [{"key": "Escape"}, {"wait": 1.2}, "clear_chat"]
    steps += [{"chat": "/achievements"}, {"wait": 2.5}] + shot("ach_combat") + tip("ach_combat", (2, 3, 4))
    for n, name in ((9, "tab2"), (18, "tab3"), (46, "next_group")):
        steps += click(n) + shot(f"ach_{name}")
    steps += click(47) + shot("titles") + tip("titles", (2, 3, 0))
    steps += [{"key": "Escape"}, {"wait": 1.2}, "clear_chat"]
    steps += [{"chat": "/reputation"}, {"wait": 2.5}] + shot("reputation") + tip("reputation", (1, 10, 11, 19))
    steps += [{"key": "Escape"}, {"wait": 1.2}, "clear_chat"]
    steps += [{"chat": "/season"}, {"wait": 2.5}] + shot("season") + tip("season", (4, 9, 19, 28, 37))
    steps += [{"key": "Escape"}, {"wait": 1.2}]
    steps += [{"server": ["clear {player}", "rpgclass setlevel {player} 1", "gamemode creative {player}"]}, {"wait": 1}]
    return steps


def main():
    for part, fn in (("world", world), ("worldb", lambda gs: world(gs, zones=ZONES[-3:])), ("bestiary", lambda gs: world(gs, zones=[], hub=False)), ("items", items), ("worn", lambda gs: common_start(gs) + staging() + worn(gs) + unstage()),
                     ("menus", menus), ("prog", prog)):
        for gs in (2, 3):
            doc = {"name": f"art_final/{part}_g{gs}", "client": head(gs), "server": {"op": True}, "steps": fn(gs)}
            path = HERE / f"art_final_{part}_g{gs}.yml"
            path.write_text("# GENERATED by tools/client/scripts/gen_art_final.py - final cohesion review.\n"
                            + yaml.safe_dump(doc, sort_keys=False, allow_unicode=True, width=240), encoding="utf-8")
            print(path.relative_to(ROOT), len(doc["steps"]), "steps")


if __name__ == "__main__":
    main()
