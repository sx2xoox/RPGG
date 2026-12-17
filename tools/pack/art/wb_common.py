"""Shared helpers for the weapons-B authoring scripts (tools/pack/art/weapons_b*.py).

A drawing is a list of equal-length strings. Letters/digits are palette keys, '.' is empty.
``outline()`` adds the standard 1 px ink.1 outline around the drawing (4-neighbour, so a
1-2 px diagonal shaft gets the clean 1:1 staircase of a vanilla rod). Markers in a drawing:

    '*'  force an outline pixel here        '_'  keep this empty pixel empty (no outline)

Keys listed in ``noline`` are painted but do not spawn outline pixels (used sparingly for a
glow pixel that sits on the outline ring itself).

The written sprite files (resourcepack/sprites/...) are the source of truth for the build;
these scripts only make the drawings easy to re-run when redesigning.
"""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
SPRITES = ROOT / "resourcepack" / "sprites"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "weapons_b"

N4 = ((-1, 0), (1, 0), (0, -1), (0, 1))


def outline(rows, noline=""):
    h = len(rows)
    w = max(len(r) for r in rows)
    rows = [r.ljust(w, ".") for r in rows]

    def filled(y, x):
        return 0 <= y < h and 0 <= x < w and rows[y][x] not in ".*_" and rows[y][x] not in noline

    out = []
    for y in range(h):
        line = []
        for x in range(w):
            ch = rows[y][x]
            if ch == "*":
                line.append("o")
            elif ch == "_":
                line.append(".")
            elif ch != ".":
                line.append(ch)
            elif any(filled(y + dy, x + dx) for dy, dx in N4):
                line.append("o")
            else:
                line.append(".")
        out.append("".join(line))
    return out


def check(sid, rows, size=16):
    assert len(rows) == size, f"{sid}: {len(rows)} rows"
    for i, r in enumerate(rows):
        assert len(r) == size, f"{sid}: row {i} has {len(r)} cols: {r!r}"


def write_sprite(rel: str, comment: str, keys: dict, px: list[str], extra_header: str = ""):
    """rel: sprite id below resourcepack/sprites (no extension)."""
    used = set("".join(px)) - {"."}
    missing = used - set(keys) - {"o"}
    if missing:
        raise SystemExit(f"{rel}: undefined keys {sorted(missing)}")
    lines = [f"# {comment}"]
    if extra_header:
        lines += [f"# {l}" for l in extra_header.splitlines()]
    lines += ["keys:"]
    if "o" in used:
        lines.append("  o: ink.1")
    for k in sorted(keys):
        if k in used:
            lines.append(f"  {k}: {keys[k]}")
    lines.append("pixels: |")
    lines += ["  " + r for r in px]
    path = SPRITES / (rel + ".yml")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    return path


def load_palette():
    import sys
    sys.path.insert(0, str(ROOT / "tools" / "pack"))
    from rpack.palette import Palette
    return Palette(ROOT / "resourcepack" / "palette.yml")


def to_image(px, keys, pal):
    from PIL import Image
    h, w = len(px), len(px[0])
    im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for y, r in enumerate(px):
        for x, ch in enumerate(r):
            if ch == ".":
                continue
            ref = "ink.1" if ch == "o" else keys[ch]
            im.putpixel((x, y), pal.rgba(ref))
    return im


BGS = {"dark": (32, 30, 34, 255), "mid": (110, 110, 116, 255), "sky": (150, 190, 240, 255),
       "grass": (91, 135, 58, 255)}


def sheet(images, path, title="", scale=8, cols=8):
    """images: list of (label, PIL image). Renders each at xscale on dark and mid, plus x1/x2 in a
    vanilla-like inventory slot and on sky/grass, so 1x readability can be judged."""
    from PIL import Image, ImageDraw
    cell_w = 16 * scale * 2 + 24 + 64
    cell_h = 16 * scale + 40
    rows = (len(images) + cols - 1) // cols
    W = min(cols, len(images)) * cell_w + 16
    H = rows * cell_h + 40
    sh = Image.new("RGBA", (W, H), (20, 18, 20, 255))
    d = ImageDraw.Draw(sh)
    d.text((8, 8), title, fill=(242, 196, 109, 255))
    for i, (label, im) in enumerate(images):
        cx = 8 + (i % cols) * cell_w
        cy = 32 + (i // cols) * cell_h
        for j, bg in enumerate(("dark", "mid")):
            bx = cx + j * (16 * scale + 8)
            sh.paste(BGS[bg], (bx, cy, bx + 16 * scale, cy + 16 * scale))
            big = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
            sh.alpha_composite(big, (bx, cy))
        # x1 / x2 tiles
        tx = cx + 2 * (16 * scale + 8)
        for k, bg in enumerate(("dark", "mid", "sky", "grass")):
            for s, off in ((1, 0), (2, 20)):
                x0, y0 = tx + off, cy + k * 34
                sh.paste(BGS[bg], (x0, y0, x0 + 16 * s + 2, y0 + 16 * s + 2))
                sh.alpha_composite(im.resize((16 * s, 16 * s), Image.NEAREST), (x0 + 1, y0 + 1))
        d.text((cx, cy + 16 * scale + 4), label, fill=(237, 230, 214, 255))
    path.parent.mkdir(parents=True, exist_ok=True)
    sh.save(path)
    return path
