#!/usr/bin/env python3
"""Generates the in-game QA scripts of the "vanilla-rest" reskin (docs/ART.md §16):

    python3 tools/client/scripts/gen_vanilla_rest.py
    python3 tools/client/session.py --script tools/client/scripts/vanilla_rest_1280x720_g2.yml

Captures, in the real 26.4 client with the current pack (lang ko_kr, account ResonaArtQA):
  * every workstation screen: anvil (item + renamed), smithing (template + sword + ingot -> result and the
    armour-stand preview), grindstone (enchanted sword), enchanting (sword + lapis -> three offers), brewing
    (brewing in progress), beacon (on a one-tier iron pyramid), villager trades, loom (banner + dye + pattern),
    stonecutter (stone -> recipe list), cartography table
  * creative inventory: items tab, search tab, inventory tab (tabs top and bottom)
  * recipe book beside the survival inventory and the crafting table
  * advancements window, options screen and the video settings list (menu backgrounds, separators)
  * the HUD with the XP level number over the notched XP bar
The scene is a temporary platform at x/z 3300 (removed at the end; the world is shared with tools/test-server.sh).
Output: resourcepack/build/screens/vanilla_rest/<W>x<H>_g<S>/NN_<label>.png
"""
from __future__ import annotations

import math
from pathlib import Path

import yaml

OUT = Path(__file__).resolve().parent
QA_PLAYER = "ResonaArtQA"
PX, PY, PZ = 3300, 100, 3300
FL = f"forceload add {PX - 20} {PZ - 20} {PX + 20} {PZ + 20}"
FL_RM = f"forceload remove {PX - 20} {PZ - 20} {PX + 20} {PZ + 20}"
AT = "execute at {player} run "

# player inventory (container.N): items clicked into the station slots
INV = {
    9: "iron_sword",
    10: "diamond_sword",
    11: "netherite_upgrade_smithing_template",
    12: "netherite_ingot",
    13: "lapis_lazuli 16",
    14: "golden_sword",
    15: 'iron_sword[enchantments={"minecraft:sharpness":2,"minecraft:unbreaking":1}]',
    16: "stone 16",
    17: "white_banner",
    18: "red_dye 4",
    19: "golden_apple 3",
    20: "book 5",
}
HOTBAR = ["iron_sword", "bow", "golden_apple 3", "torch 32", "bread 12", "compass", "map", "lantern 4", "shield"]


def gui_size(w, h, s):
    return math.ceil(w / s), math.ceil(h / s)


class Cfg:
    def __init__(self, w, h, s):
        self.w, self.h, self.s = w, h, s
        self.gw, self.gh = gui_size(w, h, s)

    def px(self, gx, gy):
        return {"button": "left", "x": int(gx * self.s + self.s // 2), "y": int(gy * self.s + self.s // 2)}

    def origin(self, iw, ih):
        return (self.gw - iw) // 2, (self.gh - ih) // 2


def inv_slot(cfg: Cfg, n, iw=176, ih=166, inv_x=8, inv_y=84):
    """GUI point at the centre of player inventory slot container.n (9..35) in a container screen."""
    l, t = cfg.origin(iw, ih)
    k = n - 9
    return l + inv_x + 18 * (k % 9) + 8, t + inv_y + 18 * (k // 9) + 8


def move_item(cfg, n, sx, sy, iw=176, ih=166, inv_x=8, inv_y=84):
    """Click inventory slot n, then the station slot whose item position is (sx, sy)."""
    l, t = cfg.origin(iw, ih)
    a = inv_slot(cfg, n, iw, ih, inv_x, inv_y)
    return [{"click": cfg.px(*a)}, {"wait": 0.6}, {"click": cfg.px(l + sx + 8, t + sy + 8)}, {"wait": 0.8}]


def mv(cfg, gx, gy):
    d = cfg.px(gx, gy)
    return {"move": [d["x"], d["y"]]}


def open_block(label_steps, look=(0, 29)):
    return [{"look": list(look)}, {"wait": 1}, "clear_chat", {"click": "right"}, {"wait": 2}] + label_steps


def place(block, extra=()):
    return {"server": [AT + "setblock ~ ~ ~2 air", AT + f"setblock ~ ~ ~2 {block}"] + list(extra)}


def shot(label):
    return [{"move": [8, 8]}, {"wait": 1}, {"screenshot": label}]


def build(cfg: Cfg):
    W, H, S = cfg.w, cfg.h, cfg.s
    name = f"vanilla_rest/{W}x{H}_g{S}"
    gw, gh = cfg.gw, cfg.gh
    # move the character onto the platform at once (an earlier session may have logged it out somewhere unsafe),
    # then press "Respawn" in case it is dead (DeathScreen button at gw/2-100, gh/4+72)
    steps = [{"wait_join": 300},
             {"server": [FL, f"fill {PX - 2} {PY} {PZ - 2} {PX + 2} {PY} {PZ + 2} smooth_stone",
                         f"tp {{player}} {PX}.5 {PY + 1} {PZ}.5 0 20",
                         "effect give {player} resistance infinite 255 true"]},
             {"wait": 6}, {"click": cfg.px(gw // 2, gh // 4 + 82)}, {"wait": 3}]
    if (W, H, S) == (1280, 720, 2):
        # a character-less account is parked in the character-select menu: create a 뱅가드 in slot I
        # (click points of the select / class / confirm screens at GUI 640x360, layout of 2026-12-17).
        # With an existing character the account attaches on join and these clicks only swing at air.
        for x, y in ((533, 227), (533, 191), (641, 371), (569, 371)):
            steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
        steps += [{"wait": 6}, {"screenshot": "character_ready"}]
    steps += [
             {"server": ["gamerule spawn_mobs false", "weather clear", "time set noon", FL,
                         f"fill {PX - 12} {PY} {PZ - 12} {PX + 12} {PY} {PZ + 12} smooth_stone",
                         f"fill {PX - 12} {PY + 1} {PZ - 12} {PX + 12} {PY + 6} {PZ + 12} air",
                         f"tp {{player}} {PX}.5 {PY + 1} {PZ}.5 0 20",
                         "gamemode adventure {player}", "effect give {player} resistance infinite 255 true",
                         "effect give {player} saturation infinite 255 true",
                         "clear {player}", "xp set {player} 37 levels", "xp set {player} 40 points",
                         "recipe give {player} *",
                         "advancement grant {player} until minecraft:story/enchant_item",
                         "kill @e[type=item,distance=..60]",
                         f"kill @e[type=villager,x={PX},y={PY},z={PZ},distance=..20]"]
              + [f"item replace entity {{player}} hotbar.{i} with {it}" for i, it in enumerate(HOTBAR)]
              + [f"item replace entity {{player}} container.{n} with {it}" for n, it in INV.items()]},
             {"wait": 4}, {"look": [0, 20]}, {"wait_world": 180}]

    # ---- HUD: XP level number over the notched bar
    steps += ["clear_chat", {"wait": 1}, {"screenshot": "hud_xp_level"}]

    # ---- anvil: empty, then the iron sword renamed (cost line)
    steps += [place("anvil[facing=west]")] + open_block(shot("anvil_empty"))
    steps += move_item(cfg, 9, 27, 47) + [{"type": " +1"}, {"wait": 1}] + shot("anvil_rename")
    steps += [{"key": "Escape"}, {"wait": 1}]

    # ---- smithing: template + diamond sword + netherite ingot
    steps += [place("smithing_table")] + open_block(shot("smithing_empty"))
    steps += move_item(cfg, 11, 8, 48) + move_item(cfg, 10, 26, 48) + move_item(cfg, 12, 44, 48)
    steps += shot("smithing_result") + [{"key": "Escape"}, {"wait": 1}]

    # ---- grindstone: enchanted sword -> disenchant result
    steps += [place("grindstone[face=floor,facing=north]")] + open_block([])
    steps += move_item(cfg, 15, 49, 19) + shot("grindstone_result") + [{"key": "Escape"}, {"wait": 1}]

    # ---- enchanting: two bookshelves for higher offers, sword + lapis
    steps += [place("enchanting_table", [AT + "setblock ~-2 ~ ~3 bookshelf", AT + "setblock ~2 ~ ~3 bookshelf",
                                         AT + "setblock ~-2 ~1 ~3 bookshelf", AT + "setblock ~2 ~1 ~3 bookshelf"])]
    steps += open_block(shot("enchanting_empty"))
    steps += move_item(cfg, 14, 15, 47) + move_item(cfg, 13, 35, 47) + shot("enchanting_offers")
    l, t = cfg.origin(176, 166)
    steps += [mv(cfg, l + 60 + 54, t + 14 + 19 + 9), {"wait": 1.2},
              {"screenshot": "enchanting_hover"}, {"key": "Escape"}, {"wait": 1},
              {"server": [AT + f"setblock ~{dx} ~{dy} ~3 air" for dx in (-2, 2) for dy in (0, 1)]}]

    # ---- brewing stand, brewing in progress
    steps += [place("brewing_stand", [
        AT + 'item replace block ~ ~ ~2 container.0 with potion[potion_contents={potion:"minecraft:water"}]',
        AT + 'item replace block ~ ~ ~2 container.1 with potion[potion_contents={potion:"minecraft:water"}]',
        AT + 'item replace block ~ ~ ~2 container.2 with potion[potion_contents={potion:"minecraft:water"}]',
        AT + "item replace block ~ ~ ~2 container.3 with nether_wart 4",
        AT + "item replace block ~ ~ ~2 container.4 with blaze_powder 6"]), {"wait": 3}]
    steps += open_block(shot("brewing"))
    steps += [{"wait": 4}] + shot("brewing_later") + [{"key": "Escape"}, {"wait": 1}]

    # ---- beacon on a one-tier iron pyramid (beacon refreshes every 80 ticks)
    steps += [{"server": [AT + "fill ~-1 ~-1 ~1 ~1 ~-1 ~3 iron_block", AT + "setblock ~ ~ ~2 beacon"]}, {"wait": 6}]
    steps += open_block(shot("beacon"))
    bl, bt = cfg.origin(230, 219)
    steps += [mv(cfg, bl + 53 + 11, bt + 22 + 11), {"wait": 1.2},
              {"screenshot": "beacon_hover"}, {"key": "Escape"}, {"wait": 1},
              {"server": [AT + "setblock ~ ~ ~2 air", AT + "fill ~-1 ~-1 ~1 ~1 ~-1 ~3 smooth_stone"]}]

    # ---- villager trades
    offers = ('{Recipes:[{buy:{id:"minecraft:emerald",count:5},sell:{id:"minecraft:iron_sword",count:1},maxUses:12,xp:5},'
              '{buy:{id:"minecraft:emerald",count:9},buyB:{id:"minecraft:iron_ingot",count:3},sell:{id:"minecraft:shield",count:1},maxUses:12,xp:10},'
              '{buy:{id:"minecraft:coal",count:15},sell:{id:"minecraft:emerald",count:1},maxUses:16,uses:16,xp:2},'
              '{buy:{id:"minecraft:emerald",count:12},sell:{id:"minecraft:bell",count:1},maxUses:4,xp:15}]}')
    steps += [{"server": [AT + "setblock ~ ~ ~2 air",
                          AT + 'summon villager ~ ~ ~2 {NoAI:1b,Invulnerable:1b,Silent:1b,Rotation:[180f,0f],'
                               'VillagerData:{profession:"minecraft:weaponsmith",level:3,type:"minecraft:plains"},'
                               'Xp:80,Offers:' + offers + '}',
                          "item replace entity {player} container.21 with emerald 32"]}, {"wait": 2}]
    steps += open_block(shot("merchant"), look=(0, 5))
    ml, mt = cfg.origin(276, 166)
    steps += [{"click": cfg.px(ml + 5 + 44, mt + 18 + 10)}, {"wait": 1}] + shot("merchant_selected")
    steps += [{"key": "Escape"}, {"wait": 1},
              {"server": [f"kill @e[type=villager,x={PX},y={PY},z={PZ},distance=..20]"]}]

    # ---- loom: banner + dye, first pattern selected
    steps += [place("loom[facing=north]")] + open_block([])
    steps += move_item(cfg, 17, 13, 26) + move_item(cfg, 18, 33, 26)
    l, t = cfg.origin(176, 166)
    steps += [{"click": cfg.px(l + 60 + 14 + 7, t + 13 + 7)}, {"wait": 1}] + shot("loom")
    steps += [{"key": "Escape"}, {"wait": 1}]

    # ---- stonecutter: stone -> recipe list, one recipe selected
    steps += [place("stonecutter[facing=north]")] + open_block([])
    steps += move_item(cfg, 16, 20, 33)
    steps += [{"click": cfg.px(l + 52 + 16 + 8, t + 15 + 9)}, {"wait": 1}] + shot("stonecutter")
    steps += [{"key": "Escape"}, {"wait": 1}]

    # ---- cartography table (empty)
    steps += [place("cartography_table")] + open_block(shot("cartography")) + [{"key": "Escape"}, {"wait": 1}]
    steps += [{"server": [AT + "setblock ~ ~ ~2 air"]}]

    # ---- recipe book: survival inventory, then the crafting table
    il, it = cfg.origin(176, 166)
    shift = 77 if gw >= 379 else 0
    steps += ["clear_chat", {"key": "e"}, {"wait": 2}, {"click": cfg.px(il + 104 + 10, it + 61 + 9)}, {"wait": 1.5}]
    steps += shot("recipe_book_inventory")
    book_l = (gw - 147) // 2 - 86 if shift else il
    steps += [mv(cfg, book_l + 11 + 12, it + 31 + 12), {"wait": 1.2}, {"screenshot": "recipe_book_hover"}]
    steps += [{"click": cfg.px(il + shift + 104 + 10, it + 61 + 9)}, {"wait": 1}, {"key": "Escape"}, {"wait": 1}]
    steps += [place("crafting_table")] + open_block([])
    steps += [{"click": cfg.px(il + 5 + 10, it + 34 + 9)}, {"wait": 1.5}] + shot("recipe_book_crafting")
    steps += [{"click": cfg.px(il + shift + 5 + 10, it + 34 + 9)}, {"wait": 1}, {"key": "Escape"}, {"wait": 1},
              {"server": [AT + "setblock ~ ~ ~2 air"]}]

    # ---- advancements (pause menu button "발전 과제") and options / video settings
    steps += ["clear_chat", {"key": "Escape"}, {"wait": 2}, {"click": cfg.px(gw // 2 - 53, gh // 4 + 42)}, {"wait": 2}]
    steps += shot("advancements")
    steps += [mv(cfg, gw // 2 - 60, gh // 2), {"wait": 1.2},
              {"screenshot": "advancements_hover"}]
    steps += [{"key": "Escape"}, {"wait": 1.5}, {"click": cfg.px(gw // 2 - 53, gh // 4 + 90)}, {"wait": 2}]
    steps += shot("options")
    # options grid (2 x 5 buttons of 150x20, cells 158x24) sits 30 px under the 61 px header (measured in game)
    gx = (gw - 316) // 2
    gy = 61 + 30
    steps += [{"click": cfg.px(gx + 4 + 75, gy + 24 + 10)}, {"wait": 2}] + shot("options_video")
    steps += [{"key": "Escape"}, {"wait": 1}, {"key": "Escape"}, {"wait": 1}, {"key": "Escape"}, {"wait": 1}]

    # ---- creative inventory: items tab, search tab, inventory tab
    cl, ct = cfg.origin(195, 136)
    steps += [{"server": ["gamemode creative {player}"]}, {"wait": 2}, "clear_chat", {"key": "e"}, {"wait": 2}]
    steps += [{"click": cfg.px(cl + 13, ct - 28 + 14)}, {"wait": 1}] + shot("creative_items")
    steps += [{"click": cfg.px(cl + 169 + 13, ct - 28 + 14)}, {"wait": 1}] + shot("creative_search")
    steps += [{"click": cfg.px(cl + 169 + 13, ct + 132 + 16)}, {"wait": 1}] + shot("creative_inventory")
    steps += [mv(cfg, cl + 27 + 13, ct + 132 + 16), {"wait": 1.2},
              {"screenshot": "creative_tab_hover"}]
    steps += [{"key": "Escape"}, {"wait": 1}]

    # ---- cleanup (shared world)
    steps += [{"server": [f"fill {PX - 12} {PY} {PZ - 12} {PX + 12} {PY + 6} {PZ + 12} air",
                          "gamemode adventure {player}", "clear {player}", "effect clear {player}",
                          "xp set {player} 0 levels", "xp set {player} 0 points",
                          "kill @e[type=item,distance=..60]",
                          "gamerule spawn_mobs true", "time set noon",
                          "execute in minecraft:overworld run spreadplayers 0 0 0 1 false {player}", FL_RM]}]
    return name, {"name": name,
                  "client": {"size": f"{W}x{H}", "gui_scale": S, "install_pack": "yes", "render_distance": 4,
                             "lang": "ko_kr", "username": QA_PLAYER},
                  "server": {"op": True}, "steps": steps}


CONFIGS = [(1280, 720, 2), (1280, 720, 3)]


def main():
    for w, h, s in CONFIGS:
        name, doc = build(Cfg(w, h, s))
        path = OUT / f"vanilla_rest_{w}x{h}_g{s}.yml"
        text = ("# generated by tools/client/scripts/gen_vanilla_rest.py (vanilla-rest reskin: stations, creative,\n"
                "# recipe book, advancements, options, XP level). Do not edit by hand.\n")
        text += yaml.safe_dump(doc, allow_unicode=True, sort_keys=False, width=100000)
        path.write_text(text, encoding="utf-8")
        print(f"wrote {path.name} ({len(doc['steps'])} steps)")


if __name__ == "__main__":
    main()
