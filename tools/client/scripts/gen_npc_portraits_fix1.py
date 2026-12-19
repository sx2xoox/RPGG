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

# every portrait checked in the HUD box. /rpgnpc talk does not check distance, but the HUD box closes at once when
# the player stands farther than dialogue max-distance (8) from a placed NPC, so each NPC is visited first
# (/rpgnpc tp fails harmlessly for an NPC that is not placed in the test world, whose box has no entity anchor).
HUD_NPCS = ["mira", "garon", "bao", "zaha", "rahim", "kasim", "orban", "cecil", "tali", "seel", "gren", "ivan",
            "popo", "esa", "ona", "brita", "selma"]
CHEST_NPCS = ["mira", "seel", "rahim", "bao", "gren", "kasim", "cecil", "zaha"]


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


def shot(label):
    return [{"clear_chat": None}, {"wait": 0.4}, {"screenshot": label}]


def hud_close():
    return [{"server": ["rpgdialogue close {player}"]}, {"wait": 1.5}]


def talk(npc, wait=3.0):
    return [{"clear_chat": None}, {"chat": f"/rpgnpc talk {npc}"}, {"wait": wait}]


def visit(npc):
    return [{"chat": f"/rpgnpc tp {npc}"}, {"wait": 4}, {"wait_world": 60}]


def key(k, wait=1.5):
    return [{"key": k}, {"wait": wait}]


def choose(n, wait=2.5):
    """HUD: number key once highlights the line, twice confirms it."""
    return [{"key": str(n)}, {"wait": 0.6}, {"key": str(n)}, {"wait": wait}]


def hud_moods(tag):
    """Instant text speed, so every F turns one page; a shot after every step (the review reads them all).
    brita first meeting: first -F-> greet (worry) -2,2-> knots -F-> knots2 (smile).
    selma first meeting: first -F-> greet -1,1-> trade -F-> trade2 (angry) -F-> greet -2,2-> cecil -F-> cecil2 (smile)."""
    s = talk("brita") + shot(f"{tag}_hudmood_brita_1first")
    s += key("f") + shot(f"{tag}_hudmood_brita_2greet_worry")
    s += choose(2) + shot(f"{tag}_hudmood_brita_3knots")
    s += key("f") + shot(f"{tag}_hudmood_brita_4knots2_smile") + hud_close()
    s += talk("selma") + shot(f"{tag}_hudmood_selma_1first")
    s += key("f") + shot(f"{tag}_hudmood_selma_2greet")
    s += choose(1) + shot(f"{tag}_hudmood_selma_3trade")
    s += key("f") + shot(f"{tag}_hudmood_selma_4trade2_angry")
    s += key("f") + shot(f"{tag}_hudmood_selma_5greet")
    s += choose(2) + shot(f"{tag}_hudmood_selma_6cecil")
    s += key("f") + shot(f"{tag}_hudmood_selma_7cecil2_smile") + hud_close()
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


def build(name, w, h, s, create, rest_from=None, preview=()):
    """rest_from: continue an interrupted run from this HUD NPC (no tutorial, narration or HUD mood steps).
    preview: NPCs shown with /rpgdialogue preview <player> npc <id> (the HUD box with that NPC's portrait, no entity
    anchor) instead of walking up to them; /rpgnpc tp bao lands the player under the harbour water, where the box
    never opened in runs A and B."""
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
                          "gamemode adventure {player}", "effect give {player} minecraft:resistance 900 4 true",
                          # /rpgnpc tp sets the player down in the harbour water next to bao (drowned in run A)
                          "effect give {player} minecraft:water_breathing 1800 0 true"]},
              {"wait": 3}]
    hud_npcs = HUD_NPCS
    if rest_from:
        hud_npcs = HUD_NPCS[HUD_NPCS.index(rest_from):]
    else:
        # narration first (a scene without an NPC speaker resolves to the narrator portrait), where the player stands
        steps += [{"server": ["rpgdialogue preview {player} long"]}, {"wait": 3}, *shot(f"{tag}_hud_narrator"), *hud_close()]
        steps += hud_moods(tag)
    # HUD box of every NPC, standing in front of it (the box turns the camera to the NPC)
    for n in hud_npcs:
        if n in preview:
            steps += [{"server": [f"rpgdialogue preview {{player}} npc {n}"]}, {"wait": 3}]
            steps += shot(f"{tag}_hudpreview_{n}") + hud_close()
        else:
            steps += visit(n) + talk(n) + shot(f"{tag}_hud_{n}") + hud_close()
    steps += [{"server": ["rpgdialogue info", "execute as {player} run 대화설정 방식 상자"]}, {"wait": 2}]
    for n in CHEST_NPCS:
        steps += talk(n) + [{"move": [8, 8]}, {"screenshot": f"{tag}_chest_{n}"}, {"key": "Escape"}, {"wait": 2}]
    steps += chest_moods(g, tag)
    steps += [{"server": ["execute as {player} run 대화설정 방식 화면", "execute as {player} run 대화설정 속도 보통",
                          "rpgdialogue debug off", "gamerule advance_time true"]}, {"wait": 2}]
    return {"name": name,
            "client": {"size": f"{w}x{h}", "gui_scale": s, "install_pack": "yes", "render_distance": 4,
                       "lang": "ko_kr", "username": USER, "memory_mb": 1536},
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
    ap.add_argument("--rest-from", choices=HUD_NPCS, help="continue an interrupted run from this HUD NPC")
    ap.add_argument("--preview", default="", help="comma list of HUD NPCs shown with /rpgdialogue preview")
    ap.add_argument("--memory", type=int, default=1536, help="client heap MB")
    a = ap.parse_args()
    w, h = (int(v) for v in a.size.split("x"))
    tag = f"{w}x{h}_g{a.gui}"
    doc = build(a.name or f"npc/portraits/fix1/{tag}", w, h, a.gui, not a.no_create, a.rest_from,
                tuple(x for x in a.preview.split(",") if x))
    doc["client"]["memory_mb"] = a.memory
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
