#!/usr/bin/env python3
"""Real-client check of the adventure module (docs/modules/diversity_world.md): world events, treasure maps,
environment puzzles, monster variants and the 모험 수첩 journal.

    python3 tools/client/scripts/gen_adventure_impl.py                       # -> adventure_impl_g2.yml
    python3 tools/client/scripts/gen_adventure_impl.py --part events         # one part only (events|treasure|puzzles|variants|journal)
    python3 tools/client/scripts/gen_adventure_impl.py --join localhost:25587 # a private server copy
    python3 tools/client/session.py --script tools/client/scripts/adventure_impl_g2.yml --deploy-plugin --lock-timeout 6000

One session (1280x720, GUI 2, ko_kr), fresh character through the select screen, lasher level 8 in the fields ring.
Events are started with /rpgadv event start (placed 10-24 blocks away) and ended with `rpgadv event win last` after
the player has earned a share, so the reward lines (share %, first-of-the-day bonus) show in chat.
Captures: resourcepack/build/screens/diversity/world/impl/<part>/.
"""
from __future__ import annotations

import argparse
import random
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
CREATE = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]
FIELDS = (230, 40)          # whispering_fields ring (80..400 around 0,0), away from the hub safe zone
RUSTWOOD = (560, 20)


def me(cmd):
    return f"execute as {{player}} at @s run {cmd}"


def shot(label, clear=True):
    return ([{"clear_chat": None}] if clear else []) + [{"wait": 0.4}, {"screenshot": label}]


def chat_shot(label):
    """Screenshot with the chat open (reward lines stay readable)."""
    return [{"key": "t"}, {"wait": 0.8}, {"screenshot": label}, {"key": "Escape"}, {"wait": 0.5}]


def face(selector, anchor="eyes"):
    return {"server": [me(f"tp @s ~ ~ ~ facing entity {selector} {anchor}")]}


def aim(selector, anchor="feet"):
    """Point the crosshair (from the eyes) at an entity: `anchored eyes` makes `facing` start at the eyes."""
    return f"execute as {{player}} at @s anchored eyes facing entity {selector} {anchor} run tp @s ~ ~ ~ ~ ~"


def near(selector, dx=1.6, dz=1.6, anchor="feet"):
    """Stand next to the entity nearest the player and aim at it (two commands: move, then aim from the eyes;
    `tp ... facing` run as another entity left the camera pitched up in the first run)."""
    return {"server": [f"execute as {{player}} at @s as {selector} at @s run tp {{player}} ~{dx} ~ ~{dz}",
                       aim(selector, anchor)]}


def goto(x, z):
    return {"server": [f"spreadplayers {x} {z} 0 1 false {{player}}"]}


NEAR_MOB = "@e[type=!player,type=!item_display,type=!interaction,type=!text_display,type=!block_display,type=!mannequin,distance=..40,sort=nearest,limit=1]"
NEAR_HIT = "@e[type=interaction,distance=..40,sort=nearest,limit=1]"
NEAR_HIT_CLOSE = "@e[type=interaction,distance=..4,sort=nearest,limit=1]"
NEAR_DISPLAY = "@e[type=item_display,distance=..40,sort=nearest,limit=1]"


def hit_mob(times=4, sel=NEAR_MOB):
    steps = [{"server": [me("effect give @e[type=!player,distance=..40] slowness 20 6 true")]}]
    for _ in range(times):
        # `rotated ~ 0`: a mob looking down would put the player into the ground with ^ ^ ^
        steps += [{"server": [f"execute as {{player}} at @s as {sel} at @s rotated ~ 0 run tp {{player}} ^ ^ ^2.2",
                              aim(sel, "eyes")]},
                  {"wait": 0.5}, {"click": "left"}, {"wait": 0.9}]
    return steps


def setup():
    steps = [{"wait_join": 300}, {"wait": 15}, {"screenshot": "select"}]
    for x, y in CREATE:
        steps += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 3}]
    steps += [{"wait": 6}, {"server": ["rpgtutorial skip {player}"]}, {"wait": 3},
              {"server": ["gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear",
                          "rpgclass setclass {player} lasher", "rpgclass setlevel {player} 8", "clear {player}",
                          "rpgitem give {player} whip_fields 8", "gamemode survival {player}",
                          "effect give {player} saturation 9999 1 true", "effect give {player} resistance 9999 4 true",
                          "effect give {player} regeneration 9999 2 true", "effect clear {player} night_vision"]},
              goto(*FIELDS), {"wait": 3}, {"wait_world": 150}, *shot("in_fields")]
    return steps


def events(skip=()):
    s = []
    # ---- shard fall: 60 s warning, the crystal falls, five shards to harvest (right-click, 2.5 s each)
    s += [{"chat": "/rpgadv event start shard_fall_fields"}, {"wait": 2.5}, *shot("shard_warn_toast", clear=False),
          {"wait": 4}, *shot("shard_warn_compass"), {"wait": 52}, face(NEAR_DISPLAY, "feet"), {"wait": 1.2},
          *shot("shard_falling"), {"wait": 3}, face(NEAR_DISPLAY, "feet"), *shot("shard_landed", clear=False),
          {"server": ["gamemode creative {player}"]}]
    for i in range(5):
        s += [near(NEAR_HIT, 1.8, 1.8), {"wait": 0.6}, {"click": "right"}, {"wait": 1.3}]
        if i == 0:
            s += shot("shard_harvesting", clear=False)
        s += [{"wait": 2.2}]
        if i == 0:
            s += shot("shard_harvested", clear=False)
    s += [{"wait": 2}, *chat_shot("shard_reward_chat"), {"server": ["gamemode survival {player}"]},
          {"server": [me("rpgmob killall 40")]}, {"wait": 2}]

    if "shard" in skip:
        s = []
    # ---- discord invasion: rift, waves, lieutenant; hit a few, then forced win
    s += [goto(FIELDS[0] - 60, FIELDS[1] + 40), {"wait": 3}, {"wait_world": 60},
          {"chat": "/rpgadv event start invasion_fields"}, {"wait": 2.5}, *shot("invasion_toast", clear=False),
          {"wait": 3}, face(NEAR_DISPLAY), {"wait": 1}, *shot("invasion_rift"), {"wait": 4}, *shot("invasion_wave"),
          *hit_mob(5), *shot("invasion_fight", clear=False),
          {"chat": "/rpgadv event win last"}, {"wait": 2}, *chat_shot("invasion_reward_chat"), {"wait": 1}]

    # ---- caravan escort: cart + caravan master walking the route
    s += [] if "caravan" in skip else [goto(FIELDS[0], FIELDS[1] - 80), {"wait": 3}, {"wait_world": 60},
          {"chat": "/rpgadv event start caravan_fields"}, {"wait": 3}, *shot("caravan_toast", clear=False),
          face(NEAR_DISPLAY), {"wait": 1}, *shot("caravan_cart"), {"wait": 8},
          near(NEAR_DISPLAY, 4, 4), {"wait": 1.2}, *shot("caravan_moving"), {"wait": 8},
          near(NEAR_DISPLAY, -5, 3), {"wait": 1.2}, *shot("caravan_side"),
          {"chat": "/adventure"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "caravan_journal_running"},
          {"move": [568, 190]}, {"wait": 1}, {"screenshot": "caravan_journal_tooltip"}, {"key": "Escape"}, {"wait": 1},
          {"chat": "/rpgadv event win last"}, {"wait": 2}, *chat_shot("caravan_reward_chat"),
          {"server": [me("rpgmob killall 40")]}]

    # ---- rare monster
    s += [goto(FIELDS[0] + 40, FIELDS[1] + 90), {"wait": 3}, {"wait_world": 60},
          {"chat": "/rpgadv event start rare_fields"}, {"wait": 3}, *shot("rare_toast", clear=False),
          face(NEAR_MOB), {"wait": 1}, *shot("rare_far"),
          {"server": [f"execute as {{player}} at @s as {NEAR_MOB} at @s run tp {{player}} ^ ^ ^5 facing entity @s eyes"]},
          {"wait": 1.2}, *shot("rare_close"), *hit_mob(4),
          {"chat": "/rpgadv event win last"}, {"wait": 2}, *chat_shot("rare_reward_chat"),
          {"server": [me("rpgmob killall 40")]}]

    # ---- wandering merchant: right-click opens the shop
    s += [] if "merchant" in skip else [{"chat": "/rpgadv event start merchant_oso"}, {"wait": 3}, *shot("merchant_toast", clear=False),
          near("@e[type=mannequin,distance=..40,sort=nearest,limit=1]", 2.2, 2.2, "eyes"), {"wait": 1.5},
          *shot("merchant_npc"), {"click": "right"}, {"wait": 2.5}, {"move": [8, 8]}, {"wait": 0.5},
          {"screenshot": "merchant_shop"}, {"move": [532, 190]}, {"wait": 1}, {"screenshot": "merchant_shop_tooltip"},
          {"key": "Escape"}, {"wait": 1}, *chat_shot("merchant_line_chat"),
          {"chat": "/rpgadv event stop last"}, {"wait": 1}]
    return s


def treasure():
    s = [goto(FIELDS[0] - 20, FIELDS[1] - 20), {"wait": 3}, {"wait_world": 60},
         {"server": ["clear {player}", "rpgitem give {player} treasure_map_fields 1"]}, {"wait": 1},
         {"key": "1"}, {"wait": 0.5}, *shot("map_blank_hand"),
         {"click": "right"}, {"wait": 2.5}, {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "map_unfold_reading"},
         {"key": "Escape"}, {"wait": 1}, *shot("map_unfolded_hand", clear=False),
         {"server": ["clear {player}"]}, {"wait": 0.5}, {"look": [0, 10]},
         {"chat": "/rpgadv map here map_fields"}, {"wait": 1.5}, {"key": "1"},
         {"click": "right"}, {"wait": 2.5}, {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": "map_here_reading"},
         {"key": "Escape"}, {"wait": 1},
         {"server": [me("tp @s ~ ~ ~6.5 0 60")]}, {"wait": 2.5}, *shot("map_near_site", clear=False),
         {"keystate": {"key": "shift", "state": "down"}}, {"wait": 0.4}, {"click": "right"}, {"wait": 1.2},
         *shot("map_digging", clear=False), {"wait": 2.4}, {"keystate": {"key": "shift", "state": "up"}},
         {"wait": 1.5}, {"look": [0, 30]}, *shot("map_chest", clear=False), {"wait": 1},
         # the chest opens on a right-click on its hitbox: loot drops, the claim line goes to chat
         {"server": [aim("@e[type=interaction,distance=..7,sort=nearest,limit=1]", "eyes")]}, {"wait": 0.8},
         {"click": "right"}, {"wait": 1.5}, *shot("map_chest_loot", clear=False), *chat_shot("map_dig_chat"),
         {"server": [me("rpgmob killall 30"), "clear {player}", "rpgitem give {player} whip_fields 8"]}]
    return s


def puzzles(skip=()):
    s = []
    # ---- bell sequence (singing stones): listening stone, then the five bells in order
    bells = [(-9.5, -3.1), (-7.4, -6.7), (-4.1, -9.1), (0, -10), (4.1, -9.1), (9.5, -3.1)]
    order = [2, 0, 3, 5, 4]
    pz = "singing_stones_song"
    s += [{"server": ["gamemode creative {player}"]}, {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 5}, {"wait_world": 60},
          {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 4},
          {"server": [me("tp @s ~ ~3 ~4 facing ~ ~1 ~-10")]}, {"wait": 1.5}, *shot("bells_overview"),
          {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1.5},
          {"server": [me("tp @s ~ ~ ~-2.2")]}, {"wait": 0.6}, {"server": [aim(NEAR_HIT_CLOSE, "eyes")]},
          {"wait": 0.8}, {"click": "right"}, {"wait": 1.5},
          {"server": [me("tp @s ~ ~2 ~3 facing ~ ~-1 ~-12")]}, {"wait": 0.8}, *shot("bells_song_playing", clear=False),
          {"wait": 6}]
    for i, b in enumerate(order):
        bx, bz = bells[b]
        s += [{"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1.3},
              {"server": [me(f"tp @s ~{bx * 0.8:.2f} ~ ~{bz * 0.8 - 6:.2f}")]}, {"wait": 0.6},
              {"server": [aim(NEAR_HIT_CLOSE, "eyes")]}, {"wait": 0.8}]
        if i == 0:
            s += shot("bells_aim", clear=False)
        s += [{"click": "right"}, {"wait": 1.2}]
        if i == 1:
            s += shot("bells_struck", clear=False)
    s += [{"wait": 1.5}, {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1},
          {"server": [me("tp @s ~ ~3 ~4 facing ~ ~1 ~-10")]}, {"wait": 1}, *shot("bells_solved", clear=False),
          *chat_shot("bells_solved_chat")]

    # ---- pressure plates (old mill race)
    plates_steps = len(s)
    plates = [(-4, -2), (-2, 2), (0, -3), (2, 2), (4, -2)]
    pz = "millrace_plates"
    s += [{"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 5}, {"wait_world": 60},
          {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 4},
          {"server": [me("tp @s ~ ~4 ~2 facing ~ ~-1 ~-7")]}, {"wait": 1.5}, *shot("plates_overview"),
          {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1.3},
          {"server": [me("tp @s ~ ~ ~-0.6 facing ~ ~0.8 ~-1")]}, {"wait": 1}, {"click": "right"}, {"wait": 1.5},
          *shot("plates_clue", clear=False), {"key": "Escape"}, {"wait": 0.8}]
    for i, p in enumerate([1, 3, 0, 2, 4]):
        px, pzz = plates[p]
        s += [{"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1.3},
              {"server": [me(f"tp @s ~{px + 0.0:.1f} ~ ~{pzz - 6 + 0.0:.1f} facing ~{px:.1f} ~-1 ~{pzz - 9:.1f}")]},
              {"wait": 1.8}]
        if i == 2:
            s += shot("plates_three_lit", clear=False)
    s += [{"wait": 1.5}, {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1},
          {"server": [me("tp @s ~ ~4 ~2 facing ~ ~-1 ~-7")]}, {"wait": 1}, *shot("plates_solved", clear=False),
          *chat_shot("plates_solved_chat")]

    if "plates" in skip:
        s = s[:plates_steps]
    # ---- light beam (iron oak, rustwood): flip mirrors 0..3 once each
    mirrors = [(-2, 0), (-2, -5), (4, -5), (4, -1)]
    pz = "iron_oak_beam"
    s += [{"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 5}, {"wait_world": 60},
          {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 4},
          {"server": [me("tp @s ~ ~7 ~4 facing ~ ~-1 ~-8")]}, {"wait": 1.5}, *shot("beam_overview")]
    for i, (mx, mz) in enumerate(mirrors):
        s += [{"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1.3},
              {"server": [me(f"tp @s ~{mx + 1.6:.1f} ~ ~{mz - 6 + 1.6:.1f}")]}, {"wait": 0.6},
              {"server": [aim(NEAR_HIT_CLOSE, "eyes")]}, {"wait": 0.8}]
        if i == 0:
            s += shot("beam_aim", clear=False)
        s += [{"click": "right"}, {"wait": 1.2}]
        if i == 0:
            s += [{"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1.2},
                  {"server": [me("tp @s ~ ~7 ~4 facing ~ ~-1 ~-8")]}, {"wait": 1.2}, *shot("beam_one_flip")]
    s += [{"wait": 1}, {"chat": f"/rpgadv puzzle tp {pz}"}, {"wait": 1},
          {"server": [me("tp @s ~ ~7 ~4 facing ~ ~-1 ~-8")]}, {"wait": 1}, *shot("beam_solved", clear=False),
          *chat_shot("beam_solved_chat"), {"server": ["gamemode survival {player}"]}]
    return s


WHITE_VARIANT = "@e[team=resona_adv_white,distance=..40,sort=nearest,limit=1]"


def variant_kill():
    """Kill the white echo rat: real whip hits (it glows, so it is on the resona_adv_white team), then the rest of
    its health as player damage so the kill is the player's (14 whip hits did not finish a level-30 rat)."""
    return [{"server": [me("rpgmob killall 30"), "rpgclass setlevel {player} 30", "clear {player}",
                        "rpgitem give {player} whip_fields 30"]}, {"key": "1"},
            {"chat": "/rpgadv variant spawn echo_rat_white"}, {"wait": 0.8}, *hit_mob(4, WHITE_VARIANT),
            *shot("variant_kill_hit", clear=False),
            {"server": [f"damage {WHITE_VARIANT} 100000 minecraft:player_attack by {{player}}"]}, {"wait": 1.5},
            {"look": [0, 40]}, *shot("variant_kill_drop", clear=False), *chat_shot("variant_kill_chat"),
            {"server": [me("rpgmob killall 30")]}]


def variants():
    s = [goto(FIELDS[0] + 20, FIELDS[1] - 40), {"wait": 3}, {"wait_world": 60}, {"look": [0, 15]},
         {"server": [me("rpgmob spawn echo_rat 4")]}, {"wait": 0.5}, {"server": [me("tp @s ~ ~ ~ ~40 15")]},
         {"chat": "/rpgadv variant spawn echo_rat_white"}, {"wait": 0.5},
         {"server": [me("effect give @e[type=!player,distance=..20] slowness 30 250 true"),
                     me("tp @s ~ ~ ~ ~-20 15")]}, {"wait": 1.5}, *shot("variant_rat_pair", clear=False),
         {"server": [me("rpgmob killall 30")]}, {"wait": 0.5},
         {"server": [me("rpgmob spawn song_boar 8")]}, {"wait": 0.3}, {"server": [me("tp @s ~ ~ ~ ~50 10")]},
         {"chat": "/rpgadv variant spawn song_boar_gilded"}, {"wait": 0.5},
         {"server": [me("effect give @e[type=!player,distance=..20] slowness 30 250 true"),
                     me("tp @s ~ ~ ~ ~-25 10")]}, {"wait": 1.5}, *shot("variant_boar_pair", clear=False),
         {"server": [me("rpgmob killall 30")]}, {"wait": 0.5},
         {"server": [me("rpgmob spawn field_bandit 8")]}, {"wait": 0.3}, {"server": [me("tp @s ~ ~ ~ ~50 5")]},
         {"chat": "/rpgadv variant spawn bandit_duelist"}, {"wait": 0.5},
         {"server": [me("effect give @e[type=!player,distance=..20] slowness 30 250 true"),
                     me("tp @s ~ ~ ~ ~-25 5")]}, {"wait": 1.5}, *shot("variant_bandit_pair", clear=False),
         {"server": [me("rpgmob killall 30")]}, {"wait": 0.5},
         # kill a colour variant for the codex / journal / drop
         {"server": ["rpgclass setlevel {player} 30", "clear {player}", "rpgitem give {player} whip_fields 30"]},
         *variant_kill()]
    # rustwood: soot hound (black wolf) and verdigris ooze
    s += [goto(*RUSTWOOD), {"wait": 3}, {"wait_world": 60}, {"look": [0, 15]},
          {"server": [me("rpgmob spawn cog_hound 16")]}, {"wait": 0.3}, {"server": [me("tp @s ~ ~ ~ ~45 12")]},
          {"chat": "/rpgadv variant spawn cog_hound_soot"}, {"wait": 0.5},
          {"server": [me("effect give @e[type=!player,distance=..20] slowness 30 250 true"),
                      me("tp @s ~ ~ ~ ~-22 12")]}, {"wait": 1.5}, *shot("variant_hound_pair", clear=False),
          {"server": [me("rpgmob killall 30")]}, {"wait": 0.5},
          {"server": [me("rpgmob spawn rust_ooze 16")]}, {"wait": 0.3}, {"server": [me("tp @s ~ ~ ~ ~45 12")]},
          {"chat": "/rpgadv variant spawn rust_ooze_verdigris"}, {"wait": 0.5},
          {"server": [me("effect give @e[type=!player,distance=..20] slowness 30 250 true"),
                      me("tp @s ~ ~ ~ ~-22 12")]}, {"wait": 1.5}, *shot("variant_ooze_pair", clear=False),
          {"server": [me("rpgmob killall 30")]}]
    return s


def journal(tag):
    s = [{"chat": "/adventure"}, {"wait": 2}, {"move": [8, 8]}, {"wait": 0.5}, {"screenshot": f"journal_{tag}_events"}]
    for slot, name in [(9, "treasure"), (18, "puzzles"), (27, "variants")]:
        x, y = 496 + 36 * (slot % 9), 190 + 36 * (slot // 9)
        s += [{"click": {"button": "left", "x": x, "y": y}}, {"wait": 1.8}, {"move": [8, 8]}, {"wait": 0.5},
              {"screenshot": f"journal_{tag}_{name}"}, {"move": [568, 190]}, {"wait": 1},
              {"screenshot": f"journal_{tag}_{name}_tip"}]
    s += [{"move": [496, 190]}, {"wait": 0.8}, {"screenshot": f"journal_{tag}_tab_tip"},
          {"move": [496 + 36 * 8, 190 + 36 * 5]}, {"wait": 0.8}, {"screenshot": f"journal_{tag}_summary_tip"},
          {"key": "Escape"}, {"wait": 1}]
    return s


def build(name, part, join):
    steps = setup()
    if part == "retest3":
        # fourth pass: chest opening, bells and mirrors aimed at their hitboxes from the eyes
        steps += treasure() + puzzles(skip=("plates",)) + [goto(FIELDS[0] + 20, FIELDS[1] - 40), {"wait": 3},
                                                         {"wait_world": 60}, *variant_kill()] + journal("after")
    if part == "retest2":
        # third pass: the shard fall passed in retest; the client was OOM-killed during the invasion
        steps += events(skip=("shard", "caravan", "merchant")) + treasure() + puzzles(skip=("plates",)) + variants() + journal("after")
    if part == "retest":
        # second pass after the first run: what failed there (harvest aim, hits, dig, bells, beam, variants)
        steps += events(skip=("caravan", "merchant")) + treasure() + puzzles(skip=("plates",)) + variants() + journal("after")
    if part in ("all", "journal"):
        steps += journal("fresh")
    if part in ("all", "events"):
        steps += events()
    if part in ("all", "treasure"):
        steps += treasure()
    if part in ("all", "puzzles"):
        steps += puzzles()
    if part in ("all", "variants"):
        steps += variants()
    if part in ("all", "journal", "events", "puzzles", "variants", "treasure"):
        steps += journal("after")
    steps += [{"server": ["gamerule spawn_mobs true", "gamerule advance_time true", "rpgadv event clear"]}]
    client = {"size": "1280x720", "gui_scale": 2, "install_pack": "yes", "render_distance": 5, "lang": "ko_kr", "memory_mb": 1400,
              "username": f"AdvQA{random.randint(10000, 99999)}"}
    if join:
        client["join"] = join
    return {"name": name, "client": client, "server": {"op": True}, "steps": steps}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--part", default="all")
    ap.add_argument("--name", default=None)
    ap.add_argument("--join", default=None)
    ap.add_argument("--out", default=None)
    a = ap.parse_args()
    name = a.name or ("diversity/world/impl" + ("" if a.part == "all" else "/" + a.part))
    doc = build(name, a.part, a.join)
    out = Path(a.out) if a.out else HERE / ("adventure_impl_g2.yml" if a.part == "all" else f"adventure_impl_{a.part}_g2.yml")
    out.write_text("# GENERATED by tools/client/scripts/gen_adventure_impl.py. Do not edit by hand.\n"
                   + yaml.safe_dump(doc, allow_unicode=True, sort_keys=False), encoding="utf-8")
    print(out, len(doc["steps"]), "steps")


if __name__ == "__main__":
    main()
