#!/usr/bin/env python3
"""HUD composition mock: python3 tools/pack/hud_preview.py [--scale 4]

Builds the pack in memory and composes HUD screenshots on a 427x240 GUI-scale-1 canvas exactly the way
the client lays out text components (this file doubles as the reference for the HUD module):

  * action bar line: text top y = H - 72, component centred: x0 = W/2 - width/2 (integer division)
  * boss-bar title lines: text top y = 3 + 19 * i, centred the same way
  * glyph: drawn at pen x, top = line top + 7 - ascent; advance = glyphs.json width
  * resona:space: U+F000+n advances +n, U+F800+n advances -n

The HUD module builds each line as a zero-width component (it ends with a space that returns the pen to
the start), so pen offsets are relative to the screen centre. See HudLine below.

Scenes use vanilla block/item textures and the vanilla font *for previews only* (never packed).
Outputs resourcepack/build/previews/hud_mock_<scene>.png (+ crops x8) and hud_sheet_*.png.
"""
from __future__ import annotations

import argparse
import io
import json
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import numpy as np  # noqa: E402
from PIL import Image  # noqa: E402

import build  # noqa: E402
from gen import hud as H  # noqa: E402
from rpack.mock import VANILLA, McFont  # noqa: E402

W, HGT = 427, 240
FONT = McFont()
ASSET_STORE = Path("/home/user/mcclient/assets_store")


# --------------------------------------------------------------------------- Hangul (unifont) for previews
class Unifont:
    """Minimal unihex reader for preview text (Hangul). 16 px glyphs drawn at half scale."""

    def __init__(self):
        self.glyphs = {}
        try:
            idx = json.loads(next((ASSET_STORE / "indexes").glob("*.json")).read_text())
            h = idx["objects"]["minecraft/font/unifont.zip"]["hash"]
            with zipfile.ZipFile(ASSET_STORE / "objects" / h[:2] / h) as zf:
                name = next(n for n in zf.namelist() if n.endswith(".hex"))
                for line in io.TextIOWrapper(zf.open(name), encoding="ascii"):
                    cp, _, data = line.strip().partition(":")
                    c = int(cp, 16)
                    if 0xAC00 <= c <= 0xD7A3 or 0x3130 <= c <= 0x318F or c in (0x00B7, 0x2013, 0x2014):
                        self.glyphs[c] = data
        except (OSError, StopIteration, KeyError):
            pass

    def bitmap(self, c):
        data = self.glyphs.get(c)
        if not data:
            return None
        w = len(data) * 4 // 16
        rows = [int(data[i:i + w // 4], 16) for i in range(0, len(data), w // 4)]
        bm = np.array([[(r >> (w - 1 - x)) & 1 for x in range(w)] for r in rows], bool)
        cols = np.where(bm.any(axis=0))[0]
        return bm[:, cols[0]:cols[-1] + 1] if len(cols) else bm[:, :0]


UNI = Unifont()


def text_width(s: str) -> int:
    w = 0
    for ch in s:
        if ord(ch) < 256:
            w += FONT.width(ch)
        else:
            bm = UNI.bitmap(ord(ch))
            w += ((bm.shape[1] + 1) // 2 + 1) if bm is not None else 6
    return w


# --------------------------------------------------------------------------- layout model
class Glyphs:
    def __init__(self, ctx):
        self.rec = ctx.glyphs
        self.ctx = ctx
        self.cache = {}

    def image(self, name):
        base = name.split("@")[0]
        font = self.rec[name]["font"].split(":")[1].split("_")[0]
        if base.startswith("icon."):
            font = "icons"
        path = f"assets/resona/textures/font/{font}/{base.replace('.', '/')}.png"
        return self.ctx.images[path]

    def width(self, name):
        return self.rec[name]["width"]

    def ascent(self, name):
        return self.rec[name]["ascent"]


class HudLine:
    """A zero-width text component: place(x, glyph) puts a glyph's left edge at x (relative to the
    centre). Items are drawn in order (later on top), exactly like one action-bar / title string."""

    def __init__(self, g: Glyphs):
        self.g = g
        self.pen = 0
        self.items = []    # (kind, payload, x)

    def place(self, x, name):
        self.items.append(("glyph", name, x))
        self.pen = x + self.g.width(name)
        return self.pen

    def run_fill(self, x, width, prefix, runs, edge=None, edge_at_left=False):
        """Fill `width` px starting at x with power-of-two run glyphs `<prefix><n>` (+ optional edge column)."""
        if width <= 0:
            return
        cx = x
        rem = width
        for n in sorted(runs, reverse=True):
            while rem >= n:
                self.place(cx, f"{prefix}{n}")
                cx += n
                rem -= n
        if edge and width >= 2:
            self.place(x if edge_at_left else x + width - 1, edge)

    def number(self, x_center, s, variant, kern=-2, family="font"):
        names = [HUD_CHARS[c].replace("hud.font.", f"hud.{family}.") + ("@" + variant if variant else "")
                 for c in s]
        widths = [self.g.width(n) for n in names]
        total = sum(widths) + kern * (len(names) - 1) - 1
        x = x_center - total // 2
        for n, w in zip(names, widths):
            self.place(x, n)
            x += w + kern
        return total

    def text(self, x, s, color):
        self.items.append(("text", (s, color), x))
        self.pen = x + text_width(s)

    def render(self, dst: Image.Image, cx: int, line_top: int, k: int):
        for kind, payload, x in self.items:
            if kind == "glyph":
                img = self.g.image(payload)
                top = line_top + 7 - self.g.ascent(payload)
                big = img.resize((img.width * k, img.height * k), Image.NEAREST)
                dst.alpha_composite(big, ((cx + x) * k, top * k))
            elif kind == "icon":      # preview stand-in for a 16x16 skill icon glyph (ascent = skill - 2)
                ic = tex(payload)
                top = line_top + 7 - (H.GROUPS["skill"]["ascent"] - 2)
                dst.alpha_composite(ic.resize((16 * k, 16 * k), Image.NEAREST), ((cx + x) * k, top * k))
            else:
                s, color = payload
                draw_text(dst, (cx + x), line_top, s, color, k)


HUD_CHARS = {str(d): f"hud.font.{d}" for d in range(10)}
HUD_CHARS.update({",": "hud.font.comma", "/": "hud.font.slash", "K": "hud.font.k", "M": "hud.font.m",
                  "B": "hud.font.b", ".": "hud.font.dot", "%": "hud.font.percent", "+": "hud.font.plus",
                  "-": "hud.font.minus", ":": "hud.font.colon", "x": "hud.font.x", "s": "hud.font.s"})


def draw_text(dst, x, y, s, color, k, shadow=True):
    """Vanilla-like text at GUI (x, y) on a k-scaled canvas: ascii bitmap + unifont for Hangul."""
    for pass_, (off, col) in enumerate(((1, tuple(int(c * 0.25) for c in color)), (0, color))):
        if pass_ == 0 and not shadow:
            continue
        cx = x
        for ch in s:
            if ord(ch) < 256:
                tmp = Image.new("RGBA", (FONT.width(ch) + 2, 10))
                FONT.draw(tmp, 0, 0, ch, col, shadow=False)
                dst.alpha_composite(tmp.resize((tmp.width * k, tmp.height * k), Image.NEAREST),
                                   ((cx + off) * k, (y + off) * k))
                cx += FONT.width(ch)
            else:
                bm = UNI.bitmap(ord(ch))
                if bm is None:
                    cx += 6
                    continue
                arr = np.zeros((16, bm.shape[1], 4), np.uint8)
                arr[bm] = (*col, 255)
                g = Image.fromarray(arr, "RGBA")
                g = g.resize((g.width * k // 2, g.height * k // 2), Image.NEAREST)
                dst.alpha_composite(g, ((cx + off) * k, (y + off) * k))
                cx += (bm.shape[1] + 1) // 2 + 1


# --------------------------------------------------------------------------- scenes (preview only)
def tex(rel):
    p = VANILLA / "textures" / (rel + ".png")
    return Image.open(p).convert("RGBA") if p.exists() else Image.new("RGBA", (16, 16), (128, 128, 128, 255))


def scene(kind: str, k: int) -> Image.Image:
    w, h = W * k, HGT * k
    img = Image.new("RGBA", (w, h))
    a = np.zeros((h, w, 4), np.uint8)
    a[..., 3] = 255
    horizon = int(h * 0.52)
    if kind == "fields":
        top, bot = np.array([96, 140, 236]), np.array([178, 206, 252])
        ground = ["block/grass_block_top", "block/short_grass"]
        tint = np.array([124, 189, 107]) / 255.0
    elif kind == "snow":
        top, bot = np.array([196, 214, 236]), np.array([236, 242, 250])
        ground = ["block/snow", "block/snow"]
        tint = None
    else:
        top, bot = np.array([10, 9, 14]), np.array([28, 24, 30])
        ground = ["block/deepslate", "block/deepslate"]
        tint = None
    t = np.linspace(0, 1, horizon)[:, None]
    a[:horizon, :, :3] = (top * (1 - t) + bot * t)[:, None, :].astype(np.uint8)
    base = tex(ground[0])
    arr = np.asarray(base).astype(float)
    if tint is not None:
        arr[..., :3] *= tint
    # perspective-ish ground: rows of tiles that grow towards the bottom
    y = horizon
    size = 6
    row = 0
    while y < h:
        th = max(2, int(size))
        tile = Image.fromarray(arr.astype(np.uint8), "RGBA").resize((th * 2, th), Image.NEAREST)
        shade = 0.62 + 0.38 * min(1.0, (y - horizon) / (h - horizon) * 1.4)
        if kind == "cave":
            shade *= 0.55
        tl = np.asarray(tile).astype(float)
        tl[..., :3] *= shade
        tl = tl.astype(np.uint8)
        offs = (row * 7 * k) % (th * 2)
        for x in range(-offs, w, th * 2):
            x0, x1 = max(0, x), min(w, x + th * 2)
            y1 = min(h, y + th)
            a[y:y1, x0:x1, :3] = tl[: y1 - y, x0 - x: x1 - x, :3]
        y += th
        size *= 1.18
        row += 1
    if kind == "snow":   # bright sunlit snow + white sky near the top HUD: worst case for light glyphs
        a[: int(h * 0.18), :, :3] = np.clip(a[: int(h * 0.18), :, :3].astype(int) + 14, 0, 255)
    return Image.fromarray(a, "RGBA")


def vanilla_bottom(dst, ctx, k):
    """Hotbar, selection, items, XP bar (pack sprites) and level number, as vanilla places them."""
    x0 = W // 2 - 91
    def spr(rel, from_pack=True):
        p = f"assets/minecraft/textures/gui/sprites/{rel}.png"
        if from_pack and p in ctx.images:
            return ctx.images[p]
        return tex(f"gui/sprites/{rel}")
    def put(img, x, y):
        dst.alpha_composite(img.resize((img.width * k, img.height * k), Image.NEAREST), (x * k, y * k))
    put(spr("hud/hotbar", False), x0, HGT - 22)
    items = ["item/iron_sword", "item/bow", "item/golden_apple", "item/bread", "item/cooked_beef", None, "item/compass_00",
             None, "item/map"]
    for i, it in enumerate(items):
        if it:
            put(tex(it), x0 + 3 + i * 20, HGT - 19)
    put(spr("hud/hotbar_selection", False), x0 - 1, HGT - 23)
    bg = spr("hud/experience_bar_background")
    fg = spr("hud/experience_bar_progress")
    put(bg, x0, HGT - 29)
    put(fg.crop((0, 0, int(182 * 0.62), 5)), x0, HGT - 29)
    lvl = "42"
    lx = (W - FONT.width(lvl)) // 2
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        draw_text(dst, lx + dx, HGT - 31 - 4 + dy, lvl, (0, 0, 0), k, shadow=False)
    draw_text(dst, lx, HGT - 35, lvl, (128, 255, 32), k, shadow=False)
    # crosshair
    ch = tex("gui/sprites/hud/crosshair")
    put(ch, W // 2 - 7, HGT // 2 - 7)


# --------------------------------------------------------------------------- the HUD (reference layout)
NUM_FAMILY = "small"
SKILL_ICONS = ["item/blaze_powder", "item/ender_pearl", "item/fire_charge", "item/amethyst_shard", "item/feather"]


def hud_number(v: int) -> str:
    return f"{v:,}"


def compose(ctx, kind: str, k: int, state: dict) -> Image.Image:
    g = Glyphs(ctx)
    dst = scene(kind, k)
    vanilla_bottom(dst, ctx, k)
    cx = W // 2

    # ---------------- action bar line (bottom HUD)
    ab = HudLine(g)
    line_top = HGT - 72
    # status row: buffs then debuffs, 11 px pitch, left edge aligned with the skill bar
    sx = -54
    for sid, harmful, stacks, flash in state["status"]:
        frame = "hud.status.frame_" + ("debuff" if harmful else "buff") + ("_flash" if flash else "")
        ab.place(sx, frame)
        ab.place(sx + 1, f"icon.status.{sid}@hud")
        if stacks > 1:
            ab.place(sx + 6, f"hud.small.{stacks}@stack")
        sx += 11 + (3 if sid == state["status_split"] else 0)
    # skill bar: 5 slots, 22 px pitch, centred
    for i in range(5):
        x = -54 + i * 22
        st = state["skills"][i]
        ab.place(x, "hud.skill.slot_active" if st == "active" else "hud.skill.slot_ready" if st == "ready"
                 else "hud.skill.slot")
        ab.items.append(("icon", SKILL_ICONS[i], x + 2))
        if st == "cooldown":
            ab.place(x, "hud.skill.cooldown_5")
            ab.number(x + 10, "4", "skill")
        elif st == "nomana":
            ab.place(x, "hud.skill.no_mana")
        elif st == "ready":
            ab.place(x, "hud.skill.glow_ready")
        ab.place(x, f"hud.skill.key_{i + 1}")
    # HP bar (left), MP bar (right)
    hp, hp_max, trail, shield = state["hp"]
    ab.place(-91, "hud.hp.frame_low" if state.get("low") else "hud.hp.frame")
    span = H.BAR_X1 - H.BAR_X0 + 1
    hx = -91 + H.BAR_X0
    w_hp = round(span * hp / hp_max)
    w_tr = min(span, round(span * (hp + trail) / hp_max))
    ab.run_fill(hx, w_tr, "hud.bar.trail_", H.RUNS)
    ab.run_fill(hx, w_hp, "hud.hp.low_" if state.get("low") else "hud.hp.fill_", H.RUNS, edge="hud.hp.edge")
    if shield:
        w_sh = min(span - w_hp, round(span * shield / hp_max))
        ab.run_fill(hx + w_hp, w_sh, "hud.hp.shield_", H.RUNS, edge="hud.hp.shield_edge")
    ab.number(hx + span // 2, f"{hud_number(hp)}/{hud_number(hp_max)}", "bar", family=NUM_FAMILY)
    mp, mp_max = state["mp"]
    ab.place(91 - H.BAR_W, "hud.mp.frame")
    mx1 = 91 - H.BAR_W + (H.BAR_W - 1 - H.BAR_X0)
    w_mp = round(span * mp / mp_max)
    ab.run_fill(mx1 - w_mp + 1, w_mp, "hud.mp.fill_", H.RUNS, edge="hud.mp.edge", edge_at_left=True)
    ab.number(mx1 - span // 2 + 1, f"{hud_number(mp)}/{hud_number(mp_max)}", "bar", family=NUM_FAMILY)
    ab.render(dst, cx, line_top, k)
    # ---------------- top line 1: compass
    c1 = HudLine(g)
    c1.place(-(H.CMP_W // 2), "hud.compass.frame")
    yaw = state["yaw"]
    ppd = 0.75                       # px per degree -> +-92 deg visible in the 138 px readable span
    lo, hi = -(H.CMP_W // 2) + H.CMP_X0, -(H.CMP_W // 2) + H.CMP_X1
    marks = []
    for deg in range(0, 360, 15):
        rel = ((deg - yaw + 540) % 360) - 180
        x = round(rel * ppd)
        if deg % 90 == 0:
            name = "hud.compass." + {0: "s", 90: "w", 180: "n", 270: "e"}[deg]
        elif deg % 45 == 0:
            name = "hud.compass.tick_major"
        else:
            name = "hud.compass.tick"
        w = g.width(name) - 1
        if lo <= x - w // 2 and x - w // 2 + w - 1 <= hi:
            marks.append((x - w // 2, name))
    for x, name in marks:
        c1.place(x, name)
    for deg, name in state["markers"]:
        rel = ((deg - yaw + 540) % 360) - 180
        x = round(rel * ppd)
        w = g.width(name) - 1
        if lo <= x - w // 2 and x + w // 2 <= hi:
            c1.place(x - w // 2, name)
            if name == "hud.compass.quest":
                c1.place(x - 2, "hud.compass.above")
        else:
            c1.place(lo if rel < 0 else hi - 4, "hud.compass.edge_left" if rel < 0 else "hud.compass.edge_right")
    c1.place(-2, "hud.compass.needle")
    c1.render(dst, cx, 3, k)
    # ---------------- top line 2: zone plate or boss name plate + boss bar
    c2 = HudLine(g)
    if state.get("boss"):
        name, frac, phase_pips, enraged = state["boss"]
        style = "plate_hostile"
    else:
        name, style = state["zone"], "plate"
    tw = text_width(name)
    inner = tw + 8
    left = -(inner + 2 * H.PL_CAP) // 2
    c2.place(left, f"hud.{style}.left")
    c2.run_fill(left + H.PL_CAP, inner, f"hud.{style}.mid_", H.PL_RUNS)
    c2.place(left + H.PL_CAP + inner, f"hud.{style}.right")
    c2.text(left + H.PL_CAP + 4, name, (237, 230, 214) if style == "plate" else (234, 218, 255))
    if state.get("boss"):
        bx = -H.BOSS_W // 2
        c2.place(bx, "hud.boss.frame_enrage" if enraged else "hud.boss.frame")
        w = round(H.BOSS_IN * frac)
        c2.run_fill(bx + H.BOSS_X0, min(H.BOSS_IN, w + 9), "hud.boss.trail_", H.RUNS + [128])
        c2.run_fill(bx + H.BOSS_X0, w, "hud.boss.enrage_" if enraged else "hud.boss.fill_", H.RUNS + [128],
                    edge="hud.boss.enrage_edge" if enraged else "hud.boss.edge")
        for t, lit in phase_pips:
            c2.place(bx + H.BOSS_X0 + round(H.BOSS_IN * t) - 3, "hud.boss.pip" if lit else "hud.boss.pip_spent")
        c2.number(bx + H.BOSS_X0 + H.BOSS_IN // 2, f"{round(frac * 100)}%", "boss")
    c2.render(dst, cx, 22, k)
    # ---------------- toast on line 4 (example)
    if state.get("toast"):
        c4 = HudLine(g)
        kind_t, msg = state["toast"]
        tw = text_width(msg)
        left = -(14 + tw + 6 + 6) // 2
        c4.place(left, f"hud.toast.left_{kind_t}")
        c4.run_fill(left + 14, tw + 6, "hud.toast.mid_", H.PL_RUNS)
        c4.place(left + 14 + tw + 6, "hud.toast.right")
        c4.text(left + 14 + 3, msg, (237, 230, 214))
        c4.render(dst, cx, 3 + 19 * 3, k)
    # ---------------- a mob nameplate (TextDisplay-like, world space) near the crosshair
    if state.get("mob"):
        mname, frac, style = state["mob"]
        mx, my = W // 2 + 60, HGT // 2 - 30
        tw = text_width(mname)
        draw_text(dst, mx - tw // 2, my, mname, (255, 220, 143) if style == "elite" else (237, 230, 214), k)
        ml = HudLine(g)
        ml.place(-H.MOB_W // 2, "hud.mob.frame" + ("" if style == "normal" else "_" + style))
        ml.run_fill(-H.MOB_W // 2 + H.MOB_X0, round(40 * frac), "hud.mob.hostile_", [1, 2, 4, 8, 16, 32])
        ml.render(dst, mx, my + 10, k)
    return dst


STATES = {
    "fields": dict(
        hp=(1840, 2400, 220, 300), mp=(612, 900), yaw=200, low=False,
        skills=["ready", "active", "cooldown", "idle", "nomana"],
        status=[("haste", False, 1, False), ("regen", False, 1, False), ("shield", False, 1, False),
                ("empower", False, 2, True), ("burn", True, 3, False), ("bleed", True, 1, False),
                ("disrupted_echo", True, 1, False)],
        status_split="empower",
        markers=[(225, "hud.compass.quest"), (140, "hud.compass.waypoint"), (300, "hud.compass.danger")],
        zone="속삭이는 들판  Lv 1-12", toast=("quest", "퀘스트 갱신: 메아리 들쥐 처치 5/8"),
        mob=("Lv 9  메아리 들쥐", 0.62, "elite"),
    ),
    "snow": dict(
        hp=(420, 2400, 160, 0), mp=(88, 900), yaw=95, low=True,
        skills=["idle", "cooldown", "nomana", "nomana", "idle"],
        status=[("fortify", False, 1, False), ("chill", True, 4, False), ("freeze", True, 1, True),
                ("weaken", True, 1, False)],
        status_split="fortify",
        markers=[(30, "hud.compass.quest"), (95, "hud.compass.party")],
        boss=("무음 기사 하르겐", 0.58, [(0.75, False), (0.5, True), (0.25, True)], False),
        mob=("Lv 47  서리 늑대", 0.3, "normal"),
    ),
    "cave": dict(
        hp=(2400, 2400, 0, 0), mp=(900, 900), yaw=0, low=False,
        skills=["idle", "idle", "ready", "idle", "cooldown"],
        status=[("silence", True, 1, False), ("stun", True, 1, False), ("shock", True, 2, False)],
        status_split="none",
        markers=[(350, "hud.compass.quest")],
        boss=("적막왕 벨카르", 0.21, [(0.75, False), (0.5, False), (0.25, False)], True),
        toast=("loot", "전설 획득: 첫 새벽의 울림"),
        mob=("Lv 88  심연 사제", 0.85, "rare"),
    ),
}


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--scale", type=int, default=3)
    args = ap.parse_args(argv)
    ctx = build.run(check=True)
    errs = [i for i in ctx.issues if i.level == "error"]
    for i in ctx.issues:
        print(f"{i.level}: {i.msg}")
    if errs:
        return 1
    out = ctx.rp / "build" / "previews"
    out.mkdir(parents=True, exist_ok=True)
    k = args.scale
    for kind, st in STATES.items():
        img = compose(ctx, kind, k, st)
        p = out / f"hud_mock_{kind}.png"
        img.save(p)
        one = compose(ctx, kind, 1, st)
        # 1:1 GUI pixels upscaled x8 crops of the bottom centre and top centre for pixel review
        one.crop((W // 2 - 100, HGT - 82, W // 2 + 100, HGT)).resize((1600, 656), Image.NEAREST).save(
            out / f"hud_mock_{kind}_bottom_x8.png")
        one.crop((W // 2 - 110, 0, W // 2 + 110, 64)).resize((1760, 512), Image.NEAREST).save(
            out / f"hud_mock_{kind}_top_x8.png")
        print(p.relative_to(ctx.root))
    return 0


if __name__ == "__main__":
    sys.exit(main())
