#!/usr/bin/env python3
"""In-game review of the PORTRAITS track (docs/modules/npc_presentation.md §6): each NPC in the world at about 3, 8
and 16 blocks next to its dialogue screen (portrait projected from the skin), noon and midnight; expressions
(brita worry/smile, selma angry/smile); NPCs that only appear far out (helmets, hoods) on the dialogue screen.

    python3 tools/client/scripts/gen_npc_portraits.py                       # 1280x720 GUI 2, creates the character
    python3 tools/client/scripts/gen_npc_portraits.py --size 1280x720 --gui 3 --no-create
    python3 tools/client/scripts/gen_npc_portraits.py --size 1920x1080 --gui 4 --no-create
    python3 tools/client/session.py --script tools/client/scripts/npc_portraits_g2.yml --lock-timeout 6000

The QA account (PortraitQA) gets a character in the first (GUI 2) run; later runs reuse it and skip creation.
Click points are derived from the GUI 2 layout (GUI pixel offsets from the screen centre, times the scale).
"""
from __future__ import annotations

import argparse
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
USER = "PortraitQA"

# character creation at 1280x720 GUI 2 (same flow as gen_npc_plates.py): first class card, name, confirm
CREATE_G2 = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]

WORLD = ["mira", "garon", "bao", "zaha"]        # placed in the hub
# popo and brita stand at the fields_wayside waystone, which the test world does not resolve yet ("아직 자리가 정해지지
# 않은 NPC"): their dialogue screens only
FAR = set()           # NPCs in another zone: the async teleport waits for its chunks (30 s)
TALK_ONLY = ["popo", "brita", "seel", "isu", "selma", "lupo", "gren", "norman", "edel", "ivan", "tali"]


class Gui:
    def __init__(self, w, h, s):
        self.w, self.h, self.s = w, h, s
        self.gw, self.gh = w // s, h // s

    def pt(self, x2, y2):
        """Screen point of a GUI-2/1280x720 screen point (same GUI offset from the centre)."""
        ox, oy = x2 / 2 - 320, y2 / 2 - 180
        return round((self.gw / 2 + ox) * self.s), round((self.gh / 2 + oy) * self.s)

    def row(self, r):
        """Dialogue response bar of row r (0..5; the bottom bar is row 5)."""
        return self.pt(640, 371 - (5 - r) * 36)


def me(cmd):
    return f"execute as {{player}} at @s run {cmd}"


def shot(label):
    return [{"clear_chat": None}, {"screenshot": label}]


def click(p):
    return [{"click": {"button": "left", "x": p[0], "y": p[1]}}, {"wait": 2}, {"move": [8, 8]}, {"wait": 1}]


def talk(npc):
    return [{"clear_chat": None}, {"chat": f"/rpgnpc talk {npc}"}, {"wait": 3}, {"move": [8, 8]}, {"wait": 1}]


def gshot(label):
    """Screenshot with a GUI open (F3+D does not reach the chat behind a screen)."""
    return [{"screenshot": label}]


def close():
    return [{"key": "Escape"}, {"wait": 2}]


def _lift():
    """Spectator camera: rise out of water (bao and brita stand on the waterfront, backing off ends in the sea)."""
    return [me("execute if block ~ ~1.6 ~ minecraft:water run tp @s ~ ~1 ~")] * 4


def _npc(npc):
    return f'@e[type=minecraft:mannequin,limit=1,nbt={{BukkitValues:{{"resona:npc_id":"{npc}"}}}}]'


# camera per distance: blocks in front of the NPC (along its facing, turned by YAW), feet height above its feet
CAMERA = [(3, 0.0), (8, 1.5), (16, 6.0)]   # from 16 blocks the camera looks over the market stalls
YAW = {}          # per-NPC turn of the camera around the NPC (degrees) where the straight front is blocked


def world_shots(npc, tag):
    """Spectator camera placed at 3, 8 and 16 blocks in front of the NPC, aimed feet to feet (the same as eye to eye: tp
    facing aims from the feet); no falling off piers, walls do not stop it. Creative again and back in front of the NPC
    before talking."""
    s = [{"server": ["gamemode spectator {player}"]}, {"chat": f"/rpgnpc tp {npc}"}, {"wait": 30 if npc in FAR else 4}]
    for dist, h in CAMERA:
        place = (f"execute as {{player}} at {_npc(npc)} rotated ~{YAW.get(npc, 0)} 0 positioned ^ ^ ^{dist} "
                 f"run tp @s ~ ~{h} ~ facing entity {_npc(npc)} feet")
        s += [{"server": [place, *_lift()]}, {"wait": 3}, *shot(f"{tag}_{npc}_{dist:02d}")]
    return s + [{"server": ["gamemode creative {player}"]}, {"chat": f"/rpgnpc tp {npc}"}, {"wait": 2}]


def moods(g: Gui, tag):
    """Rows as the bundled dialogues lay them out (responses fill up to the bottom bar, row 5)."""
    s = []
    # brita (met in the world pass): greet (worry); greet -> knots (row 4) -> continue -> knots2 (smile)
    s += talk("brita") + gshot(f"{tag}_mood_brita_worry")
    s += click(g.row(4)) + gshot(f"{tag}_mood_brita_knots")
    s += click(g.row(5)) + gshot(f"{tag}_mood_brita_smile") + close()
    # selma: greet (default); greet -> trade -> trade2 (angry); greet -> cecil -> cecil2 (smile)
    s += talk("selma") + gshot(f"{tag}_mood_selma_greet")
    s += click(g.row(3)) + click(g.row(5)) + gshot(f"{tag}_mood_selma_angry") + close()
    s += talk("selma") + click(g.row(4)) + click(g.row(5)) + gshot(f"{tag}_mood_selma_smile") + close()
    return s


def build(name, w, h, s, create, times):
    g = Gui(w, h, s)
    steps = [{"wait_join": 300}, {"wait": 8}, {"screenshot": "join"}]
    if create:
        for (x, y) in CREATE_G2:
            p = g.pt(x, y)
            steps += [{"click": {"button": "left", "x": p[0], "y": p[1]}}, {"wait": 3}]
        steps.append({"wait": 6})
        steps += gshot("tutorial_offer")   # tutorial first dialog, spoken by the ferry boatswain (portrait deckhand)
        # the first-landing tutorial would otherwise hold the screen and freeze movement
        steps += [{"server": ["rpgtutorial skip {player}"]}, {"wait": 2}, *close()]
    else:
        steps += [{"server": ["rpgtutorial skip {player}"]}, {"wait": 2}]
    steps += [{"server": ["gamerule spawn_mobs false", "gamemode creative {player}", "time set noon", "weather clear"]},
              {"wait_world": 150}]
    for tag, time in (("day", "noon"), ("night", "midnight")):
        if tag not in times:
            continue
        steps.append({"server": [f"time set {time}"]})
        for n in WORLD:
            steps += world_shots(n, tag)
            steps += talk(n) + gshot(f"{tag}_{n}_talk") + close()
        if tag == "day":
            for n in TALK_ONLY:
                steps += talk(n) + gshot(f"{tag}_{n}_talk") + close()
            steps += moods(g, tag)
    steps.append({"server": ["time set noon"]})
    return {"name": name,
            "client": {"size": f"{w}x{h}", "gui_scale": s, "install_pack": "yes", "render_distance": 6,
                       "lang": "ko_kr", "username": USER},
            "server": {"op": True},
            "steps": steps}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--size", default="1280x720")
    ap.add_argument("--gui", type=int, default=2)
    ap.add_argument("--no-create", action="store_true", help="the QA account already has a character")
    ap.add_argument("--times", default="day,night")
    ap.add_argument("--name")
    ap.add_argument("--out")
    ap.add_argument("--join", help="server address for a private server copy, e.g. localhost:25574")
    ap.add_argument("--game-dir", help="client game directory for a private run (default qa-game)")
    a = ap.parse_args()
    w, h = (int(v) for v in a.size.split("x"))
    tag = f"{w}x{h}_g{a.gui}"
    name = a.name or f"npc/portraits/r1/{tag}"
    doc = build(name, w, h, a.gui, not a.no_create, a.times.split(","))
    if a.join:
        doc["client"]["join"] = a.join
    if a.game_dir:
        doc["client"]["game_dir"] = a.game_dir
    out = Path(a.out) if a.out else HERE / f"npc_portraits_{tag}.yml"
    with open(out, "w", encoding="utf-8") as f:
        f.write("# GENERATED by tools/client/scripts/gen_npc_portraits.py - PORTRAITS review. Do not edit by hand.\n")
        yaml.safe_dump(doc, f, allow_unicode=True, sort_keys=False)
    print(out)


if __name__ == "__main__":
    main()
