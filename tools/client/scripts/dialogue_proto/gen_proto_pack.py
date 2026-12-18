#!/usr/bin/env python3
"""THROWAWAY prototype pack for the HUD dialogue study (docs/modules/hud_dialogue.md §2).

Copies resourcepack/build/resona-pack.zip and adds one font, ``resona:dlgproto`` (bitmap pieces of a dialogue box
drawn on the action-bar line) plus TTF line fonts ``resona:dlgproto/t<b>`` / ``h<b>`` (Galmuri of the main pack at
new heights). Nothing here is shipped: the ART track draws the final pieces under tools/pack/gen/ with the names
of the spec. The Java side is gg.resona.hud.dialogue.DialogueProbe (code points below must match it).

Geometry (GUI px): x relative to the screen centre, ``b`` = distance of a row from the screen bottom
(row y = H - b). On the action bar a bitmap glyph whose top row is at H - b has ascent = b - 65; a Galmuri9 line
whose Hangul top is at H - b has shift 74 - b, Galmuri11 shift 76 - b.

    python3 tools/client/scripts/dialogue_proto/gen_proto_pack.py      # -> resourcepack/build/dialogue_proto_pack.zip
"""
from __future__ import annotations

import io
import json
import sys
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[4]
sys.path.insert(0, str(ROOT / "tools" / "pack"))
from rpack.palette import Palette          # noqa: E402
from gen.screens import mk, paint_rings, plate_mask, erode, portrait_frame, frame_corners  # noqa: E402

SRC = ROOT / "resourcepack" / "build" / "resona-pack.zip"
OUT = ROOT / "resourcepack" / "build" / "dialogue_proto_pack.zip"
PREVIEW = ROOT / "resourcepack" / "build" / "screens" / "dialogue" / "proto" / "proto_pieces_x4.png"
NS = "resona"
pal = Palette(ROOT / "resourcepack" / "palette.yml")

BODY_ALPHA = 232          # panel floor opacity (about 91 %)


def asc(b_top: int) -> int:
    return b_top - 65


# ------------------------------------------------------------------ pieces
def box(w=340, h=74):
    """Main box: ink outline, engraved gold line, ink rim, translucent ink floor, corner filigree."""
    p = mk(w, h, pal)
    m = plate_mask(w, h, 2)
    tones = (("ink.1", "ink.1", "ink.1"), ("gold.3", "gold.1", "gold.2"), ("ink.0", "ink.0", "ink.0"))
    lv = paint_rings(p, m, tones)
    inner = lv[3]
    ys, xs = np.nonzero(inner)
    for y, x in zip(ys, xs):
        p.px(x, y, "ink.2", BODY_ALPHA)
    # text tray right of the portrait column (x 64 .. w-6), recessed
    for x in range(66, w - 6):
        p.px(x, 6, "ink.1", BODY_ALPHA)
    # hint rail: hairline above the key row
    for x in range(66, w - 6):
        p.px(x, h - 22, "ink.1", 200)
        p.px(x, h - 21, "ink.3", 200)
    frame_corners(p, w, h, "cyan", arm=14)
    return p.image()


def name_tab(w=110, h=16):
    p = mk(w, h, pal)
    m = np.zeros((h, w), dtype=bool)
    for j in range(h):
        cut = int(abs(j - 7.5))
        m[j, 2:w - 1 - cut] = True
    m[0, 2] = m[h - 1, 2] = False
    paint_rings(p, m, (("ink.1", "ink.1", "ink.1"), ("gold.4", "gold.2", "gold.3"), ("ink.0", "ink.0", "ink.0"),
                       ("ink.1", "ink.1", "ink.1")))
    return p.image()


def arrow(frame: int):
    p = mk(9, 7, pal)
    rows = ["#######", ".#####.", "..###..", "...#..."]
    for j, r in enumerate(rows):
        for i, ch in enumerate(r):
            if ch == "#":
                p.px(1 + i, 1 + j, "gold.4" if j == 0 else "gold.3")
    for i in range(9):
        for j in range(7):
            if p.a[j, i, 3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    xx, yy = i + dx, j + dy
                    if 0 <= xx < 9 and 0 <= yy < 7 and p.a[yy, xx, 3] and tuple(p.a[yy, xx, :3]) != pal.rgb("ink.1"):
                        p.px(i, j, "ink.1")
                        break
    return p.image()


GLYPH5 = {
    "F": ["###", "#..", "##.", "#..", "#.."], "1": [".#.", "##.", ".#.", ".#.", "###"],
    "2": ["##.", "..#", ".#.", "#..", "###"], "3": ["##.", "..#", ".#.", "..#", "##."],
    "4": ["#.#", "#.#", "###", "..#", "..#"], "S": [".##", "#..", ".#.", "..#", "##."],
    "H": ["#.#", "#.#", "###", "#.#", "#.#"], "I": ["###", ".#.", ".#.", ".#.", "###"],
    "T": ["###", ".#.", ".#.", ".#.", ".#."], "-": ["...", "...", "###", "...", "..."],
}


def keycap(label: str, active=True):
    """Key chip: raised dark key with a gold rim and the key label in a 3x5 pixel font."""
    tw = len(label) * 4 - 1
    w, h = max(11, tw + 6), 11
    p = mk(w, h, pal)
    m = plate_mask(w, h, 1)
    rim = ("gold.3", "gold.1", "gold.2") if active else ("ink.5", "ink.4", "ink.4")
    paint_rings(p, m, (("ink.1", "ink.1", "ink.1"), rim, ("ink.3", "ink.3", "ink.3")))
    x = 3
    for ch in label:
        g = GLYPH5[ch]
        for j, r in enumerate(g):
            for i, c in enumerate(r):
                if c == "#":
                    p.px(x + i, 3 + j, "parch.5" if active else "ui.2")
        x += 4
    return p.image()


def wheel_cap():
    p = mk(9, 11, pal)
    m = plate_mask(9, 11, 2)
    paint_rings(p, m, (("ink.1", "ink.1", "ink.1"), ("gold.3", "gold.1", "gold.2"), ("ink.3", "ink.3", "ink.3")))
    p.vline(4, 2, 5, "cyan.4")
    p.hline(2, 6, 6, "ink.1")
    return p.image()


def choice_row(state: str, number: int, w=164, h=14):
    """Choice row inside the choice box: side borders of the box + row plate + key chip with its number."""
    p = mk(w, h, pal)
    # box side borders (outline, gold line, rim) and translucent floor
    for y in range(h):
        p.px(0, y, "ink.1"); p.px(1, y, "gold.3"); p.px(2, y, "ink.0")
        p.px(w - 1, y, "ink.1"); p.px(w - 2, y, "gold.1"); p.px(w - 3, y, "ink.0")
        for x in range(3, w - 3):
            p.px(x, y, "ink.2", BODY_ALPHA)
    x0, x1, y0, y1 = 4, w - 5, 1, h - 2
    if state == "s":
        rw, rh = x1 - x0 + 1, y1 - y0 + 1
        m = plate_mask(rw, rh, 1)
        lv = paint_rings(p, np.pad(m, ((y0, h - y1 - 1), (x0, w - x1 - 1))),
                         (("gold.3", "gold.1", "gold.2"), ("ink.3", "ink.3", "ink.3")))
        p.hline(22, x1 - 12, y1 - 1, "cyan.2")
        # chevron marker at the right
        cx = x1 - 6
        for k in range(4):
            p.px(cx + k - 1, 3 + k, "gold.4")
            p.px(cx + k - 1, 9 - k, "gold.3")
        p.px(cx + 3, 6, "gold.4")
    elif state == "d":
        for x in range(x0, x1 + 1):
            p.px(x, y1, "ink.1", 160)
    else:
        for x in range(x0 + 2, x1 - 1):
            p.px(x, y1, "ink.1", 160)
            p.px(x, y1 + 1 if y1 + 1 < h else y1, "ink.3", 120)
    cap = keycap("", active=state != "d")      # the key number is drawn with the row's text font
    p.paste(cap, 6, 1 if state != "x" else 1)
    if state == "d":
        # small lock right of the chip
        lx, ly = x1 - 9, 3
        p.rect(lx, ly + 3, lx + 5, ly + 7, "ink.5"); p.bevel_rect(lx + 1, ly, lx + 4, ly + 3, "ink.6", "ink.4")
        p.px(lx + 2, ly + 5, "ink.1"); p.px(lx + 3, ly + 5, "ink.1")
    return p.image()


def choice_cap(top: bool, w=164, h=5):
    p = mk(w, h, pal)
    m = plate_mask(w, h * 2, 2)
    m = m[:h] if top else m[h:]
    tones = (("ink.1", "ink.1", "ink.1"), ("gold.3", "gold.1", "gold.2"), ("ink.0", "ink.0", "ink.0"))
    lv = paint_rings(p, m, tones)
    ys, xs = np.nonzero(lv[3])
    for y, x in zip(ys, xs):
        p.px(x, y, "ink.2", BODY_ALPHA)
    if top:
        p.diamond(w // 2, 1, 2, "gold", "cyan", 0)
    return p.image()


def portrait_frame_hud():
    img = portrait_frame(pal)
    return img.crop((0, 0, 56, 56))


# ------------------------------------------------------------------ assembly
def main():
    src = zipfile.ZipFile(SRC)
    portraits = {}
    for pid in ("brita", "mira", "garon"):
        portraits[pid] = Image.open(io.BytesIO(src.read(f"assets/{NS}/textures/font/screen/screen/portrait/{pid}.png"))).convert("RGBA")
    pieces = []   # (name, image, ascent)
    bx = box()
    pieces += [("box.l", bx.crop((0, 0, 170, 74)), asc(112)), ("box.r", bx.crop((170, 0, 340, 74)), asc(112))]
    pieces += [("pframe", portrait_frame_hud(), asc(105))]
    for pid, im in portraits.items():
        pieces.append((f"portrait.{pid}", im, asc(101)))
    pieces += [("tab", name_tab(), asc(120))]
    pieces += [("arrow.0", arrow(0), asc(64)), ("arrow.1", arrow(1), asc(63))]
    pieces += [("key.f", keycap("F"), asc(55)), ("key.shift", keycap("SHIFT"), asc(55)), ("key.wheel", wheel_cap(), asc(55)),
               ("key.14", keycap("1-4"), asc(55))]
    pieces += [("cbox.bottom", choice_cap(False), asc(119))]
    for n in range(1, 5):
        pieces.append((f"cbox.top{n}", choice_cap(True), asc(124 + 14 * n)))
    for k in range(4):
        for st in ("n", "s", "d"):
            pieces.append((f"crow{k}.{st}", choice_row(st, k + 1), asc(133 + 14 * k)))

    providers = []
    files = {}
    manifest = {}
    for i, (name, im, a) in enumerate(pieces):
        cp = 0xE000 + i
        h = im.height
        file_rel = f"font/dlgproto/{name.replace('.', '_')}"
        img = im
        if a > h:
            pad = Image.new("RGBA", (im.width, a), (0, 0, 0, 0))
            pad.paste(im, (0, 0))
            img, h = pad, a
        buf = io.BytesIO()
        img.save(buf, "PNG")
        files[f"assets/{NS}/textures/{file_rel}.png"] = buf.getvalue()
        providers.append({"type": "bitmap", "file": f"{NS}:{file_rel}.png", "ascent": a, "height": h, "chars": [chr(cp)]})
        opaque = np.nonzero(np.asarray(im)[:, :, 3].max(axis=0))[0]
        adv = int(opaque.max()) + 2 if len(opaque) else 1
        manifest[name] = {"cp": f"U+{cp:04X}", "width": adv, "w": im.width, "h": im.height, "ascent": a}
    files[f"assets/{NS}/font/dlgproto.json"] = json.dumps({"providers": providers}).encode()
    # TTF line fonts: body t<b> (Galmuri9 size 10), heading h<b> (Galmuri11 size 12)
    body = [101, 88, 75, 54, 131, 145, 159, 173]
    for b in body:
        files[f"assets/{NS}/font/dlgproto/t{b}.json"] = json.dumps({"providers": [{
            "type": "ttf", "file": f"{NS}:screen/galmuri9.ttf", "size": 10, "oversample": 1.0, "shift": [0, 74 - b], "skip": ""}]}).encode()
    for b in (118,):
        files[f"assets/{NS}/font/dlgproto/h{b}.json"] = json.dumps({"providers": [{
            "type": "ttf", "file": f"{NS}:screen/galmuri11.ttf", "size": 12, "oversample": 1.0, "shift": [0, 76 - b], "skip": ""}]}).encode()

    OUT.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as z:
        for info in src.infolist():
            z.writestr(info, src.read(info.filename))
        for k, v in sorted(files.items()):
            z.writestr(k, v)
    # x4 preview sheet of the pieces
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    W = 4 * 360
    rows, y, x, rh = [], 8, 8, 0
    for name, im, a in pieces:
        if x + im.width * 4 > W - 8:
            x, y = 8, y + rh + 8
            rh = 0
        rows.append((x, y, im))
        x += im.width * 4 + 8
        rh = max(rh, im.height * 4)
    sheet = Image.new("RGBA", (W, y + rh + 8), pal.rgba("ink.4"))
    for x, y, im in rows:
        sheet.alpha_composite(im.resize((im.width * 4, im.height * 4), Image.NEAREST), (x, y))
    sheet.save(PREVIEW)
    print(json.dumps(manifest, indent=1))
    print(f"wrote {OUT} ({len(pieces)} glyphs, {len(body) + 1} line fonts)")


if __name__ == "__main__":
    main()
