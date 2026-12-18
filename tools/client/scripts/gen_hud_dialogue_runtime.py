#!/usr/bin/env python3
"""Real-client checks of the HUD dialogue RUNTIME (docs/modules/hud_dialogue.md §15.2, §17): the parts the earlier
runtime runs (resourcepack/build/screens/dialogue/runtime/{hud,input,chat}_1280x720_g2) did not cover.

flow_1280x720_g2:
  B  pause / resume through a feature screen with a way back (Orban -> forge, §6 PAUSED): lock and slot released while
     the forge is up, the box comes back when it closes; a held right click on the NPC does not race through the talk
  C  fast wheel: three notches in a row move the highlight, never confirm (§7.2)
  D  E inventory over the box, a click in it is cancelled
  E  registry target (Garon -> shop, §1): the box ends before the shop opens, lock off
  F  action bar of other code: the box is back within 0.25 s (§10)
  G  toast while talking is held, shows after the close; a real boss bar keeps its row (§10, HudService.blank)
  H  mob target ends the box (§9), I  NPC moved away -> distance (§6.7)
  J  settings menu page 3: the dialogue settings group (§15.2 SettingsMenu)
face_<size>: the 4-row choice box over Mira at the GUI sizes where it covers her face (§8 face-offset), with the
  camera on her body (offset 0) and 0.6 / 1.0 blocks to her right (what `face-offset` would do).

    cd plugin && ./gradlew shadowJar && cd .. && python3 tools/pack/build.py --strict
    python3 tools/client/scripts/gen_hud_dialogue_runtime.py
    python3 tools/client/session.py --script tools/client/scripts/hud_dialogue_runtime_flow.yml --deploy-plugin \\
        --install-pack yes --lock-timeout 6000
    (same with hud_dialogue_runtime_face_g3.yml, hud_dialogue_runtime_face_g4.yml)
Server lines `[hud-dialogue] <player> open / in=... / close reason=...` (debug log, `/rpgdialogue debug on`) and the
`rpgdialogue info` / `attribute ... movement_speed base get` / `data get entity ... SelectedItemSlot` answers in
server.log are the evidence next to the screenshots.
"""
from __future__ import annotations

import time
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
CREATE_G2 = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]   # select screen clicks at 1280x720 GUI 2


def sel(npc: str) -> str:
    return f'@e[type=minecraft:mannequin,limit=1,nbt={{BukkitValues:{{"resona:npc_id":"{npc}"}}}}]'


def pt(w, h, s, x2, y2):
    """A 1280x720 GUI 2 point on a w x h screen at GUI scale s (screens are centred)."""
    return round((w / s / 2 + x2 / 2 - 320) * s), round((h / s / 2 + y2 / 2 - 180) * s)


def probe(tag: str):
    """Server-log evidence: open boxes, the walk-speed attribute base (0 = locked) and the held slot."""
    return [{"server": [f"say probe {tag}", "rpgdialogue info", "attribute {player} minecraft:movement_speed base get",
                        "data get entity {player} SelectedItemSlot"]}, {"wait": 0.6}]


def to_npc(npc, dist=3.0):
    s = sel(npc)
    return [
        {"server": ["gamemode spectator {player}"]},
        {"chat": f"/rpgnpc tp {npc}"},
        {"wait": 4},
        {"server": [f"execute as {{player}} at {s} rotated ~0 0 positioned ^ ^ ^{dist} run tp @s ~ ~0.0 ~ facing entity {s} feet",
                    "execute as {player} at @s run execute if block ~ ~1.6 ~ minecraft:water run tp @s ~ ~1 ~"]},
        {"wait": 1.5},
        {"server": ["gamemode adventure {player}", "effect give {player} minecraft:resistance 600 4 true"]},
        {"wait": 2},
    ]


def aim(npc, right=0.0):
    """Camera on the NPC body (feet + 0.9), moved `right` blocks to the NPC's right as the player sees it."""
    s = sel(npc)
    return [{"server": [
        f"execute at {s} positioned ~ ~0.9 ~ facing entity {{player}} eyes positioned ^{right} ^ ^ run summon minecraft:marker ~ ~ ~ {{Tags:[\"dlgaim\"]}}",
        "execute as {player} at @s run tp @s ~ ~ ~ facing entity @e[type=minecraft:marker,tag=dlgaim,limit=1] feet",
        "kill @e[type=minecraft:marker,tag=dlgaim]"]}, {"wait": 1}]


def prelude(w, h, s):
    steps = [{"wait_join": 700}, {"wait": 15}, {"screenshot": "00_select"}]
    for x2, y2 in CREATE_G2:
        x, y = pt(w, h, s, x2, y2)
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    # the tutorial offer opens as a HUD box after the class pick: leave it (Shift), then skip the tutorial
    back = (w // 2, (h // s // 4 + 8 + 10) * s)
    steps += [{"wait": 5}, {"key": {"key": "shift", "hold": 0.4}}, {"wait": 1},
              {"server": ["rpgtutorial skip {player}", "rpgdialogue close {player}"]}, {"wait": 2},
              {"key": "Escape"}, {"wait": 1.5}, {"click": {"button": "left", "x": back[0], "y": back[1]}}, {"wait": 1},
              {"server": ["gamerule send_command_feedback false", "gamerule spawn_mobs false", "time set noon",
                          "weather clear", "kill @e[type=minecraft:zombie,distance=..80]",
                          "item replace entity {player} hotbar.0 with minecraft:iron_sword",
                          "rpgdialogue debug on"]}, {"wait": 1}]
    return steps


def flow():
    w, h, s = 1280, 720, 2
    st = prelude(w, h, s)
    # ---- B: Orban, held right click, forge (PAUSED) and back
    st += to_npc("orban") + [{"wait_world": 120}, {"clear_chat": None}, {"screenshot": "b0_facing_orban"}]
    st += [{"click": "right"}, {"wait": 0.6}, {"screenshot": "b1_orban_open"}, {"wait": 1.6},
           {"mouse": {"button": "right", "state": "up"}}, {"wait": 0.8}]
    st += probe("B_open")
    st += [{"key": "f"}, {"wait": 0.5}, {"key": "f"}, {"wait": 3.2}, {"screenshot": "b2_orban_greet_choices"},
           {"key": "1"}, {"wait": 0.5}, {"key": "1"}, {"wait": 1.8}, {"screenshot": "b3_orban_work"}]
    # ---- C: fast wheel on the work choices (4 rows): three notches in quick succession
    st += [{"click": {"button": "wheel_down", "hold": 0.01}}, {"click": {"button": "wheel_down", "hold": 0.01}},
           {"click": {"button": "wheel_down", "hold": 0.01}}, {"wait": 0.8}, {"screenshot": "c1_after_fast_wheel"}]
    st += probe("C_wheel")
    st += [{"key": "1"}, {"wait": 0.5}, {"key": "1"}, {"wait": 1.5}, {"screenshot": "b4_forge_paused"}]
    st += probe("B_paused")
    st += [{"key": "Escape"}, {"wait": 1.8}, {"screenshot": "b5_back_from_forge"}]
    st += probe("B_resumed")
    # ---- D: E inventory over the box; a click on a hotbar slot inside it is cancelled
    st += [{"key": "e"}, {"wait": 1}, {"screenshot": "d1_inventory_over_box"},
           {"click": {"button": "left", "x": 496, "y": 494}}, {"wait": 0.6}, {"screenshot": "d2_inventory_click"},
           {"key": "Escape"}, {"wait": 1}, {"screenshot": "d3_after_inventory"}]
    # ---- F: someone else's action bar while the box is up
    st += [{"server": ["title {player} actionbar {\"text\":\"다른 코드의 액션바\",\"color\":\"yellow\"}"]}, {"wait": 0.05},
           {"screenshot": "f1_foreign_actionbar"}, {"wait": 0.5}, {"screenshot": "f2_box_back"}]
    # ---- G: toast held while talking, real boss bar order after the close
    st += [{"server": ["bossbar add resona:dlgtest {\"text\":\"시험 보스 바\"}", "bossbar set resona:dlgtest color red",
                       "bossbar set resona:dlgtest players {player}",
                       "rpghud toast {player} info <c:text>대화 중에 온 알림</c:text>"]},
           {"wait": 1}, {"screenshot": "g1_toast_during"},
           {"key": {"key": "shift", "hold": 0.4}}, {"wait": 0.6}, {"screenshot": "g2_after_close_toast_bars"}]
    st += probe("G_closed")
    st += [{"server": ["bossbar remove resona:dlgtest"]}, {"wait": 2}]
    # ---- E: Garon -> shop (registry target, no way back)
    st += to_npc("garon") + [{"clear_chat": None}, {"click": "right"}, {"wait": 0.3},
                             {"mouse": {"button": "right", "state": "up"}}, {"wait": 2.5}]
    st += [{"key": "f"}, {"wait": 2.5}, {"screenshot": "e1_garon_choices"},
           {"key": "1"}, {"wait": 0.5}, {"key": "1"}, {"wait": 1.5}, {"screenshot": "e2_shop_open"}]
    st += probe("E_shop")
    st += [{"key": "Escape"}, {"wait": 1.5}, {"screenshot": "e3_after_shop"}]
    st += probe("E_after")
    # ---- H: a hostile mob targets the player
    st += [{"server": ["rpgdialogue preview {player} long garon"]}, {"wait": 1.5}, {"screenshot": "h0_before_mob"},
           {"server": ["execute at {player} run summon minecraft:zombie ^ ^ ^-4 {Tags:[\"dlgtest\"],PersistenceRequired:1b}"]},
           {"wait": 2.5}, {"screenshot": "h1_after_mob"},
           {"server": ["kill @e[tag=dlgtest]"]}, {"wait": 1}]
    st += probe("H_target")
    # ---- I: the NPC is moved 12 blocks away (distance check once a second)
    st += [{"wait": 1.5}, {"server": ["rpgdialogue preview {player} long garon"]}, {"wait": 1.5},
           {"server": [f"execute as {sel('garon')} at @s run tp @s ~12 ~ ~"]}, {"wait": 2},
           {"screenshot": "i1_npc_moved_away"},
           {"server": [f"execute as {sel('garon')} at @s run tp @s ~-12 ~ ~"]}, {"wait": 1}]
    st += probe("I_distance")
    # ---- J: settings menu, page 3 = the dialogue group; change the speed once and put it back
    st += settings_pages(w, h, s)
    st += [{"server": ["gamerule send_command_feedback true", "rpgdialogue debug off"]}]
    return {"name": "dialogue/runtime/flow_1280x720_g2",
            "client": {"size": f"{w}x{h}", "gui_scale": s, "install_pack": "yes", "render_distance": 6,
                       "lang": "ko_kr", "username": "DlgFl%05d" % (int(time.time()) % 100000)},
            "server": {"op": True}, "steps": st}


def flow2():
    """Second pass at 1920x1080 GUI 2 (GUI 960x540: a real boss bar below the six HUD rows is still drawn)."""
    w, h, s = 1920, 1080, 2
    st = prelude(w, h, s)
    st += to_npc("orban") + [{"wait_world": 120}, {"clear_chat": None}]
    # K: a held (or stuck) right click on the NPC must not pick a choice
    st += [{"mouse": {"button": "right", "state": "down"}}, {"wait": 2.5}, {"screenshot": "k1_right_held"},
           {"wait": 2.5}, {"mouse": {"button": "right", "state": "up"}}, {"wait": 0.5},
           {"screenshot": "k2_right_released"}]
    st += probe("K_held") + [{"clear_chat": None}]
    # W: single wheel notches move the highlight; then three notches at once (one client frame)
    st += [{"click": {"button": "wheel_down"}}, {"wait": 0.6}, {"screenshot": "w1_wheel_down"},
           {"click": {"button": "wheel_down"}}, {"wait": 0.6}, {"screenshot": "w2_wheel_down2"},
           {"click": {"button": "wheel_up"}}, {"wait": 0.6}, {"screenshot": "w3_wheel_up"},
           {"click": {"button": "wheel_down", "hold": 0.01}}, {"click": {"button": "wheel_down", "hold": 0.01}},
           {"click": {"button": "wheel_down", "hold": 0.01}}, {"wait": 0.6}, {"screenshot": "w4_fast_triple"}]
    st += probe("W_wheel") + [{"clear_chat": None}, {"key": {"key": "shift", "hold": 0.4}}, {"wait": 1.5}]
    # G: toast held while talking, a real boss bar keeps its row below the HUD rows
    st += [{"server": ["rpgdialogue preview {player} long orban"]}, {"wait": 1},
           {"server": ["bossbar add resona:dlgtest {\"text\":\"시험 보스 바\"}", "bossbar set resona:dlgtest color red",
                       "bossbar set resona:dlgtest players {player}"]}, {"wait": 1.5}, {"screenshot": "g0_bar_during"},
           {"server": ["rpghud toast {player} info <c:text>대화 중에 온 알림</c:text>"]},
           {"wait": 1}, {"screenshot": "g1_toast_during"},
           {"key": {"key": "shift", "hold": 0.4}}, {"wait": 0.6}, {"screenshot": "g2_after_close"},
           {"wait": 2.5}, {"screenshot": "g3_after_close_later"},
           {"server": ["bossbar remove resona:dlgtest"]}, {"wait": 1}]
    st += settings_pages(w, h, s)
    st += [{"server": ["gamerule send_command_feedback true", "rpgdialogue debug off"]}]
    return {"name": "dialogue/runtime/flow2_1920x1080_g2",
            "client": {"size": f"{w}x{h}", "gui_scale": s, "install_pack": "yes", "render_distance": 6,
                       "lang": "ko_kr", "username": "DlgFm%05d" % (int(time.time()) % 100000)},
            "server": {"op": True}, "steps": st}


def settings_pages(w, h, s):
    """J: settings menu pages 2 and 3 (chest 5 rows centred: slot 41 = next page, slot 3 = first value button).
    The command is typed in ASCII (/menu settings): the QA client cannot type Hangul into chat."""
    gx, gy = (w // s - 176) // 2, (h // s - 204) // 2
    nxt = ((gx + 8 + 5 * 18 + 8) * s, (gy + 18 + 4 * 18 + 8) * s)
    val = ((gx + 8 + 3 * 18 + 8) * s, (gy + 18 + 8) * s)
    return [{"clear_chat": None}, {"chat": "/menu settings"}, {"wait": 2}, {"screenshot": "j0_settings_p1"},
            {"click": {"button": "left", "x": nxt[0], "y": nxt[1]}}, {"wait": 1}, {"screenshot": "j1_settings_p2"},
            {"click": {"button": "left", "x": nxt[0], "y": nxt[1]}}, {"wait": 1}, {"move": list(val)}, {"wait": 1},
            {"screenshot": "j2_settings_p3"},
            {"click": {"button": "left", "x": val[0], "y": val[1]}}, {"wait": 1}, {"screenshot": "j3_value_clicked"},
            {"key": "Escape"}, {"wait": 1}, {"server": ["execute as {player} run 대화설정 속도 보통"]}, {"wait": 1}]


def settings_only():
    w, h, s = 1920, 1080, 2
    st = prelude(w, h, s) + settings_pages(w, h, s)
    st += [{"server": ["gamerule send_command_feedback true", "rpgdialogue debug off"]}]
    return {"name": "dialogue/runtime/settings_1920x1080_g2",
            "client": {"size": f"{w}x{h}", "gui_scale": s, "install_pack": "yes", "render_distance": 6,
                       "lang": "ko_kr", "username": "DlgSt%05d" % (int(time.time()) % 100000)},
            "server": {"op": True}, "steps": st}


def face(w, h, s):
    """Where the NPC's face lands next to the box and the choice box (hud.yml face-offset, §4.3).

    Orban stands on a flat smithy floor (Mira's plaza edge is water: the player bobbed and the aim drifted). Shot 1 is
    the real open path: the player looks 120 degrees away, the box opens and the server turns the camera to the NPC
    body (face-offset as configured). Shots 2-3 aim by hand at the body moved 0.6 / 1.0 blocks to the NPC's right, i.e.
    what face-offset 0.6 / 1.0 would do. F finishes the typing so the choice box is up."""
    st = prelude(w, h, s) + to_npc("orban", 3.0) + [{"wait_world": 120}, {"clear_chat": None}]
    st += [{"server": ["execute as {player} at @s run tp @s ~ ~ ~ ~120 0"]}, {"wait": 1},
           {"server": ["rpgdialogue preview {player} many orban"]}, {"wait": 1}, {"key": "f"}, {"wait": 1.5},
           {"screenshot": "01_real_open"}, {"key": {"key": "shift", "hold": 0.4}}, {"wait": 1.5}]
    for i, right in enumerate((0.6, 1.0)):
        tag = f"{i + 2:02d}_offset_{str(right).replace('.', '')}"
        st += aim("orban", right) + [{"server": ["rpgdialogue preview {player} many orban"]}, {"wait": 1},
                                     {"key": "f"}, {"wait": 1.5},
                                     {"screenshot": tag}, {"key": {"key": "shift", "hold": 0.4}}, {"wait": 1.5}]
    st += [{"server": ["gamerule send_command_feedback true", "rpgdialogue debug off"]}]
    return {"name": f"dialogue/runtime/face_{w}x{h}_g{s}",
            "client": {"size": f"{w}x{h}", "gui_scale": s, "install_pack": "yes", "render_distance": 6,
                       "lang": "ko_kr", "username": "DlgFc%05d" % (int(time.time()) % 100000)},
            "server": {"op": True}, "steps": st}


def write(doc, name):
    out = HERE / name
    text = "# GENERATED by tools/client/scripts/gen_hud_dialogue_runtime.py - HUD dialogue runtime in the real client.\n"
    text += yaml.safe_dump(doc, sort_keys=False, allow_unicode=True, width=1000000)
    out.write_text(text.replace("clear_chat: null", "clear_chat"))
    print(out.relative_to(ROOT), len(doc["steps"]), "steps")


def main():
    write(flow(), "hud_dialogue_runtime_flow.yml")
    write(flow2(), "hud_dialogue_runtime_flow2.yml")
    write(settings_only(), "hud_dialogue_runtime_settings.yml")
    write(face(1280, 720, 3), "hud_dialogue_runtime_face_g3.yml")
    write(face(1280, 960, 4), "hud_dialogue_runtime_face_g4.yml")


if __name__ == "__main__":
    main()
