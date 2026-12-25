#!/usr/bin/env python3
"""Every boss health bar: resourcepack/build/previews/boss_bars.png and boss_bars.gif. [ids...] [--k=2] [--rage]"""
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(HERE))
import yaml  # noqa: E402

from gen import boss_bars as B  # noqa: E402

K = B.K


def names():
    out = {}
    for f in (ROOT / "plugin/src/main/resources/content/mobs").glob("*.yml"):
        for k, v in (yaml.safe_load(f.read_text(encoding="utf-8")) or {}).items():
            if isinstance(v, dict) and v.get("boss"):
                out[k] = (v["name"], v["level"][0], [p["at"] for p in v["boss"]["phases"][1:]])
    return out


def bar(boss, k, frac, who, font, rage):
    im = Image.new("RGBA", ((B.W + 2) * K, 27 * K))
    put = lambda a, x, y: im.alpha_composite(Image.fromarray(a, "RGBA"), (round(x * K), round(y * K)))  # noqa: E731
    w, y = round(B.W * frac), 18
    put(B.fluid(boss, k), 1, y)
    if w < B.W:
        put(B.trough(B.W - w, True), 1 + w, y)
        put(B.flat(min(12, B.W - 2 - w), "f3e6cf", 205), 1 + w, y)
        put(B.surface(), 1 + w - 6, y)
    put(B.frame("ff4a3c" if rage else B.BARS[boss][4]), 0, y - 1)
    for at in who[boss][2]:
        put(B.tick(at < frac), 1 + round(B.W * at), y)
    im = im.resize((im.width * 2, im.height * 2), Image.NEAREST)
    F, P = B.FINE, B.PAD
    name, num = B.name_image(boss, who[boss][0]), font
    level = ["lv", *str(who[boss][1])]
    nw, lv = name.width // F - 2 * P, num["lv"].width // F - 2 * P
    total = nw + 5 + lv + B.DIGIT * (len(level) - 1)

    def at(img, x):
        im.alpha_composite(img, ((1 + x - P) * F, F))
    x = B.W // 2 - total // 2
    at(name, x)
    x += nw + 5
    for c in level:
        at(num[c], x)
        x += lv if c == "lv" else B.DIGIT
    pc = str(round(frac * 100))
    x = B.W - (num["percent"].width // F - 2 * P)
    at(num["percent"], x)
    for c in reversed(pc):
        x -= B.DIGIT
        at(num[c], x)
    return im


def main():
    who = names()
    ids = [a for a in sys.argv[1:] if a[0] != "-"] or list(B.BARS)
    k = next((int(a[4:]) for a in sys.argv if a.startswith("--k=")), 2)
    rage = "--rage" in sys.argv
    font = B.numbers()
    cols = 1 if len(ids) < 4 else 3
    cw, ch = (B.W + 16) * B.FINE, 34 * B.FINE

    def sheet(f):
        sh = Image.new("RGBA", (cols * cw, -(-len(ids) // cols) * ch), (96, 122, 112, 255))
        for i, b in enumerate(ids):
            sh.alpha_composite(bar(b, f, .30 if rage else .74, who, font, rage), (i % cols * cw + 28, i // cols * ch + 12))
        return sh.convert("RGB")
    out = ROOT / "resourcepack/build/previews/boss_bars.png"
    s = sheet(0)
    s.resize((s.width * k // 4, s.height * k // 4), Image.NEAREST).save(out)
    print(out)
    if "--gif" in sys.argv:
        fs = [sheet(f) for f in range(B.FRAMES)]
        fs[0].save(out.with_suffix(".gif"), save_all=True, append_images=fs[1:], duration=100, loop=0)
        print(out.with_suffix(".gif"))


if __name__ == "__main__":
    main()
