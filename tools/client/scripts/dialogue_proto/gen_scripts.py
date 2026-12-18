#!/usr/bin/env python3
"""THROWAWAY client scripts for the HUD dialogue prototype (docs/modules/hud_dialogue.md §2).

    python3 tools/client/scripts/dialogue_proto/gen_proto_pack.py
    python3 tools/client/scripts/dialogue_proto/gen_scripts.py
    python3 tools/client/session.py --script tools/client/scripts/dialogue_proto/proto_1280x720_g2.yml \
        --deploy-plugin --install-pack yes --pack resourcepack/build/dialogue_proto_pack.zip --lock-timeout 6000

The first script (1280x720 GUI 2) creates the QA character and runs every input / lock test; the others only
take layout shots. Screens land in resourcepack/build/screens/dialogue/proto/<size>_g<scale>/.
"""
from __future__ import annotations

from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
USER = "DlgProtoQA"
CREATE_G2 = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]
NPC = "mira"
SEL = f'@e[type=minecraft:mannequin,limit=1,nbt={{BukkitValues:{{"resona:npc_id":"{NPC}"}}}}]'


class Gui:
    def __init__(self, w, h, s):
        self.w, self.h, self.s = w, h, s
        self.gw, self.gh = w // s, h // s

    def pt(self, x2, y2):
        ox, oy = x2 / 2 - 320, y2 / 2 - 180
        return round((self.gw / 2 + ox) * self.s), round((self.gh / 2 + oy) * self.s)


def P(cmd):
    return {"server": [f"rpgdlgproto {{player}} {cmd}"]}


def shot(label):
    return [{"wait": 0.6}, {"screenshot": label}]


def pos(tag):
    return [P("pos"), {"wait_log": {"pattern": r"\[dlgproto\] pos", "timeout": 10}}]


def to_npc(dist=3.0):
    return [
        {"server": ["gamemode spectator {player}"]},
        {"chat": f"/rpgnpc tp {NPC}"},
        {"wait": 4},
        {"server": [f"execute as {{player}} at {SEL} rotated ~0 0 positioned ^ ^ ^{dist} run tp @s ~ ~0.0 ~ facing entity {SEL} feet",
                    "execute as {player} at @s run execute if block ~ ~1.6 ~ minecraft:water run tp @s ~ ~1 ~"]},
        {"wait": 2},
        {"server": ["gamemode adventure {player}", "effect give {player} minecraft:resistance 600 4 true"]},
        {"wait": 3},
    ]


def setup(g: Gui, create: bool):
    steps = [{"wait_join": 300}, {"wait": 8}]
    if create:
        for (x, y) in CREATE_G2:
            p = g.pt(x, y)
            steps += [{"click": {"button": "left", "x": p[0], "y": p[1]}}, {"wait": 3}]
        steps += [{"wait": 6}, {"server": ["rpgtutorial skip {player}"]}, {"wait": 2}, {"key": "Escape"}, {"wait": 2}]
    else:
        steps += [{"server": ["rpgtutorial skip {player}"]}, {"wait": 2}] + pos("join")
    steps += [{"server": ["gamerule spawn_mobs false", "time set noon", "weather clear",
                          "kill @e[type=minecraft:slime]", "kill @e[type=minecraft:pillager]", "kill @e[type=minecraft:zombie,distance=..80]",
                          "item replace entity {player} hotbar.0 with minecraft:iron_sword",
                          "item replace entity {player} hotbar.6 with minecraft:air"]}]
    steps += to_npc()
    steps += [{"wait_world": 150}, {"key": "1"}, {"wait": 1}]
    return steps


def layout_shots(tag):
    s = []
    s += shot(f"{tag}hud_before")
    s += [P("open full")] + shot(f"{tag}choose_full")
    s += [{"key": "2"}] + shot(f"{tag}choose_sel2")
    s += [P("close"), {"wait": 0.5}, P("open locked")] + shot(f"{tag}choose_locked")
    s += [P("close"), {"wait": 0.5}, P("open text"), {"wait": 2}] + shot(f"{tag}text_wait")
    s += [P("close"), {"wait": 0.5}, P("open noportrait")] + shot(f"{tag}noportrait")
    s += [{"server": ["say 채팅 한 줄: 대화 상자와 채팅이 겹치는지 보는 줄", "say 둘째 줄", "say 셋째 줄 — 긴 문장이 왼쪽 아래 채팅 칸을 채우는 경우"]}]
    s += shot(f"{tag}with_chat")
    s += [P("close"), {"wait": 0.5}, {"clear_chat": None}]
    return s


def full_tests():
    s = []
    # ---- typewriter and resend
    s += [P("resend 1"), P("cps 1"), P("open type")]
    s += [{"wait": 0.3}, {"screenshot": "type_t03"}, {"wait": 0.4}, {"screenshot": "type_t07"},
          {"wait": 0.4}, {"screenshot": "type_t11"}, {"wait": 2.5}, {"screenshot": "type_done"}]
    s += [{"wait": 0.25}, {"screenshot": "resend_a"}, {"wait": 0.25}, {"screenshot": "resend_b"},
          {"wait": 0.25}, {"screenshot": "resend_c"}]
    s += [P("cps 2"), P("close"), {"wait": 0.5}]
    # ---- input: keys 1-4, wheel, confirm by same key, F, clicks, sneak, Q
    s += [P("open full"), {"wait": 1}]
    s += [{"key": "3"}, {"wait_log": {"pattern": r"in=held", "timeout": 5}}] + shot("in_key3")
    s += [{"click": {"button": "wheel_down"}}, {"wait_log": {"pattern": r"in=held", "timeout": 5}}] + shot("in_wheel_down")
    s += [{"click": {"button": "wheel_up"}}, {"wait": 0.3}, {"click": {"button": "wheel_up"}}] + shot("in_wheel_up2")
    s += [{"key": "1"}, {"wait": 0.4}, {"key": "1"}, {"wait_log": {"pattern": r"picked", "timeout": 5}}] + shot("in_key1_twice_picked")
    s += [P("open text"), {"wait": 2.5}, {"key": "f"}, {"wait_log": {"pattern": r"in=swap", "timeout": 5}}] + shot("in_f_end")
    s += [P("open long"), {"wait": 0.4}, {"key": "f"}, {"wait": 0.3}] + shot("in_f_skip_typing")
    s += [{"key": "f"}, {"wait": 0.3}] + shot("in_f_page2")
    s += [P("close"), {"wait": 0.5}]
    s += [P("open text"), {"wait": 1}, {"click": "right"}, {"wait": 1}]           # crosshair on the NPC
    s += [P("open text"), {"wait": 1}, {"click": "left"}, {"wait": 1}]
    s += [P("open text"), {"wait": 1}, {"look": [0, -80]}, {"click": "right"}, {"wait": 1}, {"click": "left"}, {"wait": 1}]
    s += [P("close"), {"wait": 0.5}] + to_npc()
    s += [P("open text"), {"wait": 1}, {"key": "q"}, {"wait": 1}]                  # empty park slot
    s += [{"server": ["item replace entity {player} hotbar.6 with minecraft:stone 3"]}, {"wait": 0.5}, {"key": "q"}, {"wait": 1}]
    s += [{"server": ["item replace entity {player} hotbar.6 with minecraft:air"]}]
    s += [{"key": "e"}, {"wait": 1}] + shot("in_inventory_key") + [{"key": "Escape"}, {"wait": 1}]
    s += [{"key": "shift"}, {"wait_log": {"pattern": r"in=sneak", "timeout": 5}}, {"wait": 1}] + shot("in_shift_left")
    # ---- movement lock and FOV (same camera every time)
    for mode in ("none", "attr", "walk"):
        s += to_npc() + [P(f"lock {mode}"), P("open text"), {"wait": 1.2}] + shot(f"fov_{mode}") + pos(mode)
        s += [{"key": {"key": "w", "hold": 1.2}}, {"key": {"key": "space", "hold": 0.3}}, {"wait": 0.8}] + pos(mode + "_after")
        s += [P("close"), {"wait": 0.8}] + pos(mode + "_closed")
    s += [P("lock attr")]
    # ---- interruptions
    s += to_npc() + [P("open text"), {"wait": 1}, {"server": ["damage {player} 1 minecraft:generic"]}, {"wait": 1}]
    s += [P("open text"), {"wait": 1}, {"server": ["tp {player} ~ ~ ~1"]}, {"wait": 1}]
    s += [P("open text"), {"wait": 1}, {"server": ["clear {player} minecraft:stone"]}, {"wait": 0.5}]
    s += [P("lock walk"), P("open text"), {"wait": 1}] + pos("walk_before_kick")
    # the session ends by kicking the player while the walk lock is on (PlayerKickEvent / quit must restore it)
    return s


def input_tests():
    """Second pass (after the first run): sneak, clicks on air / NPC without the NPC module's own dialogue in the way,
    FOV with the default fovEffectScale 1.0, toasts and a real boss bar during the dialogue."""
    s = []
    for mode in ("none", "attr"):
        s += [P(f"lock {mode}"), P("open text"), {"wait": 1}, {"key": {"key": "shift", "hold": 0.4}},
              {"wait_log": {"pattern": r"in=sneak", "timeout": 5}}, {"wait": 0.5}] + shot(f"b_shift_{mode}") + [P("close"), {"wait": 0.5}]
    s += [P("lock attr"), P("open text"), {"wait": 1}, {"look": [0, -80]}, {"wait": 0.5},
          {"click": "left"}, {"wait_log": {"pattern": r"in=", "timeout": 4}}, {"wait": 0.5}, {"click": "right"},
          {"wait_log": {"pattern": r"in=", "timeout": 4}}, {"wait": 0.5}, P("close"), {"wait": 0.5}]
    s += to_npc() + [P("open text"), {"wait": 1}, {"click": "left"}, {"wait_log": {"pattern": r"in=", "timeout": 4}},
                     {"wait": 0.5}] + shot("b_left_npc") + [P("close"), {"wait": 0.5}]
    for mode in ("none", "attr", "walk"):
        s += [P(f"lock {mode}"), P("open text"), {"wait": 1.5}] + shot(f"b_fov_{mode}") + pos(mode) + [P("close"), {"wait": 1.5}]
    s += [{"server": ['bossbar add resona:dlgtest "보스 시험 막대"', "bossbar set resona:dlgtest players @a",
                      "bossbar set resona:dlgtest color red"]}, {"wait": 1}]
    s += [P("lock attr"), P("open full"), {"wait": 1},
          {"server": ["rpghud toast {player} quest <c:text>대화 중에 도착한 알림</c:text>"]}, {"wait": 0.4}] + shot("b_toast_during")
    s += [P("close"), {"wait": 0.3}] + shot("b_toast_after_close")
    s += [{"server": ["bossbar remove resona:dlgtest"]}, {"wait": 0.5}]
    return s


def build(w, h, s, create, full):
    g = Gui(w, h, s)
    tag = ""
    steps = setup(g, create)
    steps += layout_shots(tag)
    if full:
        steps += full_tests()
    return {"name": f"dialogue/proto/{w}x{h}_g{s}",
            "client": {"size": f"{w}x{h}", "gui_scale": s, "install_pack": "yes", "render_distance": 6,
                       "lang": "ko_kr", "username": USER},
            "server": {"op": True},
            "steps": steps}


def main():
    runs = [(1280, 720, 2, True, True), (1280, 720, 3, False, False), (1920, 1080, 2, False, False),
            (1920, 1080, 3, False, False), (1920, 1080, 4, False, False)]
    g = Gui(1280, 720, 2)
    doc = {"name": "dialogue/proto/1280x720_g2_inputs", "client": {"size": "1280x720", "gui_scale": 2, "install_pack": "yes",
           "render_distance": 6, "lang": "ko_kr", "username": USER, "options": {"fovEffectScale": "1.0"}},
           "server": {"op": True}, "steps": setup(g, False) + input_tests()}
    out = HERE / "proto_1280x720_g2_inputs.yml"
    out.write_text("# GENERATED by gen_scripts.py (throwaway HUD dialogue prototype)\n"
                   + yaml.safe_dump(doc, allow_unicode=True, sort_keys=False, width=140))
    print(out)
    for w, h, s, create, full in runs:
        doc = build(w, h, s, create, full)
        out = HERE / f"proto_{w}x{h}_g{s}.yml"
        out.write_text("# GENERATED by gen_scripts.py (throwaway HUD dialogue prototype)\n"
                       + yaml.safe_dump(doc, allow_unicode=True, sort_keys=False, width=140))
        print(out)


if __name__ == "__main__":
    main()
