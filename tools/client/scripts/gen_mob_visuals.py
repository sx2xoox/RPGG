#!/usr/bin/env python3
"""Generates the real-client QA scripts for batch mob-visuals (docs/ART.md "몬스터 비주얼 배치").

    python3 tools/client/scripts/gen_mob_visuals.py
    sed "s/ResonaMVQA/ResonaMV$RANDOM/" tools/client/scripts/mob_visuals_g2.yml > /tmp/mv.yml
    python3 tools/client/session.py --script /tmp/mv.yml --deploy-plugin

Steps: inventory icons + tooltips, first / third person, ground drops and item frames (vanilla carriers with
item_model, like the plugin's EquipSpec), a NoAI vanilla lineup of every equipped mob body (exact carrier,
armor, dye and scale from content/mobs), floating projectile billboards (ItemDisplay 0.6x, CENTER, brightness
15 - Projectiles.display), then live /rpgmob spawns per zone (survival so illagers raise their weapons and casters
fire their orbs, nameplate rank badges), champion and world-boss badges. Results:
resourcepack/build/screens/mob_visuals/g<S>/.
"""
from __future__ import annotations

import json
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]

PX, PY, PZ = 6600, 100, 6500
SIZES = {2: (1280, 720), 3: (1920, 1080)}
CREATE = {2: [(533, 227), (533, 191), (641, 371), (569, 371)], 3: [(800, 341), (800, 287), (962, 557), (854, 557)]}

ITEMS = [  # (model, carrier, display name)
    ("bandit_dagger", "iron_sword", "들판 도적의 단검"),
    ("bandit_cleaver", "iron_axe", "도적 두목의 고기칼 도끼"),
    ("bran_cleaver", "iron_axe", "브란의 식칼"),
    ("thrown_knife", "snowball", "투척 나이프"),
    ("rust_greataxe", "iron_axe", "녹슨 벌목 대도끼"),
    ("glass_bow", "bow", "유리 활"),
    ("hushed_blade", "iron_sword", "무음 기사의 장검"),
    ("hushed_greatsword", "diamond_sword", "무음 대장의 대검"),
    ("orvin_blade", "netherite_sword", "오르빈의 검"),
    ("bell_clapper", "iron_shovel", "종추 곤봉"),
    ("ash_harpoon", "iron_sword", "잿빛 작살"),
    ("hush_axe", "iron_axe", "교단 전투 도끼"),
    ("executioner_axe", "golden_axe", "처형인의 반달 도끼"),
    ("hush_halberd", "netherite_axe", "교단 미늘창"),
    ("orb_lightning", "snowball", "번개 구체"),
    ("orb_prism", "snowball", "프리즘 구체"),
    ("orb_frost", "snowball", "서리 구체"),
    ("orb_fire", "snowball", "불 구체"),
    ("orb_void", "snowball", "공허 구체"),
]


def stack_arg(model, carrier, name):
    return f'minecraft:{carrier}[minecraft:item_model="resona:mob/{model}",minecraft:item_name="{name}"]'


def nbt_item(carrier, model=None, dye=None):
    comps = []
    if model:
        comps.append(f'"minecraft:item_model":"resona:mob/{model}"')
    if dye:
        comps.append(f'"minecraft:dyed_color":{int(dye.lstrip("#"), 16)}')
    c = ",components:{" + ",".join(comps) + "}" if comps else ""
    return f'{{id:"minecraft:{carrier}",count:1{c}}}'


# NoAI lineup: mobs whose bodies show the held item while idle (zombies, skeletons, drowned, piglin brutes).
# (label, entity, scale, equipment {slot: (carrier, model, dye)}) - copied from content/mobs/*.yml.
LINEUP = [
    ("logger_foreman", "zombie", 1.3, {"mainhand": ("iron_axe", "rust_greataxe"), "chest": ("iron_chestplate",),
                                       "head": ("leather_helmet", None, "#3f2a18")}),
    ("dune_sniper", "skeleton", 1.0, {"mainhand": ("bow", "glass_bow"), "head": ("leather_helmet", None, "#d8c08a")}),
    ("hushed_knight", "skeleton", 1.0, {"mainhand": ("iron_sword", "hushed_blade"), "head": ("iron_helmet",),
                                        "chest": ("iron_chestplate",), "legs": ("iron_leggings",)}),
    ("hushed_captain", "skeleton", 1.25, {"mainhand": ("diamond_sword", "hushed_greatsword"),
                                          "head": ("diamond_helmet",), "chest": ("iron_chestplate",),
                                          "legs": ("iron_leggings",), "feet": ("iron_boots",)}),
    ("silent_king_orvin", "skeleton", 1.9, {"mainhand": ("netherite_sword", "orvin_blade"),
                                            "head": ("netherite_helmet",), "chest": ("netherite_chestplate",),
                                            "legs": ("iron_leggings",), "feet": ("iron_boots",)}),
    ("ash_bellringer", "zombie", 1.0, {"mainhand": ("iron_shovel", "bell_clapper"),
                                       "chest": ("leather_chestplate", None, "#4a4440"),
                                       "head": ("leather_helmet", None, "#2e2a27")}),
    ("mire_hunter", "drowned", 1.3, {"mainhand": ("iron_sword", "ash_harpoon")}),
    ("hush_executioner", "piglin_brute", 1.15, {"mainhand": ("golden_axe", "executioner_axe")}),
    ("hush_vanguard", "piglin_brute", 1.35, {"mainhand": ("netherite_axe", "hush_halberd"),
                                             "head": ("netherite_helmet",)}),
]
ORBS = ["thrown_knife", "orb_lightning", "orb_prism", "orb_frost", "orb_fire", "orb_void"]

# Live spawns per group: (mob id, level, rank or None, dx, dz) relative to (PX, PZ + 9). Levels are kept low on
# purpose: the QA character is level 1 and a zone-level belfry pack kills it inside the aggro window (round 1 did);
# the level only changes the number on the nameplate, not the look.
LIVE = {
    "fields": [("field_bandit", 6, None, -3, 0), ("bandit_captain", 8, None, -1, 1),
               ("bandit_king_bran", 10, None, 1, 2), ("field_bandit_archer", 6, None, 3, 0)],
    "belfry": [("hush_zealot", 4, None, -3, 0), ("hush_executioner", 5, None, -1, 1),
               ("hush_vanguard", 5, None, 1, 1), ("hush_crossbowman", 4, None, 3, 0)],
    "casters": [("reed_wisp", 4, None, -4, 2), ("frozen_chorister", 5, None, -1, 3),
                ("mire_witch", 5, None, 2, 3), ("bell_ember", 5, None, 4, 2)],
    "rustwood": [("rusted_logger", 4, None, -3, 0), ("logger_foreman", 5, None, -1, 1),
                 ("rust_sentry", 4, None, 1, 1), ("scrap_colossus", 5, None, 3, 2)],
    "dunes": [("dune_ghoul", 4, None, -3, 0), ("dune_sniper", 4, None, -1, 1),
              ("sand_breeze", 4, None, 1, 2), ("mirror_queen_isera", 6, None, 3, 4)],
    "tundra": [("hushed_knight", 4, None, -3, 0), ("hushed_captain", 5, None, -1, 1),
               ("frostbitten_pilgrim", 4, None, 1, 0), ("silent_king_orvin", 6, None, 3, 4)],
    "mire": [("ash_bellringer", 4, None, -3, 0), ("mire_hunter", 5, None, -1, 1),
             ("mire_witch", 4, None, 1, 2), ("bog_matron_hessa", 6, None, 3, 4)],
    "deep": [("entranced_miner", 4, None, -3, 0), ("abyss_archer", 4, None, -1, 1),
             ("abyss_priest", 4, None, 1, 2), ("abyss_hierarch", 5, None, 3, 3)],
    "ranks": [("rust_golem", 6, "champion", -3, 1), ("herald_of_silence", 8, None, 2, 4)],
}


def summon(label, entity, scale, eq, x, z, extra=""):
    parts = [f'Tags:["mv_qa"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]']
    if entity == "piglin_brute":
        parts.append("IsImmuneToZombification:1b")
    if scale != 1.0:
        parts.append(f'attributes:[{{id:"minecraft:scale",base:{scale}}}]')
    e = []
    for slot, spec in eq.items():
        carrier, model, dye = (list(spec) + [None, None])[:3]
        e.append(f"{slot}:{nbt_item(carrier, model, dye)}")
    parts.append("equipment:{" + ",".join(e) + "}")
    parts.append(f'CustomName:"{label}",CustomNameVisible:0b')
    return f"summon {entity} {x:.1f} {PY} {z:.1f} {{{','.join(parts)}{extra}}}"


def orb_display(model, x, y, z):
    return (f"summon item_display {x:.2f} {y:.2f} {z:.2f} {{Tags:[\"mv_qa\"],billboard:\"center\","
            f"brightness:{{sky:15,block:15}},item:{nbt_item('snowball', model)},"
            f"transformation:{{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
            f"translation:[0f,0f,0f],scale:[0.6f,0.6f,0.6f]}}}}")


def badge_display(x, y, z):
    """Nameplate mock for the badge the content never assigns by default (icon.mob.enraged) + all ranks."""
    g = json.loads((ROOT / "plugin" / "src" / "main" / "resources" / "glyphs.json").read_text())["glyphs"]
    lines = []
    for gid, text in (("icon.mob.rank_elite", " Lv.11 정예"), ("icon.mob.rank_champion", " Lv.24 용사"),
                      ("icon.mob.rank_boss", " Lv.12 보스"), ("icon.mob.rank_world_boss", " Lv.60 월드 보스"),
                      ("icon.mob.enraged", " Lv.38 격노")):
        ch = g[gid]["char"]
        lines.append(f'{{text:"{ch}",font:"resona:icons",color:"white",shadow_color:0}}')
        lines.append(f'{{text:"{text}\\n",color:"#ede6d6"}}')
    return (f"summon text_display {x:.2f} {y:.2f} {z:.2f} {{Tags:[\"mv_qa\"],billboard:\"center\","
            f"background:0,see_through:0b,text:[\"\",{','.join(lines)}]}}")


def script(gs):
    W, H = SIZES[gs]
    platform = f"fill {PX - 12} {PY - 1} {PZ - 4} {PX + 12} {PY - 1} {PZ + 16} grass_block"
    steps = [{"wait_join": 300}, {"wait": 8}]
    for x, y in CREATE[gs]:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait_log": {"source": "server", "pattern": "Character|캐릭터|loaded|selected", "timeout": 20,
                            "required": False}}, {"wait": 4}]
    steps += [
        {"server": ["gamemode spectator {player}", "gamerule spawn_mobs false",
                    f"forceload add {PX - 12} {PZ - 4} {PX + 12} {PZ + 16}", platform,
                    f"fill {PX - 12} {PY} {PZ - 4} {PX + 12} {PY + 8} {PZ + 16} air",
                    f"spawnpoint {{player}} {PX} {PY} {PZ}", f"tp {{player}} {PX} {PY} {PZ} 0 10"]},
        {"wait": 4},
        {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 10", "time set noon", "weather clear",
                    "effect give {player} night_vision 9999 0 true", "rpgmob killall"]},
        {"wait_world": 180},
        {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 10", "gamemode creative {player}", "clear {player}"]},
        {"wait": 2},
    ]
    # ---- inventory, tooltips, hand poses
    cmds = []
    for i, (m, c, n) in enumerate(ITEMS):
        dest = f"hotbar.{i}" if i < 9 else f"inventory.{i - 9}"
        cmds.append(f"item replace entity {{player}} {dest} with {stack_arg(m, c, n)}")
    for i in range(0, len(cmds), 10):
        steps += [{"server": cmds[i:i + 10]}, {"wait": 1}]
    steps += [{"server": ["gamemode survival {player}", "effect give {player} resistance 9999 4 true",
                          "effect give {player} regeneration 9999 4 true"]}, {"wait": 2}]
    for k in ("3", "6", "9"):
        steps += [{"key": k}, {"wait": 1.5}, {"screenshot": f"fp_slot{k}"}]
    steps += [{"key": "F5"}, {"wait": 1.5}, {"key": "F5"}, {"wait": 1.5}, {"screenshot": "tp_front_slot9"},
              {"key": "F5"}, {"wait": 1}]
    steps += [{"key": "e"}, {"wait": 2}, {"move": [8, 8]}, {"screenshot": "inventory"}]
    left, top = (W / gs - 176) / 2, (H / gs - 166) / 2
    for i in (2, 5, 8, 13, 18):
        if i < 9:
            x, y = left + 8 + 18 * i + 8, top + 142 + 8
        else:
            j = i - 9
            x, y = left + 8 + 18 * (j % 9) + 8, top + 84 + 18 * (j // 9) + 8
        steps += [{"move": [int(x * gs), int(y * gs)]}, {"wait": 1}, {"screenshot": f"tooltip_{ITEMS[i][0]}"}]
    steps += [{"key": "Escape"}, {"wait": 1}, {"server": ["gamemode creative {player}"]}]
    # ---- ground + frames
    cmds = [f"tp {{player}} {PX} {PY} {PZ} 0 10", f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} stone"]
    for i, (m, c, n) in enumerate(ITEMS[:10]):
        x = PX + 0.5 + (i - 4.5) * 0.8
        cmds.append(f"summon item {x:.2f} {PY} {PZ + 2.2} {{Tags:[\"mv_qa\"],PickupDelay:32767,Age:-32768,"
                    f"Item:{nbt_item(c, m)}}}")
    for i, (m, c, n) in enumerate(ITEMS[10:]):
        cmds.append(f"summon item_frame {PX - 4 + (i % 9)} {PY + 1} {PZ + 4} "
                    f"{{Tags:[\"mv_qa\"],Facing:2b,Fixed:1b,Item:{nbt_item(c, m)}}}")
    steps += [{"server": cmds}, {"server": [f"tp {{player}} {PX} {PY} {PZ} 0 35"]}, {"wait": 3},
              {"screenshot": "ground"}, {"server": [f"tp {{player}} {PX} {PY} {PZ + 1} 0 5"]}, {"wait": 2},
              {"screenshot": "frames"},
              {"server": ["kill @e[tag=mv_qa]", f"fill {PX - 6} {PY} {PZ + 5} {PX + 6} {PY + 3} {PZ + 5} air",
                          "clear {player}"]}, {"wait": 1}]
    # ---- NoAI lineup + projectile billboards + badge plate
    cmds = []
    n = len(LINEUP)
    for i, (label, ent, sc, eq) in enumerate(LINEUP):
        cmds.append(summon(label, ent, sc, eq, PX + 0.5 + (i - (n - 1) / 2) * 2.2, PZ + 7.5))
    for i, m in enumerate(ORBS):
        cmds.append(orb_display(m, PX + 0.5 + (i - 2.5) * 1.1, PY + 2.6, PZ + 4.5))
    cmds.append(badge_display(PX + 0.5, PY + 4.2, PZ + 4.5))
    for i in range(0, len(cmds), 6):
        steps += [{"server": cmds[i:i + 6]}, {"wait": 1}]
    steps += [{"server": [f"tp {{player}} {PX + 0.5} {PY} {PZ - 2} 0 5"]}, {"wait": 3}, {"key": "F1"},
              {"screenshot": "lineup_wide"}]
    for i in range(0, n, 3):
        x = PX + 0.5 + (i + 1 - (n - 1) / 2) * 2.2
        steps += [{"server": [f"tp {{player}} {x:.1f} {PY} {PZ + 3.2} 0 8"]}, {"wait": 2.5},
                  {"screenshot": f"lineup_close_{i // 3}"}]
    steps += [{"server": [f"tp {{player}} {PX + 0.5} {PY + 1.5} {PZ + 2.2} 0 -4"]}, {"wait": 2.5},
              {"screenshot": "orbs_close"},
              {"server": [f"tp {{player}} {PX + 0.5} {PY + 1} {PZ + 0.5} 0 -12"]}, {"wait": 2.5},
              {"screenshot": "badges_plate"}, {"key": "F1"},
              {"server": ["kill @e[tag=mv_qa]"]}, {"wait": 2}]
    # ---- live spawns (real nameplates, weapons raised, orbs in flight). An invisible barrier wall 4.5 blocks in
    # front of the camera stops the melee rush at portrait distance (round 1 had every aggro shot filled by one
    # face); casters keep their range and their orbs fizzle on the wall in view. Mobs stand 3 blocks apart so the
    # nameplates do not overlap.
    steps += [{"server": [f"fill {PX - 10} {PY} {PZ + 3} {PX + 10} {PY + 4} {PZ + 3} barrier"]}, {"wait": 1}]
    for group, mobs in LIVE.items():
        cmds = []
        for mid, lvl, rank, dx, dz in mobs:
            x, z = PX + dx * 1.5 + 0.5, PZ + 9 + dz + 0.5
            cmds.append(f"tp {{player}} {x} {PY} {z} 0 90")
            cmds.append(f"execute as {{player}} run rpgmob spawn {mid} {lvl}" + (f" {rank}" if rank else ""))
        steps += [{"server": ["gamemode creative {player}"] + cmds}, {"wait": 1},
                  {"server": [f"tp {{player}} {PX + 0.5} {PY} {PZ - 1.5} 0 6"]}, {"wait": 3},
                  {"screenshot": f"live_{group}_idle"},
                  {"server": ["gamemode survival {player}", "effect give {player} instant_health 1 4 true",
                              "effect give {player} resistance 30 4 true"]},
                  {"wait": 1.5}, {"screenshot": f"live_{group}_aggro"}, {"wait": 1.5},
                  {"screenshot": f"live_{group}_aggro2"},
                  {"server": ["gamemode creative {player}", "rpgmob killall", "kill @e[type=arrow]"]}, {"wait": 2}]
    steps += [{"server": ["gamemode creative {player}", "rpgmob killall", "kill @e[tag=mv_qa]",
                          f"fill {PX - 12} {PY - 1} {PZ - 4} {PX + 12} {PY + 8} {PZ + 16} air",
                          f"forceload remove {PX - 12} {PZ - 4} {PX + 12} {PZ + 16}"]}, {"wait": 1}]
    return {
        "name": f"mob_visuals/g{gs}",
        "client": {"size": f"{W}x{H}", "gui_scale": gs, "install_pack": "yes", "render_distance": 4,
                   "lang": "ko_kr", "username": "ResonaMVQA"},
        "server": {"op": True},
        "steps": steps,
    }


def main():
    for gs in (2, 3):
        path = HERE / f"mob_visuals_g{gs}.yml"
        head = ("# GENERATED by tools/client/scripts/gen_mob_visuals.py - mob-visuals in-game QA. Run with a fresh\n"
                "# account (sed the username) and --deploy-plugin so PackModels sees the mob/* models.\n")
        path.write_text(head + yaml.safe_dump(script(gs), sort_keys=False, allow_unicode=True, width=240),
                        encoding="utf-8")
        print(path.relative_to(ROOT))


if __name__ == "__main__":
    main()
