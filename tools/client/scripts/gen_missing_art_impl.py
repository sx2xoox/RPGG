#!/usr/bin/env python3
"""Real-client check of the missing-art pass (docs/ART.md "누락 아트·바닐라 문구 채우기"):

  * codex monster portraits gui/codex/mob/<id> (every codex monster set to the last milestone, all pages)
  * the new menu backgrounds: party finder, guild bank / progress / log, profession mastery, rift gate, rift
    leaderboard; the 16x16 character-sheet stat icons gui/stat/*; tutorial step / tip icons gui/tutorial/*
  * the redrawn party icons (hub button gui/feature/party, achievement gui/achievement/party)
  * the tab-list logo tab.logo, the party-leader crown icon.ui.party_leader (tellraw with its font: the party HUD
    only lists the other members, and this harness runs a single client)
  * the deckhand (갑판장) dialogue portrait on the first-landing offer
  * vanilla screens in the ko_kr override: death screen, pause menu, options, chat box, advancement toast and,
    last, the kick / disconnect screen

    python3 tools/client/scripts/gen_missing_art_impl.py   # -> missing_art_impl_g2.yml + missing_art_impl_g3.yml
    python3 tools/client/session.py --script tools/client/scripts/missing_art_impl_g2.yml --deploy-plugin --lock-timeout 6000
    python3 tools/client/session.py --script tools/client/scripts/missing_art_impl_g3.yml --lock-timeout 6000

GUI 2 runs first at 1280x720 and creates the character (class select, then the deckhand offer); GUI 3 at
1920x1080 reuses it (tutorial reset + offer brings the deckhand back). Commands with Hangul literals go through
the console as "execute as <player> run ..." (xdotool cannot type Hangul).
Captures: resourcepack/build/screens/polish/art/impl/g2|g3/.
"""
from __future__ import annotations

import math
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
USER = "ResonaArtFill"
CREATE = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]   # GUI 2 class select (lasher), 1280x720
# The first GUI 2 run creates the character through the class select screen; once the account has one (a rerun),
# both scales bring the deckhand back with "rpgtutorial reset" + "offer" instead.
CREATE_CHARACTER = False
# The full run kept losing the client to out-of-memory kills on the shared box after ~5 minutes, so the same
# steps also come as two shorter parts with their own output folders: "menus" (tab list, character sheet,
# achievements, hub, party, guild, mastery, rift, tutorial) and "vanilla" (codex pages 2-4, crown, chat, toast,
# pause, options, death, kick).
PARTS = ("all", "menus", "vanilla")
NEXT_PAGE = 50          # chest-menu paginator: slot 50 (Paginator default next button)


def geo(gs):
    if gs == 2:
        return dict(size="1280x720", w=1280, h=720, x0=496, y0=190, step=36)
    return dict(size="1920x1080", w=1920, h=1080, x0=744, y0=285, step=54)


def slot(g, i):
    return g["x0"] + g["step"] * (i % 9), g["y0"] + g["step"] * (i // 9)


def px(g, gs, gx, gy):
    return {"button": "left", "x": int(gx * gs + gs // 2), "y": int(gy * gs + gs // 2)}


def me(cmd):
    return f"execute as {{player}} at @s run {cmd}"


def shot(label):
    return [{"move": [8, 8]}, {"wait": 1.0}, {"screenshot": label}]


def click(g, i, wait=1.8):
    x, y = slot(g, i)
    return [{"click": {"button": "left", "x": x, "y": y}}, {"wait": wait}]


def hover(g, i, label):
    x, y = slot(g, i)
    return [{"move": [x, y]}, {"wait": 1.0}, {"screenshot": label}]


def esc():
    return [{"key": "Escape"}, {"wait": 1.2}]


def run(cmd, wait=2.5):
    return ["clear_chat", {"server": [me(cmd)]}, {"wait": wait}]


def build(gs, part="all"):
    g = geo(gs)
    gw, gh = math.ceil(g["w"] / gs), math.ceil(g["h"] / gs)
    s: list = [{"wait_join": 300}, {"wait": 12}]
    if part != "all":
        pass
    elif gs == 2 and CREATE_CHARACTER:
        for x, y in CREATE:
            s += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
        s += [{"wait": 4}, {"screenshot": "deckhand_offer_first"}]
    else:
        s += [{"server": ["rpgtutorial reset {player}"]}, {"wait": 3},
              {"server": ["rpgtutorial offer {player}"]}, {"wait": 4}, {"screenshot": "deckhand_offer"}]
    if part == "all":
        s += [{"wait": 2}, {"screenshot": "deckhand_offer_b"}]
    s += [{"server": ["rpgtutorial skip {player}"]}, {"wait": 4}]
    s += [{"server": ["gamemode creative {player}", "gamerule advance_time false", "time set 6000", "weather clear",
                      "rpgclass setlevel {player} 60", "clear {player}",
                      "effect give {player} resistance infinite 255 true",
                      "rpgprog codex kills {player} all 100000", "rpgeco give {player} gold 200000"]},
          {"wait": 2}, {"server": ["gamemode adventure {player}"]}, {"wait": 3}, "clear_chat"]
    # (no class change or teleport here: on the shared box the client was killed for memory right after both)

    if part == "vanilla":
        return finish(gs, g, part, vanilla(g, gs, gw, gh, codex(g, s, 2)))
    s = codex(g, s, 1) if part == "all" else s
    s = menus(g, s)
    return finish(gs, g, part, s if part == "menus" else vanilla(g, gs, gw, gh, s))


def codex(g, s, first):
    s = list(s)
    s += ["clear_chat", {"chat": "/codex"}, {"wait": 2.5}, *shot("codex_p1"), *hover(g, 10, "codex_p1_tip")]
    if first == 2:
        s = s[:-5] + [{"wait": 1}]           # page 1 is already covered: open, then page on
    for n in range(2, 5):
        s += click(g, NEXT_PAGE, 1.5) + shot(f"codex_p{n}")
    s += esc()
    return s


def menus(g, s):
    s = list(s)
    # tab list logo first (held Tab)
    s += ["clear_chat", {"keystate": {"key": "Tab", "state": "down"}}, {"wait": 1.5}, {"screenshot": "tab_list"},
          {"keystate": {"key": "Tab", "state": "up"}}, {"wait": 0.5}]

    # character sheet: stat icons
    s += ["clear_chat", {"chat": "/menu character"}, {"wait": 2.5}, *shot("character"), *esc()]
    # achievements: social category (party icon)
    s += ["clear_chat", {"server": ["rpgprog achievement grant {player} social_party"]}, {"wait": 1},
          {"server": ["rpgprog open {player} achievements"]}, {"wait": 2.5}, *shot("achievements")]
    s += click(g, 46, 2.0) + shot("achievements_social") + esc()   # slot 46: next tab group = social first
    # hub with the party button, party window, party finder
    s += ["clear_chat", {"chat": "/menu"}, {"wait": 2.5}, *shot("hub"), *hover(g, 16, "hub_party_tip"), *esc()]
    s += ["clear_chat", {"chat": "/party"}, {"wait": 2.5}, *shot("party"), *esc()]
    s += ["clear_chat", {"chat": "/party finder"}, {"wait": 2.5}, *shot("party_finder"), *esc()]
    # guild: create, then bank / progress / log
    s += ["clear_chat", {"chat": "/guild create ArtFill"}, {"wait": 3}]
    s += ["clear_chat", {"chat": "/guild"}, {"wait": 2.5}, *shot("guild")]
    s += click(g, 37, 2.5) + shot("guild_bank") + esc()
    s += ["clear_chat", {"chat": "/guild"}, {"wait": 2.5}] + click(g, 38, 2.5) + shot("guild_progress") + esc()
    s += ["clear_chat", {"chat": "/guild"}, {"wait": 2.5}] + click(g, 42, 3.0) + shot("guild_log") + esc()
    # profession mastery (gathering profession)
    s += ["clear_chat", {"server": ["rpgprof setlevel {player} mining 50"]}, {"wait": 1},
          {"server": ["rpgprof open {player} mining"]}, {"wait": 2.5}, *shot("profession_mastery"), *esc()]
    # rift gate and leaderboard
    s += run("균열") + shot("rift_gate") + esc()
    s += run("균열 순위") + shot("rift_leaderboard") + esc()
    # tutorial screens: steps, tips
    s += run("튜토리얼 단계") + shot("tutorial_steps") + esc()
    s += run("튜토리얼 도움말") + shot("tutorial_tips") + esc()
    return s


def vanilla(g, gs, gw, gh, s):
    s = list(s)
    # party-leader crown via its font
    s += ["clear_chat", {"server": ['tellraw {player} ["",{"text":"파티장 표시: "},'
                                    '{"text":"\\ue000","font":"resona:icons_extra"},{"text":" 리더"}]']},
          {"wait": 1}, {"screenshot": "party_leader_icon"}]
    # chat box (empty, with the hint) and an advancement toast
    s += ["clear_chat", {"key": "t"}, {"wait": 1.2}, {"screenshot": "chat_open"}, *esc()]
    s += [{"server": ["advancement revoke {player} only minecraft:story/mine_stone",
                      "advancement grant {player} only minecraft:story/mine_stone"]}, {"wait": 1.2},
          {"screenshot": "advancement_toast"}, {"wait": 6}]
    # pause menu, options
    s += ["clear_chat", {"key": "Escape"}, {"wait": 2}, {"screenshot": "pause"},
          {"click": px(g, gs, gw // 2 - 53, gh // 4 + 90)}, {"wait": 2}, {"screenshot": "options"}]
    gx, gy = (gw - 316) // 2, 61 + 30
    s += [{"click": px(g, gs, gx + 4 + 75, gy + 24 + 10)}, {"wait": 2}, {"screenshot": "options_video"}]
    s += [{"key": "Escape"}, {"wait": 1}, {"key": "Escape"}, {"wait": 1}, {"key": "Escape"}, {"wait": 1.5}]
    # death screen
    s += [{"server": ["effect clear {player}", "gamemode survival {player}", "kill {player}"]}, {"wait": 3},
          {"move": [8, 8]}, {"wait": 1}, {"screenshot": "death"}]
    s += [{"click": px(g, gs, gw // 2, gh // 4 + 72 + 10)}, {"wait": 4}, {"screenshot": "after_respawn"},
          {"server": ["gamemode creative {player}", "effect give {player} resistance infinite 255 true"]}, {"wait": 1}]
    # kick screen (last: the client leaves)
    s += [{"server": ["kick {player}"]}, {"wait": 3}, {"move": [8, 8]}, {"screenshot": "kicked"}]
    return s


def finish(gs, g, part, s):
    suffix = "" if part == "all" else f"_{part}"
    return {
        "name": f"polish/art/impl/g{gs}{suffix}",
        "client": {"size": g["size"], "gui_scale": gs, "install_pack": "yes", "render_distance": 2, "lang": "ko_kr",
                   "username": USER, "memory_mb": 1100},
        "server": {"op": True},
        "steps": s,
    }


def main():
    for gs in (2, 3):
        for part in PARTS:
            suffix = "" if part == "all" else f"_{part}"
            out = HERE / f"missing_art_impl_g{gs}{suffix}.yml"
            out.write_text("# GENERATED by tools/client/scripts/gen_missing_art_impl.py. Do not edit by hand.\n"
                           + yaml.safe_dump(build(gs, part), allow_unicode=True, sort_keys=False), encoding="utf-8")
            print("wrote", out)


if __name__ == "__main__":
    main()
