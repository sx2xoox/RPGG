#!/usr/bin/env python3
"""Every boss health bar with name and fill: resourcepack/build/previews/boss_bars.png (+ _enrage). [ids...] [--k=3]"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(HERE))
import yaml  # noqa: E402

from gen import boss_bars as B  # noqa: E402
from rpack.palette import Palette  # noqa: E402


def names():
    out = {}
    for f in (ROOT / "plugin/src/main/resources/content/mobs").glob("*.yml"):
        for k, v in (yaml.safe_load(f.read_text(encoding="utf-8")) or {}).items():
            if isinstance(v, dict) and v.get("boss"):
                out[k] = (v["name"], v["level"][0], [p["at"] for p in v["boss"]["phases"][1:]])
    return out


def main():
    pal, who = Palette(ROOT / "resourcepack/palette.yml"), names()
    ids = [a for a in sys.argv[1:] if a[0] != "-"] or list(B.BARS)
    k = next((int(a[4:]) for a in sys.argv if a.startswith("--k=")), 3)
    font = next(iter(sorted((ROOT / "resourcepack").rglob("*almuri9*.ttf"))), None)
    font = ImageFont.truetype(str(font), 10) if font else ImageFont.load_default()
    for rage in (False, True):
        cols = 1 if len(ids) < 4 else 2
        sh = Image.new("RGBA", (cols * (B.W + 14), -(-len(ids) // cols) * (B.H + 10)), (86, 104, 92, 255))
        for i, b in enumerate(ids):
            x, y = i % cols * (B.W + 14) + 7, i // cols * (B.H + 10) + 5
            im = B.frame(pal, b, rage)
            f = .24 if rage else .72
            w = round(B.IN * f)
            im.alpha_composite(B.tile(pal, "bone", B.PLAIN, 9), (B.X0 + w, 0))
            im.alpha_composite(B.tile(pal, "crim", B.PLAIN, w) if rage else B.tile(pal, B.BARS[b][1], B.BARS[b][2], w), (B.X0, 0))
            for at in who[b][2]:
                im.alpha_composite(B.pip(pal, "gold", B.BARS[b][3], at < f), (B.X0 + round(B.IN * at) - 3, 0))
            d = ImageDraw.Draw(im)
            d.fontmode = "1"
            n, l = who[b][0], f"  Lv.{who[b][1]}"
            t = d.textlength(n + l, font=font)
            d.text((125 - t // 2, 4), n, fill=(237, 230, 214), font=font)
            d.text((125 - t // 2 + d.textlength(n, font=font), 4), l, fill=(240, 96, 90), font=font)
            sh.alpha_composite(im, (x, y))
        out = ROOT / f"resourcepack/build/previews/boss_bars{'_enrage' if rage else ''}.png"
        sh.resize((sh.width * k, sh.height * k), Image.NEAREST).convert("RGB").save(out)
        print(out)


if __name__ == "__main__":
    main()
