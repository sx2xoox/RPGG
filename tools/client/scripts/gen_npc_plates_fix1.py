#!/usr/bin/env python3
"""Real-client check of the plate fixes after the art director's review (screens/npc/plates/critic1):
training yard and dummy pad (dummy plates only in bands A/B, overlap pass), market stalls (stall profile: A/B lifted
over the counter props, C hung as a sign in front of the awning, D off) from the front, side, diagonal and the raised
plaza, shrine near plate from 4-8 blocks, harbour neighbours (lu / mira / bao), stacked loot labels and the set gem,
live DPS row, and the NPCs the first review could not reach. Same camera commands as the review where a shot is a
before/after pair.

    python3 tools/client/scripts/gen_npc_plates_fix1.py                   # -> npc_plates_fix1_g2.yml
    python3 tools/client/scripts/gen_npc_plates_fix1.py --fov 90 --part short --name npc/plates/fix1/fov90
    python3 tools/client/session.py --script tools/client/scripts/npc_plates_fix1_g2.yml --deploy-plugin --lock-timeout 6000
"""
from __future__ import annotations

import argparse
import random
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
CREATE = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]


def me(cmd):
    return f"execute as {{player}} at @s run {cmd}"


def shot(label):
    return [{"clear_chat": None}, {"wait": 0.4}, {"screenshot": label}]


def npc_view(npc, right, up, back, label, face_up=0.6, wait=3):
    """The review's camera: from the NPC's spot, `right` (local x, + = left of the NPC's view) `up` `back` blocks."""
    return [{"chat": f"/rpgnpc tp {npc}"}, {"wait": wait},
            {"server": [me("tp @s ~ ~ ~ ~ 0"),
                        f"execute as {{player}} at @s rotated ~ 0 positioned ^ ^ ^2 run tp @s ^{right} ^{up} ^-{back} "
                        f"facing ~ ~{face_up} ~"]},
            {"wait": 2.5}, *shot(label)]


def drop_line():
    """Loot drops close together, the camera on the line through two of them (front label in front of the back one)."""
    steps = [{"server": ["gamemode creative {player}", "forceload add 9304 9294 9336 9342",
                          "fill 9308 99 9304 9332 99 9340 grass_block", "fill 9308 100 9304 9332 106 9340 air",
                          "tp {player} 9320.5 100 9312 0 10"]}, {"wait": 4},
              {"server": ["execute as {player} positioned 9320.5 100 9320 run rpgitem drop set_any 30",
                          "execute as {player} positioned 9320.5 100 9322 run rpgitem drop legendary_named 30"]}, {"wait": 5}]
    line = ("execute positioned 9320.5 100 9320 as @e[type=item,sort=nearest,limit=1] at @s "
            "facing entity @e[type=item,sort=nearest,limit=1,distance=0.6..] feet "
            "run tp {player} ^ ^1.1 ^-%s facing entity @s feet")
    for back in (3, 6):
        steps += [{"server": [line % back]}, {"wait": 3}, *shot(f"day_drop_line{back:02d}")]
    steps += [{"server": ["execute positioned 9320.5 100 9320 as @e[type=item,sort=nearest,limit=1] at @s "
                          "run tp {player} ~4 ~1.4 ~-2 facing entity @s feet"]}, {"wait": 3}, *shot("day_drop_beside"),
              {"server": ["kill @e[type=item,x=9320,y=100,z=9321,distance=..8]",
                          "forceload remove 9304 9294 9336 9342", "gamemode creative {player}",
                          "gamerule advance_time true", "gamerule spawn_mobs true"]}]
    return steps


def build(name, fov, part, size, gui):
    w, h = size
    k = w / 1280
    steps = [{"wait_join": 300}, {"wait": 15}, {"screenshot": "select"}]
    for x, y in CREATE:
        steps += [{"click": {"button": "left", "x": round(x * k), "y": round(y * k)}}, {"wait": 3}]
    # character creation closes its own screen now; an Escape here would open the pause menu and eat the chat keys
    steps += [{"wait": 6}, {"server": ["rpgtutorial skip {player}"]}, {"wait": 3},
              {"screenshot": "in_world"},
              {"server": ["gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear",
                          "effect clear {player} night_vision", "gamemode spectator {player}"]},
              {"wait": 2},
              {"chat": "/rpgnpc tp garon"}, {"wait": 3}, {"wait_world": 150},
              # the hub layout version changed (stall props moved beside the merchants): wait for the rebuild if one runs
              {"wait_log": {"source": "server", "pattern": "Build 'hub' done", "timeout": 200 if part == "full" else 5, "required": False}},
              {"wait": 5}]

    if part == "stall2":
        for npc in ("garon", "emi", "pio", "ben", "rahim", "masa"):
            steps += npc_view(npc, 0, 0, 3, f"day_{npc}_f3")
        for npc in ("emi", "pio", "rahim"):
            steps += npc_view(npc, -2.1, 0, 2.1, f"day_{npc}_diagR3")
            steps += npc_view(npc, 2.1, 0, 2.1, f"day_{npc}_diagL3")
            steps += npc_view(npc, -3.5, 0, 3.5, f"day_{npc}_diagR5")
        steps += npc_view("emi", 0, 1.2, 3, "day_emi_high3")
        steps += drop_line()
        return {"name": name,
                "client": {"size": f"{w}x{h}", "gui_scale": gui, "install_pack": "yes", "render_distance": 6,
                           "lang": "ko_kr", "fov": fov, "username": f"PlFix{random.randint(10000, 99999)}"},
                "server": {"op": True}, "steps": steps}

    # ---- market stalls (spectator: the raised and side cameras stay where they are put)
    market = [("garon", 0, 0, 3, "garon_f3"), ("garon", 0, 0, 6, "garon_f6"), ("garon", 0, 0, 8, "garon_f8"),
              ("garon", 0, 0, 12, "garon_f12"), ("garon", 0, 4, 7, "garon_high8"), ("garon", -3.5, 0, 3.5, "garon_q5"),
              ("garon", 8, 0, 0, "garon_side8"), ("garon", 16, 0, 0, "garon_side16"), ("garon", 24, 0, 0, "garon_side24"),
              ("garon", 6, 3, 11, "market_wide"), ("garon", -6, 3, 11, "market_wide2"), ("garon", 0, 1, 20, "market_far"),
              ("garon", 8, 3, 9, "market_diag_high"),
              ("emi", 0, 0, 2.3, "emi_f2"), ("emi", 0, 0, 3, "emi_f3"), ("emi", 0, 0, 8, "emi_f8"),
              ("emi", 0, 0, 12, "emi_f12"), ("emi", -8, 0, 0, "emi_side8"),
              ("pio", 0, 0, 3, "pio_f3"), ("pio", 0, 0, 5, "pio_f5"), ("pio", 0, 0, 16, "pio_f16"),
              ("rahim", 0, 0, 3, "rahim_f3"), ("ben", 0, 0, 3, "ben_f3"), ("masa", 0, 0, 10, "masa_f10")]
    if part == "short":
        market = [m for m in market if m[4] in ("garon_f3", "garon_f8", "market_wide", "emi_f3", "garon_side16")]
    for npc, r, u, b, label in market:
        steps += npc_view(npc, r, u, b, f"day_{label}")
    # talking-distance shots aimed at the face, as a player at the counter would look
    if part != "short":
        for npc in ("emi", "pio"):
            steps += npc_view(npc, 0, 0, 2.5, f"day_{npc}_talk", face_up=1.6)

    # ---- training yard (trainer ivan behind four yard dummies)
    yard = [(0, 0, 12, "ivan_f12"), (0, 0, 16, "ivan_f16"), (0, 0, 8, "ivan_f8"), (5, 0, 11, "ivan_diag12")]
    if part == "short":
        yard = yard[:1]
    for r, u, b, label in yard:
        steps += npc_view("ivan", r, u, b, f"day_{label}")

    # ---- harbour neighbours
    harbour = [("lu", 0, 0, 3, "lu_f3"), ("lu", 0, 0, 8, "lu_f8"), ("mira", 0, 0, 3, "mira_f3"), ("mira", 0, 0, 8, "mira_f8")]
    if part == "short":
        harbour = harbour[:1]
    for npc, r, u, b, label in harbour:
        steps += npc_view(npc, r, u, b, f"day_{label}")

    # ---- shrine lumen_plaza (keystone at x 16, z 16): sweep the approach from the south, ground level (creative)
    steps += [{"server": ["gamemode creative {player}"]}]
    # walk in from 8 blocks (the plate is shown and must stay whole until it hides), then back out
    sweep = [(8.0, "shrine_in08"), (10.5, "shrine_in06"), (11.0, "shrine_in055"), (11.5, "shrine_in05"),
             (11.8, "shrine_in047"), (12.0, "shrine_in045"), (12.5, "shrine_in04"),
             (12.0, "shrine_out045"), (11.5, "shrine_out05"), (11.0, "shrine_out055"), (10.5, "shrine_out06"),
             (9.5, "shrine_out07")]
    if part == "short":
        sweep = [(8.0, "shrine_in08"), (11.5, "shrine_in05"), (12.0, "shrine_in045")]
    for z, label in sweep:
        # look at the plate (about 7.5 above the floor)
        steps += [{"server": [f"tp {{player}} 16.5 -59 {z} 0 0", me("tp @s ~ ~ ~ facing 16.5 -51.8 16.5")]},
                  {"wait": 3}, *shot(f"day_{label}")]
    if part != "short":
        steps += [{"server": ["tp {player} 6 -59 9 -55 -22"]}, {"wait": 3}, *shot("day_shrine_diag"),
                  {"server": ["gamemode spectator {player}", "tp {player} 16.5 -52 0 0 8"]}, {"wait": 3},
                  *shot("day_shrine_16"), {"server": ["gamemode creative {player}"]}]

    # ---- test pad (x 9320, z 9310; the patch at 6320 6310 holds other checks' mannequins): two dummies 3 apart,
    #      live DPS, loot labels
    if part != "short":
        steps += [{"server": ["forceload add 9304 9294 9336 9342", "fill 9308 99 9304 9332 99 9340 grass_block",
                              "fill 9308 100 9304 9332 106 9340 air", "tp {player} 9320.5 100 9310 0 0"]}, {"wait": 4},
                  {"server": [me("rpgcombat dummy spawn 12"), "tp {player} 9323.5 100 9310 0 0"]}, {"wait": 1},
                  {"server": [me("rpgcombat dummy spawn 30")]}, {"wait": 2}]
        for x, z, yaw, pitch, label in [(9322, 9313, 180, -10, "dummy2_03"), (9322, 9316, 180, -6, "dummy2_06"),
                                        (9322, 9317.4, 180, -5, "dummy2_075"), (9322, 9318, 180, -5, "dummy2_08"),
                                        (9316, 9316, 215, -5, "dummy2_angle"), (9327, 9314, 140, -8, "dummy2_angle2")]:
            steps += [{"server": [f"tp {{player}} {x} 100 {z} {yaw} {pitch}"]}, {"wait": 2.5}, *shot(f"day_{label}")]
        # live DPS: hit dummy 1 from 2.5 blocks and shoot while the measurement runs
        steps += [{"server": ["give {player} iron_sword", "tp {player} 9320.5 100 9312.6 180 14"]}, {"wait": 2}]
        for _ in range(6):
            steps += [{"click": "left"}, {"wait": 0.5}]
        steps += [{"screenshot": "day_dummy_live_025"}, {"click": "left"}, {"wait": 0.5}, {"click": "left"},
                  {"server": ["tp {player} 9320.5 100 9315 180 -2"]}, {"wait": 0.6}, {"screenshot": "day_dummy_live_05"}]
        steps += [{"wait": 8}, {"server": [me("rpgcombat dummy remove"), "tp {player} 9323.5 100 9310 0 0"]},
                  {"server": [me("rpgcombat dummy remove"), "clear {player}"]}, {"wait": 1}]
        # loot: two drops in a line along the view, one beside them
        steps += [{"server": ["execute as {player} positioned 9320.5 100 9322 run rpgitem drop legendary_named 30",
                              "execute as {player} positioned 9320.5 100 9324 run rpgitem drop set_any 30",
                              "execute as {player} positioned 9323 100 9322 run rpgitem drop set_any 30",
                              "tp {player} 9320.5 100 9319 0 20"]}, {"wait": 4}, *shot("day_drop_03")]
        for z, pitch, label in [(9316, 10, "drop_06"), (9313, 6, "drop_09"), (9306, 3, "drop_16")]:
            steps += [{"server": [f"tp {{player}} 9320.5 100 {z} 0 {pitch}"]}, {"wait": 2.5}, *shot(f"day_{label}")]
        steps += [{"server": ["tp {player} 9326 100 9319 -45 15"]}, {"wait": 2.5}, *shot("day_drop_side"),
                  {"server": ["kill @e[type=item,x=9320,y=100,z=9322,distance=..8]", "forceload remove 9304 9294 9336 9342"]}]

    # ---- night: market and yard
    steps += [{"server": ["time set midnight", "gamemode spectator {player}"]}, {"wait": 2}]
    night = [("garon", 6, 3, 11, "market_wide"), ("emi", 0, 0, 3, "emi_f3"), ("ivan", 0, 0, 12, "ivan_f12")]
    if part != "short":
        night += [("garon", 0, 0, 12, "garon_f12"), ("garon", 16, 0, 0, "garon_side16")]
    for npc, r, u, b, label in night:
        steps += npc_view(npc, r, u, b, f"night_{label}")
    if part != "short":
        steps += [{"server": ["gamemode creative {player}", "tp {player} 16.5 -59 11 0 0",
                              me("tp @s ~ ~ ~ facing 16.5 -51.8 16.5")]}, {"wait": 3}, *shot("night_shrine_055")]

    # ---- NPCs the first review could not reach (field zones): try, the frame shows whether the NPC is there
    steps += [{"server": ["time set noon", "gamemode spectator {player}"]}, {"wait": 1}]
    if part != "short":
        for npc in ("seel", "isu", "popo", "brita"):
            steps += npc_view(npc, 0, 0, 3, f"day_{npc}_f3")
            steps += npc_view(npc, 0, 0, 12, f"day_{npc}_f12")
        steps += [{"server": ["execute positioned 84.5 0 -305.5 positioned over motion_blocking_no_leaves "
                              "run tp {player} ~ ~1.6 ~ facing 84.5 -40 -312.5"]}, {"wait": 6},
                  {"server": ["execute as {player} at @s run tp @s ~ ~ ~ facing 84.5 ~5 -312.5"]}, {"wait": 2},
                  *shot("day_wayside_shrine")]
    if part == "short":
        steps += drop_line()
    steps += [{"server": ["gamemode creative {player}", "gamerule advance_time true", "gamerule spawn_mobs true"]}]
    return {"name": name,
            "client": {"size": f"{w}x{h}", "gui_scale": gui, "install_pack": "yes", "render_distance": 6, "lang": "ko_kr",
                       "fov": fov, "username": f"PlFix{random.randint(10000, 99999)}"},
            "server": {"op": True}, "steps": steps}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--name", default="npc/plates/fix1/r2")
    ap.add_argument("--out", default=None)
    ap.add_argument("--fov", type=int, default=70)
    ap.add_argument("--part", default="full", choices=["full", "short", "stall2"])
    ap.add_argument("--size", default="1280x720")
    ap.add_argument("--gui", type=int, default=2)
    a = ap.parse_args()
    w, h = (int(v) for v in a.size.split("x"))
    doc = build(a.name, a.fov, a.part, (w, h), a.gui)
    out = Path(a.out) if a.out else HERE / f"npc_plates_fix1_{a.name.rsplit('/', 1)[-1]}.yml"
    with open(out, "w", encoding="utf-8") as f:
        f.write("# GENERATED by tools/client/scripts/gen_npc_plates_fix1.py. Do not edit by hand.\n")
        yaml.safe_dump(doc, f, allow_unicode=True, sort_keys=False, width=250)
    print(out, sum(1 for s in doc["steps"] if isinstance(s, dict) and "screenshot" in s), "shots")


if __name__ == "__main__":
    main()
