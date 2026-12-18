#!/usr/bin/env python3
"""Real-client check of the portrait fixes after the art director's review (screens/npc/portraits/critic1):
the HUD dialogue box (the default view) now draws ``screen.portrait.<id>@dlg``; the close-up framing (face 4 px per
texel); expressions drawn at half-texel detail; seel's helmet framed inside the frame; dark faces lifted one step;
bao and gren finished by hand. HUD box: tutorial boatswain, world NPCs at 3 blocks next to their box, the dark-skin
NPCs, seel, narration (preview without an NPC), brita and selma moods by playing their dialogues with F and 1-4.
Chest view (/대화설정 방식 상자): the same NPCs and the moods, as the review shot them.

    python3 tools/client/scripts/gen_npc_portraits_fix1.py                          # 1280x720 GUI 2, new account
    python3 tools/client/scripts/gen_npc_portraits_fix1.py --size 1920x1080 --gui 4 --no-create
    python3 tools/client/session.py --script tools/client/scripts/npc_portraits_fix1_1280x720_g2.yml --deploy-plugin --lock-timeout 6000
"""
from __future__ import annotations

import argparse
from pathlib import Path

import yaml

HERE = Path(__file__).resolve().parent
USER = "PortFixQA"
CREATE_G2 = [(533, 227), (784, 370), (532, 190), (641, 371), (569, 371)]

WORLD = ["mira", "garon", "bao", "zaha"]                  # placed in the hub
HUD_ONLY = ["rahim", "kasim", "orban", "cecil", "tali", "seel", "gren", "popo", "ivan"]


class Gui:
    def __init__(self, w, h, s):
        self.w, self.h, self.s = w, h, s
        self.gw, self.gh = w // s, h // s

    def pt(self, x2, y2):
        """Screen point of a GUI-2/1280x720 screen point (same GUI offset from the centre)."""
        ox, oy = x2 / 2 - 320, y2 / 2 - 180
        return round((self.gw / 2 + ox) * self.s), round((self.gh / 2 + oy) * self.s)

    def row(self, r):
        """Chest dialogue response bar of row r (0..5; the bottom bar is row 5)."""
        return self.pt(640, 371 - (5 - r) * 36)


def _npc(npc):
    return f'@e[type=minecraft:mannequin,limit=1,nbt={{BukkitValues:{{"resona:npc_id":"{npc}"}}}}]'


def shot(label):
    return [{"clear_chat": None}, {"wait": 0.4}, {"screenshot": label}]


def hud_close():
    return [{"server": ["rpgdialogue close {player}"]}, {"wait": 1.5}]


def talk(npc, wait=3.5):
    return [{"clear_chat": None}, {"chat": f"/rpgnpc talk {npc}"}, {"wait": wait}]


def key(k, wait=0.6):
    return [{"key": k}, {"wait": wait}]


def choose(n, wait=4):
    """HUD: number key once highlights the line, twice confirms it."""
    return [{"key": str(n)}, {"wait": 0.6}, {"key": str(n)}, {"wait": wait}]


def world_and_hud(npc, tag):
    """Camera 3 blocks in front of the NPC (adventure mode, standing), the world shot, then its HUD box."""
    place = (f"execute as {{player}} at {_npc(npc)} rotated ~ 0 positioned ^ ^ ^3 "
             f"run tp @s ~ ~ ~ facing entity {_npc(npc)} eyes")
    return ([{"chat": f"/rpgnpc tp {npc}"}, {"wait": 4}, {"wait_world": 90}, {"server": [place]}, {"wait": 3},
             *shot(f"{tag}_world_{npc}")] + talk(npc) + shot(f"{tag}_worldhud_{npc}") + hud_close())


def hud_moods(tag):
    s = []
    # brita, first meeting: first (default) -F-> greet (worry) -2,2-> knots (default) -F-> knots2 (smile)
    s += talk("brita", 4) + shot(f"{tag}_hudmood_brita_first") + key("f", 1) + key("f", 4)
    s += shot(f"{tag}_hudmood_brita_worry") + key("f", 1) + choose(2) + key("f", 1) + key("f", 4)
    s += shot(f"{tag}_hudmood_brita_smile") + hud_close()
    # selma, first meeting: first -F-> greet (default) -1,1-> trade -F-> trade2 (angry) -F-> greet -2,2-> cecil -F-> cecil2 (smile)
    s += talk("selma", 4) + key("f", 1) + key("f", 4) + shot(f"{tag}_hudmood_selma_greet")
    s += key("f", 1) + choose(1) + key("f", 1) + key("f", 4) + shot(f"{tag}_hudmood_selma_angry")
    s += key("f", 1) + key("f", 4) + key("f", 1) + choose(2) + key("f", 1) + key("f", 4)
    s += shot(f"{tag}_hudmood_selma_smile") + hud_close()
    return s


def chest_moods(g: Gui, tag):
    """As the review: rows as the bundled dialogues lay them out (responses fill up to the bottom bar, row 5)."""
    def click(p):
        return [{"click": {"button": "left", "x": p[0], "y": p[1]}}, {"wait": 2}, {"move": [8, 8]}, {"wait": 1}]
    close = [{"key": "Escape"}, {"wait": 2}]
    s = []
    s += talk("brita") + [{"move": [8, 8]}, {"screenshot": f"{tag}_chest_brita_worry"}]
    s += click(g.row(4)) + [{"screenshot": f"{tag}_chest_brita_knots"}]
    s += click(g.row(5)) + [{"screenshot": f"{tag}_chest_brita_smile"}] + close
    s += talk("selma") + [{"move": [8, 8]}, {"screenshot": f"{tag}_chest_selma_greet"}]
    s += click(g.row(3)) + click(g.row(5)) + [{"screenshot": f"{tag}_chest_selma_angry"}] + close
    s += talk("selma") + click(g.row(4)) + click(g.row(5)) + [{"screenshot": f"{tag}_chest_selma_smile"}] + close
    return s


def build(name, w, h, s, create):
    g = Gui(w, h, s)
    tag = "g%d" % s
    steps = [{"wait_join": 300}, {"wait": 10}, {"screenshot": "join"}]
    if create:
        for (x, y) in CREATE_G2:
            p = g.pt(x, y)
            steps += [{"click": {"button": "left", "x": p[0], "y": p[1]}}, {"wait": 3}]
        # the tutorial's first dialog (the ferry boatswain, portrait deckhand) opens in the HUD box
        steps += [{"wait": 5}, {"screenshot": "tutorial_offer"}, {"wait": 2.5}, {"screenshot": "tutorial_offer_b"}]
    steps += [{"server": ["rpgtutorial skip {player}", "rpgdialogue close {player}"]}, {"wait": 3},
              {"server": ["gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear",
                          "rpgdialogue debug on", "execute as {player} run 대화설정 방식 화면",
                          "execute as {player} run 대화설정 속도 즉시",
                          "gamemode adventure {player}", "effect give {player} minecraft:resistance 900 4 true"]},
              {"wait": 3}]
    # HUD boxes first, where the player stands (/rpgnpc talk opens any NPC's dialogue from afar); the world walk
    # (teleports, chunk loads) last, so a client lost to memory pressure there still leaves the portrait shots
    for n in WORLD + HUD_ONLY:
        steps += talk(n) + shot(f"{tag}_hud_{n}") + key("f", 1.5) + shot(f"{tag}_hud_{n}_b") + hud_close()
    # narration: a scene without an NPC speaker resolves to the narrator portrait
    steps += [{"server": ["rpgdialogue preview {player} long"]}, {"wait": 3}, *shot(f"{tag}_hud_narrator"), *hud_close()]
    steps += [{"server": ["execute as {player} run 대화설정 속도 보통"]}, {"wait": 1}]
    steps += hud_moods(tag)
    steps += [{"server": ["rpgdialogue info", "execute as {player} run 대화설정 방식 상자"]}, {"wait": 2}]
    for n in ["mira", "seel", "rahim", "bao", "gren", "kasim"]:
        steps += talk(n) + [{"move": [8, 8]}, {"screenshot": f"{tag}_chest_{n}"}, {"key": "Escape"}, {"wait": 2}]
    steps += chest_moods(g, tag)
    steps += [{"server": ["execute as {player} run 대화설정 방식 화면", "execute as {player} run 대화설정 속도 즉시"]},
              {"wait": 2}]
    for n in WORLD:
        steps += world_and_hud(n, tag)
    steps += [{"server": ["execute as {player} run 대화설정 속도 보통", "rpgdialogue debug off",
                          "gamerule advance_time true"]}, {"wait": 2}]
    return {"name": name,
            "client": {"size": f"{w}x{h}", "gui_scale": s, "install_pack": "yes", "render_distance": 4,
                       "lang": "ko_kr", "username": USER},
            "server": {"op": True},
            "steps": steps}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--size", default="1280x720")
    ap.add_argument("--gui", type=int, default=2)
    ap.add_argument("--no-create", action="store_true", help="the QA account already has a character")
    ap.add_argument("--user", default=USER)
    ap.add_argument("--name")
    ap.add_argument("--out")
    ap.add_argument("--join", help="server address for a private server copy, e.g. localhost:25574")
    ap.add_argument("--game-dir", help="client game directory for a private run")
    a = ap.parse_args()
    w, h = (int(v) for v in a.size.split("x"))
    tag = f"{w}x{h}_g{a.gui}"
    doc = build(a.name or f"npc/portraits/fix1/{tag}", w, h, a.gui, not a.no_create)
    doc["client"]["username"] = a.user
    if a.join:
        doc["client"]["join"] = a.join
    if a.game_dir:
        doc["client"]["game_dir"] = a.game_dir
    out = Path(a.out) if a.out else HERE / f"npc_portraits_fix1_{tag}.yml"
    with open(out, "w", encoding="utf-8") as f:
        f.write("# GENERATED by tools/client/scripts/gen_npc_portraits_fix1.py - PORTRAITS fix check. Do not edit by hand.\n")
        yaml.safe_dump(doc, f, allow_unicode=True, sort_keys=False)
    print(out)


if __name__ == "__main__":
    main()
