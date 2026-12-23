#!/usr/bin/env python3
"""Paints the installer's window (installer/assets): one 320 x 200 picture per state, in the pack's palette and pixel
font; the program shows them enlarged by whole numbers. Also the program icon and the launcher profile icon."""
from pathlib import Path
import io
import sys
import zipfile

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools/pack"))
from gen import mapbook as mb  # noqa: E402
from gen.screens import chamfer, frame_corners, mk, paint_frame  # noqa: E402
from rpack.palette import Palette  # noqa: E402

OUT = ROOT / "installer/assets"
W, H = 320, 200
BUTTON = (90, 138, 140, 26)   # x, y, w, h; main_windows.go
BAR = (60, 147, 200, 8)
pal = Palette(ROOT / "resourcepack/palette.yml")
pack = zipfile.ZipFile(ROOT / "resourcepack/build/resona-pack.zip")


def image(name):
    return Image.open(io.BytesIO(pack.read(name))).convert("RGBA")


def text(img, y, s, fill="parch.4", face="galmuri9.ttf", size=10, scale=1, x=None):
    m = mb.text_mask(s, face, size)
    t = mb.outlined(pal, m, fill)
    t = t.resize((t.width * scale, t.height * scale), 0)
    img.alpha_composite(t, ((W - t.width) // 2 if x is None else x, y))


def base():
    p = mk(W, H, pal)
    paint_frame(p, np.ones((H, W), dtype=bool))
    img = p.image().convert("RGBA")
    # the continent chart, sunk into the plate
    names = sorted(n for n in pack.namelist() if "/map/" in n and "/page" in n and "world" in n and n.endswith(".png"))
    chart = Image.new("RGBA", (304, 192))
    x = 0
    for n in names:
        part = image(n)
        chart.alpha_composite(part, (x, 0)) if x + part.width <= 304 else None
        x += part.width
    crop = np.asarray(chart.crop((36, 10, 296, 180)).resize((W - 12, H - 12), 0)).astype(float)
    yy, xx = np.mgrid[0:H - 12, 0:W - 12]
    d = np.hypot((xx - 154) / 190, (yy - 94) / 120)
    shade = np.clip(0.12 + 0.52 * d, 0.12, 0.62)[..., None]
    ink = np.array(pal.rgb("ink.1"), float)
    rgb = crop[..., :3] * shade + ink * (1 - shade)
    a = np.dstack([rgb, np.full(rgb.shape[:2], 255.0)]).round().astype(np.uint8)
    img.alpha_composite(Image.fromarray(a, "RGBA"), (6, 6))
    f = mk(W, H, pal)
    frame_corners(f, W, H, arm=22)
    img.alpha_composite(f.image().convert("RGBA"))
    logo = image("assets/resona/textures/font/tab/tab/logo.png")
    logo = logo.crop(logo.getbbox())
    k = 240 // logo.width
    logo = logo.resize((logo.width * k, logo.height * k), 0)
    img.alpha_composite(logo, ((W - logo.width) // 2, 24))
    return img, 24 + logo.height


def button(img, label, hover):
    x, y, w, h = BUTTON
    p = mk(w, h, pal)
    paint_frame(p, chamfer(np.ones((h, w), dtype=bool)))
    p.rect(5, 5, w - 6, h - 6, "gold.2" if hover else "gold.1")
    p.hline(5, w - 6, 5, "gold.4" if hover else "gold.3")
    p.hline(5, w - 6, h - 6, "gold.0")
    img.alpha_composite(p.image().convert("RGBA"), (x, y))
    m = mb.outlined(pal, mb.text_mask(label, "galmuri11.ttf", 12), "parch.5")
    img.alpha_composite(m, (x + (w - m.width) // 2, y + (h - m.height) // 2))


def state(name, line, sub="", label=None, color="parch.5"):
    for hover in ((False, True) if label else (False,)):
        img, y = base()
        text(img, y + 12, line, color, "galmuri11.ttf", 12)
        if sub:
            text(img, y + 32, sub, "parch.4")
        if label:
            button(img, label, hover)
        else:
            x, by, w, h = BAR
            p = mk(w + 4, h + 4, pal)
            p.rect(0, 0, w + 3, h + 3, "ink.0")
            p.rect(1, 1, w + 2, h + 2, "gold.2")
            p.rect(2, 2, w + 1, h + 1, "ink.2")
            img.alpha_composite(p.image().convert("RGBA"), (x - 2, by - 2))
        img.convert("RGB").save(OUT / f"{name}{'_hover' if hover else ''}.png", optimize=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    state("ready", "RESONA 전용 모드 설치", "마인크래프트 런처에 RESONA 프로필 추가", "설치")
    state("work", "설치 중", "프로필과 모드 내려받는 중")
    state("done", "설치 완료", "런처에서 RESONA 프로필을 고르고 플레이", "런처 열기", "gold.5")
    state("running", "마인크래프트 런처가 켜져 있음", "런처를 완전히 끈 뒤 다시 시도", "다시 시도")
    state("missing", "마인크래프트 런처를 찾지 못함", "공식 런처를 설치하고 한 번 실행한 뒤 다시 시도", "다시 시도")
    state("offline", "내려받기 실패", "인터넷 연결을 확인한 뒤 다시 시도", "다시 시도")
    state("failed", "설치하지 못함", "자세한 내용은 RESONA-Setup.log 파일에 기록", "다시 시도")
    icon = image("pack.png")
    icon.resize((256, 256), 0 if icon.width <= 128 else 1).save(OUT / "icon.png")
    icon.save(OUT / "icon_profile.png", optimize=True)  # the launcher takes 128 x 128
    print(icon.size, len(list(OUT.glob("*.png"))))
    sheet = Image.new("RGB", (1300, 1240))
    for i, n in enumerate(("ready", "ready_hover", "work", "done", "running", "missing")):
        sheet.paste(Image.open(OUT / f"{n}.png").resize((640, 400), 0), ((i % 2) * 650, (i // 2) * 410))
    if len(sys.argv) > 1:
        sheet.save(sys.argv[1])


if __name__ == "__main__":
    main()
