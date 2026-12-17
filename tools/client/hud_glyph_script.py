#!/usr/bin/env python3
"""Writes tools/client/scripts/hud_glyphs.yml: shows the HUD mock scenes of tools/pack/hud_preview.py
in the real 26.4 client, using only vanilla commands (title actionbar + two WHITE/PROGRESS boss bars),
so the HUD glyph art, ascents and advances can be checked in-game before the HUD module exists.

    python3 tools/client/hud_glyph_script.py && \
    python3 tools/client/session.py --script tools/client/scripts/hud_glyphs.yml

Each compose() line of hud_preview becomes one text component: glyphs in their glyphs.json fonts,
pen moves with resona:space (U+F000+n / U+F800+n), ending with the pen back on the origin (zero width,
exactly like the HUD module will do). Skill icons (preview stand-ins) are left out. Strings use SNBT
\\u escapes so the console command stays ASCII.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "pack"))

import hud_preview as HP  # noqa: E402

GLYPHS = json.loads((ROOT / "plugin/src/main/resources/glyphs.json").read_text())["glyphs"]
OUT = ROOT / "tools/client/scripts/hud_glyphs.yml"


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
        self.parts: list[tuple[str, str, int | None]] = []   # (font, text, color)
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
        comps = []
        for font, text, color in self.parts:
            c = {"text": text, "shadow_color": 0}
            if font != "minecraft:default":
                c["font"] = font
            if color is not None:
                c["color"] = "#%06x" % color
                c.pop("shadow_color")
            comps.append(c)
        body = ",".join("{" + ",".join(f'"{k}":' + (f'"{esc(v)}"' if isinstance(v, str) else str(v))
                                         for k, v in c.items()) + "}" for c in comps)
        return '{"text":"","extra":[' + body + "]}"


def line_component(items) -> str:
    b = Builder()
    for kind, payload, x in items:
        if kind == "glyph":
            rec = GLYPHS[payload]
            b.move(x)
            b.add(rec["font"], rec["char"])
            b.pen = x + rec["width"]
        elif kind == "text":
            s, rgb = payload
            b.move(x)
            b.add("minecraft:default", s, (rgb[0] << 16) | (rgb[1] << 8) | rgb[2])
            b.pen = x + HP.text_width(s)
    return b.component()


def capture(ctx, kind, state):
    lines = []
    orig = HP.HudLine.render

    def rec(self, dst, cx, line_top, k):
        lines.append((line_top, list(self.items)))
    HP.HudLine.render = rec
    try:
        HP.compose(ctx, kind, 1, state)
    finally:
        HP.HudLine.render = orig
    return lines


def main():
    ctx = HP.build.run(check=True)
    steps = [{"wait_join": 300},
             {"server": ["time set noon", "weather clear", "gamemode adventure {player}", "effect give {player} resistance infinite 255 true",
                         "bossbar remove resona:qa1", "bossbar remove resona:qa2",
                         'bossbar add resona:qa1 ""', 'bossbar add resona:qa2 ""',
                         "bossbar set resona:qa1 color white", "bossbar set resona:qa2 color white",
                         "bossbar set resona:qa1 style progress", "bossbar set resona:qa2 style progress",
                         "bossbar set resona:qa1 players {player}", "bossbar set resona:qa2 players {player}"]},
             {"look": [0, -5]},
             {"wait_world": 180},
             {"clear_chat": None}]
    for kind in ("fields", "snow", "cave"):
        lines = capture(ctx, kind, HP.STATES[kind])
        cmds = []
        for line_top, items in lines:
            comp = line_component([i for i in items if i[0] != "icon"])
            if line_top == HP.HGT - 72:
                bar_cmd = f"title {{player}} actionbar {comp}"
            elif line_top == 3:
                cmds.append(f"bossbar set resona:qa1 name {comp}")
            elif line_top == 22:
                cmds.append(f"bossbar set resona:qa2 name {comp}")
        cmds.append(bar_cmd)
        steps += [{"server": cmds}, {"clear_chat": None}, {"wait": 1}, {"screenshot": f"hud_{kind}"}]
    steps.append({"server": ["bossbar remove resona:qa1", "bossbar remove resona:qa2", "title {player} clear"]})
    doc = {"name": "hud_glyphs",
           "client": {"size": "1920x1080", "gui_scale": 3, "install_pack": "yes", "render_distance": 4},
           "steps": steps}
    import yaml
    text = "# GENERATED by tools/client/hud_glyph_script.py - HUD glyph art checked in the real client.\n"
    text += yaml.safe_dump(doc, sort_keys=False, allow_unicode=False, width=100000)
    OUT.write_text(text.replace("clear_chat: null", "clear_chat"))
    print(f"wrote {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
