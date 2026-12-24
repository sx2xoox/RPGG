"""Engraving and resonance-crossing menu backgrounds (docs/modules/diversity_builds.md §1.5, §2).

Glyphs (font resona:menu_builds, declared in resourcepack/glyphs/menu_builds.yml)
    menu.bg.engrave   공명 각인: the skill on an ornate seat at the top (4) between two gold arms, a gold stem
                      branching down to four ornate card seats in a trimmed tray (19, 21, 23, 25), the "take out"
                      round socket in 40, back 45 and help 49
    menu.bg.cross     공명 교차: the crossed skill in a crystal-trimmed seat (4) flanked by interlocked-ring inlays,
                      five class tab seats (11-15) on a gold rail, a 7x2 gold-trimmed skill grid (28-34, 37-43),
                      back 45 and help 49

Slot positions mirror gg.resona.clazz.build.EngravingMenu (CARDS, 4, 40, 45, 49) and CrossMenu (TABS, SKILLS).
Same frame family as tools/pack/gen/menus.py.
"""
from __future__ import annotations

from . import menus
from .menu_kit import Painter, slot_xy
from .menus import center, srect

CARDS = (19, 21, 23, 25)
TABS = (11, 12, 13, 14, 15)
SKILLS = (28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43)

RINGS = [
    ".###.....",
    "#...#....",
    "#..###...",
    "#.#.#.#..",
    ".###..#..",
    "..#...#..",
    "...###...",
]

ENGRAVE_SLOTS = {4: "item", 19: "button:gui/engrave/element", 21: "button:gui/engrave/form",
                 23: "button:gui/engrave/extra", 25: "button:gui/engrave/element", 40: "button:gui/engrave/clear",
                 45: "button:gui/back", 49: "button:gui/info"}


@menus.layout("engrave", 6, ENGRAVE_SLOTS, "Engrave")
def _engrave(p: Painter):
    p.ornate(4)
    cx4, cy4 = center(4)
    for side in (-1, 1):
        x0, x1 = cx4 + side * 12, cx4 + side * 52
        p.gold_h(min(x0, x1), max(x0, x1), cy4)
        p.diamond(x1, cy4, 2, "gold", "cyan", 1)
    # engraving table: a gold-trimmed tray under the card row
    x0, y0, _, _ = srect(19, 19)
    _, _, x1, y1 = srect(25, 25)
    p.trim_tray(x0 - 4, y0 - 2, x1 + 4, y1 + 9, "gold")
    # stem from the skill seat down to a rail, then one drop to each card
    _, ytop = slot_xy(4)
    rail = slot_xy(19)[1] - 5
    p.gold_v(cx4, ytop + 18, rail)
    xs = [center(i)[0] for i in CARDS]
    p.gold_h(xs[0], xs[-1], rail)
    p.diamond(cx4, rail, 2, "gold", "cyan", 1)
    for x in xs:
        p.gold_v(x, rail, rail + 4)
    for i in CARDS:
        p.ornate(i)
    for i in (20, 22, 24):
        cx, cy = center(i)
        p.diamond(cx, cy, 2, "gold")
    p.round_slot(40)
    p.nav_bar({45: "seat", 49: "seat"})


CROSS_SLOTS = {4: "button:gui/cross_socket", **{i: "button:gui/class/" + c for i, c in
                                                zip(TABS, ("vanguard", "seeker", "arcanist", "cantor", "lasher"))},
               **{i: "item" for i in SKILLS[:9]}, 45: "button:gui/back", 49: "button:gui/info"}


@menus.layout("cross", 6, CROSS_SLOTS, "Resonance Crossing")
def _cross(p: Painter):
    x, y = slot_xy(4)
    p.trim_tray(x - 1, y - 1, x + 18, y + 18, "crystal")
    p.slot(4)
    cx4, cy4 = center(4)
    for side in (-1, 1):
        p.center_glyph(RINGS if side < 0 else [r[::-1] for r in RINGS], cx4 + side * 36, cy4, mode="inlay")
        p.gold_h(min(cx4 + side * 13, cx4 + side * 26), max(cx4 + side * 13, cx4 + side * 26), cy4)
    # class tabs on a rail
    ty = center(TABS[0])[1]
    p.gold_h(center(10)[0], center(16)[0], ty)
    for side in (10, 16):
        p.diamond(center(side)[0], ty, 2, "gold", "cyan", 1)
    for i in TABS:
        p.seat_slot(i)
    _, ymid = slot_xy(18)
    p.groove_h(8, 167, ymid + 9)
    p.well_tray(list(SKILLS), metal="gold")
    p.nav_bar({45: "seat", 49: "seat"})


# ring order follows AttributeMenu.SEATS; 22 = nothing chosen
RING = (4, 24, 41, 39, 20)
ATTRIBUTE_SLOTS = {4: "button:gui/attribute/fire", 20: "button:gui/attribute/frost", 24: "button:gui/attribute/lightning",
                   39: "button:gui/attribute/void", 41: "button:gui/attribute/holy", 22: "button:gui/attribute/physical",
                   45: "button:gui/back", 49: "button:gui/info"}


@menus.layout("attribute", 6, ATTRIBUTE_SLOTS, "Resonance Attribute")
def _attribute(p: Painter):
    """Five ornate seats joined to the round middle seat by gold stems, side rails closing the ring."""
    cx, cy = center(22)
    _, ytop = slot_xy(4)
    p.gold_v(cx, ytop + 18, slot_xy(22)[1] - 2)
    p.gold_h(center(20)[0], center(24)[0], cy)
    for low, side in ((39, 20), (41, 24)):
        lx, ly = center(low)
        sx, _ = center(side)
        p.gold_v(sx, cy, ly)
        p.gold_h(min(lx, sx), max(lx, sx), ly)
        p.diamond(sx, ly, 2, "gold", "cyan", 1)
        fx = center(4)[0]
        fy = center(4)[1]
        p.gold_h(min(fx, sx), max(fx, sx), fy)
        p.gold_v(sx, fy, cy)
        p.diamond(sx, fy, 2, "gold", "cyan", 1)
    for i in RING:
        p.ornate(i)
    p.round_slot(22)
    p.nav_bar({45: "seat", 49: "seat"})


NAMES = ("engrave", "cross", "attribute")


def generate(ctx):
    for name in NAMES:
        ctx.gen_images[f"menu/{name}"] = menus.build_layout(name, ctx.palette)
