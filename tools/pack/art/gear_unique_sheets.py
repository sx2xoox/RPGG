"""Contact sheets for gear_unique.py: every weapon / relic side by side (in-hand side, 3/4, other side + icon at
x1/x2/x3 in an inventory slot), the flat accessory icons, and an offline in-hand view (third person, the display
transform of the item applied to the model next to a stand-in arm, seen from the front and the side)."""
from __future__ import annotations

import math

from PIL import Image, ImageDraw

import band_weapons as BW
from wb_common import to_image
from wb_model import render

BG = (20, 18, 22, 255)
SLOT = (110, 106, 100, 255)


def _icon_strip(rows, keys, pal):
    ic = to_image(rows, keys, pal)
    out = Image.new("RGBA", (18 + 36 + 54 + 16, 54), (0, 0, 0, 0))
    x = 0
    for s in (1, 2, 3):
        tile = Image.new("RGBA", (18 * s, 18 * s), (36, 29, 25, 255))
        tile.alpha_composite(ic.resize((16 * s, 16 * s), Image.NEAREST), (s, s))
        out.alpha_composite(tile, (x, 54 - 18 * s))
        x += 18 * s + 8
    return out


def model_sheet(items, pal, path, title, scale=4):
    """items: [(ident, model, icon_rows, icon_keys)]."""
    tiles = []
    for ident, m, rows, keys in items:
        views = [render(m, pal, view=v, scale=scale) for v in ((0, 90, 0), (25, 55, 0), (0, -90, 0))]
        tiles.append((ident, views, _icon_strip(rows, keys, pal)))
    cols = 4
    cw = max(sum(v.width for v in vs) + 24 for _, vs, _ in tiles)
    ch = max(max(v.height for v in vs) for _, vs, _ in tiles) + 90
    rows_n = math.ceil(len(tiles) / cols)
    out = Image.new("RGBA", (cols * cw + 10, rows_n * ch + 30), BG)
    d = ImageDraw.Draw(out)
    d.text((10, 8), title, fill=(230, 220, 200, 255))
    for n, (ident, vs, strip) in enumerate(tiles):
        x0, y0 = 10 + (n % cols) * cw, 28 + (n // cols) * ch
        d.text((x0, y0), ident, fill=(220, 200, 160, 255))
        x = x0
        hmax = max(v.height for v in vs)
        for v in vs:
            out.alpha_composite(v, (x, y0 + 14 + hmax - v.height))
            x += v.width + 8
        out.alpha_composite(strip, (x0, y0 + 20 + hmax))
    out.save(path)


def icon_sheet(icons, pal, path, title):
    """icons: [(id, rows, keys)] - x6 on dark / mid plus slot x1/x2/x3."""
    k = 6
    cw = 16 * k * 2 + 40
    cols = 4
    rows_n = math.ceil(len(icons) / cols)
    ch = 16 * k + 90
    out = Image.new("RGBA", (cols * cw + 10, rows_n * ch + 30), BG)
    d = ImageDraw.Draw(out)
    d.text((10, 8), title, fill=(230, 220, 200, 255))
    for n, (iid, rows, keys) in enumerate(icons):
        x0, y0 = 10 + (n % cols) * cw, 28 + (n // cols) * ch
        d.text((x0, y0), iid, fill=(220, 200, 160, 255))
        ic = to_image(rows, keys, pal).resize((16 * k, 16 * k), Image.NEAREST)
        for j, bg in enumerate(((32, 30, 34, 255), SLOT)):
            t = Image.new("RGBA", (16 * k + 8, 16 * k + 8), bg)
            t.alpha_composite(ic, (4, 4))
            out.alpha_composite(t, (x0 + j * (16 * k + 12), y0 + 14))
        out.alpha_composite(_icon_strip(rows, keys, pal), (x0, y0 + 16 * k + 28))
    out.save(path)


# ---------------------------------------------------------------------------- offline in-hand view
def _mat(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz))
    X = [[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]
    Y = [[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]
    Z = [[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]]

    def mul(p, q):
        return [[sum(p[i][k] * q[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mul(mul(X, Y), Z)


def _ap(M, v):
    return [sum(M[i][j] * v[j] for j in range(3)) for i in range(3)]


def in_hand(m, pal, side=False, scale=9, skip_shield=False):
    """Third-person right hand, standing pose, arm hanging: the vanilla chain (ItemInHandLayer) as hero_display
    documents it - item display (translate, rotate, scale about the block centre) into item space, item space
    -> arm (+X out, +Y forward, +Z up the arm; origin at the arm's bottom front edge), the arm pitched ~18 deg
    forward. Draws the arm (4x12x4 px) and the model's boxes as filled quads (painter's order), front or side."""
    disp = m.display.get("thirdperson_righthand")
    if not disp:
        return Image.new("RGBA", (10, 10))
    R = _mat(*disp["rotation"])
    t = disp["translation"]
    s = disp["scale"][0]
    arm_pitch = math.radians(18)

    def to_world(p):
        # display transform -> third-person item space (hero_display): +x outward, +y forward, +z up the arm (px),
        # arm box x -2..2, y -4..0, z 0..12; then the arm pitched forward, hanging from the shoulder
        q = [(p[i] - 8.0) * s for i in range(3)]
        q = _ap(R, q)
        ax, ay, az = (q[i] + t[i] for i in range(3))
        fwd = ay * math.cos(arm_pitch) - az * math.sin(arm_pitch)
        up = ay * math.sin(arm_pitch) + az * math.cos(arm_pitch)
        return (ax, up, fwd)
    W, H = 44 * scale, 52 * scale
    img = Image.new("RGBA", (W, H), (40, 44, 52, 255))
    d = ImageDraw.Draw(img)
    cx, cy = W // 2, int(H * 0.42)

    def proj(p):
        x, up, fwd = p
        hx = fwd if side else -x
        return (cx + hx * scale, cy - up * scale), (x if side else fwd)
    quads = []
    # arm: 4 px wide, 12 long, from the fist (z 0) up to the shoulder (z 12), centred at x -2 .. 2, y -2..2 (forward)
    corners = [(-2, -4, 0), (2, -4, 0), (2, 0, 0), (-2, 0, 0), (-2, -4, 12), (2, -4, 12), (2, 0, 12), (-2, 0, 12)]

    def arm_world(c):
        ax, ay, az = c
        fwd = ay * math.cos(arm_pitch) - az * math.sin(arm_pitch)
        up = ay * math.sin(arm_pitch) + az * math.cos(arm_pitch)
        return (ax, up, fwd)
    aw = [arm_world(c) for c in corners]
    for f in ((0, 1, 2, 3), (4, 5, 6, 7), (0, 1, 5, 4), (2, 3, 7, 6), (1, 2, 6, 5), (0, 3, 7, 4)):
        pts = [proj(aw[i]) for i in f]
        quads.append((sum(p[1] for p in pts) / 4, [p[0] for p in pts], (196, 148, 112, 255)))
    lo_r = {"east": 0.92, "west": 0.92, "north": 0.75, "south": 0.75, "up": 1.0, "down": 0.55}
    for bi, b in enumerate(m.boxes):
        if skip_shield and (b.frm[0] >= 9.0 or "strap" in b.name or "buckle" in b.name):
            continue                     # sword and shield: the hand draws <id>_blade, the shield is off-hand
        fx, fy, fz = b.frm
        tx, ty, tz = b.to
        cs = [(fx, fy, fz), (tx, fy, fz), (tx, ty, fz), (fx, ty, fz), (fx, fy, tz), (tx, fy, tz), (tx, ty, tz), (fx, ty, tz)]
        if b.rot:
            ax_, ang, o = b.rot
            rr = {"x": (ang, 0, 0), "y": (0, ang, 0), "z": (0, 0, ang)}[ax_]
            M = _mat(*rr)
            cs = [tuple(v + o[i] for i, v in enumerate(_ap(M, [c[k] - o[k] for k in range(3)]))) for c in cs]
        ws = [to_world(c) for c in cs]
        faces = {"north": (0, 1, 2, 3), "south": (4, 5, 6, 7), "down": (0, 1, 5, 4), "up": (3, 2, 6, 7),
                 "east": (1, 2, 6, 5), "west": (0, 3, 7, 4)}
        for dname, f in faces.items():
            uv = m.uv.get((bi, dname))
            if not uv:
                continue
            u0, v0, u1, v1 = (int(round(v * m.size / 16)) for v in uv)
            crop = m.image.crop((min(u0, u1), min(v0, v1), max(u0, u1) or 1, max(v0, v1) or 1)).convert("RGBA")
            px = [p for p in crop.getdata() if p[3]]
            if not px:
                continue
            col = tuple(int(sum(p[i] for p in px) / len(px) * lo_r[dname]) for i in range(3)) + (255,)
            pts = [proj(ws[i]) for i in f]
            quads.append((sum(p[1] for p in pts) / 4, [p[0] for p in pts], col))
    quads.sort(key=lambda q: q[0])
    for _, pts, col in quads:
        d.polygon(pts, fill=col)
    # body and head outline for scale (the arm hangs beside the body at x -4..-12 px)
    # body (x -10..-2 beside the arm, shoulder at the arm top) and head outline for scale; ground 24 px below the hip
    sh = arm_world((0, -2, 12))[1]
    if not side:
        d.rectangle((cx - 10 * scale, cy - sh * scale, cx - 2 * scale, cy - (sh - 12) * scale), outline=(120, 120, 130, 255))
        d.rectangle((cx - 10 * scale, cy - (sh + 8) * scale, cx - 2 * scale, cy - sh * scale), outline=(120, 120, 130, 255))
    gy = cy - (sh - 24) * scale
    d.line((0, gy, W, gy), fill=(80, 90, 70, 255))
    return img


def hand_sheet(items, pal, path, title):
    tiles = []
    for ident, m in items:
        sk = BW.R.DESIGNS.get(ident, {}).get("family") == "sword_shield"
        a, b = in_hand(m, pal, False, skip_shield=sk), in_hand(m, pal, True, skip_shield=sk)
        tiles.append((ident, a, b))
    cols = 4
    cw = max(a.width + b.width for _, a, b in tiles) + 20
    ch = max(a.height for _, a, _ in tiles) + 24
    rows_n = math.ceil(len(tiles) / cols)
    out = Image.new("RGBA", (cols * cw + 10, rows_n * ch + 30), BG)
    d = ImageDraw.Draw(out)
    d.text((10, 8), title, fill=(230, 220, 200, 255))
    for n, (ident, a, b) in enumerate(tiles):
        x0, y0 = 10 + (n % cols) * cw, 28 + (n // cols) * ch
        d.text((x0, y0), ident + "  (front | side, right hand 3rd person)", fill=(220, 200, 160, 255))
        out.alpha_composite(a, (x0, y0 + 14))
        out.alpha_composite(b, (x0 + a.width + 4, y0 + 14))
    out.save(path)


def contact_sheets(pal, weapons, relics, icons, preview):
    if weapons:
        model_sheet([(i, m, *BW.icon_of(i)[:2]) for i, m in weapons], pal, preview / "_weapons.png",
                    "Endgame unique weapons: in-hand side | 3/4 | far side, icon x1 x2 x3")
        hand_sheet(weapons, pal, preview / "_weapons_in_hand.png", "Weapons in hand (offline, display transform applied)")
    if relics:
        model_sheet([(i, m, r, k) for i, m, r, k in relics], pal, preview / "_mythic_relics.png",
                    "Deep mythic relics (3D): in-hand side | 3/4 | far side, icon x1 x2 x3", scale=7)
        hand_sheet([(i, m) for i, m, _, _ in relics], pal, preview / "_mythic_relics_in_hand.png",
                   "Mythic relics in hand (offline)")
    if icons:
        icon_sheet(icons, pal, preview / "_accessories.png", "Seasonal legendary accessories, deep miner set, loose ring")
