#!/usr/bin/env python3
"""Every boss health bar: resourcepack/build/previews/boss_bars.png and boss_bars.gif. [ids...] [--k=2] [--rage]"""
import math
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


class Drain:
    """gg.resona.hud.layout.Drain"""
    def __init__(self, v):
        self.last = self.value = v
        self.heat, self.age = 0., 99

    def step(self, cur, dt=.1):
        self.age += 1
        if cur < self.last - 1e-9:
            self.heat = 1.
            if self.age >= 5:
                self.age = 0
        else:
            self.heat = max(0, self.heat - dt / .9)
        self.last = cur
        self.value = max(cur, cur + (self.value - cur) * math.exp(-dt / .5) - .02 * dt)
        return self


def drained(put, w, y, k, dr):
    e = B.W - w
    if not e:
        return
    lost = min(round(B.W * dr.value), B.W - 2) - w
    calm = 2 if dr.heat > .6 else 1 if dr.heat > .15 else 0
    wave = (k if calm else k // 2) % B.WAVES
    put(B.trough(e, True), 1 + w, y) if lost <= 0 else put(B.trough(e - lost, True), 1 + w + lost, y)
    if lost > 0:
        base = (1 - dr.heat) * 7
        n = min(14, max(1, lost // 2))
        for i in range(n):
            a, b = lost * i // n, lost * (i + 1) // n
            lv = min(len(B.VEILS) - 1, round(base + i / n * (len(B.VEILS) - 1 - base * .5)))
            put(B.veil(b - a, B.VEILS[lv]), 1 + w + a, y)
    if B.EDGE_L <= w <= B.W - B.EDGE_R - B.CAP:
        put(B.edge(B.SWING[calm], wave, lost > 0), 1 + w - B.EDGE_L, y)
    if dr.age < B.SPRAY and w + B.SPRAY_W < B.W - 2:
        put(B.spray(dr.age), 1 + w, y)


def bar(boss, k, frac, who, font, rage, dr=None):
    im = Image.new("RGBA", ((B.W + 2) * K, 27 * K))
    put = lambda a, x, y: im.alpha_composite(Image.fromarray(a, "RGBA"), (round(x * K), round(y * K)))  # noqa: E731
    w, y = round(B.W * frac), 18
    put(B.fluid(boss, k), 1, y)
    drained(put, w, y, k, dr or Drain(frac))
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

    def sheet(f, frac=.30 if rage else .74, dr=None):
        sh = Image.new("RGBA", (cols * cw, -(-len(ids) // cols) * ch), (96, 122, 112, 255))
        for i, b in enumerate(ids):
            sh.alpha_composite(bar(b, f, frac, who, font, rage, dr), (i % cols * cw + 28, i // cols * ch + 12))
        return sh.convert("RGB")
    out = ROOT / "resourcepack/build/previews/boss_bars.png"
    s = sheet(0)
    s.resize((s.width * k // 4, s.height * k // 4), Image.NEAREST).save(out)
    print(out)
    if "--gif" in sys.argv:
        fs, hp, dr = [], .92, Drain(.92)
        for f in range(2 * B.FRAMES):                       # small hits, one great one, a rest
            hp -= .035 if f in (6, 11, 16, 21, 26) else .2 if f == 36 else .06 if f in (56, 60) else 0
            fs.append(sheet(f % B.FRAMES, hp, dr.step(hp)))
        strip = Image.new("RGB", (cw, 12 * ch))
        for i, f in enumerate((5, 6, 7, 16, 35, 36, 37, 38, 40, 42, 45, 50)):
            strip.paste(fs[f].crop((0, 0, cw, ch)), (0, i * ch))
        strip.save(out.with_name("boss_bars_hits.png"))
        fs[0].save(out.with_suffix(".gif"), save_all=True, append_images=fs[1:], duration=100, loop=0)
        print(out.with_suffix(".gif"))


if __name__ == "__main__":
    main()
