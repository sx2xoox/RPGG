#!/usr/bin/env python3
"""Real-client check of the activity module and quest branches (docs/modules/diversity_activities.md): the activity
book (all five tabs, tooltips, the hub tile), the commission board in Lumen, Nuri's board dialogue, a harbour race
(arch, rings, boss bar, a real run to the first ring), the arena queue and pad, a fishing tournament and later lines
from an NPC after a quest choice.

    python3 tools/client/scripts/gen_activity_impl.py                         # -> activity_impl_g2.yml
    python3 tools/client/scripts/gen_activity_impl.py --join localhost:25583  # a private server copy
    python3 tools/client/session.py --script tools/client/scripts/activity_impl_g2.yml --deploy-plugin --lock-timeout 6000

Commands use ASCII only (/activities, /menu, /codex, /rpgact, /rpgnpc): xdotool cannot type Hangul here. One session
(1280x720, GUI 2, ko_kr), fresh character through the select screen, lasher level 20.
Captures: resourcepack/build/screens/diversity/activities/impl/.
"""
from __future__ import annotations

import argparse
import random
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
CREATE = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]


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


def bare(label):
    return [{"key": "F1"}, {"wait": 0.6}, {"screenshot": label}, {"key": "F1"}, {"wait": 0.3}]


def setup():
    steps = [{"wait_join": 300}, {"wait": 15}]
    for x, y in CREATE:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait": 6}, {"server": ["rpgtutorial skip {player}"]}, {"wait": 3},
              {"server": ["gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear",
                          "rpgclass setclass {player} lasher", "rpgclass setlevel {player} 20", "clear {player}",
                          "gamemode survival {player}", "effect give {player} saturation 9999 1 true",
                          "effect give {player} resistance 9999 4 true", "effect give {player} regeneration 9999 2 true",
                          "effect clear {player} night_vision"]},
              {"wait": 2}, {"wait_world": 150}]
    return steps


def book():
    s = [{"chat": "/activities"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 0.6}, {"screenshot": "book_commissions"}]
    for i, n in [(0, "tab_commissions"), (5, "daily_header"), (12, "daily_card_1"), (14, "daily_card_2"),
                 (23, "weekly_header"), (32, "weekly_card"), (40, "reset_clock"), (53, "ledger")]:
        s += hover(i, f"book_commissions_{n}_tip")
    s += [*click(9, 1.8), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "book_fishing"},
          *hover(2, "book_fishing_first_tip"), *hover(9, "book_fishing_tab_tip"),
          *click(18, 1.8), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "book_races"},
          *hover(2, "book_races_first_tip"),
          *click(27, 1.8), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "book_arena"},
          *hover(11, "book_arena_1v1_tip"), *hover(15, "book_arena_rules_tip"), *hover(17, "book_arena_rank_tip"),
          *click(11, 1.5), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "book_arena_queued"},
          *hover(11, "book_arena_queued_tip"), *click(11, 1.5),
          *click(36, 1.8), {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "book_explore"},
          *hover(2, "book_explore_first_tip"), {"key": "Escape"}, {"wait": 1}, *chat_shot("arena_queue_chat")]
    s += [{"chat": "/menu"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 0.6}, {"screenshot": "hub"},
          *hover(50, "hub_activities_tip"), *click(50, 2), {"move": [8, 8]}, {"wait": 0.5},
          {"screenshot": "hub_opened_book"}, {"key": "Escape"}, {"wait": 1}]
    return s


def board():
    s = [{"chat": "/rpgact commission board"}, {"wait": 4}, *shot("board_front"), *bare("board_front_bare"),
         {"server": ["execute as {player} at @s run tp @s ^-3 ^ ^-1 ~-35 ~"]}, {"wait": 2}, *bare("board_angle"),
         {"server": ["execute as {player} at @s run tp @s ^ ^ ^-6"]}, {"wait": 2}, *bare("board_far")]
    # Nuri: the board dialogue, then "other work" -> artisan seals
    s += [{"server": ["rpgnpc talk nuri {player}"]}, {"wait": 2.5}, *shot("nuri_1", False)]
    for k in range(4):
        s += [{"key": "f"}, {"wait": 1.6}, {"screenshot": f"nuri_f{k + 1}"}]
    s += [{"key": "Escape"}, {"key": {"key": "shift", "hold": 0.4}}, {"wait": 1.5}]
    # commission flow: complete daily 0 by admin, then hand it in from the book
    s += [{"chat": "/rpgact commission complete 0"}, {"wait": 1.5}, *chat_shot("commission_complete_chat"),
          {"chat": "/activities"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "book_commission_ready"},
          *hover(12, "book_commission_ready_tip"), *click(12, 1.5), {"move": [8, 8]}, {"wait": 0.5},
          {"screenshot": "book_commission_paid"}, *hover(12, "book_commission_paid_tip"), {"key": "Escape"},
          {"wait": 1}, *chat_shot("commission_paid_chat")]
    return s


def race():
    # the start arch shows within 48 blocks; start by admin (puts the runner on the line), 3 s countdown, then a real
    # run: strafe 8 blocks east, then diagonally forward-left to the first ring at (18, -12)
    s = [{"chat": "/rpgact race tp harbor_crate_dash"}, {"wait": 4}, *bare("race_arch"),
         {"server": ["execute as {player} at @s run tp @s ~ ~ ~-6 0 5"]}, {"wait": 2}, *bare("race_arch_back"),
         {"chat": "/rpgact race start harbor_crate_dash"}, {"wait": 1.0}, *shot("race_countdown", False),
         {"wait": 3.2}, *shot("race_go", False),
         {"keystate": {"key": "a", "state": "down"}}, {"wait": 1.85}, {"keystate": {"key": "w", "state": "down"}},
         {"wait": 1.2}, {"screenshot": "race_running"}, {"wait": 2.2},
         {"keystate": {"key": "w", "state": "up"}}, {"keystate": {"key": "a", "state": "up"}}, {"wait": 0.6},
         {"screenshot": "race_after_first"}, *chat_shot("race_chat"),
         # leaving by teleport ends the run
         {"chat": "/rpgact race tp harbor_crate_dash"}, {"wait": 2}, *chat_shot("race_teleport_fail_chat"),
         {"chat": "/activities"}, {"wait": 2}, *click(18, 1.8), {"move": [8, 8]}, {"wait": 0.5},
         {"screenshot": "book_races_after"}, *hover(2, "book_races_after_tip"), {"key": "Escape"}, {"wait": 1}]
    return s


def tournament():
    s = [{"chat": "/rpgact tournament start harbor_dawn_cast 5"}, {"wait": 2}, *chat_shot("tournament_start_chat"),
         # fixed size draws: mackerel 0.97 = 월척 (silver plaque), golden carp 0.995 = record class (gold plaque),
         # trout 0.85 = big one (bronze plaque); the tournament counts at most one fish per 6 s
         {"chat": "/rpgact fish mackerel 0.97"}, {"wait": 6.5}, {"chat": "/rpgact fish golden_carp 0.995"}, {"wait": 6.5},
         {"chat": "/rpgact fish trout 0.85"}, {"wait": 1.5}, {"chat": "/rpgact fish smelt"}, {"wait": 1.5},
         *chat_shot("fish_catch_chat"),
         {"chat": "/activities"}, {"wait": 2}, *click(9, 1.8), {"move": [8, 8]}, {"wait": 0.5},
         {"screenshot": "book_fishing_live"}, *hover(2, "book_fishing_live_tip"), *hover(9, "book_fishing_tab_live_tip")]
    # the fish records follow the tournaments in the same list
    # fish order (by max length): smelt slot 13, mackerel 20, trout 22, golden carp 29
    s += [*hover(11, "book_fishing_record_tip"), *hover(13, "book_fishing_smelt_tip"),
          *hover(20, "book_fishing_plaque_trophy_tip"), *hover(22, "book_fishing_plaque_big_tip"),
          *hover(29, "book_fishing_plaque_record_tip"), {"key": "Escape"}, {"wait": 1},
          # settle as if the angler were offline (result stored in activity_pending), then claim it like a login does
          {"chat": "/rpgact tournament stop harbor_dawn_cast later"}, {"wait": 1.5}, *chat_shot("tournament_stop_later_chat"),
          {"chat": "/rpgact tournament claim"}, {"wait": 2}, *chat_shot("tournament_claim_chat"),
          {"chat": "/rpgact tournament claim"}, {"wait": 2}, *chat_shot("tournament_claim_again_chat")]
    return s


def arena():
    s = [{"chat": "/rpgact arena tp"}, {"wait": 6}, *bare("arena_pad"),
         {"server": ["execute as {player} at @s run tp @s ~ ~ ~ ~180 10"]}, {"wait": 1.5}, *bare("arena_pad_turn"),
         {"server": ["spawnpoint {player}"]}]
    return s


def branches():
    """Quest choice consequences: Gord's later line after the chapter-1 Bran choice, the codex entry it opens."""
    s = [{"server": ["rpgnpc setflag {player} quest.ch1.bran 2", "rpgnpc setflag {player} quest.side.witch_book 1"]},
         {"wait": 1}, {"server": ["rpgnpc talk gord {player}"]}, {"wait": 2.5}, *shot("gord_after_bran_knights", False),
         {"key": "f"}, {"wait": 1.6}, {"screenshot": "gord_after_bran_knights_2"}, {"key": "Escape"},
         {"key": {"key": "shift", "hold": 0.4}}, {"wait": 1.5},
         {"server": ["rpgnpc talk bori {player}"]}, {"wait": 2.5}, *shot("bori_after_witch_book", False),
         {"key": "f"}, {"wait": 1.6}, {"screenshot": "bori_after_witch_book_2"},
         {"key": {"key": "shift", "hold": 0.4}}, {"wait": 22}, *chat_shot("codex_unlock_chat"),
         {"chat": "/codex"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "codex"},
         # lore tab, filter cycled to factions (all -> history -> places -> people -> factions): the Bran choice page
         # (opened, choice icon) at slot 11 and the other answer's page (locked) at slot 12
         *click(27, 1.5)]
    for _ in range(4):
        s += click(36, 1.0)
    s += [{"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "codex_lore_factions"},
          *hover(11, "codex_lore_choice_open_tip"), *hover(12, "codex_lore_choice_locked_tip"),
          {"key": "Escape"}, {"wait": 1}]
    return s


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--join", default=None)
    a = ap.parse_args()
    client = {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 6, "lang": "ko_kr",
              "username": f"ActQA{random.randint(10000, 99999)}"}
    if a.join:
        client["join"] = a.join
    doc = {"name": "diversity/activities/impl", "client": client, "server": {"op": True},
           "steps": setup() + book() + board() + race() + tournament() + arena() + branches()}
    out = HERE / "activity_impl_g2.yml"
    out.write_text("# GENERATED by tools/client/scripts/gen_activity_impl.py. Do not edit by hand.\n"
                   + yaml.safe_dump(doc, sort_keys=False, allow_unicode=True), encoding="utf-8")
    print(out, len(doc["steps"]), "steps")


if __name__ == "__main__":
    main()
