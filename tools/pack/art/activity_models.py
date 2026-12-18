#!/usr/bin/env python3
"""Activity display models activity/* (docs/modules/diversity_activities.md §12): commission board, race props.

    python3 tools/pack/art/activity_models.py              # write models, atlases, items/activity_models.yml, previews
    python3 tools/pack/art/activity_models.py --preview    # previews only
    python3 tools/pack/art/activity_models.py --sheet      # resourcepack/build/previews/diversity_activities.png

Outputs
    resourcepack/models/activity/<name>.json                Blockbench Java JSON
    resourcepack/sprites/item/activity_models/<name>.yml     atlases
    resourcepack/items/activity_models.yml                   item declarations (ids activity/<name>)
    resourcepack/build/previews/activity/model_<name>.png

How the plugin shows them (gg.resona.activity.fx.Fx.item): ItemDisplay, context FIXED, the model point (8, 8, 8) on
the entity, uniform scale, turned by the entity yaw. Ground line in model units: ground y = 8 - offset * 16 / scale.
    commission_board  offset 1.25 scale 2.5 -> ground 0     (CommissionBoard; hitbox 2.4 x 2.6 blocks)
    race_arch         offset 2.0  scale 4.0 -> ground 0     (RaceService.spawnArch; runners pass along model Z)
    race_ring(_final) centred on (8, 8, 8), outer radius 8; scale = 0.75 x checkpoint radius, the ring faces model Z
The board and the arch are dressed on both faces, so the entity yaw only has to line them up with the road.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from wb_common import ROOT, SPRITES, load_palette  # noqa: E402
from wb_model import Model, render, write_model  # noqa: E402
from skill_fx import T225, bands, disp, solid  # noqa: E402
from adventure_models import h32, planks, rock, sides_of, speck  # noqa: E402

MODEL_DIR = ROOT / "resourcepack" / "models" / "activity"
TEX_DIR = "item/activity_models"
PREVIEW = ROOT / "resourcepack" / "build" / "previews" / "activity"
W = ("wood.0", "wood.1", "wood.2", "wood.3")


def grain(seed, vertical=True, plank=2):
    return planks(W, plank, vertical=vertical, seed=seed)


def note_face(lines, seed, pin="hp.2", tint="parch.4"):
    """A pinned notice: parchment, a pin at the top centre, ruled lines of varying length."""
    def f(w, h):
        g = []
        for y in range(h):
            row = []
            for x in range(w):
                c = tint
                if x == w - 1 or y == h - 1:
                    c = "parch.2"
                elif x == 0 or y == 0:
                    c = "parch.5"
                elif y >= 2 and (y - 2) % 2 == 0 and (y - 2) // 2 < lines and 1 <= x < w - 1 - int(h32(y, seed) * 3):
                    c = "parch.2"
                row.append(c)
            g.append(row)
        if w >= 3:
            g[0][w // 2] = pin
        return g
    return f


def cork(seed):
    return speck("leather.1", ["leather.0", "leather.2", "wood.1"], 0.28, seed)


# ---------------------------------------------------------------------------- commission board
def commission_board():
    """Freestanding notice board: two posts on stones, a shingled roof, a cork panel dressed on both faces."""
    m = Model("commission_board")
    for x in (0.5, 13.5):
        rock(m, (x - 0.5, 0, 6.5), (x + 2.5, 1.5, 9.5), 50 + int(x), moss="uncommon.1", name="foot")
        m.add((x, 1.5, 7), (x + 2, 17, 9), None, faces=dict(sides_of(grain(51 + int(x))), up=solid("wood.3")),
              name="post")
    # cork panel in a frame
    m.add((2.5, 5, 7.4), (13.5, 15, 8.6), None, faces=dict(sides_of(cork(52)), up=solid("wood.2"),
                                                          down=solid("wood.1")), name="cork")
    for y0, y1 in ((4.2, 5.2), (14.8, 15.8)):
        m.add((2.3, y0, 7.2), (13.7, y1, 8.8), None,
              faces=dict(sides_of(grain(53, vertical=False)), up=solid("wood.3"), down=solid("wood.1")), name="rail")
    # roof: two shingled planes meeting over the centre, a ridge beam
    shingle = lambda w, h: [["wood.1" if y % 2 == 1 else ("wood.2" if (x // 2 + y) % 3 else "wood.3")
                             for x in range(w)] for y in range(h)]
    m.add((-1.0, 16.6, 4.6), (17.0, 17.6, 8.2), None, rot=("x", -22.5, (8, 17.1, 8)),
          faces=dict(sides_of(solid("wood.1")), up=shingle, down=solid("wood.0")), name="roof_s")
    m.add((-1.0, 16.6, 7.8), (17.0, 17.6, 11.4), None, rot=("x", 22.5, (8, 17.1, 8)),
          faces=dict(sides_of(solid("wood.1")), up=shingle, down=solid("wood.0")), name="roof_n")
    m.add((-1.4, 17.8, 7.3), (17.4, 18.9, 8.7), None, faces=dict(sides_of(solid("wood.2")), up=solid("wood.3")),
          name="ridge")
    # notices: (x0, y0, w, h, lines, tint) on the south face; mirrored set on the north face
    south = [(3.2, 9.6, 3.6, 4.6, 2, "parch.4"), (7.3, 10.4, 2.8, 3.8, 1, "parch.5"),
             (10.6, 9.0, 2.4, 5.0, 2, "parch.4"), (3.6, 5.6, 3.0, 3.4, 1, "parch.5"),
             (7.0, 5.8, 3.4, 4.0, 2, "parch.3")]
    pins = ["hp.2", "mp.2", "xp.2", "gold.4", "hp.2"]
    for i, (x0, y0, w, h, n, tint) in enumerate(south):
        m.add((x0, y0, 8.6), (x0 + w, y0 + h, 8.75), None, faces={"south": note_face(n, i, pins[i], tint)},
              name=f"note_s{i}")
        xm = 16 - x0 - w
        m.add((xm, y0 - 0.3, 7.25), (xm + w, y0 + h - 0.3, 7.4), None,
              faces={"north": note_face(n, i + 9, pins[(i + 2) % 5], tint)}, name=f"note_n{i}")
    # one weekly notice with a violet wax seal, front and back
    for z0, z1, face in ((8.75, 8.9, "south"), (7.1, 7.25, "north")):
        m.add((10.9, 6.0, z0), (12.9, 8.4, z1), None, faces={face: note_face(1, 7, "gold.4", "parch.5")},
              name="weekly")
        m.add((11.5, 6.2, z0 - 0.05 if face == "north" else z1), (12.3, 7.0, z1 + 0.05 if face == "south" else z0),
              None, faces=sides_of(solid("vio.3"), up=solid("vio.4")), name="seal")
    # a lantern hung from the left post on an iron hook
    m.add((-1.6, 14.6, 7.6), (0.6, 15.2, 8.4), None, faces=sides_of(solid("steel.1"), up=solid("steel.2")),
          name="hook")
    m.add((-1.8, 11.4, 7.0), (-0.2, 14.2, 9.0), None,
          faces=dict(sides_of(bands(["steel.2", "lightning.1", "lightning.2", "lightning.1", "steel.1"])),
                     up=solid("steel.2"), down=solid("steel.1")), emission=13, name="lantern")
    m.add((-1.3, 14.2, 7.5), (-0.7, 14.6, 8.5), None, faces=sides_of(solid("steel.1")), name="lantern_cap")
    m.display = disp(gui_rot=(15, 30, 0), gui_scale=0.45, gui_tr=(0, -2, 0))
    return m, ("Commission board - two posts on mossy stones, a shingled roof, a cork panel with pinned notices on "
               "both faces (one weekly notice with a violet seal), a lantern on the left post.")


# ---------------------------------------------------------------------------- race arch
def checker(a="parch.5", b="ink.2", n=2):
    return lambda w, h: [[a if ((x // n) + (y // n)) % 2 == 0 else b for x in range(w)] for y in range(h)]


def race_arch():
    """Start / finish arch: banded pillars with glowing crystals, a beam with a chequered banner and pennants."""
    m = Model("race_arch")
    band = lambda w, h: [["bronze.2" if y % 6 in (0, 1) else ("wood.2" if x < w - 1 else "wood.1")
                          for x in range(w)] for y in range(h)]
    for x in (-3.0, 16.0):
        rock(m, (x - 0.6, 0, 5.4), (x + 3.6, 1.6, 10.6), 60 + int(x), name="base")
        m.add((x, 1.6, 6), (x + 3, 15, 10), None, faces=dict(sides_of(band), up=solid("wood.3")), name="pillar")
        m.add((x - 0.4, 15, 5.6), (x + 3.4, 16, 10.4), None, faces=dict(sides_of(solid("bronze.2")),
                                                                     up=solid("bronze.3"), down=solid("bronze.1")),
              name="cap")
        # crystal finial
        m.add((x + 0.7, 16, 7.2), (x + 2.3, 19.2, 8.8), None, rot=("y", 45, (x + 1.5, 16, 8)),
              faces=dict(sides_of(bands(["cyan.5", "cyan.4", "cyan.3", "cyan.3", "cyan.2"])), up=solid("cyan.5")),
              emission=15, name="crystal")
    # beam across, slightly in front of the pillar tops
    m.add((-3.4, 13.0, 6.6), (19.4, 15.0, 9.4), None,
          faces=dict(sides_of(grain(61, vertical=False, plank=3)), up=solid("wood.3"), down=solid("wood.1")),
          name="beam")
    # chequered banner hanging from the beam, both faces
    m.add((3.5, 10.6, 7.85), (12.5, 13.0, 8.15), None, faces={"north": checker(), "south": checker(),
                                                              "down": solid("ink.2")}, name="banner")
    m.add((3.3, 10.2, 7.8), (12.7, 10.6, 8.2), None, faces=sides_of(solid("gold.3"), down=solid("gold.2")),
          name="banner_hem")
    # sign board on top of the beam: gold frame, chequered stripe, readable from far down the course
    m.add((2.6, 15.0, 7.2), (13.4, 18.6, 8.8), None,
          faces=dict(sides_of(grain(62, vertical=False)), up=solid("wood.3"), down=solid("wood.1")), name="sign")
    for z0, z1, face in ((8.8, 8.95, "south"), (7.05, 7.2, "north")):
        m.add((3.2, 16.0, z0), (12.8, 17.6, z1), None, faces={face: checker("parch.5", "ink.2", 1)},
              name="sign_check")
    for x in (2.2, 13.0):
        m.add((x, 14.8, 7.0), (x + 0.8, 19.0, 9.0), None, faces=dict(sides_of(solid("gold.3")), up=solid("gold.4")),
              name="sign_post")
    # pennants under the beam, alternating red / blue / gold, two steps each so they read as triangles
    cols = ["hp.2", "mp.2", "gold.4", "mp.2", "hp.2", "gold.4"]
    for i, x in enumerate((-2.8, -0.2, 13.8, 16.4)):
        c = cols[i]
        for k, (dx, w, y0, y1) in enumerate(((0, 2.4, 11.8, 13.0), (0.4, 1.6, 10.8, 11.8), (0.8, 0.8, 9.8, 10.8))):
            m.add((x + dx, y0, 7.9), (x + dx + w, y1, 8.1), None, faces={"north": solid(c), "south": solid(c)},
                  name=f"pennant{i}_{k}")
    m.display = disp(gui_rot=(15, 30, 0), gui_scale=0.3, gui_tr=(0, -1, 0))
    return m, ("Race arch - bronze-banded wooden pillars on stones with glowing cyan crystal finials, a beam with a "
               "chequered banner and red / blue pennants.")


# ---------------------------------------------------------------------------- race rings
def oct_ring_z(m, r, t, z0, z1, outside, inside, name, **kw):
    """Hollow octagon in the XY plane (centre 8, 8): four axis bars, four turned 45 degrees about Z."""
    w = r * T225 + 0.06
    o = (8, 8, (z0 + z1) / 2)
    top = dict(outside, down=inside)
    bottom = dict(outside, up=inside)
    for ang in (None, 45, -45):
        rot = ("z", ang, o) if ang else None
        m.add((8 - w, 8 + r - t, z0), (8 + w, 8 + r, z1), None, rot=rot, faces=top, name=name, **kw)
        m.add((8 - w, 8 - r, z0), (8 + w, 8 - r + t, z1), None, rot=rot, faces=bottom, name=name, **kw)
    m.add((8 - r, 8 - w, z0), (8 - r + t, 8 + w, z1), None, faces=dict(outside, east=inside), name=name, **kw)
    m.add((8 + r - t, 8 - w, z0), (8 + r, 8 + w, z1), None, faces=dict(outside, west=inside), name=name, **kw)


def race_ring():
    """Checkpoint ring: a gold octagon with a glowing cyan inner band, readable from both sides."""
    m = Model("race_ring")
    gold = dict(sides_of(bands(["gold.5", "gold.4", "gold.3"])), up=solid("gold.4"), down=solid("gold.2"))
    oct_ring_z(m, 8, 1.6, 7.0, 9.0, gold, solid("gold.2"), "rim", emission=10)
    glow = dict(sides_of(solid("cyan.4")), up=solid("cyan.5"), down=solid("cyan.3"))
    oct_ring_z(m, 6.4, 0.6, 7.6, 8.4, glow, solid("cyan.5"), "glow", emission=15)
    m.display = disp(gui_rot=(0, 30, 0), gui_scale=0.6)
    return m, "Race checkpoint ring - gold octagon with a glowing cyan inner band."


def race_ring_final():
    """Finish ring: chequered octagon with gold rims, a red glow band and two small flags on top."""
    m = Model("race_ring_final")
    chk = dict(sides_of(checker("parch.5", "ink.2", 1)), up=checker("parch.5", "ink.2", 1),
               down=solid("ink.2"))
    oct_ring_z(m, 8, 2.2, 7.2, 8.8, chk, solid("ink.2"), "rim", emission=8)
    gold = dict(sides_of(solid("gold.4")), up=solid("gold.5"), down=solid("gold.2"))
    for z0, z1 in ((6.8, 7.2), (8.8, 9.2)):
        oct_ring_z(m, 8.3, 0.5, z0, z1, gold, solid("gold.2"), "trim", emission=10)
    glow = dict(sides_of(solid("hp.3")), up=solid("holy.2"), down=solid("hp.2"))
    oct_ring_z(m, 5.8, 0.6, 7.6, 8.4, glow, solid("holy.2"), "glow", emission=15)
    for x, c in ((5.0, "hp.2"), (10.4, "hp.2")):
        m.add((x, 16.0, 7.7), (x + 0.6, 21.0, 8.3), None, faces=sides_of(solid("wood.2"), up=solid("gold.4")),
              name="staff")
        m.add((x + 0.6, 18.6, 7.9), (x + 3.0, 20.6, 8.1), None, faces={"north": checker("parch.5", "ink.2", 1),
                                                                      "south": checker("parch.5", "ink.2", 1)},
              name="flag")
    m.display = disp(gui_rot=(0, 30, 0), gui_scale=0.5, gui_tr=(0, -1, 0))
    return m, "Race finish ring - chequered octagon with gold rims, a red-white glow band and two chequered flags."


MODELS = {"commission_board": commission_board, "race_arch": race_arch, "race_ring": race_ring,
          "race_ring_final": race_ring_final}


def write_items():
    lines = ["# GENERATED by tools/pack/art/activity_models.py - activity displays (ItemDisplay, context FIXED).",
             "# Used by gg.resona.activity (CommissionBoard, RaceService) via Fx.model(\"activity/<name>\").",
             "items:"]
    for name in MODELS:
        lines.append(f"  activity/{name}: {{type: model, model: activity/{name}, "
                     f"textures: {{\"0\": {{sprite: {TEX_DIR}/{name}}}}}}}")
    (ROOT / "resourcepack" / "items" / "activity_models.yml").write_text("\n".join(lines) + "\n", encoding="utf-8")


def preview(name, m, pal):
    from PIL import Image
    views = [render(m, pal, (0, 0, 0), scale=5), render(m, pal, (0, 90, 0), scale=5),
             render(m, pal, (25, -35, 0), scale=5), render(m, pal, (25, 145, 0), scale=5)]
    Wd = sum(v.width for v in views) + m.image.width * 3 + 40
    H = max(max(v.height for v in views), m.image.height * 3) + 16
    sheet = Image.new("RGBA", (Wd, H), (20, 18, 20, 255))
    x = 8
    for v in views:
        sheet.alpha_composite(v, (x, 8))
        x += v.width + 4
    sheet.alpha_composite(m.image.resize((m.image.width * 3, m.image.height * 3), Image.NEAREST), (x + 8, 8))
    PREVIEW.mkdir(parents=True, exist_ok=True)
    out = PREVIEW / f"model_{name}.png"
    sheet.save(out)
    return out


def build_all(pal, only=()):
    out = {}
    for name, fn in MODELS.items():
        if only and name not in only:
            continue
        m, comment = fn()
        m.build(pal)
        out[name] = (m, comment)
    return out


def sheet(pal):
    """resourcepack/build/previews/diversity_activities.png: models, icons, the menu background, the hub tile."""
    from PIL import Image, ImageDraw
    sys.path.insert(0, str(ROOT / "tools" / "pack"))
    from gen import activity as gen_act, gui_icons  # noqa: E402
    from gen import menus  # noqa: E402

    class Ctx:
        palette = pal
        gen_images = {}
    bg = (24, 21, 24, 255)
    tiles = []
    for name, (m, _c) in build_all(pal).items():
        tiles.append((name, render(m, pal, (22, -35, 0), scale=5, bg=bg)))
        tiles.append((name + " (front)", render(m, pal, (0, 0, 0), scale=5, bg=bg)))
    icons = Image.open(PREVIEW / "icons.png").convert("RGBA")
    menu = menus.build_layout("activity", pal)
    menu3 = menu.resize((menu.width * 3, menu.height * 3), Image.NEAREST).convert("RGBA")
    ctx = Ctx()
    gui_icons.generate(ctx)
    tile = ctx.gen_images["gui/feature/activities"].resize((128, 128), Image.NEAREST).convert("RGBA")
    cell = 300
    cols = 4
    rows = (len(tiles) + cols - 1) // cols
    Wd = max(cols * cell + 16, icons.width + menu3.width + 40)
    H = 40 + rows * (cell + 18) + 20 + max(icons.height + 180, menu3.height) + 30
    out = Image.new("RGBA", (Wd, H), (14, 12, 14, 255))
    d = ImageDraw.Draw(out)
    d.text((10, 10), "RESONA - choices and non-combat play (activity module): display models, icons, menu, hub tile",
           fill=(240, 230, 210, 255))
    y = 36
    for i, (name, v) in enumerate(tiles):
        cx, cy = 8 + (i % cols) * cell, y + (i // cols) * (cell + 18)
        k = min(1.0, (cell - 8) / v.width, (cell - 8) / v.height)
        vv = v.resize((max(1, int(v.width * k)), max(1, int(v.height * k))), Image.NEAREST) if k < 1 else v
        d.rectangle([cx, cy, cx + cell - 6, cy + cell - 6], fill=bg)
        out.alpha_composite(vv, (cx + (cell - 6 - vv.width) // 2, cy + (cell - 6 - vv.height) // 2))
        d.text((cx + 2, cy + cell - 4), name, fill=(200, 190, 170, 255))
    y += rows * (cell + 18) + 10
    d.text((10, y), "icons (x5)", fill=(200, 190, 170, 255))
    out.alpha_composite(icons, (8, y + 14))
    d.text((10, y + icons.height + 24), "hub tile gui/feature/activities (x8)", fill=(200, 190, 170, 255))
    out.alpha_composite(tile, (8, y + icons.height + 40))
    x = icons.width + 30
    d.text((x, y), "menu.bg.activity (x3)", fill=(200, 190, 170, 255))
    out.alpha_composite(menu3, (x, y + 14))
    path = ROOT / "resourcepack" / "build" / "previews" / "diversity_activities.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    out.save(path)
    return path


def main(argv):
    pal = load_palette()
    if "--sheet" in argv:
        print(sheet(pal))
        return
    only = [a for a in argv if not a.startswith("-")]
    write = "--preview" not in argv
    if write and not only:
        write_items()
    for name, (m, comment) in build_all(pal, only).items():
        if write:
            write_model(m, MODEL_DIR / f"{name}.json", f"resona:item/activity/{name}")
            p = SPRITES / f"{TEX_DIR}/{name}.yml"
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(m.sprite_text(f"activity/{name} - {comment}").replace(
                "tools/pack/art/weapons_b_models.py", "tools/pack/art/activity_models.py"), encoding="utf-8")
        out = preview(name, m, pal)
        print(out.name, f"{len(m.boxes)} elements, atlas {m.size}px")


if __name__ == "__main__":
    main(sys.argv[1:])
