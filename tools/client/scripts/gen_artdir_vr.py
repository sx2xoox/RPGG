#!/usr/bin/env python3
"""Art-director recheck of the "vanilla-rest" reskin (docs/ART.md §16, critique pass):

    python3 tools/client/scripts/gen_artdir_vr.py
    python3 tools/client/session.py --script tools/client/scripts/artdir_vr_1280x720_g2.yml

Captures what the first QA pass did not: the pause menu (in-world veil + icon buttons), the options screen
veil over a noon sky, a vanilla Dialog screen (menu background + widgets), the social-interactions popup
background, the anvil repair-cost line (one- and two-digit), the cartography title plate, plus the XP level.
Reuses the platform / character set-up of gen_vanilla_rest.py.
Output: resourcepack/build/screens/artdir_vr/<W>x<H>_g<S>/NN_<label>.png
"""
from __future__ import annotations

import json
from pathlib import Path

import yaml

from gen_vanilla_rest import AT, FL, FL_RM, HOTBAR, INV, PX, PY, PZ, QA_PLAYER, Cfg, move_item, open_block, place, shot  # noqa: F401

OUT = Path(__file__).resolve().parent

DIALOG = {
    "type": "minecraft:multi_action",
    "title": "종지기 브론",
    "body": [{"type": "minecraft:plain_message", "width": 300,
              "contents": "종이 금 간 뒤로 마을 밖이 시끄러워졌어. 갈대숲 쪽에 뭐가 있는지 좀 봐 줄 수 있겠나?"}],
    "actions": [{"label": "알겠어요, 다녀올게요."}, {"label": "보상은 뭔가요?"}, {"label": "지금은 바빠요."}],
    "columns": 1,
}


def build(cfg: Cfg):
    W, H, S = cfg.w, cfg.h, cfg.s
    name = f"artdir_vr/{W}x{H}_g{S}"
    gw, gh = cfg.gw, cfg.gh
    steps = [{"wait_join": 300},
             {"server": [FL, f"fill {PX - 2} {PY} {PZ - 2} {PX + 2} {PY} {PZ + 2} smooth_stone",
                         f"tp {{player}} {PX}.5 {PY + 1} {PZ}.5 0 20",
                         "effect give {player} resistance infinite 255 true"]},
             {"wait": 6}, {"click": cfg.px(gw // 2, gh // 4 + 82)}, {"wait": 3},
             {"server": ["gamerule spawn_mobs false", "weather clear", "time set noon", FL,
                         f"fill {PX - 12} {PY} {PZ - 12} {PX + 12} {PY} {PZ + 12} smooth_stone",
                         f"fill {PX - 12} {PY + 1} {PZ - 12} {PX + 12} {PY + 6} {PZ + 12} air",
                         f"tp {{player}} {PX}.5 {PY + 1} {PZ}.5 0 20",
                         "gamemode adventure {player}", "effect give {player} resistance infinite 255 true",
                         "effect give {player} saturation infinite 255 true",
                         "clear {player}", "xp set {player} 37 levels",
                         "kill @e[type=item,distance=..60]"]
              + [f"item replace entity {{player}} hotbar.{i} with {it}" for i, it in enumerate(HOTBAR)]
              + [f"item replace entity {{player}} container.{n} with {it}" for n, it in INV.items()]},
             {"wait": 4}, {"look": [0, -10]}, {"wait_world": 180}]

    # ---- pause menu over a noon sky (veil + icon buttons), then hover the "other players" icon
    steps += ["clear_chat", {"key": "Escape"}, {"wait": 2}] + shot("pause_menu")
    icon_y = gh // 4 + 66
    steps += [{"move": [cfg.px(gw // 2 - 12, icon_y)["x"], cfg.px(gw // 2 - 12, icon_y)["y"]]}, {"wait": 1.2},
              {"screenshot": "pause_icon_hover"}]
    # social interactions screen (popup background)
    steps += [{"click": cfg.px(gw // 2 - 12, icon_y)}, {"wait": 2}] + shot("social_interactions")
    steps += [{"key": "Escape"}, {"wait": 1.5}]
    # options over the sky
    steps += [{"click": cfg.px(gw // 2 - 53, gh // 4 + 90)}, {"wait": 2}] + shot("options")
    steps += [{"key": "Escape"}, {"wait": 1}, {"key": "Escape"}, {"wait": 1}]

    # ---- vanilla Dialog screen (multi-action NPC-style dialog)
    steps += [{"server": ["dialog show {player} " + json.dumps(DIALOG, ensure_ascii=False)]}, {"wait": 2.5}]
    steps += shot("dialog")
    steps += [{"move": [cfg.px(gw // 2, gh // 2)["x"], cfg.px(gw // 2, gh // 2)["y"]]}, {"wait": 1},
              {"screenshot": "dialog_hover"}, {"key": "Escape"}, {"wait": 1.5}]

    # ---- anvil: rename (1-level cost), then an enchanted sword + a second one (two-digit-ish cost)
    steps += [{"look": [0, 20]}, {"wait": 1}]
    steps += [place("anvil[facing=west]")] + open_block([])
    steps += move_item(cfg, 9, 27, 47) + [{"type": " +1"}, {"wait": 1}] + shot("anvil_rename")
    steps += [{"key": "Escape"}, {"wait": 1}]
    steps += [{"server": ["clear {player}", "xp set {player} 37 levels",
                          'item replace entity {player} container.9 with diamond_sword[enchantments={"minecraft:sharpness":5,'
                          '"minecraft:unbreaking":3,"minecraft:looting":3,"minecraft:fire_aspect":2},repair_cost=31]',
                          'item replace entity {player} container.10 with enchanted_book[stored_enchantments={"minecraft:mending":1,'
                          '"minecraft:sweeping_edge":3}]']}, {"wait": 1}]
    steps += [place("anvil[facing=west]")] + open_block([])
    steps += move_item(cfg, 9, 27, 47) + move_item(cfg, 10, 76, 47) + shot("anvil_expensive")
    steps += [{"key": "Escape"}, {"wait": 1}]

    # ---- cartography title plate
    steps += [place("cartography_table")] + open_block(shot("cartography")) + [{"key": "Escape"}, {"wait": 1}]
    steps += [{"server": [AT + "setblock ~ ~ ~2 air"]}]

    # ---- emblem fixes: smithing (hot ingot), stonecutter (saw), loom (rule), beacon (tier towers)
    steps += [place("smithing_table")] + open_block(shot("smithing")) + [{"key": "Escape"}, {"wait": 1}]
    steps += [place("stonecutter[facing=north]")] + open_block(shot("stonecutter")) + [{"key": "Escape"}, {"wait": 1}]
    steps += [place("loom[facing=north]")] + open_block(shot("loom")) + [{"key": "Escape"}, {"wait": 1}]
    steps += [{"server": [AT + "fill ~-1 ~-1 ~1 ~1 ~-1 ~3 iron_block", AT + "setblock ~ ~ ~2 beacon"]}, {"wait": 6}]
    steps += open_block(shot("beacon")) + [{"key": "Escape"}, {"wait": 1},
              {"server": [AT + "setblock ~ ~ ~2 air", AT + "fill ~-1 ~-1 ~1 ~1 ~-1 ~3 smooth_stone"]}]

    # ---- HUD (XP level number)
    steps += ["clear_chat", {"wait": 1}, {"screenshot": "hud_xp_level"}]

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
        path = OUT / f"artdir_vr_{w}x{h}_g{s}.yml"
        text = ("# generated by tools/client/scripts/gen_artdir_vr.py (vanilla-rest art-director recheck).\n"
                "# Do not edit by hand.\n")
        text += yaml.safe_dump(doc, allow_unicode=True, sort_keys=False, width=100000)
        path.write_text(text, encoding="utf-8")
        print(f"wrote {path.name} ({len(doc['steps'])} steps)")


if __name__ == "__main__":
    main()
