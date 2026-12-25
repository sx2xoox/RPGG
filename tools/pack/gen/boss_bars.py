"""Boss health bars: a hairline frame with a slowly flowing fluid in the colours of the boss (docs/ART.md §13.2).

The fluid is a seamless loop of ``FRAMES`` pictures the plugin steps through (``hud/render/TopRenderer``). Everything is
drawn at two texels per GUI pixel, a bar in two halves (a font glyph may not be wider than 256 texels). What is not
filled is covered from the right, so the fluid never has to be cut.
``python3 tools/pack/preview_boss_bars.py`` shows them all, still and moving.
"""
from __future__ import annotations

import math
from pathlib import Path

import numpy as np
import yaml
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

K = 2                       # texels per GUI pixel
W, FILL_H = 200, 7          # the fluid, GUI pixels
HALF = W // 2
FRAMES = 40
RUNS = [1, 2, 4, 8, 16, 32, 64, 128]
CAP = 3                     # the rounded right end
FILL_ASCENT, FRAME_ASCENT = -9, -8      # fluid rows: title line top + 16 .. + 22

# id: colours of the fluid, deep -> body -> second -> light; last the frame
BARS = {
    "bandit_king_bran": ("3a0b0c", "a3231f", "dd7a2c", "ffd694", "e0b67a"),
    "cog_queen_clocara": ("2c1109", "a04a1c", "dd9f31", "ffeab0", "d8b878"),
    "mirror_queen_isera": ("7a4a78", "e78bb0", "b5d6f4", "ffffff", "f6e2ec"),
    "silent_king_orvin": ("0b1b3e", "2a5fb4", "78c6ee", "effcff", "c4dcf0"),
    "bog_matron_hessa": ("0f2212", "3b6e2e", "98953a", "f0dc86", "b9bd80"),
    "devourer_amur": ("16082c", "562a9e", "b13fbe", "f6bcff", "b9a6cc"),
    "archbishop_serban": ("1b0a2a", "652688", "cf9f3e", "fff2c0", "e2c57c"),
    "herald_of_silence": ("201d26", "6c6672", "b9824a", "f7e4be", "cfc4b4"),
    "sawmill_ox": ("200a08", "941d14", "ee641c", "ffd877", "b7a8a0"),
    "dune_whale": ("6b4519", "d3a04a", "78c8bc", "fffae6", "f0dcae"),
    "ferry_crane": ("090e20", "203f72", "4a8db0", "ffd488", "aab8cc"),
    "pit_catcher": ("1f1613", "71513d", "c96c2c", "ffcc86", "c0aa94"),
    "velkar": ("05161c", "116c7a", "4fe2de", "f8f2da", "ddd2b4"),
    "rift_millstone": ("3a2b16", "957646", "dfc068", "fff7d0", "d4c6a4"),
    "rift_winch": ("1b1a1c", "8c680f", "f4bd20", "fff4b0", "dcc684"),
    "rift_mirror_tailor": ("2b0515", "9a143e", "e65c84", "ffe6da", "ecc6bc"),
    "rift_crypt_warden": ("101b2a", "3a5d80", "92bad0", "fbfeff", "c6d2da"),
    "rift_sluice_root": ("0a221d", "1c7c6a", "6ad092", "e2ffdc", "b4ccb4"),
    "rift_choir_conductor": ("120926", "3d2b90", "9352d8", "f6deff", "c2b4de"),
    "rift_tongueless_bell": ("2f1b06", "ad7a18", "f4cc54", "fffde6", "ecd598"),
    "rift_veil_fold": ("0c1332", "32508f", "a4b6d2", "f4faff", "bccbe0"),
    "plowbadger": ("22150b", "6d4524", "a8894e", "f0dfae", "c9b48e"),
    "nailback": ("20150f", "7c3f22", "98a0a6", "f0f2ee", "b8b4ae"),
    "emptyshadow": ("3a1d0c", "c06a2c", "f2c48a", "fffaf0", "ecd9bc"),
    "soundowl": ("1c2430", "6e7f92", "d2b45c", "fffbea", "d0d2cc"),
    "coldember": ("120e10", "3c3438", "c8481c", "ffc070", "a69c98"),
    "spareleg": ("141222", "4c4a62", "8458b8", "dcc2f6", "b0aebe"),
    "undercloud": ("0c2420", "2c6a5e", "8fb8a4", "eefcf0", "b6ccc0"),
    "gudrun": ("121a2e", "31486e", "a9b4be", "ffffff", "ccd2d8"),
    "rinomaren": ("16260f", "4c7430", "b8a858", "f6f0bc", "c8c496"),
    "isolde": ("1c1030", "58398a", "6fa6d8", "f0f8ff", "c4bcd6"),
    "ottma": ("2a180b", "7a4a22", "d8a63a", "fff0b4", "d6bc8a"),
    "camillo": ("0c1722", "24506c", "8a99a4", "f2f6f6", "aebac2"),
    "ransha": ("2c1006", "c2521a", "f09a3c", "fff4e0", "e8cda8"),
}
STOPS = (.0, .36, .68, 1.0)


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float)


def pill(w, h, r):
    """Coverage of a rounded box, texels."""
    ys, xs = np.mgrid[0:h, 0:w] + .5
    dx, dy = np.maximum(np.maximum(r - xs, xs - (w - r)), 0), np.maximum(np.maximum(r - ys, ys - (h - r)), 0)
    return np.clip(r + .5 - np.hypot(dx, dy), 0, 1)


def field(seed, k):
    """The fluid at frame ``k``: long silk currents folding into each other, and how close a point is to a bright seam."""
    rng = np.random.default_rng(seed)
    p = rng.uniform(0, 2 * math.pi, 12)
    t = 2 * math.pi * k / FRAMES
    ys, xs = np.mgrid[0:FILL_H * K, 0:W * K] / K + .25
    x, y = xs, ys * 2.6
    s = np.sin
    # every wave runs a whole number of rounds per loop, so the last frame meets the first
    a = x + 9 * s(x / 23 + y / 9 + t + p[0]) + 5 * s(x / 11 - y / 6 - t + p[1])
    b = y + 7 * s(x / 17 - t + p[2]) + 4 * s(x / 8.5 + y / 7 + 2 * t + p[3])
    f = s(a / 19 + b / 8 - t + p[4]) + .7 * s(a / 11 - b / 6 - t + p[5]) + .45 * s(a / 6.1 + b / 4.4 - 2 * t + p[6])
    f = .5 + f / 3.7
    g = s(a / 13 - b / 5.2 - t + p[7]) + .55 * s(a / 7.3 + b / 7 - 2 * t + p[8])
    seam = np.exp(-(g / .13) ** 2)
    slow = .5 + .5 * s(x / 31 + p[9] - t)                 # where the seams shine at all
    return f, seam * slow


def fluid(boss, k) -> np.ndarray:
    c = [rgb(h) for h in BARS[boss]]
    f, seam = field(sum(map(ord, boss)), k)
    v = np.clip(f * 1.02 - .02, 0, .92)
    col = np.stack([np.interp(v, STOPS, [q[i] for q in c[:4]]) for i in range(3)], -1)
    col += (c[3] - col) * (.62 * seam)[..., None]
    h = FILL_H * K
    y = (np.arange(h) + .5) / h
    glass = .30 * np.exp(-((y - .16) / .10) ** 2)         # light on the upper curve of the tube
    dark = 1 - .42 * np.clip((y - .55) / .45, 0, 1) ** 1.4 - .22 * np.clip((.08 - y) / .08, 0, 1)
    col = col * dark[:, None, None]
    col += (255 - col) * glass[:, None, None]
    out = np.zeros((h, W * K, 4), np.uint8)
    out[..., :3] = np.clip(np.round(col), 0, 255)
    out[..., 3] = np.round(255 * pill(W * K, h, 4))
    return out


def trough(w, right=False) -> np.ndarray:
    """The empty part: near black, a breath lighter below."""
    h = FILL_H * K
    y = (np.arange(h) + .5) / h
    out = np.zeros((h, w * K, 4), np.uint8)
    out[..., :3] = (np.array([13, 12, 17]) + np.outer(y ** 2, [17, 16, 22]))[:, None, :].round()
    out[..., 3] = np.round(255 * pill(W * K, h, 4))[:, -w * K:] if right else 255
    return out


def frame(colour) -> np.ndarray:
    """One texel of metal, one texel of shadow outside it."""
    h, w = (FILL_H + 2) * K, (W + 2) * K
    c = rgb(colour)
    line = np.zeros((h, w))
    m1 = pill(w - 2, h - 2, 5)
    m0 = pill(w - 4, h - 4, 4)
    line[1:-1, 1:-1] = m1
    line[2:-2, 2:-2] -= np.minimum(m0, line[2:-2, 2:-2])
    shadow = pill(w, h, 6)
    shadow[1:-1, 1:-1] -= np.minimum(m1, shadow[1:-1, 1:-1])
    x = np.linspace(0, 1, w)
    glint = .78 + .22 * np.sin(math.pi * x) + np.where(np.arange(h)[:, None] < h // 2, .12, -.16)
    out = np.zeros((h, w, 4))
    out[..., :3] = np.clip(c * glint[..., None], 0, 255) * (line > 0)[..., None]
    out[..., 3] = np.where(line > 0, 255 * line, 120 * shadow)
    return out.round().astype(np.uint8)


def flat(w, colour, alpha) -> np.ndarray:
    h = FILL_H * K
    y = (np.arange(h) + .5) / h
    out = np.zeros((h, w * K, 4))
    out[..., :3] = np.clip(rgb(colour) * (1.08 - .3 * y)[:, None, None], 0, 255)
    out[..., 3] = alpha
    return out.round().astype(np.uint8)


# ---- the surface of the fluid: it laps, and swings high after a hit
WAVES, EDGE_L, EDGE_R = 10, 8, 4                    # frames of one swing; px left and right of the level
SWING = (.45, 1.0, 1.7)                             # height of the wave, px: calm, moved, struck
# what a hit took away: it flares, then loses its light until only the trough is left (light > 0, dark < 0)
VEILS = (.62, .46, .31, .16, -.12, -.21, -.3, -.39, -.48, -.57, -.66, -.75, -.84, -.93)
SPRAY, SPRAY_W = 7, 30


def level_line(amp, k) -> np.ndarray:
    """x of the surface for every texel row, texels from the left of the edge picture."""
    y = (np.arange(FILL_H * K) + .5) / (FILL_H * K)
    t = 2 * math.pi * k / WAVES
    v = np.sin(2.6 * y + t) * .75 + np.sin(5.3 * y - t + .9) * .4
    return (EDGE_L + amp * v) * K


def edge(amp, k, trail) -> np.ndarray:
    """The trough up to the curved surface (not over a trail), the bright film on it, the glow behind it."""
    h, w = FILL_H * K, (EDGE_L + EDGE_R) * K
    d = np.arange(w)[None, :] + .5 - level_line(amp, k)[:, None]       # > 0: past the surface
    y = (np.arange(h) + .5) / h
    past = np.clip(d + .5, 0, 1)
    film = np.exp(-(np.clip(-d - .4, 0, None) / 1.1) ** 2) * (d < .5) * (1 - .25 * y[:, None])
    glow = .5 * np.exp(-np.clip(-d, 0, None) / 5.5) * (d < .5)
    light = np.maximum(film, glow)
    out = np.zeros((h, w, 4))
    floor = (np.array([13, 12, 17]) + np.outer(y ** 2, [17, 16, 22]))[:, None, :]
    dark = past * (0 if trail else 1)
    a = np.maximum(light, dark)
    out[..., :3] = np.where((light >= dark)[..., None], np.array([255, 252, 244]), floor)
    out[..., 3] = np.where(a < .1, 0, a * 255)
    return out.round().astype(np.uint8)


def veil(w, v) -> np.ndarray:
    y = (np.arange(FILL_H * K) + .5) / (FILL_H * K)
    out = np.zeros((FILL_H * K, w * K, 4))
    out[..., :3] = (255, 246, 226) if v > 0 else (np.array([13, 12, 17]) + np.outer(y ** 2, [17, 16, 22]))[:, None, :]
    out[..., 3] = abs(v) * 255
    return out.round().astype(np.uint8)


def spray(k) -> np.ndarray:
    """Fine drops thrown ahead of the surface, slowing down and going out."""
    rng = np.random.default_rng(7)
    h, w = FILL_H * K, SPRAY_W * K
    out = np.zeros((h, w, 4), np.uint8)
    t = (k + 1) / SPRAY
    for _ in range(11):
        reach, y0, vy, size, life = rng.uniform(.25, 1), rng.uniform(.15, .85), rng.uniform(-.35, .35), rng.random(), rng.uniform(.6, 1.1)
        x = int((1 - (1 - t) ** 2.2) * reach * (w - 3))
        y = int(np.clip(y0 + vy * t, .08, .9) * h)
        a = np.clip(1.15 - t / life, 0, 1)
        if a < .12:
            continue
        s = 2 if size > .6 and t < .6 else 1
        out[y:y + s, x:x + s] = (255, 248, 230, round(255 * a))
    out[0, w - 1] = 0
    return out


def tick(lit) -> np.ndarray:
    out = np.zeros((FILL_H * K, K, 4), np.uint8)
    out[:, 0] = (255, 250, 236, 235) if lit else (120, 116, 128, 150)
    out[:, 1] = (8, 7, 12, 170)
    return out


# ---- lettering: the smooth serif of the world map, 4 texels per GUI pixel, with a soft ink halo
ROOT = Path(__file__).resolve().parents[3]
LETTERS = ROOT / "resourcepack/fonts/map/hahmlet.ttf"
FINE, PIECE, PAD = 4, 60, 2                       # a name is cut every PIECE px (a glyph holds 64)
LETTER_H, BASE, LETTER_ASCENT = 18, 12, 8         # canvas rows, baseline row; the baseline lands on line top + 11
DIGIT = 6                                         # cell of a digit
NAME_SIZE, NUMBER_SIZE = 11.5, 9.5


def boss_names() -> dict:
    out = {}
    for f in sorted((ROOT / "plugin/src/main/resources/content/mobs").glob("*.yml")):
        for k, v in (yaml.safe_load(f.read_text(encoding="utf-8")) or {}).items():
            if k in BARS:
                out[k] = v["name"]
    return out


def lettering(text, size, top, bottom, cell=None) -> Image.Image:
    f = ImageFont.truetype(str(LETTERS), round(size * FINE))
    f.set_variation_by_axes([600])
    long = f.getlength(text)
    w = (cell or math.ceil(long / FINE)) + 2 * PAD
    h = LETTER_H * FINE
    mask = Image.new("L", (w * FINE, h))
    ImageDraw.Draw(mask).text(((w * FINE - long) / 2, BASE * FINE), text, fill=255, font=f, anchor="ls")
    halo = mask.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(2.2))
    halo = ImageChops.add(halo, ImageChops.offset(halo, 0, 2), 1.6)
    m, s = np.asarray(mask, float) / 255, np.asarray(halo, float) / 255 * .8
    t = np.clip((np.arange(h) / FINE - (BASE - size * .8)) / (size * .85), 0, 1)[:, None, None]
    ink = rgb(top) * (1 - t) + rgb(bottom) * t
    a = m + s * (1 - m)
    out = np.zeros((h, w * FINE, 4))
    out[..., :3] = (ink * m[..., None] + np.array([12, 10, 16]) * (s * (1 - m))[..., None]) / np.maximum(a, 1e-6)[..., None]
    out[..., 3] = np.where(a < .1, 0, a * 255)
    return Image.fromarray(out.round().clip(0, 255).astype(np.uint8), "RGBA")


def name_image(boss, name) -> Image.Image:
    """Ivory running into the metal of the frame."""
    metal = rgb(BARS[boss][4])
    return lettering(name, NAME_SIZE, "fffdf6", "".join(f"{round(v):02x}" for v in metal * .8 + 51 * .9))


def numbers() -> dict:
    g = {str(d): lettering(str(d), NUMBER_SIZE, "fffdf6", "ded6c8", DIGIT) for d in range(10)}
    g["percent"] = lettering("%", NUMBER_SIZE, "fffdf6", "ded6c8")
    g["lv"] = lettering("Lv.", NUMBER_SIZE, "fffdf6", "ded6c8")
    return g


def halves(a):
    m = a.shape[1] // 2
    return a[:, :m], a[:, m:]


def build() -> dict:
    """glyph name -> (image, ascent, height in GUI pixels)."""
    out = {}

    def put(name, a, ascent):
        out["hud.bossbar." + name] = (Image.fromarray(a, "RGBA"), ascent, a.shape[0] // K)

    def pair(name, a, ascent):
        for side, half in zip("lr", halves(a)):
            put(name + side, half, ascent)

    for boss, c in BARS.items():
        for k in range(FRAMES):
            pair(f"{boss}.f{k}", fluid(boss, k), FILL_ASCENT)
        pair(f"{boss}.frame_", frame(c[4]), FRAME_ASCENT)
    pair("rage_", frame("ff4a3c"), FRAME_ASCENT)
    for n in RUNS:
        put(f"empty_{n}", trough(n), FILL_ASCENT)
        for i, v in enumerate(VEILS):
            put(f"veil{i}_{n}", veil(n, v), FILL_ASCENT)
        put(f"shield_{n}", flat(n, "bff2ff", 120), FILL_ASCENT)
    for n in range(1, CAP + 1):
        put(f"end_{n}", trough(n, True), FILL_ASCENT)
    for i, amp in enumerate(SWING):
        for k in range(WAVES):
            put(f"edge{i}_{k}", edge(amp, k, False), FILL_ASCENT)
            put(f"rim{i}_{k}", edge(amp, k, True), FILL_ASCENT)
    for k in range(SPRAY):
        put(f"spray_{k}", spray(k), FILL_ASCENT)
    def letters(name, im):
        out["hud.bossbar." + name] = (im, LETTER_ASCENT, LETTER_H)

    for boss, name in boss_names().items():
        im = name_image(boss, name)
        for i, x in enumerate(range(0, im.width, PIECE * FINE)):
            letters(f"{boss}.name_{i}", im.crop((x, 0, min(im.width, x + PIECE * FINE), im.height)))
    for k, im in numbers().items():
        letters(f"num.{k}", im)
    put("tick", tick(True), FILL_ASCENT)
    put("tick_spent", tick(False), FILL_ASCENT)
    return out


def generate(ctx):
    glyphs = {}
    for name, (img, ascent, height) in build().items():
        ctx.gen_images[name] = img
        glyphs[name] = {"gen": name, "ascent": ascent, "height": height, "preview_group": "hud.bossbar"}
        ctx.palette_exempt.add(f"assets/resona/textures/font/bossbar/{name.replace('.', '/')}.png")      # flowing colour
    ctx.gen_glyphs.append({"font": "bossbar", "glyphs": glyphs})
