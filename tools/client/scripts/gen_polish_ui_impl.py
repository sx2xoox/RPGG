#!/usr/bin/env python3
"""Real-client check of the UI polish pass: constellation links per node state, live refresh after a paragon grant,
dimmed unearned achievements, back buttons on hub sub-screens, the dancer talent lattice, NPC plates above hats and
the tutorial intro freeze (walk speed 0, no FOV zoom).

    python3 tools/client/scripts/gen_polish_ui_impl.py          # -> polish_ui_impl_g2.yml + polish_ui_impl_g3.yml
    python3 tools/client/session.py --script tools/client/scripts/polish_ui_impl_g2.yml --deploy-plugin --lock-timeout 6000
    python3 tools/client/session.py --script tools/client/scripts/polish_ui_impl_g3.yml --lock-timeout 6000

GUI 2 runs at 1280x720, GUI 3 at 1920x1080; each creates its own character (ResonaUiPol2 / ResonaUiPol3: select screen,
then the intro), so the two can queue for the server lock at the same time.
Commands use the English aliases: xdotool cannot type Hangul here.
Captures: resourcepack/build/screens/polish/ui/impl/g2|g3/.
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
USER = "ResonaUiPol"
CREATE = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]   # GUI 2 class select (lasher), 1280x720
HUB = {"constellation": 12, "equipment": 19, "talents": 37, "market": 41, "party": 16, "guild": 25, "mail": 34, "bank": 43}
BACK = 45
PATH = [31, 22, 13, 4, 3, 5]     # start (40) upward, then both sides of the magic node


def geo(gs):
    if gs == 2:
        return dict(size="1280x720", x0=496, y0=190, step=36)
    return dict(size="1920x1080", x0=744, y0=285, step=54)


def slot(g, i):
    return g["x0"] + g["step"] * (i % 9), g["y0"] + g["step"] * (i // 9)


def me(cmd):
    return f"execute as {{player}} at @s run {cmd}"


def shot(label):
    return [{"move": [8, 8]}, {"wait": 1.0}, {"screenshot": label}]


def click(g, i, wait=1.6):
    x, y = slot(g, i)
    return [{"click": {"button": "left", "x": x, "y": y}}, {"wait": wait}]


def hover(g, i, label):
    x, y = slot(g, i)
    return [{"move": [x, y]}, {"wait": 1.0}, {"screenshot": label}]


def menu(label):
    return ["clear_chat", {"chat": "/menu"}, {"wait": 2.5}, *shot(label)]


def build(gs):
    g = geo(gs)
    s: list = [{"wait_join": 900}, {"wait": 12}]
    if True:
        # each scale creates its own character, so the two runs do not depend on each other (1920x1080 GUI 3 = 1.5x)
        k = 1.0 if gs == 2 else 1.5
        for x, y in CREATE:
            s += [{"click": {"button": "left", "x": round(x * k), "y": round(y * k)}}, {"wait": 3}]
        # (6) the boatswain's offer (HUD dialogue, F pages, 1 twice = "show me the port") starts the intro; while it
        # runs walk speed must read 0 with no movement_speed modifier (the old freeze zoomed the camera), after it 0.1
        s += [{"wait": 3}, {"screenshot": "offer"}, {"key": "f"}, {"wait": 2}, {"key": "f"}, {"wait": 2},
              {"screenshot": "offer_choices"}, {"key": "1"}, {"wait": 0.6}, {"key": "1"}, {"wait": 4},
              {"screenshot": "intro_frozen"},
              {"server": ["data get entity {player} abilities.walkSpeed", "attribute {player} minecraft:movement_speed get",
                          "attribute {player} minecraft:movement_speed modifier value get {player} resona:tutorial_freeze_speed"]},
              {"wait": 4}, {"screenshot": "intro_frozen_later"}, {"key": "shift"}, {"wait": 3},
              {"screenshot": "intro_scene2"}, {"server": ["rpgtutorial skip {player}"]}, {"wait": 3},
              {"server": ["data get entity {player} abilities.walkSpeed", "attribute {player} minecraft:movement_speed get"]},
              {"wait": 1}, {"screenshot": "intro_released"}]
    s += [{"server": ["gamemode creative {player}", "gamerule advance_time false", "time set 6000", "weather clear",
                      "rpgclass setclass {player} lasher", "rpgclass setlevel {player} 100", "clear {player}",
                      "effect give {player} resistance infinite 255 true", "rpgprog constellation clear {player}"]},
          {"wait": 2}, {"server": ["gamemode adventure {player}"]},
          {"chat": "/rpgnpc tp cecil"}, {"wait": 6}, {"wait_world": 90}, "clear_chat"]

    # (1)(3) constellation: no points -> all dim; grant while open -> neighbours of the start turn open live
    s += [{"chat": "/constellation"}, {"wait": 2.5}, *shot("constellation_nopoints")]
    s += [{"server": ["rpgprog paragon {player} 3"]}, {"wait": 2}, *shot("constellation_granted_live")]
    for n in PATH[:3]:
        s += click(g, n, 1.2)
    s += shot("constellation_three")
    s += [{"server": ["rpgprog paragon {player} 5"]}, {"wait": 1.5}]
    for n in PATH[3:]:
        s += click(g, n, 1.2)
    s += shot("constellation_six") + hover(g, 4, "constellation_six_tip4")
    s += [{"key": "Escape"}, {"wait": 1.2}]

    # (2) achievements: unearned entries grey, earned in colour
    s += [{"server": ["rpgprog achievement grant {player} combat_first_hunt",
                      "rpgprog achievement grant {player} combat_kill_ledger 2"]}, {"wait": 1}, "clear_chat",
          {"chat": "/achievements"}, {"wait": 2.5}, *shot("achievements"), *hover(g, 2, "achievements_tip2"),
          {"key": "Escape"}, {"wait": 1.2}]

    # (5) hub sub-screens: slot 45 is a back button, clicking it returns to the hub
    s += menu("hub")
    for name in ("equipment", "market", "mail", "bank", "party", "guild", "constellation"):
        s += click(g, HUB[name], 2.2) + shot(f"{name}_from_hub")
        if name == "guild":
            # no guild yet: the founding intro (HUD-less confirm screen) has its own "뒤로" button, not slot 45
            x, y = (711, 370) if gs == 2 else (1067, 555)
            s += [{"move": [x, y]}, {"wait": 1.0}, {"screenshot": "guild_back_tip"},
                  {"click": {"button": "left", "x": x, "y": y}}, {"wait": 2.2}] + shot("guild_back_to_hub")
            continue
        s += hover(g, BACK, f"{name}_back_tip")
        s += click(g, BACK, 2.2) + shot(f"{name}_back_to_hub")
    s += [{"key": "Escape"}, {"wait": 1.2}]

    # (7) dancer talents: empty seats read as lattice joints
    s += [{"server": ["rpgclass setclass {player} dancer", "rpgclass setlevel {player} 100"]}, {"wait": 2}, "clear_chat",
          {"chat": "/talents"}, {"wait": 2.5}, *shot("talents_dancer"), {"key": "Escape"}, {"wait": 1.0}]
    s += [{"server": ["rpgclass setclass {player} vanguard", "rpgclass setlevel {player} 100"]}, {"wait": 2}, "clear_chat",
          {"chat": "/talents"}, {"wait": 2.5}, *shot("talents_vanguard"), {"key": "Escape"}, {"wait": 1.0}]

    if gs == 2:
        # (4) NPC plates above hats, 3 and 8 blocks; a mannequin with a helmet for the vanilla player tag
        s += [{"server": ["time set 6000"]}]
        for npc in ("popo", "ona", "norman", "seel", "bao"):
            s += ["clear_chat", {"chat": f"/rpgnpc tp {npc}"}, {"wait": 5}, {"wait_world": 60},
                  {"server": [me("tp @s ~ ~ ~ ~ 0"), me("tp @s ^ ^ ^-1")]}, {"wait": 2}, "clear_chat",
                  {"key": "F1"}, {"wait": 0.6}, {"screenshot": f"plate_{npc}_3"}, {"key": "F1"},
                  {"server": [me("tp @s ^ ^ ^-5")]}, {"wait": 2}, "clear_chat",
                  {"key": "F1"}, {"wait": 0.6}, {"screenshot": f"plate_{npc}_8"}, {"key": "F1"}]
        s += [{"chat": "/rpgnpc tp cecil"}, {"wait": 5}, {"wait_world": 60},
              {"server": ["clear {player}", "rpgitem give {player} heavy_helmet_belfry"]}, {"wait": 1.5},
              {"server": [me("summon minecraft:mannequin ^ ^ ^3 {CustomName:'Helm',CustomNameVisible:1b}"),
                          me("tp @s ~ ~ ~ ~ 0")]}, {"wait": 1},
              {"server": [me("item replace entity @e[type=minecraft:mannequin,limit=1,sort=nearest] armor.head "
                             "from entity {player} hotbar.0")]}, {"wait": 2}, "clear_chat",
              {"key": "F1"}, {"wait": 0.6}, {"screenshot": "mannequin_helmet_tag"}, {"key": "F1"},
              {"server": [me("kill @e[type=minecraft:mannequin,distance=..8]"), "clear {player}"]}]
    s += [{"server": ["rpgprog constellation clear {player}", "rpgclass setclass {player} lasher",
                      "gamemode creative {player}"]}, {"wait": 1}]
    return {
        "name": f"polish/ui/impl/g{gs}",
        "client": {"size": g["size"], "gui_scale": gs, "install_pack": "no", "render_distance": 4, "lang": "ko_kr",
                   "username": f"{USER}{gs}", "memory_mb": 1536,
                   # own game dir: clients started at the same time from qa-game share downloads/logs and crash
                   "game_dir": "/home/user/mcclient/uipolish-game"},
        "server": {"op": True},
        "steps": s,
    }


def main():
    for gs in (2, 3):
        out = HERE / f"polish_ui_impl_g{gs}.yml"
        out.write_text("# GENERATED by tools/client/scripts/gen_polish_ui_impl.py. Do not edit by hand.\n"
                       + yaml.safe_dump(build(gs), allow_unicode=True, sort_keys=False), encoding="utf-8")
        print("wrote", out)


if __name__ == "__main__":
    main()
