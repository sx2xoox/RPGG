#!/usr/bin/env python3
"""Real-client check of build diversity (docs/modules/diversity_builds.md): the skill menu's engrave hint and
crossing socket, the engraving screen (unlock with rubbings, wear, swap), the engraved skill tooltip, the
resonance-crossing screen at level 60, tooltips of a legendary weapon / mythic relic / legendary accessory / set
piece / masterwork, equipping them, and a cast that triggers the clockwork finch summon next to a training dummy.

    python3 tools/client/scripts/gen_builds_impl.py          # -> builds_impl_g2.yml
    python3 tools/client/session.py --script tools/client/scripts/builds_impl_g2.yml --install-pack yes \
        --deploy-plugin --lock-timeout 6000

One session (1280x720, GUI 2, ko_kr), fresh character through the select screen, arcanist level 60.
Captures: resourcepack/build/screens/diversity/builds/impl/.
"""
from __future__ import annotations

import random
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
CREATE = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]
LIST = [1, 2, 3, 4, 5, 6, 7, 10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25]
BAR = [37, 38, 39, 40, 41]
PX, PY, PZ = 6008, 100, 6004


def slot(i):
    """Centre of chest slot i of a 6-row container at 1280x720, GUI 2."""
    return 496 + 36 * (i % 9), 190 + 36 * (i // 9)


def inv(i):
    """Centre of player inventory slot i (0-8 hotbar, 9-35 main) under a 6-row container."""
    if i < 9:
        return 496 + 36 * i, 550
    r, c = divmod(i - 9, 9)
    return 496 + 36 * c, 434 + 36 * r


def hover(i, label, at=slot):
    x, y = at(i)
    return [{"move": [x, y]}, {"wait": 0.9}, {"screenshot": label}]


def click(i, wait=1.2, button="left", at=slot):
    x, y = at(i)
    return [{"click": {"button": button, "x": x, "y": y}}, {"wait": wait}]


def shift_click(i, wait=1.5):
    x, y = slot(i)
    return [{"keystate": {"key": "shift", "state": "down"}}, {"wait": 0.2},
            {"click": {"button": "left", "x": x, "y": y}}, {"wait": 0.3},
            {"keystate": {"key": "shift", "state": "up"}}, {"wait": wait}]


def away(label):
    return [{"move": [1180, 80]}, {"wait": 0.6}, {"screenshot": label}]


def chat_shot(label):
    return [{"key": "t"}, {"wait": 0.8}, {"screenshot": label}, {"key": "Escape"}, {"wait": 0.5}]


def setup():
    steps = [{"wait_join": 300}, {"wait": 15}]
    for x, y in CREATE:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait": 6}, {"server": ["rpgtutorial skip {player}"]}, {"wait": 3},
              {"server": ["gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear",
                          "rpgclass setclass {player} arcanist", "rpgclass setlevel {player} 60", "clear {player}",
                          "gamemode survival {player}", "effect give {player} saturation 9999 1 true",
                          "effect give {player} resistance 9999 4 true", "effect give {player} regeneration 9999 2 true",
                          "effect clear {player} night_vision", "rpgeco give {player} gold 500000",
                          "rpgitem give {player} engraving_rubbing 1", "rpgitem give {player} engraving_rubbing 1",
                          "rpgitem give {player} engraving_rubbing 1", "rpgitem give {player} engraving_rubbing_vivid 1",
                          "rpgbuild mastery {player} fireball 700"]},
              {"wait": 2}, {"wait_world": 150}]
    return steps


def skills_menu():
    s = [{"chat": "/skills"}, {"wait": 2.5}, *away("skills_open")]
    # fireball to rank 5 (right-click = learn / rank up), frost lance and chain lightning learned
    for _ in range(4):
        s += click(LIST[0], 0.6, "right")
    s += click(LIST[1], 0.6, "right") + click(LIST[2], 0.6, "right")
    s += [*away("skills_learned"), *hover(LIST[0], "skills_fireball_tip"), *hover(43, "skills_cross_socket_tip")]
    return s


def engraving():
    s = [*shift_click(LIST[0]), *away("engrave_open")]
    for i, n in ((19, "card1"), (21, "card2"), (23, "card3"), (40, "clear"), (49, "info"), (4, "skill")):
        s += hover(i, f"engrave_{n}_tip")
    # unlock fireball_frost (tier 1: 2 rubbings + gold), then wear it
    s += click(19, 1.5) + [*away("engrave_frost_unlocked"), *hover(19, "engrave_frost_unlocked_tip")]
    s += click(19, 1.5) + [*away("engrave_frost_worn"), *hover(4, "engrave_frost_worn_skill_tip")]
    # unlock the tier-3 form (vivid rubbing + 600 mastery) and swap to it
    s += click(23, 1.5) + click(23, 1.5) + [*away("engrave_split_worn"), *hover(4, "engrave_split_worn_skill_tip"),
                                            *hover(23, "engrave_split_worn_tip")]
    s += [{"key": "Escape"}, {"wait": 1}, *chat_shot("engrave_chat")]
    s += [{"chat": "/skills"}, {"wait": 2.5}, *hover(LIST[0], "skills_fireball_engraved_tip")]
    return s


def crossing():
    s = [*click(43, 2.0), *away("cross_open"), *hover(4, "cross_current_tip"), *hover(11, "cross_tab_tip"),
         *hover(28, "cross_skill_tip"), *hover(49, "cross_rules_tip")]
    s += click(12, 1.5) + [*away("cross_tab_seeker"), *hover(28, "cross_seeker_skill_tip")]
    s += click(28, 1.8) + [*away("cross_chosen"), *hover(4, "cross_chosen_tip")]
    s += [{"key": "Escape"}, {"wait": 1}, *chat_shot("cross_chat"),
          {"chat": "/skills"}, {"wait": 2.5}, *away("skills_with_cross"), *hover(43, "skills_cross_filled_tip"),
          # fireball into the first bar slot for the cast test
          *click(LIST[0], 0.8), *click(BAR[0], 0.8), *away("skills_bar"), {"key": "Escape"}, {"wait": 1}]
    return s


ITEMS = ["prism_heart", "mythic_unfading_star", "echo_collector_ring", "echo_keeper_ring_a", "mw_clockwork_finch",
         "mw_star_lens_ring", "pilgrim_handbell", "echo_keeper_relic"]


def items():
    s = [{"server": ["clear {player}"] + [f"rpgitem give {{player}} {i} 60" for i in ITEMS]}, {"wait": 2},
         {"chat": "/rpgitem equipment {player}"}, {"wait": 2.5}, *away("equipment_open")]
    for n, i in enumerate(ITEMS):
        s += hover(n, f"item_{i}_tip", at=inv)
    # equip the ring (hotbar 2), the finch relic (hotbar 4)
    s += click(2, 1.2, at=inv) + click(4, 1.2, at=inv) + [*away("equipment_equipped")]
    s += hover(34, "equipment_relic_tip") + hover(16, "equipment_ring_tip")
    s += [{"key": "Escape"}, {"wait": 1}]
    return s


def combat():
    tp = f"tp {{player}} {PX} {PY} {PZ - 1} 0 8"
    s = [{"server": ["forceload add 5976 5976 6040 6040", "fill 5990 99 5990 6026 99 6020 grass_block keep",
                     f"tp {{player}} {PX} {PY} {PZ + 8} 180 0"] + ["execute as {player} run rpgcombat dummy remove"] * 4},
         {"wait": 2},
         {"server": ["execute as {player} run rpgcombat dummy spawn 60", tp]}, {"wait": 2},
         {"key": "1"}, {"wait": 0.5}, {"screenshot": "combat_before"},
         {"server": ["rpgclass castskill {player} fireball"]}, {"wait": 0.35}, {"screenshot": "combat_volley"},
         {"wait": 1.0}, {"screenshot": "combat_finch"},
         {"key": "F5"}, {"wait": 0.8}, {"screenshot": "combat_finch_third"},
         {"wait": 2.0}, {"screenshot": "combat_finch_third_later"},
         {"key": "F5"}, {"key": "F5"}, {"wait": 0.5}, *chat_shot("combat_chat")]
    return s


def main():
    user = f"BldQA{random.randint(10000, 99999)}"
    script = {
        "name": "diversity/builds/impl",
        "client": {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 4, "memory_mb": 1280, "lang": "ko_kr",
                   "username": user},
        "server": {"op": True},
        "steps": setup() + skills_menu() + engraving() + crossing() + items() + combat(),
    }
    out = HERE / "builds_impl_g2.yml"
    out.write_text("# GENERATED by tools/client/scripts/gen_builds_impl.py. Do not edit by hand.\n"
                   + yaml.safe_dump(script, sort_keys=False, allow_unicode=True), encoding="utf-8")
    print("wrote", out)


if __name__ == "__main__":
    main()
