#!/usr/bin/env python3
"""Integration check of the HUD dialogue (docs/modules/hud_dialogue.md): ART pieces + RUNTIME + the real content paths,
in the real 26.4 client. Screens land in resourcepack/build/screens/dialogue/int/<run>/.

main_1280x720_g2 (everything):
  T  tutorial offer at character creation (deckhand portrait), skip -> HUD yes/no without a portrait
  A  Orban (hub NPC with a portrait), first meeting -> greet choices -> a two-page line (hammer) with typewriter + F skip,
     E inventory / Escape pause menu / W walk / wheel / Q mid-dialogue, Shift leaves
  B  hit during the dialogue (damage), C  teleport during the dialogue
  Q  Mira: first meeting, then the quest offer (tut_first_day) through "다른 용건" -> offer pages -> card -> accept,
     then the quest's talk scene at Orban
  P  multi-page preview line: typewriter frames, F completes, F next page
  G  combat keys: stance (F) before talking, the dialogue drops it, after the close F + 1 work again
  L  bright room at noon / dark room at midnight / the plaza at night (real NPC talk each)
  R  logout mid-dialogue (transfer = quit + join) and rejoin: lock and slot restored, HUD normal, combat keys work
size runs (<size>_g<scale>): tutorial offer, Orban typing + choices + hammer page, quest card, no-portrait, 6 choices,
  confirm, night.

Runs on the private server copy (port 25597, accepts-transfers=true):
    python3 tools/client/scripts/gen_hud_dialogue_int.py
    python3 <scratch>/psession.py --script tools/client/scripts/hud_dialogue_int_main.yml --install-pack yes \\
        --pack <pack zip> --lock-timeout 6000
Evidence next to the screenshots: server.log lines `[hud-dialogue] <player> open / in=... / close reason=...` and the
probe answers (`rpgdialogue info`, movement_speed base, abilities.walkSpeed, SelectedItemSlot, BukkitValues).
"""
from __future__ import annotations

import sys
import time
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
from gen_hud_dialogue_runtime import CREATE_G2, pt, sel, to_npc  # noqa: E402

PORT = 25597
GAME_DIR = "/tmp/claude-0/s/759015016384/scratchpad/int/client-game"


def probe(tag: str):
    return [{"server": [f"say probe {tag}", "rpgdialogue info",
                        "attribute {player} minecraft:movement_speed base get",
                        "data get entity {player} abilities.walkSpeed",
                        "data get entity {player} SelectedItemSlot",
                        "data get entity {player} Pos"]}, {"wait": 0.6}]


def shot(name, wait=0.0):
    return ([{"wait": wait}] if wait else []) + [{"screenshot": name}]


def key(k, wait=0.35):
    return [{"key": k}, {"wait": wait}]


def pick(n, wait=1.2):
    """Number key twice: highlight, then confirm (the second press after the 4-tick gap)."""
    return [{"key": str(n)}, {"wait": 0.45}, {"key": str(n)}, {"wait": wait}]


def shift(wait=1.2):
    return [{"key": {"key": "shift", "hold": 0.4}}, {"wait": wait}]


def talk(wait=0.45):
    """Right click on the NPC in front (released at once)."""
    return [{"click": "right"}, {"wait": wait}]


def prelude(w, h, s, tag="t"):
    """Join, create a character, the tutorial offer (HUD, deckhand), skip it through the HUD yes/no."""
    st = [{"wait_join": 700}, {"server": ["rpgdialogue debug on", "gamerule send_command_feedback false"]},
          {"wait": 14}, {"screenshot": "00_select"}]
    for x2, y2 in CREATE_G2:
        x, y = pt(w, h, s, x2, y2)
        st += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    # offer = 2 pages; the skip question = 2 pages. F only while WAITING (an F in CHOOSING confirms the highlight)
    st += [{"wait_log": {"source": "server", "pattern": r"\[hud-dialogue\] \S+ open", "timeout": 40}}, {"wait": 0.5},
           {"screenshot": f"{tag}1_tutorial_offer_typing"}, {"wait": 3.5}] + shot(f"{tag}1b_tutorial_offer_p1")
    st += key("f", 4.0) + shot(f"{tag}2_tutorial_offer_choices")
    st += [{"key": "3"}, {"wait": 0.6}] + shot(f"{tag}3_tutorial_skip_highlight") + [{"key": "3"}, {"wait": 3.5}]
    st += shot(f"{tag}4_skip_confirm_noportrait_p1") + key("f", 3.5) + shot(f"{tag}4b_skip_confirm_choices")
    st += [{"key": "1"}, {"wait": 0.6}] + shot(f"{tag}4c_skip_confirm_highlight") + [{"key": "1"}, {"wait": 2.5}]
    st += shot(f"{tag}5_after_skip")
    back = (w // 2, (h // s // 4 + 8 + 10) * s)
    st += [{"key": "Escape"}, {"wait": 1.5}, {"click": {"button": "left", "x": back[0], "y": back[1]}}, {"wait": 1},
           {"server": ["gamerule spawn_mobs false", "time set noon", "weather clear",
                       "kill @e[type=minecraft:zombie,distance=..80]",
                       "effect give {player} minecraft:resistance 1200 4 true"]}, {"wait": 1}]
    return st


def client(w, h, s, user):
    return {"size": f"{w}x{h}", "gui_scale": s, "install_pack": "yes", "render_distance": 4, "lang": "ko_kr",
            "username": user, "join": f"localhost:{PORT}", "game_dir": GAME_DIR, "memory_mb": 1024}


def orban_basic(tag="a", pick_hammer=True):
    """First meeting with Orban: typing, wait arrow, greet choices, the two-page hammer line."""
    st = to_npc("orban") + [{"wait_world": 120}, {"clear_chat": None}, {"key": "1"}, {"wait": 0.5}]
    st += shot(f"{tag}0_facing_orban")
    st += talk(0.5) + shot(f"{tag}1_orban_first_typing") + [{"wait": 2.2}] + shot(f"{tag}2_orban_first_wait")
    st += key("f", 0.6) + shot(f"{tag}3_orban_greet_typing") + [{"wait": 3}] + shot(f"{tag}4_orban_greet_choices")
    st += probe(f"{tag}_greet")
    st += [{"key": "2"}, {"wait": 0.5}] + shot(f"{tag}5_choice2_highlight")
    if not pick_hammer:
        return st
    st += [{"key": "2"}, {"wait": 0.7}] + shot(f"{tag}6_hammer_p1_typing") + key("f", 0.6) + shot(f"{tag}7_hammer_p1_full")
    st += key("f", 0.5) + shot(f"{tag}8_hammer_next") + [{"wait": 3}] + shot(f"{tag}9_hammer_next_full")
    return st


def sec_a(w, h, s):
    st = []
    # ---- A: Orban + inputs mid-dialogue
    st += orban_basic("a")
    st += key("f", 0.6) + [{"wait": 3}] + shot("a10_back_to_greet")
    st += [{"key": "e"}, {"wait": 1}] + shot("a12_inventory_over_box")
    st += [{"click": {"button": "left", "x": 496, "y": 494}}, {"wait": 0.6}] + shot("a13_inventory_click_cancelled")
    st += [{"key": "Escape"}, {"wait": 1}] + shot("a14_after_inventory")
    st += probe("A_before_walk")
    st += [{"key": {"key": "w", "hold": 1.2}}, {"key": "space"}, {"wait": 0.8}] + shot("a15_after_w_jump")
    st += probe("A_after_walk")
    st += [{"click": {"button": "wheel_down"}}, {"wait": 0.6}] + shot("a16_wheel_down")
    st += [{"key": "q"}, {"wait": 0.5}, {"key": "7"}, {"wait": 0.5}] + shot("a17_q_and_7")
    st += [{"key": "Escape"}, {"wait": 1}] + shot("a18_pause_menu_over_box")
    back = (w // 2, (h // s // 4 + 8 + 10) * s)
    st += [{"click": {"button": "left", "x": back[0], "y": back[1]}}, {"wait": 1}] + shot("a19_back_from_pause")
    st += shift(1.2) + shot("a20_after_shift_close") + probe("A_closed")
    return st


def sec_b(w, h, s):
    st = []
    # ---- B: hit while talking (re-aim first: the pause-menu click turned the camera)
    st += to_npc("orban") + [{"wait": 1.5}] + talk(2.5) + shot("b1_open_before_hit")
    st += [{"server": ["damage {player} 1 minecraft:generic"]}, {"wait": 0.8}] + shot("b2_after_hit") + probe("B_hit")
    return st


def sec_c(w, h, s):
    st = []
    # ---- C: teleport while talking
    st += to_npc("orban") + [{"wait": 1.5}] + talk(2.5) + shot("c1_open_before_tp")
    st += [{"server": ["execute as {player} at @s run tp @s ~ ~ ~0.6"]}, {"wait": 0.8}] + shot("c2_after_tp")
    st += probe("C_tp")
    return st


def sec_q(w, h, s):
    st = []
    # ---- Q: Mira, first meeting, then the quest offer
    st += to_npc("mira") + [{"wait_world": 60}, {"clear_chat": None}] + talk(2.5) + shot("q1_mira_first")
    st += key("f", 0.6) + [{"wait": 3.5}] + shot("q2_mira_first2_choices")
    st += pick(3, 3) + shot("q3_mira_alone") + key("f", 1.5) + shot("q4_mira_closed")
    st += [{"wait": 1.5}] + talk(3) + shot("q5_mira_greet_choices")
    st += pick(4, 1.2) + shot("q6_more_page")
    st += pick(1, 0.6) + shot("q7_offer_typing") + [{"wait": 3}] + shot("q8_offer_p1")
    for i in range(2, 5):   # 3 text pages, then the card page with the choices
        st += key("f", 0.5) + [{"wait": 3}] + shot(f"q9_offer_p{i}")
    st += probe("Q_offer")
    st += pick(1, 1.5) + shot("q10_after_accept") + probe("Q_accepted")
    st += [{"wait": 2}] + to_npc("orban") + [{"wait": 1.5}] + talk(3) + shot("q11_orban_with_quest_talk")
    st += pick(4, 0.8) + shot("q12_quest_talk_scene") + [{"wait": 3}] + shot("q13_quest_talk_full")
    st += key("f", 0.5) + [{"wait": 3}] + shot("q14_quest_talk_p2") + key("f", 1.5) + shot("q15_quest_talk_closed")
    return st


def sec_p(w, h, s):
    st = []
    # ---- P: multi-page line: typewriter frames, F completes the page, F turns it
    st += [{"server": ["rpgdialogue preview {player} long orban"]}, {"wait": 0.25}] + shot("p1_type_t025")
    st += shot("p2_type_t06", 0.3) + key("f", 0.4) + shot("p3_skip_full") + key("f", 0.35) + shot("p4_page2_typing")
    st += [{"wait": 2.5}] + shot("p5_page2_full") + probe("P_long") + key("f", 0.4) + [{"wait": 2.5}]
    st += shot("p6_page3_end") + key("f", 1.0) + shot("p7_closed")
    return st


def sec_g(w, h, s):
    st = []
    # ---- G: combat keys around the dialogue (class weapon in hotbar slot 8 = the stance anchor)
    st += to_npc("orban") + [{"wait": 1}, {"key": "8"}, {"wait": 0.5}, {"key": "f"}, {"wait": 1.2}]
    st += shot("g1_stance_on_before_talk") + talk(2.5) + shot("g2_talk_from_stance") + probe("G_talk")
    st += shift(1.5) + shot("g3_closed") + probe("G_closed")
    st += [{"key": "f"}, {"wait": 1.2}] + shot("g4_f_after_close")
    st += [{"key": "1"}, {"wait": 0.5}] + shot("g5_skill1_after_close") + [{"wait": 1.5}] + shot("g6_skill1_later")
    st += [{"key": "f"}, {"wait": 1}] + shot("g7_stance_off")
    return st


def offer_to_card(tag):
    """Quest offer opened: 3 text pages (typing, F turns), then the card page with accept / decline."""
    st = [{"wait": 0.6}] + shot(f"{tag}_typing") + [{"wait": 3}]
    for i in range(2, 5):
        st += key("f", 0.5) + [{"wait": 3}]
    return st + shot(f"{tag}_card")


def sec_q2(w, h, s):
    """Quest offer with Mira already met: decline (back to her greet), accept, the second offer, Orban's talk scene."""
    st = to_npc("mira") + [{"wait_world": 60}, {"clear_chat": None}] + talk(3) + shot("v1_mira_greet_choices")
    st += pick(4, 1.2) + shot("v2_more_page") + pick(1, 0) + offer_to_card("v3_letter_offer")
    st += [{"key": "2"}, {"wait": 0.6}] + shot("v4_decline_highlight") + [{"key": "2"}, {"wait": 1.5}]
    st += shot("v5_after_decline") + [{"wait": 2.5}] + shot("v5b_after_decline_full") + probe("V_declined")
    st += pick(4, 1.2) + pick(1, 0) + offer_to_card("v6_letter_offer_again")
    st += pick(1, 1.5) + shot("v7_after_accept") + [{"server": ["rpgquest list {player}"]}] + probe("V_accepted")
    st += [{"wait": 1.5}] + shift(1.5) + talk(3) + shot("v8_mira_greet_after_accept")
    st += pick(4, 0) + offer_to_card("v9_tut_offer") + pick(1, 1.5) + shot("v10_tut_accepted")
    st += [{"server": ["rpgquest list {player}"]}, {"wait": 1}] + shift(1.5)
    st += to_npc("orban") + [{"wait": 1.5}] + talk(3) + shot("v11_orban_with_quest_talk")
    st += pick(4, 0.8) + shot("v12_quest_talk_typing") + [{"wait": 3}] + shot("v13_quest_talk_p1")
    st += key("f", 0.5) + [{"wait": 3}] + shot("v14_quest_talk_p2") + key("f", 1.5) + shot("v15_quest_talk_closed")
    st += probe("V_talk_done")
    return st


def sec_l(w, h, s):
    return lighting(w, h, s)


def sec_r(w, h, s):
    return rejoin(w, h, s)


SECTIONS = {"v": sec_q2, "a": sec_a, "b": sec_b, "c": sec_c, "q": sec_q, "p": sec_p, "g": sec_g, "l": sec_l, "r": sec_r}


def existing_prelude(w, h, s):
    """Join with a character that already exists on the server: play it from the select screen."""
    x, y = pt(w, h, s, 640, 371)
    return [{"wait_join": 700}, {"server": ["rpgdialogue debug on", "gamerule send_command_feedback false"]},
            {"wait": 14}, {"screenshot": "00_select_existing"}, {"click": {"button": "left", "x": x, "y": y}},
            {"wait": 6}, {"wait_world": 120},
            {"server": ["gamerule spawn_mobs false", "time set noon", "weather clear",
                        "kill @e[type=minecraft:zombie,distance=..80]",
                        "effect give {player} minecraft:resistance 1200 4 true"]}, {"wait": 1}]


def main_run(sections="abcqpglr", user=None, existing=False, name="main_1280x720_g2"):
    """The 1280x720 GUI 2 checks; `sections` picks a subset (runs that crash are resumed with the rest)."""
    w, h, s = 1280, 720, 2
    st = existing_prelude(w, h, s) if existing else prelude(w, h, s)
    # meet Orban once (his first line opens on the first talk; Shift leaves, the next talk opens the greet choices)
    if "a" not in sections:
        st += to_npc("orban") + [{"wait_world": 120}] + talk(2.5) + shift(1.5)
    for k in sections:
        st += SECTIONS[k](w, h, s)
    st += [{"server": ["gamerule send_command_feedback true", "rpgdialogue debug off"]}]
    return {"name": f"dialogue/int/{name}",
            "client": client(w, h, s, user or "DlgIn%05d" % (int(time.time()) % 100000)),
            "server": {"op": True}, "steps": st}


def room(block, light):
    o = sel("orban")
    cmds = [f"execute at {o} positioned ~ ~40 ~ run fill ~-4 ~-1 ~-4 ~4 ~5 ~4 minecraft:{block} hollow"]
    if light:
        cmds.append(f"execute at {o} positioned ~ ~40 ~ run fill ~-3 ~5 ~-3 ~3 ~5 ~3 minecraft:sea_lantern")
    cmds += [f"execute as {o} at @s run tp @s ~ ~40 ~",
             f"execute as {{player}} at {o} rotated ~0 0 positioned ^ ^ ^3 run tp @s ~ ~ ~ facing entity {o} feet"]
    return cmds


def lighting(w, h, s):
    o = sel("orban")
    st = to_npc("orban") + [{"wait": 1}, {"server": ["gamemode spectator {player}"] + room("white_concrete", True)},
                            {"wait": 2}, {"server": ["gamemode adventure {player}"]}, {"wait": 2}]
    st += [{"clear_chat": None}] + talk(3.0) + shot("l1_bright_room_noon")
    st += shift(1.5) + [{"server": ["time set midnight", f"execute at {o} run fill ~-4 ~-1 ~-4 ~4 ~5 ~4 minecraft:black_concrete hollow"]},
                        {"wait": 2}]
    st += talk(3.0) + shot("l2_dark_room_midnight") + shift(1.2)
    st += [{"server": ["rpgdialogue preview {player} card orban"]}, {"wait": 3}] + key("f", 1.5) + shot("l3_dark_room_card")
    st += shift(1.5) + [{"server": [f"execute at {o} run fill ~-4 ~-1 ~-4 ~4 ~5 ~4 minecraft:air",
                                    f"execute as {o} at @s run tp @s ~ ~-40 ~"]}, {"wait": 1}]
    st += to_npc("orban") + [{"wait": 2}] + talk(3.0) + shot("l4_smithy_midnight")
    st += shift(1.5) + to_npc("mira") + [{"wait": 2}] + talk(3.0) + shot("l5_plaza_midnight")
    st += shift(1.5) + [{"server": ["time set noon"]}, {"wait": 1}]
    return st


def rejoin(w, h, s):
    st = to_npc("orban") + [{"wait": 1}, {"key": "1"}, {"wait": 0.5}] + talk(3) + shot("r1_open_before_logout")
    st += probe("R_locked") + [{"server": [f"transfer localhost {PORT} {{player}}"]}]
    st += [{"wait_log": {"source": "server", "pattern": r"\[hud-dialogue\] \S+ close reason=(quit|unload|kick)", "timeout": 20}},
           {"wait_log": {"source": "server", "pattern": r"logged in with entity id", "timeout": 120}}, {"wait": 12}]
    st += shot("r2_after_rejoin_select")
    x, y = pt(w, h, s, 640, 371)
    st += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 6}, {"wait_world": 90}] + shot("r3_back_in_world")
    st += probe("R_rejoined") + [{"server": ["data get entity {player} BukkitValues"]}, {"wait": 0.5}]
    st += [{"key": "8"}, {"wait": 0.5}, {"key": "f"}, {"wait": 1.2}] + shot("r4_stance_after_rejoin")
    st += [{"key": "1"}, {"wait": 0.6}] + shot("r5_skill_after_rejoin") + [{"key": "f"}, {"wait": 1}]
    st += [{"key": {"key": "w", "hold": 1.0}}, {"wait": 0.5}] + probe("R_walks") + shot("r6_walked")
    return st


def size_run(w, h, s):
    # Orban up to the highlighted choice, then Shift: confirming a service choice can open its station container
    # (reforge) and leave it over every later shot; paging is covered by the "long" preview below
    st = prelude(w, h, s) + orban_basic("a", pick_hammer=False) + shift(1.5) + shot("a10_after_leave")
    for scene, tag in (("card", "c1_quest_card"), ("noportrait", "c2_noportrait"), ("many", "c3_many_choices"),
                       ("confirm", "c4_confirm")):
        st += [{"server": [f"rpgdialogue preview {{player}} {scene} orban"]}, {"wait": 3}]
        if scene == "card":
            st += key("f", 1.5)
        st += shot(tag)
        if scene == "many":
            st += pick(4, 1.0) + shot("c3b_many_page2")
        st += shift(1.2)
    st += [{"server": ["rpgdialogue preview {player} long orban"]}, {"wait": 0.5}] + shot("c5_long_typing")
    st += key("f", 0.5) + shot("c6_long_p1") + key("f", 2.5) + shot("c7_long_p2") + key("f", 2.5) + shot("c8_long_p3_end")
    st += key("f", 1.2)
    st += [{"server": ["time set midnight"]}, {"wait": 2}] + talk(3.0) + shot("n1_night_orban")
    st += shift(1.2) + [{"server": ["time set noon", "gamerule send_command_feedback true", "rpgdialogue debug off"]}]
    return {"name": f"dialogue/int/size_{w}x{h}_g{s}",
            "client": client(w, h, s, "DlgSz%05d" % (int(time.time() + w + s) % 100000)),
            "server": {"op": True}, "steps": st}


def write(doc, name):
    out = HERE / name
    text = "# GENERATED by tools/client/scripts/gen_hud_dialogue_int.py - HUD dialogue integration in the real client.\n"
    text += yaml.safe_dump(doc, sort_keys=False, allow_unicode=True, width=1000000)
    out.write_text(text.replace("clear_chat: null", "clear_chat"))
    print(out.relative_to(ROOT), len(doc["steps"]), "steps")


def main():
    write(main_run(), "hud_dialogue_int_main.yml")
    # resumed passes on the private server with the character DlgIn28816 created by main2 (runs were OOM-killed)
    write(main_run("pgq", "DlgIn28816", True, "main2_pgq_1280x720_g2"), "hud_dialogue_int_main2_pgq.yml")
    write(main_run("v", "DlgIn28816", True, "main3_v_1280x720_g2"), "hud_dialogue_int_main3_v.yml")
    write(main_run("lr", "DlgIn28816", True, "main4_lr_1280x720_g2"), "hud_dialogue_int_main4_lr.yml")
    for w, h, s in ((1280, 720, 3), (1920, 1080, 2), (1920, 1080, 3), (1920, 1080, 4), (1280, 960, 4)):
        write(size_run(w, h, s), f"hud_dialogue_int_{w}x{h}_g{s}.yml")


# ---- final pass (short runs: the long ones were OOM-killed around minute 6) --------------------------------------
FIN_USER = "DlgFin01"


def sec_far(w, h, s):
    """Walking away mid-dialogue = a teleport out of range: the box closes with the distance line, lock released."""
    st = to_npc("orban") + [{"wait": 1.5}] + talk(2.5) + shot("d1_open_before_far_tp")
    st += [{"server": ["execute as {player} at @s run tp @s ^ ^ ^-14"]}, {"wait": 1.5}] + shot("d2_after_far_tp")
    st += probe("D_far") + [{"key": {"key": "w", "hold": 0.8}}, {"wait": 0.4}] + probe("D_far_walks")
    return st


def sec_a_tail(w, h, s):
    """The end of A (fin1 was OOM-killed there): wheel, Q and 7, Escape pause menu over the box, Shift leaves."""
    st = to_npc("orban") + [{"wait_world": 120}, {"clear_chat": None}] + talk(3) + shot("e1_orban_greet")
    st += [{"click": {"button": "wheel_down"}}, {"wait": 0.6}] + shot("e2_wheel_down")
    st += [{"key": "q"}, {"wait": 0.5}, {"key": "7"}, {"wait": 0.5}] + shot("e3_q_and_7")
    st += [{"key": "Escape"}, {"wait": 1}] + shot("e4_pause_menu_over_box")
    back = (w // 2, (h // s // 4 + 8 + 10) * s)
    st += [{"click": {"button": "left", "x": back[0], "y": back[1]}}, {"wait": 1}] + shot("e5_back_from_pause")
    st += probe("E_before_close") + shift(1.2) + shot("e6_after_shift_close") + probe("E_closed")
    return st


def sec_mira_first(w, h, s):
    st = to_npc("mira") + [{"wait_world": 60}, {"clear_chat": None}] + talk(2.5) + shot("m1_mira_first")
    st += key("f", 0.6) + [{"wait": 3.5}] + shot("m2_mira_first2_choices")
    st += pick(3, 3) + shot("m3_mira_alone") + key("f", 1.5) + shot("m4_mira_closed")
    return st


def fin_run(tag, parts, existing, shared=False):
    """shared=True: the shared test server (port 25565, no transfers, so no rejoin section there)."""
    w, h, s = 1280, 720, 2
    st = existing_prelude(w, h, s) if existing else prelude(w, h, s)
    for f in parts:
        st += f(w, h, s)
    st += [{"server": ["gamerule send_command_feedback true", "rpgdialogue debug off"]}]
    cl = client(w, h, s, FIN_USER)
    if shared:
        cl.update(join="localhost:25565", game_dir=GAME_DIR + "2", memory_mb=1024)
    return {"name": f"dialogue/int/fin{tag}_1280x720_g2", "client": cl, "server": {"op": True}, "steps": st}


def fin_main():
    shared = "--shared" in sys.argv
    sfx = "_shared" if shared else ""
    write(fin_run("1", [sec_a], False, shared), f"hud_dialogue_int_fin1{sfx}.yml")
    write(fin_run("2", [sec_a_tail, sec_b, sec_c, sec_far, sec_mira_first, sec_q2], True, shared), f"hud_dialogue_int_fin2{sfx}.yml")
    # p + g were captured before the client was OOM-killed in the lighting rooms (fin3a); lighting is its own run
    write(fin_run("3pg", [sec_p, sec_g], True, shared), f"hud_dialogue_int_fin3pg{sfx}.yml")
    write(fin_run("3", [sec_l], True, shared), f"hud_dialogue_int_fin3{sfx}.yml")
    for w, h, sc in ((1280, 720, 3), (1920, 1080, 2), (1920, 1080, 3), (1920, 1080, 4), (1280, 960, 4)):
        doc = size_run(w, h, sc)
        doc["name"] = doc["name"].replace("/size_", "/fsize_")
        if shared:
            doc["client"].update(join="localhost:25565", game_dir=GAME_DIR + "2", memory_mb=1024)
        write(doc, f"hud_dialogue_int_fsize{sfx}_{w}x{h}_g{sc}.yml")
    # rejoin needs transfers (private server copy only); a fresh character so it does not depend on fin1
    doc = fin_run("4", [sec_r], False)
    doc["client"]["username"] = "DlgFin04"
    write(doc, "hud_dialogue_int_fin4.yml")

if __name__ == "__main__":
    fin_main() if "--fin" in sys.argv else main()
