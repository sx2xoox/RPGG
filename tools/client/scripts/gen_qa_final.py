#!/usr/bin/env python3
"""Generates the in-game visual QA scripts (tools/client/scripts/qa_final_<W>x<H>_g<S>.yml).

    python3 tools/client/scripts/gen_qa_final.py            # writes all four configs
    python3 tools/client/session.py --script tools/client/scripts/qa_final_1280x720_g2.yml

Each script captures, in the real 26.4 client with the current resource pack:
  * HUD over bright sand (noon + midnight) and inside a dark deepslate cave. The plugin HUD module is not
    live yet, so the HUD lines are the hud_preview mock scenes sent with vanilla commands (action bar +
    two WHITE/PROGRESS boss bars), exactly as tools/client/hud_glyph_script.py does.
  * the survival inventory (vanilla screen, retextured) and a vanilla single/double chest,
  * plugin menu backgrounds in a double chest with the exact Menu.title composition (mock), plus the real
    plugin equipment menu (/rpgitem equipment),
  * item tooltips: every tooltip_style on a /give item with item_model + tooltip_style components, and a
    real plugin item (/rpgitem give).

The scene is built on a temporary platform far from spawn (x/z 3000) and removed at the end; mob spawning
is paused for the session and restored (the world is shared with tools/test-server.sh).
Output: resourcepack/build/screens/qa_final/<config>/NN_<label>.png
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

import yaml

REPO = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(REPO / "tools/pack"))
sys.path.insert(0, str(REPO / "tools/client"))

import hud_glyph_script as HG  # noqa: E402
import hud_preview as HP  # noqa: E402
from gen import menus  # noqa: E402
from rpack.palette import Palette  # noqa: E402

G = json.load(open(REPO / "plugin/src/main/resources/glyphs.json"))["glyphs"]
PAL = Palette(REPO / "resourcepack/palette.yml")
OUT = REPO / "tools/client/scripts"
# Dedicated QA account. The plugin parks character-less players in the character-select menu (limbo), so this
# account needs one character, created once with tools/client/scripts/qa_art_character.yml (clicks through the
# creation dialogs at 1280x720 GUI 2; re-check the click points if the dialogs change).
QA_PLAYER = "ResonaArtQA"

PX, PY, PZ = 3000, 100, 3000          # sand platform (floor y = PY)
CX, CY, CZ = 3100, 90, 3100           # cave box
FL = f"forceload add {PX - 40} {PZ - 40} {CX + 20} {CZ + 20}"
FL_RM = f"forceload remove {PX - 40} {PZ - 40} {CX + 20} {CZ + 20}"


def hexc(ref):
    return "#%02x%02x%02x" % PAL.rgb(ref)


def esc(s: str) -> str:
    return "".join(c if 32 <= ord(c) < 127 else f"\\u{ord(c):04x}" for c in s)


def gui_size(w, h, s):
    return math.ceil(w / s), math.ceil(h / s)


# ------------------------------------------------------------------------------------------- HUD lines
CTX = HP.build.run(check=True)


def hud_cmds(kind):
    cmds, bar = [], None
    for line_top, items in HG.capture(CTX, kind, HP.STATES[kind]):
        comp = HG.line_component([i for i in items if i[0] != "icon"])
        if line_top == HP.HGT - 72:
            bar = f"title {{player}} actionbar {comp}"
        elif line_top == 3:
            cmds.append(f"bossbar set resona:qa1 name {comp}")
        elif line_top == 22:
            cmds.append(f"bossbar set resona:qa2 name {comp}")
    if not any("qa2" in c for c in cmds):
        cmds.append('bossbar set resona:qa2 name ""')
    return cmds + [bar]


HUD_SETUP = ["bossbar remove resona:qa1", "bossbar remove resona:qa2",
             'bossbar add resona:qa1 ""', 'bossbar add resona:qa2 ""',
             "bossbar set resona:qa1 color white", "bossbar set resona:qa2 color white",
             "bossbar set resona:qa1 style progress", "bossbar set resona:qa2 style progress",
             "bossbar set resona:qa1 players {player}", "bossbar set resona:qa2 players {player}"]
HUD_CLEAR = ["bossbar remove resona:qa1", "bossbar remove resona:qa2", "title {player} clear"]


# ------------------------------------------------------------------------------------------- items
def lore(lines):
    return "[" + ",".join("{text:\"%s\",color:\"%s\",italic:false}" % (esc(t), hexc(c)) for t, c in lines) + "]"


def styled(model, style, name, lines):
    return ("paper[item_model=\"resona:%s\",tooltip_style=\"resona:%s\",item_name={text:\"%s\",color:\"%s\"},lore=%s]"
            % (model, style, esc(name), hexc(f"{style}.2"), lore(lines)))


TOOLTIP_ITEMS = [   # (slot, item) - inventory main rows (9..35) so the tooltip opens over the GUI
    ("common", styled("gui/rarity/common", "common", "낡은 종지기의 열쇠",
                      [("일반 재료", "ui.2"), ("", "ui.2"), ("종탑 지하실 문을 연다.", "ui.2")])),
    ("uncommon", styled("gui/rarity/uncommon", "uncommon", "들판 순찰대 투구",
                        [("고급 투구 · 아이템 레벨 12", "ui.2"), ("", "ui.2"), ("+48 방어", "ui.3"), ("+12 체력", "cyan.4")])),
    ("rare", styled("gui/rarity/rare", "rare", "녹슨 숲 장궁",
                    [("희귀 활 · 아이템 레벨 24", "ui.2"), ("", "ui.2"), ("88 - 112 무기 피해", "ui.3"),
                     ("+6.2% 치명타 확률", "cyan.4"), ("+14 민첩", "cyan.4")])),
    ("epic", styled("gui/rarity/epic", "epic", "서리강철 대검",
                    [("영웅 대검 · 아이템 레벨 50", "ui.2"), ("", "ui.2"), ("541 - 689 무기 피해", "ui.3"),
                     ("+8.1% 물리 피해", "cyan.4"), ("+4.6% 재사용 대기 감소", "cyan.4")])),
    ("legendary", styled("gui/rarity/legendary", "legendary", "첫 새벽의 울림",
                         [("전설 지팡이 · 아이템 레벨 130", "ui.2"), ("", "ui.2"), ("+22% 공명 피해", "cyan.4"),
                          ("종이 울릴 때마다 공명력을 되찾는다.", "legendary.2")])),
    ("mythic", styled("gui/rarity/mythic", "mythic", "적막왕의 인장",
                      [("신화 반지 · 아이템 레벨 160", "ui.2"), ("", "ui.2"), ("+12% 모든 피해", "cyan.4"),
                       ("+9% 치명타 피해", "cyan.4")])),
    ("set", styled("gui/rarity/set", "set", "종지기 맹세 흉갑",
                   [("세트 흉갑 · 아이템 레벨 60", "ui.2"), ("", "ui.2"), ("종지기의 맹세 (2/5)", "set.2"),
                    ("(2) +10% 방어", "set.2"), ("(4) 피격 시 울림 방벽", "ui.1")])),
]
HOTBAR = ["iron_sword", "bow", "golden_apple 3", "torch 32", "bread 12",
          'paper[item_model="resona:gui/feature/journal"]', "compass", "map", "lantern 4"]


def inv_slot_screen(cfg, col, row, hotbar=False):
    """Screen pixel at the centre of a survival-inventory slot."""
    W, H, S = cfg
    gw, gh = gui_size(W, H, S)
    left, top = (gw - 176) // 2, (gh - 166) // 2
    y = 142 if hotbar else 84 + 18 * row
    return ((left + 8 + 18 * col + 8) * S, (top + y + 8) * S)


def chest_slot_screen(cfg, rows, i):
    W, H, S = cfg
    gw, gh = gui_size(W, H, S)
    left, top = (gw - 176) // 2, (gh - (114 + 18 * rows)) // 2
    return ((left + 8 + 18 * (i % 9) + 8) * S, (top + 18 + 18 * (i // 9) + 8) * S)


# ------------------------------------------------------------------------------------------- chests
def title(name, text):
    g = G["menu.bg." + name]
    parts = [{"text": ""}, {"text": HG.space(-8), "font": "resona:space"},
             {"text": g["char"], "font": "resona:menu", "color": "white", "shadow_color": 0},
             {"text": HG.space(-g["width"] + 8), "font": "resona:space"},
             {"text": text, "color": "white"}]
    return "[" + ",".join("{" + ",".join(f'{k}:"{esc(v)}"' if isinstance(v, str) else f"{k}:{v}"
                                         for k, v in p.items()) + "}" for p in parts) + "]"


BUTTON_NAMES = {"gui/feature/character": "캐릭터", "gui/feature/equipment": "장비", "gui/feature/skills": "스킬",
                "gui/feature/talents": "특성", "gui/back": "뒤로", "gui/info": "도움말", "gui/arrow_next": "다음 쪽",
                "gui/arrow_prev": "이전 쪽", "gui/feature/settings": "설정"}
ITEMS = ["diamond", "golden_apple", "iron_sword", "bow", "emerald", "book", "amethyst_shard", "bread"]


def chest_block_cmds(rows, custom=None):
    cmds = ["execute at {player} run setblock ~ ~ ~2 air", "execute at {player} run setblock ~1 ~ ~2 air"]
    nm = "{CustomName:%s}" % custom if custom else ""
    if rows == 6:
        cmds += [f"execute at {{player}} run setblock ~ ~ ~2 chest[facing=north,type=left]{nm}",
                 f"execute at {{player}} run setblock ~1 ~ ~2 chest[facing=north,type=right]{nm}"]
    else:
        cmds += [f"execute at {{player}} run setblock ~ ~ ~2 chest[facing=north]{nm}"]
    return cmds


def slot_cmd(rows, i, item):
    if rows == 6:
        blk, s = ("~1 ~ ~2", i) if i < 27 else ("~ ~ ~2", i - 27)
    else:
        blk, s = "~ ~ ~2", i
    return f"execute at {{player}} run item replace block {blk} container.{s} with {item}"


def open_chest(label, hover=None):
    st = [{"look": [0, 29]}, {"wait": 1}, "clear_chat", {"click": "right"}, {"wait": 2}, {"move": [8, 8]},
          {"wait": 1}, {"screenshot": label}]
    if hover:
        st += [{"move": list(hover)}, {"wait": 1.5}, {"screenshot": label + "_hover"}]
    return st + [{"key": "Escape"}, {"wait": 1}]


def menu_mock(name, cfg, hover_slot=None):
    spec = menus.LAYOUTS[name]
    rows = spec["rows"]
    cmds = chest_block_cmds(rows, title(name, spec["mock_title"]))
    for i, v in spec["slots"].items():
        model = v.split(":", 1)[1] if v.startswith("button:") else None
        if model:
            label = BUTTON_NAMES.get(model, model.rsplit("/", 1)[-1].replace("_", " "))
            item = ('paper[item_model="resona:%s",tooltip_style="resona:common",item_name={text:"%s",color:"%s"},'
                    'lore=[{text:"%s",color:"%s",italic:false}]]'
                    % (model, esc(label), hexc("gold.4"), esc("클릭하여 열기"), hexc("ui.2")))
        else:
            item = ITEMS[i % len(ITEMS)]
        cmds.append(slot_cmd(rows, i, item))
    hover = chest_slot_screen(cfg, rows, hover_slot) if hover_slot is not None else None
    return [{"server": cmds}] + open_chest(f"menu_{name}", hover)


# ------------------------------------------------------------------------------------------- script
def build(cfg, full=True):
    W, H, S = cfg
    name = f"qa_final/{W}x{H}_g{S}"
    gw0, gh0 = gui_size(W, H, S)
    # if the QA character was left dead by an earlier session, press "Respawn" (DeathScreen: 200x20 at
    # gw/2-100, gh/4+72); while alive the click only swings at air
    steps = [{"wait_join": 300}, {"wait": 3},
             {"click": {"button": "left", "x": (gw0 // 2) * S, "y": (gh0 // 4 + 82) * S}}, {"wait": 3},
             {"server": ["gamerule spawn_mobs false", "weather clear", "time set noon", FL,
                         f"fill {PX - 30} {PY} {PZ - 30} {PX + 30} {PY} {PZ + 30} sand",
                         f"fill {PX - 30} {PY - 1} {PZ - 30} {PX + 30} {PY - 1} {PZ + 30} sandstone",
                         f"fill {CX - 10} {CY} {CZ - 10} {CX + 10} {CY + 8} {CZ + 10} deepslate hollow",
                         f"fill {CX - 9} {CY + 1} {CZ - 9} {CX + 9} {CY + 1} {CZ + 9} tuff",
                         f"setblock {CX + 6} {CY + 2} {CZ + 7} cobbled_deepslate",
                         f"setblock {CX - 5} {CY + 2} {CZ + 8} lantern",
                         f"tp {{player}} {PX}.5 {PY + 1} {PZ}.5 0 20",
                         "gamemode adventure {player}", "effect give {player} resistance infinite 255 true",
                         "effect give {player} saturation infinite 255 true",
                         "clear {player}", "xp set {player} 37 levels", "xp set {player} 40 points",
                         "kill @e[type=item,distance=..60]"]
              + [f"item replace entity {{player}} hotbar.{i} with {it}" for i, it in enumerate(HOTBAR)]
              + [f"item replace entity {{player}} container.{9 + k} with {it}" for k, (_, it) in enumerate(TOOLTIP_ITEMS)]
              + HUD_SETUP},
             {"wait": 4},
             {"look": [0, 20]},
             {"wait_world": 180}]
    # ---- HUD over sand (noon / midnight), then cave. The action bar fades out after ~2 s, so it is re-sent
    # right before every capture (the HUD module re-sends it continuously).
    def hud_scene(kind, label, pre=(), settle=1.5):
        cmds = hud_cmds(kind)
        return [{"server": list(pre) + cmds}, {"wait": settle}, {"server": cmds[-1]}, {"wait": 0.3}, "clear_chat",
                {"wait": 0.3}, {"screenshot": label}]
    steps += hud_scene("fields", "hud_sand_day")
    steps += hud_scene("snow", "hud_sand_night", pre=["time set midnight"], settle=3)
    steps += hud_scene("cave", "hud_cave", pre=[f"tp {{player}} {CX}.5 {CY + 2} {CZ}.5 20 10"], settle=5)
    steps += [{"server": HUD_CLEAR + ["time set noon", f"tp {{player}} {PX}.5 {PY + 1} {PZ}.5 0 20"]}, {"wait": 4}]
    # ---- inventory + tooltips
    steps += ["clear_chat", {"key": "e"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 1}, {"screenshot": "inventory"}]
    tips = TOOLTIP_ITEMS if full else TOOLTIP_ITEMS[3:5]
    for k, (style, _) in enumerate(TOOLTIP_ITEMS):
        if (style, _) not in tips:
            continue
        x, y = inv_slot_screen(cfg, k % 9, k // 9)
        steps += [{"move": [x, y]}, {"wait": 1.2}, {"screenshot": f"tooltip_{style}"}]
    x, y = inv_slot_screen(cfg, 0, 0, hotbar=True)
    steps += [{"move": [x, y]}, {"wait": 1.2}, {"screenshot": "tooltip_vanilla_item"}]
    steps += [{"key": "Escape"}, {"wait": 1}]
    if full:
        # real plugin item tooltip
        # weapon/armour item models are not in the pack yet (item art pending): the plugin item keeps its real
        # tooltip but gets a vanilla stand-in model so the capture shows the tooltip, not a missing texture
        steps += [{"server": ["rpgitem give {player} greatsword_tundra 50 epic",
                              'item modify entity {player} container.16 {type:"minecraft:set_components",'
                              'components:{"minecraft:item_model":"minecraft:iron_sword"}}']}, {"wait": 1}, "clear_chat",
                  {"key": "e"}, {"wait": 2}]
        x, y = inv_slot_screen(cfg, 7, 0)
        steps += [{"move": [x, y]}, {"wait": 1.5}, {"screenshot": "tooltip_plugin_item"}, {"key": "Escape"}, {"wait": 1}]
    # ---- vanilla chests (retextured generic_54)
    steps += [{"server": chest_block_cmds(3) + [slot_cmd(3, 0, "diamond 5"), slot_cmd(3, 13, "golden_apple 2"),
                                                slot_cmd(3, 26, "book")]}] + open_chest("chest_vanilla")
    steps += [{"server": chest_block_cmds(6) + [slot_cmd(6, 0, "diamond 5"), slot_cmd(6, 40, "golden_apple 2"),
                                                slot_cmd(6, 53, "book")]}] + open_chest("chest_vanilla_double")
    # ---- vanilla crafting table + burning furnace
    steps += [{"server": ["execute at {player} run setblock ~ ~ ~2 air", "execute at {player} run setblock ~1 ~ ~2 air",
                          "execute at {player} run setblock ~ ~ ~2 crafting_table"]}] + open_chest("crafting_table")
    steps += [{"server": ["execute at {player} run setblock ~ ~ ~2 furnace[facing=north]",
                          "execute at {player} run item replace block ~ ~ ~2 container.0 with raw_iron 16",
                          "execute at {player} run item replace block ~ ~ ~2 container.1 with coal 8"]},
              {"wait": 4}] + open_chest("furnace_burning")
    if full:
        # ---- the other retextured vanilla containers (shulker box, hopper, dispenser, blast furnace)
        for blk, label in [("shulker_box[facing=up]", "shulker_box"), ("hopper", "hopper"),
                           ("dispenser[facing=up]", "dispenser"), ("blast_furnace[facing=north]", "blast_furnace")]:
            steps += [{"server": ["execute at {player} run setblock ~ ~ ~2 air",
                                  f"execute at {{player}} run setblock ~ ~ ~2 {blk}",
                                  "execute at {player} run item replace block ~ ~ ~2 container.0 with diamond 5",
                                  "execute at {player} run item replace block ~ ~ ~2 container.2 with golden_apple 2"]},
                      {"wait": 1}] + open_chest(label)
    # ---- pause menu (vanilla widgets) and an advancement toast
    steps += [{"server": ["execute at {player} run setblock ~ ~ ~2 air", "advancement revoke {player} only minecraft:story/mine_stone"]},
              "clear_chat", {"key": "Escape"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 1}, {"screenshot": "pause_menu"}]
    if full:
        W_, H_, S_ = cfg
        gw, gh = gui_size(W_, H_, S_)
        # hover the first button ("Back to Game", full width, y = gh/4 + 8 .. gh/4 + 27)
        steps += [{"move": [(gw // 2 - 40) * S_, (gh // 4 + 18) * S_]}, {"wait": 1}, {"screenshot": "pause_menu_hover"}]
    steps += [{"key": "Escape"}, {"wait": 1},
              {"server": ["advancement grant {player} only minecraft:story/mine_stone"]}, {"wait": 1.2}, "clear_chat",
              {"screenshot": "toast_advancement"}, {"wait": 6}]
    # ---- plugin menus (mock titles)
    names = ["main", "equipment", "shop", "forge_enhance", "skills", "journal", "generic_3"] if full else ["main", "shop"]
    for n in names:
        steps += menu_mock(n, cfg, hover_slot=10 if n == "main" else None)
    # ---- cleanup (shared world)
    steps += [{"server": ["execute at {player} run setblock ~ ~ ~2 air", "execute at {player} run setblock ~1 ~ ~2 air",
                          f"fill {PX - 30} {PY - 1} {PZ - 30} {PX + 30} {PY} {PZ + 30} air",
                          f"fill {CX - 10} {CY} {CZ - 10} {CX + 10} {CY + 8} {CZ + 10} air",
                          "clear {player}", "effect clear {player}", "xp set {player} 0 levels", "xp set {player} 0 points",
                          "kill @e[type=item,distance=..60]",
                          "gamerule spawn_mobs true", "time set noon", "execute in minecraft:overworld run tp {player} 0.5 -60 0.5",
                          FL_RM] + HUD_CLEAR}]
    return name, {"name": name,
                  "client": {"size": f"{W}x{H}", "gui_scale": S, "install_pack": "yes", "render_distance": 4,
                             "lang": "ko_kr", "username": QA_PLAYER},
                  "server": {"op": True}, "steps": steps}


CONFIGS = [((1280, 720, 2), True), ((1920, 1080, 3), True), ((1280, 720, 3), False), ((1920, 1080, 2), False),
           ((1920, 1080, 4), False)]


def main():
    for cfg, full in CONFIGS:
        name, doc = build(cfg, full)
        path = OUT / f"qa_final_{cfg[0]}x{cfg[1]}_g{cfg[2]}.yml"
        hdr = ("# GENERATED by tools/client/scripts/gen_qa_final.py - in-game visual QA (HUD sand/night/cave, inventory,\n"
               "# tooltips, vanilla chests, plugin menu backgrounds). Do not edit by hand.\n")
        text = yaml.safe_dump(doc, allow_unicode=False, sort_keys=False, width=100000)
        path.write_text(hdr + text.replace("clear_chat: null", "clear_chat"))
        print(f"wrote {path.relative_to(REPO)} ({len(doc['steps'])} steps)")


if __name__ == "__main__":
    main()
