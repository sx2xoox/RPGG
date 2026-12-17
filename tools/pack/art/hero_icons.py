"""16x16 inventory icons of the hero weapons (hand-placed pixels, auto ink.1 outline - wb_common.outline).

Each icon is drawn from the same parts as its 3D model (same silhouette, same materials, same ornament
placement) at the inventory angle: weapon diagonal from the lower left (grip) to the upper right.
Keys are palette refs; '.' empty, '*' force outline, '_' keep empty.
"""
from __future__ import annotations

from wb_common import outline, check, write_sprite, to_image

ICONS: dict = {}


def icon(ident, keys, rows, noline=""):
    px = outline(rows, noline)
    check(ident, px)
    ICONS[ident] = (px, keys)
    return px


def icon_image(px, keys, pal):
    return to_image(px, keys, pal)


def write_icon(ident, px, keys, comment):
    return write_sprite(f"item/hero/icon/{ident}", comment + " - 16x16 inventory icon (tools/pack/art/hero_icons.py)", keys, px)


# ---------------------------------------------------------------------------- drawings
# Icons are finished, outlined 16x16 drawings ('o' = ink.1). Where the band sprite of the family already
# shows the hero's silhouette and materials, the hero icon starts from it (load_band) and adds the hero's
# own marks; where the 3D design departs from it (bell axis, fan construction), the icon is redrawn.
import math  # noqa: E402
import yaml  # noqa: E402

from wb_common import SPRITES  # noqa: E402


def raw(ident, keys, rows):
    check(ident, rows)
    used = set("".join(rows)) - {".", "o"}
    missing = used - set(keys)
    assert not missing, f"{ident}: undefined keys {missing}"
    ICONS[ident] = (rows, keys)
    return rows


def load_band(sid):
    d = yaml.safe_load((SPRITES / f"item/{sid}.yml").read_text(encoding="utf-8"))
    keys = {str(k): v for k, v in d["keys"].items() if str(k) != "o"}
    return [r for r in d["pixels"].splitlines()], keys


def edit(rows, changes):
    g = [list(r) for r in rows]
    for (x, y), ch in changes.items():
        g[y][x] = ch
    return ["".join(r) for r in g]


def _greatsword():
    rows, keys = load_band("weapon/greatsword_belfry")
    # small gold bell hanging from the upper-left quillon tip (the 3D model's asymmetry)
    rows = edit(rows, {(2, 6): "j", (1, 7): "o", (2, 7): "h", (0, 8): "o", (1, 8): "h", (2, 8): "g", (3, 8): "j",
                       (1, 9): "o", (2, 9): "o", (3, 9): "o"})
    return raw("greatsword_belfry", keys, rows)


def _staff():
    keys = {"C": "cyan.4", "G": "gold.4", "W": "cyan.5", "b": "gold.3", "c": "gold.1", "g": "gold.3", "h": "gold.2",
            "k": "cyan.3", "K": "ink.5", "j": "ink.4"}
    rows = [
        "........oooo....",
        "......oogWWgoo..",
        ".....og.oWCo.go.",
        ".....oGoWWCkoGo.",
        "....oGooWCCkooho",
        "....oGoGoCkoGoho",
        ".....oGoGokGoho.",
        ".....oogGoGbgoo.",
        "......oobGbhoo..",
        ".......oKbcooo..",
        "......ojKco.....",
        ".....obgco......",
        "....ojKo........",
        "...ojKo.........",
        "..ohco..........",
        "...oo...........",
    ]
    return raw("staff_resonant", keys, rows)


def _tome():
    rows, keys = load_band("weapon_b/tome_deep")
    keys = dict(keys, s="steel.2", S="steel.1", y="vio.4")
    # chain belt across the lower cover (links alternate lit / shaded) and the loose end with a hook
    rows = edit(rows, {(2, 10): "s", (3, 10): "S", (4, 10): "s", (5, 10): "S", (6, 10): "s", (7, 10): "S",
                       (8, 10): "s", (9, 10): "S", (10, 10): "s", (11, 10): "S"})
    rows = [r if i < 13 else r for i, r in enumerate(rows)]
    rows = edit(rows, {(11, 13): "s", (11, 14): "S", (11, 15): "y", (10, 15): "o", (12, 15): "o", (10, 14): "o", (12, 14): "o"})
    return raw("tome_deep", keys, rows)


def _bellhammer_icon():
    rows, keys = load_band("weapon_b/bellhammer_rustwood")
    # same silhouette as the band sprite; the hero bell is dark iron with rust drips and a rusted lip
    keys = dict(keys, **{"1": "steel.2", "2": "steel.1", "3": "steel.0", "4": "ink.4", "5": "rust.2", "r": "rust.1",
                         "d": "rust.2"})
    rows = edit(rows, {(10, 3): "d", (10, 4): "r", (12, 4): "d", (9, 6): "d", (12, 5): "r"})
    return raw("bellhammer_rustwood", keys, rows)


def _copy(ident, sid):
    rows, keys = load_band(sid)
    return raw(ident, keys, rows)


def _grid():
    return [["."] * 16 for _ in range(16)]


def _rows(g):
    return ["".join(r) for r in g]


def _bellhammer():
    keys = {"1": "rust.3", "2": "rust.2", "3": "rust.1", "4": "rust.0", "x": "ink.0", "J": "steel.2", "I": "steel.1",
            "i": "steel.0", "L": "leather.2", "l": "leather.1", "n": "ink.4", "N": "steel.0"}
    g = _grid()
    # bell frame: axis from crown (upper left) to mouth (lower right)
    cx, cy = 9.3, 6.2
    ax = (math.sqrt(0.5), math.sqrt(0.5))
    prof = [(-4.6, 1.1), (-3.6, 1.9), (-2.4, 2.4), (0.0, 2.5), (1.6, 2.9), (2.8, 3.6), (3.4, 3.9)]

    def rad(u):
        if u < prof[0][0] or u > prof[-1][0]:
            return -1
        for (u0, r0), (u1, r1) in zip(prof, prof[1:]):
            if u0 <= u <= u1:
                return r0 + (r1 - r0) * (u - u0) / (u1 - u0)
        return -1
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            u = dx * ax[0] + dy * ax[1]
            v = -dx * ax[1] + dy * ax[0]           # + = lower left side (shadow), - = upper right (lit)
            r = rad(u)
            if r < 0 or abs(v) > r:
                continue
            if u > 2.4 and abs(v) < r - 1.1:
                g[y][x] = "J" if (abs(v) < 0.6 and u < 3.0) else "x"
            elif v < -r + 0.9:
                g[y][x] = "1"
            elif v > r - 0.9:
                g[y][x] = "4"
            elif v > 0.4:
                g[y][x] = "3"
            else:
                g[y][x] = "2"
    # corrosion pits
    for (x, y) in ((8, 5), (10, 4)):
        if g[y][x] in "23":
            g[y][x] = "n"
    # cog-toothed spike behind the crown
    for (x, y), k in {(4, 1): "J", (5, 2): "I", (6, 3): "I", (4, 2): "i", (5, 1): "i"}.items():
        g[y][x] = k
    # haft (steel tube) from the bell waist down to the lower left, leather grip, pommel
    for i, (x, y) in enumerate(((7, 9), (6, 10), (5, 11), (4, 12), (3, 13), (2, 14), (1, 15))):
        if g[y][x] == ".":
            g[y][x] = "I" if i < 3 else ("L" if i % 2 else "l")
    for i, (x, y) in enumerate(((7, 10), (6, 11))):
        g[y][x] = "i"
    g[15][1] = "N"
    return raw("bellhammer_rustwood", keys, outline(_rows(g)))


def _war_fan():
    keys = {"r": "rust.1", "R": "rust.2", "T": "rust.3", "k": "ink.5", "K": "ink.6", "s": "steel.1", "S": "steel.2",
            "W": "steel.3", "b": "bronze.2", "B": "bronze.3", "l": "leather.1", "L": "leather.2"}
    g = _grid()
    px, py = 3.0, 12.6                       # pivot (lower left)
    a0, a1, n = -20.0, 110.0, 11             # degrees from straight up, clockwise
    R = 11.6
    step = (a1 - a0) / n
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - px, y + 0.5 - py
            r = math.hypot(dx, dy)
            ang = math.degrees(math.atan2(dx, -dy))
            if not (a0 <= ang <= a1) or r > R:
                continue
            i = int((ang - a0) / step)
            if r > R - 1.3:
                g[y][x] = "T" if ang < 30 else "R"
            elif r < 3.2:
                g[y][x] = "S" if r < 1.8 else "s"
            else:
                g[y][x] = "K" if i % 2 else "k"
                if r > 5.5 and abs((ang - a0) - step * i) < 0.45 * 57.3 / r:
                    g[y][x] = "s"
    for k in (1, 4, 7, 10):
        ang = math.radians(a0 + step * (k + 0.5))
        x, y = int(px + math.sin(ang) * (R + 0.6)), int(py - math.cos(ang) * (R + 0.6))
        if 0 <= x < 16 and 0 <= y < 16:
            g[y][x] = "W"
    # cog at the pivot, grip down-left
    for (x, y), k in {(3, 12): "B", (2, 12): "b", (3, 13): "b", (2, 13): "B", (1, 14): "L", (0, 15): "l"}.items():
        g[y][x] = k
    return raw("war_fan_rustwood", keys, outline(_rows(g)))


def _twin_fans():
    keys = {"c": "cyan.3", "C": "cyan.4", "W": "cyan.5", "g": "gold.3", "G": "gold.4", "h": "gold.2", "b": "cyan.2"}
    # butterfly: two fans opened away from each other from one pivot, gold rims, crystal tips, bound grips
    rows = [
        "..o.o......o.o..",
        ".oWoWo....oWoWo.",
        "oGGGGGoo.oGGGGGo",
        "oGCcCcGGoGGcCcCo",
        "oGcCcCcGoGcCcCGo",
        ".oGcCcCcGcCcCGo.",
        "oWGCcCcCGCcCcGWo",
        ".oGGcCcbgbcCcGo.",
        "..ooGGcbgbcGGoo.",
        "....ooGgWgGoo...",
        "......ohghoo....",
        "......ohWho.....",
        "......ohghoWo...",
        ".......ohoo.o...",
        "........o.oWo...",
        "...........o....",
    ]
    return raw("twin_fans_resonant", keys, rows)


def _daggers():
    """Band V of krises, grips recoloured to the hero's green-leather wrap, and the cord that joins the
    pommels in 3D drawn as a knotted loop under them."""
    rows, keys = load_band("weapon/daggers_mire")
    keys.update({"W": "uncommon.0", "w": "leather.1", "c": "ink.3", "k": "leather.1"})
    rows = rows[:13] + ["...oco....oco...", "....occkkcco....", ".....oooooo....."]
    return raw("daggers_mire", keys, rows)


ICON_BUILDERS = [
    _greatsword, _staff, _tome, _war_fan, _twin_fans,
    _bellhammer_icon,
    lambda: _copy("bellstaff_fields", "weapon_b/bellstaff_fields"),
    lambda: _copy("whip_belfry", "weapon_c/whip_belfry"),
    lambda: _copy("chain_sickle_deep", "weapon_c/chain_sickle_deep"),
    lambda: _copy("bow_dunes", "weapon/bow_dunes"),
    lambda: _copy("sword_shield_tundra", "weapon/sword_shield_tundra"),
    _daggers,
]


def build_all():
    for f in ICON_BUILDERS:
        f()
