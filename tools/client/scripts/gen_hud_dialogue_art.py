#!/usr/bin/env python3
"""Real-client check of the HUD dialogue ART (docs/modules/hud_dialogue.md §15.1): shows the preview states of
tools/pack/gen/hud_dialogue.py in the 26.4 client with vanilla commands only (``title actionbar``), before the
RUNTIME track draws them. Each state is one action-bar text component: glyphs in their glyphs.json fonts, Galmuri
line fonts ``resona:screen/body_<t>`` / ``heading_<t>``, pen moves with resona:space, pen back on the origin.

    python3 tools/pack/build.py --strict
    python3 tools/client/scripts/gen_hud_dialogue_art.py
    python3 tools/client/session.py --script tools/client/scripts/hud_dialogue_art_g2.yml \\
        --install-pack yes --pack resourcepack/build/hud_dialogue_test_pack.zip --lock-timeout 6000
    (same with hud_dialogue_art_g4.yml: 1280x960 GUI 4 = the 320x240 GUI)

The test pack is the built pack plus ``resona:screen_dlg`` (portraits at ascent 36, same textures and code points),
i.e. what the PORTRAITS track's ``variants: {dlg: {ascent: 36}}`` line will produce (§5.3); it is never shipped.
The player is put in spectator for the shots: the HUD module sends no action bar there (HudRuntime.frame shows
nothing in SPECTATOR), so the test line stays for the client's 3 s. Spectator draws no hotbar; a few extra shots in
adventure mode (hotbar + XP bar visible) race the HUD keep-alive and may miss.
Screens: resourcepack/build/screens/dialogue/art/<size>_g<scale>/.
"""
from __future__ import annotations

import io
import json
import sys
import zipfile
from pathlib import Path
from types import SimpleNamespace

import yaml

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "tools" / "pack"))

from gen import hud_dialogue as HD  # noqa: E402
from rpack.palette import Palette  # noqa: E402

GLYPHS = json.loads((ROOT / "plugin/src/main/resources/glyphs.json").read_text())["glyphs"]
PACK = ROOT / "resourcepack/build/resona-pack.zip"
TEST_PACK = ROOT / "resourcepack/build/hud_dialogue_test_pack.zip"
HERE = Path(__file__).resolve().parent
USER = "DlgProtoQA"                     # has a character from the prototype runs (tutorial skipped)
NPC = "mira"
SEL = f'@e[type=minecraft:mannequin,limit=1,nbt={{BukkitValues:{{"resona:npc_id":"{NPC}"}}}}]'


def esc(s: str) -> str:
    return "".join(c if 32 <= ord(c) < 127 and c not in '"\\' else f"\\u{ord(c):04x}" for c in s)


def space(n: int) -> str:
    out = ""
    while n:
        step = max(-1024, min(1024, n))
        out += chr(0xF000 + step) if step > 0 else chr(0xF800 - step)
        n -= step
    return out


class Builder:
    def __init__(self):
        self.parts = []       # (font, text, rgb or None)
        self.pen = 0

    def add(self, font, text, color=None):
        if self.parts and self.parts[-1][0] == font and self.parts[-1][2] == color:
            f, t, c = self.parts[-1]
            self.parts[-1] = (f, t + text, c)
        else:
            self.parts.append((font, text, color))

    def move(self, x):
        if x != self.pen:
            self.add("resona:space", space(x - self.pen))
            self.pen = x

    def component(self) -> str:
        self.move(0)
        out = []
        for font, text, color in self.parts:
            c = {"text": text, "shadow_color": 0}
            if font != "minecraft:default":
                c["font"] = font
            if color is not None:
                c["color"] = "#%02x%02x%02x" % color
            out.append("{" + ",".join(f'"{k}":' + (f'"{esc(v)}"' if isinstance(v, str) else str(v))
                                      for k, v in c.items()) + "}")
        return '{"text":"","shadow_color":0,"extra":[' + ",".join(out) + "]}"


def component(state, fonts, pal) -> str:
    ctx = SimpleNamespace(glyphs=GLYPHS, palette=pal, gen_images=None)
    line = HD.scene(ctx, fonts, pal, state[3])
    b = Builder()
    for kind, payload, x in line.items:
        if kind == "g":
            rec = GLYPHS[payload]
            b.move(x)
            b.add(rec["font"], rec["char"])
            b.pen = x + rec["width"]
        elif kind == "p":
            rec = GLYPHS[f"screen.portrait.{payload}"]
            b.move(x)
            b.add("resona:screen_dlg", rec["char"])
            b.pen = x + rec["width"]
        else:
            s, color, face, b_top = payload
            rgb = pal.rgba(HD.TEXT_COLORS.get(color, color))[:3]
            b.move(x)
            b.add(f"resona:screen/{face}_{78 - b_top}", s, tuple(rgb))
            b.pen = x + fonts.width(face, s)
    return b.component()


def test_pack(portraits):
    """Built pack + resona:screen_dlg (the portraits used here at ascent 36)."""
    src = zipfile.ZipFile(PACK)
    provs = []
    for pid in sorted(portraits):
        rec = GLYPHS[f"screen.portrait.{pid}"]
        provs.append({"type": "bitmap", "file": f"resona:font/screen/screen/portrait/{pid.replace('.', '/')}.png",
                      "ascent": 36, "height": 48, "chars": [rec["char"]]})
    with zipfile.ZipFile(TEST_PACK, "w", zipfile.ZIP_DEFLATED) as z:
        for info in src.infolist():
            if info.filename != "assets/resona/font/screen_dlg.json":
                z.writestr(info, src.read(info.filename))
        z.writestr("assets/resona/font/screen_dlg.json", json.dumps({"providers": provs}))


def to_npc(dist=3.2):
    return [
        {"server": ["gamemode spectator {player}"]},
        {"chat": f"/rpgnpc tp {NPC}"},
        {"wait": 4},
        {"server": [f"execute as {{player}} at {SEL} rotated ~0 0 positioned ^ ^ ^{dist} run tp @s ~ ~0.0 ~ facing entity {SEL} feet",
                    "execute as {player} at @s run execute if block ~ ~1.6 ~ minecraft:water run tp @s ~ ~1 ~"]},
        {"wait": 2},
    ]


def build(w, h, s, comps):
    steps = [{"wait_join": 300}, {"wait": 8}, {"screenshot": "00_join"},
             {"server": ["rpgtutorial skip {player}"]}, {"wait": 2}, {"key": "Escape"}, {"wait": 1},
             {"server": ["gamerule spawn_mobs false", "time set noon", "weather clear",
                         "kill @e[type=minecraft:slime]", "kill @e[type=minecraft:pillager]",
                         "kill @e[type=minecraft:zombie,distance=..80]",
                         "item replace entity {player} hotbar.0 with minecraft:iron_sword"]}]
    steps += to_npc() + [{"wait_world": 150}, {"clear_chat": None}]
    for i, (key, comp) in enumerate(comps):
        steps += [{"server": [f"title {{player}} actionbar {comp}"]}, {"wait": 0.7},
                  {"screenshot": f"{i + 1:02d}_{key}"}]
    # with the hotbar: adventure mode, the HUD keep-alive (1.5 s) can replace the line before the shot
    steps += [{"server": ["gamemode adventure {player}", "effect give {player} minecraft:resistance 600 4 true"]}, {"wait": 3}]
    for key, comp in comps[:1] + comps[6:8]:
        for t in range(3):
            steps += [{"server": [f"title {{player}} actionbar {comp}"]}, {"wait": 0.15},
                      {"screenshot": f"hb_{key}_{t}"}, {"wait": 0.4}]
    steps += [{"server": ["title {player} clear", "gamemode adventure {player}"]}]
    return {"name": f"dialogue/art/{w}x{h}_g{s}",
            "client": {"size": f"{w}x{h}", "gui_scale": s, "install_pack": "yes", "render_distance": 6,
                       "lang": "ko_kr", "username": USER},
            "server": {"op": True},
            "steps": steps}


def main():
    pal = Palette(ROOT / "resourcepack" / "palette.yml")
    fonts = HD._Fonts(ROOT)
    missing = [n for n, *_ in HD.pieces(pal) if n not in GLYPHS]
    if missing:
        raise SystemExit(f"glyphs.json lacks {missing[:5]}...: run tools/pack/build.py first")
    comps = [(st[0], component(st, fonts, pal)) for st in HD.STATES]
    test_pack({st[3]["portrait"] for st in HD.STATES if st[3].get("portrait")})
    for w, h, s in ((1280, 720, 2), (1280, 960, 4)):
        doc = build(w, h, s, comps)
        out = HERE / f"hud_dialogue_art_g{s}.yml"
        text = "# GENERATED by tools/client/scripts/gen_hud_dialogue_art.py - HUD dialogue art in the real client.\n"
        text += yaml.safe_dump(doc, sort_keys=False, allow_unicode=False, width=1000000)
        out.write_text(text.replace("clear_chat: null", "clear_chat"))
        print(out.relative_to(ROOT), len(doc["steps"]), "steps")
    print(TEST_PACK.relative_to(ROOT))


if __name__ == "__main__":
    main()
